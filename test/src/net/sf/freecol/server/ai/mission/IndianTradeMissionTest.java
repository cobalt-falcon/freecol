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

import java.io.StringReader;
import java.io.StringWriter;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.TradeTalkSession;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Natives carry their goods to others to barter: {@link IndianTradeMission}. */
public class IndianTradeMissionTest extends FreeColTestCase {

    private static final GoodsType furs = spec().getGoodsType("model.goods.furs");
    private static final GoodsType muskets = spec().getGoodsType("model.goods.muskets");

    private Game game;
    private AIMain aiMain;
    private IndianSettlement camp;
    private Colony colony;


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void setUpGame() {
        this.game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.plains"), true));
        this.aiMain = ServerTestHelper.getServer().getAIMain();
        final Map map = this.game.getMap();
        this.camp = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .settlementTile(map.getTile(6, 8)).initialBravesInCamp(5).build();
        this.colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(map.getTile(6, 13)).initialColonists(3).build();
        final Player owner = this.colony.getOwner();
        Player.makeContact(owner, this.camp.getOwner());
        this.camp.setContacted(owner);
        this.camp.addGoods(furs, 200);
        this.camp.updateWantedGoods();
        // They must be in the mood for it
        while (!NativeRelations.will(this.camp, owner,
                                     NativeRelations.Effect.BARTER)) {
            this.game.setTurn(this.game.getTurn().next());
        }
    }

    private Unit trader() {
        return this.camp.getUnitList().get(0);
    }

    /** Let the mission run until it is done. */
    private void run(AIUnit aiUnit) throws Exception {
        for (int i = 0; i < 20 && aiUnit.hasMission(IndianTradeMission.class)
                 && aiUnit.getMission().isValid(); i++) {
            this.game.setCurrentPlayer(this.camp.getOwner());
            aiUnit.getUnit().setMovesLeft(aiUnit.getUnit().getInitialMovesLeft());
            final Mission m = aiUnit.getMission();
            if (m.doMission(new LogBuilder(0)) == null) break;
            Thread.sleep(100); // The colony answers in a thread of its own
        }
    }

    public void testBarterWithColony() throws Exception {
        setUpGame();
        assertNull("Nobody has what they want",
                   IndianTradeMission.findTrip(this.camp, trader()));
        this.colony.addGoods(muskets, 90);

        final Unit unit = trader();
        final AIUnit aiUnit = this.aiMain.getAIUnit(unit);
        final IndianTradeMission.Trip trip
            = IndianTradeMission.findTrip(this.camp, unit);
        assertNotNull("They want muskets", trip);
        assertSame(this.colony, trip.getPartner());
        assertSame(furs, trip.getGive().getType());
        assertSame(muskets, trip.getGet().getType());
        final int give = trip.getGive().getAmount(), get = trip.getGet().getAmount();
        assertTrue("One hold", give > 0 && give <= 100);
        assertTrue("The colony keeps enough", get > 0 && 90 - get >= 25);

        final int furs0 = this.camp.getGoodsCount(furs);
        new IndianTradeMission(this.aiMain, aiUnit, trip);
        run(aiUnit);
        assertEquals("The colony has the furs", give, this.colony.getGoodsCount(furs));
        assertEquals(90 - get, this.colony.getGoodsCount(muskets));
        assertEquals("The muskets are brought home", get,
                     this.camp.getGoodsCount(muskets));
        assertEquals(furs0 - give, this.camp.getGoodsCount(furs));
        assertSame(this.camp.getTile(), unit.getTile());
        assertFalse(unit.hasGoodsCargo());
    }

    /** A person talks with one trader at a time, the next one waits. */
    public void testSecondTraderWaits() throws Exception {
        setUpGame();
        this.colony.addGoods(muskets, 90);
        final Player owner = this.colony.getOwner();
        final Unit unit = trader();
        final AIUnit aiUnit = this.aiMain.getAIUnit(unit);
        final IndianTradeMission.Trip trip
            = IndianTradeMission.findTrip(this.camp, unit);
        final TradeTalkSession first = new TradeTalkSession(
            this.camp.getUnitList().get(1), this.colony, owner,
            new java.util.Random(1), 60);
        assertFalse(TradeTalkSession.isTalking(owner));
        first.register();
        assertTrue(TradeTalkSession.isTalking(owner));
        assertFalse(TradeTalkSession.isTalking(this.camp.getOwner()));

        owner.setAI(false);
        new IndianTradeMission(this.aiMain, aiUnit, trip);
        run(aiUnit);
        assertTrue("Still waiting", aiUnit.hasMission(IndianTradeMission.class));
        assertTrue(unit.hasGoodsCargo());
        assertTrue(unit.getTile().isAdjacent(this.colony.getTile()));
        assertEquals(0, this.colony.getGoodsCount(furs));

        first.leave(owner);
        first.complete(new ChangeSet());
        assertFalse(TradeTalkSession.isTalking(owner));
        owner.setAI(true); // The computer answers now
        run(aiUnit);
        assertEquals(trip.getGive().getAmount(), this.colony.getGoodsCount(furs));
    }

    public void testRefused() throws Exception {
        setUpGame();
        this.colony.addGoods(muskets, 90);
        final Unit unit = trader();
        final AIUnit aiUnit = this.aiMain.getAIUnit(unit);
        final int furs0 = this.camp.getGoodsCount(furs);
        new IndianTradeMission(this.aiMain, aiUnit,
                               IndianTradeMission.findTrip(this.camp, unit));
        this.colony.removeGoods(muskets, 60); // Now it needs them itself
        run(aiUnit);
        assertEquals(30, this.colony.getGoodsCount(muskets));
        assertEquals(0, this.colony.getGoodsCount(furs));
        assertEquals("The furs come home again", furs0, this.camp.getGoodsCount(furs));
    }

    public void testBarterBetweenCamps() throws Exception {
        setUpGame();
        final IndianSettlement other = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .settlementTile(this.game.getMap().getTile(6, 4))
            .initialBravesInCamp(3).build();
        other.addGoods(muskets, 100);
        other.updateWantedGoods();
        final AIUnit aiUnit = this.aiMain.getAIUnit(trader());
        final IndianTradeMission.Trip trip
            = IndianTradeMission.findTrip(this.camp, trader());
        assertNotNull(trip);
        assertSame(other, trip.getPartner());
        new IndianTradeMission(this.aiMain, aiUnit, trip);
        run(aiUnit);
        assertEquals(trip.getGet().getAmount(), this.camp.getGoodsCount(muskets));
        assertEquals(trip.getGive().getAmount(), other.getGoodsCount(furs));
    }

    public void testFairForTheColony() {
        setUpGame();
        this.colony.addGoods(muskets, 90);
        assertTrue(IndianTradeMission.isAcceptable(this.colony,
                new AbstractGoods(furs, 80), new AbstractGoods(muskets, 20)));
        assertFalse("A bad price", IndianTradeMission.isAcceptable(this.colony,
                new AbstractGoods(furs, 1), new AbstractGoods(muskets, 20)));
        assertFalse("Too many", IndianTradeMission.isAcceptable(this.colony,
                new AbstractGoods(furs, 100), new AbstractGoods(muskets, 70)));
    }

    /** A trader on the way is still on the way in a saved game. */
    public void testSerialization() throws Exception {
        setUpGame();
        this.colony.addGoods(muskets, 90);
        final AIUnit aiUnit = this.aiMain.getAIUnit(trader());
        final IndianTradeMission m = new IndianTradeMission(this.aiMain, aiUnit,
            IndianTradeMission.findTrip(this.camp, trader()));
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            m.toXML(xw);
        }
        final IndianTradeMission copy;
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            copy = new IndianTradeMission(this.aiMain, aiUnit, xr);
        }
        assertSame(this.colony, copy.getTarget());
        assertTrue(copy.isValid());
        assertEquals(sw.toString(), write(copy));
    }

    private static String write(Mission m) throws Exception {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            m.toXML(xw);
        }
        return sw.toString();
    }
}
