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

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;


/**
 * A border agreement between two players of whom one may be native
 * (alpha 8, 2026-12-30, see .codex/NATIVE_DIPLOMACY.md): neither founds a
 * settlement or a fort near the settlements of the other, or takes land
 * from it.  One item makes it mutual.  It lasts until a war or until one
 * of them breaks it, and does not change the stance.
 */
public class BorderTradeItem extends TradeItem {

    public static final String TAG = "borderTradeItem";


    /**
     * Creates a new {@code BorderTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param source The source {@code Player}.
     * @param destination The destination {@code Player}.
     */
    public BorderTradeItem(Game game, Player source, Player destination) {
        super(game, Messages.nameKey("model.tradeItem.border"),
              source, destination);
    }

    /**
     * Creates a new {@code BorderTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is problem reading the stream.
     */
    public BorderTradeItem(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(game, xr);
    }


    /**
     * May two players make a border agreement?  Not two native nations
     * for now, and nobody who has no land here.  War is checked when it
     * is concluded, as the same agreement may make peace.
     *
     * @param a A {@code Player}.
     * @param b Another {@code Player}.
     * @return True if an agreement is possible.
     */
    public static boolean isPossible(Player a, Player b) {
        return a != null && b != null && a != b
            && (a.isEuropean() || b.isEuropean())
            && !a.isREF() && !b.isREF()
            && !a.isMetropole() && !b.isMetropole()
            && !a.isUnknownEnemy() && !b.isUnknownEnemy()
            && a.getStance(b) != Stance.UNCONTACTED
            && Player.boundStance(a, b) == null
            // A client only knows its own side
            && !a.hasBorderAgreement(b) && !b.hasBorderAgreement(a);
    }


    // Interface TradeItem

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isValid() {
        return isPossible(getSource(), getDestination());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isUnique() {
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getLabel() {
        return StringTemplate.key("model.tradeItem.border.name");
    }

    /**
     * {@inheritDoc}
     *
     * Costs and brings nothing by itself; the AI weighs it by its
     * character.
     */
    @Override
    public int evaluateFor(Player player) {
        return 0;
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
        return o instanceof BorderTradeItem && super.equals(o);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return 31 * super.hashCode() + 13;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "[" + getId() + " border]";
    }
}
