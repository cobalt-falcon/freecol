/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;
import javax.swing.JLabel;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;


/**
 * The bead that shows what natives think of a player: next to the name
 * on the map, in the settlement and at the adviser.  A bead with a hole
 * is what they thought when they were last seen.
 */
public final class MoodBead {

    /** Happy, content, displeased, angry and hateful. */
    private static final Color[] COLORS = {
        new Color(76, 160, 70), new Color(158, 178, 74),
        new Color(228, 186, 60), new Color(222, 120, 44),
        new Color(186, 40, 36)
    };

    private static final Color RING = new Color(20, 12, 8),
        MARK = new Color(255, 250, 235);

    private static final BufferedImage[] cache = new BufferedImage[2 * COLORS.length];

    private MoodBead() {}


    /**
     * Get the bead for a level of tension.
     *
     * @param level The {@code Tension.Level}.
     * @param current False if this is how it was, not how it is.
     * @param size The width and height.
     * @return The image.
     */
    public static synchronized BufferedImage getImage(Tension.Level level,
                                                      boolean current, int size) {
        final int i = level.ordinal() + ((current) ? 0 : COLORS.length);
        if (cache[i] == null || cache[i].getWidth() != size) {
            cache[i] = paint(level, current, size);
        }
        return cache[i];
    }

    private static BufferedImage paint(Tension.Level level, boolean current,
                                       int size) {
        final BufferedImage ret = new BufferedImage(size, size,
            BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = ret.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                           RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                           RenderingHints.VALUE_STROKE_PURE);
        final double ring = Math.max(1.0, size / 11.0), c = size / 2.0;
        disc(g, RING, c, c);
        disc(g, COLORS[level.ordinal()], c, c - ring);
        if (!current) {
            disc(g, RING, c, (c - ring) * 0.5);
        } else if (level.compareTo(Tension.Level.DISPLEASED) > 0) {
            // Not by its colour alone
            g.setColor(MARK);
            g.setStroke(new BasicStroke((float)Math.max(1.4, size / 7.5),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(c, size * 0.27, c, size * 0.53));
            g.draw(new Line2D.Double(c, size * 0.73, c, size * 0.731));
        }
        g.dispose();
        return ret;
    }

    private static void disc(Graphics2D g, Color color, double c, double r) {
        g.setColor(color);
        g.fill(new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r));
    }

    /**
     * Put the bead and the word for it on a label.
     *
     * @param label The {@code JLabel}.
     * @param lib The {@code ImageLibrary} to scale with.
     * @param tension The {@code Tension}.
     * @param current Is this how it is now?
     * @return The label.
     */
    public static JLabel decorate(JLabel label, ImageLibrary lib,
                                  Tension tension, boolean current) {
        label.setIcon(new ImageIcon(getImage(tension.getLevel(), current,
                    Math.max(11, lib.scaleInt(16)))));
        label.setIconTextGap(lib.scaleInt(6));
        label.setText(Messages.getName(tension));
        return label;
    }

    /**
     * What does a player know a settlement to think?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @return The {@code Tension}, or null if that is not known.
     */
    public static Tension getKnown(IndianSettlement is, Player player) {
        return (player == null || player.owns(is) || !is.hasContacted(player))
            ? null : is.getAlarm(player);
    }
}
