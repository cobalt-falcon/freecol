package net.sf.freecol.client.gui.images;

import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

/** Shared crisp water and narrow earthy banks, composed only on cache misses. */
final class RiverSurfaceImageCreator {
    private RiverSurfaceImageCreator() {}
    private static final long PIXEL_LIMIT = 4L * 1024 * 1024;
    private static final LinkedHashMap<BufferedImage, int[]> PIXELS = new LinkedHashMap<>(16, .75f, true);
    private static long pixelBytes, resourceVersion = Long.MIN_VALUE;

    /** Source images are immutable; output composition always owns its writable copy. */
    private static synchronized int[] pixels(BufferedImage image) {
        long version = ResourceManager.getResourceVersion();
        if (resourceVersion != version) {
            PIXELS.clear();
            pixelBytes = 0;
            resourceVersion = version;
        }
        int[] data = PIXELS.get(image);
        if (data != null) return data;
        data = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        long bytes = data.length * 4L;
        if (bytes <= PIXEL_LIMIT) {
            PIXELS.put(image, data);
            pixelBytes += bytes;
            var entries = PIXELS.values().iterator();
            while (pixelBytes > PIXEL_LIMIT && entries.hasNext()) {
                pixelBytes -= entries.next().length * 4L;
                entries.remove();
            }
        }
        return data;
    }

    private static float smooth(float low, float high, float value) {
        float t = Math.max(0f, Math.min(1f, (value - low) / (high - low)));
        return t * t * (3f - 2f * t);
    }

    static BufferedImage compose(BufferedImage bankImage, BufferedImage waterImage,
            BufferedImage waterMask, BufferedImage bankMask, BufferedImage footprint) {
        int w = waterImage.getWidth(), h = waterImage.getHeight();
        for (BufferedImage image : new BufferedImage[]{bankImage, waterMask, footprint})
            if (image.getWidth() != w || image.getHeight() != h) throw new IllegalArgumentException("River image dimensions differ");
        if (bankMask != null && (bankMask.getWidth() != w || bankMask.getHeight() != h)) throw new IllegalArgumentException("River bank mask dimensions differ");
        int[] bank = pixels(bankImage).clone();
        int[] water = pixels(waterImage);
        int[] mask = pixels(waterMask);
        int[] outer = bankMask == null ? mask : pixels(bankMask);
        int[] clip = pixels(footprint);
        int step = Math.max(1, Math.round(w / 128f));
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = y * w + x;
            float a = (mask[p] >>> 24) / 255f;
            int outerAlpha = outer[p] >>> 24;
            if (bankMask == null) {
                // A fixed one-logical-pixel bank, not a 25% stretch of the tile.
                // Preserve branch positions and widths at every shared port.
                outerAlpha = Math.max(outerAlpha, mask[y * w + Math.max(0, x - step)] >>> 24);
                outerAlpha = Math.max(outerAlpha, mask[y * w + Math.min(w - 1, x + step)] >>> 24);
                outerAlpha = Math.max(outerAlpha, mask[Math.max(0, y - step) * w + x] >>> 24);
                outerAlpha = Math.max(outerAlpha, mask[Math.min(h - 1, y + step) * w + x] >>> 24);
            }
            float bankCoverage = smooth(0.10f, 0.24f, outerAlpha / 255f);
            float waterCoverage = smooth(0.40f, 0.66f, a);
            float opacity = waterCoverage + bankCoverage * (1f - waterCoverage);
            int alpha = Math.round(opacity * (clip[p] >>> 24));
            if (alpha == 0) { bank[p] = 0; continue; }
            float slope = ((mask[y * w + Math.max(0, x - step)] >>> 24)
                - (mask[y * w + Math.min(w - 1, x + step)] >>> 24)
                + (mask[Math.max(0, y - step) * w + x] >>> 24)
                - (mask[Math.min(h - 1, y + step) * w + x] >>> 24)) / 510f;
            float contact = Math.max(0f, 1f - Math.abs(a - .42f) / .16f);
            float shade = .92f + .16f * slope - .18f * contact;
            int color = alpha << 24;
            for (int c = 0; c < 3; c++) {
                int shift = 16 - 8 * c;
                float earth = ((bank[p] >>> shift) & 255) * shade;
                float blue = (water[p] >>> shift) & 255;
                float value = (blue * waterCoverage + earth * bankCoverage * (1f - waterCoverage)) / Math.max(opacity, .00001f);
                color |= Math.max(0, Math.min(255, Math.round(value))) << shift;
            }
            bank[p] = color;
        }
        BufferedImage result = ImageUtils.createBufferedImage(w, h);
        result.setRGB(0, 0, w, h, bank, 0, w);
        return result;
    }
}
