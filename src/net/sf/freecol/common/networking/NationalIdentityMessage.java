/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.heraldry.NationalIdentity;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;

/** An authenticated request about the sender only; there is deliberately no player-ID attribute. */
public final class NationalIdentityMessage extends AttributeMessage {
    public static final String TAG = "nationalIdentity";
    public static final String[] KEYS = {"countryName", "nationName", "identityColor", "flag", "arms", "catalog"};

    public NationalIdentityMessage(NationalIdentity identity, String catalog) {
        super(TAG, identity.attributes(catalog));
    }
    public NationalIdentityMessage(Game game, FreeColXMLReader in) throws XMLStreamException {
        super(TAG, in, KEYS);
    }
    @Override public MessagePriority getPriority() { return MessagePriority.NORMAL; }
    @Override public ChangeSet serverHandler(FreeColServer server, ServerPlayer player) {
        try {
            return igc(server).changeNationalIdentity(player, NationalIdentity.fromAttributes(attributes),
                getStringAttribute("catalog"));
        } catch (IllegalArgumentException ex) {
            return player.clientError("nationalIdentity.invalidHeraldry");
        }
    }
}
