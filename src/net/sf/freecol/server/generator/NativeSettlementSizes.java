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

package net.sf.freecol.server.generator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;


/**
 * The three sizes of native settlements and their territory.
 *
 * A native nation lives either in fewer, larger settlements (one or two
 * large, the rest medium) or in more, smaller ones (one or two medium,
 * the rest small); see {@link Nation#getSettlementPattern()}.  The
 * settlements with the most land around them get the larger sizes.  The
 * capital is usually, not always, the largest.
 *
 * Territory: a small settlement owns the land within 1 tile, a medium or
 * large one the land within 2 tiles, capital or not.  Land owned by a
 * colony or by another settlement is left alone.
 */
public final class NativeSettlementSizes {

    private static final Logger logger = Logger.getLogger(NativeSettlementSizes.class.getName());

    private NativeSettlementSizes() {}

    /**
     * The sizes for a nation's settlements, ordered from the one with the
     * most room to the one with the least.
     *
     * @param n The number of settlements.
     * @param pattern The nation's settlement pattern.
     * @return The sizes, one per settlement.
     */
    public static String[] sizesFor(int n, String pattern) {
        final boolean larger = Nation.FEWER_LARGER.equals(pattern);
        final int big = (n >= 6) ? 2 : 1;
        String[] sizes = new String[n];
        for (int i = 0; i < n; i++) {
            sizes[i] = (i < big)
                ? ((larger) ? IndianSettlement.LARGE : IndianSettlement.MEDIUM)
                : ((larger) ? IndianSettlement.MEDIUM : IndianSettlement.SMALL);
        }
        return sizes;
    }

    /**
     * Which of a nation's settlements (ordered by room) is the capital:
     * usually the first, the largest; one time in four another one.
     *
     * @param n The number of settlements.
     * @param random A pseudo-random number source.
     * @return The index of the capital.
     */
    public static int capitalIndex(int n, Random random) {
        if (n <= 1) return 0;
        return (random.nextInt(4) == 0) ? 1 + random.nextInt(n - 1) : 0;
    }

    /**
     * The room around a settlement site: land tiles within 2 that hold no
     * settlement and are not owned by someone else.
     *
     * @param tile The site.
     * @param owner The nation that would live there.
     * @return The number of such tiles.
     */
    public static int room(Tile tile, Player owner) {
        int n = 0;
        for (Tile t : tile.getSurroundingTiles(1, 2)) {
            if (t.isLand() && !t.hasSettlement()
                && (t.getOwner() == null || t.getOwner() == owner)) n++;
        }
        return n;
    }

    /**
     * Can a settlement claim this tile for its territory?
     * Free land, land of its own nation not held by another settlement,
     * and land a European claimed without a colony.
     */
    private static boolean claimable(IndianSettlement is, Tile t) {
        if (!t.isLand() || (t.hasSettlement() && t != is.getTile())) return false;
        final Player owner = t.getOwner();
        final Settlement holder = t.getOwningSettlement();
        if (owner == null) return true;
        if (owner == is.getOwner()) {
            return holder == null || holder == is || holder.isDisposed();
        }
        return owner.isEuropean() && holder == null;
    }

    /**
     * Give a settlement its territory: the claimable land within its
     * radius, reached over land from its centre.
     *
     * @param is The {@code IndianSettlement}.
     * @return The tiles it owns now.
     */
    public static Set<Tile> claimTerritory(IndianSettlement is) {
        final Tile centre = is.getTile();
        final int radius = is.getRadius();
        Set<Tile> owned = new HashSet<>();
        ArrayDeque<Tile> todo = new ArrayDeque<>();
        todo.add(centre);
        owned.add(centre);
        while (!todo.isEmpty()) {
            Tile t = todo.poll();
            if (t.getOwningSettlement() != is || t.getOwner() != is.getOwner()) {
                t.changeOwnership(is.getOwner(), is);
            }
            for (Tile n : t.getSurroundingTiles(1, 1)) {
                if (owned.contains(n) || centre.getDistanceTo(n) > radius
                    || !claimable(is, n)) continue;
                owned.add(n);
                todo.add(n);
            }
        }
        return owned;
    }

    /**
     * Release the land a settlement owns beyond its radius.
     *
     * @param is The {@code IndianSettlement}.
     */
    public static void releaseBeyondRadius(IndianSettlement is) {
        final Tile centre = is.getTile();
        for (Tile t : is.getOwnedTiles()) {
            if (centre.getDistanceTo(t) > is.getRadius()) {
                t.changeOwnership(null, null);
            }
        }
    }

    /**
     * Bring the native settlements of a game (an older save, or a saved
     * map) to the three sizes and their territory.  Nations whose
     * settlements all have a size are left as they are.
     *
     * @param game The {@code Game} that was read.
     * @param random A pseudo-random number source.
     * @return The number of settlements sized.
     */
    public static int migrate(Game game, Random random) {
        if (game == null || game.getMap() == null) return 0;
        int sized = 0;
        List<IndianSettlement> changed = new ArrayList<>();
        for (Player p : game.getLiveNativePlayerList()) {
            List<IndianSettlement> list = new ArrayList<>(p.getIndianSettlementList());
            if (list.isEmpty() || list.stream().allMatch(IndianSettlement::hasSettlementSize)) {
                continue;
            }
            list.sort(Comparator.comparingInt((IndianSettlement is) -> -room(is.getTile(), p))
                .thenComparing(IndianSettlement::getId));
            String[] sizes = sizesFor(list.size(), p.getNation().getSettlementPattern());
            for (int i = 0; i < list.size(); i++) list.get(i).setSettlementSize(sizes[i]);
            // Exactly one capital: a nation without one (a map can lack it)
            // gets one, usually the largest; extra capitals step down.
            IndianSettlement capital = list.stream().filter(IndianSettlement::isCapital)
                .findFirst().orElse(null);
            if (capital == null) {
                capital = list.get(capitalIndex(list.size(), random));
                capital.setCapital(true);
            }
            for (IndianSettlement is : list) {
                if (is != capital && is.isCapital()) is.setCapital(false);
            }
            // The capital keeps being the capital; it usually is the
            // largest, so it takes the first size three times in four.
            if (capital != null && capital != list.get(0) && random.nextInt(4) != 0) {
                String s = capital.getSettlementSize();
                capital.setSettlementSize(list.get(0).getSettlementSize());
                list.get(0).setSettlementSize(s);
            }
            changed.addAll(list);
            sized += list.size();
        }
        if (changed.isEmpty()) return 0;
        // New borders: first give up land beyond the new radius, then
        // claim, the largest settlements first.
        for (IndianSettlement is : changed) releaseBeyondRadius(is);
        changed.sort(Comparator.comparingInt((IndianSettlement is) -> -is.getRadius())
            .thenComparingInt(is -> -sizeRank(is.getSettlementSize())));
        for (IndianSettlement is : changed) claimTerritory(is);
        logger.info("Sized " + sized + " native settlements of an older game or map.");
        return sized;
    }

    /** @return 2 for large, 1 for medium, 0 for small. */
    public static int sizeRank(String size) {
        return (IndianSettlement.LARGE.equals(size)) ? 2
            : (IndianSettlement.MEDIUM.equals(size)) ? 1 : 0;
    }
}
