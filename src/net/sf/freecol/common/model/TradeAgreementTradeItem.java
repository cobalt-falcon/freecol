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
 * A trade agreement between two colonial players: each may trade in
 * the colonies of the other, with ships and wagon trains that get there.
 * One item makes it mutual.  It lasts until a war or until one of them
 * ends it, and does not change the stance.
 */
public class TradeAgreementTradeItem extends TradeItem {

    public static final String TAG = "tradeAgreementTradeItem";


    /**
     * Creates a new {@code TradeAgreementTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param source The source {@code Player}.
     * @param destination The destination {@code Player}.
     */
    public TradeAgreementTradeItem(Game game, Player source, Player destination) {
        super(game, Messages.nameKey("model.tradeItem.tradeAgreement"),
              source, destination);
    }

    /**
     * Creates a new {@code TradeAgreementTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is problem reading the stream.
     */
    public TradeAgreementTradeItem(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(game, xr);
    }


    /**
     * May two players make a trade agreement?  Colonial players (not
     * homelands or their expeditionary forces) that know each other,
     * are not sister colonies and have none yet.  A nation that is
     * always allowed to trade needs none.  War is checked when
     * it is concluded, as the same agreement may make peace.
     *
     * @param a A {@code Player}.
     * @param b Another {@code Player}.
     * @return True if an agreement is possible.
     */
    public static boolean isPossible(Player a, Player b) {
        return a != null && b != null && a != b
            && a.isEuropean() && b.isEuropean()
            && !a.isREF() && !b.isREF()
            && !a.isUnknownEnemy() && !b.isUnknownEnemy()
            && a.getStance(b) != Stance.UNCONTACTED
            && !Player.areSiblingStates(a, b)
            && !Player.tradesDespiteWar(a, b)
            && !a.hasTradeAgreement(b);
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
        return StringTemplate.key("model.tradeItem.tradeAgreement.name");
    }

    /**
     * {@inheritDoc}
     *
     * Worth a little to a player that can not trade with the other
     * yet; the AI weighs it further by its character.
     */
    @Override
    public int evaluateFor(Player player) {
        final Player other = getOther(player);
        return (player.canTradeWithColoniesOf(other)) ? 0 : 50;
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
        return o instanceof TradeAgreementTradeItem && super.equals(o);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return 31 * super.hashCode() + 11;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "[" + getId() + " tradeAgreement]";
    }
}
