package net.sf.freecol.common.model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import junit.framework.TestCase;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.model.heraldry.HeraldryLibrary;

/** Heraldry of a mod: origins are known, and saving writes only the mod's changes. */
public class HeraldryModLayerTest extends TestCase {
    private Path dir;

    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        dir = Files.createTempDirectory("freecol-heraldry-mod");
        Files.writeString(dir.resolve("mod.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<mod id=\"heraldry-layer-test\" version=\"1\" name=\"Layer test\" description=\"test\"/>\n");
        Files.createDirectories(dir.resolve("heraldry"));
        Files.writeString(dir.resolve("heraldry/definitions.properties"),
            "netherlands_beaver.colors=gules\nnetherlands_beaver.division=plain\n"
            + "layer_test.colors=vert\nlayer_test.division=plain\n");
    }

    @Override protected void tearDown() throws Exception {
        try (var walk = Files.walk(dir)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    public void testOriginsAndDifferenceSave() throws Exception {
        FreeColDataFile base = new FreeColDataFile(FreeColDirectories.getBaseDirectory());
        FreeColModFile mod = new FreeColModFile(dir.toFile());
        HeraldryLibrary parent = HeraldryLibrary.load(List.of(base));
        HeraldryLibrary library = HeraldryLibrary.load(List.of(base, mod));
        assertEquals("heraldry-layer-test", library.origin("definition", "layer_test"));
        assertEquals("heraldry-layer-test", library.origin("definition", "netherlands_beaver"));
        assertTrue(library.overridesEarlier("definition", "netherlands_beaver"));
        assertFalse(library.overridesEarlier("definition", "layer_test"));
        assertNull(library.origin("definition", "england_lions"));

        // Edit: remove a base definition and change the mod's own one.
        Properties d = library.definitionsProperties();
        d.keySet().removeIf(k -> k.toString().startsWith("portugal_crowned."));
        d.setProperty("portugal_crowned.deleted", "true");
        d.setProperty("layer_test.colors", "azure");
        HeraldryLibrary edited = library.rebuild(d, library.flagsProperties(), library.armsProperties());
        edited.saveCatalog(dir.resolve("heraldry"), parent);

        Properties saved = new Properties();
        try (var in = Files.newBufferedReader(dir.resolve("heraldry/definitions.properties"))) {
            saved.load(in);
        }
        java.util.Set<String> ids = new java.util.TreeSet<>();
        for (String k : saved.stringPropertyNames()) ids.add(HeraldryLibrary.definitionId(k));
        assertEquals(java.util.Set.of("layer_test", "netherlands_beaver", "portugal_crowned"), ids);
        assertEquals("true", saved.getProperty("portugal_crowned.deleted"));
        assertEquals("azure", saved.getProperty("layer_test.colors"));
        assertTrue(Files.readString(dir.resolve("heraldry/flags.properties")).lines()
            .noneMatch(l -> l.contains("=") && !l.startsWith("#")));

        HeraldryLibrary again = HeraldryLibrary.load(List.of(base, new FreeColModFile(dir.toFile())));
        assertFalse(again.definitionIds().contains("portugal_crowned"));
        assertTrue(again.definitionIds().contains("england_lions"));
        assertEquals("[azure]", again.definition("layer_test").colors.toString());
    }
}
