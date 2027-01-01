/**
 *  Copyright (C) 2002-2021  The FreeCol Team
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


package net.sf.freecol.server.model;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * Event screens (2026-12-14): each shown once per player per game, kept
 * in the save, and defined as images.
 */
public class EventScreenTest extends FreeColTestCase {

    private static final String[] EVENTS = {
        "firstLanding", "firstSettlement", "discoverPacific", "enteringNativeVillage",
        "fountainOfYouth", "elDorado", "firstCargo", "firstEuropeanContact",
        "attackNatives", "raidNatives", "attackColonists", "raidColonists",
        "exploreRumour" };

    public void testImagesDefined() throws Exception {
        java.util.Properties p = new java.util.Properties();
        try (java.io.Reader r = new java.io.InputStreamReader(
                 new java.io.FileInputStream("data/base/artwork.properties"),
                 java.nio.charset.StandardCharsets.UTF_8)) {
            p.load(r);
        }
        for (String e : EVENTS) {
            String path = p.getProperty("image.flavor.event." + e);
            assertNotNull(e, path);
            assertTrue(e + ": " + path,
                new java.io.File("data/base/" + path.trim()).exists());
        }
    }

    public void testOncePerPlayerAndSaved() throws Exception {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        assertTrue(dutch.csShowEvent("firstCargo", null, new ChangeSet()));
        assertFalse("only once", dutch.csShowEvent("firstCargo", null, new ChangeSet()));
        assertTrue(dutch.hasShownEvent("firstCargo"));
        String xml = dutch.serialize(
            net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toSave());
        assertTrue("saved", xml.contains("shownEvents=\"firstCargo\""));
    }

    /** Events seen in a game saved under the old names stay seen. */
    public void testOldEventNames() throws Exception {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        dutch.csShowEvent("firstCargo", null, new ChangeSet());
        String xml = dutch.serialize(
            net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toSave())
            .replace("shownEvents=\"firstCargo\"",
                     "shownEvents=\"attackIndian,firstCargo,raidIndian\"");
        try (net.sf.freecol.common.io.FreeColXMLReader xr
                 = new net.sf.freecol.common.io.FreeColXMLReader(
                     new java.io.StringReader(xml))) {
            xr.nextTag();
            dutch.readFromXML(xr);
        }
        assertTrue(dutch.hasShownEvent("attackNatives"));
        assertTrue(dutch.hasShownEvent("raidNatives"));
        assertTrue(dutch.hasShownEvent("firstCargo"));
        assertFalse(dutch.hasShownEvent("attackIndian"));
        assertFalse(dutch.hasShownEvent("raidIndian"));
    }

    public void testFirstSettlement() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final InGameController igc = ServerTestHelper.getInGameController();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        Tile tile = game.getMap().getTile(5, 8);
        Unit colonist = new ServerUnit(game, tile, dutch,
            spec().getUnitType("model.unit.freeColonist"));
        colonist.setMovesLeft(3);
        assertFalse(dutch.hasShownEvent("firstSettlement"));
        igc.buildSettlement(dutch, colonist, "Nieuw Amsterdam");
        assertTrue(dutch.hasShownEvent("firstSettlement"));
    }
}
