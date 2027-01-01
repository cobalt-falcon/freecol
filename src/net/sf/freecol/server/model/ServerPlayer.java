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

import static net.sf.freecol.common.model.Constants.UNDEFINED;
import static net.sf.freecol.common.util.CollectionUtils.alwaysTrue;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.count;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.first;
import static net.sf.freecol.common.util.CollectionUtils.flatten;
import static net.sf.freecol.common.util.CollectionUtils.forEach;
import static net.sf.freecol.common.util.CollectionUtils.iterable;
import static net.sf.freecol.common.util.CollectionUtils.matchKey;
import static net.sf.freecol.common.util.CollectionUtils.matchKeyEquals;
import static net.sf.freecol.common.util.CollectionUtils.min;
import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.CollectionUtils.sum;
import static net.sf.freecol.common.util.CollectionUtils.toListNoNulls;
import static net.sf.freecol.common.util.CollectionUtils.transform;
import static net.sf.freecol.common.util.RandomUtils.getRandomMember;
import static net.sf.freecol.common.util.RandomUtils.randomInt;
import static net.sf.freecol.common.util.RandomUtils.randomShuffle;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.stream.XMLStreamException;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import net.sf.freecol.FreeCol;
import net.sf.freecol.common.FreeColException;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.CombatModel;
import net.sf.freecol.common.model.CombatModel.CombatEffectType;
import net.sf.freecol.common.model.CombatModel.CombatResult;
import net.sf.freecol.common.model.Constants.IndianDemandAction;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.Disaster;
import net.sf.freecol.common.model.Effect;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.Europe.MigrationType;
import net.sf.freecol.common.model.Event;
import net.sf.freecol.common.model.Force;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.model.FoundingFather.FoundingFatherType;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.HistoryEvent;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.Monarch;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeRoute;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitChangeType;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.WarStatus;
import net.sf.freecol.common.model.UnitTypeChange;
import net.sf.freecol.common.model.WorkLocation;
import net.sf.freecol.common.model.pathfinding.GoalDeciders;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.networking.ChooseFoundingFatherMessage;
import net.sf.freecol.common.networking.Connection;
import net.sf.freecol.common.networking.FallenColonyMessage;
import net.sf.freecol.common.networking.FirstContactMessage;
import net.sf.freecol.common.networking.IndianDemandMessage;
import net.sf.freecol.common.networking.LootCargoMessage;
import net.sf.freecol.common.networking.MonarchActionMessage;
import net.sf.freecol.common.networking.SetDeadMessage;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.option.IntegerOption;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.common.util.RandomChoice;


/**
 * A {@code Player} with additional (server specific) information, notably
 * this player's {@link Connection}.
 */
public class ServerPlayer extends Player implements TurnTaker {

    private static final Logger logger = Logger.getLogger(ServerPlayer.class.getName());

    // checkForDeath result type
    public static enum DeadCheck {
        IS_DEAD,
        IS_DEFEATED,
        IS_AUTORECRUIT,
        IS_ALIVE
    };

    // Penalty for destroying a settlement (Col1)
    public static final int SCORE_SETTLEMENT_DESTROYED = -5;

    // Penalty for destroying a nation (FreeCol extension)
    public static final int SCORE_NATION_DESTROYED = -50;

    // Gold converts to score at 1 pt per 1000 gp (Col1)
    public static final double SCORE_GOLD = 0.001;

    // Score bonus for each founding father (Col1)
    public static final int SCORE_FOUNDING_FATHER = 5;

    // Percentage bonuses for being the 1st,2nd and 3rd player to
    // achieve independence. (Col1)
    public static final int SCORE_INDEPENDENCE_BONUS_FIRST = 100;
    public static final int SCORE_INDEPENDENCE_BONUS_SECOND = 50;
    public static final int SCORE_INDEPENDENCE_BONUS_THIRD = 25;

    // Do not serialize anything below.

    /** The connection for this player. */
    private Connection connection;

    /** Remaining emigrants to select due to a fountain of youth */
    private int remainingEmigrants = 0;

    /** Players with respect to which stance has changed. */
    private final List<Player> stanceDirty = new ArrayList<>();

    /** Accumulate extra trades here. */
    private final List<AbstractGoods> extraTrades = new ArrayList<>();


    /**
     * Trivial constructor for Game.newInstance.
     *
     * @param game The {@code Game} this object belongs to.
     * @param id The object identifier.
     */
    public ServerPlayer(Game game, String id) {
        super(game, id);
    }

    /**
     * Special constructor to make a simple stub player with only the
     * connection information valid.  Needed when a new player logs in.
     *
     * @param game The {@code Game} this player belongs to.
     * @param connection The initial {@code Connection}.
     */
    public ServerPlayer(Game game, Connection connection) {
        super(game);
        
        setConnection(connection);
    }

    /**
     * Creates a new ServerPlayer.
     *
     * @param game The {@code Game} this object belongs to.
     * @param admin Whether the player is the game administrator or not.
     * @param nation The nation of the {@code Player}.
     */
    public ServerPlayer(Game game, boolean admin, Nation nation) {
        super(game);

        setConnection(null);
        initialize(game, admin, nation);
    }

    /**
     * Complete initialization for this server player.
     *
     * Used above and for the stub players created at login.
     *
     * @param game The {@code Game} this object belongs to.
     * @param admin Whether the player is the game administrator or not.
     * @param nation The nation for this player.
     */
    public final void initialize(Game game, boolean admin, Nation nation) {
        if (nation == null) {
            throw new RuntimeException("Null nation: " + this);
        }

        this.name = nation.getRulerName();
        this.admin = admin;
        this.nationId = nation.getId();
        this.cultureId = nation.getCulture().getId();
        addFeatures(nation);
        this.immigration = 0;
        if (nation.isUnknownEnemy()) { // virtual "enemy privateer" player
            this.nationType = null;
            this.playerType = PlayerType.COLONIAL;
            this.europe = null;
            this.monarch = null;
            this.gold = 0;
            this.setAI(true);
            this.setReady(true);
        } else if (nation.getType() != null) {
            this.nationType = game.getNationOptions() == null ? nation.getType()
                : game.getNationOptions().getNationType(nation);
            addFeatures(nationType);
            if (nationType.isEuropean()) {
                /*
                 * Setting the amount of gold to
                 * "getGameOptions().getInteger(GameOptions.STARTING_MONEY)"
                 *
                 * just before starting the game. See
                 * "net.sf.freecol.server.control.PreGameController".
                 */
                this.playerType = (nationType.isREF()) ? PlayerType.ROYAL
                    : PlayerType.COLONIAL;
                this.europe = new ServerEurope(game, this);
                initializeHighSeas();
                if (this.playerType == PlayerType.COLONIAL) {
                    this.monarch = new Monarch(game, this);
                    // In BR#2615 misiulo reports that Col1 players start
                    // with 2 crosses.  This is surprising, but you could
                    // argue that some level of religious unrest might
                    // contribute to the fact there is an expedition to
                    // the new world underway.
                    final Specification spec = game.getSpecification();
                    this.immigration = spec.getInteger(GameOptions.PLAYER_IMMIGRATION_BONUS);
                }
                this.gold = nationType.isREF() ? nation.getStartingGold() : 0;
            } else { // indians
                this.playerType = PlayerType.NATIVE;
                // They pay with what they have (2026-12-27)
                this.gold = Math.max(0, nation.getStartingGold());
            }
        } else {
            throw new RuntimeException("Bogus nation: " + nation);
        }
        this.market = new Market(getGame(), this);
        this.liberty = 0;
        this.currentFather = null;
        initializeStartingGovernment();
    }

    /**
     * After choosing another nation in the lobby: natives have no
     * Europe, monarch or ships, and Europeans have.
     */
    public void changeWorld() {
        if (isUnknownEnemy() || isREF() || nationType == null
            || nationType.isIndian() == (getPlayerType() == PlayerType.NATIVE)) return;
        if (nationType.isIndian()) {
            changePlayerType(PlayerType.NATIVE);
            setMotherCountry(null);
            if (monarch != null) { monarch.dispose(); monarch = null; }
            if (europe != null) { europe.dispose(); europe = null; }
            highSeas = null;
            immigration = 0;
            gold = 0;
        } else {
            changePlayerType(PlayerType.COLONIAL);
            europe = new ServerEurope(getGame(), this);
            initializeHighSeas();
            monarch = new Monarch(getGame(), this);
            immigration = getSpecification().getInteger(GameOptions.PLAYER_IMMIGRATION_BONUS);
            gold = 0;
        }
        market = new Market(getGame(), this);
    }

    /** Apply the nation's starting government, also when changing nation in the lobby. */
    public void initializeStartingGovernment() {
        if (!isEuropean() || isREF() || isUnknownEnemy()) return;
        if (isIndependentAtStart()) {
            changePlayerType(PlayerType.INDEPENDENT);
            setMotherCountry(null);
            if (monarch != null) { monarch.dispose(); monarch = null; }
            if (europe == null) europe = new ServerEurope(getGame(), this);
            if (highSeas == null) initializeHighSeas();
            highSeas.addDestination(europe);
            immigration = 0;
            tax = 0;
        } else if (getPlayerType() == PlayerType.INDEPENDENT && getGame().getMap() == null) {
            // A player can switch back to a normal colonial nation before launch.
            changePlayerType(PlayerType.COLONIAL);
            removeAbilities(Ability.INDEPENDENCE_DECLARED);
            removeAbilities(Ability.INDEPENDENT_NATION);
            if (europe == null) europe = new ServerEurope(getGame(), this);
            initializeHighSeas();
            if (monarch == null) monarch = new Monarch(getGame(), this);
            immigration = getSpecification().getInteger(GameOptions.PLAYER_IMMIGRATION_BONUS);
        }
    }

    /** A world-market harbour survives an empty fleet and is restored in old independent saves. */
    public void ensureWorldMarket(Random random) {
        if (!hasWorldMarket()) return;
        if (europe == null) europe = new ServerEurope(getGame(), this);
        if (highSeas == null) initializeHighSeas();
        highSeas.addDestination(europe);
        if (getGame().getMap() != null) highSeas.addDestination(getGame().getMap());
        if (europe.getExpandedRecruitables(false).isEmpty())
            ((ServerEurope)europe).initializeMigration(random);
    }


    // Fully implement Connection routines and use them for comms

    /**
     * {@inheritDoc}
     */
    @Override
    public final Connection getConnection() {
        return this.connection;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final void setConnection(Connection connection) {
        this.connection = connection;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean send(ChangeSet cs) {
        if (!isConnected()) return false;
        try {
            this.connection.request(cs.build(this));
        } catch (FreeColException|IOException|XMLStreamException ex) {
            logger.log(Level.WARNING, "send fail", ex);
            return false;
        }
        return true;
    }


    // Extra server side routines
    
    /**
     * Update the current father.
     *
     * @param ff The {@code FoundingFather} to recruit.
     */
    public void updateCurrentFather(FoundingFather ff) {
        setCurrentFather(ff);
        clearOfferedFathers();
        if (ff != null) {
            logger.finest(getId() + " is recruiting " + ff.getId()
                + " in " + getGame().getTurn());
        }
    }

    /**
     * Get a new trade route.
     *
     * @return The new {@code TradeRoute}.
     */
    public TradeRoute newTradeRoute() {
        TradeRoute route = new TradeRoute(getGame(), getNameForTradeRoute(),
                                          this);
        addTradeRoute(route);
        return route;
    }

    /**
     * Accumulate extra trades.
     *
     * @param ag The {@code AbstractGoods} describing the sale.
     */
    public void addExtraTrade(AbstractGoods ag) {
        extraTrades.add(ag);
    }

    /**
     * Flush the extra trades.
     *
     * @param random A pseudo-random number source.
     */
    public void flushExtraTrades(Random random) {
        while (!extraTrades.isEmpty()) {
            AbstractGoods ag = extraTrades.remove(0);
            propagateToEuropeanMarkets(ag.getType(), ag.getAmount(), random);
        }
    }

    /**
     * Performs initial randomizations for this player.
     *
     * @param random A pseudo-random number source.
     */
    public void randomizeGame(Random random) {
        if (!isEuropean() || isREF() || isUnknownEnemy()) return;
        final Specification spec = getGame().getSpecification();

        // Set initial immigration target
        int i0 = spec.getInteger(GameOptions.INITIAL_IMMIGRATION);
        immigrationRequired = (int)apply((float)i0, null,
            Modifier.RELIGIOUS_UNREST_BONUS);

        // Add initial gold
        modifyGold(Math.addExact(getNation().getStartingGold(), spec.getInteger(GameOptions.STARTING_MONEY)));

        // Choose starting immigrants
        if (getEurope() != null) ((ServerEurope)getEurope()).initializeMigration(random);

        // Randomize the initial market prices
        Market market = getMarket();
        StringBuilder sb = new StringBuilder();
        boolean changed = false;
        for (GoodsType type : spec.getGoodsTypeList()) {
            String prefix = "model.option."
                + type.getSuffix("model.goods.");
            // these options are not available for all goods types
            if (spec.hasOption(prefix + ".minimumPrice", IntegerOption.class)
                && spec.hasOption(prefix + ".maximumPrice",
                                  IntegerOption.class)) {
                int min = spec.getInteger(prefix + ".minimumPrice");
                int max = spec.getInteger(prefix + ".maximumPrice");
                if (max < min) { // User error
                    int bad = min;
                    min = max;
                    max = bad;
                } else if (max == min) continue;
                int add = randomInt(logger, type.getId() + " initial price",
                                    random, max - min);
                if (add > 0) {
                    market.setInitialPrice(type, min + add);
                    market.update(type);
                    market.flushPriceChange(type);
                    sb.append(", ").append(type.getId())
                        .append(" -> ").append(min + add);
                    changed = true;
                }
            }
        }
        if (changed) {
            logger.finest("randomizeGame(" + getId() + ") initial prices: "
                + sb.toString().substring(2));
        }
    }

    /**
     * Checks if this player has died.
     *
     * @return The appropriate {@code DeadCheck} value.
     */
    public DeadCheck checkForDeath() {
        // Quickly ensure the unknown enemy is immortal.
        if (isUnknownEnemy()) return DeadCheck.IS_ALIVE;

        // An expedition can surrender while its sovereign continues to exist.
        if (isREF() && checkForREFDefeat()) return DeadCheck.IS_DEFEATED;
        if (survivesWithoutMapUnits()) return DeadCheck.IS_ALIVE;

        final Specification spec = getGame().getSpecification();
        /*
         * Die if: (isNative && (no colonies or units))
         *      || ((rebel or independent) && !(has coastal colony))
         *      || (isREF && !(rebel nation left) && (all units in Europe))
         *      || ((no units in New World)
         *         && ((year > 1600) || (cannot get a unit from Europe)))
         */
        switch (getPlayerType()) {
        case NATIVE: // Native players survive while they have units
            return (getUnitCount() == 0) ? DeadCheck.IS_DEAD
                : DeadCheck.IS_ALIVE;

        case COLONIAL: // Handle the hard case below
            break;

        case INDEPENDENT:
            if (hasWorldMarket() && getEurope() != null) break;
            // Fall through
        case REBEL:
            // Post-declaration European player needs a coastal colony
            // and can not hope for resupply from Europe.
            return (getNumberOfPorts() > 0) ? DeadCheck.IS_ALIVE
                : DeadCheck.IS_DEAD;

        case ROYAL:
            return DeadCheck.IS_ALIVE;

        default:
            throw new RuntimeException("Bogus player type: "
                + getPlayerType());
        }

        // Quick check for a colony.  Do not log, this is the common case.
        if (any(getColonies())) return DeadCheck.IS_ALIVE;

        // Do not kill the observing player during a debug run.
        if (!isAI() && FreeColDebugger.getDebugRunTurns() >= 0)
            return DeadCheck.IS_ALIVE;

        // Traverse player units, look for valid carriers, colonists,
        // carriers with units, carriers with goods.
        boolean hasCarrier = false, hasColonist = false, hasEmbarked = false,
            hasGoods = false;
        for (Unit unit : getUnitSet()) {
            if (unit.isCarrier()) {
                if (unit.hasGoodsCargo()) hasGoods = true;
                hasCarrier = true;
                continue;
            }

            // Must be able to found new colony or capture units
            if (!unit.isColonist() && !unit.isOffensiveUnit()) continue;
            hasColonist = true;

            // Verify if unit is in new world, or on a carrier in new world
            Unit carrier;
            if ((carrier = unit.getCarrier()) != null) {
                if (carrier.hasTile()) {
                    logger.info(getName() + " alive, unit " + unit.getId()
                        + " (embarked) on map.");
                    return DeadCheck.IS_ALIVE;
                }
                hasEmbarked = true;
            }
            if (unit.hasTile() && !unit.isInMission()) {
                logger.info(getName() + " alive, unit " + unit.getId()
                    + " on map.");
                return DeadCheck.IS_ALIVE;
            }
        }
        // The player does not have any valid units or settlements on the map.

        int mandatory = spec.getInteger(GameOptions.MANDATORY_COLONY_YEAR);
        if (getGame().getTurn().getYear() >= mandatory) {
            // After the season cutover year there must be a presence
            // in the New World.
            logger.info(getName() + " dead, no presence >= " + mandatory);
            return DeadCheck.IS_DEAD;
        }

        // No problems, unit available on carrier but off map, or goods
        // available to be sold.
        if (hasEmbarked) {
            logger.info(getName() + " alive, has embarked unit.");
            return DeadCheck.IS_ALIVE;
        } else if (hasGoods) {
            logger.info(getName() + " alive, has cargo.");
            return DeadCheck.IS_ALIVE;
        }

        // It is necessary to still have a carrier.
        final Europe europe = getEurope();
        final ToIntFunction<UnitType> unitPricer = ut -> {
            int p = europe.getUnitPrice(ut);
            return (p == UNDEFINED) ? Integer.MAX_VALUE : p;
        };
        int goldNeeded = 0;
        if (!hasCarrier) {
            int price = (europe == null) ? Integer.MAX_VALUE
                : min(spec.getUnitTypesWithAbility(Ability.NAVAL_UNIT),
                      unitPricer);
            if (price == Integer.MAX_VALUE || !checkGold(price)) {
                logger.info(getName() + " dead, can not buy carrier.");
                return DeadCheck.IS_DEAD;
            }
            goldNeeded += price;
        }

        // A colonist is required.
        if (hasColonist) {
            logger.info(getName() + " alive, has waiting colonist.");
            return DeadCheck.IS_ALIVE;
        } else if (europe == null) {
            logger.info(getName() + " dead, can not recruit.");
            return DeadCheck.IS_DEAD;
        }
        int price = Math.min(europe.getCurrentRecruitPrice(),
                             min(spec.getUnitTypesWithAbility(Ability.FOUND_COLONY),
                                 unitPricer));
        goldNeeded += price;
        if (checkGold(goldNeeded)) {
            logger.info(getName() + " alive, can buy colonist.");
            return DeadCheck.IS_ALIVE;
        }

        // Col1 auto-recruits a unit in Europe if you run out before
        // the cutover year.
        logger.info(getName() + " survives by autorecruit.");
        return hasWorldMarket() ? DeadCheck.IS_DEAD : DeadCheck.IS_AUTORECRUIT;
    }

    /**
     * Check if a REF player has been defeated and should surrender.
     *
     * @return True if this REF player has been defeated.
     */
    private boolean checkForREFDefeat() {
        if (!isREF()) return false;

        // No one to fight?  Either the rebels are dead, or the REF
        // was already defeated and the rebels are independent.
        // Either way, it does not need to surrender.
        if (getRebels().isEmpty()) return false;

        // Not defeated if holding settlements.
        if (hasSettlements()) return false;

        int naval = 0;
        int land = 0, landOnMap = 0;
        for (Unit u : getUnitSet()) {
            if (u.isNaval()) naval++; else {
                land++;
                if (u.isOnTile()) landOnMap++;
            }
        }

        // The REF is arrogant and overestimates its strength by a fudge factor
        final double refLandPower = 1.5 * calculateStrength(false);
        // Do not surrender if there is a rebel whose land army seems weaker
        for (Player r : getRebels()) {
            double rebelLandPower = r.calculateStrength(false);
            if (rebelLandPower < refLandPower) return false;
            logger.fine("REF in trouble wrt " + r.getName() + " ("
                + refLandPower + " <= " + rebelLandPower + ")");
        }

        // OK, the situation is poor, but the REF hangs on if it has
        // a minimal number of land and naval units
        final int landREFUnitsRequired = 7; // FIXME: magic number
        if (land < landREFUnitsRequired) {
            logger.info("REF surrenders due to land army collapse ("
                + land + " < " + landREFUnitsRequired + ")");
            return true;
        }
        final int navalREFUnitsRequired = 2; // FIXME: magic number
        if (naval < navalREFUnitsRequired) {
            logger.info("REF surrenders due to lack of naval support ("
                + naval + " < " + navalREFUnitsRequired + ")");
            return true;
        }
        return false;
    }

    /**
     * Kill off a player and clear out its remains.
     *
     * +vis: Albeit killing the player makes visibility changes moot.
     * +til: Fixes the appearance changes too.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    void csKill(ChangeSet cs) {
        final Game game = getGame();

        setDead(true);
        cs.addPartial(See.all(), this, "dead", Boolean.TRUE.toString());
        cs.add(See.all(), new SetDeadMessage(this));

        // Clean up missions and remove tension/alarm/stance.
        for (Player other : game.getLivePlayerList(this)) {
            if (isEuropean() && other.isIndian()) {
                for (IndianSettlement is : other.getIndianSettlementList()) {
                    ServerIndianSettlement sis = (ServerIndianSettlement)is;
                    if (is.hasMissionary(this)) sis.csKillMissionary(null, cs);
                    is.getTile().cacheUnseen();//+til
                    sis.removeAlarm(this);//-til
                }
                other.removeTension(this);
            }
            if (other.setTradeAgreement(this, false)) {
                cs.addPartial(See.only(other), other,
                    "tradeAgreements", other.getTradeAgreements());
            }
            if (other.setBorderAgreement(this, false)) {
                cs.addPartial(See.only(other), other,
                    "borderAgreements", other.getBorderAgreements());
            }
            other.setStance(this, null);
        }

        // All other units must disappear
        Set<Tile> tiles = new HashSet<>(64);
        for (FreeColGameObject fcgo : game.getFreeColGameObjectList()) {
            if (fcgo instanceof Unit) {
                Unit u = (Unit)fcgo;
                if (u.hasTile() && !this.owns(u)) {
                    Tile t = u.getTile();
                    cs.addRemove(See.only(this), t, u);
                    tiles.add(t);
                }
            }
        }
        cs.add(See.only(this), tiles);

        // Remove settlements.  Update formerly owned tiles.
        List<Settlement> settlements = getSettlementList();
        while (!settlements.isEmpty()) {
            csDisposeSettlement(settlements.remove(0), cs);
        }

        // Clean up remaining tile ownerships
        tiles.clear();
        tiles.addAll(game.getMap().getTileList(matchKeyEquals(this, Tile::getOwner)));
        for (Tile t : tiles) {
            t.cacheUnseen();//+til
            t.changeOwnership(null, null);//-til
        }

        // Remove units
        for (Unit u : getUnitSet()) {
            if (u.hasTile()) tiles.add(u.getTile());
            ((ServerUnit)u).csRemove(See.perhaps().always(this),
                                     u.getLocation(), cs);//-vis(this)
        }
        cs.add(See.perhaps().always(this), tiles);

        // Remove European stuff
        if (market != null) {
            market.dispose();
            market = null;
        }
        if (monarch != null) {
            monarch.dispose();
            monarch = null;
        }
        if (europe != null) {
            europe.dispose();
            europe = null;
        }
        currentFather = null;
        if (foundingFathers != null) foundingFathers.clear();
        if (offeredFathers != null) offeredFathers.clear();
        // FIXME: stance and tension?
        if (tradeRoutes != null) tradeRoutes.clear();
        // Retaining model messages for now
        // Retaining history for now
        if (lastSales != null) lastSales = null;
        featureContainer.clear();

        invalidateCanSeeTiles();//+vis(this)
    }

    /**
     * Withdraw a player from the new world.
     *
     * Called from the standard endTurn processing when a player is found
     * to have died, and from the Spanish Succession routine.
     *
     * @param mm A {@code ModelMessage} explaining why the player is leaving,
     *     or null if the standard death message should be used.
     * @param he A corresponding {@code HistoryEvent}, or null if the standard
     *     death message should be used.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csWithdraw(ChangeSet cs, ModelMessage mm, HistoryEvent he) {
        final Game game = getGame();
        if (mm == null) {
            final String key = (isEuropean())
                ? "model.player.dead.european"
                : "model.player.dead.native";
            mm = new ModelMessage(MessageType.FOREIGN_DIPLOMACY, key, this)
                .addStringTemplate("%nation%", getNationLabel());
        }
        if (he == null) {
            he = new HistoryEvent(game.getTurn(), HistoryEvent.HistoryEventType.NATION_DESTROYED, null)
                .addStringTemplate("%nation%", getNationLabel());
        }
        cs.addGlobalMessage(game, null, mm);
        cs.addGlobalHistory(game, he);
        csKill(cs);//+vis,+til
    }


    public int getRemainingEmigrants() {
        return remainingEmigrants;
    }

    public void setRemainingEmigrants(int emigrants) {
        remainingEmigrants = emigrants;
    }

    /**
     * Checks whether the current founding father has been recruited.
     *
     * @return The new founding father, or null if none available or ready.
     */
    private FoundingFather checkFoundingFather() {
        FoundingFather father = null;
        if (currentFather != null) {
            int extraLiberty = getRemainingFoundingFatherCost();
            if (extraLiberty <= 0) {
                boolean overflow = getSpecification()
                    .getBoolean(GameOptions.SAVE_PRODUCTION_OVERFLOW);
                setLiberty((overflow) ? -extraLiberty : 0);
                father = currentFather;
                currentFather = null;
            }
        }
        return father;
    }

    /**
     * Checks whether to start recruiting a founding father.
     *
     * @return True if a new father should be chosen.
     */
    public boolean canRecruitFoundingFather() {
        Specification spec = getGame().getSpecification();
        switch (getPlayerType()) {
        case COLONIAL:
            break;
        case REBEL: case INDEPENDENT:
            if (!spec.getBoolean(GameOptions.CONTINUE_FOUNDING_FATHER_RECRUITMENT)) return false;
            break;
        default:
            return false;
        }
        return currentFather == null
            && hasSettlements()
            && getFatherCount() < spec.getFoundingFathers().size()
            && canHaveFoundingFathers();
    }

    /**
     * Build a list of random FoundingFathers, one per type.
     * Do not include any the player has or are not available.
     *
     * @param random A pseudo-random number source.
     * @return A list of FoundingFathers.
     */
    private List<FoundingFather> getRandomFoundingFathers(Random random) {
        // Build weighted random choice for each father type
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        final int age = game.getAge();
        EnumMap<FoundingFatherType, List<RandomChoice<FoundingFather>>> choices
            = new EnumMap<>(FoundingFatherType.class);
        for (FoundingFather father : transform(spec.getFoundingFathers(),
                ff -> !hasFather(ff) && ff.isAvailableTo(this))) {
            FoundingFatherType type = father.getType();
            List<RandomChoice<FoundingFather>> rc = choices.get(type);
            if (rc == null) rc = new ArrayList<>();
            int weight = father.getWeight(age);
            rc.add(new RandomChoice<>(father, weight));
            choices.put(father.getType(), rc);
        }

        // Select one from each father type
        final Function<FoundingFatherType, FoundingFather> mapper = ft -> {
            List<RandomChoice<FoundingFather>> rc = choices.get(ft);
            return (rc == null) ? null
                : RandomChoice.getWeightedRandom(logger,
                    "Choose founding father", rc, random);
        };
        List<FoundingFather> fathers = transform(FoundingFatherType.values(),
            alwaysTrue(), mapper, toListNoNulls());
        LogBuilder lb = new LogBuilder(64);
        lb.add("Random fathers for ", getDebugName(), ":");
        for (FoundingFather f : fathers) lb.add(" ", f.getSuffix());
        lb.log(logger, Level.INFO);
        return fathers;
    }

    /**
     * Add a HistoryEvent to this player.
     *
     * @param event The {@code HistoryEvent} to add.
     */
    @Override
    public void addHistory(HistoryEvent event) {
        history.add(event);
    }

    /**
     * Update the current score for this player.
     *
     * Known incompatibility with the Col1 manual:
     * ``In addition, you get one point per liberty bell produced
     *   after foreign intervention''
     * However you are already getting a point per liberty bell
     * produced, so this implies you get no further liberty after
     * declaring independence!?, but it can then start again if the
     * foreign intervention happens (penalizing players who quickly
     * thrash the REF:-S).  Whatever this really means, it is
     * incompatible with our extensions to allow playing on (and
     * defeating other Europeans), so for now at least just leave the
     * simple liberty==score rule in place.
     *
     * @return True if the player score changed.
     */
    private boolean updateScore() {
        int oldScore = this.score;
        this.score = sum(getUnits(), Unit::getScoreValue)
            + sum(getColonies(), Colony::getLiberty)
            + SCORE_FOUNDING_FATHER * count(getFoundingFathers());
        int gold = getGold();
        if (gold != GOLD_NOT_ACCOUNTED) {
            this.score += (int)Math.floor(SCORE_GOLD * gold);
        }
        
        int bonus = 0;
        for (HistoryEvent h : transform(getHistory(),
                matchKeyEquals(getId(), HistoryEvent::getPlayerId))) {
            switch (h.getEventType()) {
            case INDEPENDENCE:
                switch (h.getScore()) {
                case 0: bonus = SCORE_INDEPENDENCE_BONUS_FIRST; break;
                case 1: bonus = SCORE_INDEPENDENCE_BONUS_SECOND; break;
                case 2: bonus = SCORE_INDEPENDENCE_BONUS_THIRD; break;
                default: bonus = 0; break;
                }
                break;
            default:
                this.score += h.getScore();
                break;
            }
        }
        this.score += (this.score * bonus) / 100;

        return this.score != oldScore;
    }

    /**
     * Checks if this {@code Player} has explored the given
     * {@code Tile}.
     *
     * @param tile The {@code Tile}.
     * @return <i>true</i> if the {@code Tile} has been explored and
     *         <i>false</i> otherwise.
     */
    @Override
    public boolean hasExplored(Tile tile) {
        return tile.isExploredBy(this);
    }

    /**
     * Sets the given tile to be explored by this player and updates
     * the player's information about the tile.
     *
     * +til: Exploring the tile also updates the pet.
     *
     * @param tile The {@code Tile} to explore.
     * @return True if the tile is newly explored by this action.
     */
    public boolean exploreTile(Tile tile) {
        boolean ret = !hasExplored(tile);
        if (ret) tile.setExplored(this, true);
        return ret;
    }

    /**
     * Sets the tiles within the given {@code Unit}'s line of
     * sight to be explored by this player.
     *
     * @param tiles A list of {@code Tile}s.
     * @return A list of newly explored {@code Tile}s.
     * @see #hasExplored
     */
    public Set<Tile> exploreTiles(Collection<? extends Tile> tiles) {
        return transform(tiles, t -> exploreTile(t), Function.<Tile>identity(),
                         Collectors.toSet());
    }

    /**
     * Sets the tiles visible to a given settlement to be explored by
     * this player and updates the player's information about the
     * tiles.  Note that the player does not necessarily own the settlement
     * (e.g. missionary at native settlement).
     *
     * @param settlement The {@code Settlement} that is exploring.
     * @return A list of newly explored {@code Tile}s.
     */
    public Set<Tile> exploreForSettlement(Settlement settlement) {
        Set<Tile> tiles = new HashSet<>(settlement.getOwnedTiles());
        tiles.addAll(settlement.getVisibleTileSet());
        tiles.remove(settlement.getTile());
        return exploreTiles(tiles);
    }

    /**
     * This player starts to see what a foreign settlement sees.  Tiles
     * that were explored long ago need an update just as the new ones.
     *
     * -vis(this)
     *
     * @param settlement The {@code Settlement} to watch.
     * @return A set of {@code Tile}s to update.
     */
    public Set<Tile> watchSettlement(Settlement settlement) {
        final Set<Tile> tiles = exploreForSettlement(settlement);
        for (Tile t : settlement.getVisibleTileSet()) {
            t.seeTile(this);
            tiles.add(t);
        }
        return tiles;
    }

    /**
     * Sets the tiles within the given {@code Unit}'s line of
     * sight to be explored by this player.
     *
     * @param unit The {@code Unit}.
     * @return A list of newly explored {@code Tile}s.
     * @see #hasExplored
     */
    public Set<Tile> exploreForUnit(Unit unit) {
        return (unit == null || !unit.isOnTile()
            || getGame() == null || getGame().getMap() == null)
            ? Collections.<Tile>emptySet()
            : exploreTiles(unit.getVisibleTileSet());
    }

    /**
     * Makes the entire map visible or invisible.
     *
     * @param reveal If true, reveal the map, if false, hide it.
     * @return A list of tiles whose visibility changed.
     */
    public Set<Tile> exploreMap(final boolean reveal) {
        Set<Tile> tiles = getGame().getMap()
            .getTileSet(t -> this.hasExplored(t) != reveal);
        for (Tile t : tiles) {
            t.setExplored(this, reveal);//-vis(this)
        }
        invalidateCanSeeTiles();//+vis(this)
        if (!reveal) {
            for (Settlement s : getSettlementList()) exploreForSettlement(s);
            for (Unit u : getUnitSet()) exploreForUnit(u);
        }
        return tiles;
    }

    /**
     * Given a tile and new radius of visibility, explore unexplored tiles
     * and return those plus the previously invisible tiles.
     *
     * @param center The center {@code Tile} to explore from.
     * @param radius A radius to explore to.
     * @return A set of newly explored or currently invisible {@code Tile}s.
     */
    public Set<Tile> collectNewTiles(Tile center, int radius) {
        return collectNewTiles(center.getSurroundingTiles(0, radius));
    }

    /**
     * Given a tile and new radius of visibility, explore unexplored tiles
     * and return those plus the previously invisible tiles.
     *
     * @param collection A {@code Collection} of tiles to check.
     * @return A set of newly explored or currently invisible {@code Tile}s.
     */
    public Set<Tile> collectNewTiles(Collection<Tile> collection) {
        return (collection == null) ? Collections.<Tile>emptySet()
            : collectNewTiles(collection.stream());
    }

    /**
     * Given a stream of tiles, explore unexplored tiles and return those
     * plus the previously invisible tiles.
     *
     * @param tiles A stream of {@code Tile}s to check.
     * @return A set of newly explored or currently invisible {@code Tile}s.
     */
    public Set<Tile> collectNewTiles(Stream<Tile> tiles) {
        return transform(tiles, t -> exploreTile(t) || !canSee(t),
                         Function.<Tile>identity(), Collectors.toSet());
    }
        
    /**
     * Try to reassign the ownership of a collection of tiles,
     * preferring this player.
     *
     * Do it in two passes so the first successful claim does not give
     * a large advantage.
     *
     * @param tiles The collection of {@code Tile}s to reassign.
     * @param avoid An optional {@code Settlement} to consider last
     *     when making claims.
     */
    public void reassignTiles(Collection<Tile> tiles, Settlement avoid) {
        HashMap<Settlement, Integer> votes = new HashMap<>();
        HashMap<Tile, Settlement> claims = new HashMap<>();
        Settlement claimant;
        for (Tile tile : tiles) {
            final Player occupier = (tile.getFirstUnit() == null) ? null
                : tile.getFirstUnit().getOwner();
            claims.put(tile, null);
            votes.clear();
            for (Tile t : tile.getSurroundingTiles(1)) {
                claimant = t.getOwningSettlement();
                if (claimant != null
                    // BR#3375773 found a case where tiles were
                    // still owned by a settlement that had been
                    // previously destroyed.  These should be gone, but...
                    && !claimant.isDisposed()
                    && claimant.getOwner() != null
                    && claimant.getOwner().canOwnTile(tile)
                    // If there is an occupying unit, only its owner may vote
                    && (occupier == null || claimant.getOwner() == occupier)
                    // Claim must be within radius
                    && (claimant.getTile().getDistanceTo(tile)
                        <= claimant.getRadius())) {
                    // Weight claimant settlements:
                    //   settlements owned by the same player
                    //     > settlements owned by same type of player
                    //     > other settlements
                    int value = (claimant.getOwner() == this) ? 3
                        : (claimant.getOwner().isEuropean()
                            == this.isEuropean()) ? 2
                        : 1;
                    if (votes.get(claimant) != null) {
                        value += votes.get(claimant);
                    }
                    votes.put(claimant, value);
                }
            }
            boolean lastResort = false;
            int bestValue = 0;
            claimant = null;
            for (Entry<Settlement, Integer> entry : votes.entrySet()) {
                if (avoid == entry.getKey()) {
                    lastResort = true;
                    continue;
                }
                int value = entry.getValue();
                if (bestValue < value) {
                    bestValue = value;
                    claimant = entry.getKey();
                }
            }
            if (claimant == null && lastResort) claimant = avoid;
            claims.put(tile, claimant);
        }
        for (Entry<Tile, Settlement> e : claims.entrySet()) {
            Tile t = e.getKey();
            claimant = e.getValue();
            Player newOwner = (claimant == null) ? null : claimant.getOwner();
            t.changeOwnership(newOwner, claimant);//-til
        }
    }

    /**
     * Create units from a list of abstract units.  Only used by
     * Europeans at present.
     *
     * -vis: Visibility issues depending on location.
     * -til: Tile appearance issue if created in a colony (not ATM)
     *
     * @param abstractUnits The list of {@code AbstractUnit}s to
     *     create.
     * @param location The {@code Location} where the units will
     *     be created.
     * @param random A pseudo-random number source.
     * @return A list of units created.
     */
    public List<Unit> createUnits(List<AbstractUnit> abstractUnits,
                                  Location location, Random random) {
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        List<Unit> units = new ArrayList<>();
        LogBuilder lb = new LogBuilder(32);
        lb.add("createUnits for ", this, " at ", location);
        for (AbstractUnit au : abstractUnits) {
            UnitType type = au.getType(spec);
            Role role = au.getRole(spec);
            if (!type.isAvailableTo(this)) {
                lb.add(" ignoring type-unavailable ", au);
                continue;
            }
            if (!role.isAvailableTo(this, type)) {
                lb.add(" ignoring role-unavailable ", au);
                continue;
            }
            for (int i = 0; i < au.getNumber(); i++) {
                ServerUnit su = new ServerUnit(game, location, this, type,
                                               role);//-vis(this)
                su.setName(this.getNameForUnit(type, random));
                units.add(su);
                lb.add(' ', su);
            }
        }
        lb.log(logger, Level.FINEST);
        return units;
    }

    /**
     * Embark the land units.  For all land units, find a naval unit
     * to carry it.  Fill greedily, so as if there is excess naval
     * capacity then the naval units at the end of the list will tend
     * to be empty or very lightly filled, allowing them to defend the
     * whole fleet at full strength.  Returns a list of units that
     * could not be placed on ships.
     *
     * -vis: Has visibility implications depending on the initial
     * location of the loaded units.  Usually ATM this is Europe which
     * is safe, but beware.
     * -til: Safe while in Europe though.
     *
     * @param landUnits A list of land units to put on ships.
     * @param navalUnits A list of ships to put land units on.
     * @param random An optional pseudo-random number source.
     * @return a list of units left over
     */
    public List<Unit> loadShips(List<Unit> landUnits,
                                List<Unit> navalUnits,
                                Random random) {
        List<Unit> leftOver = new ArrayList<>();
        if (random != null) {
            randomShuffle(logger, "Naval load", navalUnits, random);
            randomShuffle(logger, "Land load", landUnits, random);
        }
        LogBuilder lb = new LogBuilder(256);
        lb.add("Load ", navalUnits.size(), " ships with ", landUnits.size(),
            " land units: ");
        for (Unit unit : landUnits) {
            Unit carrier = find(navalUnits, u -> u.canAdd(unit));
            if (carrier != null) {
                unit.setLocation(carrier);//-vis(owner)
                lb.add(unit, " -> ", carrier, ", ");
            } else {
                leftOver.add(unit);
            }
        }
        if (leftOver.isEmpty()) {
            lb.add("no leftovers.");
        } else {
            lb.add("leftover");
            for (Unit u: leftOver) lb.add(" ", u);
            lb.add(".");
        }
        lb.log(logger, Level.FINEST);
        return leftOver;
    }

    /**
     * Flush any market price changes.
     *
     * @param cs A {@code ChangeSet} to update.
     * @return True if the market has changed.
     */
    public boolean csFlushMarket(ChangeSet cs) {
        Market market = getMarket();
        if (market == null) return false;
        final Specification spec = getSpecification();
        boolean ret = false;
        StringBuilder sb = new StringBuilder(32);
        sb.append("Flush market for ").append(getId()).append(':');
        for (GoodsType goodsType : transform(spec.getGoodsTypeList(),
                                             gt -> csFlushMarket(gt, cs))) {
            sb.append(' ').append(goodsType.getId());
            ret = true;
        }
        if (ret) logger.finest(sb.toString());
        return ret;
    }

    /**
     * Flush any market price changes for a specified goods type.
     *
     * @param type The {@code GoodsType} to check.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the market price had changed.
     */
    public boolean csFlushMarket(GoodsType type, ChangeSet cs) {
        final Market market = getMarket();
        boolean ret = market.hasPriceChanged(type);
        if (ret) {
            // This type of goods has changed price, so we will update
            // the market and send a message as well.
            cs.addMessage(this,
                          market.makePriceChangeMessage(type));
            market.flushPriceChange(type);
            cs.add(See.only(this), market.getMarketData(type));
        }
        return ret;
    }

    /**
     * Buy goods in Europe.
     *
     * @param random A pseudo-random number source.
     * @param container The {@code GoodsContainer} to carry the goods.
     * @param type The {@code GoodsType} to buy.
     * @param amount The amount of goods to buy.
     * @return The amount actually removed from the market, or
     *     negative on failure.
     */
    public int buyInEurope(Random random, GoodsContainer container,
                           GoodsType type, int amount) {
        final Market market = getMarket();
        int marketAmount = 0;
        while (amount > 0) {
            // Always break up into chunks, so the price can adjust
            // dynamically during large transactions, avoiding
            // exploitable market manipulation.
            int a = (amount <= GoodsContainer.CARGO_SIZE) ? amount
                : GoodsContainer.CARGO_SIZE;
            int price = market.getBidPrice(type, a);
            if (!checkGold(price)) {
                if (marketAmount == 0) return -1;
                break;
            }
            modifyGold(-price);
            market.modifySales(type, -a);
            if (container != null) container.addGoods(type, a);
            market.modifyIncomeBeforeTaxes(type, -price);
            market.modifyIncomeAfterTaxes(type, -price);
            int ma = (int)apply((float)a, getGame().getTurn(),
                                Modifier.TRADE_BONUS, type);
            market.addGoodsToMarket(type, -ma);
            marketAmount += ma;
            propagateToEuropeanMarkets(type, -a, random);
            amount -= a;
        }
        return marketAmount;
    }

    /**
     * Sell goods in Europe.
     *
     * @param random A pseudo-random number source.
     * @param container An optional {@code GoodsContainer}
     *     carrying the goods.
     * @param type The {@code GoodsType} to sell.
     * @param amount The amount of goods to sell.
     * @return The amount actually added to the market, or negative on failure.
     */
    public int sellInEurope(Random random, GoodsContainer container,
                            GoodsType type, int amount) {
        final Market market = getMarket();
        final int tax = getTax();
        int marketAmount = 0;
        while (amount > 0) {
            // Always break up into chunks, so the price can adjust
            // dynamically during large transactions, avoiding
            // exploitable market manipulation.
            int a = (amount <= GoodsContainer.CARGO_SIZE) ? amount
                : GoodsContainer.CARGO_SIZE;
            int incomeBeforeTaxes = market.getSalePrice(type, a);
            int incomeAfterTaxes = ((100 - tax) * incomeBeforeTaxes) / 100;
            
            // The bonus helps the competitors, not the crown that sells the
            // goods of occupied colonies: its war chest would never empty.
            // Nor does a nation that won its freedom need it: it pays no
            // tax any more, and would hoard gold without end.
            if (isAI() && !isMetropole()
                && (isIndependentAtStart()
                    || getPlayerType() != PlayerType.INDEPENDENT)) {
                /*
                 * TODO: The multiplier here should be a part of the difficulty setting.
                 * 
                 * Having a multiplier for the income is a great way of doing AI
                 * cheating, since it feels natural and often not like cheating at
                 * all.
                 * 
                 * For example, the human player can still actively reduce the amount of
                 * money the AI gets by stopping cargo / capture colonies with custom houses.
                 */
                
                final int tradeProfitMultiplierCheat = getSpecification().getInteger(GameOptions.TRADE_PROFIT_MULTIPLIER_CHEAT);
                final int tradeProfitMultiplierCheatTurns = getSpecification().getInteger(GameOptions.TRADE_PROFIT_MULTIPLIER_CHEAT_TURNS);
                
                /*
                 * Linear reduction of the tradeProfitMultiplierCheat from the first year
                 * until turn number tradeProfitMultiplierCheatTurns.
                 */
                final double currentMultiplier = Math.max(1.0D,
                        tradeProfitMultiplierCheat * ((double) tradeProfitMultiplierCheatTurns - getGame().getTurn().getNumber()) / tradeProfitMultiplierCheatTurns);
                
                final int adjustedGoldAfterCheating = (int) (incomeAfterTaxes * currentMultiplier);
                modifyGold(adjustedGoldAfterCheating);
            } else {
                modifyGold(incomeAfterTaxes);
            }
            payCrown(incomeBeforeTaxes - incomeAfterTaxes);
            
            market.modifySales(type, a);
            if (container != null) container.addGoods(type, -a);
            market.modifyIncomeBeforeTaxes(type, incomeBeforeTaxes);
            market.modifyIncomeAfterTaxes(type, incomeAfterTaxes);
            int ma = (int)apply((float)a, getGame().getTurn(),
                                Modifier.TRADE_BONUS, type);
            market.addGoodsToMarket(type, ma);
            marketAmount += ma;
            propagateToEuropeanMarkets(type, a, random);
            amount -= a;
        }
        return marketAmount;
    }

    /**
     * Adds a player to the list of players for whom the stance has changed.
     *
     * @param other The {@code Player} to add.
     */
    private void addStanceChange(Player other) {
        if (!stanceDirty.contains(other)) stanceDirty.add(other);
    }

    /**
     * Modifies stance.
     *
     * @param stance The new {@code Stance}.
     * @param otherPlayer The {@code Player} wrt which the stance changes.
     * @param symmetric If true, change the otherPlayer stance as well.
     * @param cs A {@code ChangeSet} to update.
     * @return True if there was a change in stance at all.
     */
    public boolean csChangeStance(Stance stance, Player otherPlayer,
                                  boolean symmetric, ChangeSet cs) {
        return csChangeStance(stance, otherPlayer, symmetric, true, cs);
    }

    /**
     * Modifies stance.
     *
     * @param stance The new {@code Stance}.
     * @param otherPlayer The {@code Player} wrt which the stance changes.
     * @param symmetric If true, change the otherPlayer stance as well.
     * @param ownChoice If true this player chose the change itself, so
     *     going from alliance to war breaks the alliance; false when a
     *     crown decides for its colonies.
     * @param cs A {@code ChangeSet} to update.
     * @return True if there was a change in stance at all.
     */
    public boolean csChangeStance(Stance stance, Player otherPlayer,
                                  boolean symmetric, boolean ownChoice,
                                  ChangeSet cs) {
        // Sister states are always allied, loyal colonies fight the
        // crown's rebels: such stances are not open to change.
        final Stance bound = Player.boundStance(this, otherPlayer);
        if (bound != null && stance != bound) {
            logger.info("Stance " + stance + " refused between " + getName()
                + " and " + otherPlayer.getName() + ", bound to " + bound);
            return false;
        }
        boolean change = false;
        Stance old = getStance(otherPlayer);

        if (old != stance) {
            int modifier = old.getTensionModifier(stance);
            setStance(otherPlayer, stance);
            if (modifier != 0) {
                csModifyTension(otherPlayer, modifier, (modifier > 0)
                    ? NativeDeed.WAR : NativeDeed.TREATY, cs);//+til
            }
            cs.addHistory(this, new HistoryEvent(getGame().getTurn(),
                    HistoryEvent.getEventTypeFromStance(stance), otherPlayer)
                .addStringTemplate("%nation%", otherPlayer.getNationLabel()));
            logger.info("Stance modification " + getName()
                + " " + old + " -> " + stance + " wrt " + otherPlayer.getName());
            // That natives meet each other is no news
            if (old != Stance.UNCONTACTED || !isIndian()
                || !otherPlayer.isIndian()) this.addStanceChange(otherPlayer);
            if (old != Stance.UNCONTACTED) {
                cs.addMessage(otherPlayer,
                    getStanceMessage(this, stance));
            }
            cs.addStance(See.only(this), this, stance, otherPlayer);
            cs.addStance(See.only(otherPlayer), this, stance, otherPlayer);
            change = true;
            if (ownChoice && old == Stance.ALLIANCE && stance == Stance.WAR
                && Player.boundStance(this, otherPlayer) == null) {
                csBreakAlliance(otherPlayer, cs);
            }
        }
        if (symmetric && (old = otherPlayer.getStance(this)) != stance) {
            int modifier = old.getTensionModifier(stance);
            otherPlayer.setStance(this, stance);
            if (modifier != 0) {
                ((ServerPlayer)otherPlayer).csModifyTension(this, modifier,
                    (modifier > 0) ? NativeDeed.WAR : NativeDeed.TREATY, cs);//+til
            }
            cs.addHistory(otherPlayer, new HistoryEvent(getGame().getTurn(),
                    HistoryEvent.getEventTypeFromStance(stance), this)
                .addStringTemplate("%nation%", this.getNationLabel()));
            logger.info("Stance modification " + otherPlayer.getName()
                + " " + old + " -> " + stance
                + " wrt " + getName() + " (symmetric)");
            if (old != Stance.UNCONTACTED || !isIndian()
                || !otherPlayer.isIndian()) {
                ((ServerPlayer)otherPlayer).addStanceChange(this);
            }
            if (old != Stance.UNCONTACTED) {
                cs.addMessage(this, (stance == Stance.WAR)
                    // It was our choice, or that of our crown
                    ? new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                            "model.player.stance.war.ours", otherPlayer)
                        .addStringTemplate("%nation%", otherPlayer.getNationLabel())
                    : getStanceMessage(otherPlayer, stance));
            }
            cs.addStance(See.only(this), otherPlayer, stance, this);
            cs.addStance(See.only(otherPlayer), otherPlayer, stance, this);
            change = true;
        }
        if (change && stance == Stance.WAR) {
            if (isIndian()) NativeStrategy.beginWar(this, otherPlayer);
            if (otherPlayer.isIndian()) NativeStrategy.beginWar(otherPlayer, this);
        } else if (change && old == Stance.WAR) {
            if (isIndian()) NativeStrategy.endWar(this, otherPlayer);
            if (otherPlayer.isIndian()) NativeStrategy.endWar(otherPlayer, this);
        }
        // War ends a trade agreement, whoever or whatever started it.
        // A later peace does not bring it back.
        if (stance == Stance.WAR && (hasTradeAgreement(otherPlayer)
                || otherPlayer.hasTradeAgreement(this))) {
            csSetTradeAgreement((ServerPlayer)otherPlayer, false,
                "model.diplomacy.tradeAgreement.war", cs);
        }
        if (stance == Stance.WAR) {
            csSetBorderAgreement((ServerPlayer)otherPlayer, false, null, cs);
            // What the last treaty was about counts again
            if (isIndian()) NativeRelations.getGrudge(this, otherPlayer).setCovered(0);
            if (otherPlayer.isIndian()) {
                NativeRelations.getGrudge(otherPlayer, this).setCovered(0);
            }
        }

        return change;
    }

    /**
     * Make or end a trade agreement with another player, on both sides.
     *
     * @param other The other {@code ServerPlayer}.
     * @param agreed True to make it, false to end it.
     * @param key An optional message key to tell both of it, with the
     *     other nation as %nation%.
     * @param cs A {@code ChangeSet} to update.
     * @return True if something changed.
     */
    public boolean csSetTradeAgreement(ServerPlayer other, boolean agreed,
                                       String key, ChangeSet cs) {
        final boolean a = setTradeAgreement(other, agreed);
        final boolean b = other.setTradeAgreement(this, agreed);
        if (!a && !b) return false;
        cs.addPartial(See.only(this), this,
            "tradeAgreements", getTradeAgreements());
        cs.addPartial(See.only(other), other,
            "tradeAgreements", other.getTradeAgreements());
        if (key != null) {
            cs.addMessage(this, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                    key, other).addStringTemplate("%nation%", other.getNationLabel()));
            cs.addMessage(other, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                    key, this).addStringTemplate("%nation%", getNationLabel()));
        }
        logger.info("Trade agreement " + getName() + " - " + other.getName()
            + ((agreed) ? " made" : " ended"));
        return true;
    }

    /**
     * Make or end a border agreement with another player, on both sides.
     *
     * @param other The other {@code ServerPlayer}.
     * @param agreed True to make it, false to end it.
     * @param key An optional message key to tell both of it, with the
     *     other nation as %nation%.
     * @param cs A {@code ChangeSet} to update.
     * @return True if something changed.
     */
    public boolean csSetBorderAgreement(ServerPlayer other, boolean agreed,
                                        String key, ChangeSet cs) {
        final boolean a = setBorderAgreement(other, agreed);
        final boolean b = other.setBorderAgreement(this, agreed);
        if (!a && !b) return false;
        cs.addPartial(See.only(this), this,
            "borderAgreements", getBorderAgreements());
        cs.addPartial(See.only(other), other,
            "borderAgreements", other.getBorderAgreements());
        if (key != null) {
            cs.addMessage(this, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                    key, other).addStringTemplate("%nation%", other.getNationLabel()));
            cs.addMessage(other, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                    key, this).addStringTemplate("%nation%", getNationLabel()));
        }
        logger.info("Border agreement " + getName() + " - " + other.getName()
            + ((agreed) ? " made" : " ended"));
        return true;
    }

    /**
     * This player settles on, or takes, land that it promised to leave
     * alone.  The agreement is over, and natives tell each other.
     *
     * @param other The {@code Player} it was agreed with.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csBreakBorder(Player other, ChangeSet cs) {
        if (!csSetBorderAgreement((ServerPlayer)other, false, null, cs)) return;
        ((ServerPlayer)other).csModifyTension(this, Tension.BREAK_BORDER,
            NativeDeed.BORDER, cs);//+til
        if (other.isIndian()) {
            csTellNatives(other, Tension.BREAK_BORDER_WITNESS,
                          NativeDeed.BORDER, cs);
        }
        cs.addMessage(this, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.diplomacy.border.brokenByUs", other)
            .addStringTemplate("%nation%", other.getNationLabel()));
        cs.addMessage(other, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                "model.diplomacy.border.broken", this)
            .addStringTemplate("%nation%", getNationLabel()));
        logger.info("Border agreement broken by " + getName() + " with "
            + other.getName());
    }

    /**
     * The other natives that know this player and its victim hear how it
     * keeps its word.
     *
     * @param victim The {@code Player} that was let down.
     * @param amount What they hold against this player for it.
     * @param deed What it did.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csTellNatives(Player victim, int amount, NativeDeed deed,
                               ChangeSet cs) {
        for (Player q : getGame().getLiveNativePlayerList(this, victim)) {
            if (q.hasContacted(this) && q.hasContacted(victim)) {
                ((ServerPlayer)q).csModifyTension(this, amount, deed, cs);//+til
            }
        }
    }

    /**
     * Learn what another player knows of the map, as by a map handed
     * over: only of tiles this player never explored, and as the other
     * last saw them.  No sight, contact or discovery comes with it.
     *
     * @param from The {@code Player} whose map it is.
     * @param tiles The {@code Tile}s to learn of, chosen beforehand.
     * @param key The message key telling of it, with the giver as
     *     %nation% and the number of tiles as %amount%; or null.
     * @param cs A {@code ChangeSet} to update.
     * @return The number of tiles learnt of.
     */
    public int csLearnMap(Player from, java.util.Collection<Tile> tiles,
                          String key, ChangeSet cs) {
        final List<Tile> learnt = transform(tiles, t -> t.shareKnowledge(from, this));
        if (!learnt.isEmpty()) cs.add(See.only(this), learnt);
        if (key != null && !learnt.isEmpty()) {
            cs.addMessage(this, new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                    key, from, (from.isIndian()) ? from.getNation() : from)
                .addStringTemplate("%nation%", from.getNationLabel())
                .addAmount("%amount%", learnt.size()));
        }
        logger.info(getName() + " learns " + learnt.size() + " tiles from "
            + from.getName());
        return learnt.size();
    }

    /** Tell of a new stance: with natives it is the chief who speaks. */
    private static ModelMessage getStanceMessage(Player from, Stance stance) {
        final String key = stance.getStanceChangeKey();
        final ModelMessage ret = new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
            (from.isIndian()) ? key + ".native" : key, from);
        ret.addDefaultId(key);
        ret.addStringTemplate("%nation%", from.getNationLabel());
        if (from.isIndian()) {
            ret.addStringTemplate("%leader%", from.getChiefOfLabel());
        }
        return ret;
    }

    /**
     * This player broke its alliance with another by declaring war on
     * it.  The betrayed ally takes it badly, every other nation with a
     * treaty with this player trusts it a little less, and the betrayed
     * ally records it (an AI will not ally with the traitor again, nor
     * do it favours).
     *
     * @param ally The betrayed former ally.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csBreakAlliance(Player ally, ChangeSet cs) {
        final Turn turn = getGame().getTurn();
        ((ServerPlayer)ally).csModifyTension(this,
            Tension.BREAK_ALLIANCE_BETRAYED, NativeDeed.ALLIANCE, cs);//+til
        csTellNatives(ally, Tension.BREAK_ALLIANCE_WITNESS,
                      NativeDeed.ALLIANCE, cs);
        for (Player q : getGame().getLiveEuropeanPlayerList()) {
            if (q == this || q == ally || q.isMetropole()
                || Player.areSiblingStates(q, this)) continue;
            switch (q.getStance(this)) {
            case ALLIANCE: case PEACE: case CEASE_FIRE:
                ((ServerPlayer)q).csModifyTension(this,
                    Tension.BREAK_ALLIANCE_WITNESS, cs);//+til
                break;
            default:
                break;
            }
        }
        cs.addHistory(this, new HistoryEvent(turn,
                HistoryEvent.HistoryEventType.BREAK_ALLIANCE, ally)
            .addStringTemplate("%nation%", ally.getNationLabel()));
        cs.addHistory(ally, new HistoryEvent(turn,
                HistoryEvent.HistoryEventType.ALLIANCE_BROKEN, this)
            .addStringTemplate("%nation%", getNationLabel()));
        cs.addGlobalMessage(getGame(), null,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.allianceBroken", this)
                .addStringTemplate("%nation%", getNationLabel())
                .addStringTemplate("%ally%", ally.getNationLabel()));
        logger.info("Alliance broken by " + getName() + " with " + ally.getName());
    }

    /**
     * Modifies the hostility against the given player.
     *
     * +til: Handles tile modifications.
     *
     * @param player The {@code Player}.
     * @param add The amount to add to the current tension level.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csModifyTension(Player player, int add, ChangeSet cs) {
        csModifyTension(player, add, NativeDeed.OTHER, cs);
    }

    /**
     * Modifies the hostility against the given player.
     *
     * +til: Handles tile modifications.
     *
     * @param player The {@code Player}.
     * @param add The amount to add to the current tension level.
     * @param deed What it is for, natives remember that.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csModifyTension(Player player, int add, NativeDeed deed,
                                ChangeSet cs) {
        if (NativeRelations.applies(this, player)) {
            NativeRelations.csDeed(this, player, add, deed, cs);//+til
            return;
        }
        Tension.Level oldLevel = getTension(player).getLevel();
        getTension(player).modify(add);
        if (oldLevel != getTension(player).getLevel()) {
            cs.add(See.only(player), this);
        }

        // Propagate tension change as settlement alarm to all
        // settlements.
        if (isIndian()) {
            for (IndianSettlement is : transform(getIndianSettlements(),
                    i -> i.hasContacted(player))) {
                ((ServerIndianSettlement)is).csModifyAlarm(player, add, cs);//+til
            }
        }
    }

    /**
     * A road between a colony of ours and one of another European nation
     * eases our tension with that nation a little each turn, unless we
     * are at war.  It counts once for each nation, however many roads.
     * For native settlements see {@link NativeRelations}.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    private void csRoadGoodwill(ChangeSet cs) {
        for (Player p : getGame().getLiveEuropeanPlayerList(this)) {
            if (hasContacted(p) && !atWarWith(p)
                && getTension(p).getValue() > 0
                && any(getColonies(), c -> c.isLinkedToColonyOf(p))) {
                csModifyTension(p, -RoadNetwork.GOODWILL, cs);
            }
        }
    }

    /**
     * Pay upkeep on the player resources.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csPayUpkeep(Random random, ChangeSet cs) {
        final Specification spec = getSpecification();
        final Disaster bankruptcy = spec.getDisaster(Disaster.BANKRUPTCY);

        boolean changed = false;
        int upkeep = sum(getSettlements(), Settlement::getUpkeep);
        if (checkGold(upkeep)) {
            modifyGold(-upkeep);
            if (getBankrupt()) {
                setBankrupt(false);
                changed = true;
                // the only effects of a disaster that can be reversed
                // are the modifiers
                forEach(flatten(bankruptcy.getEffects(),
                                e -> e.getObject().getModifiers()),
                    m -> cs.addModifier(this, this, m, false));
                cs.addMessage(this,
                    new ModelMessage(MessageType.GOVERNMENT_EFFICIENCY,
                                     "model.player.disaster.bankruptcy.stop",
                                     this));
            }
        } else {
            modifyGold(-getGold());
            if (!getBankrupt()) {
                setBankrupt(true);
                changed = true;
                csApplyDisaster(random, null, bankruptcy, cs);
                cs.addMessage(this,
                    new ModelMessage(MessageType.GOVERNMENT_EFFICIENCY,
                                     "model.player.disaster.bankruptcy.start",
                                     this));
            }
        }
        if (upkeep > 0) {
            cs.addPartial(See.only(this), this,
                "gold", String.valueOf(this.getGold()));
        }
        if (changed) {
            cs.addPartial(See.only(this), this,
                "bankrupt", String.valueOf(this.getBankrupt()));
        }
    }

    /**
     * Check for natural disasters.
     *
     * @param random A {@code Random} number source.
     * @param cs A {@code ChangeSet} to update.
     * @param probability The percentage probability of a disaster occuring.
     */
    private void csNaturalDisasters(Random random, ChangeSet cs,
                                    int probability) {
        if (randomInt(logger, "Natural disaster", random, 100) < probability) {
            List<Colony> colonies = getColonyList();
            int size = colonies.size();
            if (size <= 0) return;
            // Randomly select a colony to start with, then generate
            // an appropriate disaster if possible, else continue with
            // the next colony, wrapping around if necessary.
            int start = randomInt(logger, "select colony", random, size);
            for (int i = 0; i < size; i++) {
                Colony colony = colonies.get((start + i) % size);
                Disaster disaster = RandomChoice.getWeightedRandom(logger,
                    "select disaster", colony.getDisasterChoices(), random);
                List<ModelMessage> messages = csApplyDisaster(random,
                    colony, disaster, cs);
                if (!messages.isEmpty()) {
                    cs.addMessage(this,
                        new ModelMessage(MessageType.DISASTERS,
                                         "model.player.disaster.strikes",
                                         colony)
                            .addName("%colony%", colony.getName())
                            .addName("%disaster%", disaster));
                    for (ModelMessage message : messages) {
                        cs.addMessage(this, message);
                    }
                    return;
                }
            }
        }
    }

    /**
     * Apply the effects of the given {@code Disaster} to the
     * given {@code Colony}, or the {@code Player} if the
     * {@code Colony} is {@code null}, and return a list of
     * appropriate {@code ModelMessage}s. Note that a disaster
     * might have no effect on a particular colony. In that case, the
     * returned list is empty.
     *
     * @param random A {@code Random} number source.
     * @param colony A {@code Colony}, or {@code null}.
     * @param disaster A {@code Disaster} value.
     * @param cs A {@code ChangeSet} to update.
     * @return A list of {@code ModelMessage}s, possibly empty.
     */
    public List<ModelMessage> csApplyDisaster(Random random, Colony colony,
                                              Disaster disaster, ChangeSet cs) {
        StringBuilder sb = new StringBuilder(64);
        sb.append("Applying ").append(disaster.getNumberOfEffects())
            .append(" effect/s of disaster ")
            .append(Messages.getName(disaster));
        if (colony != null) sb.append(" to ").append(colony.getName());
        sb.append(':');
        List<Effect> effects = new ArrayList<>();
        switch (disaster.getNumberOfEffects()) {
        case ONE:
            effects.add(RandomChoice.getWeightedRandom(logger,
                    "Get effect of disaster", disaster.getEffects(), random));
            sb.append(' ').append(Messages.getName(effects.get(0)));
            break;
        case SEVERAL:
            for (RandomChoice<Effect> effect : disaster.getEffects()) {
                if (randomInt(logger, "Get effects of disaster", random, 100)
                    < effect.getProbability()) {
                    effects.add(effect.getObject());
                    sb.append(' ').append(Messages.getName(effect.getObject()));
                }
            }
            break;
        case ALL:
            for (RandomChoice<Effect> effect : disaster.getEffects()) {
                effects.add(effect.getObject());
                sb.append(' ').append(Messages.getName(effect.getObject()));
            }
        }
        if (effects.isEmpty()) sb.append(" All avoided");
        logger.fine(sb.toString());

        boolean colonyDirty = false;
        List<ModelMessage> messages = new ArrayList<>();
        ModelMessage mm;
outer:  for (Effect effect : effects) {
            mm = null;
            if (colony == null) {
                forEach(effect.getModifiers(), modifier -> {
                        if (modifier.getDuration() > 0) {
                            Modifier timedModifier = Modifier
                                .makeTimedModifier(modifier.getId(), modifier, getGame().getTurn());
                            modifier.setModifierIndex(Modifier.DISASTER_PRODUCTION_INDEX);
                            cs.addModifier(this, this, timedModifier, true);
                        } else {
                            cs.addModifier(this, this, modifier, true);
                        }
                    });
            } else {
                if (null != effect.getId()) {
                    switch (effect.getId()) {
                    case Effect.LOSS_OF_MONEY:
                        int plunder = Math.max(1, colony.getPlunder(null, random) / 5);
                        modifyGold(-plunder);
                        cs.addPartial(See.only(this), this,
                            "gold", String.valueOf(this.getGold()));
                        mm = new ModelMessage(MessageType.DISASTERS,
                                              effect.getId(), this)
                            .addAmount("%amount%", plunder);
                        break;
                    case Effect.LOSS_OF_BUILDING:
                        Building building = getBuildingForEffect(colony, effect, random);
                        if (building != null) {
                            // Add message before damaging building
                            mm = new ModelMessage(MessageType.DISASTERS,
                                                  effect.getId(), colony)
                                .addNamed("%building%", building.getType());
                            csDamageBuilding(building, cs);
                            colonyDirty = true;
                        }
                        break;
                    case Effect.LOSS_OF_GOODS:
                        Goods goods = getRandomMember(logger, "select goods",
                            colony.getLootableGoodsList(),
                            random);
                        if (goods != null) {
                            goods.setAmount(Math.min(goods.getAmount() / 2, 50));
                            colony.removeGoods(goods);
                            mm = new ModelMessage(MessageType.DISASTERS,
                                                  effect.getId(), colony)
                                .addStringTemplate("%goods%", goods.getLabel(true));
                            colonyDirty = true;
                        }
                        break;
                    case Effect.LOSS_OF_UNIT:
                        {
                            Unit unit = getUnitForEffect(colony, effect, random);
                            if (unit != null) {
                                if (colony.getUnitCount() == 1) {
                                    messages.clear();
                                    mm = new ModelMessage(MessageType.DISASTERS,
                                        "model.player.disaster.effect.colonyDestroyed",
                                        this)
                                        .addName("%colony%", colony.getName());
                                    messages.add(mm);
                                    csDisposeSettlement(colony, cs);
                                    colonyDirty = false;
                                    break outer; // No point proceeding
                                }
                                mm = new ModelMessage(MessageType.DISASTERS,
                                                      effect.getId(), colony)
                                    .addStringTemplate("%unit%",
                                        unit.getLabel());
                                ((ServerUnit)unit).csRemove(See.only(this),
                                    null, cs);//-vis: Safe, entirely within colony
                                colonyDirty = true;
                            }
                            break;
                        }
                    case Effect.DAMAGED_UNIT:
                        {
                            Unit unit = getUnitForEffect(colony, effect, random);
                            if (unit != null && unit.isNaval()) {
                                Location repairLocation = unit.getRepairLocation();
                                if (repairLocation == null) {
                                    mm = new ModelMessage(MessageType.DISASTERS,
                                                          effect.getId(),
                                                          colony)
                                        .addStringTemplate("%unit%",
                                            unit.getLabel());
                                    csSinkShip(unit, null, cs);
                                } else {
                                    mm = new ModelMessage(MessageType.DISASTERS,
                                                          effect.getId(),
                                                          colony)
                                        .addStringTemplate("%unit%",
                                            unit.getLabel());
                                    csDamageShip(unit, repairLocation, false, cs);
                                }
                                colonyDirty = true;
                            }
                            break;
                        }
                    default:
                        mm = new ModelMessage(MessageType.DISASTERS,
                                              effect.getId(), colony);
                        forEach(effect.getModifiers(), m -> {
                                if (m.getDuration() > 0) {
                                    Modifier timedModifier = Modifier
                                        .makeTimedModifier(m.getId(), m, getGame().getTurn());
                                    timedModifier.setModifierIndex(Modifier.DISASTER_PRODUCTION_INDEX);
                                    cs.addModifier(this, colony, timedModifier, true);
                                } else {
                                    cs.addModifier(this, colony, m, true);
                                }
                            });
                        colonyDirty |= first(effect.getModifiers()) != null;
                        break;
                    }
                }
            }
            if (mm != null) messages.add(mm);
        }
        if (colonyDirty) cs.add(See.perhaps(), colony);
        return messages;
    }

    private Building getBuildingForEffect(Colony colony,
                                          @SuppressWarnings("unused") Effect effect,
                                          Random random) {
        List<Building> buildings = colony.getBurnableBuildings();
        return (buildings.isEmpty()) ? null
            : getRandomMember(logger, "Select building for effect",
                              buildings, random);
    }

    private Unit getUnitForEffect(Colony colony, Effect effect,
                                  Random random) {
        List<Unit> units = transform(colony.getAllUnitsList(),
                                     u -> effect.appliesTo(u.getType()));
        return (units.isEmpty()) ? null
            : getRandomMember(logger, "Select unit for effect", units, random);
    }

    /**
     * Propagate an European market trade to the other European markets.
     *
     * @param type The type of goods that was traded.
     * @param amount The amount of goods that was traded.
     * @param random A pseudo-random number source (note: may be null
     *     in some cases).
     */
    public void propagateToEuropeanMarkets(GoodsType type, int amount,
                                           Random random) {
        if (!type.isStorable()) return;

        // Propagate 5-30% of the original change.
        // Use average if no PRNG available.
        final int lowerBound = 5; // FIXME: to spec
        final int upperBound = 30;// FIXME: to spec
        int r = (random == null) ? (lowerBound + upperBound)/2
            : randomInt(logger, "Propagate goods", random,
                        upperBound - lowerBound + 1) + lowerBound;
        amount *= r;
        amount /= 100;
        if (amount == 0) return;

        // Do not need to update the clients here, these changes happen
        // while it is not their turn.
        for (Player p : getGame().getLiveEuropeanPlayerList(this)) {
            Market market = p.getMarket();
            if (market != null) market.addGoodsToMarket(type, amount);
        }
    }

    /**
     * Add or remove a standard yearly amount of storable goods, and a
     * random extra amount of a random type.  Then push out all the
     * accumulated trades.
     *
     * Public for the test suite.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csYearlyGoodsAdjust(Random random, ChangeSet cs) {
        final Game game = getGame();
        final List<GoodsType> goodsTypes = game.getSpecification()
            .getStorableGoodsTypeList();
        final Market market = getMarket();
        if (market == null) return;

        // Pick a random type of storable goods to add/remove an extra
        // amount of.
        GoodsType extraType;
        while (!(extraType = getRandomMember(logger, "Choose goods type",
                                             goodsTypes, random)).isStorable());

        // Remove standard amount, and the extra amount.
        for (GoodsType type : transform(goodsTypes,
                                        gt -> market.hasBeenTraded(gt))) {
            boolean add = market.getAmountInMarket(type)
                < type.getInitialAmount();
            int amount = game.getTurn().getNumber() / 10;
            if (type == extraType) amount = 2 * amount + 1;
            if (amount <= 0) continue;
            amount = randomInt(logger, "Market adjust " + type, random, amount);
            if (!add) amount = -amount;
            market.addGoodsToMarket(type, amount);
            logger.finest(getName() + " adjust of " + amount
                + " " + type
                + ", total: " + market.getAmountInMarket(type)
                + ", initial: " + type.getInitialAmount());
            addExtraTrade(new AbstractGoods(type, amount));
        }
        flushExtraTrades(random);

        csFlushMarket(cs);
    }

    /**
     * Starts a new turn for a player.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csStartTurn(Random random, ChangeSet cs) {
        Game game = getGame();
        csEnforceBoundStances(cs);
        if (isEuropean()) {
            csBombardEnemyShips(random, cs);

            csYearlyGoodsAdjust(random, cs);

            FoundingFather father = checkFoundingFather();
            if (father != null) {
                csAddFoundingFather(father, random, cs);
                clearOfferedFathers();
            }

            List<FoundingFather> ffs = getOfferedFathers();
            if (canRecruitFoundingFather() && ffs.isEmpty()) {
                ffs = getRandomFoundingFathers(random);
                setOfferedFathers(ffs);
            }
            if (!ffs.isEmpty()) {
                cs.add(See.only(this),
                    new ChooseFoundingFatherMessage(ffs, null));
            }

            if (updateScore()) {
                cs.addPartial(See.only(this), this,
                    "score", String.valueOf(this.getScore()));
            }

        } else if (isIndian()) {
            // Stance changes are left to the AI.
            final List<IndianSettlement> allSettlements = getIndianSettlementList();
            NativeRelations.csTurn(this, cs);
            if (NativePlay.isPlayed(this)) {
                NativePlay.csTurn(this, random, cs);
                final int score = NativePlay.getScore(this);
                if (score != this.score) {
                    this.score = score;
                    cs.addPartial(See.only(this), this,
                        "score", String.valueOf(score));
                }
            }

            // Angry and hateful settlements take back loose European
            // land within their territory, a tile a turn (2026-12-13).
            for (IndianSettlement is : allSettlements) {
                csSeizeLooseLand(is, cs);
            }

            // All updated, start the turn for the settlements.
            for (IndianSettlement is : allSettlements) {
                ((ServerIndianSettlement)is).csStartTurn(random, cs);
            }

            // Natives as living neighbours: growth and shrinking, new
            // camps, nomads on the move (2026-12-13).
            NativeLife.csTurn(this, random, cs);
            // Hunters on the land of others (alpha 10)
            NativeRivalry.csQuarrels(this, random, cs);
            // Now and then, ask a friendly player for help in a war.
            if (isAI()) NativeHelp.csMaybeAsk(this, random, cs);
        }
    }

    /**
     * All player colonies bombard all available targets.
     *
     * @param random A random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csBombardEnemyShips(Random random, ChangeSet cs) {
        // A unit is a bombard target only if it is:
        //     - not one of ours
        //     - a naval unit at sea
        //     - either we are at war with them or they are pirates
        final Predicate<Unit> bombardUnit = u -> 
            (u.getOwner() != this
                && u.isNaval() && !u.getTile().isLand()
                && (atWarWith(u.getOwner()) || u.hasAbility(Ability.PIRACY)));
        // For all colonies that are able to bombard, search neighbouring
        // tiles for targets, and fire!
        for (Colony c : transform(getColonies(), Colony::canBombardEnemyShip)) {
            Tile tile = c.getTile();
            for (Unit u : transform(flatten(tile.getSurroundingTiles(1, 1),
                                            Tile::getUnits),
                                    bombardUnit)) {
                csCombat(c, u, null, random, cs);
            }
        }
    }

    /**
     * Adds a founding father to a players continental congress.
     *
     * @param father The {@code FoundingFather} to add.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csAddFoundingFather(FoundingFather father, Random random,
                                    ChangeSet cs) {
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        final ServerEurope europe = (ServerEurope)getEurope();
        final Turn turn = game.getTurn();
        boolean europeDirty = false, visibilityChange = false;

        addFather(father);
        addHistory(new HistoryEvent(turn,
                HistoryEvent.HistoryEventType.FOUNDING_FATHER, this)
                    .addNamed("%father%", father));
        // FIXME: We do not want to have to update the whole player
        // just to get the FF into the client, but for now if there
        // are modifiers that is the only way to do it.
        cs.add(See.only(this), this);
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.SONS_OF_LIBERTY,
                             "model.player.foundingFatherJoinedCongress",
                             this)
                      .addNamed("%foundingFather%", father)
                      .add("%description%", father.getDescriptionKey()));

        List<AbstractUnit> units = father.getUnitList();
        if (europe != null && units != null && !units.isEmpty()) {
            createUnits(units, europe, random);//-vis: safe, Europe
            europeDirty = true;
        }

        UnitChangeType uct
            = spec.getUnitChangeType(UnitChangeType.FOUNDING_FATHER);
        if (uct != null && uct.appliesTo(this)) {
            for (Unit u : getUnitSet()) {
                for (UnitTypeChange uc : uct.getUnitChanges(u.getType())) {
                    if (!uc.appliesTo(u)) continue;
                    u.changeType(uc.to);//-vis(this)
                    visibilityChange = true;
                    cs.add(See.perhaps(), u);
                    break;
                }
            }
        }

        // Some modifiers are special
        for (Modifier m : iterable(father.getModifiers())) {
            if (Modifier.LINE_OF_SIGHT_BONUS.equals(m.getId())) {
                // Check for tiles that are now visible.  They need to be
                // explored, and always updated so that units are visible.
                // *Requires that canSee[] has **not** been updated yet!*
                Set<Tile> tiles = collectNewTiles(getVisibleTileSet());
                cs.add(See.only(this), tiles);
                visibilityChange = !tiles.isEmpty();
            } else if (Modifier.SOL.equals(m.getId())) {
                for (Colony c : getColonyList()) {
                    c.addLiberty(0); // Kick the SoL and production bonus
                    c.invalidateCache();
                    cs.add(See.only(this), c); // The client does not do so
                }
            }
        }

        // Some events are special
        for (Event event : father.getEvents()) {
            String eventId = event.getId();
            switch (eventId) {
            case "model.event.resetBannedMissions":
                for (Player p : game.getLiveNativePlayerList()) {
                    if (p.missionsBanned(this)) {
                        p.removeMissionBan(this);
                        cs.add(See.only(this), p);
                    }
                }
                break;

            case "model.event.resetNativeAlarm":
                for (Player p : transform(game.getLiveNativePlayers(),
                                          p -> p.hasContacted(this))) {
                    csChangeStance(Stance.PEACE, p, true, cs);
                    NativeRelations.csForget(p, this, cs);//+til
                    for (IndianSettlement is : transform(p.getIndianSettlements(),
                            is -> is.hasContacted(this) && hasExplored(is.getTile()))) {
                        is.getTile().tellAlarm(this);
                        cs.add(See.only(this), is.getTile());
                    }
                }
                break;

            case "model.event.boycottsLifted":
                Market market = getMarket();
                for (GoodsType goodsType : spec.getGoodsTypeList()) {
                    if (market.getArrears(goodsType) > 0) {
                        market.setArrears(goodsType, 0);
                        cs.add(See.only(this), market.getMarketData(goodsType));
                    }
                }
                break;

            case "model.event.freeBuilding":
                BuildingType type = spec.getBuildingType(event.getValue());
                for (Colony c : getColonyList()) {
                    ((ServerColony)c).csFreeBuilding(type, cs);
                }
                break;

            case "model.event.seeAllColonies":
                visibilityChange = true;//-vis(this), can now see other colonies
                for (Colony colony : game.getAllColoniesList(null)) {
                    final Tile t = colony.getTile();
                    Set<Tile> tiles = new HashSet<>();
                    if (exploreTile(t)) {
                        if (!hasAbility(Ability.SEE_ALL_COLONIES)) {
                            // FreeCol ruleset adds this ability
                            // allowing full visibility of colony,
                            // whereas Col1 showed colonies as size 1.
                            Tile c = t.copy(game);
                            c.getColony().setDisplayUnitCount(1);
                            t.setCachedTile(this, c);
                        }
                        tiles.add(t);
                    }
                    // Revealed tiles in 11x11 block in Col1
                    final int fullRadius = (int)father
                        .apply((float)colony.getLineOfSight(),
                            turn, Modifier.EXPOSED_TILES_RADIUS);
                    tiles.addAll(exploreTiles(t.getSurroundingTiles(1,
                                fullRadius)));
                    if (hasAbility(Ability.SEE_ALL_COLONIES)) {
                        tiles.addAll(watchSettlement(colony));
                    }
                    cs.add(See.only(this), tiles);
                }
                break;
                
            case "model.event.newRecruits":
                if (europe != null) {
                    europeDirty = europe.replaceRecruits(random);
                }
                break;

            case "model.event.movementChange":
                for (Unit u : transform(getUnits(), u -> u.getMovesLeft() > 0)) {
                    u.setMovesLeft(u.getInitialMovesLeft());
                    cs.addPartial(See.only(this), u,
                        "movesLeft", String.valueOf(u.getMovesLeft()));
                }
                break;

            default:
                break;
            }
        }

        if (europeDirty) cs.add(See.only(this), europe);
        if (visibilityChange) invalidateCanSeeTiles(); //+vis(this)
    }

    /**
     * Get a list of free building types this player has access to
     * through its choice of founding fathers.  Used to upgrade newly
     * captured colonies.
     *
     * @return A list of free {@code BuildingType}s.
     */
    public List<BuildingType> getFreeBuildingTypes() {
        final Specification spec = getGame().getSpecification();
        return transform(flatten(getFoundingFathers(),
                         ff -> ff.getEvents().stream()),
                         matchKeyEquals("model.event.freeBuilding", Event::getId),
                         ev -> spec.getBuildingType(ev.getValue()));
    }

    /**
     * Claim land.
     *
     * @param tile The {@code Tile} to claim.
     * @param settlement The {@code Settlement} to claim for.
     * @param price The price to pay for the land, which must agree
     *     with the owner valuation, unless negative which denotes stealing.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csClaimLand(Tile tile, Settlement settlement, int price,
                            ChangeSet cs) {
        final Player owner = tile.getOwner();
        Settlement ownerSettlement = tile.getOwningSettlement();
        tile.cacheUnseen();//+til
        tile.changeOwnership(this, settlement);//-vis(?),-til

        // Update the tile and any now-angrier owners, and the player
        // gold if a price was paid.
        cs.add(See.perhaps(), tile);
        if (price > 0) {
            modifyGold(-price);
            owner.modifyGold(price);
            cs.addPartial(See.only(this), this,
                "gold", String.valueOf(this.getGold()));
        } else if (price < 0 && owner.isIndian()) {
            ServerIndianSettlement sis = (ServerIndianSettlement)ownerSettlement;
            NativeNews.csLandTaken(owner, this, tile, sis, cs);
            if (sis == null) {
                ((ServerPlayer)owner).csModifyTension(this,
                    Tension.TENSION_ADD_LAND_TAKEN, NativeDeed.LAND, cs);
            } else {
                NativeRelations.csDeed(sis, this,
                    Tension.TENSION_ADD_LAND_TAKEN, NativeDeed.LAND, cs);
            }
        }
        logger.finest(this.getName() + " claimed " + tile
            + " from " + ((owner == null) ? "no-one" : owner.getName())
            + ", price: " + ((price == 0) ? "free" : (price < 0) ? "stolen"
                : price));
    }


    /**
     * A unit migrates from Europe.
     *
     * @param slot The slot within {@code Europe} to select the unit from.
     * @param type The type of migration occurring.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    @SuppressFBWarnings(value="SF_SWITCH_FALLTHROUGH")
    public void csEmigrate(int slot, MigrationType type, Random random,
                           ChangeSet cs) {
        // Create the recruit, move it to the docks.
        ServerEurope europe = (ServerEurope)getEurope();
        AbstractUnit recruit = europe.extractRecruitable(slot, random);
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        Role role = (hasWorldMarket() || spec.getBoolean(GameOptions.EQUIP_EUROPEAN_RECRUITS))
            ? recruit.getRole(spec)
            : spec.getDefaultRole();
        Unit unit = new ServerUnit(game, europe, this, recruit.getType(spec),
                                   role);//-vis: safe/Europe

        // Handle migration type specific changes.
        switch (type) {
        case FOUNTAIN:
            setRemainingEmigrants(getRemainingEmigrants() - 1);
            break;
        case RECRUIT:
            modifyGold(-europe.getCurrentRecruitPrice());
            cs.addPartial(See.only(this), this,
                "gold", String.valueOf(this.getGold()));
            europe.increaseRecruitmentDifficulty();
            // Fall through
        case NORMAL:
            reduceImmigration();
            updateImmigrationRequired();
            cs.addPartial(See.only(this), this,
                "immigration", String.valueOf(this.getImmigration()),
                "immigrationRequired", String.valueOf(this.getImmigrationRequired()));
            if (!MigrationType.specificMigrantSlot(slot)) {
                cs.addMessage(this, getEmigrationMessage(unit));
            }
            break;
        case SURVIVAL:
            // Add an informative message if this was a survival recruitment,
            cs.addMessage(this,
                new ModelMessage(ModelMessage.MessageType.UNIT_ADDED,
                                 "model.player.autoRecruit",
                                 this, unit)
                    .addNamed("%europe%", europe)
                    .addStringTemplate("%unit%", unit.getLabel()));
            break;
        default:
            throw new RuntimeException("Bogus migration type: " + type);
        }
        cs.add(See.only(this), europe);
    }

    /**
     * Combat.
     *
     * @param attacker The {@code FreeColGameObject} that is attacking.
     * @param defender The {@code FreeColGameObject} that is defending.
     * @param crs A list of {@code CombatResult}s defining the result.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csCombat(FreeColGameObject attacker,
                         FreeColGameObject defender,
                         List<CombatEffectType> crs,
                         Random random,
                         ChangeSet cs) {
        CombatModel combatModel = getGame().getCombatModel();
        boolean isAttack = combatModel.combatIsAttack(attacker, defender);
        boolean isBombard = combatModel.combatIsBombard(attacker, defender);
        Unit attackerUnit = null;
        Settlement attackerSettlement = null;
        Tile attackerTile = null;
        Unit defenderUnit = null;
        Player defenderPlayer = null;
        Tile defenderTile = null;
        if (isAttack) {
            attackerUnit = (Unit)attacker;
            //attackerPlayer = attackerUnit.getOwner();
            attackerTile = attackerUnit.getTile();
            defenderUnit = (Unit)defender;
            defenderPlayer = defenderUnit.getOwner();
            defenderTile = defenderUnit.getTile();
            boolean bombard = attackerUnit.hasAbility(Ability.BOMBARD);
            cs.addAttribute(See.only(this), "sound",
                (attackerUnit.isNaval()) ? "sound.attack.naval"
                : (bombard) ? "sound.attack.artillery"
                : (attackerUnit.isMounted()) ? "sound.attack.mounted"
                : "sound.attack.foot");
            if (attackerUnit.getOwner().isIndian()
                && defenderPlayer.isEuropean()
                && defenderUnit.getLocation().getColony() != null
                && !defenderPlayer.atWarWith(attackerUnit.getOwner())) {
                StringTemplate attackerNation
                    = attackerUnit.getApparentOwnerName();
                Colony colony = defenderUnit.getLocation().getColony();
                final IndianSettlement attackerHome
                    = attackerUnit.getHomeIndianSettlement();
                // Who takes revenge has told so himself
                if (!NativeLife.isAvenger(attackerUnit)) cs.addMessage(defenderPlayer,
                    new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                     "combat.raid.ours", colony)
                        .addStringTemplate("%leader%",
                            ((attackerHome == null)
                                ? attackerUnit.getOwner().getChiefOfLabel()
                                : attackerHome.getLeaderLabel()))
                        .addName("%colony%", colony.getName())
                        .addStringTemplate("%nation%", attackerNation));
            }
            // The first fights between natives and Europeans: event
            // screens (2026-12-14), a unit attacked or a settlement raided.
            final Player attackerOwner = attackerUnit.getOwner();
            final Settlement target = defenderTile.getSettlement();
            if (attackerOwner.isIndian() && defenderPlayer.isEuropean()) {
                if (target != null) {
                    ((ServerPlayer)defenderPlayer).csShowEvent("raidNatives",
                        target.getName(), attackerOwner, cs);
                } else {
                    ((ServerPlayer)defenderPlayer).csShowEvent("attackNatives",
                        null, attackerOwner, cs);
                }
            } else if (attackerOwner.isEuropean() && defenderPlayer.isIndian()) {
                if (target != null) {
                    ((ServerPlayer)attackerOwner).csShowEvent("raidColonists",
                        target.getName(), defenderPlayer, cs);
                    ((ServerPlayer)defenderPlayer).csShowEvent(
                        "raidColonists.native", target.getName(), attackerOwner, cs);
                } else {
                    ((ServerPlayer)attackerOwner).csShowEvent("attackColonists",
                        null, defenderPlayer, cs);
                    ((ServerPlayer)defenderPlayer).csShowEvent(
                        "attackColonists.native", null, attackerOwner, cs);
                }
            }
        } else if (isBombard) {
            attackerSettlement = (Settlement)attacker;
            attackerTile = attackerSettlement.getTile();
            defenderUnit = (Unit)defender;
            defenderPlayer = defenderUnit.getOwner();
            defenderTile = defenderUnit.getTile();
            cs.addAttribute(See.only(this), "sound", "sound.attack.bombard");
        } else {
            throw new RuntimeException("Bogus combat: " + attacker
                + " v " + defender);
        }
        assert defenderTile != null;

        // If the combat results were not specified (usually the case),
        // query the combat model.
        CombatResult combatResult = null;
        final boolean open = crs == null;
        if (open) {
            combatResult = combatModel.generateAttackResult(random, attacker, defender);
            crs = combatResult.getEffects();
        }
        if (crs.isEmpty()) {
            throw new RuntimeException("empty attack result: " + this);
        }
        
        // Extract main result, insisting it is one of the fundamental cases,
        // and add the animation.
        // Set vis so that loser always sees things.
        // FIXME: Bombard animations
        See vis; // Visibility that insists on the loser seeing the result.
        CombatEffectType result = crs.remove(0);
        switch (result) {
        case NO_RESULT:
            vis = See.perhaps();
            break; // Do not animate if there is no result.
        case WIN:
            vis = See.perhaps().always(defenderPlayer);
            if (isAttack) {
                if (attackerTile == null
                    || attackerTile == defenderTile
                    || !attackerTile.isAdjacent(defenderTile)) {
                    logger.warning("Bogus attack from " + attackerTile
                        + " to " + defenderTile);
                } else {
                    cs.addAttack(vis, attackerUnit, defenderUnit, true);
                }
            }
            break;
        case LOSE:
            vis = See.perhaps().always(this);
            if (isAttack) {
                if (attackerTile == null
                    || attackerTile == defenderTile
                    || !attackerTile.isAdjacent(defenderTile)) {
                    logger.warning("Bogus attack from " + attackerTile
                        + " to " + defenderTile);
                } else {
                    cs.addAttack(vis, attackerUnit, defenderUnit, false);
                }
            }
            break;
        default:
            throw new IllegalStateException("generateAttackResult returned: "
                                            + result);
        }
        
        if (result == CombatEffectType.WIN) NativeStrategy.won(this, defenderPlayer);

        // Now process the details.
        boolean attackerTileDirty = false;
        boolean defenderTileDirty = false;
        boolean moveAttacker = false;
        boolean burnedNativeCapital = false;
        Settlement settlement = defenderTile.getSettlement();
        Colony colony = defenderTile.getColony();
        IndianSettlement natives = (settlement instanceof IndianSettlement)
            ? (IndianSettlement) settlement
            : null;
        int attackerTension = 0;
        int defenderTension = 0;
        // Natives raid without a war, and may be driven off the land the
        // same way.  It is for the victim to make a war of it.
        final boolean tribal = isIndian() && defenderPlayer.isIndian(),
            raid = isIndian() && defenderPlayer.isEuropean()
            && !atWarWith(defenderPlayer),
            driveOff = isAttack && isEuropean() && !atWarWith(defenderPlayer)
                && isRaider(defenderUnit, this);
        // Somebody of a settlement that is not angry, on his own account
        final IndianSettlement loner = (raid && attackerUnit != null
            && !NativePlay.isPlayed(this) // Sent by the player
            && NativeRelations.isLoner(attackerUnit, defenderPlayer))
            ? attackerUnit.getHomeIndianSettlement() : null;
        final boolean hotheads = raid
            && NativeHotheads.isHothead(attackerUnit, defenderPlayer);
        boolean villageLost = false;
        int killed = 0;
        
        if (combatResult != null && combatResult.isAttackerHitpointsAffected()) {
            attackerUnit.setHitPoints(combatResult.getAttackerHitpointsAfter());
            attackerTileDirty = true;
        }
        
        if (combatResult != null && combatResult.isDefenderHitpointsAffected()) {
            defenderUnit.setHitPoints(combatResult.getDefenderHitpointsAfter());
            defenderTileDirty = true;
        }
        
        // Treasure aboard a losing ship.  First, so that the room for other
        // loot is known.
        csTreasureAtSea((isBombard) ? null
                : (result == CombatEffectType.LOSE) ? defenderUnit : attackerUnit,
            (result == CombatEffectType.LOSE) ? attackerUnit : defenderUnit,
            crs, random, cs);

        for (CombatEffectType cr : crs) {
            boolean ok;
            switch (cr) {
            case AUTOEQUIP_UNIT:
                ok = isAttack && settlement != null;
                if (ok) {
                    csAutoequipUnit(defenderUnit, settlement, cs);
                }
                break;
            case BURN_MISSIONS:
                ok = isAttack && result == CombatEffectType.WIN
                    && natives != null
                    && isEuropean() && defenderPlayer.isIndian();
                if (ok) {
                    defenderTileDirty |= natives.hasMissionary(this);
                    csBurnMissions(attackerUnit, natives, cs);
                }
                break;
            case CAPTURE_AUTOEQUIP:
                ok = isAttack && result == CombatEffectType.WIN
                    && settlement != null;
                if (ok) {
                    csCaptureAutoEquip(attackerUnit, defenderUnit, cs);
                    attackerTileDirty = defenderTileDirty = true;
                }
                break;
            case CAPTURE_COLONY:
                ok = isAttack && result == CombatEffectType.WIN
                    && colony != null
                    && isEuropean() && defenderPlayer.isEuropean();
                if (ok) {
                    if (open && canPlunder(colony)) {
                        if (!isAI() && isConnected()) {
                            // To be continued, when the player has decided
                            csAskFallenColony(attackerUnit, colony, random, cs);
                            break;
                        } else if (isAI() && randomInt(logger, "Plunder",
                                random, 100) < getNation().getPlunderColonies()) {
                            csPlunderColony(attackerUnit, (ServerColony)colony,
                                            random, cs);
                            break;
                        }
                    }
                    csCaptureColony(attackerUnit, (ServerColony)colony,
                                    random, cs);
                    attackerTileDirty = defenderTileDirty = false;
                    moveAttacker = true;
                    defenderTension += Tension.TENSION_ADD_MAJOR;
                }
                break;
            case CAPTURE_CONVERT:
                ok = isAttack && result == CombatEffectType.WIN
                    && natives != null
                    && isEuropean() && defenderPlayer.isIndian();
                if (ok) {
                    csCaptureConvert(attackerUnit, natives, random, cs);
                    attackerTileDirty = true;
                }
                break;
            case CAPTURE_EQUIP:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csCaptureEquip(attackerUnit, defenderUnit, cs);
                    } else {
                        csCaptureEquip(defenderUnit, attackerUnit, cs);
                    }
                    attackerTileDirty = defenderTileDirty = true;
                }
                break;
            case CAPTURE_UNIT:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csCaptureUnit(attackerUnit, defenderUnit, cs);
                    } else {
                        csCaptureUnit(defenderUnit, attackerUnit, cs);
                    }
                    attackerTileDirty = true;
                    defenderTileDirty = false; // Added in csCaptureUnit
                }
                break;
            case DAMAGE_COLONY_SHIPS:
                ok = isAttack && result == CombatEffectType.WIN
                    && colony != null;
                if (ok) {
                    csDamageColonyShips(attackerUnit, colony, cs);
                    defenderTileDirty = true;
                }
                break;
            case DAMAGE_SHIP_ATTACK:
                ok = isAttack && result != CombatEffectType.NO_RESULT
                    && ((result == CombatEffectType.WIN) ? defenderUnit
                        : attackerUnit).isNaval();
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csDamageShipAttack(attackerUnit, defenderUnit, cs);
                        defenderTileDirty = true;
                    } else {
                        csDamageShipAttack(defenderUnit, attackerUnit, cs);
                        attackerTileDirty = true;
                    }
                }
                break;
            case DAMAGE_SHIP_BOMBARD:
                ok = isBombard && result == CombatEffectType.WIN
                    && defenderUnit.isNaval();
                if (ok) {
                    csDamageShipBombard(attackerSettlement, defenderUnit, cs);
                    defenderTileDirty = true;
                }
                break;
            case DEMOTE_UNIT:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csDemoteUnit(attackerUnit, defenderUnit, cs);
                        defenderTileDirty = true;
                    } else {
                        csDemoteUnit(defenderUnit, attackerUnit, cs);
                        attackerTileDirty = true;
                    }
                }
                break;
            case DESTROY_COLONY:
                ok = isAttack && result == CombatEffectType.WIN
                    && colony != null
                    && isIndian() && defenderPlayer.isEuropean();
                if (ok) {
                    csDestroyColony(attackerUnit, colony, random, cs);
                    attackerTileDirty = defenderTileDirty = true;
                    moveAttacker = true;
                    attackerTension -= Tension.TENSION_ADD_NORMAL;
                    defenderTension += Tension.TENSION_ADD_MAJOR;
                }
                break;
            case DESTROY_SETTLEMENT:
                ok = isAttack && result == CombatEffectType.WIN
                    && natives != null
                    && defenderPlayer.isIndian();
                if (ok) {
                    burnedNativeCapital = settlement.isCapital();
                    villageLost = true;
                    csDestroySettlement(attackerUnit, natives, random, cs);
                    attackerTileDirty = defenderTileDirty = true;
                    moveAttacker = true;
                    attackerTension -= Tension.TENSION_ADD_NORMAL;
                    if (!burnedNativeCapital) {
                        defenderTension += Tension.TENSION_ADD_MAJOR;
                    }
                }
                break;
            case EVADE_ATTACK:
                ok = isAttack && result == CombatEffectType.NO_RESULT
                    && defenderUnit.isNaval();
                if (ok) {
                    csEvadeAttack(attackerUnit, defenderUnit, cs);
                }
                break;
            case EVADE_BOMBARD:
                ok = isBombard && result == CombatEffectType.NO_RESULT
                    && defenderUnit.isNaval();
                if (ok) {
                    csEvadeBombard(attackerSettlement, defenderUnit, cs);
                }
                break;
            case LOOT_SHIP:
                ok = isAttack && result != CombatEffectType.NO_RESULT
                    && attackerUnit.isNaval() && defenderUnit.isNaval();
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csLootShip(attackerUnit, defenderUnit, cs);
                    } else {
                        csLootShip(defenderUnit, attackerUnit, cs);
                    }
                }
                break;
            case LOSE_AUTOEQUIP:
                ok = isAttack && result == CombatEffectType.WIN
                    && settlement != null;
                if (ok) {
                    csLoseAutoEquip(attackerUnit, defenderUnit, cs);
                    defenderTileDirty = true;
                }
                break;
            case LOSE_EQUIP:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csLoseEquip(attackerUnit, defenderUnit, cs);
                        defenderTileDirty = true;
                    } else {
                        csLoseEquip(defenderUnit, attackerUnit, cs);
                        attackerTileDirty = true;
                    }
                }
                break;
            case PILLAGE_COLONY:
                ok = isAttack && result == CombatEffectType.WIN
                    && isIndian() && ((natives != null) ? tribal
                        : colony != null && defenderPlayer.isEuropean());
                if (ok && natives != null) {
                    final AbstractGoods taken
                        = NativeRivalry.loot(attackerUnit, natives);
                    if (taken != null) {
                        NativeNews.csTell(defenderPlayer, "robbed", this,
                                          natives, natives, cs)
                            .addStringTemplate("%goods%", taken.getLabel());
                    }
                    attackerTileDirty = true;
                } else if (ok) {
                    csPillageColony(attackerUnit, colony, random, cs);
                    attackerTileDirty = defenderTileDirty = true;
                    attackerTension -= Tension.TENSION_ADD_NORMAL;
                }
                break;
            case PROMOTE_UNIT:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csPromoteUnit(attackerUnit, cs);
                        attackerTileDirty = true;
                    } else {
                        csPromoteUnit(defenderUnit, cs);
                        defenderTileDirty = true;
                    }
                }
                break;
            case SINK_COLONY_SHIPS:
                ok = isAttack && result == CombatEffectType.WIN
                    && colony != null;
                if (ok) {
                    csSinkColonyShips(attackerUnit, colony, cs);
                    defenderTileDirty = true;
                }
                break;
            case SINK_SHIP_ATTACK:
                ok = isAttack && result != CombatEffectType.NO_RESULT
                    && ((result == CombatEffectType.WIN) ? defenderUnit
                        : attackerUnit).isNaval();
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        csSinkShipAttack(attackerUnit, defenderUnit, cs);
                        defenderTileDirty = true;
                    } else {
                        csSinkShipAttack(defenderUnit, attackerUnit, cs);
                        attackerTileDirty = true;
                    }
                }
                break;
            case SINK_SHIP_BOMBARD:
                ok = isBombard && result == CombatEffectType.WIN
                    && defenderUnit.isNaval();
                if (ok) {
                    csSinkShipBombard(attackerSettlement, defenderUnit, cs);
                    defenderTileDirty = true;
                }
                break;
            case SLAUGHTER_UNIT:
                ok = isAttack && result != CombatEffectType.NO_RESULT;
                if (ok) {
                    if (result == CombatEffectType.WIN) {
                        if (natives != null) {
                            natives.addFallen(getGame().getTurn().getNumber());
                        }
                        csSlaughterUnit(attackerUnit, defenderUnit, cs);
                        killed++;
                        defenderTileDirty = true;
                        attackerTension -= Tension.TENSION_ADD_NORMAL;
                        defenderTension += getSlaughterTension(defenderUnit);
                    } else {
                        csSlaughterUnit(defenderUnit, attackerUnit, cs);
                        attackerTileDirty = true;
                        attackerTension += getSlaughterTension(attackerUnit);
                        defenderTension -= Tension.TENSION_ADD_NORMAL;
                    }
                }
                break;
            default:
                ok = false;
                break;
            }
            if (!ok) {
                throw new IllegalStateException("Attack (result=" + result
                                                + ") has bogus subresult: "
                                                + cr);
            }
        }

        // Handle stance and tension.
        // - Privateers do not provoke stance changes but can set the
        //     attackedByPrivateers flag
        // - Attacks among Europeans imply war
        // - Burning of a native capital results in surrender
        // - Other attacks involving natives do not imply war, but
        //     changes in Tension can drive Stance, however this is
        //     decided by the native AI in their turn so just adjust tension.
        if (attacker.hasAbility(Ability.PIRACY)) {
            if (!defenderPlayer.getAttackedByPrivateers()) {
                defenderPlayer.setAttackedByPrivateers(true);
                cs.addPartial(See.only(defenderPlayer), defenderPlayer,
                    "attackedByPrivateers", Boolean.TRUE.toString());
            }
        } else if (defender.hasAbility(Ability.PIRACY)) {
            ; // do nothing
        } else if (burnedNativeCapital) {
            final int held = NativeRelations.getGrudge(defenderPlayer, this)
                .getValue();
            // FIXME: just the tension
            cs.add(See.perhaps().always(this), defenderPlayer);
            csChangeStance(Stance.PEACE, defenderPlayer, true, cs);
            // Last, the peace itself does not settle more
            NativeRelations.csSurrender(defenderPlayer, this, held, cs);//+til
            if (tribal) { // The winner has what he wanted, too
                final net.sf.freecol.common.model.Grudge grudge
                    = NativeRelations.getGrudge(this, defenderPlayer);
                grudge.setCovered(grudge.getValue());
            }
            for (IndianSettlement is : transform(defenderPlayer.getIndianSettlements(),
                                                 is -> is.hasContacted(this))) {
                if (isEuropean() && hasExplored(is.getTile())) {
                    is.getTile().tellAlarm(this);
                }
                // Only update attacker with settlements that have
                // been seen, as contact can occur with its members.
                if (hasExplored(is.getTile())) {
                    cs.add(See.perhaps().always(this), is);
                } else {
                    cs.add(See.only(defenderPlayer), is);
                }
            }
        } else if (isEuropean() && defenderPlayer.isEuropean()) {
            csChangeStance(Stance.WAR, defenderPlayer, true, cs);
        } else if (tribal) {
            NativeRivalry.csFought(this, (ServerPlayer)defenderPlayer,
                result == CombatEffectType.WIN, settlement != null, killed,
                villageLost, defenderTile, cs);//+til
        } else { // At least one player is non-European
            if (isEuropean()) {
                if (!driveOff) csChangeStance(Stance.WAR, defenderPlayer, true, cs);
            } else if (isIndian()) {
                if (result == CombatEffectType.WIN) {
                    attackerTension -= Tension.TENSION_ADD_MINOR;
                } else if (result == CombatEffectType.LOSE) {
                    attackerTension += Tension.TENSION_ADD_MINOR;
                }
            }
            if (defenderPlayer.isEuropean()) {
                if (raid) csRaided(defenderPlayer, attackerUnit, loner, hotheads, cs);
            } else if (defenderPlayer.isIndian()) {
                if (result == CombatEffectType.WIN) {
                    defenderTension += Tension.TENSION_ADD_MINOR;
                } else if (result == CombatEffectType.LOSE) {
                    defenderTension -= Tension.TENSION_ADD_MINOR;
                }
            }
            // Who loses his own attack has only himself to blame
            if (isIndian() && attackerTension > 0
                || attackerUnit != null && defenderPlayer.isIndian()
                    && driveOff) {
                if (isIndian()) attackerTension = 0; else defenderTension = 0;
            }
            if (attackerTension != 0) {
                this.csModifyTension(defenderPlayer, attackerTension,
                                     NativeDeed.VICTORY, cs);//+til
            }
            if (villageLost && NativeRelations.applies(defenderPlayer, this)) {
                NativeRelations.addLasting(defenderPlayer, this);
            }
            if (defenderTension != 0) {
                ((ServerPlayer)defenderPlayer).csModifyTension(this,
                    defenderTension, (defenderTension < 0) ? NativeDeed.VICTORY
                    : (villageLost) ? NativeDeed.VILLAGE : NativeDeed.KILLED,
                    cs);//+til
            }
        }

        // Move the attacker if required.
        if (moveAttacker) {
            csMoveIn(attackerUnit, defenderTile, random, cs);
            // Move adds in updates for the tiles, but...
            attackerTileDirty = defenderTileDirty = false;
            // ...with visibility of perhaps().
            // Thus the defender might see the change,
            // but because its settlement is gone it also might not.
            // So add in another defender-specific update.
            // The worst that can happen is a duplicate update.
            cs.add(See.only(defenderPlayer), defenderTile);
        } else if (isAttack) {
            attackerUnit.setMovesLeft(0);
            if (!attackerTileDirty) {
                cs.addPartial(See.only(this), attacker,
                    "movesLeft", String.valueOf(attackerUnit.getMovesLeft()));
            }
        }

        // Make sure we always update the attacker and defender tile
        // if it is not already done yet.
        if (attackerTileDirty) {
            if (attackerSettlement != null) cs.remove(attackerSettlement);
            cs.add(vis, attackerTile);
        }
        if (defenderTileDirty) {
            if (settlement != null) cs.remove(settlement);
            cs.add(vis, defenderTile);
        }
    }

    /**
     * These natives raid a European player in peacetime.  The first time
     * in a while the player is told what that means.
     *
     * @param victim The {@code Player}.
     * @param raider The {@code Unit} that attacked, if any.
     * @param loner Where it comes from if it did so on its own account.
     * @param told Whether the victim knows already who it is.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csRaided(Player victim, Unit raider, IndianSettlement loner,
                          boolean told, ChangeSet cs) {
        final boolean known = isRaiding(victim);
        final IndianSettlement home = (raider == null) ? null
            : raider.getHomeIndianSettlement();
        setRaided(victim);
        cs.add(See.only(victim), this);
        if (raider != null && NativeLife.isAvenger(raider)) return; // They told
        if (told) return;
        if (loner != null) {
            // Several at a time have one chief to apologize for them
            if (NativeRelations.setLonerRaid(loner, victim)) return;
            cs.addMessage(victim,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "nativeRaid.loner", this, getNation())
                    .addStringTemplate("%leader%", loner.getShortLeaderLabel())
                    .addStringTemplate("%nation%", getNationLabel())
                    .addName("%settlement%", loner.getName()));
            return;
        }
        if (known) return;
        cs.addMessage(victim,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             (home == null) ? "nativeRaid.nation"
                                 : "nativeRaid.settlement", this, getNation())
                .addStringTemplate("%nation%", getNationLabel())
                .addName("%settlement%", (home == null) ? "" : home.getName()));
    }

    /** A victorious unit moves in where the loser was. */
    private void csMoveIn(Unit unit, Tile tile, Random random, ChangeSet cs) {
        unit.setMovesLeft(unit.getInitialMovesLeft());
        ((ServerUnit)unit).csMove(tile, random, cs);
        unit.setMovesLeft(0);
    }

    /**
     * Gets the amount to raise tension by when a unit is slaughtered.
     *
     * @param loser The {@code Unit} that dies.
     * @return An amount to raise tension by.
     */
    private int getSlaughterTension(Unit loser) {
        // Tension rises faster when units die.
        Settlement settlement = loser.getSettlement();
        if (settlement != null) {
            if (settlement instanceof IndianSettlement) {
                return (settlement.isCapital())
                    ? Tension.TENSION_ADD_CAPITAL_ATTACKED
                    : Tension.TENSION_ADD_SETTLEMENT_ATTACKED;
            } else {
                return Tension.TENSION_ADD_NORMAL;
            }
        } else { // attack in the open
            return (loser.getHomeIndianSettlement() != null)
                ? Tension.TENSION_ADD_UNIT_DESTROYED
                : Tension.TENSION_ADD_MINOR;
        }
    }

    /**
     * Notifies of automatic arming.
     *
     * @param unit The {@code Unit} that is auto-equipping.
     * @param settlement The {@code Settlement} being defended.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAutoequipUnit(Unit unit, Settlement settlement,
                                 ChangeSet cs) {
        final Player owner = unit.getOwner();
        cs.addMessage(owner,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.automaticDefence", unit)
                .addStringTemplate("%unit%", unit.getLabel())
                .addName("%colony%", settlement.getName()));
    }

    /**
     * Burns a players missions.
     *
     * @param attacker The {@code Unit} that attacked.
     * @param is The {@code IndianSettlement} that was attacked.
     * @param cs The {@code ChangeSet} to update.
     */
    private void csBurnMissions(Unit attacker, IndianSettlement is,
                                ChangeSet cs) {
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attackerPlayer.getNationLabel();
        final Player nativePlayer = is.getOwner();
        final StringTemplate nativeNation = nativePlayer.getNationLabel();

        // Message only for the European player
        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.burnMissions", attacker, is)
                .addStringTemplate("%nation%", attackerNation)
                .addStringTemplate("%enemyNation%", nativeNation));

        // Burn down the missions
        boolean here = is.hasMissionary(attackerPlayer);
        for (IndianSettlement s : nativePlayer.getIndianSettlementsWithMissionaryList(attackerPlayer)) {
            ((ServerIndianSettlement)s).csKillMissionary(null, cs);
        }
        // Backtrack on updating this tile, avoiding duplication in csCombat
        if (here) cs.remove(is.getTile());
    }

    /**
     * Defender auto equips but loses and attacker captures the equipment.
     *
     * @param attacker The {@code Unit} that attacked.
     * @param defender The {@code Unit} that defended and loses equipment.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureAutoEquip(Unit attacker, Unit defender,
                                    ChangeSet cs) {
        Role role = defender.getAutomaticRole();
        csLoseAutoEquip(attacker, defender, cs);
        csCaptureEquipment(attacker, defender, role, cs);
    }

    /**
     * Captures a colony.
     *
     * @param attacker The attacking {@code Unit}.
     * @param colony The {@code ServerColony} to capture.
     * @param random A pseudo-random number source.
     * @param cs The {@code ChangeSet} to update.
     */
    private void csCaptureColony(Unit attacker, ServerColony colony,
                                 Random random, ChangeSet cs) {
        final Game game = attacker.getGame();
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        final Player colonyPlayer = colony.getOwner();
        final StringTemplate colonyNation = colonyPlayer.getNationLabel();
        final Tile tile = colony.getTile();
        final int plunder = colony.getPlunder(attacker, random);
        // The crown remembers whose colony it took, to hand it back later.
        if (attackerPlayer.isMetropole()) attackerPlayer.recordColonyOrigin(colony, colonyPlayer);

        // Handle history and messages before colony handover
        cs.addHistory(attackerPlayer,
            new HistoryEvent(game.getTurn(),
                HistoryEvent.HistoryEventType.CONQUER_COLONY, attackerPlayer)
                .addStringTemplate("%nation%", colonyNation)
                .addName("%colony%", colony.getName()));
        cs.addHistory(colonyPlayer,
            new HistoryEvent(game.getTurn(),
                HistoryEvent.HistoryEventType.COLONY_CONQUERED, attackerPlayer)
                      .addStringTemplate("%nation%", attackerNation)
                      .addName("%colony%", colony.getName()));
        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.colonyCaptured.enemy", colony)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", colonyNation)
                .addAmount("%amount%", plunder));
        cs.addMessage(colonyPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                            "combat.colonyCaptured.ours", tile)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%enemyUnit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addAmount("%amount%", plunder));
        ((ServerPlayer)colonyPlayer).csLoseLocation(colony, cs);

        // Allocate some plunder
        if (plunder > 0) {
            attackerPlayer.modifyGold(plunder);
            colonyPlayer.modifyGold(-plunder);
            cs.addPartial(See.only(attackerPlayer), attackerPlayer,
                "gold", String.valueOf(attackerPlayer.getGold()));
            cs.addPartial(See.only(colonyPlayer), colonyPlayer,
                "gold", String.valueOf(colonyPlayer.getGold()));
        }

        // Remove goods party modifiers as they apply to a different monarch.
        for (Modifier m : transform(colony.getModifiers(),
                matchKey(Specification.COLONY_GOODS_PARTY_SOURCE,
                         Modifier::getSource))) colony.removeModifier(m);

        // Hand over the colony.  Inform former owner of loss of owned
        // tiles, and process possible increase in line of sight.
        // No need to display the colony tile or the attacker tile to
        // the attacking player as the unit is yet to move
        colony.csChangeOwner(attackerPlayer, true, UnitChangeType.CAPTURE,
                             cs);//-til,-vis(attackerPlayer,colonyPlayer)
        cs.addAttribute(See.only(attackerPlayer), "sound",
                        "sound.event.captureColony");

        // Ready to reset visibility
        attackerPlayer.invalidateCanSeeTiles();//+vis(attackerPlayer)
        colonyPlayer.invalidateCanSeeTiles();//+vis(colonyPlayer)
    }

    /**
     * Can this player choose to plunder a colony that falls, rather than
     * take it over?  Not the crown, that comes to restore its rule, nor
     * from the crown.
     *
     * @param colony The {@code Colony} without defenders.
     * @return True if there is a choice.
     */
    private boolean canPlunder(Colony colony) {
        return isEuropean() && !isMetropole() && !isREF()
            && !colony.getOwner().isMetropole() && !colony.getOwner().isREF();
    }

    /**
     * Our colonies that plundered goods go to, the nearest first.
     *
     * @param colony The {@code Colony} to plunder.
     * @return A list of {@code Colony}s.
     */
    private List<Colony> getPlunderDestinations(Colony colony) {
        return sort(getColonyList(),
            Comparator.comparingInt((Colony c) ->
                c.getTile().getDistanceTo(colony.getTile()))
                .thenComparing(Colony::getId));
    }

    /**
     * Ask this player what to do with a colony without defenders.
     *
     * @param attacker The {@code Unit} that won.
     * @param colony The {@code Colony} that fell.
     * @param random A pseudo-random number source.
     * @param cs The {@code ChangeSet} to update.
     */
    private void csAskFallenColony(Unit attacker, Colony colony,
                                   Random random, ChangeSet cs) {
        new FallenColonySession(attacker, colony, random).register();
        cs.add(See.only(this), new FallenColonyMessage(attacker, colony,
                first(getPlunderDestinations(colony)),
                sum(colony.getLootableGoodsList(), Goods::getAmount)));
    }

    /**
     * Take over or plunder a colony without defenders, after this player
     * decided.
     *
     * @param attacker The {@code Unit} that won.
     * @param colony The {@code ServerColony} that fell.
     * @param plunder True to plunder it, false to take it over.
     * @param random A pseudo-random number source.
     * @param cs The {@code ChangeSet} to update.
     */
    void csFallenColony(Unit attacker, ServerColony colony, boolean plunder,
                        Random random, ChangeSet cs) {
        // Still as it was?
        if (attacker.isDisposed() || colony.isDisposed()
            || !owns(attacker) || owns(colony) || !attacker.hasTile()
            || !attacker.getTile().isAdjacent(colony.getTile())) return;
        if (plunder) {
            csPlunderColony(attacker, colony, random, cs);
        } else {
            final Player other = colony.getOwner();
            csCaptureColony(attacker, colony, random, cs);
            csMoveIn(attacker, colony.getTile(), random, cs);
            // The former owner might not see it any more.
            cs.add(See.only(other), colony.getTile());
        }
    }

    /**
     * Plunder a colony: carry off all its goods to our nearest colonies
     * with room for them, and gold, and leave the colony to its owner.
     *
     * @param attacker The {@code Unit} that won.
     * @param colony The {@code ServerColony} to plunder.
     * @param random A pseudo-random number source.
     * @param cs The {@code ChangeSet} to update.
     */
    private void csPlunderColony(Unit attacker, ServerColony colony,
                                 Random random, ChangeSet cs) {
        final Player other = colony.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        // What little there is left after the last time is well hidden
        final int gold = (colony.isRecentlyPlundered()) ? 0
            : colony.getPlunder(attacker, random);
        colony.setPlundered();

        final List<Colony> destinations = getPlunderDestinations(colony);
        final Set<Colony> changed = new HashSet<>();
        int taken = 0;
        for (Goods g : colony.getLootableGoodsList()) {
            final GoodsType type = g.getType();
            int left = g.getAmount();
            for (Colony c : destinations) {
                final int amount = Math.min(left, (type.limitIgnored()) ? left
                    : Math.max(0, c.getWarehouseCapacity() - c.getGoodsCount(type)));
                if (amount <= 0) continue;
                colony.removeGoods(type, amount);
                c.addGoods(type, amount);
                changed.add(c);
                taken += amount;
                if ((left -= amount) <= 0) break;
            }
        }
        if (gold > 0) {
            modifyGold(gold);
            other.modifyGold(-gold);
            cs.addPartial(See.only(this), this,
                "gold", String.valueOf(getGold()));
            cs.addPartial(See.only(other), other,
                "gold", String.valueOf(other.getGold()));
        }
        cs.add(See.only(other), colony);
        for (Colony c : changed) cs.add(See.only(this), c);
        logger.info("Plunder of " + colony.getName() + " by " + attacker
            + ": gold=" + gold + " goods=" + taken);

        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             (taken > 0) ? "combat.colonyPlundered.enemy"
                                 : "combat.colonyPlundered.enemyGold", attacker)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", other.getNationLabel())
                .addAmount("%amount%", gold)
                .addAmount("%goods%", taken)
                .addName("%destination%", (destinations.isEmpty()) ? ""
                    : destinations.get(0).getName()));
        cs.addMessage(other,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.colonyPlundered.ours", colony)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%enemyUnit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addAmount("%amount%", gold)
                .addAmount("%goods%", taken));
        for (Player p : getGame().getLiveEuropeanPlayerList(this, other)) {
            cs.addMessage(p,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.raid.other", other)
                    .addName("%colony%", colony.getName())
                    .addStringTemplate("%colonyNation%", other.getNationLabel())
                    .addStringTemplate("%nation%", attackerNation));
        }
    }

    /**
     * Extracts a convert from a native settlement.
     *
     * @param attacker The {@code Unit} that is attacking.
     * @param is The {@code IndianSettlement} under attack.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureConvert(Unit attacker, IndianSettlement is,
                                  Random random, ChangeSet cs) {
        final Specification spec = getGame().getSpecification();
        final Player attackerPlayer = attacker.getOwner();
        final Player nativePlayer = is.getOwner();
        final StringTemplate convertNation = nativePlayer.getNationLabel();

        ServerUnit convert = (ServerUnit)getRandomMember(logger,
            "Choose convert", is.getAllUnitsList(), random);
        if (((ServerPlayer)nativePlayer).csChangeOwner(convert, attackerPlayer,
                UnitChangeType.CONVERSION, attacker.getTile(),
                cs)) { //-vis(attackerPlayer)
            convert.changeRole(spec.getDefaultRole(), 0);
            for (Goods g : convert.getCompactGoodsList()) convert.removeGoods(g);
            convert.setMovesLeft(0);
            convert.setState(Unit.UnitState.ACTIVE);
            cs.add(See.only(nativePlayer), is.getTile());
            cs.addMessage(attackerPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.newConvertFromAttack", convert)
                    .addStringTemplate("%unit%", attacker.getLabel())
                    .addStringTemplate("%enemyNation%", convertNation)
                    .addStringTemplate("%enemyUnit%", convert.getLabel()));
            attackerPlayer.invalidateCanSeeTiles();//+vis(attackerPlayer)
        }
    }

    /**
     * Captures equipment.
     *
     * @param winner The {@code Unit} that captures equipment.
     * @param loser The {@code Unit} that defended and loses equipment.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureEquip(Unit winner, Unit loser, ChangeSet cs) {
        Role role = loser.getRole();
        csLoseEquip(winner, loser, cs);
        csCaptureEquipment(winner, loser, role, cs);
    }

    /**
     * Capture equipment.
     *
     * @param winner The {@code Unit} that is capturing equipment.
     * @param loser The {@code Unit} that is losing equipment.
     * @param role The {@code Role} wrest from the loser.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureEquipment(Unit winner, Unit loser,
                                    Role role, ChangeSet cs) {
        final Player winnerPlayer = winner.getOwner();
        final Player loserPlayer = loser.getOwner();

        Role newRole = winner.canCaptureEquipment(role);
        if (newRole != null) {
            List<AbstractGoods> newGoods
                = winner.getGoodsDifference(newRole, 1);
            GoodsType goodsType = newGoods.get(0).getType(); // FIXME: generalize
            winner.changeRole(newRole, 1);

            // Currently can not capture equipment back so this only
            // makes sense for native players, and the message is
            // native specific.
            if (winnerPlayer.isIndian()) {
                StringTemplate winnerNation = winner.getApparentOwnerName();
                cs.addMessage(loserPlayer,
                              new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                               "combat.equipmentCaptured",
                                               winnerPlayer)
                                  .addStringTemplate("%nation%", winnerNation)
                                  .addNamed("%equipment%", goodsType));

                // CHEAT: Immediately transferring the captured goods
                // back to a potentially remote settlement is pretty
                // dubious.  Apparently Col1 did it.  Better would be
                // to give the capturing unit a go-home-with-plunder mission.
                IndianSettlement is = winner.getHomeIndianSettlement();
                if (is != null) {
                    for (AbstractGoods ag : newGoods) {
                        is.addGoods(ag);
                        winnerPlayer.logCheat("teleported " + ag
                            + " back to " + is.getName());
                    }
                    cs.add(See.only(winnerPlayer), is);
                }
            }
        }
    }

    /**
     * Capture a unit.
     *
     * @param winner A {@code Unit} that is capturing.
     * @param loser A {@code Unit} to capture.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csCaptureUnit(Unit winner, Unit loser, ChangeSet cs) {
        final Player loserPlayer = loser.getOwner();
        final StringTemplate loserNation = loserPlayer.getNationLabel();
        final StringTemplate loserLocation = loser.getLocation()
            .getLocationLabelFor(loserPlayer);
        final StringTemplate loserLabel = loser.getLabel();
        final Player winnerPlayer = winner.getOwner();
        final StringTemplate winnerNation = winner.getApparentOwnerName();
        final StringTemplate winnerLocation = winner.getLocation()
            .getLocationLabelFor(winnerPlayer);
        
        // Capture the unit.  There are visibility implications for
        // both players because the captured unit might be the only
        // one on its tile, and the winner might have captured a unit
        // with greater line of sight.  Remember where the loser was,
        // as it might be destroyed on capture.
        final Tile oldTile = loser.getTile();
        String key;
        if (((ServerPlayer)loserPlayer).csChangeOwner(loser, winnerPlayer,
                UnitChangeType.CAPTURE, winner.getTile(), cs)) {//-vis(both)
            loser.setMovesLeft(0);
            loser.setState(Unit.UnitState.ACTIVE);
            cs.add(See.perhaps().always(loserPlayer), oldTile);
            // Winner message post-capture when it owns the loser
            key = "combat.unitCaptured.enemy." + loser.getType().getSuffix();
            cs.addMessage(winnerPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 key, loser)
                    .addDefaultId("combat.unitCaptured.enemy")
                    .addStringTemplate("%location%", winnerLocation)
                    .addStringTemplate("%unit%", winner.getLabel())
                    .addStringTemplate("%enemyNation%", loserNation)
                    .addStringTemplate("%enemyUnit%", loserLabel));
        }
        key = "combat.unitCaptured.ours." + loser.getType().getSuffix();
        cs.addMessage(loserPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             key, oldTile)
                .addDefaultId("combat.unitCaptured.ours")
                .addStringTemplate("%location%", loserLocation)
                .addStringTemplate("%unit%", loserLabel)
                .addStringTemplate("%enemyNation%", winnerNation)
                .addStringTemplate("%enemyUnit%", winner.getLabel()));
        winnerPlayer.invalidateCanSeeTiles();//+vis(winnerPlayer)
        loserPlayer.invalidateCanSeeTiles();//+vis(loserPlayer)
        // The update of the tile of the winner tells the old owner who has
        // the unit now.  If that is out of sight, or hides its units as
        // the settlements of others do, it must forget the unit.
        if (!loser.isDisposed() && winnerPlayer.owns(loser)
            && (!loserPlayer.canSee(loser.getTile())
                || loser.getTile().hasSettlement())) {
            cs.addRemove(See.only(loserPlayer), oldTile, loser);
        }
    }

    /**
     * Damages all ships in a colony in preparation for capture.
     *
     * @param attacker The {@code Unit} that is damaging.
     * @param colony The {@code Colony} to damage ships in.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDamageColonyShips(@SuppressWarnings("unused") Unit attacker,
                                     Colony colony, ChangeSet cs) {
        boolean captureRepairing = getSpecification()
            .getBoolean(GameOptions.CAPTURE_UNITS_UNDER_REPAIR);
        List<Unit> units = transform(colony.getTile().getUnits(),
            u -> u.isNaval() && u.getOwner() == colony.getOwner()
                && !(captureRepairing && u.isDamaged()));
        if (!units.isEmpty()) {
            final Player shipPlayer = colony.getOwner();
            final Unit ship = units.get(0);
            final Location repairLocation = ship.getRepairLocation();
            StringTemplate t = StringTemplate.label(", ");
            for (Unit u : units) {
                csDamageShip(u, repairLocation, false, cs);
                t.addStringTemplate(u.getLabel());
            }
            cs.addMessage(shipPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.shipsDamaged", shipPlayer)
                    .addStringTemplate("%ships%", t)
                    .addAmount("%number%", units.size())
                    .addStringTemplate("%repairLocation%",
                        repairLocation.getLocationLabelFor(shipPlayer)));
        }
    }

    /**
     * Damage a ship through normal attack.
     *
     * @param attacker The attacker {@code Unit}.
     * @param ship The {@code Unit} which is a ship to damage.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDamageShipAttack(Unit attacker, Unit ship, ChangeSet cs) {
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        final Player shipPlayer = ship.getOwner();
        final Location shipLocation = ship.getLocation();
        final Location repair = ship.getRepairLocation();
        final StringTemplate repairLoc = repair.getLocationLabelFor(shipPlayer);
        final StringTemplate shipNation = ship.getApparentOwnerName();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipDamaged.enemy", attacker)
                .addStringTemplate("%location%",
                    shipLocation.getLocationLabelFor(attackerPlayer))
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", shipNation)
                .addStringTemplate("%enemyUnit%", ship.getLabel()));
        cs.addMessage(shipPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipDamaged.ours", ship)
                .addStringTemplate("%location%",
                    shipLocation.getLocationLabelFor(shipPlayer))
                .addStringTemplate("%unit%", ship.getLabel())
                .addStringTemplate("%enemyUnit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addStringTemplate("%repairLocation%", repairLoc));

        csDamageShip(ship, repair, true, cs);
    }

    /**
     * Damage a ship through bombard.
     *
     * @param settlement The attacker {@code Settlement}.
     * @param ship The {@code Unit} which is a ship to damage.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDamageShipBombard(Settlement settlement, Unit ship,
                                     ChangeSet cs) {
        final Player attackerPlayer = settlement.getOwner();
        final Player shipPlayer = ship.getOwner();
        final Building building = ((Colony)settlement).getStockade();
        final Location repair = ship.getRepairLocation();
        final StringTemplate repairLoc = repair.getLocationLabelFor(shipPlayer);
        final StringTemplate shipNation = ship.getApparentOwnerName();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipDamagedByBombardment.enemy",
                             settlement)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(attackerPlayer))
                .addNamed("%building%", building)
                .addStringTemplate("%enemyNation%", shipNation)
                .addStringTemplate("%enemyUnit%", ship.getLabel()));
        cs.addMessage(shipPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipDamagedByBombardment.ours", ship)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(shipPlayer))
                .addStringTemplate("%unit%", ship.getLabel())
                .addNamed("%building%", building)
                .addStringTemplate("%enemyNation%",
                    attackerPlayer.getNationLabel())
                .addStringTemplate("%repairLocation%", repairLoc));

        csDamageShip(ship, repair, true, cs);
    }

    /**
     * Damage a ship.
     *
     * @param ship The naval {@code Unit} to damage.
     * @param repair The {@code Location} to send it to.
     * @param keepTreasure If true, treasure stays aboard.  The part that
     *     is lost has already been taken off by csTreasureAtSea.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDamageShip(Unit ship, Location repair,
                              boolean keepTreasure, ChangeSet cs) {
        final Player owner = ship.getOwner();

        // Lose the goods and units aboard
        for (Goods g : ship.getCompactGoodsList()) {
            ship.remove(g);
        }
        for (Unit u : ship.getUnitList()) {
            if (keepTreasure && u.canCarryTreasure()
                && u.getTreasureAmount() > 0) continue;
            ship.remove(u);
            ((ServerUnit)u).csRemove(See.only(owner),
                null, cs);//-vis: safe, within unit
        }

        // Damage the ship and send it off for repair
        Location shipLoc = (repair instanceof Colony) ? repair.getTile()
            : repair;
        ship.damageShip(shipLoc);//-vis(player)
        cs.add(See.only(owner), (FreeColGameObject)shipLoc);
        if (repair instanceof Colony && ((Colony)repair).getOwner() != owner) {
            // Repaired in an ally's drydock: the ally sees the ship arrive.
            cs.add(See.only(((Colony)repair).getOwner()), (FreeColGameObject)shipLoc);
        }
        owner.invalidateCanSeeTiles();//+vis(player)
    }

    /**
     * Demotes a unit.
     *
     * @param winner The {@code Unit} that won.
     * @param loser The {@code Unit} that lost and should be demoted.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDemoteUnit(Unit winner, Unit loser, ChangeSet cs) {
        final Player loserPlayer = loser.getOwner();
        final StringTemplate loserNation = loser.getApparentOwnerName();
        final StringTemplate loserLocation = loser.getLocation()
            .getLocationLabelFor(loserPlayer);
        final StringTemplate loserLabel = loser.getLabel();
        final Player winnerPlayer = winner.getOwner();
        final StringTemplate winnerNation = winner.getApparentOwnerName();
        final StringTemplate winnerLocation = winner.getLocation()
            .getLocationLabelFor(winnerPlayer);
        final String suffix = loser.getType().getSuffix(); // pre-demotion value
        
        UnitTypeChange uc = loser.getUnitChange(UnitChangeType.DEMOTION);
        if (uc == null || uc.to == loser.getType()) {
            logger.warning("Demotion failed, type="
                + ((uc == null) ? "null" : "same type: " + uc.to));
            return;
        }
        loser.changeType(uc.to);//-vis(loserPlayer)
        loserPlayer.invalidateCanSeeTiles();//+vis(loserPlayer)

        String key = "combat.unitDemoted.enemy." + suffix;
        cs.addMessage(winnerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             key, winner)
                .addDefaultId("combat.unitDemoted.enemy")
                .addStringTemplate("%location%", winnerLocation)
                .addStringTemplate("%unit%", winner.getLabel())
                .addStringTemplate("%enemyNation%", loserNation)
                .addStringTemplate("%oldName%", loserLabel)
                .addStringTemplate("%enemyUnit%", loser.getLabel()));
        key = "combat.unitDemoted.ours." + suffix;
        cs.addMessage(loserPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             key, loser)
                .addDefaultId("combat.unitDemoted.ours")
                .addStringTemplate("%location%", loserLocation)
                .addStringTemplate("%oldName%", loserLabel)
                .addStringTemplate("%unit%", loser.getLabel())
                .addStringTemplate("%enemyNation%", winnerNation)
                .addStringTemplate("%enemyUnit%", winner.getLabel()));
    }

    /**
     * Destroy a colony.
     *
     * @param attacker The {@code Unit} that attacked.
     * @param colony The {@code Colony} that was attacked.
     * @param random A pseudo-random number source.
     * @param cs The {@code ChangeSet} to update.
     */
    private void csDestroyColony(Unit attacker, Colony colony, Random random,
                                 ChangeSet cs) {
        final Game game = attacker.getGame();
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        final Player colonyPlayer = colony.getOwner();
        final StringTemplate colonyNation = colonyPlayer.getNationLabel();
        final int plunder = colony.getPlunder(attacker, random);

        // Handle history and messages before colony destruction.
        cs.addHistory(colonyPlayer,
            new HistoryEvent(game.getTurn(),
                HistoryEvent.HistoryEventType.COLONY_DESTROYED, attackerPlayer)
                .addStringTemplate("%nation%", attackerNation)
                .addName("%colony%", colony.getName()));
        cs.addMessage(colonyPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.colonyBurned.ours", colony.getTile())
                .addName("%colony%", colony.getName())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addStringTemplate("%enemyUnit%", attacker.getLabel())
                .addAmount("%amount%", plunder));
        cs.addGlobalMessage(game, colonyPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.colonyBurned.other", colonyPlayer)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%nation%", colonyNation)
                .addStringTemplate("%attackerNation%", attackerNation));
        ((ServerPlayer)colonyPlayer).csLoseLocation(colony, cs);

        // Allocate some plunder.
        if (plunder > 0) {
            attackerPlayer.modifyGold(plunder);
            colonyPlayer.modifyGold(-plunder);
            cs.addPartial(See.only(attackerPlayer), attackerPlayer,
                "gold", String.valueOf(attackerPlayer.getGold()));
            cs.addPartial(See.only(colonyPlayer), colonyPlayer,
                "gold", String.valueOf(colonyPlayer.getGold()));
        }

        // Dispose of the colony and its contents.
        csDisposeSettlement(colony, cs);
    }

    /**
     * Destroys an Indian settlement.
     *
     * @param attacker The attacking {@code Unit}.
     * @param is An {@code IndianSettlement} to destroy.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csDestroySettlement(Unit attacker, IndianSettlement is,
                                     Random random, ChangeSet cs) {
        final Game game = getGame();
        final Specification spec = game.getSpecification();
        final Tile tile = is.getTile();
        final Player attackerPlayer = attacker.getOwner();
        final Player nativePlayer = is.getOwner();
        final StringTemplate attackerNation = attackerPlayer.getNationLabel();
        final StringTemplate nativeNation = nativePlayer.getNationLabel();
        final String settlementName = is.getName();
        final boolean capital = is.isCapital();
        // Other natives take what they can carry, and no gold.
        if (attackerPlayer.isIndian()) NativeRivalry.lootAll(attacker, is);
        // The survivors take their part along.
        final int fallen = is.getFallen(game.getTurn().getNumber()),
            people = fallen + is.getPeople().size(),
            plunder = (attackerPlayer.isIndian()) ? 0
                : is.getPlunder(attacker, random)
                * ((fallen > 0) ? fallen : 1) / ((fallen > 0) ? people : 1),
            left = NativeLife.csFlee((ServerPlayer)nativePlayer, is,
                                     attackerPlayer, random, cs);

        NativeNews.csFallen(is, attackerPlayer, left, cs);

        // Remaining units lose their home.
        for (Unit u : is.getOwnedUnitList()) {
            u.changeHomeIndianSettlement(null);
            cs.add(See.only(nativePlayer), u);
        }

        // Destroy the settlement, update settlement tiles.
        csDisposeSettlement(is, cs);
        if (capital) NativeLife.csNewCapital((ServerPlayer)nativePlayer, cs);
        if (attackerPlayer.isIndian()) {
            NativeRivalry.csTakeLand((ServerPlayer)attackerPlayer, tile, cs);
            NativeRivalry.csTellFallen(settlementName, capital, tile,
                                       nativePlayer, attackerPlayer, cs);
        }

        // Make the treasure train if there is treasure.
        if (plunder > 0) {
            List<UnitType> unitTypes
                = spec.getUnitTypesWithAbility(Ability.CARRY_TREASURE);
            UnitType type = getRandomMember(logger, "Choose train",
                                            unitTypes, random);
            Unit train = new ServerUnit(game, tile, attackerPlayer,
                                        type);//-vis: safe, attacker on tile
            train.setTreasureAmount(plunder);
        }

        // This is an atrocity.
        int score = spec.getInteger(GameOptions.DESTROY_SETTLEMENT_SCORE);
        HistoryEvent h = new HistoryEvent(game.getTurn(),
            HistoryEvent.HistoryEventType.DESTROY_SETTLEMENT, this)
                .addStringTemplate("%nation%", nativeNation)
                .addName("%settlement%", settlementName);
        h.setScore(score);
        cs.addHistory(attackerPlayer, h);

        // Finish with messages and history.
        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.destroySettlement.enemy", attacker)
                .addName("%settlement%", settlementName)
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%nativeNation%", nativeNation)
                .addAmount("%amount%", plunder));
        if (capital) {
            cs.addMessage(attackerPlayer,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 (nativePlayer.getUnitCount() > 0)
                                 ? "combat.destroySettlement.enemy.capital.fled"
                                 : "combat.destroySettlement.enemy.capital",
                                 attacker, nativePlayer)
                    .addStringTemplate("%leader%", nativePlayer.getChiefOfLabel())
                    .addStringTemplate("%nation%", nativeNation));
        }
        if (left > 0) {
            cs.addMessage(attackerPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "nativeRefugees.leave", attacker)
                    .addName("%settlement%", settlementName));
        }
        if (((ServerPlayer)nativePlayer).checkForDeath() == DeadCheck.IS_DEAD) {
            h = new HistoryEvent(game.getTurn(),
                HistoryEvent.HistoryEventType.DESTROY_NATION, this)
                    .addStringTemplate("%nation%", attackerNation)
                    .addStringTemplate("%nativeNation%", nativeNation);
            h.setScore(SCORE_NATION_DESTROYED);
            cs.addGlobalHistory(game, h);
        }
        cs.addAttribute(See.only(attackerPlayer), "sound",
            "sound.event.destroySettlement");
    }

    /**
     * A native settlement that is angry or hateful towards a European
     * seizes one tile of that European's loose land (land without a
     * settlement) within its territory.  Land held by the European's
     * soldiers is not taken.
     *
     * +til: Resolves the tile change.
     *
     * @param is The {@code IndianSettlement}.
     * @param cs A {@code ChangeSet} to update.
     */
    void csSeizeLooseLand(IndianSettlement is, ChangeSet cs) {
        for (Tile t : is.getTile().getSurroundingTiles(1, is.getRadius())) {
            final Player other = t.getOwner();
            if (other == null || !other.isEuropean() || !t.isLand()
                || t.getOwningSettlement() != null || !canOwnTile(t)) continue;
            Tension alarm = is.getAlarm(other);
            if (alarm == null || alarm.getLevel().ordinal()
                < Tension.Level.ANGRY.ordinal()) continue;
            t.cacheUnseen();//+til
            t.changeOwnership(this, is);//-til
            cs.add(See.perhaps(), t);
            NativeNews.csTell(this, "seized", other, t, is, cs);
            cs.addMessage(other,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "model.player.nativesSeizeLand", this,
                                 getNation())
                    .addName("%settlement%", is.getName()));
            return;
        }
    }

    /**
     * Hire a native at a settlement (2026-12-13): one of its people
     * leaves it and joins this player as a scout, warrior or mounted
     * warrior, next to the hiring unit.  The natives get the pay and
     * think a little better of the player.
     *
     * @param unit The hiring {@code Unit}, next to the settlement.
     * @param is The {@code IndianSettlement}.
     * @param kind What is hired.
     * @param price The price in gold.
     * @param pay What they get for it, already checked.
     * @param supplier The {@code Colony} where they fetch the goods.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet csHireNative(Unit unit, IndianSettlement is,
                                  NativeHire.Kind kind, int price,
                                  TradeTalk.Side pay, Colony supplier) {
        final Game game = getGame();
        final Specification spec = getSpecification();
        final ServerPlayer natives = (ServerPlayer)is.getOwner();
        final Tile tile = unit.getTile();
        ChangeSet cs = new ChangeSet();
        List<Unit> inside = is.getUnitList();
        Unit brave = inside.get(inside.size() - 1);
        ((ServerUnit)brave).csRemove(See.only(natives), is, cs);//-vis(natives)
        ServerUnit hired = new ServerUnit(game, tile, this,
            spec.getUnitType(NativeHire.AUXILIARY),
            spec.getRole(kind.getRoleId()));//-vis(this)
        hired.setMovesLeft(0);
        modifyGold(-pay.getGold());
        natives.modifyGold(pay.getGold());
        cs.addPartial(See.only(this), this,
            "gold", String.valueOf(getGold()));
        if (!pay.getGoods().isEmpty()) {
            for (AbstractGoods ag : pay.getGoods()) {
                GoodsLocation.moveGoods(supplier, ag.getType(), ag.getAmount(), is);
            }
            ((ServerIndianSettlement)is).updateWantedGoods();
            is.getTile().updateIndianSettlement(this);
            cs.add(See.only(this), supplier.getGoodsContainer());
        }
        NativeRelations.csCredit(is, this, false, NativeRelations.getCredit(is,
                price, GameOptions.ALARM_BONUS_BUY), cs);//+til
        cs.add(See.perhaps(), tile);
        cs.add(See.perhaps(), is.getTile());
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.UNIT_ADDED,
                             "nativeHire.hired", hired)
                .addStringTemplate("%unit%", hired.getLabel())
                .addName("%settlement%", is.getName())
                .addStringTemplate("%pay%", pay.getLabel()));
        invalidateCanSeeTiles();//+vis(this)
        natives.invalidateCanSeeTiles();//+vis(natives)
        return cs;
    }

    /**
     * Show an event screen to this player, the first time the event
     * happens to it in this game (2026-12-14).  AI players only have it
     * marked.
     *
     * @param event The event name (picture image.flavor.event.NAME,
     *     header event.NAME).
     * @param name An optional name for the header, or null.
     * @param cs A {@code ChangeSet} to update.
     * @return True if this was the first time.
     */
    public boolean csShowEvent(String event, String name, ChangeSet cs) {
        return csShowEvent(event, name, null, cs);
    }

    /**
     * Show an event screen in which another nation has a part: it can have
     * its own picture.
     *
     * @param event The event name.
     * @param name An optional name for the header, or null.
     * @param other The other {@code Player}, or null.
     * @param cs A {@code ChangeSet} to update.
     * @return True if this was the first time.
     */
    public boolean csShowEvent(String event, String name, Player other,
                               ChangeSet cs) {
        if (!(isEuropean() || NativePlay.isPlayed(this))
            || !addShownEvent(event)) return false;
        if (!isAI()) {
            cs.add(See.only(this),
                   new net.sf.freecol.common.networking.ShowEventMessage(event, name,
                       (other == null) ? null : other.getCultureResourceKey()));
        }
        return true;
    }

    // Forts (2026-12-13): a settlement without people that holds land.

    /**
     * A pioneer has finished a fort: put it on the map.  It holds its
     * own tile (bought or taken first when it was native land).
     *
     * +vis,til: Resolves the visibility and tile changes.
     *
     * @param tile The {@code Tile} to build on.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return The new {@code Fort}.
     */
    public Fort csBuildFort(Tile tile, Random random, ChangeSet cs) {
        for (Player p : getBorderTrouble(tile)) csBreakBorder(p, cs);
        return csPlaceFort(tile, NameCache.getFortName(this, random),
                           Fort.SMALL, "model.fort.built", cs);
    }

    /**
     * Put a fort on the map: a new one, or the wall left of an abandoned
     * settlement.  It holds its own tile, and a large fort also the free
     * land around it.
     *
     * +vis,til: Resolves the visibility and tile changes.
     *
     * @param tile The {@code Tile} to place it on.
     * @param name The fort name.
     * @param level {@link Fort#SMALL} or {@link Fort#LARGE}.
     * @param messageKey The message to the owner (with %fort%).
     * @param cs A {@code ChangeSet} to update.
     * @return The new {@code Fort}.
     */
    public Fort csPlaceFort(Tile tile, String name, int level,
                            String messageKey, ChangeSet cs) {
        final Game game = getGame();
        Fort fort = new Fort(game, this, name, tile);
        fort.setLevel(level);
        for (Tile t : tile.getSurroundingTiles(0, fort.getLineOfSight())) {
            t.cacheUnseen();//+til
        }
        cs.add(See.only(this), collectNewTiles(fort.getVisibleTileSet()));
        addSettlement(fort);
        fort.placeSettlement(true);//-vis,-til
        if (tile.getOwningSettlement() != fort) {
            tile.changeOwnership(this, fort);//-til
        }
        if (fort.isLarge()) claimFortRing(fort);
        if (game.addUsedSettlementName(name)) {
            cs.addPartial(See.all(), game, "usedSettlementNames",
                          game.getUsedSettlementNames());
        }
        cs.add(See.perhaps(), fort.getOwnedTiles());
        cs.add(See.perhaps(), tile);
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.BUILDING_COMPLETED,
                             messageKey, fort)
                .addName("%fort%", fort.getName()));
        invalidateCanSeeTiles();//+vis(this)
        return fort;
    }

    /**
     * A large fort holds the land around it: free land, our own loose
     * land, and land a European holds without a settlement; never land
     * of a settlement.
     *
     * -til: Changes tile ownership.
     *
     * @param fort The large {@code Fort}.
     */
    private void claimFortRing(Fort fort) {
        for (Tile t : fort.getTile().getSurroundingTiles(1, fort.getRadius())) {
            if (canClaimForSettlement(t)
                && (t.getOwningSettlement() == null
                    || t.getOwningSettlement() == fort)) {
                t.changeOwnership(this, fort);//-til
            }
        }
    }

    /**
     * A pioneer has finished upgrading a small fort to a large one,
     * which also holds the free land around it.
     *
     * +vis,til: Resolves the visibility and tile changes.
     *
     * @param fort The {@code Fort} to upgrade.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csUpgradeFort(Fort fort, ChangeSet cs) {
        final Tile centre = fort.getTile();
        for (Tile t : centre.getSurroundingTiles(0, fort.getLineOfSight() + 1)) {
            t.cacheUnseen();//+til
        }
        fort.upgrade();
        cs.add(See.only(this), collectNewTiles(fort.getVisibleTileSet()));
        claimFortRing(fort);
        cs.add(See.perhaps(), fort.getOwnedTiles());
        cs.add(See.perhaps(), centre);
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.BUILDING_COMPLETED,
                             "model.fort.upgraded", fort)
                .addName("%fort%", fort.getName()));
        invalidateCanSeeTiles();//+vis(this)
    }

    /**
     * A military unit at war moves into an empty fort: a European
     * takes it over, a native destroys it.  Ships of the old owner
     * docked there are damaged, or sunk if they can not be repaired.
     *
     * +vis,til: Resolves the visibility and tile changes.
     *
     * @param unit The {@code Unit} that moved in.
     * @param fort The {@code Fort}.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csTakeFort(Unit unit, Fort fort, ChangeSet cs) {
        final ServerPlayer loser = (ServerPlayer)fort.getOwner();
        final Tile tile = fort.getTile();
        for (Unit ship : transform(tile.getUnits(),
                u -> u.isNaval() && u.getOwner() == loser)) {
            Location repair = ship.getRepairLocation();
            if (repair != null) {
                loser.csDamageShip(ship, repair, false, cs);
            } else {
                loser.csSinkShip(ship, this, cs);
            }
        }
        final String name = fort.getName();
        if (isIndian()) {
            cs.addMessage(loser,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "model.fort.burned", loser)
                    .addName("%fort%", name)
                    .addStringTemplate("%nation%", getNationLabel()));
            loser.csDisposeSettlement(fort, cs);
            return;
        }
        Set<Tile> owned = fort.getOwnedTiles();
        for (Tile t : owned) t.cacheUnseen();//+til
        fort.changeOwner(this);//-vis(both),-til
        cs.add(See.only(this), collectNewTiles(fort.getVisibleTileSet()));
        cs.add(See.perhaps().always(loser), owned);
        cs.add(See.perhaps().always(loser), tile);
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "model.fort.captured", fort)
                .addName("%fort%", name));
        cs.addMessage(loser,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "model.fort.lost", loser)
                .addName("%fort%", name)
                .addStringTemplate("%nation%", getNationLabel()));
        invalidateCanSeeTiles();//+vis(this)
        loser.invalidateCanSeeTiles();//+vis(loser)
    }

    /**
     * A military unit of the owner destroys its fort.  The land it held
     * goes to a neighbouring settlement if one claims it, else it is
     * free again.
     *
     * +vis,til: Resolves the visibility and tile changes.
     *
     * @param fort The {@code Fort} to destroy.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csDestroyFort(Fort fort, ChangeSet cs) {
        final String name = fort.getName();
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.DEFAULT,
                             "model.fort.destroyed", this)
                .addName("%fort%", name));
        csDisposeSettlement(fort, cs);
    }

    /**
     * Disposes of a settlement and reassign its tiles.
     *
     * +vis,til: Resolves the whole mess.
     *
     * @param settlement The {@code Settlement} under attack.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csDisposeSettlement(Settlement settlement, ChangeSet cs) {
        final Player owner = settlement.getOwner();
        final boolean wasCapital = settlement instanceof Colony
            && ((Colony) settlement).isColonialCapital();
        final Set<Tile> owned = settlement.getOwnedTiles();

        logger.finest("Disposing of " + settlement.getName());
        for (Tile t : owned) t.cacheUnseen();//+til
        Tile centerTile = settlement.getTile();
        ServerPlayer missionaryOwner = null;
        int radius = 0;

        // Get rid of the any missionary first.
        if (settlement instanceof ServerIndianSettlement) {
            ServerIndianSettlement sis = (ServerIndianSettlement)settlement;
            if (sis.hasMissionary()) {
                missionaryOwner = (ServerPlayer)sis.getMissionary().getOwner();
                radius = sis.getMissionaryLineOfSight();
                sis.csKillMissionary(Boolean.TRUE, cs);
            }
        }
            
        // Get it off the map and off the owners list.
        settlement.exciseSettlement();//-vis(owner),-til
        owner.removeSettlement(settlement);
        if (owner.hasSettlement(settlement)) {
            throw new IllegalStateException("Still has settlement: "
                + settlement);
        }

        if (wasCapital) {
            final Colony successor = owner.getCapitalColony();
            if (successor != null) cs.add(See.perhaps().always(owner), successor.getTile());
        }

        // Reassign the tiles owned by the settlement, if possible
        ((ServerPlayer)owner).reassignTiles(owned, null);

        See vis = See.perhaps().always(owner);
        if (missionaryOwner != null) vis.except(missionaryOwner);
        cs.add(vis, owned);
        cs.addRemove(vis, centerTile, settlement);//-vis(owner)
        settlement.dispose();
        owner.invalidateCanSeeTiles();//+vis(owner)

        // Former missionary owner knows that the settlement fell.
        if (missionaryOwner != null) {
            List<Tile> surrounding = transform(centerTile.getSurroundingTiles(1, radius),
                                               t -> !owned.contains(t));
            cs.add(See.only(missionaryOwner), owned);
            cs.add(See.only(missionaryOwner), surrounding);
            cs.addRemove(See.only(missionaryOwner), centerTile, settlement);
            missionaryOwner.invalidateCanSeeTiles();//+vis(missionaryOwner)
            for (Tile t : surrounding) t.cacheUnseen(missionaryOwner);
        }

        // Recache, should only show now cleared tiles to former owner.
        for (Tile t : owned) t.cacheUnseen();
        // Center tile is special for native settlements.  Because
        // native settlement tiles are *always* cached, the cache
        // needs to be completely cleared for players that can see the
        // settlement is gone.
        if (settlement instanceof IndianSettlement) centerTile.seeTile();
        if (missionaryOwner != null) centerTile.seeTile(missionaryOwner);
    }

    /**
     * Evade a normal attack.
     *
     * @param attacker The attacker {@code Unit}.
     * @param defender A naval {@code Unit} that evades the attacker.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csEvadeAttack(Unit attacker, Unit defender, ChangeSet cs) {
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        final Location attackerLocation = attacker.getLocation();
        final Player defenderPlayer = defender.getOwner();
        final StringTemplate defenderNation = defender.getApparentOwnerName();
        final Location defenderLocation = defender.getLocation();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipEvaded.enemy", attacker)
                .addStringTemplate("%location%",
                    attackerLocation.getLocationLabelFor(attackerPlayer))
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%enemyNation%", defenderNation)
                .addStringTemplate("%enemyUnit%", defender.getLabel()));
        cs.addMessage(defenderPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipEvaded.ours", defender)
                .addStringTemplate("%location%",
                    defenderLocation.getLocationLabelFor(defenderPlayer))
                .addStringTemplate("%unit%", defender.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addStringTemplate("%enemyUnit%", attacker.getLabel()));
    }

    /**
     * Evade a bombardment.
     *
     * @param settlement The attacker {@code Settlement}.
     * @param defender A naval {@code Unit} that evades the attacker.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csEvadeBombard(Settlement settlement, Unit defender,
                                ChangeSet cs) {
        final Player attackerPlayer = settlement.getOwner();
        final Player defenderPlayer = defender.getOwner();
        final StringTemplate defenderNation = defender.getApparentOwnerName();
        final Building building = ((Colony)settlement).getStockade();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipEvadedBombardment.enemy", settlement)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(attackerPlayer))
                .addNamed("%building%", building)
                .addStringTemplate("%enemyNation%", defenderNation)
                .addStringTemplate("%enemyUnit%", defender.getLabel()));
        cs.addMessage(defenderPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipEvadedBombardment.ours", defender)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(defenderPlayer))
                .addStringTemplate("%unit%", defender.getLabel())
                .addNamed("%building%", building)
                .addStringTemplate("%enemyNation%",
                    attackerPlayer.getNationLabel()));
    }

    /**
     * Loot a ship.
     *
     * @param winner The winning naval {@code Unit}.
     * @param loser The losing naval {@code Unit}
     * @param cs A {@code ChangeSet} to update.
     */
    private void csLootShip(Unit winner, Unit loser, ChangeSet cs) {
        final Player winnerPlayer = winner.getOwner();

        List<Goods> capture = loser.getGoodsList();
        if (!capture.isEmpty() && winner.hasSpaceLeft()) {
            for (Goods g : capture) g.setLocation(null);
            // Loot left from an earlier battle between them is gone.
            final LootSession old = Session.lookup(LootSession.class,
                                                   winner, loser);
            if (old != null) old.complete(cs);
            Session.lookup(LootSession.class, winner, loser); // Forget it
            new LootSession(winner, loser, capture).register();
            cs.add(See.only(winnerPlayer),
                   new LootCargoMessage(winner, loser.getId(), capture));
        }
        loser.getGoodsContainer().removeAll();
        loser.setState(Unit.UnitState.ACTIVE);
    }

    /**
     * Treasure aboard a ship that loses or evades a fight.
     *
     * A sinking ship loses all of it, a damaged one 25-75%, and one that
     * evades an attack 1-5% but only to a ship that can loot.  Of what the
     * ship loses 10-25% sinks at once.  The rest is for the winner as far
     * as it has room, what does not fit is lost too.
     *
     * @param winner The winning (or evaded) {@code Unit}, null if a fort.
     * @param ship The {@code Unit} that lost or evaded.
     * @param crs The effects of the combat.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csTreasureAtSea(Unit winner, Unit ship,
                                 List<CombatEffectType> crs, Random random,
                                 ChangeSet cs) {
        if (ship == null || !ship.isNaval()) return;
        final boolean sunk = crs.contains(CombatEffectType.SINK_SHIP_ATTACK)
            || crs.contains(CombatEffectType.SINK_SHIP_BOMBARD);
        final boolean damaged = crs.contains(CombatEffectType.DAMAGE_SHIP_ATTACK)
            || crs.contains(CombatEffectType.DAMAGE_SHIP_BOMBARD);
        final boolean evaded = crs.contains(CombatEffectType.EVADE_ATTACK);
        if (!sunk && !damaged && !evaded) return;
        final List<Unit> treasures = transform(ship.getUnits(),
            u -> u.canCarryTreasure() && u.getTreasureAmount() > 0);
        final int total = sum(treasures, Unit::getTreasureAmount);
        if (total <= 0) return;
        // The REF has no use for treasure, its ships are for troops.
        final boolean loots = winner != null && winner.isNaval()
            && winner.canCaptureGoods() && winner.canCarryUnits()
            && !winner.getOwner().isREF();
        if (evaded && !loots) return;

        final int percent = (sunk) ? 100
            : (damaged) ? 25 + randomInt(logger, "Treasure lost", random, 51)
            : 1 + randomInt(logger, "Treasure lost", random, 5);
        final int lost = (int)((long)total * percent / 100);
        if (lost <= 0) return;
        final int sinks = 10 + randomInt(logger, "Treasure sinks", random, 16);
        final int taken = lost - (int)((long)lost * sinks / 100);

        // Take it off the ship.
        final Player shipPlayer = ship.getOwner();
        final UnitType type = treasures.get(0).getType();
        if (!sunk) {
            int todo = lost;
            for (Unit u : treasures) {
                final int n = Math.min(todo, u.getTreasureAmount());
                if (n <= 0) break;
                todo -= n;
                if (n < u.getTreasureAmount()) {
                    u.setTreasureAmount(u.getTreasureAmount() - n);
                } else {
                    ship.remove(u);
                    ((ServerUnit)u).csRemove(See.only(shipPlayer),
                        null, cs);//-vis: safe, within unit
                }
            }
            cs.add(See.only(shipPlayer), ship);
        }
        cs.addMessage(shipPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             (sunk) ? "combat.treasureLost.sunk"
                                 : "combat.treasureLost",
                             (sunk) ? ship.getTile() : ship)
                .addStringTemplate("%unit%", ship.getLabel())
                .addAmount("%amount%", lost)
                .addAmount("%kept%", total - lost));
        if (!loots || taken <= 0) return;

        // Take it aboard the winner, topping up a treasure already there.
        final Player winnerPlayer = winner.getOwner();
        final Unit old = find(winner.getUnits(), u -> u.canCarryTreasure()
            && u.getTreasureAmount() > 0);
        int room = Math.max(0, winner.getSpaceLeft()) * Unit.TREASURE_PER_HOLD;
        if (old != null) {
            room += old.getSpaceTaken() * Unit.TREASURE_PER_HOLD
                - old.getTreasureAmount();
        }
        final int captured = Math.min(taken, room);
        if (captured > 0) {
            if (old != null) {
                old.setTreasureAmount(old.getTreasureAmount() + captured);
            } else {
                final int moves = winner.getMovesLeft();
                ServerUnit.createTreasure(getGame(), winner, winnerPlayer,
                    type, captured);//-vis: safe, within unit
                winner.setMovesLeft(moves);
            }
            cs.add(See.only(winnerPlayer), winner);
        }
        cs.addMessage(winnerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             ((evaded) ? "combat.treasureTaken.evaded"
                                 : "combat.treasureTaken")
                                 + ((captured == taken) ? ".all" : ""),
                             winner)
                .addStringTemplate("%enemyUnit%", ship.getLabel())
                .addAmount("%amount%", taken)
                .addAmount("%captured%", captured)
                .addAmount("%missing%", taken - captured));
    }

    /**
     * Unit auto equips but loses equipment.
     *
     * @param attacker The {@code Unit} that attacked.
     * @param defender The {@code Unit} that defended and loses equipment.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csLoseAutoEquip(Unit attacker, Unit defender, ChangeSet cs) {
        final Player defenderPlayer = defender.getOwner();
        final StringTemplate defenderNation = defenderPlayer.getNationLabel();
        final Settlement settlement = defender.getSettlement();
        final Role role = defender.getAutomaticRole();
        final StringTemplate defenderLabel = Messages.getNationalUnitLabel(null,
            defender.getType().getId(), 1, defenderPlayer.getUnitNationLabel(),
            role.getId(), null);
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();

        // Autoequipment is not actually with the unit, it is stored
        // in the settlement of the unit.  Remove it from there.
        for (AbstractGoods ag : role.getRequiredGoodsList()) {
            settlement.removeGoods(ag);
        }

        // No special message, attacker can not distinguish auto-armed
        // from actual-armed.
        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.unitDemotedToUnarmed.enemy", attacker)
                .addStringTemplate("%location%",
                     settlement.getLocationLabelFor(attackerPlayer))
                .addStringTemplate("%unit%", attacker.getLabel())
                .addStringTemplate("%oldName%", defenderLabel)
                .addStringTemplate("%enemyNation%", defenderNation)
                .addStringTemplate("%enemyUnit%", defender.getLabel()));
        cs.addMessage(defenderPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.unitLoseAutoEquip", defender)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(defenderPlayer))
                .addStringTemplate("%unit%", defender.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation)
                .addStringTemplate("%enemyUnit%", attacker.getLabel()));
    }

    /**
     * Unit drops some equipment.
     *
     * @param winner The {@code Unit} that won.
     * @param loser The {@code Unit} that lost and loses equipment.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csLoseEquip(Unit winner, Unit loser, ChangeSet cs) {
        final Specification spec = getSpecification();
        final Player loserPlayer = loser.getOwner();
        final StringTemplate loserNation = loserPlayer.getNationLabel();
        final StringTemplate loserLocation = loser.getLocation()
            .getLocationLabelFor(loserPlayer);
        final StringTemplate loserLabel = loser.getLabel();
        final Player winnerPlayer = winner.getOwner();
        final StringTemplate winnerNation = winner.getApparentOwnerName();
        final StringTemplate winnerLocation = winner.getLocation()
            .getLocationLabelFor(winnerPlayer);
        final Role role = loser.getRole();

        Role downgrade = role.getDowngrade();
        if (downgrade != null) {
            loser.changeRole(downgrade, 1);
        } else {
            loser.changeRole(spec.getDefaultRole(), 0);
        }

        // Account for possible loss of mobility due to horses going away.
        loser.setMovesLeft(Math.min(loser.getMovesLeft(),
                                    loser.getInitialMovesLeft()));

        if (!loser.isArmed()) {
            cs.addMessage(winnerPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.unitDemotedToUnarmed.enemy", winner)
                    .addStringTemplate("%location%", winnerLocation)
                    .addStringTemplate("%unit%", winner.getLabel())
                    .addStringTemplate("%oldName%", loserLabel)
                    .addStringTemplate("%enemyNation%", loserNation)
                    .addStringTemplate("%enemyUnit%", loser.getLabel()));
            cs.addMessage(loserPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.unitDemotedToUnarmed.ours", loser)
                    .addStringTemplate("%location%", loserLocation)
                    .addStringTemplate("%oldName%", loserLabel)
                    .addStringTemplate("%unit%", loser.getLabel())
                    .addStringTemplate("%enemyNation%", winnerNation)
                    .addStringTemplate("%enemyUnit%", winner.getLabel()));
            loser.setState(Unit.UnitState.ACTIVE);
        } else {
            String key = "combat.unitDemoted.enemy."
                + loser.getType().getSuffix();
            cs.addMessage(winnerPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 key, winner)
                    .addDefaultId("combat.unitDemoted.enemy")
                    .addStringTemplate("%location%", winnerLocation)
                    .addStringTemplate("%unit%", winner.getLabel())
                    .addStringTemplate("%oldName%", loserLabel)
                    .addStringTemplate("%enemyNation%", loserNation)
                    .addStringTemplate("%enemyUnit%", loser.getLabel()));
            key = "combat.unitDemoted.ours." + loser.getType().getSuffix();
            cs.addMessage(loserPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 key, loser)
                    .addDefaultId("combat.unitDemoted.ours")
                    .addStringTemplate("%location%", loserLocation)
                    .addStringTemplate("%oldName%", loserLabel)
                    .addStringTemplate("%unit%", loser.getLabel())
                    .addStringTemplate("%enemyNation%", winnerNation)
                    .addStringTemplate("%enemyUnit%", winner.getLabel()));
        }
    }

    /**
     * Hook for when a player loses access to a location for whatever
     * reason.  Useful for disabling trade routes.
     *
     * @param loc The {@code Location} that was lost.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csLoseLocation(Location loc, ChangeSet cs) {
        for (TradeRoute tr : transform(getTradeRoutes(),
                                       r -> r.removeMatchingStops(loc))) {
            for (Unit u : tr.getAssignedUnits()) {
                u.setTradeRoute(null);
                cs.add(See.only(this), u);
            }
            cs.addMessage(this,
                new ModelMessage(ModelMessage.MessageType.GOODS_MOVEMENT,
                    "combat.tradeRouteSuspended", this)
                    .addName("%route%", tr.getName())
                    .addStringTemplate("%stop%", loc.getLocationLabel()));
            cs.add(See.only(this), tr);
        }
    }

    /**
     * Damage a building or a ship or steal some goods or gold.
     *
     * @param attacker The attacking {@code Unit}.
     * @param colony The {@code Colony} to pillage.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csPillageColony(Unit attacker, Colony colony,
                                 Random random, ChangeSet cs) {
        final Player attackerPlayer = attacker.getOwner();
        final StringTemplate attackerNation = attacker.getApparentOwnerName();
        final Player colonyPlayer = colony.getOwner();
        final StringTemplate colonyNation = colonyPlayer.getNationLabel();

        // Collect the damagable buildings, ships, movable goods.
        List<Building> buildingList = colony.getBurnableBuildings();
        List<Unit> shipList = colony.getTile().getNavalUnits();
        List<Goods> goodsList = colony.getLootableGoodsList();
        final IndianSettlement home = attacker.getHomeIndianSettlement();
        if (((home != null && home.comesForLoot(colonyPlayer))
                || NativePlay.isPlayed(attackerPlayer))
            && attacker.canCarryGoods() && attacker.hasSpaceLeft()
            && !goodsList.isEmpty()) {
            // These came for something they can use, arms before all
            final List<Goods> arms = transform(goodsList,
                g -> g.getType().getMilitary());
            if (!arms.isEmpty()) goodsList = arms;
            buildingList = Collections.<Building>emptyList();
            shipList = Collections.<Unit>emptyList();
        }

        // Pick one, with one extra choice for stealing gold.
        int pillage = randomInt(logger, "Pillage choice", random,
            buildingList.size() + shipList.size() + goodsList.size()
            + ((colony.canBePlundered()) ? 1 : 0));
        if (pillage < buildingList.size()) {
            Building building = buildingList.get(pillage);
            csDamageBuilding(building, cs);
            NativePlay.csLoot(attacker, colony, null, 0, cs);
            cs.addMessage(colonyPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.raid.building", colony)
                    .addName("%colony%", colony.getName())
                    .addNamed("%building%", building)
                    .addStringTemplate("%enemyNation%", attackerNation)
                    .addStringTemplate("%enemyUnit%", attacker.getLabel()));
        } else if (pillage < buildingList.size() + shipList.size()) {
            Unit ship = shipList.get(pillage - buildingList.size());
            if (ship.getRepairLocation() == null) {
                csSinkShipAttack(attacker, ship, cs);
            } else {
                csDamageShipAttack(attacker, ship, cs);
            }
        } else if (pillage < buildingList.size() + shipList.size()
                   + goodsList.size()) {
            Goods goods = goodsList.get(pillage - buildingList.size()
                - shipList.size());
            goods.setAmount(Math.min(goods.getAmount() / 2, 50));
            colony.removeGoods(goods);
            if (attacker.canAdd(goods)) attacker.add(goods);
            NativePlay.csLoot(attacker, colony, goods.getType(),
                              goods.getAmount(), cs);
            cs.addMessage(colonyPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.raid.goods", colony, goods)
                    .addName("%colony%", colony.getName())
                    .addAmount("%amount%", goods.getAmount())
                    .addNamed("%goods%", goods.getType())
                    .addStringTemplate("%enemyNation%", attackerNation)
                    .addStringTemplate("%enemyUnit%", attacker.getLabel()));

        } else {
            int plunder = Math.max(1, colony.getPlunder(attacker, random) / 5);
            colonyPlayer.modifyGold(-plunder);
            attackerPlayer.modifyGold(plunder);
            NativePlay.csLoot(attacker, colony, null, plunder, cs);
            cs.addPartial(See.only(colonyPlayer), colonyPlayer,
                "gold", String.valueOf(colonyPlayer.getGold()));
            cs.addMessage(colonyPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.raid.plunder", colony)
                    .addAmount("%amount%", plunder)
                    .addName("%colony%", colony.getName())
                    .addStringTemplate("%enemyNation%", attackerNation)
                    .addStringTemplate("%enemyUnit%", attacker.getLabel()));
        }
        cs.addGlobalMessage(getGame(), colonyPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.raid.other", colonyPlayer)
                .addName("%colony%", colony.getName())
                .addStringTemplate("%colonyNation%", colonyNation)
                .addStringTemplate("%nation%", attackerNation));
    }

    /**
     * Damage a building in a colony by downgrading it if possible and
     * destroying it otherwise.
     *
     * This is called as a result of pillaging, which always updates
     * the colony tile.
     *
     * @param building The {@code Building} to damage.
     * @param cs a {@code ChangeSet} value
     */
    private void csDamageBuilding(Building building, ChangeSet cs) {
        ServerColony colony = (ServerColony)building.getColony();
        Tile copied = colony.getTile().getTileToCache();
        boolean changed = false;
        BuildingType type = building.getType();
        if (type.getUpgradesFrom() == null) {
            changed = colony.ejectUnits(building, building.getUnitList());//-til
            colony.destroyBuilding(building);//-til
            changed |= building.getType().isDefenceType();
            cs.addRemove(See.only(colony.getOwner()), colony, building);//-vis: safe, buildings are ok
            building.dispose();
            // Have any abilities been removed that gate other production,
            // e.g. removing docks should shut down fishing.
            for (WorkLocation wl : transform(colony.getAllWorkLocations(),
                                             w -> !w.isEmpty() && !w.canBeWorked())) {
                changed |= colony.ejectUnits(wl, wl.getUnitList());//-til
                logger.info("Units ejected from workLocation "
                    + wl.getId() + " on loss of "
                    + building.getType().getSuffix());
            }
        } else if (building.canBeDamaged()) {
            changed = colony.ejectUnits(building, building.downgrade());//-til
            changed |= building.getType().isDefenceType();
        } else {
            return;
        }
        if (changed) colony.getTile().cacheUnseen(copied);//+til
        if (isAI()) {
            colony.firePropertyChange(Colony.REARRANGE_COLONY, true, false);
        }
    }


    /**
     * Promotes a unit.
     *
     * @param winner The {@code Unit} that won and should be promoted.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csPromoteUnit(Unit winner, ChangeSet cs) {
        final Player winnerPlayer = winner.getOwner();
        StringTemplate winnerLabel = winner.getLabel();

        UnitTypeChange uc = winner.getUnitChange(UnitChangeType.PROMOTION);
        if (uc == null || uc.to == winner.getType()) {
            logger.warning("Promotion failed, type="
                + ((uc == null) ? "null" : "same type: " + uc.to));
            return;
        }
        winner.changeType(uc.to);//-vis(winnerPlayer)
        winnerPlayer.invalidateCanSeeTiles();//+vis(winnerPlayer)

        cs.addMessage(winnerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.unitPromoted", winner)
                .addStringTemplate("%oldName%", winnerLabel)
                .addStringTemplate("%unit%", winner.getLabel()));
    }

    /**
     * Sinks all ships in a colony.
     *
     * @param attacker The attacker {@code Unit}.
     * @param colony The {@code Colony} to sink ships in.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csSinkColonyShips(Unit attacker, Colony colony, ChangeSet cs) {
        boolean captureRepairing = getSpecification()
            .getBoolean(GameOptions.CAPTURE_UNITS_UNDER_REPAIR);
        List<Unit> units = transform(colony.getTile().getUnits(),
            u -> u.isNaval() && u.getOwner() == colony.getOwner()
                && !(captureRepairing && u.isDamaged()));
        if (!units.isEmpty()) {
            final Player shipPlayer = colony.getOwner();
            final Player attackerPlayer = attacker.getOwner();
            StringTemplate t = StringTemplate.label(", ");
            for (Unit u : units) {
                csSinkShip(u, attackerPlayer, cs);
                t.addStringTemplate(u.getLabel());
            }
            cs.addMessage(shipPlayer,
                new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                                 "combat.shipsSunk", shipPlayer)
                    .addStringTemplate("%ships%", t)
                    .addAmount("%number%", units.size()));
        }
    }

    /**
     * Sinks this ship as result of a normal attack.
     *
     * @param attacker The attacker {@code Unit}.
     * @param ship The naval {@code Unit} to sink.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csSinkShipAttack(Unit attacker, Unit ship, ChangeSet cs) {
        final Player shipPlayer = ship.getOwner();
        final StringTemplate shipNation = ship.getApparentOwnerName();
        final Location shipLocation = ship.getLocation();
        final Unit attackerUnit = attacker;
        final Player attackerPlayer = attackerUnit.getOwner();
        final StringTemplate attackerNation = attackerUnit.getApparentOwnerName();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipSunk.enemy", attackerUnit)
                .addStringTemplate("%location%",
                    shipLocation.getLocationLabelFor(attackerPlayer))
                .addStringTemplate("%unit%", attackerUnit.getLabel())
                .addStringTemplate("%enemyUnit%", ship.getLabel())
                .addStringTemplate("%enemyNation%", shipNation));
        cs.addMessage(shipPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipSunk.ours", ship.getTile())
                .addStringTemplate("%location%",
                    shipLocation.getLocationLabelFor(shipPlayer))
                .addStringTemplate("%unit%", ship.getLabel())
                .addStringTemplate("%enemyUnit%", attackerUnit.getLabel())
                .addStringTemplate("%enemyNation%", attackerNation));

        csSinkShip(ship, attackerPlayer, cs);
    }

    /**
     * Sinks this ship as result of a bombard.
     *
     * @param settlement The bombarding {@code Settlement}.
     * @param ship The naval {@code Unit} to sink.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csSinkShipBombard(Settlement settlement, Unit ship,
                                   ChangeSet cs) {
        final Player attackerPlayer = settlement.getOwner();
        final Player shipPlayer = ship.getOwner();
        final StringTemplate shipNation = ship.getApparentOwnerName();
        final Building building = ((Colony)settlement).getStockade();

        cs.addMessage(attackerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipSunkByBombardment.enemy", settlement)
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(attackerPlayer))
                .addNamed("%building%", building)
                .addStringTemplate("%enemyUnit%", ship.getLabel())
                .addStringTemplate("%enemyNation%", shipNation));
        cs.addMessage(shipPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             "combat.shipSunkByBombardment.ours", ship.getTile())
                .addStringTemplate("%location%",
                    settlement.getLocationLabelFor(shipPlayer))
                .addStringTemplate("%unit%", ship.getLabel())
                .addNamed("%building%", building)
                .addStringTemplate("%enemyNation%",
                    attackerPlayer.getNationLabel()));

        csSinkShip(ship, attackerPlayer, cs);
    }

    /**
     * Sink the ship.
     *
     * @param ship The naval {@code Unit} to sink.
     * @param attackerPlayer The {@code Player} that attacked, or null
     * @param cs A {@code ChangeSet} to update.
     */
    private void csSinkShip(Unit ship, Player attackerPlayer, ChangeSet cs) {
        final Player shipPlayer = ship.getOwner();
        ((ServerUnit)ship).csRemove(See.perhaps().always(shipPlayer),
            ship.getLocation(), cs);//-vis(shipPlayer)
        shipPlayer.invalidateCanSeeTiles();//+vis(shipPlayer)
        if (attackerPlayer != null) {
            cs.addAttribute(See.only(attackerPlayer), "sound",
                            "sound.event.shipSunk");
        }
    }

    /**
     * Slaughter a unit.
     *
     * @param winner The {@code Unit} that is slaughtering.
     * @param loser The {@code Unit} to slaughter.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csSlaughterUnit(Unit winner, Unit loser, ChangeSet cs) {
        final Player winnerPlayer = winner.getOwner();
        final StringTemplate winnerNation = winner.getApparentOwnerName();
        final Location winnerLoc = (winner.isInColony()) ? winner.getColony()
            : winner.getLocation();
        final StringTemplate winnerLocation
            = winnerLoc.getLocationLabelFor(winnerPlayer);
        final Player loserPlayer = loser.getOwner();
        final StringTemplate loserNation = loser.getApparentOwnerName();
        final Location loserLoc = (loser.isInColony()) ? loser.getColony()
            : loser.getLocation();
        final StringTemplate loserLocation
            = loserLoc.getLocationLabelFor(loserPlayer);

        String key = "combat.unitSlaughtered.enemy."
            + loser.getType().getSuffix();
        cs.addMessage(winnerPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             key, winner)
                .addDefaultId("combat.unitSlaughtered.enemy")
                .addStringTemplate("%location%", winnerLocation)
                .addStringTemplate("%unit%", winner.getLabel())
                .addStringTemplate("%enemyNation%", loserNation)
                .addStringTemplate("%enemyUnit%", loser.getLabel()));
        key = "combat.unitSlaughtered.ours." + loser.getType().getSuffix();
        cs.addMessage(loserPlayer,
            new ModelMessage(ModelMessage.MessageType.COMBAT_RESULT,
                             key, loser.getTile())
                .addDefaultId("combat.unitSlaughtered.ours")
                .addStringTemplate("%location%", loserLocation)
                .addStringTemplate("%unit%", loser.getLabel())
                .addStringTemplate("%enemyNation%", winnerNation)
                .addStringTemplate("%enemyUnit%", winner.getLabel()));
        NativeStrategy.lost(loserPlayer, winnerPlayer);
        if (loserPlayer.isIndian()
            && ((ServerPlayer)loserPlayer).checkForDeath() == DeadCheck.IS_DEAD) {
            StringTemplate nativeNation = loserPlayer.getNationLabel();
            cs.addGlobalHistory(getGame(),
                new HistoryEvent(getGame().getTurn(),
                    HistoryEvent.HistoryEventType.DESTROY_NATION, winnerPlayer)
                    .addStringTemplate("%nation%", winnerPlayer.getNationLabel())
                    .addStringTemplate("%nativeNation%", nativeNation));
        }

        // Destroy unit.  Note See.only visibility used to handle the
        // case that the unit is the last at a settlement.  If
        // See.perhaps was used there, the settlement will be gone
        // when perhaps() is processed, which would erroneously make
        // the unit visible.
        ((ServerUnit)loser).csRemove((loserLoc.getSettlement() != null)
            ? See.only(loserPlayer)
            : See.perhaps().always(loserPlayer),
            loserLoc, cs);//-vis(loserPlayer)
        loserPlayer.invalidateCanSeeTiles();//+vis(loserPlayer)
    }

    /**
     * Updates the player view for each new tile on a supplied list,
     * and update a ChangeSet as well.
     *
     * @param newTiles A list of {@code Tile}s to update.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csSeeNewTiles(Collection<? extends Tile> newTiles,
                              ChangeSet cs) {
        exploreTiles(newTiles);
        cs.add(See.only(this), newTiles);
    }

    /**
     * Make a tea party modifier for the current turn.
     *
     * Public for the test suite.
     *
     * @return A tea party {@code Modifier}.
     */
    public Modifier makeTeaPartyModifier() {
        final Specification spec = getGame().getSpecification();
        final Turn turn = getGame().getTurn();
        Modifier modifier = first(spec.getModifiers(Modifier.COLONY_GOODS_PARTY));
        if (modifier != null) {
            modifier = Modifier.makeTimedModifier("model.goods.bells",
                                                  modifier, turn);
            modifier.setModifierIndex(Modifier.PARTY_PRODUCTION_INDEX);
        }
        return modifier;
    }

    /**
     * Raises the players tax rate, or handles a goods party.
     *
     * @param tax The new tax rate.
     * @param goods The {@code Goods} to use in a goods party.
     * @param accepted Whether the tax raise was accepted.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csRaiseTax(int tax, Goods goods, boolean accepted,
                           ChangeSet cs) {
        GoodsType goodsType = goods.getType();
        Colony colony = (Colony) goods.getLocation();
        int amount = Math.min(goods.getAmount(), GoodsContainer.CARGO_SIZE);

        if (accepted) {
            csSetTax(tax, cs);
            logger.info("Accepted tax raise to: " + tax);
        } else if (colony.getGoodsCount(goodsType) < amount) {
            // Player has removed the goods from the colony,
            // so raise the tax anyway.
            final int extraTax = 3; // FIXME, magic number
            csSetTax(tax + extraTax, cs);
            cs.add(See.only(this),
                   new MonarchActionMessage(Monarch.MonarchAction.FORCE_TAX,
                       StringTemplate.template(Monarch.MonarchAction.FORCE_TAX.getTextKey())
                       .addAmount("%amount%", tax + extraTax),
                       getNationId()));
            logger.info("Forced tax raise to: " + (tax + extraTax));
        } else { // Tea party
            Specification spec = getGame().getSpecification();
            colony.getGoodsContainer().saveState();
            colony.removeGoods(goodsType, amount);

            int arrears = market.getPaidForSale(goodsType)
                * spec.getInteger(GameOptions.ARREARS_FACTOR);
            Market market = getMarket();
            market.setArrears(goodsType, arrears);

            Modifier tpm = makeTeaPartyModifier();
            cs.addModifier(this, colony, tpm, true);
            cs.add(See.only(this), colony.getGoodsContainer());
            cs.add(See.only(this), market.getMarketData(goodsType));
            
            String messageId = "model.player.colonyGoodsParty."
                + goodsType.getSuffix();
            if (!Messages.containsKey(messageId)) {
                messageId = (colony.isLandLocked())
                    ? "model.player.colonyGoodsParty.landLocked"
                    : "model.player.colonyGoodsParty.harbour";
            }
            cs.addMessage(this,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 messageId, this)
                    .addName("%colony%", colony.getName())
                    .addAmount("%amount%", amount)
                    .addNamed("%goods%", goodsType));
            cs.addAttribute(See.only(this), "flush", Boolean.TRUE.toString());
            logger.info("Goods party at " + colony.getName()
                + " with: " + goods + " arrears: " + arrears);
            if (isAI()) { // Reset the goods wishes
                colony.firePropertyChange(Colony.REARRANGE_COLONY,
                                          goodsType, null);
            }
        }
    }

    /**
     * Handle the end of a session where the player has ignored a tax
     * increase demand.
     *
     * @param tax The new tax rate.
     * @param goods The {@code Goods} to use in a goods party.
     * @param cs A {@code ChangeSet} to update.
     */
    public void ignoreTax(int tax, Goods goods, ChangeSet cs) {
        csRaiseTax(tax, goods, true, cs);
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "model.player.ignoredTax", this)
                .addAmount("%amount%", tax));
    }

    /**
     * Handle the end of a session where the player has ignored an
     * offer of mercenaries.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    public void ignoreMercenaries(ChangeSet cs) {
        cs.addMessage(this,
            new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                             "model.player.ignoredMercenaries", this));
    }

    /**
     * Add an independent (non-monarch) mercenary offer to the player.
     *
     * @param price The price to charge for the mercenaries.
     * @param mercenaries A list of mercenary units.
     * @param action The monarch action that caused the offer.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csMercenaries(int price, List<AbstractUnit> mercenaries,
                              Monarch.MonarchAction action,
                              Random random, ChangeSet cs) {
        if (price <= 0 || mercenaries.isEmpty()) return;
        final int n = NameCache.getMercenaryLeaderIndex(random);
        cs.add(See.only(this),
            new MonarchActionMessage(action, StringTemplate
                .template(action.getTextKey())
                .addName("%leader%", NameCache.getMercenaryLeaderName(n))
                .addAmount("%gold%", price)
                .addStringTemplate("%mercenaries%",
                    AbstractUnit.getListLabel(", ", mercenaries)),
                Integer.toString(n)));
        new MonarchSession(this, action, mercenaries, price).register();
    }
        
    /**
     * Set the player tax rate.
     * If this requires a change to the bells bonuses, we have to update
     * the whole player (bah) because we can not yet independently update
     * the feature container.
     *
     * @param tax The new tax rate.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csSetTax(int tax, ChangeSet cs) {
        setTax(tax);
        if (recalculateBellsBonus()) {
            cs.add(See.only(this), this);
        } else {
            cs.addPartial(See.only(this), this,
                "tax", String.valueOf(this.getTax()));
        }
    }

    /**
     * Adds mercenaries that the player has accepted.
     *
     * @param mercs A list of mercenaries.
     * @param price The price to be charged for them.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csAddMercenaries(List<AbstractUnit> mercs, int price,
                                 Random random, ChangeSet cs) {
        if (checkGold(price)) {
            final Specification spec = getSpecification();
            final Predicate<AbstractUnit> isNaval = au ->
                au.getType(spec).isNaval();
            final Predicate<AbstractUnit> isLand = au ->
                !au.getType(spec).isNaval();
            List<AbstractUnit> naval = transform(mercs, isNaval);
            Tile dst;
            if (naval.isEmpty()) { // Deliver to first settlement
                dst = first(getColonies()).getTile();
                createUnits(mercs, dst, null);//-vis: safe, in colony
                cs.add(See.only(this), dst);
            } else { // Let them sail in
                dst = getEntryTile();
                loadShips(createUnits(transform(mercs, isLand), null, null),
                          createUnits(naval, dst, random),//-vis
                          null);
                invalidateCanSeeTiles();//+vis(this)
                cs.add(See.perhaps(), dst);
            }
            cs.addMessage(this,
                new ModelMessage(ModelMessage.MessageType.UNIT_ARRIVED,
                                 "model.player.mercenariesArrived", this)
                    .addStringTemplate("%location%",
                                       dst.up().getLocationLabelFor(this)));
            modifyGold(-price);
            cs.addPartial(See.only(this), this,
                          "gold", String.valueOf(this.getGold()));
        } else {
            getMonarch().setDispleasure(true);
            cs.add(See.only(this),
                   new MonarchActionMessage(Monarch.MonarchAction.DISPLEASURE,
                       StringTemplate.template(Monarch.MonarchAction.DISPLEASURE.getTextKey()),
                       getNationId()));
        }
    }

    /**
     * Make contact between two nations if necessary.
     *
     * @param other The other {@code Player}.
     * @param cs A {@code ChangeSet} to update.
     * @return True if this was a first contact.
     */
    public boolean csContact(Player other, ChangeSet cs) {
        if (hasContacted(other)) return false;

        // Must be a first contact!
        final Game game = getGame();
        Turn turn = game.getTurn();
        if (isIndian()) {
            if (other.isIndian()) {
                // Natives need no ceremony, only who plays one hears of it
                Player.makeContact(this, other);
                NativeNews.csMet(this, other, cs);
                NativeNews.csMet(other, this, cs);
            } else {
                cs.addHistory(other, new HistoryEvent(turn,
                        HistoryEvent.HistoryEventType.MEET_NATION, other)
                    .addStringTemplate("%nation%", getNationLabel()));
            }
        } else { // (serverPlayer.isEuropean)
            cs.addHistory(this, new HistoryEvent(turn,
                    HistoryEvent.HistoryEventType.MEET_NATION, other)
                .addStringTemplate("%nation%", other.getNationLabel()));
            // The first fellow Europeans met: an event screen for both.
            if (other.isEuropean() && !other.isREF() && !isREF()) {
                csShowEvent("firstEuropeanContact", null, other, cs);
                ((ServerPlayer)other).csShowEvent("firstEuropeanContact", null, this, cs);
            }
        }

        logger.finest("First contact between " + this.getId()
            + " and " + other.getId());
        return true;
    }

    /**
     * A first contact between players bound to war, as Europeans are with
     * an outlaw nation, needs no welcome or treaty: they are at war at
     * once.
     *
     * @param other The other {@code Player}.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the contact was settled so.
     */
    private boolean csBoundFirstContact(Player other, ChangeSet cs) {
        if (Player.boundStance(this, other) != Stance.WAR) return false;
        csChangeStance(Stance.WAR, other, true, cs);
        return true;
    }

    /**
     * Keep the stances of an outlaw nation to those it is bound to, also
     * in a game saved before the nation was an outlaw.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    public void csEnforceBoundStances(ChangeSet cs) {
        if (!isAlwaysAtWar()) return;
        for (Player other : getGame().getLivePlayerList(this)) {
            final Stance bound = Player.boundStance(this, other);
            if (bound != null && hasContacted(other)
                && getStance(other) != bound) {
                csChangeStance(bound, other, true, cs);
            }
        }
    }

    /**
     * How long can a player think about a first contact?  There is only a
     * limit if other people wait for it.
     *
     * @return The time in seconds.
     */
    private long getAnswerTimeout() {
        return FreeCol.getTimeout(getGame().getLivePlayerList().stream()
            .filter(p -> !p.isAI()).count() <= 1);
    }

    /**
     * Initiate first contact between this European and native player.
     *
     * @param other The native {@code Player}.
     * @param tile The {@code Tile} contact is made at if this is
     *     a first landing in the new world and it is owned by the
     *     other player.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csNativeFirstContact(Player other, Tile tile, ChangeSet cs) {
        cs.add(See.only(this),
               new FirstContactMessage(this, other, tile));
        if (NativePlay.isPlayed(other)) {
            NativeNews.csMet(other, this, cs);
            ((ServerPlayer)other).csShowEvent("firstEuropeanContact.native",
                                              null, this, cs);
        }
        csChangeStance(Stance.PEACE, other, true, cs);
        if (tile != null) {
            // Establish a diplomacy session so that if the player
            // accepts the tile offer, we can verify that the offer
            // was made.
            DiplomacySession ds = new DiplomacySession(tile.getFirstUnit(),
                tile.getOwningSettlement(), getAnswerTimeout());
            ds.register();
            ds.setAgreement(DiplomaticTrade
                .makePeaceTreaty(DiplomaticTrade.TradeContext.CONTACT,
                                 this, other));
        }
    }

    /**
     * Initiate first contact between this European and another
     * European player.
     *
     * @param unit The {@code Unit} making contact.
     * @param settlement The {@code Settlement} being contacted.
     * @param otherUnit The other {@code Unit} being contacted.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csEuropeanFirstContact(Unit unit, Settlement settlement,
                                       Unit otherUnit, ChangeSet cs) {
        DiplomacySession ds;
        Player other;
        if (settlement instanceof Colony) {
            other = settlement.getOwner();
            ds = DiplomacySession.findContactSession(unit, settlement);
        } else if (otherUnit != null) {
            other = otherUnit.getOwner();
            ds = DiplomacySession.findContactSession(unit, otherUnit);
        } else {
            throw new RuntimeException("Non-null settlement (" + settlement
                + ") or other unit (null) required");
        }
        // Ongoing contact, no action required.  It may be about a unit
        // that is lost or captured since, so look for the players as well.
        if (ds != null || DiplomacySession.isUnderway(this, other)) return;
        if (csBoundFirstContact(other, cs)) return;

        // Initial agreement goes first to this player
        DiplomaticTrade agreement = DiplomaticTrade
            .makePeaceTreaty(DiplomaticTrade.TradeContext.CONTACT, this, other);
        final long timeout = getAnswerTimeout();
        DiplomacySession session = (settlement == null)
            ? new DiplomacySession(unit, otherUnit, timeout)
            : new DiplomacySession(unit, settlement, timeout);
        session.register();
        session.setAgreement(agreement);
        cs.add(See.only(this), session.getMessage(this));
        unit.setMovesLeft(0);
        cs.addPartial(See.only(this), unit,
            "movesLeft", String.valueOf(unit.getMovesLeft()));
        logger.info("New European contact for " + unit
            + ", with session: " + session.getKey());
    }

    /**
     * Change the owner of a unit or dispose of it if the change is
     * impossible.  Move the unit to a new location if necessary.
     * Also handle disappearance of any carried units that will now be
     * invisible to the new owner.
     *
     * -vis(owner,newOwner)
     *
     * @param unit The {@code Unit} to change ownership of.
     * @param newOwner The new owning {@code Player}.
     * @param change An optional accompanying change type.
     * @param loc A optional new {@code Location} for the unit.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the new owner can have this unit.
     */
    public boolean csChangeOwner(Unit unit, Player newOwner, String change,
                                 Location loc, ChangeSet cs) {
        if (newOwner == this) return true; // No transfer needed

        final Tile oldTile = unit.getTile();
        if (change != null) {
            UnitType mainType = unit.getType();
            UnitTypeChange uc;
            if ((uc = unit.getUnitChange(change, null, newOwner)) == null) {
                ; // mainType is unchanged
            } else if (uc.isAvailableTo(newOwner)) {
                mainType = uc.to;
            } else { // Can not have this unit.
                logger.warning("Change type/owner failed for " + unit
                    + " -> " + newOwner + "(" + change + "/" +  uc + ")");
                ((ServerUnit)unit).csRemove(See.perhaps().always(this),
                    oldTile, cs);
                return false;
            }

            for (Unit u : unit.getUnitList()) {
                if ((uc = u.getUnitChange(change, null, newOwner)) == null) {
                    ; // no change for this passenger
                } else if (uc.isAvailableTo(newOwner)) {
                    if (uc.to != u.getType() && !u.changeType(uc.to)) {
                        logger.warning("Type change failure: " + u
                            + " -> " + uc.to);
                    }
                } else {
                    logger.warning("Change type/owner failed for cargo " + u
                        + " -> " + newOwner + "(" + change + "/" + uc + ")");
                    ((ServerUnit)u).csRemove(See.only(this), unit, cs);
                }
            }

            unit.changeOwner(newOwner);
            if (mainType != unit.getType() && !unit.changeType(mainType)) {
                logger.warning("Type change failure: " + unit
                    + " -> " + mainType);
                return false;
            }
        } else {
            unit.changeOwner(newOwner);
        }
        if (loc != null) unit.setLocation(loc);
        if (unit.isCarrier()) {
            cs.addRemoves(See.only(this), unit, unit.getUnitList());
        }
        cs.add(See.only(newOwner),
               ((ServerPlayer)newOwner).exploreForUnit(unit));
        // Their old nation forgets them, whoever sees them now
        if (isIndian()) cs.addRemove(See.only(this), oldTile, unit);
        return true;
    }


    /**
     * Can natives take goods that they were refused?
     *
     * @param natives The native {@code ServerPlayer}.
     * @param unit Their {@code Unit}.
     * @param colony The {@code Colony}.
     * @param type The {@code GoodsType} asked for.
     * @param amount The amount.
     * @return True if they are raiders, and nobody armed stands guard.
     */
    private static boolean isStolen(ServerPlayer natives, Unit unit,
                                    Colony colony, GoodsType type, int amount) {
        return natives.isIndian() && NativeCharacter.of(natives).isRaider()
            && colony.getGoodsCount(type) >= amount
            && unit.getSpaceLeft() > 0
            && !any(colony.getTile().getUnits(),
                    u -> u.isOffensiveUnit() && !u.isNaval());
    }

    /**
     * Accept the native demand at a players colony.
     *
     * @param demandPlayer The {@code ServerPlayer} that is demanding.
     * @param unit The {@code Unit} that demanded.
     * @param colony The {@code Colony} that was demanded of.
     * @param type The {@code GoodsType} demanded, or null for gold.
     * @param amount The amount demanded.
     * @param result The result of the demand.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csCompleteNativeDemand(ServerPlayer demandPlayer,
                                       Unit unit, Colony colony,
                                       GoodsType type, int amount,
                                       IndianDemandAction result,
                                       ChangeSet cs) {
        // Raiders take what is refused, unless someone armed is there.
        final boolean stolen = result != IndianDemandAction.INDIAN_DEMAND_ACCEPT
            && type != null && isStolen(demandPlayer, unit, colony, type, amount);

        // Always inform the demander of the result.
        if (NativePlay.isPlayed(demandPlayer)) {
            NativePlay.csDemandAnswer(demandPlayer, colony, type, amount,
                (stolen) ? "taken"
                    : (result == IndianDemandAction.INDIAN_DEMAND_ACCEPT) ? "paid"
                    : "refused", cs);
        } else {
            cs.add(See.only(demandPlayer),
                   new IndianDemandMessage(unit, colony, type, amount)
                       .setResult((stolen) ? IndianDemandAction.INDIAN_DEMAND_ACCEPT
                           : result));
        }

        if (stolen) {
            GoodsContainer.moveGoods(colony.getGoodsContainer(), type, amount,
                                     unit.getGoodsContainer());
            cs.add(See.only(this), colony.getGoodsContainer());
            cs.add(See.only(demandPlayer), unit.getGoodsContainer());
            cs.addMessage(this,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "model.colony.nativesStole", colony, type)
                    .addStringTemplate("%nation%", demandPlayer.getNationLabel())
                    .addName("%colony%", colony.getName())
                    .addAmount("%amount%", amount)
                    .addNamed("%goods%", type));
            logger.info("Native theft: " + unit + " takes " + amount + " "
                + type.getSuffix() + " from " + colony.getName());

        } else if (result == IndianDemandAction.INDIAN_DEMAND_ACCEPT) {
            if (type == null) {
                this.modifyGold(-amount);
                demandPlayer.modifyGold(amount);
                cs.addPartial(See.only(this), this,
                    "gold", String.valueOf(this.getGold()));
                cs.addPartial(See.only(demandPlayer), demandPlayer,
                    "gold", String.valueOf(demandPlayer.getGold()));
            } else {
                GoodsContainer colonyContainer = colony.getGoodsContainer(),
                    unitContainer = unit.getGoodsContainer();
                GoodsContainer.moveGoods(colonyContainer, type, amount,
                                         unitContainer);
                cs.add(See.only(this), colonyContainer);
                cs.add(See.only(demandPlayer), unitContainer);
            }
            
            // FIXME: One day the AI should decide what it does with tension
            int difficulty = getSpecification()
                .getInteger(GameOptions.NATIVE_DEMANDS);
            int tension = -(5 - difficulty) * 50;
            ServerIndianSettlement sis = (ServerIndianSettlement)
                unit.getHomeIndianSettlement();
            if (sis == null) {
                demandPlayer.csModifyTension(this, tension, NativeDeed.HELP, cs);
            } else {
                NativeRelations.csCredit(sis, this, true, -tension, cs);
            }
        }
    }

    /**
     * Process European diplomacy according to an agreement.
     *
     * @param session The {@code DiplomacySession} underway.
     * @param agreement The {@code DiplomaticTrade} to consider.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csDiplomacy(DiplomacySession session,
                            DiplomaticTrade agreement, ChangeSet cs) {
        agreement.incrementVersion();
        TradeStatus status = agreement.getStatus();
        csInciteRefusals(session, agreement, status, cs);
        switch (status) {
        case PROPOSE_TRADE:
            session.setAgreement(agreement);
            ServerPlayer otherPlayer = session.getOtherPlayer(this);
            cs.add(See.only(otherPlayer), session.getMessage(otherPlayer));
            break;
        case ACCEPT_TRADE:
            session.complete(true, cs);
            break;
        case REJECT_TRADE: default:
            session.complete(false, cs);
            break;
        }
    }

    /**
     * Refusing a proposed war declaration, for money or as a favour,
     * costs goodwill: whoever proposed it takes it badly, and the one
     * refusing cools a little too.  A refusal is a rejected proposal
     * or a counter proposal without the war declaration.
     *
     * @param session The {@code DiplomacySession} underway.
     * @param agreement This player's answer.
     * @param status The status of the answer.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csInciteRefusals(DiplomacySession session,
                                  DiplomaticTrade agreement,
                                  TradeStatus status, ChangeSet cs) {
        if (status == TradeStatus.ACCEPT_TRADE) return; // Goodwill on success
        final ServerPlayer proposer = session.getOtherPlayer(this);
        if (proposer == null || proposer == this) return;
        for (InciteTradeItem ti : session.getProposedIncites()) {
            final Player victim = ti.getVictim();
            final boolean kept = status == TradeStatus.PROPOSE_TRADE
                && any(agreement.getItems(), i -> i instanceof InciteTradeItem
                    && i.getVictim() == victim && i.getSource() == ti.getSource());
            if (kept) continue;
            proposer.csModifyTension(this, Tension.INCITE_REFUSED_BADWILL, cs);//+til
            csModifyTension(proposer, Tension.INCITE_REFUSED_BADWILL_OTHER, cs);//+til
            cs.addMessage(proposer,
                new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                 "model.diplomacy.inciteRefused", this)
                    .addStringTemplate("%nation%", getNationLabel())
                    .addStringTemplate("%victim%", victim.getNationLabel()));
            logger.info("Incite against " + victim.getName() + " refused by "
                + getName() + ", proposed by " + proposer.getName());
        }
    }

    /**
     * Things to do just before ending the turn for a player.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    public void csEndTurn(ChangeSet cs) {
        // Add free buildings.  LaSalle grants these directly, but
        // colonies can become eligible for a free building when
        // captured, or the building is destroyed by natives,
        // disasters, pirates?, etc.  We decided this was best done at
        // the end of turn:
        //   * Col1 allows you to remove units from a freshly captured
        //     colony so it is *not* eligible for a stockade, allowing
        //     you to sidestep the abandonment restriction.  The stockade
        //     appears after you close the colony panel that pops up on
        //     capture, but that level of GUI coupling is undesirable.
        //   * A bit of delay seems sensible, as it allows the colonists
        //     some time to do the building
        //
        for (BuildingType bt : getFreeBuildingTypes()) {
            for (Colony c : getColonyList()) {
                ((ServerColony)c).csFreeBuilding(bt, cs);
            }
        }
    }


    // Implement TurnTaker

    /**
     * Foreign powers help this rebel in steps, as the bells for the
     * intervention ring: first gold and arms, then warships, at last an
     * army.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csForeignAid(Random random, ChangeSet cs) {
        final Specification spec = getSpecification();
        final int total = spec.getInteger(GameOptions.INTERVENTION_BELLS);
        final WarStatus war = getWar();
        if (interventionBells < 0 || getConnectedPortList().isEmpty()) return;
        if (war != null) {
            for (int step = war.get(WarStatus.Field.AID_STEP);
                 step < WarStatus.AID_STEPS - 1
                     && interventionBells >= WarStatus.getAidBells(step, total);
                 step++) {
                if (step == 0) csAidSupplies(cs); else csAidShips(random, cs);
                war.set(WarStatus.Field.AID_STEP, step + 1);
            }
        }
        if (interventionBells >= total) csAidArmy(random, cs);
    }

    /** The arms that come with the first foreign aid. */
    private static final int AID_MUSKETS = 300, AID_HORSES = 100;

    /** The warships that come with the second foreign aid. */
    private static final int AID_SHIPS = 2;

    /**
     * The first foreign aid: gold and arms.
     *
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAidSupplies(ChangeSet cs) {
        final Specification spec = getSpecification();
        final int gold = 2 * spec.getInteger(GameOptions.WAR_SUPPORT_GOLD);
        modifyGold(gold);
        cs.addPartial(See.only(this), this,
            "gold", String.valueOf(this.getGold()));
        final int muskets = deliverAid(
            spec.getGoodsType("model.goods.muskets"), AID_MUSKETS, cs);
        final int horses = deliverAid(
            spec.getGoodsType("model.goods.horses"), AID_HORSES, cs);
        cs.addMessage(this,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.foreignAid.supplies", this)
                .addAmount("%gold%", gold)
                .addAmount("%muskets%", muskets)
                .addAmount("%horses%", horses));
        logger.info("Foreign aid for " + getSuffix() + ": gold and arms");
    }

    /**
     * Bring goods to the colonies, the large ones first, as far as there
     * is room for them.
     *
     * @param type The {@code GoodsType} to deliver.
     * @param amount The amount to deliver.
     * @param cs A {@code ChangeSet} to update.
     * @return The amount delivered.
     */
    private int deliverAid(GoodsType type, int amount, ChangeSet cs) {
        if (type == null) return 0;
        int left = amount;
        for (Colony colony : sort(getColonies(),
                Comparator.comparingInt(Colony::getUnitCount).reversed())) {
            final int n = Math.min(left, colony.getWarehouseCapacity()
                                       - colony.getGoodsCount(type));
            if (n <= 0) continue;
            colony.addGoods(type, n);
            cs.add(See.only(this), colony);
            if ((left -= n) <= 0) break;
        }
        return amount - left;
    }

    /**
     * The second foreign aid: warships.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAidShips(Random random, ChangeSet cs) {
        final Specification spec = getSpecification();
        final Tile entry = getAidEntry(random);
        final List<Unit> ships = createUnits(List.of(new AbstractUnit(
                    spec.getUnitType("model.unit.frigate"),
                    Specification.DEFAULT_ROLE_ID, AID_SHIPS)),
            entry, random);//-vis(this)
        for (Unit u : ships) addInterventionUnit(u);
        csAidSighted(ships.get(0), entry, cs);
        cs.addMessage(this,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.foreignAid.ships", this)
                .addAmount("%number%", ships.size()));
        logger.info("Foreign aid for " + getSuffix() + ": " + ships.size()
            + " ships at " + entry);
    }

    /**
     * Show the ships of the foreign aid, and all that they see. The tiles
     * around them may be known already, but what is on them is not.
     *
     * @param ship A new {@code Unit} at sea.
     * @param entry The {@code Tile} where it appears.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAidSighted(Unit ship, Tile entry, ChangeSet cs) {
        exploreForUnit(ship);
        final Set<Tile> seen = new HashSet<>(ship.getVisibleTileSet());
        seen.remove(entry);
        invalidateCanSeeTiles();//+vis(this)
        cs.add(See.only(this), seen);
        cs.add(See.perhaps(), entry);
    }

    /**
     * Where does foreign aid appear?
     *
     * @param random A pseudo-random number source.
     * @return A safe {@code Tile} at sea near a random port.
     */
    private Tile getAidEntry(Random random) {
        final Tile port = getRandomMember(logger, "Intervention port",
            getConnectedPortList(), random).getTile();
        return getGame().getMap().searchCircle(port,
            GoalDeciders.getSimpleHighSeasGoalDecider(),
            port.getHighSeasCount()+1).getSafeTile(this, random);
    }

    /**
     * The last foreign aid: the intervention force.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    private void csAidArmy(Random random, ChangeSet cs) {
        interventionBells = Integer.MIN_VALUE;
        
        // Enter near a port.
        Tile entry = getAidEntry(random);
        
        // Create the force.
        Force ivf = getMonarch().getInterventionForce();
        List<Unit> land = createUnits(ivf.getLandUnitsList(),
                                      entry, random);//-vis(this)
        List<Unit> naval = createUnits(ivf.getNavalUnitsList(),
                                       entry, random);//-vis(this)
        List<Unit> leftOver = loadShips(land, naval, random);//-vis(this)
        for (Unit unit : leftOver) {
            // no use for left over units
            logger.warning("Disposing of left over unit " + unit);
            unit.setLocationNoUpdate(null);//-vis: safe, off map
            unit.dispose();//-vis: safe, never sighted
        }
        // Remembered so the force can withdraw if the rebellion fails.
        for (Unit u : land) if (!u.isDisposed()) addInterventionUnit(u);
        for (Unit u : naval) if (!u.isDisposed()) addInterventionUnit(u);
        csAidSighted(naval.get(0), entry, cs);
        cs.addMessage(this,
            new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                             "model.player.interventionForceArrives",
                             this));
        logger.info("Intervention force (" + naval.size() + " naval, "
            + land.size() + " land, "
            + leftOver.size() + " left over) arrives at " + entry);
    }

    /**
     * New turn for this player.
     *
     * @param random A {@code Random} number source.
     * @param lb A {@code LogBuilder} to log to.
     * @param cs A {@code ChangeSet} to update.
     */
    @Override
    public void csNewTurn(Random random, LogBuilder lb, ChangeSet cs) {
        lb.add("PLAYER ", getName(), ": ");
        final Game game = getGame();
        final Specification spec = getSpecification();
        int oldImmigration = getImmigration(), oldLiberty = getLiberty(),
            newSoL = 0, newImmigration = 0, newLiberty = 0;

        // Settlements
        List<Settlement> settlements = getSettlementList();
        for (Settlement settlement : settlements) {
            ((TurnTaker)settlement).csNewTurn(random, lb, cs);
            newSoL += settlement.getSonsOfLiberty();
        }

        int numberOfSettlements = settlements.size();
        if (numberOfSettlements > 0) {
            newSoL = newSoL / numberOfSettlements;
            if (oldSoL / 10 != newSoL / 10) {
                String key = (newSoL > oldSoL)
                    ? "model.player.soLIncrease"
                    : "model.player.soLDecrease";
                cs.addMessage(this,
                    new ModelMessage(MessageType.SONS_OF_LIBERTY, key, this)
                        .addAmount("%oldSoL%", oldSoL)
                        .addAmount("%newSoL%", newSoL));
            }
            oldSoL = newSoL; // Remember SoL for check changes at next turn.
        }
        newImmigration = getImmigration() - oldImmigration;
        newLiberty = getLiberty() - oldLiberty;
        
        // Units.
        for (Unit unit : getUnitSet()) {
            try {
                ((TurnTaker)unit).csNewTurn(random, lb, cs);
            } catch (ClassCastException cce) {
                logger.log(Level.SEVERE, "Not a ServerUnit: " + unit.getId(),
                           cce);
            }
        }

        // Europe.
        if (europe != null) {
            ((TurnTaker)europe).csNewTurn(random, lb, cs);
            modifyImmigration(europe.getImmigration(newImmigration));
            newImmigration = getImmigration() - oldImmigration;
        }

        if (isEuropean()) {
            csRoadGoodwill(cs);

            // Auto-emigrate if selection not allowed.
            if (!hasAbility(Ability.SELECT_RECRUIT)) {
                while (checkEmigrate()) {
                    csEmigrate(MigrationType.getUnspecificSlot(),
                               MigrationType.NORMAL, random, cs);
                }
            }

            // Update liberty and immigration
            if (newImmigration != 0) {
                cs.addPartial(See.only(this), this,
                              "immigration", String.valueOf(getImmigration()));
            }
            if (newLiberty != 0) {
                cs.addPartial(See.only(this), this,
                              "liberty", String.valueOf(getLiberty()));
            }

            if (spec.getBoolean(GameOptions.ENABLE_UPKEEP)) {
                csPayUpkeep(random, cs);
            }

            int disaster = spec.getPercentage(GameOptions.NATURAL_DISASTERS);
            if (disaster > 0) {
                csNaturalDisasters(random, cs, disaster);
            }

            if (isRebel()) csForeignAid(random, cs);

            // Generate warnings once everything is stabilized
            for (Colony c : getColonyList()) {
                ((ServerColony)c).csNewTurnWarnings(random, lb, cs);
            }
        }

        // Update stances
        while (!stanceDirty.isEmpty()) {
            Player s = stanceDirty.remove(0);
            Stance sta = getStance(s);
            boolean war = sta == Stance.WAR;
            if (sta == Stance.UNCONTACTED) continue;
            for (Player p : game.getLiveEuropeanPlayerList(this)) {
                if (p == s || !p.hasContacted(this)
                    || !p.hasContacted(s)) continue;
                if (isIndian() && s.isIndian()) {
                    // Everybody hears of it, but once: the first of the two
                    // tells.  A cease-fire is for them to know.
                    if (getId().compareTo(s.getId()) > 0
                        || sta == Stance.CEASE_FIRE) continue;
                    cs.addStance(See.only(p), this, sta, s);
                    cs.addMessage(p,
                        new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                         "nativeRivalry." + sta.getKey(),
                                         this, getNation())
                            .addStringTemplate("%nation%", getNationLabel())
                            .addStringTemplate("%other%", s.getNationLabel()));
                    continue;
                }
                if (p.hasAbility(Ability.BETTER_FOREIGN_AFFAIRS_REPORT)
                    || war) {
                    cs.addStance(See.only(p), this, sta, s);
                    cs.addMessage(p,
                        new ModelMessage(MessageType.FOREIGN_DIPLOMACY,
                                         sta.getOtherStanceChangeKey(), this)
                            .addStringTemplate("%attacker%", getNationLabel())
                            .addStringTemplate("%defender%", s.getNationLabel()));
                }
            }
        }
    }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(64);
        sb.append("[ServerPlayer ").append(getId())
            .append(' ').append(getName())
            .append(']');
        return sb.toString();
    }
}
