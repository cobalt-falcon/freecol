/**
 *  Copyright (C) 2002-2022   The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.common.util;

import java.awt.color.ColorSpace;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.awt.image.RescaleOp;
import java.awt.Insets;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.Transparency;

import javax.swing.JComponent;

import net.sf.freecol.common.resources.ImageResource;


/**
 * Collection of static image manipulation utilities.
 * Only generic routines belong here, anything specific to FreeCol
 * belongs in ImageLibrary or ImageResource.
 */
public class ImageUtils {

    /**
     * Creates a buffered image from an input {@code Image}.
     * 
     * @param image The {@code Image}.
     * @return The new {@code BufferedImage}.
     */
    public static BufferedImage createBufferedImage(Image image) {
        if (image == null) {
            return null;
        }
        final BufferedImage result = createBufferedImage(image.getWidth(null), image.getHeight(null));
        final Graphics2D g2d = result.createGraphics();
        g2d.drawImage(image, 0, 0, null);
        g2d.dispose();
        return result;
    }
    
    /**
     * Creates a buffered image with the given size.
     * 
     * @param width The desired width.
     * @param height The desired height.
     * @return The new {@code BufferedImage}.
     */
    public static BufferedImage createBufferedImage(int width, int height) {
        final GraphicsConfiguration dc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        if (ImageResource.isForceLowestQuality()) {
            return dc.createCompatibleImage(width, height, Transparency.BITMASK);
        } else {
            return dc.createCompatibleImage(width, height, Transparency.TRANSLUCENT);
        }
    }

    /**
     * Create a grayscale buffered image version of an input {@code Image}.
     *
     * @param image The {@code Image}.
     * @return The new halved {@code BufferedImage}.
     */ 
    public static BufferedImage createGrayscaleImage(Image image) {
        if (image == null) {
            return null;
        }
        final int width = image.getWidth(null), height = image.getHeight(null);
        final BufferedImage result = createBufferedImage(width, height);
        Graphics2D g2d = result.createGraphics();
        g2d.drawImage(image, 0, 0, null);
        g2d.dispose();
        
        final ColorConvertOp filter = new ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null);
        return filter.filter(result, null);
    }

    /**
     * Create a buffered image that is roughly half the size in both
     * dimensions of an input {@code Image}.
     *
     * Note: perhaps this should be createQuarteredImage?
     *
     * @param image The {@code Image}.
     * @return The new halved {@code BufferedImage}.
     */ 
    public static BufferedImage createHalvedImage(Image image) {
        if (image == null) {
            return null;
        }
        final int width = image.getWidth(null), height = image.getHeight(null);
        final int w = (width + 1) / 2, h = (height + 1) / 2;
        final BufferedImage result = createBufferedImage(w, h);
        // For halving bilinear should most correctly average 2x2 pixels.
        final Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(image, 0, 0, w, h, null);
        g2d.dispose();
        return result;
    }

    /**
     * Downscaling (2026-12-14): an image made much smaller in one step
     * samples only a few source pixels and looks grainy ("snowy").  Halve
     * it step by step instead, each step averaging 2x2 pixels, and do the
     * last step bicubic.  Upscaling and small changes are bicubic.
     *
     * @param image The source {@code Image}.
     * @param width The wanted width.
     * @param height The wanted height.
     * @return A new {@code BufferedImage} of that size.
     */
    public static BufferedImage createQualityScaledImage(Image image,
                                                         int width, int height) {
        if (image == null || width <= 0 || height <= 0) return null;
        Image cur = image;
        int w = image.getWidth(null), h = image.getHeight(null);
        while (w / 2 >= width && h / 2 >= height) {
            final int nw = Math.max(width, w / 2), nh = Math.max(height, h / 2);
            BufferedImage half = new BufferedImage(nw, nh,
                BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = half.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                               RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING,
                               RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
                               RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            g.drawImage(cur, 0, 0, nw, nh, null);
            g.dispose();
            cur = half;
            w = nw;
            h = nh;
        }
        final BufferedImage result = createBufferedImage(width, height);
        final Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                             RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING,
                             RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
                             RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        g2d.drawImage(cur, 0, 0, width, height, null);
        g2d.dispose();
        return result;
    }

    /** Quality-scaled copies, per source image and size. */
    private static final java.util.Map<Image, java.util.Map<Long, BufferedImage>> scaledCache
        = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * Draw an image scaled to a box, smoothly: when it shrinks a lot, a
     * quality-scaled copy (made once and kept while the source lives) is
     * drawn instead of letting the graphics scale it in one step.
     *
     * @param g The {@code Graphics2D} to draw on.
     * @param image The {@code Image} to draw.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The drawn width.
     * @param height The drawn height.
     */
    public static void drawScaled(Graphics2D g, Image image, int x, int y,
                                  int width, int height) {
        if (image == null || width <= 0 || height <= 0) return;
        final int iw = image.getWidth(null), ih = image.getHeight(null);
        if (iw <= 0 || ih <= 0) return;
        if (iw < width * 3 / 2 && ih < height * 3 / 2) {
            Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                               RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(image, x, y, width, height, null);
            if (old != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
            return;
        }
        final long key = ((long)width << 32) | (height & 0xffffffffL);
        java.util.Map<Long, BufferedImage> sizes = scaledCache
            .computeIfAbsent(image, k -> java.util.Collections
                .synchronizedMap(new java.util.HashMap<>()));
        BufferedImage scaled = sizes.get(key);
        if (scaled == null) {
            if (sizes.size() > 8) sizes.clear(); // A window being resized
            scaled = createQualityScaledImage(image, width, height);
            sizes.put(key, scaled);
        }
        g.drawImage(scaled, x, y, null);
    }

    /**
     * Create a buffered image that mirrors an input {@code Image}.
     *
     * @param image The {@code Image} object.
     * @return The new mirrored {@code BufferedImage} object.
     */ 
    public static BufferedImage createMirroredImage(Image image) {
        if (image == null) {
            return null;
        }
        final int width = image.getWidth(null);
        final int height = image.getHeight(null);
        final BufferedImage result = createBufferedImage(width, height);
        final Graphics2D g2d = result.createGraphics();
        g2d.drawImage(image, width, 0, -width, height, null);
        g2d.dispose();
        return result;
    }

    /**
     * Create a buffered image resized from a plain {@code Image}.
     *
     * Note that while the result will fit in width x height, it
     * tends to retain its original aspect ratio.
     *
     * @param image The {@code Image} object.
     * @param width The desired width.
     * @param height The desired height.
     * @return The new resized {@code BufferedImage} object.
     */ 
    public static BufferedImage createResizedImage(Image image, int width, int height) {
        return createResizedImage(image, width, height, false);
    }
                                                   
    /**
     * Create a buffered image resized from a plain {@code Image}.
     *
     * Note that while the result will fit in width x height, it
     * tends to retain its original aspect ratio.
     *
     * @param image The {@code Image} object.
     * @param width The desired width.
     * @param height The desired height.
     * @param interpolation Use interpolation while resizing.
     * @return The new resized {@code BufferedImage} object.
     */ 
    public static BufferedImage createResizedImage(Image image, int width, int height, boolean interpolation) {
        final BufferedImage result = createBufferedImage(width, height);
        final Graphics2D g2d = result.createGraphics();
        
        if (interpolation) {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        }

        g2d.drawImage(image, 0, 0, width, height, null);
        g2d.dispose();
        return result;
    }

    /**
     * Draw a (usually small) background image into a (usually larger)
     * space specified by a component, tiling the image to fill up the
     * space.
     *
     * @param image A {@code BufferedImage} to tile with (null fills with
     *     background color).
     * @param g The {@code Graphics} to draw to.
     * @param c The {@code JComponent} that defines the space.
     * @param insets Optional {@code Insets} to apply.
     */
    public static void drawTiledImage(BufferedImage image, Graphics g,
                                      JComponent c, Insets insets) {
        int width = c.getWidth();
        int height = c.getHeight();
        int xmin, ymin;
        if (insets == null) {
            xmin = 0;
            ymin = 0;
        } else {
            xmin = insets.left;
            ymin = insets.top;
            width -= insets.left + insets.right;
            height -= insets.top + insets.bottom;
        }

        if (image != null) {
            // FIXME: Test and profile if calling fillTexture is better.
            int dx = image.getWidth();
            int dy = image.getHeight();
            int xmax = xmin + width;
            int ymax = ymin + height;
            for (int x = xmin; x < xmax; x += dx) {
                for (int y = ymin; y < ymax; y += dy) {
                    g.drawImage(image, x, y, null);
                }
            }
        } else {
            g.setColor(c.getBackground());
            g.fillRect(xmin, ymin, width, height);
        }
    }

    /**
     * Fill a rectangle with a texture image.
     * 
     * @param g2d The {@code Graphics2D} used for painting the border.
     * @param img The {@code BufferedImage} to fill the texture.
     * @param x The x-component of the offset to start filling at.
     * @param y The y-component of the offset to start filling at.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     */
    public static void fillTexture(Graphics2D g2d, BufferedImage img,
                                   int x, int y, int width, int height) {
        final Rectangle anchor = new Rectangle(x, y, img.getWidth(), img.getHeight());
        final Paint oldPaint = g2d.getPaint();
        TexturePaint paint = new TexturePaint(img, anchor);
        g2d.setPaint(paint);
        g2d.fillRect(x, y, width, height);
        g2d.setPaint(oldPaint);
    }
    
    /**
     * Creates a new image of the given size with the provided image centered.
     * 
     * @param image The image to be drawn in the center (both vertically and horizontally) of
     *      the new image. 
     * @param size The size of the new image.
     * @return A new image. 
     */
    public static BufferedImage createCenteredImage(BufferedImage image, Dimension size) {
        return createCenteredImage(image, size.width, size.height);
    }
    
    /**
     * Creates a new image of the given size with the provided image centered.
     * 
     * @param image The image to be drawn in the center (both vertically and horizontally) of
     *      the new image. 
     * @param width The width of the new image.
     * @param height The height of the new image.
     * @return A new image. 
     */
    public static BufferedImage createCenteredImage(BufferedImage image, int width, int height) {
        final int x = (width - image.getWidth(null)) / 2;
        final int y = (height - image.getHeight(null)) / 2;
        
        final BufferedImage centeredImage = createBufferedImage(width, height);
        final Graphics2D g = centeredImage.createGraphics();
        g.drawImage(image, x, y, null);
        g.dispose();
        return centeredImage;
    }

    /**
     * Given a dimension with potential wildcard (non-positive) parts,
     * and a nominal dimension, use the nominal dimension to remove
     * any wildcard parts.
     *
     * @param d The {@code Dimension} to consider.
     * @param nominal The nominal {@code Dimension}.
     * @return The conformning wildcard-free {@code Dimension}.
     */
    public static Dimension wildcardDimension(Dimension d, Dimension nominal) {
        final int w = nominal.width, h = nominal.height;
        int wNew = d.width, hNew = d.height;

        // Both wildcards?  Just return the nominal value
        if (wNew <= 0 && hNew <= 0) return nominal;
        // If width is wildcarded, new width tends to w * hNew/h + eps,
        // If height is wildcarded, new height tends to h * wNew/w + eps,
        // Also applies if new aspect ratio is significantly different
        if (wNew <= 0 || (hNew > 0 && wNew * h > hNew * w)) {
            wNew = (2 * w * hNew + (h+1)) / (2 * h);
        } else if (hNew <= 0 || wNew * h < hNew * w) {
            hNew = (2 * h * wNew + (w+1)) / (2 * w);
        }
        return new Dimension(wNew, hNew);
    }
        
    /* TODO: currently unused below? */

    /**
     * Create a faded version of an image.
     *
     * @param img The {@code Image} to fade.
     * @param fade The amount of fading.
     * @param target The offset.
     * @return The faded image.
     */
    public static BufferedImage fadeImage(Image img, float fade, float target) {
        int w = img.getWidth(null);
        int h = img.getHeight(null);
        final BufferedImage bi = createBufferedImage(w, h);;
        final Graphics2D g = bi.createGraphics();
        g.drawImage(img, 0, 0, null);

        float offset = target * (1.0f - fade);
        float[] scales = { fade, fade, fade, 1.0f };
        float[] offsets = { offset, offset, offset, 0.0f };
        RescaleOp rop = new RescaleOp(scales, offsets, null);
        g.drawImage(bi, rop, 0, 0);
        g.dispose();
        return bi;
    }
    
    /**
     * Returns the result where the given mask has been applied to the given image.
     * 
     * @param image The image.
     * @param mask The mask. Only the alpha channel from the mask is used.
     * @return An image with the opacity from the mask.
     */
    public static BufferedImage imageWithAlphaFromMask(BufferedImage image, BufferedImage mask) {
        final BufferedImage result = createBufferedImage(image.getWidth(), image.getHeight());
        final Graphics2D g2d = result.createGraphics();
        g2d.drawImage(image, 0, 0, null);
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_IN, 1.0F));
        g2d.drawImage(mask, 0, 0, null);
        g2d.dispose();
        return result;
    }
    
    /**
     * Creates a copy of an image with a black line around its shape, solid
     * against the shape and more transparent towards the outside.
     *
     * @param image The image, transparent around the shape.
     * @param width The width of the line, which the result is larger on
     *     all sides.
     * @return A new image.
     */
    public static BufferedImage createOutlinedImage(BufferedImage image, int width) {
        final int w = image.getWidth();
        final int h = image.getHeight();
        final BufferedImage result = createBufferedImage(w + 2 * width, h + 2 * width);
        for (int y = 0; y < result.getHeight(); y++) {
            for (int x = 0; x < result.getWidth(); x++) {
                double alpha = 0;
                for (int dy = -width; dy <= width; dy++) {
                    for (int dx = -width; dx <= width; dx++) {
                        final int sx = x + dx - width;
                        final int sy = y + dy - width;
                        final double distance = Math.sqrt(dx * dx + dy * dy);
                        if (sx < 0 || sy < 0 || sx >= w || sy >= h
                            || distance > width) continue;
                        final double strength = Math.min(1, 1 - (distance - 1) / width);
                        alpha = Math.max(alpha, (image.getRGB(sx, sy) >>> 24) * strength);
                    }
                }
                result.setRGB(x, y, (int)Math.round(alpha) << 24);
            }
        }
        final Graphics2D g = result.createGraphics();
        g.drawImage(image, width, width, null);
        g.dispose();
        return result;
    }

    public static BufferedImage createShadowedImage(BufferedImage image, int radius, float opacity) {

        if (radius <= 0) return image;

        final BufferedImage result = createShadow(image, radius, opacity);
        final Graphics2D g = result.createGraphics();
        g.drawImage(image, radius + 1, radius + 1, null);
        g.dispose();
        return result;
    }

    /**
     * Make only the soft shadow of an image.
     *
     * @param image The {@code BufferedImage} that casts it.
     * @param radius How far it reaches, at least 1.
     * @param opacity How dark it is, up to 1.
     * @return The shadow, with radius + 1 pixels more at each side.
     */
    public static BufferedImage createShadow(BufferedImage image, int radius, float opacity) {

        int padding = radius + 1;
        int width = image.getWidth() + 2 * padding;
        int height = image.getHeight() + 2 * padding;

        BufferedImage shadow = new BufferedImage(
                width, height, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = shadow.createGraphics();
        g.drawImage(image, padding, padding, null);
        g.setComposite(AlphaComposite.SrcIn.derive(opacity));
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, width, height);
        g.dispose();

        // Gaussian blur.
        int size = 2 * radius + 1;
        float[] weights = new float[size * size];
        double sigma = radius / 2.0;
        float sum = 0;

        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                float weight = (float) Math.exp(
                        -(x * x + y * y) / (2 * sigma * sigma));
                weights[(y + radius) * size + x + radius] = weight;
                sum += weight;
            }
        }

        for (int i = 0; i < weights.length; i++) {
            weights[i] /= sum;
        }

        return new ConvolveOp(
                new Kernel(size, size, weights)).filter(shadow, null);
    }

}
