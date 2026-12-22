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

package net.sf.freecol.common.model;

import java.util.function.Function;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * The permanent character of a colonial nation when played by the AI:
 * six preferences from 1 (very low) to 5 (very high), 3 is neutral.
 * A nation without a profile keeps the AI behaviour of its nation type.
 * Immutable.
 */
public final class AIProfile {

    private static final Logger logger = Logger.getLogger(AIProfile.class.getName());

    public static final int MINIMUM = 1, NEUTRAL = 3, MAXIMUM = 5;

    /** The preferences, as the xml attributes of a nation. */
    private static final String[] ATTRIBUTES = {
        "ai-expansion", "ai-development", "ai-commerce",
        "ai-naval", "ai-aggression", "ai-cooperation"
    };

    /** The preferences, as the keys in rules/nations/*.properties. */
    private static final String[] KEYS = {
        "aiExpansion", "aiDevelopment", "aiCommerce",
        "aiNaval", "aiAggression", "aiCooperation"
    };

    /** The configured values in the order above, zero if not set. */
    private final int[] values;


    private AIProfile(int[] values) {
        this.values = values;
    }

    /**
     * Read a profile from the xml attributes of a nation.
     *
     * @param lookup Gets an attribute value, null if absent.
     * @return The profile, or null if no preference is present.
     */
    public static AIProfile fromAttributes(Function<String, String> lookup) {
        return read(ATTRIBUTES, lookup, null);
    }

    /**
     * Read a profile from nation settings.  Absent keys keep the value
     * of the existing profile, a blank value removes it.
     *
     * @param lookup Gets a setting, null if absent.
     * @param old The existing profile, may be null.
     * @return The profile, or null if no preference is left.
     */
    public static AIProfile fromSettings(Function<String, String> lookup,
                                         AIProfile old) {
        return read(KEYS, lookup, old);
    }

    private static AIProfile read(String[] names, Function<String, String> lookup,
                                  AIProfile old) {
        int[] values = (old == null) ? new int[names.length] : old.values.clone();
        boolean present = false;
        for (int i = 0; i < names.length; i++) {
            String v = lookup.apply(names[i]);
            if (v != null) values[i] = (v.isBlank()) ? 0 : parse(names[i], v.trim());
            present |= values[i] != 0;
        }
        return (present) ? new AIProfile(values) : null;
    }

    private static int parse(String name, String v) {
        try {
            int value = Integer.parseInt(v);
            if (value >= MINIMUM && value <= MAXIMUM) return value;
        } catch (NumberFormatException nfe) {} // Fall through to the warning
        logger.warning("Invalid " + name + " (1-5): " + v + ", using " + NEUTRAL);
        return NEUTRAL;
    }

    /**
     * Write the configured preferences as attributes.
     *
     * @param xw The {@code FreeColXMLWriter} to write to.
     * @exception XMLStreamException if there is a problem writing.
     */
    void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        for (int i = 0; i < values.length; i++) {
            if (values[i] != 0) xw.writeAttribute(ATTRIBUTES[i], values[i]);
        }
    }

    private int get(int i) {
        return (values[i] == 0) ? NEUTRAL : values[i];
    }

    /** @return The preference for founding new colonies. */
    public int getExpansion() { return get(0); }

    /** @return The preference for developing existing colonies. */
    public int getDevelopment() { return get(1); }

    /** @return The preference for trade and commercial production. */
    public int getCommerce() { return get(2); }

    /** @return The preference for maritime investment. */
    public int getNaval() { return get(3); }

    /** @return The readiness to take the military offensive. */
    public int getAggression() { return get(4); }

    /** @return The readiness for peaceful cooperation and diplomacy. */
    public int getCooperation() { return get(5); }

    /**
     * Convert a preference to a multiplier: 0.70, 0.85, 1.00, 1.15, 1.30.
     *
     * @param value The preference.
     * @return The multiplier, exactly 1.0 for a neutral preference.
     */
    public static double getPreferenceMultiplier(int value) {
        return 1.0 + (value - NEUTRAL) * 0.15;
    }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return "expansion=" + getExpansion() + " development=" + getDevelopment()
            + " commerce=" + getCommerce() + " naval=" + getNaval()
            + " aggression=" + getAggression() + " cooperation=" + getCooperation();
    }
}
