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
import java.util.ArrayList;
import java.util.List;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.CombatModel;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Unit;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Braves that raid a colony together: {@link IndianRaidMission}. */
public class IndianRaidMissionTest extends FreeColTestCase {

    private static final GoodsType muskets = spec().getGoodsType("model.goods.muskets");
    private static final GoodsType furs = spec().getGoodsType("model.goods.furs");

    private Game game;
    private AIMain aiMain;
    private IndianSettlement camp;
    private Colony colony;
    private Player owner, natives;
    private String tribe = "model.nation.tupi";
    private NativeAIPlayer ai;


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void start(int braves, int colonists, Tension.Level level) {
        start(braves, colonists, level, "model.nation.dutch");
    }

    private void start(int braves, int colonists, Tension.Level level,
                       String nation) {
        this.game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.plains"), true));
        this.aiMain = ServerTestHelper.getServer().getAIMain();
        final Map map = this.game.getMap();
        this.camp = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.game.getPlayerByNationId(this.tribe))
            .settlementTile(map.getTile(6, 5)).initialBravesInCamp(braves).build();
        for (Unit u : this.camp.getUnitList()) u.setHomeIndianSettlement(this.camp);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(map.getTile(6, 13)).initialColonists(colonists)
            .player(this.game.getPlayerByNationId(nation)).build();
        this.owner = this.colony.getOwner();
        this.natives = this.camp.getOwner();
        this.ai = (NativeAIPlayer)this.aiMain.getAIPlayer(this.natives);
        Player.makeContact(this.owner, this.natives);
        this.camp.setContacted(this.owner);
        this.owner.setStance(this.natives, Stance.PEACE);
        this.natives.setStance(this.owner, Stance.PEACE);
        attitude(level);
    }

    private void attitude(Tension.Level level) {
        this.camp.setAlarm(this.owner, new Tension(level.getLimit()));
        assertEquals(level, this.camp.getAlarm(this.owner).getLevel());
    }

    private void nextTurn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Unit u : this.natives.getUnitSet()) {
            u.setMovesLeft(u.getInitialMovesLeft());
        }
    }

    private void waitForRaid(boolean wanted) {
        while (NativeRelations.will(this.camp, this.owner,
                NativeRelations.Effect.RAID) != wanted) nextTurn();
    }

    /** A raid that goes as the chief wants it. */
    private List<IndianRaidMission> send() {
        return send(IndianRaidMission.Kind.USUAL);
    }

    private List<IndianRaidMission> send(IndianRaidMission.Kind kind) {
        this.game.setCurrentPlayer(this.natives);
        assertTrue(this.ai.sendParty(this.camp, this.colony, kind) >= 2);
        return this.ai.getRaiders();
    }

    /** What the computer player makes of it. */
    private List<IndianRaidMission> decide() {
        waitForRaid(true);
        this.game.setCurrentPlayer(this.natives);
        this.ai.sendRaiders(new LogBuilder(0));
        return this.ai.getRaiders();
    }

    /** One turn of all raiders. */
    private void turn() throws Exception {
        this.game.setCurrentPlayer(this.natives);
        for (IndianRaidMission m : new ArrayList<>(this.ai.getRaiders())) {
            if (m.getUnit().isDisposed()) continue;
            if (m.isValid()) m.doMission(new LogBuilder(0));
        }
        Thread.sleep(50); // The colony answers in a thread of its own
        nextTurn();
    }

    private int away() {
        int max = 0;
        for (IndianRaidMission m : this.ai.getRaiders()) {
            max = Math.max(max, m.getUnit().getTile()
                .getDistanceTo(this.camp.getTile()));
        }
        return max;
    }

    private void soldiers(int n) {
        for (int i = 0; i < n; i++) {
            new ServerUnit(this.game, this.colony.getTile(), this.owner,
                spec().getUnitType("model.unit.veteranSoldier"),
                spec().getRole("model.role.dragoon"));
        }
    }


    /** Only the angry go, half of them at most, and not all the time. */
    public void testWhoGoes() {
        start(8, 3, Tension.Level.DISPLEASED);
        waitForRaid(false);
        this.ai.sendRaiders(new LogBuilder(0));
        assertTrue("not angry", this.ai.getRaiders().isEmpty());
        attitude(Tension.Level.ANGRY);
        waitForRaid(false);
        this.ai.sendRaiders(new LogBuilder(0));
        assertTrue("not in the mood", this.ai.getRaiders().isEmpty());

        final List<IndianRaidMission> party = decide();
        assertEquals(4, party.size());
        for (IndianRaidMission m : party) {
            assertTrue("armed", m.getUnit().isOffensiveUnit());
            assertSame(this.colony, m.getTarget());
            assertSame(m, this.aiMain.getAIUnit(m.getUnit()).getMission());
        }
        assertEquals("one party", 4, decide().size());

        for (IndianRaidMission m : party) {
            this.aiMain.getAIUnit(m.getUnit()).changeMission(null);
        }
        final int left = this.game.getTurn().getNumber();
        while (decide().isEmpty()) nextTurn();
        final int rest = this.game.getTurn().getNumber() - left;
        assertTrue("a rest: " + rest, rest >= 8 && rest <= 100);
    }

    public void testNotFromSmallCamp() {
        start(3, 3, Tension.Level.HATEFUL);
        assertTrue(decide().isEmpty());
    }

    public void testNoRaidOnAllies() {
        start(8, 3, Tension.Level.HATEFUL);
        waitForRaid(true);
        this.natives.setStance(this.owner, Stance.ALLIANCE);
        this.owner.setStance(this.natives, Stance.ALLIANCE);
        this.ai.sendRaiders(new LogBuilder(0));
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    /** They come together, and what they take is brought home. */
    public void testLoot() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        this.colony.addGoods(muskets, 40); // Not enough to arm anyone
        this.colony.addGoods(furs, 100);
        final int people = this.colony.getUnitCount();
        assertEquals(4, send().size());
        int near = 0;
        for (int i = 0; i < 30 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.ANGRY);
            turn();
            near = Math.max(near, away());
        }
        assertTrue("they went there: " + near, near >= 3);
        assertTrue("all done", this.ai.getRaiders().isEmpty());
        assertFalse("not destroyed", this.colony.isDisposed());
        assertTrue(this.colony.getUnitCount() >= people - 1);
        assertTrue("arms before all: " + this.colony.getGoodsCount(muskets),
                   this.colony.getGoodsCount(muskets) < 40);
        assertEquals("furs are left", 100, this.colony.getGoodsCount(furs));
        assertTrue("brought home", this.camp.getGoodsCount(muskets) > 0);
        assertEquals(Stance.PEACE, this.natives.getStance(this.owner));
    }

    /** Who gets what he asks for goes home, and the others with him. */
    public void testPaid() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        final List<IndianRaidMission> party = send();
        party.get(0).setSucceeded(true);
        for (IndianRaidMission m : party) {
            assertTrue(m.isGoingHome());
            assertSame(this.camp, m.getTarget());
        }
    }

    /** Where it is refused they fight for it, but only in the next turn. */
    public void testRefused() throws Exception {
        this.tribe = "model.nation.cherokee"; // The Tupi would just take it
        start(8, 3, Tension.Level.ANGRY, "model.nation.english");
        assertFalse(net.sf.freecol.common.model.NativeCharacter
                    .of(this.natives).isRaider());
        this.colony.addGoods(muskets, 40);
        send();
        int demanded = -1, fought = -1;
        for (int i = 0; i < 30 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.ANGRY);
            turn();
            if (demanded < 0 && any(this.ai.getRaiders(),
                    m -> !write(m).contains("demanded=\"-1\""))) demanded = i;
            if (fought < 0 && (this.natives.getUnitCount() < 8
                    || this.colony.getGoodsCount(muskets) < 40)) fought = i;
        }
        assertTrue(this.ai.getRaiders().isEmpty());
        assertTrue("time to prepare: " + demanded, demanded >= 3);
        assertTrue("asked first: " + demanded + " " + fought,
                   demanded >= 0 && fought > demanded);
        assertFalse(this.colony.isDisposed());
        assertEquals(Stance.PEACE, this.natives.getStance(this.owner));
    }

    /** The hateful do not ask. */
    public void testHateful() throws Exception {
        start(8, 3, Tension.Level.HATEFUL, "model.nation.dutch");
        this.colony.addGoods(muskets, 40);
        final int people = this.colony.getUnitCount();
        send();
        boolean fought = false;
        for (int i = 0; i < 40 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.HATEFUL);
            for (IndianRaidMission m : this.ai.getRaiders()) {
                assertTrue(write(m).contains("demanded=\"-1\""));
            }
            turn();
            fought |= this.natives.getUnitCount() < 8 || this.colony.isDisposed()
                || this.colony.getUnitCount() < people
                || this.colony.getGoodsCount(muskets) < 40;
        }
        assertTrue(fought);
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    /** Soldiers in the colony keep the angry away. */
    public void testTooStrong() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        soldiers(1);
        this.colony.addGoods(muskets, 40);
        final int braves = this.natives.getUnitCount(),
            people = this.owner.getUnitCount();
        send();
        int near = 0;
        for (int i = 0; i < 30 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.ANGRY);
            turn();
            near = Math.max(near, away());
        }
        assertTrue("" + near, near >= 3);
        assertTrue(this.ai.getRaiders().isEmpty());
        assertEquals("no fight", braves, this.natives.getUnitCount());
        assertEquals("no fight", people, this.owner.getUnitCount());
    }

    /** A gift in time makes them turn back. */
    public void testCalmed() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        final List<IndianRaidMission> party = send();
        turn();
        attitude(Tension.Level.DISPLEASED);
        turn();
        for (IndianRaidMission m : party) assertTrue(m.isGoingHome());
        for (int i = 0; i < 10 && !this.ai.getRaiders().isEmpty(); i++) turn();
        assertTrue(this.ai.getRaiders().isEmpty());
    }

    /** What the winner does to the last colonist. */
    public void testOnlyTheHatefulDestroy() {
        start(8, 1, Tension.Level.ANGRY);
        this.owner.setGold(0);
        final Unit brave = send().get(0).getUnit(),
            last = this.colony.getUnitList().get(0);
        brave.setLocation(this.colony.getTile().getNeighbourOrNull(
                net.sf.freecol.common.model.Direction.N));
        for (int i = 0; i < 200; i++) {
            for (CombatEffectType e : fight(brave, last, i)) {
                assertFalse("angry", e == CombatEffectType.DESTROY_COLONY);
            }
        }
        attitude(Tension.Level.HATEFUL);
        boolean destroyed = false;
        for (int i = 0; i < 200; i++) {
            destroyed |= fight(brave, last, i)
                .contains(CombatEffectType.DESTROY_COLONY);
        }
        assertTrue("hateful", destroyed);
        this.colony.addGoods(furs, 100);
        attitude(Tension.Level.ANGRY);
        boolean pillaged = false;
        for (int i = 0; i < 200; i++) {
            final List<CombatEffectType> l = fight(brave, last, i);
            if (l.get(0) != CombatEffectType.WIN) continue;
            assertTrue("" + l, l.contains(CombatEffectType.PILLAGE_COLONY));
            pillaged = true;
        }
        assertTrue(pillaged);
    }

    private List<CombatEffectType> fight(Unit brave, Unit last, int seed) {
        final CombatModel cm = this.game.getCombatModel();
        return cm.generateAttackResult(new java.util.Random(seed * 7919L),
                                       brave, last).getEffects();
    }

    /** A raid goes on in a loaded game, and the nation keeps its rest. */
    public void testSerialization() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        waitForRaid(true);
        this.game.setCurrentPlayer(this.natives);
        this.ai.sendRaiders(new LogBuilder(0));
        final IndianRaidMission m = this.ai.getRaiders().get(0);
        assertTrue(write(m), write(m).contains("kind="));
        final AIUnit aiUnit = this.aiMain.getAIUnit(m.getUnit());
        final String s = write(m);
        final IndianRaidMission copy;
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(s))) {
            xr.nextTag();
            copy = new IndianRaidMission(this.aiMain, aiUnit, xr);
        }
        assertSame(this.colony, copy.getTarget());
        assertTrue(copy.isValid());
        assertEquals(s, write(copy));

        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            this.ai.toXML(xw);
        }
        assertTrue(sw.toString(), sw.toString().contains("nextRaid=\""));
        assertFalse(sw.toString().contains("nextRaid=\"0\""));
        this.ai.dispose();
        final NativeAIPlayer again;
        try (FreeColXMLReader xr = new FreeColXMLReader(
                new StringReader(sw.toString()))) {
            xr.nextTag();
            again = new NativeAIPlayer(this.aiMain, xr);
        }
        final StringWriter sw2 = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw2,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            again.toXML(xw);
        }
        assertEquals(sw.toString(), sw2.toString());
    }

    private static String write(Mission m) {
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            m.toXML(xw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sw.toString();
    }

    /** How often does what happen? */
    public void testKinds() {
        start(8, 3, Tension.Level.ANGRY);
        final java.util.Map<IndianRaidMission.Kind, Integer> n
            = new java.util.EnumMap<>(IndianRaidMission.Kind.class);
        for (int i = 0; i < 300; i++) {
            while (this.ai.getRaiders().isEmpty()) {
                nextTurn();
                decide();
            }
            n.merge(this.ai.getRaiders().get(0).getKind(), 1, Integer::sum);
            for (IndianRaidMission m : this.ai.getRaiders()) {
                this.aiMain.getAIUnit(m.getUnit()).changeMission(null);
            }
        }
        assertNull("" + n, n.get(IndianRaidMission.Kind.HOTHEADS));
        assertEquals("" + n, 45, n.get(IndianRaidMission.Kind.FORGOTTEN), 25);
        assertEquals("" + n, 45, n.get(IndianRaidMission.Kind.IMPATIENT), 25);
        assertTrue("" + n, n.get(IndianRaidMission.Kind.USUAL) > 150);
    }

    /** Now and then two leave though all is well, but never to an ally. */
    public void testHotheads() throws Exception {
        start(8, 3, Tension.Level.CONTENT);
        this.colony.addGoods(muskets, 40);
        this.natives.setStance(this.owner, Stance.ALLIANCE);
        for (int i = 0; i < 5000; i++) {
            nextTurn();
            this.game.setCurrentPlayer(this.natives);
            this.ai.sendRaiders(new LogBuilder(0));
            assertTrue("allies", this.ai.getRaiders().isEmpty());
        }
        this.natives.setStance(this.owner, Stance.PEACE);
        int turns = 0;
        while (this.ai.getRaiders().isEmpty()) {
            nextTurn();
            this.game.setCurrentPlayer(this.natives);
            this.ai.sendRaiders(new LogBuilder(0));
            assertTrue("" + turns, ++turns < 20000);
        }
        assertEquals(2, this.ai.getRaiders().size());
        for (IndianRaidMission m : this.ai.getRaiders()) {
            assertEquals(IndianRaidMission.Kind.HOTHEADS, m.getKind());
        }
        final int before = this.game.getTurn().getNumber();
        for (int i = 0; i < 30 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.CONTENT);
            for (IndianRaidMission m : this.ai.getRaiders()) {
                assertTrue("no demand", write(m).contains("demanded=\"-1\""));
            }
            turn();
        }
        assertTrue(this.ai.getRaiders().isEmpty());
        assertTrue("they did attack", this.camp.getAnnoyance(this.owner) != null
            && this.camp.getAnnoyance(this.owner).getRaidTurn() >= before);
        assertFalse(this.colony.isDisposed());
        assertEquals(Stance.PEACE, this.natives.getStance(this.owner));
    }

    /** Who was not warned gets the demand as soon as they arrive. */
    public void testForgotten() throws Exception {
        final int usual = turnsToDemand(IndianRaidMission.Kind.USUAL);
        ServerTestHelper.stopServerGame();
        final int forgotten = turnsToDemand(IndianRaidMission.Kind.FORGOTTEN);
        assertEquals("next door", 1, forgotten);
        assertEquals(4, usual);
    }

    private int turnsToDemand(IndianRaidMission.Kind kind) throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        this.colony.addGoods(furs, 100);
        for (IndianRaidMission m : send(kind)) {
            m.getUnit().setLocation(this.colony.getTile().getNeighbourOrNull(
                    net.sf.freecol.common.model.Direction.N));
        }
        for (int i = 1; i < 10; i++) {
            attitude(Tension.Level.ANGRY);
            turn();
            if (any(this.ai.getRaiders(),
                    m -> !write(m).contains("demanded=\"-1\""))) return i;
        }
        return -1;
    }

    /** The impatient fight even against a strong colony. */
    public void testImpatient() throws Exception {
        start(8, 3, Tension.Level.ANGRY);
        soldiers(3);
        final int braves = this.natives.getUnitCount();
        send(IndianRaidMission.Kind.IMPATIENT);
        for (int i = 0; i < 30 && !this.ai.getRaiders().isEmpty(); i++) {
            attitude(Tension.Level.ANGRY);
            turn();
        }
        assertTrue(this.ai.getRaiders().isEmpty());
        assertTrue("a fight", this.natives.isRaiding(this.owner));
        assertTrue(this.natives.getUnitCount() <= braves);
        assertFalse(this.colony.isDisposed());
    }

    /** The debug mode tells what goes on. */
    public void testExplain() {
        start(8, 3, Tension.Level.ANGRY);
        List<String> why = NativeAIPlayer.explain(this.aiMain, this.camp, this.owner);
        final String none = why.get(why.size() - 1);
        send();
        why = NativeAIPlayer.explain(this.aiMain, this.camp, this.owner);
        final String raid = why.get(why.size() - 1);
        assertFalse(none.equals(raid));
        assertTrue(raid, raid.contains(this.colony.getName()));
        assertFalse(raid, raid.contains("%"));
        assertFalse(none, none.contains("%"));
    }
}
