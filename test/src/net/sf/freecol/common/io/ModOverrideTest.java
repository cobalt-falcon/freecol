package net.sf.freecol.common.io;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import junit.framework.TestCase;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.UnitType;

/** A mod changes part of an existing rules type and keeps the rest. */
public class ModOverrideTest extends TestCase {
    private Path dir;

    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        dir = Files.createTempDirectory("freecol-mod-override");
        Files.writeString(dir.resolve("mod.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<mod id=\"override-test\" version=\"1\" name=\"Override test\" description=\"test\"/>\n");
        Files.createDirectories(dir.resolve("rules/unittype"));
        Files.writeString(dir.resolve("rules/unittype/test.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<unit-types>\n"
            + "  <unit-type id=\"model.unit.freeColonist\" price=\"777\" preserve=\"true\"/>\n"
            + "  <unit-type id=\"model.unit.expertFarmer\" price=\"888\"/>\n"
            + "</unit-types>\n");
    }

    @Override protected void tearDown() throws Exception {
        try (var walk = Files.walk(dir)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    public void testPreserveAppliesAttributesAndKeepsChildren() throws Exception {
        Specification base = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        Specification s = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        s.loadMods(List.of(new FreeColModFile(dir.toFile())));
        UnitType b = base.getUnitType("model.unit.freeColonist"), t = s.getUnitType("model.unit.freeColonist");
        assertEquals(777, t.getPrice());
        assertEquals(b.getAbilities().count(), t.getAbilities().count());
        assertEquals(b.getModifiers().count(), t.getModifiers().count());
        assertTrue(b.getAbilities().count() > 0);
        assertEquals(b.getSkill(), t.getSkill());
        // Without preserve the type is described anew: children go.
        UnitType f = s.getUnitType("model.unit.expertFarmer");
        assertEquals(888, f.getPrice());
        assertEquals(0, f.getModifiers().count());
    }
}
