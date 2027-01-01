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


package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Natives that are attacked ask others for help. */
public class NativeHelpTest extends FreeColTestCase {

    private static final Random ALWAYS = new Random(1) {
            @Override public int nextInt(int n) { return 0; }
        };

    private Game game;
    private ServerPlayer dutch, french, tupi;
    private final ChangeSet cs = new ChangeSet();


    private void start() {
        this.game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.tupi).initialBravesInCamp(5).build();
        for (Player p : this.game.getLiveEuropeanPlayerList()) p.setAI(true);
        stance(this.tupi, this.french, Stance.WAR);
        stance(this.tupi, this.dutch, Stance.PEACE);
        stance(this.dutch, this.french, Stance.PEACE);
        this.tupi.setGold(1000);
    }

    private static void stance(Player p, Player q, Stance stance) {
        p.setStance(q, stance);
        q.setStance(p, stance);
    }

    private int grudge() {
        final Grudge g = this.tupi.getGrudge(this.dutch);
        return (g == null) ? 0 : g.getValue();
    }

    private boolean ask() {
        NativeHelp.csMaybeAsk(this.tupi, ALWAYS, this.cs);
        return NativeHelp.isPending(this.dutch, this.tupi);
    }

    private void turns(int n) {
        for (int i = 0; i < n; i++) this.game.setTurn(this.game.getTurn().next());
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testComputerPlayerIsAsked() {
        start();
        assertTrue(this.dutch.isAI());
        assertTrue(ask());
        assertEquals(this.game.getTurn().getNumber(), this.tupi.getHelpTurn());
    }

    /** Who does not know the enemy can not fight him. */
    public void testNotWithoutContact() {
        start();
        this.dutch.setStance(this.french, null);
        this.french.setStance(this.dutch, null);
        assertFalse(ask());
        stance(this.dutch, this.french, Stance.ALLIANCE);
        assertFalse("Nor do they ask his ally", ask());
        stance(this.dutch, this.french, Stance.PEACE);
        stance(this.tupi, this.dutch, Stance.WAR);
        assertFalse("nor another enemy", ask());
        stance(this.tupi, this.dutch, Stance.PEACE);
        this.tupi.setTension(this.dutch,
            new Tension(Tension.Level.DISPLEASED.getLimit()));
        assertFalse("nor who they do not like", ask());
        this.tupi.setTension(this.dutch, new Tension(0));
        assertTrue(ask());
    }

    public void testCooldown() {
        start();
        assertTrue(ask());
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, false);
        turns(NativeHelp.COOLDOWN - 1);
        assertFalse(ask());
        turns(1);
        assertTrue(ask());
    }

    public void testChance() {
        start();
        final int price = InciteTradeItem.inciteCost(this.dutch, this.tupi,
                                                     this.french);
        assertTrue("" + price, price > 0);
        assertEquals("A fair price: even odds", 50,
            NativeHelp.getChance(this.dutch, this.tupi, this.french, price));
        assertEquals(25, NativeHelp.getChance(this.dutch, this.tupi,
                this.french, price / 2), 1);
        assertEquals("Never sure", 90, NativeHelp.getChance(this.dutch,
                this.tupi, this.french, 10 * price));
        stance(this.dutch, this.french, Stance.WAR);
        assertEquals("At war already", 90, NativeHelp.getChance(this.dutch,
                this.tupi, this.french, 50));
        stance(this.dutch, this.french, Stance.ALLIANCE);
        assertEquals("Not against an ally", 0, NativeHelp.getChance(
                this.dutch, this.tupi, this.french, 10 * price));
    }

    public void testRefusal() {
        start();
        assertTrue(ask());
        final int gold = this.tupi.getGold();
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, false);
        final int percent = NativeCharacter.of(this.tupi).getAngerPercent();
        assertEquals(percent, grudge()); // Of 100
        assertEquals(NativeDeed.REFUSED_HELP, this.tupi.getGrudge(this.dutch)
                     .getDeeds().get(0).getDeed());
        assertEquals(gold, this.tupi.getGold());
        assertFalse(this.dutch.atWarWith(this.french));
    }

    /** The whole way: the computer player gets the question and answers. */
    public void testAnswer() throws Exception {
        start();
        final AIPlayer ai = ServerTestHelper.getServer().getAIMain()
            .getAIPlayer(this.dutch);
        assertNotNull(ai);
        boolean yes = false, no = false;
        for (int i = 0; i < 60 && !(yes && no); i++) {
            stance(this.dutch, this.french, Stance.PEACE);
            this.tupi.setGold(4000);
            this.tupi.setGrudge(this.dutch, new Grudge());
            this.tupi.setTension(this.dutch, new Tension(0));
            turns(NativeHelp.COOLDOWN);
            assertTrue(ask());
            final int gold = this.dutch.getGold(), theirs = this.tupi.getGold();
            ai.nativeHelpHandler(this.tupi, this.french, gold(200));
            for (int t = 0; t < 200 && NativeHelp.isPending(this.dutch,
                     this.tupi); t++) Thread.sleep(10);
            assertFalse("Answered", NativeHelp.isPending(this.dutch, this.tupi));
            Thread.sleep(20);
            if (this.dutch.atWarWith(this.french)) {
                yes = true;
                assertEquals(200, this.dutch.getGold() - gold);
                assertEquals(200, theirs - this.tupi.getGold());
            } else {
                no = true;
                assertEquals(gold, this.dutch.getGold());
                assertTrue(grudge() > 0);
            }
        }
        assertTrue("Now and then they help", yes);
        assertTrue("and now and then not", no);
    }

    /** The question reaches a computer player along with the other news. */
    public void testDelivery() throws Exception {
        start();
        this.dutch.setCurrentFather(null);
        assertTrue(ask());
        this.cs.addMessage(this.dutch, new ModelMessage(
                ModelMessage.MessageType.DEFAULT, "nativeHelp.refused", this.dutch)
            .addStringTemplate("%nation%", this.tupi.getNationLabel()));
        this.cs.addPartial(ChangeSet.See.only(this.dutch), this.dutch,
                           "gold", String.valueOf(this.dutch.getGold()));
        assertTrue(((ServerGame)this.game).sendTo(this.dutch, this.cs));
        for (int t = 0; t < 200 && NativeHelp.isPending(this.dutch, this.tupi);
             t++) Thread.sleep(10);
        assertFalse("Answered", NativeHelp.isPending(this.dutch, this.tupi));
    }

    private static Side gold(int gold) {
        final Side ret = new Side();
        ret.setGold(gold);
        return ret;
    }

    /** What they have in store: only what a test puts there. */
    private IndianSettlement store(String type, int amount) {
        final IndianSettlement is = this.tupi.getIndianSettlementList().get(0);
        for (GoodsType gt : spec().getGoodsTypeList()) is.removeGoods(gt);
        if (amount > 0) is.addGoods(spec().getGoodsType(type), amount);
        return is;
    }

    private Colony colony() {
        final Colony ret = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(9, 8)).initialColonists(3)
            .player(this.dutch).build();
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        return ret;
    }

    /** Without gold or goods they have nothing to offer. */
    public void testPoor() {
        start();
        colony();
        store(null, 0);
        this.tupi.setGold(60);
        assertFalse("Too poor to ask", ask());
    }

    /** Poor in gold, but rich in furs. */
    public void testGoods() {
        start();
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        final Colony colony = colony();
        final IndianSettlement is = store("model.goods.furs", 200);
        this.tupi.setGold(0);
        final int gold = this.dutch.getGold();
        assertTrue("They offer goods", ask());
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, true);
        assertTrue(this.dutch.atWarWith(this.french));
        final int got = colony.getGoodsCount(furs);
        assertTrue("Furs: " + got, got > 0 && got <= 100);
        assertEquals("From the village", 200 - got, is.getGoodsCount(furs));
        assertEquals("No gold", gold, this.dutch.getGold());
        assertEquals(0, this.tupi.getGold());
    }

    /** Goods first, and they keep what they need. */
    public void testNothingForNothing() {
        start();
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        final Colony colony = colony();
        final IndianSettlement is = store("model.goods.furs", 200);
        this.tupi.setGold(0);
        assertTrue(ask());
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, false);
        assertEquals("Nothing for who refuses", 0, colony.getGoodsCount(furs));
        assertEquals(200, is.getGoodsCount(furs));

        // What is gone when the answer comes can not be given
        turns(NativeHelp.COOLDOWN);
        this.tupi.setGrudge(this.dutch, new Grudge());
        this.tupi.setTension(this.dutch, new Tension(0));
        assertTrue(ask());
        is.removeGoods(furs);
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, true);
        assertEquals(0, colony.getGoodsCount(furs));
        assertEquals(0, is.getGoodsCount(furs));
    }

    /** What does not fit in the warehouse is not offered. */
    public void testFullWarehouse() {
        start();
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        final Colony colony = colony();
        store("model.goods.furs", 200);
        this.tupi.setGold(0);
        colony.addGoods(furs, colony.getWarehouseCapacity());
        assertFalse(ask());
    }

    public void testValue() {
        start();
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        final Side side = gold(30);
        side.set(furs, 50);
        assertEquals(30 + this.dutch.getMarket().getSalePrice(furs, 50),
                     NativeHelp.getValue(this.dutch, side));
    }
}
