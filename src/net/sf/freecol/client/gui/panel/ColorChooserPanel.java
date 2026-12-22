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

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.AlphaComposite;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.Icon;
import javax.swing.JPopupMenu;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.heraldry.NationalIdentity;
import net.sf.freecol.common.resources.ResourceManager;


/**
 * This class represents a panel that holds a JColorChooser and OK
 * and cancel buttons.
 */
public final class ColorChooserPanel extends FreeColPanel {

    private final JColorChooser colorChooser;


    /**
     * The constructor to use.
     *
     * @param freeColClient The top level component that holds all
     *     other components.
     * @param l The ActionListener for the OK and cancel buttons.
     */
    public ColorChooserPanel(FreeColClient freeColClient, ActionListener l) {
        super(freeColClient, null, new MigLayout("", "", ""));

        this.colorChooser = new JColorChooser();
        add(this.colorChooser);

        add(okButton, "newline 20, split 2, tag ok");
        okButton.addActionListener(l);

        JButton cancelButton = Utility.localizedButton("cancel");
        add(cancelButton, "tag cancel");
        cancelButton.setActionCommand(CANCEL);
        cancelButton.addActionListener(l);

        setOpaque(true);
        setSize(getPreferredSize());
        
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                cancelButton.doClick();
            }
        });
    }


    public Color getColor() {
        return this.colorChooser.getColor();
    }

    /** Bright map/player colours are deliberately independent of heraldic tinctures. */
    public static Map<Color, String> getPlayerColorChoices(Player player, Color current) {
        Map<Color, String> choices = new LinkedHashMap<>();
        String palette = ResourceManager.getString("playerColors.palette", "");
        for (String id : palette.split(",")) {
            if (id.isEmpty()) continue;
            var resource = ResourceManager.getColorResource("color.player." + id, false);
            if (resource != null) choices.putIfAbsent(resource.getColor(), Messages.message("playerColor." + id));
        }
        // Retain every existing rules/mod nation colour, including native and royal variants.
        for (Nation nation : player.getSpecification().getNations()) {
            if (!nation.isUnknownEnemy() && nation.getColor() != null)
                choices.putIfAbsent(nation.getColor(), Messages.getName(nation));
        }
        if (current != null) choices.putIfAbsent(current, Messages.message("playerColor.current"));
        return choices;
    }

    public static JPopupMenu createPlayerColorMenu(Player player, Color current, Consumer<Color> selected) {
        JPopupMenu popup = new JPopupMenu();
        MigPanel grid = new MigPanel(new MigLayout("wrap 6, ins 10, gap 6", "", ""));
        grid.setOpaque(false);
        grid.add(Utility.localizedLabel("nationalIdentity.chooseColor"), "span, wrap");
        for (var entry : getPlayerColorChoices(player, current).entrySet()) {
            Color value = entry.getKey();
            JButton swatch = new FreeColButton("");
            boolean available = NationalIdentity.colorAvailable(player, value);
            Icon icon = new Icon() {
                public int getIconWidth() { return 42; }
                public int getIconHeight() { return 28; }
                public void paintIcon(Component component, Graphics graphics, int x, int y) {
                    Graphics2D g = (Graphics2D)graphics.create();
                    try {
                        if (!available) g.setComposite(AlphaComposite.SrcOver.derive(.35f));
                        g.setColor(value); g.fillRect(x, y, 42, 28);
                        g.setColor(Color.BLACK); g.drawRect(x, y, 41, 27);
                        if (value.equals(current)) {
                            g.setColor(value.getRed() * 299 + value.getGreen() * 587 + value.getBlue() * 114 > 140000
                                ? Color.BLACK : Color.WHITE);
                            g.drawRect(x+3,y+3,35,21); g.drawRect(x+4,y+4,33,19);
                        }
                    } finally { g.dispose(); }
                }
            };
            swatch.setIcon(icon); swatch.setDisabledIcon(icon);
            swatch.setEnabled(available);
            swatch.putClientProperty("playerColor", value);
            String caption = entry.getValue() + String.format(" (#%06X)", value.getRGB() & 0xffffff);
            if (!available) caption += " - " + Messages.message("nationalIdentity.colorOccupied");
            swatch.setToolTipText(caption);
            swatch.getAccessibleContext().setAccessibleName(caption);
            swatch.addActionListener(event -> {
                if (!NationalIdentity.colorAvailable(player, value)) return;
                selected.accept(value); popup.setVisible(false);
            });
            grid.add(swatch);
        }
        popup.add(grid);
        return popup;
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        super.removeNotify();

        removeAll();
    }
}
