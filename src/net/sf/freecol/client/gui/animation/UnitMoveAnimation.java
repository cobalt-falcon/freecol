/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

package net.sf.freecol.client.gui.animation;

import static net.sf.freecol.common.util.CollectionUtils.makeUnmodifiableList;
import static net.sf.freecol.common.util.Utils.delay;

import java.awt.Point;

import javax.swing.JLabel;

import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;


/**
 * Class for the animation of units movement.
 */
final class UnitMoveAnimation extends Animation {

    /**
     * Display delay between one frame and another, in milliseconds.
     * 16ms is approximately 60 fps
     */
    private static final long ANIMATION_DELAY = 16L;

    private final long durationNanos;
    private final Direction facing;


    /**
     * Build a new movement animation.
     *
     * @param unit The {@code Unit} to be animated.
     * @param sourceTile The {@code Tile} the unit is moving from.
     * @param destinationTile The {@code Tile} the unit is moving to.
     * @param speed The animation speed.
     * @param ownUnit Whether this unit belongs to the local player.
     */
    public UnitMoveAnimation(Unit unit,
                             Tile sourceTile, Tile destinationTile,
                             int speed, boolean ownUnit) {
        super(unit, makeUnmodifiableList(sourceTile, destinationTile));
        int durationMillis = 220 - 32 * (speed - 1);
        this.durationNanos = (ownUnit ? durationMillis : durationMillis / 2) * 1_000_000L;
        this.facing = unit.getFacingAfterMove(sourceTile, destinationTile);
    }

    @Override
    public Direction getFacing() {
        return facing;
    }
    

    // Implement Animation

    /**
     * {@inheritDoc}
     */
    @Override
    public void executeWithLabel(JLabel unitLabel,
                                 Animations.Procedure paintCallback) {
        final Point srcPoint = this.points.get(0);
        final Point dstPoint = this.points.get(1);
        final int dx = dstPoint.x - srcPoint.x, dy = dstPoint.y - srcPoint.y;
        if (dx == 0 && dy == 0) return;
        final long frameNanos = ANIMATION_DELAY * 1_000_000L;
        final long started = System.nanoTime();
        long nextFrame = started;
        double fraction = 0;
        while (true) {
            double position = fraction * fraction * (3 - 2 * fraction);
            unitLabel.setLocation((int) Math.round(srcPoint.x + dx * position),
                                  (int) Math.round(srcPoint.y + dy * position));
            paintCallback.execute();
            if (fraction >= 1) break;
            nextFrame += frameNanos;
            long wait = nextFrame - System.nanoTime();
            if (wait > 0) delay((wait + 999_999L) / 1_000_000L, "Animation interrupted.");
            else nextFrame = System.nanoTime();
            fraction = Math.min(1, (System.nanoTime() - started) / (double) durationNanos);
        }
    }
}
