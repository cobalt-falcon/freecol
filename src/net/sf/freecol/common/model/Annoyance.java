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
import java.util.List;


/**
 * How much a player bothers a native settlement now: the load of having
 * such a neighbour, less the credit for trade and gifts.  It follows
 * the situation, up and down.  What the player did is kept by the
 * nation, see {@link Grudge}.  Only the server knows it.
 */
public final class Annoyance {

    /** How many turns until nothing is left of a credit. */
    public static final int CREDIT_TURNS = 20;

    /** The load goes this part of the way to its level in a turn. */
    private static final int SPEED = 15;

    private static final class Credit {
        private final int turn;
        private final boolean gift;
        private int amount;

        private Credit(int turn, boolean gift, int amount) {
            this.turn = turn;
            this.gift = gift;
            this.amount = amount;
        }

        /** What is left, in a straight line to zero. */
        private double getLeft(int now) {
            final int left = CREDIT_TURNS - Math.max(0, now - this.turn);
            return (left <= 0) ? 0.0 : (double)this.amount * left / CREDIT_TURNS;
        }
    }

    private double load = 0.0, scare = 0.0;
    private final List<Credit> credits = new ArrayList<>();

    /** The mood last told of, and the last warning. */
    private int level = 0, warnedLevel = 0, warnedTurn = -CREDIT_TURNS;

    /** When one of them last raided the player on his own account, or -1. */
    private int raidTurn = -1;

    /** Since when they grumble in a nation that somebody plays, or -1. */
    private int grumbleTurn = -1;


    /** @return The load of the neighbour. */
    public int getLoad() { return (int)Math.round(this.load); }

    public void setLoad(int load) { this.load = Math.max(0, load); }

    /** @return The scare here of a deed, goes away as fast as the load. */
    public int getScare() { return (int)Math.round(this.scare); }

    public void addScare(int amount) {
        this.scare = Math.max(0.0, this.scare + amount);
    }

    /**
     * What is left of the credit.
     *
     * @param turn The number of the turn.
     * @return The credit.
     */
    public int getCredit(int turn) {
        return (int)Math.round(getCredit(turn, true) + getCredit(turn, false));
    }

    private double getCredit(int turn, boolean gift) {
        double ret = 0.0;
        for (Credit c : this.credits) {
            if (c.gift == gift) ret += c.getLeft(turn);
        }
        return ret;
    }

    /**
     * Add to the credit, as far as there is room.
     *
     * @param turn The number of the turn.
     * @param gift True for a gift, false for trade.
     * @param amount The amount.
     * @param most The most credit there can be of this kind.
     */
    public void addCredit(int turn, boolean gift, int amount, int most) {
        final int add = Math.min(amount,
            most - (int)Math.round(getCredit(turn, gift)));
        if (add <= 0) return;
        final Credit last = (this.credits.isEmpty()) ? null
            : this.credits.get(this.credits.size() - 1);
        if (last != null && last.turn == turn && last.gift == gift) {
            last.amount += add;
        } else {
            this.credits.add(new Credit(turn, gift, add));
        }
    }

    /**
     * The annoyance: the load less the credit.  Below zero the credit
     * softens what they hold against the player, as long as it lasts.
     *
     * @param turn The number of the turn.
     * @return The annoyance.
     */
    public int getValue(int turn) {
        return getLoad() + getScare() - getCredit(turn);
    }

    /**
     * A turn passes.
     *
     * @param target The level the load goes to.
     * @param turn The number of the turn.
     */
    public void turn(int target, int turn) {
        this.load += (target - this.load) / SPEED;
        if (Math.abs(target - this.load) < 0.5) this.load = target;
        this.scare -= this.scare / SPEED;
        if (this.scare < 0.5) this.scare = 0.0;
        this.credits.removeIf(c -> turn - c.turn >= CREDIT_TURNS);
    }

    /** Is there nothing to remember? */
    public boolean isEmpty() {
        return this.load == 0.0 && this.scare == 0.0 && this.credits.isEmpty();
    }

    /** Peace of mind, but the credit stays. */
    public void clear() {
        this.load = this.scare = 0.0;
    }

    /** @return The mood (the number of the level) last told of. */
    public int getLevel() { return this.level; }

    public void setLevel(int level) { this.level = level; }

    /**
     * Do they send a warning?  Not the same one again and again.
     *
     * @param level The number of the level of their mood.
     * @param turn The number of the turn.
     * @return True if so, and then it is noted as sent.
     */
    public boolean warn(int level, int turn) {
        if (turn - this.warnedTurn < CREDIT_TURNS
            && level <= this.warnedLevel) return false;
        this.warnedLevel = level;
        this.warnedTurn = turn;
        return true;
    }

    /** @return The turn of the last raid that the chief did not want, or -1. */
    public int getRaidTurn() { return this.raidTurn; }

    public void setRaidTurn(int turn) { this.raidTurn = turn; }

    /** @return Since when they are angry and say so, or -1. */
    public int getGrumbleTurn() { return this.grumbleTurn; }

    public void setGrumbleTurn(int turn) { this.grumbleTurn = turn; }

    /** @return All of it as text, for a save. */
    String write() {
        StringBuilder sb = new StringBuilder();
        sb.append(this.load).append(';').append(this.scare).append(';')
            .append(this.level).append(';').append(this.warnedLevel)
            .append(';').append(this.warnedTurn);
        if (this.raidTurn >= 0) sb.append(";r:").append(this.raidTurn);
        if (this.grumbleTurn >= 0) sb.append(";a:").append(this.grumbleTurn);
        for (Credit c : this.credits) {
            sb.append(';').append((c.gift) ? "g" : "t").append(':')
                .append(c.turn).append(':').append(c.amount);
        }
        return sb.toString();
    }

    static Annoyance read(String text) {
        Annoyance ret = new Annoyance();
        if (text == null) return ret;
        final String[] a = text.split(";");
        try {
            ret.load = Double.parseDouble(a[0]);
            ret.scare = Double.parseDouble(a[1]);
            ret.level = Integer.parseInt(a[2]);
            ret.warnedLevel = Integer.parseInt(a[3]);
            ret.warnedTurn = Integer.parseInt(a[4]);
            for (int i = 5; i < a.length; i++) {
                final String[] c = a[i].split(":");
                if ("r".equals(c[0])) {
                    ret.raidTurn = Integer.parseInt(c[1]);
                    continue;
                } else if ("a".equals(c[0])) {
                    ret.grumbleTurn = Integer.parseInt(c[1]);
                    continue;
                }
                ret.credits.add(new Credit(Integer.parseInt(c[1]),
                        "g".equals(c[0]), Integer.parseInt(c[2])));
            }
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            ; // Damaged: go on with what was read
        }
        return ret;
    }
}
