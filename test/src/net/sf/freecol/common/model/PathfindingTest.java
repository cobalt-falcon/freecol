/**
 *  Copyright (C) 2002-2022  The FreeCol Team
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

package net.sf.freecol.common.model;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import net.sf.freecol.common.model.pathfinding.CostDecider;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.model.pathfinding.GoalDecider;
import net.sf.freecol.common.model.pathfinding.GoalDeciders;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.server.model.ServerUnit;

import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;



public class PathfindingTest extends FreeColTestCase {

    private final TileType plainsType
        = spec().getTileType("model.tile.plains");

    private final UnitType colonistType
        = spec().getUnitType("model.unit.freeColonist");



    public void testComposedGoalDeciders() {
        final Game game = getStandardGame();
        final Map map = getCoastTestMap(plainsType, true);
        game.changeMap(map);

        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        PathNode path;
        GoalDecider gd;

        Tile colonyTile = map.getTile(9, 2);
        Colony colony = FreeColTestUtils.getColonyBuilder().player(dutch)
            .colonyTile(colonyTile).build();
        assertTrue(colonyTile.isShore());

        Tile unitTile = map.getTile(9, 3);
        Unit unit = new ServerUnit(game, unitTile, dutch, colonistType);

        Tile nativeTile = map.getTile(9, 4);
        IndianSettlement is = new FreeColTestCase.IndianSettlementBuilder(game)
            .settlementTile(nativeTile).build();
        assertTrue(nativeTile.isShore());
            
        GoalDecider settlementGD = new GoalDecider() {
                private PathNode goal = null;
                public PathNode getGoal() { return goal; }
                public boolean hasSubGoals() { return true; }
                public boolean check(Unit u, PathNode path) {
                    Tile tile = path.getTile();
                    if (tile.hasSettlement()) {
                        goal = path;
                        return true;
                    }
                    return false;
                }
            };

        GoalDecider colonyGD = new GoalDecider() {
                private PathNode goal = null;
                public PathNode getGoal() { return goal; }
                public boolean hasSubGoals() { return true; }
                public boolean check(Unit u, PathNode path) {
                    Tile tile = path.getTile();
                    if (tile.getColony() != null) {
                        goal = path;
                        return true;
                    }
                    return false;
                }
            };

        GoalDecider nativeGD = new GoalDecider() {
                private PathNode goal = null;
                public PathNode getGoal() { return goal; }
                public boolean hasSubGoals() { return true; }
                public boolean check(Unit u, PathNode path) {
                    Tile tile = path.getTile();
                    if (tile.getIndianSettlement() != null) {
                        goal = path;
                        return true;
                    }
                    return false;
                }
            };

        GoalDecider ownedGD = new GoalDecider() {
                private PathNode goal = null;
                public PathNode getGoal() { return goal; }
                public boolean hasSubGoals() { return true; }
                public boolean check(Unit u, PathNode path) {
                    Tile tile = path.getTile();
                    if (tile.getOwner() == dutch) {
                        goal = path;
                        return true;
                    }
                    return false;
                }
            };

        gd = GoalDeciders.getComposedGoalDecider(true, ownedGD, settlementGD);
        path = unit.search(unitTile, gd, null, 1, null);
        assertNotNull(path);
        assertEquals("Composed-AND GoalDecider should find colony", colonyTile,
                     path.getLastNode().getTile());
        gd = GoalDeciders.getComposedGoalDecider(true, settlementGD, ownedGD);
        path = unit.search(unitTile, gd, null, 1, null);
        assertNotNull(path);
        assertEquals("Composed-AND GoalDecider should still find colony", colonyTile,
                     path.getLastNode().getTile());

        gd = GoalDeciders.getComposedGoalDecider(false, nativeGD, colonyGD);
        path = unit.search(unitTile, gd, null, 1, null);
        assertNotNull(path);
        assertEquals("Composed-OR GoalDecider should find natives", nativeTile,
                     path.getLastNode().getTile());
        // Reverse priority: the preceding case already checks native-first OR.
        gd = GoalDeciders.getComposedGoalDecider(false, colonyGD, nativeGD);
        path = unit.search(unitTile, gd, null, 1, null);
        assertNotNull(path);
        assertEquals("Composed-OR GoalDecider should find colony", colonyTile,
                     path.getLastNode().getTile());
    }

    private static int cost(PathNode path) {
        return (path == null) ? -1 : path.getLastNode().getCost();
    }

    private Unit unit(Game game, String nation, String type, Tile tile) {
        return new ServerUnit(game, tile,
            game.getPlayerByNationId("model.nation." + nation),
            spec().getUnitType("model.unit." + type));
    }

    /** The same rules, but the search only knows the distance to the goal. */
    private static CostDecider plain(final CostDecider cd) {
        return new CostDecider() {
            public int getCost(Unit u, Location from, Location to, int left) {
                return cd.getCost(u, from, to, left);
            }
            public int getMovesLeft() { return cd.getMovesLeft(); }
            public int getNewTurns() { return cd.getNewTurns(); }
        };
    }

    /** A land with hills, mountains and roads, and the sea beside it. */
    private Map mixedMap(Game game, Random random) {
        final Map map = getCoastTestMap(plainsType, true);
        game.changeMap(map);
        final TileType hills = spec().getTileType("model.tile.hills"),
            mountains = spec().getTileType("model.tile.mountains");
        for (Tile t : map.getTileList(Tile::isLand)) {
            int r = random.nextInt(10);
            if (r < 3) t.setType(hills); else if (r < 5) t.setType(mountains);
        }
        for (Tile t : map.getTileList(Tile::isLand)) {
            if (random.nextInt(3) == 0) t.addRoad().setTurnsToComplete(0);
        }
        return map;
    }

    /** Estimating the turns to the goal may not make any route worse. */
    public void testTurnsHeuristic() {
        final Game game = getStandardGame();
        final Random random = new Random(3);
        final Map map = mixedMap(game, random);
        final Unit[] units = {
            unit(game, "dutch", "freeColonist", map.getTile(5, 5)),
            unit(game, "dutch", "wagonTrain", map.getTile(5, 6)),
            unit(game, "dutch", "merchantman", map.getTile(15, 5)),
            unit(game, "dutch", "privateer", map.getTile(15, 6)) };
        int found = 0;
        for (Unit u : units) {
            java.util.List<Tile> tiles = map.getTileList(t -> t.isLand() != u.isNaval());
            for (int i = 0; i < 60; i++) {
                Tile a = tiles.get(random.nextInt(tiles.size())),
                    b = tiles.get(random.nextInt(tiles.size()));
                u.setMovesLeft(random.nextInt(u.getInitialMovesLeft() + 1));
                for (CostDecider cd : new CostDecider[] {
                        CostDeciders.avoidSettlementsAndBlockingUnits(),
                        CostDeciders.avoidNavalDanger() }) {
                    int c = cost(u.findPath(a, b, null, cd, null));
                    assertEquals(u + " " + a + " " + b,
                        cost(u.findPath(a, b, null, plain(cd), null)), c);
                    if (c >= 0) found++;
                }
            }
        }
        assertEquals(480, found);

        // With a ship to carry the unit.
        final Unit ship = units[2], man = units[0];
        man.setMovesLeft(man.getInitialMovesLeft());
        ship.setMovesLeft(ship.getInitialMovesLeft());
        man.setLocation(ship);
        final CostDecider cd = CostDeciders.avoidSettlementsAndBlockingUnits();
        java.util.List<Tile> land = map.getTileList(Tile::isLand);
        for (int i = 0; i < 60; i++) {
            Tile b = land.get(random.nextInt(land.size()));
            int c = cost(man.findPath(ship.getTile(), b, ship, cd, null));
            assertTrue(c >= 0);
            assertEquals(b.toString(), cost(man.findPath(ship.getTile(), b,
                        ship, plain(cd), null)), c);
        }
    }

    /** Searches at the same time do not disturb each other. */
    public void testTwoSearches() throws Exception {
        final Game game = getStandardGame();
        final Map map = mixedMap(game, new Random(4));
        final Unit u = unit(game, "dutch", "freeColonist", map.getTile(5, 5));
        final java.util.List<Tile> tiles = map.getTileList(Tile::isLand);

        CostDecider shared = CostDeciders.avoidSettlements(),
            one = shared.forSearch(), two = shared.forSearch();
        assertNotSame(one, two);
        assertNotSame(shared, one);
        one.getCost(u, map.getTile(5, 5), map.getTile(6, 5), 3);
        int left = one.getMovesLeft(), turns = one.getNewTurns();
        two.getCost(u, map.getTile(5, 5), map.getTile(6, 5), 0);
        assertEquals(left, one.getMovesLeft());
        assertEquals(turns, one.getNewTurns());

        final int[] expect = new int[tiles.size()];
        for (int i = 0; i < expect.length; i++) {
            expect[i] = cost(u.findPath(u.getTile(), tiles.get(i), null, shared, null));
        }
        final AtomicInteger bad = new AtomicInteger();
        final Thread[] threads = new Thread[2];
        for (int k = 0; k < 2; k++) {
            final int step = k * 7;
            threads[k] = new Thread(() -> {
                    for (int i = 0; i < 3 * expect.length; i++) {
                        int j = (i + step) % expect.length;
                        try {
                            if (cost(u.findPath(u.getTile(), tiles.get(j), null,
                                        shared, null)) != expect[j]) {
                                bad.incrementAndGet();
                            }
                        } catch (RuntimeException e) {
                            bad.incrementAndGet();
                        }
                    }
                });
            threads[k].start();
        }
        for (Thread t : threads) t.join();
        assertEquals(0, bad.get());
    }

    /** A land split by water, that can be crossed at the given rows. */
    private Map splitMap(Game game, int... rows) {
        final Map map = getTestMap(plainsType, true);
        game.changeMap(map);
        final TileType ocean = spec().getTileType("model.tile.ocean");
        for (int y = 0; y < map.getHeight(); y++) {
            boolean open = false;
            for (int r : rows) open |= r == y;
            if (open) continue;
            map.getTile(10, y).setType(ocean);
            map.getTile(11, y).setType(ocean);
        }
        map.resetContiguity();
        return map;
    }

    /** A far foreign unit does not close the only way, a near one does. */
    public void testDistantUnit() {
        final Game game = getStandardGame();
        final Map map = splitMap(game, 7);
        final Tile goal = map.getTile(16, 7), gap = map.getTile(10, 7);
        final Unit far = unit(game, "dutch", "freeColonist", map.getTile(2, 7));
        final int free = cost(far.findPath(goal));
        assertTrue(free > 0);

        final Unit guard = unit(game, "french", "freeColonist", gap);
        assertEquals(free, cost(far.findPath(goal)));
        assertEquals(free, cost(far.findPath(far.getTile(), goal, null,
                    CostDeciders.avoidSettlementsAndBlockingUnits(), null)));
        final Map.PathSearch search = map.createMapPathSearch(far, goal);
        while (!search.advance(1L));
        assertEquals(free, cost(search.getPath()));

        far.setLocation(map.getTile(8, 7));
        assertNull(far.findPath(goal));
        // Our own unit is never in the way.
        guard.setLocation(map.getTile(3, 3));
        unit(game, "dutch", "freeColonist", gap);
        assertNotNull(far.findPath(goal));
    }

    /** A ship from Europe does not mind who is in the harbour mouth now. */
    public void testFromEurope() {
        final Game game = getStandardGame();
        final Map map = getCoastTestMap(plainsType, true);
        game.changeMap(map);
        final Tile port = map.getTile(8, 7), mouth = map.getTile(9, 7);
        mouth.setType(spec().getTileType("model.tile.ocean"));
        map.resetContiguity();
        map.resetHighSeasCount();
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        final Colony colony = FreeColTestUtils.getColonyBuilder().player(dutch)
            .colonyTile(port).build();
        assertTrue(colony.isConnectedPort());
        final Unit ship = unit(game, "dutch", "merchantman", map.getTile(13, 7));
        final Europe europe = dutch.getEurope();
        final int free = cost(ship.findPath(europe, port));
        final Tile entry = ship.getBestEntryTile(port);
        assertTrue(free > 0);
        assertNotNull(entry);
        assertNotNull(ship.findPath(port));

        unit(game, "french", "privateer", mouth);
        assertEquals(free, cost(ship.findPath(europe, port, null,
                    CostDeciders.avoidSettlementsAndBlockingUnits(), null)));
        // A merchant expects to lose a turn beside a pirate, no more.
        final int danger = cost(ship.findPath(europe, port));
        assertTrue(danger + " " + free, danger > free && danger < free + 200);
        assertEquals(entry, ship.getBestEntryTile(port));
        // Nearby it does close the harbour, both ways.
        assertNull(ship.findPath(port));
        assertNull(ship.findPath(port, europe));
    }

    /** If there is a way round a guard, take it and do not turn back. */
    public void testWayRoundGuard() {
        final Game game = getStandardGame();
        final Map map = splitMap(game, 7, 1);
        final Tile goal = map.getTile(16, 7);
        final Unit man = unit(game, "dutch", "freeColonist", map.getTile(3, 7));
        unit(game, "french", "freeColonist", map.getTile(10, 7));
        final int turns = man.findPath(goal).getLastNode().getTurns();
        int turn = 0;
        for (; man.getTile() != goal && turn <= turns + 2; turn++) {
            man.setMovesLeft(man.getInitialMovesLeft());
            PathNode path = man.findPath(goal);
            assertNotNull(path);
            for (path = path.next; path != null && path.getTurns() == 0;
                 path = path.next) {
                assertTrue(man.getSimpleMoveType(man.getTile(), path.getTile())
                    .isProgress());
                man.setLocation(path.getTile());
                man.setMovesLeft(path.getMovesLeft());
            }
        }
        assertSame(goal, man.getTile());
        assertTrue(turn + " > " + turns, turn <= turns + 1);
    }

    /** Merchant ships keep clear of the guns of an enemy fort. */
    public void testHostileFort() {
        final Game game = getStandardGame();
        final Map map = getTestMap(spec().getTileType("model.tile.ocean"), true);
        game.changeMap(map);
        final Tile island = map.getTile(10, 7);
        island.setType(plainsType);
        map.resetContiguity();
        final Player dutch = game.getPlayerByNationId("model.nation.dutch"),
            french = game.getPlayerByNationId("model.nation.french");
        final Colony colony = FreeColTestUtils.getColonyBuilder().player(french)
            .colonyTile(island).build();
        colony.addBuilding(new ServerBuilding(game, colony,
                spec().getBuildingType("model.building.fort")));
        assertTrue(colony.canBombardEnemyShip());
        final Unit ship = unit(game, "dutch", "merchantman", map.getTile(7, 7));
        final Tile from = map.getTile(8, 7), near = map.getTile(9, 7);
        final int all = ship.getInitialMovesLeft();
        final CostDecider cd = CostDeciders.avoidNavalDanger();

        dutch.setStance(french, Stance.PEACE);
        french.setStance(dutch, Stance.PEACE);
        cd.getCost(ship, from, near, all);
        assertEquals(all - 3, cd.getMovesLeft());
        final int peace = cost(ship.findPath(map.getTile(13, 7)));

        dutch.setStance(french, Stance.WAR);
        french.setStance(dutch, Stance.WAR);
        cd.getCost(ship, from, near, all);
        assertEquals(all - 6, cd.getMovesLeft());
        assertEquals(0, cd.getNewTurns());
        cd.getCost(ship, from, near, 4);
        assertEquals(all - 2, cd.getMovesLeft());
        assertEquals(1, cd.getNewTurns());

        final PathNode path = ship.findPath(map.getTile(13, 7));
        for (PathNode p = path; p != null; p = p.next) {
            assertFalse(p.getTile().toString(), p.getTile().isDangerousToShip(ship));
        }
        assertTrue(cost(path) >= peace);
        assertTrue(cost(path) <= peace + 6);
        // It is a warning, not a wall.
        assertNotNull(ship.findPath(near));
    }
}
