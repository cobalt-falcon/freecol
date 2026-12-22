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

package net.sf.freecol.client.gui.panel;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.SwingConstants;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.FreeColButton.ButtonStyle;
import net.sf.freecol.common.util.ImageUtils;


/**
 * The parchment scroll buttons of the main menu, for any panel in its
 * style.  The scroll is drawn from three images (left end, middle,
 * right end) at their native height of 42 pixels.
 */
public final class ScrollButton {

    /** The native height of the scroll images. */
    public static final int HEIGHT = 42;

    private static final Color HOVER_TINT = new Color(120, 34, 24, 42);
    private static final Color PRESSED_TINT = new Color(95, 24, 18, 72);

    private ScrollButton() {}

    private static BufferedImage part(String part) {
        return ImageLibrary.getUnscaledImage("image.scroll.mainMenu." + part);
    }

    /**
     * Create a scroll button for an action.
     *
     * @param action The {@code Action} of the button.
     * @return The button.
     */
    public static JButton create(Action action) {
        return style(new FreeColButton(ButtonStyle.TRANSPARENT, action) {
            @Override
            protected void paintComponent(Graphics g) {
                paintScroll(this, g);
                super.paintComponent(g);
            }
        });
    }

    /**
     * Create a scroll button with a text.
     *
     * @param text The text of the button.
     * @return The button.
     */
    public static JButton create(String text) {
        FreeColButton button = new FreeColButton(ButtonStyle.TRANSPARENT, (Action)null) {
            @Override
            protected void paintComponent(Graphics g) {
                paintScroll(this, g);
                super.paintComponent(g);
            }
        };
        button.setText(text);
        return style(button);
    }

    private static JButton style(FreeColButton button) {
        if (part("left") == null) return button.withButtonStyle(ButtonStyle.IMPORTANT);
        button.setIcon(null);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));
        button.setForeground(ImageLibrary.getColor("color.palette.BrownDarkest"));
        button.setHorizontalAlignment(SwingConstants.CENTER);
        button.setVerticalAlignment(SwingConstants.CENTER);
        return button;
    }

    private static void paintScroll(JButton button, Graphics g) {
        final BufferedImage left = part("left"), middle = part("middle"),
            right = part("right");
        final int w = button.getWidth(), h = button.getHeight();
        if (left == null || middle == null || right == null
            || w <= 0 || h <= 0) return;
        final BufferedImage scroll = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g2 = scroll.createGraphics();
        final int middleEnd = w - right.getWidth() + 2;
        for (int x = left.getWidth() - 2; x < middleEnd;) {
            int width = Math.min(middle.getWidth(), middleEnd - x);
            g2.drawImage(middle, x, 0, x + width, HEIGHT, 0, 0, width, HEIGHT, null);
            x += width;
        }
        g2.drawImage(left, 0, 0, null);
        g2.drawImage(right, w - right.getWidth(), 0, null);
        Color tint = (!button.isEnabled()) ? null
            : (button.getModel().isPressed()) ? PRESSED_TINT
            : (button.getModel().isRollover()) ? HOVER_TINT : null;
        if (tint != null) {
            g2.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_ATOP, tint.getAlpha() / 255f));
            g2.setColor(new Color(tint.getRed(), tint.getGreen(), tint.getBlue()));
            g2.fillRect(0, 0, w, h);
        }
        if (!button.isEnabled()) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_IN, 0.55f));
            g2.fillRect(0, 0, w, h);
        }
        g2.dispose();
        final Graphics2D gb = (Graphics2D)g.create();
        final int shadowRadius = 4, shadowPadding = shadowRadius + 1;
        gb.drawImage(ImageUtils.createShadowedImage(scroll, shadowRadius, 0.60f),
                     -shadowPadding, -shadowPadding, null);
        gb.dispose();
    }
}
