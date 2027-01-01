package net.sf.freecol.common.io;

import java.util.List;

import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.ColonyPlan;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerGame;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;


/** Stone in More Production: a second chain of goods that ends in hammers. */
public class StoneModTest extends FreeColTestCase {

    private Specification load() throws Exception {
        FreeColModFile.loadMods();
        Specification s = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        s.loadMods(List.of(FreeColModFile.getFreeColModFile("more-production")));
        s.applyDifficultyLevel("model.difficulty.medium");
        return s;
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testRules() throws Exception {
        final Specification s = load();
        final GoodsType hammers = s.getGoodsType("model.goods.hammers"),
            lumber = s.getGoodsType("model.goods.lumber"),
            stone = s.getGoodsType("model.goods.stone"),
            stonework = s.getGoodsType("model.goods.stonework");
        assertEquals(hammers, stonework.getStoredAs());
        assertTrue(stonework.isBuildingMaterial());
        assertTrue(stone.isRawMaterialForUnstorableBuildingMaterial());
        // The first chain is untouched
        assertEquals(lumber, hammers.getInputType());
        assertEquals("model.unit.masterCarpenter", s.getExpertForProducing(hammers).getId());
        assertEquals("model.unit.masterMason", s.getExpertForProducing(stonework).getId());
        assertEquals("model.unit.expertStonecutter", s.getExpertForProducing(stone).getId());
        for (String base : List.of("hills", "mountains", "plains")) {
            assertTrue(base, s.getTileType("model.tile." + base).canProduce(stone,
                    s.getDefaultUnitType()));
            assertTrue(base, s.getTileType("model.tile." + base).canProduce(s.getGoodsType("model.goods.ore"),
                    s.getDefaultUnitType()));
        }
        assertEquals(4, s.getTileType("model.tile.hills").getPotentialProduction(stone,
                s.getDefaultUnitType()));
        // Without the mod grain is food, not a building material
        assertFalse(s.getGoodsType("model.goods.grain").isBuildingMaterial());
    }

    /** Carpenters and masons both fill the store of hammers. */
    public void testHammersFromStone() throws Exception {
        final Specification s = load();
        Game empty = new ServerGame(s);
        setGame(empty);
        final Game game = ServerTestHelper.startServerGame(
            getTestMap(s.getTileType("model.tile.hills"), true), s);
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        game.setCurrentPlayer(dutch);
        final Tile tile = game.getMap().getTile(5, 8);
        final Colony colony = new ServerColony(game, dutch, "Steenwijk", tile);
        dutch.addSettlement(colony);
        colony.placeSettlement(true);
        for (int i = 0; i < 3; i++) {
            new ServerUnit(game, colony.getTile(), dutch, s.getDefaultUnitType());
        }
        final GoodsType hammers = s.getGoodsType("model.goods.hammers"),
            lumber = s.getGoodsType("model.goods.lumber"),
            stone = s.getGoodsType("model.goods.stone"),
            stonework = s.getGoodsType("model.goods.stonework");
        final Building carpenter = colony.getBuilding(s.getBuildingType("model.building.carpenterHouse")),
            mason = colony.getBuilding(s.getBuildingType("model.building.stonemasonHouse"));
        assertNotNull(mason); // Every new colony has one
        colony.addGoods(lumber, 50);
        colony.addGoods(stone, 50);
        final List<Unit> units = colony.getTile().getUnitList();
        units.get(0).setLocation(carpenter);
        units.get(1).setLocation(mason);
        colony.invalidateCache();
        assertEquals(stonework, units.get(1).getWorkType());
        assertEquals(6, colony.getNetProductionOf(hammers));
        assertEquals(-3, colony.getNetProductionOf(stone));
        units.get(1).changeType(s.getUnitType("model.unit.masterMason"));
        colony.invalidateCache();
        assertEquals(9, colony.getNetProductionOf(hammers));
        ((ServerColony)colony).csNewTurn(new java.util.Random(1), new LogBuilder(64), new ChangeSet());
        assertEquals(9, colony.getGoodsCount(hammers));
        assertEquals(44, colony.getGoodsCount(stone));

        // A computer player without forest builds with stone
        colony.removeGoods(lumber);
        colony.setBuildQueue(List.of(s.getBuildingType("model.building.docks")));
        final ColonyPlan plan = new ColonyPlan(ServerTestHelper.getServer().getAIMain(), colony);
        plan.update();
        plan.refine(colony.getCurrentlyBuilding(), new LogBuilder(64));
        assertTrue(plan.getPreferredProduction().contains(stonework));
        assertFalse(plan.getPreferredProduction().contains(lumber));
        assertTrue(plan.getWorkPlans().stream().anyMatch(p -> p.getGoodsType() == stonework));
    }
}
