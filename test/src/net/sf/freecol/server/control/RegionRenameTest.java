/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.server.control;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.networking.RenameMessage;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerRegion;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * A region can be given another name by the European who lives nearest,
 * if that is near enough.
 */
public class RegionRenameTest extends FreeColTestCase {

    private Game game;
    private ServerPlayer dutch, french;
    private ServerRegion region;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        game = ServerTestHelper.startServerGame(new MapBuilder(getGame())
            .setBaseTileType(spec().getTileType("model.tile.plains"))
            .setDimensions(30, 60).build());
        dutch = getServerPlayer(game, "model.nation.dutch");
        french = getServerPlayer(game, "model.nation.french");
        region = new ServerRegion(game, Region.RegionType.RIVER);
        region.setName("Hudson");
        region.setDiscoveredIn(new Turn(1));
        game.getMap().addRegion(region);
        game.getMap().getTile(5, 5).setRegion(region);
        game.setCurrentPlayer(dutch);
        dutch.exploreMap(true);
        french.exploreMap(true);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(ServerPlayer player, int x, int y) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y))
            .colonyName("C" + x + "-" + y).initialColonists(1).build();
    }

    private void rename(ServerPlayer player, String name) {
        new RenameMessage(region, name)
            .serverHandler(ServerTestHelper.getServer(), player);
    }

    public void testNearest() {
        assertFalse("Nobody lives here", region.canBeRenamedBy(dutch));
        rename(dutch, "Noordrivier");
        assertEquals("Hudson", region.getName());

        colony(dutch, 5, 9);
        assertTrue(region.canBeRenamedBy(dutch));
        rename(dutch, "Noordrivier");
        assertEquals("Noordrivier", region.getName());
        rename(dutch, " ");
        assertEquals("Noordrivier", region.getName());

        // The French live nearer, and that decides it once it is known
        final Colony near = colony(french, 5, 7);
        assertTrue(region.canBeRenamedBy(french));
        assertEquals(near, near.getTile().getKnownSettlement(dutch));
        assertFalse(region.canBeRenamedBy(dutch));
        rename(dutch, "Mauritsrivier");
        assertEquals("Noordrivier", region.getName());
        rename(french, "Riviere");
        assertEquals("Riviere", region.getName());
    }

    public void testUnknownSettlement() {
        colony(dutch, 5, 9);
        final Colony near = colony(french, 5, 7);
        near.getTile().setCachedTile(dutch, null);
        assertNull(near.getTile().getKnownSettlement(dutch));
        assertTrue("A hidden settlement does not count",
            region.canBeRenamedBy(dutch));
    }

    public void testFixedNames() {
        colony(dutch, 5, 9);
        region.setDiscoveredIn(null);
        assertFalse("Not discovered yet", region.canBeRenamedBy(dutch));
        region.setDiscoveredIn(new Turn(1));
        assertTrue(region.canBeRenamedBy(dutch));
        for (Region r : game.getMap().getRegions()) {
            if (r.getKey() != null) assertFalse(r.canBeRenamedBy(dutch));
        }
    }

    /** A discoverer that dies before the region has a name. */
    public void testDeadDiscoverer() {
        final ServerRegion hills
            = new ServerRegion(game, Region.RegionType.MOUNTAIN);
        hills.setDiscoverable(true);
        game.getMap().addRegion(hills);
        final Tile tile = game.getMap().getTile(9, 9);
        tile.setRegion(hills);
        final var type = spec().getUnitType("model.unit.freeColonist");
        final var first = new net.sf.freecol.server.model.ServerUnit(game,
            tile, dutch, type);
        final var second = new net.sf.freecol.server.model.ServerUnit(game,
            tile, french, type);
        assertTrue(hills.checkDiscover(first));
        assertFalse("The first one has the claim", hills.checkDiscover(second));
        final var message = new net.sf.freecol.common.networking
            .NewRegionNameMessage(hills, tile, first, "Heuvels");
        first.dispose();
        // No answer, but no error either.
        message.aiHandler(ServerTestHelper.getServer(), ServerTestHelper
            .getServer().getAIMain().getAIPlayer(dutch));
        assertFalse(hills.hasName());
        assertFalse("The dead discover nothing", hills.checkDiscover(first));
        assertTrue("The claim passes on", hills.checkDiscover(second));
    }

    public void testDistance() {
        // The limit itself is too far
        final Colony c = colony(dutch, 5, 9);
        for (Tile t : game.getMap().getTileList(t -> t.getRegion() == region)) {
            t.setRegion(null);
        }
        for (int limit : new int[] { Region.RENAME_DISTANCE - 1, Region.RENAME_DISTANCE }) {
            Tile far = game.getMap().getTileList(t -> t.isExploredBy(dutch)
                && t.getDistanceTo(c.getTile()) == limit).stream().findFirst().orElse(null);
            assertNotNull("No tile at " + limit, far);
            far.setRegion(region);
            assertEquals(limit < Region.RENAME_DISTANCE, region.canBeRenamedBy(dutch));
            far.setRegion(null);
        }
    }
}
