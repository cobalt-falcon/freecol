/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;
import javax.swing.JCheckBoxMenuItem;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;

/** Toggle cartographic names independently of grid, borders and per-tile debug text. */
public final class DisplayRegionNamesAction extends SelectableOptionAction {
    public static final String id = "displayRegionNamesAction";

    public DisplayRegionNamesAction(FreeColClient client) {
        super(client, id, ClientOptions.DISPLAY_REGION_NAMES);
        setSelected(shouldBeSelected());
    }

    @Override public void actionPerformed(ActionEvent event) {
        setSelected(((JCheckBoxMenuItem)event.getSource()).isSelected());
        setOption(isSelected());
        getGUI().refresh();
    }
}
