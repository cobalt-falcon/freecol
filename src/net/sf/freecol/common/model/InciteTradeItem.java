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

package net.sf.freecol.common.model;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.util.Utils;


/**
 * A trade item consisting of a player to incite war against.
 */
public class InciteTradeItem extends TradeItem {
    
    public static final String TAG = "inciteTradeItem";

    /** The victim player. */
    private Player victim;

    
    /**
     * Creates a new {@code InciteTradeItem} inincite.
     *
     * @param game The enclosing {@code Game}.
     * @param source The source {@code Player}.
     * @param destination The destination {@code Player}.
     * @param victim The {@code Player} to incite against.
     */
    public InciteTradeItem(Game game, Player source, Player destination,
                           Player victim) {
        super(game, Messages.nameKey("model.tradeItem.incite"),
              source, destination);

        this.victim = victim;
    }

    /**
     * Creates a new {@code InciteTradeItem} inincite.
     *
     * @param game The enclosing {@code Game}.
     * @param xr A {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is an error reading the stream.
     */
    public InciteTradeItem(Game game, FreeColXMLReader xr) throws XMLStreamException {
        super(game, xr);
    }


    // Interface TradeItem

    /**
     * Can one player offer another to declare war on a third?  Not on its
     * own mother country: only a declaration of independence does that.
     * Another mother country takes part in the game only while one of its
     * colonies fights for independence, so only then.
     *
     * @param from The {@code Player} to declare war.
     * @param to The {@code Player} it is done for.
     * @param victim The {@code Player} to declare war on.
     * @return True if that makes sense.
     */
    public static boolean isPossible(Player from, Player to, Player victim) {
        return victim != null && victim != from && victim != to
            && victim != from.getMotherCountry()
            && (!victim.isMetropole() || victim.hasRebels());
    }

    /**
     * Can one player offer another to declare war on a third right now,
     * as they stand with each other?
     *
     * @param from The {@code Player} to declare war.
     * @param to The {@code Player} it is done for.
     * @param victim The {@code Player} to declare war on.
     * @return True if so.
     */
    public static boolean canDeclare(Player from, Player to, Player victim) {
        if (!isPossible(from, to, victim)
            || Player.boundStance(from, victim) != null) return false;
        final Stance now = from.getStance(victim);
        // Everybody knows of a mother country, without having met its army
        return now.isIncitable()
            || (victim.isMetropole() && now == Stance.UNCONTACTED);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isValid() {
        return isPossible(getSource(), getDestination(), this.victim);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isUnique() {
        return false; // Each side can fight somebody else
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getLabel() {
        return StringTemplate.template(Messages.descriptionKey("model.tradeItem.incite"))
            .addStringTemplate("%nation%", this.victim.getNationLabel());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Player getVictim() {
        return this.victim;
    }

    /**
     * {@inheritDoc}
     */
    public int evaluateFor(Player player) {
        final Player victim = getVictim();
        if (victim == null || player == victim) return INVALID_TRADE_ITEM;
        if (player == getSource()) {
            final int cost = inciteCost(player, getDestination(), victim);
            return (cost < 0) ? INVALID_TRADE_ITEM : -cost;
        }
        if (player == getDestination()) return inciteValue(player, victim);
        return 0;
    }

    /** Base gold price of a war declaration at equal strength. */
    public static final int INCITE_BASE_PRICE = 500;
    /** Highest gold price asked for a war declaration. */
    public static final int INCITE_MAX_PRICE = 5000;
    /** Returned by inciteCost when there is no price at all. */
    public static final int INCITE_REFUSED = -1;

    /**
     * What a player wants, in gold, to declare war on a victim at the
     * request of another player.  The price follows the strength of
     * the player against the victim, and drops as a favour for an
     * ally or a friend, the more so if the player dislikes the victim
     * itself.  A player that hates the victim does it for nothing for
     * a friend.
     *
     * @param player The {@code Player} asked to declare war.
     * @param asker The {@code Player} asking.
     * @param victim The {@code Player} to declare war on.
     * @return The price in gold, or INCITE_REFUSED when the player
     *     will not do it at any price.
     */
    public static int inciteCost(Player player, Player asker, Player victim) {
        if (victim == null || asker == null) return INCITE_REFUSED;
        switch (player.getStance(victim)) {
        case WAR: // Already at war, nothing to give up
            return 0;
        case ALLIANCE: // Nobody attacks its own ally for money
            return INCITE_REFUSED;
        case UNCONTACTED: // Nobody attacks who he does not know
            if (!victim.isMetropole()) return INCITE_REFUSED;
            break;
        default:
            break;
        }
        if (Player.boundStance(player, victim) != null
            || player.getStance(asker) == Stance.WAR
            || player.hasBeenBetrayedBy(asker)) return INCITE_REFUSED;

        // The strength of natives is not summarized: a base price.
        final double ratio = (victim.isEuropean())
            ? player.getStrengthRatio(victim, false) : -1.0;
        double price;
        if (ratio < 0.0 || ratio >= 1.0) { // Strength unknown
            price = INCITE_BASE_PRICE;
        } else if (ratio < 0.2) { // Hopeless
            return INCITE_REFUSED;
        } else {
            price = INCITE_BASE_PRICE * (1.0 - ratio) / ratio;
        }

        // Favour for the asker.
        double factor = 1.0;
        if (player.getStance(asker) == Stance.ALLIANCE) factor -= 0.5;
        switch (player.getTension(asker).getLevel()) {
        case HAPPY:      factor -= 0.25; break;
        case CONTENT:    break;
        case DISPLEASED: factor += 0.5; break;
        default:         factor += 1.0; break; // Angry, hateful
        }
        // Own grudge against the victim.
        final Tension.Level grudge = player.getTension(victim).getLevel();
        switch (grudge) {
        case HATEFUL:    factor -= 0.75; break;
        case ANGRY:      factor -= 0.5; break;
        case DISPLEASED: factor -= 0.25; break;
        case HAPPY:      factor += 0.5; break;
        default:         break;
        }
        if (grudge == Tension.Level.HATEFUL
            && (player.getStance(asker) == Stance.ALLIANCE
                || player.getTension(asker).getLevel() == Tension.Level.HAPPY)) {
            return 0; // Gladly, for a friend
        }
        // A native ally goes along when it is happy (alpha 8)
        if (player.isIndian() && player.getStance(asker) == Stance.ALLIANCE
            && player.getTension(asker).getLevel() == Tension.Level.HAPPY) return 0;
        factor = Math.max(0.0, factor);
        return (int)Math.min(INCITE_MAX_PRICE, Math.round(price * factor));
    }

    /**
     * What it is worth to a player that another declares war on a
     * victim.
     *
     * @param player The {@code Player} asking.
     * @param victim The {@code Player} to declare war on.
     * @return The value in gold, or INVALID_TRADE_ITEM.
     */
    public static int inciteValue(Player player, Player victim) {
        if (player.getStance(victim) == Stance.ALLIANCE
            || Player.boundStance(player, victim) == Stance.ALLIANCE) {
            return INVALID_TRADE_ITEM; // Never against our own ally
        }
        int value = (player.getStance(victim) == Stance.WAR)
            ? INCITE_BASE_PRICE : 0;
        switch (player.getTension(victim).getLevel()) {
        case HATEFUL:    value += INCITE_BASE_PRICE / 2; break;
        case ANGRY:      value += INCITE_BASE_PRICE / 4; break;
        default:         break;
        }
        return value;
    }
    

    // Override FreeColObject

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        InciteTradeItem o = copyInCast(other, InciteTradeItem.class);
        if (o == null || !super.copyIn(o)) return false;
        this.victim = getGame().updateRef(o.getVictim());
        return true;
    }


    // Serialization

    private static final String VICTIM_TAG = "victim";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(VICTIM_TAG, this.victim);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.victim = xr.findFreeColGameObject(getGame(), VICTIM_TAG,
                                               Player.class, (Player)null, true);
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object o) {
        if (!(o instanceof InciteTradeItem)) return false;
        InciteTradeItem other = (InciteTradeItem)o;
        return Utils.equals(this.victim, other.victim)
            && super.equals(other);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = super.hashCode();
        return 37 * hash + Utils.hashCode(this.victim);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(16);
        sb.append('[').append(getId())
            .append(' ').append(this.victim.getId()).append(']');
        return sb.toString();
    }
}
