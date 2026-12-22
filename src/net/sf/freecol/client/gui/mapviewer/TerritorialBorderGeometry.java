package net.sf.freecol.client.gui.mapviewer;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Point2D.Float;
import java.util.EnumMap;
import java.util.function.Predicate;
import net.sf.freecol.common.model.Direction;
/** The same connected rounded logical boundary for both outline and tint clipping. */
final class TerritorialBorderGeometry {
 private static final EnumMap<Direction,Point2D.Float> POINTS=new EnumMap<>(Direction.class),CONTROLS=new EnumMap<>(Direction.class);
 static {
        final int dx = 128 / 16;
        final int dy = 64 / 16;
        final int ddx = dx + dx / 2;
        final int ddy = dy + dy / 2;

        // small corners
        CONTROLS.put(Direction.N,
            new Point2D.Float(64, dy));
        CONTROLS.put(Direction.E,
            new Point2D.Float(128 - dx, 32));
        CONTROLS.put(Direction.S,
            new Point2D.Float(64, 64 - dy));
        CONTROLS.put(Direction.W,
            new Point2D.Float(dx, 32));
        // big corners
        CONTROLS.put(Direction.SE,
            new Point2D.Float(64, 64));
        CONTROLS.put(Direction.NE,
            new Point2D.Float(128, 32));
        CONTROLS.put(Direction.SW,
            new Point2D.Float(0, 32));
        CONTROLS.put(Direction.NW,
            new Point2D.Float(64, 0));
        // small corners
        POINTS.put(Direction.NW,
            new Point2D.Float(dx + ddx, 32 - ddy));
        POINTS.put(Direction.N,
            new Point2D.Float(64 - ddx, dy + ddy));
        POINTS.put(Direction.NE,
            new Point2D.Float(64 + ddx, dy + ddy));
        POINTS.put(Direction.E,
            new Point2D.Float(128 - dx - ddx, 32 - ddy));
        POINTS.put(Direction.SE,
            new Point2D.Float(128 - dx - ddx, 32 + ddy));
        POINTS.put(Direction.S,
            new Point2D.Float(64 + ddx, 64 - dy - ddy));
        POINTS.put(Direction.SW,
            new Point2D.Float(64 - ddx, 64 - dy - ddy));
        POINTS.put(Direction.W,
            new Point2D.Float(dx + ddx, 32 + ddy));

 }
 static GeneralPath path(Predicate<Direction> same) {
            GeneralPath path = new GeneralPath(GeneralPath.WIND_EVEN_ODD);
            final EnumMap<Direction, Float> borderPoints = POINTS;
            EnumMap<Direction, Float> controlPoints = CONTROLS;
            
            path.moveTo(borderPoints.get(Direction.longSides.get(0)).x,
                    borderPoints.get(Direction.longSides.get(0)).y);
            for (Direction d : Direction.longSides) {
                Direction next = d.getNextDirection();
                Direction next2 = next.getNextDirection();
                if (!same.test(d)) {
                    if (!same.test(next2)) {
                        // small corner
                        path.lineTo(borderPoints.get(next).x,
                                borderPoints.get(next).y);
                        path.quadTo(controlPoints.get(next).x,
                                controlPoints.get(next).y,
                                borderPoints.get(next2).x,
                                borderPoints.get(next2).y);
                    } else {
                        int dx = 0, dy = 0;
                        switch(d) {
                        case NW: dx = 64; dy = -32; break;
                        case NE: dx = 64; dy = 32; break;
                        case SE: dx = -64; dy = 32; break;
                        case SW: dx = -64; dy = -32; break;
                        default: break;
                        }
                        if (same.test(next)) {
                            // short straight line
                            path.lineTo(borderPoints.get(next).x,
                                    borderPoints.get(next).y);
                            // big corner
                            Direction previous = d.getPreviousDirection();
                            Direction previous2 = previous.getPreviousDirection();
                            int ddx = 0, ddy = 0;
                            switch(d) {
                            case NW: ddy = -64; break;
                            case NE: ddx = 128; break;
                            case SE: ddy = 64; break;
                            case SW: ddx = -128; break;
                            default: break;
                            }
                            path.quadTo(controlPoints.get(previous).x + dx,
                                        controlPoints.get(previous).y + dy,
                                        borderPoints.get(previous2).x + ddx,
                                        borderPoints.get(previous2).y + ddy);
                        } else {
                            // straight line
                            path.lineTo(borderPoints.get(d).x + dx,
                                    borderPoints.get(d).y + dy);
                        }
                    }
                } else {
                    path.moveTo(borderPoints.get(next2).x,
                            borderPoints.get(next2).y);
                }
            }
    return path;
 }
}
