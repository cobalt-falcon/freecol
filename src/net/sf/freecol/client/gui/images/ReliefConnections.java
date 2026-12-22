/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL-2.0-or-later. */
package net.sf.freecol.client.gui.images;

import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;

/** Neighbour-aware selection for the connected Colonization relief artwork. */
public final class ReliefConnections {
    private static final String HILLS = "model.tile.hills";
    private static final String MOUNTAINS = "model.tile.mountains";
    private static final Direction[] SIDES = {
        Direction.NE, Direction.SE, Direction.SW, Direction.NW
    };
    private static final String[][][] KEYS = new String[2][16][8];

    static {
        for (int kind = 0; kind < 2; kind++) {
            String base = "image.tileoverlay." + (kind == 0 ? HILLS : MOUNTAINS);
            for (int mask = 1; mask < 16; mask++) {
                for (int phase = 0; phase < 8; phase++) {
                    KEYS[kind][mask][phase] = base + ".connected.m" + mask + ".p" + phase;
                }
            }
        }
    }

    private ReliefConnections() {}

    public static boolean isRelief(TileType type) {
        return type != null && (HILLS.equals(type.getId()) || MOUNTAINS.equals(type.getId()));
    }

    /** Bit order follows the four physical diamond edges: NE, SE, SW, NW. */
    public static int getMask(Tile tile) {
        if (tile == null || !isRelief(tile.getType()) || tile.getMap() == null) return 0;
        int mask = 0;
        for (int bit = 0; bit < SIDES.length; bit++) {
            Tile neighbour = tile.getNeighbourOrNull(SIDES[bit]);
            if (neighbour != null && isRelief(neighbour.getType())) mask |= 1 << bit;
        }
        return mask;
    }

    /** Eight screen-space phases preserve continuity on the staggered map. */
    public static int getPhase(Tile tile) {
        return Math.floorMod(tile.getX(), 2) + 2 * Math.floorMod(tile.getY(), 4);
    }

    /** Null means use the normal isolated art or a mod's original fallback. */
    public static String getImageKey(Tile tile) {
        int mask = getMask(tile);
        if (mask == 0) return null;
        int kind = MOUNTAINS.equals(tile.getType().getId()) ? 1 : 0;
        return KEYS[kind][mask][getPhase(tile)];
    }
}
