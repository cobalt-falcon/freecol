/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.animation;

import java.awt.Point;
import java.util.Collections;
import javax.swing.JLabel;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.Utils;

/** A short attack/recoil using the already prepared, owner-coloured unit label. */
public final class UnitCombatAnimation extends Animation {
    private final Direction direction;
    private final float scale;

    public UnitCombatAnimation(Unit unit, Tile tile, Direction direction, float scale) {
        super(unit, Collections.singletonList(tile));
        this.direction = direction;
        this.scale = scale;
    }

    @Override
    public void executeWithLabel(JLabel label, Animations.Procedure paint) {
        Point start = new Point(label.getLocation());
        int dx = 0, dy = 0;
        switch (direction) {
        case N: dy = -2; break;
        case NE: dx = 4; dy = -1; break;
        case E: dx = 4; break;
        case SE: dx = 4; dy = 1; break;
        case S: dy = 2; break;
        case SW: dx = -4; dy = 1; break;
        case W: dx = -4; break;
        case NW: dx = -4; dy = -1; break;
        }
        long began = System.nanoTime(), duration = 220_000_000L;
        long next = began;
        try {
            while (true) {
                double time = Math.min(1, (System.nanoTime() - began) / (double) duration);
                double motion = Math.sin(Math.PI * time);
                label.setLocation(start.x + (int)Math.round(dx * scale * motion),
                    start.y + (int)Math.round(dy * scale * motion));
                paint.execute();
                if (time >= 1) break;
                next += 16_666_667L;
                long wait = next - System.nanoTime();
                if (wait > 0) Utils.delay((wait + 999_999L) / 1_000_000L, "Unit attack interrupted.");
                else next = System.nanoTime();
            }
        } finally {
            label.setLocation(start);
            paint.execute();
        }
    }
}
