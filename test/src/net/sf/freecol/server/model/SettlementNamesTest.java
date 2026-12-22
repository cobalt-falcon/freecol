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

package net.sf.freecol.server.model;

import java.util.List;
import java.util.Locale;
import java.util.Random;

import junit.framework.TestCase;

import net.sf.freecol.FreeCol;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;


/**
 * The nations a mod adds have their own settlement names, also on a
 * server that has only the game's specification, and older saves with
 * nameless settlements get those names when they are loaded.
 */
public class SettlementNamesTest extends TestCase {

    private ServerGame game;
    private Player akan;


    @Override
    protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        // Only the base messages, as on a server without a client.
        Messages.loadMessageBundle(Locale.US);
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
        Specification spec = FreeCol.loadSpecification(
            FreeColRules.getFreeColRulesFile("freecol"), null,
            "model.difficulty.medium");
        spec.loadMods(List.of(FreeColModFile.getFreeColModFile("africa")));
        game = new ServerGame(spec);
        NationOptions options = new NationOptions(spec);
        for (Nation n : spec.getEuropeanNations()) {
            options.setNationState(n, NationOptions.NationState.AVAILABLE);
        }
        game.setNationOptions(options);
        for (Nation n : spec.getNations()) {
            if (n.isUnknownEnemy() || n.getType() == null) continue;
            Player p = new ServerPlayer(game, false, n);
            p.setAI(!n.getType().isEuropean() || n.getType().isREF());
            if (p.isAI() || game.canAddNewPlayer()) game.addPlayer(p);
        }
        Map map = new Map(game, 12, 12);
        map.populateTiles((x, y) -> new Tile(game,
                spec.getTileType("model.tile.plains"), x, y));
        game.setMap(map);
        akan = game.getPlayerByNationId("model.nation.akan");
    }

    @Override
    protected void tearDown() throws Exception {
        Messages.loadMessageBundle(Locale.US);
        super.tearDown();
    }

    private IndianSettlement settlement(String name, int x, boolean capital) {
        IndianSettlement is = new ServerIndianSettlement(game, akan, name,
            game.getMap().getTile(x, 4), capital, null, null);
        akan.addSettlement(is);
        return is;
    }

    public void testModNationsHaveTheirNames() {
        assertNotNull("The mod has the Akan", akan);
        String capital = NameCache.getCapitalName(akan, new Random(1));
        assertEquals("First of the list in rules/nations/akan.properties",
            "Bono Manso", capital);
        String other = NameCache.getSettlementName(akan, new Random(1));
        assertFalse(other, NameCache.isFallbackSettlementName(akan, other));
    }

    public void testOlderSavesGetNames() {
        IndianSettlement capital = settlement(null, 2, true);
        IndianSettlement nameless = settlement("", 4, false);
        IndianSettlement fallback = settlement("Settlement-3", 6, false);
        IndianSettlement real = settlement("Kumasi", 8, false);
        assertEquals(3, game.repairSettlementNames(new Random(7)));
        assertEquals("Bono Manso", capital.getName());
        for (IndianSettlement is : List.of(nameless, fallback)) {
            assertFalse(is.getName(),
                NameCache.isFallbackSettlementName(akan, is.getName()));
            assertFalse("No name twice", is.getName().equals("Kumasi")
                || is.getName().equals("Bono Manso"));
        }
        assertFalse(nameless.getName().equals(fallback.getName()));
        assertEquals("Real names stay", "Kumasi", real.getName());
        assertEquals("Nothing left to name", 0,
            game.repairSettlementNames(new Random(7)));
    }
}
