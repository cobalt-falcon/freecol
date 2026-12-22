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

import java.awt.Dimension;

import static net.sf.freecol.common.util.CollectionUtils.appendToMapList;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.awt.Font;
import java.awt.Graphics;
import java.awt.image.BufferedImage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.label.GoodsLabel;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.ImageUtils;


/**
 * This panel displays a unit Report.
 */
public abstract class ReportUnitPanel extends ReportPanel {

    /** Simple comparator to order miscellaneous locations. */
    private static final Comparator<Location> locationComparator
        = new Comparator<Location>() {
                public int compare(Location l1, Location l2) {
                    return l1.getId().compareTo(l2.getId());
                }
            };

    /**
     * Comparator to order abstract unit lists with most common
     * type+role first.
     */
    private static final Comparator<AbstractUnit> auComparator
        = Comparator.comparingInt(AbstractUnit::getNumber).reversed();

    /** Where are the players reportable units? */
    private final Map<Location, List<Unit>> where = new HashMap<>();
    
    /** Count the number of units of each type+role. */
    private final List<AbstractUnit> reportables = new ArrayList<>();

    
    /** Locations in the order to display them. */
    private final List<Location> orderedLocations = new ArrayList<>();
    
    /** Whether to show colonies even if no selected units are present. */
    private boolean showColonies = false;

    /** Whether to use the military/naval overview layout. */
    private final boolean overview;


    /**
     * The constructor that will add the items to this panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param key The report name key.
     * @param showColonies Whether to show colonies with no selected units.
     */
    protected ReportUnitPanel(FreeColClient freeColClient, String key,
                              boolean showColonies) {
        super(freeColClient, key);

        this.showColonies = showColonies;
        this.overview = "reportMilitaryAction".equals(key)
                || "reportNavalAction".equals(key);

        gatherData();

        if (overview) {
            prepareOverviewChrome();
            displayOverview();
        } else {
            // Preserve the original layout for other unit reports (Cargo).
            this.reportPanel.setLayout(new MigLayout("fillx, wrap 12", "", ""));
            display();
        }
    }


    @Override
    protected boolean shadeReportContent() {
        return !overview;
    }

    @Override public void nationalIdentityChanged() {
        reportPanel.removeAll();
        if (overview) displayOverview(); else display();
        super.nationalIdentityChanged();
    }

    /** Shade only the individual overview boxes, not the surrounding report. */
    private JPanel createShadedReportBox(MigLayout layout) {
        JPanel box = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics copy = g.create();
                copy.setColor(REPORT_OVERLAY);
                copy.fillRect(0, 0, getWidth(), getHeight());
                copy.dispose();
            }
        };
        styleReportBox(box);
        return box;
    }

    /** Fit the coat of arms beside the force summaries without distortion. */
    private JLabel createNationCoatOfArmsLabel(Player player) {
        final int maxWidth = 160;
        final int maxHeight = 170;
        BufferedImage image = getImageLibrary().getNationImage(player,
            new Dimension(maxWidth,maxHeight), 8, .75f);
        JLabel label = new JLabel(image == null ? null : new ImageIcon(image));
        label.setOpaque(false);
        return label;
    }

    /**
     * Keep the overview reports visually light: no outer frame or large
     * enclosing overlay, only the individual information boxes are shaded.
     */
    private void prepareOverviewChrome() {
        reportPanel.setOpaque(false);
        reportPanel.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.setViewportBorder(null);
        scrollPane.getViewport().setOpaque(false);
    }

    private final void gatherData() {
        // Add entries to where and reportables for the players units
        final Player player = getMyPlayer();
        for (Unit u : transform(player.getUnits(), u -> isReportable(u))) {
            appendToMapList(this.where, u.getLocation().up(), u);
            AbstractUnit au = find(this.reportables, AbstractUnit.matcher(u));
            if (au == null) {
                this.reportables.add(new AbstractUnit(u.getType(),
                        u.getRole().getId(), 1));
            } else {
                au.addToNumber(1);
            }
        }
        this.reportables.sort(auComparator);

        // Build a list of locations, colonies first, then Europe, then other
        this.orderedLocations.addAll(transform(this.where.keySet(),
                l -> !(l instanceof Colony || l instanceof Europe),
                Function.<Location>identity(), locationComparator));
        Europe europe = player.getEurope();
        if (europe != null) this.orderedLocations.add(0, europe);
        List<Colony> colonies = player.getSortedColonies(getClientOptions()
            .getColonyComparator());
        this.orderedLocations.addAll(0, colonies);
    }

    /**
     * Shared layout for the military and naval advisors.
     * The original display() is retained for other unit reports.
     */
    private void displayOverview() {
        final Player player = getMyPlayer();

        reportPanel.setLayout(new MigLayout(
                "wrap 1, insets 0, alignx center, aligny top, gapy 12",
                "[center]", ""));

        final JPanel topRow = new JPanel(new MigLayout(
                "insets 0, gapx 18, aligny top",
                "[][center]", ""));
        topRow.setOpaque(false);
        topRow.add(createNationCoatOfArmsLabel(player), "aligny top");

        // Equal-width summaries of our forces.
        final JPanel summaries = new JPanel(new MigLayout(
                "insets 0, gapx 16", "[fill]", "[fill]"));
        summaries.setOpaque(false);
        summaries.add(createForcesBox(
                Utility.localizedLabel(player.getForcesLabel()),
                reportables, true), "grow");

        topRow.add(summaries, "aligny top");
        reportPanel.add(topRow, "alignx center");

        // One column per actually present type/role combination.
        // Keep the original order of colonies, Europe and other locations.
        final List<AbstractUnit> types = new ArrayList<>();
        for (AbstractUnit au : reportables) {
            if (au.getNumber() > 0) types.add(au);
        }

        final int columns = types.size() + 2;
        final JPanel table = createShadedReportBox(new MigLayout(
                "wrap " + columns + ", hidemode 3, gap 12px 4px",
                "[left]" + "[center]".repeat(types.size()) + "[center]",
                "[center]"));

        JLabel locationHeader = new JLabel(
                Messages.containsKey("location") ? Messages.message("location") : "");
        locationHeader.setFont(locationHeader.getFont().deriveFont(Font.BOLD));
        table.add(locationHeader);

        for (AbstractUnit au : types) {
            JLabel icon = createUnitTypeLabel(au);
            icon.setText(null);
            icon.setToolTipText(unitTypeName(au));
            table.add(icon, "align center");
        }
        table.add(new JLabel(), "wrap");
        table.add(new JSeparator(JSeparator.HORIZONTAL), "span, growx, wrap");

        for (Location loc : orderedLocations) {
            List<Unit> present = where.get(loc);
            if (present == null) {
                present = Collections.emptyList();
            } else {
                present = sort(present, Unit.typeRoleComparator);
            }
            if (!showColonies && present.isEmpty()) continue;

            final String locName = Messages.message(loc.getLocationLabelFor(player));
            JButton locationButton = Utility.getLinkButton(locName, null, loc.getId());
            locationButton.addActionListener(this);
            table.add(locationButton, "alignx left");

            for (AbstractUnit au : types) {
                int count = 0;
                for (Unit u : present) {
                    if (au.getType(getSpecification()).equals(u.getType())
                            && au.getRoleId().equals(u.getRole().getId())) {
                        count++;
                    }
                }
                JLabel value = new JLabel(Integer.toString(count));
                if (count == 0) {
                    // Reuse the existing zero-unit styling.
                    value.setForeground(java.awt.Color.GRAY);
                }
                table.add(value, "align center");
            }

            // Preserve the original individual unit and cargo controls.
            // Details are collapsed initially so the overview stays compact.
            if (present.isEmpty()) {
                table.add(new JLabel(), "wrap");
            } else {
                final JPanel details = createLocationDetails(present);
                final JButton toggle = new JButton("+");
                toggle.setToolTipText(locName);
                details.setVisible(false);
                toggle.addActionListener(e -> {
                    boolean show = !details.isVisible();
                    details.setVisible(show);
                    toggle.setText(show ? "-" : "+");
                    reportPanel.revalidate();
                    reportPanel.repaint();
                });
                table.add(toggle, "wrap");
                table.add(details, "span, growx, wrap");
            }
        }

        reportPanel.add(table, "alignx center");
        revalidate();
        repaint();
    }

    /** Create a summary using the existing unit images and localized names. */
    private JPanel createForcesBox(JLabel title, List<AbstractUnit> units,
                                   boolean ownForces) {
        final JPanel box = createShadedReportBox(new MigLayout(
                "wrap 3, gap 8px 4px", "[center][grow,fill][right]", ""));

        title.setFont(title.getFont().deriveFont(Font.BOLD));
        box.add(title, "span, alignx center, wrap");
        box.add(new JSeparator(JSeparator.HORIZONTAL), "span, growx, wrap");

        boolean hasUnits = false;
        for (AbstractUnit au : units) {
            if (au.getNumber() <= 0) continue;
            hasUnits = true;
            JLabel icon = createUnitTypeLabel(au);
            icon.setText(null);
            box.add(icon);
            box.add(new JLabel(unitTypeName(au)));
            box.add(new JLabel(Integer.toString(au.getNumber())), "alignx right");
        }
        if (!hasUnits) {
            box.add(Utility.localizedLabel("none"), "span, alignx center");
        }
        if (ownForces) {
            for (var component : box.getComponents()) {
                if (component instanceof JLabel) {
                    component.setForeground(ImageLibrary.getColor("color.palette.Gold"));
                }
            }
        }
        return box;
    }

    /** Include the role when it is different from the default role. */
    private String unitTypeName(AbstractUnit au) {
        String name = Messages.getName(au.getType(getSpecification()));
        String roleId = au.getRoleId();
        if (roleId != null && !Specification.DEFAULT_ROLE_ID.equals(roleId)
                && Messages.containsKey(Messages.nameKey(roleId))) {
            name += " (" + Messages.getName(roleId) + ")";
        }
        return name;
    }

    @Override
    protected JLabel createUnitTypeLabel(AbstractUnit au) {
        JLabel label = super.createUnitTypeLabel(au);
        ImageIcon icon = (ImageIcon) label.getIcon();
        if (icon.getImage() instanceof BufferedImage) {
            label.setIcon(new ImageIcon(ImageUtils.createShadowedImage(
                    (BufferedImage) icon.getImage(), 8, 0.75f)));
        }
        return label;
    }

    /** Original unit buttons, with cargo and embarked units for carriers. */
    private JPanel createLocationDetails(List<Unit> present) {
        final JPanel details = new JPanel(new MigLayout(
                "insets 4, wrap 12, gap 4px", "", ""));
        details.setOpaque(false);
        final FreeColClient fcc = getFreeColClient();

        for (Unit u : present) {
            JButton unitButton = getUnitButton(u);
            if (u.isCarrier()) {
                details.add(unitButton, "newline, sg");
                for (Goods goods : u.getGoodsList()) {
                    details.add(new GoodsLabel(fcc, goods));
                }
                for (Unit unitLoaded : u.getUnitList()) {
                    details.add(new UnitLabel(fcc, unitLoaded, true));
                }
            } else {
                details.add(unitButton, "sg");
            }
        }
        return details;
    }

    private final void display() {
        final Player player = getMyPlayer();
        // Display our units
        reportPanel.add(Utility.localizedLabel(player.getForcesLabel()),
                        NL_SPAN_SPLIT_2);
        reportPanel.add(new JSeparator(JSeparator.HORIZONTAL), "growx");
        for (AbstractUnit au : this.reportables) {
            if (au.getNumber() <= 0) continue;
            reportPanel.add(createUnitTypeLabel(au), "sg");
        }

        // Display again by location
        for (Location loc : orderedLocations) {
            List<Unit> present = this.where.get(loc);
            if (present == null) {
                present = Collections.<Unit>emptyList();
            } else {
                present = sort(present, Unit.typeRoleComparator);
            }
            if (!this.showColonies && present.isEmpty()) continue;
            String locName = Messages.message(loc.getLocationLabelFor(player));
            JButton button = Utility.getLinkButton(locName, null, loc.getId());
            button.addActionListener(this);
            this.reportPanel.add(button, NL_SPAN_SPLIT_2);
            this.reportPanel.add(new JSeparator(JSeparator.HORIZONTAL),
                                 "growx");
            if (present.isEmpty()) {
                this.reportPanel.add(Utility.localizedLabel("none"), "sg");
            } else {
                final FreeColClient fcc = getFreeColClient();
                for (Unit u : sort(present, Unit.typeRoleComparator)) {
                    JButton unitButton = getUnitButton(u);
                    if (u.isCarrier()) {
                        this.reportPanel.add(unitButton, "newline, sg");
                        for (Goods goods : u.getGoodsList()) {
                            GoodsLabel goodsLabel = new GoodsLabel(fcc, goods);
                            this.reportPanel.add(goodsLabel);
                        }
                        for (Unit unitLoaded : u.getUnitList()) {
                            UnitLabel unitLoadedLabel
                                = new UnitLabel(fcc, unitLoaded, true);
                            this.reportPanel.add(unitLoadedLabel);
                        }
                    } else {
                        this.reportPanel.add(unitButton, "sg");
                    }
                }
            }
        }

        revalidate();
        repaint();
    }

    /**
     * Get a button for a unit.
     *
     * @param unit The {@code Unit} that needs a button.
     * @return A suitable {@code JButton}.
     */
    private JButton getUnitButton(Unit unit) {
        ImageIcon icon = new ImageIcon(ImageUtils.createShadowedImage(
                getImageLibrary().getScaledUnitImage(unit), 8, 0.75f));
        JButton button = Utility.getLinkButton("", icon,
                                               unit.getLocation().up().getId());
        button.addActionListener(this);
        StringTemplate tip = StringTemplate.label("\n")
                                           .addStringTemplate(unit.getLabel());
        if (unit.getDestination() != null) {
            tip.addStringTemplate(unit.getDestinationLabel());
        }
        Utility.localizeToolTip(button, tip);
        return button;
    }


    // To be implemented by specific unit panels.

    /**
     * Is this unit from the player's units reportable?
     *
     * @param unit The {@code Unit} to check.
     * @return True if the unit should appear in this panel.
     */
    protected abstract boolean isReportable(Unit unit);

    /**
     * Is a unit type and role reportable as a combination usable by
     * the player?
     *
     * @param unitType The {@code UnitType} to check.
     * @param role The {@code Role} to check.
     * @return True if the unit type and role should appear in this panel.
     */
    protected abstract boolean isReportable(UnitType unitType, Role role);
    
}
