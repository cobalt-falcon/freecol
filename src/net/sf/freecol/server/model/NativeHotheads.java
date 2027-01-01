/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Annoyance;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * In a native nation that somebody plays not everybody listens (alpha 11).
 * Who is angry with a neighbour says so first; if nothing changes, a few
 * of them go on a raid without permission.  Not in a war, for then the
 * player leads them, and never the last people of a village.
 */
public final class NativeHotheads {

    private static final Logger logger = Logger.getLogger(NativeHotheads.class.getName());

    /** How long they grumble first, and the time between two raids. */
    public static final int GRUMBLE_TURNS = 3, RAID_TURNS = 20;

    /** How many go at most, stay at home at least, and how far they go. */
    private static final int MOST = 2, STAY_HOME = 2, REACH = 5;

    /** The chance in a turn, in percent, twice that if they are hateful. */
    private static final int PERCENT = 10;


    private NativeHotheads() {}


    /**
     * A turn passes: who is angry, and does anybody go?
     *
     * Public for the test suite.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return True if some went.
     */
    public static boolean csTurn(ServerPlayer owner, Random random,
                                 ChangeSet cs) {
        final int turn = owner.getGame().getTurn().getNumber();
        final List<IndianSettlement> villages = owner.getIndianSettlementList();
        boolean quiet = true;
        IndianSettlement from = null;
        Player enemy = null;
        Tension.Level worst = Tension.Level.DISPLEASED;
        for (Player p : owner.getGame().getLivePlayerList(owner)) {
            if (!owner.hasContacted(p)) continue;
            // Told once for the whole nation
            boolean told = any(villages, is ->
                NativeRelations.getAnnoyance(is, p).getGrumbleTurn() >= 0);
            for (IndianSettlement is : villages) {
                final Tension.Level level = NativeRelations.getLevel(is, p);
                final Annoyance a = NativeRelations.getAnnoyance(is, p);
                if (a.getRaidTurn() >= 0
                    && turn - a.getRaidTurn() < RAID_TURNS) quiet = false;
                if (level.compareTo(Tension.Level.ANGRY) < 0
                    || owner.atWarWith(p)) {
                    if (p.isEuropean()) a.setGrumbleTurn(-1);
                    continue;
                }
                if (a.getGrumbleTurn() < 0) {
                    if (!told) NativeNews.csTell(owner, "angry", p, is, is, cs);
                    told = true;
                    a.setGrumbleTurn(turn);
                } else if (turn - a.getGrumbleTurn() >= GRUMBLE_TURNS
                    && level.compareTo(worst) > 0
                    && is.getUnitCount() > STAY_HOME && findTown(is, p) != null) {
                    worst = level;
                    from = is;
                    enemy = p;
                }
            }
            // Other natives are judged by the nation as a whole
            if (p.isIndian() && !villages.isEmpty() && (owner.atWarWith(p)
                    || none(villages, is -> NativeRelations.getLevel(is, p)
                        .compareTo(Tension.Level.ANGRY) >= 0))) {
                NativeRelations.getAnnoyance(villages.get(0), p).setGrumbleTurn(-1);
            }
        }
        return from != null && quiet
            && randomInt(logger, "Hotheads", random, 100)
                < PERCENT * ((worst == Tension.Level.HATEFUL) ? 2 : 1)
            && csRaid(owner, from, enemy, random, cs);
    }

    /** The settlement of these people that angers the village, or null. */
    private static Settlement findTown(IndianSettlement is, Player enemy) {
        Settlement ret = null;
        int near = REACH + 1;
        for (Settlement s : enemy.getSettlementList()) {
            final int d = s.getTile().getDistanceTo(is.getTile());
            if (d < near && s.getTile().isConnectedTo(is.getTile())
                && is.getOwner().hasExplored(s.getTile())) {
                near = d;
                ret = s;
            }
        }
        return ret;
    }

    /** Where they can come to the settlement, the nearest first. */
    private static List<Tile> findPlaces(IndianSettlement is, Tile target) {
        final List<Tile> ret = new ArrayList<>();
        for (Tile t : target.getSurroundingTiles(1, 1)) {
            final Unit there = t.getFirstUnit();
            if (t.isLand() && !t.hasSettlement() && t.isConnectedTo(is.getTile())
                && (there == null || is.getOwner().owns(there))) ret.add(t);
        }
        ret.sort(Comparator.comparingInt(t -> t.getDistanceTo(is.getTile())));
        return ret;
    }

    /** Who goes, with arms: everybody has a bow at home. */
    private static List<Unit> findParty(IndianSettlement is) {
        final List<Unit> ret = new ArrayList<>();
        for (Unit u : is.getUnitList()) {
            if (ret.size() >= MOST
                || is.getUnitCount() - ret.size() <= STAY_HOME) break;
            if (!u.isOffensiveUnit()) {
                final Role r = is.canImproveUnitMilitaryRole(u);
                if (r == null || !is.equipForRole(u, r, 1)
                    || !u.isOffensiveUnit()) continue;
            }
            ret.add(u);
        }
        return ret;
    }

    private static boolean csRaid(ServerPlayer owner, IndianSettlement is,
                                  Player enemy, Random random, ChangeSet cs) {
        final Settlement town = findTown(is, enemy);
        final Tile target = town.getTile();
        final List<Tile> places = findPlaces(is, target);
        final List<Unit> party = (places.isEmpty())
            ? new ArrayList<>() : findParty(is);
        if (party.isEmpty()) return false;

        NativeRelations.getAnnoyance(is, enemy)
            .setRaidTurn(owner.getGame().getTurn().getNumber());
        NativeNews.csTell(owner, "hotheads", enemy, is, is, cs)
            .addName("%town%", town.getName());
        if (enemy.isEuropean()) {
            cs.addMessage(enemy,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "nativeRaid.loner", owner, owner.getNation())
                    .addStringTemplate("%leader%", is.getShortLeaderLabel())
                    .addStringTemplate("%nation%", owner.getNationLabel())
                    .addName("%settlement%", is.getName()));
        }
        logger.info("Hotheads of " + is.getName() + " go to " + town.getName()
            + ": " + party);
        final Tile at = places.get(0);
        is.getTile().cacheUnseen();//+til
        for (Unit u : party) {
            // What they see there we see too
            cs.add(See.only(owner), owner.collectNewTiles(at, u.getLineOfSight()));
            u.setLocation(at);//-vis(owner),-til
            u.setState(Unit.UnitState.ACTIVE);
        }
        owner.invalidateCanSeeTiles();//+vis(owner)
        is.resetWork();
        cs.add(See.perhaps().always(owner), is.getTile());
        cs.add(See.perhaps(), at);
        for (Unit u : party) {
            if (u.isDisposed()) continue;
            final Unit defender = (town.isDisposed() || town.getOwner() != enemy)
                ? null : target.getDefendingUnit(u);
            if (defender == null) break;
            owner.csCombat(u, defender, null, random, cs);
            if (!u.isDisposed()) u.setMovesLeft(0);
        }
        return true;
    }

    /**
     * Did hotheads of this settlement raid these people in this turn?
     *
     * @param unit The {@code Unit} that raids, or null.
     * @param victim The {@code Player} it raids.
     * @return True if so: their chief has said so already.
     */
    static boolean isHothead(Unit unit, Player victim) {
        final IndianSettlement home = (unit == null) ? null
            : unit.getHomeIndianSettlement();
        return home != null && NativePlay.isPlayed(unit.getOwner())
            && NativeRelations.getAnnoyance(home, victim).getRaidTurn()
                == unit.getGame().getTurn().getNumber();
    }
}
