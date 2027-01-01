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

package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;


/**
 * A colony without defenders waits for the decision of the player that
 * defeated it: take it over, or plunder it and leave.  Without an answer
 * it is taken over.
 */
public class FallenColonySession extends Session {

    /** The {@code Unit} that won the battle. */
    private final Unit attacker;

    /** The {@code Colony} that fell. */
    private final Colony colony;

    /** The pseudo-random number source of the battle. */
    private final Random random;


    public FallenColonySession(Unit attacker, Colony colony, Random random) {
        super(makeSessionKey(FallenColonySession.class, attacker, colony));
        this.attacker = attacker;
        this.colony = colony;
        this.random = random;
    }


    /**
     * Complete the session with a decision.
     *
     * @param plunder True to plunder the colony, false to take it over.
     * @param cs A {@code ChangeSet} to update.
     * @return Whether the session was already complete.
     */
    public boolean complete(boolean plunder, ChangeSet cs) {
        final boolean ret = super.complete(cs);
        if (!ret) {
            ((ServerPlayer)attacker.getOwner()).csFallenColony(attacker,
                (ServerColony)colony, plunder, random, cs);
        }
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean complete(ChangeSet cs) {
        return complete(false, cs);
    }
}
