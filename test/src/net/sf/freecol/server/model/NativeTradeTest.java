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

package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Answer;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.NativeOrderMessage.Demand;
import net.sf.freecol.common.networking.NativeOrderMessage.Order;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** A native nation played by a person, on the road (alpha 11). */
public class NativeTradeTest extends FreeColTestCase {

    private static final GoodsType FURS = spec().getGoodsType("model.goods.furs"),
        MUSKETS = spec().getGoodsType("model.goods.muskets"),
        TOOLS = spec().getGoodsType("model.goods.tools"),
        COTTON = spec().getGoodsType("model.goods.cotton");

    private ServerGame game;
    private ServerPlayer dutch, tupi, sioux;
    private IndianSettlement home, other;
    private Colony colony;
    private Unit man;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.mixedForest"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.sioux = getServerPlayer(this.game, "model.nation.sioux");
        for (ServerPlayer p : new ServerPlayer[] { this.dutch, this.sioux }) {
            p.setAI(true);
        }
        this.tupi.setAI(false);
        this.home = village(this.tupi, 5, 8);
        this.other = village(this.sioux, 5, 3);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .player(this.dutch).colonyTile(tile(11, 8)).initialColonists(3).build();
        for (ServerPlayer p : new ServerPlayer[] { this.dutch, this.sioux }) {
            ServerPlayer.makeContact(this.tupi, p);
            this.tupi.setStance(p, Stance.PEACE);
            p.setStance(this.tupi, Stance.PEACE);
        }
        this.home.setContacted(this.dutch);
        this.home.setContacted(this.sioux);
        this.other.setContacted(this.tupi);
        this.game.setCurrentPlayer(this.tupi);
        this.man = this.home.getUnitList().get(0);
        this.man.setLocation(tile(10, 8));
        assertTrue(this.man.getTile().isAdjacent(this.colony.getTile()));
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(Player owner, int x, int y) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(tile(x, y))
            .initialBravesInCamp(6).build();
        ret.setName(owner.getNation().getSuffix());
        for (Unit u : ret.getUnitList()) u.changeHomeIndianSettlement(ret);
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        return ret;
    }

    private Tile tile(int x, int y) { return this.game.getMap().getTile(x, y); }

    private static Side side(GoodsType type, int n) {
        final Side ret = new Side();
        ret.set(type, n);
        return ret;
    }

    private TradeTalkSession session(Unit unit, net.sf.freecol.common.model.Settlement s) {
        final TradeTalkSession ret = new TradeTalkSession(unit, s,
            TradeTalkSession.findTalker(unit.getOwner(), s.getOwner()),
            new Random(1), 60);
        ret.register();
        return ret;
    }

    private Unit wagon(Player owner, Tile tile) {
        return new ServerUnit(this.game, tile, owner,
                              spec().getUnitType("model.unit.wagonTrain"));
    }


    /** Who has the word? */
    public void testTalker() {
        assertSame(this.tupi, TradeTalkSession.findTalker(this.tupi, this.dutch));
        assertSame(this.tupi, TradeTalkSession.findTalker(this.dutch, this.tupi));
        assertSame(this.tupi, TradeTalkSession.findTalker(this.sioux, this.tupi));
        this.dutch.setAI(false); // Two people: the visitor
        assertSame(this.tupi, TradeTalkSession.findTalker(this.tupi, this.dutch));
        assertSame(this.dutch, TradeTalkSession.findTalker(this.dutch, this.tupi));
        this.tupi.setAI(true); // As before
        assertSame(this.dutch, TradeTalkSession.findTalker(this.tupi, this.dutch));
        assertSame(this.dutch, TradeTalkSession.findTalker(this.dutch, this.tupi));
        this.dutch.setAI(true);
        assertSame(this.dutch, TradeTalkSession.findTalker(this.tupi, this.dutch));
        assertSame(this.dutch, TradeTalkSession.findTalker(this.dutch, this.tupi));
    }

    /** We bring furs to a colony, haggle, and come back with muskets. */
    public void testSellToColony() {
        this.man.addGoods(FURS, 80);
        this.colony.addGoods(MUSKETS, 80);
        this.dutch.getTension(this.tupi).setValue(300);
        final TradeTalkSession session = session(this.man, this.colony);
        final TradeTalk talk = session.welcome();
        assertEquals(Answer.WELCOME, talk.getAnswer());
        assertSame(this.tupi, talk.getTalker());
        assertFalse(talk.isVisit());
        assertTrue(talk.getWanted().contains(FURS));
        assertEquals(80, talk.getOurStock().get(FURS));
        assertEquals("They keep some", 55, talk.getTheirStock().get(MUSKETS));

        final TradeTalk price = session.ask(side(FURS, 80), new Side());
        assertEquals(Answer.PRICE, price.getAnswer());
        final int first = price.getTheirs().get(MUSKETS);
        assertTrue("" + price, first > 0 && first < 55);
        final TradeTalk counter = session.offer(price.getOurs(),
            side(MUSKETS, first + Math.max(1, first / 8)), new ChangeSet());
        final Side paid = counter.getOurs(), got = counter.getTheirs();
        assertTrue("" + counter, got.get(MUSKETS) >= first);
        if (counter.getAnswer() != Answer.AGREED) {
            assertEquals(Answer.COUNTER, counter.getAnswer());
            assertEquals(Answer.AGREED,
                session.offer(paid, got, new ChangeSet()).getAnswer());
        }
        assertEquals(got.get(MUSKETS), this.man.getGoodsCount(MUSKETS));
        assertEquals(80 - paid.get(FURS), this.man.getGoodsCount(FURS));
        assertEquals(paid.get(FURS), this.colony.getGoodsCount(FURS));
        assertEquals(80 - got.get(MUSKETS), this.colony.getGoodsCount(MUSKETS));
        assertTrue("Friends", this.dutch.getTension(this.tupi).getValue() < 300);
    }

    /** What they pay lies between the prices here and those in Europe. */
    public void testColonyPrices() {
        final EuropeanPrices prices = new EuropeanPrices(this.dutch, this.tupi,
            this.home, this.colony);
        final NativePrices usual = NativePrices.usual(this.home, this.dutch);
        final int europe = this.dutch.getMarket().getSalePrice(FURS, 50);
        final double here = usual.getCost(FURS, 50), worth = prices.getWorth(FURS, 50);
        assertTrue(worth >= Math.min(europe, here) && worth <= Math.max(europe, here));
        assertTrue(prices.getCost(MUSKETS, 25) > 0.0);
        // Nothing goes for nothing, even if our people do not care for it
        for (GoodsType gt : spec().getStorableGoodsTypeList()) {
            assertTrue(gt.getId(), prices.getCost(gt, 20) >= 1.0);
        }
        // No room, no use
        this.colony.addGoods(FURS, this.colony.getWarehouseCapacity());
        assertEquals(0.0, prices.getWorth(FURS, 50));
        // In war nobody trades
        assertTrue(prices.isOpen());
        this.dutch.setStance(this.tupi, Stance.WAR);
        this.tupi.setStance(this.dutch, Stance.WAR);
        assertFalse(prices.isOpen());
        assertEquals(Answer.HOSTILE, session(this.man, this.colony).welcome().getAnswer());
    }

    /** A gift makes them think better of us. */
    public void testGift() {
        this.man.addGoods(FURS, 50);
        this.dutch.getTension(this.tupi).setValue(400);
        final TradeTalkSession session = session(this.man, this.colony);
        session.welcome();
        assertEquals(Answer.THANKS,
            session.gift(side(FURS, 50), new ChangeSet()).getAnswer());
        assertEquals(50, this.colony.getGoodsCount(FURS));
        assertFalse(this.man.hasGoodsCargo());
        final int value = this.dutch.getTension(this.tupi).getValue();
        assertTrue("" + value, value < 400 && value >= 250);
    }

    /** Another native nation is a partner as good as any. */
    public void testTradeWithTribe() {
        this.man.setLocation(tile(5, 4));
        assertTrue(this.man.getTile().isAdjacent(this.other.getTile()));
        this.man.addGoods(TOOLS, 60);
        this.other.addGoods(FURS, 200);
        this.other.updateWantedGoods();
        this.other.setAlarm(this.tupi, new Tension(0));
        final TradeTalkSession session = session(this.man, this.other);
        TradeTalk talk = session.welcome();
        assertEquals(Answer.WELCOME, talk.getAnswer());
        assertSame(this.sioux, talk.getAnswerer());
        talk = session.ask(side(TOOLS, 60), new Side());
        assertEquals("" + talk, Answer.PRICE, talk.getAnswer());
        final int furs = talk.getTheirs().get(FURS);
        assertTrue("" + talk, furs > 0);
        assertEquals(Answer.AGREED, session.offer(talk.getOurs(),
                talk.getTheirs(), new ChangeSet()).getAnswer());
        assertEquals(furs, this.man.getGoodsCount(FURS));
        assertEquals(200 - furs, this.other.getGoodsCount(FURS));
    }

    /** A European trader comes to our village and says what he wants. */
    public void testTraderVisits() {
        final Unit wagon = wagon(this.dutch, tile(6, 8));
        wagon.addGoods(TOOLS, 60);
        this.home.addGoods(FURS, 200);
        this.home.addGoods(COTTON, 150);
        this.home.updateWantedGoods();
        final TradeTalkSession session = session(wagon, this.home);
        final TradeTalk talk = session.propose();
        assertNotNull(talk);
        assertEquals(Answer.VISIT, talk.getAnswer());
        assertTrue(talk.isVisit());
        assertSame(this.tupi, talk.getTalker());
        assertTrue("" + talk, talk.getTheirs().get(TOOLS) > 40);
        assertFalse(talk.getOurs().isEmpty());
        final int asked = talk.getOurs().get(FURS) + talk.getOurs().get(COTTON);
        assertTrue("" + talk, asked > 0);
        // We offer less, and he comes down
        final Side less = new Side();
        for (var ag : talk.getOurs().getGoods()) {
            less.set(ag.getType(), ag.getAmount() * 4 / 5);
        }
        less.setGold(talk.getOurs().getGold() * 4 / 5);
        TradeTalk counter = session.offer(less, talk.getTheirs(), new ChangeSet());
        assertTrue("" + counter, counter.getAnswer() == Answer.COUNTER
            || counter.getAnswer() == Answer.AGREED);
        if (counter.getAnswer() == Answer.COUNTER) {
            assertTrue(counter.getOurs().get(FURS) + counter.getOurs().get(COTTON) < asked);
            counter = session.offer(counter.getOurs(), counter.getTheirs(),
                                    new ChangeSet());
            assertEquals(Answer.AGREED, counter.getAnswer());
        }
        final int sold = counter.getTheirs().get(TOOLS);
        assertTrue("" + sold, sold > 40);
        assertEquals(sold, this.home.getGoodsCount(TOOLS));
        assertEquals(60 - sold, wagon.getGoodsCount(TOOLS));
        assertTrue(wagon.hasGoodsCargo());
    }

    /** Without anything to give for it he does not ask. */
    public void testTraderVisitsPoor() {
        final Unit wagon = wagon(this.dutch, tile(6, 8));
        assertNull("Nothing aboard", session(wagon, this.home).propose());
        final Unit w2 = wagon(this.dutch, tile(6, 7));
        w2.addGoods(TOOLS, 60);
        this.tupi.setGold(0);
        assertNull("Nothing for it", session(w2, this.home).propose());
    }

    /** The people of the village can see to it themselves. */
    public void testByVillage() {
        final Unit wagon = wagon(this.dutch, tile(6, 8));
        wagon.addGoods(TOOLS, 60);
        this.home.addGoods(FURS, 200);
        this.home.updateWantedGoods();
        this.home.setAlarm(this.dutch, new Tension(0));
        final TradeTalkSession session = session(wagon, this.home);
        assertNotNull(session.propose());
        NativePlay.csTradeByVillage(session, new Random(1), 60, new ChangeSet());
        assertTrue(session.isComplete());
        final TradeTalkSession next = net.sf.freecol.server.model.Session
            .lookup(TradeTalkSession.class, wagon, this.home);
        assertNotNull(next);
        assertNotSame(session, next);
        assertSame(this.dutch, next.getTalker());
        assertFalse(TradeTalkSession.isTalking(this.tupi));
        assertEquals(Answer.PRICE,
            next.ask(side(TOOLS, 60), new Side()).getAnswer());

        // The trader of another nation: they do it if they can spare it
        final Unit brave = this.other.getUnitList().get(0);
        brave.setLocation(tile(5, 7));
        brave.addGoods(COTTON, 40);
        final TradeTalkSession third = session(brave, this.home);
        assertNotNull(third.visit(side(FURS, 30), side(COTTON, 40)));
        NativePlay.csTradeByVillage(third, new Random(1), 60, new ChangeSet());
        assertTrue(third.isComplete());
        assertEquals(170, this.home.getGoodsCount(FURS));
        assertEquals(40, this.home.getGoodsCount(COTTON));
        assertEquals(30, brave.getGoodsCount(FURS));
    }

    /** Two people bid until they agree. */
    public void testShared() {
        this.dutch.setAI(false);
        this.man.addGoods(FURS, 50);
        this.colony.addGoods(MUSKETS, 80);
        final TradeTalkSession session = session(this.man, this.colony);
        assertTrue(session.isShared());
        assertEquals(Answer.WELCOME, session.welcome().getAnswer());
        assertFalse(TradeTalkSession.isTalking(this.dutch));
        final ChangeSet cs = new ChangeSet();
        TradeTalk t = session.bid(this.tupi, side(FURS, 50), side(MUSKETS, 60), 60, cs);
        assertEquals(Answer.WAITING, t.getAnswer());
        assertTrue(TradeTalkSession.isTalking(this.dutch));
        // The first can not agree to his own offer
        assertEquals(Answer.WAITING, session.bid(this.tupi, side(FURS, 50),
                side(MUSKETS, 60), 60, cs).getAnswer());
        assertEquals(50, this.man.getGoodsCount(FURS));
        t = session.bid(this.dutch, side(MUSKETS, 40), side(FURS, 50), 60, cs);
        assertEquals(Answer.WAITING, t.getAnswer());
        assertSame(this.dutch, t.getTalker());
        assertEquals(40, t.getOurs().get(MUSKETS));
        assertTrue(t.isVisit());
        assertNull("More than there is", session.bid(this.tupi, side(FURS, 90),
                side(MUSKETS, 40), 60, cs));
        t = session.bid(this.tupi, side(FURS, 50), side(MUSKETS, 40), 60, cs);
        assertEquals(Answer.AGREED, t.getAnswer());
        assertEquals(0, this.man.getGoodsCount(FURS));
        assertEquals(40, this.man.getGoodsCount(MUSKETS));
        assertEquals(50, this.colony.getGoodsCount(FURS));
        assertEquals(40, this.colony.getGoodsCount(MUSKETS));
        session.complete(cs);
        assertFalse(TradeTalkSession.isTalking(this.dutch));
    }

    /** What to ask of a colony, and how often they give in. */
    public void testDemand() {
        assertNull(NativePlay.getDemand(this.colony, Demand.ARMS));
        this.colony.addGoods(MUSKETS, 90);
        this.colony.addGoods(FURS, 60);
        this.colony.addGoods(COTTON, 60);
        assertSame(MUSKETS, NativePlay.getDemand(this.colony, Demand.ARMS).getType());
        final GoodsType most = NativePlay.getDemand(this.colony, Demand.GOODS).getType();
        assertTrue(most == FURS || most == COTTON);
        for (Demand d : Demand.values()) {
            if (d == Demand.GOLD) continue;
            final var ag = NativePlay.getDemand(this.colony, d);
            if (ag == null) continue;
            assertTrue(ag.getAmount() > 0
                && ag.getAmount() <= this.colony.getGoodsCount(ag.getType()));
        }
        this.dutch.setGold(0);
        assertEquals(0, NativePlay.getGoldDemand(this.colony));
        this.dutch.setGold(1000);
        assertEquals(50, NativePlay.getGoldDemand(this.colony));

        int last = 101;
        for (int i = 0; i < 5; i++) {
            final int soft = NativePlay.getGiveInChance(this.dutch, this.tupi, true);
            assertTrue(soft < last);
            assertTrue(NativePlay.getGiveInChance(this.dutch, this.tupi, false) < soft);
            last = soft;
            NativePlay.csDemandAnswer(this.tupi, this.colony, MUSKETS, 10,
                                      "refused", new ChangeSet());
        }
        final int value = this.dutch.getTension(this.tupi).getValue();
        assertEquals(500, value);
        NativePlay.csTurn(this.tupi, new java.util.Random(1), new ChangeSet());
        assertTrue(this.dutch.getTension(this.tupi).getValue() < value);
        this.tupi.setAI(true); // Only for who is played
        NativePlay.csDemandAnswer(this.tupi, this.colony, MUSKETS, 10,
                                  "refused", new ChangeSet());
        assertTrue(this.dutch.getTension(this.tupi).getValue() < value);
    }

    /** Another nation pays, unless it is angry. */
    public void testTribute() {
        assertNull(NativePlay.getTribute(this.other, this.tupi, Demand.GOODS));
        this.other.addGoods(FURS, 90);
        this.sioux.getTension(this.tupi).setValue(0);
        assertEquals(30, NativePlay.getTribute(this.other, this.tupi,
                Demand.GOODS).getAmount());
        assertNull(NativePlay.getTribute(this.other, this.tupi, Demand.ARMS));
        this.sioux.getTension(this.tupi).setValue(Tension.TENSION_MAX);
        assertNull(NativePlay.getTribute(this.other, this.tupi, Demand.GOODS));
    }

    /** Where can somebody without a weapon go? */
    public void testMoveTypes() {
        assertEquals(Unit.MoveType.ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS,
                     this.man.getMoveType(this.colony.getTile()));
        this.man.setLocation(tile(5, 4));
        assertEquals(Unit.MoveType.ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS,
                     this.man.getMoveType(this.other.getTile()));
        this.tupi.setAI(true);
        assertEquals("As before for the computer",
                     Unit.MoveType.MOVE_NO_ACCESS_SETTLEMENT,
                     this.man.getMoveType(this.other.getTile()));
    }
}
