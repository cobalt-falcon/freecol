package net.sf.freecol.client.gui.images;

import java.awt.AlphaComposite;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Iterator;
import java.util.LinkedHashMap;

import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.util.ImageUtils;

/** One world-anchored wood surface; only the narrow reveal edge needs sprites. */
public final class UnexploredImageCreator {
    public static final String TEXTURE_KEY = "image.map.unexplored.wood";
    private static final String MASK_KEY = "image.mask.unexplored.edges";
    private static final long FRAGMENT_LIMIT = 8L << 20;
    private final ImageCache cache;
    private ImageCache.Generation generation;
    private BufferedImage texture, atlas, center;
    private final BufferedImage[] edges = new BufferedImage[8];
    private final LinkedHashMap<Long, BufferedImage> fragments = new LinkedHashMap<>(32, .75f, true);
    private long fragmentBytes;
    private int width, height, periodWidth, periodHeight;

    public UnexploredImageCreator(ImageCache cache) { this.cache = cache; }

    private void prepare(Dimension size) {
        if (generation == null || !cache.isCurrent(generation)) {
            generation = cache.captureGeneration();
            texture = ImageCache.getImageResource(TEXTURE_KEY).getImage();
            atlas = ImageCache.getImageResource(MASK_KEY).getImage();
            width = 0;
        }
        if (width == size.width && height == size.height) return;
        width = size.width; height = size.height;
        periodWidth = 12 * width;
        periodHeight = 32 * Math.max(1, height / 2);
        fragments.clear(); fragmentBytes = 0;
        java.util.Arrays.fill(edges, null);
        center = cache.getSizedImage("image.mask", size, false);
    }

    /** Fill a damaged map-buffer region once, before known terrain covers it. */
    public synchronized void paintBackground(Graphics2D g, Rectangle region,
            int originX, int originY, Dimension size) {
        prepare(size);
        paintTexture(g, region, originX, originY);
    }

    private void paintTexture(Graphics2D g, Rectangle region, int originX, int originY) {
        // Use the same sampling for the buffer fill and cached reveal edges.
        // drawImage with a fixed destination is stable when damage is clipped;
        // scaled TexturePaint accumulated rounding differently on partial pans.
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int firstX = originX + Math.floorDiv(region.x - originX, periodWidth) * periodWidth;
        int firstY = originY + Math.floorDiv(region.y - originY, periodHeight) * periodHeight;
        for (int y = firstY; y < region.y + region.height; y += periodHeight) {
            for (int x = firstX; x < region.x + region.width; x += periodWidth) {
                g.drawImage(texture, x, y, x + periodWidth, y + periodHeight,
                        0, 0, texture.getWidth(), texture.getHeight(), null);
            }
        }
    }

    public synchronized BufferedImage getTile(int x, int y, Dimension size) {
        prepare(size);
        return fragment(8, x, y, center);
    }

    public synchronized BufferedImage getBorder(Direction direction, int x, int y, Dimension size) {
        prepare(size);
        // The two old variants had identical alpha: one mask per direction.
        int slot = direction.ordinal();
        if (edges[slot] == null) {
            BufferedImage image = ImageUtils.createBufferedImage(width, height);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int x0 = (slot % 4) * 128, y0 = (slot / 4) * 64;
            g.drawImage(atlas, 0, 0, width, height, x0, y0, x0 + 128, y0 + 64, null);
            g.setComposite(AlphaComposite.DstIn); g.drawImage(center, 0, 0, null); g.dispose();
            edges[slot] = image;
        }
        return fragment(slot, x, y, edges[slot]);
    }

    private BufferedImage fragment(int slot, int x, int y, BufferedImage mask) {
        int phaseX = (int)Math.floorMod((long)x * width + (y & 1) * (width / 2), periodWidth);
        int phaseY = (int)Math.floorMod((long)y * (height / 2), periodHeight);
        long key = ((long)slot * periodHeight + phaseY) * periodWidth + phaseX;
        BufferedImage result = fragments.get(key);
        if (result != null) return result;
        result = ImageUtils.createBufferedImage(width, height);
        Graphics2D g = result.createGraphics();
        paintTexture(g, new Rectangle(0, 0, width, height), -phaseX, -phaseY);
        g.setComposite(AlphaComposite.DstIn); g.drawImage(mask, 0, 0, null); g.dispose();
        long bytes = (long)width * height * 4;
        if (bytes <= FRAGMENT_LIMIT) {
            fragments.put(key, result); fragmentBytes += bytes;
            Iterator<BufferedImage> entries = fragments.values().iterator();
            while (fragmentBytes > FRAGMENT_LIMIT && entries.hasNext()) {
                BufferedImage old = entries.next();
                fragmentBytes -= (long)old.getWidth() * old.getHeight() * 4; entries.remove();
            }
        }
        return result;
    }
}
