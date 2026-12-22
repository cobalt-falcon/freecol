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
}
