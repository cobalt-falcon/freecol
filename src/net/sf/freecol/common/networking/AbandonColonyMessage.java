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
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when the client requests abandoning of a colony.
 */
public class AbandonColonyMessage extends AttributeMessage {

    public static final String TAG = "abandonColony";
    private static final String COLONY_TAG = "colony";
    /** All colonists leave first (they stay on the tile). */
    private static final String EVACUATE_TAG = "evacuate";


    /**
     * Create a new {@code AbandonColonyMessage} with the specified
     * colony.
     *
     * @param colony The {@code Colony} to abandon.
     */
    public AbandonColonyMessage(Colony colony) {
        super(TAG, COLONY_TAG, colony.getId());
    }

    /**
     * Create a new {@code AbandonColonyMessage} that first moves all the
     * colonists out of the colony, onto its tile.
     *
     * @param colony The {@code Colony} to abandon.
     * @param evacuate If true, the colonists leave first.
     */
    public AbandonColonyMessage(Colony colony, boolean evacuate) {
        super(TAG, COLONY_TAG, colony.getId(),
              EVACUATE_TAG, String.valueOf(evacuate));
    }

    /**
     * Create a new {@code AbandonColonyMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public AbandonColonyMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, COLONY_TAG, EVACUATE_TAG);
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
        final String colonyId = getStringAttribute(COLONY_TAG);

        Colony colony;
        try {
            colony = serverPlayer.getOurFreeColGameObject(colonyId, Colony.class);
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
        if (Boolean.parseBoolean(getStringAttribute(EVACUATE_TAG))) {
            // Everybody leaves, also past the minimum a wall demands:
            // the colonists stay on the tile, the goods are lost.
            final Tile tile = colony.getTile();
            for (Unit u : colony.getUnitList()) {
                u.setLocation(tile);//-vis
                u.setState(Unit.UnitState.ACTIVE);
                u.setMovesLeft(0);
            }
        }
        int count = colony.getUnitCount();
        if (count != 0) {
            return serverPlayer.clientError("Attempt to abandon colony "
                + colonyId + " with non-zero unit count "
                + Integer.toString(count));
        }

        // Proceed to abandon
        // FIXME: Player.settlements is still being fixed on the client side.
        return igc(freeColServer)
            .abandonSettlement(serverPlayer, colony);
    }
}
