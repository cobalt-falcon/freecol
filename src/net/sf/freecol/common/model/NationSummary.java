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

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * A container class summarizing an enemy nation.
 */
public class NationSummary extends FreeColObject {

    /** Complete counts only for ourselves or our own mother country; no locations. */
    private java.util.List<AbstractUnit> armedForces;

    public static final String TAG = "nationSummary";

    /** The stance of the player toward the requesting player. */
    private Stance stance;

    /** The number of settlements this player has. */
    private int numberOfSettlements;

    /** The number of units this (European) player has. */
    private int numberOfUnits;

    /** The military strength of this (European) player. */
    private int militaryStrength;

    /** The naval strength of this (European) player. */
    private int navalStrength;

    /** The gold this (European) player has. */
    private int gold;

    /** The (European) player SoL. */
    private int soL;

    /** The number of founding fathers this (European) player has. */
    private int foundingFathers;

    /** The tax rate of this (European) player. */
    private int tax;

    /**
     * The tension of the nation towards the one that asks, as the
     * Crown's diplomats report it; -1 when unknown.
     */
    private int attitude = -1;

    /**
     * The stances of this nation towards the other European nations
     * (identifier to stance), for the relation lines of the foreign
     * affairs report.
     */
    private final java.util.Map<String, Stance> relations
        = new java.util.LinkedHashMap<>();


    /**
     * Trivial constructor allowing creation by Game.newInstance().
     */
    public NationSummary() {
        setId(""); // Identifiers unnecessary
    }

    /**
     * Creates a nation summary for the specified player.
     *
     * @param player The {@code Player} to create the summary for.
     * @param requester The {@code Player} making the request.
     */
    public NationSummary(Player player, Player requester) {
        this();

        if (player == requester || requester.getMotherCountry() == player) {
            Force total = new Force(player.getSpecification(), player.getMilitaryUnits(), null);
            if (player.hasMilitaryReserve()) for (AbstractUnit unit : player.getMilitaryReserve().getUnitList())
                total.add(unit);
            armedForces = AbstractUnit.deepCopy(total.getUnitList());
        }

        stance = player.getStance(requester);
        if (stance == Stance.UNCONTACTED) stance = Stance.PEACE;
        if (player != requester && player.isEuropean() && !player.isREF()
            && player.getStance(requester) != Stance.UNCONTACTED) {
            attitude = player.getTension(requester).getValue();
        }

        numberOfSettlements = player.getSettlementCount();

        if (player.isEuropean()) {
            numberOfUnits = player.getUnitCount();
            if (player.isMetropole() && player.hasMilitaryReserve()) {
                numberOfUnits += player.getMilitaryReserve().getUnitList().stream()
                    .mapToInt(AbstractUnit::getNumber).sum();
            }
            // Relations of our own realm (our state and its sisters) are
            // always known, and so are wars; other treaties between
            // other nations only with Jan de Witt, as for the stance
            // change messages.
            final boolean deWitt = requester
                .hasAbility(Ability.BETTER_FOREIGN_AFFAIRS_REPORT);
            final boolean ownRealm = player == requester
                || Player.areSiblingStates(player, requester);
            for (Player p : player.getGame().getLiveEuropeanPlayerList()) {
                if (p == player) continue;
                Stance s = player.getStance(p);
                if (s == null || s == Stance.UNCONTACTED) continue;
                if (deWitt || ownRealm || s == Stance.WAR || p == requester
                    || Player.areSiblingStates(p, requester)) {
                    relations.put(p.getId(), s);
                }
            }
            militaryStrength = player.calculateStrength(false);
            navalStrength = player.calculateStrength(true);
            gold = player.getGold();
            if (!player.isMetropole() && (player == requester || requester
                .hasAbility(Ability.BETTER_FOREIGN_AFFAIRS_REPORT))) {
                soL = player.getSoL();
                foundingFathers = player.getFatherCount();
                tax = player.getTax();
            } else {
                soL = foundingFathers = tax = -1;
            }
        } else {
            numberOfUnits = militaryStrength = navalStrength = gold = soL
                = foundingFathers = tax = -1;
        }
    }


    // Trivial accessors
    /**
     * The attitude of the nation towards the one that asked, from its
     * tension: friendly, cordial, neutral, suspicious or hostile.
     *
     * @return A message key, or null if not known.
     */
    public String getAttitudeKey() {
        if (attitude < 0) return null;
        final String name = (attitude <= Tension.Level.HAPPY.getLimit()) ? "friendly"
            : (attitude <= 350) ? "cordial"
            : (attitude <= Tension.Level.CONTENT.getLimit()) ? "neutral"
            : (attitude <= Tension.Level.DISPLEASED.getLimit()) ? "suspicious"
            : "hostile";
        return "report.foreignAffair.attitude." + name;
    }

    public Stance getStance() {
        return stance;
    }

    public int getNumberOfSettlements() {
        return numberOfSettlements;
    }

    public int getNumberOfUnits() {
        return numberOfUnits;
    }

    public int getMilitaryStrength() {
        return militaryStrength;
    }

    public int getNavalStrength() {
        return navalStrength;
    }

    public int getGold() {
        return gold;
    }

    public int getFoundingFathers() {
        return foundingFathers;
    }

    public int getSoL() {
        return soL;
    }

    public int getTax() {
        return tax;
    }

    /**
     * Get the stance of this nation towards another.
     *
     * @param other The other {@code Player}.
     * @return The stance, or null if unknown or uncontacted.
     */
    public Stance getRelation(Player other) {
        return (other == null) ? null : relations.get(other.getId());
    }

    public java.util.List<AbstractUnit> getArmedForces() {
        return armedForces == null ? null : AbstractUnit.deepCopy(armedForces);
    }


    // Overide FreeColObject

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        NationSummary o = copyInCast(other, NationSummary.class);
        if (o == null || !super.copyIn(o)) return false;
        this.stance = o.getStance();
        this.numberOfSettlements = o.getNumberOfSettlements();
        this.numberOfUnits = o.getNumberOfUnits();
        this.militaryStrength = o.getMilitaryStrength();
        this.navalStrength = o.getNavalStrength();
        this.gold = o.getGold();
        this.soL = o.getSoL();
        this.foundingFathers = o.getFoundingFathers();
        this.tax = o.getTax();
        this.attitude = o.attitude;
        this.armedForces = o.getArmedForces();
        this.relations.clear();
        this.relations.putAll(o.relations);
        return true;
    }


    // Serialization

    private static final String FOUNDING_FATHERS_TAG = "foundingFathers";
    private static final String GOLD_TAG = "gold";
    private static final String MILITARY_STRENGTH_TAG = "militaryStrength";
    private static final String NAVAL_STRENGTH_TAG = "navalStrength";
    private static final String NUMBER_OF_SETTLEMENTS_TAG = "numberOfSettlements";
    private static final String NUMBER_OF_UNITS_TAG = "numberOfUnits";
    private static final String SOL_TAG = "SoL";
    private static final String STANCE_TAG = "stance";
    private static final String TAX_TAG = "tax";
    private static final String RELATIONS_TAG = "relations";
    private static final String ATTITUDE_TAG = "attitude";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(NUMBER_OF_SETTLEMENTS_TAG, numberOfSettlements);

        xw.writeAttribute(NUMBER_OF_UNITS_TAG, numberOfUnits);

        xw.writeAttribute(MILITARY_STRENGTH_TAG, militaryStrength);

        xw.writeAttribute(NAVAL_STRENGTH_TAG, navalStrength);

        xw.writeAttribute(STANCE_TAG, stance);

        xw.writeAttribute(GOLD_TAG, gold);

        if (soL >= 0) {
            xw.writeAttribute(SOL_TAG, soL);
        }

        if (foundingFathers >= 0) {
            xw.writeAttribute(FOUNDING_FATHERS_TAG, foundingFathers);
        }

        if (tax >= 0) {
            xw.writeAttribute(TAX_TAG, tax);
        }

        if (attitude >= 0) {
            xw.writeAttribute(ATTITUDE_TAG, attitude);
        }

        if (!relations.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (java.util.Map.Entry<String, Stance> e : relations.entrySet()) {
                if (sb.length() > 0) sb.append(',');
                sb.append(e.getKey()).append('=').append(e.getValue().name());
            }
            xw.writeAttribute(RELATIONS_TAG, sb.toString());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeChildren(xw);
        if (armedForces != null) {
            xw.writeStartElement("armedForces");
            for (AbstractUnit unit : armedForces) unit.toXML(xw);
            xw.writeEndElement();
        }
    }

    @Override
    protected void readChildren(FreeColXMLReader xr) throws XMLStreamException {
        armedForces = null;
        super.readChildren(xr);
    }

    @Override
    protected void readChild(FreeColXMLReader xr) throws XMLStreamException {
        if ("armedForces".equals(xr.getLocalName())) {
            armedForces = new java.util.ArrayList<>();
            while (xr.moreTags()) {
                if (AbstractUnit.TAG.equals(xr.getLocalName())) armedForces.add(new AbstractUnit(xr));
                else xr.swallowTag(xr.getLocalName());
            }
        } else super.readChild(xr);
    }

    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        stance = xr.getAttribute(STANCE_TAG, Stance.class, Stance.PEACE);

        numberOfSettlements = xr.getAttribute(NUMBER_OF_SETTLEMENTS_TAG, -1);

        numberOfUnits = xr.getAttribute(NUMBER_OF_UNITS_TAG, -1);

        militaryStrength = xr.getAttribute(MILITARY_STRENGTH_TAG, -1);

        navalStrength = xr.getAttribute(NAVAL_STRENGTH_TAG, -1);

        gold = xr.getAttribute(GOLD_TAG, -1);

        soL = xr.getAttribute(SOL_TAG, -1);

        foundingFathers = xr.getAttribute(FOUNDING_FATHERS_TAG, -1);

        tax = xr.getAttribute(TAX_TAG, -1);

        attitude = xr.getAttribute(ATTITUDE_TAG, -1);

        relations.clear();
        String rel = xr.getAttribute(RELATIONS_TAG, (String)null);
        if (rel != null && !rel.isEmpty()) {
            for (String part : rel.split(",")) {
                int eq = part.lastIndexOf('=');
                if (eq <= 0) continue;
                try {
                    relations.put(part.substring(0, eq),
                                  Stance.valueOf(part.substring(eq + 1)));
                } catch (IllegalArgumentException iae) {
                    // Unknown stance, ignore
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }
}
