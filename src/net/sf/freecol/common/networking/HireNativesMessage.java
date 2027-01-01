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

import java.util.Collections;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.NativePrices;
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
    private static final String PAY_TAG = "pay";


    /**
     * Create a new {@code HireNativesMessage}.
     *
     * @param unit The {@code Unit} next to the settlement.
     * @param is The {@code IndianSettlement} to hire at.
     * @param kind What to hire.
     * @param pay What to pay with; null to ask which goods they would
     *     take, which the server answers with the same message.
     */
    public HireNativesMessage(Unit unit, IndianSettlement is,
                              NativeHire.Kind kind, Side pay) {
        super(TAG, UNIT_TAG, unit.getId(), SETTLEMENT_TAG, is.getId(),
              KIND_TAG, kind.name());
        if (pay != null) setStringAttribute(PAY_TAG, pay.write());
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
        super(TAG, xr, UNIT_TAG, SETTLEMENT_TAG, KIND_TAG, PAY_TAG);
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
    public void clientHandler(FreeColClient freeColClient) {
        final Unit unit = freeColClient.getMyPlayer()
            .getOurFreeColGameObject(getStringAttribute(UNIT_TAG), Unit.class);
        final IndianSettlement is = unit.getAdjacentSettlement(
            getStringAttribute(SETTLEMENT_TAG), IndianSettlement.class);
        igc(freeColClient).hireNativesHandler(unit, is,
            NativeHire.Kind.valueOf(getStringAttribute(KIND_TAG)),
            Side.read(freeColClient.getGame().getSpecification(),
                      getStringAttribute(PAY_TAG)));
        clientGeneric(freeColClient);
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
        final Colony supplier = NativeHire.getSupplier(is, serverPlayer);
        final Side stock = new Side((supplier == null)
            ? Collections.<Goods>emptyList() : supplier.getCompactGoodsList(),
            serverPlayer.getGold());
        final String text = getStringAttribute(PAY_TAG);
        if (text == null) { // Which goods would they take?
            final Side goods = NativePrices.getPay(is, serverPlayer, price, stock);
            return new ChangeSet().add(See.only(serverPlayer),
                new HireNativesMessage(unit, is, kind,
                    (goods == null) ? new Side() : goods));
        }
        final Side pay = Side.read(freeColServer.getGame().getSpecification(), text);
        if (!pay.isWithin(stock)) {
            return serverPlayer.clientError("Not enough to hire: " + pay);
        } else if (!NativePrices.isEnough(is, serverPlayer, price, pay)) {
            return serverPlayer.clientError("Too little to hire: " + pay);
        }
        ChangeSet cs = (net.sf.freecol.server.model.NativePlay.isPlayed(is.getOwner()))
            ? igc(freeColServer).askForWarrior(serverPlayer, unit, is, kind, price, pay)
            : serverPlayer.csHireNative(unit, is, kind, price, pay, supplier);
        freeColServer.getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }
}
