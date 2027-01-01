package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import java.util.Iterator;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

/** A continuous shoreline shared by both land and water tiles, composed on cache misses. */
public final class CoastalTerrainImageCreator {
    // The map's diamond is a square in (u,v). Adjacent tiles share its boundaries.
    private static final Direction[] GRID = {Direction.N, Direction.NE, Direction.E,
        Direction.NW, null, Direction.SE, Direction.W, Direction.SW, Direction.S};
    private final ImageLibrary lib;
    private final ImageCache cache;
    private final WeakHashMap<Tile, State> states = new WeakHashMap<>();
    private long resourceVersion = -1;
    // getRGB on decoded PNG rasters is expensive. Adjacent coast tiles share
    // these immutable source images; unpack each once instead of once per tile.
    private final LinkedHashMap<BufferedImage, int[]> pixelSources = new LinkedHashMap<>(16, .75f, true);
    private long pixelSourceBytes;
    private static final long PIXEL_SOURCE_LIMIT = 4L * 1024 * 1024;
    // Logical rock positions depend only on shoreline geometry, never water frame,
    // terrain colors, zoom or resource pixels. Reuse the expensive trigonometry.
    private static final LinkedHashMap<Integer, int[]> ROCK_POSITIONS = new LinkedHashMap<>(32, .75f, true);
    private static final int ROCK_POSITION_LIMIT = 256;

    private synchronized int[] pixels(BufferedImage image) {
        int[] data = pixelSources.get(image);
        if (data != null) return data;
        data = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        long bytes = data.length * 4L;
        if (bytes <= PIXEL_SOURCE_LIMIT) {
            pixelSources.put(image, data);
            pixelSourceBytes += bytes;
            Iterator<int[]> entries = pixelSources.values().iterator();
            while (pixelSourceBytes > PIXEL_SOURCE_LIMIT && entries.hasNext()) {
                pixelSourceBytes -= entries.next().length * 4L;
                entries.remove();
            }
        }
        return data;
    }

    private static final class State {
        final TileType[] ground = new TileType[9];
        final boolean[] land = new boolean[9];
        long fingerprint;
        boolean coastal;
        String key;
    }

    public CoastalTerrainImageCreator(ImageLibrary lib, ImageCache cache) {
        this.lib = lib;
        this.cache = cache;
    }

    private Tile neighbour(Tile tile, int i) {
        Tile n = GRID[i] == null ? tile : tile.getNeighbourOrNull(GRID[i]);
        // Unknown surroundings must not reveal a hidden coast.
        return n == null || !n.isExplored() || n.getType() == null ? tile : n;
    }

    private synchronized State state(Tile tile) {
        if (resourceVersion != ResourceManager.getResourceVersion()) {
            states.clear();
            pixelSources.clear();
            pixelSourceBytes = 0;
            resourceVersion = ResourceManager.getResourceVersion();
        }
        long fingerprint = 0xcbf29ce484222325L;
        for (int i = 0; i < 9; i++) {
            TileType type = neighbour(tile, i).getType();
            fingerprint = (fingerprint ^ (type == null ? 0 : type.getIndex() + 1)) * 0x100000001b3L;
        }
        State s = states.get(tile);
        if (s != null && s.fingerprint == fingerprint) return s;
        s = new State();
        s.fingerprint = fingerprint;
        boolean land = false, water = false;
        for (int i = 0; i < 9; i++) {
            Tile n = neighbour(tile, i);
            s.ground[i] = n.getType();
            s.land[i] = n.isLand();
            land |= s.land[i];
            water |= !s.land[i];
        }
        s.coastal = land && water;
        StringBuilder key = new StringBuilder("coast.continuous.");
        if (s.coastal) for (int i = 0; i < 9; i++) {
            if (s.land[i]) key.append(ImageCache.getImageResource(ImageLibrary.getTerrainImageKey(s.ground[i])).getCachingKey());
            else key.append('~');
            key.append('|');
        }
        s.key = key.toString();
        states.put(tile, s);
        return s;
    }

    public boolean isCoastal(Tile tile) {
        return tile != null && tile.getType() != null && tile.isExplored() && state(tile).coastal;
    }

    /** Identifies the shape of the coast on a tile. */
    public String getShapeKey(Tile tile) {
        return Long.toHexString(state(tile).fingerprint);
    }

    /**
     * How much of each pixel of a coastal tile is ground, inland of the
     * beach: the soil of {@link #compose}, for what lies on the ground.
     */
    public float[] getSoil(Tile tile) {
        final State s = state(tile);
        final Dimension size = lib.getTileSize();
        final int w = size.width, h = size.height;
        final int phaseU = Math.floorMod(tile.getX() + (tile.getY() + 1) / 2, 4);
        final int phaseV = Math.floorMod(-tile.getX() + tile.getY() / 2, 4);
        final float[] soil = new float[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            final float u = (x + .5f) / w + (y + .5f) / h - .5f;
            final float v = -(x + .5f) / w + (y + .5f) / h + .5f;
            soil[y * w + x] = smooth(0.50f, 0.65f,
                density(s.land, u, v) + warp(phaseU + u, phaseV + v));
        }
        return soil;
    }

    public BufferedImage getImage(Tile tile, long ticks) {
        if (tile == null || tile.getType() == null || !tile.isExplored()) return null;
        final State s = state(tile);
        if (!s.coastal) return null;
        TileType waterType = s.land[4] ? null : s.ground[4];
        if (waterType == null) for (int i = 0; i < 9; i++) if (!s.land[i]) { waterType = s.ground[i]; break; }
        final ImageResource water = ImageCache.getImageResource(ImageLibrary.getTerrainImageKey(waterType));
        int seed = ImageLibrary.variationSeedUsing(tile.getX(), tile.getY());
        seed ^= seed >>> 16; seed *= 0x7feb352d; seed ^= seed >>> 15;
        final int choice = Math.floorMod(seed, 16);
        final int rocks = choice < 4 ? choice % 2 + 1 : 0;
        final int phaseU = Math.floorMod(tile.getX() + (tile.getY() + 1) / 2, 4);
        final int phaseV = Math.floorMod(-tile.getX() + tile.getY() / 2, 4);
        return cache.getCachedImageOrGenerate(s.key + water.getCachingKey() + ".p" + phaseU + phaseV + ".r" + rocks,
            lib.getTileSize(), false, water.getVariationNumberForTick(ticks), () -> compose(s, water, ticks, rocks, phaseU, phaseV));
    }

    private static float smooth(float low, float high, float value) {
        float t = Math.max(0f, Math.min(1f, (value - low) / (high - low)));
        return t * t * (3f - 2f * t);
    }

    private static float kernel(float distance) {
        if (Math.abs(distance) >= 1.25f) return 0f;
        return (float)(0.5 + 0.5 * Math.cos(Math.PI * distance / 1.25));
    }

    private static float[][] axis(int width) {
        float[][] weights = new float[3][width * 2];
        for (int i = 0; i < weights[0].length; i++) for (int j = 0; j < 3; j++)
            weights[j][i] = kernel((i + 1.5f) / width - j);
        return weights;
    }

    /** Exposed to the package's checks through reflection; continuous across tile edges. */
    private static float density(boolean[] land, float u, float v) {
        float all = 0, ground = 0;
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
            float w = kernel(u - col + 0.5f) * kernel(v - row + 0.5f);
            all += w;
            if (land[row * 3 + col]) ground += w;
        }
        return ground / Math.max(0.00001f, all);
    }

    private static float[][] waves(int width, int phase) {
        float[][] a = new float[4][width * 2];
        for (int i = 0; i < width * 2; i++) {
            double angle = Math.PI * .5 * (phase + (i + 1.5) / width - .5);
            a[0][i] = (float)Math.sin(angle); a[1][i] = (float)Math.cos(angle);
            a[2][i] = (float)Math.sin(angle * 2); a[3][i] = (float)Math.cos(angle * 2);
        }
        return a;
    }

    private static float warp(float u, float v) {
        return (float)(.035 * Math.sin(Math.PI * .5 * (u + v))
            + .025 * Math.sin(Math.PI * .5 * (u - 2 * v))
            + .015 * Math.sin(Math.PI * .5 * (2 * u + v)));
    }

    private BufferedImage compose(State s, ImageResource water, long ticks, int rocks, int phaseU, int phaseV) {
        Dimension size = lib.getTileSize(); int w = size.width, h = size.height;
        BufferedImage seaImage = cache.getCachedImage(water, size, false, water.getVariationNumberForTick(ticks));
        int[] sea = pixels(seaImage).clone();
        int[] sand = pixels(cache.getCachedImage(ImageLibrary.getBeachCenterImageResource(), size, false, 0));
        int[] clip = pixels(lib.getTerrainMask(null));
        ImageResource foamResource = ResourceManager.getImageResource("image.tile.model.tile.beach.foam", false);
        int[] foam = foamResource == null ? null : pixels(cache.getCachedImage(foamResource, size, false, 0));
        int[][] ground = new int[9][];
        ImageResource[] loaded = new ImageResource[9];
        int[] firstGround = null;
        boolean uniformGround = true;
        for (int i = 0; i < 9; i++) if (s.land[i]) {
            ImageResource r = ImageCache.getImageResource(ImageLibrary.getTerrainImageKey(s.ground[i]));
            loaded[i] = r;
            for (int j = 0; j < i; j++) if (loaded[j] == r) { ground[i] = ground[j]; break; }
            if (ground[i] == null) ground[i] = pixels(cache.getCachedImage(r, size, false, 0));
            if (firstGround == null) firstGround = ground[i];
            else uniformGround &= firstGround == ground[i];
        }
        float[][] weights = axis(w);
        float[][] wu = waves(w, phaseU), wv = waves(w, phaseV);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = y * w + x, alpha = clip[p] >>> 24;
            if (alpha == 0) { sea[p] = 0; continue; }
            int iu = x + 2 * y, iv = -x + 2 * y + w - 1;
            float total = 0, land = 0, red = 0, green = 0, blue = 0;
            for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
                float a = weights[col][iu] * weights[row][iv]; total += a;
                int n = row * 3 + col;
                if (ground[n] == null || a == 0) continue;
                land += a;
                if (!uniformGround) {
                    int rgb = ground[n][p];
                    red += ((rgb >>> 16) & 255) * a;
                    green += ((rgb >>> 8) & 255) * a;
                    blue += (rgb & 255) * a;
                }
            }
            if (uniformGround && firstGround != null) {
                int rgb = firstGround[p];
                red = ((rgb >>> 16) & 255) * land;
                green = ((rgb >>> 8) & 255) * land;
                blue = (rgb & 255) * land;
            }
            float d = land / Math.max(total, 0.00001f)
                + .035f * (wu[0][iu] * wv[1][iv] + wu[1][iu] * wv[0][iv])
                + .025f * (wu[0][iu] * wv[3][iv] - wu[1][iu] * wv[2][iv])
                + .015f * (wu[2][iu] * wv[1][iv] + wu[3][iu] * wv[0][iv]);
            float soil = smooth(0.54f, 0.65f, d);
            float dry = smooth(0.405f, 0.47f, d);
            float wet = 1f - smooth(0.44f, 0.53f, d);
            float band = Math.max(0f, 1f - Math.abs(d - 0.407f) / 0.039f);
            float painted = foam == null ? 0f : (foam[p] >>> 24) / 255f;
            float surf = painted > 0.018f ? band * (0.68f + painted * 0.25f) : 0f;
            float wash = Math.max(0f, 1f - Math.abs(d - 0.370f) / 0.014f) * painted * 0.35f;
            surf = Math.max(surf, wash);
            int color = alpha << 24;
            for (int c = 0; c < 3; c++) {
                int shift = 16 - c * 8;
                float sandColor = ((sand[p] >>> shift) & 255) * (1f - wet * (c == 0 ? 0.22f : c == 1 ? 0.14f : 0.035f));
                float groundColor = (c == 0 ? red : c == 1 ? green : blue) / Math.max(land, 0.00001f);
                float landColor = sandColor * (1f - soil) + groundColor * soil;
                float base = ((sea[p] >>> shift) & 255) * (1f - dry) + landColor * dry;
                int light = foam == null ? 0 : ((foam[p] >>> shift) & 255);
                int value = Math.max(0, Math.min(255, Math.round(base * (1f - surf) + light * surf)));
                color |= value << shift;
            }
            sea[p] = color;
        }
        BufferedImage result = ImageUtils.createBufferedImage(w, h);
        result.setRGB(0, 0, w, h, sea, 0, w);
        if (rocks != 0) addRocks(result, s.land, rocks, phaseU, phaseV);
        return result;
    }

    private void addRocks(BufferedImage image, boolean[] land, int choice, int phaseU, int phaseV) {
        ImageResource resource = ResourceManager.getImageResource("image.tile.model.tile.beach.rocks", false);
        if (resource == null) return;
        int[] positions = rockPositions(land, choice, phaseU, phaseV);
        if (positions.length == 0) return;
        Graphics2D g = image.createGraphics();
        for (int group = 0; group < positions.length / 2; group++) {
            int logicalWidth = group == 0 ? (choice == 1 ? 14 : 17) : (choice == 1 ? 7 : 10);
            int w = Math.max(3, Math.round(image.getWidth() * logicalWidth / 128f)), h = Math.max(2, Math.round(w * .75f));
            BufferedImage rock = cache.getCachedImage(resource, new Dimension(w, h), false, (choice - 1 + group) % resource.getNumberOfVariations());
            g.drawImage(rock, Math.round(positions[group * 2] * image.getWidth() / 128f) - w / 2,
                Math.round(positions[group * 2 + 1] * image.getHeight() / 64f) - h, null);
        }
        g.dispose();
    }

    private static synchronized int[] rockPositions(boolean[] land, int choice, int phaseU, int phaseV) {
        int key = (phaseU << 9) | (phaseV << 11) | (choice << 13);
        for (int i = 0; i < land.length; i++) if (land[i]) key |= 1 << i;
        int[] cached = ROCK_POSITIONS.get(key);
        if (cached != null) return cached;
        int[] candidatesX = new int[8192], candidatesY = new int[8192];
        int count = 0;
        for (int y = 16; y < 61; y++) for (int x = 16; x < 112; x++) {
            int top = 64 - (2 * Math.min(y - 15, 63 - y + 15) + 1);
            int bottom = 64 - (2 * Math.min(y + 1, 62 - y) + 1);
            if (x - 10 < Math.max(top, bottom) || x + 10 >= 128 - Math.max(top, bottom)) continue;
            float u = (x + .5f) / 128 + (y + .5f) / 64 - .5f;
            float v = -(x + .5f) / 128 + (y + .5f) / 64 + .5f;
            float d = density(land, u, v) + warp(phaseU + u, phaseV + v);
            if (d < .365f || d > .425f) continue;
            candidatesX[count] = x; candidatesY[count++] = y;
        }
        int[] positions = new int[4];
        int placed = 0;
        int previousX = -100, previousY = -100;
        for (int group = 0; group < 2 && count != 0; group++) {
            int pickedX = -1, pickedY = -1; float best = -Float.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                int x = candidatesX[i], y = candidatesY[i];
                if (group > 0 && (x - previousX) * (x - previousX) + (y - previousY) * (y - previousY) < 18 * 18) continue;
                float score = (float)Math.sin(x * .79 + y * 1.31 + choice * 37 + group * 19);
                if (score > best) { best = score; pickedX = x; pickedY = y; }
            }
            if (pickedX < 0) break;
            positions[placed++] = pickedX;
            positions[placed++] = pickedY;
            previousX = pickedX; previousY = pickedY;
        }
        positions = java.util.Arrays.copyOf(positions, placed);
        if (ROCK_POSITIONS.size() >= ROCK_POSITION_LIMIT) ROCK_POSITIONS.remove(ROCK_POSITIONS.keySet().iterator().next());
        ROCK_POSITIONS.put(key, positions);
        return positions;
    }
}
