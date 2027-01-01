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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Hotheads and news of a native nation that a person plays (alpha 11). */
public class NativeHotheadsTest extends FreeColTestCase {

    private static final GoodsType FURS = spec().getGoodsType("model.goods.furs");

    /** Remembers who is told what. */
    private final class Ear extends ChangeSet {
        @Override
        public ChangeSet addMessage(Player player, ModelMessage message) {
            heard.add(new java.util.AbstractMap.SimpleEntry<>(player, message));
            return super.addMessage(player, message);
        }
    }

    private final List<java.util.Map.Entry<Player, ModelMessage>> heard
        = new ArrayList<>();

    private ServerGame game;
    private ServerPlayer dutch, tupi, sioux;
    private IndianSettlement home, other;
    private Colony colony;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.mixedForest"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.sioux = getServerPlayer(this.game, "model.nation.sioux");
        this.dutch.setAI(true);
        this.sioux.setAI(true);
        this.tupi.setAI(false);
        this.home = village(this.tupi, 5, 8, 6);
        this.other = village(this.sioux, 5, 3, 6);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .player(this.dutch).colonyTile(tile(9, 8)).initialColonists(4).build();
        for (ServerPlayer p : new ServerPlayer[] { this.dutch, this.sioux }) {
            ServerPlayer.makeContact(this.tupi, p);
            this.tupi.setStance(p, Stance.PEACE);
            p.setStance(this.tupi, Stance.PEACE);
        }
        ServerPlayer.makeContact(this.dutch, this.sioux);
        this.home.setContacted(this.dutch);
        this.home.setContacted(this.sioux);
        this.other.setContacted(this.tupi);
        for (Tile t : this.game.getMap().getTileSet(t -> true)) {
            t.setExplored(this.tupi, true);
        }
        this.game.setCurrentPlayer(this.tupi);
        clear();
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(Player owner, int x, int y, int people) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(tile(x, y))
            .initialBravesInCamp(people).build();
        ret.setName(owner.getNation().getSuffix() + x + y);
        for (Unit u : ret.getUnitList()) u.changeHomeIndianSettlement(ret);
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        return ret;
    }

    private Tile tile(int x, int y) { return this.game.getMap().getTile(x, y); }

    private void clear() { this.heard.clear(); }

    private void anger(Player player, int amount) {
        NativeRelations.csDeed(this.tupi, player, amount, NativeDeed.OTHER,
                               new Ear());
    }

    private void turn() { this.game.setTurn(this.game.getTurn().next()); }

    private List<String> heard(Player p, String key) {
        final List<String> ret = new ArrayList<>();
        for (var e : this.heard) {
            if (e.getKey() == p && e.getValue().getId().equals(key)) {
                ret.add(Messages.message(e.getValue()));
            }
        }
        return ret;
    }

    private void assertHeard(int n, Player p, String key) {
        final List<String> all = heard(p, key);
        assertEquals(key, n, all.size());
        for (String s : all) assertFalse(s, s.contains("%") || s.contains("{{"));
    }

    /** A turn of grumbling, with the same luck each time. */
    private boolean raid(int seed) {
        return NativeHotheads.csTurn(this.tupi, new Random(seed), new Ear());
    }

    /** They say it first, and only once. */
    public void testGrumble() {
        for (int i = 0; i < 40; i++, turn()) assertFalse(raid(i));
        assertHeard(0, this.tupi, "nativeNews.angry");
        anger(this.dutch, 2000);
        assertEquals(Tension.Level.HATEFUL,
                     NativeRelations.getLevel(this.home, this.dutch));
        for (int i = 0; i < NativeHotheads.GRUMBLE_TURNS; i++, turn()) {
            for (int s = 0; s < 50; s++) assertFalse("Too soon", raid(s));
        }
        assertHeard(1, this.tupi, "nativeNews.angry");
        assertHeard(0, this.tupi, "nativeNews.hotheads");
    }

    /** Nobody goes when it is made up for, or in a war. */
    public void testNoRaid() {
        anger(this.dutch, 2000);
        raid(0);
        for (int i = 0; i < 5; i++) turn();
        NativeRelations.csForget(this.tupi, this.dutch, new Ear());
        for (int s = 0; s < 100; s++) assertFalse("Made up for", raid(s));
        anger(this.dutch, 2000);
        assertFalse("From the start", raid(0));
        for (int i = 0; i < 5; i++) turn();
        this.tupi.setStance(this.dutch, Stance.WAR);
        this.dutch.setStance(this.tupi, Stance.WAR);
        for (int s = 0; s < 100; s++) assertFalse("War", raid(s));
    }

    /** They go with two at most, and then there is peace for a while. */
    public void testRaid() {
        anger(this.dutch, 2000);
        raid(0);
        for (int i = 0; i < NativeHotheads.GRUMBLE_TURNS; i++) turn();
        final int people = this.tupi.getUnitCount();
        int s = 0;
        while (s < 500 && !raid(s)) s++;
        assertTrue("Never", s < 500);
        assertTrue("Nobody left at home", this.home.getUnitCount() >= 4);
        assertTrue("Too many dead", this.tupi.getUnitCount() >= people - 2);
        for (Unit u : this.tupi.getUnitSet()) {
            if (u.getLocation() == this.home) continue;
            assertTrue(u.getTile().isAdjacent(tile(9, 8)));
            assertEquals(0, u.getMovesLeft());
            assertSame(this.home, u.getHomeIndianSettlement());
        }
        assertEquals("No war of it", Stance.PEACE, this.tupi.getStance(this.dutch));
        assertHeard(1, this.tupi, "nativeNews.hotheads");
        assertHeard(1, this.dutch, "nativeRaid.loner");
        assertHeard(0, this.dutch, "nativeRaid.settlement");
        assertHeard(0, this.dutch, "nativeRaid.nation");
        for (int i = 1; i < NativeHotheads.RAID_TURNS; i++) {
            turn();
            for (int k = 0; k < 20; k++) assertFalse("Again", raid(k));
        }
        turn();
        while (s < 1000 && !raid(s)) s++;
        assertTrue("Never again", s < 1000);
    }

    /** The last people of a village stay where they are. */
    public void testLastPeople() {
        while (this.home.getUnitCount() > 2) {
            final Unit u = this.home.getUnitList().get(0);
            u.changeHomeIndianSettlement(null);
            u.dispose();
        }
        anger(this.dutch, 2000);
        raid(0);
        for (int i = 0; i < 5; i++) turn();
        for (int k = 0; k < 200; k++) assertFalse(raid(k));
        assertEquals(2, this.home.getUnitCount());
    }

    /** With other natives it is no different. */
    public void testNeighbours() {
        anger(this.sioux, 2000);
        this.other.addGoods(FURS, 100);
        raid(0);
        assertHeard(1, this.tupi, "nativeNews.angry");
        for (int i = 0; i < 5; i++) turn();
        int s = 0;
        while (s < 500 && !raid(s)) s++;
        assertTrue("Never", s < 500);
        assertEquals(1, heard(this.tupi, "nativeNews.hotheads").size());
        assertEquals(Stance.PEACE, this.tupi.getStance(this.sioux));
    }

    /** What the player orders is no work of hotheads. */
    public void testOrdered() {
        final Unit u = this.home.getUnitList().get(0);
        u.changeRole(spec().getRole("model.role.nativeWarrior"), 1);
        u.setLocation(tile(8, 8));
        this.tupi.csCombat(u, this.colony.getTile().getDefendingUnit(u), null,
                           new Random(1), new Ear());
        assertHeard(0, this.dutch, "nativeRaid.loner");
        assertEquals(1, heard(this.dutch, "nativeRaid.settlement").size()
            + heard(this.dutch, "nativeRaid.nation").size());
    }

    /** A computer nation does it in its own way. */
    public void testComputer() {
        this.tupi.setAI(true);
        anger(this.dutch, 2000);
        for (int i = 0; i < 30; i++, turn()) {
            this.tupi.csNewTurn(new Random(i), new net.sf.freecol.common.util.LogBuilder(64),
                                new Ear());
        }
        assertEquals(0, this.heard.stream().filter(e ->
                e.getValue().getId().startsWith("nativeNews.")).count());
    }

    /** Land that is taken: once in a turn. */
    public void testLand() {
        final List<Tile> land = new ArrayList<>(this.home.getOwnedTiles());
        land.remove(this.home.getTile());
        this.dutch.csClaimLand(land.get(0), this.colony, -1, new Ear());
        this.dutch.csClaimLand(land.get(1), this.colony, -1, new Ear());
        assertHeard(1, this.tupi, "nativeNews.land.settlement");
        turn();
        this.dutch.csClaimLand(land.get(2), this.colony, -1, new Ear());
        assertHeard(2, this.tupi, "nativeNews.land.settlement");
    }

    /** Graves, arms for the enemy, a first meeting. */
    public void testDeeds() {
        NativeRelations.csBurial(this.tupi, this.dutch, new Ear());
        assertHeard(1, this.tupi, "nativeNews.burial");
        final ServerPlayer french = getServerPlayer(this.game, "model.nation.french");
        french.setAI(true);
        french.csNativeFirstContact(this.tupi, null, new Ear());
        assertHeard(1, this.tupi, "nativeNews.met");
        assertFalse("Shown", this.tupi.csShowEvent("firstEuropeanContact.native",
                null, french, new Ear()));
        assertEquals(1, this.tupi.getHistory().stream().filter(h ->
                h.getEventType().toString().equals("MEET_NATION")).count());
    }

    /** Hunters who quarrel, on both sides. */
    public void testQuarrel() {
        final Unit guest = this.home.getUnitList().get(0),
            local = this.other.getUnitList().get(0);
        final Random luck = new Random(1);
        int quiet = 0, ours = 0, theirs = 0;
        for (int s = 0; s < 200 && (ours == 0 || theirs == 0); s++) {
            if (guest.isDisposed() || local.isDisposed()) break;
            guest.setLocation(tile(5, 4));
            local.setLocation(tile(6, 4));
            clear();
            NativeRivalry.csQuarrel(guest, local, luck, new Ear());
            quiet = heard(this.tupi, "nativeNews.quarrel").size();
            ours = heard(this.tupi, "nativeNews.quarrel.ours").size();
            theirs = heard(this.tupi, "nativeNews.quarrel.theirs").size();
            assertEquals(1, quiet + ours + theirs);
            assertEquals(guest.isDisposed(), ours == 1);
            assertEquals(local.isDisposed(), theirs == 1);
        }
        assertTrue("Nobody died", ours + theirs > 0);
        assertHeard(0, this.sioux, "nativeNews.quarrel");
    }

    /** A village is robbed, and then it falls. */
    public void testFallen() {
        this.tupi.setStance(this.sioux, Stance.WAR);
        this.sioux.setStance(this.tupi, Stance.WAR);
        this.home.addGoods(FURS, 80);
        final IndianSettlement second = village(this.tupi, 14, 12, 3);
        this.home.setCapital(true);
        final Unit enemy = this.other.getUnitList().get(0);
        enemy.changeRole(spec().getRole("model.role.nativeWarrior"), 1);
        enemy.setLocation(tile(5, 7));
        int s = 0;
        while (!this.home.isDisposed() && s < 100) {
            final Unit u = tile(5, 8).getDefendingUnit(enemy);
            final List<CombatEffectType> crs = new ArrayList<>();
            crs.add(CombatEffectType.WIN);
            crs.add(CombatEffectType.PILLAGE_COLONY);
            crs.add(CombatEffectType.SLAUGHTER_UNIT);
            if (this.home.getUnitCount() <= 1) {
                crs.set(1, CombatEffectType.DESTROY_SETTLEMENT);
            }
            this.sioux.csCombat(enemy, u, crs, new Random(s++), new Ear());
        }
        assertTrue(this.home.isDisposed());
        assertHeard(1, this.tupi, "nativeNews.robbed");
        assertEquals(1, heard(this.tupi, "nativeNews.fallen").size()
            + heard(this.tupi, "nativeNews.fallen.fled").size());
        assertHeard(1, this.tupi, "model.nativePlay.capital");
        assertTrue(second.isCapital());
        assertHeard(0, this.tupi, "nativeRivalry.fallen.capital");
        assertHeard(1, this.dutch, "nativeRivalry.fallen.capital");
    }

    /** People remember in a save since when they are angry. */
    public void testSave() throws Exception {
        anger(this.dutch, 2000);
        raid(0);
        final int turn = this.game.getTurn().getNumber();
        final net.sf.freecol.common.model.Annoyance a
            = NativeRelations.getAnnoyance(this.home, this.dutch);
        assertEquals(turn, a.getGrumbleTurn());
        a.setRaidTurn(7);
        final String xml = this.home.serialize(
            net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toSave());
        a.setRaidTurn(-1);
        a.setGrumbleTurn(-1);
        assertTrue(xml, xml.contains(";r:7;a:" + turn));
    }
}
