package net.sf.freecol.common.io;

import java.util.List;
import junit.framework.TestCase;
import net.sf.freecol.client.ClientOptions;

public class ModManifestTest extends TestCase {
    public void testManifestValidation() {
        ModManifest.validate("");
        ModManifest.validate("pirates@0.3.0,another@2");
        for (String invalid : List.of("pirates", "pirates@", "@1", "a@1,a@2", "a@1,", "../a@1")) {
            try { ModManifest.validate(invalid); fail(invalid); }
            catch (IllegalArgumentException expected) {}
        }
    }

    public void testRequiredVersionAndMissingMod() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColModFile.loadMods();
        FreeColModFile pirate = FreeColModFile.getFreeColModFile("pirates");
        assertNotNull(pirate);
        assertEquals("pirates@0.3.0", ModManifest.encode(List.of(pirate)));
        assertEquals(List.of(pirate), ModManifest.resolve("pirates@0.3.0"));
        assertTrue(ModManifest.resolve("").isEmpty());
        try { ModManifest.resolve("pirates@999"); fail("Wrong version accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("999")); }
        try { ModManifest.resolve("missing-audit-mod@1"); fail("Missing mod accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("missing-audit-mod")); }
    }

    public void testSessionDoesNotOverwriteMenuSelection() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColModFile.loadMods();
        FreeColModFile pirate = FreeColModFile.getFreeColModFile("pirates");
        ClientOptions options = new ClientOptions();
        assertTrue(options.load(FreeColDirectories.getBaseClientOptionsFile()));
        options.setMenuMods(List.of(pirate));
        options.setSessionMods(List.of());
        assertTrue(options.getActiveMods().isEmpty());
        assertEquals(List.of(pirate), options.getMenuMods());
        options.setSessionMods(null);
        assertEquals(List.of(pirate), options.getActiveMods());
        options.setMenuMods(List.of());
        options.setSessionMods(List.of(pirate));
        assertTrue(options.getMenuMods().isEmpty());
        options.setSessionMods(null);
        assertTrue(options.getActiveMods().isEmpty());
    }
}
