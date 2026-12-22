/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

package net.sf.freecol.server.generator;

import java.util.List;
import java.util.Random;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * Native settlements in three sizes, by the nation's pattern, with a
 * territory of radius 1 (small) or 2 (medium, large).
 */
public class NativeSettlementSizesTest extends FreeColTestCase {

    public void testSizesFor() {
        String[] few = NativeSettlementSizes.sizesFor(4, Nation.FEWER_LARGER);
        assertEquals(IndianSettlement.LARGE, few[0]);
        assertEquals(IndianSettlement.MEDIUM, few[3]);
        String[] more = NativeSettlementSizes.sizesFor(7, Nation.MORE_SMALLER);
        assertEquals(IndianSettlement.MEDIUM, more[0]);
        assertEquals(IndianSettlement.MEDIUM, more[1]);
        assertEquals(IndianSettlement.SMALL, more[2]);
        assertEquals(1, IndianSettlement.radiusOf(IndianSettlement.SMALL));
        assertEquals(2, IndianSettlement.radiusOf(IndianSettlement.MEDIUM));
        assertEquals(2, IndianSettlement.radiusOf(IndianSettlement.LARGE));
    }

    public void testCapitalUsuallyFirst() {
        Random random = new Random(3);
        int first = 0;
        for (int i = 0; i < 1000; i++) {
            if (NativeSettlementSizes.capitalIndex(5, random) == 0) first++;
        }
        assertTrue("capital mostly the largest: " + first, first > 650 && first < 850);
        assertEquals(0, NativeSettlementSizes.capitalIndex(1, random));
    }

    public void testValuesScaleWithSize() {
        spec().setFile(MapGeneratorOptions.IMPORT_FILE, null);
        Game game = getStandardGame();
        game.setNationOptions(new NationOptions(spec()));
        new SimpleMapGenerator(new Random(4)).generateMap(game, null, false,
            new LogBuilder(-1));
        IndianSettlement is = null;
        for (Player p : game.getLiveNativePlayerList()) {
            for (IndianSettlement s : p.getIndianSettlementList()) {
                if (!s.isCapital() && is == null) is = s;
            }
        }
        assertNotNull(is);
        is.setSettlementSize(IndianSettlement.SMALL);
        double small = is.getSizeScale();
        int smallTrade = is.getTradeBonus(), smallConvert = is.getConvertThreshold();
        int smallGifts = (is.getGifts() == null) ? 0 : is.getGifts().getFactor();
        is.setSettlementSize(IndianSettlement.LARGE);
        assertEquals(2.5, is.getSizeScale() / small, 1e-9);
        assertTrue(is.getTradeBonus() >= smallTrade);
        assertTrue("larger converts sooner", is.getConvertThreshold() < smallConvert);
        if (is.getGifts() != null) assertTrue(is.getGifts().getFactor() > smallGifts);
        assertTrue(is.getMaximumPopulation() > IndianSettlement.maximumPopulationOf(IndianSettlement.SMALL));
        assertEquals("model.settlement.native.large.name", is.getSizeNameKey());
        assertEquals("model.settlement.native.small.plural",
            IndianSettlement.sizeNameKey(IndianSettlement.SMALL, true));
    }

    public void testGeneratedSettlements() {
        spec().setFile(MapGeneratorOptions.IMPORT_FILE, null);
        Game game = getStandardGame();
        game.setNationOptions(new NationOptions(spec()));
        new SimpleMapGenerator(new Random(4)).generateMap(game, null, false,
            new LogBuilder(-1));
        int checked = 0;
        for (Player p : game.getLiveNativePlayerList()) {
            List<IndianSettlement> list = p.getIndianSettlementList();
            if (list.isEmpty()) continue;
            int capitals = 0;
            for (IndianSettlement is : list) {
                assertTrue(is.hasSettlementSize());
                if (is.isCapital()) capitals++;
                if (Nation.FEWER_LARGER.equals(p.getNation().getSettlementPattern())) {
                    assertFalse(IndianSettlement.SMALL.equals(is.getSettlementSize()));
                } else {
                    assertFalse(IndianSettlement.LARGE.equals(is.getSettlementSize()));
                }
                for (Tile t : is.getOwnedTiles()) {
                    assertTrue(is.getName() + " owns land beyond its radius",
                        is.getTile().getDistanceTo(t) <= is.getRadius());
                }
                checked++;
            }
            assertEquals(p.getName() + " capitals", 1, capitals);
        }
        assertTrue("settlements generated", checked > 0);
    }
}
