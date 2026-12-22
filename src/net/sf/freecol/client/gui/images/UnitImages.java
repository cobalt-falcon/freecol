/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.image.BufferedImage;

import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ColorResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

/** Optional coat masks and fixed civilian colours, kept in the bounded image cache. */
public final class UnitImages {
    private UnitImages() {}

    public static boolean hasCoatMask(String key) {
        return ResourceManager.getImageResource(key + ".coatmask", false) != null;
    }

    public static BufferedImage getScaledImage(String key, Color ownerColour,
            float scale, boolean grayscale, ImageCache cache) {
        ImageResource source = ImageCache.getImageResource(key);
        Dimension size = source.getScaledImageSize(scale);
        if (size == null) return cache.getScaledImage(key, scale, grayscale);
        return getSizedImage(key, ownerColour, size, grayscale, cache);
    }

    /** A fixed cloth resource overrides the owner, also in ownerless type previews. */
    public static BufferedImage getSizedImage(String key, Color ownerColour,
            Dimension size, boolean grayscale, ImageCache cache) {
        ColorResource fixed = ResourceManager.getColorResource(
            "color." + key.substring("image.".length()) + ".coat", false);
        final Color coatColour = fixed == null ? ownerColour : fixed.getColor();
        ImageResource mask = coatColour == null ? null
            : ResourceManager.getImageResource(key + ".coatmask", false);
        if (mask == null) return cache.getSizedImage(key, size, grayscale);
        ImageCache.Generation generation = cache.captureGeneration();
        ImageResource source = ImageCache.getImageResource(key);
        String identity = "unit-coat:" + source.getCachingKey() + "|"
            + mask.getCachingKey() + "|" + coatColour.getRGB() + "|"
            + ResourceManager.getResourceVersion();
        return cache.getCachedImageOrGenerate(identity, size, grayscale, 0, () -> {
            BufferedImage image = cache.getSizedImage(key, size, false);
            BufferedImage coat = cache.getSizedImage(key + ".coatmask", size, false);
            BufferedImage result = colourCoat(image, coat, coatColour);
            return grayscale ? ImageUtils.createGrayscaleImage(result) : result;
        }, generation);
    }

    /** Preserve coverage and all unmasked materials; retain the cloth's light/shadow ramp. */
    public static BufferedImage colourCoat(BufferedImage source,
            BufferedImage mask, Color colour) {
        int width = source.getWidth(), height = source.getHeight();
        if (mask.getWidth() != width || mask.getHeight() != height) {
            throw new IllegalArgumentException("Unit coat mask dimensions differ from sprite");
        }
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        int[] coverage = mask.getRGB(0, 0, width, height, null, 0, width);
        int[] target = {Math.max(24, colour.getRed()), Math.max(24, colour.getGreen()),
                        Math.max(24, colour.getBlue())};
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i], amount = (coverage[i] >>> 16) & 255;
            if (amount == 0 || (pixel >>> 24) == 0) continue;
            int r = (pixel >>> 16) & 255, g = (pixel >>> 8) & 255, b = pixel & 255;
            // Authored blue wool is the material reference, not a reserved marker colour.
            float value = Math.max(r, Math.max(g, b)) / 255f;
            float shade = Math.min(1f, value / .55f);
            float highlight = Math.max(0f, (value - .55f) / .45f);
            int result = pixel & 0xff000000;
            for (int channel = 0; channel < 3; channel++) {
                int shift = 16 - channel * 8;
                int original = (pixel >>> shift) & 255;
                float fabric = target[channel] * shade;
                fabric += (255f - fabric) * highlight;
                int mixed = Math.round((original * (255 - amount)
                    + fabric * amount) / 255f);
                result |= Math.max(0, Math.min(255, mixed)) << shift;
            }
            pixels[i] = result;
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }
}
