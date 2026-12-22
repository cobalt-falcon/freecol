package net.sf.freecol.client.gui.mapviewer;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.image.VolatileImage;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Transparency;
import java.util.ArrayList;
import java.util.List;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import javax.swing.SwingUtilities;

import net.sf.freecol.client.gui.Canvas;
import net.sf.freecol.client.gui.SwingGUI;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.util.Utils;

/**
 * Internal class that handles buffers and dirty state of {@link MapViewer}.
 * 
 * Methods in this class should only be used by {@link SwingGUI}, {@link Canvas}
 * or {@link MapViewer}.
 */
public class MapViewerRepaintManager {

    private Image backBufferImage = null;
    private Image nonAnimationBufferImage = null;
    private GraphicsConfiguration bufferConfiguration;
    private Dimension viewportSize;
    private static final int BUFFER_MARGIN = 192;
    private final Point bufferOffset = new Point();
    private boolean softwareBuffers = Boolean.getBoolean("net.sf.freecol.map.softwareBuffers");

    private final List<Rectangle> dirtyRegions = new ArrayList<>();
    private Tile focus = null;
    private Point focusPoint = null;
    private boolean repaintsBlocked = false;
    private final Set<Tile> dirtyTiles = new HashSet<>();

    MapViewerRepaintManager() {

    }


    /**
     * Prepares buffers for rendering.
     * 
     * @param mapViewerBounds The bounds used when determining the size of the
     *      buffers, and also for checking if the focus has changed.
     * @param focus A new {@code Tile} to focus on.
     * @param panning Whether the camera is being continuously dragged.
     * @return {@code true} if the buffers have been reset -- meaning
     *      prior content has been lost.
     */
    boolean prepareBuffers(MapViewerBounds mapViewerBounds, Tile focus, boolean panning) {
        assert SwingUtilities.isEventDispatchThread();
        
        final Dimension size = mapViewerBounds.getSize();

        final Tile oldFocus = this.focus;
        final Point oldFocusPoint = this.focusPoint;

        this.focus = focus;
        this.focusPoint = mapViewerBounds.tileToPoint(focus);
        this.repaintsBlocked = false;

        if (isBuffersUninitialized(size) || !validateBuffers()) {
            initializeBuffers(size);
            markAsDirty();
            dirtyTiles.clear();
            return true;
        }

        if (isAllDirty()) {
            dirtyTiles.clear();
            return false;
        }

        if (oldFocus == null) {
            markAsDirty();
            dirtyTiles.clear();
            return false;
        }

        // Automatic camera jumps can change the clipping/raster origin at
        // fractional zooms. Do not retain pixels composed against the old
        // origin. Continuous Ctrl dragging still uses the overscan buffers.
        if (!panning && !mapViewerBounds.tileToPoint(oldFocus).equals(oldFocusPoint)) {
            markAsDirty();
            dirtyTiles.clear();
            return false;
        }
        
        reuseNonDirtyAreasIfPossible(mapViewerBounds, oldFocus, oldFocusPoint);
        updateDirtyRegionWithDirtyTiles(mapViewerBounds);
        
        return false;
    }


    private void initializeBuffers(final Dimension size) {
        if (backBufferImage != null) backBufferImage.flush();
        if (nonAnimationBufferImage != null) nonAnimationBufferImage.flush();
        bufferConfiguration = Utils.getGoodGraphicsDevice().getDefaultConfiguration();
        viewportSize = new Dimension(size);
        bufferOffset.setLocation(0, 0);
        Dimension bufferedSize = new Dimension(size.width + BUFFER_MARGIN * 2, size.height + BUFFER_MARGIN * 2);
        // Fractional device transforms cannot copy integer map pixels without drift.
        boolean nativePixels = bufferConfiguration.getDefaultTransform().isIdentity();
        backBufferImage = createBuffer(bufferedSize, Transparency.OPAQUE, nativePixels);
        nonAnimationBufferImage = createBuffer(bufferedSize, Transparency.TRANSLUCENT, nativePixels);
    }

    private Image createBuffer(Dimension size, int transparency, boolean nativePixels) {
        if (nativePixels && !softwareBuffers) {
            VolatileImage candidate = bufferConfiguration.createCompatibleVolatileImage(size.width, size.height, transparency);
            if (candidate.getCapabilities().isAccelerated()) {
                candidate.validate(bufferConfiguration);
                return candidate;
            }
            candidate.flush();
        }
        return bufferConfiguration.createCompatibleImage(size.width, size.height, transparency);
    }

    private boolean validateBuffers() {
        for (Image image : new Image[] { backBufferImage, nonAnimationBufferImage }) {
            if (image instanceof VolatileImage) {
                int result = ((VolatileImage) image).validate(bufferConfiguration);
                if (result == VolatileImage.IMAGE_INCOMPATIBLE) return false;
                if (result == VolatileImage.IMAGE_RESTORED) markAsDirty();
            }
        }
        return true;
    }

    boolean contentsLost() {
        return backBufferImage instanceof VolatileImage && ((VolatileImage) backBufferImage).contentsLost()
            || nonAnimationBufferImage instanceof VolatileImage && ((VolatileImage) nonAnimationBufferImage).contentsLost();
    }

    void useSoftwareBuffers() {
        softwareBuffers = true;
        if (backBufferImage != null) backBufferImage.flush();
        if (nonAnimationBufferImage != null) nonAnimationBufferImage.flush();
        backBufferImage = nonAnimationBufferImage = null;
    }

    int getBufferDrawX() { return bufferOffset.x - BUFFER_MARGIN; }
    int getBufferDrawY() { return bufferOffset.y - BUFFER_MARGIN; }

    Rectangle getBufferBounds() {
        return new Rectangle(getBufferDrawX(), getBufferDrawY(), backBufferImage.getWidth(null), backBufferImage.getHeight(null));
    }

    private Graphics2D createBufferGraphics(Image image) {
        Graphics2D graphics = (Graphics2D) image.getGraphics();
        graphics.translate(-getBufferDrawX(), -getBufferDrawY());
        return graphics;
    }
    Graphics2D createBackBufferGraphics() { return createBufferGraphics(backBufferImage); }
    Graphics2D createNonAnimationBufferGraphics() { return createBufferGraphics(nonAnimationBufferImage); }

    /**
     * Gets the clip bounds that should be fully redrawn.
     *
     * @return The region to redraw.
     */
    Rectangle getDirtyClipBounds() {
        assert SwingUtilities.isEventDispatchThread();
        
        Rectangle bounds = new Rectangle();
        for (Rectangle region : dirtyRegions) {
            bounds = bounds.isEmpty() ? new Rectangle(region) : bounds.union(region);
        }
        return bounds;
    }

    /** Keep exposed horizontal and vertical strips separate when panning diagonally. */
    List<Rectangle> getDirtyRegions() {
        return new ArrayList<>(dirtyRegions);
    }

    /**
     * Check if the buffers for the entire map viewer is dirty.
     * 
     * @return {@code true} if no part of the buffer can be reused the next
     *      time the map gets painted.
     */
    public boolean isAllDirty() {
        assert SwingUtilities.isEventDispatchThread();
        
        return backBufferImage == null || dirtyRegions.stream().anyMatch(r ->
            r.contains(getBufferBounds()));
    }

    /**
     * Marks the given area as dirty for all layers.
     * 
     * This method should only be used if {@link paintImmediately}
     * is called both before and after.
     * 
     * @param bounds The bounds that should be marked dirty.
     */
    public void markAsDirty(Rectangle bounds) {
        assert SwingUtilities.isEventDispatchThread();
        
        if (bounds == null || bounds.isEmpty()) return;
        Rectangle clipped = new Rectangle(bounds);
        if (backBufferImage != null) {
            clipped = clipped.intersection(getBufferBounds());
        }
        if (clipped.isEmpty()) return;
        List<Rectangle> additions = new ArrayList<>();
        additions.add(clipped);
        for (Rectangle existing : dirtyRegions) {
            List<Rectangle> remaining = new ArrayList<>();
            for (Rectangle region : additions) {
                Rectangle overlap = region.intersection(existing);
                if (overlap.isEmpty()) { remaining.add(region); continue; }
                addPositive(remaining, new Rectangle(region.x, region.y, region.width, overlap.y - region.y));
                addPositive(remaining, new Rectangle(region.x, overlap.y + overlap.height, region.width,
                    region.y + region.height - overlap.y - overlap.height));
                addPositive(remaining, new Rectangle(region.x, overlap.y, overlap.x - region.x, overlap.height));
                addPositive(remaining, new Rectangle(overlap.x + overlap.width, overlap.y,
                    region.x + region.width - overlap.x - overlap.width, overlap.height));
            }
            additions = remaining;
            if (additions.isEmpty()) return;
        }
        dirtyRegions.addAll(additions);
        if (dirtyRegions.size() > 64) markAsDirty();
    }
    
    private static void addPositive(List<Rectangle> regions, Rectangle rectangle) {
        if (!rectangle.isEmpty()) regions.add(rectangle);
    }

    /**
     * Marks the given {@code Tile} as dirty for all layers.
     * 
     * @param dirtyTile The {@code Tile} that should be repainted.
     */
    public void markAsDirty(Tile dirtyTile) {
        assert SwingUtilities.isEventDispatchThread();
        
        Objects.requireNonNull(dirtyTile, "dirtyTile");
        this.dirtyTiles.add(dirtyTile);
    }
    
    /**
     * Marks the given {@code Tile}s as dirty for all layers.
     * 
     * @param dirtyTiles The {@code Tile}s that should be repainted.
     */
    public void markAsDirty(Collection<Tile> dirtyTiles) {
        assert SwingUtilities.isEventDispatchThread();
        
        this.dirtyTiles.addAll(dirtyTiles);
    }

    /**
     * Marks the entire area of all buffers as dirty. Please avoid calling this
     * method as it causes full repaints.
     */
    public void markAsDirty() {
        assert SwingUtilities.isEventDispatchThread();
        
        dirtyRegions.clear();
        bufferOffset.setLocation(0, 0);
        if (backBufferImage != null) dirtyRegions.add(getBufferBounds());
    }

    /**
     * Marks every buffer as clean.
     * 
     * WARNING: This method should only be called from {@code MapViewer} after painting
     *          has completed.
     */
    void markAsClean() {
        assert SwingUtilities.isEventDispatchThread();
        
        dirtyRegions.clear();
    }

    /**
     * If available, a buffer that contains the entire map.
     *
     * @return The map buffer.
     */
    Image getBackBufferImage() {
        assert SwingUtilities.isEventDispatchThread();
        
        return backBufferImage;
    }

    /**
     * If available, a buffer that contains the non-animated parts
     * of the map.
     *
     * @return The static map buffer.
     */
    Image getNonAnimationBufferImage() {
        assert SwingUtilities.isEventDispatchThread();
        
        return nonAnimationBufferImage;
    }

    /**
     * Stops the map viewer from being updated in the user interface
     * by using the backbuffer for repaint requests.
     * 
     * WARNING: Always secure that this value is set back to
     *          {@code false}, in reasonable time, and repaint the
     *          entire map after doing so.
     * 
     * Please note that a resized frame will still force a repaint.
     * 
     * @param repaintsBlocked {@code true} blocks new repaints while
     *      {@code false} allows repaints to be made again. 
     */
    public void setRepaintsBlocked(boolean repaintsBlocked) {
        assert SwingUtilities.isEventDispatchThread();
        
        this.repaintsBlocked = repaintsBlocked;
    }

    /**
     * Checks if repaints are temporarily served using only the
     * back buffer.
     * 
     * @see #setRepaintsBlocked(boolean)
     *
     * @param size A size to check for initialized buffers.
     * @return True if repaints are blocked.
     */
    boolean isRepaintsBlocked(Dimension size) {
        assert SwingUtilities.isEventDispatchThread();
        
        return repaintsBlocked && !isBuffersUninitialized(size) && validateBuffers()
            && !contentsLost() && !isAllDirty();
    }

    private boolean isBuffersUninitialized(Dimension size) {
        return backBufferImage == null
                || !size.equals(viewportSize);
    }
    
    /**
     * Moves the contents of the buffers to a new location
     * after changing focus tile.
     *
     * @param mapViewerBounds The bounds defining the focus.
     * @param oldFocus The previous focus {@code Tile}.
     * @param oldFocusPoint The previous focus {@code Point}.
     */
    private void reuseNonDirtyAreasIfPossible(
            final MapViewerBounds mapViewerBounds,
            final Tile oldFocus,
            final Point oldFocusPoint) {
        final Point repositionedOldFocusPoint = mapViewerBounds.tileToPoint(oldFocus);
        final int dx = repositionedOldFocusPoint.x - oldFocusPoint.x;
        final int dy = repositionedOldFocusPoint.y - oldFocusPoint.y;
        if (dx == 0 && dy == 0) return;
        bufferOffset.translate(dx, dy);
        // Damage follows world pixels, while the viewport can move within the retained margin.
        List<Rectangle> previousDamage = getDirtyRegions();
        dirtyRegions.clear();
        for (Rectangle region : previousDamage) {
            region.translate(dx, dy);
            markAsDirty(region);
        }
        if (Math.abs(bufferOffset.x) <= BUFFER_MARGIN && Math.abs(bufferOffset.y) <= BUFFER_MARGIN) return;

        int sx = bufferOffset.x, sy = bufferOffset.y;
        int w = backBufferImage.getWidth(null), h = backBufferImage.getHeight(null);
        if (Math.abs(sx) >= w || Math.abs(sy) >= h) {
            markAsDirty();
            return;
        }
        // Recenter retained world pixels instead of rebuilding the entire view
        // every time a drag crosses the overscan margin.
        for (Image image : new Image[]{backBufferImage, nonAnimationBufferImage}) {
            Graphics2D g = (Graphics2D) image.getGraphics();
            try {
                g.setComposite(java.awt.AlphaComposite.Src);
                g.copyArea(Math.max(0, -sx), Math.max(0, -sy),
                    w - Math.abs(sx), h - Math.abs(sy), sx, sy);
            } finally { g.dispose(); }
        }
        List<Rectangle> pending = getDirtyRegions();
        bufferOffset.setLocation(0, 0);
        dirtyRegions.clear();
        for (Rectangle r : pending) markAsDirty(r);
        int x = -BUFFER_MARGIN, y = -BUFFER_MARGIN;
        if (sx > 0) markAsDirty(new Rectangle(x, y, sx, h));
        else if (sx < 0) markAsDirty(new Rectangle(x + w + sx, y, -sx, h));
        if (sy > 0) markAsDirty(new Rectangle(x, y, w, sy));
        else if (sy < 0) markAsDirty(new Rectangle(x, y + h + sy, w, -sy));
    }

    private void updateDirtyRegionWithDirtyTiles(MapViewerBounds mapViewerBounds) {
        for (Tile dirtyTile : dirtyTiles) {
            markAsDirty(mapViewerBounds.calculateDrawnTileBoundsIncludingOffscreen(dirtyTile));
        }
        dirtyTiles.clear();
    }
}
