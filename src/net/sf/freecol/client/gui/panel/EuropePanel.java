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
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ComponentInputMap;
import javax.swing.ImageIcon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicLabelUI;
import javax.swing.text.StyledDocument;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.label.GoodsLabel;
import net.sf.freecol.client.gui.label.MarketLabel;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.panel.FreeColButton.ButtonStyle;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Constants.BoycottAction;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.HighSeas;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.MarketData;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.TransactionListener;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.resources.ResourceManager;


/**
 * This is a panel for the Europe display.  It shows the ships in Europe and
 * allows the user to send them back.
 */
public final class EuropePanel extends PortPanel {

    private static final Logger logger = Logger.getLogger(EuropePanel.class.getName());

    private static final Color INK = new Color(0x39271a);
    private static final Color PARCHMENT = new Color(0xffecc4);
    private static final Color BRASS = new Color(0xe4b65b);
    private static final Color WOOD = new Color(0x58341e);
    private static final Color DARK_WOOD = new Color(0x2d1b13);
    private static final Color FRAME = new Color(0xb28b56);
    private static final Color MARKET_RULE = new Color(216, 173, 114, 85);
    private static final String ART = "image.background.EuropePanel";
    private static final String ICON = "image.icon.EuropePanel.";

    /**
     * A panel to hold unit labels that represent units that are going
     * to America or Europe.
     */
    private final class DestinationPanel extends JPanel implements DropTarget {

        private Location destination;


        /**
         * Initialize this DestinationPanel.
         *
         * @param destination The destination {@code Location}
         *     for this panel.
         */
        public void initialize(Location destination) {
            this.destination = destination;
            update();
        }

        /**
         * Cleans up this DestinationPanel.
         */
        public void cleanup() {}

        /**
         * Update this DestinationPanel.
         */
        public void update() {
            removeAll();
            for (Unit unit : travelingUnits()) {
                UnitLabel label = new UnitLabel(getFreeColClient(), unit);
                label.setTransferHandler(defaultTransferHandler);
                label.addMouseListener(pressListener);
                add(label);
            }
            revalidate();
            repaint();
        }

        private List<Unit> travelingUnits() {
            HighSeas seas = getMyPlayer().getHighSeas();
            if (seas == null) return List.of();
            return seas.getUnitList().stream().filter(unit -> {
                Location target = unit.getDestination();
                return target != null && (target == destination
                    || (destination instanceof Map && target.getTile() != null
                        && target.getTile().getMap() == destination));
            }).collect(Collectors.toList());
        }

        private void refreshVoyages() {
            List<Unit> units = travelingUnits();
            if (units.size() != getComponentCount()) {
                update();
                return;
            }
            for (int i = 0; i < units.size(); i++) {
                UnitLabel label = (UnitLabel) getComponent(i);
                if (label.getUnit() != units.get(i)) {
                    update();
                    return;
                }
                updateVoyageLabel(label);
            }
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
            return unit.isNaval() && !unit.isDamagedAndUnderForcedRepair();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Component add(Component comp, boolean editState) {
            if (editState) {
                if (!(comp instanceof UnitLabel)) {
                    logger.warning("Invalid component: " + comp);
                    return null;
                }
                final Unit unit = ((UnitLabel)comp).getUnit();

                if (unit.getTradeRoute() != null) {
                    if (!getGUI().confirmClearTradeRoute(unit)
                        || !igc().assignTradeRoute(unit, null)) return null;
                }

                Location dest = destination;
                if (unit.isInEurope()) {
                    dest = getGUI().showSelectDestinationDialog(unit);
                    if (dest == null) return null; // user aborted
                }
                
                final ClientOptions co = getClientOptions();
                if (!co.getBoolean(ClientOptions.AUTOLOAD_EMIGRANTS)
                    && unit.isInEurope()
                    && !(destination instanceof Europe)
                    && europeanDocksPanel.getComponentCount() > 0
                    && unit.hasSpaceLeft()) {
                    StringTemplate locName = destination
                        .getLocationLabelFor(unit.getOwner());
                    if (!getGUI().confirm(null, StringTemplate
                            .template("europePanel.leaveColonists")
                            .addStringTemplate("%newWorld%", locName),
                            unit, "ok", "cancel")) return null;
                }

                igc().moveTo(unit, dest);
                if (dest instanceof Europe) {
                    ; // Assume this works
                } else {
                    // Fail if still in Europe if told to leave
                    if (unit.isInEurope()) return null;
                }
                Container parent = comp.getParent();
                if (parent != null) parent.remove(comp);
                inPortPanel.update();
                europeanDocksPanel.update();
                cargoPanel.update();
                if (unit == cargoPanel.getCarrier()) {
                    cargoPanel.setCarrier(null);
                }
            }

            if (editState) {
                toAmericaPanel.update();
                toEuropePanel.update();
                EuropePanel.this.refresh();
                return comp;
            }
            return add(comp);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int suggested(GoodsType type) { return -1; } // N/A
    }

    /**
     * A panel that holds UnitLabels that represent Units that are
     * waiting on the docks in Europe.
     */
    public final class EuropeanDocksPanel extends UnitPanel
        implements DropTarget {

        public EuropeanDocksPanel() {
            super(null, new MigLayout("wrap 6"), EuropePanel.this,
                  "Europe - docks", true);
        }


        /**
         * {@inheritDoc}
         */
        @Override
        public void addPropertyChangeListeners() {
            europe.addPropertyChangeListener(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void removePropertyChangeListeners() {
            europe.removePropertyChangeListener(this);
        }

        /**
         * {@inheritDoc}
         */
        public void selectLabel() {
            restoreHarborOrder(this, harborOrder.quay);
            updateCargoTitle();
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
        public boolean accepts(GoodsType goodsType) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        public boolean accepts(Unit unit) {
            return !unit.isNaval();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Component add(Component comp, boolean editState) {
            Component c = add(comp);
            update();
            return c;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int suggested(GoodsType type) { return -1; } // N/A


        // Override Container

        /**
         * {@inheritDoc}
         */
        @Override
        public void remove(Component comp) {
            update();
        }
    }

    private static void restoreHarborOrder(Container panel, List<String> order) {
        var labels = new LinkedHashMap<String, Component>();
        for (Component component : panel.getComponents()) {
            UnitLabel label = (UnitLabel) component;
            labels.put(label.getUnit().getId(), component);
        }
        order.retainAll(labels.keySet());
        for (int i = 0; i < order.size(); i++) {
            panel.setComponentZOrder(labels.remove(order.get(i)), i);
        }
        order.addAll(labels.keySet());
    }

    boolean canReorder(Component target, JLabel source) {
        if (!(source instanceof UnitLabel)) return false;
        Container zone = source.getParent();
        return zone != null && (zone == inPortPanel || zone == europeanDocksPanel)
            && target != null && (target == zone || target.getParent() == zone);
    }

    boolean reorder(Component target, JLabel source, Point point) {
        if (!canReorder(target, source)) return false;
        Container zone = source.getParent();
        if (target == source) return true;
        List<Component> labels = new ArrayList<>(Arrays.asList(zone.getComponents()));
        Point location = point == null ? null : SwingUtilities.convertPoint(target, point, zone);
        Component neighbor = target instanceof UnitLabel ? target : null;
        if (neighbor == null && location != null) {
            double nearest = Double.POSITIVE_INFINITY;
            for (Component label : labels) {
                Rectangle bounds = label.getBounds();
                double score = Math.abs(location.y - bounds.getCenterY()) * zone.getWidth()
                    + Math.abs(location.x - bounds.getCenterX());
                if (score < nearest) {
                    neighbor = label;
                    nearest = score;
                }
            }
        }
        if (neighbor == null || neighbor == source) return true;
        labels.remove(source);
        int index = labels.indexOf(neighbor);
        if (location != null && location.x > neighbor.getBounds().getCenterX()) index++;
        labels.add(index, source);

        List<String> order = zone == inPortPanel ? harborOrder.ships : harborOrder.quay;
        order.clear();
        for (int i = 0; i < labels.size(); i++) {
            UnitLabel label = (UnitLabel) labels.get(i);
            zone.setComponentZOrder(label, i);
            order.add(label.getUnit().getId());
        }
        zone.revalidate();
        zone.repaint();
        return true;
    }

    private static final class EuropeButton extends FreeColButton {

        public EuropeButton(String text, int keyEvent, String command,
                            ActionListener listener) {
            setOpaque(true);
            setText(text);
            setActionCommand(command);
            addActionListener(listener);
            InputMap closeInputMap = new ComponentInputMap(this);
            closeInputMap.put(KeyStroke.getKeyStroke(keyEvent, 0, false),
                              "pressed");
            closeInputMap.put(KeyStroke.getKeyStroke(keyEvent, 0, true),
                              "released");
            SwingUtilities.replaceUIInputMap(this,
                                             JComponent.WHEN_IN_FOCUSED_WINDOW,
                                             closeInputMap);
        }
    }

    /**
     * A panel that holds unit labels that represent naval units that
     * are waiting in Europe.
     */
    private final class EuropeInPortPanel extends InPortPanel {

        public EuropeInPortPanel() {
            super(new MigLayout(), EuropePanel.this, "Europe - port", true);
        }


        @Override
        protected void update() {
            super.update();
            for (Component component : getComponents()) {
                UnitLabel label = (UnitLabel) component;
                if (!label.getUnit().isCarrier()) {
                    label.addMouseListener(new MouseAdapter() {
                        @Override
                        public void mousePressed(MouseEvent event) {
                            if (SwingUtilities.isLeftMouseButton(event)) {
                                setSelectedUnitLabel(label);
                            }
                        }
                    });
                }
            }
        }

        @Override
        public void selectLabel() {
            restoreHarborOrder(this, harborOrder.ships);
            super.selectLabel();
            if (selectedUnitLabel == null || selectedUnitLabel.getParent() != this) {
                setSelectedUnitLabel(getComponentCount() == 0 ? null
                    : (UnitLabel) getComponent(0));
            }
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void addPropertyChangeListeners() {
            europe.addPropertyChangeListener(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected void removePropertyChangeListeners() {
            europe.removePropertyChangeListener(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean accepts(Unit unit) {
            if (!unit.isNaval()) return false;
            switch (unit.getState()) {
            case ACTIVE: case FORTIFIED: case FORTIFYING:
            case SENTRY: case SKIPPED:
                return true;
            }
            return false;
        }
    }

    /**
     * A panel that shows goods available for purchase in Europe.
     */
    private final class MarketPanel extends JPanel implements DropTarget {

        private Market market;

        public MarketPanel() {
            setLayout(new GridLayout(2, 0, 0, 0) {
                @Override
                public Dimension preferredLayoutSize(Container parent) {
                    int count = parent.getComponentCount();
                    int extent = viewportSize(parent).width;
                    int rows = marketRows(extent);
                    setRows(rows);
                    return new Dimension(Math.max(extent,
                        ((count + rows - 1) / rows) * px(62)), px(50) * rows);
                }
            });
        }


        /**
         * Initialize this MarketPanel.
         */
        public void initialize() {
            removeAll();

            final FreeColClient fcc = getFreeColClient();
            market = getMyPlayer().getMarket();
            for (GoodsType goodsType : getSpecification().getStorableGoodsTypeList()) {
                MarketLabel label = new MarketLabel(fcc, goodsType, market);
                label.setIcon(new ImageIcon(getImageLibrary().getGoodsTypeImage(goodsType,
                    new Dimension(px(50), px(34)))));
                label.setDisabledIcon(null);
                label.setHorizontalAlignment(JLabel.CENTER);
                label.setHorizontalTextPosition(JLabel.CENTER);
                label.setVerticalTextPosition(JLabel.BOTTOM);
                label.setIconTextGap(0);
                label.setForeground(PARCHMENT);
                label.setTransferHandler(defaultTransferHandler);
                label.addMouseListener(pressListener);
                MarketData md = market.getMarketData(goodsType);
                if (md != null) md.addPropertyChangeListener(label);
                add(label);
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(MARKET_RULE);
            Component[] items = getComponents();
            for (int i = 0; i < items.length; i++) {
                Rectangle item = items[i].getBounds();
                int inset = px(6);
                if (i + 1 < items.length && items[i + 1].getY() == item.y) {
                    int edge = item.x + item.width - 1;
                    g.drawLine(edge, item.y + inset, edge, item.y + item.height - inset);
                }
                if (item.y > 0) {
                    g.drawLine(item.x, item.y, item.x + item.width - 1, item.y);
                }
            }
        }

        private void refreshPrices() {
            for (Component component : getComponents()) {
                ((MarketLabel) component).update();
            }
        }

        /**
         * Cleans up this MarketPanel.
         */
        public void cleanup() {
            if (market == null) return;
            for (Component component : getComponents()) {
                MarketLabel label = (MarketLabel) component;
                MarketData data = market.getMarketData(label.getType());
                if (data != null) data.removePropertyChangeListener(label);
            }
            market = null;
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

                Goods goods = ((GoodsLabel)comp).getGoods();
                if (getMyPlayer().canTrade(goods.getType())) {
                    igc().sellGoods(goods);
                } else {
                    BoycottAction act = getGUI()
                        .getBoycottChoice(goods, europe);
                    if (act != null) {
                        switch (act) {
                        case BOYCOTT_PAY_ARREARS:
                            igc().payArrears(goods.getType());
                            break;
                        case BOYCOTT_DUMP_CARGO:
                            igc().unloadCargo(goods, true);
                            break;
                        default:
                            logger.warning("showBoycottedGoodsDialog fail: "
                                + act);
                            break;
                        }
                    }
                }
                cargoPanel.revalidate();
                revalidate();
                igc().nextModelMessage();
            }
            EuropePanel.this.refresh();
            return comp;
        }


        // Override Container

        /**
         * {@inheritDoc}
         */
        @Override
        public void remove(Component comp) {
            // Don't remove market labels.
        }
    }

    /**
     * To log transactions made in Europe
     */
    private final class TransactionLog extends JTextPane
        implements TransactionListener {
        
        /**
         * Creates a transaction log.
         */
        public TransactionLog() {
            setEditable(false);
        }


        /**
         * Initializes this TransactionLog.
         */
        public void initialize() {
            getMyPlayer().getMarket().addTransactionListener(this);
            setText("");
        }

        /**
         * Cleans up this TransactionLog.
         */
        public void cleanup() {
            getMyPlayer().getMarket().removeTransactionListener(this);
        }

        /**
         * Add text to the transaction log.
         *
         * @param text The text to add.
         */
        private void add(String text) {
            if (!SwingUtilities.isEventDispatchThread()) {
                SwingUtilities.invokeLater(() -> add(text));
                return;
            }
            if (cleanedUp) return;
            int firstBreak = text.indexOf('\n');
            String summary = text.substring(0, firstBreak) + "   "
                + text.substring(text.lastIndexOf('\n') + 1).replace('\t', ' ');
            latestTransaction.setText(summary);
            latestTransaction.setToolTipText(summary);
            refresh();
            StyledDocument doc = getStyledDocument();
            try {
                String entry = (doc.getLength() > 0 ? "\n\n" : "") + text;
                doc.insertString(doc.getLength(), entry, null);
                setCaretPosition(doc.getLength());
            } catch (Exception e) {
                logger.log(Level.WARNING, "Transaction log update failure", e);
            }
        }

        // Implement TransactionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void logPurchase(GoodsType goodsType, int amount, int price) {
            int total = amount * price;
            StringTemplate t1 = StringTemplate.template("europePanel.transaction.purchase")
                .addNamed("%goods%", goodsType)
                .addAmount("%amount%", amount)
                .addAmount("%gold%", price);
            StringTemplate t2 = StringTemplate.template("europePanel.transaction.price")
                .addAmount("%gold%", total);
            add(Messages.message(t1) + "\n" + Messages.message(t2));
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void logSale(GoodsType goodsType, int amount,
                            int price, int tax) {
            int totalBeforeTax = amount * price;
            int totalTax = totalBeforeTax * tax / 100;
            int totalAfterTax = totalBeforeTax - totalTax;

            StringTemplate t1 = StringTemplate.template("europePanel.transaction.sale")
                .addNamed("%goods%", goodsType)
                .addAmount("%amount%", amount)
                .addAmount("%gold%", price);
            StringTemplate t2 = StringTemplate.template("europePanel.transaction.price")
                .addAmount("%gold%", totalBeforeTax);
            StringTemplate t3 = StringTemplate.template("europePanel.transaction.tax")
                .addAmount("%tax%", tax)
                .addAmount("%gold%", totalTax);
            StringTemplate t4 = StringTemplate.template("europePanel.transaction.net")
                .addAmount("%gold%", totalAfterTax);
            add(Messages.message(t1) + "\n" + Messages.message(t2)
                + "\n" + Messages.message(t3) + "\n" + Messages.message(t4));
        }
    }


    public static enum EuropeAction {
        EXIT,
        RECRUIT,
        PURCHASE,
        TRAIN,
        UNLOAD,
        SAIL
    }

    private DestinationPanel toAmericaPanel;

    private DestinationPanel toEuropePanel;

    private EuropeanDocksPanel europeanDocksPanel;

    private MarketPanel marketPanel;

    private TransactionLog log;

    private JButton exitButton, trainButton, purchaseButton,
                    recruitButton, unloadButton, sailButton, loadPassengersButton;

    private static final java.util.Map<Europe, HarborOrder> HARBOR_ORDERS = new WeakHashMap<>();

    private static final class HarborOrder {
        final List<String> quay = new ArrayList<>();
        final List<String> ships = new ArrayList<>();
    }

    private final Europe europe;
    private final HarborOrder harborOrder;
    private final JLabel funds = new JLabel();
    private final JLabel tax = new JLabel();
    private final JLabel cargoTitle = new JLabel();
    private final JLabel latestTransaction = new JLabel();
    private final JPopupMenu history = new JPopupMenu();
    private final PropertyChangeListener harborChange = event -> refresh();
    private boolean cleanedUp;
    private JComponent highlightedDropTarget;
    private JScrollPane marketScroll;
    private int marketScrollHeight;
    private JPanel quayActions;
    private JPanel shipActions;
    private final JPanel cargoBalance = new JPanel();
    private int actionButtonHeight;
    private int actionButtonWidth;


    /**
     * The constructor for a EuropePanel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public EuropePanel(FreeColClient freeColClient) {
        super(freeColClient, new MigLayout("fill, wrap, gap 0, insets 4",
            "[grow,fill]", "[][grow,fill][shrink 0][shrink 0]"));
        europe = getMyPlayer().getEurope();
        harborOrder = HARBOR_ORDERS.computeIfAbsent(europe, key -> new HarborOrder());

        exitButton = new EuropeButton(Messages.message("close"),
            KeyEvent.VK_ESCAPE, EuropeAction.EXIT.toString(),
            ae -> exitAction()).withButtonStyle(ButtonStyle.IMPORTANT);
        trainButton = new EuropeButton(Messages.message("train"),
            KeyEvent.VK_T, EuropeAction.TRAIN.toString(),
            ae -> getGUI().showTrainPanel());
        purchaseButton = new EuropeButton(Messages.message("purchase"),
            KeyEvent.VK_P, EuropeAction.PURCHASE.toString(),
            ae -> getGUI().showPurchasePanel());
        recruitButton = new EuropeButton(Messages.message("recruit"),
            KeyEvent.VK_R, EuropeAction.RECRUIT.toString(),
            ae -> getGUI().showRecruitPanel());
        unloadButton = new EuropeButton(Messages.message("unload"),
            KeyEvent.VK_U, EuropeAction.UNLOAD.toString(),
            ae -> unloadAction());
        sailButton = new EuropeButton(Messages.message("setSail"),
            KeyEvent.VK_S, EuropeAction.SAIL.toString(),
            ae -> sailAction());

        loadPassengersButton = new FreeColButton(Messages.message("europePanel.loadPassengers"));
        loadPassengersButton.addActionListener(event -> loadPassengersAction());

        toAmericaPanel = new DestinationPanel();
        toEuropePanel = new DestinationPanel();
        inPortPanel = new EuropeInPortPanel();
        cargoPanel = new EuropeCargoPanel(freeColClient);
        europeanDocksPanel = new EuropeanDocksPanel();
        marketPanel = new MarketPanel();
        log = new TransactionLog();
        defaultTransferHandler
            = new DefaultTransferHandler(freeColClient, this);
        toAmericaPanel.setTransferHandler(defaultTransferHandler);
        toEuropePanel.setTransferHandler(defaultTransferHandler);
        inPortPanel.setTransferHandler(defaultTransferHandler);
        cargoPanel.setTransferHandler(defaultTransferHandler);
        europeanDocksPanel.setTransferHandler(defaultTransferHandler);
        marketPanel.setTransferHandler(defaultTransferHandler);

        pressListener = new DragListener(freeColClient, this);
        MouseListener releaseListener = new DropListener();
        toAmericaPanel.addMouseListener(releaseListener);
        toEuropePanel.addMouseListener(releaseListener);
        inPortPanel.addMouseListener(releaseListener);
        cargoPanel.addMouseListener(releaseListener);
        europeanDocksPanel.addMouseListener(releaseListener);
        marketPanel.addMouseListener(releaseListener);

        buildHarborInterface();
        initialize(europe);
        Unit lastUnit = europe.getLastUnit();
        if (lastUnit != null) inPortPanel.setSelectedUnit(lastUnit);
        refresh();

        getGUI().restoreSavedSize(this, new Dimension(px(1380), px(850)));

        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                exitButton.doClick();
            }
        });
    }

    private static StringTemplate message(String key) {
        return StringTemplate.template(key);
    }

    private int px(int size) {
        return Math.max(1, getImageLibrary().scaleInt(size));
    }

    private static BufferedImage artwork(String key) {
        var resource = ResourceManager.getImageResource(key, false);
        return (resource == null) ? null : resource.getImage();
    }

    private static ImageIcon fitIcon(BufferedImage source, int maxWidth, int maxHeight) {
        if (source == null) return null;
        double scale = Math.min(maxWidth / (double) source.getWidth(),
            maxHeight / (double) source.getHeight());
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        if (width == source.getWidth() && height == source.getHeight()) {
            return new ImageIcon(source);
        }
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return new ImageIcon(scaled);
    }

    private static Dimension viewportSize(Container target) {
        if (target.getParent() instanceof JViewport) {
            return ((JViewport) target.getParent()).getExtentSize();
        }
        return target.getSize();
    }

    private JScrollPane scroll(JComponent view, boolean vertical, boolean horizontal) {
        boolean foregroundFirst = view == inPortPanel || view == europeanDocksPanel;
        JScrollPane pane = new JScrollPane(view,
            vertical ? ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED
                : ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            horizontal ? ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
                : ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER) {
            private int previousBottom;

            @Override
            public void doLayout() {
                boolean atBottom = getViewport().getViewPosition().y >= previousBottom;
                super.doLayout();
                previousBottom = Math.max(0,
                    getViewport().getViewSize().height - getViewport().getHeight());
                if (foregroundFirst && atBottom) {
                    getViewport().setViewPosition(new Point(0, previousBottom));
                }
            }
        };
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        view.setOpaque(false);
        pane.getVerticalScrollBar().setUnitIncrement(px(22));
        pane.getHorizontalScrollBar().setUnitIncrement(px(52));
        return pane;
    }

    private static void sceneInsets(JScrollPane pane, int top, int left) {
        Insets old = pane.getInsets();
        if (old.top != top || old.left != left) {
            pane.setBorder(BorderFactory.createEmptyBorder(top, left, 0, 0));
        }
    }

    private JPanel transparent(String constraints, String columns, String rows) {
        JPanel panel = new JPanel(new MigLayout(constraints, columns, rows));
        panel.setOpaque(false);
        return panel;
    }

    private void decorateButton(JButton button, String icon, boolean iconOnly, int size) {
        String label = button.getText();
        button.setIcon(fitIcon(artwork(ICON + icon), px(size), px(size)));
        button.setToolTipText(label);
        button.getAccessibleContext().setAccessibleName(label);
        if (iconOnly && button.getIcon() != null) button.setText("");
        button.setMargin(new Insets(px(2), px(6), px(2), px(6)));
        button.setForeground(PARCHMENT);
        button.setRolloverEnabled(true);
        if (iconOnly) {
            button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FRAME, px(1), true),
                BorderFactory.createEmptyBorder(px(4), px(5), px(4), px(5))));
        }
    }

    private void styleMastheadBox(JLabel value) {
        value.setForeground(PARCHMENT);
        value.setBackground(DARK_WOOD);
        value.setOpaque(true);
        value.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(FRAME, px(1), true),
            BorderFactory.createEmptyBorder(px(5), px(8), px(5), px(8))));
    }

    private void buildHarborInterface() {
        decorateButton(exitButton, "close", true, 28);
        decorateButton(recruitButton, "recruit", false, 37);
        decorateButton(purchaseButton, "purchase", false, 37);
        decorateButton(trainButton, "train", false, 37);
        decorateButton(sailButton, "sail", false, 37);
        decorateButton(unloadButton, "unload", false, 37);
        decorateButton(loadPassengersButton, "passengers", false, 33);
        String boardingText = loadPassengersButton.getText();
        loadPassengersButton.setText("<html><center>"
            + boardingText.replace(" ", "<br>") + "</center></html>");
        for (JButton button : List.of(recruitButton, trainButton, purchaseButton,
                                      sailButton, unloadButton, loadPassengersButton)) {
            button.setFont(button.getFont().deriveFont((float) px(
                button == loadPassengersButton ? 13 : 16)));
            button.setHorizontalTextPosition(JLabel.CENTER);
            button.setVerticalTextPosition(JLabel.BOTTOM);
            button.setIconTextGap(px(2));
            button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FRAME, px(1)),
                BorderFactory.createEmptyBorder(px(2), px(3), px(2), px(3))));
            actionButtonHeight = Math.max(actionButtonHeight, button.getPreferredSize().height);
        }
        quayActions = actionRow(recruitButton, trainButton, purchaseButton);
        shipActions = actionRow(sailButton, unloadButton, loadPassengersButton);
        sizeActionRows(px(100));
        recruitButton.setName("market.recruit");
        purchaseButton.setName("market.purchase");
        trainButton.setName("market.train");
        sailButton.setName("market.sail");

        JPanel masthead = new ArtPanel("fillx, insets 4 10, gap 6",
            "[grow,fill,sg flank][center][grow,fill,sg flank]", "[]",
            artwork("image.background.WoodDark"), true);
        JPanel balances = transparent("insets 0, gap 4", "[][]", "[center]");
        styleMastheadBox(funds);
        styleMastheadBox(tax);
        balances.add(funds);
        balances.add(tax);
        masthead.add(balances, "wmin 0");

        JLabel city = new FreeColScrollLabel(
            Utility.localizedHeaderLabel(europe.getNameKey(), JLabel.CENTER,
                Utility.FONTSPEC_SUBTITLE), "title", px(52), px(212));
        city.setToolTipText(city.getText());
        masthead.add(city, "wmin 0, h pref!, shrinky 0");
        JPanel close = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        close.setOpaque(false);
        close.add(exitButton);
        masthead.add(close);
        add(masthead, "growx");

        Player player = getMyPlayer();
        String culture = player.getSovereignCultureId();
        String suffix = culture.substring(culture.lastIndexOf('.') + 1);
        BufferedImage scene = player.hasWorldMarket() ? null : artwork(ART + "." + suffix);
        if (scene == null) scene = artwork(ART);
        if (scene == null) scene = artwork("image.background.FreeColPanel");
        toAmericaPanel.setLayout(new VoyageGrid());
        toEuropePanel.setLayout(new VoyageGrid());
        inPortPanel.setLayout(new PerspectiveRows(true));
        europeanDocksPanel.setLayout(new PerspectiveRows(false));

        JScrollPane outbound = scroll(toAmericaPanel, true, false);
        JScrollPane inbound = scroll(toEuropePanel, true, false);
        JScrollPane berths = scroll(inPortPanel, true, false);
        JScrollPane dockUnits = scroll(europeanDocksPanel, true, false);
        BufferedImage outboundMark = artwork(ICON + "outbound");
        BufferedImage inboundMark = artwork(ICON + "inbound");
        JPanel harbor = new ArtPanel("fill, gap 0, insets 0",
            "[30%,fill][39%,fill][31%,fill]", "[grow,fill]", scene, false) {
            @Override
            public void doLayout() {
                // Leave the distant waterfront clear and follow the sloping quay edge.
                int skyline = Math.round(getHeight() * .15f);
                sceneInsets(outbound, Math.max(skyline, px(46)), px(4));
                sceneInsets(inbound, px(46), px(4));
                sceneInsets(berths, skyline, 0);
                sceneInsets(dockUnits, skyline, Math.round(getWidth() * .055f));
                super.doLayout();
            }

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintLaneMark(g, this, outbound, outboundMark, "outbound");
                paintLaneMark(g, this, inbound, inboundMark, "inbound");
            }
        };
        harbor.setBorder(BorderFactory.createLineBorder(WOOD, px(2)));

        JPanel lanes = transparent("fill, wrap, gap 0 5, insets 6",
            "[grow,fill]", "[grow,fill,sg lane][grow,fill,sg lane]");
        outbound.getViewport().getAccessibleContext().setAccessibleName(
            Messages.message("sailingToAmerica"));
        inbound.getViewport().getAccessibleContext().setAccessibleName(
            Messages.message("sailingToEurope"));
        lanes.add(outbound, "grow, hmin 0");
        lanes.add(inbound, "grow, hmin 0");
        harbor.add(lanes, "grow, wmin 0");

        berths.getViewport().getAccessibleContext().setAccessibleName(Messages.message("inPort"));
        dockUnits.getViewport().getAccessibleContext().setAccessibleName(Messages.message("docks"));
        JPanel anchorage = transparent("fill, insets 6", "[grow,fill]", "[grow,fill]");
        anchorage.add(berths, "grow");
        harbor.add(anchorage, "grow, wmin 0");

        JPanel quay = transparent("fill, wrap, gap 3, insets 6 6 6 14",
            "[grow,fill]", "[grow,fill][]");
        quay.add(dockUnits, "grow");
        quay.add(quayActions, "align right, w pref!, h pref!");
        harbor.add(quay, "grow, wmin 0");
        add(harbor, "grow, hmin " + px(190));

        JPanel cargo = new ArtPanel("", "", "", artwork("image.background.WoodDark"), true);
        cargo.setLayout(new BorderLayout(px(6), 0));
        cargo.setBorder(BorderFactory.createEmptyBorder(px(4), px(9), px(4), px(9)));
        JPanel holdContents = transparent("fillx, wrap, gap 2, insets 0",
            "[grow]", "[][shrink 0]");
        cargoTitle.setForeground(PARCHMENT);
        cargoTitle.setHorizontalAlignment(JLabel.CENTER);
        holdContents.add(cargoTitle, "growx, wmin 0");
        JScrollPane hold = scroll(cargoPanel, true, true);
        BufferedImage compartment = getImageLibrary().getScaledCargoHold(true);
        holdContents.add(hold, "align center, wmin 0, wmax pref, h "
            + compartment.getHeight() + "!");
        JPanel shipControls = new JPanel(new GridBagLayout());
        shipControls.setOpaque(false);
        shipControls.add(shipActions);
        cargoBalance.setOpaque(false);
        cargo.add(cargoBalance, BorderLayout.WEST);
        cargo.add(holdContents, BorderLayout.CENTER);
        cargo.add(shipControls, BorderLayout.EAST);
        add(cargo, "growx");

        JPanel market = new ArtPanel("fillx, wrap, insets 3 9, gap 2",
            "[grow,fill]", "[][shrink 0]", artwork("image.background.WoodDarkest"), true);
        JPanel marketHeader = transparent("fillx, insets 0, gap 6",
            "[][grow,fill][]", "[]");
        JLabel prices = new JLabel(Messages.message("europePanel.market.prices"));
        prices.setForeground(PARCHMENT);
        prices.setToolTipText(prices.getText());
        marketHeader.add(prices, "wmin 0");
        latestTransaction.setText(Messages.message("europePanel.transaction.empty"));
        latestTransaction.setForeground(PARCHMENT);
        latestTransaction.setHorizontalAlignment(JLabel.RIGHT);
        marketHeader.add(latestTransaction, "wmin 0");
        JButton ledger = new FreeColButton(Messages.message("europePanel.transaction.history"));
        decorateButton(ledger, "ledger", true, 21);
        log.setForeground(INK);
        log.setBackground(PARCHMENT);
        log.setFont(prices.getFont());
        log.setBorder(BorderFactory.createEmptyBorder(px(8), px(10), px(8), px(10)));
        JScrollPane historyScroll = new JScrollPane(log);
        historyScroll.setPreferredSize(new Dimension(px(385), px(205)));
        history.add(historyScroll);
        ledger.addActionListener(event -> {
            int x = ledger.getWidth() - history.getPreferredSize().width;
            history.show(ledger, x, -history.getPreferredSize().height);
        });
        marketHeader.add(ledger, "w " + px(34) + "!, h " + px(29) + "!");
        market.add(marketHeader, "growx");
        marketScroll = scroll(marketPanel, false, true);
        market.add(marketScroll, "growx, hmin " + px(50));
        add(market, "growx");
    }

    private void paintLaneMark(Graphics graphics, JPanel harbor, JScrollPane lane,
                               BufferedImage arrow, String text) {
        Rectangle area = SwingUtilities.convertRectangle(lane,
            new Rectangle(0, 0, lane.getWidth(), lane.getHeight()), harbor);
        if (area.width < px(75) || area.height < px(28)) return;

        int width = Math.min(px(238), area.width * 4 / 5);
        int height = Math.min(width * 3 / 10, area.height);
        int x = area.x + px(9);
        JViewport view = lane.getViewport();
        int markY = Math.max(px(4), view.getY() - height);
        int y = area.y + Math.min(markY, area.height - height);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(16, 29, 34, 71));
        g.fillRoundRect(area.x, area.y, area.width - 1, area.height - 1, px(10), px(10));
        g.setColor(new Color(240, 218, 174, 123));
        g.drawRoundRect(area.x, area.y, area.width - 1, area.height - 1, px(10), px(10));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (arrow != null) g.drawImage(arrow, x, y, width, height, null);
        g.setFont(FontLibrary.getMainFont().deriveFont(Font.ITALIC, (float) px(22)));
        FontMetrics metrics = g.getFontMetrics();
        int center = x + width / 2 + ("outbound".equals(text) ? width / 15 : -width / 15);
        int textX = center - metrics.stringWidth(text) / 2;
        int baseline = y + (height + metrics.getAscent() - metrics.getDescent()) / 2;
        g.setColor(new Color(16, 41, 47, 150));
        g.drawString(text, textX, baseline + px(1));
        g.setColor(new Color(236, 229, 200, 202));
        g.drawString(text, textX, baseline);
        g.dispose();
    }

    private JPanel actionRow(JButton... buttons) {
        JPanel row = new JPanel(new GridLayout(1, 0, px(3), 0));
        row.setOpaque(false);
        for (JButton button : buttons) row.add(button);
        return row;
    }

    private void sizeActionRows(int width) {
        if (width == actionButtonWidth) return;
        actionButtonWidth = width;
        for (JPanel row : List.of(quayActions, shipActions)) {
            int count = row.getComponentCount();
            row.setPreferredSize(new Dimension(width * count + px(3) * (count - 1),
                actionButtonHeight));
        }
        cargoBalance.setPreferredSize(new Dimension(shipActions.getPreferredSize().width, 0));
    }

    private int marketRows(int width) {
        return marketPanel.getComponentCount() <= width / px(62) ? 1 : 2;
    }

    @Override
    public void doLayout() {
        if (quayActions != null) {
            int available = getWidth() - getInsets().left - getInsets().right;
            int quayWidth = available * 30 / 100;
            int maxCargoButton = (available - ((EuropeCargoPanel) cargoPanel).holdWidth()
                - px(50)) / 6;
            // Keep the hold centered; narrow screens can scroll it horizontally.
            int width = Math.min((quayWidth - px(32)) / 3, Math.max(px(74), maxCargoButton));
            sizeActionRows(Math.max(1, Math.min(px(134), width)));
        }
        if (marketScroll != null && marketPanel != null) {
            Insets insets = getInsets();
            int available = getWidth() - insets.left - insets.right - px(27);
            int rows = marketRows(available);
            int goods = marketPanel.getComponentCount();
            int minimum = ((goods + rows - 1) / rows) * px(62);
            int scrollbar = minimum > available
                ? marketScroll.getHorizontalScrollBar().getPreferredSize().height : 0;
            int height = px(50) * rows + scrollbar;
            if (marketScrollHeight != height) {
                marketScrollHeight = height;
                marketScroll.setPreferredSize(new Dimension(0, height));
                marketScroll.invalidate();
                invalidate();
            }
        }
        super.doLayout();
    }

    /** Paint artwork without allowing the look and feel to cover the scenery. */
    private static class ArtPanel extends JPanel {
        private final BufferedImage art;
        private final boolean tiled;

        ArtPanel(String layout, String columns, String rows, BufferedImage art, boolean tiled) {
            super(new MigLayout(layout, columns, rows));
            this.art = art;
            this.tiled = tiled;
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            if (art == null) {
                g.setColor(tiled ? WOOD : new Color(0x476d7c));
                g.fillRect(0, 0, getWidth(), getHeight());
            } else if (tiled) {
                for (int y = 0; y < getHeight(); y += art.getHeight()) {
                    for (int x = 0; x < getWidth(); x += art.getWidth()) {
                        g.drawImage(art, x, y, null);
                    }
                }
            } else {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(art, 0, 0, getWidth(), getHeight(), null);
            }
            g.dispose();
        }
    }

    /** Display the first units nearest the player, with additional smaller rows behind. */
    private final class PerspectiveRows extends GridLayout {

        private final boolean ships;
        private final int[] capacities;
        private final double[] scales = { 1.0, .76, .60 };

        PerspectiveRows(boolean ships) {
            this.ships = ships;
            capacities = ships ? new int[] { 3, 5, 8 } : new int[] { 5, 7, 10 };
        }

        private int band(int row) {
            return Math.min(row, capacities.length - 1);
        }

        private int rowSize(int row, int width) {
            int room = Math.max(1, width / px(ships ? 38 : 20));
            return Math.min(capacities[band(row)], room);
        }

        private int rowHeight(int row, int frontHeight) {
            return Math.max(1, (int) Math.round(frontHeight * scales[band(row)]));
        }

        private int totalHeight(int count, int width, int frontHeight) {
            int height = 0;
            for (int row = 0; count > 0; row++) {
                count -= rowSize(row, width);
                height += rowHeight(row, frontHeight);
            }
            return height;
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Dimension view = viewportSize(parent);
            int width = Math.max(view.width, px(ships ? 114 : 100));
            int minimum = px(ships ? 97 : 77);
            return new Dimension(width,
                Math.max(view.height, totalHeight(parent.getComponentCount(), width, minimum)));
        }

        @Override
        public void layoutContainer(Container parent) {
            int width = parent.getWidth();
            int y = parent.getHeight();
            int frontHeight = px(ships ? 142 : 112);
            int count = parent.getComponentCount();
            int idealHeight = totalHeight(count, width, frontHeight);
            if (idealHeight > y) frontHeight = Math.max(1, frontHeight * y / idealHeight);

            Component[] labels = parent.getComponents();
            for (int row = 0, start = 0; start < count; row++) {
                int columns = rowSize(row, width);
                int filled = Math.min(columns, count - start);
                int cellWidth = Math.max(1, Math.min(width / columns,
                    px((int) ((ships ? 170 : 83) * scales[band(row)]))));
                int cellHeight = rowHeight(row, frontHeight);
                y -= cellHeight;

                int x = (width - filled * cellWidth) / 2;
                for (int column = 0; column < filled; column++) {
                    UnitLabel label = (UnitLabel) labels[start + column];
                    styleUnit(label, cellWidth, cellHeight, parent, band(row) == 0 ? 1
                        : band(row) == 1 ? .46 : .1);
                    label.setBounds(x + column * cellWidth, y, cellWidth, cellHeight);
                }
                start += filled;
            }
        }
    }

    /** Pack voyaging ships into compact lanes with a consistent sprite scale. */
    private final class VoyageGrid extends GridLayout {
        private final int cellHeight = px(78);

        private int columns(Container parent, int width) {
            return Math.max(1, Math.min(parent.getComponentCount(), width / px(72)));
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Dimension view = viewportSize(parent);
            int width = Math.max(view.width, px(72));
            int columns = columns(parent, width);
            int rows = (parent.getComponentCount() + columns - 1) / columns;
            return new Dimension(width, Math.max(view.height, rows * cellHeight));
        }

        @Override
        public void layoutContainer(Container parent) {
            int width = parent.getWidth();
            int columns = columns(parent, width);
            int cellWidth = Math.max(1, Math.min(px(88), width / columns));
            Component[] labels = parent.getComponents();
            int rows = (labels.length + columns - 1) / columns;
            int y = Math.max(0, (parent.getHeight() - rows * cellHeight) / 2);
            for (int start = 0; start < labels.length; start += columns) {
                int count = Math.min(columns, labels.length - start);
                int x = Math.max(0, (width - count * cellWidth) / 2);
                for (int col = 0; col < count; col++) {
                    UnitLabel label = (UnitLabel) labels[start + col];
                    styleUnit(label, cellWidth, cellHeight, parent, .73);
                    label.setBounds(x + col * cellWidth, y, cellWidth, cellHeight);
                }
                y += cellHeight;
            }
        }
    }

    private void updateVoyageLabel(UnitLabel label) {
        Unit unit = label.getUnit();
        String time = Messages.message(message("europePanel.voyage.turns")
            .addAmount("%turns%", Math.max(0, unit.getWorkLeft())));
        label.setText(time);
        Location destination = unit.getDestination();
        label.setToolTipText(Messages.message(message("europePanel.voyage.details")
            .addStringTemplate("%ship%", unit.getLabel(Unit.UnitLabelType.NATIONAL))
            .addStringTemplate("%destination%", destination == null
                ? StringTemplate.key("unknown") : destination.getLocationLabelFor(unit.getOwner()))
            .addName("%time%", time)));
    }

    private void styleUnit(UnitLabel label, int width, int height, Container zone, double depth) {
        Unit unit = label.getUnit();
        if (!(label.getUI() instanceof HarborLabelUI)) {
            label.setUI(new HarborLabelUI());
            label.setIgnoreLocation(true);
            label.setOpaque(false);
            label.setForeground(PARCHMENT);
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setHorizontalTextPosition(JLabel.CENTER);
            label.setVerticalTextPosition(JLabel.BOTTOM);
            label.setIconTextGap(px(2));
            label.setBorder(BorderFactory.createEmptyBorder(px(2), px(4), px(2), px(4)));
        }
        if (zone instanceof DestinationPanel) {
            updateVoyageLabel(label);
        } else if (zone == inPortPanel) {
            String name = unit.getName() == null ? Messages.getName(unit.getType()) : unit.getName();
            if (unit.isDamaged()) {
                name = Messages.message(unit.getRepairLabel());
            } else if (unit.getCargoCapacity() > 0) {
                String withCargo = name + " · " + unit.getCargoSpaceTaken()
                    + "/" + unit.getCargoCapacity();
                if (label.getFontMetrics(label.getFont()).stringWidth(withCargo) <= width - px(12)) {
                    name = withCargo;
                }
            }
            label.setText(name);
        } else {
            label.setText(null);
        }
        int spriteHeight = height - px(9)
            - (label.getText() == null ? 0 : label.getFontMetrics(label.getFont()).getHeight());
        double cellScale = .68 + .32 * depth;
        adjustSprite(label, (int) Math.round((width - px(12)) * cellScale),
            (int) Math.round(spriteHeight * cellScale), .83 + .82 * depth);
    }

    private final class HarborLabelUI extends BasicLabelUI {
        @Override
        protected void paintEnabledText(JLabel label, Graphics g, String text, int x, int y) {
            if (text.isEmpty()) return;
            int pad = px(3);
            int width = g.getFontMetrics().stringWidth(text);
            int top = y - g.getFontMetrics().getAscent();
            g.setColor(label == selectedUnitLabel ? WOOD : new Color(44, 36, 27, 214));
            g.fillRoundRect(x - pad, top, width + pad * 2, g.getFontMetrics().getHeight(),
                pad * 2, pad * 2);
            if (label == selectedUnitLabel) {
                g.setColor(BRASS);
                g.drawRoundRect(x - pad, top, width + pad * 2, g.getFontMetrics().getHeight(),
                    pad * 2, pad * 2);
            }
            super.paintEnabledText(label, g, text, x, y);
        }
    }

    /** The transfer handler calls this for visual feedback only. */
    void highlightDrop(Component target, JLabel source) {
        JComponent highlight = null;
        if (source instanceof UnitLabel) {
            if (canReorder(target, source) && target != source) {
                highlight = (JComponent) target;
            }
            if (target instanceof UnitLabel) target = target.getParent();
            Unit unit = ((UnitLabel) source).getUnit();
            if (target instanceof DestinationPanel && target != source.getParent()
                && ((DestinationPanel) target).accepts(unit)) {
                highlight = (JComponent) target;
            }
        } else if (source instanceof GoodsLabel && (target == marketPanel
            || (target instanceof MarketLabel && target.getParent() == marketPanel))) {
            highlight = marketPanel;
        } else if (source instanceof MarketLabel) {
            GoodsType goods = ((MarketLabel) source).getType();
            if (target instanceof GoodsLabel && target.getParent() == cargoPanel) {
                target = cargoPanel;
            }
            if (target == cargoPanel && cargoPanel.getCarrier() != null
                && cargoPanel.getCarrier().getLoadableAmount(goods) > 0) {
                highlight = cargoPanel;
            } else if (target instanceof UnitLabel && target.getParent() == inPortPanel
                && ((UnitLabel) target).getUnit().getLoadableAmount(goods) > 0) {
                highlight = (JComponent) target;
            }
        }
        if (highlightedDropTarget != highlight) {
            highlightedDropTarget = highlight;
            repaint();
        }
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        JComponent target = highlightedDropTarget;
        if (target == null || target.getParent() == null
            || !SwingUtilities.isDescendingFrom(target, this)) return;
        var bounds = SwingUtilities.convertRectangle(target, target.getVisibleRect(), this);
        graphics.setColor(BRASS);
        for (int inset = 0; inset < px(2); inset++) {
            graphics.drawRoundRect(bounds.x + inset, bounds.y + inset,
                bounds.width - 1 - inset * 2, bounds.height - 1 - inset * 2, px(6), px(6));
        }
    }

    private void adjustSprite(UnitLabel label, int width, int height, double scale) {
        var images = getImageLibrary();
        BufferedImage base = images.getScaledUnitImage(label.getUnit());
        int maxWidth = Math.max(1, Math.min(width, (int) Math.round(base.getWidth() * scale)));
        int maxHeight = Math.max(1, Math.min(height, (int) Math.round(base.getHeight() * scale)));
        BufferedImage sprite = maxWidth > base.getWidth() && maxHeight > base.getHeight()
            ? images.getScaledUnitImage(label.getUnit(), 1.75f) : base;
        Dimension target = new Dimension(maxWidth, maxHeight);
        if (!target.equals(label.getClientProperty("europe.spriteSize"))
            || label.getClientProperty("europe.spriteSource") != sprite
            || label.getIcon() != label.getClientProperty("europe.spriteIcon")) {
            ImageIcon icon = fitIcon(sprite, maxWidth, maxHeight);
            label.putClientProperty("europe.spriteSize", target);
            label.putClientProperty("europe.spriteSource", sprite);
            label.putClientProperty("europe.spriteIcon", icon);
            label.setIcon(icon);
        }
    }

    private final class EuropeCargoPanel extends CargoPanel {
        private final BufferedImage compartment = getImageLibrary().getScaledCargoHold(true);
        private int rows = 1;

        EuropeCargoPanel(FreeColClient client) {
            super(client, false, true);
            setLayout(null);
        }

        @Override
        protected int getCargoHoldGap() {
            return px(5);
        }

        private int holdWidth() {
            return compartment.getWidth() * CARGO_HOLDS_PER_ROW
                + getCargoHoldGap() * (CARGO_HOLDS_PER_ROW - 1);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(holdWidth(),
                compartment.getHeight() * rows + getCargoHoldGap() * (rows - 1));
        }

        @Override
        public void doLayout() {
            int gap = getCargoHoldGap();
            int dx = compartment.getWidth() + gap;
            int dy = compartment.getHeight() + gap;
            int nextHold = 0;
            int inset = px(7);
            for (Component component : getComponents()) {
                int column = nextHold % CARGO_HOLDS_PER_ROW;
                int row = nextHold / CARGO_HOLDS_PER_ROW;
                int width = compartment.getWidth() - 2 * inset;
                int height = compartment.getHeight() - 2 * inset;
                JLabel label = (JLabel) component;
                label.setHorizontalAlignment(JLabel.CENTER);
                label.setVerticalAlignment(JLabel.CENTER);
                if (label instanceof UnitLabel) {
                    UnitLabel unit = (UnitLabel) label;
                    unit.setIgnoreLocation(true);
                    adjustSprite(unit, width, height, 1);
                }
                label.setBorder(null);
                label.setBounds(column * dx + inset, row * dy + inset, width, height);
                nextHold += cargoSpaces(label);
            }
        }

        private int cargoSpaces(JLabel label) {
            return Math.max(1, label instanceof UnitLabel
                ? ((UnitLabel) label).getUnit().getSpaceTaken()
                : ((GoodsLabel) label).getGoods().getSpaceTaken());
        }

        @Override
        public void update() {
            super.update();
            Unit carrier = getCarrier();
            int capacity = carrier == null ? 0 : carrier.getCargoCapacity();
            int occupied = Arrays.stream(getComponents())
                .mapToInt(component -> cargoSpaces((JLabel) component)).sum();
            int holds = Math.max(capacity, occupied);
            rows = Math.max(1, (holds + CARGO_HOLDS_PER_ROW - 1) / CARGO_HOLDS_PER_ROW);
            JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
            if (scroll != null) {
                int width = holdWidth();
                if (rows > 1) width += scroll.getVerticalScrollBar().getPreferredSize().width;
                scroll.setPreferredSize(new Dimension(width, compartment.getHeight()));
            }
            updateCargoTitle();
        }
    }

    /**
     * Initialize this EuropePanel.
     *
     * @param europe The {@code Europe} this panel should display.
     */
    private void initialize(Europe europe) {
        // Initialize the subpanels.
        toAmericaPanel.initialize(europe.getGame().getMap());
        toEuropePanel.initialize(europe);
        // Initialize cargoPanel *before* inPortPanel calls setSelectedUnit().
        cargoPanel.initialize();
        inPortPanel.initialize();
        marketPanel.initialize();
        europeanDocksPanel.initialize();
        log.initialize();
        europe.addPropertyChangeListener(harborChange);
    }

    /**
     * Cleans up this EuropePanel.
     */
    private void cleanup() {
        if (cleanedUp) return;
        cleanedUp = true;
        history.setVisible(false);
        europe.removePropertyChangeListener(harborChange);
        log.cleanup();
        europeanDocksPanel.cleanup();
        marketPanel.cleanup();
        inPortPanel.cleanup();
        cargoPanel.cleanup();
        toEuropePanel.cleanup();
        toAmericaPanel.cleanup();
    }

    /**
     * What to do when requesting focus.
     */
    @Override
    public void requestFocus() {
        exitButton.requestFocus();
    }

    /**
     * Refreshes this panel.
     */
    public void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refresh);
            return;
        }
        if (cleanedUp) return;
        Player player = getMyPlayer();
        funds.setText(Messages.message(message("europePanel.gold")
            .addAmount("%gold%", player.getGold())));
        tax.setText(Messages.message(message("europePanel.tax")
            .addAmount("%tax%", player.getTax())));
        toAmericaPanel.refreshVoyages();
        toEuropePanel.refreshVoyages();
        marketPanel.refreshPrices();
        updateCargoTitle();
        repaint();
    }

    private void updateCargoTitle() {
        Unit unit = getSelectedUnit();
        if (unit == null || !unit.isInEurope()) {
            cargoTitle.setText(Messages.message("europePanel.cargo.empty"));
        } else {
            cargoTitle.setText(Messages.message(message("europePanel.cargo.capacity")
                .addName("%ship%", unit.getName() == null
                    ? Messages.getName(unit.getType())
                    : unit.getName() + " (" + Messages.getName(unit.getType()) + ")")
                .addAmount("%used%", unit.getCargoSpaceTaken())
                .addAmount("%capacity%", unit.getCargoCapacity())));
        }
        cargoTitle.setToolTipText(cargoTitle.getText());
        boolean inPort = unit != null && unit.isInEurope();
        unloadButton.setEnabled(inPort && unit.isCarrier() && unit.hasCargo());
        sailButton.setEnabled(inPort && toAmericaPanel.accepts(unit));
        loadPassengersButton.setEnabled(inPort && unit.canCarryUnits()
            && Arrays.stream(europeanDocksPanel.getComponents())
                .map(component -> ((UnitLabel) component).getUnit())
                .anyMatch(passenger -> canBoard(unit, passenger)));
    }

    /**
     * Selects a unit that is located somewhere on this panel.
     *
     * @param unitLabel The {@code UnitLabel} for the unit that
     *     is being selected.
     */
    @Override
    public void setSelectedUnitLabel(UnitLabel unitLabel) {
        if (selectedUnitLabel != unitLabel) {
            if (selectedUnitLabel != null) {
                selectedUnitLabel.setSelected(false);
            }
            selectedUnitLabel = unitLabel;
            if (unitLabel == null) {
                cargoPanel.setCarrier(null);
            } else {
                cargoPanel.setCarrier(unitLabel.getUnit().isCarrier() ? unitLabel.getUnit() : null);
                unitLabel.setSelected(true);
                if (isShowing()) SwingUtilities.invokeLater(() -> {
                    if (unitLabel == selectedUnitLabel) unitLabel.scrollRectToVisible(
                        new java.awt.Rectangle(0, 0, unitLabel.getWidth(), unitLabel.getHeight()));
                });
            }
        }
        updateCargoTitle();
        inPortPanel.revalidate();
        inPortPanel.repaint();
    }

    /**
     * Exits this EuropePanel.
     */
    private void exitAction() {
        cleanup();
        getGUI().removeComponent(this);
        igc().nextModelMessage();
    }

    /**
     * Unload the contents of the currently selected carrier.
     */
    private void unloadAction() {
        final Player player = getMyPlayer();
        Unit unit = getSelectedUnit();
        if (unit != null && unit.isCarrier()) {
            for (Goods g : unit.getCompactGoodsList()) {
                if (player.canTrade(g.getType())) {
                    igc().sellGoods(g);
                } else {
                    igc().payArrears(g.getType());
                }
            }
            for (Unit u : unit.getUnitList()) {
                igc().leaveShip(u);
            }
            cargoPanel.update();
            europeanDocksPanel.update();
        }
        requestFocus();
    }

    private boolean canBoard(Unit ship, Unit passenger) {
        return !passenger.isCarrier() && passenger.getLocation() == europe && ship.canAddPart(passenger);
    }

    private void loadPassengersAction() {
        Unit ship = getSelectedUnit();
        if (ship == null || ship.getLocation() != europe || !ship.canCarryUnits()) return;

        // Snapshot front-to-back, since embarking refreshes the dock labels.
        for (Component component : europeanDocksPanel.getComponents()) {
            if (!ship.hasSpaceLeft()) break;
            Unit passenger = ((UnitLabel) component).getUnit();
            if (canBoard(ship, passenger) && !igc().boardShip(passenger, ship)) break;
        }
        europeanDocksPanel.update();
        cargoPanel.update();
        requestFocus();
    }

    /**
     * A unit sets sail for the new world.
     */
    private void sailAction() {
        Unit unit = getSelectedUnit();
        if (unit != null && toAmericaPanel.accepts(unit)) {
            toAmericaPanel.add(getSelectedUnitLabel(), true);
        }
        requestFocus();
    }


    // Interface PortPanel

    /**
     * Get the units in Europe.
     *
     * @return A list of units in Europe.
     */
    @Override
    public List<Unit> getUnitList() {
        return europe.getUnitList();
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        cleanup();
        super.removeNotify();

        removeAll();
        toAmericaPanel = null;
        toEuropePanel = null;
        europeanDocksPanel = null;
        marketPanel = null;
        log = null;
        exitButton = trainButton = purchaseButton = recruitButton
            = unloadButton = sailButton = loadPassengersButton = null;
    }
}
