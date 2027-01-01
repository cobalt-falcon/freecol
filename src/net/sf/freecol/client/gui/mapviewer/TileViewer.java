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

package net.sf.freecol.client.gui.mapviewer;

import static net.sf.freecol.common.util.StringUtils.getBreakingPoint;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.FreeColClientHolder;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ColonyTile;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.LostCityRumour;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Resource;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.client.gui.images.SnowImages;
import net.sf.freecol.common.model.TileItem;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.ImageUtils;


/**
 * TileViewer is a private helper class of MapViewer and SwingGUI.
 * 
 * This class is responsible for drawing map tiles
 * for MapViewer and some GUI-panels.
 *
 * It needs to be a FreeColClientHolder so it can check the client options.
 *
 * create*() routines return a newly created BufferedImage, drawn with
 * a Graphics2D object that is created and disposed within.
 * display*() routines use a Graphics2D object passed as a parameter to
 * draw to, which is neither created or disposed by the routine, just used.
 */
public final class TileViewer extends FreeColClientHolder {

    private static final Logger logger = Logger.getLogger(TileViewer.class.getName());

    /** Standard rescaling used in displayTile. */
    private static final RescaleOp standardRescale
        = new RescaleOp(new float[] { 0.8f, 0.8f, 0.8f, 1f },
                        new float[] { 0, 0, 0, 0 },
                        null);

    /** Reuse filtered fog sprites; applying RescaleOp per tile otherwise allocates and
     * filters identical forests/overlays repeatedly, especially after zooming. */
    private final LinkedHashMap<BufferedImage, BufferedImage> rescaledImages = new LinkedHashMap<>(32, .75f, true);
    private long rescaledImageBytes;
    private RescaleOp cachedRescale;
    private static final long RESCALED_IMAGE_LIMIT = 16L << 20;

    private void drawRescaled(Graphics2D g, BufferedImage image, RescaleOp op, int x, int y) {
        if (op == null || image == null) {
            g.drawImage(image, x, y, null);
            return;
        }
        if (cachedRescale != op) {
            rescaledImages.clear();
            rescaledImageBytes = 0;
            cachedRescale = op;
        }
        BufferedImage filtered = rescaledImages.get(image);
        if (filtered == null) {
            filtered = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D target = filtered.createGraphics();
            BufferedImage input = image;
            if (image.getColorModel() instanceof java.awt.image.IndexColorModel) {
                // RescaleOp rejects indexed PNGs, including compact settlement sprites.
                input = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D normalize = input.createGraphics();
                normalize.drawImage(image, 0, 0, null);
                normalize.dispose();
            }
            try { target.drawImage(input, op, 0, 0); }
            finally { target.dispose(); }
            rescaledImages.put(image, filtered);
            rescaledImageBytes += (long) filtered.getWidth() * filtered.getHeight() * 4;
            Iterator<BufferedImage> entries = rescaledImages.values().iterator();
            while (rescaledImageBytes > RESCALED_IMAGE_LIMIT && entries.hasNext()) {
                BufferedImage old = entries.next();
                rescaledImageBytes -= (long) old.getWidth() * old.getHeight() * 4;
                entries.remove();
            }
        }
        g.drawImage(filtered, x, y, null);
    }

    /** The offset to paint the occupation indicator (in pixels). */
    public static final int STATE_OFFSET_X = 25, STATE_OFFSET_Y = 10;

    /**
     * The image library derived from the parent map viewer.
     * Beware that while it is final, its scale can change and this
     * should be handled by calling updateScaledVariables().
     */
    private final ImageLibrary lib;

    /** The snow on the land. */
    private final SnowImages snow;

    /** Scaled road painter. */
    private RoadPainter rp;

    /** Helper variables for displaying tiles. */
    private int tileHeight, tileWidth, halfHeight;

    /** Font for tile text. */
    private Font tinyFont;


    /**
     * The constructor to use.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param lib The (appropriately scaled) {@code ImageLibrary} to use.
     */
    public TileViewer(FreeColClient freeColClient, ImageLibrary lib) {
        super(freeColClient);

        this.lib = lib;
        this.snow = new SnowImages(lib);
        updateScaledVariables();
    }


    // Public API
    
    /**
     * Update all the variables dependent on the library scale factor.
     */
    public void updateScaledVariables() {
        // ATTENTION: we assume that all base tiles have the same size
        Dimension tileSize = this.lib.getTileSize();
        this.rp = new RoadPainter(tileSize);
        this.snow.clear();
        this.tileHeight = tileSize.height;
        this.tileWidth = tileSize.width;
        this.halfHeight = tileHeight/2;
        // Allow fonts to disappear if too small
        this.tinyFont = this.lib.getScaledFont("normal-plain-tiny", null);
    }
        
    /**
     * Create a {@code BufferedImage} and draw a {@code Tile} on it.
     * Draws the terrain and improvements.
     *
     * Public for {@link GUI#createTileImageWithBeachBorderAndItems}.
     *
     * @param tile The Tile to draw.
     * @return The image.
     */
    public BufferedImage createTileImageWithBeachBorderAndItems(Tile tile) {
        if (!tile.isExplored()) {
            return this.lib.getScaledTerrainImage(null, tile.getX(), tile.getY());
        }
        final TileType tileType = tile.getType();
        BufferedImage overlayImage = this.lib.getScaledOverlayImage(tile);
        final int compoundHeight
            = (overlayImage != null) ? overlayImage.getHeight()
            : (tileType.isForested()) ? this.lib.getForestedTileSize().height
            : this.tileHeight;
        BufferedImage image = ImageUtils.createBufferedImage(this.tileWidth, compoundHeight);
        Graphics2D g2d = image.createGraphics();
        g2d.translate(0, compoundHeight - this.tileHeight);
        displayAnimatedBaseTiles(g2d, tile, false);
        displayTileWithBeach(g2d, tile);
        displaySnow(g2d, tile);
        displayTileItems(g2d, tile, null, overlayImage);
        g2d.dispose();
        return image;
    }

    /**
     * Create a {@code BufferedImage} and draw a {@code Tile} on it.
     *
     * Public for {@link GUI#createTileImage}.
     *
     * @param tile The {@code Tile} to draw.
     * @param player The {@code Player} to draw for.
     * @return The image.
     */
    public BufferedImage createTileImage(Tile tile, Player player) {
        final TileType tileType = tile.getType();
        BufferedImage overlayImage = this.lib.getScaledOverlayImage(tile);
        final int compoundHeight = (overlayImage != null)
            ? overlayImage.getHeight()
            : (tileType.isForested())
            ? this.lib.getForestedTileSize().height
            : this.tileHeight;
        BufferedImage image = ImageUtils.createBufferedImage(this.tileWidth, compoundHeight);
        Graphics2D g2d = image.createGraphics();
        g2d.translate(0, compoundHeight - this.tileHeight);
        displayTile(g2d, tile, player, overlayImage);
        g2d.dispose();
        return image;
    }

    /**
     * Create a {@code BufferedImage} and draw a {@code Tile} on it.
     * The visualization of the {@code Tile} also includes information
     * from the corresponding {@code ColonyTile} of the given
     * {@code Colony}.
     *
     * Public for {@link GUI#createColonyTileImage}.
     *
     * @param tile The {@code Tile} to draw.
     * @param colony The {@code Colony} to create the visualization
     *      of the {@code Tile} for. This object is also used to
     *      get the {@code ColonyTile} for the given {@code Tile}.
     * @return The image.
     */
    public BufferedImage createColonyTileImage(Tile tile, Colony colony) {
        final TileType tileType = tile.getType();
        BufferedImage overlayImage = this.lib.getScaledOverlayImage(tile);
        final int compoundHeight = (overlayImage != null)
            ? overlayImage.getHeight()
            : ((tileType.isForested())
                ? this.lib.getForestedTileSize().height
                : this.tileHeight);
        BufferedImage image = ImageUtils.createBufferedImage(this.tileWidth, compoundHeight);
        Graphics2D g2d = image.createGraphics();
        g2d.translate(0, compoundHeight - this.tileHeight);
        displayColonyTile(g2d, tile, colony, overlayImage);
        g2d.dispose();
        return image;
    }

    /**
     * Displays the 3x3 tiles for the TilesPanel in ColonyPanel.
     * 
     * Public for {@link GUI#displayColonyTiles}.
     *
     * @param g2d The {@code Graphics2D} object on which to draw
     *      the {@code Tile}.
     * @param tiles The array containing the {@code Tile} objects to draw.
     * @param colony The {@code Colony} to create the visualization
     *      of the {@code Tile} objects for.
     */
    public void displayColonyTiles(Graphics2D g2d, Tile[][] tiles,
                                   Colony colony) {
        displayTiles(g2d, tiles, colony.getOwner());
    }

    /**
     * Displays a square of tiles, seen by a player.
     *
     * @param g2d The {@code Graphics2D} object on which to draw.
     * @param tiles The {@code Tile}s to draw, may contain nulls.
     * @param player The {@code Player} that sees them.
     */
    public void displayTiles(Graphics2D g2d, Tile[][] tiles, Player player) {
        for (int x = 0; x < tiles.length; x++) {
            for (int y = 0; y < tiles[x].length; y++) {
                if (tiles[x][y] != null) {
                    int xx = (((tiles.length-1 - x) + y) * this.tileWidth) / 2;
                    int yy = ((x + y) * this.tileHeight) / 2;
                    g2d.translate(xx, yy);
                    BufferedImage overlayImage
                        = this.lib.getScaledOverlayImage(tiles[x][y]);
                    displayTile(g2d, tiles[x][y], player, overlayImage);
                    g2d.translate(-xx, -yy);
                }
            }
        }
    }

    /**
     * Displays the given colony tile.
     *
     * The visualization of the {@code Tile} also includes information
     * from the corresponding {@code ColonyTile} from the given
     * {@code Colony}.
     *
     * @param g2d The {@code Graphics2D} on which to draw.
     * @param tile The {@code Tile} to draw.
     * @param colony The {@code Colony} to create the visualization
     *      of the {@code Tile} for. This object is also used to
     *      get the {@code ColonyTile} for the given {@code Tile}.
     * @param overlayImage The BufferedImage of the tile overlay.
     */
    private void displayColonyTile(Graphics2D g2d, Tile tile, Colony colony,
                                   BufferedImage overlayImage) {
        displayTile(g2d, tile, colony.getOwner(), overlayImage);

        ColonyTile colonyTile = colony.getColonyTile(tile);
        if (colonyTile == null) return;

        switch (colonyTile.getNoWorkReason()) {
        case NONE: case COLONY_CENTER: case CLAIM_REQUIRED:
            break;
        default:
            // Water without docks is unavailable, rather than claimed by
            // another colony. Keep the terrain visible beneath the warning.
            String marker = !tile.isLand()
                && !colony.hasAbility(Ability.PRODUCE_IN_WATER)
                ? ImageLibrary.TILE_UNAVAILABLE : ImageLibrary.TILE_TAKEN;
            g2d.drawImage(this.lib.getScaledImage(marker),
                          0, 0, null);
        }
        int price = colony.getOwner().getLandPrice(tile);
        if (price > 0 && !tile.hasSettlement()) {
            displayCenteredImage(g2d,
                this.lib.getNativeLandImage(tile.getOwner()));
        }

        Unit unit = colonyTile.getOccupyingUnit();
        if (unit != null) {
            BufferedImage image = this.lib.getSmallerUnitImage(unit);
            g2d.drawImage(image,
                          this.tileWidth/4 - image.getWidth() / 2,
                          this.halfHeight - image.getHeight() / 2, null);
            // Draw an occupation and nation indicator.
            Player owner = getMyPlayer();
            String text = Messages.message(unit.getOccupationLabel(owner, false));
            g2d.drawImage(this.lib.getOccupationIndicatorChip(g2d, unit, text),
                          this.lib.scaleInt(STATE_OFFSET_X), 0, null);
        }
    }

    /**
     * Displays the given {@code Tile}.
     *
     * @param g2d The {@code Graphics2D} on which to draw the tile.
     * @param tile The {@code Tile} to draw.
     * @param player The {@code Player} to draw for.
     * @param overlayImage The BufferedImage for the tile overlay.
     */
    private void displayTile(Graphics2D g2d, Tile tile, Player player,
                             BufferedImage overlayImage) {
        displayAnimatedBaseTiles(g2d, tile, false);
        displayTileWithBeach(g2d, tile);
        if (!tile.isExplored()) return;
        if (!getClientOptions().isRiverAnimationEnabled()
                || !tile.hasRiver() && !hasRiverDelta(tile)) {
            drawBaseTileTransitions(g2d, tile);
        }
        displaySnow(g2d, tile);
        
        RescaleOp rop = (player.canSee(tile)) ? null : standardRescale;
        displayTileItems(g2d, tile, rop, overlayImage);
        displaySettlement(g2d, tile, rop);
        displayOptionalTileText(g2d, tile);
    }

    /**
     * Centers the given Image on the tile.
     *
     * @param g2d The {@code Graphics2D} on which to draw.
     * @param image The {@code BufferedImage} to draw.
     */
    public void displayCenteredImage(Graphics2D g2d, BufferedImage image) {
        displayCenteredImage(g2d, image, null);
    }

    /**
     * Centers the given Image on the tile.
     *
     * @param g2d The {@code Graphics2D} on which to draw.
     * @param image The {@code BufferedImage} to draw.
     * @param rop An optional {@code RescaleOp} for fog of war.
     */
    public void displayCenteredImage(Graphics2D g2d, BufferedImage image,
                                     RescaleOp rop) {
        drawRescaled(g2d, image, rop,
                      (this.tileWidth - image.getWidth())/2,
                      (this.tileHeight - image.getHeight())/2);
    }

    /**
     * Centers the given Image on the tile, ensuring it is not drawing
     * over tiles south of it.
     *
     * @param g2d The {@code Graphics2D} on which to draw.
     * @param image The {@code BufferedImage} to draw.
     * @param rop An optional {@code RescaleOp} for fog of war.
     */
    private void displayLargeCenteredImage(Graphics2D g2d, BufferedImage image,
                                           RescaleOp rop) {
        int x = (this.tileWidth - image.getWidth())/2,
            y = this.tileHeight - image.getHeight();
        if (y > 0) y /= 2;
        drawRescaled(g2d, image, rop, x, y);
    }

    /**
     * Draw animated ocean.
     *
     * @param g2d The {@code Graphics2D} object on which to draw the tile.
     * @param tile The {@code Tile} to draw if it is ocean.
     * @param freezeAnimation The animation is paused if set to {@code true}. 
     */
    public void displayAnimatedBaseTiles(Graphics2D g2d, Tile tile, boolean freezeAnimation) {
        displayAnimatedBaseTiles(g2d, tile, freezeAnimation || !getClientOptions().isTerrainAnimationsEnabled()
            ? 0L : System.currentTimeMillis() / 125);
    }

    /** Draw a complete map frame with one shared animation clock. */
    public void displayAnimatedBaseTiles(Graphics2D g2d, Tile tile, long ticks) {
        // The map also collects distant tiles for tall sprites. A base image
        // never leaves its own tile rectangle, so do not prepare hidden coasts.
        if (!g2d.hitClip(0, 0, tileWidth, tileHeight)) return;
        final TileType tileType = tile.getType();
        if (tileType == null) return;

        if (tileType.isWater()) { // TODO: And animation enabled
            final BufferedImage coast = this.lib.getCoastalTerrainImage(tile, ticks);
            g2d.drawImage(coast != null ? coast : this.lib.getAnimatedScaledTerrainImage(tileType, ticks), 0, 0, null);
            if (getClientOptions().isRiverAnimationEnabled() && hasRiverDelta(tile)) {
                drawBaseTileTransitions(g2d, tile);
                drawRiverMouth(g2d, tile, ticks);
            }
        } else if (getClientOptions().isRiverAnimationEnabled() && tile.hasRiver()) {
            final BufferedImage coast = this.lib.getCoastalTerrainImage(tile, ticks);
            g2d.drawImage(coast != null ? coast : this.lib.getScaledTerrainImage(tileType, tile.getX(), tile.getY()), 0, 0, null);
            drawBaseTileTransitions(g2d, tile);
            final BufferedImage img = this.lib.getAnimatedScaledRiverTerrainImage(tile, ticks);
            if (img != null) {
                g2d.drawImage(img, 0, 0, null);
            }
        }
    }

    /**
     * Displays the given Tile onto the given Graphics2D object at the
     * location specified by the coordinates. Only base terrain will be drawn.
     *
     * @param g2d The {@code Graphics2D} object on which to draw the tile.
     * @param tile The {@code Tile} to draw.
     */
    public void displayTileWithBeach(Graphics2D g2d, Tile tile) {
        displayTileWithBeach(g2d, tile, false);
    }

    /** The main map has already filled its unknown ground in one buffer pass. */
    public void displayTileWithBeach(Graphics2D g2d, Tile tile, boolean unknownBackgroundPainted) {
        if (!g2d.hitClip(0, 0, tileWidth, tileHeight)) return;
        final TileType tileType = tile.getType();
        if (tileType == null && unknownBackgroundPainted && tile.getX() > 0 && tile.getY() > 0
                && tile.getX() < getGame().getMap().getWidth() - 1
                && tile.getY() < getGame().getMap().getHeight() - 1) return;
        final int x = tile.getX();
        final int y = tile.getY();

        final boolean outForBaseTileAnimation = (tileType != null) && (tileType.isWater() || getClientOptions().isRiverAnimationEnabled() && tile.hasRiver());
        if (unknownBackgroundPainted && outForBaseTileAnimation) {
            // Animated ground lives in the buffer below this one. Keep its
            // exact diamond transparent instead of covering water with wood.
            java.awt.Composite composite = g2d.getComposite();
            g2d.setComposite(java.awt.AlphaComposite.DstOut);
            g2d.drawImage(this.lib.getTerrainMask(null), 0, 0, null);
            g2d.setComposite(composite);
        }
        if (!outForBaseTileAnimation) {
            // ATTENTION: we assume that all base tiles have the same size
            final BufferedImage coast = this.lib.getCoastalTerrainImage(tile, 0);
            g2d.drawImage(coast != null ? coast : this.lib.getScaledTerrainImage(tileType, x, y), 0, 0, null);
        }

    }
    
    /**
     * Draw the snow on the ground, over the base and its transitions.
     *
     * @param g2d The {@code Graphics2D} to draw on.
     * @param tile The {@code Tile} to draw.
     */
    void displaySnow(Graphics2D g2d, Tile tile) {
        if (!g2d.hitClip(0, 0, tileWidth, tileHeight)) return;
        final BufferedImage image = this.snow.getGround(tile);
        if (image != null) g2d.drawImage(image, 0, 0, null);
    }

    void drawBaseTileTransitions(Graphics2D g2d, Tile tile) {
        if (getClientOptions().getRange(ClientOptions.GRAPHICS_QUALITY) == ClientOptions.GRAPHICS_QUALITY_LOWEST) {
            return;
        }
        
        /*
         * We are using masks for creating transitions between base tiles.
         */
        
        // A coastal base already contains its neighbouring grounds, sand and
        // surf. Legacy edge overlays would reintroduce the diamond-shaped rim.
        if (!this.lib.isCoastalTile(tile)) {
            drawBaseTileTransitionAtDirection(g2d, tile, Direction.NE);
            drawBaseTileTransitionAtDirection(g2d, tile, Direction.SW);
            drawBaseTileTransitionAtDirection(g2d, tile, Direction.NW);
            drawBaseTileTransitionAtDirection(g2d, tile, Direction.SE);
        }
        
        if (!getClientOptions().isRiverAnimationEnabled()) {
            drawRiverMouth(g2d, tile, 0);
        }
    }
    
    private void drawBaseTileTransitionAtDirection(Graphics2D g2d, Tile tile, Direction direction) {
        final boolean useNiceCorners = getClientOptions().getRange(ClientOptions.GRAPHICS_QUALITY) >= ClientOptions.GRAPHICS_QUALITY_NORMAL;
        final boolean useVariations = getClientOptions().getRange(ClientOptions.GRAPHICS_QUALITY) >= ClientOptions.GRAPHICS_QUALITY_HIGH;
        final BufferedImage transitionImage = this.lib.getBaseTileTransitionImage(tile, direction, useNiceCorners, useVariations);
        if (transitionImage != null) {
            g2d.drawImage(transitionImage, 0, 0, null);
        }
    }
    
    boolean hasRiverDelta(Tile tile) {
        for (Direction direction : Direction.longSides) {
            Tile borderingTile = tile.getNeighbourOrNull(direction);
            if (borderingTile == null || tile.isLand() || !borderingTile.isLand() || !tile.isExplored()) {
                continue;
            }
            
            final TileImprovement river = borderingTile.getRiver();
            if (river == null) {
                continue;
            }
            
            final Direction reverseDirection = direction.getReverseDirection();
            final int magnitude = river.getRiverConnection(reverseDirection);
            if (magnitude <= 0) {
                continue;
            }
            return true;
        }
        return false;
    }
    
    private void drawRiverMouth(Graphics2D g2d, Tile tile, long ticks) {
        for (Direction direction : Direction.longSides) {
            Tile borderingTile = tile.getNeighbourOrNull(direction);
            if (borderingTile == null || tile.isLand() || !borderingTile.isLand() || !tile.isExplored()) {
                continue;
            }
            
            final TileImprovement river = borderingTile.getRiver();
            if (river == null) {
                continue;
            }
            
            final Direction reverseDirection = direction.getReverseDirection();
            final int magnitude = river.getRiverConnection(reverseDirection);
            if (magnitude <= 0) {
                continue;
            }

            final BufferedImage riverDelta = lib.getAnimatedScaledRiverDeltaTerrainImage(direction, ticks);
            g2d.drawImage(riverDelta, 0, 0, null);
        }
    }

    public void displayUnknownTileBorder(Graphics2D g2d, Tile tile) {
        if (!tile.isExplored()) return;
        
        for (Direction direction : Direction.values()) {
            Tile borderingTile = tile.getNeighbourOrNull(direction);
            if (borderingTile != null && !borderingTile.isExplored()) {
                g2d.drawImage(this.lib.getBorderImage(null, direction,
                                                      tile.getX(), tile.getY()),
                              0, 0, null);
            }
        }
    }

    /**
     * Displays the Tile text for a Tile.
     * Shows tile names, coordinates and colony values.
     *
     * @param g2d The {@code Graphics2D} object on which the text gets drawn.
     * @param tile The {@code Tile} to draw the text on.
     */
    public void displayOptionalTileText(Graphics2D g2d, Tile tile) {
        // Do not bother when the text gets very small
        if (this.tinyFont == null) return;

        String text = null;
        int op = getClientOptions().getInteger(ClientOptions.DISPLAY_TILE_TEXT);
        switch (op) {
        case ClientOptions.DISPLAY_TILE_TEXT_NAMES:
            text = Messages.getName(tile);
            break;
        case ClientOptions.DISPLAY_TILE_TEXT_OWNERS:
            if (tile.getOwner() != null) {
                text = Messages.message(tile.getOwner().getCountryLabel());
            }
            break;
        case ClientOptions.DISPLAY_TILE_TEXT_REGIONS:
            if (tile.getRegion() != null) {
                if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)
                    && tile.getRegion().getName() == null) {
                    text = tile.getRegion().getSuffix();
                } else {
                    text = Messages.message(tile.getRegion().getLabel());
                }
            }
            break;
        case ClientOptions.DISPLAY_TILE_TEXT_EMPTY:
            break;
        default:
            logger.warning("displayTileText option " + op + " out of range");
            break;
        }

        final FontMetrics fm = g2d.getFontMetrics();
        g2d.setColor(Color.BLACK);
        g2d.setFont(this.tinyFont);
        if (text != null) {
            int b = getBreakingPoint(text);
            if (b == -1) {
                g2d.drawString(text,
                    (this.tileWidth - fm.stringWidth(text)) / 2,
                    (this.tileHeight - fm.getAscent()) / 2);
            } else {
                g2d.drawString(text.substring(0, b),
                    (this.tileWidth - fm.stringWidth(text.substring(0, b)))/2,
                    this.halfHeight - (fm.getAscent()*2)/3);
                g2d.drawString(text.substring(b+1),
                    (this.tileWidth - fm.stringWidth(text.substring(b+1)))/2,
                    this.halfHeight + (fm.getAscent()*2)/3);
            }
        }

        if (FreeColDebugger.debugDisplayCoordinates()) {
            String posString = tile.getX() + ", " + tile.getY();
            if (tile.getHighSeasCount() >= 0) {
                posString += "/" + Integer.toString(tile.getHighSeasCount());
            }
            g2d.drawString(posString,
                (this.tileWidth - fm.stringWidth(posString)) / 2,
                (this.tileHeight - fm.getAscent()) / 2);
        }
        String value = DebugUtils.getColonyValue(tile);
        if (value != null) {
            g2d.drawString(value,
                (this.tileWidth - fm.stringWidth(value)) / 2,
                (this.tileHeight - fm.getAscent()) / 2);
        }
    }

    /**
     * Draws the settlement sprite, if any, centered on the given tile.
     *
     * @param g2d The graphics on which to draw.
     * @param tile The tile to draw.
     * @param rop An optional rescale operation for fog of war.
     */
    public void displaySettlement(Graphics2D g2d, Tile tile, RescaleOp rop) {
        final Settlement settlement = tile.getSettlement();
        if (settlement == null) return;

        BufferedImage sImage = this.lib.getScaledSettlementImage(settlement);
        displayLargeCenteredImage(g2d, sImage, rop);

        if (!(settlement instanceof Colony) && !(settlement instanceof IndianSettlement)
            && !(settlement instanceof Fort)) {
            logger.warning("Bogus settlement: " + settlement);
        }
    }

    /**
     * Displays the given tile's items onto the given Graphics2D object.
     * Additions and improvements to Tile will be drawn.
     * Only works for explored tiles.
     *
     * @param g2d The Graphics2D object on which to draw the Tile.
     * @param tile The Tile to draw.
     * @param rop An optional RescaleOp for fog of war.
     * @param overlayImage The BufferedImage for the tile overlay.
     */
    public void displayTileItems(Graphics2D g2d, Tile tile, RescaleOp rop,
                                 BufferedImage overlayImage) {
        // ATTENTION: we assume that only overlays and forests
        // might be taller than a tile.
        
         // layer additions and improvements according to zIndex
        List<TileItem> tileItems = new ArrayList<>(tile.getCompleteItems());
        Collections.sort(tileItems, (a, b) -> {
            return Integer.valueOf(a.getZIndex()).compareTo(b.getZIndex());
        });
        int startIndex = 0;
        for (int index = startIndex; index < tileItems.size(); index++) {
            if (tileItems.get(index).getZIndex() < Tile.OVERLAY_ZINDEX) {
                displayTileItem(g2d, tile, rop, tileItems.get(index));
                startIndex = index + 1;
            } else {
                startIndex = index;
                break;
            }
        }
        // Tile Overlays (eg. hills and mountains)
        overlayImage = this.snow.getSprite(tile, overlayImage);
        if (overlayImage != null) {
            drawRescaled(g2d, overlayImage, rop,
                0, (this.tileHeight - overlayImage.getHeight()));
        }
        for (int index = startIndex; index < tileItems.size(); index++) {
            if (tileItems.get(index).getZIndex() < Tile.FOREST_ZINDEX) {
                displayTileItem(g2d, tile, rop, tileItems.get(index));
                startIndex = index + 1;
            } else {
                startIndex = index;
                break;
            }
        }
        // Forest
        if (tile.isForested()) {
            BufferedImage forestImage = this.snow.getSprite(tile,
                this.lib.getScaledForestImageForTile(tile));
            drawRescaled(g2d, forestImage, rop, 0, (this.tileHeight - forestImage.getHeight()));
        } else if (getClientOptions().getRange(ClientOptions.GRAPHICS_QUALITY) >= ClientOptions.GRAPHICS_QUALITY_HIGH) {
            drawForestCornerImages(tile, g2d);
        }
        
        // draw all remaining items
        for (TileItem ti : tileItems.subList(startIndex, tileItems.size())) {
            displayTileItem(g2d, tile, rop, ti);
        }
    }


    private void drawForestCornerImages(Tile tile, Graphics2D g1) {
        drawForestCornerImageFor(tile, g1, Direction.NW, Direction.NE, Direction.N);
        drawForestCornerImageFor(tile, g1, Direction.SW, Direction.SE, Direction.S);
        drawForestCornerImageFor(tile, g1, Direction.NE, Direction.SE, Direction.E);
        drawForestCornerImageFor(tile, g1, Direction.NW, Direction.SW, Direction.W);
    }

    private void drawForestCornerImageFor(Tile tile, Graphics2D g1, Direction d1, Direction d2, Direction d3) {
        if (tile.hasRiver()) {
            return;
        }
        final Tile tile1 = tile.getNeighbourOrNull(d1);
        if (tile1 == null || !tile1.isForested()) {
            return;
        }
        final Tile tile2 = tile.getNeighbourOrNull(d2);
        if (hasSameForestedTileType(tile1, tile2)) {
            final BufferedImage forestCornerImage = this.snow.getSprite(tile,
                lib.getForestCornerImage(tile1.getType(), d3));
            if (forestCornerImage != null) {
                g1.drawImage(forestCornerImage, 0, (this.tileHeight - forestCornerImage.getHeight()), null);
            }
        }
    }
    
    private boolean hasSameForestedTileType(Tile t1, Tile t2) {
        return t1 != null && t2 != null && t1.isForested() && t1.getType() == t2.getType();
    }

    /**
     * Draws the given TileItem on the given Tile.
     *
     * @param g2d The {@code Graphics} to draw to.
     * @param tile The {@code Tile} to draw from.
     * @param rop An optional RescaleOp for fog of war.
     * @param item The {@code TileItem} to draw.
     */
    private void displayTileItem(Graphics2D g2d, Tile tile, RescaleOp rop, TileItem item) {
        if (item instanceof TileImprovement) {
            TileImprovement ti = (TileImprovement)item;
            if (!ti.isComplete()) return;
            // A settlement hides cultivation, while roads remain continuous
            // beneath its ground and building layers. Keep the model intact.
            if (tile.hasSettlement() && "model.improvement.plow".equals(ti.getType().getId())) return;
            if (ti.isRoad()) {
                this.rp.displayRoad(g2d, tile, rop);
            } else if (ti.isRiver()) {
                if (getClientOptions().isRiverAnimationEnabled()) {
                    // Painted elsewhere.
                    return;
                }
                final BufferedImage img = this.lib.getAnimatedScaledRiverTerrainImage(tile, 0);
                if (img != null) {
                    drawRescaled(g2d, img, rop, 0, 0);
                }
            } else {
                BufferedImage img = this.lib.getTileImprovementImage(ti.getType().getId(),
                        tile.getX(), tile.getY());
                if (img != null) drawRescaled(g2d, img, rop, 0, 0);
            }
        } else if (item instanceof LostCityRumour) {
            displayCenteredImage(g2d,
                this.lib.getScaledImage(ImageLibrary.LOST_CITY_RUMOUR),
                rop);
        } else if (item instanceof Resource) {
            displayCenteredImage(g2d,
                this.lib.getScaledResourceImage((Resource)item),
                rop);
        }
    }
}
