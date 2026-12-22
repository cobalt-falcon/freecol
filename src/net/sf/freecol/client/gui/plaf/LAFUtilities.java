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
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;


/**
 * Utility methods for Look-and-Feel classes.
 */
public final class LAFUtilities {

    private static final int AA_TEXT_SIZE = 16;

    /** Replace a skin's reserved reading surface without changing its illustration or layout. */
    public static void paintSkinSurface(Graphics graphics, JComponent c,
            net.sf.freecol.common.resources.PropertyList properties,
            net.sf.freecol.client.gui.ImageLibrary lib) {
        if (properties.getString("background.x") == null) return;
        Graphics g = graphics.create();
        try {
            g.clipRect(lib.scaleInt(properties.getInt("background.x")),
                lib.scaleInt(properties.getInt("background.y")),
                lib.scaleInt(properties.getInt("background.width")),
                lib.scaleInt(properties.getInt("background.height")));
            drawTiledImage(net.sf.freecol.client.gui.ImageLibrary.getPanelBackground(), g, c, null);
        } finally { g.dispose(); }
    }
    private static final java.util.Map<BufferedImage, BufferedImage> woodTiles
        = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static BufferedImage seamlessTile(BufferedImage source) {
        return woodTiles.computeIfAbsent(source, image -> {
            int width = image.getWidth(), height = image.getHeight();
            BufferedImage tile = new BufferedImage(width * 2, height * 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = tile.createGraphics();
            g.drawImage(image, 0, 0, null);
            g.drawImage(image, width * 2, 0, -width, height, null);
            g.drawImage(image, 0, height * 2, width, -height, null);
            g.drawImage(image, width * 2, height * 2, -width, -height, null);
            g.dispose();
            return tile;
        });
    }

    /** Keep a single grain origin across a window's nested wooden surfaces. */
    public static void drawTiledImage(BufferedImage image, Graphics graphics, JComponent c, Insets insets) {
        if (image == null || !(graphics instanceof Graphics2D)) {
            net.sf.freecol.common.util.ImageUtils.drawTiledImage(image, graphics, c, insets);
            return;
        }
        // Reflect adjoining copies so the supplied photograph has no hard tile seams.
        image = seamlessTile(image);
        int offsetX = 0, offsetY = 0;
        Component parent = c;
        while (!(parent instanceof net.sf.freecol.client.gui.panel.FreeColPanel)
                && parent.getParent() instanceof JComponent) {
            offsetX += parent.getX();
            offsetY += parent.getY();
            parent = parent.getParent();
        }
        int left = insets == null ? 0 : insets.left;
        int top = insets == null ? 0 : insets.top;
        int width = c.getWidth() - left - (insets == null ? 0 : insets.right);
        int height = c.getHeight() - top - (insets == null ? 0 : insets.bottom);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setPaint(new TexturePaint(image,
                new Rectangle(-offsetX, -offsetY, image.getWidth(), image.getHeight())));
            g.fillRect(left, top, Math.max(0, width), Math.max(0, height));
        } finally {
            g.dispose();
        }
    }

    /** A quiet recessed field, without a white glass/parchment overlay. */
    public static void shade(Graphics graphics, JComponent c, float opacity) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, c.getWidth(), c.getHeight());
        } finally {
            g.dispose();
        }
    }

    /**
     * Modifies the given graphics object with any relevant
     * {@link JComponent#getClientProperty(Object) client property}
     * from the given component.
     *
     * Currently only {@code RenderingHints.KEY_TEXT_ANTIALIASING}
     * is supported. Antialiasing is enabled explicitly if the text size
     * is larger or equal to 16.
     *
     * @param g The graphics object to be updated.
     * @param c The component to get the properties from.
     */
    public static void setProperties(Graphics g, JComponent c) {
        if (g instanceof Graphics2D) {
            Graphics2D g2 = (Graphics2D)g;
            if (c.getFont().getSize() >= AA_TEXT_SIZE) {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            }
            Object textAA = c.getClientProperty(RenderingHints.KEY_TEXT_ANTIALIASING);
            if (textAA != null) {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, textAA);
            }
        }
    }
}
