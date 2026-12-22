/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel.report;

import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;

/** Counts only: no foreign unit positions or unexplored map information. */
public final class ReportForcesPanel extends ReportPanel {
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
        reportPanel.setLayout(new MigLayout("insets 10, gap 18, aligny top",
            "[220:240:280,fill][300:340:,fill][300:340:,fill]", "[top]"));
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
        leftColumn.add(independenceBox(), "growx");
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
                if (!Specification.DEFAULT_ROLE_ID.equals(au.getRoleId())) unitName += " (" + Messages.getName(au.getRoleId()) + ")";
                p.add(new JLabel(unitName));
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
