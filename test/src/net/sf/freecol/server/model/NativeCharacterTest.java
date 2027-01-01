package net.sf.freecol.server.model;

import java.net.InetAddress;
import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions.NationState;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.SetNationMessage;
import net.sf.freecol.common.networking.SetNativeCharacterMessage;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** The national characters of native nations: {@link NativeCharacter}. */
public class NativeCharacterTest extends FreeColTestCase {

    private static final String APACHE = "model.nation.apache",
        AZTEC = "model.nation.aztec", TUPI = "model.nation.tupi";

    @Override
    public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    public void testEveryNativeNationHasOne() {
        for (Nation n : spec().getIndianNations()) {
            assertTrue(n.getId(), n.hasNativeCharacter());
        }
        assertSame(NativeCharacter.CITY_BUILDER,
                   spec().getNation(AZTEC).getNativeCharacter());
        assertSame(NativeCharacter.WARRIOR,
                   spec().getNation(TUPI).getNativeCharacter());
        for (NativeCharacter c : NativeCharacter.values()) {
            assertSame(c, NativeCharacter.byKey(c.getKey()));
        }
        assertNull(NativeCharacter.byKey("nobody"));
    }

    public void testWhenPeopleLeave() {
        for (NativeCharacter c : NativeCharacter.values()) {
            assertEquals(0, c.getLeavePercent(3));
            assertTrue(c.getKey(), c.getLeavePercent(20) > 0);
            assertTrue(c.getLeavePercent(1000) <= 100);
        }
        assertEquals(0, NativeCharacter.CITY_BUILDER.getLeavePercent(8));
        assertTrue(NativeCharacter.EXPANSIONIST.getLeavePercent(7)
            > NativeCharacter.FUR_TRADER.getLeavePercent(7));
    }

    private IndianSettlement city(Game game, String nation, int people) {
        IndianSettlement is = new FreeColTestCase.IndianSettlementBuilder(game)
            .player(getServerPlayer(game, nation))
            .settlementTile(game.getMap().getTile(5, 8))
            .initialBravesInCamp(people).build();
        for (Unit u : is.getUnitList()) u.setHomeIndianSettlement(is);
        is.setSettlementSize(IndianSettlement.LARGE);
        for (Tile t : is.getTile().getSurroundingTiles(1, 2)) {
            t.changeOwnership(is.getOwner(), is);
        }
        return is;
    }

    public void testFarTilesGiveHalf() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final IndianSettlement is = city(game, TUPI, 4);
        final GoodsType grain = spec().getGoodsType("model.goods.grain");
        int near = 0, far = 0;
        for (Tile t : is.getTile().getSurroundingTiles(1, 2)) {
            final int n = NativeWork.getYield(is, t, grain);
            if (t.getDistanceTo(is.getTile()) == 1) near = n; else far = n;
        }
        assertTrue(near > 1);
        assertEquals(near / 2, far);
    }

    /** A city has no limit: with food there is always another birth. */
    public void testNoLimit() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final IndianSettlement is = city(game, AZTEC, 25);
        is.addGoods(spec().getPrimaryFoodType(), 400);
        ((ServerIndianSettlement)is).csNewTurn(new Random(1),
            new LogBuilder(64), new ChangeSet());
        assertEquals(26, is.getOwnedUnitList().size());
    }

    public void testNomadsMoveWhenHuntedOutAndTakeTheirGoods() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final ServerPlayer apache = getServerPlayer(game, APACHE);
        IndianSettlement is = city(game, APACHE, 4);
        is.setSettlementSize(IndianSettlement.SMALL);
        final Random now = new Random(1) {
                @Override public int nextInt(int n) { return 0; }
            };
        final GoodsType muskets = spec().getGoodsType("model.goods.muskets"),
            furs = spec().getGoodsType("model.goods.furs");
        is.addGoods(muskets, 50);
        is.addGoods(furs, 150);
        NativeLife.csTurn(apache, now, new ChangeSet());
        assertFalse("Not yet", is.isDisposed());
        assertEquals(4, is.getHunted());
        is.setHunted(NativeLife.HUNTED_OUT);
        NativeLife.csTurn(apache, now, new ChangeSet());
        assertTrue("Gone", is.isDisposed());
        for (int turn = 0; turn < 15; turn++) {
            for (Unit u : apache.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
            NativeLife.csMoveMigrants(apache, new Random(turn), new ChangeSet());
        }
        assertEquals(1, apache.getIndianSettlementList().size());
        is = apache.getIndianSettlementList().get(0);
        assertEquals(4, is.getUnitCount());
        assertEquals(50, is.getGoodsCount(muskets));
        assertEquals(150, is.getGoodsCount(furs));
        assertEquals(0, is.getHunted());
    }

    /** Raiders take what is refused, but not from under armed eyes. */
    public void testTheft() {
        final Game game = ServerTestHelper.startServerGame(getTestMap(true));
        final IndianSettlement is = city(game, TUPI, 4);
        final Colony colony = getStandardColony(2, 10, 4);
        final ServerPlayer dutch = (ServerPlayer)colony.getOwner();
        final GoodsType tools = spec().getGoodsType("model.goods.tools");
        final Unit thief = is.getUnitList().get(0);
        thief.setLocation(colony.getTile().getNeighbourOrNull(
                net.sf.freecol.common.model.Direction.N));
        colony.addGoods(tools, 60);
        final int had = colony.getGoodsCount(tools);
        final Nation tupi = spec().getNation(TUPI);
        final Unit guard = new ServerUnit(game, colony.getTile(), dutch,
            spec().getUnitType("model.unit.veteranSoldier"),
            spec().getRole("model.role.soldier"));
        refuse(dutch, is, thief, colony, tools);
        assertEquals("Guarded", had, colony.getGoodsCount(tools));
        ((ServerUnit)guard).dispose();
        try {
            tupi.setNativeCharacter(NativeCharacter.PEACEMAKER);
            refuse(dutch, is, thief, colony, tools);
            assertEquals("Not raiders", had, colony.getGoodsCount(tools));
        } finally {
            tupi.setNativeCharacter(NativeCharacter.WARRIOR);
        }
        refuse(dutch, is, thief, colony, tools);
        assertEquals("Stolen", had - 30, colony.getGoodsCount(tools));
        assertEquals(30, thief.getGoodsCount(tools));
    }

    private void refuse(ServerPlayer dutch, IndianSettlement is, Unit unit,
                        Colony colony, GoodsType type) {
        dutch.csCompleteNativeDemand((ServerPlayer)is.getOwner(), unit, colony,
            type, 30, net.sf.freecol.common.model.Constants.IndianDemandAction
                .INDIAN_DEMAND_REJECT, new ChangeSet());
    }

    /** In the lobby: another character, a native nation, and back again. */
    public void testLobbyAndHumanNatives() throws Exception {
        final Specification s = net.sf.freecol.common.io.FreeColRules
            .getFreeColRulesFile("freecol").getSpecification();
        s.applyDifficultyLevel("model.difficulty.medium");
        s.getMapGeneratorOptions().setInteger(MapGeneratorOptions.MAP_WIDTH, 40);
        s.getMapGeneratorOptions().setInteger(MapGeneratorOptions.MAP_HEIGHT, 60);
        final FreeColServer server = new FreeColServer(false, true, s,
            InetAddress.getLoopbackAddress(), 0, "characters");
        try {
            final ServerGame game = server.getGame();
            final Nation apache = s.getNation(APACHE), aztec = s.getNation(AZTEC),
                dutch = s.getNation("model.nation.dutch");
            for (int i = 0; i < 3; i++) {
                assertTrue(game.getVacantNation().getType().isEuropean());
            }
            final ServerPlayer host = new ServerPlayer(game, true, dutch);
            host.setName("Host");
            game.addPlayer(host);
            game.getNationOptions().setNationState(dutch, NationState.NOT_AVAILABLE);

            assertNull(new SetNativeCharacterMessage(aztec, NativeCharacter.NOMAD)
                .serverHandler(server, host));
            assertSame(NativeCharacter.NOMAD, aztec.getNativeCharacter());
            assertNotNull("Not for Europeans", new SetNativeCharacterMessage(dutch,
                    NativeCharacter.NOMAD).serverHandler(server, host));

            assertEquals(NationState.AVAILABLE,
                game.getNationOptions().getNationState(apache));
            server.getPreGameController().setNation(host, apache);
            assertTrue(host.isIndian());
            assertNull(host.getEurope());
            assertNull(host.getMonarch());
            server.getPreGameController().setNation(host, dutch);
            assertTrue(host.isColonial());
            assertNotNull(host.getEurope());
            assertNotNull(host.getMonarch());
            server.getPreGameController().setNation(host, apache);

            final java.lang.reflect.Method build
                = FreeColServer.class.getDeclaredMethod("buildGame");
            build.setAccessible(true);
            build.invoke(server);
            assertFalse(host.isAI());
            assertTrue(host.getSettlementCount() > 0);
            assertTrue(host.canSee(host.getIndianSettlementList().get(0).getTile()));
            assertEquals(1, game.getPlayersByNationId(APACHE).size());

            // The character survives saving
            final java.io.File file = java.io.File.createTempFile("character", ".fsg");
            try {
                server.saveGame(file, null, null);
                final FreeColServer again = new FreeColServer(
                    new net.sf.freecol.common.io.FreeColSavegameFile(file),
                    (Specification)null, InetAddress.getLoopbackAddress(), 0, "again");
                try {
                    assertSame(NativeCharacter.NOMAD, again.getGame()
                        .getSpecification().getNation(AZTEC).getNativeCharacter());
                    final Player p = again.getGame().getPlayerByNationId(APACHE);
                    assertFalse(p.isAI());
                    assertTrue(p.isIndian());
                } finally {
                    again.shutdown();
                }
            } finally {
                file.delete();
            }

            final Random random = new Random(3);
            for (int turn = 0; turn < 10; turn++) {
                host.csStartTurn(random, new ChangeSet());
                host.csEndTurn(new ChangeSet());
                game.csNextTurn(new ChangeSet());
                game.csNewTurn(random, new LogBuilder(0), new ChangeSet());
            }
            assertFalse(host.isDead());
        } finally {
            server.shutdown();
        }
    }
}
