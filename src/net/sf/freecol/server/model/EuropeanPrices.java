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
import java.util.Comparator;
import java.util.List;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.ai.mission.IndianTradeMission;


/**
 * What goods are worth to a European country of the computer when it
 * trades with a native nation that somebody plays (2026-12-31).
 *
 * The prices are those the computer players use among themselves: in a
 * native settlement those of its people, and in a colony half way
 * between those and what the goods bring and cost in Europe.
 */
public final class EuropeanPrices extends TradePrices {

    /** How many types of goods they show, and ask for. */
    private static final int SHOWN = 8, WANTED = 3;

    /** They spend only a part of their gold on this, and no more than this. */
    private static final int GOLD_PART = 5, GOLD_MOST = 300;

    private final Player european;
    private final Player natives;
    private final Colony colony;
    private final NativePrices usual;


    /**
     * @param european The European {@code Player}.
     * @param natives The native {@code Player}.
     * @param is Their {@code IndianSettlement} it is about, null if none.
     * @param colony The {@code Colony} where they trade, null in the
     *     native settlement.
     */
    public EuropeanPrices(Player european, Player natives, IndianSettlement is,
                          Colony colony) {
        this.european = european;
        this.natives = natives;
        this.colony = colony;
        this.usual = (is == null) ? null : NativePrices.usual(is, european);
    }

    /** What is it worth to them, between two ways to count it? */
    private double between(double natives, double europe) {
        return (this.usual == null) ? europe
            : (this.colony == null) ? natives
            : Math.sqrt(Math.max(1.0, natives) * Math.max(1.0, europe));
    }

    /** How much more of it can they store? */
    private int getRoom(GoodsType type) {
        return (this.colony == null || type.limitIgnored()) ? MAXIMUM
            : Math.max(0, this.colony.getWarehouseCapacity()
                - this.colony.getGoodsCount(type));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isOpen() {
        return !this.european.atWarWith(this.natives);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getWorth(GoodsType type, int amount) {
        final int n = Math.min(Math.min(amount, MAXIMUM), getRoom(type));
        if (n <= 0) return 0.0;
        final Market market = this.european.getMarket();
        return between((this.usual == null) ? 0.0 : this.usual.getCost(type, n),
            (market == null) ? type.getInitialSellPrice() * n
                : market.getSalePrice(type, n));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getCost(GoodsType type, int amount) {
        final int n = Math.min(amount, MAXIMUM);
        if (n <= 0) return 0.0;
        final Market market = this.european.getMarket();
        final double europe = (market == null) ? type.getInitialSellPrice() * n
            : market.getBidPrice(type, n),
            there = (this.usual == null) ? 0.0 : this.usual.getWorth(type, n);
        // What the natives do not care for is no gift to them
        return Math.max(1.0, (there < 1.0) ? europe : between(there, europe));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Side getStock(Unit unit) {
        final Side ret = new Side();
        for (AbstractGoods ag : getSpare()) {
            if (ret.getGoods().size() >= SHOWN) break;
            ret.set(ag.getType(), ag.getAmount());
        }
        ret.setGold(Math.min(GOLD_MOST,
                Math.max(0, this.european.getGold()) / GOLD_PART));
        return ret;
    }

    private List<AbstractGoods> getSpare() {
        final List<AbstractGoods> ret = new ArrayList<>();
        if (this.colony == null) return ret;
        for (Goods g : this.colony.getCompactGoodsList()) {
            final int n = (!g.getType().isStorable()) ? 0
                : IndianTradeMission.getSpare(this.colony, g.getType());
            if (n > 0) ret.add(new AbstractGoods(g.getType(), Math.min(n, MAXIMUM)));
        }
        ret.sort(Comparator.comparingDouble((AbstractGoods ag) ->
                (this.usual == null) ? 0.0
                    : this.usual.getWorth(ag.getType(), ag.getAmount()))
            .reversed().thenComparing(ag -> ag.getType().getId()));
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<GoodsType> getWanted(Side stock) {
        final Market market = this.european.getMarket();
        final List<AbstractGoods> goods = new ArrayList<>();
        for (AbstractGoods ag : stock.getGoods()) {
            if (!ag.getType().isFoodType() && getWorth(ag.getType(), 1) > 0.0) {
                goods.add(ag);
            }
        }
        goods.sort(Comparator.comparingInt((AbstractGoods ag) ->
                (market == null) ? 0
                    : market.getSalePrice(ag.getType(), ag.getAmount()))
            .reversed().thenComparing(ag -> ag.getType().getId()));
        final List<GoodsType> ret = new ArrayList<>();
        for (AbstractGoods ag : goods) {
            if (ret.size() < WANTED) ret.add(ag.getType());
        }
        return ret;
    }
}
