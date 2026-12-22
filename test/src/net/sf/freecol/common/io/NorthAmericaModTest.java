package net.sf.freecol.common.io;

import java.io.File;
import java.nio.file.Files;
import java.net.InetAddress;
import java.util.List;
import java.util.Locale;
import junit.framework.TestCase;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.*;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.server.model.ServerGame;

/** The supplied scenario depends on the additive mod and the current native sizes. */
public class NorthAmericaModTest extends TestCase {
    private static final File MAP = new File("data/mods/north-america/maps/NorthAmerica-120x200-v3.fsm");
    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        Messages.loadMessageBundle(Locale.ENGLISH);
        FreeColRules.loadRules(); FreeColModFile.loadMods();
        Messages.loadActiveModMessageBundle(List.of(FreeColModFile.getFreeColModFile("north-america")), Locale.ENGLISH);
    }
    @Override protected void tearDown() { Messages.loadMessageBundle(Locale.ENGLISH); }
    private Specification spec(String rules) throws Exception {
        Specification s = FreeColRules.getFreeColRulesFile(rules).getSpecification();
        s.loadMods(List.of(FreeColModFile.getFreeColModFile("north-america")));
        s.applyDifficultyLevel("model.difficulty.medium");
        return s;
    }
    public void testOnlyFourNationsAddedToBothRules() throws Exception {
        for (String rules : List.of("classic", "freecol")) {
            Specification base = FreeColRules.getFreeColRulesFile(rules).getSpecification();
            Specification s = spec(rules);
            assertEquals(base.getIndianNations().size() + 4, s.getIndianNations().size());
            assertEquals(base.getGoodsTypeList().size(), s.getGoodsTypeList().size());
            assertEquals(base.getUnitTypeList().size(), s.getUnitTypeList().size());
            assertEquals(base.getTileTypeList().size(), s.getTileTypeList().size());
            for (Nation n : base.getNations()) assertNotNull(s.getNation(n.getId()));
            for (String id : List.of("cree", "algonquin", "haida", "maya")) {
                assertNull(base.getNation("model.nation." + id));
                Nation nation = s.getNation("model.nation." + id);
                assertNotNull(nation);
                assertFalse(nation.isSelectable());
            }
        }
    }
    public void testInstalledButInactiveModIsRejectedBeforeReadingPlayers() throws Exception {
        assertEquals("north-america@1.0.0", ModManifest.encode(new FreeColSavegameFile(MAP).getRequiredMods()));
        try {
            FreeColServer.readMap(MAP, FreeColRules.getFreeColRulesFile("classic").getSpecification());
            fail("Installed but inactive mod accepted");
        } catch (java.io.IOException expected) {
            assertTrue(expected.getMessage().contains("North America"));
            assertTrue(expected.getMessage().contains("Mods"));
        }
    }
    public void testAllMapSettlementsUseCurrentSizesAndTerritories() throws Exception {
        for (String rules : List.of("classic", "freecol")) {
            var map = FreeColServer.readMap(MAP, spec(rules));
            assertEquals(120, map.getWidth()); assertEquals(200, map.getHeight());
            assertEquals(182, map.getRegions().size());
            assertEquals(10, map.getGame().getLiveNativePlayerList().size());
            int total = 0;
            for (Player p : map.getGame().getLiveNativePlayerList()) {
                int[] sizes = new int[3]; int capitals = 0;
                for (IndianSettlement is : p.getIndianSettlementList()) {
                    total++;
                    assertTrue(is.hasSettlementSize());
                    sizes[net.sf.freecol.server.generator.NativeSettlementSizes.sizeRank(is.getSettlementSize())]++;
                    if (is.isCapital()) capitals++;
                    assertNotNull(is.getLearnableSkill());
                    assertTrue(is.getUnitCount() >= is.getMinimumPopulation());
                    assertTrue(is.getUnitCount() <= is.getMaximumPopulation());
                    for (Tile t : is.getOwnedTiles()) {
                        assertTrue(t.isLand());
                        assertTrue(is.getTile().getDistanceTo(t) <= is.getRadius());
                    }
                }
                assertEquals(1, capitals);
                if (Nation.FEWER_LARGER.equals(p.getNation().getSettlementPattern())) {
                    assertEquals(0, sizes[0]); assertEquals(2, sizes[2]);
                } else {
                    assertEquals(2, sizes[1]); assertEquals(0, sizes[2]);
                }
            }
            assertEquals(113, total);
        }
    }
    public void testMapEditorRoundTripRetainsDependencyAndUsableSpecification() throws Exception {
        Specification s = spec("classic");
        ServerGame game = (ServerGame)FreeColServer.readMap(MAP, s).getGame();
        var server = new FreeColServer(false, true, s, InetAddress.getLoopbackAddress(), 0, "map-test");
        var file = Files.createTempFile("north-america-map-", ".fsm");
        try {
            server.setGame(game);
            server.saveMapEditorGame(file.toFile(), null);
            assertSame(s, game.getSpecification());
            var saved = new FreeColSavegameFile(file.toFile());
            assertEquals("north-america@1.0.0", ModManifest.encode(saved.getRequiredMods()));
            try (var reader = saved.getSavedGameFreeColXMLReader()) {
                reader.nextTag(); reader.nextTag();
                assertEquals("game", reader.getLocalName());
                reader.nextTag();
                assertFalse("Map embeds rules", "freecol-specification".equals(reader.getLocalName()));
            }
            assertEquals(10, FreeColServer.readMap(file.toFile(), s).getGame().getLiveNativePlayerList().size());
            try {
                server.saveMapEditorGame(file.resolve("missing/map.fsm").toFile(), null);
                fail("Unwritable output accepted");
            } catch (java.io.IOException expected) {
                assertSame(s, game.getSpecification());
            }
        } finally { server.shutdown(); Files.deleteIfExists(file); }
    }

    public void testImportPreservesResourcesOnInlandWaterAsWellAsLand() throws Exception {
        Specification s = spec("classic");
        var source = FreeColServer.readMap(MAP, s);
        var options = s.getMapGeneratorOptions();
        options.setBoolean(net.sf.freecol.common.option.MapGeneratorOptions.IMPORT_BONUSES, true);
        options.setBoolean(net.sf.freecol.common.option.MapGeneratorOptions.IMPORT_RUMOURS, true);
        options.setBoolean(net.sf.freecol.common.option.MapGeneratorOptions.IMPORT_SETTLEMENTS, true);
        options.getOption(net.sf.freecol.common.option.MapGeneratorOptions.IMPORT_FILE,
            net.sf.freecol.common.option.FileOption.class).setValue(MAP);
        var game = new ServerGame(s);
        game.setNationOptions(new NationOptions(s));
        var target = new net.sf.freecol.server.generator.SimpleMapGenerator(new java.util.Random(1492))
            .generateMap(game, source, false, new net.sf.freecol.common.util.LogBuilder(0));
        assertEquals(source.getMinimumLatitude(), target.getMinimumLatitude());
        assertEquals(source.getMaximumLatitude(), target.getMaximumLatitude());
        assertEquals(source.getRegions().size(), target.getRegions().size());
        assertEquals(target.getRegions().size(), new java.util.HashSet<>(target.getRegions()).size());
        for (Tile old : source) {
            Tile copy = target.getTile(old.getX(), old.getY());
            assertEquals(old.getType(), copy.getType());
            assertEquals(old.hasLostCityRumour(), copy.hasLostCityRumour());
            if (old.getResource() == null) {
                assertNull("Added resource at " + old, copy.getResource());
            } else {
                assertNotNull(copy.getResource());
                assertEquals(old.getResource().getType(), copy.getResource().getType());
                assertEquals(old.getResource().getQuantity(), copy.getResource().getQuantity());
            }
        }
    }
    public void testRumoursAreIndependentOfBonusesStartsAndNames() throws Exception {
        Specification s = spec("classic");
        var source = FreeColServer.readMap(MAP, s);
        var originalResource = source.getTileList(t -> t.getResource() != null).get(0);
        originalResource.getResource().setQuantity(25000);
        Nation dutch = s.getNation("model.nation.dutch");
        assertFalse(source.getGame().getNationStartingArea(dutch).isEmpty());
        assertTrue(source.getRegions().stream().anyMatch(r -> r.getName() != null));

        var options = s.getMapGeneratorOptions();
        options.setBoolean(MapGeneratorOptions.IMPORT_RUMOURS, true);
        options.setBoolean(MapGeneratorOptions.IMPORT_BONUSES, false);
        options.setBoolean(MapGeneratorOptions.IMPORT_SETTLEMENTS, false);
        options.setBoolean(MapGeneratorOptions.IMPORT_START_POSITIONS, false);
        options.setBoolean(MapGeneratorOptions.IMPORT_REGION_NAMES, false);
        var game = new ServerGame(s);
        game.setNationOptions(new NationOptions(s));
        var target = new net.sf.freecol.server.generator.SimpleMapGenerator(new java.util.Random(1492))
            .generateMap(game, source, false, new net.sf.freecol.common.util.LogBuilder(0));

        assertTrue(game.getNationStartingArea(dutch).isEmpty());
        assertTrue(target.getRegions().stream().noneMatch(r -> r.getName() != null));
        assertEquals(source.getRegions().size(), target.getRegions().size());
        for (Tile old : source) {
            Tile copy = target.getTile(old.getX(), old.getY());
            assertEquals(old.hasLostCityRumour(), copy.hasLostCityRumour());
            assertNull(copy.getIndianSettlement());
        }
        var newResource = target.getTile(originalResource.getX(), originalResource.getY()).getResource();
        assertTrue("Imported resource quantity leaked through the rumours layer",
            newResource == null || newResource.getQuantity() != 25000);
    }

}
