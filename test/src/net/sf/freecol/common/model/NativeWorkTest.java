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

package net.sf.freecol.common.model;

import java.util.HashSet;
import java.util.Set;

import net.sf.freecol.util.test.FreeColTestCase;


/** Who works where in a native settlement: {@link NativeWork}. */
public class NativeWorkTest extends FreeColTestCase {

    private IndianSettlement camp(Game game, Tile tile, int braves) {
        return new FreeColTestCase.IndianSettlementBuilder(game)
            .settlementTile(tile).initialBravesInCamp(braves).build();
    }

    public void testOneTileEachAndFoodFirst() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.plains"));
        game.changeMap(map);
        IndianSettlement camp = camp(game, map.getTile(6, 8), 5);

        NativeWork work = new NativeWork(camp);
        assertEquals("Everyone has a job", 5, work.getJobs().size());
        Set<Tile> used = new HashSet<>();
        int food = 0, goods = 0;
        for (NativeWork.Job j : work.getJobs()) {
            assertNotNull("There is work for all", j.getTile());
            assertTrue("One tile each", used.add(j.getTile()));
            assertTrue("Within reach", camp.getTile()
                .getDistanceTo(j.getTile()) <= camp.getRadius());
            assertSame("On their own land", camp,
                j.getTile().getOwningSettlement());
            assertSame(j, work.getJob(j.getTile()));
            if (!j.getGoods().getType().isFoodType()) {
                goods++;
            } else {
                food++;
            }
            assertFalse("No refined goods", j.getGoods().getType().isRefined());
        }
        assertTrue("More food than they eat", work.getFoodSurplus() > 0);
        assertTrue("And something to trade", goods > 0);
        assertTrue("Food comes first", food > goods);
    }

    public void testNoMining() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.mountains"));
        game.changeMap(map);
        for (Tile t : map.getTile(6, 8).getSurroundingTiles(1, 1)) {
            t.addResource(new Resource(game, t,
                    spec().getResourceType("model.resource.silver")));
        }
        for (NativeWork.Job j : new NativeWork(camp(game, map.getTile(6, 8), 5))
                 .getJobs()) {
            assertNull("They do not mine", j.getGoods());
        }
    }

    public void testHorses() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.plains"));
        game.changeMap(map);
        IndianSettlement camp = camp(game, map.getTile(6, 8), 5);
        assertEquals(0, new NativeWork(camp).getHorsesBred());
        camp.addGoods(spec().getGoodsType("model.goods.horses"), 2);
        assertEquals(IndianSettlement.MAX_HORSES_PER_TURN,
                     new NativeWork(camp).getHorsesBred());
    }

    public void testMoreFoodWithEnough() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.plains"));
        game.changeMap(map);
        IndianSettlement camp = camp(game, map.getTile(6, 8), 5);
        for (GoodsType gt : spec().getStorableGoodsTypeList()) {
            if (!gt.isFoodType() && !gt.isRefined()) {
                camp.addGoods(gt, camp.getGoodsCapacity() / 2);
            }
        }
        for (NativeWork.Job j : new NativeWork(camp).getJobs()) {
            assertNotNull("There is work for all", j.getTile());
            assertTrue("Only food is still needed",
                j.getGoods().getType().isFoodType());
        }
    }

    /** What the people make is the production. */
    public void testProductionIsWork() {
        Game game = getStandardGame();
        Map map = getTestMap(spec().getTileType("model.tile.plains"));
        game.changeMap(map);
        IndianSettlement camp = camp(game, map.getTile(6, 8), 5);
        final GoodsType cotton = spec().getGoodsType("model.goods.cotton");
        for (GoodsType gt : spec().getGoodsTypeList()) {
            assertEquals(gt.getId(), camp.getWork().getMade(gt),
                         camp.getTotalProductionOf(gt));
        }
        final int cloth = camp.getTotalProductionOf(cotton);
        assertTrue(cloth > 0);
        final int food = spec().getFoodGoodsTypeList().stream()
            .mapToInt(gt -> camp.getTotalProductionOf(gt)).sum();
        while (camp.getUnitCount() > 1) camp.getUnitList().get(0).dispose();
        assertTrue("Fewer people make less", spec().getFoodGoodsTypeList()
            .stream().mapToInt(gt -> camp.getTotalProductionOf(gt)).sum() < food);
    }

    /** Ivory, salt and spices are gathered by hand, gold is not mined. */
    public void testNativesWorkForAfricanGoods() throws Exception {
        net.sf.freecol.common.io.FreeColModFile.loadMods();
        for (String[] x : new String[][] { { "savannah", "ivory" },
                { "sandDesert", "salt" }, { "tropicalForest", "spices" } }) {
            final Specification s = net.sf.freecol.common.io.FreeColRules.getFreeColRulesFile("freecol").getSpecification();
            s.loadMods(java.util.List.of(net.sf.freecol.common.io.FreeColModFile.getFreeColModFile("africa")));
            s.applyDifficultyLevel("model.difficulty.medium");
            setGame(new net.sf.freecol.server.model.ServerGame(s));
            try {
                setGame(net.sf.freecol.server.ServerTestHelper.startServerGame(
                    getTestMap(s.getTileType("model.tile." + x[0]), true), s));
                final var map = getGame().getMap();
                final var camp = new FreeColTestCase.IndianSettlementBuilder(getGame())
                    .player(getGame().getLiveNativePlayerList().get(0)).settlementTile(map.getTile(6, 8))
                    .initialBravesInCamp(6).build();
                final var made = camp.getWork().getJobs().stream()
                    .filter(j -> j.getGoods() != null)
                    .map(j -> j.getGoods().getType().getSuffix())
                    .collect(java.util.stream.Collectors.toSet());
                assertTrue(x[0] + " " + made, made.contains(x[1]));
                assertFalse(made.toString(), made.contains("gold"));
            } finally {
                net.sf.freecol.server.ServerTestHelper.stopServerGame();
                setGame(null);
            }
        }
    }

    public void testFishing() {
        Game game = getStandardGame();
        Map map = getCoastTestMap(spec().getTileType("model.tile.plains"), true);
        game.changeMap(map);
        IndianSettlement one = camp(game, map.getTile(9, 6), 3);
        IndianSettlement two = camp(game, map.getTile(9, 10), 3);
        // Two tiles far, so that they reach the open sea.
        one.setSettlementSize(IndianSettlement.MEDIUM);
        assertTrue("There is open sea within reach", one.getTile()
            .getSurroundingTiles(1, one.getRadius()).stream()
            .anyMatch(t -> !t.isLand() && !t.isShore()));
        int fished = 0;
        for (Tile t : map.getTileList(t -> !t.isLand())) {
            final boolean a = NativeWork.canWork(one, t),
                b = NativeWork.canWork(two, t);
            assertFalse("Water is fished by one settlement", a && b);
            if (a || b) {
                fished++;
                assertTrue("Only along the shore", t.isShore());
            }
        }
        assertTrue("There is water to fish", fished > 0);
    }
}
