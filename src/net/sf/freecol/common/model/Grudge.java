/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


/**
 * What a native nation holds against a player for what the player did.
 * It stays, and wears off slowly.  How much the neighbour bothers a
 * settlement now is {@link Annoyance}; the two together are what the
 * player sees.  Only the server knows it.
 */
public final class Grudge {

    /** The most it can be. */
    public static final int MAXIMUM = Tension.TENSION_MAX;

    /** The most that never wears off. */
    public static final int LASTING_MAXIMUM = 450;

    /** How many deeds are remembered by name. */
    private static final int DEEDS = 8;

    /** A deed, for show: what counts is the sum. */
    public static final class Deed {
        private final NativeDeed deed;
        private final int turn;
        private int amount;

        private Deed(NativeDeed deed, int turn, int amount) {
            this.deed = deed;
            this.turn = turn;
            this.amount = amount;
        }

        public NativeDeed getDeed() { return this.deed; }

        /** @return The number of the turn. */
        public int getTurn() { return this.turn; }

        /** @return What it added, below zero if it took away. */
        public int getAmount() { return this.amount; }
    }

    private int value;

    /** The part that never wears off, for the people they were driven from. */
    private int lasting;

    /** Do some want revenge right now? */
    private boolean revenge;

    private final List<Deed> deeds = new ArrayList<>();


    public int getValue() { return this.value; }

    /** @return The part of the value that never wears off. */
    public int getLasting() { return this.lasting; }

    /** @param lasting The part of the value that never wears off. */
    public void setLasting(int lasting) {
        this.lasting = Math.max(0, Math.min(LASTING_MAXIMUM, lasting));
        this.value = Math.max(this.value, this.lasting);
    }

    /** @return True if some want revenge, whatever the others do. */
    public boolean wantsRevenge() { return this.revenge; }

    public void setRevenge(boolean revenge) { this.revenge = revenge; }

    /**
     * What a peace treaty has covered: only if the grudge gets above
     * this there is something new to go to war for (alpha 8).  Zero if
     * there was no such treaty.
     */
    private int covered = 0;

    /** @return What the last peace treaty has covered. */
    public int getCovered() { return this.covered; }

    /** @param covered What a peace treaty covers. */
    public void setCovered(int covered) { this.covered = Math.max(0, covered); }

    /**
     * How much another native nation is in the way now, and what is left
     * of the credit for barter with it (alpha 10).  Unlike for Europeans
     * it is the same for all villages.
     */
    private Annoyance hindrance = null;

    /** @return How much a native nation is in the way, less the credit. */
    public Annoyance getHindrance() {
        if (this.hindrance == null) this.hindrance = new Annoyance();
        return this.hindrance;
    }

    /** @return The hindrance as text for a save, null if there is none. */
    String writeHindrance() {
        return (this.hindrance == null || this.hindrance.isEmpty()) ? null
            : this.hindrance.write();
    }

    /** @param text What {@link #writeHindrance} made of it. */
    void readHindrance(String text) {
        this.hindrance = (text == null) ? null : Annoyance.read(text);
    }

    /** @param value What is left, but not less than what never wears off. */
    public void settle(int value) {
        this.value = Math.max(this.lasting, Math.min(MAXIMUM, value));
        // What wore off is not covered any more
        this.covered = Math.min(this.covered, this.value);
    }

    /** @return The last deeds, the oldest first. */
    public List<Deed> getDeeds() {
        return Collections.unmodifiableList(this.deeds);
    }

    /**
     * Something happened.
     *
     * @param deed What.
     * @param turn The number of the turn.
     * @param amount What it adds, below zero if it takes away.
     */
    public void add(NativeDeed deed, int turn, int amount) {
        settle(this.value + amount);
        final Deed last = (this.deeds.isEmpty()) ? null
            : this.deeds.get(this.deeds.size() - 1);
        if (last != null && last.deed == deed && last.turn == turn) {
            last.amount += amount;
        } else {
            this.deeds.add(new Deed(deed, turn, amount));
            if (this.deeds.size() > DEEDS) this.deeds.remove(0);
        }
    }

    /**
     * Call the last deed by what it really was.
     *
     * @param from What it was thought to be.
     * @param to What it was.
     * @param turn The turn, nothing happens if it was not then.
     */
    public void rename(NativeDeed from, NativeDeed to, int turn) {
        final int i = this.deeds.size() - 1;
        final Deed last = (i < 0) ? null : this.deeds.get(i);
        if (last != null && last.deed == from && last.turn == turn) {
            this.deeds.set(i, new Deed(to, turn, last.amount));
        }
    }

    /** Everything is forgotten. */
    public void clear() {
        this.value = this.lasting = 0;
        this.revenge = false;
        this.covered = 0;
        this.hindrance = null;
        this.deeds.clear();
    }

    /**
     * How much wears off in a turn.
     *
     * @param percent In % of the usual.
     * @return The amount.
     */
    public int getFade(int percent) {
        return Math.min(this.value - this.lasting,
                        Math.max(1, (4 + this.value / 100) * percent / 100));
    }

    /** A turn passes. */
    public void fade(int percent) {
        settle(this.value - getFade(percent));
    }

    /** @return The worst thing remembered, null if there is none. */
    public NativeDeed getWorst() {
        Deed worst = null;
        for (Deed d : this.deeds) {
            if (d.amount > 0 && (worst == null || d.amount >= worst.amount)) worst = d;
        }
        return (worst == null) ? null : worst.deed;
    }

    /** @return A copy, for a player that comes from another. */
    public Grudge copy() {
        final Grudge ret = read(this.value, write());
        ret.setLasting(this.lasting);
        ret.setRevenge(this.revenge);
        ret.setCovered(this.covered);
        ret.readHindrance(writeHindrance());
        return ret;
    }

    /** @return The deeds as text, for a save. */
    String write() {
        StringBuilder sb = new StringBuilder();
        for (Deed d : this.deeds) {
            sb.append((sb.length() == 0) ? "" : ";").append(d.deed.name())
                .append(':').append(d.turn).append(':').append(d.amount);
        }
        return sb.toString();
    }

    static Grudge read(int value, String deeds) {
        Grudge ret = new Grudge();
        ret.value = Math.max(0, Math.min(MAXIMUM, value));
        for (String s : ((deeds == null) ? "" : deeds).split(";")) {
            final String[] a = s.split(":");
            if (a.length != 3) continue;
            try {
                ret.deeds.add(new Deed(NativeDeed.valueOf(a[0]),
                        Integer.parseInt(a[1]), Integer.parseInt(a[2])));
            } catch (IllegalArgumentException e) {
                ; // Not known here, the sum still counts
            }
        }
        return ret;
    }
}
