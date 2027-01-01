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
import net.sf.freecol.common.i18n.NameCache;
import static net.sf.freecol.common.model.Constants.*;


/**
 * Represents a given turn in the game.
 */
public class Turn {

    /** The starting year (1492 in Col1). */
    private static int startingYear = 1492;

    /** The year where the seasons split (1600 in Col1). */
    private static int seasonYear = 1600;

    /** The number of turns per year from the season year on. */
    private static int seasonNumber = 2;

    /** The number of turns per year before the season year. */
    private static int earlySeasonNumber = 1;


    /** The numerical value of the Turn, never less than one. */
    private int turn = 1;


    /**
     * Creates a new {@code Turn} instance.
     *
     * @param turn The numeric value of the turn.
     */
    public Turn(int turn) {
        this.turn = turn;
    }


    /**
     * Initialize the fundamental Turn year constants, with one turn per
     * year before the season year.
     *
     * @param newStartingYear The starting year for the game.
     * @param newSeasonYear The year at which the seasons split.
     * @param newSeasonNumber The number of seasons in the year.
     */
    public static synchronized void initialize(int newStartingYear,
                                               int newSeasonYear,
                                               int newSeasonNumber) {
        initialize(newStartingYear, newSeasonYear, newSeasonNumber, 1);
    }

    /**
     * Initialize the fundamental Turn year constants.  Called from
     * the spec cleanup when the values are available and checked.
     *
     * @param newStartingYear The starting year for the game.
     * @param newSeasonYear The year at which the number of turns per
     *     year changes.
     * @param newSeasonNumber The number of turns per year from then on.
     * @param newEarlySeasonNumber The number of turns per year before.
     */
    public static synchronized void initialize(int newStartingYear,
                                               int newSeasonYear,
                                               int newSeasonNumber,
                                               int newEarlySeasonNumber) {
        startingYear = newStartingYear;
        seasonYear = newSeasonYear;
        seasonNumber = Math.max(1, newSeasonNumber);
        earlySeasonNumber = Math.max(1, newEarlySeasonNumber);
    }

    /**
     * Gets the number of turns per year before the season year.
     *
     * @return The number of turns per year at the start.
     */
    public static final synchronized int getEarlySeasonNumber() {
        return earlySeasonNumber;
    }

    /**
     * Gets the number of turns in a year.
     *
     * @param year The year.
     * @return The number of turns in that year.
     */
    public static final synchronized int getTurnsInYear(int year) {
        return (year < seasonYear) ? earlySeasonNumber : seasonNumber;
    }

    /**
     * Gets the number of turns before the season year, zero if the game
     * starts later than that.
     */
    private static synchronized int getEarlyTurns() {
        return Math.max(0, seasonYear - startingYear) * earlySeasonNumber;
    }

    /**
     * Gets the starting year.
     *
     * @return The numeric value of the starting year.
     */
    public static final synchronized int getStartingYear() {
        return startingYear;
    }

    /**
     * Gets the season year (the year the seasons split).
     *
     * @return The numeric value of the season year.
     */
    public static final synchronized int getSeasonYear() {
        return seasonYear;
    }

    /**
     * Gets the number of seasons.
     *
     * @return The number of seasons.
     */
    public static final synchronized int getSeasonNumber() {
        return seasonNumber;
    }

    /**
     * Converts a year to a turn number.
     *
     * @param year The year to convert.
     * @return The integer value of the corresponding turn.
     */
    public static int yearToTurn(int year) {
        return yearToTurn(year, 0);
    }

    /**
     * Converts an integer year and specified season to a turn-integer-value.
     *
     * Public for the test suite.
     *
     * @param year The year to convert.
     * @param season The season index.
     * @return The integer value of the corresponding turn.
     */
    public static int yearToTurn(int year, int season) {
        final int startingYear = getStartingYear();
        if (year < startingYear) return 1;
        final int seasonYear = getSeasonYear();
        return (year < seasonYear)
            ? 1 + (year - startingYear) * getEarlySeasonNumber()
                + Math.min(season, getEarlySeasonNumber() - 1)
            : 1 + getEarlyTurns()
                + (year - Math.max(startingYear, seasonYear)) * getSeasonNumber()
                + Math.min(season, getSeasonNumber() - 1);
    }

    /**
     * Get the next turn, with a turn number one greater.
     *
     * @return The new {@code Turn}.
     */
    public Turn next() {
        return new Turn(turn + 1);
    }

    /**
     * Gets the turn number.
     *
     * @return The number of turns.
     */
    public int getNumber() {
        return turn;
    }

    /**
     * Gets the year this turn is in.
     *
     * @return The calculated year based on the turn number.
     */
    public int getYear() {
        return getTurnYear(turn);
    }

    /**
     * Gets the year the given turn is in.
     *
     * Public for the test suite.
     *
     * @param turn The turn number to get the year for.
     * @return The calculated year based on the turn number.
     */
    public static int getTurnYear(int turn) {
        final int n = turn - 1, early = getEarlyTurns();
        return (n < early) ? getStartingYear() + n / getEarlySeasonNumber()
            : Math.max(getStartingYear(), getSeasonYear())
                + (n - early) / getSeasonNumber();
    }

    /**
     * Gets the season index of the given turn number.
     *
     * Public for the test suite.
     *
     * @param turn The turn number to calculate from.
     * @return The season index corresponding to the turn number or negative
     *     when that year has only one turn.
     */
    public static int getTurnSeason(int turn) {
        final int n = turn - 1, early = getEarlyTurns();
        final int perYear = (n < early) ? getEarlySeasonNumber()
            : getSeasonNumber();
        return (perYear <= 1) ? -1
            : (n < early) ? n % perYear : (n - early) % perYear;
    }

    /**
     * Gets the season index of this turn.
     *
     * @return The season index corresponding to the current turn
     *     number, or negative when the year has only one turn.
     */
    public int getSeason() {
        return getTurnSeason(turn);
    }

    /**
     * Gets the time of the year of this turn, in the northern hemisphere.
     *
     * @return The {@code Season.Half}, or null when the year has only
     *     one turn.
     */
    public Season.Half getHalf() {
        return Season.Half.of(getSeason(), getTurnsInYear(getYear()));
    }

    /**
     * Gets a localization template for this turn.
     *
     * @return A {@code StringTemplate} describing the turn.
     */
    public StringTemplate getLabel() {
        return getTurnLabel(turn);
    }

    /**
     * Gets a localization template for a given turn.
     *
     * @param turn The integer value of the turn to describe.
     * @return A {@code StringTemplate} describing the turn.
     */
    public static StringTemplate getTurnLabel(int turn) {
        int season = getTurnSeason(turn);
        StringTemplate t = StringTemplate.label("");
        if (season >= 0) {
            t.addName(NameCache.getSeasonName(season,
                    getTurnsInYear(getTurnYear(turn))));
            t.addName(" ");
        }
        t.addName(Integer.toString(getTurnYear(turn)));
        return t;
    }

    /**
     * Is this turn the first one?
     *
     * @return True if this turn is the first turn.
     */
    public boolean isFirstTurn() {
        return turn == 1;
    }

    /**
     * Is this the turn where the number of turns per year changes?
     *
     * @return True if this is the first turn of the season year, and
     *     that year has another number of turns than the one before.
     */
    public boolean isFirstSeasonTurn() {
        return getSeasonNumber() != getEarlySeasonNumber()
            && getSeasonYear() > getStartingYear()
            && turn == yearToTurn(getSeasonYear());
    }

    /**
     * Get the suffix for a save game name for this turn.
     *
     * @return The save game suffix.
     */
    public String getSaveGameSuffix() {
        final int season = getSeason();
        String result = String.valueOf(getYear());
        if (season >= 0) {
            final int perYear = getTurnsInYear(getYear());
            final int SeasonNumberDigits = String.valueOf(perYear).length(); // for leading zeroes
            result += "_" + String.format("%0"+String.valueOf(SeasonNumberDigits)+"d", season+1)
                + "_" + NameCache.getSeasonName(season, perYear);
        }
        return result;
    }

    /**
     * Gets a string describing the number of turns.
     *
     * @param turns The number of turns.
     * @return A descriptive string.
     */
    public static String getTurnsText(int turns) {
        return (turns == UNDEFINED)
            ? Messages.message("notApplicable")
            : (turns >= 0) ? Integer.toString(turns)
            : ">" + Integer.toString(-turns - 1);
    }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object o) {
        if (o instanceof Turn) {
            return this.turn == ((Turn)o).turn;
        }
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return turn;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return String.valueOf(turn);
    }
}
