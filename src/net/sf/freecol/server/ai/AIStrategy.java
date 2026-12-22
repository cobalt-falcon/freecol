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

package net.sf.freecol.server.ai;


/**
 * The current strategic priority of a European colonial AI player.
 * Only an accent on the existing decisions, see
 * {@link EuropeanAIPlayer#getStrategy}.
 */
public enum AIStrategy {
    EXPAND(1.0, 1.0),
    DEVELOP(0.85, 1.15),
    TRADE(0.85, 1.0),
    DEFEND(0.5, 1.75),
    CONQUER(1.5, 1.0),
    INDEPENDENCE(0.75, 1.25);

    /** Weight of optional offensive activities. */
    private final double offence;

    /** Weight of optional defensive activities. */
    private final double defence;

    AIStrategy(double offence, double defence) {
        this.offence = offence;
        this.defence = defence;
    }

    public double getOffence() { return offence; }

    public double getDefence() { return defence; }

    /**
     * Does this strategy call for a larger army than usual?
     *
     * @return True if military preparation has priority.
     */
    public boolean isMilitary() {
        return this == DEFEND || this == CONQUER || this == INDEPENDENCE;
    }
}
