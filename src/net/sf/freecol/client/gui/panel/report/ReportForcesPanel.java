/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel.report;

import java.awt.Dimension;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Limit;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Unit;

/** Counts only: no foreign unit positions or unexplored map information. */
public final class ReportForcesPanel extends ReportPanel {
    private static final String GOOD = "color.palette.GreenMuted",
        FAIR = "color.palette.OrangeMuted", BAD = "color.palette.RedMuted";

    private final Player mother;
    private final NationSummary motherSummary;
    private final List<Player> others = new ArrayList<>();
    private final java.util.Map<Player, NationSummary> otherSummaries = new java.util.HashMap<>();

    public ReportForcesPanel(FreeColClient client) {
        super(client, "reportForcesAction");
        mother = getMyPlayer().getMotherCountry();
        if (mother != null) getMyPlayer().clearNationSummary(mother);
        motherSummary = mother == null ? null : igc().nationSummary(mother);
        for (Player p : getGame().getLiveEuropeanPlayerList(getMyPlayer())) {
            if (mother == null || p.getMotherCountry() != mother
                    || !(p.isColonial() || p.isRebel())) continue;
            others.add(p);
            otherSummaries.put(p, igc().nationSummary(p));
        }
        rebuild();
        getGUI().restoreSavedSize(this, new Dimension(Math.round(1180 * getImageLibrary().getScaleFactor()),
            Math.round(790 * getImageLibrary().getScaleFactor())));
    }

    private JPanel box(String columns) {
        JPanel p = new JPanel(new MigLayout("wrap 3, insets 14, gap 8", columns, ""));
        styleReportBox(p);
        return p;
    }

    private void rebuild() {
        reportPanel.removeAll();
        reportPanel.setLayout(new MigLayout("insets 10, gap 18, fillx, aligny top",
            "[220:240:280,fill][300:340:,fill][300:340:,fill]", "[top]"));
        final boolean king = mother != null
            && (getMyPlayer().isColonial() || getMyPlayer().isRebel());
        if (king) {
            JPanel top = new JPanel(new MigLayout("insets 0, gap 18, fillx",
                "[330!, fill][grow, fill]", "[top]"));
            top.setOpaque(false);
            top.add(readyBox(), "aligny top");
            top.add(attackBox(), "aligny top");
            reportPanel.add(top, "span, growx, w 100:100:, wrap");
        }
        JPanel sidebar = box("[grow,fill]");
        sidebar.add(heading("report.forces.otherColonies"), "span, wrap 12");
        if (others.isEmpty()) {
            var empty = Utility.localizedTextArea("report.forces.noOthers", 22);
            empty.setOpaque(false);
            sidebar.add(empty, "span, growx, wrap");
        }
        for (Player p : others) {
            JPanel card = new JPanel(new MigLayout("wrap 2, insets 4, gap 6", "[][grow,fill]", ""));
            card.setOpaque(false);
            card.add(crest(p, 32, 40), "spany 2, aligny top");
            JLabel name = Utility.localizedLabel(p.getCountryLabel());
            name.setForeground(p.getNationColor());
            name.setFont(name.getFont().deriveFont(Font.BOLD));
            card.add(name, "wrap");
            NationSummary ns = otherSummaries.get(p);
            card.add(Utility.localizedLabel(ns == null ? "report.forces.unavailable"
                : ns.getStance().getNameKey()), "wrap");
            if (ns != null) {
                statistic(card, "report.foreignAffair.militaryStrength", ns.getMilitaryStrength());
                statistic(card, "report.foreignAffair.navalStrength", ns.getNavalStrength());
            }
            sidebar.add(card, "span, growx, wrap");
            sidebar.add(new JSeparator(), "span, growx, wrap 8");
        }
        JPanel leftColumn = new JPanel(new MigLayout("wrap 1, insets 0, gapy 18",
            "[grow,fill]", "[top]"));
        leftColumn.setOpaque(false);
        if (!king) leftColumn.add(independenceBox(), "growx");
        leftColumn.add(sidebar, "growx");
        reportPanel.add(leftColumn, "aligny top");
        NationSummary own = new NationSummary(getMyPlayer(), getMyPlayer());
        reportPanel.add(forces(getMyPlayer(), "report.forces.ours", own, false), "aligny top");
        if (mother != null) {
            reportPanel.add(forces(mother, getMyPlayer().getPlayerType() == Player.PlayerType.INDEPENDENT
                ? "report.forces.formerMother" : "report.forces.mother", motherSummary, true), "aligny top");
        } else {
            JPanel missing = box("[grow,fill]");
            missing.add(Utility.localizedLabel("report.forces.noMother"), "span");
            reportPanel.add(missing, "aligny top");
        }
        revalidate(); repaint();
    }

    /** The names of some settlements. */
    private static String names(List<Colony> colonies) {
        return colonies.stream().map(Colony::getName)
            .collect(java.util.stream.Collectors.joining(", "));
    }

    /** A soldier, a dragoon or artillery; a scout has only his horse. */
    private static boolean isArmed(Unit u) {
        return !u.isNaval() && (u.hasAbility(Ability.BOMBARD) || (u.isArmed()
                && u.getRole().getRequiredGoodsList().stream()
                    .anyMatch(ag -> !ag.getType().isBreedable())));
    }

    private static List<Unit> getArmed(Colony colony) {
        return colony.getTile().getUnits().filter(ReportForcesPanel::isArmed)
            .collect(java.util.stream.Collectors.toList());
    }

    /** How many soldiers we can make here with what lies in store. */
    private int getRecruits(Colony colony) {
        final Role soldier = getSpecification().getRole("model.role.soldier");
        int n = (int)colony.getAllUnitsList().stream()
            .filter(u -> u.isPerson() && !isArmed(u) && u.roleIsAvailable(soldier)).count();
        for (AbstractGoods ag : soldier.getRequiredGoodsList()) {
            n = Math.min(n, colony.getGoodsCount(ag.getType()) / ag.getAmount());
        }
        return n;
    }

    /** What we have and what we still need to become independent. */
    private JPanel readyBox() {
        JPanel p = new JPanel(new MigLayout("wrap 2, insets 14, gap 8 4",
            "[][grow, fill]", ""));
        styleReportBox(p);
        p.add(heading(getMyPlayer().isColonial() ? "report.forces.ready"
            : "report.forces.defence"), "span, wrap 8");
        final List<Colony> colonies = getMyPlayer()
            .getSortedColonies(getClientOptions().getColonyComparator());
        if (getMyPlayer().isColonial()) {
            final List<Limit> limits = new ArrayList<>(getSpecification()
                .getEvent("model.event.declareIndependence").getLimitValues());
            limits.sort(Comparator.comparing(l -> !l.getId().endsWith(".rebels")));
            for (Limit limit : limits) {
                final boolean good = limit.evaluate(getMyPlayer());
                final int need = limit.getRightHandSide().getValue(getGame());
                if (limit.getId().endsWith(".rebels")) {
                    point(p, (good) ? GOOD : BAD,
                        StringTemplate.template("report.forces.ready.support")
                            .addAmount("%percent%", getMyPlayer().getSoL())
                            .addAmount("%need%", need),
                        (good) ? null : Messages.message("report.forces.ready.support.how"));
                } else if (limit.getId().endsWith(".coastalColonies")) {
                    point(p, (good) ? GOOD : BAD, StringTemplate
                        .template((good) ? "report.forces.ready.coast" : limit.getDescriptionKey())
                            .addAmount("%limit%", need), null);
                } else if (!good) {
                    point(p, BAD, StringTemplate.template(limit.getDescriptionKey())
                        .addAmount("%limit%", need), null);
                }
            }
        }
        final List<Colony> unarmed = new ArrayList<>(), open = new ArrayList<>();
        final List<String> arms = new ArrayList<>();
        int recruits = 0;
        for (Colony c : colonies) {
            if (getArmed(c).isEmpty()) unarmed.add(c);
            if (c.getStockade() == null) open.add(c);
            final int n = getRecruits(c);
            if (n > 0) arms.add(c.getName() + " " + n);
            recruits += n;
        }
        if (!colonies.isEmpty()) {
            point(p, (unarmed.isEmpty()) ? GOOD : BAD,
                StringTemplate.template((unarmed.isEmpty()) ? "report.forces.ready.armed"
                    : "report.forces.ready.unarmed").addAmount("%number%", unarmed.size()),
                (unarmed.size() == colonies.size()) ? null : names(unarmed));
            point(p, (open.isEmpty()) ? GOOD : FAIR,
                StringTemplate.template((open.isEmpty()) ? "report.forces.ready.walled"
                    : "report.forces.ready.open").addAmount("%number%", open.size()),
                (open.size() == colonies.size()) ? null : names(open));
            point(p, (recruits > 0) ? GOOD : FAIR,
                StringTemplate.template((recruits > 0) ? "report.forces.ready.muskets"
                    : "report.forces.ready.noMuskets").addAmount("%number%", recruits),
                String.join(", ", arms));
        }
        p.add(new JSeparator(), "span, growx, gapy 6 4");
        for (boolean naval : new boolean[] { false, true }) {
            p.add(Utility.localizedLabel((naval) ? "report.forces.atSea"
                : "report.forces.onLand"), "span, split 2, growx, wmin 0");
            final int king = (motherSummary == null) ? -1 : (naval)
                ? motherSummary.getNavalStrength() : motherSummary.getMilitaryStrength();
            p.add(Utility.localizedLabel(StringTemplate.template("report.forces.compare")
                    .addAmount("%ours%", getMyPlayer().calculateStrength(naval))
                    .addName("%king%", (king < 0) ? "?" : Integer.toString(king))));
        }
        return p;
    }

    /** One point of the list, with more about it below. */
    private void point(JPanel p, String color, StringTemplate text, String more) {
        final Color c = ImageLibrary.getColor(color);
        final int size = Math.round(12 * getImageLibrary().getScaleFactor());
        p.add(new JLabel(new Icon() {
                @Override public int getIconWidth() { return size; }
                @Override public int getIconHeight() { return size; }
                @Override public void paintIcon(java.awt.Component k, Graphics g, int x, int y) {
                    final Graphics2D g2 = (Graphics2D)g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(c);
                    g2.fillOval(x, y, size, size);
                    g2.dispose();
                }
            }), "aligny top, gaptop 5");
        final javax.swing.JTextArea what = Utility.localizedTextArea(text, 24);
        what.setOpaque(false);
        p.add(what, "growx, wmin 0");
        if (more != null && !more.isEmpty()) {
            final javax.swing.JTextArea area = Utility.getDefaultTextArea(more, 24);
            area.setOpaque(false);
            area.setForeground(ImageLibrary.getColor("color.palette.BrownLightest"));
            p.add(area, "skip, growx, wmin 0");
        }
    }

    /** For each settlement who defends it, and if he holds when the king attacks. */
    private JPanel attackBox() {
        JPanel p = new JPanel(new MigLayout("wrap 6, insets 14, gap 12 6",
            "[grow, fill][right][grow, fill][][60:100:, grow, fill]["
                + Math.round(46 * getImageLibrary().getScaleFactor()) + "!, right]", ""));
        styleReportBox(p);
        p.add(heading("report.forces.attack"), "span, wrap 8");
        for (String s : new String[] { "settlement", "support", "defender", "wall" }) {
            p.add(quiet(Utility.localizedLabel("report.forces.attack." + s)));
        }
        p.add(quiet(Utility.localizedLabel("report.forces.attack.holds")), "span 2");
        p.add(new JSeparator(), "span, growx");
        final List<Colony> colonies = getMyPlayer()
            .getSortedColonies(getClientOptions().getColonyComparator());
        if (colonies.isEmpty()) {
            p.add(Utility.localizedLabel("report.forces.noColonies"), "span");
        }
        for (Colony colony : colonies) {
            final int support = Math.max(0, Math.min(100, colony.getSonsOfLiberty()));
            final String tip = Messages.message(StringTemplate
                .template("report.forces.support.tooltip")
                .addAmount("%independent%", support).addAmount("%loyal%", 100 - support));
            JButton link = Utility.getLinkButton(colony.getName(), null, colony.getId());
            link.setHorizontalAlignment(JButton.LEADING);
            link.addActionListener(this);
            link.setToolTipText(tip);
            p.add(link, "growx, wmin 0");
            JLabel sol = new JLabel(support + "%");
            sol.setToolTipText(tip);
            p.add(sol);

            final NationSummary.Attack attack = (motherSummary == null) ? null
                : motherSummary.getAttack(colony);
            final List<Unit> armed = getArmed(colony);
            final Unit unit = (attack == null) ? null
                : getGame().getFreeColGameObject(attack.defender, Unit.class);
            final JLabel who;
            if (armed.isEmpty()) {
                who = Utility.localizedLabel("report.forces.attack.nobody");
                who.setForeground(ImageLibrary.getColor(BAD));
            } else {
                final Unit u = (unit == null) ? armed.get(0) : unit;
                String name = (u.hasDefaultRole()) ? Messages.getName(u.getType())
                    : Messages.getName(u.getRole());
                final int others = armed.size() - ((armed.contains(u)) ? 1 : 0);
                if (others > 0) name += " (+" + others + ")";
                who = new JLabel(name);
            }
            if (unit != null) who.setToolTipText(Messages.message(unit.getLabel()));
            p.add(who, "wmin 0");

            final Building wall = colony.getStockade();
            final JLabel w = (wall == null)
                ? Utility.localizedLabel("report.forces.attack.noWall")
                : new JLabel(Messages.getName(wall.getType()));
            if (wall == null) w.setForeground(ImageLibrary.getColor(FAIR));
            p.add(w);

            final int holds = (attack == null) ? -1 : attack.holds;
            p.add(new Bar(holds), "growx, h " + Math.round(14
                    * getImageLibrary().getScaleFactor()) + "!");
            p.add(new JLabel((holds < 0) ? "?" : holds + "%"), "alignx right");
        }
        final javax.swing.JTextArea note
            = Utility.localizedTextArea("report.forces.attack.note", 50);
        note.setOpaque(false);
        note.setForeground(ImageLibrary.getColor("color.palette.BrownLightest"));
        p.add(note, "span, growx, w 100:100:, gapy 8");
        return p;
    }

    private static JLabel quiet(JLabel label) {
        label.setForeground(ImageLibrary.getColor("color.palette.BrownLightest"));
        return label;
    }

    /** A part of hundred as a bar. */
    private static final class Bar extends javax.swing.JComponent {

        private final int percent;

        private Bar(int percent) { this.percent = percent; }

        /** {@inheritDoc} */
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(ImageLibrary.getColor("color.palette.BrownDarkest"));
            g.fillRect(0, 0, getWidth(), getHeight());
            if (this.percent <= 0) return;
            g.setColor(ImageLibrary.getColor((this.percent >= 50) ? GOOD
                    : (this.percent >= 25) ? FAIR : BAD));
            g.fillRect(0, 0, getWidth() * this.percent / 100, getHeight());
        }
    }

    private JPanel independenceBox() {
        JPanel p = box("[grow,fill][right][right]");
        p.add(heading("report.forces.support"), "span, wrap 10");
        p.add(new JLabel());
        p.add(Utility.localizedLabel("report.forces.independent"));
        p.add(Utility.localizedLabel("report.forces.loyal"), "wrap");
        // Use the game's national support calculation, also used to allow independence.
        supportRow(p, heading("report.forces.overall"), getMyPlayer().getSoL());
        p.add(new JSeparator(), "span, growx, wrap");
        List<Colony> colonies = getMyPlayer().getSortedColonies(getClientOptions().getColonyComparator());
        if (colonies.isEmpty()) {
            p.add(Utility.localizedLabel("report.forces.noColonies"), "span, wrap");
        }
        for (Colony colony : colonies) {
            JButton link = Utility.getLinkButton(colony.getName(), null, colony.getId());
            link.addActionListener(this);
            supportRow(p, link, colony.getSonsOfLiberty());
        }
        return p;
    }

    private void supportRow(JPanel p, javax.swing.JComponent name, int support) {
        int independent = Math.max(0, Math.min(100, support));
        int loyal = 100 - independent;
        String tooltip = Messages.message(StringTemplate.template("report.forces.support.tooltip")
            .addAmount("%independent%", independent).addAmount("%loyal%", loyal));
        name.setToolTipText(tooltip);
        p.add(name, "growx, wmin 0");
        JLabel rebels = new JLabel(independent + "%");
        rebels.setForeground(ImageLibrary.getColor("color.palette.GreenLight"));
        rebels.setToolTipText(tooltip);
        p.add(rebels, "alignx right");
        JLabel loyalists = new JLabel(loyal + "%");
        loyalists.setForeground(ImageLibrary.getColor("color.palette.Gold"));
        loyalists.setToolTipText(tooltip);
        p.add(loyalists, "alignx right, wrap");
    }

    private JLabel crest(Player p, int w, int h) {
        return new JLabel(new ImageIcon(getImageLibrary().getNationImage(p,
            new Dimension(Math.round(w * getImageLibrary().getScaleFactor()),
                Math.round(h * getImageLibrary().getScaleFactor())))));
    }

    private JLabel heading(String key) {
        JLabel label = Utility.localizedLabel(key);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        return label;
    }

    private void statistic(JPanel p, String key, int value) {
        p.add(Utility.localizedLabel(key), "span, split 2, growx");
        p.add(new JLabel(value < 0 ? "?" : Integer.toString(value)), "alignx right, wrap");
    }

    private JPanel forces(Player owner, String title, NationSummary summary, boolean homeland) {
        JPanel p = box("[center][grow,fill][right]");
        p.add(heading(title), "span, alignx center, wrap");
        p.add(crest(owner, 76, 86), "span, alignx center, wrap");
        JLabel name = Utility.localizedLabel(owner.getCountryLabel());
        name.setForeground(owner.getNationColor());
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        p.add(name, "span, alignx center, wrap 8");
        if (homeland) p.add(Utility.localizedLabel("report.forces.includesReserve"), "span, alignx center, wrap 10");
        List<AbstractUnit> units = summary == null ? null : summary.getArmedForces();
        for (boolean naval : new boolean[]{false, true}) {
            p.add(heading(naval ? "report.forces.navy" : "report.forces.army"), "span, wrap");
            p.add(new JSeparator(), "span, growx, wrap");
            if (summary != null) statistic(p, naval ? "report.foreignAffair.navalStrength"
                : "report.foreignAffair.militaryStrength", naval ? summary.getNavalStrength() : summary.getMilitaryStrength());
            if (units == null) {
                p.add(Utility.localizedLabel("report.forces.unavailable"), "span, wrap 12");
                continue;
            }
            List<AbstractUnit> section = new ArrayList<>();
            for (AbstractUnit au : units) if (au.getNumber() > 0 && au.getType(getSpecification()).isNaval() == naval) section.add(au);
            section.sort(Comparator.comparing(AbstractUnit::getId).thenComparing(AbstractUnit::getRoleId));
            if (section.isEmpty()) p.add(Utility.localizedLabel("none"), "span, wrap 12");
            for (AbstractUnit au : section) {
                JLabel icon = new JLabel(new ImageIcon(getImageLibrary().getSmallUnitTypeImage(
                    au.getType(getSpecification()), owner, au.getRoleId(), false)));
                icon.setToolTipText(au.getDescription());
                p.add(icon);
                String unitName = Messages.getName(au.getType(getSpecification()));
                if (!Specification.DEFAULT_ROLE_ID.equals(au.getRoleId())
                    && !unitName.equals(Messages.getName(au.getRoleId()))) unitName += " (" + Messages.getName(au.getRoleId()) + ")";
                p.add(new JLabel(unitName), "wmin 0");
                p.add(new JLabel(Integer.toString(au.getNumber())), "alignx right, wrap");
            }
        }
        return p;
    }

    @Override public void nationalIdentityChanged() {
        if (getMyPlayer().getPlayerType() == Player.PlayerType.INDEPENDENT) {
            getGUI().removeComponent(this);
            return;
        }
        rebuild(); super.nationalIdentityChanged();
    }
}
