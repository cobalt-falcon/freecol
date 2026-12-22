/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.GeneralPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.SwingGUI;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.heraldry.HeraldryLibrary;
import net.sf.freecol.common.model.heraldry.NationalIdentity;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;

/**
 * Manage colony: a full screen view of the realm on a miniature map.  The
 * current colony may be split; cities are dragged (or clicked) between the
 * current and the new colony, units on the map follow the nearest city.
 * Each colony can be customized with the national identity overlay, and
 * "Play as" applies the plan and plays the chosen colony.  Nothing changes
 * before that; Cancel discards the plan.
 */
public final class ManageColonyPanel extends FreeColPanel {

    private static final Logger logger = Logger.getLogger(ManageColonyPanel.class.getName());

    /** The highlight used for frames in the identity panel. */
    private static final Color FRAME = new Color(255, 236, 160);

    private final Player origin;
    private final HeraldryLibrary catalog;
    private final HeraldryRenderer renderer;
    /**
     * Settlements and forts of the current colony, in a stable order, and
     * their planned state (0 or 1).  Forts are assigned like settlements
     * (2026-12-14); each state needs at least one settlement.
     */
    private final Map<Settlement, Integer> plan = new LinkedHashMap<>();
    private final NationalIdentity[] drafts = new NationalIdentity[2];
    private boolean split;

    private final RealmMap map = new RealmMap();
    private final JPanel cards = new JPanel(new MigLayout("ins 0, wrap 1, fill, gap 0 10", "[grow,fill]", "[][][]"));
    private final StateCard[] stateCards = { new StateCard(0), new StateCard(1) };
    private final JButton splitButton = Utility.localizedButton("manageColony.split");
    private final JLabel status = new JLabel(" ");

    /** City being dragged, and where (panel coordinates). */
    private Settlement dragging;
    private Point dragPoint;

    public ManageColonyPanel(FreeColClient freeColClient) {
        super(freeColClient, null, new MigLayout("fill, ins 12 16 12 16, gap 12 8",
            "[grow,fill][400!]", "[][grow,fill][]"));
        setName("manageColony");
        origin = freeColClient.getMyPlayer();
        catalog = origin.getSpecification().getHeraldryLibrary();
        renderer = freeColClient.getGUI().getFixedImageLibrary().getHeraldryRenderer();
        for (Colony c : origin.getColonyList()) plan.put(c, 0);
        for (Fort f : origin.getFortList()) plan.put(f, 0);
        drafts[0] = origin.getNationalIdentity();

        add(new FreeColScrollLabel(Utility.localizedHeader("manageColony.title", Utility.FONTSPEC_SUBTITLE),
            "regular", 42, 280), "span, align center");

        map.setName("manageColony.map");
        JPanel mapFrame = new JPanel(new MigLayout("fill, ins 6", "[grow,fill]", "[grow,fill][]"));
        mapFrame.setOpaque(false);
        mapFrame.setBorder(BorderFactory.createLineBorder(FRAME, 2));
        mapFrame.add(map, "grow, wmin 300, hmin 300, wrap");
        JLabel hint = Utility.localizedLabel("manageColony.hint");
        hint.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
        mapFrame.add(hint, "growx, wmin 0");
        add(mapFrame, "push, grow");

        cards.setOpaque(false);
        splitButton.setName("manageColony.split");
        splitButton.addActionListener(event -> toggleSplit());
        JScrollPane scroll = new JScrollPane(cards,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, "grow, wrap");

        add(status, "growx, wmin 0");
        JButton cancel = Utility.localizedButton("cancel");
        cancel.setName("manageColony.cancel");
        cancel.addActionListener(event -> getGUI().removeComponent(this));
        add(cancel, "align right");

        rebuildCards();
        setPreferredSize(new Dimension(1200, 800));
    }

    // Plan

    private void toggleSplit() {
        split = !split;
        if (split) {
            drafts[1] = NationalIdentity.proposeSibling(origin, drafts[0]);
            // Start with the last settlement in the new colony, if there are two or more.
            List<Colony> cities = colonies(0);
            if (cities.size() > 1) plan.put(cities.get(cities.size() - 1), 1);
        } else {
            drafts[1] = null;
            plan.replaceAll((c, s) -> 0);
        }
        rebuildCards();
    }

    private void assign(Settlement colony, int state) {
        if (!split || colony == null || !plan.containsKey(colony)) return;
        plan.put(colony, state);
        refresh();
    }

    /** Settlements and forts planned for a state. */
    private List<Settlement> cities(int state) {
        List<Settlement> list = new ArrayList<>();
        plan.forEach((c, s) -> { if (s == state) list.add(c); });
        return list;
    }

    /** Settlements (colonies, not forts) planned for a state. */
    private List<Colony> colonies(int state) {
        List<Colony> list = new ArrayList<>();
        plan.forEach((c, s) -> { if (s == state && c instanceof Colony) list.add((Colony)c); });
        return list;
    }

    /** Forts planned for a state. */
    private List<Fort> forts(int state) {
        List<Fort> list = new ArrayList<>();
        plan.forEach((c, s) -> { if (s == state && c instanceof Fort) list.add((Fort)c); });
        return list;
    }

    /** The planned state of the nearest settlement, as the server will apply it. */
    private int plannedOwner(Tile tile) {
        Settlement best = null;
        int distance = Integer.MAX_VALUE;
        for (Settlement c : plan.keySet()) {
            if (!(c instanceof Colony)) continue;
            int d = tile.getDistanceTo(c.getTile());
            if (d < distance) { distance = d; best = c; }
        }
        return (best == null) ? 0 : plan.get(best);
    }

    private int unitsOnMap(int state) {
        int n = 0;
        for (Unit u : origin.getUnits().collect(java.util.stream.Collectors.toList())) {
            if (u.isOnCarrier() || !u.hasTile()) continue;
            Tile t = u.getTile();
            int s = t.hasSettlement() && plan.containsKey(t.getSettlement())
                ? plan.get(t.getSettlement()) : plannedOwner(t);
            if (s == state) n++;
        }
        return n;
    }

    private String problem() {
        if (!split) return null;
        if (colonies(0).isEmpty() || colonies(1).isEmpty()) return "manageColony.invalidSplit";
        if (drafts[0].clashes(drafts[1])) return "manageColony.identityClash";
        String error = drafts[0].validate(origin);
        if (error == null) error = drafts[1].validate(origin);
        return error;
    }

    private void rebuildCards() {
        cards.removeAll();
        cards.add(stateCards[0], "growx");
        splitButton.setText(Messages.message(split ? "manageColony.unsplit" : "manageColony.split"));
        splitButton.setEnabled(split || colonies(0).size() > 1);
        cards.add(splitButton, "align center");
        if (split) cards.add(stateCards[1], "growx");
        for (Player sibling : origin.getGame().getLiveEuropeanPlayerList()) {
            if (Player.areSiblingStates(origin, sibling)) cards.add(new SiblingCard(sibling), "growx");
        }
        refresh();
    }

    private void refresh() {
        stateCards[0].refresh();
        if (split) stateCards[1].refresh();
        String error = problem();
        status.setText(error == null ? " " : Messages.message(error));
        cards.revalidate();
        map.repaint();
        repaint();
    }

    // Customize and play

    private void customize(int state) {
        NationalIdentityPanel panel = new NationalIdentityPanel(getFreeColClient(), drafts[state], draft -> {
            drafts[state] = draft;
            refresh();
            return true;
        });
        getGUI().showFreeColPanel(panel, false, SwingGUI.PopupPosition.CENTERED, true);
    }

    private void playAs(int state) {
        String error = problem();
        if (error != null) { status.setText(Messages.message(error)); return; }
        final FreeColClient client = getFreeColClient();
        if (!split) {
            NationalIdentity current = origin.getNationalIdentity();
            if (!sameIdentity(current, drafts[0])) {
                client.askServer().changeNationalIdentity(drafts[0], catalog.fingerprint());
            }
            getGUI().removeComponent(this);
            return;
        }
        final FreeColServer server = client.getFreeColServer();
        final ServerPlayer serverOrigin = server.getGame()
            .getFreeColGameObject(origin.getId(), ServerPlayer.class);
        List<Colony> serverColonies = new ArrayList<>();
        for (Colony c : colonies(1)) {
            serverColonies.add(server.getGame().getFreeColGameObject(c.getId(), Colony.class));
        }
        List<Fort> serverForts = new ArrayList<>();
        for (Fort f : forts(1)) {
            serverForts.add(server.getGame().getFreeColGameObject(f.getId(), Fort.class));
        }
        final NationalIdentity originDraft = drafts[0], newDraft = drafts[1];
        // The server sends the split to every client and waits for their
        // answers; this client answers on the Swing thread.  So the split
        // must not run on that thread, or both wait for each other until
        // the request times out (2026-12-14).
        setButtonsEnabled(false);
        status.setText(Messages.message("manageColony.splitting"));
        Thread worker = new Thread(() -> {
            String newId = null, failure = null;
            try {
                newId = server.getInGameController()
                    .splitColonialState(serverOrigin, serverColonies, serverForts,
                                        originDraft, newDraft).getId();
            } catch (IllegalArgumentException ex) {
                logger.log(Level.WARNING, "Split refused", ex);
                String key = ex.getMessage();
                failure = (key != null && Messages.containsKey(key)) ? key : "manageColony.failed";
            }
            final String id = newId, problem = failure;
            SwingUtilities.invokeLater(() -> splitDone(state, id, problem));
        }, "ManageColony-split");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * The split is applied (or refused): close the panel, and play the
     * new colony when asked, once the client has learned of it.
     */
    private void splitDone(int state, String newId, String error) {
        if (error != null) {
            status.setText(Messages.message(error));
            setButtonsEnabled(true);
            return;
        }
        final FreeColClient client = getFreeColClient();
        getGUI().removeComponent(this);
        if (state == 0) return;
        final long started = System.currentTimeMillis();
        Timer timer = new Timer(100, null);
        timer.addActionListener(event -> {
            Player target = client.getGame().getFreeColGameObject(newId, Player.class);
            if (target != null && client.getConnectController().switchToSiblingState(target)
                || System.currentTimeMillis() - started > 10000) {
                timer.stop();
            }
        });
        timer.start();
    }

    /** While the split runs, nothing else can be pressed. */
    private void setButtonsEnabled(boolean enabled) {
        splitButton.setEnabled(enabled);
        for (StateCard card : stateCards) {
            card.customize.setEnabled(enabled);
            card.play.setEnabled(enabled && problem() == null);
        }
    }

    private static boolean sameIdentity(NationalIdentity a, NationalIdentity b) {
        return a.countryName.equals(b.countryName) && a.nationName.equals(b.nationName)
            && a.color.equals(b.color) && a.flag.equals(b.flag) && a.arms.equals(b.arms);
    }

    /** Public for tests: the current plan as city names per state. */
    public List<String> plannedCities(int state) {
        List<String> names = new ArrayList<>();
        for (Settlement c : cities(state)) names.add(c.getName());
        return names;
    }

    /** Public for tests: perform the same actions as the buttons. */
    public void testSplit() { if (!split) toggleSplit(); }
    public void testAssign(String colonyName, int state) {
        for (Settlement c : plan.keySet()) if (c.getName().equals(colonyName)) assign(c, state);
    }
    public NationalIdentity testDraft(int state) { return drafts[state]; }
    public void testSetDraft(int state, NationalIdentity draft) { drafts[state] = draft; refresh(); }
    public void testPlayAs(int state) { playAs(state); }
    public String testStatus() { return status.getText(); }

    // Dragging cities between colonies

    private void startDrag(Settlement colony, Component source, Point p) {
        if (!split || colony == null) return;
        dragging = colony;
        dragPoint = SwingUtilities.convertPoint(source, p, this);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        repaint();
    }

    private void moveDrag(Component source, Point p) {
        if (dragging == null) return;
        dragPoint = SwingUtilities.convertPoint(source, p, this);
        repaint();
    }

    /** @return True if the drag ended on a colony card. */
    private boolean endDrag(Component source, Point p) {
        if (dragging == null) return false;
        Settlement colony = dragging;
        dragging = null; dragPoint = null;
        setCursor(Cursor.getDefaultCursor());
        Point at = SwingUtilities.convertPoint(source, p, cards);
        boolean dropped = false;
        for (int i = 0; i < (split ? 2 : 1); i++) {
            Rectangle r = stateCards[i].getBounds();
            if (r.contains(at)) { assign(colony, i); dropped = true; }
        }
        repaint();
        return dropped;
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);
        if (dragging == null || dragPoint == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
        String name = dragging.getName();
        FontMetrics fm = g2.getFontMetrics();
        int w = fm.stringWidth(name) + 16, h = fm.getHeight() + 8;
        int x = dragPoint.x + 12, y = dragPoint.y - h / 2;
        g2.setColor(new Color(244, 230, 196));
        g2.fillRoundRect(x, y, w, h, 8, 8);
        g2.setColor(new Color(92, 64, 36));
        g2.drawRoundRect(x, y, w, h, 8, 8);
        g2.drawString(name, x + 8, y + 4 + fm.getAscent());
        g2.dispose();
    }

    // One colony: identity, cities, customize, play as.

    private final class StateCard extends JPanel {
        private final int state;
        private final JLabel title = new JLabel();
        private final JLabel flag = new JLabel(), arms = new JLabel();
        private final JLabel names = new JLabel(), units = new JLabel();
        private final JLabel swatch = new JLabel();
        private final DefaultListModel<Settlement> model = new DefaultListModel<>();
        private final JList<Settlement> list = new JList<>(model);
        private final JButton customize = Utility.localizedButton("manageColony.customize");
        private final JButton play = new JButton();

        StateCard(int state) {
            super(new MigLayout("ins 10, wrap 3, gap 8 4, fillx", "[pref!][pref!][grow,fill]", ""));
            this.state = state;
            setName("manageColony.state." + state);
            setOpaque(false);
            setBorder(BorderFactory.createLineBorder(FRAME, 2));
            title.setText(Messages.message(state == 0 ? "manageColony.current" : "manageColony.newState"));
            title.setFont(title.getFont().deriveFont(Font.BOLD));
            add(title, "span, growx");
            add(flag, "spany 3, aligny top");
            add(arms, "spany 3, aligny top");
            names.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            add(names, "growx, wmin 0");
            add(swatch);
            units.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            add(units, "growx, wmin 0");
            JLabel citiesLabel = Utility.localizedLabel("manageColony.cities");
            citiesLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            add(citiesLabel, "span, gaptop 4");
            list.setName("manageColony.cities." + state);
            list.setOpaque(false);
            list.setVisibleRowCount(5);
            list.setCellRenderer((l, colony, index, selected, focus) -> {
                JLabel label = new JLabel((colony instanceof Fort)
                    ? colony.getName() + "  (" + Messages.message(((Fort)colony).getLevelNameKey()) + ")"
                    : colony.getName() + "  (" + colony.getUnitCount() + ")");
                label.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 9));
                if (selected) {
                    label.setOpaque(true);
                    label.setBackground(UIManager.getColor("List.selectionBackground"));
                    label.setForeground(UIManager.getColor("List.selectionForeground"));
                }
                return label;
            });
            MouseAdapter drag = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int i = list.locationToIndex(e.getPoint());
                    if (i >= 0) startDrag(model.get(i), list, e.getPoint());
                }
                @Override public void mouseDragged(MouseEvent e) { moveDrag(list, e.getPoint()); }
                @Override public void mouseReleased(MouseEvent e) { endDrag(list, e.getPoint()); }
            };
            list.addMouseListener(drag); list.addMouseMotionListener(drag);
            JScrollPane scroll = new JScrollPane(list);
            scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
            add(scroll, "span, growx, hmin 80");
            customize.setName("manageColony.customize." + state);
            customize.addActionListener(event -> customize(state));
            play.setName("manageColony.play." + state);
            play.addActionListener(event -> playAs(state));
            add(customize, "span, split 2, growx");
            add(play, "growx");
        }

        void refresh() {
            NationalIdentity d = drafts[state];
            if (d == null) return;
            flag.setIcon(new PreparedImageIcon(() -> renderer.withBackground(d.color).requestDisplay(catalog, d.flag,
                HeraldryRenderer.Form.FLAG, 96, 64), flag));
            arms.setIcon(new PreparedImageIcon(() -> renderer.withBackground(d.color).requestDisplay(catalog, d.arms,
                HeraldryRenderer.Form.SHIELD, 56, 64), arms));
            names.setText("<html><b>" + escape(d.countryName) + "</b><br>" + escape(d.nationName) + "</html>");
            swatch.setIcon(new Icon() {
                public int getIconWidth() { return 48; }
                public int getIconHeight() { return 14; }
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    g.setColor(d.color); g.fillRect(x, y, 47, 13);
                    g.setColor(Color.BLACK); g.drawRect(x, y, 47, 13);
                }
            });
            units.setText(Messages.message(StringTemplate.template("manageColony.units")
                .addAmount("%number%", unitsOnMap(state))));
            model.clear();
            for (Settlement c : cities(state)) model.addElement(c);
            play.setText(Messages.message(StringTemplate.template("manageColony.playAs")
                .addName("%name%", d.countryName)));
            play.setEnabled(problem() == null);
            revalidate(); repaint();
        }
    }

    /** Another colony of the realm: shown with its cities, and can be played. */
    private final class SiblingCard extends JPanel {
        SiblingCard(Player sibling) {
            super(new MigLayout("ins 10, wrap 3, gap 8 4, fillx", "[pref!][pref!][grow,fill]", ""));
            setName("manageColony.sibling." + sibling.getId());
            setOpaque(false);
            setBorder(BorderFactory.createLineBorder(FRAME.darker(), 1));
            JLabel flagLabel = new JLabel(), armsLabel = new JLabel();
            flagLabel.setIcon(new PreparedImageIcon(() -> renderer.withBackground(sibling.getNationColor()).requestDisplay(catalog,
                sibling.getHeraldryAttribution(false), HeraldryRenderer.Form.FLAG, 72, 48), flagLabel));
            armsLabel.setIcon(new PreparedImageIcon(() -> renderer.withBackground(sibling.getNationColor()).requestDisplay(catalog,
                sibling.getHeraldryAttribution(true), HeraldryRenderer.Form.SHIELD, 42, 48), armsLabel));
            add(flagLabel, "spany 2, aligny top");
            add(armsLabel, "spany 2, aligny top");
            JLabel name = new JLabel("<html><b>" + escape(Messages.message(sibling.getCountryLabel()))
                + "</b><br>" + escape(Messages.message(sibling.getNationLabel())) + "</html>");
            name.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            add(name, "growx, wmin 0");
            List<String> names = new ArrayList<>();
            for (Colony c : sibling.getColonyList()) names.add(c.getName());
            JLabel cities = new JLabel("<html>" + escape(String.join(", ", names)) + "</html>");
            cities.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            add(cities, "growx, wmin 0");
            JButton play = new JButton(Messages.message(StringTemplate.template("manageColony.playAs")
                .addName("%name%", Messages.message(sibling.getCountryLabel()))));
            play.setName("manageColony.playSibling." + sibling.getId());
            play.addActionListener(event -> {
                getGUI().removeComponent(ManageColonyPanel.this);
                getFreeColClient().getConnectController().switchToSiblingState(sibling);
            });
            add(play, "span, growx");
        }
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // The miniature map of the realm.

    private final class RealmMap extends JComponent {
        private final Map<Settlement, Rectangle> markers = new HashMap<>();
        private final Map<Integer, PreparedImageIcon> cityIcons = new HashMap<>();
        private final Map<Integer, String> cityIconKeys = new HashMap<>();
        private Settlement hover, pressed;
        private Point pressPoint;

        RealmMap() {
            setOpaque(true);
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    Settlement c = colonyAt(e.getPoint());
                    if (c != hover) { hover = c; repaint(); }
                    setToolTipText(c == null ? null : c.getName());
                }
                @Override public void mousePressed(MouseEvent e) {
                    pressed = colonyAt(e.getPoint()); pressPoint = e.getPoint();
                }
                @Override public void mouseDragged(MouseEvent e) {
                    if (pressed != null && dragging == null && pressPoint.distance(e.getPoint()) > 4)
                        startDrag(pressed, RealmMap.this, e.getPoint());
                    moveDrag(RealmMap.this, e.getPoint());
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (dragging != null) {
                        endDrag(RealmMap.this, e.getPoint());
                    } else if (pressed != null && pressed == colonyAt(e.getPoint()) && split) {
                        assign(pressed, 1 - plan.get(pressed)); // a click moves it across
                    }
                    pressed = null;
                }
            };
            addMouseListener(mouse); addMouseMotionListener(mouse);
        }

        private Settlement colonyAt(Point p) {
            for (Map.Entry<Settlement, Rectangle> e : markers.entrySet())
                if (e.getValue().contains(p)) return e.getKey();
            return null;
        }

        private Color stateColor(int state) {
            NationalIdentity d = drafts[state];
            return (d == null) ? origin.getNationColor() : d.color;
        }

        private PreparedImageIcon cityIcon(int state, int size) {
            NationalIdentity d = drafts[state] == null ? drafts[0] : drafts[state];
            String key = d.flag.canonicalKey() + "|" + d.color.getRGB() + "|" + size;
            if (!key.equals(cityIconKeys.get(state))) {
                final String flagKey = MiniFlagImages.flagKey(d.flag, d.color);
                final Color colour = d.color;
                final ImageLibrary lib = getImageLibrary();
                final String culture = origin.getCultureResourceKey();
                cityIcons.put(state, new PreparedImageIcon(() -> lib.requestColonyPreview(culture,
                    flagKey, colour, new Dimension(size * 4 / 3, size)), this));
                cityIconKeys.put(state, key);
            }
            return cityIcons.get(state);
        }

        private final Map<String, PreparedImageIcon> siblingIcons = new HashMap<>();

        private PreparedImageIcon siblingIcon(Player sibling, NationalIdentity id, int size) {
            String key = sibling.getId() + "|" + id.flag.canonicalKey() + "|" + id.color.getRGB() + "|" + size;
            return siblingIcons.computeIfAbsent(key, k -> {
                final String flagKey = MiniFlagImages.flagKey(id.flag, id.color);
                final ImageLibrary lib = getImageLibrary();
                final String culture = sibling.getCultureResourceKey();
                return new PreparedImageIcon(() -> lib.requestColonyPreview(culture, flagKey, id.color,
                    new Dimension(size * 4 / 3, size)), this);
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(22, 16, 10));
            g.fillRect(0, 0, getWidth(), getHeight());
            markers.clear();
            final Game game = getGame();
            final net.sf.freecol.common.model.Map m = (game == null) ? null : game.getMap();
            if (m == null) { g.dispose(); return; }

            // Fit the explored part of the map, with a margin.
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
            for (Tile t : m.subMap(0, 0, m.getWidth(), m.getHeight())) {
                if (!t.isExplored()) continue;
                minX = Math.min(minX, t.getX()); maxX = Math.max(maxX, t.getX());
                minY = Math.min(minY, t.getY()); maxY = Math.max(maxY, t.getY());
            }
            if (maxX < 0) { g.dispose(); return; }
            minX = Math.max(0, minX - 2); maxX = Math.min(m.getWidth() - 1, maxX + 2);
            minY = Math.max(0, minY - 4); maxY = Math.min(m.getHeight() - 1, maxY + 4);
            double cols = maxX - minX + 1.5, rows = (maxY - minY + 2) / 4.0;
            double ts = Math.min(getWidth() / cols, getHeight() / rows);
            double ox = (getWidth() - cols * ts) / 2, oy = (getHeight() - rows * ts) / 2;

            GeneralPath diamond = new GeneralPath();
            diamond.moveTo(ts / 2, 0); diamond.lineTo(ts, ts / 4);
            diamond.lineTo(ts / 2, ts / 2); diamond.lineTo(0, ts / 4); diamond.closePath();
            GeneralPath dot = new GeneralPath(diamond);
            dot.transform(java.awt.geom.AffineTransform.getScaleInstance(0.5, 0.5));
            dot.transform(java.awt.geom.AffineTransform.getTranslateInstance(ts / 4, ts / 8));

            List<Settlement> ours = new ArrayList<>(plan.keySet());
            for (Tile t : m.subMap(0, 0, m.getWidth(), m.getHeight())) {
                if (!t.isExplored() || t.getX() < minX || t.getX() > maxX
                    || t.getY() < minY || t.getY() > maxY) continue;
                double x = ox + (t.getX() - minX) * ts + (t.getY() & 1) * ts / 2;
                double y = oy + (t.getY() - minY) * ts / 4;
                Graphics2D tg = (Graphics2D) g.create();
                tg.translate(x, y);
                tg.setColor(ImageLibrary.getMinimapPoliticsColor(t.getType()));
                tg.fill(diamond);
                Player owner = t.getOwner();
                if (owner != null) {
                    Color c = owner.getNationColor();
                    if (owner == origin) {
                        net.sf.freecol.common.model.Settlement s = t.getOwningSettlement();
                        c = (s != null && plan.containsKey(s))
                            ? stateColor(plan.get(s)) : stateColor(plannedOwner(t));
                    }
                    if (c != null) {
                        tg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 120));
                        tg.fill(diamond);
                    }
                }
                if (!t.hasSettlement()) {
                    Unit u = t.getFirstUnit();
                    if (u != null) {
                        Color c = (u.getOwner() == origin) ? stateColor(plannedOwner(t))
                            : u.getOwner().getNationColor();
                        tg.setColor(Color.BLACK); tg.draw(dot);
                        tg.setColor(c == null ? Color.GRAY : c); tg.fill(dot);
                    }
                } else if (!(plan.containsKey(t.getSettlement())
                        || (t.getSettlement() instanceof Colony
                            && Player.areSiblingStates(origin, t.getSettlement().getOwner())))) {
                    Color c = t.getSettlement().getOwner().getNationColor();
                    tg.setColor(Color.BLACK); tg.draw(dot);
                    tg.setColor(c == null ? Color.GRAY : c); tg.fill(dot);
                }
                tg.dispose();
            }

            // Our cities, drawn with the existing colony art of their planned colony.
            int size = (int) Math.max(22, Math.min(64, ts * 1.4));
            Font font = getFont().deriveFont(Font.BOLD, Math.max(10f, Math.min(14f, size / 3f)));
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            // Cities of the realm's other colonies, in their own colours.
            for (Player sibling : game.getLiveEuropeanPlayerList()) {
                if (!Player.areSiblingStates(origin, sibling)) continue;
                NationalIdentity id = sibling.getNationalIdentity();
                for (Colony c : sibling.getColonyList()) {
                    Tile t = c.getTile();
                    if (t.getX() < minX || t.getX() > maxX || t.getY() < minY || t.getY() > maxY) continue;
                    double cx = ox + (t.getX() - minX) * ts + (t.getY() & 1) * ts / 2 + ts / 2;
                    double cy = oy + (t.getY() - minY) * ts / 4 + ts / 4;
                    int w = size * 4 / 3, h = size;
                    int x = (int) Math.round(cx - w / 2.0), y = (int) Math.round(cy - h * 0.7);
                    siblingIcon(sibling, id, size).paintIcon(this, g, x, y);
                    String name = c.getName();
                    int tx = (int) Math.round(cx - fm.stringWidth(name) / 2.0), ty = y + h + fm.getAscent();
                    g.setColor(new Color(0, 0, 0, 170));
                    g.drawString(name, tx + 1, ty + 1);
                    g.setColor(id.color.brighter());
                    g.drawString(name, tx, ty);
                }
            }
            for (Settlement c : ours) {
                Tile t = c.getTile();
                int state = plan.get(c);
                double cx = ox + (t.getX() - minX) * ts + (t.getY() & 1) * ts / 2 + ts / 2;
                double cy = oy + (t.getY() - minY) * ts / 4 + ts / 4;
                // A fort is drawn smaller, with its own wall.
                int sz = (c instanceof Fort) ? size * 3 / 4 : size;
                int w = sz * 4 / 3, h = sz;
                int x = (int) Math.round(cx - w / 2.0), y = (int) Math.round(cy - h * 0.7);
                if (c instanceof Fort) {
                    g.drawImage(getImageLibrary().getSettlementImage(c, new Dimension(w, h)), x, y, null);
                } else {
                    cityIcon(state, sz).paintIcon(this, g, x, y);
                }
                Rectangle marker = new Rectangle(x, y, w, h + fm.getHeight());
                markers.put(c, marker);
                if (c == hover || c == dragging) {
                    g.setColor(new Color(255, 236, 160));
                    g.setStroke(new BasicStroke(2f));
                    g.drawRoundRect(x - 2, y - 2, w + 4, h + fm.getHeight() + 4, 8, 8);
                }
                String name = c.getName();
                int tx = (int) Math.round(cx - fm.stringWidth(name) / 2.0), ty = y + h + fm.getAscent();
                g.setColor(new Color(0, 0, 0, 170));
                g.drawString(name, tx + 1, ty + 1);
                g.setColor(stateColor(state).brighter());
                g.drawString(name, tx, ty);
            }
            g.dispose();
        }
    }

    @Override public void actionPerformed(ActionEvent event) {
        if (OK.equals(event.getActionCommand())) return; // only the explicit buttons act
        super.actionPerformed(event);
    }
}
