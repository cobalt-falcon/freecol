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


/**
 * The server tells a player to show an event screen (2026-12-14): the
 * picture {@code image.flavor.event.<event>} with the header
 * {@code event.<event>}, where %name% is replaced by an optional name
 * (a settlement, a nation).  Each event is shown once per player per
 * game; the server keeps track.
 */
public class ShowEventMessage extends AttributeMessage {

    public static final String TAG = "showEvent";
    private static final String EVENT_TAG = "event";
    private static final String NAME_TAG = "name";
    private static final String NATION_TAG = "nation";


    /**
     * Create a new {@code ShowEventMessage}.
     *
     * @param event The event name.
     * @param name An optional name for the header, or null.
     * @param nation The short id of the other nation concerned, for its
     *     own picture, or null.
     */
    public ShowEventMessage(String event, String name, String nation) {
        super(TAG, EVENT_TAG, event);
        if (name != null) setStringAttribute(NAME_TAG, name);
        if (nation != null) setStringAttribute(NATION_TAG, nation);
    }

    /**
     * Create a new {@code ShowEventMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public ShowEventMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, EVENT_TAG, NAME_TAG, NATION_TAG);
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
        igc(freeColClient).showEventHandler(getStringAttribute(EVENT_TAG),
                                            getStringAttribute(NAME_TAG),
                                            getStringAttribute(NATION_TAG));
    }
}
