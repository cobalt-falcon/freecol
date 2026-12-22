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

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.SoftReference;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import net.sf.freecol.FreeCol;


/**
 * Wrapper around ResourceManager for caching image resources.
 */
public class ImageCache {

    private static final Logger logger = Logger.getLogger(ImageCache.class.getName());

    private static final boolean DEBUG_PRINT_CACHE_SIZES_TO_STDOUT = false;
    
    public static final String REPLACEMENT_IMAGE = "image.miscicon.delete";

    /** A cache of scaled (and possibly greyed) images. */
    private final Map<Long, BufferedImage> cache;
    private final Map<Long, CacheSoftReference<Long, BufferedImage>> lowPriorityCache;
    private final ReferenceQueue<BufferedImage> lowPriorityCacheReferenceQueue = new ReferenceQueue<>();
    // Keep useful zoom levels without retaining an unbounded history of wheel sizes.
    private final long cacheLimit = Math.min(128L << 20, Runtime.getRuntime().maxMemory() / 8);
    private final long lowPriorityCacheLimit = Math.min(64L << 20, Runtime.getRuntime().maxMemory() / 16);
    
    private long cacheSize = 0;
    private long lowPriorityCacheSize = 0;
    private long generation;

    /** A resource/cache revision captured before a preparation pipeline starts. */
    public static final class Generation {
        private final ImageCache owner;
        private final long cache, resources;
        private Generation(ImageCache owner, long cache, long resources) {
            this.owner = owner; this.cache = cache; this.resources = resources;
        }
    }

    public synchronized Generation captureGeneration() {
        return new Generation(this, generation, ResourceManager.getResourceVersion());
    }

    public synchronized boolean isCurrent(Generation token) {
        return token.owner == this && token.cache == generation
            && token.resources == ResourceManager.getResourceVersion();
    }

    /** A fixed-size, nonblocking image result. Visible views retain their ready image. */
    public final class PreparedImage {
        private final Generation token;
        private final Dimension size;
        private final CompletableFuture<BufferedImage> result;
        private BufferedImage empty;
        private PreparedImage(Generation token, Dimension size, CompletableFuture<BufferedImage> result) {
            this.token = token; this.size = new Dimension(size); this.result = result;
        }
        public Dimension getSize() { return new Dimension(size); }
        public boolean isCurrent() { return ImageCache.this.isCurrent(token); }
        public boolean isReady() { return result.isDone() && !result.isCompletedExceptionally(); }
        public CompletableFuture<BufferedImage> completion() { return result; }
        public BufferedImage getImage() {
            try {
                BufferedImage ready = result.getNow(null);
                if (ready != null) return ready;
            } catch (CompletionException | java.util.concurrent.CancellationException ignored) {}
            if (empty == null) empty = new BufferedImage(Math.max(1, size.width), Math.max(1, size.height), BufferedImage.TYPE_INT_ARGB);
            return empty;
        }
    }


    /**
     * Initialize this image cache.
     */
    public ImageCache() {
        this.cache = new LinkedHashMap<>(64, .75f, true);
        this.lowPriorityCache = new LinkedHashMap<>(64, .75f, true);
    }


    /**
     * Get an image resource by key from the resource manager.
     *
     * Fall back to a replacement image on failure.  Failure to find
     * that is fatal.  Image resource failure has already been logged.
     *
     * @param key The key to look up.
     * @return The {@code ImageResource} found.
     */
    public static ImageResource getImageResource(final String key) {
        ImageResource r = ResourceManager.getImageResource(key, false);
        if (r == null) {
            r = ResourceManager.getImageResource(REPLACEMENT_IMAGE, false);
            if (r == null) {
                FreeCol.fatal(logger, "Replacement image not found: "
                    + REPLACEMENT_IMAGE);
            }
        }
        return r;
    }

    /**
     * Hash function for images.
     *
     * We accept the standard 32-bit int hashCode of the key, and
     * or it with 12 bits of the width and height, 6 bits for variations and
     * one more bit for the grayscale boolean.
     *
     * @param key The image key.
     * @param size The size of the image.
     * @param grayscale True if grayscale.
     * @param variation The image variation.
     * @return A unique hash of these parameters.
     */
    public static long imageHash(final String key, final Dimension size,
                                 final boolean grayscale, final int variation) {
        if (variation >= 64) {
            throw new IllegalStateException("Update formula below in order to support more variations.");
        }
        if (size.width >= 4096) {
            throw new IllegalStateException("Update formula below in order to support larger image width.");
        }
        if (size.height >= 4096) {
            throw new IllegalStateException("Update formula below in order to support larger image heights.");
        }
        return (key.hashCode() & 0xFFFFFFFFL)
            ^ ((size.width & 0x7FFFL) << 32)
            ^ ((size.height & 0x7FFFL) << 44)
            ^ (variation << 56)
            ^ ((grayscale) ? (0x1L << 62) : 0L)
            + variation;
    }

    /**
     * Get an image, checking first if it is in the cache.
     *
     * All requests for scaled images come through here, so this is
     * where to maintain the image cache.
     *
     * @param ir The {@code ImageResource} to load from.
     * @param size The size of the requested image.
     *     Rescaling will be performed if necessary.
     * @param grayscale If true return a grayscale image.
     * @param variation The image variation.
     * @return The image identified by {@code resource}.
     */
    public BufferedImage getCachedImage(final ImageResource ir,
                                         final Dimension size,
                                         final boolean grayscale,
                                         final int variation) {
        return getCachedImage(ir, size, grayscale, variation, captureGeneration());
    }

    public BufferedImage getCachedImage(final ImageResource ir, final Dimension size,
            final boolean grayscale, final int variation, Generation token) {
        if (!isCurrent(token)) return null;

        final long cacheKey = imageHash(ir.getCachingKey(), size, grayscale, variation);
        final BufferedImage cached = searchCaches(cacheKey);
        if (cached != null) {
            return cached;
        }

        BufferedImage image = ir.getImage(variation, size, grayscale);
        synchronized (this) { if (isCurrent(token)) placeImageInCache(cacheKey, image); }
        return image;
    }
    
    public BufferedImage getCachedImageOrGenerate(final String key,
            final Dimension size,
            final boolean grayscale,
            final int variation,
            Callable<BufferedImage> imageCreator) {
        return getCachedImageOrGenerate(key, size, grayscale, variation, imageCreator, captureGeneration());
    }

    public BufferedImage getCachedImageOrGenerate(final String key, final Dimension size,
            final boolean grayscale, final int variation, Callable<BufferedImage> imageCreator,
            Generation token) {
        if (!isCurrent(token)) return null;
        
        final long cacheKey = imageHash(key, size, grayscale, variation);
        final BufferedImage cached = searchCaches(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        try {
            final BufferedImage image = imageCreator.call();
            if (image == null) return null;
            synchronized (this) { if (isCurrent(token)) placeImageInLowPriorityCache(cacheKey, image); }
            return image;
        } catch (Exception e) {
            logger.log(Level.WARNING, "Exception while producing image", e);
            return null;
        }
    }
    
    private synchronized BufferedImage searchCaches(long cacheKey) {
        drainClearedReferences();
        BufferedImage image = this.cache.get(cacheKey);
        if (image != null) {
            return image;
        }
        image = getFromLowPriorityCache(cacheKey);
        if (image != null) {
            return image;
        }
        return null;
    }
    
    private BufferedImage getFromLowPriorityCache(long cacheKey) {
        final SoftReference<BufferedImage> ref = this.lowPriorityCache.get(cacheKey);
        return (ref != null) ? ref.get() : null;
    }
    
    private synchronized void placeImageInCache(long hashKey, BufferedImage image) {
        if (image == null) return;
        BufferedImage previous = cache.put(hashKey, image);
        cacheSize += imageBytes(image) - (previous == null ? 0 : imageBytes(previous));
        Iterator<BufferedImage> entries = cache.values().iterator();
        while (cacheSize > cacheLimit && entries.hasNext()) {
            cacheSize -= imageBytes(entries.next());
            entries.remove();
        }
        debugPrintCacheSizes();
    }

    private synchronized void placeImageInLowPriorityCache(long hashKey, BufferedImage image) {
        if (image == null) return;
        drainClearedReferences();
        long size = imageBytes(image);
        CacheSoftReference<Long, BufferedImage> previous = lowPriorityCache.put(hashKey,
            new CacheSoftReference<>(hashKey, size, image, lowPriorityCacheReferenceQueue));
        lowPriorityCacheSize += size - (previous == null ? 0 : previous.getSize());
        Iterator<CacheSoftReference<Long, BufferedImage>> entries = lowPriorityCache.values().iterator();
        while (lowPriorityCacheSize > lowPriorityCacheLimit && entries.hasNext()) {
            lowPriorityCacheSize -= entries.next().getSize();
            entries.remove();
        }
        debugPrintCacheSizes();
    }

    private static long imageBytes(BufferedImage image) {
        return (long) image.getWidth() * image.getHeight() * 4;
    }

    /** No permanent thread per cache; stale references are drained when the cache is used. */
    private void drainClearedReferences() {
        CacheSoftReference<?, ?> reference;
        while ((reference = (CacheSoftReference<?, ?>) lowPriorityCacheReferenceQueue.poll()) != null) {
            if (lowPriorityCache.remove(reference.getKey(), reference)) {
                lowPriorityCacheSize -= reference.getSize();
            }
        }
    }

    private void debugPrintCacheSizes() {
        if (DEBUG_PRINT_CACHE_SIZES_TO_STDOUT) {
            System.out.format("Cache: %4sMB   Low priority cache: %4sMB\n", Math.round(cacheSize / (1024 * 1024)), Math.round(lowPriorityCacheSize / (1024 * 1024)));
        }
    }

    // Public interface

    /** Dimensions for layout, without loading or inserting any pixel images. */
    public Dimension getScaledImageSize(final String key, final float scale) {
        return getImageResource(key).getScaledImageSize(scale);
    }

    private static Dimension scaledRequest(ImageResource resource, float scale) {
        Dimension base = resource.getImageSize();
        return base == null ? null : new Dimension(Math.round(base.width * scale), Math.round(base.height * scale));
    }

    /** Synchronous worker implementation using a captured resource, never the live model. */
    public BufferedImage getScaledImage(ImageResource resource, float scale, boolean grayscale, Generation token) {
        Dimension requested = scaledRequest(resource, scale);
        resource.getScaledImageSize(scale); // Publish metadata before entering a pixel-decode lock.
        return requested == null ? null : getCachedImage(resource, requested, grayscale, 0, token);
    }

    private Object preparationKey(Object request, Generation token) {
        return Arrays.asList(this, token.cache, token.resources, request);
    }

    private CompletableFuture<BufferedImage> prepareScaled(ImageResource resource, float scale,
            boolean grayscale, int priority, Generation token) {
        return ImagePreparationService.shared().submit(
            preparationKey(Arrays.asList("scaled", resource, scale, grayscale), token), priority,
            () -> isCurrent(token), () -> {
                BufferedImage image = getScaledImage(resource, scale, grayscale, token);
                if (image == null) throw new IllegalStateException("Image preparation failed: " + resource.getResourceLocator());
                return image;
            });
    }

    /** Queue useful work without reading headers or pixels on the requesting thread. */
    public CompletableFuture<BufferedImage> prepareScaledImage(String key, float scale, boolean grayscale) {
        Generation token = captureGeneration();
        return prepareScaled(getImageResource(key), scale, grayscale, ImagePreparationService.PREFETCH, token);
    }

    public void prepareImageMetadata(String key, float scale) {
        Generation token = captureGeneration(); ImageResource resource = getImageResource(key);
        ImagePreparationService.shared().submit(preparationKey(Arrays.asList("metadata", resource, scale), token),
            ImagePreparationService.PREFETCH, () -> isCurrent(token), () -> resource.getScaledImageSize(scale));
    }

    /** Ask for a visible image; an unfinished result reserves its exact footprint. */
    public PreparedImage requestScaledImage(String key, float scale, boolean grayscale) {
        Generation token = captureGeneration(); ImageResource resource = getImageResource(key);
        Dimension requested = scaledRequest(resource, scale);
        BufferedImage ready = requested == null ? null : searchCaches(imageHash(resource.getCachingKey(), requested, grayscale, 0));
        if (ready != null) return new PreparedImage(token, new Dimension(ready.getWidth(), ready.getHeight()), CompletableFuture.completedFuture(ready));
        Dimension size = resource.getScaledImageSize(scale);
        if (size == null) size = new Dimension(1, 1);
        return new PreparedImage(token, size, prepareScaled(resource, scale, grayscale, ImagePreparationService.VISIBLE, token));
    }

    /** Shared preparation also supports pure derived images such as construction previews. */
    public PreparedImage requestGeneratedImage(String key, Dimension size, Function<Generation, BufferedImage> factory) {
        Generation token = captureGeneration(); Dimension target = new Dimension(size);
        BufferedImage ready = searchCaches(imageHash(key, target, false, 0));
        if (ready != null) return new PreparedImage(token, target, CompletableFuture.completedFuture(ready));
        CompletableFuture<BufferedImage> future = prepareGeneratedImage(key, target, factory, ImagePreparationService.VISIBLE, token);
        return new PreparedImage(token, target, future);
    }

    public void prepareGeneratedImage(String key, Dimension size, Function<Generation, BufferedImage> factory) {
        prepareGeneratedImage(key, new Dimension(size), factory, ImagePreparationService.PREFETCH, captureGeneration());
    }

    private CompletableFuture<BufferedImage> prepareGeneratedImage(String key, Dimension size,
            Function<Generation, BufferedImage> factory, int priority, Generation token) {
        return ImagePreparationService.shared().submit(preparationKey(Arrays.asList("generated", key, size.width, size.height), token),
            priority, () -> isCurrent(token), () -> {
                BufferedImage image = getCachedImageOrGenerate(key, size, false, 0, () -> factory.apply(token), token);
                if (image == null) throw new IllegalStateException("Derived image preparation failed: " + key);
                return image;
            });
    }

    /**
     * Get the image specified by the given name, scale and grayscale.
     *
     * @param key The name of the resource to return.
     * @param scale A scaling to apply to the base image size.
     * @param grayscale If true return a grayscale image.
     * @return The image found.
     */
    public BufferedImage getScaledImage(final String key,
                                        final float scale,
                                        boolean grayscale) {
        final Generation token = captureGeneration();
        final ImageResource ir = getImageResource(key);
        final BufferedImage image = ir.getImage();
        // Shortcut trivial cases
        if (image == null) return null;

        Dimension d = new Dimension(Math.round(image.getWidth() * scale),
                                    Math.round(image.getHeight() * scale));
        return getCachedImage(ir, d, grayscale, 0, token);
    }

    /**
     * Get the image specified by the given name, size and grayscale.
     *
     * Please, avoid using too many different sizes!
     * For each is a scaled image cached here for a long time,
     * which wastes memory if you are not careful.
     *
     * @param key The name of the resource to return.
     * @param size The size of the requested image.
     * @param grayscale If true return a grayscale image.
     * @return The image found.
     */
    public BufferedImage getSizedImage(final String key,
                                       final Dimension size,
                                       final boolean grayscale) {
        return getSizedImage(key, size, grayscale, 0);
    }
    
    /**
     * Get the image specified by the given name, size and grayscale.
     *
     * Please, avoid using too many different sizes!
     * For each is a scaled image cached here for a long time,
     * which wastes memory if you are not careful.
     *
     * @param key The name of the resource to return.
     * @param size The size of the requested image.
     * @param grayscale If true return a grayscale image.
     * @param seed A seed used for getting the same "random" picture every
     *      time.
     * @return The image found.
     */
    public BufferedImage getSizedImage(final String key,
                                       final Dimension size,
                                       final boolean grayscale,
                                       final int seed) {
        final ImageResource ir = getImageResource(key);
        return getCachedImage(ir, size, grayscale, ir.getVariationNumberForSeed(seed));
    }

    /**
     * Clear this cache.
     */
    public synchronized void clear() {
        generation++;
        this.cache.clear();
        this.cacheSize = 0;
        
        clearLowPriorityCache();
    }
    
    public synchronized void clearLowPriorityCache() {
        this.lowPriorityCache.clear();
        this.lowPriorityCacheSize = 0;
    }
    
    private final class CacheSoftReference<K, V> extends SoftReference<V> {
        
        private final K key;
        private final long size;
        
        public CacheSoftReference(K key, long size, V referent, ReferenceQueue<? super V> q) {
            super(referent, q);
            this.key = key;
            this.size = size;
        }
        
        public K getKey() {
            return key;
        }
        
        public long getSize() {
            return size;
        }
    }
}
