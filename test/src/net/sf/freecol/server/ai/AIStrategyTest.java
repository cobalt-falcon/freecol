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
import java.util.Properties;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AIProfile;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** The personality (AIProfile) and strategy (AIStrategy) of colonial AIs. */
public class AIStrategyTest extends FreeColTestCase {

    private static final String[] KEYS = { "aiExpansion", "aiDevelopment",
        "aiCommerce", "aiNaval", "aiAggression", "aiCooperation" };

    private static final TileType plains = spec().getTileType("model.tile.plains");
    private static final UnitType colonist = spec().getUnitType("model.unit.freeColonist");
    private static final UnitType artillery = spec().getUnitType("model.unit.artillery");
    private static final Role dragoon = spec().getRole("model.role.dragoon");

    private Game game;
    private Player dutch, french;
    private EuropeanAIPlayer ai;


    /** Give a nation a personality, or none at all. */
    private static void profile(Nation nation, int... values) {
        Properties p = new Properties();
        for (int i = 0; i < KEYS.length; i++) {
            p.setProperty(KEYS[i], (values.length == 0) ? "" : "" + values[i]);
        }
        nation.applySettings(p, null, nation.getREFNation());
    }

    private static int[] values(AIProfile p) {
        return new int[] { p.getExpansion(), p.getDevelopment(), p.getCommerce(),
            p.getNaval(), p.getAggression(), p.getCooperation() };
    }

    private void start() {
        game = ServerTestHelper.startServerGame(getCoastTestMap(plains, true));
        dutch = game.getPlayerByNationId("model.nation.dutch");
        french = game.getPlayerByNationId("model.nation.french");
        ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain().getAIPlayer(dutch);
        game.setCurrentPlayer(dutch);
        new ServerUnit(game, game.getMap().getTile(15, 1), dutch,
                       spec().getUnitType("model.unit.merchantman"));
    }

    private Colony colony(Player player, int x, int y, int size) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y)).colonyName("C" + x + "." + y)
            .initialColonists(size).build();
    }

    private Unit army(Player player, Tile tile, int n) {
        Unit u = null;
        for (int i = 0; i < n; i++) u = new ServerUnit(game, tile, player, colonist, dragoon);
        return u;
    }

    private void stance(Stance stance) {
        dutch.setStance(french, stance);
        french.setStance(dutch, stance);
        dutch.clearNationCache();
    }

    private AIStrategy determine() {
        dutch.clearNationCache();
        return ai.determineStrategy(new StringBuilder());
    }

    @Override
    protected void tearDown() throws Exception {
        // The specification is shared with the other tests.
        profile(spec().getNation("model.nation.dutch"), 2, 4, 5, 5, 2, 4);
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    // Personalities

    public void testConfiguredProfiles() {
        String[] nations = { "spanish", "english", "french", "dutch",
            "portuguese", "danish", "swedish", "russian" };
        int[][] expected = { { 5, 3, 3, 3, 5, 1 }, { 5, 4, 4, 4, 4, 3 },
            { 4, 3, 4, 3, 2, 5 }, { 2, 4, 5, 5, 2, 4 }, { 4, 3, 5, 5, 3, 3 },
            { 2, 3, 4, 4, 1, 4 }, { 3, 5, 3, 3, 3, 3 }, { 5, 2, 3, 2, 4, 2 } };
        for (int i = 0; i < nations.length; i++) {
            AIProfile p = spec().getNation("model.nation." + nations[i]).getAIProfile();
            assertNotNull(nations[i], p);
            assertTrue(nations[i] + ": " + p, java.util.Arrays.equals(expected[i], values(p)));
        }
        for (Nation n : spec().getNations()) {
            if (n.getType() == null || n.getType().isREF() || n.getType().isIndian()) {
                assertNull(n.getId(), n.getAIProfile());
            }
        }
    }

    public void testProfileReading() {
        assertNull(AIProfile.fromAttributes(k -> null));
        AIProfile p = AIProfile.fromAttributes(k -> k.equals("ai-naval") ? "5" : null);
        assertTrue(java.util.Arrays.equals(new int[] { 3, 3, 3, 5, 3, 3 }, values(p)));
        // Invalid values are neutral, and later settings only change what they name.
        p = AIProfile.fromSettings(k -> k.equals("aiNaval") ? "9"
            : k.equals("aiCommerce") ? "much" : k.equals("aiExpansion") ? "1" : null, p);
        assertTrue(java.util.Arrays.equals(new int[] { 1, 3, 3, 3, 3, 3 }, values(p)));
        assertEquals(1.0, AIProfile.getPreferenceMultiplier(3), 0.0);
        assertEquals(1.3, AIProfile.getPreferenceMultiplier(5), 1e-9);
        assertEquals(0.7, AIProfile.getPreferenceMultiplier(1), 1e-9);
    }

    public void testNationSerialization() throws Exception {
        Nation nation = spec().getNation("model.nation.dutch");
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw)) { nation.toXML(xw); }
        assertTrue(sw.toString(), sw.toString().contains("ai-commerce=\"5\""));
        Nation copy = new Nation("model.nation.dutch", spec());
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            copy.readFromXML(xr);
        }
        assertTrue(java.util.Arrays.equals(values(nation.getAIProfile()),
                                           values(copy.getAIProfile())));
    }

    public void testWeights() {
        start();
        // Without a profile: exactly the nation type.
        profile(dutch.getNation());
        for (String id : new String[] { "production", "export", "storage",
                "transport", "build", "construct", "teach", "repair", "fortify",
                "military", "liberty", "immigration" }) {
            assertEquals(id, AIPlayer.getAIPreference(dutch.getNationType(), id, 1.0),
                         ai.getAIWeight(id, 1.0), 0.0);
        }
        // A neutral personality leaves the weights of the advantage.
        profile(dutch.getNation(), 3, 3, 3, 3, 3, 3);
        for (String id : new String[] { "production", "export", "storage",
                "transport", "build", "construct", "teach", "repair" }) {
            assertEquals(id, AIPlayer.getAIPreference(dutch.getNationType(), id, 1.0),
                         ai.getAIWeight(id, 1.0), 1e-9);
        }
        assertFalse(ai.isAggressive());
        assertFalse(ai.isLikesAttackingNatives());
        // High and low preferences in the right direction, never zero.
        profile(dutch.getNation(), 3, 1, 5, 4, 5, 1);
        assertTrue(ai.getAIWeight("export", 1.0) > 1.0);
        assertTrue(ai.getAIWeight("repair", 1.0) > 1.0);
        assertTrue(ai.getAIWeight("build", 1.0) < 1.0);
        assertTrue(ai.getAIWeight("build", 1.0) > 0.5);
        assertTrue(ai.isAggressive());
        assertTrue(ai.isLikesAttackingNatives());
        // Unaggressive is not undefended.
        profile(dutch.getNation(), 3, 3, 3, 3, 1, 5);
        assertTrue(ai.getAIWeight("military", 1.0) >= 1.0);
        assertTrue(ai.getAIWeight("fortify", 1.0) >= 1.0);
    }


    // Strategy

    public void testNewPlayerExpands() {
        start();
        assertEquals(AIStrategy.EXPAND, determine());
        ai.updateStrategy();
        assertEquals(AIStrategy.EXPAND, ai.getStrategy());
    }

    public void testNormalStrategyFollowsPersonality() {
        start();
        for (int y = 2; y <= 11; y += 3) colony(dutch, 9, y, 3);
        profile(dutch.getNation(), 2, 3, 5, 3, 3, 3);
        assertEquals(AIStrategy.TRADE, determine());
        profile(dutch.getNation(), 2, 5, 3, 3, 3, 3);
        assertEquals(AIStrategy.DEVELOP, determine());
        new ServerUnit(game, game.getMap().getTile(7, 7), dutch, colonist);
        profile(dutch.getNation(), 5, 3, 3, 3, 3, 3);
        assertEquals(AIStrategy.EXPAND, determine());

        // A small difference does not change the strategy.
        ai.updateStrategy();
        assertEquals(AIStrategy.EXPAND, ai.getStrategy());
        profile(dutch.getNation(), 4, 4, 3, 3, 3, 3);
        assertEquals(AIStrategy.EXPAND, determine());
    }

    public void testThreat() {
        start();
        profile(dutch.getNation(), 1, 1, 5, 5, 1, 5);
        Colony c = colony(dutch, 9, 8, 3);
        ai.updateStrategy();
        assertEquals(AIStrategy.TRADE, ai.getStrategy());

        // An army nearby is no threat in peace, but is in war.
        Unit enemy = army(french, game.getMap().getTile(7, 8), 2);
        ai.getBadlyDefended().add(
            ServerTestHelper.getServer().getAIMain().getAIColony(c));
        dutch.invalidateCanSeeTiles();
        stance(Stance.PEACE);
        assertEquals(AIStrategy.TRADE, determine());
        stance(Stance.WAR);
        ai.updateStrategy(); // Between two reviews
        assertEquals(AIStrategy.DEFEND, ai.getStrategy());
        assertFalse(ai.isAttackingSettlements());
        assertTrue(ai.getAIWeight("fortify", 1.0) > 1.5);

        // And back when it is over.
        stance(Stance.PEACE);
        assertEquals(AIStrategy.TRADE, determine());
        assertNotNull(enemy);
    }

    public void testConquest() {
        start();
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        Colony ours = colony(dutch, 9, 8, 4);
        Colony theirs = colony(french, 9, 2, 3);
        army(french, theirs.getTile(), 1);
        army(dutch, ours.getTile(), 4);
        stance(Stance.PEACE); // Aggression alone is no war
        assertNotSame(AIStrategy.CONQUER, determine());
        stance(Stance.WAR);
        assertNotSame(AIStrategy.CONQUER, determine()); // Unknown target
        theirs.getTile().setExplored(dutch, true);
        assertEquals(AIStrategy.CONQUER, determine());
        // Not against the odds.
        army(french, theirs.getTile(), 20);
        assertEquals(AIStrategy.DEFEND, determine());
    }

    /** Takes character, an army and a target to go to war with natives. */
    public void testNativeCampaign() {
        start();
        Colony ours = colony(dutch, 9, 8, 4);
        IndianSettlement camp = new IndianSettlementBuilder(game)
            .settlementTile(game.getMap().getTile(9, 4)).build();
        Player natives = camp.getOwner();
        dutch.setStance(natives, Stance.PEACE);
        natives.setStance(dutch, Stance.PEACE);
        camp.getTile().setExplored(dutch, true);
        while (game.getTurn().getNumber() % 5 != 0) game.setTurn(game.getTurn().next());
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        ai.updateStrategy();
        assertEquals(Stance.PEACE, ai.determineStance(natives)); // No army
        army(dutch, ours.getTile(), 2);
        new ServerUnit(game, ours.getTile(), dutch, artillery);
        assertEquals(Stance.WAR, ai.determineStance(natives));
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 4); // Good neighbour
        assertEquals(Stance.PEACE, ai.determineStance(natives));
        profile(dutch.getNation(), 3, 3, 3, 3, 1, 1); // Timid
        assertEquals(Stance.PEACE, ai.determineStance(natives));

        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        dutch.setStance(natives, Stance.WAR);
        natives.setStance(dutch, Stance.WAR);
        ai.updateStrategy();
        assertEquals(AIStrategy.CONQUER, ai.getStrategy());
        assertTrue(ai.isOnCampaign());
    }

    public void testIndependence() {
        start();
        colony(dutch, 9, 2, 1).addLiberty(5000);
        assertNotSame(AIStrategy.INDEPENDENCE, determine()); // One keen settler
        for (int y = 5; y <= 11; y += 3) colony(dutch, 9, y, 3);
        assertNotSame(AIStrategy.INDEPENDENCE, determine()); // No support
        for (Colony c : dutch.getColonyList()) c.addLiberty(5000);
        assertTrue(dutch.getSoL() >= 50);
        assertEquals(AIStrategy.INDEPENDENCE, determine());
        ai.updateStrategy();
        assertTrue(ai.getAIWeight("liberty", 1.0) > 1.0);
        assertTrue(ai.getAIWeight("military", 1.0) > 1.0);
        assertTrue(dutch.isColonial()); // A priority, not a declaration
    }

    public void testBuilders() {
        start();
        assertEquals(2, ai.buildersNeeded()); // No port, though hardly expansionist
        colony(dutch, 9, 2, 3);
        colony(dutch, 9, 5, 3);
        assertEquals(1, ai.buildersNeeded());
        colony(dutch, 9, 8, 3);
        colony(dutch, 9, 11, 1);
        // One tiny colony: normally on with it, but not for the Dutch.
        assertEquals(0, ai.buildersNeeded());
        profile(dutch.getNation());
        assertEquals(1, ai.buildersNeeded());
        new ServerUnit(game, game.getMap().getTile(7, 7), dutch, colonist);
        profile(dutch.getNation(), 5, 3, 3, 3, 3, 3);
        ai.updateStrategy();
        assertEquals(AIStrategy.EXPAND, ai.getStrategy());
        assertEquals(2, ai.buildersNeeded());
    }

    /** A war of conquest takes character, strength, a target and no truce. */
    public void testColonialWar() {
        start();
        Colony ours = colony(dutch, 9, 8, 4);
        Colony theirs = colony(french, 9, 2, 3);
        army(dutch, ours.getTile(), 4);
        new ServerUnit(game, ours.getTile(), dutch, artillery);
        stance(Stance.PEACE);
        theirs.getTile().setExplored(dutch, true);
        while (game.getTurn().getNumber() % 5 != 0) game.setTurn(game.getTurn().next());
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        ai.updateStrategy();
        assertEquals(Stance.WAR, ai.determineStance(french));
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 4); // Good neighbour
        assertEquals(Stance.PEACE, ai.determineStance(french));
        profile(dutch.getNation(), 3, 3, 3, 3, 3, 1); // Not a fighter
        assertEquals(Stance.PEACE, ai.determineStance(french));
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        stance(Stance.ALLIANCE);
        assertEquals(Stance.ALLIANCE, ai.determineStance(french));
        stance(Stance.PEACE);
        theirs.getTile().setExplored(dutch, false); // Unknown target
        assertEquals(Stance.PEACE, ai.determineStance(french));
        theirs.getTile().setExplored(dutch, true);
        event(HistoryEvent.HistoryEventType.MAKE_PEACE); // Truce
        assertEquals(Stance.PEACE, ai.determineStance(french));
        turns(20);
        assertEquals(Stance.WAR, ai.determineStance(french));
        army(french, theirs.getTile(), 20); // Too strong
        dutch.clearNationCache();
        assertEquals(Stance.PEACE, ai.determineStance(french));

        // Battles won lower the tension, but do not end the war.
        stance(Stance.WAR);
        dutch.getTension(french).setValue(0);
        assertEquals(Stance.WAR, ai.determineStance(french));
    }

    public void testPeace() {
        start();
        Colony ours = colony(dutch, 9, 8, 3);
        Colony theirs = colony(french, 9, 2, 3);
        army(dutch, ours.getTile(), 4);
        army(french, theirs.getTile(), 4);
        theirs.getTile().setExplored(dutch, true);
        stance(Stance.WAR);
        event(HistoryEvent.HistoryEventType.DECLARE_WAR);
        turns(10);
        profile(dutch.getNation(), 3, 3, 3, 3, 3, 3);
        final int even = ai.evaluatePeace(french);
        profile(dutch.getNation(), 3, 3, 3, 3, 5, 1);
        assertTrue(ai.evaluatePeace(french) < even);
        assertNull(ai.makeProposal(french));
        assertNotSame(DiplomaticTrade.TradeStatus.ACCEPT_TRADE, offerPeace(0));
        profile(dutch.getNation(), 3, 3, 3, 3, 1, 5);
        assertTrue(ai.evaluatePeace(french) > even);
        assertNotNull(ai.makeProposal(french));
        assertEquals(DiplomaticTrade.TradeStatus.ACCEPT_TRADE, offerPeace(0));

        // Peace can be bought, and an AI names its price.
        profile(dutch.getNation(), 3, 3, 3, 3, 4, 2);
        final int price = -ai.evaluatePeace(french);
        assertTrue(price > 0);
        french.setGold(0);
        assertNotSame(DiplomaticTrade.TradeStatus.PROPOSE_TRADE, offerPeace(0));
        french.setGold(5000);
        assertEquals(DiplomaticTrade.TradeStatus.PROPOSE_TRADE, offerPeace(0));
        assertEquals(price, offer.getGoldGivenBy(french));
        assertEquals(DiplomaticTrade.TradeStatus.PROPOSE_TRADE, offerPeace(price - 1));
        assertEquals(price, offer.getGoldGivenBy(french));
        assertEquals(DiplomaticTrade.TradeStatus.ACCEPT_TRADE, offerPeace(price));

        // A long war, and a losing one, make peace attractive.
        turns(30);
        assertTrue(-ai.evaluatePeace(french) < price);
        final int tired = ai.evaluatePeace(french);
        army(french, theirs.getTile(), 20);
        dutch.clearNationCache();
        assertTrue(ai.evaluatePeace(french) > tired);
        dutch.setGold(4000);
        final DiplomaticTrade dt = ai.makeProposal(french);
        assertNotNull(dt);
        assertTrue(dt.getGoldGivenBy(dutch) > 0);
        assertTrue(dt.getGoldGivenBy(dutch) <= 1000);

        // Nothing to propose in peacetime.
        stance(Stance.PEACE);
        assertNull(ai.makeProposal(french));
    }

    /** An offer by messenger leads to a treaty, without any envoy. */
    public void testPeaceMessenger() throws Exception {
        start();
        colony(dutch, 9, 8, 3).getTile().setExplored(french, true);
        colony(french, 9, 2, 3);
        stance(Stance.WAR);
        event(HistoryEvent.HistoryEventType.DECLARE_WAR);
        turns(60);
        profile(dutch.getNation(), 3, 3, 3, 3, 1, 5);
        assertTrue(french.isAI());
        assertTrue(ServerTestHelper.getServer().getInGameController()
            .offerPeace((ServerPlayer)dutch, (ServerPlayer)french, ai.makeProposal(french)));
        for (int i = 0; i < 100 && (dutch.atWarWith(french)
                || french.atWarWith(dutch)); i++) Thread.sleep(50);
        assertEquals(Stance.PEACE, dutch.getStance(french));
        assertEquals(Stance.PEACE, french.getStance(dutch));
    }

    private DiplomaticTrade offer;

    private DiplomaticTrade.TradeStatus offerPeace(int gold) {
        offer = new DiplomaticTrade(game,
            DiplomaticTrade.TradeContext.DIPLOMATIC, french, dutch, null, 1);
        offer.add(new StanceTradeItem(game, french, dutch, Stance.PEACE));
        if (gold > 0) offer.add(new GoldTradeItem(game, french, dutch, gold));
        return ai.acceptDiplomaticTrade(offer);
    }

    private void event(HistoryEvent.HistoryEventType type) {
        dutch.addHistory(new HistoryEvent(game.getTurn(), type, french));
    }

    private void turns(int n) {
        for (int i = 0; i < n; i++) game.setTurn(game.getTurn().next());
    }

    public void testSerialization() throws Exception {
        start();
        colony(dutch, 9, 8, 3);
        ai.updateStrategy();
        assertEquals(AIStrategy.TRADE, ai.getStrategy());
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw)) { ai.toXML(xw); }
        assertTrue(sw.toString(), sw.toString().contains("strategy=\"trade\""));
        assertEquals(AIStrategy.TRADE, read(sw.toString()).getStrategy());
        // An older save, then the next turn.
        EuropeanAIPlayer old = read(sw.toString().replace(" strategy=\"trade\"", ""));
        assertNull(old.getStrategy());
        old.updateStrategy();
        assertEquals(AIStrategy.TRADE, old.getStrategy());
    }

    private EuropeanAIPlayer read(String xml) throws Exception {
        ServerTestHelper.getServer().getAIMain().removeAIObject(dutch.getId());
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(xml))) {
            xr.nextTag();
            return new EuropeanAIPlayer(ServerTestHelper.getServer().getAIMain(), xr);
        }
    }

    public void testWithoutProfile() {
        start();
        profile(dutch.getNation());
        ai.updateStrategy();
        assertNull(ai.getStrategy());
        assertTrue(ai.isAttackingSettlements());
        Player ref = dutch.getREFPlayer();
        AIPlayer refAI = ServerTestHelper.getServer().getAIMain().getAIPlayer(ref);
        assertTrue(refAI instanceof REFAIPlayer);
        assertNull(((REFAIPlayer)refAI).getAIProfile());
        ((REFAIPlayer)refAI).updateStrategy();
        assertNull(((REFAIPlayer)refAI).getStrategy());
    }
}
