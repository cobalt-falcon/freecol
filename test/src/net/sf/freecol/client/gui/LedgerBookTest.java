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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import net.sf.freecol.client.gui.panel.report.LedgerBook;
import net.sf.freecol.client.gui.panel.report.LedgerBook.What;
import net.sf.freecol.client.gui.panel.report.LedgerChart;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Ledger.Figure;
import net.sf.freecol.common.model.Ledger.Kind;
import net.sf.freecol.common.model.Ledger.Town;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.util.test.FreeColTestCase;


/** Looking back in a ledger (alpha 12). */
public class LedgerBookTest extends FreeColTestCase {

    private static final int US = 0, THEM = 1, TRIBE = 2;

    private Ledger ledger;


    /** Turn 3 is the first. */
    private LedgerBook book(boolean all, int now) {
        final Ledger l = this.ledger
            = new Ledger(4, 3, new ArrayList<>(List.of("us", "them", "tribe")));
        if (all) l.setTerrain("");
        l.putLand(3, 0, US);
        l.putLand(3, 1, Ledger.NOBODY);
        l.put(3, Kind.TOWNS, "a", new Town(US, 0, 0, 2, "Ours").toString());
        l.put(3, Kind.FIGURES, "0", Ledger.figures(1, 5, 3, 0, 100, 2, 7, 10));
        l.put(3, Kind.GOODS, "furs", "4,1000"); // From before we kept count

        l.putLand(5, 1, THEM);
        l.put(5, Kind.TOWNS, "b", new Town(THEM, 1, 0, -1, "Theirs").toString());
        l.put(5, Kind.FIGURES, "1", Ledger.figures(1, 4, 9, 2, 50, -1, -1, -1));
        l.put(5, Kind.STANCES, "0.1", Stance.PEACE.name());

        l.put(6, Kind.STANCES, "0.1", Stance.WAR.name());
        l.put(6, Kind.STANCES, "1.2", Ledger.HIDDEN);
        l.putLand(7, 1, US);
        l.put(7, Kind.TOWNS, "b", new Town(US, 1, 0, 3, "Theirs").toString());
        l.put(7, Kind.FIGURES, "0", Ledger.figures(2, 6, 4, 0, 150, 5, 9, 10));
        l.put(7, Kind.GOODS, "furs", "3,1200");
        l.put(8, Kind.FIGURES, "1", null);
        l.put(8, Kind.STANCES, "0.1", null);
        l.put(8, Kind.TOWNS, "a", null);
        return new LedgerBook(l, US, now);
    }

    private static List<What> what(LedgerBook b) {
        return b.getEvents().stream().map(e -> e.what).collect(Collectors.toList());
    }


    public void testCourse() {
        final LedgerBook b = book(false, 10);
        assertEquals(3, b.first);
        assertEquals(10, b.last);
        final int[] gold = b.getFigures(US, Figure.GOLD);
        assertEquals(Ledger.NOT_KNOWN, gold[2]);
        assertEquals(100, gold[3]);
        assertEquals("the same until it changes", 100, gold[6]);
        assertEquals(150, gold[7]);
        assertEquals(150, gold[10]);
        assertEquals("not met yet", Ledger.NOT_KNOWN, b.getFigures(THEM, Figure.GOLD)[4]);
        assertEquals(50, b.getFigures(THEM, Figure.GOLD)[5]);
        assertEquals("gone", Ledger.NOT_KNOWN, b.getFigures(THEM, Figure.GOLD)[8]);
        assertFalse(b.isThere(THEM, 8));
        assertEquals(1, b.getLand(US)[6]);
        assertEquals(2, b.getLand(US)[7]);
        assertEquals(1, b.getLand(THEM)[6]);
        assertEquals(0, b.getLand(THEM)[7]);

        final int[][] furs = b.getGoods().get("furs");
        assertEquals(Ledger.NOT_KNOWN, furs[0][2]);
        assertEquals(4, furs[0][3]);
        assertEquals(3, furs[0][9]);
        assertEquals("no income from before we kept count", 0, furs[1][3] - furs[1][0]);
        assertEquals(200, furs[1][7] - furs[1][3]);
    }

    public void testEvents() {
        assertEquals(List.of(What.SEEN, What.MET, What.WAR, What.TAKEN,
                             What.LOST, What.END_OF_COUNTRY), what(book(false, 10)));
        assertEquals(List.of(What.FOUNDED, What.NEW_COUNTRY, What.MET, What.WAR,
                             What.TAKEN, What.LOST, What.END_OF_COUNTRY),
                     what(book(true, 10)));
        final LedgerBook.Event e = book(true, 10).getEvents().get(4);
        assertEquals(7, e.turn);
        assertEquals(US, e.a);
        assertEquals(THEM, e.b);
        assertEquals("Theirs", e.town);
    }

    public void testMapForwardAndBack() {
        final LedgerBook b = book(false, 10);
        b.show(10);
        assertEquals(US, b.getOwner(1, 0));
        assertEquals(1, b.getTowns().size());
        b.show(5);
        assertEquals(THEM, b.getOwner(1, 0));
        assertEquals(2, b.getTowns().size());
        b.show(3);
        assertEquals(Ledger.NOBODY, b.getOwner(1, 0));
        assertEquals(Ledger.UNKNOWN, b.getOwner(2, 0));
        assertEquals(Ledger.UNKNOWN, b.getOwner(-1, 0));
        assertEquals(1, b.getTowns().size());
        b.show(7);
        assertEquals(US, b.getOwner(1, 0));
    }

    public void testTreaties() {
        final LedgerBook b = book(false, 10);
        for (LedgerBook.Treaties t : b.getTreaties()) {
            assertEquals(t.a == US, t.isSpecial());
            if (t.a != US) continue;
            assertEquals(List.of(5, 6, 8), new ArrayList<>(t.from.keySet()));
            assertEquals(Stance.WAR.name(), t.from.get(6));
        }
        assertEquals(2, b.getTreaties().size());
    }

    public void testEmpty() {
        final LedgerBook b = new LedgerBook(new Ledger(4, 3, new ArrayList<>()), -1, 1);
        assertTrue(b.getEvents().isEmpty());
        assertEquals(1, b.first);
        b.show(1);
        assertEquals(Ledger.UNKNOWN, b.getOwner(0, 0));
    }

    public void testRound() {
        for (int n : new int[] { 0, 1, 4, 5, 39, 40, 41, 999, 1001, 123456 }) {
            final int r = LedgerChart.round(n);
            assertTrue(n + " " + r, r >= n && r % 4 == 0 && r <= Math.max(4, 2 * n));
        }
    }
}
