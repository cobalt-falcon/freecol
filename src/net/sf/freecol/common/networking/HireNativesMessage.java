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
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent to hire a native at a native settlement next to the
 * hiring unit (2026-12-13), as a scout, a warrior or a mounted warrior.
 */
public class HireNativesMessage extends AttributeMessage {

    public static final String TAG = "hireNatives";
    private static final String UNIT_TAG = "unit";
    private static final String SETTLEMENT_TAG = "settlement";
    private static final String KIND_TAG = "kind";


    /**
     * Create a new {@code HireNativesMessage}.
     *
     * @param unit The {@code Unit} next to the settlement.
     * @param is The {@code IndianSettlement} to hire at.
     * @param kind What to hire.
     */
    public HireNativesMessage(Unit unit, IndianSettlement is,
                              NativeHire.Kind kind) {
        super(TAG, UNIT_TAG, unit.getId(), SETTLEMENT_TAG, is.getId(),
              KIND_TAG, kind.name());
    }

    /**
     * Create a new {@code HireNativesMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public HireNativesMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, UNIT_TAG, SETTLEMENT_TAG, KIND_TAG);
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
        final String unitId = getStringAttribute(UNIT_TAG);
        final String isId = getStringAttribute(SETTLEMENT_TAG);
        Unit unit;
        IndianSettlement is;
        NativeHire.Kind kind;
        try {
            unit = serverPlayer.getOurFreeColGameObject(unitId, Unit.class);
            is = unit.getAdjacentSettlement(isId, IndianSettlement.class);
            kind = NativeHire.Kind.valueOf(getStringAttribute(KIND_TAG));
        } catch (Exception e) {
            return serverPlayer.clientError(e.getMessage());
        }
        int price = NativeHire.getPrice(is, serverPlayer, kind);
        if (price < 0) {
            return serverPlayer.clientError("Natives will not serve: " + isId);
        } else if (!serverPlayer.checkGold(price)) {
            return serverPlayer.clientError("Not enough gold to hire: " + price);
        }
        if (!NativeHire.hasSpare(is)) {
            // Nobody to spare: tell the player, no error.
            ChangeSet cs = new ChangeSet();
            cs.addMessage(serverPlayer,
                new net.sf.freecol.common.model.ModelMessage(
                    net.sf.freecol.common.model.ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                    "nativeHire.noneSpare", is));
            return cs;
        }
        ChangeSet cs = serverPlayer.csHireNative(unit, is, kind, price);
        freeColServer.getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }
}
