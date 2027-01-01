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

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.io.FreeColXMLWriter.WriteScope;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.ai.mission.IndianRaidMission;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** The fall of a native settlement: who is left, and what they remember. */
public class NativeRefugeesTest extends FreeColTestCase {

    /** Always wins, never gets a convert and nobody takes revenge. */
    private static final Random WIN = new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) { return n - 1; }
        };

    /** The same, but they do take revenge. */
    private static final Random REVENGE = new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) { return 0; }
        };

    private Game game;
    private ServerPlayer dutch, natives;
    private ServerIndianSettlement village;


    private void start(String nation, int people, boolean capital) {
        this.game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.natives = getServerPlayer(this.game, nation);
        this.village = village(5, 8, people, capital);
        Player.makeContact(this.natives, this.dutch);
        this.village.setContacted(this.dutch);
        this.dutch.setStance(this.natives, Stance.WAR);
        this.natives.setStance(this.dutch, Stance.WAR);
    }

    private ServerIndianSettlement village(int x, int y, int people,
                                           boolean capital) {
        final ServerIndianSettlement ret = (ServerIndianSettlement)
            new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.natives).capital(capital)
            .settlementTile(this.game.getMap().getTile(x, y))
            .skillToTeach("model.unit.masterCottonPlanter")
            .initialBravesInCamp(people).build();
        ret.setName("Village" + x + "_" + y);
        ret.setSettlementSize((people >= 8) ? IndianSettlement.LARGE
            : (people >= 5) ? IndianSettlement.MEDIUM : IndianSettlement.SMALL);
        for (Unit u : ret.getUnitList()) u.setHomeIndianSettlement(ret);
        ret.setContacted(this.dutch);
        return ret;
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Unit soldier(Player owner, Tile tile) {
        final Unit u = new ServerUnit(this.game, tile, owner,
            spec().getUnitType((owner.isIndian()) ? "model.unit.brave"
                : "model.unit.veteranSoldier"),
            spec().getRole((owner.isIndian()) ? "model.role.nativeDragoon"
                : "model.role.dragoon"));
        ((ServerPlayer)owner).exploreForUnit(u);
        return u;
    }

    /** Attack a settlement once. */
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

    /** Attack until it falls. */
    private ChangeSet destroy(IndianSettlement is, Player by, Random random) {
        final Unit u = soldier(by, is.getTile().getNeighbourOrNull(Direction.N));
        ChangeSet cs = null;
        for (int i = 0; i < 50 && !is.isDisposed(); i++) cs = attack(u, is, random);
        assertTrue(is.isDisposed());
        return cs;
    }

    private List<Unit> migrants() {
        final List<Unit> ret = new ArrayList<>();
        for (Unit u : this.natives.getUnitSet()) {
            if (NativeLife.isMigrant(u)) ret.add(u);
        }
        return ret;
    }

    private void nextTurn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Unit u : this.natives.getUnitSet()) {
            u.setMovesLeft(u.getInitialMovesLeft());
        }
        NativeLife.csMoveMigrants(this.natives, WIN, new ChangeSet());
    }

    private String sent(ChangeSet cs) {
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                WriteScope.toClient(this.dutch))) {
            final net.sf.freecol.common.networking.Message m = cs.build(this.dutch);
            if (m != null) m.toXML(xw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sw.toString();
    }


    /** It falls when more than half of them are dead. */
    public void testMoreThanHalf() {
        final int[] people = { 1, 2, 3, 6, 10, 15 },
            falls = { 1, 2, 2, 4, 6, 8 };
        for (int i = 0; i < people.length; i++) {
            start("model.nation.tupi", people[i], false);
            final Tile tile = this.village.getTile();
            final Unit u = soldier(this.dutch, tile.getNeighbourOrNull(Direction.N));
            int n = 0;
            ChangeSet cs = null;
            while (!this.village.isDisposed()) {
                cs = attack(u, this.village, WIN);
                n++;
            }
            final String what = people[i] + " people";
            assertEquals(what, falls[i], n);
            assertEquals(what, people[i] - n, this.natives.getUnitCount());
            assertEquals(what, people[i] - n, migrants().size());
            assertEquals(what, people[i] > n,
                         sent(cs).contains("nativeRefugees.leave"));
            // The attacker has the place to himself
            assertSame(what, tile, u.getTile());
            for (Unit v : tile.getUnitList()) assertSame(what, this.dutch, v.getOwner());
            ServerTestHelper.stopServerGame();
        }
        start("model.nation.tupi", 1, false); // For the end
    }

    /** What happened long ago does not count, and who left was not killed. */
    public void testOnlyLately() {
        start("model.nation.tupi", 10, false);
        final Unit u = soldier(this.dutch,
            this.village.getTile().getNeighbourOrNull(Direction.N));
        for (int i = 0; i < 5; i++) attack(u, this.village, WIN);
        assertFalse(this.village.isDisposed());
        assertEquals(5, this.village.getFallen(this.game.getTurn().getNumber()));
        for (int i = 0; i < IndianSettlement.FALLEN_TURNS; i++) {
            this.game.setTurn(this.game.getTurn().next());
        }
        assertEquals(0, this.village.getFallen(this.game.getTurn().getNumber()));
        attack(u, this.village, WIN);
        assertFalse(this.village.isDisposed());
        // Four are left, one of ours is dead: two go for good
        for (int i = 0; i < 2; i++) {
            final Unit v = this.village.getFirstUnit();
            v.changeHomeIndianSettlement(null);
            v.setLocation(this.game.getMap().getTile(12, 12));
        }
        assertFalse(this.village.givesUp(0, 0));
        attack(u, this.village, WIN); // Two dead against one
        assertTrue(this.village.isDisposed());
    }

    /** The loot is the part of the dead. */
    public void testPlunder() {
        start("model.nation.inca", 15, false);
        final Tile tile = this.village.getTile();
        final int all = this.village.getPlunder(soldier(this.dutch,
                tile.getNeighbourOrNull(Direction.S)), WIN);
        assertTrue(all > 0);
        destroy(this.village, this.dutch, WIN);
        Unit train = null;
        for (Unit u : tile.getUnitList()) if (u.canCarryTreasure()) train = u;
        assertNotNull(train);
        assertEquals(all * 8 / 15, train.getTreasureAmount());
    }

    /** They walk to the nearest settlement with room, with their goods. */
    public void testArrive() {
        start("model.nation.tupi", 6, false);
        final ServerIndianSettlement near = village(5, 14, 3, false),
            far = village(14, 3, 3, false);
        final Unit out = this.village.getFirstUnit();
        out.setLocation(this.game.getMap().getTile(3, 8));
        this.village.addGoods(spec().getGoodsType("model.goods.muskets"), 50);
        destroy(this.village, this.dutch, WIN);
        List<Unit> them = migrants();
        assertEquals(2, them.size());
        assertTrue(them.contains(out));
        for (Unit u : them) {
            assertSame(near.getTile(), u.getDestination());
            assertNotSame(near, u.getLocation());
        }
        nextTurn(); // Not there at once
        assertFalse(migrants().isEmpty());
        for (int i = 0; i < 30 && !migrants().isEmpty(); i++) nextTurn();
        assertTrue(migrants().isEmpty());
        assertEquals(5, near.getOwnedUnitList().size());
        assertEquals(3, far.getOwnedUnitList().size());
        for (Unit u : them) {
            assertSame(near, u.getLocation());
            assertNull(u.getName());
            assertFalse(u.hasGoodsCargo());
        }
        assertEquals(50, near.getGoodsCount(
                spec().getGoodsType("model.goods.muskets")));
    }

    /** Where they went to falls too, or moves: they go on. */
    public void testGoalFalls() {
        start("model.nation.tupi", 6, false);
        final ServerIndianSettlement near = village(5, 14, 3, false),
            far = village(14, 3, 3, false);
        destroy(this.village, this.dutch, WIN);
        assertEquals(2, migrants().size());
        destroy(near, this.dutch, WIN);
        assertEquals(3, migrants().size());
        for (Unit u : migrants()) {
            assertSame(far.getTile(), u.getDestination());
            assertEquals(far.getName(), u.getName());
        }
        final Tile site = this.game.getMap().getTile(14, 9);
        NativeLife.csMoveSettlement(this.natives, far, site, new ChangeSet());
        assertEquals(6, migrants().size());
        for (Unit u : migrants()) assertSame(site, u.getDestination());
        for (int i = 0; i < 40 && !migrants().isEmpty(); i++) nextTurn();
        assertTrue(migrants().isEmpty());
        assertEquals(1, this.natives.getSettlementCount());
        assertSame(site, this.natives.getIndianSettlementList().get(0).getTile());
        assertEquals(6, this.natives.getIndianSettlementList().get(0)
                     .getOwnedUnitList().size());
    }

    /** They walk around who stands in the way, and do not wait forever. */
    public void testNoWay() {
        start("model.nation.tupi", 6, false);
        final ServerIndianSettlement near = village(5, 14, 3, false);
        destroy(this.village, this.dutch, WIN);
        final List<Unit> them = migrants();
        assertEquals(2, them.size());
        for (Unit u : them) {
            u.changeRole(spec().getRole("model.role.nativeWarrior"), 1);
        }
        final List<Unit> ring = new ArrayList<>();
        for (Tile t : near.getTile().getSurroundingTiles(1, 1)) {
            ring.add(soldier(this.dutch, t));
        }
        for (int i = 0; i < 20; i++) nextTurn(); // They wait
        assertTrue(migrants().containsAll(them));
        for (Unit u : them) assertSame(near.getTile(), u.getDestination());
        // One gap at the far side
        ring.get(0).setLocation(this.game.getMap().getTile(1, 1));
        final Tile gap = near.getTile().getSurroundingTiles(1, 1).iterator().next();
        assertNull(gap.getFirstUnit());
        them.get(0).setLocation(this.game.getMap().getTile(5, 10));
        for (int i = 0; i < 20 && !migrants().isEmpty(); i++) nextTurn();
        assertTrue(migrants().isEmpty());
        assertSame(near, them.get(0).getHomeIndianSettlement());
        ServerTestHelper.stopServerGame();

        start("model.nation.tupi", 6, false);
        final ServerIndianSettlement shut = village(5, 14, 3, false);
        destroy(this.village, this.dutch, WIN);
        for (Tile t : shut.getTile().getSurroundingTiles(1, 1)) {
            soldier(this.dutch, t);
        }
        for (int i = 0; i < 30 && !migrants().isEmpty(); i++) {
            nextTurn();
            NativeLife.csMoveMigrants(this.natives, REVENGE, new ChangeSet());
        }
        assertTrue(migrants().isEmpty());
        assertEquals(2, this.natives.getSettlementCount());
        for (IndianSettlement is : this.natives.getIndianSettlementList()) {
            assertEquals((is == shut) ? 3 : 2, is.getOwnedUnitList().size());
            assertEquals(is == shut, shut.getName().equals(is.getName()));
        }
    }

    /** With nowhere to go they found a new village, the chief with them. */
    public void testFoundAgain() {
        start("model.nation.tupi", 9, true);
        final Tile old = this.village.getTile();
        final String name = this.village.getName();
        final ChangeSet cs = destroy(this.village, this.dutch, WIN);
        assertEquals(4, migrants().size());
        assertTrue(sent(cs).contains("capital.fled"));
        assertFalse(this.natives.isDead());
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, this.natives.checkForDeath());
        for (int i = 0; i < 40 && !migrants().isEmpty(); i++) nextTurn();
        assertTrue(migrants().isEmpty());
        assertEquals(1, this.natives.getSettlementCount());
        final IndianSettlement is = this.natives.getIndianSettlementList().get(0);
        assertEquals(name, is.getName());
        assertTrue(is.isCapital());
        assertEquals(4, is.getUnitCount());
        assertTrue(is.getTile().getDistanceTo(old) >= NativeLife.CAMP_MIN);
    }

    /** All of them killed: nobody gets away. */
    public void testNobodyLeft() {
        start("model.nation.tupi", 1, true);
        final String s = sent(destroy(this.village, this.dutch, WIN));
        assertEquals(0, this.natives.getUnitCount());
        assertTrue(s.contains("combat.destroySettlement.enemy.capital"));
        assertFalse(s.contains("capital.fled"));
        assertFalse(s.contains("nativeRefugees"));
    }

    /** Closed in on all sides they still find a way out further on. */
    public void testClosedIn() {
        start("model.nation.tupi", 6, false);
        for (Tile t : this.village.getTile().getSurroundingTiles(1, 1)) {
            soldier(this.dutch, t);
        }
        destroy(this.village, this.dutch, WIN);
        assertEquals(2, migrants().size());
        for (Unit u : migrants()) {
            assertEquals(2, u.getTile().getDistanceTo(
                    this.game.getMap().getTile(5, 8)));
        }
    }

    /** The largest settlement becomes the capital, and there is peace. */
    public void testNewCapital() {
        start("model.nation.tupi", 9, true);
        village(5, 14, 3, false);
        final ServerIndianSettlement large = village(14, 3, 7, false);
        this.natives.setGrudge(this.dutch, grudge(800, 0));
        final String s = sent(destroy(this.village, this.dutch, WIN));
        assertTrue(large.isCapital());
        int n = 0;
        for (IndianSettlement is : this.natives.getIndianSettlementList()) {
            if (is.isCapital()) n++;
        }
        assertEquals(1, n);
        assertEquals(Stance.PEACE, this.natives.getStance(this.dutch));
        assertEquals(Stance.PEACE, this.dutch.getStance(this.natives));
        assertTrue(s.contains("model.player.stance.peace.declared.native"));
        final Grudge g = this.natives.getGrudge(this.dutch);
        assertEquals(NativeRelations.LASTING_VILLAGE, g.getLasting());
        assertTrue("" + g.getValue(), g.getValue() >= 400 && g.getValue() <= 550);
        // And it lasts
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.natives, this.dutch));
    }

    private Grudge grudge(int value, int lasting) {
        final Grudge ret = new Grudge();
        ret.add(NativeDeed.KILLED, 1, value);
        ret.setLasting(lasting);
        return ret;
    }

    /** What is left of a lost village never goes away. */
    public void testLasting() {
        start("model.nation.tupi", 3, false);
        for (int i = 0; i < 4; i++) village(3 + 4 * i, 14, 3, false);
        village(14, 3, 3, false);
        destroy(this.village, this.dutch, WIN);
        final Grudge g = this.natives.getGrudge(this.dutch);
        assertEquals(150, g.getLasting());
        assertTrue(g.getValue() >= 300);
        for (int i = 0; i < 400; i++) g.fade(100);
        assertEquals(150, g.getValue());
        assertEquals(0, g.getFade(100));
        g.add(NativeDeed.HELP, 1, -500);
        assertEquals(150, g.getValue());
        // It does not stand in the way of peace
        this.natives.setStance(this.dutch, Stance.CEASE_FIRE);
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.natives, this.dutch));
        g.setLasting(600);
        assertEquals(Grudge.LASTING_MAXIMUM, g.getLasting());
        assertEquals(Grudge.LASTING_MAXIMUM, g.getValue());
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.natives, this.dutch));
        // Of the crown they did not forget it for the new state either
        final Grudge copy = g.copy();
        assertEquals(g.getLasting(), copy.getLasting());
        NativeRelations.csForget(this.natives, this.dutch, new ChangeSet());
        assertEquals(0, g.getLasting());
        assertEquals(0, g.getValue());
    }

    /** Another tribe can do it as well. */
    public void testByATribe() {
        start("model.nation.tupi", 6, false);
        final ServerIndianSettlement near = village(5, 14, 3, false);
        final ServerPlayer inca = getServerPlayer(this.game, "model.nation.inca");
        Player.makeContact(this.natives, inca);
        inca.setStance(this.natives, Stance.WAR);
        this.natives.setStance(inca, Stance.WAR);
        destroy(this.village, inca, REVENGE);
        assertEquals(2, migrants().size());
        for (Unit u : migrants()) assertSame(near.getTile(), u.getDestination());
    }

    /** Some take revenge, without a word before, and then go home. */
    public void testRevenge() {
        start("model.nation.tupi", 10, false);
        final ServerIndianSettlement near = village(12, 3, 4, false);
        final Colony colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(5, 13)).initialColonists(3)
            .player(this.dutch).build();
        destroy(this.village, this.dutch, REVENGE);
        final List<Unit> avengers = new ArrayList<>();
        for (Unit u : this.natives.getUnitSet()) {
            if (NativeLife.isAvenger(u)) avengers.add(u);
        }
        assertEquals(2, avengers.size());
        assertEquals(2, migrants().size());
        for (Unit u : avengers) {
            assertTrue(u.isOffensiveUnit());
            assertSame(near, u.getHomeIndianSettlement());
            assertEquals("Village5_8", u.getName());
        }
        assertTrue(this.natives.getGrudge(this.dutch).wantsRevenge());
        final NativeAIPlayer ai = (NativeAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(this.natives);
        boolean seen = false;
        final List<Unit> home = new ArrayList<>();
        this.game.setTurn(this.game.getTurn().next());
        for (int i = 0; i < 40; i++) {
            this.game.setCurrentPlayer(this.natives);
            for (Unit u : this.natives.getUnitSet()) {
                u.setMovesLeft(u.getInitialMovesLeft());
            }
            ai.startWorking();
            for (IndianRaidMission m : ai.getRaiders()) {
                if (!avengers.contains(m.getUnit())) continue;
                seen = true;
                assertEquals(IndianRaidMission.Kind.AVENGERS, m.getKind());
                assertSame(colony, m.getTown());
            }
            assertFalse(this.natives.getGrudge(this.dutch).wantsRevenge());
            for (Unit u : avengers) {
                if (!u.isDisposed() && u.getName() == null && near == u.getTile().getSettlement()) {
                    home.add(u);
                }
            }
            this.game.setTurn(this.game.getTurn().next());
            NativeLife.csMoveMigrants(this.natives, WIN, new ChangeSet());
        }
        assertTrue(seen);
        for (Unit u : avengers) {
            if (u.isDisposed()) continue;
            assertFalse(NativeLife.isAvenger(u));
            assertSame(near, u.getHomeIndianSettlement());
            assertTrue(home.contains(u));
        }
        assertTrue(migrants().isEmpty());
    }

    /** Who was outside does not return to the ruins. */
    public void testOnlyThoseOutside() {
        for (boolean other : new boolean[] { true, false }) {
            for (Random random : new Random[] { WIN, REVENGE }) {
                start("model.nation.tupi", 4, false);
                final ServerIndianSettlement near
                    = (other) ? village(12, 3, 4, false) : null;
                FreeColTestUtils.getColonyBuilder()
                    .colonyTile(this.game.getMap().getTile(5, 13))
                    .initialColonists(3).player(this.dutch).build();
                final Tile ruins = this.village.getTile();
                final Unit out = this.village.getFirstUnit();
                out.setLocation(this.game.getMap().getTile(3, 8));
                out.changeRole(spec().getRole("model.role.nativeWarrior"), 1);
                destroy(this.village, this.dutch, random);
                assertFalse(out.isDisposed());
                final boolean angry = other && random == REVENGE;
                assertEquals(angry, NativeLife.isAvenger(out));
                assertEquals(!angry, NativeLife.isMigrant(out));
                if (angry) {
                    assertSame(near, out.getHomeIndianSettlement());
                } else if (other) {
                    assertSame(near.getTile(), out.getDestination());
                } else {
                    assertNotSame(ruins, out.getDestination());
                    for (int i = 0; i < 30 && !migrants().isEmpty(); i++) nextTurn();
                    assertTrue(migrants().isEmpty());
                    assertNotNull(out.getHomeIndianSettlement());
                    assertNull(ruins.getSettlement());
                }
                ServerTestHelper.stopServerGame();
            }
        }
    }

    /** Nobody to take revenge on nearby. */
    public void testNoRevenge() {
        start("model.nation.tupi", 10, false);
        village(12, 3, 4, false);
        destroy(this.village, this.dutch, REVENGE);
        assertEquals(4, migrants().size());
        final Grudge g = this.natives.getGrudge(this.dutch);
        assertFalse(g.wantsRevenge());
    }

    /** All of it is there again after a save. */
    public void testSave() throws Exception {
        start("model.nation.tupi", 9, true);
        final ServerIndianSettlement other = village(14, 3, 6, false);
        attack(soldier(this.dutch, this.game.getMap().getTile(14, 4)), other, WIN);
        destroy(this.village, this.dutch, WIN);
        this.natives.getGrudge(this.dutch).setRevenge(true);
        final int value = this.natives.getGrudge(this.dutch).getValue();
        assertEquals(4, migrants().size());
        final List<String> ids = new ArrayList<>();
        for (Unit u : migrants()) ids.add(u.getId());
        final File file = File.createTempFile("refugees", ".fsg");
        try {
            ServerTestHelper.getServer().saveGame(file, null, null);
            ServerTestHelper.stopServerGame();
            final FreeColServer server = ServerTestHelper.startServer(false, true);
            this.game = server.loadGame(
                new net.sf.freecol.common.io.FreeColSavegameFile(file));
        } finally {
            file.delete();
        }
        this.natives = getServerPlayer(this.game, "model.nation.tupi");
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        final IndianSettlement is = this.natives.getIndianSettlementList().get(0);
        assertTrue(is.isCapital());
        assertEquals(1, is.getFallen(this.game.getTurn().getNumber()));
        final Grudge g = this.natives.getGrudge(this.dutch);
        assertEquals(150, g.getLasting());
        assertEquals(value, g.getValue());
        assertTrue(g.wantsRevenge());
        assertEquals(4, migrants().size());
        for (Unit u : migrants()) {
            assertTrue(ids.contains(u.getId()));
            assertSame(is.getTile(), u.getDestination());
        }
        for (int i = 0; i < 40 && !migrants().isEmpty(); i++) nextTurn();
        assertEquals(9, is.getOwnedUnitList().size());
    }

    /** Others do not get to know where they are going. */
    public void testSecret() throws Exception {
        start("model.nation.tupi", 6, false);
        village(5, 14, 3, false);
        destroy(this.village, this.dutch, WIN);
        final Unit u = migrants().get(0);
        for (Player p : new Player[] { this.dutch, this.natives }) {
            final java.io.StringWriter sw = new java.io.StringWriter();
            try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                    WriteScope.toClient(p))) {
                u.toXML(xw);
            }
            assertEquals(p == this.natives, sw.toString().contains("Village5_14"));
            assertEquals(p == this.natives, sw.toString().contains("destination="));
        }
    }

    /** The chief has a name, and only speaks for his own settlement. */
    public void testLeader() {
        start("model.nation.apache", 6, true);
        final ServerIndianSettlement other = village(14, 3, 3, false);
        final String chief = Messages.message(this.village.getLeaderLabel()),
            leader = Messages.message(other.getLeaderLabel());
        assertTrue(chief, chief.contains("Chief Geronimo") && chief.contains("Apache"));
        assertFalse(chief, chief.contains(this.village.getName()));
        assertTrue(leader, leader.contains(other.getName())
            && leader.contains("Apache") && !leader.contains("Geronimo"));
        for (String s : new String[] { chief, leader }) {
            assertFalse(s, s.contains("%") || s.contains("{") || s.contains("nativeLeader"));
        }
        // The nation speaks through him
        final ChangeSet cs = new ChangeSet();
        this.natives.csChangeStance(Stance.CEASE_FIRE, this.dutch, false, cs);
        assertTrue(sent(cs).contains("ceaseFire.declared.native"));
        for (Stance s : new Stance[] { Stance.WAR, Stance.PEACE,
                                       Stance.CEASE_FIRE, Stance.ALLIANCE }) {
            assertTrue(Messages.containsKey(s.getStanceChangeKey() + ".native"));
        }
    }

    /** He shows his face with a word from him, but not with one of a village. */
    public void testPortrait() {
        start("model.nation.apache", 6, true);
        final ServerIndianSettlement other = village(14, 3, 3, false);
        final Colony colony = FreeColTestUtils.getColonyBuilder()
            .colonyTile(this.game.getMap().getTile(5, 13)).initialColonists(3)
            .player(this.dutch).build();
        final String face = "display=\"" + this.natives.getId() + "\"";
        for (IndianSettlement is : new IndianSettlement[] { this.village, other }) {
            for (String key : new String[] { "warning", "forgotten" }) {
                final ChangeSet cs = new ChangeSet();
                NativeRelations.csTellRaid("nativeWarParty." + key, is,
                    is.getName(), colony, 3, cs);
                final String s = sent(cs);
                assertTrue(s, s.contains("nativeWarParty." + key));
                assertEquals(key + s, is == this.village, s.contains(face));
            }
        }
        final ChangeSet cs = new ChangeSet();
        NativeRelations.csTellRaid("nativeWarParty.avengers", this.village,
                                   "Gone", colony, 3, cs);
        assertFalse(sent(cs).contains(face));
    }

    /** All the new texts are there. */
    public void testTexts() {
        start("model.nation.tupi", 3, false);
        for (String s : new String[] { "nativeRefugees.leave",
                "nativeWarParty.avengers", "nativeWhy.raidKind.avengers",
                "nativeLeader.lives", "nativeLeader.here", "nativeLeader.village", "nativeLeader.of",
                "nativeLeader.chief",
                "combat.destroySettlement.enemy.capital.fled" }) {
            assertTrue(s, Messages.containsKey(s));
        }
        for (IndianRaidMission.Kind k : IndianRaidMission.Kind.values()) {
            assertTrue(k.getKey(), Messages.containsKey(k.getKey()));
        }
    }
}
