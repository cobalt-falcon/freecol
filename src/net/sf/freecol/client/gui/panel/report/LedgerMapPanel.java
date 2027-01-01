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
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.Timer;
import javax.swing.ToolTipManager;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.client.gui.panel.WorldMap;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Ledger.Town;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileType;


/** The map of the world through the years. */
public final class LedgerMapPanel extends LedgerPanel {

    /** How long a turn stays, in milliseconds. */
    private static final int PACE = 120;

    /** How many lines of what happened to show. */
    private static final int LINES = 40;

    private History map;
    private JSlider slider;
    private JLabel year;
    private JButton play;
    private JPanel legend;
    private JPanel events;
    private Timer timer;


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public LedgerMapPanel(FreeColClient freeColClient) {
        super(freeColClient, "ledgerMapAction");
    }


    /**
     * {@inheritDoc}
     */
    @Override
    protected String getRows() { return "[grow, fill][][]"; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void build() {
        this.map = new History();
        this.legend = new Paper(new MigLayout("wrap 2, insets " + px(8)
            + ", gap " + px(4) + " 0", "[grow, fill][right]"));
        this.events = new Paper(new MigLayout("wrap 1, insets " + px(8)
            + ", gap 0 " + px(4), "[grow, fill]"));
        final JPanel side = new JPanel(new MigLayout("wrap 1, fill, insets 0, gap "
                + px(8), "[grow, fill]", "[43%!, fill][grow, fill]"));
        side.setOpaque(false);
        side.add(scroll(this.legend), "hmin 0");
        side.add(scroll(this.events), "hmin 0");

        final JPanel top = new JPanel(new MigLayout("fill, insets 0, gap " + px(8),
                "[grow, fill][" + px(300) + "!, fill]", "[grow, fill]"));
        top.setOpaque(false);
        top.add(this.map, "wmin 0, hmin " + px(200));
        top.add(side, "hmin 0");
        reportPanel.add(top, "hmin 0");

        this.timer = new Timer(PACE, ae -> {
                if (this.slider.getValue() >= this.book.last) {
                    stop();
                } else {
                    this.slider.setValue(this.slider.getValue() + 1);
                }
            });
        this.play = Utility.localizedButton("report.ledger.play");
        this.play.setName("play");
        this.play.addActionListener(ae -> {
                if (this.timer.isRunning()) {
                    stop();
                    return;
                }
                if (this.slider.getValue() >= this.book.last) {
                    this.slider.setValue(this.book.first);
                }
                this.play.setText(Messages.message("report.ledger.pause"));
                this.timer.start();
            });
        this.slider = new JSlider(this.book.first,
            Math.max(this.book.first + 1, this.book.last), this.book.last);
        this.slider.setEnabled(this.book.last > this.book.first);
        this.play.setEnabled(this.slider.isEnabled());
        this.slider.setOpaque(false);
        this.slider.addChangeListener(ce -> show(this.slider.getValue()));
        this.year = new JLabel();
        this.year.setFont(FontLibrary.getScaledFont("header-plain-small"));
        this.year.setForeground(small("").getForeground());

        final JPanel control = new JPanel(new MigLayout("insets 0, gap " + px(8),
                "[][][][grow, fill][" + px(190) + "!, right]"));
        control.setOpaque(false);
        control.add(this.play, "w " + px(110) + "!");
        control.add(step("\u25c0", -1));
        control.add(step("\u25b6", 1));
        control.add(this.slider);
        control.add(this.year);
        reportPanel.add(control);
        show(this.book.last);
    }

    private JScrollPane scroll(JPanel panel) {
        final JScrollPane ret = new JScrollPane(panel,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        ret.setBorder(null);
        ret.getVerticalScrollBar().setUnitIncrement(16);
        return ret;
    }

    private JButton step(String sign, int n) {
        final JButton ret = new JButton(sign);
        ret.setToolTipText(Messages.message((n < 0) ? "report.ledger.back"
                : "report.ledger.on"));
        ret.addActionListener(ae -> {
                stop();
                this.slider.setValue(this.slider.getValue() + n);
            });
        return ret;
    }

    private void stop() {
        this.timer.stop();
        this.play.setText(Messages.message("report.ledger.play"));
    }

    private void show(int value) {
        final int turn = Math.min(value, this.book.last); // Of a book with one page
        this.book.show(turn);
        this.year.setText(when(turn));
        this.map.repaint();

        this.legend.removeAll();
        this.legend.add(written(Messages.message("report.ledger.country")));
        this.legend.add(written(Messages.message("report.ledger.tiles")));
        final List<Integer> countries = new ArrayList<>();
        for (int c = 0; c < this.book.countCountries(); c++) {
            if (this.book.getLand(c)[turn] > 0) countries.add(c);
        }
        countries.sort((a, b) -> Integer.compare(this.book.getLand(b)[turn],
                                                 this.book.getLand(a)[turn]));
        for (int c : countries) {
            final JLabel name = written(getCountryName(c));
            name.setIcon(new Swatch(getCountryColor(c), px(12)));
            this.legend.add(name, "wmin 0");
            this.legend.add(written(Integer.toString(this.book.getLand(c)[turn])));
        }

        this.events.removeAll();
        final List<LedgerBook.Event> all = this.book.getEvents();
        int n = 0;
        for (int i = all.size() - 1; i >= 0 && n < LINES; i--) {
            if (all.get(i).turn > turn) continue;
            final JTextArea line = Utility.getDefaultTextArea(
                when(all.get(i).turn) + ": " + tell(all.get(i)), 20);
            line.setFont(font());
            line.setForeground(ink());
            line.setOpaque(false);
            line.setSize(px(262), Short.MAX_VALUE); // For the right height
            this.events.add(line, "wmin 0, h " + line.getPreferredSize().height + "!");
            n++;
        }
        if (n == 0) {
            this.events.add(written(Messages.message("report.ledger.nothing")));
        }
        for (JPanel p : List.of(this.legend, this.events)) {
            p.revalidate();
            p.repaint();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        if (this.timer != null) this.timer.stop();
        super.removeNotify();
    }


    /** The map, at the turn that is shown in the book. */
    private final class History extends WorldMap {

        /** For a game that is over, as sent. */
        private final TileType[] types;

        History() {
            super((book.all) ? new Rectangle(0, 0, book.ledger.getWidth(),
                                             book.ledger.getHeight())
                : getKnownArea(getGame().getMap()));
            if (book.all) {
                final java.util.Map<String, TileType> by = new HashMap<>();
                for (TileType t : getSpecification().getTileTypeList()) {
                    by.put(t.getSuffix(), t);
                }
                final String[] s = book.ledger.getTerrain().split(",", -1);
                this.types = new TileType[s.length];
                for (int i = 0; i < s.length; i++) this.types[i] = by.get(s[i]);
            } else {
                this.types = null;
            }
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        /** {@inheritDoc} */
        @Override
        protected TileType getType(int x, int y) {
            if (this.types != null) return this.types[y * book.ledger.getWidth() + x];
            final Tile t = getGame().getMap().getTile(x, y);
            return (t == null) ? null : t.getType();
        }

        /** {@inheritDoc} */
        @Override
        protected void paintOver(Graphics2D g) {
            final double t = getTileWidth();
            final Color dark
                = net.sf.freecol.client.gui.ImageLibrary.getMinimapBackgroundColor();
            final List<List<Line2D>> borders = new ArrayList<>();
            for (int c = 0; c < book.countCountries(); c++) borders.add(null);
            g.setStroke(new BasicStroke(0.8f));
            final Rectangle a = getArea();
            for (int y = a.y; y < a.y + a.height; y++) {
                for (int x = a.x; x < a.x + a.width; x++) {
                    final int o = book.getOwner(x, y);
                    if (o == Ledger.NOBODY) continue;
                    final Shape shape = getShape(x, y);
                    if (o == Ledger.UNKNOWN) { // Not seen yet
                        if (getType(x, y) == null) continue;
                        g.setColor(dark);
                        g.fill(shape);
                        g.draw(shape);
                        continue;
                    }
                    final Color c = getCountryColor(o);
                    final Player p = getCountry(o);
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(),
                            (p != null && p.isIndian()) ? 95 : 140));
                    g.fill(shape);
                    if (borders.get(o) == null) borders.set(o, new ArrayList<>());
                    edges(x, y, o, borders.get(o));
                }
            }
            final float thin = (float)Math.max(1, Math.min(2, t / 9));
            for (float width : new float[] { thin * 1.9f, thin }) {
                g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND,
                                            BasicStroke.JOIN_ROUND));
                for (int c = 0; c < borders.size(); c++) {
                    if (borders.get(c) == null) continue;
                    g.setColor((width > thin) ? ink() : getCountryColor(c));
                    for (Line2D l : borders.get(c)) g.draw(l);
                }
            }
            g.setStroke(new BasicStroke(1.2f));
            for (Town town : book.getTowns()) {
                final Shape shape = getMark(town);
                g.setColor(getCountryColor(town.owner));
                g.fill(shape);
                g.setColor(ink());
                g.draw(shape);
            }
        }

        /** The sides where the land of a country ends. */
        private void edges(int x, int y, int o, List<Line2D> lines) {
            final int q = y & 1;
            final double h = getTileWidth() / 2;
            final Point2D c = getCenter(x, y);
            final double cx = c.getX(), cy = c.getY();
            if (book.getOwner(x + q, y - 1) != o) {
                lines.add(new Line2D.Double(cx, cy - h / 2, cx + h, cy));
            }
            if (book.getOwner(x - 1 + q, y - 1) != o) {
                lines.add(new Line2D.Double(cx, cy - h / 2, cx - h, cy));
            }
            if (book.getOwner(x + q, y + 1) != o) {
                lines.add(new Line2D.Double(cx + h, cy, cx, cy + h / 2));
            }
            if (book.getOwner(x - 1 + q, y + 1) != o) {
                lines.add(new Line2D.Double(cx - h, cy, cx, cy + h / 2));
            }
        }

        /** A square for Europeans, a tent for natives; larger for more people. */
        private Shape getMark(Town town) {
            final Point2D c = getCenter(town.x, town.y);
            final double r = Math.max(2.5, getTileWidth() / 6)
                * (1 + Math.min(1, Math.sqrt(Math.max(1, town.people)) / 5));
            final Player p = getCountry(town.owner);
            if (p == null || !p.isIndian()) {
                return new Rectangle2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r);
            }
            final Path2D ret = new Path2D.Double();
            ret.moveTo(c.getX(), c.getY() - r - 1);
            ret.lineTo(c.getX() + r + 1, c.getY() + r);
            ret.lineTo(c.getX() - r - 1, c.getY() + r);
            ret.closePath();
            return ret;
        }

        /** {@inheritDoc} */
        @Override
        public String getToolTipText(MouseEvent e) {
            final Point2D at = toMap(e.getPoint());
            Town best = null;
            double far = Math.max(10, getTileWidth());
            for (Town t : book.getTowns()) {
                final double d = getCenter(t.x, t.y).distance(at);
                if (d < far) {
                    far = d;
                    best = t;
                }
            }
            if (best == null) return null;
            return Messages.message((best.people < 0)
                ? StringTemplate.template("report.ledger.town")
                    .addName("%town%", best.name)
                    .addName("%country%", getCountryName(best.owner))
                : StringTemplate.template("report.ledger.townPeople")
                    .addName("%town%", best.name)
                    .addName("%country%", getCountryName(best.owner))
                    .addAmount("%number%", best.people));
        }
    }
}
