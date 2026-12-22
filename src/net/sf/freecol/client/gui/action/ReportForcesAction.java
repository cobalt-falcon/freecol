/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.model.Player;

/** Combined colonial and homeland army/navy comparison. */
public final class ReportForcesAction extends FreeColAction {
    public static final String id = "reportForcesAction";
    public ReportForcesAction(FreeColClient client) { super(client, id); }
    @Override protected boolean shouldBeEnabled() {
        Player player = getFreeColClient().getMyPlayer();
        return player != null && !player.isDead() && (player.isColonial() || player.isRebel())
            && super.shouldBeEnabled();
    }
    @Override public void actionPerformed(ActionEvent event) {
        if (shouldBeEnabled()) getGUI().showReportForcesPanel();
    }
}
