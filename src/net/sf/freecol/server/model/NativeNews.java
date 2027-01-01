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

import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * What a native nation in the hands of a person hears of the things that
 * concern it (alpha 11).  Computer nations have no use for it.
 */
final class NativeNews {

    private NativeNews() {}


    /**
     * Something happened between us and others.
     *
     * @param owner The native {@code Player}, told if somebody plays it.
     * @param what The last part of the message key.
     * @param other The other {@code Player}, for "%nation%".
     * @param where Where it was, or null.
     * @param is The {@code IndianSettlement} it is about for
     *     "%settlement%", or null.
     * @param cs A {@code ChangeSet} to update.
     * @return The message to add to, never null.
     */
    static ModelMessage csTell(Player owner, String what, Player other,
                               FreeColGameObject where, IndianSettlement is,
                               ChangeSet cs) {
        final ModelMessage ret = new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            "nativeNews." + what, (where == null) ? other : where, other.getNation())
            .addStringTemplate("%nation%", other.getNationLabel())
            .addName("%settlement%", (is == null) ? "" : is.getName());
        if (NativePlay.isPlayed(owner)) cs.addMessage(owner, ret);
        return ret;
    }

    /** We met others.  How things are with natives is told here too. */
    static void csMet(Player owner, Player other, ChangeSet cs) {
        if (!NativePlay.isPlayed(owner)) return;
        csTell(owner, "met", other, null, null, cs);
        cs.addHistory(owner, new HistoryEvent(owner.getGame().getTurn(),
                HistoryEvent.HistoryEventType.MEET_NATION, other)
            .addStringTemplate("%nation%", other.getNationLabel()));
        // What the settlements think of them
        cs.add(See.only(owner), owner.getIndianSettlementList());
        if (other.isIndian()) {
            cs.addStance(See.only(owner), owner, owner.getStance(other), other);
            cs.addStance(See.only(owner), other, other.getStance(owner), owner);
        }
    }

    /** Somebody fell or was taken in a village that is no more. */
    static void csFallen(IndianSettlement is, Player winner, int fled,
                         ChangeSet cs) {
        csTell(is.getOwner(), (fled > 0) ? "fallen.fled" : "fallen", winner,
               is.getTile(), is, cs).addAmount("%number%", fled);
    }

    /** Land is taken: told once in a turn, for they take more at a time. */
    static void csLandTaken(Player owner, Player other, FreeColGameObject where,
                            IndianSettlement is, ChangeSet cs) {
        final int turn = owner.getGame().getTurn().getNumber();
        if (any(NativeRelations.getGrudge(owner, other).getDeeds(), d ->
                d.getDeed() == NativeDeed.LAND && d.getTurn() == turn)) return;
        csTell(owner, (is == null) ? "land" : "land.settlement", other, where,
               is, cs);
    }

    /** A quarrel about the hunt with others. */
    static void csQuarrel(Player owner, Player other, Unit dead,
                          FreeColGameObject where, ChangeSet cs) {
        csTell(owner, (dead == null) ? "quarrel"
            : (owner.owns(dead)) ? "quarrel.ours" : "quarrel.theirs",
            other, where, null, cs);
    }
}
