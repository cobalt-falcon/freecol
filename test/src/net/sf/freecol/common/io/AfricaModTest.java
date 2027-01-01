package net.sf.freecol.common.io;

import java.nio.file.Files;
import java.util.List;
import junit.framework.TestCase;
import net.sf.freecol.common.model.Specification;

/** Replacement nations must stay removed through layered properties and XML. */
public class AfricaModTest extends TestCase {
    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
    }

    /** The native nations of Africa 1.0.0, as its README lists them. */
    private static final List<String> AFRICAN = List.of("berber", "songhai",
        "akan", "yoruba", "kongo", "ethiopian", "swahili", "mutapa", "khoikhoi");

    public void testAfricanRosterAndConsecutiveTypeDeletion() throws Exception {
        // The mod is made for the freecol rules; classic must not break.
        for (String rules : List.of("freecol", "classic")) {
            var s = FreeColRules.getFreeColRulesFile(rules).getSpecification();
            s.loadMods(List.of(FreeColModFile.getFreeColModFile("africa")));
            assertEquals(rules, AFRICAN.size(), s.getIndianNations().size());
            assertEquals(rules, AFRICAN.size(), s.getIndianNationTypes().size());
            for (String id : List.of("apache", "arawak", "aztec", "cherokee", "inca", "iroquois", "sioux", "tupi")) {
                assertNull(rules + ": base nation recreated: " + id, s.getNation("model.nation." + id));
                assertNull(rules + ": deletion skipped: " + id, s.getNationType("model.nationType." + id));
            }
            for (String id : AFRICAN) {
                var nation = s.getNation("model.nation." + id);
                assertNotNull(rules + ": missing " + id, nation);
                assertEquals(rules + ": own nation type for " + id,
                    "model.nationType." + id, nation.getType().getId());
            }
        }
    }

    public void testEnabledDefaultsAndLaterLayerRestoration() throws Exception {
        Specification s = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        int count = s.getNations().size();
        var layer = Files.createTempDirectory("freecol-nation-enable-");
        var rules = Files.createDirectory(layer.resolve("rules"));
        var nations = Files.createDirectory(rules.resolve("nations"));
        var file = nations.resolve("aztec.properties");
        var base = new FreeColDataFile(FreeColDirectories.getBaseDirectory());
        try {
            Files.writeString(file, "enabled=false\n");
            s.applyNationSettings(List.of(base, new FreeColDataFile(layer.toFile())));
            assertNull(s.getNation("model.nation.aztec"));
            assertEquals(count - 1, s.getNations().size());
            assertNotNull("Absent enabled must default true", s.getNation("model.nation.sioux"));
            Files.writeString(file, "enabled=true\n");
            s.applyNationSettings(List.of(base, new FreeColDataFile(layer.toFile())));
            assertNotNull(s.getNation("model.nation.aztec"));
            assertEquals(count, s.getNations().size());
        } finally {
            Files.deleteIfExists(file);
            Files.delete(nations);
            Files.delete(rules);
            Files.delete(layer);
        }
    }

    /** Natives gather the African goods, colonies do not get them without a worker. */
    public void testNativesGatherAfricanGoods() throws Exception {
        final var mod = FreeColModFile.getFreeColModFile("africa");
        final List<String> four = List.of("gold", "ivory", "salt", "spices");
        var plain = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        assertTrue(plain.getGoodsTypeList().stream().noneMatch(g -> g.isNativeGathered()));
        var spec = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        spec.loadMods(List.of(mod));
        spec.applyDifficultyLevel("model.difficulty.medium");
        for (String id : four) assertTrue(id, spec.getGoodsType("model.goods." + id).isNativeGathered());
        for (var tile : spec.getTileTypeList()) for (String id : four)
            assertEquals(tile.getId(), 0, tile.getPotentialProduction(spec.getGoodsType("model.goods." + id), null));
    }

    /** What a free colonist can learn by working, the option included, is as in the base game. */
    public void testLearningByWorking() throws Exception {
        var plain = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        var africa = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        africa.loadMods(List.of(FreeColModFile.getFreeColModFile("africa")));
        for (boolean on : new boolean[] { false, true }) {
            var expected = learned(plain, on);
            assertEquals(on, expected.contains("model.unit.elderStatesman=2"));
            expected.remove("model.unit.expertSilverMiner=4");
            expected.add("model.unit.expertGoldMiner=4");
            assertEquals(expected, learned(africa, on));
        }
    }

    private static java.util.Set<String> learned(Specification spec, boolean inBuildings) {
        spec.setBoolean(net.sf.freecol.common.option.GameOptions.LEARN_IN_BUILDINGS, inBuildings);
        final var result = new java.util.TreeSet<String>();
        for (var c : spec.getUnitChanges("model.unitChange.experience",
                                         spec.getUnitType("model.unit.freeColonist"))) {
            if (c.isEnabled()) result.add(c.to.getId() + "=" + c.probability);
        }
        return result;
    }

    /** The mod speaks Dutch wherever it speaks English. */
    public void testDutchTexts() throws Exception {
        final java.util.Properties english = texts(""), dutch = texts("_nl");
        assertEquals(english.stringPropertyNames(), dutch.stringPropertyNames());
        for (String key : dutch.stringPropertyNames()) assertFalse(key, dutch.getProperty(key).isBlank());
    }

    private static java.util.Properties texts(String locale) throws Exception {
        final var result = new java.util.Properties();
        try (var in = Files.newBufferedReader(java.nio.file.Path.of(
                "data/mods/africa/strings/FreeColMessages" + locale + ".properties"))) {
            result.load(in);
        }
        return result;
    }
}
