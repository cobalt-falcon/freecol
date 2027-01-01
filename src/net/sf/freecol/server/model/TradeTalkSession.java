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

package net.sf.freecol.server.model;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Answer;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.TradeTalkMessage;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Europeans and natives talk about trade, at a native settlement or at a
 * colony (2026-12-27).
 *
 * One side talks, the other answers.  The natives answer, unless a person
 * plays them and the computer the other side, which can be another native
 * nation too (2026-12-31).  With a person on both sides the offers go to
 * and fro until one agrees or leaves.
 *
 * Who answers starts with a price, and has a lowest price they keep for
 * themselves.  Every offer that is not enough gets a counter-offer: they
 * come down more the nearer the offer is.  It costs them patience, twice
 * for an insult.  With no patience left their offer is the last.  Prices
 * are in percent: what they want to get for 100 that they give, both as
 * {@link TradePrices} counts it.
 */
public class TradeTalkSession extends TimedSession {

    private static final Logger logger = Logger.getLogger(TradeTalkSession.class.getName());

    /** The lowest price, and how much it differs from time to time. */
    private static final int LOWEST = 85, LOWEST_SPREAD = 5;

    /** Of what they give in: at least, and more for a near offer. */
    private static final double GIVE_IN = 0.2, GIVE_IN_NEAR = 0.4;

    /** An offer of less than this part of their price is an insult. */
    private static final double INSULT = 0.5;

    /** What a European country asks at first, and how patient it is. */
    private static final double EUROPEAN_FIRST = 125;
    private static final int EUROPEAN_PATIENCE = 4;

    private final Unit unit;
    private final Settlement settlement;
    private final Player talker, answerer;

    /** The settlement of the one who answers, and of the one who talks. */
    private final IndianSettlement natives, home;

    /** Is there a person on both sides? */
    private final boolean shared;
    /** Whose offer lies there, if so, and does the other know of the talk? */
    private Player offerer = null;
    private boolean told = false;

    /** The moves the visitor had, to give back if nothing happened. */
    private final int movesLeft;

    /** The price now, the lowest price, and the patience. */
    private double price;
    private final double lowest;
    private int patience;
    private final int maximumPatience;

    /** Has anything been offered or given, and is it the last offer? */
    private boolean busy = false, last = false;

    private TradeTalk talk;

    /** Has a turn ended since the start, and who left? */
    private boolean turnEnded = false;
    private Player left = null;


    /**
     * Who talks when a unit visits a settlement, on whose behalf?
     *
     * @param visitor The {@code Player} that owns the unit.
     * @param host The {@code Player} that owns the settlement.
     * @return The {@code Player} that talks, the other answers.
     */
    public static Player findTalker(Player visitor, Player host) {
        return (visitor.isAI() != host.isAI()) ? ((visitor.isAI()) ? host : visitor)
            : (visitor.isEuropean() || !visitor.isAI()) ? visitor : host;
    }

    /**
     * Start to talk.
     *
     * @param unit The {@code Unit} that visits.
     * @param settlement The {@code Settlement} visited.
     * @param talker The {@code Player} that talks.
     * @param random A pseudo-random number source.
     * @param timeout The time to wait for an answer, in seconds.
     */
    public TradeTalkSession(Unit unit, Settlement settlement, Player talker,
                            Random random, long timeout) {
        super(makeSessionKey(TradeTalkSession.class, unit, settlement), timeout);

        this.unit = unit;
        this.settlement = settlement;
        this.talker = talker;
        this.answerer = (talker == unit.getOwner()) ? settlement.getOwner()
            : unit.getOwner();
        this.natives = getNatives(this.answerer);
        this.home = getNatives(this.talker);
        this.shared = !talker.isAI() && !this.answerer.isAI();
        this.movesLeft = unit.getMovesLeft();
        final NativeCharacter character = (this.answerer.isIndian())
            ? NativeCharacter.of(this.answerer) : null;
        this.price = (character == null) ? EUROPEAN_FIRST
            : character.getFirstPercent();
        this.lowest = LOWEST - LOWEST_SPREAD
            + randomInt(logger, "Lowest price", random, 2 * LOWEST_SPREAD + 1);
        this.patience = this.maximumPatience = (this.shared) ? 0
            : (character == null) ? EUROPEAN_PATIENCE : character.getPatience();
        this.talk = make(new Side(), new Side());
    }

    /** What settlement of a native nation is it about? */
    private IndianSettlement getNatives(Player player) {
        if (!player.isIndian()) return null;
        if (player.owns(this.settlement)) return (IndianSettlement)this.settlement;
        final IndianSettlement is = this.unit.getHomeIndianSettlement();
        return (is != null || player.isAI()) ? is
            : minimize(player.getIndianSettlementList(), s -> true,
                Comparator.comparingInt((IndianSettlement s) ->
                    s.getTile().getDistanceTo(this.unit.getTile())));
    }

    private TradeTalk make(Side ours, Side theirs) {
        final TradeTalk ret = new TradeTalk(this.unit, this.settlement,
                                            ours, theirs);
        ret.setTalker(this.talker);
        return ret;
    }


    /**
     * Is a player talking with natives already?  A person has one screen
     * for it, so the next trader waits for the end of the talk.
     *
     * @param player The {@code Player}.
     * @return True if so.
     */
    public static boolean isTalking(Player player) {
        return findSession(s -> s instanceof TradeTalkSession
            && (((TradeTalkSession)s).talker == player
                || (((TradeTalkSession)s).told
                    && ((TradeTalkSession)s).answerer == player))
            && !s.isComplete()) != null;
    }

    public Player getTalker() { return this.talker; }

    /** Is there a person on both sides? */
    public boolean isShared() { return this.shared; }

    /** Does the other side visit the one who talks? */
    private boolean isVisit() { return this.talker.owns(this.settlement); }

    private TradePrices getPrices() {
        return (this.natives != null)
            ? new NativePrices(this.natives, this.talker,
                               (isVisit()) ? null : this.unit)
            : new EuropeanPrices(this.answerer, this.talker, this.home,
                (isVisit()) ? null : (Colony)this.settlement);
    }

    private static Side sideOf(List<Goods> goods, int gold) {
        final Side ret = new Side();
        for (Goods g : goods) {
            if (g.getType().isStorable()) ret.add(g.getType(), g.getAmount());
        }
        ret.setGold(gold);
        return ret;
    }

    /** What does one of the two have here? */
    private Side getStock(Player player) {
        return sideOf((player.owns(this.settlement))
            ? this.settlement.getCompactGoodsList()
            : this.unit.getCompactGoodsList(), player.getGold());
    }

    private Side getOurStock() { return getStock(this.talker); }

    private Side getTheirStock() {
        if (this.shared) return getStock(this.answerer);
        final Side ret = getPrices().getStock(this.unit);
        return (isVisit()) ? sideOf(this.unit.getCompactGoodsList(), ret.getGold())
            : ret;
    }

    /** Can the visitor carry what he gets, without what he gives? */
    private boolean isRoom(Side ours, Side theirs) {
        if (isVisit()) return true;
        final int cargo = GoodsContainer.CARGO_SIZE;
        final Side aboard = sideOf(this.unit.getCompactGoodsList(), 0);
        int before = 0, after = 0;
        for (AbstractGoods ag : aboard.getGoods()) {
            before += (ag.getAmount() + cargo - 1) / cargo;
        }
        for (AbstractGoods ag : ours.getGoods()) {
            aboard.add(ag.getType(), -ag.getAmount());
        }
        for (AbstractGoods ag : theirs.getGoods()) {
            aboard.add(ag.getType(), ag.getAmount());
        }
        for (AbstractGoods ag : aboard.getGoods()) {
            after += (ag.getAmount() + cargo - 1) / cargo;
        }
        return after <= this.unit.getSpaceLeft() + before;
    }

    /** Is everybody still where they were? */
    private boolean isPossible() {
        return !this.unit.isDisposed() && !this.settlement.isDisposed()
            && (this.natives == null || !this.natives.isDisposed())
            && this.unit.hasTile()
            && this.unit.getTile().isAdjacent(this.settlement.getTile());
    }

    /** Is a side made of real goods in amounts that fit in a trade? */
    private static boolean isValid(Side side, Side stock) {
        if (!side.isWithin(stock)) return false;
        for (AbstractGoods ag : side.getGoods()) {
            if (ag.getAmount() > NativePrices.MAXIMUM) return false;
        }
        return true;
    }

    /** What lies on the table now, with what they say. */
    private TradeTalk answer(Answer answer, Side ours, Side theirs) {
        final TradeTalk ret = make(ours, theirs);
        ret.setAnswer(answer);
        if (!answer.isEnd()) {
            final Side stock = getOurStock();
            ret.setStocks(stock, getTheirStock());
            if (!this.shared) {
                ret.getWanted().addAll(getPrices().getWanted(stock));
            }
        }
        ret.setPatience(this.patience, this.maximumPatience);
        return this.talk = ret;
    }

    /** Somebody goes away: no need to tell them that it is over. */
    public void leave(Player player) { this.left = player; }

    /** What was said last. */
    public TradeTalk getTalk() { return this.talk; }

    /** The price at this moment, in percent.  For tests. */
    public double getPrice() { return this.price; }

    /**
     * Welcome a visitor.
     *
     * @return The {@code TradeTalk} to send.
     */
    public TradeTalk welcome() {
        final Tension alarm = (this.natives == null) ? null
            : this.natives.getAlarm(this.talker);
        return answer(((this.shared) ? !this.talker.atWarWith(this.answerer)
                    : getPrices().isOpen()) ? Answer.WELCOME
                : (!this.talker.atWarWith(this.answerer)
                    && (alarm == null || alarm.getLevel()
                        .compareTo(Tension.Level.DISPLEASED) <= 0)) ? Answer.NOT_NOW
                : Answer.HOSTILE,
                      new Side(), new Side());
    }

    /**
     * A native trader says what he brings, and what he wants for it.
     *
     * @param ours What he wants.
     * @param theirs What he gives.
     * @return The {@code TradeTalk} to send, or null if it is impossible.
     */
    public TradeTalk visit(Side ours, Side theirs) {
        if (!isPossible() || ours.isEmpty() || theirs.isEmpty()
            || !isValid(ours, getOurStock())
            || !isValid(theirs, getTheirStock())) return null;
        final TradePrices prices = getPrices();
        // He starts with his own price, and never gave more than that.
        this.price = 100.0 * prices.getWorth(ours) / prices.getCost(theirs);
        return answer(Answer.VISIT, ours, theirs);
    }

    /**
     * A European trader comes to a native settlement and says what he
     * wants for the best he has.
     *
     * @return The {@code TradeTalk} to send, or null if it is impossible.
     */
    public TradeTalk propose() {
        final Side cargo = getTheirStock();
        if (!isPossible() || this.home == null
            || cargo.getGoods().isEmpty()) return null;
        final NativePrices usual = NativePrices.usual(this.home, this.answerer);
        final List<GoodsType> wanted = usual.getWanted(cargo);
        final GoodsType type = (wanted.isEmpty())
            ? cargo.getGoods().get(0).getType() : wanted.get(0);
        final Side theirs = new Side();
        theirs.set(type, Math.min(cargo.get(type), TradePrices.MAXIMUM));
        final TradeTalk ret = ask(new Side(), theirs, usual.getStock(null));
        if (ret == null || ret.getAnswer() != Answer.PRICE
            || ret.getOurs().isEmpty()) return null;
        ret.setAnswer(Answer.VISIT);
        return ret;
    }

    /** Do they agree to this at the price of the moment? */
    private boolean isEnough(TradePrices prices, Side ours, Side theirs) {
        return prices.getWorth(ours) * 100.0 + 0.001
            >= this.price * prices.getCost(theirs);
    }

    /**
     * An offer by the one who talks.
     *
     * @param ours What they give.
     * @param theirs What they want for it.
     * @param cs A {@code ChangeSet} to update.
     * @return The {@code TradeTalk} to send, or null if it is impossible.
     */
    public TradeTalk offer(Side ours, Side theirs, ChangeSet cs) {
        if (!isPossible() || ours.isEmpty() || theirs.isEmpty()
            || !isValid(ours, getOurStock())
            || !isValid(theirs, getTheirStock())) return null;
        // Nobody buys gold with gold (2026-12-28)
        if (ours.isMixed(theirs)) {
            return answer(Answer.USELESS, ours, theirs);
        }
        final TradePrices prices = getPrices();
        if (!isRoom(ours, theirs)) {
            return answer(Answer.NO_ROOM, ours, theirs);
        }
        final boolean same = this.talk.getAnswer() != Answer.USELESS
            && this.talk.getAnswer() != Answer.NO_ROOM
            && ours.isSame(this.talk.getOurs())
            && theirs.isSame(this.talk.getTheirs());
        this.busy = true;
        if (same || isEnough(prices, ours, theirs)) {
            return deal(ours, theirs, cs);
        }
        if (this.last) return answer(Answer.OVER, ours, theirs);

        // How near is it, 1 for their price?
        final double near = 100.0 * prices.getWorth(ours)
            / prices.getCost(theirs) / this.price;
        if (near < INSULT) {
            this.patience -= 2;
        } else {
            this.patience--;
            this.price -= Math.max(0.0, this.price - this.lowest) * (GIVE_IN
                + GIVE_IN_NEAR * (near - INSULT) / (1.0 - INSULT));
            if (isEnough(prices, ours, theirs)) {
                return deal(ours, theirs, cs);
            }
        }
        this.patience = Math.max(0, this.patience);
        if (prices.getWorth(ours) <= 0.0) {
            this.last = this.patience <= 0;
            return answer((this.last) ? Answer.OVER : Answer.USELESS,
                          ours, theirs);
        }

        // More of the same for it, or else less for that
        Side more = prices.getDemand(prices.getCost(theirs) * this.price / 100.0,
                                     ours, getOurStock(), false),
            less = theirs;
        if (more == null || !isRoom(more, theirs)) {
            more = ours;
            less = prices.getLess(theirs,
                prices.getWorth(ours) * 100.0 / this.price);
        }
        this.last = this.patience <= 0;
        if (less.isEmpty()) {
            return answer((this.last) ? Answer.OVER : Answer.USELESS,
                          ours, theirs);
        }
        return answer((this.last) ? Answer.LAST : Answer.COUNTER, more, less);
    }

    /**
     * Ask what they want for something of theirs, or else give for
     * something of ours.
     *
     * @param ours What the one who talks gives.
     * @param theirs What the other gives.
     * @return The {@code TradeTalk} to send, or null if it is impossible.
     */
    public TradeTalk ask(Side ours, Side theirs) {
        return ask(ours, theirs, getOurStock());
    }

    private TradeTalk ask(Side ours, Side theirs, Side all) {
        if (!isPossible() || (ours.isEmpty() && theirs.isEmpty())
            || !isValid(ours, getOurStock())
            || !isValid(theirs, getTheirStock())) return null;
        if (ours.isMixed(theirs)) {
            return answer(Answer.USELESS, ours, theirs);
        }
        final TradePrices prices = getPrices();
        final Answer price = (this.last) ? Answer.LAST : Answer.PRICE;
        if (theirs.isEmpty()) {
            final Side payment = prices.getPayment(
                prices.getWorth(ours) * 100.0 / this.price,
                getTheirStock().without(ours), n -> isRoom(ours, n));
            if (payment.isEmpty()) {
                return answer(Answer.USELESS, ours, payment);
            }
            // They need not take it all, unless that makes the room
            final Side least = prices.getLeast(ours,
                prices.getCost(payment) * this.price / 100.0);
            return answer(price, (isRoom(least, payment)) ? least : ours,
                          payment);
        }
        final double worth = prices.getCost(theirs) * this.price / 100.0;
        final Side stock = all.without(theirs);
        // First of what was offered already, from nothing, then of all.
        Side demand = null;
        for (AbstractGoods ag : ours.getGoods()) {
            final Side only = new Side();
            only.set(ag.getType(), stock.get(ag.getType()));
            final Side one = new Side();
            one.set(ag.getType(), 1);
            demand = prices.getDemand(worth, one, only, false);
            if (demand != null) break;
        }
        if (demand == null && ours.getGold() > 0
            && Math.ceil(worth) <= stock.getGold()) {
            demand = new Side();
            demand.setGold((int)Math.ceil(worth));
        }
        if (demand == null) {
            demand = prices.getDemand(worth, new Side(), stock, true);
        }
        if (demand != null) {
            return answer((isRoom(demand, theirs)) ? price : Answer.NO_ROOM,
                          demand, theirs);
        }
        // Not enough of anything: all they like, for less
        final Side liked = new Side();
        for (GoodsType gt : prices.getWanted(stock)) {
            liked.set(gt, Math.min(stock.get(gt), TradePrices.MAXIMUM));
        }
        liked.setGold(stock.getGold());
        final Side less = prices.getLess(theirs,
            prices.getWorth(liked) * 100.0 / this.price);
        return answer((less.isEmpty() || !isRoom(liked, less)) ? Answer.USELESS
            : price, (less.isEmpty()) ? ours : liked,
            (less.isEmpty()) ? theirs : less);
    }

    /**
     * A gift by the one who talks.
     *
     * @param ours What they give, goods only.
     * @param cs A {@code ChangeSet} to update.
     * @return The {@code TradeTalk} to send, or null if it is impossible.
     */
    public TradeTalk gift(Side ours, ChangeSet cs) {
        if (!isPossible() || ours.getGoods().isEmpty()
            || ours.getGold() > 0
            || !isValid(ours, getOurStock())) return null;
        this.busy = true;
        // They judge it before it is in their store
        csThank(this.natives, this.talker, ours, true, cs);
        csMove(ours, new Side(), cs);
        if (this.natives == null) {
            NativePlay.csGift((ServerPlayer)this.answerer, this.talker, ours, cs);
        }
        if (!this.answerer.isAI()) {
            for (AbstractGoods ag : ours.getGoods()) {
                cs.addMessage(this.answerer,
                    new ModelMessage(ModelMessage.MessageType.GIFT_GOODS,
                                     "deliverGift.goods", this.settlement,
                                     ag.getType())
                        .addStringTemplate("%player%", this.talker.getNationLabel())
                        .addNamed("%type%", ag.getType())
                        .addAmount("%amount%", ag.getAmount())
                        .addName("%settlement%", this.settlement.getName()));
            }
        }
        return answer(Answer.THANKS, new Side(), new Side());
    }

    private TradeTalk deal(Side ours, Side theirs, ChangeSet cs) {
        final Map<GoodsType, Integer> each = new HashMap<>();
        if (!isVisit() && this.natives != null) { // Remember what they pay
            final NativePrices prices = getNativePrices();
            for (AbstractGoods ag : ours.getGoods()) {
                each.put(ag.getType(), (int)Math.round(prices
                        .getWorth(ag.getType(), ag.getAmount()) / ag.getAmount()));
            }
        }
        csThank(this.natives, this.talker, ours, false, cs);
        csThank(this.home, this.answerer, theirs, false, cs);
        csMove(ours, theirs, cs);
        if (this.answerer.isEuropean()) {
            NativePlay.csTraded((ServerPlayer)this.answerer, this.talker, ours, cs);
        }
        each.forEach((type, n) ->
            cs.addSale(this.talker, this.natives, type, n));
        logger.info("Trade talk: " + this.talker.getName() + " gives "
            + ours + " for " + theirs + " to " + this.answerer.getName()
            + " at " + this.settlement.getName()
            + ((this.shared) ? "" : ", " + Math.round(this.price) + "%, lowest "
                + Math.round(this.lowest) + "%"));
        return answer(Answer.AGREED, ours, theirs);
    }

    /** Move the goods and the gold. */
    private void csMove(Side ours, Side theirs, ChangeSet cs) {
        final GoodsLocation place = (GoodsLocation)this.settlement,
            from = (isVisit()) ? place : this.unit,
            to = (isVisit()) ? this.unit : place;
        for (AbstractGoods ag : ours.getGoods()) {
            GoodsLocation.moveGoods(from, ag.getType(), ag.getAmount(), to);
        }
        for (AbstractGoods ag : theirs.getGoods()) {
            GoodsLocation.moveGoods(to, ag.getType(), ag.getAmount(), from);
        }
        if (this.natives != null) {
            NativeRivalry.csArmed(this.answerer, this.talker, ours.getGoods(), cs);
        }
        if (this.home != null) {
            NativeRivalry.csArmed(this.talker, this.answerer, theirs.getGoods(), cs);
        }

        final Player host = this.settlement.getOwner(), visitor = this.unit.getOwner();
        if (this.settlement instanceof ServerIndianSettlement) {
            final ServerIndianSettlement sis = (ServerIndianSettlement)this.settlement;
            sis.updateWantedGoods();
            sis.getTile().updateIndianSettlement(visitor);
            cs.add(See.only(visitor), sis.getTile());
            if (!host.isAI()) cs.add(See.only(host), sis.getTile());
        } else {
            cs.add(See.only(host), this.settlement.getGoodsContainer());
        }
        if (isVisit()) {
            cs.add(See.only(visitor), this.unit.getGoodsContainer());
        } else {
            cs.add(See.perhaps(), this.unit);
        }

        final int gold = theirs.getGold() - ours.getGold();
        if (gold != 0) {
            this.answerer.setGold(Math.max(0, this.answerer.getGold()));
            this.answerer.modifyGold(-gold);
            this.talker.modifyGold(gold);
            for (Player p : new Player[] { this.talker, this.answerer }) {
                cs.addPartial(See.only(p), p, "gold", String.valueOf(p.getGold()));
            }
        }
    }

    private NativePrices getNativePrices() {
        return new NativePrices(this.natives, this.talker,
                                (isVisit()) ? null : this.unit);
    }

    /**
     * A trade or gift makes natives friendlier, for a while.
     *
     * @param is Their {@code IndianSettlement}, or null if it is about
     *     somebody else.
     * @param other The other {@code Player}.
     * @param side What they get.
     * @param gift Whether they get it for nothing.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csThank(IndianSettlement is, Player other, Side side,
                         boolean gift, ChangeSet cs) {
        if (is == null) return;
        final NativePrices prices = (is == this.natives) ? getNativePrices()
            : new NativePrices(is, other, null);
        final double worth = prices.getWorth(side);
        NativeRelations.csCredit(is, other, gift, (gift)
            ? NativeRelations.getCredit(is, worth, GameOptions.ALARM_BONUS_GIFT)
            : NativeRelations.getCredit(is, worth - side.getGold(),
                                        GameOptions.ALARM_BONUS_SELL)
                + NativeRelations.getCredit(is, side.getGold(),
                                            GameOptions.ALARM_BONUS_BUY), cs);
    }


    // With a person on both sides

    /** The talk as one of the two sees it. */
    private TradeTalk view(Player player, Answer answer) {
        final TradeTalk ret = (player == this.talker)
            ? make(this.talk.getOurs(), this.talk.getTheirs())
            : make(this.talk.getOurs(), this.talk.getTheirs()).turned();
        ret.setAnswer(answer);
        if (!answer.isEnd()) {
            ret.setStocks(getStock(player), getStock((player == this.talker)
                    ? this.answerer : this.talker));
        }
        return ret;
    }

    private void csSend(Player player, Answer answer, ChangeSet cs) {
        cs.add(See.only(player), new TradeTalkMessage(view(player, answer))
            .tell(this.unit, player));
    }

    /**
     * One person makes the other an offer, or agrees to one.
     *
     * @param player The {@code Player} that acts.
     * @param gives What they give.
     * @param gets What they want for it.
     * @param timeout The time the other has to answer, in seconds.
     * @param cs A {@code ChangeSet} to update.
     * @return The {@code TradeTalk} to send back, or null if it is
     *     impossible.
     */
    public TradeTalk bid(Player player, Side gives, Side gets, long timeout,
                         ChangeSet cs) {
        final boolean first = player == this.talker;
        final Player other = (first) ? this.answerer : this.talker;
        final Side ours = (first) ? gives : gets, theirs = (first) ? gets : gives;
        if (!isPossible() || ours.isEmpty() || theirs.isEmpty()
            || !isValid(ours, getOurStock())
            || !isValid(theirs, getTheirStock())) return null;
        if (ours.isMixed(theirs) || !isRoom(ours, theirs)) {
            this.offerer = null;
            answer((ours.isMixed(theirs)) ? Answer.USELESS : Answer.NO_ROOM,
                   ours, theirs);
            return view(player, this.talk.getAnswer());
        }
        if (this.offerer == other && ours.isSame(this.talk.getOurs())
            && theirs.isSame(this.talk.getTheirs())) {
            this.busy = true;
            deal(ours, theirs, cs);
            csSend(other, Answer.AGREED, cs);
            return view(player, Answer.AGREED);
        }
        final boolean start = !this.told;
        if (start && isTalking(other)) {
            answer(Answer.NOT_NOW, new Side(), new Side());
            return view(player, Answer.NOT_NOW);
        }
        this.told = true;
        this.offerer = player;
        answer(Answer.WAITING, ours, theirs);
        csSend(other, (start) ? Answer.VISIT : Answer.COUNTER, cs);
        restart(timeout);
        return view(player, Answer.WAITING);
    }


    /**
     * The talk ends.
     *
     * @param cs A {@code ChangeSet} to update.
     * @return Whether the session was already complete.
     */
    @Override
    public boolean complete(ChangeSet cs) {
        final boolean ret = super.complete(cs);
        if (ret) return ret;
        if (this.talk.getAnswer() == null || !this.talk.getAnswer().isEnd()) {
            answer(Answer.OVER, this.talk.getOurs(), this.talk.getTheirs());
            // Out of time, or the other left: the dialog is still open
            if (this.left != this.talker) csSend(this.talker, Answer.OVER, cs);
            if (this.told && this.left != this.answerer) {
                csSend(this.answerer, Answer.OVER, cs);
            }
        }
        if (isVisit()) { // Tell the trader that it is over
            if (this.answerer.isAI()) {
                cs.add(See.only(this.answerer), new TradeTalkMessage(this.talk));
            }
        } else if (!this.busy && !this.unit.isDisposed()) {
            this.unit.setMovesLeft(this.movesLeft);
            cs.addPartial(See.only(this.talker), this.unit,
                "movesLeft", String.valueOf(this.unit.getMovesLeft()));
        }
        return ret;
    }

    /**
     * {@inheritDoc}
     *
     * The natives move last, so a trader arrives right before the new turn.
     * The player has the turn that follows to talk with him (2026-12-28).
     */
    @Override
    protected boolean outlivesTurn() {
        final boolean ret = isVisit() && !this.turnEnded;
        this.turnEnded = true;
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean complete(boolean result) { // It took too long
        final ChangeSet cs = new ChangeSet();
        final boolean ret = complete(cs);
        if (!ret) ((ServerGame)this.unit.getGame()).sendToAll(cs);
        return ret;
    }
}
