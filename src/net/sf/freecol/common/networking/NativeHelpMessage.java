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
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.NativeHelp;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * A native nation under attack asks a friendly player for help, for
 * goods or gold (2026-12-13).  Sent by the server to the player; the player
 * answers with the same message and a result.
 */
public class NativeHelpMessage extends AttributeMessage {

    public static final String TAG = "nativeHelp";
    private static final String NATIVES_TAG = "natives";
    private static final String ENEMY_TAG = "enemy";
    private static final String OFFER_TAG = "offer";
    private static final String RESULT_TAG = "result";


    /**
     * Create a new request or answer.
     *
     * @param natives The native {@code Player} that asks.
     * @param enemy The {@code Player} that attacks them.
     * @param offer What they offer.
     * @param result Null for the request, else the answer.
     */
    public NativeHelpMessage(Player natives, Player enemy, Side offer,
                             Boolean result) {
        super(TAG, NATIVES_TAG, natives.getId(), ENEMY_TAG, enemy.getId(),
              OFFER_TAG, offer.write());
        if (result != null) setStringAttribute(RESULT_TAG, result.toString());
    }

    /**
     * Create a new {@code NativeHelpMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public NativeHelpMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, NATIVES_TAG, ENEMY_TAG, OFFER_TAG, RESULT_TAG);
    }


    private Player getPlayer(Game game, String tag) {
        return game.getFreeColGameObject(getStringAttribute(tag), Player.class);
    }

    /** @return What is offered. */
    private Side getOffer(Game game) {
        return Side.read(game.getSpecification(), getStringAttribute(OFFER_TAG));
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
    public void aiHandler(FreeColServer freeColServer, AIPlayer aiPlayer) {
        final Game game = freeColServer.getGame();
        final Player natives = getPlayer(game, NATIVES_TAG);
        final Player enemy = getPlayer(game, ENEMY_TAG);
        if (natives == null || enemy == null) return;
        aiPlayer.nativeHelpHandler(natives, enemy, getOffer(game));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        final Game game = freeColClient.getGame();
        final Player natives = getPlayer(game, NATIVES_TAG);
        final Player enemy = getPlayer(game, ENEMY_TAG);
        if (natives == null || enemy == null) return;
        igc(freeColClient).nativeHelpHandler(natives, enemy, getOffer(game));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final Game game = freeColServer.getGame();
        final Player natives = getPlayer(game, NATIVES_TAG);
        final Player enemy = getPlayer(game, ENEMY_TAG);
        final String result = getStringAttribute(RESULT_TAG);
        if (natives == null || enemy == null || result == null) {
            return serverPlayer.clientError("Bad native help answer");
        }
        return NativeHelp.answer(freeColServer, serverPlayer,
            (ServerPlayer)natives, (ServerPlayer)enemy,
            Boolean.parseBoolean(result));
    }
}
