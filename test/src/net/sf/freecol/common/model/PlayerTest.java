/**
 *  Copyright (C) 2002-2022  The FreeCol Team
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

package net.sf.freecol.common.model;

import static net.sf.freecol.common.util.CollectionUtils.count;

import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;


public class PlayerTest extends FreeColTestCase {

    public void testCombinedForceSummaryPrivacyAndRoundtrip() throws Exception {
        Game game = getStandardGame();
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        Player french = game.getPlayerByNationId("model.nation.french");
        Player mother = game.getPlayerByNationId("model.nation.dutchREF");
        if (mother == null) {
            mother = new ServerPlayer(game, false, spec().getNation("model.nation.dutchREF"));
            game.addPlayer(mother);
        }
        dutch.setMotherCountry(mother);
        mother.getMilitaryReserve();
        new ServerUnit(game, dutch.getEurope(), dutch, spec().getUnitType("model.unit.caravel"));
        assertTrue("Noncombat ships must be in the combined report",
            new NationSummary(dutch, dutch).getArmedForces().stream()
                .anyMatch(a -> a.getId().equals("model.unit.caravel")));
        NationSummary summary = new NationSummary(mother, dutch);
        assertNotNull(summary.getArmedForces());
        assertNull("Other countries must not receive the unit composition",
            new NationSummary(mother, french).getArmedForces());
        int original = summary.getArmedForces().get(0).getNumber();
        summary.getArmedForces().get(0).addToNumber(100);
        assertEquals("Summary getter exposes mutable counts", original,
            summary.getArmedForces().get(0).getNumber());
        String xml = summary.serialize(net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toSave());
        try (var xr = new net.sf.freecol.common.io.FreeColXMLReader(new java.io.StringReader(xml))) {
            xr.nextTag();
            NationSummary copy = new NationSummary();
            copy.readFromXML(xr);
            assertTrue(AbstractUnit.matchUnits(summary.getArmedForces(), copy.getArmedForces()));
        }
        assertFalse("Force counts must not include unit positions", xml.contains("location="));
    }
    
    private static final UnitType freeColonist
        = spec().getUnitType("model.unit.freeColonist");
    private static final UnitType galleonType
        = spec().getUnitType("model.unit.galleon");


    public void testUnits() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.plains"));
        game.changeMap(map);

        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        Player french = game.getPlayerByNationId("model.nation.french");
        map.getTile(4, 7).setExplored(dutch, true);
        map.getTile(4, 8).setExplored(dutch, true);
        map.getTile(5, 7).setExplored(dutch, true);
        map.getTile(5, 8).setExplored(dutch, true);

        UnitType freeColonist = spec().getUnitType("model.unit.freeColonist");

        Unit unit1 = new ServerUnit(game, map.getTile(4, 7), dutch,
                                    freeColonist);
        Unit unit2 = new ServerUnit(game, map.getTile(4, 8), dutch,
                                    freeColonist);
        Unit unit3 = new ServerUnit(game, map.getTile(5, 7), dutch,
                                    freeColonist);
        Unit unit4 = new ServerUnit(game, map.getTile(5, 8), dutch,
                                    freeColonist);

        int count = count(dutch.getUnitSet());
        assertTrue(count == 4);

        unit1.dispose();
        assertFalse(dutch.hasUnit(unit1));

        unit2.changeOwner(french);
        assertFalse(dutch.hasUnit(unit2));
        assertTrue(french.hasUnit(unit2));
    }

    public void testEuropeanPlayer(Player player) {
        assertTrue(player.canBuildColonies());
        assertTrue(player.canHaveFoundingFathers());
        assertTrue(player.canMoveToEurope());
        assertTrue(player.isColonial());
        assertFalse(player.isDead());
        assertTrue(player.isEuropean());
        assertFalse(player.isIndian());
        assertFalse(player.isREF());
        assertEquals(2, player.getMaximumFoodConsumption());
    }

    public void testIndianPlayer(Player player) {
        assertFalse(player.canBuildColonies());
        assertFalse(player.canHaveFoundingFathers());
        assertFalse(player.canMoveToEurope());
        assertFalse(player.isColonial());
        assertFalse(player.isDead());
        assertFalse(player.isEuropean());
        assertTrue(player.isIndian());
        assertFalse(player.isREF());
        assertEquals(2, player.getMaximumFoodConsumption());
    }

    public void testRoyalPlayer(Player player) {
        assertFalse(player.canBuildColonies());
        assertFalse(player.canHaveFoundingFathers());
        assertTrue(player.canMoveToEurope());
        assertFalse(player.isColonial());
        assertEquals(player.getPlayerType(), Player.PlayerType.ROYAL);
        assertFalse(player.isDead());
        assertTrue(player.isEuropean());
        assertFalse(player.isIndian());
        assertTrue(player.isREF());
        assertEquals(2, player.getMaximumFoodConsumption());
    }

    public void testClassicPlayers() {
        Game game = getStandardGame("classic");

        // europeans
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        Player french = game.getPlayerByNationId("model.nation.french");
        Player english = game.getPlayerByNationId("model.nation.english");
        Player spanish = game.getPlayerByNationId("model.nation.spanish");

        testEuropeanPlayer(dutch);
        testEuropeanPlayer(french);
        testEuropeanPlayer(english);
        testEuropeanPlayer(spanish);

        // indians
        Player inca = game.getPlayerByNationId("model.nation.inca");
        Player aztec = game.getPlayerByNationId("model.nation.aztec");
        Player arawak = game.getPlayerByNationId("model.nation.arawak");
        Player cherokee = game.getPlayerByNationId("model.nation.cherokee");
        Player iroquois = game.getPlayerByNationId("model.nation.iroquois");
        Player sioux = game.getPlayerByNationId("model.nation.sioux");
        Player apache = game.getPlayerByNationId("model.nation.apache");
        Player tupi = game.getPlayerByNationId("model.nation.tupi");
        testIndianPlayer(inca);
        testIndianPlayer(aztec);
        testIndianPlayer(arawak);
        testIndianPlayer(cherokee);
        testIndianPlayer(iroquois);
        testIndianPlayer(sioux);
        testIndianPlayer(apache);
        testIndianPlayer(tupi);

        // royal
        Player dutchREF = game.getPlayerByNationId("model.nation.dutchREF");
        Player frenchREF = game.getPlayerByNationId("model.nation.frenchREF");
        Player englishREF = game.getPlayerByNationId("model.nation.englishREF");
        Player spanishREF = game.getPlayerByNationId("model.nation.spanishREF");
        testRoyalPlayer(dutchREF);
        testRoyalPlayer(frenchREF);
        testRoyalPlayer(englishREF);
        testRoyalPlayer(spanishREF);
        assertEquals(dutchREF, dutch.getREFPlayer());
        assertEquals(frenchREF, french.getREFPlayer());
        assertEquals(englishREF, english.getREFPlayer());
        assertEquals(spanishREF, spanish.getREFPlayer());

    }

    public void testFreecolPlayers() {
        // the initialization code is basically the same as in
        // getStandardGame(), except that all European nations are
        // available
        Game game = getStandardGame();
        Specification specification = game.getSpecification();
        NationOptions nationOptions = new NationOptions(specification);
        for (Nation nation : specification.getEuropeanNations()) {
            nationOptions.setNationState(nation, NationOptions.NationState.AVAILABLE);
        }
        game.setNationOptions(nationOptions);

        specification.applyDifficultyLevel("model.difficulty.medium");
        for (Nation n : specification.getNations()) {
            if (n.isUnknownEnemy()) continue;
            Player p = new ServerPlayer(game, false, n);
            p.setAI(!n.getType().isEuropean() || n.getType().isREF());
            game.addPlayer(p);
        }

        // europeans
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        Player french = game.getPlayerByNationId("model.nation.french");
        Player english = game.getPlayerByNationId("model.nation.english");
        Player spanish = game.getPlayerByNationId("model.nation.spanish");
        Player portuguese = game.getPlayerByNationId("model.nation.portuguese");
        Player swedish = game.getPlayerByNationId("model.nation.swedish");
        Player danish = game.getPlayerByNationId("model.nation.danish");
        Player russian = game.getPlayerByNationId("model.nation.russian");

        testEuropeanPlayer(dutch);
        testEuropeanPlayer(french);
        testEuropeanPlayer(english);
        testEuropeanPlayer(spanish);
        testEuropeanPlayer(portuguese);
        testEuropeanPlayer(swedish);
        testEuropeanPlayer(danish);
        testEuropeanPlayer(russian);

        // indians
        Player inca = game.getPlayerByNationId("model.nation.inca");
        Player aztec = game.getPlayerByNationId("model.nation.aztec");
        Player arawak = game.getPlayerByNationId("model.nation.arawak");
        Player cherokee = game.getPlayerByNationId("model.nation.cherokee");
        Player iroquois = game.getPlayerByNationId("model.nation.iroquois");
        Player sioux = game.getPlayerByNationId("model.nation.sioux");
        Player apache = game.getPlayerByNationId("model.nation.apache");
        Player tupi = game.getPlayerByNationId("model.nation.tupi");
        testIndianPlayer(inca);
        testIndianPlayer(aztec);
        testIndianPlayer(arawak);
        testIndianPlayer(cherokee);
        testIndianPlayer(iroquois);
        testIndianPlayer(sioux);
        testIndianPlayer(apache);
        testIndianPlayer(tupi);

        // royal
        Player dutchREF = game.getPlayerByNationId("model.nation.dutchREF");
        Player frenchREF = game.getPlayerByNationId("model.nation.frenchREF");
        Player englishREF = game.getPlayerByNationId("model.nation.englishREF");
        Player spanishREF = game.getPlayerByNationId("model.nation.spanishREF");
        Player portugueseREF = game.getPlayerByNationId("model.nation.portugueseREF");
        Player swedishREF = game.getPlayerByNationId("model.nation.swedishREF");
        Player danishREF = game.getPlayerByNationId("model.nation.danishREF");
        Player russianREF = game.getPlayerByNationId("model.nation.russianREF");
        testRoyalPlayer(dutchREF);
        testRoyalPlayer(frenchREF);
        testRoyalPlayer(englishREF);
        testRoyalPlayer(spanishREF);
        testRoyalPlayer(portugueseREF);
        testRoyalPlayer(swedishREF);
        testRoyalPlayer(danishREF);
        testRoyalPlayer(russianREF);
        assertEquals(dutchREF, dutch.getREFPlayer());
        assertEquals(frenchREF, french.getREFPlayer());
        assertEquals(englishREF, english.getREFPlayer());
        assertEquals(spanishREF, spanish.getREFPlayer());
        assertEquals(portugueseREF, portuguese.getREFPlayer());
        assertEquals(swedishREF, swedish.getREFPlayer());
        assertEquals(danishREF, danish.getREFPlayer());
        assertEquals(russianREF, russian.getREFPlayer());
    }

    public void testTension() {
        Game game = getStandardGame();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");

        int initialTension = 500;
        int change = 250;

        dutch.setTension(french, new Tension(initialTension));
        french.setTension(dutch, new Tension(initialTension));

        dutch.getTension(french).modify(change);

        int expectedDutchTension = initialTension + change;
        int expectedFrenchTension = initialTension;

        assertEquals("Dutch tension value should have changed",
            expectedDutchTension, dutch.getTension(french).getValue());
        assertEquals("French tension value should have remained the same",
            expectedFrenchTension, french.getTension(dutch).getValue());
    }

    public void testAddAnotherPlayersUnit(){
        Game game = getStandardGame();
        Map map = getTestMap();
        game.changeMap(map);

        Player dutch =  game.getPlayerByNationId("model.nation.dutch");
        Player french = game.getPlayerByNationId("model.nation.french");

        assertEquals("Wrong number of units for dutch player", 0,
                     dutch.getUnitCount());
        assertEquals("Wrong number of units for french player", 0,
                     french.getUnitCount());

        Unit colonist = new ServerUnit(game, map.getTile(6, 8), dutch,
                                       freeColonist);
        assertTrue("Colonist should be dutch", colonist.getOwner() == dutch);
        assertEquals("Wrong number of units for dutch player", 1,
                     dutch.getUnitCount());

        try{
            french.addUnit(colonist);
            fail("An IllegalStateException should have been raised");
        }
        catch (IllegalStateException e) {
            assertEquals("Colonist owner should not have been changed",
                         dutch, colonist.getOwner());
            assertEquals("Wrong number of units for dutch player", 1,
                         dutch.getUnitCount());
            assertEquals("Wrong number of units for french player", 0,
                         french.getUnitCount());

        }
    }

    /**
     * An update of a player must not clear its entry tile.
     */
    public void testUpdateKeepsEntryTile() throws Exception {
        final Game game = getStandardGame();
        game.changeMap(getTestMap(spec().getTileType("model.tile.ocean"), true));
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        final Tile entry = game.getMap().getTile(5, 8);
        final Unit ship = new ServerUnit(game, entry, dutch,
            spec().getUnitType("model.unit.caravel"));
        dutch.setEntryTile(entry);

        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
             = new net.sf.freecol.common.io.FreeColXMLWriter(sw,
                 net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toClient(dutch), false)) {
            dutch.toXML(xw);
        }
        try (net.sf.freecol.common.io.FreeColXMLReader xr
             = new net.sf.freecol.common.io.FreeColXMLReader(new java.io.StringReader(sw.toString()))) {
            xr.nextTag();
            xr.replaceScope(net.sf.freecol.common.io.FreeColXMLReader.ReadScope.NOINTERN);
            game.update(xr.readFreeColObject(game, Player.class), false);
        }
        assertSame(entry, dutch.getEntryTile());
        assertEquals(1, entry.getUnitCount());
        assertSame(ship, entry.getFirstUnit());
    }

    /**
     * A missionary that was never seen before arrives with an update of
     * the settlement.
     */
    public void testUpdateNewMissionary() throws Exception {
        final Game game = getStandardGame();
        game.changeMap(getTestMap(true));
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        final IndianSettlement camp
            = new FreeColTestCase.IndianSettlementBuilder(game).build();
        final Unit missionary = new ServerUnit(game,
            game.getMap().getTile(1, 1), dutch,
            spec().getUnitType("model.unit.jesuitMissionary"));
        missionary.setLocation(null);
        camp.setMissionary(missionary);
        final String id = missionary.getId();
        final String xml = camp.serialize();

        camp.setMissionary(null);
        dutch.removeUnit(missionary);
        game.removeFreeColGameObject(id, "test");
        try (net.sf.freecol.common.io.FreeColXMLReader xr
             = new net.sf.freecol.common.io.FreeColXMLReader(new java.io.StringReader(xml))) {
            xr.nextTag();
            xr.replaceScope(net.sf.freecol.common.io.FreeColXMLReader.ReadScope.NOINTERN);
            camp.copyIn(xr.readFreeColObject(game, camp.getClass()));
        }
        assertNotNull(camp.getMissionary());
        assertEquals(id, camp.getMissionary().getId());
        assertSame(dutch, camp.getMissionary().getOwner());
    }

    /**
     * A captured unit leaves the list of its old owner when the client
     * gets the update.
     */
    public void testUpdateCapturedUnit() throws Exception {
        final Game game = getStandardGame();
        game.changeMap(getTestMap(true));
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        final Player french = game.getPlayerByNationId("model.nation.french");
        final Unit wagon = new ServerUnit(game, game.getMap().getTile(1, 1),
            dutch, spec().getUnitType("model.unit.wagonTrain"));
        assertTrue(wagon.serialize().contains("owner=\"" + dutch.getId() + "\""));
        final String xml = wagon.serialize().replace(
            "owner=\"" + dutch.getId() + "\"",
            "owner=\"" + french.getId() + "\"");
        try (net.sf.freecol.common.io.FreeColXMLReader xr
             = new net.sf.freecol.common.io.FreeColXMLReader(new java.io.StringReader(xml))) {
            xr.nextTag();
            xr.replaceScope(net.sf.freecol.common.io.FreeColXMLReader.ReadScope.NOINTERN);
            wagon.copyIn(xr.readFreeColObject(game, wagon.getClass()));
        }
        assertSame(french, wagon.getOwner());
        assertTrue(french.hasUnit(wagon));
        assertFalse(dutch.hasUnit(wagon));
    }
}
