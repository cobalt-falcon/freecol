/**
 *  Copyright (C) 2002-2026   The FreeCol Team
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

package net.sf.freecol.common.model;

import java.util.Map;
import java.util.TreeMap;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * What a time of the year does: where snow lies, and with its modifiers
 * what the land yields.  Read from rules/season/*.xml.
 */
public class Season extends FreeColSpecObjectType {

    public static final String TAG = "season";

    /** The two seasons, in the order of the year. */
    public static enum Half {
        SUMMER, WINTER;

        /**
         * The identifier of the rules for this season.
         *
         * @return The identifier.
         */
        public String getId() {
            return "model.season." + name().toLowerCase(java.util.Locale.ROOT);
        }

        /**
         * The message key for the name.
         *
         * @return The key.
         */
        public String getNameKey() {
            return getId() + ".name";
        }

        /**
         * The season on the other side of the equator.
         *
         * @return The opposite {@code Half}.
         */
        public Half opposite() {
            return (this == SUMMER) ? WINTER : SUMMER;
        }

        /**
         * The season of a turn: summer in the first half of the year,
         * winter in the second.
         *
         * @param index The index of the turn in the year.
         * @param perYear The number of turns in the year, normally one
         *     or two (more only in a save with such rules).
         * @return The {@code Half}, or null when there is but one turn.
         */
        public static Half of(int index, int perYear) {
            return (index < 0 || perYear < 2 || index >= perYear) ? null
                : (2 * index < perYear) ? SUMMER : WINTER;
        }
    }

    /** The latitude (either side) from which snow lies, over 90 is never. */
    private int snowLatitude = 91;

    /** Degrees over which the snow thins out. */
    private int snowEdge = DEFAULT_EDGE;

    /** Degrees the snow may come nearer or stay away from year to year. */
    private int snowVariation = 0;

    /** The colour of the snow. */
    private int snowColor = DEFAULT_COLOR;

    /** How much the snow hides of the ground, in percent. */
    private int snowOpacity = DEFAULT_OPACITY;

    /**
     * Terrain with more or less snow: by tile type identifier, the
     * degrees it seems to lie nearer to the pole.
     */
    private final Map<String, Integer> terrainSnow = new TreeMap<>();

    /** The latitude (either side) from which the modifiers apply. */
    private int minimumLatitude = 0;


    /**
     * Create a new season.
     *
     * @param id The object identifier.
     * @param specification The {@code Specification} to refer to.
     */
    public Season(String id, Specification specification) {
        super(id, specification);
    }


    /**
     * Get the latitude from which snow lies.
     *
     * @return The latitude, over 90 is never.
     */
    public final int getSnowLatitude() {
        return this.snowLatitude;
    }

    /**
     * Set the latitude from which snow lies.
     *
     * @param snowLatitude The new latitude, over 90 is never.
     */
    protected final void setSnowLatitude(int snowLatitude) {
        this.snowLatitude = snowLatitude;
    }

    /**
     * Get the latitude from which the modifiers apply.
     *
     * @return The latitude.
     */
    public final int getMinimumLatitude() {
        return this.minimumLatitude;
    }

    /**
     * Get the colour of the snow.
     *
     * @return The colour as 0xRRGGBB.
     */
    public final int getSnowColor() {
        return this.snowColor;
    }

    /**
     * Get how much the snow hides of the ground.
     *
     * @return The share, from 0 to 1.
     */
    public final float getSnowOpacity() {
        return Math.max(0, Math.min(100, this.snowOpacity)) / 100f;
    }

    /**
     * Set how much the snow differs from year to year.
     *
     * @param snowVariation The most degrees it moves either way.
     */
    protected final void setSnowVariation(int snowVariation) {
        this.snowVariation = snowVariation;
    }

    /**
     * Get how much more snow a kind of terrain has.
     *
     * @param type The {@code TileType}, may be null.
     * @return The degrees it seems to lie nearer to the pole.
     */
    public final int getTerrainSnow(TileType type) {
        return (type == null) ? 0
            : this.terrainSnow.getOrDefault(type.getId(), 0);
    }

    /**
     * Set how much more snow a kind of terrain has.
     *
     * @param type The {@code TileType}.
     * @param degrees The degrees it seems to lie nearer to the pole.
     */
    protected final void setTerrainSnow(TileType type, int degrees) {
        this.terrainSnow.put(type.getId(), degrees);
    }

    /**
     * How much more snow there is this year than in a normal one.  The
     * same all year and after loading, but different in another game.
     *
     * @param game The {@code Game}.
     * @return The degrees the snow comes nearer to the equator, negative
     *     in a mild year.
     */
    public final float getYearSnow(Game game) {
        if (this.snowVariation <= 0 || game.getTurn() == null) return 0f;
        long n = game.getUUID().getMostSignificantBits()
            ^ game.getTurn().getYear() * 0x9E3779B97F4A7C15L;
        n = (n ^ (n >>> 30)) * 0xBF58476D1CE4E5B9L;
        n = (n ^ (n >>> 27)) * 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return this.snowVariation * ((n & 0xffff) / 32767.5f - 1f);
    }

    /**
     * How deep the snow lies at a latitude: thin at the edge, full some
     * way further to the pole.
     *
     * @param latitude The latitude, either side of the equator.
     * @param more The degrees to count extra, for terrain and year.
     * @return A depth from 0 (none) to 1.
     */
    public final float getSnow(float latitude, float more) {
        if (this.snowLatitude > 90) return 0f;
        final float edge = Math.max(1, this.snowEdge),
            beyond = Math.abs(latitude) + more - this.snowLatitude;
        return Math.max(0f, Math.min(1f, (beyond + edge) / (3f * edge)));
    }

    private static final int DEFAULT_EDGE = 5;
    private static final int DEFAULT_COLOR = 0xf2f8ff;
    private static final int DEFAULT_OPACITY = 90;


    // Override FreeColObject

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        Season o = copyInCast(other, Season.class);
        if (o == null || !super.copyIn(o)) return false;
        this.snowLatitude = o.getSnowLatitude();
        this.snowEdge = o.snowEdge;
        this.snowVariation = o.snowVariation;
        this.snowColor = o.snowColor;
        this.snowOpacity = o.snowOpacity;
        this.terrainSnow.clear();
        this.terrainSnow.putAll(o.terrainSnow);
        this.minimumLatitude = o.getMinimumLatitude();
        return true;
    }


    // Serialization

    private static final String MINIMUM_LATITUDE_TAG = "minimum-latitude";
    private static final String SNOW_COLOR_TAG = "snow-color";
    private static final String SNOW_EDGE_TAG = "snow-edge";
    private static final String SNOW_LATITUDE_TAG = "snow-latitude";
    private static final String SNOW_OPACITY_TAG = "snow-opacity";
    private static final String SNOW_TAG = "snow";
    private static final String SNOW_VARIATION_TAG = "snow-variation";
    private static final String TERRAIN_TAG = "terrain";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(SNOW_LATITUDE_TAG, this.snowLatitude);

        xw.writeAttribute(SNOW_EDGE_TAG, this.snowEdge);

        xw.writeAttribute(SNOW_VARIATION_TAG, this.snowVariation);

        xw.writeAttribute(SNOW_COLOR_TAG, String.format("%06x", this.snowColor));

        xw.writeAttribute(SNOW_OPACITY_TAG, this.snowOpacity);

        xw.writeAttribute(MINIMUM_LATITUDE_TAG, this.minimumLatitude);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.snowLatitude = xr.getAttribute(SNOW_LATITUDE_TAG, 91);

        this.snowEdge = xr.getAttribute(SNOW_EDGE_TAG, DEFAULT_EDGE);

        this.snowVariation = xr.getAttribute(SNOW_VARIATION_TAG, 0);

        final String color = xr.getAttribute(SNOW_COLOR_TAG, (String)null);
        try {
            this.snowColor = (color == null) ? DEFAULT_COLOR
                : Integer.parseInt(color, 16) & 0xffffff;
        } catch (NumberFormatException nfe) {
            throw new XMLStreamException("Bad " + SNOW_COLOR_TAG + ": " + color, nfe);
        }

        this.snowOpacity = xr.getAttribute(SNOW_OPACITY_TAG, DEFAULT_OPACITY);

        this.minimumLatitude = xr.getAttribute(MINIMUM_LATITUDE_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeChildren(xw);

        for (Map.Entry<String, Integer> e : this.terrainSnow.entrySet()) {
            xw.writeStartElement(TERRAIN_TAG);
            xw.writeAttribute(ID_ATTRIBUTE_TAG, e.getKey());
            xw.writeAttribute(SNOW_TAG, e.getValue());
            xw.writeEndElement();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void clearContainers(FreeColXMLReader xr) throws XMLStreamException {
        super.clearContainers(xr);

        this.terrainSnow.clear();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChild(FreeColXMLReader xr) throws XMLStreamException {
        if (TERRAIN_TAG.equals(xr.getLocalName())) {
            this.terrainSnow.put(xr.readId(), xr.getAttribute(SNOW_TAG, 0));
            xr.closeTag(TERRAIN_TAG);
        } else {
            super.readChild(xr);
        }
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }
}
