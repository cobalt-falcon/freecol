/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.common.model.Map.Layer;


public interface MapLoader {

    /**
     * Map source actors once, preserving distinct states of the same culture.
     * Game-object IDs from unrelated games cannot identify imported owners.
     * Reuse an unambiguous existing slot, otherwise create a slot; never merge
     * two source actors into one target. Ambiguous existing slots require names.
     */
    public static java.util.Map<Player, Player> importPlayers(Game game, List<Player> sources) {
        java.util.Map<Player, Player> result = new LinkedHashMap<>();
        Set<Player> assigned = new HashSet<>();
        for (Player source : sources) {
            if (result.containsKey(source)) continue;
            if (source.getGame() == game) {
                result.put(source, source);
                assigned.add(source);
                continue;
            }
            List<Player> candidates = new ArrayList<>(game.getPlayersByNationId(source.getNationId()));
            candidates.removeIf(p -> p.isDead() || assigned.contains(p));
            List<Player> named = new ArrayList<>(candidates);
            named.removeIf(p -> !java.util.Objects.equals(p.getName(), source.getName()));
            Player target = named.size() == 1 ? named.get(0)
                : candidates.size() == 1 ? candidates.get(0) : null;
            if (target == null && !candidates.isEmpty())
                throw new IllegalArgumentException("Ambiguous map owner: " + source.getId()
                    + " (" + source.getName() + ", " + source.getNationId() + ")");
            if (target == null) {
                Nation nation = game.getSpecification().getNation(source.getNationId());
                if (nation == null) throw new IllegalArgumentException("Unknown map culture: " + source.getNationId());
                target = new ServerPlayer(game, false, nation);
                game.addPlayer(target);
            }
            if (source.isIndian()) {
                target.setName(source.getName());
                target.copyNationalIdentityFrom(source);
            }
            result.put(source, target);
            assigned.add(target);
        }
        return result;
    }


    /**
     * Load a map into the given game, copying all layers up to the
     * given layer. Returns the highest layer actually copied,
     * e.g. NONE if map loading failed, or the highest level available
     * if an even higher level was requested.
     *
     * @param game a {@code Game} value
     * @param layer a {@code Layer} value
     * @return a {@code Layer} value
     */
    public Layer loadMap(Game game, Layer layer);


    /**
     * Returns the highest layer this MapLoader is able to load.
     *
     * @return a {@code Layer} value
     */
    public Layer getHighestLayer();

}
