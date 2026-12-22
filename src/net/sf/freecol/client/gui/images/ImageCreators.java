package net.sf.freecol.client.gui.images;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.resources.ImageCache;

/**
 * Lists the image creators that can be used by {@link ImageLibrary} to
 * dynamically generate images.
 */
public final class ImageCreators {

    private final BaseTileTransitionImageCreator baseTileTransitionImageCreator;
    private final BeachTileAnimationImageCreator beachTileAnimationImageCreator;
    private final CoastalTerrainImageCreator coastalTerrainImageCreator;
    private final RiverAnimationImageCreator riverAnimationImageCreator;
    private final DeltaAnimationImageCreator deltaAnimationImageCreator;
    private final ColorizedImageCreator colorizedImageCreator;
    private final NativeLandImageCreator nativeLandImageCreator;
    private final UnexploredImageCreator unexploredImageCreator;
    private final FlagImageCreator flagImageCreator;

    public ImageCreators(ImageLibrary lib, ImageCache imageCache) {
        this.baseTileTransitionImageCreator = new BaseTileTransitionImageCreator(lib, imageCache);
        this.beachTileAnimationImageCreator = new BeachTileAnimationImageCreator(lib, imageCache);
        this.coastalTerrainImageCreator = new CoastalTerrainImageCreator(lib, imageCache);
        this.riverAnimationImageCreator = new RiverAnimationImageCreator(lib, imageCache);
        this.deltaAnimationImageCreator = new DeltaAnimationImageCreator(lib, imageCache);
        this.colorizedImageCreator = new ColorizedImageCreator(imageCache);
        this.nativeLandImageCreator = new NativeLandImageCreator(imageCache);
        this.unexploredImageCreator = new UnexploredImageCreator(imageCache);
        this.flagImageCreator = new FlagImageCreator(imageCache);
    }
    
    
    public BaseTileTransitionImageCreator getBaseTileTransitionImageCreator() {
        return baseTileTransitionImageCreator;
    }
    
    public BeachTileAnimationImageCreator getBeachTileAnimationImageCreator() {
        return beachTileAnimationImageCreator;
    }

    public CoastalTerrainImageCreator getCoastalTerrainImageCreator() {
        return coastalTerrainImageCreator;
    }
    
    public RiverAnimationImageCreator getRiverAnimationImageCreator() {
        return riverAnimationImageCreator;
    }
    
    public DeltaAnimationImageCreator getDeltaAnimationImageCreator() {
        return deltaAnimationImageCreator;
    }
    
    public ColorizedImageCreator getColorizedImageCreator() {
        return colorizedImageCreator;
    }

    public NativeLandImageCreator getNativeLandImageCreator() {
        return nativeLandImageCreator;
    }

    public UnexploredImageCreator getUnexploredImageCreator() {
        return unexploredImageCreator;
    }
    
    public FlagImageCreator getFlagImageCreator() {
        return flagImageCreator;
    }
    
}
