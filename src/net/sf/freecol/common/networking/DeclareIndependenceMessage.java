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
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.heraldry.NationalIdentity;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when a player declares independence.
 */
public class DeclareIndependenceMessage extends AttributeMessage {

    public static final String TAG = "declareIndependence";
    private static final String COUNTRY_NAME_TAG = "countryName";
    private static final String NATION_NAME_TAG = "nationName";


    /**
     * Create a new {@code DeclareIndependenceMessage} with the
     * supplied name.
     *
     * @param nationName The new name for the rebelling nation.
     * @param countryName The new name for the rebelling country.
     */
    public DeclareIndependenceMessage(String nationName, String countryName) {
        super(TAG, NATION_NAME_TAG, nationName, COUNTRY_NAME_TAG, countryName);
    }

    public DeclareIndependenceMessage(NationalIdentity identity, String catalog) {
        super(TAG, identity.attributes(catalog));
    }

    /**
     * Create a new {@code DeclareIndependenceMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public DeclareIndependenceMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, NationalIdentityMessage.KEYS);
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
        final String nationName = getStringAttribute(NATION_NAME_TAG);
        final String countryName = getStringAttribute(COUNTRY_NAME_TAG);
        
        if (!NationalIdentity.validName(nationName)) {
            return serverPlayer.clientError("Empty nation name.");
        }

        if (!NationalIdentity.validName(countryName)) {
            return serverPlayer.clientError("Empty country name.");
        }

        StringTemplate problem = serverPlayer.checkDeclareIndependence();
        if (problem != null) {
            return serverPlayer.clientError("Declaration blocked");
        }

        // Declare.
        if (hasAttribute("flag")) {
            try {
                return igc(freeColServer).declareIndependence(serverPlayer,
                    NationalIdentity.fromAttributes(attributes), getStringAttribute("catalog"));
            } catch (IllegalArgumentException ex) {
                return serverPlayer.clientError("nationalIdentity.invalidHeraldry");
            }
        }
        // Name-only legacy callers still use the same validation/application path.
        var catalog = serverPlayer.getSpecification().getHeraldryLibrary();
        String independent = serverPlayer.getNationResourceKey() + "Indep";
        NationalIdentity identity = new NationalIdentity(countryName, nationName, serverPlayer.getNationColor(),
            catalog.attribution(independent, false), catalog.attribution(independent, true));
        if (serverPlayer.isAI() && (identity.validate(serverPlayer) != null
                || identity.flag.equals(catalog.attribution("default", false)))) {
            // No flag of its own for the new nation, so keep the old one.
            identity = new NationalIdentity(countryName, nationName, serverPlayer.getNationColor(),
                serverPlayer.getHeraldryAttribution(false), serverPlayer.getHeraldryAttribution(true));
        }
        return igc(freeColServer).declareIndependence(serverPlayer, identity, catalog.fingerprint());
    }
}
