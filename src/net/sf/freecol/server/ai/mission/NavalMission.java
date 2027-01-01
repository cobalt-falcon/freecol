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

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel.CombatOdds;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;


/**
 * Mission for a warship.  The target says what to do:
 * - an enemy ship: hunt it down
 * - one of our ships: escort it
 * - an enemy colony: blockade it, from a tile out of reach of its guns
 * - one of our colonies: guard it
 *
 * A privateer does the same in peace: it lies in wait off a foreign
 * port for any ship that is not an ally's.  Anybody may hunt it.
 *
 * Whatever the target, an enemy ship within reach is attacked if the
 * odds are good.  The missions are given by the
 * {@link net.sf.freecol.server.ai.military.NavalCoordinator}.
 */
public final class NavalMission extends Mission {

    /** The chance to win that is enough to attack a treasure fleet. */
    private static final double TREASURE_ODDS = 0.35;

    /** The turns to go on after a treasure fleet that is out of sight. */
    private static final int PURSUIT = 4;

    /** Pirates risk more for treasure, and do not give up so soon. */
    private static final double PIRATE_TREASURE_ODDS = 0.2;
    private static final int PIRATE_PURSUIT = 8;

    /** The turns that the target is out of sight. */
    private int lost = 0;

    public static final String TAG = "navalMission";

    /** The tag for this mission. */
    private static final String tag = "AI warship";

    /** How near a stronger ship is before pirates run. */
    private static final int DANGER_RANGE = 6;

    /** How far they look for a port to hide in. */
    private static final int REFUGE_RANGE = 20;

    /** How far from a colony to lie for a blockade. */
    private static final int BLOCKADE_RANGE = 2;

    /** The moves that it takes to sail one tile. */
    private static final int SEA_MOVES = 3;

    /** A {@code Unit} or {@code Colony}. */
    private Location target;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param target The target {@code Location} for this mission.
     */
    public NavalMission(AIMain aiMain, AIUnit aiUnit, Location target) {
        super(aiMain, aiUnit);

        setTarget(target);
    }

    /**
     * Creates a new {@code NavalMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public NavalMission(AIMain aiMain, AIUnit aiUnit,
                        FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /**
     * Get the probability that a ship wins when it attacks another.
     *
     * @param ship The attacking {@code Unit}.
     * @param enemy The {@code Unit} to attack.
     * @return The probability.
     */
    public static double getWinOdds(Unit ship, Unit enemy) {
        final CombatOdds odds = ship.getGame().getCombatModel()
            .calculateCombatOdds(ship, enemy);
        return (odds == null) ? 0.0 : odds.win;
    }

    /**
     * May a ship attack another?  Those of an enemy of course, a
     * privateer anytime, and a privateer itself attacks anybody but
     * our allies.
     *
     * @param ship The attacking {@code Unit}.
     * @param other The {@code Unit} to attack.
     * @return True if it may.
     */
    public static boolean mayAttack(Unit ship, Unit other) {
        return (ship.hasAbility(Ability.PIRACY))
            ? mayRaid(ship.getOwner(), other.getOwner())
            : ship.getOwner().atWarWith(other.getOwner())
                || (other.hasAbility(Ability.PIRACY)
                    && ship.getOwner() != other.getOwner()
                    && !Player.areSiblingStates(ship.getOwner(), other.getOwner()));
    }

    /**
     * May the privateers of a player attack the ships of another?
     *
     * @param player The owner of the privateers.
     * @param other The other {@code Player}.
     * @return True unless they are the same, sister states, or allies.
     */
    public static boolean mayRaid(Player player, Player other) {
        return player != other && !Player.areSiblingStates(player, other)
            && player.getStance(other) != Stance.ALLIANCE;
    }

    /**
     * Find the enemy ship on a tile, if it can be seen and attacked.
     *
     * @param ship The {@code Unit} that looks out.
     * @param tile The {@code Tile} to check.
     * @return The {@code Unit} that will defend, or null if none.
     */
    public static Unit getEnemyShip(Unit ship, Tile tile) {
        if (tile == null || tile.isLand() || tile.isEmpty()) return null;
        final Player owner = ship.getOwner();
        if (!owner.canSee(tile)) return null;
        final Unit enemy = tile.getDefendingUnit(ship);
        return (enemy != null && enemy.isNaval()
            && mayAttack(ship, enemy)) ? enemy : null;
    }

    /**
     * Get the tiles where a ship can lie to blockade a colony.
     *
     * @param ship The {@code Unit} to find a place for.
     * @param colony The {@code Colony} to blockade.
     * @return The suitable {@code Tile}s.
     */
    public static List<Tile> getBlockadeTiles(Unit ship, Colony colony) {
        return transform(colony.getTile().getSurroundingTiles(1, BLOCKADE_RANGE),
            t -> !t.isLand() && t.isHighSeasConnected()
                && !t.isDangerousToShip(ship) && !t.isBlocked(ship));
    }

    /**
     * Is this ship after a treasure fleet that it just lost sight of?
     * There is only one place where that is going.
     *
     * @return True to go on.
     */
    public boolean isPursuing() {
        if (!(target instanceof Unit)
            || lost >= ((getEuropeanAIPlayer().isPirate()) ? PIRATE_PURSUIT
                : PURSUIT)) return false;
        final Unit unit = getUnit(), prey = (Unit)target;
        final Tile tile = prey.getTile();
        return !prey.isDisposed() && tile != null && !tile.isLand()
            && !unit.getOwner().canSee(tile) && mayAttack(unit, prey)
            && any(prey.getUnits(), TreasureFleetMission::isTreasure);
    }

    /**
     * Is the chance to beat an enemy ship good enough to attack it?
     * There is less to fear from a merchant, and a treasure fleet is worth
     * a risk, also to beat its escort.
     *
     * @param aip The owner of the ship.
     * @param ship The attacking {@code Unit}.
     * @param enemy The {@code Unit} that defends.
     * @return True if it should attack.
     */
    public static boolean isWorthAttacking(EuropeanAIPlayer aip, Unit ship,
                                           Unit enemy) {
        double enough = aip.getBattleOdds(enemy);
        if (!enemy.isOffensiveUnit()) enough = Math.min(enough, 0.5);
        if (TreasureFleetMission.isTreasureFleet(ship, enemy.getTile())) {
            enough = Math.min(enough, (aip.isPirate())
                ? PIRATE_TREASURE_ODDS : TREASURE_ODDS);
        }
        return getWinOdds(ship, enemy) >= enough;
    }

    /**
     * Find the best enemy ship to attack this turn.
     *
     * @return The {@code Unit} to attack, or null if none.
     */
    private Unit findPrey() {
        final Unit unit = getUnit();
        if (!unit.hasTile()) return null;
        final EuropeanAIPlayer aip = getEuropeanAIPlayer();
        Unit best = null;
        double bestValue = 0.0;
        for (Tile t : unit.getTile().getSurroundingTiles(1,
                unit.getMovesLeft() / SEA_MOVES)) {
            final Unit enemy = getEnemyShip(unit, t);
            if (enemy == null) continue;
            if (!isWorthAttacking(aip, unit, enemy)) continue;
            final double odds = getWinOdds(unit, enemy);
            // A loaded ship is the better catch.
            final double value = odds + 0.2 * Math.min(5,
                enemy.getVisibleGoodsCount() + enemy.getUnitCount())
                + ((aip.isPirate() && !enemy.isOffensiveUnit()) ? 0.3 : 0.0)
                + ((TreasureFleetMission.isTreasureFleet(unit, t)) ? 3.0 : 0.0);
            if (value > bestValue && isWithinReach(t)) {
                best = enemy;
                bestValue = value;
            }
        }
        return best;
    }

    /**
     * Pirates hit and run: with a stronger ship near they make for the
     * nearest port of their own.
     *
     * @return The {@code Colony} to go to, or null to carry on.
     */
    private Location findRefuge() {
        final Unit unit = getUnit();
        final Player player = unit.getOwner();
        if (!getEuropeanAIPlayer().isPirate() || !unit.hasTile()
            || (target instanceof Unit && TreasureFleetMission
                .isTreasureFleet(unit, ((Unit)target).getTile()))
            || !any(unit.getTile().getSurroundingTiles(1, DANGER_RANGE), t ->
                !t.isLand() && player.canSee(t) && any(t.getUnits(), u ->
                    u.isNaval() && u.isOffensiveUnit() && !player.owns(u)
                        && mayAttack(u, unit) && getWinOdds(u, unit) > 0.5))) {
            return null;
        }
        final Tile here = unit.getTile();
        final Colony port = minimize(player.getConnectedPortList(),
            Comparator.comparingInt(c -> c.getTile().getDistanceTo(here)));
        return (port != null && port.getTile().getDistanceTo(here) <= REFUGE_RANGE)
            ? port : null;
    }

    private boolean isWithinReach(Tile tile) {
        final Unit unit = getUnit();
        final PathNode path = unit.findPath(unit.getTile(), tile, null,
            CostDeciders.avoidIllegal(), null);
        return path != null && path.getLastNode().getTurns() == 0;
    }

    /**
     * Where should the ship be to fulfil the mission?
     *
     * @return A {@code Location}, or null to stay put.
     */
    private Location findStation() {
        final Unit unit = getUnit();
        if (target instanceof Unit) {
            final Unit ship = (Unit)target;
            if (ship.hasTile()) return ship.getTile();
            // Meet it where it will enter the map.
            final Location entry = (ship.isAtSea())
                ? ship.resolveDestination() : null;
            return (entry instanceof Tile) ? entry : ship.getFullEntryLocation();
        }
        final Colony colony = (Colony)target;
        if (unit.getOwner().owns(colony)) return colony;
        if (!colony.getTile().isExploredBy(unit.getOwner())) {
            return findFrontier(colony.getTile());
        }
        final List<Tile> tiles = getBlockadeTiles(unit, colony);
        final Tile here = unit.getTile();
        if (here == null) return first(tiles);
        if (tiles.contains(here)) return here;
        return minimize(tiles, Comparator.comparingInt((Tile t) ->
                here.getDistanceTo(t) + 3 * t.getUnitCount()));
    }

    /**
     * Find where to go on exploring, to get to a place that we do not know.
     *
     * @param goal The {@code Tile} to find.
     * @return The best known sea {@code Tile} next to an unknown one, or
     *     null if none.
     */
    private Tile findFrontier(Tile goal) {
        final Unit unit = getUnit();
        final Player player = unit.getOwner();
        final Tile here = (unit.hasTile()) ? unit.getTile()
            : (unit.getFullEntryLocation() instanceof Tile)
            ? (Tile)unit.getFullEntryLocation() : null;
        return minimize(getGame().getMap().getTileList(t ->
                !t.isLand() && t.isExploredBy(player) && t.isHighSeasConnected()
                    && any(t.getSurroundingTiles(1, 1), n ->
                        !n.isExploredBy(player))),
            Comparator.comparingInt((Tile t) -> 2 * t.getDistanceTo(goal)
                    + ((here == null) ? 0 : t.getDistanceTo(here)))
                .thenComparing(Tile::getId));
    }

    /**
     * Why would this mission be invalid with the given AI unit?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A reason for mission invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit) {
        final String reason = invalidAIUnitReason(aiUnit);
        if (reason != null) return reason;
        final Unit unit = aiUnit.getUnit();
        return (!unit.isNaval()) ? "unit-not-naval"
            : (!unit.isOffensiveUnit()) ? Mission.UNITNOTOFFENSIVE
            : (unit.hasCargo()) ? "unit-has-cargo"
            : null;
    }

    /**
     * Why would this mission be invalid with the given AI unit and location?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param loc The {@code Location} to check.
     * @return A reason for invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit, Location loc) {
        String reason = invalidMissionReason(aiUnit);
        if (reason != null) return reason;
        if ((reason = invalidTargetReason(loc)) != null) return reason;
        final Unit unit = aiUnit.getUnit();
        final Player player = unit.getOwner();
        if (loc instanceof Colony) {
            if (!((Colony)loc).isConnectedPort()) return Mission.TARGETINVALID;
            final Player other = ((Colony)loc).getOwner();
            return (player == other || player.atWarWith(other)
                || (unit.hasAbility(Ability.PIRACY) && mayRaid(player, other)))
                ? null : "target-european-war-absent";
        } else if (loc instanceof Unit && ((Unit)loc).isNaval()) {
            return (player.owns((Unit)loc)
                || getEnemyShip(unit, ((Unit)loc).getTile()) != null) ? null
                : "target-lost";
        }
        return Mission.TARGETINVALID;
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
        return ("target-lost".equals(reason) && isPursuing()) ? null : reason;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final String reason = invalidReason();
        if (reason != null) return lbFail(lb, false, reason);

        final AIUnit aiUnit = getAIUnit();
        final Unit unit = getUnit();
        if (unit.isAtSea()) return lbAt(lb);

        lost = (isPursuing()) ? lost + 1 : 0;
        final Unit prey = findPrey();
        final Location refuge = (prey == null) ? findRefuge() : null;
        final Location station = (prey != null) ? prey.getTile()
            : (refuge != null) ? refuge : findStation();
        if (station == null) return lbWait(lb, ", no station for ", target);

        final Unit.MoveType mt = travelToTarget(station,
            CostDeciders.avoidIllegal(), lb);
        switch (mt) {
        case MOVE: // On station
            // Go on with a ward that did not move yet.
            return (target instanceof Unit
                && unit.getOwner().owns((Unit)target)
                && ((Unit)target).getMovesLeft() > 0) ? lbAt(lb) : lbWait(lb);

        case MOVE_HIGH_SEAS: case MOVE_NO_MOVES: case MOVE_ILLEGAL:
            return lbWait(lb);

        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);

        case ATTACK_UNIT:
            final PathNode path = unit.findPath(unit.getTile(), station, null,
                CostDeciders.avoidIllegal(), null);
            final Tile next = (path == null || path.next == null) ? null
                : path.next.getTile();
            final Unit enemy = getEnemyShip(unit, next);
            if (enemy != null
                && isWorthAttacking(getEuropeanAIPlayer(), unit, enemy)) {
                final Direction d = unit.getTile().getDirection(next);
                AIMessage.askAttack(aiUnit, d);
                return lbAttack(lb, enemy);
            }
            // Fall through
        default: // Something is in the way
            moveRandomly(tag, null);
            return lbDodge(lb);
        }
    }


    // Serialization

    private static final String TARGET_TAG = "target";
    private static final String LOST_TAG = "lost";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (target != null) {
            xw.writeAttribute(TARGET_TAG, target.getId());
        }

        xw.writeAttribute(LOST_TAG, lost);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        lost = xr.getAttribute(LOST_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
