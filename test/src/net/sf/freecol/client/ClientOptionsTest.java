/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.util.test.FreeColTestCase;


/** Loading the options of the player. */
public class ClientOptionsTest extends FreeColTestCase {

    private static ClientOptions load(File user) {
        ClientOptions ret = new ClientOptions();
        ret.load(FreeColDirectories.getBaseClientOptionsFile());
        assertTrue(ret.load(user));
        ret.fixClientOptions();
        return ret;
    }

    /** A group of an older version does not overrule the visible options. */
    public void testObsoleteGroup() throws Exception {
        final String labels = "<selectOption id=\"" + ClientOptions.DISPLAY_COLONY_LABELS
            + "\" value=\"%d\" localizedLabels=\"true\">"
            + "<selectValue label=\"clientOptions.gui.displayColonyLabels.none\" value=\"0\"/>"
            + "<selectValue label=\"clientOptions.gui.displayColonyLabels.classic\" value=\"1\"/>"
            + "<selectValue label=\"clientOptions.gui.displayColonyLabels.modern\" value=\"2\"/>"
            + "</selectOption>";
        final String borders = "<booleanOption id=\"" + ClientOptions.DISPLAY_BORDERS
            + "\" value=\"%s\"/>";
        final File file = File.createTempFile("options", ".xml");
        try {
            Files.write(file.toPath(), ("<clientOptions id=\"clientOptions\">"
                + "<optionGroup id=\"clientOptions.interface\"><optionGroup id=\"clientOptions.interface.mapView\">"
                + String.format(labels, ClientOptions.COLONY_LABELS_MODERN)
                + String.format(borders, "false") + "</optionGroup></optionGroup>"
                + "<optionGroup id=\"clientOptions.gui\">"
                + String.format(labels, 0)
                + String.format(borders, "true") + "</optionGroup>"
                + "</clientOptions>").getBytes(StandardCharsets.UTF_8));
            ClientOptions options = load(file);
            assertEquals("Chosen by the player", ClientOptions.COLONY_LABELS_MODERN,
                options.getInteger(ClientOptions.DISPLAY_COLONY_LABELS));
            assertTrue("Only in the old group", options.getBoolean(ClientOptions.DISPLAY_BORDERS));
            assertNull("The old group is gone", options.getOption("clientOptions.gui"));

            // A later choice stays after saving and loading
            options.setInteger(ClientOptions.DISPLAY_COLONY_LABELS, ClientOptions.COLONY_LABELS_CLASSIC);
            options.setBoolean(ClientOptions.DISPLAY_BORDERS, false);
            assertTrue(options.save(file, null, true));
            options = load(file);
            assertEquals(ClientOptions.COLONY_LABELS_CLASSIC,
                options.getInteger(ClientOptions.DISPLAY_COLONY_LABELS));
            assertFalse(options.getBoolean(ClientOptions.DISPLAY_BORDERS));

            // The former "none", and nonsense, become classic
            for (int bad : new int[] { 0, 99 }) {
                Files.write(file.toPath(), ("<clientOptions id=\"clientOptions\">"
                    + "<optionGroup id=\"clientOptions.interface\"><optionGroup id=\"clientOptions.interface.mapView\">"
                    + String.format(labels, bad) + "</optionGroup></optionGroup>"
                    + "</clientOptions>").getBytes(StandardCharsets.UTF_8));
                assertEquals("From " + bad, ClientOptions.COLONY_LABELS_CLASSIC,
                    load(file).getInteger(ClientOptions.DISPLAY_COLONY_LABELS));
            }
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }

    /** The autosave period was a free number, now one of a few choices. */
    public void testAutosavePeriod() throws Exception {
        final File file = File.createTempFile("options", ".xml");
        final int[][] oldAndNew = { { 1, 1 }, { 10, 10 }, { 0, 0 }, { 7, 1 }, { 100, 1 } };
        try {
            for (String tag : new String[] { "integerOption", "rangeOption" }) {
                for (int[] p : oldAndNew) {
                    final String inner = ("rangeOption".equals(tag))
                        ? "<rangeValue label=\"a\" value=\"1\"/><rangeValue label=\"b\" value=\"10\"/>"
                            + "<rangeValue label=\"c\" value=\"0\"/>" : "";
                    Files.write(file.toPath(), ("<clientOptions id=\"clientOptions\">"
                        + "<optionGroup id=\"clientOptions.savegames\"><" + tag
                        + " id=\"" + ClientOptions.AUTOSAVE_PERIOD + "\" value=\"" + p[0] + "\">"
                        + inner + "</" + tag + "></optionGroup></clientOptions>")
                        .getBytes(StandardCharsets.UTF_8));
                    ClientOptions options = load(file);
                    assertEquals(tag + " " + p[0], p[1], options.getRange(ClientOptions.AUTOSAVE_PERIOD));
                    assertTrue(options.save(file, null, true));
                    assertEquals("Saved " + p[0], p[1], load(file).getRange(ClientOptions.AUTOSAVE_PERIOD));
                }
            }
            // Not set: every turn
            Files.write(file.toPath(), "<clientOptions id=\"clientOptions\"/>"
                .getBytes(StandardCharsets.UTF_8));
            assertEquals(1, load(file).getRange(ClientOptions.AUTOSAVE_PERIOD));
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
