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

package net.sf.freecol.common.model;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;


/**
 * A trade item consisting of the world map of the source: what it knows
 * of the land and sea, handed over once.  The destination learns of the
 * tiles it never explored as the source last saw them, without units,
 * and gets no sight of them.  Later discoveries are not shared.
 */
public class MapTradeItem extends TradeItem {

    public static final String TAG = "mapTradeItem";

    /** A map is worth at most this much gold. */
    public static final int MAX_VALUE = 600;


    /**
     * Creates a new {@code MapTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param source The source {@code Player}.
     * @param destination The destination {@code Player}.
     */
    public MapTradeItem(Game game, Player source, Player destination) {
        super(game, Messages.nameKey("model.tradeItem.map"),
              source, destination);
    }

    /**
     * Creates a new {@code MapTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is problem reading the stream.
     */
    public MapTradeItem(Game game, FreeColXMLReader xr) throws XMLStreamException {
        super(game, xr);
    }


    /**
     * Count the tiles one player knows of and another not.  Only
     * meaningful where all tile knowledge is at hand, on the server.
     *
     * @param from The {@code Player} that knows.
     * @param to The {@code Player} that would learn.
     * @return The number of land tiles and of water tiles to learn.
     */
    public static int[] countNewTiles(Player from, Player to) {
        final int[] ret = { 0, 0 };
        final Map map = from.getGame().getMap();
        if (map == null) return ret;
        map.forEachTile(t -> t.isExploredBy(from) && !t.isExploredBy(to),
                        t -> ret[(t.isLand()) ? 0 : 1]++);
        return ret;
    }

    /**
     * The value in gold of what a map would teach: a land tile counts
     * double.
     *
     * @param from The {@code Player} that knows.
     * @param to The {@code Player} that would learn.
     * @return The value.
     */
    public static int getMapValue(Player from, Player to) {
        final int[] n = countNewTiles(from, to);
        return Math.min(MAX_VALUE, (2 * n[0] + n[1]) / 8);
    }


    /**
     * What a map costs the one that gives it away, judged by what it
     * knows itself: the map shows where its colonies are.
     *
     * @param giver The {@code Player} giving its map.
     * @return The cost, positive.
     */
    public static int getGiverCost(Player giver) {
        return Math.min(150, 20 + 15 * giver.getSettlementCount());
    }


    // Interface TradeItem

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isValid() {
        final Player source = getSource(), destination = getDestination();
        return source != null && destination != null && source != destination
            && (source.isEuropean() || destination.isEuropean());
    }

    /**
     * {@inheritDoc}
     *
     * Both sides may give a map in one agreement.
     */
    @Override
    public boolean isUnique() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getLabel() {
        return StringTemplate.template("model.tradeItem.map.description")
            .addStringTemplate("%nation%", getSource().getNationLabel());
    }

    /**
     * {@inheritDoc}
     *
     * To the receiver the map is worth what it teaches; what is known
     * already is worth nothing.  The giver judges by what it knows
     * itself: the more colonies the map shows, the more it tells.
     */
    @Override
    public int evaluateFor(Player player) {
        return (player == getDestination())
            ? getMapValue(getSource(), player)
            : -getGiverCost(player);
    }


    // Serialization

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object o) {
        return o instanceof MapTradeItem && super.equals(o);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return 31 * super.hashCode() + 7;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "[" + getId() + " map " + getSource().getSuffix()
            + "->" + getDestination().getSuffix() + "]";
    }
}
