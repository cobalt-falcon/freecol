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
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * Mission for a ship of a nation that is always allowed to trade, such
 * as the pirates: it brings goods of a colony to a colony of another
 * player, offers them for sale under the market price, and then tries to
 * buy what its nation is short of, at a good price.
 */
public final class SmugglingMission extends Mission {

    private static final Logger logger = Logger.getLogger(SmugglingMission.class.getName());

    public static final String TAG = "smugglingMission";

    /** The tag for this mission. */
    private static final String tag = "AI smuggler";

    /** How far to look for customers. */
    private static final int TRADE_RANGE = 40;

    /** Do not set sail for less than this. */
    private static final int MINIMUM_AMOUNT = 20;

    /** What the buyer pays of the value of the goods to him, in percent. */
    private static final int ASKED = 90;

    /** Rather sell on the market than below this part of its price, in percent. */
    private static final int BOTTOM_PRICE = 50;

    /** Turns to leave a customer alone, also after a refusal. */
    private static final int VISIT_INTERVAL = 5;

    /** The colony to sell to. */
    private Location target;

    /** The colony to load at. */
    private Location colony;

    /** The turn of the last offer, or negative if there was none. */
    private int lastOffer = -1;

    /** The number of offers made to the customer. */
    private int offers = 0;


    /** A port with goods, and a colony that could buy them. */
    public static final class Trip {
        private final Colony colony;
        private final Colony customer;

        private Trip(Colony colony, Colony customer) {
            this.colony = colony;
            this.customer = customer;
        }
    }


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param trip The {@code Trip} to make.
     */
    public SmugglingMission(AIMain aiMain, AIUnit aiUnit, Trip trip) {
        super(aiMain, aiUnit);

        setTarget(trip.customer);
        this.colony = trip.colony;
    }

    /**
     * Creates a new {@code SmugglingMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public SmugglingMission(AIMain aiMain, AIUnit aiUnit,
                            FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /** What are goods worth to a buyer, after tax? */
    private static int getValue(Player buyer, GoodsType type, int amount) {
        final Market market = buyer.getMarket();
        return (market == null) ? 2 * amount
            : (int)Math.round(market.getSalePrice(type, amount)
                * (1.0 - buyer.getTax() / 100.0));
    }

    /**
     * The price to ask for goods.
     *
     * @return The price in gold, or zero if there is no deal to make.
     */
    private static int getAskingPrice(Player seller, Player buyer,
                                      GoodsType type, int amount) {
        final int price = getValue(buyer, type, amount) * ASKED / 100;
        return (price < getValue(seller, type, amount) * BOTTOM_PRICE / 100
            || !buyer.checkGold(price)) ? 0 : price;
    }

    /**
     * How much of our goods can a buyer pay for?
     *
     * @return The amount to offer, zero if it is not worth it.
     */
    private static int getAmount(Player seller, Player buyer,
                                 GoodsType type, int available) {
        int amount = Math.min(available, GoodsContainer.CARGO_SIZE);
        final int price = getValue(buyer, type, amount) * ASKED / 100;
        if (price > 0 && !buyer.checkGold(price)) {
            amount = (int)((long)amount * buyer.getGold() / price);
        }
        return (amount < MINIMUM_AMOUNT) ? 0 : amount;
    }

    /** Are these goods to trade with, rather than to live and build on? */
    private static boolean isForSale(GoodsType type) {
        return type.isStorable() && !type.isFoodType() && !type.getMilitary()
            && !type.isBreedable() && !type.isBuildingMaterial()
            && !type.isRawBuildingMaterial();
    }

    /**
     * Get the best goods of a colony to sell to a player.
     *
     * @return The {@code GoodsType}, or null if none.
     */
    private static GoodsType getBestGoods(Colony colony, Player buyer) {
        GoodsType best = null;
        int bestPrice = 0;
        for (Goods g : colony.getCompactGoodsList()) {
            final int amount = getAmount(colony.getOwner(), buyer,
                                         g.getType(), g.getAmount());
            if (!isForSale(g.getType()) || amount <= 0) continue;
            final int price = getAskingPrice(colony.getOwner(), buyer,
                                             g.getType(), amount);
            if (price > bestPrice) {
                bestPrice = price;
                best = g.getType();
            }
        }
        return best;
    }

    /**
     * Find the best trip that starts at one of our ports.  The ship may
     * have to sail there first.
     *
     * @param aiPlayer The {@code EuropeanAIPlayer} that wants to trade.
     * @param unit The {@code Unit} that will go.
     * @return The best {@code Trip}, or null if none is worth it.
     */
    public static Trip findTrip(EuropeanAIPlayer aiPlayer, Unit unit) {
        final Player player = aiPlayer.getPlayer();
        if (!unit.hasTile()) return null;
        final List<SmugglingMission> others = new ArrayList<>();
        for (Unit u : player.getUnitSet()) {
            final AIUnit au = (u == unit) ? null
                : aiPlayer.getAIMain().getAIUnit(u);
            if (au != null && au.hasMission(SmugglingMission.class)) {
                others.add((SmugglingMission)au.getMission());
            }
        }
        Trip best = null;
        double bestValue = 0.0;
        for (Colony home : player.getConnectedPortList()) {
            final int away = unit.getTile().getDistanceTo(home.getTile());
            if (away > TRADE_RANGE // Or another fetches the goods
                || any(others, m -> m.colony == home && m.isLoading())) continue;
            for (Player other : player.getGame().getLiveEuropeanPlayerList(player)) {
                if (other.isREF() || !player.hasContacted(other)
                    || !player.canTradeWithColoniesOf(other)) continue;
                final GoodsType type = getBestGoods(home, other);
                if (type == null) continue;
                final int price = getAskingPrice(player, other, type,
                    getAmount(player, other, type, home.getGoodsCount(type)));
                for (Colony c : other.getConnectedPortList()) {
                    final int distance = c.getTile().getDistanceTo(home.getTile());
                    if (distance > TRADE_RANGE || !c.getTile().isExploredBy(player)
                        || aiPlayer.getTurnsSinceVisit(c) < VISIT_INTERVAL
                        || any(others, m -> m.target == c)) continue;
                    final double value = price / (10.0 + away + distance);
                    if (value > bestValue) {
                        bestValue = value;
                        best = new Trip(home, c);
                    }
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
        return (!unit.isNaval() || !unit.isTradingUnit())
            ? UNITNOTOFREQUIREDTYPE
            : (!unit.hasTile()) ? UNITNOTONMAP
            : null;
    }

    /**
     * Offer the goods aboard to the customer.
     *
     * @param customer The {@code Colony} to sell to.
     * @return True if an offer was made.
     */
    private boolean offerGoods(Colony customer) {
        final Unit unit = getUnit();
        final Player player = unit.getOwner(), other = customer.getOwner();
        final Game game = getGame();
        for (Goods g : unit.getGoodsList()) {
            final int amount = getAmount(player, other,
                                         g.getType(), g.getAmount());
            final int price = (amount <= 0) ? 0
                : getAskingPrice(player, other, g.getType(), amount);
            if (price <= 0 || !isForSale(g.getType())) continue;
            final DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.TRADE, player, other, null, 0);
            dt.add(new GoodsTradeItem(game, player, other,
                    new Goods(game, unit, g.getType(), amount)));
            dt.add(new GoldTradeItem(game, other, player, price));
            AIMessage.askDiplomacy(getEuropeanAIPlayer(), unit, customer, dt);
            return true;
        }
        return false;
    }

    /**
     * Ask for the goods that our nation is short of.
     *
     * @param customer The {@code Colony} to buy from.
     * @return True if a request was made.
     */
    private boolean requestGoods(Colony customer) {
        final Unit unit = getUnit();
        final Player player = unit.getOwner(), other = customer.getOwner();
        final Game game = getGame();
        final EuropeanAIPlayer aip = getEuropeanAIPlayer();
        if (!unit.hasSpaceLeft()) return false;
        for (Goods stock : sort(customer.getCompactGoodsList(),
                Comparator.comparingDouble((Goods g) ->
                    aip.getGoodsWeight(g.getType())).reversed())) {
            // Never all that they have.  Nor our own trade goods.
            final int amount = Math.min(GoodsContainer.CARGO_SIZE,
                                        stock.getAmount() / 2);
            if (isForSale(stock.getType()) || amount < MINIMUM_AMOUNT
                || aip.getGoodsWeight(stock.getType()) <= 1.0) continue;
            final Goods goods = new Goods(game, customer, stock.getType(), amount);
            final int price = aip.getSmugglersPrice(goods, false);
            if (price <= 0 || !player.checkGold(2 * price)) continue;
            final DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.TRADE, player, other, null, 0);
            dt.add(new GoodsTradeItem(game, other, player, goods));
            dt.add(new GoldTradeItem(game, player, other, price));
            AIMessage.askDiplomacy(aip, unit, customer, dt);
            return true;
        }
        return false;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null; // A ship itself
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
        if (target == null || target instanceof Colony) this.target = target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return null; // One trip at a time
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        final String reason = invalidMissionReason(getAIUnit());
        return (reason != null) ? reason
            : (target == null || colony == null) ? TARGETNULL
            : (((Colony)target).isDisposed()
                || getUnit().getOwner().owns((Colony)target)
                || !getUnit().getOwner().canTradeWithColoniesOf(
                    ((Colony)target).getOwner())
                || (isLoading() && !getUnit().getOwner().owns((Colony)colony)))
            ? TARGETINVALID
            : null;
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
        final Colony customer = (Colony)target;
        final int turn = getGame().getTurn().getNumber();
        if (lastOffer == turn) return lbWait(lb, ", trading");
        if (isLoading() && unit.getColony() == colony && !load()) {
            return lbFail(lb, false, "nothing to sell");
        }

        final Unit.MoveType mt = travelToTarget((isLoading()) ? colony
            : customer, CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
        switch (mt) {
        case ENTER_SETTLEMENT_WITH_CARRIER_AND_GOODS: // Arrived
            getEuropeanAIPlayer().setVisited(customer);
            // First sell, and with the hold empty ask for goods.
            lastOffer = turn;
            offers++;
            if ((offers == 1 && offerGoods(customer))
                || (offers == 2 && requestGoods(customer))) {
                logger.finest(tag + " " + unit + " trades at " + customer.getName());
                lbAt(lb);
                return lbWait(lb, ", trades at ", customer.getName());
            }
            // The regular transport takes home what is aboard.
            return (offers < 2) ? lbWait(lb, ", nothing to offer")
                : lbDone(lb, false, "trade done at ", customer.getName());
        case MOVE: // Arrived at our own port
            return (isLoading() && unit.getColony() == colony && !load())
                ? lbFail(lb, false, "nothing to sell") : lbWait(lb);
        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);
        case MOVE_NO_TILE: case MOVE_ILLEGAL:
            return lbFail(lb, false, "no path");
        default:
            return lbWait(lb);
        }
    }

    /** Is the ship still on its way to fetch the goods? */
    private boolean isLoading() {
        return lastOffer < 0 && !getUnit().hasGoodsCargo();
    }

    /**
     * Load what the customer pays most for.
     *
     * @return True if there is something aboard.
     */
    private boolean load() {
        final Unit unit = getUnit();
        final Colony home = (Colony)colony;
        if (unit.getColony() != home) return false;
        while (unit.hasSpaceLeft()) {
            final GoodsType type = getBestGoods(home, ((Colony)target).getOwner());
            if (type == null || !AIMessage.askLoadGoods(home, type,
                    Math.min(home.getGoodsCount(type), GoodsContainer.CARGO_SIZE),
                    getAIUnit())) break;
        }
        return unit.hasGoodsCargo();
    }


    // Serialization

    private static final String COLONY_TAG = "colony";
    private static final String LAST_OFFER_TAG = "lastOffer";
    private static final String OFFERS_TAG = "offers";
    private static final String TARGET_TAG = "target";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (target != null) xw.writeAttribute(TARGET_TAG, target.getId());

        if (colony != null) xw.writeAttribute(COLONY_TAG, colony.getId());

        xw.writeAttribute(LAST_OFFER_TAG, lastOffer);

        xw.writeAttribute(OFFERS_TAG, offers);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        colony = xr.getLocationAttribute(getGame(), COLONY_TAG, false);

        lastOffer = xr.getAttribute(LAST_OFFER_TAG, -1);

        offers = xr.getAttribute(OFFERS_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
