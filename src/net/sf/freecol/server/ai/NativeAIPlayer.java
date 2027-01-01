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

package net.sf.freecol.server.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.CombatModel;
import net.sf.freecol.common.model.Constants.IndianDemandAction;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.NativeAim;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.pathfinding.CostDecider;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.option.GameOptions;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.common.util.RandomChoice;
import static net.sf.freecol.common.util.RandomUtils.*;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.IndianBringGiftMission;
import net.sf.freecol.server.ai.mission.IndianDemandMission;
import net.sf.freecol.server.ai.mission.IndianRaidMission;
import net.sf.freecol.server.ai.mission.IndianTradeMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.ai.mission.UnitWanderHostileMission;
import net.sf.freecol.server.model.NativeDiplomacy;
import net.sf.freecol.server.model.NativeKnowledge;
import net.sf.freecol.server.model.NativeLife;
import net.sf.freecol.server.model.NativeRelations;
import net.sf.freecol.server.model.NativeRivalry;
import static net.sf.freecol.server.model.NativeRelations.MOOD_TURNS;
import net.sf.freecol.server.model.NativeStrategy;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;


/**
 * Objects of this class contains AI-information for a single {@link
 * Player} and is used for controlling this player.
 *
 * The method {@link #startWorking} gets called by the
 * {@link AIInGameInputHandler} when it is this player's turn.
 */
public final class NativeAIPlayer extends MissionAIPlayer {

    private static final Logger logger = Logger.getLogger(NativeAIPlayer.class.getName());

    public static final int MAX_DISTANCE_TO_BRING_GIFTS = 5;

    public static final int MAX_NUMBER_OF_GIFTS_BEING_DELIVERED = 1;

    public static final int MAX_DISTANCE_TO_MAKE_DEMANDS = 5;

    public static final int MAX_NUMBER_OF_DEMANDS = 1;

    /** How far away a colony can be that they raid, in tiles. */
    private static final int MAX_DISTANCE_TO_RAID = 8;

    /** How many turns to the next raid, for the usual character. */
    private static final int TURNS_BETWEEN_RAIDS = 20;

    /** The least and the most braves in a raid. */
    private static final int MIN_RAIDERS = 2, MAX_RAIDERS = 4;

    /** The same for a raid on a village, where all have a bow. */
    private static final int MIN_RAIDERS_VILLAGE = 3, MAX_RAIDERS_VILLAGE = 5;

    /** One in how many parties goes for the last village of an enemy. */
    private static final int LAST_VILLAGE = 3;

    /** The chance in a turn that hotheads go, if they are in the mood, in %. */
    private static final int HOTHEADS_PERCENT = 3;

    /** The chance that the chief forgets to warn, or his braves to ask, in %. */
    private static final int FORGOTTEN_PERCENT = 15, IMPATIENT_PERCENT = 15;

    /**
     * From which turn on they can go on a raid again.  Not set here,
     * that would undo what the constructor of the parent has read.
     */
    private int nextRaidTurn;

    /** How many turns to the next war party. */
    public static final int TURNS_BETWEEN_PARTIES = 10;

    /** The chance that somebody does not turn up, in %. */
    private static final int ABSENT_PERCENT = 10;

    /** How near an enemy has to be to a colony of an ally, in tiles. */
    private static final int BESIEGED = 1;

    /** How much rather they fight near the settlements of their ally. */
    private static final int FOR_ALLY = 3;

    /** From which turn on they can propose a treaty again, likewise. */
    private int nextTalkTurn;

    /** How many turns to the next proposal, and one in how many to wait. */
    private static final int TURNS_BETWEEN_TALKS = 20, TALK_CHANCE = 3;

    /**
     * Debug helper to keep track of why/what the units are doing.
     * Do not serialize.
     */
    private final java.util.Map<Unit, String> reasons = new HashMap<>();


    /**
     * Creates a new {@code AIPlayer}.
     *
     * @param aiMain The main AI-class.
     * @param player The player that should be associated with this
     *            {@code AIPlayer}.
     */
    public NativeAIPlayer(AIMain aiMain, Player player) {
        super(aiMain, player);

        this.initialized = getPlayer() != null;
    }

    /**
     * Creates a new {@code AIPlayer}.
     *
     * @param aiMain The main AI-object.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered during parsing.
     */
    public NativeAIPlayer(AIMain aiMain,
                          FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, xr);

        this.initialized = getPlayer() != null;
    }


    /**
     * Simple initialization of AI missions given that we know the starting
     * conditions.
     *
     * @param lb A {@code LogBuilder}  to log to.
     */
    private void initializeMissions(LogBuilder lb) {
        final Player player = getPlayer();
        lb.add("\n  Initialize");

        // Give defensive missions up to the minimum expected defence,
        // leave the rest with the default wander-hostile mission.
        for (IndianSettlement is : player.getIndianSettlementList()) {
            List<Unit> units = is.getAllUnitsList();
            final int stay = Math.max(is.getRequiredDefenders(),
                                      getWorkersAtHome(is));
            while (units.size() > stay) {
                Unit u = units.remove(0);
                takeArms(u, is);
                AIUnit aiu = getAIUnit(u);
                Mission m = getWanderHostileMission(aiu);
                if (m != null) lb.add(" ", m);
            }
            for (Unit u : units) {
                AIUnit aiu = getAIUnit(u);
                Mission m = getDefendSettlementMission(aiu, is);
                if (m != null) lb.add(" ", m);
            }
        }
    }

    /**
     * Determines the stances towards each player.
     * That is: should we declare war?
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void determineStances(LogBuilder lb) {
        final Player player = getPlayer();
        lb.mark();

        for (Player p : getGame().getLivePlayerList(player)) {
            Stance newStance = determineStance(p);
            if (newStance != player.getStance(p)) {
                getAIMain().getFreeColServer().getInGameController()
                    .changeStance(player, newStance, p, true);
                lb.add(" ", p.getDebugName(), "->", newStance, ", ");
            }
        }
        if (lb.grew("\n  Stance changes:")) lb.shrink(", ");
    }

    /**
     * The chief sends a messenger with a proposal to one of the
     * Europeans, now and then and if there is a reason for it.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void proposeTreaty(LogBuilder lb) {
        final Player player = getPlayer();
        final int turn = getGame().getTurn().getNumber();
        if (turn < this.nextTalkTurn
            || randomInt(logger, "Talk", getAIRandom(), TALK_CHANCE) != 0) {
            pleadForPeace(lb);
            return;
        }
        final List<Player> all = getGame().getLivePlayerList(player);
        randomShuffle(logger, "Talk to", all, getAIRandom());
        for (Player p : all) {
            if (p.isIndian()) {
                final NativeRivalry.Pact pact = NativeRivalry.getProposal(player, p);
                if (pact == null) continue;
                offer(pact, p, lb);
                return;
            }
            final DiplomaticTrade dt
                = NativeDiplomacy.propose(player, p, getAIRandom());
            if (offer(dt, p, lb)) return;
        }
    }

    /** Let a messenger bring a proposal to other natives. */
    private void offer(NativeRivalry.Pact pact, Player p, LogBuilder lb) {
        waitWithTalks();
        lb.add("\n  Proposes ", pact, " to ", p.getDebugName());
        NativeRivalry.propose((ServerPlayer)getPlayer(), (ServerPlayer)p, pact);
    }

    private void waitWithTalks() {
        this.nextTalkTurn = getGame().getTurn().getNumber()
            + ((getPlayer().getAim().getGoal() == NativeAim.Goal.TRADE)
                ? TURNS_BETWEEN_TALKS / 2 : TURNS_BETWEEN_TALKS);
    }

    /** Let a messenger bring a proposal. */
    private boolean offer(DiplomaticTrade dt, Player p, LogBuilder lb) {
        final Player player = getPlayer();
        if (dt == null || !getAIMain().getFreeColServer().getInGameController()
            .offerPeace((ServerPlayer)player, (ServerPlayer)p, dt)) return false;
        waitWithTalks();
        lb.add("\n  Proposes ", dt, " to ", p.getDebugName());
        logger.info(player.getName() + " propose " + dt + " to " + p.getName());
        return true;
    }

    /** Who had enough of a war does not wait to say so. */
    private void pleadForPeace(LogBuilder lb) {
        final Player player = getPlayer();
        final int turn = getGame().getTurn().getNumber();
        for (Player p : getGame().getLivePlayerList(player)) {
            final NativeAim.War war = player.getAim().getWar(p);
            if (war == null || turn < war.nextPlea
                || !NativeStrategy.isLosing(player, p)) continue;
            war.nextPlea = turn + MOOD_TURNS;
            if (p.isIndian()) { // They want it, whatever their mood
                offer(NativeRivalry.Pact.PEACE, p, lb);
                return;
            }
            if (offer(NativeDiplomacy.propose(player, p, getAIRandom()), p, lb)) return;
        }
    }

    /**
     * See what the nation wants, and tell a neighbour when he comes too
     * near.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void setGoal(LogBuilder lb) {
        final Player warned = NativeStrategy.turn(getPlayer(), getAIRandom());
        lb.add("\n  Wants ", getPlayer().getAim().getGoal());
        // Among natives it is a demand: they offer nothing (alpha 10)
        if (warned != null && !warned.isIndian()) {
            offer(NativeDiplomacy.proposeBorder(getPlayer(), warned), warned, lb);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Stance determineStance(Player other) {
        return (getBoundStance(other) != null)
            ? super.determineStance(other)
            : NativeRelations.getStance(getPlayer(), other);
    }

    /**
     * Takes the necessary actions to secure the settlements.
     * This is done by making new military units or to give existing
     * units new missions.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void secureSettlements(LogBuilder lb) {
        List<IndianSettlement> settlements
            = getPlayer().getIndianSettlementList();
        for (IndianSettlement is : settlements) {
            lb.mark();
            equipBraves(is, lb);
            secureIndianSettlement(is, lb);
            if (lb.grew("\n  At ", is.getName())) lb.shrink(", ");
        }
    }

    /**
     * Greedily equips braves with horses and muskets.
     *
     * Public for the test suite.
     *
     * @param is The {@code IndianSettlement} where the equipping occurs.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void equipBraves(IndianSettlement is, LogBuilder lb) {
        // Prioritize promoting partially equipped units to full dragoon
        final Comparator<Unit> comp = getGame().getCombatModel()
            .getMilitaryStrengthComparator();
        final Role unarmed = getSpecification().getDefaultRole();
        // Those on guard keep their arms, see getWorkersAtHome.  Who has
        // some already goes first, else they would change places.
        final List<Unit> guards = new ArrayList<>();
        if (getPlayer().getAim().getGoal() == NativeAim.Goal.GUARD) {
            for (Unit u : is.getUnitList()) {
                if (isAtHome(u, is)) guards.add(u);
            }
            guards.sort(Comparator.<Unit>comparingInt(u ->
                    (u.isOffensiveUnit()) ? 0 : 1));
            guards.subList(Math.min(guards.size(), getWarriors(is)),
                           guards.size()).clear();
        }
        for (Unit u : sort(is.getAllUnitsList(), comp)) {
            // Those who stay to work put their arms in the store, where
            // they are at hand when the settlement is attacked.
            if (!guards.contains(u) && isAtHome(u, is)) {
                if (!u.hasDefaultRole()) getAIUnit(u).equipForRole(unarmed);
                continue;
            }
            Role r = is.canImproveUnitMilitaryRole(u);
            if (r != null) {
                Role old = u.getRole();
                if (getAIUnit(u).equipForRole(r) && u.getRole() != old) {
                    lb.add(u, " upgraded from ", old.getSuffix(), ", ");
                }
            }
        }
    }

    /** Does he stay in a settlement, and not just pass by? */
    private boolean isAtHome(Unit u, IndianSettlement is) {
        final AIUnit aiu = getAIUnit(u);
        final DefendSettlementMission dm = (aiu == null) ? null
            : aiu.getMission(DefendSettlementMission.class);
        return u.getLocation() == is && dm != null && dm.getTarget() == is;
    }

    /**
     * How many people stay to work the land?  Some go out as warriors,
     * more of them when there is war; see {@link NativeCharacter}.
     *
     * @param is The {@code IndianSettlement}.
     * @return The number to keep.
     */
    private int getWorkersAtHome(IndianSettlement is) {
        final int people = is.getOwnedUnitList().size();
        // On guard they stay at home, but do not work
        return (getPlayer().getAim().getGoal() == NativeAim.Goal.GUARD) ? people
            : people - getWarriors(is);
    }

    /** How many warriors does a settlement have now? */
    private int getWarriors(IndianSettlement is) {
        final Player player = getPlayer();
        return NativeStrategy.getWarriors(player, is.getOwnedUnitList().size(),
            any(getGame().getLivePlayers(player),
                p -> player.atWarWith(p) && NativeStrategy.hasMet(is, p)));
    }

    /**
     * Take the best arms that a settlement has in store.
     *
     * @param unit The {@code Unit} to arm.
     * @param is The {@code IndianSettlement}.
     * @return True if the unit can attack.
     */
    private boolean takeArms(Unit unit, IndianSettlement is) {
        if (!unit.isOffensiveUnit() && unit.getTile() == is.getTile()) {
            final Role r = is.canImproveUnitMilitaryRole(unit);
            if (r != null) getAIUnit(unit).equipForRole(r);
        }
        return unit.isOffensiveUnit();
    }

    /**
     * Takes the necessary actions to secure an indian settlement
     *
     * Public for the test suite.
     *
     * @param is The {@code IndianSettlement} to secure.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void secureIndianSettlement(final IndianSettlement is,
                                       LogBuilder lb) {
        final AIMain aiMain = getAIMain();
        final Player player = getPlayer();
        final CombatModel cm = getGame().getCombatModel();
        final int minimumDefence = is.getMinimumPopulation() - 1;
        DefendSettlementMission dm;

        // Collect native units and defenders
        List<Unit> units = is.getAllUnitsList();
        List<Unit> defenders = new ArrayList<>();
        for (Unit u : is.getOwnedUnitList()) {
            if (!units.contains(u)) units.add(u);
        }

        // Collect the current defenders
        for (Unit u : new ArrayList<>(units)) {
            AIUnit aiu = aiMain.getAIUnit(u);
            if (aiu == null) {
                units.remove(u);
            } else if ((dm = aiu.getMission(DefendSettlementMission.class)) != null
                && dm.getTarget() == is) {
                defenders.add(u);
                units.remove(u);
            } else if (Mission.invalidNewMissionReason(aiu) != null) {
                units.remove(u);
            }
        }

        // Collect threats and other potential defenders
        final HashMap<Tile, Double> threats = new HashMap<>();
        Player enemy;
        Tension tension;
        for (Tile t : is.getTile().getSurroundingTiles(is.getRadius() + 1)) {
            if (!t.isLand() || t.getFirstUnit() == null) {
                ; // Do nothing
            } else if ((enemy = t.getFirstUnit().getOwner()) == player) {
                // Its one of ours!
                for (Unit u : t.getUnitList()) {
                    AIUnit aiu;
                    if (defenders.contains(u) || units.contains(u)
                        || (aiu = aiMain.getAIUnit(u)) == null) {
                        ; // Do nothing
                    } else if ((dm = aiu.getMission(DefendSettlementMission.class)) != null
                        && dm.getTarget() == is) {
                        defenders.add(u);
                    } else if (Mission.invalidNewMissionReason(aiu) == null) {
                        units.add(u);
                    }
                }
            } else if ((tension = is.getAlarm(enemy)) == null
                || tension.getLevel().compareTo(Tension.Level.CONTENT) <= 0) {
                ; // Not regarded as a threat
            } else {
                // Evaluate the threat
                double threshold, bonus, value = 0.0;
                if (tension.getLevel().compareTo(Tension.Level.DISPLEASED) <= 0) {
                    threshold = 1.0;
                    bonus = 0.0f;
                } else {
                    threshold = 0.0;
                    bonus = (float)tension.getLevel().ordinal()
                        - Tension.Level.CONTENT.ordinal();
                }
                value += sumDouble(t.getUnits(),
                                   u -> cm.getOffencePower(u, is) > threshold,
                                   u -> cm.getOffencePower(u, is) + bonus);
                if (value > 0.0) threats.put(t, value);
            }
        }

        // Sort the available units by proximity to the settlement.
        // Simulates favouring the first warriors found by outgoing messengers.
        // Also favour units native to the settlement.
        final int homeBonus = 3;
        final Tile isTile = is.getTile();
        final Comparator<Unit> isComparator = cachingIntComparator(u -> {
                final Tile t = u.getTile();
                return t.getDistanceTo(isTile)
                    - ((u.getHomeIndianSettlement() == is) ? homeBonus : 0);
            });

        // Do we need more or less defenders?
        int needed = Math.max(minimumDefence, getWorkersAtHome(is))
            + threats.size();
        if (defenders.size() < needed) { // More needed, call some in.
            units.sort(isComparator);
            while (!units.isEmpty()) {
                Unit u = units.remove(0);
                AIUnit aiu = aiMain.getAIUnit(u);
                Mission m = getDefendSettlementMission(aiu, is);
                if (m != null) {
                    lb.add(m, ", ");
                    defenders.add(u);
                    if (defenders.size() >= needed) break;
                }
            }
        } else if (defenders.size() > needed) { // Less needed, release them
            defenders.sort(isComparator.reversed());
            while (defenders.size() > needed) {
                final Unit u = defenders.remove(0);
                units.add(u);
                // Who leaves the work goes as a warrior
                if (takeArms(u, is)) {
                    Mission m = getWanderHostileMission(aiMain.getAIUnit(u));
                    if (m != null) lb.add(m, ", ");
                }
            }
        }

        // Hand out what arms there are to those who may have to fight.
        if (!threats.isEmpty()) {
            for (Unit u : units) takeArms(u, is);
        }

        // Sort threat tiles by threat value.
        final Comparator<Tile> threatComp
            = Comparator.<Tile>comparingDouble(t -> threats.get(t));
        List<Tile> threatTiles = sort(threats.keySet(), threatComp);

        if (!defenders.isEmpty()) {
            lb.add(" defend with:");
            for (Unit u : defenders) lb.add(" ", u);
            lb.add(" minimum=", minimumDefence,
                   " threats=", threats.size(), ", ");
        }

        // Assign units to attack the threats, greedily chosing closest unit.
        while (!threatTiles.isEmpty() && !units.isEmpty()) {
            Tile tile = threatTiles.remove(0);
            final ToIntFunction<Unit> score = cacheInt(u ->
                u.getTile().getDistanceTo(tile));
            final Predicate<Unit> validPred = u ->
                UnitSeekAndDestroyMission.invalidMissionReason(aiMain.getAIUnit(u),
                    tile.getDefendingUnit(u)) == null
                && score.applyAsInt(u) >= 0;
            final Comparator<Unit> scoreComp = Comparator.comparingInt(score);
            Unit unit = minimize(units, validPred, scoreComp);
            if (unit == null) continue; // Declined to attack.
            units.remove(unit);
            AIUnit aiUnit = aiMain.getAIUnit(unit);
            Unit target = tile.getDefendingUnit(unit);
            Mission m = getSeekAndDestroyMission(aiUnit, target);
            if (m != null) lb.add(m, ", ");
        }
    }

    /**
     * Gives a mission to all units.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void giveNormalMissions(LogBuilder lb) {
        final Player player = getPlayer();
        List<AIUnit> aiUnits = getAIUnits();

        lb.mark();
        List<AIUnit> done = new ArrayList<>(aiUnits.size());
        reasons.clear();
        for (AIUnit aiUnit : aiUnits) {
            final Unit unit = aiUnit.getUnit();
            Mission m = aiUnit.getMission();

            if (!unit.isInitialized() || unit.isDisposed()) {
                reasons.put(unit, "Invalid");

            } else if (NativeLife.isMigrant(unit)) {
                // On the move to (found) a settlement: the server moves it.
                if (m != null) aiUnit.changeMission(null);
                reasons.put(unit, "Migrant");

            } else if (m != null && m.isValid() && !m.isOneTime()) {
                reasons.put(unit, "Valid");

            } else { // Unit needs a mission
                continue;
            }
            done.add(aiUnit);
        }
        aiUnits.removeAll(done);
        done.clear();

        for (AIUnit aiUnit : aiUnits) {
            final Unit unit = aiUnit.getUnit();
            final Settlement settlement = unit.getSettlement();
            final IndianSettlement is = unit.getHomeIndianSettlement();
            Mission m = aiUnit.getMission();
            
            if (settlement != null && settlement.getUnitCount()
                + settlement.getTile().getUnitCount() <= 1) {
                // First see to local settlement defence
                if (!(m instanceof DefendSettlementMission)
                    || m.getTarget() != settlement) {
                    m = getDefendSettlementMission(aiUnit, settlement);
                    if (m == null) continue;
                    lb.add(m, ", ");
                }
                reasons.put(unit, "Defend-" + settlement.getName());

            } else if (is != null && unit.getTile() != is.getTile()
                && is.canImproveUnitMilitaryRole(unit) != null) {
                // Go home for new equipment if the home settlement has it
                if (!(m instanceof DefendSettlementMission)
                    || m.getTarget() != is) {
                    m = getDefendSettlementMission(aiUnit, is);
                    if (m == null) continue;
                    lb.add(m, ", ");
                }
                reasons.put(unit, "Equip-" + is.getName());

            } else {
                // Go out looking for trouble
                if (!(m instanceof UnitWanderHostileMission)) {
                    m = getWanderHostileMission(aiUnit);
                    if (m == null && is != null) { // Unarmed: go and work
                        m = getDefendSettlementMission(aiUnit, is);
                    }
                    if (m == null) continue;
                    lb.add(m, ", ");
                }
                reasons.put(unit, "Patrol");
            }
            done.add(aiUnit);
        }
        aiUnits.removeAll(done);
        done.clear();

        // Log
        if (lb.grew("\n  Mission changes: ")) lb.shrink(", ");
        if (!aiUnits.isEmpty()) {
            lb.add("\n  Free Land Units:");
            for (AIUnit aiu : aiUnits) lb.add(" ", aiu.getUnit());
        }
        lb.add("\n  Missions(settlements=", player.getSettlementCount(), ")");
        logMissions(reasons, lb);
    }

    /**
     * Brings gifts to nice players with nearby colonies.
     *
     * @param randoms An array of random percentages.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void bringGifts(int[] randoms, LogBuilder lb) {
        final Player player = getPlayer();
        final CostDecider cd = CostDeciders.numberOfLegalTiles();
        final int giftPercent = getSpecification()
            .getPercentage(GameOptions.GIFT_PROBABILITY)
            * NativeCharacter.of(player).getGiftPercent() / 100;
        int randomIdx = 0;
        lb.mark();

        for (IndianSettlement is : player.getIndianSettlementList()) {
            // Do not bring gifts all the time.
            if (randoms[randomIdx++] >= giftPercent) continue;

            // Check if the settlement has anything to give.
            Goods gift = is.getRandomGift(getAIRandom());
            if (gift == null) continue;

            // Check if there are available units, and if there are already
            // enough missions in operation.
            List<Unit> availableUnits = new ArrayList<>();
            int alreadyAssignedUnits = 0;
            for (Unit ou : is.getOwnedUnitList()) {
                AIUnit aiu = getAIUnit(ou);
                if (aiu == null) {
                    continue;
                } else if (aiu.hasMission(IndianBringGiftMission.class)) {
                    alreadyAssignedUnits++;
                } else if (Mission.invalidNewMissionReason(aiu) == null) {
                    availableUnits.add(ou);
                }
            }
            if (alreadyAssignedUnits > MAX_NUMBER_OF_GIFTS_BEING_DELIVERED) {
                lb.add(is.getName(), " has ", alreadyAssignedUnits, 
                       " already, ");
                continue;
            } else if (availableUnits.isEmpty()) {
                lb.add(is.getName(), " has no gift units, ");
                continue;
            }
            // Pick a random available capable unit.
            Unit unit = null;
            AIUnit aiUnit = null;
            Tile home = is.getTile();
            while (unit == null && !availableUnits.isEmpty()) {
                Unit u = availableUnits.get(randomInt(logger, "Gift unit",
                        getAIRandom(), availableUnits.size()));
                availableUnits.remove(u);
                aiUnit = getAIUnit(u);
                if (IndianBringGiftMission.invalidMissionReason(aiUnit) == null
                    && u.findPath(u.getTile(), home, null, cd, null) != null) {
                    unit = u;
                }
            }
            if (unit == null) {
                lb.add(is.getName(), " found no gift unit, ");
                continue;
            }

            // Collect nearby colonies.  Filter out ones which are uncontacted,
            // unreachable or otherwise unsuitable.  Score the rest on alarm
            // and distance.
            List<RandomChoice<Colony>> nearbyColonies = new ArrayList<>();
            for (Tile t : home.getSurroundingTiles(MAX_DISTANCE_TO_BRING_GIFTS)) {
                Colony c = t.getColony();
                PathNode path;
                if (c == null
                    || !is.hasContacted(c.getOwner())
                    || !NativeKnowledge.knows(player, c)
                    || !NativeRelations.will(is, c.getOwner(),
                                             NativeRelations.Effect.GIFT)
                    || IndianBringGiftMission.invalidMissionReason(aiUnit, c) != null
                    || (path = unit.findPath(home, c.getTile(),
                                             null, cd, null)) == null) continue;
                int alarm = Math.max(1, is.getAlarm(c.getOwner()).getValue());
                nearbyColonies.add(new RandomChoice<>(c,
                        1000000 / alarm / (1 + path.getTotalTurns())));
            }

            // If there are any suitable colonies, pick a random one
            // to send a gift to.
            if (nearbyColonies.isEmpty()) {
                lb.add(is.getName(), " found no gift colonies, ");
                continue;
            }
            Colony target = RandomChoice.getWeightedRandom(logger,
                "Choose gift colony", nearbyColonies, getAIRandom());
            if (target == null) {
                throw new RuntimeException("No gift target: " + this);
            }

            // Send the unit.
            Mission m = new IndianBringGiftMission(getAIMain(), aiUnit, target);
            lb.add(m, " gift from ", is.getName(),
                   " to ", target.getName(), ", ");
        }
        if (lb.grew("\n  Gifts: ")) lb.shrink(", ");
    }

    /**
     * Send people out to barter what a settlement has plenty of for
     * what it wants.
     *
     * @param randoms An array of random percentages.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void sendTraders(int[] randoms, LogBuilder lb) {
        final int tradePercent = NativeStrategy.getTradePercent(getPlayer());
        int randomIdx = 0;
        lb.mark();
        for (IndianSettlement is : getPlayer().getIndianSettlementList()) {
            if (randoms[randomIdx++] >= tradePercent
                || is.getUnitCount() <= NativeStrategy.getHomeKeepers(getPlayer())
                || any(is.getOwnedUnitList(), u -> getAIUnit(u) != null
                    && getAIUnit(u).hasMission(IndianTradeMission.class))) continue;
            final Unit unit = find(is.getUnitList(), u -> getAIUnit(u) != null
                && u.getMovesLeft() > 0 && !u.hasGoodsCargo()
                && !NativeLife.isMigrant(u)
                && IndianTradeMission.invalidMissionReason(getAIUnit(u)) == null);
            if (unit == null) continue;
            final IndianTradeMission.Trip trip
                = IndianTradeMission.findTrip(is, unit);
            if (trip == null) continue;
            lb.add(new IndianTradeMission(getAIMain(), getAIUnit(unit), trip),
                   " from ", is.getName(), " to ", trip.getPartner().getName(), ", ");
        }
        if (lb.grew("\n  Barter: ")) lb.shrink(", ");
    }

    /**
     * Demands tribute from nasty players with nearby colonies.
     *
     * @param randoms An array of random percentages.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void demandTribute(int[] randoms, LogBuilder lb) {
        final Player player = getPlayer();
        final CostDecider cd = CostDeciders.numberOfLegalTiles();
        final Settlement thorn = NativeStrategy.getThorn(player);
        final int demandPercent = getSpecification()
            .getPercentage(GameOptions.DEMAND_PROBABILITY)
            * NativeCharacter.of(player).getDemandPercent() / 100;
        int randomIdx = 0;
        lb.mark();

        for (IndianSettlement is : player.getIndianSettlementList()) {
            // Do not demand tribute all of the time.
            if (randoms[randomIdx++] >= demandPercent) continue;

            // Check if there are available units, and if there are already
            // enough missions in operation.
            List<Unit> availableUnits = new ArrayList<>();
            int alreadyAssignedUnits = 0;
            for (Unit ou : is.getOwnedUnitList()) {
                AIUnit aiu = getAIUnit(ou);
                if (Mission.invalidNewMissionReason(aiu) == null) {
                    if (aiu.hasMission(IndianDemandMission.class)) {
                        alreadyAssignedUnits++;
                    } else {
                        availableUnits.add(ou);
                    }
                }
            }
            if (alreadyAssignedUnits > MAX_NUMBER_OF_DEMANDS) {
                lb.add(is.getName(), " has ", alreadyAssignedUnits,
                       " already, ");
                continue;
            } else if (availableUnits.isEmpty()) {
                lb.add(is.getName(), " has no demand units, ");
                continue;
            }
            // Pick a random available capable unit.
            Tile home = is.getTile();
            Unit unit = null;
            AIUnit aiUnit = null;
            while (unit == null && !availableUnits.isEmpty()) {
                Unit u = availableUnits.get(randomInt(logger, "Demand unit",
                        getAIRandom(), availableUnits.size()));
                availableUnits.remove(u);
                aiUnit = getAIUnit(u);
                if (IndianDemandMission.invalidMissionReason(aiUnit) == null
                    && u.findPath(u.getTile(), home, null, cd, null) != null) {
                    unit = u;
                }
            }
            if (unit == null) {
                lb.add(is.getName(), " found no demand unit, ");
                continue;
            }

            takeArms(unit, is); // Nobody listens to the unarmed

            // Collect nearby colonies.  Filter out ones which are unreachable
            // or with which the settlement is on adequate terms.
            List<RandomChoice<Colony>> nearbyColonies = new ArrayList<>();
            for (Tile t : home.getSurroundingTiles(MAX_DISTANCE_TO_MAKE_DEMANDS)) {
                Colony c = t.getColony();
                PathNode path;
                if (c == null
                    || !is.hasContacted(c.getOwner())
                    || !NativeKnowledge.knows(player, c)
                    || !NativeRelations.will(is, c.getOwner(),
                                             NativeRelations.Effect.TRIBUTE)
                    || IndianDemandMission.invalidMissionReason(aiUnit, c) != null
                    || (path = unit.findPath(home, c.getTile(),
                                             null, cd, null)) == null) continue;
                int alarm = is.getAlarm(c.getOwner()).getValue();
                int defence = c.getUnitCount() + ((c.getStockade() == null) ? 1
                    : (c.getStockade().getLevel() * 10));
                int weight = 1 + alarm * (100000 / defence
                    / (1 + path.getTotalTurns()))
                    * NativeStrategy.getPreference(player, c, thorn);
                nearbyColonies.add(new RandomChoice<>(c, weight));
            }
            // If there are any suitable colonies, pick one to demand from.
            // Sometimes a random one, sometimes the weakest, sometimes the
            // most annoying.
            if (nearbyColonies.isEmpty()) {
                lb.add(is.getName(), " found no demand colonies, ");
                continue;
            }
            Colony target = RandomChoice.getWeightedRandom(logger,
                "Choose demand colony", nearbyColonies, getAIRandom());
            if (target == null) {
                lb.add(is.getName(), " found no demand target, ");
                continue;
            }

            // Send the unit.
            Mission m = new IndianDemandMission(getAIMain(), aiUnit, target);
            lb.add("At ", is.getName(), " ", m,
                   " will demand of ", target, ", ");
        }
        if (lb.grew("\n  Tribute: ")) lb.shrink(", ");
    }

    /** @return All braves that are on a raid, or on the way back. */
    public List<IndianRaidMission> getRaiders() {
        return transform(getAIUnits(),
            au -> au.hasMission(IndianRaidMission.class),
            au -> au.getMission(IndianRaidMission.class));
    }

    /**
     * Sends a party of braves from an angry settlement to a colony, or
     * to a village of other natives.  The nation has one at a time, and
     * rests in between.  Now and then a few
     * hotheads go though their settlement is not angry at all.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void sendRaiders(LogBuilder lb) {
        final Player player = getPlayer();
        final int turn = getGame().getTurn().getNumber();
        if (turn < this.nextRaidTurn || !getRaiders().isEmpty()) return;

        final boolean hot = randomInt(logger, "Hotheads", getAIRandom(), 100)
            < HOTHEADS_PERCENT;

        // The nearer and the weaker it looks from outside, the better
        final Settlement thorn = NativeStrategy.getThorn(player);
        final java.util.Map<Settlement, IndianSettlement> from = new HashMap<>();
        final List<RandomChoice<Settlement>> choices = new ArrayList<>();
        for (IndianSettlement is : player.getIndianSettlementList()) {
            if (is.getOwnedUnitList().size() < 2 * MIN_RAIDERS) continue;
            for (Tile t : is.getTile().getSurroundingTiles(MAX_DISTANCE_TO_RAID)) {
                final Settlement c = t.getSettlement();
                if (c == null || c.getOwner() == player
                    || !(c instanceof Colony || c instanceof IndianSettlement)
                    || from.containsKey(c)
                    || !NativeStrategy.hasMet(is, c.getOwner())
                    || !NativeKnowledge.knows(player, c)
                    // Hotheads leave neighbours they get along with alone
                    || !((hot && (c instanceof Colony
                            || NativeRelations.getLevel(is, c.getOwner())
                                .compareTo(Tension.Level.DISPLEASED) >= 0))
                        || IndianRaidMission.isAngry(is, c.getOwner()))
                    || !(player.atWarWith(c.getOwner())
                        || NativeRelations.will(is, c.getOwner(),
                            NativeRelations.Effect.RAID))) continue;
                from.put(c, is);
                choices.add(new RandomChoice<>(c, getWeakness(c, is)
                        * NativeStrategy.getPreference(player, c, thorn)));
            }
        }
        while (!choices.isEmpty()) {
            final Settlement target = RandomChoice.getWeightedRandom(logger,
                "Choose raid target", choices, getAIRandom());
            choices.removeIf(c -> c.getObject() == target);
            final IndianSettlement is = from.get(target);
            final boolean angry = IndianRaidMission.isAngry(is, target.getOwner());
            if (sendParty(is, target, (!angry) ? IndianRaidMission.Kind.HOTHEADS
                    : (player.getAim().is(NativeAim.Goal.REVENGE, target.getOwner()))
                    ? IndianRaidMission.Kind.REVENGE : getRaidKind()) <= 0) continue;
            this.nextRaidTurn = turn + TURNS_BETWEEN_RAIDS * 100
                / NativeCharacter.of(player).getRaidPercent() * 100
                / NativeStrategy.getRaidPercent(player, target.getOwner());
            lb.add("\n  Raid from ", is.getName(), " to ", target.getName());
            return;
        }
    }

    /** How weak a town looks from outside, and how near it is. */
    private static int getWeakness(Settlement c, IndianSettlement is) {
        return 1 + 10000 / ((2 + c.getTile().getDistanceTo(is.getTile()))
            * (1 + 3 * NativeStrategy.getWalls(c))
            * (2 + NativeStrategy.getApparentPeople(c)));
    }

    /**
     * In a war the braves of several villages gather, and go for one
     * colony or village together.  A nation has one party at a time, those who live
     * in cities two.  With too few people there are only raids.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void sendWarParties(LogBuilder lb) {
        final Player player = getPlayer();
        final NativeAim aim = player.getAim();
        final int turn = getGame().getTurn().getNumber();
        final java.util.Set<Settlement> busy = new java.util.HashSet<>();
        for (IndianRaidMission m : getRaiders()) {
            if (m.getKind() == IndianRaidMission.Kind.WAR) busy.add(m.getTown());
        }
        if (busy.size() >= ((NativeCharacter.of(player)
                    == NativeCharacter.CITY_BUILDER) ? 2 : 1)) return;

        final Player ally = player.getEuropeanAlly();
        final Settlement thorn = NativeStrategy.getThorn(player);
        final java.util.Map<Settlement, IndianSettlement> from = new HashMap<>();
        final List<RandomChoice<Settlement>> choices = new ArrayList<>();
        for (Player p : getGame().getLivePlayerList(player)) {
            final NativeAim.War war = aim.getWar(p);
            if (war == null || !player.atWarWith(p) || turn < war.nextParty) continue;
            final List<Settlement> towns = NativeStrategy.getTowns(p);
            if (p.isIndian() && towns.size() == 1 && randomInt(logger,
                    "Last village", getAIRandom(), LAST_VILLAGE) != 0) {
                // They do not want to wipe them out, or not all of them do
                war.nextParty = turn + TURNS_BETWEEN_PARTIES;
                continue;
            }
            for (Settlement c : towns) {
                final Tile t = c.getTile();
                final IndianSettlement is = NativeStrategy.getGathering(player, c);
                if (is == null || busy.contains(c)) continue;
                from.put(c, is);
                choices.add(new RandomChoice<>(c, getWeakness(c, is)
                        * NativeStrategy.getPreference(player, c, thorn)
                        * ((ally != null && ally.atWarWith(p)
                            && any(ally.getColonyList(), a -> a.getTile()
                                .getDistanceTo(t) <= MAX_DISTANCE_TO_RAID))
                            ? FOR_ALLY : 1)));
            }
        }
        while (!choices.isEmpty()) {
            final Settlement target = RandomChoice.getWeightedRandom(logger,
                "Choose war target", choices, getAIRandom());
            choices.removeIf(c -> c.getObject() == target);
            final IndianSettlement gather = from.get(target);
            final List<Unit> party = gatherWarriors(gather, target);
            if (party.isEmpty()) continue;
            for (Unit u : party) {
                new IndianRaidMission(getAIMain(), getAIUnit(u), target, gather);
            }
            aim.getWar(target.getOwner()).nextParty = turn + TURNS_BETWEEN_PARTIES;
            this.nextRaidTurn = Math.max(this.nextRaidTurn,
                                         turn + TURNS_BETWEEN_PARTIES);
            lb.add("\n  War party of ", party.size(), " from ", gather.getName(),
                " to ", target.getName());
            logger.info(player.getName() + " gather " + party.size() + " at "
                + gather.getName() + " for " + target.getName());
            return;
        }
    }

    /** Who comes for a war party?  A third of the people at most. */
    private List<Unit> gatherWarriors(IndianSettlement gather, Settlement target) {
        final int most = NativeStrategy.getMostWarriors(gather),
            least = NativeStrategy.getLeastWarriors(most);
        final List<Unit> ret = new ArrayList<>();
        if (most < least) return ret;
        for (IndianSettlement is : NativeStrategy.getAround(gather)) {
            for (Unit u : getWarParty(is, target, most - ret.size())) {
                if (randomInt(logger, "Absent", getAIRandom(), 100)
                    >= ABSENT_PERCENT) ret.add(u);
            }
        }
        return (ret.size() < least) ? new ArrayList<>() : ret;
    }

    /**
     * Go to the help of an ally whose settlement is under attack nearby,
     * if there is a war with those who attack it.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void helpAlly(LogBuilder lb) {
        final Player player = getPlayer(), ally = player.getEuropeanAlly();
        if (ally == null) return;
        for (Colony c : ally.getColonyList()) {
            final Tile t = c.getTile();
            final IndianSettlement is = minimize(player.getIndianSettlementList(),
                s -> s.getTile().getDistanceTo(t) <= NativeStrategy.GATHER_DISTANCE
                    && s.getTile().isConnectedTo(t),
                Comparator.comparingInt(s -> s.getTile().getDistanceTo(t)));
            if (is == null) continue;
            final List<Unit> enemies = new ArrayList<>();
            for (Tile n : t.getSurroundingTiles(1, BESIEGED)) {
                for (Unit u : n.getUnitList()) {
                    if (!u.isNaval() && u.isOffensiveUnit()
                        && player.atWarWith(u.getOwner())
                        && ally.atWarWith(u.getOwner())) enemies.add(u);
                }
            }
            if (enemies.isEmpty()) continue;
            final int there = count(getAIUnits(), au ->
                au.hasMission(UnitSeekAndDestroyMission.class)
                    && enemies.contains(au.getMission().getTarget()));
            int sent = 0;
            for (Unit u : getWarParty(is, c, MAX_RAIDERS - there)) {
                final Mission m = getSeekAndDestroyMission(getAIUnit(u),
                    enemies.get(sent % enemies.size()));
                if (m != null) sent++;
            }
            if (sent > 0) {
                lb.add("\n  Help for ", c.getName(), " from ", is.getName());
                logger.info(player.getName() + " help " + ally.getName() + " at "
                    + c.getName() + " with " + sent);
            }
        }
    }

    /**
     * Send who is out for revenge on his way.  Nobody warns the others.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void sendAvengers(LogBuilder lb) {
        final Player player = getPlayer();
        for (Player p : getGame().getLivePlayerList(player)) {
            final Grudge grudge = player.getGrudge(p);
            if (grudge == null || !grudge.wantsRevenge()) continue;
            grudge.setRevenge(false);
            for (AIUnit aiu : getAIUnits()) {
                final Unit u = aiu.getUnit();
                if (!NativeLife.isAvenger(u) || !u.hasTile()
                    || aiu.hasMission(IndianRaidMission.class)) continue;
                final Settlement target
                    = NativeLife.findRevenge(player, u.getTile(), p);
                if (target == null) continue;
                new IndianRaidMission(getAIMain(), aiu, target,
                                      IndianRaidMission.Kind.AVENGERS);
                lb.add("\n  Revenge for ", u.getName(), " at ", target.getName());
            }
        }
        // Who has nobody to go for, or is done, just goes to his new home
        for (AIUnit aiu : getAIUnits()) {
            final Unit u = aiu.getUnit();
            if (NativeLife.isAvenger(u)
                && !aiu.hasMission(IndianRaidMission.class)) u.setName(null);
        }
    }

    /** Does all go as the chief wants it? */
    private IndianRaidMission.Kind getRaidKind() {
        final int r = randomInt(logger, "Raid kind", getAIRandom(), 100);
        return (r < FORGOTTEN_PERCENT) ? IndianRaidMission.Kind.FORGOTTEN
            : (r < FORGOTTEN_PERCENT + IMPATIENT_PERCENT)
            ? IndianRaidMission.Kind.IMPATIENT
            : IndianRaidMission.Kind.USUAL;
    }

    /**
     * Send a party on a raid.
     *
     * Public for the test suite.
     *
     * @param is The {@code IndianSettlement} they come from.
     * @param target The {@code Settlement} to raid.
     * @param kind How the raid goes.
     * @return How many braves went, zero if there are not enough.
     */
    public int sendParty(IndianSettlement is, Settlement target,
                         IndianRaidMission.Kind kind) {
        final boolean village = target instanceof IndianSettlement;
        List<Unit> party = getWarParty(is, target,
            (village) ? MAX_RAIDERS_VILLAGE : MAX_RAIDERS);
        if (party.size() < ((village) ? MIN_RAIDERS_VILLAGE : MIN_RAIDERS)) return 0;
        if (kind == IndianRaidMission.Kind.HOTHEADS) {
            party = party.subList(0, MIN_RAIDERS);
        }
        for (Unit u : party) {
            new IndianRaidMission(getAIMain(), getAIUnit(u), target, kind);
        }
        logger.info(getPlayer().getName() + " raid " + target.getName() + " of "
            + target.getOwner().getName() + " with " + party.size() + ", " + kind);
        if (!village && is.comesForLoot(target.getOwner())
            && (kind == IndianRaidMission.Kind.USUAL
                || kind == IndianRaidMission.Kind.IMPATIENT)) {
            NativeRelations.tellRaid("nativeWarParty.warning", is, (Colony)target,
                                     party.size());
        }
        return party.size();
    }

    /**
     * Who can go on a raid?  Half of the people stay at home.
     *
     * @param is The {@code IndianSettlement} they come from.
     * @param target The {@code Settlement} to raid.
     * @param most How many can go at most.
     * @return A list of armed {@code Unit}s.
     */
    private List<Unit> getWarParty(IndianSettlement is, Settlement target,
                                   int most) {
        final List<Unit> people = is.getOwnedUnitList();
        final int size = Math.min(most, people.size() / 2);
        // Who is already out with his bow goes first
        final List<Unit> able = transform(people, u -> {
                final AIUnit aiu = getAIUnit(u);
                return aiu != null && u.hasTile() && !u.isOnCarrier()
                    && !u.hasGoodsCargo()
                    && u.getTile().getDistanceTo(is.getTile()) <= 3
                    && (aiu.hasMission(DefendSettlementMission.class)
                        || Mission.invalidNewMissionReason(aiu) == null);
            });
        able.sort(Comparator.<Unit>comparingInt(u ->
                (u.isOffensiveUnit()) ? 0 : 1));
        final List<Unit> party = new ArrayList<>();
        for (Unit u : able) {
            if (party.size() >= size) break;
            // Arms first: in a war there is no way in for the unarmed
            if (takeArms(u, is) && u.findPath(u.getTile(), target.getTile(),
                    null, CostDeciders.numberOfLegalTiles(), null) != null) {
                party.add(u);
            }
        }
        return party;
    }

    /**
     * Explain in the debug mode what a settlement thinks of a player, and
     * what is going on.
     *
     * @param aiMain The {@code AIMain} of the server.
     * @param is The {@code IndianSettlement}, that of the server.
     * @param player The {@code Player}.
     * @return The lines, see {@link NativeRelations#explain}.
     */
    public static List<String> explain(AIMain aiMain, IndianSettlement is,
                                       Player player) {
        final List<String> ret = NativeRelations.explain(is, player);
        final AIPlayer ai = (aiMain == null) ? null
            : aiMain.getAIPlayer(is.getOwner());
        if (ret.isEmpty() || !player.isEuropean()
            || !(ai instanceof NativeAIPlayer)) return ret;
        ret.addAll(NativeStrategy.explain(is.getOwner(), player));
        final List<IndianRaidMission> raiders = ((NativeAIPlayer)ai).getRaiders();
        final Settlement target = (raiders.isEmpty()) ? null
            : raiders.get(0).getTown();
        ret.add(Messages.message((target == null)
                ? StringTemplate.template("nativeWhy.noRaid")
                    .addStringTemplate("%turn%", Turn.getTurnLabel(
                            ((NativeAIPlayer)ai).nextRaidTurn))
                : StringTemplate.template("nativeWhy.raid")
                    .addAmount("%number%", raiders.size())
                    .addName("%colony%", target.getName())
                    .add("%kind%", raiders.get(0).getKind().getKey())));
        return ret;
    }

    /**
     * Aborts all the missions which are no longer valid.
     *
     * Public for the test suite.
     */
    public void abortInvalidMissions() {
        for (AIUnit au : getAIUnits()) {
            Mission mission = au.getMission();
            String reason = (mission == null) ? null : mission.invalidReason();
            if (reason != null) au.changeMission(null);
        }
    }


    // AIPlayer interface
    // Inherit:
    //   acceptTax
    //   acceptMercenaries
    //   selectFoundingFather

    /**
     * {@inheritDoc}
     */
    @Override
    public TradeStatus acceptDiplomaticTrade(DiplomaticTrade agreement) {
        return (agreement.withNatives()
            && DiplomaticTrade.checkRemote(agreement.getSender(),
                                           agreement.getRecipient()) == null
            && NativeDiplomacy.answer(agreement)) ? TradeStatus.ACCEPT_TRADE
            : TradeStatus.REJECT_TRADE;
    }

    /**
     * {@inheritDoc}
     */
    public IndianDemandAction indianDemand(Unit unit, Colony colony,
                                           GoodsType type, int amount,
                                           IndianDemandAction accept) {
        final Player player = getPlayer();
        AIUnit aiu;
        IndianDemandMission mission;
        if (unit.getOwner() == player) { // Its one of ours
            if ((aiu = getAIUnit(unit)) != null // and its valid and demanding
                && (mission = aiu.getMission(IndianDemandMission.class)) != null
                && accept != IndianDemandAction.INDIAN_DEMAND_DONE) {
                mission.setSucceeded(accept == IndianDemandAction.INDIAN_DEMAND_ACCEPT);
            } else if (aiu != null && accept != IndianDemandAction.INDIAN_DEMAND_DONE
                && aiu.hasMission(IndianRaidMission.class)) {
                aiu.getMission(IndianRaidMission.class).setSucceeded(accept
                    == IndianDemandAction.INDIAN_DEMAND_ACCEPT);
            }
        }
        // Once we get here, the demand is settled
        return IndianDemandAction.INDIAN_DEMAND_DONE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void startWorking() {
        final Player player = getPlayer();
        final Turn turn = getGame().getTurn();
        final int nSettlements = player.getSettlementCount();
        final Random air = getAIRandom();

        LogBuilder lb = new LogBuilder(1024);
        lb.add(player.getDebugName(), " in ", turn, "/", turn.getNumber());

        clearAIUnits();

        determineStances(lb);
        setGoal(lb);
        proposeTreaty(lb);
        List<AIUnit> more;
        if (turn.isFirstTurn()) {
            initializeMissions(lb);
            more = getAIUnits();
        } else {
            int[] randoms;
            abortInvalidMissions();
            if (nSettlements > 0) {
                secureSettlements(lb);
                randoms = randomInts(logger, "Gifts", air, 100, nSettlements);
                bringGifts(randoms, lb);
                randoms = randomInts(logger, "Barter", air, 100, nSettlements);
                sendTraders(randoms, lb);
                randoms = randomInts(logger, "Tribute", air, 100, nSettlements);
                demandTribute(randoms, lb);
                sendAvengers(lb);
                helpAlly(lb);
                sendWarParties(lb);
                sendRaiders(lb);
            }
            giveNormalMissions(lb);
            more = doMissions(getAIUnits(), lb);
        }

        if (!more.isEmpty()) {
            abortInvalidMissions();
            giveNormalMissions(lb);
            doMissions(more, lb);
        }
        clearAIUnits();
        lb.log(logger, Level.FINEST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int adjustMission(AIUnit aiUnit, PathNode path, Class type,
                             int value) {
        if (type == DefendSettlementMission.class) {
            // Reduce value in proportion to the number of active defenders.
            Settlement settlement = (Settlement)DefendSettlementMission
                .extractTarget(aiUnit, path);
            value -= 75 * getSettlementDefenders(settlement);

        } else if (type == UnitSeekAndDestroyMission.class) {
            // The angrier the more they like to attack.
            Location target = UnitSeekAndDestroyMission
                .extractTarget(aiUnit, path);
            Player targetPlayer = (target instanceof Ownable)
                ? ((Ownable)target).getOwner()
                : null;
            IndianSettlement is = aiUnit.getUnit().getHomeIndianSettlement();
            if (targetPlayer != null
                && is != null && is.getAlarm(targetPlayer) != null) {
                value += is.getAlarm(targetPlayer).getValue()
                    - Tension.Level.DISPLEASED.getLimit();
            }
        }

        return value;
    }

    /**
     * {@inheritDoc}
     */
    public int getNeededWagons(Tile tile) {
        throw new RuntimeException("Can not happen: " + this);
    }

    /**
     * {@inheritDoc}
     */
    public int pioneersNeeded() {
        throw new RuntimeException("Can not happen: " + this);
    }

    /**
     * {@inheritDoc}
     */
    public int scoutsNeeded() {
        throw new RuntimeException("Can not happen: " + this);
    }

    /**
     * {@inheritDoc}
     */
    public void completeWish(Wish w) {
        throw new RuntimeException("Can not happen: " + this);
    }
    

    // Serialization

    private static final String NEXT_RAID_TAG = "nextRaid";
    private static final String NEXT_TALK_TAG = "nextTalk";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(NEXT_RAID_TAG, this.nextRaidTurn);

        xw.writeAttribute(NEXT_TALK_TAG, this.nextTalkTurn);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        this.nextRaidTurn = xr.getAttribute(NEXT_RAID_TAG, 0);

        this.nextTalkTurn = xr.getAttribute(NEXT_TALK_TAG, 0);
    }

    // getXMLTagName not needed, uses parent
}
