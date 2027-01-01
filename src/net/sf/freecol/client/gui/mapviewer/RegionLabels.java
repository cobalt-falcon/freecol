/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.mapviewer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Tile;

/** Cartographic annotations, derived exclusively from the player's known viewport. */
final class RegionLabels {
    private final Map<String, BufferedImage> textCache = new LinkedHashMap<String, BufferedImage>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> entry) { return size() > 64; }
    };
    private final List<Label> labels = new ArrayList<>();
    private net.sf.freecol.common.model.Map cachedMap;
    private Player cachedPlayer;
    private Point cachedFocus;
    private Dimension cachedSize;
    private float cachedScale;
    private Font cachedFont;
    private Rectangle cachedCells;
    private boolean cachedPanning;

    private static final class KnownTile {
        final Tile tile;
        final Rectangle bounds;
        final Point center;
        KnownTile(Tile tile, Point topLeft, TileBounds size) {
            this.tile = tile;
            bounds = new Rectangle(topLeft.x, topLeft.y, size.getWidth(), size.getHeight());
            center = new Point(topLeft.x + size.getHalfWidth(), topLeft.y + size.getHalfHeight());
        }
        void append(Path2D path) {
            path.moveTo(center.x, bounds.y);
            path.lineTo(bounds.x + bounds.width, center.y);
            path.lineTo(center.x, bounds.y + bounds.height);
            path.lineTo(bounds.x, center.y);
            path.closePath();
        }
    }

    private static final class Label {
        final Region region;
        final String name;
        final BufferedImage image;
        final Rectangle bounds;
        final Area clip;
        final List<KnownTile> tiles;
        Label(Region region, BufferedImage image, Rectangle bounds, Area clip, List<KnownTile> tiles) {
            this.region = region; this.name = region.getName(); this.image = image;
            this.bounds = bounds; this.clip = clip; this.tiles = tiles;
        }
        boolean stillKnown(Player player) {
            if (!name.equals(region.getName())) return false;
            for (KnownTile tile : tiles) if (!known(player, tile.tile)) return false;
            return true;
        }
    }

    private static boolean known(Player player, Tile tile) {
        return tile != null && tile.isExplored() && player.hasExplored(tile);
    }

    synchronized void paint(Graphics2D graphics, net.sf.freecol.common.model.Map map, Player player,
            MapViewerBounds viewport, Dimension size, float scale, boolean invalidated, boolean panning) {
        if (player == null || map == null || viewport.getFocus() == null) return;
        Point focus = viewport.getFocusMapPoint();
        Font font = FontLibrary.getMainFont();
        var top = viewport.getTopLeftVisibleTile();
        var bottom = viewport.getBottomRightVisibleTile();
        Rectangle cells = new Rectangle(top.getX(), top.getY(), bottom.getX() - top.getX(), bottom.getY() - top.getY());
        boolean rebuild = invalidated || cachedMap != map || cachedPlayer != player
            || (!panning && !focus.equals(cachedFocus)) || !cells.equals(cachedCells)
            || panning != cachedPanning || !size.equals(cachedSize) || scale != cachedScale || !font.equals(cachedFont);
        if (!rebuild) for (Label label : labels) if (!label.stillKnown(player)) { rebuild = true; break; }
        if (rebuild) {
            layout(map, player, viewport, size, scale);
            cachedMap = map; cachedPlayer = player; cachedFocus = new Point(focus);
            cachedSize = new Dimension(size); cachedScale = scale; cachedFont = font;
            cachedCells = cells; cachedPanning = panning;
        }
        for (Label label : labels) {
            Graphics2D g = (Graphics2D) graphics.create();
            // During a drag, shift the existing labels/masks until another tile
            // enters the viewport. No placement search for every mouse pixel.
            g.translate(cachedFocus.x - focus.x, cachedFocus.y - focus.y);
            // Even anti-aliased glyphs/shadows cannot extend into terra incognita.
            g.clip(label.clip);
            g.drawImage(label.image, label.bounds.x, label.bounds.y, null);
            g.dispose();
        }
    }

    /**
     * Get the region whose name is drawn at a point.
     *
     * @param x The x coordinate in the map view.
     * @param y The y coordinate in the map view.
     * @param focus The current focus of the map view.
     * @return The {@code Region}, or null if there is no name there.
     */
    synchronized Region at(int x, int y, Point focus) {
        if (cachedFocus == null || focus == null) return null;
        // The names are drawn shifted by the same amount
        final int lx = x + focus.x - cachedFocus.x, ly = y + focus.y - cachedFocus.y;
        for (Label label : labels) if (label.bounds.contains(lx, ly)) return label.region;
        return null;
    }

    private void layout(net.sf.freecol.common.model.Map map, Player player,
            MapViewerBounds viewport, Dimension size, float scale) {
        labels.clear();
        Map<Region, List<KnownTile>> groups = new HashMap<>();
        // Inspect region metadata, never its hidden extent or server-only bounds.
        for (Region region : map.getRegions()) {
            if (region.getName() != null && !region.getName().trim().isEmpty()
                && region.getDiscoveredIn() != null) groups.put(region, new ArrayList<>());
        }
        if (groups.isEmpty()) return;
        List<KnownTile> knownTiles = new ArrayList<>();
        List<Rectangle> occupied = new ArrayList<>();
        var top = viewport.getTopLeftVisibleTile();
        var bottom = viewport.getBottomRightVisibleTile();
        TileBounds tileSize = viewport.getTileBounds();
        for (int y = Math.max(0, top.getY() - 2); y <= Math.min(map.getHeight() - 1, bottom.getY() + 2); y++) {
            for (int x = Math.max(0, top.getX() - 1); x <= Math.min(map.getWidth() - 1, bottom.getX() + 1); x++) {
                Tile tile = map.getTile(x, y);
                if (!known(player, tile)) continue;
                Point point = viewport.calculateTilePosition(tile, false);
                if (point == null) continue;
                KnownTile known = new KnownTile(tile, point, tileSize);
                knownTiles.add(known);
                if (tile.hasSettlement() || tile.getUnitCount() > 0) {
                    occupied.add(new Rectangle(known.center.x - tileSize.getHalfWidth() / 2,
                        known.bounds.y - tileSize.getHeight() / 2, tileSize.getHalfWidth(), tileSize.getHeight()));
                }
                Region region = tile.getRegion();
                for (int depth = 0; region != null && depth < 16; depth++, region = region.getParent()) {
                    List<KnownTile> members = groups.get(region);
                    if (members != null) members.add(known);
                }
            }
        }
        List<Region> ordered = new ArrayList<>(groups.keySet());
        ordered.sort(Comparator.comparing(Region::getId));
        Rectangle screen = new Rectangle(8, 8, Math.max(1, size.width - 16), Math.max(1, size.height - 16));
        for (Region region : ordered) {
            List<KnownTile> candidates = groups.get(region);
            if (candidates.isEmpty()) continue;
            BufferedImage image = text(region.getName(), scale);
            Point preferred = null;
            Tile discovery = region.getDiscoveryTile();
            if (known(player, discovery)) {
                // Only use an anchor if it belongs to this region's known visible portion.
                for (KnownTile tile : candidates) if (tile.tile == discovery) { preferred = tile.center; break; }
            }
            if (preferred == null) {
                long x = 0, y = 0;
                for (KnownTile tile : candidates) { x += tile.center.x; y += tile.center.y; }
                preferred = new Point((int)(x / candidates.size()), (int)(y / candidates.size()));
            }
            final Point target = preferred;
            candidates.sort(Comparator.comparingDouble(t -> t.center.distanceSq(target)));
            // Bound the placement work even on a large fully revealed continent.
            for (int i = 0; i < Math.min(24, candidates.size()); i++) {
                KnownTile candidate = candidates.get(i);
                Rectangle rect = new Rectangle(candidate.center.x - image.getWidth() / 2,
                    candidate.center.y - image.getHeight() / 2, image.getWidth(), image.getHeight());
                if (!screen.contains(rect) || overlaps(rect, occupied)) continue;
                Path2D path = new Path2D.Double(Path2D.WIND_NON_ZERO);
                List<KnownTile> local = new ArrayList<>();
                for (KnownTile tile : knownTiles) if (rect.intersects(tile.bounds)) { tile.append(path); local.add(tile); }
                Area clip = new Area(path);
                // Do not display a chopped-off fragment of the name at the unknown frontier.
                if (!clip.contains(rect)) continue;
                labels.add(new Label(region, image, rect, clip, local));
                Rectangle spacing = new Rectangle(rect); spacing.grow(16, 10); occupied.add(spacing);
                break;
            }
        }
    }

    private static boolean overlaps(Rectangle rect, List<Rectangle> occupied) {
        for (Rectangle other : occupied) if (rect.intersects(other)) return true;
        return false;
    }

    private BufferedImage text(String name, float scale) {
        String text = name.replace('\n', ' ').replace('\r', ' ').trim();
        float overview = Math.max(0, Math.min(1, 1 - scale));
        int size = Math.round(26 + overview * 10);
        int alpha = Math.round(185 + overview * 50);
        Font font = FontLibrary.getUnscaledFont("normal-bold+italic-small", text).deriveFont((float)size);
        String key = font.getFontName() + ":" + size + ":" + alpha + ":" + text;
        BufferedImage cached = textCache.get(key);
        if (cached != null) return cached;
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        g.setFont(font);
        int width = g.getFontMetrics().stringWidth(text);
        if (width > 480) { font = font.deriveFont(size * 480f / width); g.setFont(font); width = g.getFontMetrics().stringWidth(text); }
        int height = g.getFontMetrics().getHeight();
        int baseline = g.getFontMetrics().getAscent() + 3;
        g.dispose();
        BufferedImage result = new BufferedImage(Math.max(1, width + 10), height + 6, BufferedImage.TYPE_INT_ARGB);
        g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);
        g.setColor(new Color(25, 23, 21, alpha * 2 / 3));
        g.drawString(text, 3, baseline); g.drawString(text, 5, baseline);
        g.drawString(text, 4, baseline - 1); g.drawString(text, 4, baseline + 1);
        g.setColor(new Color(218, 215, 204, alpha)); g.drawString(text, 4, baseline);
        g.dispose();
        textCache.put(key, result);
        return result;
    }
}
