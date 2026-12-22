/* Copyright (C) 2002-2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.client.gui.mapviewer;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import net.sf.freecol.client.gui.images.RoadImages;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;

/** Draw the completed road network using cached, resource-mapped dirt sprites. */
final class RoadPainter {
    private final Dimension tileSize;
    RoadPainter(Dimension tileSize) { this.tileSize = new Dimension(tileSize); }

    void displayRoad(Graphics2D g, Tile tile, RescaleOp rop) {
        TileImprovement road = tile.getRoad();
        if (road == null || !road.isComplete()) return;
        int connections = 0;
        for (Direction direction : Direction.allDirections) {
            Tile neighbour = tile.getMap().getTile(direction.step(tile.getX(), tile.getY()));
            TileImprovement adjacent = neighbour == null ? null : neighbour.getRoad();
            if (adjacent != null && adjacent.isComplete()) connections |= 1 << direction.ordinal();
        }
        int variant = Math.floorMod(tile.getX() * 73856093 ^ tile.getY() * 19349663,
                RoadImages.ISOLATED_VARIANTS);
        BufferedImage image = RoadImages.getImage(connections, variant, tileSize,
                false, tile.getType().isElevation() || tile.isForested(), rop);
        if (image != null) g.drawImage(image, 0, 0, null);
    }
}
