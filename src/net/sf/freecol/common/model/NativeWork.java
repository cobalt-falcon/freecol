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

package net.sf.freecol.common.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Who would work where in a native settlement (2026-12-26).
 *
 * One inhabitant works one tile, without any bonus (2026-12-27):
 * food first, until there is a little more than they eat, then raw
 * goods, with a liking for furs, until enough of those is in store.
 * They work the land of their settlement, which reaches one tile from a
 * camp and two from a village or city, and fish on free water within
 * the same distance.  A tile that is not next to the settlement gives
 * half, for the walking and carrying.  What they are good at, and like,
 * depends on their {@link NativeCharacter}.
 *
 * This is what {@link IndianSettlement#getTotalProductionOf} gives.
 */
public final class NativeWork {

    /** Who works the land: no bonus, that is for converts in a colony. */
    private static final String WORKER = "model.unit.brave";

    private static final String GRAIN = "model.goods.grain",
        HORSES = "model.goods.horses", GOLD = "model.goods.gold";

    /**
     * They gather no more of what fills this part of the store, in %:
     * while they want to grow, and when they do not.
     */
    public static final int ENOUGH = 50, ENOUGH_GROWN = 90;

    /** What a tile gives that is not next to the settlement, in %. */
    public static final int FAR_PERCENT = 50;

    /** How much more they like grain than fish. */
    private static final double LIKES_GRAIN = 1.2;

    /** What should be gathered first, if somebody who plays them says so. */
    public static enum Focus { NONE, FOOD, FURS, CROPS }

    /** How much more those goods are worth to them then. */
    private static final double FOCUS_WORTH = 10.0;

    /** The goods that are hunted, the others grow or lie there. */
    private static final List<String> HUNTED
        = List.of("model.goods.furs", "model.goods.ivory");

    /** What one inhabitant does. */
    public static final class Job {

        private final Unit unit;
        private final Tile tile;
        private final AbstractGoods goods;

        private Job(Unit unit, Tile tile, AbstractGoods goods) {
            this.unit = unit;
            this.tile = tile;
            this.goods = goods;
        }

        public Unit getUnit() { return this.unit; }

        /** @return The tile worked, or null at rest. */
        public Tile getTile() { return this.tile; }

        /** @return What is gathered in a turn, or null at rest. */
        public AbstractGoods getGoods() { return this.goods; }
    }

    private final IndianSettlement settlement;
    private final NativeCharacter character;
    private final List<Job> jobs = new ArrayList<>();
    private final List<AbstractGoods> centre = new ArrayList<>();
    private int food = 0;
    private final boolean grows;


    /**
     * Divide the work.
     *
     * @param settlement The {@code IndianSettlement}, with its goods and
     *     units known, so that of the server or a copy sent by it.
     */
    public NativeWork(IndianSettlement settlement) {
        this.settlement = settlement;
        this.character = NativeCharacter.of(settlement.getOwner());
        final Specification spec = settlement.getSpecification();
        final List<GoodsType> types = spec.getGoodsTypeList();
        final UnitType worker = workerType(spec);

        for (GoodsType gt : types) {
            if (gt.isRefined()) continue;
            final int n = settlement.getTileYield(settlement.getTile(), gt);
            if (n <= 0) continue;
            this.centre.add(new AbstractGoods(gt, n));
            if (gt.isFoodType()) this.food += n;
        }

        // What each tile gives, looked up once.
        final Map<Tile, Map<GoodsType, Integer>> land = new LinkedHashMap<>();
        for (Tile t : settlement.getTile()
                 .getSurroundingTiles(1, settlement.getRadius())) {
            if (!canWork(settlement, t)) continue;
            Map<GoodsType, Integer> yields = new LinkedHashMap<>();
            for (GoodsType gt : types) {
                final int n = getYield(settlement, t, gt, worker);
                if (n > 0) yields.put(gt, n);
            }
            if (!yields.isEmpty()) land.put(t, yields);
        }

        final Map<GoodsType, Integer> gathered = new HashMap<>();
        final int need = settlement.getFoodConsumption();
        // First what they eat, and fodder.  While they want more people,
        // every second one of the others gathers food too, so that the
        // settlement grows; and so do all who have nothing else to do.
        // With as many people as they like they gather more goods, or rest.
        // Unless they are told what goes first.
        final Focus focus = settlement.getWorkFocus();
        this.grows = (focus == Focus.NONE) ? this.character
            .wantsToGrow(settlement.getOwnedUnitList().size())
            : focus == Focus.FOOD;
        final int fodder = (canBreed(settlement))
            ? IndianSettlement.MAX_HORSES_PER_TURN - 1 : 0;
        // Who has a place of his own to work goes there first.
        final Map<Unit, Job> fixed = new HashMap<>();
        for (Unit u : settlement.getUnitList()) {
            final Tile t = settlement.getFixedWork(u);
            final Map<GoodsType, Integer> yields = (t == null
                || u.isOffensiveUnit()) ? null : land.remove(t);
            if (yields == null) continue;
            GoodsType type = null;
            double best = 0.0;
            for (Map.Entry<GoodsType, Integer> y : yields.entrySet()) {
                final GoodsType gt = y.getKey();
                final boolean first = gt.isFoodType()
                    == (this.food <= need + fodder || focus == Focus.FOOD);
                final double value = ((gt.isFoodType()) ? y.getValue()
                    : y.getValue() * worth(gt, gathered.getOrDefault(gt, 0)))
                    * ((first) ? 1000.0 : 1.0);
                if (value > best) {
                    best = value;
                    type = gt;
                }
            }
            if (type == null) {
                fixed.put(u, new Job(u, null, null));
                continue;
            }
            final int n = yields.get(type);
            gathered.merge(type, n, Integer::sum);
            if (type.isFoodType()) this.food += n;
            fixed.put(u, new Job(u, t, new AbstractGoods(type, n)));
        }
        boolean more = false;
        for (Unit u : settlement.getUnitList()) {
            if (fixed.containsKey(u)) {
                this.jobs.add(fixed.get(u));
                continue;
            }
            if (u.isOffensiveUnit()) { // On guard
                this.jobs.add(new Job(u, null, null));
                continue;
            }
            final boolean hungry = this.food <= need + fodder;
            more = !hungry && this.grows && (!more || focus == Focus.FOOD);
            Tile tile = null;
            GoodsType type = null;
            for (int order = 0; order < 2 && tile == null; order++) {
                final boolean wantFood = (hungry || more) == (order == 0);
                if (wantFood && !hungry && !this.grows) continue;
                double best = 0.0;
                for (Map.Entry<Tile, Map<GoodsType, Integer>> e : land.entrySet()) {
                    for (Map.Entry<GoodsType, Integer> y : e.getValue().entrySet()) {
                        final GoodsType gt = y.getKey();
                        if (gt.isFoodType() != wantFood) continue;
                        final double value = y.getValue() * ((wantFood)
                            ? ((GRAIN.equals(gt.getId())) ? LIKES_GRAIN : 1.0)
                            : worth(gt, gathered.getOrDefault(gt, 0)));
                        if (value > best) {
                            best = value;
                            tile = e.getKey();
                            type = gt;
                        }
                    }
                }
            }
            if (tile == null) {
                this.jobs.add(new Job(u, null, null));
                continue;
            }
            final int n = land.remove(tile).get(type);
            gathered.merge(type, n, Integer::sum);
            if (type.isFoodType()) this.food += n;
            this.jobs.add(new Job(u, tile, new AbstractGoods(type, n)));
        }
    }


    private static UnitType workerType(Specification spec) {
        for (UnitType ut : spec.getUnitTypeList()) {
            if (WORKER.equals(ut.getId())) return ut;
        }
        return spec.getDefaultUnitType();
    }

    /**
     * What one of the people of a settlement gathers on a tile.
     *
     * @param is The {@code IndianSettlement}.
     * @param tile The {@code Tile}.
     * @param gt The {@code GoodsType} to gather.
     * @return The amount in a turn.
     */
    public static int getYield(IndianSettlement is, Tile tile, GoodsType gt) {
        return getYield(is, tile, gt, workerType(is.getSpecification()));
    }

    private static int getYield(IndianSettlement is, Tile tile, GoodsType gt,
                                UnitType worker) {
        int n = tile.getPotentialProduction(gt, worker);
        if (n <= 0) return 0;
        n = n * NativeCharacter.of(is.getOwner()).getSkill(gt) / 100;
        if (is.getTile().getDistanceTo(tile) > 1) n = n * FAR_PERCENT / 100;
        return Math.max(1, n);
    }

    /**
     * May people of a settlement work this tile?
     *
     * @param is The {@code IndianSettlement}.
     * @param tile The {@code Tile}.
     * @return True if they may.
     */
    public static boolean canWork(IndianSettlement is, Tile tile) {
        final int distance = is.getTile().getDistanceTo(tile);
        if (distance == 0 || distance > is.getRadius()
            || tile.getType() == null || tile.isOccupied()) return false;
        // Not ==, this may be a copy of the settlement sent to a client
        if (tile.isLand()) return is.equals(tile.getOwningSettlement());
        // They fish from the shore and in canoes, not out at sea.
        if (!tile.isShore() || tile.getOwningSettlement() != null) return false;
        // Free water goes to the nearest settlement that reaches it.
        for (Tile t : tile.getSurroundingTiles(1, distance)) {
            final IndianSettlement other = t.getIndianSettlement();
            if (other == null || other.equals(is)) continue;
            final int d = t.getDistanceTo(tile);
            if (d <= other.getRadius() && (d < distance
                    || other.getId().compareTo(is.getId()) < 0)) return false;
        }
        return true;
    }

    /**
     * What one more of these goods is worth to them, 0 for nothing.  They
     * hunt and grow crops, and in Africa gather ivory, salt and spices.
     * They do not mine, nor fell trees to build.
     */
    private double worth(GoodsType gt, int gathered) {
        if (!gt.isStorable() || gt.isRefined()) return 0.0;
        if (GOLD.equals(gt.getId()) || !(gt.isNewWorldGoodsType()
                || gt.isNativeGathered())) return 0.0;
        final int capacity = this.settlement.getGoodsCapacity();
        if (this.settlement.getGoodsCount(gt) * 100 >= capacity
            * ((this.grows) ? ENOUGH : ENOUGH_GROWN)) return 0.0;
        final Focus focus = this.settlement.getWorkFocus();
        return this.character.getLiking(gt) * gt.getInitialSellPrice()
            * ((focus == Focus.FURS && HUNTED.contains(gt.getId()))
                || (focus == Focus.CROPS && !HUNTED.contains(gt.getId()))
                ? FOCUS_WORTH : 1.0)
            / (1.0 + gathered / 10.0);
    }


    /**
     * Can the people gather something of this kind here?
     *
     * @param focus The {@code Focus}.
     * @return True if so.
     */
    public boolean canFocus(Focus focus) {
        if (focus == Focus.NONE || focus == Focus.FOOD) return true;
        final UnitType worker = workerType(this.settlement.getSpecification());
        for (GoodsType gt : this.settlement.getSpecification().getGoodsTypeList()) {
            if (!gt.isStorable() || gt.isRefined() || gt.isFoodType()
                || GOLD.equals(gt.getId())
                || !(gt.isNewWorldGoodsType() || gt.isNativeGathered())
                || (focus == Focus.FURS) != HUNTED.contains(gt.getId())) continue;
            for (Tile t : this.settlement.getTile()
                     .getSurroundingTiles(1, this.settlement.getRadius())) {
                if (canWork(this.settlement, t)
                    && getYield(this.settlement, t, gt, worker) > 0) return true;
            }
        }
        return false;
    }

    /** @return One job for every inhabitant, in the order they live there. */
    public List<Job> getJobs() {
        return Collections.unmodifiableList(this.jobs);
    }

    /** @return What the settlement's own tile gives without a worker. */
    public List<AbstractGoods> getCentreGoods() {
        return Collections.unmodifiableList(this.centre);
    }

    /** Has a settlement the horses to breed more? */
    private static boolean canBreed(IndianSettlement is) {
        for (GoodsType gt : is.getSpecification().getGoodsTypeList()) {
            if (HORSES.equals(gt.getId())) {
                return is.getGoodsCount(gt) >= gt.getBreedingNumber();
            }
        }
        return false;
    }

    /** @return The horses bred in a turn, from food they have left. */
    public int getHorsesBred() {
        return (canBreed(this.settlement))
            ? Math.max(0, Math.min(getFoodSurplus(),
                                   IndianSettlement.MAX_HORSES_PER_TURN))
            : 0;
    }

    /**
     * Who works this tile?
     *
     * @param tile The {@code Tile}.
     * @return The {@code Job}, or null if none.
     */
    public Job getJob(Tile tile) {
        for (Job j : this.jobs) if (tile != null && j.getTile() == tile) return j;
        return null;
    }

    /** @return The food made in a turn, less what they eat. */
    public int getFoodSurplus() {
        return this.food - this.settlement.getFoodConsumption();
    }

    /**
     * How much of some goods is made in a turn?  Not the horses.
     *
     * @param gt The {@code GoodsType}.
     * @return The amount.
     */
    public int getMade(GoodsType gt) {
        int n = 0;
        for (AbstractGoods ag : this.centre) {
            if (ag.getType() == gt) n += ag.getAmount();
        }
        for (Job j : this.jobs) {
            if (j.getGoods() != null && j.getGoods().getType() == gt) {
                n += j.getGoods().getAmount();
            }
        }
        return n;
    }

    /** @return What is made in a turn, except food; all but the horses. */
    public List<AbstractGoods> getGoodsMade() {
        final Map<GoodsType, Integer> made = new LinkedHashMap<>();
        for (GoodsType gt : this.settlement.getSpecification().getGoodsTypeList()) {
            final int n = getMade(gt);
            if (n > 0 && !gt.isFoodType()) made.put(gt, n);
        }
        final List<AbstractGoods> result = new ArrayList<>();
        made.forEach((gt, n) -> result.add(new AbstractGoods(gt, n)));
        return result;
    }
}
