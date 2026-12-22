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

package net.sf.freecol.common.resources;

import static net.sf.freecol.common.util.ImageUtils.createGrayscaleImage;
import static net.sf.freecol.common.util.ImageUtils.createResizedImage;
import static net.sf.freecol.common.util.ImageUtils.createQualityScaledImage;
import static net.sf.freecol.common.util.ImageUtils.wildcardDimension;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import net.sf.freecol.common.resources.Resource.Cleanable;


/**
 * A {@code Resource} wrapping an {@code Image}.
 * @see Resource
 */
public class ImageResource extends Resource implements Cleanable {

    private static final Logger logger = Logger.getLogger(ImageResource.class.getName());

    /**
     * Experimental flag for forcing lowest quality (for now using bitmask instead of
     * full transparency ... later perhaps also fewer colors.
     * 
     * We should make a separate class for image configurations if we keep this
     * longterm.
     */
    private static boolean forceLowestQuality = false;
    
    private volatile BufferedImage image = null;
    /** Header metadata is independent of decoded pixels and scaled-image caches. */
    private volatile Dimension imageSize;
    private volatile boolean imageSizeRead;
    private List<URI> alternativeLocators = null;
    private volatile List<AlternativeImage> deferredImages;
    private BufferedImage deferredImage;
    private URI deferredLocator;

    private static final class AlternativeImage {
        final URI uri;
        final int width, height;
        AlternativeImage(URI uri, int width, int height) {
            this.uri = uri; this.width = width; this.height = height;
        }
        long area() { return (long) width * height; }
    }

    private boolean hasAlternativeSizes() {
        return alternativeLocators != null && !alternativeLocators.isEmpty();
    }

    /** Read only dimensions up front; retain at most one decoded alternative. */
    private BufferedImage findPyramidImage(int width, int height) {
        return findPyramidImage(width, height, false);
    }

    private AlternativeImage findPyramidSource(int width, int height, boolean matchAspect) {
        List<AlternativeImage> sources = deferredImages;
        if (sources == null) synchronized (this) {
            sources = deferredImages;
            if (sources == null) {
                sources = new ArrayList<>();
                Dimension base = getImageSize();
                if (base == null) return null;
                sources.add(new AlternativeImage(getResourceLocator(), base.width, base.height));
                for (URI uri : alternativeLocators) {
                    Dimension size = readImageSize(uri);
                    if (size != null) sources.add(new AlternativeImage(uri, size.width, size.height));
                }
                sources.sort(Comparator.comparingLong(AlternativeImage::area));
                deferredImages = sources;
            }
        }
        double aspect = (double) width / height;
        double bestAspect = matchAspect ? sources.stream()
            .mapToDouble(candidate -> Math.abs((double) candidate.width / candidate.height - aspect))
            .min().orElse(0) : 0;
        AlternativeImage choice = sources.get(sources.size() - 1);
        for (AlternativeImage candidate : sources) {
            if (matchAspect && Math.abs((double) candidate.width / candidate.height - aspect) > bestAspect + 1e-9) continue;
            choice = candidate;
            if (candidate.width >= width && candidate.height >= height) break;
        }
        return choice;
    }

    private synchronized BufferedImage findPyramidImage(int width, int height, boolean matchAspect) {
        AlternativeImage choice = findPyramidSource(width, height, matchAspect);
        if (choice == null || choice.uri.equals(getResourceLocator())) return image;
        if (!choice.uri.equals(deferredLocator)) {
            deferredImage = loadImage(choice.uri);
            deferredLocator = choice.uri;
        }
        return deferredImage != null ? deferredImage : image;
    }
    private List<ImageResource> variations = new ArrayList<>();


    /**
     * Do not use directly.
     *
     * @param cachingKey The caching key.
     * @param resourceLocator The {@code URI} used when loading this resource.
     */
    public ImageResource(String cachingKey, URI resourceLocator) {
        super(cachingKey, resourceLocator);
    }

    /** Read only an image header; no pixel decode, scaling or graphics device. */
    private static Dimension readImageSize(URI uri) {
        try (InputStream input = uri.toURL().openStream();
             ImageInputStream stream = new MemoryCacheImageInputStream(input)) {
            java.util.Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                return new Dimension(reader.getWidth(0), reader.getHeight(0));
            } finally { reader.dispose(); }
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Failed reading image dimensions: " + uri, ex);
            return null;
        }
    }

    /**
     * Gets the logical base dimensions without loading the image's pixels.
     * Missing or unreadable base headers use the same alternate order as preload.
     * The returned Dimension is a copy; callers cannot mutate resource metadata.
     */
    public Dimension getImageSize() {
        BufferedImage decoded = image;
        if (decoded != null) return new Dimension(decoded.getWidth(), decoded.getHeight());
        if (!imageSizeRead) synchronized (this) {
            if (!imageSizeRead) {
                imageSize = readImageSize(getResourceLocator());
                if (imageSize == null && alternativeLocators != null) {
                    for (URI uri : alternativeLocators) {
                        imageSize = readImageSize(uri);
                        if (imageSize != null) break;
                    }
                }
                imageSizeRead = true;
            }
        }
        Dimension size = imageSize;
        return size == null ? null : new Dimension(size);
    }

    /**
     * Predict the dimensions of getScaledImage without decoding or caching pixels.
     * Use the same rounding, aspect fitting and alternate-size selection as drawing.
     */
    public Dimension getScaledImageSize(float scale) {
        Dimension base = getImageSize();
        if (base == null) return null;
        Dimension requested = new Dimension(Math.round(base.width * scale), Math.round(base.height * scale));
        Dimension result = wildcardDimension(requested, base);
        if (!result.equals(base) && hasAlternativeSizes()) {
            AlternativeImage source = findPyramidSource(result.width, result.height, false);
            if (source != null) result = wildcardDimension(requested, new Dimension(source.width, source.height));
        }
        return result;
    }


    /**
     * Adds another URI for loading a differently sized version of the image.
     * Only use before preload got called!
     *
     * @param uri The {@code URI} used when loading.
     */
    public synchronized void addAlternativeResourceLocator(URI uri) {
        if (this.alternativeLocators == null)
            this.alternativeLocators = new ArrayList<>();
        this.alternativeLocators.add(uri);
        imageSize = null;
        imageSizeRead = false;
        deferredImages = null;
    }
    
    public synchronized void addVariation(ImageResource imageResource) {
        this.variations.add(imageResource);
    }
    
    /**
     * Adds another URIs for loading a differently sized version of the image.
     * Only use before preload got called!
     *
     * @param uris A {@code List} of {@code URI}s used when loading.
     */
    public synchronized void addAlternativeResourceLocators(List<URI> uris) {
        if (this.alternativeLocators == null)
            this.alternativeLocators = new ArrayList<>();
        this.alternativeLocators.addAll(uris);
        imageSize = null;
        imageSizeRead = false;
        deferredImages = null;
    }

    /**
     * Gets the {@code Image} represented by this resource.
     *
     * @return The image in its original size and color.
     */
    public BufferedImage getImage() {
        if (this.image == null) {
            logger.finest("Preload not ready for " + getResourceLocator());
            preload();
        }
        return this.image;
    }
    
    public int getVariationNumberForSeed(int seed) {
        return variations.isEmpty() ? 0 : new Random(seed).nextInt(variations.size() + 1);
    }
    
    public int getVariationNumberForTick(long ticks) {
        return (int) (ticks % (variations.size() + 1));
    }
    
    public int getNumberOfVariations() {
        return variations.size() + 1;
    }
    
    public ImageResource getVariation(int variationNumber) {
        if (variations.isEmpty()) {
            return this;
        }
        
        if (variationNumber >= variations.size()) {
            return this;
        }
        return variations.get(variationNumber);
    }
    
    
    /**
     * Gets the image using the specified dimension and choice of grayscale.
     * 
     * @param variation The image variation.
     * @param d The {@code Dimension} of the requested image.
     * @param grayscale If true return a grayscale image.
     * @return The scaled {@code BufferedImage}.
     */
    public BufferedImage getImage(int variation, Dimension d, boolean grayscale) {
        return (grayscale) ? getVariation(variation).getGrayscaleImage(d) : getVariation(variation).getColorImage(d);
    }
    
    /**
     * Gets the image using the specified dimension and choice of grayscale.
     * 
     * @param d The {@code Dimension} of the requested image.
     * @param grayscale If true return a grayscale image.
     * @return The scaled {@code BufferedImage}.
     */
    public BufferedImage getImage(Dimension d, boolean grayscale) {
        return (grayscale) ? getGrayscaleImage(d) : getColorImage(d);
    }

    /**
     * Returns an image that has been forcefully scaled to the given size.
     * 
     * @param size The {@code Dimension} of the requested image.
     * @return The {@code BufferedImage} with the exact dimension. When there
     *      are alternative sizes, the image with the closest aspect ratio is
     *      chosen to get the least amount distortion possible. 
     */
    public BufferedImage getSizedImageIgnoringProportions(Dimension size) {
        BufferedImage img = getImage();
        if (img == null) {
            return null;
        }
        if (size.width == img.getWidth() && size.height == img.getHeight()) {
            return img;
        }
        if (hasAlternativeSizes()) {
            return createResizedImage(findPyramidImage(size.width, size.height, true), size.width, size.height, true);
        }
        return createResizedImage(img, size.width, size.height, true);
    }

    /**
     * Gets the image using the specified dimension.
     *
     * Rescaling will be performed if necessary.
     * 
     * @param siz The {@code Dimension} of the requested image.
     * @return The {@code BufferedImage} with the required dimension.
     */
    private BufferedImage getColorImage(Dimension siz) {
        BufferedImage img = getImage();
        if (img == null) return null; // Preload failed
        int w = img.getWidth();
        int h = img.getHeight();
        Dimension dNew = wildcardDimension(siz, new Dimension(w, h));
        int wNew = dNew.width, hNew = dNew.height;
        if (wNew == w && hNew == h) return finishTerrainImage(img);

        if (hasAlternativeSizes()) {
            img = findPyramidImage(wNew, hNew);
            dNew = wildcardDimension(siz, new Dimension(img.getWidth(), img.getHeight()));
            wNew = dNew.width; hNew = dNew.height;
            if (wNew == img.getWidth() && hNew == img.getHeight()) return finishTerrainImage(img);
        }

        /*
         * Tileable images should not be scaled with interpolation, as this will produce
         * partially transparent pixels. These pixels will overlap and make visible
         * seams when tiling images.
         * 
         * Do NOT use:
         *  // Directly scaling to less than half size would ignore some pixels.
         *  // Prevent that by halving the base image size as often as needed.
         *  while (wNew*2 <= w && hNew*2 <= h) {
         *      img = createHalvedImage(img);
         *      w = img.getWidth();
         *      h = img.getHeight();
         *  }
         */

        // Do a final resize
        if (wNew != img.getWidth() || hNew != img.getHeight()) {
            boolean featheredMask = getImagePath().contains("/terrain_masks/")
                && !getImagePath().endsWith("/mask-center.png");
            if (!featheredMask && isSmoothlyScalable()) {
                // Pictures, units, buildings, interface art: shrink and
                // enlarge smoothly (2026-12-14).  Map tiles keep the old
                // way: interpolation would leave seams between tiles.
                img = createQualityScaledImage(img, wNew, hNew);
            } else {
                img = createResizedImage(img, wNew, hNew, featheredMask);
            }
            if (featheredMask) clipTerrainMask(img);
        }
        return finishTerrainImage(img);
    }

    /**
     * May this image be shrunk smoothly?  Not the tiles of the map
     * (terrain, forests, rivers, roads, ...): interpolated edges would
     * show seams between neighbouring tiles.
     *
     * @return True for pictures, units, buildings and interface art.
     */
    private boolean isSmoothlyScalable() {
        final String path = getImagePath().replace('\\', '/');
        return !path.contains("/graphics/map/")
            && !ImageResource.isForceLowestQuality();
    }

    /** Native/pyramid sizes need the same diamond partition as resized images. */
    private BufferedImage finishTerrainImage(BufferedImage img) {
        String imagePath = getImagePath();
        if ((imagePath.contains("/graphics/map/terrain/")
                && imagePath.substring(imagePath.lastIndexOf('/') + 1).matches("center[0-9]+\\.png"))
                || imagePath.endsWith("/terrain_masks/mask-center.png")) {
            img = closeTerrainSeams(img);
        }
        return img;
    }

    private String getImagePath() {
        URI uri = getResourceLocator();
        return uri.getPath() != null ? uri.getPath() : uri.getSchemeSpecificPart();
    }

    /** Interpolation may feather the inner transition, never its outer footprint. */
    private static void clipTerrainMask(BufferedImage image) {
        int width = image.getWidth(), height = image.getHeight();
        if (width != height * 2 || width % 4 != 0) return;
        for (int y = 0; y < height; y++) {
            int inset = width / 2 - (2 * Math.min(y, height - 1 - y) + 1);
            for (int x = 0; x < inset; x++) image.setRGB(x, y, 0);
            for (int x = width - inset; x < width; x++) image.setRGB(x, y, 0);
        }
    }

    /** Restore the exact pixel partition of an isometric diamond after resizing. */
    private static BufferedImage closeTerrainSeams(BufferedImage source) {
        int width = source.getWidth(), height = source.getHeight();
        if (width != height * 2 || width % 4 != 0) return source;
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        // Convert PNG raster/color models once, rather than for every pixel read/write.
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        int[] output = new int[pixels.length];
        int centerColor = pixels[(height / 2) * width + width / 2];
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int first = 0, last = width - 1;
            while (first < width && (pixels[row + first] >>> 24) == 0) first++;
            while (last >= 0 && (pixels[row + last] >>> 24) == 0) last--;
            int inset = width / 2 - (2 * Math.min(y, height - 1 - y) + 1);
            for (int x = inset; x < width - inset; x++) {
                int color = pixels[row + x];
                if ((color >>> 24) == 0) {
                    color = first <= last ? pixels[row + Math.max(first, Math.min(last, x))] : centerColor;
                }
                output[row + x] = color | 0xff000000;
            }
        }
        // Keep the result's raster trackable for managed/accelerated Java2D copies.
        result.setRGB(0, 0, width, height, output, 0, width);
        return result;
    }

    /**
     * Gets a grayscale version of the image of the given size.
     * 
     * @param siz The {@code Dimension} of the requested image.
     * @return The {@code BufferedImage}.
     */
    private BufferedImage getGrayscaleImage(Dimension siz) {
        final BufferedImage img = getColorImage(siz); // Get the scaled image
        return createGrayscaleImage(img);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public synchronized void preload() {
        if (this.image == null) {
            this.image = loadImage(getResourceLocator());
            if (this.image == null && alternativeLocators != null) {
                for (URI uri : alternativeLocators) {
                    this.image = loadImage(uri);
                    if (this.image != null) break;
                }
            }
            // Variations and detailed sizes are decoded on demand, not before the menu opens.
        }
    }

    /**
     * Load an image from a URI.
     *
     * @param uri The {@code URI} to load from.
     * @return The loaded {@code BufferedImage}, or null on error.
     */
    private static BufferedImage loadImage(URI uri) {
        try {
            URL url = uri.toURL();
            BufferedImage image;
            // Avoid an ImageIO temporary disk file for every PNG, including zip entries.
            try (InputStream input = url.openStream();
                 ImageInputStream stream = new MemoryCacheImageInputStream(input)) {
                java.util.Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) {
                    image = null;
                } else {
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(stream);
                        image = reader.read(0);
                    } finally { reader.dispose(); }
                }
            }
            
            if (image == null) {
                logger.log(Level.WARNING, "Failed to read image from: " + uri);
                return null;
            }

            
            if (canUseBitmask(uri)) {
                final BufferedImage compatibleImage = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration()
                        .createCompatibleImage(image.getWidth(), image.getHeight(), Transparency.BITMASK);
                final Graphics2D g = compatibleImage.createGraphics();
                g.drawImage(image, 0, 0, null);
                g.dispose();
                return compatibleImage;
            } else {
                return image;
            }

        } catch (IOException ioe) {
            logger.log(Level.WARNING, "Exception to loading image from: "
                + uri, ioe);
        }
        return null;
    }

    @Override
    public synchronized void clean() {
        image = null;
        imageSize = null;
        imageSizeRead = false;
        deferredImages = null;
        deferredImage = null;
        deferredLocator = null;
        if (variations != null) {
            variations.stream().forEach(v -> v.clean());
        }
    }

    private static boolean canUseBitmask(URI uri) {
        /* TODO: Better method for determining images that can use a bitmask. */
        return forceLowestQuality || uri.toString().contains("center") && !uri.toString().contains("mask");
    }
    
    public static final void forceLowestQuality(boolean forceLowestQuality) {
        // Deactive for testing:
        //ImageResource.forceLowestQuality = forceLowestQuality;
    }
    
    public static final boolean isForceLowestQuality() {
        return forceLowestQuality;
    }
}
