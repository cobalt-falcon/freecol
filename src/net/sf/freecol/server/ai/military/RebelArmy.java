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

package net.sf.freecol.server.ai.military;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;


/**
 * The army of a rebellion takes back the colonies that the mother
 * country occupies, when the garrison is weak enough.
 *
 * The walls are the strength of a rebellion: as long as royal troops are
 * in the field the army defends, and attacks besiegers in the open from
 * within the walls when the odds are good.  The arms and horses in store
 * go to the soldiers.
 *
 * Once an occupied colony is left with a small garrison, and no other
 * royal troops are near, it is time to attack.  Every colony keeps a
 * guard, and as many troops as there are enemies in sight.  The others
 * attack together or not at all: if there are not enough of them nearby
 * they first gather in the colony closest to the target, and the fast
 * wait for the slow.  The rest of the army is left to the
 * {@link MilitaryCoordinator}.
 */
public final class RebelArmy {

    /** Enemies in the open this close to a colony are a threat to it. */
    private static final int THREAT_RANGE = 3;

    /** The most troops that a threat keeps in one colony. */
    private static final int MAX_GARRISON = 6;

    /**
     * Troops that need more turns than this do not attack yet, unless it
     * is further from our closest colony.
     */
    private static final int STRIKE_TURNS = 2;

    /** But no attacker spends more turns than this in the open. */
    private static final int MAX_MARCH = 4;

    /** Troops that need more turns than this are not called up. */
    private static final int GATHER_TURNS = 8;

    /** The least probability of winning for a sortie. */
    private static final double SORTIE_ODDS = 0.5;

    /** A settlement of this size or smaller does without a guard. */
    private static final int HAMLET = 2;

    /** A garrison that takes more fights to beat is left alone. */
    private static final double MAX_HITS = 3.5;

    /** With more enemies than this around a colony it is left alone. */
    private static final int MAX_FIELD = 1;

    /** How much stronger than needed the attack has to be. */
    private static final double MARGIN = 1.25;

    /** An attack that is under way goes on with less than that. */
    private static final double MARGIN_UNDER_WAY = 0.75;

    /** How much more attractive a target is once troops march on it. */
    private static final int COMMITMENT = 8;

    /** A colony that is not larger needs all of its people at work. */
    static final int SMALL = 3;

    private final EuropeanAIPlayer aiPlayer;
    private final Player player;
    private final Map<String, Integer> turns = new HashMap<>();
    private final LogBuilder lb;


    /**
     * Take command.
     *
     * @param aiPlayer The rebel player.
     * @param lb A {@code LogBuilder} to log to.
     */
    public RebelArmy(EuropeanAIPlayer aiPlayer, LogBuilder lb) {
        this.aiPlayer = aiPlayer;
        this.player = aiPlayer.getPlayer();
        this.lb = lb;
    }

    /**
     * Give orders to the troops that can take back a colony or drive off
     * besiegers.
     *
     * @param army The whole army.
     * @return The {@code AIUnit}s that got their orders.
     */
    public Set<AIUnit> command(Collection<AIUnit> army) {
        // The hash code of an AIUnit changes with its mission.
        final Set<AIUnit> used
            = Collections.newSetFromMap(new IdentityHashMap<>());
        final Player mother = player.getMotherCountry();
        if (!player.isRebel() || mother == null) return used;
        lb.add("\n  Rebel army:");
        final List<Tile> enemies = mother.getUnits()
            .filter(u -> !u.isNaval() && u.isOffensiveUnit() && u.isOnTile()
                && u.getTile().getSettlement() == null
                && player.canSee(u.getTile()))
            .map(Unit::getTile).collect(Collectors.toList());
        sortie(army, mother, used);
        equip(used, enemies);
        final List<Colony> ours = player.getColonyList();
        final List<Target> targets = mother.getColonies()
            .filter(c -> c.getTile().isExploredBy(player))
            .map(c -> new Target(c, ours, army.stream()
                    .anyMatch(au -> isAttacking(au, c))))
            .filter(t -> t.hits <= MAX_HITS
                && getThreat(t.colony.getTile(), enemies) <= MAX_FIELD)
            .sorted(Comparator.comparingInt(Target::getCost)
                .thenComparing(t -> t.colony.getId()))
            .collect(Collectors.toList());
        if (targets.isEmpty()) return used;
        final List<AIUnit> free = getFreeTroops(army, enemies);
        free.removeAll(used);
        for (Target target : targets) {
            if (free.isEmpty()) break;
            final List<AIUnit> troops = free.stream()
                .filter(au -> getTurns(au.getUnit(), target.colony.getTile())
                    <= GATHER_TURNS)
                .sorted(Comparator.comparingDouble((AIUnit au) ->
                        -target.getHits(au.getUnit()))
                    .thenComparing(au -> au.getUnit().getId()))
                .collect(Collectors.toList());
            // Attack with those who are near, or as near as they get.
            final Colony base = getBase(troops, target.colony);
            final int strike = (base == null) ? STRIKE_TURNS
                : Math.max(STRIKE_TURNS, Math.min(MAX_MARCH,
                        1 + getTurns(getSlowest(troops), base.getTile(),
                            target.colony.getTile())));
            final double margin = (target.underWay) ? MARGIN_UNDER_WAY
                : MARGIN;
            List<AIUnit> group = null;
            for (int i = 0; group == null && i <= strike; i++) {
                final int limit = i;
                group = target.choose(troops.stream()
                    .filter(au -> getTurns(au.getUnit(),
                            target.colony.getTile()) <= limit)
                    .collect(Collectors.toList()), margin);
            }
            if (group != null) {
                final int slowest = group.stream()
                    .mapToInt(au -> getTurns(au.getUnit(),
                            target.colony.getTile())).max().orElse(0);
                lb.add(" attack ", target.colony.getName(), " (", target.hits,
                    ") in ", slowest, " turns with ", group.size());
                for (AIUnit au : group) {
                    // The fast wait for the slow, to arrive together.
                    final Colony here = au.getUnit().getTile().getColony();
                    if (here != null && player.owns(here)
                        && getTurns(au.getUnit(), target.colony.getTile())
                            < slowest) {
                        defend(au, here);
                    } else {
                        attack(au, target.colony);
                    }
                }
            } else if ((group = target.choose(troops, MARGIN)) != null) {
                // Or gather those who are not.
                if (base == null) continue;
                lb.add(" gather ", group.size(), " at ", base.getName(),
                    " for ", target.colony.getName(), " (", target.hits, ")");
                for (AIUnit au : group) defend(au, base);
            } else {
                continue;
            }
            free.removeAll(group);
            used.addAll(group);
        }
        return used;
    }

    /**
     * Give the arms and horses in store to the soldiers.  Without enough
     * of them others take up arms, as many as there are enemies near.
     *
     * @param used The {@code AIUnit}s with orders.
     * @param enemies Where the enemies in the open are.
     */
    private void equip(Set<AIUnit> used, List<Tile> enemies) {
        for (Colony colony : player.getColonyList()) {
            arm(colony, 1 + getThreat(colony.getTile(), enemies)
                - (int)colony.getTile().getUnits()
                    .filter(u -> !u.isNaval() && u.isArmed()).count(), used);
        }
    }

    /**
     * Give the arms and horses in store to the soldiers in a colony, and
     * call up some of its people.
     *
     * @param colony The {@code Colony}.
     * @param needed The number of people that have to take up arms.
     */
    void arm(Colony colony, int needed) {
        arm(colony, needed, Collections.emptySet());
    }

    /**
     * Give the arms and horses in store to the soldiers in a colony, and
     * call up some of its people.
     *
     * @param colony The {@code Colony}.
     * @param needed The number of people that have to take up arms.
     * @param used The {@code AIUnit}s with orders.
     */
    private void arm(Colony colony, int needed, Set<AIUnit> used) {
        final List<Unit> men = Stream.concat(colony.getTile().getUnits(),
                colony.getUnits())
            .filter(u -> u.isPerson() && !u.isMounted()
                && (u.hasDefaultRole() || u.isArmed()))
            .distinct()
            .sorted(Comparator.comparingInt((Unit u) ->
                    (u.isArmed()) ? 1 : (isSoldier(u)) ? 0 : 2)
                .thenComparingInt(Unit::getSkillLevel)
                .thenComparing(Unit::getId))
            .collect(Collectors.toList());
        for (Unit unit : men) {
            final boolean armed = unit.isArmed();
            if (!armed && !isSoldier(unit) && needed <= 0) break;
            final AIUnit au = aiPlayer.getAIMain().getAIUnit(unit);
            final Role role = unit.getSortedMilitaryRoles().stream()
                .filter(r -> r.getOffence() > unit.getRole().getOffence()
                    && colony.canProvideGoods(unit.getGoodsDifference(r,
                            r.getMaximumCount())))
                .findFirst().orElse(null);
            if (role == null || au == null || used.contains(au)
                || (!unit.isOnTile() && (colony.getUnitCount() <= SMALL
                        || !AIMessage.askPutOutsideColony(au)))) continue;
            if (au.equipForRole(role) && !armed) {
                lb.add(" arm ", unit, " in ", colony.getName());
                defend(au, colony);
                needed--;
            }
        }
    }

    private static boolean isSoldier(Unit unit) {
        return unit.hasAbility(Ability.EXPERT_SOLDIER);
    }

    /**
     * Attack the besiegers next to our colonies.  An attacker stays
     * behind the walls, while the enemy is in the open.
     *
     * @param army The whole army.
     * @param mother The enemy.
     * @param used The {@code AIUnit}s with orders, updated.
     */
    private void sortie(Collection<AIUnit> army, Player mother,
                        Set<AIUnit> used) {
        for (Colony colony : player.getColonyList()) {
            final Tile tile = colony.getTile();
            final List<AIUnit> here = army.stream()
                .filter(au -> au.getUnit().getTile() == tile
                    && !au.getUnit().isOnCarrier() && !used.contains(au))
                .sorted(Comparator.comparing(au -> au.getUnit().getId()))
                .collect(Collectors.toCollection(ArrayList::new));
            for (Tile t : tile.getSurroundingTiles(1)) {
                if (here.isEmpty()) break;
                if (!t.isLand() || t.hasSettlement()) continue;
                final Unit enemy = t.getDefendingUnit(here.get(0).getUnit());
                if (enemy == null || enemy.getOwner() != mother
                    || enemy.isNaval()) continue;
                // One failure should not save the enemy.
                final List<AIUnit> group = here.stream()
                    .filter(au -> getOdds(au.getUnit(), enemy) >= SORTIE_ODDS)
                    .sorted(Comparator.comparingDouble((AIUnit au) ->
                            -getOdds(au.getUnit(), enemy))
                        .thenComparing(au -> au.getUnit().getId()))
                    .limit(2).collect(Collectors.toList());
                for (AIUnit au : group) {
                    order(au, () -> new UnitSeekAndDestroyMission(
                            au.getAIMain(), au, enemy));
                }
                if (!group.isEmpty()) {
                    lb.add(" sortie from ", colony.getName(), " at ", enemy);
                }
                here.removeAll(group);
                used.addAll(group);
            }
        }
    }

    private static double getOdds(Unit unit, Unit enemy) {
        return unit.getGame().getCombatModel()
            .calculateCombatOdds(unit, enemy).win;
    }

    /**
     * Which troops can leave?  The best defenders that are least useful
     * in an attack stay to guard the colonies.
     *
     * @param army The whole army.
     * @param enemies Where the enemies in the open are.
     * @return A list of {@code AIUnit}s.
     */
    private List<AIUnit> getFreeTroops(Collection<AIUnit> army,
                                       List<Tile> enemies) {
        final List<AIUnit> free = army.stream()
            .filter(au -> au.getUnit().isOnTile())
            .sorted(Comparator.comparing(au -> au.getUnit().getId()))
            .collect(Collectors.toCollection(ArrayList::new));
        for (Colony colony : player.getColonyList()) {
            final Tile tile = colony.getTile();
            free.removeAll(free.stream()
                .filter(au -> au.getUnit().getTile() == tile)
                .sorted(Comparator.comparingInt(RebelArmy::guardRank)
                    .thenComparing(au -> au.getUnit().getId()))
                .limit(Math.max((colony.getUnitCount() <= HAMLET) ? 0 : 1,
                                Math.min(MAX_GARRISON,
                                    getThreat(tile, enemies))))
                .collect(Collectors.toList()));
        }
        return free;
    }

    /** How many enemies in the open are near a tile? */
    private static int getThreat(Tile tile, List<Tile> enemies) {
        return (int)enemies.stream()
            .filter(t -> t.getContiguity() == tile.getContiguity()
                && t.getDistanceTo(tile) <= THREAT_RANGE).count();
    }

    /** Foot soldiers stay, guns and cavalry are for the attack. */
    private static int guardRank(AIUnit au) {
        return (au.getUnit().hasAbility(Ability.BOMBARD)) ? 2
            : (au.getUnit().isMounted()) ? 1 : 0;
    }

    /**
     * Where do the troops gather?
     *
     * @param group The troops.
     * @param target The {@code Colony} to attack.
     * @return Our closest colony, or null if there is none.
     */
    private Colony getBase(List<AIUnit> group, Colony target) {
        if (group.isEmpty()) return null;
        final Unit unit = group.get(0).getUnit();
        return player.getColonies()
            .filter(c -> c.getTile().getContiguity()
                    == target.getTile().getContiguity()
                && getTurns(unit, c.getTile()) < Unit.MANY_TURNS)
            .min(Comparator.comparingInt((Colony c) ->
                    c.getTile().getDistanceTo(target.getTile()))
                .thenComparing(Colony::getId))
            .orElse(null);
    }

    private static Unit getSlowest(List<AIUnit> group) {
        return group.stream().map(AIUnit::getUnit)
            .min(Comparator.comparingInt(Unit::getInitialMovesLeft)).get();
    }

    /**
     * How long does a unit march?  Asked once for a tile and a speed.
     *
     * @param unit The {@code Unit} to march.
     * @param to The {@code Tile} to go to.
     * @return The number of turns, {@code Unit.MANY_TURNS} if it can not
     *     get there over land.
     */
    private int getTurns(Unit unit, Tile to) {
        return getTurns(unit, unit.getTile(), to);
    }

    /**
     * How long would a unit march?
     *
     * @param unit The {@code Unit} to march.
     * @param from The {@code Tile} to start from.
     * @param to The {@code Tile} to go to.
     * @return The number of turns, {@code Unit.MANY_TURNS} if it can not
     *     get there over land.
     */
    private int getTurns(Unit unit, Tile from, Tile to) {
        if (from == to) return 0;
        final int moves = Math.max(1, unit.getInitialMovesLeft());
        // Not even roads all the way would do.
        if (from.getContiguity() != to.getContiguity()
            || from.getDistanceTo(to) > GATHER_TURNS * moves) {
            return Unit.MANY_TURNS;
        }
        return turns.computeIfAbsent(from.getId() + ">" + to.getId() + "/"
            + moves, k -> {
                final PathNode path = unit.findPath(from, to);
                return (path == null) ? Unit.MANY_TURNS : path.getTotalTurns();
            });
    }

    private static boolean isAttacking(AIUnit au, Colony colony) {
        return au.getMission() instanceof UnitSeekAndDestroyMission
            && au.getMission().getTarget() == colony;
    }

    private void attack(AIUnit au, Colony colony) {
        if (!isAttacking(au, colony)) {
            order(au, () -> new UnitSeekAndDestroyMission(au.getAIMain(), au,
                                                          colony));
        }
    }

    private void defend(AIUnit au, Colony colony) {
        if (!(au.getMission() instanceof DefendSettlementMission
                && au.getMission().getTarget() == colony)) {
            order(au, () -> new DefendSettlementMission(au.getAIMain(), au,
                                                        colony));
        }
    }

    private void order(AIUnit au, Supplier<Mission> orders) {
        final Location old = (au.getMission() == null) ? null
            : au.getMission().getTarget();
        au.changeMission(orders.get());
        aiPlayer.updateTransport(au, old, lb);
    }


    /** An occupied colony, with what it takes to free it. */
    private static final class Target {

        private final Colony colony;

        /** The strongest defender, or null if there are only settlers. */
        private final Unit defender;

        /** The number of fights to win. */
        private final double hits;

        /** The distance to our closest colony. */
        private final int distance;

        /** Are there troops with orders to attack it? */
        private final boolean underWay;


        /**
         * Our people in the colony tell us how many soldiers there are.
         */
        private Target(Colony colony, List<Colony> ours, boolean underWay) {
            this.colony = colony;
            this.underWay = underWay;
            this.distance = ours.stream()
                .filter(c -> c.getTile().getContiguity()
                    == colony.getTile().getContiguity())
                .mapToInt(c -> c.getTile().getDistanceTo(colony.getTile()))
                .min().orElse(100);
            final List<Unit> troops = colony.getTile().getUnits()
                .filter(u -> !u.isNaval() && u.isDefensiveUnit())
                .collect(Collectors.toList());
            // Artillery is damaged first, and one more victory opens
            // the gates, but settlers are easily beaten.
            this.hits = 0.5 + troops.stream()
                .mapToInt(u -> (u.hasAbility(Ability.BOMBARD)) ? 2 : 1).sum();
            this.defender = troops.stream()
                .max(Comparator.comparingDouble((Unit u) ->
                        u.getGame().getCombatModel().getDefencePower(null, u))
                    .thenComparing(Unit::getId)).orElse(null);
        }

        /** Large, near and weakly defended is best. */
        private int getCost() {
            return (int)(4 * hits) + distance - colony.getUnitCount() / 2
                - ((underWay) ? COMMITMENT : 0);
        }

        /** The fights that a unit wins in two turns, on average. */
        private double getHits(Unit unit) {
            if (defender == null) return 1.0;
            final double p = getOdds(unit, defender);
            return p * (1.0 + p);
        }

        /**
         * Choose the troops for the attack.
         *
         * @param troops The available {@code AIUnit}s, the best first.
         * @param margin How much stronger than needed to be.
         * @return The {@code AIUnit}s to use, or null if there are not
         *     enough of them.
         */
        private List<AIUnit> choose(List<AIUnit> troops, double margin) {
            double sum = 0.0;
            for (int i = 0; i < troops.size(); i++) {
                sum += getHits(troops.get(i).getUnit());
                if (sum >= margin * hits) {
                    return new ArrayList<>(troops.subList(0, i + 1));
                }
            }
            return null;
        }
    }
}
