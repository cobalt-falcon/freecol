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
 * Hiring natives for pay (2026-12-13): a scout at a native settlement
 * may hire a native as a scout, a warrior or a mounted warrior.  Natives
 * serve only when they are not hostile, and the friendlier they are,
 * the cheaper.  The hired native leaves the settlement and becomes a
 * {@link #AUXILIARY} unit of the player, with its equipment.
 */
public final class NativeHire {

    /** The unit type of a hired native. */
    public static final String AUXILIARY = "model.unit.nativeAuxiliary";

    /** A settlement keeps at least this many people inside. */
    public static final int KEEP_INSIDE = 2;

    /** How far they come to fetch goods for their service, in tiles. */
    public static final int RANGE = 5;

    /** What can be hired. */
    public static enum Kind {
        SCOUT("model.role.scout", 400),
        WARRIOR("model.role.soldier", 600),
        TROOP("model.role.dragoon", 900);

        private final String roleId;
        private final int basePrice;

        Kind(String roleId, int basePrice) {
            this.roleId = roleId;
            this.basePrice = basePrice;
        }

        /** @return The role the hired native has. */
        public String getRoleId() {
            return roleId;
        }

        /** @return The price when the natives are happy. */
        public int getBasePrice() {
            return basePrice;
        }

        /** @return The message key of this kind. */
        public String getKey() {
            return "nativeHire." + name().toLowerCase(java.util.Locale.US);
        }
    }

    private NativeHire() {}

    /**
     * The price factor for a mood, or 0 if the natives will not serve.
     *
     * @param level The settlement's alarm level towards the player.
     * @return The factor (1 for happy, higher when less friendly), or 0.
     */
    public static double factor(Tension.Level level) {
        switch (level) {
        case HAPPY: return 1.0;
        case CONTENT: return 1.5;
        case DISPLEASED: return 2.25;
        default: return 0.0; // Angry or hateful: no service
        }
    }

    /**
     * Has the settlement people to spare?
     *
     * @param is The {@code IndianSettlement}.
     * @return True if one can leave.
     */
    public static boolean hasSpare(IndianSettlement is) {
        return is.getUnitCount() > KEEP_INSIDE;
    }

    /**
     * Where do they fetch the goods that a player pays with?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The hiring {@code Player}.
     * @return The nearest {@code Colony} of the player, or null if there
     *     is none near enough.
     */
    public static Colony getSupplier(IndianSettlement is, Player player) {
        Colony best = null;
        int distance = RANGE + 1;
        for (Colony c : player.getColonyList()) {
            final int d = c.getTile().getDistanceTo(is.getTile());
            if (d < distance && Map.isSameContiguity(c.getTile(), is.getTile())) {
                best = c;
                distance = d;
            }
        }
        return best;
    }

    /**
     * The price of hiring a native of a kind at a settlement.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The hiring {@code Player}.
     * @param kind The {@code Kind} to hire.
     * @return The price in gold, or -1 if they will not serve.  Whether
     *     they can spare anyone only the server knows (a client does
     *     not see who is inside), see {@link #hasSpare}.
     */
    public static int getPrice(IndianSettlement is, Player player, Kind kind) {
        if (is == null || player == null || !player.isEuropean()
            || player.atWarWith(is.getOwner())) return -1;
        Tension alarm = is.getAlarm(player);
        double f = factor((alarm == null) ? Tension.Level.CONTENT
            : alarm.getLevel());
        if (f <= 0) return -1;
        return (int)Math.round(kind.getBasePrice() * f / 10.0) * 10;
    }
}
