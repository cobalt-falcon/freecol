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

package net.sf.freecol.server.ai.mission;

import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;


/**
 * Mission for a ship to collect treasure in a port and bring it to
 * Europe.  The {@code TreasurePlanner} decides which ship goes where.
 */
public final class TreasureFleetMission extends Mission {

    private static final Logger logger = Logger.getLogger(TreasureFleetMission.class.getName());

    public static final String TAG = "treasureFleetMission";

    /** The tag for this mission. */
    private static final String tag = "AI treasure fleet";

    /** Turns to wait in port for more treasure that is near. */
    private static final int LOADING_TURNS = 4;

    /** Turns to wait in port when a stronger enemy is in sight. */
    private static final int PATIENCE = 5;

    /** Treasure within this distance of the port is worth waiting for. */
    private static final int NEAR = 4;

    /** An enemy this close to the port makes it dangerous to leave. */
    private static final int DANGER_RANGE = 4;

    /** The port to collect treasure in, or Europe on the way back. */
    private Location target;

    /** Turns waited in port. */
    private int waited = 0;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param target The port to collect treasure in, or Europe.
     */
    public TreasureFleetMission(AIMain aiMain, AIUnit aiUnit, Location target) {
        super(aiMain, aiUnit);

        setTarget(target);
    }

    /**
     * Creates a new {@code TreasureFleetMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public TreasureFleetMission(AIMain aiMain, AIUnit aiUnit,
                                FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /**
     * Is a unit a treasure?
     *
     * @param unit The {@code Unit} to check.
     * @return True if it is.
     */
    public static boolean isTreasure(Unit unit) {
        return unit.canCarryTreasure() && unit.getTreasureAmount() > 0;
    }

    /**
     * Get the treasure in units at some place.
     *
     * @param loc The {@code Location}: a ship, a tile, or Europe.
     * @param owner The owner of the treasure.
     * @return The treasure units, the largest first.
     */
    public static List<Unit> getTreasures(Location loc, Player owner) {
        return transform(loc.getUnits(), u -> isTreasure(u) && owner.owns(u),
            java.util.function.Function.<Unit>identity(),
            Comparator.comparingInt(Unit::getTreasureAmount).reversed()
                .thenComparing(Unit::getId));
    }

    /**
     * Get the gold aboard a ship.
     *
     * @param ship The {@code Unit} to check.
     * @return The amount of gold.
     */
    public static int getGold(Unit ship) {
        return sum(getTreasures(ship, ship.getOwner()), Unit::getTreasureAmount);
    }

    /**
     * Find the closest port where the treasure aboard a ship is paid out
     * in full: that of a nation without a king, or who takes no fee.
     *
     * @param ship The {@code Unit} with the treasure.
     * @return The {@code Colony}, or null if it has to go to Europe.
     */
    public static Colony findPayingPort(Unit ship) {
        final Player owner = ship.getOwner();
        final Tile here = ship.getTile();
        if (here == null || any(getTreasures(ship, owner),
                u -> u.getTransportFee() != 0)) return null;
        return minimize(owner.getConnectedPortList(),
            Comparator.comparingInt((Colony c) ->
                    c.getTile().getDistanceTo(here))
                .thenComparing(Colony::getId));
    }

    /**
     * Is there a ship with treasure on a tile that another may attack?
     * Word gets around that it sails, but not how much is aboard.
     *
     * @param ship The {@code Unit} that looks out.
     * @param tile The {@code Tile} to check.
     * @return True if there is, with or without an escort.
     */
    public static boolean isTreasureFleet(Unit ship, Tile tile) {
        return tile != null && !tile.isLand() && ship.getOwner().canSee(tile)
            && any(tile.getUnits(), u -> u.isNaval()
                && NavalMission.mayAttack(ship, u)
                && any(u.getUnits(), TreasureFleetMission::isTreasure));
    }

    /**
     * Is there a stronger enemy near a ship, that no escort keeps away?
     *
     * @return True if it is better to stay in port.
     */
    private boolean isInDanger() {
        final Unit ship = getUnit();
        final Tile here = ship.getTile();
        final Player player = ship.getOwner();
        return !any(here.getUnits(), u -> u != ship && u.isNaval()
                && u.isOffensiveUnit() && !u.isDamaged() && player.owns(u))
            && any(here.getSurroundingTiles(1, DANGER_RANGE), t ->
                !t.isLand() && player.canSee(t) && any(t.getUnits(), u ->
                    u.isNaval() && u.isOffensiveUnit() && !player.owns(u)
                        && NavalMission.mayAttack(u, ship)
                        && NavalMission.getWinOdds(u, ship) > 0.3));
    }

    /**
     * Why would this mission be invalid with the given AI unit and location?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param loc The {@code Location} to check.
     * @return A reason for invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit, Location loc) {
        final String reason = invalidAIUnitReason(aiUnit);
        if (reason != null) return reason;
        final Unit unit = aiUnit.getUnit();
        return (!unit.isNaval() || !unit.canCarryUnits()) ? "unit-not-a-carrier"
            : (loc instanceof Europe && !unit.getOwner().canMoveToEurope())
            ? "no-europe"
            : (loc instanceof Europe || loc instanceof Colony)
            ? invalidTargetReason(loc, unit.getOwner())
            : Mission.TARGETINVALID;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTarget() {
        return target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setTarget(Location target) {
        if (this.target != target) waited = 0;
        this.target = target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return null; // Up to the planner
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        return invalidMissionReason(getAIUnit(), getTarget());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final Unit unit = getUnit();
        final Player player = unit.getOwner();
        if (invalidReason() != null && getGold(unit) > 0
            && player.canMoveToEurope()) {
            setTarget(player.getEurope()); // The port was lost
        }
        final String reason = invalidReason();
        if (reason != null) return lbFail(lb, false, reason);
        if (unit.isAtSea()) return lbAt(lb);

        if (unit.isInEurope()) {
            cashIn(getAIMain(), unit, lb);
            if (target instanceof Europe) return lbDone(lb, false, " paid out");
        } else if (target instanceof Colony && unit.isAtLocation(target)
            && getGold(unit) > 0 && findPayingPort(unit) != null) {
            cashIn(getAIMain(), unit, lb);
            return lbDone(lb, false, " paid out at ", target);
        } else if (target instanceof Colony && unit.isAtLocation(target)) {
            if (!load(lb)) return this;
        }

        if (target instanceof Europe && unit.getColony() != null
            && waited < PATIENCE && isInDanger()) {
            waited++;
            return lbWait(lb, ", enemies in sight of ", unit.getColony());
        }
        if (target instanceof Europe && isEscortComing(waited)) {
            waited++;
            return lbWait(lb, ", waits for escort");
        }

        switch (travelToTarget(target, CostDeciders.defaultCostDeciderFor(unit),
                               lb)) {
        case MOVE: // Arrived, load at once with the moves that are left
            return lbAt(lb);
        case MOVE_HIGH_SEAS: case MOVE_NO_MOVES: case MOVE_ILLEGAL:
        case MOVE_NO_ACCESS_EMBARK:
            return lbWait(lb);
        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);
        default: // Something is in the way
            moveRandomly(tag, null);
            return lbDodge(lb);
        }
    }

    /**
     * Cash in all the treasure aboard a ship in Europe, or in a port that
     * pays.
     *
     * @param aiMain The {@code AIMain}.
     * @param ship The ship {@code Unit}.
     * @param lb A {@code LogBuilder} to log to.
     */
    public static void cashIn(AIMain aiMain, Unit ship, LogBuilder lb) {
        for (Unit u : getTreasures(ship, ship.getOwner())) {
            final AIUnit aiu = aiMain.getAIUnit(u);
            final int amount = u.getTreasureAmount();
            if (aiu != null && u.canCashInTreasureTrain()
                && AIMessage.askCashInTreasureTrain(aiu)) {
                logger.info("AI " + ship.getOwner().getNation().getSuffix()
                    + " treasure fleet, turn "
                    + ship.getGame().getTurn().getNumber() + ": "
                    + amount + " gold arrives in " + ((ship.isInEurope())
                        ? "Europe" : "port"));
                lb.add(", cashed in ", amount);
            }
        }
    }

    /**
     * Load what fits of the treasure in port, and decide whether to go.
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return True if the ship sails.
     */
    private boolean load(LogBuilder lb) {
        final Unit unit = getUnit();
        final Player player = unit.getOwner();
        final Colony port = (Colony)target;
        List<Unit> here = getTreasures(port.getTile(), player);

        // Treasure goes before trade goods.
        if (!here.isEmpty()) {
            for (Goods g : unit.getCompactGoodsList()) {
                AIMessage.askUnloadGoods(g.getType(), g.getAmount(), getAIUnit());
            }
        }
        // One large treasure wastes the least room.
        if (here.size() > 1) {
            final AIUnit first = getAIMain().getAIUnit(here.get(0));
            if (first != null && AIMessage.askMergeTreasure(first)) {
                here = getTreasures(port.getTile(), player);
            }
        }
        for (Unit u : here) {
            if (!unit.hasSpaceLeft()) break;
            final AIUnit aiu = getAIMain().getAIUnit(u);
            if (aiu == null) continue;
            aiu.dropTransport(); // No other ship has to come
            if (aiu.joinTransport(unit, null)) {
                lb.add(", loads ", u.getTreasureAmount());
            }
        }

        final int gold = getGold(unit);
        if (unit.hasSpaceLeft() && waited < LOADING_TURNS
            && any(player.getUnits(), u -> isTreasure(u) && u.hasTile()
                && !u.isOnCarrier() && u.getTile() != port.getTile()
                && u.getTile().getContiguity() == port.getTile().getContiguity()
                && u.getTile().getDistanceTo(port.getTile()) <= NEAR)) {
            waited++;
            lbWait(lb, ", waits for treasure at ", port);
            return false;
        }
        if (gold <= 0) {
            lbDone(lb, false, " nothing to collect at ", port);
            return false;
        }
        logger.info("AI " + player.getNation().getSuffix()
            + " treasure fleet, turn " + getGame().getTurn().getNumber() + ": "
            + unit.getType().getSuffix() + " loads " + gold + " gold in "
            + port.getName());
        setTarget(player.getEurope());
        return true;
    }


    // Serialization

    private static final String TARGET_TAG = "target";
    private static final String WAITED_TAG = "waited";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (target != null) {
            xw.writeAttribute(TARGET_TAG, target.getId());
        }

        xw.writeAttribute(WAITED_TAG, waited);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        waited = xr.getAttribute(WAITED_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
