/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL-2.0-or-later. */
package net.sf.freecol.client.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseWheelEvent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Precise main-map wheel input, coalesced into direct zooms without snapshot animation. */
public final class MainMapWheelZoom extends MouseAdapter {
    public interface Host {
        boolean isAvailable();
        boolean accepts(Point point);
        float getScale();
        float getMaximumScale();
        void zoomTo(float target, Point anchor);
    }

    private static final int BATCH_MILLIS = 35;
    private static final float[] ZOOM_LEVELS = { .25f, .375f, .5f, .625f, .75f, .875f, 1f,
        1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 3.5f, 4f };
    private final Host host;
    private final Timer timer;
    private double pendingRotation;
    private double fractionalRotation;
    private Point anchor;

    public MainMapWheelZoom(Host host) {
        this.host = host;
        timer = new Timer(BATCH_MILLIS, e -> applyPending());
        timer.setRepeats(false);
        timer.setCoalesce(true);
    }

    /** Child widgets (especially the minimap) never inherit main-map zoom. */
    public static boolean isMapSurface(Component root, Component map, Point point) {
        Component hit = SwingUtilities.getDeepestComponentAt(root, point.x, point.y);
        return hit == root || hit == map;
    }

    public static float targetScale(float current, double rotation, float maximum) {
        if (!Double.isFinite(rotation)) return current;
        float result = current;
        int steps = (int) Math.max(-100, Math.min(100, rotation));
        while (steps < 0) {
            for (float level : ZOOM_LEVELS) {
                if (level > result + .00001f) { result = level; break; }
            }
            steps++;
        }
        while (steps > 0) {
            for (int i = ZOOM_LEVELS.length - 1; i >= 0; i--) {
                if (ZOOM_LEVELS[i] < result - .00001f) { result = ZOOM_LEVELS[i]; break; }
            }
            steps--;
        }
        return Math.max(ImageLibrary.MIN_SCALE, Math.min(maximum, result));
    }

    /** Uses actual rounded tile dimensions, including half-row height. */
    public static Point anchoredFocus(Point focus, Point anchor, Dimension viewport,
                                      Dimension oldTile, Dimension newTile) {
        double dx = anchor.x - viewport.width / 2;
        double dy = anchor.y - viewport.height / 2;
        double rx = (double) newTile.width / oldTile.width;
        double ry = (double) (newTile.height / 2) / (oldTile.height / 2);
        return new Point((int) Math.round((focus.x + dx) * rx - dx),
                         (int) Math.round((focus.y + dy) * ry - dy));
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent event) {
        if (!event.isControlDown()) { finish(); return; }
        double rotation = event.getPreciseWheelRotation();
        if (event.isConsumed() || !Double.isFinite(rotation) || rotation == 0
                || !host.isAvailable() || !host.accepts(event.getPoint())) return;
        event.consume();
        anchor = event.getPoint();
        pendingRotation = Math.max(-100, Math.min(100, pendingRotation + rotation));
        if (!timer.isRunning()) timer.start();
    }

    private void applyPending() {
        double rotation = pendingRotation;
        pendingRotation = 0;
        if (rotation == 0 || !host.isAvailable() || !host.accepts(anchor)) return;
        double accumulated = fractionalRotation + rotation;
        int steps = (int) (accumulated + Math.copySign(1e-9, accumulated));
        fractionalRotation = accumulated - steps;
        if (Math.abs(fractionalRotation) < 1e-9) fractionalRotation = 0;
        if (steps == 0) return;
        float current = host.getScale();
        float target = targetScale(current, steps, host.getMaximumScale());
        if (Float.compare(current, target) != 0) host.zoomTo(target, new Point(anchor));
    }

    /** Cancel queued wheel work before another gesture, resize, or leaving the map. */
    public void finish() {
        timer.stop();
        pendingRotation = fractionalRotation = 0;
    }

    public boolean isPending() { return timer.isRunning(); }
}
