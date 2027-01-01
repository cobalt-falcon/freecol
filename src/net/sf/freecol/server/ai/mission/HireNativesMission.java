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


package net.sf.freecol.server.ai.mission;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIColony;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.model.NativePrices;
import net.sf.freecol.server.model.NativeQuestion;

import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * Mission for somebody from a colony in danger, who goes to friendly
 * natives near it to hire a warrior, and comes back (alpha 7,
 * 2026-12-30).  The warrior goes to defend the colony.
 */
public final class HireNativesMission extends Mission {

    public static final String TAG = "hireNativesMission";

    /** The tag for this mission. */
    private static final String tag = "AI native hirer";

    /** The horses that a colony keeps, enough for a rider. */
    private static final int HERD = 50;

    /** The colony in danger. */
    private Location colony;

    /** The natives to ask, or null when that is done. */
    private Location target;

    /** What is set apart to pay them with, or null. */
    private Side pay = null;

    /** Whose pay it is: the messenger may be gone or caught. */
    private Player payer = null;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param colony The {@code Colony} in danger.
     * @param target The {@code IndianSettlement} to go to.
     */
    public HireNativesMission(AIMain aiMain, AIUnit aiUnit, Colony colony,
                              IndianSettlement target) {
        super(aiMain, aiUnit);

        this.colony = colony;
        this.target = target;
    }

    /**
     * Creates a new {@code HireNativesMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered
     *      during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public HireNativesMission(AIMain aiMain, AIUnit aiUnit,
                              FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    /**
     * What would these natives ask for a warrior?  Only friends are
     * asked.
     *
     * @param player The {@code Player} to hire.
     * @param is The {@code IndianSettlement}.
     * @return The price in gold, or -1 if there is no use in asking.
     */
    public static int getPrice(Player player, IndianSettlement is) {
        final Tension alarm = is.getAlarm(player);
        return (!is.hasContacted(player) || alarm == null
            || alarm.getLevel().compareTo(Tension.Level.CONTENT) > 0) ? -1
            : NativeHire.getPrice(is, player, NativeHire.Kind.WARRIOR);
    }

    /**
     * What can we pay them with?  Goods that the colony can do without
     * first, and gold for the rest.
     *
     * @param aiMain The main AI-object.
     * @param player The {@code Player} to hire.
     * @param is The {@code IndianSettlement}.
     * @return The pay, or null if there is not enough or no use in asking.
     */
    public static Side getPay(AIMain aiMain, Player player,
                              IndianSettlement is) {
        final int price = getPrice(player, is);
        if (price <= 0) return null;
        final Side stock = new Side();
        stock.setGold(player.getGold());
        final Colony supplier = NativeHire.getSupplier(is, player);
        final AIColony aiColony = (supplier == null) ? null
            : aiMain.getAIColony(supplier);
        if (aiColony != null) {
            final Set<GoodsType> sale
                = NativeTradeMission.getTypesForSale(aiColony);
            for (Goods g : supplier.getCompactGoodsList()) {
                final GoodsType type = g.getType();
                if (sale.contains(type) || isLuxury(type)) {
                    stock.set(type, g.getAmount());
                } else if (type.isBreedable() && !type.isFoodType()
                    && g.getAmount() > HERD) {
                    stock.set(type, g.getAmount() - HERD);
                }
            }
        }
        return NativePrices.getPay(is, player, price, stock);
    }

    /** Rum, cigars, cloth and coats: nice, but no use to a colony in need. */
    private static boolean isLuxury(GoodsType type) {
        return type.isNewWorldLuxuryType();
    }

    /**
     * Find the natives that could help a colony, the nearest first.
     * Whether they have anybody to spare only shows when they are asked.
     *
     * @param colony The {@code Colony}.
     * @return A list of {@code IndianSettlement}s.
     */
    public static List<IndianSettlement> findFriends(Colony colony) {
        final Player player = colony.getOwner();
        final Tile tile = colony.getTile();
        return transform(tile.getSurroundingTiles(1, NativeHire.RANGE),
            t -> t.getKnownSettlement(player) instanceof IndianSettlement
                && t.getSettlement() instanceof IndianSettlement
                && Map.isSameContiguity(tile, t)
                && getPrice(player, (IndianSettlement)t.getSettlement()) > 0,
            t -> (IndianSettlement)t.getSettlement(),
            Comparator.comparingInt((IndianSettlement s) ->
                s.getTile().getDistanceTo(tile)));
    }

    /**
     * Why would this mission be invalid with the given AI unit?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A reason for mission invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit) {
        final String reason = invalidAIUnitReason(aiUnit);
        return (reason != null) ? reason
            : (!aiUnit.getUnit().isPerson()) ? UNITNOTAPERSON
            : (!aiUnit.getUnit().hasTile()) ? UNITNOTONMAP
            : null;
    }

    /**
     * Set the pay apart, so that it is still there when he arrives.
     *
     * @return False if there is not enough.
     */
    public boolean reservePay() {
        returnPay();
        final Player player = getUnit().getOwner();
        final IndianSettlement is = (IndianSettlement)this.target;
        this.pay = getPay(getAIMain(), player, is);
        if (this.pay == null) return false;
        this.payer = player;
        player.modifyGold(-this.pay.getGold());
        final Colony supplier = NativeHire.getSupplier(is, player);
        for (AbstractGoods ag : this.pay.getGoods()) {
            supplier.removeGoods(ag.getType(), ag.getAmount());
        }
        return true;
    }

    /** What was set apart can be used again. */
    private void returnPay() {
        if (this.pay == null) return;
        final Side back = this.pay;
        this.pay = null;
        final Player player = this.payer;
        if (player == null) return;
        player.modifyGold(back.getGold());
        Colony store = (this.target instanceof IndianSettlement)
            ? NativeHire.getSupplier((IndianSettlement)this.target, player) : null;
        if (store == null) store = (Colony)this.colony;
        if (store == null || store.isDisposed() || !player.owns(store)) return;
        for (AbstractGoods ag : back.getGoods()) {
            store.addGoods(ag.getType(), ag.getAmount());
        }
    }

    /**
     * Is there still something to ask there?
     */
    private boolean isWelcome() {
        return invalidTargetReason(this.target) == null
            && getPrice(getUnit().getOwner(), (IndianSettlement)this.target) > 0;
    }

    /**
     * Hire a warrior, who goes to the colony at once.
     *
     * @return True if there is one.
     */
    private boolean hire() {
        final Unit unit = getUnit();
        final IndianSettlement is = (IndianSettlement)this.target;
        if (direct()) return true; // They sent one after all
        returnPay(); // Their mood and their wishes may have changed
        final Side price = getPay(getAIMain(), unit.getOwner(), is);
        if (price == null || !AIMessage.askHireNatives(getAIUnit(), is,
                NativeHire.Kind.WARRIOR, price)) return false;
        return direct();
    }

    /** Has somebody to say yes or no there? */
    private boolean mustWait() {
        final IndianSettlement is = (IndianSettlement)this.target;
        return NativeQuestion.mustWait(getUnit().getOwner(), is.getOwner(),
            NativeQuestion.Kind.WARRIOR, is);
    }

    /** Send a warrior that was just hired to the colony. */
    private boolean direct() {
        final Unit unit = getUnit();
        for (Unit u : unit.getTile().getUnitList()) {
            final AIUnit aiu = getAIMain().getAIUnit(u);
            if (aiu != null && !aiu.hasMission() && u.getOwner() == unit.getOwner()
                && NativeHire.AUXILIARY.equals(u.getType().getId())) {
                aiu.changeMission(new DefendSettlementMission(getAIMain(), aiu,
                        (Colony)this.colony));
                return true;
            }
        }
        return false;
    }

    /** Friends a bit further away, when these have nobody to spare. */
    private boolean findOthers() {
        final List<IndianSettlement> friends = findFriends((Colony)this.colony);
        final int at = friends.indexOf(this.target);
        if (at < 0) return false;
        for (IndianSettlement is : friends.subList(at + 1, friends.size())) {
            this.target = is;
            if (reservePay()) return true;
        }
        return false;
    }

    private Mission goHome(LogBuilder lb) {
        returnPay();
        final Colony home = (Colony)this.colony;
        switch (travelToTarget(home.getTile(),
                CostDeciders.avoidSettlementsAndBlockingUnits(), lb)) {
        case MOVE:
            break;
        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);
        case MOVE_NO_TILE:
            return lbFail(lb, false, "no path");
        default:
            return lbWait(lb);
        }
        // Back to work
        final AIColony aiColony = getAIMain().getAIColony(home);
        lb.add(", back home");
        if (aiColony == null) return lbDrop(lb);
        aiColony.requestRearrange();
        return getAIUnit().changeMission(getEuropeanAIPlayer()
            .getWorkInsideColonyMission(getAIUnit(), aiColony));
    }


    // Implement Mission
    //   Inherit getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public void dispose() {
        returnPay(); // They fetch it, so it is not lost with him
        super.dispose();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null; // Stays on its own continent
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTarget() {
        return (this.target != null) ? this.target : this.colony;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setTarget(Location target) {
        if (target == null || target instanceof IndianSettlement) {
            this.target = target;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return this.target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        final String reason = invalidMissionReason(getAIUnit());
        return (reason != null) ? reason
            : invalidTargetReason(this.colony, getUnit().getOwner());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final String reason = invalidReason();
        if (reason != null) return lbFail(lb, false, reason);

        final Unit unit = getUnit();
        if (this.target != null && !isWelcome()) {
            returnPay();
            this.target = null;
        }
        if (this.target == null) return goHome(lb);

        final Tile there = this.target.getTile();
        if (!unit.getTile().isAdjacent(there)) {
            switch (travelToTarget(this.target,
                    CostDeciders.avoidSettlementsAndBlockingUnits(), lb)) {
            case MOVE_NO_REPAIR:
                return lbFail(lb, false, AIUNITDIED);
            case MOVE_NO_TILE:
                returnPay();
                this.target = null;
                return goHome(lb);
            default:
                break;
            }
            if (!unit.getTile().isAdjacent(there)) return lbWait(lb);
        }
        if (mustWait()) return lbWait(lb, ", waiting for an answer");
        final boolean hired = hire();
        if (!hired && mustWait()) return lbWait(lb, ", asked for a warrior");
        lb.add((hired) ? ", hired a warrior at " : ", hired nobody at ",
               ((IndianSettlement)this.target).getName());
        if (!hired && findOthers()) return lbWait(lb);
        this.target = null;
        return (unit.getMovesLeft() > 0) ? goHome(lb) : lbWait(lb);
    }


    // Serialization

    private static final String COLONY_TAG = "colony";
    private static final String PAY_TAG = "pay";
    private static final String PAYER_TAG = "payer";
    private static final String TARGET_TAG = "target";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (this.colony != null) {
            xw.writeAttribute(COLONY_TAG, this.colony.getId());
        }

        if (this.target != null) {
            xw.writeAttribute(TARGET_TAG, this.target.getId());
        }

        if (this.pay != null) {
            xw.writeAttribute(PAY_TAG, this.pay.write());
            xw.writeAttribute(PAYER_TAG, this.payer.getId());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.colony = xr.getLocationAttribute(getGame(), COLONY_TAG, false);

        this.target = xr.getLocationAttribute(getGame(), TARGET_TAG, false);

        this.pay = (!xr.hasAttribute(PAY_TAG)) ? null
            : Side.read(getSpecification(),
                        xr.getAttribute(PAY_TAG, (String)null));
        this.payer = xr.getAttribute(getGame(), PAYER_TAG, Player.class, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
