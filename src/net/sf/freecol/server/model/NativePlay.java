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

package net.sf.freecol.server.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.logging.Logger;

import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.NativeOrderMessage.Demand;
import net.sf.freecol.common.networking.NativeOrderMessage.Order;
import net.sf.freecol.common.networking.NativeOrderMessage.Treaty;
import net.sf.freecol.common.networking.TradeTalkMessage;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.server.ai.mission.IndianDemandMission;
import net.sf.freecol.server.ai.mission.IndianTradeMission;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * A native nation in the hands of a person (2026-12-31, see
 * .codex/NATIVE_PLAYER.md).  Who is at home works, as with the other
 * nations; the player says what goes first, and who goes out to do what.
 */
public final class NativePlay {

    private static final Logger logger = Logger.getLogger(NativePlay.class.getName());

    /** What people and settlements count for in the score; land is 1. */
    private static final int SCORE_PERSON = 4, SCORE_SETTLEMENT = 10;

    /** How many people can found a new settlement, at least. */
    public static final int SETTLERS = 2;

    /** The most goods another nation pays as tribute. */
    private static final int TRIBUTE_MOST = 50;

    /** What a European country forgets in a turn, for a gift, and for trade. */
    private static final int FORGET = 5, GIFT_MOST = 150, TRADE_MOST = 30;

    /** The chance that they give in to a demand, less after each of them. */
    private static final int[] SOFT = { 90, 60, 35, 15, 5 },
        HARD = { 50, 30, 15, 5, 0 };


    private NativePlay() {}


    /**
     * Is this a native nation that somebody plays?
     *
     * @param player The {@code Player}.
     * @return True if so.
     */
    public static boolean isPlayed(Player player) {
        return player != null && player.isIndian() && !player.isAI();
    }

    /**
     * How is a nation doing?  Its people, settlements and land.
     *
     * @param player The native {@code Player}.
     * @return The score.
     */
    public static int getScore(Player player) {
        return SCORE_PERSON * player.getUnitCount()
            + SCORE_SETTLEMENT * player.getSettlementCount()
            + sum(player.getIndianSettlementList(), is -> is.getOwnedTiles().size());
    }

    /**
     * Propose something to another nation, or go to war with it.  With a
     * European country the rest goes by the usual negotiation.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param value What, a {@code Treaty}, and with whom.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return What is wrong with it, or null if it is done.
     */
    public static String csTreaty(ServerPlayer owner, String value,
                                  Random random, ChangeSet cs) {
        final String[] words = (value == null) ? new String[0] : value.split(" ");
        final Game game = owner.getGame();
        final Treaty treaty;
        try {
            treaty = Treaty.valueOf(words[0]);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return "Not a treaty: " + value;
        }
        final ServerPlayer other = (words.length < 2) ? null
            : game.getFreeColGameObject(words[1], ServerPlayer.class);
        if (other == null || other == owner || other.isDead()
            || !owner.hasContacted(other)) return "Not somebody they know: " + value;
        if (treaty == Treaty.WAR) {
            if (owner.atWarWith(other)) return "Already at war: " + value;
            owner.csChangeStance(Stance.WAR, other, true, cs);//+til
            return null;
        }
        if (!other.isIndian()) return "Not a native nation: " + value;
        final boolean agreed;
        if (treaty == Treaty.HELP) {
            final Player enemy = (words.length < 3) ? null
                : game.getFreeColGameObject(words[2], Player.class);
            if (enemy == null || !owner.atWarWith(enemy)
                || owner.getStance(other) != Stance.ALLIANCE
                || !other.hasContacted(enemy) || other.atWarWith(enemy)) {
                return "No help possible: " + value;
            }
            if (!canAskHelp(owner)) {
                cs.addMessage(owner,
                    new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                     "nativeQuestion.answer.help.soon",
                                     other, other.getNation()));
                return null;
            }
            owner.setHelpTurn(game.getTurn().getNumber());
            agreed = NativeRivalry.csAskFriend(owner, other, enemy, random, cs);
        } else {
            final Stance stance = owner.getStance(other);
            final boolean fighting = NativeDiplomacy.isFighting(owner, other);
            if ((treaty == Treaty.PEACE) != fighting
                || (treaty == Treaty.FRIENDSHIP && stance != Stance.PEACE)
                || (treaty == Treaty.BORDER && owner.hasBorderAgreement(other))) {
                return "No such treaty now: " + value;
            }
            agreed = NativeRivalry.propose(owner, other,
                NativeRivalry.Pact.valueOf(treaty.toString()));
        }
        if (isPlayed(other)) return null; // We hear later
        cs.addMessage(owner,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "nativeQuestion.answer." + ((treaty == Treaty.HELP)
                                 ? "help" : "treaty") + ((agreed) ? "" : ".no"),
                             other, other.getNation())
                .addStringTemplate("%nation%", other.getNationLabel()));
        return null;
    }

    /**
     * Can a nation ask its friends for help in a war again?
     *
     * @param owner The native {@code Player}.
     * @return True if so.
     */
    public static boolean canAskHelp(Player owner) {
        final int last = owner.getHelpTurn();
        return last < 0
            || owner.getGame().getTurn().getNumber() - last >= NativeHelp.COOLDOWN;
    }

    /**
     * Carry out an order to a settlement.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param order The {@code Order}.
     * @param is The {@code IndianSettlement}.
     * @param unit The {@code Unit} it is for, or null.
     * @param tile The {@code Tile} it is about, or null.
     * @param value More about it, or null.
     * @param cs A {@code ChangeSet} to update.
     * @return What is wrong with the order, or null if it is carried out.
     */
    public static String csOrder(ServerPlayer owner, Order order,
                                 IndianSettlement is, Unit unit, Tile tile,
                                 String value, ChangeSet cs) {
        final boolean inside = unit != null && unit.getLocation() == is,
            atGate = unit != null && unit.getLocation() == is.getTile();
        switch (order) {
        case FOCUS:
            try {
                is.setWorkFocus(NativeWork.Focus.valueOf(value));
            } catch (IllegalArgumentException | NullPointerException e) {
                return "Not a focus: " + value;
            }
            break;
        case WORK:
            if (!inside) return "Not at home in " + is.getId();
            if (tile != null && !NativeWork.canWork(is, tile)) {
                return "Can not work " + tile + " from " + is.getId();
            }
            is.setFixedWork(unit, tile);
            break;
        case GO_OUT:
            if (!inside) return "Not at home in " + is.getId();
            if (is.getUnitCount() <= 1) return "Nobody else is at home";
            final Role role = (value == null) ? null
                : is.getSpecification().getRole(value);
            if (role != null && role != unit.getRole()
                && !is.equipForRole(unit, role, role.getMaximumCount())) {
                return "Can not go out as " + value;
            }
            is.getTile().cacheUnseen();//+til
            unit.setLocation(is.getTile());//-vis: safe in settlement,-til
            unit.setState(Unit.UnitState.ACTIVE);
            is.resetWork();
            break;
        case GO_IN:
            if (!atGate) return "Not at " + is.getId();
            goIn(unit, is);
            break;
        case LOAD:
            if (!atGate) return "Not at " + is.getId();
            final String[] what = String.valueOf(value).split(" ");
            final GoodsType type = is.getSpecification().getGoodsType(what[0]);
            int amount = 0;
            try {
                if (what.length == 2) amount = Integer.parseInt(what[1]);
            } catch (NumberFormatException e) {} // None
            if (amount <= 0 || amount > is.getGoodsCount(type)
                || amount > unit.getLoadableAmount(type)) {
                return "Can not take " + value;
            }
            is.removeGoods(type, amount);
            unit.addGoods(type, amount);
            break;
        case UNLOAD:
            if (!atGate) return "Not at " + is.getId();
            unload(unit, is);
            break;
        case SEND:
        case MOVE:
            if (tile == null || !is.getTile().isConnectedTo(tile)
                || !IndianSettlement.canFoundAt(owner, tile,
                    (order == Order.MOVE) ? is : null)) {
                return "Can not live at " + tile;
            }
            if (order == Order.MOVE) {
                NativeLife.csMoveSettlement(owner, is, tile, cs);
                break;
            }
            final String[] group = String.valueOf(value).split(" ", 2);
            int number = 0;
            try {
                number = Integer.parseInt(group[0]);
            } catch (NumberFormatException e) {} // None
            if (number < SETTLERS || number >= is.getUnitCount()) {
                return "Can not send so many: " + value;
            }
            if (group.length < 2 || group[1].isEmpty()
                || !owner.getGame().isSettlementNameAvailable(group[1], null)) {
                return "Not a name for a settlement: " + value;
            }
            NativeLife.csSendSettlers(owner, is, tile, group[1], number, cs);
            break;
        case EXPEL:
            if (is.getMissionary() == null) return "No missionary in " + is.getId();
            ((ServerIndianSettlement)is).csKillMissionary(Boolean.FALSE, cs);
            break;
        default:
            return "Not an order here: " + order;
        }
        logger.fine(owner.getName() + " " + order.toString().toLowerCase(Locale.US)
            + " " + is.getName() + " " + unit + " " + tile + " " + value);
        cs.add(See.perhaps().always(owner), is.getTile());
        return null;
    }

    /**
     * Somebody founds a settlement on the spot.  The others who are there
     * live there too.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param unit The {@code Unit} that founds it.
     * @param name The name of the settlement.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csFound(ServerPlayer owner, Unit unit, String name,
                               Random random, ChangeSet cs) {
        final Tile tile = unit.getTile();
        final List<Unit> people = new ArrayList<>();
        for (Unit u : tile.getUnitList()) {
            if (owner.owns(u) && !u.isMigrant()) people.add(u);
        }
        final IndianSettlement is = NativeLife.csFound(owner, tile, name,
            IndianSettlement.SMALL, owner.getIndianSettlementList().isEmpty(),
            random, cs);
        for (Unit u : people) {
            goIn(u, is);
            u.setMovesLeft(0);
        }
        owner.invalidateCanSeeTiles();//+vis(owner)
    }

    /** What somebody carries goes into the store. */
    private static void unload(Unit unit, IndianSettlement is) {
        for (Goods g : new ArrayList<>(unit.getCompactGoodsList())) {
            unit.removeGoods(g.getType(), g.getAmount());
            is.addGoods(g.getType(), g.getAmount());
        }
    }

    /**
     * Somebody goes into a settlement, lives there from now on, and works.
     *
     * @param unit The {@code Unit}, on the tile of the settlement.
     * @param is The {@code IndianSettlement}.
     */
    static void goIn(Unit unit, IndianSettlement is) {
        unload(unit, is);
        final Role none = is.getSpecification().getDefaultRole();
        if (unit.getRole() != none) is.equipForRole(unit, none, 0);
        unit.setName(null);
        unit.setDestination(null);
        unit.setState(Unit.UnitState.ACTIVE);
        if (unit.getHomeIndianSettlement() != is) {
            unit.changeHomeIndianSettlement(is);
        }
        unit.setLocation(is);//-vis,til: safe in settlement
        is.resetWork();
    }

    /**
     * Those who are at a settlement when a turn begins go in, but not who
     * is on the way elsewhere, or stands guard.
     *
     * @param is The {@code IndianSettlement}.
     * @return True if anybody went in.
     */
    static boolean goHome(IndianSettlement is) {
        boolean ret = false;
        for (Unit u : is.getTile().getUnitList()) {
            if (!is.getOwner().owns(u) || u.getDestination() != null
                || u.getState() == Unit.UnitState.FORTIFYING
                || u.getState() == Unit.UnitState.FORTIFIED
                || u.getState() == Unit.UnitState.SENTRY) continue;
            goIn(u, is);
            ret = true;
        }
        return ret;
    }

    /** Does this kind of goods answer to that demand? */
    private static boolean fits(GoodsType type, Demand demand) {
        return type.isStorable() && ((type.isFoodType()) ? demand == Demand.FOOD
            : (type.getMilitary()) ? demand == Demand.ARMS
            : demand == Demand.GOODS);
    }

    /**
     * What does a settlement have of what somebody demands?
     *
     * @param settlement The {@code Settlement} of the others.
     * @param demand The {@code Demand}.
     * @return The most valuable goods of that kind, with all there is of
     *     them, or null if there are none.
     */
    static AbstractGoods findGoods(Settlement settlement, Demand demand) {
        final Market market = settlement.getOwner().getMarket();
        AbstractGoods ret = null;
        int most = 0;
        for (Goods g : settlement.getCompactGoodsList()) {
            final GoodsType type = g.getType();
            final int n = Math.min(g.getAmount(), GoodsContainer.CARGO_SIZE),
                worth = (market == null) ? type.getInitialSellPrice() * n
                    : market.getSalePrice(type, n);
            if (fits(type, demand) && n > 0 && worth >= most) {
                most = worth;
                ret = new AbstractGoods(type, g.getAmount());
            }
        }
        return ret;
    }

    /** The same in gold, none if they have none. */
    public static int getGoldDemand(Colony colony) {
        final int gold = Math.max(0, colony.getOwner().getGold());
        return (gold < 20) ? gold : gold / 20;
    }

    /**
     * What do our people ask of a colony?  As much as the people of a
     * computer nation would.
     *
     * @param colony The {@code Colony}.
     * @param demand The {@code Demand}, not for gold.
     * @return The goods, or null if they have nothing of the kind.
     */
    public static AbstractGoods getDemand(Colony colony, Demand demand) {
        final AbstractGoods goods = findGoods(colony, demand);
        return (goods == null) ? null : new AbstractGoods(goods.getType(),
            Math.min(goods.getAmount(), IndianDemandMission.capAmount(
                    goods.getAmount(), colony.getSpecification()
                        .getInteger(GameOptions.NATIVE_DEMANDS) + 1)));
    }

    /**
     * What does another native settlement pay when we demand goods?
     *
     * @param is The {@code IndianSettlement} of the others.
     * @param player The {@code Player} that demands.
     * @param demand The {@code Demand}, not for gold.
     * @return What they give, or null if they do not.
     */
    public static AbstractGoods getTribute(IndianSettlement is, Player player,
                                           Demand demand) {
        final Tension.Level level = is.getOwner().getTension(player).getLevel();
        final AbstractGoods goods
            = (level.compareTo(Tension.Level.DISPLEASED) > 0) ? null
            : findGoods(is, demand);
        final int n = (goods == null) ? 0
            : Math.min(TRIBUTE_MOST, goods.getAmount() / 3)
                / ((level == Tension.Level.DISPLEASED) ? 2 : 1);
        return (n <= 0) ? null : new AbstractGoods(goods.getType(), n);
    }

    /**
     * What a European country of the computer thinks of us.
     *
     * @param european The European {@code ServerPlayer}.
     * @param natives The native {@code Player}.
     * @param amount How much worse it gets, or better if negative.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csOpinion(ServerPlayer european, Player natives, int amount,
                          ChangeSet cs) {
        if (european.isAI() && isPlayed(natives) && amount != 0) {
            european.csModifyTension(natives, amount, cs);
        }
    }

    private static int getSaleValue(Player european, Side side) {
        final Market market = european.getMarket();
        return (market == null) ? 0 : sum(side.getGoods(), ag ->
            market.getSalePrice(ag.getType(), ag.getAmount()));
    }

    /** A European country gets a present. */
    static void csGift(ServerPlayer european, Player natives, Side gift,
                       ChangeSet cs) {
        csOpinion(european, natives, -Math.min(GIFT_MOST,
                getSaleValue(european, gift) / 2), cs);
    }

    /** A European country trades with natives. */
    static void csTraded(ServerPlayer european, Player natives, Side gets,
                         ChangeSet cs) {
        csOpinion(european, natives, -Math.min(TRADE_MOST,
                getSaleValue(european, gets) / 10), cs);
    }

    /**
     * How likely does a country of the computer give in to a demand of
     * a nation that somebody plays?  Less and less, for it does not forget
     * the last one at once.
     *
     * @param european The European {@code Player}.
     * @param natives The native {@code Player}.
     * @param soft Whether it is one that likes to be left in peace.
     * @return The chance in percent.
     */
    public static int getGiveInChance(Player european, Player natives,
                                      boolean soft) {
        return ((soft) ? SOFT : HARD)[Math.min(4, european.getTension(natives)
                .getValue() / Tension.TENSION_ADD_MINOR)];
    }

    /**
     * One of ours came back from an attack with something.
     *
     * @param attacker The {@code Unit} that attacked.
     * @param colony The {@code Colony} attacked.
     * @param type The type of goods taken, or null.
     * @param amount How much, of gold if there is no type; none if they
     *     only did damage.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csLoot(Unit attacker, Colony colony, GoodsType type, int amount,
                       ChangeSet cs) {
        final Player owner = attacker.getOwner();
        if (!isPlayed(owner)) return;
        final ModelMessage m
            = new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                "nativePlay.loot." + ((type != null) ? "goods"
                    : (amount > 0) ? "gold" : "damage"), attacker, colony)
                .addName("%colony%", colony.getName())
                .addAmount("%amount%", amount);
        if (type != null) {
            m.addStringTemplate("%goods%", new AbstractGoods(type, amount).getLabel());
        }
        cs.addMessage(owner, m);
        if (type == null && amount > 0) {
            cs.addPartial(See.only(owner), owner,
                          "gold", String.valueOf(owner.getGold()));
        }
    }

    /** The answer to a demand of ours. */
    static void csDemandAnswer(ServerPlayer owner, Settlement settlement,
                               GoodsType type, int amount, String answer,
                               ChangeSet cs) {
        if (!isPlayed(owner)) return;
        cs.addMessage(owner,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "nativePlay.demand." + answer
                                 + ((type == null) ? ".gold" : ""), settlement)
                .addName("%settlement%", settlement.getName())
                .addAmount("%amount%", amount)
                .addStringTemplate("%goods%", (type == null)
                    ? StringTemplate.name("")
                    : new AbstractGoods(type, amount).getLabel()));
        if (settlement.getOwner().isEuropean()) {
            csOpinion((ServerPlayer)settlement.getOwner(), owner,
                      Tension.TENSION_ADD_MINOR, cs);
        }
    }

    /**
     * The people of a settlement trade with a visitor by themselves, as
     * those of other nations do.
     *
     * @param session The talk so far.
     * @param random A pseudo-random number source.
     * @param timeout The time to wait for an answer, in seconds.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csTradeByVillage(TradeTalkSession session, Random random,
                                        long timeout, ChangeSet cs) {
        final TradeTalk talk = session.getTalk();
        final Unit unit = talk.getUnit();
        final Settlement is = talk.getSettlement();
        final Player owner = talk.getTalker(), other = talk.getAnswerer();
        if (other.isIndian()) {
            boolean spare = true;
            for (AbstractGoods ag : talk.getOurs().getGoods()) {
                spare &= IndianTradeMission.getSpare(is, ag.getType())
                    >= ag.getAmount();
            }
            if (spare) session.offer(talk.getOurs(), talk.getTheirs(), cs);
        }
        session.leave(owner);
        session.complete(cs);
        if (other.isIndian()) return;

        // Now it is the trader who talks
        final TradeTalkSession next = new TradeTalkSession(unit, is, other,
                                                           random, timeout);
        next.register();
        final TradeTalk answer = next.welcome();
        cs.add(See.only(other), new TradeTalkMessage(answer));
        if (answer.getAnswer().isEnd()) next.complete(cs);
    }

    /**
     * A turn of a nation that somebody plays begins.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param cs A {@code ChangeSet} to update.
     */
    static void csTurn(ServerPlayer owner, Random random, ChangeSet cs) {
        for (Player p : owner.getGame().getLiveEuropeanPlayerList()) {
            if (!p.hasContacted(owner) || p.atWarWith(owner)) continue;
            final int value = p.getTension(owner).getValue();
            csOpinion((ServerPlayer)p, owner, -Math.min(value, FORGET), cs);
        }
        NativeHotheads.csTurn(owner, random, cs);
    }

    /**
     * Tell who plays a nation something about one of its settlements.
     *
     * @param is The {@code IndianSettlement}.
     * @param key The key of the message, with "%settlement%".
     * @param cs A {@code ChangeSet} to update.
     */
    static void tell(IndianSettlement is, String key, ChangeSet cs) {
        if (!isPlayed(is.getOwner())) return;
        cs.addMessage(is.getOwner(),
            new ModelMessage(ModelMessage.MessageType.UNIT_ADDED, key, is)
                .addName("%settlement%", is.getName()));
    }
}
