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
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import static net.sf.freecol.common.model.Constants.INFINITY;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;


/**
 * Mission for a landing on a foreign shore, both for the troops and for
 * the ship that carries them.
 *
 * The troops go to the rally point and wait there.  The ships collect
 * them, sail together when everybody is aboard, and land them all at
 * once next to the target.  On land they get a
 * {@link UnitSeekAndDestroyMission} and the ship is free again.  The
 * missions are given by the
 * {@link net.sf.freecol.server.ai.military.NavalCoordinator}.
 */
public final class InvasionMission extends Mission {

    private static final Logger logger = Logger.getLogger(InvasionMission.class.getName());

    public static final String TAG = "invasionMission";

    /** The tag for this mission. */
    private static final String tag = "AI invasion";

    /** It takes at least this many units to land. */
    public static final int MINIMUM_FORCE = 3;

    /** Turns that a ship waits for troops, or to find a landing site. */
    private static final int PATIENCE = 8;

    /** Wait for an escort from within this range. */
    private static final int ESCORT_RANGE = 16;

    /** How far from the target to land. */
    private static final int LANDING_RANGE = 2;

    /** The {@code Colony} to conquer. */
    private Location target;

    /** Where to board: one of our ports, or Europe. */
    private Location rally;

    /** Is this a ship on its way to the target? */
    private boolean sailing = false;

    /** Turns waited at the rally point or the landing site. */
    private int waited = 0;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param target The {@code Colony} to conquer.
     * @param rally The {@code Location} to gather at.
     */
    public InvasionMission(AIMain aiMain, AIUnit aiUnit, Colony target,
                           Location rally) {
        super(aiMain, aiUnit);

        setTarget(target);
        this.rally = rally;
    }

    /**
     * Creates a new {@code InvasionMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public InvasionMission(AIMain aiMain, AIUnit aiUnit,
                           FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /**
     * Get the place where the invasion gathers.
     *
     * @return The rally {@code Location}.
     */
    public Location getRally() {
        return rally;
    }

    /**
     * Is this a ship on its way to the target?
     *
     * @return True if it is, false if still collecting troops.
     */
    public boolean isSailing() {
        return sailing;
    }

    /**
     * Get the tiles next to a ship where troops can land.
     *
     * @param ship The {@code Unit} that carries the troops.
     * @param anchor The {@code Tile} of the ship.
     * @param colony The {@code Colony} to land near.
     * @return The suitable {@code Tile}s, the best first.
     */
    private static List<Tile> getLandingTiles(Unit ship, Tile anchor,
                                              Colony colony) {
        final Tile goal = colony.getTile();
        final Comparator<Tile> comp = Comparator.comparingInt((Tile t) ->
                t.getDistanceTo(goal))
            .thenComparing(Comparator.comparingDouble(Tile::getDefenceValue)
                .reversed());
        return transform(anchor.getSurroundingTiles(1, 1), t -> t.isLand()
                && !t.hasSettlement() && !t.hasLostCityRumour()
                && t.getContiguity() == goal.getContiguity()
                && t.getDistanceTo(goal) <= LANDING_RANGE
                && (t.isEmpty() || ship.getOwner().owns(t.getFirstUnit())),
            java.util.function.Function.<Tile>identity(), comp);
    }

    /**
     * Find a place for a ship to land troops near a colony: preferably
     * out of reach of its guns, and where they are next to the colony.
     *
     * @param ship The {@code Unit} that carries the troops.
     * @param colony The {@code Colony} to land near.
     * @return The {@code Tile} for the ship, or null if none.
     */
    public static Tile findAnchorage(Unit ship, Colony colony) {
        final Tile here = ship.getTile();
        Tile best = null;
        int bestValue = INFINITY;
        for (Tile t : colony.getTile().getSurroundingTiles(1, LANDING_RANGE + 1)) {
            if (t.isLand() || !t.isHighSeasConnected() || t.isBlocked(ship)) {
                continue;
            }
            final List<Tile> landing = getLandingTiles(ship, t, colony);
            if (landing.isEmpty()) continue;
            int value = 20 * landing.get(0).getDistanceTo(colony.getTile())
                + ((t.isDangerousToShip(ship)) ? 30 : 0)
                + ((here == null) ? 0 : here.getDistanceTo(t));
            if (bestValue > value) {
                bestValue = value;
                best = t;
            }
        }
        return best;
    }

    /**
     * Why would this mission be invalid with the given AI unit and location?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param loc The {@code Location} to check.
     * @return A reason for invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit, Location loc) {
        String reason = invalidAIUnitReason(aiUnit);
        if (reason != null) return reason;
        final Unit unit = aiUnit.getUnit();
        return (unit.isNaval() && !unit.canCarryUnits()) ? "unit-not-a-carrier"
            : (!unit.isNaval() && !unit.isOffensiveUnit())
            ? Mission.UNITNOTOFFENSIVE
            : ((reason = invalidTargetReason(loc)) != null) ? reason
            : (!(loc instanceof Colony)) ? Mission.TARGETINVALID
            : (!unit.getOwner().atWarWith(((Colony)loc).getOwner()))
            ? "target-european-war-absent"
            : null;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null; // Has its own transport.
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
        this.target = target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return null; // Up to the coordinator
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        final String reason = invalidMissionReason(getAIUnit(), getTarget());
        return (reason != null) ? reason
            : (sailing || getUnit().isOnCarrier()) ? null
            : (rally instanceof Europe) ? null
            : invalidTargetReason(rally, getUnit().getOwner());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final String reason = invalidReason();
        if (reason != null) return giveUp(lb, reason);

        final Unit unit = getUnit();
        if (unit.isAtSea()) return lbAt(lb);
        if (!unit.isNaval()) {
            return (unit.isOnCarrier() || unit.isAtLocation(rally)) ? lbAt(lb)
                : travel(rally, lb);
        }
        if (!sailing) {
            if (!unit.isAtLocation(rally)) {
                final Mission m = travel(rally, lb);
                if (!unit.isAtLocation(rally)) return m;
            }
            return load(lb);
        }

        // The site may be blocked since the last turn, so look again.
        if (unit.isEmpty()) return lbDone(lb, false, " no troops left");
        final Colony colony = (Colony)target;
        final Tile anchorage = findAnchorage(unit, colony);
        if (anchorage == null) {
            return (++waited > PATIENCE) ? giveUp(lb, "no landing site")
                : lbWait(lb, ", no landing site");
        }
        if (!unit.isAtLocation(anchorage)) {
            if (waitsForEscort(anchorage)) return lbWait(lb, ", waits for escort");
            final Mission m = travel(anchorage, lb);
            if (!unit.isAtLocation(anchorage)) return m;
        }
        return land(colony, lb);
    }

    /**
     * Should this ship wait for its escort?  A warship only protects
     * the ships on its own tile, so they have to keep together.  A ship
     * from Europe meets its escort where it enters the map.
     *
     * @param goal The {@code Tile} to go to, if any.  There is no need
     *     to wait if it is within reach.
     * @return True if there is an escort on its way.
     */
    private boolean waitsForEscort(Tile goal) {
        final Unit unit = getUnit();
        final Tile here = unit.getTile();
        if (here == null || (goal != null && here.getDistanceTo(goal)
                <= unit.getMovesLeft() / 3)) return false;
        boolean coming = false;
        for (Unit u : unit.getOwner().getUnitSet()) {
            final AIUnit au = (u.isNaval()) ? getAIMain().getAIUnit(u) : null;
            final NavalMission nm = (au == null) ? null
                : au.getMission(NavalMission.class);
            if (nm == null || nm.getTarget() != unit || !nm.isValid()) continue;
            final Tile tile = u.getTile();
            if (tile == here) {
                waited = 0;
                return false;
            }
            coming |= tile != null && tile.getDistanceTo(here) <= ESCORT_RANGE;
        }
        return coming && ++waited <= PATIENCE / 2;
    }

    private Mission giveUp(LogBuilder lb, String reason) {
        if (getUnit().isNaval()) {
            logger.info("AI " + getUnit().getOwner().getNation().getSuffix()
                + " navy, turn " + getGame().getTurn().getNumber()
                + ": landing cancelled, " + reason);
        }
        return lbFail(lb, false, reason);
    }

    /**
     * Move on to a place.
     *
     * @param loc The {@code Location} to go to.
     * @param lb A {@code LogBuilder} to log to.
     * @return The resulting {@code Mission}.
     */
    private Mission travel(Location loc, LogBuilder lb) {
        final Unit unit = getUnit();
        switch (travelToTarget(loc, CostDeciders.defaultCostDeciderFor(unit), lb)) {
        case MOVE:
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
     * Take the troops that are at the rally point aboard, and decide
     * whether to go.
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return The resulting {@code Mission}.
     */
    private Mission load(LogBuilder lb) {
        final Unit unit = getUnit();
        boolean more = false;
        for (Unit u : unit.getOwner().getUnitSet()) {
            if (u.isNaval() || u.isOnCarrier()) continue;
            final AIUnit aiu = getAIMain().getAIUnit(u);
            final InvasionMission im = (aiu == null) ? null
                : aiu.getMission(InvasionMission.class);
            if (im == null || im.getTarget() != target
                || !Map.isSameLocation(im.getRally(), rally)) continue;
            if (Map.isSameLocation(u.getLocation(), unit.getLocation())
                && unit.getSpaceLeft() >= u.getSpaceTaken()
                && aiu.joinTransport(unit, null)) {
                lb.add(", ", u, " boards");
            } else {
                more = true;
            }
        }
        final int force = unit.getUnitCount();
        if (force > 0 && (waited >= PATIENCE
                || (!more && !waitsForEscort(null)))) {
            sailing = true;
            waited = 0;
            logger.info("AI " + unit.getOwner().getNation().getSuffix()
                + " navy, turn " + getGame().getTurn().getNumber() + ": "
                + force + " units sail to " + ((Colony)target).getName());
            return this;
        }
        return (++waited > 2 * PATIENCE) ? giveUp(lb, "no troops")
            : lbWait(lb, ", waits for troops at ", rally);
    }

    /**
     * Land the troops, and send them to the target.
     *
     * @param colony The target {@code Colony}.
     * @param lb A {@code LogBuilder} to log to.
     * @return The resulting {@code Mission}.
     */
    private Mission land(Colony colony, LogBuilder lb) {
        final Unit unit = getUnit();
        int landed = 0;
        for (Unit u : unit.getUnitList()) {
            final AIUnit aiu = getAIMain().getAIUnit(u);
            if (aiu == null) continue;
            final Tile tile = first(getLandingTiles(unit, unit.getTile(), colony));
            if (tile == null) break;
            if (aiu.leaveTransport(unit.getTile().getDirection(tile))) {
                if (u.isDisposed()) continue;
                aiu.changeMission(new UnitSeekAndDestroyMission(getAIMain(),
                        aiu, colony));
                landed++;
            }
        }
        if (landed > 0) {
            logger.info("AI " + unit.getOwner().getNation().getSuffix()
                + " navy, turn " + getGame().getTurn().getNumber() + ": "
                + landed + " units land near " + colony.getName());
        }
        return (unit.isEmpty()) ? lbDone(lb, false, " landed at ", colony)
            : (++waited > PATIENCE) ? giveUp(lb, "could not land")
            : lbWait(lb, ", waits to land");
    }


    // Serialization

    private static final String TARGET_TAG = "target";
    private static final String RALLY_TAG = "rally";
    private static final String SAILING_TAG = "sailing";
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

        if (rally != null) xw.writeLocationAttribute(RALLY_TAG, rally);

        xw.writeAttribute(SAILING_TAG, sailing);

        xw.writeAttribute(WAITED_TAG, waited);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        rally = xr.getLocationAttribute(getGame(), RALLY_TAG, false);

        sailing = xr.getAttribute(SAILING_TAG, false);

        waited = xr.getAttribute(WAITED_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
