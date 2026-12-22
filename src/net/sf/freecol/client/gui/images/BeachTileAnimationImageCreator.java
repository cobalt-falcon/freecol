package net.sf.freecol.client.gui.images;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

/**
 * Class for generating the combined animated image for ocean and beach
 * based on ocean image masks.
 */
public final class BeachTileAnimationImageCreator {

    private final ImageLibrary lib;
    private final ImageCache imageCache;
    
    public BeachTileAnimationImageCreator(ImageLibrary lib, ImageCache imageCache) {
        this.lib = lib;
        this.imageCache = imageCache;
    }
    
    
    /**
     * Gets the combined animated image for ocean and beach.
     * 
     * @param type The tile type.
     * @param directionsWithLand All directions where there are neighbouring land tiles. 
     * @param ticks The number of ticks to get the correct animation frame.
     * @return A cached, genereated image.
     */
    public BufferedImage getAnimatedScaledWaterAndBeachTerrainImage(TileType type, List<Direction> directionsWithLand, long ticks) {
        return getBeachImage(type, directionsWithLand, ticks, 0);
    }

    /** Sparse coordinate-stable decoration, with only three cached coast choices. */
    public BufferedImage getAnimatedScaledWaterAndBeachTerrainImage(TileType type, List<Direction> directionsWithLand, long ticks, int x, int y) {
        int seed = ImageLibrary.variationSeedUsing(x, y);
        seed ^= seed >>> 16;
        seed *= 0x7feb352d;
        seed ^= seed >>> 15;
        final int choice = Math.floorMod(seed, 16);
        return getBeachImage(type, directionsWithLand, ticks, choice < 2 ? choice + 1 : 0);
    }

    private BufferedImage getBeachImage(TileType type, List<Direction> directionsWithLand, long ticks, int rockVariant) {
        final ImageResource beachCenterImageResource = ImageLibrary.getBeachCenterImageResource();
        if (beachCenterImageResource == null) {
            return null;
        }
        
        final String beachVariationKey = determineDirectionCombinationKey(directionsWithLand);
        
        final ImageResource oceanImageResource = ImageCache.getImageResource(ImageLibrary.getTerrainImageKey(type));
        final int oceanVariationNumber = oceanImageResource.getVariationNumberForTick(ticks);
        
        final String generatedKey = oceanImageResource.getCachingKey() + ".beach." + beachVariationKey + ".rocks" + rockVariant + "$gen";
        final BufferedImage result = imageCache.getCachedImageOrGenerate(generatedKey, lib.getTileSize(), false, oceanVariationNumber, () -> {
            final BufferedImage oceanImage = lib.getAnimatedScaledTerrainImage(type, ticks);
            final String beachMaskKey = "image.mask.beach." + beachVariationKey;
            final BufferedImage beachMaskImage = this.imageCache.getSizedImage(beachMaskKey, lib.getTileSize(), false);
            final BufferedImage beachImage = imageCache.getCachedImage(beachCenterImageResource, lib.getTileSize(), false, 0);
            final BufferedImage tileMask = lib.getTerrainMask(null);
            final ImageResource foamResource = ResourceManager.getImageResource("image.tile.model.tile.beach.foam", false);
            final BufferedImage foamImage = foamResource == null ? null
                : imageCache.getCachedImage(foamResource, lib.getTileSize(), false, 0);
            
            final BufferedImage image = generateImage(beachImage, oceanImage, oceanVariationNumber, beachMaskImage, tileMask, foamImage);
            if (rockVariant != 0) addRocks(image, beachMaskImage, tileMask, beachVariationKey, rockVariant);
            return image;
        });
        
        return result;
    }

    /** Put a small painted rock at a safe water-side shoreline point, once on a cache miss. */
    private void addRocks(BufferedImage image, BufferedImage coast, BufferedImage footprint, String shape, int variant) {
        final ImageResource resource = ResourceManager.getImageResource("image.tile.model.tile.beach.rocks", false);
        if (resource == null) return;
        final int w = Math.max(4, Math.round(image.getWidth() * 14f / 128));
        final int h = Math.max(3, Math.round(w * 0.75f));
        final BufferedImage rock = imageCache.getCachedImage(resource, new Dimension(w, h), false,
            (variant - 1) % resource.getNumberOfVariations());
        final Random random = new Random(shape.hashCode() * 31L + variant * 977L);
        // Select in fixed logical coordinates so zooming cannot move the rocks.
        final BufferedImage logicalMask = imageCache.getSizedImage("image.mask.beach." + shape, new Dimension(128, 64), false);
        int chosenX = -1, chosenY = -1, candidates = 0;
        for (int y = 13; y < 62; y++) {
            for (int x = 14; x < 114; x++) {
                final int alpha = logicalMask.getRGB(x, y) >>> 24;
                if (alpha < 184 || alpha > 230) continue;
                final int topInset = 64 - (2 * Math.min(y - 12, 63 - (y - 12)) + 1);
                final int bottomInset = 64 - (2 * Math.min(y + 1, 63 - (y + 1)) + 1);
                if (x - 9 < Math.max(topInset, bottomInset) || x + 9 >= 128 - Math.max(topInset, bottomInset)) continue;
                if (random.nextInt(++candidates) == 0) { chosenX = x; chosenY = y; }
            }
        }
        if (chosenX >= 0) {
            final Graphics2D g = image.createGraphics();
            g.drawImage(rock, Math.round(chosenX * image.getWidth() / 128f) - w / 2,
                Math.round(chosenY * image.getHeight() / 64f) - h, null);
            g.dispose();
        }
    }
    
    /**
     * Generates the image.
     * 
     * @param beachImage The beach center tile image.
     * @param oceanImage The ocean image to use.
     * @param oceanImageVariationNumber The variation number of the
     *      ocean image given above.
     * @param beachMaskImage A mask to be applied to the ocean image in
     *      order to make the beach visible below the ocean.
     * @param tileMask A center tile mask. This is used to ensure that
     *      no pixels are out of bounds of the base tile.
     * @param foamImage Optional painted foam flecks, confined to the waterline.
     * @return A base tile image fitting inside the standard "diamond".
     */
    private static BufferedImage generateImage(BufferedImage beachImage,
            BufferedImage oceanImage,
            int oceanImageVariationNumber,
            BufferedImage beachMaskImage,
            BufferedImage tileMask,
            BufferedImage foamImage) {
        final int width = oceanImage.getWidth();
        final int height = oceanImage.getHeight();
        
        if (beachImage.getWidth() != width || beachImage.getHeight() != height) {
            throw new IllegalArgumentException("All images should be of the same size.");
        }
        if (beachMaskImage.getWidth() != width || beachMaskImage.getHeight() != height) {
            throw new IllegalArgumentException("All images should be of the same size.");
        }
        if (tileMask.getWidth() != width || tileMask.getHeight() != height) {
            throw new IllegalArgumentException("All images should be of the same size.");
        }

        final float extraOcean = 0.05f;
        
        final float alpha;
        if (oceanImageVariationNumber <= 10) {
            alpha = extraOcean * oceanImageVariationNumber;
        } else {
            alpha = extraOcean * 10 - extraOcean * (oceanImageVariationNumber - 10);
        }
        
        // Generated once per cached coast shape/size/frame, never per map draw.
        // Keep the masks and their coverage intact; add wet sand and restrained
        // painted surf only inside the existing shore transition.
        final int[] sand = beachImage.getRGB(0, 0, width, height, null, 0, width);
        final int[] water = oceanImage.getRGB(0, 0, width, height, null, 0, width);
        final int[] coast = beachMaskImage.getRGB(0, 0, width, height, null, 0, width);
        final int[] footprint = tileMask.getRGB(0, 0, width, height, null, 0, width);
        final int[] foam = foamImage == null ? null
            : foamImage.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < sand.length; i++) {
            final int coverage = footprint[i] >>> 24;
            if (coverage == 0) {
                sand[i] = 0;
                continue;
            }
            final float shore = (coast[i] >>> 24) / 255f;
            final float edge = Math.max(0f, Math.min(1f, (shore - 0.40f) / 0.24f));
            final float waterCoverage = edge * edge * (3f - 2f * edge);
            final float ocean = waterCoverage + alpha * waterCoverage * (1f - waterCoverage);
            final float wet = Math.min(1f, shore * 2.2f);
            // A narrow broken light line, not a continuous white coastal ribbon.
            final float band = Math.max(0f, 1f - Math.abs(shore - 0.64f) / 0.06f);
            final float surf = foam == null ? 0f : band * (foam[i] >>> 24) / 255f * 0.85f;
            int color = coverage << 24;
            for (int channel = 0; channel < 3; channel++) {
                final int shift = 16 - channel * 8;
                final float shade = channel == 0 ? 0.28f : channel == 1 ? 0.18f : 0.055f;
                final float dry = ((sand[i] >>> shift) & 255) * (1f - wet * shade);
                final float sea = (water[i] >>> shift) & 255;
                final float mixed = dry * (1f - ocean) + sea * ocean;
                final int fleck = foam == null ? 0 : (foam[i] >>> shift) & 255;
                final int value = Math.max(0, Math.min(255, Math.round(mixed * (1f - surf) + fleck * surf)));
                color |= value << shift;
            }
            sand[i] = color;
        }
        final BufferedImage resultImage = ImageUtils.createBufferedImage(width, height);
        resultImage.setRGB(0, 0, width, height, sand, 0, width);
        return resultImage;
    }
    
    /**
     * Returns a string representing the {@code directions} given.
     * @param directions The directions that should be included
     * @return The directions in lowercase, ordered alphabetically and
     *      combined with "_". Corners that are a part of a longSide is
     *      not included in the returned {@code String}.
     */
    private String determineDirectionCombinationKey(List<Direction> directions) {
        final Optional<String> neighboursPre = directions.stream()
                .filter(d -> Direction.longSides.contains(d))
                .map(d -> d.toString().toLowerCase())
                .sorted()
                .reduce((a, b) -> a + "_" + b);
        
        /*
         * We need to remove some of the combinations where the corners are
         * included in the edges. This is done in order to reduce the number
         * of possible images -- although it would look nicer to have special
         * graphics for these cases as well.
         */
        final String beachVariationKey = directions.stream()
                .filter(d -> Direction.longSides.contains(d)
                        || neighboursPre.isEmpty()
                        || !neighboursPre.get().contains(d.toString().toLowerCase()))
                .map(d -> d.toString().toLowerCase())
                .sorted()
                .reduce((a, b) -> a + "_" + b).get();
        
        return beachVariationKey;
    }
}
