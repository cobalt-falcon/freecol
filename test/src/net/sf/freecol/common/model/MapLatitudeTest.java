/* Copyright (C) 2002-2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.common.model;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

import net.sf.freecol.util.test.FreeColTestCase;


/** The latitudes of maps: the supplied ones must fit their terrain. */
public class MapLatitudeTest extends FreeColTestCase {

    private static final Pattern TILE = Pattern.compile("<tile [^>]*>");

    private static String attribute(String tag, String name) {
        Matcher m = Pattern.compile("\\b" + name + "=\"([^\"]*)\"").matcher(tag);
        return (m.find()) ? m.group(1) : null;
    }

    private static float median(List<Float> all) {
        all.sort(null);
        return all.get(all.size() / 2);
    }

    public void testSuppliedMaps() throws Exception {
        List<Path> maps;
        try (Stream<Path> s = Files.walk(new File("data").toPath())) {
            maps = s.filter(p -> p.toString().endsWith(".fsm")).collect(Collectors.toList());
        }
        assertTrue(maps.size() >= 25);
        for (Path p : maps) {
            final String xml;
            try (ZipFile z = new ZipFile(p.toFile())) {
                xml = new String(z.getInputStream(z.getEntry("savegame.xml"))
                    .readAllBytes(), StandardCharsets.UTF_8);
            }
            final int at = xml.indexOf("<map ");
            final String map = xml.substring(at, xml.indexOf('>', at) + 1);
            final int north = Integer.parseInt(attribute(map, "minimumLatitude")),
                south = Integer.parseInt(attribute(map, "maximumLatitude")),
                height = Integer.parseInt(attribute(map, "height"));
            assertTrue(p + " " + north + " " + south,
                -90 <= north && north < south && south <= 90);
            final List<Float> cold = new ArrayList<>(), hot = new ArrayList<>();
            for (Matcher m = TILE.matcher(xml); m.find();) {
                final String type = attribute(m.group(), "type"), y = attribute(m.group(), "y");
                if (type == null || y == null) continue;
                final float latitude = Math.abs(north + Integer.parseInt(y)
                    * (south - north) / (height - 1f));
                if (type.matches("model.tile.(arctic|tundra)")) cold.add(latitude);
                if (type.matches("model.tile.(tropicalForest|rainForest)")) hot.add(latitude);
            }
            if (cold.size() > 5) assertTrue(p + " cold at " + median(cold), median(cold) > 45);
            if (hot.size() > 5) assertTrue(p + " hot at " + median(hot), median(hot) < 32);
        }
    }

    public void testPreferredRow() {
        final Game game = getStandardGame();
        final Map map = getTestMap(true);
        game.changeMap(map);
        final int last = map.getHeight() - 1;
        final Nation dutch = spec().getNation("model.nation.dutch"),
            spanish = spec().getNation("model.nation.spanish");
        assertEquals(-40, dutch.getPreferredLatitude());
        map.setMinimumLatitude(-40);
        map.setMaximumLatitude(0);
        assertEquals(0, map.getPreferredRow(dutch));
        assertTrue(map.getPreferredRow(spanish) > 0);
        // Not on the map: as if it were the whole world
        map.setMinimumLatitude(10);
        map.setMaximumLatitude(50);
        assertEquals(50 * last / 180, map.getPreferredRow(dutch));
        assertTrue(map.getPreferredRow(spanish) > map.getPreferredRow(dutch));
    }

    public void testScaleKeepsLatitudes() {
        final Game game = getStandardGame();
        final Map map = getTestMap(true);
        game.changeMap(map);
        map.setMinimumLatitude(-37);
        map.setMaximumLatitude(-6);
        final Map scaled = map.scale(map.getWidth() * 2, map.getHeight() * 2);
        assertEquals(-37, scaled.getMinimumLatitude());
        assertEquals(-6, scaled.getMaximumLatitude());
    }
}
