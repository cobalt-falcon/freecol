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

package net.sf.freecol.common.model;

import java.util.ArrayList;
import java.util.List;


/**
 * What lies on the table when Europeans and natives talk about trade
 * (2026-12-27): what each side gives, what each has to give, and what the
 * natives say to it.  The same whether a wagon train or ship comes to a
 * native settlement, or a native trader to a colony.
 *
 * Only a message between server and player.  The rules, and what the
 * other side really wants, stay at the server
 * ({@link net.sf.freecol.server.model.TradeTalkSession}).
 *
 * One side talks, and the other answers (2026-12-31).  The Europeans
 * talk, unless a person plays the natives and the computer the others:
 * then it is that person who talks.
 */
public final class TradeTalk {

    /** What a player does. */
    public enum Action {
        /** Start to talk. */
        OPEN,
        /** Make this offer, or agree to it when it is theirs. */
        OFFER,
        /** Ask what they want for this, or give for this. */
        ASK,
        /** Give this away. */
        GIFT,
        /** Go away. */
        LEAVE,
        /** The people of our village decide about it themselves. */
        VILLAGE
    }

    /** What the other side says. */
    public enum Answer {
        /** The visitor is welcome, nothing is on the table. */
        WELCOME,
        /** The native trader says what he brings and wants. */
        VISIT,
        /** What they want, or give, as asked. */
        PRICE,
        /** Too little, but for this they do it. */
        COUNTER,
        /** The same, for the last time. */
        LAST,
        /** They think about our offer. */
        WAITING,
        /** They have no use for what is offered. */
        USELESS,
        /** The visitor can not carry that much. */
        NO_ROOM,
        /** Thanks for a gift. */
        THANKS,
        /** Agreed, and done. */
        AGREED,
        /** No agreement, the talk is over. */
        OVER,
        /** They are not in the mood, another time perhaps. */
        NOT_NOW,
        /** They do not want to talk. */
        HOSTILE;

        /** Is there nothing more to say? */
        public boolean isEnd() {
            return this == AGREED || this == OVER || this == NOT_NOW
                || this == HOSTILE;
        }
    }

    /** Goods and gold, of one side. */
    public static final class Side {

        private final List<AbstractGoods> goods = new ArrayList<>();
        private int gold = 0;

        public Side() {}

        public Side(List<? extends AbstractGoods> goods, int gold) {
            for (AbstractGoods ag : goods) add(ag.getType(), ag.getAmount());
            this.gold = Math.max(0, gold);
        }

        public Side(Side other) {
            this(other.goods, other.gold);
        }

        public List<AbstractGoods> getGoods() { return this.goods; }

        public int getGold() { return this.gold; }

        public void setGold(int gold) { this.gold = Math.max(0, gold); }

        /** How much of a type of goods is there? */
        public int get(GoodsType type) {
            for (AbstractGoods ag : this.goods) {
                if (ag.getType() == type) return ag.getAmount();
            }
            return 0;
        }

        /** Set the amount of a type of goods, none to remove it. */
        public void set(GoodsType type, int amount) {
            for (int i = 0; i < this.goods.size(); i++) {
                if (this.goods.get(i).getType() != type) continue;
                if (amount <= 0) {
                    this.goods.remove(i);
                } else {
                    this.goods.set(i, new AbstractGoods(type, amount));
                }
                return;
            }
            if (amount > 0) this.goods.add(new AbstractGoods(type, amount));
        }

        public void add(GoodsType type, int amount) {
            set(type, get(type) + amount);
        }

        public boolean isEmpty() {
            return this.goods.isEmpty() && this.gold == 0;
        }

        /** Are there no more goods and gold here than there? */
        public boolean isWithin(Side stock) {
            for (AbstractGoods ag : this.goods) {
                if (ag.getAmount() > stock.get(ag.getType())) return false;
            }
            return this.gold <= stock.gold;
        }

        /** Is any type of goods, or gold, here and there too? */
        public boolean isMixed(Side other) {
            for (AbstractGoods ag : this.goods) {
                if (other.get(ag.getType()) > 0) return true;
            }
            return this.gold > 0 && other.gold > 0;
        }

        /** What is here, without the types of goods, or gold, that are there. */
        public Side without(Side other) {
            final Side ret = new Side(this);
            for (AbstractGoods ag : other.goods) ret.set(ag.getType(), 0);
            if (other.gold > 0) ret.setGold(0);
            return ret;
        }

        /** Is it the same goods and gold, in whatever order? */
        public boolean isSame(Side other) {
            return isWithin(other) && other.isWithin(this);
        }

        /** What is here in words: "60 tools, 40 gold". */
        public StringTemplate getLabel() {
            final StringTemplate ret = StringTemplate.label(", ");
            for (AbstractGoods ag : this.goods) {
                ret.addStringTemplate(ag.getLabel());
            }
            if (this.gold > 0 || this.goods.isEmpty()) {
                ret.addStringTemplate(StringTemplate.template("goldAmount")
                    .addAmount("%amount%", this.gold));
            }
            return ret;
        }

        /** Write as text, "gold;type:amount;type:amount". */
        public String write() {
            final StringBuilder sb = new StringBuilder().append(this.gold);
            for (AbstractGoods ag : this.goods) {
                sb.append(';').append(ag.getType().getId())
                    .append(':').append(ag.getAmount());
            }
            return sb.toString();
        }

        /** Read what {@link #write} wrote.  Nonsense is left out. */
        public static Side read(Specification spec, String text) {
            final Side ret = new Side();
            if (text == null || text.isEmpty()) return ret;
            final String[] parts = text.split(";");
            try {
                ret.setGold(Integer.parseInt(parts[0]));
                for (int i = 1; i < parts.length; i++) {
                    final int at = parts[i].lastIndexOf(':');
                    final GoodsType type = (at < 0) ? null
                        : find(spec, parts[i].substring(0, at));
                    if (type != null) {
                        ret.add(type, Math.max(0, Integer.parseInt(parts[i]
                                    .substring(at + 1))));
                    }
                }
            } catch (NumberFormatException nfe) {
                return new Side();
            }
            return ret;
        }

        private static GoodsType find(Specification spec, String id) {
            for (GoodsType gt : spec.getGoodsTypeList()) {
                if (gt.getId().equals(id)) return gt;
            }
            return null;
        }

        @Override
        public String toString() { return write(); }
    }


    private final Unit unit;
    private final Settlement settlement;
    private final Side ours, theirs;

    /** Who talks, null for the Europeans. */
    private Player talker = null;

    /** The rest is only there in what the server sends. */
    private Answer answer = null;
    private Side ourStock = new Side(), theirStock = new Side();
    private final List<GoodsType> wanted = new ArrayList<>();
    private int patience = 0, maximumPatience = 0;


    /**
     * Create a trade talk.
     *
     * @param unit The {@code Unit} that visits.
     * @param settlement The {@code Settlement} visited.
     * @param ours What the one who talks gives.
     * @param theirs What the other gives.
     */
    public TradeTalk(Unit unit, Settlement settlement, Side ours,
                     Side theirs) {
        this.unit = unit;
        this.settlement = settlement;
        this.ours = ours;
        this.theirs = theirs;
    }


    public Unit getUnit() { return this.unit; }

    public Settlement getSettlement() { return this.settlement; }

    /** Does the other visit us, and not the other way round? */
    public boolean isVisit() {
        return getTalker() == this.settlement.getOwner();
    }

    /** Who talks, on our side. */
    public Player getTalker() {
        return (this.talker != null) ? this.talker
            : (this.settlement instanceof Colony) ? this.settlement.getOwner()
            : this.unit.getOwner();
    }

    public void setTalker(Player talker) { this.talker = talker; }

    /** Who answers, on the other side. */
    public Player getAnswerer() {
        return (isVisit()) ? this.unit.getOwner() : this.settlement.getOwner();
    }

    /** The same, as the other side sees it. */
    public TradeTalk turned() {
        final TradeTalk ret = new TradeTalk(this.unit, this.settlement,
                                            this.theirs, this.ours);
        ret.setTalker(getAnswerer());
        return ret;
    }

    /** What we give. */
    public Side getOurs() { return this.ours; }

    /** What they give. */
    public Side getTheirs() { return this.theirs; }

    public Answer getAnswer() { return this.answer; }

    public void setAnswer(Answer answer) { this.answer = answer; }

    public Side getOurStock() { return this.ourStock; }

    public Side getTheirStock() { return this.theirStock; }

    public void setStocks(Side ourStock, Side theirStock) {
        this.ourStock = ourStock;
        this.theirStock = theirStock;
    }

    /** What they like to have, of what we have. */
    public List<GoodsType> getWanted() { return this.wanted; }

    /** How many more offers they listen to.  A person has no such count. */
    public int getPatience() { return this.patience; }

    public int getMaximumPatience() { return this.maximumPatience; }

    public void setPatience(int patience, int maximum) {
        this.patience = patience;
        this.maximumPatience = maximum;
    }

    @Override
    public String toString() {
        return "[TradeTalk " + this.unit.getId() + " " + this.settlement.getId()
            + " " + this.answer + " " + getTalker().getSuffix() + "=" + this.ours
            + " " + getAnswerer().getSuffix() + "=" + this.theirs
            + " patience=" + this.patience + "]";
    }
}
