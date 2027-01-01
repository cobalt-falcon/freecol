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

package net.sf.freecol.server.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.mission.CashInTreasureTrainMission;
import net.sf.freecol.server.ai.mission.InvasionMission;
import net.sf.freecol.server.ai.mission.TreasureFleetMission;


/**
 * How a colonial AI gets its treasure to Europe.
 *
 * This goes before trade and war.  The Crown takes more than half of a
 * treasure that it transports, so for a large one it pays to buy a ship.
 * When there is no money for that, a part of the treasure pays for it.
 */
final class TreasurePlanner {

    private static final Logger logger = Logger.getLogger(TreasurePlanner.class.getName());

    /** The holds of a ship that is bought for treasure. */
    private static final int FLEET_SPACE = 6;

    /** The most ships of that size to buy for it. */
    private static final int MAXIMUM_FLEET = 4;

    /** It is not worth to send a ship to save less gold than this. */
    private static final int MINIMUM_SAVING = 300;

    /** Buy a warship to protect at least this much gold. */
    private static final int ESCORT_GOLD = 6000;

    /** Send a ship for treasure that is within this distance of a port. */
    private static final int PORT_RANGE = 10;

    /** A ship with room left goes to another port within this distance. */
    private static final int DETOUR = 10;

    /** The turns to load and to cross the ocean, to compare ships. */
    private static final int VOYAGE = 8;

    private final EuropeanAIPlayer aiPlayer;
    private final Player player;

    /** All the treasure in the New World that is not aboard a ship. */
    private List<Unit> ashore;


    /**
     * Creates a new planner, for one turn.
     *
     * @param aiPlayer The player that owns the treasure.
     */
    TreasurePlanner(EuropeanAIPlayer aiPlayer) {
        this.aiPlayer = aiPlayer;
        this.player = aiPlayer.getPlayer();
        findTreasure();
    }

    private void findTreasure() {
        this.ashore = transform(player.getUnits(), u ->
            TreasureFleetMission.isTreasure(u) && u.hasTile() && !u.isOnCarrier());
    }

    private static boolean isTransport(Unit u) {
        return u.isNaval() && u.canCarryUnits() && !u.isDamaged();
    }

    /** The gold that the Crown would keep, if it transports a treasure. */
    private double getSaving(Unit unit) {
        return unit.getTransportFee() * (100 - player.getTax()) / 100.0;
    }

    private int getHolds() {
        return sum(ashore, Unit::getSpaceTaken);
    }

    /**
     * Decide whether to ship the treasure or to leave it to the Crown,
     * and get the ships to do it.
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return True if we ship it ourselves.
     */
    boolean raiseFleet(LogBuilder lb) {
        // There is no need for ships if every port pays.
        if (!player.canMoveToEurope() || ashore.isEmpty()
            || all(ashore, u -> u.getTransportFee() == 0)) return false;
        final int price = aiPlayer.getTreasureShipPrice(FLEET_SPACE);
        final boolean crown = CashInTreasureTrainMission
            .isCrownOffering(ashore.get(0));
        double saving = 0.0;
        for (Unit u : ashore) saving += getSaving(u);

        if (crown) {
            if (price > 0 && saving >= price / 2.0
                && (player.checkGold(price) || payWithTreasure(price, saving, lb))
                && buyShip(lb)) return true;
            // A merchantman or caravel will do for a small one.
            final int holds = getHolds();
            return saving >= MINIMUM_SAVING
                && any(player.getUnits(), u -> isTransport(u)
                    && !u.isOffensiveUnit() && u.getCargoCapacity() >= holds);
        }

        // Extra ships if this takes more than one voyage.
        final List<Unit> fleet = transform(player.getUnits(), u ->
            isTransport(u) && !u.isOffensiveUnit());
        int waiting = getHolds() - sum(fleet, u ->
            u.getCargoCapacity() >= FLEET_SPACE || isFleet(u),
            Unit::getCargoCapacity);
        for (int n = count(fleet, u -> u.getCargoCapacity() >= FLEET_SPACE);
             n < MAXIMUM_FLEET && waiting >= FLEET_SPACE / 2 && price > 0
                 && player.checkGold(price) && buyShip(lb); n++) {
            waiting -= FLEET_SPACE;
        }

        // Somebody has to protect it.
        final int gold = sum(player.getUnits(), TreasureFleetMission::isTreasure,
                             Unit::getTreasureAmount);
        if (gold >= ESCORT_GOLD && player.checkGold(2 * price)
            && none(player.getUnits(), u -> u.isNaval() && u.isOffensiveUnit())
            && aiPlayer.buyWarship()) {
            lb.add("\n  Treasure: bought an escort");
        }
        return true;
    }

    private boolean buyShip(LogBuilder lb) {
        if (!aiPlayer.buyTreasureShip(FLEET_SPACE)) return false;
        logger.info("AI " + player.getNation().getSuffix()
            + " treasure fleet, turn " + player.getGame().getTurn().getNumber()
            + ": buys a ship for " + sum(ashore, Unit::getTreasureAmount)
            + " gold");
        lb.add("\n  Treasure: bought a ship");
        return true;
    }

    /**
     * Leave a part of the treasure to the Crown to pay for a ship.
     *
     * @param price The price of the ship.
     * @param saving The gold that the Crown would keep of everything.
     * @param lb A {@code LogBuilder} to log to.
     * @return True if there is enough gold now.
     */
    private boolean payWithTreasure(int price, double saving, LogBuilder lb) {
        for (Unit u : sort(ashore, Comparator.comparingInt(Unit::getTreasureAmount)
                .thenComparing(Unit::getId))) {
            if (!u.canCashInTreasureTrain()) continue;
            final int amount = u.getTreasureAmount();
            final double rate = (1.0 - (double)u.getTransportFee() / amount)
                * (100 - player.getTax()) / 100.0;
            if (rate <= 0.0) return false;
            final int need = (int)Math.ceil((price - player.getGold() + 1) / rate);
            if (need > amount) continue;
            // It has to be worth it for what is left.
            final double part = (double)need / amount;
            if (saving - part * getSaving(u) < price / 2.0) return false;
            final AIUnit aiu = aiPlayer.getAIUnit(u);
            if (aiu == null) continue;
            if (amount - need >= Unit.TREASURE_PER_HOLD
                && !AIMessage.askSplitTreasure(aiu, amount - need)) continue;
            final boolean paid = AIMessage.askCashInTreasureTrain(aiu);
            findTreasure(); // Something was split off, or is gone
            if (paid) {
                lb.add("\n  Treasure: ", need, " to the Crown to pay for a ship");
                return player.checkGold(price);
            }
            return false;
        }
        return false;
    }

    /**
     * Is this a ship of the treasure fleet?
     *
     * @param unit The {@code Unit} to check.
     * @return True if it is.
     */
    private boolean isFleet(Unit unit) {
        final AIUnit au = aiPlayer.getAIUnit(unit);
        return au != null && au.hasMission(TreasureFleetMission.class);
    }

    /**
     * Send the ships for the treasure.
     *
     * @param aiUnits All the units of the player.
     * @param shipping True if we ship the treasure that is ashore.
     * @param lb A {@code LogBuilder} to log to.
     */
    void assignShips(Collection<AIUnit> aiUnits, boolean shipping, LogBuilder lb) {
        final Europe europe = player.getEurope();
        final List<AIUnit> free = new ArrayList<>(), collecting = new ArrayList<>();
        for (AIUnit au : aiUnits) {
            final Unit ship = au.getUnit();
            if (!ship.isNaval() || !ship.canCarryUnits()
                || au.hasMission(InvasionMission.class)) continue;
            final TreasureFleetMission tf = au.getMission(TreasureFleetMission.class);
            final boolean loaded = TreasureFleetMission.getGold(ship) > 0;
            if (ship.isDamaged()) {
                if (loaded) unload(ship, lb);
            } else if (loaded && TreasureFleetMission.findPayingPort(ship) != null) {
                final Colony port = TreasureFleetMission.findPayingPort(ship);
                if (tf == null || tf.getTarget() != port) send(au, port, lb);
            } else if (loaded && tf == null) {
                // Captured, or left from another trip
                if (europe != null) send(au, europe, lb);
            } else if (tf != null && tf.isValid()) {
                if (tf.getTarget() instanceof Colony) collecting.add(au);
            } else if (!ship.isOffensiveUnit()) {
                free.add(au);
            }
        }
        if (europe == null) return;
        // How much is there, or on its way, for each port?
        final Map<Colony, Integer> gold = new HashMap<>();
        if (shipping) {
            for (Unit u : ashore) {
                final Colony port = (u.isDisposed()) ? null : getPort(u);
                if (port != null) {
                    gold.merge(port, u.getTreasureAmount(), Integer::sum);
                }
            }
        }
        final Map<Colony, Integer> holds = new HashMap<>();
        gold.forEach((c, n) -> holds.put(c, Unit.getTreasureSpace(n)));
        // Ships already on their way go on, as far as they are needed.
        for (AIUnit au : collecting) {
            final Colony port = (Colony)au.getMission().getTarget();
            final Unit ship = au.getUnit();
            if (holds.getOrDefault(port, 0) > 0) {
                holds.merge(port, -ship.getSpaceLeft(), Integer::sum);
            } else if (TreasureFleetMission.getGold(ship) > 0) {
                au.getMission().setTarget(europe);
            } else {
                au.changeMission(null);
                if (!ship.isOffensiveUnit()) free.add(au);
            }
        }
        // Without merchants the warships do it.
        if (free.isEmpty() && collecting.isEmpty()) {
            free.addAll(transform(aiUnits, au -> isTransport(au.getUnit())
                    && au.getUnit().isOffensiveUnit()
                    && !au.hasMission(InvasionMission.class)
                    && !au.hasMission(TreasureFleetMission.class)));
        }
        // Fill up in another port that is near.
        for (AIUnit au : transform(aiUnits, a ->
                a.hasMission(TreasureFleetMission.class))) {
            final Unit ship = au.getUnit();
            if (!(au.getMission().getTarget() instanceof Europe)
                || !ship.hasTile() || !ship.hasSpaceLeft()) continue;
            final Colony port = minimize(transform(holds.keySet(), p ->
                    holds.get(p) > 0
                    && ship.getTile().getDistanceTo(p.getTile()) <= DETOUR
                    && !TreasureFleetMission.getTreasures(p.getTile(), player).isEmpty()),
                Comparator.comparingInt((Colony p) ->
                        ship.getTile().getDistanceTo(p.getTile()))
                    .thenComparing(Colony::getId));
            if (port == null) continue;
            holds.merge(port, -ship.getSpaceLeft(), Integer::sum);
            au.getMission().setTarget(port);
        }
        // Then the best ship and port first: the most gold for the time.
        final List<Colony> ports = sort(holds.keySet(),
                                        Comparator.comparing(Colony::getId));
        for (;;) {
            AIUnit best = null;
            Colony bestPort = null;
            double bestValue = 0.0;
            for (Colony port : ports) {
                final int need = holds.get(port);
                if (need <= 0) continue;
                final double each = (double)gold.get(port)
                    / Unit.getTreasureSpace(gold.get(port));
                for (AIUnit au : free) {
                    final Unit ship = au.getUnit();
                    final int space = ship.getCargoCapacity();
                    // The small ones are for trade, unless one trip will do
                    if (space < FLEET_SPACE / 2 && space < need) continue;
                    final double value = each * Math.min(space, need)
                        / (VOYAGE + getTurns(ship, port.getTile()));
                    if (value > bestValue) {
                        bestValue = value;
                        best = au;
                        bestPort = port;
                    }
                }
            }
            if (best == null) break;
            free.remove(best);
            holds.merge(bestPort, -best.getUnit().getCargoCapacity(), Integer::sum);
            if (best.getUnit().hasCargo()) {
                aiPlayer.callUp(best); // Deliver that first
            } else {
                send(best, bestPort, lb);
            }
        }
    }

    private void send(AIUnit au, Location target, LogBuilder lb) {
        au.changeMission(new TreasureFleetMission(au.getAIMain(), au, target));
        lb.add("\n  Treasure: ", au.getUnit(), " to ", target);
    }

    /** Do not leave treasure aboard a ship under repair. */
    private void unload(Unit ship, LogBuilder lb) {
        if (ship.isInEurope()) {
            TreasureFleetMission.cashIn(aiPlayer.getAIMain(), ship, lb);
        } else if (ship.getColony() != null
            && player.owns(ship.getColony())) {
            for (Unit u : TreasureFleetMission.getTreasures(ship, player)) {
                final AIUnit aiu = aiPlayer.getAIUnit(u);
                if (aiu != null) aiu.leaveTransport(null);
            }
        }
    }

    /** An estimate of the turns for a ship to get to a tile. */
    private static double getTurns(Unit ship, Tile tile) {
        return (!ship.hasTile()) ? VOYAGE
            : ship.getTile().getDistanceTo(tile) * 3.0
                / Math.max(1, ship.getInitialMovesLeft());
    }

    /**
     * Find the port that a treasure is in, or will soon come to.
     *
     * @param unit The treasure {@code Unit}.
     * @return The port, or null if it is too far.
     */
    private Colony getPort(Unit unit) {
        final AIUnit aiu = aiPlayer.getAIUnit(unit);
        if (aiu == null) return null;
        if (unit.getColony() != null && unit.getColony().isConnectedPort()) {
            return unit.getColony();
        }
        final CashInTreasureTrainMission m
            = aiu.getMission(CashInTreasureTrainMission.class);
        final Location loc = (m != null && m.isValid()
            && m.getTarget() instanceof Colony) ? m.getTarget()
            : CashInTreasureTrainMission.findShippingTarget(unit);
        return (loc instanceof Colony && ((Colony)loc).isConnectedPort()
            && loc.getTile().getDistanceTo(unit.getTile()) <= PORT_RANGE)
            ? (Colony)loc : null;
    }
}
