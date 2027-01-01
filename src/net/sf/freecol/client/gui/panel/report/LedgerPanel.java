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

package net.sf.freecol.client.gui.panel.report;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Turn;


/**
 * A part of the ledger: how it came to be as it is.  The server sends what
 * we may know, and everything when the game is over.
 */
public abstract class LedgerPanel extends ReportPanel {

    /** What was sent, null if that failed. */
    protected final LedgerBook book;


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param key The name of the action, which is the title.
     */
    protected LedgerPanel(FreeColClient freeColClient, String key) {
        super(freeColClient, key);

        final Ledger ledger = igc().getLedger();
        this.book = (ledger == null) ? null
            : new LedgerBook(ledger, ledger.indexOf(getMyPlayer()),
                             getGame().getTurn().getNumber());
        reportPanel.removeAll();
        if (this.book == null) {
            reportPanel.add(Utility.localizedLabel("report.ledger.none"));
        } else {
            reportPanel.setLayout(new MigLayout("wrap 1, fill, insets " + px(10)
                + ", gap " + px(8), "[grow, fill]", getRows()));
            build();
            reportPanel.add(small(Messages.message((this.book.all)
                        ? "report.ledger.all" : "report.ledger.known")),
                "wmin 0");
        }
        scrollPane.setHorizontalScrollBarPolicy(
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        final Fit fit = new Fit(new MigLayout("fill, insets 0", "[grow, fill]",
                                              "[grow, fill]"));
        fit.add(reportPanel, "wmin 0");
        scrollPane.setViewportView(fit);
        getGUI().restoreSavedSize(this, new Dimension(px(1180), px(790)));
    }


    /**
     * Put the part together.
     */
    protected abstract void build();

    /**
     * How do the rows divide the height?
     *
     * @return The constraints for the rows, without that of the last line.
     */
    protected abstract String getRows();

    protected final int px(int n) {
        return Math.round(n * getImageLibrary().getScaleFactor());
    }

    /**
     * Get a country.
     *
     * @param n The number in the ledger.
     * @return The {@code Player}, or null.
     */
    protected final Player getCountry(int n) {
        return (n < 0) ? null : getGame().getFreeColGameObject(
            this.book.ledger.getPlayers().get(n), Player.class);
    }

    protected final String getCountryName(int n) {
        final Player p = getCountry(n);
        return (p == null) ? "?" : Messages.message(p.getCountryLabel());
    }

    protected final Color getCountryColor(int n) {
        final Player p = getCountry(n);
        final Color c = (p == null) ? null : p.getNationColor();
        return (c == null) ? Color.GRAY : c;
    }

    protected static String when(int turn) {
        return Messages.message(Turn.getTurnLabel(turn));
    }

    protected static Font font() {
        return FontLibrary.getScaledFont("normal-plain-smaller");
    }

    protected static Color ink() {
        return ImageLibrary.getColor("color.parchment.ink");
    }

    /** Words on paper. */
    protected static JLabel written(String text) {
        final JLabel ret = new JLabel(text);
        ret.setFont(font());
        ret.setForeground(ink());
        return ret;
    }

    /** Words on wood. */
    protected static JLabel small(String text) {
        final JLabel ret = new JLabel(text);
        ret.setFont(font());
        ret.setForeground(ImageLibrary.getColor("color.parchment.button"));
        return ret;
    }

    /**
     * Make a row of buttons, of which one is chosen.
     *
     * @param keys The message keys.
     * @param on The one that is chosen now.
     * @param choose What to do with the choice.
     * @return The row.
     */
    protected final JPanel choice(List<String> keys, int on, IntConsumer choose) {
        final JPanel ret = new JPanel(new MigLayout("insets 0, gap " + px(6)));
        ret.setOpaque(false);
        final ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < keys.size(); i++) {
            final int n = i;
            final JToggleButton b = new JToggleButton(Messages.message(keys.get(i)), i == on);
            b.setName(keys.get(i));
            b.addActionListener(ae -> choose.accept(n));
            group.add(b);
            ret.add(b);
        }
        return ret;
    }

    /** As wide as the window it is in, and as high when there is room. */
    private static class Fit extends JPanel implements Scrollable {

        public Fit(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        /** {@inheritDoc} */
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        /** {@inheritDoc} */
        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 16;
        }

        /** {@inheritDoc} */
        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return r.height;
        }

        /** {@inheritDoc} */
        @Override
        public boolean getScrollableTracksViewportWidth() { return true; }

        /** {@inheritDoc} */
        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null
                && getParent().getHeight() >= getMinimumSize().height;
        }
    }

    /** A sheet of paper. */
    protected static class Paper extends Fit {

        public Paper(LayoutManager layout) {
            super(layout);
        }

        /** {@inheritDoc} */
        @Override
        protected void paintComponent(Graphics g) {
            final BufferedImage paper
                = ImageLibrary.getUnscaledImage("image.background.Paper");
            final Graphics2D g2 = (Graphics2D)g.create();
            g2.setPaint(new TexturePaint(paper, new Rectangle(0, 0,
                        paper.getWidth(), paper.getHeight())));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }

    /** The color of a country, with a dark line around it. */
    protected static final class Swatch implements Icon {

        private final Color color;
        private final int size;

        public Swatch(Color color, int size) {
            this.color = color;
            this.size = size;
        }

        /** {@inheritDoc} */
        @Override
        public int getIconWidth() { return this.size; }

        /** {@inheritDoc} */
        @Override
        public int getIconHeight() { return this.size; }

        /** {@inheritDoc} */
        @Override
        public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
            g.setColor(ink());
            g.fillRect(x, y, this.size, this.size);
            g.setColor(this.color);
            g.fillRect(x + 1, y + 1, this.size - 2, this.size - 2);
        }
    }

    /**
     * Tell what happened.
     *
     * @param e The {@code Event}.
     * @return A line of text.
     */
    protected final String tell(LedgerBook.Event e) {
        final StringTemplate t = StringTemplate.template("report.ledger.event."
            + e.what.toString().toLowerCase(java.util.Locale.ROOT));
        final Player a = getCountry(e.a), b = getCountry(e.b);
        if (a != null) t.addStringTemplate("%a%", label(a));
        if (b != null) t.addStringTemplate("%b%", label(b));
        if (e.town != null) t.addName("%town%", e.town);
        return Messages.message(t);
    }

    /** A people needs its article, a country has none. */
    private static StringTemplate label(Player p) {
        return (p.isIndian()) ? p.getNationLabel() : p.getCountryLabel();
    }

    /**
     * Which countries were ever there, as far as we know?
     *
     * @return Their numbers, ourselves first.
     */
    protected final List<Integer> getCountries() {
        final List<Integer> ret = new ArrayList<>();
        for (int c = 0; c < this.book.countCountries(); c++) {
            final int[] f = this.book.getFigures(c, Ledger.Figure.SETTLEMENTS);
            for (int t = this.book.first; t <= this.book.last; t++) {
                if (f[t] >= 0) {
                    ret.add((c == this.book.me) ? 0 : ret.size(), c);
                    break;
                }
            }
        }
        return ret;
    }
}
