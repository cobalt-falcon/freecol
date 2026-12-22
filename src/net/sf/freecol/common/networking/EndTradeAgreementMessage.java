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
import net.sf.freecol.common.model.Player;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a player ends a trade agreement.
 */
public class EndTradeAgreementMessage extends AttributeMessage {

    public static final String TAG = "endTradeAgreement";
    private static final String PLAYER_TAG = "player";


    /**
     * Create a new {@code EndTradeAgreementMessage}.
     *
     * @param other The {@code Player} the agreement is with.
     */
    public EndTradeAgreementMessage(Player other) {
        super(TAG, PLAYER_TAG, other.getId());
    }

    /**
     * Create a new {@code EndTradeAgreementMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public EndTradeAgreementMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, PLAYER_TAG);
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
        final String id = getStringAttribute(PLAYER_TAG);
        final Player other = freeColServer.getGame()
            .getFreeColGameObject(id, Player.class);
        if (!(other instanceof ServerPlayer)) {
            return serverPlayer.clientError("Not a player: " + id);
        }
        return igc(freeColServer)
            .endTradeAgreement(serverPlayer, (ServerPlayer)other);
    }
}
