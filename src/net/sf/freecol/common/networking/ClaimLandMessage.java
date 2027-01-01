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
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.FreeColObject;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.NoClaimReason;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.common.networking.ChangeSet.See;


/**
 * The message sent when the client requests claiming land.
 */
public class ClaimLandMessage extends AttributeMessage {

    public static final String TAG = "claimLand";
    private static final String CLAIMANT_TAG = "claimant";
    private static final String PRICE_TAG = "price";
    private static final String TILE_TAG = "tile";
    /** A pioneer's explicit claim: the claim takes the unit's turn. */
    private static final String SPEND_TURN_TAG = "spendTurn";

    
    /**
     * Create a new {@code ClaimLandMessage}.
     *
     * @param tile The {@code Tile} to claim.
     * @param claimant The {@code Unit} or {@code Settlement}
     *     claiming the tile.
     * @param price The price to pay for the tile, negative if stealing.
     */
    public ClaimLandMessage(Tile tile, FreeColGameObject claimant, int price) {
        super(TAG, TILE_TAG, tile.getId(), CLAIMANT_TAG, claimant.getId(),
              PRICE_TAG, String.valueOf(price));
    }

    /**
     * Create a new {@code ClaimLandMessage} for an explicit claim by a
     * unit, which takes the unit's turn.
     *
     * @param tile The {@code Tile} to claim.
     * @param unit The {@code Unit} claiming the tile.
     * @param price The price to pay for the tile, negative if stealing.
     * @param spendTurn If true, the claim takes the unit's turn.
     */
    public ClaimLandMessage(Tile tile, Unit unit, int price, boolean spendTurn) {
        super(TAG, TILE_TAG, tile.getId(), CLAIMANT_TAG, unit.getId(),
              PRICE_TAG, String.valueOf(price),
              SPEND_TURN_TAG, String.valueOf(spendTurn));
    }

    /**
     * Create a new {@code ClaimLandMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public ClaimLandMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, TILE_TAG, CLAIMANT_TAG, PRICE_TAG, SPEND_TURN_TAG);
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
        final Game game = freeColServer.getGame();
        final String tileId = getStringAttribute(TILE_TAG);
        final String claimantId = getStringAttribute(CLAIMANT_TAG);
        final String priceString = getStringAttribute(PRICE_TAG);

        Tile tile = game.getFreeColGameObject(tileId, Tile.class);
        if (tile == null) {
            return serverPlayer.clientError("Not a file: " + tileId);
        }

        Class<? extends FreeColObject> c = FreeColObject
            .getFreeColObjectClassByName(FreeColObject.getIdTypeByName(claimantId));
        Unit unit = null;
        Settlement settlement = null;
        if (Unit.class.isAssignableFrom(c)) {
            unit = serverPlayer.getOurFreeColGameObject(claimantId, Unit.class);
            if (unit.getTile() != tile) {
                return serverPlayer.clientError("Unit not at tile: " + tileId);
            }
            // Implicit claim by nearby settlement
            if (tile.getOwningSettlement() == null) {
                for (Tile t : tile.getSurroundingTiles(1)) {
                    Colony colony = t.getColony();
                    if (serverPlayer.owns(colony)) {
                        settlement = colony;
                        break;
                    }
                }
            }
        } else if (Settlement.class.isAssignableFrom(c)) {
            settlement = serverPlayer.getOurFreeColGameObject(claimantId,
                                                        Settlement.class);
            if (settlement.getOwner().isEuropean()
                && !settlement.getTile().isAdjacent(tile)) {
                return serverPlayer.clientError("Settlement can not claim tile: "
                    + tileId);
            }
        } else { // ...but not both of them.
            return serverPlayer.clientError("Not a unit or settlement: "
                + claimantId);
        }

        int price;
        try {
            price = Integer.parseInt(priceString);
        } catch (NumberFormatException e) {
            return serverPlayer.clientError("Bad price: " + priceString);
        }

        // Request is well formed, but there are more possibilities...
        int value = serverPlayer.getLandPrice(tile);
        Player owner = tile.getOwner();
        Settlement ownerSettlement = tile.getOwningSettlement();
        if (owner == null) { // unclaimed, always free
            price = 0;
        } else if (owner == serverPlayer) { // capture vacant colony tiles only
            if (settlement != null && ownerSettlement != null
                && tile.isInUse()) {
                return serverPlayer.clientError("Can not claim tile "
                    + tile.getId() + ": already owned.");
            }
            price = 0;
        } else if (owner.isEuropean()) {
            // Loose land of another European: never from an ally; from
            // a player at peace only taken by force (price STEAL_LAND,
            // after the player confirmed), which declares war.
            NoClaimReason loose = serverPlayer.looseLandReason(tile);
            if (loose == NoClaimReason.ALLY) {
                return serverPlayer.clientError("Can not claim tile "
                    + tile.getId() + ": land of an ally.");
            } else if (loose == NoClaimReason.PEACE) {
                if (price != net.sf.freecol.common.model.Constants.STEAL_LAND) {
                    return serverPlayer.clientError("Can not claim tile "
                        + tile.getId() + ": taking land at peace means war.");
                }
                igc(freeColServer).changeStance(serverPlayer,
                    net.sf.freecol.common.model.Stance.WAR, owner, true);
            }
            if (tile.getOwningSettlement() == null  // its not "nailed down"
                || tile.getOwningSettlement() == settlement) { // pre-attached
                price = 0;
            } else { // must fail
                return serverPlayer.clientError("Can not claim tile " 
                    + tile.getId() + ": European owners will not sell.");
            }
        } else { // natives
            NoClaimReason why = serverPlayer.canClaimForSettlementReason(tile);
            switch (why) {
            case NONE:
                break; // Succeed.
            case NATIVES:
                if (price >= 0) {
                    if (price < value) {
                        return serverPlayer.clientError("Can not claim tile "
                            + tile.getId() + ": insufficient offer.");
                    }
                    if (!serverPlayer.checkGold(price)) {
                        return serverPlayer.clientError("Can not pay for tile: "
                            + tile.getId() + ": insufficient funds.");
                    }
                    if (net.sf.freecol.server.model.NativePlay.isPlayed(owner)) {
                        // It is for them to say
                        return igc(freeColServer).askForLand(serverPlayer,
                            tile, settlement, price);
                    }
                    // Succeed, sufficient offer
                } // else succeed, stealing
                break;
            default: // Fail
                return serverPlayer.clientError("Can not claim tile "
                    + tile.getId() + ": " + why);
            }
        }

        // Proceed to claim.  Note, does not require unit, it is only
        // required for permission checking above.  Settlement is required
        // to set owning settlement.
        final boolean spendTurn
            = Boolean.parseBoolean(getStringAttribute(SPEND_TURN_TAG));
        if (spendTurn && (unit == null || unit.getMovesLeft() <= 0)) {
            return serverPlayer.clientError("Unit can not claim this turn: "
                + claimantId);
        }
        ChangeSet cs = igc(freeColServer)
            .claimLand(serverPlayer, tile, settlement, price);
        if (spendTurn && serverPlayer.owns(tile)) {
            unit.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), unit,
                "movesLeft", String.valueOf(unit.getMovesLeft()));
        }
        return cs;
    }
}
