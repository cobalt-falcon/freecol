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
import net.sf.freecol.common.model.Game;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent to a player whose rebellion collapses, to ask whether
 * to submit to the crown, and the answer.
 */
public class RebellionCollapseMessage extends AttributeMessage {

    public static final String TAG = "rebellionCollapse";
    private static final String SUBMIT_TAG = "submit";


    /** Create the question. */
    public RebellionCollapseMessage() {
        super(TAG);
    }

    /**
     * Create the answer.
     *
     * @param submit True to submit, false to fight on.
     */
    public RebellionCollapseMessage(boolean submit) {
        super(TAG, SUBMIT_TAG, String.valueOf(submit));
    }

    /**
     * Create a new {@code RebellionCollapseMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public RebellionCollapseMessage(@SuppressWarnings("unused") Game game,
                                    FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, SUBMIT_TAG);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public MessagePriority getPriority() {
        return Message.MessagePriority.LAST;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        igc(freeColClient).rebellionCollapseHandler();
        clientGeneric(freeColClient);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        return igc(freeColServer).rebellionCollapse(serverPlayer,
            getBooleanAttribute(SUBMIT_TAG, Boolean.FALSE));
    }
}
