/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.PropertyList;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

/** Shared ship bodies with cached owner-coloured pennants and political flags. */
public final class ShipImages {
    private ShipImages() {}

    public static boolean supports(String imageKey) {
        return ResourceManager.getStringResource(imageKey + ".ship", false) != null;
    }

    /** Ownership, rather than the vessel's original nationality, determines the flag. */
    public static String flagKey(UnitType type, Player owner) {
        return type.hasAbility(Ability.PIRACY) ? MiniFlagImages.PREFIX + "pirate" : MiniFlagImages.flagKey(owner);
    }

    public static BufferedImage getScaledImage(String key, String flagKey, Color ownerColour,
            float scale, boolean grayscale, ImageCache cache) {
        return getScaledImage(key, flagKey, ownerColour, scale, grayscale, false, cache);
    }

    public static BufferedImage getScaledImage(String key, String flagKey, Color ownerColour,
            float scale, boolean grayscale, boolean mirror, ImageCache cache) {
        Dimension size = ImageCache.getImageResource(key).getScaledImageSize(scale);
        return size == null ? cache.getScaledImage(key, scale, grayscale)
            : getSizedImage(key, flagKey, ownerColour, size, grayscale, mirror, cache);
    }

    public static BufferedImage getSizedImage(String key, String flagKey, Color ownerColour,
            Dimension size, boolean grayscale, ImageCache cache) {
        return getSizedImage(key, flagKey, ownerColour, size, grayscale, false, cache);
    }

    private static BufferedImage getSizedImage(String key, String flagKey, Color ownerColour,
            Dimension size, boolean grayscale, boolean mirror, ImageCache cache) {
        String layout = ResourceManager.getStringResource(key + ".ship", false).getString();
        ImageResource source = ImageCache.getImageResource(key);
        ImageResource pennant = ResourceManager.getImageResource(key + ".pennantmask", false);
        ImageCache.Generation generation = cache.captureGeneration();
        String identity = "ship:" + source.getCachingKey() + "|" + layout + "|"
            + MiniFlagImages.identityKey(flagKey) + "|"
            + (pennant == null ? "" : pennant.getCachingKey()) + "|"
            + (ownerColour == null ? "authored" : ownerColour.getRGB()) + "|"
            + mirror + "|" + ResourceManager.getResourceVersion();
        return cache.getCachedImageOrGenerate(identity, size, grayscale, 0, () -> {
            BufferedImage base = cache.getSizedImage(key, size, false);
            Dimension actual = new Dimension(base.getWidth(), base.getHeight());
            if (ownerColour != null && pennant != null) {
                base = colourPennant(base, cache.getSizedImage(key + ".pennantmask", actual, false), ownerColour);
            }
            BufferedImage result = new BufferedImage(actual.width, actual.height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = result.createGraphics();
            if (mirror) {
                g.drawImage(base, actual.width, 0, -actual.width, actual.height, null);
            } else {
                g.drawImage(base, 0, 0, null);
            }
            if (flagKey != null) {
                PropertyList placement = new PropertyList(layout);
                double sx = actual.width / (double)placement.getInt("width");
                double sy = actual.height / (double)placement.getInt("height");
                int x = (int)Math.round(placement.getInt("x") * sx);
                int y = (int)Math.round(placement.getInt("y") * sy);
                int w = Math.max(1, (int)Math.round(placement.getInt("flagWidth") * sx));
                int h = Math.max(1, (int)Math.round(placement.getInt("flagHeight") * sy));
                BufferedImage flag = MiniFlagImages.getImage(flagKey, w, h, cache);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                // Move the flag with the mast, keeping the design readable.
                g.drawImage(flag, mirror ? actual.width - x - w : x, y, w, h, null);
            }
            g.dispose();
            return grayscale ? ImageUtils.createGrayscaleImage(result) : result;
        }, generation);
    }

    /** Bright blue silk uses a different light ramp from the darker uniform cloth. */
    private static BufferedImage colourPennant(BufferedImage source, BufferedImage mask, Color colour) {
        int width = source.getWidth(), height = source.getHeight();
        // Alternative-resolution sources may round a fitted dimension differently.
        // The coverage mask must share the body's exact pixel grid.
        if (mask.getWidth() != width || mask.getHeight() != height) {
            mask = ImageUtils.createResizedImage(mask, width, height, false);
        }
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        int[] coverage = mask.getRGB(0, 0, width, height, null, 0, width);
        int[] target = {Math.max(24, colour.getRed()), Math.max(24, colour.getGreen()), Math.max(24, colour.getBlue())};
        for (int i = 0; i < pixels.length; i++) {
            int amount = (coverage[i] >>> 16) & 255, pixel = pixels[i];
            if (amount == 0 || (pixel >>> 24) == 0) continue;
            int value = Math.max((pixel >>> 16) & 255, Math.max((pixel >>> 8) & 255, pixel & 255));
            float shade = .25f + .75f * value / 255f;
            float highlight = .1f * Math.max(0, (value / 255f - .85f) / .15f);
            int result = pixel & 0xff000000;
            for (int channel = 0; channel < 3; channel++) {
                int shift = 16 - channel * 8, original = (pixel >>> shift) & 255;
                float fabric = target[channel] * shade;
                fabric += (255 - fabric) * highlight;
                result |= Math.max(0, Math.min(255, Math.round((original * (255 - amount) + fabric * amount) / 255f))) << shift;
            }
            pixels[i] = result;
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }
}
