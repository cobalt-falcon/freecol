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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.NativeHelpMessage;
import net.sf.freecol.server.FreeColServer;
import static net.sf.freecol.common.util.CollectionUtils.*;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Natives under attack ask a friendly player for help, for goods or
 * gold (2026-12-13).  Accepting brings the pay and means war with the
 * attacker (if not already); refusing disappoints them.  It happens now
 * and then, not every turn: a nation asks at most once in
 * {@link #COOLDOWN} turns, and only by chance.  Computer players are
 * asked just like human ones (alpha 7).
 */
public final class NativeHelp {

    private static final Logger logger = Logger.getLogger(NativeHelp.class.getName());

    /** Turns between two requests of one nation. */
    public static final int COOLDOWN = 20;

    /** One request in this many eligible turns, on average. */
    public static final int CHANCE = 6;

    /** They do not ask for help for an offer worth less than this. */
    private static final int LEAST = 50;

    /** What they hold against who refuses. */
    public static final int REFUSED = Tension.TENSION_ADD_MINOR,
        REFUSED_BY_ALLY = Tension.TENSION_ADD_NORMAL;

    /**
     * How likely a computer player helps when it gets what it would ask
     * for a war itself, and the most there can be, in %.
     */
    private static final int FAIR_CHANCE = 50, MOST_CHANCE = 90;

    /**
     * Open requests per game: helper id + natives id -> request.
     * Kept per game: player ids repeat from one game to the next.
     */
    private static final Map<net.sf.freecol.common.model.Game, Map<String, Request>> pendingByGame
        = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Map<String, Request> pending(Player p) {
        return pendingByGame.computeIfAbsent(p.getGame(),
            g -> java.util.Collections.synchronizedMap(new HashMap<>()));
    }

    /** What is asked, and what for. */
    private static final class Request {
        private final Player enemy;
        private final Side offer;
        /** Where the goods come from and go to, null if there are none. */
        private final IndianSettlement from;
        private final Colony to;

        private Request(Player enemy, Side offer, IndianSettlement from,
                        Colony to) {
            this.enemy = enemy;
            this.offer = offer;
            this.from = from;
            this.to = to;
        }
    }

    private NativeHelp() {}


    /**
     * What can they offer: first the goods that the village nearest to the
     * helper can do without, then gold.
     */
    private static Request getRequest(Player natives, Player helper,
                                      Player enemy) {
        final int most = 150 + 50 * natives.getSettlementCount();
        final int gold = natives.getGold() / 2;
        IndianSettlement from = null;
        Colony to = null;
        int distance = Integer.MAX_VALUE;
        for (IndianSettlement is : natives.getIndianSettlementList()) {
            for (Colony c : helper.getColonyList()) {
                final int d = is.getTile().getDistanceTo(c.getTile());
                if (d < distance
                    && net.sf.freecol.common.model.Map.isSameContiguity(is.getTile(), c.getTile())
                    && !is.getSellGoods(null).isEmpty()) {
                    from = is;
                    to = c;
                    distance = d;
                }
            }
        }
        final Side offer = new Side();
        final Market market = helper.getMarket();
        if (from != null && market != null) {
            for (AbstractGoods ag : NativeDiplomacy.getSpare(from, to, most)
                     .getGoods()) offer.set(ag.getType(), ag.getAmount());
        }
        offer.setGold(Math.min(gold, most - getValue(helper, offer)) / 10 * 10);
        return new Request(enemy, offer, from, to);
    }

    /**
     * A native nation at war may ask a friendly player for help, and
     * else a befriended native nation.
     *
     * @param natives The native {@code ServerPlayer}.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csMaybeAsk(ServerPlayer natives, Random random,
                                  ChangeSet cs) {
        final int turn = natives.getGame().getTurn().getNumber();
        final int last = natives.getHelpTurn();
        if (last >= 0 && turn - last < COOLDOWN) return;
        List<Player> enemies = new ArrayList<>();
        for (Player p : natives.getGame().getLivePlayerList(natives)) {
            if (natives.atWarWith(p)) enemies.add(p);
        }
        if (enemies.isEmpty()
            || randomInt(logger, "Ask help", random, CHANCE) != 0) return;
        final Player enemy = getRandomMember(logger, "Enemy", enemies, random);
        // An ally comes first, however things are
        final Player ally = natives.getEuropeanAlly(),
            friend = natives.getNativeFriend();
        if (ally == null && friend != null
            && friend.hasContacted(enemy)
            && friend.getStance(enemy) != Stance.ALLIANCE) {
            natives.setHelpTurn(turn);
            NativeRivalry.csAskFriend(natives, (ServerPlayer)friend, enemy,
                                      random, cs);
            return;
        }
        List<Player> helpers = new ArrayList<>();
        for (Player p : natives.getGame().getLiveEuropeanPlayerList()) {
            if (p == enemy || p.isREF() || !natives.hasContacted(p)
                || natives.atWarWith(p) || !p.hasContacted(enemy)
                || p.getStance(enemy) == Stance.ALLIANCE
                || Player.areSiblingStates(p, enemy)) continue;
            Tension t = natives.getTension(p);
            if (p == ally) {
                helpers.clear();
                helpers.add(p);
                break;
            }
            if (t != null && t.getLevel().ordinal()
                > Tension.Level.CONTENT.ordinal()) continue;
            helpers.add(p);
        }
        if (helpers.isEmpty()) return;
        final Player helper = getRandomMember(logger, "Helper", helpers, random);
        final Request request = getRequest(natives, helper, enemy);
        if (getValue(helper, request.offer) < LEAST) return;
        natives.setHelpTurn(turn);
        pending(natives).put(helper.getId() + "|" + natives.getId(), request);
        cs.add(See.only(helper),
               new NativeHelpMessage(natives, enemy, request.offer, null));
        logger.info(natives.getName() + " ask " + helper.getName()
            + " for help against " + enemy.getName() + " for " + request.offer);
    }

    /**
     * What is an offer worth to a player?  Goods count at their price in
     * Europe.
     *
     * @param player The {@code Player}.
     * @param offer What is offered.
     * @return The value in gold.
     */
    public static int getValue(Player player, Side offer) {
        final Market market = player.getMarket();
        return offer.getGold() + ((market == null) ? 0
            : sum(offer.getGoods(),
                  ag -> market.getSalePrice(ag.getType(), ag.getAmount())));
    }

    /**
     * How likely is it that a computer player helps?  It weighs what it
     * is offered against what it would ask for that war itself.
     *
     * @param helper The asked {@code Player}.
     * @param natives The asking native {@code Player}.
     * @param enemy The attacker.
     * @param amount What the offer is worth, by {@link #getValue}.
     * @return The chance, in %.
     */
    public static int getChance(Player helper, Player natives, Player enemy,
                                int amount) {
        final int price = InciteTradeItem.inciteCost(helper, natives, enemy);
        return (price < 0) ? 0
            : (price == 0) ? MOST_CHANCE
            : Math.min(MOST_CHANCE, FAIR_CHANCE * amount / price);
    }

    /**
     * Is there an open request for help to a player?
     *
     * @param helper The asked {@code Player}.
     * @param natives The asking native {@code Player}.
     * @return True if a request is open.
     */
    public static boolean isPending(Player helper, Player natives) {
        return pending(natives).containsKey(helper.getId() + "|" + natives.getId());
    }

    /** Pay what was offered, as far as it is still there. */
    private static Side csPay(ServerPlayer helper, ServerPlayer natives,
                              Request request, ChangeSet cs) {
        final Side paid = new Side();
        paid.setGold(Math.min(request.offer.getGold(), natives.getGold()));
        natives.modifyGold(-paid.getGold());
        helper.modifyGold(paid.getGold());
        cs.addPartial(See.only(helper), helper,
            "gold", String.valueOf(helper.getGold()));
        if (request.from == null || request.from.isDisposed()
            || !natives.owns(request.from) || request.to.isDisposed()
            || !helper.owns(request.to)) return paid;
        for (AbstractGoods ag : request.offer.getGoods()) {
            final int n = Math.min(ag.getAmount(),
                                   request.from.getGoodsCount(ag.getType()));
            if (n <= 0) continue;
            GoodsLocation.moveGoods(request.from, ag.getType(), n, request.to);
            paid.set(ag.getType(), n);
        }
        if (!paid.getGoods().isEmpty()) {
            cs.add(See.only(helper), request.to.getGoodsContainer());
        }
        return paid;
    }

    /**
     * The answer of the asked player.
     *
     * @param server The {@code FreeColServer}.
     * @param helper The answering {@code ServerPlayer}.
     * @param natives The native {@code ServerPlayer} that asked.
     * @param enemy The attacker.
     * @param accept True if the player accepts.
     * @return A {@code ChangeSet} encapsulating the answer.
     */
    public static ChangeSet answer(FreeColServer server, ServerPlayer helper,
                                   ServerPlayer natives, ServerPlayer enemy,
                                   boolean accept) {
        final Request request = pending(natives)
            .remove(helper.getId() + "|" + natives.getId());
        if (request == null || enemy != request.enemy) {
            return helper.clientError("No such request for help");
        }
        ChangeSet cs = new ChangeSet();
        if (accept) {
            if (!helper.atWarWith(enemy)) {
                server.getInGameController().changeStance(helper,
                    Stance.WAR, enemy, true);
            }
            final Side paid = csPay(helper, natives, request, cs);
            natives.csModifyTension(helper, -Tension.TENSION_ADD_MAJOR,
                NativeDeed.HELP, cs);
            final boolean goods = !paid.getGoods().isEmpty();
            cs.addMessage(helper,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 (goods) ? "nativeHelp.accepted.goods"
                                     : "nativeHelp.accepted", natives)
                    .addName("%settlement%", (goods) ? request.to.getName() : "")
                    .addStringTemplate("%nation%", natives.getNationLabel())
                    .addStringTemplate("%enemy%", enemy.getNationLabel())
                    .addStringTemplate("%offer%", paid.getLabel()));
        } else {
            natives.csModifyTension(helper,
                (natives.getEuropeanAlly() == helper) ? REFUSED_BY_ALLY : REFUSED,
                NativeDeed.REFUSED_HELP, cs);
            cs.addMessage(helper,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "nativeHelp.refused", natives)
                    .addStringTemplate("%nation%", natives.getNationLabel()));
        }
        logger.info(helper.getName() + (accept ? " helps " : " refuses ")
            + natives.getName() + " against " + enemy.getName());
        return cs;
    }
}
