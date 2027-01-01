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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.REFAIPlayer;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;


/**
 * The command of an expeditionary force ashore.
 *
 * Every captured colony gets a small garrison.  All other troops march
 * on, in columns, to the next rebel colony, over land where they can and
 * by ship where they must.
 *
 * Distances are counted in tiles and paths are searched once for all
 * units on the same tile, as a path for every soldier makes the turns of
 * the mother country very slow.
 */
public final class RoyalArmy {

    /** The troops sent to one colony before another is attacked too. */
    private static final int COLUMN = 8;

    /** The enemies this close to a colony are a threat to it. */
    private static final int THREAT_RANGE = 4;

    /** The most troops ever kept in one colony. */
    private static final int MAX_GARRISON = 5;

    /** The furthest a colony without troops calls for them. */
    private static final int RELIEF_RANGE = 8;

    /** The most troops shipped from our ports to one colony. */
    private static final int MAX_LANDING = 3 * COLUMN;

    private final REFAIPlayer aiPlayer;
    private final Player player;
    private final List<Colony> targets;
    private final Map<Colony, Integer> marching = new HashMap<>();
    private final Map<String, Boolean> reachable = new HashMap<>();
    private final LogBuilder lb;


    /**
     * Take command.
     *
     * @param aiPlayer The mother country.
     * @param lb A {@code LogBuilder} to log to.
     */
    public RoyalArmy(REFAIPlayer aiPlayer, LogBuilder lb) {
        this.aiPlayer = aiPlayer;
        this.player = aiPlayer.getPlayer();
        this.lb = lb;
        this.targets = player.getRebels().stream()
            .flatMap(Player::getColonies)
            .sorted(Comparator.comparing(Colony::getId))
            .collect(Collectors.toList());
    }

    /**
     * Is this a soldier under this command?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return True if so.
     */
    private static boolean isTroop(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        return unit != null && !unit.isDisposed() && !unit.isNaval()
            && unit.isOffensiveUnit()
            && !unit.hasAbility(Ability.SPEAK_WITH_CHIEF);
    }

    /**
     * Give orders to all troops that are in America, or on their way.
     *
     * @param aiUnits All {@code AIUnit}s of the mother country.
     */
    public void determineMissions(Collection<AIUnit> aiUnits) {
        lb.add("\n  Royal army:");
        final List<AIUnit> ashore = new ArrayList<>();
        final Map<Unit, List<AIUnit>> aboard = new HashMap<>();
        for (AIUnit au : aiUnits) {
            if (!isTroop(au)) continue;
            final Unit unit = au.getUnit();
            if (unit.isOnTile()) {
                ashore.add(au);
            } else if (unit.isOnCarrier()) {
                aboard.computeIfAbsent(unit.getCarrier(),
                    k -> new ArrayList<>()).add(au);
            }
        }
        ashore.sort(Comparator.comparing(au -> au.getUnit().getId()));

        placeGarrisons(ashore);
        if (targets.isEmpty()) return;
        huntRaiders(ashore);

        // Whoever is on the march goes on.
        final List<AIUnit> free = new ArrayList<>();
        for (AIUnit au : ashore) {
            final Colony target = getRebelTarget(au);
            if (target != null) {
                marching.merge(target, 1, Integer::sum);
            } else {
                free.add(au);
            }
        }
        final List<Map.Entry<Unit, List<AIUnit>>> ships
            = new ArrayList<>(aboard.entrySet());
        ships.sort(Comparator.comparing(e -> e.getKey().getId()));
        for (Map.Entry<Unit, List<AIUnit>> e : ships) {
            orderPassengers(e.getKey(), e.getValue());
        }

        // The units nearest to the enemy choose first.
        final Map<AIUnit, Integer> distance = new HashMap<>();
        for (AIUnit au : free) {
            final Tile tile = au.getUnit().getTile();
            distance.put(au, targets.stream()
                .mapToInt(c -> c.getTile().getDistanceTo(tile))
                .min().orElse(0));
        }
        free.sort(Comparator.comparingInt((AIUnit au) -> distance.get(au))
            .thenComparing(au -> au.getUnit().getId()));
        for (AIUnit au : free) {
            final Colony target = chooseTarget(au.getUnit(),
                                               au.getUnit().getTile());
            final Colony port;
            if (target != null) {
                attack(au, target);
            } else if ((port = getNearestPort(au.getUnit().getTile()))
                != null) {
                defend(au, port);
            }
        }
    }

    /**
     * Get our nearest port on the same land.
     *
     * @param from The {@code Tile} to start from.
     * @return The {@code Colony}, or null if there is none.
     */
    private Colony getNearestPort(Tile from) {
        return player.getConnectedPortList().stream()
            .filter(c -> c.getTile().getContiguity() == from.getContiguity())
            .min(Comparator.comparingInt((Colony c) ->
                    c.getTile().getDistanceTo(from))
                .thenComparing(Colony::getId))
            .orElse(null);
    }

    /**
     * Keep the troops that a colony needs, and call them in when there
     * are none.
     *
     * @param ashore The troops ashore, those with orders are removed.
     */
    private void placeGarrisons(List<AIUnit> ashore) {
        final List<Colony> ours = player.getColonyList();
        if (ours.isEmpty()) return;
        // Never leave more than half of the army behind.
        final int normal = (ours.size() * 4 > ashore.size()) ? 1 : 2;
        ours.sort(Comparator.comparingInt(Colony::getUnitCount).reversed()
            .thenComparing(Colony::getId));
        final Map<Colony, Integer> wanted = new HashMap<>();
        for (Colony colony : ours) {
            final int threat = (int)getRebelTroops()
                .filter(u -> u.getTile().getContiguity()
                        == colony.getTile().getContiguity()
                    && u.getTile().getDistanceTo(colony.getTile())
                        <= THREAT_RANGE
                    && player.canSee(u.getTile()))
                .count();
            int n = Math.min(MAX_GARRISON, normal + (threat + 1) / 2);
            // Foot soldiers stay, cavalry rides, guns are for the attack.
            final List<AIUnit> here = ashore.stream()
                .filter(au -> au.getUnit().getTile() == colony.getTile())
                .sorted(Comparator.comparingInt(RoyalArmy::garrisonRank)
                    .thenComparing(au -> !isDefending(au, colony))
                    .thenComparing(au -> au.getUnit().getId()))
                .limit(n).collect(Collectors.toList());
            for (AIUnit au : here) defend(au, colony);
            ashore.removeAll(here);
            wanted.put(colony, n - here.size());
        }
        // Only an empty or a threatened colony calls for others.
        for (Colony colony : ours) {
            int n = wanted.get(colony);
            if (n <= 0 || (n < normal
                    && colony.getTile().getUnits().anyMatch(u ->
                        !u.isNaval() && u.isOffensiveUnit()))) continue;
            final Tile tile = colony.getTile();
            final List<AIUnit> called = ashore.stream()
                .filter(au -> au.getUnit().getTile().getContiguity()
                        == tile.getContiguity()
                    && au.getUnit().getTile().getDistanceTo(tile)
                        <= RELIEF_RANGE)
                .sorted(Comparator.comparing((AIUnit au) ->
                        !isDefending(au, colony))
                    .thenComparingInt(RoyalArmy::garrisonRank)
                    .thenComparingInt(au ->
                        au.getUnit().getTile().getDistanceTo(tile))
                    .thenComparing(au -> au.getUnit().getId()))
                .limit(n).collect(Collectors.toList());
            for (AIUnit au : called) defend(au, colony);
            ashore.removeAll(called);
        }
    }

    /**
     * Cavalry rides out against rebels in the open near our colonies.
     *
     * @param ashore The troops ashore, those with orders are removed.
     */
    private void huntRaiders(List<AIUnit> ashore) {
        final List<Colony> ours = player.getColonyList();
        final List<Unit> raiders = getRebelTroops()
            .filter(u -> u.getTile().getSettlement() == null
                && player.canSee(u.getTile())
                && ours.stream().anyMatch(c -> c.getTile().getContiguity()
                        == u.getTile().getContiguity()
                    && c.getTile().getDistanceTo(u.getTile())
                        <= THREAT_RANGE))
            .sorted(Comparator.comparing(Unit::getId))
            .collect(Collectors.toList());
        final Set<Tile> seen = new HashSet<>();
        for (Unit raider : raiders) {
            final Tile tile = raider.getTile();
            if (!seen.add(tile)) continue;
            final AIUnit hunter = ashore.stream()
                .filter(au -> au.getUnit().isMounted()
                    && au.getUnit().getTile().getDistanceTo(tile)
                        <= THREAT_RANGE
                    && isReachable(au.getUnit(), tile))
                .min(Comparator.comparingInt((AIUnit au) ->
                        au.getUnit().getTile().getDistanceTo(tile))
                    .thenComparing(au -> au.getUnit().getId()))
                .orElse(null);
            if (hunter == null) continue;
            if (hunter.getMission() == null
                || hunter.getMission().getTarget() != raider) {
                order(hunter, () -> new UnitSeekAndDestroyMission(
                        hunter.getAIMain(), hunter, raider));
            }
            ashore.remove(hunter);
        }
    }

    /**
     * The troops aboard a ship go ashore together.  Orders that can
     * still be carried out are not changed.
     *
     * @param ship The ship.
     * @param troops The troops aboard.
     */
    private void orderPassengers(Unit ship, List<AIUnit> troops) {
        Colony target = null;
        for (AIUnit au : troops) {
            if ((target = getRebelTarget(au)) != null) break;
        }
        if (target == null) {
            final Tile from = (ship.hasTile()) ? ship.getTile()
                : ship.getFullEntryLocation();
            if (from == null) return;
            target = targets.stream()
                .filter(Colony::isConnectedPort)
                .min(Comparator.comparingInt((Colony c) -> getCost(c, from))
                    .thenComparing(Colony::getId))
                .orElse(null);
            if (target == null) {
                // No enemy port is left, land in one of ours.
                player.getConnectedPortList().stream()
                    .min(Comparator.comparingInt((Colony c) ->
                            c.getTile().getDistanceTo(from))
                        .thenComparing(Colony::getId))
                    .ifPresent(c -> {
                            for (AIUnit au : troops) defend(au, c);
                        });
                return;
            }
        }
        for (AIUnit au : troops) {
            if (getRebelTarget(au) == null) {
                attack(au, target);
            } else {
                marching.merge(getRebelTarget(au), 1, Integer::sum);
            }
        }
    }

    /**
     * Choose the colony to march to.
     *
     * @param unit The {@code Unit} that will go.
     * @param from The {@code Tile} it starts from.
     * @return The best {@code Colony}, or null if there is none.
     */
    private Colony chooseTarget(Unit unit, Tile from) {
        final List<Colony> byLand = targets.stream()
            .filter(c -> c.getTile().getContiguity() == from.getContiguity())
            .sorted(Comparator.comparingInt((Colony c) -> getCost(c, from))
                .thenComparing(Colony::getId))
            .collect(Collectors.toList());
        for (Colony c : byLand) {
            if (isReachable(unit, c.getTile())) return c;
        }
        // The enemy is overseas.  Ships take on troops in our ports.
        final Colony here = from.getColony();
        if ((here == null || !here.isConnectedPort())
            && getNearestPort(from) != null) return null;
        return targets.stream()
            .filter(c -> c.isConnectedPort()
                && marching.getOrDefault(c, 0) < MAX_LANDING)
            .min(Comparator.comparingInt((Colony c) -> getCost(c, from))
                .thenComparing(Colony::getId))
            .orElse(null);
    }

    /**
     * How unattractive is a target?  Near and weakly walled is best, and
     * a column that is not complete comes before a new one.
     *
     * @param colony The rebel {@code Colony}.
     * @param from The {@code Tile} to start from.
     * @return The cost, about in tiles.
     */
    private int getCost(Colony colony, Tile from) {
        final int n = marching.getOrDefault(colony, 0);
        return colony.getTile().getDistanceTo(from)
            + ((colony.hasStockade()) ? 2 * colony.getStockade().getLevel() : 0)
            - ((colony.isConnectedPort()) ? 3 : 0)
            + ((n == 0) ? 3 : (n < COLUMN) ? 0 : 3 * (n / COLUMN) + 3);
    }

    /**
     * Can the enemy be reached over land?  Asked once for a tile.
     */
    private boolean isReachable(Unit unit, Tile to) {
        final Tile from = unit.getTile();
        return from.getContiguity() == to.getContiguity()
            && reachable.computeIfAbsent(from.getId() + ">" + to.getId(),
                k -> unit.findPath(to) != null);
    }

    private Stream<Unit> getRebelTroops() {
        return player.getRebels().stream().flatMap(Player::getUnits)
            .filter(u -> !u.isNaval() && u.isOffensiveUnit() && u.isOnTile());
    }

    private static int garrisonRank(AIUnit au) {
        return (au.getUnit().hasAbility(Ability.BOMBARD)) ? 2
            : (au.getUnit().isMounted()) ? 1 : 0;
    }

    private static boolean isDefending(AIUnit au, Colony colony) {
        return au.getMission() instanceof DefendSettlementMission
            && au.getMission().getTarget() == colony;
    }

    /**
     * The rebel colony a unit has to attack.
     *
     * @return The {@code Colony}, or null if the orders are outdated.
     */
    private Colony getRebelTarget(AIUnit au) {
        final Mission m = au.getMission();
        final Location target = (m instanceof UnitSeekAndDestroyMission)
            ? m.getTarget() : null;
        return (target instanceof Colony && targets.contains(target)
            && m.isValid()) ? (Colony)target : null;
    }

    private void defend(AIUnit au, Colony colony) {
        if (!isDefending(au, colony)) {
            order(au, () -> new DefendSettlementMission(au.getAIMain(), au,
                                                        colony));
        }
    }

    private void attack(AIUnit au, Colony target) {
        order(au, () -> new UnitSeekAndDestroyMission(au.getAIMain(), au,
                                                      target));
        marching.merge(target, 1, Integer::sum);
    }

    /**
     * Give new orders.  A new mission takes the place of the old one at
     * once, so the old target must be read before it is made.
     */
    private void order(AIUnit au, Supplier<Mission> orders) {
        final Location old = (au.getMission() == null) ? null
            : au.getMission().getTarget();
        final Mission mission = au.changeMission(orders.get());
        aiPlayer.updateTransport(au, old, lb);
        lb.add(" ", mission);
    }
}
