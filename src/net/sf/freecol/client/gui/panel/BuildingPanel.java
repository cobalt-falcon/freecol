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

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JToolTip;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.label.ProductionLabel;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.tooltip.*;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ProductionInfo;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * This panel represents a single building in a Colony.
 */
public class BuildingPanel extends MigPanel implements PropertyChangeListener {

    private static final Logger logger = Logger.getLogger(BuildingPanel.class.getName());

    /** The enclosing client. */
    private final FreeColClient freeColClient;

    /** The Building to display. */
    private final Building building;

    /** Labels for any units present. */
    private final List<UnitLabel> unitLabels = new ArrayList<>();
    
    private final Dimension unscaledMinimumWorkerAndProductionSize;
    private net.sf.freecol.client.gui.PreparedImageIcon preparedImage;
    private float displayScale = 1f;
    private javax.swing.JPanel colonyInformation;

    protected boolean useColonyInformation() { return false; }

    /** Art may shrink, but the staff and numbers have an independent readable size. */
    public Dimension getPreferredSizeAtScale(float scale) {
        if (!useColonyInformation() || colonyInformation == null) {
            Dimension d = getPreferredSize();
            return new Dimension(Math.max(1, Math.round(d.width * scale / displayScale)),
                Math.max(1, Math.round(d.height * scale / displayScale)));
        }
        Dimension art = getImageLibrary().getBuildingImageSize(building, 1.25f * scale);
        Dimension info = colonyInformation.getPreferredSize();
        return new Dimension(Math.max(art.width, info.width), art.height + info.height);
    }

    /** Fit building artwork while keeping the colony information readable. */
    public float getDisplayScale() { return displayScale; }
    public void setDisplayScale(float scale) {
        if (Math.abs(displayScale - scale) < .001f) return;
        displayScale = scale;
        update();
    }

    private int fitted(int value) { return Math.max(1, Math.round(value * displayScale)); }

    /** Read-only production badges may be painted smaller; workers remain real labels. */
    private javax.swing.JComponent fittedBadge(javax.swing.JComponent badge) {
        if (displayScale == 1f) return badge;
        return new javax.swing.JComponent() {
            { setToolTipText(badge.getToolTipText()); }
            public Dimension getPreferredSize() {
                Dimension d = badge.getPreferredSize();
                return new Dimension(fitted(d.width), fitted(d.height));
            }
            public Dimension getMinimumSize() { return getPreferredSize(); }
            protected void paintComponent(Graphics g) {
                Dimension d = badge.getPreferredSize();
                badge.setSize(d);
                java.awt.Graphics2D copy = (java.awt.Graphics2D) g.create();
                try { copy.scale(displayScale, displayScale); badge.paint(copy); }
                finally { copy.dispose(); }
            }
        };
    }

    private javax.swing.Icon fittedIcon(javax.swing.Icon icon) {
        if (icon == null || displayScale == 1f) return icon;
        final float scale = displayScale;
        return new javax.swing.Icon() {
            public int getIconWidth() { return Math.max(1, Math.round(icon.getIconWidth() * scale)); }
            public int getIconHeight() { return Math.max(1, Math.round(icon.getIconHeight() * scale)); }
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                java.awt.Graphics2D copy = (java.awt.Graphics2D) g.create();
                try { copy.translate(x, y); copy.scale(scale, scale); icon.paintIcon(c, copy, 0, 0); }
                finally { copy.dispose(); }
            }
        };
    }


    /**
     * Creates this BuildingPanel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param building The building to display information from.
     */
    public BuildingPanel(FreeColClient freeColClient, Building building) {
        super(new MigLayout("ins 0 0 0 0, gap 0 0", layoutConstraintString(building), "0:push[32!, bottom]0[58!, bottom]"));
        this.freeColClient = freeColClient;
        this.building = building;
        this.unscaledMinimumWorkerAndProductionSize = new Dimension(Math.max(64, building.getUnitCapacity() * 32), 90);

        setToolTipText(" ");
    }

    private static String layoutConstraintString(Building building) {
        return "push" + layoutWorkerString(building) + "push";
    }

    private static String layoutWorkerString(Building building) {
        if (building.getUnitCapacity() < 2) {
            return "[64!]";
        }
        final StringBuilder sb = new StringBuilder();
        for (int i=0; i<building.getUnitCapacity(); i++) {
            sb.append("[32!]");
        }
        return sb.toString();
    }

    private ImageLibrary getImageLibrary() {
        return this.freeColClient.getGUI().getFixedImageLibrary();
    }

    /**
     * Initialize this building panel.
     */
    public void initialize() {
        cleanup();
        addPropertyChangeListeners();
        update();
    }

    /**
     * Clean up this building panel.
     */
    protected void cleanup() {
        preparedImage = null;
        unitLabels.clear();
        removePropertyChangeListeners();
        removeAll();
    }

    /**
     * Add any property change listeners.
     */
    protected void addPropertyChangeListeners() {
        if (building != null) {
            building.addPropertyChangeListener(this);
        }
    }

    /**
     * Remove any property change listeners.
     */
    protected void removePropertyChangeListeners() {
        if (building != null) {
            building.removePropertyChangeListener(this);
        }
    }

    /**
     * Update up this building panel.
     */
    protected void update() {
        removeAll();
        unitLabels.clear();
        if (useColonyInformation()) {
            updateColonyInformation();
            return;
        }
        StringBuilder columns = new StringBuilder("push");
        for (int i = 0; i < Math.max(1, building.getUnitCapacity()); i++)
            columns.append("[").append(fitted(building.getUnitCapacity() < 2 ? 64 : 32)).append("!]");
        columns.append("push");
        net.miginfocom.swing.MigLayout layout = (net.miginfocom.swing.MigLayout) getLayout();
        layout.setColumnConstraints(columns.toString());
        layout.setRowConstraints("0:push[" + fitted(32) + "!, bottom]0[" + fitted(58) + "!, bottom]");

        final Colony colony = building.getColony();
        ProductionLabel productionOutput = null;
        ProductionInfo info = building.getProductionInfo();
        AbstractGoods output = (info == null) ? null
            : first(info.getProduction());
        if (output != null && output.getAmount() > 0) {
            if (building.hasAbility(Ability.AVOID_EXCESS_PRODUCTION)) {
                int stored = colony.getGoodsCount(output.getType());
                int capacity = colony.getWarehouseCapacity();
                if (output.getAmount() + stored > capacity) {
                    output = new AbstractGoods(output.getType(),
                                               capacity - stored);
                }
            }
            AbstractGoods maximum = info.getMaximumProduction().isEmpty()
                ? output : info.getMaximumProduction().get(0);
            productionOutput = new ProductionLabel(freeColClient, output,
                                                   maximum.getAmount());
        }
        JLabel upkeep = null;
        if (building.getSpecification().getBoolean(GameOptions.ENABLE_UPKEEP)
            && building.getType().getUpkeep() > 0) {
            upkeep = new UpkeepLabel(building.getType().getUpkeep());
        }
        if (productionOutput == null) {
            if (upkeep != null) {
                add(fittedBadge(upkeep), "span, align center");
            } else {
                final JLabel nothing = new JLabel();
                nothing.setOpaque(false);
                add(nothing, "span, align center");
            }
        } else if (upkeep == null) {
            add(fittedBadge(productionOutput), "span, align center");
        } else {
            add(fittedBadge(productionOutput), "span, split 2, align center");
            add(fittedBadge(upkeep));
        }

        for (Unit unit : building.getUnitList()) {
            UnitLabel unitLabel = new UnitLabel(freeColClient, unit, true);
            unitLabel.setIcon(fittedIcon(unitLabel.getIcon()));
            unitLabel.setDisabledIcon(fittedIcon(unitLabel.getDisabledIcon()));
            unitLabels.add(unitLabel);
            add(unitLabel);
        }
        
        final Dimension minimumWorkerAndProductionSize = getImageLibrary().scale(new Dimension(
            fitted(unscaledMinimumWorkerAndProductionSize.width), fitted(unscaledMinimumWorkerAndProductionSize.height)));
        
        preparedImage = new net.sf.freecol.client.gui.PreparedImageIcon(
            () -> getBuildingImageScale() == 1f && displayScale == 1f
                ? getImageLibrary().requestBuildingImage(building)
                : getImageLibrary().requestBuildingImage(building, getBuildingImageScale()), this);
        final Dimension minimumSizeForImage = new Dimension(preparedImage.getIconWidth(), preparedImage.getIconHeight());
        setMinimumSize(largestWidthAndHeight(minimumWorkerAndProductionSize, minimumSizeForImage));
        
        final Dimension preferredSizeForImage = getBuildingImageScale() == 1f && displayScale == 1f
            ? getImageLibrary().determineMaxSizeUsingSizeFromAllLevels(building.getType(), building.getOwner())
            : minimumSizeForImage;
        setPreferredSize(largestWidthAndHeight(minimumWorkerAndProductionSize, preferredSizeForImage));
        revalidate();
        repaint();
    }

    private void updateColonyInformation() {
        final ImageLibrary lib = getImageLibrary();
        setLayout(new java.awt.BorderLayout());
        colonyInformation = new javax.swing.JPanel(new MigLayout("ins 3, gap 2, wrap 1", "[center,grow]", "[]0[]")) {
            @Override public JToolTip createToolTip() { return BuildingPanel.this.createToolTip(); }
        };
        colonyInformation.setToolTipText(" ");
        colonyInformation.setUI(new javax.swing.plaf.basic.BasicPanelUI());
        colonyInformation.setBackground(new java.awt.Color(48, 34, 24));
        colonyInformation.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(113, 88, 55)));
        javax.swing.JPanel staff = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 2, 0));
        staff.setUI(new javax.swing.plaf.basic.BasicPanelUI());
        staff.setOpaque(false);
        for (Unit unit : building.getUnitList()) {
            UnitLabel worker = new UnitLabel(freeColClient, unit, true);
            worker.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(184, 155, 101)),
                javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1)));
            unitLabels.add(worker);
            staff.add(worker);
        }
        for (int i = building.getUnitCount(); i < building.getUnitCapacity(); i++) {
            JLabel empty = new JLabel("+", JLabel.CENTER) {
                @Override public JToolTip createToolTip() { return BuildingPanel.this.createToolTip(); }
            };
            empty.setPreferredSize(lib.scale(new Dimension(28, 44)));
            empty.setForeground(new java.awt.Color(157, 145, 122));
            empty.setFont(lib.getScaledFont("simple-bold-small", null));
            empty.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(91, 73, 51)));
            empty.setToolTipText(" ");
            staff.add(empty);
        }
        if (building.getUnitCapacity() > 0) colonyInformation.add(staff);
        ProductionInfo info = building.getProductionInfo();
        if (!net.sf.freecol.client.gui.BuildingProductionPreview.outputTypes(building).isEmpty()) {
            colonyInformation.add(new BuildingOutputLabel(freeColClient, building,
                info == null ? new ProductionInfo() : info, false, true));
        } else if (building.getUnitCapacity() > 0) {
            JLabel count = new JLabel(building.getUnitCount() + "/" + building.getUnitCapacity());
            count.setForeground(new java.awt.Color(238, 224, 193));
            colonyInformation.add(count);
        }
        if (building.getSpecification().getBoolean(GameOptions.ENABLE_UPKEEP) && building.getType().getUpkeep() > 0)
            colonyInformation.add(new UpkeepLabel(building.getType().getUpkeep()));
        if (colonyInformation.getComponentCount() > 0) add(colonyInformation, java.awt.BorderLayout.SOUTH);
        else colonyInformation.setPreferredSize(new Dimension(0, 0));
        preparedImage = new net.sf.freecol.client.gui.PreparedImageIcon(
            () -> lib.requestBuildingImage(building, getBuildingImageScale()), this);
        Dimension size = getPreferredSizeAtScale(displayScale);
        setPreferredSize(size);
        setMinimumSize(size);
        revalidate();
        repaint();
    }

    private Dimension largestWidthAndHeight(Dimension d1, Dimension d2) {
        return new Dimension(Math.max(d1.width, d2.width), Math.max(d1.height, d2.height));
    }

    /** Colony presentation may enlarge the existing cached artwork without affecting other screens. */
    protected float getBuildingImageScale() { return 1f; }

    /**
     * Get the building this panel displays.
     *
     * @return The displayed {@code Building}.
     */
    public Building getBuilding() {
        return building;
    }

    /**
     * Get any unit labels for the units present.
     *
     * @return A list of {@code UnitLabel}s.
     */
    public List<UnitLabel> getUnitLabels() {
        return unitLabels;
    }


    // Interface PropertyChangeListener

    /**
     * {@inheritDoc}
     *
     * Changes a property upon an interaction event, then logs the change
     * when FreeCol is run on the Level.FINEST setting. The logging can be
     * useful for debugging issues with a given building.
     */
    @Override
    public void propertyChange(PropertyChangeEvent event) {
        String property = event.getPropertyName();
        logger.finest(building.getId() + " change " + property
                      + ": " + event.getOldValue()
                      + " -> " + event.getNewValue());
        update();
    }


    // Override JComponent

    /**
     * {@inheritDoc}
     */
    @Override
    public JToolTip createToolTip() {
        return new BuildingToolTip(freeColClient, building);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void paintComponent(Graphics g) {
        if (preparedImage == null) return;
        final Dimension size = getSize();
        preparedImage.paintIcon(this, g, (size.width - preparedImage.getIconWidth()) / 2,
            useColonyInformation() ? 0 : size.height - preparedImage.getIconHeight());
    }


    /**
     * A special label to display the building upkeep required.
     */
    public class UpkeepLabel extends JLabel {

        /** The base image to display. */
        private final int number;

        /** The font for the label. */
        private final Font font;

        /**
         * Create an upkeep label.
         *
         * @param number The upkeep cost.
         */
        public UpkeepLabel(int number) {
            super(new ImageIcon(getImageLibrary()
                .getScaledImage(ImageLibrary.ICON_COIN)));
            this.number = number;
            this.font = getImageLibrary().getScaledFont("simple-bold-tiny", null);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void paintComponent(Graphics g) {
            getIcon().paintIcon(null, g, 0, 0);
            ImageLibrary lib = getImageLibrary();
            BufferedImage img = lib.getStringImage(g, Integer.toString(number),
                getForeground(), this.font);
            g.drawImage(img,
                (getIcon().getIconWidth() - img.getWidth(null))/2,
                (getIcon().getIconHeight() - img.getHeight(null))/2, null);
        }
    }
}
