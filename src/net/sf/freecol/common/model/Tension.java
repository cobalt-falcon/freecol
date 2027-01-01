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

import net.sf.freecol.common.i18n.Messages;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.StringUtils.*;


/**
 * A measure of the tension between nations.
 */
public class Tension implements Named {

    // Minimum possible tension value.
    public static final int TENSION_MIN = 0;
    // Maximum possible tension value.
    public static final int TENSION_MAX = Level.HATEFUL.limit + 100;
    // Hysteresis value
    public static final int DELTA = 10;
    // Unit destroyed, etc
    public static final int TENSION_ADD_MINOR = 100;
    // Unit destroyed in a Settlement, etc
    public static final int TENSION_ADD_NORMAL = 200;
    // Unit destroyed in a capital, etc
    public static final int TENSION_ADD_MAJOR = 300;
    // Grab land without paying
    public static final int TENSION_ADD_LAND_TAKEN = 200;
    // Unit destroyed
    public static final int TENSION_ADD_UNIT_DESTROYED = 400;
    // Settlement attacked
    public static final int TENSION_ADD_SETTLEMENT_ATTACKED = 500;
    // Capital attacked
    public static final int TENSION_ADD_CAPITAL_ATTACKED = 600;
    // War inciter
    public static final int TENSION_ADD_WAR_INCITER = 250;
    // A paid or favoured war declaration was agreed: goodwill between
    // the one who asked and the one who declared.
    public static final int INCITE_ACCEPTED_GOODWILL = -150;
    // A request for a paid or favoured war declaration was refused:
    // badwill of the one who asked towards the one who refused, and
    // a little the other way.
    public static final int INCITE_REFUSED_BADWILL = 150;
    public static final int INCITE_REFUSED_BADWILL_OTHER = 50;
    // Breaking an alliance by declaring war on the ally: on top of the
    // war itself for the betrayed ally, and for every other nation with
    // a treaty with the one who broke it.
    public static final int BREAK_ALLIANCE_BETRAYED = 300;
    public static final int BREAK_ALLIANCE_WITNESS = 100;

    /** Breaking a border agreement: the other side, natives that hear of it. */
    public static final int BREAK_BORDER = 200;
    public static final int BREAK_BORDER_WITNESS = 50;

    /** Goodwill on both sides when a trade agreement is made. */
    public static final int TRADE_AGREEMENT_GOODWILL = -50;

    /** Badwill of the other side when a trade agreement is ended. */
    public static final int TRADE_AGREEMENT_ENDED = 50;

    /** Most goodwill a gift between colonial players can buy. */
    public static final int GIFT_GOODWILL_MAX = 100;

    // Tension modifiers
    public static final int CONTACT_MODIFIER = 0;
    public static final int ALLIANCE_MODIFIER = -500;
    public static final int DROP_ALLIANCE_MODIFIER = 200;
    public static final int PEACE_TREATY_MODIFIER = -250;
    public static final int CEASE_FIRE_MODIFIER = -250;
    public static final int WAR_MODIFIER = Level.HATEFUL.limit;
    public static final int RESUME_WAR_MODIFIER = 750; // War from cease fire

    /** 
     * Constants for describing alarm levels.
     */
    public static enum Level { 
        HAPPY(100),
        CONTENT(600), 
        DISPLEASED(700),
        ANGRY(800), 
        HATEFUL(1000);

        private final int limit;

        Level(int limit) {
            this.limit = limit;
        }

        public int getLimit() {
            return limit;
        }

        /**
         * Get a message key for the level.
         *
         * @return A message key.
         */
        public String getKey() {
            return getEnumKey(this);
        }
    }
    
    /**
     * The attitude of natives towards a player runs over the same range,
     * but its levels are elsewhere: they are sooner displeased.  These
     * are the points where it meets the scale used here.
     */
    private static final int[]
        ATTITUDE = { 0, 100, 250, 500, 700, 1000, 1100 },
        SCALE = { 0, 100, 600, 700, 800, 1000, 1100 };

    /** How low what they hold against a player must be to end a war. */
    public static final int CEASE_FIRE_GRUDGE = 590, PEACE_GRUDGE = 90;

    /**
     * Convert the attitude of natives to this scale, so that all that
     * works with levels need not know the difference.
     *
     * @param attitude The attitude, 0 to 1100.
     * @return The tension with the matching level.
     */
    public static int fromAttitude(int attitude) {
        return convert(attitude, ATTITUDE, SCALE);
    }

    /**
     * The other way around, see {@link #fromAttitude}.
     *
     * @param tension The tension.
     * @return The attitude of natives.
     */
    public static int toAttitude(int tension) {
        return convert(tension, SCALE, ATTITUDE);
    }

    private static int convert(int value, int[] from, int[] to) {
        for (int i = 1; i < from.length; i++) {
            if (value > from[i]) continue;
            final int more = Math.max(0, value - from[i-1]);
            return to[i-1] + (int)Math.ceil((double)more
                * (to[i] - to[i-1]) / (from[i] - from[i-1]));
        }
        return to[to.length - 1];
    }

    private int value;


    /**
     * Create the default tension.
     */
    public Tension() {
        setValue(Level.HAPPY.getLimit());
    }

    /**
     * Create tension at a specified level.
     *
     * @param newTension The level of tension.
     */
    public Tension(int newTension) {
        setValue(newTension);
    }


    /**
     * Get the current tension value.
     *
     * @return The value of this {@code Tension}.
     */
    public final int getValue() {
        return this.value;
    }

    /**
     * Sets the current tension value.
     *
     * @param newValue The new value of the tension.
     */
    public final void setValue(int newValue) {
        if (newValue < TENSION_MIN) {
            value = TENSION_MIN;
        } else if (newValue > TENSION_MAX) {
            value = TENSION_MAX;
        } else {
            value = newValue;
        }
    }

    /**
     * Get the current tension level.
     *
     * @return The current level.
     */
    public final Level getLevel() {
        return find(Level.values(), level -> value <= level.getLimit(),
                    Level.HATEFUL);
    }

    /**
     * Modify the tension by the given amount.
     *
     * @param newTension The amount to modify tension by.
     */
    public final void modify(int newTension) {
        setValue(value + newTension);
    }

    /**
     * Get the stem key.
     *
     * @return The tension stem key.
     */
    public String getKey() {
        return "tension." + getLevel().getKey();
    }

    // Implement Named

    /**
     * {@inheritDoc}
     */
    public String getNameKey() {
        return Messages.nameKey("model." + getKey());
    }
    

    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o instanceof Tension) {
            Tension other = (Tension)o;
            return this.value == other.value;
        }
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = super.hashCode();
        hash = 31 * hash + this.value;
        return hash;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return getLevel().toString();
    }    
}
