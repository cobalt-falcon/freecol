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

package net.sf.freecol.server.control;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import net.sf.freecol.FreeCol;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.BuildableType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.Constants.IndianDemandAction;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.Disaster;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Europe.MigrationType;
import net.sf.freecol.common.model.ExportData;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.model.Force;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.FreeColObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.HighScore;
import net.sf.freecol.common.model.HighSeas;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.IndianNationType;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.Market.Access;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Monarch;
import net.sf.freecol.common.model.Monarch.MonarchAction;
import net.sf.freecol.common.model.Nameable;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.RandomRange;
import net.sf.freecol.common.model.Region;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.common.model.TradeRoute;
import net.sf.freecol.common.model.TradeRouteStop;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitChangeType;
import net.sf.freecol.common.model.UnitTypeChange;
import net.sf.freecol.common.model.Unit.UnitState;
import net.sf.freecol.common.model.UnitLocation;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.WarStatus;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.ChatMessage;
import net.sf.freecol.common.networking.DiplomacyMessage;
import net.sf.freecol.common.networking.GameEndedMessage;
import net.sf.freecol.common.networking.GameStateMessage;
import net.sf.freecol.common.networking.HighScoresMessage;
import net.sf.freecol.common.networking.InciteMessage;
import net.sf.freecol.common.networking.IndianDemandMessage;
import net.sf.freecol.common.networking.LootCargoMessage;
import net.sf.freecol.common.networking.RebellionCollapseMessage;
import net.sf.freecol.common.networking.MonarchActionMessage;
import net.sf.freecol.common.networking.LedgerMessage;
import net.sf.freecol.common.networking.NationSummaryMessage;
import net.sf.freecol.common.networking.NativeOrderMessage;
import net.sf.freecol.common.networking.TradeTalkMessage;
import net.sf.freecol.common.networking.NewTradeRouteMessage;
import net.sf.freecol.common.networking.RearrangeColonyMessage.Arrangement;
import net.sf.freecol.common.networking.ScoutSpeakToChiefMessage;
import net.sf.freecol.common.networking.SetCurrentPlayerMessage;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.common.util.RandomChoice;
import static net.sf.freecol.common.util.RandomUtils.*;
import static net.sf.freecol.common.util.StringUtils.*;
import net.sf.freecol.common.util.Utils;

import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.REFAIPlayer;
import net.sf.freecol.server.ai.military.IndependencePlanner;
import net.sf.freecol.server.model.DiplomacySession;
import net.sf.freecol.server.model.FallenColonySession;
import net.sf.freecol.server.model.LootSession;
import net.sf.freecol.server.model.MonarchSession;
import net.sf.freecol.server.model.NativeDemandSession;
import net.sf.freecol.server.model.NativePlay;
import net.sf.freecol.server.model.NativeQuestion;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerEurope;
import net.sf.freecol.server.model.ServerGame;
import net.sf.freecol.server.model.ServerIndianSettlement;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerRegion;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.server.model.TradeTalkSession;
import net.sf.freecol.server.model.Session;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;


/**
 * The main server controller.
 */
public final class InGameController extends Controller {

    private static final Logger logger = Logger.getLogger(InGameController.class.getName());

    private static final Predicate<Player> coronadoPred = p ->
        p.hasAbility(Ability.SEE_ALL_COLONIES);

    /** The server random number source. */
    private Random random;

    /** Debug helpers, do not serialize. */
    private int debugOnlyAITurns = 0;
    private MonarchAction debugMonarchAction = null;
    private ServerPlayer debugMonarchPlayer = null;

    /** Offers of peace that wait for the turn of a human player. */
    private final List<DiplomaticTrade> peaceOffers = new ArrayList<>();


    /**
     * The constructor to use.
     *
     * @param freeColServer The main server object.
     */
    public InGameController(FreeColServer freeColServer) {
        super(freeColServer);

        this.random = null;
    }


    /**
     * Set the PRNG.
     *
     * @param random The new {@code Random} to use in this controller.
     */
    public void setRandom(Random random) {
        this.random = random;
    }

    /**
     * Get the timeout for this game.
     *
     * @return A timeout.
     */
    private long getTimeout() {
        final boolean single = getFreeColServer().getSinglePlayer();
        return FreeCol.getTimeout(single);
    }


    // Debug support

    /**
     * Gets the number of AI turns to skip through.
     *
     * @return The number of terms to skip.
     */
    public int getSkippedTurns() {
        return (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS))
            ? debugOnlyAITurns : -1;
    }

    /**
     * Sets the number of AI turns to skip through as a debug helper.
     *
     * @param turns The number of turns to skip through.
     */
    public void setSkippedTurns(int turns) {
        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
            debugOnlyAITurns = turns;
        }
    }

    /**
     * Sets a monarch action to debug/test.
     *
     * @param serverPlayer The {@code ServerPlayer} whose monarch
     *     should act.
     * @param action The {@code MonarchAction} to be taken.
     */
    public void setMonarchAction(ServerPlayer serverPlayer,
                                 MonarchAction action) {
        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
            debugMonarchPlayer = serverPlayer;
            debugMonarchAction = action;
        }
    }

    /**
     * Debug convenience to step the random number generator.
     *
     * @return The next random number in series, in the range 0-99.
     */
    public int stepRandom() {
        return randomInt(logger, "step random", random, 100);
    }

    /**
     * Public version of csAddFoundingFather so it can be used in the
     * test code and DebugMenu.
     *
     * @param player The {@code Player} who gains a father.
     * @param father The {@code FoundingFather} to add.
     */
    public void addFoundingFather(Player player, FoundingFather father) {
        ChangeSet cs = new ChangeSet();
        ((ServerPlayer)player).csAddFoundingFather(father, random, cs);
        cs.addAttribute(See.only(player), "flush", Boolean.TRUE.toString());
        getGame().sendTo(player, cs);
    }

    /**
     * Public change stance and inform all routine.  Mostly used in the
     * test suite, but the AIs also call it.
     *
     * @param player The originating {@code Player}.
     * @param stance The new {@code Stance}.
     * @param other The {@code Player} wrt which the stance changes.
     * @param symmetric If true, change the otherPlayer stance as well.
     */
    public void changeStance(Player player, Stance stance,
                             Player other, boolean symmetric) {
        ChangeSet cs = new ChangeSet();
        if (((ServerPlayer)player).csChangeStance(stance, other, symmetric, cs)) {
            getGame().sendToAll(cs);
        }
    }

    /**
     * Offer an agreement at a distance, between the governors: peace,
     * an alliance, a map, a trade agreement.  No envoy has to reach a
     * colony.  A human gets the offer at the start of the next turn,
     * as negotiations end with the turn.
     *
     * @param serverPlayer The {@code ServerPlayer} that offers.
     * @param other The other {@code ServerPlayer}.
     * @param agreement The {@code DiplomaticTrade} to offer.
     * @return True if the offer was sent.
     */
    public boolean offerPeace(ServerPlayer serverPlayer, ServerPlayer other,
                              DiplomaticTrade agreement) {
        if (!other.isAI()) {
            // One letter at a time from the same governor.
            // And one native nation in a turn, that will do.
            synchronized (peaceOffers) {
                if (any(peaceOffers, dt -> dt.getRecipient() == other
                        && (dt.getSender() == serverPlayer
                            || (dt.getSender().isIndian()
                                && serverPlayer.isIndian())))) return false;
                peaceOffers.add(agreement);
            }
            return true;
        }
        final ChangeSet cs = new ChangeSet();
        final boolean ret = csOfferPeace(serverPlayer, other, agreement, cs);
        if (ret) getGame().sendToAll(cs);
        return ret;
    }

    /**
     * Open the negotiation at a distance about an offer.
     *
     * @param serverPlayer The {@code ServerPlayer} that offers peace.
     * @param other The enemy {@code ServerPlayer}.
     * @param agreement The {@code DiplomaticTrade} to offer.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the negotiation was opened.
     */
    private boolean csOfferPeace(ServerPlayer serverPlayer, ServerPlayer other,
                                 DiplomaticTrade agreement, ChangeSet cs) {
        final DiplomaticTrade remote = (agreement.getContext()
                == DiplomaticTrade.TradeContext.REMOTE) ? agreement
            : new DiplomaticTrade(getGame(), DiplomaticTrade.TradeContext.REMOTE,
                agreement.getSender(), agreement.getRecipient(),
                agreement.getItems(), agreement.getVersion());
        if (DiplomaticTrade.checkRemote(serverPlayer, other) != null
            || remote.checkRemoteItems() != null
            || DiplomacySession.isUnderway(serverPlayer, other)) return false;
        final DiplomacySession session
            = new DiplomacySession(serverPlayer, other, getTimeout());
        session.register();
        serverPlayer.csDiplomacy(session, remote, cs);
        return true;
    }

    /**
     * Negotiate at a distance: a proposal, counter proposal, acceptance
     * or refusal between two governors.  Only items that need no
     * presence on the spot, and only between colonial players that
     * have met.
     *
     * @param serverPlayer The {@code ServerPlayer} that negotiates.
     * @param other The other {@code ServerPlayer}.
     * @param agreement The {@code DiplomaticTrade} to consider.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet remoteDiplomacy(ServerPlayer serverPlayer,
                                     ServerPlayer other,
                                     DiplomaticTrade agreement) {
        final Player sender = agreement.getSender(),
            recipient = agreement.getRecipient();
        String err = DiplomaticTrade.checkRemote(serverPlayer, other);
        if (err == null && !((sender == serverPlayer && recipient == other)
                || (sender == other && recipient == serverPlayer))) {
            err = "the parties do not match";
        }
        if (err == null) err = agreement.checkRemoteItems();
        if (err != null) {
            return serverPlayer.clientError("Diplomacy at a distance refused: "
                + err);
        }
        DiplomacySession session = Session.lookup(DiplomacySession.class,
            DiplomacySession.makeDiplomacySessionKey(serverPlayer, other));
        if (session == null) {
            if (agreement.getStatus() == TradeStatus.REJECT_TRADE) {
                // A refusal that comes after the end: nothing to do.
                logger.fine("Late refusal by " + serverPlayer.getName()
                    + " to " + other.getName());
                return null;
            }
            if (agreement.getStatus() != TradeStatus.PROPOSE_TRADE) {
                return serverPlayer.clientError("No negotiation with "
                    + other.getName() + " to answer");
            }
            session = new DiplomacySession(serverPlayer, other, getTimeout());
            session.register();
            logger.info("New diplomacy session at a distance: " + session);
        } else if (!session.isRemote()) {
            return serverPlayer.clientError("Already negotiating with "
                + other.getName() + " on the spot");
        }
        ChangeSet cs = new ChangeSet();
        serverPlayer.csDiplomacy(session, agreement, cs);
        // The letter has to reach the other side too (2026-12-30)
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * End a trade agreement.  The other side minds a little.
     *
     * @param serverPlayer The {@code ServerPlayer} that ends it.
     * @param other The other {@code ServerPlayer}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet endTradeAgreement(ServerPlayer serverPlayer,
                                       ServerPlayer other) {
        if (!serverPlayer.hasTradeAgreement(other)) {
            return serverPlayer.clientError("No trade agreement with "
                + other.getName());
        }
        ChangeSet cs = new ChangeSet();
        serverPlayer.csSetTradeAgreement(other, false, null, cs);
        cs.addMessage(serverPlayer, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.diplomacy.tradeAgreement.endedByUs", other)
            .addStringTemplate("%nation%", other.getNationLabel()));
        cs.addMessage(other, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.diplomacy.tradeAgreement.ended", serverPlayer)
            .addStringTemplate("%nation%", serverPlayer.getNationLabel()));
        other.csModifyTension(serverPlayer, Tension.TRADE_AGREEMENT_ENDED, cs);//+til
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Deliver the offers of peace that a player received.
     *
     * @param serverPlayer The {@code ServerPlayer} that starts its turn.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDeliverPeaceOffers(ServerPlayer serverPlayer, ChangeSet cs) {
        final List<DiplomaticTrade> offers;
        synchronized (peaceOffers) {
            offers = transform(peaceOffers, dt -> dt.getRecipient() == serverPlayer);
            peaceOffers.removeAll(offers);
        }
        for (DiplomaticTrade dt : offers) {
            final ServerPlayer sender = (ServerPlayer)dt.getSender();
            // Drop what no longer makes sense by the time it arrives.
            if (!sender.isDead() && all(dt.getItems(), TradeItem::isValid)
                && !any(dt.getItems(), i ->
                    i.getStance() == sender.getStance(serverPlayer))) {
                csOfferPeace(sender, serverPlayer, dt, cs);
            }
        }
    }

    /**
     * Change colony owner.  Public for DebugUtils.
     *
     * @param colony The {@code ServerColony} to change.
     * @param serverPlayer The {@code ServerPlayer} to change to.
     */
    public void debugChangeOwner(ServerColony colony,
                                 ServerPlayer serverPlayer) {
        ChangeSet cs = new ChangeSet();
        final Player owner = colony.getOwner();
        colony.csChangeOwner(serverPlayer, false, null, cs);//-vis(serverPlayer,owner)
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        owner.invalidateCanSeeTiles();//+vis(owner)
        getGame().sendToAll(cs);
    }

    /**
     * Split a colony off into a new colonial state of the same culture
     * and mother country.  Public for DebugUtils and tests.
     *
     * @param colony The {@code ServerColony} that founds the new state.
     * @return The new state.
     */
    public ServerPlayer debugCreateColonialState(ServerColony colony) {
        ChangeSet cs = new ChangeSet();
        ServerPlayer state = csCreateColonialState((ServerPlayer)colony.getOwner(),
            java.util.List.of(colony), null, cs);
        getGame().sendToAll(cs);
        return state;
    }

    private boolean isPlayerName(String name, Player except) {
        return getGame().getPlayers(p -> p != except && name.equals(p.getName()))
            .findAny().isPresent();
    }

    /**
     * Create a further colonial state with the same cultural origin
     * (Nation) and mother country as an existing one.  The new state is
     * a separate Player: its own name, Europe, market, monarch and
     * treasury.  It knows what its origin knew, is at peace with its
     * sibling states and its homeland, and inherits its origin's
     * relations with everyone else.  The given colonies, with the units
     * in and around them, are transferred to it.
     *
     * @param origin The existing colonial state.
     * @param colonies The colonies of the origin that form the new state.
     * @param cs A {@code ChangeSet} to update.
     * @return The new state.
     */
    public ServerPlayer csCreateColonialState(ServerPlayer origin,
                                              List<Colony> colonies,
                                              net.sf.freecol.common.model.heraldry.NationalIdentity identity,
                                              ChangeSet cs) {
        if (origin == null || !origin.isColonial())
            throw new IllegalArgumentException("Not a colonial state: " + origin);
        final ServerGame game = getGame();
        final Nation nation = origin.getNation();
        final Player mother = origin.getMotherCountry();
        final int n = game.getPlayersByNationId(nation.getId()).size() + 1;
        final String numeral = net.sf.freecol.common.model.heraldry.NationalIdentity.numeral(n);
        if (identity == null) identity = net.sf.freecol.common.model.heraldry.NationalIdentity
            .proposeSibling(origin, null);

        ServerPlayer state = getFreeColServer().makeAIPlayer(nation);
        // Starting gold, immigration target, recruitables and market,
        // as for a state created with the game.
        state.randomizeGame(random);
        // Unique name and label: login, saves and reports tell states apart.
        String name = origin.getName() + " " + numeral;
        for (int k = 2; isPlayerName(name, state); k++) {
            name = origin.getName() + " " + numeral + " (" + k + ")";
        }
        state.setName(name);
        state.setNationalIdentity(identity);
        if (mother != null) state.setMotherCountry(mother);
        state.setTax(origin.getTax());
        state.setEntryTile(origin.getEntryTile());

        // Knowledge and relations.
        Set<Tile> known = new HashSet<>();
        game.getMap().forEachTile(t -> t.isExploredBy(origin), t -> known.add(t));
        state.exploreTiles(known);
        List<Player> sisters = new ArrayList<>();
        for (Player q : game.getLivePlayerList(state)) {
            if (q.isUnknownEnemy()) continue;
            if (Player.areSiblingStates(state, q)) {
                // Sister states under one crown: permanently allied.
                Player.makeContact(state, q);
                state.setStance(q, Stance.ALLIANCE);
                q.setStance(state, Stance.ALLIANCE);
                sisters.add(q);
            } else if (q == mother) {
                Player.makeContact(state, q);
            } else if (origin.hasContacted(q)) {
                Player.makeContact(state, q);
                Stance stance = origin.getStance(q);
                state.setStance(q, stance);
                q.setStance(state, stance);
                state.setTension(q, new Tension(origin.getTension(q).getValue()));
                q.setTension(state, new Tension(q.getTension(origin).getValue()));
                if (q.isIndian()) NativeRelations.inherit(q, origin, state);
            }
        }
        // Announce the new state on its own first: clients parse a whole
        // change set before handling it, so colonies or units owned by the
        // state must not arrive in the same message as the state itself.
        game.sendToAll(new ChangeSet().addPlayers(java.util.Collections.singletonList(state)));
        for (Player q : sisters) {
            cs.addStance(See.only(q), q, Stance.ALLIANCE, state);
            cs.addStance(See.only(q), state, Stance.ALLIANCE, q);
            cs.addStance(See.only(state), q, Stance.ALLIANCE, state);
            cs.addStance(See.only(state), state, Stance.ALLIANCE, q);
        }

        for (Colony c : colonies) {
            if (c.getOwner() != origin) continue;
            ((ServerColony)c).csChangeOwner(state, false, null, cs);//-vis(both),-til
            cs.add(See.perhaps(), c.getTile());
        }
        state.invalidateCanSeeTiles();//+vis(state)
        origin.invalidateCanSeeTiles();//+vis(origin)
        cs.addGlobalMessage(game, null,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.newColonialState", state)
                .addStringTemplate("%nation%", state.getNationLabel())
                .addStringTemplate("%origin%", origin.getNationLabel()));
        getFreeColServer().getAIMain().findNewObjects(true);
        logger.info("New colonial state " + state.getId() + " (" + state.getName()
            + ", " + nation.getSuffix() + ") split from " + origin.getId()
            + " with " + colonies.size() + " colonies");
        return state;
    }

    /**
     * Split a colonial state: the given colonies form a new state of the
     * same culture and mother country, with the given identity, and the
     * origin may change its own identity at the same time.  Units on the
     * map follow the owner of the nearest colony; units in Europe or at
     * sea stay with the origin.  Single player, used by the Manage colony
     * panel.
     *
     * @param origin The state being split.
     * @param colonies The colonies of the new state.
     * @param originIdentity The origin's identity afterwards.
     * @param newIdentity The new state's identity.
     * @return The new state.
     * @exception IllegalArgumentException with a message key if the
     *     request is invalid; nothing is changed then.
     */
    public ServerPlayer splitColonialState(ServerPlayer origin, List<Colony> colonies,
            net.sf.freecol.common.model.heraldry.NationalIdentity originIdentity,
            net.sf.freecol.common.model.heraldry.NationalIdentity newIdentity) {
        return splitColonialState(origin, colonies, new ArrayList<Fort>(),
                                  originIdentity, newIdentity);
    }

    /**
     * Split a colonial state, with the forts that go to the new one
     * (2026-12-14).  A fort goes with its land and the units in it.
     *
     * @param origin The colonial state that splits.
     * @param colonies The colonies for the new state.
     * @param forts The forts for the new state.
     * @param originIdentity The identity of the origin.
     * @param newIdentity The identity of the new state.
     * @return The new state.
     */
    public ServerPlayer splitColonialState(ServerPlayer origin, List<Colony> colonies,
            List<Fort> forts,
            net.sf.freecol.common.model.heraldry.NationalIdentity originIdentity,
            net.sf.freecol.common.model.heraldry.NationalIdentity newIdentity) {
        synchronized (getGame()) {
            if (origin == null || !origin.isColonial() || origin.isDead())
                throw new IllegalArgumentException("nationalIdentity.notAllowed");
            if (colonies.isEmpty() || !all(colonies, c -> c.getOwner() == origin)
                || colonies.size() >= origin.getColonyList().size())
                throw new IllegalArgumentException("manageColony.invalidSplit");
            String error = originIdentity.validate(origin);
            if (error == null) error = newIdentity.validate(origin);
            if (error == null && originIdentity.clashes(newIdentity)) error = "manageColony.identityClash";
            if (error != null) throw new IllegalArgumentException(error);

            ChangeSet cs = new ChangeSet();
            if (!originIdentity.equals(origin.getNationalIdentity())) {
                origin.setNationalIdentity(originIdentity);
                cs.add(See.all(), origin);
            }
            if (!all(forts, f -> f != null && f.getOwner() == origin)) {
                throw new IllegalArgumentException("manageColony.invalidSplit");
            }
            ServerPlayer state = csCreateColonialState(origin, colonies, newIdentity, cs);

            // The forts chosen for the new state go with their land and
            // the units in them.
            for (Fort fort : forts) {
                final Tile ft = fort.getTile();
                java.util.Set<Tile> owned = fort.getOwnedTiles();
                for (Tile t : owned) t.cacheUnseen();//+til
                fort.changeOwner(state);//-vis(both),-til
                for (Unit u : ft.getUnitList()) {
                    if (u.getOwner() == origin) {
                        origin.csChangeOwner(u, state, null, null, cs);//-vis(both)
                    }
                }
                cs.add(See.perhaps().always(origin), owned);
                cs.add(See.perhaps().always(origin), ft);
            }

            // Units on the map follow the owner of the nearest colony.
            List<Colony> all = new ArrayList<>(origin.getColonyList());
            all.addAll(state.getColonyList());
            int moved = 0;
            for (Unit u : origin.getUnits().collect(java.util.stream.Collectors.toList())) {
                if (u.isDisposed() || u.isOnCarrier() || !u.hasTile()
                    || u.isInColony() || u.getTile().hasSettlement()) continue;
                Colony nearest = null;
                int best = Integer.MAX_VALUE;
                for (Colony c : all) {
                    int d = u.getTile().getDistanceTo(c.getTile());
                    if (d < best) { best = d; nearest = c; }
                }
                if (nearest == null || nearest.getOwner() != state) continue;
                Tile tile = u.getTile();
                if (origin.csChangeOwner(u, state, null, null, cs)) {//-vis(both)
                    cs.add(See.perhaps().always(origin), tile);
                    moved++;
                }
            }
            state.invalidateCanSeeTiles();//+vis(state)
            origin.invalidateCanSeeTiles();//+vis(origin)
            getGame().sendToAll(cs);
            logger.info("Split " + origin.getId() + ": new state " + state.getId()
                + " with " + colonies.size() + " colonies and " + moved + " units on the map");
            return state;
        }
    }

    /**
     * Change unit owner.  Public for DebugUtils.
     *
     * @param unit The {@code ServerUnit} to change.
     * @param serverPlayer The {@code ServerPlayer} to change to.
     */
    public void debugChangeOwner(ServerUnit unit, ServerPlayer serverPlayer) {
        final Player owner = unit.getOwner();

        ChangeSet cs = new ChangeSet();
        ((ServerPlayer)owner).csChangeOwner(unit, serverPlayer, null, null,
                                            cs);//-vis(serverPlayer,owner)
        cs.add(See.perhaps().always(owner), unit.getTile());
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        owner.invalidateCanSeeTiles();//+vis(owner)
        getGame().sendToAll(cs);
    }

    /**
     * Apply a disaster to a colony.  Public for DebugUtils.
     *
     * @param colony The {@code Colony} to apply the disaster to.
     * @param disaster The {@code Disaster} to apply.
     * @return The number of messages generated.
     */
    public int debugApplyDisaster(ServerColony colony, Disaster disaster) {
        final ServerGame game = getGame();
        final Player owner = colony.getOwner();

        ChangeSet cs = new ChangeSet();
        List<ModelMessage> messages
            = ((ServerPlayer)owner).csApplyDisaster(random, colony, disaster, cs);
        if (!messages.isEmpty()) {
            cs.addGlobalMessage(game, null,
                new ModelMessage(MessageType.DISASTERS,
                                 "model.player.disaster.strikes", owner)
                    .addName("%colony%", colony.getName())
                    .addName("%disaster%", disaster));
            for (ModelMessage message : messages) {
                cs.addGlobalMessage(game, null, message);
            }
            game.sendToAll(cs);
        }
        return messages.size();
    }


    // Internal utilities

    /**
     * Mobilize the permanent mother country's reserve for a rebelling player.
     * The historical method name is retained for existing callers and mods.
     *
     * Public for the test suite.
     *
     * FIXME: this should eventually generate changes for the REF player.
     *
     * @param serverPlayer The {@code ServerPlayer} about to rebel.
     * @return The REF player.
     */
    public ServerPlayer createREFPlayer(ServerPlayer serverPlayer) {
        getFreeColServer().ensureEuropeanStates();
        final ServerPlayer refPlayer = (ServerPlayer)serverPlayer.getMotherCountry();
        if (refPlayer == null) throw new IllegalStateException("No mother country for " + serverPlayer);
        // Every rebel's seas, coasts and claimed land become known to
        // the crown, not just those of the first rebel.
        final Predicate<Tile> exploredPred = t ->
            ((!t.isLand() || t.isCoastland() || t.getOwner() == serverPlayer)
                && t.isExploredBy(serverPlayer));
        Set<Tile> explore = new HashSet<>();
        getGame().getMap().forEachTile(exploredPred, t -> explore.add(t));
        refPlayer.exploreTiles(explore);
        Player.makeContact(serverPlayer, refPlayer);

        // A homeland at peace sends at least half of the starting force,
        // whatever has been saved up since an earlier war.
        final boolean atWar = refPlayer.isExpeditionMobilized();
        // The crown spends what came in since the last muster, but keeps
        // its war chest.
        musterArmy(refPlayer, serverPlayer.getMonarch(),
            getGame().getTurn().getNumber() % MUSTER_TURNS);
        if (!atWar) {
            refPlayer.setEntryTile(null); // Trigger initial placement routine
            ensureMinimumReserve(refPlayer);
            refPlayer.setExpeditionStrength(0);
        }
        // Instantiate what the homeland has saved up, in Europe.
        final Europe europe = refPlayer.getEurope();
        Force exf = refPlayer.getMilitaryReserve();
        if (!exf.isEmpty()) {
            refPlayer.setExpeditionStrength(refPlayer.getExpeditionStrength()
                + (int)Math.round(exf.calculateStrength(false)));
            if (exf.prepareToBoard(serverPlayer.getMonarch().getNavalREFUnitType()) < 0) {
                logger.warning("Unable to ensure space for the REF land units.");
                // For now, do not fail completely
            }
            List<Unit> landUnits = refPlayer.createUnits(exf.getLandUnitsList(),
                europe, null);//-vis: safe!map
            List<Unit> navalUnits = refPlayer.createUnits(exf.getNavalUnitsList(),
                europe, random);//-vis: safe!map
            List<Unit> leftOver = refPlayer.loadShips(landUnits, navalUnits,
                random);//-vis: safe!map
            if (!leftOver.isEmpty()) {
                // Should not happen, make this return null one day
                logger.warning("Failed to board REF units: "
                    + join(" ", transform(leftOver, alwaysTrue(),
                                          FreeColObject::getId)));
            }
            exf.clearLandUnits();
            exf.clearNavalUnits();
            if (atWar) {
                // Reinforcements for a war already under way follow
                // in waves, like the first expedition.
                refPlayer.setExpeditionWaves(Math.max(refPlayer.getExpeditionWaves(),
                    2 + randomInt(logger, "EF reinforcement waves", random, 2)));
                logger.info("Homeland " + refPlayer.getSuffix() + " prepares "
                    + (landUnits.size() + navalUnits.size())
                    + " reinforcements against " + serverPlayer.getSuffix());
            }
        }
        refPlayer.setExpeditionMobilized(true);
        return refPlayer;
    }

    /** Turns of halved liberty production after a crushed rebellion. */
    public static final int REBELLION_PENALTY_TURNS = 20;

    /**
     * Top up a homeland's reserve to half of the starting expeditionary
     * force, so that a new rebellion never meets an empty homeland.
     *
     * @param mother The mother country.
     */
    public void ensureMinimumReserve(Player mother) {
        final Specification spec = getGame().getSpecification();
        final Force reserve = mother.getMilitaryReserve();
        for (AbstractUnit base : spec.getUnitList(GameOptions.REF_FORCE)) {
            final UnitType type = base.getType(spec);
            final String role = base.getRoleId();
            int have = 0;
            for (AbstractUnit au : reserve.getUnitList()) {
                if (au.getType(spec) == type && role.equals(au.getRoleId())) have += au.getNumber();
            }
            int minimum = (base.getNumber() + 1) / 2;
            if (have < minimum) reserve.add(new AbstractUnit(type, role, minimum - have));
        }
    }

    /**
     * Is a unit part of the crown's own forces (regulars, artillery,
     * men-of-war), as opposed to captured colonists, wagons or ships?
     */
    private static boolean isRoyalForce(Unit u, Set<UnitType> refTypes) {
        if (refTypes.contains(u.getType()) || u.hasAbility(Ability.REF_UNIT)) return true;
        return !u.isNaval() && !u.isPerson() && u.isOffensiveUnit();
    }

    /** The subject colony nearest to a tile, or null. */
    private static Colony nearestSubjectColony(List<Player> subjects, Tile tile, Colony exclude) {
        Colony best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Player p : subjects) {
            for (Colony c : p.getColonyList()) {
                if (c == exclude) continue;
                int d = (tile == null) ? 0 : tile.getDistanceTo(c.getTile());
                if (d < bestDistance) { best = c; bestDistance = d; }
            }
        }
        return best;
    }

    /**
     * The expeditionary force stands down once no rebel is left.
     * Regulars, artillery and men-of-war return to the homeland reserve;
     * other units (captured colonists, wagons, ships) and colonies the
     * crown holds are handed to its colonies: a colony to the colony that
     * owned it when the rebellion began or the crown took it, everything
     * else to the owner of the nearest loyal colony.
     *
     * @param mother The mother country.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csStandDown(ServerPlayer mother, ChangeSet cs) {
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        final Set<UnitType> refTypes = new HashSet<>();
        for (AbstractUnit au : spec.getUnitList(GameOptions.REF_FORCE)) refTypes.add(au.getType(spec));
        final List<Player> subjects = mother.getColonialSubjects();
        final Force reserve = mother.getMilitaryReserve();
        final Set<Tile> touched = new HashSet<>();
        int returned = 0, handed = 0, colonies = 0;

        // 1. Regulars, artillery and men-of-war go home, cargo first.
        List<Unit> units = mother.getUnits().collect(java.util.stream.Collectors.toList());
        units.sort(Comparator.comparing(Unit::isCarrier));
        for (Unit u : units) {
            if (u.isDisposed() || !isRoyalForce(u, refTypes)) continue;
            if (u.isCarrier()) {
                for (Unit cargo : new ArrayList<>(u.getUnitList())) {
                    if (!isRoyalForce(cargo, refTypes)) {
                        Colony c = nearestSubjectColony(subjects, u.getTile(), null);
                        cargo.setLocation((c != null) ? c.getTile() : mother.getEurope());//-vis
                    }
                }
            }
            reserve.add(new AbstractUnit(u.getType(), u.getRole().getId(), 1));
            Tile t = u.getTile();
            if (t != null) touched.add(t);
            ((ServerUnit)u).csRemove(See.perhaps().always(mother), u.getLocation(), cs);//-vis
            returned++;
        }

        // 2. Colonies held by the crown go back to their former owner.
        for (Colony c : new ArrayList<>(mother.getColonyList())) {
            Player origin = game.getFreeColGameObject(mother.getColonyOrigin(c), Player.class);
            Player target = (origin != null && subjects.contains(origin)) ? origin : null;
            if (target == null) {
                Colony near = nearestSubjectColony(subjects, c.getTile(), c);
                if (near != null) target = near.getOwner();
            }
            if (target == null) continue;
            ((ServerColony)c).csChangeOwner(target, false, null, cs);//-vis(both),-til
            touched.add(c.getTile());
            cs.addMessage(target,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "model.player.colonyReturned", target, c)
                    .addName("%colony%", c.getName())
                    .addStringTemplate("%nation%", mother.getNationLabel()));
            colonies++;
        }

        // 3. Everything else goes to the nearest loyal colony.
        for (Unit u : mother.getUnits().collect(java.util.stream.Collectors.toList())) {
            if (u.isDisposed() || u.isOnCarrier()) continue;
            Tile from = u.getTile();
            Colony c = nearestSubjectColony(subjects, from, null);
            if (c == null) {
                ((ServerUnit)u).csRemove(See.perhaps().always(mother), u.getLocation(), cs);//-vis
                continue;
            }
            Player recipient = c.getOwner();
            Location to = (!u.isNaval() || c.isConnectedPort()) ? c.getTile()
                : recipient.getEurope();
            if (to == null) to = c.getTile();
            if (from != null) touched.add(from);
            if (((ServerPlayer)mother).csChangeOwner(u, recipient, null, to, cs)) {//-vis(both)
                u.setState(Unit.UnitState.ACTIVE);
                u.setMovesLeft(0);
                touched.add(c.getTile());
                handed++;
            }
        }

        mother.setExpeditionMobilized(false);
        mother.setExpeditionStrength(0);
        mother.setEntryTile(null);
        mother.clearColonyOrigins();
        mother.invalidateCanSeeTiles();//+vis(mother)
        for (Player p : subjects) {
            p.invalidateCanSeeTiles();//+vis(p)
            cs.add(See.only(p), mother);
        }
        if (!touched.isEmpty()) cs.add(See.perhaps(), touched);
        cs.addGlobalMessage(game, null,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.expeditionStandsDown", mother)
                .addStringTemplate("%nation%", mother.getNationLabel()));
        logger.info("Homeland " + mother.getSuffix() + " stands down: "
            + returned + " units back to reserve, " + handed
            + " units and " + colonies + " colonies handed to its colonies.");
    }

    /**
     * A rebellion has failed: the rebel lost its last port to the crown.
     * It becomes a colony of its mother country again: colonial name and
     * heraldry, Europe and market return, the crown hands back the
     * colonies it took from this rebel, the foreign intervention force
     * withdraws, and rebel sentiment is crushed for a while.
     *
     * @param rebel The failed rebel.
     * @param mother Its mother country.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csRevertRebellion(ServerPlayer rebel, ServerPlayer mother, ChangeSet cs) {
        final ServerGame game = getGame();
        final Turn turn = game.getTurn();
        final StringTemplate rebelName = rebel.getNationLabel();

        // The foreign intervention force withdraws.
        for (String id : rebel.getInterventionUnits()) {
            Unit u = game.getFreeColGameObject(id, Unit.class);
            if (u != null && !u.isDisposed() && u.getOwner() == rebel) {
                ((ServerUnit)u).csRemove(See.perhaps().always(rebel), u.getLocation(), cs);//-vis
            }
        }
        rebel.clearInterventionUnits();
        rebel.clearInterventionBells();

        // Back to colonial status.
        rebel.setWar(null);
        rebel.removeAbilities(Ability.INDEPENDENCE_DECLARED);
        rebel.removeAbilities(Ability.INDEPENDENT_NATION);
        rebel.changePlayerType(PlayerType.COLONIAL);
        rebel.restoreColonialIdentity();
        if (rebel.getEurope() == null) {
            ServerEurope europe = new ServerEurope(game, rebel);
            rebel.setEurope(europe);
            europe.initializeMigration(random);
        }
        rebel.initializeHighSeas();
        rebel.reinitialiseMarket();
        mother.csChangeStance(Stance.PEACE, rebel, true, cs);
        csEndForeignWar(mother, cs);

        csReturnColonies(rebel, mother, cs);

        // Back among its sisters: allied with the loyal colonies, at war
        // with rebels still in the field.
        for (Player q : game.getLiveEuropeanPlayerList(rebel)) {
            Stance bound = Player.boundStance(rebel, q);
            if (bound != null && rebel.getStance(q) != bound) {
                rebel.csChangeStance(bound, q, true, cs);
            }
        }

        // Rebel sentiment is crushed.
        rebel.setLibertyPenaltyUntil(turn.getNumber() + REBELLION_PENALTY_TURNS);
        for (Colony c : rebel.getColonyList()) {
            c.resetLiberty();
            cs.add(See.only(rebel), c);
        }
        rebel.invalidateCanSeeTiles();//+vis(rebel)
        mother.invalidateCanSeeTiles();//+vis(mother)

        cs.addMessage(rebel,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.rebellionCrushed", rebel)
                .addStringTemplate("%nation%", mother.getNationLabel())
                .addAmount("%turns%", REBELLION_PENALTY_TURNS));
        cs.addGlobalMessage(game, rebel,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.rebellionCrushed.other", rebel)
                .addStringTemplate("%rebel%", rebelName)
                .addStringTemplate("%nation%", mother.getNationLabel()));
        cs.add(See.all(), rebel);
        logger.info("Rebellion of " + rebel.getSuffix() + " crushed by "
            + mother.getSuffix() + "; colonial status restored.");
    }

    /**
     * Give a rebel back the colonies that the crown and its loyal
     * colonies took from it.
     *
     * @param rebel The rebel.
     * @param mother Its mother country.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csReturnColonies(ServerPlayer rebel, ServerPlayer mother,
                                  ChangeSet cs) {
        // The crown hands back this rebel's colonies; their royal garrison
        // leaves for Europe (the reserve once the war is over).
        for (Colony c : new ArrayList<>(mother.getColonyList())) {
            if (!rebel.getId().equals(mother.getColonyOrigin(c))) continue;
            for (Unit u : new ArrayList<>(c.getTile().getUnitList())) {
                if (u.getOwner() == mother) u.setLocation(mother.getEurope());//-vis
            }
            ((ServerColony)c).csChangeOwner(rebel, false, null, cs);//-vis(both),-til
            cs.add(See.perhaps(), c.getTile());
        }
        // So do loyal sister states; their garrison goes home.
        for (Player sister : mother.getColonialSubjects()) {
            if (sister == rebel) continue;
            for (Colony c : new ArrayList<>(sister.getColonyList())) {
                if (!rebel.getId().equals(mother.getColonyOrigin(c))) continue;
                Colony home = nearestSubjectColony(java.util.List.of(sister), c.getTile(), c);
                for (Unit u : new ArrayList<>(c.getTile().getUnitList())) {
                    if (u.getOwner() != sister) continue;
                    if (home != null) u.setLocation(home.getTile());//-vis
                    else if (sister.getEurope() != null) u.setLocation(sister.getEurope());//-vis
                }
                ((ServerColony)c).csChangeOwner(rebel, false, null, cs);//-vis(both),-til
                cs.add(See.perhaps(), c.getTile());
                if (home != null) cs.add(See.perhaps(), home.getTile());
                sister.invalidateCanSeeTiles();//+vis(sister)
            }
        }
    }

    /**
     * Launch the Expeditionary Force. Teleporting places the fleet at
     * the landing sites chosen by its missions. Otherwise the fleet sails
     * from Europe in three or four waves near the homeland's latitude.
     *
     * @param serverPlayer The mother country.
     * @param teleport Whether the fleet appears immediately at its targets.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csLaunchREF(ServerPlayer serverPlayer, boolean teleport,
                             ChangeSet cs) {
        if (teleport) {
            Player rebel = first(serverPlayer.getRebels());
            serverPlayer.setEntryTile(rebel == null ? null : rebel.getEntryTile());
            csTeleportREF(serverPlayer, cs);
            return;
        }
        // A non-null entry tile also flags that the expedition is under way.
        Tile entry = expeditionEntryTile(serverPlayer);
        if (entry == null) {
            Player rebel = first(serverPlayer.getRebels());
            if (rebel != null) entry = rebel.getEntryTile();
        }
        serverPlayer.setEntryTile(entry);
        serverPlayer.setExpeditionWaves(3 + randomInt(logger, "EF waves", random, 2));
        csSendExpeditionWave(serverPlayer, cs);
    }

    /** Place waiting ships at their mission entry tiles, including reinforcements. */
    private void csTeleportREF(ServerPlayer mother, ChangeSet cs) {
        Set<Tile> seen = new HashSet<>();
        for (Unit ship : transform(mother.getUnits(),
                u -> u.isNaval() && u.isInEurope())) {
            Tile entry = ship.getFullEntryLocation();
            if (entry == null) continue;
            ship.setDestination(null);
            ship.setLocation(entry);//-vis(mother)
            ship.setWorkLeft(-1);
            ship.setState(Unit.UnitState.ACTIVE);
            if (seen.add(entry)) {
                cs.add(See.only(mother), mother.exploreForUnit(ship));
                cs.add(See.perhaps().except(mother), entry);
            }
        }
        mother.setExpeditionWaves(0);
        mother.invalidateCanSeeTiles();//+vis(mother)
    }

    /**
     * Send the next wave of the Expeditionary Force from Europe.  The
     * ships carrying troops go first; each wave takes an equal share of
     * the ships still waiting and uses the configured sailing time.
     *
     * @param mother The mother country.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csSendExpeditionWave(ServerPlayer mother, ChangeSet cs) {
        final int waves = mother.getExpeditionWaves();
        if (waves <= 0) return;
        List<Unit> ships = transform(mother.getUnits(),
            u -> u.isNaval() && u.isInEurope());
        if (ships.isEmpty()) {
            mother.setExpeditionWaves(0);
            return;
        }
        if (getGame().getSpecification().getBoolean(GameOptions.TELEPORT_REF)) {
            REFAIPlayer refAI = (REFAIPlayer)getFreeColServer().getAIPlayer(mother);
            if (all(ships, Unit::isEmpty) || refAI.initialize(true)) {
                csTeleportREF(mother, cs);
            }
            return;
        }
        ships.sort(Comparator.comparingInt(Unit::getUnitCount).reversed());
        final int n = (ships.size() + waves - 1) / waves;
        final Tile entry = expeditionEntryTile(mother);
        int troops = 0;
        for (Unit u : ships.subList(0, n)) {
            Tile e = (entry != null) ? entry : u.getFullEntryLocation();
            if (e != null) {
                u.setEntryLocation(e);
                u.setDestination(e);
            }
            u.setWorkLeft(u.getSailTurns());
            u.setState(Unit.UnitState.ACTIVE);
            u.setLocation(mother.getHighSeas());//-vis: safe!map
            troops += u.getUnitCount();
        }
        mother.setExpeditionWaves(waves - 1);
        logger.info("Expeditionary wave of " + mother.getSuffix() + ": "
            + n + " ships, " + troops + " troops, for " + entry
            + ", " + (waves - 1) + " waves left");
    }

    /**
     * Where an Expeditionary wave appears: on the high seas at the map
     * edge, on the row of the homeland culture's defined latitude, moved
     * a random one to several rows up or down.
     *
     * @param mother The mother country.
     * @return A high seas tile, or null if none is found.
     */
    private Tile expeditionEntryTile(Player mother) {
        final net.sf.freecol.common.model.Map map = getGame().getMap();
        final Nation culture = mother.getCulture();
        if (map == null || culture == null) return null;
        final int height = map.getHeight(), width = map.getWidth();
        final int base = Math.max(1, Math.min(height - 2,
                map.getPreferredRow(culture)));
        final int span = Math.max(2, height / 12);
        int offset = 1 + randomInt(logger, "EF entry offset", random, span);
        if (randomInt(logger, "EF entry side", random, 2) == 0) offset = -offset;
        final boolean east = culture.getStartsOnEastCoast();
        // Try the jittered row first, then rows ever closer to the base.
        for (int k = 0; k <= Math.abs(offset); k++) {
            int row = base + offset - Integer.signum(offset) * k;
            if (row < 1 || row > height - 2) continue;
            for (int i = 0; i < width; i++) {
                Tile t = map.getTile(east ? width - 1 - i : i, row);
                if (t != null && !t.isLand() && t.getHighSeasCount() == 0) return t;
            }
        }
        return null;
    }

    /** How a nation becomes independent. */
    private static enum Freedom {
        /** The royal army is beaten and surrenders. */
        VICTORY,
        /** The crown is tired of the war and makes peace. */
        PEACE,
        /** The crown does not even start a war. */
        GIFT
    }

    /**
     * Those who helped rebels against their mother country make peace with
     * it when the last rebellion is over.
     *
     * @param mother The mother country.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csEndForeignWar(ServerPlayer mother, ChangeSet cs) {
        if (mother.hasRebels()) return;
        for (Player p : getGame().getLivePlayerList(mother)) {
            if (!p.isREF() && !p.isAlwaysAtWar()
                && (mother.atWarWith(p) || p.atWarWith(mother))) {
                mother.csChangeStance(Stance.PEACE, p, true, cs);
            }
        }
    }

    /**
     * Give independence.  Note that the REF player is granting, but
     * most of the changes happen to the newly independent player.
     * hence the special handling.
     *
     * @param serverPlayer The REF {@code ServerPlayer} that is granting.
     * @param independent The newly independent {@code Player}.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csGiveIndependence(ServerPlayer serverPlayer,
                                    Player independent, ChangeSet cs) {
        csGiveIndependence(serverPlayer, independent, Freedom.VICTORY, cs);
    }

    /**
     * Give independence.
     *
     * @param serverPlayer The REF {@code ServerPlayer} that is granting.
     * @param independent The newly independent {@code Player}.
     * @param how How it came to this.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csGiveIndependence(ServerPlayer serverPlayer,
                                    Player independent, Freedom how,
                                    ChangeSet cs) {
        final boolean defeated = how == Freedom.VICTORY;
        independent.setWar(null);
        serverPlayer.csChangeStance(Stance.PEACE, independent, true, cs);
        independent.changePlayerType(PlayerType.INDEPENDENT);
        csEndForeignWar(serverPlayer, cs);
        // The peace binds the crown's loyal colonies as well.
        for (Player sub : serverPlayer.getColonialSubjects()) {
            if (sub.atWarWith(independent)) {
                ((ServerPlayer)sub).csChangeStance(Stance.PEACE, independent, true, cs);
            }
        }
        Game game = getGame();
        Turn turn = game.getTurn();
        independent.setTax(0);
        independent.reinitialiseMarket();
        ((ServerPlayer)independent).ensureWorldMarket(random);
        HistoryEvent h = new HistoryEvent(turn,
            HistoryEvent.HistoryEventType.INDEPENDENCE, independent);

        // The score for actual independence is actually a percentage
        // bonus depending on how many other nations are independent.
        // If we ever go for a more complex scoring algorithm it might
        // be better to replace the score int with a Modifier, but for
        // now we just set the score value to the number of
        // independent players other than the one we are granting
        // here, and generate the bonus with a special case in
        // ServerPlayer.updateScore().
        int n = count(game.getLiveEuropeanPlayers(independent),
                      p -> p.getPlayerType() == PlayerType.INDEPENDENT && !p.isIndependentAtStart());
        h.setScore(n);
        cs.addGlobalHistory(game, h);
        if (how != Freedom.GIFT) {
            cs.addMessage(independent,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 (defeated) ? "giveIndependence.announce"
                                     : "giveIndependence.peace", independent)
                    .addStringTemplate("%ref%", serverPlayer.getNationLabel()));
        }

        // Who surrenders?
        final Predicate<Unit> surrenderPred = u -> //-vis(both)
            (defeated && u.hasTile() && !u.isNaval() && !u.isOnCarrier()
                && (!u.hasAbility(Ability.REF_UNIT)
                    || u.hasAbility(Ability.CAN_BE_SURRENDERED))
                && serverPlayer.csChangeOwner(u, independent,
                    UnitChangeType.CAPTURE, null, cs));
        List<Unit> surrenderUnits
            = transform(serverPlayer.getUnits(), surrenderPred);
        for (Unit u : surrenderUnits) {
            u.setMovesLeft(0);
            u.setState(Unit.UnitState.ACTIVE);
            cs.add(See.perhaps().always(serverPlayer), u.getTile());
        }
        if (!surrenderUnits.isEmpty()) {
            cs.addMessage(independent,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "giveIndependence.unitsAcquired", independent)
                    .addStringTemplate("%units%",
                         unitTemplate(", ", surrenderUnits)));
            independent.invalidateCanSeeTiles();//+vis(independent)
            serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        }

        // Update player type.  Again, a pity to have to do a whole
        // player update, but a partial update works for other players.
        cs.addPartial(See.all().except(independent), independent,
            "playerType", String.valueOf(independent.getPlayerType()));
        if (how != Freedom.GIFT) {
            cs.addGlobalMessage(game, independent,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 (defeated) ? "giveIndependence.otherAnnounce"
                                     : "giveIndependence.otherPeace", independent)
                    .addStringTemplate("%nation%", independent.getNationLabel())
                    .addStringTemplate("%ref%", serverPlayer.getNationLabel()));
        }
        cs.add(See.only(independent), independent);

        // Reveal the map on independence.
        cs.add(See.only(independent),
               ((ServerPlayer)independent).exploreMap(true));
    }

    private StringTemplate unitTemplate(String base, List<Unit> units) {
        StringTemplate template = StringTemplate.label(base);
        for (Unit u : units) {
            template.addStringTemplate(u.getLabel(Unit.UnitLabelType.PLAIN));
        }
        return template;
    }

    /**
     * Resolves a tax raise.
     *
     * @param serverPlayer The {@code ServerPlayer} whose tax is rising.
     * @param taxRaise The amount of tax raise.
     * @param goods The {@code Goods} for a goods party.
     * @param result Whether the tax was accepted or not.
    private void raiseTax(ServerPlayer serverPlayer, int taxRaise, Goods goods,
                          boolean result) {
        ChangeSet cs = new ChangeSet();
        serverPlayer.csRaiseTax(taxRaise, goods, result, cs);
        getGame().sendTo(serverPlayer, cs);
    }
     */

    /**
     * Performs a monarch action.
     *
     * Note that CHANGE_LATE is used so that these actions follow
     * setting the current player, so that it is the players turn when
     * they respond to a monarch action.
     *
     * @param serverPlayer The {@code ServerPlayer} being acted upon.
     * @param action The monarch action.
     * @param cs A {@code ChangeSet} to update.
     */
    /** A European treaty applies to the sovereigns and their still-loyal colonies. */
    public void csEuropeanStance(ServerPlayer first, ServerPlayer second, Stance stance, ChangeSet cs) {
        if (first == second || !first.isEuropean() || !second.isEuropean()
                || stance == Stance.UNCONTACTED) throw new IllegalArgumentException("Invalid European treaty");
        List<Player> left = new ArrayList<>();
        List<Player> right = new ArrayList<>();
        left.add(first); right.add(second);
        if (first.isMetropole()) left.addAll(first.getColonialSubjects());
        if (second.isMetropole()) right.addAll(second.getColonialSubjects());
        for (Player a : left) for (Player b : right) {
            ((ServerPlayer)a).csChangeStance(stance, b, true, false, cs);
        }
    }

    private void csCrownStance(ServerPlayer colony, Player other, Stance stance, ChangeSet cs) {
        Player mother = colony.getMotherCountry();
        Player otherSovereign = other.isColonial() ? other.getMotherCountry() : other;
        if (mother != null && otherSovereign != null && mother != otherSovereign) {
            csEuropeanStance((ServerPlayer)mother, (ServerPlayer)otherSovereign, stance, cs);
        } else {
            colony.csChangeStance(stance, other, true, cs);
        }
    }

    /**
     * A crown's declaration of war or peace binds all its colonies
     * (csEuropeanStance); announce it to the sister colonies of the
     * colony the monarch acted through as well.
     *
     * @param serverPlayer The colony the monarch acted through.
     * @param action The informational monarch action.
     * @param template The announcement.
     * @param monarchKey The monarch portrait key.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAnnounceToSisters(ServerPlayer serverPlayer, MonarchAction action,
                                     StringTemplate template, String monarchKey,
                                     ChangeSet cs) {
        final Player mother = serverPlayer.getMotherCountry();
        if (mother == null) return;
        for (Player p : mother.getColonialSubjects()) {
            if (p == serverPlayer || !Player.areSiblingStates(serverPlayer, p)) continue;
            cs.add(See.only(p), new MonarchActionMessage(action, template, monarchKey));
        }
    }

    /** The number of turns between the additions to a crown's army. */
    private static final int MUSTER_TURNS = 10;

    /**
     * In peace a crown saves the price of one unit for every eight in its
     * army, to replace its losses in war.
     */
    private static final int WAR_CHEST_SHARE = 8;

    /**
     * Let a crown spend its treasury on its Expeditionary Force.
     *
     * Every crown has its own treasury (the gold of the mother country),
     * filled by its own means and by what its own colonies pay: taxes,
     * the share and freight of treasure trains, arrears and the price of
     * royal mercenaries.
     *
     * @param mother The mother country.
     * @param monarch The {@code Monarch} of one of its colonies.
     * @param limit The maximum number of units to buy.
     * @return The units bought, not merged.
     */
    private List<AbstractUnit> musterArmy(Player mother, Monarch monarch,
                                          int limit) {
        final List<AbstractUnit> bought = new ArrayList<>();
        final int price = Math.max(1, getGame().getSpecification()
            .getInteger(GameOptions.REF_UNIT_PRICE));
        while (bought.size() < limit) {
            final int army = sum(mother.getMilitaryReserve().getUnitList(),
                                 AbstractUnit::getNumber);
            final int chest = price * (army / WAR_CHEST_SHARE);
            if (!mother.checkGold(price + chest)) break;
            AbstractUnit au = monarch.addToREF(random);
            if (au == null) break;
            mother.modifyGold(-price);
            bought.add(au);
        }
        return bought;
    }

    /**
     * At the start of a turn, the crowns receive their own income, and
     * every ten turns spend their treasury, on at most one unit for each
     * turn passed.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    public void csRoyalArmies(ChangeSet cs) {
        final Game game = getGame();
        final int income = Monarch.getArmyIncome(game.getSpecification(),
                                                 game.getTurn().getYear());
        for (Player mother : game.getLiveEuropeanPlayerList()) {
            if (!mother.isMetropole()) continue;
            List<Player> subjects = transform(mother.getColonialSubjects(),
                p -> p.getMonarch() != null);
            // In war all gold goes to the war, see csWarsOfIndependence.
            final boolean atWar = !mother.getRebels().isEmpty();
            if (subjects.isEmpty() && !atWar) continue;
            mother.modifyGold(income);
            if (atWar) continue;
            if (game.getTurn().getNumber() % MUSTER_TURNS != 0) continue;
            List<AbstractUnit> bought = musterArmy(mother,
                subjects.get(0).getMonarch(), MUSTER_TURNS);
            if (bought.isEmpty()) continue;
            for (Player p : subjects) csAnnounceArmy((ServerPlayer)p, bought, cs);
        }
        csWarsOfIndependence(cs);
    }

    /**
     * See how the Wars of Independence stand.  A crown that has lost too
     * much makes peace, and a rebellion that has lost too much collapses.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    private void csWarsOfIndependence(ChangeSet cs) {
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        final int turn = game.getTurn().getNumber();
        for (Player p : game.getLiveEuropeanPlayerList()) {
            final List<Player> rebels = p.getRebels();
            if (!p.isMetropole() || rebels.isEmpty()
                || !p.isExpeditionMobilized()) continue;
            final ServerPlayer mother = (ServerPlayer)p;
            for (Player rebel : rebels) updateWar(mother, rebel, spec, turn);
            for (Player r : rebels) {
                final ServerPlayer rebel = (ServerPlayer)r;
                final WarStatus war = rebel.getWar();
                if (war.isWon()) {
                    logger.info("Homeland " + mother.getSuffix()
                        + " makes peace with " + rebel.getSuffix() + ": " + war);
                    csReturnColonies(rebel, mother, cs);
                    csGiveIndependence(mother, rebel, Freedom.PEACE, cs);
                    rebel.invalidateCanSeeTiles();//+vis(rebel)
                    mother.invalidateCanSeeTiles();//+vis(mother)
                } else if (war.isLost() && rebel.isAI()) {
                    logger.info("Rebellion of " + rebel.getSuffix()
                        + " collapses: " + war);
                    csRevertRebellion(rebel, mother, cs);
                } else {
                    cs.addPartial(See.only(rebel), rebel,
                                  "warStatus", rebel.getWarStatus());
                }
            }
            if (mother.getRebels().isEmpty()) csStandDown(mother, cs);
        }
    }

    /**
     * A crown at war buys royal units in its home port and tells its
     * rebels.  Its own ships take them to America.
     *
     * @param mother The mother country.
     * @param units The units to buy.
     * @return True if they are bought.
     */
    public boolean buyRoyalUnits(ServerPlayer mother, List<AbstractUnit> units) {
        final Specification spec = getGame().getSpecification();
        final List<Player> rebels = mother.getRebels();
        final int price = sum(units, mother::getRoyalPrice);
        if (units.isEmpty() || rebels.isEmpty() || price <= 0
            || !mother.checkGold(price)) return false;

        mother.modifyGold(-price);
        mother.createUnits(units, mother.getEurope(), random);//-vis: safe!map
        final Force force = new Force(spec, units, null);
        mother.setExpeditionStrength(mother.getExpeditionStrength()
            + (int)Math.round(force.calculateStrength(false)));
        logger.info("Homeland " + mother.getSuffix() + " buys " + units
            + " for " + price);
        final ChangeSet cs = new ChangeSet();
        for (Player rebel : rebels) {
            if (rebel.getWar() != null) {
                rebel.getWar().set(WarStatus.Field.REINFORCED,
                                   getGame().getTurn().getNumber());
            }
            cs.addMessage(rebel,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "model.player.royalReinforcements", rebel)
                    .addStringTemplate("%nation%", mother.getNationLabel())
                    .addStringTemplate("%units%",
                        AbstractUnit.getListLabel(", ", force.getUnitList())));
        }
        getGame().sendToAll(cs);
        return true;
    }

    /**
     * Calculate how a War of Independence stands.
     *
     * @param mother The mother country.
     * @param rebel The rebel {@code Player}.
     * @param spec The {@code Specification} to query.
     * @param turn The number of the current turn.
     */
    private void updateWar(Player mother, Player rebel, Specification spec,
                           int turn) {
        WarStatus war = rebel.getWar();
        if (war == null) rebel.setWar(war = new WarStatus(turn));

        // What is left of the army?
        final Set<UnitType> refTypes = transform(
            spec.getUnitList(GameOptions.REF_FORCE), alwaysTrue(),
            au -> au.getType(spec), java.util.stream.Collectors.toSet());
        final int strength = (int)Math.round(sumDouble(mother.getUnits(),
            u -> !u.isNaval() && isRoyalForce(u, refTypes),
            u -> new AbstractUnit(u.getType(), u.getRole().getId(), 1)
                .getOffence(spec)));
        // Captured guns can make up for losses.  Older games did not
        // record the strength.
        if (mother.getExpeditionStrength() < strength) {
            mother.setExpeditionStrength(strength);
        }
        war.set(WarStatus.Field.LOST, 100
            - 100 * strength / Math.max(1, mother.getExpeditionStrength()));

        // Who holds the people of the colonies?
        int occupied = 0;
        List<Player> crown = new ArrayList<>(mother.getColonialSubjects());
        crown.add(mother);
        for (Player p : crown) {
            for (Colony c : p.getColonyList()) {
                if (rebel.getId().equals(mother.getColonyOrigin(c))) {
                    occupied += Math.max(1, c.getUnitCount());
                }
            }
        }
        final int free = sum(rebel.getColonies(),
                             c -> Math.max(1, c.getUnitCount()));
        war.set(WarStatus.Field.OCCUPIED,
                100 * occupied / Math.max(1, occupied + free));

        war.set(WarStatus.Field.TURNS, turn - war.get(WarStatus.Field.START));
        war.set(WarStatus.Field.REBELS, rebel.getSoL());
        final AbstractUnit regular = mother.getRoyalUnit(false, false);
        war.set(WarStatus.Field.CHEST, (regular == null) ? 0
            : Math.max(0, mother.getGold())
                / Math.max(1, mother.getRoyalPrice(regular)));
        // The bells are set far below zero when the intervention lands.
        war.set(WarStatus.Field.BELLS,
                Math.max(-1, rebel.getInterventionBells()));
        war.update(spec);
    }

    /**
     * Respond to the question whether to submit to the crown.
     *
     * @param serverPlayer The {@code ServerPlayer} whose rebellion collapses.
     * @param submit True to submit, false to fight on.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet rebellionCollapse(ServerPlayer serverPlayer,
                                       boolean submit) {
        final ServerPlayer mother = (ServerPlayer)serverPlayer.getMotherCountry();
        final WarStatus war = serverPlayer.getWar();
        if (mother == null || war == null || !war.isLost()
            || getGame().getCurrentPlayer() != serverPlayer) {
            return serverPlayer.clientError("The rebellion does not collapse.");
        }
        final ChangeSet cs = new ChangeSet();
        if (submit) {
            csRevertRebellion(serverPlayer, mother, cs);
            if (mother.getRebels().isEmpty()) csStandDown(mother, cs);
            getGame().sendToOthers(serverPlayer, cs);
        }
        return cs;
    }

    /**
     * Tell a colony that its crown has enlarged the Expeditionary Force.
     *
     * @param serverPlayer The colony to tell.
     * @param units The units added.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAnnounceArmy(ServerPlayer serverPlayer,
                                List<AbstractUnit> units, ChangeSet cs) {
        final Specification spec = getGame().getSpecification();
        final MonarchAction action = MonarchAction.ADD_TO_REF;
        final List<AbstractUnit> merged = new Force(spec, units, null).getUnitList();
        final AbstractUnit au = merged.get(0);
        StringTemplate template = (merged.size() == 1)
            ? StringTemplate.template(action.getTextKey())
                .addAmount("%number%", au.getNumber())
                .addNamed("%unit%", au.getType(spec))
            : StringTemplate.template("model.monarch.action.addToRef.list")
                .addStringTemplate("%units%", AbstractUnit.getListLabel(", ", merged));
        cs.add(See.only(serverPlayer), serverPlayer.getMonarch());
        if (serverPlayer.getMotherCountry() != null)
            cs.add(See.only(serverPlayer), serverPlayer.getMotherCountry());
        cs.add(See.only(serverPlayer), new MonarchActionMessage(action,
                template, serverPlayer.getSovereignCultureId()));
    }

    private void csMonarchAction(final ServerPlayer serverPlayer,
                                 MonarchAction action, ChangeSet cs) {
        final Monarch monarch = serverPlayer.getMonarch();
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        boolean valid = monarch.actionIsValid(action);
        if (!valid) return;
        String messageId = action.getTextKey();
        StringTemplate template;
        MonarchActionMessage message;
        // The portrait is that of the sovereign's crown.
        String monarchKey = serverPlayer.getSovereignCultureId();

        switch (action) {
        case NO_ACTION:
            break;
        case RAISE_TAX_WAR: case RAISE_TAX_ACT:
            final int taxRaise = monarch.raiseTax(random);
            final Goods goods = serverPlayer.getMostValuableGoods();
            if (goods == null) {
                logger.finest("Ignoring tax raise, no goods to boycott.");
                break;
            }
            template = StringTemplate.template(messageId)
                .addStringTemplate("%goods%", goods.getType().getLabel())
                .addAmount("%amount%", taxRaise);
            if (action == MonarchAction.RAISE_TAX_WAR) {
                template = template.add("%nation%",
                    Nation.getRandomNonPlayerNationNameKey(game, random));
            } else if (action == MonarchAction.RAISE_TAX_ACT) {
                template = template.addAmount("%number%",
                    randomInt(logger, "Tax act goods", random, 6))
                    .addName("%newWorld%", serverPlayer.getNewLandName());
            }
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, template, monarchKey)
                       .setTax(taxRaise));
            new MonarchSession(serverPlayer, action, taxRaise, goods).register();
            break;
        case LOWER_TAX_WAR: case LOWER_TAX_OTHER:
            int oldTax = serverPlayer.getTax();
            int taxLower = monarch.lowerTax(random);
            serverPlayer.csSetTax(taxLower, cs);
            template = StringTemplate.template(messageId)
                .addAmount("%difference%", oldTax - taxLower)
                .addAmount("%newTax%", taxLower);
            if (action == MonarchAction.LOWER_TAX_WAR) {
                template = template.add("%nation%",
                    Nation.getRandomNonPlayerNationNameKey(game, random));
            } else {
                template = template.addAmount("%number%",
                    randomInt(logger, "Lower tax reason", random, 5));
            }
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, template, monarchKey));
            break;
        case WAIVE_TAX:
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action,
                       StringTemplate.template(messageId), monarchKey));
            break;
        case ADD_TO_REF: // Only by debug command, see csMusterArmy
            AbstractUnit refAddition = monarch.addToREF(random);
            if (refAddition == null) break;
            csAnnounceArmy(serverPlayer, Collections.singletonList(refAddition), cs);
            break;
        case DECLARE_PEACE:
            List<Player> friends = monarch.collectPotentialFriends();
            if (friends.isEmpty()) break;
            Player friend = getRandomMember(logger, "Choose friend",
                                            friends, random);
            csCrownStance(serverPlayer, friend, Stance.PEACE, cs);
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, StringTemplate
                       .template(messageId)
                       .addStringTemplate("%nation%", friend.getNationLabel()),
                       monarchKey));
            csAnnounceToSisters(serverPlayer, action, StringTemplate
                .template(messageId)
                .addStringTemplate("%nation%", friend.getNationLabel()),
                monarchKey, cs);
            break;
        case DECLARE_WAR:
            List<Player> enemies = monarch.collectPotentialEnemies();
            if (enemies.isEmpty()) break;
            Player enemy = getRandomMember(logger, "Choose enemy",
                                           enemies, random);
            List<AbstractUnit> warSupport
                = monarch.getWarSupport(enemy, random);
            int warGold = 0;
            if (!warSupport.isEmpty()) {
                serverPlayer.createUnits(warSupport,
                    serverPlayer.getEurope(), random);//-vis: safe, Europe
                cs.add(See.only(serverPlayer), serverPlayer.getEurope());
                warGold = spec.getInteger(GameOptions.WAR_SUPPORT_GOLD);
                warGold += (warGold/10) * (randomInt(logger, "War support gold",
                                                     random, 5) - 2);
                serverPlayer.modifyGold(warGold);
                cs.addPartial(See.only(serverPlayer), serverPlayer,
                    "gold", String.valueOf(serverPlayer.getGold()),
                    "score", String.valueOf(serverPlayer.getScore()));
                logger.fine("War support v " + enemy.getNation().getSuffix()
                    + " " + warGold + " gold + " + Messages.message(AbstractUnit
                        .getListLabel(", ", warSupport)));
            }
            csCrownStance(serverPlayer, enemy, Stance.WAR, cs);
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, StringTemplate
                       .template((warSupport.isEmpty()) ? messageId
                           : "model.monarch.action.declareWarSupported.text")
                       .addStringTemplate("%nation%", enemy.getNationLabel())
                       .addStringTemplate("%force%",
                           AbstractUnit.getListLabel(", ", warSupport))
                       .addAmount("%gold%", warGold),
                       monarchKey));
            // The war support goes to the colony the crown chose; every
            // colony of the crown is told of the war.
            csAnnounceToSisters(serverPlayer, action, StringTemplate
                .template(messageId)
                .addStringTemplate("%nation%", enemy.getNationLabel()),
                monarchKey, cs);
            break;
        case SUPPORT_LAND: case SUPPORT_SEA:
            boolean sea = action == MonarchAction.SUPPORT_SEA;
            List<AbstractUnit> support = monarch.getSupport(random, sea);
            if (support.isEmpty()) break;
            serverPlayer.createUnits(support,
                serverPlayer.getEurope(), random);//-vis: safe, Europe
            cs.add(See.only(serverPlayer), serverPlayer.getEurope());
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, StringTemplate
                       .template(messageId)
                       .addStringTemplate("%addition%",
                           AbstractUnit.getListLabel(", ", support)),
                       monarchKey));
            break;
        case MONARCH_MERCENARIES:
            final List<AbstractUnit> mercenaries = new ArrayList<>();
            final int mercPrice = monarch.loadMercenaries(random, mercenaries);
            if (mercPrice <= 0) break;
            cs.add(See.only(serverPlayer),
                   new MonarchActionMessage(action, StringTemplate
                       .template(messageId)
                       .addAmount("%gold%", mercPrice)
                       .addStringTemplate("%mercenaries%",
                           AbstractUnit.getListLabel(", ", mercenaries)),
                       monarchKey));
            new MonarchSession(serverPlayer, action, mercenaries, mercPrice).register();
            break;
        case HESSIAN_MERCENARIES:
            final List<AbstractUnit> hessians = new ArrayList<>();
            final int hessianPrice = monarch.loadMercenaries(random, hessians);
            if (hessianPrice <= 0) break;
            serverPlayer.csMercenaries(hessianPrice, hessians, action,
                                       random, cs);
            break;
        case DISPLEASURE: default:
            logger.warning("Bogus action: " + action);
            break;
        }
    }


    // Routines that follow implement the controller response to
    // messages.  The convention is to return a change set back to the
    // invoking message handler, but handle changes for other players
    // directly here.


    /**
     * Abandon a settlement.
     *
     * @param serverPlayer The {@code ServerPlayer} that is abandoning.
     * @param settlement The {@code Settlement} to abandon.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet abandonSettlement(ServerPlayer serverPlayer,
                                       Settlement settlement) {
        ChangeSet cs = new ChangeSet();

        // Drop trade routes and create history event before disposing.
        if (settlement instanceof Colony) {
            serverPlayer.csLoseLocation(settlement, cs);
            cs.addHistory(serverPlayer,
                new HistoryEvent(getGame().getTurn(),
                    HistoryEvent.HistoryEventType.ABANDON_COLONY, serverPlayer)
                    .addName("%colony%", settlement.getName()));
        }

        // A settlement with a wall (any level) leaves a small fort
        // behind (2026-12-13); without a wall it is simply abandoned.
        final Building wall = (settlement instanceof Colony)
            ? ((Colony)settlement).getStockade() : null;
        final Tile tile = settlement.getTile();
        final String name = settlement.getName();

        // Comprehensive dispose.
        serverPlayer.csDisposeSettlement(settlement, cs);//+vis

        if (wall != null) {
            serverPlayer.csPlaceFort(tile, name, Fort.SMALL,
                "model.fort.fromSettlement", cs);
        }

        // FIXME: Player.settlements is still being fixed on the client side.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Ask about learning a skill at a native settlement.
     *
     * @param serverPlayer The {@code ServerPlayer} that is learning.
     * @param unit The {@code Unit} that is learning.
     * @param is The {@code IndianSettlement} to learn from.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet askLearnSkill(ServerPlayer serverPlayer, ServerUnit unit,
                                   IndianSettlement is) {
        ChangeSet cs = new ChangeSet();

        unit.csVisit(serverPlayer, is, 0, cs);
        Tile tile = is.getTile();
        tile.updateIndianSettlement(serverPlayer);
        cs.add(See.only(serverPlayer), tile);
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));

        // Do not update others, nothing to see yet.
        return cs;
    }


    /**
     * Assign a student to a teacher.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param student The student {@code Unit}.
     * @param teacher The teacher {@code Unit}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet assignTeacher(ServerPlayer serverPlayer, Unit student,
                                   Unit teacher) {
        Unit oldStudent = teacher.getStudent();
        Unit oldTeacher = student.getTeacher();

        // Only update units that changed their teaching situation.
        ChangeSet cs = new ChangeSet();
        if (oldTeacher != null) {
            oldTeacher.setStudent(null);
            cs.add(See.only(serverPlayer), oldTeacher);
        }
        if (oldStudent != null) {
            oldStudent.setTeacher(null);
            cs.add(See.only(serverPlayer), oldStudent);
        }
        teacher.setStudent(student);
        teacher.changeWorkType(null);
        student.setTeacher(teacher);
        cs.add(See.only(serverPlayer), student, teacher);
        return cs;
    }


    /**
     * Assign a trade route to a unit.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The unit {@code Unit} to assign to.
     * @param tradeRoute The {@code TradeRoute} to assign.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet assignTradeRoute(ServerPlayer serverPlayer, Unit unit,
                                      TradeRoute tradeRoute) {
        // If clearing a trade route and the unit is at sea, set
        // the destination to the next stop.  Otherwise just clear
        // the destination.
        TradeRouteStop stop;
        unit.setDestination((tradeRoute == null && unit.isAtSea()
                && (stop = unit.getStop()) != null) ? stop.getLocation()
            : null);
        unit.setTradeRoute(tradeRoute);
        if (tradeRoute != null) {
            List<TradeRouteStop> stops = tradeRoute.getStopList();
            int found = -1;
            for (int i = 0; i < stops.size(); i++) {
                if (Map.isSameLocation(unit.getLocation(),
                                       stops.get(i).getLocation())) {
                    found = i;
                    break;
                }
            }
            if (found < 0) found = 0;
            unit.setCurrentStop(found);
        }

        // Only visible to the player
        return new ChangeSet().add(See.only(serverPlayer), unit);
    }


    /**
     * Build a settlement.
     *
     * +til: Resolves many tile appearance changes.
     *
     * @param serverPlayer The {@code ServerPlayer} that is building.
     * @param unit The {@code Unit} that is building.
     * @param name The new settlement name.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet buildSettlement(ServerPlayer serverPlayer, Unit unit,
                                     String name) {
        return buildSettlement(serverPlayer, unit, name, null, new ChangeSet());
    }

    /**
     * Found a colony in a fort of our own (2026-12-13): the colony takes
     * the fort's name and land.  A large fort leaves it a stockade, a
     * small fort no wall.
     *
     * +til: Resolves many tile appearance changes.
     *
     * @param serverPlayer The {@code ServerPlayer} that is building.
     * @param unit The {@code Unit} that is building.
     * @param fort The {@code Fort} it stands in.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet buildSettlementInFort(ServerPlayer serverPlayer,
                                           Unit unit, Fort fort) {
        final Specification spec = getGame().getSpecification();
        final Tile tile = fort.getTile();
        final String name = fort.getName();
        // A step down, so it can not be exploited: a large fort leaves
        // a stockade, a small fort no wall.
        final BuildingType wall = (fort.isLarge())
            ? spec.getBuildingType("model.building.stockade") : null;
        ChangeSet cs = new ChangeSet();
        // Take the fort off the map; its land stays ours, unattached,
        // for the colony to claim.
        Set<Tile> owned = fort.getOwnedTiles();
        for (Tile t : owned) t.cacheUnseen();//+til
        tile.setSettlement(null);//-til
        serverPlayer.removeSettlement(fort);
        for (Tile t : owned) t.changeOwnership(serverPlayer, null);//-til
        cs.addRemove(See.perhaps().always(serverPlayer), tile, fort);
        fort.dispose();
        return buildSettlement(serverPlayer, unit, name, wall, cs);
    }

    /**
     * Build a settlement, with an optional wall from the start.
     *
     * @param serverPlayer The {@code ServerPlayer} that is building.
     * @param unit The {@code Unit} that is building.
     * @param name The new settlement name.
     * @param wall An optional stockade-type {@code BuildingType} the new
     *     colony has at once.
     * @param cs A {@code ChangeSet} to update.
     * @return The {@code ChangeSet}.
     */
    private ChangeSet buildSettlement(ServerPlayer serverPlayer, Unit unit,
                                      String name, BuildingType wall,
                                      ChangeSet cs) {
        final ServerGame game = getGame();
        final Specification spec = game.getSpecification();

        // Build settlement
        Tile tile = unit.getTile();
        Settlement settlement;
        if (Player.ASSIGN_SETTLEMENT_NAME.equals(name)) {
            name = serverPlayer.getSettlementName(random);
        }
        if (serverPlayer.isEuropean()) {
            for (Player p : serverPlayer.getBorderTrouble(tile)) {
                serverPlayer.csBreakBorder(p, cs);
            }
            StringTemplate nation = serverPlayer.getNationLabel();
            settlement = new ServerColony(game, serverPlayer, name, tile);
            for (Tile t : tile.getSurroundingTiles(settlement.getRadius())) {
                t.cacheUnseen();//+til
            }
            Set<Tile> visible = settlement.getVisibleTileSet();
            
            // Check new sightings before placing the settlement
            cs.add(See.only(serverPlayer),
                   serverPlayer.collectNewTiles(visible));
            // Coronado
            for (Player sp : transform(game.getConnectedPlayers(serverPlayer),
                                       coronadoPred)) {
                cs.add(See.only(sp), ((ServerPlayer)sp).watchSettlement(settlement));//-vis(sp)
                sp.invalidateCanSeeTiles();//+vis(sp)
                cs.addMessage(sp,
                    new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                     "buildColony.others", settlement)
                        .addStringTemplate("%nation%", nation)
                        .addStringTemplate("%colony%",
                            settlement.getLocationLabelFor(sp))
                        .addStringTemplate("%region%",
                            tile.getRegion().getLabel()));
            }

            // Place settlement
            serverPlayer.addSettlement(settlement);
            // A new colony always claims the free tiles around it.
            settlement.placeSettlement(true);//-vis(serverPlayer,?),-til
            // Founded in a fort: the wall is there already.
            if (wall != null) {
                Colony colony = (Colony)settlement;
                Building old = colony.getStockade();
                if (old == null) {
                    colony.addBuilding(new ServerBuilding(game, colony, wall));
                } else if (old.getType() != wall) {
                    old.upgrade();
                }
            }
            cs.addHistory(serverPlayer, new HistoryEvent(game.getTurn(),
                    HistoryEvent.HistoryEventType.FOUND_COLONY, serverPlayer)
                .addName("%colony%", settlement.getName()));
            // The name is used up for every player, also once the colony is gone.
            if (game.addUsedSettlementName(settlement.getName())) {
                cs.addPartial(See.all(), game, "usedSettlementNames",
                              game.getUsedSettlementNames());
            }
            // The first settlement: an event screen.
            if (serverPlayer.getColonyList().size() == 1) {
                serverPlayer.csShowEvent("firstSettlement",
                                         settlement.getName(), cs);
            }

            // Remove equipment from founder in case role confuses
            // placement.
            settlement.equipForRole(unit, spec.getDefaultRole(), 0);
        } else {
            NativePlay.csFound(serverPlayer, unit, name, random, cs);
            getGame().sendToOthers(serverPlayer, cs);
            return cs;
        }

        // Join the settlement.
        unit.setLocation(settlement);//-vis(serverPlayer),-til
        unit.setMovesLeft(0);

        // Update with settlement tile, and newly owned tiles.
        cs.add(See.perhaps(), settlement.getOwnedTiles());
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)

        // Others can see tile changes.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Buy goods in Europe.
     *
     * @param serverPlayer The {@code ServerPlayer} that is buying.
     * @param type The {@code GoodsType} to buy.
     * @param amount The amount of goods to buy.
     * @param carrier The {@code Unit} to carry the goods.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    private ChangeSet buyGoods(ServerPlayer serverPlayer, GoodsType type,
                               int amount, Unit carrier) {
        if (!serverPlayer.canTrade(type, Access.EUROPE)) {
            return serverPlayer.clientError("Can not trade boycotted goods");
        }

        ChangeSet cs = new ChangeSet();
        GoodsContainer container = carrier.getGoodsContainer();
        container.saveState();
        int gold = serverPlayer.getGold();
        int buyAmount = serverPlayer.buyInEurope(random, container, type, amount);
        if (buyAmount < 0) {
            return serverPlayer.clientError("Player " + serverPlayer.getName()
                + " tried to buy " + amount + " " + type.getSuffix());
        }
        serverPlayer.propagateToEuropeanMarkets(type, -buyAmount, random);
        serverPlayer.csFlushMarket(type, cs);
        carrier.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), serverPlayer,
            "gold", String.valueOf(serverPlayer.getGold()));
        cs.add(See.only(serverPlayer), carrier);
        logger.finest(carrier + " bought " + amount + "(" + buyAmount + ")"
            + " " + type.getSuffix()
            + " in Europe for " + (serverPlayer.getGold() - gold));
        // Action occurs in Europe, nothing is visible to other players.
        return cs;
    }


    /**
     * Cash in a treasure train.
     *
     * @param serverPlayer The {@code ServerPlayer} that is cashing in.
     * @param unit The treasure train {@code Unit} to cash in.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet cashInTreasureTrain(ServerPlayer serverPlayer, Unit unit) {
        final ServerGame game = getGame();
        ChangeSet cs = new ChangeSet();

        // Work out the cash in amount and the message to send.
        int fullAmount = unit.getTreasureAmount();
        int cashInAmount;
        String messageId;
        if (serverPlayer.getPlayerType() == PlayerType.COLONIAL) {
            // Charge transport fee and apply tax
            cashInAmount = (fullAmount - unit.getTransportFee())
                * (100 - serverPlayer.getTax()) / 100;
            serverPlayer.payCrown(fullAmount - cashInAmount);
            messageId = "cashInTreasureTrain.colonial";
        } else {
            // No fee possible, no tax applies.
            cashInAmount = fullAmount;
            messageId = "cashInTreasureTrain.independent";
        }

        serverPlayer.modifyGold(cashInAmount);
        cs.addPartial(See.only(serverPlayer), serverPlayer,
            "gold", String.valueOf(serverPlayer.getGold()),
            "score", String.valueOf(serverPlayer.getScore()));
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             messageId, serverPlayer, unit)
                .addAmount("%amount%", fullAmount)
                .addAmount("%cashInAmount%", cashInAmount));
        messageId = (serverPlayer.isRebel()
                     || serverPlayer.getPlayerType() == PlayerType.INDEPENDENT)
            ? "cashInTreasureTrain.otherIndependent"
            : "cashInTreasureTrain.otherColonial";
        cs.addGlobalMessage(game, serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             messageId, serverPlayer)
                .addAmount("%amount%", fullAmount)
                .addStringTemplate("%nation%", serverPlayer.getNationLabel()));

        // Dispose of the unit, only visible to the owner.
        cs.add(See.only(serverPlayer), (FreeColGameObject)unit.getLocation());
        ((ServerUnit)unit).csRemove(See.only(serverPlayer),
            null, cs);//-vis: safe in colony

        // Others can see the cash in message.
        game.sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Change a units state.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to change the state of.
     * @param state The new {@code UnitState}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet changeState(ServerPlayer serverPlayer, Unit unit,
                                 UnitState state) {
        ChangeSet cs = new ChangeSet();

        Tile tile = unit.getTile();
        boolean tileDirty = tile != null && tile.getIndianSettlement() != null;
        if (state == UnitState.FORTIFYING && tile != null) {
            ServerColony colony = (tile.getOwningSettlement() instanceof Colony)
                ? (ServerColony) tile.getOwningSettlement()
                : null;
            Player owner = (colony == null) ? null : colony.getOwner();
            if (owner != null
                && owner != unit.getOwner()
                && serverPlayer.getStance(owner) != Stance.ALLIANCE
                && serverPlayer.getStance(owner) != Stance.PEACE) {
                if (colony.isTileInUse(tile)) {
                    colony.csEvictUsers(unit, cs);
                }
                if (serverPlayer.getStance(owner) == Stance.WAR) {
                    tile.changeOwnership(null, null); // Clear owner if at war
                    tileDirty = true;
                }
            }
        }

        unit.setState(state);
        if (tileDirty) {
            cs.add(See.perhaps(), tile);
        } else {
            cs.add(See.perhaps(), (FreeColGameObject)unit.getLocation());
        }

        // Others might be able to see the unit.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Change improvement work type.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to change the work type of.
     * @param type The new {@code TileImprovementType} to produce.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet changeWorkImprovementType(ServerPlayer serverPlayer,
                                               Unit unit,
                                               TileImprovementType type) {
        Tile tile = unit.getTile();
        TileImprovement improvement = tile.getTileImprovement(type);
        if (improvement == null) { // Create the new improvement.
            tile.cacheUnseen();//+til
            improvement = new TileImprovement(getGame(), tile, type, null);
            tile.add(improvement);//-til
        }

        unit.setWorkImprovement(improvement);
        unit.setState(UnitState.IMPROVING);

        // Others can see the work begin.
        ChangeSet cs = new ChangeSet();
        cs.add(See.perhaps().always(serverPlayer), tile);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Change work type.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to change the work type of.
     * @param type The new {@code GoodsType} to produce.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet changeWorkType(ServerPlayer serverPlayer, Unit unit,
                                    GoodsType type) {
        if (unit.getWorkType() != type) {
            unit.setExperience(0);
            unit.changeWorkType(type);
        }

        // Private update of the colony.
        return new ChangeSet().add(See.only(serverPlayer), unit.getColony());
    }


    /**
     * Chat.
     *
     * @param serverPlayer The {@code ServerPlayer} that is chatting.
     * @param message The chat message.
     * @param pri A privacy setting, currently a noop.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet chat(ServerPlayer serverPlayer, String message,
                          boolean pri) {
        getGame().sendToOthers(serverPlayer,
            ChangeSet.simpleChange(See.all().except(serverPlayer),
                new ChatMessage(serverPlayer, message, false)));
        return null;
    }


    /**
     * Choose a founding father.
     *
     * @param serverPlayer The {@code ServerPlayer} that is choosing.
     * @param ff A {@code FoundingFather} to select.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet chooseFoundingFather(ServerPlayer serverPlayer,
                                          FoundingFather ff) {
        final List<FoundingFather> offered = serverPlayer.getOfferedFathers();

        if (!serverPlayer.canRecruitFoundingFather()) {
            return serverPlayer.clientError("Player can not recruit fathers: "
                + serverPlayer.getId());
        } else if (!offered.contains(ff)) {
            return serverPlayer.clientError("Founding father not offered: "
                + ff.getId());
        }
        serverPlayer.updateCurrentFather(ff);
        return null;
    }


    /**
     * Claim land.
     *
     * @param serverPlayer The {@code ServerPlayer} claiming.
     * @param tile The {@code Tile} to claim.
     * @param settlement The {@code Settlement} to claim for.
     * @param price The price to pay for the land, which must agree
     *     with the owner valuation, unless negative which denotes stealing.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet claimLand(ServerPlayer serverPlayer, Tile tile,
                               Settlement settlement, int price) {
        final ServerGame sg = getGame();
        ChangeSet cs = new ChangeSet();
        final Player owner = tile.getOwner();
        if (owner != null && serverPlayer.hasBorderAgreement(owner)) {
            serverPlayer.csBreakBorder(owner, cs);
        }
        serverPlayer.csClaimLand(tile, settlement, price, cs);

        if (settlement != null && serverPlayer.isEuropean()) {
            // Define Coronado to make all colony-owned tiles visible
            for (Player sp : transform(sg.getConnectedPlayers(serverPlayer),
                                       coronadoPred)) {
                ((ServerPlayer)sp).exploreTile(tile);
                cs.add(See.only(sp), tile);
                sp.invalidateCanSeeTiles();//+vis(sp)
            }
        }

        // Others can see the tile.
        sg.sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Ask a native nation that somebody plays for land.  Nothing changes
     * before the answer.
     *
     * @param buyer The {@code ServerPlayer} that wants it.
     * @param tile The {@code Tile}.
     * @param settlement The {@code Settlement} it is for, if any.
     * @param price What is offered.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet askForLand(ServerPlayer buyer, Tile tile,
                                Settlement settlement, int price) {
        final ServerPlayer natives = (ServerPlayer)tile.getOwner();
        final Settlement near = tile.getOwningSettlement();
        final ChangeSet cs = new ChangeSet();
        final boolean asked = NativeQuestion.csAsk(natives, buyer,
            NativeQuestion.Kind.LAND, tile, tile,
            StringTemplate.template("nativeQuestion.land")
                .addStringTemplate("%nation%", buyer.getCountryLabel())
                .addStringTemplate("%land%", tile.getLabel())
                .addName("%settlement%", (near == null) ? "-" : near.getName())
                .addAmount("%amount%", price),
            (yes, result) -> {
                final boolean sold = yes && natives.owns(tile)
                    && buyer.checkGold(price)
                    && (settlement == null || !settlement.isDisposed());
                if (sold) {
                    if (buyer.hasBorderAgreement(natives)) {
                        buyer.csBreakBorder(natives, result);
                    }
                    buyer.csClaimLand(tile, settlement, price, result);//+til
                    result.addPartial(See.only(natives), natives,
                        "gold", String.valueOf(natives.getGold()));
                }
                csAnswered(buyer, "land", sold, natives, near, result);
            }, cs);
        if (asked && !buyer.isAI()) {
            csAnswered(buyer, "wait", true, natives, near, cs);
        }
        getGame().sendToOthers(buyer, cs);
        return cs;
    }

    /**
     * Ask a native nation that somebody plays for a warrior.
     *
     * @param serverPlayer The {@code ServerPlayer} that wants one.
     * @param unit The {@code Unit} that asks.
     * @param is The {@code IndianSettlement}.
     * @param kind The {@code NativeHire.Kind} of warrior.
     * @param price The usual price.
     * @param pay What is paid.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet askForWarrior(ServerPlayer serverPlayer, Unit unit,
                                   IndianSettlement is, NativeHire.Kind kind,
                                   int price, TradeTalk.Side pay) {
        final ServerPlayer natives = (ServerPlayer)is.getOwner();
        final Tile from = unit.getTile();
        final ChangeSet cs = new ChangeSet();
        if (NativeQuestion.csAsk(natives, serverPlayer,
                NativeQuestion.Kind.WARRIOR, is, is.getTile(),
                StringTemplate.template("nativeQuestion.warrior")
                    .addStringTemplate("%nation%", serverPlayer.getCountryLabel())
                    .addName("%settlement%", is.getName())
                    .addStringTemplate("%pay%", pay.getLabel()),
                (yes, result) -> {
                    final Colony supplier = (is.isDisposed()) ? null
                        : NativeHire.getSupplier(is, serverPlayer);
                    final boolean ret = yes && !is.isDisposed()
                        && !unit.isDisposed() && unit.getTile() == from
                        && NativeHire.hasSpare(is)
                        && pay.isWithin(new TradeTalk.Side((supplier == null)
                                ? java.util.Collections.<Goods>emptyList()
                                : supplier.getCompactGoodsList(),
                                serverPlayer.getGold()));
                    if (ret) {
                        result.merge(serverPlayer.csHireNative(unit, is, kind,
                                price, pay, supplier));
                        result.addPartial(See.only(natives), natives,
                            "gold", String.valueOf(natives.getGold()));
                    } else {
                        csAnswered(serverPlayer, "warrior", false, natives, is, result);
                    }
                }, cs)) csAnswered(serverPlayer, "wait", true, natives, is, cs);
        return cs;
    }

    /** Tell somebody what natives said to a question. */
    private static void csAnswered(ServerPlayer asker, String key, boolean yes,
                                   Player natives, Settlement settlement,
                                   ChangeSet cs) {
        if (asker.isAI()) return;
        cs.addMessage(asker,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "nativeQuestion.answer." + key + ((yes) ? "" : ".no"),
                             natives, natives.getNation())
                .addStringTemplate("%nation%", natives.getNationLabel())
                .addName("%settlement%", (settlement == null) ? "-"
                    : settlement.getName()));
    }

    /**
     * Clear the specialty of a unit.
     *
     * FIXME: why not clear speciality in the open?  You can disband!
     * If we implement this remember to fix the visibility.
     *
     * @param serverPlayer The owner of the unit.
     * @param unit The {@code Unit} to clear the speciality of.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet clearSpeciality(ServerPlayer serverPlayer, Unit unit) {
        UnitTypeChange uc = unit.getUnitChange(UnitChangeType.CLEAR_SKILL);
        if (uc == null) {
            return serverPlayer.clientError("Can not clear unit speciality: "
                + unit.getId());
        }

        // There can be some restrictions that may prevent the
        // clearing of the speciality.  AFAICT the only ATM is that a
        // teacher can not lose its speciality, but this will need to
        // be revisited if we invent a work location that requires a
        // particular unit type.
        if (unit.getStudent() != null) {
            return serverPlayer.clientError("Can not clear speciality of a teacher.");
        }

        // Valid, change type.
        unit.changeType(uc.to);//-vis: safe in colony

        // Update just the unit, others can not see it as this only happens
        // in-colony.
        return new ChangeSet().add(See.only(serverPlayer), unit);
    }


    /**
     * Combat.  Public for the test suite.
     *
     * @param attackerPlayer The {@code ServerPlayer} who is attacking.
     * @param attacker The {@code FreeColGameObject} that is attacking.
     * @param defender The {@code FreeColGameObject} that is defending.
     * @param crs A list of {@code CombatResult}s defining the result.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet combat(ServerPlayer attackerPlayer,
                            FreeColGameObject attacker,
                            FreeColGameObject defender,
                            List<CombatEffectType> crs) {
        ChangeSet cs = new ChangeSet();
        try {
            attackerPlayer.csCombat(attacker, defender, crs, random, cs);
        } catch (IllegalStateException e) {
            logger.log(Level.WARNING, "Combat FAIL", e);
            return attackerPlayer.clientError(e.getMessage());
        }
        getGame().sendToOthers(attackerPlayer, cs);
        return cs;
    }


    /**
     * Continue playing after winning.
     *
     * @param serverPlayer The {@code ServerPlayer} that plays on.
     * @return Null.
     */
    public ChangeSet continuePlaying(ServerPlayer serverPlayer) {
        final ServerGame game = getGame();
        if (!getFreeColServer().getSinglePlayer()) {
            logger.warning("Can not continue playing in multiplayer!");
        } else if (serverPlayer != game.checkForWinner()) {
            logger.warning("Can not continue playing, as "
                           + serverPlayer.getName()
                           + " has not won the game!");
        } else {
            final Specification spec = game.getSpecification();
            spec.setBoolean(GameOptions.VICTORY_DEFEAT_REF, false);
            spec.setBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS, false);
            spec.setBoolean(GameOptions.VICTORY_DEFEAT_HUMANS, false);
            logger.info("Disabled victory conditions, as "
                        + serverPlayer.getName()
                        + " has won, but is continuing to play.");
        }
        return null;
    }


    /**
     * Declare independence.
     *
     * @param serverPlayer The {@code ServerPlayer} that is declaring.
     * @param nationName The new name for the independent nation.
     * @param countryName The new name for its residents.
     * @return A {@code ChangeSet} containing the response.
     */
    public ChangeSet changeNationalIdentity(ServerPlayer player,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity, String catalog) {
        synchronized (getGame()) {
            String error = (player != null && player.isAI())
                ? "nationalIdentity.notAllowed"
                : validateIdentityRequest(player, identity, catalog);
            if (error != null) return player.clientError(StringTemplate.key(error));
            player.setNationalIdentity(identity);
            ChangeSet changes = new ChangeSet();
            changes.add(See.all(), player);
            getGame().sendToOthers(player, changes);
            return changes;
        }
    }

    private String validateIdentityRequest(ServerPlayer player,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity, String catalog) {
        if (player == null || player.getDead() || !getGame().getLivePlayerList().contains(player))
            return "nationalIdentity.notAllowed";
        if (!getGame().getSpecification().getHeraldryLibrary().fingerprint().equals(catalog))
            return "nationalIdentity.catalogMismatch";
        return identity.validate(player);
    }

    public ChangeSet declareIndependence(ServerPlayer player,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity, String catalog) {
        synchronized (getGame()) {
            String error = validateIdentityRequest(player, identity, catalog);
            if (error != null) return player.clientError(StringTemplate.key(error));
            if (player.checkDeclareIndependence() != null) return player.clientError("Declaration blocked");
            return declareIndependence(player, identity.nationName, identity.countryName, identity);
        }
    }

    public ChangeSet declareIndependence(final ServerPlayer serverPlayer,
                                         String nationName, String countryName) {
        return declareIndependence(serverPlayer, nationName, countryName, null);
    }

    private ChangeSet declareIndependence(final ServerPlayer serverPlayer,
            String nationName, String countryName,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity) {
        final ServerGame game = getGame();
        final Specification spec = game.getSpecification();
        ChangeSet cs = new ChangeSet();

        getFreeColServer().ensureEuropeanStates();

        if (isCrownHopeless(serverPlayer)) {
            csGrantIndependence(serverPlayer, nationName, countryName,
                                identity, cs);
            game.sendToOthers(serverPlayer, cs);
            return cs;
        }

        // Remember who owned which colony, so a failed rebellion can be
        // reverted.
        Player motherNow = serverPlayer.getMotherCountry();
        List<ServerPlayer> joining = new ArrayList<>();
        List<ServerPlayer> loyal = new ArrayList<>();
        List<Player> fighting = new ArrayList<>();
        if (motherNow != null) {
            fighting.addAll(motherNow.getRebels());
            for (Player sub : motherNow.getColonialSubjects()) {
                for (Colony c : sub.getColonyList()) motherNow.recordColonyOrigin(c, sub);
                // Sister states choose a side: those whose people could
                // declare themselves join the rebellion, the rest stay
                // loyal to the crown.  Nobody decides for a human player.
                if (sub == serverPlayer || !Player.areSiblingStates(serverPlayer, sub)) continue;
                if (sub.isAI() && sub.checkDeclareIndependence() == null) {
                    joining.add((ServerPlayer)sub);
                } else {
                    loyal.add((ServerPlayer)sub);
                }
            }
        }

        ServerPlayer refPlayer = csRebel(serverPlayer, nationName, countryName, identity, cs);
        for (ServerPlayer p : joining) {
            var own = p.getNationalIdentity();
            csRebel(p, own.nationName, own.countryName, null, cs);
        }
        cs.addPlayers(Collections.singletonList(refPlayer));

        // Fellow rebels are allies; loyal sister states fight them.
        List<ServerPlayer> rebels = new ArrayList<>();
        rebels.add(serverPlayer);
        rebels.addAll(joining);
        for (int i = 0; i < rebels.size(); i++) {
            for (int j = i + 1; j < rebels.size(); j++) {
                rebels.get(i).csChangeStance(Stance.ALLIANCE, rebels.get(j), true, cs);
            }
            for (ServerPlayer l : loyal) l.csChangeStance(Stance.WAR, rebels.get(i), true, cs);
            // Until now we fought the earlier rebels for the crown.
            for (Player p : fighting) {
                rebels.get(i).csChangeStance(Stance.ALLIANCE, p, true, cs);
            }
        }
        for (ServerPlayer p : joining) {
            cs.addGlobalMessage(game, null,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "declareIndependence.sisterJoins", p)
                    .addStringTemplate("%nation%", p.getNationLabel())
                    .addStringTemplate("%rebel%", serverPlayer.getNationLabel()));
        }
        for (ServerPlayer l : loyal) {
            if (!l.isAI()) {
                cs.addMessage(l,
                    new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                     "declareIndependence.sisterChoice", serverPlayer)
                        .addStringTemplate("%rebel%", serverPlayer.getNationLabel())
                        .add("%ruler%", l.getSovereignRulerNameKey()));
            }
            cs.addGlobalMessage(game, (l.isAI()) ? null : l,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "declareIndependence.sisterLoyal", l)
                    .addStringTemplate("%nation%", l.getNationLabel())
                    .addStringTemplate("%rebel%", serverPlayer.getNationLabel())
                    .add("%ruler%", l.getSovereignRulerNameKey()));
        }
        if (!joining.isEmpty() || !loyal.isEmpty()) {
            logger.info("Declaration of " + serverPlayer.getName() + ": joined by "
                + join(", ", transform(joining, alwaysTrue(), Player::getName))
                + "; loyal: " + join(", ", transform(loyal, alwaysTrue(), Player::getName)));
        }

        game.sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Is a colonial nation so strong that its crown does not want a war?
     * Only for an AI: a human player has to fight for freedom.
     *
     * @param serverPlayer The {@code ServerPlayer} that wants independence.
     * @return True if the crown gives in.
     */
    private boolean isCrownHopeless(ServerPlayer serverPlayer) {
        if (!serverPlayer.isAI()) return false;
        final AIPlayer ai = getFreeColServer().getAIMain()
            .getAIPlayer(serverPlayer);
        return ai instanceof EuropeanAIPlayer
            && new IndependencePlanner((EuropeanAIPlayer)ai).isCrownHopeless();
    }

    /**
     * The crown gives a colonial nation its independence without a war.
     * Nothing is seized, and its sister states stay with the crown.
     *
     * @param serverPlayer The {@code ServerPlayer} that wants independence.
     * @param nationName Its new nation name.
     * @param countryName Its new country name.
     * @param identity Its new identity, or null to keep the present one.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csGrantIndependence(ServerPlayer serverPlayer,
            String nationName, String countryName,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity,
            ChangeSet cs) {
        // Name the old nation, not the new one.
        final StringTemplate oldNation = serverPlayer.getNationLabel();
        final String ruler = serverPlayer.getSovereignRulerNameKey();
        serverPlayer.setIndependentNationName(nationName);
        serverPlayer.setNewLandName(countryName);
        if (identity != null) serverPlayer.setNationalIdentity(identity);
        cs.addPartial(See.all().except(serverPlayer), serverPlayer,
            "independentNationName", serverPlayer.getIndependentNationName(),
            "newLandName", serverPlayer.getNewLandName());
        csGiveIndependence((ServerPlayer)serverPlayer.getMotherCountry(),
                           serverPlayer, Freedom.GIFT, cs);
        cs.addGlobalMessage(getGame(), serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "giveIndependence.otherGift", serverPlayer)
                .addStringTemplate("%nation%", oldNation)
                .addName("%country%", countryName)
                .add("%ruler%", ruler));
        logger.info("Independence given to " + serverPlayer.getSuffix());
    }

    /**
     * One state crosses the Rubicon: it becomes a rebel, loses Europe,
     * musters its continental army and goes to war with its homeland.
     *
     * @param serverPlayer The rebelling state.
     * @param nationName Its new nation name.
     * @param countryName Its new country name.
     * @param identity Its new identity, or null to keep the present one.
     * @param cs A {@code ChangeSet} to update.
     * @return The homeland now at war with it.
     */
    private ServerPlayer csRebel(final ServerPlayer serverPlayer,
            String nationName, String countryName,
            net.sf.freecol.common.model.heraldry.NationalIdentity identity,
            ChangeSet cs) {
        final ServerGame game = getGame();
        final Specification spec = game.getSpecification();
        // Remember the colonial name and heraldry for a failed rebellion.
        serverPlayer.recordColonialIdentity();

        // Cross the Rubicon
        StringTemplate oldNation = serverPlayer.getNationLabel();
        final boolean renamed = !Messages.message(oldNation).equals(nationName);
        serverPlayer.setIndependentNationName(nationName);
        serverPlayer.setNewLandName(countryName);
        serverPlayer.changePlayerType(PlayerType.REBEL);
        if (identity != null) serverPlayer.setNationalIdentity(identity);

        // Do not add history event to cs as we are going to update the
        // entire player.  Likewise clear model messages.
        Turn turn = game.getTurn();
        HistoryEvent h = new HistoryEvent(turn,
            HistoryEvent.HistoryEventType.DECLARE_INDEPENDENCE, serverPlayer);
        final int independenceTurn = spec.getInteger(GameOptions.INDEPENDENCE_TURN);
        h.setScore(Math.max(0, independenceTurn - turn.getNumber()));
        cs.addGlobalHistory(game, h);
        serverPlayer.clearModelMessages();
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "declareIndependence.resolution", serverPlayer));

        // Dispose of units in or heading to Europe.
        Europe europe = serverPlayer.getEurope();
        StringTemplate seized = StringTemplate.label(", ");
        boolean lost = false;
        for (Unit u : europe.getUnitList()) {
            seized.addStringTemplate(u.getLabel());
            ((ServerUnit)u).csRemove(See.only(serverPlayer), null, cs);
            lost = true;
        }
        for (Unit u : transform(serverPlayer.getHighSeas().getUnits(),
                                matchKey(europe, Unit::getDestination))) {
            seized.addStringTemplate(u.getLabel());
            ((ServerUnit)u).csRemove(See.only(serverPlayer), null, cs);
            lost = true;
        }
        if (lost) {
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.UNIT_LOST,
                                 "declareIndependence.unitsSeized",
                                 serverPlayer)
                    .addStringTemplate("%units%", seized));
        }
        serverPlayer.csLoseLocation(europe, cs);
        serverPlayer.reinitialiseMarket();

        // Mobilize the existing mother country's reserve.
        ServerPlayer refPlayer = createREFPlayer(serverPlayer);
        cs.add(See.only(serverPlayer), refPlayer);
        // Update the intervention force
        final Monarch monarch = serverPlayer.getMonarch();
        monarch.updateInterventionForce();
        String otherKey = Nation.getRandomNonPlayerNationNameKey(game, random);
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "declareIndependence.interventionForce",
                             serverPlayer)
                .add("%nation%", otherKey)
                .addAmount("%number%",
                    spec.getInteger(GameOptions.INTERVENTION_BELLS)));
        serverPlayer.csChangeStance(Stance.WAR, refPlayer, true, cs);

        // Generalized continental army muster.
        // Do not use UnitType.getTargetType.
        java.util.Map<UnitType, List<Unit>> unitMap = new HashMap<>();
        for (Colony colony : transform(serverPlayer.getColonies(),
                                       c -> c.getSonsOfLiberty() > 50)) {
            List<Unit> allUnits = colony.getAllUnitsList();
            int limit = (allUnits.size() + 2) * (colony.getSonsOfLiberty() - 50) / 100;

            unitMap.clear();
            for (Unit unit : transform(allUnits,
                    u -> u.getUnitChange(UnitChangeType.INDEPENDENCE) != null)) {
                appendToMapList(unitMap, unit.getType(), unit);
            }
            for (Entry<UnitType, List<Unit>> entry : unitMap.entrySet()) {
                int n = 0;
                UnitType fromType = entry.getKey();
                UnitType toType = spec.getUnitChange(UnitChangeType.INDEPENDENCE,
                                                     fromType).to;
                List<Unit> units = entry.getValue();
                while (n < limit && !units.isEmpty()) {
                    Unit unit = units.remove(0);
                    unit.changeType(toType);//-vis
                    cs.add(See.only(serverPlayer), unit);
                    n++;
                }
                cs.addMessage(serverPlayer,
                    new ModelMessage(MessageType.UNIT_IMPROVED,
                                     "declareIndependence.continentalArmyMuster",
                                     serverPlayer, colony)
                        .addName("%colony%", colony.getName())
                        .addAmount("%number%", n)
                        .addNamed("%oldUnit%", fromType)
                        .addNamed("%unit%", toType));
                limit -= n;
            }
        }

        // The most hostile contacted non-warring natives declare war
        // on you and peace with the REF, least hostile contacted
        // natives declare peace on you and war on the REF.  If they
        // are the same nation, go to the next most hostile nation
        // that may already be at war.
        final Comparator<Player> comp = Comparator.comparingInt(p ->
            p.getTension(serverPlayer).getValue());
        List<Player> natives = transform(game.getLiveNativePlayers(),
                                         p -> p.hasContacted(serverPlayer),
                                         Function.<Player>identity(), comp);
        if (!natives.isEmpty()) {
            Player good = first(natives);
            logger.info("Native ally following independence: " + good);
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "declareIndependence.nativeSupport", good)
                    .addStringTemplate("%nation%", good.getNationLabel())
                    .add("%ruler%", serverPlayer.getSovereignRulerNameKey()));
            NativeRelations.csForget(good, serverPlayer, cs);//+til
            Player.makeContact(good, refPlayer);
            NativeRelations.csSetAgainst(good, refPlayer, 0,
                NativeDeed.INDEPENDENCE, cs);//+til

            reverse(natives);
            Player bad = null;
            for (Player p : natives) {
                if (p == good
                    || p.getStance(serverPlayer) == Stance.ALLIANCE) break;
                bad = p;
                if (!p.atWarWith(serverPlayer)) break;
            }
            logger.info("Native enemy following independence: " + bad);
            if (bad != null) {
                cs.addMessage(serverPlayer,
                    new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                     "declareIndependence.nativeHostile", bad)
                        .addStringTemplate("%nation%", bad.getNationLabel()));
                if (!bad.atWarWith(serverPlayer)) {
                    NativeRelations.csSetAgainst(bad, serverPlayer, 0,
                        NativeDeed.INDEPENDENCE, cs);//+til
                }
                Player.makeContact(bad, refPlayer);
                NativeRelations.csForget(bad, refPlayer, cs);//+til
            }
        }

        // Make the mercenary force offer
        List<AbstractUnit> mercs = new ArrayList<>();
        int mercPrice = monarch.loadMercenaryForce(random, mercs);
        if (mercPrice > 0) {
            serverPlayer.csMercenaries(mercPrice, mercs,
                Monarch.MonarchAction.HESSIAN_MERCENARIES, random, cs);
            logger.info("Mercenary force offer on declaration ("
                + Messages.message(AbstractUnit.getListLabel(", ", mercs))
                + ") for " + mercPrice);
        } else {
            logger.info("Mercenary force offer on declaration not affordable.");
        }
            

        // Pity to have to update such a heavy object as the player,
        // but we do this, at most, once per player.  Other players
        // only need a partial player update and the stance change.
        // Put the stance change after the name change so that the
        // other players see the new nation name declaring war.  The
        // REF is hardwired to declare war on rebels so there is no
        // need to adjust its stance or tension.
        cs.addPartial(See.all().except(serverPlayer), serverPlayer,
            "playerType", String.valueOf(serverPlayer.getPlayerType()),
            "independentNationName", serverPlayer.getIndependentNationName(),
            "newLandName", serverPlayer.getNewLandName());
        cs.addGlobalMessage(game, serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             (renamed) ? "declareIndependence.announce"
                                 : "declareIndependence.announceCountry",
                             serverPlayer)
                .addStringTemplate("%oldNation%", oldNation)
                .addStringTemplate("%newNation%", serverPlayer.getNationLabel())
                .addName("%country%", countryName)
                .add("%ruler%", serverPlayer.getSovereignRulerNameKey()));
        cs.add(See.only(serverPlayer), serverPlayer);
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)

        // Now that everything is ready, we can dispose of Europe.
        cs.addRemove(See.only(serverPlayer), null, europe);//-vis: not on map
        europe.dispose();
        // Do not clean up the Monarch, it contains the intervention force
        return refPlayer;
    }


    /**
     * Decline to investigate strange mounds.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param tile The {@code Tile} where the mounds are.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet declineMounds(ServerPlayer serverPlayer, Tile tile) {
        tile.cacheUnseen();//+til
        tile.removeLostCityRumour();//-til

        // Others might see rumour disappear
        ChangeSet cs = new ChangeSet();
        cs.add(See.perhaps(), tile);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Delete a trade route.
     *
     * @param serverPlayer The {@code ServerPlayer} to delete a trade
     *     route for.
     * @param tradeRoute The {@code TradeRoute} to delete.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet deleteTradeRoute(ServerPlayer serverPlayer,
                                      TradeRoute tradeRoute) {
        List<Unit> dropped = serverPlayer.removeTradeRoute(tradeRoute);

        // Trade route change is entirely internal
        ChangeSet cs = new ChangeSet();
        cs.add(See.only(serverPlayer), serverPlayer); // FIXME: big update
        if (!dropped.isEmpty()) cs.add(See.only(serverPlayer), dropped);
        return cs;
    }



    /**
     * Demand a tribute from a native settlement.
     *
     * FIXME: Move TURNS_PER_TRIBUTE magic number to the spec.
     *
     * @param serverPlayer The {@code ServerPlayer} demanding the tribute.
     * @param unit The {@code Unit} that is demanding the tribute.
     * @param is The {@code IndianSettlement} demanded of.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet demandTribute(ServerPlayer serverPlayer, ServerUnit unit,
                                   IndianSettlement is) {
        return demandTribute(serverPlayer, unit, is, NativeOrderMessage.Demand.GOLD);
    }

    /**
     * Ask tribute of a native nation that somebody plays.
     */
    private ChangeSet askForTribute(ServerPlayer serverPlayer, ServerUnit unit,
                                    IndianSettlement is,
                                    NativeOrderMessage.Demand demand) {
        final ServerPlayer natives = (ServerPlayer)is.getOwner();
        final ChangeSet cs = new ChangeSet();
        unit.csVisit(serverPlayer, is, 0, cs);
        final boolean gold = demand == NativeOrderMessage.Demand.GOLD;
        final AbstractGoods goods = (gold) ? null
            : NativePlay.getTribute(is, serverPlayer, demand);
        final int amount = (gold) ? Math.min(natives.getGold() / 4, 200)
            : (goods == null) ? 0 : goods.getAmount();
        if (amount <= 0) {
            csAnswered(serverPlayer, "tribute", false, natives, is, cs);
        } else {
            final StringTemplate what = (gold)
                ? StringTemplate.template("nativeQuestion.gold")
                    .addAmount("%amount%", amount)
                : goods.getLabel();
            NativeQuestion.csAsk(natives, serverPlayer,
                NativeQuestion.Kind.TRIBUTE, is, is.getTile(),
                StringTemplate.template("nativeQuestion.tribute")
                    .addStringTemplate("%nation%", serverPlayer.getNationLabel())
                    .addName("%settlement%", is.getName())
                    .addStringTemplate("%goods%", what),
                (yes, result) -> {
                    boolean paid = yes && !is.isDisposed() && !unit.isDisposed();
                    if (!paid) {
                        ;
                    } else if (gold) {
                        paid = natives.checkGold(amount);
                        if (paid) {
                            natives.modifyGold(-amount);
                            serverPlayer.modifyGold(amount);
                            for (ServerPlayer p : new ServerPlayer[] {
                                    natives, serverPlayer }) {
                                result.addPartial(See.only(p), p,
                                    "gold", String.valueOf(p.getGold()));
                            }
                        }
                    } else {
                        paid = is.getGoodsCount(goods.getType()) >= amount
                            && unit.hasTile() && unit.canCarryGoods()
                            && unit.getLoadableAmount(goods.getType()) >= amount;
                        if (paid) {
                            GoodsLocation.moveGoods(is, goods.getType(), amount, unit);
                            result.add(See.perhaps(), unit);
                            result.add(See.only(natives), is);
                        }
                    }
                    csAnswered(serverPlayer, "tribute", paid, natives, is, result);
                }, cs);
            NativeRelations.csDeed(is, serverPlayer, Tension.TENSION_ADD_NORMAL,
                                   NativeDeed.TRIBUTE, cs);//+til
        }
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Pay a native nation that somebody plays to attack others.
     */
    private ChangeSet askForWar(ServerPlayer serverPlayer, ServerUnit unit,
                                IndianSettlement is, ServerPlayer enemy, int gold) {
        final ServerPlayer natives = (ServerPlayer)is.getOwner();
        final ChangeSet cs = new ChangeSet();
        if (gold < 0) { // What would be usual?
            return cs.add(See.only(serverPlayer), new InciteMessage(unit, is,
                    enemy, Math.max(100, InciteTradeItem.inciteCost(natives,
                            serverPlayer, enemy))));
        } else if (!serverPlayer.checkGold(gold)) {
            return serverPlayer.clientError("Can not pay " + gold);
        } else if (natives.atWarWith(enemy)) {
            csAnswered(serverPlayer, "war", false, natives, is, cs);
            return cs;
        }
        if (NativeQuestion.csAsk(natives, serverPlayer, NativeQuestion.Kind.WAR,
                enemy, is.getTile(), StringTemplate.template("nativeQuestion.war")
                    .addStringTemplate("%nation%", serverPlayer.getCountryLabel())
                    .addStringTemplate("%enemy%", enemy.getNationLabel())
                    .addAmount("%amount%", gold),
                (yes, result) -> {
                    final boolean ret = yes && serverPlayer.checkGold(gold)
                        && !natives.atWarWith(enemy);
                    if (ret) {
                        serverPlayer.modifyGold(-gold);
                        natives.modifyGold(gold);
                        for (ServerPlayer p : new ServerPlayer[] {
                                natives, serverPlayer }) {
                            result.addPartial(See.only(p), p,
                                "gold", String.valueOf(p.getGold()));
                        }
                        natives.csChangeStance(Stance.WAR, enemy, true, result);//+til
                        enemy.csModifyTension(serverPlayer,
                            Tension.TENSION_ADD_WAR_INCITER, result);//+til
                    }
                    csAnswered(serverPlayer, "war", ret, natives, is, result);
                }, cs)) csAnswered(serverPlayer, "wait", true, natives, is, cs);
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * The same as a tribute, for something else than gold (2026-12-31).
     *
     * @param serverPlayer The {@code ServerPlayer} demanding the tribute.
     * @param unit The {@code Unit} that is demanding the tribute.
     * @param is The {@code IndianSettlement} demanded of.
     * @param demand What it demands.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    private ChangeSet demandTribute(ServerPlayer serverPlayer, ServerUnit unit,
                                    IndianSettlement is,
                                    NativeOrderMessage.Demand demand) {
        if (NativePlay.isPlayed(is.getOwner())) {
            return askForTribute(serverPlayer, unit, is, demand);
        }
        ChangeSet cs = new ChangeSet();
        final int TURNS_PER_TRIBUTE = 5;

        unit.csVisit(serverPlayer, is, 0, cs);

        Player indianPlayer = is.getOwner();
        int gold = 0;
        int year = getGame().getTurn().getNumber();
        RandomRange gifts = is.getGifts();
        AbstractGoods goods = null;
        if (demand != NativeOrderMessage.Demand.GOLD) {
            if (is.getLastTribute() + TURNS_PER_TRIBUTE < year) {
                goods = NativePlay.getTribute(is, serverPlayer, demand);
            }
        } else if (is.getLastTribute() + TURNS_PER_TRIBUTE < year
            && gifts != null) {
            switch (indianPlayer.getTension(serverPlayer).getLevel()) {
            case HAPPY: case CONTENT:
                gold = Math.min(gifts.getAmount("Tribute", random, true) / 10,
                                100);
                break;
            case DISPLEASED:
                gold = Math.min(gifts.getAmount("Tribute", random, true) / 20,
                                100);
                break;
            case ANGRY: case HATEFUL:
            default:
                gold = 0; // No tribute for you.
                break;
            }
        }

        // They do not like it, whether they paid or not.
        NativeRelations.csDeed(is, serverPlayer, Tension.TENSION_ADD_NORMAL,
            NativeDeed.TRIBUTE, cs);//+til
        is.setLastTribute(year);
        ModelMessage m;
        if (goods != null) {
            GoodsLocation.moveGoods(is, goods.getType(), goods.getAmount(), unit);
            m = new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "nativePlay.demand.paid", unit, is)
                .addName("%settlement%", is.getName())
                .addStringTemplate("%goods%", goods.getLabel());
            cs.add(See.perhaps(), unit);
        } else if (gold > 0) {
            indianPlayer.modifyGold(-Math.min(gold,
                    Math.max(0, indianPlayer.getGold())));
            serverPlayer.modifyGold(gold);
            cs.addPartial(See.only(serverPlayer), serverPlayer,
                "gold", String.valueOf(serverPlayer.getGold()),
                "score", String.valueOf(serverPlayer.getScore()));
            m = new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "scoutSettlement.tributeAgree",
                                 unit, is)
                .addAmount("%amount%", gold);
        } else {
            m = new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "scoutSettlement.tributeDisagree",
                                 unit, is);
        }
        cs.addMessage(serverPlayer, m);
        final Tile tile = is.getTile();
        tile.updateIndianSettlement(serverPlayer);
        cs.add(See.only(serverPlayer), tile);
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));

        // Do not update others, this is all private.
        return cs;
    }


    /**
     * Denounce an existing mission.
     *
     * @param serverPlayer The {@code ServerPlayer} that is denouncing.
     * @param sUnit The {@code ServerUnit} denouncing.
     * @param is The {@code IndianSettlement} containing the mission
     *     to denounce.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet denounceMission(ServerPlayer serverPlayer,
                                     ServerUnit sUnit,
                                     IndianSettlement is) {
        ChangeSet cs = new ChangeSet();
        sUnit.csVisit(serverPlayer, is, 0, cs);

        // Determine result
        Unit missionary = is.getMissionary();
        if (missionary == null) {
            return serverPlayer.clientError("Denouncing null missionary");
        }
        final Player enemy = missionary.getOwner();
        double denounce = randomDouble(logger, "Denounce base", random)
            * enemy.getImmigration() / (serverPlayer.getImmigration() + 1);
        if (missionary.hasAbility(Ability.EXPERT_MISSIONARY)) {
            denounce += 0.2;
        }
        if (sUnit.hasAbility(Ability.EXPERT_MISSIONARY)) {
            denounce -= 0.2;
        }

        if (denounce < 0.5) { // Success, remove old mission and establish ours
            return establishMission(serverPlayer, sUnit, is);
        }

        // Denounce failed
        final Player owner = is.getOwner();
        cs.add(See.only(serverPlayer), is);
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "indianSettlement.mission.noDenounce",
                             serverPlayer, sUnit)
                .addStringTemplate("%nation%", owner.getNationLabel()));
        cs.addMessage(enemy,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "indianSettlement.mission.enemyDenounce",
                             enemy, is)
                .addStringTemplate("%enemy%", serverPlayer.getNationLabel())
                .addStringTemplate("%settlement%",
                    is.getLocationLabelFor(enemy))
                .addStringTemplate("%nation%", owner.getNationLabel()));
        cs.add(See.perhaps().always(serverPlayer),
               (FreeColGameObject)sUnit.getLocation());
        sUnit.csRemove(See.perhaps().always(serverPlayer),
                       sUnit.getLocation(), cs);//-vis(serverPlayer)
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)

        // Others can see missionary disappear
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Diplomacy.
     *
     * @param serverPlayer The {@code ServerPlayer} that is trading.
     * @param ourUnit The {@code Unit} that is trading.
     * @param otherColony The {@code Colony} to trade with.
     * @param agreement The {@code DiplomaticTrade} to consider.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet diplomacy(ServerPlayer serverPlayer, Unit ourUnit,
                               Colony otherColony, DiplomaticTrade agreement) {
        // Sister states trade goods, gold and units by wagon train or
        // ship, but conduct no diplomacy.
        if (Player.areSiblingStates(serverPlayer, otherColony.getOwner())
            && !isSisterTrade(agreement)) {
            return serverPlayer.clientError("No diplomacy between sister states: "
                + serverPlayer.getId() + "/" + otherColony.getOwner().getId());
        }
        ChangeSet cs = new ChangeSet();
        TradeStatus status = agreement.getStatus();
        DiplomacySession session
            = Session.lookup(DiplomacySession.class,
                DiplomacySession.makeDiplomacySessionKey(ourUnit, otherColony));
        if ((session == null && status != TradeStatus.PROPOSE_TRADE)
            || (session != null && !session.isCompatible(ourUnit, otherColony))) {
            // Too late, or the governors are still busy with another offer
            return lapsedDiplomacy(serverPlayer, ourUnit, otherColony, agreement);
        }
        if (session == null) {
            session = new DiplomacySession(ourUnit, otherColony, getTimeout());
            session.register();
            // Talking takes the rest of the turn, also while the other
            // side thinks about it.
            ourUnit.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), ourUnit,
                "movesLeft", String.valueOf(ourUnit.getMovesLeft()));
            logger.info("New diplomacy session: " + session);
        } else {
            logger.info("Continuing diplomacy session: " + session
                        + " from " + ourUnit);
        }
        serverPlayer.csDiplomacy(session, agreement, cs);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * An answer to an offer that is no longer there, or an offer to
     * somebody who is still considering another one.
     *
     * @param serverPlayer The {@code ServerPlayer} that negotiates.
     * @param ours Our negotiating object.
     * @param other The other negotiating object.
     * @param agreement The {@code DiplomaticTrade} that comes to nothing.
     * @return A {@code ChangeSet} telling so, if there is a need.
     */
    private static ChangeSet lapsedDiplomacy(ServerPlayer serverPlayer,
                                             FreeColGameObject ours,
                                             FreeColGameObject other,
                                             DiplomaticTrade agreement) {
        logger.fine("Lapsed diplomacy for " + serverPlayer.getName() + ": "
            + agreement);
        if (agreement.getStatus() == TradeStatus.REJECT_TRADE) return null;
        agreement.setStatus(TradeStatus.REJECT_TRADE);
        return ChangeSet.simpleChange(serverPlayer, (ours instanceof Unit)
            ? new DiplomacyMessage((Unit)ours, (Colony)other, agreement)
            : new DiplomacyMessage((Colony)ours, (Unit)other, agreement));
    }

    /** Is an agreement plain trade (goods, gold, units), allowed between sister states? */
    private static boolean isSisterTrade(DiplomaticTrade agreement) {
        return agreement != null
            && agreement.getContext() == DiplomaticTrade.TradeContext.TRADE
            && all(agreement.getItems(), ti -> ti instanceof net.sf.freecol.common.model.GoodsTradeItem
                || ti instanceof net.sf.freecol.common.model.GoldTradeItem
                || ti instanceof net.sf.freecol.common.model.UnitTradeItem);
    }

    /**
     * Diplomacy.
     *
     * @param serverPlayer The {@code ServerPlayer} that is trading.
     * @param ourColony Our {@code Colony}.
     * @param otherUnit The other {@code Unit} that is trading.
     * @param agreement The {@code DiplomaticTrade} to consider.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet diplomacy(ServerPlayer serverPlayer, Colony ourColony,
                               Unit otherUnit, DiplomaticTrade agreement) {
        if (Player.areSiblingStates(serverPlayer, otherUnit.getOwner())
            && !isSisterTrade(agreement)) {
            return serverPlayer.clientError("No diplomacy between sister states: "
                + serverPlayer.getId() + "/" + otherUnit.getOwner().getId());
        }
        ChangeSet cs = new ChangeSet();
        DiplomacySession session
            = Session.lookup(DiplomacySession.class,
                DiplomacySession.makeDiplomacySessionKey(otherUnit, ourColony));
        if (session == null || !session.isCompatible(ourColony, otherUnit)) {
            return lapsedDiplomacy(serverPlayer, ourColony, otherUnit, agreement);
        }
        logger.info("Continuing diplomacy session: " + session
                    + " from " + ourColony);
        serverPlayer.csDiplomacy(session, agreement, cs);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Disband a unit.
     *
     * @param serverPlayer The owner of the unit.
     * @param unit The {@code Unit} to disband.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet disbandUnit(ServerPlayer serverPlayer, Unit unit) {
        ChangeSet cs = new ChangeSet();

        // Dispose of the unit.
        Location loc = unit.getLocation();
        cs.add(See.perhaps().always(serverPlayer), (FreeColGameObject)loc);
        ((ServerUnit)unit).csRemove(See.perhaps().always(serverPlayer),
                                    loc, cs);//-vis(serverPlayer)
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)

        // Others can see the unit removal and the space it leaves.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Disconnect the client.
     *
     * @param serverPlayer The {@code ServerPlayer} to disconnect.
     * @return Null, we never reply to a disconnect.
     */
    public ChangeSet disconnect(ServerPlayer serverPlayer) {
        final FreeColServer freeColServer = getFreeColServer();
        if (serverPlayer != null) {
            freeColServer.removePlayerConnection(serverPlayer);
        }
        return null;
    }

    /**
     * Disembark unit from a carrier.
     *
     * @param serverPlayer The {@code ServerPlayer} whose unit is
     *                     embarking.
     * @param serverUnit The {@code ServerUnit} that is disembarking.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet disembarkUnit(ServerPlayer serverPlayer,
                                   ServerUnit serverUnit) {
        if (serverUnit.isNaval()) {
            return serverPlayer.clientError("Naval unit " + serverUnit.getId()
                + " can not disembark.");
        }
        Unit carrier = serverUnit.getCarrier();
        if (carrier == null) {
            return serverPlayer.clientError("Unit " + serverUnit.getId()
                + " is not embarked.");
        }

        ChangeSet cs = new ChangeSet();

        Location newLocation = carrier.getLocation();
        Set<Tile> newTiles = (newLocation.getTile() == null) ? null
            : serverPlayer.collectNewTiles(newLocation.getTile(),
                                           serverUnit.getLineOfSight());
        serverUnit.setLocation(newLocation);//-vis(serverPlayer)
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        serverUnit.setMovesLeft(0); // In Col1 disembark consumes whole move.
        cs.add(See.perhaps(), (FreeColGameObject)newLocation);
        if (newTiles != null) {
            serverPlayer.csSeeNewTiles(newTiles, cs);
        }

        // Others can (potentially) see the location.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Embark a unit onto a carrier.
     * Checking that the locations are appropriate is not done here.
     *
     * @param serverPlayer The {@code ServerPlayer} embarking.
     * @param serverUnit The {@code ServerUnit} that is embarking.
     * @param carrier The {@code Unit} to embark onto.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet embarkUnit(ServerPlayer serverPlayer,
                                ServerUnit serverUnit, Unit carrier) {
        if (serverUnit.isNaval()) {
            return serverPlayer.clientError("Naval unit " + serverUnit.getId()
                + " can not embark.");
        }
        final Location oldLocation = serverUnit.getLocation();
        UnitLocation.NoAddReason reason = carrier.getNoAddReason(serverUnit);
        boolean split = false;
        if (reason != UnitLocation.NoAddReason.NONE) {
            if (!carrier.canAddPart(serverUnit)) {
                return serverPlayer.clientError("Carrier: " + carrier.getId()
                    + " can not carry " + serverUnit.getId() + ": " + reason);
            }
            // Only as much of a treasure as fits, the rest stays behind.
            split = true;
            serverUnit.splitTreasure(serverUnit.getTreasureAmount()
                - carrier.getSpaceLeft() * Unit.TREASURE_PER_HOLD);
        }

        ChangeSet cs = new ChangeSet();
        serverUnit.csEmbark(carrier, cs);
        if (split) {
            cs.add((oldLocation instanceof Tile) ? See.perhaps()
                : See.only(serverPlayer), (FreeColGameObject)oldLocation);
        }

        // Others might see the unit disappear, or the carrier capacity.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Split a treasure in two.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the treasure.
     * @param unit The {@code ServerUnit} to split.
     * @param amount The amount of gold to split off.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet splitTreasure(ServerPlayer serverPlayer, ServerUnit unit,
                                   int amount) {
        if (!unit.canSplitTreasure(amount)) {
            return serverPlayer.clientError("Can not split " + amount
                + " off treasure: " + unit.getId());
        }
        ChangeSet cs = new ChangeSet();
        unit.splitTreasure(amount);
        csTreasureChanged(serverPlayer, unit, cs);
        return cs;
    }

    /**
     * Merge all the treasures at the same place into one.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the treasures.
     * @param unit The {@code ServerUnit} to merge the others into.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet mergeTreasure(ServerPlayer serverPlayer,
                                   ServerUnit unit) {
        final List<Unit> all = unit.getTreasuresHere();
        if (all.size() < 2 || !all.contains(unit)) {
            return serverPlayer.clientError("Nothing to merge with treasure: "
                + unit.getId());
        }
        ChangeSet cs = new ChangeSet();
        final Location loc = unit.getLocation();
        final See see = (loc instanceof Tile)
            ? See.perhaps().always(serverPlayer) : See.only(serverPlayer);
        int amount = 0, moves = unit.getMovesLeft();
        for (Unit u : all) {
            amount += u.getTreasureAmount();
            moves = Math.min(moves, u.getMovesLeft());
            if (u != unit) {
                ((ServerUnit)u).csRemove(see, loc, cs);//-vis: unit stays here
            }
        }
        unit.setTreasureAmount(amount);
        unit.setMovesLeft(moves);
        csTreasureChanged(serverPlayer, unit, cs);
        return cs;
    }

    /** Update the place of a treasure that was split or merged. */
    private void csTreasureChanged(ServerPlayer serverPlayer, Unit unit,
                                   ChangeSet cs) {
        final Location loc = unit.getLocation();
        serverPlayer.invalidateCanSeeTiles();
        cs.add((loc instanceof Tile) ? See.perhaps() : See.only(serverPlayer),
               (FreeColGameObject)loc);
        getGame().sendToOthers(serverPlayer, cs);
    }


    /**
     * A unit migrates from Europe.
     *
     * @param serverPlayer The {@code ServerPlayer} whose unit it will be.
     * @param slot The slot within {@code Europe} to select the unit from.
     * @param type The type of migration occurring.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet emigrate(ServerPlayer serverPlayer, int slot,
                              MigrationType type) {
        ChangeSet cs = new ChangeSet();
        serverPlayer.csEmigrate(slot, type, random, cs);

        // Do not update others, emigration is private.
        return cs;
    }


    /**
     * Ends the turn of the given player.
     *
     * Note: sends messages to other players.
     *
     * @param serverPlayer The {@code ServerPlayer} to end the turn of.
     * @return A {@code ChangeSet} encapsulating the end of turn changes.
     */
    public ChangeSet endTurn(ServerPlayer serverPlayer) {
        final FreeColServer freeColServer = getFreeColServer();
        final ServerGame serverGame = getGame();
        ServerPlayer winner = serverGame.checkForWinner();
        ServerPlayer current = (ServerPlayer)serverGame.getCurrentPlayer();

        if (serverPlayer != current) {
            throw new RuntimeException("It is not " + serverPlayer.getName()
                + "'s turn, it is " + ((current == null) ? "noone"
                    : current.getName()) + "'s!");
        }

        ChangeSet cs = new ChangeSet();
        for (;;) {
            current.csEndTurn(cs);
            logger.finest("Ending turn for " + current.getName());
            current.clearModelMessages();

            // Check for new turn
            if (serverGame.isNextPlayerInNewTurn()) {
                serverGame.csNextTurn(cs);

                LogBuilder lb = new LogBuilder(512);
                lb.add("New turn ", serverGame.getTurn(), " for ");
                serverGame.csNewTurn(random, lb, cs);
                csRoyalArmies(cs);
                lb.shrink(", ");
                lb.log(logger, Level.FINEST);
                if (debugOnlyAITurns > 0) {
                    if (--debugOnlyAITurns <= 0) {
                        // If this was a debug run, complete it.  This will
                        // signal the client to save and quit at the next
                        // suitable opportunity.
                        FreeColDebugger.signalEndDebugRun();
                    }
                }
                serverGame.sendToAll(cs); // Flush changes
                cs.clear();
            }

            if ((current = (ServerPlayer)serverGame.getNextPlayer()) == null) {
                // "can not happen"
                return serverPlayer.clientError("Can not get next player");
            }

            // Remove dead players and retry
            switch (current.checkForDeath()) {
            case IS_DEFEATED:
                for (Player p : current.getRebels()) {
                    csGiveIndependence(current, p, cs);
                }
                // Losing an overseas expedition does not destroy its homeland.
                if (current.isMetropole()) {
                    csStandDown(current, cs);
                    break;
                }
                // Fall through
            case IS_DEAD:
                // A rebel beaten by its living homeland becomes a colony again.
                if (current.isRebel()) {
                    Player mother = current.getMotherCountry();
                    if (mother != null && mother.isMetropole() && !mother.isDead()) {
                        csRevertRebellion(current, (ServerPlayer)mother, cs);
                        if (mother.getRebels().isEmpty()) {
                            csStandDown((ServerPlayer)mother, cs);
                        }
                        break;
                    }
                }
                current.csWithdraw(cs, null, null);
                logger.info("For " + serverPlayer.getSuffix()
                    + ", " + current.getNation() + " has withdrawn.");
                break;
            case IS_AUTORECRUIT:
                // Need to autorecruit a unit to keep alive.
                current.csEmigrate(0, MigrationType.SURVIVAL, random, cs);
                break;
            case IS_ALIVE: default:
                break;
            }
            if (!cs.isEmpty()) { // Flush changes
                serverGame.sendToAll(cs);
                cs.clear();
            }
            // Do not proceed with a dead players turn
            if (current.isDead()) continue;
            // An expedition left with nobody to fight stands down.
            if (current.isMetropole() && current.isExpeditionMobilized()
                && current.getRebels().isEmpty()) {
                csStandDown(current, cs);
                serverGame.sendToAll(cs);
                cs.clear();
                continue;
            }

            // Are there humans left?
            // FIXME: see if this can be relaxed so we can run large
            // AI-only simulations.
            List<Player> connected = serverGame.getConnectedPlayers();
            boolean onlyAI = all(connected, Player::isAI);
            if (onlyAI) {
                final Comparator<Player> scoreComp
                    = Comparator.comparingInt(Player::getScore).reversed();
                winner = (ServerPlayer)first(sort(connected, scoreComp));
                logger.info("No human player left, winner is: " + winner);
                if (debugOnlyAITurns > 0) { // Complete debug runs
                    FreeColDebugger.signalEndDebugRun();
                }
                serverGame.setCurrentPlayer(null);

                cs.add(See.all(), new GameEndedMessage(winner, false));
                serverGame.sendToAll(cs);
                cs.clear();
            }

            // Has the current player won?
            if (winner == current) {
                boolean highScore = !winner.isAI()
                    && HighScore.newHighScore(winner);
                cs.add(See.all(), new GameEndedMessage(winner, highScore));
                serverGame.sendToAll(cs);
                cs.clear();
            }

            // Do "new turn"-like actions that need to wait until right
            // before the player is about to move.
            serverGame.setCurrentPlayer(current);
            if (current.isREF() && !current.getRebels().isEmpty() && current.getEntryTile() == null) {
                // Initialize this newly created REF
                // If the teleportREF option is enabled, teleport it in.
                REFAIPlayer refAIPlayer = (REFAIPlayer)freeColServer
                    .getAIPlayer(current);
                boolean teleport = serverGame.getSpecification()
                    .getBoolean(GameOptions.TELEPORT_REF);
                if (refAIPlayer.initialize(teleport)) {
                    csLaunchREF(current, teleport, cs);
                } else {
                    logger.severe("REF failed to initialize.");
                }
            } else if (current.isMetropole() && current.getExpeditionWaves() > 0) {
                // The next Expeditionary wave leaves Europe.
                csSendExpeditionWave(current, cs);
            }
            current.csStartTurn(random, cs);

            cs.add(See.all(), new SetCurrentPlayerMessage(current));
            if (current.getPlayerType() == PlayerType.COLONIAL) {
                Monarch monarch = current.getMonarch();
                MonarchAction action = null;
                if (debugMonarchAction != null
                    && current == debugMonarchPlayer) {
                    action = debugMonarchAction;
                    debugMonarchAction = null;
                    debugMonarchPlayer = null;
                    logger.finest("Debug monarch action: " + action);
                } else if (monarch != null) {
                    action = RandomChoice.getWeightedRandom(logger,
                            "Choose monarch action",
                        monarch.getActionChoices(), random);
                }
                if (action != null) {
                    if (monarch.actionIsValid(action)) {
                        logger.finest("Monarch action: " + action);
                        csMonarchAction(current, action, cs);
                    } else {
                        logger.finest("Skipping invalid monarch action: "
                            + action);
                    }
                }
            }

            csDeliverPeaceOffers(current, cs);

            // Does a player want to give up a lost rebellion?
            final int now = serverGame.getTurn().getNumber();
            final WarStatus war = current.getWar();
            if (war != null && !current.isAI() && war.shouldAsk(now)) {
                war.set(WarStatus.Field.ASKED, now);
                cs.add(See.only(current), new RebellionCollapseMessage());
            }

            // Prepare to update, with current player last so that it
            // does not immediately start moving and cause further
            // changes which conflict with these updates.
            List<Player> players = serverGame.getConnectedPlayers(current);
            players.add(current);

            // If this is a debug run, update everyone and continue.
            boolean debugSkip = debugOnlyAITurns > 0
                && !current.isAI()
                && freeColServer.getSinglePlayer();
            if (debugSkip) {
                serverGame.sendToList(players, cs);
                cs.clear();
                continue;
            }
            // Flush accumulated changes, returning to serverPlayer.
            players.remove(serverPlayer);
            serverGame.sendToList(players, cs);
            return cs;
        }
    }


    /**
     * Equip a unit for a specific role.
     * Currently the unit is either in Europe or in a settlement.
     * Might one day allow the unit to be on a tile co-located with
     * an equipment-bearing wagon.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to equip.
     * @param role The {@code Role} to equip for.
     * @param roleCount The role count.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet equipForRole(ServerPlayer serverPlayer, Unit unit,
                                  Role role, int roleCount) {
        ChangeSet cs = new ChangeSet();
        boolean ret = false;
        if (unit.isInEurope()) {
            ServerEurope serverEurope = (ServerEurope)serverPlayer.getEurope();
            ret = serverEurope.csEquipForRole(unit, role, roleCount,
                                              random, cs);
        } else if (unit.getColony() != null) {
            ServerColony serverColony = (ServerColony)unit.getColony();
            ret = serverColony.csEquipForRole(unit, role, roleCount,
                                              random, cs);
        } else if (unit.getIndianSettlement() != null) {
            ServerIndianSettlement sis
                = (ServerIndianSettlement)unit.getIndianSettlement();
            ret = sis.csEquipForRole(unit, role, roleCount, random, cs);
        } else {
            return serverPlayer.clientError("Unsuitable equip location for: "
                + unit.getId());
        }
        if (!ret) return null;

        if (unit.getInitialMovesLeft() != unit.getMovesLeft()) {
            unit.setMovesLeft(0);
        }
        Unit carrier = unit.getCarrier();
        if (carrier != null
            && carrier.getInitialMovesLeft() != carrier.getMovesLeft()
            && carrier.getMovesLeft() != 0) {
            carrier.setMovesLeft(0);
        }
        return cs;
    }


    /**
     * Establish a new mission.
     *
     * @param serverPlayer The {@code ServerPlayer} that is establishing.
     * @param sUnit The missionary {@code ServerUnit}.
     * @param is The {@code IndianSettlement} to establish at.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet establishMission(ServerPlayer serverPlayer,
                                      ServerUnit sUnit,
                                      IndianSettlement is) {
        ChangeSet cs = new ChangeSet();
        sUnit.csVisit(serverPlayer, is, 0, cs);

        if (NativePlay.isPlayed(is.getOwner())) {
            final ServerPlayer natives = (ServerPlayer)is.getOwner();
            final Tile from = sUnit.getTile();
            final boolean asked = NativeQuestion.csAsk(natives, serverPlayer,
                NativeQuestion.Kind.MISSION, is, is.getTile(),
                StringTemplate.template("nativeQuestion.mission")
                    .addStringTemplate("%nation%", serverPlayer.getCountryLabel())
                    .addName("%settlement%", is.getName()),
                (yes, result) -> {
                    if (sUnit.isDisposed() || is.isDisposed()
                        || is.getOwner() != natives || sUnit.getTile() != from
                        || !sUnit.hasAbility(Ability.ESTABLISH_MISSION)) return;
                    result.merge(establishMission(serverPlayer, sUnit, is, yes, false));
                }, cs);
            if (asked) {
                csAnswered(serverPlayer, "wait", true, natives, is, cs);
                sUnit.setMovesLeft(0);
                cs.addPartial(See.only(serverPlayer), sUnit,
                    "movesLeft", String.valueOf(sUnit.getMovesLeft()));
            }
            getGame().sendToOthers(serverPlayer, cs);
            return cs;
        }
        // Result depends on their mood.
        cs.merge(establishMission(serverPlayer, sUnit, is,
            NativeRelations.will(is, serverPlayer,
                                 NativeRelations.Effect.ACCEPT_MISSIONARY),
            true));
        // Others can see missionary disappear and settlement acquire
        // mission.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * What comes of the visit of a missionary.
     *
     * @param accepted Do they let him in?
     * @param danger Can it be worse than being sent back?
     */
    private ChangeSet establishMission(ServerPlayer serverPlayer,
                                       ServerUnit sUnit, IndianSettlement is,
                                       boolean accepted, boolean danger) {
        final ChangeSet cs = new ChangeSet();
        // Result depends on tension wrt this settlement, and its mood.
        // Who is not let in is sent back, or worse if they are angry.
        final Tension tension = is.getAlarm(serverPlayer);
        final boolean angry
            = tension.getLevel().compareTo(Tension.Level.DISPLEASED) > 0;
        final String result;
        Location loc = sUnit.getLocation();
        if (accepted) {
            result = (angry) ? "reluctant" : tension.getKey();
            ServerIndianSettlement sis = (ServerIndianSettlement)is;
            if (is.hasMissionary()) sis.csKillMissionary(Boolean.FALSE, cs);

            // Always show the tile the unit was on
            cs.add(See.perhaps().always(serverPlayer), sUnit.getTile());

            sis.csChangeMissionary(sUnit, cs);//+vis(serverPlayer)
        } else if (angry && danger) {
            result = tension.getKey();
            cs.add(See.perhaps().always(serverPlayer), (FreeColGameObject)loc);
            sUnit.csRemove(See.perhaps().always(serverPlayer),
                           loc, cs);//-vis(serverPlayer)
            serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        } else {
            result = "notNow";
            sUnit.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), sUnit,
                "movesLeft", String.valueOf(sUnit.getMovesLeft()));
        }

        // Add the descriptive message.
        final StringTemplate nation = is.getOwner().getNationLabel();
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "indianSettlement.mission." + result,
                             serverPlayer, sUnit)
                .addStringTemplate("%nation%", nation));
        return cs;
    }


    /**
     * Handle first contact between European players.
     *
     * @param serverPlayer The {@code ServerPlayer} making contact.
     * @param ourUnit The {@code Unit} making contact (may be null).
     * @param ourColony The {@code Colony} making contact (may be null).
     * @param otherUnit The other {@code Unit} making contact (may be null).
     * @param otherColony The other {@code Colony} making contact (may be null).
     * @param agreement The {@code DiplomaticTrade} to consider.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet europeanFirstContact(ServerPlayer serverPlayer,
                                          Unit ourUnit, Colony ourColony,
                                          Unit otherUnit, Colony otherColony,
                                          DiplomaticTrade agreement) {
        String err = "Missing contact diplomacy session for ";
        DiplomacySession ds;
        boolean compatible = false;
        if (ourColony != null) {
            ds = DiplomacySession.findContactSession(otherUnit, ourColony);
            if (ds == null) return serverPlayer.clientError(err
                + ourColony.getId() + " and " + otherUnit.getId());
            compatible = ds.isCompatible(ourColony, otherUnit);
        } else if (otherUnit != null) {
            ds = DiplomacySession.findContactSession(ourUnit, otherUnit);
            if (ds == null) return serverPlayer.clientError(err
                + ourUnit.getId() + " and " + otherUnit.getId());
            compatible = ds.isCompatible(ourUnit, otherUnit);
        } else {
            ds = DiplomacySession.findContactSession(ourUnit, otherColony);
            if (ds == null) return serverPlayer.clientError(err
                + ourUnit.getId() + " and " + otherColony.getId());
            compatible = ds.isCompatible(ourUnit, otherColony);
        }
        logger.info("Continuing " + ((compatible) ? "" : "in")
            + "compatible contact session: " + ds.getKey());

        ChangeSet cs = new ChangeSet();
        if (compatible) { // Update the other player
            serverPlayer.csDiplomacy(ds, agreement, cs);
            getGame().sendToOthers(serverPlayer, cs);
        }
        return cs;
    }


    /**
     * Get the game state.
     *
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet gameState() {
        final FreeColServer freeColServer = getFreeColServer();
        return ChangeSet.simpleChange((Player)null,
            new GameStateMessage(freeColServer.getServerState()));
    }


    /**
     * Gets the list of high scores.
     *
     * @param serverPlayer The {@code ServerPlayer} querying the scores.
     * @param key A score category key.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet getHighScores(ServerPlayer serverPlayer, String key) {
        return ChangeSet.simpleChange(serverPlayer,
            new HighScoresMessage(key, HighScore.loadHighScores()));
    }


    /**
     * Incite a settlement against an enemy.
     *
     * @param serverPlayer The {@code ServerPlayer} that is inciting.
     * @param unit The missionary {@code Unit} inciting.
     * @param is The {@code IndianSettlement} to incite.
     * @param enemy The {@code Player} to be incited against.
     * @param gold The amount of gold in the bribe.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet incite(ServerPlayer serverPlayer, ServerUnit unit,
                            IndianSettlement is, Player enemy, int gold) {
        ChangeSet cs = new ChangeSet();

        Tile tile = is.getTile();
        unit.csVisit(serverPlayer, is, 0, cs);
        tile.updateIndianSettlement(serverPlayer);
        cs.add(See.only(serverPlayer), tile);

        // They do not go to war with people they never met.
        Player nativePlayer = is.getOwner();
        if (!nativePlayer.hasContacted(enemy)) {
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "missionarySettlement.inciteUnknown",
                                 serverPlayer, is)
                    .addStringTemplate("%enemy%", enemy.getNationLabel()));
            getGame().sendToOthers(serverPlayer, cs);
            return cs;
        }

        if (NativePlay.isPlayed(nativePlayer)) {
            return askForWar(serverPlayer, unit, is, (ServerPlayer)enemy, gold);
        }

        // How much gold will be needed?  The same as in a negotiation
        // (alpha 8).  Some will not do it at any price.
        final int goldToPay = InciteTradeItem.inciteCost(nativePlayer,
            serverPlayer, enemy);
        if (goldToPay < 0 || nativePlayer.atWarWith(enemy)) {
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 (goldToPay < 0)
                                 ? "missionarySettlement.inciteRefused"
                                 : "missionarySettlement.inciteAlready",
                                 serverPlayer, is)
                    .addStringTemplate("%enemy%", enemy.getNationLabel()));
            getGame().sendToOthers(serverPlayer, cs);
            return cs;
        }

        // Try to incite?
        if (gold < 0) { // Initial inquiry
            cs.add(See.only(serverPlayer),
                   new InciteMessage(unit, is, enemy, goldToPay));
        } else if (gold < goldToPay || !serverPlayer.checkGold(gold)) {
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "missionarySettlement.inciteGoldFail",
                                 serverPlayer, is)
                    .addStringTemplate("%player%",
                        enemy.getNationLabel())
                    .addAmount("%amount%", goldToPay));
            unit.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), unit,
                "movesLeft", String.valueOf(unit.getMovesLeft()));
        } else {
            // Success.  Raise the tension for the native player with respect
            // to the European player.  Let resulting stance changes happen
            // naturally in the AI player turn/s.
            NativeRelations.csSetAgainst(nativePlayer, enemy,
                Tension.WAR_MODIFIER, NativeDeed.INCITED, cs);//+til
            ((ServerPlayer)enemy).csModifyTension(serverPlayer,
                Tension.TENSION_ADD_WAR_INCITER, cs);//+til
            serverPlayer.modifyGold(-gold);
            nativePlayer.modifyGold(gold);
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "missionarySettlement.inciteSuccess",
                                 nativePlayer)
                .addStringTemplate("%native%", nativePlayer.getNationLabel())
                    .addStringTemplate("%enemy%", enemy.getNationLabel()));
            cs.addPartial(See.only(serverPlayer), serverPlayer,
                "gold", String.valueOf(serverPlayer.getGold()));
            unit.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), unit,
                "movesLeft", String.valueOf(unit.getMovesLeft()));
        }

        // Others might include enemy.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Indians making demands of a colony.
     *
     * @param serverPlayer The {@code ServerPlayer} that sent the message.
     * @param unit The {@code Unit} making the demands.
     * @param colony The {@code Colony} that is demanded of.
     * @param type The {@code GoodsType} being demanded, null
     *     implies gold.
     * @param amount The amount of goods/gold being demanded.
     * @param result The demand result (null initially).
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet indianDemand(final ServerPlayer serverPlayer, Unit unit,
                                  Colony colony, GoodsType type, int amount,
                                  IndianDemandAction result) {
        final Player victim = colony.getOwner();
        NativeDemandSession session = Session.lookup(NativeDemandSession.class,
                                                     unit, colony);
        ChangeSet cs = new ChangeSet();
        if (serverPlayer.isIndian()) {
            if (session != null) {
                return serverPlayer.clientError("Repeated native demand: "
                    + unit.getId() + "," + colony.getId());
            }
            session = new NativeDemandSession(unit, colony, type, amount,
                                              getTimeout());
            session.register();
            logger.info("Native demand(begin) " + session.getKey() + ": "
                + serverPlayer.getName() + " unit " + unit
                + " demands " + amount + " " + ((type == null) ? "gold" : type)
                + " from " + colony.getName());
            cs.add(See.only(victim),
                   new IndianDemandMessage(unit, colony, type, amount)
                       .tell(unit, victim));
        } else {
            if (session == null) {
                return serverPlayer.clientError("Replying to missing demand: "
                    + unit.getId() + "," + colony.getId());
            }
            logger.info("Native demand(" + result + ") " + session.getKey()
                + ": " + serverPlayer.getName() + " unit " + unit
                + " demands " + amount + " " + ((type == null) ? "gold" : type)
                + " from " + colony.getName());
            session.complete(result == IndianDemandAction.INDIAN_DEMAND_ACCEPT,
                             cs);
        }
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Join a colony.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} that is joining.
     * @param colony The {@code Colony} to join.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet joinColony(ServerPlayer serverPlayer, Unit unit,
                                Colony colony) {
        final Specification spec = getGame().getSpecification();
        ChangeSet cs = new ChangeSet();
        Set<Tile> ownedTiles = colony.getOwnedTiles();
        Tile tile = colony.getTile();

        // Join.
        tile.cacheUnseen();//+til
        unit.setLocation(colony);//-vis: safe/colony,-til
        unit.setMovesLeft(0);
        colony.equipForRole(unit, spec.getDefaultRole(), 0);

        // Update with colony tile, and tiles now owned.
        cs.add(See.only(serverPlayer), tile);
        for (Tile t : transform(tile.getSurroundingTiles(1, colony.getRadius()),
                t2 -> (t2.getOwningSettlement() == colony
                    && !ownedTiles.contains(t2)))) {
            cs.add(See.perhaps(), t);
        }

        // Others might see a tile ownership change.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Learn a skill at an IndianSettlement.
     *
     * @param serverPlayer The {@code ServerPlayer} that is learning.
     * @param sUnit The {@code ServerUnit} that is learning.
     * @param is The {@code IndianSettlement} to learn from.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet learnFromIndianSettlement(ServerPlayer serverPlayer,
                                               ServerUnit sUnit,
                                               IndianSettlement is) {
        // Sanity checks.
        final Specification spec = getGame().getSpecification();
        final UnitType skill = is.getLearnableSkill();
        if (skill == null) {
            return serverPlayer.clientError("No skill to learn at "
                + is.getName());
        }
        if (sUnit.getUnitChange(UnitChangeType.NATIVES, skill) == null) {
            return serverPlayer.clientError("Unit " + sUnit
                + " can not learn skill " + skill + " at " + is.getName());
        }

        // Try to learn
        ChangeSet cs = new ChangeSet();
        sUnit.setMovesLeft(0);
        // csVisit has already been called in askLearnSkill
        Location loc = sUnit.getLocation();
        final boolean teach = NativeRelations.will(is, serverPlayer,
            NativeRelations.Effect.TEACH);
        if (!teach && is.getAlarm(serverPlayer).getLevel()
            == Tension.Level.HATEFUL) {
            // Killed, might be visible to other players.
            cs.add(See.perhaps().always(serverPlayer), (FreeColGameObject)loc);
            sUnit.csRemove(See.perhaps().always(serverPlayer),
                           loc, cs);//-vis(serverPlayer)
            serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        } else if (!teach) { // Learn nothing, not even a pet update
            cs.addPartial(See.only(serverPlayer), sUnit,
                "movesLeft", String.valueOf(sUnit.getMovesLeft()));
        } else {
            // Teach the unit, and expend the skill if necessary.
            // Do a full information update as the unit is in the settlement.
            sUnit.changeType(skill);//-vis(serverPlayer)
            serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
            cs.add(See.perhaps(), sUnit);
            if (!is.isCapital()
                && !(is.hasMissionary(serverPlayer)
                    && spec.getBoolean(GameOptions.ENHANCED_MISSIONARIES))) {
                is.setLearnableSkill(null);
            }
        }
        Tile tile = is.getTile();
        tile.updateIndianSettlement(serverPlayer);
        cs.add(See.only(serverPlayer), tile);

        // Others always see the unit, it may have died or been taught.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Load goods.
     *
     * @param serverPlayer The {@code ServerPlayer} that is loading.
     * @param loc The {@code Location} where the goods are.
     * @param goodsType The {@code GoodsType} to load.
     * @param amount The amount of goods to load.
     * @param carrier The {@code Unit} to load.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet loadGoods(ServerPlayer serverPlayer, Location loc,
                               GoodsType goodsType, int amount, Unit carrier) {
        if (carrier.getLoadableAmount(goodsType) < amount) {
            return serverPlayer.clientError("Too much goods");
        }
        if (loc instanceof Europe) {
            if (carrier.isInEurope()) {
                return buyGoods(serverPlayer, goodsType, amount, carrier);
            } else {
                return serverPlayer.clientError("Carrier not in Europe: " + loc);
            }
        }
        // All loading locations other than Europe are GoodsLocations
        if (!(loc instanceof GoodsLocation)) {
            return serverPlayer.clientError("Not a goods location: " + loc);
        }
        GoodsLocation gl = (GoodsLocation)loc;
        if (!carrier.isAtLocation(loc)) {
            return serverPlayer.clientError("Carrier not at location: " + loc);
        }
        if (gl.getGoodsCount(goodsType) < amount) {
            return serverPlayer.clientError("Not enough goods ("
                + gl.getGoodsCount(goodsType) + " < " + amount
                + " " + goodsType.getSuffix() + ") at " + gl);
        }

        ChangeSet cs = new ChangeSet();
        GoodsLocation.moveGoods(gl, goodsType, amount, carrier);
        logger.finest(Messages.message(loc.getLocationLabel())
            + " loaded " + amount + " " + goodsType.getSuffix()
            + " onto " + carrier);
        cs.add(See.only(serverPlayer), gl.getGoodsContainer());
        cs.add(See.only(serverPlayer), carrier.getGoodsContainer());
        if (carrier.getInitialMovesLeft() != carrier.getMovesLeft()) {
            carrier.setMovesLeft(0);
            cs.addPartial(See.only(serverPlayer), carrier,
                "movesLeft", String.valueOf(carrier.getMovesLeft()));
        }
        if (gl instanceof Unit) {
            Unit dst = (Unit)gl;
            if (dst.getInitialMovesLeft() != dst.getMovesLeft()) {
                dst.setMovesLeft(0);
                cs.addPartial(See.only(serverPlayer), dst,
                    "movesLeft", String.valueOf(dst.getMovesLeft()));
            }
        }

        // Invisible in settlement
        return cs;
    }


    /**
     * Loot cargo.
     *
     * Note loser is passed by identifier, as by the time we get here
     * the unit may have been sunk.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the winner.
     * @param winner The {@code Unit} that looting.
     * @param loserId The object identifier of the {@code Unit}
     *     that is looted.
     * @param loot The {@code Goods} to loot.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet lootCargo(ServerPlayer serverPlayer, Unit winner,
                               String loserId, List<Goods> loot) {
        LootSession session = Session.lookup(LootSession.class,
                                             winner.getId(), loserId);
        if (session == null) {
            return serverPlayer.clientError("Bogus looting!");
        }
        if (!winner.hasSpaceLeft()) {
            return serverPlayer.clientError("No space to loot to: "
                + winner.getId());
        }

        ChangeSet cs = new ChangeSet();
        List<Goods> available = session.getCapture();
        if (loot == null) { // Initial inquiry
            cs.add(See.only(serverPlayer),
                   new LootCargoMessage(winner, loserId, available));
        } else {
            for (Goods g : loot) {
                if (!available.contains(g)) {
                    return serverPlayer.clientError("Invalid loot: " + g);
                }
                available.remove(g);
                if (!winner.canAdd(g)) {
                    return serverPlayer.clientError("Loot failed: " + g);
                }
                winner.add(g);
            }

            // Others can see cargo capacity change.
            session.complete(cs);
            cs.add(See.perhaps(), winner);
            getGame().sendToOthers(serverPlayer, cs);
        }
        return cs;
    }


    /**
     * Take over or plunder a colony that has no defenders left.
     *
     * @param serverPlayer The {@code ServerPlayer} that won.
     * @param unitId The identifier of the {@code Unit} that won.
     * @param colonyId The identifier of the {@code Colony} that fell.
     * @param plunder True to plunder it, false to take it over.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet fallenColony(ServerPlayer serverPlayer, String unitId,
                                  String colonyId, boolean plunder) {
        final FallenColonySession session
            = Session.lookup(FallenColonySession.class, unitId, colonyId);
        final Unit unit = getGame().getFreeColGameObject(unitId, Unit.class);
        if (session == null || unit == null || !serverPlayer.owns(unit)) {
            return serverPlayer.clientError("Bogus fallen colony: "
                + colonyId + " by " + unitId);
        }

        final ChangeSet cs = new ChangeSet();
        session.complete(plunder, cs);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Respond to a monarch action.
     *
     * @param serverPlayer The {@code ServerPlayer} that is to respond.
     * @param action The {@code MonarchAction} to respond to.
     * @param result The player response.
     * @return A {@code ChangeSet} containing the response.
     */
    public ChangeSet monarchAction(ServerPlayer serverPlayer,
                                   MonarchAction action, boolean result) {
        MonarchSession session = Session.lookup(MonarchSession.class,
            serverPlayer.getId(), "");
        if (session == null) {
            return serverPlayer.clientError("Bogus monarch action: " + action);
        } else if (action != session.getAction()) {
            return serverPlayer.clientError("Session action mismatch, "
                + session.getAction() + " expected: " + action);
        }

        ChangeSet cs = new ChangeSet();
        session.complete(result, cs);
        return cs;
    }


    /**
     * Move a unit.
     *
     * @param serverPlayer The {@code ServerPlayer} that is moving.
     * @param unit The {@code ServerUnit} to move.
     * @param newTile The {@code Tile} to move to.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet move(ServerPlayer serverPlayer, ServerUnit unit,
                          Tile newTile) {
        ChangeSet cs = new ChangeSet();
        unit.csMove(newTile, random, cs);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Move a unit across the high seas.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to move.
     * @param destination The {@code Location} to move to.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet moveTo(ServerPlayer serverPlayer, Unit unit,
                            Location destination) {
        ChangeSet cs = new ChangeSet();
        // Expeditionary ships leave Europe only with their wave.
        if (serverPlayer.isMetropole() && serverPlayer.getExpeditionWaves() > 0
            && unit.isInEurope() && !(destination instanceof Europe)) {
            return cs;
        }
        HighSeas highSeas = serverPlayer.getHighSeas();
        Location current = unit.getDestination();
        List<Location> destinations = highSeas.getDestinations();
        boolean others = false; // Notify others?
        boolean invalid = false; // Not a highSeas move?

        if (!unit.getType().canMoveToHighSeas()) {
            invalid = true;
        } else if (destination instanceof Europe) {
            if (!destinations.contains(destination)) {
                return serverPlayer.clientError("HighSeas does not connect to: "
                    + destination.getId()
                    + " in " + highSeas.destinationsToString());
            } else if (unit.getLocation() == highSeas) {
                if (!(current instanceof Europe)) {
                    // Changed direction
                    unit.setWorkLeft(unit.getSailTurns()
                        - unit.getWorkLeft() + 1);
                }
                unit.setDestination(destination);
                cs.add(See.only(serverPlayer), unit, highSeas);
            } else if (unit.hasTile()) {
                Tile tile = unit.getTile();
                unit.setEntryLocation(tile);
                unit.setWorkLeft(unit.getSailTurns());
                unit.setDestination(destination);
                unit.setMovesLeft(0);
                unit.setLocation(highSeas);//-vis(serverPlayer)
                serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
                cs.addDisappear(serverPlayer, tile, unit);
                cs.add(See.only(serverPlayer), tile, highSeas);
                others = true;
            } else {
                invalid = true;
            }
            boolean hasMap = false;
            for (Location dest : destinations) {
                if (dest instanceof Map) {
                    hasMap = true;
                    break;
                }
            }
            if (!hasMap) {
                Map map = getGame().getMap();
                destinations.add(map);
            }
        } else if (destination instanceof Map) {
            if (!destinations.contains(destination)) {
                return serverPlayer.clientError("HighSeas does not connect to: "
                    + destination.getId()
                    + " in " + highSeas.destinationsToString());
            } else if (unit.getLocation() == highSeas) {
                if (current != destination && (current == null
                        || current.getTile() == null
                        || current.getTile().getMap() != destination)) {
                    // Changed direction
                    unit.setWorkLeft(unit.getSailTurns()
                        - unit.getWorkLeft() + 1);
                }
                unit.setDestination(destination);
                cs.add(See.only(serverPlayer), highSeas);
            } else if (unit.getLocation() instanceof Europe) {
                Europe europe = (Europe) unit.getLocation();
                unit.setWorkLeft(unit.getSailTurns());
                unit.setDestination(destination);
                unit.setMovesLeft(0);
                unit.setLocation(highSeas);//-vis: safe!map
                cs.add(See.only(serverPlayer), europe, highSeas);
            } else {
                invalid = true;
            }
        } else if (destination instanceof Settlement) {
            Tile tile = destination.getTile();
            if (!destinations.contains(tile.getMap())) {
                return serverPlayer.clientError("HighSeas does not connect to: "
                    + destination.getId() + "/" + tile.getMap().getId()
                    + " in " + highSeas.destinationsToString());
            } else if (unit.getLocation() == highSeas) {
                // Direction is somewhat moot, so just reset.
                unit.setWorkLeft(unit.getSailTurns());
                unit.setDestination(destination);
                cs.add(See.only(serverPlayer), highSeas);
            } else if (unit.getLocation() instanceof Europe) {
                Europe europe = (Europe) unit.getLocation();
                unit.setWorkLeft(unit.getSailTurns());
                unit.setDestination(destination);
                unit.setMovesLeft(0);
                unit.setLocation(highSeas);//-vis: safe!map
                cs.add(See.only(serverPlayer), europe, highSeas);
            } else {
                invalid = true;
            }
        } else {
            return serverPlayer.clientError("Bogus moveTo destination: "
                + destination.getId());
        }
        if (invalid) {
            return serverPlayer.clientError("Invalid moveTo: unit=" + unit.getId()
                + " from=" + unit.getLocation().getId()
                + " to=" + destination.getId());
        }

        if (others) getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * A player looks into the ledger.
     *
     * @param serverPlayer The {@code ServerPlayer} that asks.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet getLedger(ServerPlayer serverPlayer) {
        final ServerGame game = getGame();
        return ChangeSet.simpleChange(serverPlayer, new LedgerMessage(
                game.getLedgers().getLedger(game, serverPlayer)));
    }

    /**
     * Get a nation summary.
     *
     * @param serverPlayer The {@code ServerPlayer} to make the summary for.
     * @param player The {@code Player} to summarize.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet nationSummary(ServerPlayer serverPlayer, Player player) {
        return ChangeSet.simpleChange(serverPlayer,
            new NationSummaryMessage(player,
                                     new NationSummary(player, serverPlayer)));
    }


    /**
     * Handle first contact between European and native player.
     *
     * Note that we check for a diplomacy session, but only bother in
     * the case of tile!=null as that is the only possibility for some
     * benefit.
     *
     * @param serverPlayer The {@code ServerPlayer} making contact.
     * @param other The native {@code Player} to contact.
     * @param tile A {@code Tile} on offer at first landing.
     * @param result Whether the initial peace treaty was accepted.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet nativeFirstContact(ServerPlayer serverPlayer,
                                        Player other, Tile tile,
                                        boolean result) {
        ChangeSet cs = new ChangeSet();
        DiplomacySession session = null;
        if (tile != null) {
            Unit u = tile.getFirstUnit();
            Settlement s = tile.getOwningSettlement();
            if (u != null && s != null) {
                session = DiplomacySession.findContactSession(u, s);
            }
        }
        if (result) {
            if (tile != null) {
                if (session == null) {
                    return serverPlayer.clientError("No diplomacy for: "
                        + tile.getId());
                }
                tile.cacheUnseen();//+til
                tile.changeOwnership(serverPlayer, null);//-til
                cs.add(See.perhaps(), tile);
            }
        } else {
            // Consider not accepting the treaty to be an insult and
            // ban missions.
            ((ServerPlayer)other).csModifyTension(serverPlayer,
                Tension.TENSION_ADD_MAJOR, NativeDeed.REFUSED_TREATY, cs);//+til
            ((ServerPlayer)other).addMissionBan(serverPlayer);
            if (other.isIndian() && !other.isAI()) {
                cs.addMessage(other, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                        "nativeNews.refused", serverPlayer,
                        serverPlayer.getNation())
                    .addStringTemplate("%nation%", serverPlayer.getNationLabel()));
            }
        }
        if (session != null) session.completeFirstContact(cs);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * A native unit delivers its gift to a colony.
     *
     * @param serverPlayer The {@code ServerPlayer} that is delivering.
     * @param unit The {@code Unit} that is delivering.
     * @param colony The {@code Colony} to deliver to.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet nativeGift(ServerPlayer serverPlayer,
                                Unit unit, Colony colony) {
        final Goods goods = first(unit.getGoodsList());
        if (goods == null) {
            return serverPlayer.clientError("No gift to deliver: "
                + unit.getId());
        }
        final Player otherPlayer = colony.getOwner();

        ChangeSet cs = new ChangeSet();
        GoodsLocation.moveGoods(unit, goods.getType(), goods.getAmount(), colony);
        cs.add(See.perhaps(), unit);

        // Inform the receiver of the gift.
        ModelMessage m = new ModelMessage(MessageType.GIFT_GOODS,
                                          "deliverGift.goods",
                                          colony, goods.getType())
            .addStringTemplate("%player%", serverPlayer.getNationLabel())
            .addNamed("%type%", goods)
            .addAmount("%amount%", goods.getAmount())
            .addName("%settlement%", colony.getName());
        cs.addMessage(otherPlayer, m);
        cs.add(See.only(otherPlayer), colony);
        logger.info("Gift delivered by unit: " + unit.getId()
            + " to colony " + colony.getName() + ": " + goods);

        // A happy chief sends word of the land around his village.
        final IndianSettlement home = unit.getHomeIndianSettlement();
        if (home != null && otherPlayer.isEuropean()
            && home.getAlarm(otherPlayer) != null
            && home.getAlarm(otherPlayer).getLevel() == Tension.Level.HAPPY) {
            ((ServerPlayer)otherPlayer).csLearnMap(serverPlayer,
                home.getTile().getSurroundingTiles(0, IndianSettlement.TALES_RADIUS),
                "model.diplomacy.nativeMap", cs);
        }

        // Others might see unit capacity?
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Europeans and natives talk about trade, at a native settlement or
     * at a colony (2026-12-27).
     *
     * @param serverPlayer The {@code ServerPlayer} that acts.
     * @param action What it does.
     * @param talk The {@code TradeTalk} with what it puts on the table.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet tradeTalk(ServerPlayer serverPlayer,
                               TradeTalk.Action action, TradeTalk talk) {
        final Unit unit = talk.getUnit();
        final Settlement settlement = talk.getSettlement();
        final Player host = settlement.getOwner(), visitor = unit.getOwner();
        final String what = action + " " + talk;
        TradeTalkSession session = Session.lookup(TradeTalkSession.class,
                                                  unit, settlement);
        final ChangeSet cs = new ChangeSet();
        if (host == visitor || settlement instanceof Fort
            || (host.isEuropean() && visitor.isEuropean())) {
            return serverPlayer.clientError("Not between these: " + what);
        }
        TradeTalk answer;
        if (action == TradeTalk.Action.OPEN) {
            // The visitor starts
            final Player talker = TradeTalkSession.findTalker(visitor, host);
            final boolean visit = talker == host;
            if (session != null || serverPlayer != visitor
                || !unit.hasTile() || !unit.canCarryGoods()
                || !unit.getTile().isAdjacent(settlement.getTile())
                || (visit && visitor.isIndian()
                    && unit.getHomeIndianSettlement() == null)
                || (!visit && unit.getMovesLeft() <= 0)) {
                return serverPlayer.clientError("Can not open: " + what);
            }
            session = new TradeTalkSession(unit, settlement, talker, random,
                                           getTimeout());
            session.register();
            if (settlement instanceof ServerIndianSettlement) {
                ((ServerUnit)unit).csVisit((ServerPlayer)visitor,
                    (ServerIndianSettlement)settlement, 0, cs);
            }
            if (visit) {
                answer = (visitor.isEuropean()) ? session.propose()
                    : session.visit(talk.getOurs(), talk.getTheirs());
                if (answer == null) { // No longer there: he goes home
                    logger.info("Useless visit: " + what);
                    session.leave(talker);
                    session.complete(cs);
                    return cs;
                }
            } else {
                answer = session.welcome();
                // The unit stays, and gets its moves back when nothing
                // happens
                unit.setMovesLeft(0);
                cs.addPartial(See.only(talker), unit,
                    "movesLeft", String.valueOf(unit.getMovesLeft()));
            }
        } else {
            if (session == null || (serverPlayer != session.getTalker()
                    && !(session.isShared()
                        && (serverPlayer == host || serverPlayer == visitor)))) {
                return serverPlayer.clientError("Nobody to answer: " + what);
            }
            switch (action) {
            case OFFER:
                answer = (session.isShared())
                    ? session.bid(serverPlayer, talk.getOurs(), talk.getTheirs(),
                                  getTimeout(), cs)
                    : session.offer(talk.getOurs(), talk.getTheirs(), cs);
                break;
            case ASK:
                answer = (session.isShared()) ? null
                    : session.ask(talk.getOurs(), talk.getTheirs());
                break;
            case GIFT:
                answer = (serverPlayer != session.getTalker()) ? null
                    : session.gift(talk.getOurs(), cs);
                break;
            case VILLAGE:
                if (session.isShared() || serverPlayer != host
                    || !host.isIndian()) {
                    return serverPlayer.clientError("Not for a village: " + what);
                }
                NativePlay.csTradeByVillage(session, random, getTimeout(), cs);
                getGame().sendToOthers(serverPlayer, cs);
                return cs;
            case LEAVE: default:
                session.leave(serverPlayer);
                session.complete(cs);
                getGame().sendToOthers(serverPlayer, cs);
                return cs;
            }
            if (answer == null) {
                return serverPlayer.clientError("Impossible: " + what);
            }
        }
        cs.add(See.only(answer.getTalker()), new TradeTalkMessage(answer)
                   .tell(unit, answer.getTalker()));
        if (answer.getAnswer().isEnd()) session.complete(cs);
        logger.fine(what + " -> " + answer);
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Create a new trade route for a player.
     *
     * @param serverPlayer The {@code ServerPlayer} that needs a new route.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet newTradeRoute(ServerPlayer serverPlayer) {
        return ChangeSet.simpleChange(serverPlayer,
            new NewTradeRouteMessage(serverPlayer.newTradeRoute()));
    }


    /**
     * Pay arrears.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param type The {@code GoodsType} to pay the arrears for.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet payArrears(ServerPlayer serverPlayer, GoodsType type) {
        int arrears = serverPlayer.getArrears(type);
        if (arrears <= 0) {
            return serverPlayer.clientError("No arrears for pay for: "
                + type.getId());
        } else if (!serverPlayer.checkGold(arrears)) {
            return serverPlayer.clientError("Not enough gold to pay arrears for: "
                + type.getId());
        }

        ChangeSet cs = new ChangeSet();
        Market market = serverPlayer.getMarket();
        serverPlayer.modifyGold(-arrears);
        serverPlayer.payCrown(arrears);
        market.setArrears(type, 0);
        cs.addPartial(See.only(serverPlayer), serverPlayer,
            "gold", String.valueOf(serverPlayer.getGold()));
        cs.add(See.only(serverPlayer), market.getMarketData(type));
        // Arrears payment is private.
        return cs;
    }


    /**
     * Pay for a building.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the
     *     colony.
     * @param colony The {@code Colony} that is building.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet payForBuilding(ServerPlayer serverPlayer, Colony colony) {
        if (!getGame().getSpecification()
            .getBoolean(GameOptions.PAY_FOR_BUILDING)) {
            return serverPlayer.clientError("Pay for building is disabled");
        }

        BuildableType build = colony.getCurrentlyBuilding();
        if (build == null) {
            return serverPlayer.clientError("Colony " + colony.getId()
                + " is not building anything!");
        }
        List<AbstractGoods> required = colony.getRequiredGoods(build);
        int price = colony.priceGoodsForBuilding(required);
        if (!serverPlayer.checkGold(price)) {
            return serverPlayer.clientError("Insufficient funds to pay for build.");
        }

        // Save the correct final gold for the player, as we are going to
        // use buy() below, but it deducts the normal uninflated price for
        // the goods being bought.  We restore this correct amount later.
        int savedGold = serverPlayer.modifyGold(-price);
        serverPlayer.modifyGold(price);

        ChangeSet cs = new ChangeSet();
        GoodsContainer container = colony.getGoodsContainer();
        container.saveState();
        for (AbstractGoods ag : required) {
            GoodsType type = ag.getType();
            int amount = ag.getAmount();
            if (type.isStorable()) {
                // FIXME: should also check canTrade(type, Access.?)
                if ((amount = serverPlayer.buyInEurope(random, container,
                                                       type, amount)) < 0) {
                    return serverPlayer.clientError("Can not buy " + amount
                        + " " + type + " for " + build);
                }
                serverPlayer.csFlushMarket(type, cs);
            } else {
                container.addGoods(type, amount);
            }
        }
        colony.invalidateCache();

        // Nothing to see for others, colony internal.
        serverPlayer.setGold(savedGold);
        cs.addPartial(See.only(serverPlayer), serverPlayer,
            "gold", String.valueOf(serverPlayer.getGold()));
        cs.add(See.only(serverPlayer), container);
        return cs;
    }


    /**
     * Put outside colony.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to be put out.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet putOutsideColony(ServerPlayer serverPlayer, Unit unit) {
        Tile tile = unit.getTile();
        Colony colony = unit.getColony();
        if (unit.isInColony()) tile.cacheUnseen();//+til
        unit.setLocation(tile);//-vis: safe/colony,-til if in colony

        // Full tile update for the player, the rest get their limited
        // view of the colony so that population changes.
        ChangeSet cs = new ChangeSet();
        cs.add(See.only(serverPlayer), tile);
        cs.add(See.perhaps().except(serverPlayer), colony);
        return cs;
    }


    /**
     * An order to a settlement of a native nation.
     *
     * @param serverPlayer The {@code ServerPlayer} that plays the nation.
     * @param order The {@code NativeOrderMessage.Order}.
     * @param is The {@code IndianSettlement}.
     * @param unit The {@code Unit} it is for, or null.
     * @param tile The {@code Tile} it is about, or null.
     * @param value More about it, or null.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet nativeOrder(ServerPlayer serverPlayer,
                                 NativeOrderMessage.Order order,
                                 IndianSettlement is, Unit unit, Tile tile,
                                 String value) {
        if (order == NativeOrderMessage.Order.DEMAND) {
            return nativeDemand(serverPlayer, unit, tile, value);
        }
        if (order == NativeOrderMessage.Order.TREATY) {
            final ChangeSet cs = new ChangeSet();
            final String error = NativePlay.csTreaty(serverPlayer, value, random, cs);
            if (error != null) return serverPlayer.clientError(error);
            getGame().sendToOthers(serverPlayer, cs);
            return cs;
        }
        final ChangeSet cs = new ChangeSet();
        final String error = NativePlay.csOrder(serverPlayer, order, is, unit,
                                                tile, value, cs);
        return (error == null) ? cs : serverPlayer.clientError(error);
    }

    /**
     * Somebody of a native nation asks something of a settlement of others.
     *
     * @param serverPlayer The {@code ServerPlayer} that plays the nation.
     * @param unit The {@code Unit} that asks.
     * @param tile The {@code Tile} with the settlement.
     * @param value What for, a {@code NativeOrderMessage.Demand}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    private ChangeSet nativeDemand(ServerPlayer serverPlayer, Unit unit,
                                   Tile tile, String value) {
        final Settlement settlement = (tile == null) ? null : tile.getSettlement();
        final String what = unit + " asks " + settlement + " for " + value;
        NativeOrderMessage.Demand demand;
        try {
            demand = NativeOrderMessage.Demand.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            return serverPlayer.clientError("Not a demand: " + what);
        }
        if (settlement == null || unit == null || !unit.hasTile()
            || serverPlayer.owns(settlement) || settlement instanceof Fort
            || !unit.getTile().isAdjacent(tile) || unit.getMovesLeft() <= 0
            || !unit.isOffensiveUnit()
            || !serverPlayer.hasContacted(settlement.getOwner())) {
            return serverPlayer.clientError("Can not demand: " + what);
        }
        if (settlement instanceof IndianSettlement) {
            return demandTribute(serverPlayer, (ServerUnit)unit,
                                 (IndianSettlement)settlement, demand);
        }
        final boolean gold = demand == NativeOrderMessage.Demand.GOLD;
        final AbstractGoods goods = (gold) ? null
            : NativePlay.getDemand((Colony)settlement, demand);
        final int amount = (gold) ? NativePlay.getGoldDemand((Colony)settlement)
            : (goods == null) ? 0 : goods.getAmount();
        final ChangeSet cs = new ChangeSet();
        if (amount <= 0) { // They can not give what they do not have
            cs.addMessage(serverPlayer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "nativePlay.demand.none", unit, settlement)
                    .addName("%settlement%", settlement.getName()));
            return cs;
        }
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));
        cs.merge(indianDemand(serverPlayer, unit, (Colony)settlement,
                              (gold) ? null : goods.getType(), amount, null));
        return cs;
    }


    /**
     * Rearrange a colony.
     *
     * @param serverPlayer The {@code ServerPlayer} that is querying.
     * @param colony The {@code Colony} to rearrange.
     * @param arrangements A list of {@code Arrangement}s to apply.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    @SuppressFBWarnings(value="SF_SWITCH_FALLTHROUGH")
    public ChangeSet rearrangeColony(ServerPlayer serverPlayer, Colony colony,
                                     List<Arrangement> arrangements) {
        final Role defaultRole = getGame().getSpecification().getDefaultRole();
        Tile tile = colony.getTile();
        tile.cacheUnseen();//+til

        // Move everyone out of the way and stockpile their equipment.
        for (Arrangement a : arrangements) {
            a.unit.setLocation(tile);//-til
            if (!a.unit.hasDefaultRole()) {
                colony.equipForRole(a.unit, defaultRole, 0);
            }
        }

        List<Arrangement> todo = new ArrayList<>(arrangements);
        while (!todo.isEmpty()) {
            Arrangement a = todo.remove(0);
            if (a.loc == tile) continue;
            WorkLocation wl = (WorkLocation)a.loc;
            // Adding to wl can fail, and in the worst case there
            // might be a circular dependency.  If the move can
            // succeed, do it, but if not, retry.
            switch (wl.getNoAddReason(a.unit)) {
            case NONE:
                a.unit.setLocation(wl);
                // Fall through
            case ALREADY_PRESENT:
                if (a.unit.getWorkType() != a.work) {
                    a.unit.changeWorkType(a.work);
                }
                break;
            case CAPACITY_EXCEEDED:
                todo.add(todo.size(), a);
                break;
            default:
                logger.warning("Bad move for " + a.unit + " to " + wl);
                break;
            }
        }

        // Collect roles that cause a change, ordered by simplest change
        for (Arrangement a : transform(arrangements,
                a -> a.role != defaultRole && a.role != a.unit.getRole(),
                Function.<Arrangement>identity(),
                Arrangement::roleComparison)) {
            if (!colony.equipForRole(a.unit, a.role, a.roleCount)) {
                return serverPlayer.clientError("Failed to equip "
                    + a.unit.getId() + " for role " + a.role
                    + " at " + colony);
            }
        }

        // Just update the whole tile, including for other players
        // which might see colony population change.
        return new ChangeSet().add(See.perhaps(), tile);
    }


    /**
     * Rename an object.
     *
     * @param serverPlayer The {@code ServerPlayer} that is naming.
     * @param object The {@code Nameable} to rename.
     * @param newName The new name.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet renameObject(ServerPlayer serverPlayer, Nameable object,
                                  String newName) {
        ChangeSet cs = new ChangeSet();

        if (object instanceof Settlement) {
            Settlement settlement = (Settlement)object;
            if (!serverPlayer.owns(settlement))
                return serverPlayer.clientError("Not our settlement: " + settlement.getId());
            if (!getGame().isSettlementNameAvailable(newName, settlement))
                return serverPlayer.clientError(StringTemplate.template("nameColony.notUniqueWorld")
                    .addName("%name%", newName == null ? "" : newName));
            settlement.getTile().cacheUnseen();//+til
            getGame().addUsedSettlementName(settlement.getName());
            getGame().addUsedSettlementName(newName);
            cs.addPartial(See.all(), getGame(), "usedSettlementNames", getGame().getUsedSettlementNames());
        } else if (object instanceof Region) {
            final Region region = (Region)object;
            if (newName == null || newName.isBlank()) {
                return serverPlayer.clientError("No name for: " + region.getId());
            }
            if (!region.canBeRenamedBy(serverPlayer)) {
                return serverPlayer.clientError("May not rename: " + region.getId());
            }
        }
        object.setName(newName);//-til?
        FreeColGameObject fcgo = (FreeColGameObject)object;
        cs.addPartial(See.all(), fcgo, "name", newName);

        // Others may be able to see the name change.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Handle a player retiring.
     *
     * @param serverPlayer The {@code ServerPlayer} that is retiring.
     * @return A {@code ChangeSet} containing the response.
     */
    public ChangeSet retire(ServerPlayer serverPlayer) {
        boolean highScore = HighScore.newHighScore(serverPlayer);
        getGame().getLedgers().record(getGame()); // The last page
        ChangeSet cs = new ChangeSet();
        serverPlayer.csWithdraw(cs, null, null); // Clean up the player.
        getGame().sendToOthers(serverPlayer, cs);
        cs.addAttribute(See.only(serverPlayer),
                        "highScore", Boolean.toString(highScore));
        return cs;
    }


    /**
     * Scout a native settlement, that is, the contacting action
     * that generates the greeting dialog.
     *
     * @param serverPlayer The {@code ServerPlayer} that is scouting.
     * @param unit The scout {@code Unit}.
     * @param is The {@code IndianSettlement} to scout.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet scoutIndianSettlement(ServerPlayer serverPlayer,
                                           ServerUnit unit,
                                           IndianSettlement is) {
        final Player owner = is.getOwner();
        ChangeSet cs = new ChangeSet();
        Tile tile = is.getTile();

        // Do not call csVisit yet, the natives might slaughter the unit first
        tile.updateIndianSettlement(serverPlayer);
        cs.add(See.only(serverPlayer), tile);
        cs.add(See.only(serverPlayer), new NationSummaryMessage(owner,
                new NationSummary(owner, serverPlayer)));

        // This is private.
        return cs;
    }


    /**
     * Speak to the chief at a native settlement.
     *
     * @param serverPlayer The {@code ServerPlayer} that is scouting.
     * @param sUnit The scout {@code ServerUnit}.
     * @param is The {@code IndianSettlement} to scout.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet scoutSpeakToChief(ServerPlayer serverPlayer,
                                       ServerUnit sUnit, IndianSettlement is) {
        ChangeSet cs = new ChangeSet();
        Tile tile = is.getTile();
        boolean tileDirty = is.setVisited(serverPlayer);
        String result;

        // Hateful natives kill the scout right away; otherwise the risk
        // grows with their displeasure (see scoutDeathChance).
        Tension tension = is.getAlarm(serverPlayer);
        final int deathChance = scoutDeathChance(sUnit, tension.getLevel());
        if (NativeRelations.isInMood(is, serverPlayer,
                NativeRelations.Effect.KILL_SCOUT, deathChance)) {
            // The natives keep the scout's horses.
            if (keepScoutHorses(sUnit, is) > 0) {
                cs.add(See.only((ServerPlayer)is.getOwner()), is);
            }
            Location loc = sUnit.getLocation();
            cs.add(See.perhaps().always(serverPlayer), (FreeColGameObject)loc);
            sUnit.csRemove(See.perhaps().always(serverPlayer),
                           loc, cs);//-vis(serverPlayer)
            serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
            result = "die";
        } else {
            // Otherwise player gets to visit, and learn about the settlement.
            List<UnitType> scoutTypes = getGame().getSpecification()
                .getUnitTypesWithAbility(Ability.EXPERT_SCOUT);
            UnitType scoutSkill = first(scoutTypes);
            int radius = sUnit.getLineOfSight();
            UnitType skill = is.getLearnableSkill();
            int rnd = randomInt(logger, "scouting", random, 10);
            if (is.hasAnyScouted()) {
                // Do nothing if already spoken to.
                result = "nothing";
            } else if (scoutSkill != null && sUnit.getType() != scoutSkill
                && ((skill != null && skill.hasAbility(Ability.EXPERT_SCOUT))
                    || rnd == 0)) {
                // If the scout can be taught to be an expert it will be.
                sUnit.changeType(scoutSkill);//-vis(serverPlayer)
                serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
                result = "expert";
            } else {
                // Choose tales 1/3 of the time, or if there are no beads.
                RandomRange gifts = is.getGifts();
                int gold = (gifts == null) ? 0
                    : gifts.getAmount("Base beads amount", random, true);
                if (gold <= 0 || rnd <= 3) {
                    radius = Math.max(radius, IndianSettlement.TALES_RADIUS);
                    result = "tales";
                } else {
                    if (sUnit.hasAbility(Ability.EXPERT_SCOUT)) {
                        gold = (gold * 11) / 10; // FIXME: magic number
                    }
                    serverPlayer.modifyGold(gold);
                    // Nobody gives away the gold of somebody who plays them
                    if (!NativePlay.isPlayed(is.getOwner())) {
                        is.getOwner().modifyGold(-Math.min(gold,
                                Math.max(0, is.getOwner().getGold())));
                    }
                    result = Integer.toString(gold);
                    cs.addPartial(See.only(serverPlayer), serverPlayer,
                        "gold", String.valueOf(serverPlayer.getGold()),
                        "score", String.valueOf(serverPlayer.getScore()));
                }
            }

            // Have now spoken to the chief.
            sUnit.csVisit(serverPlayer, is, 1, cs);
            tileDirty = true;

            // Update settlement tile with new information, and any
            // newly visible tiles, possibly with enhanced radius.
            Set<Tile> tiles = transform(tile.getSurroundingTiles(1, radius),
                t -> !serverPlayer.canSee(t) && (t.isLand() || t.isShore()),
                Function.<Tile>identity(), Collectors.toSet());
            // The chief can only tell of land his people know, as they
            // last saw it.
            tiles.removeIf(t -> !t.shareKnowledge(is.getOwner(), serverPlayer));
            cs.add(See.only(serverPlayer), tiles);

            // If the unit was promoted, update it completely, otherwise just
            // update moves and possibly gold+score.
            sUnit.setMovesLeft(0);
            if ("expert".equals(result)) {
                cs.add(See.perhaps(), sUnit);
            } else {
                cs.addPartial(See.only(serverPlayer), sUnit,
                    "movesLeft", String.valueOf(sUnit.getMovesLeft()));
            }
        }
        if (tileDirty) {
            tile.updateIndianSettlement(serverPlayer);
            cs.add(See.only(serverPlayer), tile);
        }

        // Always add result.
        cs.add(See.only(serverPlayer),
               new ScoutSpeakToChiefMessage(sUnit, is, result));

        // Other players may be able to see unit disappearing, or
        // learning.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /**
     * Sell goods in Europe.
     *
     * @param serverPlayer The {@code ServerPlayer} that is selling.
     * @param type The {@code GoodsType} to sell.
     * @param amount The amount of goods to sell.
     * @param carrier The {@code Unit} carrying the goods.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    private ChangeSet sellGoods(ServerPlayer serverPlayer, GoodsType type,
                                int amount, Unit carrier) {
        ChangeSet cs = new ChangeSet();
        GoodsContainer container = carrier.getGoodsContainer();
        container.saveState();
        if (serverPlayer.canTrade(type, Access.EUROPE)) {
            int gold = serverPlayer.getGold();
            int sellAmount = serverPlayer.sellInEurope(random, container,
                                                       type, amount);
            if (sellAmount < 0) {
                return serverPlayer.clientError("Player " + serverPlayer.getName()
                    + " tried to sell " + amount + " " + type.getSuffix());
            }
            serverPlayer.csFlushMarket(type, cs);
            cs.addPartial(See.only(serverPlayer), serverPlayer,
                "gold", String.valueOf(serverPlayer.getGold()));
            // The first cargo sold in Europe: an event screen.
            serverPlayer.csShowEvent("firstCargo", null, cs);
            logger.finest(carrier + " sold " + amount + "(" + sellAmount + ")"
                + " " + type.getSuffix()
                + " in Europe for " + (serverPlayer.getGold() - gold));
        } else {
            // Dumping goods in Europe
            GoodsLocation.moveGoods(carrier, type, amount, null);
            logger.finest(carrier + " dumped " + amount
                + " " + type.getSuffix() + " in Europe");
        }
        carrier.setMovesLeft(0);
        cs.add(See.only(serverPlayer), carrier);
        // Action occurs in Europe, nothing is visible to other players.
        return cs;
    }


    /**
     * Set build queue.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the colony.
     * @param colony The {@code Colony} to set the queue of.
     * @param queue The new build queue.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setBuildQueue(ServerPlayer serverPlayer, Colony colony,
                                   List<BuildableType> queue) {
        BuildableType current = colony.getCurrentlyBuilding();
        colony.setBuildQueue(queue);
        if (getGame().getSpecification()
            .getBoolean(GameOptions.CLEAR_HAMMERS_ON_CONSTRUCTION_SWITCH)
            && current != null && current != colony.getCurrentlyBuilding()) {
            for (AbstractGoods ag : transform(current.getRequiredGoods(),
                    g -> !g.getType().isStorable())) {
                colony.removeGoods(ag.getType());
            }
        }
        colony.invalidateCache();

        // Only visible to player.
        ChangeSet cs = new ChangeSet();
        cs.add(See.only(serverPlayer), colony);
        return cs;
    }


    /**
     * Set a unit stop.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to set the destination for.
     * @param index The stop index.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setCurrentStop(ServerPlayer serverPlayer, Unit unit,
                                    int index) {
        TradeRoute tr = unit.getTradeRoute();
        if (tr == null) {
            return serverPlayer.clientError("Unit has no trade route to set stop for.");
        } else if (index < 0 || index >= tr.getStopCount()) {
            return serverPlayer.clientError("Stop index out of range [0.."
                + tr.getStopCount() + "]: " + index);
        }

        unit.setCurrentStop(index);

        // Others can not see a stop change.
        return new ChangeSet().add(See.only(serverPlayer), unit);
    }


    /**
     * Set a unit destination.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to set the destination for.
     * @param destination The {@code Location} to set as destination.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setDestination(ServerPlayer serverPlayer, Unit unit,
                                    Location destination) {
        if (unit.getTradeRoute() != null) {
            // Override destination to bring the unit to port.
            if (destination == null && unit.isAtSea()) {
                destination = unit.getStop().getLocation();
            }
            unit.setTradeRoute(null);
        }
        // Settlers who are told to go elsewhere are no longer a group
        if (unit.isMigrant()) unit.setName(null);
        unit.setDestination(destination);

        // Others can not see a destination change.
        return new ChangeSet().add(See.only(serverPlayer), unit);
    }


    /**
     * Set goods levels.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the colony.
     * @param colony The {@code Colony} to set the goods levels in.
     * @param exportData The new {@code ExportData}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setGoodsLevels(ServerPlayer serverPlayer, Colony colony,
                                    ExportData exportData) {
        colony.setExportData(exportData);
        return new ChangeSet().add(See.only(serverPlayer), colony);
    }


    /**
     * Set land name.
     *
     * @param serverPlayer The {@code ServerPlayer} who landed.
     * @param unit The {@code Unit} that has come ashore.
     * @param name The new land name.
     * @param adjective Its adjective, or null for the usual one.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setNewLandName(ServerPlayer serverPlayer, Unit unit,
                                    String name, String adjective) {
        ChangeSet cs = new ChangeSet();

        // Special case of a welcome from an adjacent native unit,
        // offering the land the landing unit is on if a peace treaty
        // is accepted.
        serverPlayer.setNewLandName(name);
        serverPlayer.setNewLandAdjective(adjective);
        if (serverPlayer.hasOwnIdentity()) {
            serverPlayer.clearIdentityNames();
            cs.add(See.all(), serverPlayer);
        }

        // Update the name and note the history.
        // Everybody calls the colony by its name.
        cs.addPartial(See.all(), serverPlayer,
            "newLandName", name,
            "newLandAdjective", (adjective == null) ? "" : adjective);
        Turn turn = serverPlayer.getGame().getTurn();
        HistoryEvent h = new HistoryEvent(turn,
            HistoryEvent.HistoryEventType.DISCOVER_NEW_WORLD, serverPlayer)
                .addName("%name%", name);
        cs.addHistory(serverPlayer, h);
        getGame().sendToOthers(serverPlayer, cs); // They hear of it now
        return cs;
    }


    /**
     * Set region name.
     *
     * @param serverPlayer The {@code ServerPlayer} discovering.
     * @param unit The {@code Unit} that is discovering.
     * @param region The {@code Region} to discover.
     * @param name The new region name.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setNewRegionName(ServerPlayer serverPlayer, Unit unit,
                                      Region region, String name) {
        final Game game = getGame();
        ServerRegion serverRegion = (ServerRegion)region;
        // Discoverer is set when unit moves in.
        if (!Utils.equals(region.getDiscoverer(), unit.getId())) {
            return serverPlayer.clientError("Discoverer mismatch, "
                + region.getDiscoverer() + " expected, "
                + unit.getId() + " provided.");
        }
        ChangeSet cs = new ChangeSet();
        serverRegion.csDiscover(serverPlayer, unit, game.getTurn(), name, cs);

        // Others do find out about region name changes.
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }


    /** Chance (percent) that a scout infiltrating a foreign colony is caught. */
    public static final int SPY_CAPTURE_PERCENT = 20;
    /** The same for a seasoned (expert) scout. */
    public static final int SPY_CAPTURE_EXPERT_PERCENT = 10;
    /** Extra chance (percent) while at war with the colony's owner. */
    public static final int SPY_CAPTURE_WAR_PERCENT = 10;

    /**
     * The chance (percent) that a scout infiltrating a colony is caught.
     * Zero in a sister colony under the same crown and in an ally's colony.
     *
     * @param unit The scout.
     * @param owner The colony owner.
     * @return The capture chance in percent.
     */
    public static int spyCaptureChance(Unit unit, Player owner) {
        if (!owner.isEuropean() || Player.areSiblingStates(unit.getOwner(), owner)
            || owner.getStance(unit.getOwner()) == Stance.ALLIANCE) return 0;
        int chance = unit.hasAbility(Ability.EXPERT_SCOUT)
            ? SPY_CAPTURE_EXPERT_PERCENT : SPY_CAPTURE_PERCENT;
        if (unit.getOwner().atWarWith(owner)) chance += SPY_CAPTURE_WAR_PERCENT;
        return chance;
    }

    /**
     * The chance (percent) that a scout speaking to a native chief is
     * killed, by the settlement's mood towards the scout's owner.  Hateful
     * natives kill 90% of scouts (75% of seasoned ones); a seasoned scout
     * halves the other risks.
     *
     * @param unit The scout.
     * @param level The settlement's alarm level towards its owner.
     * @return The death chance in percent.
     */
    public static int scoutDeathChance(Unit unit, Tension.Level level) {
        final int base;
        switch (level) {
        case HATEFUL:    return unit.hasAbility(Ability.EXPERT_SCOUT) ? 75 : 90;
        case ANGRY:      base = 30; break;
        case DISPLEASED: base = 15; break;
        case CONTENT:    base = 5; break;
        case HAPPY: default: base = 0; break;
        }
        return unit.hasAbility(Ability.EXPERT_SCOUT) ? base / 2 : base;
    }

    /**
     * A lost scout's mount goes to the settlement that caught it.
     *
     * @param unit The scout.
     * @param settlement The settlement keeping the horses.
     * @return The number of horses kept.
     */
    private static int keepScoutHorses(Unit unit, Settlement settlement) {
        int horses = 0;
        for (AbstractGoods ag : unit.getRole().getRequiredGoodsList(unit.getRoleCount())) {
            if (!ag.getType().isBreedable()) continue;
            settlement.addGoods(ag.getType(), ag.getAmount());
            horses += ag.getAmount();
        }
        return horses;
    }

    /**
     * A scout is caught infiltrating a foreign colony: it is lost, and its
     * horses go to the colony stables.
     *
     * @param serverPlayer The scout's owner.
     * @param unit The scout.
     * @param colony The colony it tried to infiltrate.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureSpy(ServerPlayer serverPlayer, Unit unit,
                              Colony colony, ChangeSet cs) {
        final Player owner = colony.getOwner();
        final StringTemplate unitLabel = unit.getLabel(Unit.UnitLabelType.NATIONAL);
        final int horses = keepScoutHorses(unit, colony);
        Tile tile = unit.getTile();
        ((ServerUnit)unit).csRemove(See.perhaps().always(serverPlayer),
                                    unit.getLocation(), cs);//-vis(serverPlayer)
        serverPlayer.invalidateCanSeeTiles();//+vis(serverPlayer)
        if (tile != null) cs.add(See.perhaps(), tile);
        cs.add(See.only(owner), colony);
        cs.addMessage(serverPlayer,
            new ModelMessage(MessageType.UNIT_LOST,
                             "model.unit.spyCaptured", serverPlayer, colony.getTile())
                .addStringTemplate("%unit%", unitLabel)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%nation%", owner.getNationLabel()));
        cs.addMessage(owner,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.unit.spyCapturedOther", owner, colony)
                .addStringTemplate("%nation%", serverPlayer.getNationLabel())
                .addName("%colony%", colony.getName())
                .addAmount("%amount%", horses));
        logger.info("Spy " + unit.getId() + " of " + serverPlayer.getName()
            + " caught at " + colony.getName() + "; " + horses + " horses kept.");
    }

    /**
     * Spy on a settlement.
     *
     * @param serverPlayer The {@code ServerPlayer} that is spying.
     * @param unit The {@code Unit} that is spying.
     * @param settlement The {@code Settlement} to spy on.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet spySettlement(ServerPlayer serverPlayer, Unit unit,
                                   Settlement settlement) {
        ChangeSet cs = new ChangeSet();

        // As in the original game, scouts infiltrating a foreign colony
        // may be caught: the scout is lost, the colony keeps the horses.
        // Never in a sister colony under the same crown.
        final Player owner = settlement.getOwner();
        if (settlement instanceof Colony && owner.isEuropean()
            && !Player.areSiblingStates(serverPlayer, owner)) {
            final int chance = spyCaptureChance(unit, owner);
            if (randomInt(logger, "Spy capture", random, 100) < chance) {
                csCaptureSpy(serverPlayer, unit, (Colony)settlement, cs);
                getGame().sendToOthers(serverPlayer, cs);
                return cs;
            }
        }

        logger.info("Spy settlement for " + unit.getId()
            + " at " + settlement.getId() + "(" + settlement.getName() + ")");
        cs.addSpy(unit, settlement);
        unit.setMovesLeft(0);
        cs.addPartial(See.only(serverPlayer), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));
        return cs;
    }


    /**
     * A missionary tells their owner of the native settlement they live
     * in: all of it, and the land its people work.
     *
     * @param serverPlayer The {@code ServerPlayer} that asks.
     * @param missionary The {@code Unit} living there.
     * @param is The {@code IndianSettlement}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet viewNativeTown(ServerPlayer serverPlayer,
                                    Unit missionary, IndianSettlement is) {
        ChangeSet cs = new ChangeSet();
        final Set<Tile> land = serverPlayer.exploreTiles(
            is.getTile().getSurroundingTiles(1, is.getRadius()));
        if (!land.isEmpty()) cs.add(See.only(serverPlayer), land);
        cs.addSpy(missionary, is);
        return cs;
    }

    /**
     * Train a unit in Europe.
     *
     * @param serverPlayer The {@code ServerPlayer} that is demanding.
     * @param type The {@code UnitType} to train.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet trainUnitInEurope(ServerPlayer serverPlayer,
                                       UnitType type) {
        Europe europe = serverPlayer.getEurope();
        if (europe == null) {
            return serverPlayer.clientError("No Europe to train in.");
        }
        int price = europe.getUnitPrice(type);
        if (price <= 0) {
            return serverPlayer.clientError("Bogus price: " + price);
        } else if (!serverPlayer.checkGold(price)) {
            return serverPlayer.clientError("Not enough gold ("
                + serverPlayer.getGold() + " < " + price
                + ") to train " + type);
        }
        if (!type.isAvailableTo(serverPlayer)) {
            return serverPlayer.clientError("Unit type is not available for the player.");
        }

        final Game game = getGame();
        final Specification spec = game.getSpecification();
        Role role = (serverPlayer.hasWorldMarket() || spec.getBoolean(GameOptions.EQUIP_EUROPEAN_RECRUITS))
            ? type.getDefaultRole()
            : spec.getDefaultRole();
        Unit unit = new ServerUnit(game, europe, serverPlayer, type,
                                   role);//-vis: safe, Europe
        unit.setName(serverPlayer.getNameForUnit(type, random));
        serverPlayer.modifyGold(-price);
        ((ServerEurope)europe).increasePrice(type, price);

        // Only visible in Europe
        ChangeSet cs = new ChangeSet();
        cs.addPartial(See.only(serverPlayer), serverPlayer,
            "gold", String.valueOf(serverPlayer.getGold()));
        cs.add(See.only(serverPlayer), europe);
        return cs;
    }

    /** Authenticated purchase/sale at a colony's permanent ship market. */
    public ChangeSet tradeShip(ServerPlayer player, Colony colony, UnitType type, Unit ship) {
        if (colony == null || colony.getOwner() != player
                || !net.sf.freecol.common.model.ShipMarket.available(colony))
            return player.clientError("No owned ship market here");
        if (!colony.isConnectedPort()) return player.clientError("Ship trade requires a port connected to the sea");
        if ((type == null) == (ship == null)) return player.clientError("Choose one purchase or sale");
        ChangeSet cs = new ChangeSet();
        if (type != null) {
            int price = net.sf.freecol.common.model.ShipMarket.buyPrice(player,type);
            if (!type.isNaval() || !type.isAvailableTo(player) || price <= 0 || !player.checkGold(price))
                return player.clientError("Ship unavailable or insufficient gold");
            Unit bought = new ServerUnit(getGame(),colony.getTile(),player,type);
            bought.setName(player.getNameForUnit(type,random));
            player.modifyGold(-price);
            player.invalidateCanSeeTiles();
            cs.add(See.perhaps().always(player),colony.getTile());
        } else {
            if (ship.getOwner() != player || !ship.isNaval() || ship.getTile() != colony.getTile()
                    || ship.isOnCarrier() || ship.getUnitCount() != 0 || ship.hasGoodsCargo())
                return player.clientError("Only an owned empty ship docked here can be sold");
            int price = net.sf.freecol.common.model.ShipMarket.sellPrice(ship);
            if (price <= 0) return player.clientError("This ship cannot be sold");
            player.modifyGold(price);
            ((ServerUnit)ship).csRemove(See.perhaps().always(player),colony.getTile(),cs);
        }
        cs.addPartial(See.only(player),player,"gold",String.valueOf(player.getGold()));
        getGame().sendToOthers(player,cs);
        return cs;
    }


    /**
     * Unload goods.
     *
     * @param serverPlayer The {@code ServerPlayer} that is unloading.
     * @param goodsType The {@code GoodsType} to unload.
     * @param amount The amount of goods to unload.
     * @param carrier The {@code Unit} to unload.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet unloadGoods(ServerPlayer serverPlayer, GoodsType goodsType,
                                 int amount, Unit carrier) {
        if (carrier.getGoodsCount(goodsType) < amount) {
            return serverPlayer.clientError("Too few goods");
        }
        if (carrier.isInEurope()) {
            return sellGoods(serverPlayer, goodsType, amount, carrier);
        }

        ChangeSet cs = new ChangeSet();
        Settlement settlement = carrier.getSettlement();
        if (settlement != null) {
            GoodsLocation.moveGoods(carrier, goodsType, amount, settlement);
            logger.finest(carrier
                + " unloaded " + amount + " " + goodsType.getSuffix()
                + " to " + settlement.getName());
            cs.add(See.only(serverPlayer), settlement.getGoodsContainer());
            cs.add(See.only(serverPlayer), carrier.getGoodsContainer());
            if (carrier.getInitialMovesLeft() != carrier.getMovesLeft()) {
                carrier.setMovesLeft(0);
                cs.addPartial(See.only(serverPlayer), carrier,
                    "movesLeft", String.valueOf(carrier.getMovesLeft()));
            }
        } else { // Dump of goods onto a tile
            GoodsLocation.moveGoods(carrier, goodsType, amount, null);
            logger.finest(carrier + " dumped " + amount
                + " " + goodsType.getSuffix() + " to " + carrier.getLocation());
            cs.add(See.perhaps(), (FreeColGameObject)carrier.getLocation());
            // Others might see a capacity change.
            getGame().sendToOthers(serverPlayer, cs);
        }
        return cs;
    }


    /**
     * Update a trade route for a player.
     *
     * @param serverPlayer The {@code ServerPlayer} to set trade
     *     routes for.
     * @param tradeRoute An uninterned {@code TradeRoute} to update.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet updateTradeRoute(ServerPlayer serverPlayer,
                                      TradeRoute tradeRoute) {
        final Game game = getGame();
        String name;
        StringTemplate fail;
        TradeRoute tr;
        if (tradeRoute == null || tradeRoute.getId() == null
            || (name = tradeRoute.getName()) == null) {
            return serverPlayer.clientError("Bogus route");
        } else if ((fail = tradeRoute.verify()) != null) {
            return serverPlayer.clientError(Messages.message(fail));
        } else if ((tr = game.getFreeColGameObject(tradeRoute.getId(),
                    TradeRoute.class)) == null) {
            return serverPlayer.clientError("Not an existing trade route: "
                + tradeRoute.getId());
        }
        tr.copyIn(tradeRoute);
        return new ChangeSet().add(See.only(serverPlayer), tr);
    }


    /**
     * Change work location.
     *
     * @param serverPlayer The {@code ServerPlayer} that owns the unit.
     * @param unit The {@code Unit} to change the work location of.
     * @param workLocation The {@code WorkLocation} to change to.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet work(ServerPlayer serverPlayer, Unit unit,
                          WorkLocation workLocation) {
        final Specification spec = getGame().getSpecification();
        final Colony colony = workLocation.getColony();
        colony.getGoodsContainer().saveState();

        ChangeSet cs = new ChangeSet();
        Tile tile = workLocation.getWorkTile();
        if (tile != null && tile.getOwningSettlement() != colony) {
            // Claim known free land (because canAdd() succeeded).
            serverPlayer.csClaimLand(tile, colony, 0, cs);
        }

        colony.equipForRole(unit, spec.getDefaultRole(), 0);

        // Check for upgrade.
        UnitTypeChange uc = unit.getUnitChange(UnitChangeType.ENTER_COLONY);
        if (uc != null && uc.appliesTo(unit)) {
            unit.changeType(uc.to);//-vis: safe in colony
        }

        // Change the location.
        // We could avoid updating the whole tile if we knew that this
        // was definitely a move between locations and no student/teacher
        // interaction occurred.
        if (!unit.isInColony()) unit.getColony().getTile().cacheUnseen();//+til
        unit.setLocation(workLocation);//-vis: safe/colony,-til if not in colony
        cs.add(See.perhaps(), colony.getTile());
        // Others can see colony change size
        getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }
}
