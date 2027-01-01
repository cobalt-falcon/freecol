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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Ledger.Figure;
import net.sf.freecol.common.model.Ledger.Kind;
import net.sf.freecol.common.model.Ledger.Page;
import net.sf.freecol.common.model.Ledger.Town;
import net.sf.freecol.common.model.Stance;


/**
 * A ledger, laid out to look back in: the map of any turn, the course of
 * every figure, and what happened.
 */
public final class LedgerBook {

    /** Something that happened. */
    public static enum What { FOUNDED, SEEN, LOST, TAKEN, MET, WAR, CEASE_FIRE,
                              PEACE, ALLIANCE, NEW_COUNTRY, END_OF_COUNTRY }

    public static final class Event {
        public final int turn;
        public final What what;
        /** The countries, b is NOBODY if there is one. */
        public final int a, b;
        /** The settlement, or null. */
        public final String town;

        private Event(int turn, What what, int a, int b, String town) {
            this.turn = turn;
            this.what = what;
            this.a = a;
            this.b = b;
            this.town = town;
        }
    }

    /** How two countries stood, from a turn on. */
    public static final class Treaties {
        public final int a, b;
        /** From a turn, up to the next one: a stance, HIDDEN, or empty. */
        public final java.util.TreeMap<Integer, String> from = new java.util.TreeMap<>();

        private Treaties(int a, int b) {
            this.a = a;
            this.b = b;
        }

        /**
         * Is there anything else than peace?
         *
         * @return True if there is.
         */
        public boolean isSpecial() {
            return this.from.values().stream().anyMatch(s ->
                !s.isEmpty() && !s.equals(Ledger.HIDDEN)
                    && !s.equals(Stance.PEACE.name()));
        }
    }


    public final Ledger ledger;

    /** The first and the last turn. */
    public final int first, last;

    /** Is everything in it, as after the end of the game? */
    public final boolean all;

    /** The number of who is looking. */
    public final int me;

    private final int countries;
    private final int[][][] figures; // Country, figure, turn
    private final int[][] land; // Country, turn
    private final Map<String, int[][]> goods = new LinkedHashMap<>();
    private final Map<String, Treaties> treaties = new LinkedHashMap<>();
    private final List<Event> events = new ArrayList<>();

    // The map, at the turn that was asked last
    private int shown = 0, next = 0;
    private final int[] map;
    private final Map<String, Town> towns = new LinkedHashMap<>();


    /**
     * @param ledger The {@code Ledger} that the server sent.
     * @param me The number of who is looking.
     * @param now The turn it is now.
     */
    public LedgerBook(Ledger ledger, int me, int now) {
        final List<Page> pages = ledger.getPages();
        this.ledger = ledger;
        this.me = me;
        this.all = ledger.getTerrain() != null;
        this.first = (pages.isEmpty()) ? now : pages.get(0).turn;
        this.last = Math.max(now, ledger.getLastTurn());
        this.countries = ledger.getPlayers().size();
        this.map = new int[ledger.getWidth() * ledger.getHeight()];
        Arrays.fill(this.map, Ledger.UNKNOWN);

        this.figures = new int[this.countries][Figure.values().length][];
        this.land = new int[this.countries][this.last + 1];
        for (int[][] f : this.figures) {
            for (int i = 0; i < f.length; i++) {
                f[i] = new int[this.last + 1];
                Arrays.fill(f[i], Ledger.NOT_KNOWN);
            }
        }
        read(pages);
    }

    private void read(List<Page> pages) {
        final int[] owner = this.map.clone(), count = new int[this.countries];
        final Map<String, Town> known = new LinkedHashMap<>();
        int i = 0;
        for (int t = this.first; t <= this.last; t++) {
            for (int c = 0; c < this.countries; c++) {
                for (int[] f : this.figures[c]) f[t] = f[t - 1];
            }
            for (int[][] g : this.goods.values()) {
                for (int[] f : g) f[t] = f[t - 1];
            }
            for (; i < pages.size() && pages.get(i).turn <= t; i++) {
                final Page p = pages.get(i);
                p.getLand().forEach((tile, o) -> {
                        if (owner[tile] >= 0) count[owner[tile]]--;
                        owner[tile] = o;
                        if (o >= 0) count[o]++;
                    });
                readTowns(p, known);
                readFigures(p);
                readTreaties(p);
            }
            for (int c = 0; c < this.countries; c++) this.land[c][t] = count[c];
        }
    }

    private void add(int turn, What what, int a, int b, String town) {
        this.events.add(new Event(turn, what, a, b, town));
    }

    private void readTowns(Page p, Map<String, Town> known) {
        p.get(Kind.TOWNS).forEach((id, v) -> {
                final Town now = Town.of(v), old = known.get(id);
                if (now == null) {
                    known.remove(id);
                    if (old != null) add(p.turn, What.LOST, old.owner, Ledger.NOBODY, old.name);
                    return;
                }
                known.put(id, now);
                if (old != null && old.owner != now.owner) {
                    add(p.turn, What.TAKEN, now.owner, old.owner, now.name);
                } else if (old == null && p.turn > this.first) {
                    add(p.turn, (this.all || now.owner == this.me) ? What.FOUNDED
                        : What.SEEN, now.owner, Ledger.NOBODY, now.name);
                }
            });
    }

    private void readFigures(Page p) {
        p.get(Kind.FIGURES).forEach((n, v) -> {
                final int c = Integer.parseInt(n);
                final int[] f = Ledger.numbers(v);
                final boolean before = this.figures[c][0][p.turn - 1] >= 0;
                for (int k = 0; k < this.figures[c].length; k++) {
                    this.figures[c][k][p.turn] = (f == null || k >= f.length)
                        ? Ledger.NOT_KNOWN : f[k];
                }
                if (f == null && before) {
                    add(p.turn, What.END_OF_COUNTRY, c, Ledger.NOBODY, null);
                } else if (f != null && !before && this.all && p.turn > this.first) {
                    add(p.turn, What.NEW_COUNTRY, c, Ledger.NOBODY, null);
                }
            });
        p.get(Kind.GOODS).forEach((id, v) -> {
                final int[] f = Ledger.numbers(v);
                if (f == null) return;
                final int[][] g = this.goods.computeIfAbsent(id, k -> {
                        // What was earned before we kept count is no income
                        final int[][] n = new int[2][this.last + 1];
                        Arrays.fill(n[0], 0, p.turn, Ledger.NOT_KNOWN);
                        Arrays.fill(n[1], 0, p.turn, f[1]);
                        return n;
                    });
                g[0][p.turn] = f[0];
                g[1][p.turn] = f[1];
            });
    }

    private void readTreaties(Page p) {
        p.get(Kind.STANCES).forEach((pair, v) -> {
                final String[] n = pair.split("\\.");
                final Treaties t = this.treaties.computeIfAbsent(pair, k ->
                    new Treaties(Integer.parseInt(n[0]), Integer.parseInt(n[1])));
                final String old = (t.from.isEmpty()) ? "" : t.from.lastEntry().getValue();
                t.from.put(p.turn, v);
                if (v.isEmpty() || v.equals(Ledger.HIDDEN)
                    || old.equals(Ledger.HIDDEN)) return;
                final boolean peace = v.equals(Stance.PEACE.name());
                if (old.isEmpty() && peace) {
                    if (p.turn > this.first && (t.a == this.me || t.b == this.me)) {
                        add(p.turn, What.MET, t.a, t.b, null);
                    }
                } else {
                    try {
                        add(p.turn, What.valueOf(v), t.a, t.b, null);
                    } catch (IllegalArgumentException iae) {
                        ; // Nothing to tell
                    }
                }
            });
    }


    /**
     * Turn the map to a turn.
     *
     * @param turn The turn.
     */
    public void show(int turn) {
        if (turn < this.shown) { // From the start again
            Arrays.fill(this.map, Ledger.UNKNOWN);
            this.towns.clear();
            this.next = 0;
        }
        final List<Page> pages = this.ledger.getPages();
        for (; this.next < pages.size() && pages.get(this.next).turn <= turn; this.next++) {
            final Page p = pages.get(this.next);
            p.getLand().forEach((t, o) -> this.map[t] = o);
            p.get(Kind.TOWNS).forEach((id, v) -> {
                    final Town t = Town.of(v);
                    if (t == null) this.towns.remove(id); else this.towns.put(id, t);
                });
        }
        this.shown = turn;
    }

    /**
     * Who had a tile, at the turn that is shown?
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @return The number, NOBODY, or UNKNOWN, also beside the map.
     */
    public int getOwner(int x, int y) {
        final int w = this.ledger.getWidth();
        return (x < 0 || y < 0 || x >= w || y >= this.ledger.getHeight())
            ? Ledger.UNKNOWN : this.map[y * w + x];
    }

    /**
     * Which settlements were there, at the turn that is shown?
     *
     * @return The settlements.
     */
    public Collection<Town> getTowns() {
        return this.towns.values();
    }

    public int countCountries() {
        return this.countries;
    }

    /**
     * Get the course of a figure.
     *
     * @param country The number of the country.
     * @param figure The {@code Figure}.
     * @return A value for each turn, NOT_KNOWN where it is not.
     */
    public int[] getFigures(int country, Figure figure) {
        return this.figures[country][figure.ordinal()];
    }

    /**
     * Get the land of a country through the years.
     *
     * @param country The number of the country.
     * @return The number of tiles for each turn.
     */
    public int[] getLand(int country) {
        return this.land[country];
    }

    /**
     * Is a country there at a turn, as far as we know?
     *
     * @param country The number of the country.
     * @param turn The turn.
     * @return True if it is.
     */
    public boolean isThere(int country, int turn) {
        return this.figures[country][0][turn] >= 0;
    }

    /**
     * Get the goods that are traded in Europe.
     *
     * @return For each type identifier the prices, and the income so far.
     */
    public Map<String, int[][]> getGoods() {
        return this.goods;
    }

    public List<Event> getEvents() {
        return this.events;
    }

    /**
     * How did the countries stand to each other?
     *
     * @return For each pair that knew each other how that went.
     */
    public Collection<Treaties> getTreaties() {
        return this.treaties.values();
    }
}
