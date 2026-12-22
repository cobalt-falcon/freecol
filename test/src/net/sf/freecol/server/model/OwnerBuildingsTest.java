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

import junit.framework.TestCase;

import net.sf.freecol.FreeCol;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.networking.ChangeSet;


/**
 * Buildings follow the owner of a colony: with the Pirates mod a pirate
 * harbour goes when another nation takes a pirate colony, and comes
 * with a pirate conqueror, who loses the custom house.
 */
public class OwnerBuildingsTest extends TestCase {

    private Specification spec;
    private ServerGame game;
    private Player pirate, dutch;


    @Override
    protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
        spec = FreeCol.loadSpecification(FreeColRules.getFreeColRulesFile("freecol"),
            null, "model.difficulty.medium");
        spec.loadMods(List.of(FreeColModFile.getFreeColModFile("pirates")));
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
        dutch = game.getPlayerByNationId("model.nation.dutch");
        pirate = null;
        for (Player p : game.getLiveEuropeanPlayerList()) {
            if (p.hasAbility("model.ability.pirateHarbour")) pirate = p;
        }
    }

    private BuildingType type(String id) {
        return spec.getBuildingType("model.building." + id);
    }

    private ServerColony colony(Player owner) {
        ServerColony c = new ServerColony(game, owner, "C" + owner.getId(),
            game.getMap().getTile(5, 5));
        owner.addSettlement(c);
        c.placeSettlement(true);
        return c;
    }

    public void testHarbourFollowsThePirates() {
        assertNotNull("The mod has a pirate player", pirate);
        assertNotNull(dutch);
        final BuildingType harbour = type("pirateHarbour");
        final BuildingType customHouse = type("customHouse");

        ServerColony c = colony(pirate);
        assertNotNull("Founded with its harbour", c.getBuilding(harbour));

        c.csChangeOwner(dutch, false, null, new ChangeSet());
        assertSame(dutch, c.getOwner());
        assertNull("Gone with the pirates", c.getBuilding(harbour));
        assertNotNull("The rest stays", c.getBuilding(type("townHall")));

        assertTrue(c.csDebugBuild(customHouse, new ChangeSet()));
        assertNotNull(c.getBuilding(customHouse));

        c.csChangeOwner(pirate, false, null, new ChangeSet());
        assertNotNull("Back with the pirates", c.getBuilding(harbour));
        assertNull("No custom house for pirates", c.getBuilding(customHouse));
    }

    /** The definition of the pirates: outlaws with their own ship. */
    public void testPirateNation() {
        assertTrue(pirate.isAlwaysAtWar());
        assertTrue(pirate.isAlwaysAllowedToTrade());
        assertFalse(dutch.isAlwaysAtWar());
        assertNotNull(pirate.getNation().getAIProfile());
        assertSame(net.sf.freecol.common.model.Stance.WAR,
            Player.boundStance(dutch, pirate));
        final net.sf.freecol.common.model.UnitType sloop
            = spec.getUnitType("model.unit.pirateSloop");
        assertTrue(sloop.isAvailableTo(pirate));
        assertFalse("A pirate ship for pirates", sloop.isAvailableTo(dutch));
    }

    public void testFoundingFathersDoNotCount() {
        ServerColony c = colony(dutch);
        assertTrue(c.csDebugBuild(type("weaverShop"), new ChangeSet()));
        assertTrue(c.csDebugBuild(type("textileMill"), new ChangeSet()));
        Player other = game.getPlayerByNationId("model.nation.french");
        c.csChangeOwner(other, false, null, new ChangeSet());
        assertSame("Factories stay without Adam Smith", type("textileMill"),
            c.getBuilding(type("textileMill")).getType());
    }
}
