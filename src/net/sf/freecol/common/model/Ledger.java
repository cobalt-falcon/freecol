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

package net.sf.freecol.common.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * What happened through the years: for every turn what changed of the
 * land, the settlements, the figures of the countries, the trade with
 * Europe, and the treaties.  The server keeps one for the whole world and
 * one of what each human player saw (LedgerKeeper), and sends a player
 * what he may know.
 *
 * Countries are numbers here, places in the list of player identifiers.
 */
public class Ledger extends FreeColObject {

    public static final String TAG = "ledger";

    /** What is kept next to the land, each with a key and a value. */
    public static enum Kind {
        /** Settlement identifier: a {@link Town}. */
        TOWNS,
        /** Number of a country: its {@link Figure}s. */
        FIGURES,
        /** Goods type: price in Europe, and income from it so far. */
        GOODS,
        /** Two numbers of countries, lowest first: their stance. */
        STANCES,
        /** ADVISER: whether the adviser tells of treaties of others. */
        NOTES;

        private String tag() {
            return toString().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The figures of a country, in this order. */
    public static enum Figure {
        SETTLEMENTS, UNITS, ARMY, FLEET, GOLD, PEOPLE, SCORE, TAX
    }

    /** Key of a note: the adviser knows the treaties of others. */
    public static final String ADVISER = "adviser";

    /** Nobody owns the land, and the land was never seen. */
    public static final int NOBODY = -1, UNKNOWN = -2;

    /** A figure that is not known. */
    public static final int NOT_KNOWN = -1;

    /** A stance that is not known (to an adviser). */
    public static final String HIDDEN = "HIDDEN";


    /** A settlement as it was. */
    public static final class Town {
        public final int owner, x, y, people;
        public final String name;

        /**
         * @param owner The number of the owner.
         * @param x The x coordinate.
         * @param y The y coordinate.
         * @param people How many people live there, NOT_KNOWN if hidden.
         * @param name The name.
         */
        public Town(int owner, int x, int y, int people, String name) {
            this.owner = owner;
            this.x = x;
            this.y = y;
            this.people = people;
            this.name = name;
        }

        /**
         * Read a settlement from its written form.
         *
         * @param value The value.
         * @return The {@code Town}, null if it is gone.
         */
        public static Town of(String value) {
            if (value == null || value.isEmpty()) return null;
            final String[] s = value.split(",", 5);
            return new Town(Integer.parseInt(s[0]), Integer.parseInt(s[1]),
                Integer.parseInt(s[2]), Integer.parseInt(s[3]), s[4]);
        }

        /** {@inheritDoc} */
        @Override
        public String toString() {
            return this.owner + "," + this.x + "," + this.y + ","
                + this.people + "," + this.name;
        }
    }

    /** What changed in one turn. */
    public static final class Page {

        public final int turn;

        /** Tile (y * width + x) to owner. */
        private final java.util.Map<Integer, Integer> land = new LinkedHashMap<>();

        private final java.util.Map<Kind, java.util.Map<String, String>> entries
            = new EnumMap<>(Kind.class);

        private Page(int turn) {
            this.turn = turn;
        }

        public java.util.Map<Integer, Integer> getLand() {
            return this.land;
        }

        /**
         * What changed of a kind.
         *
         * @param kind The {@code Kind}.
         * @return Keys with their new values, empty for what is gone.
         */
        public java.util.Map<String, String> get(Kind kind) {
            return this.entries.getOrDefault(kind, java.util.Map.of());
        }

        private java.util.Map<String, String> make(Kind kind) {
            return this.entries.computeIfAbsent(kind, k -> new LinkedHashMap<>());
        }

        private boolean isEmpty() {
            return this.land.isEmpty() && this.entries.isEmpty();
        }
    }


    /** The size of the map. */
    private int width = 0, height = 0;

    /** The identifiers of the countries. */
    private List<String> players = new ArrayList<>();

    /** The terrain, a type for each tile, only if it may be shown. */
    private String terrain = null;

    private final List<Page> pages = new ArrayList<>();

    // How it is now, built from the pages
    private int[] land = new int[0];
    private final java.util.Map<Kind, java.util.Map<String, String>> state
        = new EnumMap<>(Kind.class);


    /** Trivial constructor for reading. */
    public Ledger() {
        setId(TAG);
    }

    /**
     * Start a new ledger.
     *
     * @param width The width of the map.
     * @param height The height of the map.
     * @param players The list of player identifiers, which may be shared.
     */
    public Ledger(int width, int height, List<String> players) {
        this();

        this.players = players;
        setSize(width, height);
    }


    private void setSize(int width, int height) {
        this.width = width;
        this.height = height;
        this.land = new int[width * height];
        Arrays.fill(this.land, UNKNOWN);
    }

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public List<String> getPlayers() {
        return this.players;
    }

    /**
     * Get the number of a country.
     *
     * @param player The {@code Player}.
     * @return The number, NOBODY if it is not in this ledger.
     */
    public int indexOf(Player player) {
        return (player == null) ? NOBODY : this.players.indexOf(player.getId());
    }

    public String getTerrain() {
        return this.terrain;
    }

    public void setTerrain(String terrain) {
        this.terrain = terrain;
    }

    public List<Page> getPages() {
        return this.pages;
    }

    /**
     * Get the last turn that was written.
     *
     * @return The turn number, zero if there is nothing.
     */
    public int getLastTurn() {
        return (this.pages.isEmpty()) ? 0
            : this.pages.get(this.pages.size() - 1).turn;
    }

    private Page page(int turn) {
        if (getLastTurn() < turn || this.pages.isEmpty()) this.pages.add(new Page(turn));
        return this.pages.get(this.pages.size() - 1);
    }

    /**
     * Get what is known now of a kind.
     *
     * @param kind The {@code Kind}.
     * @return Keys and values.
     */
    public java.util.Map<String, String> getState(Kind kind) {
        return this.state.computeIfAbsent(kind, k -> new LinkedHashMap<>());
    }

    /**
     * Get the owner of a tile now.
     *
     * @param tile The place of the tile (y * width + x).
     * @return The number of the owner, NOBODY or UNKNOWN.
     */
    public int getLand(int tile) {
        return this.land[tile];
    }

    /**
     * Write down who owns a tile, if that changed.
     *
     * @param turn The turn, not before the last one.
     * @param tile The place of the tile (y * width + x).
     * @param owner The number of the owner, or NOBODY.
     */
    public void putLand(int turn, int tile, int owner) {
        if (this.land[tile] == owner) return;
        this.land[tile] = owner;
        page(turn).land.put(tile, owner);
    }

    /**
     * Write something down, if it changed.
     *
     * @param turn The turn, not before the last one.
     * @param kind The {@code Kind}.
     * @param key The key.
     * @param value The value, null or empty when it is gone.
     */
    public void put(int turn, Kind kind, String key, String value) {
        final java.util.Map<String, String> now = getState(kind);
        if (value == null) value = "";
        if (value.equals(now.getOrDefault(key, ""))) return;
        if (value.isEmpty()) {
            now.remove(key);
        } else {
            now.put(key, value);
        }
        page(turn).make(kind).put(key, value);
    }

    /**
     * What is not in this collection any more, is gone.
     *
     * @param turn The turn.
     * @param kind The {@code Kind}.
     * @param keys The keys that are still there.
     */
    public void keepOnly(int turn, Kind kind, Collection<String> keys) {
        for (String k : new ArrayList<>(getState(kind).keySet())) {
            if (!keys.contains(k)) put(turn, kind, k, null);
        }
    }

    /**
     * Write a page of another ledger down here.
     *
     * @param page The {@code Page}.
     * @param withLand Also the land?
     * @param kinds The {@code Kind}s to take.
     */
    public void copy(Page page, boolean withLand, Kind... kinds) {
        if (withLand) {
            page.land.forEach((t, o) -> putLand(page.turn, t, o));
        }
        for (Kind k : kinds) {
            page.get(k).forEach((key, v) -> put(page.turn, k, key, v));
        }
    }

    /**
     * Make the value with the figures of a country.
     *
     * @param figures The figures, in the order of {@link Figure}.
     * @return The value.
     */
    public static String figures(int... figures) {
        final StringBuilder sb = new StringBuilder();
        for (int f : figures) {
            if (sb.length() > 0) sb.append(',');
            sb.append(f);
        }
        return sb.toString();
    }

    /**
     * Read numbers from a value.
     *
     * @param value The value.
     * @return The numbers, null if there is nothing.
     */
    public static int[] numbers(String value) {
        return (value == null || value.isEmpty()) ? null
            : Arrays.stream(value.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    /**
     * The key for the stance of two countries.
     *
     * @param a The number of one.
     * @param b The number of the other.
     * @return The key.
     */
    public static String pair(int a, int b) {
        return Math.min(a, b) + "." + Math.max(a, b);
    }


    // Serialization

    private static final String HEIGHT_TAG = "height";
    private static final String LAND_TAG = "land";
    private static final String PAGE_TAG = "page";
    private static final String PLAYERS_TAG = "players";
    private static final String TERRAIN_TAG = "terrain";
    private static final String TURN_TAG = "turn";
    private static final String WIDTH_TAG = "width";


    /** Names of settlements can hold anything. */
    private static String pack(String s) {
        return s.replace("%", "%25").replace(";", "%3B").replace("=", "%3D");
    }

    private static String unpack(String s) {
        return s.replace("%3D", "=").replace("%3B", ";").replace("%25", "%");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(WIDTH_TAG, this.width);

        xw.writeAttribute(HEIGHT_TAG, this.height);

        xw.writeAttribute(PLAYERS_TAG, String.join(",", this.players));

        if (this.terrain != null) xw.writeAttribute(TERRAIN_TAG, this.terrain);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeChildren(xw);

        for (Page p : this.pages) {
            if (p.isEmpty()) continue;
            xw.writeStartElement(PAGE_TAG);

            xw.writeAttribute(TURN_TAG, p.turn);

            if (!p.land.isEmpty()) {
                // By owner, that is the shortest
                final java.util.Map<Integer, StringBuilder> by = new LinkedHashMap<>();
                p.land.forEach((t, o) -> {
                        StringBuilder sb = by.computeIfAbsent(o, k -> new StringBuilder());
                        if (sb.length() > 0) sb.append(',');
                        sb.append(t);
                    });
                final StringBuilder all = new StringBuilder();
                by.forEach((o, sb) -> {
                        if (all.length() > 0) all.append(';');
                        all.append(o).append('=').append(sb);
                    });
                xw.writeAttribute(LAND_TAG, all.toString());
            }
            for (Kind k : Kind.values()) {
                final java.util.Map<String, String> m = p.get(k);
                if (m.isEmpty()) continue;
                final StringBuilder sb = new StringBuilder();
                m.forEach((key, v) -> {
                        if (sb.length() > 0) sb.append(';');
                        sb.append(pack(key)).append('=').append(pack(v));
                    });
                xw.writeAttribute(k.tag(), sb.toString());
            }

            xw.writeEndElement();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        setSize(xr.getAttribute(WIDTH_TAG, 0), xr.getAttribute(HEIGHT_TAG, 0));

        this.players.clear();
        final String s = xr.getAttribute(PLAYERS_TAG, "");
        if (!s.isEmpty()) this.players.addAll(Arrays.asList(s.split(",")));

        this.terrain = xr.getAttribute(TERRAIN_TAG, (String)null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChildren(FreeColXMLReader xr) throws XMLStreamException {
        this.pages.clear();
        this.state.clear();

        super.readChildren(xr);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChild(FreeColXMLReader xr) throws XMLStreamException {
        if (PAGE_TAG.equals(xr.getLocalName())) {
            final int turn = xr.getAttribute(TURN_TAG, 0);
            final String l = xr.getAttribute(LAND_TAG, "");
            if (!l.isEmpty()) {
                for (String part : l.split(";")) {
                    final int i = part.indexOf('=');
                    final int owner = Integer.parseInt(part.substring(0, i));
                    for (String t : part.substring(i + 1).split(",")) {
                        putLand(turn, Integer.parseInt(t), owner);
                    }
                }
            }
            for (Kind k : Kind.values()) {
                final String v = xr.getAttribute(k.tag(), "");
                if (v.isEmpty()) continue;
                for (String part : v.split(";")) {
                    final int i = part.indexOf('=');
                    put(turn, k, unpack(part.substring(0, i)),
                        unpack(part.substring(i + 1)));
                }
            }
            xr.closeTag(PAGE_TAG);
        } else {
            super.readChild(xr);
        }
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }
}
