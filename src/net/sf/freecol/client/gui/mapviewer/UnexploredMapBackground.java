package net.sf.freecol.client.gui.mapviewer;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Map;

/** Fills dirty buffer regions with one continuous, world-anchored wood surface. */
final class UnexploredMapBackground {
    void paint(Graphics2D g, Rectangle region, Map map, MapViewerBounds bounds, ImageLibrary lib) {
        int w = bounds.getTileBounds().getWidth(), h = bounds.getTileBounds().getHeight();
        int hw = w / 2, hh = h / 2;
        Point top = bounds.getTopLeftVisibleTilePoint();
        Map.Position tile = bounds.getTopLeftVisibleTile();
        int x = top.x - tile.x * w, y = top.y - tile.y * hh;
        Graphics2D surface = (Graphics2D)g.create();
        // Fill only the solid interior. The outermost tiles retain their
        // exact raster masks, avoiding clip-rasterization differences on pans.
        Rectangle interior = new Rectangle(x + hw, y + hh, map.getWidth() * w - hw,
                map.getHeight() * hh - hh);
        surface.clip(interior);
        lib.paintUnexploredBackground(surface, region, x, y);
        surface.dispose();
    }
}
