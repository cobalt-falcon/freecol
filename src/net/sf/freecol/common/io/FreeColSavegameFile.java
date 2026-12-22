/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

import static net.sf.freecol.common.util.CollectionUtils.alwaysTrue;
import static net.sf.freecol.common.util.CollectionUtils.makeUnmodifiableList;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.gui.dialog.MapGeneratorOptionsDialog;


/**
 * Represents a FreeCol savegame.
 */
public class FreeColSavegameFile extends FreeColDataFile {

    /** The tag for the version string in the saved game. */
    public static final String VERSION_TAG = "version";

    /** Ruleset ID for maps that omit the specification XML. */
    public static final String MAP_RULESET_TAG = "mapRuleset";

    /** The name of the file that contains the actual savegame. */
    public static final String SAVEGAME_FILE = "savegame.xml";

    /**
     * The name of a properties file that contains information about
     * the saved game, such as the size of the map, the date and time
     * it was started, and so on.  The map size is used in the
     * {@link MapGeneratorOptionsDialog},
     * for example.
     */
    public static final String SAVEGAME_PROPERTIES = "savegame.properties";

    /**
     * The name of the file that contains the
     * {@link net.sf.freecol.client.ClientOptions} saved with the game.
     */
    public static final String CLIENT_OPTIONS = "client-options.xml";

    /**
     * The name of the image file that contains the map thumbnail,
     * i.e. a view of the game map as seen by the owner of the game
     * when saving. The thumbnail image is used by
     * {@link MapGeneratorOptionsDialog}..
     */
    public static final String THUMBNAIL_FILE = "thumbnail.png";

    /** Static argument list for getVersion. */
    private static final List<String> versionList
        = makeUnmodifiableList(VERSION_TAG);


    /**
     * Create a new save game file from a given file.
     *
     * @param file The base {@code File}.
     * @exception IOException if the file can not be read.
     */
    public FreeColSavegameFile(File file) throws IOException {
        super(file);
    }


    /**
     * Peek at the attributes in a saved game.
     *
     * @param attributes A list of attribute names to peek at.
     * @return A list of corresponding attribute values, or null on error.
     * @exception IOException if there is a problem reading the attributes.
     * @exception XMLStreamException on stream error.
     */
    public List<String> peekAttributes(List<String> attributes)
        throws IOException, XMLStreamException {
        try (final FreeColXMLReader xr = this.getSavedGameFreeColXMLReader()) {
            xr.nextTag();
            final List<String> ret = transform(attributes, alwaysTrue(),
                                         a -> xr.getAttribute(a, (String)null));
            return ret;
        }
    }

    /**
     * Get the properties in this save game.
     *
     * @return The {@code Properties} found.
     * @exception IOException if there is a problem reading the properties.
     */
    public Properties getProperties() throws IOException {
        Properties properties = new Properties();
        try (InputStream in = getInputStream(SAVEGAME_PROPERTIES)) {
            properties.load(in);
        }
        return properties;
    }

    public List<FreeColModFile> getRequiredMods() throws IOException, XMLStreamException {
        List<String> values = peekAttributes(List.of(ModManifest.ATTRIBUTE));
        return ModManifest.resolve(values == null ? null : values.get(0));
    }

    /** The setup information already present in a map archive. */
    public static final class MapSetup {
        public final String rules;
        public final java.util.Set<String> europeanStarts;
        public final java.util.Set<String> nativeNations;

        private MapSetup(String rules, java.util.Set<String> starts, java.util.Set<String> natives) {
            this.rules = rules;
            this.europeanStarts = java.util.Set.copyOf(starts);
            this.nativeNations = java.util.Set.copyOf(natives);
        }
    }

    /** Read actual areas and settlement owners without creating game objects. */
    public MapSetup readMapSetup() throws IOException, XMLStreamException {
        String rules = null;
        java.util.Set<String> starts = new java.util.HashSet<>();
        java.util.Set<String> owners = new java.util.HashSet<>();
        java.util.Map<String, String> playerNations = new java.util.HashMap<>();
        java.util.Deque<String> parents = new java.util.ArrayDeque<>();
        String areaId = null;
        String prefix = net.sf.freecol.common.model.Area.PREFIX_PLAYER_STARTING_POSITION;
        try (FreeColXMLReader xr = getSavedGameFreeColXMLReader()) {
            while (xr.hasNext()) {
                int event = xr.next();
                if (event == javax.xml.stream.XMLStreamConstants.END_ELEMENT) {
                    if ("area".equals(parents.pop())) areaId = null;
                    continue;
                }
                if (event != javax.xml.stream.XMLStreamConstants.START_ELEMENT) continue;
                String tag = xr.getLocalName();
                String parent = parents.peek();
                if (parents.isEmpty()) {
                    rules = xr.getAttribute(MAP_RULESET_TAG, (String) null);
                } else if ("game".equals(parent) && "freecol-specification".equals(tag)) {
                    rules = xr.readId();
                } else if ("game".equals(parent) && "player".equals(tag)) {
                    if (!xr.getAttribute("dead", false)) {
                        playerNations.put(xr.readId(), xr.getAttribute("nationId", (String) null));
                    }
                } else if ("area".equals(tag)) {
                    areaId = xr.readId();
                } else if ("tileReference".equals(tag) && "area".equals(parent)
                        && areaId != null && areaId.startsWith(prefix)) {
                    starts.add(areaId.substring(prefix.length()));
                } else if ("tile".equals(parent) && "indianSettlement".equals(tag)) {
                    owners.add(xr.getAttribute("owner", (String) null));
                }
                parents.push(tag);
            }
        }
        java.util.Set<String> natives = new java.util.HashSet<>();
        for (String owner : owners) {
            String nation = playerNations.get(owner);
            if (nation != null) natives.add(nation);
        }
        return new MapSetup(rules, starts, natives);
    }

    /** A map is read with the caller's rules; installed alone is not active. */
    public void requireActiveMods(net.sf.freecol.common.model.Specification specification)
        throws IOException, XMLStreamException {
        String manifest = specification.getModManifest();
        List<String> active = (manifest == null || manifest.isEmpty())
            ? List.of() : java.util.Arrays.asList(manifest.split(","));
        for (FreeColModFile mod : getRequiredMods()) {
            if (!active.contains(mod.getId() + "@" + mod.getVersion())) {
                throw new IOException(net.sf.freecol.common.i18n.Messages.message(
                    net.sf.freecol.common.model.StringTemplate.template("mapGeneratorOptionsDialog.activateMod")
                        .addName("%map%", new File(getPath()).getName())
                        .addName("%mod%", mod.getDisplayName() + " (" + mod.getVersion() + ")")));
            }
        }
    }
        
    /**
     * Gets the save game version from this saved game.
     *
     * @return The saved game version, or negative on error.
     * @exception IOException if there is a problem reading the attributes.
     * @exception XMLStreamException on stream error.
     */
    public int getSavegameVersion() throws IOException, XMLStreamException {
        List<String> v = this.peekAttributes(versionList);
        int ret = -1;
        if (v != null && v.size() == 1) {
            try {
                ret = Integer.parseInt(v.get(0));
            } catch (NumberFormatException nfe) {}
        }
        return ret;
    }

    /**
     * Gets the input stream to the saved game data.
     *
     * Only still needed by the validator.
     *
     * @return An {@code InputStream} to the save game file within
     *     this data file.
     * @exception IOException if there is a problem opening the input stream.
     */
    public BufferedInputStream getSavegameInputStream() throws IOException {
        return getInputStream(SAVEGAME_FILE);
    }

    /**
     * Gets the input stream to the thumbnail file.
     *
     * @return An {@code InputStream} to the thumbnail file within
     *      this data file.
     * @exception IOException if there is a problem opening the input stream.
     */
    public BufferedInputStream getThumbnailInputStream() throws IOException {
        return getInputStream(THUMBNAIL_FILE);
    }

    /**
     * Get a reader for the client options data.
     *
     * @return A reader for the file "client-options.xml" within this file.
     * @exception IOException if there is a problem opening the input stream.
     * @exception XMLStreamException if there is a problem creating the reader.
     */
    public FreeColXMLReader getClientOptionsFreeColXMLReader()
        throws IOException, XMLStreamException {
        return new FreeColXMLReader(getInputStream(CLIENT_OPTIONS));
    }

    /**
     * Get a reader for the saved game data.
     *
     * @return A reader for the file "savegame.xml" within this file.
     * @exception IOException if there is a problem opening the input stream.
     * @exception XMLStreamException if there is a problem creating the reader.
     */
    public FreeColXMLReader getSavedGameFreeColXMLReader()
        throws IOException, XMLStreamException {
        return new FreeColXMLReader(getInputStream(SAVEGAME_FILE));
    }
}
