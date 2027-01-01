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
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.util.Utils;


/**
 * A native nation makes peace with another one at the request of a
 * European (alpha 10, 2026-12-31, see .codex/NATIVE_RIVALRY.md).  The
 * other nation has to agree too, see NativeDiplomacy.
 */
public class MediateTradeItem extends TradeItem {

    public static final String TAG = "mediateTradeItem";

    /** The native {@code Player} to make peace with. */
    private Player enemy;


    /**
     * Creates a new {@code MediateTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param source The native {@code Player} that is asked.
     * @param destination The European {@code Player} that asks.
     * @param enemy The native {@code Player} to make peace with.
     */
    public MediateTradeItem(Game game, Player source, Player destination,
                            Player enemy) {
        super(game, Messages.nameKey("model.tradeItem.mediate"),
              source, destination);

        this.enemy = enemy;
    }

    /**
     * Creates a new {@code MediateTradeItem} instance.
     *
     * @param game The enclosing {@code Game}.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is problem reading the stream.
     */
    public MediateTradeItem(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(game, xr);
    }


    /** @return Whom they make peace with. */
    public Player getEnemy() { return this.enemy; }

    /**
     * Can a player ask natives to make peace with others?  Only if both
     * know him, and he takes no side.  Whether there is a war is up to
     * them to say, a client may not know.
     *
     * @param natives The native {@code Player} that is asked.
     * @param player The European {@code Player} that asks.
     * @param enemy The other native {@code Player}.
     * @return True if so.
     */
    public static boolean isPossible(Player natives, Player player, Player enemy) {
        return natives != null && player != null && enemy != null
            && natives.isIndian() && enemy.isIndian() && natives != enemy
            && player.isEuropean()
            && player.getStance(natives) == Stance.PEACE
            && player.getStance(enemy) == Stance.PEACE;
    }


    // Interface TradeItem

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isValid() {
        return isPossible(getSource(), getDestination(), this.enemy);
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
        return StringTemplate.template(Messages
            .descriptionKey("model.tradeItem.mediate"))
            .addStringTemplate("%nation%", this.enemy.getNationLabel());
    }

    /**
     * {@inheritDoc}
     *
     * Natives weigh it by what they hold against each other.
     */
    @Override
    public int evaluateFor(Player player) {
        return 0;
    }


    // Override FreeColObject

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        MediateTradeItem o = copyInCast(other, MediateTradeItem.class);
        if (o == null || !super.copyIn(o)) return false;
        this.enemy = getGame().updateRef(o.getEnemy());
        return true;
    }


    // Serialization

    private static final String ENEMY_TAG = "enemy";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(ENEMY_TAG, this.enemy);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.enemy = xr.findFreeColGameObject(getGame(), ENEMY_TAG,
                                              Player.class, (Player)null, true);
    }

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
        return o instanceof MediateTradeItem
            && Utils.equals(this.enemy, ((MediateTradeItem)o).enemy)
            && super.equals(o);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return 31 * super.hashCode() + Utils.hashCode(this.enemy);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "[" + getId() + " mediate "
            + ((this.enemy == null) ? "null" : this.enemy.getId()) + "]";
    }
}
