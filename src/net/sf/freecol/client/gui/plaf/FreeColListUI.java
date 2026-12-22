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

package net.sf.freecol.client.gui.plaf;

import java.awt.Graphics;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicListUI;
import java.awt.Color;
import java.awt.Rectangle;
import javax.swing.ListCellRenderer;
import javax.swing.ListModel;
import javax.swing.ListSelectionModel;

import net.sf.freecol.client.gui.ImageLibrary;


/**
 * UI-class for lists, such as the drop down list of colonies in the
 * Colony panel.
 */
public class FreeColListUI extends BasicListUI {

    public static ComponentUI createUI(@SuppressWarnings("unused") JComponent c) {
        return new FreeColListUI();
    }


    @Override
    public void installUI(JComponent c) {
        super.installUI(c);
    }
    
    @Override
    public void paint(Graphics g, JComponent c) {
        if (c.isOpaque()) {
            LAFUtilities.drawTiledImage(ImageLibrary.getListBackground(),
                                      g, c, null);
        }
        LAFUtilities.setProperties(g, c);
        super.paint(g, c);
    }
    
    @Override
    protected void paintCell(Graphics g, int row, Rectangle bounds,
            ListCellRenderer<Object> renderer, ListModel<Object> model,
            ListSelectionModel selection, int leadIndex) {
        // FreeCol labels are transparent. Paint the selected row explicitly so
        // its light selection text never ends up on the light paper texture.
        Color previous = g.getColor();
        if (selection.isSelectedIndex(row)) {
            g.setColor(list.getSelectionBackground());
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
        super.paintCell(g, row, bounds, renderer, model, selection, leadIndex);
        g.setColor(previous);
    }
}
