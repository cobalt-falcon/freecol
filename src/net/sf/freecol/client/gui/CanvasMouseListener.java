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

import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.logging.Logger;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.FreeColClientHolder;
import net.sf.freecol.common.model.Tile;


/**
 * Listens to mouse buttons being pressed at the level of the Canvas.
 */
public final class CanvasMouseListener extends FreeColClientHolder
    implements MouseListener {

    private static final Logger logger = Logger.getLogger(CanvasMouseListener.class.getName());

    /** A route-confirming press must not also select terrain on release/click. */
    private boolean gotoPress;


    /**
     * Create a new mouse listener.
     *
     * @param freeColClient The enclosing {@code FreeColClient}.
     */
    public CanvasMouseListener(FreeColClient freeColClient) {
        super(freeColClient);
    }


    // Interface MouseListener

    /**
     * {@inheritDoc}
     */
    public void mouseEntered(MouseEvent e) { /* Ignore for now. */ }

    /**
     * {@inheritDoc}
     */
    public void mouseExited(MouseEvent e) { /* Ignore for now. */ }

    /**
     * {@inheritDoc}
     */
    public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) gotoPress = false;
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (!e.getComponent().isEnabled()) return;
        final GUI gui = getGUI();
        

        switch (e.getButton()) {
        case MouseEvent.BUTTON1: 
            // The player is asked to choose a tile
            final Tile chosen = gui.tileAt(e.getX(), e.getY());
            if (chosen != null && gui.tileChosen(chosen)) {
                gotoPress = true;
                break;
            }

            // If we have GoTo mode enabled then GoTo takes precedence
            if (gui.isGotoStarted()) {
                gotoPress = true;
                gui.performGoto(e.getX(), e.getY());
                break;
            }

            // Drag and selection
            // Enable dragging with button 1
            // @see CanvasMouseMotionListener#mouseDragged
            gui.prepareDrag(e.getX(), e.getY());
            break;
        case MouseEvent.BUTTON3:
            if (gui.tileChosen(null)) break; // Rather not
            gui.showTilePopup(gui.tileAt(e.getX(), e.getY()));
            break;
        case MouseEvent.BUTTON2: // Immediate goto
            gui.performGoto(e.getX(), e.getY());
            break;
        default:
            break;
        }
    }

    /**
     * {@inheritDoc}
     */
    public void mouseReleased(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (!e.getComponent().isEnabled()) return;

        // Only process release of Button1 for drag-and-release gotos
        if (e.getButton() != MouseEvent.BUTTON1) return;
        if (gotoPress) return;

        // A short drag can still produce mouseClicked after its release.
        // Preserve the movement selection for that gesture as well.
        if (getGUI().isGotoStarted()) gotoPress = true;

        // Handle goto on release, following updates in
        // @see CanvasMouseMotionListener#mouseDragged.
        //
        // Do not try to do this in mouseClicked as long presses will
        // not generate calls there.
        getGUI().traverseGotoPath();
    }

    /**
     * {@inheritDoc}
     */
    public void mouseClicked(MouseEvent e) {
        if (e.isConsumed() || ((e.getButton() == MouseEvent.BUTTON1 || e.getButton() == MouseEvent.BUTTON3) && e.isControlDown())) return;
        if (!e.getComponent().isEnabled()) return;

        // Only process clicks on Button1
        if (e.getButton() != MouseEvent.BUTTON1) return;
        if (gotoPress) {
            gotoPress = false;
            return;
        }

        getGUI().clickAt(e.getClickCount(), e.getX(), e.getY());
    }
}
