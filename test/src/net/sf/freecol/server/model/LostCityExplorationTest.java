/**
 *  Copyright (C) 2002-2021  The FreeCol Team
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

package net.sf.freecol.server.model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.model.Europe.MigrationType;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.LostCityRumour;
import net.sf.freecol.common.model.LostCityRumour.RumourType;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** The outcomes of exploring a lost city rumour. */
public class LostCityExplorationTest extends FreeColTestCase {

    private static final int DRAWS = 40000;

    private Game game;
    private ServerPlayer dutch;
    private ChangeSet changes;

    private void start(PlayerType type) {
        game = ServerTestHelper.startServerGame(getTestMap(true));
        dutch = getServerPlayer(game, "model.nation.dutch");
        if (type != PlayerType.COLONIAL) dutch.changePlayerType(type);
        dutch.ensureWorldMarket(new Random(1));
    }

    private ServerUnit unit(String type) {
        return new ServerUnit(game, game.getMap().getTile(5, 8), dutch,
                              spec().getUnitType(type));
    }

    /** Walk a unit on to a rumour of a given type. */
    private ServerUnit explore(String unitType, RumourType type) {
        ServerUnit unit = unit(unitType);
        Tile to = game.getMap().getTile(5, 7);
        to.addLostCityRumour(new LostCityRumour(game, to, type, null));
        unit.setMovesLeft(unit.getInitialMovesLeft());
        changes = new ChangeSet();
        unit.csMove(to, new Random(1), changes);
        assertFalse("explored", to.hasLostCityRumour());
        return unit;
    }

    private Map<RumourType, Double> percentages(String unitType) {
        Unit unit = unit(unitType);
        LostCityRumour rumour = new LostCityRumour(game, unit.getTile());
        Random random = new Random(1);
        Map<RumourType, Double> result = new EnumMap<>(RumourType.class);
        for (RumourType t : RumourType.values()) result.put(t, 0.0);
        for (int i = 0; i < DRAWS; i++) {
            result.merge(rumour.chooseType(unit, random), 100.0 / DRAWS,
                         Double::sum);
        }
        return result;
    }

    public void testChancesFollowTheDifficulty() {
        start(PlayerType.COLONIAL);
        int bad = spec().getInteger(GameOptions.BAD_RUMOUR);
        int good = spec().getInteger(GameOptions.GOOD_RUMOUR);
        Map<RumourType, Double> p = percentages("model.unit.freeColonist");
        assertEquals("no burial ground on free land", 0.0,
                     p.get(RumourType.BURIAL_GROUND));
        assertEquals("bad", bad, p.get(RumourType.EXPEDITION_VANISHES), 1.0);
        assertEquals("neutral", 100 - bad - good,
                     p.get(RumourType.NOTHING), 1.0);

        game.getMap().getTile(5, 8)
            .setOwner(game.getPlayerByNationId("model.nation.inca"));
        p = percentages("model.unit.freeColonist");
        assertEquals("a quarter of bad", bad * 0.25,
                     p.get(RumourType.BURIAL_GROUND), 1.0);
        assertEquals("the rest of bad", bad * 0.75,
                     p.get(RumourType.EXPEDITION_VANISHES), 1.0);
        assertEquals("scouts do not vanish", 0.0,
                     percentages("model.unit.seasonedScout")
                         .get(RumourType.EXPEDITION_VANISHES));
    }

    public void testLearn() {
        start(PlayerType.COLONIAL);
        assertEquals("model.unit.seasonedScout",
            explore("model.unit.freeColonist", RumourType.LEARN)
                .getType().getId());
        // Nothing to learn here: harmless.
        assertEquals("model.unit.expertFarmer",
            explore("model.unit.expertFarmer", RumourType.LEARN)
                .getType().getId());
    }

    public void testCibolaShowsElDorado() {
        start(PlayerType.COLONIAL);
        NameCache.clearCitiesOfCibola();
        explore("model.unit.freeColonist", RumourType.CIBOLA);
        assertFalse("only ruins left", dutch.hasShownEvent("elDorado"));
        NameCache.addCityOfCibola("nameCache.lostCityRumour.cityName.0");
        explore("model.unit.freeColonist", RumourType.CIBOLA);
        assertTrue(dutch.hasShownEvent("elDorado"));
    }

    public void testFountainNeedsAHarbour() {
        start(PlayerType.COLONIAL);
        for (PlayerType type : new PlayerType[] { PlayerType.COLONIAL,
                PlayerType.REBEL, PlayerType.INDEPENDENT }) {
            if (type != PlayerType.COLONIAL) dutch.changePlayerType(type);
            assertEquals(type.toString(), type != PlayerType.REBEL,
                percentages("model.unit.freeColonist")
                    .get(RumourType.FOUNTAIN_OF_YOUTH) > 0.0);
        }
    }

    public void testFountainAfterIndependence() {
        final int n = 10 - spec().getInteger(GameOptions.RUMOUR_DIFFICULTY);
        // A human player chooses them, free of charge.
        start(PlayerType.INDEPENDENT);
        dutch.setAI(false);
        int before = dutch.getEurope().getUnitCount();
        explore("model.unit.freeColonist", RumourType.FOUNTAIN_OF_YOUTH);
        assertTrue(dutch.hasShownEvent("fountainOfYouth"));
        assertEquals(n, dutch.getRemainingEmigrants());
        String key = RumourType.FOUNTAIN_OF_YOUTH
            .getAlternateDescriptionKey("worldMarket");
        assertTrue(Messages.containsKey(key));
        assertTrue("world market message",
                   changes.build(dutch).toString().contains(key));
        int gold = dutch.getGold();
        for (int i = 0; i < n; i++) {
            ServerTestHelper.getInGameController().emigrate(dutch,
                MigrationType.getDefaultSlot(), MigrationType.FOUNTAIN);
        }
        assertEquals(before + n, dutch.getEurope().getUnitCount());
        assertEquals(0, dutch.getRemainingEmigrants());
        assertEquals("free", gold, dutch.getGold());
    }

    public void testFountainAfterIndependenceAI() {
        final int n = 10 - spec().getInteger(GameOptions.RUMOUR_DIFFICULTY);
        start(PlayerType.INDEPENDENT);
        dutch.setAI(true);
        int before = dutch.getEurope().getUnitCount();
        explore("model.unit.freeColonist", RumourType.FOUNTAIN_OF_YOUTH);
        assertEquals(before + n, dutch.getEurope().getUnitCount());
    }
}
