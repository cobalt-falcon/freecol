/**
 *  Copyright (C) 2002-2024   The FreeCol Team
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

package net.sf.freecol.client.gui.action;

import java.awt.event.ActionEvent;
import java.util.List;

import net.sf.freecol.client.FreeColClient;


/**
 * Show a part of the ledger.
 */
public class LedgerAction extends FreeColAction {

    public static final String MAP = "ledgerMapAction",
        COMPARE = "ledgerCompareAction", ECONOMY = "ledgerEconomyAction",
        TREATIES = "ledgerTreatiesAction";

    /** The parts that have an action of this class. */
    public static final List<String> PARTS
        = List.of(MAP, COMPARE, ECONOMY, TREATIES);


    /**
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param part The part to show, one of {@link #PARTS}.
     */
    public LedgerAction(FreeColClient freeColClient, String part) {
        super(freeColClient, part);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        getGUI().showLedgerPanel(getId());
    }
}
