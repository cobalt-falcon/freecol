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

package net.sf.freecol.server.ai.mission;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIColony;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.model.NativePrices;

import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * Mission for a wagon train that sells goods of a colony to a native
 * settlement nearby which wants them, see
 * {@link #answer}.
 */
public final class NativeTradeMission extends Mission {

    public static final String TAG = "nativeTradeMission";

    /** The tag for this mission. */
    private static final String tag = "AI native trader";

    /** How far from a colony to look for customers. */
    private static final int TRADE_RANGE = 10;

    /** Do not hitch up the horses for less than this. */
    private static final int MINIMUM_AMOUNT = 30;

    /**
     * What the price in Europe is worth here, in percent: it takes a
     * long voyage, and a hold that could carry something else.
     */
    private static final int EUROPE_VALUE = 50;

    /** Nor for less than this above the value in Europe. */
    private static final int MINIMUM_PROFIT = 50;

    /** The native settlement to sell to. */
    private Location target;

    /** The colony to load at. */
    private Location colony;

    /** The turn of the last visit, to make one sale in a turn. */
    private int lastVisit = -1;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param trip The {@code Trip} to make.
     */
    public NativeTradeMission(AIMain aiMain, AIUnit aiUnit, Trip trip) {
        super(aiMain, aiUnit);

        setTarget(trip.customer);
        this.colony = trip.colony;
    }

    /**
     * Creates a new {@code NativeTradeMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public NativeTradeMission(AIMain aiMain, AIUnit aiUnit,
                              FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /** A colony with goods, a settlement that wants them, and what it pays. */
    public static final class Trip {
        private final Colony colony;
        private final IndianSettlement customer;

        private Trip(Colony colony, IndianSettlement customer) {
            this.colony = colony;
            this.customer = customer;
        }
    }

    /**
     * Is a native settlement open for trade?
     *
     * @param player The {@code Player} that wants to trade.
     * @param is The {@code IndianSettlement} to check.
     * @return True if its people will receive a trader.
     */
    private static boolean isCustomer(Player player, IndianSettlement is) {
        final Tension alarm = is.getAlarm(player);
        return player.hasContacted(is.getOwner())
            && is.getTile().isExploredBy(player)
            && (!player.atWarWith(is.getOwner())
                || Player.tradesDespiteWar(player, is.getOwner()))
            && (alarm == null || alarm.getLevel()
                .compareTo(Tension.Level.DISPLEASED) <= 0);
    }

    /** What are goods and gold worth to a player, sold in Europe? */
    private static int getValue(Player player, Side side, int percent) {
        final Market market = player.getMarket();
        return side.getGold() + sum(side.getGoods(),
            ag -> market != null && player.canTrade(ag.getType()),
            ag -> market.getSalePrice(ag.getType(), ag.getAmount())
                * (100 - player.getTax()) / 100) * percent / 100;
    }

    /**
     * What do the natives give for goods above their value in Europe?
     *
     * They pay with goods and the little gold they have, so that depends
     * on what they have in store.
     *
     * @param player The {@code Player} that sells.
     * @param is The {@code IndianSettlement} to sell to.
     * @param type The {@code GoodsType} to sell.
     * @param amount The amount of goods, one hold at most.
     * @return The profit, negative if Europe is better.
     */
    private static int getProfit(Player player, IndianSettlement is,
                                 GoodsType type, int amount) {
        if (is.getPriceToBuy(type, amount) <= 0) return -1;
        final Side[] deal = NativePrices.estimate(is, player,
            Collections.singletonList(new AbstractGoods(type, amount)));
        return (deal[1].isEmpty()) ? -1
            : getValue(player, deal[1], EUROPE_VALUE)
                - getValue(player, deal[0], EUROPE_VALUE);
    }

    /**
     * What does our trader say in a talk about trade?  He asks what they
     * give for all that they can use, and agrees if that is better than
     * Europe.
     *
     * @param talk The {@code TradeTalk}, to update with the offer.
     * @return The {@code TradeTalk.Action} to take.
     */
    public static TradeTalk.Action answer(TradeTalk talk) {
        final Player player = talk.getTalker();
        switch (talk.getAnswer()) {
        case WELCOME:
            final NativePrices prices = new NativePrices((IndianSettlement)
                talk.getSettlement(), player, talk.getUnit());
            for (AbstractGoods ag : talk.getOurStock().getGoods()) {
                final int amount = Math.min(ag.getAmount(), NativePrices.MAXIMUM);
                if (prices.getWorth(ag.getType(), amount) > 0.0) {
                    talk.getOurs().set(ag.getType(), amount);
                }
            }
            return (talk.getOurs().isEmpty()) ? TradeTalk.Action.LEAVE
                : TradeTalk.Action.ASK;
        case PRICE:
            return (getValue(player, talk.getTheirs(), EUROPE_VALUE)
                > getValue(player, talk.getOurs(), EUROPE_VALUE))
                ? TradeTalk.Action.OFFER : TradeTalk.Action.LEAVE;
        default:
            return TradeTalk.Action.LEAVE;
        }
    }

    /** What a colony does not need itself, and trade goods. */
    static Set<GoodsType> getTypesForSale(AIColony aiColony) {
        final Set<GoodsType> ret = transform(aiColony.getExportGoods(),
            alwaysTrue(), aig -> aig.getGoods().getType(), Collectors.toSet());
        ret.addAll(transform(aiColony.getColony().getSpecification()
                .getStorableGoodsTypeList(), GoodsType::isTradeGoods));
        return ret;
    }

    /**
     * Get the goods of a colony that are for sale to a native
     * settlement, the most profitable first.
     *
     * @param aiColony The {@code AIColony} that sells.
     * @param is The {@code IndianSettlement} to sell to.
     * @return A list of {@code AbstractGoods} of a hold at most.
     */
    private static List<AbstractGoods> getOffers(AIColony aiColony,
                                                 IndianSettlement is) {
        final Colony colony = aiColony.getColony();
        final Player player = colony.getOwner();
        final List<AbstractGoods> ret = new ArrayList<>();
        for (GoodsType type : getTypesForSale(aiColony)) {
            final int amount = Math.min(colony.getGoodsCount(type),
                                        GoodsContainer.CARGO_SIZE);
            if (amount >= MINIMUM_AMOUNT
                && getProfit(player, is, type, amount) > 0) {
                ret.add(new AbstractGoods(type, amount));
            }
        }
        ret.sort(Comparator.comparingInt((AbstractGoods ag) ->
                getProfit(player, is, ag.getType(), ag.getAmount())).reversed());
        return ret;
    }

    /**
     * Find the best trip that starts at one of our colonies.
     *
     * @param aiPlayer The {@code EuropeanAIPlayer} that wants to trade.
     * @param start The {@code Location} of the wagon train, or null if
     *     there is none yet.
     * @return The best {@code Trip}, or null if none is worth it.
     */
    public static Trip findTrip(EuropeanAIPlayer aiPlayer, Location start) {
        final Player player = aiPlayer.getPlayer();
        final List<IndianSettlement> customers = transform(flatten(
                player.getGame().getLiveNativePlayerList(),
                Player::getIndianSettlements), is -> isCustomer(player, is));
        if (customers.isEmpty()) return null;
        Trip best = null;
        double bestValue = 0.0;
        for (AIColony aic : aiPlayer.getAIColonies()) {
            final Colony c = aic.getColony();
            if (start != null
                && !Map.isSameContiguity(start, c.getTile())) continue;
            for (IndianSettlement is : customers) {
                final int distance = c.getTile().getDistanceTo(is.getTile());
                if (distance > TRADE_RANGE
                    || !Map.isSameContiguity(c.getTile(), is.getTile())) continue;
                final List<AbstractGoods> offers = getOffers(aic, is);
                final int profit = sum(offers.subList(0, Math.min(2, offers.size())),
                    ag -> getProfit(player, is, ag.getType(), ag.getAmount()));
                if (profit < MINIMUM_PROFIT) continue;
                final double value = profit / (3.0 + 2 * distance
                    + ((start == null) ? 0 : start.getTile().getDistanceTo(c.getTile())));
                if (value > bestValue) {
                    bestValue = value;
                    best = new Trip(c, is);
                }
            }
        }
        return best;
    }

    /**
     * Find the port to bring goods from Europe to, for sale to the
     * natives.
     *
     * @param aiPlayer The {@code EuropeanAIPlayer} that wants to trade.
     * @param type The {@code GoodsType} to sell.
     * @return The port with the best customer, or null if none is worth it.
     */
    public static Colony findMarket(EuropeanAIPlayer aiPlayer, GoodsType type) {
        final Player player = aiPlayer.getPlayer();
        final int cost = player.getMarket().getCostToBuy(type)
            * GoodsContainer.CARGO_SIZE;
        Colony best = null;
        int most = cost + MINIMUM_PROFIT;
        for (Player natives : player.getGame().getLiveNativePlayerList()) {
            for (IndianSettlement is : natives.getIndianSettlementList()) {
                if (!isCustomer(player, is)) continue;
                if (is.getPriceToBuy(type, GoodsContainer.CARGO_SIZE) <= most) continue;
                // What they do not take is for the next one
                final Side[] deal = NativePrices.estimate(is, player,
                    Collections.singletonList(new AbstractGoods(type,
                            GoodsContainer.CARGO_SIZE)));
                final int price = getValue(player, deal[1], 100)
                    + cost - cost * deal[0].get(type) / GoodsContainer.CARGO_SIZE;
                if (price <= most) continue;
                for (Colony c : player.getConnectedPortList()) {
                    if (c.getTile().getDistanceTo(is.getTile()) <= TRADE_RANGE
                        && Map.isSameContiguity(c.getTile(), is.getTile())) {
                        most = price;
                        best = c;
                        break;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Find the best customer for what is aboard.
     *
     * @return A native settlement, or null if nobody wants it.
     */
    private IndianSettlement findCustomer() {
        final Unit unit = getUnit();
        final Player player = unit.getOwner();
        IndianSettlement best = null;
        double bestValue = 0.0;
        for (Player natives : getGame().getLiveNativePlayerList()) {
            for (IndianSettlement is : natives.getIndianSettlementList()) {
                final int distance = unit.getTile().getDistanceTo(is.getTile());
                if (distance > 2 * TRADE_RANGE || !isCustomer(player, is)
                    || !Map.isSameContiguity(unit.getTile(), is.getTile())) continue;
                final int profit = sum(unit.getGoodsList(), g -> Math.max(0,
                        getProfit(player, is, g.getType(), g.getAmount())));
                final double value = profit / (2.0 + distance);
                if (profit > 0 && value > bestValue) {
                    bestValue = value;
                    best = is;
                }
            }
        }
        return best;
    }

    /**
     * Why would this mission be invalid with the given AI unit?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A reason for mission invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit) {
        final String reason = invalidAIUnitReason(aiUnit);
        if (reason != null) return reason;
        final Unit unit = aiUnit.getUnit();
        return (unit.isNaval() || !unit.canCarryGoods())
            ? UNITNOTOFREQUIREDTYPE
            : (!unit.hasTile()) ? UNITNOTONMAP
            : null;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null; // Stays on its own continent
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTarget() {
        return target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setTarget(Location target) {
        if (target == null || target instanceof IndianSettlement) {
            this.target = target;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return findCustomer();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        final String reason = invalidMissionReason(getAIUnit());
        return (reason != null) ? reason
            : (colony == null) ? TARGETNULL
            : invalidTargetReason(colony, getUnit().getOwner());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final String reason = invalidReason();
        if (reason != null) return lbFail(lb, false, reason);

        final Unit unit = getUnit();
        final int turn = getGame().getTurn().getNumber();
        if (lastVisit == turn) return lbWait(lb, ", trading");
        if (!unit.hasGoodsCargo()) {
            if (lastVisit >= 0) return lbDone(lb, false, "sold out");
            return load(lb);
        }
        // Home with what the natives gave, and what they did not want
        if (lastVisit >= 0) return unload(lb);

        final IndianSettlement is = findCustomer();
        setTarget(is);
        if (is == null) return unload(lb);

        final Unit.MoveType mt = travelToTarget(is,
            CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
        switch (mt) {
        case ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS: // Arrived
            lastVisit = turn;
            lbAt(lb);
            AIMessage.askTradeTalk(getEuropeanAIPlayer(), TradeTalk.Action.OPEN,
                new TradeTalk(unit, is, new Side(), new Side()));
            return lbWait(lb, ", trades at ", is.getName());
        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);
        case MOVE_NO_TILE:
            return unload(lb);
        default:
            return lbWait(lb);
        }
    }

    /**
     * Go to the colony, and load what the customer pays most for.
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return The mission to continue with.
     */
    private Mission load(LogBuilder lb) {
        final Unit unit = getUnit();
        final Colony c = (Colony)colony;
        if (unit.getColony() != c) {
            final Unit.MoveType mt = travelToTarget(c.getTile(),
                CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
            switch (mt) {
            case MOVE:
                break;
            case MOVE_NO_REPAIR:
                return lbFail(lb, false, AIUNITDIED);
            case MOVE_NO_TILE:
                return lbFail(lb, false, "no path");
            default:
                return lbWait(lb);
            }
        }
        if (target instanceof IndianSettlement
            && isCustomer(unit.getOwner(), (IndianSettlement)target)) {
            for (AbstractGoods ag : getOffers(getAIMain().getAIColony(c),
                                              (IndianSettlement)target)) {
                if (unit.getSpaceLeft() <= 0) break;
                AIMessage.askLoadGoods(c, ag.getType(), ag.getAmount(), getAIUnit());
            }
        }
        return (unit.hasGoodsCargo()) ? lbWait(lb, ", loaded")
            : lbFail(lb, false, "nothing to sell");
    }

    /**
     * Nobody wants what is left, so bring it to the nearest colony.
     *
     * @param lb A {@code LogBuilder} to log to.
     * @return The mission to continue with.
     */
    private Mission unload(LogBuilder lb) {
        final Unit unit = getUnit();
        if (unit.getColony() == null) {
            final Colony home = minimize(unit.getOwner().getColonies(),
                c -> Map.isSameContiguity(c.getTile(), unit.getTile()),
                Comparator.comparingInt((Colony c) ->
                    c.getTile().getDistanceTo(unit.getTile())));
            if (home == null) return lbFail(lb, false, "no colony");
            final Unit.MoveType mt = travelToTarget(home.getTile(),
                CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
            switch (mt) {
            case MOVE:
                break;
            case MOVE_NO_REPAIR:
                return lbFail(lb, false, AIUNITDIED);
            case MOVE_NO_TILE:
                return lbFail(lb, false, "no path");
            default:
                return lbWait(lb);
            }
        }
        for (Goods g : unit.getGoodsList()) {
            AIMessage.askUnloadGoods(g.getType(), g.getAmount(), getAIUnit());
        }
        return lbDone(lb, false, "unloaded");
    }


    // Serialization

    private static final String COLONY_TAG = "colony";
    private static final String LAST_VISIT_TAG = "lastVisit";
    private static final String TARGET_TAG = "target";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (target != null) {
            xw.writeAttribute(TARGET_TAG, target.getId());
        }

        if (colony != null) {
            xw.writeAttribute(COLONY_TAG, colony.getId());
        }

        xw.writeAttribute(LAST_VISIT_TAG, lastVisit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        colony = xr.getLocationAttribute(getGame(), COLONY_TAG, false);

        lastVisit = xr.getAttribute(LAST_VISIT_TAG, -1);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
