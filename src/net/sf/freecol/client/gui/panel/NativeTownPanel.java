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

package net.sf.freecol.client.gui.panel;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicPanelUI;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.MoodBead;
import net.sf.freecol.client.gui.label.GoodsLabel;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.mapviewer.TileViewer;
import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.networking.NativeOrderMessage.Order;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;
import net.sf.freecol.server.ai.NativeAIPlayer;


/**
 * The town screen of a native settlement, after the colony panel
 * (2026-12-26, a first draft with placeholder pictures).
 *
 * Natives have no buildings, so the land they work takes that place.
 * Under it stand the inhabitants, the wall with the braves who are out,
 * and the store.  To look at only, by whoever has a missionary there
 * ({@link net.sf.freecol.client.control.InGameController#viewNativeTown}),
 * and by all in the debug mode
 * ({@link net.sf.freecol.common.debug.DebugUtils#showNativeTown}).
 *
 * Who plays the nation gives the orders here (2026-12-31): what goes
 * first, who works where, who goes out through the gate and with what.
 * Drag somebody to a tile, to the gate or back into the row, and goods
 * to somebody at the gate; or click with the right button for the same.
 */
public final class NativeTownPanel extends FreeColPanel {

    /** The strip with the wall and under it the braves who are out. */
    private static final int WALL_STRIP = 128, WALL_HEIGHT = 96,
        WALL_FOOT = 60;

    /** The land is always shown two tiles wide, the reach of a city. */
    private static final int REACH = 2, SIDE = 2 * REACH + 1;

    /** How far people go to live elsewhere. */
    private static final int FAR = 15;

    private static final Color INK = new Color(235, 222, 192),
        LINE = new Color(104, 79, 45),
        GOLD = new Color(235, 211, 142), NO_COLOR = new Color(0, 0, 0, 0);

    private final IndianSettlement settlement;
    private final boolean ours;
    private List<Unit> away;
    private NativeWork work;
    private LandPanel landPanel;
    private JPanel residentRow;

    /** What is dragged, a Unit or a GoodsType, with its picture. */
    private Object dragged = null;
    private Image dragImage = null;
    private Point dragPoint = null;

    /** The inhabitant picked, on the land and in the row. */
    private Unit selected = null;


    /**
     * Create the town screen.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param settlement The {@code IndianSettlement} with its goods and
     *     units: that of the server, or a copy sent by it.
     * @param away The braves of the settlement who are out.
     */
    public NativeTownPanel(FreeColClient freeColClient,
                           IndianSettlement settlement, List<Unit> away) {
        super(freeColClient, null,
              new MigLayout("fill, wrap 2, insets 0, gap 0 0",
                            "[fill, grow][" + freeColClient.getGUI()
                                .getFixedImageLibrary().scaleInt(380) + "!, fill]",
                            "[fill, grow][][]"));
        this.settlement = settlement;
        this.ours = settlement.getGame() == getGame()
            && getMyPlayer().owns(settlement);
        this.away = away;
        this.editable = false;
        setBorder(FreeColImageBorder.innerColonyPanelBorder);
        build();

        setEscapeAction(new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent ae) {
                    okButton.doClick();
                }
            });
        getGUI().restoreSavedSize(this,
            getImageLibrary().scale(new Dimension(1280, 700)));
    }

    /** Put everything in its place. */
    private void build() {
        final ImageLibrary lib = getImageLibrary();
        this.work = this.settlement.getWork();

        this.landPanel = new LandPanel();
        this.residentRow = new WoodPanel("WoodDarkest",
            new FlowLayout(FlowLayout.LEADING, 6, 2));
        this.residentRow.setName("nativeTownResidents");
        updateResidents();
        JScrollPane residents = strip(this.residentRow);
        residents.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
        final Dimension row = new Dimension(1, lib.scaleInt(92));
        residents.setPreferredSize(row);
        residents.setMinimumSize(row);
        JPanel field = new WoodPanel("WoodLightest", new BorderLayout());
        field.setBorder(FreeColImageBorder.woodenPanelBorder);
        field.add(this.landPanel, BorderLayout.CENTER);
        field.add(residents, BorderLayout.SOUTH);
        add(field, "grow");
        JPanel side = new JPanel(new MigLayout("fill, wrap 1, insets 0, gap 0",
                                               "[fill, grow]", "[fill, grow][]"));
        side.setOpaque(false);
        if (this.ours) { // Everything they think, and the orders
            JScrollPane info = new JScrollPane(createInfo(),
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            info.setBorder(null);
            info.getVerticalScrollBar().setUnitIncrement(16);
            side.add(info, "hmin 0");
            side.add(createOrders());
        } else {
            side.add(createInfo());
        }
        if (settlement.getMissionary() != null && !this.ours) {
            side.add(createMission());
        }
        add(side, "span 1 2, grow");

        add(new WallPanel(), "grow, height " + lib.scaleInt(WALL_STRIP) + "!");

        add(createStore(), "span, split 2, growx, height "
            + lib.scaleInt(64) + "!");
        okButton.setText(Messages.message("close"));
        add(okButton, "height " + lib.scaleInt(48) + "!");
    }

    /** Show how it is after an order, or close if there is nothing left. */
    private void rebuild() {
        if (this.settlement.isDisposed()) {
            okButton.doClick();
            return;
        }
        this.away = this.settlement.getAwayUnits();
        for (Unit u : atGate()) if (!this.away.contains(u)) this.away.add(u);
        this.settlement.resetWork();
        if (this.selected != null
            && this.selected.getLocation() != this.settlement) this.selected = null;
        removeAll();
        build();
        revalidate();
        repaint();
    }


    // The orders of who plays this nation

    /** Our people who stand at the gate. */
    private List<Unit> atGate() {
        final List<Unit> ret = new ArrayList<>();
        for (Unit u : this.settlement.getTile().getUnitList()) {
            if (getMyPlayer().owns(u) && !u.isMigrant()) ret.add(u);
        }
        return ret;
    }

    private void order(Order order, Unit unit, Tile tile, String value) {
        igc().nativeOrder(order, this.settlement, unit, tile, value);
        rebuild();
    }

    private static JMenuItem item(JComponent menu, String text, Runnable action) {
        final JMenuItem ret = new JMenuItem(text);
        ret.setEnabled(action != null);
        if (action != null) ret.addActionListener(ae -> action.run());
        menu.add(ret);
        return ret;
    }

    /** How somebody could go out: a line for every way to be armed. */
    private JPopupMenu goOutMenu(Unit unit) {
        final JPopupMenu menu = new JPopupMenu();
        final boolean can = this.settlement.getUnitCount() > 1;
        item(menu, text("out"), (can) ? () -> order(Order.GO_OUT, unit, null, null)
            : null);
        for (Role role : this.settlement.getSpecification().getRolesList()) {
            if (!role.isOffensive() || !unit.roleIsAvailable(role)) continue;
            boolean there = can;
            final StringBuilder sb = new StringBuilder(text("out." + role.getSuffix()));
            String sep = " (";
            for (AbstractGoods ag : role.getRequiredGoodsList()) {
                final int have = this.settlement.getGoodsCount(ag.getType());
                there &= have >= ag.getAmount();
                sb.append(sep).append(Messages.getName(ag.getType())).append(' ')
                    .append(ag.getAmount()).append('/').append(have);
                sep = ", ";
            }
            if (!" (".equals(sep)) sb.append(')');
            item(menu, sb.toString(), (there)
                ? () -> order(Order.GO_OUT, unit, null, role.getId()) : null);
        }
        if (!can) item(menu, text("lastOne"), null);
        if (this.settlement.getFixedWork(unit) != null) {
            menu.addSeparator();
            item(menu, text("free.work"), () -> order(Order.WORK, unit, null, null));
        }
        return menu;
    }

    /** What somebody who is out could do. */
    private JPopupMenu gateMenu(Unit unit) {
        final JPopupMenu menu = new JPopupMenu();
        if (unit.isMigrant() || !unit.hasTile()) {
            item(menu, text("migrant"), null);
            return menu;
        }
        item(menu, text("select"), () -> {
                okButton.doClick();
                getGUI().changeView(unit, true);
            });
        if (unit.getLocation() != this.settlement.getTile()) return menu;
        item(menu, text("in"), () -> order(Order.GO_IN, unit, null, null));
        if (unit.hasGoodsCargo()) {
            item(menu, text("unload"), () -> order(Order.UNLOAD, unit, null, null));
        }
        boolean first = true;
        for (GoodsType gt : this.settlement.getSpecification()
                 .getStorableGoodsTypeList()) {
            final int n = loadable(unit, gt);
            if (n <= 0) continue;
            if (first) menu.addSeparator();
            first = false;
            item(menu, Messages.message(StringTemplate
                    .template("nativeTownPanel.load")
                    .addStringTemplate("%goods%", new AbstractGoods(gt, n).getLabel())),
                () -> load(unit, gt)).setIcon(new ImageIcon(getImageLibrary()
                        .getSmallGoodsTypeImage(gt)));
        }
        return menu;
    }

    private int loadable(Unit unit, GoodsType gt) {
        return Math.min(this.settlement.getGoodsCount(gt),
                        unit.getLoadableAmount(gt));
    }

    private void load(Unit unit, GoodsType gt) {
        final int n = loadable(unit, gt);
        if (n > 0) order(Order.LOAD, unit, null, gt.getId() + " " + n);
    }

    /** Send a group away, or everybody: first where to. */
    private void choosePlace(boolean all) {
        final IndianSettlement is = this.settlement;
        final int home = is.getUnitCount();
        final Integer number;
        if (all) {
            number = home;
        } else if (home < 3) {
            getGUI().showInformationPanel(is, StringTemplate
                .template("nativeTownPanel.tooFewHere"));
            return;
        } else {
            final List<ChoiceItem<Integer>> choices = new ArrayList<>();
            for (int i = 2; i < home; i++) {
                choices.add(new ChoiceItem<>(Messages.message(StringTemplate
                            .template("nativeTownPanel.group")
                            .addAmount("%number%", i)), i));
            }
            number = getGUI().getChoice(is.getTile(), StringTemplate
                .template("nativeTownPanel.howMany")
                .addName("%settlement%", is.getName()), is, "cancel", choices);
        }
        if (number == null) return;
        final Player player = getMyPlayer();
        final Set<Tile> good = new HashSet<>();
        for (Tile t : is.getTile().getSurroundingTiles(1, FAR)) {
            if (is.getTile().isConnectedTo(t) && IndianSettlement
                .canFoundAt(player, t, (all) ? is : null)) good.add(t);
        }
        if (good.isEmpty()) {
            getGUI().showInformationPanel(is, StringTemplate
                .template("nativeTownPanel.noPlace"));
            return;
        }
        okButton.doClick();
        getGUI().chooseTile(good, StringTemplate.template("nativeTownPanel."
                + ((all) ? "whereAll" : "where")), tile -> {
                if (is.isDisposed()) return;
                if (all) {
                    igc().nativeOrder(Order.MOVE, is, null, tile, null);
                    return;
                }
                final String name = getGUI().getNewColonyName(player, tile);
                if (name != null) {
                    igc().nativeOrder(Order.SEND, is, null, tile,
                                      number + " " + name);
                }
            });
    }

    /** The order of the work, and what to do with the settlement. */
    private JPanel createOrders() {
        final JPanel panel = darkPanel("nativeTownOrders");
        panel.add(heading("focus"), "span");
        final JPanel row = new JPanel(new MigLayout("insets 0, fillx, gapx 6",
                                                    "[grow, fill, sg]"));
        row.setOpaque(false);
        final NativeWork.Focus now = this.settlement.getWorkFocus();
        for (NativeWork.Focus f : NativeWork.Focus.values()) {
            if (f == NativeWork.Focus.NONE) continue;
            final boolean on = f == now;
            final JButton b = button("focus." + f.toString().toLowerCase(Locale.US),
                () -> order(Order.FOCUS, null, null, ((on)
                        ? NativeWork.Focus.NONE : f).toString()));
            b.setEnabled(on || this.work.canFocus(f));
            if (on) {
                b.setForeground(GOLD);
                b.setBorder(BorderFactory.createLineBorder(GOLD, 2));
            }
            row.add(b);
        }
        panel.add(row, "span, growx, wmin 0");
        panel.add(heading("orders"), "span");
        panel.add(button("send", () -> choosePlace(false)), "span, growx, wmin 0");
        panel.add(button("move", () -> {
                    if (getGUI().confirm(this.settlement.getTile(), StringTemplate
                            .template("nativeTownPanel.move.confirm")
                            .addName("%settlement%", this.settlement.getName()),
                            this.settlement, "yes", "cancel")) choosePlace(true);
                }), "span, growx, wmin 0");
        if (this.settlement.getMissionary() != null) {
            panel.add(button("expel", () -> {
                        if (getGUI().confirm(this.settlement.getTile(), StringTemplate
                                .template("nativeTownPanel.expel.confirm")
                                .addStringTemplate("%nation%", this.settlement
                                    .getMissionary().getOwner().getCountryLabel()),
                                this.settlement, "yes", "cancel")) {
                            order(Order.EXPEL, null, null, null);
                        }
                    }), "span, growx, wmin 0");
        }
        return panel;
    }

    private JButton button(String key, Runnable action) {
        final JButton ret = new FreeColButton(text(key));
        ret.setName("nativeTown." + key);
        ret.addActionListener(ae -> action.run());
        ret.setToolTipText(Messages.message("nativeTownPanel." + key
                + ".shortDescription"));
        return ret;
    }

    private JLabel heading(String key) {
        final JLabel ret = plain(text(key));
        ret.setForeground(GOLD);
        ret.setFont(getImageLibrary().getScaledFont("normal-bold-small", null));
        return ret;
    }

    /** Let something be dragged, or show its menu with the right button. */
    private void draggable(JComponent from, Function<MouseEvent, Object> what) {
        if (!this.ours) return;
        final MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    final Object o = what.apply(e);
                    if (o == null) return;
                    if (SwingUtilities.isRightMouseButton(e)) {
                        if (!(o instanceof Unit)) return;
                        final Unit u = (Unit)o;
                        ((u.getLocation() == settlement) ? goOutMenu(u)
                            : gateMenu(u)).show(e.getComponent(), e.getX(), e.getY());
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        dragged = o;
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragged == null) return;
                    if (dragImage == null) {
                        dragImage = (dragged instanceof Unit)
                            ? atHome(getImageLibrary(), (Unit)dragged)
                            : getImageLibrary().getScaledGoodsTypeImage(
                                (GoodsType)dragged);
                    }
                    dragPoint = SwingUtilities.convertPoint(e.getComponent(),
                        e.getPoint(), NativeTownPanel.this);
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    final Object o = dragged;
                    final boolean moved = dragImage != null;
                    dragged = null;
                    dragImage = null;
                    if (o == null || !moved) return;
                    repaint();
                    drop(o, SwingUtilities.convertPoint(e.getComponent(),
                            e.getPoint(), NativeTownPanel.this));
                }
            };
        from.addMouseListener(adapter);
        from.addMouseMotionListener(adapter);
    }

    /** Something is let go somewhere. */
    private void drop(Object what, Point where) {
        final Component on = SwingUtilities.getDeepestComponentAt(this,
            where.x, where.y);
        if (on == null) return;
        final WallPanel wall = (on instanceof WallPanel) ? (WallPanel)on
            : (WallPanel)SwingUtilities.getAncestorOfClass(WallPanel.class, on);
        if (what instanceof GoodsType) {
            if (on instanceof UnitLabel) {
                final Unit u = ((UnitLabel)on).getUnit();
                if (atGate().contains(u)) load(u, (GoodsType)what);
            }
            return;
        }
        final Unit unit = (Unit)what;
        final boolean home = unit.getLocation() == this.settlement;
        if (wall != null) {
            if (home) goOutMenu(unit).show(this, where.x, where.y);
        } else if (!home) {
            if (atGate().contains(unit)) order(Order.GO_IN, unit, null, null);
        } else if (on == this.landPanel) {
            final Tile tile = this.landPanel.tileAt(SwingUtilities
                .convertPoint(this, where, this.landPanel));
            if (tile != null && NativeWork.canWork(this.settlement, tile)) {
                order(Order.WORK, unit, tile, null);
            }
        } else if (this.settlement.getFixedWork(unit) != null
            && SwingUtilities.isDescendingFrom(on, this.residentRow)) {
            order(Order.WORK, unit, null, null);
        }
    }

    @Override
    protected void paintChildren(Graphics g) {
        super.paintChildren(g);
        if (this.dragImage == null || this.dragPoint == null) return;
        g.drawImage(this.dragImage,
            this.dragPoint.x - this.dragImage.getWidth(null) / 2,
            this.dragPoint.y - this.dragImage.getHeight(null) / 2, null);
    }


    /** @return The {@code IndianSettlement} shown. */
    public IndianSettlement getSettlement() {
        return this.settlement;
    }

    private static JScrollPane strip(JComponent c) {
        JScrollPane scroll = new JScrollPane(c,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        return scroll;
    }

    private static String text(String key) {
        return Messages.message("nativeTownPanel." + key);
    }

    /**
     * The picture of an inhabitant at home: without arms or horse,
     * whatever they carry on the road.
     */
    private static BufferedImage atHome(ImageLibrary lib, Unit unit) {
        final UnitType type = unit.getType();
        return lib.getSmallUnitTypeImage(type, unit.getOwner(), false);
    }

    private String describe(NativeWork.Job job) {
        return Messages.message(job.getUnit().getType().getNameKey()) + ": "
            + ((job.getGoods() == null) ? text("rest")
                : Messages.message(job.getGoods().getLabel()));
    }

    private void select(Unit unit) {
        this.selected = (this.selected == unit) ? null : unit;
        for (int i = 0; i < this.residentRow.getComponentCount(); i++) {
            // The labels stay, one of them may be dragged now
            ((JComponent)this.residentRow.getComponent(i)).setBorder(
                BorderFactory.createLineBorder((this.work.getJobs().get(i)
                        .getUnit() == this.selected) ? GOLD : NO_COLOR, 2));
        }
        this.landPanel.repaint();
    }

    /** The inhabitants, each with what they gather. */
    private void updateResidents() {
        final ImageLibrary lib = getImageLibrary();
        this.residentRow.removeAll();
        for (NativeWork.Job job : this.work.getJobs()) {
            final AbstractGoods goods = job.getGoods();
            JLabel does = (goods == null) ? plain(text("resting"))
                : amount(goods);
            does.setFont(lib.getScaledFont("normal-bold-small", null));
            does.setHorizontalAlignment(JLabel.CENTER);
            JLabel person = new JLabel(new ImageIcon(atHome(lib, job.getUnit())));
            JPanel label = new JPanel(new BorderLayout());
            label.setOpaque(false);
            label.setName("nativeTownResident");
            label.add(person, BorderLayout.CENTER);
            label.add(does, BorderLayout.SOUTH);
            final boolean fixed = this.settlement
                .getFixedWork(job.getUnit()) != null;
            if (fixed) does.setForeground(GOLD);
            label.setToolTipText(describe(job)
                + ((!this.ours) ? "" : " - " + text((fixed) ? "fixed" : "drag")));
            label.setBorder(BorderFactory.createLineBorder(
                (job.getUnit() == this.selected) ? GOLD : NO_COLOR, 2));
            label.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        select(job.getUnit());
                    }
                });
            draggable(label, e -> job.getUnit());
            this.residentRow.add(label);
        }
        this.residentRow.revalidate();
        this.residentRow.repaint();
    }

    /** The store: every kind of goods has its place, as in a colony. */
    private JComponent createStore() {
        final ImageLibrary lib = getImageLibrary();
        JPanel store = new MigPanel("WarehousePanelUI",
            new MigLayout("insets 0, gap 0", "", "[fill]"));
        final int slot = lib.scaleInt(52);
        for (GoodsType gt : this.settlement.getSpecification()
                 .getStorableGoodsTypeList()) {
            final int count = this.settlement.getGoodsCount(gt);
            GoodsLabel label = new GoodsLabel(getFreeColClient(),
                new Goods(this.settlement.getGame(), this.settlement, gt, count),
                true);
            label.setHorizontalTextPosition(JLabel.CENTER);
            label.setVerticalTextPosition(JLabel.BOTTOM);
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setIconTextGap(1);
            label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(103, 78, 44)),
                BorderFactory.createEmptyBorder(2, 4, 2, 4)));
            if (count == 0) label.setIcon(label.getDisabledIcon());
            label.setToolTipText(label.getToolTipText() + " (" + count + "/"
                + ((gt.limitIgnored()) ? "-"
                    : String.valueOf(this.settlement.getGoodsCapacity())) + ")");
            if (count > 0) draggable(label, e -> gt);
            store.add(label, "width " + slot + "!, growy");
        }
        JScrollPane scroll = strip(store);
        scroll.setBorder(FreeColImageBorder.colonyWarehouseBorder);
        return scroll;
    }

    /** A dark panel to read on, as beside the colony. */
    private static JPanel darkPanel(String name) {
        return darkPanel(name, new MigLayout(
                "fillx, wrap 2, insets 14, gapy 7", "[][right, grow]"));
    }

    /**
     * A dark panel to read on, also for others that show natives.
     *
     * @param name The name of the panel.
     * @param layout The {@code LayoutManager} for it.
     * @return The panel.
     */
    public static JPanel darkPanel(String name, LayoutManager layout) {
        JPanel panel = new JPanel(layout) {
                @Override
                protected void paintComponent(Graphics g) {
                    ImageUtils.drawTiledImage(ImageLibrary.getUnscaledImage(
                            "image.background.WoodDark"), g, this, null);
                    Color shade = ImageLibrary.getColor("color.palette.BrownDarkest");
                    g.setColor(new Color(shade.getRed(), shade.getGreen(),
                                         shade.getBlue(), 190));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
            };
        panel.setBorder(FreeColImageBorder.woodenPanelBorder);
        panel.setName(name);
        return panel;
    }

    /** What the missionary does here. */
    private JPanel createMission() {
        final ImageLibrary lib = getImageLibrary();
        final IndianSettlement is = this.settlement;
        final Unit missionary = is.getMissionary();
        final Player owner = missionary.getOwner();
        final Color warning = ImageLibrary.getColor("color.palette.RedMuted");
        JPanel panel = darkPanel("nativeTownMission");

        JLabel title = plain(text("mission"));
        title.setForeground(GOLD);
        title.setFont(lib.getScaledFont("normal-bold-small", null));
        panel.add(title, "span");
        JLabel who = plain(Messages.message(
                missionary.getLabel(Unit.UnitLabelType.NATIONAL)));
        who.setIcon(new ImageIcon(lib.getSmallUnitImage(missionary)));
        who.setIconTextGap(lib.scaleInt(8));
        panel.add(who, "span, wmin 0");

        final int threshold = is.getConvertThreshold(),
            progress = Math.max(0, Math.min(threshold, is.getConvertProgress()));
        panel.add(plain(text("convert")));
        panel.add(new ConvertBar(progress, threshold), "growx, wmin 0, height "
            + lib.scaleInt(18) + "!");

        final Settlement colony = is.getConvertDestination();
        final int turns = is.getTurnsToConvert();
        final JLabel when;
        if (colony == null) {
            when = plain(Messages.message(StringTemplate
                    .template("nativeTownPanel.noColony")
                    .addAmount("%number%", IndianSettlement.MAX_CONVERT_DISTANCE)));
        } else if (!is.canSpareConvert()) {
            when = plain(text("tooFew"));
        } else if (turns < 0) {
            when = plain(text("noProgress"));
        } else {
            when = plain(Messages.message(StringTemplate
                    .template("nativeTownPanel.turns")
                    .addAmount("%number%", turns)));
        }
        if (colony == null || !is.canSpareConvert() || turns < 0) {
            when.setForeground(warning);
        }
        line(panel, "expected", when);
        if (colony != null) line(panel, "goesTo", plain(colony.getName()));
        final Tension tension = is.getAlarm(owner);
        if (owner != viewer() && tension != null) {
            line(panel, "moodOwner",
                 MoodBead.decorate(plain(""), lib, tension, true));
        }
        return panel;
    }

    /** This player in the game the settlement is of, perhaps the server's. */
    private Player viewer() {
        return this.settlement.getGame().getFreeColGameObject(
            getMyPlayer().getId(), Player.class);
    }

    /** What there is to know of the settlement. */
    private JPanel createInfo() {
        final ImageLibrary lib = getImageLibrary();
        final IndianSettlement is = this.settlement;
        final Player owner = is.getOwner();
        final Player viewer = viewer();
        JPanel panel = darkPanel("nativeTownInfo");

        JLabel name = new JLabel(is.getName());
        name.setFont(FontLibrary.getScaledFont("header-plain-large", is.getName()));
        panel.add(new FreeColScrollLabel(name, "regular", lib.scaleInt(52),
                lib.scaleInt(120)), "span, center, wmax 100%");
        panel.add(plain(Messages.message(StringTemplate
                    .template((is.isCapital())
                        ? "indianSettlementPanel.indianCapitalSized"
                        : "indianSettlementPanel.indianSettlementSized")
                    .addStringTemplate("%nation%", owner.getNationLabel())
                    .add("%size%", is.getSizeNameKey()))), "span, center");

        if (is.isCapital()) {
            panel.add(plain(Messages.message(owner.getChiefLabel())), "span, center");
        }

        line(panel, "people", plain(Messages.message(StringTemplate
                    .template("nativeTownPanel.peopleCount")
                    .addAmount("%number%", is.getOwnedUnitList().size())
                    .addAmount("%away%", this.away.size()))));
        if (this.ours && !is.hasRoomFor(1)) {
            final JLabel full = plain(text("full"));
            full.setToolTipText(text("full.shortDescription"));
            panel.add(full, "span, right");
        }
        final NativeCharacter character = NativeCharacter.of(owner);
        final JLabel lives = plain(Messages.message(character.getNameKey()));
        lives.setToolTipText(Messages.message(character.getDescriptionKey()));
        line(panel, "character", lives);
        final int resting = (int)this.work.getJobs().stream()
            .filter(j -> j.getTile() == null).count();
        line(panel, "work", plain(Messages.message(StringTemplate
                    .template("nativeTownPanel.workCount")
                    .addAmount("%working%", is.getUnitCount() - resting)
                    .addAmount("%resting%", resting))));

        final int food = this.work.getFoodSurplus();
        JLabel foodLabel = plain(((food > 0) ? "+" : "") + food);
        foodLabel.setIcon(new ImageIcon(lib.getSmallGoodsTypeImage(
                    is.getSpecification().getPrimaryFoodType())));
        if (food < 0) {
            foodLabel.setForeground(ImageLibrary.getColor("color.palette.RedMuted"));
        }
        line(panel, "food", foodLabel);

        final List<AbstractGoods> made = new ArrayList<>(this.work.getGoodsMade());
        final int horses = this.work.getHorsesBred();
        if (horses > 0) {
            made.add(new AbstractGoods(is.getSpecification()
                    .getGoodsType("model.goods.horses"), horses));
        }
        if (!made.isEmpty()) {
            panel.add(plain(text("goods")), "span");
            JPanel goods = new JPanel(new MigLayout("insets 0, gapx 14, wrap 5"));
            goods.setOpaque(false);
            for (AbstractGoods ag : made) goods.add(amount(ag));
            panel.add(goods, "span, right, wmin 0");
        }

        if (this.ours) {
            addOpinions(panel);
        } else {
            final Tension tension = (viewer == null) ? null : is.getAlarm(viewer);
            line(panel, "mood", (tension == null) ? plain(text("unknown"))
                : MoodBead.decorate(plain(""), lib, tension, true));
        }
        explain(panel, viewer);
        final UnitType skill = is.getLearnableSkill();
        JLabel teaches = plain(Messages.message(is.getLearnableSkillLabel(true)));
        if (skill != null) {
            teaches.setIcon(new ImageIcon(lib.getSmallerUnitTypeImage(skill)));
        }
        line(panel, (this.ours) ? "teachesOthers" : "teaches", teaches);
        if (is.getMissionary() == null) { // Else it has its own panel
            line(panel, "mission", plain(text("none")));
        } else if (this.ours) {
            final int turns = is.getTurnsToConvert();
            final JLabel mission = plain(Messages.message(is.getMissionary()
                    .getOwner().getCountryLabel()));
            mission.setIcon(new ImageIcon(lib.getSmallerUnitImage(is.getMissionary())));
            line(panel, "mission", mission);
            if (turns >= 0 && is.canSpareConvert()
                && is.getConvertDestination() != null) {
                line(panel, "leaves", plain(Messages.message(StringTemplate
                            .template("nativeTownPanel.turns")
                            .addAmount("%number%", turns))));
            }
        }

        JPanel wants = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        wants.setOpaque(false);
        for (int i = 0; i < is.getWantedGoodsCount(); i++) {
            final GoodsType gt = is.getWantedGoods(i);
            JLabel want = new JLabel(new ImageIcon(lib.getSmallGoodsTypeImage(gt)));
            want.setToolTipText(Messages.getName(gt));
            wants.add(want);
        }
        line(panel, "wants", (is.getWantedGoodsCount() == 0) ? plain(text("none"))
            : wants);

        return panel;
    }

    /** What our own people think of everybody they know. */
    private void addOpinions(JPanel panel) {
        final Player us = getMyPlayer();
        final List<Player> known = getGame().getLiveEuropeanPlayerList();
        known.addAll(getGame().getLiveNativePlayerList(us));
        boolean first = true;
        for (Player p : known) {
            final Tension t = this.settlement.getAlarm(p);
            if (t == null || !us.hasContacted(p)) continue;
            if (first) panel.add(heading("thinks"), "span");
            first = false;
            panel.add(plain(Messages.message(p.getCountryLabel())));
            panel.add(MoodBead.decorate(plain(""), getImageLibrary(), t, true),
                      "wmin 0");
        }
    }

    /**
     * In the debug mode: why they think so, of each European nation, and
     * of the other natives they know.
     * The tip has the details.
     */
    private void explain(JPanel panel, Player viewer) {
        if (!DebugUtils.canShowNativeTown(getFreeColClient())
            || this.settlement.getGame() == getGame()) return;
        final List<Player> players
            = this.settlement.getGame().getLiveEuropeanPlayerList();
        if (players.remove(viewer)) players.add(0, viewer);
        players.addAll(this.settlement.getGame()
            .getLiveNativePlayerList(this.settlement.getOwner()));
        for (Player p : players) {
            final List<String> why = NativeAIPlayer.explain(
                getFreeColClient().getFreeColServer().getAIMain(),
                this.settlement, p);
            if (why.isEmpty()) continue;
            final JLabel label = plain(why.get(0));
            label.setFont(getImageLibrary().getScaledFont("normal-plain-tiny", null));
            label.setName("nativeTownWhy");
            label.setToolTipText("<html>" + String.join("<br>", why) + "</html>");
            panel.add(label, "span, right, wmin 0");
        }
    }

    /** What is made in a turn, as "+3" with the goods. */
    private JLabel amount(AbstractGoods ag) {
        final ImageLibrary lib = getImageLibrary();
        JLabel label = plain("+" + ag.getAmount());
        label.setIcon(new ImageIcon(lib.getGoodsTypeImage(ag.getType(),
                    lib.scale(new Dimension(24, 20)))));
        label.setIconTextGap(lib.scaleInt(3));
        label.setToolTipText(Messages.message(ag.getLabel()));
        return label;
    }

    private JLabel plain(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        return label;
    }

    private void line(JPanel panel, String key, JComponent value) {
        panel.add(plain(text(key)));
        panel.add(value, "wmin 0");
    }


    /** A panel of one kind of wood from the skin. */
    private static final class WoodPanel extends JPanel {

        private final String wood;

        private WoodPanel(String wood, LayoutManager layout) {
            super(layout);
            this.wood = "image.background." + wood;
            setUI(new BasicPanelUI());
        }

        @Override
        protected void paintComponent(Graphics g) {
            ImageUtils.drawTiledImage(ImageLibrary.getUnscaledImage(this.wood),
                                      g, this, null);
        }
    }


    /** How far the next convert is. */
    private final class ConvertBar extends JComponent {

        private final int value, maximum;

        private ConvertBar(int value, int maximum) {
            this.value = value;
            this.maximum = maximum;
            setName("nativeTownConvert");
            setFont(getImageLibrary().getScaledFont("normal-bold-small", null));
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2d = (Graphics2D)g.create();
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                 RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            final int w = getWidth() - 1, h = getHeight() - 1;
            g2d.setColor(ImageLibrary.getColor("color.palette.BrownDarkest"));
            g2d.fillRect(0, 0, w, h);
            g2d.setColor(ImageLibrary.getColor("color.palette.BrownLight"));
            g2d.fillRect(0, 0, w * this.value / this.maximum, h);
            g2d.setColor(LINE);
            g2d.drawRect(0, 0, w, h);
            final String s = this.value + " / " + this.maximum;
            final FontMetrics fm = g2d.getFontMetrics();
            g2d.setColor(INK);
            g2d.drawString(s, (w - fm.stringWidth(s)) / 2,
                           (h + fm.getAscent() - fm.getDescent()) / 2);
            g2d.dispose();
        }
    }


    /**
     * The wall, if the map draws one around native settlements, and under
     * it the braves who are out.  The picture is that of a colony
     * until there is a native one.
     */
    private final class WallPanel extends JPanel {

        private final ImageResource wall;

        private WallPanel() {
            super(new BorderLayout());
            setName("nativeTownWall");
            final boolean walled = !"none".equals(ResourceManager.getString(
                    "settlement.native.defence", "palisade"));
            final String key = "image.nativeTown."
                + ((walled) ? "wall" : "open");
            final String own = key + "."
                + settlement.getOwner().getCultureResourceKey();
            ImageResource image = ResourceManager.getImageResource(own, false);
            this.wall = (image != null) ? image
                : ResourceManager.getImageResource(key, false);
            setToolTipText(text((walled) ? "wall" : "open"));

            JPanel units = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
            units.setOpaque(false);
            for (Unit u : away) {
                UnitLabel label = new UnitLabel(getFreeColClient(), u, true, true);
                draggable(label, e -> u);
                units.add(label);
            }
            JScrollPane row = strip(units);
            row.setPreferredSize(new Dimension(1,
                    getImageLibrary().scaleInt(WALL_STRIP - WALL_FOOT)));
            add(row, BorderLayout.SOUTH);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (this.wall == null || getWidth() <= 0 || getHeight() <= 0) return;
            // The upper part of the picture is empty, so let it stick out.
            final ImageLibrary lib = getImageLibrary();
            final int height = lib.scaleInt(WALL_HEIGHT);
            g.drawImage(this.wall.getSizedImageIgnoringProportions(
                    new Dimension(getWidth(), height)),
                0, lib.scaleInt(WALL_FOOT) - height * 7 / 8, null);
        }
    }


    /** The land around the settlement, with the people on it. */
    private final class LandPanel extends JPanel {

        /** From the north corner: down to the right, and to the left. */
        private final Tile[][] tiles = new Tile[SIDE][SIDE];

        /** Drawn as large as there is room for. */
        private ImageLibrary lib = null;
        private TileViewer viewer = null;
        private int left = 0, top = 0;

        private LandPanel() {
            setName("nativeTownLand");
            setOpaque(false);
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    this.tiles[x][y] = find(x - REACH, y - REACH);
                }
            }
            setToolTipText("");
            addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        final NativeWork.Job job = work.getJob(tileAt(e));
                        if (job != null) select(job.getUnit());
                    }
                });
            draggable(this, e -> {
                    final NativeWork.Job job = work.getJob(tileAt(e));
                    return (job == null) ? null : job.getUnit();
                });
        }

        /** The tile some steps to the southwest and southeast. */
        private Tile find(int southwest, int southeast) {
            Tile result = null;
            for (int order = 0; order < 2 && result == null; order++) {
                Tile t = settlement.getTile();
                for (int i = 0; i < 2 && t != null; i++) {
                    final boolean west = i == order;
                    final int n = (west) ? southwest : southeast;
                    final Direction d = (west)
                        ? ((n < 0) ? Direction.NE : Direction.SW)
                        : ((n < 0) ? Direction.NW : Direction.SE);
                    for (int k = 0; k < Math.abs(n) && t != null; k++) {
                        t = t.getNeighbourOrNull(d);
                    }
                }
                result = t;
            }
            return result;
        }

        @Override
        public void doLayout() {
            super.doLayout();
            final ImageLibrary fixed = getImageLibrary();
            final Dimension size = ImageLibrary.TILE_SIZE;
            // Half a tile is kept free above, for mountains.
            double fit = Math.min(getWidth() / (double)(SIDE * size.width),
                getHeight() / ((SIDE + 0.5) * size.height));
            float scale = (float)(Math.floor(fit * 20) / 20);
            scale = Math.max(0.5f, Math.min(2f * fixed.getScaleFactor(), scale));
            if (this.lib == null || this.lib.getScaleFactor() != scale) {
                this.lib = new ImageLibrary(scale, new ImageCache());
                this.viewer = new TileViewer(getFreeColClient(), this.lib);
            }
            final Dimension t = this.lib.getTileSize();
            this.left = (getWidth() - SIDE * t.width) / 2;
            this.top = (getHeight() - SIDE * t.height + t.height / 2) / 2;
        }

        private Polygon outline(int x, int y) {
            final Dimension t = this.lib.getTileSize();
            final int px = this.left + (SIDE - 1 - x + y) * t.width / 2,
                py = this.top + (x + y) * t.height / 2;
            return new Polygon(
                new int[] { px + t.width / 2, px + t.width, px + t.width / 2, px },
                new int[] { py, py + t.height / 2, py + t.height, py + t.height / 2 },
                4);
        }

        private Tile tileAt(MouseEvent e) { return tileAt(e.getPoint()); }

        private Tile tileAt(Point p) {
            if (this.lib == null) return null;
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    if (outline(x, y).contains(p)) return this.tiles[x][y];
                }
            }
            return null;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            final Tile tile = tileAt(e);
            if (tile == null) return null;
            final NativeWork.Job job = work.getJob(tile);
            String s = Messages.message(tile.getLabel());
            if (job != null) return s + " - " + describe(job);
            if (tile == settlement.getTile()) return settlement.getName();
            return s + " - " + text((NativeWork.canWork(settlement, tile))
                ? "free"
                : (settlement.getTile().getDistanceTo(tile) > settlement.getRadius())
                ? "tooFar" : "notOurs");
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (this.lib == null) return;
            final Graphics2D g2d = (Graphics2D)g.create();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                 RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                 RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.translate(this.left, this.top);
            this.viewer.displayTiles(g2d, this.tiles, settlement.getOwner());
            g2d.translate(-this.left, -this.top);

            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    final Tile t = this.tiles[x][y];
                    if (t == null || t == settlement.getTile()
                        || NativeWork.canWork(settlement, t)) continue;
                    g2d.setColor(new Color(29, 19, 13, 150));
                    g2d.fill(outline(x, y));
                }
            }
            // Over the trees that stand before it.
            final Dimension size = this.lib.getTileSize();
            final BufferedImage town = this.lib.getScaledSettlementImage(settlement);
            final Polygon home = outline(REACH, REACH);
            g2d.drawImage(town, home.xpoints[0] - town.getWidth() / 2,
                home.ypoints[2] - town.getHeight()
                    - Math.max(0, size.height - town.getHeight()) / 2, null);
            g2d.setFont(this.lib.getScaledFont("normal-bold-small", null));
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    final Tile t = this.tiles[x][y];
                    if (t != null) paintWork(g2d, outline(x, y), t);
                }
            }
            g2d.dispose();
        }

        private void paintWork(Graphics2D g, Polygon outline, Tile tile) {
            final int px = outline.xpoints[3], py = outline.ypoints[0];
            final Dimension t = this.lib.getTileSize();
            if (tile == settlement.getTile()) {
                List<AbstractGoods> goods = work.getCentreGoods();
                paintGoods(g, goods, px + t.width * 2 / 5, py + 2 * t.height / 3);
                return;
            }
            final NativeWork.Job job = work.getJob(tile);
            if (job == null) return;
            if (job.getUnit() == selected) {
                g.setColor(GOLD);
                g.setStroke(new BasicStroke(2.5f * this.lib.getScaleFactor()));
                g.draw(outline);
            }
            final BufferedImage unit = atHome(this.lib, job.getUnit());
            g.drawImage(unit, px + t.width / 3 - unit.getWidth() / 2,
                        py + 4 * t.height / 5 - unit.getHeight(), null);
            paintGoods(g, List.of(job.getGoods()),
                       px + 5 * t.width / 8, py + t.height / 2);
        }

        /** Goods with their amounts, as on the tiles of a colony. */
        private void paintGoods(Graphics2D g, List<AbstractGoods> goods,
                                int centre, int y) {
            final Dimension icon = this.lib.scale(new Dimension(20, 17));
            final int gap = this.lib.scaleInt(3), inset = this.lib.scaleInt(4),
                height = this.lib.scaleInt(20), corner = this.lib.scaleInt(5);
            final FontMetrics fm = g.getFontMetrics();
            int width = -gap;
            for (AbstractGoods ag : goods) {
                width += 2 * inset + icon.width + 2 * gap
                    + fm.stringWidth("+" + ag.getAmount());
            }
            int x = centre - width / 2;
            for (AbstractGoods ag : goods) {
                final String amount = "+" + ag.getAmount();
                final int w = 2 * inset + icon.width + gap + fm.stringWidth(amount);
                g.setColor(ImageLibrary.getColor("color.palette.BrownDarkest"));
                g.fillRoundRect(x, y - height / 2, w, height, corner, corner);
                g.setColor(ImageLibrary.getColor("color.palette.BrownLight"));
                g.setStroke(new BasicStroke(this.lib.getScaleFactor()));
                g.drawRoundRect(x, y - height / 2, w, height, corner, corner);
                final BufferedImage image = this.lib.getGoodsTypeImage(ag.getType(), icon);
                g.drawImage(image, x + inset + (icon.width - image.getWidth()) / 2,
                            y - image.getHeight() / 2, null);
                g.setColor(ImageLibrary.getColor("color.parchment.paper"));
                g.drawString(amount, x + inset + icon.width + gap,
                             y + (fm.getAscent() - fm.getDescent()) / 2);
                x += w + gap;
            }
        }
    }
}
