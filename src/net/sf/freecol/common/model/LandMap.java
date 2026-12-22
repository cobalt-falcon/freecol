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

package net.sf.freecol.common.model;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Map.Position;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.option.OptionGroup;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * A class to encapsulate a binary land map.
 */
public class LandMap {

    private static final Logger logger = Logger.getLogger(LandMap.class.getName());

    /** The map width. */
    private final int width;

    /** The map height. */
    private final int height;

    /** A cached random integer source. */
    private final RandomIntCache cache;

    /** The land map.  True means land. */
    private boolean[][] map;

    /** Number of land tiles on the map. */
    private int numberOfLandTiles;


    /**
     * Create a new land map with specified dimensions.
     *
     * @param width The map width.
     * @param height The map height.
     * @param cache A pseudo random number source.
     */
    public LandMap(int width, int height, RandomIntCache cache) {
        this.width = width;
        this.height = height;
        this.cache = cache;
        this.map = new boolean[this.width][this.height];
        this.numberOfLandTiles = 0;
    }

    /**
     * Create a land map by importing it from a given map.
     *
     * @param map The {@code Map} to get the land map from.
     * @param cache A pseudo random number source.
     */
    public LandMap(Map map, RandomIntCache cache) {
        this(map.getWidth(), map.getHeight(), cache);

        for (int y = 0; y < this.height; y++) {
            for (int x = 0; x < this.width; x++) {
                this.map[x][y] = (map.isValid(x, y))
                    ? map.getTile(x, y).isLand()
                    : false;
                if (this.map[x][y]) this.numberOfLandTiles++;
            }
        }
    }

    /**
     * Create a land map from a given land mask.
     *
     * @param land The land mask, indexed [y][x].
     * @param cache A pseudo random number source.
     */
    public LandMap(boolean[][] land, RandomIntCache cache) {
        this(land[0].length, land.length, cache);
        for (int y = 0; y < this.height; y++) {
            for (int x = 0; x < this.width; x++) {
                this.map[x][y] = land[y][x];
                if (land[y][x]) this.numberOfLandTiles++;
            }
        }
    }

    /**
     * Get the width of the land map.
     *
     * @return The map width.
     */
    public final int getWidth() {
        return this.width;
    }

    /**
     * Get the height of the land map.
     *
     * @return The map height.
     */
    public final int getHeight() {
        return this.height;
    }

    /**
     * Is an xy coordinate valid on this map?
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return True if there coordinate is valid.
     */
    public boolean isValid(int x, int y) {
        return x >= 0  && y >= 0 && x < getWidth() && y < getHeight();
    }

    /**
     * Is there land on this map at a given xy coordinate?
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return True if there is land present.
     */
    public boolean isLand(int x, int y) {
        return (isValid(x, y)) ? this.map[x][y] : false;
    }

    /**
     * Is there any land in this land map?
     *
     * @return True if any land is present.
     */
    public boolean hasLand() {
        for (int y = 0; y < this.height; y++) {
            for (int x = 0; x < this.width; x++) {
                if (this.map[x][y]) return true;
            }
        }
        return false;
    }
}
