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

import java.util.function.Predicate;
import java.util.logging.Logger;

import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.CloseMessage;
import net.sf.freecol.common.networking.DiplomacyMessage;


/**
 * A type of session to handle diplomacy.
 *
 * Diplomacy may involve human players, so it *must* be a TimedSession.
 */
public class DiplomacySession extends TimedSession {

    private static final Logger logger = Logger.getLogger(DiplomacySession.class.getName());

    /** The agreement under consideration. */
    private DiplomaticTrade agreement;

    /** The war declarations asked for in the last proposal. */
    private final java.util.List<net.sf.freecol.common.model.InciteTradeItem> proposedIncites
        = new java.util.ArrayList<>();

    /** The initiating unit. */
    private final Unit unit;

    /** The other player's settlement. */
    private final Settlement settlement;

    /** The other player's unit (only non-null in first contact cases). */
    private final Unit otherUnit;

    /**
     * The two governors in a negotiation at a distance, where no unit
     * or settlement takes part (TradeContext.REMOTE); otherwise null.
     */
    private final ServerPlayer remoteOwner, remoteOther;

    /** Has a turn ended since the start? */
    private boolean turnEnded = false;


    /**
     * Start a new diplomacy session with our unit and another player
     * settlement.
     *
     * @param unit The {@code Unit} that is initiating diplomacy.
     * @param settlement The {@code Settlement} that is contacted.
     * @param timeout The amount of time to wait for a response.
     */
    public DiplomacySession(Unit unit, Settlement settlement, long timeout) {
        super(makeDiplomacySessionKey(unit, settlement), timeout);

        this.agreement = null;
        this.unit = unit;
        this.settlement = settlement;
        this.otherUnit = null;
        this.remoteOwner = this.remoteOther = null;
    }

    /**
     * Start a new diplomacy session with our unit and another player unit.
     *
     * @param unit The {@code Unit} that is initiating diplomacy.
     * @param otherUnit The other {@code Unit} that is contacted.
     * @param timeout The amount of time to wait for a response.
     */
    public DiplomacySession(Unit unit, Unit otherUnit, long timeout) {
        super(makeDiplomacySessionKey(unit, otherUnit), timeout);

        this.agreement = null;
        this.unit = unit;
        this.settlement = null;
        this.otherUnit = otherUnit;
        this.remoteOwner = this.remoteOther = null;
    }

    /**
     * Start a new diplomacy session at a distance, between the
     * governors themselves.
     *
     * @param owner The {@code ServerPlayer} that proposes.
     * @param other The {@code ServerPlayer} that is asked.
     * @param timeout The amount of time to wait for a response.
     */
    public DiplomacySession(ServerPlayer owner, ServerPlayer other, long timeout) {
        super(makeSessionKey(DiplomacySession.class, owner, other), timeout);
        this.agreement = null;
        this.unit = null;
        this.settlement = null;
        this.otherUnit = null;
        this.remoteOwner = owner;
        this.remoteOther = other;
    }

    /**
     * Is this a negotiation at a distance?
     *
     * @return True if no unit takes part.
     */
    public boolean isRemote() {
        return this.remoteOwner != null;
    }

    /**
     * Get the key of the session between two players.  The same for all
     * kinds of session: two players negotiate about one thing at a time.
     *
     * @param p1 The first {@code Player}.
     * @param p2 The second {@code Player}.
     * @return A diplomacy session key.
     */
    public static String makeDiplomacySessionKey(Player p1, Player p2) {
        return makeSessionKey(DiplomacySession.class, p1, p2);
    }

    /**
     * Make a diplomacy session key for the given ownables.
     *
     * @param o1 The first {@code Ownable}.
     * @param o2 The second {@code Ownable}.
     * @return A diplomacy session key.
     */
    public static String makeDiplomacySessionKey(Ownable o1, Ownable o2) {
        return makeSessionKey(DiplomacySession.class,
                              o1.getOwner(), o2.getOwner());
    }


    /**
     * Are two players negotiating?
     *
     * @param p1 The first {@code Player}.
     * @param p2 The second {@code Player}.
     * @return True if there is a session between them.
     */
    public static boolean isUnderway(Player p1, Player p2) {
        return lookup(DiplomacySession.class,
            makeSessionKey(DiplomacySession.class, p1, p2)) != null;
    }

    /**
     * Get the game this session is in.
     *
     * @return The enclosing {@code ServerGame}.
     */
    private ServerGame getGame() {
        return (ServerGame)((isRemote()) ? this.remoteOwner.getGame()
            : this.unit.getGame());
    }

    /**
     * Get the session agreement.
     *
     * @return The {@code DiplomaticTrade} under negotiation.
     */
    public DiplomaticTrade getAgreement() {
        return this.agreement;
    }

    /**
     * Set the session agreement.
     *
     * @param agreement The new {@code DiplomaticTrade} to negotiate.
     */
    public void setAgreement(DiplomaticTrade agreement) {
        this.agreement = agreement;
        this.proposedIncites.clear();
        if (agreement != null) {
            for (net.sf.freecol.common.model.TradeItem ti : agreement.getItems()) {
                if (ti instanceof net.sf.freecol.common.model.InciteTradeItem) {
                    this.proposedIncites.add((net.sf.freecol.common.model.InciteTradeItem)ti);
                }
            }
        }
    }

    /**
     * Get the war declarations asked for in the last proposal.  Kept
     * apart from the agreement, which the other side may change in
     * place while answering.
     *
     * @return The proposed {@code InciteTradeItem}s.
     */
    public java.util.List<net.sf.freecol.common.model.InciteTradeItem> getProposedIncites() {
        return new java.util.ArrayList<>(this.proposedIncites);
    }
    
    /**
     * Get the initiating unit.
     *
     * @return The {@code Unit} that started the session.
     */
    public Unit getUnit() {
        return this.unit;
    }

    /**
     * Get the settlement if any.
     *
     * @return The {@code Settlement} that is negotiating.
     */
    public Settlement getSettlement() {
        return this.settlement;
    }

    /**
     * Get the other unit if any.
     *
     * @return The other {@code Unit} that is negotiating.
     */
    public Unit getOtherUnit() {
        return this.otherUnit;
    }

    /**
     * Get the owner of the initiating unit.
     *
     * @return The {@code ServerPlayer} that owns the initiating unit.
     */
    private ServerPlayer getOwner() {
        return (isRemote()) ? this.remoteOwner
            : (ServerPlayer)this.unit.getOwner();
    }

    /**
     * Get the owner of the other settlement or unit.
     *
     * @return The {@code ServerPlayer} that owns the other settlement or unit.
     */
    private ServerPlayer getOtherPlayer() {
        if (isRemote()) return this.remoteOther;
        return (ServerPlayer)((this.settlement != null)
            ? this.settlement.getOwner()
            : this.otherUnit.getOwner());
    }

    /**
     * Utility to find the other player in this session from a given one.
     *
     * @param serverPlayer The {@code ServerPlayer} *not* to find.
     * @return The other {@code ServerPlayer}.
     */
    public ServerPlayer getOtherPlayer(ServerPlayer serverPlayer) {
        ServerPlayer other = getOwner();
        return (other != serverPlayer) ? other : getOtherPlayer();
    }
        
    /**
     * Utility to create a message using the current session parameters and
     * trade agreement, given a desired destination player.
     *
     * @param destination The {@code Player} to send the message to.
     * @return A new {@code DiplomacyMessage} for the destination player.
     */
    public DiplomacyMessage getMessage(Player destination) {
        if (isRemote()) {
            return new DiplomacyMessage(destination,
                (destination == this.remoteOwner) ? this.remoteOther
                    : this.remoteOwner, this.agreement);
        }
        final DiplomacyMessage message = (destination.owns(this.unit))
            ? ((this.otherUnit == null)
                ? new DiplomacyMessage(this.unit, this.settlement, this.agreement)
                : new DiplomacyMessage(this.unit, this.otherUnit, this.agreement))
            : ((this.otherUnit == null)
                ? new DiplomacyMessage(this.settlement, this.unit, this.agreement)
                : new DiplomacyMessage(this.otherUnit, this.unit, this.agreement));
        // The other side does not know who is aboard a ship
        if (!destination.owns(this.unit) && this.unit.isOnCarrier()) {
            message.addUnit(this.unit);
        }
        return message;
    }

    /**
     * Was this session started by the given objects?
     *
     * @param fcgo1 The first {@code FreeColGameObject}.
     * @param fcgo2 The second {@code FreeColGameObject}.
     * @return True if the objects started this session.
     */
    public boolean isCompatible(FreeColGameObject fcgo1,
                                FreeColGameObject fcgo2) {
        if (isRemote()) {
            return (fcgo1 == this.remoteOwner && fcgo2 == this.remoteOther)
                || (fcgo1 == this.remoteOther && fcgo2 == this.remoteOwner);
        }
        return (fcgo1 == (FreeColGameObject)this.unit
            && (fcgo2 == (FreeColGameObject)this.settlement
                || fcgo2 == (FreeColGameObject)this.otherUnit))
            || (fcgo2 == (FreeColGameObject)this.unit
                && (fcgo1 == (FreeColGameObject)this.settlement
                    || fcgo1 == (FreeColGameObject)this.otherUnit));
    }
    
    /**
     * Find any contact session already underway between the owners of
     * the given units.
     *
     * @param unit The first {@code Unit}.
     * @param other The second {@code Unit}.
     * @return Any {@code DiplomacySession} found.
     */
    public static DiplomacySession findContactSession(Unit unit, Unit other) {
        return findContactSession(unit.getOwner(), other.getOwner());
    }

    /**
     * Find any contact session already underway between the owners of a 
     * given unit and settlement.
     *
     * @param unit The {@code Unit}.
     * @param settlement The {@code Settlement}.
     * @return Any {@code DiplomacySession} found.
     */
    public static DiplomacySession findContactSession(Unit unit,
                                                      Settlement settlement) {
        return findContactSession(unit.getOwner(), settlement.getOwner());
    }

    /**
     * Find any contact session already underway between the given players.
     *
     * @param p1 The first {@code Player}.
     * @param p2 The second {@code Player}.
     * @return Any {@code DiplomacySession} found.
     */
    private static DiplomacySession findContactSession(Player p1, Player p2) {
        final Predicate<Session> pred = s -> (s instanceof DiplomacySession)
            && ((DiplomacySession)s).getAgreement() != null
            && (((DiplomacySession)s).getAgreement().getContext()
                == DiplomaticTrade.TradeContext.CONTACT)
            && ((((DiplomacySession)s).getOwner() == p1
                    && ((DiplomacySession)s).getOtherPlayer() == p2)
                || (((DiplomacySession)s).getOwner() == p2
                    && ((DiplomacySession)s).getOtherPlayer() == p1));
        return (DiplomacySession)findSession(pred);
    }

    /**
     * Has one of the negotiators disappeared?
     *
     * @return True if the unit or settlement is no more.
     */
    private boolean isGone() {
        return !isRemote() && (this.unit.isDisposed()
            || this.unit.getOwner() == null
            || (this.settlement != null && this.settlement.isDisposed())
            || (this.otherUnit != null && (this.otherUnit.isDisposed()
                    || this.otherUnit.getOwner() == null)));
    }

    /**
     * Can the agreement still be carried out?  An answer may come in the
     * next turn, when the visitor can have left, or the colony can have
     * another owner.
     *
     * @return True if the parties are still in place.
     */
    private boolean isInPlace() {
        if (this.settlement == null) return true;
        final Player sender = this.agreement.getSender(),
            recipient = this.agreement.getRecipient(),
            visitor = this.unit.getOwner(), host = this.settlement.getOwner();
        return this.unit.hasTile()
            && (this.unit.getTile() == this.settlement.getTile()
                || this.unit.getTile().isAdjacent(this.settlement.getTile()))
            && ((sender == visitor && recipient == host)
                || (sender == host && recipient == visitor));
    }

    /**
     * Close the dialog of whoever is still thinking about an offer.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCloseDialogs(ChangeSet cs) {
        if (this.agreement == null) return;
        final String dialogName = "net.sf.freecol.client.gui.dialog.NegotiationDialog";
        cs.add(See.only(this.agreement.getSender()),
               new CloseMessage(dialogName));
        cs.add(See.only(this.agreement.getRecipient()),
               new CloseMessage(dialogName));
    }

    /**
     * Primitive level to finishing the session with the given result.
     *
     * @param result The result of the session.
     * @param cs A {@code ChangeSet} to update.
     */
    private void completeInternal(boolean result, ChangeSet cs) {
        logger.info("Completing diplomacy session: " + this);
        if (isGone()) return;
        if (this.agreement != null) { // Agreement is null in first contact
            if (result) {
                result = isInPlace() && getGame().csAcceptTrade(this.agreement, this.unit,
                                                 this.settlement, cs);
            }
            this.agreement.setStatus((result) ? TradeStatus.ACCEPT_TRADE
                                              : TradeStatus.REJECT_TRADE);
            Player sp = this.agreement.getSender();
            cs.add(See.only(sp), getMessage(sp));
            Player rp = this.agreement.getRecipient();
            cs.add(See.only(rp), getMessage(rp));
        }
        // In a later turn the unit has paid already.
        if (this.unit != null && !this.turnEnded && !this.unit.isDisposed()) {
            this.unit.setMovesLeft(0);
            cs.add(See.only(getOwner()), this.unit);
        }
    }

    /**
     * Complete first contact session.
     *
     * Just do nothing but superclass action as we do not want the
     * offer accept/reject messages, and the unit already has zero moves.
     *
     * @param cs A {@code ChangeSet} to update.
     * @return Whether the session was already complete.
     */
    public boolean completeFirstContact(ChangeSet cs) {
        return super.complete(cs);
    }

    /**
     * Explicit completion of the session with a given result.
     *
     * Called from the controller when the player returns a definite response.
     *
     * @param result Whether to accept or reject the demand.
     * @param cs A {@code ChangeSet} to update.
     * @return Whether the session was already complete.
     */
    public boolean complete(boolean result, ChangeSet cs) {
        boolean ret = super.complete(cs);
        if (!ret) {
            completeInternal(result, cs);
        }
        return ret;
    }


    // Implement TimedSession
    
    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean complete(boolean result) {
        ChangeSet cs = new ChangeSet();
        boolean ret = complete(cs);
        getGame().sendToAll(cs);
        return ret;
    }


    // Override Session

    /**
     * {@inheritDoc}
     *
     * An offer made while the others move arrives right before the new
     * turn.  A player can think about it in the turn that follows.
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
    public boolean complete(ChangeSet cs) {
        final boolean ret = complete(false, cs);
        if (!ret) csCloseDialogs(cs); // Withdraw offer
        return ret;
    }
}
