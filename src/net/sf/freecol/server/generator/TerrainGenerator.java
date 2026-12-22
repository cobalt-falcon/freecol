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

package net.sf.freecol.server.generator;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.LandMap;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Area;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Region.RegionType;
import net.sf.freecol.common.model.Resource;
import net.sf.freecol.common.model.ResourceType;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.option.OptionGroup;
import net.sf.freecol.common.util.LogBuilder;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.RandomChoice;
import static net.sf.freecol.common.util.RandomUtils.*;
import net.sf.freecol.server.model.ServerRegion;


/**
 * Class for making a {@code Map} based upon a land map.
 *
 * FIXME: dynamic lakes, mountains and hills
 */
public class TerrainGenerator {

    private static final Logger logger = Logger.getLogger(TerrainGenerator.class.getName());

    public static final int LAND_REGIONS_SCORE_VALUE = 1000;
    public static final int LAND_REGION_MIN_SCORE = 5;
    public static final int LAND_REGION_MAX_SIZE = 75;

    /** The pseudo random number generator. */
    private final Random random;

    /** A cached random integer source. */
    private final RandomIntCache cache;

    /** The cached land and ocean tile types. */
    private List<TileType> landTileTypes = null;
    private List<TileType> oceanTileTypes = null;

    /** A natural world to build the map from, or null for the classic generators. */
    private NaturalWorld natural = null;


    /**
     * Creates a new {@code TerrainGenerator}.
     * 
     * FIXME: cache or randomizer???
     *
     * @param random A pseudo-random number source.
     * @see #generateMap
     */
    public TerrainGenerator(Random random) {
        this.random = random;
        this.cache = new RandomIntCache(logger, "terrain", random,
                                        1 << 16, 512);
    }


    // Utilities

    // FIXME: this might be useful elsewhere, too
    private int limitToRange(int value, int lower, int upper) {
        return Math.max(lower, Math.min(value, upper));
    }

    /**
     * Gets the approximate number of land tiles.
     *
     * @param game The {@code Game} to generate for.
     * @return The approximate number of land tiles
     */
    private int getApproximateLandCount(Game game) {
        final OptionGroup mapOptions = game.getMapGeneratorOptions();
        return mapOptions.getInteger(MapGeneratorOptions.MAP_WIDTH)
            * mapOptions.getInteger(MapGeneratorOptions.MAP_HEIGHT)
            * mapOptions.getInteger(MapGeneratorOptions.LAND_MASS)
            / 100;
    }

    /**
     * Gets a random land tile type based on the latitude.
     *
     * @param game The {@code Game} to generate for.
     * @param latitude The location of the tile relative to the north/south
     *     poles and equator:
     *     0 is the mid-section of the map (equator)
     *     +/-90 is on the bottom/top of the map (poles).
     * @return A suitable random land tile type.
     */
    private TileType getRandomLandTileType(Game game, int latitude) {
        final Specification spec = game.getSpecification();
        if (landTileTypes == null) {
            // Do not generate elevated and water tiles at this time
            // they are created elsewhere.
            landTileTypes = transform(spec.getTileTypeList(),
                                      t -> !t.isElevation() && !t.isWater());
        }
        return getRandomTileType(game, landTileTypes, latitude);
    }

    /**
     * Gets a random ocean tile type.
     *
     * @param game The {@code Game} to generate for.
     * @param latitude The latitude of the proposed tile.
     * @return A suitable random ocean tile type.
     */
    private TileType getRandomOceanTileType(Game game, int latitude) {
        final Specification spec = game.getSpecification();
        if (oceanTileTypes == null) {
            oceanTileTypes = transform(spec.getTileTypeList(),
                                       t -> t.isWater() && t.isHighSeasConnected()
                                           && !t.isDirectlyHighSeasConnected());
        }
        return getRandomTileType(game, oceanTileTypes, latitude);
    }

    /**
     * Gets a tile type fitted to the regional requirements.
     *
     * FIXME: Can be used for rivers too.
     *
     * @param game The {@code Game} to generate for.
     * @param candidates A list of {@code TileType}s to use for
     *     calculations.
     * @param latitude The tile latitude.
     * @return A suitable {@code TileType}.
     */
    private TileType getRandomTileType(Game game, List<TileType> candidates,
                                       int latitude) {
        final OptionGroup mapOptions = game.getMapGeneratorOptions();
        final Specification spec = game.getSpecification();
        // decode options
        final int forestChance
            = mapOptions.getRange(MapGeneratorOptions.FOREST_NUMBER);
        final int temperaturePreference
            = mapOptions.getRange(MapGeneratorOptions.TEMPERATURE);

        // temperature calculation
        int poleTemperature = -20;
        int equatorTemperature= 40;
        switch (temperaturePreference) {
        case MapGeneratorOptions.TEMPERATURE_COLD:
            poleTemperature = -20;
            equatorTemperature = 25;
            break;
        case MapGeneratorOptions.TEMPERATURE_CHILLY:
            poleTemperature = -20;
            equatorTemperature = 30;
            break;
        case MapGeneratorOptions.TEMPERATURE_TEMPERATE:
            poleTemperature = -10;
            equatorTemperature = 35;
            break;
        case MapGeneratorOptions.TEMPERATURE_WARM:
            poleTemperature = -5;
            equatorTemperature = 40;
            break;
        case MapGeneratorOptions.TEMPERATURE_HOT:
            poleTemperature = 0;
            equatorTemperature = 40;
            break;
        default:
            break;
        }

        int temperatureRange = equatorTemperature-poleTemperature;
        int localeTemperature = poleTemperature + (90 - Math.abs(latitude))
            * temperatureRange/90;
        int temperatureDeviation = 7; // +/- 7 degrees randomization
        localeTemperature += this.cache.nextInt(temperatureDeviation * 2)
            - temperatureDeviation;
        localeTemperature = limitToRange(localeTemperature, -20, 40);

        // humidity calculation
        int localeHumidity = spec.getRange(MapGeneratorOptions.HUMIDITY);
        int humidityDeviation = 20; // +/- 20% randomization
        localeHumidity += this.cache.nextInt(humidityDeviation * 2)
            - humidityDeviation;
        localeHumidity = limitToRange(localeHumidity, 0, 100);

        List<TileType> candidateTileTypes = new ArrayList<>(candidates);

        // Filter the candidates by temperature.
        int i = 0;
        while (i < candidateTileTypes.size()) {
            TileType type = candidateTileTypes.get(i);
            if (!type.withinRange(TileType.RangeType.TEMPERATURE,
                                  localeTemperature)) {
                candidateTileTypes.remove(i);
                continue;
            }
            i++;
        }

        // Need to continue?
        switch (candidateTileTypes.size()) {
        case 0:
            throw new RuntimeException("No TileType for"
                + " temperature==" + localeTemperature);
        case 1:
            return first(candidateTileTypes);
        default:
            break;
        }

        // Filter the candidates by humidity.
        i = 0;
        while (i < candidateTileTypes.size()) {
            TileType type = candidateTileTypes.get(i);
            if (!type.withinRange(TileType.RangeType.HUMIDITY,
                                  localeHumidity)) {
                candidateTileTypes.remove(i);
                continue;
            }
            i++;
        }

        // Need to continue?
        switch (candidateTileTypes.size()) {
        case 0:
            throw new RuntimeException("No TileType for"
                + " humidity==" + localeHumidity);
        case 1:
            return first(candidateTileTypes);
        default:
            break;
        }

        // Filter the candidates by forest presence.
        boolean forested = this.cache.nextInt(100) < forestChance
            && any(candidateTileTypes, TileType::isForested);
        i = 0;
        while (i < candidateTileTypes.size()) {
            TileType type = candidateTileTypes.get(i);
            if (type.isForested() != forested) {
                candidateTileTypes.remove(i);
                continue;
            }
            i++;
        }

        // Done
        switch (i = candidateTileTypes.size()) {
        case 0:
            throw new RuntimeException("No TileType for"
                + " forested==" + forested);
        case 1:
            return first(candidateTileTypes);
        default:
            return candidateTileTypes.get(this.cache.nextInt(i));
        }
    }


    // The natural world

    /**
     * The tile type that fits a natural world tile best.
     *
     * @param game The {@code Game} to generate for.
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @param latitude The latitude of the row.
     * @return The {@code TileType} to use.
     */
    private TileType getNaturalTileType(Game game, int x, int y, int latitude) {
        final Specification spec = game.getSpecification();
        final NaturalWorld nw = this.natural;
        if (landTileTypes == null) {
            landTileTypes = transform(spec.getTileTypeList(),
                                      t -> !t.isElevation() && !t.isWater());
        }
        if (nw.isPolarRow(y)) {
            return bestFit(landTileTypes, -20, 50, Boolean.FALSE);
        }
        if (nw.lake[y][x]) {
            final TileType lake = spec.getTileType("model.tile.lake");
            if (lake != null) return lake;
        }
        if (!nw.land[y][x] || nw.lake[y][x]) {
            return getRandomOceanTileType(game, latitude);
        }
        final double t = nw.temperature[y][x], h = nw.moisture[y][x];
        if (nw.mountain[y][x]) {
            TileType m = bestFit(spec.getMountainsTileTypeList(), t, h, null);
            if (m != null) return m;
        }
        if (nw.hill[y][x]) {
            TileType m = bestFit(spec.getHillsTileTypeList(), t, h, null);
            if (m != null) return m;
        }
        return bestFit(landTileTypes, t, h, nw.forest[y][x]);
    }

    /**
     * Choose the tile type whose temperature and humidity ranges fit
     * best, preferring the forested or unforested variant as asked.
     * A forest outside every forest range (on the ice, say) gives way to
     * a type that does fit.
     *
     * @param types The candidate {@code TileType}s.
     * @param temperature The temperature.
     * @param humidity The humidity.
     * @param forest Forested or not, or null for no preference.
     * @return The best {@code TileType}, or null if there are none.
     */
    private static TileType bestFit(List<TileType> types, double temperature,
                                    double humidity, Boolean forest) {
        TileType best = null, any = null;
        double bestScore = Double.NEGATIVE_INFINITY, anyScore = bestScore;
        for (TileType tt : types) {
            final double s = Math.min(
                tt.rangeFit(TileType.RangeType.TEMPERATURE, temperature),
                tt.rangeFit(TileType.RangeType.HUMIDITY, humidity));
            if (s > anyScore) { anyScore = s; any = tt; }
            if ((forest == null || tt.isForested() == forest) && s > bestScore) {
                bestScore = s; best = tt;
            }
        }
        return (best == null || (bestScore < 0 && anyScore >= 0)) ? any : best;
    }

    /**
     * Mountain regions of the natural world: the ranges (connected
     * mountains with their hills), as the classic generator makes them.
     *
     * @param map The {@code Map} to work on.
     * @param lb A {@code LogBuilder} to log to.
     * @return A list of created {@code ServerRegion}s.
     */
    private List<ServerRegion> createNaturalMountains(Map map, LogBuilder lb) {
        final Game game = map.getGame();
        final List<ServerRegion> result = new ArrayList<>();
        final java.util.Set<Tile> seen = new java.util.HashSet<>();
        for (Tile start : map.getTileList(t -> t.getType().isMountains())) {
            if (seen.contains(start)) continue;
            final List<Tile> range = new ArrayList<>();
            final java.util.ArrayDeque<Tile> todo = new java.util.ArrayDeque<>();
            todo.add(start);
            seen.add(start);
            while (!todo.isEmpty()) {
                final Tile t = todo.poll();
                range.add(t);
                for (Tile n : t.getSurroundingTiles(1)) {
                    if (n.getType().isMountains() && seen.add(n)) todo.add(n);
                }
            }
            if (range.size() < 2) continue;
            final ServerRegion region = new ServerRegion(game, RegionType.MOUNTAIN);
            for (Tile t : range) region.addTile(t);
            for (Tile t : range) {
                for (Tile n : t.getSurroundingTiles(1)) {
                    if (n.getType().isHills() && n.getRegion() == null) region.addTile(n);
                }
            }
            region.setScoreValue(2 * region.getSize());
            result.add(region);
        }
        lb.add("Natural world: ", result.size(), " mountain ranges.\n");
        return result;
    }

    /**
     * Rivers of the natural world: every river tile drains over one of its
     * sides to the tile below it, and receives the rivers above it.  A
     * river grows large where enough water has gathered.  Each river
     * system (all rivers with one mouth) is one region.
     *
     * @param map The {@code Map} to work on.
     * @param lb A {@code LogBuilder} to log to.
     * @return A list of created {@code ServerRegion}s.
     */
    private List<ServerRegion> createNaturalRivers(Map map, LogBuilder lb) {
        final Game game = map.getGame();
        final Specification spec = game.getSpecification();
        final NaturalWorld nw = this.natural;
        final int W = nw.width, H = nw.height;
        final TileImprovementType riverType
            = spec.getTileImprovementType("model.improvement.river");
        final TileType greatRiver = (game.getMapGeneratorOptions()
            .getBoolean(MapGeneratorOptions.ENABLE_GREAT_RIVERS))
            ? spec.getTileType("model.tile.greatRiver") : null;
        final boolean[][] isRiver = new boolean[H][W];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            isRiver[y][x] = nw.river[y][x] && riverType != null
                && riverType.isTileTypeAllowed(map.getTile(x, y).getType());
        }
        final java.util.Map<Integer, ServerRegion> systems = new HashMap<>();
        int tiles = 0, great = 0;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (!isRiver[y][x]) continue;
            final Tile tile = map.getTile(x, y);
            final int d = nw.down[y][x];
            final StringBuilder style = new StringBuilder();
            for (Direction dir : Direction.longSides) {
                final Tile n = tile.getNeighbourOrNull(dir);
                int branch = TileImprovement.NO_RIVER;
                if (n != null) {
                    final int nx = n.getX(), ny = n.getY();
                    if (ny * W + nx == d && (!n.isLand() || isRiver[ny][nx]
                            || nw.lake[ny][nx])) {
                        branch = riverSize(nw, nw.accumulation[y][x]);
                    } else if (isRiver[ny][nx] && nw.down[ny][nx] == y * W + x) {
                        branch = riverSize(nw, nw.accumulation[ny][nx]);
                    }
                }
                style.append(Integer.toString(branch, Character.MAX_RADIX));
            }
            // The system this river belongs to: follow it to its mouth.
            int mouth = y * W + x;
            for (int i = 0, m = mouth; i < W * H && m >= 0
                     && isRiver[m / W][m % W]; i++) {
                mouth = m;
                m = nw.down[m / W][m % W];
            }
            final ServerRegion region = systems.computeIfAbsent(mouth,
                k -> new ServerRegion(game, RegionType.RIVER));
            if (greatRiver != null
                && nw.accumulation[y][x] >= 8 * nw.catchment) {
                tile.changeType(greatRiver);
                great++;
            } else {
                tile.addRiver(riverSize(nw, nw.accumulation[y][x]), style.toString());
            }
            region.addTile(tile);
            tiles++;
        }
        for (ServerRegion region : systems.values()) {
            region.setScoreValue(2 * region.getSize());
        }
        lb.add("Natural world: ", systems.size(), " river systems, ", tiles,
            " river tiles (", great, " great river), catchment ",
            (int)nw.catchment, ".\n");
        return new ArrayList<>(systems.values());
    }

    private static int riverSize(NaturalWorld nw, double accumulation) {
        return (accumulation >= 3 * nw.catchment) ? TileImprovement.LARGE_RIVER
            : TileImprovement.SMALL_RIVER;
    }


    // Create map entities

    /**
     * Creates land map regions in the given Map.
     *
     * First, the arctic/antarctic regions are defined, based on
     * {@code Map.POLAR_HEIGHT}.
     *
     * For the remaining land tiles, one region per contiguous
     * landmass is created.
     *
     * @param map The {@code Map} to work on.
     * @param lb A {@code LogBuilder} to log to.
     * @return A list of created {@code ServerRegion}s.
     */
    private List<ServerRegion> createLandRegions(Map map, LogBuilder lb) {
        // Create "explorable" land regions
        final Game game = map.getGame();
        int continents = 0;
        boolean[][] landmap = new boolean[map.getWidth()][map.getHeight()];
        int[][] continentmap = new int[map.getWidth()][map.getHeight()];
        int landsize = 0;

        // Initialize both maps
        for (int x = 0; x < map.getWidth(); x++) {
            for (int y = 0; y < map.getHeight(); y++) {
                continentmap[x][y] = 0;
                landmap[x][y] = false;
                if (map.isValid(x, y)) {
                    Tile tile = map.getTile(x, y);
                    // Exclude existing regions (arctic/antarctic, mountains,
                    // rivers).
                    landmap[x][y] = tile.isLand()
                        && tile.getRegion() == null;
                    if (tile.isLand()) landsize++;
                }
            }
        }

        // Flood fill, so that we end up with individual landmasses
        // numbered in continentmap[][]
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (landmap[x][y]) { // Found a new region.
                    continents++;
                    boolean[][] continent = Map.floodFillBool(landmap, x, y);

                    for (int yy = 0; yy < map.getHeight(); yy++) {
                        for (int xx = 0; xx < map.getWidth(); xx++) {
                            if (continent[xx][yy]) {
                                continentmap[xx][yy] = continents;
                                landmap[xx][yy] = false;
                            }
                        }
                    }
                }
            }
        }
        lb.add("Number of individual landmasses is ", continents, "\n");

        // Get landmass sizes
        int[] continentsize = new int[continents+1];
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                continentsize[continentmap[x][y]]++;
            }
        }

        // Go through landmasses, split up those too big
        int oldcontinents = continents;
        for (int c = 1; c <= oldcontinents; c++) {
            // c starting at 1, c=0 is all excluded tiles
            if (continentsize[c] > LAND_REGION_MAX_SIZE) {
                boolean[][] splitcontinent
                    = new boolean[map.getWidth()][map.getHeight()];
                int splitX = 0, splitY = 0;

                for (int x = 0; x < map.getWidth(); x++) {
                    for (int y = 0; y < map.getHeight(); y++) {
                        if (continentmap[x][y] == c) {
                            splitcontinent[x][y] = true;
                            splitX = x; splitY = y;
                        } else {
                            splitcontinent[x][y] = false;
                        }
                    }
                }

                while (continentsize[c] > LAND_REGION_MAX_SIZE) {
                    int targetsize = LAND_REGION_MAX_SIZE;
                    if (continentsize[c] < 2*LAND_REGION_MAX_SIZE) {
                        targetsize = continentsize[c]/2;
                    }
                    continents++; //index of the new region in continentmap[][]
                    boolean[][] newregion = Map.floodFillBool(splitcontinent,
                        splitX, splitY, targetsize);
                    for (int x = 0; x < map.getWidth(); x++) {
                        for (int y = 0; y < map.getHeight(); y++) {
                            if (newregion[x][y]) {
                                continentmap[x][y] = continents;
                                splitcontinent[x][y] = false;
                                continentsize[c]--;
                            }
                            if (splitcontinent[x][y]) {
                                splitX = x; splitY = y;
                            }
                        }
                    }
                }
            }
        }
        lb.add("Number of land regions being created: ", continents, "\n");

        // Create ServerRegions for all land regions
        ServerRegion[] landregions = new ServerRegion[continents+1];
        int landIndex = 1;
        for (int c = 1; c <= continents; c++) {
            // c starting at 1, c=0 is all water tiles
            landregions[c] = new ServerRegion(game, RegionType.LAND);
        }

        // Add tiles to ServerRegions
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (continentmap[x][y] > 0) {
                    Tile tile = map.getTile(x, y);
                    landregions[continentmap[x][y]].addTile(tile);
                }
            }
        }

        for (int c = 1; c <= continents; c++) {
            ServerRegion sr = landregions[c];

            // Set exploration points for land regions based on size
            int score = Math.max((int)(((float)sr.getSize() / landsize)
                                       * LAND_REGIONS_SCORE_VALUE),
                                 LAND_REGION_MIN_SCORE);
            sr.setScoreValue(score);
            lb.add("Created land region ", sr.toString(),
                " (size ", sr.getSize(),
                ", score ", sr.getScoreValue(),
                ", parent ", ((sr.getParent() == null) ? "(null)"
                    : sr.getParent().toString()), ")\n");
        }
        return Arrays.asList(Arrays.copyOfRange(landregions, 1, continents+1));
    }

    /**
     * Finds all the lake regions.
     *
     * @param map The {@code Map} to work on.
     * @param lb A {@code LogBuilder} to log to.
     * @return A list of created {@code ServerRegion}s.
     */
    private List<ServerRegion> createLakeRegions(Map map, LogBuilder lb) {
        // Create the water map, and find any tiles that are water but
        // not part of any region (such as the oceans).  These are
        // lake tiles.
        List<Tile> lakes = new ArrayList<>();
        lb.add("Lakes at:");
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                Tile tile;
                if (map.isValid(x, y)
                    && !(tile = map.getTile(x, y)).isLand()
                    && map.getTile(x, y).getRegion() == null) {
                    lakes.add(tile);
                    lb.add(" ", x, ",", y);
                }
            }
        }
        lb.add("\n");
        
        return makeLakes(map, lakes);
    }

    /**
     * Make lake regions from unassigned lake tiles.
     *
     * @param map The {@code Map} to add to.
     * @param lakes A list of lake {@code Tile}s.
     * @return A list of new {@code ServerRegion}s.
     */
    private List<ServerRegion> makeLakes(Map map, List<Tile> lakes) {
        Game game = map.getGame();
        final TileType lakeType = map.getSpecification()
            .getTileType("model.tile.lake");
        List<Tile> todo = new ArrayList<>(lakes.size()/10);
        List<ServerRegion> result = new ArrayList<>(lakes.size()/10);
        int lakeCount = 0;
        while (!lakes.isEmpty()) {
            Tile tile = first(lakes);
            if (tile.getRegion() != null) continue;

            ServerRegion lakeRegion = new ServerRegion(game, RegionType.LAKE);
            // Pretend lakes are discovered with the surrounding terrain?
            todo.clear();
            todo.add(tile);
            while (!todo.isEmpty()) {
                Tile t = todo.remove(0);
                if (lakes.contains(t)) {
                    t.setRegion(lakeRegion);
                    t.setType(lakeType);
                    lakes.remove(t);
                    // It would be better to do:
                    //   todo.addAll(t.getSurroundingTiles(1, 1));
                    // but this routine can be called from Map.readChildren
                    // before game.getMap() works.  When that use goes away,
                    // use the above code.
                    for (Direction d : Direction.allDirections) {
                        Tile t0 = map.getAdjacentTile(t, d);
                        if (t0 != null) todo.add(t0);
                    }
                }
            }
            result.add(lakeRegion);
        }
        return result;
    }

    /**
     * Adds a terrain bonus with a probability determined by the
     * {@code MapGeneratorOptions}.
     *
     * @param t The {@code Tile} to add bonuses to.
     * @param generateBonus Generate the bonus or not.
     */
    /** Rich regions: a factor per tile, 1 on average over the land. */
    private double[][] richness = null;

    /** Rich regions on (tooling may switch them off to compare). */
    public static boolean richRegions = true;

    /** Land tiles per rich region. */
    public static final int LAND_PER_RICH_REGION = 220;
    /** Spread of a rich region, in tiles. */
    public static final double RICH_SIGMA = 2.6;
    /** Extra chance at the heart of a rich region, over the base. */
    public static final double RICH_PEAK = 3.0;
    /** Chance everywhere, before normalising. */
    public static final double RICH_BASE = 0.55;
    /** Never more than this chance for a resource, in percent. */
    public static final int RICH_MAX_PERCENT = 85;

    /**
     * Rich regions (2026-12-14): resources are not spread evenly, but
     * gather in a few regions, so that some parts of the map are worth
     * fighting over.  A region is a land tile with a soft peak around it
     * (gaussian, {@link #RICH_SIGMA} tiles); the factor is normalised to
     * an average of 1 over the land, so the number of resources stays
     * as the bonus option says.
     *
     * @param map The {@code Map}.
     * @return The factor per tile, by x and y.
     */
    private double[][] computeRichness(Map map) {
        final int w = map.getWidth(), h = map.getHeight();
        List<Tile> land = new ArrayList<>();
        map.forEachTile(t -> { if (t.isLand()) land.add(t); });
        double[][] r = new double[w][h];
        if (land.isEmpty()) {
            for (double[] col : r) java.util.Arrays.fill(col, 1.0);
            return r;
        }
        final int n = Math.max(2, land.size() / LAND_PER_RICH_REGION);
        final int spacing = (int)Math.round(RICH_SIGMA * 3);
        List<Tile> centres = new ArrayList<>();
        for (int tries = 0; centres.size() < n && tries < n * 30; tries++) {
            Tile c = land.get(this.random.nextInt(land.size()));
            boolean free = true;
            for (Tile o : centres) {
                if (o.getDistanceTo(c) < spacing) { free = false; break; }
            }
            if (free) centres.add(c);
        }
        // Land and coastal water each keep their own average, so that
        // neither has fewer resources than before in total.
        double sum = 0.0, waterSum = 0.0;
        int waterCount = 0;
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                Tile t = map.getTile(x, y);
                double v = RICH_BASE;
                for (Tile c : centres) {
                    int d = c.getDistanceTo(t);
                    if (d > 4 * RICH_SIGMA) continue;
                    v += RICH_PEAK * Math.exp(-(d * d) / (2 * RICH_SIGMA * RICH_SIGMA));
                }
                r[x][y] = v;
                if (t.isLand()) {
                    sum += v;
                } else if (t.getSurroundingTiles(1, 1).stream()
                           .anyMatch(Tile::isLand)) { // Coastal water
                    waterSum += v;
                    waterCount++;
                }
            }
        }
        final double mean = sum / land.size();
        final double waterMean = (waterCount == 0) ? mean : waterSum / waterCount;
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                r[x][y] /= (map.getTile(x, y).isLand()) ? mean : waterMean;
            }
        }
        logger.info("Rich regions: " + centres.size() + " at " + centres);
        return r;
    }

    /**
     * The chance of a resource on a tile, in percent: the bonus option
     * times the richness of the place.
     */
    private int bonusChance(Tile t, int bonusNumber) {
        double f = (this.richness == null) ? 1.0
            : this.richness[t.getX()][t.getY()];
        return Math.min(RICH_MAX_PERCENT, (int)Math.round(bonusNumber * f));
    }

    private void perhapsAddBonus(Tile t, boolean generateBonus) {
        final Game game = t.getGame();
        final OptionGroup mapOptions = game.getMapGeneratorOptions();
        final Specification spec = game.getSpecification();
        TileImprovementType fishBonusLandType
            = spec.getTileImprovementType("model.improvement.fishBonusLand");
        TileImprovementType fishBonusRiverType
            = spec.getTileImprovementType("model.improvement.fishBonusRiver");
        final int bonusNumber
            = mapOptions.getRange(MapGeneratorOptions.BONUS_NUMBER);
        if (t.isLand()) {
            if (generateBonus && this.cache.nextInt(100) < bonusChance(t, bonusNumber)) {
                // Create random Bonus Resource
                t.addResource(createResource(t));
            }
        } else {
            int adjacentLand = 0;
            boolean adjacentRiver = false;
            for (Direction direction : Direction.values()) {
                Tile otherTile = t.getNeighbourOrNull(direction);
                if (otherTile != null && otherTile.isLand()) {
                    adjacentLand++;
                    if (otherTile.hasRiver()) {
                        adjacentRiver = true;
                    }
                }
            }

            // In Col1, ocean tiles with less than 3 land neighbours
            // produce 2 fish, all others produce 4 fish
            if (adjacentLand > 2) {
                t.add(new TileImprovement(game, t, fishBonusLandType, null));
            }

            // In Col1, the ocean tile in front of a river mouth would
            // get an additional +1 bonus
            // FIXME: This probably has some false positives, means
            // river tiles that are NOT a river mouth next to this tile!
            if (adjacentRiver && !t.hasRiver()) {
                t.add(new TileImprovement(game, t, fishBonusRiverType, null));
            }

            if (t.getType().isHighSeasConnected()) {
                // Fish near rich coasts too: the old chance of
                // 1 in (10 - adjacent land), times the richness.
                double f = (this.richness == null) ? 1.0
                    : this.richness[t.getX()][t.getY()];
                if (generateBonus && adjacentLand > 1
                    && this.cache.nextInt(1000)
                        < Math.min(850, (int)(1000 * f / (10 - adjacentLand)))) {
                    t.addResource(createResource(t));
                }
            } else {
                if (generateBonus && this.cache.nextInt(100) < bonusChance(t, bonusNumber)) {
                    // Create random Bonus Resource
                    t.addResource(createResource(t));
                }
            }
        }
    }

    /**
     * Create a random resource on a tile.
     *
     * @param tile The {@code Tile} to create the resource on.
     * @return The created resource, or null if it is not possible.
     */
    private Resource createResource(Tile tile) {
        if (tile == null) return null;
        ResourceType resourceType = RandomChoice.getWeightedRandom(null, null,
            tile.getType().getResourceTypes(), this.random);
        if (resourceType == null) return null;
        int minValue = resourceType.getMinValue();
        int maxValue = resourceType.getMaxValue();
        int quantity = (minValue == maxValue) ? maxValue
            : (minValue + this.cache.nextInt(maxValue - minValue + 1));
        return new Resource(tile.getGame(), tile, resourceType, quantity);
    }

    /**
     * Sets the style of the tiles.
     * Only relevant to water tiles for now.
     * Public because it is used in the river generator.
     *
     * @param tile The {@code Tile} to set the style of.
     */
    public static void encodeStyle(Tile tile) {
        EnumMap<Direction, Boolean> connections
            = new EnumMap<>(Direction.class);

        // corners
        for (Direction d : Direction.corners) {
            Tile t = tile.getNeighbourOrNull(d);
            connections.put(d, t != null && t.isLand());
        }
        // edges
        for (Direction d : Direction.longSides) {
            Tile t = tile.getNeighbourOrNull(d);
            if (t != null && t.isLand()) {
                connections.put(d, Boolean.TRUE);
                // ignore adjacent corners
                connections.put(d.getNextDirection(), Boolean.FALSE);
                connections.put(d.getPreviousDirection(), Boolean.FALSE);
            } else {
                connections.put(d, Boolean.FALSE);
            }
        }
        int result = 0;
        int index = 0;
        for (Direction d : Direction.corners) {
            if (connections.get(d)) result += (int)Math.pow(2, index);
            index++;
        }
        for (Direction d : Direction.longSides) {
            if (connections.get(d)) result += (int)Math.pow(2, index);
            index++;
        }
        tile.setStyle(result);
    }

    // Main functionality, create the map.

    /**
     * Make a {@code Map} from a natural world.
     *
     * @param game The {@code Game} to generate a map for.
     * @param natural The {@code NaturalWorld} to build the map from.
     * @param landMap The matching {@code LandMap}.
     * @param lb A {@code LogBuilder} to log to.
     * @return The new {@code Map}.
     */
    public Map generateNaturalMap(Game game, NaturalWorld natural, LandMap landMap,
                           LogBuilder lb) {
        this.natural = natural;
        try {
            return generateMap(game, (Map)null, landMap, lb);
        } finally {
            this.natural = null;
        }
    }

    /**
     * Make a {@code Map}.
     *
     * @param game The {@code Game} to generate a map for.
     * @param importMap An optional {@code Map} to import.
     * @param landMap The {@code LandMap} to use as a template.
     * @param lb A {@code LogBuilder} to log to.
     * @return The new {@code Map}.
     */
    public Map generateMap(Game game, Map importMap, LandMap landMap,
                           LogBuilder lb) {
        final OptionGroup mapOptions = game.getMapGeneratorOptions();
        final int width = landMap.getWidth();
        final int height = landMap.getHeight();
        final boolean importBonuses = (importMap != null)
            && mapOptions.getBoolean(MapGeneratorOptions.IMPORT_BONUSES);
        final boolean importRumours = (importMap != null)
            && mapOptions.getBoolean(MapGeneratorOptions.IMPORT_RUMOURS);
        // A loaded map always brings its terrain.
        final boolean importTerrain = importMap != null;

        Map map = new Map(game, width, height);
        game.changeMap(map);
        
        int minimumLatitude = importTerrain ? importMap.getMinimumLatitude()
            : mapOptions.getInteger(MapGeneratorOptions.MINIMUM_LATITUDE);
        int maximumLatitude = importTerrain ? importMap.getMaximumLatitude()
            : mapOptions.getInteger(MapGeneratorOptions.MAXIMUM_LATITUDE);
        // make sure the values are in range
        minimumLatitude = limitToRange(minimumLatitude, -90, 90);
        maximumLatitude = limitToRange(maximumLatitude, -90, 90);
        map.setMinimumLatitude(Math.min(minimumLatitude, maximumLatitude));
        map.setMaximumLatitude(Math.max(minimumLatitude, maximumLatitude));

        java.util.Map<String, ServerRegion> regionMap = new HashMap<>();
        if (importTerrain) { // Import the regions
            boolean importNames = mapOptions.getBoolean(MapGeneratorOptions.IMPORT_REGION_NAMES);
            lb.add("Imported regions: ");
            for (Region r : importMap.getRegions()) {
                ServerRegion region = new ServerRegion(game, r);
                if (!importNames) region.setName(null);
                map.addRegion(region);
                regionMap.put(r.getId(), region);
                lb.add(" ", region.toString());
            }
            for (Region r : importMap.getRegions()) {
                ServerRegion region = regionMap.get(r.getId());
                Region x = r.getParent();
                if (x != null) x = regionMap.get(x.getId());
                region.setParent(x);
                for (Region c : r.getChildren()) {
                    x = regionMap.get(c.getId());
                    if (x != null) region.addChild(x);
                }
            }
            lb.add("\n");
        }

        final Map.Layer layer = (importRumours) ? Map.Layer.RUMOURS
            : (importBonuses) ? Map.Layer.RESOURCES
            : Map.Layer.RIVERS;
        List<Tile> fixRegions = new ArrayList<>();
        map.populateTiles((x, y) -> {
                Tile t, otherTile = null;
                if (importTerrain
                    && importMap.isValid(x, y)
                    && (otherTile = importMap.getTile(x, y)) != null
                    && otherTile.isLand() == landMap.isLand(x, y)) {
                    t = map.importTile(otherTile, x, y, layer);
                    // The rumours layer also includes resources. Honour both choices.
                    if (importRumours && !importBonuses) t.removeResource();
                    Region r = otherTile.getRegion();
                    if (r == null) {
                        fixRegions.add(t);
                    } else {
                        ServerRegion ours = regionMap.get(r.getId());
                        if (ours == null) {
                            lb.add("Could not set tile region ", r.getId(),
                                " for tile: ", t, "\n");
                            fixRegions.add(t);
                        } else {
                            ours.addTile(t);
                        }
                    }
                } else if (this.natural != null) {
                    t = new Tile(game, getNaturalTileType(game, x, y,
                            map.getLatitude(y)), x, y);
                } else {
                    final int latitude = map.getLatitude(y);
                    TileType tt = (landMap.isLand(x, y))
                        ? getRandomLandTileType(game, latitude)
                        : getRandomOceanTileType(game, latitude);
                    t = new Tile(game, tt, x, y);
                }
                return t;
            });

        // Build the regions.
        List<ServerRegion> fixed = ServerRegion.requireFixedRegions(map, lb);
        List<ServerRegion> newRegions = new ArrayList<>();
        if (importTerrain) {
            if (!fixRegions.isEmpty()) { // Fix the tiles missing regions.
                newRegions.addAll(createLakeRegions(map, lb));
                newRegions.addAll(createLandRegions(map, lb));
            }
        } else {
            map.resetHighSeas(
                mapOptions.getInteger(MapGeneratorOptions.DISTANCE_TO_HIGH_SEA),
                mapOptions.getInteger(MapGeneratorOptions.MAXIMUM_DISTANCE_TO_EDGE));
            if (landMap.hasLand() && this.natural != null) {
                newRegions.addAll(createNaturalMountains(map, lb));
                newRegions.addAll(createNaturalRivers(map, lb));
                newRegions.addAll(createLakeRegions(map, lb));
                newRegions.addAll(createLandRegions(map, lb));
            } else if (landMap.hasLand()) {
                newRegions.addAll(createLakeRegions(map, lb));
                newRegions.addAll(createLandRegions(map, lb));
            }
        }
        lb.shrink("\n");

        // Connect all new regions to their geographic parent and add to
        // the map.
        List<ServerRegion> geographic
            = transform(fixed, ServerRegion::isGeographic);
        for (ServerRegion sr : newRegions) {
            ServerRegion gr = find(geographic, g -> g.containsCenter(sr));
            if (gr != null) {
                sr.setParent(gr);
                gr.addChild(sr);
                gr.setSize(gr.getSize() + sr.getSize());
            }
            map.addRegion(sr);
        }

        // Probably only needed on import of old maps.
        map.fixupRegions();
        
        if (importMap != null) {
            boolean importStarts = mapOptions.getBoolean(MapGeneratorOptions.IMPORT_START_POSITIONS);
            for (Area importMapArea : importMap.getGame().getAreas()) {
                if (importStarts || !importMapArea.getId().startsWith(Area.PREFIX_PLAYER_STARTING_POSITION)) {
                    game.addArea(new Area(game, importMapArea));
                }
            }
        }
        game.generateDefaultAreas();

        // Add the bonuses only after the map is completed.
        // Otherwise we risk creating resources on fields where they
        // do not belong (like sugar in large rivers or tobacco on hills).
        // Resources cluster in a few rich regions (2026-12-14).
        this.richness = (richRegions) ? computeRichness(map) : null;
        map.forEachTile(t -> {
                perhapsAddBonus(t, !importBonuses);
                if (!t.isLand()) encodeStyle(t);
            });

        // Final cleanups
        map.resetContiguity();
        map.resetHighSeasCount();
        return map;
    }
}
