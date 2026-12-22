/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.model.Player;

/**
 * Opens the Manage colony screen: divide the realm into several colonial
 * states of one culture and choose which one to play.  Local single player,
 * during one's own turn, as a colony.
 */
public final class ManageColonyAction extends FreeColAction {
    public static final String id = "manageColonyAction";

    public ManageColonyAction(FreeColClient client) { super(client, id); }

    @Override protected boolean shouldBeEnabled() {
        Player player = freeColClient.getMyPlayer();
        return player != null && !player.isAI() && !player.getDead() && player.isColonial()
            && player.getMotherCountry() != null && !player.getColonyList().isEmpty()
            && freeColClient.getConnectController() != null
            && freeColClient.getConnectController().canSwitchState()
            && super.shouldBeEnabled();
    }

    @Override public void actionPerformed(ActionEvent event) {
        freeColClient.getGUI().showManageColonyPanel();
    }
}
