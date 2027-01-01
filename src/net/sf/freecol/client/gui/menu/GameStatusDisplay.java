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

package net.sf.freecol.client.gui.menu;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;

import javax.swing.Action;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import net.sf.freecol.FreeCol;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.action.EndTurnAction;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;


/**
 * Player statistics and an end-turn shortcut on a brass-framed wooden plaque.
 */
final class GameStatusDisplay extends JPanel {

    private static final String[] ICONS = { "score", "gold", "tax", "year" },
        NATIVE_ICONS = { "score", "gold", "year" };
    private static final Color BRASS_LIGHT = new Color(195, 153, 89);
    private static final Color BRASS_DARK = new Color(111, 73, 37);
    private static final Color INLAY_EDGE = new Color(75, 43, 25);
    private static final Color VALUE_COLOR = new Color(255, 224, 172);
    private static final Color SHADOW = new Color(29, 15, 9);

    private final FreeColClient client;

    GameStatusDisplay(FreeColClient client) {
        this.client = client;
        setOpaque(false);
        setFocusable(false);
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (!SwingUtilities.isLeftMouseButton(event)
                        || event.getClickCount() != 1
                        || groupAt(event.getX()) != icons().length - 1) return;
                final Action action = client.getActionManager().getFreeColAction(EndTurnAction.id);
                if (action.isEnabled()) {
                    action.actionPerformed(new ActionEvent(GameStatusDisplay.this,
                            ActionEvent.ACTION_PERFORMED, EndTurnAction.id));
                }
            }
        });
    }

    boolean isActive() {
        return this.client.getMyPlayer() != null && this.client.getGame() != null;
    }

    int scale(int pixels) {
        final ImageLibrary library = this.client.getGUI().getFixedImageLibrary();
        return (library == null) ? pixels : library.scaleInt(pixels);
    }

    private Font valueFont() {
        final Font font = FontLibrary.getMainFont();
        return font.deriveFont(Math.max(scale(20), font.getSize2D()));
    }

    /** Natives pay no tax. */
    private String[] icons() {
        final Player player = this.client.getMyPlayer();
        return (player != null && player.isIndian()) ? NATIVE_ICONS : ICONS;
    }

    private String[] values() {
        final Player player = this.client.getMyPlayer();
        final NumberFormat numbers = NumberFormat.getIntegerInstance(FreeCol.getLocale());
        final NumberFormat percent = NumberFormat.getPercentInstance(FreeCol.getLocale());
        final String turn = Messages.message(this.client.getGame().getTurn().getLabel());
        if (player.isIndian()) return new String[] {
                numbers.format(player.getScore()),
                numbers.format(player.getGold()), turn };
        return new String[] {
            numbers.format(player.getScore()),
            numbers.format(player.getGold()),
            percent.format(player.getTax() / 100.0),
            turn
        };
    }

    private int groupWidth(String value, FontMetrics metrics) {
        return scale(30) + metrics.stringWidth(value) + scale(24);
    }

    @Override
    public Dimension getMinimumSize() {
        final FontMetrics metrics = getFontMetrics(valueFont());
        final Dimension size = new Dimension(scale(8), Math.max(scale(47), metrics.getHeight() + scale(12)));
        if (isActive()) {
            for (String value : values()) size.width += groupWidth(value, metrics);
        }
        return size;
    }

    @Override
    public Dimension getPreferredSize() {
        final Dimension size = getMinimumSize();
        size.width = Math.max(size.width, scale(500));
        return size;
    }

    private int[] dividers(String[] values, FontMetrics metrics) {
        final int[] edges = new int[icons().length + 1];
        final int inset = scale(4);
        final int available = getWidth() - 2 * inset;
        int content = 0;
        for (String value : values) content += groupWidth(value, metrics);
        edges[0] = inset;
        int used = 0;
        for (int i = 0; i < values.length; i++) {
            used += groupWidth(values[i], metrics);
            edges[i + 1] = inset + used + (available - content) * (i + 1) / values.length;
        }
        return edges;
    }

    private int groupAt(int x) {
        if (!isActive() || x < 0 || x >= getWidth()) return -1;
        final int[] edges = dividers(values(), getFontMetrics(valueFont()));
        for (int i = 0; i < icons().length - 1; i++) {
            if (x < edges[i + 1]) return i;
        }
        return icons().length - 1;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        final int group = groupAt(event.getX());
        if (group < 0) return null;
        final String label = Messages.message("menuBar.status." + icons()[group]);
        return group == icons().length - 1
                ? label + "\n" + Messages.message("menuBar.status.endTurn")
                : label;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (!isActive() || getWidth() <= scale(8)) return;
        final Graphics2D art = (Graphics2D) g.create();
        try {
            art.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            art.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintFrame(art);
            art.setFont(valueFont());
            final FontMetrics metrics = art.getFontMetrics();
            final String[] values = values();
            final int[] edges = dividers(values, metrics);
            final int iconSize = scale(30);
            final Dimension iconBounds = new Dimension(iconSize, iconSize);
            final int centreY = (getHeight() - scale(2)) / 2;
            final int baseline = centreY + (metrics.getAscent() - metrics.getDescent()) / 2;
            for (int i = 0; i < values.length; i++) {
                final int left = edges[i];
                if (i > 0) {
                    final int top = scale(10);
                    final int height = getHeight() - 2 * top - scale(2);
                    art.setColor(SHADOW);
                    art.fillRect(left - 1, top, 1, height);
                    art.setColor(BRASS_DARK);
                    art.fillRect(left, top, Math.max(1, scale(1)), height);
                }

                final String value = values[i];
                final int gap = scale(7);
                final int contentWidth = iconSize + gap + metrics.stringWidth(value);
                final int x = left + Math.max(scale(4), (edges[i + 1] - left - contentWidth) / 2);
                final BufferedImage icon = ResourceManager.getImage("image.icon.status." + icons()[i],
                                                                    iconBounds, false);
                if (icon != null) {
                    art.drawImage(icon, x + (iconSize - icon.getWidth()) / 2,
                                  centreY - icon.getHeight() / 2, null);
                }
                final int textX = x + iconSize + gap;
                art.setColor(SHADOW);
                art.drawString(value, textX, baseline + 1);
                art.setColor(VALUE_COLOR);
                art.drawString(value, textX, baseline);
            }
        } finally {
            art.dispose();
        }
    }

    private void paintFrame(Graphics2D art) {
        final int width = getWidth() - scale(1);
        final int height = getHeight() - scale(2);
        final int corner = scale(8);
        final int inset = scale(3);
        art.setColor(SHADOW);
        art.fillRoundRect(0, scale(2), width, height, corner, corner);
        art.setPaint(new GradientPaint(0, 0, BRASS_LIGHT, 0, height, BRASS_DARK));
        art.fillRoundRect(0, 0, width, height, corner, corner);
        art.setColor(INLAY_EDGE);
        art.fillRoundRect(scale(1), scale(1), width - scale(2), height - scale(2), corner, corner);
        art.setColor(BRASS_DARK);
        art.fillRoundRect(scale(2), scale(2), width - scale(4), height - scale(4), corner, corner);
        final int innerWidth = width - 2 * inset;
        final int innerHeight = height - 2 * inset;
        final Graphics2D wood = (Graphics2D) art.create();
        wood.clip(new RoundRectangle2D.Float(inset, inset, innerWidth, innerHeight, corner, corner));
        final BufferedImage grain = ImageLibrary.getUnscaledImage("image.background.WoodDark");
        ImageUtils.fillTexture(wood, grain, inset, inset, innerWidth, innerHeight);
        wood.dispose();
    }
}
