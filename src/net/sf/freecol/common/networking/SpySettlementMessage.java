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

import java.util.ArrayList;
import java.util.List;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Unit.MoveType;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when spying on a settlement, or when a missionary
 * tells of the native settlement they live in.
 */
public class SpySettlementMessage extends ObjectMessage {

    public static final String TAG = "spySettlement";
    private static final String SETTLEMENT_TAG = "settlement";
    private static final String UNIT_TAG = "unit";


    /**
     * Create a new {@code SpySettlementMessage} request with the
     * supplied unit and settlement
     *
     * @param unit The {@code Unit} that is spying.
     * @param settlement The {@code Settlement} the unit is looking at.
     */
    public SpySettlementMessage(Unit unit, Settlement settlement) {
        super(TAG, SETTLEMENT_TAG, settlement.getId(), UNIT_TAG, unit.getId());

        appendChild(settlement.getTile());
        if (settlement instanceof IndianSettlement) {
            // The braves who are out are not in the settlement itself.
            appendChildren(((IndianSettlement)settlement).getAwayUnits());
        }
    }

    /**
     * Create a new {@code SpySettlementMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is a problem reading the stream.
     */
    public SpySettlementMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, SETTLEMENT_TAG, UNIT_TAG);

        FreeColXMLReader.ReadScope rs
            = xr.replaceScope(FreeColXMLReader.ReadScope.NOINTERN);
        Tile spyTile = null;
        List<Unit> away = new ArrayList<>();
        try {
            while (xr.moreTags()) {
                String tag = xr.getLocalName();
                if (Tile.TAG.equals(tag)) {
                    if (spyTile == null) {
                        spyTile = xr.readFreeColObject(game, Tile.class);
                    } else {
                        expected(TAG, tag);
                    }
                } else if (Unit.TAG.equals(tag)) {
                    away.add(xr.readFreeColObject(game, Unit.class));
                } else {
                    expected(Tile.TAG, tag);
                }
                xr.expectTag(tag);
            }
            xr.expectTag(TAG);
        } finally {
            xr.replaceScope(rs);
        }
        appendChild(spyTile);
        appendChildren(away);
    }


    private Tile getSpyTile() {
        return getChild(0, Tile.class);
    }

    private Unit getUnit(Player player) {
        return player.getOurFreeColGameObject(getStringAttribute(UNIT_TAG),
                                              Unit.class);
    }

    private Colony getColony(Game game) {
        return game.getFreeColGameObject(getStringAttribute(SETTLEMENT_TAG),
                                         Colony.class);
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
    public void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        Tile spyTile = getSpyTile();
        if (spyTile != null) {
            FreeColXMLWriter.WriteScope ws = xw.getWriteScope();
            if (xw.getClientPlayer() != null) { // Override scope to client
                ws = xw.replaceScope(FreeColXMLWriter.WriteScope.toServer());
            }
            try {
                spyTile.toXML(xw);
                for (Unit u : getChildren(Unit.class)) u.toXML(xw);
            } finally {
                xw.replaceScope(ws);
            }
        }            
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        final Tile spyTile = getSpyTile();

        igc(freeColClient).spySettlementHandler(spyTile,
                                                getChildren(Unit.class));
        clientGeneric(freeColClient);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final Game game = freeColServer.getGame();

        String unitId = getStringAttribute(UNIT_TAG);
        Unit unit;
        try {
            unit = getUnit(serverPlayer);
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
        IndianSettlement is = game.getFreeColGameObject(
            getStringAttribute(SETTLEMENT_TAG), IndianSettlement.class);
        if (is != null) { // Only from the missionary who lives there
            if (unit == null || is.getMissionary() != unit) {
                return serverPlayer.clientError("Not a missionary of ours in: "
                    + is.getId());
            }
            return igc(freeColServer)
                .viewNativeTown(serverPlayer, unit, is);
        }
        if (!unit.hasAbility(Ability.SPY_ON_COLONY)) {
            return serverPlayer.clientError("Unit lacks ability"
                + " to spy on colony: " + unitId);
        }

        String settlementId = getStringAttribute(SETTLEMENT_TAG);
        Colony colony = getColony(game);
        if (colony == null) {
            return serverPlayer.clientError("Not a colony: " + settlementId);
        }
        Tile tile = colony.getTile();
        if (!unit.getTile().isAdjacent(tile)) {
            return serverPlayer.clientError("Unit " + unitId
                + " not adjacent to colony: " + settlementId);
        }

        MoveType type = unit.getMoveType(tile);
        if (type != MoveType.ENTER_FOREIGN_COLONY_WITH_SCOUT) {
            return serverPlayer.clientError("Unable to enter at: "
                + colony.getName() + ": " + type.whyIllegal());
        }

        // Spy on the settlement
        return igc(freeColServer)
            .spySettlement(serverPlayer, unit, colony);
    }
}
