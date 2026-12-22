/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;

/** Dynamic miniature presentation using the existing shared image cache and worker. */
public final class MiniFlagImages {
    public static final String PREFIX = "image.country.flag.";
    public static final String RELIEF = "image.flag.miniature.relief";
    private static final String CUSTOM = "heraldry:";
    private MiniFlagImages() {}

    /** A concrete player's current composition, captured before a background task starts. */
    public static String flagKey(Player owner) {
        return owner == null || owner.getNationId() == null || owner.getSpecification() == null
            ? PREFIX + "default" : flagKey(owner.getHeraldryAttribution(false), owner.getNationColor());
    }
    /** A key for an explicit composition, e.g. an unconfirmed identity draft. */
    public static String flagKey(HeraldryAttribution attribution) {
        return CUSTOM + attribution.canonicalKey();
    }
    public static String flagKey(HeraldryAttribution attribution, Color color) {
        return flagKey(attribution) + "@" + String.format("%08x", (color == null ? Color.GRAY : color).getRGB());
    }
    public static Color backgroundColor(String key) {
        if (key.startsWith(CUSTOM)) {
            int at = key.lastIndexOf('@');
            if (at >= 0) return new Color((int)Long.parseLong(key.substring(at + 1), 16), true);
            return HeraldryImages.library().nationColor("default");
        }
        return HeraldryImages.library().nationColor(key.replace(PREFIX, "").replace('.', '_'));
    }
    public static String flagKey(String culture, boolean independent) {
        return PREFIX + culture + (independent && !culture.endsWith("REF") ? "Indep" : "");
    }
    public static HeraldryAttribution attribution(String key) {
        HeraldryLibrary library = HeraldryImages.library();
        return key.startsWith(CUSTOM) ? HeraldryAttribution.parse(key.substring(CUSTOM.length(), key.lastIndexOf('@') < 0 ? key.length() : key.lastIndexOf('@')))
            : library.attribution(key.replace(PREFIX, "").replace('.', '_'), false);
    }
    public static String identityKey(String key) {
        return HeraldryImages.library().renderFingerprint() + ":" + attribution(key).canonicalKey() + ":background=" + backgroundColor(key).getRGB()
            + ":" + ResourceManager.getResourceVersion();
    }
    public static BufferedImage getFlatImage(String key, int width, int height, ImageCache cache) {
        return new HeraldryRenderer(cache).withBackground(backgroundColor(key)).render(HeraldryImages.library(), attribution(key),
            HeraldryRenderer.Form.FLAG, width, height);
    }
    public static void prepare(String key, ImageCache cache) {
        cache.prepareGeneratedImage("miniFlag:" + identityKey(key), new Dimension(24,16),
            token -> getImage(key,24,16,cache));
    }
    public static BufferedImage getImage(String key, int width, int height, ImageCache cache) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid miniature size");
        String identity = "miniFlag:" + identityKey(key);
        var generation = cache.captureGeneration();
        return cache.getCachedImageOrGenerate(identity, new Dimension(width,height), false, 0, () -> {
            int w = Math.max(1, Math.min(width, (int)Math.round(height * 1.5)));
            int h = Math.max(1, Math.min(height, (int)Math.round(w / 1.5)));
            BufferedImage flat = getFlatImage(key, w, h, cache);
            if (flat == null) return null;
            ImageResource relief = ResourceManager.getImageResource(RELIEF, false);
            BufferedImage shaded = shade(flat, relief == null ? createRelief() : relief.getImage());
            BufferedImage result = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = result.createGraphics();
            // Hoist remains physically attached to the mast, at the left of the box.
            g.drawImage(shaded,0,(height-h)/2,null); g.dispose(); return result;
        }, generation);
    }

    /** Pixel positions, proportions and source alpha remain unchanged. */
    public static BufferedImage shade(BufferedImage source, BufferedImage mask) {
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < source.getWidth(); x++) {
            int pixel = source.getRGB(x, y);
            int shade = mask == null ? 128 : mask.getRGB(Math.min(mask.getWidth() - 1, x * mask.getWidth() / source.getWidth()),
                    Math.min(mask.getHeight() - 1, y * mask.getHeight() / source.getHeight())) & 255;
            int color = pixel & 0xff000000;
            for (int shift = 0; shift <= 16; shift += 8) {
                int channel = (pixel >>> shift) & 255;
                int lit = shade <= 128 ? (channel * shade + 64) / 128
                        : channel + ((255 - channel) * (shade - 128) + 127) / 255;
                color |= Math.min(255, lit) << shift;
            }
            result.setRGB(x, y, color);
        }
        return result;
    }

    /** Editable, rectangular relief; no silhouette cuts, perspective or displacement. */
    public static BufferedImage createRelief() {
        BufferedImage mask = new BufferedImage(96, 64, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 96; x++) {
            double u = x / 95.0, v = y / 63.0;
            int light = (int) Math.round(124 + 15 * Math.sin(u * Math.PI * 4 - .3)
                    + 5 * Math.cos(u * Math.PI * 7) - 5 * v);
            mask.setRGB(x, y, light * 0x010101);
        }
        return mask;
    }

}
