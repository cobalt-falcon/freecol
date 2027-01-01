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

package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * An order to a settlement of a native nation, from the person who plays
 * the nation (2026-12-31, see .codex/NATIVE_PLAYER.md).
 */
public class NativeOrderMessage extends AttributeMessage {

    public static final String TAG = "nativeOrder";
    private static final String ORDER_TAG = "order";
    private static final String SETTLEMENT_TAG = "settlement";
    private static final String TILE_TAG = "tile";
    private static final String UNIT_TAG = "unit";
    private static final String VALUE_TAG = "value";

    /** What to do. */
    public static enum Order {
        /** Gather some goods first; the value is a NativeWork.Focus. */
        FOCUS,
        /** An inhabitant works on a tile from now on, or anywhere. */
        WORK,
        /** An inhabitant goes outside; the value is the role. */
        GO_OUT,
        /** Someone outside goes in and works again. */
        GO_IN,
        /** Give goods to someone at the gate: the value is "type amount". */
        LOAD,
        /** Take the goods of someone at the gate. */
        UNLOAD,
        /** Send a group to a tile to live there: "number name". */
        SEND,
        /** The whole settlement moves to a tile. */
        MOVE,
        /** Send the missionary away. */
        EXPEL,
        /** Somebody armed asks something of the settlement of others on
         * the tile; the value is what, a Demand. */
        DEMAND,
        /** Propose something to another nation, or go to war: "treaty
         * nation", or "HELP nation enemy". */
        TREATY
    }

    /** What to ask of a settlement of others. */
    public static enum Demand { FOOD, GOODS, ARMS, GOLD }

    /** What to agree on with another native nation; war needs no yes. */
    public static enum Treaty { PEACE, BORDER, FRIENDSHIP, HELP, WAR }


    /**
     * Create a new {@code NativeOrderMessage}.
     *
     * @param order The {@code Order}.
     * @param is The {@code IndianSettlement} it is for, null for a demand or
     *     a treaty.
     * @param unit The {@code Unit} it is for, if any.
     * @param tile The {@code Tile} it is about, if any.
     * @param value More about it, if needed.
     */
    public NativeOrderMessage(Order order, IndianSettlement is, Unit unit,
                              Tile tile, String value) {
        super(TAG, ORDER_TAG, order.toString(),
              SETTLEMENT_TAG, (is == null) ? null : is.getId(),
              UNIT_TAG, (unit == null) ? null : unit.getId(),
              TILE_TAG, (tile == null) ? null : tile.getId(),
              VALUE_TAG, value);
    }

    /**
     * Create a new {@code NativeOrderMessage} from a stream.
     *
     * @param game The {@code Game} to read within.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public NativeOrderMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, ORDER_TAG, SETTLEMENT_TAG, UNIT_TAG, TILE_TAG, VALUE_TAG);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public boolean currentPlayerMessage() {
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MessagePriority getPriority() {
        return Message.MessagePriority.NORMAL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final String unitId = getStringAttribute(UNIT_TAG),
            tileId = getStringAttribute(TILE_TAG);
        final Order order;
        final IndianSettlement is;
        Unit unit = null;
        Tile tile = null;
        try {
            order = Order.valueOf(getStringAttribute(ORDER_TAG));
            is = (order == Order.DEMAND || order == Order.TREATY) ? null
                : serverPlayer.getOurFreeColGameObject(
                    getStringAttribute(SETTLEMENT_TAG), IndianSettlement.class);
            if (unitId != null) {
                unit = serverPlayer.getOurFreeColGameObject(unitId, Unit.class);
            }
            if (tileId != null) {
                tile = serverPlayer.getGame()
                    .getFreeColGameObject(tileId, Tile.class);
                if (tile == null) {
                    return serverPlayer.clientError("Not a tile: " + tileId);
                }
            }
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
        return igc(freeColServer).nativeOrder(serverPlayer, order, is, unit,
            tile, getStringAttribute(VALUE_TAG));
    }
}
