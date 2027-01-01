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


package net.sf.freecol.server.ai.mission;

import java.io.File;

import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.HireNativesMessage;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIColony;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.model.NativePrices;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** A computer player in need hires warriors of friendly natives. */
public class HireNativesMissionTest extends FreeColTestCase {

    private Game game;
    private AIMain aiMain;
    private ServerPlayer dutch, french, tupi;
    private Colony colony;
    private IndianSettlement camp;


    private void start() {
        this.game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.dutch.setAI(true);
        this.camp = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.tupi).settlementTile(this.game.getMap().getTile(5, 7))
            .initialBravesInCamp(5).build();
        this.colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(9, 7)).initialColonists(4)
            .player(this.dutch).build();
        this.dutch.exploreForSettlement(this.colony);
        assertEquals(4, distance());
        Player.makeContact(this.tupi, this.dutch);
        this.camp.setContacted(this.dutch);
        this.camp.setAlarm(this.dutch, new Tension(0));
        this.dutch.setStance(this.french, Stance.WAR);
        this.french.setStance(this.dutch, Stance.WAR);
        this.dutch.setGold(5000);
        this.aiMain = ServerTestHelper.getServer().getAIMain();
        this.aiMain.findNewObjects(true);
        this.game.setCurrentPlayer(this.dutch);
        this.camp.getTile().seeTile(this.dutch);
        assertSame(this.camp, this.camp.getTile().getSettlement());
        turn(); // Everybody can move
    }

    private int distance() {
        return this.camp.getTile().getDistanceTo(this.colony.getTile());
    }

    private EuropeanAIPlayer ai() {
        return (EuropeanAIPlayer)this.aiMain.getAIPlayer(this.dutch);
    }

    private Unit enemy() {
        final Unit u = new ServerUnit(this.game,
            this.game.getMap().getTile(12, 7), this.french,
            spec().getUnitType("model.unit.veteranSoldier"),
            spec().getRole("model.role.soldier"));
        this.dutch.exploreTile(u.getTile());
        // Somebody on the lookout
        new ServerUnit(this.game, u.getTile().getNeighbourOrNull(Direction.E), this.dutch,
            spec().getUnitType("model.unit.wagonTrain"));
        this.dutch.invalidateCanSeeTiles();
        assertTrue(this.dutch.canSee(u.getTile()));
        return u;
    }

    private AIUnit hirer() {
        AIUnit ret = null;
        for (Unit u : this.dutch.getUnitSet()) {
            final AIUnit aiu = this.aiMain.getAIUnit(u);
            if (aiu != null && aiu.hasMission(HireNativesMission.class)) {
                assertNull("One at a time", ret);
                ret = aiu;
            }
        }
        return ret;
    }

    private AIUnit hire() {
        ai().hireNatives(new LogBuilder(0));
        return hirer();
    }

    private void turn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Unit u : this.dutch.getUnitSet()) {
            u.setMovesLeft(u.getInitialMovesLeft());
        }
    }

    private Unit warrior() {
        for (Unit u : this.dutch.getUnitSet()) {
            if (NativeHire.AUXILIARY.equals(u.getType().getId())) return u;
        }
        return null;
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testOnlyInNeed() {
        start();
        assertTrue(this.colony.isBadlyDefended());
        assertNull("No enemy", hire());
        enemy();
        final AIUnit aiu = hire();
        assertNotNull(aiu);
        assertSame(this.camp, aiu.getMission().getTarget());
        assertEquals("Somebody from the colony", 3, this.colony.getUnitCount());
    }

    public void testWellDefended() {
        start();
        enemy();
        for (int i = 0; i < 7; i++) {
            new ServerUnit(this.game, this.colony.getTile(), this.dutch,
                spec().getUnitType("model.unit.veteranSoldier"),
                spec().getRole("model.role.dragoon"));
        }
        assertFalse(this.colony.isBadlyDefended());
        assertNull(hire());
    }

    public void testTooPoor() {
        start();
        enemy();
        this.dutch.setGold(599);
        assertEquals(600, NativeHire.getPrice(this.camp, this.dutch,
                                              NativeHire.Kind.WARRIOR));
        assertNull(hire());
        this.dutch.setGold(600);
        assertNotNull(hire());
    }

    /** Who has no gold can pay with goods they like. */
    public void testGoods() {
        start();
        enemy();
        this.dutch.setGold(0);
        assertNull(hire());
        this.camp.updateWantedGoods();
        final GoodsType type = this.camp.getWantedGoods(0);
        assertNotNull(type);
        this.colony.addGoods(type, 100);
        final AIColony aic = this.aiMain.getAIColony(this.colony);
        final Side want = NativePrices.getPay(this.camp, this.dutch, 100,
            new Side(this.colony.getCompactGoodsList(), 0));
        assertNotNull(want);
        assertTrue(want.get(type) > 0 && want.get(type) < 100);
        assertTrue(NativePrices.isEnough(this.camp, this.dutch, 100, want));
        final Side less = new Side(want);
        less.set(type, want.get(type) - 1);
        assertFalse(NativePrices.isEnough(this.camp, this.dutch, 100, less));
        assertNull("not more than there is", NativePrices.getPay(this.camp,
                this.dutch, 100000, new Side(this.colony.getCompactGoodsList(), 0)));
        assertNotNull(aic);
    }

    /** By a message, as a player does: the question, then the pay. */
    public void testPayWithGoods() {
        start();
        this.dutch.setGold(1000);
        this.camp.updateWantedGoods();
        final GoodsType type = this.camp.getWantedGoods(0);
        this.colony.addGoods(type, 100);
        final Unit scout = new ServerUnit(this.game,
            this.camp.getTile().getNeighbourOrNull(Direction.E), this.dutch,
            spec().getUnitType("model.unit.freeColonist"),
            spec().getRole("model.role.scout"));
        final FreeColServer server = ServerTestHelper.getServer();
        final int people = this.camp.getUnitCount(),
            had = this.camp.getGoodsCount(type);
        new HireNativesMessage(scout, this.camp, NativeHire.Kind.WARRIOR, null)
            .serverHandler(server, this.dutch);
        assertEquals("Only a question", people, this.camp.getUnitCount());
        assertEquals(1000, this.dutch.getGold());

        final Side pay = NativePrices.getPay(this.camp, this.dutch, 600,
            new Side(this.colony.getCompactGoodsList(), 1000));
        final int n = pay.get(type), gold = pay.getGold();
        assertTrue("goods first", n > 0);
        final Side cheap = new Side(pay);
        cheap.set(type, 1);
        new HireNativesMessage(scout, this.camp, NativeHire.Kind.WARRIOR, cheap)
            .serverHandler(server, this.dutch);
        assertEquals("Too little", people, this.camp.getUnitCount());
        final Side dream = new Side(pay);
        dream.set(type, 101);
        new HireNativesMessage(scout, this.camp, NativeHire.Kind.WARRIOR, dream)
            .serverHandler(server, this.dutch);
        assertEquals("More than there is", people, this.camp.getUnitCount());
        new HireNativesMessage(scout, this.camp, NativeHire.Kind.WARRIOR, pay)
            .serverHandler(server, this.dutch);
        assertEquals(people - 1, this.camp.getUnitCount());
        assertNotNull(warrior());
        assertEquals(1000 - gold, this.dutch.getGold());
        assertEquals(100 - n, this.colony.getGoodsCount(type));
        assertEquals(had + n, this.camp.getGoodsCount(type));
    }

    /** A computer player pays with trade goods, and gold for the rest. */
    public void testComputerPaysWithGoods() {
        start();
        enemy();
        final GoodsType type = spec().getGoodsType("model.goods.tradeGoods");
        this.camp.setWantedGoods(0, type);
        this.colony.addGoods(type, 40);
        this.dutch.setGold(599);
        final AIUnit aiu = hire();
        assertNotNull("Goods and gold together are enough", aiu);
        final int left = this.dutch.getGold();
        assertTrue("" + left, left > 0 && left < 599);
        for (int i = 0; i < 20 && warrior() == null; i++) {
            aiu.doMission(new LogBuilder(0));
            if (warrior() == null) turn();
        }
        assertNotNull(warrior());
        assertTrue(this.colony.getGoodsCount(type) < 40);
        assertTrue(this.camp.getGoodsCount(type) > 0);
        assertEquals(left, this.dutch.getGold());
    }

    /** Trade goods are always welcome, whatever else they wish for. */
    public void testTradeGoods() {
        start();
        final GoodsType type = spec().getGoodsType("model.goods.tradeGoods");
        final String[] wishes = { "rum", "cigars", "cloth" };
        for (int i = 0; i < wishes.length; i++) {
            this.camp.setWantedGoods(i,
                spec().getGoodsType("model.goods." + wishes[i]));
        }
        final Side stock = new Side();
        stock.set(type, 100);
        final Side pay = NativePrices.getPay(this.camp, this.dutch, 300, stock);
        assertNotNull(pay);
        assertTrue("" + pay.get(type), pay.get(type) > 0);
        assertEquals(0, pay.getGold());
        assertTrue(NativePrices.isEnough(this.camp, this.dutch, 300, pay));
    }

    /** In need, luxuries and spare horses go, but not what they need. */
    public void testWhatTheColonyCanMiss() {
        start();
        enemy();
        final GoodsType horses = spec().getGoodsType("model.goods.horses"),
            cigars = spec().getGoodsType("model.goods.cigars"),
            tools = spec().getGoodsType("model.goods.tools"),
            muskets = spec().getGoodsType("model.goods.muskets");
        this.dutch.setGold(0);
        for (GoodsType gt : spec().getGoodsTypeList()) this.colony.removeGoods(gt);
        this.camp.setWantedGoods(0, cigars);
        this.camp.setWantedGoods(1, tools);
        this.colony.addGoods(tools, 100);
        this.colony.addGoods(muskets, 100);
        this.colony.addGoods(horses, 50);
        assertNull("They keep these", HireNativesMission.getPay(this.aiMain,
                this.dutch, this.camp));
        this.colony.addGoods(cigars, 100);
        this.colony.addGoods(horses, 50);
        final Side pay = HireNativesMission.getPay(this.aiMain, this.dutch, this.camp);
        assertNotNull(pay);
        assertTrue(pay.get(cigars) > 0);
        assertTrue(pay.get(horses) <= 50);
        assertEquals(0, pay.get(tools));
        assertEquals(0, pay.get(muskets));
    }

    /** Who is idle leaves at once, before the pay goes to something else. */
    public void testLeavesAtOnce() {
        start();
        enemy();
        final Unit idle = new ServerUnit(this.game, this.colony.getTile(),
            this.dutch, spec().getUnitType("model.unit.freeColonist"));
        final AIUnit aiu = hire();
        assertNotNull(aiu);
        assertSame(idle, aiu.getUnit());
        assertNotSame("On his way", this.colony.getTile(), idle.getTile());
        assertEquals("Nobody left his work", 4, this.colony.getUnitCount());
    }

    /** The pay is set apart: it can not be spent on something else. */
    public void testPayIsSetApart() {
        start();
        enemy();
        this.dutch.setGold(700);
        final AIUnit aiu = hire();
        assertNotNull(aiu);
        assertEquals(100, this.dutch.getGold());
        assertEquals(0, ai().getSavings());
        this.dutch.setGold(0);
        for (int i = 0; i < 20 && warrior() == null; i++) {
            turn();
            aiu.doMission(new LogBuilder(0));
        }
        assertNotNull(warrior());
        assertEquals("Paid once", 0, this.dutch.getGold());
    }

    /** Nobody hired: he comes home, and the pay is there again. */
    public void testNobodyToSpare() {
        start();
        enemy();
        final GoodsType type = spec().getGoodsType("model.goods.tradeGoods");
        this.colony.addGoods(type, 40);
        this.dutch.setGold(700);
        while (NativeHire.hasSpare(this.camp)) this.camp.getFirstUnit().dispose();
        final int people = this.camp.getUnitCount();
        final AIUnit aiu = hire();
        assertNotNull("That only shows when they are asked", aiu);
        assertTrue(this.dutch.getGold() < 700);
        assertTrue(this.colony.getGoodsCount(type) < 40);
        for (int i = 0; i < 30 && aiu.hasMission(HireNativesMission.class); i++) {
            turn();
            aiu.doMission(new LogBuilder(0));
        }
        assertFalse("Back to work", aiu.hasMission(HireNativesMission.class));
        assertSame(this.colony.getTile(), aiu.getUnit().getTile());
        assertNull(warrior());
        assertEquals(people, this.camp.getUnitCount());
        assertEquals(700, this.dutch.getGold());
        assertEquals(40, this.colony.getGoodsCount(type));
    }

    /** With nobody to spare here, he goes on to the next friends. */
    public void testNextVillage() {
        start();
        enemy();
        Tile site = null;
        for (Tile t : this.colony.getTile().getSurroundingTiles(5, 5)) {
            if (t.isLand() && !t.isOccupied()
                && t.getDistanceTo(this.camp.getTile()) >= 4) site = t;
        }
        assertNotNull(site);
        final IndianSettlement next = new FreeColTestCase.IndianSettlementBuilder(
                this.game).player(this.tupi)
            .settlementTile(site)
            .initialBravesInCamp(5).build();
        this.aiMain.findNewObjects(true);
        next.setContacted(this.dutch);
        next.setAlarm(this.dutch, new Tension(0));
        next.getTile().seeTile(this.dutch);
        final int far = next.getTile().getDistanceTo(this.colony.getTile());
        assertTrue("" + far, far >= distance() && far <= NativeHire.RANGE);
        while (NativeHire.hasSpare(this.camp)) this.camp.getFirstUnit().dispose();
        this.dutch.setGold(700);
        final AIUnit aiu = hire();
        assertNotNull(aiu);
        for (int i = 0; i < 30 && warrior() == null; i++) {
            turn();
            aiu.doMission(new LogBuilder(0));
        }
        assertNotNull(warrior());
        assertEquals(4, next.getUnitCount());
        assertEquals(100, this.dutch.getGold());
    }

    /** The pay is not lost with the messenger, nor in a saved game. */
    public void testPayComesBack() throws Exception {
        start();
        enemy();
        this.dutch.setGold(700);
        AIUnit aiu = hire();
        assertNotNull(aiu);
        assertEquals(100, this.dutch.getGold());
        final HireNativesMission mission
            = aiu.getMission(HireNativesMission.class);
        final String xml = mission.serialize();
        assertTrue(xml, xml.contains("pay=\"600") && xml.contains(this.dutch.getId()));
        try (FreeColXMLReader xr = new FreeColXMLReader(
                 new java.io.StringReader(xml))) {
            xr.nextTag();
            final HireNativesMission read
                = new HireNativesMission(this.aiMain, aiu, xr);
            assertEquals(xml, read.serialize());
        }
        assertEquals("The first mission is replaced", 700, this.dutch.getGold());
        this.dutch.setGold(100);
        aiu.getUnit().dispose();
        this.aiMain.findNewObjects(true);
        if (!aiu.isDisposed()) aiu.dispose();
        assertEquals(700, this.dutch.getGold());
    }

    /** In need they save for it, and no longer than that. */
    public void testSavings() {
        start();
        this.dutch.setGold(599);
        assertNull(hire());
        assertEquals("No need", 0, ai().getSavings());
        final Unit enemy = enemy();
        assertNull(hire());
        assertEquals(600, ai().getSavings());
        enemy.dispose();
        assertNull(hire());
        assertEquals("The danger is over", 0, ai().getSavings());
    }

    /** A colony too far away can not pay. */
    public void testSupplier() {
        start();
        assertSame(this.colony, NativeHire.getSupplier(this.camp, this.dutch));
        assertNull(NativeHire.getSupplier(this.camp, this.french));
    }

    public void testOnlyFriends() {
        start();
        enemy();
        this.camp.setAlarm(this.dutch,
            new Tension(Tension.Level.DISPLEASED.getLimit()));
        assertNull(hire());
        this.camp.setAlarm(this.dutch,
            new Tension(Tension.Level.CONTENT.getLimit()));
        assertNotNull(hire());
    }

    /** Only who they know: not a village never seen. */
    public void testUnknownVillage() {
        start();
        enemy();
        this.camp.getTile().setExplored(this.dutch, false);
        assertNull(hire());
    }

    public void testHired() {
        start();
        enemy();
        final AIUnit aiu = hire();
        final Unit messenger = aiu.getUnit();
        final int people = this.camp.getUnitCount();
        for (int i = 0; i < 20 && warrior() == null; i++) {
            assertEquals("Set apart", 4400, this.dutch.getGold());
            aiu.doMission(new LogBuilder(0));
            if (warrior() == null) turn();
        }
        final Unit warrior = warrior();
        assertNotNull(warrior);
        assertTrue(warrior.isArmed());
        assertEquals("The same price as for everybody", 4400, this.dutch.getGold());
        assertEquals(people - 1, this.camp.getUnitCount());
        final AIUnit guard = this.aiMain.getAIUnit(warrior);
        assertTrue(guard.getMission() instanceof DefendSettlementMission);
        assertSame(this.colony, guard.getMission().getTarget());
        assertFalse("He came to fight", guard.isAvailableForWork(this.colony));

        // Both go to the colony, and the messenger back to work
        for (int i = 0; i < 20; i++) {
            turn();
            if (guard.hasMission()) guard.doMission(new LogBuilder(0));
            if (aiu.hasMission()) aiu.doMission(new LogBuilder(0));
        }
        assertSame(this.colony.getTile(), warrior.getTile());
        assertSame(this.colony.getTile(), messenger.getTile());
        assertFalse(aiu.hasMission(HireNativesMission.class));
        assertEquals(4400, this.dutch.getGold());
    }

    public void testOnceInTenTurns() {
        start();
        enemy();
        assertNotNull(hire());
        hirer().changeMission(null);
        for (int i = 0; i < 9; i++) {
            turn();
            assertNull("" + i, hire());
        }
        turn();
        assertNotNull(hire());
    }

    /** When they are not friends any more he just goes home. */
    public void testTurnedAway() {
        start();
        enemy();
        final AIUnit aiu = hire();
        this.camp.setAlarm(this.dutch,
            new Tension(Tension.Level.HATEFUL.getLimit()));
        for (int i = 0; i < 20; i++) {
            if (aiu.hasMission(HireNativesMission.class)) {
                aiu.doMission(new LogBuilder(0));
            }
            turn();
        }
        assertNull(warrior());
        assertEquals(5000, this.dutch.getGold());
        assertFalse(aiu.hasMission(HireNativesMission.class));
        assertSame(this.colony.getTile(), aiu.getUnit().getTile());
    }

    public void testSaved() throws Exception {
        start();
        enemy();
        final String id = hire().getUnit().getId(), target = this.camp.getId(),
            home = this.colony.getId();
        final int turn = this.game.getTurn().getNumber();
        final File file = File.createTempFile("hire", ".fsg");
        try {
            ServerTestHelper.getServer().saveGame(file, null, null);
            ServerTestHelper.stopServerGame();
            final FreeColServer server
                = ServerTestHelper.startServer(false, true);
            this.game = server.loadGame(new FreeColSavegameFile(file));
            this.aiMain = server.getAIMain();
        } finally {
            file.delete();
        }
        final Mission m = this.aiMain.getAIUnit(this.game
            .getFreeColGameObject(id, Unit.class)).getMission();
        assertTrue(m instanceof HireNativesMission);
        assertEquals(target, m.getTarget().getId());
        assertTrue(m.isValid());
        assertEquals(turn, this.aiMain.getAIColony(this.game
            .getFreeColGameObject(home, Colony.class)).getHireTurn());
        final Tile tile = m.getUnit().getTile();
        assertNotNull(tile);
    }
}
