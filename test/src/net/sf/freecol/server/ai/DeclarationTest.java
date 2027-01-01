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

package net.sf.freecol.server.ai;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.military.IndependencePlanner;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.TransportMission;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Computer players that prepare and declare their independence. */
public class DeclarationTest extends FreeColTestCase {

    private Game game;
    private Specification spec;
    private InGameController igc;
    private ServerPlayer dutch;
    private Player crown;
    private EuropeanAIPlayer ai;
    private final Colony[] towns = new Colony[4];


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void start() {
        start("model.nation.dutch");
    }

    /** Four ports of six people who want independence. */
    private void start(String nation) {
        game = ServerTestHelper.startServerGame(
            getCoastTestMap(spec().getTileType("model.tile.plains"), true));
        spec = game.getSpecification();
        igc = ServerTestHelper.getInGameController();
        game.setTurn(new Turn(250));
        dutch = getServerPlayer(game, nation);
        dutch.setAI(true);
        dutch.exploreMap(true);
        dutch.setEntryTile(game.getMap().getTile(15, 8));
        for (int i = 0; i < towns.length; i++) {
            towns[i] = new FreeColTestUtils().getColonyBuilder().player(dutch)
                .colonyTile(game.getMap().getTile(9, 2 + 3 * i))
                .colonyName("Town" + i).initialColonists(6).build();
            support(towns[i]);
        }
        ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain()
            .getAIPlayer(dutch);
        crown = dutch.getMotherCountry();
        crown.setGold(0);
        game.setCurrentPlayer(dutch);
        assertNull(dutch.checkDeclareIndependence());
    }

    /** Give all towns a stockade. */
    private void walls() {
        for (Colony c : towns) {
            c.addBuilding(new net.sf.freecol.server.model.ServerBuilding(game,
                c, spec.getBuildingType("model.building.stockade")));
        }
    }

    private static void support(Colony colony) {
        colony.addLiberty(20000);
        colony.updateSoL();
    }

    private GoodsType goods(String id) {
        return spec.getGoodsType("model.goods." + id);
    }

    private Unit gun(Colony colony) {
        return new ServerUnit(game, colony.getTile(), dutch,
                              spec.getUnitType("model.unit.artillery"));
    }

    private void declare() {
        dutch.clearNationCache();
        ai.updateStrategy();
        ai.declareIndependence(new LogBuilder(256));
    }

    public void testWaitForAnArmy() {
        start();
        declare();
        assertTrue("Without an army nobody rebels", dutch.isColonial());
        final double royal = new IndependencePlanner(ai).getRoyalStrength();
        final double support = (100.0 + dutch.getSoL()) / (200.0 - dutch.getSoL());
        for (int i = 0; new IndependencePlanner(ai).getStrength() * support < 0.655 * royal;
             i++) gun(towns[i % towns.length]);
        assertEquals("Nothing changed for the crown", royal,
            new IndependencePlanner(ai).getRoyalStrength(), 0.01);
        declare();
        assertTrue("Not with open ports", dutch.isColonial());
        walls();
        declare();
        assertTrue("Strong enough", dutch.isRebel());
        assertTrue(dutch.atWarWith(crown));
        assertTrue(crown.getRebels().contains(dutch));
        assertNull(dutch.getEurope());
        assertNotNull(dutch.getNewLandName());
    }

    public void testMilitia() {
        start();
        final IndependencePlanner planner = new IndependencePlanner(ai);
        assertEquals(0.0, planner.getStrength(), 0.01);
        towns[0].addGoods(goods("muskets"), 100);
        final double foot = planner.getStrength();
        assertTrue("Arms for two men", foot > 0.0);
        towns[0].addGoods(goods("horses"), 60);
        assertTrue("One of them rides", planner.getStrength() > foot);
        towns[0].addGoods(goods("muskets"), 100);
        towns[0].addGoods(goods("horses"), 100);
        final double all = planner.getStrength();
        towns[0].addGoods(goods("muskets"), 100);
        assertEquals("But two in three go on working", all,
                     planner.getStrength(), 0.01);
        planner.mobilize(new LogBuilder(256));
        assertEquals(4, towns[0].getUnitCount());
        assertEquals(2, towns[0].getTile().getUnits().filter(Unit::isArmed).count());
        assertEquals("What was promised", all, planner.getStrength(), 0.01);
    }

    public void testTroopsInEuropeAreLost() {
        start();
        final Unit gun = gun(towns[0]);
        final double strength = new IndependencePlanner(ai).getStrength();
        assertTrue(strength > 0.0);
        gun.setLocation(dutch.getEurope());
        assertEquals(0.0, new IndependencePlanner(ai).getStrength(), 0.01);
    }

    public void testArmsForThePorts() {
        start();
        final Unit ship = new ServerUnit(game, dutch.getEurope(), dutch,
            spec.getUnitType("model.unit.merchantman"));
        dutch.setGold(2000);
        final AIUnit aiu = ai.getAIUnit(ship);
        aiu.setMission(new TransportMission(ai.getAIMain(), aiu));
        new IndependencePlanner(ai).loadArms(aiu, java.util.List.of(aiu),
                                             new LogBuilder(256));
        assertTrue("Room for settlers", ship.getSpaceLeft() > 0);
        final int bought = ship.getGoodsCount(goods("muskets"));
        assertTrue("Arms aboard: " + bought, bought >= 100);
        assertTrue(dutch.getGold() < 2000);
        int under = 0;
        for (Colony c : towns) {
            final int n = aiu.getMission(TransportMission.class)
                .getGoodsFor(goods("muskets"), c);
            assertTrue("No more than there is room for", n <= 100);
            under += n;
        }
        assertEquals(bought, under);
    }

    /** The more people want independence, the smaller the army can be. */
    public void testSupportCounts() {
        start();
        walls();
        final double royal = new IndependencePlanner(ai).getRoyalStrength();
        for (int i = 0; new IndependencePlanner(ai).getStrength() < 0.35 * royal;
             i++) gun(towns[i % towns.length]);
        for (Colony c : towns) {
            c.resetLiberty();
            c.modifyLiberty(700);
            c.updateSoL();
        }
        assertTrue("Support " + dutch.getSoL(),
                   dutch.getSoL() >= 50 && dutch.getSoL() < 70);
        assertNull(dutch.checkDeclareIndependence());
        declare();
        assertTrue("Half of the people is not enough", dutch.isColonial());
        for (Colony c : towns) support(c);
        declare();
        assertFalse("But all of them are", dutch.isColonial());
    }

    /** An aggressive nation does not wait until it is sure to win. */
    public void testReckless() {
        assertTrue("Careful with a part of the crown's strength",
                   isColonialWith("model.nation.dutch", 0.55, false));
        assertFalse("The Spanish take the risk",
                    isColonialWith("model.nation.spanish", 0.55, false));
        assertTrue("But not twice",
                   isColonialWith("model.nation.spanish", 0.55, true));
        assertTrue("And not without any chance",
                   isColonialWith("model.nation.spanish", 0.4, false));
    }

    /** Does a nation with this strength stay loyal? */
    private boolean isColonialWith(String nation, double part, boolean defeated) {
        start(nation);
        walls();
        if (defeated) dutch.setLibertyPenaltyUntil(10);
        final double support = (100.0 + dutch.getSoL()) / (200.0 - dutch.getSoL());
        final double royal = new IndependencePlanner(ai).getRoyalStrength();
        for (int i = 0; new IndependencePlanner(ai).getStrength() * support
                 < part * royal; i++) gun(towns[i % towns.length]);
        declare();
        final boolean ret = dutch.isColonial();
        ServerTestHelper.stopServerGame();
        return ret;
    }

    /** A crown without a chance does not start a war with an AI. */
    public void testFreedomAsAGift() {
        start();
        final double support = (100.0 + dutch.getSoL()) / (200.0 - dutch.getSoL());
        final double royal = new IndependencePlanner(ai).getRoyalStrength();
        for (int i = 0; new IndependencePlanner(ai).getStrength() * support
                 < royal; i++) gun(towns[i % towns.length]);
        final Unit ship = new ServerUnit(game, dutch.getEurope(), dutch,
            spec.getUnitType("model.unit.caravel"));
        final int royals = crown.getUnitCount();
        dutch.setTax(30);
        // Open ports or ships in Europe do not matter without a war.
        declare();
        assertEquals(Player.PlayerType.INDEPENDENT, dutch.getPlayerType());
        assertNull(dutch.getWar());
        assertFalse(dutch.atWarWith(crown));
        assertFalse(crown.isExpeditionMobilized());
        assertTrue(crown.getRebels().isEmpty());
        assertEquals("The royal army stays at home", royals, crown.getUnitCount());
        assertEquals(0, dutch.getTax());
        assertNotNull(dutch.getNewLandName());
        assertFalse("Nothing is seized", ship.isDisposed());
        assertSame(dutch.getEurope(), ship.getLocation());
        // The nation just goes on.
        dutch.clearNationCache();
        ai.startWorking();
        assertEquals(Player.PlayerType.INDEPENDENT, dutch.getPlayerType());
    }

    /** The trade bonus of an AI ends when it is free of tax. */
    public void testNoTradeBonusForTheFree() {
        start();
        spec.setInteger(net.sf.freecol.common.option.GameOptions
            .TRADE_PROFIT_MULTIPLIER_CHEAT, 10);
        spec.setInteger(net.sf.freecol.common.option.GameOptions
            .TRADE_PROFIT_MULTIPLIER_CHEAT_TURNS, 1000);
        dutch.setTax(0);
        final var furs = spec.getGoodsType("model.goods.furs");
        final var random = new java.util.Random(1);
        int price = dutch.getMarket().getSalePrice(furs, 100), old = dutch.getGold();
        dutch.sellInEurope(random, null, furs, 100);
        assertTrue("A colony gets more", dutch.getGold() - old > 5 * price);
        dutch.changePlayerType(Player.PlayerType.INDEPENDENT);
        price = dutch.getMarket().getSalePrice(furs, 100);
        old = dutch.getGold();
        dutch.sellInEurope(random, null, furs, 100);
        assertEquals("A free nation gets the price", price, dutch.getGold() - old);
    }

    /** A human player has to fight for it. */
    public void testNoGiftForAHuman() {
        start();
        final double royal = new IndependencePlanner(ai).getRoyalStrength();
        for (int i = 0; new IndependencePlanner(ai).getStrength() < royal;
             i++) gun(towns[i % towns.length]);
        dutch.setAI(false);
        igc.declareIndependence(dutch, "Free Dutch", "Batavia");
        assertTrue(dutch.isRebel());
        assertTrue(dutch.atWarWith(crown));
    }

    /** What a rebel nation can do does not stay behind in its towns. */
    public void testTownsDoNotStoreAbilitiesOfTheNation() throws Exception {
        start();
        final String id = net.sf.freecol.common.model.Ability.INDEPENDENT_NATION;
        assertFalse(towns[0].hasAbility(id));
        igc.declareIndependence(dutch, "Dutch", "New Netherlands");
        assertTrue(towns[0].hasAbility(id));
        assertFalse(towns[0].serialize().contains(id));
        assertTrue(dutch.serialize().contains(id));
    }

    public void testWallsAndGuns() {
        start();
        final net.sf.freecol.common.model.BuildingType stockade
            = spec.getBuildingType("model.building.stockade");
        dutch.setGold(0);
        new IndependencePlanner(ai).fortify(new LogBuilder(256));
        for (Colony c : towns) {
            assertEquals("An open port", stockade, c.getCurrentlyBuilding());
            assertTrue(c.getPriceForBuilding() > 0);
        }
        dutch.setGold(100000);
        new IndependencePlanner(ai).fortify(new LogBuilder(256));
        assertEquals(0, towns[0].getPriceForBuilding());
        assertTrue(dutch.getGold() < 100000);
        igc.declareIndependence(dutch, "Dutch", "New Netherlands");
        towns[0].addBuilding(new net.sf.freecol.server.model.ServerBuilding(game,
            towns[0], spec.getBuildingType("model.building.armory")));
        new IndependencePlanner(ai).fortify(new LogBuilder(256));
        assertTrue("Rebels make their own guns", towns[0].getCurrentlyBuilding()
            .hasAbility(net.sf.freecol.common.model.Ability.BOMBARD));
        assertEquals("No guns without an armoury", stockade,
                     towns[1].getCurrentlyBuilding());
    }

    /** With a full store some of the people already take up arms. */
    public void testStandingMilitia() {
        start();
        towns[1].addGoods(goods("muskets"), towns[1].getWarehouseCapacity());
        final java.util.function.LongSupplier armed = () -> towns[1].getTile()
            .getUnits().filter(Unit::isArmed).count();
        new IndependencePlanner(ai).prepare(new java.util.ArrayList<>(),
                                            new LogBuilder(256));
        assertEquals(1, armed.getAsLong());
        new IndependencePlanner(ai).prepare(new java.util.ArrayList<>(),
                                            new LogBuilder(256));
        assertEquals("There is room again", 1, armed.getAsLong());
        final Unit man = towns[1].getTile().getUnits().filter(Unit::isArmed)
            .findFirst().get();
        final AIUnit aiu = ai.getAIUnit(man);
        assertTrue(aiu.getMission() instanceof DefendSettlementMission);
    }

    /** Sister states: computer players join, a human player decides. */
    private void sisters(boolean human) {
        start();
        final ServerPlayer sister = igc.debugCreateColonialState((ServerColony)towns[3]);
        support(towns[3]);
        sister.setAI(!human);
        assertTrue(Player.areSiblingStates(dutch, sister));
        assertNull(sister.checkDeclareIndependence());
        igc.declareIndependence(dutch, "Dutch", "New Netherlands");
        assertTrue(dutch.isRebel());
        assertEquals((human) ? PlayerType.COLONIAL : PlayerType.REBEL,
                     sister.getPlayerType());
        assertEquals((human) ? Stance.WAR : Stance.ALLIANCE,
                     sister.getStance(dutch));
        if (!human) return;
        // Whoever follows later fights on the same side.
        game.setCurrentPlayer(sister);
        igc.declareIndependence(sister, "Second", "Second country");
        assertTrue(sister.isRebel());
        assertEquals(Stance.ALLIANCE, sister.getStance(dutch));
        assertEquals(Stance.ALLIANCE, dutch.getStance(sister));
        assertTrue(sister.atWarWith(crown));
    }

    public void testSisterJoins() {
        sisters(false);
    }

    public void testHumanSisterDecides() {
        sisters(true);
    }
}
