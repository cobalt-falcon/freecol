package net.sf.freecol.server.model;

import java.util.Collections;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** What annoys a native settlement about a neighbour. */
public class NativeAngerTest extends FreeColTestCase {

    private Game game;
    private Map map;
    private ServerPlayer dutch;
    private ServerIndianSettlement camp;
    private ServerColony colony;


    private void setup() {
        this.game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.plains"), true));
        this.map = this.game.getMap();
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.camp = (ServerIndianSettlement)new FreeColTestCase
            .IndianSettlementBuilder(this.game)
            .settlementTile(this.map.getTile(9, 8)).build();
        Player.makeContact(this.camp.getOwner(), this.dutch);
        this.camp.setContacted(this.dutch);

        final Tile tile = this.map.getTile(7, 8);
        this.colony = new ServerColony(this.game, this.dutch, "A", tile);
        this.dutch.addSettlement(this.colony);
        this.colony.placeSettlement(true);
        for (int i = 0; i < 3; i++) {
            Unit u = unit("model.unit.freeColonist", "model.role.default", tile);
            u.setLocation(this.colony.getBuilding(spec()
                    .getBuildingType("model.building.carpenterHouse")));
        }
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Unit unit(String type, String role, Tile tile) {
        return new ServerUnit(this.game, tile, this.dutch,
            spec().getUnitType(type), spec().getRole(role));
    }

    /** How annoying this neighbour is. */
    private int turn() {
        return NativeRelations.getLoads(this.camp,
            Collections.singletonList(this.dutch)).get(this.dutch).total;
    }

    /** What a unit adds, at a place. */
    private int extra(String type, String role, Tile tile) {
        final int without = turn();
        Unit u = unit(type, role, tile);
        final int with = turn();
        u.dispose();
        assertEquals("back to normal", without, turn());
        return with - without;
    }

    /** People and land annoy as much when a unit stands there. */
    public void testUnitDoesNotHideSettlement() {
        setup();
        assertEquals(3, this.colony.getUnitCount());
        assertTrue(turn() > 0);
        final Tile inside = this.colony.getTile();
        assertEquals("wagon", 0,
            extra("model.unit.wagonTrain", "model.role.default", inside));
        assertEquals("colonist", 0,
            extra("model.unit.freeColonist", "model.role.default", inside));
        final Tile land = this.map.getTile(6, 8);
        assertSame(this.colony, land.getOwningSettlement());
        assertEquals("wagon on the land", 0,
            extra("model.unit.wagonTrain", "model.role.default", land));
    }

    /** Armed people count for what they are worth in a fight. */
    public void testArms() {
        setup();
        for (Tile t : new Tile[] { this.colony.getTile(), this.map.getTile(6, 8) }) {
            final int soldier = extra("model.unit.freeColonist",
                                      "model.role.soldier", t),
                dragoon = extra("model.unit.freeColonist", "model.role.dragoon", t),
                veteran = extra("model.unit.veteranSoldier",
                                "model.role.soldier", t),
                gun = extra("model.unit.artillery", "model.role.default", t);
            final String all = soldier + " " + dragoon + " " + veteran + " " + gun;
            assertTrue(all, soldier > 0);
            assertTrue(all, dragoon > soldier);
            assertTrue(all, veteran > soldier);
            assertTrue(all, gun > veteran);
            // They come to talk
            assertEquals("scout", 0,
                extra("model.unit.freeColonist", "model.role.scout", t));
        }
    }
}
