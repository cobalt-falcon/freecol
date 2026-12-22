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

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Unit.MoveType;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * Forts (2026-12-13): built by pioneers, a small fort holds its tile, a
 * large fort the ring around it; closed to players at peace, taken at
 * war by moving into it when empty, destroyed by its owner.
 */
public class ServerFortTest extends FreeColTestCase {

    private static final UnitType colonistType
        = spec().getUnitType("model.unit.freeColonist");
    private static final UnitType veteranType
        = spec().getUnitType("model.unit.veteranSoldier");
    private static final Role pioneerRole = spec().getRole("model.role.pioneer");
    private static final Role soldierRole = spec().getRole("model.role.soldier");


    public void testBuildUpgradeTakeDestroy() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final Map map = game.getMap();
        final Random random = new Random(1);
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        Tile tile = map.getTile(5, 8);

        TileImprovementType build = spec().getTileImprovementType(Fort.BUILD_IMPROVEMENT);
        TileImprovementType upgrade = spec().getTileImprovementType(Fort.UPGRADE_IMPROVEMENT);
        assertNotNull(build);
        assertNotNull(upgrade);
        Unit pioneer = new ServerUnit(game, tile, dutch, colonistType, pioneerRole);
        pioneer.changeRole(pioneerRole, 5);
        assertTrue(tile.isImprovementTypeAllowed(build));
        assertFalse(tile.isImprovementTypeAllowed(upgrade));
        assertTrue(Fort.canWork(pioneer, build));

        // Build: holds only its own tile, kept apart from the settlements.
        ChangeSet cs = new ChangeSet();
        Fort fort = dutch.csBuildFort(tile, random, cs);
        assertEquals(fort, tile.getSettlement());
        assertEquals(dutch, tile.getOwner());
        assertEquals(fort, tile.getOwningSettlement());
        assertEquals(0, fort.getRadius());
        assertEquals(1, fort.getOwnedTiles().size());
        assertTrue(dutch.getFortList().contains(fort));
        assertFalse(dutch.getSettlementList().contains(fort));
        assertTrue(fort.getName().startsWith("Fort"));
        assertTrue(game.isSettlementNameUsed(fort.getName()));
        assertEquals("dutch", fort.getStyle());
        assertFalse(tile.isImprovementTypeAllowed(build));
        assertTrue(tile.isImprovementTypeAllowed(upgrade));
        assertFalse("no fort next to a fort",
            Fort.canBuildAt(dutch, map.getTile(6, 8)));
        double smallBonus = fort.getDefenceModifiers().stream()
            .mapToDouble(Modifier::getValue).sum();

        // Upgrade: the ring around it, a stronger wall.
        dutch.csUpgradeFort(fort, new ChangeSet());
        assertTrue(fort.isLarge());
        assertEquals(1, fort.getRadius());
        assertEquals(9, fort.getOwnedTiles().size());
        for (Tile t : tile.getSurroundingTiles(1, 1)) {
            assertEquals(fort, t.getOwningSettlement());
        }
        assertTrue(fort.getDefenceModifiers().stream()
            .mapToDouble(Modifier::getValue).sum() > smallBonus);

        // A copy (as cached for a player, or saved) keeps level and style.
        Fort copy = (Fort)tile.getTileToCache().getSettlement();
        assertEquals(Fort.LARGE, copy.getLevel());
        assertEquals("the name goes with it", fort.getName(), copy.getName());
        assertEquals("dutch", copy.getStyle());

        // At peace the French can not enter.
        Tile next = map.getTile(5, 10);
        assertTrue(next.isAdjacent(tile));
        Unit soldier = new ServerUnit(game, next, french, veteranType, soldierRole);
        assertEquals(MoveType.MOVE_NO_ACCESS_SETTLEMENT,
            soldier.getMoveType(tile));
        // At war: the pioneer in it defends, empty it is taken.
        dutch.setStance(french, Stance.WAR);
        french.setStance(dutch, Stance.WAR);
        assertEquals(MoveType.ATTACK_UNIT, soldier.getMoveType(tile));
        pioneer.setLocation(map.getTile(2, 2));
        assertEquals(MoveType.MOVE, soldier.getMoveType(tile));
        Unit colonist = new ServerUnit(game, next, french, colonistType);
        assertEquals("only a military unit",
            MoveType.MOVE_NO_ACCESS_SETTLEMENT, colonist.getMoveType(tile));

        // Taken: French now, still Dutch-looking; a French upgrade would
        // make it French-looking.
        french.csTakeFort(soldier, fort, new ChangeSet());
        assertEquals(french, fort.getOwner());
        assertEquals(french, tile.getOwner());
        assertTrue(french.getFortList().contains(fort));
        assertFalse(dutch.getFortList().contains(fort));
        assertEquals("dutch", fort.getStyle());
        fort.setLevel(Fort.SMALL);
        fort.upgrade();
        assertEquals("french", fort.getStyle());

        // Destroyed by its owner's military unit.
        soldier.setLocation(tile);
        soldier.setMovesLeft(3);
        assertTrue(soldier.canDestroyFort());
        french.csDestroyFort(fort, new ChangeSet());
        assertFalse(tile.hasSettlement());
        assertFalse(french.getFortList().contains(fort));
    }

    public void testClaimLandAndRoads() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final Map map = game.getMap();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        Tile tile = map.getTile(5, 8);
        Unit pioneer = new ServerUnit(game, tile, dutch, colonistType, pioneerRole);
        assertNull(tile.getOwner());
        assertTrue("a pioneer may claim free land", pioneer.canClaimLand());
        pioneer.setMovesLeft(0);
        assertFalse("claiming takes the turn", pioneer.canClaimLand());
        Unit colonist = new ServerUnit(game, tile, dutch, colonistType);
        colonist.setMovesLeft(3);
        assertFalse("only a pioneer claims", colonist.canClaimLand());
    }

    public void testColonyInFortStepsDown() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final Map map = game.getMap();
        final InGameController igc = ServerTestHelper.getInGameController();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        for (int large = 0; large < 2; large++) {
            Tile tile = map.getTile(5 + 8 * large, 8);
            Fort fort = dutch.csBuildFort(tile, new Random(2), new ChangeSet());
            if (large == 1) dutch.csUpgradeFort(fort, new ChangeSet());
            String name = fort.getName();
            Unit colonist = new ServerUnit(game, tile, dutch, colonistType);
            colonist.setMovesLeft(3);
            igc.buildSettlementInFort(dutch, colonist, fort);
            Colony colony = tile.getColony();
            assertNotNull(colony);
            assertEquals(name, colony.getName());
            assertFalse(dutch.getFortList().contains(fort));
            // One step down: a large fort a stockade, a small fort nothing.
            if (large == 1) {
                assertEquals("model.building.stockade",
                    colony.getStockade().getType().getId());
            } else {
                assertNull(colony.getStockade());
            }
            assertEquals(colony, tile.getOwningSettlement());
        }
    }

    public void testAbandonedColonyLeavesFort() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final InGameController igc = ServerTestHelper.getInGameController();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        String[] walls = { null, "model.building.stockade", "model.building.fort",
                           "model.building.fortress" };
        int[] levels = { 0, Fort.SMALL, Fort.SMALL, Fort.SMALL };
        for (int i = 0; i < walls.length; i++) {
            Colony colony = getStandardColony(1, 3 + 4 * i, 4 + 2 * (i % 2));
            Tile tile = colony.getTile();
            String name = colony.getName();
            if (walls[i] != null) {
                colony.addBuilding(new ServerBuilding(game, colony,
                    spec().getBuildingType(walls[i])));
            }
            for (Unit u : colony.getUnitList()) u.setLocation(tile);
            igc.abandonSettlement(dutch, colony);
            assertNull(tile.getColony());
            if (walls[i] == null) {
                assertFalse(walls[i] + " leaves nothing", tile.hasSettlement());
            } else {
                assertTrue(walls[i], tile.getSettlement() instanceof Fort);
                Fort fort = (Fort)tile.getSettlement();
                assertEquals(walls[i], levels[i], fort.getLevel());
                assertEquals(name, fort.getName());
                assertEquals(dutch, tile.getOwner());
                assertTrue(dutch.getFortList().contains(fort));
            }
        }
    }

    public void testLooseLandOfAnotherEuropean() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final Map map = game.getMap();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        ServerPlayer french = getServerPlayer(game, "model.nation.french");
        Tile tile = map.getTile(5, 8);
        tile.changeOwnership(dutch, null); // a Dutch pioneer's claim
        Unit pioneer = new ServerUnit(game, tile, french, colonistType, pioneerRole);
        pioneer.setMovesLeft(3);

        // At peace: only by war; nothing takes it without asking.
        dutch.setStance(french, Stance.PEACE);
        french.setStance(dutch, Stance.PEACE);
        assertEquals(Player.NoClaimReason.PEACE, french.looseLandReason(tile));
        assertFalse(french.canClaimForSettlement(tile));
        assertFalse(french.getClaimableTiles(map.getTile(5, 10), 1).contains(tile));
        assertTrue("claim offered, with a war question", pioneer.canClaimLand());
        assertFalse("no fort on it at peace", Fort.canBuildAt(french, tile));
        assertTrue("pioneers may work it, the owner stays",
            french.canClaimForImprovement(tile));

        // Allied: never.
        dutch.setStance(french, Stance.ALLIANCE);
        french.setStance(dutch, Stance.ALLIANCE);
        assertEquals(Player.NoClaimReason.ALLY, french.looseLandReason(tile));
        assertFalse(pioneer.canClaimLand());
        assertFalse(french.canClaimToFoundSettlement(tile));

        // At war: free to take.
        dutch.setStance(french, Stance.WAR);
        french.setStance(dutch, Stance.WAR);
        assertEquals(Player.NoClaimReason.NONE, french.looseLandReason(tile));
        assertTrue(french.canClaimForSettlement(tile));
    }

    public void testNativesSeizeLooseLandWhenHostile() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final Map map = game.getMap();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        FreeColTestCase.IndianSettlementBuilder builder
            = new FreeColTestCase.IndianSettlementBuilder(game);
        IndianSettlement camp = builder.settlementTile(map.getTile(10, 8)).build();
        ServerPlayer natives = (ServerPlayer)camp.getOwner();
        Tile loose = null;
        for (Tile t : camp.getTile().getSurroundingTiles(1, camp.getRadius())) {
            if (loose == null) loose = t;
        }
        loose.changeOwnership(dutch, null);

        camp.setAlarm(dutch, new Tension(Tension.Level.CONTENT.getLimit()));
        natives.csSeizeLooseLand(camp, new ChangeSet());
        assertEquals("friendly: left alone", dutch, loose.getOwner());

        camp.setAlarm(dutch, new Tension(Tension.Level.ANGRY.getLimit()));
        natives.csSeizeLooseLand(camp, new ChangeSet());
        assertEquals("angry: taken", natives, loose.getOwner());
        assertEquals(camp, loose.getOwningSettlement());
    }

    public void testSplitTakesForts() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final InGameController igc = ServerTestHelper.getInGameController();
        ServerPlayer dutch = getServerPlayer(game, "model.nation.dutch");
        Colony a = getStandardColony(2, 3, 4);
        Colony b = getStandardColony(2, 14, 4);
        Fort keep = dutch.csBuildFort(game.getMap().getTile(5, 10), new Random(1), new ChangeSet());
        Fort give = dutch.csBuildFort(game.getMap().getTile(14, 10), new Random(2), new ChangeSet());
        Unit guard = new ServerUnit(game, give.getTile(), dutch, veteranType, soldierRole);
        net.sf.freecol.common.model.heraldry.NationalIdentity id = dutch.getNationalIdentity();
        ServerPlayer state = igc.splitColonialState(dutch,
            java.util.List.of(b), java.util.List.of(give), id,
            net.sf.freecol.common.model.heraldry.NationalIdentity.proposeSibling(dutch, id));
        assertEquals(state, b.getOwner());
        assertEquals("the fort goes along", state, give.getOwner());
        assertEquals(state, give.getTile().getOwner());
        assertTrue(state.getFortList().contains(give));
        assertFalse(dutch.getFortList().contains(give));
        assertEquals("and its garrison", state, guard.getOwner());
        assertEquals("the other fort stays", dutch, keep.getOwner());
        assertEquals(dutch, a.getOwner());
    }
}
