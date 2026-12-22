/* Copyright (C) 2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.util.Arrays;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;

/** Composes requested road connections and caches the finished bitmap. */
public final class RoadImages {
    public static final int ISOLATED_VARIANTS = 3;
    private static final ImageCache CACHE = new ImageCache();
    private static final String PREFIX = "image.map.road.";
    private static final String[][][] CONNECTION_LAYERS = {connectionLayers(false), connectionLayers(true)};
    private RoadImages() {}

    private static String[][] connectionLayers(boolean rough) {
        String[][] result = new String[256][];
        for (int mask = 1; mask < result.length; mask++) {
            Set<String> keys = new LinkedHashSet<>();
            String suffix = rough ? ".rough" : "";
            if (Integer.bitCount(mask) == 1) {
                keys.add(PREFIX + Direction.allDirections.get(Integer.numberOfTrailingZeros(mask))
                        .name().toLowerCase(Locale.ROOT) + suffix);
            } else {
                // Continue each branch into its most natural opposite branch.
                // Two connections use one continuous curved decal. Junctions
                // merge those curves instead of forming rigid radial spokes.
                for (int from = 0; from < 8; from++) {
                    if ((mask & (1 << from)) == 0) continue;
                    int best = -1, widest = -1;
                    for (int to = 0; to < 8; to++) {
                        if (to == from || (mask & (1 << to)) == 0) continue;
                        int separation = Math.min(Math.floorMod(to - from, 8),
                                Math.floorMod(from - to, 8));
                        if (separation > widest) { best = to; widest = separation; }
                    }
                    int a = Math.min(from, best), b = Math.max(from, best);
                    keys.add(PREFIX + "path." + Direction.allDirections.get(a).name().toLowerCase(Locale.ROOT)
                            + "." + Direction.allDirections.get(b).name().toLowerCase(Locale.ROOT) + suffix);
                }
            }
            result[mask] = keys.toArray(new String[0]);
        }
        return result;
    }

    public static BufferedImage getImage(int connections, int variant, Dimension size,
            boolean compact, RescaleOp fog) {
        return getImage(connections, variant, size, compact, false, fog);
    }

    public static BufferedImage getImage(int connections, int variant, Dimension size,
            boolean compact, boolean rough, RescaleOp fog) {
        int mask = compact ? 0 : connections & 255;
        int selected = Math.floorMod(variant, ISOLATED_VARIANTS);
        String[] layers = mask == 0 ? new String[]{PREFIX + "isolated"
                + (selected == 0 ? "" : "." + selected)} : CONNECTION_LAYERS[rough ? 1 : 0][mask];
        // Resource locators preserve normal mod replacement semantics.
        StringBuilder key = new StringBuilder("dirt-road:").append(compact).append('|');
        final Color tint = ResourceManager.getColor("color.map.road.tint", Color.WHITE);
        key.append(tint.getRGB()).append('|');
        for (String layer : layers) {
            ImageResource resource = ResourceManager.getImageResource(layer, false);
            if (resource == null) return null;
            key.append(resource.getResourceLocator()).append('|');
        }
        if (fog != null) key.append(Arrays.toString(fog.getScaleFactors(null)))
                .append(Arrays.toString(fog.getOffsets(null)));
        return CACHE.getCachedImageOrGenerate(key.toString(), size, false, 0, () -> {
            int factor = size.width > 128 || size.height > 64 ? 4 : 1;
            Dimension authored = new Dimension(128 * factor, 64 * factor);
            BufferedImage image = new BufferedImage(authored.width, authored.height,
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                for (String layer : layers) {
                    ImageResource resource = ResourceManager.getImageResource(layer, false);
                    // Numbered files can also be registered by the loader as
                    // variations of one another. Select the explicit mapped
                    // bitmap and its own locator, not a shared variation key.
                    BufferedImage part = CACHE.getCachedImageOrGenerate(
                            "road-layer:" + resource.getResourceLocator(), authored,
                            false, 0, () -> resource.getImage(authored, false));
                    if (compact) {
                        // Hide the virtual settlement road under its ground;
                        // model connections and adjacent road tiles stay intact.
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(part, authored.width / 4, authored.height / 4,
                                authored.width / 2, authored.height / 2, null);
                    } else g.drawImage(part, 0, 0, null);
                }
            } finally { g.dispose(); }
            if (!size.equals(authored)) {
                BufferedImage scaled = new BufferedImage(size.width, size.height,
                        BufferedImage.TYPE_INT_ARGB);
                g = scaled.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            size.width < 128 ? RenderingHints.VALUE_INTERPOLATION_BILINEAR
                                    : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g.drawImage(image, 0, 0, size.width, size.height, null);
                } finally { g.dispose(); }
                image = scaled;
            }
            // Apply the shared material colour only when the cached composite
            // is created. Shapes, antialiasing and alpha stay exactly intact.
            if (!Color.WHITE.equals(tint)) {
                image = new RescaleOp(new float[]{tint.getRed() / 255f,
                        tint.getGreen() / 255f, tint.getBlue() / 255f, 1f},
                        new float[4], null).filter(image, null);
            }
            return fog == null ? image : fog.filter(image, null);
        });
    }
}
