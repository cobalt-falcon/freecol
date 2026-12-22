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
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.military.NavalCoordinator;
import net.sf.freecol.server.ai.mission.InvasionMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.NavalMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** What colonial AIs do with their fleet in a war. */
public class NavalCoordinatorTest extends FreeColTestCase {

    private static final String[] KEYS = { "aiExpansion", "aiDevelopment",
        "aiCommerce", "aiNaval", "aiAggression", "aiCooperation" };

    private static final UnitType colonist = spec().getUnitType("model.unit.freeColonist");
    private static final UnitType artillery = spec().getUnitType("model.unit.artillery");
    private static final UnitType frigate = spec().getUnitType("model.unit.frigate");
    private static final UnitType privateer = spec().getUnitType("model.unit.privateer");
    private static final UnitType merchantman = spec().getUnitType("model.unit.merchantman");
    private static final Role dragoon = spec().getRole("model.role.dragoon");

    private Game game;
    private Player dutch, french;
    private EuropeanAIPlayer ai;
    private Colony ours, theirs;


    private static void profile(int... values) {
        final Nation nation = spec().getNation("model.nation.dutch");
        Properties p = new Properties();
        for (int i = 0; i < KEYS.length; i++) p.setProperty(KEYS[i], "" + values[i]);
        nation.applySettings(p, null, nation.getREFNation());
    }

    /** Two islands, with a colony each, and the high seas to the east. */
    private void start() {
        final TileType plains = spec().getTileType("model.tile.plains");
        final MapBuilder builder = new MapBuilder(getGame());
        builder.setDimensions(40, 20)
            .setBaseTileType(spec().getTileType("model.tile.ocean"));
        builder.setExploredByAll(true);
        for (int y = 4; y < 16; y++) {
            for (int x = 2; x < 8; x++) builder.setTileType(x, y, plains);
            for (int x = 22; x < 28; x++) builder.setTileType(x, y, plains);
        }
        for (int y = 0; y < 20; y++) {
            builder.setTileType(39, y, spec().getTileType("model.tile.highSeas"));
        }
        final Map map = builder.build();
        game = ServerTestHelper.startServerGame(map);
        map.resetContiguity();
        map.resetHighSeasCount();
        dutch = game.getPlayerByNationId("model.nation.dutch");
        french = game.getPlayerByNationId("model.nation.french");
        ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain().getAIPlayer(dutch);
        game.setCurrentPlayer(dutch);
        profile(3, 3, 3, 3, 5, 1);
        ours = colony(dutch, 7, 8, 4);
        theirs = colony(french, 22, 8, 3);
        for (Tile t : map.getTileList(x -> true)) t.setExplored(dutch, true);
        stance(Stance.WAR);
    }

    private Colony colony(Player player, int x, int y, int size) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y)).colonyName("C" + x + "." + y)
            .initialColonists(size).build();
    }

    private void stance(Stance stance) {
        dutch.setStance(french, stance);
        french.setStance(dutch, stance);
        dutch.clearNationCache();
        french.clearNationCache();
    }

    private Unit unit(Player player, Location loc, UnitType type) {
        return new ServerUnit(game, loc, player, type);
    }

    private AIUnit ai(Unit unit) {
        return ai.getAIUnit(unit);
    }

    private void army(int n) {
        for (int i = 0; i < n; i++) {
            new ServerUnit(game, ours.getTile(), dutch, colonist, dragoon);
        }
        unit(dutch, ours.getTile(), artillery);
    }

    /** Let the coordinator give its orders. */
    private void coordinate() {
        dutch.clearNationCache();
        dutch.invalidateCanSeeTiles();
        ai.clearAIUnits();
        ai.updateStrategy();
        new NavalCoordinator(ai, ai.getAIUnits()).determineMissions();
    }

    private void execute(Unit unit) {
        unit.setMovesLeft(unit.getInitialMovesLeft());
        final LogBuilder lb = new LogBuilder(64);
        ai(unit).doMission(lb);
    }

    private Location targetOf(Unit unit) {
        final NavalMission nm = ai(unit).getMission(NavalMission.class);
        return (nm == null) ? null : nm.getTarget();
    }

    @Override
    protected void tearDown() throws Exception {
        profile(2, 4, 5, 5, 2, 4); // The specification is shared
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testBlockade() {
        start();
        unit(dutch, ours.getTile(), merchantman);
        Unit ship = unit(dutch, game.getMap().getTile(12, 8), frigate);
        final Unit guard = unit(dutch, game.getMap().getTile(9, 8), frigate);
        coordinate();
        assertEquals(theirs, targetOf(ship));
        for (int i = 0; i < 4; i++) execute(ship);
        assertTrue(ship.getTile().getDistanceTo(theirs.getTile()) <= 2);
        assertFalse(ship.getTile().isDangerousToShip(ship));

        // A ship that leaves the port is attacked.
        final Unit prey = unit(french, game.getMap().getTile(19, 6), merchantman);
        final Tile before = prey.getTile();
        coordinate();
        execute(ship);
        assertTrue(prey.isDisposed() || prey.isDamaged()
            || ship.isDisposed() || ship.isDamaged()
            || prey.getTile() != before || ship.getMovesLeft() == 0);
        if (ship.isDisposed() || ship.isDamaged()) { // Bad luck
            ship = unit(dutch, game.getMap().getTile(12, 8), frigate);
        }

        // A stronger fleet keeps ours in port.
        for (int i = 0; i < 6; i++) unit(french, theirs.getTile(), frigate);
        coordinate();
        assertEquals(ours, targetOf(guard));

        // In peace the ships return to trade.
        stance(Stance.PEACE);
        coordinate();
        assertNull(targetOf(ship));
        assertNull(targetOf(guard));
    }

    public void testHunt() {
        start();
        unit(dutch, ours.getTile(), merchantman);
        final Unit ship = unit(dutch, game.getMap().getTile(9, 8), frigate);
        final Unit raider = unit(french, game.getMap().getTile(11, 8), privateer);
        coordinate();
        assertEquals(raider, targetOf(ship));
        // A privateer does not take on a frigate.
        final Unit small = unit(dutch, game.getMap().getTile(9, 10), privateer);
        ship.dispose();
        raider.dispose();
        final Unit big = unit(french, game.getMap().getTile(11, 8), frigate);
        coordinate();
        assertNotSame(big, targetOf(small));
    }

    /** In peace a seafaring nation sends its privateers to foreign ports. */
    public void testRaid() throws Exception {
        start();
        stance(Stance.PEACE);
        profile(3, 3, 5, 5, 2, 3);
        assertEquals(2, ai.getWantedPrivateers());
        unit(dutch, ours.getTile(), merchantman);
        final Tile sea = game.getMap().getTile(18, 8);
        Unit pirate = unit(dutch, sea, privateer);
        final Unit ship = unit(dutch, game.getMap().getTile(9, 8), frigate);
        coordinate();
        assertEquals(theirs, targetOf(pirate));
        assertNull(targetOf(ship));

        // It brings home some of what passes, without a war.
        final GoodsType furs = spec().getGoodsType("model.goods.furs");
        for (int i = 0; i < 40 && !pirate.hasCargo(); i++) {
            if (pirate.isDisposed()) pirate = unit(dutch, sea, privateer);
            pirate.setHitPoints(pirate.getType().getHitPoints());
            pirate.setState(Unit.UnitState.ACTIVE);
            pirate.setLocation(sea);
            final Unit prey = unit(french, game.getMap().getTile(19, 8), merchantman);
            prey.getGoodsContainer().addGoods(furs, 100);
            coordinate();
            execute(pirate);
            // The AI takes the loot in a thread of its own.
            for (int j = 0; j < 40 && !pirate.hasCargo()
                     && prey.getGoodsCount(furs) == 0; j++) Thread.sleep(50);
            if (!prey.isDisposed()) prey.dispose();
        }
        assertEquals(100, pirate.getGoodsCount(furs));
        assertEquals(Stance.PEACE, dutch.getStance(french));
        coordinate();
        assertTrue(ai.isCalledUp(pirate)); // Takes nothing new
        pirate.getGoodsContainer().removeAll();

        // Allies are safe.
        stance(Stance.ALLIANCE);
        coordinate();
        assertNull(targetOf(pirate));
        assertNull(NavalMission.getEnemyShip(pirate,
                unit(french, game.getMap().getTile(19, 8), merchantman).getTile()));

        // A nation without a taste for it leaves it.
        stance(Stance.PEACE);
        profile(3, 3, 2, 2, 3, 3);
        coordinate();
        assertNull(targetOf(pirate));
    }

    /** A privateer is hunted in peace, other ships are not. */
    public void testHuntPrivateer() {
        start();
        stance(Stance.PEACE);
        unit(dutch, ours.getTile(), merchantman);
        final Unit ship = unit(dutch, game.getMap().getTile(9, 8), frigate);
        final Unit other = unit(french, game.getMap().getTile(11, 9), frigate);
        coordinate();
        assertNull(targetOf(ship));
        final Unit pirate = unit(french, game.getMap().getTile(11, 8), privateer);
        coordinate();
        assertEquals(pirate, targetOf(ship));
        execute(ship);
        assertEquals(0, ship.getMovesLeft());
        assertEquals(Stance.PEACE, dutch.getStance(french));
        assertEquals(other.getType().getHitPoints(), other.getHitPoints());
    }

    public void testInvasion() throws Exception {
        start();
        army(5);
        final Unit carrier = unit(dutch, ours.getTile(), merchantman);
        final Unit escort = unit(dutch, game.getMap().getTile(9, 8), frigate);
        coordinate();
        assertEquals(AIStrategy.CONQUER, ai.getStrategy());
        final InvasionMission im = ai(carrier).getMission(InvasionMission.class);
        assertNotNull(im);
        assertEquals(theirs, im.getTarget());
        assertEquals(carrier, targetOf(escort));

        // The mission survives a saved game.
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw, null, false)) {
            im.toXML(xw);
        }
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            final InvasionMission copy = new InvasionMission(ai.getAIMain(), ai(carrier), xr);
            assertEquals(im.getTarget(), copy.getTarget());
            assertEquals(im.getRally(), copy.getRally());
            assertEquals(im.isSailing(), copy.isSailing());
        }

        // The ship loads, and leaves when the escort is there.
        execute(carrier);
        assertTrue(carrier.getUnitCount() >= 3);
        assertFalse(ai(carrier).getMission(InvasionMission.class).isSailing());
        coordinate(); // The plan stays the same with the troops aboard
        assertEquals(theirs, ai(carrier).getMission().getTarget());
        assertEquals(ours, ai(carrier).getMission(InvasionMission.class).getRally());
        execute(escort);
        assertEquals(carrier.getTile(), escort.getTile());
        execute(carrier);
        assertTrue(ai(carrier).getMission(InvasionMission.class).isSailing());
        for (Unit u : carrier.getUnitList()) assertTrue(NavalCoordinator.isInvading(ai(u)));
        assertTrue(count(ours.getTile()) >= 1); // Somebody stays home

        java.util.List<Unit> troops = carrier.getUnitList();
        for (int i = 0; i < 12 && !carrier.isEmpty(); i++) {
            for (Unit u : troops) u.setMovesLeft(u.getInitialMovesLeft());
            for (Unit u : troops) assertTrue(ai.checkTransport(ai(u)));
            execute(carrier);
            execute(escort);
            if (ai(carrier).hasMission(InvasionMission.class) && i < 2) {
                assertEquals(carrier.getTile(), escort.getTile());
            }
        }
        assertTrue(carrier.isEmpty());
        for (Unit u : troops) {
            assertTrue(u.getTile().isLand());
            assertTrue(u.getTile().getDistanceTo(theirs.getTile()) <= 2);
            final Mission m = ai(u).getMission();
            assertTrue(m instanceof UnitSeekAndDestroyMission);
            assertTrue(NavalCoordinator.isLanded(ai(u)));
        }

        // Nobody defends the colony, so it falls.
        for (int i = 0; i < 4 && !dutch.owns(theirs); i++) {
            for (Unit u : troops) if (!u.isDisposed() && ai(u).hasMission()) execute(u);
        }
        assertTrue(dutch.owns(theirs));
    }

    public void testNoInvasion() {
        start();
        army(5);
        final Unit carrier = unit(dutch, ours.getTile(), merchantman);
        profile(3, 3, 3, 3, 1, 5); // Not a conqueror
        coordinate();
        assertFalse(ai(carrier).hasMission(InvasionMission.class));
        profile(3, 3, 3, 3, 5, 1);
        for (int i = 0; i < 30; i++) {
            new ServerUnit(game, theirs.getTile(), french, colonist, dragoon);
        }
        while (game.getTurn().getNumber() % 5 != 0) game.setTurn(game.getTurn().next());
        coordinate();
        assertFalse(ai(carrier).hasMission(InvasionMission.class));
    }

    private static long count(Tile tile) {
        return tile.getUnits().filter(u -> !u.isNaval() && u.isOffensiveUnit()).count();
    }
}
