/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

package net.sf.freecol.client.gui.panel;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;


/**
 * The whole map in one picture, in the colors and the shape of the minimap,
 * as large as fits.  What else is to be seen on it comes from the subclass.
 */
public abstract class WorldMap extends JComponent {

    /** The part of the map to show, which starts at an even row. */
    private final Rectangle area;

    /** The terrain, drawn once for each size. */
    private BufferedImage base = null;


    /**
     * @param area The part of the map to show, in tiles.
     */
    protected WorldMap(Rectangle area) {
        final int top = area.y & ~1;
        this.area = new Rectangle(area.x, top, area.width,
                                  area.height + area.y - top);
    }

    /**
     * Get the part of a map that a player knows, with something around it.
     *
     * @param map The {@code Map}.
     * @return The part, in tiles.
     */
    public static Rectangle getKnownArea(Map map) {
        final Rectangle all = new Rectangle(0, 0, map.getWidth(), map.getHeight());
        Rectangle ret = null;
        for (Tile t : map.getTileList(Tile::isExplored)) {
            final Rectangle r = new Rectangle(t.getX(), t.getY(), 1, 1);
            ret = (ret == null) ? r : ret.union(r);
        }
        if (ret == null) return all;
        // At least as much as makes sense on a screen
        ret.grow(Math.max(2, (16 - ret.width) / 2), Math.max(4, (36 - ret.height) / 2));
        return ret.intersection(all);
    }


    /**
     * Get the terrain of a tile.
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return The {@code TileType}, null to leave it dark.
     */
    protected abstract TileType getType(int x, int y);

    /**
     * Draw what else there is.
     *
     * @param g The {@code Graphics2D}, with the map at the origin.
     */
    protected abstract void paintOver(Graphics2D g);

    /** The terrain is not the same any more. */
    protected void forgetTerrain() {
        this.base = null;
    }

    protected final Rectangle getArea() {
        return this.area;
    }

    /**
     * Get the width of a tile, which is twice as wide as it is high.
     *
     * @return The width in pixels.
     */
    protected final double getTileWidth() {
        return Math.max(1, Math.min(getWidth() / (this.area.width + 0.5),
                                    getHeight() * 4.0 / (this.area.height + 1)));
    }

    private Point2D getOrigin() {
        final double t = getTileWidth();
        return new Point2D.Double((getWidth() - t * (this.area.width + 0.5)) / 2,
                                  (getHeight() - t * (this.area.height + 1) / 4) / 2);
    }

    /**
     * Get the middle of a tile.
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return The place on the map.
     */
    protected final Point2D getCenter(int x, int y) {
        final double t = getTileWidth();
        return new Point2D.Double(t * (x - this.area.x + 0.5 + (y & 1) * 0.5),
                                  t * (y - this.area.y + 1) / 4);
    }

    /**
     * Get the place on the map of a point in this component.
     *
     * @param p The {@code Point}.
     * @return The place on the map.
     */
    protected final Point2D toMap(Point p) {
        final Point2D o = getOrigin();
        return new Point2D.Double(p.x - o.getX(), p.y - o.getY());
    }

    /**
     * Get the shape of a tile.
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return The shape.
     */
    protected final Path2D getShape(int x, int y) {
        final double h = getTileWidth() / 2;
        final Point2D c = getCenter(x, y);
        final Path2D ret = new Path2D.Double();
        ret.moveTo(c.getX(), c.getY() - h / 2);
        ret.lineTo(c.getX() + h, c.getY());
        ret.lineTo(c.getX(), c.getY() + h / 2);
        ret.lineTo(c.getX() - h, c.getY());
        ret.closePath();
        return ret;
    }

    private BufferedImage getBase() {
        if (this.base == null || this.base.getWidth() != getWidth()
            || this.base.getHeight() != getHeight()) {
            this.base = new BufferedImage(getWidth(), getHeight(),
                                          BufferedImage.TYPE_INT_RGB);
            final Graphics2D g = this.base.createGraphics();
            g.setColor(ImageLibrary.getMinimapBackgroundColor());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.translate(getOrigin().getX(), getOrigin().getY());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                               RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(0.8f)); // No seams
            for (int y = this.area.y; y < this.area.y + this.area.height; y++) {
                for (int x = this.area.x; x < this.area.x + this.area.width; x++) {
                    final TileType type = getType(x, y);
                    if (type == null) continue;
                    final Path2D shape = getShape(x, y);
                    g.setColor(ImageLibrary.getMinimapPoliticsColor(type));
                    g.fill(shape);
                    g.draw(shape);
                }
            }
            g.dispose();
        }
        return this.base;
    }


    // Override JComponent

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(this.area.width * 10, this.area.height * 3);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(60, 60);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        final Graphics2D g = (Graphics2D)graphics.create();
        g.drawImage(getBase(), 0, 0, null);
        g.translate(getOrigin().getX(), getOrigin().getY());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                           RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                           RenderingHints.VALUE_STROKE_PURE);
        paintOver(g);
        g.dispose();
    }
}
