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
import java.util.ArrayList;
import java.util.HashSet;

import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.FreeCol;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Force;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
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
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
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

    private static int count(Force force) {
        return force.getUnitList().stream().mapToInt(AbstractUnit::getNumber).sum();
    }

    /** The royal army leaves a small garrison and marches on. */
    public void testRoyalArmyMarchesOn() {
        final Game game = ServerTestHelper.startServerGame(
            getCoastTestMap(spec().getTileType("model.tile.plains"), true));
        final Specification spec = game.getSpecification();
        final ServerPlayer rebel = getServerPlayer(game, "model.nation.dutch");
        rebel.setEntryTile(game.getMap().getTile(19, 8));
        final Colony[] towns = new Colony[2];
        for (int i = 0; i < towns.length; i++) {
            towns[i] = new ServerColony(game, rebel, "Town" + i,
                game.getMap().getTile(9 - 3 * i, 8 - 4 * i));
            rebel.addSettlement(towns[i]);
            towns[i].placeSettlement(true);
            for (int n = 0; n < 3; n++) {
                new ServerUnit(game, towns[i].getTile(), rebel,
                    spec.getUnitType("model.unit.freeColonist"))
                    .setLocation(towns[i]);
            }
        }
        rebel.setIndependentNationName("Test republic");
        rebel.changePlayerType(Player.PlayerType.REBEL);
        final ServerPlayer mother = ServerTestHelper.getInGameController()
            .createREFPlayer(rebel);
        mother.exploreMap(true);
        mother.csChangeStance(Stance.WAR, rebel, true, new ChangeSet());
        final REFAIPlayer ai
            = (REFAIPlayer)ServerTestHelper.getServer().getAIPlayer(mother);

        // One town has fallen, 13 men and guns are in it.
        ((ServerColony)towns[0]).csChangeOwner(mother, true, null, new ChangeSet());
        assertEquals(mother, towns[0].getOwner());
        final List<AIUnit> army = new ArrayList<>();
        for (int i = 0; i < 13; i++) {
            Unit u = (i < 3)
                ? new ServerUnit(game, towns[0].getTile(), mother,
                    spec.getUnitType("model.unit.artillery"))
                : new ServerUnit(game, towns[0].getTile(), mother,
                    spec.getUnitType("model.unit.kingsRegular"),
                    spec.getRole((i < 5) ? "model.role.cavalry"
                        : "model.role.infantry"));
            AIUnit au = ai.getAIMain().getAIUnit(u);
            assertNotNull(au);
            army.add(au);
        }
        ai.commandArmy(new HashSet<>(army), new LogBuilder(0));
        checkOrders(army, towns, 2);

        // The orders do not change from one turn to the next.
        final List<Object> before = new ArrayList<>();
        for (AIUnit au : army) before.add(au.getMission());
        ai.commandArmy(new HashSet<>(army), new LogBuilder(0));
        for (int i = 0; i < army.size(); i++) {
            assertSame(before.get(i), army.get(i).getMission());
        }

        // Three rebel soldiers near the town keep two more at home.
        for (int i = 0; i < 3; i++) {
            new ServerUnit(game, game.getMap().getTile(9, 10), rebel,
                spec.getUnitType("model.unit.veteranSoldier"),
                spec.getRole("model.role.soldier"));
        }
        mother.invalidateCanSeeTiles();
        ai.commandArmy(new HashSet<>(army), new LogBuilder(0));
        int home = 0, raiders = 0;
        for (AIUnit au : army) {
            if (au.getMission().getTarget() == towns[0]) home++;
            if (au.getMission().getTarget() instanceof Unit) raiders++;
        }
        assertEquals("Garrison under threat", 4, home);
        assertEquals("One rider for one group of raiders", 1, raiders);

        // Passengers at sea need their ship, unless they can step ashore.
        final Unit ship = new ServerUnit(game, game.getMap().getTile(19, 8),
            mother, spec.getUnitType("model.unit.manOWar"));
        final Unit aboard = new ServerUnit(game, ship, mother,
            spec.getUnitType("model.unit.kingsRegular"),
            spec.getRole("model.role.infantry"));
        assertTrue(aboard.shouldTakeTransportTo(towns[1]));
        assertFalse(army.get(5).getUnit().shouldTakeTransportTo(towns[1]));
        final AIUnit passenger = ai.getAIMain().getAIUnit(aboard);
        army.add(passenger);
        ai.commandArmy(new HashSet<>(army), new LogBuilder(0));
        assertFalse(towns[1].isConnectedPort());
        assertSame("No enemy port left", towns[0],
            passenger.getMission().getTarget());
    }

    private void checkOrders(List<AIUnit> army, Colony[] towns, int garrison) {
        int home = 0;
        for (AIUnit au : army) {
            assertNotNull(au.getMission());
            if (au.getMission() instanceof DefendSettlementMission) {
                assertSame(towns[0], au.getMission().getTarget());
                assertFalse("Foot soldiers stay behind",
                    au.getUnit().isMounted() || !au.getUnit().isPerson());
                home++;
            } else {
                assertTrue(au.getMission() instanceof UnitSeekAndDestroyMission);
                assertSame(towns[1], au.getMission().getTarget());
            }
        }
        assertEquals(garrison, home);
    }

    /** Every crown has its own army, and none shares counters with the rules. */
    public void testSeparateArmies() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerTestHelper.getServer().ensureEuropeanStates();
        final Specification spec = game.getSpecification();
        Player dutch = getServerPlayer(game, "model.nation.dutch");
        Player french = getServerPlayer(game, "model.nation.french");
        Force dutchArmy = dutch.getMotherCountry().getMilitaryReserve();
        Force frenchArmy = french.getMotherCountry().getMilitaryReserve();
        final int start = count(frenchArmy);
        final int rules = count(new Force(spec, spec.getUnitList(GameOptions.REF_FORCE), null));
        assertEquals(rules, start);

        for (int i = 0; i < 20; i++)
            dutch.getMonarch().addToREF(ServerTestHelper.getServer().getServerRandom());
        assertEquals(start + 20, count(dutchArmy));
        assertEquals("French army grew with the Dutch", start, count(frenchArmy));
        assertEquals("Rules grew with the Dutch", rules,
            count(new Force(spec, spec.getUnitList(GameOptions.REF_FORCE), null)));

        // Neither may a list handed out, nor the intervention force.
        frenchArmy.getUnitList().get(0).addToNumber(100);
        assertEquals(start, count(frenchArmy));
        final int help = count(french.getMonarch().getInterventionForce());
        AbstractUnit au = dutch.getMonarch().getInterventionForce().getLandUnitsList().get(0);
        dutch.getMonarch().getInterventionForce().add(au);
        assertEquals(help, count(french.getMonarch().getInterventionForce()));
    }

    /** What a colony pays goes to its own crown only. */
    public void testCrownTreasury() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerTestHelper.getServer().ensureEuropeanStates();
        final Specification spec = game.getSpecification();
        InGameController igc = ServerTestHelper.getInGameController();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        Player crown = dutch.getMotherCountry(), other = french.getMotherCountry();
        assertNotSame(crown, other);
        crown.setGold(0); other.setGold(0);
        GoodsType silver = spec.getGoodsType("model.goods.silver");

        // Taxes on sales
        dutch.setTax(0);
        dutch.sellInEurope(null, null, silver, 100);
        assertEquals("No tax, no income", 0, crown.getGold());
        dutch.setTax(50);
        int tax = dutch.getMarket().getSalePrice(silver, 100);
        tax -= (100 - 50) * tax / 100;
        assertTrue(tax > 0);
        dutch.sellInEurope(null, null, silver, 100);
        assertEquals(tax, crown.getGold());

        // Arrears
        crown.setGold(0); dutch.setGold(1000);
        dutch.getMarket().setArrears(silver, 700);
        igc.payArrears(dutch, silver);
        assertEquals(300, dutch.getGold());
        assertEquals(700, crown.getGold());

        // The crown's share of a treasure train
        crown.setGold(0); dutch.setGold(0);
        Unit train = new ServerUnit(game, dutch.getEurope(), dutch,
            spec.getUnitType("model.unit.treasureTrain"));
        train.setTreasureAmount(5000);
        igc.cashInTreasureTrain(dutch, train);
        assertTrue(crown.getGold() > 0);
        assertEquals(5000, dutch.getGold() + crown.getGold());
        assertEquals("Another crown was paid", 0, other.getGold());

        // Rebels pay nothing
        crown.setGold(0);
        dutch.changePlayerType(Player.PlayerType.REBEL);
        dutch.payCrown(100);
        assertEquals(0, crown.getGold());
    }

    /**
     * Each crown spends its own treasury, at most one unit per turn, and
     * keeps a war chest of an eighth of its army.
     */
    public void testRoyalMuster() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerTestHelper.getServer().ensureEuropeanStates();
        final Specification spec = game.getSpecification();
        InGameController igc = ServerTestHelper.getInGameController();
        Player crown = getServerPlayer(game, "model.nation.dutch").getMotherCountry();
        Player other = getServerPlayer(game, "model.nation.french").getMotherCountry();
        final int price = spec.getInteger(GameOptions.REF_UNIT_PRICE);
        final int start = count(crown.getMilitaryReserve());

        game.setTurn(new Turn(9)); // Not a muster turn, only income
        final int income = Monarch.getArmyIncome(spec, game.getTurn().getYear());
        final int chest = price * (start / 8);
        crown.setGold(chest + 3 * price); other.setGold(0);
        igc.csRoyalArmies(new ChangeSet());
        assertEquals(chest + 3 * price + income, crown.getGold());
        assertEquals(start, count(crown.getMilitaryReserve()));

        game.setTurn(new Turn(10));
        igc.csRoyalArmies(new ChangeSet());
        assertEquals(chest + 2 * income, crown.getGold());
        assertEquals(start + 3, count(crown.getMilitaryReserve()));
        assertEquals(2 * income, other.getGold());
        assertEquals(start, count(other.getMilitaryReserve()));

        game.setTurn(new Turn(20));
        crown.setGold(50 * price);
        igc.csRoyalArmies(new ChangeSet());
        assertEquals(start + 13, count(crown.getMilitaryReserve()));

        assertEquals(2 * Monarch.getArmyIncome(spec, 1599), Monarch.getArmyIncome(spec, 1600));
        assertEquals(8 * Monarch.getArmyIncome(spec, 1599), Monarch.getArmyIncome(spec, 1750));
    }
}
