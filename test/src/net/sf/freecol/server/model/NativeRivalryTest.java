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
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.io.FreeColXMLWriter.WriteScope;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.MediateTradeItem;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.NativeAim.Goal;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.Message;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.ai.mission.IndianRaidMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.model.NativeRivalry.Pact;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Native nations among each other (alpha 10). */
public class NativeRivalryTest extends FreeColTestCase {

    /** Always the last possibility, so never the special case; wins. */
    private static final Random USUAL = new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) { return n - 1; }
        };

    /** Always the first possibility. */
    private static final Random FIRST = new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) { return 0; }
        };

    /** The first one, except of so many. */
    private static Random except(final int... these) {
        return new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) {
                for (int i : these) if (n == i) return n - 1;
                return 0;
            }
        };
    }

    private ServerGame game;
    private ServerPlayer dutch, french, tupi, inca, sioux;
    private IndianSettlement capital, village, theirs;
    private NativeAIPlayer ai;


    private void start() { start(9); }

    private void start(int braves) { start(braves, braves); }

    /** Two of the Tupi, one of the Inca four tiles from the second one. */
    private void start(int braves, int others) {
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.inca = getServerPlayer(this.game, "model.nation.inca");
        this.sioux = getServerPlayer(this.game, "model.nation.sioux");
        this.capital = village(this.tupi, 5, 5, braves);
        this.capital.setCapital(true);
        this.village = village(this.tupi, 5, 10, braves);
        this.theirs = village(this.inca, 9, 10, others);
        this.theirs.setCapital(true);
        for (Player p : Arrays.asList(this.dutch, this.french, this.tupi, this.inca)) {
            for (Player q : Arrays.asList(this.dutch, this.french, this.tupi, this.inca)) {
                if (p != q) p.setStance(q, Stance.PEACE);
            }
        }
        for (Player p : new Player[] { this.dutch, this.french }) {
            for (IndianSettlement is : Arrays.asList(this.capital, this.village,
                                                     this.theirs)) is.setContacted(p);
        }
        know(this.tupi, this.theirs);
        know(this.inca, this.village);
        know(this.inca, this.capital);
        final AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        this.ai = (NativeAIPlayer)aiMain.getAIPlayer(this.tupi);
        this.game.setCurrentPlayer(this.tupi);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(Player owner, int x, int y, int braves) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(this.game.getMap().getTile(x, y))
            .initialBravesInCamp(braves).build();
        ret.setName(owner.getNation().getSuffix() + x + "_" + y);
        for (Unit u : ret.getUnitList()) u.setHomeIndianSettlement(ret);
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        return ret;
    }

    private static void know(ServerPlayer p, IndianSettlement is) {
        p.exploreTiles(new HashSet<>(Arrays.asList(is.getTile())));
        is.getTile().seeTile(p);
    }

    private static void stance(Player p, Player q, Stance stance) {
        p.setStance(q, stance);
        q.setStance(p, stance);
    }

    private void war(ServerPlayer p, Player q) {
        assertTrue(p.csChangeStance(Stance.WAR, q, true, new ChangeSet()));
    }

    private static void mood(Player p, Player q, Tension.Level level) {
        for (IndianSettlement is : p.getIndianSettlementList()) {
            is.setAlarm(q, new Tension(level.getLimit()));
        }
        p.setTension(q, new Tension(level.getLimit()));
    }

    private static Grudge grudge(Player p, Player q) {
        return NativeRelations.getGrudge(p, q);
    }

    private static void grudge(Player p, Player q, int value) {
        NativeRelations.csDeed(p, q, value - grudge(p, q).getValue(),
                               NativeDeed.KILLED, new ChangeSet());
        assertEquals(value, grudge(p, q).getValue());
    }

    private int now() { return this.game.getTurn().getNumber(); }

    private void nextTurn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Player p : this.game.getLiveNativePlayerList()) {
            for (Unit u : p.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
        }
    }

    /** Give tiles near the second village of the Tupi to somebody. */
    private int take(Player p, int n) {
        int ret = 0;
        for (Tile t : this.village.getTile().getSurroundingTiles(1, 2)) {
            if (ret >= n) break;
            t.changeOwnership(p, this.theirs);
            ret++;
        }
        return ret;
    }

    /** Nobody owns any land. */
    private void free() {
        for (Tile t : this.game.getMap().getTileList(t -> !t.hasSettlement())) {
            t.changeOwnership(null, null);
        }
    }

    private Unit brave(ServerPlayer owner, IndianSettlement home, int x, int y) {
        final Unit u = new ServerUnit(this.game, this.game.getMap().getTile(x, y),
            owner, spec().getUnitType("model.unit.brave"));
        u.setHomeIndianSettlement(home);
        home.addOwnedUnit(u);
        owner.exploreForUnit(u);
        return u;
    }

    private Unit warrior(ServerPlayer owner, IndianSettlement home, Tile tile) {
        final Unit u = new ServerUnit(this.game, tile, owner,
            spec().getUnitType("model.unit.brave"),
            spec().getRole("model.role.nativeDragoon"));
        u.setHomeIndianSettlement(home);
        home.addOwnedUnit(u);
        owner.exploreForUnit(u);
        return u;
    }

    private ChangeSet attack(Unit attacker, IndianSettlement is, Random random) {
        final ChangeSet cs = new ChangeSet();
        attacker.setMovesLeft(attacker.getInitialMovesLeft());
        final Unit defender = is.getTile().getDefendingUnit(attacker);
        final List<CombatEffectType> crs = this.game.getCombatModel()
            .generateAttackResult(random, attacker, defender).getEffects();
        ((ServerPlayer)attacker.getOwner()).csCombat(attacker, defender, crs,
                                                     random, cs);
        return cs;
    }

    private ChangeSet destroy(IndianSettlement is, Unit u) {
        ChangeSet cs = null;
        for (int i = 0; i < 50 && !is.isDisposed(); i++) cs = attack(u, is, USUAL);
        assertTrue(is.isDisposed());
        return cs;
    }

    private static String sent(ChangeSet cs, ServerPlayer p) {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw, WriteScope.toClient(p))) {
            final Message m = cs.build(p);
            if (m != null) m.toXML(xw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sw.toString();
    }

    private static int count(String text, String part) {
        int ret = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) ret++;
        return ret;
    }


    // In each other's way

    /** Ten for each tile, up to a limit, and more for hunters. */
    public void testHindrance() {
        start();
        free();
        assertEquals(0, NativeRivalry.getHindrance(this.tupi, this.inca));
        assertTrue(NativeRivalry.getHindrances(this.tupi).isEmpty());
        assertEquals(5, take(this.inca, 5));
        assertEquals(5 * NativeRivalry.TILE,
                     NativeRivalry.getHindrance(this.tupi, this.inca));
        assertEquals("the other has no trouble", 0,
                     NativeRivalry.getHindrance(this.inca, this.tupi));
        take(this.dutch, 3);
        assertEquals("Europeans are another matter", 2 * NativeRivalry.TILE,
                     NativeRivalry.getHindrance(this.tupi, this.inca));
        assertFalse(NativeRivalry.getHindrances(this.tupi).containsKey(this.dutch));

        for (IndianSettlement is : Arrays.asList(this.capital, this.village)) {
            for (Tile t : is.getTile().getSurroundingTiles(1, 2)) {
                if (!t.hasSettlement()) t.changeOwnership(this.inca, this.theirs);
            }
        }
        assertEquals("there is a limit", NativeRivalry.HINDRANCE_MAX,
                     NativeRivalry.getHindrance(this.tupi, this.inca));
        this.tupi.setBorderAgreement(this.inca, true);
        final int border = NativeRivalry.getHindrance(this.tupi, this.inca);
        assertEquals(NativeRivalry.HINDRANCE_MAX * NativeRelations.BORDER_LAND
            / 100, border);
        this.tupi.setBorderAgreement(this.inca, false);

        final IndianSettlement camp = village(this.sioux, 14, 4, 3);
        assertTrue(NativeCharacter.of(this.sioux) == NativeCharacter.NOMAD
            || NativeCharacter.of(this.sioux) == NativeCharacter.FUR_TRADER);
        for (Tile t : camp.getTile().getSurroundingTiles(1, 2)) {
            if (!t.hasSettlement()) t.changeOwnership(null, null);
        }
        camp.getTile().getNeighbourOrNull(Direction.S)
            .changeOwnership(this.inca, this.theirs);
        assertEquals("hunters need more", 3 * NativeRivalry.TILE / 2,
                     NativeRivalry.getHindrance(this.sioux, this.inca));
        for (Tile t : camp.getTile().getSurroundingTiles(1, 2)) {
            if (!t.hasSettlement()) t.changeOwnership(this.inca, this.theirs);
        }
        assertEquals("but not more than that", NativeRivalry.HINDRANCE_MAX,
                     NativeRivalry.getHindrance(this.sioux, this.inca));
        assertTrue("land alone makes nobody angry", new Tension(Tension
                .fromAttitude(NativeRivalry.HINDRANCE_MAX)).getLevel()
            == Tension.Level.DISPLEASED);
    }

    /** It grows slowly, and goes away as slowly. */
    public void testHindranceGrows() {
        start();
        free();
        for (int i = 0; i < 5; i++) {
            NativeRelations.csTurn(this.tupi, new ChangeSet());
            nextTurn();
        }
        assertEquals("no trouble", 0, NativeRelations.getAttitude(this.tupi, this.inca));
        take(this.inca, 7);
        final int target = NativeRivalry.getHindrance(this.tupi, this.inca);
        assertEquals(7 * NativeRivalry.TILE, target);
        NativeRelations.csTurn(this.tupi, new ChangeSet());
        final int first = NativeRelations.getAttitude(this.tupi, this.inca);
        assertTrue("" + first, first > 0 && first < target / 2);
        for (int i = 0; i < 150; i++) {
            nextTurn();
            NativeRelations.csTurn(this.tupi, new ChangeSet());
        }
        assertEquals(target, NativeRelations.getAttitude(this.tupi, this.inca));
        assertEquals("the villages feel the same", target,
                     NativeRelations.getAttitude(this.capital, this.inca));
        assertEquals(Tension.fromAttitude(target),
                     this.tupi.getTension(this.inca).getValue());
        free();
        for (int i = 0; i < 150; i++) {
            nextTurn();
            NativeRelations.csTurn(this.tupi, new ChangeSet());
        }
        assertEquals(0, NativeRelations.getAttitude(this.tupi, this.inca));
    }

    /** Barter makes for a better understanding, for twenty turns. */
    public void testBarter() {
        start();
        grudge(this.tupi, this.inca, 400);
        grudge(this.inca, this.tupi, 400);
        final AbstractGoods cotton = new AbstractGoods(
                spec().getGoodsType("model.goods.cotton"), 100),
            furs = new AbstractGoods(spec().getGoodsType("model.goods.furs"), 100);
        NativeRivalry.bartered(this.village, this.capital, cotton, furs);
        assertEquals(400, NativeRelations.getAttitude(this.tupi, this.inca));
        NativeRivalry.bartered(this.village, this.theirs, cotton, furs);
        final int a = NativeRelations.getAttitude(this.village, this.inca),
            b = NativeRelations.getAttitude(this.theirs, this.tupi);
        assertTrue("" + a, a < 400);
        assertTrue("" + b, b < 400);
        for (int i = 0; i < 21; i++) {
            nextTurn();
            NativeRelations.csTurn(this.tupi, new ChangeSet());
        }
        assertEquals("all gone", grudge(this.tupi, this.inca).getValue(),
            NativeRelations.getAttitude(this.village, this.inca)
                - grudge(this.tupi, this.inca).getHindrance().getLoad());
    }


    /** A feud lasts longer than a grudge against a European. */
    public void testFeud() {
        start();
        grudge(this.tupi, this.inca, 300);
        grudge(this.tupi, this.dutch, 300);
        for (int i = 0; i < 20; i++) {
            NativeRelations.csTurn(this.tupi, new ChangeSet());
            nextTurn();
        }
        final int tribe = 300 - grudge(this.tupi, this.inca).getValue(),
            european = 300 - grudge(this.tupi, this.dutch).getValue();
        assertTrue(tribe + " " + european, tribe > 0 && tribe < european);
        war(this.tupi, this.inca);
        final int before = grudge(this.tupi, this.inca).getValue();
        NativeRelations.csTurn(this.tupi, new ChangeSet());
        assertTrue("faster in a war", before - grudge(this.tupi, this.inca)
            .getValue() >= 2);

        // Nobody remembers a trifle for ever, not even warriors
        stance(this.tupi, this.inca, Stance.PEACE);
        final Grudge small = new Grudge();
        small.add(NativeDeed.HUNT, now(), 50);
        assertEquals(50, small.getValue());
        for (int i = 0; i < 50; i++) small.fade(10);
        assertEquals(0, small.getValue());
    }


    // Quarrels

    /** One is chased away, and both hold it against each other. */
    public void testQuarrel() {
        start();
        final Unit stranger = brave(this.tupi, this.village, 7, 10),
            local = brave(this.inca, this.theirs, 8, 10);
        final Tile from = stranger.getTile();
        from.changeOwnership(this.inca, this.theirs);
        this.game.getMap().getTile(6, 10).changeOwnership(null, null);
        final ChangeSet cs = new ChangeSet();
        NativeRivalry.csQuarrel(stranger, local, USUAL, cs);
        assertFalse(stranger.isDisposed() || local.isDisposed());
        assertNotSame(from, stranger.getTile());
        assertFalse(this.inca.owns(stranger.getTile()));
        assertEquals(0, stranger.getMovesLeft());
        assertEquals(NativeRivalry.QUARREL_GRUDGE, grudge(this.tupi, this.inca).getValue());
        assertEquals(NativeRivalry.QUARREL_GRUDGE, grudge(this.inca, this.tupi).getValue());
        assertEquals(NativeDeed.HUNT, grudge(this.inca, this.tupi).getWorst());
        assertFalse("nobody saw it", sent(cs, this.dutch).contains("nativeRivalry"));
    }

    /** Now and then somebody dies, and that weighs more. */
    public void testDeadlyQuarrel() {
        start();
        final Unit stranger = brave(this.tupi, this.village, 7, 10),
            local = brave(this.inca, this.theirs, 8, 10);
        // Who sees it, hears of it
        this.dutch.exploreForUnit(new ServerUnit(this.game,
                this.game.getMap().getTile(7, 11), this.dutch,
                spec().getUnitType("model.unit.freeColonist")));
        this.dutch.invalidateCanSeeTiles();
        ChangeSet cs = new ChangeSet();
        NativeRivalry.csQuarrel(stranger, local, except(2), cs);
        assertTrue(stranger.isDisposed());
        assertFalse(local.isDisposed());
        assertEquals(NativeRivalry.DEATH_GRUDGE, grudge(this.tupi, this.inca).getValue());
        assertEquals(NativeRivalry.QUARREL_GRUDGE, grudge(this.inca, this.tupi).getValue());
        assertTrue(sent(cs, this.dutch).contains("nativeRivalry.quarrel.dead"));
        assertFalse(sent(cs, this.french).contains("nativeRivalry"));

        final Unit second = brave(this.tupi, this.village, 7, 10);
        NativeRivalry.csQuarrel(second, local, FIRST, new ChangeSet());
        assertTrue("or the other", local.isDisposed());
        assertFalse(second.isDisposed());
    }

    /** A village with hardly anybody left loses nobody. */
    public void testFewPeople() {
        start(1);
        final Unit stranger = brave(this.tupi, this.village, 7, 10),
            local = brave(this.inca, this.theirs, 8, 10);
        NativeRivalry.csQuarrel(stranger, local, FIRST, new ChangeSet());
        assertFalse(stranger.isDisposed() || local.isDisposed());
    }

    /** The wrong ones get the blame, one in ten times. */
    public void testBlame() {
        start();
        final IndianSettlement camp = village(this.sioux, 12, 10, 3);
        stance(this.sioux, this.inca, Stance.PEACE);
        stance(this.sioux, this.tupi, Stance.PEACE);
        final Unit stranger = brave(this.tupi, this.village, 7, 10),
            local = brave(this.inca, this.theirs, 8, 10);
        NativeRivalry.csQuarrel(stranger, local, except(4), new ChangeSet());
        assertEquals(0, grudge(this.inca, this.tupi).getValue());
        assertEquals(NativeRivalry.QUARREL_GRUDGE,
                     grudge(this.inca, this.sioux).getValue());
        assertEquals(NativeRivalry.QUARREL_GRUDGE,
                     grudge(this.tupi, this.inca).getValue());
        assertEquals(0, grudge(this.sioux, this.inca).getValue());
        assertFalse(camp.isDisposed());
    }

    private int quarrels(Unit stranger, Tile tile, int roll) {
        final int before = grudge(this.tupi, this.inca).getValue();
        stranger.setLocation(tile);
        NativeRivalry.csQuarrels(this.tupi, new Random(1) {
                @Override public int nextInt(int n) {
                    return (n == 100) ? roll : n - 1;
                }
            }, new ChangeSet());
        return (grudge(this.tupi, this.inca).getValue() - before)
            / NativeRivalry.QUARREL_GRUDGE;
    }

    /** Only on the land of others, with somebody there, by the level. */
    public void testChance() {
        start();
        for (Unit u : this.tupi.getUnitSet()) {
            assertTrue(u.getLocation() instanceof IndianSettlement);
        }
        final Unit stranger = brave(this.tupi, this.village, 7, 10);
        brave(this.inca, this.theirs, 8, 10);
        final Tile tile = stranger.getTile();
        tile.changeOwnership(null, null);
        assertEquals("nobody's land", 0, quarrels(stranger, tile, 0));
        tile.changeOwnership(this.tupi, this.village);
        assertEquals("their own land", 0, quarrels(stranger, tile, 0));
        tile.changeOwnership(this.inca, this.theirs);
        final int[] chance = { 3, 6, 12, 20, 30 };
        for (Tension.Level level : Tension.Level.values()) {
            mood(this.inca, this.tupi, level);
            final int n = chance[level.ordinal()];
            assertEquals("" + level, 0, quarrels(stranger, tile, n));
            mood(this.inca, this.tupi, level);
            assertEquals("" + level, 1, quarrels(stranger, tile, n - 1));
        }
        stance(this.tupi, this.inca, Stance.ALLIANCE);
        assertEquals("not with friends", 0, quarrels(stranger, tile, 0));
        stance(this.tupi, this.inca, Stance.WAR);
        assertEquals("nor in a war", 0, quarrels(stranger, tile, 0));
        stance(this.tupi, this.inca, Stance.PEACE);
        final Tile far = this.game.getMap().getTile(16, 3);
        far.changeOwnership(this.inca, this.theirs);
        assertEquals("nobody is there", 0, quarrels(stranger, far, 0));
    }


    // What they want

    /** They can push another nation as well, but not without a reason. */
    public void testGoals() {
        start();
        assertEquals(0, (int)NativeStrategy.getWeights(this.tupi, USUAL).get(Goal.PUSH));
        assertFalse(NativeStrategy.wantsRaid(this.village, this.inca));
        mood(this.tupi, this.inca, Tension.Level.DISPLEASED);
        assertTrue(NativeStrategy.getWeights(this.tupi, USUAL).get(Goal.PUSH) > 0);
        final int barter = NativeRelations.getChance(this.village, this.inca,
            NativeRelations.Effect.BARTER);
        assertTrue(barter > 0);
        this.tupi.getAim().choose(Goal.PUSH, this.inca, now() + 1000);
        assertSame(this.inca, NativeStrategy.getTarget(this.tupi));
        for (int i = 0; i <= 3; i++) {
            this.tupi.getAim().setPressure(i, now() + 5);
            assertEquals("" + i, i >= 3,
                NativeStrategy.wantsRaid(this.village, this.inca));
            assertEquals("" + i, (i >= 2) ? barter / 2 : barter,
                NativeRelations.getChance(this.village, this.inca,
                                          NativeRelations.Effect.BARTER));
        }
        assertEquals("not a war", Stance.PEACE,
                     NativeRelations.getStance(this.tupi, this.inca));
        this.tupi.setBorderAgreement(this.inca, true);
        assertEquals(0, (int)NativeStrategy.getWeights(this.tupi, USUAL).get(Goal.PUSH));
        this.tupi.setBorderAgreement(this.inca, false);

        grudge(this.tupi, this.inca, 300);
        assertTrue(NativeStrategy.getWeights(this.tupi, USUAL).get(Goal.REVENGE) > 0);
        assertEquals(0, (int)NativeStrategy.getWeights(this.inca, USUAL).get(Goal.REVENGE));
    }

    private List<IndianRaidMission> raiders() {
        for (int i = 0; i < 200 && this.ai.getRaiders().isEmpty(); i++) {
            this.ai.sendRaiders(new LogBuilder(0));
            nextTurn();
        }
        return new ArrayList<>(this.ai.getRaiders());
    }

    private void missions() {
        for (IndianRaidMission m : new ArrayList<>(this.ai.getRaiders())) {
            if (!m.getUnit().isDisposed() && m.isValid()) {
                m.doMission(new LogBuilder(0));
            }
        }
        this.ai.abortInvalidMissions();
        nextTurn();
    }

    /** It looks too strong when they get there: they turn back. */
    public void testTooStrong() {
        start(12, 14);
        this.tupi.getAim().choose(Goal.PUSH, this.inca, now() + 10000);
        grudge(this.tupi, this.inca, 700);
        raiders();
        for (int i = 0; i < 60 && !this.ai.getRaiders().isEmpty(); i++) missions();
        assertTrue(this.ai.getRaiders().isEmpty());
        assertEquals(14, this.inca.getUnitCount());
    }

    /** They go to a village, take something, and bring it home. */
    public void testRaid() {
        start(12, 5);
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        this.theirs.addGoods(furs, 200);
        this.tupi.getAim().choose(Goal.PUSH, this.inca, now() + 10000);
        grudge(this.tupi, this.inca, 700);
        assertEquals(Tension.Level.ANGRY, this.tupi.getTension(this.inca).getLevel());
        final List<IndianRaidMission> party = raiders();
        assertTrue("" + party.size(), party.size() >= 3 && party.size() <= 5);
        for (IndianRaidMission m : party) {
            assertSame(this.theirs, m.getTown());
            assertTrue(m.getUnit().isOffensiveUnit());
            assertTrue("they go", m.isValid());
            m.getUnit().changeRole(spec().getRole("model.role.nativeDragoon"), 1);
        }
        for (int i = 0; i < 60 && !this.ai.getRaiders().isEmpty(); i++) missions();
        assertTrue(this.ai.getRaiders().isEmpty());
        assertEquals("no war of it", Stance.PEACE, this.tupi.getStance(this.inca));
        assertTrue(grudge(this.inca, this.tupi).getDeeds().stream()
            .anyMatch(d -> d.getDeed() == NativeDeed.RAID));
        assertFalse(this.theirs.isDisposed());
        assertTrue("somebody brought something",
            this.capital.getGoodsCount(furs) + this.village.getGoodsCount(furs) > 0
            || this.theirs.getGoodsCount(furs) == 200);
    }

    /** Alone nobody goes to a village of others, not even in a war. */
    public void testLoneBrave() {
        start();
        war(this.tupi, this.inca);
        final Unit u = warrior(this.tupi, this.village,
                               this.game.getMap().getTile(8, 10));
        assertNotNull(UnitSeekAndDestroyMission.invalidMissionReason(
                ServerTestHelper.getServer().getAIMain().getAIUnit(u), this.theirs));
        final Unit enemy = brave(this.inca, this.theirs, 7, 11);
        assertNull(UnitSeekAndDestroyMission.invalidMissionReason(
                ServerTestHelper.getServer().getAIMain().getAIUnit(u), enemy));
    }

    /** What one can carry: arms and horses first, else what there is most. */
    public void testLoot() {
        start();
        final GoodsType furs = spec().getGoodsType("model.goods.furs"),
            cotton = spec().getGoodsType("model.goods.cotton"),
            horses = spec().getGoodsType("model.goods.horses");
        final Unit a = brave(this.tupi, this.village, 8, 10),
            b = brave(this.tupi, this.village, 8, 11),
            c = brave(this.tupi, this.village, 8, 9);
        assertNull("nothing there", NativeRivalry.loot(a, this.theirs));
        this.theirs.addGoods(furs, 40);
        this.theirs.addGoods(cotton, 160);
        assertNotNull(NativeRivalry.loot(a, this.theirs));
        assertEquals("fifty at most", 50, a.getGoodsCount(cotton));
        assertEquals(110, this.theirs.getGoodsCount(cotton));
        this.theirs.addGoods(horses, 20);
        assertNotNull(NativeRivalry.loot(b, this.theirs));
        assertEquals("half of it", 10, b.getGoodsCount(horses));
        assertNull("no more hands", NativeRivalry.loot(b, this.theirs));
        assertNotNull(NativeRivalry.loot(c, this.theirs));
    }


    // War

    /** A village falls: loot, no treasure, land, and an empty place. */
    public void testVillageFalls() {
        start(6);
        final IndianSettlement second = village(this.inca, 9, 14, 3);
        second.setContacted(this.dutch);
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        this.theirs.addGoods(furs, 80);
        this.theirs.setCapital(false);
        second.setCapital(true);
        war(this.tupi, this.inca);
        final int before = grudge(this.inca, this.tupi).getValue();
        final Tile tile = this.theirs.getTile();
        final Unit u = warrior(this.tupi, this.village,
                               this.game.getMap().getTile(8, 10));
        final int gold = this.tupi.getGold();
        final ChangeSet cs = destroy(this.theirs, u);

        assertFalse(tile.hasSettlement());
        assertTrue("" + u.getGoodsList(), u.getGoodsCount(furs) > 0);
        assertEquals(gold, this.tupi.getGold());
        for (Unit v : this.tupi.getUnitSet()) assertFalse(v.canCarryTreasure());
        assertEquals("not theirs", 2, this.tupi.getSettlementCount());
        for (Tile t : this.village.getTile().getSurroundingTiles(1,
                this.village.getRadius())) assertSame(this.tupi, t.getOwner());
        final Grudge g = grudge(this.inca, this.tupi);
        assertTrue(g.getValue() >= before + NativeRivalry.VILLAGE_GRUDGE
            + 3 * NativeRivalry.DEATH_GRUDGE || g.getValue() == Tension.TENSION_MAX);
        assertEquals(150, g.getLasting());
        assertEquals(Stance.WAR, this.inca.getStance(this.tupi));

        // The others live on, in their own village
        int migrants = 0;
        for (Unit v : this.inca.getUnitSet()) {
            if (!NativeLife.isMigrant(v)) continue;
            migrants++;
            assertSame(second.getTile(), v.getDestination());
        }
        assertEquals(2, migrants);
        assertTrue(sent(cs, this.dutch).contains("nativeRivalry.fallen"));
        this.french.setStance(this.inca, Stance.UNCONTACTED);
        final ChangeSet more = new ChangeSet();
        NativeRivalry.csTellFallen("X", false, tile, this.inca, this.tupi, more);
        assertFalse("only who knows both",
                    sent(more, this.french).contains("nativeRivalry"));
        assertTrue("They want peace now",
                   NativeStrategy.isLosing(this.inca, this.tupi));
    }

    /** One village lost to a neighbour is not the end, two are. */
    public void testSecondVillage() {
        start();
        war(this.inca, this.tupi);
        this.inca.getAim().getWar(this.tupi).proud = false;
        NativeStrategy.lostVillage(this.inca, this.tupi);
        assertFalse(NativeStrategy.isLosing(this.inca, this.tupi));
        NativeStrategy.lostVillage(this.inca, this.tupi);
        assertTrue(NativeStrategy.isLosing(this.inca, this.tupi));

        war(this.inca, this.dutch);
        this.inca.getAim().getWar(this.dutch).proud = false;
        NativeStrategy.lostVillage(this.inca, this.dutch);
        assertTrue("as before", NativeStrategy.isLosing(this.inca, this.dutch));
    }

    /** A new village has no opinion of the neighbours yet. */
    public void testRaidersOfNewVillage() {
        start(12, 3);
        this.village.setAlarm(this.inca, null);
        assertNull(this.village.getAlarm(this.inca));
        for (int i = 0; i < 500; i++) this.ai.sendRaiders(new LogBuilder(0));
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    /** Without a village of their own they go to friends. */
    public void testRefugeesToFriends() {
        start(6);
        final IndianSettlement camp = village(this.sioux, 12, 13, 3);
        stance(this.sioux, this.inca, Stance.ALLIANCE);
        stance(this.sioux, this.tupi, Stance.PEACE);
        assertSame(this.sioux, this.inca.getNativeFriend());
        know(this.inca, camp);
        war(this.tupi, this.inca);
        final int people = this.sioux.getUnitCount();
        destroy(this.theirs, warrior(this.tupi, this.village,
                                     this.game.getMap().getTile(8, 10)));
        assertEquals("they are Sioux now", people + 2, this.sioux.getUnitCount());
        assertEquals(0, this.inca.getUnitCount());
        int migrants = 0;
        for (Unit v : this.sioux.getUnitSet()) if (NativeLife.isMigrant(v)) migrants++;
        assertEquals(2, migrants);
        for (int i = 0; i < 20; i++) {
            nextTurn();
            NativeLife.csMoveMigrants(this.sioux, USUAL, new ChangeSet());
        }
        for (Unit v : this.sioux.getUnitSet()) {
            assertFalse(NativeLife.isMigrant(v));
            assertSame(camp, v.getHomeIndianSettlement());
        }
    }

    /** Nobody is left, and the game goes on. */
    public void testLastVillage() {
        start(2);
        war(this.tupi, this.inca);
        for (Unit v : new ArrayList<>(this.theirs.getUnitList())) {
            if (this.theirs.getUnitCount() > 1) ((ServerUnit)v)
                .csRemove(net.sf.freecol.common.networking.ChangeSet.See.only(null),
                          this.theirs.getTile(), new ChangeSet());
        }
        destroy(this.theirs, warrior(this.tupi, this.village,
                                     this.game.getMap().getTile(8, 10)));
        assertEquals(0, this.inca.getUnitCount());
        assertEquals(ServerPlayer.DeadCheck.IS_DEAD, this.inca.checkForDeath());
        ((ServerPlayer)this.inca).csWithdraw(new ChangeSet(), null, null);
        assertTrue(this.inca.isDead());
        for (int i = 0; i < 3; i++) {
            nextTurn();
            for (ServerPlayer p : Arrays.asList(this.tupi, this.dutch, this.french)) {
                p.csNewTurn(new Random(4), new LogBuilder(0), new ChangeSet());
            }
            this.ai.startWorking();
        }
        assertTrue(new NationSummary(this.tupi, this.dutch).getRelation(this.inca)
            == null);
    }

    /** Mostly they leave the last village alone. */
    public void testMercy() {
        start(12);
        war(this.tupi, this.inca);
        int gone = 0;
        final int n = 300; // One in three, with room for chance
        for (int i = 0; i < n; i++) {
            this.tupi.getAim().getWar(this.inca).nextParty = 0;
            this.ai.sendWarParties(new LogBuilder(0));
            if (this.ai.getRaiders().isEmpty()) continue;
            gone++;
            for (IndianRaidMission m : this.ai.getRaiders()) {
                assertSame(this.theirs, m.getTown());
                m.getAIUnit().setMission(null);
            }
        }
        assertTrue("" + gone, gone >= n / 5 && gone <= n / 2);
    }


    // Treaties

    private boolean propose(ServerPlayer p, ServerPlayer q, Pact pact, boolean yes) {
        for (int i = 0; i < 3000; i++) {
            if (NativeRivalry.wants(q, p, pact) == yes) {
                assertEquals(yes, NativeRivalry.propose(p, q, pact));
                return true;
            }
            this.game.setTurn(this.game.getTurn().next());
        }
        return false;
    }

    public void testBorder() {
        start();
        mood(this.tupi, this.inca, Tension.Level.DISPLEASED);
        assertTrue(propose(this.tupi, this.inca, Pact.BORDER, false));
        assertFalse(this.tupi.hasBorderAgreement(this.inca));
        assertTrue(propose(this.tupi, this.inca, Pact.BORDER, true));
        assertTrue(this.tupi.hasBorderAgreement(this.inca)
            && this.inca.hasBorderAgreement(this.tupi));
        this.tupi.setBorderAgreement(this.inca, false);
        this.inca.setBorderAgreement(this.tupi, false);
        int willing = 0, unwilling = 0;
        for (int i = 0; i < 1000; i++) {
            this.inca.getAim().choose(Goal.GROW, null, now() + 1000);
            if (NativeRivalry.wants(this.inca, this.tupi, Pact.BORDER)) willing++;
            this.inca.getAim().choose(Goal.PUSH, this.tupi, now() + 1000);
            if (NativeRivalry.wants(this.inca, this.tupi, Pact.BORDER)) unwilling++;
            this.game.setTurn(this.game.getTurn().next());
        }
        assertTrue(willing + " " + unwilling, unwilling > 0
            && unwilling * 3 < willing);
        this.inca.getAim().choose(Goal.GROW, null, now() + 1000);
        assertTrue(propose(this.tupi, this.inca, Pact.BORDER, true));
        war(this.inca, this.tupi);
        assertFalse("a war ends it", this.tupi.hasBorderAgreement(this.inca));
        assertFalse(NativeRivalry.propose(this.tupi, this.inca, Pact.BORDER));
    }

    /** Friends, but one at a time, and never one who broke his word. */
    public void testFriendship() {
        start();
        village(this.sioux, 12, 13, 5);
        stance(this.sioux, this.inca, Stance.PEACE);
        stance(this.sioux, this.tupi, Stance.PEACE);
        assertNull(this.tupi.getNativeFriend());
        assertTrue(propose(this.tupi, this.inca, Pact.FRIENDSHIP, true));
        assertEquals(Stance.ALLIANCE, this.inca.getStance(this.tupi));
        assertSame(this.inca, this.tupi.getNativeFriend());
        for (int i = 0; i < 300; i++) {
            assertFalse(NativeRivalry.wants(this.tupi, this.sioux, Pact.FRIENDSHIP));
            this.game.setTurn(this.game.getTurn().next());
        }
        assertTrue("One European ally besides",
            NativeRelations.getChance(this.village, this.dutch,
                NativeRelations.Effect.BARTER) > 0
            && this.tupi.getEuropeanAlly() == null);
        war(this.inca, this.tupi);
        stance(this.tupi, this.inca, Stance.PEACE);
        mood(this.tupi, this.inca, Tension.Level.HAPPY);
        assertTrue(this.tupi.hasBeenBetrayedBy(this.inca));
        assertFalse(propose(this.inca, this.tupi, Pact.FRIENDSHIP, true));
    }

    /** What they propose depends on how they stand. */
    public void testProposal() {
        start();
        this.tupi.getAim().choose(Goal.GUARD, null, now() + 100000);
        final java.util.Map<Tension.Level, java.util.Set<Pact>> all
            = new java.util.EnumMap<>(Tension.Level.class);
        for (Tension.Level level : Tension.Level.values()) {
            mood(this.tupi, this.inca, level);
            mood(this.inca, this.tupi, level);
            final java.util.Set<Pact> found = new HashSet<>();
            for (int i = 0; i < 200; i++) {
                found.add(NativeRivalry.getProposal(this.tupi, this.inca));
                this.game.setTurn(this.game.getTurn().next());
            }
            found.remove(null);
            all.put(level, found);
        }
        assertEquals("" + all, new HashSet<>(Arrays.asList(Pact.FRIENDSHIP)),
                     all.get(Tension.Level.HAPPY));
        assertEquals("" + all, new HashSet<>(Arrays.asList(Pact.BORDER)),
                     all.get(Tension.Level.DISPLEASED));
        assertEquals("" + all, new HashSet<>(Arrays.asList(Pact.BORDER)),
                     all.get(Tension.Level.ANGRY));
        assertTrue("" + all, all.get(Tension.Level.HATEFUL).isEmpty());
        mood(this.tupi, this.inca, Tension.Level.DISPLEASED);
        this.tupi.getAim().choose(Goal.PUSH, this.inca, now() + 100000);
        for (int i = 0; i < 200; i++) {
            assertNull("They want them gone",
                       NativeRivalry.getProposal(this.tupi, this.inca));
            this.game.setTurn(this.game.getTurn().next());
        }
        war(this.tupi, this.inca);
        final java.util.Set<Pact> found = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            found.add(NativeRivalry.getProposal(this.tupi, this.inca));
            this.game.setTurn(this.game.getTurn().next());
        }
        found.remove(null);
        assertEquals(new HashSet<>(Arrays.asList(Pact.PEACE)), found);
        this.inca.setAI(false);
        assertNull("People answer themselves, later",
                   NativeRivalry.getProposal(this.tupi, this.inca));
    }

    public void testPeace() {
        start();
        war(this.tupi, this.inca);
        final ChangeSet cs = new ChangeSet();
        assertTrue(propose(this.tupi, this.inca, Pact.PEACE, true));
        assertEquals(Stance.PEACE, this.tupi.getStance(this.inca));
        assertEquals(Stance.PEACE, this.inca.getStance(this.tupi));
        for (ServerPlayer p : Arrays.asList(this.tupi, this.inca)) {
            final ServerPlayer q = (p == this.tupi) ? this.inca : this.tupi;
            assertNull("over at once", p.getAim().getWar(q));
            assertEquals("and tired of it", now(), p.getAim().getPeace(q));
        }
        // Not again for the same
        assertEquals(grudge(this.tupi, this.inca).getValue(),
                     grudge(this.tupi, this.inca).getCovered());
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.tupi, this.inca));
        assertNotNull(cs);
    }

    /** A friend may help, and else that is a disappointment. */
    public void testFriendHelps() {
        start();
        village(this.sioux, 12, 13, 9);
        stance(this.sioux, this.inca, Stance.PEACE);
        stance(this.sioux, this.tupi, Stance.PEACE);
        stance(this.tupi, this.sioux, Stance.ALLIANCE);
        for (ServerPlayer p : Arrays.asList(this.tupi, this.sioux)) p.setAI(true);
        know(this.sioux, this.theirs);
        war(this.inca, this.tupi);
        assertEquals("not by itself", Stance.PEACE, this.sioux.getStance(this.inca));
        NativeHelp.csMaybeAsk(this.tupi, except(100), new ChangeSet());
        assertEquals(Stance.PEACE, this.sioux.getStance(this.inca));
        assertEquals(NativeHelp.REFUSED, grudge(this.tupi, this.sioux).getValue());
        assertEquals(now(), this.tupi.getHelpTurn());
        for (int i = 0; i < NativeHelp.COOLDOWN; i++) nextTurn();
        NativeHelp.csMaybeAsk(this.tupi, FIRST, new ChangeSet());
        assertEquals(Stance.WAR, this.sioux.getStance(this.inca));
        assertEquals(0, grudge(this.tupi, this.sioux).getValue());
    }

    /** A European can be asked for help against other natives. */
    public void testAskEuropean() {
        start();
        FreeColTestUtils.getColonyBuilder().colonyTile(this.game.getMap()
            .getTile(12, 5)).initialColonists(2).player(this.dutch).build();
        this.dutch.setAI(true);
        this.french.setStance(this.tupi, Stance.UNCONTACTED);
        this.tupi.setStance(this.french, Stance.UNCONTACTED);
        this.tupi.setGold(2000);
        war(this.inca, this.tupi);
        final ChangeSet cs = new ChangeSet();
        NativeHelp.csMaybeAsk(this.tupi, FIRST, cs);
        assertTrue(NativeHelp.isPending(this.dutch, this.tupi));
        NativeHelp.answer(ServerTestHelper.getServer(), this.dutch, this.tupi,
                          this.inca, true);
        assertEquals(Stance.WAR, this.dutch.getStance(this.inca));
    }


    // What a European can do

    private DiplomaticTrade mediate(Player enemy, int gold) {
        final DiplomaticTrade ret = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, this.dutch, this.tupi, null, 0);
        ret.add(new MediateTradeItem(this.game, this.tupi, this.dutch, enemy));
        if (gold > 0) ret.add(new GoldTradeItem(this.game, this.dutch, this.tupi, gold));
        return ret;
    }

    /** Go to a turn where both have the moods that are asked for. */
    private void moods(boolean tupi, boolean inca) {
        for (int i = 0; i < 20000; i++) {
            if ((NativeDiplomacy.getMood(this.tupi, this.inca)
                    <= NativeDiplomacy.getPeaceChance(this.tupi, this.inca, 0)) == tupi
                && NativeRivalry.wants(this.inca, this.tupi, Pact.PEACE) == inca) return;
            this.game.setTurn(this.game.getTurn().next());
        }
        fail("No such moods");
    }

    /** Both agree, and both are grateful. */
    public void testMediate() {
        start();
        war(this.tupi, this.inca);
        grudge(this.tupi, this.dutch, 300);
        grudge(this.inca, this.dutch, 100);
        moods(true, true);
        final DiplomaticTrade dt = mediate(this.inca, 0);
        assertNull(dt.checkRemoteItems());
        assertTrue(dt.getReply(), NativeDiplomacy.answer(dt));
        final ChangeSet cs = new ChangeSet();
        assertTrue(this.game.csAcceptTrade(dt, null, null, cs));
        assertEquals(Stance.PEACE, this.tupi.getStance(this.inca));
        assertEquals(Stance.PEACE, this.inca.getStance(this.tupi));
        assertEquals(300 - NativeRivalry.GRATITUDE,
                     grudge(this.tupi, this.dutch).getValue());
        assertEquals("not below nothing", 0, grudge(this.inca, this.dutch).getValue());
        assertTrue(sent(cs, this.dutch).contains("nativeRivalry.mediated"));
        assertFalse("not twice", NativeDiplomacy.answer(mediate(this.inca, 0)));
        assertEquals("nativeTalk.noWarThere", reply(mediate(this.inca, 0)));
    }

    private static String reply(DiplomaticTrade dt) {
        assertFalse(NativeDiplomacy.answer(dt));
        return dt.getReply();
    }

    /** One of them does not want it: nothing happens, nothing is paid. */
    public void testMediateRefused() {
        start();
        war(this.tupi, this.inca);
        moods(true, false);
        final int gold = this.dutch.getGold();
        assertEquals("nativeTalk.enemyRefuses", reply(mediate(this.inca, 0)));
        moods(false, true);
        final String no = reply(mediate(this.inca, 0));
        assertTrue(no, "nativeTalk.no".equals(no) || "nativeTalk.nearly".equals(no));
        assertEquals(gold, this.dutch.getGold());
        assertEquals(Stance.WAR, this.tupi.getStance(this.inca));
        this.dutch.setGold(5000);
        assertTrue("A gift helps", NativeDiplomacy.getChance(mediate(this.inca, 3000))
            >= NativeDiplomacy.getChance(mediate(this.inca, 0)));
    }

    /** Only who knows both and takes no side. */
    public void testMediateNotYou() {
        start();
        war(this.tupi, this.inca);
        assertTrue(MediateTradeItem.isPossible(this.tupi, this.dutch, this.inca));
        for (Stance s : new Stance[] { Stance.ALLIANCE, Stance.WAR,
                                       Stance.CEASE_FIRE, Stance.UNCONTACTED }) {
            stance(this.dutch, this.inca, s);
            assertFalse("" + s, MediateTradeItem.isPossible(this.tupi, this.dutch,
                                                            this.inca));
            assertEquals("nativeTalk.notYou", reply(mediate(this.inca, 0)));
        }
        stance(this.dutch, this.inca, Stance.PEACE);
        stance(this.dutch, this.tupi, Stance.ALLIANCE);
        assertFalse(MediateTradeItem.isPossible(this.tupi, this.dutch, this.inca));
        stance(this.dutch, this.tupi, Stance.PEACE);
        assertFalse("nor between Europeans", MediateTradeItem.isPossible(this.tupi,
                this.dutch, this.french));
    }

    /** Against pay they fight another nation, and it hears who pays. */
    public void testIncite() {
        start();
        final DiplomaticTrade dt = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, this.dutch, this.tupi, null, 0);
        dt.add(new InciteTradeItem(this.game, this.tupi, this.dutch, this.inca));
        assertNull(dt.checkRemoteItems());
        assertTrue(dt.getItems().get(0).isValid());
        assertTrue(InciteTradeItem.inciteCost(this.tupi, this.dutch, this.inca) > 0);
        final int before = NativeRelations.getAttitude(this.inca, this.dutch);
        assertTrue(this.game.csAcceptTrade(dt, null, null, new ChangeSet()));
        assertEquals(Stance.WAR, this.tupi.getStance(this.inca));
        assertNotNull(this.tupi.getAim().getWar(this.inca));
        assertNotNull(this.inca.getAim().getWar(this.tupi));
        assertTrue(NativeRelations.getAttitude(this.inca, this.dutch) > before);
        assertEquals(NativeDeed.INCITED, grudge(this.inca, this.dutch).getWorst());
    }

    /** Who arms their enemies makes himself no friends, if they hear it. */
    public void testArms() {
        start();
        final GoodsType muskets = spec().getGoodsType("model.goods.muskets"),
            horses = spec().getGoodsType("model.goods.horses"),
            cotton = spec().getGoodsType("model.goods.cotton");
        final List<AbstractGoods> few = Arrays.asList(new AbstractGoods(muskets, 30),
                new AbstractGoods(horses, 10), new AbstractGoods(cotton, 100)),
            many = Arrays.asList(new AbstractGoods(muskets, 300));
        for (int i = 0; i < 20; i++) {
            NativeRivalry.csArmed(this.tupi, this.dutch, few, new ChangeSet());
            nextTurn();
        }
        assertEquals("no war", 0, grudge(this.inca, this.dutch).getValue());
        war(this.tupi, this.inca);
        int heard = 0;
        final int n = 200;
        for (int i = 0; i < n; i++) {
            grudge(this.inca, this.dutch, 0);
            final ChangeSet cs = new ChangeSet();
            NativeRivalry.csArmed(this.tupi, this.dutch, few, cs);
            final int g = grudge(this.inca, this.dutch).getValue();
            assertTrue("" + g, g == 0 || g == 40);
            assertEquals(g > 0, sent(cs, this.dutch).contains("nativeRivalry.armed"));
            if (g > 0) {
                heard++;
                grudge(this.inca, this.dutch, 0);
                NativeRivalry.csArmed(this.tupi, this.dutch, many, new ChangeSet());
                assertEquals(NativeRivalry.ARMS_GRUDGE,
                             grudge(this.inca, this.dutch).getValue());
            }
            nextTurn();
        }
        assertTrue("half of the time " + heard, heard > n * 2 / 5 && heard < n * 3 / 5);
        NativeRivalry.csArmed(this.tupi, this.dutch, Arrays.asList(
                new AbstractGoods(cotton, 100)), new ChangeSet());
    }


    // What a player knows

    public void testSummary() throws Exception {
        start();
        war(this.tupi, this.inca);
        assertEquals(Stance.WAR, new NationSummary(this.tupi, this.dutch)
            .getRelation(this.inca));
        stance(this.dutch, this.inca, Stance.UNCONTACTED);
        assertNull("nothing of who he never met", new NationSummary(this.tupi,
                this.dutch).getRelation(this.inca));
        stance(this.dutch, this.inca, Stance.PEACE);
        stance(this.dutch, this.tupi, Stance.UNCONTACTED);
        assertNull(new NationSummary(this.tupi, this.dutch).getRelation(this.inca));
    }

    /** The news of a war goes round, but once. */
    public void testNews() {
        start();
        stance(this.french, this.inca, Stance.UNCONTACTED);
        war(this.tupi, this.inca);
        final ChangeSet cs = new ChangeSet();
        for (ServerPlayer p : Arrays.asList(this.tupi, this.inca)) {
            p.csNewTurn(new Random(4), new LogBuilder(0), cs);
        }
        assertEquals(1, count(sent(cs, this.dutch), "\"nativeRivalry.stance.war\""));
        assertEquals(0, count(sent(cs, this.french), "nativeRivalry.stance.war"));

        final ChangeSet peace = new ChangeSet();
        assertTrue(this.tupi.csChangeStance(Stance.PEACE, this.inca, true, peace));
        for (ServerPlayer p : Arrays.asList(this.tupi, this.inca)) {
            p.csNewTurn(new Random(4), new LogBuilder(0), peace);
        }
        assertEquals(1, count(sent(peace, this.dutch), "\"nativeRivalry.stance.peace\""));

        // That they meet is no news
        final ChangeSet meet = new ChangeSet();
        stance(this.dutch, this.sioux, Stance.PEACE);
        this.tupi.csContact(this.sioux, meet);
        assertTrue(this.tupi.hasContacted(this.sioux));
        for (ServerPlayer p : Arrays.asList(this.tupi, this.sioux)) {
            p.csNewTurn(new Random(4), new LogBuilder(0), meet);
        }
        assertEquals(0, count(sent(meet, this.dutch), "nativeRivalry.stance"));
    }

    public void testTexts() {
        for (String s : new String[] { "quarrel", "quarrel.dead", "raid", "fallen",
                "fallen.capital", "mediated", "armed", "stance.war", "stance.peace",
                "stance.alliance" }) {
            assertTrue(s, Messages.containsKey("nativeRivalry." + s));
        }
        for (String s : new String[] { "nativeTalk.notYou", "nativeTalk.noWarThere",
                "nativeTalk.enemyRefuses", "model.tradeItem.mediate.name",
                "model.tradeItem.mediate.description", "model.tradeItem.mediate.tip",
                "negotiationDialog.peace", "negotiationDialog.peaceWith",
                "report.indian.others", "report.indian.others.people", "report.indian.others.stance.war",
                "report.indian.others.stance.alliance" }) {
            assertTrue(s, Messages.containsKey(s));
        }
        for (NativeDeed d : NativeDeed.values()) {
            assertTrue(d.getNameKey(), Messages.containsKey(d.getNameKey()));
        }
    }


    // Saved games

    private static FreeColXMLReader reader(String xml) throws Exception {
        final FreeColXMLReader ret = new FreeColXMLReader(new StringReader(xml));
        ret.nextTag();
        return ret;
    }

    private String save() throws Exception {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                WriteScope.toSave(), false)) {
            this.tupi.toXML(xw);
        }
        return sw.toString();
    }

    public void testSave() throws Exception {
        start();
        free();
        take(this.inca, 12);
        for (int i = 0; i < 10; i++) {
            NativeRelations.csTurn(this.tupi, new ChangeSet());
            nextTurn();
        }
        grudge(this.tupi, this.inca, 230);
        final int hindrance = grudge(this.tupi, this.inca).getHindrance().getLoad(),
            attitude = NativeRelations.getAttitude(this.tupi, this.inca);
        assertTrue("" + hindrance, hindrance > 0);
        final String xml = save();
        assertTrue(xml.contains("hindrance="));
        this.tupi.setGrudge(this.inca, null);
        this.tupi.readFromXML(reader(xml));
        assertEquals(230, grudge(this.tupi, this.inca).getValue());
        assertEquals(hindrance, grudge(this.tupi, this.inca).getHindrance().getLoad());
        assertEquals(attitude, NativeRelations.getAttitude(this.tupi, this.inca));

        // As it was in alpha 9
        this.tupi.readFromXML(reader(xml.replaceAll(" hindrance=\"[^\"]*\"", "")));
        assertEquals(230, grudge(this.tupi, this.inca).getValue());
        assertEquals(0, grudge(this.tupi, this.inca).getHindrance().getLoad());
        NativeRelations.csTurn(this.tupi, new ChangeSet());
        assertTrue(grudge(this.tupi, this.inca).getHindrance().getLoad() > 0);
    }

    /** A client never gets to know what they hold against each other. */
    public void testSecret() throws Exception {
        start();
        grudge(this.tupi, this.inca, 230);
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                WriteScope.toClient(this.dutch), false)) {
            this.tupi.toXML(xw);
        }
        assertFalse(sw.toString().contains("hindrance"));
        assertFalse(sw.toString().contains("<grudge"));
    }

    public void testItem() throws Exception {
        start();
        final MediateTradeItem item = new MediateTradeItem(this.game, this.tupi,
            this.dutch, this.inca);
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                WriteScope.toServer(), false)) {
            item.toXML(xw);
        }
        final TradeItem read = new MediateTradeItem(this.game, reader(sw.toString()));
        assertEquals(item, read);
        assertSame(this.inca, ((MediateTradeItem)read).getEnemy());
        assertFalse(item.equals(new MediateTradeItem(this.game, this.tupi,
                    this.dutch, this.sioux)));
        assertTrue(Messages.message(item.getLabel()).length() > 5);

        final DiplomaticTrade dt = mediate(this.inca, 10);
        final StringWriter all = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(all,
                WriteScope.toServer(), false)) {
            dt.toXML(xw);
        }
        final DiplomaticTrade back = mediate(this.inca, 0);
        back.readFromXML(reader(all.toString()));
        assertEquals(2, back.getItems().size());
        assertTrue(back.getItems().contains(item));
    }

    /** They do not say it to Europeans that way. */
    public void testColonyRaidUnchanged() {
        start(12);
        final Colony colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(5, 13)).initialColonists(3)
            .player(this.dutch).build();
        final ChangeSet cs = attack(warrior(this.tupi, this.village,
                this.game.getMap().getTile(8, 10)), this.theirs, USUAL);
        assertFalse(sent(cs, this.dutch).contains("nativeRivalry.raid"));
        assertEquals(3, colony.getUnitCount());
        assertEquals(0, grudge(this.tupi, this.dutch).getValue());
    }

    private String told(Message m) throws Exception {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                WriteScope.toClient(this.dutch))) {
            m.toXML(xw);
        }
        return sw.toString();
    }

    /**
     * Who demands or trades from his own village next to a colony is not
     * shown on the map.  He is sent along, or the player never hears it.
     */
    public void testFromVillageNextDoor() throws Exception {
        start();
        Tile next = null, free = null;
        for (Tile t : this.capital.getTile().getSurroundingTiles(1, 1)) {
            if (next == null) next = t; else if (t.isAdjacent(next)) free = t;
        }
        final Colony colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(next).initialColonists(1).player(this.dutch).build();
        this.dutch.invalidateCanSeeTiles();
        final Unit inside = this.capital.getUnitList().get(0),
            outside = warrior(this.tupi, this.capital, free);
        assertFalse(this.dutch.canSeeUnit(inside));
        assertTrue(this.dutch.canSeeUnit(outside));
        final GoodsType cloth = spec().getGoodsType("model.goods.cloth");
        for (Unit u : Arrays.asList(inside, outside)) {
            final String unit = "<unit id=\"" + u.getId() + "\"";
            for (Message m : Arrays.asList(
                    new net.sf.freecol.common.networking.IndianDemandMessage(u,
                        colony, cloth, 5).tell(u, this.dutch),
                    new net.sf.freecol.common.networking.TradeTalkMessage(answer(
                        new TradeTalk(u, colony, new TradeTalk.Side(),
                            new TradeTalk.Side()))).tell(u, this.dutch))) {
                final String s = told(m);
                assertEquals(s, u == inside, s.contains(unit));
                assertTrue("still read", told(m.getClass().getConstructor(
                    net.sf.freecol.common.model.Game.class,
                    net.sf.freecol.common.io.FreeColXMLReader.class)
                    .newInstance(this.game, reader(s))).contains(u.getId()));
            }
        }
    }

    /** How often the animation of a move brings the unit along. */
    private int animated(ChangeSet cs, Unit unit) throws Exception {
        final java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "<animateMove[^>]*unit=\"" + unit.getId() + "\"[^>]*>\\s*<unit id=\""
            + unit.getId() + "\"").matcher(sent(cs, this.dutch));
        int ret = 0;
        while (m.find()) ret++;
        return ret;
    }

    /** Nomads who pack up and leave at once are seen to go. */
    public void testPackUpAndLeaveSeen() throws Exception {
        start();
        this.dutch.setAI(false); // Only people see animations
        final Tile old = this.village.getTile();
        final Unit scout = new ServerUnit(this.game,
            old.getNeighbourOrNull(net.sf.freecol.common.model.Direction.N),
            this.dutch, spec().getUnitType("model.unit.freeColonist"));
        this.dutch.exploreForUnit(scout);
        this.dutch.invalidateCanSeeTiles();
        final Unit nomad = this.village.getUnitList().get(0);
        assertFalse(this.dutch.canSeeUnit(nomad));
        final ChangeSet cs = new ChangeSet();
        NativeLife.csMoveSettlement(this.tupi, this.village,
            this.game.getMap().getTile(15, 5), cs);
        final Tile next = old.getNeighbourOrNull(
            net.sf.freecol.common.model.Direction.S);
        nomad.setMovesLeft(3);
        ((ServerUnit)nomad).csMove(next, new java.util.Random(1), cs);
        assertTrue(this.dutch.canSee(old));
        assertEquals(1, animated(cs, nomad));
    }

    /** A mission left behind no longer sees what the village saw. */
    public void testMissionLeftBehind() {
        start();
        spec().setBoolean(net.sf.freecol.common.option.GameOptions
            .ENHANCED_MISSIONARIES, true);
        final Tile old = this.village.getTile();
        final Unit priest = new ServerUnit(this.game, old.getNeighbourOrNull(
                net.sf.freecol.common.model.Direction.N), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        this.village.setContacted(this.dutch);
        priest.setLocation(null);
        this.village.setMissionary(priest);
        priest.setLocationNoUpdate(this.village);
        this.dutch.invalidateCanSeeTiles();
        final java.util.Set<Tile> before = new HashSet<>();
        for (Tile t : old.getSurroundingTiles(0, 6)) {
            if (this.dutch.canSee(t)) before.add(t);
        }
        final ChangeSet cs = new ChangeSet();
        NativeLife.csMoveSettlement(this.tupi, this.village,
            this.game.getMap().getTile(15, 5), cs);
        assertSame(old, priest.getLocation());
        final java.util.Set<Tile> now = this.dutch.getVisibleTileSet();
        assertTrue(now.contains(old));
        final String s = sent(cs, this.dutch);
        int lost = 0;
        for (Tile t : before) {
            assertEquals("" + t, now.contains(t), this.dutch.canSee(t));
            if (now.contains(t)) continue;
            lost++;
            assertTrue("told of " + t, s.contains("id=\"" + t.getId() + "\""));
        }
        assertTrue("" + before.size() + " " + now.size(), lost > 0);
    }

    /** Who crosses what a player sees in one go is seen to do so. */
    public void testCrossesViewSeen() throws Exception {
        start();
        this.dutch.setAI(false); // Only people see animations
        final Tile middle = this.game.getMap().getTile(8, 12);
        final Unit walker = warrior(this.tupi, this.capital, this.game.getMap().getTile(2, 2));
        final Unit scout = new ServerUnit(this.game, middle, this.dutch,
            spec().getUnitType("model.unit.freeColonist"));
        this.dutch.exploreForUnit(scout);
        this.dutch.invalidateCanSeeTiles();
        // Only the edge of what they see is crossed
        Tile from = null, edge = null, out = null;
        for (Tile t : middle.getSurroundingTiles(1, 3)) {
            if (!this.dutch.canSee(t) || edge != null) continue;
            Tile a = null, b = null;
            for (Tile x : t.getSurroundingTiles(1, 1)) {
                if (this.dutch.canSee(x) || x.isOccupied()) continue;
                if (a == null) a = x; else b = x;
            }
            if (b != null) { from = a; edge = t; out = b; }
        }
        assertNotNull(edge);
        walker.setLocation(from);
        walker.setMovesLeft(20);
        final ChangeSet cs = new ChangeSet();
        ((ServerUnit)walker).csMove(edge, new java.util.Random(1), cs);
        ((ServerUnit)walker).csMove(out, new java.util.Random(1), cs);
        assertFalse(this.dutch.canSeeUnit(walker));
        assertEquals(1, animated(cs, walker));
        assertTrue("and gone again", sent(cs, this.dutch).contains("<remove"));
    }

    private static TradeTalk answer(TradeTalk talk) {
        talk.setAnswer(TradeTalk.Answer.VISIT);
        return talk;
    }
}
