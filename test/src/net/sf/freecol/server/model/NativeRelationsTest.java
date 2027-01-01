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
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.Annoyance;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** What natives think of a player, and what they do about it. */
public class NativeRelationsTest extends FreeColTestCase {

    private Game game;
    private Map map;
    private ServerPlayer dutch, natives;
    private ServerIndianSettlement capital, village;
    private final ChangeSet cs = new ChangeSet();


    private void setup() {
        this.game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.plains"), true));
        this.map = this.game.getMap();
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.natives = getServerPlayer(this.game, "model.nation.tupi");
        this.capital = camp(4, 4, true);
        this.village = camp(14, 10, false);
        Player.makeContact(this.natives, this.dutch);
        for (ServerIndianSettlement is : Arrays.asList(this.capital, this.village)) {
            is.setContacted(this.dutch);
        }
    }

    private ServerIndianSettlement camp(int x, int y, boolean capital) {
        return (ServerIndianSettlement)new FreeColTestCase
            .IndianSettlementBuilder(this.game).player(this.natives)
            .settlementTile(this.map.getTile(x, y)).capital(capital)
            .initialBravesInCamp(4).build();
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private NativeRelations.Load load(ServerIndianSettlement is) {
        return NativeRelations.getLoads(is, Collections.singletonList(this.dutch))
            .get(this.dutch);
    }

    private int attitude(ServerIndianSettlement is) {
        return NativeRelations.getAttitude(is, this.dutch);
    }

    private int grudge() {
        final Grudge g = this.natives.getGrudge(this.dutch);
        return (g == null) ? 0 : g.getValue();
    }

    private void turn() {
        this.game.setTurn(this.game.getTurn().next());
        NativeRelations.csTurn(this.natives, this.cs);
    }

    private Unit soldier(Tile tile) {
        return new ServerUnit(this.game, tile, this.dutch,
            spec().getUnitType("model.unit.veteranSoldier"),
            spec().getRole("model.role.soldier"));
    }

    /** All that is sent to the player. */
    private String sent() {
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
                = new net.sf.freecol.common.io.FreeColXMLWriter(sw,
                    net.sf.freecol.common.io.FreeColXMLWriter.WriteScope
                        .toClient(this.dutch))) {
            final net.sf.freecol.common.networking.Message m
                = this.cs.build(this.dutch);
            if (m != null) m.toXML(xw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sw.toString();
    }

    private int told(String key) {
        return sent().split("<modelMessage[^>]* id=\"" + key, -1).length - 1;
    }

    /** The scale that is shown has the levels where the design has them. */
    public void testScale() {
        int last = -1;
        for (int a = 0; a <= Tension.TENSION_MAX; a++) {
            final int v = Tension.fromAttitude(a);
            assertTrue(v >= last);
            last = v;
            final Tension.Level level = new Tension(v).getLevel();
            assertEquals("" + a, (a <= 100) ? Tension.Level.HAPPY
                : (a <= 250) ? Tension.Level.CONTENT
                : (a <= 500) ? Tension.Level.DISPLEASED
                : (a <= 700) ? Tension.Level.ANGRY : Tension.Level.HATEFUL, level);
        }
    }

    /** Soldiers nearby annoy, by treaty, and it goes away with them. */
    public void testSoldiersAndTreaty() {
        setup();
        assertEquals(0, load(this.village).total);
        final List<Unit> army = new ArrayList<>();
        for (int i = 0; i < 6; i++) army.add(soldier(this.map.getTile(14, 12)));
        this.natives.setStance(this.dutch, Stance.PEACE);
        final int peace = load(this.village).total;
        assertTrue(peace > 0);
        assertEquals("only where they are", 0, load(this.capital).total);
        this.natives.setStance(this.dutch, Stance.ALLIANCE);
        assertEquals(peace / 5.0, load(this.village).total, 1.0);
        this.natives.setStance(this.dutch, Stance.WAR);
        assertEquals(peace * 2.0, load(this.village).total, 2.0);
        this.natives.setStance(this.dutch, Stance.PEACE);

        for (int i = 0; i < 60; i++) turn();
        final int then = attitude(this.village);
        assertEquals(peace, then, 2.0);
        for (Unit u : army) u.dispose();
        turn();
        assertTrue(attitude(this.village) < then);
        for (int i = 0; i < 90; i++) turn();
        assertEquals("nothing left", 0, attitude(this.village));
        assertEquals(0, grudge());
    }

    /** A strong settlement worries less. */
    public void testStrength() {
        setup();
        for (int i = 0; i < 6; i++) soldier(this.map.getTile(14, 12));
        final int before = load(this.village).total;
        for (int i = 0; i < 4; i++) {
            new ServerUnit(this.game, this.village, this.natives,
                spec().getDefaultUnitType(this.natives))
                .changeHomeIndianSettlement(this.village);
        }
        assertTrue(load(this.village).total < before);
    }

    /** Half is remembered by all, half is a scare in the village. */
    public void testDeed() {
        setup();
        NativeRelations.csDeed(this.village, this.dutch, 200, NativeDeed.LAND,
                               this.cs);
        final int anger = NativeCharacter.of(this.natives).getAngerPercent();
        assertEquals(anger, grudge());
        assertEquals(2 * anger, attitude(this.village));
        assertEquals(anger, attitude(this.capital));
        assertEquals("the nation thinks as its capital",
            Tension.fromAttitude(anger),
            this.natives.getTension(this.dutch).getValue());
        NativeRelations.csDeed(this.capital, this.dutch, 200, NativeDeed.LAND,
                               this.cs);
        assertEquals("all is remembered", 3 * anger, grudge());
        for (int i = 0; i < 250; i++) turn();
        assertEquals("forgotten", 0, attitude(this.village));
    }

    /** A gift is gone in twenty turns, a bit each turn. */
    public void testCredit() {
        setup();
        NativeRelations.csDeed(this.natives, this.dutch, 1000, NativeDeed.WAR,
                               this.cs);
        NativeRelations.csCredit(this.village, this.dutch, true, 5000, this.cs);
        final Annoyance a = this.village.getAnnoyance(this.dutch);
        final int turn = this.game.getTurn().getNumber(), most = a.getCredit(turn);
        assertEquals(NativeRelations.GIFT_MAX * NativeCharacter.of(this.natives)
            .getCreditPercent() / 100, most);
        assertEquals(most / 2.0, a.getCredit(turn + 10), 1.0);
        assertEquals(0, a.getCredit(turn + Annoyance.CREDIT_TURNS));
        assertEquals(grudge() - most, attitude(this.village));
        assertEquals("only there", grudge(), attitude(this.capital));
    }

    /** War takes a grudge, and only a grudge keeps it going. */
    public void testStance() {
        setup();
        // The situation alone, as bad as it gets
        turn();
        this.capital.getAnnoyance(this.dutch).setLoad(5000);
        assertEquals(Tension.TENSION_MAX, attitude(this.capital));
        assertEquals(0, grudge());
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.natives, this.dutch));
        this.capital.getAnnoyance(this.dutch).clear();

        NativeRelations.csSetAgainst(this.natives, this.dutch, 0, NativeDeed.INCITED, cs);
        NativeRelations.csTurn(this.natives, cs);
        assertEquals(Stance.WAR, NativeRelations.getStance(this.natives, this.dutch));
        this.natives.csChangeStance(Stance.WAR, this.dutch, true, cs);
        int turns = 0;
        while (NativeRelations.getStance(this.natives, this.dutch) == Stance.WAR) {
            turn();
            assertTrue("no end to it", ++turns < 300);
        }
        assertEquals(Stance.CEASE_FIRE,
            NativeRelations.getStance(this.natives, this.dutch));
        this.natives.csChangeStance(Stance.CEASE_FIRE, this.dutch, true, cs);
        this.capital.getAnnoyance(this.dutch).setLoad(5000);
        assertFalse("not again for the same",
            Stance.WAR == NativeRelations.getStance(this.natives, this.dutch));
    }

    /** Violated graves mean war, count once, and are remembered as that. */
    public void testBurial() {
        setup();
        NativeRelations.csBurial(this.natives, this.dutch, this.cs);
        assertTrue(this.natives.atWarWith(this.dutch));
        final int once = Tension.WAR_MODIFIER
            * NativeCharacter.of(this.natives).getAngerPercent() / 100;
        assertEquals(once, grudge());
        assertEquals(NativeDeed.BURIAL,
            this.natives.getGrudge(this.dutch).getWorst());
        final int before = grudge();
        NativeRelations.csBurial(this.natives, this.dutch, this.cs);
        assertTrue("in a war it is one more thing",
            grudge() > before || before == Grudge.MAXIMUM);
        assertEquals(NativeDeed.BURIAL,
            this.natives.getGrudge(this.dutch).getWorst());
    }

    private Unit brave(ServerIndianSettlement home, Tile tile) {
        final Unit u = new ServerUnit(this.game, tile, this.natives,
            spec().getUnitType("model.unit.brave"));
        u.changeHomeIndianSettlement(home);
        return u;
    }

    private void fight(ServerPlayer p, Unit attacker, Unit defender,
                       CombatEffectType... effects) {
        p.csCombat(attacker, defender, new ArrayList<>(Arrays.asList(effects)),
                   new Random(1), this.cs);
    }

    /** A raid is no war, and who drives the raiders off starts none. */
    public void testRaid() {
        setup();
        this.dutch.setStance(this.natives, Stance.PEACE);
        this.natives.setStance(this.dutch, Stance.PEACE);
        final Tile ours = this.map.getTile(9, 11);
        ours.setOwner(this.dutch);
        ours.setOwningSettlement(null);
        final Unit brave = brave(this.village, this.map.getTile(10, 11));
        if (!brave.getTile().isAdjacent(ours)) {
            brave.setLocation(ours.getNeighbourOrNull(
                    net.sf.freecol.common.model.Direction.NE));
        }
        NativeMoodTest.waitFor(this.village, this.dutch,
                               NativeRelations.Effect.RAID, false);
        assertFalse("a happy village stays home",
            NativeRelations.isHostile(brave, this.dutch));
        NativeRelations.csDeed(this.village, this.dutch, 900, NativeDeed.KILLED,
                               this.cs);
        NativeMoodTest.waitFor(this.village, this.dutch,
                               NativeRelations.Effect.RAID, true);
        assertTrue(NativeRelations.isHostile(brave, this.dutch));
        final int before = grudge();

        final Unit guard = soldier(ours);
        assertFalse(Player.isRaider(brave, this.dutch));
        fight(this.natives, brave, guard, CombatEffectType.LOSE,
              CombatEffectType.LOSE_EQUIP);
        assertEquals(Stance.PEACE, this.dutch.getStance(this.natives));
        assertEquals("their own fault", before, grudge());
        assertTrue(this.natives.isRaiding(this.dutch));
        assertEquals(1, told("nativeRaid"));

        final Unit raider = brave(this.village, this.map.getTile(9, 12));
        raider.getTile().setOwner(this.dutch);
        if (raider.getRole().isDefaultRole()) {
            raider.setRole(spec().getRole("model.role.nativeWarrior"));
        }
        assertTrue(raider.isOffensiveUnit());
        assertTrue(Player.isRaider(raider, this.dutch));
        if (raider.getTile().isAdjacent(guard.getTile())) {
            fight(this.dutch, guard, raider, CombatEffectType.WIN,
                  CombatEffectType.SLAUGHTER_UNIT);
            assertEquals(Stance.PEACE, this.natives.getStance(this.dutch));
            assertEquals("no grudge for that", before, grudge());
        } else {
            fail("not next to it");
        }

        // The same on their own land is war
        final Unit peaceful = brave(this.village, this.map.getTile(14, 13));
        final Unit bully = soldier(this.map.getTile(14, 14));
        if (!bully.getTile().isAdjacent(peaceful.getTile())) fail("not next to it");
        peaceful.getTile().setOwner(this.natives);
        fight(this.dutch, bully, peaceful, CombatEffectType.WIN,
              CombatEffectType.SLAUGHTER_UNIT);
        assertEquals(Stance.WAR, this.natives.getStance(this.dutch));
        assertTrue(grudge() > before);
    }

    /** What is out of sight stays as it was last seen. */
    public void testFog() throws Exception {
        setup();
        final Tile tile = this.village.getTile();
        final Unit scout = new ServerUnit(this.game, this.map.getTile(14, 12),
            this.dutch, spec().getUnitType("model.unit.freeColonist"));
        this.dutch.exploreForUnit(scout);
        this.dutch.invalidateCanSeeTiles();
        assertTrue(this.dutch.canSee(tile));
        turn();
        assertTrue(this.village.isAlarmCurrent(this.dutch));
        final int seen = this.game.getTurn().getNumber(),
            before = this.village.getAlarm(this.dutch).getValue();
        assertEquals(seen, this.village.getAlarmTurn(this.dutch));

        scout.setLocation(this.map.getTile(1, 1));
        this.dutch.invalidateCanSeeTiles();
        assertFalse(this.dutch.canSee(tile));
        // They said so already, a new warning would tell
        this.village.getAnnoyance(this.dutch).warn(4, seen);
        NativeRelations.csDeed(this.natives, this.dutch, 500, NativeDeed.KILLED,
                               this.cs);
        turn();
        turn();
        assertTrue(this.village.getAlarm(this.dutch).getValue() > before);
        final net.sf.freecol.common.model.IndianSettlement known
            = (net.sf.freecol.common.model.IndianSettlement)
                tile.getKnownSettlement(this.dutch);
        assertNotNull(known);
        assertFalse(known == this.village);
        assertEquals(before, known.getAlarm(this.dutch).getValue());
        assertEquals(seen, known.getAlarmTurn(this.dutch));
        final String sent = this.village.serialize(
            net.sf.freecol.common.io.FreeColXMLWriter.WriteScope
                .toClient(this.dutch));
        assertTrue(sent, sent.contains("turn=\"" + seen + "\""));
        assertFalse(sent, sent.contains("<annoyance"));
        final String saved = this.village.serialize(
            net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toSave());
        assertTrue(saved, saved.contains("<annoyance"));

        this.dutch.exploreForUnit(new ServerUnit(this.game,
                this.map.getTile(14, 12), this.dutch,
                spec().getUnitType("model.unit.freeColonist")));
        this.dutch.invalidateCanSeeTiles();
        assertTrue(this.dutch.canSee(tile));
        assertEquals("seen again", this.village.getAlarm(this.dutch).getValue(),
            ((net.sf.freecol.common.model.IndianSettlement)
                tile.getKnownSettlement(this.dutch)).getAlarm(this.dutch).getValue());
    }

    /** They warn when they get displeased, once, and say why. */
    public void testWarning() {
        setup();
        turn();
        assertEquals(0, told("nativeWarning"));
        NativeRelations.csDeed(this.natives, this.dutch, 400, NativeDeed.LAND,
                               this.cs);
        NativeRelations.csTurn(this.natives, cs);
        final int both = told("nativeWarning.displeased");
        assertEquals("each settlement", 2, both);
        assertTrue(sent().contains(NativeDeed.LAND.getComplaintKey()));
        turn();
        turn();
        assertEquals("not again", both, told("nativeWarning"));
        assertFalse(NativeRelations.explain(this.village, this.dutch).isEmpty());
    }

    /** A war between tribes, stirred up by a player, ends some day. */
    public void testTribesMakePeace() {
        setup();
        final ServerPlayer others = getServerPlayer(this.game, "model.nation.inca");
        this.natives.setStance(others, Stance.PEACE);
        others.setStance(this.natives, Stance.PEACE);
        assertTrue(this.natives.csChangeStance(Stance.WAR, others, true, this.cs));
        int war = 0, truce = 0;
        for (int i = 0; i < 200; i++) {
            for (ServerPlayer p : Arrays.asList(this.natives, others)) {
                final Player q = (p == others) ? this.natives : others;
                NativeRelations.csTurn(p, this.cs);
                final Stance want = NativeRelations.getStance(p, q);
                if (want != p.getStance(q)) p.csChangeStance(want, q, true, this.cs);
            }
            if (this.natives.getStance(others) == Stance.WAR) war++;
            if (this.natives.getStance(others) == Stance.CEASE_FIRE) truce++;
            this.game.setTurn(this.game.getTurn().next());
        }
        assertTrue("war " + war, war >= 20 && war <= 60);
        assertTrue("truce " + truce, truce >= 10 && truce <= 80);
        assertEquals(Stance.PEACE, this.natives.getStance(others));
        assertEquals(Stance.PEACE, others.getStance(this.natives));
    }

    /** All there is to say has words, in the language of the game. */
    public void testTexts() {
        for (NativeDeed d : NativeDeed.values()) {
            assertTrue(d.getNameKey(), net.sf.freecol.common.i18n.Messages
                .containsKey(d.getNameKey()));
        }
        for (String s : new String[] { "land", "people", "soldiers", "fort",
                                       "displeased", "angry", "hateful",
                                       "deed.other" }) {
            assertTrue(s, net.sf.freecol.common.i18n.Messages
                .containsKey("nativeWarning." + s));
        }
    }

    /** An older game: the situation explains some, the rest is a grudge. */
    public void testOldGame() {
        setup();
        for (int i = 0; i < 6; i++) soldier(this.map.getTile(4, 6));
        this.natives.setGrudge(this.dutch, null);
        for (ServerIndianSettlement is : Arrays.asList(this.capital, this.village)) {
            is.setAnnoyance(this.dutch, null);
        }
        this.natives.setTension(this.dutch, new Tension(Tension.fromAttitude(700)));
        final int load = load(this.capital).total;
        assertTrue(load > 0 && load < 700);
        assertEquals(700, attitude(this.capital), 2.0);
        assertEquals(700 - load, grudge(), 2.0);
    }

    /** What they remember survives a save. */
    public void testCopy() {
        final Grudge g = new Grudge();
        g.add(NativeDeed.LAND, 12, 200);
        g.add(NativeDeed.HELP, 14, -50);
        final Grudge h = g.copy();
        assertEquals(150, h.getValue());
        assertEquals(2, h.getDeeds().size());
        assertEquals(NativeDeed.LAND, h.getWorst());
    }
}
