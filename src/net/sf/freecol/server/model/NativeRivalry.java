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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Native nations as neighbours of each other (alpha 10, 2026-12-31, see
 * .codex/NATIVE_RIVALRY.md).
 *
 * They get in each other's way when their villages grow, and quarrel
 * about the hunt.  What comes of it follows the same rules as with
 * Europeans: the grudge ({@link NativeRelations}), the goals and wars
 * ({@link NativeStrategy}) and the treaties ({@link NativeDiplomacy}).
 */
public final class NativeRivalry {

    private static final Logger logger = Logger.getLogger(NativeRivalry.class.getName());

    /** How far around a village they miss the land of others, in tiles. */
    private static final int NEAR = 2;

    /**
     * What a tile of it weighs, and the most of all together: enough to
     * be displeased, not to be angry.
     */
    public static final int TILE = 40, HINDRANCE_MAX = 400;

    /** The same for who lives by the hunt, in %. */
    private static final int HUNTERS = 150;

    /** How fast they forget what neighbours did to them, in %. */
    static final int FEUD = 35;

    /** Who wants others gone agrees to a border one in so many times. */
    private static final int UNWILLING = 4;

    /** The chance of a quarrel for each level of the attitude, in %. */
    private static final int[] QUARREL = { 3, 6, 12, 20, 30 };

    /** One in how many quarrels somebody dies. */
    private static final int DEADLY = 4;

    /** One in how many others is blamed on somebody else. */
    private static final int MISTAKEN = 10;

    /** What they hold against each other for a quarrel, and for a death. */
    public static final int QUARREL_GRUDGE = 50, DEATH_GRUDGE = 200;

    /** The same for a raid on a village, and when a village falls. */
    public static final int RAID_GRUDGE = 150, VILLAGE_GRUDGE = 300;

    /** What a European gets off who brings two of them together. */
    public static final int GRATITUDE = 150;

    /** The most they hold against who gives arms to an enemy, at a time. */
    public static final int ARMS_GRUDGE = 100;

    /** How likely a friend helps, for each level of the attitude, in %. */
    private static final int[] FRIEND_HELPS = { 60, 40, 15, 0, 0 };

    /** Attacks within so many turns are one raid. */
    private static final int SAME_RAID = 5;

    /** What a brave takes at most. */
    private static final int LOOT = 50;

    /** A village with fewer people than this has nobody to lose. */
    private static final int FEW = 3;

    private NativeRivalry() {}


    // In each other's way

    /** Do they live by the hunt? */
    private static boolean areHunters(Player natives) {
        final NativeCharacter character = NativeCharacter.of(natives);
        return character == NativeCharacter.NOMAD
            || character == NativeCharacter.FUR_TRADER;
    }

    /**
     * How much are the other native nations in the way?
     *
     * @param natives The native {@code Player}.
     * @return Where the hindrance goes to, for each that is in the way.
     */
    static Map<Player, Integer> getHindrances(Player natives) {
        final Set<Tile> land = new HashSet<>();
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            for (Tile t : is.getTile().getSurroundingTiles(1, NEAR)) land.add(t);
        }
        final Map<Player, Integer> ret = new HashMap<>();
        for (Tile t : land) {
            final Player p = t.getOwner();
            if (t.isLand() && p != null && p != natives && p.isIndian()) {
                ret.merge(p, TILE, Integer::sum);
            }
        }
        for (Map.Entry<Player, Integer> e : ret.entrySet()) {
            int n = e.getValue();
            if (areHunters(natives)) n = n * HUNTERS / 100;
            n = Math.min(HINDRANCE_MAX, n);
            if (natives.hasBorderAgreement(e.getKey())) {
                n = n * NativeRelations.BORDER_LAND / 100;
            }
            e.setValue(n);
        }
        return ret;
    }

    /** How much is one other native nation in the way? */
    static int getHindrance(Player natives, Player other) {
        return getHindrances(natives).getOrDefault(other, 0);
    }

    /**
     * Two villages of different nations bartered: that makes for a
     * better understanding, for a while.
     *
     * @param a An {@code IndianSettlement}.
     * @param b The other one.
     * @param gives What the first gave.
     * @param gets What it got.
     */
    public static void bartered(IndianSettlement a, IndianSettlement b,
                                AbstractGoods gives, AbstractGoods gets) {
        if (a.getOwner() == b.getOwner()) return;
        final ChangeSet cs = new ChangeSet();
        NativeRelations.csCredit(a, b.getOwner(), false,
            NativeRelations.getCredit(a, a.getPriceToBuy(gets),
                GameOptions.ALARM_BONUS_SELL), cs);
        NativeRelations.csCredit(b, a.getOwner(), false,
            NativeRelations.getCredit(b, b.getPriceToBuy(gives),
                GameOptions.ALARM_BONUS_SELL), cs);
        ((ServerGame)a.getGame()).sendToAll(cs);
    }


    // Quarrels

    /** Is this one just hunting, or passing by? */
    private static boolean isOut(Unit u) {
        return u.hasTile() && u.getLocation() == u.getTile()
            && !u.getTile().hasSettlement() && !NativeLife.isMigrant(u)
            && !u.hasGoodsCargo();
    }

    /**
     * Hunters who come on the land of another nation can meet its people
     * there.
     *
     * @param natives The native {@code ServerPlayer} whose people are out.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csQuarrels(ServerPlayer natives, Random random, ChangeSet cs) {
        for (Unit u : new ArrayList<>(natives.getUnitSet())) {
            if (u.isDisposed() || !isOut(u)) continue;
            final Player other = u.getTile().getOwner();
            if (other == null || other == natives || !other.isIndian()
                || other.isDead() || !natives.hasContacted(other)
                || natives.atWarWith(other)
                || natives.getStance(other) == Stance.ALLIANCE) continue;
            final Unit local = findLocal(u.getTile(), other);
            if (local == null || randomInt(logger, "Quarrel", random, 100)
                >= QUARREL[other.getTension(natives).getLevel().ordinal()]) continue;
            csQuarrel(u, local, random, cs);
        }
    }

    /** Somebody who sees them there, one that is out too before others. */
    private static Unit findLocal(Tile tile, Player owner) {
        Unit ret = null;
        for (Tile t : tile.getSurroundingTiles(0, 1)) {
            for (Unit u : t.getUnitList()) {
                if (owner.owns(u) && isOut(u)) return u;
            }
            if (t.getSettlement() instanceof IndianSettlement
                && owner.owns(t.getSettlement())) {
                ret = first(t.getSettlement().getUnitList());
            }
        }
        return ret;
    }

    /**
     * A quarrel about the hunt.  Mostly the stranger is chased away, now
     * and then somebody dies.
     *
     * Public for the test suite.
     *
     * @param stranger The {@code Unit} on the land of others.
     * @param local One of those who live there.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csQuarrel(Unit stranger, Unit local, Random random,
                                 ChangeSet cs) {
        final Player guests = stranger.getOwner(), hosts = local.getOwner();
        final Tile tile = stranger.getTile();
        Unit dead = null;
        if (randomInt(logger, "Deadly", random, DEADLY) == 0) {
            dead = (isOut(local) && randomInt(logger, "Who", random, 2) == 0)
                ? local : stranger;
            final IndianSettlement home = dead.getHomeIndianSettlement();
            if (home != null && home.getOwnedUnitList().size() < FEW) dead = null;
        }
        csTell((dead == null) ? "nativeRivalry.quarrel"
            : "nativeRivalry.quarrel.dead", tile, guests, hosts, cs);
        NativeNews.csQuarrel(guests, hosts, dead, tile, cs);
        NativeNews.csQuarrel(hosts, guests, dead, tile, cs);
        if (dead == null) {
            Player blamed = guests;
            if (randomInt(logger, "Mistaken", random, MISTAKEN) == 0) {
                final List<Player> others = transform(guests.getGame()
                    .getLiveNativePlayerList(guests, hosts), p ->
                        isNeighbour(hosts, p) && !hosts.atWarWith(p));
                if (!others.isEmpty()) {
                    blamed = getRandomMember(logger, "Blame", others, random);
                }
            }
            NativeRelations.csDeed(hosts, blamed, QUARREL_GRUDGE,
                                   NativeDeed.HUNT, cs);
            NativeRelations.csDeed(guests, hosts, QUARREL_GRUDGE,
                                   NativeDeed.HUNT, cs);
            csChase(stranger, hosts, cs);
        } else {
            final Player victims = dead.getOwner(),
                others = (victims == hosts) ? guests : hosts;
            final Tile where = dead.getTile();
            NativeRelations.csDeed(victims, others, DEATH_GRUDGE,
                                   NativeDeed.KILLED, cs);
            NativeRelations.csDeed(others, victims, QUARREL_GRUDGE,
                                   NativeDeed.HUNT, cs);
            ((ServerUnit)dead).csRemove(See.perhaps().always(victims), where, cs);
            victims.invalidateCanSeeTiles();//+vis
            cs.add(See.perhaps(), where);
        }
        logger.info("Quarrel of " + guests.getName() + " and " + hosts.getName()
            + " at " + tile + ((dead == null) ? "" : ", a death of "
                + dead.getOwner().getName()));
    }

    /** The stranger leaves the land of the others, if he can. */
    private static void csChase(Unit stranger, Player hosts, ChangeSet cs) {
        final Tile from = stranger.getTile();
        final IndianSettlement home = stranger.getHomeIndianSettlement();
        Tile best = null;
        for (Tile t : from.getSurroundingTiles(1, 1)) {
            if (!t.isLand() || t.hasSettlement() || t.hasLostCityRumour()
                || hosts.owns(t)
                || (t.getFirstUnit() != null
                    && t.getFirstUnit().getOwner() != stranger.getOwner())) continue;
            if (best == null || (home != null
                    && t.getDistanceTo(home.getTile())
                        < best.getDistanceTo(home.getTile()))) best = t;
        }
        stranger.setMovesLeft(0);
        cs.add(See.perhaps(), from);
        if (best == null) return;
        final ServerPlayer owner = (ServerPlayer)stranger.getOwner();
        cs.add(See.only(owner),
               owner.collectNewTiles(best, stranger.getLineOfSight()));
        stranger.setLocation(best);//-vis
        owner.invalidateCanSeeTiles();//+vis
        cs.add(See.perhaps(), best);
    }


    // Raids and war

    /**
     * What a brave can carry of what is there: arms and horses first,
     * and then what there is most of.
     *
     * Public for the test suite.
     *
     * @param winner The {@code Unit} that takes it.
     * @param is The {@code IndianSettlement} he takes it from.
     * @return What it is, or null if there was nothing.
     */
    public static AbstractGoods loot(Unit winner, IndianSettlement is) {
        return loot(winner, is, 2);
    }

    private static AbstractGoods loot(Unit winner, IndianSettlement is, int share) {
        if (!winner.canCarryGoods() || !winner.hasSpaceLeft()
            || winner.isDisposed()) return null;
        GoodsType best = null;
        int most = 0;
        for (GoodsType gt : is.getSpecification().getStorableGoodsTypeList()) {
            final int n = is.getGoodsCount(gt) / share;
            if (n > 0 && (best == null
                    || (gt.getMilitary() && !best.getMilitary())
                    || (gt.getMilitary() == best.getMilitary() && n > most))) {
                best = gt;
                most = n;
            }
        }
        if (best == null) return null;
        final int amount = Math.min(most, LOOT);
        if (!winner.addGoods(best, amount)) return null;
        is.removeGoods(best, amount);
        logger.info(winner.getOwner().getName() + " take " + amount + " "
            + best.getSuffix() + " from " + is.getName());
        return new AbstractGoods(best, amount);
    }

    /** Everybody who is there takes something from a village that fell. */
    static void lootAll(Unit winner, IndianSettlement is) {
        loot(winner, is, 1);
        for (Tile t : is.getTile().getSurroundingTiles(1, 1)) {
            for (Unit u : t.getUnitList()) {
                if (u != winner && u.getOwner() == winner.getOwner()
                    && !NativeLife.isMigrant(u)) loot(u, is, 1);
            }
        }
    }

    /**
     * What natives hold against each other after a fight.
     *
     * @param attacker The attacking {@code ServerPlayer}.
     * @param defender The defending {@code ServerPlayer}.
     * @param won Did the attacker win?
     * @param village Was it at a village?
     * @param killed How many of the defenders were killed.
     * @param lost Did the village fall?
     * @param tile The {@code Tile} where it was.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csFought(ServerPlayer attacker, ServerPlayer defender,
                         boolean won, boolean village, int killed, boolean lost,
                         Tile tile, ChangeSet cs) {
        final boolean war = attacker.atWarWith(defender);
        final Grudge grudge = NativeRelations.getGrudge(defender, attacker);
        final int turn = tile.getGame().getTurn().getNumber();
        if (village && !war && none(grudge.getDeeds(), d ->
                d.getDeed() == NativeDeed.RAID && turn - d.getTurn() < SAME_RAID)) {
            // Once for all who came
            NativeRelations.csDeed(defender, attacker, RAID_GRUDGE,
                                   NativeDeed.RAID, cs);//+til
            csTell("nativeRivalry.raid", tile, attacker, defender, cs);
            logger.info(attacker.getName() + " raided " + defender.getName()
                + " at " + tile.getSettlement());
        }
        if (killed > 0) {
            NativeRelations.csDeed(defender, attacker, killed * DEATH_GRUDGE,
                                   NativeDeed.KILLED, cs);//+til
        }
        if (lost) {
            NativeRelations.addLasting(defender, attacker);
            NativeRelations.csDeed(defender, attacker, VILLAGE_GRUDGE,
                                   NativeDeed.VILLAGE, cs);//+til
        }
        // Who wins has settled a bit of the score
        NativeRelations.csDeed((won) ? attacker : defender,
            (won) ? defender : attacker, -Tension.TENSION_ADD_MINOR,
            NativeDeed.VICTORY, cs);//+til
    }

    /**
     * The land of a village that fell goes to the villages of the winner
     * that are near enough to use it, and the rest is free.
     *
     * @param winner The {@code ServerPlayer} who destroyed it.
     * @param tile The {@code Tile} where it was.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csTakeLand(ServerPlayer winner, Tile tile, ChangeSet cs) {
        for (IndianSettlement is : winner.getIndianSettlementList()) {
            if (is.getTile().getDistanceTo(tile) > 2 * NEAR) continue;
            final Set<Tile> free = new HashSet<>();
            for (Tile t : is.getTile().getSurroundingTiles(1, is.getRadius())) {
                if (t.isLand() && t.getOwner() == null) {
                    t.cacheUnseen();//+til
                    free.add(t);
                }
            }
            NativeLife.claimFree(winner, is);//-til
            cs.add(See.perhaps(), free);
        }
    }

    /** A village fell: that is news for who knows both nations. */
    static void csTellFallen(String name, boolean capital, Tile tile, Player loser,
                             Player winner, ChangeSet cs) {
        for (Player p : getHearers(tile, loser, winner)) {
            if (!p.hasContacted(loser) || !p.hasContacted(winner)) continue;
            cs.addMessage(p,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 (capital) ? "nativeRivalry.fallen.capital"
                                     : "nativeRivalry.fallen",
                                 (p.hasExplored(tile)) ? tile : winner,
                                 winner.getNation())
                    .addName("%settlement%", name)
                    .addStringTemplate("%nation%", loser.getNationLabel())
                    .addStringTemplate("%other%", winner.getNationLabel()));
        }
    }


    // Treaties

    /** What two native nations can agree on. */
    public static enum Pact { PEACE, BORDER, FRIENDSHIP }

    private static int getChance(Player natives, Player other, Pact pact) {
        switch (pact) {
        case PEACE:
            return NativeDiplomacy.getPeaceChance(natives, other, 0);
        case BORDER:
            return NativeDiplomacy.getBorderChance(natives, other)
                / ((wantsGone(natives, other)) ? UNWILLING : 1);
        default:
            return (natives.getNativeFriend() != null
                || natives.hasBeenBetrayedBy(other)) ? 0
                : NativeDiplomacy.getAllianceChance(natives, other);
        }
    }

    private static boolean wantsGone(Player natives, Player other) {
        final NativeAim aim = natives.getAim();
        return aim.is(NativeAim.Goal.PUSH, other)
            || aim.is(NativeAim.Goal.REVENGE, other);
    }

    /**
     * Would a nation agree to a treaty with another one?
     *
     * Public for the test suite.
     *
     * @param natives The native {@code Player}.
     * @param other The other native {@code Player}.
     * @param pact The {@code Pact}.
     * @return True if so.
     */
    public static boolean wants(Player natives, Player other, Pact pact) {
        return NativeDiplomacy.getMood(natives, other)
            <= getChance(natives, other, pact);
    }

    /**
     * What would natives propose to another nation now?
     *
     * @param natives The native {@code Player}.
     * @param other The other native {@code Player}.
     * @return The {@code Pact}, or null if there is no reason for one.
     */
    public static Pact getProposal(Player natives, Player other) {
        if (!other.hasSettlements()
            || !natives.hasContacted(other)) return null;
        if (NativeDiplomacy.isFighting(natives, other)) {
            return (wants(natives, other, Pact.PEACE)) ? Pact.PEACE : null;
        }
        if (!isNeighbour(natives, other)) return null;
        switch (natives.getTension(other).getLevel()) {
        case DISPLEASED: case ANGRY:
            // Who wants them gone does not make it up with them
            return (!natives.hasBorderAgreement(other)
                && !wantsGone(natives, other)
                && wants(natives, other, Pact.BORDER)) ? Pact.BORDER : null;
        case HAPPY: case CONTENT:
            final NativeAim.Goal goal = natives.getAim().getGoal();
            return (natives.getStance(other) == Stance.PEACE
                && (goal == NativeAim.Goal.GUARD || goal == NativeAim.Goal.TRADE
                    || natives.getCommonEnemy(other) != null)
                && wants(natives, other, Pact.FRIENDSHIP)) ? Pact.FRIENDSHIP : null;
        default:
            return null;
        }
    }

    /**
     * Propose a treaty to another nation, which answers at once.
     *
     * @param natives The native {@code ServerPlayer}.
     * @param other The other native {@code ServerPlayer}.
     * @param pact The {@code Pact}.
     * @return True if they agreed.
     */
    public static boolean propose(ServerPlayer natives, ServerPlayer other,
                                  Pact pact) {
        final boolean possible = natives.hasContacted(other)
            && !(pact == Pact.BORDER && natives.atWarWith(other));
        if (possible && NativePlay.isPlayed(other)) { // Somebody has to say so
            final ChangeSet cs = new ChangeSet();
            NativeQuestion.csAsk(other, natives, NativeQuestion.Kind.TREATY,
                other, null, StringTemplate.template("nativeQuestion.treaty."
                        + pact.toString().toLowerCase(java.util.Locale.US))
                    .addStringTemplate("%nation%", natives.getNationLabel()),
                (yes, result) -> {
                    if (yes && !natives.isDead()) {
                        csAgree(natives, other, pact, result);
                    }
                    if (!natives.isAI()) {
                        result.addMessage(natives, new ModelMessage(
                                ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                (yes) ? "nativeQuestion.answer.treaty"
                                    : "nativeQuestion.answer.treaty.no",
                                other, other.getNation())
                            .addStringTemplate("%nation%", other.getNationLabel()));
                    }
                }, cs);
            ((ServerGame)natives.getGame()).sendToAll(cs);
            return false;
        }
        final boolean ret = possible && wants(other, natives, pact);
        logger.info(other.getName() + ((ret) ? " agree to " : " refuse ") + pact
            + " of " + natives.getName());
        if (!ret) return false;
        final ChangeSet cs = new ChangeSet();
        csAgree(natives, other, pact, cs);
        ((ServerGame)natives.getGame()).sendToAll(cs);
        return true;
    }

    private static void csAgree(ServerPlayer natives, ServerPlayer other,
                                Pact pact, ChangeSet cs) {
        switch (pact) {
        case PEACE:
            csPeace(natives, other, cs);
            break;
        case BORDER:
            natives.csSetBorderAgreement(other, true, null, cs);
            break;
        default:
            natives.csChangeStance(Stance.ALLIANCE, other, true, cs);//+til
            break;
        }
    }

    /** Peace, and not again for what this was about. */
    private static void csPeace(ServerPlayer a, ServerPlayer b, ChangeSet cs) {
        a.csChangeStance(Stance.PEACE, b, true, cs);//+til
        for (Player p : new Player[] { a, b }) {
            final Grudge grudge = NativeRelations.getGrudge(p, (p == a) ? b : a);
            grudge.setCovered(grudge.getValue());
        }
    }

    /**
     * A European brought two nations together: both are grateful.
     *
     * @param natives A native {@code ServerPlayer}.
     * @param enemy The other one.
     * @param mediator The European {@code ServerPlayer}.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csMediate(ServerPlayer natives, ServerPlayer enemy,
                          ServerPlayer mediator, ChangeSet cs) {
        csPeace(natives, enemy, cs);//+til
        for (Player p : new Player[] { natives, enemy }) {
            NativeRelations.csDeed(p, mediator, -GRATITUDE,
                                   NativeDeed.MEDIATED, cs);//+til
        }
        cs.addMessage(mediator,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "nativeRivalry.mediated", natives,
                             natives.getNation())
                .addStringTemplate("%nation%", natives.getNationLabel())
                .addStringTemplate("%other%", enemy.getNationLabel()));
        logger.info(mediator.getName() + " makes peace between "
            + natives.getName() + " and " + enemy.getName());
    }

    /**
     * Ask a befriended nation for help in a war.  It does not go along
     * by itself.
     *
     * @param natives The native {@code ServerPlayer}.
     * @param friend The {@code ServerPlayer} that is asked.
     * @param enemy The attacker.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return True if they help.
     */
    static boolean csAskFriend(ServerPlayer natives, ServerPlayer friend,
                               Player enemy, Random random, ChangeSet cs) {
        if (NativePlay.isPlayed(friend) && !friend.atWarWith(enemy)) {
            return NativeQuestion.csAsk(friend, natives, NativeQuestion.Kind.HELP,
                enemy, null, StringTemplate.template("nativeQuestion.help")
                    .addStringTemplate("%nation%", natives.getNationLabel())
                    .addStringTemplate("%enemy%", enemy.getNationLabel()),
                (yes, result) ->
                    csFriend(natives, friend, enemy, yes, result), cs);
        }
        final int cost = InciteTradeItem.inciteCost(friend, natives, enemy),
            chance = (cost < 0) ? 0 : NativeStrategy.adjustIncite(friend, enemy,
                FRIEND_HELPS[friend.getTension(natives).getLevel().ordinal()]);
        final boolean ret = friend.atWarWith(enemy)
            || randomInt(logger, "Friend helps", random, 100) < chance;
        csFriend(natives, friend, enemy, ret, cs);//+til
        return ret;
    }

    private static void csFriend(ServerPlayer natives, ServerPlayer friend,
                                 Player enemy, boolean ret, ChangeSet cs) {
        if (ret) {
            if (!friend.atWarWith(enemy)) {
                friend.csChangeStance(Stance.WAR, enemy, true, cs);//+til
            }
            NativeRelations.csDeed(natives, friend, -Tension.TENSION_ADD_MAJOR,
                                   NativeDeed.HELP, cs);//+til
        } else {
            NativeRelations.csDeed(natives, friend, NativeHelp.REFUSED,
                                   NativeDeed.REFUSED_HELP, cs);//+til
        }
        logger.info(friend.getName() + ((ret) ? " helps " : " refuses ")
            + natives.getName() + " against " + enemy.getName());
    }

    /**
     * A European brings arms or horses to natives that are at war with
     * others.  Half of the time those hear of it.
     *
     * @param natives The native {@code Player} that gets them.
     * @param giver The European {@code Player}.
     * @param goods What they get.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csArmed(Player natives, Player giver,
                        java.util.Collection<? extends AbstractGoods> goods,
                        ChangeSet cs) {
        final int arms = sum(goods, g -> g.getType().getMilitary(),
                             AbstractGoods::getAmount);
        if (arms <= 0 || !giver.isEuropean()) return;
        for (Player p : natives.getGame().getLiveNativePlayerList(natives)) {
            if (!natives.atWarWith(p) || !p.hasContacted(giver)
                || !isHeard(natives, p, giver)) continue;
            NativeRelations.csDeed(p, giver, Math.min(ARMS_GRUDGE, arms),
                                   NativeDeed.ARMS, cs);//+til
            NativeNews.csTell(p, "arms", giver, null, null, cs)
                .addStringTemplate("%other%", natives.getNationLabel());
            cs.addMessage(giver,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "nativeRivalry.armed", p, p.getNation())
                    .addStringTemplate("%nation%", p.getNationLabel())
                    .addStringTemplate("%other%", natives.getNationLabel()));
        }
    }

    /** Fixed for a turn, so that there is no use in trying again. */
    private static boolean isHeard(Player natives, Player enemy, Player giver) {
        final int h = (natives.getId() + enemy.getId() + giver.getId() + "|"
            + natives.getGame().getTurn().getNumber()).hashCode() * 0x9E3779B1;
        return (h >>> 9 & 1) == 0;
    }

    /** Do they live near each other, and know it? */
    static boolean isNeighbour(Player natives, Player other) {
        return natives.hasContacted(other)
            && any(natives.getIndianSettlementList(), is ->
                any(other.getIndianSettlementList(), s ->
                    s.getTile().getDistanceTo(is.getTile()) <= NativeStrategy.REACH));
    }

    /** Who takes an interest in what two nations do: any person, not them. */
    private static List<Player> getHearers(Tile tile, Player a, Player b) {
        return transform(tile.getGame().getLivePlayerList(a, b),
            p -> p.isEuropean() || NativePlay.isPlayed(p));
    }

    /** Tell the others who see it happen. */
    static void csTell(String key, Tile tile, Player a, Player b, ChangeSet cs) {
        for (Player p : getHearers(tile, a, b)) {
            if (!p.canSee(tile) || !p.hasContacted(a) || !p.hasContacted(b)) continue;
            cs.addMessage(p,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 key, tile, a.getNation())
                    .addStringTemplate("%nation%", a.getNationLabel())
                    .addStringTemplate("%other%", b.getNationLabel()));
        }
    }
}
