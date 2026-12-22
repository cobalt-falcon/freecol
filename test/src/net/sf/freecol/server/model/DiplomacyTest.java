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

import java.io.StringReader;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * Diplomacy between colonial governors: negotiations at a distance,
 * world maps and trade agreements.
 */
public class DiplomacyTest extends FreeColTestCase {

    private static final TileType plains = spec().getTileType("model.tile.plains");

    private ServerGame game;
    private ServerPlayer dutch, french, inca;


    private void start() {
        game = ServerTestHelper.startServerGame(getCoastTestMap(plains, true));
        dutch = (ServerPlayer)game.getPlayerByNationId("model.nation.dutch");
        french = (ServerPlayer)game.getPlayerByNationId("model.nation.french");
        inca = (ServerPlayer)game.getPlayerByNationId("model.nation.inca");
        game.setCurrentPlayer(dutch);
    }

    private void stance(Stance stance) {
        dutch.setStance(french, stance);
        french.setStance(dutch, stance);
    }

    private Colony colony(Player player, int x, int y) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y)).colonyName("C" + x + "." + y)
            .initialColonists(1).build();
    }

    private DiplomaticTrade remote(Player from, Player to, TradeItem... items) {
        DiplomaticTrade dt = new DiplomaticTrade(game, TradeContext.REMOTE,
            from, to, null, 0);
        for (TradeItem ti : items) dt.add(ti);
        return dt;
    }

    private boolean accept(DiplomaticTrade dt) {
        return game.csAcceptTrade(dt, null, null, new ChangeSet());
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    // At a distance

    public void testRemoteNeedsContact() {
        start();
        stance(Stance.UNCONTACTED);
        assertNotNull(DiplomaticTrade.checkRemote(dutch, french));
        stance(Stance.PEACE);
        assertNull(DiplomaticTrade.checkRemote(dutch, french));
        stance(Stance.WAR);
        assertNull("Peace is made at a distance",
            DiplomaticTrade.checkRemote(dutch, french));
        assertNotNull("Natives are met in person",
            DiplomaticTrade.checkRemote(dutch, inca));
        assertNotNull(DiplomaticTrade.checkRemote(dutch, dutch));
        assertNotNull("Not with the Crown's forces",
            DiplomaticTrade.checkRemote(dutch, dutch.getREFPlayer()));
    }

    public void testRemoteItems() {
        start();
        stance(Stance.PEACE);
        assertNull(remote(dutch, french,
                new StanceTradeItem(game, dutch, french, Stance.ALLIANCE),
                new GoldTradeItem(game, dutch, french, 100),
                new MapTradeItem(game, dutch, french),
                new MapTradeItem(game, french, dutch),
                new TradeAgreementTradeItem(game, dutch, french))
            .checkRemoteItems());
        Unit wagon = new ServerUnit(game, game.getMap().getTile(5, 5), dutch,
            spec().getUnitType("model.unit.wagonTrain"));
        Goods goods = new Goods(game, wagon, spec().getGoodsType("model.goods.furs"), 50);
        assertNotNull("Goods must be carried",
            remote(dutch, french, new GoodsTradeItem(game, dutch, french, goods))
                .checkRemoteItems());
        assertNotNull("No third party maps",
            remote(dutch, french, new MapTradeItem(game, inca, french))
                .checkRemoteItems());
        DiplomaticTrade dt = remote(dutch, french,
            new GoodsTradeItem(game, dutch, french, goods));
        assertFalse("Refused on acceptance too", accept(dt));
    }

    public void testRemoteSession() {
        start();
        stance(Stance.PEACE);
        final InGameController igc = ServerTestHelper.getInGameController();
        DiplomaticTrade dt = remote(dutch, french,
            new TradeAgreementTradeItem(game, dutch, french));
        dt.setStatus(TradeStatus.ACCEPT_TRADE);
        igc.remoteDiplomacy(dutch, french, dt);
        assertFalse("Nothing to accept yet", dutch.hasTradeAgreement(french));
        dt.setStatus(TradeStatus.PROPOSE_TRADE);
        igc.remoteDiplomacy(dutch, french, dt);
        assertTrue(DiplomacySession.isUnderway(dutch, french));
        DiplomaticTrade answer = remote(dutch, french,
            new TradeAgreementTradeItem(game, dutch, french));
        answer.setStatus(TradeStatus.ACCEPT_TRADE);
        igc.remoteDiplomacy(french, dutch, answer);
        assertFalse(DiplomacySession.isUnderway(dutch, french));
        assertTrue(dutch.hasTradeAgreement(french));
        assertTrue(french.hasTradeAgreement(dutch));
    }

    public void testRemoteRefusesStrangers() {
        start();
        stance(Stance.UNCONTACTED);
        DiplomaticTrade dt = remote(dutch, french,
            new StanceTradeItem(game, dutch, french, Stance.PEACE));
        ServerTestHelper.getInGameController().remoteDiplomacy(dutch, french, dt);
        assertFalse(DiplomacySession.isUnderway(dutch, french));
    }


    // Trade agreements

    public void testTradeAgreement() {
        start();
        stance(Stance.UNCONTACTED);
        assertFalse(TradeAgreementTradeItem.isPossible(dutch, french));
        stance(Stance.PEACE);
        assertTrue(TradeAgreementTradeItem.isPossible(dutch, french));
        assertFalse(TradeAgreementTradeItem.isPossible(dutch, inca));
        assertFalse(dutch.canTradeWithColoniesOf(french));
        assertTrue(accept(remote(dutch, french,
                    new TradeAgreementTradeItem(game, dutch, french))));
        assertTrue(dutch.canTradeWithColoniesOf(french));
        assertTrue(french.canTradeWithColoniesOf(dutch));
        assertEquals(Stance.PEACE, dutch.getStance(french));
        assertFalse("Only one", TradeAgreementTradeItem.isPossible(french, dutch));
    }

    public void testWarEndsTradeAgreement() {
        start();
        stance(Stance.PEACE);
        assertTrue(accept(remote(dutch, french,
                    new TradeAgreementTradeItem(game, dutch, french))));
        french.csChangeStance(Stance.WAR, dutch, true, new ChangeSet());
        assertFalse(dutch.hasTradeAgreement(french));
        assertFalse(french.hasTradeAgreement(dutch));
        assertFalse(dutch.canTradeWithColoniesOf(french));
        dutch.csChangeStance(Stance.PEACE, french, true, new ChangeSet());
        assertFalse("Peace does not restore it", dutch.hasTradeAgreement(french));
    }

    public void testNoTradeAgreementInWar() {
        start();
        stance(Stance.WAR);
        assertTrue(accept(remote(dutch, french,
                    new TradeAgreementTradeItem(game, dutch, french))));
        assertFalse(dutch.hasTradeAgreement(french));
        // With peace in the same treaty it holds.
        assertTrue(accept(remote(dutch, french,
                    new StanceTradeItem(game, dutch, french, Stance.PEACE),
                    new TradeAgreementTradeItem(game, dutch, french))));
        assertTrue(dutch.hasTradeAgreement(french));
    }

    public void testEndTradeAgreement() {
        start();
        stance(Stance.PEACE);
        accept(remote(dutch, french, new TradeAgreementTradeItem(game, dutch, french)));
        final int tension = french.getTension(dutch).getValue();
        ServerTestHelper.getInGameController().endTradeAgreement(dutch, french);
        assertFalse(dutch.hasTradeAgreement(french));
        assertFalse(french.hasTradeAgreement(dutch));
        assertEquals(Stance.PEACE, dutch.getStance(french));
        assertTrue(french.getTension(dutch).getValue() > tension);
    }

    public void testWithdrawEndsTradeAgreement() {
        start();
        stance(Stance.PEACE);
        accept(remote(dutch, french, new TradeAgreementTradeItem(game, dutch, french)));
        french.csWithdraw(new ChangeSet(), null, null);
        assertFalse(dutch.hasTradeAgreement(french));
        assertTrue(dutch.getTradeAgreementPartners().isEmpty());
    }

    public void testTradeAgreementSerialization() throws Exception {
        start();
        stance(Stance.PEACE);
        accept(remote(dutch, french, new TradeAgreementTradeItem(game, dutch, french)));
        assertEquals(french.getId(), dutch.getTradeAgreements());
        String xml = dutch.serialize();
        assertTrue(xml.contains("tradeAgreements=\"" + french.getId() + "\""));
        // Older games have none.
        dutch.setTradeAgreements(null);
        assertFalse(dutch.hasTradeAgreement(french));
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(xml))) {
            xr.nextTag();
            dutch.readFromXML(xr);
        }
        assertTrue(dutch.hasTradeAgreement(french));
        DiplomaticTrade dt = remote(dutch, french,
            new TradeAgreementTradeItem(game, dutch, french),
            new MapTradeItem(game, french, dutch));
        String s = dt.serialize();
        DiplomaticTrade back;
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(s))) {
            xr.nextTag();
            back = new DiplomaticTrade(game, "");
            back.readFromXML(xr);
        }
        assertEquals(TradeContext.REMOTE, back.getContext());
        assertEquals(2, back.getItems().size());
        assertTrue(back.getItems().get(0) instanceof TradeAgreementTradeItem
            || back.getItems().get(1) instanceof TradeAgreementTradeItem);
    }


    // World maps

    public void testMapIsFogSafe() {
        start();
        stance(Stance.PEACE);
        final Tile a = game.getMap().getTile(3, 3), b = game.getMap().getTile(6, 6),
            c = game.getMap().getTile(8, 8);
        for (Tile t : game.getMap().getTileList(t -> true)) {
            t.setExplored(dutch, false);
            t.setExplored(french, false);
        }
        a.setExplored(dutch, true);
        b.setExplored(dutch, true);
        b.setExplored(french, true);
        new ServerUnit(game, a, dutch, spec().getUnitType("model.unit.freeColonist"));
        assertEquals("Worth what it teaches", 1,
            MapTradeItem.countNewTiles(dutch, french)[0]);
        assertTrue(accept(remote(dutch, french, new MapTradeItem(game, dutch, french))));
        assertTrue(a.isExploredBy(french));
        assertFalse("Unknown to the giver", c.isExploredBy(dutch));
        assertFalse("Own knowledge kept", b.shareKnowledge(dutch, french));
        assertFalse("No sight comes with a map", french.canSee(a));
        assertFalse(french.hasContacted(inca));
        assertEquals("Nothing new a second time", 0,
            MapTradeItem.getMapValue(dutch, french));
    }

    public void testMapExchange() {
        start();
        stance(Stance.PEACE);
        final Tile a = game.getMap().getTile(3, 3), b = game.getMap().getTile(6, 6);
        for (Tile t : game.getMap().getTileList(t -> true)) {
            t.setExplored(dutch, false);
            t.setExplored(french, false);
        }
        a.setExplored(dutch, true);
        b.setExplored(french, true);
        assertTrue(accept(remote(dutch, french, new MapTradeItem(game, dutch, french),
                    new MapTradeItem(game, french, dutch))));
        assertTrue(a.isExploredBy(french));
        assertTrue(b.isExploredBy(dutch));
        assertEquals(Stance.PEACE, dutch.getStance(french));
    }

    public void testMapValue() {
        start();
        stance(Stance.PEACE);
        for (Tile t : game.getMap().getTileList(t -> true)) t.setExplored(french, false);
        for (Tile t : game.getMap().getTileList(t -> true)) t.setExplored(dutch, true);
        final int value = new MapTradeItem(game, dutch, french).evaluateFor(french);
        assertTrue(value > 0 && value <= MapTradeItem.MAX_VALUE);
        assertTrue(new MapTradeItem(game, dutch, french).evaluateFor(dutch) < 0);
    }


    // The diplomatic AI

    public void testAIValuesMaps() {
        start();
        stance(Stance.PEACE);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(dutch);
        for (Tile t : game.getMap().getTileList(t -> true)) t.setExplored(dutch, false);
        for (Tile t : game.getMap().getTileList(t -> true)) t.setExplored(french, true);
        DiplomaticTrade gift = new DiplomaticTrade(game, TradeContext.DIPLOMATIC,
            french, dutch, null, 1);
        gift.add(new MapTradeItem(game, french, dutch));
        assertEquals(TradeStatus.ACCEPT_TRADE, ai.acceptDiplomaticTrade(gift));
        // Our own map for nothing is not given away.
        colony(dutch, 3, 3);
        DiplomaticTrade demand = new DiplomaticTrade(game, TradeContext.DIPLOMATIC,
            french, dutch, null, 1);
        demand.add(new MapTradeItem(game, dutch, french));
        assertNotSame(TradeStatus.ACCEPT_TRADE, ai.acceptDiplomaticTrade(demand));
    }

    public void testAITradeAgreement() {
        start();
        stance(Stance.PEACE);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(dutch);
        assertEquals("No colonies, no interest", 0, ai.evaluateTradeAgreement(french));
        colony(dutch, 3, 3);
        colony(french, 6, 6);
        dutch.getTension(french).setValue(Tension.Level.HATEFUL.getLimit());
        assertEquals(TradeItem.INVALID_TRADE_ITEM, ai.evaluateTradeAgreement(french));
        dutch.getTension(french).setValue(0);
        assertTrue(ai.evaluateTradeAgreement(french) > 0);
        stance(Stance.WAR);
        assertNull("No trade proposals in war", ai.makeCommercialProposal(french));
    }

    public void testAIKeepsEssentialGoods() {
        start();
        stance(Stance.PEACE);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(dutch);
        Colony colony = colony(dutch, 3, 3);
        french.setGold(20000);
        for (String id : new String[] { "model.goods.food", "model.goods.muskets",
                "model.goods.horses", "model.goods.tools" }) {
            Goods goods = new Goods(game, colony, spec().getGoodsType(id), 50);
            DiplomaticTrade dt = new DiplomaticTrade(game, TradeContext.TRADE,
                french, dutch, null, 1);
            dt.add(new GoodsTradeItem(game, dutch, french, goods));
            dt.add(new GoldTradeItem(game, french, dutch, 5000));
            final TradeStatus status = ai.acceptDiplomaticTrade(dt);
            assertTrue(id, status == TradeStatus.REJECT_TRADE
                || dt.getItems().stream().noneMatch(i -> i instanceof GoodsTradeItem));
        }
        // Other goods are for sale.
        Goods furs = new Goods(game, colony, spec().getGoodsType("model.goods.furs"), 50);
        DiplomaticTrade dt = new DiplomaticTrade(game, TradeContext.TRADE,
            french, dutch, null, 1);
        dt.add(new GoodsTradeItem(game, dutch, french, furs));
        dt.add(new GoldTradeItem(game, french, dutch, 5000));
        assertEquals(TradeStatus.ACCEPT_TRADE, ai.acceptDiplomaticTrade(dt));
    }

    public void testAttitude() {
        start();
        stance(Stance.PEACE);
        french.getTension(dutch).setValue(0);
        assertEquals("report.foreignAffair.attitude.friendly",
            new NationSummary(french, dutch).getAttitudeKey());
        french.getTension(dutch).setValue(Tension.Level.HATEFUL.getLimit());
        assertEquals("report.foreignAffair.attitude.hostile",
            new NationSummary(french, dutch).getAttitudeKey());
        stance(Stance.UNCONTACTED);
        assertNull(new NationSummary(french, dutch).getAttitudeKey());
    }
}
