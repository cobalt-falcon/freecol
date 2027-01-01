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
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;


/**
 * What goods are worth to one side of a talk about trade, and what it
 * gives and wants for them (2026-12-31).
 */
public abstract class TradePrices {

    /** The most of one type of goods in a trade. */
    public static final int MAXIMUM = GoodsContainer.CARGO_SIZE;

    /** How many types of goods they offer by themselves. */
    private static final int TYPES = 3;


    /** Do they want to trade now? */
    public abstract boolean isOpen();

    /** What is an amount of goods worth to them when they get it? */
    public abstract double getWorth(GoodsType type, int amount);

    /** What is an amount of goods worth to them when they give it? */
    public abstract double getCost(GoodsType type, int amount);

    /**
     * What they can do without, and the gold they spend.
     *
     * @param unit The carrier that comes for it, if any.
     */
    public abstract Side getStock(Unit unit);

    /** What they like to have, best first, of what someone has. */
    public abstract List<GoodsType> getWanted(Side stock);

    /** What is all that they get worth? */
    public double getWorth(Side side) {
        double ret = side.getGold();
        for (AbstractGoods ag : side.getGoods()) {
            ret += getWorth(ag.getType(), ag.getAmount());
        }
        return ret;
    }

    /** What is all that they give worth? */
    public double getCost(Side side) {
        double ret = side.getGold();
        for (AbstractGoods ag : side.getGoods()) {
            ret += getCost(ag.getType(), ag.getAmount());
        }
        return ret;
    }

    /** Is there room to carry it? */
    public interface Room { boolean isFor(Side side); }

    /**
     * What do they give for something?
     *
     * @param worth What they get, as counted by {@link #getWorth}.
     * @param stock What they have.
     * @param room To check if it can be carried.
     * @return What they give at most.
     */
    public Side getPayment(double worth, Side stock, Room room) {
        final Side ret = new Side();
        double left = worth;
        for (AbstractGoods ag : stock.getGoods()) {
            if (ret.getGoods().size() >= TYPES || left < 1.0) break;
            final GoodsType type = ag.getType();
            int low = 0, high = ag.getAmount();
            while (low < high) { // The most for what is left
                final int n = (low + high + 1) / 2;
                if (getCost(type, n) <= left) low = n; else high = n - 1;
            }
            if (low <= 0) continue;
            ret.set(type, low);
            if (room.isFor(ret)) {
                left -= getCost(type, low);
            } else {
                ret.set(type, 0);
            }
        }
        ret.setGold(Math.min((int)left, stock.getGold()));
        return ret;
    }

    /**
     * What more do they want for something?
     *
     * @param worth What they want to get in all.
     * @param given What there is already, which stays.
     * @param stock What the other has.
     * @param more Whether to ask for goods that are not there yet.
     * @return The goods and gold to give, or null if there is not enough.
     */
    public Side getDemand(double worth, Side given, Side stock, boolean more) {
        final Side ret = new Side(given);
        final List<GoodsType> types = new ArrayList<>();
        for (AbstractGoods ag : given.getGoods()) types.add(ag.getType());
        if (more) {
            for (GoodsType gt : getWanted(stock)) {
                if (!types.contains(gt)) types.add(gt);
            }
        }
        int n = 0;
        for (GoodsType type : types) {
            if (getWorth(ret) >= worth) return ret;
            if (more && ++n > TYPES) break;
            final double rest = worth - getWorth(ret) + getWorth(type, ret.get(type));
            final int most = Math.min(stock.get(type), MAXIMUM);
            if (getWorth(type, most) <= getWorth(type, ret.get(type))) continue;
            int low = ret.get(type), high = most;
            while (low < high) { // The least that is enough
                final int i = (low + high) / 2;
                if (getWorth(type, i) >= rest) high = i; else low = i + 1;
            }
            ret.set(type, low);
        }
        final double rest = worth - getWorth(ret);
        if (rest <= 0.0) return ret;
        final int gold = ret.getGold() + (int)Math.ceil(rest);
        if ((!more && ret.getGold() == 0) || gold > stock.getGold()) return null;
        ret.setGold(gold);
        return ret;
    }

    /**
     * Give less of the same.
     *
     * @param side What they would have to give.
     * @param cost The most they want to give, as by {@link #getCost}.
     * @return What they give, empty if it comes to nothing.
     */
    public Side getLess(Side side, double cost) {
        for (int percent = 99; percent > 0; percent--) {
            final Side ret = new Side();
            for (AbstractGoods ag : side.getGoods()) {
                ret.set(ag.getType(), ag.getAmount() * percent / 100);
            }
            ret.setGold(side.getGold() * percent / 100);
            if (getCost(ret) <= cost) return ret;
        }
        return new Side();
    }

    /**
     * Give no more than needed of the same.
     *
     * @param side What the other would give.
     * @param worth What it must be worth, as by {@link #getWorth}.
     * @return What they give.
     */
    public Side getLeast(Side side, double worth) {
        for (int percent = 1; percent < 100; percent++) {
            final Side ret = new Side();
            for (AbstractGoods ag : side.getGoods()) {
                ret.set(ag.getType(), (ag.getAmount() * percent + 99) / 100);
            }
            ret.setGold((side.getGold() * percent + 99) / 100);
            if (getWorth(ret) >= worth) return ret;
        }
        return side;
    }
}
