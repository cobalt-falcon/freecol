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


/**
 * The national character of a native nation (2026-12-26): how it likes
 * to live, with what it is good at.  Set in the nation settings as
 * "character", and to be changed when a game starts.
 *
 * There are no limits on the size of a settlement here.  Every nation
 * lives by the same rules of land and distance ({@link NativeWork}); the
 * character says what the people want, and when a group rather leaves
 * than live with so many together.
 */
public enum NativeCharacter {

    /** Small settlements, furs before food, and glad to trade. */
    FUR_TRADER("furTrader", 3, 6, 3),
    /** Moves on when the game around the camp is hunted out. */
    NOMAD("nomad", 3, 6, 3),
    /** Sends people out to found another village again and again. */
    EXPANSIONIST("expansionist", 3, 15, 8),
    /** Many warriors; demands goods, and takes them. */
    WARRIOR("warrior", 4, 4, 5),
    /** Good farmers, who like to live together in large cities. */
    CITY_BUILDER("cityBuilder", 8, 3, 12),
    /** Slow to anger, generous with gifts. */
    PEACEMAKER("peacemaker", 4, 4, 5);

    private final String key;
    private final int comfort, leavePercent, growTo;

    /**
     * @param key The name in settings and saves.
     * @param comfort How many people live together without any leaving.
     * @param leavePercent The chance in a turn that a group leaves, for
     *     each person more than that, in %.
     * @param growTo Up to how many people they gather extra food to
     *     grow.  With more they rather gather goods, or rest.
     */
    NativeCharacter(String key, int comfort, int leavePercent, int growTo) {
        this.key = key;
        this.comfort = comfort;
        this.leavePercent = leavePercent;
        this.growTo = growTo;
    }

    /** @return The name in settings, saves and messages. */
    public String getKey() { return this.key; }

    /** @return The message key of the name. */
    public String getNameKey() {
        return "model.nativeCharacter." + this.key + ".name";
    }

    /** @return The message key of the description. */
    public String getDescriptionKey() {
        return "model.nativeCharacter." + this.key + ".shortDescription";
    }

    /**
     * Find a character by its key.
     *
     * @param key The key.
     * @return The character, or null if there is none.
     */
    public static NativeCharacter byKey(String key) {
        for (NativeCharacter c : values()) {
            if (key != null && c.key.equals(key.trim())) return c;
        }
        return null;
    }

    /**
     * The character of the nation of a player.
     *
     * @param player The {@code Player}.
     * @return The character, {@link #PEACEMAKER} if there is nothing to go by.
     */
    public static NativeCharacter of(Player player) {
        final Nation nation = (player == null) ? null : player.getNation();
        return (nation == null) ? PEACEMAKER : nation.getNativeCharacter();
    }

    /** Does a nation like this start with fewer, larger settlements? */
    public boolean startsLarge() {
        return this == CITY_BUILDER || this == WARRIOR || this == PEACEMAKER;
    }

    /** Do they gather extra food, to grow? */
    public boolean wantsToGrow(int people) {
        return people <= this.growTo;
    }

    /** The chance in a turn that a group leaves a settlement, in %. */
    public int getLeavePercent(int people) {
        return Math.min(100, Math.max(0, people - this.comfort) * this.leavePercent);
    }

    /** How good they are at gathering something, in %. */
    public int getSkill(GoodsType type) {
        if (isCatch(type)) {
            return (this == FUR_TRADER) ? 150 : (this == NOMAD) ? 125 : 100;
        }
        if ("model.goods.grain".equals(type.getId())) {
            return (this == CITY_BUILDER) ? 125 : (this == NOMAD) ? 75 : 100;
        }
        return 100;
    }

    /** Furs, and in Africa ivory, salt and spices. */
    private static boolean isCatch(GoodsType type) {
        return "model.goods.furs".equals(type.getId()) || type.isNativeGathered();
    }

    /** How much more they like something to trade than other goods. */
    public double getLiking(GoodsType type) {
        return (!isCatch(type)) ? 1.0 : (this == FUR_TRADER) ? 3.0 : 1.5;
    }

    /** One in how many people is out as a warrior? */
    public int getWarriorShare(boolean war) {
        return (this == WARRIOR) ? ((war) ? 2 : 3)
            : (this == PEACEMAKER) ? ((war) ? 3 : 6)
            : (war) ? 2 : 4;
    }

    /** The chance in a turn that a settlement thinks of trade, in %. */
    public int getTradePercent() {
        return (this == FUR_TRADER) ? 50 : 20;
    }

    /** What they ask for something they sell, in % of the usual price. */
    public int getAskPercent(GoodsType type) {
        return (this == FUR_TRADER && isCatch(type)) ? 75 : 100;
    }

    /** What they pay for goods from Europe, in % of the usual price. */
    public int getPayPercent(GoodsType type) {
        return (this == FUR_TRADER && !type.isNewWorldGoodsType()
            && !isCatch(type)) ? 125 : 100;
    }

    /** How many offers they listen to when they trade. */
    public int getPatience() {
        return (this == PEACEMAKER) ? 6
            : (this == FUR_TRADER || this == CITY_BUILDER) ? 5
            : (this == WARRIOR) ? 3 : 4;
    }

    /** What they ask at first when they trade, in % of what they give. */
    public int getFirstPercent() {
        return (this == FUR_TRADER) ? 110 : (this == PEACEMAKER) ? 115
            : (this == WARRIOR) ? 130 : (this == CITY_BUILDER) ? 150 : 125;
    }

    /** How often they bring gifts, in % of the usual. */
    public int getGiftPercent() { return (this == PEACEMAKER) ? 200 : 100; }

    /** How often they demand tribute, in % of the usual. */
    public int getDemandPercent() { return (this == WARRIOR) ? 200 : 100; }

    /**
     * What they like to do: how likely a goal is when nothing speaks for
     * or against it, in %.  Revenge depends on what was done to them, and
     * is in % of the usual.
     *
     * @param goal The {@link NativeAim.Goal}.
     */
    public int getGoalPercent(NativeAim.Goal goal) {
        switch (goal) {
        case GROW:
            return (this == EXPANSIONIST) ? 50
                : (this == NOMAD || this == CITY_BUILDER) ? 35 : 25;
        case TRADE:
            return (this == FUR_TRADER) ? 50 : (this == PEACEMAKER) ? 40
                : (this == NOMAD || this == CITY_BUILDER) ? 20 : 15;
        case GUARD:
            return (this == CITY_BUILDER) ? 35 : (this == PEACEMAKER) ? 30
                : (this == EXPANSIONIST) ? 10 : 15;
        case PUSH:
            return (this == WARRIOR) ? 45 : (this == NOMAD) ? 30
                : (this == EXPANSIONIST) ? 25 : (this == PEACEMAKER) ? 5 : 10;
        default:
            return (this == WARRIOR) ? 150 : (this == PEACEMAKER) ? 50 : 100;
        }
    }

    /** How easily a settlement goes on a raid, in % of the usual. */
    public int getRaidPercent() {
        return (this == WARRIOR) ? 150 : (this == PEACEMAKER) ? 50 : 100;
    }

    /** How angry something makes them, in % of the usual. */
    public int getAngerPercent() { return (this == PEACEMAKER) ? 65 : 100; }

    // The sore spot of each: what bothers them more than others, in %.

    /** How much a tile that a neighbour uses bothers them. */
    public int getLandPercent() { return (this == NOMAD) ? 150 : 100; }

    /** How much the people of a neighbour bother them. */
    public int getPeoplePercent() { return (this == EXPANSIONIST) ? 150 : 100; }

    /** How much soldiers and forts bother them. */
    public int getTroopsPercent() {
        return (this == CITY_BUILDER) ? 150 : (this == WARRIOR) ? 50 : 100;
    }

    /** How much good trade and gifts do. */
    public int getCreditPercent() { return (this == FUR_TRADER) ? 200 : 100; }

    /** How fast they forget what was done to them. */
    public int getFadePercent() { return (this == WARRIOR) ? 50 : 100; }

    /** Do they take what is refused, when nobody armed stands guard? */
    public boolean isRaider() { return this == WARRIOR; }
}
