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

package net.sf.freecol.server.ai.military;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.mission.InvasionMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.NavalMission;
import net.sf.freecol.server.ai.mission.SmugglingMission;
import net.sf.freecol.server.ai.mission.TreasureFleetMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;

/**
 * Commands the fleet in a war with other European players, and the
 * landings on their shores.  In peace the privateers of nations with a
 * taste for it go raiding, and warships hunt those of others.  The
 * rest goes back to trade.
 *
 * Like the {@link MilitaryCoordinator} a new instance is needed every
 * turn.  It has to come first, as it takes troops for a landing.
 */
public final class NavalCoordinator {

    private static final Logger logger = Logger.getLogger(NavalCoordinator.class.getName());

    /** How far from our ports and ships an enemy warship is a threat. */
    private static final int THREAT_RANGE = 10;

    /** How far troops walk to a port for a landing. */
    private static final int RALLY_RANGE = 10;

    /** The distance to count for a ship or place that is not on the map. */
    private static final int FAR = 40;

    /** How far pirates chase a merchant that they see. */
    private static final int CHASE_RANGE = 14;

    /** Pirates stay so far from the warships that lie off a port. */
    private static final int GUARD_RANGE = 3;

    /** Range to assign a ship without regard to distance. */
    private static final int ANYWHERE = 1000;

    /** The most ships to blockade one port. */
    private static final int BLOCKADE_SHIPS = 2;

    /** The most ships to attack one treasure fleet. */
    private static final int SQUADRON = 3;

    /** How far a squadron goes for a treasure fleet that is in sight. */
    private static final int TREASURE_RANGE = 24;

    /** A fleet this close was in sight when it passed, in its own turn. */
    private static final int WAKE_RANGE = 8;

    /** Pirates smell gold from further away. */
    private static final int PIRATE_WAKE_RANGE = 12;

    /** A port that we do not know yet is worth so much less. */
    private static final double UNKNOWN = 15;

    /** Treasure within this distance of a port will be shipped there. */
    private static final int LOOKOUT_RANGE = 3;

    /** The size of a colony that is worth a raid. */
    private static final int RAID_SIZE = 3;

    private final EuropeanAIPlayer aiPlayer;
    private final Player player;
    private final List<Player> enemies;
    private final List<Colony> ports;
    private final List<AIUnit> landUnits;
    private final List<AIUnit> transports;
    private final List<AIUnit> warships;

    /** The others that have treasure to ship, which we may take. */
    private final List<Player> treasureOwners;

    /** The pirate ships that left their trade for treasure. */
    private final Set<AIUnit> lured = new LinkedHashSet<>();

    /** The warships without a task yet. */
    private final Set<AIUnit> ready = new LinkedHashSet<>();

    /**
     * Creates a new naval coordinator.
     *
     * @param aiPlayer The player owning the units.
     * @param aiUnits All the units of the player.
     */
    public NavalCoordinator(EuropeanAIPlayer aiPlayer, Collection<AIUnit> aiUnits) {
        this.aiPlayer = aiPlayer;
        this.player = aiPlayer.getPlayer();
        this.enemies = aiPlayer.getColonialEnemies();
        this.ports = sort(player.getConnectedPortList(),
            Comparator.comparingInt(Colony::getUnitCount).reversed());
        this.treasureOwners = transform(player.getGame()
            .getLiveEuropeanPlayerList(player), p -> p.isColonial()
                && NavalMission.mayRaid(player, p) && hasTreasure(p));
        final Comparator<AIUnit> bySize = Comparator
            .comparingInt((AIUnit au) -> au.getUnit().getCargoCapacity()).reversed()
            .thenComparing(AIUnit::getId);
        this.landUnits = transform(aiUnits, au -> !au.getUnit().isNaval());
        this.transports = transform(aiUnits, au -> isFit(au.getUnit())
            && !au.getUnit().isOffensiveUnit() && au.getUnit().canCarryUnits(),
            java.util.function.Function.<AIUnit>identity(), bySize);
        this.warships = transform(aiUnits, au -> isFit(au.getUnit())
            && au.getUnit().isOffensiveUnit(),
            java.util.function.Function.<AIUnit>identity(),
            Comparator.comparingDouble((AIUnit au) -> au.getUnit().getType()
                .getOffence()).reversed().thenComparing(AIUnit::getId));
    }

    private static boolean isFit(Unit unit) {
        return unit.isNaval() && !unit.isDamaged() && !unit.isDisposed();
    }

    /**
     * Determines the missions for the fleet and the troops it lands.
     */
    public void determineMissions() {
        planInvasion();
        if (aiPlayer.isPirate()) dropEverything();

        // Somebody has to keep the colonies supplied.
        final List<AIUnit> fleet = new ArrayList<>(warships);
        if (transports.isEmpty() && !fleet.isEmpty()) {
            final AIUnit trader = fleet.get(fleet.size() - 1);
            if (!lured.contains(trader)) {
                fleet.remove(trader);
                if (trader.hasMission(NavalMission.class)) trader.changeMission(null);
            }
        }
        for (AIUnit au : fleet) {
            if (au.hasMission(InvasionMission.class)
                || au.hasMission(TreasureFleetMission.class)
                || au.hasMission(SmugglingMission.class)) continue;
            // A ship in port may have something to sell, also between
            // two raids.
            if (!isHunter(au) && (!au.hasMission(NavalMission.class)
                    || au.getMission().getTarget() instanceof Colony)) {
                final Mission m = aiPlayer.getSmugglingMission(au);
                if (m != null) {
                    au.changeMission(m);
                    continue;
                }
            }
            if (au.getUnit().hasCargo()) {
                if (!enemies.isEmpty() || isRaider(au) || isHunter(au)) {
                    aiPlayer.callUp(au);
                }
            } else {
                ready.add(au);
            }
        }

        huntTreasure();
        ambush();
        escortTreasure();
        final List<Unit> threats = getThreats();
        if (aiPlayer.isPirate()) chase();
        hunt(threats);
        escort(threats);
        blockade();
        raid();
        if (!enemies.isEmpty()) guard();
        for (AIUnit au : ready) {
            if (au.hasMission(NavalMission.class)) au.changeMission(null);
        }
    }

    // Warships

    /**
     * Give the nearest free warship a task.  One that already has it
     * goes on with it.
     *
     * @param target The target {@code Location}.
     * @param range The most tiles to the target.
     * @param suits An optional test for the ship.
     * @return True if a ship was found.
     */
    private boolean assign(Location target, int range,
                           java.util.function.Predicate<Unit> suits) {
        AIUnit best = null;
        int bestDistance = range + 1;
        for (AIUnit au : ready) {
            final NavalMission nm = au.getMission(NavalMission.class);
            final int distance = (nm != null && nm.getTarget() == target) ? 0
                : getDistance(au.getUnit(), target.getTile()) + 1;
            if (distance < bestDistance
                && (suits == null || suits.test(au.getUnit()))) {
                best = au;
                bestDistance = distance;
            }
        }
        if (best == null) return false;
        ready.remove(best);
        final NavalMission nm = best.getMission(NavalMission.class);
        if (nm == null || nm.getTarget() != target) {
            best.changeMission(new NavalMission(best.getAIMain(), best, target));
        }
        return true;
    }

    private static int getDistance(Unit unit, Tile tile) {
        return (unit.hasTile() && tile != null)
            ? unit.getTile().getDistanceTo(tile) : FAR;
    }

    /**
     * Find the enemy warships, and the privateers of anybody, in sight
     * of our ports and transports.
     *
     * @return A list of enemy {@code Unit}s.
     */
    private List<Unit> getThreats() {
        final List<Tile> places = transform(ports, p -> true, Colony::getTile);
        for (AIUnit au : transports) {
            if (au.getUnit().hasTile()) places.add(au.getUnit().getTile());
        }
        final List<Unit> ret = new ArrayList<>();
        for (Player p : player.getGame().getLiveEuropeanPlayerList(player)) {
            final boolean enemy = enemies.contains(p);
            for (Unit u : p.getUnitSet()) {
                if (u.isNaval() && u.hasTile()
                    && ((enemy && u.isOffensiveUnit())
                        || (u.hasAbility(Ability.PIRACY)
                            && !Player.areSiblingStates(player, p)))
                    && !u.getTile().isLand() && player.canSee(u.getTile())
                    && any(places, t ->
                        t.getDistanceTo(u.getTile()) <= THREAT_RANGE)) {
                    ret.add(u);
                }
            }
        }
        return ret;
    }

    /**
     * Piracy: go after the merchants in sight, the fullest first.
     */
    private void chase() {
        final List<Unit> prey = new ArrayList<>();
        for (Player p : player.getGame().getLiveEuropeanPlayerList(player)) {
            if (!NavalMission.mayRaid(player, p)) continue;
            for (Unit u : p.getUnitSet()) {
                if (u.isNaval() && u.hasTile() && !u.getTile().isLand()
                    && player.canSee(u.getTile())
                    && (!u.isOffensiveUnit() || getLoot(u) > 0)) prey.add(u);
            }
        }
        for (Unit u : sort(prey, Comparator
                .comparingInt(NavalCoordinator::getLoot).reversed()
                .thenComparing(Unit::getId))) {
            // Nothing to gain with an escort on the same tile
            assign(u, CHASE_RANGE, s -> s.hasAbility(Ability.PIRACY)
                && NavalMission.getEnemyShip(s, u.getTile()) == u
                && NavalMission.getWinOdds(s, u)
                    >= Math.min(0.5, aiPlayer.getBattleOdds()));
        }
    }

    private static int getLoot(Unit ship) {
        return ship.getVisibleGoodsCount() + ship.getUnitCount();
    }

    /** Do warships in sight protect a port against our raiders? */
    private boolean isGuarded(Colony colony) {
        final AIUnit raider = find(ready, NavalCoordinator::isPrivateer);
        return raider != null
            && any(colony.getTile().getSurroundingTiles(1, GUARD_RANGE), t ->
                !t.isLand() && player.canSee(t) && any(t.getUnits(), u ->
                    u.isNaval() && u.isOffensiveUnit() && !player.owns(u)
                        && NavalMission.mayAttack(u, raider.getUnit())
                        && NavalMission.getWinOdds(u, raider.getUnit()) > 0.5));
    }

    /**
     * Superiority at sea: go after the enemy warships that we can beat.
     *
     * @param threats The enemy {@code Unit}s.
     */
    private void hunt(List<Unit> threats) {
        for (Unit enemy : threats) {
            assign(enemy, THREAT_RANGE, u -> NavalMission.mayAttack(u, enemy)
                && NavalMission.getWinOdds(u, enemy) >= aiPlayer.getBattleOdds(enemy));
        }
    }

    /**
     * Escort the landings, and the loaded transports that are in danger.
     *
     * @param threats The enemy {@code Unit}s.
     */
    private void escort(List<Unit> threats) {
        for (AIUnit au : getCarriers()) assign(au.getUnit(), ANYWHERE, null);
        for (AIUnit au : transports) {
            final Unit ship = au.getUnit();
            if (!ship.hasTile() || ship.getTile().hasSettlement()
                || !ship.hasCargo() || au.hasMission(InvasionMission.class)) {
                continue;
            }
            if (any(threats, e ->
                    getDistance(ship, e.getTile()) <= THREAT_RANGE)) {
                assign(ship, 2 * THREAT_RANGE, null);
            }
        }
    }

    /**
     * A warship for every place with treasure ships, the richest first:
     * those that are loaded, or are loading.
     */
    private void escortTreasure() {
        final Map<Tile, Unit> convoys = new HashMap<>();
        for (AIUnit au : transports) {
            final TreasureFleetMission tf = au.getMission(TreasureFleetMission.class);
            final Unit ship = au.getUnit();
            if (tf == null || !ship.hasTile()
                || (TreasureFleetMission.getGold(ship) <= 0
                    && !ship.isAtLocation(tf.getTarget()))) continue;
            convoys.merge(ship.getTile(), ship, (a, b) ->
                (TreasureFleetMission.getGold(a)
                    >= TreasureFleetMission.getGold(b)) ? a : b);
        }
        for (Unit ship : sort(convoys.values(), Comparator
                .comparingInt(TreasureFleetMission::getGold).reversed()
                .thenComparing(Unit::getId))) {
            assign(ship, 2 * THREAT_RANGE, null);
        }
    }

    /**
     * With a treasure fleet near, a pirate forgets about trade: the goods
     * go overboard to make room for gold.
     */
    private void dropEverything() {
        for (AIUnit au : transform(warships, NavalCoordinator::isPrivateer)) {
            final Unit ship = au.getUnit();
            if (!ship.hasTile() || ship.getUnitCount() > 0
                || au.hasMission(InvasionMission.class)
                || !isTreasureNear(au)) continue;
            for (Goods g : ship.getCompactGoodsList()) {
                AIMessage.askUnloadGoods(g.getType(), g.getAmount(), au);
            }
            if (ship.hasCargo()) continue;
            if (!au.hasMission(NavalMission.class)) au.changeMission(null);
            lured.add(au);
        }
    }

    /** Is there a treasure fleet near that a ship may attack? */
    private boolean isTreasureNear(AIUnit au) {
        final Unit ship = au.getUnit();
        return any(ship.getTile().getSurroundingTiles(1, PIRATE_WAKE_RANGE), t ->
            !t.isLand() && any(t.getUnits(), u -> u.isNaval()
                && NavalMission.mayAttack(ship, u)
                && any(u.getUnits(), TreasureFleetMission::isTreasure)));
    }

    /**
     * Take the treasure fleets of others, like Piet Hein did.  Privateers
     * do so in peace as well, warships only from an enemy.  An escort has
     * to be beaten first, so that takes a squadron.
     */
    private void huntTreasure() {
        if (ready.isEmpty()) return;
        // Every fleet once, by its defender
        final Map<Tile, Unit> fleets = new java.util.LinkedHashMap<>();
        for (Player p : player.getGame().getLiveEuropeanPlayerList(player)) {
            for (Unit u : sort(p.getUnitSet(), Comparator.comparing(Unit::getId))) {
                if (u.isNaval() && u.hasTile() && !u.getTile().isLand()
                    && (player.canSee(u.getTile())
                        || any(ready, au -> isPursuing(au, u)))
                    && any(u.getUnits(), TreasureFleetMission::isTreasure)) {
                    fleets.putIfAbsent(u.getTile(), u);
                }
            }
        }
        fleets.forEach((tile, ship) -> {
                final java.util.function.Predicate<Unit> suits = u -> {
                    if (!player.canSee(tile)) {
                        return isPursuing(aiPlayer.getAIMain().getAIUnit(u), ship);
                    }
                    final Unit defender = NavalMission.getEnemyShip(u, tile);
                    return defender != null
                        && TreasureFleetMission.isTreasureFleet(u, tile)
                        && NavalMission.isWorthAttacking(aiPlayer, u, defender);
                };
                final boolean escorted = player.canSee(tile) && any(tile.getUnits(), u -> u != ship
                    && u.isNaval() && u.isOffensiveUnit() && !u.isDamaged());
                if (escorted && !aiPlayer.isPirate() && count(ready, au -> suits.test(au.getUnit())
                        && getDistance(au.getUnit(), tile) <= TREASURE_RANGE) < 2) {
                    return; // Alone we can only beat the escort
                }
                int n = 0;
                while (n < SQUADRON && assign(ship, TREASURE_RANGE, suits)) n++;
                if (n > 0) {
                    logger.info("AI " + player.getNation().getSuffix()
                        + " treasure hunt, turn "
                        + player.getGame().getTurn().getNumber() + ": " + n
                        + " ships after the " + ship.getType().getSuffix() + " of "
                        + ship.getOwner().getNation().getSuffix()
                        + ((escorted) ? ", with an escort" : ""));
                }
            });
    }

    /**
     * Can a ship go after a treasure fleet that is out of sight?  Either
     * it does so already, or the fleet just passed nearby.
     */
    private boolean isPursuing(AIUnit au, Unit prey) {
        if (NavalMission.mayAttack(au.getUnit(), prey)
            && getDistance(au.getUnit(), prey.getTile())
                <= ((aiPlayer.isPirate()) ? PIRATE_WAKE_RANGE : WAKE_RANGE)) {
            return true;
        }
        final NavalMission nm = au.getMission(NavalMission.class);
        return nm != null && nm.getTarget() == prey && nm.isPursuing();
    }

    /**
     * Lie in wait, together, off a port of somebody who has treasure to
     * ship.  Half of our privateers do that, the others are for our own
     * ships.  Those who live by it send everything they have.  A port that we
     * only know by name has to be found first.
     */
    private void ambush() {
        if (!any(ready, this::isHunter)) return;
        final Map<Colony, Double> values = new HashMap<>();
        for (Player p : treasureOwners) {
            for (Colony c : p.getConnectedPortList()) {
                if (!isGuarded(c)) {
                    values.put(c, getValue(c)
                        - ((c.getTile().isExploredBy(player)) ? 0 : UNKNOWN));
                }
            }
        }
        for (Colony c : byValue(values)) {
            int n = 0;
            while (n < SQUADRON && assign(c, ANYWHERE, u ->
                    isHunter(aiPlayer.getAIMain().getAIUnit(u))
                    && (!c.getTile().isExploredBy(player)
                        || !NavalMission.getBlockadeTiles(u, c).isEmpty()))) n++;
            // Pirates have a squadron for every port, if they have the ships
            if (n > 0 && !aiPlayer.isPirate()) return;
        }
    }

    /** Is this one of the privateers that go for treasure? */
    private boolean isHunter(AIUnit au) {
        if (treasureOwners.isEmpty() || !isPrivateer(au)) return false;
        final List<AIUnit> privateers
            = transform(warships, NavalCoordinator::isPrivateer);
        return aiPlayer.isPirate()
            || privateers.indexOf(au) < (privateers.size() + 1) / 2;
    }

    /**
     * Does a player have treasure to ship?  The world knows who found or
     * plundered a city.
     */
    private static boolean hasTreasure(Player other) {
        return any(other.getUnits(), u -> TreasureFleetMission.isTreasure(u)
            && !u.isInEurope());
    }

    /**
     * Is there treasure in or near a port, or a ship with it?  The spies
     * in the taverns know that, but not how much it is.
     */
    private boolean isTreasurePort(Colony colony) {
        return any(colony.getTile().getSurroundingTiles(0, LOOKOUT_RANGE), t ->
            any(t.getUnits(), u ->
                colony.getOwner().owns(u) && (TreasureFleetMission.isTreasure(u)
                    || any(u.getUnits(), TreasureFleetMission::isTreasure))));
    }

    /**
     * Shut the ports of the enemies whose fleet is not stronger than
     * ours, beginning where our troops will land.
     */
    private void blockade() {
        final Set<Location> landings = new HashSet<>();
        for (AIUnit au : getCarriers()) landings.add(au.getMission().getTarget());

        final Map<Colony, Double> values = new HashMap<>();
        for (Player p : enemies) {
            if (aiPlayer.getNavalRatio(p) < 0.5) continue;
            for (Colony c : p.getConnectedPortList()) {
                if (!c.getTile().isExploredBy(player)) continue;
                values.put(c, getValue(c)
                    + ((landings.contains(c)) ? 100 : 0));
            }
        }
        for (Colony c : byValue(values)) {
            for (int i = 0; i < BLOCKADE_SHIPS; i++) {
                if (ready.size() <= ((ports.size() + 1) / 3)) return;
                assign(c, ANYWHERE, u ->
                    !NavalMission.getBlockadeTiles(u, c).isEmpty());
            }
        }
    }

    /** What is it worth to lie off a port?  Stay where we are. */
    private double getValue(Colony colony) {
        int distance = FAR;
        for (Colony ours : ports) {
            distance = Math.min(distance,
                ours.getTile().getDistanceTo(colony.getTile()));
        }
        return colony.getUnitCount() - 0.3 * distance
            + ((isBlockaded(colony)) ? 5 : 0)
            + ((isTreasurePort(colony)) ? 20 : 0)
            + ((hasTreasure(colony.getOwner())) ? 5 : 0);
    }

    private static List<Colony> byValue(Map<Colony, Double> values) {
        return sort(values.keySet(), Comparator
            .comparingDouble((Colony c) -> values.get(c)).reversed()
            .thenComparing(Colony::getId));
    }

    private boolean isBlockaded(Colony colony) {
        return any(ready, au -> au.hasMission(NavalMission.class)
            && au.getMission().getTarget() == colony);
    }

    /**
     * Send privateers to the ports of others, in peace as well, but not
     * to those of our allies.
     */
    private void raid() {
        int wanted = aiPlayer.getSupportedPrivateers(1.0);
        final Map<Colony, Double> values = new HashMap<>();
        for (Player p : player.getGame().getLiveEuropeanPlayerList(player)) {
            if (!p.isColonial() || !NavalMission.mayRaid(player, p)) continue;
            for (Colony c : p.getConnectedPortList()) {
                if (c.getUnitCount() >= RAID_SIZE
                    && c.getTile().isExploredBy(player)
                    && !(aiPlayer.isPirate() && isGuarded(c))) {
                    values.put(c, getValue(c));
                }
            }
        }
        for (Colony c : byValue(values)) {
            if (wanted <= 0 || !any(ready, NavalCoordinator::isPrivateer)) return;
            if (assign(c, ANYWHERE, u -> u.hasAbility(Ability.PIRACY)
                    && !NavalMission.getBlockadeTiles(u, c).isEmpty())) wanted--;
        }
    }

    private static boolean isPrivateer(AIUnit au) {
        return au.getUnit().hasAbility(Ability.PIRACY);
    }

    /** Is this one of the privateers that we want for raiding? */
    private boolean isRaider(AIUnit au) {
        return transform(warships, NavalCoordinator::isPrivateer).indexOf(au)
            < aiPlayer.getWantedPrivateers() && isPrivateer(au);
    }

    /**
     * The other warships guard our ports, the largest first.
     */
    private void guard() {
        for (Colony c : ports) {
            if (!assign(c, ANYWHERE, null)) return;
        }
    }

    // Landings

    /**
     * Get the ships that take part in a landing.
     *
     * @return The carrier {@code AIUnit}s.
     */
    private List<AIUnit> getCarriers() {
        final List<AIUnit> ret = transform(transports, NavalCoordinator::isInvading);
        ret.addAll(transform(warships, NavalCoordinator::isInvading));
        return ret;
    }

    /**
     * Does a unit take part in a landing, until it is ashore?
     *
     * @param au The {@code AIUnit} to check.
     * @return True if it has a valid mission to do so.
     */
    public static boolean isInvading(AIUnit au) {
        return au.hasMission(InvasionMission.class) && au.getMission().isValid();
    }

    /**
     * Is this unit fighting on a landmass where we have no colony?
     *
     * @param au The {@code AIUnit} to check.
     * @return True if it landed there.
     */
    public static boolean isLanded(AIUnit au) {
        final Unit unit = au.getUnit();
        final Mission m = au.getMission(UnitSeekAndDestroyMission.class);
        if (m == null || !m.isValid() || !unit.hasTile() || unit.isOnCarrier()
            || !(m.getTarget() instanceof Settlement)) return false;
        final int land = unit.getTile().getContiguity();
        return m.getTarget().getTile().getContiguity() == land
            && !any(unit.getOwner().getColonyList(), c ->
                c.getTile().getContiguity() == land);
    }

    /**
     * Prepare a landing, if the strategy is to conquer.  There is one at
     * a time.  Once it has sailed, the next ones reinforce it as long as
     * it holds out.
     */
    private void planInvasion() {
        final List<AIUnit> loading = transform(getCarriers(), au ->
            !((InvasionMission)au.getMission()).isSailing());
        final List<AIUnit> waiting = transform(landUnits, au ->
            au.hasMission(InvasionMission.class) && !au.getUnit().isOnCarrier());
        // Troops that are aboard go, even if we have to defend meanwhile.
        final int aboard = sum(loading, au -> au.getUnit().getUnitCount());
        if (!aiPlayer.isOnCampaign() || ports.isEmpty()) {
            if (aboard > 0) return;
            cancel(loading);
            cancel(waiting);
            return;
        }

        // Go on with what we are doing, or find where we have the most
        // troops to spare.
        final InvasionMission current = (loading.isEmpty()) ? null
            : (InvasionMission)first(loading).getMission();
        final Map<Location, List<AIUnit>> troops = getTroops();
        Location rally = (current == null) ? null : current.getRally();
        if (rally == null) {
            rally = maximize(troops.keySet(), Comparator
                .comparingInt((Location l) -> troops.get(l).size())
                .thenComparing(Location::getId));
        }
        final List<AIUnit> available
            = troops.getOrDefault(rally, new ArrayList<>());
        final Colony target = (current != null) ? (Colony)current.getTarget()
            : chooseTarget(available.size(), rally);
        if (target == null) {
            cancel(loading);
            cancel(waiting);
            return;
        }

        // Find the ships.
        final int force = Math.min(aboard + available.size(),
            getForce(target));
        int space = 0;
        for (AIUnit au : loading) {
            space += au.getUnit().getCargoCapacity();
            join(au, target, rally);
        }
        final List<AIUnit> carriers = new ArrayList<>(transports);
        if (transports.isEmpty()) carriers.addAll(warships);
        for (AIUnit au : carriers) {
            if (space >= force) break;
            if (isInvading(au) || au.hasMission(TreasureFleetMission.class)) {
                continue;
            }
            space += au.getUnit().getCargoCapacity();
            if (au.getUnit().hasCargo()) {
                aiPlayer.callUp(au);
            } else {
                join(au, target, rally);
            }
        }
        if (Math.min(force, space) < InvasionMission.MINIMUM_FORCE) {
            cancel(transform(getCarriers(), au ->
                    !((InvasionMission)au.getMission()).isSailing()));
            cancel(waiting);
            return;
        }

        if (current == null && waiting.isEmpty()) {
            logger.info("AI " + player.getNation().getSuffix() + " navy, turn "
                + player.getGame().getTurn().getNumber() + ": prepares to take "
                + target.getName() + " of "
                + target.getOwner().getNation().getSuffix() + " with "
                + Math.min(force, space) + " units from " + rally);
        }

        // Find the troops.
        final List<AIUnit> chosen = available.subList(0,
            Math.max(0, Math.min(force, space) - aboard));
        for (AIUnit au : waiting) {
            if (!chosen.contains(au)) au.changeMission(null);
        }
        for (AIUnit au : chosen) join(au, target, rally);
    }

    private static void cancel(List<AIUnit> aiUnits) {
        for (AIUnit au : aiUnits) au.changeMission(null);
    }

    private static void join(AIUnit au, Colony target, Location rally) {
        final InvasionMission im = au.getMission(InvasionMission.class);
        if (im != null && im.getTarget() == target && im.getRally() == rally) {
            return;
        }
        au.dropTransport(); // No other ship has to come
        au.changeMission(new InvasionMission(au.getAIMain(), au, target, rally));
    }

    /**
     * Find the troops that can gather at each port, or in Europe.
     * Leaves a garrison in every colony.
     *
     * @return The available troops per {@code Location}, those that are
     *     on their way first.
     */
    private Map<Location, List<AIUnit>> getTroops() {
        final Map<Location, List<AIUnit>> ret = new HashMap<>();
        final List<AIUnit> field = new ArrayList<>();
        final Map<Colony, AIUnit> garrison = new HashMap<>();
        final Europe europe = player.getEurope();
        for (AIUnit au : sort(landUnits, Comparator
                .comparing((AIUnit au) -> !au.hasMission(InvasionMission.class))
                .thenComparing(AIUnit::getId))) {
            final Unit unit = au.getUnit();
            if (!MilitaryCoordinator.isUnitHandledByMilitaryCoordinator().test(au)
                || unit.isOnCarrier() || unit.isDamaged() || isLanded(au)) {
                continue;
            }
            if (unit.isInEurope()) {
                appendToMapList(ret, europe, au);
            } else if (unit.hasTile()) {
                final Colony colony = unit.getTile().getColony();
                if (colony != null && !au.hasMission(InvasionMission.class)
                    && garrison.putIfAbsent(colony, au) == null) continue;
                field.add(au);
            }
        }
        for (Colony port : ports) {
            for (AIUnit au : field) {
                final Tile tile = au.getUnit().getTile();
                if (tile.getContiguity() == port.getTile().getContiguity()
                    && tile.getDistanceTo(port.getTile()) <= RALLY_RANGE) {
                    appendToMapList(ret, port, au);
                }
            }
        }
        return ret;
    }

    /**
     * How many units does it take to conquer a colony?
     *
     * @param colony The {@code Colony}.
     * @return The number of units.
     */
    private static int getForce(Colony colony) {
        final int defenders = count(colony.getTile().getUnits(), u ->
            !u.isNaval() && u.isOffensiveUnit());
        final int walls = (colony.getStockade() == null) ? 0
            : colony.getStockade().getLevel();
        return 3 + (3 * defenders + 1) / 2 + 2 * walls;
    }

    /**
     * Choose the colony to conquer.  Stick to a landing that is going on.
     *
     * @param available The number of troops available.
     * @param rally Where the troops are.
     * @return The {@code Colony}, or null if there is nothing suitable.
     */
    private Colony chooseTarget(int available, Location rally) {
        if (available < InvasionMission.MINIMUM_FORCE) return null;
        final Set<Location> current = new HashSet<>();
        for (AIUnit au : landUnits) {
            if (isInvading(au) || isLanded(au)) {
                current.add(au.getMission().getTarget());
            }
        }
        Colony best = null;
        double bestValue = 0.0;
        for (Player p : enemies) {
            for (Colony c : aiPlayer.getInvasionTargets(p)) {
                final boolean started = current.contains(c);
                final int force = getForce(c);
                if (!started && force > available) continue;
                final int distance = (rally.getTile() == null) ? FAR
                    : rally.getTile().getDistanceTo(c.getTile());
                final double value = (c.getUnitCount() + 3.0)
                    / (force + distance / 8.0) * ((started) ? 3.0 : 1.0);
                if (bestValue < value) {
                    best = c;
                    bestValue = value;
                }
            }
        }
        return best;
    }
}
