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

package net.sf.freecol.client.gui;

import static net.sf.freecol.common.util.CollectionUtils.alwaysTrue;
import static net.sf.freecol.common.util.CollectionUtils.makeUnmodifiableList;
import static net.sf.freecol.common.util.CollectionUtils.transform;
import static net.sf.freecol.common.util.StringUtils.lastPart;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.stream.Collectors;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;

import net.miginfocom.layout.PlatformDefaults;
import net.miginfocom.layout.UnitValue;
import net.sf.freecol.FreeCol;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.MapTransform;
import net.sf.freecol.client.control.SoundController;
import net.sf.freecol.client.gui.animation.Animation;
import net.sf.freecol.client.gui.animation.Animations;
// Special dialogs and panels
import net.sf.freecol.client.gui.dialog.ClientOptionsDialog;
import net.sf.freecol.client.gui.dialog.FreeColDialog;
import net.sf.freecol.client.gui.dialog.Parameters;
import net.sf.freecol.client.gui.mapviewer.GUIMessage;
import net.sf.freecol.client.gui.mapviewer.MapAsyncPainter;
import net.sf.freecol.client.gui.mapviewer.MapViewer;
import net.sf.freecol.client.gui.mapviewer.MapViewerBounds;
import net.sf.freecol.client.gui.mapviewer.MapViewerState;
import net.sf.freecol.client.gui.mapviewer.TileViewer;
import net.sf.freecol.client.gui.panel.ColonyPanel;
import net.sf.freecol.client.gui.panel.CornerMapControls;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.client.gui.panel.EuropePanel;
import net.sf.freecol.client.gui.panel.FreeColPanel;
import net.sf.freecol.client.gui.panel.InformationPanel;
import net.sf.freecol.client.gui.panel.MapControls;
import net.sf.freecol.client.gui.panel.MapEditorToolboxPanel;
import net.sf.freecol.client.gui.panel.MapEditorTransformPanel;
import net.sf.freecol.client.gui.panel.PurchasePanel;
import net.sf.freecol.client.gui.panel.RecruitPanel;
import net.sf.freecol.client.gui.panel.StartGamePanel;
import net.sf.freecol.client.gui.panel.StatusPanel;
import net.sf.freecol.client.gui.panel.TradeRouteInputPanel;
import net.sf.freecol.client.gui.panel.TrainPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.client.gui.panel.report.LabourData.UnitData;
import net.sf.freecol.client.gui.plaf.FreeColLookAndFeel;
import net.sf.freecol.client.gui.plaf.FreeColToolTipUI;
import net.sf.freecol.common.FreeColException;
import net.sf.freecol.common.MemoryManager;
import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.metaserver.ServerInfo;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.FreeColObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.HighScore;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Monarch.MonarchAction;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeRoute;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TypeCountMap;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.option.LanguageOption;
import net.sf.freecol.common.option.LanguageOption.Language;
import net.sf.freecol.common.option.Option;
import net.sf.freecol.common.option.OptionGroup;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.Introspector;
import net.sf.freecol.common.util.Utils;


/**
 * A wrapper providing functionality for the overall GUI using Java Swing.
 */
public class SwingGUI extends GUI {

    /** A rough position to place dialogs and panels on the canvas. */
    public static enum PopupPosition {
        ORIGIN,
        CENTERED,
        CENTERED_LEFT,
        CENTERED_RIGHT,
        LOWER_LEFT,
        LOWER_RIGHT,
        UPPER_LEFT,
        UPPER_RIGHT,
        LEFT,
        RIGHT,
        
        /**
         * Places centered even this means overlapping components.
         */
        CENTERED_FORCED
    }

    /** European subpanel classes. */
    private static final List<Class<? extends FreeColPanel>> EUROPE_CLASSES
        = makeUnmodifiableList(RecruitPanel.class,
                               PurchasePanel.class,
                               TrainPanel.class);

    /** Number of pixels that must be moved before a goto is enabled. */
    private static final int DRAG_THRESHOLD = 16;

    /** The graphics device to display to. */
    private final GraphicsDevice graphicsDevice;

    /** A persistent image cache. */
    private final ImageCache imageCache;
    private long imageCacheResourceVersion = ResourceManager.getResourceVersion();
    private long heraldryPreparedVersion = -1;

    /** The fixed/unscaled image library used by panels et al. */
    private ImageLibrary fixedImageLibrary;
    
   /** The scaled image library used by the map. */
    private ImageLibrary scaledImageLibrary;

    /**
     * This is the TileViewer instance used for tiles in panels.
     * It uses the fixed ImageLibrary.
     */
    private TileViewer tileViewer;

    /**
     * The MapViewer instance used by canvas to paint the main map.
     * This does need to be scaled.
     */
    private MapViewer mapViewer;

    /** The various sorts of map controls. */
    private MapControls mapControls;

    /** The canvas that implements much of the functionality. */
    private Canvas canvas;

    /** The widgets wrapper that handles specific panels and dialogs. */
    private Widgets widgets;

    /** Where the map was drag-clicked. */
    private Point dragPoint;

    /** Has a goto operation started? */
    /** What to do with the tile that the player chooses, if any. */
    private Consumer<Tile> tileChoice = null;

    private boolean gotoStarted = false;
    private net.sf.freecol.common.model.Map.PathSearch gotoSearch;
    private javax.swing.Timer gotoSearchTimer;
    private Unit gotoRequestUnit;
    private Tile gotoRequestStart, gotoRequestTile;
    private int gotoRequestMoves, gotoRequestTurn;
    private boolean gotoCommitRequested;

    /** Map clicks select/interact; only explicit navigation may reposition the camera. */
    private boolean mapClickSelection;

    /** The region whose name is under the mouse, and may it be renamed? */
    private Region hoverRegion;
    private boolean hoverRename;


    /**
     * Create the GUI.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public SwingGUI(FreeColClient freeColClient) {
        super(freeColClient);

        this.graphicsDevice = Utils.getGoodGraphicsDevice();
        if (this.graphicsDevice == null) {
            FreeCol.fatal(logger, "Could not find a GraphicsDevice!");
        }
        
        final float scaleFactor = determineScaleFactorUsingClientOptions(Utils.determineDpi(graphicsDevice));
        this.imageCache = new ImageCache();
        this.scaledImageLibrary = new ImageLibrary(constrainToMaxMapScale(scaleFactor), this.imageCache);
        this.fixedImageLibrary = new ImageLibrary(scaleFactor, this.imageCache);
        this.tileViewer = new TileViewer(freeColClient, fixedImageLibrary);
        // Defer remaining initializations, possibly to startGUI
        this.mapViewer = null;
        this.mapControls = null;
        this.canvas = null;
        this.widgets = null;
        this.dragPoint = null;
        
        configureMigLayout(scaleFactor);
        
        logger.info("GUI constructed using scale factor " + scaleFactor);
    }


    private void configureMigLayout(final float scaleFactor) {
        /*
         * We should avoid having platform dependent layout and behavior
         * since this introduces platform specific bugs. Using the defaults
         * in GNOME as the basis regardless of platform.
         */
        PlatformDefaults.setPlatform(PlatformDefaults.GNOME);
        
        /*
         * This scales the numbers without units using the current
         * interface scaleFactor. We can use "px" as a unit when we want to
         * provide a size regardless of the current scaling factor.
         */
        PlatformDefaults.setHorizontalScaleFactor(scaleFactor);
        PlatformDefaults.setVerticalScaleFactor(scaleFactor);
        
        PlatformDefaults.setMinimumButtonWidth(new UnitValue(48, UnitValue.LPX, null));
    }


    // Internals

    /**
     * Perform a single animation.
     *
     * @param a The {@code Animation} to perform.
     * @param unitLabel The unit label to animate.
     */
    private void animate(Animation a, JLabel unitLabel) {
        Rectangle bounds = unitLabel.getBounds();
        for (Tile t : a.getTiles()) {
            Point position = mapViewer.getMapViewerState().getUnitAnimator()
                .getAnimationPosition(unitLabel, t);
            bounds.add(new Rectangle(position, unitLabel.getSize()));
        }
        // Include the small recoil offset of combat animations.
        int padding = scaledImageLibrary.scaleInt(8);
        bounds.grow(padding, padding);
        Rectangle dirty = bounds.intersection(canvas.getVisibleRect());
        a.executeWithLabel(unitLabel, () -> canvas.paintImmediately(dirty));
    }
    
    /**
     * Perform some animations.
     *
     * @param animations The {@code Animation}s to perform.
     * @param follow Whether to move the camera to the action.
     */
    private void animations(final List<Animation> animations, boolean follow) {
        if (animations.isEmpty()) return;

        invokeNowOrWait(() -> {
            final MapViewerBounds bounds = mapViewer.getMapViewerBounds();
            final List<Tile> allTiles = animations
                    .stream()
                    .map(a -> a.getTiles())
                    .flatMap(Collection::stream)
                    .collect(Collectors.toList());
            if (!canvas.isShowing() || (!follow && allTiles.stream().noneMatch(bounds::isTileInViewport))) {
                return;
            }

            boolean cameraMoved = follow && getClientOptions().getBoolean(ClientOptions.ALWAYS_CENTER)
                && bounds.setFocus(allTiles.get(0));
            final Tile originalFocus = bounds.getFocus();
            if (follow && allTiles.stream().noneMatch(bounds::isTileInViewport)) {
                cameraMoved |= bounds.setFocus(allTiles.get(0));
            }
            final List<JLabel> animatedUnitLabels = prepareUnitLabelsForAnimation(animations);
            try {
                mapViewer.getMapViewerRepaintManager().markAsDirty(allTiles);
                if (cameraMoved) paintImmediately();
                for (int i=0; i<animations.size(); i++) {
                    animate(animations.get(i), animatedUnitLabels.get(i));
                }
            } finally {
                boolean restoredFocus = follow && mapViewer.getMapViewerState().getActiveUnit() != null
                    && bounds.setFocus(originalFocus);
                for (int i=0; i<animations.size(); i++) {
                    final Unit unit = animations.get(i).getUnit();
                    final JLabel unitLabel = animatedUnitLabels.get(i);
                    releaseUnitOutForAnimation(unit, unitLabel);
                }
                mapViewer.getMapViewerRepaintManager().markAsDirty(allTiles);
                if (restoredFocus) {
                    repaint();
                } else {
                    for (Tile tile : allTiles) canvas.repaint(bounds.calculateDrawnTileBounds(tile));
                }
            }
        });
    }


    private void releaseUnitOutForAnimation(final Unit unit, final JLabel unitLabel) {
        this.mapViewer.getMapViewerState().getUnitAnimator().releaseUnitOutForAnimation(unit);
        if (!this.mapViewer.getMapViewerState().getUnitAnimator().isOutForAnimation(unit)) {
            this.canvas.animationLabel(unitLabel, false);
        }
    }

    private List<JLabel> prepareUnitLabelsForAnimation(final List<Animation> animations) {
        final List<JLabel> animatedUnitLabels = new ArrayList<>();
        for (Animation a : animations) {
            // Get the unit label, add to canvas if not already there, and
            // update the animation with the locations for the label for each
            // of the animation's tiles
            
            final Unit unit = a.getUnit();
            boolean newLabel = !this.mapViewer.getMapViewerState().getUnitAnimator().isOutForAnimation(unit);
            JLabel unitLabel = this.mapViewer.getMapViewerState().getUnitAnimator().enterUnitOutForAnimation(unit, a.getFacing());
            animatedUnitLabels.add(unitLabel);
            List<Point> points = transform(a.getTiles(), alwaysTrue(),
                    (t) -> this.mapViewer.getMapViewerState().getUnitAnimator().getAnimationPosition(unitLabel, t));
            a.setPoints(points);
            unitLabel.setLocation(points.get(0)); // set location before adding
            if (newLabel) {
                this.canvas.animationLabel(unitLabel, true);
            }
        }
        return animatedUnitLabels;
    }
    
    /**
     * Gets the point at which the map was clicked for a drag.
     *
     * @return The Point where the mouse was initially clicked.
     */
    private Point getDragPoint() {
        return this.dragPoint;
    }

    /**
     * Sets the point at which the map was clicked for a drag.
     *
     * @param x The mouse x position.
     * @param y The mouse y position.
     */
    private void setDragPoint(int x, int y) {
        this.dragPoint = new Point(x, y);
    }
    
    private void clearDrag() {
        this.dragPoint = null;
    }

    /**
     * Is mouse movement differnce above the drag threshold?
     *
     * @param x The new mouse x position.
     * @param y The new mouse y position.
     * @return True if the mouse has been dragged.
     */
    public boolean isDrag(int x, int y) {
        final Point drag = getDragPoint();
        if (drag == null) return false;
        int deltaX = Math.abs(x - drag.x);
        int deltaY = Math.abs(y - drag.y);
        return deltaX >= DRAG_THRESHOLD || deltaY >= DRAG_THRESHOLD;
    }

    /**
     * Change the view mode.
     *
     * Always stop the blinking cursor if leaving MOVE_UNITS mode,
     * but leave turning it on to changeActiveUnit, as there is no
     * point enabling it if the active unit is null.     
     *
     * @param newViewMode The new {@code ViewMode}.
     * @return True if the view mode changed.
     */
    private boolean changeViewMode(ViewMode newViewMode) {
        ViewMode oldViewMode = getViewMode();
        if (newViewMode == oldViewMode) return false;
        this.mapViewer.getMapViewerState().setViewMode(newViewMode);
        return true;
    }

    /**
     * Change the active unit.
     *
     * If the unit changes, cancel any current gotos.
     *
     * @param newUnit The new active {@code Unit}.
     * @return True if the active unit changed.
     */
    private boolean changeActiveUnit(Unit newUnit) {
        final Unit oldUnit = getActiveUnit();
        
        if (!mapClickSelection && newUnit != null
        		&& newUnit.hasTile()
        		&& !mapViewer.getMapViewerBounds().onScreen(newUnit.getTile())) {
        	this.mapViewer.getMapViewerBounds().setFocus(newUnit.getTile());
        	mapViewer.getMapViewerRepaintManager().markAsDirty(newUnit.getTile());
        	if (this.mapControls != null) {
        	    this.mapControls.updateMinimap();
        	}
        	repaint();
        }
        
        if (newUnit == oldUnit) return false;
        
        this.mapViewer.getMapViewerState().setActiveUnit(newUnit);
        clearGotoPath();
        // The old stack may expose a different unit now. Cursor movement alone
        // no longer invalidates terrain, so invalidate actual unit-image changes here.
        if (oldUnit != null && oldUnit.hasTile()) refreshTile(oldUnit.getTile());
        return true;
    }
    
    /**
     * {@inheritDoc}
     */
    public void setRangedAttackMode(boolean rangedAttackMode) {
        final MapViewerState mvs = this.mapViewer.getMapViewerState();
        if (mvs.isRangedAttackMode() == rangedAttackMode) {
            return;
        }
        mvs.setRangedAttackMode(rangedAttackMode);
        refresh();
    }
    
    /**
     * {@inheritDoc}
     */
    public void toggleRangedAttackMode() {
        setRangedAttackMode(!this.mapViewer.getMapViewerState().isRangedAttackMode());
    }

    /**
     * Change the selected tile.
     *
     * Also moves the focus tile to the selected tile if it differs
     * and either is not on screen, or with the focus override.
     *
     * Moving the selected tile repaints the cursor overlay. The retained
     * terrain images remain valid; unit-stack changes are invalidated separately.
     *
     * @param newTile The new {@code Tile} to select.
     * @param refocus If true force a refocus on all tile changes.
     * @return True if the tile was changed.
     */
    private boolean changeSelectedTile(Tile newTile, boolean refocus) {
        final Tile oldTile = getSelectedTile();
        final Tile oldFocus = getFocus();
        refocus = !mapClickSelection && newTile != null
            && newTile != oldFocus
            && (oldFocus == null || refocus
                || !this.mapViewer.getMapViewerBounds().onScreen(newTile));
        if (refocus) setFocus(newTile);
        if (newTile == oldTile) return false;
        this.mapViewer.getMapViewerState().setSelectedTile(newTile);
        // The selection cursor is painted after the retained map buffers. Neither
        // terrain, coasts nor ownership pixels changed when the cursor moved.
        repaint();
        return true;
    }

    /**
     * Finish a view mode change.
     *
     * @param update Update the map controls if true.
     */
    private void changeDone(boolean update) {
        changeDone(update, true);
    }

    private void changeDone(boolean update, boolean refreshActiveUnit) {
        final boolean cursorShouldBlink = getViewMode() == ViewMode.MOVE_UNITS && getActiveUnit() != null;
        mapViewer.getMapViewerState().setCursorBlinking(cursorShouldBlink);
            
        if (update) {
            updateMapControls();
            final Unit activeUnit = getActiveUnit();
            if (refreshActiveUnit && activeUnit != null) {
                refreshTile(activeUnit.getTile());
            }
            repaint();
        }
        updateMenuBar();
    }

    /**
     * Get the map scale.
     *
     * Used by:
     *
     * @return The scale for the (rescalable) map.
     */
    private final float getMapScale() {
        ImageLibrary lib = this.scaledImageLibrary;
        return (lib == null) ? 1.0f : lib.getScaleFactor();
    }

    /**
     * Get a rough position to place a dialog given a tile which we wish
     * to remain visible.
     *
     * @param tile The {@code Tile} to expose.
     * @return A suitable {@code PopupPosition}.
     */
    private PopupPosition getPopupPosition(Tile tile) {
        if (tile == null) return PopupPosition.CENTERED;
        if (mapClickSelection) {
            Point point = this.mapViewer.getMapViewerBounds().calculateTilePosition(tile, true);
            if (point == null) return PopupPosition.CENTERED;
            return point.x < getMapViewDimension().width / 2
                ? PopupPosition.CENTERED_RIGHT : PopupPosition.CENTERED_LEFT;
        }
        int where = this.mapViewer.getMapViewerBounds().setOffsetFocus(tile);
        repaint();
        return (where > 0) ? PopupPosition.CENTERED_LEFT
            : (where < 0) ? PopupPosition.CENTERED_RIGHT
            : PopupPosition.CENTERED;
    }
    
    /**
     * Update the path for the active unit.
     */
    private void updateUnitPath() {
        final Unit active = getActiveUnit();
        if (active == null) {
            setUnitPath(null);
            return;
        }

        Location destination = active.getDestination();
        PathNode path = null;
        if (destination != null
            && !((FreeColGameObject)destination).isDisposed()
            && !active.isAtLocation(destination)) {
            try {
                path = active.findPath(destination);
            } catch (Exception e) {
                logger.log(Level.WARNING, "Path fail", e);
                active.setDestination(null);
            }
        }
        setUnitPath(path);
    }

    /**
     * Starts a goto operation.
     */
    private void startGoto() {
        cancelGotoSearch();
        this.gotoStarted = true;
        this.canvas.setCursor(Canvas.GO_CURSOR);
        if (this.mapViewer.getMapViewerState().changeGotoPath(null)) {
            repaint();
        }
    }

    /**
     * Stops any ongoing goto operation.
     *
     * @return The old goto path if any.
     */
    private PathNode stopGoto() {
        PathNode ret = (this.gotoStarted) ? this.mapViewer.getMapViewerState().getGotoPath() : null;
        cancelGotoSearch();
        this.gotoStarted = false;
        this.canvas.setCursor(null);
        if (this.mapViewer.getMapViewerState().changeGotoPath(null)) {
            repaint();
        }
        return ret;
    }

    /**
     * Update the current goto to a given tile.
     *
     * @param tile The new goto {@code Tile}.
     */     
    private void updateGotoTile(Tile tile) {
        final Unit unit = getActiveUnit();
        if (gotoCommitRequested) return; // A released/clicked destination must not follow later mouse moves.
        if (tile == null || unit == null) {
            clearGotoPath();
        } else if (isGotoStarted()) {
            if (unit == gotoRequestUnit && tile == gotoRequestTile && unit.getTile() == gotoRequestStart
                && unit.getMovesLeft() == gotoRequestMoves && getGame().getTurn().getNumber() == gotoRequestTurn) return;
            cancelGotoSearch();
            gotoRequestUnit = unit;
            gotoRequestStart = unit.getTile();
            gotoRequestTile = tile;
            gotoRequestMoves = unit.getMovesLeft();
            gotoRequestTurn = getGame().getTurn().getNumber();
            if (mapViewer.getMapViewerState().changeGotoPath(null)) repaint();
            // Unknown frontier tiles are handled by findPath's existing wrapper.
            // Their terrain type is deliberately absent from the client model.
            if (unit.getTile() == tile
                || (tile.isExplored() && !unit.getSimpleMoveType(tile).isLegal())) return;
            gotoSearch = getGame().getMap().createMapPathSearch(unit, tile);
            if (gotoSearch == null) {
                // Rare Europe/embark cases still use the established path wrapper.
                if (mapViewer.getMapViewerState().changeGotoPath(unit.findPath(tile))) repaint();
            } else {
                if (gotoSearchTimer == null) {
                    gotoSearchTimer = new javax.swing.Timer(1, event -> advanceGotoSearch());
                    gotoSearchTimer.setCoalesce(true);
                }
                advanceGotoSearch();
            }
        }
    }

    private void cancelGotoSearch() {
        if (gotoSearchTimer != null) gotoSearchTimer.stop();
        gotoSearch = null;
        gotoRequestUnit = null;
        gotoRequestStart = gotoRequestTile = null;
        gotoCommitRequested = false;
    }

    private void advanceGotoSearch() {
        if (gotoSearch == null) return;
        Unit unit = gotoRequestUnit;
        if (getGame() == null || unit == null || gotoRequestStart == null || unit.getGame() != getGame()
            || !isGotoStarted() || unit != getActiveUnit() || unit.isDisposed()
            || unit.getTile() != gotoRequestStart || unit.getMovesLeft() != gotoRequestMoves
            || getGame().getMap() != gotoRequestStart.getMap()
            || getGame().getTurn().getNumber() != gotoRequestTurn) {
            cancelGotoSearch();
            if (mapViewer.getMapViewerState().changeGotoPath(null)) repaint();
            return;
        }
        // Yield between A* nodes. No extra thread races with the changing game model.
        if (gotoSearch.advance(4_000_000L)) {
            PathNode path = gotoSearch.getPath();
            gotoSearch = null;
            gotoSearchTimer.stop();
            if (mapViewer.getMapViewerState().changeGotoPath(path)) repaint();
            if (gotoCommitRequested) {
                gotoCommitRequested = false;
                traverseGotoPath();
            }
        } else {
            gotoSearchTimer.start();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void paintImmediately() {
        this.canvas.paintImmediately(this.canvas.getBounds());
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public MapAsyncPainter useMapAsyncPainter() {
        canvas.updateRepaintTimer(true);
        return mapViewer.useMapAsyncPainter();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void stopMapAsyncPainter() {
        canvas.updateRepaintTimer(false);
        mapViewer.stopMapAsyncPainter();
    }


    /**
     * Schedule a tile to be repainted.
     *
     * @param tile The {@code tile} to paint.
     */
    @Override
    public void refreshTile(Tile tile) {
        if (tile != null) {
            mapViewer.getMapViewerRepaintManager().markAsDirty(tile);
            
            /*
             * XXX: Find a better way to support updating the "modern" settlement label:
             */
            if (tile.hasSettlement()) {
                mapViewer.getMapViewerRepaintManager().markAsDirty(tile.getSurroundingTiles(1, 1));
            }
            
            if (this.mapControls != null) {
                this.mapControls.updateMinimap();
            }
            
            this.canvas.repaint();
        }
    }

    /**
     * Reset the map zoom and refresh the canvas.
     */
    private void resetMapZoom() {
        if (this.scaledImageLibrary.getScaleFactor() != constrainToMaxMapScale(fixedImageLibrary.getScaleFactor())) {
            changeMapScale(fixedImageLibrary.getScaleFactor());
        }
    }
   

    // Implement GUI

    // Simple accessors

    /**
     * {@inheritDoc}
     */
    @Override
    public ImageLibrary getFixedImageLibrary() {
        return this.fixedImageLibrary;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ImageLibrary getScaledImageLibrary() {
        return this.scaledImageLibrary;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isWindowed() {
        return this.canvas.isWindowed();
    }


    // Invocation methods

    /**
     * {@inheritDoc}
     */
    @Override
    public void invokeNowOrLater(Runnable runnable) {
        if (SwingUtilities.isEventDispatchThread()) {
            runnable.run();
        } else {
            SwingUtilities.invokeLater(runnable);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invokeNowOrWait(Runnable runnable) {
        if (SwingUtilities.isEventDispatchThread()) {
            runnable.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(runnable);
            } catch (Exception ex) {
                logger.log(Level.WARNING, "Client GUI interaction", ex);
            }
        }
    }


    // Initialization and teardown

    /**
     * {@inheritDoc}
     */
    @Override
    public void changeWindowedMode() {
        this.canvas.toggleFrame();
    }

    /** 
     * {@inheritDoc}
     */
    @Override
    public void installLookAndFeel(String fontName) throws FreeColException {
        final int dpi = Utils.determineDpi(graphicsDevice);
        final int fontSize = determineMainFontSizeUsingClientOptions(dpi);
        FontLibrary.setMainFontSize(fontSize);
        FreeColImageBorder.setScaleFactor(fixedImageLibrary.getScaleFactor());
        FreeColToolTipUI.setFontScaling(FontLibrary.getFontScaling());
        
        FreeColLookAndFeel fclaf = new FreeColLookAndFeel();
        FreeColLookAndFeel.install(fclaf);
        Font font = FontLibrary.createMainFont(fontName);
        if (font == null) {
            throw new FreeColException("Unable to create main font: "
                + fontName);
        }
        FreeColLookAndFeel.setScaleFactor(fixedImageLibrary.getScaleFactor());
        FreeColLookAndFeel.installFont(font);
        Utility.initStyleContext(font);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void quitGUI() {
        if (this.canvas != null) {
            this.canvas.quit();
        }
    }

    /** 
     * {@inheritDoc}
     */
    @Override
    public void reconnectGUI(Unit active, Tile tile) {
        fixedImageLibrary.prepareHeraldryImages(getGame().getLivePlayerList(), false);
        this.canvas.requestFocusInWindow();
        this.canvas.initializeInGame();
        closeMenus();
        clearGotoPath();
        this.canvas.resetMenuBar();
        resetMapZoom(); // This should refresh the map
        // Update the view, somehow.  Try really hard to find a tile
        // to focus on
        if (active != null) {
            changeView(active, false);
            if (active.hasTile()) {
                tile = active.getTile();
            } else if (active.getOwner().getFallbackTile() != null) {
                tile = active.getOwner().getFallbackTile();
                changeView(tile);
            }
        } else if (tile != null) {
            changeView(tile);
        } else {
            changeView((Unit)null, false);
        }
        this.mapViewer.getMapViewerBounds().setFocus(tile);

        enableMapControls(false);
        enableMapControls(getGame() != null && getGame().getMap() != null && getClientOptions().getBoolean(ClientOptions.DISPLAY_MAP_CONTROLS));

        refresh();
    }
        
    /**
     * {@inheritDoc}
     */
    @Override
    public void removeInGameComponents() {
        changeActiveUnit(null);
        changeSelectedTile(null, false);
        this.canvas.removeInGameComponents();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showOpeningVideo(final String userMsg, Runnable callback) {
        final boolean play = getFreeColClient().getSoundController()
            .canPlaySound();
        this.canvas.playVideo("video.opening", !play, callback);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void startGUI(final Dimension desiredWindowSize) {
        final FreeColClient fcc = getFreeColClient();
        final ClientOptions opts = getClientOptions();
        this.mapControls = new CornerMapControls(fcc);
        
        final ActionListener al = (ActionEvent ae) -> {
            final Tile tile = mapViewer.getMapViewerState().getCursorTile();
            if (tile != null) {
                //mapViewer.getMapViewerRepaintManager().markAsDirty(tile);
                // Repaint as part of normal animation.
                //this.canvas.repaint();
            }
        };
        
        this.mapViewer = new MapViewer(fcc, this.scaledImageLibrary, al);
        this.canvas = new Canvas(getFreeColClient(), this.graphicsDevice,
                                 desiredWindowSize, this.mapViewer,
                                 this.mapControls);
        this.widgets = new Widgets(fcc, this.canvas);

        // Now that there is a canvas, prepare for language changes.
        opts.getOption(ClientOptions.LANGUAGE, LanguageOption.class)
            .addPropertyChangeListener((PropertyChangeEvent e) -> {
                Language language = (Language)e.getNewValue();
                logger.info("Set language to: " + language);
                if (Messages.AUTOMATIC.equalsIgnoreCase(language.getKey())) {
                    showInformationPanel("info.autodetectLanguageSelected");
                } else {
                    Locale l = language.getLocale();
                    Messages.loadMessageBundle(l);
                    Messages.loadActiveModMessageBundle(getClientOptions().getActiveMods(), l);
                    showInformationPanel(StringTemplate
                        .template("info.newLanguageSelected")
                        .addName("%language%", l.getDisplayName()));
                }
            });
        // No longer doing anything special for pmoffscreen et al as
        // changing these in-game does not change the now initialized
        // graphics pipeline.
        this.mapViewer.getMapViewerState().setCursorBlinking(true);
        logger.info("GUI started.");
    }
    
    @Override
    public Dimension getMapViewDimension() {
        return canvas.getSize();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void startMapEditorGUI() {
        resetMapZoom(); // Reset zoom to the default
        mapViewer.getMapViewerState().setActiveUnit(null);
        this.canvas.startMapEditorGUI();
        enableEditorToolboxPanel(getGame() != null && getGame().getMap() != null);
        enableEditorTransformPanel(getGame() != null && getGame().getMap() != null);
        enableMapControls(getGame() != null && getGame().getMap() != null && getClientOptions().getBoolean(ClientOptions.DISPLAY_MAP_CONTROLS));
        updateMenuBar();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void enableEditorToolboxPanel(boolean shouldDisplayPanel) {
        final MapEditorToolboxPanel panel = this.canvas.getExistingFreeColPanel(MapEditorToolboxPanel.class);
        if (shouldDisplayPanel && panel == null) {
            this.canvas.showMapEditorToolboxPanel();
        } else if (!shouldDisplayPanel && panel != null) {
            this.canvas.removeFromCanvas(panel);
        } // else: ignore.
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isShowingMapEditorToolboxPanel() {
        return this.canvas.isAddedAsPanelFrameOrIcon(MapEditorToolboxPanel.class);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void enableEditorTransformPanel(boolean shouldDisplayPanel) {
        final MapEditorTransformPanel panel = this.canvas.getExistingFreeColPanel(MapEditorTransformPanel.class);
        if (shouldDisplayPanel && panel == null) {
            this.canvas.showMapEditorTransformPanel();
        } else if (!shouldDisplayPanel && panel != null) {
            this.canvas.removeFromCanvas(panel);
        } // else: ignore.
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isShowingMapEditorTransformPanel() {
        return this.canvas.isAddedAsPanelFrameOrIcon(MapEditorTransformPanel.class);
    }


    // Animation handling

    /**
     * {@inheritDoc}
     */
    @Override
    public void animateUnitAttack(Unit attacker, Unit defender,
                                  Tile attackerTile, Tile defenderTile,
                                  boolean success) {
        animations(Animations.unitAttack(getFreeColClient(),
                                         attacker, defender,
                                         attackerTile, defenderTile,
                                         success, getMapScale()),
                   getMyPlayer().owns(attacker) || getMyPlayer().owns(defender));
        refreshTilesForUnit(attacker, attackerTile, defenderTile);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void animateUnitMove(Unit unit, Tile srcTile, Tile dstTile) {
        boolean ownUnit = getMyPlayer().owns(unit);
        animations(Animations.unitMove(getFreeColClient(), unit, srcTile, dstTile), ownUnit);
        if (ownUnit) refreshTilesForUnit(unit, srcTile, dstTile);
    }
    
    /**
     * Refreshes and repaints the unit and tiles.
     * 
     * @param unit The {@code Unit} that may have moved, and which we should
     *      use the line-of-sight for invalidating tiles.
     * @param srcTile The source for the unit.
     * @param dstTile The destination tile for the unit.
     */
    private void refreshTilesForUnit(Unit unit, Tile srcTile, Tile dstTile) {
        if (unit != null && srcTile != null) {
            final List<Tile> possibleDirtyTiles = srcTile.getSurroundingTiles(0, unit.getLineOfSight());
            mapViewer.getMapViewerRepaintManager().markAsDirty(possibleDirtyTiles);
        }
        if (unit != null && dstTile != null) {
            final List<Tile> possibleDirtyTiles = dstTile.getSurroundingTiles(0, unit.getLineOfSight());
            mapViewer.getMapViewerRepaintManager().markAsDirty(possibleDirtyTiles);
        }
        
        if (this.mapControls != null) {
            this.mapControls.updateMinimap();
        }
        
        repaint();
    }


    // Dialog primitives

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean confirm(Tile tile, StringTemplate tmpl, ImageIcon icon,
                           String okKey, String cancelKey) {
        return this.widgets.confirm(tmpl, icon, okKey, cancelKey,
                                    getPopupPosition(tile));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected <T> T getChoice(Tile tile, StringTemplate tmpl, ImageIcon icon,
                              String cancelKey, List<ChoiceItem<T>> choices) {
        return this.widgets.getChoice(tmpl, icon, cancelKey, choices,
                                      getPopupPosition(tile));
    }

    @Override
    public Player getPlayerChoice(StringTemplate prompt, List<Player> players) {
        return this.widgets.getPlayerChoice(prompt, players);
    }

    @Override
    public UnitType getUnitTypeChoice(List<UnitType> unitTypes) {
        return this.widgets.getUnitTypeChoice(unitTypes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T getImageChoice(StringTemplate prompt,
                                List<ChoiceItem<T>> choices) {
        return this.widgets.getImageChoice(prompt, choices);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getInput(Tile tile, StringTemplate tmpl, String defaultValue,
                           String okKey, String cancelKey) {
        return this.widgets.getInput(tmpl, defaultValue, okKey, cancelKey,
                                     getPopupPosition(tile));
    }


    // Focus control

    /**
     * {@inheritDoc}
     */
    @Override
    public Tile getFocus() {
        return this.mapViewer.getMapViewerBounds().getFocus();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public Point getFocusMapPoint() {
        return this.mapViewer.getMapViewerBounds().getFocusMapPoint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setFocus(Tile tileToFocus) {
        this.mapViewer.getMapViewerBounds().setFocus(tileToFocus);
        repaint();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void setFocusMapPoint(Point pointToFocus) {
        this.mapViewer.getMapViewerBounds().setFocusMapPoint(pointToFocus);
        repaint();
    }


    // MapControls

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canZoomInMapControls() {
        if (this.mapControls == null) return false;
        return this.mapControls.canZoomInMapControls();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canZoomOutMapControls() {
        if (this.mapControls == null) return false;
        return this.mapControls.canZoomOutMapControls();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void enableMapControls(boolean enable) {
        if (this.mapControls == null) return;
        if (enable) {
            updateMapControls();
            this.canvas.addMapControls();
        } else {
            this.canvas.removeMapControls();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void miniMapToggleViewControls() {
        if (this.mapControls == null) {
            return;
        }
        getFreeColClient().toggleClientOption(ClientOptions.MINIMAP_TOGGLE_BORDERS);
        this.mapControls.updateMinimap();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void miniMapToggleFogOfWarControls() {
        if (this.mapControls == null) {
            return;
        }
        getFreeColClient().toggleClientOption(ClientOptions.MINIMAP_TOGGLE_FOG_OF_WAR);
        this.mapControls.updateMinimap();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateMapControls() {
        if (this.mapControls == null) return;
        this.mapControls.update(getViewMode(), getActiveUnit(),
                                getSelectedTile());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void zoomInMapControls() {
        if (this.mapControls == null) return;
        this.mapControls.zoomIn();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void zoomOutMapControls() {
        if (this.mapControls == null) return;
        this.mapControls.zoomOut();
    }


    // Menu handling
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void closeMenus() {
        this.canvas.closeMenus();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void resetMenuBar() {
        this.canvas.resetMenuBar();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void updateMenuBar() {
        this.canvas.updateMenuBar();
        EuropePanel europe = this.canvas.getExistingFreeColPanel(EuropePanel.class);
        if (europe != null) europe.refresh();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showPopupMenu(JPopupMenu menu, int x, int y) {
        menu.show(this.canvas, x, y);
    }


    // Path handling

    /**
     * {@inheritDoc}
     */
    @Override
    public void setUnitPath(PathNode path) {
        this.mapViewer.getMapViewerState().setUnitPath(path);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void chooseTile(Set<Tile> good, StringTemplate hint,
                           Consumer<Tile> action) {
        if (isGotoStarted()) stopGoto();
        this.tileChoice = action;
        this.mapViewer.getMapViewerState().setChoice(good);
        repaint();
        showInformationPanel(hint);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tileChosen(Tile tile) {
        final Consumer<Tile> action = this.tileChoice;
        if (action == null) return false;
        final Set<Tile> good = this.mapViewer.getMapViewerState().getChoice();
        // Another place: they can still choose
        if (tile != null && !good.contains(tile)) return true;
        this.tileChoice = null;
        this.mapViewer.getMapViewerState().setChoice(null);
        repaint();
        if (tile != null) SwingUtilities.invokeLater(() -> action.accept(tile));
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void activateGotoPath() {
        Unit unit = getActiveUnit();
        if (unit == null) return;

        // Enter "goto mode" if not already activated; otherwise cancel it
        if (isGotoStarted()) {
            clearGotoPath();
        } else {
            startGoto();
            
            // Draw the path to the current mouse position, if the
            // mouse is over the screen; see also
            // CanvasMouseMotionListener.
            Point pt = this.canvas.getMousePosition();
            updateGotoTile((pt == null) ? null
                : tileAt(pt.x, pt.y));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clearGotoPath() {
        stopGoto();
        updateUnitPath();
        repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isGotoStarted() {
        return this.gotoStarted;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void performGoto(Tile tile) {
        if (isGotoStarted()) stopGoto();

        final Unit active = getActiveUnit();
        if (active != null) {
            if (tile != null && active.getTile() != tile) {
                startGoto();
                updateGotoTile(tile);
                traverseGotoPath();
                if (gotoCommitRequested) return;
            }
        }
        updateUnitPath();
        repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void performGoto(int x, int y) {
        performGoto(tileAt(x, y));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void traverseGotoPath() {
        final Unit unit = getActiveUnit();
        if (unit == null || !isGotoStarted()) {
            return;
        }

        // A ship cannot have a land destination. An adjacent shore command
        // means disembark its passengers, using the same controller checks
        // and passenger choices as a directional move, rather than a ship route.
        final Tile shore = gotoRequestTile;
        final Tile from = unit.getTile();
        if (unit.isNaval() && from != null && shore != null
            && shore.isLand() && !shore.hasSettlement()
            && from.getDirection(shore) != null) {
            final Direction direction = from.getDirection(shore);
            stopGoto();
            setUnitPath(null);
            igc().moveUnit(unit, direction);
            updateUnitPath();
            repaint();
            return;
        }
        
        if (gotoSearch != null) {
            gotoCommitRequested = true;
            return;
        }
        setUnitPath(null);

        final PathNode path = stopGoto();
        if (path == null) {
            igc().clearGotoOrders(unit);
        } else {
            igc().goToTile(unit, path);
            refresh();
        }
        updateUnitPath();
        repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateGoto(int x, int y, boolean start) {
        if (!isGotoStarted() && start && isDrag(x, y)) {
            startGoto();
        }
        if (isGotoStarted()) {
            updateGotoTile(tileAt(x, y));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateMapCursor(int x, int y) {
        if (isGotoStarted()) return; // Has its own cursor
        final Region region = mapViewer.getNamedRegionAt(x, y);
        if (region != hoverRegion) { // Only check when entering a name
            hoverRegion = region;
            hoverRename = igc().canRenameRegion(region);
        }
        final boolean rename = hoverRename
            || getRenameableSettlementAt(x, y) != null;
        final Cursor hand = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        if (rename != (this.canvas.getCursor() == hand)) {
            this.canvas.setCursor((rename) ? hand : null);
        }
    }

    /**
     * Get the settlement that a click on its name on the map renames.
     *
     * @param x The x coordinate (pixels).
     * @param y The y coordinate (pixels).
     * @return The {@code Settlement}, or null if none.
     */
    private Settlement getRenameableSettlementAt(int x, int y) {
        return (getFreeColClient().currentPlayerIsMyPlayer())
            ? mapViewer.getNamedSettlementAt(x, y) : null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void prepareDrag(int x, int y) {
        if (isGotoStarted()) {
            stopGoto();
            repaint();
        }
        
        if (getRenameableSettlementAt(x, y) != null) { // Not the unit below it
            clearDrag();
            return;
        }

        final Tile tile = tileAt(x, y);
        final Unit dragUnit = this.mapViewer.getMapViewerState().findUnitInFront(tile);
        if (dragUnit == null || !getMyPlayer().owns(dragUnit)) {
            clearDrag();
            return;
        }
        
        this.mapViewer.getMapViewerState().setActiveUnit(dragUnit);
        updateMapControls();
        
        setDragPoint(x, y);
        this.canvas.requestFocus();
    }
    

    // Scrolling
    
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean scrollMap(Direction direction, boolean performRepaints) {
        if (!performRepaints
                || this.mapViewer.getMapViewerRepaintManager().isAllDirty()
                || !getClientOptions().isTerrainAnimationsEnabled()) {
            return this.mapViewer.getMapViewerBounds().scrollMap(direction);
        }
        
        /*
         * TODO: We can get better performance for diagonal scrolling, when terrain
         *       animations are disabled, by updating the back buffer and removing the
         *       terrain animation check above.
         */
        
        boolean scrolled = false;
        if (Direction.longSides.contains(direction)) {
            final List<Direction> directions = toNonDiagonalDirections(direction);
            scrolled |= this.mapViewer.getMapViewerBounds().scrollMap(directions.get(0));
            if (scrolled) {
                this.mapViewer.paintImmediatelyToBuffersOnly();
            }
            scrolled |= this.mapViewer.getMapViewerBounds().scrollMap(directions.get(1));
        } else {
            scrolled |= this.mapViewer.getMapViewerBounds().scrollMap(direction);
        }
        
        if (scrolled) {
            paintImmediately();
        }
        
        return scrolled;
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void resetScrollSpeed() {
        this.mapViewer.getMapViewerBounds().resetScrollSpeed();
    }
    
    private static List<Direction> toNonDiagonalDirections(Direction d) {
        switch (d) {
        case NE: return List.of(Direction.N, Direction.E);
        case SE: return List.of(Direction.S, Direction.E);
        case NW: return List.of(Direction.N, Direction.W);
        case SW: return List.of(Direction.S, Direction.W);
        default: return List.of(d);
        }
    }


    // Tile image manipulation

    /**
     * {@inheritDoc}
     */
    @Override
    public BufferedImage createTileImageWithBeachBorderAndItems(Tile tile) {
        return tileViewer.createTileImageWithBeachBorderAndItems(tile);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BufferedImage createTileImage(Tile tile, Player player) {
        return tileViewer.createTileImage(tile, player);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BufferedImage createColonyTileImage(Tile tile, Colony colony) {
        return tileViewer.createColonyTileImage(tile, colony);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void displayColonyTiles(Graphics2D g2d, Tile[][] tiles,
                                   Colony colony) {
        this.tileViewer.displayColonyTiles(g2d, tiles, colony);
    }


    // View mode handling

    /**
     * {@inheritDoc}
     */
    @Override
    public ViewMode getViewMode() {
        return this.mapViewer.getMapViewerState().getViewMode();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Unit getActiveUnit() {
        return this.mapViewer.getMapViewerState().getActiveUnit();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Tile getSelectedTile() {
        return this.mapViewer.getMapViewerState().getSelectedTile();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void changeView(Tile tile) {
        boolean change = changeViewMode(ViewMode.TERRAIN);
        // Do not change active unit, we might come back to it
        change |= changeSelectedTile(tile, getClientOptions()
            .getBoolean(ClientOptions.ALWAYS_CENTER));
        changeDone(change, false);
    }

    @Override
    public void selectTile(Tile tile) {
        boolean previous = mapClickSelection;
        mapClickSelection = true;
        try {
            changeView(tile);
        } finally {
            mapClickSelection = previous;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void changeView(Unit unit, boolean force) {
        boolean change = changeViewMode(ViewMode.MOVE_UNITS);
        final boolean unitChanged = changeActiveUnit(unit);
        change |= unitChanged;
        if (unit != null && unit.hasTile() && !force) {
            // Bring the selected tile along with the unit.
            change |= changeSelectedTile(unit.getTile(), true);
        }
        changeDone(change || force, unitChanged || force);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void changeView(MapTransform mt) {
        boolean change = changeViewMode(ViewMode.MAP_TRANSFORM);
        // Do not change selected tile
        changeDone(change);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void changeView() {
        boolean change = changeViewMode(ViewMode.END_TURN);
        change |= changeActiveUnit(null);
        change |= changeSelectedTile(null, false);
        changeDone(change);
    }



    // Zoom control

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canZoomInMap() {
        return this.scaledImageLibrary.getScaleFactor() < getMaxScale();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canZoomOutMap() {
        return this.scaledImageLibrary.getScaleFactor() > ImageLibrary.MIN_SCALE;
    }
    
    private float getMaxScale() {
        return MemoryManager.isHighQualityGraphicsEnabled() ? ImageLibrary.MAX_SCALE : ImageLibrary.NORMAL_SCALE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void zoomInMap() {
        this.canvas.finishWheelZoom();
        float scale = this.scaledImageLibrary.getScaleFactor();
        float newScale = scale + ImageLibrary.SCALE_STEP;
        if (scale < newScale && newScale <= getMaxScale()) {
            changeMapScale(newScale);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void zoomOutMap() {
        this.canvas.finishWheelZoom();
        float scale = this.scaledImageLibrary.getScaleFactor();
        float newScale = scale - ImageLibrary.SCALE_STEP;
        if (ImageLibrary.MIN_SCALE <= newScale && newScale < scale) {
            changeMapScale(newScale);
        }
    }

    @Override
    public void zoomMapTo(float newScale, Point anchor) {
        if (this.mapViewer == null || getGame() == null || getMap() == null) return;
        newScale = Math.max(ImageLibrary.MIN_SCALE, constrainToMaxMapScale(newScale));
        Point focus = new Point(this.mapViewer.getMapViewerBounds().getFocusMapPoint());
        Dimension oldTile = this.scaledImageLibrary.getTileSize();
        // Cache keys include dimensions; bounded caches retain reusable zoom levels.
        this.mapViewer.changeScale(newScale);
        Dimension newTile = this.scaledImageLibrary.getTileSize();
        this.mapViewer.getMapViewerBounds().setFocusMapPoint(MainMapWheelZoom.anchoredFocus(
            focus, anchor, this.canvas.getSize(), oldTile, newTile));
        this.mapViewer.getMapViewerRepaintManager().markAsDirty();
        getFreeColClient().updateActions();
        this.canvas.repaint();
    }

    private void changeMapScale(float newScale) {
        newScale = constrainToMaxMapScale(newScale);
        // Retain scaled images; resource reloads still invalidate both caches.
        if (this.mapViewer != null) {
            this.mapViewer.changeScale(newScale);
        }
        if (this.mapControls != null) {
            this.mapControls.updateMinimap();
        }
        if (this.canvas != null) {
            refresh();
        }
    }
    
    private float constrainToMaxMapScale(float newScale) {
        if (newScale > getMaxScale()) {
            newScale = getMaxScale();
        }
        return newScale;
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void reloadResources() {
        ResourceManager.reload();
        imageCache.clear();
        imageCacheResourceVersion = ResourceManager.getResourceVersion();
        refresh();
    }
    
    public void prepareResources() {
        ResourceManager.prepare();
        if (imageCacheResourceVersion != ResourceManager.getResourceVersion()) {
            imageCache.clear();
            imageCacheResourceVersion = ResourceManager.getResourceVersion();
        }
        if (heraldryPreparedVersion != ResourceManager.getResourceVersion()) {
            fixedImageLibrary.prepareHeraldryImages(java.util.List.of(), true);
            heraldryPreparedVersion = ResourceManager.getResourceVersion();
        }
        refresh();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void emergencyPurge() {
        imageCache.clear();
        
        final SoundController sc = getFreeColClient().getSoundController();
        sc.setDefaultPlaylist(List.of());
        sc.playMusic(null);
    }


    // Highest level panel and dialog handling

    /**
     * {@inheritDoc}
     */
    @Override
    public void clickAt(int count, int x, int y) {
        boolean previous = mapClickSelection;
        mapClickSelection = true;
        try {
            handleMapClick(count, x, y);
        } finally {
            mapClickSelection = previous;
        }
    }

    private void handleMapClick(int count, int x, int y) {
        if (mapViewer.getMapViewerState().isRangedAttackMode()) {
            final Tile tile = tileAt(x, y);
            final Unit activeUnit = mapViewer.getMapViewerState().getActiveUnit();
            if (activeUnit == null
                    || !activeUnit.isOffensiveUnit()
                    || !activeUnit.canAttackRanged(tile)
                    || activeUnit.getMovesLeft() <= 0
                    || !getFreeColClient().currentPlayerIsMyPlayer()) {
                return;
            }
            igc().attackRanged(activeUnit, tile);
            return;
        }
        
        // This could be a drag, which would have already been processed
        // in @see CanvasMouseListener#mouseReleased
        if (count == 1 && isDrag(x, y)) return;

        final Settlement named = getRenameableSettlementAt(x, y);
        if (count == 1 && named != null) { // The name of our settlement
            igc().rename(named);
            return;
        }

        final Tile tile = tileAt(x, y);
        if (tile == null) return;
        Unit other = null;

        if (!tile.isExplored()) { // Select unexplored tiles
            changeView(tile);
        } else if (tile.hasSettlement()
            && !(tile.getSettlement() instanceof Fort)) { // Pop up settlements if any
            Settlement settlement = tile.getSettlement();
            if (settlement instanceof Colony) {
                if (getMyPlayer().owns(settlement)) {
                    showColonyPanel((Colony)settlement, null);
                } else {
                    DebugUtils.showForeignColony(getFreeColClient(),
                                                 (Colony)settlement);
                }
            } else if (settlement instanceof IndianSettlement) {
                showIndianSettlementPanel((IndianSettlement)settlement);
            }
        } else if ((other = this.mapViewer.getMapViewerState().findUnitInFront(tile)) != null) {
            if (getMyPlayer().owns(other)) {
                // If there is one of the player units present, select it,
                // unless we are on the same tile as the active unit,
                // in which case select the active unit if not in units mode
                // otherwise the unit *after* the active.
                final Unit active = getActiveUnit();
                if (active != null && active.getTile() == tile) {
                    if (getViewMode() != ViewMode.MOVE_UNITS) {
                        other = active;
                    } else {
                        List<Unit> units = tile.getUnitList();
                        while (!units.isEmpty()) {
                            Unit u = units.remove(0);
                            if (u == active) {
                                if (!units.isEmpty()) other = units.remove(0);
                                break;
                            }
                        }
                    }
                }
                changeView(other, false);
            } else { // Select the tile under the unit if it is not ours
                changeView(tile);
            }
        } else if (count == 1 && igc().canRenameRegion(mapViewer.getNamedRegionAt(x, y))) {
            igc().renameRegion(mapViewer.getNamedRegionAt(x, y), tile);
        } else { // Select terrain without centering, for single and repeated clicks.
            changeView(tile);
        }
    }    

    /**
     * {@inheritDoc}
     */
    @Override
    public void closePanel(String panel) {
        this.canvas.closePanel(panel);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void closeMainPanel() {
        this.canvas.closeMainPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void closeStatusPanel() {
        StatusPanel panel
            = this.canvas.getExistingFreeColPanel(StatusPanel.class);
        if (panel != null) {
            this.canvas.removeFromCanvas(panel);
            this.canvas.requestFocusInWindow();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void displayChat(String sender, String message, Color color,
                            boolean privateChat) {
        this.mapViewer.getMapViewerState().displayChat(new GUIMessage(sender + ": " + message, color));
        repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void displayObject(FreeColObject fco) {
        // TODO: Improve OO.
        if (fco instanceof Colony) {
            showColonyPanel((Colony)fco, null);
        } else if (fco instanceof Europe) {
            showEuropePanel();
        } else if (fco instanceof IndianSettlement) {
            showIndianSettlementPanel((IndianSettlement)fco);
        } else if (fco instanceof Fort) {
            setFocus(((Fort)fco).getTile());
        } else if (fco instanceof Tile) {
            setFocus((Tile)fco);
        } else if (fco instanceof Unit) {
            Location loc = ((Unit)fco).up();
            if (loc instanceof Colony) {
                showColonyPanel((Colony)loc, (Unit)fco);
            } else {
                displayObject((FreeColObject)loc);
            }
        } else if (fco instanceof WorkLocation) {
            showColonyPanel(((WorkLocation)fco).getColony(), null);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void displayStartChat(String sender, String message,
                                 boolean privateChat) {
        StartGamePanel panel
            = this.canvas.getExistingFreeColPanel(StartGamePanel.class);
        if (panel != null) {
            panel.displayChat(sender, message, privateChat);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isClientOptionsDialogShowing() {
        return this.canvas.getExistingFreeColDialog(ClientOptionsDialog.class) != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isPanelShowing() {
        return this.canvas != null && this.canvas.getShowingPanel() != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void refresh() {
        if (this.mapViewer != null) {
            this.mapViewer.getMapViewerRepaintManager().markAsDirty();
        }
        if (this.mapControls != null) {
            this.mapControls.updateMinimap();
        }
        if (this.canvas != null) {
            this.canvas.repaint(0, 0, this.canvas.getWidth(), this.canvas.getHeight());
        }
    }

    @Override public void nationalIdentityChanged() {
        fixedImageLibrary.prepareHeraldryImages(getGame().getLivePlayerList(), false);
        PreparedImageIcon.invalidateContent();
        if (canvas != null) canvas.nationalIdentityChanged();
        refresh();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void repaint() {
    	this.canvas.repaint(0, 0, this.canvas.getWidth(), this.canvas.getHeight());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void refreshPlayersTable() {
        StartGamePanel panel
            = this.canvas.getExistingFreeColPanel(StartGamePanel.class);
        if (panel != null) panel.refreshPlayersTable();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeComponent(Component component) {
        this.canvas.remove(component);
        if (!isPanelShowing()) this.canvas.requestFocusInWindow();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeDialog(FreeColDialog<?> fcd) {
        this.canvas.dialogRemove(fcd);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeTradeRoutePanel(FreeColPanel panel) {
        this.canvas.remove(panel);
        TradeRouteInputPanel tripPanel
            = this.canvas.getExistingFreeColPanel(TradeRouteInputPanel.class);
        if (tripPanel != null) tripPanel.cancelTradeRoute();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void restoreSavedSize(Component comp, Dimension size) {
        this.canvas.restoreSavedSize(comp, size);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showTilePopup(Tile tile) {
        if (tile == null || !tile.isExplored()) return;
        TilePopup tp = new TilePopup(getFreeColClient(), tile);
        if (tp.hasItem()) {
            Point point = this.mapViewer.getMapViewerBounds().calculateTilePosition(tile, true);
            tp.show(this.canvas, point.x, point.y);
            tp.repaint();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Tile tileAt(int x, int y) {
        return this.mapViewer.convertToMapTile(x, y);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateEuropeanSubpanels() {
        for (Class<? extends FreeColPanel> c: EUROPE_CLASSES) {
            FreeColPanel p = this.canvas.getExistingFreeColPanel(c);
            if (p != null) {
                // TODO: remember how to write generic code, avoid
                // introspection
                try {
                    Introspector.invokeVoidMethod(p, "update");
                } catch (Exception e) {
                    ; // "can not happen"
                }
            }
        }
    }


    // Panel display, usually used just by the associated action,
    // mostly delegated to Widgets

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showAboutPanel() {
        return this.widgets.showAboutPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showBuildQueuePanel(Colony colony) {
        return this.widgets.showBuildQueuePanel(colony);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showCaptureGoodsDialog(final Unit unit, List<Goods> gl,
                                       DialogHandler<List<Goods>> handler) {
        this.widgets.showCaptureGoodsDialog(unit, gl, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showChatPanel() {
        return (getFreeColClient().getSinglePlayer()) ? null
            : this.widgets.showChatPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showChooseFoundingFatherDialog(final List<FoundingFather> ffs,
                                               DialogHandler<FoundingFather> handler) {
        this.widgets.showChooseFoundingFatherDialog(ffs, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showClientOptionsDialog() {
        final FreeColClient fcc = getFreeColClient();
        final ClientOptionsDialog dialog = new ClientOptionsDialog(fcc, this.canvas.getParentFrame(), true);
        dialog.setDialogHandler(group -> {
            if (group != null) {
                refreshGuiUsingClientOptions();
                canvas.mainTitleIfMainPanelIsAlreadyShowing();
            }
        });
        this.canvas.showFreeColPanel(dialog, PopupPosition.CENTERED, true);
    }

    @Override
    public void showModsDialog() {
        if (getFreeColClient().getGame() != null) return;
        if (canvas.getExistingFreeColPanel(net.sf.freecol.client.gui.panel.ModsPanel.class) != null) return;
        try { net.sf.freecol.common.io.FreeColModFile.reloadMods(); }
        catch (java.io.IOException ex) {
            showErrorPanel(StringTemplate.template("mods.applyFailed").addName("%reason%", ex.getMessage()));
            return;
        }
        canvas.showFreeColPanel(new net.sf.freecol.client.gui.panel.ModsPanel(getFreeColClient(),
            () -> canvas.mainTitle()), PopupPosition.CENTERED_FORCED, true);
    }

    @Override public void showShipMarketPanel(Colony colony) {
        canvas.showFreeColPanel(new net.sf.freecol.client.gui.panel.ShipMarketPanel(getFreeColClient(),colony),
            PopupPosition.CENTERED_FORCED,true);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void refreshGuiUsingClientOptions() {
        final int dpi = Utils.determineDpi(graphicsDevice);
        final float scaleFactor = determineScaleFactorUsingClientOptions(dpi);
        
        this.fixedImageLibrary.changeScaleFactor(scaleFactor);
        resetMapZoom();
        if (this.tileViewer != null) {
            this.tileViewer.updateScaledVariables();
        }
        
        configureMigLayout(scaleFactor);
        
        ResourceManager.setMods(getClientOptions().getActiveMods());
        final boolean lowestQuality = getClientOptions().getRange(ClientOptions.GRAPHICS_QUALITY)
            == ClientOptions.GRAPHICS_QUALITY_LOWEST;
        if (lowestQuality != ImageResource.isForceLowestQuality()) {
            ImageResource.forceLowestQuality(lowestQuality);
            reloadResources();
        } else {
            prepareResources();
        }
        FreeColImageBorder.setScaleFactor(scaleFactor);
        FontLibrary.refreshResources();
        // New panels must get the effective mod colours and icon defaults,
        // rather than the defaults captured when the application started.
        if (lookAndFeelResourceVersion != ResourceManager.getResourceVersion()) {
            javax.swing.UIManager.getLookAndFeelDefaults().putAll(javax.swing.UIManager.getLookAndFeel().getDefaults());
            lookAndFeelResourceVersion = ResourceManager.getResourceVersion();
        }
        
        final int fontSize = determineMainFontSizeUsingClientOptions(dpi);
        FontLibrary.setMainFontSize(fontSize);
        
        final Font font = FontLibrary.getMainFont();
        FreeColLookAndFeel.setScaleFactor(scaleFactor);
        FreeColLookAndFeel.installFont(font);
        FreeColToolTipUI.setFontScaling(FontLibrary.getFontScaling());
        Utility.initStyleContext(font);
        
        if (getFreeColClient().getActionManager() != null) {
            getFreeColClient().getActionManager().refreshResources();
        }
        
        if (this.mapControls != null) {
            this.mapControls.updateLayoutIfNeeded();
        }
        if (this.canvas != null) { 
            this.canvas.resetMenuBar();
            resetMapControls();
        }
        
        canvas.refreshAllFrames();
        
        refresh();
    }

    private long lookAndFeelResourceVersion = -1;


    /**
     * {@inheritDoc}
     */
    public void resetMapControls() {
        if (this.canvas.removeMapControls()) {
            updateMapControls();
            this.canvas.addMapControls();
        }
    }

    private int determineMainFontSizeUsingClientOptions(final int dpi) {
        final int DEFAULT_DPI = 72;
        
        if (getClientOptions().getBoolean(ClientOptions.MANUAL_MAIN_FONT_SIZE)) {
            final int fontSize = getClientOptions().getInteger(ClientOptions.MAIN_FONT_SIZE);
            logger.info("Manual font size: " + fontSize + " (reported DPI: " + dpi + ")");
            return fontSize;
        }
        
        final int displayScaling = getClientOptions().getInteger(ClientOptions.DISPLAY_SCALING);
        final float scaleFactor = determineScaleFactorUsingClientOptions(dpi);
        final int fontSizeUsingScaling = (int) (FontLibrary.DEFAULT_UNSCALED_MAIN_FONT_SIZE * scaleFactor);
        
        if (displayScaling != 0) {
            logger.info("Font size based on manual display scaling: " + fontSizeUsingScaling + " (reported DPI: " + dpi + ")");
            return fontSizeUsingScaling;
        }
        
        int fontSizeUsingDpi = (int) ((FontLibrary.DEFAULT_UNSCALED_MAIN_FONT_SIZE * dpi) / DEFAULT_DPI);
        final int screenHeight = graphicsDevice.getDisplayMode().getHeight();
        if (screenHeight < 900) {
            fontSizeUsingDpi = Math.min(14, fontSizeUsingDpi);
        } else if (screenHeight < 1050) {
            fontSizeUsingDpi = Math.min(18, fontSizeUsingDpi);
        }
        
        if (fontSizeUsingDpi >= fontSizeUsingScaling * 0.25f) {
            return fontSizeUsingScaling;
        }
                
        logger.info("Automatic font size: " + fontSizeUsingDpi + " (reported DPI: " + dpi + ", screen height: " + screenHeight + ")");        
        return fontSizeUsingDpi;        
    }

    private float determineScaleFactorUsingClientOptions(final int dpi) {
        final int DEFAULT_DPI = 72;
        final int displayScaling = getClientOptions().getInteger(ClientOptions.DISPLAY_SCALING);
        float scaleFactor;
        if (displayScaling == 0) {
            /* 
             * Multiplication and division by 4 gives a rounded number
             * to the closest 25.
             */
            scaleFactor = Math.round((dpi * 4f) / DEFAULT_DPI) / 4f;
            if (scaleFactor < 1) {
                scaleFactor = 1F;
            }
            if (scaleFactor > 2) {
                scaleFactor = 2F;
            }
            
            final int screenHeight;
            if (FreeColDebugger.isAutomaticRescalingOnWindowResize()) {
                screenHeight = (canvas != null && canvas.getParentFrame() != null) ? canvas.getParentFrame().getHeight() : graphicsDevice.getDisplayMode().getHeight();
            } else {
                screenHeight = graphicsDevice.getDisplayMode().getHeight();
            }
            if (screenHeight < 720) {
                scaleFactor = 0.75F;
            } else if (screenHeight < 900) {
                scaleFactor = 1F;
            } else if (screenHeight < 1050) {
                scaleFactor = Math.min(1.25F, scaleFactor);
            } else if (screenHeight < 1200) {
                scaleFactor = Math.min(1.5F, scaleFactor);
            } else if (screenHeight < 1400) {
                scaleFactor = Math.min(1.75F, scaleFactor);
            }
            
            logger.info("Automatic scale factor: " + scaleFactor + " (reported DPI: " + dpi + ", screen height: " + screenHeight + ")");
        } else {
            scaleFactor = displayScaling / 100f;
            logger.info("Manual scale factor: " + scaleFactor + " (reported DPI: " + dpi + ")");
        }
        return scaleFactor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void closeColonyPanel(final Colony colony) {
        Component panel = this.canvas.getMatchingComponent((c) ->
            (c instanceof ColonyPanel && ((ColonyPanel)c).getColony() == colony));
        if (panel != null) removeComponent(panel);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showColonyPanel(final Colony colony, Unit unit) {
        if (colony == null) return null;
        final Predicate<Component> pred = (c) ->
            (c instanceof ColonyPanel
                && ((ColonyPanel)c).getColony() == colony);
        ColonyPanel panel = (ColonyPanel)this.canvas.getMatchingComponent(pred);
        if (panel == null) {
            try {
                panel = new ColonyPanel(getFreeColClient(), colony);
            } catch (Exception e) {
                logger.log(Level.WARNING, "Exception in ColonyPanel for "
                    + colony.getId(), e);
                return null;
            }
            this.canvas.showFreeColPanel(panel,
                getPopupPosition(colony.getTile()), true);
        } else {
            panel.requestFocus();
        }
        if (unit != null) panel.setSelectedUnit(unit);
        return panel;
    }

    @Override
    public void prepareColonyImages() {
        if (getGame() == null || getMyPlayer() == null || getFreeColClient().isMapEditor()) return;
        List<Colony> colonies = new ArrayList<>(getMyPlayer().getColonyList());
        colonies.sort(java.util.Comparator.comparingInt(Colony::getUnitCount).reversed());
        for (int i = 0; i < Math.min(3, colonies.size()); i++) {
            fixedImageLibrary.prepareColonyImages(colonies.get(i));
        }
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void showManageColonyPanel() {
        if (canvas.getExistingFreeColPanel(net.sf.freecol.client.gui.panel.ManageColonyPanel.class) != null) return;
        net.sf.freecol.client.gui.panel.ManageColonyPanel panel
            = new net.sf.freecol.client.gui.panel.ManageColonyPanel(getFreeColClient());
        Dimension view = getMapViewDimension();
        if (view != null && view.width > 0)
            panel.setPreferredSize(new Dimension(Math.max(900, view.width - 24), Math.max(620, view.height - 24)));
        canvas.showFreeColPanel(panel, PopupPosition.CENTERED, true);
    }

    @Override
    public void showFreeColPanel(FreeColPanel panel, boolean toolBox, PopupPosition popupPosition, boolean resizable) {
        if (canvas.isAddedAsPanelFrameOrIcon(panel)) {
            panel.requestFocus();
        } else {
            canvas.showFreeColPanel(panel, toolBox, popupPosition, resizable);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showColopediaPanel(String nodeId) {
        return this.widgets.showColopediaPanel(nodeId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showColorChooserPanel(ActionListener al) {
        return this.widgets.showColorChooserPanel(al);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showCompactLabourReport() {
        return this.widgets.showCompactLabourReport();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showCompactLabourReport(UnitData unitData) {
        return this.widgets.showCompactLabourReport(unitData);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showDeclarationPanel(Runnable afterClosing) {
        mapViewer.getMapViewerRepaintManager().setRepaintsBlocked(true);
        try {
            this.widgets.showDeclarationPanel(() -> {
                mapViewer.getMapViewerRepaintManager().setRepaintsBlocked(false);
                refresh();
                afterClosing.run();
            });
        } catch (RuntimeException e) {
            mapViewer.getMapViewerRepaintManager().setRepaintsBlocked(false);
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showDifficultyDialog(Specification spec,
                                            OptionGroup group,
                                            boolean editable,
                                            DialogHandler<OptionGroup> dialogHandler) {
        this.widgets.showDifficultyDialog(spec, group, editable, dialogHandler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showDumpCargoDialog(Unit unit,
                                    DialogHandler<List<Goods>> handler) {
        this.widgets.showDumpCargoDialog(unit, getPopupPosition(unit.getTile()),
                                         handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean showEditOptionDialog(Option option) {
        return this.widgets.showEditOptionDialog(option);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IndianSettlement showEditSettlementDialog(IndianSettlement is) {
        return this.widgets.showEditSettlementDialog(is);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showEmigrationDialog(final Player player,
                                     final boolean fountainOfYouth,
                                     DialogHandler<Integer> handler) {
        this.widgets.showEmigrationDialog(player, fountainOfYouth, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showEndTurnDialog(final List<Unit> units,
                                  DialogHandler<Boolean> handler) {
        this.widgets.showEndTurnDialog(units, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showErrorPanel(String message, Runnable callback) {
        return this.widgets.showErrorPanel(message)
            .addClosingCallback(callback);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showEuropePanel() {
        return this.widgets.showEuropePanel(() -> {
                for (Class<? extends FreeColPanel> c: EUROPE_CLASSES) {
                    FreeColPanel p = this.canvas.getExistingFreeColPanel(c);
                    if (p != null) this.canvas.remove(p);
                }
            });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showEventPanel(String header, String image,
                                       String footer) {
        return this.widgets.showEventPanel(header, image, footer);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showFindSettlementPanel() {
        return this.widgets.showFindSettlementPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showFirstContactDialog(final Player player, final Player other,
                                       final Tile tile, int settlementCount,
                                       DialogHandler<Boolean> handler) {
        this.widgets.showFirstContactDialog(player, other, tile,
                                            settlementCount,
                                            getPopupPosition(tile), handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showGameOptionsDialog(boolean editable, DialogHandler<OptionGroup> dialogHandler) {
        this.widgets.showGameOptionsDialog(editable, dialogHandler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showHighScoresPanel(String messageId,
                                            List<HighScore> scores) {
        return this.widgets.showHighScoresPanel(messageId, scores);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showIndianSettlementPanel(IndianSettlement is) {
        return this.widgets.showIndianSettlementPanel(is,
            getPopupPosition(is.getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showNativeTownPanel(IndianSettlement is, List<Unit> away) {
        return this.widgets.showNativeTownPanel(is, away,
            getPopupPosition(is.getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showInformationPanel(FreeColObject displayObject,
                                             StringTemplate template) {
        ImageIcon icon = null;
        Tile tile = null;
        if (displayObject != null) {
            icon = this.fixedImageLibrary.getObjectImageIcon(displayObject);
            tile = (displayObject instanceof Location)
                ? ((Location)displayObject).getTile()
                : null;
        }
        if (getClientOptions().getBoolean(ClientOptions.AUDIO_ALERTS)) {
            playSound("sound.event.alertSound");
        }
        return this.widgets.showInformationPanel(displayObject,
                                                 getPopupPosition(tile),
                                                 icon, template);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public File showLoadDialog(File directory, String... extension) {
        final FileFilter[] filters = new FileFilter[extension.length];
        for (int i=0; i<extension.length; i++) {
            filters[i] = FreeColDataFile.getFileFilter(extension[i]);
        }
        File file = null;
        for (;;) {
            file = this.widgets.showLoadDialog(directory, filters);
            if (file == null || file.isFile()) break;
            String err = Messages.message(FreeCol.badFile("error.noSuchFile",
                                                          file));
            showErrorPanel(err, null);
        }
        return file;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LoadingSavegameInfo showLoadingSavegameDialog(boolean publicServer,
                                                         boolean singlePlayer) {
        return this.widgets.showLoadingSavegameDialog(publicServer,
                                                      singlePlayer);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showLogFilePanel() {
        return this.widgets.showLogFilePanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showMainPanel(String userMsg) {
        FreeColPanel panel = this.canvas.showMainPanel();
        if (userMsg != null) showInformationPanel(userMsg);
        return panel;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showMainTitle() {
        this.canvas.mainTitle();
        playSound("sound.intro.general");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showOptionGroupDialog(OptionGroup group, boolean mapOptions,
                                      boolean singlePlayer,
                                      DialogHandler<OptionGroup> dialogHandler) {
        this.widgets.showOptionGroupDialog(group, mapOptions, singlePlayer, dialogHandler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showMapGeneratorOptionsDialog(boolean editable, DialogHandler<OptionGroup> dialogHandler) {
        this.widgets.showMapGeneratorOptionsDialog(editable, dialogHandler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension showMapSizeDialog() {
        return this.widgets.showMapSizeDialog();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showModelMessages(List<ModelMessage> modelMessages) {
        if (modelMessages.isEmpty()) return null;
        final Game game = getGame();
        int n = modelMessages.size();
        String[] texts = new String[n];
        FreeColObject[] fcos = new FreeColObject[n];
        ImageIcon[] icons = new ImageIcon[n];
        Tile tile = null;
        for (int i = 0; i < n; i++) {
            ModelMessage m = modelMessages.get(i);
            texts[i] = Messages.message(m);
            fcos[i] = game.getMessageSource(m);
            icons[i] = this.fixedImageLibrary
                .getObjectImageIcon(game.getMessageDisplay(m));
            if (tile == null && fcos[i] instanceof Location) {
                tile = ((Location)fcos[i]).getTile();
            }
        }
        InformationPanel panel
            = new InformationPanel(getFreeColClient(), texts, fcos, icons,
                                   Adviser.get(modelMessages));
        return this.canvas.showFreeColPanel(panel,
            getPopupPosition(tile), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showMonarchDialog(final MonarchAction action,
                                  StringTemplate template, String monarchKey,
                                  DialogHandler<Boolean> handler) {
        this.widgets.showMonarchDialog(action, template, monarchKey, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showNamingDialog(StringTemplate template,
                                      final String defaultName,
                                      final Unit unit,
                                      DialogHandler<String> handler) {
        this.widgets.showNamingDialog(template, defaultName,
                                      getPopupPosition(unit.getTile()),
                                      handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showNewLandDialog(Unit unit, String name, String adjective,
                                  DialogHandler<List<String>> handler) {
        this.widgets.showNewLandDialog(unit.getOwner().getNationId(), name,
            adjective, getPopupPosition(unit.getTile()), handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showNativeDemandDialog(Unit unit, Colony colony,
                                       GoodsType type, int amount,
                                       DialogHandler<Boolean> handler) {
        this.widgets.showNativeDemandDialog(unit, colony, type, amount,
                                            getPopupPosition(unit.getTile()),
                                            handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DiplomaticTrade showNegotiationDialog(FreeColGameObject our,
                                                 FreeColGameObject other,
                                                 DiplomaticTrade agreement,
                                                 StringTemplate comment) {
        if (our instanceof Player && other instanceof Player) {
            // Governors negotiating at a distance.
            return this.widgets.showNegotiationDialog(our, other, agreement,
                comment, PopupPosition.CENTERED);
        }
        if ((!(our instanceof Unit) && !(our instanceof Colony))
            || (!(other instanceof Unit) && !(other instanceof Colony))
            || (our instanceof Colony && other instanceof Colony)) {
            throw new RuntimeException("Bad DTD args: " + our + ", " + other);
        }
        return this.widgets.showNegotiationDialog(our, other, agreement,
            comment, getPopupPosition(((Location)our).getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean showTradeTalkDialog(TradeTalk talk) {
        return this.widgets.showTradeTalkDialog(talk,
            getPopupPosition(talk.getUnit().getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateTradeTalkDialog(TradeTalk talk) {
        return this.widgets.updateTradeTalkDialog(talk);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showNewPanel(Specification spec) {
        try {
            return this.widgets.showNewPanel(spec);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Exception while showing new game panel", e);
            showErrorPanel(e, StringTemplate.key("error.unspecified"));
            return null;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Parameters showParametersDialog() {
        return this.widgets.showParametersDialog();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean showPreCombatDialog(Unit attacker,
                                       FreeColGameObject defender, Tile tile) {
        return this.widgets.showPreCombatDialog(attacker, defender,
                                                getPopupPosition(tile));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showPurchasePanel() {
        return this.widgets.showPurchasePanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showRecruitPanel() {
        return this.widgets.showRecruitPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportCargoPanel() {
        return this.widgets.showReportCargoPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportColonyPanel() {
        boolean compact;
        try {
            compact = getFreeColClient().getClientOptions()
                .getInteger(ClientOptions.COLONY_REPORT)
                == ClientOptions.COLONY_REPORT_COMPACT;
        } catch (Exception e) {
            compact = false;
        }
        return this.widgets.showReportColonyPanel(compact);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportContinentalCongressPanel() {
        return this.widgets.showReportContinentalCongressPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportEducationPanel() {
        return this.widgets.showReportEducationPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportExplorationPanel() {
        return this.widgets.showReportExplorationPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportForeignAffairPanel() {
        return this.widgets.showReportForeignAffairPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showLedgerPanel(String part) {
        return this.widgets.showLedgerPanel(part);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportHistoryPanel() {
        return this.widgets.showReportHistoryPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportIndianPanel() {
        return this.widgets.showReportIndianPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportLabourPanel() {
        return this.widgets.showReportLabourPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportLabourDetailPanel(UnitType unitType,
            Map<UnitType, java.util.Map<Location, Integer>> data,
            TypeCountMap<UnitType> unitCount, List<Colony> colonies) {
        return this.widgets.showReportLabourDetailPanel(unitType, data,
                                                        unitCount, colonies);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportMilitaryPanel() {
        return this.widgets.showReportMilitaryPanel();
    }

    @Override public FreeColPanel showReportForcesPanel() {
        return this.widgets.showReportForcesPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportNavalPanel() {
        return this.widgets.showReportNavalPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportProductionPanel() {
        return this.widgets.showReportProductionPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportReligiousPanel() {
        return this.widgets.showReportReligiousPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportRequirementsPanel() {
        return this.widgets.showReportRequirementsPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportTradePanel() {
        return this.widgets.showReportTradePanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showReportTurnPanel(List<ModelMessage> messages) {
        return this.widgets.showReportTurnPanel(messages);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String showRiverStyleDialog(List<String> styles) {
        return this.widgets.showRiverStyleDialog(styles);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public File showSaveDialog(File directory, String defaultName) {
        String extension = lastPart(defaultName, ".");
        FileFilter[] filters = new FileFilter[] {
            FreeColDataFile.getFileFilter(extension),
            FreeColDataFile.getFileFilter("*")
        };
        File file = this.widgets.showSaveDialog(directory, filters, defaultName);
        // A name typed without the extension gets it (2026-12-14):
        // "mijnnaam" is saved as "mijnnaam.fsg", which can be loaded.
        if (file != null && extension != null && !extension.isEmpty()
            && !extension.equals(defaultName)
            && !file.getName().toLowerCase(java.util.Locale.ROOT)
                .endsWith("." + extension.toLowerCase(java.util.Locale.ROOT))) {
            file = new File(file.getParentFile(), file.getName() + "." + extension);
        }
        return file;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int[] showMapLatitudeDialog() {
        return this.widgets.showMapLatitudeDialog();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Dimension showScaleMapSizeDialog() {
        return this.widgets.showScaleMapSizeDialog();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int showSelectAmountDialog(GoodsType goodsType, int available,
                                      int defaultAmount, boolean needToPay) {
        return this.widgets.showSelectAmountDialog(goodsType, available,
                                                   defaultAmount, needToPay);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int showSplitTreasureDialog(Unit unit) {
        return this.widgets.showSplitTreasureDialog(unit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location showSelectDestinationDialog(Unit unit) {
        return this.widgets.showSelectDestinationDialog(unit,
            getPopupPosition(unit.getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int showSelectTributeAmountDialog(StringTemplate question,
                                             int maximum) {
        return this.widgets.showSelectTributeAmountDialog(question, maximum);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showServerListPanel(List<ServerInfo> serverList) {
        this.canvas.closeMenus();
        return this.widgets.showServerListPanel(serverList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showStartGamePanel(Game game, Player player,
                                           boolean singlePlayerMode) {
        if (game == null) {
            logger.warning("StartGamePanel requires game != null.");
        } else if (player == null) {
            logger.warning("StartGamePanel requires player != null.");
        } else {
            this.canvas.closeMenus();
            StartGamePanel panel
                = this.canvas.getExistingFreeColPanel(StartGamePanel.class);
            if (panel == null) {
                panel = new StartGamePanel(getFreeColClient());
            }
            panel.initialize(singlePlayerMode);
            return this.canvas.showFreeColPanel(panel,
                PopupPosition.CENTERED, true);
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showStatisticsPanel(Map<String, String> serverStats,
                                            Map<String, String> clientStats) {
        return this.widgets.showStatisticsPanel(serverStats, clientStats);
    }

    @Override
    public FreeColPanel showTestScreensPanel() {
        return this.widgets.showTestScreensPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showStatusPanel(String message) {
        StatusPanel panel
            = this.canvas.getExistingFreeColPanel(StatusPanel.class);
        if (panel == null) {
            panel = new StatusPanel(getFreeColClient());
        } else {
            this.canvas.removeFromCanvas(panel);
        }
        panel.setStatusMessage(message);
        return this.canvas.showFreeColPanel(panel,
            PopupPosition.CENTERED, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showTilePanel(Tile tile) {
        return this.widgets.showTilePanel(tile);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showTradeRouteInputPanel(TradeRoute newRoute, Unit unit) {
        return this.widgets.showTradeRouteInputPanel(newRoute, unit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showTradeRoutePanel(Unit unit) {
        return this.widgets.showTradeRoutePanel(unit,
            getPopupPosition((unit == null) ? null : unit.getTile()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showTrainPanel() {
        return this.widgets.showTrainPanel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showVictoryDialog(DialogHandler<Boolean> handler) {
        this.widgets.showVictoryDialog(handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void showWarehouseDialog(Colony colony, DialogHandler<Boolean> handler) {
        this.widgets.showWarehouseDialog(colony, handler);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FreeColPanel showWorkProductionPanel(Unit unit) {
        return this.widgets.showWorkProductionPanel(unit);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void prepareShowingMainMenu() {
        canvas.prepareShowingMainMenu();
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canGameChangingModsBeAdded() {
        return getFreeColClient().getGame() == null;
    }
    
    @Override
    public void refreshScaleFactorIfNecessary() {
        if (!FreeColDebugger.isAutomaticRescalingOnWindowResize()) {
            return;
        }
        
        final int dpi = Utils.determineDpi(graphicsDevice);
        final float scaleFactor = determineScaleFactorUsingClientOptions(dpi);
        if (Math.abs(getFixedImageLibrary().getScaleFactor() - scaleFactor) <= 0.1) {
            return;
        }
        
        refreshGuiUsingClientOptions();
    }
}
