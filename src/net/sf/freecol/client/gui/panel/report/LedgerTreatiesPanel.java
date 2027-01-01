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
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ToolTipManager;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Turn;


/** Wars and treaties: a bar through the years for each two countries. */
public final class LedgerTreatiesPanel extends LedgerPanel {

    private static final Map<String, Color> COLORS = new LinkedHashMap<>();
    static {
        COLORS.put(Stance.WAR.name(), new Color(0xb3261e));
        COLORS.put(Stance.CEASE_FIRE.name(), new Color(0xd99a3c));
        COLORS.put(Stance.PEACE.name(), new Color(138, 127, 112, 110));
        COLORS.put(Stance.ALLIANCE.name(), new Color(0x257de0));
    }


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public LedgerTreatiesPanel(FreeColClient freeColClient) {
        super(freeColClient, "ledgerTreatiesAction");
    }


    /**
     * {@inheritDoc}
     */
    @Override
    protected String getRows() { return "[grow, fill][]"; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void build() {
        final List<LedgerBook.Treaties> rows = new ArrayList<>(this.book.getTreaties());
        rows.removeIf(t -> !t.isSpecial());
        // Our own first, then between Europeans, then the rest
        rows.sort((a, b) -> {
                final int d = Integer.compare(rank(a), rank(b));
                return (d != 0) ? d : Integer.compare(a.from.firstKey(), b.from.firstKey());
            });
        final JPanel sheet = new Paper(new MigLayout("wrap 1, fill, insets " + px(8),
                "[grow, fill]", "[grow, fill]"));
        if (rows.isEmpty()) {
            sheet.add(written(Messages.message("report.ledger.onlyPeace")), "aligny top, growy 0");
        } else {
            sheet.add(new Bars(rows), "wmin 0");
        }
        final JScrollPane scroll = new JScrollPane(sheet,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        reportPanel.add(scroll, "wmin 0, hmin 0");
    }

    private int rank(LedgerBook.Treaties t) {
        final Player a = getCountry(t.a), b = getCountry(t.b);
        return (t.a == this.book.me || t.b == this.book.me) ? 0
            : (a != null && b != null && a.isEuropean() && b.isEuropean()) ? 1 : 2;
    }


    /** The bars. */
    private final class Bars extends JComponent {

        private final List<LedgerBook.Treaties> rows;
        private final List<String> names = new ArrayList<>();

        Bars(List<LedgerBook.Treaties> rows) {
            this.rows = rows;
            setFont(font());
            for (LedgerBook.Treaties t : rows) {
                final boolean turned = t.b == book.me;
                this.names.add(Messages.message(StringTemplate
                    .template("report.ledger.pair")
                    .addName("%a%", getCountryName((turned) ? t.b : t.a))
                    .addName("%b%", getCountryName((turned) ? t.a : t.b))));
            }
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        private int row() { return getFont().getSize() * 2; }

        private int left() {
            int w = 0;
            for (String s : this.names) {
                w = Math.max(w, getFontMetrics(getFont()).stringWidth(s));
            }
            return Math.min(getWidth() / 2, w + px(12));
        }

        private double x(int turn) {
            return left() + (double)(turn - book.first) * (getWidth() - left() - px(8))
                / Math.max(1, book.last - book.first);
        }

        /** {@inheritDoc} */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(px(600), row() * (this.rows.size() + 3));
        }

        private int until(LedgerBook.Treaties t, int from) {
            final Integer next = t.from.higherKey(from);
            return (next == null) ? book.last : next;
        }

        /** {@inheritDoc} */
        @Override
        public String getToolTipText(MouseEvent e) {
            final int i = e.getY() / row() - 1;
            if (i < 0 || i >= this.rows.size()) return null;
            final LedgerBook.Treaties t = this.rows.get(i);
            for (Map.Entry<Integer, String> f : t.from.entrySet()) {
                final int to = until(t, f.getKey());
                if (f.getValue().isEmpty() || e.getX() < x(f.getKey())
                    || e.getX() > x(to)) continue;
                return Messages.message(StringTemplate.template("report.ledger.period")
                    .addName("%stance%", name(f.getValue()))
                    .addName("%from%", when(f.getKey()))
                    .addName("%to%", (t.from.higherKey(f.getKey()) == null)
                        ? Messages.message("report.ledger.now") : when(to)));
            }
            return null;
        }

        private String name(String stance) {
            return (stance.equals(Ledger.HIDDEN))
                ? Messages.message("report.ledger.unknown")
                : Messages.getName(Stance.valueOf(stance));
        }

        /** {@inheritDoc} */
        @Override
        protected void paintComponent(Graphics graphics) {
            final Graphics2D g = (Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                               RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                               RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(getFont());
            final FontMetrics fm = g.getFontMetrics();
            final int r = row(), up = fm.getAscent() / 2 - 1, s = getFont().getSize();
            int x = left();
            for (Map.Entry<String, Color> c : COLORS.entrySet()) {
                g.setColor(c.getValue());
                g.fillRect(x, r / 2 - s / 2, s, s);
                g.setColor(ink());
                g.drawString(name(c.getKey()), x + s + px(6), r / 2 + up);
                x += s + px(26) + fm.stringWidth(name(c.getKey()));
            }
            for (int i = 0; i < this.rows.size(); i++) {
                final int y = r * (i + 1) + r / 2;
                g.setColor(ink());
                final String n = this.names.get(i);
                g.drawString(n, Math.max(0, left() - px(12) - fm.stringWidth(n)), y + up);
                final LedgerBook.Treaties t = this.rows.get(i);
                for (Map.Entry<Integer, String> f : t.from.entrySet()) {
                    final Color c = COLORS.get(f.getValue());
                    if (c == null) continue;
                    final boolean thin = f.getValue().equals(Stance.PEACE.name());
                    final int h = (thin) ? Math.max(2, r / 6) : r * 2 / 3;
                    final double from = x(f.getKey()), to = x(until(t, f.getKey()));
                    g.setColor(c);
                    g.fill(new java.awt.geom.Rectangle2D.Double(from, y - h / 2.0,
                            Math.max(2, to - from - 1), h));
                }
            }
            g.setColor(ink());
            final int span = Turn.getTurnYear(book.last) - Turn.getTurnYear(book.first),
                step = (span <= 10) ? 1 : (span <= 50) ? 5 : (span <= 200) ? 20 : 50;
            for (int t = book.first; t <= book.last; t++) {
                final int year = Turn.getTurnYear(t);
                if (year % step != 0 || (t > book.first
                        && year == Turn.getTurnYear(t - 1))) continue;
                final String n = Integer.toString(year);
                g.drawString(n, Math.min(getWidth() - fm.stringWidth(n),
                        (int)x(t) - fm.stringWidth(n) / 2),
                    r * (this.rows.size() + 1) + r / 2 + up);
            }
            g.dispose();
        }
    }
}
