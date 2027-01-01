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
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Turn;


/**
 * A chart on paper: the course of a few things through the years, as lines,
 * or as piles for a number of turns together.
 */
public final class LedgerChart extends JComponent {

    /** One of the things. */
    public static final class Line {
        public final String name;
        public final Color color;
        /** A value for each turn, below zero where it is not known. */
        public final int[] values;
        /** Make it stand out? */
        public final boolean strong;

        public Line(String name, Color color, int[] values, boolean strong) {
            this.name = name;
            this.color = color;
            this.values = values;
            this.strong = strong;
        }
    }

    /** How many turns are together in one pile. */
    private static final int TOGETHER = 10;

    private final int first, last;
    private List<Line> lines = new ArrayList<>();
    private boolean piles = false;
    private int pointed = -1;


    /**
     * @param first The first turn.
     * @param last The last turn.
     */
    public LedgerChart(int first, int last) {
        this.first = first;
        this.last = Math.max(last, first + 1);
        setFont(LedgerPanel.font());
        ToolTipManager.sharedInstance().registerComponent(this);
        final MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) { point(e.getX()); }

                @Override
                public void mouseExited(MouseEvent e) { point(-1); }
            };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }


    /**
     * Show something.
     *
     * @param lines The {@code Line}s.  For piles the values are what was
     *     earned so far.
     * @param piles Show piles instead of lines?
     */
    public void show(List<Line> lines, boolean piles) {
        this.lines = lines;
        this.piles = piles;
        repaint();
    }

    public List<Line> getLines() {
        return this.lines;
    }

    private int left() { return getFontMetrics(getFont()).stringWidth("000000"); }

    private int right() {
        int w = 0;
        for (Line l : this.lines) {
            w = Math.max(w, getFontMetrics(getFont()).stringWidth(l.name));
        }
        return Math.min(getWidth() / 3, w + 3 * getFont().getSize());
    }

    private int bottom() { return getFont().getSize() * 2; }

    private void point(int x) {
        final int w = getWidth() - left() - right();
        final int at = (x < left() || x > getWidth() - right() || w <= 0) ? -1
            : this.first + Math.round((x - left()) / (float)w * (this.last - this.first));
        if (at != this.pointed) {
            this.pointed = at;
            repaint();
        }
    }

    /** What a pile holds of one thing. */
    private int earned(Line l, int pile) {
        final int from = this.first + pile * TOGETHER,
            to = Math.min(this.last, from + TOGETHER);
        final int a = (from < l.values.length) ? l.values[from] : 0,
            b = l.values[Math.min(to, l.values.length - 1)];
        return Math.max(0, b - a);
    }

    private int countPiles() {
        return Math.max(1, (this.last - this.first + TOGETHER - 1) / TOGETHER);
    }

    /** A round number that is not less, and can be divided by four. */
    public static int round(int n) {
        for (int p = 1;; p *= 10) {
            for (int k : new int[] { 4, 8, 12, 20, 24, 40 }) {
                if (k * p >= n) return k * p;
            }
        }
    }


    // Override JComponent

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(30 * getFont().getSize(), 15 * getFont().getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText(MouseEvent e) {
        if (this.pointed < 0) return null;
        final StringBuilder sb = new StringBuilder("<html>");
        final List<Line> sorted = new ArrayList<>(this.lines);
        if (this.piles) {
            final int n = Math.min(countPiles() - 1, (this.pointed - this.first) / TOGETHER);
            final int from = this.first + n * TOGETHER;
            int total = 0;
            for (Line l : this.lines) total += earned(l, n);
            sb.append(LedgerPanel.when(from)).append(" \u2013 ")
                .append(LedgerPanel.when(Math.min(this.last, from + TOGETHER)))
                .append("<br>").append(Messages.message("report.ledger.total"))
                .append(": ").append(total);
            for (Line l : this.lines) {
                if (earned(l, n) > 0) line(sb, l, earned(l, n));
            }
        } else {
            final int t = this.pointed;
            sb.append(LedgerPanel.when(t));
            sorted.sort((a, b) -> Integer.compare(at(b, t), at(a, t)));
            for (Line l : sorted) {
                if (at(l, t) >= 0) line(sb, l, at(l, t));
            }
        }
        return sb.toString();
    }

    private static int at(Line l, int turn) {
        return (turn < l.values.length) ? l.values[turn] : -1;
    }

    private static void line(StringBuilder sb, Line l, int value) {
        sb.append("<br>").append(l.name.replace("&", "&amp;").replace("<", "&lt;"))
            .append(": ").append(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        final Graphics2D g = (Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                           RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                           RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(getFont());
        final FontMetrics fm = g.getFontMetrics();
        final int w = getWidth(), h = getHeight(), x0 = left(), x1 = w - right(),
            y0 = h - bottom(), y1 = fm.getHeight(), up = fm.getAscent() / 2 - 1;
        if (x1 <= x0 || y0 <= y1) return;

        int top = 4;
        if (this.piles) {
            for (int i = 0; i < countPiles(); i++) {
                int sum = 0;
                for (Line l : this.lines) sum += earned(l, i);
                top = Math.max(top, sum);
            }
        } else {
            for (Line l : this.lines) {
                for (int v : l.values) top = Math.max(top, v);
            }
        }
        top = round(top);
        final double high = (double)(y0 - y1) / top,
            wide = (double)(x1 - x0) / (this.last - this.first);

        final Color faint = new Color(44, 28, 14, 60);
        for (int i = 0; i <= 4; i++) {
            final int y = (int)Math.round(y0 - top * i / 4 * high);
            g.setColor(faint);
            g.drawLine(x0, y, x1, y);
            g.setColor(LedgerPanel.ink());
            final String s = Integer.toString(top * i / 4);
            g.drawString(s, x0 - fm.stringWidth(s) - 6, y + up);
        }
        years(g, fm, x0, wide, h - fm.getDescent() - 2, x1);

        if (this.piles) {
            final double each = TOGETHER * wide, bar = Math.max(2, each * 0.62);
            for (int i = 0; i < countPiles(); i++) {
                double y = y0;
                for (Line l : this.lines) {
                    final double v = earned(l, i) * high;
                    if (v <= 0) continue;
                    g.setColor(l.color);
                    final double x = x0 + i * each + (each - bar) / 2;
                    g.fill(new java.awt.geom.Rectangle2D.Double(x, y - v,
                            Math.min(bar, x1 - x), Math.max(1, v - 1)));
                    y -= v;
                }
            }
        } else {
            for (Line l : this.lines) {
                final Path2D path = new Path2D.Double();
                boolean down = false;
                for (int t = this.first; t <= this.last && t < l.values.length; t++) {
                    if (l.values[t] < 0) {
                        down = false;
                        continue;
                    }
                    final double x = x0 + (t - this.first) * wide,
                        y = y0 - l.values[t] * high;
                    if (down) path.lineTo(x, y); else path.moveTo(x, y);
                    down = true;
                }
                final float f = (l.strong) ? 3.6f : 2f;
                for (float s : new float[] { f + 1.8f, f }) {
                    g.setColor((s > f) ? LedgerPanel.ink() : l.color);
                    g.setStroke(new BasicStroke(s, BasicStroke.CAP_ROUND,
                                                BasicStroke.JOIN_ROUND));
                    g.draw(path);
                }
            }
        }
        g.setStroke(new BasicStroke(1f));
        if (this.pointed >= 0) {
            g.setColor(new Color(44, 28, 14, 150));
            final double x = x0 + (this.pointed - this.first) * wide;
            g.draw(new Line2D.Double(x, y1, x, y0));
        }
        names(g, fm, x1 + 8, y0, y1, high, up);
        g.dispose();
    }

    /** The years below the chart. */
    private void years(Graphics2D g, FontMetrics fm, int x0, double wide, int y,
                       int x1) {
        g.setColor(LedgerPanel.ink());
        final int span = Turn.getTurnYear(this.last) - Turn.getTurnYear(this.first);
        int step = 1;
        for (int k : new int[] { 1, 2, 5, 10, 20, 25, 50, 100, 200 }) {
            step = k;
            if (span / k <= 10) break;
        }
        int end = Integer.MIN_VALUE;
        for (int t = this.first; t <= this.last; t++) {
            final int year = Turn.getTurnYear(t);
            if (year % step != 0 || (t > this.first && year == Turn.getTurnYear(t - 1))) continue;
            final String s = Integer.toString(year);
            final int x = (int)(x0 + (t - this.first) * wide) - fm.stringWidth(s) / 2;
            if (x < end || x > x1) continue;
            g.drawString(s, x, y);
            end = x + fm.stringWidth(s) + 8;
        }
    }

    /** The names, each at the end of its line when there is room. */
    private void names(Graphics2D g, FontMetrics fm, int x, int y0, int y1,
                       double high, int up) {
        final int n = this.lines.size(),
            row = Math.min(fm.getHeight(), y0 / Math.max(1, n));
        final List<Line> sorted = new ArrayList<>(this.lines);
        final double[] y = new double[n];
        if (this.piles) {
            java.util.Collections.reverse(sorted);
            for (int i = 0; i < n; i++) y[i] = y1 + row * (i + 1);
        } else {
            sorted.sort((a, b) -> Integer.compare(at(b, this.last), at(a, this.last)));
            for (int i = 0; i < n; i++) {
                y[i] = y0 - Math.max(0, at(sorted.get(i), this.last)) * high;
                if (i > 0) y[i] = Math.max(y[i], y[i - 1] + row);
            }
            double limit = y0;
            for (int i = n - 1; i >= 0; i--) {
                y[i] = Math.min(y[i], limit);
                limit = y[i] - row;
            }
        }
        for (int i = 0; i < n; i++) {
            final Line l = sorted.get(i);
            new LedgerPanel.Swatch(l.color, getFont().getSize() - 2)
                .paintIcon(this, g, x, (int)y[i] - getFont().getSize() / 2 + 1);
            g.setColor(LedgerPanel.ink());
            String s = l.name;
            final int room = getWidth() - x - getFont().getSize() - 4;
            while (s.length() > 3 && fm.stringWidth(s) > room) {
                s = s.substring(0, s.length() - 2) + "\u2026";
            }
            g.drawString(s, x + getFont().getSize() + 4, (int)y[i] + up);
        }
    }
}
