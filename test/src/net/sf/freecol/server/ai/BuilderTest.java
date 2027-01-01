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
import java.util.List;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.mission.BuildColonyMission;
import net.sf.freecol.server.ai.mission.TransportMission;
import net.sf.freecol.server.ai.mission.WorkInsideColonyMission;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * Those who found new colonies: not more than needed, and nobody waits
 * for a ship in vain.  There is land in the west and in the east.
 * Ships take along who goes the same way.
 */
public class BuilderTest extends FreeColTestCase {

    private Game game;
    private ServerPlayer dutch;
    private EuropeanAIPlayer ai;
    private Colony west;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        final TileType plains = spec().getTileType("model.tile.plains");
        final MapBuilder builder = new MapBuilder(getGame());
        builder.setDimensions(40, 20)
            .setBaseTileType(spec().getTileType("model.tile.ocean"));
        builder.setExploredByAll(true);
        for (int y = 4; y < 16; y++) {
            for (int x = 2; x < 8; x++) builder.setTileType(x, y, plains);
            for (int x = 22; x < 28; x++) builder.setTileType(x, y, plains);
        }
        for (int y = 0; y < 20; y++) {
            builder.setTileType(39, y, spec().getTileType("model.tile.highSeas"));
        }
        final Map map = builder.build();
        game = ServerTestHelper.startServerGame(map);
        map.resetContiguity();
        map.resetHighSeasCount();
        dutch = (ServerPlayer)game.getPlayerByNationId("model.nation.dutch");
        ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain()
            .getAIPlayer(dutch);
        for (Tile t : map.getTileList(x -> true)) t.setExplored(dutch, true);
        west = colony("West", 7, 8, 3);
        game.setCurrentPlayer(dutch);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(String name, int x, int y, int people) {
        return new FreeColTestUtils().getColonyBuilder().player(dutch)
            .colonyTile(game.getMap().getTile(x, y)).colonyName(name)
            .initialColonists(people).build();
    }

    private AIUnit colonist(Tile tile) {
        return ai.getAIMain().getAIUnit(new ServerUnit(game, tile, dutch,
                spec().getUnitType("model.unit.freeColonist")));
    }

    private long builders() {
        return dutch.getUnits().filter(u -> ai.getAIUnit(u)
            .getMission() instanceof BuildColonyMission).count();
    }

    /** Every pass of a turn counts the builders of the one before. */
    public void testNotMoreThanNeeded() {
        final int needed = ai.buildersNeeded();
        assertTrue(needed > 0);
        for (int i = 0; i < 6; i++) colonist(west.getTile());
        final List<AIUnit> all = new ArrayList<>(ai.getAIUnits());
        for (int pass = 0; pass < 3; pass++) {
            ai.giveNormalMissions(new LogBuilder(64), all);
            assertEquals("Pass " + pass, needed, builders());
            // The next pass also gets those who are ready.
            for (AIUnit au : ai.getAIUnits()) {
                if (!(au.getMission() instanceof BuildColonyMission)
                    && !au.getUnit().isNaval() && !all.contains(au)) {
                    au.changeMission(null);
                    all.add(au);
                }
            }
        }
    }

    /** Nobody crosses the sea to join a colony, or to be one too many. */
    public void testWaitingInVain() {
        final Colony east = colony("East", 22, 8, 1);
        final Tile site = game.getMap().getTile(25, 12);
        final AIUnit join = colonist(west.getTile());
        join.changeMission(new BuildColonyMission(ai.getAIMain(), join, east));
        final List<AIUnit> many = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final AIUnit au = colonist(west.getTile());
            au.changeMission(new BuildColonyMission(ai.getAIMain(), au, site));
            assertTrue(au.getMission().isValid());
            many.add(au);
        }
        // This one is there already.
        final AIUnit there = colonist(game.getMap().getTile(24, 12));
        there.changeMission(new BuildColonyMission(ai.getAIMain(), there, site));

        ai.giveNormalMissions(new LogBuilder(64), new ArrayList<>(ai.getAIUnits()));
        assertFalse(String.valueOf(join.getMission()),
            join.getMission() instanceof BuildColonyMission
                && join.getMission().getTarget() == east);
        assertTrue(there.getMission() instanceof BuildColonyMission);
        final long waiting = many.stream().filter(au -> au.getMission()
            instanceof BuildColonyMission).count();
        assertTrue("Waiting " + waiting, waiting <= ai.buildersNeeded());
    }

    /** A ship takes along who goes where it goes, and nobody else. */
    public void testTakeAlong() throws Exception {
        final AIMain aiMain = ai.getAIMain();
        final Colony east = colony("East", 22, 8, 1);
        final Colony south = colony("South", 22, 13, 1);
        final AIUnit ship = aiMain.getAIUnit(new ServerUnit(game,
                west.getTile(), dutch, spec().getUnitType("model.unit.merchantman")));
        final TransportMission tm = new TransportMission(aiMain, ship);
        ship.changeMission(tm);
        final AIUnit aboard = passenger(ship.getUnit(), east);
        assertTrue(tm.queueTransportable(aboard, false, new LogBuilder(64)));
        final AIUnit elsewhere = passenger(west.getTile(), south);
        final AIUnit same = passenger(west.getTile(), east);

        final java.lang.reflect.Field supply
            = EuropeanAIPlayer.class.getDeclaredField("transportSupply");
        supply.setAccessible(true);
        @SuppressWarnings("unchecked") final java.util.Collection<TransportableAIObject>
            all = (java.util.Collection<TransportableAIObject>)supply.get(ai);
        all.clear();
        all.add(elsewhere);
        all.add(same);
        final java.lang.reflect.Method queue = TransportMission.class
            .getDeclaredMethod("queueEasilyTransportedCargo", Unit.class);
        queue.setAccessible(true);
        queue.invoke(tm, ship.getUnit());
        assertSame(ship.getUnit(), same.getUnit().getLocation());
        assertSame(west.getTile(), elsewhere.getUnit().getLocation());
        assertTrue(tm.isTransporting(same));
        assertSame(east, tm.getTarget());
        assertFalse(all.contains(same));
        assertTrue(all.contains(elsewhere));
    }

    private AIUnit passenger(Location from, Colony to) {
        final AIUnit au = ai.getAIMain().getAIUnit(new ServerUnit(game, from,
                dutch, spec().getUnitType("model.unit.freeColonist")));
        au.changeMission(new WorkInsideColonyMission(ai.getAIMain(), au,
                ai.getAIMain().getAIColony(to)));
        return au;
    }

    /** With no colony on this side there is nothing else to do. */
    public void testStrandedAbroad() {
        final AIUnit au = colonist(game.getMap().getTile(24, 12));
        au.changeMission(new BuildColonyMission(ai.getAIMain(), au, west));
        ai.giveNormalMissions(new LogBuilder(64), new ArrayList<>(List.of(au)));
        assertTrue(au.getMission() instanceof BuildColonyMission);
        assertSame(west, au.getMission().getTarget());
    }

    /** A builder that finds no site goes to a colony it can walk to. */
    public void testSmallerColony() {
        colony("East", 22, 8, 1);
        final Colony big = colony("Big", 4, 12, 4);
        for (Tile t : game.getMap().getTileList(t -> t.isLand()
                    && !t.hasSettlement())) { // No site anywhere
            t.changeType(spec().getTileType("model.tile.mountains"));
        }
        final AIUnit au = colonist(big.getTile());
        au.changeMission(new BuildColonyMission(ai.getAIMain(), au, big));
        au.getMission().doMission(new LogBuilder(64));
        assertTrue(au.getMission() instanceof BuildColonyMission);
        assertSame(west, au.getMission().getTarget());

        // Without one it does not wait for a ship.
        dutch.getColonyList().stream().filter(c -> c == west)
            .forEach(c -> dutch.csDisposeSettlement(c,
                new net.sf.freecol.common.networking.ChangeSet()));
        game.getMap().getTile(7, 8).changeType(spec()
            .getTileType("model.tile.mountains"));
        au.changeMission(new BuildColonyMission(ai.getAIMain(), au, big));
        au.getMission().doMission(new LogBuilder(64));
        assertNull(au.getMission());
    }

    /** Tools that are left over go to a town of ours that wants them. */
    public void testShareTools() {
        final Colony south = colony("South", 7, 13, 3);
        final AIColony from = ai.getAIMain().getAIColony(west),
            to = ai.getAIMain().getAIColony(south);
        final GoodsType tools = spec().getGoodsType("model.goods.tools");
        west.addGoods(tools, 100);
        from.update(new LogBuilder(64));
        assertEquals("Nobody asks", 0, count(from, tools));

        to.addWish(new GoodsWish(ai.getAIMain(), south, 50, 20, tools));
        from.update(new LogBuilder(64));
        assertEquals(1, count(from, tools));
        for (AIGoods aig : from.getExportGoods()) {
            if (aig.getGoodsType() != tools) continue;
            assertSame(south, aig.getTransportDestination());
            assertTrue(aig.getGoodsAmount() >= 20);
        }
        from.update(new LogBuilder(64));
        assertEquals("Only once", 1, count(from, tools));
    }

    private int count(AIColony aic, GoodsType type) {
        return (int)aic.getExportGoods().stream()
            .filter(aig -> aig.getGoodsType() == type).count();
    }

    /** Without work here, and with a ship, there is work overseas. */
    public void testWorkOverseas() {
        final Colony east = colony("East", 22, 8, 1);
        for (Tile t : west.getTile().getSurroundingTiles(1)) {
            if (t.isLand()) t.changeType(spec().getTileType("model.tile.arctic"));
        }
        west.invalidateCache();
        // The computer player lists its people once a turn.
        final AIUnit first = colonist(west.getTile()),
            second = colonist(west.getTile()),
            third = colonist(west.getTile());
        assertNull("No ship", ai.getResettleMission(first));

        new ServerUnit(game, west.getTile(), dutch,
                       spec().getUnitType("model.unit.caravel"));
        assertNotNull(ai.getResettleMission(first));
        assertSame(east, first.getMission().getTarget());

        // No more than the ship can take.
        assertNotNull(ai.getResettleMission(second));
        assertNull("The ship is full", ai.getResettleMission(third));
    }

    private Location getMarket(AIColony aic, GoodsType type) {
        for (AIGoods aig : aic.getExportGoods()) {
            if (aig.getGoodsType() == type) return aig.getTransportDestination();
        }
        return null;
    }

    /** A town inland sells its goods by way of a port or customs house. */
    public void testInlandGoods() {
        final Colony inland = colony("Inland", 4, 10, 3);
        assertFalse(inland.isConnectedPort());
        final AIColony aic = ai.getAIMain().getAIColony(inland);
        final GoodsType cigars = spec().getGoodsType("model.goods.cigars");

        inland.addGoods(cigars, 30);
        aic.update(new LogBuilder(64));
        assertNotSame("Too little for a wagon", west, getMarket(aic, cigars));

        inland.addGoods(cigars, 50);
        aic.update(new LogBuilder(64));
        assertSame("To the port", west, getMarket(aic, cigars));

        west.addGoods(cigars, west.getWarehouseCapacity());
        aic.update(new LogBuilder(64));
        assertNotSame("The port is full", west, getMarket(aic, cigars));

        // Further away, but it sells at once.
        final Colony customs = colony("Customs", 4, 14, 3);
        west.removeGoods(cigars);
        customs.addBuilding(new ServerBuilding(game, customs,
                spec().getBuildingType("model.building.customHouse")));
        aic.update(new LogBuilder(64));
        assertSame("To the customs house", customs, getMarket(aic, cigars));

        // What we build with is not for sale.
        final GoodsType tools = spec().getGoodsType("model.goods.tools");
        inland.addGoods(tools, 100);
        aic.update(new LogBuilder(64));
        assertNull(getMarket(aic, tools));
    }

    /** Nobody crosses the ocean for a handful of goods. */
    public void testSmallLoads() {
        final AIColony aic = ai.getAIMain().getAIColony(west);
        final GoodsType cigars = spec().getGoodsType("model.goods.cigars");
        west.addGoods(cigars, 30);
        aic.update(new LogBuilder(64));
        assertSame(dutch.getEurope(), getMarket(aic, cigars));
        assertEquals("Not worth a voyage", 0, ai.getWaitingGoods());
        assertTrue(aic.getExportGoods().get(0).isSmallLoad());

        west.addGoods(cigars, 70);
        aic.update(new LogBuilder(64));
        assertEquals(100, ai.getWaitingGoods());
        assertFalse(aic.getExportGoods().get(0).isSmallLoad());
    }

    /** People without work take the arms from the warehouse. */
    public void testArmIdleColonist() {
        final AIUnit idle = colonist(west.getTile());
        assertNull("No arms", ai.armIdleColonist());

        west.addGoods(spec().getGoodsType("model.goods.muskets"), 50);
        west.addGoods(spec().getGoodsType("model.goods.horses"), 75);
        dutch.setGold(0);
        assertSame(idle.getUnit(), ai.armIdleColonist());
        assertTrue(idle.getUnit().isArmed());
        assertTrue(idle.getUnit().isMounted());
        assertNull("Nobody else is idle", ai.armIdleColonist());

        // Not enough horses left: on foot.
        west.addGoods(spec().getGoodsType("model.goods.muskets"), 50);
        idle.getUnit().changeRole(spec().getDefaultRole(), 0);
        assertSame(idle.getUnit(), ai.armIdleColonist());
        assertTrue(idle.getUnit().isArmed());
        assertFalse(idle.getUnit().isMounted());
    }

    /** Pay for what gives most for the gold, and keep half of it. */
    public void testBuyBuildings() {
        ai.updateStrategy();
        final Colony south = colony("South", 7, 13, 3);
        final BuildingType mill = spec().getBuildingType("model.building.lumberMill"),
            walls = spec().getBuildingType("model.building.stockade");
        west.setCurrentlyBuilding(mill);
        south.setCurrentlyBuilding(walls);
        final GoodsType hammers = spec().getGoodsType("model.goods.hammers");
        final int need = mill.getRequiredGoodsList().stream()
            .filter(ag -> ag.getType() == hammers)
            .mapToInt(AbstractGoods::getAmount).sum();
        west.addGoods(hammers, need - 10);
        final int price = west.getPriceForBuilding();
        assertTrue(price > 0);

        dutch.setGold(2 * price - 1);
        ai.buyBuildings();
        assertEquals("Too little gold", 2 * price - 1, dutch.getGold());

        dutch.setGold(2 * price);
        ai.buyBuildings();
        assertEquals(price, dutch.getGold());
        assertTrue(west.canPayToFinishBuilding());
        assertEquals("Paid", 0, west.getPriceForBuilding());

        dutch.setGold(100000);
        ai.buyBuildings();
        assertEquals("Not for walls", 100000, dutch.getGold());
    }
}
