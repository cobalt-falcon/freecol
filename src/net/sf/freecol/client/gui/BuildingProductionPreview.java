/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.sf.freecol.common.model.*;
import net.sf.freecol.common.model.production.BuildingProductionCalculator;
import net.sf.freecol.common.model.production.WorkerAssignment;

/** Read-only production examples; never temporarily moves or creates live units. */
public final class BuildingProductionPreview {
    private BuildingProductionPreview() {}

    /** What the workers do now, or would do in an empty building. */
    private static ProductionType recipe(Building building) {
        return building.isEmpty() || building.getProductionType() == null
            ? building.getBestProductionType(false, null) : building.getProductionType();
    }

    /** All that is made here.  Of several ways to make the same goods, only the one in use. */
    public static List<GoodsType> outputTypes(Building building) {
        Set<GoodsType> types = new LinkedHashSet<>();
        ProductionType recipe = recipe(building);
        for (boolean unattended : new boolean[] {true, false})
            for (ProductionType type : building.getAvailableProductionTypes(unattended))
                for (AbstractGoods goods : type.getOutputList())
                    // By goods: in a loaded game the recipe of a building is a copy
                    if (unattended || recipe == null
                        || recipe.getOutputList().stream().anyMatch(o -> o.getType() == goods.getType())
                        || recipe.getOutputList().stream().noneMatch(o ->
                            o.getType().getStoredAs() == goods.getType().getStoredAs()))
                        types.add(goods.getType());
        return new ArrayList<>(types);
    }

    public static int amount(List<AbstractGoods> goods, GoodsType type) {
        return goods.stream().filter(g -> g.getType() == type).mapToInt(AbstractGoods::getAmount).sum();
    }

    /** Potential with current bonuses, sufficient raw materials and free storage. */
    public static ProductionInfo forecast(Building building, UnitType worker, int count) {
        if (count < 0 || count > building.getUnitCapacity()) throw new IllegalArgumentException("Worker count");
        List<WorkerAssignment> assignments = new ArrayList<>();
        ProductionType production = recipe(building);
        for (int i = 0; i < count; i++) assignments.add(new WorkerAssignment(worker, production));
        List<AbstractGoods> inputs = new ArrayList<>();
        List<AbstractGoods> stocks = new ArrayList<>();
        for (GoodsType type : building.getSpecification().getGoodsTypeList()) {
            inputs.add(new AbstractGoods(type, 1_000_000));
            stocks.add(new AbstractGoods(type, building.getColony().getGoodsCount(type)));
        }
        return new BuildingProductionCalculator(building.getOwner(), building.getColony().getFeatureContainer(),
            building.getColony().getProductionBonus())
            .withRoads(building.getColony()::getRoadModifiers).getAdjustedProductionInfo(building.getType(),
                building.getGame().getTurn(), assignments, inputs, stocks, 1_000_000);
    }
}
