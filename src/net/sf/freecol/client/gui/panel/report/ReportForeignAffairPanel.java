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

package net.sf.freecol.client.gui.panel.report;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

import javax.swing.JButton;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.*;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;


/**
 * This panel displays the Foreign Affairs Report.
 */
public final class ReportForeignAffairPanel extends ReportPanel {

    /**
     * The constructor that will add the items to this panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public ReportForeignAffairPanel(FreeColClient freeColClient) {
        super(freeColClient, "reportForeignAction");
        rebuildReport();
    }
    private final Map<Player, NationSummary> summaries = new LinkedHashMap<>();
    /** The coat of arms of each nation card, for the relation lines. */
    private final Map<Player, JLabel> shields = new LinkedHashMap<>();
    /** The nation whose shield the mouse points at, if any. */
    private Player hovered = null;
    @Override public void nationalIdentityChanged() {
        rebuildReport(); super.nationalIdentityChanged();
    }
    private void rebuildReport() {
        final ImageLibrary lib = getImageLibrary();
        final Font font = FontLibrary.getScaledFont("normal-bold-small");
        final String stance = Messages.message(
            StringTemplate.key("report.foreignAffair.stance"));
        final String numberOfColonies = Messages.message(
            StringTemplate.key("report.foreignAffair.numberOfColonies"));
        final String numberOfUnits = Messages.message(
            StringTemplate.key("report.foreignAffair.numberOfUnits"));
        final String militaryStrength = Messages.message(
            StringTemplate.key("report.foreignAffair.militaryStrength"));
        final String navalStrength = Messages.message(
            StringTemplate.key("report.foreignAffair.navalStrength"));
        final String goldTitle = Messages.message(
            StringTemplate.key("gold"));
        final String continentalCongress_title = Messages.message(
            StringTemplate.key("report.foreignAffair.congress"));
        final String tax = Messages.message(
            StringTemplate.key("tax"));
        final String sonsOfLiberty = Messages.message(
            StringTemplate.key("report.foreignAffair.sonsOfLiberty"));

        // Display Panel
        reportPanel.removeAll();
        final String constraints = "alignx center, aligny top, insets 0, gap 24px 12px";
        final MigLayout layout = new MigLayout("wrap 1, " + constraints,
                "[fill]", "[top]");
        reportPanel.setLayout(layout);

        // Retrieve each summary only once, for display and comparison.
        // Natives have no spies at a court: they know whom they met.
        final boolean natives = getMyPlayer().isIndian();
        if (summaries.isEmpty()) for (Player enemy : getGame().getLiveEuropeanPlayerList()) {
            if (natives && (enemy.isMetropole() || enemy.isREF()
                    || !getMyPlayer().hasContacted(enemy))) continue;
            NationSummary ns = igc().nationSummary(enemy);
            if (ns != null) summaries.put(enemy, ns);
        }

        JTextArea notice = Utility.localizedTextArea("report.foreignAffair.notice", 40);
        notice.setOpaque(true);
        notice.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        if (!natives) reportPanel.add(notice, "newline, span, alignx center, w pref!");
        JLabel hint = Utility.localizedLabel(getMyPlayer()
            .hasAbility(net.sf.freecol.common.model.Ability.BETTER_FOREIGN_AFFAIRS_REPORT)
            ? "report.foreignAffair.relationsHint"
            : "report.foreignAffair.relationsHint.noDeWitt");
        hint.setFont(FontLibrary.getScaledFont("normal-plain-tiny"));
        if (!natives) reportPanel.add(hint, "newline, span, alignx center");
        shields.clear();
        hovered = null;

        // Other European powers first, then our own realm: this state and
        // its sister colonies under the same crown, in a box of its own.
        final Player me = getMyPlayer();
        final List<JPanel> others = new ArrayList<>(), realm = new ArrayList<>();
        int maxWidth = 0;
        for (Map.Entry<Player, NationSummary> entry : summaries.entrySet()) {
            Player enemy = entry.getKey();
            NationSummary ns = entry.getValue();

            final boolean ownNation = enemy.equals(me);
            final Player cardPlayer = enemy;
            JPanel enemyPanel = new MigPanel(new MigLayout("gapy 0",
                    "[][]20[align right]0[]", "")) {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics copy = g.create();
                    copy.setColor(REPORT_OVERLAY);
                    copy.fillRect(0, 0, getWidth(), getHeight());
                    copy.dispose();
                    // A golden glow behind the shield under the mouse;
                    // the shield itself is painted over it.
                    final JLabel shield = shields.get(cardPlayer);
                    if (hovered == cardPlayer && shield != null) {
                        paintGlow(shield, this, g);
                    }
                }
            };
            
            styleReportBox(enemyPanel);
            
            final Image coatOfArms = lib.getScaledNationImage(enemy);
            JLabel coatLabel = new JLabel(new ImageIcon(coatOfArms));
            enemyPanel.add(coatLabel, "spany, aligny top");
            shields.put(enemy, coatLabel);

            JLabel label = Utility.localizedLabel(enemy.getCountryLabel());
            label.setFont(font);
            label.setForeground(enemy.getNationColor());
            enemyPanel.add(label, "span 3, wrap 12");

            if (enemy.isMetropole()) {
                enemyPanel.add(Utility.localizedLabel("report.foreignAffair.metropole"), "span 3, wrap");
            } else if (enemy.isColonial() && enemy.getMotherCountry() != null) {
                enemyPanel.add(Utility.localizedLabel(StringTemplate.template("report.foreignAffair.motherCountry")
                    .addStringTemplate("%nation%", enemy.getMotherCountry().getCountryLabel())), "span 3, wrap");
            }

            if (!ownNation) {
                JLabel stanceLabel = new JLabel(stance);
                stanceLabel.setFont(font);
                enemyPanel.add(stanceLabel, "newline");

                JLabel stanceValue = Utility.localizedLabel(ns.getStance().getNameKey());
                stanceValue.setFont(font);
                stanceValue.setForeground(ImageLibrary.getColor(
                        "color.palette." + stanceColor(ns.getStance())));
                stanceValue.setIcon(new MarkIcon(relationColor(ns.getStance()), false));
                enemyPanel.add(stanceValue);
                addDiplomacy(enemyPanel, enemy, ns, font);
            }

            if (natives) {
                final int known = net.sf.freecol.common.util.CollectionUtils
                    .count(enemy.getColonies(), c -> c.getTile().isExplored());
                enemyPanel.add(Utility.localizedLabel("report.indian.numberOfSettlements"),
                               "newline");
                enemyPanel.add(new JLabel(String.valueOf(known)));
                maxWidth = Math.max(maxWidth, enemyPanel.getPreferredSize().width);
                others.add(enemyPanel);
                continue;
            }
            addStatistic(enemyPanel, numberOfColonies, ns, summaries.values(),
                    NationSummary::getNumberOfSettlements, "", "newline", ownNation);
            addStatistic(enemyPanel, numberOfUnits, ns, summaries.values(),
                    NationSummary::getNumberOfUnits, "", "newline", ownNation);
            addStatistic(enemyPanel, militaryStrength, ns, summaries.values(),
                    NationSummary::getMilitaryStrength, "", "newline", ownNation);
            addStatistic(enemyPanel, navalStrength, ns, summaries.values(),
                    NationSummary::getNavalStrength, "", "newline", ownNation);
            addStatistic(enemyPanel, goldTitle, ns, summaries.values(),
                    NationSummary::getGold, "", "newline", ownNation);

            if (ns.getFoundingFathers() >= 0) {
                addStatistic(enemyPanel, continentalCongress_title, ns, summaries.values(),
                        NationSummary::getFoundingFathers, "", "newline 8", ownNation);
            }
            if (ns.getTax() >= 0) {
                addStatistic(enemyPanel, tax, ns, summaries.values(),
                        NationSummary::getTax, "%", "newline", ownNation);
            }
            if (ns.getSoL() >= 0) {
                addStatistic(enemyPanel, sonsOfLiberty, ns, summaries.values(),
                        NationSummary::getSoL, "%", "newline", ownNation);
            }

            maxWidth = Math.max(maxWidth, enemyPanel.getPreferredSize().width);
            (ownNation || Player.areSiblingStates(me, enemy) ? realm : others).add(enemyPanel);
        }

        final String gridConstraints = "insets 0, gap 24px 12px";
        final MigLayout othersLayout = new MigLayout(gridConstraints, "", "[top]");
        final JPanel othersGrid = new JPanel(othersLayout);
        othersGrid.setOpaque(false);
        for (JPanel p : others) othersGrid.add(p, "grow");
        final MigLayout realmLayout = new MigLayout(gridConstraints, "", "[top]");
        final JPanel realmGrid = new JPanel(realmLayout);
        realmGrid.setOpaque(false);
        for (JPanel p : realm) realmGrid.add(p, "grow");

        // Both grids live in one pane that draws the relation lines of
        // the nation whose shield the mouse points at over the cards.
        final JPanel relationsPane = new JPanel(new MigLayout(
                "wrap 1, insets 0, gap 0 12", "[center]", "")) {
            @Override
            protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                paintRelations(this, g);
            }
        };
        relationsPane.setOpaque(false);
        final MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = playerOf(e.getComponent());
                relationsPane.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                hovered = null;
                relationsPane.repaint();
            }
        };
        if (!natives) for (JLabel shield : shields.values()) shield.addMouseListener(hover);
        reportPanel.add(relationsPane, "alignx center");
        if (!others.isEmpty()) relationsPane.add(othersGrid, "alignx center");
        // The realm box: a frame around our state and its sisters.
        final int realmInset = 2 * (12 + 8);
        final JPanel[] realmBoxRef = { null };
        if (!realm.isEmpty()) {
            JPanel realmBox = new MigPanel(new MigLayout("wrap 1, insets 8 12 12 12, gap 0 10",
                    "[center]", "")) {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics copy = g.create();
                    copy.setColor(REPORT_OVERLAY);
                    copy.fillRect(0, 0, getWidth(), getHeight());
                    copy.dispose();
                }
            };
            styleReportBox(realmBox);
            JLabel realmTitle = Utility.localizedLabel(StringTemplate
                .template("report.foreignAffair.realm")
                .addStringTemplate("%nation%", me.getCountryLabel()));
            realmTitle.setFont(FontLibrary.getScaledFont("normal-bold-small"));
            realmTitle.setForeground(ImageLibrary.getColor("color.palette.Gold"));
            realmBox.add(realmTitle);
            realmBox.add(realmGrid);
            relationsPane.add(realmBox, "alignx center");
            realmBoxRef[0] = realmBox;
        }

        // Set the initial layout before the report becomes visible.
        final int cardWidth = maxWidth;
        final var available = getGUI().getMapViewDimension();
        final int initialWidth = (isFullscreen() && available != null
                && available.width > 0) ? available.width : getWidth();
        final int contentWidth = initialWidth
                - getInsets().left - getInsets().right
                - scrollPane.getInsets().left - scrollPane.getInsets().right
                - reportPanel.getInsets().left - reportPanel.getInsets().right
                - scrollPane.getVerticalScrollBar().getPreferredSize().width
                - 16;
        final java.util.function.IntConsumer reflow = width -> {
            int fit = Math.max(1, (width + 24) / (cardWidth + 24));
            int realmFit = Math.max(1, (width - realmInset + 24) / (cardWidth + 24));
            setColumns(othersLayout, Math.max(1, Math.min(others.size(), fit)), gridConstraints);
            setColumns(realmLayout, Math.max(1, Math.min(realm.size(), realmFit)), gridConstraints);
            // Nested grids keep cached sizes: invalidate them, and their boxes.
            othersGrid.invalidate();
            realmGrid.invalidate();
            if (realmBoxRef[0] != null) realmBoxRef[0].invalidate();
            relationsPane.invalidate();
            reportPanel.invalidate();
        };
        reflow.accept(contentWidth);

        // Reflow the existing MigLayouts when the available width changes.
        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            private int lastWidth = -1;

            @Override
            public void componentResized(ComponentEvent e) {
                int width = e.getComponent().getWidth()
                        - reportPanel.getInsets().left - reportPanel.getInsets().right;
                if (width == lastWidth) return;
                lastWidth = width;
                reflow.accept(width);
                reportPanel.revalidate();
                reportPanel.repaint();
            }
        });
    }

    /**
     * The attitude, trade agreement and negotiation buttons on the card
     * of another colonial governor.
     *
     * @param card The card to add to.
     * @param other The other {@code Player}.
     * @param ns Its {@code NationSummary}.
     * @param font The font of the headings.
     */
    private void addDiplomacy(JPanel card, Player other, NationSummary ns,
                              Font font) {
        final Player me = getMyPlayer();
        final String attitude = ns.getAttitudeKey();
        if (attitude != null) {
            JLabel title = Utility.localizedLabel("report.foreignAffair.attitude");
            title.setFont(font);
            card.add(title, "newline");
            JLabel value = Utility.localizedLabel(attitude);
            value.setFont(font);
            value.setForeground(ImageLibrary.getColor("color.palette."
                + attitudeColor(attitude)));
            card.add(value);
        }
        if (DiplomaticTrade.checkRemote(me, other) != null) return;
        final boolean agreed = me.hasTradeAgreement(other);
        JLabel title, value;
        if (!me.isIndian()) { // Natives have no such agreements
            title = Utility.localizedLabel("model.tradeItem.tradeAgreement.name");
            title.setFont(font);
            card.add(title, "newline");
            value = Utility.localizedLabel((agreed) ? "yes" : "no");
            value.setFont(font);
            value.setForeground(ImageLibrary.getColor("color.palette."
                + ((agreed) ? "Gold" : "GrayMuted")));
            if (agreed) value.setIcon(new MarkIcon(new Color(222, 180, 60), true));
            card.add(value);
        }
        if (me.hasBorderAgreement(other)) {
            title = Utility.localizedLabel("model.tradeItem.border.name");
            title.setFont(font);
            card.add(title, "newline");
            value = Utility.localizedLabel("yes");
            value.setFont(font);
            value.setForeground(ImageLibrary.getColor("color.palette.Gold"));
            value.setIcon(new MarkIcon(new Color(222, 180, 60), true));
            card.add(value);
        }

        final boolean ourTurn = getGame().getCurrentPlayer() == me;
        JButton negotiate = Utility.localizedButton("report.foreignAffair.negotiate");
        negotiate.setEnabled(ourTurn);
        // The answer comes as a message, or as a counter proposal.
        negotiate.addActionListener(ae -> igc().negotiate(other));
        card.add(negotiate, "newline 8, span 3, split 2, growx");
        if (agreed) {
            JButton end = Utility.localizedButton("report.foreignAffair.endTradeAgreement");
            end.setEnabled(ourTurn);
            end.addActionListener(ae -> {
                    if (igc().endTradeAgreement(other)) {
                        summaries.clear();
                        rebuildReport();
                        revalidate();
                        repaint();
                    }
                });
            card.add(end, "growx");
        }
        if (me.isIndian() && !me.atWarWith(other)) {
            JButton war = Utility.localizedButton("nativeMessage.war");
            war.setEnabled(ourTurn);
            war.addActionListener(ae -> {
                    if (igc().goToWar(other)) {
                        summaries.clear();
                        rebuildReport();
                        revalidate();
                        repaint();
                    }
                });
            card.add(war, "growx");
        }
    }

    /** A small round mark for a stance, or a square one for a treaty. */
    private static final class MarkIcon implements javax.swing.Icon {
        private final Color color;
        private final boolean square;

        MarkIcon(Color color, boolean square) {
            this.color = color;
            this.square = square;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(this.color);
            if (this.square) g2.fillRoundRect(x + 1, y + 1, 9, 9, 3, 3);
            else g2.fillOval(x + 1, y + 1, 9, 9);
            g2.setColor(new Color(0, 0, 0, 160));
            if (this.square) g2.drawRoundRect(x + 1, y + 1, 9, 9, 3, 3);
            else g2.drawOval(x + 1, y + 1, 9, 9);
            g2.dispose();
        }

        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 12; }
    }

    private static String attitudeColor(String key) {
        return (key.endsWith("friendly") || key.endsWith("cordial")) ? "GreenMuted"
            : (key.endsWith("neutral")) ? "Gold"
            : (key.endsWith("suspicious")) ? "OrangeMuted"
            : "RedMuted";
    }

    private Player playerOf(Component shield) {
        for (Map.Entry<Player, JLabel> e : shields.entrySet()) {
            if (e.getValue() == shield) return e.getKey();
        }
        return null;
    }

    /**
     * The stance of one nation towards another, as far as we know it.
     *
     * @param a The first {@code Player}.
     * @param b The second {@code Player}.
     * @return The stance, or null if unknown.
     */
    private Stance relation(Player a, Player b) {
        final Player me = getMyPlayer();
        if (a == me) return me.getStance(b);
        if (b == me) {
            NationSummary ns = summaries.get(a);
            return (ns == null) ? me.getStance(a) : ns.getStance();
        }
        NationSummary ns = summaries.get(a);
        return (ns == null) ? null : ns.getRelation(b);
    }

    /**
     * Draw lines from the shield of the hovered nation to every other
     * shield, coloured by their relation.
     *
     * @param pane The pane to draw on.
     * @param g The {@code Graphics} to draw with.
     */
    private void paintRelations(JPanel pane, Graphics g) {
        final Player from = hovered;
        final JLabel fromShield = (from == null) ? null : shields.get(from);
        if (fromShield == null
            || !SwingUtilities.isDescendingFrom(fromShield, pane)) return;
        final Graphics2D g2 = (Graphics2D)g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
        final Point a = centre(fromShield, pane);
        final int ra = shieldRadius(fromShield);
        for (Map.Entry<Player, JLabel> e : shields.entrySet()) {
            final Player to = e.getKey();
            if (to == from
                || !SwingUtilities.isDescendingFrom(e.getValue(), pane)) continue;
            final Stance stance = relation(from, to);
            if (stance == null || stance == Stance.UNCONTACTED) continue;
            final Point b = centre(e.getValue(), pane);
            final int rb = shieldRadius(e.getValue());
            final double dx = b.x - a.x, dy = b.y - a.y;
            final double len = Math.hypot(dx, dy);
            if (len <= ra + rb) continue;
            final int x1 = (int)Math.round(a.x + dx * ra / len),
                y1 = (int)Math.round(a.y + dy * ra / len),
                x2 = (int)Math.round(b.x - dx * rb / len),
                y2 = (int)Math.round(b.y - dy * rb / len);
            final float[] dash = (stance == Stance.CEASE_FIRE)
                ? new float[] { 9f, 6f } : null;
            g2.setColor(new Color(0, 0, 0, 150));
            g2.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND,
                                         BasicStroke.JOIN_ROUND, 10f, dash, 0f));
            g2.drawLine(x1, y1, x2, y2);
            g2.setColor(relationColor(stance));
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND,
                                         BasicStroke.JOIN_ROUND, 10f, dash, 0f));
            g2.drawLine(x1, y1, x2, y2);
            g2.fillOval(x2 - 5, y2 - 5, 10, 10);
        }
        g2.dispose();
    }

    /** The golden glow behind a shield (graphics/heraldry/shield_glow.png). */
    public static final String SHIELD_GLOW = "image.heraldry.shield.glow";
    /**
     * The glow is drawn on an 800 pixel canvas whose central 500 pixels
     * match the 500 pixel canvas of the shield frame.
     */
    private static final int GLOW_CANVAS = 800, FRAME_CANVAS = 500;

    private static int shieldRadius(JLabel shield) {
        final javax.swing.Icon icon = shield.getIcon();
        return (icon == null) ? Math.min(shield.getWidth(), shield.getHeight()) / 2
            : Math.min(icon.getIconWidth(), icon.getIconHeight()) / 2;
    }

    /**
     * Paint the golden glow behind the shield of a label, centred on
     * its icon and scaled like the shield frame.
     *
     * @param shield The {@code JLabel} with the shield.
     * @param card The card the shield lies on, painted with g.
     * @param g The {@code Graphics} to paint with.
     */
    private static void paintGlow(JLabel shield, java.awt.Component card,
                                  Graphics g) {
        final javax.swing.Icon icon = shield.getIcon();
        if (icon == null) return;
        final net.sf.freecol.common.resources.ImageResource res
            = net.sf.freecol.common.resources.ResourceManager
                .getImageResource(SHIELD_GLOW, false);
        if (res == null) return;
        final int size = (int)Math.round(icon.getIconHeight()
            * (double)GLOW_CANVAS / FRAME_CANVAS);
        final Image glow = res.getImage(new java.awt.Dimension(size, size), false);
        if (glow == null) return;
        final Point c = centre(shield, card);
        g.drawImage(glow, c.x - size / 2, c.y - size / 2, null);
    }

    private static Point centre(Component c, Component pane) {
        return SwingUtilities.convertPoint(c, c.getWidth() / 2,
                                           c.getHeight() / 2, pane);
    }

    private static Color relationColor(Stance stance) {
        switch (stance) {
        case ALLIANCE:   return new Color(70, 140, 235);
        case PEACE:      return new Color(70, 190, 90);
        case CEASE_FIRE: return new Color(235, 150, 40);
        case WAR:        return new Color(220, 50, 45);
        default:         return Color.GRAY;
        }
    }

    private static void setColumns(MigLayout layout, int columns, String constraints) {
        layout.setLayoutConstraints("wrap " + columns + ", " + constraints);
        layout.setColumnConstraints("[sg nation,fill]".repeat(columns));
    }
    @Override
    protected boolean shadeReportContent() {
        return false;
    }

    private static String stanceColor(Stance stance) {
        switch (stance) {
        case ALLIANCE:   return "BlueMuted";
        case PEACE:      return "GreenMuted";
        case CEASE_FIRE: return "OrangeMuted";
        case WAR:        return "RedMuted";
        default:         return "GrayMuted";
        }
    }

    private static void addStatistic(JPanel panel, String title,
        NationSummary summary, Collection<NationSummary> summaries,
        ToIntFunction<NationSummary> getter, String suffix, String row,
        boolean ownNation) {

        int n = getter.applyAsInt(summary);
        int[] values = summaries.stream().mapToInt(getter)
                .filter(v -> v >= 0).sorted().toArray();

        String color = "GrayMuted";
        if (n >= 0 && values.length > 0) {
            int m = values.length / 2;
            double median = (values.length % 2 == 0)
                    ? ((double) values[m - 1] + values[m]) / 2
                    : values[m];
            color = n > median ? "GreenMuted" : n < median ? "RedMuted" : "Gold";
        }

        JLabel name = new JLabel(title);
        name.setFont(name.getFont().deriveFont(Font.PLAIN));
        if (ownNation) {
            name.setForeground(ImageLibrary.getColor("color.palette.Gold"));
        }
        panel.add(name, row);

        JLabel value = new JLabel(n < 0 ? "\u2014" : n + suffix);
        value.setFont(value.getFont().deriveFont(Font.PLAIN));
        value.setForeground(ImageLibrary.getColor("color.palette." + color));
        panel.add(value);
    }
}
