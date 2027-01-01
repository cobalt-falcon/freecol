/**
 *  Copyright (C) 2002-2024  The FreeCol Team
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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import java.util.logging.Logger;

import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;

import net.sf.freecol.common.model.AIProfile;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.ai.mission.PioneeringMission;


/**
 * Links the colonies of a computer player by road, first to each other
 * and then to good neighbours.  One road at a time, so that it gets
 * finished and other land is worked as well.  The pioneers do the work
 * like any other improvement of a tile.  See .codex/ROADS.md.
 */
final class RoadPlanner {

    private static final Logger logger = Logger.getLogger(RoadPlanner.class.getName());

    /** How often a player without a road to build thinks of one. */
    static final int INTERVAL = 5;

    /** The chance to start one then, and what a step of character does. */
    private static final int CHANCE = 40, OWN_STEP = 10, NEIGHBOUR_STEP = 5;

    /** The most tiles to build on, to a colony of our own or a neighbour. */
    static final int MAX_OWN = 4, MAX_NEIGHBOUR = 3;

    /** The tools for a tile, compared to a turn of work. */
    private static final int TOOLS = 4;

    /** The value of a tile of the road, about that of a good field. */
    private static final int VALUE = 3;

    /** A way between two settlements. */
    private static final class Way {
        final Tile tile;
        final Way from;
        /** The work, the tiles without a road, and the length. */
        final int work, missing, length;

        Way(Tile tile, Way from, int work, int missing) {
            this.tile = tile;
            this.from = from;
            this.work = ((from == null) ? 0 : from.work) + work;
            this.missing = ((from == null) ? 0 : from.missing) + missing;
            this.length = (from == null) ? 0 : from.length + 1;
        }
    }

    /** Least work first; all else equal the shortest, always in the same order. */
    private static final Comparator<Way> WAYS
        = Comparator.<Way>comparingInt(w -> w.work).thenComparingInt(w -> w.length)
            .thenComparingInt(w -> w.tile.getY()).thenComparingInt(w -> w.tile.getX());

    private final EuropeanAIPlayer ai;

    /** The settlements to link, null if there is no road to build. */
    private String from = null, to = null;

    /** The plans for the tiles that still need a road. */
    private final List<TileImprovementPlan> plans = new ArrayList<>();

    /** The identifiers of the plans in a saved game, until the next turn. */
    private final List<String> loaded = new ArrayList<>();


    RoadPlanner(EuropeanAIPlayer ai) {
        this.ai = ai;
    }

    /** Set the road to build. */
    void set(String from, String to) {
        this.from = from;
        this.to = to;
    }

    /**
     * Describe the road that is being built, for a saved game.
     *
     * @return The identifiers of both settlements and of the plans, null if none.
     */
    String save() {
        if (this.from == null) return null;
        final StringBuilder ret = new StringBuilder(this.from).append(',').append(this.to);
        for (TileImprovementPlan p : this.plans) {
            if (!p.isDisposed()) ret.append(',').append(p.getId());
        }
        return ret.toString();
    }

    /** Take up the road of a saved game. */
    void load(String saved) {
        this.loaded.clear();
        final String[] ids = (saved == null) ? new String[0] : saved.split(",");
        if (ids.length < 2) {
            set(null, null);
        } else {
            set(ids[0], ids[1]);
            for (int i = 2; i < ids.length; i++) this.loaded.add(ids[i]);
        }
    }

    /**
     * Get the tiles of the road that nobody is at work on yet.
     *
     * @return The plans for them.
     */
    List<TileImprovementPlan> getPlans() {
        return transform(this.plans, p -> p.getPioneer() == null);
    }

    /**
     * Carry on with the road, or think of a new one now and then.
     */
    void update() {
        final Player player = this.ai.getPlayer();
        if (!player.isColonial() || road() == null) return;
        for (String id : this.loaded) {
            final TileImprovementPlan p
                = this.ai.getAIMain().getAIObject(id, TileImprovementPlan.class);
            if (p != null && p.getTarget() != null) this.plans.add(p);
        }
        this.loaded.clear();
        Way way = null;
        if (this.from != null) {
            way = carryOn();
            if (way == null) {
                logger.info("AI " + player.getNation().getSuffix() + ", turn "
                    + player.getGame().getTurn().getNumber() + ": road from "
                    + this.from + " to " + this.to + ((isThere()) ? " finished" : " given up"));
                set(null, null);
            }
        }
        if (way == null && player.getGame().getTurn().getNumber() % INTERVAL == 0
            && this.ai.getStrategy() != AIStrategy.DEFEND) {
            way = find();
            if (way != null) {
                set(first(way).getSettlement().getId(), way.tile.getSettlement().getId());
                logger.info("AI " + player.getNation().getSuffix() + ", turn "
                    + player.getGame().getTurn().getNumber() + ": road from "
                    + first(way).getSettlement().getName() + " to "
                    + way.tile.getSettlement().getName() + ", " + way.missing + " tiles");
            }
        }
        plan(way);
    }

    private TileImprovementType road() {
        return this.ai.getSpecification().getTileImprovementType("model.improvement.road");
    }

    private static Tile first(Way way) {
        while (way.from != null) way = way.from;
        return way.tile;
    }

    private boolean isThere() {
        final Settlement a = this.ai.getGame().getFreeColGameObject(this.from, Settlement.class),
            b = this.ai.getGame().getFreeColGameObject(this.to, Settlement.class);
        return a != null && b != null && !a.isDisposed()
            && (a.getLinkedSettlements().contains(b)
                || (this.ai.getPlayer().owns(b) && a.isLinkedToColonyOf(this.ai.getPlayer())));
    }

    /** Is there still a road to build between the two settlements? */
    private Way carryOn() {
        final Player player = this.ai.getPlayer();
        final Settlement a = player.getGame().getFreeColGameObject(this.from, Settlement.class),
            b = player.getGame().getFreeColGameObject(this.to, Settlement.class);
        if (!(a instanceof Colony) || a.isDisposed() || !player.owns(a)
            || b == null || b.isDisposed() || b.getTile() == null
            || a.getLinkedSettlements().contains(b)) return null;
        final boolean own = player.owns(b);
        if ((own) ? a.isLinkedToColonyOf(player)
            : player.atWarWith(b.getOwner())
                || (b instanceof IndianSettlement
                    && level((IndianSettlement)b).compareTo(Tension.Level.ANGRY) >= 0)) return null;
        // Leave it to later if all pioneers went overseas.
        if (player.getGame().getTurn().getNumber() % INTERVAL == 0
            && none(this.plans, p -> p.getPioneer() != null)
            && !hasPioneer(a)) return null;
        // Somebody may be in the way for a while, so allow one tile more.
        return search((Colony)a, s -> s == b, ((own) ? MAX_OWN : MAX_NEIGHBOUR) + 1);
    }

    /** Is there a pioneer of ours on the same land? */
    private boolean hasPioneer(Settlement s) {
        final int land = s.getTile().getContiguity();
        return any(this.ai.getPlayer().getUnits(), u -> {
                if (u.getTile() == null || u.getTile().getContiguity() != land) return false;
                final AIUnit au = this.ai.getAIUnit(u);
                return u.hasAbility(Ability.IMPROVE_TERRAIN)
                    || (au != null && au.hasMission(PioneeringMission.class));
            });
    }

    private Tension.Level level(IndianSettlement is) {
        final Tension t = is.getAlarm(this.ai.getPlayer());
        return (t == null) ? Tension.Level.HAPPY : t.getLevel();
    }

    /** Think of a new road. */
    private Way find() {
        final Player player = this.ai.getPlayer();
        final AIProfile profile = this.ai.getAIProfile();
        final List<Colony> colonies = transform(player.getColonyList(), this::hasPioneer);
        final List<Colony> alone = transform(colonies, c -> !c.isLinkedToColonyOf(player));
        Way best = null;
        if (player.getSettlementCount() > 1) {
            for (Colony c : alone) {
                best = better(best, search(c, s -> s instanceof Colony && player.owns(s), MAX_OWN));
            }
        }
        if (best != null) {
            return (thinksOf(CHANCE + ((profile == null) ? 0 : OWN_STEP
                        * (profile.getDevelopment() - AIProfile.NEUTRAL)))) ? best : null;
        }
        if (!thinksOf(CHANCE + ((profile == null) ? 0 : NEIGHBOUR_STEP
                    * (profile.getCommerce() + profile.getCooperation()
                        - 2 * AIProfile.NEUTRAL)))) return null;
        for (Colony c : colonies) {
            best = better(best, search(c, this::isGoodNeighbour, MAX_NEIGHBOUR));
        }
        return best;
    }

    private boolean thinksOf(int chance) {
        return randomInt(logger, "Road?", this.ai.getAIRandom(), 100) < chance;
    }

    private static Way better(Way a, Way b) {
        return (a == null || (b != null && WAYS.compare(b, a) < 0)) ? b : a;
    }

    /** Would a road there be welcome to both, and is there none yet? */
    private boolean isGoodNeighbour(Settlement s) {
        final Player player = this.ai.getPlayer(), owner = s.getOwner();
        if (player.owns(s)) return false;
        if (s instanceof IndianSettlement) {
            final IndianSettlement is = (IndianSettlement)s;
            return !this.ai.isLikesAttackingNatives()
                && is.hasContacted(player) && !player.atWarWith(owner)
                && level(is).compareTo(Tension.Level.CONTENT) <= 0
                && !is.isLinkedToColonyOf(player);
        }
        return s instanceof Colony && player.getStance(owner) == Stance.ALLIANCE
            && none(player.getColonies(), c -> c.isLinkedToColonyOf(owner));
    }

    /**
     * Find the way that takes the least work.
     *
     * @param start Where to start from.
     * @param goal Where to go, the first one found is taken.
     * @param most The most tiles to build on.
     * @return The {@code Way}, or null if there is none.
     */
    private Way search(Colony start, Predicate<Settlement> goal, int most) {
        final Player player = this.ai.getPlayer();
        final TileImprovementType road = road();
        final HashMap<Tile, Boolean> done = new HashMap<>();
        final PriorityQueue<Way> queue = new PriorityQueue<>(WAYS);
        queue.add(new Way(start.getTile(), null, 0, 0));
        while (!queue.isEmpty()) {
            final Way way = queue.remove();
            if (done.put(way.tile, true) != null) continue;
            final Settlement s = way.tile.getSettlement();
            if (s != null && s != start) {
                if (goal.test(s)) return way;
                continue; // Not through the settlement of another
            }
            for (Tile t : way.tile.getSurroundingTiles(1, 1)) {
                if (!t.isLand() || done.containsKey(t) || !t.isExploredBy(player)) continue;
                final TileImprovement ti = t.getRoad();
                if (t.hasSettlement() || (ti != null && ti.isComplete())) {
                    queue.add(new Way(t, way, 0, 0));
                } else if (way.missing < most && canBuildOn(player, t, road)) {
                    queue.add(new Way(t, way, TOOLS + ((ti != null) ? ti.getTurnsToComplete()
                                : t.getWorkAmount(road)), 1));
                }
            }
        }
        return null;
    }

    private static boolean canBuildOn(Player player, Tile t, TileImprovementType road) {
        return t.isImprovementTypeAllowed(road) && !t.hasLostCityRumour()
            && player.canAcquireForImprovement(t)
            && (t.getOwner() == null || !player.atWarWith(t.getOwner()));
    }

    /** Make plans for the tiles of a way, and keep those that are still good. */
    private void plan(Way way) {
        final List<Tile> tiles = new ArrayList<>();
        for (Way w = way; w != null; w = w.from) {
            final TileImprovement ti = w.tile.getRoad();
            if (!w.tile.hasSettlement() && (ti == null || !ti.isComplete())) tiles.add(w.tile);
        }
        Collections.reverse(tiles); // From our own side
        final List<TileImprovementPlan> old = new ArrayList<>(this.plans);
        this.plans.clear();
        for (TileImprovementPlan p : old) {
            if (p.isDisposed()) continue;
            if (p.getPioneer() != null && (p.getPioneer().getUnit() == null
                    || p.getPioneer().getUnit().isDisposed())) p.setPioneer(null);
            if (!p.isComplete() && tiles.remove(p.getTarget())) {
                this.plans.add(p);
            } else if (p.getPioneer() == null) {
                p.dispose();
            }
        }
        for (Tile t : tiles) {
            this.plans.add(new TileImprovementPlan(this.ai.getAIMain(), t, road(), VALUE));
        }
    }
}
