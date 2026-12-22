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

import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.NativeHelpMessage;
import net.sf.freecol.server.FreeColServer;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Natives under attack ask a friendly player for help, for gold
 * (2026-12-13).  Accepting pays the gold and means war with the
 * attacker (if not already); refusing disappoints them.  It happens now
 * and then, not every turn: a nation asks at most once in
 * {@link #COOLDOWN} turns, and only by chance.
 */
public final class NativeHelp {

    private static final Logger logger = Logger.getLogger(NativeHelp.class.getName());

    /** Turns between two requests of one nation. */
    public static final int COOLDOWN = 20;

    /** One request in this many eligible turns, on average. */
    public static final int CHANCE = 6;

    /**
     * Open requests per game: helper id + natives id -> enemy id, amount.
     * Kept per game: player ids repeat from one game to the next.
     */
    private static final Map<net.sf.freecol.common.model.Game, Map<String, Object[]>> pendingByGame
        = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Last request turn per native nation, per game. */
    private static final Map<net.sf.freecol.common.model.Game, Map<String, Integer>> lastAskedByGame
        = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Map<String, Object[]> pending(Player p) {
        return pendingByGame.computeIfAbsent(p.getGame(),
            g -> java.util.Collections.synchronizedMap(new HashMap<>()));
    }

    private static Map<String, Integer> lastAsked(Player p) {
        return lastAskedByGame.computeIfAbsent(p.getGame(),
            g -> java.util.Collections.synchronizedMap(new HashMap<>()));
    }

    private NativeHelp() {}


    /**
     * A native nation at war with a European may ask a friendly human
     * player for help.
     *
     * @param natives The native {@code ServerPlayer}.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csMaybeAsk(ServerPlayer natives, Random random,
                                  ChangeSet cs) {
        final int turn = natives.getGame().getTurn().getNumber();
        Integer last = lastAsked(natives).get(natives.getId());
        if (last != null && turn - last < COOLDOWN) return;
        List<Player> enemies = new ArrayList<>();
        for (Player p : natives.getGame().getLiveEuropeanPlayerList()) {
            if (natives.atWarWith(p)) enemies.add(p);
        }
        if (enemies.isEmpty()
            || randomInt(logger, "Ask help", random, CHANCE) != 0) return;
        final Player enemy = getRandomMember(logger, "Enemy", enemies, random);
        List<Player> helpers = new ArrayList<>();
        for (Player p : natives.getGame().getLiveEuropeanPlayerList()) {
            if (p == enemy || p.isAI() || p.isREF() || !natives.hasContacted(p)
                || natives.atWarWith(p)
                || p.getStance(enemy) == Stance.ALLIANCE
                || Player.areSiblingStates(p, enemy)) continue;
            Tension t = natives.getTension(p);
            if (t != null && t.getLevel().ordinal()
                > Tension.Level.CONTENT.ordinal()) continue;
            helpers.add(p);
        }
        if (helpers.isEmpty()) return;
        final Player helper = getRandomMember(logger, "Helper", helpers, random);
        int amount = Math.min(natives.getGold() / 2,
            150 + 50 * natives.getSettlementCount());
        amount = (amount / 10) * 10;
        if (amount < 50) return;
        lastAsked(natives).put(natives.getId(), turn);
        pending(natives).put(helper.getId() + "|" + natives.getId(),
                    new Object[] { enemy.getId(), amount });
        cs.add(See.only(helper),
               new NativeHelpMessage(natives, enemy, amount, null));
        logger.info(natives.getName() + " ask " + helper.getName()
            + " for help against " + enemy.getName() + " for " + amount);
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
        Object[] p = pending(natives).remove(helper.getId() + "|" + natives.getId());
        if (p == null || !enemy.getId().equals(p[0])) {
            return helper.clientError("No such request for help");
        }
        final int amount = (Integer)p[1];
        ChangeSet cs = new ChangeSet();
        if (accept) {
            if (!helper.atWarWith(enemy)) {
                server.getInGameController().changeStance(helper,
                    Stance.WAR, enemy, true);
            }
            int paid = Math.min(amount, natives.getGold());
            natives.modifyGold(-paid);
            helper.modifyGold(paid);
            cs.addPartial(See.only(helper), helper,
                "gold", String.valueOf(helper.getGold()));
            natives.csModifyTension(helper, -Tension.TENSION_ADD_MAJOR, cs);
            cs.addMessage(helper,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "nativeHelp.accepted", natives)
                    .addStringTemplate("%nation%", natives.getNationLabel())
                    .addStringTemplate("%enemy%", enemy.getNationLabel())
                    .addAmount("%amount%", paid));
        } else {
            natives.csModifyTension(helper, Tension.TENSION_ADD_NORMAL, cs);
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
