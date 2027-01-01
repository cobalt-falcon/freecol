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

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a colony has no defenders left: the server asks
 * the winner whether to take it over or to plunder it, and the client
 * sends it back with the answer.
 */
public class FallenColonyMessage extends AttributeMessage {

    public static final String TAG = "fallenColony";
    private static final String AMOUNT_TAG = "amount";
    private static final String COLONY_TAG = "colony";
    private static final String DESTINATION_TAG = "destination";
    private static final String PLUNDER_TAG = "plunder";
    private static final String UNIT_TAG = "unit";


    /**
     * Create the question.
     *
     * @param unit The {@code Unit} that won.
     * @param colony The {@code Colony} that fell.
     * @param destination Our {@code Colony} that the goods go to, if any.
     * @param amount The amount of goods to carry off.
     */
    public FallenColonyMessage(Unit unit, Colony colony, Colony destination,
                               int amount) {
        super(TAG, UNIT_TAG, unit.getId(), COLONY_TAG, colony.getId(),
              AMOUNT_TAG, String.valueOf(amount));

        if (destination != null) {
            setStringAttribute(DESTINATION_TAG, destination.getId());
        }
    }

    /**
     * Create the answer.
     *
     * @param unit The {@code Unit} that won.
     * @param colony The {@code Colony} that fell.
     * @param plunder True to plunder it, false to take it over.
     */
    public FallenColonyMessage(Unit unit, Colony colony, boolean plunder) {
        super(TAG, UNIT_TAG, unit.getId(), COLONY_TAG, colony.getId(),
              PLUNDER_TAG, String.valueOf(plunder));
    }

    /**
     * Create a new {@code FallenColonyMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public FallenColonyMessage(@SuppressWarnings("unused") Game game,
                               FreeColXMLReader xr) throws XMLStreamException {
        super(TAG, xr, UNIT_TAG, COLONY_TAG, DESTINATION_TAG, AMOUNT_TAG,
              PLUNDER_TAG);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public MessagePriority getPriority() {
        return Message.MessagePriority.LATE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        final Game game = freeColClient.getGame();
        final Unit unit = game.getFreeColGameObject(
            getStringAttribute(UNIT_TAG), Unit.class);
        final Colony colony = game.getFreeColGameObject(
            getStringAttribute(COLONY_TAG), Colony.class);
        final Colony destination = (hasAttribute(DESTINATION_TAG))
            ? game.getFreeColGameObject(getStringAttribute(DESTINATION_TAG),
                                        Colony.class)
            : null;
        if (unit == null || colony == null) return;

        igc(freeColClient).fallenColonyHandler(unit, colony, destination,
            getIntegerAttribute(AMOUNT_TAG, 0));
        clientGeneric(freeColClient);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        return igc(freeColServer).fallenColony(serverPlayer,
            getStringAttribute(UNIT_TAG), getStringAttribute(COLONY_TAG),
            getBooleanAttribute(PLUNDER_TAG, Boolean.FALSE));
    }
}
