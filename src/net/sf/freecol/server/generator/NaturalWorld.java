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

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.Random;

import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.option.OptionGroup;


/**
 * A natural world: land, relief, water and climate made in one chain, in
 * which every setting shapes the land as well as the terrain types.
 *
 * <ol>
 * <li>Height map by land form (warped noise): islands (island arcs,
 *     straits), mixed (land around inland seas) or continents.  A cold
 *     world has rugged, fjorded coasts, a warm one smooth coasts.</li>
 * <li>The land keeps the preferred distance from the east/west edge and
 *     room for high seas beyond the coast; a form that leaves a wide empty
 *     sea is stretched east-west towards the high seas.</li>
 * <li>Sea level: the height above which exactly the chosen land share
 *     lies.</li>
 * <li>Erosion by the rivers: broad valleys and gorges in a wet world,
 *     narrow canyons and mesas in a dry one.  The sea level is taken
 *     again afterwards.</li>
 * <li>Mountain ranges along warped ridges of the high land, hills along
 *     their flanks (mountainNumber).</li>
 * <li>Water: depressions filled from the sea, steepest descent over the
 *     four diamond sides (FreeCol rivers only cross sides); small deep
 *     basins become lakes.  The rivers are the largest drainage lines
 *     (riverNumber).</li>
 * <li>Temperature from latitude and altitude (temperature option,
 *     minimum/maximum latitude).</li>
 * <li>Precipitation from the wind: trade winds from the east in the
 *     tropics, westerlies in the middle latitudes, polar easterlies.
 *     Rain on windward slopes, rain shadow in the lee, drier interiors.
 *     Moisture = level of the humidity option + precipitation + coasts,
 *     rivers and lakes.</li>
 * <li>Forest where the rain falls (forestNumber).</li>
 * </ol>
 *
 * The tile types are chosen afterwards by {@link TerrainGenerator}, by
 * best fit of temperature and moisture to the ranges of the rules, so
 * mods keep working.  High seas follow the game's own rule
 * ({@code Map.resetHighSeas}).
 *
 * Arrays are indexed [y][x]; the map is FreeCol's staggered diamond grid.
 */
public final class NaturalWorld {

    /** Land forms. */
    public static final int ISLANDS = 0, MIXED = 1, CONTINENTS = 2;

    /** Rows of polar ice at the top and bottom. */
    public static final int POLAR = 2;

    /** Meander noise on the flow surface: wandering rivers. */
    private static final double MEANDER = 0.16;

    /** Depth of the sea straits between islands. */
    private static final double STRAITS = 1.4;

    /** The furthest a land form is stretched east-west. */
    private static final double MAX_STRETCH = 1.8;

    /** Rows of the temperature option table: cold, chilly, temperate, warm, hot. */
    private static final double[] POLE = { -20, -14, -9, -5, 0 },
        EQUATOR = { 25, 30, 35, 40, 40 },
        ROUGH = { 2.0, 1.6, 1.0, 0.6, 0.4 },
        PEAKS = { 1.25, 1.15, 1.0, 0.8, 0.7 },
        LAKE_DEPTH = { 0.012, 0.020, 0.035, 0.050, 0.065 };

    /** The humidity option (25-60) and the climate it gives, interpolated. */
    private static final double[] HUMIDITY = { 25, 35, 40, 55, 60 },
        MOISTURE = { 8, 20, 40, 54, 62 },
        ERODE = { 0.04, 0.06, 0.10, 0.16, 0.19 },
        VALLEY_WIDTH = { 0.5, 0.6, 1.0, 1.6, 1.9 },
        MESA = { 0.8, 0.6, 0, 0, 0 },
        LAKES = { 1.9, 1.6, 1.0, 0.8, 0.7 },
        FLOOD = { 0, 0, 8, 16, 20 };


    /** The settings, read from the map generator options. */
    public static final class Settings {
        public int width = 40, height = 100, form = MIXED, landMass = 25;
        public int temperature = MapGeneratorOptions.TEMPERATURE_TEMPERATE;
        public int humidity = 40, mountainNumber = 10, riverNumber = 15,
            forestNumber = 50;
        public int preferredDistanceToEdge = 5, maximumDistanceToEdge = 10,
            distanceToHighSea = 4;
        public int minimumLatitude = -90, maximumLatitude = 90;

        public Settings() {}

        /**
         * Read the settings from the map generator options.
         *
         * @param mgo The map generator {@code OptionGroup}.
         * @param form The land form.
         */
        public Settings(OptionGroup mgo, int form) {
            this.form = form;
            width = mgo.getInteger(MapGeneratorOptions.MAP_WIDTH);
            height = mgo.getInteger(MapGeneratorOptions.MAP_HEIGHT);
            landMass = mgo.getInteger(MapGeneratorOptions.LAND_MASS);
            temperature = mgo.getRange(MapGeneratorOptions.TEMPERATURE);
            humidity = mgo.getRange(MapGeneratorOptions.HUMIDITY);
            mountainNumber = mgo.getRange(MapGeneratorOptions.MOUNTAIN_NUMBER);
            riverNumber = mgo.getRange(MapGeneratorOptions.RIVER_NUMBER);
            forestNumber = mgo.getRange(MapGeneratorOptions.FOREST_NUMBER);
            preferredDistanceToEdge = mgo.getInteger(MapGeneratorOptions.PREFERRED_DISTANCE_TO_EDGE);
            maximumDistanceToEdge = mgo.getInteger(MapGeneratorOptions.MAXIMUM_DISTANCE_TO_EDGE);
            distanceToHighSea = mgo.getInteger(MapGeneratorOptions.DISTANCE_TO_HIGH_SEA);
            int a = clamp(mgo.getInteger(MapGeneratorOptions.MINIMUM_LATITUDE), -90, 90);
            int b = clamp(mgo.getInteger(MapGeneratorOptions.MAXIMUM_LATITUDE), -90, 90);
            minimumLatitude = Math.min(a, b);
            maximumLatitude = Math.max(a, b);
        }

        /** Share of the land with mountains, in percent. */
        public double mountainPercent() {
            return Math.min(25.0, 50.0 / Math.max(2, mountainNumber));
        }

        /** Share of the (river capable) land with a river, in percent. */
        public double riverPercent() {
            return Math.min(25.0, 0.5 * Math.max(0, riverNumber));
        }
    }

    public final Settings settings;
    public final int width, height;

    /** Land (polar ice rows excluded), lakes are land with water on it. */
    public final boolean[][] land;
    public final boolean[][] lake, mountain, hill, forest, river;
    /** Temperature (-20..40) and moisture (0..100) of every tile. */
    public final double[][] temperature, moisture;
    /** Water collected from upstream, in tiles. */
    public final double[][] accumulation;
    /** The tile water flows to, as y * width + x, or -1. */
    public final int[][] down;
    /** The accumulation a river needs. */
    public double catchment;
    /** East-west stretch that was applied to the land form. */
    public double stretch = 1.0;

    private final Random rng;
    private final double[][] sx, sy, lat;


    /**
     * Make a natural world.
     *
     * @param settings The {@code Settings} to use.
     * @param random The source of randomness (the game's, for
     *     reproducible games).
     */
    public NaturalWorld(Settings settings, Random random) {
        this.settings = settings;
        this.width = Math.max(8, settings.width);
        this.height = Math.max(4 * POLAR + 4, settings.height);
        this.rng = new Random(random.nextLong());
        final int W = width, H = height;
        land = new boolean[H][W];
        lake = new boolean[H][W];
        mountain = new boolean[H][W];
        hill = new boolean[H][W];
        forest = new boolean[H][W];
        river = new boolean[H][W];
        temperature = new double[H][W];
        moisture = new double[H][W];
        accumulation = new double[H][W];
        down = new int[H][W];
        sx = new double[H][W];
        sy = new double[H][W];
        lat = new double[H][W];
        final double latRange = settings.maximumLatitude - settings.minimumLatitude;
        for (int y = 0; y < H; y++) {
            double l = Math.abs(settings.minimumLatitude
                + latRange * y / Math.max(1, H - 1)) / 90.0;
            for (int x = 0; x < W; x++) {
                sx[y][x] = x + 0.5 * (y % 2);
                sy[y][x] = y * 0.5;
                lat[y][x] = l;
            }
        }
        generate();
    }

    /**
     * Is a tile a polar ice row?
     *
     * @param y The row.
     * @return True for the polar rows.
     */
    public boolean isPolarRow(int y) {
        return y < POLAR || y >= height - POLAR;
    }

    // -- The chain --

    private void generate() {
        final Settings s = settings;
        final int W = width, H = height;
        final int t = clamp(s.temperature, 0, 4);
        final double rough = ROUGH[t], peaks = PEAKS[t];
        final double moistureLevel = interpolate(HUMIDITY, MOISTURE, s.humidity);
        final double flood = interpolate(HUMIDITY, FLOOD, s.humidity);

        // 1-3. Height map, width, sea level.
        double[][] h = heightMap(rough);
        h = fitWidth(h);
        double sea = seaLevel(h);
        setLand(h, sea);
        // 4. Erosion, then the exact land share again.
        h = erode(h, sea, s.humidity);
        sea = seaLevel(h);
        setLand(h, sea);
        openInlandSeas();
        double maxH = sea;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (land[y][x]) maxH = Math.max(maxH, h[y][x]);
        }
        final double[][] elev = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            elev[y][x] = (land[y][x])
                ? Math.max(0, (h[y][x] - sea) / Math.max(1e-6, maxH - sea)) * peaks
                : 0;
        }

        // 5. Mountain ranges and hills.
        final double[][] rx = new double[H][W], ry = new double[H][W];
        final double[][] wa = fbm(sx, sy, 1 / 20.0, 2), wb = fbm(sx, sy, 1 / 20.0, 2);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            rx[y][x] = sx[y][x] + (wa[y][x] - 0.5) * 12;
            ry[y][x] = sy[y][x] + (wb[y][x] - 0.5) * 12;
        }
        final double[][] ridge = ridged(rx, ry, 1 / 18.0, 2);
        final double[][] m = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            m[y][x] = Math.pow(ridge[y][x], 4) * (0.25 + 0.75 * Math.sqrt(elev[y][x]));
        }
        final double pm = s.mountainPercent();
        final double mCut = percentile(m, land, 100 - pm);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            mountain[y][x] = land[y][x] && m[y][x] >= mCut && pm > 0;
        }
        final double[][] nearM = gaussian(toDouble(mountain), 1.2, 1.2);
        final double[][] rr = ridged(sx, sy, 1 / 7.0, 2);
        final double[][] foot = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            foot[y][x] = 0.7 * nearM[y][x] + 0.6 * elev[y][x] * rr[y][x];
        }
        final double hCut = percentile(foot, land, 100 - 2 * pm);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            hill[y][x] = land[y][x] && !mountain[y][x] && foot[y][x] >= hCut && pm > 0;
        }

        // 6. Water.
        final double[][] wob = fbm(sx, sy, 1 / 9.0, 2);
        final double[][] wsx = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            wsx[y][x] = sx[y][x] + 3 * (wob[y][x] - 0.5);
        }
        final double[][] m1 = fbm(wsx, sy, 1 / 10.0, 3), m2 = fbm(sx, sy, 1 / 4.0, 2);
        final double[][] surface = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            surface[y][x] = (land[y][x])
                ? h[y][x] + 0.3 * m[y][x] + MEANDER * (m1[y][x] + 0.3 * m2[y][x])
                : h[y][x];
        }
        final boolean[][] basin = flow(surface, LAKE_DEPTH[t]
            * interpolate(HUMIDITY, LAKES, s.humidity), accumulation, down);
        // Lakes only in small basins: no inland seas of lake tiles.
        for (int[] comp : components(basin)) {
            if (comp.length <= 12) for (int i : comp) lake[i / W][i % W] = true;
        }
        // Rivers: the largest drainage lines, riverNumber sets their share.
        final boolean[][] capable = new boolean[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            capable[y][x] = land[y][x] && !lake[y][x] && !mountain[y][x];
        }
        this.catchment = Math.max(4.0,
            percentile(accumulation, capable, 100 - s.riverPercent()));
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            river[y][x] = capable[y][x] && s.riverPercent() > 0
                && accumulation[y][x] >= catchment;
        }

        // 7. Temperature.
        final int[][] coast = steps(landNoLake(), false, 12);
        final boolean[][] wetNear = dilate(or(river, lake), 2);
        final double pole = POLE[t], equator = EQUATOR[t];
        final double[][] tn = fbm(sx, sy, 1 / 18.0, 3);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            temperature[y][x] = clamp(equator - (equator - pole) * lat[y][x]
                - 14 * elev[y][x] + (tn[y][x] - 0.5) * 8, -20, 40);
        }

        // 8. Precipitation and moisture.
        final double[][] relief = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            relief[y][x] = elev[y][x] + (mountain[y][x] ? 0.5 : 0)
                + (hill[y][x] ? 0.2 : 0);
        }
        final double[][] rain = precipitation(gaussian(relief, 0.7, 0.7));
        final double[][] rz = rank(rain, land);
        final double[][] nz = zScore(fbm(sx, sy, 1 / 16.0, 4), land);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (!land[y][x]) { moisture[y][x] = 100; continue; }
            double v = moistureLevel + 13 * rz[y][x] + 5 * nz[y][x]
                + 6 * Math.exp(-coast[y][x] / 3.0)
                + ((wetNear[y][x]) ? flood : 0);
            if (wetNear[y][x] && elev[y][x] < 0.08) v += flood; // floodplains
            moisture[y][x] = clamp(v, 0, 100);
        }

        // 9. Forest where the rain falls.
        final double[][] fz = zScore(fbm(sx, sy, 1 / 11.0, 4), land);
        final double[][] ff = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            ff[y][x] = 0.7 * rz[y][x] + 0.45 * fz[y][x] + (wetNear[y][x] ? 0.5 : 0);
        }
        final double fCut = percentile(ff, land, 100 - clamp(s.forestNumber, 0, 100));
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            forest[y][x] = land[y][x] && s.forestNumber > 0 && ff[y][x] > fCut;
        }
    }

    private void setLand(double[][] h, double sea) {
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            land[y][x] = !isPolarRow(y) && h[y][x] > sea;
        }
    }

    /**
     * An enclosed sea larger than a lake gets a strait to the open sea
     * (like Gibraltar), so ships can reach it from Europe and it does not
     * turn into one huge lake.  The strait takes the shortest way through
     * the land.
     */
    private void openInlandSeas() {
        final int W = width, H = height;
        final int[] n = new int[16];
        for (int round = 0; round < 32; round++) {
            // Water connected to the east/west edge.
            final boolean[][] open = new boolean[H][W];
            final ArrayDeque<int[]> q = new ArrayDeque<>();
            for (int y = POLAR; y < H - POLAR; y++) {
                for (int x : new int[] { 0, W - 1 }) {
                    if (!land[y][x] && !open[y][x]) {
                        open[y][x] = true;
                        q.add(new int[] { y, x });
                    }
                }
            }
            while (!q.isEmpty()) {
                final int[] p = q.poll();
                final int k = neighbours(p[1], p[0], n);
                for (int i = 0; i < k; i += 2) {
                    final int nx = n[i], ny = n[i + 1];
                    if (isPolarRow(ny) || land[ny][nx] || open[ny][nx]) continue;
                    open[ny][nx] = true;
                    q.add(new int[] { ny, nx });
                }
            }
            // The enclosed water bodies, large ones only.
            final boolean[][] closed = new boolean[H][W];
            for (int y = POLAR; y < H - POLAR; y++) for (int x = 0; x < W; x++) {
                closed[y][x] = !land[y][x] && !open[y][x];
            }
            int[] target = null;
            for (int[] comp : components(closed)) {
                if (comp.length > 12) { target = comp; break; }
            }
            if (target == null) return;
            final boolean[][] goal = new boolean[H][W];
            for (int i : target) goal[i / W][i % W] = true;
            // Shortest path from the open sea through the land.
            final int[][] from = new int[H][W];
            for (int[] row : from) Arrays.fill(row, -2);
            for (int y = POLAR; y < H - POLAR; y++) for (int x = 0; x < W; x++) {
                if (open[y][x]) { from[y][x] = -1; q.add(new int[] { y, x }); }
            }
            int end = -1;
            while (!q.isEmpty() && end < 0) {
                final int[] p = q.poll();
                final int k = neighbours(p[1], p[0], n);
                for (int i = 0; i < k; i += 2) {
                    final int nx = n[i], ny = n[i + 1];
                    if (isPolarRow(ny) || from[ny][nx] != -2) continue;
                    from[ny][nx] = p[0] * W + p[1];
                    if (goal[ny][nx]) { end = ny * W + nx; break; }
                    if (land[ny][nx]) q.add(new int[] { ny, nx });
                }
            }
            q.clear();
            if (end < 0) return;
            for (int c = from[end / W][end % W]; c >= 0; c = from[c / W][c % W]) {
                land[c / W][c % W] = false;
            }
        }
    }

    private boolean[][] landNoLake() {
        boolean[][] r = new boolean[height][width];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            r[y][x] = land[y][x] && !lake[y][x];
        }
        return r;
    }

    // -- 1. Height map --

    private double[][] heightMap(double rough) {
        final int W = width, H = height;
        final double SW = W, SH = H * 0.5;
        final double[][] wx = fbm(sx, sy, 1 / 22.0, 3), wy = fbm(sx, sy, 1 / 22.0, 3);
        final double[][] px = new double[H][W], py = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            wx[y][x] = (wx[y][x] - 0.5) * 9;
            wy[y][x] = (wy[y][x] - 0.5) * 9;
            px[y][x] = sx[y][x] + wx[y][x];
            py[y][x] = sy[y][x] + wy[y][x];
        }
        final double[][] detail = fbm(px, py, 1 / 9.0, 5);
        final double[][] fjord = ridged(px, py, 1 / 5.0, 3);
        final double[][] h = new double[H][W];
        switch (settings.form) {
        case CONTINENTS: {
            final double[][] base = new double[H][W];
            final int n = 2 + rng.nextInt(2);
            for (int i = 0; i < n; i++) {
                addBlob(base, px, py, SW * (0.30 + 0.40 * rng.nextDouble()),
                    SH * ((i + 0.5) / n + 0.12 * (rng.nextDouble() - 0.5)),
                    SW * (0.30 + 0.08 * rng.nextDouble()),
                    SH * (0.28 + 0.10 * rng.nextDouble()), 1.0);
            }
            final double[][] big = fbm(px, py, 1 / 30.0, 4);
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                h[y][x] = 0.65 * base[y][x] + 0.55 * big[y][x]
                    + 0.25 * rough * detail[y][x];
            }
            break;
        }
        case ISLANDS: {
            final double[][] base = new double[H][W];
            final int arcs = 4 + rng.nextInt(3);
            for (int a = 0; a < arcs; a++) {
                final double x0 = SW * (0.2 + 0.6 * rng.nextDouble()),
                    y0 = SH * (0.15 + 0.7 * rng.nextDouble());
                final double ang = rng.nextDouble() * 2 * Math.PI,
                    curve = (rng.nextDouble() - 0.5) * 0.12,
                    step = 2.2 + rng.nextDouble();
                final int n = 6 + rng.nextInt(7);
                for (int k = 0; k < n; k++) {
                    final double d = k * step, r = 0.7 + 1.3 * rng.nextDouble();
                    addBlob(base, px, py, x0 + Math.cos(ang + curve * d) * d,
                        y0 + Math.sin(ang + curve * d) * d, r * 1.2, r, 1.0);
                }
            }
            final int scattered = 25 + rng.nextInt(15);
            for (int i = 0; i < scattered; i++) {
                final double r = 0.8 + 4.5 * Math.pow(rng.nextDouble(), 3);
                addBlob(base, px, py, SW * (0.15 + 0.7 * rng.nextDouble()),
                    SH * (0.1 + 0.8 * rng.nextDouble()), r * 1.3, r, 1.0);
            }
            final double[][] qx = new double[H][W], qy = new double[H][W];
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                qx[y][x] = px[y][x] + 0.5 * wy[y][x];
                qy[y][x] = py[y][x] + 0.5 * wx[y][x];
            }
            final double[][] strait = ridged(qx, qy, 1 / 13.0, 2);
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                h[y][x] = 0.9 * Math.min(base[y][x], 1.0)
                    + 0.35 * rough * detail[y][x] - 0.1
                    - STRAITS * Math.pow(clamp((strait[y][x] - 0.55) / 0.45, 0, 1), 1.5);
            }
            break;
        }
        default: { // MIXED
            final double[][] base = fbm(px, py, 1 / 24.0, 3);
            final double[][] basin = new double[H][W];
            final int n = 2 + rng.nextInt(3);
            for (int i = 0; i < n; i++) {
                addBlob(basin, px, py, SW * (0.2 + 0.6 * rng.nextDouble()),
                    SH * (0.2 + 0.6 * rng.nextDouble()),
                    SW * (0.06 + 0.10 * rng.nextDouble()),
                    SH * (0.06 + 0.10 * rng.nextDouble()), 1.0);
            }
            final double[][] small = fbm(px, py, 1 / 6.0, 3);
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                h[y][x] = 0.55 + 0.45 * base[y][x] - 0.6 * Math.min(basin[y][x], 1.2)
                    + 0.55 * rough * detail[y][x] + 0.25 * small[y][x];
            }
            break;
        }
        }
        final double p = 0.78; // less land towards the poles
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            h[y][x] -= 0.10 * (rough - 1.0) * fjord[y][x]; // inlets
            h[y][x] -= Math.pow(clamp((lat[y][x] - p) / (1 - p), 0, 1), 1.5);
        }
        return h;
    }

    private static void addBlob(double[][] a, double[][] px, double[][] py,
                                double cx, double cy, double rx, double ry,
                                double weight) {
        for (int y = 0; y < a.length; y++) for (int x = 0; x < a[y].length; x++) {
            final double dx = (px[y][x] - cx) / rx, dy = (py[y][x] - cy) / ry;
            a[y][x] += weight * Math.exp(-(dx * dx + dy * dy));
        }
    }

    // -- 2. Width: open sea towards Europe, and not too far away --

    private double[][] fitWidth(double[][] h) {
        final int W = width, H = height;
        final Settings s = settings;
        final int near = Math.max(s.preferredDistanceToEdge, s.distanceToHighSea + 1);
        final double sea = seaLevel(h);
        final double[] cum = new double[W];
        double total = 0;
        for (int x = 0; x < W; x++) {
            for (int y = POLAR; y < H - POLAR; y++) if (h[y][x] > sea) total++;
            cum[x] = total;
        }
        int x0 = 0, x1 = W - 1;
        if (total > 0) {
            while (x0 < W - 1 && cum[x0] / total < 0.01) x0++;
            while (x1 > 0 && cum[x1 - 1] / total >= 0.99) x1--;
        }
        final double want = (W - 1 - 2 * near - 2) / (double)Math.max(1, x1 - x0);
        final double k = Math.min(MAX_STRETCH, want);
        double[][] out = h;
        if (k > 1.02 || k < 1.0) {
            this.stretch = k;
            out = new double[H][W];
            final double c = (x0 + x1) / 2.0, ct = (W - 1) / 2.0;
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                out[y][x] = interpRow(h[y], sx[y], ct + (sx[y][x] - ct) / k + (c - ct));
            }
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            final double col = Math.min(sx[y][x], W - 1 - sx[y][x]);
            out[y][x] -= 0.9 * Math.pow(clamp((near + 3 - col) / 3.0, 0, 1), 1.5);
            if (col < near) out[y][x] -= 10.0;
        }
        return out;
    }

    private static double interpRow(double[] v, double[] xs, double at) {
        final int n = v.length;
        if (at <= xs[0]) return v[0];
        if (at >= xs[n - 1]) return v[n - 1];
        int i = (int)Math.floor(at - xs[0]);
        i = clamp(i, 0, n - 2);
        final double f = (at - xs[i]) / (xs[i + 1] - xs[i]);
        return v[i] + f * (v[i + 1] - v[i]);
    }

    // -- 3. Sea level --

    private double seaLevel(double[][] h) {
        final int n = (height - 2 * POLAR) * width;
        final double[] v = new double[n];
        int i = 0;
        for (int y = POLAR; y < height - POLAR; y++) {
            for (int x = 0; x < width; x++) v[i++] = h[y][x];
        }
        Arrays.sort(v);
        return percentileSorted(v, 100 - clamp(settings.landMass, 1, 99));
    }

    // -- 4. Erosion --

    private double[][] erode(double[][] h, double sea, int humidity) {
        final int W = width, H = height;
        final double[][] acc = new double[H][W];
        flow(h, 1e9, acc, new int[H][W]);
        double maxAcc = 1;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (land[y][x]) maxAcc = Math.max(maxAcc, acc[y][x]);
        }
        final double[][] a = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            a[y][x] = (land[y][x]) ? Math.sqrt(acc[y][x]) / Math.sqrt(maxAcc) : 0;
        }
        final double width = interpolate(HUMIDITY, VALLEY_WIDTH, humidity);
        final double depth = interpolate(HUMIDITY, ERODE, humidity);
        final double mesa = interpolate(HUMIDITY, MESA, humidity);
        final double[][] cut = gaussian(a, width, width);
        final double[][] out = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double v = h[y][x] - depth * cut[y][x]
                * Math.sqrt(Math.max(0, h[y][x] - sea)) * 3;
            if (mesa > 0 && land[y][x]) {
                final double e = Math.max(0, v - sea);
                v = sea + (1 - mesa) * e + mesa * Math.floor(e * 8) / 8;
            }
            out[y][x] = v;
        }
        return out;
    }

    // -- 6. Flow: depression filling and steepest descent --

    /**
     * Fill the depressions from the sea, then let every land tile drain to
     * its steepest lower side neighbour.  Flat filled ground gets a small
     * random rise per tile, so water wanders instead of running in
     * straight grid lines.
     *
     * @return The basins deeper than lakeDepth.
     */
    private boolean[][] flow(double[][] hgt, double lakeDepth,
                             double[][] acc, int[][] dn) {
        final int W = width, H = height;
        final double[][] filled = new double[H][W];
        final boolean[][] done = new boolean[H][W];
        final Random jr = new Random(rng.nextLong());
        final PriorityQueue<double[]> pq = new PriorityQueue<>(
            (a, b) -> Double.compare(a[0], b[0]));
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            filled[y][x] = hgt[y][x];
            if (!land[y][x]) {
                done[y][x] = true;
                pq.add(new double[] { hgt[y][x], y, x });
            }
        }
        final int[] n = new int[8];
        while (!pq.isEmpty()) {
            final double[] e = pq.poll();
            final int y = (int)e[1], x = (int)e[2];
            final int k = sides(x, y, n);
            for (int i = 0; i < k; i += 2) {
                final int nx = n[i], ny = n[i + 1];
                if (done[ny][nx]) continue;
                done[ny][nx] = true;
                filled[ny][nx] = Math.max(filled[ny][nx],
                    e[0] + 1e-4 * (0.2 + jr.nextDouble()));
                pq.add(new double[] { filled[ny][nx], ny, nx });
            }
        }
        final java.util.List<int[]> order = new java.util.ArrayList<>();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            dn[y][x] = -1;
            acc[y][x] = 1;
            if (!land[y][x]) continue;
            order.add(new int[] { y, x });
            double best = 0;
            final int k = sides(x, y, n);
            for (int i = 0; i < k; i += 2) {
                final int nx = n[i], ny = n[i + 1];
                final double drop = filled[y][x] - filled[ny][nx];
                if (drop > best) { best = drop; dn[y][x] = ny * W + nx; }
            }
        }
        order.sort((a, b) -> Double.compare(filled[b[0]][b[1]], filled[a[0]][a[1]]));
        for (int[] p : order) {
            final int d = dn[p[0]][p[1]];
            if (d >= 0) acc[d / W][d % W] += acc[p[0]][p[1]];
        }
        final boolean[][] basin = new boolean[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            basin[y][x] = land[y][x] && filled[y][x] - hgt[y][x] > lakeDepth;
        }
        return basin;
    }

    // -- 8. Precipitation --

    /**
     * Wind carries moisture from the sea across the land, row by row.
     * Over water the air takes up moisture; over land it rains out slowly,
     * heavily where the land rises and hardly where it descends.
     */
    private double[][] precipitation(double[][] relief) {
        final int W = width, H = height;
        final double[][] rain = new double[H][W];
        for (int y = 0; y < H; y++) {
            final double l = lat[y][0];
            final boolean fromEast = l < 0.30 || l > 0.72;
            double q = 1.0;
            boolean hasPrev = false;
            double prev = 0;
            for (int i = 0; i < W; i++) {
                final int x = (fromEast) ? W - 1 - i : i;
                if (!land[y][x] || lake[y][x]) {
                    final boolean water = !land[y][x] || lake[y][x];
                    q += (1.0 - q) * ((water) ? 0.5 : 0.2);
                    hasPrev = false;
                    continue;
                }
                final double rise = (hasPrev) ? relief[y][x] - prev : 0.0;
                final double rate = 0.05 + 2.0 * Math.max(0, rise)
                    - 0.3 * Math.max(0, -rise);
                final double r = q * Math.min(0.7, Math.max(0.01, rate));
                rain[y][x] = r;
                q -= 0.55 * r; // forests and lakes give almost half back
                prev = relief[y][x];
                hasPrev = true;
            }
        }
        return gaussian(rain, 2.0, 1.0);
    }

    // -- Grid helpers --

    /**
     * The neighbours across the four sides of a diamond (NE, SE, SW, NW),
     * the only directions a FreeCol river takes.
     *
     * @return The number of coordinates written (2 per neighbour).
     */
    private int sides(int x, int y, int[] out) {
        final int odd = y % 2;
        final int[] c = { x + odd, y - 1, x + odd, y + 1,
                          x - 1 + odd, y + 1, x - 1 + odd, y - 1 };
        int k = 0;
        for (int i = 0; i < 8; i += 2) {
            if (c[i] >= 0 && c[i] < width && c[i + 1] >= 0 && c[i + 1] < height) {
                out[k++] = c[i]; out[k++] = c[i + 1];
            }
        }
        return k;
    }

    /** All eight neighbours (N, NE, E, SE, S, SW, W, NW). */
    private int neighbours(int x, int y, int[] out) {
        final int odd = y % 2;
        final int[] c = { x, y - 2, x + odd, y - 1, x + 1, y, x + odd, y + 1,
                          x, y + 2, x - 1 + odd, y + 1, x - 1, y, x - 1 + odd, y - 1 };
        int k = 0;
        for (int i = 0; i < 16; i += 2) {
            if (c[i] >= 0 && c[i] < width && c[i + 1] >= 0 && c[i + 1] < height) {
                out[k++] = c[i]; out[k++] = c[i + 1];
            }
        }
        return k;
    }

    /** Steps from each tile to the nearest tile where mask != value, up to limit. */
    private int[][] steps(boolean[][] mask, boolean value, int limit) {
        final int W = width, H = height;
        final int[][] d = new int[H][W];
        final ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (mask[y][x] == value) {
                d[y][x] = 0;
                q.add(new int[] { y, x });
            } else {
                d[y][x] = limit;
            }
        }
        final int[] n = new int[16];
        while (!q.isEmpty()) {
            final int[] p = q.poll();
            final int nd = d[p[0]][p[1]] + 1;
            if (nd >= limit) continue;
            final int k = neighbours(p[1], p[0], n);
            for (int i = 0; i < k; i += 2) {
                if (d[n[i + 1]][n[i]] > nd) {
                    d[n[i + 1]][n[i]] = nd;
                    q.add(new int[] { n[i + 1], n[i] });
                }
            }
        }
        return d;
    }

    private boolean[][] dilate(boolean[][] a, int iterations) {
        final boolean[][] inverse = new boolean[height][width];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            inverse[y][x] = !a[y][x];
        }
        final int[][] d = steps(inverse, false, iterations + 1);
        final boolean[][] r = new boolean[height][width];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            r[y][x] = d[y][x] <= iterations;
        }
        return r;
    }

    /** Connected components (eight neighbours) as lists of y * width + x. */
    private java.util.List<int[]> components(boolean[][] a) {
        final int W = width, H = height;
        final boolean[][] seen = new boolean[H][W];
        final java.util.List<int[]> out = new java.util.ArrayList<>();
        final int[] n = new int[16];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (!a[y][x] || seen[y][x]) continue;
            final java.util.List<Integer> comp = new java.util.ArrayList<>();
            final ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[] { y, x });
            seen[y][x] = true;
            while (!q.isEmpty()) {
                final int[] p = q.poll();
                comp.add(p[0] * W + p[1]);
                final int k = neighbours(p[1], p[0], n);
                for (int i = 0; i < k; i += 2) {
                    final int nx = n[i], ny = n[i + 1];
                    if (a[ny][nx] && !seen[ny][nx]) {
                        seen[ny][nx] = true;
                        q.add(new int[] { ny, nx });
                    }
                }
            }
            out.add(comp.stream().mapToInt(Integer::intValue).toArray());
        }
        return out;
    }

    private static boolean[][] or(boolean[][] a, boolean[][] b) {
        final boolean[][] r = new boolean[a.length][a[0].length];
        for (int y = 0; y < a.length; y++) for (int x = 0; x < a[y].length; x++) {
            r[y][x] = a[y][x] || b[y][x];
        }
        return r;
    }

    private static double[][] toDouble(boolean[][] a) {
        final double[][] r = new double[a.length][a[0].length];
        for (int y = 0; y < a.length; y++) for (int x = 0; x < a[y].length; x++) {
            r[y][x] = (a[y][x]) ? 1 : 0;
        }
        return r;
    }

    // -- Statistics helpers --

    private static double percentile(double[][] v, boolean[][] mask, double p) {
        int n = 0;
        for (int y = 0; y < v.length; y++) for (int x = 0; x < v[y].length; x++) {
            if (mask[y][x]) n++;
        }
        if (n == 0) return Double.MAX_VALUE;
        final double[] a = new double[n];
        int i = 0;
        for (int y = 0; y < v.length; y++) for (int x = 0; x < v[y].length; x++) {
            if (mask[y][x]) a[i++] = v[y][x];
        }
        Arrays.sort(a);
        return percentileSorted(a, p);
    }

    private static double percentileSorted(double[] a, double p) {
        final double pos = clamp(p, 0, 100) / 100.0 * (a.length - 1);
        final int i = (int)Math.floor(pos);
        if (i >= a.length - 1) return a[a.length - 1];
        return a[i] + (pos - i) * (a[i + 1] - a[i]);
    }

    /** Rank scale on the mask: -1.73 .. 1.73, unit spread. */
    private static double[][] rank(double[][] v, boolean[][] mask) {
        final java.util.List<int[]> cells = new java.util.ArrayList<>();
        for (int y = 0; y < v.length; y++) for (int x = 0; x < v[y].length; x++) {
            if (mask[y][x]) cells.add(new int[] { y, x });
        }
        cells.sort((a, b) -> Double.compare(v[a[0]][a[1]], v[b[0]][b[1]]));
        final double[][] r = new double[v.length][v[0].length];
        final int n = cells.size();
        for (int i = 0; i < n; i++) {
            final int[] c = cells.get(i);
            r[c[0]][c[1]] = ((double)i / Math.max(1, n - 1) - 0.5) * 3.46;
        }
        return r;
    }

    private static double[][] zScore(double[][] v, boolean[][] mask) {
        double sum = 0, sq = 0;
        int n = 0;
        for (int y = 0; y < v.length; y++) for (int x = 0; x < v[y].length; x++) {
            if (!mask[y][x]) continue;
            sum += v[y][x]; sq += v[y][x] * v[y][x]; n++;
        }
        final double mean = (n == 0) ? 0 : sum / n;
        final double sd = (n == 0) ? 1
            : Math.max(1e-6, Math.sqrt(Math.max(0, sq / n - mean * mean)));
        final double[][] r = new double[v.length][v[0].length];
        for (int y = 0; y < v.length; y++) for (int x = 0; x < v[y].length; x++) {
            r[y][x] = (v[y][x] - mean) / sd;
        }
        return r;
    }

    /** Separable gaussian blur, sigma along the rows (y) and columns (x). */
    private static double[][] gaussian(double[][] a, double sigmaY, double sigmaX) {
        return blur(blur(a, sigmaX, false), sigmaY, true);
    }

    private static double[][] blur(double[][] a, double sigma, boolean alongY) {
        final int H = a.length, W = a[0].length;
        if (sigma <= 0) return a;
        final int r = (int)Math.ceil(4 * sigma);
        final double[] k = new double[2 * r + 1];
        double sum = 0;
        for (int i = -r; i <= r; i++) {
            k[i + r] = Math.exp(-0.5 * i * i / (sigma * sigma));
            sum += k[i + r];
        }
        for (int i = 0; i < k.length; i++) k[i] /= sum;
        final double[][] out = new double[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double v = 0;
            for (int i = -r; i <= r; i++) {
                if (alongY) v += k[i + r] * a[reflect(y + i, H)][x];
                else v += k[i + r] * a[y][reflect(x + i, W)];
            }
            out[y][x] = v;
        }
        return out;
    }

    private static int reflect(int i, int n) {
        while (i < 0 || i >= n) {
            if (i < 0) i = -i - 1;
            if (i >= n) i = 2 * n - i - 1;
        }
        return i;
    }

    // -- Noise --

    private static double hash(long seed, int ix, int iy) {
        long h = seed ^ (ix * 0x9E3779B97F4A7C15L) ^ (iy * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double valueNoise(long seed, double gx, double gy) {
        final int x0 = (int)Math.floor(gx), y0 = (int)Math.floor(gy);
        final double fx = gx - x0, fy = gy - y0;
        final double ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
        final double a = hash(seed, x0, y0) * (1 - ux) + hash(seed, x0 + 1, y0) * ux;
        final double b = hash(seed, x0, y0 + 1) * (1 - ux) + hash(seed, x0 + 1, y0 + 1) * ux;
        return a * (1 - uy) + b * uy;
    }

    /** Fractal value noise in 0..1. */
    private double[][] fbm(double[][] px, double[][] py, double base, int octaves) {
        final int H = px.length, W = px[0].length;
        final double[][] r = new double[H][W];
        double amp = 1, norm = 0, f = base;
        for (int o = 0; o < octaves; o++) {
            final long seed = rng.nextLong();
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                r[y][x] += amp * valueNoise(seed, px[y][x] * f, py[y][x] * f);
            }
            norm += amp; amp *= 0.5; f *= 2;
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) r[y][x] /= norm;
        return r;
    }

    /** Ridged noise in 0..1: high along thin crests. */
    private double[][] ridged(double[][] px, double[][] py, double base, int octaves) {
        final int H = px.length, W = px[0].length;
        final double[][] r = new double[H][W];
        double amp = 1, norm = 0, f = base;
        for (int o = 0; o < octaves; o++) {
            final long seed = rng.nextLong();
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                final double v = 1.0 - Math.abs(2.0 * valueNoise(seed, px[y][x] * f, py[y][x] * f) - 1.0);
                r[y][x] += amp * v * v;
            }
            norm += amp; amp *= 0.5; f *= 2;
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) r[y][x] /= norm;
        return r;
    }

    // -- Small utilities --

    private static double interpolate(double[] xs, double[] ys, double at) {
        if (at <= xs[0]) return ys[0];
        for (int i = 1; i < xs.length; i++) {
            if (at <= xs[i]) {
                return ys[i - 1] + (at - xs[i - 1]) * (ys[i] - ys[i - 1]) / (xs[i] - xs[i - 1]);
            }
        }
        return ys[ys.length - 1];
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
