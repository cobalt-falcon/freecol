/**
 *  Copyright (C) 2002-2024   The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */


package net.sf.freecol.server.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.NativeAim.Goal;
import net.sf.freecol.common.model.NativeAim.War;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.networking.ChangeSet;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * What a native nation wants, and what comes of it (alpha 9, 2026-12-31,
 * see .codex/NATIVE_STRATEGY.md).
 *
 * Every ten turns or so a nation draws a goal.  Its character says what
 * it likes, the situation what makes sense.  A goal makes some things
 * more likely and others less, but it forbids nothing.  What is kept is
 * in {@link NativeAim}.
 *
 * Other native nations are neighbours as any other (alpha 10).
 */
public final class NativeStrategy {

    private static final Logger logger = Logger.getLogger(NativeStrategy.class.getName());

    /** How long a goal lasts, in turns. */
    public static final int GOAL_TURNS = 10;

    /** How much more likely it is to go on with the same goal, in %. */
    private static final int KEEP = 150;

    /** The chance that they just do something else, in %. */
    private static final int HEADSTRONG = 10;

    /** How wrong they can be about the strength of others, in %. */
    public static final int MISJUDGED = 30;

    /** The chance that nobody is warned, in %. */
    public static final int FORGETFUL = 15;

    /** How many turns to the next step against a neighbour. */
    public static final int STEP_TURNS = 5;

    /** How far they look, in tiles. */
    public static final int REACH = 8;

    /** From how much on soldiers and forts are a threat to a village. */
    private static final int THREAT = 200;

    /** How much stronger others have to look to leave them alone. */
    private static final int TOO_STRONG = 2;

    /** How long a war lasts at least, if all goes well. */
    public static final int WAR_TURNS = 10;

    /** So often peace is made in that time: one in this many. */
    static final int EARLY_PEACE = 3;

    /** How many parties have to fail before they had enough of a war. */
    public static final int FAILURES = 2;

    /** The chance that a chief never has enough of it, in %. */
    private static final int PROUD = 10;

    /** How long somebody who was in the capital knows what they want. */
    public static final int NEWS_TURNS = NativeAim.NEWS_TURNS;

    /** The least (few people, or more) and the most braves in a war party. */
    public static final int FEW_WARRIORS = 3, MIN_WARRIORS = 4, MAX_WARRIORS = 8;

    /** How far a war party goes, and from how far around they come. */
    public static final int WAR_DISTANCE = 12, GATHER_DISTANCE = 6;

    /** They had their war with somebody: so long they do not feel like it. */
    static final int TIRED_TURNS = 20, TIRED = 3;

    /** Who can not do much to somebody seldom takes money for it. */
    static final int WEAK = 4;

    private NativeStrategy() {}


    private static int now(Player player) {
        return player.getGame().getTurn().getNumber();
    }

    /** @return The colonies or villages of a player, but no forts. */
    public static List<Settlement> getTowns(Player player) {
        return (player.isIndian())
            ? new ArrayList<>(player.getIndianSettlementList())
            : new ArrayList<>(player.getColonyList());
    }

    /** @return How many people seem to live there, from outside. */
    public static int getApparentPeople(Settlement s) {
        return (s instanceof Colony) ? ((Colony)s).getApparentUnitCount()
            : (s instanceof IndianSettlement)
            ? 1 + ((IndianSettlement)s).getMinimumPopulation() : 0;
    }

    /** @return The level of the walls, villages have none. */
    public static int getWalls(Settlement s) {
        return (s instanceof Colony && ((Colony)s).getStockade() != null)
            ? ((Colony)s).getStockade().getLevel() : 0;
    }

    /** @return Does a village know these people? */
    public static boolean hasMet(IndianSettlement is, Player player) {
        return (player.isIndian()) ? is.getOwner().hasContacted(player)
            : is.hasContacted(player);
    }

    /** Europeans, and other native nations. */
    private static List<Player> getOthers(Player natives) {
        return transform(natives.getGame().getLivePlayers(natives),
                         p -> p.isEuropean() || p.isIndian());
    }

    private static List<Settlement> getNear(Player natives, IndianSettlement is,
                                            Player player) {
        final List<Settlement> ret = new ArrayList<>();
        for (Settlement c : getTowns(player)) {
            if (c.getTile().getDistanceTo(is.getTile()) <= REACH
                && NativeKnowledge.knows(natives, c)) ret.add(c);
        }
        return ret;
    }

    /** The villages around one, itself included, the nearest first. */
    public static List<IndianSettlement> getAround(IndianSettlement is) {
        final Tile t = is.getTile();
        final List<IndianSettlement> ret = transform(is.getOwner()
            .getIndianSettlementList(), s -> s.getTile().getDistanceTo(t)
                <= GATHER_DISTANCE && s.getTile().isConnectedTo(t));
        ret.sort(Comparator.comparingInt(s -> s.getTile().getDistanceTo(t)));
        return ret;
    }

    /** @return How many go out together from there, a third at most. */
    public static int getMostWarriors(IndianSettlement is) {
        return Math.min(MAX_WARRIORS,
            sum(getAround(is), s -> s.getOwnedUnitList().size()) / 3);
    }

    /** @return How many it takes, a small people goes with what it has. */
    public static int getLeastWarriors(int most) {
        return Math.max(FEW_WARRIORS, Math.min(MIN_WARRIORS, most));
    }

    /** @return The village from where a war party goes there, or null. */
    public static IndianSettlement getGathering(Player natives, Settlement c) {
        return (NativeKnowledge.knows(natives, c)) ? getNearest(natives, c) : null;
    }

    private static IndianSettlement getNearest(Player natives, Settlement c) {
        final Tile t = c.getTile();
        return minimize(natives.getIndianSettlementList(),
            s -> s.getTile().getDistanceTo(t) <= WAR_DISTANCE
                && s.getTile().isConnectedTo(t),
            Comparator.comparingInt(s -> s.getTile().getDistanceTo(t)));
    }

    /**
     * Who goes to war asks around where the enemy lives, and hears of
     * his nearest colony or village when he knew of none.
     */
    private static void findEnemy(Player natives, Player player) {
        final List<Settlement> all = getTowns(player);
        if (any(all, c -> getGathering(natives, c) != null)) return;
        final Settlement found = minimize(all,
            c -> getNearest(natives, c) != null,
            Comparator.comparingInt(c -> c.getTile()
                .getDistanceTo(getNearest(natives, c).getTile())));
        if (found == null) return;
        ((ServerPlayer)natives).exploreTiles(new java.util.HashSet<>(java.util.List.of(
                    found.getTile())));
        found.getTile().seeTile(natives);
    }

    /** Do they have the people to fight a player, and know where to go? */
    static boolean canFight(Player natives, Player player) {
        return any(getTowns(player), c -> {
                final IndianSettlement is = getGathering(natives, c);
                return is != null && getMostWarriors(is) >= FEW_WARRIORS;
            });
    }

    /**
     * How eager are they to go to war for somebody else?
     *
     * @param natives The native {@code Player}.
     * @param victim The {@code Player} to attack.
     * @param chance The chance without that, in %.
     * @return The chance, in %.
     */
    static int adjustIncite(Player natives, Player victim, int chance) {
        final int peace = natives.getAim().getPeace(victim);
        int ret = chance;
        if (peace >= 0 && now(natives) - peace < TIRED_TURNS) ret /= TIRED;
        if (!canFight(natives, victim)) ret /= WEAK;
        return ret;
    }

    private static boolean isDispleased(IndianSettlement is, Player player) {
        final Tension alarm = is.getAlarm(player);
        return alarm != null
            && alarm.getLevel().compareTo(Tension.Level.DISPLEASED) >= 0;
    }


    // The turn

    /**
     * A turn of a nation that is led by the computer: see how things
     * are, and choose again if it is time for that.
     *
     * @param natives The native {@code Player}.
     * @param random A pseudo-random number source.
     * @return Who is told now that he comes too near, or null.
     */
    public static Player turn(Player natives, Random random) {
        if (!natives.hasSettlements()) return null;
        final NativeAim aim = natives.getAim();
        final int turn = now(natives);
        for (Player p : getOthers(natives)) {
            if (natives.atWarWith(p)) {
                if (aim.getWar(p) == null) beginWar(natives, p);
            } else {
                endWar(natives, p);
            }
        }

        if (aim.getGoal() == null || turn >= aim.getNextTurn()
            || !isUseful(natives, aim)) choose(natives, random);
        if (aim.getGoal() != Goal.PUSH || turn < aim.getPressureTurn()
            || aim.getPressure() >= NativeAim.MAX_PRESSURE) return null;
        aim.setPressure(aim.getPressure() + 1, turn + STEP_TURNS);
        final Player target = getTarget(natives);
        logger.info(natives.getName() + " push " + target.getName() + ", "
            + aim.getPressure());
        if (aim.getPressure() > 1
            || randomInt(logger, "Forget to warn", random, 100) < FORGETFUL) return null;
        warn(natives, target);
        return target;
    }

    /** Is there still a reason for what they want? */
    private static boolean isUseful(Player natives, NativeAim aim) {
        final Player target = getTarget(natives);
        switch (aim.getGoal()) {
        case PUSH:
            return target != null && getPushWeight(natives, target) > 0;
        case REVENGE:
            return target != null && getRevengeWeight(natives, target) > 0;
        default:
            return true;
        }
    }

    /** @return Whom they want something of, or null. */
    public static Player getTarget(Player natives) {
        final String id = natives.getAim().getTarget();
        final Player ret = (id == null) ? null
            : natives.getGame().getFreeColGameObject(id, Player.class);
        return (ret == null || ret.isDead()) ? null : ret;
    }

    private static void warn(Player natives, Player player) {
        if (player.isIndian()) return; // They hear it from the messenger
        final ChangeSet cs = new ChangeSet();
        cs.addMessage(player,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "nativePressure.warning", natives, natives.getNation())
                .addStringTemplate("%leader%", natives.getChiefOfLabel())
                .addStringTemplate("%nation%", natives.getNationLabel()));
        player.send(cs);
    }


    // The choice

    /** How much a neighbour bothers them, zero if there is no reason. */
    private static int getPushWeight(Player natives, Player player) {
        if (!natives.hasContacted(player) || natives.atWarWith(player)
            || natives.getStance(player) == Stance.ALLIANCE
            || natives.hasBorderAgreement(player)) return 0;
        int ret = 0;
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            if (isDispleased(is, player) && !getNear(natives, is, player).isEmpty()) {
                ret += is.getAlarm(player).getValue();
            }
        }
        return ret;
    }

    /** What they hold against somebody near, beyond what was settled. */
    private static int getRevengeWeight(Player natives, Player player) {
        final Grudge grudge = natives.getGrudge(player);
        if (grudge == null || !natives.hasContacted(player)
            || natives.getStance(player) == Stance.ALLIANCE
            || none(natives.getIndianSettlementList(), is ->
                !getNear(natives, is, player).isEmpty())) return 0;
        return Math.max(0, grudge.getValue() - grudge.getCovered());
    }

    private static Player findTarget(Player natives,
        java.util.function.ToIntBiFunction<Player, Player> weight) {
        Player best = null;
        int most = 0;
        for (Player p : getOthers(natives)) {
            final int n = (p.isMetropole()) ? 0 : weight.applyAsInt(natives, p);
            if (n > most) {
                most = n;
                best = p;
            }
        }
        return best;
    }

    /** Is there a place for another village? */
    private static boolean hasSite(Player natives, Random random) {
        return any(natives.getIndianSettlementList(), is ->
            NativeLife.findSite(natives, is.getTile(), NativeLife.CAMP_MIN,
                NativeLife.CAMP_MAX, null, random) != null);
    }

    /** Is there anybody else to trade with? */
    private static boolean hasPartner(Player natives) {
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            for (Tile t : is.getTile().getSurroundingTiles(1, REACH)) {
                final Settlement s = t.getSettlement();
                if (s != null && s.getOwner() != natives
                    && natives.hasContacted(s.getOwner())
                    && !natives.atWarWith(s.getOwner())
                    && NativeKnowledge.knows(natives, s)) return true;
            }
        }
        return false;
    }

    private static boolean isThreatened(Player natives) {
        if (any(natives.getGame().getLiveNativePlayers(natives), p ->
                natives.atWarWith(p) && NativeRivalry.isNeighbour(natives, p))) {
            return true;
        }
        final List<Player> others = transform(natives.getGame()
            .getLiveEuropeanPlayerList(), p ->
                natives.getStance(p) != Stance.ALLIANCE);
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            int n = 0;
            for (NativeRelations.Load l : NativeRelations.getLoads(is, others)
                     .values()) n += l.soldiers + l.forts;
            if (n >= THREAT) return true;
        }
        return false;
    }

    /** Does a neighbour look much stronger than they are? */
    private static boolean looksTooStrong(Player natives, Player player) {
        final java.util.Set<Settlement> near = new java.util.HashSet<>();
        int own = 0;
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            final List<Settlement> l = getNear(natives, is, player);
            if (!l.isEmpty()) own += is.getOwnedUnitList().size();
            near.addAll(l);
        }
        int other = 0;
        for (Settlement c : near) {
            other += getApparentPeople(c) + 4 * getWalls(c);
        }
        return misjudge(natives, other) > TOO_STRONG * own;
    }

    /** What the chief makes of the strength of others. */
    public static int misjudge(Player natives, int strength) {
        return strength * (100 + natives.getAim().getMisjudged()) / 100;
    }

    /**
     * How likely is each goal now?
     *
     * @param natives The native {@code Player}.
     * @param random A pseudo-random number source.
     * @return The weight of each.
     */
    static Map<Goal, Integer> getWeights(Player natives, Random random) {
        final NativeCharacter character = NativeCharacter.of(natives);
        final Player push = findTarget(natives, NativeStrategy::getPushWeight),
            revenge = findTarget(natives, NativeStrategy::getRevengeWeight);
        final Map<Goal, Integer> ret = new EnumMap<>(Goal.class);
        for (Goal g : Goal.values()) {
            int n = 10 * character.getGoalPercent(g);
            switch (g) {
            case GROW:
                if (!hasSite(natives, random)) n /= 2;
                break;
            case TRADE:
                if (!hasPartner(natives)) n /= 2;
                break;
            case GUARD:
                if (isThreatened(natives)) n *= 2;
                break;
            case PUSH:
                n = (push == null) ? 0
                    : (looksTooStrong(natives, push)) ? n : 2 * n;
                break;
            case REVENGE: // A tenth of the grudge
                n = (revenge == null) ? 0 : getRevengeWeight(natives, revenge)
                    * character.getGoalPercent(g) / 100;
                break;
            default:
                break;
            }
            if (g == natives.getAim().getGoal()) n = n * KEEP / 100;
            ret.put(g, n);
        }
        return ret;
    }

    /**
     * They choose what they want now.
     *
     * Public for the test suite.
     *
     * @param natives The native {@code Player}.
     * @param random A pseudo-random number source.
     */
    public static void choose(Player natives, Random random) {
        final NativeAim aim = natives.getAim();
        // The first time not all nations in the same turn
        final int turn = now(natives), next = turn + ((aim.getGoal() == null)
            ? 1 + randomInt(logger, "First goal", random, GOAL_TURNS)
            : GOAL_TURNS);
        aim.setMisjudged(randomInt(logger, "Misjudge", random,
                                   2 * MISJUDGED + 1) - MISJUDGED);
        final Map<Goal, Integer> weights = getWeights(natives, random);
        final boolean headstrong = randomInt(logger, "Headstrong", random, 100)
            < HEADSTRONG;
        final List<Goal> all = new ArrayList<>(weights.keySet());
        all.removeIf(g -> weights.get(g) <= 0);
        if (headstrong) for (Goal g : all) weights.put(g, 1);

        final int total = Math.max(1, sum(all, g -> weights.get(g)));
        int r = randomInt(logger, "Goal", random, total);
        Goal goal = Goal.GROW;
        final StringBuilder odds = new StringBuilder();
        boolean found = false;
        for (Goal g : all) {
            odds.append((odds.length() == 0) ? "" : " ").append(g)
                .append(' ').append(weights.get(g) * 100 / total);
            r -= weights.get(g);
            if (r < 0 && !found) {
                goal = g;
                found = true;
            }
        }
        final Player target = (goal == Goal.PUSH)
            ? findTarget(natives, NativeStrategy::getPushWeight)
            : (goal == Goal.REVENGE)
            ? findTarget(natives, NativeStrategy::getRevengeWeight) : null;
        aim.choose(goal, target, next);
        aim.setOdds(odds.toString());
        logger.info(natives.getName() + " want " + goal
            + ((target == null) ? "" : " " + target.getName())
            + ((headstrong) ? " headstrong" : "") + " of " + odds);
    }


    // What comes of it

    /**
     * How the goal changes a chance.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player} it is about.
     * @param effect What they might do.
     * @param chance The chance without a goal, in %.
     * @return The chance with it.
     */
    static int adjust(Player natives, Player player,
                      NativeRelations.Effect effect, int chance) {
        final NativeAim aim = natives.getAim();
        final int pressure = (aim.is(Goal.PUSH, player)) ? aim.getPressure() : 0;
        int percent = 100;
        switch (effect) {
        case RAID:
            percent = getRaidPercent(natives, player);
            break;
        case TRIBUTE:
            if (pressure >= 3) percent = 150;
            break;
        case RECEIVE_TRADER: case BARTER:
            if (pressure >= 2) percent = 50;
            break;
        case GIFT:
            if (pressure >= 2) percent = 0;
            break;
        default:
            break;
        }
        return Math.min(100, chance * percent / 100);
    }

    /**
     * How much more or less do they go on raids?
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player} to raid.
     * @return In % of the usual.
     */
    public static int getRaidPercent(Player natives, Player player) {
        final NativeAim aim = natives.getAim();
        return (aim.getGoal() == Goal.TRADE) ? 50
            : (aim.is(Goal.REVENGE, player)
                || (aim.is(Goal.PUSH, player) && aim.getPressure() >= 3)) ? 150
            : 100;
    }

    /** How often do groups leave for a new village, in % of the usual? */
    static int getLeavePercent(Player natives) {
        return (natives.getAim().getGoal() == Goal.GROW) ? 200 : 100;
    }

    /** How far do they go for that? */
    static int getCampDistance(Player natives) {
        return NativeLife.CAMP_MAX
            + ((natives.getAim().getGoal() == Goal.GROW) ? 2 : 0);
    }

    /** How far do they go to barter? */
    public static int getTradeDistance(Player natives) {
        return (natives.getAim().getGoal() == Goal.TRADE) ? 12 : 8;
    }

    /** How many people stay at home then, at least? */
    public static int getHomeKeepers(Player natives) {
        return (natives.getAim().getGoal() == Goal.TRADE) ? 1 : 2;
    }

    /** How often do they think of trade, in %? */
    public static int getTradePercent(Player natives) {
        return Math.min(100, NativeCharacter.of(natives).getTradePercent()
            * ((natives.getAim().getGoal() == Goal.TRADE) ? 2 : 1));
    }

    /**
     * How many of the people of a village are warriors?
     *
     * @param natives The native {@code Player}.
     * @param people How many people there are.
     * @param war Is there a war?
     * @return The number, at least one.
     */
    public static int getWarriors(Player natives, int people, boolean war) {
        final int share = NativeCharacter.of(natives).getWarriorShare(war);
        return Math.max(1, (natives.getAim().getGoal() == Goal.GROW)
            ? 2 * people / (3 * share) : people / share);
    }

    /**
     * The settlement of the target that bothers them most: large and near.
     *
     * @param natives The native {@code Player}.
     * @return The colony or village, or null.
     */
    public static Settlement getThorn(Player natives) {
        final Player target = getTarget(natives);
        if (target == null) return null;
        Settlement best = null;
        int most = 0;
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            for (Settlement c : getNear(natives, is, target)) {
                final int n = 100 * (2 + getApparentPeople(c))
                    / (1 + c.getTile().getDistanceTo(is.getTile()));
                if (n > most) {
                    most = n;
                    best = c;
                }
            }
        }
        return best;
    }

    /**
     * How much rather do they go for this settlement than for another?
     *
     * @param natives The native {@code Player}.
     * @param town The {@code Settlement}.
     * @param thorn What {@link #getThorn} says.
     * @return A factor.
     */
    public static int getPreference(Player natives, Settlement town,
                                    Settlement thorn) {
        final NativeAim aim = natives.getAim();
        return (aim.is(Goal.REVENGE, town.getOwner())
            || (aim.is(Goal.PUSH, town.getOwner()) && aim.getPressure() >= 3))
            ? ((town == thorn) ? 8 : 3) : 1;
    }

    /**
     * Does a village want to raid a player at all?  The angry do, and
     * who is pushing other natives away does not wait for that.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @return True if so.
     */
    public static boolean wantsRaid(IndianSettlement is, Player player) {
        final NativeAim aim = is.getOwner().getAim();
        final Tension alarm = is.getAlarm(player);
        return is.getOwner().atWarWith(player)
            || (alarm != null
                && alarm.getLevel().compareTo(Tension.Level.ANGRY) >= 0)
            || (player.isIndian() && isDispleased(is, player)
                && aim.is(Goal.PUSH, player) && aim.getPressure() >= 3);
    }

    /** A gift, or a demand that is met, makes them wait. */
    static void relieve(Player natives, Player player) {
        final NativeAim aim = natives.getAim();
        if (aim.is(Goal.PUSH, player) && aim.getPressure() > 0) {
            aim.setPressure(aim.getPressure() - 1, now(natives) + STEP_TURNS);
        }
    }


    // War

    /**
     * A war begins.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player}.
     */
    static void beginWar(Player natives, Player player) {
        final int turn = now(natives);
        int h = (natives.getId() + "|" + player.getId() + "|" + turn).hashCode()
            * 0x9E3779B1;
        final War war = new War(turn, Math.max(3,
                natives.getUnitCount() / 3));
        war.proud = (h >>> 8) % 100 < PROUD;
        natives.getAim().setWar(player, war);
        natives.getAim().setNextTurn(turn);
        if (natives.isAI()) findEnemy(natives, player);
    }

    /** The war is over, if there was one: from now on they are tired of it. */
    static void endWar(Player natives, Player player) {
        final NativeAim aim = natives.getAim();
        if (aim.getWar(player) == null) return;
        aim.setWar(player, null);
        aim.setPeace(player, now(natives));
    }

    /**
     * Did they have enough of a war?  After some parties that came to
     * nothing, or with too many dead.
     *
     * @param natives The native {@code Player}.
     * @param player The European {@code Player}.
     * @return True if so.
     */
    public static boolean isLosing(Player natives, Player player) {
        final War war = natives.getAim().getWar(player);
        return war != null && !war.proud
            && (war.failed >= FAILURES || war.lost * 3 >= war.fighters);
    }

    /** Is a war too young to end, when it goes well? */
    static boolean isYoungWar(Player natives, Player player) {
        final War war = natives.getAim().getWar(player);
        return war != null && natives.atWarWith(player)
            && now(natives) < war.start + WAR_TURNS && !isLosing(natives, player);
    }

    /** Natives won a fight in a war. */
    static void won(Player natives, Player player) {
        final War war = (natives.isIndian()) ? natives.getAim().getWar(player) : null;
        if (war != null) war.won++;
    }

    /** One of the natives was killed in a war. */
    static void lost(Player natives, Player player) {
        final War war = (natives.isIndian()) ? natives.getAim().getWar(player) : null;
        if (war != null) war.lost++;
    }

    /** A village fell: that changes everything.  Among natives it takes two. */
    static void lostVillage(Player natives, Player player) {
        final War war = natives.getAim().getWar(player);
        if (war != null) {
            war.failed = (player.isIndian()) ? war.failed + 1
                : Math.max(war.failed, FAILURES);
        }
        natives.getAim().setNextTurn(now(natives));
    }


    // The debug mode

    /**
     * Explain what they want, and how a war with a player goes.
     *
     * @param natives The native {@code Player}, that of the server.
     * @param player The {@code Player} that asks.
     * @return The lines.
     */
    public static List<String> explain(Player natives, Player player) {
        final List<String> ret = new ArrayList<>();
        final NativeAim aim = natives.getAim();
        if (aim.getGoal() == null) return ret;
        final Player target = getTarget(natives);
        ret.add(Messages.message(StringTemplate.template("nativeWhy.aim")
                .addName("%goal%", Messages.message("nativeWhy.goal."
                        + aim.getGoal().getKey())
                    + ((target == null) ? "" : ": "
                        + Messages.message(target.getNationLabel())))
                .addStringTemplate("%turn%", Turn.getTurnLabel(aim.getNextTurn()))
                .addAmount("%misjudged%", aim.getMisjudged())));
        final StringBuilder sb = new StringBuilder();
        final String[] odds = aim.getOdds().split(" ");
        for (int i = 0; i + 1 < odds.length; i += 2) {
            sb.append((i == 0) ? "" : ", ").append(Messages.message("nativeWhy.goal."
                    + odds[i].toLowerCase(java.util.Locale.US)))
                .append(' ').append(odds[i + 1]).append('%');
        }
        ret.add(Messages.message(StringTemplate.template("nativeWhy.goals")
                .addName("%goals%", sb.toString())));
        if (aim.getGoal() == Goal.PUSH) {
            ret.add(Messages.message(StringTemplate.template("nativeWhy.pressure")
                    .addAmount("%step%", aim.getPressure())
                    .addStringTemplate("%turn%",
                        Turn.getTurnLabel(aim.getPressureTurn()))));
        }
        final War war = aim.getWar(player);
        if (war != null) {
            ret.add(Messages.message(StringTemplate.template("nativeWhy.war")
                    .addStringTemplate("%start%", Turn.getTurnLabel(war.start))
                    .addAmount("%fighters%", war.fighters)
                    .addAmount("%lost%", war.lost).addAmount("%won%", war.won)
                    .addAmount("%failed%", war.failed)
                    .addStringTemplate("%turn%", Turn.getTurnLabel(war.nextParty))));
        }
        return ret;
    }
}
