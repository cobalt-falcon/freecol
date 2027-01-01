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
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions.Advantages;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message that sets the national character of a native nation,
 * before the game starts.
 */
public class SetNativeCharacterMessage extends AttributeMessage {

    public static final String TAG = "setNativeCharacter";
    private static final String CHARACTER_TAG = "character";
    private static final String NATION_TAG = "nation";


    /**
     * Create a new {@code SetNativeCharacterMessage}.
     *
     * @param nation The native {@code Nation}.
     * @param character The new {@code NativeCharacter}.
     */
    public SetNativeCharacterMessage(Nation nation, NativeCharacter character) {
        super(TAG, NATION_TAG, nation.getId(),
              CHARACTER_TAG, character.getKey());
    }

    /**
     * Create a new {@code SetNativeCharacterMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public SetNativeCharacterMessage(@SuppressWarnings("unused") Game game,
                                     FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, NATION_TAG, CHARACTER_TAG);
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
    public void clientHandler(FreeColClient freeColClient) {
        final Nation nation = getNation(freeColClient.getGame().getSpecification());
        final NativeCharacter character = getCharacter();
        if (nation == null || character == null) {
            logger.warning("Invalid native character: " + this);
            return;
        }
        pgc(freeColClient).setNativeCharacterHandler(nation, character);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        if (serverPlayer == null) {
            logger.warning("setNativeCharacter from unknown connection");
            return null;
        }
        final Game game = freeColServer.getGame();
        final Nation nation = getNation(game.getSpecification());
        final NativeCharacter character = getCharacter();
        if (freeColServer.getServerState() != FreeColServer.ServerState.PRE_GAME
            || (serverPlayer.isReady() && !freeColServer.getSinglePlayer())) {
            return serverPlayer.clientError("Characters can only change in the lobby before ready.");
        }
        if (nation == null || character == null || !nation.getType().isIndian()) {
            return serverPlayer.clientError("Invalid native character: " + this);
        }
        final Player holder = game.getPlayerByNation(nation);
        if (holder != serverPlayer && !serverPlayer.isAdmin()) {
            return serverPlayer.clientError("Only the administrator may change another nation.");
        }
        if (game.getNationOptions().getNationalAdvantages() != Advantages.SELECTABLE) {
            return serverPlayer.clientError("The characters of nations are fixed.");
        }
        return pgc(freeColServer)
            .setNativeCharacter(serverPlayer, nation, character);
    }


    // Public interface

    /**
     * Get the nation.
     *
     * @param spec The {@code Specification} to look up the nation in.
     * @return The {@code Nation}.
     */
    public Nation getNation(Specification spec) {
        return spec.getNation(getStringAttribute(NATION_TAG));
    }

    /** @return The new {@code NativeCharacter}, or null if unknown. */
    public NativeCharacter getCharacter() {
        return NativeCharacter.byKey(getStringAttribute(CHARACTER_TAG));
    }
}
