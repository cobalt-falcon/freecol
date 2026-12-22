package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.*;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;

/** Buy a ship in an owned ship market, or sell an empty ship docked there. */
public final class TradeShipMessage extends AttributeMessage {
    public static final String TAG = "tradeShip";
    public TradeShipMessage(Colony colony, UnitType type, Unit ship) {
        super(TAG,"colony",colony.getId(),"unitType",type == null ? "" : type.getId(),
            "unit",ship == null ? "" : ship.getId());
    }
    public TradeShipMessage(Game game, FreeColXMLReader xr) throws XMLStreamException {
        super(TAG,xr,"colony","unitType","unit");
    }
    @Override public boolean currentPlayerMessage() { return true; }
    @Override public MessagePriority getPriority() { return MessagePriority.NORMAL; }
    @Override public ChangeSet serverHandler(FreeColServer server, ServerPlayer player) {
        Game game = server.getGame();
        Colony colony = game.getFreeColGameObject(getStringAttribute("colony"),Colony.class);
        String type = getStringAttribute("unitType"), unit = getStringAttribute("unit");
        if (type == null || unit == null || type.isEmpty() == unit.isEmpty())
            return player.clientError("Choose exactly one ship purchase or sale");
        UnitType ut = type.isEmpty() ? null : server.getSpecification().getUnitType(type);
        Unit ship = unit.isEmpty() ? null : game.getFreeColGameObject(unit,Unit.class);
        if ((!type.isEmpty() && ut == null) || (!unit.isEmpty() && ship == null))
            return player.clientError("Unknown ship");
        return server.getInGameController().tradeShip(player,colony,ut,ship);
    }
}
