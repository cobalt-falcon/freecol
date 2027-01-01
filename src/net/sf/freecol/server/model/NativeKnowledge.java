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

package net.sf.freecol.server.model;

import java.util.List;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * What natives know of the land and of each other (alpha 7, 2026-12-30,
 * see .codex/NATIVE_KNOWLEDGE.md).
 *
 * They know the land around their settlements from the start, and learn
 * the rest as Europeans do: by seeing it.  Each {@link Tile} keeps what
 * they last saw of it.  Two nations that live near each other have met,
 * the others meet when their people stand next to each other.
 */
public final class NativeKnowledge {

    private static final Logger logger = Logger.getLogger(NativeKnowledge.class.getName());

    /** How far around each settlement they know the land at the start. */
    public static final int START_RADIUS = 8;

    private NativeKnowledge() {}


    /**
     * What the natives know when a new game starts.
     *
     * @param game The {@code Game}.
     */
    public static void begin(Game game) {
        final List<Player> all = game.getLiveNativePlayerList();
        for (Player p : all) {
            explore((ServerPlayer)p);
            for (Player q : all) {
                if (p != q && areNeighbours(p, q)) p.setStance(q, Stance.PEACE);
            }
        }
    }

    /**
     * In a game from before this was kept the natives start with what is
     * around the settlements they have now.  They keep whom they know.
     *
     * @param game The {@code Game}.
     */
    public static void migrate(Game game) {
        for (Player p : game.getLiveNativePlayerList()) {
            if (!p.hasSettlements() || !game.getMap().getTileSet(t ->
                    t.isExploredBy(p) && !p.canSee(t)).isEmpty()) continue;
            explore((ServerPlayer)p);
            logger.info(p.getName() + " learn the land around them");
        }
    }

    private static void explore(ServerPlayer natives) {
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            natives.exploreTiles(is.getTile().getSurroundingTiles(0, START_RADIUS));
        }
        natives.invalidateCanSeeTiles();
    }

    /** Do two nations live so near that they know each other? */
    private static boolean areNeighbours(Player p, Player q) {
        return any(p.getIndianSettlementList(), a ->
            any(q.getIndianSettlementList(), b ->
                a.getTile().getDistanceTo(b.getTile()) <= START_RADIUS));
    }

    /**
     * Does a player know of a settlement?
     *
     * @param player The {@code Player}.
     * @param settlement The {@code Settlement}.
     * @return True if the player ever saw it, or lives there.
     */
    public static boolean knows(Player player, Settlement settlement) {
        if (player.owns(settlement)) return true;
        final Settlement known = settlement.getTile().getKnownSettlement(player);
        return known != null && known.getId().equals(settlement.getId());
    }
}
