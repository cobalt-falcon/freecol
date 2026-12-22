/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;
import net.sf.freecol.client.FreeColClient;

/** Identity can be edited throughout play, including between one's turns. */
public final class NationalIdentityAction extends FreeColAction {
    public static final String id = "nationalIdentityAction";
    public NationalIdentityAction(FreeColClient client) { super(client, id); }
    @Override protected boolean shouldBeEnabled() {
        var player = freeColClient.getMyPlayer();
        return player != null && !player.isAI() && !player.getDead() && super.shouldBeEnabled();
    }
    @Override public void actionPerformed(ActionEvent event) { igc().showNationalIdentityPanel(false); }
}
