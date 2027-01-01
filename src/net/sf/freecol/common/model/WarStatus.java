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

import java.util.Arrays;
import java.util.stream.Collectors;

import net.sf.freecol.common.option.GameOptions;


/**
 * How a War of Independence stands, on a scale from 0 (the crown wins) to
 * 100 (the colonies win), and what adds up to it.
 *
 * Kept by the rebel player.  The server calculates it every turn, as the
 * rebels do not know the strength of the crown, and sends the outcome.
 */
public final class WarStatus {

    /** The numbers, in the order in which they are written. */
    public static enum Field {
        /** The turn in which the war began. */
        START,
        /** The scale itself, and that of the previous turn. */
        INDEX, PREVIOUS,
        /** Consecutive turns past the limits: above 0 for the rebels. */
        STREAK,
        /** The points for each factor. */
        CASUALTIES, OCCUPATION, DURATION, SENTIMENT, AID, TREASURY,
        /** The percentage of the royal army lost. */
        LOST,
        /** The percentage of the people living in occupied colonies. */
        OCCUPIED,
        /** The number of turns the war lasts. */
        TURNS,
        /** The percentage of rebels in the free colonies. */
        REBELS,
        /** The number of regulars the crown can still pay for. */
        CHEST,
        /** Bells rung for the foreign intervention, -1 once it landed. */
        BELLS,
        /** The last turn in which the crown sent reinforcements. */
        REINFORCED,
        /** The last turn in which the player was asked to give up. */
        ASKED,
        /** How many steps of the foreign aid have arrived. */
        AID_STEP
    }

    /**
     * The steps of the foreign aid: gold and arms, warships, an army.
     * Each comes at a percentage of the bells for the intervention, and
     * is worth some points.
     */
    private static final int[] AID_PERCENT = { 10, 30, 100 };
    private static final int[] AID_POINTS = { 0, 3, 6, 10 };
    private static final String[] AID_KEYS = { "supplies", "ships", "army" };

    /** The number of steps before the army lands. */
    public static final int AID_STEPS = AID_PERCENT.length;

    /**
     * How many bells does a step of the foreign aid need?
     *
     * @param step The step, from zero.
     * @param total The bells for the whole intervention.
     * @return The number of bells.
     */
    public static int getAidBells(int step, int total) {
        return (int)((long)total * AID_PERCENT[step] / 100);
    }

    /** Get the part of a message key that names a step of the aid. */
    public static String getAidKey(int step) {
        return AID_KEYS[step];
    }

    /** Where the scale begins. */
    public static final int NEUTRAL = 50;

    /** The turns the scale must stay past a limit to end the war. */
    public static final int PATIENCE = 3;

    /**
     * A long war wears out both sides.  After this many turns the limits
     * move a point towards each other every turn, so that a smaller lead
     * decides the war, until they are this far from the middle.
     */
    public static final int LONG_WAR = 10;
    private static final int LEAST_LEAD = 5;

    /** The turns before a player that fights on is asked again. */
    public static final int ASK_AGAIN = 10;

    /** A war chest for this many regulars makes the crown stand firm. */
    public static final int FULL_CHEST = 7;

    /** The numbers. */
    private final int[] values = new int[Field.values().length];


    /**
     * Begin a war.
     *
     * @param turn The number of the turn in which it begins.
     */
    public WarStatus(int turn) {
        set(Field.START, turn);
        set(Field.INDEX, NEUTRAL);
        set(Field.PREVIOUS, NEUTRAL);
    }

    /**
     * Read the status from a string made by {@link #toString}.
     *
     * @param text The string to read.
     */
    public WarStatus(String text) {
        final String[] parts = text.split(",");
        for (int i = 0; i < Math.min(parts.length, this.values.length); i++) {
            this.values[i] = Integer.parseInt(parts[i].trim());
        }
    }


    public int get(Field field) {
        return this.values[field.ordinal()];
    }

    public void set(Field field, int value) {
        this.values[field.ordinal()] = value;
    }

    /** Has the foreign intervention force landed? */
    public boolean hasAid() {
        return get(Field.BELLS) < 0;
    }

    /** How many steps of the foreign aid have arrived? */
    public int getAidStep() {
        return (hasAid()) ? AID_STEPS
            : clamp(get(Field.AID_STEP), 0, AID_STEPS - 1);
    }

    /**
     * Weigh the factors, after their basic values are set.
     *
     * @param spec The {@code Specification} with the weights and limits.
     */
    public void update(Specification spec) {
        set(Field.CASUALTIES, spec.getInteger(GameOptions.WAR_LOSS_WEIGHT)
            * get(Field.LOST) / 100);
        set(Field.OCCUPATION, -spec.getInteger(GameOptions.WAR_OCCUPATION_WEIGHT)
            * get(Field.OCCUPIED) / 100);
        set(Field.DURATION, clamp((get(Field.TURNS) - LONG_WAR) / 2,
                                  0, 5));
        set(Field.SENTIMENT, clamp((get(Field.REBELS) - 50) / 5, -10, 10));
        set(Field.AID, AID_POINTS[getAidStep()]);
        set(Field.TREASURY, 5 - 15 * clamp(get(Field.CHEST), 0, FULL_CHEST)
            / FULL_CHEST);

        set(Field.PREVIOUS, get(Field.INDEX));
        final int index = clamp(NEUTRAL + get(Field.CASUALTIES)
            + get(Field.OCCUPATION) + get(Field.DURATION)
            + get(Field.SENTIMENT) + get(Field.AID)
            + get(Field.TREASURY), 0, 100);
        set(Field.INDEX, index);
        final int streak = get(Field.STREAK);
        set(Field.STREAK,
            (index >= getVictoryLimit(spec))
                ? Math.max(0, streak) + 1
            : (index <= getDefeatLimit(spec))
                ? Math.min(0, streak) - 1
            : 0);
    }

    /**
     * From where on does the crown give in?
     *
     * @param spec The {@code Specification} with the limits.
     * @return The value on the scale.
     */
    public int getVictoryLimit(Specification spec) {
        final int limit = spec.getInteger(GameOptions.WAR_VICTORY);
        return Math.max(Math.min(limit, NEUTRAL + LEAST_LEAD),
                        limit - getWeariness());
    }

    /**
     * From where on does the rebellion collapse?
     *
     * @param spec The {@code Specification} with the limits.
     * @return The value on the scale.
     */
    public int getDefeatLimit(Specification spec) {
        final int limit = spec.getInteger(GameOptions.WAR_DEFEAT);
        return Math.min(Math.max(limit, NEUTRAL - LEAST_LEAD),
                        limit + getWeariness());
    }

    /** How far have the limits moved? */
    private int getWeariness() {
        return Math.max(0, get(Field.TURNS) - LONG_WAR);
    }

    /**
     * Get the state of the struggle itself, to the eyes of the crown: the
     * scale without its own treasury.
     *
     * @return The value, about from 0 to 100.
     */
    public int getStruggle() {
        return get(Field.INDEX) - get(Field.TREASURY);
    }

    /** Does the crown give in? */
    public boolean isWon() {
        return get(Field.STREAK) >= PATIENCE;
    }

    /** Does the rebellion collapse? */
    public boolean isLost() {
        return get(Field.STREAK) <= -PATIENCE;
    }

    /**
     * Should a player with a collapsing rebellion be asked to give up?
     *
     * @param turn The number of the current turn.
     * @return True if so.
     */
    public boolean shouldAsk(int turn) {
        return isLost() && (get(Field.ASKED) == 0
            || turn >= get(Field.ASKED) + ASK_AGAIN);
    }

    /**
     * Get the message key that describes the situation in words.
     *
     * @param spec The {@code Specification} with the limits.
     * @return The message key.
     */
    public String getDescriptionKey(Specification spec) {
        final int index = get(Field.INDEX);
        return "warStatus.state."
            + ((index >= getVictoryLimit(spec)) ? "won"
                : (index <= getDefeatLimit(spec)) ? "lost"
                : (index >= 70) ? "winning"
                : (index >= 58) ? "ahead"
                : (index > 42) ? "even"
                : (index > 28) ? "behind"
                : "losing");
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return Arrays.stream(this.values).mapToObj(String::valueOf)
            .collect(Collectors.joining(","));
    }
}
