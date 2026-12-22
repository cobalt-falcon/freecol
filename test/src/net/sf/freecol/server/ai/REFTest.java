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

package net.sf.freecol.server.ai;

import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.FreeCol;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Force;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Monarch;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;


public class REFTest extends FreeColTestCase {

    public void testExpeditionGameSettings() throws Exception {
        for (String rules : new String[] { "classic", "freecol" }) {
            for (boolean teleport : new boolean[] { false, true }) {
                Specification specification = FreeCol.loadSpecification(
                    FreeColRules.getFreeColRulesFile(rules), null, "model.difficulty.medium");
                specification.setBoolean(GameOptions.TELEPORT_REF, teleport);
                specification.setInteger(GameOptions.TURNS_TO_SAIL, 6);
                Game game = ServerTestHelper.startServerGame(
                    getCoastTestMap(spec().getTileType("model.tile.plains"), true), specification);
                // MockMapGenerator moves tiles without remapping their rules types.
                game.getMap().forEachTile(t -> t.setType(specification.getTileType(t.getType().getId())));
                game.getMap().resetContiguity();
                game.getMap().resetHighSeasCount();
                ServerPlayer rebel = getServerPlayer(game, "model.nation.dutch");
                rebel.setEntryTile(game.getMap().getTile(19, 8));
                Colony colony = new ServerColony(game, rebel, "Test port", game.getMap().getTile(9, 8));
                rebel.addSettlement(colony);
                colony.placeSettlement(true);
                for (int i = 0; i < 3; i++) {
                    new ServerUnit(game, colony.getTile(), rebel,
                        specification.getUnitType("model.unit.freeColonist")).setLocation(colony);
                }
                rebel.setIndependentNationName("Test republic");
                rebel.changePlayerType(Player.PlayerType.REBEL);
                InGameController igc = ServerTestHelper.getInGameController();
                ServerPlayer mother = igc.createREFPlayer(rebel);
                mother.exploreMap(true);
                assertTrue(mother.getRebels().contains(rebel));
                mother.csChangeStance(Stance.WAR, rebel, true, new ChangeSet());
                REFAIPlayer ai = (REFAIPlayer)ServerTestHelper.getServer().getAIPlayer(mother);
                assertTrue(rules + ": expedition initialized", ai.initialize(teleport));
                List<Unit> ships = mother.getUnits()
                    .filter(Unit::isNaval).collect(java.util.stream.Collectors.toList());
                assertTrue(ships.size() > 1);
                var launch = InGameController.class.getDeclaredMethod("csLaunchREF",
                    ServerPlayer.class, boolean.class, ChangeSet.class);
                launch.setAccessible(true);
                launch.invoke(igc, mother, teleport, new ChangeSet());
                assertNotNull(mother.getEntryTile());
                if (teleport) {
                    assertEquals(0, mother.getExpeditionWaves());
                    for (Unit ship : ships) {
                        assertTrue("Teleport must place every ship on the map", ship.hasTile());
                        assertEquals(ship.getFullEntryLocation(), ship.getTile());
                        assertEquals(-1, ship.getWorkLeft());
                    }
                    // A subsequent reinforcement must use this option too and
                    // must not retask the ships already at their landing sites.
                    Unit deployed = ships.get(0);
                    var deployedEntry = deployed.getEntryLocation();
                    var deployedMission = ai.getAIMain().getAIUnit(deployed).getMission();
                    ServerUnit extraShip = new ServerUnit(game, mother.getEurope(), mother,
                        specification.getUnitType("model.unit.manOWar"));
                    Unit extraTroop = new ServerUnit(game, extraShip, mother, specification.getUnitType("model.unit.kingsRegular"),
                        specification.getRole("model.role.infantry"));
                    assertTrue("Reinforcement is offensive: " + extraTroop, extraTroop.isOffensiveUnit());
                    assertTrue(extraTroop.isInEurope());
                    assertNotNull(ai.getAIMain().getAIUnit(extraTroop));
                    mother.setExpeditionWaves(2);
                    igc.csSendExpeditionWave(mother, new ChangeSet());
                    assertTrue("Reinforcements must teleport too", extraShip.hasTile());
                    assertEquals(0, mother.getExpeditionWaves());
                    assertSame(deployedEntry, deployed.getEntryLocation());
                    assertSame(deployedMission, ai.getAIMain().getAIUnit(deployed).getMission());
                } else {
                    assertTrue("Sailing must retain later waves", mother.getExpeditionWaves() > 0);
                    assertTrue(ships.stream().anyMatch(Unit::isInEurope));
                    Unit sailing = ships.stream().filter(u -> u.getLocation() == mother.getHighSeas())
                        .findFirst().orElseThrow();
                    assertEquals(rules.equals("classic") ? 6 : 5, sailing.getSailTurns());
                    assertEquals(sailing.getSailTurns(), sailing.getWorkLeft());
                    ((ServerUnit)sailing).csNewTurn(new Random(5), new LogBuilder(0), new ChangeSet());
                    assertEquals("REF travel must not be forced to finish in one turn",
                        sailing.getSailTurns() - 1, sailing.getWorkLeft());
                    assertFalse(sailing.hasTile());
                    while (mother.getExpeditionWaves() > 0) {
                        igc.csSendExpeditionWave(mother, new ChangeSet());
                    }
                    for (Unit ship : ships) {
                        assertFalse(ship.isInEurope());
                        assertFalse(ship.hasTile());
                    }
                }
                ServerTestHelper.stopServerGame();
            }
        }
    }

    private static final UnitType artilleryType
        = spec().getUnitType("model.unit.artillery");
    private static final UnitType soldierType
        = spec().getUnitType("model.unit.kingsRegular");


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    public void testCreateREFPlayer() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        final Specification spec = game.getSpecification();
        InGameController igc = ServerTestHelper.getInGameController();

        // Create player
        final ServerPlayer player1 = getServerPlayer(game, "model.nation.dutch");
        final Force exf = player1.getMonarch().getExpeditionaryForce();
        // Update to have full naval capacity
        exf.prepareToBoard(null);
        List<AbstractUnit> refBeforeIndependence = exf.getUnitList();
        
        ServerPlayer refPlayer = igc.createREFPlayer(player1);

        assertNotNull("REF player is null", refPlayer);
        assertNotNull("Player ref is null", player1.getREFPlayer());
        assertEquals("REF player should be player1 ref", refPlayer,
            player1.getREFPlayer());

        Force newf = new Force(spec);
        for (Unit u : refPlayer.getUnitSet()) {
            newf.add(new AbstractUnit(u.getType(), u.getRole().getId(), 1));
        }
        assertTrue("REF player force != Player monarch Expeditionary force",
                   new Force(spec, refBeforeIndependence, null).matchAll(newf));
        assertTrue("Mobilized units still counted as reserves", exf.getUnitList().isEmpty());
        assertSame("Mother country must persist", refPlayer, igc.createREFPlayer(player1));
    }


    public void testAddToREF() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        final Specification spec = game.getSpecification();
        InGameController igc = ServerTestHelper.getInGameController();
        Random random = ServerTestHelper.getServer().getServerRandom();

        // Create player
        final ServerPlayer player1 = getServerPlayer(game, "model.nation.dutch");
        final Monarch monarch = player1.getMonarch();
        game.setTurn(new Turn(200));
        assertTrue("REF addition",
                   monarch.actionIsValid(Monarch.MonarchAction.ADD_TO_REF));

        // If the REF has too many land units, it should add more naval,
        // if it has enough naval it should add more land.
        // If this does not happen, this test will fail by looping forever.
        final Force exf = monarch.getExpeditionaryForce();
        int done = 0;
        while (done != 3) {
            boolean naval = monarch.shouldAddNavalUnit();
            AbstractUnit au = monarch.addToREF(random);
            assertNotNull("REF add", au);
            if (naval) {
                assertTrue("Naval unit required", au.getType(spec).isNaval());
            } else {
                assertFalse("Land unit required", au.getType(spec).isNaval());
            }
            if (au.getType(spec).isNaval()) done |= 2; else done |= 1;
        }
    }

    public void testPermanentMotherCountry() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerPlayer colony = getServerPlayer(game, "model.nation.dutch");
        Force original = new Force(game.getSpecification(),
            colony.getMonarch().getExpeditionaryForce().getUnitList(), null);
        ServerTestHelper.getServer().ensureEuropeanStates();
        Player mother = colony.getMotherCountry();
        assertNotNull(mother);
        assertTrue(mother.isMetropole());
        assertFalse(mother.hasSettlements());
        assertEquals(0, mother.getUnitCount());
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, ((ServerPlayer)mother).checkForDeath());
        assertTrue(original.matchAll(mother.getMilitaryReserve()));
        assertSame(mother.getMilitaryReserve(), colony.getMonarch().getExpeditionaryForce());
        ServerTestHelper.getServer().ensureEuropeanStates();
        assertSame(mother, colony.getMotherCountry());
        game.setCurrentPlayer(colony);
        assertFalse(game.getNextPlayer().isMetropole());
    }

    public void testMotherCountryTreaties() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerTestHelper.getServer().ensureEuropeanStates();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        ServerPlayer spanish = getServerPlayer(game, "model.nation.spanish");
        ServerPlayer mother = (ServerPlayer)dutch.getMotherCountry();
        ServerPlayer spain = (ServerPlayer)spanish.getMotherCountry();
        french.setMotherCountry(mother);
        assertSame(dutch.getMonarch().getExpeditionaryForce(), french.getMonarch().getExpeditionaryForce());
        InGameController igc = ServerTestHelper.getInGameController();
        igc.csEuropeanStance(mother, spain, Stance.WAR, new ChangeSet());
        assertTrue(mother.atWarWith(spain));
        assertTrue(dutch.atWarWith(spanish));
        assertTrue(french.atWarWith(spanish));
        assertFalse(dutch.atWarWith(french));
        igc.csEuropeanStance(mother, spain, Stance.PEACE, new ChangeSet());
        assertFalse(dutch.atWarWith(spanish));
        assertFalse(french.atWarWith(spanish));
        french.setIndependentNationName("Independent French");
        french.changePlayerType(Player.PlayerType.INDEPENDENT);
        Player.makeContact(dutch, french);
        assertTrue("Former common parent must not prevent ordinary independent diplomacy",
            dutch.getMonarch().collectPotentialEnemies().contains(french));
    }
}
