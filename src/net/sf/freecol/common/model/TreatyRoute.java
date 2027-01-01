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

import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * Between which settlements the goods of a treaty between a European and
 * a native nation go: the colony and the village nearest to each other,
 * if there is a way over land (alpha 8, 2026-12-30).  Only villages the
 * European knows of count, so that both sides see the same.
 */
public final class TreatyRoute {

    private final Settlement european;
    private final IndianSettlement natives;

    private TreatyRoute(Settlement european, IndianSettlement natives) {
        this.european = european;
        this.natives = natives;
    }

    /** @return The settlement of the European. */
    public Settlement getEuropean() { return this.european; }

    /** @return The settlement of the natives. */
    public IndianSettlement getNative() { return this.natives; }

    /**
     * Get the settlement at the side of a player.
     *
     * @param player One of the two {@code Player}s.
     * @return The {@code Settlement}.
     */
    public Settlement get(Player player) {
        return (player.isIndian()) ? this.natives : this.european;
    }

    /**
     * Find the way between two players.
     *
     * @param a A {@code Player}.
     * @param b Another {@code Player}, one of them native.
     * @return The route, or null if there is none.
     */
    public static TreatyRoute find(Player a, Player b) {
        final Player natives = (a.isIndian()) ? a : b, european = (a.isIndian()) ? b : a;
        if (!natives.isIndian() || !european.isEuropean()) return null;
        TreatyRoute ret = null;
        int best = Integer.MAX_VALUE;
        for (IndianSettlement is : sort(natives.getIndianSettlementList())) {
            final Settlement known = is.getTile().getKnownSettlement(european);
            if (known == null || !known.getId().equals(is.getId())) continue;
            for (Colony c : sort(european.getColonyList())) {
                final int d = c.getTile().getDistanceTo(is.getTile());
                if (d < best && Map.isSameContiguity(c.getTile(), is.getTile())) {
                    best = d;
                    ret = new TreatyRoute(c, is);
                }
            }
        }
        return ret;
    }
}
