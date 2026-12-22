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

package net.sf.freecol.client.gui;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JComponent;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.FreeColClientHolder;
import net.sf.freecol.client.control.MapEditorController;
import net.sf.freecol.client.gui.panel.MapEditorTransformPanel.TileTypeTransform;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.server.generator.TerrainGenerator;


/**
 * Listens to the mouse being moved at the level of the Canvas.
 */
public final class CanvasMapEditorMouseListener extends FreeColClientHolder
    implements MouseListener, MouseMotionListener {

    private static final Logger logger = Logger.getLogger(CanvasMapEditorMouseListener.class.getName());

    private Point endPoint;
    private Point startPoint;
    private boolean editing, areaSelection;


    /**
     * The constructor to use.
     *
     * @param freeColClient The enclosing {@code FreeColClient}.
     */
    public CanvasMapEditorMouseListener(FreeColClient freeColClient) {
        super(freeColClient);
        
    }


    /**
     * Draw a box on screen.
     *
     * @param component The {@code JComponent} to draw on.
     * @param startPoint The starting {@code Point}.
     * @param endPoint The end {@code Point}.
     */
    private void drawBox(JComponent component,
                         Point startPoint, Point endPoint) {
        Rectangle selection = null;
        if (areaSelection && startPoint != null && endPoint != null && !startPoint.equals(endPoint)) {
            selection = new Rectangle(Math.min(startPoint.x, endPoint.x), Math.min(startPoint.y, endPoint.y),
                Math.abs(startPoint.x - endPoint.x), Math.abs(startPoint.y - endPoint.y));
        }
        if (component instanceof Canvas) ((Canvas) component).setEditorSelection(selection);
    }


    // Implement MouseListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseClicked(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (getMap() == null) return;

        try {
            if (e.getClickCount() > 1) {
                Tile t = getGUI().tileAt(e.getX(), e.getY());
                if (t != null) getGUI().showTilePanel(t);
            //} else { Disabled:  TODO, is this necessary?
                //canvas.requestFocus();
            }
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Error in mouseClicked!", ex);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (getMap() == null || !e.getComponent().isEnabled()) return;

        try {
            editing = areaSelection = false;
            startPoint = endPoint = null;
            if (e.getButton() == MouseEvent.BUTTON1) {
                Tile tile = getGUI().tileAt(e.getX(), e.getY());
                if (tile != null) getGUI().selectTile(tile);
            } else if (e.getButton() == MouseEvent.BUTTON3 && !e.isControlDown()) {
                final MapEditorController controller = getFreeColClient().getMapEditorController();
                Tile tile = getGUI().tileAt(e.getX(), e.getY());
                if (tile == null) return;
                if (controller.getMapTransform() == null) {
                    if (tile.getIndianSettlement() != null) getGUI().showEditSettlementDialog(tile.getIndianSettlement());
                    return;
                }
                editing = true;
                areaSelection = e.isShiftDown();
                startPoint = endPoint = e.getPoint();
            }
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Error in mousePressed!", ex);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (getMap() == null || !editing || e.getButton() != MouseEvent.BUTTON3) return;
        editing = false;
        final JComponent component = (JComponent)e.getSource();
        endPoint = areaSelection ? e.getPoint() : startPoint;
        areaSelection = false;
        drawBox(component, null, null);
        applyTransform(startPoint, endPoint);
    }

    /** Ordinary right click paints one tile; Ctrl-left drag is reserved for camera movement. */
    public void clickAt(Point point) {
        if (getMap() == null) return;
        Tile tile = getGUI().tileAt(point.x, point.y);
        if (tile == null) return;
        if (getFreeColClient().getMapEditorController().getMapTransform() == null) {
            if (tile.getIndianSettlement() != null) getGUI().showEditSettlementDialog(tile.getIndianSettlement());
            return;
        }
        applyTransform(point, point);
    }

    private void applyTransform(Point first, Point last) {
        final MapEditorController controller = getFreeColClient().getMapEditorController();
        Tile start = getGUI().tileAt(first.x, first.y);
        Tile end = getGUI().tileAt(last.x, last.y);
        if (controller.getMapTransform() == null || start == null || end == null) return;

        // find the area to transform
        int min_x, max_x, min_y, max_y;
        if (start.getX() < end.getX()) {
            min_x = start.getX();
            max_x = end.getX();
        } else {
            min_x = end.getX();
            max_x = start.getX();
        }
        if (start.getY() < end.getY()) {
            min_y = start.getY();
            max_y = end.getY();
        } else {
            min_y = end.getY();
            max_y = start.getY();
        }

        // apply transformation to all tiles in the area
        Tile t = null;
        for (int x = min_x; x <= max_x; x++) {
            for (int y = min_y; y <= max_y; y++) {
                t = getMap().getTile(x, y);
                if (t != null) {
                    controller.transform(t);
                }
            }
        }
        if (controller.getMapTransform() instanceof TileTypeTransform) {
            for (int x = min_x - 2; x <= max_x + 2; x++) {
                for (int y = min_y - 2; y <= max_y + 2; y++) {
                    t = getMap().getTile(x, y);
                    if (t != null && t.getType().isWater()) {
                        TerrainGenerator.encodeStyle(t);
                    }
                }
            }
        }
        getGUI().refresh();
        // Disabled: Is this needed? canvas.requestFocus();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseEntered(MouseEvent e) {} // Ignore for now.

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseExited(MouseEvent e) {} // Ignore for now.


    // Implement MouseMotionListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseDragged(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (getMap() == null || !editing || !areaSelection) return;
        endPoint = e.getPoint();
        drawBox((JComponent) e.getSource(), startPoint, endPoint);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseMoved(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (getMap() == null) return;

    }
}
