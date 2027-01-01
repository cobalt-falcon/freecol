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
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Annoyance;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.FeatureContainer;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * What natives think of another player (alpha 4, 2026-12-28, see
 * .codex/NATIVE_RELATIONS.md).
 *
 * There are two measures.  The {@link Annoyance} of a settlement is how
 * much the neighbour bothers it now; the {@link Grudge} of the nation is
 * what it holds against the player for its deeds.  Together they are the
 * attitude of the settlement, which is all a player gets to see of it.
 * The attitude of the nation is that of its capital, where the chief is.
 *
 * Settlements raid; the nation decides on war and peace.
 *
 * Among each other natives have the grudge too, and one hindrance for
 * all villages instead of the annoyance of each (alpha 10, see
 * {@link NativeRivalry}).
 */
public final class NativeRelations {

    private static final Logger logger = Logger.getLogger(NativeRelations.class.getName());

    /** How heavy a person, or a point of strength, weighs. */
    public static final int POINT = 25;

    /** The most a neighbour can weigh. */
    public static final int LOAD_MAX = 900;

    /** How far beyond its land a settlement looks. */
    private static final int LOOK_BEYOND = 2;

    /** Points for a settlement or a tile, and a level of a fort. */
    private static final int PLACE = 2, FORT = 6;

    /** Credit in % of the worth of trade, and the most there can be. */
    public static final int TRADE_MAX = 200, GIFT_MAX = 300;

    /** Above this attitude the nation goes to war. */
    public static final int WAR_ATTITUDE = Tension.Level.HATEFUL.getLimit()
        + Tension.DELTA;

    /** Grudge that is sure to mean war, whatever is forgotten in a turn. */
    private static final int WAR_GRUDGE = WAR_ATTITUDE + 40;

    /** How much land matters with a border agreement, and a raid, in %. */
    static final int BORDER_LAND = 75, BORDER_RAID = 75;

    /** The chance that angry people of an ally raid, a part of the usual. */
    private static final int ALLY_RAID = 3;

    /** The part of the grudge for a lost village that never wears off. */
    public static final int LASTING_VILLAGE = 150;

    /** What a neighbour is like for a settlement. */
    public static final class Load {

        /** What it is made of, in attitude, before anything is applied. */
        public int people, land, soldiers, forts;

        /** What applies, in %. */
        public int treaty = 100, strength = 100, temper = 100, mission = 100,
            other = 100;

        /** What a road takes off. */
        public int road;

        /** Where it leads. */
        public int total;

        /** Is there anything at all? */
        public boolean isEmpty() {
            return people + land + soldiers + forts == 0;
        }

        private void sum() {
            final double troops = (this.soldiers + this.forts) * this.treaty / 100.0;
            final double all = (this.people + this.land + troops)
                * this.strength / 100.0 * this.temper / 100.0
                * this.mission / 100.0 * this.other / 100.0;
            this.total = Math.max(0, Math.min(LOAD_MAX,
                    (int)Math.round(all) - this.road));
        }

        /** What is worst, as the end of a message key. */
        private String getWorst() {
            final int s = this.soldiers * this.treaty / 100,
                f = this.forts * this.treaty / 100,
                most = Math.max(Math.max(this.people, this.land), Math.max(s, f));
            return (most == this.land) ? "land" : (most == this.people) ? "people"
                : (most == s) ? "soldiers" : "fort";
        }
    }

    private NativeRelations() {}


    /** Does this apply?  To what natives think of anybody else. */
    public static boolean applies(Player natives, Player other) {
        return natives != null && other != null && natives != other
            && natives.isIndian() && (other.isEuropean() || other.isIndian());
    }

    private static int now(Player player) {
        return player.getGame().getTurn().getNumber();
    }

    static IndianSettlement getCapital(Player natives) {
        final List<IndianSettlement> all = natives.getIndianSettlementList();
        final IndianSettlement capital = find(all, IndianSettlement::isCapital);
        // Without one, the chief lives where most people are
        return (capital != null) ? capital : maximize(all,
            java.util.Comparator.comparingInt((IndianSettlement is) ->
                is.getOwnedUnitList().size()));
    }


    // What it is made of

    /**
     * How threatening a unit looks to a native settlement nearby: its
     * strength in an attack, with the arms it carries.  Ships stay at
     * sea, and scouts come to talk.
     *
     * @param unit The {@code Unit}.
     * @return The strength, zero if the unit is no threat.
     */
    public static int getMenace(Unit unit) {
        if (unit.isNaval() || !unit.isOffensiveUnit()
            || unit.hasAbility(Ability.SPEAK_WITH_CHIEF)) return 0;
        final Turn turn = unit.getGame().getTurn();
        return Math.round(FeatureContainer.applyModifiers(
            (float)unit.getType().getBaseOffence(), turn,
            unit.getCombatModifiers(Modifier.OFFENCE, unit.getType(), turn)));
    }

    /** How strong is a settlement: its people, and their arms. */
    public static int getStrength(IndianSettlement is) {
        return is.getOwnedUnitList().size()
            + sum(is.getOwnedUnitList(), NativeRelations::getMenace);
    }

    /** Some settlements are more easily annoyed than others, 85 to 115%. */
    private static int getTemper(IndianSettlement is) {
        final int h = is.getId().hashCode() * 0x9E3779B1;
        return 85 + (h >>> 8) % 31;
    }

    /** How much do troops matter, given the treaties?  In %. */
    private static int getTreaty(Player natives, Player other) {
        switch (natives.getStance(other)) {
        case WAR: case CEASE_FIRE:
            return 100;
        case ALLIANCE:
            return 10;
        default:
            return (any(natives.getGame().getLivePlayerList(natives, other),
                    p -> natives.atWarWith(p) && other.atWarWith(p))) ? 20 : 50;
        }
    }

    /**
     * What are the neighbours of a settlement like?
     *
     * @param is The {@code IndianSettlement}.
     * @param players The European {@code Player}s to look for.
     * @return The {@code Load} of each.
     */
    public static Map<Player, Load> getLoads(IndianSettlement is,
                                             Collection<? extends Player> players) {
        final Player natives = is.getOwner();
        final Map<Player, Load> loads = new HashMap<>();
        for (Player p : players) loads.put(p, new Load());

        for (Tile tile : is.getTile()
                 .getSurroundingTiles(is.getRadius() + LOOK_BEYOND)) {
            final Colony colony = tile.getColony();
            if (tile.getSettlement() instanceof Fort) {
                final Fort fort = (Fort)tile.getSettlement();
                final Load load = loads.get(fort.getOwner());
                final int near = (is.getTile().getDistanceTo(tile)
                    <= is.getRadius() + 1) ? 2 : 1;
                if (load != null) load.forts += FORT * fort.getLevel() * near;
            }
            for (Unit u : tile.getUnitList()) {
                final Load load = loads.get(u.getOwner());
                if (load != null) load.soldiers += getMenace(u);
            }
            if (colony != null) {
                final Load load = loads.get(colony.getOwner());
                if (load == null) continue;
                load.land += PLACE;
                load.people += colony.getUnitCount();
            } else if (tile.getOwningSettlement() != null) {
                final Load load = loads.get(tile.getOwningSettlement().getOwner());
                if (load != null) load.land += PLACE;
            }
        }

        final NativeCharacter character = NativeCharacter.of(natives);
        final int strength = Math.max(50, 150 - 10 * getStrength(is)),
            influence = is.getSpecification().getInteger(GameOptions.MISSION_INFLUENCE);
        final Turn turn = is.getGame().getTurn();
        for (Map.Entry<Player, Load> e : loads.entrySet()) {
            final Player player = e.getKey();
            final Load load = e.getValue();
            if (load.isEmpty()) continue;
            // Who promised to stay where he is, is less of a worry
            load.land *= POINT * character.getLandPercent() / 100;
            if (natives.hasBorderAgreement(player)) {
                load.land = load.land * BORDER_LAND / 100;
            }
            // Every people has its sore spot
            load.people *= POINT * character.getPeoplePercent() / 100;
            load.soldiers *= POINT * character.getTroopsPercent() / 100;
            load.forts *= POINT * character.getTroopsPercent() / 100;
            load.treaty = getTreaty(natives, player);
            load.strength = strength;
            load.temper = getTemper(is);
            if (is.hasMissionary(player)) {
                final int expert = (is.getMissionary()
                    .hasAbility(Ability.EXPERT_MISSIONARY)) ? 2 : 1;
                load.mission = Math.max(0, 100 + influence * 5 * expert / 2);
            }
            // Pocahontas, or a nation that gets along with natives
            load.other = Math.round(character.getAngerPercent()
                * player.apply(100f, turn, Modifier.NATIVE_ALARM_MODIFIER) / 100f);
            if (!natives.atWarWith(player)
                && is.isLinkedToColonyOf(player)) {
                load.road = RoadNetwork.GOODWILL * POINT;
            }
            load.sum();
        }
        return loads;
    }


    // What it comes to

    /**
     * Get what the natives hold against a player, and make that up for a
     * game from before it was kept: the situation explains a part of how
     * angry they are, and the rest is the grudge.
     */
    static Grudge getGrudge(Player natives, Player player) {
        Grudge ret = natives.getGrudge(player);
        if (ret != null) return ret;
        final int before = Tension.toAttitude(natives.getTension(player).getValue());
        if (player.isIndian()) { // No more than that among natives
            ret = new Grudge();
            if (before > 0) ret.add(NativeDeed.OLD, now(natives), before);
            natives.setGrudge(player, ret);
            return ret;
        }
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            final Annoyance a = getAnnoyance(is, player);
            a.setLoad(getLoads(is, Collections.singletonList(player))
                .get(player).total);
        }
        final IndianSettlement capital = getCapital(natives);
        final int rest = before - ((capital == null) ? 0
            : getAnnoyance(capital, player).getValue(now(natives)));
        ret = new Grudge();
        if (rest > 0) ret.add(NativeDeed.OLD, now(natives), rest);
        natives.setGrudge(player, ret);
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            getAnnoyance(is, player).setLevel(getLevel(getAttitude(is, player)));
        }
        return ret;
    }

    static Annoyance getAnnoyance(IndianSettlement is, Player player) {
        if (player.isIndian()) {
            return getGrudge(is.getOwner(), player).getHindrance();
        }
        Annoyance ret = is.getAnnoyance(player);
        if (ret == null) is.setAnnoyance(player, ret = new Annoyance());
        return ret;
    }

    private static int getLevel(int attitude) {
        return new Tension(Tension.fromAttitude(attitude)).getLevel().ordinal();
    }

    /**
     * What do the people of a settlement think of a player?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @return Their attitude, 0 to 1100.
     */
    public static int getAttitude(IndianSettlement is, Player player) {
        final int grudge = getGrudge(is.getOwner(), player).getValue();
        final Annoyance a = (player.isIndian()) ? getAnnoyance(is, player)
            : is.getAnnoyance(player);
        return Math.max(0, Math.min(Tension.TENSION_MAX,
                grudge + ((a == null) ? 0 : a.getValue(now(player)))));
    }

    /**
     * What does a nation think of a player?  What they think in the
     * capital.
     *
     * @param natives The native {@code Player}.
     * @param player The European {@code Player}.
     * @return Their attitude, 0 to 1100.
     */
    public static int getAttitude(Player natives, Player player) {
        final IndianSettlement capital = getCapital(natives);
        return (capital == null) ? getGrudge(natives, player).getValue()
            : getAttitude(capital, player);
    }

    /**
     * Bring the tension that everybody sees up to date.
     *
     * +til: Handles tile visibility changes.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player}.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csUpdate(Player natives, Player player, ChangeSet cs) {
        final Tension tension = natives.getTension(player);
        final Tension.Level old = tension.getLevel();
        tension.setValue(Tension.fromAttitude(getAttitude(natives, player)));
        if (tension.getLevel() != old) cs.add(See.only(player), natives);

        final boolean contact = natives.hasContacted(player);
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            if (!contact && !is.hasContacted(player)) continue;
            ((ServerIndianSettlement)is).csSetAlarm(player,
                Tension.fromAttitude(getAttitude(is, player)), cs);//+til
        }
    }

    /**
     * A new settlement has an opinion of everybody the nation has met.
     *
     * -til: Before it is on the map for others.
     *
     * @param is The new {@code IndianSettlement}.
     */
    public static void begin(IndianSettlement is) {
        for (Player p : is.getGame().getLivePlayerList(is.getOwner())) {
            is.setAlarm(p, new Tension((applies(is.getOwner(), p))
                    ? Tension.fromAttitude(getAttitude(is, p))
                    : Tension.Level.CONTENT.getLimit()));//-til
        }
    }


    // What changes it

    /**
     * A player did something the whole nation will remember.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player}.
     * @param amount How bad it is, below zero if it is good.
     * @param deed What.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csDeed(Player natives, Player player, int amount,
                              NativeDeed deed, ChangeSet cs) {
        final Grudge grudge = getGrudge(natives, player);
        if (amount > 0) {
            amount = amount * NativeCharacter.of(natives).getAngerPercent() / 100;
        }
        if (amount == 0) return;
        grudge.add(deed, now(natives), amount);
        logger.fine(natives.getName() + " hold " + grudge.getValue()
            + " against " + player.getName() + ", " + deed + " " + amount);
        csUpdate(natives, player, cs);
    }

    /**
     * A player did something at a settlement: half of it the nation will
     * remember, the other half is a scare for the settlement.  In the
     * capital it is all remembered, and what other natives do too.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @param amount How bad it is.
     * @param deed What.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csDeed(IndianSettlement is, Player player, int amount,
                              NativeDeed deed, ChangeSet cs) {
        getGrudge(is.getOwner(), player); // Make sure it is there
        final int all = (is.isCapital() || player.isIndian()) ? amount
            : amount / 2;
        if (all < amount) {
            getAnnoyance(is, player).addScare((amount - all)
                * NativeCharacter.of(is.getOwner()).getAngerPercent() / 100);
        }
        csDeed(is.getOwner(), player, all, deed, cs);
    }

    /**
     * A settlement got something out of having this neighbour.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @param gift True for a gift, false for trade.
     * @param amount How much credit that gives.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csCredit(IndianSettlement is, Player player,
                                boolean gift, int amount, ChangeSet cs) {
        final Player natives = is.getOwner();
        getGrudge(natives, player); // Make sure it is there
        final int percent = NativeCharacter.of(natives).getCreditPercent();
        getAnnoyance(is, player).addCredit(now(natives), gift,
            amount * percent / 100, ((gift) ? GIFT_MAX : TRADE_MAX) * percent / 100);
        if (gift) NativeStrategy.relieve(natives, player);
        csUpdate(natives, player, cs);
    }

    /**
     * How much credit does trade give?
     *
     * @param worth What the goods are worth to them.
     * @param option The game option with the share of it.
     */
    public static int getCredit(IndianSettlement is, double worth, String option) {
        return (int)Math.round(worth * is.getSpecification()
            .getPercentage(option) / 200.0);
    }

    /**
     * Make sure the nation goes to war with a player when it can.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code Player}.
     * @param least What it adds at least.
     * @param deed Why.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csSetAgainst(Player natives, Player player, int least,
                                    NativeDeed deed, ChangeSet cs) {
        final int more = Math.max(least,
            WAR_GRUDGE - getGrudge(natives, player).getValue()),
            percent = NativeCharacter.of(natives).getAngerPercent();
        csDeed(natives, player, (more * 100 + percent - 1) / percent, deed, cs);
    }

    /**
     * A player violated a burial ground.  It means war, and that makes
     * them hateful enough: it counts once, but they remember the graves.
     *
     * @param natives The native {@code Player}.
     * @param player The {@code ServerPlayer}.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csBurial(Player natives, ServerPlayer player, ChangeSet cs) {
        NativeNews.csTell(natives, "burial", player, null, null, cs);
        if (player.csChangeStance(Stance.WAR, natives, true, cs)) {//+til
            getGrudge(natives, player).rename(NativeDeed.WAR, NativeDeed.BURIAL,
                                              now(natives));
        } else {
            ((ServerPlayer)natives).csModifyTension(player,
                Tension.Level.HATEFUL.getLimit(), NativeDeed.BURIAL, cs);//+til
        }
    }

    /** Forget what the player did, and how it was until now. */
    public static void csForget(Player natives, Player player, ChangeSet cs) {
        getGrudge(natives, player).clear();
        clearAnnoyance(natives, player);
        csUpdate(natives, player, cs);
    }

    private static void clearAnnoyance(Player natives, Player player) {
        if (player.isIndian()) return; // The land is still gone
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            getAnnoyance(is, player).clear();
        }
    }

    /** People were driven from their village: some of it will last. */
    static void addLasting(Player natives, Player player) {
        final Grudge grudge = getGrudge(natives, player);
        grudge.setLasting(grudge.getLasting() + LASTING_VILLAGE);
    }

    /**
     * The capital is burnt: the nation gives itself up.  Half of what
     * they held against the player is settled with that, but not what
     * they never forget.
     *
     * @param held What they held against him until now.
     */
    static void csSurrender(Player natives, Player player, int held,
                            ChangeSet cs) {
        final Grudge grudge = getGrudge(natives, player);
        final int more = Tension.TENSION_ADD_MAJOR
            * NativeCharacter.of(natives).getAngerPercent() / 100;
        grudge.add(NativeDeed.VILLAGE, now(natives), more);
        addLasting(natives, player);
        grudge.settle(Math.min(Tension.TENSION_MAX, held + more) / 2);
        clearAnnoyance(natives, player);
        csUpdate(natives, player, cs);
    }

    /**
     * A new player takes over from another one, as a new state does.
     *
     * @param natives The native {@code Player}.
     * @param from The {@code Player} they know.
     * @param to The new {@code Player}.
     */
    public static void inherit(Player natives, Player from, Player to) {
        natives.setGrudge(to, getGrudge(natives, from).copy());
    }


    // War and peace

    /**
     * What do the natives want with a player?  The situation can make
     * them hateful, but they only go to war if there is something they
     * hold against the player, and only that keeps a war going.
     *
     * @param natives The native {@code Player}.
     * @param player The European {@code Player}.
     * @return The {@code Stance} they want.
     */
    public static Stance getStance(Player natives, Player player) {
        final Stance stance = natives.getStance(player);
        final int grudge = getGrudge(natives, player).getValue();
        switch (stance) {
        case WAR:
            return (grudge <= Tension.CEASE_FIRE_GRUDGE
                && !NativeStrategy.isYoungWar(natives, player))
                ? Stance.CEASE_FIRE : stance;
        case CEASE_FIRE:
            // What never wears off does not stand in the way of peace
            if (grudge - getGrudge(natives, player).getLasting()
                <= Tension.PEACE_GRUDGE) return Stance.PEACE;
            // Not again for what the last war was about
            if (grudge <= Tension.CEASE_FIRE_GRUDGE) return stance;
            // Fall through
        case PEACE: case ALLIANCE:
            // Nor for what they made a treaty about
            return (grudge > getGrudge(natives, player).getCovered()
                && getAttitude(natives, player) > WAR_ATTITUDE)
                ? Stance.WAR : stance;
        default:
            return stance;
        }
    }

    // The mood

    /**
     * What a settlement does about its attitude, with the chance of it
     * for each level of the attitude, in %.
     */
    public static enum Effect {
        RAID(true, 1, 4, 15, 60, 90),
        TRIBUTE(true, 2, 10, 60, 100, 100),
        KILL_SCOUT(true, 0, 5, 15, 30, 90),
        GIFT(false, 100, 35, 5, 0, 0),
        BARTER(false, 100, 90, 50, 10, 0),
        RECEIVE_TRADER(false, 100, 100, 90, 35, 5),
        ACCEPT_MISSIONARY(false, 100, 95, 75, 25, 5),
        TEACH(false, 100, 100, 90, 35, 5);

        private final boolean bad;
        private final int[] chances;

        private Effect(boolean bad, int... chances) {
            this.bad = bad;
            this.chances = chances;
        }

        /** The chance for a level of the attitude, in %. */
        int getChance(int level) { return this.chances[level]; }
    }

    /** How much more likely they attack an easy prize, a factor. */
    private static final int TEMPTATION = 3;

    /** How many turns a mood lasts. */
    public static final int MOOD_TURNS = 5;

    /** @return The mood of a village, also if it never thought of them. */
    public static Tension.Level getLevel(IndianSettlement is, Player player) {
        final Tension alarm = is.getAlarm(player);
        return (alarm == null) ? Tension.Level.HAPPY : alarm.getLevel();
    }

    /** The number of a mood.  They do not all change in the same turn. */
    private static int getMoodNumber(IndianSettlement is, int turn) {
        return (turn + (is.getId().hashCode() & 0xFFFF) % MOOD_TURNS) / MOOD_TURNS;
    }

    /**
     * The mood of a settlement towards a player, for a few turns.  All it
     * does follows from the same mood: who sends the trader away is also
     * the first to raid.  It is fixed for the game, so that there is no
     * use in trying again.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The European {@code Player}.
     * @return The mood, from 1 (the best) to 100 (the worst).
     */
    public static int getMood(IndianSettlement is, Player player) {
        final java.util.UUID uuid = is.getGame().getUUID();
        int h = (uuid == null) ? 0 : uuid.hashCode();
        h = h * 31 + is.getId().hashCode();
        h = h * 31 + player.getId().hashCode();
        h = h * 31 + getMoodNumber(is, now(player));
        h = (h ^ (h >>> 16)) * 0x85EBCA6B;
        h = (h ^ (h >>> 13)) * 0xC2B2AE35;
        return 1 + ((h ^ (h >>> 16)) >>> 1) % 100;
    }

    /**
     * The chance that a settlement does something, in %.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The European {@code Player}.
     * @param effect What it might do.
     * @return The chance.
     */
    public static int getChance(IndianSettlement is, Player player,
                                Effect effect) {
        final Player natives = is.getOwner();
        final Tension.Level level = getLevel(is, player);
        final int chance = effect.getChance(level.ordinal());
        if (effect != Effect.RAID) {
            return NativeStrategy.adjust(natives, player, effect, chance);
        }
        int ret = Math.min(100, Math.round(chance / 100f
                * NativeCharacter.of(natives).getRaidPercent()));
        if (natives.getStance(player) == Stance.ALLIANCE) {
            // Only those who are angry, whatever the chief agreed to
            ret = (level.compareTo(Tension.Level.ANGRY) < 0) ? 0 : ret / ALLY_RAID;
        }
        if (natives.hasBorderAgreement(player)) ret = ret * BORDER_RAID / 100;
        return NativeStrategy.adjust(natives, player, effect, ret);
    }

    /**
     * Is a settlement in the mood for something?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The European {@code Player}.
     * @param effect What it might do.
     * @return True if so.
     */
    public static boolean will(IndianSettlement is, Player player,
                               Effect effect) {
        return isInMood(is, player, effect, getChance(is, player, effect));
    }

    /**
     * Is a settlement in the mood for something with this chance?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The European {@code Player}.
     * @param effect What it might do.
     * @param chance The chance, in %.
     * @return True if so.
     */
    public static boolean isInMood(IndianSettlement is, Player player,
                                   Effect effect, int chance) {
        final int mood = getMood(is, player);
        return (effect.bad) ? mood > 100 - chance : mood <= chance;
    }

    /**
     * Would a native that attacks a player do so on his own account,
     * without a war and without his settlement being angry?
     *
     * @param unit The native {@code Unit}.
     * @param other The {@code Player}.
     * @return True if so.
     */
    public static boolean isLoner(Unit unit, Player other) {
        final Player natives = unit.getOwner();
        final IndianSettlement home = unit.getHomeIndianSettlement();
        return home != null && other.isEuropean() && natives.isIndian()
            && !natives.atWarWith(other)
            && getLevel(home, other).compareTo(Tension.Level.DISPLEASED) <= 0;
    }

    /**
     * Will a native attack a player?  In a war, or when the people of its
     * settlement go on a raid.  If those are not angry it is only one of
     * them, once in a mood.
     *
     * @param unit The native {@code Unit}.
     * @param other The {@code Player}.
     * @return True if so.
     */
    public static boolean isHostile(Unit unit, Player other) {
        return isHostile(unit, other, 1);
    }

    private static boolean isHostile(Unit unit, Player other, int temptation) {
        final Player natives = unit.getOwner();
        if (natives.atWarWith(other)) return true;
        if (!other.isEuropean()) return false;
        final IndianSettlement home = unit.getHomeIndianSettlement();
        if (home == null) {
            return natives.getTension(other).getLevel()
                .compareTo(Tension.Level.DISPLEASED) > 0;
        }
        if (!natives.hasContacted(other)
            || !isInMood(home, other, Effect.RAID, Math.min(100, temptation
                    * getChance(home, other, Effect.RAID)))) return false;
        if (!isLoner(unit, other)) return true;
        final Annoyance a = home.getAnnoyance(other);
        return a == null || a.getRaidTurn() < 0
            || getMoodNumber(home, a.getRaidTurn())
                != getMoodNumber(home, now(other));
    }

    /**
     * Will a native attack a player there?  Who raids on his own account
     * leaves the settlements alone, unless nobody stands guard.  And a
     * treasure or goods without an escort are hard to resist.
     *
     * @param unit The native {@code Unit}.
     * @param other The {@code Player}.
     * @param tile The {@code Tile} to attack.
     * @return True if so.
     */
    public static boolean isHostile(Unit unit, Player other, Tile tile) {
        final boolean town = tile.hasSettlement();
        return isHostile(unit, other,
                (!town && isEasyPrize(tile)) ? TEMPTATION : 1)
            && !(town && isLoner(unit, other) && !isUnguarded(tile));
    }

    /** Nobody armed there, and no walls. */
    public static boolean isUnguarded(Tile tile) {
        final Colony colony = tile.getColony();
        return (colony == null || !colony.hasStockade())
            && none(tile.getUnits(), u -> !u.isNaval()
                && (u.isArmed() || u.isOffensiveUnit()));
    }

    /** Something worth taking under way without an escort. */
    public static boolean isEasyPrize(Tile tile) {
        return tile.isLand() && isUnguarded(tile)
            && any(tile.getUnits(), u -> u.hasGoodsCargo()
                || (u.canCarryTreasure() && u.getTreasureAmount() > 0));
    }

    /**
     * A native raided a player on his own account.
     *
     * @param is The {@code IndianSettlement} he comes from.
     * @param player The {@code Player}.
     * @return True if another one already did so in this turn.
     */
    static boolean setLonerRaid(IndianSettlement is, Player player) {
        final Annoyance a = getAnnoyance(is, player);
        final boolean ret = a.getRaidTurn() == now(player);
        a.setRaidTurn(now(player));
        return ret;
    }


    // The debug mode

    /**
     * Explain what a settlement thinks of a player.  Changes nothing.
     *
     * @param is The {@code IndianSettlement}, that of the server.
     * @param player The {@code Player}.
     * @return First the sum and then the details, empty if there is
     *     nothing to tell.
     */
    public static List<String> explain(IndianSettlement is, Player player) {
        final List<String> ret = new ArrayList<>();
        final Grudge grudge = is.getOwner().getGrudge(player);
        if (player.isIndian()) {
            if (!is.getOwner().hasContacted(player)) return ret;
            final Annoyance a = (grudge == null) ? null : grudge.getHindrance();
            ret.add(Messages.message(StringTemplate.template("nativeWhy.tribe")
                    .addStringTemplate("%nation%", player.getNationLabel())
                    .addAmount("%attitude%", (grudge == null) ? 0
                        : getAttitude(is, player))
                    .addAmount("%now%", (a == null) ? 0 : a.getLoad())
                    .addAmount("%target%", NativeRivalry
                        .getHindrance(is.getOwner(), player))
                    .addAmount("%credit%", (a == null) ? 0 : a.getCredit(now(player)))
                    .addAmount("%grudge%", (grudge == null) ? 0 : grudge.getValue())
                    .addAmount("%lasting%", (grudge == null) ? 0 : grudge.getLasting())
                    .add("%stance%", is.getOwner().getStance(player).getNameKey())));
            explainDeeds(grudge, ret);
            return ret;
        }
        final Annoyance a = is.getAnnoyance(player);
        final Load load = getLoads(is, Collections.singletonList(player))
            .get(player);
        if (load.isEmpty() && (a == null || a.isEmpty())
            && (grudge == null || grudge.getValue() == 0)
            && !is.hasContacted(player)) return ret;

        final int turn = now(player), now = (a == null) ? 0 : a.getValue(turn),
            held = (grudge == null) ? 0 : grudge.getValue();
        ret.add(Messages.message(StringTemplate.template("nativeWhy.sum")
                .addStringTemplate("%nation%", player.getNationLabel())
                .addAmount("%annoyance%", now).addAmount("%grudge%", held)
                .addAmount("%attitude%", Math.max(0,
                        Math.min(Tension.TENSION_MAX, now + held)))));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.load")
                .addAmount("%now%", (a == null) ? 0 : a.getLoad())
                .addAmount("%target%", load.total)));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.parts")
                .addAmount("%land%", load.land).addAmount("%people%", load.people)
                .addAmount("%soldiers%", load.soldiers)
                .addAmount("%forts%", load.forts)));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.factors")
                .addAmount("%treaty%", load.treaty)
                .addAmount("%strength%", load.strength)
                .addAmount("%temper%", load.temper)
                .addAmount("%mission%", load.mission)
                .addAmount("%other%", load.other)
                .addAmount("%road%", load.road)));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.passing")
                .addAmount("%scare%", (a == null) ? 0 : a.getScare())
                .addAmount("%credit%", (a == null) ? 0 : a.getCredit(turn))));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.grudge")
                .addAmount("%grudge%", held)
                .addAmount("%lasting%", (grudge == null) ? 0 : grudge.getLasting())
                .addAmount("%fade%", (held == 0) ? 0 : grudge.getFade(
                        getFadePercent(is.getOwner(), player)))));
        ret.add(Messages.message(StringTemplate.template("nativeWhy.mood")
                .addAmount("%mood%", getMood(is, player))
                .addAmount("%turns%", MOOD_TURNS)));
        final StringTemplate bad = StringTemplate.template("nativeWhy.bad"),
            good = StringTemplate.template("nativeWhy.good");
        for (Effect e : Effect.values()) {
            ((e.bad) ? bad : good).addName("%" + e.toString().toLowerCase(java.util.Locale.US) + "%",
                getChance(is, player, e) + "%" + ((will(is, player, e)) ? "*" : ""));
        }
        ret.add(Messages.message(bad));
        ret.add(Messages.message(good));
        if (grudge != null && is.getOwner().hasContacted(player)) {
            ret.add(NativeDiplomacy.explain(is.getOwner(), player));
        }
        explainDeeds(grudge, ret);
        return ret;
    }

    /** How fast a nation forgets what another one did, in %. */
    static int getFadePercent(Player natives, Player player) {
        final int fade = NativeCharacter.of(natives).getFadePercent();
        // Neighbours who meet all the time do not forget that fast.
        // A war has to end some day, as with others.
        return (player.isIndian() && natives.getStance(player) == Stance.PEACE)
            ? fade * NativeRivalry.FEUD / 100 : fade;
    }

    private static void explainDeeds(Grudge grudge, List<String> ret) {
        if (grudge == null) return;
        for (Grudge.Deed d : grudge.getDeeds()) {
            ret.add(Messages.message(StringTemplate.template("nativeWhy.deed")
                    .addStringTemplate("%turn%", Turn.getTurnLabel(d.getTurn()))
                    .add("%deed%", d.getDeed().getNameKey())
                    .addName("%amount%", ((d.getAmount() > 0) ? "+" : "")
                        + d.getAmount())));
        }
    }


    // The turn

    /**
     * A turn passes for a native nation.
     *
     * @param natives The native {@code ServerPlayer}.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csTurn(ServerPlayer natives, ChangeSet cs) {
        final Game game = natives.getGame();
        final int turn = game.getTurn().getNumber();
        final List<Player> players = game.getLiveEuropeanPlayerList(natives);
        for (Player p : players) {
            getGrudge(natives, p).fade(getFadePercent(natives, p));
        }
        final Map<Player, Integer> hindrance = NativeRivalry.getHindrances(natives);
        for (Player p : game.getLiveNativePlayerList(natives)) {
            if (!natives.hasContacted(p)) continue;
            getGrudge(natives, p).fade(getFadePercent(natives, p));
            getGrudge(natives, p).getHindrance()
                .turn(hindrance.getOrDefault(p, 0), turn);
            csUpdate(natives, p, cs);
        }

        final List<IndianSettlement> all = natives.getIndianSettlementList();
        final Map<IndianSettlement, Map<Player, Load>> neighbours = new HashMap<>();
        for (IndianSettlement is : all) {
            final Map<Player, Load> loads = getLoads(is, players);
            neighbours.put(is, loads);
            for (Player p : players) {
                final Annoyance old = is.getAnnoyance(p);
                final int target = loads.get(p).total;
                if (target > 0 || old != null) getAnnoyance(is, p).turn(target, turn);
                if (p.canSee(is.getTile())) is.setAlarmTurn(p, turn);
            }
        }
        for (Player p : players) csUpdate(natives, p, cs);

        // Tell what the player can know
        for (IndianSettlement is : all) {
            for (Player p : players) {
                if (natives.hasContacted(p)) {
                    csWarn(is, p, neighbours.get(is).get(p), cs);
                }
                if (is.hasMissionary(p) && !p.canSee(is.getTile())) csTell(is, p, cs);
            }
        }
    }

    /** Tell a player what they think, though it can not see them. */
    private static void csTell(IndianSettlement is, Player player, ChangeSet cs) {
        final Tile tile = is.getTile();
        if (!tile.isExploredBy(player)) return;
        tile.tellAlarm(player);
        cs.add(See.only(player), tile);
    }

    /**
     * Tell a player about a party of braves that is after a colony.
     *
     * @param key The message.
     * @param is Where the braves come from.
     * @param colony The {@code Colony} they are after.
     * @param number How many they are.
     */
    public static void tellRaid(String key, IndianSettlement is,
                                Colony colony, int number) {
        tellRaid(key, is, is.getName(), colony, number);
    }

    /**
     * The same for people whose village is no more.
     *
     * @param village The name of the village.
     */
    public static void tellRaid(String key, IndianSettlement is, String village,
                                Colony colony, int number) {
        final ChangeSet cs = new ChangeSet();
        csTellRaid(key, is, village, colony, number, cs);
        colony.getOwner().send(cs);
    }

    static void csTellRaid(String key, IndianSettlement is, String village,
                           Colony colony, int number, ChangeSet cs) {
        final Player player = colony.getOwner();
        cs.addMessage(player,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             key, colony, (is.isCapital()
                                 && village.equals(is.getName()))
                                 ? is.getOwner() : colony)
                .addStringTemplate("%nation%", is.getOwner().getNationLabel())
                .addName("%settlement%", village)
                .addStringTemplate("%leader%", (key.endsWith(".warning"))
                    ? is.getLeaderLabel() : is.getShortLeaderLabel())
                .addName("%colony%", colony.getName())
                .addAmount("%number%", number));
        csTell(is, player, cs);
    }

    /**
     * When they get displeased they let the player know, and why.  When
     * it gets worse still only who is there will notice.
     */
    private static void csWarn(IndianSettlement is, Player player, Load load,
                               ChangeSet cs) {
        final Grudge grudge = getGrudge(is.getOwner(), player);
        if (is.getAnnoyance(player) == null && grudge.getValue() == 0) return;
        final Annoyance annoyance = getAnnoyance(is, player);
        final int level = getLevel(getAttitude(is, player)),
            old = annoyance.getLevel(), low = Tension.Level.DISPLEASED.ordinal();
        annoyance.setLevel(level);
        if (level <= old || level < low || !is.hasContacted(player)
            || is.getOwner().atWarWith(player)
            || (old >= low && !is.isAlarmCurrent(player))
            || !annoyance.warn(level, now(player))) return;

        final NativeDeed deed = grudge.getWorst();
        String reason = (deed == null || load.total > grudge.getValue()) ? null
            : deed.getComplaintKey();
        if (reason == null || !Messages.containsKey(reason)) {
            reason = (load.isEmpty()) ? "nativeWarning.deed.other"
                : "nativeWarning." + load.getWorst();
        }
        cs.addMessage(player,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "nativeWarning."
                                 + Tension.Level.values()[level].getKey(),
                             is, (is.isCapital()) ? is.getOwner() : is)
                .addStringTemplate("%leader%", is.getLeaderLabel())
                .addStringTemplate("%nation%", is.getOwner().getNationLabel())
                .addName("%settlement%", is.getName())
                .addStringTemplate("%reason%", StringTemplate.key(reason)));
        csTell(is, player, cs);
    }
}
