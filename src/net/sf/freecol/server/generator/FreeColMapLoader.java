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

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.logging.Logger;

import net.sf.freecol.common.FreeColException;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Map.Layer;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileItemContainer;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerIndianSettlement;
import net.sf.freecol.server.model.ServerRegion;

import javax.xml.stream.XMLStreamException;


/**
 * Load a FreeCol map.
 */
public class FreeColMapLoader implements MapLoader {

    private static final Logger logger = Logger.getLogger(FreeColMapLoader.class.getName());

    private Map importMap = null;

    /**
     * Constructor for the FreeColMapLoader class.
     *
     * @param file The File to load.
     * @exception FreeColException if the format is incompatible.
     * @exception IOException if the stream can not be created.
     * @exception XMLStreamException if there is a problem reading the stream.
     */
    public FreeColMapLoader(File file)
        throws FreeColException, IOException, XMLStreamException {
        this(FreeColServer.readMap(file, null));
    }

    FreeColMapLoader(Map map) {
        this.importMap = map;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Layer loadMap(Game game, Layer layer) {
        Layer highestLayer = layer.compareTo(importMap.getLayer()) < 0
            ? layer : importMap.getLayer();
        int width = importMap.getWidth();
        int height = importMap.getHeight();

        java.util.Map<String, ServerRegion> regions = new HashMap<>();

        Map map = new Map(game, width, height);
        if (highestLayer == Layer.LAND) {
            // import only the land / water distinction
            map.populateTiles((x, y) -> {
                    return new Tile(game,
                        (importMap.getTile(x, y).getType().isWater())
                        ? TileType.WATER : TileType.LAND,
                        x, y);
                });
        } else {
            map.populateTiles((x, y) -> {
                    Tile template = importMap.getTile(x, y);
                    Tile tile = new Tile(game, null, x, y);

                    // import tile types
                    tile.setType(game.getSpecification().getTileType(template.getType().getId()));
                    tile.setMoveToEurope(template.getMoveToEurope());
                    if (highestLayer.compareTo(Layer.REGIONS) >= 0) {
                        // import regions
                        Region region = template.getRegion();
                        if (region != null) {
                            ServerRegion ours = regions.get(region.getId());
                            if (ours == null) {
                                ours = new ServerRegion(game, region);
                                regions.put(region.getId(), ours);
                            }
                            tile.setRegion(ours);
                            ours.addTile(tile);
                        }
                        if (highestLayer.compareTo(Layer.RIVERS) >= 0) {
                            // import tile improvements
                            if (template.getTileItemContainer() != null) {
                                TileItemContainer newTic = new TileItemContainer(game, tile);
                                newTic.copyFrom(template.getTileItemContainer(), layer);
                                tile.setTileItemContainer(newTic);
                            }
                        }
                    }
                    return tile;
                });
        }
        for (Region region : regions.values()) {
            map.addRegion(region);
        }
        map.setLayer(highestLayer);
        game.setMap(map);
        if (highestLayer.compareTo(Layer.NATIVES) >= 0) {
            // Build each settlement at its centre once, then reconnect its land.
            // The former per-tile copy also lost which of two same-culture states
            // owned the settlement (and copied it once per owned tile).
            java.util.List<Player> sources = new java.util.ArrayList<>(
                importMap.getGame().getLiveNativePlayerList());
            for (Tile t : importMap.getTileList(t -> true)) {
                IndianSettlement settlement = t.getIndianSettlement();
                if (settlement != null && settlement.getMissionary() != null)
                    sources.add(settlement.getMissionary().getOwner());
            }
            java.util.Map<Player, Player> owners = MapLoader.importPlayers(game, sources);
            java.util.Map<IndianSettlement, ServerIndianSettlement> settlements = new HashMap<>();
            for (Tile source : importMap.getTileList(t -> true)) {
                IndianSettlement original = source.getIndianSettlement();
                if (original == null) continue;
                Player owner = owners.get(original.getOwner());
                if (owner == null) continue;
                ServerIndianSettlement copy = new ServerIndianSettlement(game, owner,
                    map.getTile(source.getX(), source.getY()), original, owners);
                owner.addSettlement(copy);
                copy.placeSettlement(false);
                settlements.put(original, copy);
            }
            for (Tile source : importMap.getTileList(t -> true)) {
                Player owner = owners.get(source.getOwner());
                if (owner == null) continue;
                map.getTile(source.getX(), source.getY()).changeOwnership(owner,
                    settlements.get(source.getOwningSettlement()));
            }
        }
        return highestLayer;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public Layer getHighestLayer() {
        return Layer.NATIVES;
    }
}
