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
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.NativeAim.Goal;
import net.sf.freecol.common.model.NativeAim.War;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.IndianRaidMission;
import net.sf.freecol.server.ai.mission.IndianRaidMission.Kind;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.model.NativeRelations.Effect;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** What native nations want, and what comes of it (alpha 9). */
public class NativeStrategyTest extends FreeColTestCase {

    /** Always the last possibility, so never the special case. */
    private static Random usual() {
        return new Random(1) {
            @Override public int nextInt(int n) { return n - 1; }
        };
    }

    private ServerGame game;
    private ServerPlayer dutch, french, natives;
    private IndianSettlement village, second;
    private Colony colony;
    private NativeAIPlayer ai;


    private void start() { start("model.nation.tupi", 9); }

    private void start(String nation, int braves) {
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.natives = getServerPlayer(this.game, nation);
        this.village = village(6, 5, braves);
        this.village.setCapital(true);
        this.second = village(6, 9, braves);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(11, 7)).initialColonists(3)
            .player(this.dutch).build();
        for (Player p : new Player[] { this.dutch, this.french }) {
            Player.makeContact(p, this.natives);
            stance(p, Stance.PEACE);
            this.village.setContacted(p);
            this.second.setContacted(p);
        }
        stance(this.dutch, this.french, Stance.PEACE);
        this.natives.exploreTiles(new java.util.HashSet<>(java.util.Arrays.asList(
                    this.colony.getTile())));
        this.colony.getTile().seeTile(this.natives);
        final AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        this.ai = (NativeAIPlayer)aiMain.getAIPlayer(this.natives);
        this.game.setCurrentPlayer(this.natives);
        calm();
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(int x, int y, int braves) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.natives).settlementTile(this.game.getMap().getTile(x, y))
            .initialBravesInCamp(braves).build();
        for (Unit u : ret.getUnitList()) u.setHomeIndianSettlement(ret);
        return ret;
    }

    private void stance(Player p, Stance stance) {
        stance(p, this.natives, stance);
    }

    private static void stance(Player p, Player q, Stance stance) {
        p.setStance(q, stance);
        q.setStance(p, stance);
    }

    private void war(Player p) {
        this.natives.csChangeStance(Stance.WAR, p, true, new ChangeSet());
    }

    private void mood(Player p, Tension.Level level) {
        for (IndianSettlement is : this.natives.getIndianSettlementList()) {
            is.setAlarm(p, new Tension(level.getLimit()));
        }
        this.natives.setTension(p, new Tension(level.getLimit()));
    }

    private void calm() {
        mood(this.dutch, Tension.Level.HAPPY);
        mood(this.french, Tension.Level.HAPPY);
    }

    private void nextTurn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Unit u : this.natives.getUnitSet()) {
            u.setMovesLeft(u.getInitialMovesLeft());
        }
    }

    private int now() { return this.game.getTurn().getNumber(); }

    private NativeAim aim() { return this.natives.getAim(); }

    private void want(Goal goal, Player target) {
        aim().choose(goal, target, now() + 1000);
    }

    private int weight(Goal goal) {
        return NativeStrategy.getWeights(this.natives, usual()).get(goal);
    }

    private int chance(Player p, Effect effect) {
        return NativeRelations.getChance(this.village, p, effect);
    }


    // The choice

    /** The likes of each character are a full hundred, and different. */
    public void testCharacters() {
        for (NativeCharacter c : NativeCharacter.values()) {
            int sum = 0;
            for (Goal g : Goal.values()) {
                if (g != Goal.REVENGE) sum += c.getGoalPercent(g);
            }
            assertEquals(c.getKey(), 100, sum);
            for (NativeCharacter d : NativeCharacter.values()) {
                if (c == d) continue;
                boolean same = true;
                for (Goal g : Goal.values()) {
                    same &= c.getGoalPercent(g) == d.getGoalPercent(g);
                }
                assertFalse(c.getKey() + " " + d.getKey(), same);
            }
        }
        assertEquals(45, NativeCharacter.WARRIOR.getGoalPercent(Goal.PUSH));
        assertEquals(50, NativeCharacter.FUR_TRADER.getGoalPercent(Goal.TRADE));
        assertEquals(50, NativeCharacter.EXPANSIONIST.getGoalPercent(Goal.GROW));
        assertEquals(35, NativeCharacter.CITY_BUILDER.getGoalPercent(Goal.GUARD));
    }

    /** The situation makes a goal more or less likely. */
    public void testSituation() {
        start();
        assertEquals("nobody to push", 0, weight(Goal.PUSH));
        assertEquals("nothing to revenge", 0, weight(Goal.REVENGE));
        assertEquals(150, weight(Goal.TRADE));
        assertEquals(150, weight(Goal.GUARD));

        mood(this.dutch, Tension.Level.DISPLEASED);
        assertEquals("they mind him", 900, weight(Goal.PUSH));
        mood(this.dutch, Tension.Level.CONTENT);
        assertEquals(0, weight(Goal.PUSH));
        mood(this.dutch, Tension.Level.ANGRY);
        stance(this.dutch, Stance.ALLIANCE);
        assertEquals("not an ally", 0, weight(Goal.PUSH));
        stance(this.dutch, Stance.PEACE);
        this.natives.setBorderAgreement(this.dutch, true);
        assertEquals("there is an agreement", 0, weight(Goal.PUSH));
        this.natives.setBorderAgreement(this.dutch, false);

        NativeRelations.csDeed(this.natives, this.dutch, 300, NativeDeed.KILLED,
                               new ChangeSet());
        assertEquals("warriors remember", 450, weight(Goal.REVENGE));
        NativeRelations.getGrudge(this.natives, this.dutch).setCovered(300);
        assertEquals("that was settled", 0, weight(Goal.REVENGE));

        want(Goal.TRADE, null);
        assertEquals("they rather go on", 225, weight(Goal.TRADE));
        for (int i = 0; i < 6; i++) {
            new ServerUnit(this.game, this.game.getMap().getTile(8, 5), this.dutch,
                spec().getUnitType("model.unit.veteranSoldier"),
                spec().getRole("model.role.dragoon"));
        }
        assertEquals("soldiers", 300, weight(Goal.GUARD));
        war(this.dutch);
        assertEquals("nobody to trade with", 112, weight(Goal.TRADE));
    }

    /** They draw, so all comes up, and what they like most often. */
    public void testChoice() {
        start("model.nation.iroquois", 9);
        mood(this.dutch, Tension.Level.DISPLEASED);
        final Map<Goal, Integer> n = new java.util.EnumMap<>(Goal.class);
        final Random random = new Random(5);
        int low = 0, high = 0;
        for (int i = 0; i < 400; i++) {
            aim().choose(null, null, 0);
            NativeStrategy.choose(this.natives, random);
            n.merge(aim().getGoal(), 1, Integer::sum);
            low = Math.min(low, aim().getMisjudged());
            high = Math.max(high, aim().getMisjudged());
            assertEquals(aim().getGoal() == Goal.PUSH,
                         NativeStrategy.getTarget(this.natives) == this.dutch);
            assertTrue(aim().getNextTurn() > now()
                && aim().getNextTurn() <= now() + NativeStrategy.GOAL_TURNS);
        }
        assertNull("no reason", n.get(Goal.REVENGE));
        assertTrue("" + n, n.get(Goal.TRADE) > n.get(Goal.GROW)
            && n.get(Goal.TRADE) > n.get(Goal.PUSH));
        assertTrue("" + n, n.get(Goal.GUARD) > 20 && n.get(Goal.PUSH) > 20);
        assertEquals(-NativeStrategy.MISJUDGED, low);
        assertEquals(NativeStrategy.MISJUDGED, high);
        assertTrue(aim().getOdds(), aim().getOdds().contains("TRADE"));
    }

    /** They keep to it for some turns, unless something happens. */
    public void testDuration() {
        start();
        final Random random = new Random(3);
        NativeStrategy.turn(this.natives, random);
        assertNotNull(aim().getGoal());
        want(Goal.GROW, null);
        aim().setNextTurn(now() + 3);
        nextTurn();
        NativeStrategy.turn(this.natives, random);
        assertEquals(Goal.GROW, aim().getGoal());
        assertEquals(now() + 2, aim().getNextTurn());
        nextTurn();
        nextTurn();
        NativeStrategy.turn(this.natives, random);
        assertEquals(now() + NativeStrategy.GOAL_TURNS, aim().getNextTurn());

        war(this.dutch);
        assertEquals("at once", now(), aim().getNextTurn());
        want(Goal.GROW, null);
        NativeStrategy.lostVillage(this.natives, this.dutch);
        assertEquals("at once", now(), aim().getNextTurn());
    }

    /** What is saved comes back, and a game without it has no trouble. */
    public void testSave() throws Exception {
        start();
        want(Goal.PUSH, this.dutch);
        aim().setPressure(2, 17);
        aim().setMisjudged(-12);
        aim().setOdds("GROW 40 PUSH 60");
        aim().setVisit(this.french, 9);
        aim().setPeace(this.french, 8);
        war(this.dutch);
        final War war = aim().getWar(this.dutch);
        war.lost = 2;
        war.won = 5;
        war.failed = 1;
        war.nextParty = 33;
        war.nextPlea = 34;
        war.proud = true;
        final String xml = save();
        aim().choose(Goal.GROW, null, 1);
        aim().setWar(this.dutch, null);
        this.natives.readFromXML(reader(xml));
        assertTrue(aim().is(Goal.PUSH, this.dutch));
        assertSame(this.dutch, NativeStrategy.getTarget(this.natives));
        assertEquals(2, aim().getPressure());
        assertEquals(17, aim().getPressureTurn());
        assertEquals(-12, aim().getMisjudged());
        assertEquals("GROW 40 PUSH 60", aim().getOdds());
        assertEquals(9, aim().getVisit(this.french));
        assertEquals(-1, aim().getVisit(this.dutch));
        assertEquals(8, aim().getPeace(this.french));
        assertEquals(-1, aim().getPeace(this.dutch));
        final War read = aim().getWar(this.dutch);
        assertEquals(war.start, read.start);
        assertEquals(war.fighters, read.fighters);
        assertEquals(2, read.lost);
        assertEquals(5, read.won);
        assertEquals(1, read.failed);
        assertEquals(33, read.nextParty);
        assertEquals(34, read.nextPlea);
        assertTrue(read.proud);

        this.natives.readFromXML(reader(xml.replaceAll(" aim=\"[^\"]*\"", "")));
        assertNull("an old game", aim().getGoal());
        assertNull(aim().getWar(this.dutch));
        this.natives.readFromXML(reader(xml.replaceAll(" aim=\"[^\"]*\"",
                    " aim=\"SLEEP,x;war,1;visit;,,\"")));
        assertNull("nonsense", aim().getGoal());
        NativeStrategy.turn(this.natives, new Random(1));
        assertNotNull(aim().getGoal());
    }

    private String save() throws Exception {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            this.natives.toXML(xw);
        }
        return sw.toString();
    }

    private FreeColXMLReader reader(String xml) throws Exception {
        final FreeColXMLReader ret = new FreeColXMLReader(new StringReader(xml));
        ret.nextTag();
        return ret;
    }

    /** The other side does not get to know it. */
    public void testSecret() throws Exception {
        start();
        want(Goal.REVENGE, this.dutch);
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toClient(this.dutch), false)) {
            this.natives.toXML(xw);
        }
        assertFalse(sw.toString(), sw.toString().contains("aim="));
    }


    // What comes of it

    /** A goal changes chances, and forbids nothing. */
    public void testEffects() {
        start();
        mood(this.dutch, Tension.Level.ANGRY);
        mood(this.french, Tension.Level.ANGRY);
        want(Goal.GROW, null);
        final int raid = chance(this.dutch, Effect.RAID),
            tribute = chance(this.dutch, Effect.TRIBUTE),
            trade = chance(this.dutch, Effect.RECEIVE_TRADER);
        assertEquals(90, raid);
        assertEquals(200, NativeStrategy.getLeavePercent(this.natives));
        assertEquals(NativeLife.CAMP_MAX + 2,
                     NativeStrategy.getCampDistance(this.natives));
        assertEquals("fewer go out", 2,
                     NativeStrategy.getWarriors(this.natives, 9, false));
        want(Goal.TRADE, null);
        assertEquals("half as many", raid / 2, chance(this.dutch, Effect.RAID));
        assertEquals("further", 12, NativeStrategy.getTradeDistance(this.natives));
        assertEquals(1, NativeStrategy.getHomeKeepers(this.natives));
        assertEquals(40, NativeStrategy.getTradePercent(this.natives));
        assertEquals(100, NativeStrategy.getLeavePercent(this.natives));
        assertEquals(NativeLife.CAMP_MAX,
                     NativeStrategy.getCampDistance(this.natives));
        want(Goal.GUARD, null);
        assertEquals(8, NativeStrategy.getTradeDistance(this.natives));
        assertEquals(2, NativeStrategy.getHomeKeepers(this.natives));
        assertEquals(raid, chance(this.dutch, Effect.RAID));
        assertEquals(20, NativeStrategy.getTradePercent(this.natives));
        assertEquals(3, NativeStrategy.getWarriors(this.natives, 9, false));

        mood(this.dutch, Tension.Level.DISPLEASED);
        mood(this.french, Tension.Level.DISPLEASED);
        want(Goal.GUARD, null);
        final int some = chance(this.french, Effect.RAID),
            gift = chance(this.french, Effect.GIFT);
        assertTrue(gift > 0);
        want(Goal.PUSH, this.dutch);
        for (int p = 0; p <= 3; p++) {
            aim().setPressure(p, 0);
            assertEquals("" + p, (p < 3) ? some : some * 3 / 2,
                         chance(this.dutch, Effect.RAID));
            assertEquals("" + p, (p < 3) ? 60 : 90,
                         chance(this.dutch, Effect.TRIBUTE));
            assertEquals("" + p, (p < 2) ? 90 : 45,
                         chance(this.dutch, Effect.RECEIVE_TRADER));
            assertEquals("" + p, (p < 2) ? gift : 0,
                         chance(this.dutch, Effect.GIFT));
            assertEquals("the others", some, chance(this.french, Effect.RAID));
            assertEquals("the others", gift, chance(this.french, Effect.GIFT));
        }
        want(Goal.REVENGE, this.dutch);
        assertEquals(some * 3 / 2, chance(this.dutch, Effect.RAID));
        assertEquals(some, chance(this.french, Effect.RAID));
        assertTrue(tribute > 0 && trade > 0);
    }

    /** On guard the warriors stay at home with their arms, and do not work. */
    public void testGuard() {
        start();
        final GoodsType horses = spec().getGoodsType("model.goods.horses");
        this.village.addGoods(horses, 100);
        final LogBuilder lb = new LogBuilder(0);
        want(Goal.GROW, null);
        this.ai.secureIndianSettlement(this.village, lb);
        this.ai.equipBraves(this.village, lb);
        assertEquals("they work", 0, armedAtHome());

        want(Goal.GUARD, null);
        for (int i = 0; i < 3; i++) {
            this.ai.equipBraves(this.village, lb);
            this.ai.secureIndianSettlement(this.village, lb);
        }
        this.ai.equipBraves(this.village, lb);
        assertEquals(3, armedAtHome());
        final List<Unit> guards = guards();
        this.ai.equipBraves(this.village, lb);
        assertEquals("they do not take turns", guards, guards());
        int working = 0, resting = 0;
        for (NativeWork.Job j : new NativeWork(this.village).getJobs()) {
            if (j.getUnit().isOffensiveUnit()) {
                assertNull(j.getTile());
                resting++;
            } else if (j.getTile() != null) {
                working++;
            }
        }
        assertTrue("" + resting, resting >= 3);
        assertTrue("" + working, working > 0);
        final int left = this.village.getGoodsCount(horses);

        want(Goal.TRADE, null);
        this.ai.equipBraves(this.village, lb);
        assertEquals("back to work", 0, armedAtHome());
        assertTrue("" + left, this.village.getGoodsCount(horses) > left);
    }

    private List<Unit> guards() {
        final List<Unit> ret = this.village.getUnitList();
        ret.removeIf(u -> !u.isOffensiveUnit());
        return ret;
    }

    private int armedAtHome() {
        int ret = 0;
        for (Unit u : this.village.getUnitList()) {
            // Not those who are about to go out
            if (u.isOffensiveUnit() && ServerTestHelper.getServer().getAIMain()
                .getAIUnit(u).hasMission(DefendSettlementMission.class)) ret++;
        }
        return ret;
    }


    // The pressure

    /** Step by step, as long as it does not get better. */
    public void testPressure() {
        start();
        mood(this.dutch, Tension.Level.DISPLEASED);
        want(Goal.PUSH, this.dutch);
        assertSame("told", this.dutch,
                   NativeStrategy.turn(this.natives, usual()));
        assertEquals(1, aim().getPressure());
        for (int step = 2; step <= 3; step++) {
            for (int i = 1; i < NativeStrategy.STEP_TURNS; i++) {
                nextTurn();
                assertNull(NativeStrategy.turn(this.natives, usual()));
                assertEquals(step - 1, aim().getPressure());
            }
            nextTurn();
            assertNull("once is enough", NativeStrategy.turn(this.natives, usual()));
            assertEquals(step, aim().getPressure());
        }
        for (int i = 0; i < 10; i++) {
            nextTurn();
            NativeStrategy.turn(this.natives, usual());
            assertEquals("not further", 3, aim().getPressure());
        }
        assertFalse("no war of it", this.natives.atWarWith(this.dutch));

        NativeRelations.csCredit(this.village, this.dutch, false, 10,
                                 new ChangeSet());
        assertEquals("trade alone does not do it", 3, aim().getPressure());
        NativeRelations.csCredit(this.village, this.dutch, true, 10,
                                 new ChangeSet());
        assertEquals("a gift does", 2, aim().getPressure());
        assertEquals(now() + NativeStrategy.STEP_TURNS, aim().getPressureTurn());

        mood(this.dutch, Tension.Level.DISPLEASED);
        this.natives.setBorderAgreement(this.dutch, true);
        NativeStrategy.turn(this.natives, usual());
        assertFalse("he keeps his distance", aim().is(Goal.PUSH, this.dutch));
        assertEquals(0, aim().getPressure());
    }

    /** It is over when they are content again. */
    public void testPressureEnds() {
        start();
        mood(this.dutch, Tension.Level.DISPLEASED);
        want(Goal.PUSH, this.dutch);
        NativeStrategy.turn(this.natives, usual());
        mood(this.dutch, Tension.Level.CONTENT);
        NativeStrategy.turn(this.natives, usual());
        assertFalse(aim().getGoal() == Goal.PUSH);
        assertEquals(0, aim().getPressure());
    }

    /** Sometimes nobody is told. */
    public void testForgotten() {
        start();
        mood(this.dutch, Tension.Level.DISPLEASED);
        final Random random = new Random(11);
        int told = 0;
        for (int i = 0; i < 400; i++) {
            aim().choose(Goal.GROW, null, 0);
            want(Goal.PUSH, this.dutch);
            if (NativeStrategy.turn(this.natives, random) != null) told++;
            assertEquals(1, aim().getPressure());
        }
        assertTrue("" + told, told > 310 && told < 370);
    }

    /** With the warning comes the wish for a border agreement. */
    public void testAsksForBorder() {
        start();
        final DiplomaticTrade dt
            = NativeDiplomacy.proposeBorder(this.natives, this.dutch);
        assertNotNull(dt);
        assertNull(dt.checkRemoteItems());
        this.natives.setBorderAgreement(this.dutch, true);
        this.dutch.setBorderAgreement(this.natives, true);
        assertNull(NativeDiplomacy.proposeBorder(this.natives, this.dutch));
    }

    /** They go for what bothers them most. */
    public void testThorn() {
        start();
        final Colony far = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(13, 11)).initialColonists(3)
            .player(this.dutch).build();
        far.getTile().seeTile(this.natives);
        want(Goal.PUSH, this.dutch);
        assertSame(this.colony, NativeStrategy.getThorn(this.natives));
        assertEquals("not yet", 1, NativeStrategy.getPreference(this.natives,
                this.colony, this.colony));
        aim().setPressure(3, 0);
        assertEquals(8, NativeStrategy.getPreference(this.natives,
                this.colony, this.colony));
        assertEquals(3, NativeStrategy.getPreference(this.natives,
                far, this.colony));
        want(Goal.TRADE, null);
        assertNull(NativeStrategy.getThorn(this.natives));
    }

    /** Revenge comes without a warning. */
    public void testRevenge() {
        start();
        mood(this.dutch, Tension.Level.ANGRY);
        want(Goal.REVENGE, this.dutch);
        for (int i = 0; i < 400 && this.ai.getRaiders().isEmpty(); i++) {
            nextTurn();
            this.ai.sendRaiders(new LogBuilder(0));
        }
        assertFalse(this.ai.getRaiders().isEmpty());
        for (IndianRaidMission m : this.ai.getRaiders()) {
            assertEquals(Kind.REVENGE, m.getKind());
            assertSame(this.colony, m.getTown());
        }
    }


    // War

    private List<IndianRaidMission> party() {
        for (int i = 0; i < 30 && this.ai.getRaiders().isEmpty(); i++) {
            this.ai.sendWarParties(new LogBuilder(0));
        }
        return new ArrayList<>(this.ai.getRaiders());
    }

    private void turn() {
        for (IndianRaidMission m : new ArrayList<>(this.ai.getRaiders())) {
            if (!m.getUnit().isDisposed() && m.isValid()) {
                m.doMission(new LogBuilder(0));
            }
        }
        this.ai.abortInvalidMissions();
        nextTurn();
    }

    /** Braves of several villages gather, and go together. */
    public void testWarParty() {
        start("model.nation.tupi", 12);
        this.ai.sendWarParties(new LogBuilder(0));
        assertTrue("only in a war", this.ai.getRaiders().isEmpty());
        war(this.dutch);
        final List<IndianRaidMission> party = party();
        assertTrue("" + party.size(), party.size() >= 4 && party.size() <= 8);
        final java.util.Set<IndianSettlement> homes = new java.util.HashSet<>();
        for (IndianRaidMission m : party) {
            assertEquals(Kind.WAR, m.getKind());
            assertTrue(m.isGathering());
            assertTrue(m.getUnit().isOffensiveUnit());
            homes.add(m.getUnit().getHomeIndianSettlement());
        }
        assertEquals("from both villages", 2, homes.size());
        this.ai.sendWarParties(new LogBuilder(0));
        assertEquals("one party", party.size(), this.ai.getRaiders().size());
        assertEquals(now() + NativeAIPlayer.TURNS_BETWEEN_PARTIES,
                     aim().getWar(this.dutch).nextParty);

        final int people = this.colony.getUnitCount();
        int left = -1, first = -1, last = -1;
        for (int i = 0; i < 40 && !this.ai.getRaiders().isEmpty(); i++) {
            if (left < 0) {
                for (IndianRaidMission m : party) {
                    assertTrue("nobody goes ahead", m.getUnit().getTile()
                        .getDistanceTo(this.colony.getTile()) >= 4);
                }
            }
            turn();
            if (left < 0 && !party.get(0).isGathering()) left = i;
        }
        assertTrue("" + left, left >= 0 && left <= 6);
        assertTrue("they come home", this.ai.getRaiders().isEmpty());
        final War war = aim().getWar(this.dutch);
        assertTrue("they fought", war.won + war.lost > 0);
        assertTrue(this.colony.isDisposed() || this.colony.getUnitCount() <= people);
    }

    /** In a war they find out where the enemy lives. */
    public void testFindEnemy() {
        start("model.nation.tupi", 12);
        stance(this.french, Stance.PEACE);
        final Colony near = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(11, 11)).initialColonists(2)
            .player(this.french).build();
        final Colony far = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(14, 3)).initialColonists(2)
            .player(this.french).build();
        for (Colony c : new Colony[] { near, far }) {
            c.getTile().setExplored(this.natives, false);
            assertFalse(NativeKnowledge.knows(this.natives, c));
        }
        war(this.french);
        assertTrue(NativeKnowledge.knows(this.natives, near));
        assertFalse("only one", NativeKnowledge.knows(this.natives, far));
        assertSame(near, party().get(0).getTown());
    }

    /** A small people sends a small party. */
    public void testFew() {
        start("model.nation.tupi", 5);
        war(this.dutch);
        assertEquals(3, party().size());
    }

    /** With too few people there is no party. */
    public void testTooFew() {
        start("model.nation.tupi", 4);
        war(this.dutch);
        assertTrue(party().isEmpty());
    }

    /** In the middle of it the game can be saved. */
    public void testSaveParty() throws Exception {
        start("model.nation.tupi", 12);
        war(this.dutch);
        final IndianRaidMission m = party().get(0);
        final String gathering = write(m);
        assertTrue(gathering, gathering.contains("gather=\""));
        final IndianRaidMission read = new IndianRaidMission(
            ServerTestHelper.getServer().getAIMain(), m.getAIUnit(),
            reader(gathering));
        assertTrue(read.isGathering());
        assertEquals(Kind.WAR, read.getKind());
        assertEquals(gathering, write(read));
        m.getAIUnit().setMission(m);
        for (int i = 0; i < 10 && m.isGathering(); i++) turn();
        assertFalse(m.isGathering());
        final String under = write(m);
        assertFalse(under, under.contains("gather=\""));
        assertFalse(under, under.contains("size=\"0\""));
        assertEquals(under, write(new IndianRaidMission(ServerTestHelper
                    .getServer().getAIMain(), m.getAIUnit(), reader(under))));
    }

    private static String write(IndianRaidMission m) throws Exception {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            m.toXML(xw);
        }
        return sw.toString();
    }

    /** Half of them dead: they turn back, and it was a failure. */
    public void testRetreat() {
        start("model.nation.tupi", 12);
        war(this.dutch);
        final List<IndianRaidMission> party = party();
        for (int i = 0; i < 10 && party.get(0).isGathering(); i++) turn();
        final War war = aim().getWar(this.dutch);
        assertEquals(0, war.failed);
        war.lost += party.size();
        turn();
        assertEquals("once for all of them", 1, war.failed);
        for (IndianRaidMission m : this.ai.getRaiders()) assertTrue(m.isGoingHome());
        assertEquals(now() - 1 + NativeAIPlayer.TURNS_BETWEEN_PARTIES,
                     war.nextParty);
    }

    /** Peace, and they go home. */
    public void testPeace() {
        start("model.nation.tupi", 12);
        war(this.dutch);
        party();
        stance(this.dutch, Stance.PEACE);
        mood(this.dutch, Tension.Level.HATEFUL);
        NativeStrategy.turn(this.natives, usual());
        assertNull(aim().getWar(this.dutch));
        turn();
        for (IndianRaidMission m : this.ai.getRaiders()) assertTrue(m.isGoingHome());
        for (int i = 0; i < 20 && !this.ai.getRaiders().isEmpty(); i++) turn();
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    /** What they are after is gone, or where they gather. */
    public void testNothingLeft() {
        start("model.nation.tupi", 12);
        war(this.dutch);
        party();
        this.dutch.csDisposeSettlement(this.colony, new ChangeSet());
        turn();
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    private int peaceChance() {
        final DiplomaticTrade dt = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, this.dutch, this.natives, null, 0);
        dt.add(new StanceTradeItem(this.game, this.dutch, this.natives,
                                   Stance.PEACE));
        return NativeDiplomacy.getChance(dt);
    }

    /** A war is not over the next day, unless they had enough of it. */
    public void testWarLasts() {
        start();
        war(this.dutch);
        final War war = aim().getWar(this.dutch);
        war.proud = false;
        final int young = peaceChance();
        NativeRelations.getGrudge(this.natives, this.dutch).settle(100);
        assertEquals(Stance.WAR,
                     NativeRelations.getStance(this.natives, this.dutch));
        war.failed = NativeStrategy.FAILURES;
        assertTrue(NativeStrategy.isLosing(this.natives, this.dutch));
        assertTrue(peaceChance() > 2 * young);
        assertEquals(Stance.CEASE_FIRE,
                     NativeRelations.getStance(this.natives, this.dutch));
        war.failed = 0;
        war.lost = war.fighters / 3 + 1;
        assertTrue("too many dead",
                   NativeStrategy.isLosing(this.natives, this.dutch));
        war.proud = true;
        assertFalse("never", NativeStrategy.isLosing(this.natives, this.dutch));
        war.lost = 0;
        for (int i = 0; i < NativeStrategy.WAR_TURNS; i++) {
            assertTrue(NativeStrategy.isYoungWar(this.natives, this.dutch));
            nextTurn();
        }
        assertFalse(NativeStrategy.isYoungWar(this.natives, this.dutch));
        assertEquals(Stance.CEASE_FIRE,
                     NativeRelations.getStance(this.natives, this.dutch));
    }

    /** One chief in ten is too proud. */
    public void testProud() {
        start();
        int proud = 0;
        for (int i = 0; i < 400; i++) {
            nextTurn();
            NativeStrategy.beginWar(this.natives, this.dutch);
            if (aim().getWar(this.dutch).proud) proud++;
        }
        assertTrue("" + proud, proud > 15 && proud < 70);
    }

    /** Fights in a war are counted, for the war with who fought. */
    public void testCount() {
        start();
        war(this.dutch);
        final War war = aim().getWar(this.dutch);
        assertNull(aim().getWar(this.french));
        NativeStrategy.won(this.natives, this.dutch);
        NativeStrategy.lost(this.natives, this.dutch);
        NativeStrategy.lost(this.natives, this.french);
        NativeStrategy.lost(this.dutch, this.natives);
        assertEquals(1, war.won);
        assertEquals(1, war.lost);
    }


    private int inciteChance() {
        final DiplomaticTrade dt = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, this.french, this.natives, null, 0);
        dt.add(new InciteTradeItem(this.game, this.natives, this.french,
                                   this.dutch));
        dt.add(new GoldTradeItem(this.game, this.french, this.natives, 3000));
        this.french.setGold(5000);
        return NativeDiplomacy.getChance(dt);
    }

    /** Who can not fight, or just did, is not so easily paid for it. */
    public void testIncite() {
        start();
        final int chance = inciteChance();
        assertTrue("" + chance, chance > 80);
        war(this.dutch);
        NativeStrategy.turn(this.natives, usual());
        stance(this.dutch, Stance.PEACE);
        NativeStrategy.turn(this.natives, usual());
        assertEquals(now(), aim().getPeace(this.dutch));
        assertEquals("just had one", chance / 3, inciteChance());
        for (int i = 0; i < NativeStrategy.TIRED_TURNS; i++) nextTurn();
        assertEquals("long ago", chance, inciteChance());

        while (this.natives.getUnitCount() > 8) {
            ((ServerUnit)this.natives.getUnitSet().iterator().next()).dispose();
        }
        assertFalse(NativeStrategy.canFight(this.natives, this.dutch));
        assertEquals("not enough people", chance / 4, inciteChance());
    }

    /** Hired braves who lose outside do not lose the town by it. */
    public void testLoserFromTown() {
        start();
        final Unit hired = new ServerUnit(this.game, this.colony.getTile(),
            this.dutch, spec().getUnitType("model.unit.nativeAuxiliary"));
        final Unit brave = this.village.getUnitList().get(0);
        brave.setRole(spec().getRole("model.role.nativeWarrior"));
        brave.setLocation(this.game.getMap().getTile(10, 7));
        assertTrue(hired.isOffensiveUnit());
        assertFalse(hired.isDefensiveUnit());
        final List<CombatEffectType> all = this.game.getCombatModel()
            .generateAttackResult(new Random(1) {
                    @Override public double nextDouble() { return 0.95; }
                }, hired, brave).getEffects();
        assertEquals(CombatEffectType.LOSE, all.get(0));
        assertFalse("" + all, all.contains(
                CombatEffectType.PILLAGE_COLONY));
        assertTrue("" + all, all.size() > 1);
    }


    /** A cease-fire that comes after the alliance changes nothing. */
    public void testLateCeaseFire() {
        start();
        stance(this.dutch, this.french, Stance.WAR);
        final DiplomaticTrade dt = new DiplomaticTrade(this.game,
            TradeContext.REMOTE, this.dutch, this.french, null, 0);
        dt.add(new StanceTradeItem(this.game, this.dutch, this.french,
                                   Stance.CEASE_FIRE));
        assertTrue(dt.getItems().get(0).isValid());
        stance(this.dutch, this.french, Stance.ALLIANCE);
        assertFalse(dt.getItems().get(0).isValid());
        assertFalse(this.game.csAcceptTrade(dt, null, null, new ChangeSet()));
        assertEquals(Stance.ALLIANCE, this.dutch.getStance(this.french));
        stance(this.dutch, this.french, Stance.WAR);
        assertTrue(this.game.csAcceptTrade(dt, null, null, new ChangeSet()));
        assertEquals(Stance.CEASE_FIRE, this.french.getStance(this.dutch));
    }

    /** A village whose mood nobody ever heard of. */
    public void testUnknownMood() {
        start();
        this.second.setAlarm(this.dutch, null);
        assertEquals("model.indianSettlement.tension.unknown",
                     this.second.getAlarmLevelKey(this.dutch));
        assertEquals("model.indianSettlement.tension.unknown",
                     this.second.getAlarmLevelLabel(this.dutch).getId());
    }


    // Allies

    /** An ally goes for the settlements near those of his friend. */
    public void testForAlly() {
        start("model.nation.tupi", 12);
        final Colony far = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(1, 13)).initialColonists(3)
            .player(this.dutch).build();
        FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(14, 3)).initialColonists(3)
            .player(this.french).build();
        far.getTile().seeTile(this.natives);
        assertTrue(NativeKnowledge.knows(this.natives, far));
        final int alone = countNear(false), allied = countNear(true);
        assertTrue(alone + " " + allied, allied > alone + 10 && allied < 100);
    }

    private int countNear(boolean allied) {
        stance(this.french, (allied) ? Stance.ALLIANCE : Stance.PEACE);
        stance(this.dutch, this.french, Stance.WAR);
        war(this.dutch);
        int ret = 0;
        for (int i = 0; i < 100; i++) {
            aim().getWar(this.dutch).nextParty = 0;
            final List<IndianRaidMission> party = party();
            if (party.get(0).getTown() == this.colony) ret++;
            for (IndianRaidMission m : party) m.getAIUnit().changeMission(null);
        }
        return ret;
    }

    /** They come when their friend is attacked near them. */
    public void testHelpAlly() {
        start();
        final LogBuilder lb = new LogBuilder(0);
        final Tile gate = this.game.getMap().getTile(10, 7);
        final Unit enemy = new ServerUnit(this.game, gate, this.french,
            spec().getUnitType("model.unit.veteranSoldier"),
            spec().getRole("model.role.soldier"));
        stance(this.dutch, this.french, Stance.WAR);
        this.ai.helpAlly(lb);
        assertEquals("no ally", 0, helpers(enemy));
        stance(this.dutch, Stance.ALLIANCE);
        this.ai.helpAlly(lb);
        assertEquals("not his war", 0, helpers(enemy));
        war(this.french);
        this.ai.helpAlly(lb);
        final int n = helpers(enemy);
        assertTrue("" + n, n >= 2 && n <= 4);
        this.ai.helpAlly(lb);
        assertTrue("not all of them", helpers(enemy) <= 4);
    }

    private int helpers(Unit enemy) {
        int ret = 0;
        for (Unit u : this.natives.getUnitSet()) {
            final UnitSeekAndDestroyMission m = ServerTestHelper.getServer()
                .getAIMain().getAIUnit(u).getMission(UnitSeekAndDestroyMission.class);
            if (m != null && m.getTarget() == enemy) ret++;
        }
        return ret;
    }


    // What a player knows

    private String known(Player p) {
        return new NationSummary(this.natives, p).getAim();
    }

    public void testKnown() throws Exception {
        start();
        assertNull("nothing yet", known(this.dutch));
        want(Goal.PUSH, this.dutch);
        assertNull(known(this.dutch));
        stance(this.dutch, Stance.ALLIANCE);
        assertEquals("push", known(this.dutch));
        stance(this.dutch, Stance.PEACE);
        assertNull(known(this.dutch));

        final Unit scout = new ServerUnit(this.game,
            this.game.getMap().getTile(5, 5), this.french,
            spec().getUnitType("model.unit.seasonedScout"));
        ((ServerUnit)scout).csVisit(this.french, this.second, 0, new ChangeSet());
        assertNull("not the capital", known(this.french));
        ((ServerUnit)scout).csVisit(this.french, this.village, 0, new ChangeSet());
        assertEquals("pushOther", known(this.french));
        assertEquals(this.dutch.getId(),
            new NationSummary(this.natives, this.french).getAimTarget());
        assertNull(known(this.dutch));
        final NationSummary read = new NationSummary();
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toClient(this.french), false)) {
            new NationSummary(this.natives, this.french).toXML(xw);
        }
        read.readFromXML(reader(sw.toString()));
        assertEquals("pushOther", read.getAim());
        assertEquals(this.dutch.getId(), read.getAimTarget());
        for (int i = 0; i < NativeStrategy.NEWS_TURNS; i++) {
            assertNotNull(known(this.french));
            nextTurn();
        }
        assertNull("old news", known(this.french));

        final Unit missionary = new ServerUnit(this.game, null, this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"));
        this.village.setMissionary(missionary);
        assertEquals("push", known(this.dutch));
        for (Goal g : Goal.values()) {
            want(g, (g == Goal.PUSH || g == Goal.REVENGE) ? this.dutch : null);
            assertTrue(Messages.containsKey("report.indian.aim." + known(this.dutch)));
            assertTrue(Messages.containsKey("nativeWhy.goal." + g.getKey()));
        }
    }

    /** All of it in the debug mode. */
    public void testExplain() {
        start();
        assertTrue(NativeStrategy.explain(this.natives, this.dutch).isEmpty());
        mood(this.dutch, Tension.Level.DISPLEASED);
        NativeStrategy.choose(this.natives, new Random(2));
        want(Goal.PUSH, this.dutch);
        war(this.dutch);
        final List<String> all = NativeStrategy.explain(this.natives, this.dutch);
        assertEquals("" + all, 4, all.size());
        for (String s : all) assertFalse(s, s.contains("nativeWhy") || s.contains("%goal"));
        for (Kind k : Kind.values()) assertTrue(Messages.containsKey(k.getKey()));
        assertTrue(Messages.containsKey("nativePressure.warning"));
    }
}
