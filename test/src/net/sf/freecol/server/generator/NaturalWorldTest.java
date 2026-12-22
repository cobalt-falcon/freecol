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

package net.sf.freecol.server.generator;

import java.util.Random;

import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * The natural world generator: the settings must have their effect.
 */
public class NaturalWorldTest extends FreeColTestCase {

    private static NaturalWorld world(int form, int seed, int... kv) {
        NaturalWorld.Settings s = new NaturalWorld.Settings();
        s.form = form;
        for (int i = 0; i < kv.length; i += 2) {
            int v = kv[i + 1];
            switch (kv[i]) {
            case 0: s.landMass = v; break;
            case 1: s.temperature = v; break;
            case 2: s.humidity = v; break;
            case 3: s.mountainNumber = v; break;
            case 4: s.riverNumber = v; break;
            case 5: s.forestNumber = v; break;
            case 6: s.preferredDistanceToEdge = v; break;
            case 7: s.distanceToHighSea = v; break;
            default: break;
            }
        }
        return new NaturalWorld(s, new Random(seed));
    }

    private static final int LAND = 0, TEMP = 1, HUM = 2, MOUNT = 3,
        RIVER = 4, FOREST = 5, PREFERRED = 6, HIGHSEA = 7;

    private static double share(NaturalWorld nw, boolean[][] what) {
        int n = 0, of = 0;
        for (int y = 0; y < nw.height; y++) for (int x = 0; x < nw.width; x++) {
            if (!nw.land[y][x]) continue;
            of++;
            if (what[y][x]) n++;
        }
        return 100.0 * n / Math.max(1, of);
    }

    private static double mean(NaturalWorld nw, double[][] v) {
        double sum = 0;
        int n = 0;
        for (int y = 0; y < nw.height; y++) for (int x = 0; x < nw.width; x++) {
            if (nw.land[y][x]) { sum += v[y][x]; n++; }
        }
        return sum / Math.max(1, n);
    }

    public void testLandShareIsExact() {
        for (int form = 0; form < 3; form++) {
            for (int mass : new int[] { 15, 25, 40 }) {
                NaturalWorld nw = world(form, 3, LAND, mass);
                int land = 0;
                for (int y = NaturalWorld.POLAR; y < nw.height - NaturalWorld.POLAR; y++) {
                    for (int x = 0; x < nw.width; x++) if (nw.land[y][x]) land++;
                }
                double pct = 100.0 * land / ((nw.height - 2 * NaturalWorld.POLAR) * nw.width);
                assertTrue("form " + form + " land " + mass + ": " + pct,
                    Math.abs(pct - mass) < 2.0);
            }
        }
    }

    public void testSameSeedSameWorld() {
        NaturalWorld a = world(NaturalWorld.MIXED, 11), b = world(NaturalWorld.MIXED, 11);
        for (int y = 0; y < a.height; y++) for (int x = 0; x < a.width; x++) {
            assertEquals(a.land[y][x], b.land[y][x]);
            assertEquals(a.river[y][x], b.river[y][x]);
            assertEquals(a.forest[y][x], b.forest[y][x]);
        }
    }

    public void testMountainNumber() {
        NaturalWorld f = world(NaturalWorld.CONTINENTS, 5, MOUNT, 20);
        NaturalWorld m = world(NaturalWorld.CONTINENTS, 5, MOUNT, 7);
        double few = share(f, f.mountain);
        double many = share(m, m.mountain);
        assertTrue("few " + few, Math.abs(few - 2.5) < 1.0);
        assertTrue("many " + many, Math.abs(many - 7.1) < 1.0);
        assertTrue("hills follow", share(m, m.hill) > share(f, f.hill));
    }

    public void testRiverNumber() {
        NaturalWorld few = world(NaturalWorld.MIXED, 5, RIVER, 5);
        NaturalWorld many = world(NaturalWorld.MIXED, 5, RIVER, 40);
        assertTrue(share(few, few.river) < 4);
        assertTrue(share(many, many.river) > 3 * share(few, few.river));
        // Every river flows on, over a side, to water or another river.
        for (int y = 0; y < many.height; y++) for (int x = 0; x < many.width; x++) {
            if (!many.river[y][x]) continue;
            int d = many.down[y][x];
            assertTrue("river drains at " + x + "," + y, d >= 0);
            int dy = d / many.width;
            assertEquals("over a side", 1, Math.abs(dy - y));
        }
    }

    public void testForestNumber() {
        NaturalWorld few = world(NaturalWorld.MIXED, 5, FOREST, 10);
        NaturalWorld many = world(NaturalWorld.MIXED, 5, FOREST, 90);
        assertTrue(Math.abs(share(few, few.forest) - 10) < 2);
        assertTrue(Math.abs(share(many, many.forest) - 90) < 2);
    }

    public void testHumidityAndTemperature() {
        NaturalWorld dry = world(NaturalWorld.CONTINENTS, 5, HUM, 25);
        NaturalWorld wet = world(NaturalWorld.CONTINENTS, 5, HUM, 60);
        assertTrue(mean(wet, wet.moisture) > mean(dry, dry.moisture) + 30);
        NaturalWorld cold = world(NaturalWorld.CONTINENTS, 5, TEMP, 0);
        NaturalWorld hot = world(NaturalWorld.CONTINENTS, 5, TEMP, 4);
        assertTrue(mean(hot, hot.temperature) > mean(cold, cold.temperature) + 10);
        assertTrue("cold worlds have more lakes",
            share(cold, cold.lake) >= share(hot, hot.lake));
    }

    public void testDistanceToEdge() {
        for (int[] e : new int[][] { { 5, 4 }, { 2, 8 }, { 10, 3 } }) {
            NaturalWorld nw = world(NaturalWorld.MIXED, 9, PREFERRED, e[0], HIGHSEA, e[1]);
            int near = Math.max(e[0], e[1] + 1);
            for (int y = 0; y < nw.height; y++) for (int x = 0; x < nw.width; x++) {
                double col = Math.min(x + 0.5 * (y % 2), nw.width - 1 - x - 0.5 * (y % 2));
                if (col < near) assertFalse("land at " + x + "," + y, nw.land[y][x]);
            }
        }
    }

    public void testGeneratedMap() {
        for (int gen = MapGeneratorOptions.LAND_GENERATOR_NATURAL_ISLANDS;
             gen <= MapGeneratorOptions.LAND_GENERATOR_NATURAL_CONTINENTS; gen++) {
            spec().setFile(MapGeneratorOptions.IMPORT_FILE, null);
            spec().setInteger(MapGeneratorOptions.LAND_GENERATOR_TYPE, gen);
            Game g = getStandardGame();
            g.setNationOptions(new NationOptions(spec()));
            new SimpleMapGenerator(new Random(gen)).generateMap(g, null, false,
                new LogBuilder(-1));
            Map map = g.getMap();
            assertNotNull(map);
            int west = 0, east = 0, rivers = 0, lakes = 0;
            for (Tile t : map.getTileList(t -> true)) {
                if (t.getType().getId().equals("model.tile.highSeas")) {
                    if (t.getX() < map.getWidth() / 2) west++; else east++;
                }
                if (t.getType().getId().equals("model.tile.lake")) lakes++;
                TileImprovement river = t.getRiver();
                if (river == null) continue;
                rivers++;
                for (Direction d : Direction.longSides) {
                    if (!river.isConnectedTo(d)) continue;
                    Tile n = t.getNeighbourOrNull(d);
                    assertNotNull(n);
                    assertTrue("river at " + t + " runs on to " + n,
                        !n.isLand() || n.hasRiver()
                        || n.getType().getId().equals("model.tile.greatRiver"));
                }
            }
            assertTrue("high seas west", west > 0);
            assertTrue("high seas east", east > 0);
            assertTrue("rivers", rivers > 0);
            assertTrue("no inland seas of lake tiles: " + lakes, lakes < 60);
        }
        spec().setInteger(MapGeneratorOptions.LAND_GENERATOR_TYPE,
            MapGeneratorOptions.LAND_GENERATOR_NATURAL_MIXED);
    }
}
