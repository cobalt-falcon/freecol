package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;

/** Renders any flat flag on a common painted fabric template. */
public final class FlagImageCreator {
    private final ImageCache imageCache;

    public FlagImageCreator(ImageCache imageCache) {
        this.imageCache = imageCache;
    }

    private static BufferedImage image(String key) {
        ImageResource resource = ResourceManager.getImageResource(key, false);
        return resource == null ? null : resource.getImage();
    }

    /** Width and height specify the bounding box, including the pole. */
    public BufferedImage getDecorativeFlagImage(String key, int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid flag size");
        BufferedImage source = MiniFlagImages.getFlatImage(key, 300, 200, imageCache);
        if (source == null) return null;
        BufferedImage cloth = image("image.wavy_flag.cloth");
        BufferedImage uv = image("image.wavy_flag.uv");
        BufferedImage pole = image("image.wavy_flag.pole");
        if (cloth == null || uv == null || pole == null
                || cloth.getWidth() != uv.getWidth() || cloth.getHeight() != uv.getHeight()
                || cloth.getWidth() != pole.getWidth() || cloth.getHeight() != pole.getHeight()) {
            return fit(source, width, height);
        }
        return imageCache.getCachedImageOrGenerate("decorativeFlag##" + MiniFlagImages.identityKey(key),
                new Dimension(width, height), false, 0,
                () -> render(source, cloth, uv, pole, width, height));
    }

    /** UV red/green channels are horizontal/vertical source coordinates.
     * Cloth grey is lighting (128 neutral); alpha is the fabric silhouette.
     * All three template PNGs share a canvas and must not be cropped separately.
     */
    public static BufferedImage render(BufferedImage source, BufferedImage cloth,
            BufferedImage uv, BufferedImage pole, int width, int height) {
        int w = cloth.getWidth(), h = cloth.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int shade = cloth.getRGB(x, y);
                int alpha = shade >>> 24;
                if (alpha == 0) continue;
                int map = uv.getRGB(x, y);
                double sx = ((map >>> 16) & 255) / 255.0 * (source.getWidth() - 1);
                double sy = ((map >>> 8) & 255) / 255.0 * (source.getHeight() - 1);
                int color = sample(source, sx, sy);
                int a = (color >>> 24) * alpha / 255;
                int illumination = shade & 255;
                int r = lit((color >>> 16) & 255, illumination, 255);
                int g = lit((color >>> 8) & 255, illumination, 240);
                int b = lit(color & 255, illumination, 218);
                pixels[y * w + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        result.setRGB(0, 0, w, h, pixels, 0, w);
        Graphics2D g = result.createGraphics();
        g.drawImage(pole, 0, 0, null);
        g.dispose();
        return fit(result, width, height);
    }

    private static int lit(int channel, int light, int highlight) {
        if (light <= 128) return (channel * light + 64) / 128;
        double t = (light - 128) / 127.0;
        return clamp((int)Math.round(channel + (highlight - channel) * t));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /** Bilinear sampling in the original flag; never mirror its symbols. */
    private static int sample(BufferedImage src, double x, double y) {
        int x0 = (int)x, y0 = (int)y;
        int x1 = Math.min(x0 + 1, src.getWidth() - 1);
        int y1 = Math.min(y0 + 1, src.getHeight() - 1);
        double dx = x - x0, dy = y - y0;
        int[] p = {src.getRGB(x0,y0), src.getRGB(x1,y0),
                   src.getRGB(x0,y1), src.getRGB(x1,y1)};
        double[] k = {(1-dx)*(1-dy), dx*(1-dy), (1-dx)*dy, dx*dy};
        double a=0, r=0, g=0, b=0;
        for (int i=0; i<4; i++) {
            double weight = k[i] * (p[i] >>> 24);
            a += weight;
            r += weight * ((p[i] >>> 16) & 255);
            g += weight * ((p[i] >>> 8) & 255);
            b += weight * (p[i] & 255);
        }
        if (a == 0) return 0;
        return (clamp((int)Math.round(a)) << 24)
                | (clamp((int)Math.round(r/a)) << 16)
                | (clamp((int)Math.round(g/a)) << 8)
                | clamp((int)Math.round(b/a));
    }

    /** Downsample in stages for clean small flags. Preserve proportions. */
    private static BufferedImage fit(BufferedImage source, int width, int height) {
        double scale = Math.min((double)width/source.getWidth(), (double)height/source.getHeight());
        int w = Math.max(1, (int)Math.round(source.getWidth()*scale));
        int h = Math.max(1, (int)Math.round(source.getHeight()*scale));
        BufferedImage current = source;
        while (current.getWidth() > 2*w && current.getHeight() > 2*h) {
            current = resize(current, Math.max(w,current.getWidth()/2), Math.max(h,current.getHeight()/2));
        }
        if (current.getWidth() != w || current.getHeight() != h) current = resize(current,w,h);
        // Exact requested bounding box simplifies layout and cache dimensions.
        BufferedImage canvas = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.drawImage(current,(width-w)/2,(height-h)/2,null);
        g.dispose();
        return canvas;
    }

    private static BufferedImage resize(BufferedImage source, int w, int h) {
        BufferedImage dest = new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dest.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source,0,0,w,h,null);
        g.dispose();
        return dest;
    }
}
