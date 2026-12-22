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

package net.sf.freecol.client.gui.tooltip;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.*;
import net.sf.freecol.client.gui.label.UnitLabel;
import net.sf.freecol.client.gui.panel.BuildingOutputLabel;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.*;
import net.sf.freecol.common.model.StringTemplate;

/** Readable current staffing and explicit, read-only production examples. */
public class BuildingToolTip extends JToolTip {
    private final ImageLibrary lib;
    private static final Color TEXT = new Color(242, 229, 199);
    private static final Color GOLD = new Color(250, 208, 119);

    private JLabel text(String value, boolean bold) {
        JLabel label = new JLabel(value);
        label.setForeground(bold ? GOLD : TEXT);
        label.setFont(lib.getScaledFont(bold ? "simple-bold-small" : "simple-plain-small", value));
        return label;
    }
    private JLabel message(String key, boolean bold) { return text(Messages.message(key), bold); }
    private JLabel note(String key, boolean bold) {
        JLabel label = message(key, bold);
        String value = label.getText().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        label.setText("<html><div style='width:" + lib.scaleInt(400) + "px'>" + value + "</div></html>");
        return label;
    }
    private void section(String key) { add(message(key, true), "span, growx, gaptop 8"); }

    public BuildingToolTip(FreeColClient client, Building building) {
        lib = client.getGUI().getFixedImageLibrary();
        // This is a component-based tooltip, not a string tooltip painter.
        setUI(new javax.swing.plaf.basic.BasicToolTipUI() {
            @Override public void paint(Graphics g, JComponent c) {
                g.setColor(new Color(48, 34, 24)); g.fillRect(0, 0, c.getWidth(), c.getHeight());
            }
        });
        setBorder(FreeColImageBorder.woodenPanelBorder);
        MigLayout layout = new MigLayout("ins 12, gap 8 4, wrap 3", "[center][grow,fill][right]", "");
        setLayout(layout);
        JLabel name = text(Messages.getName(building), true);
        name.setFont(name.getFont().deriveFont(Font.BOLD, (float)lib.scaleInt(18)));
        add(name, "span, align center");
        add(text(Messages.message(StringTemplate.template("buildingToolTip.staffing")
            .addAmount("%workers%", building.getUnitCount()).addAmount("%capacity%", building.getUnitCapacity())), false), "span, align center");

        ProductionInfo info = building.getProductionInfo();
        if (info == null) info = new ProductionInfo();
        List<GoodsType> outputs = BuildingProductionPreview.outputTypes(building);
        if (!outputs.isEmpty()) {
            section("buildingToolTip.actual");
            if (!info.getConsumption().isEmpty()) {
                add(new BuildingOutputLabel(client, building, info, true));
                add(text("\u2192", true), "align center");
                add(new BuildingOutputLabel(client, building, info, false));
            } else add(new BuildingOutputLabel(client, building, info, false), "span, align center");
            boolean limited = false;
            for (GoodsType type : outputs) if (BuildingProductionPreview.amount(info.getMaximumProduction(), type)
                > BuildingProductionPreview.amount(info.getProduction(), type)) limited = true;
            if (limited) add(note("buildingToolTip.limited", true), "span");
        }

        section("buildingToolTip.workers");
        if (building.getUnitCount() == 0) add(message("buildingToolTip.noWorkers", false), "span");
        for (Unit unit : building.getUnitList()) {
            add(new UnitLabel(client, unit, true, true));
            String unitName = Messages.getName(unit.getType());
            if (unit.getName() != null) unitName = unit.getName() + " (" + unitName + ")";
            if (building.canTeach()) {
                add(text(unitName, false));
                add(unit.getStudent() == null ? message("buildingToolTip.noStudent", false)
                    : text(unit.getTurnsOfTraining() + "/" + unit.getNeededTurnsOfTraining(), true));
            } else add(text(unitName, false), "span 2");
        }

        UnitType ordinary = building.getSpecification().getDefaultUnitType(building.getOwner());
        UnitType expert = building.getExpertUnitType();
        if (!outputs.isEmpty() && building.getUnitCapacity() > 0 && building.canAddType(ordinary)) {
            section("buildingToolTip.potential");
            add(message("buildingToolTip.workerCount", true));
            add(text(Messages.getName(ordinary), true), "align center");
            add(text(expert == null ? "" : Messages.getName(expert), true), "align center");
            List<Integer> counts = new ArrayList<>();
            for (int n = 0; n <= Math.min(6, building.getUnitCapacity()); n++) counts.add(n);
            if (building.getUnitCapacity() > 6) counts.add(building.getUnitCapacity());
            for (int n : counts) {
                add(text(Integer.toString(n), false));
                add(new BuildingOutputLabel(client, building, BuildingProductionPreview.forecast(building, ordinary, n), false));
                if (expert != null && building.canAddType(expert))
                    add(new BuildingOutputLabel(client, building, BuildingProductionPreview.forecast(building, expert, n), false));
                else add(new JLabel());
            }
            add(note("buildingToolTip.forecastConditions", false), "span, gaptop 6");
        }
        for (GoodsType type : outputs) if (type.isBreedable()
            && building.getColony().getGoodsCount(type) < type.getBreedingNumber()) {
            add(text(Messages.message(StringTemplate.template("buildingToolTip.breeding")
                .addAmount("%number%", type.getBreedingNumber()).addNamed("%goods%", type)), false), "span");
        }
        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS) && !outputs.isEmpty()) {
            List<Modifier> mods = net.sf.freecol.common.util.CollectionUtils.sort(
                building.getProductionModifiers(outputs.get(0), null), Modifier.ascendingModifierIndexComparator);
            for (Modifier modifier : mods) {
                JLabel[] labels = ModifierFormat.getModifierLabels(modifier, null, building.getGame().getTurn());
                boolean first = true;
                for (JLabel label : labels) if (label != null) {
                    label.setForeground(TEXT);
                    add(label, first ? "newline" : ""); first = false;
                }
            }
        }
        setPreferredSize(layout.preferredLayoutSize(this));
    }
}
