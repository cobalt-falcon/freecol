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
     * What a native nation wants, as far as the one that asks can know,
     * and whom of; see {@link NativeAim#getKnownKey}.
     */
    private String aim, aimTarget;

    /**
     * The stances of this nation towards the other European nations
     * (identifier to stance), for the relation lines of the foreign
     * affairs report.
     */
    private final java.util.Map<String, Stance> relations
        = new java.util.LinkedHashMap<>();


    /** What happens when this homeland attacks one of our settlements. */
    public static final class Attack {

        /** Our {@code Colony}, and the {@code Unit} that defends it. */
        public final String colony, defender;

        /** The chance that a first attack fails, in percent. */
        public final int holds;

        private Attack(String colony, String defender, int holds) {
            this.colony = colony;
            this.defender = defender;
            this.holds = holds;
        }
    }

    /**
     * For our own homeland: what happens when it attacks, for each of our
     * settlements.  Empty for all others.
     */
    private final java.util.List<Attack> attacks = new java.util.ArrayList<>();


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
        if (player != requester && player.isMetropole()
            && requester.getMotherCountry() == player
            && (requester.isColonial() || requester.isRebel())) {
            addAttacks(player, requester);
        }

        stance = player.getStance(requester);
        if (stance == Stance.UNCONTACTED) stance = Stance.PEACE;
        if (player != requester && player.isEuropean() && !player.isREF()
            && player.getStance(requester) != Stance.UNCONTACTED) {
            attitude = player.getTension(requester).getValue();
        }

        numberOfSettlements = player.getSettlementCount();
        if (player.isIndian() && player != requester) {
            aim = NativeAim.getKnownKey(player, requester);
            aimTarget = NativeAim.getKnownTarget(player, requester);
        }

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
            // With whom natives are at war or friends is no secret, among
            // those that both know (alpha 10)
            for (Player p : player.getGame().getLivePlayerList(player)) {
                final Stance s = player.getStance(p);
                if (p != requester && s != Stance.UNCONTACTED && player.isIndian()
                    && requester.hasContacted(player)
                    && requester.hasContacted(p)) relations.put(p.getId(), s);
            }
            numberOfUnits = militaryStrength = navalStrength = gold = soL
                = foundingFathers = tax = -1;
        }
    }


    /**
     * Work out what the strongest land unit of the king would do at each
     * settlement, with the rules of the combat itself.
     *
     * @param king The homeland.
     * @param us Who would rebel.
     */
    private void addAttacks(Player king, Player us) {
        final Game game = us.getGame();
        final CombatModel cm = game.getCombatModel();
        final java.util.List<Unit> army = new java.util.ArrayList<>();
        for (AbstractUnit au : this.armedForces) {
            final UnitType type = au.getType(game.getSpecification());
            if (au.getNumber() <= 0 || type.isNaval()) continue;
            // Only to calculate with: the game does not know this unit
            final Unit unit = new Unit(game, (String)null);
            unit.setOwner(king);
            unit.setType(type);
            unit.setRole(au.getRole(game.getSpecification()));
            unit.setRoleCount(1);
            unit.setMovesLeft(unit.getInitialMovesLeft());
            if (unit.isOffensiveUnit()) army.add(unit);
        }
        if (army.isEmpty()) return;
        for (Colony colony : us.getColonyList()) {
            Unit best = null;
            double win = -1.0;
            for (Unit unit : army) {
                final Unit defender = colony.getTile().getDefendingUnit(unit);
                if (defender == null) continue;
                final double odds = cm.calculateIndependenceOdds(unit, defender).win;
                if (odds > win) {
                    win = odds;
                    best = defender;
                }
            }
            if (best == null) continue;
            this.attacks.add(new Attack(colony.getId(), best.getId(),
                                        (int)Math.round(100.0 - 100.0 * win)));
        }
    }


    // Trivial accessors
    /**
     * What happens when our homeland attacks one of our settlements.
     *
     * @param colony Our {@code Colony}.
     * @return The {@code Attack}, or null if there is nothing to tell.
     */
    public Attack getAttack(Colony colony) {
        for (Attack a : this.attacks) {
            if (a.colony.equals(colony.getId())) return a;
        }
        return null;
    }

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

    /** @return What a native nation wants, or null if that is not known. */
    public String getAim() { return aim; }

    /** @return Whom they want something of, or null. */
    public String getAimTarget() { return aimTarget; }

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
        this.aim = o.aim;
        this.aimTarget = o.aimTarget;
        this.armedForces = o.getArmedForces();
        this.relations.clear();
        this.relations.putAll(o.relations);
        this.attacks.clear();
        this.attacks.addAll(o.attacks);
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
    private static final String ATTACK_TAG = "attack";
    private static final String AIM_TAG = "aim";
    private static final String AIM_TARGET_TAG = "aimTarget";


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

        if (aim != null) xw.writeAttribute(AIM_TAG, aim);

        if (aimTarget != null) xw.writeAttribute(AIM_TARGET_TAG, aimTarget);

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
        for (Attack a : attacks) {
            xw.writeStartElement(ATTACK_TAG);
            xw.writeAttribute("colony", a.colony);
            xw.writeAttribute("defender", a.defender);
            xw.writeAttribute("holds", a.holds);
            xw.writeEndElement();
        }
    }

    @Override
    protected void readChildren(FreeColXMLReader xr) throws XMLStreamException {
        armedForces = null;
        attacks.clear();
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
        } else if (ATTACK_TAG.equals(xr.getLocalName())) {
            attacks.add(new Attack(xr.getAttribute("colony", ""),
                xr.getAttribute("defender", ""), xr.getAttribute("holds", 0)));
            xr.closeTag(ATTACK_TAG);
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

        aim = xr.getAttribute(AIM_TAG, (String)null);

        aimTarget = xr.getAttribute(AIM_TARGET_TAG, (String)null);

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
