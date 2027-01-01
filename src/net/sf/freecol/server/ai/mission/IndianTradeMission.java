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

package net.sf.freecol.server.ai.mission;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Logger;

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
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.model.NativeKnowledge;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.NativeRivalry;
import net.sf.freecol.server.model.NativeStrategy;
import net.sf.freecol.server.model.TradeTalkSession;


/**
 * An inhabitant of a native settlement carries goods they have plenty of
 * to a colony or another settlement nearby, to barter them for what is
 * wanted at home: weapons and horses first (2026-12-26).
 */
public final class IndianTradeMission extends Mission {

    private static final Logger logger = Logger.getLogger(IndianTradeMission.class.getName());

    public static final String TAG = "indianTradeMission";

    /** The tag for this mission. */
    private static final String tag = "AI native barterer";

    /** The least to bring, and the least and most to ask at once. */
    private static final int MINIMUM = 20, LEAST = 10, MAXIMUM = 50;

    /** What anyone keeps of arms and of horses: enough for one man. */
    private static final int KEEP_ARMS = 25;

    /** What a colony keeps of materials and of food. */
    private static final int COLONY_KEEPS = 50, COLONY_KEEPS_FOOD = 100;

    /** How much more arms and horses count than other goods. */
    private static final double WEIGHT_ARMS = 4.0;

    /** The same for a trade with a befriended nation. */
    private static final double WEIGHT_FRIENDS = 2.0;

    /** How long to wait for an answer, in turns. */
    private static final int PATIENCE = 2;

    /** What to bring where, and for what. */
    public static final class Trip {
        private final Settlement partner;
        private final AbstractGoods give, get;

        private Trip(Settlement partner, AbstractGoods give, AbstractGoods get) {
            this.partner = partner;
            this.give = give;
            this.get = get;
        }

        public Settlement getPartner() { return this.partner; }
        public AbstractGoods getGive() { return this.give; }
        public AbstractGoods getGet() { return this.get; }
    }

    private Location partner;
    private GoodsType give, get;
    private int giveAmount, getAmount;

    /** The turn of the offer, or -1 before it. */
    private int offered = -1;

    /** Is the business over, so that it is time to go home? */
    private boolean over = false;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param trip The {@code Trip} to make.
     */
    public IndianTradeMission(AIMain aiMain, AIUnit aiUnit, Trip trip) {
        super(aiMain, aiUnit);

        this.partner = trip.partner;
        this.give = trip.give.getType();
        this.giveAmount = trip.give.getAmount();
        this.get = trip.get.getType();
        this.getAmount = trip.get.getAmount();
    }

    /**
     * Creates a new {@code IndianTradeMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public IndianTradeMission(AIMain aiMain, AIUnit aiUnit,
                              FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    // What to trade

    private static int priceOf(Player player, GoodsType type, int amount) {
        final Market market = player.getMarket();
        return (market == null) ? type.getInitialSellPrice() * amount
            : market.getSalePrice(type, amount);
    }

    /** What a settlement can do without. */
    public static int getSpare(Settlement s, GoodsType type) {
        final int n = s.getGoodsCount(type);
        if (s instanceof IndianSettlement) {
            return n - ((type.getMilitary()) ? KEEP_ARMS
                : ((IndianSettlement)s).getWantedGoodsAmount(type));
        }
        return n - ((type.isFoodType()) ? COLONY_KEEPS_FOOD
            : (type.getMilitary()) ? KEEP_ARMS
            : (type.isBuildingMaterial()
                || type.isRawBuildingMaterial()) ? COLONY_KEEPS : 0);
    }

    /**
     * Would a colony of a computer player agree to a barter?
     *
     * @param colony The {@code Colony}.
     * @param give What it is offered.
     * @param get What is asked of it.
     * @return True if it has enough to spare, room, and does not lose by it.
     */
    public static boolean isAcceptable(Colony colony, AbstractGoods give,
                                       AbstractGoods get) {
        final Player owner = colony.getOwner();
        return getSpare(colony, get.getType()) >= get.getAmount()
            && colony.getGoodsCount(give.getType()) + give.getAmount()
                <= colony.getWarehouseCapacity()
            && priceOf(owner, give.getType(), give.getAmount())
                >= priceOf(owner, get.getType(), get.getAmount());
    }

    /** Will they go to this settlement to trade? */
    private static boolean isPartner(IndianSettlement home, Settlement s) {
        final Player natives = home.getOwner(), other = s.getOwner();
        if (s == home || !Map.isSameContiguity(home.getTile(), s.getTile())
            || !NativeKnowledge.knows(natives, s)
            || (other != natives && (natives.atWarWith(other)
                    || !natives.hasContacted(other)))) return false;
        if (s instanceof IndianSettlement) return true;
        final Tension alarm = home.getAlarm(other);
        return s instanceof Colony && home.hasContacted(other)
            && (alarm == null || alarm.getLevel()
                .compareTo(Tension.Level.ANGRY) <= 0);
    }

    /**
     * Find the best trade for a settlement.
     *
     * @param is The {@code IndianSettlement}.
     * @param unit The {@code Unit} to go.
     * @return A {@code Trip}, or null if there is nothing to do.
     */
    public static Trip findTrip(IndianSettlement is, Unit unit) {
        // What they can do without
        final List<Goods> offers = new ArrayList<>();
        for (Goods g : is.getSellGoods(unit)) {
            if (!g.getType().getMilitary() && g.getAmount() >= MINIMUM
                && offers.size() < 3) offers.add(g);
        }
        if (offers.isEmpty()) return null;

        // What they want
        final java.util.Map<GoodsType, Integer> wants = new LinkedHashMap<>();
        for (GoodsType gt : is.getSpecification().getStorableGoodsTypeList()) {
            final int need = is.getWantedGoodsAmount(gt) - is.getGoodsCount(gt);
            if (need < LEAST) continue;
            boolean wanted = gt.getMilitary();
            for (int i = 0; i < IndianSettlement.WANTED_GOODS_COUNT; i++) {
                wanted |= is.getWantedGoods(i) == gt;
            }
            if (wanted) wants.put(gt, Math.min(need, MAXIMUM));
        }

        Trip best = null;
        double bestScore = 0.0;
        for (Tile t : is.getTile().getSurroundingTiles(1,
                NativeStrategy.getTradeDistance(is.getOwner()))) {
            final Settlement s = t.getSettlement();
            if (s == null || !isPartner(is, s)
                || (s.getOwner() != is.getOwner() && !NativeRelations.will(is,
                        s.getOwner(), NativeRelations.Effect.BARTER))) continue;
            final int distance = t.getDistanceTo(is.getTile());
            for (GoodsType want : wants.keySet()) {
                final int most = Math.min(wants.get(want),
                    (s.getOwner().isAI()) ? getSpare(s, want) : s.getGoodsCount(want));
                if (most < LEAST) continue;
                for (Goods o : offers) {
                    if (o.getType() == want) continue;
                    final double rate = getRate(is, s, o, want, most);
                    int n = most;
                    if (n * rate > o.getAmount()) n = (int)(o.getAmount() / rate);
                    if (n < LEAST) continue;
                    final AbstractGoods
                        give = new AbstractGoods(o.getType(), Math.min(o.getAmount(),
                                Math.max(1, (int)Math.ceil(n * rate)))),
                        get = new AbstractGoods(want, n);
                    if (s instanceof Colony && s.getOwner().isAI()
                        && !isAcceptable((Colony)s, give, get)) continue;
                    if (s.getOwner().isIndian() && s.getGoodsCount(o.getType())
                        + give.getAmount() > s.getGoodsCapacity()) continue;
                    final double score = n * Math.max(1, want.getInitialSellPrice())
                        * ((want.getMilitary()) ? WEIGHT_ARMS : 1.0)
                        * ((s.getOwner().isIndian() && is.getOwner()
                                .getStance(s.getOwner()) == Stance.ALLIANCE)
                            ? WEIGHT_FRIENDS : 1.0) / (3.0 + distance);
                    if (score > bestScore) {
                        bestScore = score;
                        best = new Trip(s, give, get);
                    }
                }
            }
        }
        return best;
    }

    /**
     * How much of what they offer goes for one of what they want?
     *
     * Among each other it is what the goods are worth.  With Europeans it
     * is half way (as a factor) between two prices far apart: what they
     * pay and ask a visiting trader, for they think little of furs and
     * much of muskets, and what the goods cost and bring in Europe.  So
     * both sides are better off.
     */
    private static double getRate(IndianSettlement is, Settlement s, Goods offer,
                                  GoodsType want, int amount) {
        final GoodsType type = offer.getType();
        final int brought = offer.getAmount();
        if (!(s instanceof Colony)) {
            return Math.max(0.2, want.getInitialSellPrice()
                / (double)Math.max(1, type.getInitialSellPrice()));
        }
        final double theirs = is.getPriceToBuy(want, amount) / (double)amount
            / Math.max(1.0, is.getPriceToSell(type, brought) / (double)brought);
        final Market market = s.getOwner().getMarket();
        final double europe = ((market == null) ? want.getInitialSellPrice()
                : market.getBidPrice(want, amount) / (double)amount)
            / Math.max(1.0, priceOf(s.getOwner(), type, brought) / (double)brought);
        return Math.max(0.2, Math.sqrt(theirs * europe));
    }


    /** The talk at the colony is over: time to go home. */
    public void setOver() {
        this.over = true;
    }

    private IndianSettlement getHome() {
        return getUnit().getHomeIndianSettlement();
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
        final IndianSettlement home = unit.getHomeIndianSettlement();
        return (home == null || home.isDisposed()) ? "home-destroyed"
            : (!unit.canCarryGoods()) ? UNITNOTOFREQUIREDTYPE
            : null;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTarget() {
        return (this.over) ? getHome() : this.partner;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setTarget(Location target) {} // Fixed

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return getTarget();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        final String reason = invalidMissionReason(getAIUnit());
        return (reason != null) ? reason
            : (this.give == null || this.get == null) ? TARGETNULL : null;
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
        final IndianSettlement home = getHome();
        final int turn = getGame().getTurn().getNumber();
        if (!(this.partner instanceof Settlement)
            || ((Settlement)this.partner).isDisposed()
            || !isPartner(home, (Settlement)this.partner)) this.over = true;

        if (this.offered < 0 && !this.over && !unit.hasGoodsCargo()) {
            if (unit.getTile() != home.getTile()
                || home.getGoodsCount(this.give) < this.giveAmount
                || !AIMessage.askLoadGoods(home, this.give, this.giveAmount,
                                           getAIUnit())) {
                return lbFail(lb, false, "nothing to bring");
            }
        }
        if (this.offered >= 0 && !this.over) {
            if (turn - this.offered < PATIENCE) return lbWait(lb, ", waits for an answer");
            this.over = true;
        }
        if (this.over && !unit.hasGoodsCargo() && unit.getTile() != home.getTile()) {
            return lbDone(lb, false, "empty handed");
        }

        if (!isThere(unit)) {
            final Unit.MoveType mt = travelToTarget(getTarget(),
                CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
            switch (mt) {
            case MOVE_NO_REPAIR:
                return lbFail(lb, false, AIUNITDIED);
            case MOVE_NO_TILE: // No way to get there
                this.over = true;
                break;
            default:
                break;
            }
            if (!isThere(unit)) return lbWait(lb);
        }

        lbAt(lb);
        if (this.over) {
            unload(unit, home);
            return lbDone(lb, false, "back home");
        }
        final Player other = ((Settlement)this.partner).getOwner();
        if (!other.isAI() && TradeTalkSession.isTalking(other)) {
            return lbWait(lb, ", waits for the end of another talk");
        }
        final AbstractGoods gives = new AbstractGoods(this.give, this.giveAmount),
            gets = new AbstractGoods(this.get, this.getAmount);
        this.offered = turn;
        if (this.partner instanceof Colony || !other.isAI()) {
            if (!AIMessage.askTradeTalk(getAIPlayer(), TradeTalk.Action.OPEN,
                    new TradeTalk(unit, (Settlement)this.partner,
                        new TradeTalk.Side(Collections.singletonList(gets), 0),
                        new TradeTalk.Side(Collections.singletonList(gives), 0)))) {
                this.over = true;
            }
        } else {
            final IndianSettlement is = (IndianSettlement)this.partner;
            if (getSpare(is, this.get) >= this.getAmount) {
                GoodsContainer.moveGoods(unit.getGoodsContainer(), this.give,
                                         this.giveAmount, is.getGoodsContainer());
                GoodsContainer.moveGoods(is.getGoodsContainer(), this.get,
                                         this.getAmount, unit.getGoodsContainer());
                logger.info("Native barter: " + home.getName() + " gives " + gives
                    + " for " + gets + " at " + is.getName());
                NativeRivalry.bartered(home, is, gives, gets);
            }
            this.over = true;
        }
        return lbWait(lb, ", offers ", gives, " for ", gets);
    }

    /** Has the unit come home, or next to the partner? */
    private boolean isThere(Unit unit) {
        final Tile tile = unit.getTile(), there = getTarget().getTile();
        return tile != null && (tile == there
            || (!this.over && tile.isAdjacent(there)));
    }

    private static void unload(Unit unit, IndianSettlement home) {
        for (Goods g : unit.getCompactGoodsList()) {
            GoodsContainer.moveGoods(unit.getGoodsContainer(), g.getType(),
                                     g.getAmount(), home.getGoodsContainer());
        }
    }


    // Serialization

    private static final String GET_TAG = "get";
    private static final String GET_AMOUNT_TAG = "getAmount";
    private static final String GIVE_TAG = "give";
    private static final String GIVE_AMOUNT_TAG = "giveAmount";
    private static final String OFFERED_TAG = "offered";
    private static final String OVER_TAG = "over";
    private static final String PARTNER_TAG = "partner";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (this.partner != null) xw.writeAttribute(PARTNER_TAG, this.partner.getId());
        if (this.give != null) xw.writeAttribute(GIVE_TAG, this.give);
        xw.writeAttribute(GIVE_AMOUNT_TAG, this.giveAmount);
        if (this.get != null) xw.writeAttribute(GET_TAG, this.get);
        xw.writeAttribute(GET_AMOUNT_TAG, this.getAmount);
        xw.writeAttribute(OFFERED_TAG, this.offered);
        xw.writeAttribute(OVER_TAG, this.over);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.partner = xr.getLocationAttribute(getGame(), PARTNER_TAG, false);
        this.give = xr.getType(getSpecification(), GIVE_TAG,
                               GoodsType.class, (GoodsType)null);
        this.giveAmount = xr.getAttribute(GIVE_AMOUNT_TAG, 0);
        this.get = xr.getType(getSpecification(), GET_TAG,
                              GoodsType.class, (GoodsType)null);
        this.getAmount = xr.getAttribute(GET_AMOUNT_TAG, 0);
        this.offered = xr.getAttribute(OFFERED_TAG, -1);
        this.over = xr.getAttribute(OVER_TAG, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
