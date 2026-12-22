/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

package net.sf.freecol.common.i18n;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import net.sf.freecol.common.io.NationSettings;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * The weighted name lists of the European nations.
 */
public class NameCacheTest extends FreeColTestCase {

    private static final String DUTCH = "model.nation.dutch.settlementName.";

    public void testWeightNotation() {
        assertEquals("Nieuw Amsterdam", NationSettings.itemName("Nieuw Amsterdam/10"));
        assertEquals(10, NationSettings.itemWeight("Nieuw Amsterdam/10"));
        assertEquals("Fort Oranje", NationSettings.itemName(" Fort Oranje "));
        assertEquals(1, NationSettings.itemWeight("Fort Oranje"));
        assertEquals("Nieuw Amsterdam", Messages.message(DUTCH + "1"));
        assertEquals("10", Messages.message(DUTCH + "1.weight"));
        // Schenectady (9th, since the forts have a list of their own)
        // has no weight: no weight key.
        assertEquals("Schenectady", Messages.message(DUTCH + "9"));
        assertFalse(Messages.containsKey(DUTCH + "9.weight"));
        // The forts: a list of their own.
        assertEquals("Fort Oranje", Messages.message("model.nation.dutch.fortName.1"));
    }

    public void testOneListPerNation() {
        for (String nation : new String[] { "dutch", "english", "french",
                "spanish", "portuguese", "swedish", "danish", "russian" }) {
            String p = "model.nation." + nation + ".settlementName.";
            assertTrue(nation, Messages.containsKey(p + "1"));
            assertFalse(nation + " classic list gone",
                Messages.containsKey(p + "classic.1"));
            assertFalse(nation + " freecol list gone",
                Messages.containsKey(p + "freecol.1"));
            assertTrue(nation + " new world names",
                Messages.containsKey("model.nation." + nation + ".newLandName.1"));
        }
    }

    public void testWeightedSuggestionsAndFoundedNames() {
        Game game = getStandardGame();
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        int total = 0, first = 0;
        for (int i = 1; Messages.containsKey(DUTCH + i); i++) {
            int w = Messages.containsKey(DUTCH + i + ".weight")
                ? Integer.parseInt(Messages.message(DUTCH + i + ".weight")) : 1;
            total += w;
            if (i == 1) first = w;
        }
        // A suggestion does not use a name up: it is offered again, and
        // the favourite most often.
        Random random = new Random(5);
        Map<String, Integer> seen = new HashMap<>();
        final int n = 4000;
        for (int i = 0; i < n; i++) {
            seen.merge(dutch.getSettlementName(random), 1, Integer::sum);
            dutch.putSettlementName("Nieuw Amsterdam"); // a cancelled dialog
        }
        double share = seen.getOrDefault("Nieuw Amsterdam", 0) / (double)n;
        double expected = first / (double)total;
        assertTrue("Nieuw Amsterdam share " + share + " expected " + expected,
            Math.abs(share - expected) < 0.03);
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            assertTrue(e.getKey() + " less often than the favourite",
                e.getValue() <= seen.get("Nieuw Amsterdam"));
        }

        // Once a colony was founded with it, never again (even if it is gone).
        dutch.addHistory(new HistoryEvent(game.getTurn(),
                HistoryEvent.HistoryEventType.FOUND_COLONY, dutch)
            .addName("%colony%", "Nieuw Amsterdam"));
        for (int i = 0; i < 1000; i++) {
            assertFalse("founded name offered again",
                "Nieuw Amsterdam".equals(dutch.getSettlementName(random)));
        }
    }

    public void testUsedNamesHoldForEveryPlayer() {
        Game game = getStandardGame();
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        Player swedish = game.getPlayerByNationId("model.nation.swedish");
        // Founded once anywhere (here by someone else, e.g. a sister
        // state or another culture): never suggested again.
        assertTrue(game.addUsedSettlementName("Fort Oranje"));
        assertTrue(game.addUsedSettlementName("Fort Christina"));
        Random random = new Random(9);
        for (int i = 0; i < 1500; i++) {
            assertFalse("Fort Oranje".equals(dutch.getSettlementName(random)));
            if (swedish != null) {
                assertFalse("Fort Christina".equals(swedish.getSettlementName(random)));
            }
        }
        // The attribute form (saves, partial updates) round-trips.
        String saved = game.getUsedSettlementNames();
        game.setUsedSettlementNames("");
        assertFalse(game.isSettlementNameUsed("Fort Oranje"));
        game.setUsedSettlementNames(saved);
        assertTrue(game.isSettlementNameUsed("Fort Oranje"));
        assertTrue(game.isSettlementNameUsed("Fort Christina"));
        assertFalse(game.isSettlementNameUsed("Fort Nassau"));
        game.setUsedSettlementNames("");
    }

    public void testShipLists() {
        assertEquals("Halve Maen", Messages.message("model.nation.dutch.ship.1"));
        assertEquals("5", Messages.message("model.nation.dutch.ship.1.weight"));
        assertEquals("Mayflower", Messages.message("model.nation.english.ship.1"));
        for (String nation : new String[] { "dutch", "english", "french",
                "spanish", "portuguese", "swedish", "danish", "russian" }) {
            java.util.Set<String> seen = new java.util.HashSet<>();
            String p = "model.nation." + nation + ".ship.";
            for (int i = 1; Messages.containsKey(p + i); i++) {
                String name = Messages.message(p + i);
                assertTrue(nation + " ship twice: " + name,
                           seen.add(name.toLowerCase()));
                assertFalse(nation + " old spelling: " + name,
                            name.contains("ſ") || name.startsWith("NS "));
            }
            assertTrue(nation + " ships", seen.size() > 100);
        }
    }

    public void testNewLandNameIsStable() {
        Game game = getStandardGame();
        Player french = game.getPlayerByNationId("model.nation.french");
        String name = NameCache.getNewLandName(french);
        assertNotNull(name);
        for (int i = 0; i < 20; i++) {
            assertEquals(name, NameCache.getNewLandName(french));
        }
        boolean known = false;
        for (int i = 1; Messages.containsKey("model.nation.french.newLandName." + i); i++) {
            known |= name.equals(Messages.message("model.nation.french.newLandName." + i));
        }
        assertTrue(name + " is one of the French names", known);
    }

    /** A native nation without settlement names (as in the Africa mod)
     *  still gets a capital name: the fallback, as other settlements. */
    @SuppressWarnings("unchecked")
    public void testCapitalNameWithoutNames() throws Exception {
        Game game = getStandardGame();
        Player inca = game.getPlayerByNationId("model.nation.inca");
        java.lang.reflect.Field f = NameCache.class.getDeclaredField("settlementNames");
        f.setAccessible(true);
        ((Map<Player, java.util.List<String>>)f.get(null))
            .put(inca, new java.util.ArrayList<>());
        try {
            String name = NameCache.getCapitalName(inca, new Random(1));
            assertNotNull(name);
            assertFalse(name.isEmpty());
        } finally {
            ((Map<Player, java.util.List<String>>)f.get(null)).remove(inca);
        }
    }
}
