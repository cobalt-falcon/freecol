/**
 *  Copyright (C) 2002-2021  The FreeCol Team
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

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.mission.MissionaryMission;
import net.sf.freecol.server.ai.mission.NativeTradeMission;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.count;
import net.sf.freecol.util.test.FreeColTestUtils;


/** The peaceful side of the personalities: growth, schools, trade, friends. */
public class AIEconomyTest extends FreeColTestCase {

    private static final String[] KEYS = { "aiExpansion", "aiDevelopment",
        "aiCommerce", "aiNaval", "aiAggression", "aiCooperation" };

    private static final TileType plains = spec().getTileType("model.tile.plains");
    private static final BuildingType schoolhouse = spec().getBuildingType("model.building.schoolhouse");
    private static final GoodsType wares = spec().getGoodsType("model.goods.tradeGoods");
    private static final UnitType colonist = spec().getUnitType("model.unit.freeColonist");
    private static final UnitType farmer = spec().getUnitType("model.unit.expertFarmer");
    private static final UnitType wagon = spec().getUnitType("model.unit.wagonTrain");

    private Game game;
    private Player dutch, french;
    private EuropeanAIPlayer ai;


    private static void profile(int... values) {
        final Nation nation = spec().getNation("model.nation.dutch");
        Properties p = new Properties();
        for (int i = 0; i < KEYS.length; i++) {
            p.setProperty(KEYS[i], (values.length == 0) ? "" : "" + values[i]);
        }
        nation.applySettings(p, null, nation.getREFNation());
    }

    private void start() {
        game = ServerTestHelper.startServerGame(getCoastTestMap(plains, true));
        dutch = game.getPlayerByNationId("model.nation.dutch");
        french = game.getPlayerByNationId("model.nation.french");
        ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain().getAIPlayer(dutch);
        game.setCurrentPlayer(dutch);
    }

    private Colony colony(Player player, int x, int y, int size) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y)).colonyName("C" + x + "." + y)
            .initialColonists(size).build();
    }

    private Colony arrange(Colony colony) {
        final ColonyPlan plan = new ColonyPlan(ai.getAIMain(), colony);
        plan.update();
        return plan.assignWorkers(colony.getUnitList(), false, new LogBuilder(64));
    }

    @Override
    protected void tearDown() throws Exception {
        // The specification is shared with the other tests.
        profile(2, 4, 5, 5, 2, 4);
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testFoodForGrowth() {
        start();
        final Colony colony = colony(dutch, 5, 8, 5);
        final GoodsType food = spec().getPrimaryFoodType();
        profile();
        final int without = arrange(colony).getNetProductionOf(food);
        profile(3, 5, 3, 3, 3, 3);
        final int with = arrange(colony).getNetProductionOf(food);
        assertTrue(with + " food", with >= 4 && with > without);
    }

    public void testPreacher() {
        start();
        final GoodsType crosses = spec().getGoodsType("model.goods.crosses");
        final Colony colony = colony(dutch, 5, 8, 4);
        colony.getBuilding(spec().getBuildingType("model.building.chapel")).upgrade();
        // Expansion makes a nation want immigrants
        profile(5, 3, 3, 3, 3, 3);
        assertTrue(ai.getAIWeight("immigration", 1.0) > 1.0);
        assertTrue(any(arrange(colony).getUnitList(), u -> u.getWorkType() == crosses));
        // A nation that does not, waits for a larger colony
        profile(1, 3, 3, 3, 3, 3);
        assertFalse(any(arrange(colony).getUnitList(), u -> u.getWorkType() == crosses));
    }

    public void testStatesmen() {
        start();
        final GoodsType bells = spec().getGoodsType("model.goods.bells");
        // Six colonists and no liberty: one more would bring a worse
        // government, so liberty takes the hands first
        final Colony colony = colony(dutch, 5, 8, 6);
        colony.addGoods(spec().getPrimaryFoodType(), 100);
        profile(3, 3, 3, 3, 3, 3);
        assertTrue(colony.governmentChange(colony.getUnitCount() + 1) < 0);
        assertEquals(3, count(arrange(colony).getUnitList(),
                              u -> u.getWorkType() == bells));
        // With enough liberty it can grow, and liberty is one of many
        colony.modifyLiberty(4 * Colony.LIBERTY_PER_REBEL);
        assertTrue(colony.governmentChange(colony.getUnitCount() + 1) >= 0);
        assertTrue(count(arrange(colony).getUnitList(),
                         u -> u.getWorkType() == bells) < 3);
    }

    public void testLibertyFather() {
        start();
        final FoundingFather jefferson = spec().getFoundingFather("model.foundingFather.thomasJefferson");
        final FoundingFather pocahontas = spec().getFoundingFather("model.foundingFather.pocahontas");
        profile(3, 3, 3, 3, 3, 3);
        // Early on Pocahontas weighs 7 and Jefferson 4, but liberty
        // lets colonies grow
        assertEquals(0, game.getAge());
        assertEquals(jefferson, ai.selectFoundingFather(List.of(pocahontas, jefferson)));
    }

    public void testTeacher() {
        start();
        profile(3, 5, 3, 3, 3, 3);
        final Colony colony = colony(dutch, 5, 8, 10);
        colony.getUnitList().get(0).changeType(farmer);
        colony.addBuilding(new ServerBuilding(game, colony, schoolhouse));
        Colony col = arrange(colony);
        final Building school = col.getBuilding(schoolhouse);
        assertEquals(1, school.getUnitCount());
        assertEquals(farmer, school.getUnitList().get(0).getType());

        // Nobody to teach
        for (Unit u : colony.getUnitList()) u.changeType(farmer);
        assertEquals(0, arrange(colony).getBuilding(schoolhouse).getUnitCount());

        // A small colony needs all hands
        profile(3, 1, 3, 3, 3, 3);
        final Colony small = colony(dutch, 5, 4, 4);
        small.getUnitList().get(0).changeType(farmer);
        small.addBuilding(new ServerBuilding(game, small, schoolhouse));
        assertEquals(0, arrange(small).getBuilding(schoolhouse).getUnitCount());
    }

    public void testNativeTrade() throws Exception {
        start();
        profile(3, 3, 5, 3, 3, 3);
        final Colony colony = colony(dutch, 9, 8, 4);
        final IndianSettlementBuilder builder = new IndianSettlementBuilder(game);
        final IndianSettlement camp = builder
            .settlementTile(game.getMap().getTile(7, 4)).initialBravesInCamp(5).build();
        Player.makeContact(dutch, camp.getOwner());
        camp.getTile().setExplored(dutch, true);
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        colony.addGoods(wares, 100);
        assertNull("They have nothing to pay with",
            NativeTradeMission.findTrip(ai, colony.getTile()));
        colony.removeGoods(wares, 100);
        camp.addGoods(furs, 200);
        camp.addGoods(spec().getGoodsType("model.goods.silver"), 200);
        assertEquals(colony, NativeTradeMission.findMarket(ai, wares));
        colony.addGoods(wares, 100);
        ai.getAIColony(colony).update(new LogBuilder(64));
        assertTrue(ai.wantsTradeWagon(colony));
        // The trading advantage of the Dutch wants wagons even with a
        // neutral character, not without any taste for commerce
        profile(3, 3, 3, 3, 3, 3);
        assertTrue(ai.wantsTradeWagon(colony));
        profile(3, 3, 1, 3, 3, 3);
        assertFalse(ai.wantsTradeWagon(colony));

        final Unit unit = new ServerUnit(game, colony.getTile(), dutch, wagon);
        final AIUnit aiUnit = ai.getAIUnit(unit);
        final NativeTradeMission.Trip trip = NativeTradeMission.findTrip(ai, unit.getTile());
        assertNotNull(trip);
        final NativeTradeMission mission = new NativeTradeMission(ai.getAIMain(), aiUnit, trip);
        aiUnit.setMission(mission);
        assertEquals(camp, mission.getTarget());

        // Saved and loaded
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw)) {
            mission.toXML(xw);
        }
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            final NativeTradeMission read = new NativeTradeMission(ai.getAIMain(), aiUnit, xr);
            assertEquals(camp, read.getTarget());
            assertTrue(read.isValid());
        }

        // They pay with what they have
        for (int i = 0; i < 10 && camp.getGoodsCount(wares) == 0; i++) {
            unit.setMovesLeft(unit.getInitialMovesLeft());
            mission.doMission(new LogBuilder(64));
            for (int j = 0; j < 20 && camp.getGoodsCount(wares) == 0; j++) Thread.sleep(20);
        }
        assertTrue(camp.getGoodsCount(wares) > 0);
        assertTrue(unit.getGoodsCount(furs) + unit.getGoodsCount(
                spec().getGoodsType("model.goods.silver")) > 0);

        // War is bad for trade
        colony.addGoods(wares, 100);
        dutch.setStance(camp.getOwner(), Stance.WAR);
        camp.getOwner().setStance(dutch, Stance.WAR);
        ai.getAIColony(colony).update(new LogBuilder(64));
        assertNull(NativeTradeMission.findTrip(ai, unit.getTile()));
    }

    public void testMissionaries() {
        start();
        colony(dutch, 5, 8, 2);
        colony(dutch, 5, 4, 2);
        profile(3, 3, 3, 3, 3, 5);
        assertEquals(2, ai.missionariesNeeded());
        profile(3, 3, 3, 3, 3, 3);
        assertEquals(0, ai.missionariesNeeded());
        // A free colonist only goes if he is dressed for it.
        final Unit unit = new ServerUnit(game, dutch.getEurope(), dutch, colonist);
        final AIUnit aiUnit = ai.getAIUnit(unit);
        assertNotNull(MissionaryMission.invalidMissionReason(aiUnit));
        assertTrue(aiUnit.equipForRole(spec().getMissionaryRole()));
        assertNull(MissionaryMission.invalidMissionReason(aiUnit));
    }

    public void testFriends() {
        start();
        colony(dutch, 5, 8, 2);
        colony(french, 10, 8, 2);
        Player.makeContact(dutch, french);
        dutch.setStance(french, Stance.PEACE);
        french.setStance(dutch, Stance.PEACE);
        profile(3, 3, 3, 3, 3, 3);
        assertNull(ai.makeProposal(french));
        profile(3, 3, 3, 3, 3, 5);
        final DiplomaticTrade dt = ai.makeProposal(french);
        assertNotNull(dt);
        assertTrue(dt.getItems().stream().anyMatch(i -> i.getStance() == Stance.ALLIANCE));
    }

    public void testFoundingFathers() {
        start();
        final FoundingFather smith = spec().getFoundingFather("model.foundingFather.adamSmith");
        final FoundingFather brebeuf = spec().getFoundingFather("model.foundingFather.fatherJeanDeBrebeuf");
        profile(3, 3, 5, 3, 3, 1);
        assertEquals(smith, ai.selectFoundingFather(Arrays.asList(brebeuf, smith)));
        profile(3, 3, 1, 3, 3, 5);
        assertEquals(brebeuf, ai.selectFoundingFather(Arrays.asList(brebeuf, smith)));
    }
}
