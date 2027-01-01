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

import java.io.StringReader;
import java.util.Random;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Action;
import net.sf.freecol.common.model.TradeTalk.Answer;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.TradeTalkMessage;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Haggling with natives, who pay with what they have. */
public class TradeTalkTest extends FreeColTestCase {

    private final GoodsType furs = spec().getGoodsType("model.goods.furs"),
        muskets = spec().getGoodsType("model.goods.muskets"),
        tobacco = spec().getGoodsType("model.goods.tobacco");

    private Game game;
    private ServerPlayer dutch, tupi;
    private IndianSettlement camp;
    private Unit wagon;

    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    /** A wagon with muskets next to a Tupi village with furs. */
    private void start() {
        this.game = ServerTestHelper.startServerGame(getTestMap(true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.camp = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.tupi).settlementTile(this.game.getMap().getTile(5, 8))
            .initialBravesInCamp(6).build();
        for (Unit u : this.camp.getUnitList()) u.setHomeIndianSettlement(this.camp);
        ServerPlayer.makeContact(this.dutch, this.tupi);
        this.camp.addGoods(this.furs, 150);
        this.wagon = new ServerUnit(this.game,
            this.camp.getTile().getSafestSurroundingLandTiles(this.dutch).get(0),
            this.dutch, spec().getUnitType("model.unit.wagonTrain"));
        this.wagon.addGoods(this.muskets, 50);
        this.dutch.setGold(500);
    }

    private TradeTalkSession session(Unit unit) {
        final TradeTalkSession ret = new TradeTalkSession(unit, this.camp,
            this.dutch, new Random(1), 1000);
        ret.register();
        return ret;
    }

    private static Side side(GoodsType type, int amount) {
        final Side ret = new Side();
        ret.set(type, amount);
        return ret;
    }

    public void testSides() {
        final Side s = side(furs, 30);
        s.setGold(12);
        s.add(muskets, 5);
        final Side read = Side.read(spec(), s.write());
        assertTrue(read.isSame(s));
        assertEquals(12, read.getGold());
        s.set(muskets, 0);
        assertEquals(1, s.getGoods().size());
        assertTrue(s.isWithin(read));
        assertFalse(read.isWithin(s));
        assertTrue(Side.read(spec(), "x;y").isEmpty());
        assertTrue(Side.read(spec(), "0;model.goods.nothing:5").isEmpty());
    }

    public void testHaggle() {
        start();
        final TradeTalkSession session = session(wagon);
        try {
            assertEquals(Answer.WELCOME, session.welcome().getAnswer());
            final double first = session.getPrice();
            // What do they give, free of charge
            final TradeTalk asked = session.ask(side(muskets, 8), new Side());
            assertEquals(Answer.PRICE, asked.getAnswer());
            final int offered = asked.getTheirs().get(furs);
            assertTrue(offered > 0);
            assertEquals(3, asked.getPatience());

            // A little more: a counter-offer in between
            final ChangeSet cs = new ChangeSet();
            final int more = offered * 3 / 2;
            final TradeTalk counter = session.offer(asked.getOurs(),
                                                    side(furs, more), cs);
            assertEquals(Answer.COUNTER, counter.getAnswer());
            assertEquals(2, counter.getPatience());
            assertTrue(session.getPrice() < first);
            assertTrue(counter.getTheirs().get(furs) < more
                || counter.getOurs().get(muskets) > 8);
            assertEquals(150, camp.getGoodsCount(furs));

            // Agreed: the goods change hands
            final int paid = counter.getOurs().get(muskets),
                got = counter.getTheirs().get(furs);
            assertEquals(Answer.AGREED, session.offer(counter.getOurs(),
                    counter.getTheirs(), cs).getAnswer());
            assertEquals(got, wagon.getGoodsCount(furs));
            assertEquals(50 - paid, wagon.getGoodsCount(muskets));
            assertEquals(paid, camp.getGoodsCount(muskets));
            assertEquals(500, dutch.getGold());
        } finally {
            session.complete(new ChangeSet());
        }
    }

    public void testInsultAndLastOffer() {
        start();
        final TradeTalkSession session = session(wagon);
        try {
            session.welcome();
            final ChangeSet cs = new ChangeSet();
            final double first = session.getPrice();
            TradeTalk talk = session.offer(side(muskets, 1), side(furs, 100), cs);
            assertEquals("Twice for an insult", 1, talk.getPatience());
            assertEquals("And they do not give in", first, session.getPrice(), 0.001);
            talk = session.offer(side(muskets, 1), side(furs, 100), cs);
            assertEquals(Answer.LAST, talk.getAnswer());
            assertEquals(0, talk.getPatience());
            assertEquals(Answer.OVER, session.offer(side(muskets, 1),
                    side(furs, 100), cs).getAnswer());
            assertEquals(50, wagon.getGoodsCount(muskets));
        } finally {
            session.complete(new ChangeSet());
        }
    }

    /** However long we haggle, there is a lowest price. */
    public void testLowestPrice() {
        start();
        for (int seed = 0; seed < 20; seed++) {
            final TradeTalkSession session = new TradeTalkSession(wagon, camp,
                dutch, new Random(seed), 1000);
            session.register();
            session.welcome();
            double price = session.getPrice();
            for (int i = 0; i < 5; i++) {
                final TradeTalk t = session.offer(side(muskets, 5),
                    side(furs, 80), new ChangeSet());
                if (t.getAnswer() == Answer.OVER) break;
                assertTrue(session.getPrice() <= price);
                price = session.getPrice();
            }
            assertTrue(price >= 80.0);
            session.complete(new ChangeSet());
        }
    }

    public void testTheyPayWithWhatTheyHave() {
        start();
        assertEquals(0, tupi.getGold());
        final NativePrices prices = new NativePrices(camp, dutch, wagon);
        assertEquals(0, prices.getStock(wagon).getGold());
        final TradeTalkSession session = session(wagon);
        try {
            session.welcome();
            final Side gold = new Side();
            gold.setGold(10);
            assertNull("They have no gold",
                session.offer(side(muskets, 20), gold, new ChangeSet()));
            assertNull("Nor do we have more than this",
                session.offer(side(muskets, 60), side(furs, 10), new ChangeSet()));
            // But gold is welcome, and then they do have it
            final Side ask = side(furs, 20);
            final Side ours = new Side();
            ours.setGold(1);
            final TradeTalk talk = session.ask(ours, ask);
            assertEquals(Answer.PRICE, talk.getAnswer());
            final int price = talk.getOurs().getGold();
            assertTrue(price > 0);
            session.offer(talk.getOurs(), talk.getTheirs(), new ChangeSet());
            assertEquals(500 - price, dutch.getGold());
            assertEquals(price, tupi.getGold());
            assertEquals(price, prices.getStock(wagon).getGold());
        } finally {
            session.complete(new ChangeSet());
        }
    }

    /** Nobody buys gold with gold, or furs with furs (2026-12-28). */
    public void testNotTheSameOnBothSides() {
        start();
        tupi.setGold(400);
        for (int seed = 0; seed < 8; seed++) {
            final TradeTalkSession session = new TradeTalkSession(wagon, camp,
                dutch, new Random(seed), 1000);
            session.register();
            session.welcome();
            final Side little = new Side(), much = new Side();
            little.setGold(300);
            much.setGold(301);
            for (int i = 0; i < 4; i++) {
                if (session.offer(little, much, new ChangeSet()).getAnswer().isEnd()) break;
            }
            session.complete(new ChangeSet());
            assertEquals("Gold for gold", 500, dutch.getGold());
        }
        wagon.addGoods(furs, 20);
        final TradeTalkSession session = session(wagon);
        try {
            session.welcome();
            final TradeTalk given = session.ask(side(furs, 20), new Side());
            assertEquals("Furs for furs", 0, given.getTheirs().get(furs));
            final Side gold = new Side();
            gold.setGold(50);
            assertEquals("Gold for gold", 0,
                session.ask(new Side(), gold).getOurs().getGold());
            assertEquals(Answer.USELESS, session.offer(side(furs, 20),
                    side(furs, 20), new ChangeSet()).getAnswer());
        } finally {
            session.complete(new ChangeSet());
        }
    }

    public void testRoomAndGift() {
        start();
        wagon.addGoods(tobacco, 100); // Full now
        final TradeTalkSession session = session(wagon);
        try {
            session.welcome();
            assertEquals(Answer.NO_ROOM, session.offer(side(muskets, 40),
                    side(furs, 10), new ChangeSet()).getAnswer());
            camp.setAlarm(dutch, new Tension(500));
            final TradeTalk talk = session.gift(side(muskets, 50), new ChangeSet());
            assertEquals(Answer.THANKS, talk.getAnswer());
            assertEquals(0, wagon.getGoodsCount(muskets));
            assertTrue(camp.getAlarm(dutch).getValue() < 500);
        } finally {
            session.complete(new ChangeSet());
        }
    }

    /** Through the controller: opening, leaving, and the moves. */
    public void testController() {
        start();
        final InGameController igc = ServerTestHelper.getInGameController();
        final int moves = wagon.getMovesLeft();
        assertTrue(moves > 0);
        igc.tradeTalk(dutch, Action.OPEN, new TradeTalk(wagon, camp, new Side(), new Side()));
        assertEquals(0, wagon.getMovesLeft());
        igc.tradeTalk(dutch, Action.LEAVE, new TradeTalk(wagon, camp, new Side(), new Side()));
        assertEquals("Nothing happened", moves, wagon.getMovesLeft());
        igc.tradeTalk(dutch, Action.OPEN, new TradeTalk(wagon, camp, new Side(), new Side()));
        igc.tradeTalk(dutch, Action.OFFER, new TradeTalk(wagon, camp,
                side(muskets, 1), side(furs, 100)));
        igc.tradeTalk(dutch, Action.LEAVE, new TradeTalk(wagon, camp, new Side(), new Side()));
        assertEquals("No second chance in a turn", 0, wagon.getMovesLeft());

        // Angry natives do not talk without weapons
        camp.setAlarm(dutch, new Tension(Tension.Level.ANGRY.getLimit() - 10));
        NativeMoodTest.waitFor(camp, dutch,
            NativeRelations.Effect.RECEIVE_TRADER, false);
        assertTrue(new NativePrices(camp, dutch, wagon).isOpen());
        wagon.removeGoods(muskets, 50);
        assertFalse(new NativePrices(camp, dutch, wagon).isOpen());
    }

    /** A native trader at a colony, and haggling with him. */
    public void testVisit() {
        start();
        final Colony colony = new FreeColTestUtils().getColonyBuilder()
            .player(dutch).colonyTile(game.getMap().getTile(5, 12))
            .initialColonists(3).build();
        ServerPlayer owner = (ServerPlayer)colony.getOwner();
        assertSame(dutch, owner);
        colony.addGoods(muskets, 60);
        final Unit trader = camp.getFirstUnit();
        trader.setLocation(colony.getTile().getSafestSurroundingLandTiles(tupi).get(0));
        trader.addGoods(tobacco, 60);
        // Ends well even if nobody said anything
        final TradeTalkSession bad = new TradeTalkSession(trader, colony,
            dutch, new Random(1), 1000);
        bad.register();
        assertFalse(bad.complete(new ChangeSet()));
        final TradeTalkSession session = new TradeTalkSession(trader, colony,
            dutch, new Random(1), 1000);
        session.register();
        try {
            assertNull(session.visit(side(muskets, 20), side(furs, 10)));
            final TradeTalk talk = session.visit(side(muskets, 20), side(tobacco, 40));
            assertEquals(Answer.VISIT, talk.getAnswer());
            assertTrue(talk.getWanted().contains(muskets));
            // He came at the end of a turn, and waits for an answer in the next
            Session.completeAll(new ChangeSet());
            assertSame(session, Session.lookup(TradeTalkSession.class, trader, colony));
            final double price = session.getPrice();
            final TradeTalk counter = session.offer(side(muskets, 14),
                side(tobacco, 40), new ChangeSet());
            assertTrue(session.getPrice() < price);
            if (!counter.getAnswer().isEnd()) {
                assertEquals(Answer.COUNTER, counter.getAnswer());
                assertTrue(counter.getOurs().get(muskets) < 20);
                assertEquals(Answer.AGREED, session.offer(counter.getOurs(),
                        counter.getTheirs(), new ChangeSet()).getAnswer());
            }
            assertEquals(40, colony.getGoodsCount(tobacco));
            assertTrue(trader.getGoodsCount(muskets) > 0);
            assertEquals(20, trader.getGoodsCount(tobacco));
        } finally {
            session.complete(new ChangeSet());
        }
        // But not for ever, and then the player hears that it is over
        final TradeTalkSession late = new TradeTalkSession(trader, colony,
            dutch, new Random(1), 1000);
        late.register();
        late.visit(side(muskets, 5), side(tobacco, 10));
        Session.completeAll(new ChangeSet());
        final ChangeSet cs = new ChangeSet();
        Session.completeAll(cs);
        assertNull(Session.lookup(TradeTalkSession.class, trader, colony));
        assertEquals(Answer.OVER, late.getTalk().getAnswer());
        for (ServerPlayer p : new ServerPlayer[] { dutch, tupi }) {
            assertNotNull(p.getName() + " is told", cs.build(p));
        }
    }

    public void testMessage() throws Exception {
        start();
        final TradeTalk talk = new TradeTalk(wagon, camp, side(muskets, 7),
                                             side(furs, 9));
        talk.setAnswer(Answer.NO_ROOM);
        talk.setStocks(side(muskets, 50), side(furs, 100));
        talk.getWanted().add(muskets);
        talk.setPatience(2, 3);
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
            = new net.sf.freecol.common.io.FreeColXMLWriter(sw)) {
            new TradeTalkMessage(talk).toXML(xw);
        }
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            final java.lang.reflect.Method told = TradeTalkMessage.class
                .getDeclaredMethod("getTold", Game.class);
            told.setAccessible(true);
            final TradeTalk read = (TradeTalk)told
                .invoke(new TradeTalkMessage(game, xr), game);
            assertEquals(Answer.NO_ROOM, read.getAnswer());
            assertTrue(read.getOurs().isSame(talk.getOurs()));
            assertTrue(read.getTheirStock().isSame(talk.getTheirStock()));
            assertEquals(muskets, read.getWanted().get(0));
            assertEquals(2, read.getPatience());
            assertEquals(3, read.getMaximumPatience());
            assertSame(wagon, read.getUnit());
        }
    }
}
