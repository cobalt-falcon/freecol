/**
 *  Copyright (C) 2002-2024  The FreeCol Team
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

import java.io.File;
import java.util.List;
import java.util.Random;

import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.model.*;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.mission.PioneeringMission;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** Computer players link their colonies by road. */
public class RoadPlannerTest extends FreeColTestCase {

    private static final TileImprovementType road
        = spec().getTileImprovementType("model.improvement.road");

    private Game game;
    private ServerPlayer dutch, french;
    private EuropeanAIPlayer ai;


    private void start() {
        this.game = ServerTestHelper.startServerGame(
            getCoastTestMap(spec().getTileType("model.tile.plains"), true));
        find();
        this.game.getMap().forEachTile(t -> t.setExplored(this.dutch, true));
        // Ships that are bought must be able to arrive.
        for (Player p : this.game.getLiveEuropeanPlayerList()) {
            p.setEntryTile(this.game.getMap().getTileList(t -> !t.isLand()).get(0));
        }
        this.game.setCurrentPlayer(this.dutch);
    }

    private void find() {
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain().getAIPlayer(this.dutch);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(Player player, int x, int y) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(this.game.getMap().getTile(x, y)).colonyName("C" + x + "." + y)
            .initialColonists(3).build();
    }

    private IndianSettlement camp(int x, int y, Tension.Level level) {
        final IndianSettlement ret = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .settlementTile(this.game.getMap().getTile(x, y)).build();
        Player.makeContact(ret.getOwner(), this.dutch);
        ret.setContacted(this.dutch);
        ret.setAlarm(this.dutch, new Tension(level.getLimit()));
        return ret;
    }

    private void road(int x, int y) {
        final Tile tile = this.game.getMap().getTile(x, y);
        final TileImprovement ti = new TileImprovement(this.game, tile, road, null);
        ti.setTurnsToComplete(0);
        tile.add(ti);
    }

    private void stance(Player other, Stance stance) {
        this.dutch.setStance(other, stance);
        other.setStance(this.dutch, stance);
        this.game.getMap().getRoadNetwork().invalidate();
    }

    /** Think until there is a road to build, but not for ever. */
    private List<TileImprovementPlan> think() {
        this.game.setTurn(new Turn(5));
        if (!this.dutch.getUnits().anyMatch(this::isPioneer)) {
            pioneer(this.dutch.getColonyList().get(0));
        }
        for (int i = 0; i < 60 && this.ai.getRoads().save() == null; i++) update();
        return this.ai.getRoads().getPlans();
    }

    private void update() { this.ai.getRoads().update(); }

    private String goal() {
        final String s = this.ai.getRoads().save();
        return (s == null) ? null : s.split(",")[1];
    }


    public void testNearestOwnColonyFirst() {
        start();
        final Colony a = colony(this.dutch, 4, 4), b = colony(this.dutch, 7, 4);
        colony(this.dutch, 4, 12);
        camp(4, 6, Tension.Level.HAPPY); // Nearer, but ours come first
        final List<TileImprovementPlan> plans = think();
        assertEquals(a.getTile().getDistanceTo(b.getTile()) - 1, plans.size());
        assertTrue(goal().equals(a.getId()) || goal().equals(b.getId()));
        for (TileImprovementPlan p : plans) {
            assertSame(road, p.getType());
            assertFalse(p.getTarget().hasSettlement());
        }
        final String before = this.ai.getRoads().save();
        update();
        assertEquals("the same road and the same plans", before, this.ai.getRoads().save());
    }

    /** A road that is there already saves work. */
    public void testUsesOldRoad() {
        start();
        colony(this.dutch, 2, 4);
        colony(this.dutch, 8, 4);
        assertTrue("too far", think().isEmpty());
        for (int x = 3; x < 7; x++) road(x, 4);
        final List<TileImprovementPlan> plans = think();
        assertEquals(1, plans.size());
        assertSame(this.game.getMap().getTile(7, 4), plans.get(0).getTarget());
        road(7, 4);
        update();
        assertNull("done", this.ai.getRoads().save());
        assertTrue(this.ai.getRoads().getPlans().isEmpty());
        assertTrue("nothing more to do", think().isEmpty());
    }

    public void testOnlyGoodNeighbours() {
        start();
        colony(this.dutch, 4, 4);
        final IndianSettlement camp = camp(4, 8, Tension.Level.DISPLEASED);
        assertTrue("displeased", think().isEmpty());
        camp.setAlarm(this.dutch, new Tension(Tension.Level.CONTENT.getLimit()));
        assertFalse("content", think().isEmpty());
        assertEquals(camp.getId(), goal());
        camp.setAlarm(this.dutch, new Tension(Tension.Level.DISPLEASED.getLimit()));
        update();
        assertEquals("not given up for a trifle", camp.getId(), goal());
        stance(camp.getOwner(), Stance.WAR);
        this.game.setTurn(new Turn(6));
        update();
        assertNull("war", this.ai.getRoads().save());
        assertTrue(this.ai.getRoads().getPlans().isEmpty());
    }

    public void testOnlyAllies() {
        start();
        colony(this.dutch, 4, 4);
        final Colony f = colony(this.french, 4, 12);
        Player.makeContact(this.dutch, this.french);
        stance(this.french, Stance.PEACE);
        assertTrue("peace", think().isEmpty());
        stance(this.french, Stance.ALLIANCE);
        // Not on their land, but the last bit may be there
        for (Tile t : f.getTile().getSurroundingTiles(1, 1)) {
            if (t.isLand()) road(t.getX(), t.getY());
        }
        assertFalse("ally", think().isEmpty());
        assertEquals(f.getId(), goal());
    }

    /** No road without somebody on that land to build it. */
    public void testNeedsPioneer() {
        start();
        colony(this.dutch, 4, 4);
        colony(this.dutch, 7, 4);
        this.game.setTurn(new Turn(5));
        for (int i = 0; i < 60; i++) update();
        assertNull("nobody to build it", this.ai.getRoads().save());
        assertFalse(think().isEmpty());
        for (Unit u : this.dutch.getUnitSet()) {
            if (isPioneer(u)) u.setLocation(this.dutch.getEurope());
        }
        this.game.setTurn(new Turn(6));
        update();
        assertNotNull("he may come back", this.ai.getRoads().save());
        this.game.setTurn(new Turn(10));
        update();
        assertNull("gone overseas", this.ai.getRoads().save());
        assertTrue(this.ai.getRoads().getPlans().isEmpty());
    }

    private boolean isPioneer(Unit u) {
        return u.hasAbility(Ability.IMPROVE_TERRAIN);
    }

    /** The pioneers really build it, and there is only one road at a time. */
    public void testBuilds() throws Exception {
        start();
        final Colony a = colony(this.dutch, 4, 4), b = colony(this.dutch, 7, 4);
        this.game.setTurn(new Turn(5));
        think();
        assertNotNull(goal());
        pioneer(b);
        int turns = work(2);
        assertNotNull(goal());

        // Half way through, it all goes on after a save.
        final String before = this.ai.getRoads().save();
        final File file = File.createTempFile("roads", ".fsg");
        try {
            ServerTestHelper.getServer().saveGame(file, null, null);
            ServerTestHelper.stopServerGame();
            final FreeColServer server = ServerTestHelper.startServer(false, true);
            this.game = server.loadGame(new FreeColSavegameFile(file));
        } finally {
            file.delete();
        }
        find();
        this.game.setCurrentPlayer(this.dutch);
        assertEquals(before.split(",")[1], goal());
        update();
        for (AIUnit au : this.ai.getAIUnits()) {
            final PioneeringMission pm = au.getMission(PioneeringMission.class);
            if (pm == null || pm.getTileImprovementPlan() == null) continue;
            // A colony has plans of its own, for the same tile too
            if (!java.util.Arrays.asList(before.split(","))
                .contains(pm.getTileImprovementPlan().getId())) {
                System.out.println("at work for a colony: "
                    + pm.getTileImprovementPlan() + " of " + before);
                continue;
            }
            for (TileImprovementPlan p : this.ai.getRoads().getPlans()) {
                assertNotSame("not twice " + pm.getTileImprovementPlan() + " and " + p, pm.getTileImprovementPlan().getTarget(), p.getTarget());
            }
        }
        turns += work(60);
        System.out.println("road built in " + turns + " turns");
        assertTrue(this.dutch.getColonyList().get(0).isLinkedToColonyOf(this.dutch));
        assertNull(this.ai.getRoads().save());
    }

    private void pioneer(Colony c) {
        new ServerUnit(this.game, c.getTile(), this.dutch,
            spec().getUnitType("model.unit.hardyPioneer"), spec().getRole("model.role.pioneer"));
    }

    /** Play turns of the Dutch until the road is there. */
    private int work(int most) {
        final Random random = new Random(1);
        for (int i = 1; i <= most; i++) {
            this.ai.startWorking();
            this.dutch.csNewTurn(random, new LogBuilder(64), new ChangeSet());
            for (Unit u : this.dutch.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
            this.game.setTurn(this.game.getTurn().next());
            if (this.dutch.getColonyList().get(0).isLinkedToColonyOf(this.dutch)) {
                update();
                return i;
            }
        }
        return most;
    }
}
