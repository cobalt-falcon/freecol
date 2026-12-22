/**
 *  Copyright (C) 2002-2022  The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.common.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

import net.sf.freecol.util.test.FreeColTestCase;


public class ModTest extends FreeColTestCase {

    public void testAllMods() {
        // This build ships without bundled mods (data/mods was removed);
        // every mod that is installed must still load with an identifier.
        Set<String> ids = new HashSet<String>();
        for (FreeColModFile mod : FreeColModFile.getModsList()) {
            assertNotNull("Null identifier for " + mod, mod.getId());
            assertTrue("Duplicate mod " + mod.getId(), ids.add(mod.getId()));
        }
    }

    public void testModDescriptor() throws IOException {
        // A mod is a folder with a mod.xml descriptor, as a player or a
        // mod author would install one.
        Path dir = Files.createTempDirectory("freecol-mod-test").resolve("example");
        try {
            Files.createDirectories(dir.resolve("rules/nations"));
            Files.writeString(dir.resolve("mod.xml"), "<mod id=\"example\" />\n");
            Files.writeString(dir.resolve("rules/nations/dutch.properties"),
                              "color = #123456\n");
            FreeColModFile mod = new FreeColModFile(dir.toFile());
            assertEquals("example", mod.getId());
            assertFalse("No specification.xml in this mod", mod.hasSpecification());
            assertTrue("Nation file not listed",
                       mod.listFiles("rules/nations").stream()
                           .anyMatch(f -> f.endsWith("dutch.properties")));
        } finally {
            try (var walk = Files.walk(dir.getParent())) {
                walk.sorted(Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
            }
        }
    }

    public void testGetRuleSets() {
        // Check that all rule sets can be loaded
        Set<String> ids = new HashSet<String>();
        for (FreeColModFile tc : FreeColRules.getRulesList()) {
            assertNotNull("Null identifier for " + tc, tc.getId());
            ids.add(tc.getId());
        }
            
        assertTrue(ids.contains("freecol"));
        assertTrue(ids.contains("classic"));
        // Testing has no mod descriptor
        assertFalse(ids.contains("testing"));
    }
}
