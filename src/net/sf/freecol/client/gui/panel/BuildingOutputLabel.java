/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.BuildingProductionPreview;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.*;

/** Explicit numbers rather than a stack of tiny overlapping goods images. */
public final class BuildingOutputLabel extends JPanel {
    public BuildingOutputLabel(FreeColClient client, Building building, ProductionInfo info, boolean consumption) {
        this(client, building, info, consumption, false);
    }
    public BuildingOutputLabel(FreeColClient client, Building building, ProductionInfo info, boolean consumption, boolean detailed) {
        setLayout(new MigLayout("ins 0, gap 3, align center", "", "[center]"));
        setUI(new javax.swing.plaf.basic.BasicPanelUI());
        setOpaque(false);
        var lib = client.getGUI().getFixedImageLibrary();
        var goods = consumption ? info.getConsumption() : info.getProduction();
        java.util.List<GoodsType> types = consumption ? new java.util.ArrayList<>()
            : BuildingProductionPreview.outputTypes(building);
        if (consumption) for (AbstractGoods g : goods) if (!types.contains(g.getType())) types.add(g.getType());
        for (GoodsType type : types) {
            int amount = BuildingProductionPreview.amount(goods, type);
            JLabel number = new JLabel(Integer.toString(amount), new ImageIcon(lib.getGoodsTypeImage(type,
                lib.scale(new Dimension(22, 22)))), SwingConstants.LEADING) {
                    @Override public JToolTip createToolTip() {
                        return detailed ? new net.sf.freecol.client.gui.tooltip.BuildingToolTip(client, building) : super.createToolTip();
                    }
                };
            number.setFont(lib.getScaledFont("simple-bold-small", null).deriveFont(Font.BOLD,
                (float)lib.scaleInt(15)));
            number.setForeground(amount > 0 ? new Color(248, 230, 175) : new Color(185, 176, 156));
            if (!consumption && BuildingProductionPreview.amount(info.getMaximumProduction(), type) > amount)
                number.setForeground(new Color(255, 166, 104));
            number.setToolTipText(Messages.getName(type) + ": " + amount + " " + Messages.message("buildingToolTip.perTurn"));
            add(number);
        }
        JLabel turns = new JLabel(Messages.message("buildingToolTip.perTurn")) {
            @Override public JToolTip createToolTip() {
                return detailed ? new net.sf.freecol.client.gui.tooltip.BuildingToolTip(client, building) : super.createToolTip();
            }
        };
        if (detailed) turns.setToolTipText(" ");
        turns.setFont(lib.getScaledFont("simple-plain-tiny", turns.getText()));
        turns.setForeground(new Color(210, 199, 177));
        add(turns);
    }
}
