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

import static net.sf.freecol.common.model.Constants.INFINITY;
import static net.sf.freecol.common.model.Constants.UNDEFINED;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.none;
import static net.sf.freecol.common.util.CollectionUtils.appendToMapList;
import static net.sf.freecol.common.util.CollectionUtils.ascendingIntegerComparator;
import static net.sf.freecol.common.util.CollectionUtils.cacheDouble;
import static net.sf.freecol.common.util.CollectionUtils.cachingDoubleComparator;
import static net.sf.freecol.common.util.CollectionUtils.count;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.first;
import static net.sf.freecol.common.util.CollectionUtils.flatten;
import static net.sf.freecol.common.util.CollectionUtils.forEachMapEntry;
import static net.sf.freecol.common.util.CollectionUtils.isNotNull;
import static net.sf.freecol.common.util.CollectionUtils.map;
import static net.sf.freecol.common.util.CollectionUtils.mapEntriesByValue;
import static net.sf.freecol.common.util.CollectionUtils.matchKey;
import static net.sf.freecol.common.util.CollectionUtils.maximize;
import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.CollectionUtils.sum;
import static net.sf.freecol.common.util.CollectionUtils.transform;
import static net.sf.freecol.common.util.RandomUtils.getRandomMember;
import static net.sf.freecol.common.util.RandomUtils.randomInt;
import static net.sf.freecol.common.util.RandomUtils.randomInts;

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
import java.util.function.ToDoubleFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.FreeColException;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AIProfile;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.BorderTradeItem;
import net.sf.freecol.common.model.ColonyTradeItem;
import net.sf.freecol.common.model.Constants.IndianDemandAction;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Event;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.Limit;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.MediateTradeItem;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Unit.UnitState;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.model.pathfinding.GoalDeciders;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.CachingFunction;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.common.util.RandomChoice;
import net.sf.freecol.server.ai.military.IndependencePlanner;
import net.sf.freecol.server.ai.military.MilitaryCoordinator;
import net.sf.freecol.server.ai.military.NavalCoordinator;
import net.sf.freecol.server.ai.military.RebelArmy;
import net.sf.freecol.server.ai.mission.BuildColonyMission;
import net.sf.freecol.server.ai.mission.CashInTreasureTrainMission;
import net.sf.freecol.server.ai.mission.DefendSettlementMission;
import net.sf.freecol.server.ai.mission.HireNativesMission;
import net.sf.freecol.server.ai.mission.IdleAtSettlementMission;
import net.sf.freecol.server.ai.mission.InvasionMission;
import net.sf.freecol.server.ai.mission.Mission;
import net.sf.freecol.server.ai.mission.MissionaryMission;
import net.sf.freecol.server.ai.mission.NativeTradeMission;
import net.sf.freecol.server.ai.mission.PioneeringMission;
import net.sf.freecol.server.ai.mission.PrivateerMission;
import net.sf.freecol.server.ai.mission.ScoutingMission;
import net.sf.freecol.server.ai.mission.SmugglingMission;
import net.sf.freecol.server.ai.mission.TransportMission;
import net.sf.freecol.server.ai.mission.TreasureFleetMission;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.server.ai.mission.UnitWanderHostileMission;
import net.sf.freecol.server.ai.mission.WishRealizationMission;
import net.sf.freecol.server.ai.mission.WorkInsideColonyMission;
import net.sf.freecol.server.model.NativeDiplomacy;
import net.sf.freecol.server.model.NativePlay;
import net.sf.freecol.server.model.NativeStrategy;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.NativeQuestion;


/**
 * Objects of this class contains AI-information for a single European
 * {@link Player} and is used for controlling this player.
 *
 * The method {@link #startWorking} gets called by the
 * {@link AIInGameInputHandler} when it is this player's turn.
 */
public class EuropeanAIPlayer extends MissionAIPlayer {

    private static final Logger logger = Logger.getLogger(EuropeanAIPlayer.class.getName());

    /** Predicate to select units that can be equipped. */
    private static final Predicate<Unit> equipPred = u ->
        u.hasDefaultRole() && u.hasAbility(Ability.CAN_BE_EQUIPPED);

    /** Predicate to select party modifiers. */
    private static final Predicate<Modifier> partyPred
        = matchKey(Specification.COLONY_GOODS_PARTY_SOURCE,
                   Modifier::getSource);

    /** Maximum number of turns to travel to a building site. */
    private static final int buildingRange = 5;

    /** Maximum number of turns to travel to a cash in location. */
    private static final int cashInRange = 20;

    /** Maximum number of turns to travel to a missionary target. */
    private static final int missionaryRange = 20;

    /**
     * Maximum number of turns to travel to make progress on
     * pioneering.  This is low-ish because it is usually more
     * efficient to ship the tools where they are needed and either
     * create a new pioneer on site or send a hardy pioneer on
     * horseback.  The AI is probably smart enough to do the former
     * already, and one day the latter.
     */
    private static final int pioneeringRange = 10;

    /**
     * Maximum number of turns to travel to a privateering target.
     * Low number because of large naval moves.
     */
    private static final int privateerRange = 1;

    /** Maximum number of turns to travel to a scouting target. */
    private static final int scoutingRange = 20;

    /** A comparator to sort units by decreasing builder score. */
    private static final Comparator<AIUnit> builderComparator
        = Comparator.comparingInt(AIUnit::getBuilderScore).reversed();

    /**
     * A comparator to sort units by suitability for a PioneeringMission.
     *
     * We do not check if a unit is near to a colony that can provide tools,
     * as that is likely to be too expensive.  FIXME: perhaps we should.
     */
    public static final Comparator<AIUnit> pioneerComparator
        = Comparator.comparingInt(AIUnit::getPioneerScore).reversed();

    /**
     * A comparator to sort units by suitability for a ScoutingMission.
     *
     * We do not check if a unit is near to a colony that can provide horses,
     * as that is likely to be too expensive.  FIXME: perhaps we should.
     */
    public static final Comparator<AIUnit> scoutComparator
        = Comparator.comparingInt(AIUnit::getScoutScore).reversed();


    // These should be final, but need the spec.

    /** Cheat chances. */
    private static int liftBoycottCheatPercent;
    private static int equipScoutCheatPercent;
    private static int equipPioneerCheatPercent;
    private static int landUnitCheatPercent;
    private static int offensiveLandUnitCheatPercent;
    private static int offensiveNavalUnitCheatPercent;
    private static int transportNavalUnitCheatPercent;
    /** The pioneer role. */
    private static Role pioneerRole = null;
    /** The scouting role. */
    private static Role scoutRole = null;

    /** Turns between two reviews of the normal strategy. */
    private static final int STRATEGY_INTERVAL = 5;

    /** A new economic strategy must be this much better than the old. */
    private static final double STRATEGY_INERTIA = 1.15;

    /** Extra weight for what the current strategy is about. */
    private static final double STRATEGY_ACCENT = 1.15;

    /** Below this ratio of strengths, an enemy is clearly stronger. */
    private static final double WEAK_RATIO = 0.33;

    /** Ratio of strengths that invites an offensive, if neutral. */
    private static final double STRONG_RATIO = 0.6;

    /** Share of the required rebel support that counts as nearly there. */
    private static final double NEAR_INDEPENDENCE = 0.8;

    /** Below this weight optional attacks on settlements are left alone. */
    private static final double ATTACK_WEIGHT = 0.75;

    /** How far from a colony a native settlement is worth a campaign. */
    private static final int RAID_RANGE = 8;

    /** How far from a colony a colony of a rival is worth a war. */
    private static final int WAR_RANGE = 12;

    /** The most warships to maintain. */
    private static final int MAXIMUM_WARSHIPS = 8;

    /** With this many people without work, nobody has to come over. */
    private static final int IDLE_PEOPLE = 4;

    /** The most we pay to finish a useful building. */
    private static final int BUILDING_PRICE = 800;

    /** No more ships than this for people and goods. */
    private static final int MAXIMUM_SHIPS = 15;

    /** A ship with this much space is suitable to carry an army. */
    private static final int TROOP_SHIP_SPACE = 4;

    /** A founding father that brings more liberty weighs this much more. */
    private static final double LIBERTY_FATHER = 2.0;

    /** An expert is worth this many ordinary colonists at most. */
    private static final int EXPERT_VALUE = 3;

    /**
     * After so many turns with more people on the docks than ships to
     * fetch them, a player with a personality buys a ship, as everyone
     * who waits costs immigration.
     */
    private static final int NO_ROOM_TURNS = 5;

    /** Turns that people could not be brought over for lack of a ship. */
    private int turnsWithoutRoom = 0;


    /** Turns that a peace lasts before an aggressive player breaks it. */
    private static final int TRUCE_TURNS = 20;

    /** Turns before a war starts to weigh on a player. */
    private static final int WAR_PATIENCE = 10;

    /**
     * The current strategic priority.  Null for players without a
     * profile, and until the first turn of the AI.  Do not initialize
     * here: it may have been read by the super constructor.
     */
    private AIStrategy strategy;

    /**
     * The road to a settlement that is being built.  Made when needed:
     * a saved game is read before the fields here would be set.
     */
    private RoadPlanner roads;

    // Caches/internals.  Do not serialize.

    /** Is this player getting ready to rebel?  Decided every turn. */
    private boolean preparingRebellion;

    /**
     * A cached map of Tile to best TileImprovementPlan.
     * Used to choose a tile improvement for a pioneer to work on.
     */
    private final java.util.Map<Tile, TileImprovementPlan> tipMap
        = new HashMap<>();

    /**
     * A cached map of destination Location to Wishes awaiting transport.
     */
    private final java.util.Map<Location, List<Wish>> transportDemand
        = new HashMap<>();

    /** A cached list of transportables awaiting transport. */
    private final List<TransportableAIObject> transportSupply
        = new ArrayList<>();

    /**
     * A mapping of goods type to the goods wishes where a colony has
     * requested that goods type.  Used to retarget goods that have
     * gone astray.
     */
    private final java.util.Map<GoodsType, List<GoodsWish>> goodsWishes
        = new HashMap<>();

    /**
     * A mapping of unit type to the worker wishes for that type.
     * Used to allocate WishRealizationMissions for units.
     */
    private final java.util.Map<UnitType, List<WorkerWish>> workerWishes
        = new HashMap<>();

    /**
     * A mapping of contiguity number to number of wagons needed in
     * that landmass.
     */
    private final java.util.Map<Integer, Integer> wagonsNeeded
        = new HashMap<>();

    /** The colonies that start the turn badly defended. */
    private final List<AIColony> badlyDefended = new ArrayList<>();

    /** Gold that is not spent in Europe this turn, to hire natives with. */
    private int savings = 0;

    /** Turns before somebody goes to hire natives for a colony again. */
    private static final int TURNS_BETWEEN_HIRES = 10;

    /**
     * Current estimate of the number of new
     * {@code BuildColonyMission}s to create.
     */
    private int nBuilders = 0;

    /**
     * Current estimate of the number of new
     * {@code PioneeringMission}s to create.
     */
    private int nPioneers = 0;

    /**
     * Current estimate of the number of new
     * {@code ScoutingMission}s to create.
     */
    private int nScouts = 0;

    /** Ships with cargo that are needed for the war: see {@link #callUp}. */
    private final Set<Unit> calledUp = new HashSet<>();

    /** Do we ship our treasure this turn, or leave it to the Crown? */
    private boolean shippingTreasure = false;

    /** Count of the number of transports needing a naval unit. */
    private int nNavalCarrier = 0;


    /**
     * Creates a new {@code EuropeanAIPlayer}.
     *
     * @param aiMain The main AI-class.
     * @param player The player that should be associated with this
     *            {@code AIPlayer}.
     */
    public EuropeanAIPlayer(AIMain aiMain, Player player) {
        super(aiMain, player);
    }

    /**
     * Creates a new {@code AIPlayer}.
     *
     * @param aiMain The main AI-object.
     * @param xr The input stream containing the XML.
     * @throws XMLStreamException if a problem was encountered during parsing.
     */
    public EuropeanAIPlayer(AIMain aiMain,
                            FreeColXMLReader xr) throws XMLStreamException {
        super(aiMain, xr);
    }

    
    /**
     * Checks if this player should use military units more aggressively.
     * 
     * @return {@code true} if attacking other units and settlements are
     *      preferred above defending its own colonies.
     */
    public boolean isAggressive() {
        final AIProfile profile = getAIProfile();
        if (profile != null) {
            return strategy == AIStrategy.CONQUER
                || (profile.getAggression() >= 4
                    && strategy != AIStrategy.DEFEND
                    && strategy != AIStrategy.INDEPENDENCE);
        }
        // AI behaviour lives in the nation type rules (ai-preference).
        return getAIWeight("aggressive", 0.0) > 0.0;
    }
    
    /**
     * Checks if this player should be attacking the natives.
     * 
     * @return {@code true} if native settlements should be targeted by this player.
     */
    public boolean isLikesAttackingNatives() {
        final AIProfile profile = getAIProfile();
        if (profile != null) {
            return profile.getAggression() >= 4 && profile.getCooperation() <= 2;
        }
        return getAIWeight("attackNatives", 0.0) > 0.0;
    }


    // Personality and strategy

    /**
     * Get the personality of this player.
     *
     * @return The {@code AIProfile} of the nation, or null if it has none:
     *     then the nation type determines the AI behaviour, as ever.
     */
    public AIProfile getAIProfile() {
        final Player player = getPlayer();
        return (player == null || player.getNation() == null) ? null
            : player.getNation().getAIProfile();
    }

    /**
     * Get the current strategic priority.
     *
     * @return The {@code AIStrategy}, or null if this player has no profile
     *     or did not have a turn yet.
     */
    public AIStrategy getStrategy() {
        return strategy;
    }

    /**
     * {@inheritDoc}
     *
     * For a player with a profile, the personality and strategy set the
     * weights, and the advantage of the nation type colours them: its
     * weights multiply those of the personality.  The yes/no preferences
     * come from the personality alone, and amounts from the nation type
     * alone.
     */
    @Override
    public double getAIWeight(String id, double otherwise) {
        final AIProfile profile = getAIProfile();
        if (profile == null) return super.getAIWeight(id, otherwise);
        switch (id) {
        case "acceptNativeDemands": case "acceptMercenaries":
        case "aggressive": case "attackNatives":
            return getPersonalWeight(id, otherwise);
        case "stronghold": case "colonySize": case "garrison":
        case "colonies":
            // Not a factor but an amount, none by default.
            return super.getAIWeight(id, otherwise);
        default:
            return getPersonalWeight(id, otherwise) * super.getAIWeight(id, 1.0);
        }
    }

    /**
     * The weight that the personality and strategy give.
     *
     * @param id The preference.
     * @param otherwise The neutral value.
     * @return The weight.
     */
    private double getPersonalWeight(String id, double otherwise) {
        final AIProfile profile = getAIProfile();
        switch (id) {
        case "construct": case "build": case "teach":
            return otherwise * accent(profile.getDevelopment(), AIStrategy.DEVELOP);
        case "production": case "export": case "storage": case "transport":
            return otherwise * accent(profile.getCommerce(), AIStrategy.TRADE);
        case "repair":
            return otherwise * AIProfile.getPreferenceMultiplier(profile.getNaval());
        case "fortify":
            return (strategy == null) ? otherwise : otherwise * strategy.getDefence();
        case "military":
            return otherwise * getArmyWeight();
        case "liberty":
            return (strategy == AIStrategy.INDEPENDENCE)
                ? otherwise * STRATEGY_ACCENT : otherwise;
        case "immigration":
            return otherwise * accent(profile.getExpansion(), AIStrategy.EXPAND);
        case "acceptNativeDemands":
            return (profile.getCooperation() >= 4) ? 1.0 : 0.0;
        case "acceptMercenaries":
            return (profile.getAggression() >= 4) ? 1.0 : 0.0;
        case "aggressive": case "attackNatives":
            return super.getAIWeight(id, otherwise);
        default:
            return otherwise;
        }
    }

    /**
     * Weigh a preference, with some extra if it is the current strategy.
     *
     * @param preference The preference from the profile.
     * @param related The {@code AIStrategy} that goes with it.
     * @return The weight.
     */
    private double accent(int preference, AIStrategy related) {
        return AIProfile.getPreferenceMultiplier(preference)
            * ((strategy == related) ? STRATEGY_ACCENT : 1.0);
    }

    /**
     * The weight of optional offensive activities.
     *
     * @return The weight, one if this player has no profile or strategy.
     */
    private double getOffensiveWeight() {
        final AIProfile profile = getAIProfile();
        return (profile == null || strategy == null) ? 1.0
            : strategy.getOffence()
                * AIProfile.getPreferenceMultiplier(profile.getAggression());
    }

    /**
     * The weight of an army beyond the normal needs.  An unaggressive
     * player still wants one to defend itself with.
     *
     * @return The weight, one if this player has no profile or strategy.
     */
    private double getArmyWeight() {
        return (getAIProfile() == null || strategy == null) ? 1.0
            : Math.max(getOffensiveWeight(), strategy.getDefence());
    }

    /**
     * Should the army seek out enemy settlements?
     *
     * @return False if the player has other priorities.
     */
    public boolean isAttackingSettlements() {
        return getOffensiveWeight() >= ATTACK_WEIGHT && !hasEnoughConquests();
    }

    /**
     * Does the attack come before the garrisons of quiet colonies?
     *
     * @return True if the strategy is to conquer.
     */
    public boolean isOnCampaign() {
        return strategy == AIStrategy.CONQUER;
    }

    /**
     * Review the strategy: every few turns, or at once if a colony or
     * the player is in danger or a war of conquest is over.
     */
    void updateStrategy() {
        final AIProfile profile = getAIProfile();
        if (profile == null) {
            strategy = null;
            return;
        }
        final String name = getPlayer().getNation().getSuffix();
        final int turn = getGame().getTurn().getNumber();
        if (strategy == null) logger.info("AI " + name + " profile: " + profile);

        final StringBuilder reason = new StringBuilder();
        final AIStrategy old = strategy;
        if (old == null || turn % STRATEGY_INTERVAL == 0
            || (old == AIStrategy.CONQUER && !getPlayer().isAtWar())) {
            strategy = determineStrategy(reason);
        } else if (old != AIStrategy.DEFEND
            && isInDanger(getEuropeanEnemyRatios(), reason)) {
            strategy = AIStrategy.DEFEND;
        }
        if (strategy != old) {
            logger.info("AI " + name + ", turn " + turn + ": " + old + " -> "
                + strategy + " (" + reason + ")");
        }
    }

    /**
     * Determine the strategic priority that suits the present situation.
     * Needs an up to date list of badly defended colonies.
     *
     * @param reason Filled in with the reason of the choice.
     * @return The {@code AIStrategy} to follow.
     */
    AIStrategy determineStrategy(StringBuilder reason) {
        final Player player = getPlayer();
        final AIProfile profile = getAIProfile();
        final java.util.Map<Player, Double> enemies = getEuropeanEnemyRatios();

        if (isInDanger(enemies, reason)) return AIStrategy.DEFEND;

        final List<AIColony> colonies = getAIColonies();
        if (player.canBuildColonies()
            && !any(colonies, aic -> aic.getColony().isConnectedPort())) {
            reason.append("no port yet");
            return AIStrategy.EXPAND;
        }

        if (isIndependenceNear()) {
            reason.append("rebel support");
            return AIStrategy.INDEPENDENCE;
        }

        // Do not give up a campaign for a small setback.
        final double enough = getConquestRatio()
            * ((strategy == AIStrategy.CONQUER) ? 0.8 : 1.0);
        // The strongholds of an outlaw nation are no prize to march for.
        if (!hasEnoughConquests() && any(enemies.entrySet(), e -> e.getValue() >= enough
                && (player.isAlwaysAtWar()
                    || !Player.isStandingWar(player, e.getKey()))
                && (hasReachableSettlement(e.getKey(), INFINITY)
                    || canInvade(e.getKey())))) {
            reason.append("favourable war");
            return AIStrategy.CONQUER;
        }
        // The strength of the natives is unknown, so count on our army.
        // See a campaign through once it has started.
        if (isLikesAttackingNatives()
            && (strategy == AIStrategy.CONQUER || hasFieldArmy())
            && any(getGame().getLiveNativePlayerList(), p -> player.atWarWith(p)
                && hasReachableSettlement(p, RAID_RANGE))) {
            reason.append("native war");
            return AIStrategy.CONQUER;
        }

        // Compare what there is to gain, each from 0.85 to 1.15.  A few
        // colonies say little, so count one for and one against.
        final int n = colonies.size();
        final double room = Math.max(0, Math.min(6, 9 - n)) / 6.0;
        final double building = (count(colonies, aic ->
            aic.getColony().getCurrentlyBuilding() instanceof BuildingType)
            + 1) / (n + 2.0);
        final double exporting = (count(colonies, aic ->
            !aic.getExportGoods().isEmpty()) + 1) / (n + 2.0);
        double expand = AIProfile.getPreferenceMultiplier(profile.getExpansion())
            * (0.85 + 0.3 * room);
        double develop = AIProfile.getPreferenceMultiplier(profile.getDevelopment())
            * (0.85 + 0.3 * building);
        double trade = AIProfile.getPreferenceMultiplier(profile.getCommerce())
            * (0.85 + 0.3 * exporting);
        if (!player.canBuildColonies() || !hasSpareColonist()
            || hasEnoughColonies()) expand *= 0.7;
        if (!any(player.getUnits(), u -> u.isNaval() && u.canCarryGoods())) trade *= 0.7;
        if (strategy == AIStrategy.EXPAND) expand *= STRATEGY_INERTIA;
        if (strategy == AIStrategy.DEVELOP) develop *= STRATEGY_INERTIA;
        if (strategy == AIStrategy.TRADE) trade *= STRATEGY_INERTIA;

        if (expand >= develop && expand >= trade) {
            reason.append("room to expand");
            return AIStrategy.EXPAND;
        } else if (develop >= trade) {
            reason.append("colonies to develop");
            return AIStrategy.DEVELOP;
        }
        reason.append("commercial preference");
        return AIStrategy.TRADE;
    }

    /**
     * Get our strength with respect to the European enemies in the New
     * World.  The strength of the natives is not known, and a distant
     * homeland only counts when it fights our rebellion.
     *
     * @return A map of enemy to strength ratio (see {@link #getStrengthRatio}).
     */
    private java.util.Map<Player, Double> getEuropeanEnemyRatios() {
        final Player player = getPlayer();
        final java.util.Map<Player, Double> ret = new HashMap<>();
        int strength = -1;
        for (Player p : getGame().getLiveEuropeanPlayerList(player)) {
            if (!player.atWarWith(p) || (p.isMetropole()
                    && !(player.isRebel() && p == player.getMotherCountry())))
                continue;
            final NationSummary ns = getNationSummary(p);
            if (ns == null || ns.getMilitaryStrength() < 0) continue;
            if (strength < 0) strength = player.calculateStrength(false);
            ret.put(p, Player.strengthRatio(strength, ns.getMilitaryStrength()));
        }
        return ret;
    }

    /**
     * Is a badly defended colony about to be attacked, or are we at war
     * with a clearly stronger player?
     *
     * @param enemies The European enemies with our relative strength.
     * @param reason Filled in with the reason if in danger.
     * @return True if defence needs priority.
     */
    private boolean isInDanger(java.util.Map<Player, Double> enemies,
                               StringBuilder reason) {
        final Player player = getPlayer();
        if (!player.hasSettlements()) return false;
        // Braves near a colony are part of a campaign against the
        // natives, and no reason to call back the army.
        final boolean campaign = isOnCampaign();
        for (AIColony aic : badlyDefended) {
            final Colony colony = aic.getColony();
            if (isEnemyNear(colony, !campaign)) {
                reason.append("threatened colony ").append(colony.getName());
                return true;
            }
        }
        // An outlaw always has stronger enemies, and lives with it.
        if (any(enemies.entrySet(), e -> e.getValue() < WEAK_RATIO
                && !Player.isStandingWar(player, e.getKey()))) {
            reason.append("stronger enemy");
            return true;
        }
        return false;
    }

    /** Is an enemy that we can see about to attack a colony? */
    private boolean isEnemyNear(Colony colony, boolean natives) {
        final Player player = getPlayer();
        return any(colony.getTile().getSurroundingTiles(1, 3), t ->
            player.canSee(t) && any(t.getUnits(), u ->
                u.isOffensiveUnit() && player.atWarWith(u.getOwner())
                && (natives || !u.getOwner().isIndian())));
    }

    /**
     * Somebody from a badly defended colony with an enemy near goes to
     * friendly natives to hire a warrior.  When there are friends but
     * nothing to pay with, gold is saved for it.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void hireNatives(LogBuilder lb) {
        final Player player = getPlayer();
        final int turn = getGame().getTurn().getNumber();
        int missing = 0;
        this.savings = 0;
        for (AIColony aic : getAIColonies()) {
            final Colony colony = aic.getColony();
            if (!aic.isBadlyDefended()
                || (aic.getHireTurn() > 0
                    && turn - aic.getHireTurn() < TURNS_BETWEEN_HIRES)
                || !isEnemyNear(colony, true)) continue;
            final List<IndianSettlement> friends
                = HireNativesMission.findFriends(colony);
            if (friends.isEmpty()) continue;
            final IndianSettlement is = find(friends, s ->
                HireNativesMission.getPay(getAIMain(), player, s) != null);
            final AIUnit aiUnit = getMessenger(aic,
                (is == null) ? friends.get(0) : is);
            if (aiUnit == null) continue;
            if (is == null) {
                missing = Math.max(missing, // One at a time
                    HireNativesMission.getPrice(player, friends.get(0)));
                continue;
            }
            if (aiUnit.getUnit().isInColony()) {
                if (!AIMessage.askPutOutsideColony(aiUnit)) continue;
                aic.requestRearrange();
            }
            aic.setHireTurn(turn);
            final HireNativesMission mission
                = new HireNativesMission(getAIMain(), aiUnit, colony, is);
            aiUnit.changeMission(mission);
            lb.add("\n  From ", colony.getName(), " to hire at ", is.getName(),
                   ": ");
            mission.reservePay();
            mission.doMission(lb); // At once
        }
        this.savings = missing;
    }

    /**
     * Who can go from a colony to talk to natives?  Whoever is idle
     * outside, else the one who can best be missed inside.
     */
    private AIUnit getMessenger(AIColony aic, IndianSettlement is) {
        final Colony colony = aic.getColony();
        final List<Unit> people = transform(colony.getTile().getUnits(), u ->
            u.isPerson() && !u.isArmed() && u.getMovesLeft() > 0
                && getAIUnit(u) != null && getAIUnit(u).isAvailableForWork(colony));
        if (people.isEmpty() && colony.getUnitCount() > 2
            && colony.canReducePopulation()) {
            people.addAll(transform(colony.getUnits(), u -> u.getTeacher() == null
                    && u.getStudent() == null && u.getMovesLeft() > 0 && getAIUnit(u) != null));
            people.sort(Comparator.comparingInt(Unit::getSkillLevel));
        }
        final Unit unit = find(people, u -> u.findPath(colony.getTile(),
                is.getTile(), null, CostDeciders
                    .avoidSettlementsAndBlockingUnits(), null) != null);
        return (unit == null) ? null : getAIUnit(unit);
    }

    /** Does a hired native guard the badly defended colony he was hired for? */
    private boolean isHiredGuard(AIUnit aiUnit) {
        final DefendSettlementMission m
            = aiUnit.getMission(DefendSettlementMission.class);
        return m != null && m.isValid()
            && NativeHire.AUXILIARY.equals(aiUnit.getUnit().getType().getId())
            && any(badlyDefended, aic -> aic.getColony() == m.getTarget());
    }

    /**
     * Is there a known settlement of another player that our army can
     * reach over land from one of our colonies?
     *
     * @param other The other {@code Player}.
     * @param range The most tiles from a colony.
     * @return True if there is a target for our army.
     */
    private boolean hasReachableSettlement(Player other, int range) {
        final Player player = getPlayer();
        final List<Colony> ours = player.getColonyList();
        return any(other.getSettlements(), s -> s.getTile().isExploredBy(player)
            && any(ours, c -> c.getTile().getContiguity() == s.getTile().getContiguity()
                && c.getTile().getDistanceTo(s.getTile()) <= range));
    }

    // War at sea

    /**
     * Get the other colonial players that we are at war with.
     *
     * @return A list of enemy {@code Player}s.
     */
    public List<Player> getColonialEnemies() {
        final Player player = getPlayer();
        return transform(getGame().getLiveEuropeanPlayerList(player), p ->
            player.atWarWith(p) && !p.isMetropole() && !p.isREF());
    }

    /**
     * Get our strength at sea with respect to another player.
     *
     * @param other The other {@code Player}.
     * @return The strength ratio, one if the other has no warships.
     */
    public double getNavalRatio(Player other) {
        final NationSummary ns = getNationSummary(other);
        return (ns == null || ns.getNavalStrength() <= 0) ? 1.0
            : Player.strengthRatio(getPlayer().calculateStrength(true),
                                   ns.getNavalStrength());
    }

    /**
     * How many privateers does this player want to send out?  It is
     * the business of seafarers and merchants, and of the aggressive
     * to a lesser extent.  The "piracy" weight multiplies it.
     *
     * @return The number, from none to three for an ordinary nation.
     */
    public int getWantedPrivateers() {
        final AIProfile profile = getAIProfile();
        return (profile == null) ? 0
            : (int)Math.max(0, Math.round(getAIWeight("piracy", 1.0)
                    * ((2 * profile.getNaval()
                        + 2 * profile.getCommerce()
                        + profile.getAggression()) / 5.0 - 2.4)));
    }

    /**
     * How many privateers can our ports support?
     *
     * @param perPort The number for a port, before the "piracy" weight.
     * @return The number, at most what is wanted.
     */
    public int getSupportedPrivateers(double perPort) {
        return Math.min(getWantedPrivateers(),
            (int)(getPlayer().getNumberOfPorts() * perPort
                * getAIWeight("piracy", 1.0)));
    }

    /**
     * Get the probability of winning that a captain wants before he
     * attacks another ship.
     *
     * @return The probability: the more aggressive, the smaller.
     */
    public double getBattleOdds() {
        final AIProfile profile = getAIProfile();
        return (profile == null) ? 0.5
            : 0.55 - 0.05 * (profile.getAggression() - AIProfile.NEUTRAL);
    }

    /** The odds that a pirate wants against an armed ship without loot. */
    private static final double PIRATE_ODDS = 0.65;

    /**
     * Get the probability of winning that a captain wants before he
     * attacks a particular ship.  Pirates are after cargo, and leave
     * warships alone unless they are easy prey.
     *
     * @param enemy The {@code Unit} to attack.
     * @return The probability.
     */
    public double getBattleOdds(Unit enemy) {
        return (isPirate() && enemy.isOffensiveUnit()
            && enemy.getVisibleGoodsCount() + enemy.getUnitCount() <= 0)
            ? Math.max(getBattleOdds(), PIRATE_ODDS) : getBattleOdds();
    }

    /**
     * Get the known coastal colonies of another player that are out of
     * reach for our army, unless a ship takes it there.
     *
     * @param other The other {@code Player}.
     * @return A list of {@code Colony}s.
     */
    public List<Colony> getInvasionTargets(Player other) {
        if (hasEnoughConquests()) return Collections.emptyList();
        final Player player = getPlayer();
        final List<Colony> ours = player.getColonyList();
        return transform(other.getConnectedPortList(), c ->
            c.getTile().isExploredBy(player) && isWorthAttack(c)
                && !any(ours, o -> o.getTile().getContiguity()
                        == c.getTile().getContiguity()
                    && o.getTile().getDistanceTo(c.getTile()) <= WAR_RANGE));
    }

    /**
     * Can we take the war to the shores of another player?  Takes a
     * ship, more troops than the colonies need, and some ambition.
     *
     * @param other The other {@code Player}.
     * @return True if a landing is possible.
     */
    private boolean canInvade(Player other) {
        final Player player = getPlayer();
        return getAIProfile().getAggression() >= AIProfile.NEUTRAL
            && player.getNumberOfPorts() > 0
            && any(player.getUnits(), u -> u.isNaval() && u.canCarryUnits())
            && count(player.getUnits(), u -> !u.isNaval() && u.isOffensiveUnit())
                >= player.getSettlementCount() + InvasionMission.MINIMUM_FORCE
            && !getInvasionTargets(other).isEmpty();
    }

    /**
     * Free a ship with cargo for the war: it delivers what is aboard,
     * and then takes nothing new.
     *
     * @param aiUnit The {@code AIUnit} that is needed.
     */
    public void callUp(AIUnit aiUnit) {
        calledUp.add(aiUnit.getUnit());
        final TransportMission tm = aiUnit.getMission(TransportMission.class);
        if (tm != null) tm.dropCollections();
    }

    /**
     * Do we ship our treasure to Europe, even if the Crown offers to?
     *
     * @return True if a ship comes for it.
     */
    public boolean isShippingTreasure() {
        return shippingTreasure;
    }

    /**
     * Get the price of the cheapest ship to transport treasure.
     *
     * @param space The least holds.
     * @return The price, or zero if there is none for sale.
     */
    int getTreasureShipPrice(int space) {
        return getSpecification().getUnitTypeList().stream()
            .filter(ut -> isShipForSale(ut) && isTreasureShip(ut, space))
            .mapToInt(ut -> getPlayer().getEuropeanPurchasePrice(
                new AbstractUnit(ut, Specification.DEFAULT_ROLE_ID, 1)))
            .filter(n -> n > 0 && n < INFINITY).min().orElse(0);
    }

    private static boolean isTreasureShip(UnitType ut, int space) {
        return !ut.isOffensive() && ut.getSpace() >= space;
    }

    /**
     * Buy a ship to transport treasure.
     *
     * @param space The least holds.
     * @return True if one was bought.
     */
    boolean buyTreasureShip(int space) {
        return buyShip(ut -> isTreasureShip(ut, space),
            Comparator.comparingInt(getPlayer().getEurope()::getUnitPrice));
    }

    /**
     * Is a ship needed for the war?
     *
     * @param unit The {@code Unit} to check.
     * @return True if it should not take new cargo.
     */
    public boolean isCalledUp(Unit unit) {
        return calledUp.contains(unit);
    }

    /**
     * Is there a field army that can take a settlement?
     *
     * @return True if there is artillery and an escort in the New World.
     */
    private boolean hasFieldArmy() {
        final Player player = getPlayer();
        return any(player.getUnits(), u -> u.hasTile() && u.hasAbility(Ability.BOMBARD))
            && count(player.getUnits(), u -> u.hasTile() && u.isMounted()
                && u.isArmed()) >= 2;
    }

    /**
     * Does this player take the land of a native nation by force?  Takes
     * more than an aggressive character: an army, a target nearby, and
     * no other war or danger to deal with.
     *
     * @param other The other {@code Player}.
     * @return True if it is time for a campaign.
     */
    private boolean isReadyToRaid(Player other) {
        final Player player = getPlayer();
        final Stance stance = player.getStance(other);
        return getAIProfile() != null && other.isIndian()
            && (stance == Stance.PEACE || stance == Stance.CEASE_FIRE)
            && getGame().getTurn().getNumber() % STRATEGY_INTERVAL == 0
            && strategy != AIStrategy.DEFEND && strategy != AIStrategy.INDEPENDENCE
            && isLikesAttackingNatives()
            && !any(getGame().getLivePlayers(player), p -> player.atWarWith(p)
                && !Player.isStandingWar(player, p))
            && hasFieldArmy() && hasReachableSettlement(other, RAID_RANGE);
    }

    /**
     * Get the ratio of strengths that invites this player to conquer.
     *
     * @return The ratio: the more aggressive, the smaller the advantage
     *     has to be.
     */
    private double getConquestRatio() {
        return STRONG_RATIO - 0.05
            * (getAIProfile().getAggression() - AIProfile.NEUTRAL);
    }

    /**
     * Does this player start wars of conquest with other colonies?
     *
     * @return True if its character and position allow it.
     */
    private boolean isWarlike() {
        final AIProfile profile = getAIProfile();
        return profile != null && profile.getAggression() >= 4
            && profile.getCooperation() <= 3 && !getPlayer().isRebel();
    }

    /**
     * Is there something to conquer from another colonial player?
     *
     * @param other The other {@code Player}.
     * @return True if it has a colony nearby, and is no ally.
     */
    private boolean isRival(Player other) {
        final Stance stance = getPlayer().getStance(other);
        return !other.isMetropole() && !other.isREF()
            && stance != Stance.ALLIANCE && stance != Stance.UNCONTACTED
            && Player.boundStance(getPlayer(), other) == null
            && hasReachableSettlement(other, WAR_RANGE);
    }

    /**
     * Does this player want its whole army?  In war and danger, but a
     * warlike player also prepares for the war with a rival.
     *
     * @return True if it does.
     */
    private boolean isArming() {
        return strategy.isMilitary()
            || (isWarlike() && (any(getGame()
                        .getLiveEuropeanPlayerList(getPlayer()), this::isRival)
                    || any(getColonialEnemies(), p ->
                        (getPlayer().isAlwaysAtWar()
                            || !Player.isStandingWar(getPlayer(), p))
                        && !getInvasionTargets(p).isEmpty())));
    }

    /**
     * Choose a European rival to start a war of conquest with.  Takes
     * more than an aggressive character: an army, a colony nearby, the
     * advantage of strength, and no other war or danger to deal with.
     * Allies are safe, and so is a rival we made peace with recently.
     *
     * @return The weakest suitable {@code Player}, or null if none.
     */
    private Player findRival() {
        final Player player = getPlayer();
        if (getGame().getTurn().getNumber() % STRATEGY_INTERVAL != 0
            || strategy == null || strategy.isMilitary()
            || !isWarlike() || !hasFieldArmy()) return null;
        final List<Player> rivals = transform(getGame()
            .getLiveEuropeanPlayerList(player), this::isRival);
        if (any(rivals, p -> player.atWarWith(p))) return null;

        final int strength = player.calculateStrength(false);
        Player best = null;
        double bestRatio = getConquestRatio();
        for (Player p : rivals) {
            if (turnsSince(p, HistoryEvent.HistoryEventType.MAKE_PEACE)
                < TRUCE_TURNS) continue;
            final NationSummary ns = getNationSummary(p);
            if (ns == null || ns.getMilitaryStrength() < 0) continue;
            final double ratio = Player.strengthRatio(strength, ns.getMilitaryStrength());
            if (ratio >= bestRatio) {
                best = p;
                bestRatio = ratio;
            }
        }
        return best;
    }

    /**
     * How long ago did something last happen between us and another player?
     *
     * @param other The other {@code Player}.
     * @param type The type of event.
     * @return The number of turns, or a very large number if never.
     */
    private int turnsSince(Player other, HistoryEvent.HistoryEventType type) {
        int last = -1;
        for (HistoryEvent h : getPlayer().getHistory()) {
            if (h.getEventType() == type && other.getId().equals(h.getPlayerId())) {
                last = Math.max(last, h.getTurn().getNumber());
            }
        }
        return (last < 0) ? INFINITY : getGame().getTurn().getNumber() - last;
    }

    /**
     * Is there a war with another colonial player to end by a treaty?
     *
     * @param other The other {@code Player}.
     * @return True if we are at war, or have a cease-fire.
     */
    private boolean canMakePeace(Player other) {
        final Stance stance = getPlayer().getStance(other);
        return getAIProfile() != null && other.isEuropean()
            && !other.isMetropole() && !other.isREF()
            && (stance == Stance.WAR || stance == Stance.CEASE_FIRE)
            && Player.boundStance(getPlayer(), other) == null;
    }

    /**
     * What is the end of a war worth to this player?  Depends on who is
     * winning, whether there is something to win, how long it takes, the
     * other enemies, and the character.
     *
     * @param other The enemy {@code Player}.
     * @return The value in gold, negative if we would rather fight on.
     */
    int evaluatePeace(Player other) {
        final Player player = getPlayer();
        final AIProfile profile = getAIProfile();
        final NationSummary ns = getNationSummary(other);
        final double ratio = (ns == null || ns.getMilitaryStrength() < 0) ? 0.5
            : Player.strengthRatio(player.calculateStrength(false),
                                   ns.getMilitaryStrength());
        final int turns = turnsSince(other, HistoryEvent.HistoryEventType.DECLARE_WAR)
            - WAR_PATIENCE;

        int value = (int)Math.round(2000 * (0.5 - ratio));
        value += 100 * (profile.getCooperation() - profile.getAggression());
        value += (turns < 0) ? 50 * turns : 20 * Math.min(turns, 30);
        value += 200 * count(getGame().getLiveEuropeanPlayerList(player),
            p -> p != other && !p.isMetropole() && player.atWarWith(p)
                && !Player.isStandingWar(player, p));
        if (!hasReachableSettlement(other, WAR_RANGE) && !canInvade(other)) {
            value += 300; // Nothing to win
        } else if (strategy == AIStrategy.CONQUER
            && ratio >= getConquestRatio()) {
            value -= 400; // Finish the job
        }
        if (strategy == AIStrategy.INDEPENDENCE) value += 300;
        return value;
    }

    /**
     * Demand gold for the peace that another player asks for.
     *
     * @param agreement The {@code DiplomaticTrade} to add the demand to.
     * @param other The other {@code Player}.
     * @param price The gold to demand, on top of what is offered.
     * @return True if the agreement is now acceptable to us.
     */
    private boolean demandTribute(DiplomaticTrade agreement, Player other,
                                  int price) {
        for (TradeItem item : agreement.getItems()) {
            if (!(item instanceof GoldTradeItem)) continue;
            if (item.getSource() != other) return false;
            price += item.getGold();
        }
        if (!other.checkGold(price)) return false;
        agreement.add(new GoldTradeItem(getGame(), other, getPlayer(), price));
        return true;
    }

    /**
     * Are the conditions for independence met, or lacking only a little
     * rebel support?  A few settlers can be full of it, so there have to
     * be some real colonies as well.
     *
     * @return True if independence is near.
     */
    private boolean isIndependenceNear() {
        final Player player = getPlayer();
        if (!player.isColonial() || count(player.getColonies(),
                c -> c.getUnitCount() >= 3) < 3) return false;
        final Event event = getSpecification().getEvent("model.event.declareIndependence");
        if (event == null) return false;
        for (Limit limit : event.getLimitValues()) {
            if (limit.evaluate(player)) continue;
            final Integer needed = limit.getRightHandSide().getValue(getGame());
            if (!"model.limit.independence.rebels".equals(limit.getId())
                || needed == null
                || player.getSoL() < NEAR_INDEPENDENCE * needed) return false;
        }
        return true;
    }

    /**
     * Does this player get ready to rebel?
     *
     * @return True if its people nearly want independence, and it needs
     *     an army for that.
     */
    public boolean isPreparingRebellion() {
        return preparingRebellion;
    }

    /**
     * Declare independence, if this player has the support and the
     * strength for it, and no other danger to deal with.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    void declareIndependence(LogBuilder lb) {
        final IndependencePlanner planner = new IndependencePlanner(this);
        if (strategy == AIStrategy.DEFEND || !planner.isReady(lb)) return;
        final Player player = getPlayer();
        final String nation = Messages.message(player.getNationLabel());
        final String country = (player.isNewLandNamed())
            ? player.getNewLandName()
            : Messages.message(player.getCountryLabel());
        if (!AIMessage.askDeclareIndependence(this, nation, country)
            || player.isColonial()) {
            logger.warning("Independence refused: " + player.getDebugName());
            return;
        }
        if (!player.isRebel()) {
            logger.info("AI " + player.getNation().getSuffix() + " was given"
                + " independence, turn " + getGame().getTurn().getNumber()
                + ", strength " + planner.getBalance());
            return;
        }
        logger.info("AI " + player.getNation().getSuffix() + " declared"
            + " independence, turn " + getGame().getTurn().getNumber()
            + ", strength " + planner.getBalance());
        // The crown seized everything in Europe.
        clearAIUnits();
        player.clearNationCache();
        planner.mobilize(lb);
    }

    /**
     * Is there a colonist without work in a colony, to found a new one?
     *
     * @return True if a colonist is available.
     */
    private boolean hasSpareColonist() {
        return any(getPlayer().getUnits(), u -> u.isColonist() && !u.isArmed()
            && u.getType().canBuildColony()
            && !(u.getLocation() instanceof net.sf.freecol.common.model.WorkLocation));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeAIObject(AIObject ao) {
        if (ao instanceof AIColony) {
            removeAIColony((AIColony)ao);
        } else {
            super.removeAIObject(ao);
        }
    }

    /**
     * Remove one of our colonies.
     *
     * @param aic The {@code AIColony} to remove.
     */
    private void removeAIColony(AIColony aic) {
        final Colony colony = aic.getColony();
        
        Set<TileImprovementPlan> tips = new HashSet<>();
        for (Tile t : colony.getOwnedTiles()) {
            TileImprovementPlan tip = tipMap.remove(t);
            if (tip != null) tips.add(tip);
        }

        for (AIGoods aig : aic.getExportGoods()) {
            if (Map.isSameLocation(aig.getLocation(), colony)) {
                aig.changeTransport(null);
                aig.dispose();
            }
        }

        transportDemand.remove(colony);

        Set<Wish> wishes = new HashSet<>(aic.getWishes());
        for (AIUnit aiu : getAIUnits()) {
            PioneeringMission pm = aiu.getMission(PioneeringMission.class);
            if (pm != null) {
                if (tips.contains(pm.getTileImprovementPlan())) {
                    logger.info(pm + " collapses with loss of " + colony);
                    aiu.changeMission(null);
                }
                continue;
            }
            WishRealizationMission
                wm = aiu.getMission(WishRealizationMission.class);
            if (wm != null) {
                if (wishes.contains(wm.getWish())) {
                    logger.info(wm + " collapses with loss of " + colony);
                    aiu.changeMission(null);
                }
                continue;
            }
        }
    }

    /**
     * Initialize the static fields that would be final but for
     * needing the specification.
     *
     * @param spec The {@code Specification} to initialize from.
     */
    private static synchronized void initializeFromSpecification(Specification spec) {
        if (pioneerRole != null) return;
        pioneerRole = spec.getRoleWithAbility(Ability.IMPROVE_TERRAIN, null);
        scoutRole = spec.getRoleWithAbility(Ability.SPEAK_WITH_CHIEF, null);
        liftBoycottCheatPercent
            = spec.getInteger(GameOptions.LIFT_BOYCOTT_CHEAT);
        equipScoutCheatPercent
            = spec.getInteger(GameOptions.EQUIP_SCOUT_CHEAT);
        equipPioneerCheatPercent
            = spec.getInteger(GameOptions.EQUIP_PIONEER_CHEAT);
        landUnitCheatPercent
            = spec.getInteger(GameOptions.LAND_UNIT_CHEAT);
        offensiveLandUnitCheatPercent
            = spec.getInteger(GameOptions.OFFENSIVE_LAND_UNIT_CHEAT);
        offensiveNavalUnitCheatPercent
            = spec.getInteger(GameOptions.OFFENSIVE_NAVAL_UNIT_CHEAT);
        transportNavalUnitCheatPercent
            = spec.getInteger(GameOptions.TRANSPORT_NAVAL_UNIT_CHEAT);
    }

    /**
     * Get the list of badly defended colonies.
     *
     * @return A list of {@code AIColony}s that were badly
     *     defended at the start of this turn.
     */
    protected List<AIColony> getBadlyDefended() {
        return badlyDefended;
    }

    /**
     * Simple initialization of AI missions given that we know the starting
     * conditions.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void initializeMissions(LogBuilder lb) {
        final AIMain aiMain = getAIMain();
        List<AIUnit> aiUnits = getAIUnits();
        lb.add("\n  Initialize ");
        
        // Find all the carriers with potential colony builders on board,
        // give them missions.
        final Map map = getGame().getMap();
        final int maxRange = map.getWidth() + map.getHeight();
        Location target;
        Mission m;
        TransportMission tm;
        for (AIUnit aiCarrier : aiUnits) {
            if (aiCarrier.hasMission()) continue;
            Unit carrier = aiCarrier.getUnit();
            if (!carrier.isNaval()) continue;
            target = null;
            for (Unit u : carrier.getUnitList()) {
                AIUnit aiu = aiMain.getAIUnit(u);
                for (int range = buildingRange; range < maxRange;
                     range += buildingRange) {
                    target = BuildColonyMission.findMissionTarget(aiu, range, false);
                    if (target != null) break;
                }
                if (target == null) {
                    throw new RuntimeException("Initial colony fail: " + u);
                }
                if ((m = getBuildColonyMission(aiu, target)) != null) {
                    lb.add(m, ", ");
                }
            }
            // Initialize the carrier mission after the cargo units
            // have a valid mission so that the transport list and
            // mission target do not break.
            tm = (TransportMission)getTransportMission(aiCarrier);
            if (tm != null) {
                lb.add(tm);
                for (Unit u : carrier.getUnitList()) {
                    AIUnit aiu = getAIMain().getAIUnit(u);
                    if (aiu == null) continue;
                    tm.queueTransportable(aiu, false, lb);
                }
            }
        }

        // Put in some backup missions.
        lb.mark();
        walks.clear();
        for (AIUnit aiu : aiUnits) {
            if (aiu.hasMission()) continue;
            if ((m = getSimpleMission(aiu)) != null) lb.add(m, ", ");
        }
        if (lb.grew("\n  Backup: ")) lb.shrink(", ");
    }

    /**
     * Cheat by adding gold to guarantee the player has a minimum amount.
     *
     * @param amount The minimum amount of gold required.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void cheatGold(int amount, LogBuilder lb) {
        final Player player = getPlayer();
        int gold = player.getGold();
        if (gold < amount) {
            amount -= gold;
            player.modifyGold(amount);
            lb.add("added ", amount, " gold");
        }
        player.logCheat(amount + " gold");
    }

    /**
     * Cheats for the AI.  Please try to centralize cheats here.
     *
     * FIXME: Remove when the AI is good enough.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void cheat(LogBuilder lb) {
        final AIMain aiMain = getAIMain();
        if (!aiMain.getFreeColServer().getSinglePlayer()) return;

        final Player player = getPlayer();
        if (player.getPlayerType() != PlayerType.COLONIAL) return;
        lb.mark();

        final Specification spec = getSpecification();
        final Game game = getGame();
        final Market market = player.getMarket();
        final Europe europe = player.getEurope();
        final Random air = getAIRandom();
        final List<GoodsType> arrears = new ArrayList<>();
        if (market != null) {
            arrears.addAll(transform(spec.getGoodsTypeList(),
                                     gt -> market.getArrears(gt) > 0));
        }
        final int nCheats = arrears.size() + 6; // 6 cheats + arrears
        int[] randoms = randomInts(logger, "cheats", air, 100, nCheats);
        int cheatIndex = 0;

        for (GoodsType goodsType : arrears) {
            if (randoms[cheatIndex++] < liftBoycottCheatPercent) {
                market.setArrears(goodsType, 0);
                // Just remove one goods party modifier (we can not
                // currently identify which modifier applies to which
                // goods type, but that is not worth fixing for the
                // benefit of `temporary' cheat code).  If we do not
                // do this, AI colonies accumulate heaps of party
                // modifiers because of the cheat boycott removal.
                final CachingFunction<Colony, Modifier> partyModifierMapper
                    = new CachingFunction<>(c ->
                        first(transform(c.getModifiers(), partyPred)));
                Colony party = getRandomMember(logger, "end boycott",
                    transform(player.getColonies(),
                              isNotNull(c -> partyModifierMapper.apply(c))),
                    air);
                if (party != null) {
                    party.removeModifier(partyModifierMapper.apply(party));
                    lb.add("lift-boycott at ", party, ", ");
                    player.logCheat("lift boycott at " + party.getName());
                }
            }
        }
    
        if (!europe.isEmpty()
            && scoutsNeeded() > 0
            && randoms[cheatIndex++] < equipScoutCheatPercent) {
            for (Unit u : transform(europe.getUnits(), equipPred)) {
                try {
                    int g = europe.priceGoods(u.getGoodsDifference(scoutRole, 1));
                    cheatGold(g, lb);
                } catch (FreeColException fce) {
                    continue;
                }
                if (getAIUnit(u).equipForRole(spec.getRoleWithAbility(Ability.SPEAK_WITH_CHIEF, null))) {
                    lb.add(" to equip scout ", u, ", ");
                    player.logCheat("Equip scout " + u.toShortString());
                    break;
                }
            }
        }

        if (!europe.isEmpty()
            && pioneersNeeded() > 0
            && randoms[cheatIndex++] < equipPioneerCheatPercent) {
            for (Unit u : transform(europe.getUnits(), equipPred)) {
                try {
                    int g = europe.priceGoods(u.getGoodsDifference(pioneerRole, 1)); 
                    cheatGold(g, lb);
                } catch (FreeColException fce) {
                    continue;
                }
                if (getAIUnit(u).equipForRole(spec.getRoleWithAbility(Ability.IMPROVE_TERRAIN, null))) {
                    lb.add(" to equip pioneer ", u, ", ");
                    player.logCheat("Equip pioneer " + u.toShortString());
                    break;
                }
            }
        }

        if (randoms[cheatIndex++] < landUnitCheatPercent) {
            final Predicate<Entry<UnitType, List<WorkerWish>>> bestWishPred = e -> {
                UnitType ut = e.getKey();
                return ut != null && ut.isAvailableTo(player)
                    && europe.getUnitPrice(ut) != UNDEFINED
                    && any(e.getValue());
            };
            WorkerWish bestWish = maximize(transform(workerWishes.entrySet(),
                                                     bestWishPred,
                                                     e -> first(e.getValue()),
                                                     Collectors.toSet()),
                ValuedAIObject.ascendingValueComparator);
            // Rather a few ordinary colonists than one expensive expert.
            // No gifts for who can pay for it, and nobody has to come
            // over while there are people without work.
            final boolean ordinary = bestWish == null
                || isTooExpensive(bestWish.getUnitType());
            if (ordinary && hasIdlePeople()) {
                lb.add("enough people, ");
            } else if (player.checkGold(2 * ((bestWish == null)
                        ? player.getEuropeanRecruitPrice()
                        : europe.getUnitPrice(bestWish.getUnitType())))) {
                lb.add("rich enough, ");
            } else if (bestWish != null && ordinary) {
                int budget = europe.getUnitPrice(bestWish.getUnitType());
                AIUnit aiu;
                for (int price; (price = player.getEuropeanRecruitPrice())
                         <= budget; budget -= price) {
                    cheatGold(price, lb);
                    if ((aiu = recruitAIUnitInEurope(-1)) == null) break;
                    lb.add(" to recruit ", aiu.getUnit(), ", ");
                    player.logCheat("Make " + aiu.getUnit());
                }
            } else {
                int cost = (bestWish != null)
                    ? europe.getUnitPrice(bestWish.getUnitType())
                    : (player.getImmigration() < player.getImmigrationRequired() / 2)
                    ? player.getEuropeanRecruitPrice()
                    : INFINITY;
                if (cost != INFINITY) {
                    cheatGold(cost, lb);
                    AIUnit aiu;
                    if (bestWish == null) {
                        if ((aiu = recruitAIUnitInEurope(-1)) != null) {
                            // let giveNormalMissions look after the mission
                            lb.add(" to recruit ", aiu.getUnit(), ", ");
                        }
                    } else {
                        if ((aiu = trainAIUnitInEurope(bestWish.getUnitType())) != null) {
                            Mission m = getWishRealizationMission(aiu, bestWish);
                            if (m != null) {
                                lb.add(" to train for ", m, ", ");
                            } else {
                                lb.add(" to train ", aiu.getUnit(), ", ");
                            }
                        }
                    }
                    if (aiu != null) player.logCheat("Make " + aiu.getUnit());
                }
            }
        }

        if (game.getTurn().getNumber() > 300
            && player.isAtWar()
            && randoms[cheatIndex++] < offensiveLandUnitCheatPercent) {
            // - collect enemies, prefer not to antagonize the strong or
            //   crush the weak
            List<Player> wars = transform(game.getLivePlayers(player),
                                          x -> player.atWarWith(x));
            List<Player> preferred = new ArrayList<>(wars.size());
            List<Player> enemies = new ArrayList<>(wars.size());
            for (Player p : wars) {
                enemies.add(p);
                double strength = getStrengthRatio(p);
                if (strength < 3.0/2.0 && strength > 2.0/3.0) {
                    preferred.add(p);
                }
            }
            if (!preferred.isEmpty()) {
                enemies.clear();
                enemies.addAll(preferred);
            }
            List<Colony> colonies = player.getColonyList();
            // Find a target to attack.
            Location target = null;
            // Few colonies?  Attack the weakest European port
            if (colonies.size() < 3) {
                final Comparator<Colony> targetScore
                    = cachingDoubleComparator(c -> {
                            double score = 100000.0 / c.getUnitCount();
                            Building stockade = c.getStockade();
                            return (stockade == null) ? 1.0
                                : score / (stockade.getLevel() + 1.5);
                        });
                target = maximize(flatten(enemies, Player::isEuropean,
                                          Player::getConnectedPorts),
                                  targetScore);
            }
            // Otherwise attack something near a weak colony
            if (target == null && !colonies.isEmpty()) {
                List<AIColony> bad = new ArrayList<>(getBadlyDefended());
                if (bad.isEmpty()) bad.addAll(getAIColonies());
                AIColony defend = getRandomMember(logger,
                    "AIColony to defend", bad, air);
                Tile center = defend.getColony().getTile();
                Tile t = game.getMap().searchCircle(center,
                    GoalDeciders.getEnemySettlementGoalDecider(enemies),
                    30);
                if (t != null) target = t.getSettlement();
            }
            if (target != null) {
                List<AbstractUnit> aMercs = new ArrayList<>();
                int aPrice = player.getMonarch().loadMercenaries(air, aMercs);
                if (aPrice > 0) {
                    List<Unit> mercs = ((ServerPlayer)player)
                        .createUnits(aMercs, europe, air);
                    for (Unit u : mercs) {
                        AIUnit aiu = getAIUnit(u);
                        if (aiu == null) continue; // Can not happen
                        player.logCheat("Enlist " + aiu.getUnit());
                        Mission m = getSeekAndDestroyMission(aiu, target);
                        if (m != null) {
                            lb.add("enlisted ", m, ", ");
                        } else {
                            lb.add("enlisted ", aiu.getUnit(), ", ");
                        }
                    }
                }
            }
        }
            
        // Always cheat a new armed ship if the navy is destroyed,
        // otherwise if the navy is below average the chance to cheat
        // is proportional to how badly below average.
        double naval = getNavalStrengthRatio();
        int nNaval = (player.getUnitCount(true) == 0) ? 100
            : (0.0f < naval && naval < 0.5f)
            ? (int)(naval * offensiveNavalUnitCheatPercent)
            : -1;
        final Function<UnitType, RandomChoice<UnitType>> mapper = ut ->
            new RandomChoice<>(ut, 100000 / europe.getUnitPrice(ut));
        if (randoms[cheatIndex++] < nNaval) {
            cheatUnit(transform(spec.getUnitTypeList(),
                                ut -> ut.hasAbility(Ability.NAVAL_UNIT)
                                    && ut.isAvailableTo(player)
                                    && ut.hasPrice()
                                    && ut.isOffensive(),
                                mapper), "offensive-naval", lb);
        }
        // Only cheat carriers if they have work to do.
        int nCarrier = (nNavalCarrier > 0) ? transportNavalUnitCheatPercent
            : -1;
        if (randoms[cheatIndex++] < nCarrier) {
            cheatUnit(transform(spec.getUnitTypeList(),
                                ut -> ut.hasAbility(Ability.NAVAL_UNIT)
                                    && ut.isAvailableTo(player)
                                    && ut.hasPrice()
                                    && ut.getSpace() > 0,
                                mapper), "transport-naval", lb);
        }

        if (lb.grew("\n  Cheats: ")) lb.shrink(", ");
    }

    /**
     * Cheat-build a unit in Europe.
     *
     * @param rc A list of random choices to choose from.
     * @param what A description of the unit.
     * @param lb A {@code LogBuilder} to log to.
     * @return The {@code AIUnit} built.
     */
    private AIUnit cheatUnit(List<RandomChoice<UnitType>> rc, String what,
                             LogBuilder lb) {
        UnitType unitToPurchase
            = RandomChoice.getWeightedRandom(logger, "Cheat which unit",
                                             rc, getAIRandom());
        return (unitToPurchase == null) ? null
            : cheatUnit(unitToPurchase, what, lb);
    }

    /**
     * Cheat-build a unit in Europe.
     *
     * @param unitType The {@code UnitType} to build.
     * @param what A description of the unit.
     * @param lb A {@code LogBuilder} to log to.
     * @return The {@code AIUnit} built.
     */
    private AIUnit cheatUnit(UnitType unitType, String what, LogBuilder lb) {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        int cost = europe.getUnitPrice(unitType);
        cheatGold(cost, lb);
        AIUnit result = trainAIUnitInEurope(unitType);
        lb.add(" to build ", what, " ", unitType.getSuffix(),
            ((result != null) ? "" : "(failed)"), ", ");
        if (result == null) return null;
        player.logCheat("Build " + result.getUnit());
        return result;
    }

    /**
     * Assign transportable units and goods to available carriers.
     *
     * These supply driven assignments supplement the demand driven
     * calls inside TransportMission.
     *
     * @param transportables A list of {@code TransportableAIObject}s to
     *     allocated transport for.
     * @param missions A list of {@code TransportMission}s to potentially
     *     assign more transportables to.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void allocateTransportables(List<TransportableAIObject> transportables,
                                       List<TransportMission> missions,
                                       LogBuilder lb) {
        if (transportables.isEmpty()) return;
        if (missions.isEmpty()) return;

        lb.add("\n  Allocate Transport cargo=", transportables.size(),
               " carriers=", missions.size());
        //for (TransportableAIObject t : urgent) lb.add(" ", t);
        //lb.add(" ->");
        //for (Mission m : missions) lb.add(" ", m);

        LogBuilder lb2 = new LogBuilder(0);
        TransportMission best;
        float bestValue;
        boolean present;
        int i = 0;
        outer: while (i < transportables.size()) {
            if (missions.isEmpty()) break;
            TransportableAIObject t = transportables.get(i);
            lb.add(" for ", t);
            best = null;
            bestValue = 0.0f;
            present = false;
            for (TransportMission tm : missions) {
                if (!tm.spaceAvailable(t)) continue;
                Cargo cargo = tm.makeCargo(t, lb2);
                if (cargo == null) { // Serious problem with this cargo
                    transportables.remove(i);
                    continue outer;
                }
                int turns = cargo.getTurns();
                float value;
                if (turns == 0) {
                    value = tm.destinationCapacity();
                    if (!present) bestValue = 0.0f; // reset
                    present = true;
                } else {
                    value = (present) ? -1.0f
                        : (float)t.getTransportPriority() / turns;
                }
                if (bestValue < value) {
                    bestValue = value;
                    best = tm;
                }
            }
            if (best == null) {
                lb.add(" nothing found");
            } else {
                lb.add(" ", best.getUnit(), " chosen");
                if (best.queueTransportable(t, false, lb)) {
                    claimTransportable(t);
                    if (best.destinationCapacity() <= 0) {
                        missions.remove(best);
                    }
                } else {
                    missions.remove(best);
                }
            }
            i++;
        }
    }

    /**
     * Brings gifts to nice players with nearby colonies.
     *
     * FIXME: European players can also bring gifts!  However, this
     * might be folded into a trade mission, since European gifts are
     * just a special case of trading.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void bringGifts(@SuppressWarnings("unused") LogBuilder lb) {
        return;
    }

    /**
     * Demands goods from players with nearby colonies.
     *
     * FIXME: European players can also demand tribute!
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void demandTribute(@SuppressWarnings("unused") LogBuilder lb) {
        return;
    }


    // Tile Improvement handling

    /**
     * Rebuilds a map of locations to TileImprovementPlans.
     *
     * Called by startWorking at the start of every turn.
     *
     * Public for the test suite.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    public void buildTipMap(LogBuilder lb) {
        tipMap.clear();
        for (AIColony aic : getAIColonies()) {
            for (TileImprovementPlan tip : aic.getTileImprovementPlans()) {
                if (tip == null || tip.isComplete()) {
                    aic.removeTileImprovementPlan(tip);
                } else if (tip.getPioneer() != null) {
                    // Do nothing, remove when complete
                } else if (!tip.validate()) {
                    aic.removeTileImprovementPlan(tip);
                    tip.dispose();
                } else if (tip.getTarget() == null) {
                    logger.warning("No target for tip: " + tip);
                } else {
                    TileImprovementPlan other = tipMap.get(tip.getTarget());
                    if (other == null || other.getValue() < tip.getValue()) {
                        tipMap.put(tip.getTarget(), tip);
                    }
                }
            }
        }
        for (TileImprovementPlan tip : getRoads().getPlans()) {
            TileImprovementPlan other = tipMap.get(tip.getTarget());
            if (other == null || other.getValue() < tip.getValue()) {
                tipMap.put(tip.getTarget(), tip);
            }
        }
        if (!tipMap.isEmpty()) {
            lb.add("\n  Improvements:");
            forEachMapEntry(tipMap, e -> {
                    Tile t = e.getKey();
                    TileImprovementPlan tip = e.getValue();
                    AIUnit pioneer = tip.getPioneer();
                    lb.add(" ", t, "=", tip.getType().getSuffix());
                    if (pioneer != null) lb.add("/", pioneer.getUnit());
                });
        }                
    }

    /**
     * Update the tip map with tips from a new colony.
     *
     * @param aic The new {@code AIColony}.
     */
    private void updateTipMap(AIColony aic) {
        for (TileImprovementPlan tip : aic.getTileImprovementPlans()) {
            tipMap.put(tip.getTarget(), tip);
        }
    }

    /** Get what plans the roads to other settlements. */
    RoadPlanner getRoads() {
        if (this.roads == null) this.roads = new RoadPlanner(this);
        return this.roads;
    }

    /**
     * Gets the best plan for a tile from the tipMap.
     *
     * @param tile The {@code Tile} to lookup.
     * @return The best plan for a tile.
     */
    public TileImprovementPlan getBestPlan(Tile tile) {
        return (tipMap == null) ? null : tipMap.get(tile);
    }

    /**
     * Gets the best plan for a colony from the tipMap.
     *
     * @param colony The {@code Colony} to check.
     * @return The tile with the best plan for a colony, or null if none found.
     */
    public Tile getBestPlanTile(Colony colony) {
        final Comparator<TileImprovementPlan> valueComp
            = Comparator.comparingInt(TileImprovementPlan::getValue);
        final Function<Tile, TileImprovementPlan> tileMapper = t ->
            tipMap.get(t);
        TileImprovementPlan best
            = maximize(map(colony.getOwnedTiles(), tileMapper),
                       isNotNull(), valueComp);
        return (best == null) ? null : best.getTarget();
    }

    /**
     * Remove a {@code TileImprovementPlan} from the relevant colony.
     *
     * @param plan The {@code TileImprovementPlan} to remove.
     */
    public void removeTileImprovementPlan(TileImprovementPlan plan) {
        if (plan == null) return;
        if (plan.getTarget() != null) tipMap.remove(plan.getTarget());
        for (AIColony aic : getAIColonies()) {
            if (aic.removeTileImprovementPlan(plan)) break;
        }
    }


    // Transport handling

    /**
     * Update the transport of a unit following a target change.
     *
     * If the target has changed
     * - drop all non-boarded transport unless the target is the same
     * - dump boarded transport with no target
     * - requeue all boarded transport unless the target is the same
     *
     * @param aiu The {@code AIUnit} to check.
     * @param oldTarget The old target {@code Location}.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void updateTransport(AIUnit aiu, Location oldTarget, LogBuilder lb) {
        final AIUnit aiCarrier = aiu.getTransport();
        final Mission newMission = aiu.getMission();
        final Location newTarget = (newMission == null) ? null
            : newMission.getTarget();
        TransportMission tm;
        if (aiCarrier != null
            && (tm = aiCarrier.getMission(TransportMission.class)) != null
            && !Map.isSameLocation(oldTarget, newTarget)) {
            if (aiu.getUnit().getLocation() != aiCarrier.getUnit()) {
                lb.add(", drop transport ", aiCarrier.getUnit());
                aiu.dropTransport();
            } else if (newTarget == null) {
                tm.dumpTransportable(aiu, lb);
            } else {
                tm.requeueTransportable(aiu, lb);
            }
        }
    }

    /**
     * Checks if a transportable needs transport.
     *
     * @param t The {@code TransportableAIObject} to check.
     * @return True if no transport is already present or the
     *     transportable is already aboard a carrier, and there is a
     *     well defined source and destination location.
     */
    private boolean requestsTransport(TransportableAIObject t) {
        return t.getTransport() == null
            && t.getTransportDestination() != null
            && t.getTransportSource() != null
            && !(t.getLocation() instanceof Unit);
    }

    /**
     * Checks that the carrier assigned to a transportable is has a
     * transport mission and the transport is queued thereon.
     *
     * @param t The {@code TransportableAIObject} to check.
     * @return True if all is well.
     */
    boolean checkTransport(TransportableAIObject t) {
        AIUnit aiCarrier = t.getTransport();
        if (aiCarrier == null) return false;
        TransportMission tm = aiCarrier.getMission(TransportMission.class);
        if (tm != null && tm.isTransporting(t)) return true;
        // The troops of a landing stay aboard until the ship is there.
        if (t.getLocation() == aiCarrier.getUnit()
            && (NavalCoordinator.isInvading(aiCarrier)
                || aiCarrier.hasMission(TreasureFleetMission.class))) return true;
        t.changeTransport(null);
        return false;
    }

    /**
     * Changes the needed wagons map for a specified tile/contiguity.
     * If the change is zero, that is a special flag that a connected
     * port is available, and thus that the map should be initialized
     * for that contiguity.
     *
     * @param tile The {@code Tile} to derive the contiguity from.
     * @param amount The change to make.
     */
    private void changeNeedWagon(Tile tile, int amount) {
        if (tile == null) return;
        int contig = tile.getContiguity();
        if (contig > 0) {
            Integer i = wagonsNeeded.get(contig);
            if (i == null) {
                if (amount == 0) wagonsNeeded.put(contig, 0);
            } else {
                wagonsNeeded.put(contig, i + amount);
            }
        }
    }

    /**
     * Rebuild the transport maps.
     * Count the number of transports requiring naval/land carriers.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void buildTransportMaps(LogBuilder lb) {
        transportDemand.clear();
        transportSupply.clear();
        wagonsNeeded.clear();
        nNavalCarrier = 0;

        // Prime the wagonsNeeded map with contiguities with a connected port
        for (AIColony aic : getAIColonies()) {
            Colony colony = aic.getColony();
            if (colony.isConnectedPort()) changeNeedWagon(colony.getTile(), 0);
        }

        for (AIUnit aiu : getAIUnits()) {
            if (aiu.hasMission() && !aiu.getMission().isValid()) continue;
            Unit u = aiu.getUnit();
            if (u.isCarrier()) {
                if (u.isNaval()) {
                    nNavalCarrier--;
                } else if (!aiu.hasMission(NativeTradeMission.class)) {
                    changeNeedWagon(u.getTile(), -1);
                }
            } else {
                checkTransport(aiu);
                if (requestsTransport(aiu)) {
                    transportSupply.add(aiu);
                    aiu.incrementTransportPriority();
                    nNavalCarrier++;
                }
            }
        }

        for (AIColony aic : getAIColonies()) {
            for (AIGoods aig : aic.getExportGoods()) {
                checkTransport(aig);
                if (requestsTransport(aig)) {
                    transportSupply.add(aig);
                    aig.incrementTransportPriority();
                    Location src = aig.getTransportSource();
                    Location dst = aig.getTransportDestination();
                    if (!Map.isSameContiguity(src, dst)) {
                        nNavalCarrier++;
                    }
                }
            }
            Colony colony = aic.getColony();
            if (!colony.isConnectedPort()) {
                changeNeedWagon(colony.getTile(), 1);
            }
        }

        for (Wish w : getWishes()) {
            TransportableAIObject t = w.getTransportable();
            if (t != null && t.getTransport() == null
                && t.getTransportDestination() != null) {
                Location loc = Location.upLoc(t.getTransportDestination());
                appendToMapList(transportDemand, loc, w);
            }
        }

        if (!transportSupply.isEmpty()) {
            lb.add("\n  Transport Supply:");
            for (TransportableAIObject t : transportSupply) {
                lb.add(" ", t.getTransportPriority(), "+", t);
            }
        }
        if (!transportDemand.isEmpty()) {
            lb.add("\n  Transport Demand:");
            forEachMapEntry(transportDemand, e -> {
                    Location ld = e.getKey();
                    lb.add("\n    ", ld, "[");
                    for (Wish w : e.getValue()) lb.add(" ", w);
                    lb.add(" ]");
                });
        }
    }

    /**
     * Gets all transportables sorted by values.
     *
     * @return The transportables in descending order.
     */
    public List<TransportableAIObject> getTransportables() {
        return sort(transportSupply, ValuedAIObject.descendingValueComparator);
    }
    
    /**
     * Gets the most urgent transportables.
     *
     * @return The most urgent of the available transportables.
     */
    public List<TransportableAIObject> getUrgentTransportables() {
        /*
        List<TransportableAIObject> urgent
            = sort(transportSupply, ValuedAIObject.descendingValueComparator);
        // Do not let the list exceed 10% of all transports
        int urge = urgent.size();
        urge = Math.max(2, (urge + 5) / 10);
        while (urgent.size() > urge) urgent.remove(urge);
        return urgent;
        */

        /*
         * Deactived the code above for now since I cannot detect any difference
         * when activated ... and if we activate it again, please use something
         * like this instead::
         * 
         * final int urgentNumber = Math.max(2, (urgent.size() + 5) / 10;
         * return urgent.subList(0, Math.min(urgent.size(), urgentNumber));
         */
        
        return List.of();
    }

    /**
     * Allows a TransportMission to signal that it has taken responsibility
     * for a TransportableAIObject.
     *
     * @param t The {@code TransportableAIObject} being claimed.
     * @return True if the transportable was claimed from the supply map.
     */
    public boolean claimTransportable(TransportableAIObject t) {
        return transportSupply.remove(t);
    }

    /**
     * Rearrange colonies.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void rearrangeColonies(LogBuilder lb) {
        for (AIColony aic : getAIColonies()) aic.rearrangeColony(lb);
    }


    // Wish handling

    /**
     * Suppress European trade in a goods type.  A goods party and
     * boycott is incoming.
     *
     * @param type The {@code GoodsType} to suppress.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void suppressEuropeanTrade(GoodsType type, LogBuilder lb) {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();

        lb.add("  Suppressing trade in ", type.getSuffix());
        List<Unit> units = new ArrayList<>(europe.getUnitList());
        units.addAll(player.getHighSeas().getUnitList());
        for (Unit u : units) {
            int amount;
            AIUnit aiu;
            if (u.isCarrier() && (amount = u.getGoodsCount(type)) > 0
                && (aiu = getAIUnit(u)) != null
                && AIMessage.askUnloadGoods(type, amount, aiu)) {
                lb.add(", ", u, " sold ", amount);
            }
        }
        for (AIUnit aiu : getAIUnits()) {
            TransportMission tm = aiu.getMission(TransportMission.class);
            if (tm != null) tm.suppressEuropeanTrade(type, lb);
        }           

        int n = 0;
        List<GoodsWish> wishes = goodsWishes.get(type);
        if (wishes != null) {
            for (GoodsWish gw : wishes) {
                if (gw.getGoodsType() == type
                    && gw.getDestination() == europe) {
                    if (gw.getTransportable() instanceof AIGoods) {
                        AIGoods aig = (AIGoods)gw.getTransportable();
                        consumeGoodsWish(aig, gw);
                        aig.setTransportDestination(null);
                    }
                    gw.dispose();
                    n++;
                }
            }
            if (n > 0) lb.add(", dropped ", n, " goods wishes");
        }
        lb.add(".");
    }
                
    /**
     * Gets a list of the wishes at a given location for a unit type.
     *
     * @param loc The {@code Location} to look for wishes at.
     * @param type The {@code UnitType} to look for.
     * @return A list of {@code WorkerWish}es.
     */
    public List<WorkerWish> getWorkerWishesAt(Location loc, UnitType type) {
        List<Wish> demand = transportDemand.get(Location.upLoc(loc));
        return (demand == null) ? Collections.<WorkerWish>emptyList()
            : transform(demand,
                        w -> w instanceof WorkerWish
                            && ((WorkerWish)w).getUnitType() == type,
                        w -> (WorkerWish)w);
    }

    /**
     * Gets a list of the wishes at a given location for a goods type.
     *
     * @param loc The {@code Location} to look for wishes at.
     * @param type The {@code GoodsType} to look for.
     * @return A list of {@code GoodsWish}es.
     */
    public List<GoodsWish> getGoodsWishesAt(Location loc, GoodsType type) {
        List<Wish> demand = transportDemand.get(Location.upLoc(loc));
        return (demand == null) ? Collections.<GoodsWish>emptyList()
            : transform(demand,
                        w -> w instanceof GoodsWish
                            && ((GoodsWish)w).getGoodsType() == type,
                        w -> (GoodsWish)w);
    }

    /**
     * Gets the best worker wish for a carrier unit.
     *
     * @param aiUnit The carrier {@code AIUnit}.
     * @param unitType The {@code UnitType} to find a wish for.
     * @return The best worker wish for the unit.
     */
    private WorkerWish getBestWorkerWish(AIUnit aiUnit, UnitType unitType) {
        List<WorkerWish> wishes = workerWishes.get(unitType);
        if (wishes == null) return null;

        final Unit carrier = aiUnit.getUnit();
        WorkerWish carried = null;
        WorkerWish other = null;
        double bestCarriedValue = -1.0, bestOtherValue = -1.0;
        for (WorkerWish w : wishes) {
            Location dest = w.getDestination();
            if (dest == null) continue; // Defend against crash
            int turns = carrier.getTurnsToReach(dest);
            if (turns < Unit.MANY_TURNS) {
                if (bestCarriedValue < (double)w.getValue() / turns) {
                    bestCarriedValue = (double)w.getValue() / turns;
                    carried = w;
                }
            } else {
                if (bestOtherValue < w.getValue()) {
                    bestOtherValue = w.getValue();
                    other = w;
                }
            }
        }
        return (carried != null) ? carried : (other != null) ? other : null;
    }

    /**
     * Gets the best goods wish for a carrier unit.
     *
     * @param aiUnit The carrier {@code AIUnit}.
     * @param goodsType The {@code GoodsType} to wish for.
     * @return The best {@code GoodsWish} for the unit.
     */
    public GoodsWish getBestGoodsWish(AIUnit aiUnit, GoodsType goodsType) {
        final Unit carrier = aiUnit.getUnit();
        final ToDoubleFunction<GoodsWish> wishValue
            = cacheDouble(gw -> {
                    int turns = carrier.getTurnsToReach(carrier.getLocation(),
                                                        gw.getDestination());
                    return (turns >= Unit.MANY_TURNS) ? -1.0
                        : (double)gw.getValue() / turns;
                });
        final Comparator<GoodsWish> comp
            = Comparator.comparingDouble(wishValue);

        List<GoodsWish> wishes = goodsWishes.get(goodsType);
        return (wishes == null) ? null
            : maximize(wishes, gw -> wishValue.applyAsDouble(gw) > 0.0, comp);
    }

    /**
     * Rebuilds the goods and worker wishes maps.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void buildWishMaps(LogBuilder lb) {
        for (UnitType unitType : getSpecification().getUnitTypeList()) {
            List<WorkerWish> wl = workerWishes.get(unitType);
            if (wl == null) {
                workerWishes.put(unitType, new ArrayList<WorkerWish>());
            } else {
                wl.clear();
            }
        }
        for (GoodsType goodsType : getSpecification().getStorableGoodsTypeList()) {
            List<GoodsWish> gl = goodsWishes.get(goodsType);
            if (gl == null) {
                goodsWishes.put(goodsType, new ArrayList<GoodsWish>());
            } else {
                gl.clear();
            }
        }

        for (Wish w : getWishes()) {
            if (w instanceof WorkerWish) {
                WorkerWish ww = (WorkerWish)w;
                if (ww.getTransportable() == null) {
                    appendToMapList(workerWishes, ww.getUnitType(), ww);
                }
            } else if (w instanceof GoodsWish) {
                GoodsWish gw = (GoodsWish)w;
                if (gw.getDestination() instanceof Colony) {
                    appendToMapList(goodsWishes, gw.getGoodsType(), gw);
                }
            }
        }

        if (!workerWishes.isEmpty()) {
            lb.add("\n  Wishes (workers):");
            forEachMapEntry(workerWishes, e -> {
                    UnitType ut = e.getKey();
                    List<WorkerWish> wl = e.getValue();
                    if (!wl.isEmpty()) {
                        lb.add("\n    ", ut.getSuffix(), ":");
                        for (WorkerWish ww : wl) {
                            lb.add(" ", ww.getDestination(),
                                "(", ww.getValue(), ")");
                        }
                    }
                });
        }
        if (!goodsWishes.isEmpty()) {
            lb.add("\n  Wishes (goods):");
            forEachMapEntry(goodsWishes, e -> {
                    GoodsType gt = e.getKey();
                    List<GoodsWish> gl = e.getValue();
                    if (!gl.isEmpty()) {
                        lb.add("\n    ", gt.getSuffix(), ":");
                        for (GoodsWish gw : gl) {
                            lb.add(" ", gw.getDestination(),
                                "(", gw.getValue(), ")");
                        }
                    }
                });
        }
    }

    /**
     * Consume a WorkerWish, yielding a WishRealizationMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param ww The {@code WorkerWish} to consume.
     */
    private void consumeWorkerWish(AIUnit aiUnit, WorkerWish ww) {
        final Unit unit = aiUnit.getUnit();
        List<WorkerWish> wwL = workerWishes.get(unit.getType());
        wwL.remove(ww);
        List<Wish> wl = transportDemand.get(ww.getDestination());
        if (wl != null) wl.remove(ww);
        ww.setTransportable(aiUnit);
    }

    /**
     * Consume a GoodsWish.
     *
     * @param aig The {@code AIGoods} to use.
     * @param gw The {@code GoodsWish} to consume.
     */
    private void consumeGoodsWish(AIGoods aig, GoodsWish gw) {
        final Goods goods = aig.getGoods();
        List<GoodsWish> gwL = goodsWishes.get(goods.getType());
        gwL.remove(gw);
        List<Wish> wl = transportDemand.get(gw.getDestination());
        if (wl != null) wl.remove(gw);
        gw.setTransportable(aig);
    }


    // Useful public routines

    /**
     * Gets the number of units that should build a colony.
     *
     * This is the desired total number, not the actual number which would
     * take into account the number of existing BuildColonyMissions.
     *
     * @return The desired number of colony builders for this player.
     */
    int buildersNeeded() {
        Player player = getPlayer();
        if (!player.canBuildColonies()) return 0;

        int nColonies = 0, nPorts = 0, nColonySize1 = 0, nOpen = 0;
        for (Settlement settlement : player.getSettlementList()) {
            nColonies++;
            if (settlement.isConnectedPort()) nPorts++;
            final int colonySize = settlement.getUnitList().size();
            if (colonySize == 1) {
                nColonySize1++;
            }
            if (colonySize < STRONGHOLD_SIZE) nOpen++;
        }
        
        if (nPorts == 0) {
            return 2;
        }
        if (hasEnoughColonies()) return 0;
        // A stronghold has walls, and those take some people.
        if (nOpen > 1 && getAIWeight("stronghold", 0.0) > 0.0) {
            return 0;
        }
        if (nPorts == 1) {
            return 1;
        }
        if (nColonies < 3) {
            return 1;
        }
        // Expansionists go on with more tiny colonies than others, and
        // may send a second party if there are people for it.
        final AIProfile profile = getAIProfile();
        int tiny = 2;
        boolean more = false;
        if (profile != null) {
            tiny += Integer.signum(profile.getExpansion() - AIProfile.NEUTRAL);
            if (strategy == AIStrategy.EXPAND) tiny++;
            if (strategy == AIStrategy.DEVELOP) tiny--;
            tiny = (int)Math.round(tiny * getAIWeight("expansion", 1.0));
            more = strategy == AIStrategy.EXPAND
                && profile.getExpansion() > AIProfile.NEUTRAL
                && hasSpareColonist();
        }
        if (nColonySize1 < Math.max(1, tiny)) {
            return (more) ? 2 : 1;
        }
        
        return 0;
    }


    /** @return The gold that is saved this turn to hire natives with. */
    public int getSavings() {
        return this.savings;
    }

    /** Is there enough left of our savings after paying a price? */
    private boolean canSpend(int price) {
        return this.savings <= 0
            || getPlayer().getGold() - price >= this.savings;
    }

    /**
     * Asks the server to recruit a unit in Europe on behalf of the AIPlayer.
     *
     * FIXME: Move this to a specialized Handler class (AIEurope?)
     * FIXME: Give protected access?
     *
     * @param slot The migration slot to recruit from.
     * @return The new AIUnit created by this action or null on failure.
     */
    private AIUnit recruitAIUnitInEurope(int slot) {
        AIUnit aiUnit = null;
        Europe europe = getPlayer().getEurope();
        if (europe == null) return null;
        if (!canSpend(europe.getCurrentRecruitPrice())) return null;
        int n = europe.getUnitCount();
        final String selectAbility = Ability.SELECT_RECRUIT;
        if (!Europe.MigrationType.validMigrantSlot(slot)) {
            slot = (getPlayer().hasAbility(selectAbility))
                ? Europe.MigrationType.getDefaultSlot()
                : Europe.MigrationType.getUnspecificSlot();
        }
        if (AIMessage.askEmigrate(this, slot)
            && europe.getUnitCount() == n+1) {
            aiUnit = getAIUnit(europe.getUnitList().get(n));
            if (aiUnit != null) addAIUnit(aiUnit);
        }
        return aiUnit;
    }

    /**
     * Helper function for server communication - Ask the server
     * to train a unit in Europe on behalf of the AIGetPlayer().
     *
     * FIXME: Move this to a specialized Handler class (AIEurope?)
     * FIXME: Give protected access?
     *
     * @param unitType The {@code UnitType} to train.
     * @return the new AIUnit created by this action. May be null.
     */
    /**
     * Room on the ships in Europe or on their way there, less the units
     * already waiting on the docks.
     *
     * @return The room left, negative if too many are waiting.
     */
    private int getRoomInEurope() {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        if (europe == null) return 0;
        // Idle ships fetch whoever is waiting.
        final int room = player.getUnits()
            .filter(u -> u.isNaval() && u.canCarryUnits() && !u.isDamaged()
                && (u.isInEurope() || u.getDestination() instanceof Europe
                    || isIdleCarrier(u)))
            .mapToInt(u -> u.getCargoCapacity() - u.getUnitSpaceTaken()).sum();
        return room - count(europe.getUnits(), u -> !u.isNaval());
    }

    /**
     * Is an expert worth more than a few ordinary colonists, to a
     * player with a personality?  Not one that makes liberty.
     *
     * @param type The {@code UnitType} to consider.
     * @return True if recruiting is better than training this type.
     */
    private boolean isTooExpensive(UnitType type) {
        final Europe europe = getPlayer().getEurope();
        final GoodsType makes = type.getExpertProduction();
        // Liberty lets colonies grow, so its experts are worth the price.
        return getAIProfile() != null && europe != null && type.getSkill() > 0
            && (makes == null || !makes.isLibertyType())
            && europe.getUnitPrice(type) > EXPERT_VALUE
                * europe.getCurrentRecruitPrice();
    }

    /**
     * Is a ship free to sail anywhere: no cargo, and nothing to carry?
     *
     * @param ship The ship {@code Unit}.
     * @return True if it is idle.
     */
    private boolean isIdleCarrier(Unit ship) {
        final AIUnit aiu = getAIUnit(ship);
        return aiu != null && !ship.hasCargo() && !isCalledUp(ship)
            && aiu.getMission() instanceof TransportMission
            && ((TransportMission)aiu.getMission()).isEmpty();
    }

    private AIUnit trainAIUnitInEurope(UnitType unitType) {
        if (unitType == null) {
            throw new RuntimeException("Invalid UnitType: " + this);
        }

        AIUnit aiUnit = null;
        Europe europe = getPlayer().getEurope();
        if (europe == null || !canSpend(europe.getUnitPrice(unitType))) return null;
        int n = europe.getUnitCount();

        if (AIMessage.askTrainUnitInEurope(this, unitType)
            && europe.getUnitCount() == n+1) {
            aiUnit = getAIUnit(europe.getUnitList().get(n));
            if (aiUnit != null) addAIUnit(aiUnit);
        }
        return aiUnit;
    }

    /**
     * Gets the wishes for all this player's colonies, sorted by the
     * {@link Wish#getValue value}.
     *
     * @return A list of wishes.
     */
    public List<Wish> getWishes() {
        return sort(flatten(getAIColonies(), aic -> aic.getWishes().stream()),
                    ValuedAIObject.descendingValueComparator);
    }


    // Diplomacy support

    /**
     * Determines the stances towards each player.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void determineStances(LogBuilder lb) {
        final Player player = getPlayer();
        lb.mark();

        for (Player p : getGame().getLivePlayerList(player)) {
            Stance newStance = determineStance(p);
            if (newStance != player.getStance(p)) {
                if (newStance == Stance.WAR && peaceHolds(p)) {
                    ; // Peace treaty holds for now
                } else {
                    if (newStance == Stance.WAR && p.isEuropean()) {
                        logger.info("AI " + player.getNation().getSuffix()
                            + ", turn " + getGame().getTurn().getNumber()
                            + ": wants war with " + p.getNation().getSuffix());
                    }
                    getAIMain().getFreeColServer().getInGameController()
                        .changeStance(player, newStance, p, true);
                    lb.add(" ", p.getDebugName(), "->", newStance, ", ");
                }
            }
        }
        if (lb.grew("\n  Stance changes:")) lb.shrink(", ");
    }

    /**
     * See if a recent peace treaty still has force.
     *
     * @param p The {@code Player} to check for a peace treaty with.
     * @return True if peace gets another chance.
     */
    private boolean peaceHolds(Player p) {
        final Player player = getPlayer();
        final Turn turn = getGame().getTurn();
        final double peaceProb = getSpecification()
            .getPercentageMultiplier(GameOptions.PEACE_PROBABILITY);

        int peaceTurn = -1;
        for (HistoryEvent h : player.getHistory()) {
            if (p.getId().equals(h.getPlayerId())
                && h.getTurn().getNumber() > peaceTurn) {
                switch (h.getEventType()) {
                case MAKE_PEACE: case FORM_ALLIANCE:
                    peaceTurn = h.getTurn().getNumber();
                    break;
                case DECLARE_WAR:
                    peaceTurn = -1;
                    break;
                default:
                    break;
                }
            }
        }
        if (peaceTurn < 0) return false;

        int n = turn.getNumber() - peaceTurn;
        float prob = (float)Math.pow(peaceProb, n);
        // Apply Franklin's modifier
        prob = p.apply(prob, turn, Modifier.PEACE_TREATY);
        return prob > 0.0f
            && (randomInt(logger, "Peace holds?",  getAIRandom(), 100)
                < (int)(100.0f * prob));
    }


    /**
     * Get a nation summary for another player.
     *
     * @param other The other {@code Player} to get the summary for.
     * @return The current {@code NationSummary} for a player.
     */
    protected NationSummary getNationSummary(Player other) {
        final Player player = getPlayer();
        NationSummary ns = player.getNationSummary(other);
        if (ns != null) return ns;
        AIMessage.askNationSummary(this, other);
        return player.getNationSummary(other);
    }

    /**
     * Get the land force strength ratio of this player with respect
     * to another.
     *
     * @param other The other {@code Player}.
     * @return The strength ratio (strength/sum(strengths)).
     */
    protected double getStrengthRatio(Player other) {
        return getPlayer().getStrengthRatio(other, false);
    }

    /**
     * Is this player lagging in naval strength?  Calculate the ratio
     * of its naval strength to the average strength of other European
     * colonial powers.
     *
     * @return The naval strength ratio, or negative if there are no other
     *     European colonial nations.
     */
    protected double getNavalStrengthRatio() {
        final Player player = getPlayer();
        double navalAverage = 0.0;
        double navalStrength = 0.0;
        int nPlayers = 0;
        for (Player p : transform(getGame().getLiveEuropeanPlayers(player),
                                  x -> !x.isREF())) {
            NationSummary ns = getNationSummary(p);
            if (ns == null) continue;
            if (p == player) {
                navalStrength = ns.getNavalStrength();
            } else {
                int st = ns.getNavalStrength();
                if (st >= 0) navalAverage += st;
                nPlayers++;
            }
        }
        if (nPlayers <= 0 || navalStrength < 0) return -1.0;
        navalAverage /= nPlayers;
        return (navalAverage == 0.0) ? -1.0 : navalStrength / navalAverage;
    }

    /**
     * Does this player want an alliance for its own sake?  The
     * cooperative look for one or two friends among their neighbours,
     * but not with one that has attacked them.
     *
     * @param other The other {@code Player}.
     * @return True if it would make a friend.
     */
    private boolean seeksFriend(Player other) {
        final AIProfile profile = getAIProfile();
        final Player player = getPlayer();
        return profile != null
            && count(getGame().getLiveEuropeanPlayerList(player), p ->
                player.getStance(p) == Stance.ALLIANCE
                    && Player.boundStance(player, p) == null)
                < profile.getCooperation() - AIProfile.NEUTRAL
            && turnsSince(other, HistoryEvent.HistoryEventType.DECLARE_WAR)
                >= TRUCE_TURNS;
    }

    /**
     * Weigh an alliance with another player.  Never with a player that
     * once broke an alliance with us, nor with one we are not on good
     * terms with; gladly with a friend that fights the same enemy.
     *
     * @param other The other {@code Player}.
     * @param score The score of the alliance by strength alone.
     * @return The score of the alliance.
     */
    private int evaluateAlliance(Player other, int score) {
        final Player player = getPlayer();
        if (player.hasBeenBetrayedBy(other)) return TradeItem.INVALID_TRADE_ITEM;
        final Tension.Level level = player.getTension(other).getLevel();
        if (level.compareTo(Tension.Level.CONTENT) > 0
            || (isWarlike() && isRival(other))) {
            return TradeItem.INVALID_TRADE_ITEM;
        }
        if (seeksFriend(other)) return Math.max(score, ALLIANCE_VALUE);
        if (player.getCommonEnemy(other) != null) {
            return (score == TradeItem.INVALID_TRADE_ITEM) ? ALLIANCE_VALUE
                : Math.max(score, ALLIANCE_VALUE);
        }
        return score;
    }

    /**
     * Let the cooperation of this player weigh in on peaceful relations
     * with another.  Never makes the unacceptable acceptable.
     *
     * @param item The {@code TradeItem} that sets a stance.
     * @param score The score of the item by strength alone.
     * @return The score of the item.
     */
    private int weighPeace(TradeItem item, int score) {
        final AIProfile profile = getAIProfile();
        return (profile == null || score == TradeItem.INVALID_TRADE_ITEM
            || item.getStance() == Stance.WAR) ? score
            : score + COOPERATION_VALUE
                * (profile.getCooperation() - AIProfile.NEUTRAL);
    }

    // Borders and natives (alpha 8)

    /** Value of a border agreement worth proposing. */
    private static final int BORDER_WANTED = 50;

    /** How near another has to be for a border agreement, in tiles. */
    private static final int BORDER_RANGE = 8;

    /** What each step of character matters for a treaty with natives. */
    private static final int NATIVE_VALUE = 50;

    /** One in how many times that it could, it asks natives to be allies. */
    private static final int ALLY_CHANCE = 24;

    /** The same for a border agreement. */
    private static final int BORDER_CHANCE = 25;

    /** The most a computer player pays natives for a peace, in gold. */
    private static final int NATIVE_PAYMENT = 1000;

    /** One in how many times we end a war of natives, or make use of one. */
    private static final int MEDIATE_CHANCE = 4, NUISANCE_CHANCE = 3;

    /** The most we give natives to end their war. */
    private static final int MEDIATE_PAYMENT = 300;

    /**
     * How likely does this player break a border agreement for a good
     * piece of land?
     *
     * @return The chance, in %, from 5 to 25.
     */
    private int getBreakPercent() {
        final AIProfile profile = getAIProfile();
        return (profile == null) ? 15
            : Math.max(5, Math.min(25, 15
                    + 5 * (profile.getAggression() - AIProfile.NEUTRAL)
                    - 5 * (profile.getCooperation() - AIProfile.NEUTRAL)));
    }

    /**
     * Do we leave a tile alone because of our border agreements?  Most
     * of the time; which regions are too tempting does not change from
     * turn to turn.
     *
     * @param tile The {@code Tile} to settle on or to take.
     * @param settle True to settle there, false to just take the tile.
     * @return True if we keep our word.
     */
    public boolean keepsOff(Tile tile, boolean settle) {
        final Player player = getPlayer(), owner = tile.getOwner();
        final List<Player> partners = (settle) ? player.getBorderTrouble(tile)
            : (owner != null && player.hasBorderAgreement(owner))
            ? Collections.singletonList(owner) : Collections.<Player>emptyList();
        if (NativeQuestion.isRefused(player, NativeQuestion.Kind.LAND, tile)
            && !takesAnyway(tile)) return true;
        final int percent = getBreakPercent();
        return any(partners, p -> new Random(31L * (31L * player.getId().hashCode()
                        + p.getId().hashCode())
                    + 1000L * (tile.getX() / 6) + tile.getY() / 12)
            .nextInt(100) >= percent);
    }

    /**
     * Do we take land that natives do not want to sell?
     *
     * @param tile The {@code Tile}.
     * @return True if so, always the same for a tile.
     */
    public boolean takesAnyway(Tile tile) {
        return new Random(31L * getPlayer().getId().hashCode()
                          + 1000L * tile.getX() + tile.getY())
            .nextInt(100) < ((isLikesAttackingNatives()) ? 70 : 30);
    }

    /**
     * What is a border agreement worth to us?
     *
     * @param other The other {@code Player}.
     * @return The value, or INVALID_TRADE_ITEM if out of the question.
     */
    int evaluateBorder(Player other) {
        final AIProfile profile = getAIProfile();
        if ((other.isEuropean() && isWarlike() && isRival(other))
            || (other.isIndian() && isLikesAttackingNatives())) {
            return TradeItem.INVALID_TRADE_ITEM;
        }
        return (profile == null) ? BORDER_WANTED : BORDER_WANTED
            + 25 * (profile.getCooperation() - AIProfile.NEUTRAL)
            - 25 * (profile.getExpansion() - AIProfile.NEUTRAL)
            - 25 * (profile.getAggression() - AIProfile.NEUTRAL);
    }

    /**
     * What is a treaty about peace or an alliance with natives worth?
     *
     * @param natives The native {@code Player}.
     * @param stance The {@code Stance} to agree on.
     * @return The value, about in gold.
     */
    int evaluateNativeStance(Player natives, Stance stance) {
        final Player player = getPlayer();
        final AIProfile profile = getAIProfile();
        final int character = (profile == null) ? 0
            : NATIVE_VALUE * (profile.getCooperation() - profile.getAggression());
        int value = character;
        if (stance == Stance.ALLIANCE) {
            if (isLikesAttackingNatives()) return TradeItem.INVALID_TRADE_ITEM;
            value += (player.getCommonEnemy(natives) != null) ? 3 * NATIVE_VALUE
                : 0;
        } else if (stance == Stance.PEACE) {
            // Most want to be rid of it; the other wars come first
            value += 2 * NATIVE_VALUE;
            if (any(getGame().getLiveEuropeanPlayerList(player),
                    p -> player.atWarWith(p) && !Player.isStandingWar(player, p))) {
                value += 3 * NATIVE_VALUE;
            }
            if (strategy == AIStrategy.DEFEND
                || strategy == AIStrategy.INDEPENDENCE) value += 3 * NATIVE_VALUE;
            if (isLikesAttackingNatives()) value -= 2 * NATIVE_VALUE;
        } else {
            return TradeItem.INVALID_TRADE_ITEM;
        }
        return value;
    }

    /**
     * Do we agree with what natives propose?  Without haggling: they
     * send a messenger, not a merchant.
     *
     * @param agreement The {@code DiplomaticTrade} they propose.
     * @return The status of the answer.
     */
    private TradeStatus judgeNatives(DiplomaticTrade agreement) {
        final Player player = getPlayer(), natives = agreement.getOtherPlayer(player);
        if (DiplomaticTrade.checkRemote(natives, player) != null
            || agreement.checkRemoteItems() != null
            || agreement.isEmpty()) return TradeStatus.REJECT_TRADE;
        // Nobody is quite so predictable
        int value = randomInt(logger, "Native treaty", getAIRandom(),
                              2 * NATIVE_VALUE) - NATIVE_VALUE, gold = 0;
        for (TradeItem ti : agreement.getItems()) {
            if (!ti.isValid()) return TradeStatus.REJECT_TRADE;
            final boolean ours = ti.getSource() == player;
            final int score;
            if (ti instanceof BorderTradeItem) {
                score = evaluateBorder(natives);
            } else if (ti.getStance() != null) {
                score = evaluateNativeStance(natives, ti.getStance());
            } else if (ti.getGoods() != null) {
                if (ours && isEssential(ti.getGoods().getType())
                    && ((Colony)ti.getGoods().getLocation()).getGoodsCount(
                        ti.getGoods().getType()) < 2 * ti.getGoods().getAmount()) {
                    return TradeStatus.REJECT_TRADE;
                }
                final int worth = player.getMarket().getSalePrice(
                    ti.getGoods().getType(), ti.getGoods().getAmount());
                score = (ours) ? -worth : worth;
            } else if (ti.getGold() > 0) {
                if (ours) gold += ti.getGold();
                score = (ours) ? -ti.getGold() : ti.getGold();
            } else {
                score = ti.evaluateFor(player);
            }
            if (score == TradeItem.INVALID_TRADE_ITEM) return TradeStatus.REJECT_TRADE;
            value += score;
        }
        final boolean ret = value >= 0
            && (gold == 0 || 2 * gold <= player.getGold());
        logger.info(player.getName() + ((ret) ? " agrees " : " refuses ")
            + agreement + " of " + natives.getName() + ", value " + value);
        return (ret) ? TradeStatus.ACCEPT_TRADE : TradeStatus.REJECT_TRADE;
    }

    /**
     * Make a proposal to natives, if there is a reason for one.
     *
     * @param natives The native {@code Player}.
     * @return A {@code DiplomaticTrade} to propose, or null.
     */
    DiplomaticTrade makeNativeProposal(Player natives) {
        final Player player = getPlayer();
        final Game game = getGame();
        final Stance stance = player.getStance(natives);
        final Tension.Level level = natives.getTension(player).getLevel();
        final DiplomaticTrade ret = new DiplomaticTrade(game,
            TradeContext.REMOTE, player, natives, null, 0);
        if (stance == Stance.WAR || stance == Stance.CEASE_FIRE) {
            final int value = evaluateNativeStance(natives, Stance.PEACE);
            if (value <= 0) return null;
            ret.add(new StanceTradeItem(game, player, natives, Stance.PEACE));
            // Who really wants it pays for what was done
            final DiplomaticTrade paid = new DiplomaticTrade(game,
                TradeContext.REMOTE, player, natives, ret.getItems(), 0);
            return (NativeDiplomacy.pay(paid, player,
                    Math.min(NATIVE_PAYMENT, Math.min(2 * value,
                            100 + player.getGold() / 4)),
                    EuropeanAIPlayer::isEssential)
                && paid.checkRemoteItems() == null) ? paid : ret;
        }
        final DiplomaticTrade war = makeWarProposal(natives);
        if (war != null) return war;
        final DiplomaticTrade calm = makeMediation(natives);
        if (calm != null) return calm;
        if (stance == Stance.PEACE && level.compareTo(Tension.Level.CONTENT) <= 0
            && !StanceTradeItem.isTaken(player, natives)
            && evaluateNativeStance(natives, Stance.ALLIANCE) > 0
            // An alliance is for good, so do not ask all the time
            && randomInt(logger, "Ally?", getAIRandom(), ALLY_CHANCE) == 0) {
            ret.add(new StanceTradeItem(game, player, natives, Stance.ALLIANCE));
            return ret;
        }
        if (BorderTradeItem.isPossible(player, natives)
            && hasReachableSettlement(natives, BORDER_RANGE)
            && evaluateBorder(natives) >= BORDER_WANTED
            // With a border everywhere there is little left to raid
            && randomInt(logger, "Border?", getAIRandom(), BORDER_CHANCE) == 0) {
            ret.add(new BorderTradeItem(game, player, natives));
            return ret;
        }
        return null;
    }

    /**
     * Ask natives to fight somebody we are at war with, and that lives
     * near to them.  That can also be a native nation that is a nuisance
     * to us (alpha 10).
     *
     * @param natives The native {@code Player}.
     * @return A {@code DiplomaticTrade} to propose, or null.
     */
    public DiplomaticTrade makeWarProposal(Player natives) {
        final Player player = getPlayer();
        final Game game = getGame();
        for (Player victim : game.getLivePlayerList(player, natives)) {
            if (!(player.atWarWith(victim) || (isNuisance(victim)
                        && randomInt(logger, "Nuisance?", getAIRandom(),
                                     NUISANCE_CHANCE) == 0))
                || Player.isStandingWar(player, victim)
                || !InciteTradeItem.canDeclare(natives, player, victim)
                || none(NativeStrategy.getTowns(victim), c -> any(natives
                        .getIndianSettlementList(), is -> is.getTile()
                        .getDistanceTo(c.getTile()) <= BORDER_RANGE))) continue;
            final int cost = InciteTradeItem.inciteCost(natives, player, victim);
            if (cost < 0 || cost > NATIVE_PAYMENT) continue;
            final DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.REMOTE, player, natives, null, 0);
            dt.add(new InciteTradeItem(game, natives, player, victim));
            if ((cost == 0 || (player.getGold() / 2 >= cost
                        && NativeDiplomacy.pay(dt, player, cost,
                            EuropeanAIPlayer::isEssential)))
                && dt.checkRemoteItems() == null) return dt;
        }
        return null;
    }

    /** Do these natives near to us hold a lot against us? */
    private boolean isNuisance(Player natives) {
        return natives.isIndian() && natives.hasContacted(getPlayer())
            && natives.getTension(getPlayer()).getLevel()
                .compareTo(Tension.Level.ANGRY) >= 0
            && hasReachableSettlement(natives, BORDER_RANGE);
    }

    /**
     * Ask natives near to us to end a war with others: it is bad for
     * trade.  Now and then, and with a small gift.
     *
     * @param natives The native {@code Player}.
     * @return A {@code DiplomaticTrade} to propose, or null.
     */
    public DiplomaticTrade makeMediation(Player natives) {
        final Player player = getPlayer();
        final Game game = getGame();
        for (Player enemy : game.getLiveNativePlayerList(natives)) {
            if (!natives.atWarWith(enemy)
                || !MediateTradeItem.isPossible(natives, player, enemy)
                || isNuisance(natives) || isNuisance(enemy)
                || !hasReachableSettlement(natives, BORDER_RANGE)
                || randomInt(logger, "Mediate?", getAIRandom(),
                             MEDIATE_CHANCE) != 0) continue;
            final DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.REMOTE, player, natives, null, 0);
            dt.add(new MediateTradeItem(game, natives, player, enemy));
            final DiplomaticTrade paid = new DiplomaticTrade(game,
                TradeContext.REMOTE, player, natives, dt.getItems(), 0);
            return (NativeDiplomacy.pay(paid, player,
                    Math.min(MEDIATE_PAYMENT, 50 + player.getGold() / 10),
                    EuropeanAIPlayer::isEssential)
                && paid.checkRemoteItems() == null) ? paid : dt;
        }
        return null;
    }

    /**
     * Send a messenger to natives now and then, with a proposal.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void proposeToNatives(LogBuilder lb) {
        final Player player = getPlayer();
        final int turn = getGame().getTurn().getNumber();
        for (Player natives : getGame().getLiveNativePlayerList(player)) {
            if (DiplomaticTrade.checkRemote(player, natives) != null
                || !natives.isAI()) continue;
            final Integer last = lastProposal.get(natives);
            if ((last != null && turn - last < PROPOSAL_INTERVAL)
                || randomInt(logger, "Write to natives?", getAIRandom(), 4) != 0) continue;
            final DiplomaticTrade dt = makeNativeProposal(natives);
            if (dt == null || !getAIMain().getFreeColServer().getInGameController()
                .offerPeace((ServerPlayer)player, (ServerPlayer)natives, dt)) continue;
            proposed(natives, dt, turn);
            lb.add("\n  Diplomacy: offers ", dt, " to ", natives);
        }
    }

    /** Value of peaceful relations per step of cooperation. */
    private static final int COOPERATION_VALUE = 25;

    /** Value of an alliance with a friend that shares an enemy. */
    private static final int ALLIANCE_VALUE = 200;

    /** Turns between diplomatic proposals to the same player. */
    private static final int PROPOSAL_INTERVAL = 10;

    /** Turn of the last diplomatic proposal to each player. */
    private final java.util.Map<Player, Integer> lastProposal = new HashMap<>();

    /** Turns between offers to exchange maps with the same player. */
    private static final int MAP_EXCHANGE_INTERVAL = 30;

    /** How far a colonist goes for work, in turns. */
    private static final int RESETTLE_TURNS = 15;

    /** How many without work may wait for each ship, to work overseas? */
    private static final int PASSENGERS_PER_SHIP = 2;

    /**
     * How long people need to walk to our colonies, by the tile they are
     * on.  After a lost war hundreds of them look for work, often dozens
     * on one tile.  Only valid while no unit moves, so it is cleared
     * before missions are given.
     */
    private final java.util.Map<String, Integer> walks = new HashMap<>();

    /** Pirates without work arm themselves up to this number a colony. */
    private static final int RAIDERS_PER_COLONY = 3;

    /** Turn of the last visit of a smuggler to a colony. */
    private final java.util.Map<Colony, Integer> lastVisit = new HashMap<>();

    /**
     * How long ago did one of our smugglers visit a colony?
     *
     * @param colony The {@code Colony} of another player.
     * @return The number of turns, or a very large number if never.
     */
    public int getTurnsSinceVisit(Colony colony) {
        final Integer turn = lastVisit.get(colony);
        return (turn == null) ? INFINITY
            : getGame().getTurn().getNumber() - turn;
    }

    /**
     * Remember that one of our smugglers visits a colony now.
     *
     * @param colony The {@code Colony} of another player.
     */
    public void setVisited(Colony colony) {
        lastVisit.put(colony, getGame().getTurn().getNumber());
    }

    /** Turn of the last offer to exchange maps with each player. */
    private final java.util.Map<Player, Integer> lastMapExchange = new HashMap<>();

    /** Least value of a trade agreement worth proposing. */
    private static final int TRADE_AGREEMENT_WANTED = 60;

    /**
     * Make diplomatic proposals: an alliance to a friend that fights
     * the same enemy, or else gold (or a favour, from an ally) for a
     * war declaration on an enemy of ours.  A proposal needs an envoy:
     * one of our scouts next to a colony of the other player.  Peace
     * comes first.  That, and the friendship of a cooperative player,
     * can be offered by messenger.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void proposeDiplomacy(LogBuilder lb) {
        final Player player = getPlayer();
        if (player.isMetropole() || player.isREF()) return;
        proposeToNatives(lb);
        final Game game = getGame();
        final int turn = game.getTurn().getNumber();
        for (Player other : game.getLiveEuropeanPlayerList(player)) {
            if (other.isMetropole() || other.isREF()
                || Player.boundStance(player, other) != null) continue;
            final Stance stance = player.getStance(other);
            final boolean endWar = canMakePeace(other);
            if (stance != Stance.PEACE && stance != Stance.ALLIANCE
                && !endWar) continue;
            final Integer last = lastProposal.get(other);
            if (last != null && turn - last < PROPOSAL_INTERVAL) continue;
            if (!endWar && (player.hasBeenBetrayedBy(other)
                    || player.getTension(other).getLevel()
                        .compareTo(Tension.Level.CONTENT) > 0)) continue;
            DiplomaticTrade dt = makeProposal(other);
            if (dt == null) dt = makeCommercialProposal(other);
            if (dt == null) continue;
            // Those who look for friends do not wait for a chance meeting.
            if (endWar || (seeksFriend(other)
                    && any(dt.getItems(), i -> i.getStance() == Stance.ALLIANCE))) {
                if (getAIMain().getFreeColServer().getInGameController()
                    .offerPeace((ServerPlayer)player, (ServerPlayer)other, dt)) {
                    proposed(other, dt, turn);
                    lb.add("\n  Diplomacy: offers ", dt, " to ", other);
                }
                continue;
            }
            final boolean remote = dt.checkRemoteItems() == null;
            Unit envoy = null;
            Colony colony = null;
            for (Unit u : player.getUnitSet()) {
                if (!(u.getLocation() instanceof Tile)
                    || !u.hasAbility(Ability.NEGOTIATE)) continue;
                for (Tile t : u.getTile().getSurroundingTiles(1)) {
                    if (t.getSettlement() instanceof Colony
                        && other.owns(t.getSettlement())) {
                        colony = (Colony)t.getSettlement();
                        break;
                    }
                }
                if (colony != null) { envoy = u; break; }
            }
            if (envoy == null) {
                // Governors write to each other now and then, without
                // an envoy; to a human more rarely.
                if (!remote || (!other.isAI() && last != null
                        && turn - last < 2 * PROPOSAL_INTERVAL)
                    || randomInt(logger, "Write to governor?", getAIRandom(), 4) != 0
                    || !getAIMain().getFreeColServer().getInGameController()
                        .offerPeace((ServerPlayer)player, (ServerPlayer)other, dt)) continue;
                proposed(other, dt, turn);
                lb.add("\n  Diplomacy: writes ", dt, " to ", other);
                continue;
            }
            if (randomInt(logger, "Propose diplomacy?", getAIRandom(), 3) != 0) continue;
            proposed(other, dt, turn);
            lb.add("\n  Diplomacy: ", envoy, " proposes ", dt, " at ", colony);
            AIMessage.askDiplomacy(this, envoy, colony, dt);
        }
    }

    /**
     * Remember a proposal, for the waiting times.
     *
     * @param other The {@code Player} it went to.
     * @param dt The {@code DiplomaticTrade} proposed.
     * @param turn The turn number.
     */
    private void proposed(Player other, DiplomaticTrade dt, int turn) {
        lastProposal.put(other, turn);
        if (any(dt.getItems(), i -> i instanceof MapTradeItem)) {
            lastMapExchange.put(other, turn);
        }
    }

    /**
     * Make a commercial proposal to another player in peace: a trade
     * agreement if commerce with it is worth it, or else an exchange
     * of maps with a friend while much of the world is unknown to us.
     *
     * @param other The other {@code Player}.
     * @return A {@code DiplomaticTrade} to propose, or null.
     */
    public DiplomaticTrade makeCommercialProposal(Player other) {
        final Player player = getPlayer();
        final Game game = getGame();
        final Stance stance = player.getStance(other);
        if (stance != Stance.PEACE && stance != Stance.ALLIANCE) return null;
        if (TradeAgreementTradeItem.isPossible(player, other)
            && evaluateTradeAgreement(other) >= TRADE_AGREEMENT_WANTED) {
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new TradeAgreementTradeItem(game, player, other));
            return dt;
        }
        if (BorderTradeItem.isPossible(player, other)
            && hasReachableSettlement(other, BORDER_RANGE)
            && evaluateBorder(other) >= BORDER_WANTED) {
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new BorderTradeItem(game, player, other));
            return dt;
        }
        final AIProfile profile = getAIProfile();
        final Integer last = lastMapExchange.get(other);
        final int turn = game.getTurn().getNumber();
        if ((last == null || turn - last >= MAP_EXCHANGE_INTERVAL)
            && (stance == Stance.ALLIANCE || (player.getTension(other).getLevel()
                    .compareTo(Tension.Level.HAPPY) <= 0
                && (profile == null || profile.getCooperation() >= AIProfile.NEUTRAL)))
            && getUnexploredShare() > 0.4) {
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new MapTradeItem(game, player, other));
            dt.add(new MapTradeItem(game, other, player));
            return dt;
        }
        return null;
    }

    /**
     * How much of the map has this player never seen?
     *
     * @return The share of unexplored tiles, from 0 to 1.
     */
    private double getUnexploredShare() {
        final Map map = getGame().getMap();
        if (map == null) return 0.0;
        final Player player = getPlayer();
        final int[] n = { 0, 0 };
        map.forEachTile(t -> {
                n[0]++;
                if (!t.isExploredBy(player)) n[1]++;
            });
        return (n[0] == 0) ? 0.0 : (double)n[1] / n[0];
    }

    /**
     * Goods a colony does not sell to other colonial players: food,
     * arms and horses, and the tools it builds with.
     *
     * @param type The {@code GoodsType} to check.
     * @return True if it is kept.
     */
    private static boolean isEssential(GoodsType type) {
        return type.isFoodType() || type.getMilitary() || type.isBreedable()
            || (type.isBuildingMaterial() && type.isStorable());
    }

    /**
     * Will we part with some essential goods, because the buyer is a
     * smuggler who asks no more than half of a large stock?
     *
     * @param goods The {@code Goods} asked for.
     * @param buyer The {@code Player} that asks.
     * @return True if they are for sale after all.
     */
    private static boolean isSpare(Goods goods, Player buyer) {
        return buyer.isAlwaysAllowedToTrade() && !goods.getType().isFoodType()
            && goods.getLocation() instanceof Colony
            && ((Colony)goods.getLocation()).getGoodsCount(goods.getType())
                >= 2 * goods.getAmount();
    }

    /**
     * What is a trade agreement with another colonial player worth?
     * Judged by what this player knows: its character and strategy,
     * whether the other is near enough to trade with, and how it
     * stands with it.
     *
     * @param other The other {@code Player}.
     * @return The value, or INVALID_TRADE_ITEM if out of the question.
     */
    public int evaluateTradeAgreement(Player other) {
        final Player player = getPlayer();
        if (player.hasBeenBetrayedBy(other) || player.getTension(other)
            .getLevel().compareTo(Tension.Level.CONTENT) > 0) {
            return TradeItem.INVALID_TRADE_ITEM;
        }
        if (player.getSettlementCount() == 0) return 0;
        if (player.canTradeWithColoniesOf(other)) return 10; // Already can
        final AIProfile profile = getAIProfile();
        int value = 15 * ((profile == null) ? AIProfile.NEUTRAL
            : profile.getCommerce());
        if (strategy == AIStrategy.TRADE) value += 40;
        else if (strategy != null && strategy.isMilitary()) value -= 30;
        if (hasReachableSettlement(other, WAR_RANGE)) value += 30;
        if (isWarlike() && isRival(other)) value -= 60;
        // Not with one that fights our friends.
        if (any(getGame().getLiveEuropeanPlayerList(player), p ->
                player.getStance(p) == Stance.ALLIANCE && other.atWarWith(p))) {
            value -= 80;
        }
        return value + randomInt(logger, "Trade agreement", getAIRandom(), 21) - 10;
    }

    /**
     * Make a diplomatic proposal to another player, if there is a
     * reason for one.
     *
     * @param other The other {@code Player}.
     * @return A {@code DiplomaticTrade} to propose, or null.
     */
    public DiplomaticTrade makeProposal(Player other) {
        final Player player = getPlayer();
        final Game game = getGame();
        if (player.atWarWith(other)
            || player.getStance(other) == Stance.CEASE_FIRE) {
            if (!canMakePeace(other)) return null;
            final int value = evaluatePeace(other);
            if (value <= 0) return null;
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new StanceTradeItem(game, player, other, Stance.PEACE));
            // The weaker side pays, but does not ruin itself.
            final int gold = Math.min(value / 2, player.getGold() / 4);
            if (gold > 0 && getStrengthRatio(other) < 0.4) {
                dt.add(new GoldTradeItem(game, player, other, gold));
            }
            return dt;
        }
        if (player.getStance(other) == Stance.PEACE
            && (player.getCommonEnemy(other) != null || seeksFriend(other))) {
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new StanceTradeItem(game, player, other, Stance.ALLIANCE));
            dt.add(new StanceTradeItem(game, other, player, Stance.ALLIANCE));
            return dt;
        }
        for (Player victim : game.getLivePlayerList(player)) {
            if (!player.atWarWith(victim)
                || !InciteTradeItem.canDeclare(other, player, victim)) continue;
            final int cost = InciteTradeItem.inciteCost(other, player, victim);
            if (cost < 0 || cost > player.getGold() / 2) continue;
            DiplomaticTrade dt = new DiplomaticTrade(game,
                TradeContext.DIPLOMATIC, player, other, null, 0);
            dt.add(new InciteTradeItem(game, other, player, victim));
            if (cost > 0) dt.add(new GoldTradeItem(game, player, other, cost));
            return dt;
        }
        return null;
    }

    /**
     * Reject a trade agreement, except if a Franklin-derived stance
     * is supplied.
     *
     * @param stance A stance {@code TradeItem}.
     * @param agreement The {@code DiplomaticTrade} to reset.
     * @return The {@code TradeStatus} for the agreement.
     */
    private TradeStatus rejectAgreement(TradeItem stance,
                                        DiplomaticTrade agreement) {
        if (stance == null) return TradeStatus.REJECT_TRADE;
        
        agreement.clear();
        agreement.add(stance);
        return TradeStatus.PROPOSE_TRADE;
    }


    // Mission handling

    /**
     * Must soldiers found a colony?  So it is without a settlement, if
     * there is nobody else to do it or the first landing is long ago.
     *
     * @return True if soldiers are settlers for now.
     */
    private boolean mustStartAgain() {
        final Player player = getPlayer();
        return player.canBuildColonies() && !player.hasSettlements()
            && (getGame().getTurn().getNumber() > 20
                || !any(player.getUnits(), u -> !u.isArmed()
                    && u.getType().canBuildColony()));
    }

    /**
     * Ensures all units have a mission.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    protected void giveNormalMissions(LogBuilder lb, List<AIUnit> aiUnits) {
        final AIMain aiMain = getAIMain();
        final Player player = getPlayer();
        BuildColonyMission bcm = null;
        Mission m;

        walks.clear();
        nBuilders = buildersNeeded();
        nPioneers = pioneersNeeded();
        nScouts = scoutsNeeded();

        // After the first pass of a turn only those without work are on
        // the list, but the others still count.
        final Set<AIUnit> listed = new HashSet<>(aiUnits);
        for (AIUnit aiUnit : getAIUnits()) {
            if (listed.contains(aiUnit)) continue;
            m = aiUnit.getMission();
            if (m instanceof BuildColonyMission) {
                if (m.isValid()) nBuilders--;
            } else if (m instanceof PioneeringMission) {
                if (m.isValid()) nPioneers--;
            } else if (m instanceof ScoutingMission) {
                if (m.isValid()) nScouts--;
            }
        }

        List<AIUnit> navalUnits = new ArrayList<>(aiUnits.size()/2);
        List<AIUnit> done = new ArrayList<>(aiUnits.size());
        List<TransportMission> transportMissions = new ArrayList<>(aiUnits.size()/2);
        java.util.Map<Unit, String> reasons = new HashMap<>(aiUnits.size());

        // For all units, check if it is a candidate for a new
        // mission.  If it is not a candidate remove it from the
        // aiUnits list (reporting why not).  Adjust the
        // Build/Pioneer/Scout counts according to the existing valid
        // missions.  Accumulate potentially usable transport missions.
        lb.mark();
        for (AIUnit aiUnit : aiUnits) {
            final Unit unit = aiUnit.getUnit();
            final Colony colony = unit.getColony();
            m = aiUnit.getMission();
            final Location oldTarget = (m == null) ? null : m.getTarget();

            if (!unit.isInitialized() || unit.isDisposed()) {
                reasons.put(unit, "Invalid");

            } else if (unit.isDamaged()) { // Damaged units must wait
                if (!(m instanceof IdleAtSettlementMission)) {
                    if ((m = getIdleAtSettlementMission(aiUnit)) != null) {
                        lb.add(", ", m);
                    }
                }
                reasons.put(unit, "Damaged");
                    
            } else if (unit.getState() == UnitState.IN_COLONY
                && colony.getUnitCount() <= 1) {
                // The unit has its hand full keeping the colony alive.
                if (!(m instanceof WorkInsideColonyMission)
                    && (m = getWorkInsideColonyMission(aiUnit,
                            aiMain.getAIColony(colony))) != null) {
                    logger.warning(aiUnit + " should WorkInsideColony at "
                        + colony.getName());
                    lb.add(", ", m);
                    updateTransport(aiUnit, oldTarget, lb);
                }
                reasons.put(unit, "Vital");

            } else if (unit.isInMission()) {
                reasons.put(unit, "Mission");

            } else if (m != null && m.isValid() && !m.isOneTime()) {
                if (m instanceof BuildColonyMission) {
                    if (isWaitingInVain(aiUnit)) {
                        lb.add(", ", unit, " waits no longer");
                        aiUnit.changeMission(null);
                        updateTransport(aiUnit, oldTarget, lb);
                        continue; // Find something better to do
                    }
                    bcm = (BuildColonyMission)m;
                    nBuilders--;
                } else if (m instanceof PioneeringMission) {
                    nPioneers--;
                } else if (m instanceof ScoutingMission) {
                    nScouts--;
                } else if (m instanceof TransportMission) {
                    TransportMission tm = (TransportMission)m;
                    // A spare wagon train can trade with the natives
                    if (tm.isEmpty() && !unit.isNaval()
                        && (m = getNativeTradeMission(aiUnit)) != null) {
                        lb.add(", ", m);
                        reasons.put(unit, "Trader");
                        done.add(aiUnit);
                        continue;
                    }
                    // Outlaws trade with the colonies of others
                    if (tm.isEmpty() && unit.isNaval()
                        && (m = getSmugglingMission(aiUnit)) != null) {
                        lb.add(", ", m);
                        reasons.put(unit, "Smuggler");
                        done.add(aiUnit);
                        continue;
                    }
                    // Consider reassigning quiescent transport
                    // missions to privateer missions
                    if (tm.isEmpty() && unit.isNaval()
                        && unit.isOffensiveUnit()) {
                        navalUnits.add(aiUnit);
                        done.add(aiUnit);
                        continue;
                    }
                    // If there is capacity in this mission, consider adding
                    // more cargoes
                    if (tm.destinationCapacity() > 0) {
                        transportMissions.add(tm);
                    }
                } else if (m instanceof PrivateerMission) {
                    if (!(m.getTarget() instanceof Unit)) {
                        // Privateering but not chasing a unit, consider
                        // reassigning to transport.
                        navalUnits.add(aiUnit);
                        done.add(aiUnit);
                        continue;
                    }
                }
                reasons.put(unit, "Valid");

            } else if (unit.isNaval()) {
                navalUnits.add(aiUnit);

            } else if (unit.isAtSea()) { // Wait for it to emerge
                reasons.put(unit, "At-Sea");

            } else { // Needs mission
                continue;
            }                
            done.add(aiUnit);
        }
        aiUnits.removeAll(done);
        done.clear();

        // First try to satisfy the demand for missions with a defined
        // quota.  Builders first to keep weak players in the game,
        // scouts next as they are profitable.  Pile onto any existing
        // building mission if there are no colonies.
        if (bcm != null && !player.hasSettlements()) {
            final Location bcmTarget = bcm.getTarget();
            for (AIUnit aiUnit : sort(aiUnits, builderComparator)) {
                final Location oldTarget = ((m = aiUnit.getMission()) == null)
                    ? null : m.getTarget();
                if ((m = getBuildColonyMission(aiUnit, bcmTarget)) == null)
                    continue;
                lb.add(", ", m);
                updateTransport(aiUnit, oldTarget, lb);
                done.add(aiUnit);
                if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
                reasons.put(aiUnit.getUnit(), "0Builder");
            }
            aiUnits.removeAll(done);
            done.clear();
        }
        if (nBuilders > 0) {
            /*
             * Temporary fix for endless amount of colonists not being assigned
             * any mission. See BR#3322
             */
            final int MAX_BUILDING_MISSION_TRIES = 50;
            
            int tries = 0;
            for (AIUnit aiUnit : sort(aiUnits, builderComparator)) {
                if (aiUnit.getUnit().isArmed() && getGame().getTurn().getNumber() > 20
                    && !mustStartAgain()) {
                    // Quickfix to avoid having all soldies being given a BuildColonyMission.
                    continue;
                }
                tries++;
                if (tries > MAX_BUILDING_MISSION_TRIES) {
                    break;
                }
                final Location oldTarget = ((m = aiUnit.getMission()) == null)
                    ? null : m.getTarget();
                if ((m = getBuildColonyMission(aiUnit, null)) == null)
                    continue;
                lb.add(", ", m);
                updateTransport(aiUnit, oldTarget, lb);
                done.add(aiUnit);
                if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
                reasons.put(aiUnit.getUnit(), "Builder" + nBuilders);
                if (--nBuilders <= 0) break;
            }
            aiUnits.removeAll(done);
            done.clear();
        }
        if (nScouts > 0) {
            for (AIUnit aiUnit : sort(aiUnits, scoutComparator)) {
                final Location oldTarget = ((m = aiUnit.getMission()) == null)
                    ? null : m.getTarget();
                final Unit unit = aiUnit.getUnit();
                if ((m = getScoutingMission(aiUnit)) == null) continue;
                lb.add(", ", m);
                updateTransport(aiUnit, oldTarget, lb);
                done.add(aiUnit);
                if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
                reasons.put(unit, "Scout" + nScouts);
                if (--nScouts <= 0) break;
            }
            aiUnits.removeAll(done);
            done.clear();
        }
        if (nPioneers > 0) {
            for (AIUnit aiUnit : sort(aiUnits, pioneerComparator)) {
                final Unit unit = aiUnit.getUnit();
                final Location oldTarget = ((m = aiUnit.getMission()) == null)
                    ? null : m.getTarget();
                if ((m = getPioneeringMission(aiUnit, null)) == null) continue;
                lb.add(", ", m);
                updateTransport(aiUnit, oldTarget, lb);
                done.add(aiUnit);
                if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
                reasons.put(unit, "Pioneer" + nPioneers);
                if (--nPioneers <= 0) break;
            }
            aiUnits.removeAll(done);
            done.clear();
        }

        int nMissionaries = missionariesNeeded();
        for (AIUnit aiUnit : sort(aiUnits, Comparator.comparingInt((AIUnit aiu) ->
                    aiu.getUnit().getSkillLevel()))) {
            if (nMissionaries <= 0) break;
            final Location oldTarget = ((m = aiUnit.getMission()) == null)
                ? null : m.getTarget();
            if ((m = sendMissionary(aiUnit)) == null) continue;
            lb.add(", ", m);
            updateTransport(aiUnit, oldTarget, lb);
            done.add(aiUnit);
            if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
            reasons.put(aiUnit.getUnit(), "Missionary" + nMissionaries);
            nMissionaries--;
        }
        aiUnits.removeAll(done);
        done.clear();

        // Give the remaining land units a valid mission.
        for (AIUnit aiUnit : aiUnits) {
            final Unit unit = aiUnit.getUnit();
            final Location oldTarget = ((m = aiUnit.getMission()) == null)
                ? null : m.getTarget();
            if ((m = getSimpleMission(aiUnit)) == null) continue;
            lb.add(", ", m);
            updateTransport(aiUnit, oldTarget, lb);
            reasons.put(unit, "New-Land");
            done.add(aiUnit);
            if (requestsTransport(aiUnit)) transportSupply.add(aiUnit);
        }
        aiUnits.removeAll(done);
        done.clear();

        // Process the free naval units, possibly adding to the usable
        // transport missions.
        for (AIUnit aiUnit : navalUnits) {
            final Unit unit = aiUnit.getUnit();
            Mission old = ((m = aiUnit.getMission()) != null && m.isValid())
                ? m : null;
            if ((m = getSimpleMission(aiUnit)) == null) continue;
            lb.add(", ", m, ((m == old) ? " (preserved)" : " (new)"));
            reasons.put(unit, "New-Naval");
            done.add(aiUnit);
            if (m instanceof TransportMission) {
                TransportMission tm = (TransportMission)m;
                if (tm.destinationCapacity() > 0) {
                    transportMissions.add(tm);
                }
                // A new transport mission might have retargeted
                // its passengers into new valid missions.
                for (Unit u : aiUnit.getUnit().getUnitList()) {
                    AIUnit aiu = getAIUnit(u);
                    Mission um = aiu.getMission();
                    if (um != null && um.isValid()
                        && aiUnits.contains(aiu)) {
                        aiUnits.remove(aiu);
                        reasons.put(aiu.getUnit(), "TNew");
                    }
                }
            }
        }
        navalUnits.removeAll(done);
        done.clear();

        // Give remaining units the fallback mission.
        aiUnits.addAll(navalUnits);
        List<Colony> ports = null;
        int nPorts = player.getNumberOfPorts();
        for (AIUnit aiUnit : aiUnits) {
            final Unit unit = aiUnit.getUnit();
            m = aiUnit.getMission();
            final Location oldTarget = (m == null) ? null : m.getTarget();
            if (m != null && m.isValid() && !m.isOneTime()) {
                logger.warning("Trying fallback mission for unit " + unit
                    + " with valid mission " + m
                    + " reason " + reasons.get(unit));
                continue;
            }

            if (nPorts > 0 && unit.isInEurope() && unit.isPerson()) {
                // Choose a port to add to
                if (ports == null) ports = player.getConnectedPortList();
                Colony c = ports.remove(0);
                AIColony aic = aiMain.getAIColony(c);
                if ((m = getWorkInsideColonyMission(aiUnit, aic)) != null) {
                    lb.add(", ", m);
                    updateTransport(aiUnit, oldTarget, lb);
                    reasons.put(unit, "To-work");
                }
                ports.add(c);
            } else if (m instanceof IdleAtSettlementMission) {
                reasons.put(unit, "Idle"); // already idle
            } else {
                if ((m = getIdleAtSettlementMission(aiUnit)) != null) {
                    lb.add(", ", m);
                    updateTransport(aiUnit, oldTarget, lb);
                    reasons.put(unit, "Idle");
                }
            }
        }
        lb.grew("\n  Mission changes");

        // Now see if transport can be found
        allocateTransportables(getUrgentTransportables(),
                               transportMissions, lb);

        // Log
        if (!aiUnits.isEmpty()) {
            lb.add("\n  Free Land Units:");
            for (AIUnit aiu : aiUnits) {
                lb.add(" ", aiu.getUnit());
            }
        }
        if (!navalUnits.isEmpty()) {
            lb.add("\n  Free Naval Units:");
            for (AIUnit aiu : navalUnits) {
                lb.add(" ", aiu.getUnit());
            }
        }
        lb.add("\n  Missions(colonies=", player.getSettlementCount(),
            " builders=", nBuilders,
            " pioneers=", nPioneers,
            " scouts=", nScouts,
            " naval-carriers=", nNavalCarrier,
            ")");
        logMissions(reasons, lb);
    }

    /**
     * Is a colony builder waiting for a ship in vain?  Nobody has to cross
     * the sea just to join another colony of ours, nor to found one when
     * there are builders enough.
     *
     * @param aiUnit The {@code AIUnit} with a {@code BuildColonyMission}.
     * @return True if the unit had better find work where it is.
     */
    private boolean isWaitingInVain(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        final Tile tile = unit.getTile();
        final Location target = aiUnit.getMission().getTarget();
        if (tile == null || unit.isOnCarrier()
            || Map.isSameContiguity(tile, target)) return false;
        return (target instanceof Colony
                || (nBuilders <= 0 && aiUnit.getTransport() == null))
            && any(getPlayer().getColonies(), c ->
                Map.isSameContiguity(tile, c.getTile()));
    }

    /**
     * Choose a mission for an AIUnit.
     *
     * @param aiUnit The {@code AIUnit} to choose for.
     * @return A suitable {@code Mission}, or null if none found.
     */
    private Mission getSimpleMission(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        Mission m, ret;
        final Mission old = ((m = aiUnit.getMission()) != null && m.isValid())
            ? m : null;

        if (unit.isNaval()) {
            ret = (old instanceof PrivateerMission) ? old
                : ((m = getSmugglingMission(aiUnit)) != null) ? m
                : (!unit.isInEurope() && (m = getPrivateerMission(aiUnit, null)) != null) ? m
                : (old instanceof TransportMission) ? old
                : ((m = getTransportMission(aiUnit)) != null) ? m
                : ((m = getPrivateerMission(aiUnit, null)) != null) ? m
                : (old instanceof UnitSeekAndDestroyMission) ? old
                : ((m = getSeekAndDestroyMission(aiUnit, 8)) != null) ? m
                : (old instanceof UnitWanderHostileMission) ? old
                : getWanderHostileMission(aiUnit);

        } else if (unit.isCarrier()) {
            ret = getTransportMission(aiUnit);

        } else {
            // CashIn missions are obvious
            ret = (old instanceof CashInTreasureTrainMission) ? old
                : ((m = getCashInTreasureTrainMission(aiUnit)) != null) ? m

                // Working in colony is obvious
                : (unit.isInColony()
                    && old instanceof WorkInsideColonyMission) ? old
                : (unit.isInColony()
                    && (m = getWorkInsideColonyMission(aiUnit, null)) != null) ? m
                            
                // Try to maintain local defence
                : (old instanceof DefendSettlementMission && old.getTarget() instanceof Colony && !((Colony) old.getTarget()).isVeryWellDefended()) ? old
                : ((m = getDefendCurrentSettlementMission(aiUnit)) != null) ? m

                // REF override
                : (unit.hasAbility(Ability.REF_UNIT))
                ? ((old instanceof UnitSeekAndDestroyMission) ? old
                    : ((m = getSeekAndDestroyMission(aiUnit, 12)) != null) ? m
                    : (m = getWanderHostileMission(aiUnit)))

                // Favour wish realization for expert units
                : (unit.isColonist() && unit.getSkillLevel() > 0
                    && old instanceof WishRealizationMission) ? old
                : (unit.isColonist() && unit.getSkillLevel() > 0
                    && (m = getWishRealizationMission(aiUnit, null)) != null) ? m

                // Ordinary defence
                : ((m = getDefendSettlementMission(aiUnit, false, false)) != null) ? m

                // Try nearby offence
                : (old instanceof UnitSeekAndDestroyMission) ? old
                : ((m = getSeekAndDestroyMission(aiUnit, 8)) != null) ? m

                // Missionary missions are only available to some units
                : (old instanceof MissionaryMission) ? old
                : ((m = getMissionaryMission(aiUnit)) != null) ? m

                // Try to satisfy any remaining wishes, such as population
                : (old instanceof WishRealizationMission) ? old
                : ((m = getWishRealizationMission(aiUnit, null)) != null) ? m

                // Hands without work go where there is room
                : ((m = getResettleMission(aiUnit)) != null) ? m

                // Another try to defend, with relaxed cost decider
                : ((m = getDefendSettlementMission(aiUnit, true, false)) != null) ? m

                // Another try to attack, at longer range
                : ((m = getSeekAndDestroyMission(aiUnit, 16)) != null) ? m
                        
                // Try again, even for well defended colonies.
                : ((m = getDefendSettlementMission(aiUnit, true, true)) != null) ? m

                // Leftover offensive units should go out looking for trouble
                : (old instanceof UnitWanderHostileMission) ? old
                : ((m = getWanderHostileMission(aiUnit)) != null) ? m

                : null;
        }
        return ret;
    }

    // Mission creation convenience routines.
    // Aggregated here for uniformity.  Might have been more logical
    // to disperse them to the individual classes.

    /**
     * Gets a new BuildColonyMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param target An optional target {@code Location}.
     * @return A new mission, or null if impossible.
     */
    private Mission getBuildColonyMission(AIUnit aiUnit, Location target) {
        String reason = BuildColonyMission.invalidMissionReason(aiUnit);
        if (reason != null) return null;
        final Unit unit = aiUnit.getUnit();
        if (target == null) {
            target = BuildColonyMission.findMissionTarget(aiUnit,
                buildingRange, unit.isInEurope());
        }
        return (target == null) ? null
            : new BuildColonyMission(getAIMain(), aiUnit, target);
    }

    /**
     * Gets a new CashInTreasureTrainMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    private Mission getCashInTreasureTrainMission(AIUnit aiUnit) {
        String reason = CashInTreasureTrainMission.invalidMissionReason(aiUnit);
        if (reason != null) return null;
        final Unit unit = aiUnit.getUnit();
        Location loc = CashInTreasureTrainMission.findMissionTarget(aiUnit,
            cashInRange, unit.isInEurope());
        return (loc == null) ? null
            : new CashInTreasureTrainMission(getAIMain(), aiUnit, loc);
    }

    /**
     * Gets a new DefendSettlementMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param relaxed Use a relaxed cost decider to choose the target.
     * @param includeWellDefendedSettlements If {@code true}, then colonies that
     *      are already well defended can get a DefendSettlementMission.
     * @return A new mission, or null if impossible.
     */
    public Mission getDefendSettlementMission(AIUnit aiUnit, boolean relaxed, boolean includeWellDefendedSettlements) {
        if (DefendSettlementMission.invalidMissionReason(aiUnit) != null) return null;
        final Unit unit = aiUnit.getUnit();
        final Location loc = unit.getLocation();
        final List<Colony> colonies = getAIColonies().stream()
            .filter(aic -> includeWellDefendedSettlements
                || aic.isBadlyDefended())
            .map(AIColony::getColony).collect(Collectors.toList());
        for (Colony colony : colonies) {
            if (unit.isAtLocation(colony.getTile())) {
                return getDefendSettlementMission(aiUnit, colony);
            }
        }

        // Finding a way is slow, so start with the colonies that need us
        // most and skip those that can not be better any more.
        final double[] needs = new double[colonies.size()];
        final List<Integer> order = new ArrayList<>();
        for (int i = 0; i < needs.length; i++) {
            needs[i] = colonies.get(i).getDefenceRatio() * 10;
            order.add(i);
        }
        order.sort(Comparator.comparingDouble(i -> needs[i]));
        double worstValue = Double.MAX_VALUE;
        int worst = -1;
        for (int i : order) {
            final Tile tile = colonies.get(i).getTile();
            // Every step takes at least one move.  The relaxed cost
            // decider only tells an adjacent tile from the others.
            final int steps = (unit.isOnCarrier() || !unit.hasTile()) ? 0
                : unit.getTile().getDistanceTo(tile) - 1;
            final int least = (relaxed) ? Math.min(1, steps)
                : steps / Math.max(1, unit.getInitialMovesLeft());
            final double bound = needs[i] + 1 + least;
            if (bound > worstValue || bound == worstValue && i > worst) continue;
            final int ttr = 1 + unit.getTurnsToReach(loc, tile,
                unit.getCarrier(),
                ((relaxed) ? CostDeciders.numberOfTiles() : null));
            if (ttr >= Unit.MANY_TURNS) continue;
            final double value = needs[i] + ttr;
            if (value < worstValue || value == worstValue && i < worst) {
                worstValue = value;
                worst = i;
            }
        }
        return (worst < 0) ? null
            : getDefendSettlementMission(aiUnit, colonies.get(worst));
    }

    /**
     * Gets a new MissionaryMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    public Mission getMissionaryMission(AIUnit aiUnit) {
        if (MissionaryMission.prepare(aiUnit) != null) return null;
        Location loc = MissionaryMission.findMissionTarget(aiUnit,
            missionaryRange, true);
        if (loc == null) {
            aiUnit.equipForRole(getSpecification().getDefaultRole());
            return null;
        }
        return new MissionaryMission(getAIMain(), aiUnit, loc);
    }

    /**
     * Gets a new PioneeringMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param target An optional target {@code Location}.
     * @return A new mission, or null if impossible.
     */
    public Mission getPioneeringMission(AIUnit aiUnit, Location target) {
        if (PioneeringMission.prepare(aiUnit) != null) return null;
        if (target == null) {
            target = PioneeringMission.findMissionTarget(aiUnit,
                pioneeringRange, true);
        }
        if (target == null) {
            Unit unit = aiUnit.getUnit();
            if (unit.isInEurope() || unit.getSettlement() != null) {
                aiUnit.equipForRole(getSpecification().getDefaultRole());
            }
            return null;
        }
        return new PioneeringMission(getAIMain(), aiUnit, target);
    }

    /**
     * Gets a new PrivateerMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param target An optional target {@code Location}.
     * @return A new mission, or null if impossible.
     */
    public Mission getPrivateerMission(AIUnit aiUnit, Location target) {
        // The NavalCoordinator sends out those of a nation with a profile.
        if (getAIProfile() != null
            || PrivateerMission.invalidMissionReason(aiUnit) != null) return null;
        if (target == null) {
            target = PrivateerMission.findMissionTarget(aiUnit, privateerRange, true);
        }
        return (target == null) ? null
            : new PrivateerMission(getAIMain(), aiUnit, target);
    }

    /**
     * Gets a new ScoutingMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    public Mission getScoutingMission(AIUnit aiUnit) {
        if (ScoutingMission.prepare(aiUnit) != null) return null;
        Location loc = ScoutingMission.findMissionTarget(aiUnit,
            scoutingRange, true);
        if (loc == null) {
            Unit unit = aiUnit.getUnit();
            if (unit.isInEurope() || unit.getSettlement() != null) {
                aiUnit.equipForRole(getSpecification().getDefaultRole());
            }
            return null;
        }            
        return new ScoutingMission(getAIMain(), aiUnit, loc);
    }

    /**
     * Gets a new TransportMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    public Mission getTransportMission(AIUnit aiUnit) {
        if (TransportMission.invalidMissionReason(aiUnit) != null) return null;
        return new TransportMission(getAIMain(), aiUnit);
    }

    /**
     * Gets a new SmugglingMission for a ship of a nation that is always
     * allowed to trade.  Half of the ships, but at least one, may
     * be on the way at the same time.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    public Mission getSmugglingMission(AIUnit aiUnit) {
        if (!getPlayer().isAlwaysAllowedToTrade()
            || SmugglingMission.invalidMissionReason(aiUnit) != null
            || aiUnit.getUnit().hasCargo()
            || count(getAIUnits(), au -> au.hasMission(SmugglingMission.class))
                >= Math.max(1, count(getPlayer().getUnits(), Unit::isNaval) / 2))
            return null;
        final SmugglingMission.Trip trip
            = SmugglingMission.findTrip(this, aiUnit.getUnit());
        return (trip == null) ? null
            : new SmugglingMission(getAIMain(), aiUnit, trip);
    }

    /**
     * Gets a new NativeTradeMission for a wagon train that the
     * colonies can spare.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    private Mission getNativeTradeMission(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        if (getAIProfile() == null || unit.hasGoodsCargo()
            || NativeTradeMission.invalidMissionReason(aiUnit) != null
            || getNeededWagons(unit.getTile()) >= 0) return null;
        final NativeTradeMission.Trip trip
            = NativeTradeMission.findTrip(this, unit.getTile());
        if (trip == null) return null;
        changeNeedWagon(unit.getTile(), 1);
        return new NativeTradeMission(getAIMain(), aiUnit, trip);
    }

    /** Gold a turn of the best goods from which a colony site is rich. */
    private static final double RICH_SITE = 200.0;

    /**
     * How much more a market-minded player values a colony site for the
     * goods around it that sell well, raw or made into wares, counting
     * the production bonus of its advantage.  The "production" weight
     * and that of the goods, see {@link #getGoodsWeight}, set the
     * strength: at 1 a site is valued as by everyone else.
     *
     * @param tile The site.
     * @return The factor for the colony value, at least 1.
     */
    public double getMarketSiteFactor(Tile tile) {
        final double weight = getAIWeight("production", 1.0);
        final Player player = getPlayer();
        final Market market = player.getMarket();
        if (getAIProfile() == null || market == null || tile == null
            || (weight <= 1.0 && !any(getSpecification()
                    .getStorableGoodsTypeList(),
                    g -> getGoodsWeight(g) > 1.0))) return 1.0;
        final UnitType colonist = getSpecification().getDefaultUnitType(player);
        final List<Tile> tiles = tile.getSurroundingTiles(1, 1);
        double best = 0.0;
        for (GoodsType g : getSpecification().getFarmedGoodsTypeList()) {
            if (g.isFoodType() || !g.isStorable()) continue;
            final double bonus = player.getNationType().getModifiers(g.getId())
                .filter(m -> m.getType() == Modifier.ModifierType.ADDITIVE)
                .mapToDouble(Modifier::getValue).sum();
            final GoodsType made = g.getOutputType();
            final int price = Math.max(market.getSalePrice(g, 1),
                (made == null || !made.isStorable()) ? 0
                    : market.getSalePrice(made, 1));
            // A colony works a few of its best tiles for one goods
            final double amount = tiles.stream()
                .filter(t -> t.isLand() && t.getOwningSettlement() == null)
                .mapToDouble(t -> {
                        int n = t.getPotentialProduction(g, colonist);
                        return (n > 0) ? n + bonus : 0.0; })
                .boxed().sorted(java.util.Comparator.reverseOrder())
                .limit(3).mapToDouble(Double::doubleValue).sum();
            best = Math.max(best, (weight * getGoodsWeight(g) - 1.0)
                * Math.min(1.5, amount * price / RICH_SITE));
        }
        return 1.0 + 2.0 * best;
    }

    /**
     * How much does this nation care for some goods, or for what is
     * made of them?  The weight carries the identifier of the goods.
     *
     * @param type The {@code GoodsType}.
     * @return The weight, one for no preference.
     */
    public double getGoodsWeight(GoodsType type) {
        final GoodsType made = type.getOutputType();
        return Math.max(getAIWeight(type.getId(), 1.0),
            (made == null) ? 1.0 : getAIWeight(made.getId(), 1.0));
    }

    /** The people it takes to build a stockade. */
    private static final int STRONGHOLD_SIZE = 3;

    /** Keep a stronghold at least so far from the colonies of others. */
    private static final int STRONGHOLD_DISTANCE = 4;

    /** The colonies of others so near are within reach of a stronghold. */
    private static final int STRONGHOLD_REACH = 15;

    /**
     * How much more a nation that wants strongholds values a colony site
     * for its position: ground that is easy to defend (hills best, but
     * woods and swamps as well), hills around, few sides to attack from,
     * access to the sea, and ports of others within reach for trade and
     * raids, but not next door.  The "stronghold" weight sets the
     * strength.
     *
     * @param tile The site.
     * @return The factor for the colony value, one without the weight.
     */
    public double getStrongholdFactor(Tile tile) {
        final double weight = getAIWeight("stronghold", 0.0);
        if (weight <= 0.0 || tile == null) return 1.0;
        final double cover = Math.min(1.0, tile.getType().getDefenceModifiers()
            .stream().mapToDouble(Modifier::getValue).sum() / 100.0);
        int around = 0, land = 0;
        for (Tile t : tile.getSurroundingTiles(1, 1)) {
            if (!t.isLand()) continue;
            land++;
            if (t.getType().isElevation()) around++;
        }
        int nearest = Integer.MAX_VALUE, prey = 0;
        final Player player = getPlayer();
        for (Player p : getGame().getLiveEuropeanPlayerList(player)) {
            for (Colony c : p.getColonyList()) {
                if (!c.getTile().isExploredBy(player)) continue;
                final int distance = c.getTile().getDistanceTo(tile);
                nearest = Math.min(nearest, distance);
                if (distance <= STRONGHOLD_REACH && c.isConnectedPort()) prey++;
            }
        }
        return (1.0 + weight * (cover + 0.25 * Math.min(4, around)
                    + 0.5 * (8 - land) / 8.0))
            * ((tile.isCoastland() && tile.isHighSeasConnected())
                ? 1.0 + weight * (0.5 + 0.1 * Math.min(3, prey)) : 1.0)
            * ((nearest < STRONGHOLD_DISTANCE) ? 0.5 : 1.0);
    }

    /**
     * How much further than others does this player look for a good
     * site?  Others settle at the first suitable place.
     *
     * @return A number of turns that do not count for much.
     */
    public float getSitePatience() {
        return (float)(3.0 * getAIWeight("stronghold", 0.0));
    }

    /**
     * How many soldiers stay on guard in a colony, rather than go to
     * work there or march off?  The "garrison" preference.
     *
     * @return The number, usually none: the coordinators see to it.
     */
    public int getGarrison() {
        return (int)getAIWeight("garrison", 0.0);
    }

    /**
     * Has this player all the colonies it wants, so that it neither
     * founds nor conquers more?  The "colonies" preference.
     *
     * @return False if there is no such limit.
     */
    public boolean hasEnoughColonies() {
        final int most = (int)getAIWeight("colonies", 0.0);
        return most > 0 && getPlayer().getSettlementCount() >= most;
    }

    /**
     * Does this player usually plunder a colony that falls, and leave it
     * to its owner?
     *
     * @return True if so.
     */
    public boolean isPlunderer() {
        return getPlayer().getNation().getPlunderColonies() >= 50;
    }

    /**
     * Is there no use in attacking more colonies?  Plunder remains
     * attractive with all the colonies that this player wants.
     *
     * @return True if so.
     */
    public boolean hasEnoughConquests() {
        return hasEnoughColonies() && !isPlunderer();
    }

    /**
     * Is there something to gain from an attack on a colony?
     *
     * @param colony The {@code Colony} of another player.
     * @return False if not.
     */
    public boolean isWorthAttack(Colony colony) {
        // A rebel wants all of its own country back.
        final Player player = getPlayer();
        if (player.isRebel()
            && colony.getOwner() == player.getMotherCountry()) return true;
        return !hasEnoughConquests()
            && !(isPlunderer() && colony.isRecentlyPlundered());
    }

    /**
     * Does this player live by piracy?  See the "piracy" weight.
     *
     * @return True if so.
     */
    public boolean isPirate() {
        return getAIWeight("piracy", 1.0) > 1.0;
    }

    /**
     * Does this player want another wagon train to trade with the
     * natives?  Merchants have one for every two colonies, and the
     * greatest of them one for every colony.
     *
     * @param colony The {@code Colony} that could build it.
     * @return True if there is work for it.
     */
    public boolean wantsTradeWagon(Colony colony) {
        // Commerce 4 wants a wagon for every other colony, commerce 5 or
        // a trading advantage one for each.
        final double weight = getAIWeight("transport", 1.0);
        if (getAIProfile() == null || weight <= 1.0) return false;
        final Player player = getPlayer();
        final int colonies = player.getSettlementCount();
        final int wanted = (int)Math.round(colonies
            * Math.min(1.0, (weight - 1.0) / 0.3));
        return count(player.getUnits(), u -> u.isCarrier() && !u.isNaval())
                + count(player.getColonies(), c -> c != colony
                    && c.getCurrentlyBuilding() instanceof UnitType
                    && ((UnitType)c.getCurrentlyBuilding())
                        .hasAbility(Ability.CARRY_GOODS)) < wanted
            && (NativeTradeMission.findTrip(this, colony.getTile()) != null
                || any(getSpecification().getStorableGoodsTypeList(), gt ->
                    gt.isTradeGoods()
                        && NativeTradeMission.findMarket(this, gt) == colony));
    }

    /**
     * Let the ships that are in Europe bring trade goods for the natives
     * near our ports, a load for every wagon train.
     *
     * @param lb A {@code LogBuilder} to log to.
     */
    private void buyTradeGoods(LogBuilder lb) {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        if (getAIProfile() == null || europe == null
            || player.getMarket() == null) return;
        final int load = GoodsContainer.CARGO_SIZE;
        for (GoodsType type : transform(getSpecification().getStorableGoodsTypeList(),
                gt -> gt.isTradeGoods() && player.canTrade(gt))) {
            int wanted = load * count(player.getUnits(), u ->
                    u.isCarrier() && !u.isNaval())
                - sum(player.getUnits(), u -> u.getGoodsCount(type))
                - sum(player.getColonies(), c -> c.getGoodsCount(type));
            if (wanted < load) continue;
            final Colony port = NativeTradeMission.findMarket(this, type);
            if (port == null) continue;
            for (AIUnit aiu : getAIUnits()) {
                final Unit ship = aiu.getUnit();
                final TransportMission tm = aiu.getMission(TransportMission.class);
                if (wanted < load) break;
                if (tm == null || !ship.isNaval() || !ship.isInEurope()
                    || isCalledUp(ship) || ship.isDamaged()
                    || ship.getSpaceLeft() <= 0 || tm.destinationCapacity() <= 0
                    || !player.checkGold(load * player.getMarket().getCostToBuy(type))
                    || !canSpend(load * player.getMarket().getCostToBuy(type))
                    || ship.findPath(port) == null
                    || !AIMessage.askLoadGoods(europe, type, load, aiu)
                    || ship.getGoodsCount(type) < load) continue;
                wanted -= load;
                tm.queueTransportable(new AIGoods(getAIMain(), ship, type, load,
                                                  port), false, lb);
                lb.add("\n  Trade goods on ", ship, " for ", port);
            }
        }
    }

    /**
     * How many more missions does this player want?  Only the
     * cooperative send colonists to the natives for it, other players
     * just those who are of no use elsewhere.
     *
     * @return The number of missionaries to send.
     */
    int missionariesNeeded() {
        final AIProfile profile = getAIProfile();
        final Player player = getPlayer();
        final int colonies = player.getSettlementCount();
        if (profile == null || colonies < 2
            || profile.getCooperation() <= AIProfile.NEUTRAL) return 0;
        final int wanted = (profile.getCooperation() - AIProfile.NEUTRAL)
            * colonies / 2;
        return wanted - count(player.getUnits(), u ->
                u.hasAbility(Ability.ESTABLISH_MISSION))
            - sum(getGame().getLiveNativePlayerList(), p ->
                count(p.getIndianSettlements(), is -> is.hasMissionary(player)));
    }

    /**
     * Dress a colonist without a trade as a missionary, and send him to
     * the natives.
     *
     * @param aiUnit The {@code AIUnit} to send.
     * @return A new mission, or null if impossible.
     */
    private Mission sendMissionary(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        final Location loc = unit.getLocation();
        if (!unit.isPerson() || unit.getSkillLevel() > 0
            || !unit.hasDefaultRole() || !(loc instanceof Europe
                || (loc instanceof Tile && unit.getColony() != null
                    && unit.getColony().hasAbility(Ability.DRESS_MISSIONARY)))
            || !aiUnit.equipForRole(getSpecification().getMissionaryRole())) return null;
        return getMissionaryMission(aiUnit);
    }

    /**
     * Gets a new WishRealizationMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param wish An optional {@code WorkerWish} to realize.
     * @return A new mission, or null if impossible.
     */
    private Mission getWishRealizationMission(AIUnit aiUnit, WorkerWish wish) {
        if (WishRealizationMission.invalidMissionReason(aiUnit) != null) return null;
        final Unit unit = aiUnit.getUnit();
        if (wish == null) {
            wish = getBestWorkerWish(aiUnit, unit.getType());
        }
        if (wish == null) return null;
        consumeWorkerWish(aiUnit, wish);
        return new WishRealizationMission(getAIMain(), aiUnit, wish);
    }

    /**
     * Gets a mission for a colonist without work, to work in the nearest
     * colony that has room for one more.  Such a colony may wish for
     * experts only, but any hands will do.  If there is none, a pirate
     * takes up arms from the store of the colony.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @return A new mission, or null if impossible.
     */
    Mission getResettleMission(AIUnit aiUnit) { // For the test suite
        final Unit unit = aiUnit.getUnit();
        if (!unit.isPerson() || !unit.hasDefaultRole()
            || !unit.hasTile()) return null;
        final Tile here = unit.getTile();
        final java.util.Map<Location, Integer> coming = getNewWorkers();
        AIColony best = null;
        int bestTurns = RESETTLE_TURNS + 1;
        for (AIColony aic : getAIColonies()) {
            final Tile there = aic.getColony().getTile();
            // No need to look for a way when even a straight road is too
            // long, as every step takes at least one move.
            if ((here.getDistanceTo(there) - 1)
                / Math.max(1, unit.getInitialMovesLeft()) >= bestTurns
                // Nor to one that is full, as most are after a lost war.
                || !hasRoom(aic.getColony(),
                            coming.getOrDefault(aic.getColony(), 0))) continue;
            final int turns = (here == there) ? 0 : walks.computeIfAbsent(
                here.getId() + ">" + there.getId() + ":" + unit.getType().getId()
                    + ":" + unit.getMovesLeft(),
                k -> unit.getTurnsToReach(there));
            if (turns < bestTurns) {
                bestTurns = turns;
                best = aic;
            }
        }
        if (best == null) best = getTownOverseas(unit, coming);
        if (best != null) return getWorkInsideColonyMission(aiUnit, best);
        if (isPirate()) takeArms(aiUnit);
        return null;
    }

    /**
     * Find a town across the sea that has room for a colonist, when there
     * is none on this land.  No more go at a time than the ships can take
     * along with the goods, the others stay where they are.
     *
     * @param unit The {@code Unit} without work.
     * @param coming The number of people on their way to each town.
     * @return The nearest such {@code AIColony}, or null if none.
     */
    private AIColony getTownOverseas(Unit unit,
        java.util.Map<Location, Integer> coming) {
        final Tile here = unit.getTile();
        final Colony home = here.getColony();
        if (home == null || !home.isConnectedPort()) return null;
        final int ships = count(getPlayer().getUnits(),
            u -> u.isNaval() && u.isCarrier());
        final int passengers = count(getAIUnits(), au ->
            au.getMission() instanceof WorkInsideColonyMission
                && (au.getUnit().isOnCarrier()
                    || !Map.isSameContiguity(au.getUnit().getLocation(),
                                             au.getMission().getTarget())));
        if (passengers >= PASSENGERS_PER_SHIP * ships) return null;
        return maximize(getAIColonies(), aic -> {
                final Colony c = aic.getColony();
                return c.isConnectedPort()
                    && !Map.isSameContiguity(here, c.getTile())
                    && hasRoom(c, coming.getOrDefault(c, 0));
            }, Comparator.comparingInt((AIColony aic) -> -
                here.getDistanceTo(aic.getColony().getTile())));
    }

    /**
     * Count the people on their way to work in our colonies.
     *
     * @return The number of people for each colony that expects some.
     */
    private java.util.Map<Location, Integer> getNewWorkers() {
        final java.util.Map<Location, Integer> ret = new HashMap<>();
        for (AIUnit au : getAIUnits()) {
            final Mission m = au.getMission();
            if ((m instanceof WorkInsideColonyMission
                    || m instanceof WishRealizationMission)
                && !au.getUnit().isInColony()) {
                ret.merge(m.getTarget(), 1, Integer::sum);
            }
        }
        return ret;
    }

    /**
     * Can a colony feed and employ another colonist?
     *
     * @param colony The {@code Colony} to check.
     * @param coming The number of people on their way.
     * @return True if so.
     */
    private boolean hasRoom(Colony colony, int coming) {
        final int most = (int)getAIWeight("colonySize", 0.0);
        return colony.getPreferredSizeChange() > coming
            && (most <= 0 || colony.getUnitCount() + coming < most)
            && colony.getNetProductionOf(getSpecification().getPrimaryFoodType())
                >= coming;
    }

    /**
     * Give a colonist the best arms that the store of its colony has,
     * unless there are armed people enough.
     *
     * @param aiUnit The {@code AIUnit} to arm.
     * @return True if it is armed now.
     */
    private boolean takeArms(AIUnit aiUnit) {
        final Unit unit = aiUnit.getUnit();
        final Player player = getPlayer();
        if (unit.getColony() == null
            || count(player.getUnits(), u -> !u.isNaval() && u.isArmed())
                >= RAIDERS_PER_COLONY * player.getSettlementCount()) return false;
        for (Role role : sort(getSpecification().getMilitaryRolesList(),
                Comparator.comparingDouble(Role::getOffence).reversed())) {
            if (unit.roleIsAvailable(role) && aiUnit.equipForRole(role)) return true;
        }
        return false;
    }

    /**
     * Gets a WorkInsideColonyMission for a unit.
     *
     * @param aiUnit The {@code AIUnit} to check.
     * @param aiColony An optional {@code AIColony} to work at.
     * @return A new mission, or null if impossible.
     */
    public Mission getWorkInsideColonyMission(AIUnit aiUnit,
                                              AIColony aiColony) {
        if (aiColony == null) {
            aiColony = getAIColony(aiUnit.getUnit().getColony());
        }
        if (WorkInsideColonyMission.invalidMissionReason(aiUnit, aiColony.getColony()) != null) {
            return null;
        }
        return (aiColony == null) ? null
            : new WorkInsideColonyMission(getAIMain(), aiUnit, aiColony);
    }


    // AIPlayer interface

    /**
     * {@inheritDoc}
     */
    @Override
    protected Stance determineStance(Player other) {
        final Player player = getPlayer();
        final Stance bound = getBoundStance(other);
        if (bound != null) return bound;
        if (other.isMetropole()) {
            if (player.getMotherCountry() == other && player.isRebel()) return Stance.WAR;
            // Off-map homelands are not empty targets for opportunistic wars.
            return player.getStance(other);
        }
        // A war between colonies ends by treaty, not because the
        // tension drops with every battle won.
        if (canMakePeace(other) && player.atWarWith(other)) return Stance.WAR;
        return (isReadyToRaid(other) || other == findRival()) ? Stance.WAR
            : super.determineStance(other);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void startWorking() {
        final Player player = getPlayer();
        final Turn turn = getGame().getTurn();
        final Specification spec = getSpecification();
        initializeFromSpecification(spec);

        // This is happening, very rarely.  Hopefully now fixed by
        // synchronizing access to AIMain.aiObjects.
        if (getAIMain().getAIPlayer(player) != this) {
            throw new RuntimeException("EuropeanAIPlayer integrity fail: " + player);
        }
        clearAIUnits();
        player.clearNationCache();
        badlyDefended.clear();

        // Note call to getAIUnits().  This triggers
        // AIPlayer.createAIUnits which we want to do early, certainly
        // before cheat() or other operations that might make new units
        // happen.
        LogBuilder lb = new LogBuilder(1024);
        int colonyCount = getAIColonies().size();
        lb.add(player.getDebugName(),
               " in ", turn, "/", turn.getNumber(),
               " units=", getAIUnits().size(),
               " colonies=", colonyCount,
               " declare=", (player.checkDeclareIndependence() == null),
               " v-land-REF=", player.getRebelStrengthRatio(false),
               " v-naval-REF=", player.getRebelStrengthRatio(true));
        if (turn.isFirstTurn()) initializeMissions(lb);
        
        // A player with a profile only gets into conflict by its deeds.
        if (getAIProfile() == null
            && isLikesAttackingNatives() && getGame().getTurn().getNumber() > 100) {
            for (Player p : getGame().getLivePlayerList(player)) {
                if (!p.isIndian()) {
                    continue;
                }
                player.getTension(p).setValue(Tension.TENSION_MAX);
            }
        }
        
        determineStances(lb);
        proposeDiplomacy(lb);

        if (colonyCount > 0) {
            lb.add("\n  Badly defended:"); // FIXME: prioritize defence
            for (AIColony aic : getAIColonies()) {
                if (aic.isBadlyDefended()) {
                    badlyDefended.add(aic);
                    lb.add(" ", aic.getColony());
                }
            }
        }
        updateStrategy();
        preparingRebellion = isIndependenceNear();
        if (preparingRebellion) declareIndependence(lb);

        if (colonyCount > 0) {
            lb.add("\n  Update colonies:");
            for (AIColony aic : getAIColonies()) aic.update(lb);

            getRoads().update();
            buildTipMap(lb);
            buildWishMaps(lb);
        }
        // Treasure first, before the money goes to anything else.  Our
        // savings are not for what brings money in, or for what is free.
        this.savings = 0;
        final TreasurePlanner treasure = (getAIProfile() == null) ? null
            : new TreasurePlanner(this);
        shippingTreasure = treasure != null && treasure.raiseFleet(lb);
        cheat(lb);
        hireNatives(lb); // Before the money goes to Europe
        buyTradeGoods(lb);
        if (preparingRebellion && player.isColonial()) {
            new IndependencePlanner(this).prepare(getAIUnits(), lb);
        } else if (player.isRebel()) {
            new IndependencePlanner(this).fortify(lb);
        }
        buyUnitsInEurope(lb);

        // Note order of operations below.  We allow rearrange et al to run
        // even when there are no movable units left because this expedites
        // mission assignment.
        List<AIUnit> aiUnits = getAIUnits();
        calledUp.clear();
        if (getAIProfile() != null) {
            treasure.assignShips(aiUnits, shippingTreasure, lb);
            new NavalCoordinator(this, aiUnits).determineMissions();
        }
        final boolean restart = mustStartAgain();
        final Predicate<AIUnit> military = au ->
            MilitaryCoordinator.isUnitHandledByMilitaryCoordinator().test(au)
                && !(restart && au.getUnit().getType().canBuildColony())
                && !isHiredGuard(au);
        commandArmy(getAIUnits().stream()
                .filter(military)
                .filter(au -> !NavalCoordinator.isInvading(au)
                    && !NavalCoordinator.isLanded(au))
                .collect(Collectors.toSet()), lb);
        
        buildTransportMaps(lb);
        
        final List<AIUnit> normalAiUnits = getAIUnits().stream()
                .filter(military.negate())
                .collect(Collectors.toList());
        for (int i = 0; i < 3; i++) {
            rearrangeColonies(lb);
            giveNormalMissions(lb, normalAiUnits);
            bringGifts(lb);
            demandTribute(lb);
            if (aiUnits.isEmpty()) break;
            aiUnits = doMissions(aiUnits, lb);
        }
        
        
        lb.log(logger, Level.FINE);

        clearAIUnits();
        tipMap.clear();
        transportDemand.clear();
        transportSupply.clear();
        wagonsNeeded.clear();
        goodsWishes.clear();
        workerWishes.clear();
    }

    /**
     * Load arms on a ship in Europe, if we prepare for a rebellion.
     *
     * @param aiCarrier The {@code AIUnit} for the ship.
     * @param lb A {@code LogBuilder} to log to.
     */
    public void loadArms(AIUnit aiCarrier, LogBuilder lb) {
        if (preparingRebellion && getPlayer().isColonial()
            && aiCarrier.getUnit().isInEurope()) {
            new IndependencePlanner(this).loadArms(aiCarrier, getAIUnits(), lb);
        }
    }

    /**
     * Give the army its missions for this turn.
     *
     * @param militaryUnits The army, without the troops of a landing.
     * @param lb A {@code LogBuilder} to log to.
     */
    protected void commandArmy(Set<AIUnit> militaryUnits, LogBuilder lb) {
        if (getPlayer().isRebel()) {
            final Set<AIUnit> used = new RebelArmy(this, lb)
                .command(militaryUnits);
            militaryUnits = militaryUnits.stream()
                .filter(au -> !used.contains(au)).collect(Collectors.toSet());
        }
        new MilitaryCoordinator(this, militaryUnits).determineMissions();
    }

    protected void buyUnitsInEurope(LogBuilder lb) {
        /*
         * It seems that training/recruiting units, in other cases than cheating,
         * was removed from the code in 2012. This prevents the AI from actually
         * using the money it's gaining. This happened in commit:
         * 9e68ade8d2876c8135524c5b396c93d6c4d5ed1f.
         * 
         * The code has changed a lot since then, so I have just added the quickfix
         * below for buying units. This code does not prioritize wishes based on
         * multiple units going to the same location, does not support recruiting etc.
         * 
         * A better implementation will be added some point in the future.
         */
                
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        
        if (player.getEurope() == null) {
            return;
        }

        // A sovereign state can rebuild from its treasury, without colonial cheats.
        if (player.hasWorldMarket() && !player.hasSettlements()) {
            boolean crew = player.getUnits().anyMatch(u -> !u.isNaval() && u.getType().canBuildColony());
            boolean carrier = player.getUnits().anyMatch(u -> u.isNaval() && u.canCarryUnits());
            if (!crew || !carrier) {
                List<UnitType> ships = net.sf.freecol.common.model.ShipMarket.ships(player).stream()
                    .filter(t -> t.getSpace() >= 2).collect(Collectors.toList());
                int recruit = europe.getCurrentRecruitPrice();
                if (!carrier && !ships.isEmpty()) {
                    UnitType ship = ships.get(0);
                    int reserve = crew ? 0 : recruit;
                    if ((long)europe.getUnitPrice(ship) + reserve <= player.getGold())
                        trainAIUnitInEurope(ship);
                }
                if (!crew && player.checkGold(recruit)) recruitAIUnitInEurope(Europe.MigrationType.getDefaultSlot());
                return;
            }
        }
        
        final long numberOfUnitsInDock = player.getEurope().getUnits().filter(unit -> !unit.isNaval()).count();
        final long numberOfShips = getAIUnits().stream().filter(au -> au.getUnit().isNaval()).count();
        
        // A maritime nation does not wait for a crowd before buying a ship.
        final AIProfile profile = getAIProfile();
        final int crowd = (profile == null) ? 6
            : 6 - (profile.getNaval() - AIProfile.NEUTRAL);
        // A ship as well if for some time none could bring people over.
        turnsWithoutRoom = (profile == null || getRoomInEurope() >= 0) ? 0
            : turnsWithoutRoom + 1;
        if (player.getEurope() != null
                && (numberOfUnitsInDock > crowd
                    || turnsWithoutRoom >= NO_ROOM_TURNS)
                && numberOfShips < MAXIMUM_SHIPS) {
            turnsWithoutRoom = 0;
            if (!((profile == null) ? buyShip(t -> true)
                    : buyShip(t -> !t.isOffensive(), getFleetOrder()))) {
                return;
            }
        }
        
        if (numberOfUnitsInDock > 30) {
            return;
        }
                
        buyCustomsHouses();
        if (!buyMerchant(numberOfShips)) return;
        buyBuildings();
        buyWalls();
        if (!buyFleet()) return;

        boolean militaryUnitBought = numberOfUnitsInDock >= 18;
        if (!militaryUnitBought) {
            final boolean moreArmy = isLikesAttackingNatives()
                || (strategy != null && strategy.isMilitary());
            if (strategy != null && (moreArmy || isArming())
                && needsMoreEscorts()) {
                // Artillery does not leave the colonies without escort.
                if (buyDragoon() == null) return;
                militaryUnitBought = true;
            } else if (reallyNeedsMoreArtillery() || moreArmy && needsMoreArtillery()) {
                final Unit unitBought = buyArtillery();
                if (unitBought == null) {
                    return;
                }
                militaryUnitBought = true;
            }
            if (reallyNeedsMoreDragoons() || moreArmy && needsMoreDragoons()) {
                final Unit unitBought = buyDragoon();
                if (unitBought == null) {
                    return;
                }
                militaryUnitBought = true;
            }
        }

        if (strategy != null && !strategy.isMilitary()) {
            // The army is as large as it has to be in peace.
            militaryUnitBought = true;
            if (!invest()) return;
        }
        
        for (Wish w : getWishes()) {
            if (!(w instanceof WorkerWish)) {
                continue;
            }
            if (w.getTransportable() != null) {
                continue;
            }
            
            final WorkerWish workerWish = (WorkerWish) w;
            final UnitType unitType = workerWish.getUnitType();
            if (!unitType.isAvailableTo(player) ) {
                continue;
            }
            
            final int unitPrice = europe.getUnitPrice(unitType);
            
            if (unitPrice <= 0) {
                continue;
            }

            // Rather a few ordinary colonists than one expensive expert.
            if (isTooExpensive(unitType)) {
                if (hasIdlePeople()) continue;
                for (int budget = unitPrice; budget >= europe.getCurrentRecruitPrice();
                     budget -= europe.getCurrentRecruitPrice()) {
                    if (!hireColonist()) return;
                }
                continue;
            }
            
            if (unitPrice > player.getGold()) {
                return;
            }
            
            final AIUnit newUnit = trainAIUnitInEurope(unitType);
            if (newUnit != null) {
                getWishRealizationMission(newUnit, workerWish);
            }
            
            if (!militaryUnitBought) {
                militaryUnitBought = true;
                final Unit unitBought = buyDragoon();
                if (unitBought == null) {
                    return;
                }
            }
        }
        
        // Whatever is left over goes to the army, if one is wanted at all.
        final int dragoons = (strategy != null && !strategy.isMilitary()
            && profile.getAggression() < AIProfile.NEUTRAL) ? 0
            : (int)Math.round(6 * getArmyWeight());
        for (int i=0; i<dragoons && needsMoreDragoons(); i++) {
            final Unit unitBought = buyDragoon();
            if (unitBought == null) {
                return;
            }
        }
    }

    /**
     * Spend money on what the strategy is about, before more workers or
     * a larger army.
     *
     * @return False if this player has to save for it.
     */
    private boolean invest() {
        final Player player = getPlayer();
        switch (strategy) {
        case EXPAND:
            if (buildersNeeded() > 0 && !hasSpareColonist()
                && !hireColonist()) return false;
            break;
        case DEVELOP: case TRADE:
            // For the buildings, see buyBuildings.
            // More hands rather than better ones, where there is food.
            if (strategy == AIStrategy.DEVELOP && !hasIdlePeople()
                && !any(player.getEurope().getUnits(), Unit::isColonist)
                && any(player.getColonies(), Colony::isConnectedPort)) {
                hireColonist();
            }
            break;
        default:
            break;
        }
        // The most maritime nations have a ship for every port, and one
        // more.  Trade, or a merchant, takes at least half of that.  A
        // seafaring advantage wants more.
        final double fleet = getAIWeight("fleet", 1.0)
            * Math.max((strategy == AIStrategy.TRADE) ? 0.5 : 0.0,
            Math.max((getAIProfile().getNaval() - AIProfile.NEUTRAL) / 2.0,
                (getAIProfile().getCommerce() - AIProfile.NEUTRAL) / 4.0));
        return count(player.getUnits(), Unit::isNaval)
                >= fleet * (player.getNumberOfPorts() + 1)
            || buyShip(t -> !t.isOffensive(), getFleetOrder());
    }

    /**
     * Which merchant ships suit this player best?  Seafarers (naval
     * preference and "fleet" weight) want many ships, so the cheapest
     * first; traders ("transport" weight) want much room, so the largest
     * first; with a tie, the ship of their nation.
     *
     * @return A {@code Comparator} of ship types, best first.
     */
    private Comparator<UnitType> getFleetOrder() {
        final AIProfile profile = getAIProfile();
        final UnitType preferred = getPlayer().getNation().getPreferredShip();
        final Comparator<UnitType> nation = Comparator.comparingInt(t ->
            (preferred != null && t.getId().equals(preferred.getId())) ? 0 : 1);
        final double many = AIProfile.getPreferenceMultiplier(profile.getNaval())
            * getAIWeight("fleet", 1.0);
        final double large = getAIWeight("transport", 1.0);
        return (many > large)
            ? Comparator.comparingInt(UnitType::getPrice).thenComparing(nation)
            : (large > many)
            ? Comparator.comparingInt(UnitType::getSpace).reversed()
                .thenComparing(nation)
            : nation;
    }

    /**
     * How many goods wait in our ports for a ship that has no room?
     *
     * @return The amount of goods.
     */
    int getWaitingGoods() {
        int ret = 0;
        for (AIColony aic : getAIColonies()) {
            if (!aic.getColony().isConnectedPort()) continue;
            for (AIGoods aig : aic.getExportGoods()) {
                if (aig.getTransport() == null && !aig.isSmallLoad()
                    && aig.getTransportDestination() instanceof Europe) {
                    ret += aig.getGoodsAmount();
                }
            }
        }
        return ret;
    }

    /**
     * Pay to finish a customs house where a warehouse is full, for no
     * more than half of what we have.
     */
    private void buyCustomsHouses() {
        for (Colony c : getPlayer().getColonyList()) {
            if (c.getCurrentlyBuilding() instanceof BuildingType
                && ((BuildingType)c.getCurrentlyBuilding())
                    .hasAbility(Ability.EXPORT)
                && any(getSpecification().getStorableGoodsTypeList(), g ->
                    !g.isFoodType() && !g.isBuildingMaterial()
                        && !g.isRawBuildingMaterial()
                        && c.getGoodsCount(g) >= c.getWarehouseCapacity())
                && c.canBuild() && c.canPayToFinishBuilding()
                && 2 * c.getPriceForBuilding() <= getPlayer().getGold()
                && canSpend(c.getPriceForBuilding())) {
                askServer().payForBuilding(c);
            }
        }
    }

    /**
     * Buy a merchant ship if more goods wait in our ports than our
     * ships can take in one voyage.
     *
     * @param ships The number of ships we have.
     * @return False if this player has to save for it.
     */
    private boolean buyMerchant(long ships) {
        if (ships >= MAXIMUM_SHIPS || isIndependenceNear()
            || strategy == AIStrategy.DEFEND && isArming()) return true;
        final int room = sum(getPlayer().getUnits(),
            u -> u.isNaval() && !u.isOffensiveUnit(), Unit::getCargoCapacity);
        if (getWaitingGoods() <= GoodsContainer.CARGO_SIZE * (room + 2)) return true;
        final Predicate<UnitType> suits = t -> !t.isOffensive() && t.getSpace() >= 2;
        if (buyShip(suits, getFreightOrder())) return true;
        // Save if we have half of it.
        final int price = getSpecification().getUnitTypeList().stream()
            .filter(t -> isShipForSale(t) && suits.test(t))
            .mapToInt(getPlayer().getEurope()::getUnitPrice)
            .filter(p -> p > 0).min().orElse(0);
        return price <= 0 || 2 * getPlayer().getGold() < price;
    }

    /**
     * Which ships carry goods for the least gold a hold?
     *
     * @return A {@code Comparator} of ship types, best first.
     */
    private Comparator<UnitType> getFreightOrder() {
        return Comparator.comparingDouble(t ->
            getPlayer().getEurope().getUnitPrice(t) / (double)t.getSpace());
    }

    /**
     * A player that wants strongholds pays to finish its walls, for no
     * more than half of what it has.
     */
    private void buyWalls() {
        if (getAIWeight("stronghold", 0.0) <= 0.0) return;
        for (Colony c : getPlayer().getColonyList()) {
            if (c.getCurrentlyBuilding() instanceof BuildingType
                && ((BuildingType)c.getCurrentlyBuilding()).isDefenceType()
                && c.canBuild() && c.canPayToFinishBuilding()
                && 2 * c.getPriceForBuilding() <= getPlayer().getGold()
                && canSpend(c.getPriceForBuilding())) {
                askServer().payForBuilding(c);
            }
        }
    }

    /**
     * Buy the warships that suit the character of this player, twice as
     * many in war, and ships to carry the army if it needs them.
     * A victim of privateers wants at least one warship.
     *
     * @return False if this player has to save for it.
     */
    private boolean buyFleet() {
        if (strategy == null) return true;
        final Player player = getPlayer();
        final int naval = getAIProfile().getNaval();
        final boolean war = any(getColonialEnemies(), p ->
            player.isAlwaysAtWar() || !Player.isStandingWar(player, p));
        final long wanted = Math.max((player.getAttackedByPrivateers()) ? 1 : 0,
            Math.round(player.getNumberOfPorts() * (naval - 1)
                / ((war) ? 4.0 : 8.0)));
        // First settle, then go raiding: one for every two ports, and
        // only with money to spare.
        final int raiders = getSupportedPrivateers(0.5);
        final int privateers = count(player.getUnits(), u ->
            u.hasAbility(Ability.PIRACY));
        if (isPirate()) {
            // Those who live by it have raiders before merchants, one
            // for a port and at least two: one carries our own goods.
            if (privateers < Math.max(raiders,
                    Math.min(2, getWantedPrivateers()))) {
                buyShip(t -> t.hasAbility(Ability.PIRACY));
            }
        } else if (privateers < raiders && strategy != AIStrategy.DEFEND
            && any(player.getUnits(), u -> u.isNaval() && !u.isOffensiveUnit())) {
            buyShip(t -> t.hasAbility(Ability.PIRACY)
                && 2 * player.getEurope().getUnitPrice(t) <= player.getGold());
        }
        if (count(player.getUnits(), u -> u.isNaval() && u.isOffensiveUnit())
                - Math.min(privateers, raiders) < Math.min(wanted, MAXIMUM_WARSHIPS)
            && !buyWarship()
            && war && naval > AIProfile.NEUTRAL
            && strategy != AIStrategy.DEFEND) return false;
        return !isOnCampaign()
            || !any(getColonialEnemies(), this::canInvade)
            || sum(player.getUnits(), u -> u.isNaval() && !u.isOffensiveUnit()
                && u.getCargoCapacity() >= TROOP_SHIP_SPACE,
                Unit::getCargoCapacity) >= 2 * TROOP_SHIP_SPACE
            || buyShip(t -> !t.isOffensive() && t.getSpace() >= TROOP_SHIP_SPACE);
    }

    /**
     * What is a building worth to us, as compared to its price?
     *
     * @param colony The {@code Colony} that builds it.
     * @param type The {@code BuildingType} to check.
     * @return A value, 1.0 for something useful, 0.0 if we do not pay
     *     for it.
     */
    private double getBuildingValue(Colony colony, BuildingType type) {
        final boolean trader = strategy == AIStrategy.TRADE;
        if (type.hasAbility(Ability.EXPORT)) return (trader) ? 3.0 : 2.0;
        if (type.isDefenceType()) return 0.0; // See buyWalls
        if (type.hasModifier(Modifier.WAREHOUSE_STORAGE)) {
            return (trader) ? 1.0 : 0.5;
        }
        final GoodsType goods = type.getProducedGoodsType();
        if (goods == null) return 0.5;
        if (goods.isNewWorldLuxuryType()) {
            // Only where there is something to work up
            final GoodsType raw = goods.getInputType();
            return (raw != null && colony.getTotalProductionOf(raw) <= 0
                && colony.getGoodsCount(raw) < GoodsContainer.CARGO_SIZE)
                ? 0.0 : (trader) ? 2.0 : 1.5;
        }
        return (goods.isBuildingMaterial()) ? 1.5
            : (goods.isLibertyType())
            ? ((colony.getSonsOfLiberty() < 100) ? 1.5 : 0.0)
            : 0.5;
    }

    /**
     * Pay to finish buildings, those first that give most for the gold.
     * Keep half of what we have for other things.
     */
    void buyBuildings() { // For the test suite
        // A rebellion has other needs, see the IndependencePlanner.
        if (strategy == null || preparingRebellion
            || getPlayer().isRebel()) return;
        final java.util.Map<Colony, Double> values = new HashMap<>();
        for (Colony c : getPlayer().getColonyList()) {
            if (!(c.getCurrentlyBuilding() instanceof BuildingType)
                || !c.canBuild()) continue;
            final double value = getBuildingValue(c,
                (BuildingType)c.getCurrentlyBuilding());
            final int price = c.getPriceForBuilding();
            if (price > 0 && price <= value * BUILDING_PRICE) {
                values.put(c, value / price);
            }
        }
        final List<Colony> colonies = new ArrayList<>(values.keySet());
        colonies.sort(Comparator.comparingDouble((Colony c) -> -values.get(c))
            .thenComparing(Colony::getId));
        for (Colony c : colonies) {
            if (c.canPayToFinishBuilding()
                && 2 * c.getPriceForBuilding() <= getPlayer().getGold()
                && canSpend(c.getPriceForBuilding())) {
                askServer().payForBuilding(c);
            }
        }
    }

    /**
     * Get a colonist from Europe in the cheapest way.
     *
     * @return False if this player has to save for it.
     */
    private boolean hireColonist() {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        final int recruit = europe.getCurrentRecruitPrice();
        final UnitType type = getSpecification().getUnitTypesTrainedInEurope(player)
            .stream()
            .filter(ut -> ut.canBuildColony() && europe.getUnitPrice(ut) > 0
                && europe.getUnitPrice(ut) != INFINITY)
            .min(Comparator.comparingInt(europe::getUnitPrice)).orElse(null);
        if (type != null && europe.getUnitPrice(type) < recruit) {
            return player.checkGold(europe.getUnitPrice(type))
                && trainAIUnitInEurope(type) != null;
        }
        return player.checkGold(recruit)
            && recruitAIUnitInEurope(Europe.MigrationType.getDefaultSlot()) != null;
    }

    /**
     * The army to maintain in peace: the less aggressive, the smaller.
     * A player in danger wants the whole army, whatever its character,
     * and so does one that prepares for war.
     *
     * @param full The size of the whole army.
     * @return The number of units wanted.
     */
    private int getArmySize(int full) {
        return (strategy == null || isArming()) ? full
            : (int)Math.ceil(full * 0.2 * getAIProfile().getAggression());
    }

    /**
     * Buy the strongest warship that we can pay for.  Wait if there is
     * nearly enough gold for the strongest of all.
     *
     * @return False if there is none yet.
     */
    boolean buyWarship() {
        final Europe europe = getPlayer().getEurope();
        final int gold = getPlayer().getGold();
        final int best = getSpecification().getUnitTypeList().stream()
            .filter(ut -> isShipForSale(ut) && ut.isOffensive())
            .mapToInt(europe::getUnitPrice).max().orElse(0);
        return (gold >= best || gold < 0.6 * best)
            && buyShip(ut -> ut.isOffensive() && europe.getUnitPrice(ut) <= gold,
                Comparator.comparingDouble(UnitType::getOffence).reversed());
    }

    private boolean isShipForSale(UnitType ut) {
        return ut.hasAbility(Ability.NAVAL_UNIT)
            && ut.isAvailableTo(getPlayer())
            && ut.hasPrice()
            && ut.getSpace() > 0;
    }

    /**
     * Buy a ship, preferably the one that the nation likes best.
     *
     * @param suits Which {@code UnitType}s are suitable.
     * @return False if there is none, or not enough gold.
     */
    private boolean buyShip(Predicate<UnitType> suits) {
        final UnitType preferred = getPlayer().getNation().getPreferredShip();
        return buyShip(suits, (preferred == null) ? null
            : Comparator.comparingInt(t ->
                t.getId().equals(preferred.getId()) ? 0 : 1));
    }

    /**
     * Buy a ship.
     *
     * @param suits Which {@code UnitType}s are suitable.
     * @param order The best first, or null for any.
     * @return False if there is none, or not enough gold.
     */
    private boolean buyShip(Predicate<UnitType> suits,
                            Comparator<UnitType> order) {
        final List<UnitType> unitTypes = new ArrayList<>(transform(getSpecification().getUnitTypeList(),
                ut -> isShipForSale(ut) && suits.test(ut)));
        if (order == null) Collections.shuffle(unitTypes);
        else unitTypes.sort(order);
        if (unitTypes.isEmpty()) {
            return false;
        }

        final AbstractUnit au = new AbstractUnit(unitTypes.get(0), Specification.DEFAULT_ROLE_ID, 1);
        final int purchasePrice = getPlayer().getEuropeanPurchasePrice(au);
        if (purchasePrice <= 0 || purchasePrice == INFINITY) {
            return false;
        }
        if (purchasePrice > getPlayer().getGold()) {
            return false;
        }

        Colony port = getPlayer().getColonyList().stream()
            .filter(c -> c.isConnectedPort() && net.sf.freecol.common.model.ShipMarket.available(c))
            .findFirst().orElse(null);
        if (port != null) return askServer().tradeShip(port,unitTypes.get(0),null);
        
        getPlayer().modifyGold(-purchasePrice);
        final List<Unit> createdUnit = ((ServerPlayer) getPlayer()).createUnits(List.of(au), getPlayer().getEurope(), getAIRandom());
        return true;
    }

    private boolean needsMoreEscorts() {
        final Player player = getPlayer();
        return count(player.getUnits(), u -> u.isMounted() && u.isArmed())
            < count(player.getUnits(), u -> u.hasAbility(Ability.BOMBARD));
    }

    private boolean needsMoreDragoons() {
        return 2 * (getAIColonies().size() + 1) > getAIUnits().stream().filter(au -> au.getUnit().isMounted() && au.getUnit().isArmed()).count();
    }
    
    private boolean reallyNeedsMoreDragoons() {
        return getArmySize(getAIColonies().size() + 1) > getAIUnits().stream().filter(au -> au.getUnit().isMounted() && au.getUnit().isArmed()).count();
    }
    
    public boolean reallyNeedsMoreArtillery() {
        return getArmySize(getAIColonies().size() / 2 + 1) > getAIUnits().stream().filter(au -> au.getUnit().hasAbility(Ability.BOMBARD)).count();
    }
    
    public boolean needsMoreArtillery() {
        return getAIColonies().size() + 1 > getAIUnits().stream().filter(au -> au.getUnit().hasAbility(Ability.BOMBARD)).count();
    }
    
    private Unit buyDragoon() {
        final Unit volunteer = armIdleColonist();
        if (volunteer != null) return volunteer;

        final Player player = getPlayer();
        final Role dragoonRole = getSpecification().getMilitaryRolesList().stream()
                .filter(r -> r.hasAbility(Ability.ARMED) && r.hasAbility(Ability.MOUNTED))
                .findFirst()
                .orElse(null);
        
        if (dragoonRole == null) {
            return null;
        }
        
        final UnitType cheapestUnitType = getSpecification().getUnitTypesTrainedInEurope(getPlayer())
            .stream()
            .filter(ut -> ut.getPrice() > 0 && ut.getPrice() != INFINITY)
            .sorted((a, b) -> Integer.compare(a.getPrice(), b.getPrice()))
            .findFirst()
            .orElse(null);
        
        if (cheapestUnitType == null) {
            return null;
        }
        
        final AbstractUnit au = new AbstractUnit(cheapestUnitType, dragoonRole.getId(), 1);
        final int purchasePrice = player.getEuropeanPurchasePrice(au);
        if (purchasePrice <= 0 || purchasePrice == INFINITY) {
            return null;
        }
        if (purchasePrice > getPlayer().getGold()) {
            return null;
        }
        
        player.modifyGold(-purchasePrice);
        
        final AbstractUnit auForCreation = new AbstractUnit(getSpecification().getDefaultUnitType(),
                dragoonRole.getId(), 1);                
        final List<Unit> createdUnit = ((ServerPlayer) player).createUnits(List.of(auForCreation), player.getEurope(), getAIRandom());
        if (createdUnit.isEmpty()) {
            return null;
        }
        return createdUnit.get(0);
    }
    
    /**
     * Give a colonist without work the arms, and horses if any, that lie
     * in the warehouse, rather than to pay for a dragoon from Europe.
     *
     * @return The new soldier, or null if none.
     */
    Unit armIdleColonist() { // For the test suite
        // Leave the arms for the militia if we are to fight the king.
        if (preparingRebellion || getPlayer().isRebel()) return null;
        for (AIUnit aiu : getAIUnits()) {
            final Unit unit = aiu.getUnit();
            if (!isIdle(aiu) || unit.getColony() == null
                || unit.getType().getSkill() > 0) continue;
            for (Role role : getSpecification().getMilitaryRolesList()) {
                // The best first, so on foot if there are no horses.
                if (role.hasAbility(Ability.ARMED)
                    && unit.roleIsAvailable(role)
                    && unit.getColony().canProvideGoods(
                        unit.getGoodsDifference(role, 1))
                    && aiu.equipForRole(role)) return unit;
            }
        }
        return null;
    }

    /**
     * Is this somebody in a town of ours who has nothing to do?
     *
     * @param aiu The {@code AIUnit} to check.
     * @return True if so.
     */
    private static boolean isIdle(AIUnit aiu) {
        final Unit unit = aiu.getUnit();
        return unit != null && !unit.isDisposed() && unit.isPerson()
            && unit.isOnTile() && unit.getColony() != null
            && unit.hasDefaultRole() && !unit.isInMission()
            && (aiu.getMission() == null
                || aiu.getMission() instanceof IdleAtSettlementMission);
    }

    /**
     * Do we have more people than work?
     *
     * @return True if more than a few of us have nothing to do.
     */
    private boolean hasIdlePeople() {
        return count(getAIUnits(), EuropeanAIPlayer::isIdle) >= IDLE_PEOPLE;
    }

    private Unit buyArtillery() {
        final Player player = getPlayer();
        final Europe europe = player.getEurope();
        final UnitType cheapestArtilleryUnitType = getSpecification().getUnitTypesPurchasedInEurope(getPlayer())
            .stream()
            .filter(ut -> ut.getPrice() > 0 && ut.getPrice() != INFINITY)
            .filter(ut -> ut.hasAbility(Ability.BOMBARD))
            .filter(ut -> ut.isAvailableTo(player))
            .sorted((a, b) -> Integer.compare(a.getPrice(), b.getPrice()))
            .findFirst()
            .orElse(null);
        
        if (cheapestArtilleryUnitType == null) {
            return null;
        }
        
        final int unitPrice = europe.getUnitPrice(cheapestArtilleryUnitType);
        if (unitPrice > player.getGold()) {
            return null;
        }
        
        final AIUnit newUnit = trainAIUnitInEurope(cheapestArtilleryUnitType);
        if (newUnit == null) {
            return null;
        }
        
        return newUnit.getUnit();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<AIUnit> doMissions(List<AIUnit> aiUnits, LogBuilder lb) {
        lb.add("\n  Do missions:");
        List<AIUnit> result = new ArrayList<>();

        // For all units, do their mission and collect the ones that need
        // to be revisited.
        for (AIUnit aiu : aiUnits) {
            final Unit unit = aiu.getUnit();
            if (unit == null || unit.isDisposed()) continue;

            // giveNormalMissions should have given all units a
            // mission, but TransportMissions may have delivered a
            // unit and completed its WishRealizationMission, so it is
            // possible for a null mission to happen here.  Refer such
            // units back to giveNormalMissions.
            final Mission oldMission = aiu.getMission();
            if (oldMission == null) {
                result.add(aiu);
                continue;
            }
            final Location oldTarget = oldMission.getTarget();
            final Location oldLocation = unit.getLocation();
            final Colony oldColony = oldLocation.getColony();

            // Do the mission.  Clean up dead units.
            lb.add("\n  ", unit, " ");
            try {
                aiu.doMission(lb);
            } catch (Exception e) {
                lb.add(", EXCEPTION: ", e.getMessage());
                logger.log(Level.WARNING, "doMissions failed for: " + aiu, e);
            }
            if (unit.isDisposed() || unit.getLocation() == null) {
                aiu.dropTransport();
                lb.add(", DIED.");
                continue;
            }
            
            updateTransport(aiu, oldTarget, lb);
            // Check again that the unit is alive, updateTransport() can
            // cause unit to disembark onto a fatal LCR!
            if (unit.isDisposed() || unit.getLocation() == null) {
                lb.add(", DIED.");
                continue;
            }
            
            // Units with moves left should be requeued.  If they are on a
            // carrier the carrier needs to have moves left.
            if (unit.getMovesLeft() > 0 && (!unit.isOnCarrier()
                    || unit.getCarrier().getMovesLeft() > 0)) {
                lb.add("+");
                result.add(aiu);
            } else {
                lb.add(".");
            }

            // Immediately update a newly built colony so that other
            // units that are about to wake up can see its tile
            // improvement plans.
            Colony newColony = unit.getLocation().getColony();
            if (oldColony == null && newColony != null
                && Map.isSameLocation(oldLocation, newColony)) {
                AIColony aiColony = getAIColony(newColony);
                aiColony.update(lb);
                updateTipMap(aiColony);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int adjustMission(AIUnit aiUnit, PathNode path, Class type,
                             int value) {
        if (value > 0) {
            if (type == DefendSettlementMission.class) {
                // Reduce value in proportion to the number of defenders.
                Location loc = DefendSettlementMission.extractTarget(aiUnit, path);
                if (!(loc instanceof Colony)) {
                    throw new IllegalStateException("European players defend colonies: " + loc);
                }
                Colony colony = (Colony)loc;
                int defenders = getSettlementDefenders(colony);
                value -= 25 * defenders;
                // Reduce value according to the stockade level.
                if (colony.hasStockade()) {
                    if (defenders > colony.getStockade().getLevel() + 1) {
                        value -= 100 * colony.getStockade().getLevel();
                    } else {
                        value -= 20 * colony.getStockade().getLevel();
                    }
                }
            }
        }
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IndianDemandAction indianDemand(Unit unit, Colony colony,
                                           GoodsType goods, int gold,
                                           IndianDemandAction accept) {
        // FIXME: make a better choice, check whether the colony is
        // well defended
        final boolean soft = getAIWeight("acceptNativeDemands", 0.0) > 0.0;
        if (NativePlay.isPlayed(unit.getOwner())) {
            return (randomInt(logger, "Give in", getAIRandom(), 100)
                    < NativePlay.getGiveInChance(getPlayer(), unit.getOwner(), soft))
                ? IndianDemandAction.INDIAN_DEMAND_ACCEPT
                : IndianDemandAction.INDIAN_DEMAND_REJECT;
        }
        return (soft)
            ? IndianDemandAction.INDIAN_DEMAND_ACCEPT
            : IndianDemandAction.INDIAN_DEMAND_REJECT;
    }

    /**
     * What a nation that lives by trade with all comers makes of some
     * goods: it sells cheaper than the market, and pays more for what
     * it is short of (see {@link #getGoodsWeight}).
     *
     * @param goods The {@code Goods} on offer.
     * @param selling True if it is ours, false if we buy.
     * @return The value for us in gold, negative if we sell.
     */
    public int getSmugglersPrice(Goods goods, boolean selling) {
        final Market market = getPlayer().getMarket();
        final int price = (market == null) ? 2 * goods.getAmount()
            : market.getSalePrice(goods.getType(), goods.getAmount());
        return (selling) ? -price
            : (int)Math.round(price * getGoodsWeight(goods.getType())
                * (1.0 - getPlayer().getTax() / 100.0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TradeStatus acceptDiplomaticTrade(DiplomaticTrade agreement) {
        final Player player = getPlayer();
        final Player other = agreement.getOtherPlayer(player);
        if (agreement.withNatives()) return judgeNatives(agreement);
        final boolean franklin
            = other.hasAbility(Ability.ALWAYS_OFFERED_PEACE);
        final java.util.Map<TradeItem, Integer> scores = new HashMap<>();
        final boolean endWar = canMakePeace(other);
        TradeItem peace = null;
        TradeStatus result = null;
        LogBuilder lb = new LogBuilder(64);
        lb.add("Evaluate trade offer to ", player.getName(),
            " from ", other.getName());
        if (agreement.getVersion() == 0) {
            // Synthetic event
            result = TradeStatus.PROPOSE_TRADE;
        } else {
            int unacceptable = 0, value = 0, colonies = 0;
            for (TradeItem item : agreement.getItems()) {
                if (item instanceof StanceTradeItem) {
                    getNationSummary(other); // Freshen the name summary cache
                } else if (item instanceof InciteTradeItem
                    && item.getVictim() != null) {
                    getNationSummary(item.getVictim()); // Strength of the victim
                }
                int score = item.evaluateFor(player);
                if (item instanceof TradeAgreementTradeItem) {
                    score = (item.isValid()) ? evaluateTradeAgreement(other)
                        : TradeItem.INVALID_TRADE_ITEM;
                } else if (item instanceof BorderTradeItem) {
                    score = evaluateBorder(other);
                } else if (item instanceof GoodsTradeItem && item.getSource() == player
                    && isEssential(item.getGoods().getType())
                    && !isSpare(item.getGoods(), other)) {
                    score = TradeItem.INVALID_TRADE_ITEM; // Not for sale
                } else if (item instanceof GoodsTradeItem
                    && player.isAlwaysAllowedToTrade()
                    && score != TradeItem.INVALID_TRADE_ITEM) {
                    score = getSmugglersPrice(item.getGoods(),
                        item.getSource() == player);
                } else if (item instanceof MapTradeItem && item.getSource() == player
                    && player.getStance(other) == Stance.ALLIANCE) {
                    score /= 3; // Allies may know where we are
                }
                if (item instanceof ColonyTradeItem) {
                    if (item.getSource() == player) {
                        colonies++;
                    } else {
                        colonies--;
                    }
                } else if (item instanceof StanceTradeItem) {
                    // Handle some special cases
                    switch (item.getStance()) {
                    case ALLIANCE:
                        if (franklin) {
                            peace = item;
                            score = 0;
                        }
                        score = evaluateAlliance(other, score);
                        break;
                    case CEASE_FIRE:
                        if (franklin) {
                            peace = item;
                            score = 0;
                        }
                        break;
                    case UNCONTACTED: case PEACE:
                        if (agreement.getContext() == TradeContext.CONTACT) {
                            peace = item;
                            score = 0;
                        }
                        break;
                    default:
                        break;
                    }
                    if (item == peace) {
                        ; // Free
                    } else if (endWar && (item.getStance() == Stance.PEACE
                            || item.getStance() == Stance.CEASE_FIRE)) {
                        score = evaluatePeace(other);
                        if (franklin) score = Math.max(score, 0);
                    } else {
                        score = weighPeace(item, score);
                    }
                }
                if (!item.isValid()) score = TradeItem.INVALID_TRADE_ITEM;
                if (score == TradeItem.INVALID_TRADE_ITEM) {
                    unacceptable++;
                } else {
                    value += score;
                }
                scores.put(item, score);
                lb.add(", ", Messages.message(item.getLabel()), " = ", score);
            }
            lb.add(".");

            if (colonies > 0
                && colonies > player.getSettlementCount() - Colony.TRADE_MARGIN) {
                result = rejectAgreement(peace, agreement);
                lb.add("  Too many (", colonies, ") colonies lost.");
            } else if (unacceptable == 0 && value >= 0) { // Accept if all good
                result = TradeStatus.ACCEPT_TRADE;
                lb.add("  All accepted at ", value, ".");
            } else if (endWar && unacceptable == 0 && agreement.getVersion() <= 5
                && any(agreement.getItems(), i -> i.getStance() == Stance.PEACE)
                && demandTribute(agreement, other, -value)) {
                result = TradeStatus.PROPOSE_TRADE;
                lb.add("  Demands ", -value, " more for peace.");
            } else { // If too many items are unacceptable, reject
                double ratio = (double)unacceptable
                    / (unacceptable + agreement.getItems().size());
                if (ratio > 0.5 - 0.5 * agreement.getVersion()) {
                    result = rejectAgreement(peace, agreement);
                    lb.add("  Too many (", unacceptable, ") unacceptable.");
                }
            }
       
            if (result == null) {
                // Dump the unacceptable offers, sum the rest
                value = 0;
                for (Entry<TradeItem, Integer> entry : scores.entrySet()) {
                    if (entry.getValue() == TradeItem.INVALID_TRADE_ITEM) {
                        agreement.remove(entry.getKey());
                        lb.add("  Dropped invalid ", entry.getKey(), ".");
                    } else {
                        value += entry.getValue();
                        lb.add("  Added valid ", entry.getKey(),
                            ", total = ", value, ".");
                    }
                }
                // If nothing is left then fail, 
                if (agreement.isEmpty()) {
                    result = rejectAgreement(peace, agreement);
                }
            }

            // Give up?
            if (randomInt(logger, "Enough diplomacy?", getAIRandom(),
                    1 + agreement.getVersion()) > 5) {
                result = rejectAgreement(peace, agreement);
                lb.add("  Ran out of patience at ", agreement.getVersion(), ".");
            }

            if (result == null) {
                // Dump the negative offers until the sum is non-negative.
                // Return a proposal with items we like/can accept, or reject
                // if none are left.
                for (Entry<TradeItem, Integer> e
                         : mapEntriesByValue(scores, ascendingIntegerComparator)) {
                    if (value >= 0) break;
                    TradeItem item = e.getKey();
                    value -= e.getValue();
                    if (value >= 50 && item instanceof GoldTradeItem) {
                        // Counter offer smaller amount of gold, FIXME: magic#
                        GoldTradeItem gti = (GoldTradeItem)item;
                        gti.setGold(value / 2);
                        value /= 2;
                        lb.add("  Reducing gold item to ", gti.getGold(), ".");
                    } else {
                        agreement.remove(item);
                        lb.add("  Dropped ", item, ", value now = ", value, ".");
                    }
                }
                if (value >= 0 && !agreement.isEmpty()) {
                    result = TradeStatus.PROPOSE_TRADE;
                    lb.add("  Pruned until acceptable at ", value, ".");
                } else {
                    result = rejectAgreement(peace, agreement);
                    lb.add("  Agreement unsalvageable at ", value, ".");
                }
            }
        }

        lb.add(" => ", result);
        lb.log(logger, Level.INFO);
        return result;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    protected TradeTalk.Action answerTradeTalk(TradeTalk talk) {
        return (talk.isVisit()) ? super.answerTradeTalk(talk)
            : NativeTradeMission.answer(talk);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public boolean acceptTax(int tax) {
        boolean ret = true;
        LogBuilder lb = new LogBuilder(64);
        Goods toBeDestroyed = getPlayer().getMostValuableGoods();
        lb.add("Tax demand to ", getPlayer().getName(), " of ", tax, "% with ",
            getPlayer().getMostValuableGoods(), " ");
        GoodsType goodsType = (toBeDestroyed == null) ? null
            : toBeDestroyed.getType();

        if (tax <= 2) {
            // Accept small increase.
            ret = true;
            lb.add("accepted: small rise.");
        } else if (toBeDestroyed == null) {
            // Is this cheating to look at what the crown will destroy?
            ret = false;
            lb.add("rejected: no-goods-under-threat.");
        } else if (goodsType.isFoodType()) {
            ret = false;
            lb.add("rejected: food-type.");
        } else if (goodsType.isBreedable()) {
            // Refuse if we already have this type under production in
            // multiple places.
            int n = count(getPlayer().getSettlements(),
                          s -> s.getGoodsCount(goodsType) > 0);
            ret = n < 2;
            if (ret) {
                lb.add("accepted: breedable-type-", goodsType.getSuffix(), 
                       "-missing.");
            } else {
                lb.add("rejected: breedable-type-", goodsType.getSuffix(),
                       "-present-in-", n, "-settlements.");
            }
        } else if (goodsType.getMilitary()
            || goodsType.isTradeGoods()
            || goodsType.isBuildingMaterial()) {
            // By age 3 we should be able to produce enough ourselves.
            // FIXME: check whether we have an armory, at least
            int turn = getGame().getTurn().getNumber();
            ret = turn < 300;
            lb.add(((ret) ? "accepted" : "rejected"),
                   ": special-goods-in-turn-", turn, ".");
        } else {
            // FIXME: consider the amount of goods produced. If we
            // depend on shipping huge amounts of cheap goods, we
            // don't want these goods to be boycotted.
            final List<GoodsType> goodsTypes = getSpecification()
                .getStorableGoodsTypeList();
            int averageIncome = sum(goodsTypes,
                gt -> getPlayer().getIncomeAfterTaxes(gt)) / goodsTypes.size();
            int income = getPlayer().getIncomeAfterTaxes(toBeDestroyed.getType());
            ret = income <= 0 || income > averageIncome;
            lb.add(((ret) ? "accepted" : "rejected"),
                ": goods(", goodsType.getSuffix(), ")-with-income(", income,
                ((ret) ? ")non-positive-or-more-than(" : ")less-than-average("),
                averageIncome, ").");
        }
        if (!ret) suppressEuropeanTrade(goodsType, lb);
        lb.log(logger, Level.INFO);
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean acceptMercenaries() {
        return getPlayer().isAtWar() || getAIWeight("acceptMercenaries", 0.0) > 0.0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FoundingFather selectFoundingFather(List<FoundingFather> ffs) {
        final int age = getGame().getAge();
        FoundingFather bestFather = null;
        double bestWeight = Double.NEGATIVE_INFINITY;
        for (FoundingFather father : ffs) {
            if (father == null) continue;

            // For the moment, arbitrarily: always choose the one
            // offering custom houses.  Allowing the AI to build CH
            // early alleviates the complexity problem of handling all
            // TransportMissions correctly somewhat.
            if (father.hasAbility(Ability.BUILD_CUSTOM_HOUSE)) {
                bestFather = father;
                break;
            }

            double weight = father.getWeight(age) * getFatherInterest(father);
            if (weight > bestWeight) {
                bestWeight = weight;
                bestFather = father;
            }
        }
        return bestFather;
    }

    /**
     * How well does a founding father suit the character of this player?
     *
     * @param father The {@code FoundingFather} to consider.
     * @return A factor, one if this player has no profile.
     */
    private double getFatherInterest(FoundingFather father) {
        final AIProfile profile = getAIProfile();
        if (profile == null) return 1.0;
        int preference;
        switch (father.getType()) {
        case TRADE:
            preference = profile.getCommerce();
            break;
        case EXPLORATION:
            preference = profile.getExpansion();
            break;
        case MILITARY:
            preference = Math.max(profile.getAggression(), profile.getNaval());
            break;
        case POLITICAL:
            preference = profile.getDevelopment();
            break;
        default:
            preference = profile.getCooperation();
            break;
        }
        // Twice, as the fathers differ a lot in weight.  Liberty lets
        // colonies grow, so the fathers that bring more count double.
        return Math.pow(AIProfile.getPreferenceMultiplier(preference), 2)
            * ((isForLiberty(father)) ? LIBERTY_FATHER : 1.0);
    }

    /**
     * Does a founding father bring more liberty?
     *
     * @param father The {@code FoundingFather} to consider.
     * @return True if it changes the liberty made or the membership.
     */
    private boolean isForLiberty(FoundingFather father) {
        return father.hasModifier(Modifier.SOL)
            || any(getSpecification().getLibertyGoodsTypeList(),
                gt -> father.hasModifier(gt.getId()));
    }

    /**
     * Gets the needed wagons for a tile/contiguity.
     *
     * @param tile The {@code Tile} to derive the contiguity from.
     * @return The number of wagons needed.
     */
    public int getNeededWagons(Tile tile) {
        if (tile != null) {
            int contig = tile.getContiguity();
            if (contig > 0) {
                Integer i = wagonsNeeded.get(contig);
                if (i != null) return i;
            }
        }
        return 0;
    }

    /**
     * How many pioneers should we have?
     *
     * This is the desired total number, not the actual number which would
     * take into account the number of existing PioneeringMissions.
     *
     * @return The desired number of pioneers for this player.
     */
    public int pioneersNeeded() {
        return (tipMap.size() + 1) / 2;
    }

    /**
     * How many scouts should we have?
     *
     * This is the desired total number, not the actual number which would
     * take into account the number of existing ScoutingMissions.
     *
     * Current scheme for European AIs is to use up to three scouts in
     * the early part of the game, then one.
     *
     * @return The desired number of scouts for this player.
     */
    public int scoutsNeeded() {
        return 3 - (getGame().getTurn().getNumber() / 100);
    }

    /**
     * Notify that a wish has been completed.  Called from AIColony.
     *
     * @param w The {@code Wish} to complete.
     */
    public void completeWish(Wish w) {
        if (w instanceof WorkerWish) {
            WorkerWish ww = (WorkerWish)w;
            List<WorkerWish> wl = workerWishes.get(ww.getUnitType());
            if (wl != null) wl.remove(ww);
        } else if (w instanceof GoodsWish) {
            GoodsWish gw = (GoodsWish)w;
            List<GoodsWish> gl = goodsWishes.get(gw.getGoodsType());
            if (gl != null) gl.remove(gw);
        } else {
            throw new IllegalStateException("Bogus wish: " + w);
        }
    }
    

    // Serialization

    private static final String STRATEGY_TAG = "strategy";
    private static final String ROAD_TAG = "road";

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        if (strategy != null) xw.writeAttribute(STRATEGY_TAG, strategy);
        final String road = getRoads().save();
        if (road != null) xw.writeAttribute(ROAD_TAG, road);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        // Absent in older saves: then determined on the next turn.
        strategy = xr.getAttribute(STRATEGY_TAG, AIStrategy.class, (AIStrategy)null);
        getRoads().load(xr.getAttribute(ROAD_TAG, (String)null));
    }

    // getXMLTagName not needed, uses parent
}
