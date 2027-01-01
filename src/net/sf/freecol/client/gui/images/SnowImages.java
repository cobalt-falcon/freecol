/* Copyright (C) 2002-2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Season;
import net.sf.freecol.common.model.Tile;

/**
 * Snow on the ground, trees and hills, made from the season rules.  The
 * patches follow the map and not the tile, so they run on over tile edges,
 * and get thinner toward the edge of the snow.
 */
public final class SnowImages {

    /** The pattern repeats after so many tiles from west to east. */
    private static final int REPEAT = 8;
    /** Pattern units in a tile width; whatever the zoom. */
    private static final int UNITS = 128;
    private static final int DEPTHS = 4;
    private static final long GROUND_LIMIT = 24L << 20;

    private final ImageLibrary lib;
    private final LinkedHashMap<String, BufferedImage> grounds
        = new LinkedHashMap<>(64, .75f, true);
    private long groundBytes = 0;
    private final Map<BufferedImage, BufferedImage[]> sprites = new WeakHashMap<>();
    private int spriteColor = -1;

    public SnowImages(ImageLibrary lib) {
        this.lib = lib;
    }

    /** Forget the images, for another tile size. */
    public synchronized void clear() {
        this.grounds.clear();
        this.groundBytes = 0;
        this.sprites.clear();
    }

    /**
     * Get the snow on the ground of a tile, to draw over its base image.
     *
     * @param tile The {@code Tile}.
     * @return The image, or null if there is no snow.
     */
    public synchronized BufferedImage getGround(Tile tile) {
        final Season season = (tile.isExplored()) ? tile.getSeason() : null;
        if (season == null || season.getSnowLatitude() > 90) return null;
        final float[] more = getMore(tile, season);
        float most = more[0];
        for (float m : more) most = Math.max(most, m);
        if (season.getSnow(tile.getMap().getExactLatitude(tile.getY()),
                           most) <= 0f) return null;
        final Dimension size = this.lib.getTileSize();
        // The ground of a coast reaches into the tiles of the sea.
        final boolean coast = this.lib.isCoastalTile(tile), river = tile.hasRiver();
        if (!tile.isLand() && !coast) return null;
        final String key = season.getId() + size.width + "x" + size.height
            + ((coast || river) ? "@" + tile.getX() + "/" + tile.getType().getId()
                + "/" + tile.getRiverStyle()
                + ((coast) ? "/" + this.lib.getCoastShapeKey(tile) : "") : "." + Math.floorMod(tile.getX(), REPEAT))
            + "," + tile.getY() + java.util.Arrays.toString(more);
        BufferedImage image = this.grounds.get(key);
        if (image == null) {
            image = paintGround(tile, season, more, size,
                (coast) ? this.lib.getCoastSoil(tile) : null,
                (river) ? this.lib.getAnimatedScaledRiverTerrainImage(tile, 0) : null);
            this.grounds.put(key, image);
            this.groundBytes += bytes(image);
            final Iterator<BufferedImage> old = this.grounds.values().iterator();
            while (this.groundBytes > GROUND_LIMIT && this.grounds.size() > 1) {
                this.groundBytes -= bytes(old.next());
                old.remove();
            }
        }
        return image;
    }

    /** Around a tile: itself, then both ways along its two axes, then the corners. */
    private static final Direction[] AROUND = {
        null, Direction.NW, Direction.SE, Direction.NE, Direction.SW,
        Direction.N, Direction.W, Direction.E, Direction.S };

    /** The extra snow of the terrain and the year, on a tile and around it. */
    private static float[] getMore(Tile tile, Season season) {
        final float year = season.getYearSnow(tile.getGame());
        final float[] ret = new float[AROUND.length];
        for (int i = 0; i < ret.length; i++) {
            final Tile t = (i == 0) ? tile : tile.getNeighbourOrNull(AROUND[i]);
            ret[i] = (t == null || !t.isExplored()) ? ret[0]
                : year + season.getTerrainSnow(t.getType());
        }
        return ret;
    }

    /**
     * The extra snow at a point, running evenly from the middle of one
     * tile to that of the next, so that no tile edge shows.
     *
     * @param more The values from {@code getMore}.
     * @param u From -1 (northwest edge) to 1 (southeast edge).
     * @param v From -1 (northeast edge) to 1 (southwest edge).
     * @return The degrees.
     */
    private static float blend(float[] more, float u, float v) {
        final int i = (u < 0) ? 0 : 1, j = (v < 0) ? 0 : 1;
        final float a = Math.min(1f, Math.abs(u)) / 2f,
            b = Math.min(1f, Math.abs(v)) / 2f;
        return (1 - a) * (1 - b) * more[0] + a * (1 - b) * more[1 + i]
            + (1 - a) * b * more[3 + j] + a * b * more[5 + 2 * i + j];
    }

    private static long bytes(BufferedImage image) {
        return 4L * image.getWidth() * image.getHeight();
    }

    private BufferedImage paintGround(Tile tile, Season season, float[] more, Dimension size,
                                      float[] soil, BufferedImage river) {
        final int w = size.width, h = size.height;
        final BufferedImage mask = this.lib.getTerrainMask(null);
        final BufferedImage ret = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final float unit = (float)UNITS / w;
        final float left = (Math.floorMod(tile.getX(), REPEAT)
            + ((tile.getY() & 1) == 0 ? 0f : 0.5f)) * UNITS;
        final float top = tile.getY() * h * unit / 2f;
        final int color = season.getSnowColor();
        final float opacity = season.getSnowOpacity();
        for (int y = 0; y < h; y++) {
            final float row = tile.getY() + (y - h / 2f) / (h / 2f);
            final float latitude = tile.getMap().getExactLatitude(row);
            final float dy = (y + .5f - h / 2f) / (h / 2f);
            for (int x = 0; x < w; x++) {
                final int clip = mask.getRGB(x, y) >>> 24;
                if (clip == 0) continue;
                float open = (soil == null) ? 1f : soil[y * w + x];
                if (river != null) {
                    open *= 1f - (river.getRGB(x, y) >>> 24) / 255f;
                }
                if (open <= 0f) continue;
                final float dx = (x + .5f - w / 2f) / (w / 2f);
                final float depth = season.getSnow(latitude,
                    blend(more, dy + dx, dy - dx));
                if (depth <= 0f) continue;
                final float edge = 1f - 1.3f * depth;
                final float wx = left + x * unit, wy = (top + y * unit) * 2f;
                final float fine = noise(wx, wy, 8);
                final float n = .5f * noise(wx, wy, 64) + .3f * noise(wx, wy, 32)
                    + .2f * noise(wx, wy, 16);
                final float cover = smooth(edge - .05f, edge + .25f, .85f * n + .15f * fine);
                final int alpha = Math.round(clip * open * cover * opacity);
                if (alpha <= 0) continue;
                final float light = .91f + .09f * (.6f * n + .4f * fine);
                ret.setRGB(x, y, alpha << 24 | shade(color >> 16, light) << 16
                    | shade(color >> 8, light) << 8 | shade(color, light));
            }
        }
        return ret;
    }

    /**
     * Get a forest or hill with snow on its lit and upper parts.
     *
     * @param tile The {@code Tile} it stands on.
     * @param image The image, may be null.
     * @return The image to draw, the given one without snow.
     */
    public synchronized BufferedImage getSprite(Tile tile, BufferedImage image) {
        final float snow = (image == null) ? 0f : tile.getSnow();
        if (snow <= 0f) return image;
        final int depth = Math.max(1, Math.round(DEPTHS * snow));
        final int color = tile.getSeason().getSnowColor();
        if (color != this.spriteColor) { // Another season
            this.sprites.clear();
            this.spriteColor = color;
        }
        BufferedImage[] done = this.sprites.computeIfAbsent(image,
            k -> new BufferedImage[DEPTHS + 1]);
        if (done[depth] == null) {
            done[depth] = paintSprite(image, (float)depth / DEPTHS, color);
        }
        return done[depth];
    }

    static BufferedImage paintSprite(BufferedImage image, float depth, int color) {
        final int w = image.getWidth(), h = image.getHeight();
        final int[] in = image.getRGB(0, 0, w, h, null, 0, w);
        final int[] out = new int[in.length];
        final int step = Math.max(1, h / 48);
        for (int p = 0; p < in.length; p++) {
            final int rgb = in[p];
            if (rgb >>> 24 == 0) continue;
            final float light = light(rgb);
            final int below = p + step * w, above = p - step * w;
            float cover = (light - .2f) * 1.5f;
            if (above < 0 || in[above] >>> 24 < 128) cover += .35f;
            if (below < in.length) cover += 1.5f * (light - light(in[below]));
            cover = depth * Math.max(0f, Math.min(.85f, cover));
            out[p] = (rgb & 0xff000000) | mix(rgb >> 16, color >> 16 & 255, cover) << 16
                | mix(rgb >> 8, color >> 8 & 255, cover) << 8 | mix(rgb, color & 255, cover);
        }
        final BufferedImage ret = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        ret.setRGB(0, 0, w, h, out, 0, w);
        return ret;
    }

    private static float light(int rgb) {
        return (.3f * ((rgb >> 16) & 255) + .59f * ((rgb >> 8) & 255)
            + .11f * (rgb & 255)) / 255f;
    }

    private static int shade(int channel, float light) {
        return Math.round((channel & 255) * light);
    }

    private static int mix(int from, int to, float share) {
        return Math.round((from & 255) * (1f - share) + to * share);
    }

    private static float smooth(float low, float high, float value) {
        final float t = Math.max(0f, Math.min(1f, (value - low) / (high - low)));
        return t * t * (3f - 2f * t);
    }

    /** Smooth noise from 0 to 1, repeating after REPEAT tiles in x. */
    private static float noise(float x, float y, int wave) {
        final int ix = (int)Math.floor(x / wave), iy = (int)Math.floor(y / wave);
        final float fx = smooth(0f, 1f, x / wave - ix), fy = smooth(0f, 1f, y / wave - iy);
        final int wrap = REPEAT * UNITS / wave;
        final float a = lattice(Math.floorMod(ix, wrap), iy, wave),
            b = lattice(Math.floorMod(ix + 1, wrap), iy, wave),
            c = lattice(Math.floorMod(ix, wrap), iy + 1, wave),
            d = lattice(Math.floorMod(ix + 1, wrap), iy + 1, wave);
        return (a + (b - a) * fx) * (1f - fy) + (c + (d - c) * fx) * fy;
    }

    private static float lattice(int x, int y, int wave) {
        int n = x * 73856093 ^ y * 19349663 ^ wave * 83492791;
        n ^= n >>> 15; n *= 0x2c1b3c6d; n ^= n >>> 12; n *= 0x297a2d39; n ^= n >>> 15;
        return (n & 0xffff) / 65535f;
    }
}
