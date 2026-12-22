package net.sf.freecol.client.gui.images;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;

/** Creates reusable wax impressions from circular seal artwork. */
public final class WaxSealImageCreator {
    private static final String DEFAULT_SEAL_KEY = "image.ui.wax_seal";
    private static final Map<String, BufferedImage> CACHE = new ConcurrentHashMap<>();

    // Relative to the full wax image; adjust to match the inner stamped ring.
    private static final double DIAMETER = 0.62;
    private static final double CENTER_Y = 0.00;
    // Values measured at a reference wax size of 200 pixels.
    private static final double LINE_THICKEN = 0.25;
    private static final double SOFTEN = 0.35;
    private static final double HEIGHT_LIGHT = 0.27;
    private static final double EDGE_LIGHT = 0.36;
    private static final double EDGE_SHADOW = 0.17;

    private WaxSealImageCreator() {}

    public static BufferedImage getImage(ImageLibrary library, String emblemKey) {
        return getImage(library, DEFAULT_SEAL_KEY, emblemKey);
    }

    public static BufferedImage getImage(ImageLibrary library, String sealKey,
                                         String emblemKey) {
        final ImageResource resource = ImageCache.getImageResource(sealKey);
        if (resource == null) return null;
        final int variation = resource.getVariationNumberForSeed(
                ThreadLocalRandom.current().nextInt());
        final BufferedImage seal = resource.getVariation(variation).getImage();
        if (seal == null || emblemKey == null || emblemKey.isBlank()) return seal;
        final BufferedImage emblem = ImageLibrary.getUnscaledImage(emblemKey);
        if (emblem == null) return seal;
        final String key = sealKey + "|" + variation + "|" + emblemKey;
        return CACHE.computeIfAbsent(key, k -> createEmbossedSeal(seal, emblem));
    }

    public static void clearCache() {
        CACHE.clear();
    }

    /** White is the neutral level; dark strokes and coloured areas rise from it. */
    private static float ink(int pixel) {
        final double alpha = (pixel >>> 24) / 255.0;
        final double r = ((pixel >>> 16) & 255) / 255.0;
        final double g = ((pixel >>> 8) & 255) / 255.0;
        final double b = (pixel & 255) / 255.0;
        final double luma = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        final double chroma = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        return (float)(alpha * Math.min(1.0, Math.max(0, 1.0 - luma + 0.28 * chroma)));
    }

    private static BufferedImage createEmbossedSeal(BufferedImage seal, BufferedImage emblem) {
        final int w = seal.getWidth(), h = seal.getHeight();
        final double scale = Math.min(w, h) / 200.0;
        final double factor = Math.min(w, h) * DIAMETER
                / Math.max(emblem.getWidth(), emblem.getHeight());
        final int dw = Math.max(1, (int)Math.round(emblem.getWidth() * factor));
        final int dh = Math.max(1, (int)Math.round(emblem.getHeight() * factor));
        final int x0 = (w - dw) / 2;
        final int y0 = (h - dh) / 2 + (int)Math.round(h * CENTER_Y);

        // Convert to a scalar image BEFORE downsampling, so fine black lines
        // survive reduction and transparent pixels do not contribute any ink.
        final int ew = emblem.getWidth(), eh = emblem.getHeight();
        final BufferedImage source = new BufferedImage(ew, eh, BufferedImage.TYPE_INT_RGB);
        final int[] pixels = emblem.getRGB(0, 0, ew, eh, null, 0, ew);
        for (int i = 0; i < pixels.length; i++) {
            int v = Math.round(255 * ink(pixels[i]));
            pixels[i] = (v << 16) | (v << 8) | v;
        }
        source.setRGB(0, 0, ew, eh, pixels, 0, ew);
        BufferedImage reduced = source;
        // Progressive halving avoids losing narrow engraved lines in a large reduction.
        while (reduced.getWidth() > 2 * dw && reduced.getHeight() > 2 * dh) {
            reduced = resize(reduced, Math.max(dw, reduced.getWidth() / 2),
                    Math.max(dh, reduced.getHeight() / 2));
        }
        reduced = resize(reduced, dw, dh);
        final float[] map = new float[w * h];
        final int[] mask = reduced.getRGB(0, 0, dw, dh, null, 0, dw);
        for (int y = 0; y < dh; y++) {
            for (int x = 0; x < dw; x++) {
                int xx = x0 + x, yy = y0 + y;
                if (xx >= 0 && xx < w && yy >= 0 && yy < h) {
                    map[yy * w + xx] = (float)Math.pow((mask[y * dw + x] & 255) / 255.0, 0.82);
                }
            }
        }
        // A very small dilation supports thin strokes; no unsharp-mask halos.
        final float[] thick = map.clone();
        final int step = Math.max(1, (int)Math.round(scale * LINE_THICKEN));
        final double mix = Math.min(0.65, scale * LINE_THICKEN / step);
        for (int y = step; y < h - step; y++) {
            for (int x = step; x < w - step; x++) {
                int i = y * w + x;
                float m = Math.max(Math.max(map[i-step], map[i+step]),
                        Math.max(map[i-step*w], map[i+step*w]));
                thick[i] += (float)(Math.max(0, m - map[i]) * mix);
            }
        }
        final float[] relief = blur(thick, w, h, Math.max(0.28, SOFTEN * scale));
        final int[] base = seal.getRGB(0, 0, w, h, null, 0, w);
        final int d = Math.max(1, (int)Math.round(scale));
        for (int y = d; y < h - d; y++) {
            for (int x = d; x < w - d; x++) {
                final int i = y*w+x, p = base[i];
                if ((p >>> 24) == 0) continue;
                final double level = relief[i];
                final double dx = (relief[i+d]-relief[i-d])*0.5;
                final double dy = (relief[i+d*w]-relief[i-d*w])*0.5;
                // Positive heights give raised wax, lit from the upper left.
                final double edge = Math.tanh(3.2*(dx+dy));
                final double light = HEIGHT_LIGHT*level + EDGE_LIGHT*Math.max(0, edge);
                final double shade = EDGE_SHADOW*Math.max(0, -edge);
                if (light+shade < 0.0001) continue;
                int r = (p >>> 16)&255, g = (p >>> 8)&255, b = p&255;
                // Warm reflected light, never black ink or original emblem RGB.
                r = channel(r*(1-shade) + (255-r)*light);
                g = channel(g*(1-shade) + (135-g)*light);
                b = channel(b*(1-shade) + (95-b)*light);
                base[i] = (p & 0xff000000) | (r<<16) | (g<<8) | b;
            }
        }
        final BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, w, h, base, 0, w);
        return result;
    }

    private static BufferedImage resize(BufferedImage source, int w, int h) {
        final BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static float[] blur(float[] source, int w, int h, double sigma) {
        final int radius = Math.max(1, (int)Math.ceil(2.5*sigma));
        final double[] k = new double[2*radius+1];
        double sum = 0;
        for (int i=-radius; i<=radius; i++) {
            k[i+radius] = Math.exp(-i*i/(2*sigma*sigma));
            sum += k[i+radius];
        }
        for (int i=0; i<k.length; i++) k[i] /= sum;
        final float[] temp = new float[w*h], out = new float[w*h];
        for (int y=0; y<h; y++) for (int x=radius; x<w-radius; x++) {
            double v=0;
            for (int i=-radius; i<=radius; i++) v += source[y*w+x+i]*k[i+radius];
            temp[y*w+x]=(float)v;
        }
        for (int y=radius; y<h-radius; y++) for (int x=0; x<w; x++) {
            double v=0;
            for (int i=-radius; i<=radius; i++) v += temp[(y+i)*w+x]*k[i+radius];
            out[y*w+x]=(float)v;
        }
        return out;
    }

    private static int channel(double v) {
        return (int)Math.max(0, Math.min(255, Math.round(v)));
    }
}
