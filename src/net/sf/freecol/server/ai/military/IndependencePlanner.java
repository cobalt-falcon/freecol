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

package net.sf.freecol.server.ai.military;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import net.sf.freecol.common.model.AIProfile;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.BuildableType;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIColony;
import net.sf.freecol.server.ai.AIGoods;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.mission.TransportMission;


/**
 * Prepares a colonial nation for its War of Independence, and tells when
 * it is strong enough to declare.
 *
 * Soldiers from Europe are expensive, but the arms for a militia are
 * cheap, and most colonies breed more horses than they need.  So the
 * nation buys arms for a part of the people of every port.  When the
 * stores are full some of them already take up arms.  The others follow
 * on the day of the declaration.
 */
public final class IndependencePlanner {

    /** One in this many people of a colony can take up arms. */
    private static final int MILITIA_SHARE = 3;

    /**
     * The strength that is needed for a declaration, as a part of the
     * strength of the crown, when half of the people want independence.
     * In trial wars rebels with this much won about four out of five.
     */
    private static final double ENOUGH = 0.65;

    /**
     * What a daring nation takes off that, for each point of daring.  With
     * one point it wins two out of three wars, with two one in three.
     */
    private static final double RECKLESS = 0.065;

    /**
     * With this much the crown has so little hope that it gives in.  Few
     * nations get this far, as they rebel before.
     */
    private static final double HOPELESS = 0.7;

    /** The army counts more than what the crown can still buy. */
    private static final double CHEST_WEIGHT = 0.5;

    /**
     * No declaration while more than one in this many ships would be
     * lost to the crown.
     */
    private static final int SHIPS_AT_RISK = 3;

    /**
     * No declaration while more than one in this many ports is open.  A
     * point of daring takes one off.
     */
    private static final int OPEN_PORTS = 4;

    private final EuropeanAIPlayer aiPlayer;
    private final Player player;
    private final Specification spec;

    /** What a militiaman becomes with arms, and with a horse as well. */
    private final Role foot, horse;

    /** Our strength and that of the crown, to log. */
    private String balance = "unknown";


    /**
     * Make a planner for the present turn.
     *
     * @param aiPlayer The {@code EuropeanAIPlayer} to plan for.
     */
    public IndependencePlanner(EuropeanAIPlayer aiPlayer) {
        this.aiPlayer = aiPlayer;
        this.player = aiPlayer.getPlayer();
        this.spec = player.getSpecification();
        final List<Role> roles = Role.getAvailableRoles(player, getMan(),
                spec.getMilitaryRolesList()).stream()
            .filter(r -> r.isOffensive() && !r.getRequiredGoodsList(1).isEmpty())
            .sorted(Comparator.comparingDouble(Role::getOffence).reversed()
                .thenComparing(Role::getId))
            .collect(Collectors.toList());
        this.foot = roles.stream()
            .filter(r -> r.getRequiredGoodsList(1).stream()
                .noneMatch(ag -> ag.getType().isBreedable()))
            .findFirst().orElse(null);
        this.horse = roles.stream()
            .filter(r -> foot != null && r.getOffence() > foot.getOffence())
            .findFirst().orElse(foot);
    }

    private UnitType getMan() {
        return spec.getDefaultUnitType(player);
    }

    /**
     * Get the number of armed men in and around a colony.
     *
     * @param colony The {@code Colony} to check.
     * @return The number of armed men.
     */
    private static int getSoldiers(Colony colony) {
        return (int)colony.getTile().getUnits()
            .filter(u -> !u.isNaval() && u.isPerson() && u.isArmed()).count();
    }

    /**
     * How many more people of a colony can take up arms?
     *
     * @param colony The {@code Colony} to check.
     * @return The number of people.
     */
    private static int getVolunteers(Colony colony) {
        final int people = colony.getUnitCount();
        final int soldiers = getSoldiers(colony);
        return Math.max(0, Math.min((people + soldiers) / MILITIA_SHARE - soldiers,
                                    people - RebelArmy.SMALL));
    }

    /**
     * For how many men are the goods for a role in store?
     *
     * @param colony The {@code Colony} to check.
     * @param role The {@code Role} to equip for.
     * @return The number of men.
     */
    private static int getStock(Colony colony, Role role) {
        return role.getRequiredGoodsList(1).stream()
            .mapToInt(ag -> (colony.getGoodsCount(ag.getType())
                    - ((ag.getType().isBreedable())
                        ? ag.getType().getBreedingNumber() : 0))
                / ag.getAmount())
            .min().orElse(0);
    }

    /**
     * How many people of a colony will take up arms at the declaration?
     *
     * @param colony The {@code Colony} to check.
     * @return The number of men there are arms for.
     */
    private int getMilitia(Colony colony) {
        return (foot == null) ? 0 : Math.max(0,
            Math.min(getVolunteers(colony), getStock(colony, foot)));
    }

    /**
     * How strong is the army that we can count on?  The troops in reach
     * of the crown are lost, but the militia joins.
     *
     * @return The strength.
     */
    public double getStrength() {
        final List<AbstractUnit> militia = new ArrayList<>();
        for (Colony colony : player.getColonyList()) {
            final int men = getMilitia(colony);
            final int mounted = Math.max(0, Math.min(men,
                    (horse == foot) ? 0 : getStock(colony, horse)));
            if (mounted > 0) {
                militia.add(new AbstractUnit(getMan(), horse.getId(), mounted));
            }
            if (men > mounted) {
                militia.add(new AbstractUnit(getMan(), foot.getId(),
                                             men - mounted));
            }
        }
        return AbstractUnit.calculateStrength(spec, militia)
            + getArmyStrength(player, u -> !isAtRisk(u));
    }

    /**
     * Measure an army in the same way as the reserve of a crown.
     *
     * @param owner The {@code Player} that owns it.
     * @param predicate Which of the {@code Unit}s count.
     * @return The strength.
     */
    private static double getArmyStrength(Player owner,
                                          Predicate<Unit> predicate) {
        return AbstractUnit.calculateStrength(owner.getSpecification(),
            owner.getUnits()
                .filter(u -> !u.isNaval() && u.isOffensiveUnit()
                    && predicate.test(u))
                .map(u -> new AbstractUnit(u.getType(), u.getRole().getId(), 1))
                .collect(Collectors.toList()));
    }

    /**
     * Would the crown seize a unit when we declare independence?
     *
     * @param unit The {@code Unit} to check.
     * @return True if it is in Europe, or on its way there.
     */
    private static boolean isAtRisk(Unit unit) {
        final Unit ship = (unit.isOnCarrier()) ? unit.getCarrier() : unit;
        return ship.isInEurope()
            || (ship.isAtSea() && ship.getDestination() instanceof Europe);
    }

    /**
     * How strong is the crown?  Its army, wherever it is, and what it
     * can still buy.
     *
     * @return The strength.
     */
    public double getRoyalStrength() {
        final Player mother = player.getMotherCountry();
        double ret = getArmyStrength(mother, u -> true)
            + mother.getMilitaryReserve().calculateStrength(false);
        final AbstractUnit regular = mother.getRoyalUnit(false, false);
        if (regular != null) {
            ret += CHEST_WEIGHT * mother.getGold()
                / mother.getRoyalPrice(regular)
                * AbstractUnit.calculateStrength(spec, List.of(regular));
        }
        return ret;
    }

    /**
     * How much does the opinion of the people help us?  In every fight
     * for a colony the rebels get an attack bonus of the part that wants
     * independence, and the crown one of the rest.
     *
     * @return A factor, 1.0 if half of the people want independence.
     */
    private double getSupport() {
        return (100.0 + player.getSoL()) / (200.0 - player.getSoL());
    }

    /**
     * Get the strength of those who fight with us: the rebels against
     * the same crown, and the sister states that will join us.
     *
     * @return The strength.
     */
    private double getFriendlyStrength() {
        return player.getGame().getLiveEuropeanPlayers(player)
            .filter(p -> p.getMotherCountry() == player.getMotherCountry()
                && (p.isRebel() || (p.isAI()
                        && Player.areSiblingStates(p, player)
                        && p.checkDeclareIndependence() == null)))
            .mapToDouble(p -> getArmyStrength(p, u -> !isAtRisk(u))).sum();
    }

    /**
     * How reckless is this nation?  An aggressive nation does not wait
     * until it is sure to win, but it learns from a defeat.
     *
     * @return The daring, from 0 for a careful nation to 2.
     */
    private int getDaring() {
        final AIProfile profile = aiPlayer.getAIProfile();
        return (profile == null || player.getLibertyPenaltyUntil() >= 0) ? 0
            : Math.max(0, profile.getAggression() - AIProfile.NEUTRAL);
    }

    /**
     * Is this the time to declare independence?
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return True if we may, are strong enough, have walls around most of
     *     the ports, and do not lose too many of our ships.
     */
    public boolean isReady(LogBuilder lb) {
        final Player mother = player.getMotherCountry();
        if (mother == null || !mother.isMetropole()
            || player.checkDeclareIndependence() != null) return false;
        final double ours = getStrength() + getFriendlyStrength();
        final double theirs = getRoyalStrength();
        if (isHopeless(ours, theirs)) {
            this.balance = (int)ours + " of " + (int)theirs + ", support "
                + player.getSoL() + "%";
            lb.add("\n  Independence for the asking: strength ", balance);
            return true;
        }
        this.balance = (int)ours + " of " + (int)theirs + ", support "
            + player.getSoL() + "%";
        final int daring = getDaring();
        lb.add("\n  Independence: strength ", balance, ", daring ", daring);
        if (ours * getSupport() < (ENOUGH - daring * RECKLESS) * theirs) {
            return false;
        }
        final int open = getOpenPorts().size();
        lb.add(", ", open, " open ports");
        if ((OPEN_PORTS - daring) * open
            > player.getConnectedPortList().size()) return false;
        final List<Unit> ships = player.getUnits().filter(Unit::isNaval)
            .collect(Collectors.toList());
        final long lost = ships.stream()
            .filter(IndependencePlanner::isAtRisk).count();
        lb.add(", ", lost, " of ", ships.size(), " ships at risk");
        return SHIPS_AT_RISK * lost <= ships.size();
    }

    /**
     * Is a war so hopeless for the crown that it does not even start one?
     *
     * @return True if we are far too strong for the royal army.
     */
    public boolean isCrownHopeless() {
        return isHopeless(getStrength() + getFriendlyStrength(),
                          getRoyalStrength());
    }

    private boolean isHopeless(double ours, double theirs) {
        return ours * getSupport() >= HOPELESS * theirs;
    }

    /**
     * Describe the balance of power, as last seen by {@link #isReady}.
     *
     * @return Our strength and that of the crown.
     */
    public String getBalance() {
        return balance;
    }

    /**
     * Get ready for the war: buy arms, and form a militia in the
     * colonies that have no room for more of them.
     *
     * @param aiUnits All of our {@code AIUnit}s.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void prepare(List<AIUnit> aiUnits, LogBuilder lb) {
        if (foot == null) return;
        final RebelArmy army = new RebelArmy(aiPlayer, lb);
        for (Colony colony : player.getColonyList()) {
            if (getVolunteers(colony) > 0 && foot.getRequiredGoodsList(1).stream()
                    .allMatch(ag -> colony.getGoodsCount(ag.getType())
                            + ag.getAmount() > colony.getWarehouseCapacity())) {
                army.arm(colony, 1);
            }
        }
        fortify(lb);
    }

    /**
     * Pay for the walls of the ports: first those of the open ones, that
     * the crown would just walk into, then better ones, the cheapest
     * first.  A rebel, that can not buy anything in Europe, has guns made
     * as well.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void fortify(LogBuilder lb) {
        final List<Colony> ports = player.getConnectedPortList();
        final List<BuildableType> walls = new ArrayList<>(spec.getBuildingTypeList());
        walls.removeIf(b -> !((BuildingType)b).isDefenceType());
        final List<Colony> open = getOpenPorts();
        build(open, walls, true, lb);
        ports.removeAll(open);
        build(ports, walls, false, lb);
        if (!player.isRebel()) return;
        final List<BuildableType> guns = new ArrayList<>(spec.getUnitTypeList());
        guns.removeIf(b -> ((UnitType)b).isNaval()
            || !b.hasAbility(Ability.BOMBARD));
        ports.addAll(open);
        build(ports, guns, false, lb);
    }

    /** Get the ports without walls, that are large enough to have them. */
    private List<Colony> getOpenPorts() {
        return player.getConnectedPortList().stream()
            .filter(c -> !c.hasStockade() && spec.getBuildingTypeList().stream()
                .anyMatch(b -> b.isDefenceType() && c.canBuild(b)))
            .collect(Collectors.toList());
    }

    /**
     * Have the cheapest of some things built in each colony, and pay for
     * them as far as there is gold.
     *
     * @param colonies The {@code Colony}s to build in.
     * @param types What to choose from.
     * @param urgent If true, start building without the gold for it, and
     *     do not keep any for arms.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void build(List<Colony> colonies, List<BuildableType> types,
                       boolean urgent, LogBuilder lb) {
        final Map<Colony, BuildableType> plans = new HashMap<>();
        for (Colony colony : colonies) {
            types.stream().filter(colony::canBuild)
                .min(Comparator.comparingInt((BuildableType b) ->
                        colony.getPriceForBuilding(b))
                    .thenComparing(BuildableType::getId))
                .ifPresent(b -> plans.put(colony, b));
        }
        colonies.stream().filter(plans::containsKey)
            .sorted(Comparator.comparingInt((Colony c) ->
                    c.getPriceForBuilding(plans.get(c)))
                .thenComparing(Colony::getId))
            .forEach(colony -> {
                    final BuildableType type = plans.get(colony);
                    final AIColony aic = aiPlayer.getAIColony(colony);
                    final int price = colony.getPriceForBuilding(type);
                    final boolean pay = player.checkGold(price
                        + ((urgent) ? 0 : getArmsMoney()));
                    if (aic == null || !(pay || urgent)
                        || (colony.getCurrentlyBuilding() != type
                            && !AIMessage.askSetBuildQueue(aic,
                                List.of(type)))) return;
                    if (pay && price > 0 && aiPlayer.askServer().payForBuilding(colony)) {
                        lb.add("\n  Pay for ", type.getSuffix(), " in ",
                               colony.getName());
                    }
                });
    }

    /**
     * Call all volunteers to arms.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void mobilize(LogBuilder lb) {
        final RebelArmy army = new RebelArmy(aiPlayer, lb);
        for (Colony colony : player.getColonyList()) {
            final int men = getMilitia(colony);
            if (men > 0) army.arm(colony, men);
        }
    }

    /**
     * Send arms along with a ship that leaves Europe, to the ports that
     * need them most.
     *
     * @param aiu The {@code AIUnit} for the ship.
     * @param arms What one man needs.
     * @param aiUnits All of our {@code AIUnit}s.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void buyArms(AIUnit aiu, AbstractGoods arms, List<AIUnit> aiUnits,
                         LogBuilder lb) {
        final GoodsType type = arms.getType();
        final Europe europe = player.getEurope();
        if (europe == null || player.getMarket() == null
            || !player.canTrade(type)) return;
        final int load = GoodsContainer.CARGO_SIZE;
        final Unit ship = aiu.getUnit();
        final TransportMission tm = aiu.getMission(TransportMission.class);
        while (2 * ship.getSpaceLeft() > ship.getCargoCapacity()
            && tm.destinationCapacity() > 0
            && player.checkGold(load * player.getMarket().getCostToBuy(type))) {
            final Colony port = findPort(ship, arms, aiUnits);
            if (port == null) return;
            final int old = ship.getGoodsCount(type);
            if (!AIMessage.askLoadGoods(europe, type, load, aiu)
                || ship.getGoodsCount(type) < old + load) return;
            if (!tm.queueTransportable(new AIGoods(aiPlayer.getAIMain(),
                        ship, type, load, port), false, lb)) return;
            lb.add("\n  Arms on ", ship, " for ", port);
        }
    }

    /**
     * Load arms on a ship in Europe, that has just sold its cargo.  They
     * take up to half of its hold: the settlers have to travel as well.
     *
     * @param aiu The {@code AIUnit} for the ship.
     * @param aiUnits All of our {@code AIUnit}s.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void loadArms(AIUnit aiu, List<AIUnit> aiUnits, LogBuilder lb) {
        final Unit ship = aiu.getUnit();
        if (foot == null || !ship.isNaval() || !ship.isInEurope()
            || ship.isDamaged()
            || !aiu.hasMission(TransportMission.class)
            || aiPlayer.isCalledUp(ship)) return;
        for (AbstractGoods ag : foot.getRequiredGoodsList(1)) {
            buyArms(aiu, ag, aiUnits, lb);
        }
    }

    /** How much gold do we keep for the arms that the next ship can buy? */
    private int getArmsMoney() {
        if (player.getEurope() == null || player.getMarket() == null) return 0;
        int ret = 0;
        for (AbstractGoods ag : foot.getRequiredGoodsList(1)) {
            if (player.canTrade(ag.getType())
                && player.getConnectedPortList().stream()
                    .anyMatch(c -> ag.getAmount() * getVolunteers(c)
                        > c.getGoodsCount(ag.getType()))) {
                ret += GoodsContainer.CARGO_SIZE
                    * player.getMarket().getCostToBuy(ag.getType());
            }
        }
        return ret;
    }

    /**
     * Find the port with the greatest shortage of arms.
     *
     * @param ship The {@code Unit} to bring them.
     * @param arms What one man needs.
     * @param aiUnits All of our {@code AIUnit}s.
     * @return The {@code Colony}, or null if none has room and use for a
     *     full load.
     */
    private Colony findPort(Unit ship, AbstractGoods arms,
                            List<AIUnit> aiUnits) {
        final int load = GoodsContainer.CARGO_SIZE;
        Colony best = null;
        int most = 0;
        for (Colony colony : player.getConnectedPortList()) {
            final int expected = colony.getGoodsCount(arms.getType())
                + getUnderWay(colony, arms.getType(), aiUnits);
            final int shortage = arms.getAmount() * getVolunteers(colony)
                - expected;
            if (shortage > most
                && expected + load <= colony.getWarehouseCapacity() + arms.getAmount()
                && ship.findPath(colony) != null) {
                best = colony;
                most = shortage;
            }
        }
        return best;
    }

    /** How much of some goods do our ships bring to a colony? */
    private static int getUnderWay(Colony colony, GoodsType type,
                                   List<AIUnit> aiUnits) {
        int ret = 0;
        for (AIUnit aiu : aiUnits) {
            final TransportMission tm = aiu.getMission(TransportMission.class);
            if (tm != null) ret += tm.getGoodsFor(type, colony);
        }
        return ret;
    }
}
