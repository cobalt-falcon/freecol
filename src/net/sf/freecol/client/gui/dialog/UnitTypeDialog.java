/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.dialog;

import java.util.Collections;
import java.util.List;
import javax.swing.JFrame;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.panel.UnitTypeSelectionPanel;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.UnitType;

/** Dedicated modal picker instead of dozens of general-purpose option buttons. */
public final class UnitTypeDialog extends FreeColDialog<UnitType> {
    private UnitType selected;

    public UnitTypeDialog(FreeColClient client, JFrame frame, List<UnitType> types) {
        super(client, frame);
        ChoiceItem<UnitType> cancel = new ChoiceItem<UnitType>(Messages.message("cancel"), null)
            .cancelOption().defaultOption();
        UnitTypeSelectionPanel panel = new UnitTypeSelectionPanel(client, types,
            client.getGUI().getMapViewDimension(), type -> {
                selected = type;
                setValue(cancel);
            });
        initializeDialog(frame, DialogType.PLAIN, true, panel, null,
            Collections.singletonList(cancel));
    }

    @Override
    public UnitType getResponse() {
        if (!responded()) return null;
        getValue();
        return selected;
    }
}
