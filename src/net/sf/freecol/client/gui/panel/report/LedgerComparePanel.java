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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ledger.Figure;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;


/** All countries next to each other, and how each came where it is. */
public final class LedgerComparePanel extends LedgerPanel {

    /** What to compare. */
    private static enum Column {
        PEOPLE(Figure.PEOPLE), SETTLEMENTS(Figure.SETTLEMENTS), LAND(null),
        UNITS(Figure.UNITS), ARMY(Figure.ARMY), FLEET(Figure.FLEET),
        GOLD(Figure.GOLD), SCORE(Figure.SCORE);

        private final Figure figure;

        Column(Figure figure) {
            this.figure = figure;
        }

        private String key() {
            return "report.ledger.column." + toString().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private JPanel table;
    private LedgerChart chart;
    private Column sort;
    /** Europeans, natives, or all. */
    private int who;


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public LedgerComparePanel(FreeColClient freeColClient) {
        super(freeColClient, "ledgerCompareAction");
    }


    /**
     * {@inheritDoc}
     */
    @Override
    protected String getRows() { return "[][][grow, fill][]"; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void build() {
        this.who = (getMyPlayer().isIndian()) ? 1 : 0;
        reportPanel.add(choice(List.of("report.ledger.europeans",
                    "report.ledger.natives", "report.ledger.everybody"), this.who,
                n -> {
                    this.who = n;
                    refresh();
                }));
        this.table = new Paper(new MigLayout());
        reportPanel.add(this.table, "wmin 0, hmin pref");
        this.chart = new LedgerChart(this.book.first, this.book.last);
        final JPanel sheet = new Paper(new MigLayout("fill, insets " + px(8)));
        sheet.add(this.chart, "grow, hmin " + px(170));
        reportPanel.add(sheet, "wmin 0");
        refresh();
    }

    private int[] values(int country, Column column) {
        return (column.figure != null) ? this.book.getFigures(country, column.figure)
            : this.book.getLand(country);
    }

    private int now(int country, Column column) {
        return values(country, column)[this.book.last];
    }

    /** The place of a country for one figure. */
    private int place(List<Integer> countries, int country, Column column) {
        int ret = 1;
        for (int c : countries) {
            if (now(c, column) > now(country, column)) ret++;
        }
        return ret;
    }

    private List<Column> getColumns(List<Integer> countries) {
        final List<Column> ret = new ArrayList<>();
        for (Column c : Column.values()) {
            if (c == Column.UNITS && this.book.all) continue; // Its people will do
            if (this.who > 0 && c.ordinal() >= Column.FLEET.ordinal()) continue;
            boolean known = true; // Of all others
            for (int n : countries) {
                known &= n == this.book.me || now(n, c) >= 0;
            }
            if (known) ret.add(c);
        }
        return ret;
    }

    private void refresh() {
        final int last = this.book.last;
        final List<Integer> ever = getCountries();
        ever.removeIf(n -> {
                final Player p = getCountry(n);
                return p == null || this.who < 2 && p.isIndian() != (this.who == 1);
            });
        final List<Integer> countries = new ArrayList<>(ever);
        countries.removeIf(n -> !this.book.isThere(n, last));
        final List<Column> columns = getColumns(countries);
        if (!columns.contains(this.sort)) this.sort = columns.get(0);
        countries.sort((a, b) -> Integer.compare(now(b, this.sort), now(a, this.sort)));

        this.table.removeAll();
        final StringBuilder layout = new StringBuilder("[grow, fill]");
        for (Column c : columns) {
            final int w = getFontMetrics(font()).stringWidth(Messages.message(c.key()));
            layout.append("[").append(Math.max(px(88), w + px(20))).append("!, fill]");
        }
        this.table.setLayout(new MigLayout("wrap " + (columns.size() + 1)
            + ", insets " + px(8) + ", gap 0 0", layout.toString()));
        this.table.add(written(Messages.message(StringTemplate
                    .template("report.ledger.asOf").addName("%year%", when(last)))),
            "wmin 0");
        for (Column c : columns) {
            final JButton b = new JButton(Messages.message(c.key()));
            b.setName(c.key());
            b.setFont(font());
            b.setMargin(new java.awt.Insets(px(2), px(2), px(2), px(2)));
            if (c == this.sort) {
                b.setForeground(net.sf.freecol.client.gui.ImageLibrary
                    .getColor("color.palette.Gold"));
            }
            b.addActionListener(ae -> {
                    this.sort = c;
                    refresh();
                });
            this.table.add(b, "gap " + px(2) + " " + px(2) + " 0 " + px(4));
        }
        final String high = "h " + px((countries.size() > 9) ? 21 : 25) + "!";
        for (int n : countries) {
            final boolean me = n == this.book.me;
            final Cell name = new Cell(name(n), me, false, 0);
            name.setIcon(new Swatch(getCountryColor(n), px(12)));
            name.setHorizontalAlignment(SwingConstants.LEFT);
            this.table.add(name, "wmin 0, " + high);
            for (Column c : columns) {
                int most = 1;
                for (int k : countries) most = Math.max(most, now(k, c));
                final Cell cell = new Cell(Integer.toString(now(n, c)), me,
                    c == this.sort, (double)now(n, c) / most);
                if (now(n, c) > 0 && countries.size() > 1) cell.place = place(countries, n, c);
                this.table.add(cell, high);
            }
        }
        if (countries.isEmpty()) {
            this.table.add(written(Messages.message("report.ledger.nobody")), "span");
        }

        final List<LedgerChart.Line> lines = new ArrayList<>();
        for (int n : ever) {
            if (n == this.book.me) continue;
            lines.add(new LedgerChart.Line(name(n), getCountryColor(n), course(n), false));
        }
        if (ever.contains(this.book.me)) { // On top
            lines.add(new LedgerChart.Line(name(this.book.me),
                    getCountryColor(this.book.me), course(this.book.me), true));
        }
        this.chart.show(lines, false);
        this.table.revalidate();
        this.table.repaint();
    }

    /** The course of a figure, for as long as the country is there. */
    private int[] course(int n) {
        final int[] ret = values(n, this.sort).clone();
        for (int t = 0; t < ret.length; t++) {
            if (!this.book.isThere(n, t)) ret[t] = -1;
        }
        return ret;
    }

    private String name(int n) {
        return (n != this.book.me) ? getCountryName(n)
            : Messages.message(StringTemplate.template("report.ledger.us")
                .addName("%country%", getCountryName(n)));
    }


    /** A figure with its place, and a stripe for how much it is. */
    private final class Cell extends JLabel {

        private final boolean me, on;
        private final double part;
        private int place = 0;

        Cell(String text, boolean me, boolean on, double part) {
            super(text, SwingConstants.RIGHT);
            this.me = me;
            this.on = on;
            this.part = part;
            setFont(font());
            setForeground(ink());
            setBorder(javax.swing.BorderFactory.createEmptyBorder(0, px(4), px(2), px(8)));
        }

        /** {@inheritDoc} */
        @Override
        protected void paintComponent(Graphics graphics) {
            final Graphics2D g = (Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                               RenderingHints.VALUE_ANTIALIAS_ON);
            final int w = getWidth(), h = getHeight();
            if (this.me) {
                g.setColor(new Color(255, 243, 207, 150));
                g.fillRect(0, 0, w, h);
            }
            if (this.on) {
                g.setColor(new Color(91, 52, 23, 30));
                g.fillRect(0, 0, w, h);
            }
            g.setColor(new Color(44, 28, 14, 50));
            g.setStroke(new BasicStroke(1f));
            g.drawLine(0, 0, w, 0);
            if (this.part > 0) {
                final int r = h - px(6);
                if (this.place == 1) {
                    g.setColor(new Color(200, 135, 31));
                    g.fillOval(px(8), px(3), r, r);
                }
                g.setFont(net.sf.freecol.client.gui.FontLibrary
                    .getScaledFont("normal-plain-tiny"));
                g.setColor((this.place == 1) ? ink() : new Color(95, 72, 46));
                final String s = (this.place == 0) ? "" : Integer.toString(this.place);
                g.drawString(s, px(8) + (r - g.getFontMetrics().stringWidth(s)) / 2,
                    px(3) + (r + g.getFontMetrics().getAscent()) / 2 - px(1));
                g.setColor(new Color(122, 74, 23, 140));
                final int s2 = (int)Math.round(Math.max(0, this.part) * (w - px(44)));
                g.fillRect(w - px(8) - s2, h - px(4), s2, px(2));
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
