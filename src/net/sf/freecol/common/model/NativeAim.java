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

import java.util.LinkedHashMap;
import java.util.Map;


/**
 * What a native nation wants for a time (alpha 9, 2026-12-31, see
 * .codex/NATIVE_STRATEGY.md), and how its wars go.
 *
 * The nation chooses it itself, so it has none while a human player
 * leads it.  Only the server knows it.
 */
public final class NativeAim {

    /** What they can want. */
    public static enum Goal {
        /** Found new villages. */
        GROW,
        /** Trade with who is near. */
        TRADE,
        /** Keep the warriors at home. */
        GUARD,
        /** Get a neighbour to go away. */
        PUSH,
        /** Get even with who did them the most harm. */
        REVENGE;

        /** @return The end of a message key. */
        public String getKey() {
            return toString().toLowerCase(java.util.Locale.US);
        }
    }

    /** The most pressure on a neighbour. */
    public static final int MAX_PRESSURE = 3;

    /** How long who was in the capital knows what they want, in turns. */
    public static final int NEWS_TURNS = 10;

    /** How a war with a player goes. */
    public static final class War {

        /** When it began, and how many could fight then. */
        public final int start, fighters;

        /** How many parties came back without having won anything. */
        public int failed;

        /** How many of them were killed, and how many fights they won. */
        public int lost, won;

        /** From which turn on the next party can go, or a plea for peace. */
        public int nextParty, nextPlea;

        /** Does the chief never ask for peace? */
        public boolean proud;

        public War(int start, int fighters) {
            this.start = start;
            this.fighters = fighters;
        }
    }

    /** What they want, null if they did not choose yet. */
    private Goal goal;

    /** The identifier of whom it is about, or null. */
    private String target;

    /** In which turn they choose again. */
    private int nextTurn;

    /** How far they go to push a neighbour, and when they go further. */
    private int pressure, pressureTurn;

    /** How wrong the chief is about the strength of others, in %. */
    private int misjudged;

    /** For the debug mode: how likely each goal was. */
    private String odds = "";

    /** The wars, by the identifier of the player. */
    private final Map<String, War> wars = new LinkedHashMap<>();

    /** When somebody of a player was last in the capital. */
    private final Map<String, Integer> visits = new LinkedHashMap<>();

    /** When the last war with a player was over. */
    private final Map<String, Integer> peace = new LinkedHashMap<>();


    /** @return What they want, or null. */
    public Goal getGoal() { return this.goal; }

    /**
     * Do they want something of this player?
     *
     * @param goal The {@code Goal}.
     * @param player The {@code Player}.
     * @return True if that is what they want now.
     */
    public boolean is(Goal goal, Player player) {
        return this.goal == goal && player != null
            && player.getId().equals(this.target);
    }

    /** @return The identifier of whom it is about, or null. */
    public String getTarget() { return this.target; }

    /** @return The turn in which they choose again. */
    public int getNextTurn() { return this.nextTurn; }

    /** @param turn The turn in which they choose again. */
    public void setNextTurn(int turn) { this.nextTurn = turn; }

    /**
     * They choose.  Pressure stays as long as it is about the same player.
     *
     * @param goal The {@code Goal}.
     * @param target Whom it is about, or null.
     * @param nextTurn When they choose again.
     * @return True if it is something else than before.
     */
    public boolean choose(Goal goal, Player target, int nextTurn) {
        final String id = (target == null) ? null : target.getId();
        final boolean ret = this.goal != goal
            || !java.util.Objects.equals(this.target, id);
        this.goal = goal;
        this.target = id;
        this.nextTurn = nextTurn;
        if (ret) this.pressure = this.pressureTurn = 0;
        return ret;
    }

    /** @return How far they go to push a neighbour, 0 to 3. */
    public int getPressure() { return this.pressure; }

    /** @return The turn in which they go further. */
    public int getPressureTurn() { return this.pressureTurn; }

    /**
     * Set the pressure.
     *
     * @param pressure How far they go.
     * @param turn When they go further.
     */
    public void setPressure(int pressure, int turn) {
        this.pressure = Math.max(0, Math.min(MAX_PRESSURE, pressure));
        this.pressureTurn = turn;
    }

    /** @return How wrong they are about the strength of others, in %. */
    public int getMisjudged() { return this.misjudged; }

    /** @param percent How wrong they are, below zero if they think too little. */
    public void setMisjudged(int percent) { this.misjudged = percent; }

    /** @return How likely each goal was, for the debug mode. */
    public String getOdds() { return this.odds; }

    public void setOdds(String odds) { this.odds = (odds == null) ? "" : odds; }

    /** @return How the war with a player goes, null if there is none. */
    public War getWar(Player player) { return this.wars.get(player.getId()); }

    /** @param war The {@code War} that began, or null if it is over. */
    public void setWar(Player player, War war) {
        if (war == null) {
            this.wars.remove(player.getId());
        } else {
            this.wars.put(player.getId(), war);
        }
    }

    /** @return When somebody of a player was last in the capital, or -1. */
    public int getVisit(Player player) {
        return this.visits.getOrDefault(player.getId(), -1);
    }

    /** Somebody of a player is in the capital. */
    public void setVisit(Player player, int turn) {
        this.visits.put(player.getId(), turn);
    }

    /** @return The turn in which the last war with a player ended, or -1. */
    public int getPeace(Player player) {
        return this.peace.getOrDefault(player.getId(), -1);
    }

    /** A war with a player is over. */
    public void setPeace(Player player, int turn) {
        this.peace.put(player.getId(), turn);
    }

    /**
     * What does a player know of what natives want?  Who has a mission in
     * their capital, or is their ally, or had somebody there not long ago.
     *
     * @param natives The native {@code Player}, that of the server.
     * @param player The {@code Player} that asks.
     * @return The end of a message key, null if nothing is known.
     */
    public static String getKnownKey(Player natives, Player player) {
        final NativeAim aim = natives.aim();
        final IndianSettlement capital = net.sf.freecol.common.util.CollectionUtils
            .find(natives.getIndianSettlementList(), IndianSettlement::isCapital);
        final int visit = (aim == null) ? -1 : aim.getVisit(player);
        if (aim == null || aim.goal == null || capital == null
            || !(capital.hasMissionary(player)
                || natives.getStance(player) == Stance.ALLIANCE
                || (visit >= 0 && natives.getGame().getTurn().getNumber() - visit
                    < NEWS_TURNS))) return null;
        return (aim.goal != Goal.PUSH) ? aim.goal.getKey()
            : (player.getId().equals(aim.target)) ? "push" : "pushOther";
    }

    /**
     * Whom do they want to push away, if the player knows of him?
     *
     * @param natives The native {@code Player}, that of the server.
     * @param player The {@code Player} that asks.
     * @return The identifier of a {@code Player}, or null.
     */
    public static String getKnownTarget(Player natives, Player player) {
        if (!"pushOther".equals(getKnownKey(natives, player))) return null;
        final String id = natives.aim().target;
        final Player other = natives.getGame().getFreeColGameObject(id, Player.class);
        return (other != null && player.hasContacted(other)) ? id : null;
    }


    /** @return All of it as text, for a save. */
    String write() {
        final StringBuilder sb = new StringBuilder();
        sb.append((this.goal == null) ? "-" : this.goal.name())
            .append(',').append((this.target == null) ? "-" : this.target)
            .append(',').append(this.nextTurn)
            .append(',').append(this.pressure)
            .append(',').append(this.pressureTurn)
            .append(',').append(this.misjudged)
            .append(',').append(this.odds);
        for (Map.Entry<String, War> e : this.wars.entrySet()) {
            final War w = e.getValue();
            sb.append(";war,").append(e.getKey()).append(',').append(w.start)
                .append(',').append(w.fighters).append(',').append(w.failed)
                .append(',').append(w.nextParty).append(',').append(w.proud)
                .append(',').append(w.lost).append(',').append(w.won)
                .append(',').append(w.nextPlea);
        }
        for (Map.Entry<String, Integer> e : this.visits.entrySet()) {
            sb.append(";visit,").append(e.getKey()).append(',').append(e.getValue());
        }
        for (Map.Entry<String, Integer> e : this.peace.entrySet()) {
            sb.append(";peace,").append(e.getKey()).append(',').append(e.getValue());
        }
        return sb.toString();
    }

    /** Read what {@link #write} made; what is not understood is left out. */
    static NativeAim read(String text) {
        final NativeAim ret = new NativeAim();
        final String[] parts = ((text == null) ? "" : text).split(";");
        for (int i = 0; i < parts.length; i++) {
            final String[] a = parts[i].split(",", -1);
            try {
                if (i == 0 && a.length == 7) {
                    ret.goal = ("-".equals(a[0])) ? null : Goal.valueOf(a[0]);
                    ret.target = ("-".equals(a[1])) ? null : a[1];
                    ret.nextTurn = Integer.parseInt(a[2]);
                    ret.setPressure(Integer.parseInt(a[3]), Integer.parseInt(a[4]));
                    ret.misjudged = Integer.parseInt(a[5]);
                    ret.odds = a[6];
                } else if ("war".equals(a[0]) && a.length == 10) {
                    final War w = new War(Integer.parseInt(a[2]),
                                          Integer.parseInt(a[3]));
                    w.failed = Integer.parseInt(a[4]);
                    w.nextParty = Integer.parseInt(a[5]);
                    w.proud = Boolean.parseBoolean(a[6]);
                    w.lost = Integer.parseInt(a[7]);
                    w.won = Integer.parseInt(a[8]);
                    w.nextPlea = Integer.parseInt(a[9]);
                    ret.wars.put(a[1], w);
                } else if ("visit".equals(a[0]) && a.length == 3) {
                    ret.visits.put(a[1], Integer.parseInt(a[2]));
                } else if ("peace".equals(a[0]) && a.length == 3) {
                    ret.peace.put(a[1], Integer.parseInt(a[2]));
                }
            } catch (IllegalArgumentException e) {
                ; // They choose again
            }
        }
        return ret;
    }
}
