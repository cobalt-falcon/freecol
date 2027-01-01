package net.sf.freecol.common.io;

import java.util.ArrayList;
import java.util.List;

import net.sf.freecol.client.gui.BuildingProductionPreview;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ColonyTile;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.resources.ResourceMapping;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.ColonyPlan;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerGame;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;


/** More Production: clothing of cloth, drink of grain, and the tavern. */
public class MoreProductionTest extends FreeColTestCase {

    private Specification s;
    private Game game;
    private Colony colony;
    private GoodsType food, sugar, rum, spirits, cotton, cloth, furs, coats, clothing, bells;

    private void load() throws Exception {
        FreeColModFile.loadMods();
        s = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        s.loadMods(List.of(FreeColModFile.getFreeColModFile("more-production")));
        s.applyDifficultyLevel("model.difficulty.medium");
        food = goods("food"); sugar = goods("sugar"); rum = goods("rum");
        spirits = goods("spirits"); cotton = goods("cotton"); cloth = goods("cloth");
        furs = goods("furs"); coats = goods("coats"); clothing = goods("clothing");
        bells = goods("bells");
    }

    private GoodsType goods(String id) { return s.getGoodsType("model.goods." + id); }

    private BuildingType type(String id) { return s.getBuildingType("model.building." + id); }

    private Building building(String id) { return colony.getBuilding(type(id)); }

    /** A colony on plains, with everybody still outside. */
    private void colony(int people) throws Exception {
        load();
        setGame(new ServerGame(s));
        game = ServerTestHelper.startServerGame(
            getTestMap(s.getTileType("model.tile.plains"), true), s);
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        game.setCurrentPlayer(dutch);
        final Tile tile = game.getMap().getTile(5, 8);
        colony = new ServerColony(game, dutch, "Schiedam", tile);
        dutch.addSettlement(colony);
        colony.placeSettlement(true);
        for (int i = 0; i < people; i++) {
            new ServerUnit(game, tile, dutch, s.getDefaultUnitType());
        }
    }

    private Unit work(String building, GoodsType work) {
        final Unit u = colony.getTile().getFirstUnit();
        u.setLocation(building(building));
        u.changeWorkType(work);
        colony.invalidateCache();
        return u;
    }

    private void farm(int people) {
        int n = 0;
        for (ColonyTile ct : colony.getColonyTiles()) {
            if (n == people) return;
            if (ct.isColonyCenterTile()) continue;
            final Unit u = colony.getTile().getFirstUnit();
            if (!ct.canAdd(u)) continue;
            u.setLocation(ct);
            u.changeWorkType(goods("grain"));
            n++;
        }
        assertEquals(people, n);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testRules() throws Exception {
        load();
        for (String id : List.of("distillerHouse", "rumDistillery", "rumFactory",
                                 "furTraderHouse", "furTradingPost", "furFactory")) {
            final BuildingType b = type(id);
            assertEquals(id, 2, b.getAvailableProductionTypes(false).size());
            final List<List<Integer>> amounts = new ArrayList<>();
            b.getAvailableProductionTypes(false).forEach(pt -> amounts.add(List.of(
                pt.getInputList().get(0).getAmount(), pt.getOutputList().get(0).getAmount())));
            assertEquals(id + ": both ways are equally good", amounts.get(0), amounts.get(1));
            assertEquals(id, 3, b.getWorkPlaces());
        }
        // The upgrades are still as in the base game
        assertEquals(type("rumFactory"), type("rumDistillery").getUpgradesTo());
        assertEquals(3, type("furFactory").getLevel());
        assertEquals(6, type("furFactory").getRequiredPopulation());
        assertEquals(8, type("rumFactory").getRequiredPopulation());
        assertEquals(15, type("rumFactory").getUpkeep());
        // Same expert, same store
        assertEquals("model.unit.masterDistiller", s.getExpertForProducing(spirits).getId());
        assertEquals("model.unit.masterFurTrader", s.getExpertForProducing(clothing).getId());
        assertEquals(rum, spirits.getStoredAs());
        assertEquals(coats, clothing.getStoredAs());
        assertEquals(furs, coats.getInputType());
        assertTrue(s.getInitialPrice(coats) > s.getInitialPrice(cloth));
        assertEquals(3, s.getUnitType("model.unit.brave").getConsumptionOf(rum));
        assertEquals(1, s.getUnitType("model.unit.brave").getConsumptionOf(cloth));
        // Nothing of this takes lumber
        assertFalse(type("tavern").getAvailableProductionTypes(false).get(0)
            .getInputList().stream().anyMatch(ag -> ag.getType() == goods("lumber")));
    }

    public void testOldSavesFindTheMod() throws Exception {
        FreeColModFile.loadMods();
        assertEquals("more-production@0.1.0", ModManifest.current("stone@0.1.0"));
        assertTrue(ModManifest.problems("stone@0.1.0").isEmpty());
    }

    /** Grain drink takes what is left over, and never from the store. */
    public void testNobodyStarvesForDrink() throws Exception {
        colony(4);
        farm(2);
        colony.addGoods(food, 100);
        colony.invalidateCache();
        final int before = colony.getNetProductionOf(food);
        final Unit distiller = work("distillerHouse", spirits);
        final int left = before - 2; // He eats too
        assertTrue("enough food for the test", left >= 3);
        assertEquals(3, colony.getNetProductionOf(rum));
        assertEquals(left - 3, colony.getNetProductionOf(food));
        distiller.changeType(s.getUnitType("model.unit.masterDistiller"));
        colony.invalidateCache();
        assertEquals(Math.min(6, left), colony.getNetProductionOf(rum));
        // Without farmers there is nothing left over, whatever is in store
        for (ColonyTile ct : colony.getColonyTiles()) {
            for (Unit u : ct.getUnitList()) u.setLocation(colony.getTile());
        }
        work("townHall", bells);
        work("townHall", bells);
        work("townHall", bells);
        final int short_ = colony.getNetProductionOf(food);
        assertTrue(short_ <= 0);
        assertEquals(0, colony.getNetProductionOf(rum));
        // Sugar does come from the store
        colony.addGoods(sugar, 50);
        distiller.changeWorkType(rum);
        colony.invalidateCache();
        assertEquals(6, colony.getNetProductionOf(rum));
        assertEquals(short_, colony.getNetProductionOf(food));
    }

    public void testAllInABuildingUseTheSame() throws Exception {
        colony(3);
        colony.addGoods(furs, 50);
        colony.addGoods(cloth, 50);
        final Unit one = work("furTraderHouse", coats), two = work("furTraderHouse", coats);
        assertEquals(-6, colony.getNetProductionOf(furs));
        two.changeWorkType(clothing);
        colony.invalidateCache();
        assertEquals(clothing, one.getWorkType());
        assertEquals(0, colony.getNetProductionOf(furs));
        assertEquals(-6, colony.getNetProductionOf(cloth));
        assertEquals(6, colony.getNetProductionOf(coats));
    }

    /** Cotton to cloth to clothing, and sugar to drink to bells, in one turn. */
    public void testChainsRunThroughInOneTurn() throws Exception {
        colony(5);
        colony.addGoods(cotton, 30);
        colony.addGoods(sugar, 30);
        final int free = colony.getNetProductionOf(bells);
        work("weaverHouse", cloth);
        work("furTraderHouse", clothing);
        assertEquals(0, colony.getNetProductionOf(cloth));
        assertEquals(3, colony.getNetProductionOf(coats));
        colony.addBuilding(new ServerBuilding(game, colony, type("tavern")));
        final int idle = colony.getNetProductionOf(bells);
        final Unit keeper = work("tavern", bells);
        assertEquals("No drink, no talk", 0, keeper.getWorkLocation().getTotalProductionOf(bells));
        work("distillerHouse", rum);
        assertEquals(1, colony.getNetProductionOf(rum));
        assertEquals(6, keeper.getWorkLocation().getTotalProductionOf(bells));
        colony.addGoods(rum, 20);
        keeper.changeType(s.getUnitType("model.unit.elderStatesman"));
        colony.invalidateCache();
        assertEquals(12, keeper.getWorkLocation().getTotalProductionOf(bells));
        assertEquals(-1, colony.getNetProductionOf(rum));
    }

    /** Natives with nothing in store ask first for what they use most. */
    public void testNativesWantDrink() throws Exception {
        load();
        setGame(new ServerGame(s));
        game = ServerTestHelper.startServerGame(
            getTestMap(s.getTileType("model.tile.plains"), true), s);
        final IndianSettlement camp = new FreeColTestCase.IndianSettlementBuilder(game)
            .initialBravesInCamp(6).build();
        for (GoodsType g : s.getStorableGoodsTypeList()) {
            if (g != rum && g != coats) camp.addGoods(g, 200);
        }
        camp.updateWantedGoods();
        assertEquals(rum, camp.getWantedGoods(0));
        assertEquals(coats, camp.getWantedGoods(1));
    }

    /** The colony screen shows one figure for drink, however it is made. */
    public void testOneOutputPerBuilding() throws Exception {
        colony(2);
        colony.addGoods(sugar, 50);
        final Building b = building("distillerHouse");
        assertEquals(List.of(rum), BuildingProductionPreview.outputTypes(b));
        final Unit u = work("distillerHouse", spirits);
        assertEquals(List.of(spirits), BuildingProductionPreview.outputTypes(b));
        assertEquals(3, BuildingProductionPreview.amount(BuildingProductionPreview
            .forecast(b, u.getType(), 1).getProduction(), spirits));
        u.changeWorkType(rum);
        colony.invalidateCache();
        assertEquals(List.of(rum), BuildingProductionPreview.outputTypes(b));
        // As the client gets it: the recipe is then another object
        final Building copy = b.copy(game);
        assertNotNull(copy);
        assertEquals(1, copy.getUnitCount());
        assertEquals(List.of(rum), BuildingProductionPreview.outputTypes(copy));
    }

    /** A mod may use a picture of the base game under another name. */
    public void testPicturesOfTheBaseGame() throws Exception {
        load();
        final ResourceMapping all = new ResourceMapping();
        all.addAll(new FreeColDataFile(new java.io.File("data/base")).getResourceMapping());
        all.addAll(FreeColModFile.getFreeColModFile("more-production").getResourceMapping());
        for (String id : List.of("coats", "clothing", "rum", "spirits"))
            assertNotNull(id, all.getImageResource("image.icon.model.goods." + id));
        assertNotNull(all.getImageResource("image.unit.model.unit.masterMason.soldier"));
        assertSame(all.getImageResource("image.unit.model.unit.freeColonist.soldier"),
                   all.getImageResource("image.unit.model.unit.masterMason.soldier"));
        assertNotNull(all.getImageResource("image.buildingicon.model.building.tavern"));
    }

    /** A computer player makes clothing of its cotton and fills the tavern. */
    public void testComputerPlayer() throws Exception {
        colony(12);
        colony.addLiberty(200 * 12 * 7 / 10); // Room for more workers
        colony.addGoods(food, 100);
        colony.addGoods(sugar, 100);
        colony.addGoods(rum, 60);
        colony.addBuilding(new ServerBuilding(game, colony, type("tavern")));
        final ColonyPlan plan = new ColonyPlan(ServerTestHelper.getServer().getAIMain(), colony);
        plan.update();
        final List<GoodsType> produce = plan.getPreferredProduction();
        assertTrue(produce.toString(), produce.contains(clothing));
        assertEquals(produce.indexOf(cloth) + 1, produce.indexOf(clothing));
        assertTrue(produce.toString(), produce.contains(spirits));
        final LogBuilder lb = new LogBuilder(1024);
        final Colony scratch = plan.assignWorkers(colony.getTile().getUnitList(), false, lb);
        assertTrue(lb.toString(), scratch.getBuilding(type("tavern")).getUnitCount() > 0);
        assertTrue(lb.toString(), scratch.getAdjustedNetProductionOf(food) >= 0);
    }

    /** It builds a tavern only where there is something to drink. */
    public void testComputerPlayerNeedsDrinkForTavern() throws Exception {
        colony(4);
        farm(4);
        final ColonyPlan plan = new ColonyPlan(ServerTestHelper.getServer().getAIMain(), colony);
        plan.update();
        assertFalse(plan.getBuildableReport(), plan.getBuildableReport().contains("tavern"));
        colony.addGoods(rum, 60);
        plan.update();
        assertTrue(plan.getBuildableReport(), plan.getBuildableReport().contains("tavern"));
    }
}
