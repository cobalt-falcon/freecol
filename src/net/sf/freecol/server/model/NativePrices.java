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

import java.util.ArrayList;
import java.util.List;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.FeatureContainer;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.any;


/**
 * What goods are worth to the people of a native settlement when they
 * trade with a European (2026-12-27): what they get counted at the price
 * they pay, what they give at the price they ask.  They pay with goods,
 * and with the gold their nation really has.
 */
public final class NativePrices extends TradePrices {

    /** How many types of goods they show. */
    private static final int SHOWN = 8;

    private final IndianSettlement is;
    private final Player european;
    private final int anger;
    private final boolean open;
    /** Is it about the pay of a warrior? */
    private final boolean service;
    private final List<Modifier> buying, selling;


    /**
     * @param is The {@code IndianSettlement} that trades.
     * @param european The European {@code Player}.
     * @param unit The carrier that visits the settlement, null if there
     *     is none.
     */
    public NativePrices(IndianSettlement is, Player european, Unit unit) {
        this.is = is;
        this.european = european;
        final Tension tension = is.getAlarm(european);
        final Tension.Level level = (tension == null) ? Tension.Level.HAPPY
            : tension.getLevel();
        this.anger = getAnger(level);
        this.service = false;
        this.open = isOpen(is, european, unit, level);
        this.buying = getModifiers(unit, true);
        this.selling = getModifiers(unit, false);
    }


    /**
     * What goods are worth to them as the pay of a warrior: half as
     * much as when a trader brings them, for they have to fetch them.
     * Their mood is in the price of the warrior already.  They always
     * take trade goods, which are made for them.
     */
    private NativePrices(IndianSettlement is, Player european) {
        this(is, european, 2, true);
    }

    private NativePrices(IndianSettlement is, Player european, int anger,
                         boolean service) {
        this.is = is;
        this.european = european;
        this.anger = anger;
        this.service = service;
        this.open = true;
        this.buying = getModifiers(null, true);
        this.selling = getModifiers(null, false);
    }

    /**
     * What is usual in a settlement, whatever its people think of the
     * other.
     *
     * @param is The {@code IndianSettlement}.
     * @param other The {@code Player} they trade with.
     * @return The {@code NativePrices}.
     */
    static NativePrices usual(IndianSettlement is, Player other) {
        return new NativePrices(is, other, 1, false);
    }

    /**
     * What do they want for a price in gold?  Goods they like first, and
     * gold for the rest.
     *
     * @param is The {@code IndianSettlement} that serves.
     * @param european The European {@code Player} that pays.
     * @param price The price in gold.
     * @param stock What the Europeans have for it.
     * @return What to give, or null if there is not enough.
     */
    public static Side getPay(IndianSettlement is, Player european, int price,
                              Side stock) {
        return new NativePrices(is, european)
            .getDemand(price, new Side(), stock, true);
    }

    /**
     * Is it enough for a price in gold?
     *
     * @param is The {@code IndianSettlement} that serves.
     * @param european The European {@code Player} that pays.
     * @param price The price in gold.
     * @param pay What is given.
     * @return True if they are content with it.
     */
    public static boolean isEnough(IndianSettlement is, Player european,
                                   int price, Side pay) {
        return new NativePrices(is, european).getWorth(pay) >= price;
    }

    /** How many times worse the prices are because they are angry. */
    private static int getAnger(Tension.Level level) {
        switch (level) {
        case HAPPY: case CONTENT:
            return 1;
        case DISPLEASED:
            return 2;
        default:
            return 3;
        }
    }

    /**
     * Do they receive a trader?  That depends on their mood, but the angry
     * always want something to fight with.  Without a visitor, it is what
     * can be expected of them.
     */
    private static boolean isOpen(IndianSettlement is, Player european,
                                  Unit unit, Tension.Level level) {
        if (unit == null) return level.compareTo(Tension.Level.DISPLEASED) <= 0;
        return (level == Tension.Level.ANGRY
                && any(unit.getGoodsList(), g -> g.getType().getMilitary()))
            || NativeRelations.will(is, european,
                NativeRelations.Effect.RECEIVE_TRADER);
    }

    private List<Modifier> getModifiers(Unit unit, boolean buying) {
        final Specification spec = this.is.getSpecification();
        final List<Modifier> ret = new ArrayList<>();
        if (this.is.hasMissionary(this.european)
            && spec.getBoolean(GameOptions.ENHANCED_MISSIONARIES)) {
            ret.addAll(this.is.getMissionary().getMissionaryTradeModifiers(buying));
        }
        if (unit != null && unit.isNaval()) {
            final int penalty = spec.getInteger(GameOptions.SHIP_TRADE_PENALTY);
            spec.getModifiers(Modifier.SHIP_TRADE_PENALTY).forEach(m ->
                ret.add(Modifier.makeModifier(m)
                    .setValue((buying) ? penalty : -penalty)));
        }
        if (this.is.isLinkedToColonyOf(this.european)) {
            ret.add(new Modifier("model.modifier.roadTrade", (buying)
                    ? RoadNetwork.TRADE_BONUS : -RoadNetwork.TRADE_BONUS,
                    Modifier.ModifierType.PERCENTAGE,
                    Specification.ROAD_LINK_SOURCE));
        }
        return ret;
    }

    /** Do they want to trade with this player now? */
    @Override
    public boolean isOpen() { return this.open; }

    /** What is an amount of goods worth to them when they get it? */
    @Override
    public double getWorth(GoodsType type, int amount) {
        if (amount <= 0) return 0.0;
        return Math.max(0.0, FeatureContainer.applyModifiers(
                (float)this.is.getPriceToBuy(type, Math.min(amount, MAXIMUM)),
                this.is.getGame().getTurn(), this.buying)) / this.anger;
    }

    /** What is an amount of goods worth to them when they give it? */
    @Override
    public double getCost(GoodsType type, int amount) {
        if (amount <= 0) return 0.0;
        return Math.max(1.0, FeatureContainer.applyModifiers(
                (float)this.is.getPriceToSell(type, Math.min(amount, MAXIMUM)),
                this.is.getGame().getTurn(), this.selling)) * this.anger;
    }

    /** The gold they really have. */
    public int getPurse() { return Math.max(0, this.is.getOwner().getGold()); }

    /** What the settlement can do without, and the gold of the nation. */
    @Override
    public Side getStock(Unit unit) {
        final Side ret = new Side();
        for (Goods g : this.is.getSellGoods(unit)) {
            if (ret.getGoods().size() >= SHOWN) break;
            if (ret.get(g.getType()) == 0) {
                ret.set(g.getType(), Math.min(g.getAmount(), MAXIMUM));
            }
        }
        ret.setGold(getPurse());
        return ret;
    }

    /** What they like to have, best first, of what someone has. */
    @Override
    public List<GoodsType> getWanted(Side stock) {
        final List<GoodsType> ret = new ArrayList<>();
        for (int i = 0; i < IndianSettlement.WANTED_GOODS_COUNT; i++) {
            final GoodsType type = this.is.getWantedGoods(i);
            if (type != null && !ret.contains(type) && stock.get(type) > 0
                && getWorth(type, 1) > 0.0) ret.add(type);
        }
        for (AbstractGoods ag : stock.getGoods()) {
            final GoodsType type = ag.getType();
            if (type.getMilitary() && !ret.contains(type)
                && this.is.getWantedGoodsAmount(type)
                    > this.is.getGoodsCount(type)) ret.add(type);
        }
        if (this.service) {
            for (AbstractGoods ag : stock.getGoods()) {
                final GoodsType type = ag.getType();
                if (type.isTradeGoods() && !ret.contains(type)
                    && getWorth(type, 1) > 0.0) ret.add(0, type);
            }
        }
        return ret;
    }

    /**
     * What would a settlement give a visitor who does not haggle?
     *
     * @param is The {@code IndianSettlement}.
     * @param european The {@code Player} that comes to trade.
     * @param goods The goods to bring.
     * @return What they take, and what they give for it; may be empty.
     */
    public static Side[] estimate(IndianSettlement is, Player european,
                                List<? extends AbstractGoods> goods) {
        final NativePrices prices = new NativePrices(is, european, null);
        final Side brought = new Side(goods, 0);
        if (!prices.isOpen()) return new Side[] { new Side(), new Side() };
        final double percent = NativeCharacter.of(is.getOwner()).getFirstPercent();
        final Side payment = prices.getPayment(prices.getWorth(brought)
            * 100.0 / percent, prices.getStock(null), s -> true);
        return new Side[] { (payment.isEmpty()) ? new Side()
            : prices.getLeast(brought, prices.getCost(payment) * percent / 100.0),
            payment };
    }
}
