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

import static net.sf.freecol.common.util.CollectionUtils.dump;
import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ComponentInputMap;
import javax.swing.ImageIcon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.label.GoodsLabel;
import net.sf.freecol.client.gui.label.ProductionLabel;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.panel.FreeColButton.ButtonStyle;
import net.sf.freecol.client.gui.panel.WrapLayout.HorizontalGap;
import net.sf.freecol.client.gui.panel.WrapLayout.LayoutStyle;
import net.sf.freecol.client.gui.tooltip.RebelToolTip;
import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.BuildableType;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Colony.ColonyChangeEvent;
import net.sf.freecol.common.model.ColonyTile;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.NoClaimReason;
import net.sf.freecol.common.model.ProductionInfo;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitLocation.NoAddReason;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.util.ImageUtils;


/**
 * This is a panel for the Colony display.  It shows the units that
 * are working in the colony, the buildings and much more.
 * <p>
 * Beware that in debug mode, this might be a server-side version of
 * the colony which is why we need to call getColony().getSpecification()
 * to get the spec that corresponds to the good types in this colony.
 * <p>
 */
public final class ColonyPanel extends PortPanel
    implements PropertyChangeListener {

    private static final Logger logger = Logger.getLogger(ColonyPanel.class.getName());

    /** The height of the area in whichcomponentRe autoscrolling should happen. */
    public static final int SCROLL_AREA_HEIGHT = 40;

    /** The speed of the scrolling. */
    public static final int SCROLL_SPEED = 40;

    final Map<BuildingType, PreparedImageIcon> cachedDefensiveBuildingImage = new HashMap<>();
    private Building cachedDocksBuilding;
    private BuildingType cachedDocksType;
    private PreparedImageIcon cachedDocksImage;
    
    // Buttons
    private JButton unloadButton
        = Utility.localizedButton("unload");

    private JButton fillButton
        = Utility.localizedButton("load");

    private JButton warehouseButton = new FreeColButton(Messages.message("colonyPanel.warehouse"))
            .withButtonStyle(ButtonStyle.SIMPLE);

    private JButton buildQueueButton = new FreeColButton(Messages.message("colonyPanel.buildQueue"))
            .withButtonStyle(ButtonStyle.SIMPLE);

    private JButton colonyUnitsButton = new FreeColButton(Messages.message("colonyPanel.colonyUnits"))
            .withButtonStyle(ButtonStyle.SIMPLE);

    // Only present in debug mode
    private JButton setGoodsButton = null;
    private JButton addBuildingButton = null;
    private JButton traceWorkButton = null;

    /** The {@code Colony} this panel is displaying. */
    private Colony colony;

    // inherit PortPanel.pressListener
    // inherit PortPanel.defaultTransferHandler
    // inherit PortPanel.selectedUnitLabel

    private transient MouseListener releaseListener = null;

    // Subparts
    private final JComboBox<Colony> nameBox = new JComboBox<>();

    private JPanel netProductionPanel = null;

    private JScrollPane buildingsScroll = null;
    private BuildingsPanel buildingsPanel = null;

    private JScrollPane cargoScroll = null;
    // inherit protected PortPanel.cargoPanel

    private ConstructionPanel constructionPanel = null;

    private JScrollPane inPortScroll = null;
    // inherit protected PortPanel.inPortPanel

    private JScrollPane outsideColonyScroll = null;
    private OutsideColonyPanel outsideColonyPanel = null;

    private PopulationPanel populationPanel = null;
    private JPanel residentRow;
    private JLabel residentCount;
    private Unit residentSelection;
    private ColonyBuildingsBackdrop buildingsBackdrop;

    private TilesPanel tilesPanel = null;

    private JScrollPane warehouseScroll = null;
    private WarehousePanel warehousePanel = null;
    
    private JPanel upperRightPanel = null;
    private BufferedImage colonyTitleImage = null;
    
    private boolean fullscreen = false;

    // The action commands

    private final ActionListener unloadCmd = ae -> {
        final Unit unit = getSelectedUnit();
        if (unit == null || !unit.isCarrier()) return;
        for (Goods goods : unit.getGoodsList()) {
            igc().unloadCargo(goods, false);
        }
        for (Unit u : unit.getUnitList()) {
            igc().leaveShip(u);
        }
        cargoPanel.update();
        updateOutsideColonyPanel();
        unloadButton.setEnabled(false);
        fillButton.setEnabled(false);
    };

    private final ActionListener warehouseCmd = ae -> {
        getGUI().showWarehouseDialog(getColony(), updated -> {
            if (updated) {
                updateWarehousePanel();
            }
        });
    };

    private final ActionListener buildQueueCmd = ae -> {
        getGUI().showBuildQueuePanel(getColony());
        updateConstructionPanel();
        updateResidentRow();
    };

    private final ActionListener fillCmd = ae -> {
        final Unit unit = getSelectedUnit();
        if (unit == null || !unit.isCarrier()) return;
        final Colony colony = getColony();
        for (Goods goods : unit.getCompactGoodsList()) {
            final GoodsType type = goods.getType();
            int space = unit.getLoadableAmount(type);
            int count = colony.getGoodsCount(type);
            if (space > 0 && count > 0) {
                int n = Math.min(space, count);
                igc().loadCargo(new Goods(goods.getGame(), colony, type, n),
                                unit);
            }
        }
    };

    private final ActionListener colonyUnitsCmd =
        ae -> generateColonyUnitsMenu();

    private final ActionListener setGoodsCmd = ae -> {
        DebugUtils.setColonyGoods(getFreeColClient(), colony);
        updateWarehousePanel();
        updateProduction();
    };

    private final ActionListener addBuildingCmd = ae -> {
        final Colony here = colony;
        final BuildingType built
            = DebugUtils.addColonyBuilding(getFreeColClient(), here);
        if (built == null) return;
        // The server's update of the colony arrives a moment later.
        final javax.swing.Timer timer = new javax.swing.Timer(100, null);
        final int[] tries = { 0 };
        timer.addActionListener(e -> {
                final Building b = here.getBuilding(built);
                if ((b != null && b.getType() == built) || ++tries[0] > 30) {
                    timer.stop();
                    if (colony == here) {
                        here.invalidateCache();
                        update();
                        updateProduction();
                    }
                }
            });
        timer.start();
    };

    private final ActionListener occupationCmd =
        ae -> colony.setOccupationTrace(!colony.getOccupationTrace());


    /**
     * The constructor for the panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param colony The {@code Colony} to display in this panel.
     */
    public ColonyPanel(FreeColClient freeColClient, Colony colony) {
        super(freeColClient, new MigLayout());

        getMigLayout().setLayoutConstraints("fill, wrap 2, insets 0, gap 0 0");
        getMigLayout().setColumnConstraints("[fill][474!]");
        getMigLayout().setRowConstraints("[]0[]0[][growprio 150,shrinkprio 50][][]");
        
        final Player player = getMyPlayer();
        // Do not just use colony.getOwner() == getMyPlayer() because
        // in debug mode we are in the *server* colony, and the equality
        // will fail.
        editable = colony.getOwner().getId().equals(player.getId());

        // Only enable the set goods button in debug mode when not spying
        if (editable && FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
            setGoodsButton = Utility.localizedButton("colonyPanel.setGoods");
            addBuildingButton = Utility.localizedButton("colonyPanel.addBuilding");
            traceWorkButton = Utility.localizedButton("colonyPanel.traceWork");
        }

        // Use ESCAPE for closing the ColonyPanel:
        InputMap closeIM = new ComponentInputMap(okButton);
        closeIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0, false),
                    "pressed");
        closeIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0, true),
                    "released");
        SwingUtilities.replaceUIInputMap(okButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, closeIM);
        okButton.setText(Messages.message("close"));

        InputMap unloadIM = new ComponentInputMap(unloadButton);
        unloadIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_U, 0, false),
                     "pressed");
        unloadIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_U, 0, true),
                     "released");
        SwingUtilities.replaceUIInputMap(unloadButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, unloadIM);

        InputMap fillIM = new ComponentInputMap(fillButton);
        fillIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, 0, false),
                   "pressed");
        fillIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, 0, true),
                   "released");
        SwingUtilities.replaceUIInputMap(fillButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, fillIM);

        InputMap warehouseIM = new ComponentInputMap(warehouseButton);
        warehouseIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_W, 0, false),
                        "pressed");
        warehouseIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_W, 0, true),
                        "released");
        SwingUtilities.replaceUIInputMap(warehouseButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, warehouseIM);

        InputMap buildQueueIM = new ComponentInputMap(buildQueueButton);
        buildQueueIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_B, 0, false),
                         "pressed");
        buildQueueIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_B, 0, true),
                         "released");
        SwingUtilities.replaceUIInputMap(buildQueueButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, buildQueueIM);

        InputMap colonyUnitsIM = new ComponentInputMap(colonyUnitsButton);
        colonyUnitsIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, 0, false),
                          "pressed");
        colonyUnitsIM.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, 0, true),
                          "released");
        SwingUtilities.replaceUIInputMap(colonyUnitsButton,
            JComponent.WHEN_IN_FOCUSED_WINDOW, colonyUnitsIM);

        defaultTransferHandler
            = new DefaultTransferHandler(freeColClient, this);
        pressListener = new DragListener(freeColClient, this);
        releaseListener = new DropListener();
        selectedUnitLabel = null;

        // Make the colony label
        StringBuilder sb = new StringBuilder(32);
        String compat = colony.getName();
        if (editable) {
            for (Colony c : player.getColonyList()) {
                this.nameBox.addItem(c);
                sb.append(c.getName());
            }
        } else {
            this.nameBox.addItem(colony);
            sb.append(colony.getName());
        }
        Font nameBoxFont = FontLibrary.getScaledFont("header-plain-big", compat);
        
        this.nameBox.setFont(nameBoxFont);
        this.nameBox.setBorder(BorderFactory.createEmptyBorder());
        this.nameBox.setSelectedItem(colony);
        // Settlement, village or town, by its number of colonists.
        String sizeText = Messages.message(StringTemplate
            .template("colonyPanel.settlementSize")
            .add("%size%", colony.getSizeNameKey())
            .addAmount("%count%", colony.getApparentUnitCount()));
        sizeText += " - " + Messages.message("roadNetwork.linkedTo") + " "
            + RoadNetwork.getLinkedNames(colony, player);
        this.nameBox.setToolTipText(sizeText);
        this.nameBox.getInputMap().put(KeyStroke.getKeyStroke("LEFT"),
                                       "selectPrevious2");
        this.nameBox.getInputMap().put(KeyStroke.getKeyStroke("RIGHT"),
                                       "selectNext2");

        netProductionPanel = new JPanel(new WrapLayout()
                .withLayoutStyle(LayoutStyle.PREFER_BOTTOM)
                .withHorizontalGap(HorizontalGap.AUTO_BOTTOM, 0, getImageLibrary().scaleInt(5)));
        netProductionPanel.setOpaque(false);

        buildingsPanel = new BuildingsPanel();
        buildingsPanel.setOpaque(false);
        buildingsScroll = new JScrollPane(buildingsPanel,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER) {

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(1, 1);
            }
        };
        
        buildingsScroll.getViewport().setOpaque(false);
        buildingsScroll.setBorder(null);
        buildingsScroll.setOpaque(false);
        buildingsScroll.getViewport().addMouseListener(frameMoveDispatchListener);
        buildingsScroll.getViewport().addMouseMotionListener(frameMoveDispatchListener);

        cargoPanel = new ColonyCargoPanel(freeColClient);
        cargoScroll = new JScrollPane(cargoPanel,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        cargoScroll.setBorder(null);
        cargoPanel.addMouseListener(frameMoveDispatchListener);
        cargoPanel.addMouseMotionListener(frameMoveDispatchListener);

        constructionPanel = new ConstructionPanel(freeColClient, colony, true);
        constructionPanel.setForeground(Color.WHITE);

        inPortPanel = new ColonyInPortPanel();
        inPortScroll = new JScrollPane(inPortPanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        inPortScroll.getVerticalScrollBar().setUnitIncrement(16);
        inPortScroll.setBorder(null);
        inPortScroll.setOpaque(false);
        inPortScroll.getViewport().setOpaque(false);
        inPortPanel.addMouseListener(frameMoveDispatchListener);
        inPortPanel.addMouseMotionListener(frameMoveDispatchListener);

        outsideColonyPanel = new OutsideColonyPanel();
        outsideColonyScroll = new JScrollPane(outsideColonyPanel,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        outsideColonyScroll.getVerticalScrollBar().setUnitIncrement(16);
        outsideColonyScroll.setBorder(null);
        outsideColonyScroll.setOpaque(false);
        outsideColonyScroll.getViewport().setOpaque(false);
        outsideColonyPanel.addMouseListener(frameMoveDispatchListener);
        outsideColonyPanel.addMouseMotionListener(frameMoveDispatchListener);

        populationPanel = new PopulationPanel();
        residentRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
        residentRow.setUI(new javax.swing.plaf.basic.BasicPanelUI());
        residentRow.setOpaque(true);
        residentRow.setBackground(new Color(61, 48, 35));
        residentCount = new JLabel();
        residentCount.setForeground(new Color(235, 222, 192));
        JScrollPane residents = new JScrollPane(residentRow,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        residents.setOpaque(false);
        residents.getViewport().setOpaque(false);
        residents.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(104, 79, 45)));
        residents.setPreferredSize(new Dimension(1, getImageLibrary().scaleInt(86)));
        residents.setMinimumSize(new Dimension(1, getImageLibrary().scaleInt(86)));
        buildingsBackdrop = new ColonyBuildingsBackdrop();
        buildingsBackdrop.add(buildingsScroll, BorderLayout.CENTER);
        buildingsBackdrop.add(residents, BorderLayout.SOUTH);

        tilesPanel = new TilesPanel();

        warehousePanel = new WarehousePanel();
        warehouseScroll = new JScrollPane(warehousePanel,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        warehouseScroll.setBorder(FreeColImageBorder.colonyWarehouseBorder);
        warehousePanel.addMouseListener(frameMoveDispatchListener);
        warehousePanel.addMouseMotionListener(frameMoveDispatchListener);

        InputMap nameIM = new ComponentInputMap(this.nameBox);
        nameIM.put(KeyStroke.getKeyStroke("LEFT"), "selectPrevious2");
        nameIM.put(KeyStroke.getKeyStroke("RIGHT"), "selectNext2");
        SwingUtilities.replaceUIInputMap(this.nameBox,
            JComponent.WHEN_IN_FOCUSED_WINDOW, nameIM);

        if (getGUI().getMapViewDimension().height < getImageLibrary().scaleInt(850)) {
            /*
             * TODO: Remove all borders and show the panel covering the
             *       entire screen (except for the menu bar.
             */
            fullscreen = true;
            setBorder(BorderFactory.createEmptyBorder());
        } else {
            setBorder(FreeColImageBorder.innerColonyPanelBorder);
        }

        setColony(colony);
        initialize();
        
        if (!fullscreen) {
            final Dimension startingSize = getFreeColClient().getGUI().getFixedImageLibrary().scale(new Dimension(1280, 700));
            getGUI().restoreSavedSize(this, startingSize);
        }
        
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                okButton.doClick();
            }
        });
    }
    
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void refreshLayout() {
        final Colony theColony = colony;
        closeColonyPanel();
        getGUI().showColonyPanel(theColony, null);
    }
    
    /**
     * Paints parts of the background/skins for the ColonyPanel. In the future
     * we will probably want to generalize this approach in order to allow
     * mods to define complex skins.
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        
        final Graphics2D g2d = (Graphics2D) g;
        
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        /*
         * Painting the backgrounds here avoids the need for a JLayeredPane (since we
         * want different backgrounds to overlay with partial transparency).
         */
        
        final Dimension size = getSize();
        
        final BufferedImage colonyDocksBackground = getImageLibrary().getColonyDocksBackground();
        if (colonyDocksBackground != null) {
            final int docksBottomLeftX = inPortScroll.getX();
            final int docksBottomLeftY = inPortScroll.getY() + inPortScroll.getHeight();
            int y = docksBottomLeftY - colonyDocksBackground.getHeight();
            g.drawImage(colonyDocksBackground, docksBottomLeftX, y, null);
            
            final BufferedImage colonyDocksSkyBackground = getImageLibrary().getColonyDocksSkyBackground();
            if (colonyDocksSkyBackground != null) {
                while (y > 0) {
                    y -= colonyDocksSkyBackground.getHeight();
                    g.drawImage(colonyDocksSkyBackground, docksBottomLeftX, y, null);
                }
            }
            
        }
        
        final Building docksBuilding = colony.getBuildings()
                .stream()
                .filter(b -> b.hasAbility(Ability.PRODUCE_IN_WATER))
                .sorted(Comparator.comparing(Building::getId)) // Stable sort, but there should only be one value.
                .findFirst()
                .orElse(null);
        final BuildingType docksType = docksBuilding == null ? null : docksBuilding.getType();
        if (docksBuilding != cachedDocksBuilding || docksType != cachedDocksType) {
            cachedDocksBuilding = docksBuilding;
            cachedDocksType = docksType;
            cachedDocksImage = docksBuilding == null ? null : new PreparedImageIcon(
                () -> getImageLibrary().requestBuildingImage(docksBuilding), this);
        }
        if (cachedDocksImage != null) {
            final int docksBottomLeftX = inPortScroll.getX();
            final int docksBottomLeftY = inPortScroll.getY() + inPortScroll.getHeight();
            final int y = docksBottomLeftY - cachedDocksImage.getIconHeight();
            cachedDocksImage.paintIcon(this, g, docksBottomLeftX, y);
        }
        
        final List<Building> defensiveBuildings = colony.getBuildings()
                .stream()
                .filter(b -> b.getType().isDefenceType())
                .sorted(Comparator.comparing(Building::getId)) // Stable sort. Might add a z-index property later.
                .collect(Collectors.toList());
        
        if (defensiveBuildings.isEmpty()) {
            paintOutsideColonyBackground(g2d, null);
        }
        
        for (Building defensiveBuilding : defensiveBuildings) {
            paintOutsideColonyBackground(g2d, defensiveBuilding.getType());
        }
        
        final BufferedImage unavailable = getImageLibrary().getScaledCargoHold(false);
        if (unavailable != null) {
            final int cargoHoldTopRightX = cargoScroll.getX() + cargoScroll.getWidth();
            final int cargoHoldTopRightY = cargoScroll.getY();
            g.drawImage(unavailable, cargoHoldTopRightX, cargoHoldTopRightY, null);
        }
        
        final BufferedImage nwBorder = getImageLibrary().getScaledImage("image.border.wooden.nw");
        final BufferedImage wBorder = getImageLibrary().getScaledImage("image.border.wooden.w");
        if (nwBorder != null && wBorder != null) {
            final int x = okButton.getX() + okButton.getWidth();
            int y = okButton.getY();
            g.drawImage(nwBorder, 
                    x,
                    y,
                    null);
            y += nwBorder.getHeight();
            
            while (y < size.height) {
                g.drawImage(wBorder, 
                        x,
                        y,
                        null);
                y += wBorder.getHeight();
            }
        }
        
        final BufferedImage sBorder = getImageLibrary().getScaledImage("image.border.wooden.s");
        if (sBorder != null) {
            int x = 0;
            int y = warehouseScroll.getY() + warehouseScroll.getHeight();
            while (x < size.width) {
                g.drawImage(sBorder, x, y, null);
                x += sBorder.getWidth();
            }
        }
        
        if (nwBorder != null && wBorder != null) {
            int x = warehouseScroll.getX() - nwBorder.getWidth();
            int y = warehouseScroll.getY();
            g.drawImage(nwBorder, x, y, null);
            y += nwBorder.getHeight();
            
            while (y < size.height) {
                g.drawImage(wBorder, 
                        x,
                        y,
                        null);
                y += wBorder.getHeight();
            }
        }
        
    }
    
    /** Start size-dependent preparation as soon as layout has assigned the strip bounds. */
    @Override
    public void doLayout() {
        super.doLayout();
        if (colony == null || outsideColonyScroll == null) return;
        boolean hasDefence = false;
        for (Building building : colony.getBuildings()) {
            if (building.getType().isDefenceType()) {
                outsideColonyImage(building.getType());
                hasDefence = true;
            }
        }
        if (!hasDefence) outsideColonyImage(null);
    }

    private PreparedImageIcon outsideColonyImage(BuildingType buildingType) {
        final Dimension outsideColonySize = outsideColonyScroll.getSize();
        if (outsideColonySize.width <= 0 || outsideColonySize.height <= 0) return null;
        PreparedImageIcon outsideColonyImage = cachedDefensiveBuildingImage.get(buildingType);
        if (outsideColonyImage == null
                || outsideColonyImage.getIconWidth() != outsideColonySize.width
                || outsideColonyImage.getIconHeight() != outsideColonySize.height) {
            final String nation = getColony().getOwner().getNationResourceKey();
            outsideColonyImage = new PreparedImageIcon(() -> getImageLibrary().requestOutsideColonyBackground(
                buildingType, nation, outsideColonySize), this);
            cachedDefensiveBuildingImage.put(buildingType, outsideColonyImage);
        } 
        return outsideColonyImage;
    }

    private void paintOutsideColonyBackground(Graphics2D g2d, BuildingType buildingType) {
        final PreparedImageIcon outsideColonyImage = outsideColonyImage(buildingType);
        if (outsideColonyImage == null) return;
        final int x = outsideColonyScroll.getX();
        final int y = outsideColonyScroll.getY();
        outsideColonyImage.paintIcon(this, g2d, x, y);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public Border getFrameBorder() {
        if (fullscreen) {
            return BorderFactory.createEmptyBorder();
        }
        
        final FreeColImageBorder normalBorder = FreeColImageBorder.outerColonyPanelBorder;
        final FreeColBorder titleBorder = new FreeColBorder() {
            @Override
            public List<Rectangle> getOpenSpace(Component c) {
                return normalBorder.getOpenSpace(c);
            }
            
            @Override
            public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
                if (colonyTitleImage == null) {
                    colonyTitleImage = getImageLibrary().createColonyTitleImage(((Graphics2D) g), colony.getName(), getColony().getOwner(), true);
                }
                final int borderOverlapY = getImageLibrary().scaleInt(6);
                final int imageY = normalBorder.getTopLeftCornerInsetY() - colonyTitleImage.getHeight() + borderOverlapY;
                final int paddingX = getImageLibrary().scaleInt(23);
                g.drawImage(colonyTitleImage, paddingX, imageY, null);
                normalBorder.paintBorder(c, g, x, y, width, height);
            }

            @Override
            public Insets getBorderInsets(Component c) {
                return normalBorder.getBorderInsets(c);
            }

            @Override
            public boolean isBorderOpaque() {
                return normalBorder.isBorderOpaque();
            }
            
        };
        return titleBorder;
    }
    
    public boolean isFullscreen() {
        return fullscreen;
    }

    
    /**
     * Set the current colony.
     *
     * @param colony The new colony value.
     */
    private synchronized void setColony(Colony colony) {
        this.colony = colony;
    }
    
    private Dimension getTilesPanelGuiScaledDimension() {
        final int tilesPanelWidth = 3 * getImageLibrary().getTileSize().width;
        final int tilesPanelHeight = 3 * getImageLibrary().getTileSize().height;
        final Dimension size = getImageLibrary().getTileSize();
        final int extraHeight = tilesPanelTopOffset(size);
        
        return new Dimension(tilesPanelWidth, tilesPanelHeight + extraHeight);
    }

    /**
     * Initialize the entire panel.
     */
    private void initialize() {
        cleanup();

        addPropertyChangeListeners();
        addMouseListeners();
        setTransferHandlers(isEditable());

        // Enable/disable widgets
        unloadButton.addActionListener(unloadCmd);
        fillButton.addActionListener(fillCmd);
        warehouseButton.addActionListener(warehouseCmd);
        buildQueueButton.addActionListener(buildQueueCmd);
        colonyUnitsButton.addActionListener(colonyUnitsCmd);
        if (setGoodsButton != null) {
            setGoodsButton.addActionListener(setGoodsCmd);
        }
        if (addBuildingButton != null) {
            addBuildingButton.addActionListener(addBuildingCmd);
        }
        if (traceWorkButton != null) {
            traceWorkButton.addActionListener(occupationCmd);
        }

        unloadButton.setEnabled(isEditable());
        fillButton.setEnabled(isEditable());
        warehouseButton.setEnabled(isEditable());
        buildQueueButton.setEnabled(isEditable());
        colonyUnitsButton.setEnabled(isEditable());
        if (setGoodsButton != null) {
            setGoodsButton.setEnabled(isEditable());
        }
        if (addBuildingButton != null) {
            addBuildingButton.setEnabled(isEditable());
        }
        if (traceWorkButton != null) {
            traceWorkButton.setEnabled(isEditable());
        }

        final GUI gui = getGUI();
        this.nameBox.setEnabled(isEditable());
        this.nameBox.addActionListener((ActionEvent ae) -> {
                final Colony newColony = (Colony)nameBox.getSelectedItem();
                closeColonyPanel();
                gui.showColonyPanel(newColony, null);
            });
        updateNetProductionPanel();

        buildingsPanel.initialize();
        cargoPanel.initialize();
        constructionPanel.initialize();
        inPortPanel.initialize();
        outsideColonyPanel.initialize();
        populationPanel.update();
        tilesPanel.initialize();
        warehousePanel.initialize();

        final Dimension tilesScrollDimension = getTilesPanelGuiScaledDimension();
        add(buildingsBackdrop, "span 1 4, grow");
        
        // TODO: Display the name:
        //add(this.nameBox, "grow, span");
        
        upperRightPanel = new JPanel(new MigLayout("wrap 1, ins 7 7 7 7, gap 0 0", "[center]")) {
            {
                /*
                 * XXX: This hack has been used before for creating the tooltip,
                 *      but there have to be another better solution.
                 */
                setToolTipText(" ");
            }
            
            @Override
            public JToolTip createToolTip() {
                JToolTip toolTip = new RebelToolTip(getFreeColClient(), getColony());
                return toolTip;
            }
        };
        upperRightPanel.setOpaque(false);
        tilesPanel.setPreferredSize(tilesScrollDimension);
        tilesPanel.setMinimumSize(tilesScrollDimension);
        upperRightPanel.add(createWorkTilesPanel(), "growx, top");
        upperRightPanel.add(netProductionPanel, "grow, wmax 384, height 68!");
        upperRightPanel.add(constructionPanel, "grow, top, wmax 367, height 90");
        if (fullscreen) {
            final JLabel name = new JLabel(colony.getName());
            name.setFont(FontLibrary.getScaledFont("header-plain-large", name.getText()));
            final ImageLibrary lib = getImageLibrary();
            final FreeColScrollLabel title = new FreeColScrollLabel(name, "regular",
                lib.scaleInt(52), lib.scaleInt(120));
            title.setName("colonyFullscreenTitle");
            upperRightPanel.add(title, "center, gaptop 6, wmax " + tilesScrollDimension.width + "px");
        }
        add(upperRightPanel, "span 1 3, growy, gapbefore 53");

        add(inPortScroll, "span, grow, height 96!, gaptop push");
        add(outsideColonyScroll, "grow, height 96!");
        add(cargoScroll, "grow, height 100!");
        add(warehouseScroll, "span, split, height 64!, growx");
        
        add(wrapWithBorder(warehouseButton), "height 48!, gap 0 0 0 0");
        
        if (setGoodsButton != null) {
            add(wrapWithBorder(setGoodsButton), "height 48!, gap 0 0 0 0");
        }
        if (addBuildingButton != null) {
            add(wrapWithBorder(addBuildingButton), "height 48!, gap 0 0 0 0");
        }
        if (traceWorkButton != null) {
            add(wrapWithBorder(traceWorkButton), "height 48!, gap 0 0 0 0");
        }

        /*
         * Don't think we need these, but they can be added to the
         * in-port panel if we do. For now, adding them with zero
         * size in order to keep the accelerator keys (and we should
         * keep those):
         */
        add(unloadButton, "wmax 0, height 0, gap 0 0 0 0");
        add(fillButton, "wmax 0, height 0, gap 0 0 0 0");
        
        add(okButton, "gapbefore push, height 48!"); // tag ok
        
        update();
    }
    
    private JPanel createWorkTilesPanel() {
        final ImageLibrary lib = getImageLibrary();
        final int padding = lib.scaleInt(8);
        JPanel panel = new JPanel(new BorderLayout(0, padding)) {
            @Override
            protected void paintComponent(Graphics g) {
                ImageUtils.drawTiledImage(ImageLibrary.getUnscaledImage("image.background.WoodDark"),
                    g, this, null);
                Color shade = ImageLibrary.getColor("color.palette.BrownDarkest");
                g.setColor(new Color(shade.getRed(), shade.getGreen(), shade.getBlue(), 190));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        panel.setName("colonyWorkTilesPanel");
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createCompoundBorder(FreeColImageBorder.woodenPanelBorder,
            BorderFactory.createEmptyBorder(padding, padding, padding, padding)));
        panel.add(populationPanel, BorderLayout.NORTH);
        panel.add(tilesPanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel wrapWithBorder(JComponent c) {
        final JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(FreeColImageBorder.woodenPanelBorder);
        panel.add(c);
        return panel;
    }

    /**
     * Clean up this colony panel.
     */
    private void cleanup() {
        unloadButton.removeActionListener(unloadCmd);
        fillButton.removeActionListener(fillCmd);
        warehouseButton.removeActionListener(warehouseCmd);
        buildQueueButton.removeActionListener(buildQueueCmd);
        colonyUnitsButton.removeActionListener(colonyUnitsCmd);
        if (setGoodsButton != null) {
            setGoodsButton.removeActionListener(setGoodsCmd);
        }
        if (addBuildingButton != null) {
            addBuildingButton.removeActionListener(addBuildingCmd);
        }
        if (traceWorkButton != null) {
            traceWorkButton.removeActionListener(occupationCmd);
        }

        removePropertyChangeListeners();
        if (getSelectedUnit() != null) {
            getSelectedUnit().removePropertyChangeListener(this);
        }
        removeMouseListeners();
        for (MouseListener listener : getMouseListeners()) {
            removeMouseListener(listener);
        }
        setTransferHandlers(false);

        buildingsPanel.cleanup();
        cargoPanel.cleanup();
        constructionPanel.cleanup();
        inPortPanel.cleanup();
        outsideColonyPanel.cleanup();
        tilesPanel.cleanup();
        warehousePanel.cleanup();

        removeAll();
    }

    private void addMouseListeners() {
        if (isEditable()) {
            cargoPanel.addMouseListener(releaseListener);
            inPortPanel.addMouseListener(releaseListener);
            outsideColonyPanel.addMouseListener(releaseListener);
            warehousePanel.addMouseListener(releaseListener);
        }
    }

    private void removeMouseListeners() {
        cargoPanel.removeMouseListener(releaseListener);
        inPortPanel.removeMouseListener(releaseListener);
        outsideColonyPanel.removeMouseListener(releaseListener);
        warehousePanel.removeMouseListener(releaseListener);
    }

    private void setTransferHandlers(boolean enable) {
        DefaultTransferHandler dth = (enable) ? defaultTransferHandler : null;
        cargoPanel.setTransferHandler(dth);
        inPortPanel.setTransferHandler(dth);
        outsideColonyPanel.setTransferHandler(dth);
        warehousePanel.setTransferHandler(dth);
    }

    /**
     * Add property change listeners needed by this ColonyPanel.
     */
    private void addPropertyChangeListeners() {
        final Colony colony = getColony();
        if (colony != null) {
            colony.addPropertyChangeListener(this);
            colony.getGoodsContainer().addPropertyChangeListener(this);
            colony.getTile().addPropertyChangeListener(this);
        }
    }

    /**
     * Remove the property change listeners of ColonyPanel.
     */
    private void removePropertyChangeListeners() {
        final Colony colony = getColony();
        if (colony != null) {
            colony.removePropertyChangeListener(this);
            colony.getGoodsContainer().removePropertyChangeListener(this);
            colony.getTile().removePropertyChangeListener(this);
        }
    }

    /**
     * Update all the production-related panels.
     *
     * This has to be very broad as a change at one work location can
     * have a secondary effect on another, and especially if the
     * population hits a bonus boundary.  A simple example is that
     * adding extra lumber production may improve the production of the
     * lumber mill.  These changes can then flow on to production and
     * construction displays.
     */
    private void updateProduction() {
        final Colony colony = getColony();
        if (colony == null) return;

        // Check for non-producing locations that can now produce.
        for (WorkLocation wl : colony.getCurrentWorkLocationsList()) {
            boolean change = false, check = wl.getProductionType() == null;
            for (Unit unit : transform(wl.getUnits(), u ->
                    (check || !wl.produces(u.getWorkType())))) {
                GoodsType workType = wl.getWorkFor(unit);
                if (workType != null && workType != unit.getWorkType()) {
                    change |= igc().changeWorkType(unit, workType);
                }
            }
            if (change) wl.updateProductionType();
        }

        updateBuildingsPanel();
        updateTilesPanel();
        updateNetProductionPanel();
        updateConstructionPanel();
        populationPanel.update();
    }

    /**
     * Update the entire colony panel.
     */
    public void update() {
        buildingsPanel.update();
        constructionPanel.update();
        inPortPanel.update();
        updateNetProductionPanel();
        outsideColonyPanel.update();
        populationPanel.update();
        tilesPanel.update();
        warehousePanel.update();
    }

    @Override public void nationalIdentityChanged() { update(); super.nationalIdentityChanged(); }

    /**
     * Enables the unload and fill buttons if the currently selected unit is a
     * carrier with some cargo.
     */
    private void updateCarrierButtons() {
        final Colony colony = getColony();
        unloadButton.setEnabled(false);
        fillButton.setEnabled(false);
        if (selectedUnitLabel != null && isEditable()) {
            Unit unit = selectedUnitLabel.getUnit();
            if (unit != null && unit.isCarrier() && unit.hasCargo()) {
                unloadButton.setEnabled(true);
                for (Goods goods : unit.getCompactGoodsList()) {
                    if (colony.getGoodsCount(goods.getType()) > 0) {
                        fillButton.setEnabled(true);
                        break;
                    }
                }
            }
        }
    }

    /**
     * Generates a menu containing the units currently accessible
     * from the Colony Panel allowing keyboard access to said units.
     */
    private void generateColonyUnitsMenu() {
        final FreeColClient freeColClient = getFreeColClient();
        ImageLibrary lib = getImageLibrary();
        final Colony colony = getColony();
        JPopupMenu colonyUnitsMenu
            = new JPopupMenu(Messages.message("colonyPanel.colonyUnits"));
        ImageIcon unitIcon = null;
        final QuickActionMenu unitMenu
            = new QuickActionMenu(freeColClient, this);
        Tile colonyTile = colony.getTile();
        int unitNumber = 0;
        JMenuItem subMenu = null;

        for (final Unit unit : colony.getUnitList()) {
            WorkLocation wl = unit.getWorkLocation();
            GoodsType goodsType = unit.getWorkType();
            Unit student = unit.getStudent();

            unitIcon = new ImageIcon(lib.getSmallerUnitImage(unit));
            StringBuilder sb = new StringBuilder(64);
            String prodLabel = Messages.message("colonyPanel.producing");
            if (student != null) {
                sb.append(unit.getDescription())
                    .append(' ').append(prodLabel).append(' ')
                    .append(Messages.getName(unit.getType()
                            .getSkillTaught()))
                    .append(' ')
                    .append(unit.getTurnsOfTraining())
                    .append('/')
                    .append(unit.getNeededTurnsOfTraining());
            } else if (wl != null && goodsType != null) {
                int producing = wl.getProductionOf(unit, goodsType);
                sb.append(unit.getDescription())
                    .append(' ').append(prodLabel).append(' ')
                    .append(producing)
                    .append(' ')
                    .append(Messages.message(StringTemplate.template(goodsType)
                            .addAmount("%amount%", producing)));
            } else {
                sb.append(unit.getDescription())
                    .append(' ').append(prodLabel).append(' ')
                    .append(Messages.message("nothing"));
            }
            String menuTitle = sb.toString();
            subMenu = new JMenuItem(menuTitle, unitIcon);
            subMenu.addActionListener((ActionEvent ae) -> {
                    unitMenu.addMenuItems(new UnitLabel(freeColClient, unit));
                    getGUI().showPopupMenu(unitMenu, 0, 0);
                });
            unitNumber++;
            colonyUnitsMenu.add(subMenu);
        }
        colonyUnitsMenu.addSeparator();
        for (final Unit unit : colonyTile.getUnitList()) {
            if (unit.isCarrier()) {
                unitIcon = new ImageIcon(lib.getSmallerUnitImage(unit));
                String menuTitle = unit.getDescription()
                    + " " + Messages.message("colonyPanel.inPort");
                subMenu = new JMenuItem(menuTitle, unitIcon);
                subMenu.addActionListener((ActionEvent ae) -> {
                        unitMenu.addMenuItems(new UnitLabel(freeColClient, unit));
                        getGUI().showPopupMenu(unitMenu, 0, 0);
                    });
                unitNumber++;
                colonyUnitsMenu.add(subMenu);
                for (final Unit innerUnit : unit.getUnitList()) {
                    unitIcon = new ImageIcon(lib.getSmallerUnitImage(innerUnit));
                    menuTitle = innerUnit.getDescription()
                        + " " + Messages.message("cargoOnCarrier")
                        + " " + unit.getDescription();
                    subMenu = new JMenuItem(menuTitle, unitIcon);
                    subMenu.addActionListener((ActionEvent ae) -> {
                            unitMenu.addMenuItems(new UnitLabel(freeColClient, innerUnit));
                            getGUI().showPopupMenu(unitMenu, 0, 0);
                        });
                    unitNumber++;
                    colonyUnitsMenu.add(subMenu);
                }
            } else if (!unit.isOnCarrier()) {
                unitIcon = new ImageIcon(lib.getSmallerUnitImage(unit));
                String menuTitle = unit.getDescription()
                    + " " + Messages.message("colonyPanel.outsideColony");
                subMenu = new JMenuItem(menuTitle, unitIcon);
                subMenu.addActionListener((ActionEvent ae) -> {
                        unitMenu.addMenuItems(new UnitLabel(freeColClient, unit));
                        getGUI().showPopupMenu(unitMenu, 0, 0);
                    });
                unitNumber++;
                colonyUnitsMenu.add(subMenu);
            }
        }
        colonyUnitsMenu.addSeparator();
        int elements = colonyUnitsMenu.getSubElements().length;
        if (elements > 0) {
            int lastIndex = colonyUnitsMenu.getComponentCount() - 1;
            if (colonyUnitsMenu.getComponent(lastIndex) instanceof JPopupMenu.Separator) {
                colonyUnitsMenu.remove(lastIndex);
            }
        }
        getGUI().showPopupMenu(colonyUnitsMenu, 0, 0);
    }

    /**
     * Try to assign a unit to work in a colony work location.
     *
     * @param unit The {@code Unit} that is to work.
     * @param wl The {@code WorkLocation} to work in.
     * @return True if the unit is now in the work location.
     */
    private boolean tryWork(Unit unit, WorkLocation wl) {
        // Choose the best work type.
        GoodsType workType = wl.getWorkFor(unit);

        // Set the unit to work.  Note this might upgrade the unit,
        // and possibly even change its work type as the server has
        // the right to maintain consistency.
        igc().work(unit, wl);

        // Did it work?
        if (unit.getLocation() != wl) return false;

        // Now recheck, and see if we want to change to the expected
        // work type.
        if (workType != null && workType != unit.getWorkType()) {
            igc().changeWorkType(unit, workType);
        }
        return true;
    }


    // Public base accessors and mutators

    /**
     * Gets the {@code Colony} in use.
     *
     * Try to use this at the top of all the routines that need the colony,
     * to get a stable value.  There have been nasty races when the colony
     * changes out from underneath us, and more may be lurking.
     *
     * @return The {@code Colony}.
     */
    public final synchronized Colony getColony() {
        return colony;
    }

    /**
     * Gets the {@code TilesPanel}-object in use.
     *
     * @return The {@code TilesPanel}.
     */
    public final TilesPanel getTilesPanel() {
        return tilesPanel;
    }

    /**
     * Gets the {@code WarehousePanel}-object in use.
     *
     * @return The {@code WarehousePanel}.
     */
    public final WarehousePanel getWarehousePanel() {
        return warehousePanel;
    }


    // Override PortPanel

    /**
     * {@inheritDoc}
     */
    @Override
    public void setSelectedUnitLabel(UnitLabel unitLabel) {
        if (selectedUnitLabel != unitLabel) {
            inPortPanel.removePropertyChangeListeners();
            if (selectedUnitLabel != null) {
                selectedUnitLabel.setSelected(false);
                selectedUnitLabel.getUnit().removePropertyChangeListener(this);
            }
            super.setSelectedUnitLabel(unitLabel);
            if (unitLabel == null) {
                cargoPanel.setCarrier(null);
            } else {
                cargoPanel.setCarrier(unitLabel.getUnit());
                unitLabel.setSelected(true);
                unitLabel.getUnit().addPropertyChangeListener(this);
            }
            inPortPanel.addPropertyChangeListeners();
        }
        updateCarrierButtons();
        inPortPanel.revalidate();
        inPortPanel.repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean setSelectedUnit(Unit unit) {
        return ((unit.isCarrier()) ? inPortPanel.setSelectedUnit(unit)
            : super.setSelectedUnit(unit));
    }


    // Update routines

    private void updateBuildingsPanel() {
        // FIXME: find out why the cache needs to be explicitly invalidated
        colony.invalidateCache();
        buildingsPanel.update();
    }

    private void updateConstructionPanel() {
        constructionPanel.update();
    }

    private void updateInPortPanel() {
        inPortPanel.update();
    }

    private void updateNetProductionPanel() {
        final FreeColClient freeColClient = getFreeColClient();
        final Colony colony = getColony();
        final Specification spec = colony.getSpecification();
        // FIXME: find out why the cache needs to be explicitly invalidated
        colony.invalidateCache();

        netProductionPanel.removeAll();
        for (GoodsType goodsType : spec.getGoodsTypeList()) {
            int amount = colony.getAdjustedNetProductionOf(goodsType);
            if (amount != 0) {
                AbstractGoods ag = new AbstractGoods(goodsType, amount);
                netProductionPanel.add(new ProductionLabel(freeColClient, ag));
            }
        }
        netProductionPanel.revalidate();
        netProductionPanel.repaint();
    }

    private void updateOutsideColonyPanel() {
        outsideColonyPanel.update();
    }

    /** Residents are represented by their existing draggable UnitLabel, not copied model units. */
    private void updateResidentRow() {
        if (residentRow == null || colony == null) return;
        residentRow.removeAll();
        residentCount.setText(Messages.message(StringTemplate.template("colonyPanel.populationLabel")
            .addAmount("%number%", colony.getUnitCount())));
        residentRow.add(residentCount);
        List<Unit> residents = colony.getUnitList().stream()
            .sorted(Comparator.comparing(Unit::getId)).collect(Collectors.toList());
        if (!residents.contains(residentSelection)) residentSelection = null;
        for (Unit unit : residents) {
            UnitLabel label = new UnitLabel(getFreeColClient(), unit, true, true);
            label.setBorder(BorderFactory.createLineBorder(unit == residentSelection
                ? new Color(235, 211, 142) : new Color(0, 0, 0, 0), 2));
            if (isEditable()) {
                label.setTransferHandler(defaultTransferHandler);
                label.addMouseListener(pressListener);
            }
            label.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                        selectResident(unit);
                    }
                }
            });
            JPanel card = new JPanel(new BorderLayout());
            card.setOpaque(false);
            card.add(label, BorderLayout.CENTER);
            GoodsType work = unit.getWorkType();
            if (work != null) {
                if (unit.getLocation() instanceof WorkLocation) {
                    int amount = ((WorkLocation) unit.getLocation()).getUnitProduction(unit, work);
                    label.setToolTipText(label.getToolTipText() + " - " + Messages.getName(work) + ": " + amount);
                }
                JLabel badge = new JLabel(new ImageIcon(getImageLibrary().getSmallGoodsTypeImage(work)));
                badge.setPreferredSize(new Dimension(24, 16));
                badge.setToolTipText(Messages.getName(work));
                card.add(badge, BorderLayout.SOUTH);
            }
            residentRow.add(card);
        }
        residentRow.revalidate();
        residentRow.repaint();
    }

    private void selectResident(Unit unit) {
        residentSelection = unit;
        highlightResident(buildingsPanel, unit);
        highlightResident(tilesPanel, unit);
        updateResidentRow();
        buildingsPanel.repaint();
        tilesPanel.repaint();
    }

    private void highlightResident(Container root, Unit unit) {
        for (Component component : root.getComponents()) {
            if (component instanceof UnitLabel) {
                UnitLabel label = (UnitLabel) component;
                label.setSelected(label.getUnit() == unit);
                if (label.getUnit() == unit) label.scrollRectToVisible(new Rectangle(label.getSize()));
                label.repaint();
            }
            if (component instanceof Container) highlightResident((Container) component, unit);
        }
    }

    private void updatePopulationPanel() {
        populationPanel.update();
        updateResidentRow();
    }

    private void updateTilesPanel() {
        tilesPanel.update();
    }

    private void updateWarehousePanel() {
        warehousePanel.update();
    }


    /**
     * Close this {@code ColonyPanel}.
     */
    public void closeColonyPanel() {
        final Colony colony = getColony();
        final Player player = getMyPlayer();
        boolean abandon = false;
        BuildableType buildable;
        if (player.owns(colony)) {
            if (colony.getUnitCount() == 0) {
                final String key = (player.isRebel()
                    && player.getNumberOfPorts() == 1
                    && colony.isConnectedPort())
                    ? "abandonColony.lastPort.text"
                    : "abandonColony.text";
                if (!getGUI().confirm(null, StringTemplate.key(key), colony,
                        "abandonColony.yes", "abandonColony.no")) return;
                abandon = true;
            } else if ((buildable = colony.getCurrentlyBuilding()) != null) {
                int required = buildable.getRequiredPopulation();
                if (required > colony.getUnitCount()
                    && !getGUI().confirm(null, StringTemplate
                        .template("colonyPanel.reducePopulation")
                            .addName("%colony%", colony.getName())
                            .addAmount("%number%", required)
                            .addNamed("%buildable%", buildable),
                        colony, "ok", "cancel")) return;
            }
        }

        cleanup();
        getGUI().removeComponent(this);
        // Abandon colony and active unit handling is in IGC
        igc().closeColony(colony, abandon);
    }


    // Interface PortPanel

    /**
     * Gets the list of units on the colony tile.
     * Note, does not include the units *inside* the colony.
     *
     * @return A sorted list of units on the colony tile.
     */
    @Override
    public List<Unit> getUnitList() {
        // Ships of an ally under repair here are not ours to handle.
        return sort(colony.getTile().getUnits()
            .filter(u -> u.getOwner() == colony.getOwner()));
    }


    // Interface ActionListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        if (OK.equals(ae.getActionCommand())) {
            closeColonyPanel();
        } else {
            super.actionPerformed(ae);
        }
    }


    // Interface PropertyChangeListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void propertyChange(PropertyChangeEvent event) {
        final Colony colony = getColony();
        if (!isShowing() || colony == null) return;
        String property = event.getPropertyName();
        logger.finest(colony.getName() + " change " + property
                      + ": " + event.getOldValue()
                      + " -> " + event.getNewValue());

        if (property == null) {
            logger.warning("Null property change");
        } else if (Unit.CARGO_CHANGE.equals(property)) {
            cargoPanel.update();
            updateInPortPanel();
        } else if (ColonyChangeEvent.POPULATION_CHANGE.toString().equals(property)) {
            updatePopulationPanel();
            updateNetProductionPanel(); // food production changes
        } else if (ColonyChangeEvent.BONUS_CHANGE.toString().equals(property)) {
            if (colony.getUnitCount() > 0) { // Ignore messages when abandoning
                ModelMessage msg = colony.checkForGovMgtChangeMessage();
                if (msg != null) {
                    getGUI().showInformationPanel(colony, msg);
                }
            }
            updatePopulationPanel();
        } else if (ColonyChangeEvent.BUILD_QUEUE_CHANGE.toString().equals(property)) {
            updateProduction();
        } else if (ColonyChangeEvent.UNIT_TYPE_CHANGE.toString().equals(property)) {
            FreeColGameObject object = (FreeColGameObject)event.getSource();
            UnitType oldType = (UnitType) event.getOldValue();
            UnitType newType = (UnitType) event.getNewValue();
            getGUI().showInformationPanel(object, StringTemplate
                .template("colonyPanel.unitChange")
                .addName("%colony%", colony.getName())
                .addNamed("%oldType%", oldType)
                .addNamed("%newType%", newType));
            updateTilesPanel();
            updateBuildingsPanel();
            updateProduction();
        } else if (property.startsWith("model.goods.")) {
            // Changes to warehouse goods count may affect building production
            // which requires a view update.
            updateWarehousePanel();
            updateProduction();
        } else if (Tile.UNIT_CHANGE.equals(property)) {
            updateOutsideColonyPanel();
            updateInPortPanel();
            updatePopulationPanel();
            updateWarehousePanel();// Role change changes equipment goods
        } else if (Unit.MOVE_CHANGE.equals(property)) {
            updateOutsideColonyPanel();
        } else {
            // ColonyTiles and Buildings now have their own
            // propertyChangeListeners so {ColonyTile,Building}.UNIT_CHANGE
            // events should not arrive here.
            logger.warning("Unknown property change event: "
                           + event.getPropertyName());
        }
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        if (colony == null) return; // Been here already
        colony.setOccupationTrace(false);
        colony = null; // Now Canvas.getColonyPanel will no longer find this
        cachedDefensiveBuildingImage.clear();
        cachedDocksBuilding = null;
        cachedDocksType = null;
        cachedDocksImage = null;

        super.removeNotify();

        // Alas, ColonyPanel is often leaky.
        unloadButton = null;
        fillButton = null;
        warehouseButton = null;
        buildQueueButton = null;
        colonyUnitsButton = null;
        setGoodsButton = null;
        addBuildingButton = null;
        traceWorkButton = null;
        netProductionPanel = null;
        buildingsPanel = null;
        buildingsScroll = null;
        cargoScroll = null;
        constructionPanel = null;
        inPortScroll = null;
        outsideColonyPanel = null;
        outsideColonyScroll = null;
        populationPanel = null;
        tilesPanel = null;
        warehousePanel = null;
        warehouseScroll = null;

        releaseListener = null;

        // Inherited from PortPanel
        //cargoPanel = null;
        //inPortPanel = null;
        //defaultTransferHandler = null;
        //pressListener = null;
        //selectedUnitLabel = null;
    }


    // Subpanel classes

    /**
     * This panel shows the content of a carrier in the colony
     */
    public final class ColonyCargoPanel extends CargoPanel {

        /**
         * Create this colony cargo panel.
         *
         * @param freeColClient The {@code FreeColClient} for the game.
         */
        public ColonyCargoPanel(FreeColClient freeColClient) {
            super(freeColClient, false, true);
        }


        /**
         * {@inheritDoc}
         */
        @Override
        public void update() {
            super.update();
            // May have un/loaded cargo, "Unload" could have changed validity
            updateCarrierButtons();
            updatePopulationPanel();
        }
    }

    /** The four colony statistics above the work tiles. */
    public final class PopulationPanel extends JPanel {

        private final JLabel population = new JLabel();
        private final JLabel growth = new JLabel();
        private final JLabel rebels = new JLabel();
        private final JLabel loyalists = new JLabel();

        public PopulationPanel() {
            super(new GridLayout(1, 4));
            final ImageLibrary lib = getImageLibrary();
            setName("colonyWorkStats");
            setUI(new javax.swing.plaf.basic.BasicPanelUI());
            setBackground(ImageLibrary.getColor("color.palette.BrownDarker"));
            final Color divider = ImageLibrary.getColor("color.palette.Brown");
            setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, divider));
            addStat(population, "population", null, lib);
            addStat(growth, "growth", divider, lib);
            addStat(rebels, "rebels", divider, lib);
            addStat(loyalists, "loyalists", divider, lib);
        }

        private void addStat(JLabel label, String id, Color divider, ImageLibrary lib) {
            label.setName("colonyWorkStat." + id);
            final String tooltip = Messages.message("colonyPanel.workStats." + id);
            label.setToolTipText(tooltip);
            label.getAccessibleContext().setAccessibleName(tooltip);
            BufferedImage icon = lib.getScaledImage("image.icon.colony.workStats." + id);
            if (icon != null) label.setIcon(new ImageIcon(icon));
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setHorizontalTextPosition(JLabel.CENTER);
            label.setVerticalTextPosition(JLabel.BOTTOM);
            label.setIconTextGap(lib.scaleInt(2));
            label.setFont(lib.getScaledFont("normal-bold-big", null));
            label.setForeground(ImageLibrary.getColor("color.parchment.paper"));
            final int gap = lib.scaleInt(5);
            label.setBorder(BorderFactory.createCompoundBorder(
                divider == null ? null : BorderFactory.createMatteBorder(0, 1, 0, 0, divider),
                BorderFactory.createEmptyBorder(gap, 0, gap, 0)));
            add(label);
        }

        public void update() {
            final Colony colony = getColony();
            if (colony == null) return;
            final int change = colony.getPreferredSizeChange();
            final int support = colony.getSonsOfLiberty();
            population.setText(Integer.toString(colony.getUnitCount()));
            growth.setText(change > 9 ? ">9" : (change >= 0 ? "+" : "") + change);
            rebels.setText(support + "%");
            loyalists.setText((100 - support) + "%");
        }
    }

    /**
     * A panel that holds UnitLabels that represent Units that are standing in
     * front of a colony.
     */
    public final class OutsideColonyPanel extends UnitPanel implements DropTarget {

        /**
         * Create this OutsideColonyPanel.
         */
        public OutsideColonyPanel() {
            super("OutsideColonyPanelUI",
                  new MigLayout("ins 0, gapy 0, align center bottom", "", "[bottom]"),
                  ColonyPanel.this,
                  null, ColonyPanel.this.isEditable());

            /*
             * TODO: Decide if we need to have a title for "Outside the colony". If so,
             *       make it nicer than this one.
             */
            //setBorder(Utility.localizedBorder("colonyPanel.outsideColony"));
            setOpaque(false);
        }


        /**
         * {@inheritDoc}
         */
        @Override
        public void initialize() {
            super.initialize();

            final Colony colony = getColony();
            if (colony != null) {
                setName(colony.getName() + " - " + Messages.message("port"));
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void cleanup() {
            super.cleanup();

            removeAll();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void addPropertyChangeListeners() {
            final Colony colony = getColony();
            if (colony != null) {
                colony.getTile().addPropertyChangeListener(Tile.UNIT_CHANGE,
                                                           this);
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void removePropertyChangeListeners() {
            final Colony colony = getColony();
            if (colony != null) {
                colony.getTile().removePropertyChangeListener(Tile.UNIT_CHANGE,
                                                              this);
            }
        }

        // Inherit UnitPanel.update


        // Interface DropTarget

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Goods goods) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(GoodsType goodsType) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Unit unit) {
            return !unit.isCarrier();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void selectLabel() {
            // do nothing
        }
        
        /**
         * {@inheritDoc}
         */
        @Override
        public Component add(Component comp, boolean editState) {
            Container oldParent = comp.getParent();
            if (editState) {
                if (comp instanceof UnitLabel) {
                    UnitLabel unitLabel = (UnitLabel)comp;
                    Unit unit = unitLabel.getUnit();

                    if (!unit.isOnCarrier()) {
                        igc().putOutsideColony(unit);
                    }

                    if (unit.getColony() == null) {
                        closeColonyPanel();
                        return null;
                    } else if (!unit.isOnTile() && !unit.isOnCarrier()) {
                        return null;
                    }

                    oldParent.remove(comp);
                    initialize();
                    return comp;
                } else {
                    logger.warning("Invalid component: " + comp);
                    return null;
                }
            } else {
                ((UnitLabel)comp).setSmall(false);
                return add(comp);
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int suggested(GoodsType type) { return -1; } // N/A
    }

    /**
     * A panel that holds UnitLabels that represent naval Units that are
     * waiting in the port of the colony.
     */
    public final class ColonyInPortPanel extends InPortPanel {

        /**
         * Creates this ColonyInPortPanel.
         */
        public ColonyInPortPanel() {
            super(new MigLayout("ins 0, gapy 0, align center bottom", "", "[bottom]"), ColonyPanel.this,
                  null, ColonyPanel.this.isEditable());

            /*
             * TODO: Decide if we need to have a title for "In port". If so,
             *       make it nicer than this one.
             */
            //setTitleInsidePanel(Messages.message("colonyPanel.inPort"));
            setOpaque(false);
        }


        /**
         * {@inheritDoc}
         */
        @Override
        public void initialize() {
            super.initialize();

            final Colony colony = getColony();
            if (colony != null) {
                setName(colony.getName() + " - " + Messages.message("port"));
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void addPropertyChangeListeners() {
            Unit selected = getSelectedUnit();
            if (selected != null) {
                selected.addPropertyChangeListener(Unit.CARGO_CHANGE, this);
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void removePropertyChangeListeners() {
            Unit selected = getSelectedUnit();
            if (selected != null) {
                selected.removePropertyChangeListener(Unit.CARGO_CHANGE, this);
            }
        }


        // extend UnitPanel

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Unit unit) {
            return unit.isCarrier();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void selectLabel() {
            removePropertyChangeListeners();
            super.selectLabel();
            addPropertyChangeListeners();
        
        }
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            
            final Graphics2D g2d = (Graphics2D) g;
            
            if (selectedUnitLabel != null) {
                final Color oldColor = g.getColor();
                final Stroke oldStroke = g2d.getStroke();
                g2d.setColor(ImageLibrary.getColor("color.carrier.selected"));
                final Rectangle bounds = selectedUnitLabel.getBounds();
                final int scaledLine = getImageLibrary().scaleInt(2);
                g2d.setStroke(new BasicStroke(scaledLine));
                
                g2d.drawRect(bounds.x - scaledLine, bounds.y - scaledLine, bounds.width + scaledLine * 2, bounds.height + scaledLine * 2);
                g2d.setColor(oldColor);
                g2d.setStroke(oldStroke);
            }
        }
    }

    /**
     * A panel that holds goods that represent cargo that is inside
     * the Colony.
     */
    public final class WarehousePanel extends MigPanel
        implements DropTarget, PropertyChangeListener {

        /**
         * Creates a WarehousePanel.
         */
        public WarehousePanel() {
            super("WarehousePanelUI",
                  new MigLayout("insets 0, gap 0", "", "[fill]"));
        }


        /**
         * Initialize this WarehousePanel.
         */
        public void initialize() {
            cleanup();
            addPropertyChangeListeners();
            update();
        }

        /**
         * Clean up this WarehousePanel.
         */
        public void cleanup() {
            removePropertyChangeListeners();
            removeAll();
        }

        /**
         * Add the property change listeners to this panel.
         */
        private void addPropertyChangeListeners() {
            final Colony colony = getColony();
            if (colony != null) {
                colony.getGoodsContainer().addPropertyChangeListener(this);
            }
        }

        /**
         * Remove the property change listeners from this panel.
         */
        private void removePropertyChangeListeners() {
            final Colony colony = getColony();
            if (colony != null) {
                colony.getGoodsContainer().removePropertyChangeListener(this);
            }
        }

        /**
         * Update this WarehousePanel.
         */
        public void update() {
            final Colony colony = getColony();
            if (colony == null) return;
            removeAll();

            final Game game = colony.getGame();
            final Specification spec = colony.getSpecification();
            for (GoodsType goodsType : spec.getStorableGoodsTypeList()) {
                int count = colony.getGoodsCount(goodsType);
                GoodsLabel label = new GoodsLabel(getFreeColClient(), new Goods(game, colony, goodsType, count), true);
                label.setHorizontalTextPosition(JLabel.CENTER);
                label.setVerticalTextPosition(JLabel.BOTTOM);
                label.setHorizontalAlignment(JLabel.CENTER);
                label.setIconTextGap(1);
                label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(103, 78, 44)),
                    BorderFactory.createEmptyBorder(2, 4, 2, 4)));
                if (count == 0) label.setIcon(label.getDisabledIcon());
                label.setToolTipText(label.getToolTipText() + " (" + count + "/"
                    + (goodsType.limitIgnored() ? "-" : colony.getWarehouseCapacity()) + ")");
                if (ColonyPanel.this.isEditable() && count > 0) {
                    label.setTransferHandler(defaultTransferHandler);
                    label.addMouseListener(pressListener);
                }
                int slot = getImageLibrary().scaleInt(52);
                add(label, "width " + slot + "!, growy");
            }
            ColonyPanel.this.updateProduction();
            revalidate();
            repaint();
        }


        // Interface DropTarget

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Goods goods) {
            return true;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(GoodsType goodsType) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Unit unit) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Component add(Component comp, boolean editState) {
            if (editState) {
                if (!(comp instanceof GoodsLabel)) {
                    logger.warning("Invalid component: " + comp);
                    return null;
                }
                comp.getParent().remove(comp);
                return comp;
            }

            return add(comp);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int suggested(GoodsType type) {
            Colony colony = getColony();
            return colony.getWarehouseCapacity() - colony.getGoodsCount(type);
        }


        // Interface PropertyChangeListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void propertyChange(PropertyChangeEvent event) {
            final Colony colony = getColony();
            if (colony != null && event != null) {
                logger.finest(colony.getName() + "-warehouse change "
                    + event.getPropertyName()
                    + ": " + event.getOldValue()
                    + " -> " + event.getNewValue());
            }
            update();
        }


        // Override Component

        /**
         * {@inheritDoc}
         */
        @Override
        public void removeNotify() {
            super.removeNotify();

            removeAll();
            setLayout(null);
        }
        
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            final BufferedImage colonyWarehouseBackground = getImageLibrary().getColonyWarehouseBackground();
            ImageUtils.drawTiledImage(colonyWarehouseBackground, g, this, getInsets());
        }
    }


    /**
     * This panel is a list of the colony's buildings.
     */
    public final class BuildingsPanel extends MigPanel implements javax.swing.Scrollable {

        public Dimension getPreferredScrollableViewportSize() { return new Dimension(1, 1); }
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 1; }
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return 1; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return true; }

        /** Always pop up the build queue when clicking on a building. */
        private final MouseAdapter buildQueueListener
            = new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        getGUI().showBuildQueuePanel(getColony());
                    }
                };

        /**
         * Creates this BuildingsPanel.
         */
        public BuildingsPanel() {
            super("BuildingsPanelUI", new BuildingsLayoutManager());
        }


        /**
         * Initializes the game data in this buildings panel.
         */
        public void initialize() {
            final Colony colony = getColony();
            if (colony == null) return;
            cleanup();
            
            // The specification order is stable across colonies and upgrades.
            int buildingSlot = 0;
            for (BuildingType type : getSpecification().getBuildingTypeList()) {
                if (type.getUpgradesFrom() != null) continue;
                int slot = buildingSlot++;
                Building building = colony.getBuilding(type);
                if (building == null || building.getType().isDefenceType()
                        || building.hasAbility(Ability.PRODUCE_IN_WATER)) continue;
                ASingleBuildingPanel panel = new ASingleBuildingPanel(building);
                panel.putClientProperty("colony.buildingSlot", slot);
                panel.initialize();
                add(panel);
            }

            update();
        }

        /**
         * Clean up this buildings panel.
         */
        public void cleanup() {
            for (Component component : getComponents()) {
                if (component instanceof ASingleBuildingPanel) {
                    ((ASingleBuildingPanel)component).cleanup();
                }
            }
            
            removeAll();
        }

        /**
         * Update this buildings panel.
         */
        public void update() {
            List<Building> current = getColony().getBuildings().stream()
                .filter(b -> !b.getType().isDefenceType() && !b.hasAbility(Ability.PRODUCE_IN_WATER))
                .collect(Collectors.toList());
            boolean changed = current.size() != getComponentCount();
            for (Component component : getComponents()) {
                if (component instanceof ASingleBuildingPanel
                        && !current.contains(((ASingleBuildingPanel) component).getBuilding())) changed = true;
            }
            if (changed) { initialize(); return; }
            for (Component component : getComponents()) {
                if (component instanceof ASingleBuildingPanel) {
                    ((ASingleBuildingPanel)component).update();
                }
            }
            
            revalidate();
            repaint();
        }


        // Override Component

        /**
         * {@inheritDoc}
         */
        @Override
        public void removeNotify() {
            super.removeNotify();

            removeAll();
            setLayout(null);
        }


        /**
         * This panel is a single line (one building) in the
         * {@code BuildingsPanel}.
         */
        public final class ASingleBuildingPanel extends BuildingPanel
            implements DropTarget  {

            private final MouseAdapter shipMarketListener = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent event) {
                    if (SwingUtilities.isLeftMouseButton(event) && getBuilding().hasAbility(Ability.TRADE_SHIPS))
                        getGUI().showShipMarketPanel(getColony());
                }
            };

            @Override protected float getBuildingImageScale() { return 1.25f * getDisplayScale(); }
            @Override protected boolean useColonyInformation() { return true; }

            @Override protected void paintBorder(Graphics g) {
                super.paintBorder(g);
                if (residentSelection != null && residentSelection.getLocation() == getBuilding()) {
                    g.setColor(new Color(94, 64, 24));
                    g.drawRect(1, 1, getWidth()-3, getHeight()-3);
                }
            }

            /**
             * Creates this ASingleBuildingPanel.
             *
             * @param building The {@code Building} to display
             *     information from.
             */
            public ASingleBuildingPanel(Building building) {
                super(getFreeColClient(), building);

                setOpaque(false);
            }


            /**
             * {@inheritDoc}
             */
            @Override
            public void initialize() {
                if (ColonyPanel.this.isEditable()) {
                    super.initialize();

                    addMouseListener(releaseListener);
                    if (getBuilding().hasAbility(Ability.TRADE_SHIPS)) addMouseListener(shipMarketListener);
                    if (getBuilding().hasAbility(Ability.BUILD)) {
                        addMouseListener(buildQueueListener);
                    } else {
                        addMouseListener(frameMoveDispatchListener);
                        addMouseMotionListener(frameMoveDispatchListener);
                    }
                    setTransferHandler(defaultTransferHandler);
                }
            }

            /**
             * {@inheritDoc}
             */
            @Override
            protected void cleanup() {
                super.cleanup();

                removeMouseListener(releaseListener);
                removeMouseListener(buildQueueListener);
                removeMouseListener(shipMarketListener);
                removeMouseListener(frameMoveDispatchListener);
                removeMouseMotionListener(frameMoveDispatchListener);
                setTransferHandler(null);
                removeAll();
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public void update() {
                super.update();

                if (ColonyPanel.this.isEditable()) {
                    for (UnitLabel unitLabel : getUnitLabels()) {
                        unitLabel.setTransferHandler(defaultTransferHandler);
                        unitLabel.addMouseListener(pressListener);
                    }
                }
            }

            /**
             * Try to assign a unit to work this building.
             *
             * @param unit The {@code Unit} to try.
             * @return True if the work begins.
             */
            private boolean tryWork(Unit unit) {
                Building building = getBuilding();
                NoAddReason reason = building.getNoAddReason(unit);
                if (reason != NoAddReason.NONE) {
                    getGUI().showInformationPanel(building, reason.getDescriptionKey());
                    return false;
                }

                return ColonyPanel.this.tryWork(unit, building);
            }


            // Interface DropTarget

            /**
             * {@inheritDoc}
             */
            @Override
            public boolean accepts(Goods goods) {
                return false;
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public boolean accepts(GoodsType goodsType) {
                return false;
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public boolean accepts(Unit unit) {
                return unit.isPerson();
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public Component add(Component comp, boolean editState) {
                if (editState) {
                    if (comp instanceof UnitLabel) {
                        if (!tryWork(((UnitLabel)comp).getUnit())) return null;
                    } else {
                        logger.warning("An invalid component was dropped"
                            + " on this ASingleBuildingPanel.");
                        return null;
                    }
                    update();
                }
                return null;
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public int suggested(GoodsType type) { return -1; } // N/A


            // Interface PropertyChangeListener

            /**
             * {@inheritDoc}
             */
            @Override
            public void propertyChange(PropertyChangeEvent event) {
                super.propertyChange(event);

                ColonyPanel.this.updateProduction();
            }
        }
        
        public final class EmptyBuildingSite extends JPanel{
            private final net.sf.freecol.client.gui.PreparedImageIcon image;
            EmptyBuildingSite() {
                setOpaque(false);
                image = new net.sf.freecol.client.gui.PreparedImageIcon(
                    () -> getImageLibrary().requestEmptyBuildingImage(), this);
            }
            
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                final Dimension size = getSize();
                image.paintIcon(this, g, (size.width - image.getIconWidth()) / 2,
                    size.height - image.getIconHeight());
            }
        }
    }
    
    private int tilesPanelTopOffset(final Dimension tileSize) {
        /*
         * TODO: tileSize.height / 2 is needed to avoid clipping mountains,
         *       but that takes a lot of space. Perhaps make the tile render
         *       above the border (and clip when the panel is displayed
         *       without them)?
         */
        final int topOffset = tileSize.height / 4;
        return topOffset;
    }

    /**
     * A panel that displays the tiles in the immediate area around the colony.
     * TilesPanel class must use the ImageLibrary inside SwingGUI.tileMapViewer
     * for everything.
     */
    public final class TilesPanel extends JPanel {

        /** The tiles around the colony. */
        private final Tile[][] tiles = new Tile[3][3];

        /** A currently displayed production message. */
        private FreeColPanel cachedPanel = null;
        /** The work location that would be better to produce with. */
        private WorkLocation bestLocation = null;

        
        /**
         * Creates a TilesPanel.
         */
        public TilesPanel() {
            setName("colonyWorkTileMap");
            setBorder(null);
            setLayout(null);
            setOpaque(false);
        }


        /**
         * Initialize the game data in this tiles panel.
         */
        public void initialize() {
            final Colony colony = getColony();
            if (colony == null) return;
            cleanup();

            Tile tile = colony.getTile();
            tiles[0][0] = tile.getNeighbourOrNull(Direction.N);
            tiles[0][1] = tile.getNeighbourOrNull(Direction.NE);
            tiles[0][2] = tile.getNeighbourOrNull(Direction.E);
            tiles[1][0] = tile.getNeighbourOrNull(Direction.NW);
            tiles[1][1] = tile;
            tiles[1][2] = tile.getNeighbourOrNull(Direction.SE);
            tiles[2][0] = tile.getNeighbourOrNull(Direction.W);
            tiles[2][1] = tile.getNeighbourOrNull(Direction.SW);
            tiles[2][2] = tile.getNeighbourOrNull(Direction.S);

            int layer = 2;
            for (int x = 0; x < tiles.length; x++) {
                for (int y = 0; y < tiles[x].length; y++) {
                    if (tiles[x][y] == null) {
                        logger.warning("Null tile for " + getColony()
                            + " at " + x + "," + y);
                        continue;
                    }
                    ColonyTile colonyTile = colony.getColonyTile(tiles[x][y]);
                    if (colonyTile == null) {
                        logger.warning("Null colony tile for " + getColony()
                            + " on " + tiles[x][y] + " at " + x + "," + y);
                        dump("TILES", colony.getColonyTiles());
                        continue;
                    }
                    ASingleTilePanel aSTP
                        = new ASingleTilePanel(colonyTile, x, y);
                    aSTP.initialize();
                    add(aSTP, Integer.valueOf(layer++));
                }
            }

            update();
        }

        /**
         * Clean up this tiles panel.
         */
        public void cleanup() {
            for (Component component : getComponents()) {
                if (component instanceof ASingleTilePanel) {
                    ((ASingleTilePanel)component).cleanup();
                }
            }
            removeAll();
        }

        /**
         * Update this tiles panel.
         */
        public void update() {
            for (Component component : getComponents()) {
                if (component instanceof ASingleTilePanel) {
                    ((ASingleTilePanel)component).update();
                }
            }
            repaint();
        }

        /**
         * Display the poor production message.
         *
         * @param best The better work location.
         * @param template The {@code StringTemplate} with the message.
         */
        public void showPoorProduction(WorkLocation best,
                                       StringTemplate template) {
            // Already warned about this?  Do nothing if so.
            if (this.bestLocation == best) return;
            
            if (this.cachedPanel != null) {
                getGUI().removeComponent(this.cachedPanel);
            }
            this.cachedPanel = getGUI().showInformationPanel(best, template);
            this.bestLocation = best;
        }

            
        // Override JComponent

        /**
         * {@inheritDoc}
         */
        @Override
        public void paintComponent(Graphics g) {
            final Colony colony = getColony();
            if (colony == null) return;
            final Graphics2D map = (Graphics2D) g.create();
            map.translate(0, tilesPanelTopOffset(getImageLibrary().getTileSize()));
            getGUI().displayColonyTiles(map, tiles, colony);
            map.dispose();

            final Graphics2D overlay = (Graphics2D) g.create();
            overlay.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (Component component : getComponents()) {
                ASingleTilePanel tile = (ASingleTilePanel) component;
                tile.paintTileState(overlay);
            }
            overlay.dispose();
        }

        @Override
        protected void paintChildren(Graphics g) {
            super.paintChildren(g);
            final Graphics2D overlay = (Graphics2D) g.create();
            overlay.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            overlay.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            overlay.setFont(getImageLibrary().getScaledFont("normal-bold-small", null));
            for (Component component : getComponents()) {
                ASingleTilePanel tile = (ASingleTilePanel) component;
                tile.paintProduction(overlay);
            }
            overlay.dispose();
        }

        /**
         * Panel for visualizing a {@code ColonyTile}.  The
         * component itself is not visible, however the content of the
         * component is (i.e. the people working and the production)
         */
        public final class ASingleTilePanel extends JPanel
            implements DropTarget, PropertyChangeListener {

            /** The colony tile to monitor. */
            private final ColonyTile colonyTile;
            private List<AbstractGoods> production = List.of();

            /**
             * Create a new single tile panel.
             *
             * @param colonyTile The {@code ColonyTile} to monitor.
             * @param x The x offset.
             * @param y The y offset.
             */
            public ASingleTilePanel(ColonyTile colonyTile, int x, int y) {
                this.colonyTile = colonyTile;

                setLayout(null);
                setOpaque(false);
                // Size and position:
                Dimension size = getImageLibrary().getTileSize();
                final int topOffset = tilesPanelTopOffset(size);
                setSize(size);
                setLocation(((2 - x) + y) * size.width / 2,
                    (x + y) * size.height / 2 + topOffset);
            }


            /**
             * Initialize this single tile panel.
             */
            public void initialize() {
                if (ColonyPanel.this.isEditable()) {
                    cleanup();

                    addMouseListener(pressListener);
                    addMouseListener(releaseListener);
                    setTransferHandler(defaultTransferHandler);
                    addPropertyChangeListeners();
                }
            }

            /**
             * Clean up this single tile panel.
             */
            public void cleanup() {
                removeMouseListener(pressListener);
                removeMouseListener(releaseListener);
                setTransferHandler(null);
                removePropertyChangeListeners();
                removeAll();
            }

            /**
             * Adds PropertyChangeListeners
             */
            private void addPropertyChangeListeners() {
                if (this.colonyTile != null) {
                    this.colonyTile.addPropertyChangeListener(this);
                }
            }

            /**
             * Removes PropertyChangeListeners
             */
            private void removePropertyChangeListeners() {
                if (this.colonyTile != null) {
                    this.colonyTile.removePropertyChangeListener(this);
                }
            }

            /**
             * Update this single tile panel.
             */
            public void update() {
                removeAll();
                if (this.colonyTile == null) {
                    logger.warning("Update of " + getColony()
                        + " null colony tile.");
                    return;
                }

                final ImageLibrary lib = getImageLibrary();
                final ProductionInfo info = colony.getProductionInfo(colonyTile);
                production = info == null ? List.of() : info.getProduction().stream()
                    .filter(goods -> goods.getAmount() > 0).collect(Collectors.toList());
                String description = Messages.message(colonyTile.getLabel());
                final String status = getStatusKey();
                if (status != null) {
                    description += " – " + Messages.message(status);
                }
                for (AbstractGoods goods : production) {
                    description += " · " + Messages.message(goods.getLabel());
                }
                setToolTipText(description);

                for (Unit unit : colonyTile.getUnitList()) {
                    UnitLabel label = new UnitLabel(getFreeColClient(), unit, true, true);
                    BufferedImage image = lib.getSmallerUnitImage(unit);
                    label.setIcon(new ImageIcon(image));
                    label.setBorder(null);
                    label.setBounds(getWidth() * 5 / 12 - image.getWidth() / 2,
                        getHeight() * 3 / 4 - image.getHeight(), image.getWidth(), image.getHeight());
                    label.setDescriptionLabel(description + " [" + unit.getDescription(Unit.UnitLabelType.NATIONAL) + "]");
                    if (ColonyPanel.this.isEditable()) {
                        label.setTransferHandler(defaultTransferHandler);
                        label.addMouseListener(pressListener);
                        label.addMouseListener(new MouseAdapter() {
                            @Override
                            public void mouseClicked(MouseEvent event) {
                                if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 1) {
                                    selectResident(unit);
                                }
                            }
                        });
                    }
                    add(label);
                }
                repaint();
            }

            private String getStatusKey() {
                switch (colonyTile.getNoWorkReason()) {
                case NONE: case COLONY_CENTER:
                    return null;
                case CLAIM_REQUIRED:
                    return colony.getOwner().getLandPrice(colonyTile.getWorkTile()) > 0
                        ? "claimLandAction.name" : null;
                case MISSING_ABILITY:
                    return colonyTile.getWorkTile().isLand()
                        ? "colonyPanel.workTile.unavailable" : "colonyPanel.workTile.docksRequired";
                default:
                    return "colonyPanel.workTile.occupied";
                }
            }

            private void paintTileState(Graphics2D g) {
                final Rectangle r = getBounds();
                final ImageLibrary lib = getImageLibrary();
                final int pad = lib.scaleInt(2);
                final java.awt.Polygon outline = new java.awt.Polygon(
                    new int[]{r.x + r.width / 2, r.x + r.width - pad, r.x + r.width / 2, r.x + pad},
                    new int[]{r.y + pad, r.y + r.height / 2, r.y + r.height - pad, r.y + r.height / 2}, 4);
                final String status = getStatusKey();
                if (status != null && colonyTile.isEmpty()) {
                    final boolean claimable = colonyTile.getNoWorkReason() == NoAddReason.CLAIM_REQUIRED;
                    final Color tint = ImageLibrary.getColor(claimable ? "color.parchment.button" : "color.palette.RedMuted");
                    g.setColor(new Color(29, 19, 13, 135));
                    g.fill(outline);
                    g.setColor(tint);
                    g.setStroke(new BasicStroke(lib.getScaleFactor()));
                    g.draw(outline);
                    final Unit occupier = colonyTile.getOccupyingUnit();
                    int textCenter = r.x + r.width / 2;
                    if (occupier != null) {
                        final BufferedImage unit = lib.getSmallerUnitImage(occupier);
                        g.drawImage(unit, r.x + r.width / 3 - unit.getWidth() / 2,
                            r.y + r.height / 2 - unit.getHeight() / 2, null);
                        textCenter = r.x + 5 * r.width / 8;
                    }
                    String text = Messages.message(status);
                    g.setFont(lib.getScaledFont("normal-plain-small", text));
                    FontMetrics metrics = g.getFontMetrics();
                    g.drawString(text, textCenter - metrics.stringWidth(text) / 2,
                        r.y + r.height / 2 + (metrics.getAscent() - metrics.getDescent()) / 2);
                }
                if (residentSelection != null && residentSelection.getLocation() == colonyTile) {
                    g.setColor(ImageLibrary.getColor("color.palette.BrownDarkest"));
                    g.setStroke(new BasicStroke(3 * lib.getScaleFactor()));
                    g.draw(outline);
                    g.setColor(ImageLibrary.getColor("color.parchment.button"));
                    g.setStroke(new BasicStroke(1.5f * lib.getScaleFactor()));
                    g.draw(outline);
                }
            }

            private void paintProduction(Graphics2D g) {
                if (production.isEmpty()) return;
                final ImageLibrary lib = getImageLibrary();
                final Dimension iconSize = lib.scale(new Dimension(20, 17));
                final int gap = lib.scaleInt(3);
                final int inset = lib.scaleInt(5);
                final int height = lib.scaleInt(22);
                final int corner = lib.scaleInt(5);
                final FontMetrics metrics = g.getFontMetrics();
                final int[] widths = new int[production.size()];
                int totalWidth = -gap;
                for (int i = 0; i < production.size(); i++) {
                    widths[i] = 2 * inset + iconSize.width + gap
                        + metrics.stringWidth("+" + production.get(i).getAmount());
                    totalWidth += widths[i] + gap;
                }
                final int center = getX() + getWidth() * (colonyTile.isColonyCenterTile() ? 3 : 4) / 6;
                int x = Math.max(0, Math.min(TilesPanel.this.getWidth() - totalWidth, center - totalWidth / 2));
                final int y = getY() + getHeight() / 2 + lib.scaleInt(4);
                for (int i = 0; i < production.size(); i++) {
                    final AbstractGoods goods = production.get(i);
                    final int width = widths[i];
                    g.setColor(ImageLibrary.getColor("color.palette.BrownDarkest"));
                    g.fillRoundRect(x, y, width, height, corner, corner);
                    g.setColor(ImageLibrary.getColor("color.palette.BrownLight"));
                    g.setStroke(new BasicStroke(lib.getScaleFactor()));
                    g.drawRoundRect(x, y, width, height, corner, corner);
                    final BufferedImage icon = lib.getGoodsTypeImage(goods.getType(), iconSize);
                    g.drawImage(icon, x + inset + (iconSize.width - icon.getWidth()) / 2,
                        y + (height - icon.getHeight()) / 2, null);
                    g.setColor(ImageLibrary.getColor("color.parchment.paper"));
                    g.drawString("+" + goods.getAmount(), x + inset + iconSize.width + gap,
                        y + (height + metrics.getAscent() - metrics.getDescent()) / 2);
                    x += width + gap;
                }
            }

            /**
             * Gets the colony tile this panel is handling.
             *
             * @return The colony tile.
             */
            public ColonyTile getColonyTile() {
                return this.colonyTile;
            }

            /**
             * Try to work this tile with a specified unit.
             *
             * @param unit The {@code Unit} to work the tile.
             * @return True if the unit succeeds.
             */
            private boolean tryWork(Unit unit) {
                final Colony colony = getColony();
                Tile tile = this.colonyTile.getWorkTile();
                Player player = unit.getOwner();

                if (tile.getOwningSettlement() != colony) {
                    // Need to acquire the tile before working it.
                    NoClaimReason claim
                        = player.canClaimForSettlementReason(tile);
                    switch (claim) {
                    case NONE: case NATIVES: case PEACE:
                        if (igc().claimTile(tile, colony)
                            && tile.getOwningSettlement() == colony) {
                            logger.info("Colony " + colony.getName()
                                + " claims tile " + tile
                                + " with unit " + unit.getId());
                        } else {
                            logger.warning("Colony " + colony.getName()
                                + " did not claim " + tile
                                + " with unit " + unit.getId());
                            return false;
                        }
                        break;
                    default: // Otherwise, can not use land
                        getGUI().showInformationPanel(tile, claim.getDescriptionKey());
                        return false;
                    }
                    // Check reason again, claim should be satisfied.
                    if (tile.getOwningSettlement() != colony) {
                        throw new RuntimeException("Claim failed: " + claim);
                    }
                }

                // Claim sorted, but complain about other failure.
                NoAddReason reason = this.colonyTile.getNoAddReason(unit);
                if (reason != NoAddReason.NONE) {
                    getGUI().showInformationPanel(this.colonyTile,
                        StringTemplate.template(reason.getDescriptionKey()));
                    return false;
                }

                if (!ColonyPanel.this.tryWork(unit, this.colonyTile)) return false;

                GoodsType workType = unit.getWorkType();
                if (workType != null
                    && getClientOptions().getBoolean(ClientOptions.SHOW_NOT_BEST_TILE)) {
                    WorkLocation best = colony.getWorkLocationFor(unit,
                                                                  workType);
                    if (best != null && this.colonyTile != best
                        && (this.colonyTile.getPotentialProduction(workType, unit.getType())
                            < best.getPotentialProduction(workType, unit.getType()))) {
                        StringTemplate template = StringTemplate
                            .template("colonyPanel.notBestTile")
                            .addStringTemplate("%unit%",
                                unit.getLabel(Unit.UnitLabelType.NATIONAL))
                            .addNamed("%goods%", workType)
                            .addStringTemplate("%tile%", best.getLabel());
                        showPoorProduction(best, template);
                    }
                }
                return true;
            }


            // Interface DropTarget

            /**
             * {@inheritDoc}
             */
            @Override
            public boolean accepts(Unit unit) {
                return unit.isPerson();
            }

            /**
             * {@inheritDoc}
             */
            @Override
            public Component add(Component comp, boolean editState) {
                if (editState) {
                    if (comp instanceof UnitLabel) {
                        UnitLabel label = (UnitLabel)comp;
                        if (!tryWork(label.getUnit())) return null;
                    } else {
                        logger.warning("An invalid component was dropped"
                                       + " on this ASingleTilePanel.");
                        return null;
                    }
                }

                update();
                return comp;
            }


            // Interface PropertyChangeListener

            /**
             * {@inheritDoc}
             *
             * Updates the production value via {@link #updateProduction()}
             */
            @Override
            public void propertyChange(PropertyChangeEvent event) {
                String property = event.getPropertyName();
                logger.finest(this.colonyTile.getId() + " change " + property
                              + ": " + event.getOldValue()
                              + " -> " + event.getNewValue());
                ColonyPanel.this.updateProduction();
            }


            // Override JComponent

            /**
             * Checks if this {@code JComponent} contains the given
             * coordinate.
             *
             * @param px The x coordinate to check.
             * @param py The y coordinate to check.
             * @return true if the coordinate is inside.
             */
            @Override
            public boolean contains(int px, int py) {
                int w = getWidth();
                int h = getHeight();
                int dx = Math.abs(w/2 - px);
                int dy = Math.abs(h/2 - py);
                return (dx + w * dy / h) <= w/2;
            }
        }
    }
    
    private final MouseAdapter frameMoveDispatchListener = new MouseAdapter() {
        @Override
        public void mouseClicked(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mousePressed(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseEntered(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseExited(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            dispatchTo(e, ColonyPanel.this);
        }

        private void dispatchTo(MouseEvent e, Component target){
            final Component source = (Component) e.getSource();
            MouseEvent targetEvent = SwingUtilities.convertMouseEvent(source, e, target);
            target.dispatchEvent(targetEvent);
        }
    };
}
