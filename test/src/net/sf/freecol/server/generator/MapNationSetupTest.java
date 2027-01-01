package net.sf.freecol.server.generator;

import java.io.File;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.InetAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import junit.framework.TestCase;
import net.sf.freecol.FreeCol;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.NationOptions.NationState;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.networking.UpdateMapGeneratorOptionsMessage;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerIndianSettlement;
import net.sf.freecol.server.model.ServerPlayer;

public class MapNationSetupTest extends TestCase {

    private static final String DUTCH = "model.nation.dutch";
    private static final String ENGLISH = "model.nation.english";
    private static final String FRENCH = "model.nation.french";
    private static final String SPANISH = "model.nation.spanish";
    private static final String APACHE = "model.nation.apache";
    private static final String ARAWAK = "model.nation.arawak";
    private static final String AZTEC = "model.nation.aztec";
    private final List<File> fixtures = new ArrayList<>();

    @Override
    protected void setUp() {
        FreeColDirectories.setDataDirectory("data");
        Messages.loadMessageBundle(Locale.ENGLISH);
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
    }

    @Override
    protected void tearDown() throws Exception {
        for (File file : fixtures) Files.deleteIfExists(file.toPath());
    }

    private Specification specification(File map, FreeColModFile... mods) throws Exception {
        Specification spec = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        spec.loadMods(List.of(mods));
        spec.applyDifficultyLevel("model.difficulty.medium");
        spec.setFile(MapGeneratorOptions.IMPORT_FILE, map);
        spec.setBoolean(MapGeneratorOptions.IMPORT_SETTLEMENTS, true);
        spec.setBoolean(MapGeneratorOptions.IMPORT_START_POSITIONS, true);
        spec.setBoolean(MapGeneratorOptions.IMPORT_BONUSES, true);
        spec.setBoolean(GameOptions.MAP_DEFINED_STARTING_POSITIONS, true);
        spec.setInteger(GameOptions.STARTING_POSITIONS, GameOptions.STARTING_POSITIONS_RANDOM);
        return spec;
    }

    private FreeColServer server(Specification spec) throws Exception {
        var server = new FreeColServer(false, true, spec, InetAddress.getLoopbackAddress(), 0, "map-nation-test");
        server.getServerRandom().setSeed(1492L);
        return server;
    }

    private File fixture(String first, String second, boolean invalidSecond, String... nativeNations) throws Exception {
        File file = Files.createTempFile("map-nations-", ".fsm").toFile();
        fixtures.add(file);
        var editor = server(specification(null));
        try {
            var game = editor.getGame();
            var spec = game.getSpecification();
            Map map = new Map(game, 20, 32);
            map.populateTiles((x, y) -> new Tile(game,
                spec.getTileType((x >= 5 && x <= 14) ? "model.tile.plains" : "model.tile.highSeas"), x, y));
            game.changeMap(map);
            game.generateDefaultAreas();
            if (first != null) game.getNationStartingArea(spec.getNation(first)).addTile(map.getTile(3, 5));
            if (second != null) game.getNationStartingArea(spec.getNation(second))
                .addTile(map.getTile(invalidSecond ? 8 : 16, 23));

            // Editor placeholders must not imply participation.
            game.addPlayer(new ServerPlayer(game, false, spec.getNation(FRENCH)));
            game.addPlayer(new ServerPlayer(game, false, spec.getNation(AZTEC)));
            for (int i = 0; i < nativeNations.length; i++) {
                var nativeOwner = new ServerPlayer(game, false, spec.getNation(nativeNations[i]));
                game.addPlayer(nativeOwner);
                Tile centre = map.getTile(9, 14 + i * 6);
                var settlement = new ServerIndianSettlement(game, nativeOwner, "Fixture village " + i,
                    centre, true, spec.getUnitType("model.unit.expertFarmer"), null);
                settlement.placeSettlement(false);
                nativeOwner.addSettlement(settlement);
                Tile territory = map.getTile(9, 15 + i * 6);
                territory.changeOwnership(nativeOwner, settlement);
                territory.addResource(new net.sf.freecol.common.model.Resource(game, territory,
                    spec.getResourceType("model.resource.grain"), 50));
                new net.sf.freecol.server.model.ServerUnit(game, centre, nativeOwner,
                    spec.getUnitType("model.unit.brave")).setHomeIndianSettlement(settlement);
            }
            editor.saveMapEditorGame(file, null);
            return file;
        } finally {
            editor.shutdown();
        }
    }

    private void state(FreeColServer srv, String id, NationState expected) {
        var game = srv.getGame();
        assertEquals(id, expected, game.getNationOptions().getNationState(game.getSpecification().getNation(id)));
    }

    private void enable(FreeColServer srv, String id, boolean enabled) {
        var game = srv.getGame();
        game.getNationOptions().setNationState(game.getSpecification().getNation(id),
            enabled ? NationState.AVAILABLE : NationState.NOT_AVAILABLE);
    }

    private Tile entry(FreeColServer srv, String id) {
        var player = srv.getGame().getPlayerByNationId(id);
        assertNotNull(id, player);
        Tile tile = player.getEntryTile();
        assertNotNull(id, tile);
        assertFalse(tile.isLand());
        assertTrue(tile.isHighSeasConnected());
        return tile;
    }

    private void at(FreeColServer srv, String id, int x, int y) {
        assertSame(srv.getGame().getMap().getTile(x, y), entry(srv, id));
    }

    public void testAllMapStartsAndAdditionalNations() throws Exception {
        File file = fixture(DUTCH, ENGLISH, false, APACHE);
        for (List<String> added : List.of(List.<String>of(), List.of(FRENCH), List.of(FRENCH, SPANISH))) {
            var srv = server(specification(file));
            try {
                state(srv, DUTCH, NationState.AVAILABLE);
                state(srv, ENGLISH, NationState.AVAILABLE);
                state(srv, FRENCH, NationState.NOT_AVAILABLE);
                state(srv, APACHE, NationState.AVAILABLE);
                state(srv, AZTEC, null);
                for (String id : added) enable(srv, id, true);
                srv.startGame();
                at(srv, DUTCH, 3, 5);
                at(srv, ENGLISH, 16, 23);
                Set<Tile> used = new HashSet<>(List.of(entry(srv, DUTCH), entry(srv, ENGLISH)));
                for (String id : added) assertTrue(used.add(entry(srv, id)));
                assertNotNull(srv.getGame().getMap().getTile(9, 14).getIndianSettlement());
                assertNull(srv.getGame().getPlayerByNationId(AZTEC));
            } finally { srv.shutdown(); }
        }
    }

    public void testInvalidStartAndDisabledNation() throws Exception {
        File file = fixture(DUTCH, ENGLISH, true, APACHE);
        for (boolean disableEnglish : List.of(false, true)) {
            var srv = server(specification(file));
            try {
                if (disableEnglish) enable(srv, ENGLISH, false);
                srv.startGame();
                at(srv, DUTCH, 3, 5);
                if (disableEnglish) {
                    assertNull(srv.getGame().getPlayerByNationId(ENGLISH));
                } else {
                    assertNotSame(entry(srv, DUTCH), entry(srv, ENGLISH));
                }
            } finally { srv.shutdown(); }
        }
    }

    public void testDisabledNativeIsNeverReintroduced() throws Exception {
        var srv = server(specification(fixture(DUTCH, ENGLISH, false, APACHE)));
        try {
            enable(srv, APACHE, false);
            srv.startGame();
            var game = srv.getGame();
            assertTrue(game.getLiveNativePlayerList().isEmpty());
            assertNull(game.getPlayerByNationId(APACHE));
            Tile centre = game.getMap().getTile(9, 14);
            Tile territory = game.getMap().getTile(9, 15);
            assertNull(centre.getSettlement());
            assertNull(centre.getOwner());
            assertNull(territory.getOwningSettlement());
            assertNull(territory.getOwner());
            assertEquals(0, centre.getUnitCount());
            assertEquals("model.tile.plains", centre.getType().getId());
        } finally { srv.shutdown(); }
    }

    public void testDisableOneNativeWhileKeepingAnother() throws Exception {
        File file = fixture(DUTCH, ENGLISH, false, APACHE, ARAWAK);
        assertEquals("freecol", new FreeColSavegameFile(file).readMapSetup().rules);
        File saved = Files.createTempFile("map-nations-", ".fsg").toFile();
        fixtures.add(saved);
        var srv = server(specification(file));
        try {
            enable(srv, APACHE, false);
            srv.startGame();
            var game = srv.getGame();
            assertEquals(1, game.getLiveNativePlayerList().size());
            assertEquals(ARAWAK, game.getLiveNativePlayerList().get(0).getNationId());
            assertEquals(ARAWAK, game.getMap().getTile(9, 20).getIndianSettlement().getOwner().getNationId());
            assertNull(game.getPlayerByNationId(APACHE));
            Tile territory = game.getMap().getTile(9, 15);
            assertNull(territory.getOwner());
            assertNull(territory.getOwningSettlement());
            assertEquals(50, territory.getResource().getQuantity());
            srv.saveGame(saved, null, null);
        } finally { srv.shutdown(); }
        var resumed = new FreeColServer(new FreeColSavegameFile(saved), null,
            InetAddress.getLoopbackAddress(), 0, "map-nation-reload-test");
        try {
            at(resumed, DUTCH, 3, 5);
            assertNull(resumed.getGame().getPlayerByNationId(APACHE));
            assertEquals(ARAWAK, resumed.getGame().getMap().getTile(9, 20)
                .getIndianSettlement().getOwner().getNationId());
        } finally { resumed.shutdown(); }
    }

    public void testImportOptionsCanDisableStartsAndAllowNativeGeneration() throws Exception {
        var spec = specification(fixture(DUTCH, ENGLISH, false, APACHE));
        spec.setBoolean(MapGeneratorOptions.IMPORT_START_POSITIONS, false);
        spec.setBoolean(MapGeneratorOptions.IMPORT_SETTLEMENTS, false);
        var srv = server(spec);
        try {
            state(srv, AZTEC, NationState.AVAILABLE);
            srv.startGame();
            assertTrue(srv.getGame().getNationStartingArea(spec.getNation(DUTCH)).getTiles().isEmpty());
            assertFalse(srv.getGame().getLiveNativePlayerList().isEmpty());
            assertFalse(srv.getGame().getMap().getTileList(t -> t.getIndianSettlement() != null).isEmpty());
        } finally { srv.shutdown(); }
    }

    public void testMapChangeAndOrdinaryDefaults() throws Exception {
        File first = fixture(DUTCH, ENGLISH, false, APACHE);
        File second = fixture(FRENCH, SPANISH, false, ARAWAK);
        File withoutStarts = fixture(null, null, false, ARAWAK);
        var srv = server(specification(first));
        try {
            var spec = srv.getGame().getSpecification();
            enable(srv, FRENCH, true);
            enable(srv, APACHE, false);
            assertFalse(srv.updateMapNationOptions(spec.getMapGeneratorOptions()));
            state(srv, FRENCH, NationState.AVAILABLE);
            state(srv, APACHE, NationState.NOT_AVAILABLE);
            spec.setFile(MapGeneratorOptions.IMPORT_FILE, second);
            assertTrue(srv.updateMapNationOptions(spec.getMapGeneratorOptions()));
            state(srv, DUTCH, NationState.NOT_AVAILABLE);
            state(srv, SPANISH, NationState.AVAILABLE);
            state(srv, ARAWAK, NationState.AVAILABLE);
            state(srv, APACHE, null);
            var normal = new NationOptions(spec);
            for (File map : new File[]{withoutStarts, null}) {
                spec.setFile(MapGeneratorOptions.IMPORT_FILE, map);
                assertTrue(srv.updateMapNationOptions(spec.getMapGeneratorOptions()));
                for (var n : spec.getEuropeanNations()) state(srv, n.getId(), normal.getNationState(n));
            }
            state(srv, APACHE, NationState.AVAILABLE);
        } finally { srv.shutdown(); }
    }

    public void testUpdatedLobbyRosterSurvivesNetworkSerialization() throws Exception {
        var srv = server(specification(fixture(DUTCH, null, false, APACHE)));
        try {
            var game = srv.getGame();
            var output = new StringWriter();
            try (var writer = new FreeColXMLWriter(output)) {
                new UpdateMapGeneratorOptionsMessage(game.getMapGeneratorOptions(),
                    game.getNationOptions()).toXML(writer);
            }
            try (var reader = new FreeColXMLReader(new StringReader(output.toString()))) {
                reader.nextTag();
                var message = new UpdateMapGeneratorOptionsMessage(game, reader) {
                    NationOptions readRoster() {
                        return getChild(1, NationOptions.class);
                    }
                };
                var roster = message.readRoster();
                var spec = game.getSpecification();
                assertEquals(NationState.AVAILABLE, roster.getNationState(spec.getNation(DUTCH)));
                assertEquals(NationState.NOT_AVAILABLE, roster.getNationState(spec.getNation(ENGLISH)));
                assertEquals(NationState.AVAILABLE, roster.getNationState(spec.getNation(APACHE)));
                assertNull(roster.getNationState(spec.getNation(AZTEC)));
            }
        } finally {
            srv.shutdown();
        }
    }

    public void testNorthAmericaRosterAndStartingTiles() throws Exception {
        var mod = FreeColModFile.getFreeColModFile("north-america");
        var file = new File(mod.getPath(), "maps/NorthAmerica-120x200-v3.fsm");
        var setup = new FreeColSavegameFile(file).readMapSetup();
        assertTrue(setup.europeanStarts.contains(DUTCH));
        assertEquals(10, setup.nativeNations.size());
        assertTrue(setup.nativeNations.contains("model.nation.cree"));
        var spec = specification(file, mod);
        int usualCount = FreeCol.getEuropeanCount();
        FreeCol.setEuropeanCount(2);
        try {
            var srv = server(spec);
            try {
                var game = srv.getGame();
                var starters = spec.getEuropeanNations().stream()
                    .filter(n -> n.isSelectable() && setup.europeanStarts.contains(n.getId()))
                    .collect(java.util.stream.Collectors.toList());
                assertEquals(8, starters.size());
                for (var nation : starters) state(srv, nation.getId(), NationState.AVAILABLE);
                srv.startGame();
                assertEquals(8L, game.getLiveEuropeanPlayers().filter(p -> !p.isREF()).count());
                for (var nation : starters) {
                    assertTrue(nation.getId(), game.getNationStartingArea(nation)
                        .containsTile(entry(srv, nation.getId())));
                }
                assertEquals(10L, game.getLiveNativePlayers().count());
            } finally {
                srv.shutdown();
            }
        } finally {
            FreeCol.setEuropeanCount(usualCount);
        }
    }

    /** Everybody knows the way home, also where the map lets ships start close to the coast. */
    public void testWayHomeIsKnown() throws Exception {
        var file = new File("data/mods/africa/maps/Africa_150x200.fsm");
        var srv = server(specification(file, FreeColModFile.getFreeColModFile("africa"),
            FreeColModFile.getFreeColModFile("new-nations")));
        try {
            srv.startGame();
            int away = 0;
            for (var p : srv.getGame().getLiveEuropeanPlayerList()) {
                if (p.isREF()) continue;
                final Tile start = p.getEntryTile();
                if (start.isLand()) continue;
                if (!start.isDirectlyHighSeasConnected()) away++;
                final List<Tile> way = EuropeanStartingPositionsGenerator
                    .findWayHome(srv.getGame().getMap(), start);
                assertTrue(way.contains(start));
                assertTrue(p.getNationId(), way.stream().anyMatch(Tile::isDirectlyHighSeasConnected));
                for (Tile t : way) {
                    assertFalse(t.isLand());
                    for (Tile n : t.getSurroundingTiles(0, 1)) assertTrue(n.isExploredBy(p));
                }
                for (Tile t : way) assertTrue("a gap in the strip", way.size() == 1
                    || way.stream().anyMatch(n -> n != t && n.isAdjacent(t)));
                final var ship = p.getUnits().filter(u -> u.isNaval() && u.hasTile()).findFirst().orElse(null);
                assertNotNull(p.getNationId(), ship);
                assertNotNull(p.getNationId(), ship.findPath(p.getEurope()));
            }
            assertTrue("this map has starts near the coast", away > 0);
        } finally {
            srv.shutdown();
        }
    }

    /** Settlements in Africa have ivory, salt and spices to sell, at a fair price; they dig no gold. */
    public void testNativesSellAfricanGoods() throws Exception {
        var srv = server(specification(new File("data/mods/africa/maps/Africa_150x200.fsm"),
            FreeColModFile.getFreeColModFile("africa"), FreeColModFile.getFreeColModFile("new-nations")));
        try {
            srv.startGame();
            final var spec = srv.getGame().getSpecification();
            final int[] opening = { 10, 3, 7 };
            int i = 0;
            for (String id : List.of("ivory", "salt", "spices")) {
                final var type = spec.getGoodsType("model.goods." + id);
                int makers = 0;
                for (var p : srv.getGame().getLiveNativePlayerList()) {
                    for (var is : p.getIndianSettlementList()) {
                        final int made = is.getTotalProductionOf(type);
                        if (made <= 0) continue;
                        makers++;
                        assertTrue(id, is.getGoodsCount(type) > 0);
                        assertTrue(id, is.getMaximumProduction(type) > 0);
                        is.addGoods(type, 100);
                        assertTrue(id, is.getSellGoods(null).stream().anyMatch(g -> g.getType() == type));
                        final int ask = net.sf.freecol.common.model.NativeCharacter.of(p).getAskPercent(type);
                        assertTrue(id, 2 * is.getPriceToSell(type, 50) + 2 >= 50 * opening[i] * ask / 100);
                        is.removeGoods(type, 100);
                    }
                }
                assertTrue(id + " " + makers, makers >= 5);
                i++;
            }
        } finally {
            srv.shutdown();
        }
    }

    /** Where land closes the straight line, the way goes round it. */
    public void testWayHomeRoundLand() throws Exception {
        var spec = specification(null);
        var srv = server(spec);
        try {
            srv.startGame();
            final Map map = srv.getGame().getMap();
            final var ocean = spec.getTileType("model.tile.ocean");
            final var land = spec.getTileType("model.tile.plains");
            map.forEachTile(t -> { t.setType(ocean); t.setMoveToEurope(t.getX() == 0); });
            final Tile sea = map.getTile(6, 40);
            for (int y = 34; y <= 46; y++) map.getTile(3, y).setType(land); // A wall
            for (int y = 0; y < map.getHeight(); y++) if (y < 34 || y > 47) map.getTile(3, y).setType(land);
            map.resetHighSeasCount();
            final List<Tile> way = EuropeanStartingPositionsGenerator.findWayHome(map, sea);
            assertTrue(way.contains(sea));
            assertTrue(way.stream().noneMatch(Tile::isLand));
            assertTrue(way.stream().anyMatch(Tile::isDirectlyHighSeasConnected));
            assertTrue(way.stream().anyMatch(t -> t.getX() == 3 && t.getY() == 47));
        } finally {
            srv.shutdown();
        }
    }
}
