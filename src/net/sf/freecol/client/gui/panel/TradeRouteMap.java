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
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;


/** A trade route on the map: click on a settlement to go there. */
public final class TradeRouteMap extends WorldMap {

    private static final Color LINE = new Color(0xffe08a),
        DARK = new Color(0x1d130d), LABEL = new Color(0x1d, 0x13, 0x0d, 170);

    /** How close a click must be to a settlement, in pixels. */
    private static final int NEAR = 14;

    private final Map map;
    private final Player player;
    private final float scale;

    /** The stops, in order. */
    private final Supplier<List<Location>> stops;


    /**
     * @param player The {@code Player} who makes the route.
     * @param scale The scale of everything on the screen.
     * @param stops Where the route goes now.
     * @param chosen What to do with a settlement that is clicked.
     */
    public TradeRouteMap(Player player, float scale,
                         Supplier<List<Location>> stops, Consumer<Colony> chosen) {
        super(getOurArea(player));
        this.map = player.getGame().getMap();
        this.player = player;
        this.scale = scale;
        this.stops = stops;
        setFont(net.sf.freecol.client.gui.FontLibrary.getScaledFont("normal-plain-tiny"));
        final MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    final Colony colony = getColony(e.getPoint());
                    if (colony != null) chosen.accept(colony);
                }
                @Override
                public void mouseMoved(MouseEvent e) {
                    final Colony colony = getColony(e.getPoint());
                    setCursor((colony == null) ? null
                        : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    setToolTipText((colony == null) ? null : colony.getName());
                }
            };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** The part of the map with our settlements, and what is around it. */
    private static Rectangle getOurArea(Player player) {
        final Map map = player.getGame().getMap();
        Rectangle ret = null;
        for (Colony c : player.getColonyList()) {
            final Rectangle r = new Rectangle(c.getTile().getX(), c.getTile().getY(), 1, 1);
            ret = (ret == null) ? r : ret.union(r);
        }
        if (ret == null) return getKnownArea(map);
        ret.grow(Math.max(2, (12 - ret.width) / 2), Math.max(5, (44 - ret.height) / 2));
        return ret.intersection(new Rectangle(0, 0, map.getWidth(), map.getHeight()));
    }

    /**
     * Get our settlement at a point.
     *
     * @param p The {@code Point}.
     * @return The {@code Colony}, or null if there is none.
     */
    public Colony getColony(Point p) {
        final Point2D at = toMap(p);
        final double near = Math.max(NEAR * this.scale, getTileWidth() / 2);
        Colony ret = null;
        double best = near;
        for (Colony c : this.player.getColonyList()) {
            final double d = at.distance(getCenter(c));
            if (d < best) {
                best = d;
                ret = c;
            }
        }
        return ret;
    }

    private Point2D getCenter(Settlement s) {
        return getCenter(s.getTile().getX(), s.getTile().getY());
    }

    /** Get the place of a stop; Europe is at the edge, near the others. */
    private Point2D getPlace(Location l, List<Location> all) {
        if (!(l instanceof Europe)) return getCenter(l.getColony());
        double y = 0.0;
        int n = 0;
        for (Location o : all) {
            if (o instanceof Europe) continue;
            y += getCenter(o.getColony()).getY();
            n++;
        }
        final Rectangle a = getArea();
        final Point2D low = getCenter(a.x + a.width - 1, a.y + a.height - 1);
        return new Point2D.Double(low.getX() - 16 * this.scale,
            (n == 0) ? low.getY() / 2 : y / n);
    }


    // Override WorldMap

    /**
     * {@inheritDoc}
     */
    @Override
    protected TileType getType(int x, int y) {
        final Tile t = this.map.getTile(x, y);
        return (t == null) ? null : t.getType();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void paintOver(Graphics2D g) {
        final Rectangle a = getArea();
        final List<Settlement> others = new ArrayList<>();
        g.setStroke(new BasicStroke(0.8f));
        for (int y = a.y; y < a.y + a.height; y++) {
            for (int x = a.x; x < a.x + a.width; x++) {
                final Tile t = this.map.getTile(x, y);
                if (t == null || !t.isExplored()) continue;
                if (t.getOwner() != null) {
                    final Color c = t.getOwner().getNationColor();
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 80));
                    g.fill(getShape(x, y));
                }
                if (t.getSettlement() != null
                    && t.getSettlement().getOwner() != this.player) {
                    others.add(t.getSettlement());
                }
            }
        }
        paintRoads(g, a);
        for (Settlement s : others) paintTown(g, s, 7);

        final List<Location> stops = this.stops.get();
        paintRoute(g, stops);
        final List<Rectangle2D> taken = new ArrayList<>();
        final List<Colony> colonies = this.player.getColonyList();
        for (Colony c : colonies) {
            if (!stops.contains(c)) paintTown(g, c, 12);
            taken.add(around(getCenter(c), 20 * this.scale));
        }
        for (int i = stops.size() - 1; i >= 0; i--) { // The first on top
            final Location l = stops.get(i);
            if (stops.indexOf(l) != i) continue;
            paintNumber(g, getPlace(l, stops), Integer.toString(i + 1));
            if (l instanceof Europe) {
                paintName(g, Messages.message(l.getLocationLabel()),
                          getPlace(l, stops), taken, a);
            }
        }
        for (Colony c : colonies) paintName(g, c.getName(), getCenter(c), taken, a);
    }

    private static Rectangle2D around(Point2D p, double size) {
        return new Rectangle2D.Double(p.getX() - size / 2, p.getY() - size / 2, size, size);
    }

    private void paintTown(Graphics2D g, Settlement s, int size) {
        final Rectangle2D r = around(getCenter(s), size * this.scale);
        g.setStroke(new BasicStroke(1.4f * this.scale));
        g.setColor(s.getOwner().getNationColor());
        g.fill(r);
        g.setColor(DARK);
        g.draw(r);
    }

    /** A wagon is faster on a road. */
    private void paintRoads(Graphics2D g, Rectangle a) {
        g.setStroke(new BasicStroke(Math.max(1f, 1.2f * this.scale),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x5a3a22));
        for (int y = a.y; y < a.y + a.height; y++) {
            for (int x = a.x; x < a.x + a.width; x++) {
                final Tile t = this.map.getTile(x, y);
                if (t == null || !isRoad(t)) continue;
                for (Tile n : t.getSurroundingTiles(1, 1)) {
                    if (!isRoad(n) || n.getId().compareTo(t.getId()) < 0) continue;
                    g.draw(new Line2D.Double(getCenter(x, y),
                                             getCenter(n.getX(), n.getY())));
                }
            }
        }
    }

    private static boolean isRoad(Tile t) {
        return t.isExplored() && t.hasRoad() && t.getRoad().isComplete();
    }

    private void paintRoute(Graphics2D g, List<Location> stops) {
        if (stops.size() < 2) return;
        for (boolean dark : new boolean[] { true, false }) {
            g.setColor((dark) ? DARK : LINE);
            g.setStroke(new BasicStroke(((dark) ? 5f : 2.5f) * this.scale,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < stops.size(); i++) { // And back to the first
                g.draw(new Line2D.Double(getPlace(stops.get(i), stops),
                    getPlace(stops.get((i + 1) % stops.size()), stops)));
            }
        }
    }

    private void paintNumber(Graphics2D g, Point2D p, String n) {
        final double d = 22 * this.scale;
        final Ellipse2D e = new Ellipse2D.Double(p.getX() - d / 2, p.getY() - d / 2, d, d);
        g.setColor(LINE);
        g.fill(e);
        g.setColor(DARK);
        g.setStroke(new BasicStroke(1.6f * this.scale));
        g.draw(e);
        final FontMetrics fm = g.getFontMetrics();
        g.drawString(n, (float)(p.getX() - fm.stringWidth(n) / 2.0),
            (float)(p.getY() + (fm.getAscent() - fm.getDescent()) / 2.0));
    }

    /** Write a name beside its settlement, where nothing else is. */
    private void paintName(Graphics2D g, String name, Point2D p,
                           List<Rectangle2D> taken, Rectangle area) {
        final FontMetrics fm = g.getFontMetrics();
        final double w = fm.stringWidth(name) + 8 * this.scale, h = fm.getHeight(),
            d = 13 * this.scale;
        final Point2D low = getCenter(area.x + area.width - 1, area.y + area.height - 1);
        final Rectangle2D all = new Rectangle2D.Double(-d, 0,
            low.getX() + getTileWidth() + d, low.getY() + d);
        for (double[] at : new double[][] {
                { p.getX() + d, p.getY() - h / 2 }, { p.getX() - d - w, p.getY() - h / 2 },
                { p.getX() - w / 2, p.getY() + d }, { p.getX() - w / 2, p.getY() - d - h } }) {
            final Rectangle2D r = new Rectangle2D.Double(at[0], at[1], w, h);
            if (!all.contains(r) || taken.stream().anyMatch(r::intersects)) continue;
            taken.add(r);
            g.setColor(LABEL);
            g.fill(r);
            g.setColor(Color.WHITE);
            g.drawString(name, (float)(at[0] + 4 * this.scale), (float)(at[1] + fm.getAscent()));
            return;
        }
        // No room: the name shows when the mouse is there
    }
}
