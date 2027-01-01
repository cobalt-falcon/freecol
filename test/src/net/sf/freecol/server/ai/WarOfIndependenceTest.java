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

package net.sf.freecol.server.ai;

import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.WarStatus;
import net.sf.freecol.common.model.WarStatus.Field;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.military.RebelArmy;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;


/** The war scale, the royal war chest and the ways the war can end. */
public class WarOfIndependenceTest extends FreeColTestCase {

    private Game game;
    private Specification spec;
    private InGameController igc;
    private ServerPlayer rebel, mother;
    private final Colony[] towns = new Colony[2];


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    /** A rebel with two towns of three people, just at war with its crown. */
    private void rebel(int treasury) {
        game = ServerTestHelper.startServerGame(
            getCoastTestMap(spec().getTileType("model.tile.plains"), true));
        spec = game.getSpecification();
        igc = ServerTestHelper.getInGameController();
        game.setTurn(new Turn(200));
        rebel = getServerPlayer(game, "model.nation.dutch");
        rebel.setEntryTile(game.getMap().getTile(19, 8));
        for (int i = 0; i < towns.length; i++) {
            towns[i] = new ServerColony(game, rebel, "Town" + i,
                game.getMap().getTile(9, 8 - 4 * i));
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
        mother = igc.createREFPlayer(rebel);
        mother.exploreMap(true);
        mother.csChangeStance(Stance.WAR, rebel, true, new ChangeSet());
        mother.setGold(treasury);
        for (Colony c : towns) mother.recordColonyOrigin(c, rebel);
    }

    private void loseTown(int i) {
        ((ServerColony)towns[i]).csChangeOwner(mother, true, null, new ChangeSet());
        assertEquals(mother, towns[i].getOwner());
    }

    private void killSoldiers(int percent) {
        List<Unit> men = mother.getUnits().filter(u -> !u.isNaval())
            .collect(java.util.stream.Collectors.toList());
        for (int i = 0; i < men.size() * percent / 100; i++) {
            ((ServerUnit)men.get(i)).dispose();
        }
    }

    private void nextTurn() {
        game.setTurn(game.getTurn().next());
        igc.csRoyalArmies(new ChangeSet());
    }

    public void testScale() {
        rebel(0);
        WarStatus war = new WarStatus(100);
        war.set(Field.REBELS, 50);
        war.set(Field.CHEST, 5);
        war.update(spec);
        assertEquals(WarStatus.NEUTRAL - 5, war.get(Field.INDEX));
        war.set(Field.LOST, 100);
        war.set(Field.TURNS, 30);
        war.set(Field.BELLS, -1);
        war.set(Field.CHEST, 0);
        war.update(spec);
        assertEquals(100, war.get(Field.INDEX));
        assertEquals(45, war.get(Field.PREVIOUS));
        assertEquals(1, war.get(Field.STREAK));
        war.set(Field.LOST, 0);
        war.set(Field.OCCUPIED, 100);
        war.set(Field.TURNS, 0);
        war.set(Field.BELLS, 0);
        war.set(Field.CHEST, 20);
        war.update(spec);
        assertEquals(0, war.get(Field.INDEX));
        assertEquals("The other side starts anew", -1, war.get(Field.STREAK));
        assertEquals(war.toString(), new WarStatus(war.toString()).toString());
        // Waiting does not win the war soon.
        war = new WarStatus(0);
        war.set(Field.TURNS, 20);
        war.set(Field.REBELS, 100);
        war.update(spec);
        assertTrue(war.get(Field.INDEX) < war.getVictoryLimit(spec));
        // In a long war a smaller lead is enough, but it takes a lead.
        final int victory = spec.getInteger(GameOptions.WAR_VICTORY);
        final int defeat = spec.getInteger(GameOptions.WAR_DEFEAT);
        war.set(Field.TURNS, WarStatus.LONG_WAR);
        assertEquals(victory, war.getVictoryLimit(spec));
        assertEquals(defeat, war.getDefeatLimit(spec));
        war.set(Field.TURNS, WarStatus.LONG_WAR + 7);
        assertEquals(victory - 7, war.getVictoryLimit(spec));
        assertEquals(defeat + 7, war.getDefeatLimit(spec));
        war.set(Field.TURNS, 1000);
        assertEquals(WarStatus.NEUTRAL + 5, war.getVictoryLimit(spec));
        assertEquals(WarStatus.NEUTRAL - 5, war.getDefeatLimit(spec));
    }

    public void testCrownMakesPeace() {
        rebel(0);
        // The French help, by a treaty
        final ServerPlayer french = getServerPlayer(game, "model.nation.french");
        french.csChangeStance(Stance.WAR, mother, true, new ChangeSet());
        assertTrue(french.atWarWith(mother));
        // A small town lost, but the royal army is gone.
        loseTown(1);
        new ServerUnit(game, towns[1].getTile(), mother,
            spec.getUnitType("model.unit.artillery"));
        spec.setInteger(GameOptions.WAR_OCCUPATION_WEIGHT, 5);
        nextTurn();
        assertEquals(0, rebel.getWar().get(Field.LOST));
        assertEquals(50, rebel.getWar().get(Field.OCCUPIED));
        killSoldiers(100);
        for (int i = 1; i < WarStatus.PATIENCE; i++) {
            nextTurn();
            assertEquals(100, rebel.getWar().get(Field.LOST));
            assertEquals(i, rebel.getWar().get(Field.STREAK));
            assertTrue(rebel.isRebel());
        }
        nextTurn();
        assertEquals(Player.PlayerType.INDEPENDENT, rebel.getPlayerType());
        assertNull(rebel.getWar());
        assertEquals(rebel, towns[1].getOwner());
        assertEquals(Stance.PEACE, rebel.getStance(mother));
        assertEquals(Stance.PEACE, french.getStance(mother));
        assertEquals(Stance.PEACE, mother.getStance(french));
        assertFalse(mother.hasSettlements());
        assertFalse(mother.isExpeditionMobilized());
        assertEquals(0, mother.getExpeditionStrength());
    }

    public void testRebellionCollapses() {
        rebel(18000);
        spec.setInteger(GameOptions.WAR_OCCUPATION_WEIGHT, 100);
        loseTown(1);
        final ServerPlayer french = getServerPlayer(game, "model.nation.french");
        french.csChangeStance(Stance.WAR, mother, true, new ChangeSet());
        rebel.setAI(true);
        rebel.modifyLiberty(100);
        for (int i = 1; i < WarStatus.PATIENCE; i++) {
            nextTurn();
            assertEquals(-i, rebel.getWar().get(Field.STREAK));
        }
        nextTurn();
        assertEquals(Player.PlayerType.COLONIAL, rebel.getPlayerType());
        assertEquals("A new war starts anew", 0, rebel.getInterventionBells());
        assertEquals("Colonies come back", rebel, towns[1].getOwner());
        assertNull(rebel.getWar());
        assertEquals(Stance.PEACE, french.getStance(mother));
    }

    public void testPlayerDecides() {
        rebel(18000);
        spec.setInteger(GameOptions.WAR_OCCUPATION_WEIGHT, 100);
        loseTown(1);
        rebel.setAI(false);
        for (int i = 0; i < WarStatus.PATIENCE; i++) {
            assertFalse(i > 0 && rebel.getWar().isLost());
            nextTurn();
        }
        final WarStatus war = rebel.getWar();
        final int now = game.getTurn().getNumber();
        assertTrue(rebel.isRebel());
        assertTrue(war.shouldAsk(now));
        war.set(Field.ASKED, now);
        assertFalse(war.shouldAsk(now + 1));
        assertTrue(war.shouldAsk(now + WarStatus.ASK_AGAIN));
        game.setCurrentPlayer(rebel);
        igc.rebellionCollapse(rebel, false);
        assertTrue("Fights on", rebel.isRebel());
        igc.rebellionCollapse(rebel, true);
        assertEquals(Player.PlayerType.COLONIAL, rebel.getPlayerType());
        assertEquals(rebel, towns[1].getOwner());
    }

    public void testReinforcements() {
        rebel(18000);
        mother.setExpeditionWaves(0);
        for (int i = 0; i < 6; i++) nextTurn();
        final int men = (int)mother.getUnits().filter(u -> !u.isNaval()).count();
        final int strength = mother.getExpeditionStrength();
        assertTrue("The chest stays closed", mother.getGold() >= 18000);
        killSoldiers(60);
        final int left = (int)mother.getUnits().filter(u -> !u.isNaval()).count();
        assertTrue(left < men);
        nextTurn();
        // The crown itself goes shopping, for royal units only.
        final List<Unit> before = mother.getUnits()
            .collect(java.util.stream.Collectors.toList());
        final REFAIPlayer ai
            = (REFAIPlayer)ServerTestHelper.getServer().getAIPlayer(mother);
        ai.buyUnitsInEurope(new LogBuilder(0));
        final List<Unit> bought = mother.getUnits()
            .filter(u -> !before.contains(u))
            .collect(java.util.stream.Collectors.toList());
        assertFalse(bought.isEmpty());
        for (Unit u : bought) {
            assertTrue(u.toString(), u.isNaval()
                ? "model.unit.manOWar".equals(u.getType().getId())
                : u.hasAbility(Ability.REF_UNIT));
            assertTrue(u.isInEurope());
        }
        assertTrue("The chest is spent", mother.getGold() < 2500);
        assertTrue(mother.getExpeditionStrength() > strength);
        final int gold = mother.getGold();
        mother.modifyGold(50000);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertEquals("Not every turn", gold + 50000, mother.getGold());
        nextTurn();
        assertTrue("The war looks better", rebel.getWar().get(Field.LOST) < 60);
    }

    /** An even war must not go on for ever while the chest is full. */
    public void testLongSiege() {
        rebel(18000);
        mother.setExpeditionWaves(0);
        nextTurn();
        final REFAIPlayer ai
            = (REFAIPlayer)ServerTestHelper.getServer().getAIPlayer(mother);
        final net.sf.freecol.common.model.WarStatus war = rebel.getWar();
        war.set(Field.INDEX, 47);
        war.set(Field.TREASURY, -10);
        war.set(Field.REINFORCED, 0);
        final int gold = mother.getGold();
        war.set(Field.TURNS, 20);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertEquals("Patience", gold, mother.getGold());
        war.set(Field.TURNS, 40);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertTrue("No more patience", mother.getGold() < gold);
        // A crown that is winning needs nobody.
        war.set(Field.INDEX, 38);
        war.set(Field.REINFORCED, 0);
        mother.setGold(gold);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertEquals("No need", gold, mother.getGold());
    }

    public void testRoyalPrices() {
        rebel(0);
        assertEquals(10000, mother.getRoyalPrice(mother.getRoyalUnit(true, false)));
        assertEquals(2500, mother.getRoyalPrice(mother.getRoyalUnit(false, false)));
        assertEquals(3000, mother.getRoyalPrice(mother.getRoyalUnit(false, true)));
        // Without ships the first purchase is one.
        nextTurn();
        rebel.getWar().set(Field.INDEX, 80);
        mother.setExpeditionWaves(0);
        for (Unit u : mother.getUnits().filter(Unit::isNaval)
                 .collect(java.util.stream.Collectors.toList())) {
            ((ServerUnit)u).dispose();
        }
        final REFAIPlayer ai
            = (REFAIPlayer)ServerTestHelper.getServer().getAIPlayer(mother);
        mother.setGold(9000);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertEquals("Nobody could sail", 9000, mother.getGold());
        mother.setGold(15500);
        ai.buyUnitsInEurope(new LogBuilder(0));
        assertEquals(1, mother.getUnits().filter(Unit::isNaval).count());
        assertEquals(500, mother.getGold());
    }

    private void ring(int bells) {
        rebel.modifyLiberty(bells);
        rebel.csNewTurn(new Random(1), new LogBuilder(0), new ChangeSet());
        nextTurn();
    }

    public void testForeignAidInSteps() {
        rebel(0);
        final GoodsType muskets = spec.getGoodsType("model.goods.muskets");
        final int total = spec.getInteger(GameOptions.INTERVENTION_BELLS);
        rebel.setGold(0);
        nextTurn();
        ring(total / 20);
        assertEquals(0, rebel.getWar().getAidStep());
        assertEquals(0, rebel.getWar().get(Field.AID));
        // Gold and arms, once.
        ring(total / 20);
        assertEquals(1, rebel.getWar().getAidStep());
        assertEquals(3, rebel.getWar().get(Field.AID));
        assertEquals(2 * spec.getInteger(GameOptions.WAR_SUPPORT_GOLD), rebel.getGold());
        assertEquals("As much as there is room for", 200, towns[0].getGoodsCount(muskets) + towns[1].getGoodsCount(muskets));
        final long ships = navy();
        ring(0);
        assertEquals("As much as there is room for", 200, towns[0].getGoodsCount(muskets) + towns[1].getGoodsCount(muskets));
        // Warships.
        ring(total / 5);
        assertEquals(2, rebel.getWar().getAidStep());
        assertEquals(6, rebel.getWar().get(Field.AID));
        assertEquals(ships + 2, navy());
        assertEquals(2, rebel.getInterventionUnits().size());
        // The army.
        ring(total);
        assertTrue(rebel.getWar().hasAid());
        assertEquals(10, rebel.getWar().get(Field.AID));
        final int units = rebel.getInterventionUnits().size();
        assertEquals("The promised army and the two ships",
            2 + rebel.getMonarch().getInterventionForce().getUnitList().stream()
                .mapToInt(AbstractUnit::getNumber).sum(), units);
        ring(total);
        assertEquals(units, rebel.getInterventionUnits().size());
    }

    private long navy() {
        return rebel.getUnits().filter(Unit::isNaval).count();
    }

    private AIUnit soldier(ServerPlayer owner, Colony town, String type, String role) {
        final Unit u = new ServerUnit(game, town.getTile(), owner,
            spec.getUnitType(type), spec.getRole(role));
        ServerTestHelper.getServer().getAIMain().findNewObjects(true);
        return ServerTestHelper.getServer().getAIMain().getAIUnit(u);
    }

    /** The troops with orders to take back the second town. */
    private long attackers(java.util.Set<AIUnit> army) {
        return new RebelArmy((EuropeanAIPlayer)ServerTestHelper.getServer()
                .getAIMain().getAIPlayer(rebel), new LogBuilder(-1))
            .command(army).stream()
            .filter(au -> au.getMission() instanceof UnitSeekAndDestroyMission
                && au.getMission().getTarget() == towns[1]).count();
    }

    public void testRebelsTakeBackTowns() {
        rebel(0);
        rebel.setAI(true);
        rebel.exploreMap(true);
        final java.util.Set<AIUnit> army = new java.util.HashSet<>();
        army.add(soldier(rebel, towns[0], "model.unit.veteranSoldier", "model.role.soldier"));
        for (int i = 0; i < 4; i++) {
            army.add(soldier(rebel, towns[0], "model.unit.veteranSoldier", "model.role.dragoon"));
        }
        assertEquals("Nothing to free", 0, attackers(army));
        loseTown(1);
        soldier(mother, towns[1], "model.unit.kingsRegular", "model.role.infantry");
        final long n = attackers(army);
        assertTrue("Enough men go: " + n, n >= 2);
        assertTrue("A guard stays: " + n, n <= 4);
        for (int i = 0; i < 8; i++) {
            soldier(mother, towns[1], "model.unit.kingsRegular", "model.role.infantry");
        }
        assertEquals("No hopeless attack", 0, attackers(army));

        // A soldier in the open next to the town is an easy target.
        final AIUnit gun = soldier(rebel, towns[0], "model.unit.artillery", "model.role.default");
        army.add(gun);
        final AIUnit besieger = soldier(mother, towns[1], "model.unit.kingsRegular", "model.role.infantry");
        besieger.getUnit().setLocation(game.getMap().getTile(9, 9));
        attackers(army);
        assertTrue(gun.getMission() instanceof UnitSeekAndDestroyMission);
        assertEquals("A sortie", besieger.getUnit(), gun.getMission().getTarget());
    }

    public void testRebelArmyKeepsItsOrders() {
        rebel(0);
        rebel.setAI(true);
        rebel.exploreMap(true);
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer()
            .getAIMain().getAIPlayer(rebel);
        final java.util.Set<AIUnit> army = new java.util.HashSet<>();
        for (int i = 0; i < 5; i++) {
            army.add(soldier(rebel, towns[0], "model.unit.veteranSoldier", "model.role.dragoon"));
        }
        loseTown(1);
        soldier(mother, towns[1], "model.unit.kingsRegular", "model.role.infantry");
        final java.util.List<AIUnit> troops = new java.util.ArrayList<>(army);
        ai.commandArmy(army, new net.sf.freecol.common.util.LogBuilder(-1));
        assertTrue("The attack goes on", troops.stream().anyMatch(au ->
                au.getMission() instanceof UnitSeekAndDestroyMission
                    && au.getMission().getTarget() == towns[1]));

        // With a royal army around the town the walls are safer.
        final net.sf.freecol.common.model.Tile field = towns[1].getTile()
            .getSurroundingTiles(1, 3).stream()
            .filter(t -> t.isLand() && !t.hasSettlement() && rebel.canSee(t))
            .findFirst().get();
        for (int i = 0; i < 2; i++) {
            soldier(mother, towns[1], "model.unit.kingsRegular", "model.role.infantry")
                .getUnit().setLocation(field);
        }
        assertEquals("Defend first", 0, attackers(army));
    }

    public void testRebelsUseTheirArms() {
        rebel(0);
        rebel.setAI(true);
        final AIUnit foot = soldier(rebel, towns[0], "model.unit.veteranSoldier", "model.role.soldier");
        final AIUnit bare = soldier(rebel, towns[0], "model.unit.veteranSoldier", "model.role.default");
        final java.util.Set<AIUnit> army = new java.util.HashSet<>();
        army.add(foot);
        // A few horses stay to breed.
        towns[0].addGoods(spec.getGoodsType("model.goods.horses"), 60);
        towns[0].addGoods(spec.getGoodsType("model.goods.muskets"), 50);
        game.setCurrentPlayer(rebel);
        attackers(army);
        assertTrue("Arms for the soldier", bare.getUnit().isArmed());
        assertTrue("And somebody rides",
            foot.getUnit().isMounted() || bare.getUnit().isMounted());
        // Whoever defends a rebellion is not sent to the fields.
        assertTrue(bare.getMission() instanceof DefendSettlementMission);
        assertFalse(bare.isAvailableForWork(towns[0]));
    }

    public void testCrownSellsAtMarketPrices() {
        rebel(0);
        final net.sf.freecol.common.model.GoodsType cloth
            = spec.getGoodsType("model.goods.cloth");
        spec.setInteger(GameOptions.TRADE_PROFIT_MULTIPLIER_CHEAT, 10);
        spec.setInteger(GameOptions.TRADE_PROFIT_MULTIPLIER_CHEAT_TURNS, 1000);
        mother.setAI(true);
        final int price = mother.getMarket().getSalePrice(cloth, 100);
        mother.sellInEurope(new java.util.Random(1), null, cloth, 100);
        assertEquals("No bonus for the crown", price, mother.getGold());
    }

    public void testWarChest() {
        rebel(0);
        // A crown without rebels keeps the price of an eighth of its army.
        final ServerPlayer french = getServerPlayer(game, "model.nation.french");
        final Player crown = french.getMotherCountry();
        final int price = spec.getInteger(GameOptions.REF_UNIT_PRICE);
        final int before = army(crown);
        crown.setGold(price * (before / 8 + 3));
        game.setTurn(new Turn(209));
        nextTurn();
        assertEquals(before + 3, army(crown));
        assertTrue(crown.getGold() >= price * (before / 8));
    }

    private static int army(Player crown) {
        return crown.getMilitaryReserve().getUnitList().stream()
            .mapToInt(AbstractUnit::getNumber).sum();
    }
}
