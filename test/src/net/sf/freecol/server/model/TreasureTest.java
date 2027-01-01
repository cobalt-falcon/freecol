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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.mission.CashInTreasureTrainMission;
import net.sf.freecol.server.ai.mission.TreasureFleetMission;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.util.test.FreeColTestCase;


/** Loading, splitting, merging and capturing treasure. */
public class TreasureTest extends FreeColTestCase {

    private static final UnitType caravelType
        = spec().getUnitType("model.unit.caravel");
    private static final UnitType galleonType
        = spec().getUnitType("model.unit.galleon");
    private static final UnitType privateerType
        = spec().getUnitType("model.unit.privateer");
    private static final UnitType treasureType
        = spec().getUnitType("model.unit.treasureTrain");

    private Game game;
    private Map map;
    private ServerPlayer dutch, french;


    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void start(boolean sea) {
        map = (sea) ? getTestMap(spec().getTileType("model.tile.ocean"), true)
            : getCoastTestMap(spec().getTileType("model.tile.plains"), true);
        game = ServerTestHelper.startServerGame(map);
        map = game.getMap();
        dutch = getServerPlayer(game, "model.nation.dutch");
        french = getServerPlayer(game, "model.nation.french");
        dutch.setStance(french, Stance.WAR);
        french.setStance(dutch, Stance.WAR);
    }

    private ServerUnit treasure(Location loc, ServerPlayer owner, int amount) {
        return ServerUnit.createTreasure(game, loc, owner, treasureType,
                                         amount);
    }

    private static int gold(Unit ship) {
        int ret = 0;
        for (Unit u : ship.getUnitList()) ret += u.getTreasureAmount();
        return ret;
    }

    public void testSplitAndMerge() {
        start(false);
        InGameController igc = ServerTestHelper.getInGameController();
        ServerUnit one = treasure(map.getTile(9, 4), dutch, 5300);
        ServerUnit other = treasure(map.getTile(9, 4), dutch, 700);
        treasure(map.getTile(8, 4), dutch, 900);
        assertFalse(one.canSplitTreasure(0));
        assertFalse(one.canSplitTreasure(5300));

        igc.splitTreasure(dutch, one, 2000);
        assertEquals(3300, one.getTreasureAmount());
        assertEquals(3, one.getTreasuresHere().size());

        // Merge everything on the tile, but nothing else
        other.setMovesLeft(0);
        igc.mergeTreasure(dutch, one);
        assertEquals(6000, one.getTreasureAmount());
        assertEquals(1, one.getTreasuresHere().size());
        assertEquals(0, one.getMovesLeft());
        assertTrue(other.isDisposed());
        assertEquals(1, map.getTile(8, 4).getUnitCount());

        // Aboard a ship both parts must fit
        ServerUnit ship = new ServerUnit(game, map.getTile(10, 4), dutch,
                                         caravelType);
        ServerUnit aboard = treasure(ship, dutch, 1500);
        assertTrue(aboard.canSplitTreasure(500));
        aboard.setTreasureAmount(2000);
        assertFalse(aboard.canSplitTreasure(500));
        assertTrue(aboard.canSplitTreasure(1000));
    }

    public void testLoadPart() {
        start(false);
        InGameController igc = ServerTestHelper.getInGameController();
        ServerUnit ship = new ServerUnit(game, map.getTile(10, 4), dutch,
                                         caravelType);
        ServerUnit unit = treasure(map.getTile(9, 4), dutch, 5300);
        assertFalse(ship.canAdd(unit));
        assertTrue(ship.canAddPart(unit));
        assertEquals(Unit.MoveType.EMBARK,
                     unit.getMoveType(map.getTile(10, 4)));

        igc.embarkUnit(dutch, unit, ship);
        assertEquals(ship, unit.getLocation());
        assertEquals(2000, unit.getTreasureAmount());
        assertEquals(0, ship.getSpaceLeft());
        assertEquals(1, map.getTile(9, 4).getUnitCount());
        Unit rest = map.getTile(9, 4).getFirstUnit();
        assertEquals(3300, rest.getTreasureAmount());
        assertFalse("Ship is full", ship.canAddPart(rest));
    }

    /**
     * Fight often with a galleon with 6000 gold aboard.
     *
     * @return The least and most lost, and the least and most captured.
     */
    private int[] fight(CombatEffectType effect, UnitType winnerType,
                        int already, boolean defenderWins) {
        final Random random = new Random(7);
        final int[] ret = { 99999, 0, 99999, 0 };
        for (int i = 0; i < 200; i++) {
            ServerUnit winner = new ServerUnit(game, map.getTile(5, 5), dutch,
                                               winnerType);
            if (already > 0) treasure(winner, dutch, already);
            ServerUnit ship = new ServerUnit(game, map.getTile(5, 6), french,
                                             galleonType);
            treasure(ship, french, 2000);
            treasure(ship, french, 3000);
            treasure(ship, french, 1000);
            List<CombatEffectType> crs = new ArrayList<>(Arrays.asList(
                (effect == CombatEffectType.EVADE_ATTACK)
                    ? CombatEffectType.NO_RESULT
                    : (defenderWins) ? CombatEffectType.LOSE
                    : CombatEffectType.WIN, effect));
            if (defenderWins) {
                french.csCombat(ship, winner, crs, random, new ChangeSet());
            } else {
                dutch.csCombat(winner, ship, crs, random, new ChangeSet());
            }
            final boolean sunk = effect == CombatEffectType.SINK_SHIP_ATTACK;
            assertEquals(sunk, ship.isDisposed());
            final int lost = 6000 - ((sunk) ? 0 : gold(ship));
            final int captured = gold(winner) - already;
            assertTrue(winner.getUnitCount() <= 1);
            assertTrue(winner.getSpaceLeft() >= 0);
            ret[0] = Math.min(ret[0], lost);
            ret[1] = Math.max(ret[1], lost);
            ret[2] = Math.min(ret[2], captured);
            ret[3] = Math.max(ret[3], captured);
            for (Unit u : new Unit[] { winner, ship }) {
                if (!u.isDisposed()) u.dispose();
            }
        }
        return ret;
    }

    private static void check(int[] found, int... expected) {
        assertEquals(Arrays.toString(expected), Arrays.toString(found));
    }

    private static void between(int low, int[] found, int from, int high) {
        assertTrue(Arrays.toString(found),
                   low <= found[from] && found[from + 1] <= high
                   && found[from] < found[from + 1]);
    }

    public void testCapture() {
        start(true);
        final CombatEffectType sink = CombatEffectType.SINK_SHIP_ATTACK,
            damage = CombatEffectType.DAMAGE_SHIP_ATTACK,
            evade = CombatEffectType.EVADE_ATTACK;

        // A privateer has room for 2000, whoever attacked
        check(fight(sink, privateerType, 0, false), 6000, 6000, 2000, 2000);
        check(fight(sink, privateerType, 0, true), 6000, 6000, 2000, 2000);
        // It tops up what it has
        check(fight(sink, privateerType, 1200, false), 6000, 6000, 800, 800);
        // No room, no loot
        check(fight(sink, privateerType, 2000, false), 6000, 6000, 0, 0);
        // Ships that do not loot
        check(fight(sink, caravelType, 0, true), 6000, 6000, 0, 0);

        // A large ship has room for all but the 10-25% that sinks
        final UnitType manOWar = spec().getUnitType("model.unit.manOWar");
        int[] r = fight(sink, manOWar, 0, false);
        between(4500, r, 2, 5400);

        // Damaged, 25-75% is lost and the ship keeps the rest
        r = fight(damage, manOWar, 0, false);
        between(1500, r, 0, 4500);
        between(1125, r, 2, 4050);

        // Evaded, 1-5% is lost
        r = fight(evade, privateerType, 0, false);
        check(new int[] { r[0], r[1] }, 60, 300);
        between(45, r, 2, 270);
        check(fight(evade, caravelType, 0, false), 0, 0, 0, 0);
    }

    /** The AI ships treasure itself only with a large ship, in parts. */
    public void testAITransport() {
        start(false);
        Colony port = getStandardColony(1, 9, 4);
        assertTrue(port.isConnectedPort());
        AIMain aiMain = ServerTestHelper.getServer().getAIMain();
        ServerUnit unit = treasure(port.getTile(), dutch, 14000);
        AIUnit aiUnit = aiMain.getAIUnit(unit);
        new ServerUnit(game, map.getTile(10, 4), dutch, caravelType);
        assertTrue(unit.canCashInTreasureTrain());
        assertEquals(port, CashInTreasureTrainMission
            .findMissionTarget(aiUnit, 20, true));

        ServerUnit ship = new ServerUnit(game, port.getTile(), dutch, galleonType);
        assertFalse(unit.canCashInTreasureTrain());
        assertEquals(dutch.getEurope(), CashInTreasureTrainMission
            .findMissionTarget(aiUnit, 20, true));
        game.setCurrentPlayer(dutch);
        new CashInTreasureTrainMission(aiMain, aiUnit, dutch.getEurope())
            .doMission(new LogBuilder(0));
        // It waits in one piece, the ship takes what fits
        assertEquals(14000, unit.getTreasureAmount());
        new TreasureFleetMission(aiMain, aiMain.getAIUnit(ship), port)
            .doMission(new LogBuilder(0));
        assertEquals(6000, gold(ship));
        assertEquals(8000, port.getTile().getUnits()
            .mapToInt(Unit::getTreasureAmount).sum());
    }
}
