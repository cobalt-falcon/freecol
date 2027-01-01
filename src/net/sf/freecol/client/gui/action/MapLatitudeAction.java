/* Copyright (C) 2002-2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.model.Map;


/**
 * Set the latitudes of the north and south edge of the map in the map
 * editor.  They decide where nations start and where snow falls.
 */
public class MapLatitudeAction extends FreeColAction {

    public static final String id = "mapLatitudeAction";


    /**
     * Creates a new {@code MapLatitudeAction}.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public MapLatitudeAction(FreeColClient freeColClient) {
        super(freeColClient, id);
    }


    // Override FreeColAction

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean shouldBeEnabled() {
        return super.shouldBeEnabled()
            && freeColClient.isMapEditor()
            && getMap() != null;
    }


    // Interface ActionListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        final int[] edges = getGUI().showMapLatitudeDialog();
        if (edges == null) return;
        final Map map = getMap();
        map.setMinimumLatitude(edges[0]);
        map.setMaximumLatitude(edges[1]);
        getGUI().refresh();
    }
}
