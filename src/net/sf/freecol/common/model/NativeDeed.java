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


package net.sf.freecol.common.model;

import net.sf.freecol.common.util.StringUtils;


/**
 * Something a player did that a native nation remembers, see
 * {@link Grudge}.
 */
public enum NativeDeed {

    /** Took land without paying. */
    LAND,
    /** Demanded tribute. */
    TRIBUTE,
    /** Killed people. */
    KILLED,
    /** Destroyed a settlement. */
    VILLAGE,
    /** Went to war, or attacked in peacetime. */
    WAR,
    /** Another player set them against this one. */
    INCITED,
    /** Violated a burial ground. */
    BURIAL,
    /** Helped them in a war. */
    HELP,
    /** Refused to help them in a war. */
    REFUSED_HELP,
    /** Refused the first treaty. */
    REFUSED_TREATY,
    /** Agreed to a cease-fire or peace. */
    TREATY,
    /** Paid for what was done, with a peace. */
    PAID,
    /** Broke a border agreement. */
    BORDER,
    /** Broke an alliance, with them or with others they know. */
    ALLIANCE,
    /** A quarrel between natives about the hunting grounds. */
    HUNT,
    /** Raided a settlement of other natives. */
    RAID,
    /** Made peace for them with others. */
    MEDIATED,
    /** Gave arms to an enemy. */
    ARMS,
    /** They won a fight, which settles a bit of the score. */
    VICTORY,
    /** Declared independence. */
    INDEPENDENCE,
    /** From before this was kept, in an older game. */
    OLD,
    /** Anything else. */
    OTHER;

    /** @return The message key of the name. */
    public String getNameKey() {
        return "model.nativeDeed." + StringUtils.getEnumKey(this) + ".name";
    }

    /** @return The message key of what they say of it when they warn. */
    public String getComplaintKey() {
        return "nativeWarning.deed." + StringUtils.getEnumKey(this);
    }
}
