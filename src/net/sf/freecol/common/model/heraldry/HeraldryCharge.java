/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model.heraldry;

import java.util.List;
import java.util.Properties;

/** One reusable masked SVG/PNG charge or external SVG ordinary, positioned in a local field. */
public final class HeraldryCharge {
    public final String resource, arrangement;
    public final List<String> masks;
    public final double x, y, scale, rotation, spacingX, spacingY, width, height;
    public final boolean mirror, stagger;
    public final int order;
    public final int instances;

    public HeraldryCharge(Properties properties, String prefix, int order) {
        this.order = order;
        resource = properties.getProperty(prefix + ".resource", properties.getProperty(prefix));
        HeraldryAttribution.validateId(resource);
        x = number(properties, prefix + ".x", .5, 0, 1);
        y = number(properties, prefix + ".y", .5, 0, 1);
        scale = number(properties, prefix + ".scale", .5, .005, 2);
        width = number(properties, prefix + ".width", 1, .01, 2);
        height = number(properties, prefix + ".height", 1, .01, 2);
        rotation = number(properties, prefix + ".rotation", 0, -360, 360);
        spacingX = number(properties, prefix + ".spacingX", .24, .025, 1);
        spacingY = number(properties, prefix + ".spacingY", .28, .025, 1);
        mirror = bool(properties, prefix + ".mirror", false);
        arrangement = properties.getProperty(prefix + ".arrangement", "single");
        if (!arrangement.matches("single|semy|circle:[1-9][0-9]?|grid:[1-9][0-9]?,[1-9][0-9]?|[1-9][0-9]?(,[1-9][0-9]?)*"))
            throw new IllegalArgumentException("Invalid charge arrangement: " + arrangement);
        if (arrangement.split(",").length > 16) throw new IllegalArgumentException("Too many charge rows");
        stagger = bool(properties, prefix + ".stagger", arrangement.equals("semy"));
        if (arrangement.equals("single")) instances = 1;
        else if (arrangement.equals("semy")) instances = ((int)Math.ceil(1 / spacingX) + 3) * ((int)Math.ceil(1 / spacingY) + 3);
        else if (arrangement.startsWith("circle:")) instances = Integer.parseInt(arrangement.substring(7));
        else if (arrangement.startsWith("grid:")) {
            String[] dimensions = arrangement.substring(5).split(",");
            instances = Integer.parseInt(dimensions[0]) * Integer.parseInt(dimensions[1]);
        } else instances = java.util.Arrays.stream(arrangement.split(",")).mapToInt(Integer::parseInt).sum();
        if (instances > 4096) throw new IllegalArgumentException("Too many repeated charges");
        masks = List.of(properties.getProperty(prefix + ".mask1", "none"),
            properties.getProperty(prefix + ".mask2", "none"), properties.getProperty(prefix + ".mask3", "none"), properties.getProperty(prefix + ".mask4", "none"), properties.getProperty(prefix + ".mask5", "none"));
    }
    private static boolean bool(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key, Boolean.toString(fallback));
        if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException("Invalid " + key);
        return Boolean.parseBoolean(value);
    }
    public static double number(Properties p, String key, double fallback, double min, double max) {
        double result = Double.parseDouble(p.getProperty(key, Double.toString(fallback)));
        if (!Double.isFinite(result) || result < min || result > max) throw new IllegalArgumentException("Invalid " + key);
        return result;
    }
}
