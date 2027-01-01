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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;

import javax.swing.JPanel;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.WarStatus;
import net.sf.freecol.common.model.WarStatus.Field;
import net.sf.freecol.common.option.GameOptions;


/**
 * The thermometer of the War of Independence, the upper part of the panel
 * in the lower right corner: on the left the crown wins, on the right the
 * colonies.  Below it the progress towards the foreign intervention.
 */
public final class WarStatusPanel extends JPanel {

    private static final Color CROWN = new Color(0x9c2f22);
    private static final Color EVEN = new Color(0xc9a24a);
    private static final Color FREEDOM = new Color(0x3c6ea5);
    private static final Color TEXT = new Color(0xf0dfb8);
    private static final Color DARK = new Color(0x1d110b);

    /** The image library, for the scale of the interface. */
    private final ImageLibrary lib;

    /** What is shown. */
    private WarStatus war = null;
    private Specification spec = null;


    /**
     * Create the panel.
     *
     * @param lib The {@code ImageLibrary} to use.
     */
    public WarStatusPanel(ImageLibrary lib) {
        this.lib = lib;
        setName("warStatus");
        setOpaque(false);
        setFocusable(false);
        setVisible(false);
    }


    /**
     * Show the war of a player, or nothing if there is none.
     *
     * @param player The {@code Player}.
     */
    public void update(Player player) {
        this.war = (player == null) ? null : player.getWar();
        this.spec = (player == null) ? null : player.getSpecification();
        setVisible(this.war != null);
        setToolTipText((this.war == null) ? null : explain());
        repaint();
    }

    /**
     * Explain the scale: the points for each factor.
     *
     * @return The text of the tool tip.
     */
    private String explain() {
        // The tool tips of this game are plain text.
        final StringBuilder sb = new StringBuilder(512);
        sb.append(Messages.message("warStatus.title")).append(": ")
            .append(this.war.get(Field.INDEX)).append("\n\n")
            .append(WarStatus.NEUTRAL).append("  ")
            .append(Messages.message("warStatus.start")).append('\n');
        row(sb, "casualties", Field.LOST, Field.CASUALTIES);
        row(sb, "occupation", Field.OCCUPIED, Field.OCCUPATION);
        row(sb, "duration", Field.TURNS, Field.DURATION);
        row(sb, "sentiment", Field.REBELS, Field.SENTIMENT);
        row(sb, "treasury", Field.CHEST, Field.TREASURY);
        final int step = this.war.getAidStep();
        row(sb, (this.war.hasAid()) ? "aid.landed" : (step == 0) ? "aid.none"
            : "aid." + WarStatus.getAidKey(step - 1), Field.BELLS, Field.AID);
        return sb.append('\n')
            .append(Messages.message(StringTemplate.template("warStatus.victory")
                    .addAmount("%number%", this.war.getVictoryLimit(this.spec))
                    .addAmount("%turns%", WarStatus.PATIENCE)))
            .append('\n')
            .append(Messages.message(StringTemplate.template("warStatus.defeat")
                    .addAmount("%number%", this.war.getDefeatLimit(this.spec))
                    .addAmount("%turns%", WarStatus.PATIENCE)))
            .append('\n')
            .append(Messages.message(StringTemplate.template("warStatus.weariness")
                    .addAmount("%number%", WarStatus.LONG_WAR)))
            .toString();
    }

    private void row(StringBuilder sb, String key, Field value, Field points) {
        final int n = this.war.get(points);
        sb.append((n > 0) ? "+" : "").append(n).append("  ")
            .append(Messages.message(StringTemplate.template("warStatus." + key)
                    .addAmount("%number%", this.war.get(value))))
            .append('\n');
    }

    private Font getSmallFont(boolean bold) {
        return this.lib.getScaledFont((bold) ? "normal-bold-tiny"
            : "normal-plain-tiny", null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getPreferredSize() {
        final Insets in = getInsets();
        final int line = getFontMetrics(getSmallFont(true)).getHeight();
        return new Dimension(this.lib.scaleInt(250) + in.left + in.right,
            3 * line + this.lib.scaleInt(16 + 7 + 18) + in.top + in.bottom);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        if (this.war == null) return;
        final Graphics2D g = (Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                           RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                           RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                           RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        final Insets in = getInsets();
        final int gap = this.lib.scaleInt(4);
        final int x = in.left + 2 * gap;
        final int width = getWidth() - in.left - in.right - 4 * gap;
        int y = in.top + gap;

        // Who wins, with the present value and trend in between.
        g.setFont(getSmallFont(true));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(TEXT);
        final int base = y + fm.getAscent();
        final int index = this.war.get(Field.INDEX);
        final int trend = index - this.war.get(Field.PREVIOUS);
        final String freedom = Messages.message("warStatus.freedom");
        final String value = String.valueOf(index);
        g.drawString(Messages.message("warStatus.crown"), x, base);
        g.drawString(freedom, x + width - fm.stringWidth(freedom), base);
        final int vx = x + (width - fm.stringWidth(value)) / 2;
        g.drawString(value, vx, base);
        if (trend != 0) paintTrend(g, vx + fm.stringWidth(value) + gap, base,
                                   fm.getAscent() * 2 / 3, trend > 0);
        y += fm.getHeight() + gap / 2;

        // The scale, with marks at the limits.
        final int bar = this.lib.scaleInt(16);
        g.setColor(DARK);
        g.fillRect(x - 1, y - 1, width + 2, bar + 2);
        g.setPaint(new GradientPaint(x, 0, CROWN, x + width / 2, 0, EVEN));
        g.fillRect(x, y, width / 2, bar);
        g.setPaint(new GradientPaint(x + width / 2, 0, EVEN, x + width, 0, FREEDOM));
        g.fillRect(x + width / 2, y, width - width / 2, bar);
        final int at = x + width * index / 100;
        g.setColor(new Color(0, 0, 0, 130));
        g.fillRect(at, y, x + width - at, bar);
        g.setColor(TEXT);
        for (int limit : new int[] { this.war.getDefeatLimit(this.spec),
                                     this.war.getVictoryLimit(this.spec) }) {
            int mark = x + width * limit / 100;
            g.drawLine(mark, y, mark, y + bar - 1);
        }
        g.setColor(DARK);
        final int half = Math.max(2, this.lib.scaleInt(3));
        g.fillRect(at - half, y - 2, 2 * half, bar + 4);
        g.setColor(Color.WHITE);
        g.fillRect(at - half + 1, y - 1, 2 * half - 2, bar + 2);
        y += bar + gap;

        // In words.
        g.setColor(TEXT);
        fm = g.getFontMetrics();
        center(g, Messages.message(this.war.getDescriptionKey(this.spec)),
               x, width, y + fm.getAscent());
        y += fm.getHeight() + gap / 2;

        // The foreign intervention.
        g.setFont(getSmallFont(false));
        fm = g.getFontMetrics();
        final int needed = this.spec.getInteger(GameOptions.INTERVENTION_BELLS);
        final int bells = (this.war.hasAid()) ? needed
            : Math.min(needed, this.war.get(Field.BELLS));
        final int thin = this.lib.scaleInt(7);
        g.setColor(DARK);
        g.fillRect(x - 1, y - 1, width + 2, thin + 2);
        g.setColor(EVEN);
        g.fillRect(x, y, (needed <= 0) ? width
            : (int)((long)width * bells / needed), thin);
        g.setColor(TEXT);
        for (int i = 0; i < WarStatus.AID_STEPS - 1; i++) {
            int mark = x + (int)((long)width * WarStatus.getAidBells(i, 1000) / 1000);
            g.drawLine(mark, y, mark, y + thin - 1);
        }
        y += thin;
        final int step = this.war.getAidStep();
        center(g, Messages.message((this.war.hasAid())
                ? StringTemplate.template("warStatus.aid.landed")
                : StringTemplate.template("warStatus.next."
                        + WarStatus.getAidKey(step))
                    .addAmount("%number%", bells)
                    .addAmount("%total%", WarStatus.getAidBells(step, needed))),
            x, width, y + fm.getAscent());
        g.dispose();
    }

    private static void center(Graphics2D g, String text, int x, int width,
                               int base) {
        g.drawString(text,
            x + (width - g.getFontMetrics().stringWidth(text)) / 2, base);
    }

    private static void paintTrend(Graphics2D g, int x, int base, int size,
                                   boolean up) {
        final int[] xs = { x, x + size, x + size / 2 };
        final int[] ys = (up) ? new int[] { base, base, base - size }
            : new int[] { base - size, base - size, base };
        g.fillPolygon(xs, ys, 3);
    }
}
