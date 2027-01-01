/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.io;

import java.io.File;
import java.util.List;

import junit.framework.TestCase;

import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Specification;


/** The New Nations mod, which took the place of the Brandenburg mod. */
public class NewNationsModTest extends TestCase {

    private static final File DIR = new File("data/mods/new-nations");
    private static final String OLD = "brandenburg@0.1.0";

    @Override
    protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
    }

    public void testNations() throws Exception {
        final FreeColModFile mod = FreeColModFile.getFreeColModFile("new-nations");
        for (String rules : List.of("classic", "freecol")) {
            final Specification s = FreeColRules.getFreeColRulesFile(rules).getSpecification();
            final int before = s.getEuropeanNations().size();
            s.loadMods(List.of(mod));
            assertEquals(rules, before + 3, s.getEuropeanNations().size());
            for (String id : List.of("brandenburgian", "courlander", "ottoman")) {
                final Nation n = s.getNation("model.nation." + id);
                assertNotNull(id, n);
                assertTrue(id, n.isSelectable());
                assertNotNull(id, n.getType());
                assertNotNull(id, n.getAIProfile());
                assertEquals("model.nation." + id + "REF", n.getREFNation().getId());
                assertTrue(id, n.getREFNation().getType().isREF());
                for (Nation other : s.getNations()) {
                    assertTrue(id + " has the colour of " + other.getId(),
                        other == n || !n.getColor().equals(other.getColor()));
                }
            }
        }
    }

    /** All artwork that the mod declares is there, stand-in or not. */
    public void testArtwork() throws Exception {
        final java.util.Properties p = new java.util.Properties();
        try (var in = new java.io.FileInputStream(new File(DIR, "resources.properties"))) {
            p.load(in);
        }
        assertFalse(p.isEmpty());
        for (Object v : p.values()) {
            final String path = v.toString().replaceAll("\\|.*", "");
            assertTrue(path, new File(DIR, path).isFile());
        }
        for (String f : new File(DIR, "rules/nations").list()) {
            if (!f.endsWith(".properties")) continue;
            final java.util.Properties q = new java.util.Properties();
            try (var in = new java.io.FileInputStream(new File(DIR, "rules/nations/" + f))) {
                q.load(in);
            }
            final String monarch = q.getProperty("monarch");
            assertTrue(f, monarch == null || new File(DIR, monarch).isFile());
        }
    }

    public void testReplacesBrandenburg() throws Exception {
        final FreeColModFile mod = FreeColModFile.getFreeColModFile("new-nations");
        assertSame(mod, FreeColModFile.getFreeColModFile("brandenburg"));
        assertEquals(List.of(mod), ModManifest.resolve(OLD));
        assertTrue(ModManifest.problems(OLD).isEmpty());
        assertEquals("pirates@0.3.0," + ModManifest.encode(List.of(mod)),
            ModManifest.current("pirates@0.3.0," + OLD));
        assertEquals("brandenburg@9", ModManifest.current("brandenburg@9"));
        assertFalse("Another version", ModManifest.problems("brandenburg@9").isEmpty());
        assertNull(FreeColModFile.getFreeColModFile("brand"));
        assertEquals("The Africa map names the new mod",
            "africa@1.0.0,new-nations@" + mod.getVersion(),
            ModManifest.encode(new FreeColSavegameFile(new File("data/mods/africa/maps/Africa_150x200.fsm"))
                .getRequiredMods()));
    }
}
