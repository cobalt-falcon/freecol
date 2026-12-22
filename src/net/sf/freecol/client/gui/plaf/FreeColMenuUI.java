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

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.JComponent;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.plaf.basic.BasicMenuUI;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;

/** Green/gold menu-bar lettering on wood; ink and ivory selection in paper popups. */
public class FreeColMenuUI extends BasicMenuUI {
    private final AncestorListener ancestorListener = new AncestorListener() {
        public void ancestorRemoved(AncestorEvent event) { configurePlacement(); }
        public void ancestorMoved(AncestorEvent event) { configurePlacement(); }
        public void ancestorAdded(AncestorEvent event) { configurePlacement(); }
    };

    public static ComponentUI createUI(JComponent c) { return new FreeColMenuUI(); }

    private boolean isTopLevel() { return menuItem.getParent() instanceof JMenuBar; }

    private void configurePlacement() {
        if (isTopLevel()) {
            int padding = Math.max(2, Math.round(2 * FontLibrary.getFontScaling()));
            // A continuous wooden bar, with quiet spacing instead of a box around every word.
            menuItem.setBorder(BorderFactory.createEmptyBorder(padding, padding * 4, padding, padding * 4));
        } else {
            menuItem.setBorder(null);
        }
    }

    @Override public void installUI(JComponent c) {
        super.installUI(c);
        c.addAncestorListener(ancestorListener);
        c.setOpaque(false);
        configurePlacement();
    }

    @Override public void uninstallUI(JComponent c) {
        c.removeAncestorListener(ancestorListener);
        super.uninstallUI(c);
    }

    @Override public void paint(Graphics g, JComponent c) {
        LAFUtilities.setProperties(g, c);
        super.paint(g, c);
    }

    @Override protected void paintBackground(Graphics g, JMenuItem item, Color bgColor) {
        if (!isTopLevel()) {
            super.paintBackground(g, item, bgColor);
            return;
        }
        ButtonModel model = item.getModel();
        if (model.isSelected() || model.isArmed()) {
            Color original = g.getColor();
            g.setColor(ImageLibrary.getColor("color.background.Wood.active"));
            g.fillRect(0, 0, item.getWidth(), item.getHeight());
            g.setColor(original);
        }
        // Otherwise the parent menu bar supplies one uninterrupted wood texture.
    }

    @Override protected void paintText(Graphics g, JMenuItem item, Rectangle rectangle, String text) {
        if (!isTopLevel()) {
            super.paintText(g, item, rectangle, text);
            return;
        }
        ButtonModel model = item.getModel();
        String key = !model.isEnabled() ? "color.text.Wood.disabled"
            : model.isSelected() || model.isArmed() ? "color.text.Wood.active" : "color.text.Wood";
        Graphics copy = g.create();
        try {
            copy.setColor(ImageLibrary.getColor(key));
            BasicGraphicsUtils.drawStringUnderlineCharAt(copy, text, item.getDisplayedMnemonicIndex(),
                rectangle.x, rectangle.y + copy.getFontMetrics().getAscent());
        } finally {
            copy.dispose();
        }
    }
}
