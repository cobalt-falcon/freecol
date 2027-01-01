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
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.BorderTradeItem;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.TreatyRoute;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.NativeRelations.Effect;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Treaties between natives and Europeans (alpha 8). */
public class NativeDiplomacyTest extends FreeColTestCase {

    /** Never the special case that has a chance of one in so many. */
    private static final Random USUAL = new Random(1) {
            @Override public int nextInt(int n) { return n - 1; }
        };

    private ServerGame game;
    private ServerPlayer dutch, french, tupi, inca;
    private IndianSettlement village;
    private Colony colony;


    private void start() {
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.inca = getServerPlayer(this.game, "model.nation.inca");
        this.village = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.tupi).settlementTile(this.game.getMap().getTile(5, 8))
            .initialBravesInCamp(5).build();
        this.village.setCapital(true);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(9, 8)).initialColonists(3)
            .player(this.dutch).build();
        for (GoodsType gt : spec().getGoodsTypeList()) {
            this.colony.removeGoods(gt);
            this.village.removeGoods(gt);
        }
        for (Player p : Arrays.asList(this.dutch, this.french, this.tupi,
                                      this.inca)) {
            for (Player q : Arrays.asList(this.dutch, this.french, this.tupi,
                                          this.inca)) {
                if (p != q) p.setStance(q, Stance.PEACE);
            }
        }
        this.village.setContacted(this.dutch);
        this.village.getTile().setExplored(this.dutch, true);
        this.village.getTile().seeTile(this.dutch);
        this.dutch.setGold(5000);
        this.tupi.setGold(1000);
    }

    /** Enough people, and a colony of the French to go to. */
    private void readyForWar() {
        final Tile t = this.game.getMap().getTile(5, 12);
        FreeColTestUtils.getColonyBuilder().colonyTile(t).initialColonists(1)
            .player(this.french).build();
        this.tupi.exploreTiles(new java.util.HashSet<>(Arrays.asList(t)));
        t.seeTile(this.tupi);
        for (int i = 0; i < 6; i++) {
            final Unit u = new ServerUnit(this.game, this.village, this.tupi,
                spec().getUnitType("model.unit.brave"));
            u.setHomeIndianSettlement(this.village);
            this.village.addOwnedUnit(u);
        }
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private static void stance(Player p, Player q, Stance stance) {
        p.setStance(q, stance);
        q.setStance(p, stance);
    }

    private DiplomaticTrade deal(Player from, Player to, TradeItem... items) {
        final DiplomaticTrade ret = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, from, to, null, 0);
        for (TradeItem ti : items) ret.add(ti);
        return ret;
    }

    private DiplomaticTrade ours(TradeItem... items) {
        return deal(this.dutch, this.tupi, items);
    }

    private TradeItem stance(Stance stance) {
        return new StanceTradeItem(this.game, this.dutch, this.tupi, stance);
    }

    private TradeItem border() {
        return new BorderTradeItem(this.game, this.dutch, this.tupi);
    }

    private TradeItem gold(int amount) {
        return new GoldTradeItem(this.game, this.dutch, this.tupi, amount);
    }

    private TradeItem goods(Player from, Player to, Settlement place,
                            String type, int amount) {
        return new GoodsTradeItem(this.game, from, to, new Goods(this.game,
                place, spec().getGoodsType(type), amount));
    }

    private boolean carryOut(DiplomaticTrade dt) {
        return this.game.csAcceptTrade(dt, null, null, new ChangeSet());
    }

    private int chance(TradeItem... items) {
        return NativeDiplomacy.getChance(ours(items));
    }

    private Grudge grudge() {
        return NativeRelations.getGrudge(this.tupi, this.dutch);
    }

    private void grudge(int value) {
        NativeRelations.csDeed(this.tupi, this.dutch,
            value - grudge().getValue(), NativeDeed.KILLED, new ChangeSet());
        assertEquals(value, grudge().getValue());
    }

    private void attitude(Tension.Level level) {
        this.tupi.setTension(this.dutch, new Tension(level.getLimit()));
        assertEquals(level, this.tupi.getTension(this.dutch).getLevel());
    }

    /** Go to a turn where the chief has a mood from low up to high. */
    private void mood(int low, int high) {
        for (int i = 0; i < 2000; i++) {
            final int mood = NativeDiplomacy.getMood(this.tupi, this.dutch);
            if (mood >= low && mood <= high) return;
            this.game.setTurn(this.game.getTurn().next());
        }
        fail("No such mood");
    }


    // What can be on the table

    public void testItems() {
        start();
        assertNull(DiplomaticTrade.checkRemote(this.dutch, this.tupi));
        assertNull(DiplomaticTrade.checkRemote(this.tupi, this.dutch));
        assertNotNull("Not natives among each other",
            DiplomaticTrade.checkRemote(this.tupi, this.inca));
        assertNull(ours(stance(Stance.ALLIANCE), border(), gold(10))
            .checkRemoteItems());
        assertNotNull("They declare war by themselves",
            ours(stance(Stance.WAR)).checkRemoteItems());
        assertNotNull(ours(stance(Stance.CEASE_FIRE)).checkRemoteItems());
        assertNotNull(NativeDiplomacy.getMood(this.tupi, this.dutch));
        stance(this.tupi, this.inca, Stance.UNCONTACTED);
        assertFalse("They never met",
            InciteTradeItem.canDeclare(this.tupi, this.dutch, this.inca));
        stance(this.tupi, this.inca, Stance.PEACE);
        assertTrue("Also against other natives (alpha 10)",
            InciteTradeItem.canDeclare(this.tupi, this.dutch, this.inca));
        assertTrue(InciteTradeItem.canDeclare(this.tupi, this.dutch, this.french));
    }

    public void testRoute() {
        start();
        final TreatyRoute route = TreatyRoute.find(this.dutch, this.tupi);
        assertNotNull(route);
        assertEquals(this.colony, route.get(this.dutch));
        assertEquals(this.village, route.get(this.tupi));
        assertNull(TreatyRoute.find(this.french, this.tupi));
        assertNull(TreatyRoute.find(this.french, this.dutch));
    }

    /** The answer depends on the mood, and that stays for some turns. */
    public void testAnswer() {
        start();
        attitude(Tension.Level.CONTENT);
        final DiplomaticTrade dt = ours(border());
        assertEquals(80, NativeDiplomacy.getChance(dt));
        mood(1, 80);
        for (int i = 0; i < 10; i++) assertTrue(NativeDiplomacy.answer(dt));
        assertNull(dt.getReply());
        mood(81, 100);
        for (int i = 0; i < 10; i++) assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.nearly", dt.getReply());
        assertTrue("A better offer helps", NativeDiplomacy.answer(
                ours(border(), gold(1000))));
        attitude(Tension.Level.HATEFUL);
        assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.no", dt.getReply());
    }

    public void testReplySerialization() throws Exception {
        start();
        final DiplomaticTrade dt = ours(border());
        dt.setReply("nativeTalk.nearly");
        final DiplomaticTrade back = new DiplomaticTrade(this.game, "");
        try (FreeColXMLReader xr = new FreeColXMLReader(
                new StringReader(dt.serialize()))) {
            xr.nextTag();
            back.readFromXML(xr);
        }
        assertEquals("nativeTalk.nearly", back.getReply());
        assertTrue(back.getItems().get(0) instanceof BorderTradeItem);
    }

    /** Every answer and message exists in both languages. */
    public void testTexts() {
        for (String s : new String[] { "nativeTalk.no", "nativeTalk.nearly",
                "nativeTalk.taken", "nativeTalk.war", "nativeTalk.betrayed",
                "nativeTalk.cannotSpare", "nativeTalk.unknown", "nativeTalk.noWar",
                "nativeWarParty.apology", "nativeWhy.treaties",
                "missionarySettlement.inciteRefused",
                "missionarySettlement.inciteAlready",
                "model.diplomacy.border.made", "model.diplomacy.border.broken",
                "model.diplomacy.border.brokenByUs",
                "model.diplomacy.border.warning",
                "model.nativeDeed.paid.name", "model.nativeDeed.border.name",
                "model.nativeDeed.alliance.name" }) {
            assertTrue(s, Messages.containsKey(s));
        }
    }


    // Peace

    /** The table of the design: a grudge of 1040. */
    public void testPeaceChance() {
        start();
        stance(this.dutch, this.tupi, Stance.WAR);
        grudge(1040);
        final int nothing = chance(stance(Stance.PEACE)),
            some = chance(stance(Stance.PEACE), gold(1000)),
            more = chance(stance(Stance.PEACE), gold(2000)),
            limit = chance(stance(Stance.PEACE), gold(4 * 520)),
            most = chance(stance(Stance.PEACE), gold(4000));
        assertEquals("1000 worth is 250 less grudge", 25, some - nothing);
        assertEquals(25, more - some);
        assertEquals("At most half of it", limit, most);
        assertTrue("" + nothing, nothing >= 5 && more <= 95);
        grudge(100);
        assertEquals("Never sure with warriors", 85, chance(stance(Stance.PEACE)));
        grudge(Grudge.MAXIMUM);
        assertTrue("never hopeless", chance(stance(Stance.PEACE)) >= 5);
    }

    /** Peace after paying lasts: not the same war again. */
    public void testPeaceLasts() {
        start();
        stance(this.dutch, this.tupi, Stance.WAR);
        grudge(1040);
        assertTrue(carryOut(ours(stance(Stance.PEACE), gold(1000))));
        assertEquals(Stance.PEACE, this.tupi.getStance(this.dutch));
        assertEquals(Stance.PEACE, this.dutch.getStance(this.tupi));
        final int left = grudge().getValue();
        assertTrue("" + left, left <= 1040 - 250);
        assertEquals(left, grudge().getCovered());
        assertEquals(4000, this.dutch.getGold());
        assertEquals(2000, this.tupi.getGold());
        grudge(NativeRelations.WAR_ATTITUDE + 20);
        grudge().setCovered(grudge().getValue());
        assertEquals("Not for what was paid for", Stance.PEACE,
            NativeRelations.getStance(this.tupi, this.dutch));
        NativeRelations.csDeed(this.tupi, this.dutch, 1, NativeDeed.LAND,
                               new ChangeSet());
        assertEquals("but for something new", Stance.WAR,
            NativeRelations.getStance(this.tupi, this.dutch));
        // What wears off is not covered any more
        grudge(50);
        assertEquals(50, grudge().getCovered());
        this.tupi.csChangeStance(Stance.WAR, this.dutch, true, new ChangeSet());
        assertEquals("A new war", 0, grudge().getCovered());
    }

    /** Nothing else buys off a grudge. */
    public void testGiftDoesNotTouchGrudge() {
        start();
        grudge(400);
        assertTrue(carryOut(ours(gold(1000))));
        assertEquals(400, grudge().getValue());
        assertEquals("But they always take it", 100, chance(gold(1000)));
    }

    public void testFirstPeace() {
        start();
        stance(this.dutch, this.tupi, Stance.WAR);
        final DiplomaticTrade dt = ours(stance(Stance.ALLIANCE));
        assertEquals(0, NativeDiplomacy.getChance(dt));
        assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.war", dt.getReply());
        assertEquals(0, chance(border()));
        assertTrue("With a peace it is possible",
            chance(stance(Stance.PEACE), border()) > 0);
    }

    /** Goods go between the settlements, and are part of the price. */
    public void testGoods() {
        start();
        stance(this.dutch, this.tupi, Stance.WAR);
        grudge(1040);
        final GoodsType cloth = spec().getGoodsType("model.goods.cloth");
        this.colony.addGoods(cloth, 100);
        final TradeItem item = goods(this.dutch, this.tupi, this.colony,
                                     "model.goods.cloth", 80);
        assertNull(ours(item).checkRemoteItems());
        assertTrue(chance(stance(Stance.PEACE), item)
            > chance(stance(Stance.PEACE)));
        assertTrue(carryOut(ours(stance(Stance.PEACE), item)));
        assertEquals(20, this.colony.getGoodsCount(cloth));
        assertEquals(80, this.village.getGoodsCount(cloth));
        assertFalse("There is no more", carryOut(ours(goods(this.dutch,
                        this.tupi, this.colony, "model.goods.cloth", 80))));
        assertEquals(20, this.colony.getGoodsCount(cloth));
    }

    /** They give what they can spare, at a price. */
    public void testAskGoods() {
        start();
        attitude(Tension.Level.HAPPY);
        final String cotton = "model.goods.cotton";
        final DiplomaticTrade dt = ours(gold(1000), goods(this.tupi, this.dutch,
                this.village, cotton, 50));
        assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.cannotSpare", dt.getReply());
        this.village.addGoods(spec().getGoodsType(cotton), 200);
        assertEquals(95, NativeDiplomacy.getChance(dt));
        assertEquals("Not for nothing", 0, chance(goods(this.tupi, this.dutch,
                    this.village, cotton, 50)));
        attitude(Tension.Level.HATEFUL);
        assertEquals("Nor with those they hate", 0, NativeDiplomacy.getChance(dt));
        attitude(Tension.Level.HAPPY);
        assertTrue(carryOut(dt));
        assertEquals(50, this.colony.getGoodsCount(spec().getGoodsType(cotton)));
        assertEquals(150, this.village.getGoodsCount(spec().getGoodsType(cotton)));
        // Not from somewhere else
        final IndianSettlement far = new FreeColTestCase
            .IndianSettlementBuilder(this.game).player(this.tupi)
            .settlementTile(this.game.getMap().getTile(5, 2)).build();
        far.addGoods(spec().getGoodsType(cotton), 200);
        assertEquals(0, chance(gold(1000), goods(this.tupi, this.dutch, far,
                                                 cotton, 50)));
        // Nor twice the same
        assertNotNull(ours(goods(this.tupi, this.dutch, this.village, cotton, 90),
                goods(this.tupi, this.dutch, this.village, cotton, 90))
            .checkRemoteItems());
    }


    // Alliance

    public void testAlliance() {
        start();
        attitude(Tension.Level.HAPPY);
        assertEquals(40, chance(stance(Stance.ALLIANCE)));
        attitude(Tension.Level.CONTENT);
        assertEquals(15, chance(stance(Stance.ALLIANCE)));
        attitude(Tension.Level.DISPLEASED);
        assertEquals(3, chance(stance(Stance.ALLIANCE)));
        attitude(Tension.Level.ANGRY);
        assertEquals("Not for all the gold", 0,
            chance(stance(Stance.ALLIANCE), gold(5000)));
        attitude(Tension.Level.HAPPY);
        assertEquals(60, chance(stance(Stance.ALLIANCE), gold(5000)));
        stance(this.dutch, this.french, Stance.WAR);
        stance(this.tupi, this.french, Stance.WAR);
        assertEquals("The same enemy", 60, chance(stance(Stance.ALLIANCE)));
        assertTrue(carryOut(ours(stance(Stance.ALLIANCE))));
        assertEquals(this.dutch, this.tupi.getEuropeanAlly());
        assertEquals("For free when happy", 0, InciteTradeItem.inciteCost(
                this.tupi, this.dutch, this.french));
    }

    public void testOneAlly() {
        start();
        attitude(Tension.Level.HAPPY);
        stance(this.tupi, this.french, Stance.ALLIANCE);
        final DiplomaticTrade dt = ours(stance(Stance.ALLIANCE));
        assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.taken", dt.getReply());
        assertFalse("Not by a trick either", carryOut(dt));
        assertEquals(Stance.PEACE, this.tupi.getStance(this.dutch));
    }

    /** An ally that is attacked: everybody that knows both hears it. */
    public void testBreakAlliance() {
        start();
        stance(this.dutch, this.tupi, Stance.ALLIANCE);
        final int before = NativeRelations.getGrudge(this.inca, this.dutch).getValue();
        this.dutch.csChangeStance(Stance.WAR, this.tupi, true, new ChangeSet());
        assertTrue(grudge().getValue() >= Tension.BREAK_ALLIANCE_BETRAYED);
        assertEquals(before + Tension.BREAK_ALLIANCE_WITNESS,
            NativeRelations.getGrudge(this.inca, this.dutch).getValue());
        stance(this.dutch, this.tupi, Stance.PEACE);
        attitude(Tension.Level.HAPPY);
        final DiplomaticTrade dt = ours(stance(Stance.ALLIANCE));
        assertFalse(NativeDiplomacy.answer(dt));
        assertEquals("nativeTalk.betrayed", dt.getReply());
    }

    /** An ally is asked first, and a refusal is worse. */
    public void testAllyIsAskedFirst() {
        start();
        final Random always = new Random(1) {
                @Override public int nextInt(int n) { return 0; }
            };
        stance(this.dutch, this.tupi, Stance.ALLIANCE);
        attitude(Tension.Level.DISPLEASED);
        stance(this.tupi, this.french, Stance.WAR);
        this.dutch.setAI(true);
        final int before = grudge().getValue();
        NativeHelp.csMaybeAsk(this.tupi, always, new ChangeSet());
        assertTrue("Though displeased", NativeHelp.isPending(this.dutch, this.tupi));
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.french, false);
        assertEquals(before + NativeHelp.REFUSED_BY_ALLY, grudge().getValue());
        assertEquals("It stays an alliance", Stance.ALLIANCE,
            this.tupi.getStance(this.dutch));
    }

    /** Only angry villages raid an ally, a third of the usual. */
    public void testRaidOnAlly() {
        start();
        for (Tension.Level level : Tension.Level.values()) {
            this.village.setAlarm(this.dutch, new Tension(level.getLimit()));
            stance(this.dutch, this.tupi, Stance.PEACE);
            final int usual = NativeRelations.getChance(this.village, this.dutch,
                                                        Effect.RAID);
            stance(this.dutch, this.tupi, Stance.ALLIANCE);
            assertEquals("" + level, (level.compareTo(Tension.Level.ANGRY) < 0)
                ? 0 : usual / 3, NativeRelations.getChance(this.village,
                    this.dutch, Effect.RAID));
        }
    }


    // Borders

    public void testBorder() throws Exception {
        start();
        attitude(Tension.Level.HAPPY);
        assertEquals(80, chance(border()));
        attitude(Tension.Level.DISPLEASED);
        assertEquals(60, chance(border()));
        attitude(Tension.Level.ANGRY);
        assertEquals(30, chance(border()));
        assertTrue(carryOut(ours(border())));
        assertTrue(this.dutch.hasBorderAgreement(this.tupi));
        assertTrue(this.tupi.hasBorderAgreement(this.dutch));
        assertFalse("Once", border().isValid());
        for (ServerPlayer p : Arrays.asList(this.dutch, this.tupi)) {
            final String xml = p.serialize();
            p.setBorderAgreements(null);
            assertEquals("", p.getBorderAgreements());
            try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(xml))) {
                xr.nextTag();
                p.readFromXML(xr);
            }
        }
        assertTrue(this.dutch.hasBorderAgreement(this.tupi));
        assertTrue(this.tupi.hasBorderAgreement(this.dutch));
        this.dutch.csChangeStance(Stance.WAR, this.tupi, true, new ChangeSet());
        assertFalse("War ends it", this.dutch.hasBorderAgreement(this.tupi));
        assertFalse(this.tupi.hasBorderAgreement(this.dutch));
    }

    public void testBorderEffect() {
        start();
        this.village.setAlarm(this.dutch,
            new Tension(Tension.Level.HATEFUL.getLimit()));
        final int raid = NativeRelations.getChance(this.village, this.dutch,
                                                   Effect.RAID);
        assertTrue(raid > 0);
        carryOut(ours(border()));
        assertEquals(raid * 3 / 4, NativeRelations.getChance(this.village,
                this.dutch, Effect.RAID));
    }

    /** Which places are too near, and what it costs to settle there. */
    public void testBorderTrouble() {
        start();
        final Tile near = this.game.getMap().getTile(5, 11),
            far = this.game.getMap().getTile(15, 12);
        assertTrue(near.getDistanceTo(this.village.getTile())
            <= Player.BORDER_DISTANCE);
        assertTrue(this.dutch.getBorderTrouble(near).isEmpty());
        carryOut(ours(border()));
        assertEquals(Collections.singletonList(this.tupi),
                     this.dutch.getBorderTrouble(near));
        assertTrue(this.dutch.getBorderTrouble(far).isEmpty());
        assertTrue(this.french.getBorderTrouble(near).isEmpty());

        final int before = grudge().getValue(),
            others = NativeRelations.getGrudge(this.inca, this.dutch).getValue();
        near.changeOwnership(this.dutch, null);
        final Unit settler = new ServerUnit(this.game, near, this.dutch,
            spec().getUnitType("model.unit.freeColonist"));
        ServerTestHelper.getInGameController().buildSettlement(this.dutch,
            settler, "Te dichtbij");
        assertNotNull(near.getColony());
        assertFalse(this.dutch.hasBorderAgreement(this.tupi));
        assertTrue(grudge().getValue() >= before + Tension.BREAK_BORDER);
        assertEquals(others + Tension.BREAK_BORDER_WITNESS,
            NativeRelations.getGrudge(this.inca, this.dutch).getValue());
    }

    public void testClaimBreaksBorder() {
        start();
        Tile tile = null;
        for (Tile t : this.village.getTile().getSurroundingTiles(1)) {
            if (this.tupi.owns(t)) tile = t;
        }
        assertNotNull(tile);
        final Unit unit = new ServerUnit(this.game, tile, this.dutch,
            spec().getUnitType("model.unit.freeColonist"));
        carryOut(ours(border()));
        ServerTestHelper.getInGameController().claimLand(this.dutch, tile, null,
            this.dutch.getLandPrice(tile));
        assertFalse(this.dutch.hasBorderAgreement(this.tupi));
        assertNotNull(unit);
    }

    public void testBorderBetweenEuropeans() {
        start();
        final DiplomaticTrade dt = deal(this.dutch, this.french,
            new BorderTradeItem(this.game, this.dutch, this.french));
        assertTrue(carryOut(dt));
        final int before = this.french.getTension(this.dutch).getValue();
        this.dutch.csBreakBorder(this.french, new ChangeSet());
        assertEquals(before + Tension.BREAK_BORDER,
            this.french.getTension(this.dutch).getValue());
        assertFalse(this.french.hasBorderAgreement(this.dutch));
    }


    // Their own proposals

    public void testProposeNothing() {
        start();
        attitude(Tension.Level.CONTENT);
        assertNull(NativeDiplomacy.propose(this.tupi, this.dutch, USUAL));
        assertNull("Not to the crown", NativeDiplomacy.propose(this.tupi,
                this.dutch.getREFPlayer(), USUAL));
    }

    public void testProposePeace() {
        start();
        stance(this.dutch, this.tupi, Stance.WAR);
        grudge(200);
        this.village.addGoods(spec().getGoodsType("model.goods.cotton"), 200);
        for (Unit u : this.village.getUnitList().subList(0, 3)) {
            u.changeRole(spec().getRole("model.role.armedBrave"), 1);
        }
        final int fighters = NativeDiplomacy.countFighters(this.tupi);
        assertEquals(3, fighters);
        mood(1, 60);
        // It goes well: who wants peace pays for it
        DiplomaticTrade dt = NativeDiplomacy.propose(this.tupi, this.dutch, USUAL);
        assertNotNull(dt);
        assertEquals(Stance.PEACE, dt.getStance());
        assertTrue(dt.getItemsGivenBy(this.dutch).size() > 0);
        // It goes badly: they pay
        for (int i = 0; i <= fighters; i++) {
            new ServerUnit(this.game, this.colony.getTile(), this.dutch,
                spec().getUnitType("model.unit.veteranSoldier"),
                spec().getRole("model.role.soldier"));
        }
        dt = NativeDiplomacy.propose(this.tupi, this.dutch, USUAL);
        assertNotNull(dt);
        assertEquals(1, dt.getGoodsGivenBy(this.tupi).size());
        assertNull(dt.checkRemoteItems());
        assertTrue(carryOut(dt));
        assertTrue(this.colony.getGoodsCount(
                spec().getGoodsType("model.goods.cotton")) > 0);
    }

    public void testProposeOthers() {
        start();
        this.tupi.setTension(this.dutch,
            new Tension(Tension.Level.DISPLEASED.getLimit()));
        this.colony.getTile().setExplored(this.tupi, true);
        this.colony.getTile().seeTile(this.tupi);
        mood(1, 20);
        this.tupi.setTension(this.dutch,
            new Tension(Tension.Level.DISPLEASED.getLimit()));
        DiplomaticTrade dt = NativeDiplomacy.propose(this.tupi, this.dutch, USUAL);
        assertNotNull("A growing neighbour", dt);
        assertTrue(dt.getItems().get(0) instanceof BorderTradeItem);
        attitude(Tension.Level.HAPPY);
        stance(this.tupi, this.french, Stance.WAR);
        dt = NativeDiplomacy.propose(this.tupi, this.dutch, USUAL);
        assertNotNull("An enemy", dt);
        assertEquals(Stance.ALLIANCE, dt.getStance());
    }

    /** One messenger, then nobody for some time, also after loading. */
    public void testProposeTreaty() {
        start();
        this.dutch.setAI(false);
        final InGameController igc = ServerTestHelper.getInGameController();
        assertTrue(igc.offerPeace(this.tupi, this.dutch, deal(this.tupi,
                    this.dutch, border())));
        assertFalse("One native nation in a turn", igc.offerPeace(this.inca,
                this.dutch, deal(this.inca, this.dutch, new BorderTradeItem(
                        this.game, this.inca, this.dutch))));
        assertTrue("others can still write", igc.offerPeace(this.french,
                this.dutch, deal(this.french, this.dutch, new BorderTradeItem(
                        this.game, this.french, this.dutch))));
    }

    /** From proposal to answer, by way of the computer player. */
    public void testComputerAnswers() {
        start();
        attitude(Tension.Level.CONTENT);
        final NativeAIPlayer ai = (NativeAIPlayer)ServerTestHelper.getServer()
            .getAIPlayer(this.tupi);
        mood(1, 80);
        assertEquals(TradeStatus.ACCEPT_TRADE,
                     ai.acceptDiplomaticTrade(ours(border())));
        mood(81, 100);
        assertEquals(TradeStatus.REJECT_TRADE,
                     ai.acceptDiplomaticTrade(ours(border())));
        assertEquals(TradeStatus.REJECT_TRADE, ai.acceptDiplomaticTrade(
                deal(this.inca, this.tupi, gold(1))));
    }

    private EuropeanAIPlayer computer(ServerPlayer player) {
        return (EuropeanAIPlayer)ServerTestHelper.getServer().getAIPlayer(player);
    }

    /** What the tribe brings is welcome, what it asks has its limits. */
    public void testComputerJudges() {
        start();
        final EuropeanAIPlayer ai = computer(this.dutch);
        this.village.addGoods(spec().getGoodsType("model.goods.cotton"), 200);
        assertEquals(TradeStatus.ACCEPT_TRADE, ai.acceptDiplomaticTrade(
                deal(this.tupi, this.dutch, border(), goods(this.tupi, this.dutch,
                        this.village, "model.goods.cotton", 100),
                    new GoldTradeItem(this.game, this.tupi, this.dutch, 500))));
        assertEquals(TradeStatus.REJECT_TRADE, ai.acceptDiplomaticTrade(
                deal(this.tupi, this.dutch, border(), gold(1000))));
        assertEquals("Not two at the same time", TradeStatus.REJECT_TRADE,
            ai.acceptDiplomaticTrade(deal(this.inca, this.dutch,
                    goods(this.inca, this.dutch, this.village,
                          "model.goods.cotton", 10))));
    }

    /** A computer player at war looks for natives near its enemy. */
    public void testComputerBuysWar() {
        start();
        attitude(Tension.Level.CONTENT);
        final EuropeanAIPlayer ai = computer(this.dutch);
        assertNull("At peace", ai.makeWarProposal(this.tupi));
        stance(this.dutch, this.french, Stance.WAR);
        assertNull("Not near them", ai.makeWarProposal(this.tupi));
        readyForWar();
        this.dutch.setGold(100);
        assertNull("Too dear", ai.makeWarProposal(this.tupi));
        this.dutch.setGold(5000);
        final DiplomaticTrade dt = ai.makeWarProposal(this.tupi);
        assertNotNull(dt);
        assertEquals(this.french, dt.getVictim());
        assertTrue("" + dt.getGoldGivenBy(this.dutch),
                   dt.getGoldGivenBy(this.dutch) >= 400);
        assertTrue(NativeDiplomacy.getChance(dt) >= 60);
        carryOut(dt);
        assertTrue(this.tupi.atWarWith(this.french));
        assertNull("Once is enough", ai.makeWarProposal(this.tupi));
    }

    /** A village of the Inca near the colony of the Dutch. */
    private void neighbours() {
        final IndianSettlement is = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.inca).settlementTile(this.game.getMap().getTile(8, 11))
            .initialBravesInCamp(5).build();
        is.setContacted(this.dutch);
        is.getTile().setExplored(this.dutch, true);
        this.tupi.exploreTiles(new java.util.HashSet<>(Arrays.asList(is.getTile())));
    }

    /** A war of others is bad for trade: now and then a computer mediates. */
    public void testComputerMediates() {
        start();
        neighbours();
        final EuropeanAIPlayer ai = computer(this.dutch);
        for (int i = 0; i < 50; i++) assertNull("No war", ai.makeMediation(this.tupi));
        this.tupi.csChangeStance(Stance.WAR, this.inca, true, new ChangeSet());
        int n = 0;
        final int turns = 200;
        for (int i = 0; i < turns; i++) {
            final DiplomaticTrade dt = ai.makeMediation(this.tupi);
            if (dt == null) continue;
            n++;
            assertNull(dt.checkRemoteItems());
            assertTrue("" + dt.getGoldGivenBy(this.dutch),
                       dt.getGoldGivenBy(this.dutch) <= 300);
            assertTrue(dt.getItems().stream().anyMatch(ti ->
                    ti instanceof net.sf.freecol.common.model.MediateTradeItem));
        }
        assertTrue("" + n, n > turns / 8 && n < turns / 2);
        stance(this.dutch, this.inca, Stance.WAR);
        for (int i = 0; i < 50; i++) assertNull("Not in his own war",
                                                ai.makeMediation(this.tupi));
    }

    /** A nation that is a nuisance: a computer lets others deal with it. */
    public void testComputerIncitesTribe() {
        start();
        neighbours();
        attitude(Tension.Level.CONTENT);
        for (int i = 0; i < 6; i++) {
            final Unit u = new ServerUnit(this.game, this.village, this.tupi,
                spec().getUnitType("model.unit.brave"));
            u.setHomeIndianSettlement(this.village);
            this.village.addOwnedUnit(u);
        }
        final EuropeanAIPlayer ai = computer(this.dutch);
        for (int i = 0; i < 50; i++) assertNull("No nuisance",
                                                ai.makeWarProposal(this.tupi));
        this.inca.setTension(this.dutch, new Tension(Tension.Level.ANGRY.getLimit()));
        DiplomaticTrade dt = null;
        for (int i = 0; i < 50 && dt == null; i++) dt = ai.makeWarProposal(this.tupi);
        assertNotNull(dt);
        assertEquals(this.inca, dt.getVictim());
        carryOut(dt);
        assertTrue(this.tupi.atWarWith(this.inca));
    }

    /** They keep to the border, but not everywhere. */
    public void testComputerKeepsBorder() {
        start();
        final EuropeanAIPlayer ai = computer(this.dutch);
        final Tile near = this.game.getMap().getTile(5, 11);
        assertFalse(ai.keepsOff(near, true));
        carryOut(ours(border()));
        final boolean keeps = ai.keepsOff(near, true);
        for (int i = 0; i < 20; i++) {
            this.game.setTurn(this.game.getTurn().next());
            assertEquals("No new chance", keeps, ai.keepsOff(near, true));
        }
        int kept = 0, all = 0;
        for (Player p : this.game.getLivePlayerList(this.dutch)) {
            if (p.isIndian()) this.dutch.setBorderAgreement(p, true);
        }
        for (int x = 0; x < this.game.getMap().getWidth(); x++) {
            for (int y = 0; y < this.game.getMap().getHeight(); y++) {
                final Tile t = this.game.getMap().getTile(x, y);
                for (Player p : this.game.getLiveNativePlayerList()) {
                    t.setOwner(p);
                    all++;
                    if (ai.keepsOff(t, false)) kept++;
                }
            }
        }
        final int percent = 100 * kept / all;
        assertTrue("" + percent, percent >= 65 && percent < 100);
    }

    /** A war on a third for a price, only against Europeans. */
    public void testIncite() {
        start();
        attitude(Tension.Level.CONTENT);
        readyForWar();
        final TradeItem war = new InciteTradeItem(this.game, this.tupi,
                                                  this.dutch, this.french);
        final int cost = InciteTradeItem.inciteCost(this.tupi, this.dutch,
                                                    this.french);
        assertTrue("" + cost, cost > 0 && cost <= InciteTradeItem.INCITE_MAX_PRICE);
        this.dutch.setGold(2 * cost);
        assertEquals("A fair price", 75, chance(war, gold(cost)));
        assertEquals(95, chance(war, gold(2 * cost)));
        assertEquals(0, chance(war));
        this.tupi.setStance(this.french, Stance.UNCONTACTED);
        this.french.setStance(this.tupi, Stance.UNCONTACTED);
        assertEquals(0, chance(war, gold(cost)));
    }

    public void testMap() {
        start();
        attitude(Tension.Level.HAPPY);
        final TradeItem map = new MapTradeItem(this.game, this.tupi, this.dutch);
        final int cost = MapTradeItem.getGiverCost(this.tupi);
        assertEquals(75, chance(map, gold(cost)));
        assertEquals(0, chance(map));
    }

    /** What only the debug mode shows. */
    public void testExplain() {
        start();
        final String s = NativeDiplomacy.explain(this.tupi, this.dutch);
        assertFalse(s, s.contains("%peace%"));
        assertNotNull(StringTemplate.key("nativeTalk.no"));
    }
}
