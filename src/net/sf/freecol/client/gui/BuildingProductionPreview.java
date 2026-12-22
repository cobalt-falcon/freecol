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

    public static List<GoodsType> outputTypes(Building building) {
        Set<GoodsType> types = new LinkedHashSet<>();
        for (boolean unattended : new boolean[] {true, false})
            for (ProductionType type : building.getAvailableProductionTypes(unattended))
                for (AbstractGoods goods : type.getOutputList()) types.add(goods.getType());
        return new ArrayList<>(types);
    }

    public static int amount(List<AbstractGoods> goods, GoodsType type) {
        return goods.stream().filter(g -> g.getType() == type).mapToInt(AbstractGoods::getAmount).sum();
    }

    /** Potential with current bonuses, sufficient raw materials and free storage. */
    public static ProductionInfo forecast(Building building, UnitType worker, int count) {
        if (count < 0 || count > building.getUnitCapacity()) throw new IllegalArgumentException("Worker count");
        List<WorkerAssignment> assignments = new ArrayList<>();
        ProductionType production = building.getBestProductionType(false, null);
        for (int i = 0; i < count; i++) assignments.add(new WorkerAssignment(worker, production));
        List<AbstractGoods> inputs = new ArrayList<>();
        List<AbstractGoods> stocks = new ArrayList<>();
        for (GoodsType type : building.getSpecification().getGoodsTypeList()) {
            inputs.add(new AbstractGoods(type, 1_000_000));
            stocks.add(new AbstractGoods(type, building.getColony().getGoodsCount(type)));
        }
        return new BuildingProductionCalculator(building.getOwner(), building.getColony().getFeatureContainer(),
            building.getColony().getProductionBonus()).getAdjustedProductionInfo(building.getType(),
                building.getGame().getTurn(), assignments, inputs, stocks, 1_000_000);
    }
}
