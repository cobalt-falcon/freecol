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
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.BorderTradeItem;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.MediateTradeItem;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.TreatyRoute;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Treaties between natives and Europeans (alpha 8, 2026-12-30, see
 * .codex/NATIVE_DIPLOMACY.md).
 *
 * The chief answers by chance, but with the same mood for some turns
 * ({@link NativeRelations#getMood}): asking again does not help, a better
 * offer does.
 */
public final class NativeDiplomacy {

    private static final Logger logger = Logger.getLogger(NativeDiplomacy.class.getName());

    /** How likely they agree for each level of their attitude, in %. */
    private static final int[] ALLIANCE = { 40, 15, 3, 0, 0 },
        BORDER = { 80, 80, 60, 30, 10 };

    /** What a common enemy adds to the chance of an alliance. */
    private static final int COMMON_ENEMY = 20;

    /** What it matters who they are and how strong, for a peace. */
    private static final int CHARACTER = 15, WEAKER = 15;

    /** The least and the most chance of a peace. */
    private static final int LEAST = 5, MOST = 95;

    /** How likely a fair price is taken. */
    private static final int FAIR = 75;

    /** Gold that takes off one point of grudge, at a peace. */
    private static final int PRICE_OF_GRUDGE = 4;

    /** Gold that makes any other treaty 1% more likely, and the most. */
    private static final int PRICE_OF_CHANCE = 50, BOUGHT = 20;

    /** How near a mood has to be to let them know that more may do. */
    private static final int NEARLY = 25;

    /** The most kinds of goods they offer. */
    private static final int TYPES = 3;

    /** How near a colony has to be to feel crowded, in tiles. */
    private static final int NEIGHBOUR = 6;

    /** The land around a village they can tell of. */
    private static final int REGION = 4;

    /** Some chiefs are too proud for a war that goes badly, in %. */
    private static final int PROUD = 10;

    private NativeDiplomacy() {}


    private static Player getNatives(DiplomaticTrade dt) {
        return (dt.getSender().isIndian()) ? dt.getSender() : dt.getRecipient();
    }

    static boolean isFighting(Player natives, Player european) {
        final Stance stance = natives.getStance(european);
        return stance == Stance.WAR || stance == Stance.CEASE_FIRE;
    }

    /** How many can fight on land? */
    static int countFighters(Player player) {
        return count(player.getUnits(), u -> !u.isNaval() && u.isOffensiveUnit());
    }


    // What it is worth

    /** What goods are worth: their price in Europe, for the European. */
    private static int getWorth(Player european, GoodsType type, int amount) {
        final Market market = european.getMarket();
        return (market == null) ? 2 * amount : market.getSalePrice(type, amount);
    }

    /** What an item is worth to the natives, always positive. */
    private static int getWorth(Player natives, Player european, TradeItem ti) {
        final Goods goods = ti.getGoods();
        if (goods != null) {
            return getWorth(european, goods.getType(), goods.getAmount());
        } else if (ti instanceof MapTradeItem) {
            return Math.abs(ti.evaluateFor(natives));
        } else if (ti instanceof InciteTradeItem) {
            return (ti.getSource() == natives)
                ? Math.max(0, InciteTradeItem.inciteCost(natives, european,
                                                         ti.getVictim()))
                : Math.max(0, InciteTradeItem.inciteValue(natives, ti.getVictim()));
        }
        return Math.max(0, ti.getGold());
    }

    /** What the natives get out of it, below zero if they have to pay. */
    private static int getSurplus(DiplomaticTrade dt) {
        final Player natives = getNatives(dt), european = dt.getOtherPlayer(natives);
        int ret = 0;
        for (TradeItem ti : dt.getItems()) {
            if (isShared(ti)) continue;
            final int worth = getWorth(natives, european, ti);
            ret += (ti.getSource() == natives) ? -worth : worth;
        }
        return ret;
    }

    private static boolean isShared(TradeItem ti) {
        return ti.getStance() != null || ti instanceof BorderTradeItem;
    }

    /** Whom are they asked to make peace with, or null. */
    private static Player getMediated(DiplomaticTrade dt) {
        final TradeItem ti = find(dt.getItems(), i -> i instanceof MediateTradeItem);
        return (ti == null) ? null : ((MediateTradeItem)ti).getEnemy();
    }

    /** Something they do or give for the other. */
    private static boolean isFavour(TradeItem ti) {
        return !isShared(ti) && !(ti instanceof MediateTradeItem);
    }


    // The answer

    /**
     * How likely do natives agree?
     *
     * @param dt The {@code DiplomaticTrade}, with natives.
     * @return The chance, in %.
     */
    public static int getChance(DiplomaticTrade dt) {
        final Player natives = getNatives(dt), european = dt.getOtherPlayer(natives);
        if (dt.isEmpty() || getObstacle(dt) != null) return 0;
        final int level = natives.getTension(european).getLevel().ordinal(),
            surplus = getSurplus(dt);
        final Stance stance = dt.getStance();
        int asked = 0, chance = 100;
        for (TradeItem ti : dt.getItemsGivenBy(natives)) {
            if (!isShared(ti)) asked += getWorth(natives, european, ti);
        }
        final boolean peace = stance == Stance.PEACE && isFighting(natives, european),
            border = any(dt.getItems(), i -> i instanceof BorderTradeItem),
            favour = any(dt.getItemsGivenBy(natives), NativeDiplomacy::isFavour);
        final Player mediated = getMediated(dt);
        if (peace) chance = getPeaceChance(natives, european, surplus);
        if (border) {
            chance = Math.min(chance, BORDER[level] + ((peace) ? 0 : buy(surplus)));
        }
        if (stance == Stance.ALLIANCE) {
            chance = Math.min(chance, (ALLIANCE[level] <= 0) ? 0
                : ALLIANCE[level] + buy(surplus)
                    + ((natives.getCommonEnemy(european) != null) ? COMMON_ENEMY : 0));
        }
        if (!peace && !border && stance != Stance.ALLIANCE && favour) {
            // Just a deal.  Nobody has much to do with whom he hates.
            chance = (asked <= 0) ? MOST
                : Math.min(MOST, FAIR * (asked + surplus) / asked);
            if (any(dt.getItemsGivenBy(natives), i -> isFavour(i)
                    && !(i instanceof InciteTradeItem))) {
                chance = Math.min(chance, NativeRelations.Effect.BARTER
                    .getChance(level));
            }
        }
        if (mediated != null) { // As if the other had asked for it
            chance = Math.min(chance, getPeaceChance(natives, mediated, surplus));
        }
        for (TradeItem ti : dt.getItemsGivenBy(natives)) {
            if (ti instanceof InciteTradeItem) {
                chance = NativeStrategy.adjustIncite(natives, ti.getVictim(), chance);
            }
        }
        return Math.max(0, Math.min(100, chance));
    }

    private static int buy(int surplus) {
        return Math.min(BOUGHT, surplus / PRICE_OF_CHANCE);
    }

    /** What a payment takes off the grudge when they make peace. */
    private static int getPaid(int grudge, int surplus) {
        return Math.min(grudge / 2, surplus / PRICE_OF_GRUDGE);
    }

    /** How likely do they agree to a border, or an alliance, for nothing? */
    static int getBorderChance(Player natives, Player other) {
        return BORDER[natives.getTension(other).getLevel().ordinal()];
    }

    static int getAllianceChance(Player natives, Player other) {
        final int chance = ALLIANCE[natives.getTension(other).getLevel().ordinal()];
        return (chance <= 0) ? 0 : chance
            + ((natives.getCommonEnemy(other) != null) ? COMMON_ENEMY : 0);
    }

    static int getPeaceChance(Player natives, Player european, int surplus) {
        final int grudge = NativeRelations.getGrudge(natives, european).getValue(),
            lasting = NativeRelations.getGrudge(natives, european).getLasting(),
            rest = Math.max(lasting, grudge + Tension.PEACE_TREATY_MODIFIER
                - getPaid(grudge, surplus));
        final NativeCharacter character = NativeCharacter.of(natives);
        int chance = 100 - Math.max(0, rest - Tension.PEACE_GRUDGE) / 10;
        if (character == NativeCharacter.WARRIOR) chance -= CHARACTER;
        if (character == NativeCharacter.PEACEMAKER) chance += CHARACTER;
        if (countFighters(natives) < countFighters(european)) chance += WEAKER;
        chance = Math.max(LEAST, Math.min(MOST, chance));
        // Who goes to war does not give it up the next day
        return (NativeStrategy.isYoungWar(natives, european))
            ? chance / NativeStrategy.EARLY_PEACE : chance;
    }

    /**
     * Is there something that makes it impossible, whatever is paid?
     *
     * @return What they say of it, as a message key, or null.
     */
    private static String getObstacle(DiplomaticTrade dt) {
        final Player natives = getNatives(dt), european = dt.getOtherPlayer(natives);
        final Stance stance = dt.getStance();
        final boolean fighting = isFighting(natives, european),
            peace = stance == Stance.PEACE && fighting,
            asks = any(dt.getItems(), i -> isShared(i) || i.getSource() == natives);
        if (dt.checkRemoteItems() != null) return "nativeTalk.no";
        if (stance == Stance.ALLIANCE
            && StanceTradeItem.isTaken(natives, european)) return "nativeTalk.taken";
        if (fighting && !peace && asks) return "nativeTalk.war";
        if (stance == Stance.ALLIANCE && natives.hasBeenBetrayedBy(european)) {
            return "nativeTalk.betrayed";
        }
        final TreatyRoute route = TreatyRoute.find(natives, european);
        for (TradeItem ti : dt.getItems()) {
            final Goods goods = ti.getGoods();
            if (goods != null && (route == null
                    || goods.getLocation() != route.get(ti.getSource()))) {
                return "nativeTalk.no";
            }
            if (goods != null && ti.getSource() == natives) {
                if (goods.getAmount() > sum(route.getNative().getSellGoods(null),
                        g -> g.getType() == goods.getType(), Goods::getAmount)) {
                    return "nativeTalk.cannotSpare";
                }
            } else if (ti.getGold() > 0 && ti.getSource() == natives
                && !natives.checkGold(ti.getGold())) {
                return "nativeTalk.cannotSpare";
            } else if (ti instanceof MediateTradeItem) {
                final Player enemy = ((MediateTradeItem)ti).getEnemy();
                if (ti.getSource() != natives || !ti.isValid()) return "nativeTalk.notYou";
                if (!isFighting(natives, enemy)) return "nativeTalk.noWarThere";
            } else if (ti instanceof InciteTradeItem && ti.getSource() == natives) {
                if (!natives.hasContacted(ti.getVictim())) return "nativeTalk.unknown";
                if (InciteTradeItem.inciteCost(natives, european, ti.getVictim()) < 0
                    || natives.atWarWith(ti.getVictim())) return "nativeTalk.noWar";
            }
            if (!ti.isValid()) return "nativeTalk.no";
        }
        return null;
    }

    /** The mood of the chief, see {@link NativeRelations#getMood}. */
    static int getMood(Player natives, Player european) {
        final IndianSettlement capital = NativeRelations.getCapital(natives);
        return (capital == null) ? 50 : NativeRelations.getMood(capital, european);
    }

    /**
     * Do the natives agree?  Leaves what they say in the treaty.
     *
     * @param dt The {@code DiplomaticTrade} a European proposes.
     * @return True if they do.
     */
    public static boolean answer(DiplomaticTrade dt) {
        final Player natives = getNatives(dt), european = dt.getOtherPlayer(natives);
        final String obstacle = getObstacle(dt);
        final Player mediated = (obstacle != null) ? null : getMediated(dt);
        // It is about the other nation, so the mood is that towards it
        final int chance = getChance(dt), mood = getMood(natives,
            (mediated != null) ? mediated : european);
        final boolean yes = mood <= chance,
            // Then the enemy is asked the same
            ret = yes && (mediated == null
                || NativeRivalry.wants(mediated, natives, NativeRivalry.Pact.PEACE));
        dt.setReply((ret) ? null : (obstacle != null) ? obstacle
            : (yes) ? "nativeTalk.enemyRefuses"
            : (chance > 0 && mood - chance <= NEARLY) ? "nativeTalk.nearly"
            : "nativeTalk.no");
        logger.info(natives.getName() + " " + ((ret) ? "agree" : "refuse") + " "
            + dt + " of " + european.getName() + ", chance " + chance
            + " mood " + mood + ((yes && !ret) ? ", but not the enemy" : ""));
        return ret;
    }


    // What comes of it

    /** What there was before a treaty is carried out. */
    static final class Deal {
        private final Player natives, european;
        private final int surplus, grudge;
        private final boolean peace, plain;

        private Deal(DiplomaticTrade dt) {
            this.natives = getNatives(dt);
            this.european = dt.getOtherPlayer(this.natives);
            this.surplus = getSurplus(dt);
            this.grudge = NativeRelations.getGrudge(this.natives, this.european)
                .getValue();
            this.peace = dt.getStance() == Stance.PEACE
                && isFighting(this.natives, this.european);
            this.plain = none(dt.getItemsGivenBy(this.natives), i -> !isShared(i));
        }
    }

    /**
     * A treaty is about to be carried out.
     *
     * @param dt The {@code DiplomaticTrade}.
     * @return What to give to {@link #csEnd}, null if it is not with natives.
     */
    static Deal begin(DiplomaticTrade dt) {
        return (dt.withNatives() && dt.getSender().isEuropean()
            != dt.getRecipient().isEuropean()) ? new Deal(dt) : null;
    }

    /**
     * A treaty was carried out.  What was paid for a peace takes away
     * some of the grudge; a gift with anything else is just a gift.
     *
     * @param deal What there was before.
     * @param route The way of the goods, may be null.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csEnd(Deal deal, TreatyRoute route, ChangeSet cs) {
        if (deal == null) return;
        final Player natives = deal.natives, european = deal.european;
        if (deal.peace) {
            final int paid = getPaid(deal.grudge, Math.max(0, deal.surplus));
            if (paid > 0) {
                NativeRelations.csDeed(natives, european, -paid,
                                       NativeDeed.PAID, cs);//+til
            }
            // Not again for what this was about
            NativeRelations.getGrudge(natives, european).setCovered(
                NativeRelations.getGrudge(natives, european).getValue());
        } else if (deal.plain && deal.surplus > 0) {
            final IndianSettlement is = (route != null) ? route.getNative()
                : NativeRelations.getCapital(natives);
            if (is == null) return;
            NativeRelations.csCredit(is, european, true, NativeRelations
                .getCredit(is, deal.surplus, GameOptions.ALARM_BONUS_GIFT), cs);//+til
        }
    }


    // What they propose

    /**
     * What can a village do without, that a colony has room for?
     *
     * @param is The {@code IndianSettlement}.
     * @param colony The {@code Colony}.
     * @param most What it may be worth at most, in gold.
     * @return The goods.
     */
    static Side getSpare(IndianSettlement is, Colony colony, int most) {
        final Side ret = new Side();
        final Player european = colony.getOwner();
        final Market market = european.getMarket();
        if (market == null) return ret;
        for (Goods g : is.getSellGoods(null)) {
            if (ret.getGoods().size() >= TYPES) break;
            final GoodsType type = g.getType();
            final int price = market.getSalePrice(type, 1);
            if (price <= 0 || ret.get(type) > 0) continue;
            ret.set(type, Math.min(g.getAmount(), Math.min(
                        (most - NativeHelp.getValue(european, ret)) / price,
                        colony.getWarehouseCapacity() - colony.getGoodsCount(type))));
        }
        return ret;
    }

    /** Add goods from a settlement to a treaty. */
    private static void add(DiplomaticTrade dt, Player from, Settlement place,
                            GoodsType type, int amount) {
        if (amount <= 0) return;
        dt.add(new GoodsTradeItem(dt.getGame(), from, dt.getOtherPlayer(from),
                new Goods(dt.getGame(), place, type, amount)));
    }

    /**
     * Ask for goods the village wants and the colony has, or else gold.
     *
     * @param dt The {@code DiplomaticTrade} to add it to.
     * @param natives The native {@code Player}.
     * @param route The way for the goods, may be null.
     * @param worth What it should be worth.
     */
    private static void demand(DiplomaticTrade dt, Player natives,
                               TreatyRoute route, int worth) {
        final Player european = dt.getOtherPlayer(natives);
        int left = worth, types = 0;
        if (route != null) {
            for (GoodsType type : route.getNative().getWantedGoods()) {
                if (type == null || types >= TYPES) continue;
                final int price = Math.max(1, getWorth(european, type, 1)),
                    n = Math.min(route.getEuropean().getGoodsCount(type),
                        Math.min(100, (left + price - 1) / price)) / 10 * 10;
                if (n <= 0) continue;
                add(dt, european, route.getEuropean(), type, n);
                left -= n * price;
                types++;
            }
        }
        left = (left + 5) / 10 * 10;
        if (left > 0) dt.add(new GoldTradeItem(dt.getGame(), european, natives, left));
    }

    /**
     * Pay a sum in goods the other can use, from a colony, and the rest
     * in gold.  For computer players.
     *
     * @param dt The {@code DiplomaticTrade} to add it to.
     * @param european The {@code Player} that pays.
     * @param worth What it should be worth.
     * @param keep What is not to be given away.
     * @return True if the player can pay it.
     */
    public static boolean pay(DiplomaticTrade dt, Player european, int worth,
                              java.util.function.Predicate<GoodsType> keep) {
        final Player natives = dt.getOtherPlayer(european);
        final TreatyRoute route = TreatyRoute.find(natives, european);
        int left = worth;
        if (route != null) {
            for (GoodsType type : european.getSpecification().getStorableGoodsTypeList()) {
                final int price = getWorth(european, type, 1);
                if (price <= 0 || left <= 0 || keep.test(type)) continue;
                final int n = Math.min(route.getEuropean().getGoodsCount(type) / 2,
                                       left / price) / 10 * 10;
                add(dt, european, route.getEuropean(), type, n);
                left -= n * price;
            }
        }
        if (left <= 0) return true;
        if (!european.checkGold(left)) return false;
        dt.add(new GoldTradeItem(dt.getGame(), european, natives, left));
        return true;
    }

    private static DiplomaticTrade begin(Player natives, Player european) {
        return new DiplomaticTrade(natives.getGame(), TradeContext.REMOTE,
                                   natives, european, null, 0);
    }

    private static DiplomaticTrade stance(Player natives, Player european,
                                          Stance stance) {
        final Game game = natives.getGame();
        final DiplomaticTrade ret = begin(natives, european);
        ret.add(new StanceTradeItem(game, natives, european, stance));
        return ret;
    }

    private static boolean wants(DiplomaticTrade dt) {
        final Player natives = getNatives(dt);
        return getMood(natives, dt.getOtherPlayer(natives)) <= getChance(dt);
    }

    /**
     * What would natives propose to a European now?
     *
     * @param natives The native {@code Player}.
     * @param european The European {@code Player}.
     * @param random A pseudo-random number source.
     * @return A treaty, or null if there is no reason for one.
     */
    public static DiplomaticTrade propose(Player natives, Player european,
                                          Random random) {
        if (!european.isEuropean() || european.isMetropole()
            || DiplomaticTrade.checkRemote(natives, european) != null
            || !european.hasSettlements() || !natives.hasSettlements()) return null;
        final TreatyRoute route = TreatyRoute.find(natives, european);

        if (isFighting(natives, european)) {
            final DiplomaticTrade dt = stance(natives, european, Stance.PEACE);
            final int grudge = NativeRelations.getGrudge(natives, european).getValue(),
                claim = Math.max(100, grudge / 2);
            if (NativeStrategy.isLosing(natives, european)
                || countFighters(natives) < countFighters(european)) {
                if (!wants(dt)) return null;
                if (randomInt(logger, "Proud", random, 100) < PROUD) {
                    // Too proud to ask, or to see how it stands
                    if (randomInt(logger, "How proud", random, 2) == 0) return null;
                    demand(dt, natives, route, 3 * claim);
                } else if (route != null) {
                    final int most = 150 + 50 * natives.getSettlementCount();
                    for (AbstractGoods ag : getSpare(route.getNative(),
                            (Colony)route.getEuropean(), most).getGoods()) {
                        add(dt, natives, route.getNative(), ag.getType(),
                            ag.getAmount());
                    }
                }
            } else {
                demand(dt, natives, route, claim);
                if (!wants(dt)) return null;
            }
            return dt;
        }

        final Tension.Level level = natives.getTension(european).getLevel();
        final NativeAim.Goal goal = natives.getAim().getGoal();
        if (level == Tension.Level.DISPLEASED || level == Tension.Level.ANGRY) {
            final DiplomaticTrade dt = begin(natives, european);
            dt.add(new BorderTradeItem(natives.getGame(), natives, european));
            return (isCrowded(natives, european)
                && BorderTradeItem.isPossible(natives, european) && wants(dt))
                ? dt : null;
        }
        if (level != Tension.Level.HAPPY && (goal != NativeAim.Goal.TRADE
                || level != Tension.Level.CONTENT)) return null;
        if (natives.getStance(european) == Stance.PEACE
            && level == Tension.Level.HAPPY
            && (goal == NativeAim.Goal.GUARD
                || any(natives.getGame().getLivePlayerList(natives, european),
                       p -> natives.atWarWith(p)))) {
            final DiplomaticTrade dt = stance(natives, european, Stance.ALLIANCE);
            if (wants(dt)) return dt;
        }
        if (route != null && isNew(route.getNative(), european)) {
            final DiplomaticTrade dt = begin(natives, european);
            dt.add(new MapTradeItem(natives.getGame(), natives, european));
            demand(dt, natives, route, MapTradeItem.getGiverCost(natives));
            if (wants(dt)) return dt;
        }
        return null;
    }

    /**
     * What do natives propose to a neighbour that they told to stay away?
     *
     * @param natives The native {@code Player}.
     * @param european The European {@code Player}.
     * @return A border agreement, or null if that is not possible.
     */
    public static DiplomaticTrade proposeBorder(Player natives, Player european) {
        if (DiplomaticTrade.checkRemote(natives, european) != null
            || !BorderTradeItem.isPossible(natives, european)) return null;
        final DiplomaticTrade dt = begin(natives, european);
        dt.add(new BorderTradeItem(natives.getGame(), natives, european));
        return dt;
    }

    /** Is there a colony near one of their villages? */
    private static boolean isCrowded(Player natives, Player european) {
        return any(natives.getIndianSettlementList(), is ->
            any(european.getColonyList(), c ->
                c.getTile().getDistanceTo(is.getTile()) <= NEIGHBOUR
                    && NativeKnowledge.knows(natives, c)));
    }

    /** Is the land around a village still new to a player? */
    private static boolean isNew(IndianSettlement is, Player european) {
        final List<Tile> all = new ArrayList<>();
        for (Tile t : is.getTile().getSurroundingTiles(REGION)) all.add(t);
        return 3 * count(all, t -> !t.isExploredBy(european)) >= all.size();
    }


    // The debug mode

    /** Explain how likely the main treaties are, without paying. */
    static String explain(Player natives, Player european) {
        final StringTemplate t = StringTemplate.template("nativeWhy.treaties")
            .addAmount("%mood%", getMood(natives, european));
        final DiplomaticTrade border = begin(european, natives);
        border.add(new BorderTradeItem(natives.getGame(), european, natives));
        return Messages.message(t
            .addAmount("%peace%", getChance(stance(european, natives, Stance.PEACE)))
            .addAmount("%alliance%", getChance(stance(european, natives, Stance.ALLIANCE)))
            .addAmount("%border%", getChance(border))
            .addAmount("%covered%", NativeRelations.getGrudge(natives, european)
                .getCovered()));
    }
}
