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
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;


/**
 * The message sent to split a treasure in two.
 */
public class SplitTreasureMessage extends AttributeMessage {

    public static final String TAG = "splitTreasure";
    private static final String AMOUNT_TAG = "amount";
    private static final String UNIT_TAG = "unit";


    /**
     * Create a new {@code SplitTreasureMessage}.
     *
     * @param unit The treasure {@code Unit}.
     * @param amount The amount of gold to split off.
     */
    public SplitTreasureMessage(Unit unit, int amount) {
        super(TAG, UNIT_TAG, unit.getId(),
              AMOUNT_TAG, String.valueOf(amount));
    }

    /**
     * Create a new {@code SplitTreasureMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public SplitTreasureMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, UNIT_TAG, AMOUNT_TAG);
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
        ServerUnit unit;
        try {
            unit = serverPlayer.getOurFreeColGameObject(
                getStringAttribute(UNIT_TAG), ServerUnit.class);
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }

        return igc(freeColServer)
            .splitTreasure(serverPlayer, unit,
                getIntegerAttribute(AMOUNT_TAG, -1));
    }
}
