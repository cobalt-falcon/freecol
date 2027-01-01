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


package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * Natives as living neighbours (2026-12-13): nomads, growth and
 * shrinking, new camps, hiring natives, requests for help.
 */
public class NativeLifeTest extends FreeColTestCase {

    /** A random source that always says "now". */
    private static final Random ALWAYS = new Random(1) {
        @Override public int nextInt(int n) { return 0; }
    };

    private IndianSettlement camp(Game game, int x, int y, int braves) {
        IndianSettlement is = new FreeColTestCase.IndianSettlementBuilder(game)
            .settlementTile(game.getMap().getTile(x, y))
            .initialBravesInCamp(braves).build();
        for (Unit u : is.getUnitList()) u.setHomeIndianSettlement(is);
        is.setSettlementSize(IndianSettlement.SMALL);
        return is;
    }

    /**
     * A new settlement starts with the feelings of its nation, but keeps
     * them for itself: they are not the same object (2026-12-28).
     */
    public void testNewSettlementHasItsOwnAlarm() {
        Game game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains")));
        IndianSettlement old = camp(game, 5, 5, 4);
        ServerPlayer owner = (ServerPlayer)old.getOwner();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        Player.makeContact(owner, dutch);
        assertFalse(owner.hasContacted(french));
        IndianSettlement[] made = new IndianSettlement[2];
        for (Player p : new Player[] { dutch, french }) {
            owner.setTension(p, new Tension(300));
        }
        made[0] = NativeLife.csFound(owner, game.getMap().getTile(11, 11),
            "New", IndianSettlement.SMALL, false, new Random(1),
            new ChangeSet());
        Tile site = game.getMap().getTile(14, 4);
        Unit brave = new ServerUnit(game, site, owner,
                                    spec().getDefaultUnitType(owner));
        ServerTestHelper.getServer().getInGameController()
            .buildSettlement(owner, brave, "Built");
        made[1] = site.getIndianSettlement();
        for (IndianSettlement is : made) {
            for (Player p : new Player[] { dutch, french }) {
                final String what = is.getName() + " and " + p.getNationId();
                assertEquals(what, 300, is.getAlarm(p).getValue());
                assertNotSame(what, owner.getTension(p), is.getAlarm(p));
            }
        }
    }

    public void testNomadFlag() {
        assertTrue(spec().getNation("model.nation.sioux").isNomadic());
        assertTrue(spec().getNation("model.nation.apache").isNomadic());
        assertFalse(spec().getNation("model.nation.tupi").isNomadic());
        assertFalse(spec().getNation("model.nation.aztec").isNomadic());
    }

    private void people(IndianSettlement is, int number) {
        while (is.getUnitCount() > number) {
            ((ServerUnit)is.getFirstUnit()).dispose();
        }
        while (is.getUnitCount() < number) {
            Unit u = new ServerUnit(is.getGame(), is, is.getOwner(),
                spec().getDefaultUnitType(is.getOwner()));
            is.addOwnedUnit(u);
            u.setHomeIndianSettlement(is);
        }
        assertEquals(number, is.getOwnedUnitList().size());
    }

    /**
     * The number of people makes it a camp, a village or a city.
     */
    public void testSizeFollowsPeople() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 4);
        ServerPlayer natives = (ServerPlayer)is.getOwner();
        final Random never = new Random(1) {
                @Override public int nextInt(int n) { return n - 1; }
            };
        final String small = IndianSettlement.SMALL,
            medium = IndianSettlement.MEDIUM, large = IndianSettlement.LARGE;
        final int[] people = { 5, 6, 8, 9, 12, 8, 7, 5, 4, 5, 1 };
        final String[] sizes = { small, medium, medium, large, large, large,
            medium, medium, small, small, small };
        for (int i = 0; i < people.length; i++) {
            people(is, people[i]);
            NativeLife.csTurn(natives, never, new ChangeSet());
            assertEquals("With " + people[i], sizes[i], is.getSettlementSize());
            assertEquals(IndianSettlement.radiusOf(sizes[i]), is.getRadius());
            for (Tile t : is.getOwnedTiles()) {
                assertTrue(is.getTile().getDistanceTo(t) <= is.getRadius());
            }
            assertFalse(is.isDisposed());
        }
    }

    /**
     * Food to spare brings people, and they stay to work.
     */
    public void testBornToWork() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 5);
        is.addGoods(spec().getPrimaryFoodType(), 300);
        ((ServerIndianSettlement)is).csNewTurn(new Random(1),
            new net.sf.freecol.common.util.LogBuilder(64), new ChangeSet());
        assertEquals(6, is.getUnitCount());
        assertEquals(6, is.getOwnedUnitList().size());
        NativeLife.csTurn((ServerPlayer)is.getOwner(), new Random(5),
                          new ChangeSet());
        assertEquals(IndianSettlement.MEDIUM, is.getSettlementSize());
    }

    /**
     * People settle where there is food.
     */
    public void testSiteWithFood() {
        final Game game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.desert"), true));
        IndianSettlement is = camp(game, 5, 8, 4);
        final Tile good = game.getMap().getTile(10, 8);
        assertTrue(is.getTile().getDistanceTo(good) <= NativeLife.CAMP_MAX);
        for (Tile t : good.getSurroundingTiles(0, 1)) {
            t.changeType(spec().getTileType("model.tile.plains"));
        }
        for (int seed = 0; seed < 5; seed++) {
            assertSame(good, NativeLife.findSite((ServerPlayer)is.getOwner(),
                    is.getTile(), NativeLife.CAMP_MIN, NativeLife.CAMP_MAX,
                    null, new Random(seed)));
        }
    }

    /**
     * A full city sends the people it has no room for to found a camp.
     */
    public void testCitySplits() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 13);
        is.setSettlementSize(IndianSettlement.LARGE);
        ServerPlayer natives = (ServerPlayer)is.getOwner();
        // Enough land to feed them
        for (Tile t : is.getTile().getSurroundingTiles(1, 2)) {
            t.changeOwnership(natives, is);
        }
        for (int turn = 0; turn < 50 && is.getUnitCount() == 13; turn++) {
            NativeLife.csTurn(natives, new Random(turn), new ChangeSet());
        }
        assertEquals(IndianSettlement.LARGE, is.getSettlementSize());
        assertEquals(13 - 2, is.getUnitCount());

        for (int turn = 0; turn < 15; turn++) {
            for (Unit u : natives.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
            NativeLife.csMoveMigrants(natives, new Random(turn), new ChangeSet());
        }
        assertEquals(2, natives.getIndianSettlementList().size());
        for (IndianSettlement i : natives.getIndianSettlementList()) {
            if (i == is) continue;
            assertEquals(IndianSettlement.SMALL, i.getSettlementSize());
            assertEquals(2, i.getUnitCount());
        }
    }

    public void testNomadsMoveAndSettleUnderTheSameName() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 4);
        ServerPlayer natives = (ServerPlayer)is.getOwner();
        final String name = is.getName();
        Tile site = NativeLife.findSite(natives, is.getTile(), 3, 5, is,
                                        new Random(2));
        assertNotNull(site);
        NativeLife.csMoveSettlement(natives, is, site, new ChangeSet());
        assertTrue(is.isDisposed());
        int migrants = 0;
        for (Unit u : natives.getUnitSet()) {
            if (NativeLife.isMigrant(u)) migrants++;
        }
        assertEquals(4, migrants);
        for (int turn = 0; turn < 10 && site.getIndianSettlement() == null; turn++) {
            for (Unit u : natives.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
            NativeLife.csMoveMigrants(natives, new Random(turn), new ChangeSet());
        }
        IndianSettlement again = site.getIndianSettlement();
        assertNotNull("settled again", again);
        assertEquals(name, again.getName());
        for (int turn = 0; turn < 10; turn++) {
            for (Unit u : natives.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
            NativeLife.csMoveMigrants(natives, new Random(turn), new ChangeSet());
        }
        assertEquals("all joined", 4, again.getUnitCount());
    }

    public void testHireNatives() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 4);
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        Tile next = game.getMap().getTile(5, 10);
        Unit scout = new ServerUnit(game, next, dutch,
            spec().getUnitType("model.unit.seasonedScout"),
            spec().getRole("model.role.scout"));
        is.setAlarm(dutch, new Tension(Tension.Level.HAPPY.getLimit()));
        int happy = NativeHire.getPrice(is, dutch, NativeHire.Kind.WARRIOR);
        is.setAlarm(dutch, new Tension(Tension.Level.DISPLEASED.getLimit()));
        int displeased = NativeHire.getPrice(is, dutch, NativeHire.Kind.WARRIOR);
        assertTrue("friendlier is cheaper", happy > 0 && happy < displeased);
        is.setAlarm(dutch, new Tension(Tension.Level.ANGRY.getLimit()));
        assertEquals("hostile: no service", -1,
            NativeHire.getPrice(is, dutch, NativeHire.Kind.WARRIOR));
        assertTrue(NativeHire.hasSpare(is));

        is.setAlarm(dutch, new Tension(Tension.Level.HAPPY.getLimit()));
        dutch.setGold(5000);
        int before = is.getUnitCount();
        final TradeTalk.Side pay = new TradeTalk.Side();
        pay.setGold(happy);
        dutch.csHireNative(scout, is, NativeHire.Kind.WARRIOR, happy, pay, null);
        assertEquals(before - 1, is.getUnitCount());
        assertEquals(5000 - happy, dutch.getGold());
        Unit hired = null;
        for (Unit u : next.getUnitList()) {
            if (NativeHire.AUXILIARY.equals(u.getType().getId())) hired = u;
        }
        assertNotNull(hired);
        assertEquals("model.role.soldier", hired.getRole().getId());
        Colony colony = getStandardColony(1, 10, 4);
        for (WorkLocation wl : colony.getAvailableWorkLocationsList()) {
            assertFalse("auxiliaries do not work", wl.canAdd(hired));
        }
    }

    public void testNativesAskForHelp() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        IndianSettlement is = camp(game, 5, 8, 4);
        ServerPlayer natives = (ServerPlayer)is.getOwner();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        natives.setStance(french, Stance.WAR);
        french.setStance(natives, Stance.WAR);
        natives.setStance(dutch, Stance.PEACE);
        dutch.setStance(natives, Stance.PEACE);
        // Only the Dutch are friends of the tribe.
        for (net.sf.freecol.common.model.Player p : game.getLiveEuropeanPlayerList()) {
            natives.setTension(p, new Tension(Tension.Level.ANGRY.getLimit()));
        }
        natives.setTension(dutch, new Tension(Tension.Level.HAPPY.getLimit()));
        natives.setGold(1000);
        dutch.setStance(french, Stance.PEACE);
        french.setStance(dutch, Stance.PEACE);
        ChangeSet cs = new ChangeSet();
        final boolean wasAI = dutch.isAI();
        dutch.setAI(false); // Computer players: see NativeHelpTest
        try {
        NativeHelp.csMaybeAsk(natives, ALWAYS, cs);
        assertTrue("the Dutch are asked", NativeHelp.isPending(dutch, natives));
        int gold = dutch.getGold();
        NativeHelp.answer(ServerTestHelper.getServer(), dutch, natives,
                          french, true);
        assertTrue("helping means war", dutch.atWarWith(french));
        assertTrue("and gold", dutch.getGold() > gold);
        assertFalse("not twice for the same request",
            NativeHelp.isPending(dutch, natives));
        } finally {
            dutch.setAI(wasAI);
        }
    }
}
