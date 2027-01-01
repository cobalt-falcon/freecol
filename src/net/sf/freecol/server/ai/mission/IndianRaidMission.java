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

import java.util.List;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIMessage;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.NativeStrategy;


/**
 * Mission for a brave that raids a town together with others of his
 * settlement.  A nation has one such party at a time.  In a war braves
 * of several settlements gather first (alpha 9).
 *
 * The angry come for loot: they ask for it first, and only fight if it
 * is refused and the colony looks weak enough.  The hateful, and who is
 * at war, attack without a word.  But not all goes as it should, see
 * {@link Kind}.
 *
 * The town is a colony, or a village of another native nation (alpha
 * 10).  There they do not ask first, and nobody is told of it.
 */
public final class IndianRaidMission extends Mission {

    private static final Logger logger = Logger.getLogger(IndianRaidMission.class.getName());

    public static final String TAG = "indianRaidMission";

    /** How a raid goes. */
    public static enum Kind {
        /** As the chief wants it. */
        USUAL,
        /** Some that go without the chief knowing, he is not even angry. */
        HOTHEADS,
        /** The chief forgot to warn the colony. */
        FORGOTTEN,
        /** They attack at once, however strong the colony is. */
        IMPATIENT,
        /** Survivors of a village that fell, before they go to a new home. */
        AVENGERS,
        /** The nation wants to get even: no warning, and no demand. */
        REVENGE,
        /** Braves of several villages together, in a war. */
        WAR;

        /** @return The message key, for the debug mode. */
        public String getKey() {
            return "nativeWhy.raidKind."
                + toString().toLowerCase(java.util.Locale.US);
        }
    }

    /** The tag for this mission. */
    private static final String tag = "AI native raider";

    /** A raid that takes longer than this has failed. */
    private static final int MAX_TURNS = 15;

    /** How long who arrives first waits for the others. */
    private static final int WAIT_TURNS = 3;

    /** How long after the warning they make their demand, at least. */
    private static final int WARNING_TURNS = 3;

    /** The chance to win that they want to have, in %. */
    private static final int ANGRY_ODDS = 35, HATEFUL_ODDS = 10;

    /** The same for a party in a war, that has more to lose. */
    private static final int WAR_ODDS = 25;

    /** How long they wait for each other before they leave, in turns. */
    private static final int GATHER_TURNS = 5;

    /** With fewer than this they do not leave at all. */
    private static final int LEAST = 2;

    /** How often each of them attacks in a war. */
    private static final int ATTACKS = 2;

    /** The colony or village to raid. */
    private Settlement town;

    /** In a war: where they gather, null once they have left. */
    private IndianSettlement gather;

    /**
     * In a war: with how many they left, how many of the nation had been
     * killed by then and how many fights won, and how often this one
     * attacked.
     */
    private int size, lost, won, attacks;

    /** How it goes. */
    private Kind kind = Kind.USUAL;

    /** When they left, arrived, and made their demand, or -1. */
    private int startTurn, arrivedTurn = -1, demandTurn = -1;

    /** Going home, with or without loot. */
    private boolean goingHome = false;

    /** Did their chief say sorry to an ally for this? */
    private boolean apologised = false;


    /**
     * Creates a mission for the given {@code AIUnit}.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param target The {@code Settlement} to raid.
     * @param kind How the raid goes.
     */
    public IndianRaidMission(AIMain aiMain, AIUnit aiUnit, Settlement target,
                             Kind kind) {
        super(aiMain, aiUnit);

        setTarget(target);
        this.kind = kind;
        this.startTurn = now();
    }

    /**
     * Creates a mission for a party in a war.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param target The {@code Settlement} to attack.
     * @param gather Where they gather.
     */
    public IndianRaidMission(AIMain aiMain, AIUnit aiUnit, Settlement target,
                             IndianSettlement gather) {
        this(aiMain, aiUnit, target, Kind.WAR);

        this.gather = gather;
    }

    /**
     * Creates a new {@code IndianRaidMission} from a reader.
     *
     * @param aiMain The main AI-object.
     * @param aiUnit The {@code AIUnit} this mission is created for.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered during parsing.
     * @see net.sf.freecol.server.ai.AIObject#readFromXML
     */
    public IndianRaidMission(AIMain aiMain, AIUnit aiUnit,
                             FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, aiUnit);

        readFromXML(xr);
    }


    private int now() {
        return getGame().getTurn().getNumber();
    }

    private IndianSettlement getHome() {
        return getUnit().getHomeIndianSettlement();
    }

    /** @return The {@code Settlement} they set out for. */
    public Settlement getTown() {
        return this.town;
    }

    /** Is the town still there? */
    private boolean isTownGone() {
        return this.town == null || this.town.isDisposed();
    }

    /** Tell the owner of a colony; other natives just see them come. */
    private void tell(String key, String village) {
        if (this.town instanceof Colony) {
            NativeRelations.tellRaid(key, getHome(), village, (Colony)this.town,
                                     getParty().size());
        }
    }

    /** @return How the raid goes. */
    public Kind getKind() {
        return this.kind;
    }

    /** @return True if the raid is over for this one. */
    public boolean isGoingHome() {
        return this.goingHome;
    }

    /** @return True if they are still waiting for each other. */
    public boolean isGathering() {
        return this.gather != null;
    }

    /** The war this is about, null if there is none. */
    private NativeAim.War getWar() {
        return (this.kind != Kind.WAR) ? null
            : getPlayer().getAim().getWar(this.town.getOwner());
    }

    /** All that are still on the same raid, this one too. */
    private List<IndianRaidMission> getParty() {
        return transform(((NativeAIPlayer)getAIPlayer()).getRaiders(),
            m -> !m.goingHome && m.town == this.town);
    }

    /** The raid is over for all of them. */
    private void allGoHome() {
        final NativeAim.War war = getWar();
        if (war != null && !this.goingHome) {
            // Nothing won, then it was a failure
            if (!isGathering() && war.won <= this.won) war.failed++;
            war.nextParty = now() + NativeAIPlayer.TURNS_BETWEEN_PARTIES;
        }
        for (IndianRaidMission m : getParty()) m.goingHome = true;
        this.goingHome = true;
    }

    /**
     * The answer to the demand.
     *
     * @param result True if they got what they asked for.
     */
    public void setSucceeded(boolean result) {
        if (result) allGoHome();
    }

    /** Are all of them here, or did this one wait long enough? */
    private boolean isPartyHere() {
        return now() - this.arrivedTurn >= WAIT_TURNS
            || all(getParty(), m -> m.getUnit().hasTile()
                && m.getUnit().getTile().getDistanceTo(this.town.getTile()) <= 2);
    }

    /** Would this one dare to attack who he sees there? */
    private boolean dares(boolean loot) {
        final Unit unit = getUnit(),
            defender = this.town.getTile().getDefendingUnit(unit);
        if (defender == null) return true;
        final CombatModel cm = getGame().getCombatModel();
        // Not every chief sees well how strong others are
        return cm.calculateCombatOdds(unit, defender).win * 100
            >= NativeStrategy.misjudge(getPlayer(), (this.kind == Kind.WAR)
                ? WAR_ODDS : (loot) ? ANGRY_ODDS : HATEFUL_ODDS);
    }

    /**
     * Does a settlement want to raid a player at all?  Those who are not
     * angry any more turn back, also when they are under way.
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @return True if so.
     */
    public static boolean isAngry(IndianSettlement is, Player player) {
        return NativeStrategy.wantsRaid(is, player);
    }

    /**
     * Why would this mission be invalid with the given AI unit?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A reason for invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit) {
        final String reason = invalidAIUnitReason(aiUnit);
        if (reason != null) return reason;
        final IndianSettlement home = aiUnit.getUnit().getHomeIndianSettlement();
        return (home == null || home.isDisposed()) ? "home-destroyed" : null;
    }

    /**
     * Why would this mission be invalid with the given AI unit and location?
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param loc The {@code Location} to check.
     * @return A reason for invalidity, or null if none found.
     */
    public static String invalidMissionReason(AIUnit aiUnit, Location loc) {
        final String reason = invalidMissionReason(aiUnit);
        return (reason != null) ? reason
            : (loc instanceof Colony) ? invalidTargetReason(loc)
            // Their own home, or since alpha 10 a village of others
            : (loc instanceof IndianSettlement)
            ? invalidTargetReason(loc)
            : Mission.TARGETINVALID;
    }


    // Implement Mission
    //   Inherit dispose, getBaseTransportPriority, isOneTime

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTransportDestination() {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location getTarget() {
        return (this.goingHome || isTownGone()) ? getHome() : this.town;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setTarget(Location target) {
        if (target instanceof Settlement) this.town = (Settlement)target;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location findTarget() {
        return getTarget();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String invalidReason() {
        return (now() - this.startTurn > 2 * MAX_TURNS) ? "lost-the-way"
            : (isGathering() && this.gather.isDisposed()) ? "home-destroyed"
            : invalidMissionReason(getAIUnit(), getTarget());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Mission doMission(LogBuilder lb) {
        lb.add(tag);
        final String reason = invalidReason();
        if (reason != null) return lbFail(lb, false, reason);
        // It is all over there, or he has what he came for
        if (!this.goingHome && (isTownGone() || getUnit().hasGoodsCargo())) {
            if (this.kind == Kind.WAR && isTownGone()) allGoHome();
            this.goingHome = true;
        }
        if (!this.goingHome) {
            final NativeAim.War war = getWar();
            if (now() - this.startTurn > MAX_TURNS) {
                if (this.kind == Kind.WAR) allGoHome();
                this.goingHome = true;
            } else if (this.kind == Kind.WAR) {
                if (war == null || !getPlayer().atWarWith(this.town.getOwner())) {
                    lb.add(", the war is over");
                    allGoHome();
                } else if (!isGathering() && 2 * (war.lost - this.lost) >= this.size) {
                    lb.add(", too many dead");
                    allGoHome();
                }
            } else if ((this.kind == Kind.HOTHEADS || this.kind == Kind.AVENGERS
                    || this.kind == Kind.REVENGE)
                ? getPlayer().getStance(this.town.getOwner()) == Stance.ALLIANCE
                : !isAngry(getHome(), this.town.getOwner())) {
                lb.add(", not angry any more");
                allGoHome();
            }
        }
        if (!this.goingHome && isGathering() && !hasLeft(lb)) return lbWait(lb);
        return (this.goingHome) ? goHome(lb) : raid(lb);
    }

    /**
     * Go to where the party gathers.  They leave when all are there, or
     * after some turns with who is.
     *
     * @return True if they are on their way to the colony now.
     */
    private boolean hasLeft(LogBuilder lb) {
        if (!isHere(this)) {
            travelToTarget(this.gather,
                CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
            if (getUnit().isDisposed() || !isHere(this)) return false;
        }
        final List<IndianRaidMission> all = transform(getParty(), m ->
            m.gather == this.gather), here = transform(all, this::isHere);
        if (here.size() < all.size()
            && now() - this.startTurn < GATHER_TURNS) return false;
        final NativeAim.War war = getWar();
        if (here.size() < LEAST) { // Hardly anybody came
            allGoHome();
            return true;
        }
        for (IndianRaidMission m : all) {
            m.gather = null;
            m.startTurn = now();
            m.size = here.size();
            m.lost = war.lost;
            m.won = war.won;
            m.goingHome = !here.contains(m);
        }
        return true;
    }

    /** Is this one where they gather? */
    private boolean isHere(IndianRaidMission m) {
        return m.getUnit().hasTile() && m.getUnit().getTile()
            .getDistanceTo(this.gather.getTile()) <= 1;
    }

    private Mission raid(LogBuilder lb) {
        final AIUnit aiUnit = getAIUnit();
        final Unit unit = getUnit();
        final IndianSettlement is = getHome();
        final Player victim = this.town.getOwner();
        final Unit.MoveType mt = travelToTarget(this.town,
            CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
        switch (mt) {
        case MOVE_HIGH_SEAS: case MOVE_NO_MOVES: case MOVE_ILLEGAL:
            return lbWait(lb);

        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);

        case MOVE_NO_TILE:
            return this;

        case ATTACK_UNIT: case ATTACK_SETTLEMENT:
            break;

        default:
            return lbMove(lb, mt);
        }

        final Direction d = unit.getTile().getDirection(this.town.getTile());
        if (d == null) { // Something else is in the way
            final Location blocker = resolveBlockage(aiUnit, this.town);
            if (blocker == null) {
                moveRandomly(tag, null);
                return lbWait(lb);
            }
            AIMessage.askAttack(aiUnit,
                unit.getTile().getDirection(blocker.getTile()));
            return lbAttack(lb, blocker);
        }

        // At the gates
        if (this.arrivedTurn < 0) this.arrivedTurn = now();
        final boolean loot = is.comesForLoot(victim),
            impatient = this.kind == Kind.IMPATIENT,
            avengers = this.kind == Kind.AVENGERS,
            hotheads = this.kind == Kind.HOTHEADS || this.kind == Kind.REVENGE
                || avengers || victim.isIndian();
        if (!impatient && !isPartyHere()) return lbWait(lb, ", for the others");
        if (loot && !hotheads && (impatient || this.kind == Kind.USUAL)
            && now() - this.startTurn < WARNING_TURNS) {
            return lbWait(lb, ", they were warned just now");
        }
        if (impatient) {
            if (loot && this.demandTurn < 0) {
                tell("nativeWarParty.impatient", is.getName());
                for (IndianRaidMission m : getParty()) m.demandTurn = now();
            }
        } else if (this.demandTurn == now()) {
            return lbWait(lb, ", for an answer");
        } else if (none(getParty(), m -> m.dares(loot))) {
            if (!hotheads && this.kind != Kind.WAR) {
                tell("nativeWarParty.turnedBack", is.getName());
            }
            allGoHome();
            return lbWait(lb, ", too strong: ", this.town);
        }
        if (loot && !hotheads && this.demandTurn < 0) {
            final Colony colony = (Colony)this.town;
            final Goods goods = IndianDemandMission.selectGoods(aiUnit, colony);
            final int gold = (victim.getGold() + 19) / 20;
            if (goods == null && gold <= 0) { // Nothing to get here
                allGoHome();
                return lbWait(lb, ", poor ", colony);
            }
            for (IndianRaidMission m : getParty()) m.demandTurn = now();
            if (this.kind == Kind.FORGOTTEN) {
                tell("nativeWarParty.forgotten", is.getName());
            }
            AIMessage.askIndianDemand(getAIPlayer(), unit, colony,
                (goods == null) ? null : goods.getType(),
                (goods == null) ? gold : goods.getAmount(), null);
            return lbWait(lb, ", demand made at ", colony);
        }

        // Once is enough for loot, and who has it takes it home
        final Settlement target = this.town;
        if (avengers && this.demandTurn < 0) {
            tell("nativeWarParty.avengers", unit.getName());
            for (IndianRaidMission m : getParty()) m.demandTurn = 0;
        }
        // An angry village of an ally: the chief is ashamed of it
        final boolean ashamed = getPlayer().getStance(victim) == Stance.ALLIANCE
            && !this.apologised;
        if (ashamed) {
            tell("nativeWarParty.apology", is.getName());
            for (IndianRaidMission m : getParty()) m.apologised = true;
        }
        AIMessage.askAttack(aiUnit, d);
        if (loot || avengers || (!unit.isDisposed() && unit.hasGoodsCargo())
            || (this.kind == Kind.WAR && ++this.attacks >= ATTACKS)) {
            if (this.kind == Kind.WAR && getParty().size() <= 1) allGoHome();
            this.goingHome = true;
        }
        return lbAttack(lb, target);
    }

    private Mission goHome(LogBuilder lb) {
        final Unit unit = getUnit();
        final IndianSettlement is = getHome();
        if (this.kind == Kind.AVENGERS && unit.getName() != null) {
            unit.setName(null); // From now on he belongs there
        }
        final Unit.MoveType mt = travelToTarget(is,
            CostDeciders.avoidSettlementsAndBlockingUnits(), lb);
        switch (mt) {
        case MOVE: // Arrived
            break;

        case MOVE_HIGH_SEAS: case MOVE_NO_MOVES: case MOVE_ILLEGAL:
            return lbWait(lb);

        case MOVE_NO_REPAIR:
            return lbFail(lb, false, AIUNITDIED);

        case MOVE_NO_TILE:
            return this;

        default:
            return lbMove(lb, mt);
        }
        lbAt(lb);
        for (Goods g : unit.getCompactGoodsList()) {
            unit.removeGoods(g.getType(), g.getAmount());
            is.addGoods(g.getType(), g.getAmount());
        }
        return lbDone(lb, false, "back home at ", is);
    }


    // Serialization

    private static final String APOLOGISED_TAG = "apologised";
    private static final String ARRIVED_TAG = "arrived";
    private static final String ATTACKS_TAG = "attacks";
    private static final String COLONY_TAG = "colony";
    private static final String DEMANDED_TAG = "demanded";
    private static final String GOING_HOME_TAG = "goingHome";
    private static final String GATHER_TAG = "gather";
    private static final String KIND_TAG = "kind";
    private static final String LOST_TAG = "lost";
    private static final String SIZE_TAG = "size";
    private static final String WON_TAG = "won";
    private static final String START_TAG = "start";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (!isTownGone()) {
            xw.writeAttribute(COLONY_TAG, this.town.getId());
        }
        xw.writeAttribute(KIND_TAG, this.kind);
        xw.writeAttribute(START_TAG, this.startTurn);
        xw.writeAttribute(ARRIVED_TAG, this.arrivedTurn);
        xw.writeAttribute(DEMANDED_TAG, this.demandTurn);
        xw.writeAttribute(GOING_HOME_TAG, this.goingHome);
        if (this.apologised) xw.writeAttribute(APOLOGISED_TAG, true);
        if (this.kind == Kind.WAR) {
            if (isGathering()) xw.writeAttribute(GATHER_TAG, this.gather.getId());
            xw.writeAttribute(SIZE_TAG, this.size);
            xw.writeAttribute(LOST_TAG, this.lost);
            xw.writeAttribute(WON_TAG, this.won);
            xw.writeAttribute(ATTACKS_TAG, this.attacks);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.town = xr.getAttribute(getGame(), COLONY_TAG,
                                    Settlement.class, (Settlement)null);
        this.kind = xr.getAttribute(KIND_TAG, Kind.class, Kind.USUAL);
        this.startTurn = xr.getAttribute(START_TAG, 0);
        this.arrivedTurn = xr.getAttribute(ARRIVED_TAG, -1);
        this.demandTurn = xr.getAttribute(DEMANDED_TAG, -1);
        this.goingHome = xr.getAttribute(GOING_HOME_TAG, false);
        this.apologised = xr.getAttribute(APOLOGISED_TAG, false);
        this.gather = xr.getAttribute(getGame(), GATHER_TAG,
                                      IndianSettlement.class, (IndianSettlement)null);
        this.size = xr.getAttribute(SIZE_TAG, 0);
        this.lost = xr.getAttribute(LOST_TAG, 0);
        this.won = xr.getAttribute(WON_TAG, 0);
        this.attacks = xr.getAttribute(ATTACKS_TAG, 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
