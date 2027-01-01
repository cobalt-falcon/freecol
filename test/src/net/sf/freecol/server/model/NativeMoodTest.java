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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.NativeRelations.Effect;
import net.sf.freecol.util.test.FreeColTestCase;


/** The mood of a native settlement, and what it does about its attitude. */
public class NativeMoodTest extends FreeColTestCase {

    private Game game;
    private ServerPlayer dutch, natives;
    private ServerIndianSettlement camp;


    private void start(String nation) {
        this.game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.natives = getServerPlayer(this.game, nation);
        this.camp = (ServerIndianSettlement)new FreeColTestCase
            .IndianSettlementBuilder(this.game).player(this.natives)
            .settlementTile(this.game.getMap().getTile(5, 8))
            .skillToTeach("model.unit.masterCottonPlanter")
            .initialBravesInCamp(4).build();
        for (Unit u : this.camp.getUnitList()) u.setHomeIndianSettlement(this.camp);
        Player.makeContact(this.natives, this.dutch);
        this.camp.setContacted(this.dutch);
        for (Player p : Arrays.asList(this.dutch, this.natives)) {
            p.setStance((p == this.dutch) ? this.natives : this.dutch, Stance.PEACE);
        }
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void attitude(Tension.Level level) {
        this.camp.setAlarm(this.dutch, new Tension(level.getLimit()));
        assertEquals(level, this.camp.getAlarm(this.dutch).getLevel());
    }

    /**
     * Go on until a settlement is in the mood for something, or not.
     */
    static void waitFor(IndianSettlement is, Player player, Effect effect,
                        boolean wanted) {
        final Game game = is.getGame();
        for (int i = 0; i < 20000; i++) {
            if (NativeRelations.will(is, player, effect) == wanted) return;
            game.setTurn(game.getTurn().next());
        }
        fail("never " + effect + " " + wanted);
    }

    private Unit unit(Tile tile, String type, String role) {
        final Unit u = new ServerUnit(this.game, tile, this.dutch,
            spec().getUnitType(type), spec().getRole(role));
        this.dutch.exploreForUnit(u);
        return u;
    }

    private Unit next(String type, String role) {
        final Unit u = unit(this.camp.getTile().getNeighbourOrNull(Direction.N),
                            type, role);
        u.setMovesLeft(u.getInitialMovesLeft());
        return u;
    }


    /** A mood lasts, and in the long run it does what the table says. */
    public void testChances() {
        start("model.nation.tupi");
        final int n = 4000;
        final int[][] did = new int[Effect.values().length][5];
        int changes = 0, last = -1;
        for (int i = 0; i < n * NativeRelations.MOOD_TURNS; i++) {
            this.game.setTurn(this.game.getTurn().next());
            final int mood = NativeRelations.getMood(this.camp, this.dutch);
            assertTrue(mood >= 1 && mood <= 100);
            if (mood != last) changes++;
            last = mood;
            if (i % NativeRelations.MOOD_TURNS != 0) continue;
            for (Tension.Level level : Tension.Level.values()) {
                this.camp.setAlarm(this.dutch, new Tension(level.getLimit()));
                for (Effect e : Effect.values()) {
                    if (NativeRelations.will(this.camp, this.dutch, e)) {
                        did[e.ordinal()][level.ordinal()]++;
                    }
                }
                // Only the happy bring gifts in every mood
                assertFalse("friend and foe at once", level != Tension.Level.HAPPY
                    && NativeRelations.will(this.camp, this.dutch, Effect.GIFT)
                        && NativeRelations.will(this.camp, this.dutch, Effect.RAID));
            }
        }
        assertTrue("" + changes, changes <= n + 1 && changes > n * 9 / 10);
        for (Effect e : Effect.values()) {
            for (Tension.Level level : Tension.Level.values()) {
                this.camp.setAlarm(this.dutch, new Tension(level.getLimit()));
                final int chance = NativeRelations.getChance(this.camp,
                                                             this.dutch, e);
                assertEquals(e + " " + level, (double)chance,
                    100.0 * did[e.ordinal()][level.ordinal()] / n, 3.5);
            }
        }
    }

    /** Character counts for a raid, and allies never do it. */
    public void testRaidChance() {
        for (String s : new String[] { "tupi", "inca", "sioux", "arawak" }) {
            start("model.nation." + s);
            final int percent = NativeCharacter.of(this.natives).getRaidPercent();
            attitude(Tension.Level.ANGRY);
            assertEquals(60 * percent / 100, NativeRelations
                .getChance(this.camp, this.dutch, Effect.RAID));
            attitude(Tension.Level.HAPPY);
            assertTrue(NativeRelations
                .getChance(this.camp, this.dutch, Effect.RAID) > 0);
            attitude(Tension.Level.HATEFUL);
            this.natives.setStance(this.dutch, Stance.ALLIANCE);
            assertEquals("Angry people of an ally, sometimes (alpha 8)",
                Math.min(100, 90 * percent / 100) / 3, NativeRelations
                .getChance(this.camp, this.dutch, Effect.RAID));
            ServerTestHelper.stopServerGame();
        }
        assertEquals(150, NativeCharacter.WARRIOR.getRaidPercent());
        assertEquals(50, NativeCharacter.PEACEMAKER.getRaidPercent());
    }

    /** One of a content settlement attacks, and the chief is sorry. */
    public void testLoner() {
        start("model.nation.tupi");
        final Colony colony = getStandardColony(1, 9, 4);
        assertEquals(this.dutch, colony.getOwner());
        final Tile ours = this.game.getMap().getTile(5, 11),
            theirs = ours.getNeighbourOrNull(Direction.N);
        final Unit wanderer = unit(ours, "model.unit.freeColonist",
                                   "model.role.default");
        final Unit guard = unit(colony.getTile(), "model.unit.veteranSoldier",
                                "model.role.soldier");
        final Unit brave = new ServerUnit(this.game, theirs, this.natives,
            spec().getUnitType("model.unit.brave"),
            spec().getRole("model.role.nativeWarrior"));
        brave.changeHomeIndianSettlement(this.camp);
        final Unit other = new ServerUnit(this.game, theirs, this.natives,
            spec().getUnitType("model.unit.brave"),
            spec().getRole("model.role.nativeWarrior"));
        other.changeHomeIndianSettlement(this.camp);
        final AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        final AIUnit aiu = aiMain.getAIUnit(brave);
        final NativeAIPlayer ai = (NativeAIPlayer)aiMain.getAIPlayer(this.natives);

        attitude(Tension.Level.CONTENT);
        waitFor(this.camp, this.dutch, Effect.RAID, false);
        assertFalse(NativeRelations.isHostile(brave, this.dutch));
        assertNotNull(UnitSeekAndDestroyMission.invalidMissionReason(aiu, wanderer));

        waitFor(this.camp, this.dutch, Effect.RAID, true);
        assertTrue(NativeRelations.isLoner(brave, this.dutch));
        assertTrue(NativeRelations.isHostile(brave, this.dutch));
        assertNull(UnitSeekAndDestroyMission.invalidMissionReason(aiu, wanderer));
        assertTrue(ai.isTargetValidForSeekAndDestroy(brave, ours));
        assertNotNull("settlements are left alone",
            UnitSeekAndDestroyMission.invalidMissionReason(aiu, colony));
        assertFalse(ai.isTargetValidForSeekAndDestroy(brave, colony.getTile()));
        guard.setLocation(this.game.getMap().getTile(1, 1));
        assertNull("unless nobody stands guard",
            UnitSeekAndDestroyMission.invalidMissionReason(aiu, colony));
        assertTrue(ai.isTargetValidForSeekAndDestroy(brave, colony.getTile()));

        final ChangeSet cs = new ChangeSet();
        this.natives.csCombat(brave, wanderer, new ArrayList<>(Arrays.asList(
                    CombatEffectType.LOSE, CombatEffectType.SLAUGHTER_UNIT)),
            new Random(1), cs);
        assertTrue(cs.toString() + sent(cs), sent(cs).contains("nativeRaid.loner"));
        assertFalse(sent(cs).contains("nativeRaid.settlement"));
        assertEquals(Stance.PEACE, this.natives.getStance(this.dutch));
        assertEquals(Stance.PEACE, this.dutch.getStance(this.natives));
        assertTrue(this.natives.isRaiding(this.dutch));
        assertFalse("One in a mood", NativeRelations.isHostile(other, this.dutch));

        // That is remembered, and another time it can happen again
        final int turn = this.camp.getAnnoyance(this.dutch).getRaidTurn();
        assertEquals(this.game.getTurn().getNumber(), turn);
        for (int i = 0; i < NativeRelations.MOOD_TURNS; i++) {
            this.game.setTurn(this.game.getTurn().next());
        }
        waitFor(this.camp, this.dutch, Effect.RAID, true);
        assertTrue(NativeRelations.isHostile(other, this.dutch));

        // The angry come for all we have
        attitude(Tension.Level.HATEFUL);
        waitFor(this.camp, this.dutch, Effect.RAID, true);
        assertFalse(NativeRelations.isLoner(other, this.dutch));
        assertTrue(ai.isTargetValidForSeekAndDestroy(other, ours)
            || ours.getFirstUnit() == null);
        assertNull(UnitSeekAndDestroyMission
            .invalidMissionReason(aiMain.getAIUnit(other), colony));
    }

    private String sent(ChangeSet cs) {
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
                = new net.sf.freecol.common.io.FreeColXMLWriter(sw,
                    net.sf.freecol.common.io.FreeColXMLWriter.WriteScope
                        .toClient(this.dutch))) {
            final net.sf.freecol.common.networking.Message m = cs.build(this.dutch);
            if (m != null) m.toXML(xw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sw.toString();
    }

    /** A treasure without an escort is three times as tempting. */
    public void testEasyPrize() {
        start("model.nation.cherokee");
        final Tile road = this.game.getMap().getTile(5, 11),
            near = road.getNeighbourOrNull(Direction.N);
        final Unit wagon = unit(road, "model.unit.wagonTrain", "model.role.default");
        final Unit brave = new ServerUnit(this.game, near, this.natives,
            spec().getUnitType("model.unit.brave"),
            spec().getRole("model.role.nativeWarrior"));
        brave.changeHomeIndianSettlement(this.camp);
        attitude(Tension.Level.DISPLEASED);

        assertFalse("empty", NativeRelations.isEasyPrize(road));
        final double empty = countHostile(brave, road);
        wagon.addGoods(spec().getGoodsType("model.goods.cloth"), 50);
        assertTrue(NativeRelations.isEasyPrize(road));
        final double loaded = countHostile(brave, road);
        assertEquals(15.0, empty, 3.0);
        assertEquals(45.0, loaded, 4.0);
        unit(road, "model.unit.veteranSoldier", "model.role.soldier");
        assertFalse("escort", NativeRelations.isEasyPrize(road));
        assertEquals(15.0, countHostile(brave, road), 3.0);

        this.natives.setStance(this.dutch, Stance.ALLIANCE);
        assertEquals("allies", 0.0, countHostile(brave, road));
    }

    private double countHostile(Unit brave, Tile tile) {
        final int n = 3000;
        int ret = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < NativeRelations.MOOD_TURNS; j++) {
                this.game.setTurn(this.game.getTurn().next());
            }
            if (NativeRelations.isHostile(brave, this.dutch, tile)) ret++;
        }
        return 100.0 * ret / n;
    }

    /** The owner of the colony hears of a raid, with all the names. */
    public void testRaidMessages() {
        start("model.nation.tupi");
        final Colony colony = getStandardColony(1, 9, 4);
        for (String key : new String[] { "nativeWarParty.warning",
                                         "nativeWarParty.forgotten",
                                         "nativeWarParty.impatient",
                                         "nativeWarParty.turnedBack" }) {
            assertTrue(Messages.containsKey(key));
            final ChangeSet cs = new ChangeSet();
            NativeRelations.csTellRaid(key, this.camp, this.camp.getName(), colony, 3, cs);
            final String s = sent(cs);
            assertTrue(s, s.contains(key) && s.contains(colony.getName())
                && s.contains(this.camp.getName()));
        }
        // And nothing goes wrong when there is nobody to tell
        NativeRelations.tellRaid("nativeWarParty.warning", this.camp, colony, 2);
    }

    /** Sent back by friends, killed by the angry, or let in by either. */
    public void testMissionary() {
        start("model.nation.tupi");
        final InGameController igc = ServerTestHelper.getInGameController();
        final String type = "model.unit.jesuitMissionary",
            role = "model.role.missionary";
        attitude(Tension.Level.DISPLEASED);
        waitFor(this.camp, this.dutch, Effect.ACCEPT_MISSIONARY, false);
        final ServerUnit sent = (ServerUnit)next(type, role);
        String s = sent(igc.establishMission(this.dutch, sent, this.camp));
        assertTrue(s, s.contains("mission.notNow"));
        assertFalse(sent.isDisposed());
        assertEquals(0, sent.getMovesLeft());
        assertFalse(this.camp.hasMissionary());

        attitude(Tension.Level.ANGRY);
        waitFor(this.camp, this.dutch, Effect.ACCEPT_MISSIONARY, false);
        s = sent(igc.establishMission(this.dutch, sent, this.camp));
        assertTrue(s, s.contains("mission.tension.angry"));
        assertTrue(sent.isDisposed());

        waitFor(this.camp, this.dutch, Effect.ACCEPT_MISSIONARY, true);
        s = sent(igc.establishMission(this.dutch, (ServerUnit)next(type, role),
                                      this.camp));
        assertTrue(s, s.contains("mission.reluctant"));
        assertTrue(this.camp.hasMissionary(this.dutch));
    }

    public void testTeach() {
        start("model.nation.tupi");
        final InGameController igc = ServerTestHelper.getInGameController();
        final ServerUnit pupil = (ServerUnit)next("model.unit.freeColonist",
                                                  "model.role.default");
        attitude(Tension.Level.DISPLEASED);
        waitFor(this.camp, this.dutch, Effect.TEACH, false);
        igc.learnFromIndianSettlement(this.dutch, pupil, this.camp);
        assertEquals("model.unit.freeColonist", pupil.getType().getId());
        assertEquals(0, pupil.getMovesLeft());

        attitude(Tension.Level.ANGRY);
        waitFor(this.camp, this.dutch, Effect.TEACH, true);
        igc.learnFromIndianSettlement(this.dutch, pupil, this.camp);
        assertEquals("model.unit.masterCottonPlanter", pupil.getType().getId());

        this.camp.setLearnableSkill(pupil.getType());
        attitude(Tension.Level.HATEFUL);
        waitFor(this.camp, this.dutch, Effect.TEACH, false);
        final ServerUnit victim = (ServerUnit)next("model.unit.freeColonist",
                                                   "model.role.default");
        igc.learnFromIndianSettlement(this.dutch, victim, this.camp);
        assertTrue(victim.isDisposed());
    }

    public void testTrader() {
        start("model.nation.tupi");
        final Unit wagon = next("model.unit.wagonTrain", "model.role.default");
        wagon.addGoods(spec().getGoodsType("model.goods.cloth"), 50);
        attitude(Tension.Level.DISPLEASED);
        waitFor(this.camp, this.dutch, Effect.RECEIVE_TRADER, false);
        assertEquals(TradeTalk.Answer.NOT_NOW, welcome(wagon));
        waitFor(this.camp, this.dutch, Effect.RECEIVE_TRADER, true);
        assertEquals(TradeTalk.Answer.WELCOME, welcome(wagon));

        attitude(Tension.Level.ANGRY);
        waitFor(this.camp, this.dutch, Effect.RECEIVE_TRADER, false);
        assertEquals(TradeTalk.Answer.HOSTILE, welcome(wagon));
        wagon.addGoods(spec().getGoodsType("model.goods.muskets"), 50);
        assertEquals("always arms", TradeTalk.Answer.WELCOME, welcome(wagon));
        wagon.removeGoods(spec().getGoodsType("model.goods.muskets"), 50);
        attitude(Tension.Level.HATEFUL);
        waitFor(this.camp, this.dutch, Effect.RECEIVE_TRADER, true);
        assertEquals(TradeTalk.Answer.WELCOME, welcome(wagon));
    }

    private TradeTalk.Answer welcome(Unit wagon) {
        final TradeTalkSession session = new TradeTalkSession(wagon, this.camp,
            this.dutch, new Random(1), 1000);
        session.register();
        try {
            return session.welcome().getAnswer();
        } finally {
            session.complete(new ChangeSet());
        }
    }

    /** The debug mode tells it all, and nothing is left to fill in. */
    public void testExplain() {
        start("model.nation.tupi");
        final List<String> why = NativeRelations.explain(this.camp, this.dutch);
        final String mood = String.join("; ", why);
        assertTrue(mood, mood.contains("Mood "
            + NativeRelations.getMood(this.camp, this.dutch) + " "));
        assertTrue(mood, mood.contains("Gift 100%*"));
        assertFalse(mood, mood.matches(".*%[a-z_]+%.*"));
        for (String s : new String[] { "nativeRaid.loner", "trade.notNow",
                "tradeTalk.say.not_now", "learnSkill.notNow",
                "indianSettlement.mission.notNow",
                "indianSettlement.mission.reluctant" }) {
            assertTrue(s, Messages.containsKey(s));
        }
    }
}
