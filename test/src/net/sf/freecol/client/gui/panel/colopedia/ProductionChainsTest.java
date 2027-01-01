package net.sf.freecol.client.gui.panel.colopedia;

import java.util.ArrayList;
import java.util.List;
import junit.framework.TestCase;
import net.sf.freecol.common.io.*;
import net.sf.freecol.common.model.*;

/** The production chains screen follows the rules in use, mods included. */
public class ProductionChainsTest extends TestCase {
    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
    }

    private static Specification rules(String rules, String... mods) throws Exception {
        var spec = FreeColRules.getFreeColRulesFile(rules).getSpecification();
        List<FreeColModFile> files = new ArrayList<>();
        for (String mod : mods) files.add(FreeColModFile.getFreeColModFile(mod));
        spec.loadMods(files);
        return spec;
    }

    private static List<String> names(Specification spec) {
        return ProductionChainsDetailPanel.getChains(spec).stream().map(chain -> {
            var in = chain.get(0).input;
            var text = new StringBuilder(in == null ? "" : in.getSuffix());
            for (var link : chain) {
                text.append('>').append(link.building.getSuffix())
                    .append('>').append(link.output.getSuffix());
            }
            return text.toString();
        }).toList();
    }

    private static List<String> loose(Specification spec) {
        return ProductionChainsDetailPanel.getLooseGoods(spec)
            .stream().map(GoodsType::getSuffix).toList();
    }

    public void testChainsRunFromRawMaterialToLastProduct() throws Exception {
        for (String name : List.of("freecol", "classic")) {
            var names = names(rules(name));
            assertTrue(names.toString(), names.contains(
                "ore>blacksmithHouse>tools>armory>muskets"));
            assertTrue(names.toString(), names.contains(
                "sugar>distillerHouse>rum"));
            assertEquals("No chain twice", names.size(), names.stream().distinct().count());
        }
    }

    public void testSimplestBuildingWithASpecialist() throws Exception {
        for (var chain : ProductionChainsDetailPanel.getChains(rules("freecol"))) {
            for (var link : chain) {
                var older = link.building.getUpgradesFrom();
                assertTrue(link.building.getId(), older == null || older.getWorkPlaces() == 0);
            }
        }
    }

    public void testLooseGoods() throws Exception {
        var base = loose(rules("freecol"));
        assertTrue(base.contains("silver"));
        assertFalse("Food is only a sum", base.contains("food"));
        assertFalse(loose(rules("freecol", "africa")).contains("silver"));
    }

    public void testModsAddTheirChains() throws Exception {
        var names = names(rules("freecol", "more-production"));
        for (String chain : List.of(
                "stone>stonemasonHouse>stonework",
                "furs>furTraderHouse>coats",
                "cotton>weaverHouse>cloth>furTraderHouse>clothing",
                "sugar>distillerHouse>rum>tavern>bells",
                "food>distillerHouse>spirits>tavern>bells")) {
            assertTrue(chain + " in " + names, names.contains(chain));
        }
        assertEquals("No chain twice", names.size(), names.stream().distinct().count());
        assertEquals(names.size() + 1,
            names(rules("freecol", "more-production", "pirates")).size());
    }
}
