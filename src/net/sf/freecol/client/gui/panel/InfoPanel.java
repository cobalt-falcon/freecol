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

package net.sf.freecol.client.gui.panel;

import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.StringUtils.splitText;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.LayoutManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.MapTransform;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.SwingGUI.PopupPosition;
import net.sf.freecol.client.gui.action.EndTurnAction;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.ImageUtils;


/**
 * The InfoPanel is a wrapper for several informative displays in the
 * lower right corner.
 */
public final class InfoPanel extends FreeColPanel
    implements PropertyChangeListener {

    @SuppressWarnings("unused")
    private static final Logger logger = Logger.getLogger(InfoPanel.class.getName());


    private static enum InfoPanelMode {
        NONE, END, MAP, TILE, UNIT;
    }

    /** A small pixel gap. */
    private static final int SLACK = 5;

    /** Number of goods/production items to show. */
    private static final int PRODUCTION = 4;

    /** Preferred size for non-skinned panel. */
    public static final Dimension PREFERRED_SIZE = new Dimension(250, 138);
    
    /** The image library to use for the font. */
    private final ImageLibrary lib;

    /** The font for the end turn message. */
    private Font font;

    /** The mouse listener for the various subpanels. */
    private final MouseAdapter mouseAdapter;
    
    /** The panel mode. */
    private InfoPanelMode mode = InfoPanelMode.NONE;

    /** The associated map transform when in MAP mode. */
    private MapTransform mapTransform = null;
    
    /** The associated tile when in TILE mode. */
    private Tile tile = null;
    
    /** The associated unit when in UNIT mode. */
    private Unit unit = null;
    
    private boolean embedded;


    /**
     * The constructor that will add the items to this panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public InfoPanel(final FreeColClient freeColClient) {
        super(freeColClient, null, new BorderLayout());

        this.lib = freeColClient.getGUI().getFixedImageLibrary();

        this.mouseAdapter = new MouseAdapter() {
                /**
                 * {@inheritDoc}
                 */
                @Override
                public void mousePressed(MouseEvent e) {
                    Tile tile = InfoPanel.this.getTile();
                    if (tile != null) getGUI().setFocus(tile);
                }
            };
    }
    
    public void updateLayoutIfNeeded(boolean inHud) {
        final Font newFont = lib.getScaledFont(inHud ? "normal-plain-small" : "normal-plain-tiny", null);
        if (embedded == inHud && newFont == font) return;
        this.font = newFont;
        this.embedded = inHud;
        setBorder(BorderFactory.createEmptyBorder());
        setOpaque(!inHud);
        if (!inHud) setSize(lib.scale(PREFERRED_SIZE));
        refresh();
    }

    /**
     * Get a new MigPanel with specified layout and size it to fit neatly.
     *
     * @param layout The {@code LayoutManager} for the panel.
     * @return The new {@code MigPanel}.
     */
    private MigPanel newPanel(LayoutManager layout) {
        MigPanel panel = new MigPanel(layout);
        panel.setOpaque(false);
        panel.setSize(lib.scale(PREFERRED_SIZE));
        return panel;
    }
    
    /**
     * Size, place and request redraw of the given panel.
     *
     * @param panel The new panel to display.
     */
    private void setPanel(MigPanel panel) {
        panel.addMouseListener(this.mouseAdapter);
        if (embedded) {
            colorLabels(panel);
        }
        this.removeAll();
        this.add(panel, BorderLayout.CENTER);
        Dimension size = lib.scale(PREFERRED_SIZE);
        if (embedded) size.height = Math.max(lib.scaleInt(78), panel.getPreferredSize().height);
        setPreferredSize(size);
        this.revalidate();
        this.repaint();
    }
    
    private void colorLabels(JPanel panel) {
        for (var child : panel.getComponents()) {
            if (child instanceof JLabel) child.setForeground(new Color(0xf2ddba));
            if (child instanceof JPanel) colorLabels((JPanel)child);
        }
    }

    /**
     * Get the mode-dependent associated tile.
     *
     * @return The {@code Tile} associated with this panel.
     */
    private Tile getTile() {
        switch (this.mode) {
        case TILE:
            return this.tile;
        case UNIT:
            return (this.unit == null) ? null : this.unit.getTile();
        default:
            break;
        }
        return null;
    }

    /**
     * Change the panel mode.
     *
     * The important job here is to clear out all the old settings.
     *
     * @param newMode The new {@code InfoPanelMode}.
     * @return The old {@code InfoPanelMode}.
     */
    private InfoPanelMode changeMode(InfoPanelMode newMode) {
        InfoPanelMode oldMode = this.mode;
        if (oldMode != newMode) {
            switch (oldMode) {
            case MAP:
                this.mapTransform = null;
                break;
            case TILE:
                this.tile = null;
                break;
            case UNIT:
                stopWatchingUnit();
                break;
            default:
                break;
            }
            this.mode = newMode;
        }
        return oldMode;
    }

    private void stopWatchingUnit() {
        if (unit == null) return;
        unit.removePropertyChangeListener(this);
        GoodsContainer goods = unit.getGoodsContainer();
        if (goods != null) goods.removePropertyChangeListener(this);
        unit = null;
    }

    /**
     * Fill in an end turn message into a new panel and add it.
     */
    private void fillEndPanel() {
        MigPanel panel = newPanel(new MigLayout("wrap 1, center",
                                                "[center]", ""));
        String labelString = Messages.message("infoPanel.endTurn");
        final int width = panel.getWidth() - lib.scaleInt(20);
        for (String s : splitText(labelString, " /",
                                  getFontMetrics(this.font), width)) {
            JLabel label = new JLabel(s);
            label.setFont(this.font);
            panel.add(label);
        }
        JButton button = new JButton(getFreeColClient().getActionManager()
            .getFreeColAction(EndTurnAction.id));
        button.setFont(this.font);
        panel.add(button);

        setPanel(panel);
    }
    
    /**
     * Fill map transform information into a new panel and add it.
     *
     * @param mapTransform The {@code MapTransform} to display.
     * @return The {@code MapTransform}.
     */
    private MapTransform fillMapPanel(MapTransform mapTransform) {
        MigPanel panel = newPanel(new BorderLayout());
        
        final JPanel p = (mapTransform == null) ? null
            : mapTransform.getDescriptionPanel();
        if (p != null) {
            p.setOpaque(false);
            final Dimension d = p.getPreferredSize();
            p.setBounds(0, (this.getHeight() - d.height)/2,
                        this.getWidth(), d.height);
            panel.add(p, BorderLayout.CENTER);
        }

        setPanel(panel);
        return mapTransform;
    }

    /**
     * Fill tile information into a new panel and add it.
     *
     * @param tile The {@code Tile} to display.
     * @return The {@code Tile}.
     */
    private Tile fillTilePanel(Tile tile) {
        MigPanel panel = newPanel(new MigLayout("fill, wrap " + (PRODUCTION+1) + ", gap 1 1",
                "", ""));

        if (tile != null) {
            BufferedImage image = getGUI()
                .createTileImageWithBeachBorderAndItems(tile);
            if (tile.isExplored()) {
                final int width = panel.getWidth() - SLACK;
                String text = Messages.message(tile.getLabel());
                for (String s : splitText(text, " /",
                                          getFontMetrics(this.font), width)) {
                    JLabel label = new JLabel(s);
                    label.setFont(this.font);
                    panel.add(label, "span, align center");
                }
                panel.add(new JLabel(new ImageIcon(image)), "spany");
                final Player owner = tile.getOwner();
                if (owner == null) {
                    panel.add(new JLabel(), "span " + PRODUCTION);
                } else {
                    StringTemplate t = owner.getCountryLabel();
                    JLabel label = Utility.localizedLabel(t);
                    label.setFont(this.font);
                    panel.add(label, "span " + PRODUCTION);
                }

                JLabel defenceLabel = Utility.localizedLabel(StringTemplate
                    .template("infoPanel.defenseBonus")
                    .addAmount("%bonus%", tile.getDefenceBonusPercentage()));
                defenceLabel.setFont(this.font);
                panel.add(defenceLabel, "span " + PRODUCTION);

                JLabel moveLabel = Utility.localizedLabel(StringTemplate
                    .template("infoPanel.movementCost")
                    .addAmount("%cost%", tile.getType().getBasicMoveCost()/3));
                moveLabel.setFont(this.font);
                panel.add(moveLabel, "span " + PRODUCTION);

                List<AbstractGoods> produce
                    = sort(tile.getType().getPossibleProduction(true),
                           AbstractGoods.descendingAmountComparator);
                if (produce.isEmpty()) {
                    panel.add(new JLabel(), "span " + PRODUCTION);
                } else {
                    for (AbstractGoods ag : produce) {
                        GoodsType type = ag.getType();
                        int n = tile.getPotentialProduction(type, null);
                        JLabel label = new JLabel(String.valueOf(n),
                            new ImageIcon(lib.getSmallGoodsTypeImage(type)),
                            JLabel.RIGHT);
                        label.setToolTipText(Messages.getName(type));
                        label.setFont(this.font);
                        panel.add(label);
                    }
                }
            } else {
                panel.add(Utility.localizedLabel("unexplored"),
                    "span, align center");
                panel.add(new JLabel(new ImageIcon(image)), "spany");
            }
        }

        setPanel(panel);
        return tile;
    }

    /**
     * Fill unit information into a new panel and add it.
     *
     * @param unit The {@code Unit} to display.
     * @return The {@code Unit}.
     */
    private Unit fillUnitPanel(Unit unit) {
        BufferedImage portrait = lib.getScaledUnitImage(unit);
        double scale = Math.min(1.0, Math.min(lib.scaleInt(78) / (double)portrait.getWidth(),
            lib.scaleInt(70) / (double)portrait.getHeight()));
        ImageIcon ii = new ImageIcon(scale == 1.0 ? portrait : ImageUtils.createResizedImage(portrait,
            Math.max(1, (int)Math.round(scale * portrait.getWidth())),
            Math.max(1, (int)Math.round(scale * portrait.getHeight())), true));
        final int width = ii.getIconWidth();
        MigPanel panel = newPanel(new MigLayout("wrap 1, fillx, insets 4 5, gap 1 4", "[grow,fill]", ""));
        MigPanel header = new MigPanel(new MigLayout("wrap 2, fillx, insets 0, gap 5 1", "[][fill,grow]", ""));
        header.setOpaque(false);
        header.add(new JLabel(ii), "spany, center");
        Font heading = embedded ? lib.getScaledFont("header-plain-small", null) : this.font;
        String description = unit.getDescription(Unit.UnitLabelType.FULL);
        for (String line : splitText(description, " /", getFontMetrics(heading),
                panel.getWidth() - width - lib.scaleInt(18))) {
            JLabel label = new JLabel(line);
            label.setFont(heading);
            header.add(label);
        }
        String moves = unit.isInEurope() ? Messages.getName(unit.getOwner().getEurope())
            : Messages.message("infoPanel.moves") + " " + unit.getMovesAsString();
        JLabel moveLabel = new JLabel(moves);
        moveLabel.setFont(font);
        header.add(moveLabel);
        if (unit.getState() == Unit.UnitState.IMPROVING && unit.getWorkImprovement() != null) {
            JLabel order = new JLabel(Messages.getName(unit.getWorkImprovement().getType().getId()));
            order.setFont(font);
            header.add(order);
        }
        panel.add(header);

        if (unit.isCarrier() && (!unit.getUnitList().isEmpty() || !unit.getGoodsList().isEmpty())) {
            MigPanel cargo = new MigPanel(new MigLayout("insets 0, gap 5 2, alignx left"));
            cargo.setOpaque(false);
            List<JLabel> labels = new ArrayList<>();
            labels.add(Utility.localizedLabel("cargo"));
            for (Unit passenger : unit.getUnitList()) {
                JLabel label = new JLabel(new ImageIcon(lib.getSmallerUnitImage(passenger)));
                label.setToolTipText(passenger.getDescription(Unit.UnitLabelType.NATIONAL));
                labels.add(label);
            }
            for (Goods goods : unit.getGoodsList()) {
                ImageIcon icon = new ImageIcon(lib.getSmallerGoodsTypeImage(goods.getType()));
                JLabel label = new JLabel(String.valueOf(goods.getAmount()), icon, JLabel.LEFT);
                label.setToolTipText(Messages.message(goods.getLabel(true)));
                labels.add(label);
            }
            int lineWidth = 0;
            int available = panel.getWidth() - lib.scaleInt(20);
            for (JLabel label : labels) {
                label.setFont(font);
                int next = label.getPreferredSize().width + lib.scaleInt(5);
                if (lineWidth > 0 && lineWidth + next > available) {
                    cargo.add(label, "newline");
                    lineWidth = next;
                } else {
                    cargo.add(label);
                    lineWidth += next;
                }
            }
            panel.add(cargo);
        }
        setPanel(panel);
        return unit;
    }

    /**
     * Update this {@code InfoPanel} to end turn mode.
     */
    public void update() {
        if (getFreeColClient().isMapEditor()) {
            changeMode(InfoPanelMode.NONE);
            removeAll();
            revalidate();
            repaint();
        } else {
            boolean updated = false;
            InfoPanelMode oldMode = changeMode(InfoPanelMode.END);
            if (oldMode != InfoPanelMode.END) {
                fillEndPanel();
                updated = true;
            }
            logger.info("InfoPanel " + ((updated) ? "updated " : "maintained ")
                    + oldMode + " -> " + this.mode);
        }
    }
        
    /**
     * Update this {@code InfoPanel} to map mode with a given transform.
     *
     * @param mapTransform The {@code MapTransform} to display.
     */
    public void update(MapTransform mapTransform) {
        boolean updated = false;
        InfoPanelMode oldMode = changeMode(InfoPanelMode.MAP);
        if (oldMode != InfoPanelMode.MAP || mapTransform != this.mapTransform) {
            this.mapTransform = fillMapPanel(mapTransform);
            updated = true;
        }
        logger.info("InfoPanel " + ((updated) ? "updated " : "maintained ")
            + oldMode + " -> " + this.mode + " with " + mapTransform);
    }

    /**
     * Update this {@code InfoPanel} to tile mode with a given tile.
     *
     * @param tile The displayed {@code Tile}.
     */
    public void update(Tile tile) {
        boolean updated = false;
        InfoPanelMode oldMode = changeMode(InfoPanelMode.TILE);
        if (oldMode != InfoPanelMode.TILE || tile != this.tile) {
            this.tile = fillTilePanel(tile);
            updated = true;
        }
        logger.info("InfoPanel " + ((updated) ? "updated " : "maintained ")
            + oldMode + " -> " + this.mode + " with tile " + tile);
    }

    /**
     * Update this {@code InfoPanel} to unit mode with a given unit.
     *
     * @param unit The displayed {@code Unit}.
     */
    public void update(Unit unit) {
        // Switch to end turn display if no active unit
        if (unit == null) {
            update();
            return;
        }
        
        boolean updated = false;
        InfoPanelMode oldMode = changeMode(InfoPanelMode.UNIT);
        if (unit != this.unit) {
            stopWatchingUnit();
            unit.addPropertyChangeListener(this);
            GoodsContainer gc = unit.getGoodsContainer();
            if (gc != null) gc.addPropertyChangeListener(this);
        }
        // Always call fillUnitPanel because while the unit may not
        // change, its annotations (such as moves left) might
        this.unit = fillUnitPanel(unit);
        updated = true;
        logger.info("InfoPanel " + ((updated) ? "updated " : "maintained ")
            + oldMode + " -> " + this.mode + " with unit " + unit);
    }

    /**
     * Refresh this panel.
     *
     */
    public void refresh() {
        switch (this.mode) {
        case END:
            fillEndPanel();
            break;
        case MAP:
            fillMapPanel(this.mapTransform);
            break;
        case TILE:
            fillTilePanel(this.tile);
            break;
        case UNIT:
            fillUnitPanel(this.unit);
            break;
        default:
            break;
        }
    }

    @Override
    public PopupPosition getFramePopupPosition() {
        return PopupPosition.LOWER_RIGHT;
    }
    
    @Override
    public String getFrameTitle() {
        return Messages.message("infoPanel.title");
    }

    // Interface PropertyChangeListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void propertyChange(PropertyChangeEvent event) {
        if (SwingUtilities.isEventDispatchThread()) refresh();
        else SwingUtilities.invokeLater(this::refresh);
    }
}
