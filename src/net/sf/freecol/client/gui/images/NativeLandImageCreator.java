/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.image.BufferedImage;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.resources.ImageCache;

/** Tribe-colored ownership stripes, preserving the white and natural feather artwork. */
public final class NativeLandImageCreator {
    private final ImageCache imageCache;

    public NativeLandImageCreator(ImageCache imageCache) {
        this.imageCache = imageCache;
    }

    public BufferedImage getImage(float scale, Color tribeColor) {
        final ImageCache.Generation token = imageCache.captureGeneration();
        final BufferedImage source = imageCache.getScaledImage(ImageLibrary.TILE_OWNED_BY_INDIANS, scale, false);
        final String key = "native-land##" + Integer.toHexString(tribeColor.getRGB());
        return imageCache.getCachedImageOrGenerate(key,
            new Dimension(source.getWidth(), source.getHeight()), false, 0,
            () -> colorize(source, tribeColor), token);
    }

    private static BufferedImage colorize(BufferedImage source, Color color) {
        final int width = source.getWidth(), height = source.getHeight();
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            final int pixel = pixels[i];
            final int red = (pixel >>> 16) & 255, green = (pixel >>> 8) & 255, blue = pixel & 255;
            // Only the green stripes are the color key. Ivory, shadows and
            // the brown/red feather must keep their original appearance.
            if ((pixel >>> 24) == 0 || green - Math.max(red, blue) < 18
                    || green < red * 1.12f || green < blue * 1.12f) continue;
            final float shade = .65f + .35f * green / 255f;
            pixels[i] = (pixel & 0xff000000)
                | (Math.round(color.getRed() * shade) << 16)
                | (Math.round(color.getGreen() * shade) << 8)
                | Math.round(color.getBlue() * shade);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }
}
