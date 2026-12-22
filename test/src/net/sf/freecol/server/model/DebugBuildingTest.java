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

import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * The buildings the debug button of the colony panel offers, and
 * building them at once.
 */
public class DebugBuildingTest extends FreeColTestCase {

    private static final TileType plains = spec().getTileType("model.tile.plains");

    private static BuildingType type(String id) {
        return spec().getBuildingType("model.building." + id);
    }

    private ServerColony colony;

    private void start() {
        Game game = ServerTestHelper.startServerGame(getCoastTestMap(plains, true));
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        colony = (ServerColony)new FreeColTestUtils().getColonyBuilder()
            .player(dutch).colonyTile(game.getMap().getTile(5, 5))
            .colonyName("Debug").initialColonists(1).build();
    }

    private List<BuildingType> choices() {
        return DebugUtils.getDebugBuildingChoices(colony);
    }

    private void build(String id) {
        assertTrue(id, colony.csDebugBuild(type(id), new ChangeSet()));
        assertSame(id, type(id), colony.getBuilding(type(id)).getType());
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    public void testOneLevelAtATime() {
        start();
        assertTrue(choices().contains(type("stockade")));
        assertFalse(choices().contains(type("fort")));
        assertFalse(choices().contains(type("fortress")));
        build("stockade");
        assertFalse(choices().contains(type("stockade")));
        assertTrue(choices().contains(type("fort")));
        build("fort");
        assertTrue("Without the population it needs",
            choices().contains(type("fortress")));
        build("fortress");
        assertFalse(choices().contains(type("fortress")));
        assertNull("Nothing above it", type("fortress").getUpgradesTo());
    }

    public void testWithoutFoundingFathers() {
        start();
        assertFalse(colony.hasAbility(Ability.BUILD_FACTORY));
        assertFalse(choices().contains(type("textileMill")));
        build("weaverShop");
        assertTrue("Adam Smith not needed", choices().contains(type("textileMill")));
        assertTrue("Stuyvesant not needed", choices().contains(type("customHouse")));
        build("textileMill");
        assertTrue(colony.getUnitCount() > 0);
    }

    private static String roles(Player player, String unit) {
        StringBuilder sb = new StringBuilder();
        for (DebugUtils.RoleChoice rc : DebugUtils.getDebugRoleChoices(player,
                spec().getUnitType("model.unit." + unit))) {
            sb.append(rc).append(' ');
        }
        return sb.toString().trim();
    }

    public void testUnitRoles() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        assertEquals("Unarmed first, every amount of tools, missionary without a church",
            "default scout soldier dragoon pioneer pioneerx2 pioneerx3 pioneerx4 pioneerx5 missionary",
            roles(dutch, "freeColonist"));
        assertEquals(roles(dutch, "freeColonist"), roles(dutch, "veteranSoldier"));
        assertEquals(roles(dutch, "freeColonist"), roles(dutch, "colonialRegular"));
        assertEquals("Ships have no roles", "default", roles(dutch, "caravel"));
        assertEquals("default", roles(dutch, "artillery"));
        assertEquals("Converts are not equipped", "default", roles(dutch, "indianConvert"));
        Player inca = game.getPlayerByNationId("model.nation.inca");
        assertTrue("Natives arm their braves",
            roles(inca, "brave").contains("armedBrave"));
        assertFalse(roles(inca, "brave").contains("soldier"));
    }

    public void testOnlyWhereItCanStand() {
        start();
        assertEquals("Docks only with a port",
            colony.hasAbility(Ability.HAS_PORT),
            choices().contains(type("docks")));
        for (BuildingType bt : choices()) {
            assertTrue(bt.getId(), bt.needsGoodsToBuild());
        }
        assertFalse("Not twice", colony.csDebugBuild(type("fort"), new ChangeSet()));
    }
}
