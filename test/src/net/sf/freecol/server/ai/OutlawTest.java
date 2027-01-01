/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

import java.util.List;
import java.util.Properties;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.mission.SmugglingMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * The nation settings alwaysAtWar and alwaysAllowedToTrade, which make
 * an outlaw nation such as the pirates.
 */
public class OutlawTest extends FreeColTestCase {

    private static final GoodsType rum = spec().getGoodsType("model.goods.rum");

    private Game game;
    private ServerPlayer outlaw, french, natives;
    private Colony ours, theirs;


    private static void settings(boolean war, boolean trade) {
        final Nation nation = spec().getNation("model.nation.dutch");
        final Properties p = new Properties();
        p.setProperty("alwaysAtWar", "" + war);
        p.setProperty("alwaysAllowedToTrade", "" + trade);
        p.setProperty("birthFood", "0");
        p.setProperty("birthUnits", "");
        nation.applySettings(p, null, nation.getREFNation());
    }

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
        outlaw = (ServerPlayer)game.getPlayerByNationId("model.nation.dutch");
        french = (ServerPlayer)game.getPlayerByNationId("model.nation.french");
        natives = (ServerPlayer)game.getPlayerByNationId("model.nation.tupi");
        ours = colony(outlaw, 7);
        theirs = colony(french, 22);
        for (Tile t : map.getTileList(x -> true)) t.setExplored(outlaw, true);
        settings(true, true);
    }

    @Override
    protected void tearDown() throws Exception {
        settings(false, false); // The specification is shared
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(Player player, int x) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, 8)).colonyName("C" + x)
            .initialColonists(3).build();
    }

    private void stance(Stance stance) {
        outlaw.setStance(french, stance);
        french.setStance(outlaw, stance);
    }

    public void testAlwaysAtWar() {
        assertEquals(Stance.WAR, Player.boundStance(outlaw, french));
        assertEquals(Stance.WAR, Player.boundStance(french, outlaw));
        assertNull("Free with natives", Player.boundStance(natives, outlaw));
        assertNull("Not our business", Player.boundStance(french, natives));

        // A first contact is a declaration of war, but not with natives.
        outlaw.csNativeFirstContact(natives, null, new ChangeSet());
        assertEquals(Stance.PEACE, natives.getStance(outlaw));
        stance(Stance.UNCONTACTED);
        final Unit ship = new ServerUnit(game, game.getMap().getTile(21, 8),
            outlaw, spec().getUnitType("model.unit.merchantman"));
        outlaw.csEuropeanFirstContact(ship, theirs, null, new ChangeSet());
        assertEquals(Stance.WAR, french.getStance(outlaw));

        // An old peace does not last, and there is no new one.
        stance(Stance.PEACE);
        outlaw.csEnforceBoundStances(new ChangeSet());
        assertEquals(Stance.WAR, outlaw.getStance(french));
        assertEquals(Stance.WAR, french.getStance(outlaw));
        assertFalse(french.csChangeStance(Stance.PEACE, outlaw, true, new ChangeSet()));
        assertFalse(new StanceTradeItem(game, french, outlaw, Stance.PEACE).isValid());
        assertFalse(new StanceTradeItem(game, french, outlaw, Stance.ALLIANCE).isValid());
        assertFalse(TradeAgreementTradeItem.isPossible(french, outlaw));

        // Others do not count it as a war, the outlaws do.
        for (Player p : game.getLivePlayerList(french, outlaw)) {
            french.setStance(p, Stance.PEACE);
        }
        assertFalse(french.isAtWar());
        assertTrue(outlaw.isAtWar());
        assertFalse(french.isPotentialFriend(outlaw));
    }

    public void testTradeInWar() {
        stance(Stance.WAR);
        final Tile sea = theirs.getTile().getNeighbourOrNull(Direction.NW);
        final Tile off = (sea != null && !sea.isLand()) ? sea
            : game.getMap().getTile(21, 8);
        assertFalse(off.isLand());
        final Unit ship = new ServerUnit(game, off, outlaw,
            spec().getUnitType("model.unit.merchantman"));
        assertEquals(Unit.MoveType.ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS,
            ship.getSimpleMoveType(theirs.getTile()));

        settings(true, false);
        assertEquals("War stops trade as a rule", Unit.MoveType.MOVE_NO_ACCESS_WAR,
            ship.getSimpleMoveType(theirs.getTile()));
        settings(true, true);

        // The other way round, and a fair offer is accepted.
        final Unit visitor = new ServerUnit(game, game.getMap().getTile(8, 8),
            french, spec().getUnitType("model.unit.merchantman"));
        assertEquals(Unit.MoveType.ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS,
            visitor.getSimpleMoveType(ours.getTile()));
        ours.addGoods(rum, 100);
        french.modifyGold(5000);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        final Goods goods = new Goods(game, ours, rum, 50);
        final int price = -ai.getSmugglersPrice(goods, true);
        assertTrue(price > 0);
        assertTrue("Cheaper than the market",
            price < outlaw.getMarket().getBidPrice(rum, 50));
        assertEquals(TradeStatus.ACCEPT_TRADE,
            ai.acceptDiplomaticTrade(offer(goods, price)));
        assertFalse(TradeStatus.ACCEPT_TRADE
            == ai.acceptDiplomaticTrade(offer(goods, price / 2)));
    }

    private DiplomaticTrade offer(Goods goods, int gold) {
        final DiplomaticTrade dt = new DiplomaticTrade(game, TradeContext.TRADE,
            french, outlaw, null, 1);
        dt.add(new GoodsTradeItem(game, outlaw, french, goods));
        dt.add(new GoldTradeItem(game, french, outlaw, gold));
        return dt;
    }

    public void testSmuggler() throws Exception {
        stance(Stance.WAR);
        final AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)aiMain.getAIPlayer(outlaw);
        final Unit ship = new ServerUnit(game, ours.getTile(), outlaw,
            spec().getUnitType("model.unit.merchantman"));
        assertNull("Nothing to sell", SmugglingMission.findTrip(ai, ship));
        ours.addGoods(rum, 100);
        french.modifyGold(5000);
        final SmugglingMission.Trip trip = SmugglingMission.findTrip(ai, ship);
        assertNotNull(trip);

        final AIUnit aiUnit = ai.getAIUnit(ship);
        final SmugglingMission m = new SmugglingMission(aiMain, aiUnit, trip);
        aiUnit.changeMission(m);
        assertSame(theirs, m.getTarget());
        assertTrue(m.isValid());
        game.setCurrentPlayer(outlaw);
        for (int i = 0; i < 12 && ai.getTurnsSinceVisit(theirs) > 0; i++) {
            ship.setMovesLeft(ship.getInitialMovesLeft());
            aiUnit.doMission(new LogBuilder(64));
        }
        assertTrue("Arrived", ship.getTile().isAdjacent(theirs.getTile()));
        // The answer comes from another thread.
        for (int i = 0; i < 100 && theirs.getGoodsCount(rum) == 0; i++) {
            Thread.sleep(50);
        }
        assertEquals("Sold", 100, theirs.getGoodsCount(rum));
        assertEquals(0, ship.getGoodsList().size());
        assertTrue(french.getGold() < 5000);
        assertNull("Give them a rest", SmugglingMission.findTrip(ai, ship));
    }

    /** A ship at sea fetches the goods first. */
    public void testSmugglerFetches() {
        stance(Stance.WAR);
        final AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)aiMain.getAIPlayer(outlaw);
        final Unit ship = new ServerUnit(game, game.getMap().getTile(14, 8),
            outlaw, spec().getUnitType("model.unit.merchantman"));
        assertNull("Nothing to sell", SmugglingMission.findTrip(ai, ship));
        ours.addGoods(rum, 100);
        french.modifyGold(5000);
        final AIUnit aiUnit = ai.getAIUnit(ship);
        final SmugglingMission m = new SmugglingMission(aiMain, aiUnit,
            SmugglingMission.findTrip(ai, ship));
        aiUnit.changeMission(m);
        final Unit second = new ServerUnit(game, game.getMap().getTile(15, 8),
            outlaw, spec().getUnitType("model.unit.merchantman"));
        assertNull("One is enough", SmugglingMission.findTrip(ai, second));
        game.setCurrentPlayer(outlaw);
        for (int i = 0; i < 5 && !ship.hasGoodsCargo(); i++) {
            assertTrue(m.isValid());
            ship.setMovesLeft(ship.getInitialMovesLeft());
            aiUnit.doMission(new LogBuilder(64));
        }
        assertEquals("Loaded", 100, ship.getGoodsCount(rum));
        assertSame(m, aiUnit.getMission());
        for (int i = 0; i < 12 && ai.getTurnsSinceVisit(theirs) > 0; i++) {
            ship.setMovesLeft(ship.getInitialMovesLeft());
            aiUnit.doMission(new LogBuilder(64));
        }
        assertTrue("Arrived", ship.getTile().isAdjacent(theirs.getTile()));
    }

    public void testSmugglerPoorCustomer() {
        stance(Stance.WAR);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        final Unit ship = new ServerUnit(game, ours.getTile(), outlaw,
            spec().getUnitType("model.unit.merchantman"));
        ours.addGoods(rum, 100);
        final int all = french.getMarket().getSalePrice(rum, 100);
        french.modifyGold(-french.getGold());
        assertNull("Penniless", SmugglingMission.findTrip(ai, ship));
        french.modifyGold(all / 2);
        assertNotNull("Buys a part", SmugglingMission.findTrip(ai, ship));
    }

    /** With birthFood and birthUnits, other people come for less food. */
    public void testBirth() {
        final GoodsType food = spec().getPrimaryFoodType();
        assertEquals(200, ours.getFoodPerColonist());
        final Properties p = new Properties();
        p.setProperty("birthFood", "100");
        p.setProperty("birthUnits", "model.unit.indenturedServant, model.unit.pettyCriminal");
        final Nation nation = outlaw.getNation();
        nation.applySettings(p, null, nation.getREFNation());
        assertEquals(2, nation.getBirthUnits().size());
        assertEquals(100, ours.getFoodPerColonist());
        assertEquals("Others as before", 200, theirs.getFoodPerColonist());

        for (Colony c : new Colony[] { ours, theirs }) {
            c.removeGoods(food);
            c.addGoods(food, 120);
            c.invalidateCache();
        }
        final int before = ours.getTile().getUnitCount();
        final int stock = ours.getGoodsCount(food)
            + ours.getNetProductionOf(food);
        ServerTestHelper.newTurn();
        assertEquals("One more", before + 1, ours.getTile().getUnitCount());
        final Unit born = ours.getTile().getUnitList().get(before);
        assertTrue(born.getType().getId(), nation.getBirthUnits().contains(born.getType()));
        assertTrue("Food is used", ours.getGoodsCount(food) < 100);
        assertEquals("Nobody yet", 0, theirs.getTile().getUnitCount());

        // The new owner decides.
        ((net.sf.freecol.server.model.ServerColony)ours).csChangeOwner(french, false, null, new ChangeSet());
        assertEquals(200, ours.getFoodPerColonist());
    }

    public void testStronghold() {
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        assertEquals("No preference", 1.0,
            ai.getStrongholdFactor(game.getMap().getTile(7, 12)));
        assertEquals(1.0, ai.getGoodsWeight(rum));
        assertEquals(0, ai.getGarrison());
        assertFalse(ai.isPirate());
    }

    /** With only soldiers left and no settlement, a player starts again. */
    public void testStartAgain() {
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        final Turn was = game.getTurn();
        try {
            game.setTurn(new Turn(30));
            game.setCurrentPlayer(outlaw);
            for (Colony c : outlaw.getColonyList()) {
                ((ServerPlayer)outlaw).csDisposeSettlement(c, new ChangeSet());
            }
            assertFalse(outlaw.hasSettlements());
            final Unit soldier = new ServerUnit(game, game.getMap().getTile(7, 8),
                outlaw, spec().getUnitType("model.unit.freeColonist"),
                spec().getRole("model.role.soldier"));
            assertTrue(soldier.isArmed());
            final AIUnit aiu = ai.getAIMain().getAIUnit(soldier);
            // A whole turn, as the army is given its orders elsewhere.
            ai.startWorking();
            assertTrue(String.valueOf(aiu.getMission()), outlaw.hasSettlements()
                || aiu.getMission() instanceof net.sf.freecol.server.ai
                    .mission.BuildColonyMission);
        } finally {
            game.setTurn(was);
        }
    }

    /** A colony that is full sends its people without work to another. */
    public void testResettle() {
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        final Colony small = new FreeColTestUtils().getColonyBuilder()
            .player(outlaw).colonyTile(game.getMap().getTile(4, 12))
            .colonyName("Small").initialColonists(1).build();
        for (int i = 0; i < 6; i++) ours.joinColony(new ServerUnit(game,
                ours.getTile(), outlaw, spec().getUnitType("model.unit.freeColonist")));
        ours.invalidateCache();
        assertTrue("Full", ours.getPreferredSizeChange() <= 0);
        // One founds a colony, the other goes where there is room.
        final List<AIUnit> idle = new java.util.ArrayList<>();
        for (int i = 0; i < 2; i++) idle.add(ai.getAIMain().getAIUnit(
            new ServerUnit(game, ours.getTile(), outlaw,
                spec().getUnitType("model.unit.indenturedServant"))));
        game.setCurrentPlayer(outlaw);
        ai.giveNormalMissions(new LogBuilder(64), new java.util.ArrayList<>(idle));
        assertTrue(idle.get(0).getMission() + " " + idle.get(1).getMission(),
            idle.stream().anyMatch(au -> au.getMission() != null
                && au.getMission().getTarget() == small));
    }

    /** The preferences of the nation type reach a player with a profile. */
    public void testPreferences() throws Exception {
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(outlaw);
        assertNotNull(ai.getAIProfile());
        final java.lang.reflect.Field f = net.sf.freecol.common.model
            .EuropeanNationType.class.getDeclaredField("aiPreferences");
        f.setAccessible(true);
        @SuppressWarnings("unchecked") final java.util.Map<String, String> prefs
            = (java.util.Map<String, String>)f.get(outlaw.getNationType());
        final java.util.Map<String, String> old = new java.util.HashMap<>(prefs);
        try {
            prefs.put("stronghold", "2");
            prefs.put("garrison", "1");
            prefs.put("colonySize", "6");
            prefs.put("piracy", "2");
            assertEquals(1, ai.getGarrison());
            assertEquals(6.0, ai.getAIWeight("colonySize", 0.0));
            assertTrue(ai.isPirate());
            assertFalse("No limit", ai.hasEnoughColonies());
            final Tile coast = game.getMap().getTile(7, 12);
            final double plains = ai.getStrongholdFactor(coast);
            assertTrue(plains > 1.0);
            final TileType was = coast.getType();
            coast.changeType(spec().getTileType("model.tile.hills"));
            assertTrue("Hills are better", ai.getStrongholdFactor(coast) > plains);
            coast.changeType(was);
            // Not next door to others
            assertTrue(ai.getStrongholdFactor(game.getMap().getTile(27, 14))
                > ai.getStrongholdFactor(game.getMap().getTile(22, 10)));

            // Somebody stands guard, with arms from the store.
            final Colony c = colony(outlaw, 4);
            for (int i = 0; i < 2; i++) new ServerUnit(game, c.getTile(), outlaw,
                spec().getUnitType("model.unit.freeColonist"));
            c.addGoods(spec().getGoodsType("model.goods.muskets"), 50);
            c.addGoods(spec().getPrimaryFoodType(), 100);
            final AIColony aic = ai.getAIColony(c);
            assertNotNull(aic);
            game.setCurrentPlayer(outlaw);
            aic.requestRearrange();
            aic.rearrangeColony(new LogBuilder(64));
            assertEquals(1L, c.getTile().getUnits().filter(Unit::isArmed).count());

            // Enough is enough
            prefs.put("colonies", String.valueOf(outlaw.getSettlementCount() + 1));
            assertFalse(ai.hasEnoughColonies());
            prefs.put("colonies", String.valueOf(outlaw.getSettlementCount()));
            assertTrue(ai.hasEnoughColonies());
            assertEquals(0, ai.buildersNeeded());
            final Colony prize = colony(french, 30);
            stance(Stance.WAR);
            final Unit raider = new ServerUnit(game, game.getMap().getTile(32, 8),
                outlaw, spec().getUnitType("model.unit.artillery"));
            final AIUnit aiRaider = ai.getAIMain().getAIUnit(raider);
            assertEquals("not-worth-attack", UnitSeekAndDestroyMission
                .invalidMissionReason(aiRaider, prize));
            assertTrue(ai.getInvasionTargets(french).isEmpty());
            prefs.remove("colonies");
            assertNull(UnitSeekAndDestroyMission
                .invalidMissionReason(aiRaider, prize));
            prefs.put("colonies", "1");
            assertFalse(ai.isAttackingSettlements());
        } finally {
            prefs.clear();
            prefs.putAll(old);
        }
    }
}
