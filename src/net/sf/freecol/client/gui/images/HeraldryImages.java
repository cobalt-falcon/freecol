/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.io.IOException;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.model.heraldry.HeraldryLibrary;
import net.sf.freecol.common.resources.ResourceManager;

/** Catalog access for GUI consumers. Pixel caching stays entirely in ImageCache. */
public final class HeraldryImages {
    private static volatile HeraldryLibrary library;
    private static volatile long version = -1;
    /** The data layers the library was read from.  A mod without graphics
     *  (only rules/nations, e.g. North America) changes the heraldic
     *  attributions without changing the resource version. */
    private static volatile java.util.List<FreeColDataFile> layersRead = java.util.List.of();
    private HeraldryImages() {}
    public static HeraldryLibrary library() {
        long resourceVersion = ResourceManager.getResourceVersion();
        java.util.List<FreeColDataFile> dataFiles = ResourceManager.getDataFiles();
        HeraldryLibrary result = library;
        if (result == null || version != resourceVersion || !layersRead.equals(dataFiles)) synchronized (HeraldryImages.class) {
            if (library == null || version != resourceVersion || !layersRead.equals(dataFiles)) {
                try {
                    var layers = dataFiles;
                    if (layers.isEmpty()) layers = java.util.List.of(new FreeColDataFile(FreeColDirectories.getBaseDirectory()));
                    library = dataFiles.isEmpty() ? HeraldryLibrary.load(layers)
                        : HeraldryLibrary.load(layers, ResourceManager.getStaticResourceMapping());
                    version = resourceVersion;
                    layersRead = dataFiles;
                } catch (IOException ex) { throw new IllegalStateException("Could not load heraldic resources", ex); }
            }
            result = library;
        }
        return result;
    }
    public static synchronized void reload() { library = null; version = -1; layersRead = java.util.List.of(); }
}
