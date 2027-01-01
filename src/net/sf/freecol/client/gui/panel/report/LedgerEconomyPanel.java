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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Ledger.Figure;


/** What our country earned in Europe, and with what. */
public final class LedgerEconomyPanel extends LedgerPanel {

    /** Colors that can be told apart on paper, the last for the rest. */
    private static final Color[] COLORS = {
        new Color(0x257de0), new Color(0xf47230), new Color(0x00a383),
        new Color(0xe09a00), new Color(0xd9588c), new Color(0x8a7f70)
    };

    private LedgerChart chart;
    private javax.swing.JLabel none;


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public LedgerEconomyPanel(FreeColClient freeColClient) {
        super(freeColClient, "ledgerEconomyAction");
    }


    /**
     * {@inheritDoc}
     */
    @Override
    protected String getRows() { return "[][grow, fill][]"; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void build() {
        reportPanel.add(choice(List.of("report.ledger.income",
                    "report.ledger.treasury", "report.ledger.prices"), 0, this::show));
        this.chart = new LedgerChart(this.book.first, this.book.last);
        this.none = written(Messages.message("report.ledger.noIncome"));
        final JPanel sheet = new Paper(new MigLayout("wrap 1, fill, hidemode 3, insets "
                + px(8), "[grow, fill]", "[][grow, fill]"));
        sheet.add(this.none, "cell 0 0");
        sheet.add(this.chart, "cell 0 1, hmin " + px(260));
        reportPanel.add(sheet, "wmin 0");
        show(0);
    }

    /** The goods that earned something, what earned most first. */
    private List<String> getEarners() {
        final int last = this.book.last;
        final List<String> ret = new ArrayList<>();
        this.book.getGoods().forEach((id, g) -> {
                if (g[1][last] > 0) ret.add(id);
            });
        ret.sort((a, b) -> Integer.compare(this.book.getGoods().get(b)[1][last],
                                           this.book.getGoods().get(a)[1][last]));
        return ret;
    }

    private String getGoodsName(String id) {
        final GoodsType type = getSpecification().getGoodsType(id);
        final String name = (type == null) ? id : Messages.getName(type);
        return name.substring(0, 1).toUpperCase() + name.substring(1);
    }

    private void show(int what) {
        final List<LedgerChart.Line> lines = new ArrayList<>();
        final Map<String, int[][]> goods = this.book.getGoods();
        final List<String> earners = getEarners();
        final int most = COLORS.length - 1;
        switch (what) {
        case 0:
            final int[] rest = new int[this.book.last + 1];
            for (int i = 0; i < earners.size(); i++) {
                final int[] income = goods.get(earners.get(i))[1];
                if (i < most) {
                    lines.add(new LedgerChart.Line(getGoodsName(earners.get(i)),
                            COLORS[i], income, false));
                } else {
                    for (int t = 0; t < rest.length; t++) rest[t] += income[t];
                }
            }
            if (earners.size() > most) {
                lines.add(new LedgerChart.Line(Messages.message("report.ledger.rest"),
                        COLORS[most], rest, false));
            }
            break;
        case 1:
            lines.add(new LedgerChart.Line(Messages.message("report.ledger.treasury"),
                    COLORS[3], this.book.getFigures(this.book.me, Figure.GOLD), true));
            break;
        default: // The prices of what we sell, else of anything
            final List<String> ids = new ArrayList<>(earners);
            for (String id : goods.keySet()) {
                if (!ids.contains(id)) ids.add(id);
            }
            for (int i = 0; i < Math.min(most, ids.size()); i++) {
                lines.add(new LedgerChart.Line(getGoodsName(ids.get(i)), COLORS[i],
                        goods.get(ids.get(i))[0], false));
            }
            break;
        }
        this.none.setVisible(what == 0 && earners.isEmpty());
        this.chart.show(lines, what == 0);
    }
}
