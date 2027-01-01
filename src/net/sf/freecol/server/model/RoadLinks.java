/**
 *  Copyright (C) 2002-2024  The FreeCol Team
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

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.sf.freecol.common.util.CollectionUtils.*;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.networking.ChangeSet;


/**
 * Tells the players which settlements a new road links, and what that is
 * worth.  Make one just before the road on the tile is complete.
 */
final class RoadLinks {

    /** The kinds of news, the best first, with the key of the message. */
    private enum News { OWN, NATIVE, EUROPEAN, FORT }

    private final RoadNetwork network;

    /** What the places that the tile connects were linked with before. */
    private final Map<Settlement, List<Settlement>> before = new LinkedHashMap<>();


    RoadLinks(Tile tile) {
        this.network = tile.getMap().getRoadNetwork();
        for (Settlement s : this.network.getReach(tile)) {
            this.before.put(s, this.network.getLinked(s));
        }
    }

    /**
     * Tell every European player with a colony here about the best new
     * link, if it changes anything.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    void csTell(ChangeSet cs) {
        final Set<Player> players = new HashSet<>();
        for (Settlement s : this.before.keySet()) {
            if (s instanceof Colony && players.add(s.getOwner())) csTell(s.getOwner(), cs);
        }
    }

    private void csTell(Player player, ChangeSet cs) {
        News best = null;
        Settlement a = null, b = null;
        for (Settlement c : this.before.keySet()) {
            if (!(c instanceof Colony) || !player.owns(c)) continue;
            for (Settlement s : this.network.getLinked(c)) {
                final News news = getNews(player, c, s);
                if (news != null && (best == null || news.compareTo(best) < 0
                        || (news == best && distance(c, s) < distance(a, b)))) {
                    best = news;
                    a = c;
                    b = s;
                }
            }
        }
        if (best == null) return;
        cs.addMessage(player,
            new ModelMessage(MessageType.BUILDING_COMPLETED,
                             "roadNetwork.link." + best.toString().toLowerCase(java.util.Locale.ROOT),
                             player, a)
                .addName("%settlement%", a.getName())
                .addStringTemplate("%other%", b.getLocationLabelFor(player))
                .addStringTemplate("%nation%", b.getOwner().getNationLabel())
                .addAmount("%percent%", (best == News.OWN) ? RoadNetwork.PRODUCTION_BONUS
                    : (best == News.FORT) ? RoadNetwork.FORT_SUPPLY : RoadNetwork.TRADE_BONUS));
    }

    private static int distance(Settlement a, Settlement b) {
        return a.getTile().getDistanceTo(b.getTile());
    }

    /** What does a link of a colony of a player bring that was not there before? */
    private News getNews(Player player, Settlement c, Settlement s) {
        if (this.before.getOrDefault(c, List.of()).contains(s)
            || !s.getTile().isExploredBy(player)) return null;
        if (s instanceof IndianSettlement) {
            return (hadColonyOf(s, player)) ? null : News.NATIVE;
        } else if (!player.owns(s)) {
            final Player other = s.getOwner();
            return (!(s instanceof Colony) || any(player.getColonies(), x ->
                        (this.before.containsKey(x)) ? hadColonyOf(x, other)
                            : x.isLinkedToColonyOf(other))) ? null : News.EUROPEAN;
        } else if (s instanceof Colony) {
            return (hadColonyOf(c, player) && hadColonyOf(s, player)) ? null : News.OWN;
        }
        return (hadColonyOf(s, player)) ? null : News.FORT;
    }

    private boolean hadColonyOf(Settlement s, Player player) {
        return any(this.before.getOrDefault(s, List.of()),
                   x -> x instanceof Colony && player.owns(x));
    }
}
