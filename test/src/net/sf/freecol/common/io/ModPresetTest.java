/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.io;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import junit.framework.TestCase;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Specification;


/** The combinations of mods in data/mod-presets.xml. */
public class ModPresetTest extends TestCase {

    @Override
    protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        Messages.loadMessageBundle(Locale.ENGLISH);
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
    }

    public void testSuppliedPresets() throws Exception {
        final List<ModPreset> all
            = ModPreset.read(new File("data", ModPreset.FILE_NAME));
        assertFalse(all.isEmpty());
        assertEquals("All mods are installed", all.size(), ModPreset.getPresets().size());
        final Set<Set<String>> different = new HashSet<>();
        final Set<String> ids = new HashSet<>();
        for (ModPreset p : all) {
            assertTrue(p.getId(), ids.add(p.getId()));
            assertTrue("Same mods twice: " + p.getId(), different.add(new HashSet<>(p.getMods())));
            assertTrue(p.getId(), Messages.containsKey("mods.preset." + p.getId()));
            for (String rules : List.of("classic", "freecol")) {
                final List<FreeColModFile> mods = new ArrayList<>();
                for (String m : p.getMods()) mods.add(FreeColModFile.getFreeColModFile(m));
                Specification s = FreeColRules.getFreeColRulesFile(rules).getSpecification();
                s.loadMods(mods);
                s.applyDifficultyLevel("model.difficulty.medium");
            }
        }
    }

    public void testMatches() {
        final ModPreset p = new ModPreset("x", "X", List.of("a", "b"));
        assertTrue(p.matches(List.of("a", "b")));
        assertFalse("the order counts", p.matches(List.of("b", "a")));
        assertFalse(p.matches(List.of("a")));
        assertFalse(p.matches(List.of("a", "b", "c")));
        assertEquals("X", p.getDisplayName());
    }

    public void testOwnPresets() throws Exception {
        final File old = FreeColDirectories.getUserConfigDirectory();
        final File dir = Files.createTempDirectory("presets").toFile();
        final File file = new File(dir, ModPreset.FILE_NAME);
        FreeColDirectories.setUserConfigDirectory(dir.getPath());
        try {
            final int supplied = ModPreset.getPresets().size();
            final String odd = "Mijn \"keuze\" <é> & co";
            ModPreset.saveOwn(odd, List.of("pirates", "africa"));
            ModPreset.saveOwn("africa", List.of("more-production"));
            ModPreset.saveOwn("gone", List.of("not-installed"));
            assertEquals(3, ModPreset.getOwnPresets().size());
            assertEquals("Hidden without its mod", supplied + 2, ModPreset.getPresets().size());
            ModPreset p = ModPreset.getPresets().get(supplied);
            assertTrue(p.isOwn());
            assertEquals(odd, p.getDisplayName());
            assertEquals("Load order", List.of("pirates", "africa"), p.getMods());
            assertEquals("Not translated", "africa", ModPreset.getOwnPresets().get(1).getDisplayName());
            ModPreset.saveOwn("AFRICA", List.of("seasons", "frontier"));
            assertEquals("Replaced", 3, ModPreset.getOwnPresets().size());
            assertEquals("Frontier is part of the game", List.of("seasons"), ModPreset.getOwnPresets().get(1).getMods());
            ModPreset.renameOwn(odd, "B");
            assertEquals("B", ModPreset.getOwnPresets().get(0).getDisplayName());
            ModPreset.deleteOwn("B");
            assertEquals(2, ModPreset.getOwnPresets().size());
            assertEquals("Kept without its mod", "gone", ModPreset.getOwnPresets().get(1).getDisplayName());
            // A damaged file is not overwritten
            Files.writeString(file.toPath(), "<modPresets><modPreset id=\"a\" mods=\"p\"/><modPr");
            final String damaged = Files.readString(file.toPath());
            try {
                ModPreset.saveOwn("C", List.of("more-production"));
                fail("Damaged file accepted");
            } catch (java.io.IOException expected) {}
            assertEquals(damaged, Files.readString(file.toPath()));
        } finally {
            final java.lang.reflect.Field field
                = FreeColDirectories.class.getDeclaredField("userConfigDirectory");
            field.setAccessible(true);
            field.set(null, old); // The setter does not take null
            Files.deleteIfExists(file.toPath());
            Files.deleteIfExists(dir.toPath());
        }
    }

    public void testBadFile() throws Exception {
        final File file = File.createTempFile("presets", ".xml");
        try {
            assertTrue(ModPreset.read(new File(file.getPath() + ".missing")).isEmpty());
            Files.writeString(file.toPath(), "<modPresets><modPreset id=\"a\" mods=\"p, q\"/><modPr");
            assertEquals(List.of("p", "q"), ModPreset.read(file).get(0).getMods());
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
