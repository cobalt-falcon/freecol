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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.logging.Logger;

import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.NativeQuestionMessage;


/**
 * Something that others ask of a native nation that somebody plays
 * (2026-12-31, see .codex/NATIVE_PLAYER.md).  Who asks has to wait for the
 * answer: nothing happens before that.
 */
public final class NativeQuestion extends TimedSession {

    private static final Logger logger = Logger.getLogger(NativeQuestion.class.getName());

    /** What it is about. */
    public static enum Kind { LAND, MISSION, WARRIOR, TRIBUTE, WAR, TREATY, HELP }

    /** What comes of an answer. */
    @FunctionalInterface
    public interface Outcome {
        void csAct(boolean yes, ChangeSet cs);
    }

    /** How long to wait in seconds: until the next turn is over. */
    private static final long TIMEOUT = 24 * 60 * 60;

    /** Who was refused does not ask the same again for this many turns. */
    public static final int REFUSED = 10;

    /** For each game: when somebody asked something, and was refused. */
    private static final Map<Game, Map<String, Integer>> turns
        = Collections.synchronizedMap(new WeakHashMap<>());

    private final ServerPlayer natives, asker;
    private final Outcome outcome;

    /** Is the turn in which this was asked over? */
    private boolean turnEnded = false;


    private NativeQuestion(String key, ServerPlayer natives,
                           ServerPlayer asker, Outcome outcome) {
        super(key, TIMEOUT);

        this.natives = natives;
        this.asker = asker;
        this.outcome = outcome;
    }

    private static String key(Player asker, Kind kind, FreeColGameObject about) {
        return makeSessionKey(NativeQuestion.class,
            asker.getId() + "-" + kind, about.getId());
    }

    private static Map<String, Integer> turns(Player player) {
        return turns.computeIfAbsent(player.getGame(),
            g -> Collections.synchronizedMap(new HashMap<>()));
    }

    private static int now(Player player) {
        return player.getGame().getTurn().getNumber();
    }

    /**
     * Has somebody asked this, and is there no answer yet?
     *
     * @param asker The {@code Player} that asks.
     * @param kind What it is about.
     * @param about The object it is about.
     * @return True if so.
     */
    private static boolean isOpen(Player asker, Kind kind, FreeColGameObject about) {
        final NativeQuestion q = lookup(NativeQuestion.class, key(asker, kind, about));
        return q != null && !q.isComplete();
    }

    /**
     * Has somebody to wait before it knows the answer?  Nobody comes with
     * two questions in a turn.
     *
     * @param asker The {@code Player} that asks.
     * @param natives The native {@code Player} that is asked.
     * @param kind What it is about.
     * @param about The object it is about.
     * @return True if so.
     */
    public static boolean mustWait(Player asker, Player natives, Kind kind,
                                   FreeColGameObject about) {
        if (!NativePlay.isPlayed(natives) || isRefused(asker, kind, about)) return false;
        final Integer asked = turns(asker).get(asker.getId() + "-" + natives.getId());
        return isOpen(asker, kind, about)
            || (asker.isAI() && asked != null && asked == now(asker));
    }

    /**
     * Was somebody refused this, not long ago?
     *
     * @param asker The {@code Player} that asks.
     * @param kind What it is about.
     * @param about The object it is about.
     * @return True if so.
     */
    public static boolean isRefused(Player asker, Kind kind, FreeColGameObject about) {
        final Integer refused = turns(asker).get(key(asker, kind, about));
        return refused != null && now(asker) - refused < REFUSED;
    }

    /**
     * Ask something.
     *
     * @param natives The native {@code ServerPlayer}, played by somebody.
     * @param asker The {@code ServerPlayer} that asks.
     * @param kind What it is about.
     * @param about The object it is about.
     * @param tile The {@code Tile} to show, or null.
     * @param text The question.
     * @param outcome What comes of the answer.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the question is asked now.
     */
    public static boolean csAsk(ServerPlayer natives, ServerPlayer asker,
                                Kind kind, FreeColGameObject about, Tile tile,
                                StringTemplate text,
                                Outcome outcome, ChangeSet cs) {
        if (mustWait(asker, natives, kind, about)
            || (asker.isAI() && isRefused(asker, kind, about))) return false;
        final String key = key(asker, kind, about);
        final NativeQuestion question
            = new NativeQuestion(key, natives, asker, outcome);
        question.register();
        turns(asker).put(asker.getId() + "-" + natives.getId(), now(asker));
        cs.add(See.only(natives), new NativeQuestionMessage(key, kind, tile, text));
        logger.info(asker.getName() + " asks " + natives.getName() + " for "
            + kind + ": " + about);
        return true;
    }

    /**
     * Somebody answers.
     *
     * @param natives The native {@code ServerPlayer} that answers.
     * @param key What identifies the question.
     * @param yes The answer.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the question was still open.
     */
    public static boolean csAnswer(ServerPlayer natives, String key,
                                   boolean yes, ChangeSet cs) {
        final NativeQuestion q = lookup(NativeQuestion.class, key);
        if (q == null || q.natives != natives) return false;
        return q.csComplete(yes, cs);
    }

    /**
     * The same, by what it is about.
     *
     * Public for the test suite.
     *
     * @param natives The native {@code ServerPlayer} that answers.
     * @param asker The {@code Player} that asked.
     * @param kind What it is about.
     * @param about The object it is about.
     * @param yes The answer.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the question was still open.
     */
    public static boolean csAnswer(ServerPlayer natives, Player asker,
                                   Kind kind, FreeColGameObject about,
                                   boolean yes, ChangeSet cs) {
        return csAnswer(natives, key(asker, kind, about), yes, cs);
    }

    private boolean csComplete(boolean yes, ChangeSet cs) {
        if (super.complete(cs)) return false;
        logger.info(this.natives.getName() + " says " + ((yes) ? "yes" : "no")
            + " to " + this.asker.getName() + ": " + getKey());
        if (!yes) turns(this.asker).put(getKey(), now(this.asker));
        this.outcome.csAct(yes, cs);
        return true;
    }


    // Implement TimedSession

    /**
     * {@inheritDoc}
     *
     * The nation has its own turn to think about it.
     */
    @Override
    protected boolean outlivesTurn() {
        final boolean ret = !this.turnEnded;
        this.turnEnded = true;
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean complete(boolean result) {
        final ChangeSet cs = new ChangeSet();
        final boolean ret = !csComplete(result, cs);
        if (!ret) ((ServerGame)this.natives.getGame()).sendToAll(cs);
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean complete(ChangeSet cs) {
        return !csComplete(false, cs);
    }
}
