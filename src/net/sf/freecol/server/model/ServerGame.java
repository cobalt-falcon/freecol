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

import static net.sf.freecol.common.util.CollectionUtils.all;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.flatten;
import static net.sf.freecol.common.util.CollectionUtils.forEach;
import static net.sf.freecol.common.util.CollectionUtils.matchKey;
import static net.sf.freecol.common.util.CollectionUtils.matchKeyEquals;
import static net.sf.freecol.common.util.CollectionUtils.maximize;
import static net.sf.freecol.common.util.CollectionUtils.none;
import static net.sf.freecol.common.util.CollectionUtils.sum;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.BorderTradeItem;
import net.sf.freecol.common.model.TreatyRoute;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.MediateTradeItem;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Event;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.HighSeas;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.Limit;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.NewTurnMessage;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.common.util.Utils;


/**
 * The server representation of the game.
 */
public class ServerGame extends Game implements TurnTaker {

    private static final Logger logger = Logger.getLogger(ServerGame.class.getName());

    /** Timestamp of last move, if any.  Do not serialize. */
    private long lastTime = -1L;

    /** What happened through the years. */
    private final LedgerKeeper ledgers = new LedgerKeeper();


    /**
     * Creates a new game model.
     *
     * Public for the test suite.
     *
     * @param specification The {@code Specification} to use in this game.
     */
    public ServerGame(Specification specification) {
        super(specification);
    }

    /**
     * Creates a new game model.
     *
     * Called from the FreeColServer constructor to create a
     * completely new game.
     *
     * @param specification The {@code Specification} to use in this game.
     * @param random A pseudo-random number source.
     */
    public ServerGame(Specification specification, Random random) {
        this(specification);

        this.setNationOptions(new NationOptions(specification));
        this.randomize(random);
        this.establishUnknownEnemy();
    }

    /**
     * Initiate a new {@code ServerGame} with information from a
     * saved game.
     *
     * Called from FreeColServer.readGame when restoring a saved game.
     *
     * @param specification The {@code Specification} to use in this game.
     * @param xr The input stream containing the XML.
     * @exception XMLStreamException if an error occurred during parsing.
     */
    public ServerGame(Specification specification, FreeColXMLReader xr)
        throws XMLStreamException {
        this(specification);

        readFromXML(xr);
    }


    /**
     * Get what is written down of the years so far.
     *
     * @return The {@code LedgerKeeper}.
     */
    public LedgerKeeper getLedgers() {
        return this.ledgers;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getNextId() {
        int ret = this.nextId;
        this.nextId++;
        return ret;
    }

    /**
     * Get a list of connected players, optionally excluding supplied ones.
     *
     * Do *not* restrict this only to live players, dead players still
     * need to be communicated with (e.g. to tell them they are dead,
     * or to revive them).
     *
     * @param players The {@code Player}s to exclude.
     * @return A list of all connected players, with exclusions.
     */
    public List<Player> getConnectedPlayers(Player... players) {
        final Predicate<Player> connPred = p ->
            p.isConnected() && none(players, matchKey(p));
        synchronized (this.players) {
            return transform(this.players, connPred);
        }
    }

    /**
     * Send a change set to all live players.
     *
     * @param cs The {@code ChangeSet} to send.
     */
    public void sendToAll(ChangeSet cs) {
        sendToList(getConnectedPlayers(), cs);
    }
    
    /**
     * Send a change set to all players, optionally excluding one.
     *
     * @param player A {@code Player} to exclude.
     * @param cs The {@code ChangeSet} encapsulating the update.
     */
    public void sendToOthers(Player player, ChangeSet cs) {
        sendToList(getConnectedPlayers(player), cs);
    }

    /**
     * Send a change set to a list of players.
     *
     * @param players The list of {@code Player}s to send to.
     * @param cs The {@code ChangeSet} to send.
     */
    public void sendToList(List<Player> players, ChangeSet cs) {
        for (Player p : players) sendTo(p, cs);
    }

    /**
     * Send a change set to one player.
     *
     * @param player The {@code Player} to send to.
     * @param cs The {@code ChangeSet} to send.
     * @return True if the change was sent.
     */
    public boolean sendTo(Player player, ChangeSet cs) {
        try {
            return player.send(cs);
        } catch (Exception e) {
            // Catch all manner of exceptions here to localize failure
            // to just one player.  Nothing is *expected*, but the
            // entire output side of serialization is potentially
            // exercised here, so it is a good place to find new fails.
            logger.log(Level.WARNING, "sendTo(" + player.getId()
                + "," + cs + ") failed", e);
        }
        return false;
    }

    /** Currently unused
     * Makes a trivial server object in this game given a server object tag
     * and an identifier.
     *
     * @param type The server object tag.
     * @param id The object identifier.
     * @return A trivial server object.
     * @exception ClassNotFoundException if there is no such type.
     * @exception IllegalAccessException if the target exists but is hidden.
     * @exception InstantiationException if the instantiation fails.
     * @exception InvocationTargetException if the target in not available.
     * @exception NoSuchMethodException if the tag does not refer to a
     *      server type.
    private Object makeServerObject(String type, String id)
        throws ClassNotFoundException, IllegalAccessException,
               InstantiationException, InvocationTargetException,
               NoSuchMethodException {
        type = "net.sf.freecol.server.model." + capitalize(type);
        Class<?> c = Class.forName(type);
        return c.getConstructor(Game.class, String.class)
            .newInstance(this, id);
    }
     */

    /**
     * Establish the unknown enemy player.
     *
     * @return The new unknown enemy {@code Player}.
     */
    public final Player establishUnknownEnemy() {
        Player ret = getUnknownEnemy();
        if (ret != null) return ret;
        ServerPlayer enemy = new ServerPlayer(this, false,
            getSpecification().getUnknownEnemyNation());
        setUnknownEnemy(enemy);
        return enemy;
    }

    /**
     * Update the players.
     *
     * @param players A list of new {@code Player}s.
     */
    public void updatePlayers(List<? extends Player> players) {
        if (!players.isEmpty()) {
            sendToAll(new ChangeSet().addPlayers(players));
        }
    }

    /**
     * Change the AI state of a player.
     *
     * @param player The {@code Player} to change.
     * @param ai The new AI state.
     */
    public void changeAI(Player player, boolean ai) {
        player.setAI(ai);
        sendToAll(ChangeSet.aiChange(player, ai));
    }

    /**
     * Randomize a new game.
     *
     * @param random A pseudo-random number source.
     */
    private final void randomize(Random random) {
        if (random != null) NameCache.requireCitiesOfCibola(random);
    }

    /**
     * Checks if anybody has won this game.
     *
     * @return The {@code ServerPlayer} who has won the game or null if none.
     */
    public ServerPlayer checkForWinner() {
        final Specification spec = getSpecification();
        if (spec.getBoolean(GameOptions.VICTORY_DEFEAT_REF)) {
            // The game goes on when a computer player gains independence.
            Player winner = find(getLiveEuropeanPlayers(),
                p -> p.getPlayerType() == Player.PlayerType.INDEPENDENT
                    && !p.isIndependentAtStart() && !p.isAI());
            if (winner != null) return (ServerPlayer)winner;
        }
        if (spec.getBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS)) {
            List<Player> winners = transform(getLiveEuropeanPlayers(),
                                             p -> !p.isREF());
            // Whoever plays a native nation just goes on
            if (winners.size() == 1 && !(winners.get(0).isAI()
                    && any(getLiveNativePlayers(), NativePlay::isPlayed))) {
                return (ServerPlayer)winners.get(0);
            }
        }
        if (spec.getBoolean(GameOptions.VICTORY_DEFEAT_HUMANS)) {
            List<Player> winners = transform(getLiveEuropeanPlayers(),
                                             p -> !p.isAI());
            if (winners.size() == 1
                && none(getLiveNativePlayers(), NativePlay::isPlayed)) return (ServerPlayer)winners.get(0);
        }
        return null;
    }


    /**
     * Is the next player in a new turn?
     *
     * @return True if the next turn is due.
     */
    public boolean isNextPlayerInNewTurn() {
        Player nextPlayer = getNextPlayer();
        return players.indexOf(currentPlayer) > players.indexOf(nextPlayer)
            || currentPlayer == nextPlayer;
    }


    /**
     * Change to the next turn for this game.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    public void csNextTurn(ChangeSet cs) {
        String duration = null;
        long now = new Date().getTime();
        if (lastTime >= 0) {
            duration = ", previous turn duration = " + (now - lastTime) + "ms";
        }
        lastTime = now;

        Session.completeAll(cs);
        setTurn(getTurn().next());
        logger.finest("Turn is now " + getTurn() + "/" + duration);
        cs.add(See.all(), new NewTurnMessage(getTurn()));
    }

    /**
     * Get the European powers in the New World: per mother country its
     * colonial states that are not independent yet.  Those that are,
     * are no party to what Europe settles.
     *
     * @return The states of each power, by mother country.
     */
    private java.util.Map<Player, List<Player>> getColonialPowers() {
        final java.util.Map<Player, List<Player>> ret = new LinkedHashMap<>();
        for (Player p : transform(getLiveEuropeanPlayers(),
                                  p -> p.isColonial() || p.isRebel())) {
            final Player mother = p.getMotherCountry();
            ret.computeIfAbsent((mother == null) ? p : mother,
                                k -> new ArrayList<>()).add(p);
        }
        return ret;
    }

    /**
     * Is it time for the Spanish Succession settlement?
     *
     * It is between European powers, so the states of one mother country
     * count together, and are ceded together or not at all.
     *
     * @param event The Spanish Succession {@code Event}.
     * @param powers A list to fill with the states of the strongest and
     *     those of the weakest power, if there are such.
     * @param lb A {@code LogBuilder} to log to.
     * @return True if the Spanish Succession can proceed.
     */
    private boolean spanishSuccessionReady(Event event,
                                           List<List<Player>> powers,
                                           LogBuilder lb) {
        final Limit yearLimit
            = event.getLimit("model.limit.spanishSuccession.year");
        if (!yearLimit.evaluate(this)) return false;

        final Limit weakLimit
            = event.getLimit("model.limit.spanishSuccession.weakestPlayer");
        final Limit strongLimit
            = event.getLimit("model.limit.spanishSuccession.strongestPlayer");
        List<Player> weak = null, strong = null;
        int weakScore = Integer.MAX_VALUE, strongScore = Integer.MIN_VALUE;
        boolean ready = false;
        lb.add("Spanish succession scores[");
        final String sep = ", ";
        for (List<Player> states : getColonialPowers().values()) {
            // Has anyone met the triggering limit?
            final boolean ok = any(states, p -> strongLimit.evaluate(p));
            ready |= ok;
            for (Player p : states) lb.add(p.getName(), " ");
            lb.add("(", ok, ")");

            // Human players can trigger the event, but we only
            // transfer assets between AI players.
            if (!all(states, Player::isAI)) continue;

            final int score = sum(states, Player::getSpanishSuccessionScore);
            lb.add("=", score, sep);
            if (strongScore < score && any(states, Player::isColonial)) {
                strongScore = score;
                strong = states;
            }
            // A power with a state in or near rebellion does not cede.
            if (weakScore > score && all(states, p ->
                    p.isColonial() && weakLimit.evaluate(p))) {
                weakScore = score;
                weak = states;
            }
        }
        lb.add("]");
        if (strong != null && weak != null && strong != weak) {
            powers.add(strong); // Strong first
            powers.add(weak);
        }
        return ready;
    }

    /** Turns between the outbreak of the Spanish Succession war and its end. */
    public static final int SPANISH_SUCCESSION_WARNING = 5;

    /**
     * Checks for and if necessary performs the War of Spanish
     * Succession changes: all colonial states of the weakest European
     * power go to the largest colonial state of the strongest.
     *
     * The war breaks out some turns before, with a message to all
     * players.  Who cedes is decided by the scores when it ends.
     *
     * Visibility changes for the winner, losers are killed/irrelevant.
     *
     * @param cs A {@code ChangeSet} to update.
     * @param lb A {@code LogBuilder} to log to.
     * @param event The Spanish Succession {@code Event}.
     * @return The {@code Player}s that are eliminated, if any.
     */
    private List<Player> csSpanishSuccession(ChangeSet cs, LogBuilder lb,
                                             Event event) {
        // Do not proceed if no player meets the support limit (which only
        // the outbreak needs) or if there are not clearly identifiable
        // strong and weak AIs.
        final List<List<Player>> powers = new ArrayList<>();
        final boolean ready = spanishSuccessionReady(event, powers, lb);
        if (powers.isEmpty()) return Collections.emptyList();
        final int now = getTurn().getNumber();
        final boolean outbreak = getSpanishSuccessionTurn() < 0;
        if ((outbreak) ? !ready : now < getSpanishSuccessionTurn()) {
            return Collections.emptyList();
        }
        final Player strongAI = maximize(powers.get(0), Player::isColonial,
            Comparator.comparingInt(Player::getSpanishSuccessionScore));
        final List<Player> losers = powers.get(1);

        // Europe speaks of the powers, not of their colonial states.
        final StringTemplate loser = StringTemplate.key(
            Messages.nameKey(losers.get(0).getSovereignCultureId()));
        final StringTemplate winner = StringTemplate.key(
            Messages.nameKey(strongAI.getSovereignCultureId()));
        if (outbreak) {
            setSpanishSuccessionTurn(now + SPANISH_SUCCESSION_WARNING);
            cs.addGlobalMessage(this, null,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "model.game.spanishSuccessionWarning", strongAI)
                    .addStringTemplate("%loserNation%", loser)
                    .addStringTemplate("%nation%", winner)
                    .addAmount("%turns%", SPANISH_SUCCESSION_WARNING));
            return Collections.emptyList();
        }
        for (Player weakAI : losers) {
            csCedeAll((ServerPlayer)weakAI, (ServerPlayer)strongAI, cs, lb);
        }
        setSpanishSuccession(true);
        cs.addPartial(See.all(), this,
            "spanishSuccession", Boolean.TRUE.toString());

        cs.addGlobalMessage(this, null,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "model.game.spanishSuccession", strongAI)
                .addStringTemplate("%loserNation%", loser)
                .addStringTemplate("%nation%", winner));
        cs.addGlobalHistory(this,
            new HistoryEvent(getTurn(), HistoryEvent.HistoryEventType.SPANISH_SUCCESSION, null)
                .addStringTemplate("%loserNation%", loser)
                .addStringTemplate("%nation%", winner));
        for (Player weakAI : losers) {
            ((ServerPlayer)weakAI).csKill(cs); //+vis(weakAI)
        }
        strongAI.invalidateCanSeeTiles();//+vis(strongest)

        // Trace fail where not all units are transferred
        for (FreeColGameObject fcgo : getFreeColGameObjectList()) {
            if (fcgo instanceof Ownable
                && losers.contains(((Ownable)fcgo).getOwner())) {
                throw new RuntimeException("Lurking "
                    + ((Ownable)fcgo).getOwner().getId() + " fcgo: " + fcgo);
            }
        }
        return losers;
    }

    /**
     * Hand all that a player has in the New World to another: missions,
     * colonies, forts, other land and units.
     *
     * @param weakest The {@code ServerPlayer} that cedes.
     * @param strongest The {@code ServerPlayer} that receives.
     * @param cs A {@code ChangeSet} to update.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void csCedeAll(ServerPlayer weakest, ServerPlayer strongest,
                           ChangeSet cs, LogBuilder lb) {
        lb.add(" => ", weakest.getName(), " cedes ", strongest.getName(), ":");
        List<Tile> tiles = new ArrayList<>();
        Set<Tile> updated = new HashSet<>();
        forEach(flatten(getLiveNativePlayers(),
                        p -> p.getIndianSettlementsWithMissionary(weakest)),
            is -> {
                lb.add(" ", is.getName(), "(mission)");
                is.getTile().cacheUnseen(strongest);//+til
                tiles.add(is.getTile());
                is.setContacted(strongest);//-til
                ServerUnit missionary = (ServerUnit)is.getMissionary();
                if (weakest.csChangeOwner(missionary, strongest, null, null,
                                          cs)) { //-vis(both),-til
                    is.getTile().updateIndianSettlement(strongest);
                    cs.add(See.perhaps().always(strongest), is);
                }
            });
        List<Colony> cl = weakest.getColonyList();
        Set<Unit> contacts = new HashSet<>(cl.size());
        for (Colony c : cl) {
            updated.addAll(c.getOwnedTiles());
            ((ServerColony)c).csChangeOwner(strongest, false, null, cs);//-vis(both),-til
            lb.add(" ", c.getName());
            contacts.add(c.getFirstUnit());
        }
        for (Fort f : weakest.getFortList()) {
            for (Tile t : f.getOwnedTiles()) {
                t.cacheUnseen();//+til
                tiles.add(t);
            }
            f.changeOwner(strongest);//-vis(both),-til
            lb.add(" ", f.getName());
        }
        for (Tile t : getMap().getTileList(matchKeyEquals((Player)weakest,
                                                          Tile::getOwner))) {
            t.cacheUnseen();//+til
            t.changeOwnership(strongest, null);//-til
            tiles.add(t);
        }
        for (Unit unit : weakest.getUnitSet()) {
            lb.add(" ", unit.getId());
            if (unit.isOnCarrier()) {
                ; // Allow carrier to handle
            } else if (!weakest.csChangeOwner(unit, strongest, null, null,
                                              cs)) { //-vis(both)
                logger.warning("Owner change failed for " + unit);
            } else {
                unit.setMovesLeft(0);
                unit.setState(Unit.UnitState.ACTIVE);
                if (unit.getLocation() instanceof Europe) {
                    unit.setLocation(strongest.getEurope());//-vis
                    cs.add(See.only(strongest), unit);
                } else if (unit.getLocation() instanceof HighSeas) {
                    unit.setLocation(strongest.getHighSeas());//-vis
                    cs.add(See.only(strongest), unit);
                } else if (unit.isOnTile()) {
                    Tile tile = unit.getTile();
                    if (!tiles.contains(tile)) tiles.add(tile);
                }
                contacts.add(unit);
            }
        }
        for (Unit u : contacts) {
            if (u.hasTile()) {
                ((ServerUnit)u).csNewContactCheck(u.getTile(), false, cs);
            }
        }
        tiles.removeAll(updated);
        cs.add(See.perhaps(), tiles);
    }

    /**
     * Accept a diplomatic trade.  Handles the transfers of TradeItems.
     *
     * Note that first contact contexts may not necessarily have a settlement,
     * but this is ok because first contact trade can only include stance
     * and gold trade items.
     *
     * @param agreement The {@code DiplomacyTrade} agreement.
     * @param unit The {@code Unit} that is trading.
     * @param settlement The {@code Settlement} that is trading.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the trade was completed successfully.
     */
    public boolean csAcceptTrade(DiplomaticTrade agreement, Unit unit,
                                 Settlement settlement, ChangeSet cs) {
        final Player srcPlayer = agreement.getSender();
        final Player dstPlayer = agreement.getRecipient();
        boolean visibilityChange = false;

        // An agreement at a distance holds nothing that has to change
        // hands on the spot.
        if (agreement.getContext() == DiplomaticTrade.TradeContext.REMOTE) {
            final String err = agreement.checkRemoteItems();
            if (err != null) {
                logger.warning("Trade at a distance refused: " + err);
                return false;
            }
        }
        
        // Natives send bearers with the goods of a treaty.
        final TreatyRoute route = (agreement.getContext()
            == DiplomaticTrade.TradeContext.REMOTE && agreement.withNatives())
            ? TreatyRoute.find(srcPlayer, dstPlayer) : null;
        final NativeDiplomacy.Deal deal = NativeDiplomacy.begin(agreement);

        // Check trade carefully before committing.
        boolean fail = false;
        for (TradeItem tradeItem : agreement.getItems()) {
            final Player source = tradeItem.getSource();
            final Player dest = tradeItem.getDestination();
            if (!tradeItem.isValid()) {
                logger.warning("Trade with invalid tradeItem: " + tradeItem);
                fail = true;
                continue;
            }
            if (source != srcPlayer && source != dstPlayer) {
                logger.warning("Trade with invalid source: "
                               + ((source == null) ? "null" : source.getId()));
                fail = true;
                continue;
            }
            if (dest != srcPlayer && dest != dstPlayer) {
                logger.warning("Trade with invalid destination: "
                               + ((dest == null) ? "null" : dest.getId()));
                fail = true;
                continue;
            }

            Colony colony = tradeItem.getColony(getGame());
            if (colony != null && !source.owns(colony)) {
                logger.warning("Trade with invalid source owner: " + colony);
                fail = true;
                continue;
            }
            int gold = tradeItem.getGold();
            if (gold > 0 && !source.checkGold(gold)) {
                logger.warning("Trade with invalid gold: " + gold);
                fail = true;
                continue;
            }

            Goods goods = tradeItem.getGoods();
            if (goods != null) {
                Location loc = goods.getLocation();
                if (loc instanceof Ownable
                    && !source.owns((Ownable)loc)) {
                    logger.warning("Trade with invalid source owner: " + loc);
                    fail = true;
                } else if (!(loc instanceof GoodsLocation
                        && loc.contains(goods))) {
                    logger.warning("Trade of unavailable goods " + goods
                        + " at " + loc);
                    fail = true;
                } else if (unit == null && (route == null
                        || loc != route.get(source))) {
                    logger.warning("No way to bring " + goods + " from " + loc);
                    fail = true;
                } else if (dest.owns(unit) && !unit.couldCarry(goods)) {
                    logger.warning("Trade unit can not carry traded goods: "
                        + goods);
                    fail = true;
                }
            }

            // Stance trade fail is harmless
            Unit u = tradeItem.getUnit();
            if (u != null) {
                if (!source.owns(u)) {
                    logger.warning("Trade with invalid source owner: " + u);
                    fail = true;
                    continue;
                } else if (dest.owns(unit) && !unit.couldCarry(u)) {
                    logger.warning("Trade unit can not carry traded unit: "
                        + u);
                    fail = true;
                }
            }
        }
        if (fail) return false;

        // Maps are handed over as they were before the agreement, so
        // two maps exchanged teach each side only what the other knew.
        final java.util.Map<TradeItem, List<Tile>> maps = new HashMap<>();
        for (TradeItem tradeItem : agreement.getItems()) {
            if (!(tradeItem instanceof MapTradeItem)) continue;
            final Player from = tradeItem.getSource(), to = tradeItem.getDestination();
            maps.put(tradeItem, getMap().getTileList(t ->
                    t.isExploredBy(from) && !t.isExploredBy(to)));
        }
        boolean tradeAgreement = false, border = false;

        for (TradeItem tradeItem : agreement.getItems()) {
            final Player source = tradeItem.getSource();
            final Player dest = tradeItem.getDestination();
            // Collect changes for updating.  Not very OO but
            // TradeItem should not know about server internals.
            // Take care to show items that change hands to the *old*
            // owner too.
            Stance stance = tradeItem.getStance();
            if (stance != null
                && source.getStance(dest) != stance
                && StanceTradeItem.isPossible(source, dest, stance)
                && !((ServerPlayer)source).csChangeStance(stance, dest, true, cs)) {
                logger.warning("Stance trade failure: " + stance);
            }
            Colony colony = tradeItem.getColony(getGame());
            if (colony != null) {
                ((ServerColony)colony).csChangeOwner(dest, false, null,
                                                     cs);//-vis(both),-til
                visibilityChange = true;
            }
            int gold = tradeItem.getGold();
            if (gold > 0) {
                source.modifyGold(-gold);
                dest.modifyGold(gold);
                cs.addPartial(See.only(source), source,
                    "gold", String.valueOf(source.getGold()),
                    "score", String.valueOf(source.getScore()));
                cs.addPartial(See.only(dest), dest,
                    "gold", String.valueOf(dest.getGold()),
                    "score", String.valueOf(dest.getScore()));
            }
            Goods goods = tradeItem.getGoods();
            if (goods != null && settlement != null) {
                if (dest.owns(settlement)) {
                    goods.setLocation(unit);
                    GoodsLocation.moveGoods(unit, goods.getType(), goods.getAmount(), settlement);
                    cs.add(See.only(source), unit);
                    cs.add(See.only(dest), settlement.getGoodsContainer());
                } else {
                    goods.setLocation(settlement);
                    GoodsLocation.moveGoods(settlement, goods.getType(), goods.getAmount(), unit);
                    cs.add(See.only(dest), unit);
                    cs.add(See.only(source), settlement.getGoodsContainer());
                }
            }
            if (goods != null && settlement == null && route != null) {
                GoodsLocation.moveGoods(route.get(source), goods.getType(),
                                        goods.getAmount(), route.get(dest));
                cs.add(See.only(source), route.get(source).getGoodsContainer());
                cs.add(See.only(dest), route.get(dest).getGoodsContainer());
            }
            Player victim = tradeItem.getVictim();
            if (victim != null) {
                if (((ServerPlayer)source).csChangeStance(Stance.WAR, victim, true, cs)) {
                    // Have to add in an explicit stance change and
                    // message because the player does not normally
                    // have visibility of stance changes between other nations.
                    cs.addStance(See.only(dest), source, Stance.WAR, victim);
                    cs.addMessage(dest,
                        new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                         Stance.WAR.getOtherStanceChangeKey(),
                                         source)
                            .addStringTemplate("%attacker%",
                                source.getNationLabel())
                            .addStringTemplate("%defender%",
                                victim.getNationLabel()));
                    // Goodwill between the one who asked and the one
                    // who declared; the victim learns who stirred it up.
                    ((ServerPlayer)dest).csModifyTension(source,
                        Tension.INCITE_ACCEPTED_GOODWILL, cs);//+til
                    ((ServerPlayer)source).csModifyTension(dest,
                        Tension.INCITE_ACCEPTED_GOODWILL / 2, cs);//+til
                    if (victim != dest) {
                        ((ServerPlayer)victim).csModifyTension(dest,
                            Tension.TENSION_ADD_WAR_INCITER,
                            NativeDeed.INCITED, cs);//+til
                        cs.addMessage(victim,
                            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                             "model.diplomacy.incitedAgainst",
                                             source)
                                .addStringTemplate("%nation%",
                                    source.getNationLabel())
                                .addStringTemplate("%inciter%",
                                    dest.getNationLabel()));
                    }
                } else {
                    logger.warning("Incite trade failure: " + victim);
                }
            }                
            if (tradeItem instanceof MapTradeItem) {
                ((ServerPlayer)dest).csLearnMap(source, maps.get(tradeItem),
                    "model.diplomacy.mapReceived", cs);
            }
            if (tradeItem instanceof TradeAgreementTradeItem) {
                tradeAgreement = true; // After the stances
            }
            if (tradeItem instanceof BorderTradeItem) border = true;
            if (tradeItem instanceof MediateTradeItem) {
                NativeRivalry.csMediate((ServerPlayer)source, (ServerPlayer)
                    ((MediateTradeItem)tradeItem).getEnemy(),
                    (ServerPlayer)dest, cs);//+til
            }
            ServerUnit newUnit = (ServerUnit)tradeItem.getUnit();
            if (newUnit != null && settlement != null) {
                Player former = newUnit.getOwner();
                Tile oldTile = newUnit.getTile();
                Location newLoc;
                if (unit.isOnCarrier()) {
                    Unit carrier = unit.getCarrier();
                    if (!carrier.couldCarry(newUnit)) {
                        logger.warning("Can not add " + newUnit
                            + " to " + carrier);
                        continue;
                    }
                    newLoc = carrier;
                } else if (dest == unit.getOwner()) {
                    newLoc = unit.getTile();
                } else {
                    newLoc = settlement.getTile();
                }
                if (((ServerPlayer)source).csChangeOwner(newUnit, dest, null,
                                                         newLoc, cs)) {//-vis(both)
                    newUnit.setMovesLeft(0);
                    cs.add(See.perhaps().always(former), oldTile);
                }
                visibilityChange = true;
            }
        }
        if (tradeAgreement) {
            if (srcPlayer.atWarWith(dstPlayer)) {
                logger.warning("No trade agreement in war: " + agreement);
            } else {
                ((ServerPlayer)srcPlayer).csSetTradeAgreement((ServerPlayer)dstPlayer,
                    true, "model.diplomacy.tradeAgreement.made", cs);
                ((ServerPlayer)srcPlayer).csModifyTension(dstPlayer,
                    Tension.TRADE_AGREEMENT_GOODWILL, cs);//+til
                ((ServerPlayer)dstPlayer).csModifyTension(srcPlayer,
                    Tension.TRADE_AGREEMENT_GOODWILL, cs);//+til
            }
        }
        if (border && !srcPlayer.atWarWith(dstPlayer)) {
            ((ServerPlayer)srcPlayer).csSetBorderAgreement((ServerPlayer)dstPlayer,
                true, "model.diplomacy.border.made", cs);
        }
        csGiftGoodwill(agreement, cs);
        NativeDiplomacy.csEnd(deal, route, cs);
        for (Player p : new Player[] { srcPlayer, dstPlayer }) {
            if (p.isIndian()) {
                final Player giver = agreement.getOtherPlayer(p);
                NativeRivalry.csArmed(p, giver, agreement.getGoodsGivenBy(giver), cs);
            }
        }
        if (visibilityChange) {
            srcPlayer.invalidateCanSeeTiles();//+vis(srcPlayer)
            dstPlayer.invalidateCanSeeTiles();//+vis(dstPlayer)
        }
        return true;
    }


    /**
     * A gift between colonial governors (gold, goods or a map, nothing
     * asked in return) buys some goodwill: a tenth of its value, up to
     * a limit, and never below no tension at all.
     *
     * @param agreement The accepted {@code DiplomaticTrade}.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csGiftGoodwill(DiplomaticTrade agreement, ChangeSet cs) {
        final Player a = agreement.getSender(), b = agreement.getRecipient();
        if (!a.isEuropean() || !b.isEuropean()) return;
        for (Player giver : new Player[] { a, b }) {
            final Player taker = (giver == a) ? b : a;
            final List<TradeItem> given = agreement.getItemsGivenBy(giver);
            if (given.isEmpty() || !agreement.getItemsGivenBy(taker).isEmpty()
                || any(given, ti -> ti.getStance() != null
                    || ti.getVictim() != null)) continue;
            int value = 0;
            for (TradeItem ti : given) {
                if (ti.getGold() > 0) value += ti.getGold();
                if (ti.getGoods() != null && taker.getMarket() != null) {
                    value += taker.getMarket().getSalePrice(ti.getGoods().getType(),
                        ti.getGoods().getAmount());
                }
                if (ti instanceof MapTradeItem) value += 100;
            }
            final int goodwill = Math.min(Tension.GIFT_GOODWILL_MAX, value / 10);
            if (goodwill > 0) {
                ((ServerPlayer)taker).csModifyTension(giver, -goodwill, cs);//+til
            }
        }
    }


    // Implement TurnTaker

    /**
     * Build the updates for a new turn for all the players in this game.
     *
     * @param random A {@code Random} number source.
     * @param lb A {@code LogBuilder} to log to.
     * @param cs A {@code ChangeSet} to update.
     */
    @Override
    public void csNewTurn(Random random, LogBuilder lb, ChangeSet cs) {
        lb.add("GAME ", getId(), ", ");
        for (Player player : getLivePlayerList()) {
            ((ServerPlayer)player).csNewTurn(random, lb, cs);
        }

        final Specification spec = getSpecification();
        Event succession = spec.getEvent("model.event.spanishSuccession");
        if (succession != null && !getSpanishSuccession()) {
            // TODO: send update to the losers.  They will not see anything
            // because they are no longer live players.
            csSpanishSuccession(cs, lb, succession);
        }

        this.ledgers.record(this);
    }


    // Serialization

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeChildren(xw);

        if (xw.validForSave() && !this.ledgers.isEmpty()) this.ledgers.toXML(xw);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChild(FreeColXMLReader xr) throws XMLStreamException {
        if (LedgerKeeper.TAG.equals(xr.getLocalName())) {
            this.ledgers.readFromXML(xr);
        } else {
            super.readChild(xr);
        }
    }

    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object o) {
        // Two games are not the same just because they have the same
        // identifier, but to avoid having to check everything in the
        // Game just insist on object equality for the equals() test,
        // and accept the basic id-based hashCode().
        return this == o;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Utils.hashCode(getId());
    }

    /**
     * Give each native settlement without a real name one from its
     * nation's list, the capital the first.  Older saves have such
     * settlements when the server that made them did not have the
     * names of the nations a mod adds.  The players' views of the map
     * get the new name too.
     *
     * @param random A pseudo-random number source.
     * @return The number of settlements named.
     */
    public int repairSettlementNames(Random random) {
        int named = 0;
        for (Player p : getLiveNativePlayerList()) {
            for (Settlement s : p.getSettlementList()) {
                if (!NameCache.isFallbackSettlementName(p, s.getName())) continue;
                String name = null;
                if (s.isCapital()) {
                    String capital = NameCache.getCapitalName(p, random);
                    if (getSettlementByName(capital) == null) name = capital;
                }
                if (name == null) name = NameCache.getSettlementName(p, random);
                if (NameCache.isFallbackSettlementName(p, name)) continue;
                logger.info("Named settlement " + s.getId() + " of "
                    + p.getNationId() + ": " + name);
                s.setName(name);
                s.getTile().refreshCachedSettlementName();
                named++;
            }
        }
        return named;
    }
}
