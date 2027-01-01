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

package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * A player asks for the ledger, and the server sends what he may see.
 */
public class LedgerMessage extends ObjectMessage {

    public static final String TAG = "ledger";


    /**
     * Ask for the ledger, or send it.
     *
     * @param ledger The {@code Ledger}, null to ask.
     */
    public LedgerMessage(Ledger ledger) {
        super(TAG);

        appendChild(ledger);
    }

    /**
     * Create a new {@code LedgerMessage} from a stream.
     *
     * @param game The {@code Game}.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is a problem reading the stream.
     */
    public LedgerMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr);

        Ledger ledger = null;
        while (xr.moreTags()) {
            final String tag = xr.getLocalName();
            if (Ledger.TAG.equals(tag) && ledger == null) {
                ledger = xr.readFreeColObject(game, Ledger.class);
            } else {
                expected(Ledger.TAG, tag);
            }
            xr.expectTag(tag);
        }
        xr.expectTag(TAG);
        appendChild(ledger);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public boolean currentPlayerMessage() {
        return false; // To look back is possible at any time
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
        igc(freeColClient).ledgerHandler(getChild(0, Ledger.class));
        clientGeneric(freeColClient);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        return igc(freeColServer).getLedger(serverPlayer);
    }
}
