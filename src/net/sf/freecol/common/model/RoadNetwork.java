/**
 *  Copyright (C) 2002-2026   The FreeCol Team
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.sf.freecol.common.i18n.Messages;


/**
 * Which settlements and forts are linked by an unbroken road.
 *
 * Derived from the map, never saved.  Roads belong to nobody, so any
 * completed road counts, but it does not run on through a settlement of
 * an enemy.  See .codex/ROADS.md.
 */
public final class RoadNetwork {

    /** Percentage more made in the buildings of linked colonies of one owner. */
    public static final int PRODUCTION_BONUS = 20;

    /**
     * Percentage more for goods in a native settlement with a road to a
     * settlement of the trader (and as much less for what they sell).
     */
    public static final int TRADE_BONUS = 25;

    /**
     * How much the tension between two European nations drops each turn,
     * and in points how much less a native settlement is bothered.
     */
    public static final int GOODWILL = 5;

    /** Percentage more defence for a fort linked to a colony of its owner. */
    public static final int FORT_SUPPLY = 25;

    /** The rules of 1.3.0alpha5 and before, when a mod had to turn this on. */
    static final List<String> OLD_OPTIONS = List.of(
        "model.option.roadTradeBonus", "model.option.roadGoodwill",
        "model.option.roadProductionBonus", "model.option.roadFortSupply");

    private final Map map;

    /** The linked settlements by settlement, filled on demand. */
    private final java.util.Map<Settlement, List<Settlement>> links
        = new HashMap<>();


    RoadNetwork(Map map) {
        this.map = map;
    }

    /**
     * Forget the links, because a road, settlement or stance changed.
     */
    public synchronized void invalidate() {
        this.links.clear();
    }

    /**
     * Get the settlements linked by road to a settlement.
     *
     * @param settlement The {@code Settlement} to start from.
     * @return The other settlements, nearest first.
     */
    public synchronized List<Settlement> getLinked(Settlement settlement) {
        if (settlement == null || settlement.getTile() == null) {
            return Collections.<Settlement>emptyList();
        }
        List<Settlement> ret = this.links.get(settlement);
        if (ret == null) {
            ret = Collections.unmodifiableList(search(settlement.getTile(),
                    settlement.getOwner()));
            this.links.put(settlement, ret);
        }
        return ret;
    }

    /**
     * Get the settlements that a road on a tile links or would link,
     * whoever they belong to.
     *
     * @param tile The {@code Tile}, with or without a road.
     * @return The settlements, nearest first.
     */
    public List<Settlement> getReach(Tile tile) {
        return search(tile, null);
    }

    private List<Settlement> search(Tile start, Player owner) {
        List<Settlement> found = new ArrayList<>();
        Set<Tile> seen = new HashSet<>();
        ArrayDeque<Tile> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            final Tile tile = queue.remove();
            for (Direction d : Direction.values()) {
                final Tile next = this.map.getAdjacentTile(tile, d);
                if (next == null || !isPassable(next) || !seen.add(next)) continue;
                final Settlement s = next.getSettlement();
                if (s != null) {
                    if (owner != null && s.getOwner() != null
                        && owner != s.getOwner()
                        && owner.atWarWith(s.getOwner())) continue;
                    found.add(s);
                }
                queue.add(next);
            }
        }
        return found;
    }

    private static boolean isPassable(Tile tile) {
        if (!tile.isLand()) return false;
        final TileImprovement road = tile.getRoad();
        return tile.hasSettlement() || (road != null && road.isComplete());
    }

    /**
     * Get the names of the linked places, for display.
     *
     * @param settlement The {@code Settlement} to start from.
     * @param player The {@code Player} to name them for.
     * @return The names, or "none".
     */
    public static String getLinkedNames(Settlement settlement, Player player) {
        final List<String> names = new ArrayList<>();
        for (Settlement s : settlement.getLinkedSettlements()) {
            names.add(Messages.message(s.getLocationLabelFor(player)));
        }
        return (names.isEmpty()) ? Messages.message("none")
            : String.join(", ", names);
    }
}
