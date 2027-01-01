package net.sf.freecol.common.model;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.util.test.FreeColTestCase;


/** Turns per year, the times of the year, snow and seasonal yields. */
public class SeasonTest extends FreeColTestCase {

    @Override
    protected void tearDown() throws Exception {
        Turn.initialize(1492, 1600, 2);
        super.tearDown();
    }

    /** Every turn has one year and season, without gaps, and back. */
    private static void checkCalendar(int start, int change, int later, int early) {
        final String what = start + "/" + change + "/" + later + "/" + early;
        Turn.initialize(start, change, later, early);
        int year = start, season = 0;
        for (int turn = 1; turn <= 1500; turn++) {
            final int perYear = (year < change) ? early : later;
            assertEquals(what, year, Turn.getTurnYear(turn));
            assertEquals(what, (perYear == 1) ? -1 : season, Turn.getTurnSeason(turn));
            assertEquals(what, turn, Turn.yearToTurn(year, season));
            if (++season >= perYear) { season = 0; year++; }
        }
    }

    public void testCalendar() {
        checkCalendar(1492, 1600, 2, 1);
        checkCalendar(1492, 1600, 1, 1);
        checkCalendar(1492, 1600, 4, 1);
        checkCalendar(1492, 1600, 1, 4);
        checkCalendar(1492, 1492, 4, 4);
        checkCalendar(1492, 1600, 12, 4);
        checkCalendar(1700, 1600, 2, 1); // Starts after the change
    }

    public void testHalves() {
        assertNull(Season.Half.of(0, 1));
        assertNull(Season.Half.of(-1, 1));
        assertEquals(Season.Half.SUMMER, Season.Half.of(0, 2));
        assertEquals(Season.Half.WINTER, Season.Half.of(1, 2));
        assertEquals(Season.Half.SUMMER, Season.Half.of(1, 4)); // Older save
        assertEquals(Season.Half.WINTER, Season.Half.of(2, 4));
        assertEquals(Season.Half.SUMMER, Season.Half.WINTER.opposite());
    }

    public void testLabelsAndChangeMessage() {
        Turn.initialize(1492, 1600, 2, 1);
        assertEquals(109, Turn.yearToTurn(1600));
        assertTrue(new Turn(109).isFirstSeasonTurn());
        Turn.initialize(1492, 1600, 2, 2);
        assertFalse(new Turn(Turn.yearToTurn(1600)).isFirstSeasonTurn());
        assertEquals("Summer", net.sf.freecol.common.i18n.NameCache.getSeasonName(0, 2));
        assertEquals("Winter", net.sf.freecol.common.i18n.NameCache.getSeasonName(1, 2));
        assertEquals("Season 4", net.sf.freecol.common.i18n.NameCache.getSeasonName(3, 4));
    }

    private static Specification withMod(String mod) throws Exception {
        FreeColRules.loadRules();
        FreeColModFile.loadMods();
        Specification s = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        if (mod != null) s.loadMods(List.of(FreeColModFile.getFreeColModFile(mod)));
        return s;
    }

    private static String xml(Specification s) throws Exception {
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave())) { s.toXML(xw); }
        return sw.toString();
    }

    private static String seasons(String xml) {
        return xml.substring(xml.indexOf("<seasons>"), xml.indexOf("</seasons>"));
    }

    private static Specification read(String xml) throws Exception {
        // As from a saved game, not as a new rules set.
        try (net.sf.freecol.common.io.FreeColXMLReader xr
                = new net.sf.freecol.common.io.FreeColXMLReader(
                    new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))) {
            xr.nextTag();
            return new Specification(xr);
        }
    }

    /** The options and season rules are kept in a save, and older saves get the defaults. */
    public void testSavedAndDefault() throws Exception {
        Specification s = withMod(null);
        assertEquals(1, s.getInteger(GameOptions.EARLY_SEASONS));
        assertEquals(2, s.getInteger(GameOptions.SEASONS));
        s.setInteger(GameOptions.EARLY_SEASONS, 2);
        s.setInteger(GameOptions.SEASONS, 1);
        Specification back = read(xml(s));
        assertEquals(2, back.getInteger(GameOptions.EARLY_SEASONS));
        assertEquals(1, back.getInteger(GameOptions.SEASONS));
        assertEquals("no snow in the base game", 91, back.getSeason(Season.Half.WINTER).getSnowLatitude());

        String old = xml(withMod(null))
            .replaceAll("<integerOption[^>]*id=\"model.option.earlySeasons\"[^>]*></integerOption>", "")
            .replaceAll("(?s)<seasons>.*?</seasons>", "");
        assertFalse(old.contains("earlySeasons") || old.contains("model.season."));
        Specification older = read(old);
        assertEquals(1, older.getInteger(GameOptions.EARLY_SEASONS));
        assertEquals(2, older.getInteger(GameOptions.SEASONS));
        assertNull(older.getSeason(Season.Half.WINTER));
    }

    public void testSeasonsMod() throws Exception {
        Specification s = withMod("seasons");
        assertEquals(2, s.getInteger(GameOptions.EARLY_SEASONS));
        assertEquals(2, s.getInteger(GameOptions.SEASONS));
        assertEquals("other options stay", 1492, s.getInteger(GameOptions.STARTING_YEAR));
        assertEquals(40, s.getSeason(Season.Half.WINTER).getSnowLatitude());
        assertEquals(35, s.getSeason(Season.Half.WINTER).getMinimumLatitude());
        assertEquals(2, s.getSeasons().size());
        assertEquals(2, Turn.getEarlySeasonNumber());
        Specification back = read(xml(s));
        assertEquals(6, back.getSeason(Season.Half.WINTER).getModifiers().count());
        for (Specification x : List.of(s, back)) {
            final Season winter = x.getSeason(Season.Half.WINTER);
            assertEquals(10, winter.getTerrainSnow(x.getTileType("model.tile.mountains")));
            assertEquals(-12, winter.getTerrainSnow(x.getTileType("model.tile.desert")));
            assertEquals(0, winter.getTerrainSnow(x.getTileType("model.tile.plains")));
            assertEquals(0xf2f8ff, winter.getSnowColor());
            assertEquals(.9f, winter.getSnowOpacity(), .001f);
        }
        assertEquals("kept in a save", seasons(xml(s)), seasons(xml(back)));
        assertTrue(seasons(xml(s)).contains("snow-variation=\"6\""));
    }

    /** The roads of the Frontier mod are part of the game now, without options. */
    public void testFrontierInBase() throws Exception {
        String xml = xml(withMod("seasons"));
        assertFalse(xml.contains("model.option.road"));
        final String at = "<booleanOption id=\"model.option.enhancedTradeRoutes\"";
        assertTrue(xml.contains(at));
        xml = xml.replace(at, "<percentageOption id=\"model.option.roadTradeBonus\" value=\"25\"></percentageOption>"
            + "<integerOption id=\"model.option.roadGoodwill\" value=\"5\" maximumValue=\"100\" minimumValue=\"0\"></integerOption>"
            + "<percentageOption id=\"model.option.roadProductionBonus\" value=\"20\"></percentageOption>"
            + "<percentageOption id=\"model.option.roadFortSupply\" value=\"25\"></percentageOption>" + at)
            .replaceFirst("modManifest=\"seasons@([^\"]*)\"", "modManifest=\"frontier@0.1.0,seasons@$1\"");
        assertTrue(xml.contains("frontier@0.1.0"));
        assertTrue(xml.contains("heraldryMods=\"seasons\""));
        xml = xml.replace("heraldryMods=\"seasons\"", "heraldryMods=\"frontier,seasons\"");
        final Specification s = read(xml);
        assertNotNull(s.getHeraldryLibrary());
        assertTrue(xml(s).contains("heraldryMods=\"seasons\""));
        assertTrue(s.getModManifest(), s.getModManifest().startsWith("seasons@"));
        assertFalse(s.hasOption("model.option.roadGoodwill", net.sf.freecol.common.option.IntegerOption.class));
        assertFalse(xml(s).contains("model.option.road"));
        assertEquals("other options stay", 2, s.getInteger(GameOptions.EARLY_SEASONS));
    }

    /** More snow on mountains, less in the desert, and not the same each year. */
    public void testSnowVaries() {
        final Game game = getStandardGame();
        final Map map = getTestMap(spec().getTileType("model.tile.plains"), true);
        game.changeMap(map);
        final Tile tile = map.getTile(5, 8);
        final TileType plains = tile.getType(),
            mountains = spec().getTileType("model.tile.mountains"),
            desert = spec().getTileType("model.tile.desert");
        final Season winter = spec().getSeason(Season.Half.WINTER);
        Turn.initialize(1492, 1492, 2, 2);
        winter.setSnowLatitude(40);
        winter.setTerrainSnow(mountains, 10);
        winter.setTerrainSnow(desert, -12);
        try {
            map.setMinimumLatitude(-42);
            map.setMaximumLatitude(-38);
            game.setTurn(new Turn(2));
            final float normal = tile.getSnow();
            assertTrue(normal > 0f && normal < 1f);
            tile.setType(mountains);
            assertTrue(tile.getSnow() > normal);
            tile.setType(desert);
            assertFalse(tile.hasSnow());
            tile.setType(plains);

            winter.setSnowVariation(6);
            float least = 9f, most = -9f;
            for (int t = 2; t <= 200; t += 2) {
                game.setTurn(new Turn(t));
                final float year = winter.getYearSnow(game);
                assertEquals("fixed", year, winter.getYearSnow(game), 0f);
                least = Math.min(least, year);
                most = Math.max(most, year);
            }
            assertTrue(least + " to " + most,
                least >= -6f && least < -4f && most <= 6f && most > 4f);
        } finally {
            winter.setSnowVariation(0);
            winter.setTerrainSnow(mountains, 0);
            winter.setTerrainSnow(desert, 0);
            winter.setSnowLatitude(91);
        }
    }

    /** Snow north in winter, south in summer; the harvest follows on both sides of a turn. */
    public void testSnowAndHarvest() {
        final Game game = getStandardGame();
        final Map map = getTestMap(spec().getTileType("model.tile.plains"), true);
        game.changeMap(map);
        final Colony colony = getStandardColony(3);
        final Tile tile = colony.getTile();
        final GoodsType grain = spec().getGoodsType("model.goods.grain");
        final Season winter = spec().getSeason(Season.Half.WINTER);
        final Modifier half = new Modifier(grain.getId(), -50f,
            Modifier.ModifierType.PERCENTAGE, winter);
        Turn.initialize(1492, 1492, 2, 2);
        winter.addModifier(half);
        winter.setSnowLatitude(40);
        try {
            map.setMinimumLatitude(-60);
            map.setMaximumLatitude(-50);
            game.setTurn(new Turn(1)); // Summer
            assertFalse(tile.hasSnow());
            final int summer = colony.getTotalProductionOf(grain);
            assertTrue(summer > 0);
            game.setTurn(new Turn(2)); // Winter
            assertTrue(tile.hasSnow());
            final int less = colony.getTotalProductionOf(grain);
            assertTrue(less + " of " + summer, less < summer && less >= summer / 2 - 2);
            final int potential = tile.getPotentialProduction(grain, null);
            game.setTurn(new Turn(3)); // Summer
            assertEquals(summer, colony.getTotalProductionOf(grain));
            assertEquals("what the land can yield is no matter of season",
                potential, tile.getPotentialProduction(grain, null));

            map.setMaximumLatitude(60);
            map.setMinimumLatitude(50);
            game.setTurn(new Turn(4));
            assertFalse(tile.hasSnow());
            game.setTurn(new Turn(5)); // Summer in the north
            assertTrue(tile.hasSnow());
            map.setMinimumLatitude(-10);
            map.setMaximumLatitude(10);
            for (int t = 1; t < 5; t++) {
                game.setTurn(new Turn(t));
                assertFalse(tile.hasSnow());
            }
        } finally {
            winter.removeModifier(half);
            winter.setSnowLatitude(91);
        }
    }
}
