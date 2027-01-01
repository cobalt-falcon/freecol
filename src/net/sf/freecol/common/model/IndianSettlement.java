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

package net.sf.freecol.common.model;

import static net.sf.freecol.common.util.CollectionUtils.accumulateToMap;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.count;
import static net.sf.freecol.common.util.CollectionUtils.descendingIntegerComparator;
import static net.sf.freecol.common.util.CollectionUtils.first;
import static net.sf.freecol.common.util.CollectionUtils.flatten;
import static net.sf.freecol.common.util.CollectionUtils.forEachMapEntry;
import static net.sf.freecol.common.util.CollectionUtils.isNotNull;
import static net.sf.freecol.common.util.CollectionUtils.iterable;
import static net.sf.freecol.common.util.CollectionUtils.none;
import static net.sf.freecol.common.util.CollectionUtils.sort;
import static net.sf.freecol.common.util.CollectionUtils.sum;
import static net.sf.freecol.common.util.CollectionUtils.transform;
import static net.sf.freecol.common.util.RandomUtils.getRandomMember;
import static net.sf.freecol.common.util.RandomUtils.randomInt;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Constants.IntegrityType;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.LogBuilder;


/**
 * Represents an Indian settlement.
 */
public class IndianSettlement extends Settlement implements TradeLocation {

    private static final Logger logger = Logger.getLogger(IndianSettlement.class.getName());

    public static final String TAG = "indianSettlement";

    /** The level of contact between a player and this settlement. */
    public static enum ContactLevel {
        UNCONTACTED,     // Nothing known other than location?
        CONTACTED,       // Name, wanted-goods now visible
        VISITED,         // Skill now known
        SCOUTED          // Scouting bonus consumed
    };


    /** The maximum number of wanted goods. */
    public static final int WANTED_GOODS_COUNT = 3;

    /** Radius of native tales map reveal. */
    public static final int TALES_RADIUS = 6;

    /** Do not sell less than this amount of goods. */
    public static final int TRADE_MINIMUM_SIZE = 20;

    /** Do not buy goods when the price is this low. */
    public static final int TRADE_MINIMUM_PRICE = 3;

    public static final int GOODS_BASE_PRICE = 12;

    /** The least they ask for raw goods and food, as part of the base price. */
    private static final int RAW_WORK = 3, FOOD_WORK = 6;

    /** The amount of goods a brave can produce a single turn. */
    //private static final int WORK_AMOUNT = 5;

    /**
     * The amount of raw material that should be available before
     * producing manufactured goods.
     */
    public static final int KEEP_RAW_MATERIAL = 50;

    /**
     * Generate gifts from goods that exceed KEEP_RAW_MATERIAL +
     * GIFT_THRESHOLD.
     */
    public static final int GIFT_THRESHOLD = 25;

    /** The minimum gift amount. */
    public static final int GIFT_MINIMUM = 10;

    /** The maximum gift amount. */
    public static final int GIFT_MAXIMUM = 80;


    /**
     * This is the skill that can be learned by Europeans at this
     * settlement.  At the server side its value will be null when the
     * skill has already been taught to a European.  At the client
     * side the value null is also possible in case the player hasn't
     * checked out the settlement yet.
     */
    protected UnitType learnableSkill = null;

    /** The goods this settlement wants. */
    protected final List<GoodsType> wantedGoods = emptyWantedGoods();

    /**
     * A map that tells if a player has spoken to the chief of this settlement.
     *
     * At the client side, only the information regarding the player
     * on that client should be included.
     */
    protected final java.util.Map<Player, ContactLevel> contactLevels
        = new HashMap<>();

    /** How much each player bothers these people.  Server only. */
    private final java.util.Map<Player, Annoyance> annoyances
        = new HashMap<>();

    /** The number of the turn a player last saw the alarm towards it. */
    private final java.util.Map<Player, Integer> alarmTurns
        = new java.util.concurrent.ConcurrentHashMap<>();

    /** Units that belong to this settlement. */
    protected final List<Unit> ownedUnits = new ArrayList<>();

    /** The missionary at this settlement. */
    protected Unit missionary = null;

    /** The three sizes of a native settlement. */
    public static final String SMALL = "small", MEDIUM = "medium", LARGE = "large";

    /**
     * The size of this settlement: small, medium or large.  It sets its
     * territory (radius 1 for small, 2 for medium and large), its
     * population and how it looks.  Null in an older save until the
     * server assigns sizes after loading.
     */
    private String settlementSize = null;

    /** The division of the work, for the turn and people below. */
    private NativeWork work = null;
    private int workTurn = -1, workers = -1;

    /** Last observed size, kept in client and fog-of-war copies. */
    private String appearanceSize;

    /**
     * Is a string one of the three sizes?
     *
     * @param size The string.
     * @return True for small, medium or large.
     */
    public static boolean isSize(String size) {
        return SMALL.equals(size) || MEDIUM.equals(size) || LARGE.equals(size);
    }

    /**
     * The size of this settlement.  An older settlement without one is
     * sized by its old type: camps small, villages medium, cities large.
     *
     * @return The size: small, medium or large.
     */
    public String getSettlementSize() {
        if (settlementSize != null) return settlementSize;
        if (appearanceSize != null && getType() == null) return appearanceSize;
        return legacySize(getType());
    }

    /**
     * Does this settlement have a size of its own (and not one guessed
     * from an older save)?
     *
     * @return True if the size was set.
     */
    public boolean hasSettlementSize() {
        return settlementSize != null;
    }

    /**
     * Set the size of this settlement.
     *
     * @param size The size: small, medium or large.
     */
    public void setSettlementSize(String size) {
        this.settlementSize = (isSize(size)) ? size : null;
    }

    /**
     * The size an older settlement type stood for.
     *
     * @param type The {@code SettlementType}.
     * @return The size.
     */
    public static String legacySize(SettlementType type) {
        if (type == null) return SMALL;
        String id = type.getId();
        return (id.contains("inca") || id.contains("aztec") || id.contains("city"))
            ? LARGE
            : (id.contains("village")) ? MEDIUM : SMALL;
    }

    /**
     * The territory radius of a settlement of a size: small 1, medium and
     * large 2, capital or not.
     *
     * @param size The size.
     * @return The radius.
     */
    public static int radiusOf(String size) {
        return (SMALL.equals(size)) ? 1 : 2;
    }

    /**
     * The population a settlement of a size starts with at least.
     *
     * @param size The size.
     * @return The minimum population.
     */
    public static int minimumPopulationOf(String size) {
        return (LARGE.equals(size)) ? 8 : (MEDIUM.equals(size)) ? 5 : 3;
    }

    /**
     * The population a settlement of a size starts with at most.  A camp
     * with more people is a village, and a village with more a city; a
     * city has no limit.
     *
     * @param size The size.
     * @return The maximum population.
     */
    public static int maximumPopulationOf(String size) {
        return (LARGE.equals(size)) ? 12 : (MEDIUM.equals(size)) ? 8 : 5;
    }

    /**
     * The message key of a size's name: camp, village, city.
     *
     * @param size The size.
     * @param plural Plural (lower case) or the name.
     * @return The message key.
     */
    public static String sizeNameKey(String size, boolean plural) {
        return "model.settlement.native." + (isSize(size) ? size : SMALL)
            + ((plural) ? ".plural" : ".name");
    }

    /**
     * The size most of a nation's settlements have: village for a nation
     * of fewer, larger settlements, camp otherwise.
     *
     * @param nation The {@code Nation}.
     * @return The usual size.
     */
    public static String usualSize(Nation nation) {
        return (nation != null && Nation.FEWER_LARGER.equals(nation.getSettlementPattern()))
            ? MEDIUM : SMALL;
    }

    /** @return The message key of this settlement's kind (camp, village, city). */
    public String getSizeNameKey() {
        return sizeNameKey(getSettlementSize(), false);
    }

    /** @return The minimum population of this settlement. */
    public int getMinimumPopulation() {
        return minimumPopulationOf(getSettlementSize());
    }

    /** @return The most people this settlement starts with. */
    public int getMaximumPopulation() {
        return maximumPopulationOf(getSettlementSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getRadius() {
        return radiusOf(getSettlementSize());
    }

    /** Return the public size band, retaining the last observation in client/fog copies. */
    public String getAppearanceSize() {
        // A newly explored owned tile may refer to a village that has not
        // itself been seen. Tile.copyIn deliberately creates an id-only
        // settlement for that reference, with no owner/type/population yet.
        if (settlementSize != null) return settlementSize;
        if (appearanceSize != null) return appearanceSize;
        return (getType() == null) ? SMALL : legacySize(getType());
    }

    /**
     * How much people have hunted around here: one for each of them in
     * a turn.  It makes nomads move on.
     */
    private int hunted = 0;

    /** How long the people killed in attacks count, in turns. */
    public static final int FALLEN_TURNS = 10;

    /** The turns in which people were killed here in an attack. */
    private final List<Integer> fallen = new ArrayList<>();

    /** What the people gather first, and who works where, if told so. */
    private NativeWork.Focus workFocus = NativeWork.Focus.NONE;
    private final java.util.Map<String, String> fixedWork = new HashMap<>();

    /**
     * Somebody was killed here in an attack.
     *
     * @param turn The number of the turn.
     */
    public void addFallen(int turn) {
        this.fallen.removeIf(t -> t <= turn - FALLEN_TURNS);
        this.fallen.add(turn);
    }

    /**
     * How many people were killed here lately?
     *
     * @param turn The number of the turn it is.
     * @return The number of people.
     */
    public int getFallen(int turn) {
        return (int)this.fallen.stream().filter(t -> t > turn - FALLEN_TURNS)
            .count();
    }

    /**
     * Is this a place for a native settlement, as far as they know?
     *
     * @param owner The native {@code Player}.
     * @param tile The {@code Tile}.
     * @param leaving A settlement that is leaving (ignored), or null.
     * @return True if so.
     */
    public static boolean canFoundAt(Player owner, Tile tile,
                                     IndianSettlement leaving) {
        final Tile known = tile.getKnownTile(owner);
        if (known == null || !known.isExplored() || !tile.isLand()
            || !tile.getType().canSettle()
            || known.hasSettlement() || known.hasLostCityRumour()) return false;
        for (Tile n : tile.getSurroundingTiles(1, 3)) {
            final Settlement s = n.getKnownSettlement(owner);
            if (s != null && (leaving == null
                    || !leaving.getId().equals(s.getId()))) return false;
        }
        for (Tile n : tile.getSurroundingTiles(0, 1)) {
            final Tile view = n.getKnownTile(owner);
            if (view != null && view.getOwner() != null
                && view.getOwner() != owner) return false;
        }
        return true;
    }

    /**
     * What should the people gather first?  Only somebody who plays the
     * nation says so.
     *
     * @return The {@code NativeWork.Focus}, never null.
     */
    public NativeWork.Focus getWorkFocus() { return this.workFocus; }

    /**
     * Set what the people should gather first.
     *
     * @param focus The {@code NativeWork.Focus}, or null for no wish.
     */
    public synchronized void setWorkFocus(NativeWork.Focus focus) {
        this.workFocus = (focus == null) ? NativeWork.Focus.NONE : focus;
        resetWork();
    }

    /**
     * Where was this inhabitant told to work?
     *
     * @param unit The {@code Unit}.
     * @return The {@code Tile}, or null if they choose themselves.
     */
    public Tile getFixedWork(Unit unit) {
        final String id = this.fixedWork.get(unit.getId());
        return (id == null) ? null
            : getGame().getFreeColGameObject(id, Tile.class);
    }

    /**
     * Tell an inhabitant where to work.  Who worked there goes elsewhere.
     *
     * @param unit The {@code Unit}.
     * @param tile The {@code Tile}, or null to let them choose.
     */
    public synchronized void setFixedWork(Unit unit, Tile tile) {
        this.fixedWork.remove(unit.getId());
        if (tile != null) {
            this.fixedWork.values().remove(tile.getId());
            this.fixedWork.put(unit.getId(), tile.getId());
        }
        resetWork();
    }

    /** @return Everybody that belongs here, at home or not. */
    public Set<Unit> getPeople() {
        final Set<Unit> ret = new LinkedHashSet<>(getOwnedUnitList());
        ret.addAll(getUnitList());
        return ret;
    }

    /**
     * Is there land enough here for more people?
     *
     * @param more How many come to live here.
     * @return True if everybody can work.
     */
    public boolean hasRoomFor(int more) {
        final Player owner = getOwner();
        final int people = getPeople().size() + more,
            radius = radiusOf(getSizeFor(people));
        return count(getTile().getSurroundingTiles(1, radius),
            t -> NativeWork.canWork(this, t)
                || (t.isLand() && t.getOwningSettlement() == null
                    && !t.isOccupied()
                    && (t.getOwner() == null || t.getOwner() == owner))) >= people;
    }

    /**
     * Do the people give up?  When more than half of them were killed here
     * lately, those that are left leave.
     *
     * @param killed How many are killed right now.
     * @param gone How many are taken along right now.
     * @return True if so.
     */
    public boolean givesUp(int killed, int gone) {
        return getFallen(getGame().getTurn().getNumber()) + killed
            > getPeople().size() - killed - gone;
    }

    /**
     * Who speaks for this settlement: the chief of the nation in the
     * capital, or else its own leader.
     *
     * @return A label, with the name of the nation in it.
     */
    public StringTemplate getLeaderLabel() {
        return (isCapital()) ? getOwner().getChiefOfLabel()
            : StringTemplate.template("nativeLeader.village")
                .addName("%settlement%", getName())
                .addStringTemplate("%nation%", getOwner().getNationLabel());
    }

    /** @return The same, for a text that names the settlement already. */
    public StringTemplate getShortLeaderLabel() {
        return (isCapital()) ? getOwner().getChiefLabel()
            : StringTemplate.key("nativeLeader.here");
    }

    /** @return How much people have hunted around here. */
    public int getHunted() { return this.hunted; }

    /** @param hunted How much people have hunted around here. */
    public void setHunted(int hunted) { this.hunted = hunted; }

    /** How many horses a settlement breeds in a turn at most. */
    public static final int MAX_HORSES_PER_TURN = 2;

    /**
     * The size that goes with a number of people.  A settlement grows
     * when it has more than its size holds, and shrinks when it has
     * fewer than its size begins with.
     *
     * @param people The number of people that belong to the settlement.
     * @return The size: small, medium or large.
     */
    public String getSizeFor(int people) {
        String size = getSettlementSize();
        if (SMALL.equals(size) && people > maximumPopulationOf(SMALL)) {
            size = MEDIUM;
        }
        if (MEDIUM.equals(size) && people > maximumPopulationOf(MEDIUM)) {
            size = LARGE;
        }
        if (LARGE.equals(size) && people < minimumPopulationOf(LARGE)) {
            size = MEDIUM;
        }
        if (MEDIUM.equals(size) && people < minimumPopulationOf(MEDIUM)) {
            size = SMALL;
        }
        return size;
    }

    /** Do not generate conversion events further than this from a colony. */
    public static final int MAX_CONVERT_DISTANCE = 10;

    /** Used for monitoring the progress towards creating a convert. */
    protected int convertProgress = 0;

    /** The number of the turn during which the last tribute was paid. */
    protected int lastTribute = 0;

    /** The most hated nation. */
    protected Player mostHated = null;

    /**
     * Stores the alarm levels. <b>Only used by AI.</b>
     * "Alarm" means: Tension with respect to a player from an
     *      IndianSettlement.
     * Alarm is overloaded with the concept of "contact".  If a settlement
     * has never been contacted by a player, alarm.get(player) will be null.
     * Acts causing contact initialize this variable.
     */
    protected final java.util.Map<Player, Tension> alarm = new HashMap<>();

    /** Cache of goods offered for sale.  Do not serialize. */
    private final List<Goods> forSale = new ArrayList<>();


    /**
     * Constructor for ServerIndianSettlement.
     *
     * @param game The enclosing {@code Game}.
     * @param owner The {@code Player} owning this settlement.
     * @param name The name for this settlement.
     * @param tile The containing {@code Tile}.
     */
    protected IndianSettlement(Game game, Player owner, String name,
                               Tile tile) {
        super(game, owner, name, tile);
    }

    /**
     * Creates a new {@code IndianSettlement} with the given
     * identifier.  The object should later be initialized by calling either
     * {@link #readFromXML(FreeColXMLReader)}.
     *
     * @param game The {@code Game} in which this object belong.
     * @param id The object identifier.
     */
    public IndianSettlement(Game game, String id) {
        super(game, id);
    }


    /**
     * Create an empty wanted goods list.
     *
     * @return A list of null wanted goods.
     */
    private static List<GoodsType> emptyWantedGoods() {
        List<GoodsType> ret = new ArrayList<>(WANTED_GOODS_COUNT);
        for (int i = 0; i < WANTED_GOODS_COUNT; i++) ret.add(null);
        return ret;
    }

    /**
     * Gets a list of the units native to this settlement.
     *
     * @return The list of units native to this settlement.
     */
    public List<Unit> getOwnedUnitList() {
        synchronized (this.ownedUnits) {
            return new ArrayList<>(this.ownedUnits);
        }
    }

    /**
     * Get the braves of this settlement who are not at home.
     *
     * @return A list of {@code Unit}s.
     */
    public List<Unit> getAwayUnits() {
        return transform(getOwnedUnitList(), u -> u.getLocation() != this);
    }

    /**
     * Set the owned units list.
     *
     * @param ownedUnits The new owned {@code Unit} list.
     */
    protected void setOwnedUnitList(List<Unit> ownedUnits) {
        clearOwnedUnits();
        this.ownedUnits.addAll(ownedUnits);
    }

    /**
     * Adds the given {@code Unit} to the list of units that
     * belongs to this {@code IndianSettlement}.
     *
     * @param unit The {@code Unit} to be added.
     */
    public void addOwnedUnit(Unit unit) {
        synchronized (this.ownedUnits) {
            if (!this.ownedUnits.contains(unit)) {
                this.ownedUnits.add(unit);
            }
        }
    }

    /**
     * Clear the owned units.
     */
    private void clearOwnedUnits() {
        synchronized (this.ownedUnits) {
            this.ownedUnits.clear();
        }
    }

    /**
     * Removes the given {@code Unit} to the list of units that
     * belongs to this {@code IndianSettlement}. Returns true if
     * the Unit was removed.
     *
     * @param unit The {@code Unit} to be removed from the
     *     list of the units this {@code IndianSettlement} owns.
     * @return a {@code boolean} value
     */
    public boolean removeOwnedUnit(Unit unit) {
        synchronized (this.ownedUnits) {
            return this.ownedUnits.remove(unit);
        }
    }

    /**
     * Get the year of the last tribute.
     *
     * @return The year of the last tribute.
     */
    public int getLastTribute() {
        return lastTribute;
    }

    /**
     * Set the year of the last tribute.
     *
     * @param lastTribute The new last tribute year.
     */
    public void setLastTribute(int lastTribute) {
        this.lastTribute = lastTribute;
    }

    /**
     * Gets the skill that can be learned at this settlement.
     *
     * @return The skill that can be learned at this settlement.
     */
    public UnitType getLearnableSkill() {
        return learnableSkill;
    }

    /**
     * Sets the learnable skill for this Indian settlement.
     *
     * @param skill The new learnable skill for this Indian settlement.
     */
    public void setLearnableSkill(UnitType skill) {
        learnableSkill = skill;
    }

    /**
     * Get a label appropriate to the current learnable skill
     * and whether the requestor has visited this settlement.
     *
     * @param visited The visiting status.
     * @return A {@code StringTemplate} describing the perceived skill.
     */
    public StringTemplate getLearnableSkillLabel(boolean visited) {
        return StringTemplate.key((visited)
            ? ((learnableSkill == null)
                ? "model.indianSettlement.skillNone"
                : learnableSkill.getNameKey())
            : "model.indianSettlement.skillUnknown");
    }
            
    /**
     * Gets the missionary from this settlement.
     *
     * @return The missionary at this settlement, or null if there is none.
     */
    public Unit getMissionary() {
        return missionary;
    }

    /**
     * Does this settlement have a missionary?
     *
     * @return True if there is a missionary at this settlement.
     */
    public boolean hasMissionary() {
        return missionary != null;
    }

    /**
     * Does this settlement have a missionary from the given player?
     *
     * @param player The {@code Player} to test.
     * @return True if there is a suitable missionary present.
     */
    public boolean hasMissionary(Player player) {
        return missionary != null && player != null && player.owns(missionary);
    }

    /**
     * Sets the missionary for this settlement.
     *
     * -vis: This routine has visibility implications when enhanced
     * missionaries are enabled.
     * -til: This changes the tile appearance.
     *
     * @param missionary The missionary for this settlement.
     */
    public void setMissionary(Unit missionary) {
        this.missionary = missionary;
    }

    /**
     * Get the line of sight used by a missionary at this settlement.
     *
     * @return The missionary line of sight.
     */
    public int getMissionaryLineOfSight() {
        final boolean enhanced = getSpecification() 
            .getBoolean(GameOptions.ENHANCED_MISSIONARIES);
        return (enhanced) ? getLineOfSight() : 1;
    }

    /**
     * Get a stream of tiles that should be visible to a missionary at
     * this settlement.
     *
     * @return A list of {@code Tile}s.
     */
    public List<Tile> getMissionaryVisibleTiles() {
        return getTile().getSurroundingTiles(0, getMissionaryLineOfSight());
    }
        
    /**
     * Gets the convert progress status for this settlement.
     *
     * @return The convert progress status.
     */
    public int getConvertProgress() {
        return convertProgress;
    }

    /**
     * How much closer the missionary brings the next convert each turn.
     *
     * @return The progress in a turn, 0 without a missionary.
     */
    public float getConvertRate() {
        final Unit missionary = getMissionary();
        if (missionary == null) return 0.0f;
        final Turn turn = getGame().getTurn();
        final Tension tension = getAlarm(missionary.getOwner());
        // The convert rate increases by a percentage of the current alarm.
        final int alarm = (tension == null) ? 0
            : Math.min(tension.getValue(), Tension.TENSION_MAX);
        return missionary.apply(missionary.getType().getSkill(), turn,
                                Modifier.CONVERSION_SKILL)
            + (missionary.apply(alarm, turn, Modifier.CONVERSION_ALARM_RATE)
                - alarm);
    }

    /**
     * How many turns until the next convert, if nothing changes?
     *
     * @return The number of turns, or -1 if there is no progress.
     */
    public int getTurnsToConvert() {
        final float rate = getConvertRate();
        final int step = (int)Math.floor(rate); // Kept in whole points
        final float left = getConvertThreshold() - getConvertProgress() - rate;
        return (rate <= 0.0f) ? -1
            : (left <= 0.0f) ? 1
            : (step <= 0) ? -1
            : 1 + (int)Math.ceil(left / step);
    }

    /**
     * Are there enough people left for one to leave with the missionary?
     *
     * @return True if so.
     */
    public boolean canSpareConvert() {
        return getUnitCount() + getTile().getUnitCount() > 2;
    }

    /**
     * The settlement converts from here would go to.
     *
     * @return The {@code Settlement} of the missionary's owner, or null
     *     if there is none close enough.
     */
    public Settlement getConvertDestination() {
        final Unit missionary = getMissionary();
        return (missionary == null) ? null
            : getTile().getNearestSettlement(missionary.getOwner(),
                                             MAX_CONVERT_DISTANCE, true);
    }

    /**
     * Sets the convert progress status for this settlement.
     *
     * @param progress The new convert progress status.
     */
    public void setConvertProgress(int progress) {
        convertProgress = progress;
    }

    /**
     * Is a given index with the range of normal wanted goods.
     *
     * @param index The index to test.
     * @return True if the index is in range.
     */
    private boolean validWantedGoodsIndex(int index) {
        return 0 <= index && index < WANTED_GOODS_COUNT;
    }
    
    /**
     * Gets the goods wanted by this settlement.
     *
     * @return The wanted goods list.
     */
    public List<GoodsType> getWantedGoods() {
        return this.wantedGoods;
    }

    /**
     * Gets one of the goods wanted by this settlement.
     *
     * @param index Which of the goods to get.
     * @return The wanted {@code GoodsType} or null if not present or
     *     the index is out of range.
     */
    public GoodsType getWantedGoods(int index) {
        return (validWantedGoodsIndex(index)) ? this.wantedGoods.get(index)
            : null;
    }

    /**
     * Sets the goods wanted by this Settlement.
     *
     * @param wanted The new wanted {@code GoodsType} list.
     */
    public void setWantedGoods(List<GoodsType> wanted) {
        final int n = wanted.size();
        for (int i = 0; i < WANTED_GOODS_COUNT; i++) {
            this.wantedGoods.set(i, ((i < n) ? wanted.get(i) : null));
        }
    }

    /**
     * Sets the goods wanted by this settlement.
     *
     * @param index Which of the (usually 3) goods to set.
     * @param type The {@code GoodsType} wanted.
     */
    public void setWantedGoods(int index, GoodsType type) {
        if (validWantedGoodsIndex(index)) this.wantedGoods.set(index, type);
    }

    /**
     * Get the number of wanted goods.  If any members of the array
     * are null, we assume that subsequent ones are too.
     *
     * @return The number of wanted goods.
     */
    public int getWantedGoodsCount() {
        return count(this.wantedGoods, isNotNull());
    }

    /**
     * Get a label for one of the wanted goods.
     *
     * @param index The index into the wanted goods.
     * @param player The requesting {@code Player}.
     * @return A list of a {@code StringTemplate} for the label, and
     *     optionally one for a tool tip.
     */
    public List<StringTemplate> getWantedGoodsLabel(int index, Player player) {
        StringTemplate lab = null, tip = null;
        GoodsType gt;
        if (hasVisited(player)) {
            if ((gt = getWantedGoods(index)) != null) {
                lab = StringTemplate.label("").add(Messages.nameKey(gt));
                String sale = player.getLastSaleString(this, gt);
                if (sale != null) {
                    lab.addName(" " + sale);
                    tip = player.getLastSaleTip(this, gt);
                }
            }
            if (lab == null) {
                lab = StringTemplate.key("model.indianSettlement.wantedGoodsNone");
            }
        } else {
            lab = StringTemplate.name("");
        }
        List<StringTemplate> ret = new ArrayList<>();
        ret.add(lab);
        if (tip != null) ret.add(tip);
        return ret;
    }                
            
    /**
     * Gets the most hated nation of this settlement.
     *
     * @return The most hated nation.
     */
    public Player getMostHated() {
        return mostHated;
    }

    /**
     * Sets the most hated nation of this settlement.
     *
     * -til: Changes the tile appearance.
     *
     * @param mostHated The new most hated nation.
     */
    public void setMostHated(Player mostHated) {
        this.mostHated = mostHated;
    }

    /**
     * Get a template for the current most hated nation, depending
     * whether the requestor has contacted this settlement.
     *
     * @param contacted The contact status.
     * @return A {@code StringTemplate} describing the perceived
     *     most hated nation.
     */
    public StringTemplate getMostHatedLabel(boolean contacted) {
        return (contacted)
            ? ((mostHated == null)
                ? StringTemplate.key("model.indianSettlement.mostHatedNone")
                : mostHated.getCountryLabel())
            : StringTemplate.key("model.indianSettlement.mostHatedUnknown");
    }

    /**
     * Set the contact levels.
     *
     * @param contactLevels The new contact level map.
     */
    protected void setContactLevels(java.util.Map<Player, ContactLevel> contactLevels) {
        synchronized (this.contactLevels) {
            this.contactLevels.clear();
            this.contactLevels.putAll(contactLevels);
        }
    }

    /**
     * Clear the contact levels.
     */
    private void clearContactLevels() {
        synchronized (this.contactLevels) {
            this.contactLevels.clear();
        }
    }

    /**
     * Gets the contact level between this settlement and a player.
     *
     * @param player The {@code Player} to check.
     * @return The contact level.
     */
    public ContactLevel getContactLevel(Player player) {
        synchronized (this.contactLevels) {
            ContactLevel cl = this.contactLevels.get(player);
            return (cl == null) ? ContactLevel.UNCONTACTED : cl;
        }
    }

    /**
     * Sets a contact level between this settlement and a player.
     *
     * @param player The contacted {@code Player}.
     * @param level The new {@code ContactLevel}.
     */
    private void setContactLevel(Player player, ContactLevel level) {
        synchronized (this.contactLevels) {
            this.contactLevels.put(player, level);
        }
    }

    /**
     * Make contact with this settlement (if it has not been
     * previously contacted).  Initialize tension level to the general
     * level with respect to the contacting player--- effectively the
     * average reputation of this player with the overall tribe.
     *
     * @param player The {@code Player} making contact.
     * @return True if this was indeed the first contact between settlement
     *     and player.
     */
    public boolean setContacted(Player player) {
        if (!hasContacted(player)) {
            setContactLevel(player, ContactLevel.CONTACTED);
            initializeAlarm(player);
            return true;
        }
        return false;
    }

    /**
     * Has a player visited this settlement?
     *
     * @param player The {@code Player} to check.
     * @return True if the player has contacted this settlement.
     */
    public boolean hasVisited(Player player) {
        return getContactLevel(player).ordinal()
            >= ContactLevel.VISITED.ordinal();
    }

    /**
     * Sets the contact level of this settlement to indicate
     * that a European player has visited the settlement.
     *
     * @param player The visiting {@code Player}.
     * @return True if this was the first time the settlement was visited
     *     by the player.
     */
    public boolean setVisited(Player player) {
        if (!hasVisited(player)) {
            if (!hasContacted(player)) initializeAlarm(player);
            setContactLevel(player, ContactLevel.VISITED);
            return true;
        }
        return false;
    }

    /**
     * Has a player has spoken with the chief of this settlement.
     *
     * @param player The {@code Player} to check.
     * @return True if the player has visited this settlement to speak
     *     with the chief.
     */
    public boolean hasScouted(Player player) {
        return getContactLevel(player) == ContactLevel.SCOUTED;
    }

    /**
     * Sets the contact level of this settlement to indicate
     * that a European player has had a chat with the chief.
     *
     * @param player The visiting {@code Player}.
     * @return True if this was the first time the settlement was scouted
     *     by the player.
     */
    public boolean setScouted(Player player) {
        if (!hasScouted(player)) {
            if (!hasContacted(player)) initializeAlarm(player);
            setContactLevel(player, ContactLevel.SCOUTED);
            return true;
        }
        return false;
    }

    /**
     * Has any European player spoken with the chief of this settlement.
     *
     * @return True if any European player has spoken with the chief.
     */
    public boolean hasAnyScouted() {
        synchronized (this.contactLevels) {
            return any(this.contactLevels.keySet(), p -> hasScouted(p));
        }
    }

    /**
     * Is this settlement worth scouting?
     * That is, has it been contacted, but not scouted already, or
     * visited when the "Chief contact" option is set.
     *
     * @param player The {@code Player} contemplating scouting.
     * @return Whether it might be worth the player scouting this settlement.
     */
    public boolean worthScouting(Player player) {
        ContactLevel cl = getContactLevel(player);
        switch (cl) {
        case CONTACTED:
            return true;
        case VISITED:
            return !getSpecification()
                .getBoolean(GameOptions.SETTLEMENT_ACTIONS_CONTACT_CHIEF);
        case UNCONTACTED: case SCOUTED: default:
            break;
        }
        return false;
    }

    /**
     * Get the alarm map.
     *
     * @return The map of player to tension.
     */
    protected java.util.Map<Player, Tension> getAlarm() {
        return this.alarm;
    }

    /**
     * Set the alarm map.
     *
     * @param alarm The new map of {@code Player} to {@code Tension}.
     */
    protected void setAlarm(java.util.Map<Player, Tension> alarm) {
        clearAlarm();
        synchronized (this.alarm) {
            this.alarm.putAll(alarm);
        }
    }

    /**
     * What do braves from here want when they attack a player?  In
     * peacetime only the hateful want to destroy, others come for loot.
     *
     * @param player The {@code Player} they attack.
     * @return True if they only come for loot.
     */
    public boolean comesForLoot(Player player) {
        final Tension tension = getAlarm(player);
        return !getOwner().atWarWith(player) && (tension == null
            || tension.getLevel() != Tension.Level.HATEFUL);
    }

    /**
     * Gets the alarm level towards the given player.
     *
     * @param player The {@code Player} to get the alarm level for.
     * @return The current alarm level or null if the settlement has not
     *     encoutered the player.
     */
    public Tension getAlarm(Player player) {
        synchronized (this.alarm) {
            return this.alarm.get(player);
        }
    }

    /**
     * Sets alarm towards the given player.
     *
     * -til: Might change tile appearance through most hated state
     *
     * @param player The {@code Player} to set the alarm level for.
     * @param newAlarm The new alarm value.
     */
    public void setAlarm(Player player, Tension newAlarm) {
        synchronized (this.alarm) {
            this.alarm.put(player, newAlarm);
        }
    }

    /**
     * How much does a player bother these people?  Only on the server.
     *
     * @param player The {@code Player}.
     * @return The {@code Annoyance}, null if there never was any.
     */
    public Annoyance getAnnoyance(Player player) {
        return this.annoyances.get(player);
    }

    /**
     * Set how much a player bothers these people.
     *
     * @param player The {@code Player}.
     * @param annoyance The {@code Annoyance}, or null for none.
     */
    public void setAnnoyance(Player player, Annoyance annoyance) {
        if (annoyance == null) {
            this.annoyances.remove(player);
        } else {
            this.annoyances.put(player, annoyance);
        }
    }

    /**
     * Does a player know the alarm as it is now, by sight or from a
     * missionary?
     *
     * @param player The {@code Player}.
     * @return True if so.
     */
    public boolean isAlarmCurrent(Player player) {
        return player.owns(this) || hasMissionary(player)
            || player.canSee(getTile());
    }

    /**
     * Since when does a player know the alarm?
     *
     * @param player The {@code Player}.
     * @return The number of the turn, or -1 if that was not kept.
     */
    public int getAlarmTurn(Player player) {
        final Integer turn = this.alarmTurns.get(player);
        return (turn == null) ? -1 : turn;
    }

    /**
     * A player knows the alarm in a turn.
     *
     * @param player The {@code Player}.
     * @param turn The number of the turn.
     */
    public void setAlarmTurn(Player player, int turn) {
        this.alarmTurns.put(player, turn);
    }

    /**
     * Clear the alarm levels.
     */
    private void clearAlarm() {
        synchronized (this.alarm) {
            this.alarm.clear();
        }
    }

    /**
     * Initialize the alarm at this settlement with respect to a
     * player with the current national tension.
     *
     * @param player The {@code Player} to set the alarm level for.
     */
    protected void initializeAlarm(Player player) {
        Tension tension = owner.getTension(player);
        setAlarm(player, new Tension(tension.getValue()));
    }

    /**
     * Gets a message key for a short alarm message associated with the
     * alarm level of this player.
     *
     * @param player The other {@code Player}.
     * @return The alarm message key.
     */
    public String getAlarmLevelKey(Player player) {
        return (!player.hasContacted(owner))
            ? "model.indianSettlement.tension.wary"
            : (!hasContacted(player) || getAlarm(player) == null)
            ? "model.indianSettlement.tension.unknown"
            : getAlarm(player).getNameKey();
    }

    /**
     * Get the current goods offered for sale.
     *
     * @return A list of {@code Goods} for sale.
     */
    public List<Goods> getGoodsForSale() {
        return this.forSale;
    }

    /**
     * Set the current goods offered for sale.
     *
     * @param forSale A new list of {@code Goods} for sale.
     */
    public void setGoodsForSale(List<Goods> forSale) {
        this.forSale.clear();
        this.forSale.addAll(forSale);
    }

    /**
     * Is a unit permitted to make contact with this settlement?
     * The unit must be from a nation that has already made contact,
     * or in the first instance, must be arriving by land, with the
     * exception of trading ships.
     *
     * @param unit The {@code Unit} that proposes to contact this
     *             settlement.
     * @return True if the settlement accepts such contact.
     */
    public boolean allowContact(Unit unit) {
        return unit.getOwner().hasContacted(owner)
            || !unit.isNaval()
            || unit.hasGoodsCargo();
    }


    /**
     * Gets the amount of gold this {@code IndianSettlment}
     * is willing to pay for the given {@code Goods}.
     *
     * It is only meaningful to call this method from the
     * server, since the settlement's {@link GoodsContainer}
     * is hidden from the clients.
     *
     * @param <T> The base type of the goods.
     * @param goods The goods to price.
     * @return The price.
     */
    public <T extends AbstractGoods> int getPriceToBuy(T goods) {
        return getPriceToBuy(goods.getType(), goods.getAmount());
    }

    /**
     * Gets the amount of gold this {@code IndianSettlment}
     * is willing to pay for the given {@code Goods}.
     *
     * It is only meaningful to call this method from the server,
     * since the settlement's {@link GoodsContainer} is hidden from
     * the clients.  The AI uses it though so it stays here for now.
     * Note that it takes no account of whether the native player
     * actually has the gold.
     *
     * FIXME: this is rancid with magic numbers.
     *
     * @param type The type of {@code Goods} to price.
     * @param amount The amount of {@code Goods} to price.
     * @return The price.
     */
    public int getPriceToBuy(GoodsType type, int amount) {
        if (amount > GoodsContainer.CARGO_SIZE) {
            throw new RuntimeException("Amount " + amount
                + " > " + GoodsContainer.CARGO_SIZE);
        }

        int price = 0;
        if (type.getMilitary()) {
            // Might return zero if a surplus is present
            price = getMilitaryGoodsPriceToBuy(type, amount);
        }
        if (price == 0) {
            price = getNormalGoodsPriceToBuy(type, amount);
        }

        // Apply wanted bonus
        final int wantedBase = 100; // Granularity for wanted bonus
        final int wantedBonus // Premium paid for wanted goods types
            = (type == getWantedGoods(0)) ? 150
            : (type == getWantedGoods(1)) ? 125
            : (type == getWantedGoods(2)) ? 110
            : 100;
        // Do not simplify with *=, we want the integer truncation.
        price = wantedBonus * price / wantedBase;
        price = price * NativeCharacter.of(getOwner()).getPayPercent(type) / 100;

        logger.finest("Full price(" + amount + " " + type + ")"
                      + " -> " + price);
        return price;
    }

    /**
     * Price some goods according to the amount present in the settlement.
     *
     * @param type The type of goods for sale.
     * @param amount The amount of goods for sale.
     * @return A price for the goods.
     */
    private int getNormalGoodsPriceToBuy(GoodsType type, int amount) {
        final int tradeGoodsAdd = 20; // Fake additional trade goods present
        final int capacity = getGoodsCapacity();
        int current = getGoodsCount(type);

        // Increase effective stock if its raw material is produced here.
        GoodsType rawType = type.getInputType();
        if (rawType != null) {
            int rawProduction = getMaximumProduction(rawType);
            // Pretend that we can "easily" produce a certain amount of the
            // manufactured goods
            int fakeProduction = (rawProduction < 5) ? 10 * rawProduction
                : (rawProduction < 10) ? 5 * rawProduction + 25
                : (rawProduction < 20) ? 2 * rawProduction + 55
                : 100;
            fakeProduction /= 2;
            // Pretend that we have actually done so, in proportion to
            // the available space
            current += fakeProduction * Math.max(0, capacity - current) / capacity;
        } else if (type.isTradeGoods()) {
            // Small artificial increase of the trade goods stored.
            current += tradeGoodsAdd;
        }

        // Only interested in the amount of goods that keeps the
        // total under the threshold.
        int retain = Math.min(getWantedGoodsAmount(type), capacity);
        int valued = (retain <= current) ? 0
            : Math.min(amount, retain - current);

        // Unit price then is maximum price plus the bonus for the
        // settlement type, reduced by the proportion of goods present.
        int unitPrice = (GOODS_BASE_PRICE + getTradeBonus())
            * Math.max(0, capacity - current) / capacity;

        // But farmed goods are always less interesting.
        // and small settlements are not interested in building.
        if (type.isFarmed() || type.isRawBuildingMaterial()) unitPrice /= 2;

        // Only pay for the portion that is valued.
        return (unitPrice < 0) ? 0 : valued * unitPrice;
    }

    /**
     * Calculates how much of the given goods type this settlement
     * wants and should retain.
     *
     * @param type The {@code GoodsType}.
     * @return The amount of goods wanted.
     */
    public int getWantedGoodsAmount(GoodsType type) {
        if (getUnitCount() <= 0) return 0;

        final Specification spec = getSpecification();
        final UnitType unitType = getFirstUnit().getType();
        final List<Role> militaryRoles = Role.getAvailableRoles(getOwner(),
            unitType, spec.getMilitaryRolesList());

        if (type.getMilitary()) { // Retain enough goods to fully arm
            return sum(getOwnedUnitList(),
                       u -> !militaryRoles.contains(u.getRole())
                           || none(u.getRole().getRequiredGoodsList(),
                                   ag -> ag.getType().getMilitary()),
                       u -> AbstractGoods.getCount(type, 
                           u.getGoodsDifference(first(militaryRoles), 1)));
        }

        int consumption = getConsumptionOf(type);
        if (type == spec.getPrimaryFoodType()) {
            // Food is perishable, do not try to retain that much
            return Math.max(40, consumption * 3);
        }
        if (type.isTradeGoods() || type.isNewWorldLuxuryType()
            || type.isRefined()) {
            // Aim for 10 years supply, resupply is doubtful
            return Math.max(80, consumption * 20);
        }
        // Just keep some around
        return 2 * getUnitCount();
    }

    /**
     * Price some goods that have military value to the settlement.
     *
     * @param type The type of goods for sale.
     * @param amount The amount of goods for sale.
     * @return A price for the goods.
     */
    private int getMilitaryGoodsPriceToBuy(GoodsType type, int amount) {
        final int full = GOODS_BASE_PRICE + getTradeBonus();
        int required = getWantedGoodsAmount(type);
        if (required == 0) return 0; // Do not pay military price

        // If the settlement can use more than half of the goods on offer,
        // then pay top dollar for the lot.  Otherwise only pay the premium
        // price for the part they need and refer the remaining amount to
        // the normal goods pricing.
        int valued = Math.max(0, required - getGoodsCount(type));
        int price = (valued > amount / 2) ? full * amount
            : valued * full + getNormalGoodsPriceToBuy(type, amount - valued);
        logger.finest("Military price(" + amount + " " + type + ")"
                      + " valued=" + valued
                      + " -> " + price);
        return price;
    }

    /**
     * Gets the amount of gold this {@code IndianSettlment}
     * is willing to sell the given {@code Goods} for.
     *
     * It is only meaningful to call this method from the
     * server, since the settlement's {@link GoodsContainer}
     * is hidden from the clients.
     *
     * @param <T> The base type of the goods.
     * @param goods The goods to price.
     * @return The price.
     */
    public <T extends AbstractGoods> int getPriceToSell(T goods) {
        return getPriceToSell(goods.getType(), goods.getAmount());
    }

    /**
     * Gets the amount of gold this {@code IndianSettlment}
     * is willing to sell the given {@code Goods} for.
     *
     * It is only meaningful to call this method from the
     * server, since the settlement's {@link GoodsContainer}
     * is hidden from the clients.
     *
     * @param type The type of {@code Goods} to price.
     * @param amount The amount of {@code Goods} to price.
     * @return The price.
     */
    public int getPriceToSell(GoodsType type, int amount) {
        if (amount > GoodsContainer.CARGO_SIZE) {
            throw new RuntimeException("Amount " + amount
                + " > " + GoodsContainer.CARGO_SIZE);
        }
        final int full = GOODS_BASE_PRICE + getTradeBonus();

        // Base price is purchase price plus delta.
        // - military goods at double value
        // - trade goods at +50%
        // - add another point if the goods can not be produced
        // - what they gather is never worth less than their work, however
        //   much of it they have (2026-12-27)
        int price = amount + Math.max(0, 11 * getPriceToBuy(type, amount) / 10);
        if (type.getMilitary()) {
            price = Math.max(price, amount * full * 2);
        } else if (type.isTradeGoods()) {
            price = Math.max(price, 150 * amount * full / 100);
        } else {
            GoodsType raw = type.getInputType();
            if (raw != null && getMaximumProduction(raw) == 0) {
                price += amount;
            } else if (raw == null) {
                price = Math.max(price, amount * full
                    / ((type.isFoodType()) ? FOOD_WORK : RAW_WORK));
            }
        }
        if (type.isNativeGathered()) { // They know what these are worth
            price = Math.max(price, (amount * type.getInitialSellPrice() + 1) / 2);
        }
        return price * NativeCharacter.of(getOwner()).getAskPercent(type) / 100;
    }

    /**
     * Will this settlement sell a type of goods.
     * Placeholder until we have a spec-configured blacklist.
     *
     * @param type The {@code GoodsType} to consider.
     * @return True if the settlement would sell the goods.
     */
    public boolean willSell(GoodsType type) {
        return !type.isTradeGoods();
    }

    /**
     * Gets the goods this settlement is willing to sell.
     *
     * Sell new world and gathered goods first, then by decreasing price, then
     * decreasing amount.
     *
     * @param unit An optional {@code Unit} that is trading.
     * @return A list of goods to sell.
     */
    public List<Goods> getSellGoods(Unit unit) {
        // Collect all the candidate goods
        List<Goods> sellGoods = transform(getCompactGoodsList(),
                                          g2 -> willSell(g2.getType()));
        List<Goods> result = new ArrayList<>(sellGoods.size());
        for (Goods g : sellGoods) {
            int amount = g.getAmount();
            int retain = getWantedGoodsAmount(g.getType());
            if (retain >= amount) continue;
            amount -= retain;
            if (unit != null) {
                amount = Math.round(applyModifiers((float)amount,
                                                   getGame().getTurn(),
                                                   unit.getModifiers(Modifier.TRADE_VOLUME_PENALTY)));
            }
            if (amount < TRADE_MINIMUM_SIZE) continue;
            if (amount > GoodsContainer.CARGO_SIZE) {
                amount = GoodsContainer.CARGO_SIZE;
            }
            result.add(new Goods(getGame(), this, g.getType(), amount));
        }

        // Sort and truncate to limit
        final Comparator<Goods> salePriceComparator
            = Comparator.comparingInt((Goods g)
                -> getPriceToSell(g.getType(), g.getAmount()))
            .reversed();
        final Comparator<Goods> exportGoodsComparator
            = Comparator.comparingInt((Goods g) ->
                    (g.getType().isNewWorldGoodsType()
                        || g.getType().isNativeGathered()) ? 0 : 1)
                .thenComparing(salePriceComparator)
                .thenComparing(AbstractGoods.descendingAmountComparator);
        return sort(result, exportGoodsComparator);
    }


    /**
     * Gets the maximum possible production of the given type of goods.
     *
     * @param goodsType The type of goods to check.
     * @return The maximum amount, of the given type of goods, that can
     *         be produced in one turn.
     */
    public int getMaximumProduction(GoodsType goodsType) {
        return sum(getTile().getSurroundingTiles(0, getRadius()),
            t -> t.getOwningSettlement() == null
                || t.getOwningSettlement() == this,
            t -> getTileYield(t, goodsType));
    }

    /**
     * Who works where this turn.
     *
     * @return The {@code NativeWork}, made anew each turn and when people
     *     come or go.
     */
    public final synchronized NativeWork getWork() {
        final int turn = getGame().getTurn().getNumber(), n = getUnitCount();
        if (this.work == null || this.workTurn != turn || this.workers != n) {
            this.work = new NativeWork(this);
            this.workTurn = turn;
            this.workers = n;
        }
        return this.work;
    }

    /** Divide the work anew. */
    public final synchronized void resetWork() {
        this.work = null;
    }

    /**
     * What a tile gives this settlement in a turn.  Natives have no
     * workers on their tiles, so it is what the tile gives by itself,
     * except for the goods they are said to gather.
     *
     * @param tile The {@code Tile} to check.
     * @param goodsType The {@code GoodsType} to look for.
     * @return The amount of goods.
     */
    int getTileYield(Tile tile, GoodsType goodsType) {
        return tile.getPotentialProduction(goodsType,
            (goodsType.isNativeGathered())
                ? getSpecification().getDefaultUnitType(getOwner())
                : null);
    }


    /**
     * Updates the goods wanted by this settlement.
     *
     * It is only meaningful to call this method from the
     * server, since the settlement's {@link GoodsContainer}
     * is hidden from the clients.
     */
    public void updateWantedGoods() {
        final Specification spec = getSpecification();
        final Function<GoodsType, GoodsType> identity
            = Function.<GoodsType>identity();
        final java.util.Map<GoodsType, Integer> prices
            = transform(spec.getGoodsTypeList(),
                        gt -> !gt.getMilitary() && gt.isStorable(),
                        identity,
                        Collectors.toMap(identity,
                            gt -> getNormalGoodsPriceToBuy(gt,
                                GoodsContainer.CARGO_SIZE)));

        int wantedIndex = 0;
        // At the same price, what they use most
        final Comparator<Entry<GoodsType, Integer>> dearest
            = Entry.comparingByValue(descendingIntegerComparator);
        for (Entry<GoodsType, Integer> e
                 : sort(prices.entrySet(), dearest.thenComparing(
                     Comparator.comparingInt(x -> -getConsumptionOf(x.getKey()))))) {
            if (!validWantedGoodsIndex(wantedIndex)) break;
            if (e.getValue() <= GoodsContainer.CARGO_SIZE
                * TRADE_MINIMUM_PRICE) break;
            setWantedGoods(wantedIndex, e.getKey());
            wantedIndex++;
        }
        for (; wantedIndex < WANTED_GOODS_COUNT; wantedIndex++) {
            setWantedGoods(wantedIndex, null);
        }
    }


    /**
     * Gets a random goods gift from this settlement.
     *
     * @param random A pseudo random number source.
     * @return A random goods gift, or null if none found.
     */
    public Goods getRandomGift(Random random) {
        final Specification spec = getSpecification();
        final Predicate<GoodsType> goodsPred = gt ->
            getGoodsCount(gt) >= GIFT_THRESHOLD + KEEP_RAW_MATERIAL;
        final Function<GoodsType, Goods> newGoodsMapper = gt ->
            new Goods(getGame(), this, gt,
                Math.min(randomInt(logger, "Gift amount", random,
                                   getGoodsCount(gt) - KEEP_RAW_MATERIAL
                                       - GIFT_MINIMUM) + GIFT_MINIMUM,
                         GIFT_MAXIMUM));
        return getRandomMember(logger, "Gift type",
                               transform(spec.getNewWorldGoodsTypeList(),
                                         goodsPred, newGoodsMapper),
                               random);
    }

    /**
     * Add some initial goods to a newly generated settlement.
     * After all, they have been here for some time.
     *
     * @param random A pseudo-random number source.
     */
    public void addRandomGoods(Random random) {
        HashMap<GoodsType, Integer> goodsMap = new HashMap<>();
        for (AbstractGoods ag : iterable(flatten(getOwnedTiles(),
                    t -> t.getSortedAutoPotential().stream()))) {
            accumulateToMap(goodsMap, ag.getType().getStoredAs(),
                            ag.getAmount(), (a, b) -> a + b);
        }
        for (GoodsType gt : transform(getSpecification().getGoodsTypeList(),
                                      GoodsType::isNativeGathered)) {
            int n = sum(getOwnedTiles(), t -> getTileYield(t, gt));
            if (n > 0) accumulateToMap(goodsMap, gt.getStoredAs(), n, (a, b) -> a + b);
        }
        double d = randomInt(logger, "Goods at " + getName(), random, 10)
            * 0.1 + 1.0;
        forEachMapEntry(goodsMap, e -> {
                int i = e.getValue();
                if (!e.getKey().isFoodType()) i = (int)Math.round(d * e.getValue());
                i = Math.min(i, GoodsContainer.CARGO_SIZE);
                if (i > 0) addGoods(e.getKey(), i);
            });
    }

    /**
     * Get the number of braves expected to be present for the settlement
     * not to be "badly defended".
     *
     * @return The required defender number.
     */
    public int getRequiredDefenders() {
        return getMinimumPopulation() - 1;
    }


    // Override FreeColGameObject

    /**
     * {@inheritDoc}
     */
    @Override
    public void disposeResources() {
        // Orphan the units whose home settlement this is.
        while (!ownedUnits.isEmpty()) {
            ownedUnits.remove(0).changeHomeIndianSettlement(null);
        }
        super.disposeResources();
    }


    // Interface Location (from Settlement via GoodsLocation via UnitLocation)
    // Inherits
    //   FreeColObject.getId()
    //   Settlement.getTile
    //   Settlement.getLocationLabel
    //   GoodsLocation.remove
    //   GoodsLocation.contains
    //   UnitLocation.canAdd
    //   UnitLocation.getUnitCount
    //   UnitLocation.getUnits
    //   UnitLocation.getUnitList
    //   Settlement.getSettlement
    //   final Settlement.getRank

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getLocationLabelFor(Player player) {
        return (player == null || hasContacted(player))
            ? StringTemplate.name(getName())
            : StringTemplate.key("model.indianSettlement.nameUnknown");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean add(Locatable locatable) {
        boolean result = super.add(locatable);
        if (result && locatable instanceof Unit) {
            Unit indian = (Unit)locatable;
            if (indian.getHomeIndianSettlement() == null) {
                // Adopt homeless Indians
                indian.changeHomeIndianSettlement(this);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final IndianSettlement getIndianSettlement() {
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location up() {
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toShortString() {
        return getName();
    }

    
    // UnitLocation
    // Inherits
    //   UnitLocation.getSpaceTaken
    //   UnitLocation.moveToFront
    //   UnitLocation.clearUnitList
    //   Settlement.getNoAddReason
    //   UnitLocation.getUnitCapacity


    // GoodsLocation
    // Inherits
    //   GoodsLocation.addGoods
    //   GoodsLocation.removeGoods

    /**
     * {@inheritDoc}
     */
    public void invalidateCache() {}

    /**
     * {@inheritDoc}
     */
    @Override
    public int getGoodsCapacity() {
        return getType().getWarehouseCapacity();
    }


    // Settlement

    /**
     * {@inheritDoc}
     */
    @Override
    public Unit getDefendingUnit(Unit attacker) {
        Unit defender = null;
        double defencePower = -1.0;
        for (Unit nextUnit : getUnitList()) {
            double unitPower = attacker.getGame().getCombatModel()
                .getDefencePower(attacker, nextUnit);
            if (Unit.betterDefender(defender, defencePower,
                                    nextUnit, unitPower)) {
                defender = nextUnit;
                defencePower = unitPower;
            }
        }
        return defender;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getDefenceRatio() {
        return getUnitCount() * 2.0 / (getMinimumPopulation()
            + getMaximumPopulation());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isBadlyDefended() {
        return getUnitCount() < getRequiredDefenders();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RandomRange getPlunderRange(Unit attacker) {
        return scaled(getType().getPlunderRange(attacker));
    }

    // -- Scaling with the size --

    /** Relative weight of the sizes: small 1, medium 1.6, large 2.5. */
    private static double weightOf(String size) {
        return (LARGE.equals(size)) ? 2.5 : (MEDIUM.equals(size)) ? 1.6 : 1.0;
    }

    /**
     * How much this settlement counts relative to the size its type was
     * made for (camp types small, village types medium, city types large):
     * plunder, gifts, trade, conversion and defence scale with it.  A
     * Sioux settlement that grows from camp to village counts 1.6 times.
     *
     * @return The scale, 1 when the size matches the type.
     */
    public double getSizeScale() {
        return weightOf(getSettlementSize()) / weightOf(legacySize(getType()));
    }

    /** A random range with its amount scaled to the size. */
    private RandomRange scaled(RandomRange r) {
        if (r == null) return null;
        final double k = getSizeScale();
        if (k == 1.0) return r;
        return new RandomRange(r.getProbability(), r.getMinimum(), r.getMaximum(),
            Math.max(1, (int)Math.round(r.getFactor() * k)));
    }

    /**
     * The gifts this settlement gives (to a visiting scout, as tribute),
     * scaled to its size.
     *
     * @return The gifts range, or null.
     */
    public RandomRange getGifts() {
        return scaled(getType().getGifts());
    }

    /**
     * The trade bonus of this settlement, scaled to its size: larger
     * settlements pay better.
     *
     * @return The trade bonus.
     */
    public int getTradeBonus() {
        return (int)Math.round(getType().getTradeBonus() * getSizeScale());
    }

    /**
     * The conversion progress needed for a convert: a larger settlement,
     * with more people, gives converts sooner.
     *
     * @return The threshold.
     */
    public int getConvertThreshold() {
        return Math.max(1, (int)Math.round(getType().getConvertThreshold() / getSizeScale()));
    }

    /**
     * {@inheritDoc}
     *
     * The settlement's defence bonus scales with its size.
     */
    @Override
    public List<Modifier> getDefenceModifiers() {
        final double k = getSizeScale();
        List<Modifier> result = new ArrayList<>();
        for (Modifier m : super.getDefenceModifiers()) {
            if (k != 1.0 && m.getType() == Modifier.ModifierType.PERCENTAGE
                && m.getValue() > 0) {
                Modifier s = Modifier.makeModifier(m);
                s.setValue((float)(m.getValue() * k));
                result.add(s);
            } else {
                result.add(m);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getSonsOfLiberty() {
        // Native settlements do not generate SoL.
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getUpkeep() {
        // Native settlements do not require upkeep.
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getTotalProductionOf(GoodsType type) {
        return getWork().getMade(type);
    }

    /**
     * {@inheritDoc}
     */
    public boolean hasContacted(Player player) {
        return player != null
            && ((player.isIndian())
                ? player == owner || owner.hasContacted(player)
                : getContactLevel(player) != ContactLevel.UNCONTACTED);
    }

    /**
     * {@inheritDoc}
     */
    public StringTemplate getAlarmLevelLabel(Player player) {
        String key = (!player.hasContacted(owner))
            ? "model.indianSettlement.tension.wary"
            : (!hasContacted(player) || getAlarm(player) == null)
            ? "model.indianSettlement.tension.unknown"
            : "model.indianSettlement." + getAlarm(player).getKey();
        return StringTemplate.template(key)
            .addStringTemplate("%nation%", getOwner().getNationLabel());
    }


    /**
     * Determines the value of a potential attack on a {@code IndianSettlement}
     *
     * @param value The previously calculated input value from
     *     {@link net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission
     *            #scoreSettlementPath(AIUnit, PathNode, Settlement)}
     * @param unit The {@code AIUnit} to check
     * @return The calculated value
     */
    @Override
    public int calculateSettlementValue(int value, Unit unit) {
        // Favour the most hostile settlements
        Tension tension = this.getAlarm(unit.getOwner());
        if (tension != null) value += tension.getValue() / 2;
        return value;
    }


    // Interface TradeLocation

    /**
     * {@inheritDoc}
     */
    @Override
    public int getAvailableGoodsCount(GoodsType goodsType) {
        return getGoodsCount(goodsType);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getExportAmount(GoodsType goodsType, int turns) {
        int present = Math.max(0, getGoodsCount(goodsType)
            + turns * getTotalProductionOf(goodsType));
        int wanted = getWantedGoodsAmount(goodsType);
        return present - wanted;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getImportAmount(GoodsType goodsType, int turns) {
        if (goodsType.limitIgnored()) return Integer.MAX_VALUE;

        int present = Math.max(0, getGoodsCount(goodsType)
            - turns * getTotalProductionOf(goodsType));
        int capacity = getWarehouseCapacity();
        return capacity - present;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getLocationName(TradeLocation tradeLocation) {
        return ((IndianSettlement) tradeLocation).getName();
    }


    // Override FreeColGameObject

    /**
     * {@inheritDoc}
     */
    @Override
    public IntegrityType checkIntegrity(boolean fix, LogBuilder lb) {
        IntegrityType result = super.checkIntegrity(fix, lb);
        final Player owner = getOwner();
        if (owner != null) {
            for (Unit u : getOwnedUnitList()) {
                if (u.getOwner() != owner) {
                    if (fix) {
                        lb.add("\n  Owned unit with wrong owner reassigned: ",
                               u.getId());
                        result = result.fix();
                    } else {
                        lb.add("\n  Owned unit with wrong owner: ", u.getId());
                        result = result.fail();
                    }
                }
            }
        }
        return result;
    }


    // Override FreeColObject

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        IndianSettlement o = copyInCast(other, IndianSettlement.class);
        if (o == null || !super.copyIn(o)) return false;
        final Game game = getGame();
        this.learnableSkill = o.getLearnableSkill();
        this.setWantedGoods(o.getWantedGoods());
        synchronized (this.contactLevels) {
            this.contactLevels.clear();
            for (Entry<Player, ContactLevel> e : o.contactLevels.entrySet()) {
                this.contactLevels.put(game.updateRef(e.getKey()), e.getValue());
            }
        }
        this.setOwnedUnitList(game.updateRef(o.getOwnedUnitList()));
        // They may have come before this settlement was known
        for (Unit u : getOwnedUnitList()) {
            if (u.getHomeIndianSettlement() == null) u.setHomeIndianSettlement(this);
        }
        // Allow creation, the missionary might be first seen here
        this.missionary = game.update(o.getMissionary(), true);
        this.appearanceSize = o.getAppearanceSize();
        if (o.hasSettlementSize()) this.settlementSize = o.getSettlementSize();
        this.convertProgress = o.getConvertProgress();
        this.hunted = o.getHunted();
        this.fallen.clear();
        this.fallen.addAll(o.fallen);
        this.workFocus = o.workFocus;
        this.fixedWork.clear();
        this.fixedWork.putAll(o.fixedWork);
        resetWork();
        this.lastTribute = o.getLastTribute();
        this.mostHated = o.getMostHated();
        // Not the same objects: a copy is what somebody saw at the time
        final java.util.Map<Player, Tension> alarms = new HashMap<>();
        for (Entry<Player, Tension> e : o.getAlarm().entrySet()) {
            alarms.put(game.updateRef(e.getKey()),
                       new Tension(e.getValue().getValue()));
        }
        this.setAlarm(alarms);
        this.alarmTurns.clear();
        for (Entry<Player, Integer> e : o.alarmTurns.entrySet()) {
            this.alarmTurns.put(game.updateRef(e.getKey()), e.getValue());
        }
        this.setGoodsForSale(o.getGoodsForSale());
        return true;
    }


    // Serialization

    private static final String ALARM_TAG = "alarm";
    private static final String ANNOYANCE_TAG = "annoyance";
    private static final String TURN_TAG = "turn";
    private static final String APPEARANCE_SIZE_TAG = "appearanceSize";
    private static final String SETTLEMENT_SIZE_TAG = "settlementSize";
    private static final String CONTACT_LEVEL_TAG = "contactLevel";
    private static final String HUNTED_TAG = "hunted";
    private static final String FALLEN_TAG = "fallen";
    private static final String FIXED_WORK_TAG = "fixedWork";
    private static final String WORK_FOCUS_TAG = "workFocus";
    private static final String CONVERT_PROGRESS_TAG = "convertProgress";
    private static final String LAST_TRIBUTE_TAG = "lastTribute";
    private static final String LEVEL_TAG = "level";
    private static final String MISSIONARY_TAG = "missionary";
    private static final String MOST_HATED_TAG = "mostHated";
    private static final String NAME_TAG = "name";
    private static final String OWNED_UNITS_TAG = "ownedUnits";
    private static final String PLAYER_TAG = "player";
    // Public for now while 0.10.7 backward compatibility code in Tile
    // for PlayerExploredTile needs to check these.
    public static final String LEARNABLE_SKILL_TAG = "learnableSkill";
    public static final String WANTED_GOODS_TAG = "wantedGoods";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);
        xw.writeAttribute(APPEARANCE_SIZE_TAG, getAppearanceSize());
        if (settlementSize != null) {
            xw.writeAttribute(SETTLEMENT_SIZE_TAG, settlementSize);
        }
        final ContactLevel cl = getContactLevel(xw.getClientPlayer());
        final boolean full = xw.validFor(getOwner());
        
        // Delegated from Settlement
        String name = getName();
        if (name != null) {
            xw.writeAttribute(NAME_TAG, name);
        }

        if (full) { // Server internal fields only
            xw.writeAttribute(LAST_TRIBUTE_TAG, lastTribute);

            xw.writeAttribute(CONVERT_PROGRESS_TAG, convertProgress);

            if (hunted != 0) xw.writeAttribute(HUNTED_TAG, hunted);

            if (workFocus != NativeWork.Focus.NONE) {
                xw.writeAttribute(WORK_FOCUS_TAG, workFocus);
            }
            if (!fixedWork.isEmpty()) {
                xw.writeAttribute(FIXED_WORK_TAG, fixedWork.entrySet().stream()
                    .map(e -> e.getKey() + " " + e.getValue())
                    .collect(Collectors.joining(" ")));
            }

            if (!fallen.isEmpty()) {
                xw.writeAttribute(FALLEN_TAG, fallen.stream()
                    .map(String::valueOf).collect(Collectors.joining(" ")));
            }
        }

        if (full // Other fields visible from visiting
            || cl == ContactLevel.SCOUTED || cl == ContactLevel.VISITED) {

            if (learnableSkill != null) {
                xw.writeAttribute(LEARNABLE_SKILL_TAG, learnableSkill);
            }

            for (int i = 0; i < WANTED_GOODS_COUNT; i++) {
                GoodsType gt = getWantedGoods(i);
                if (gt != null) xw.writeAttribute(WANTED_GOODS_TAG + i, gt);
            }

            // What they think of others takes a missionary to find out
            final Player hated = getMostHated();
            if (hated != null && (full
                    || hasMissionary(xw.getClientPlayer()))) xw.writeAttribute(MOST_HATED_TAG, hated);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeChildren(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeChildren(xw);

        if (missionary != null) {
            xw.writeStartElement(MISSIONARY_TAG);
            
            missionary.toXML(xw);

            xw.writeEndElement();
        }

        if (xw.validFor(getOwner())) {

            for (Player p : sort(this.contactLevels.keySet())) {
                xw.writeStartElement(CONTACT_LEVEL_TAG);

                xw.writeAttribute(LEVEL_TAG, contactLevels.get(p));

                xw.writeAttribute(PLAYER_TAG, p);

                xw.writeEndElement();
            }

            for (Player p : sort(this.alarm.keySet())) {
                xw.writeStartElement(ALARM_TAG);

                xw.writeAttribute(PLAYER_TAG, p);

                xw.writeAttribute(VALUE_TAG, getAlarm(p).getValue());

                if (alarmTurns.containsKey(p)) {
                    xw.writeAttribute(TURN_TAG, getAlarmTurn(p));
                }

                xw.writeEndElement();
            }

            if (xw.validForSave()) {
                for (Player p : sort(this.annoyances.keySet())) {
                    xw.writeStartElement(ANNOYANCE_TAG);

                    xw.writeAttribute(PLAYER_TAG, p);

                    xw.writeAttribute(VALUE_TAG, getAnnoyance(p).write());

                    xw.writeEndElement();
                }
            }

            for (Unit unit : sort(this.ownedUnits)) {
                xw.writeStartElement(OWNED_UNITS_TAG);

                xw.writeAttribute(ID_ATTRIBUTE_TAG, unit);

                xw.writeEndElement();
            }

        } else {
            final Player client = xw.getClientPlayer();
            final ContactLevel cl = getContactLevel(client);

            if (cl != null) {
                xw.writeStartElement(CONTACT_LEVEL_TAG);

                xw.writeAttribute(LEVEL_TAG, cl);

                xw.writeAttribute(PLAYER_TAG, client);

                xw.writeEndElement();
            }

            // Under the fog of war, what the player saw last
            final boolean current = isAlarmCurrent(client);
            final Settlement view = (current) ? null
                : getTile().getKnownSettlement(client);
            final IndianSettlement known = (view instanceof IndianSettlement)
                ? (IndianSettlement)view : this;
            final Tension alarm = known.getAlarm(client);
            if (alarm != null) {
                xw.writeStartElement(ALARM_TAG);

                xw.writeAttribute(PLAYER_TAG, client);

                xw.writeAttribute(VALUE_TAG, alarm.getValue());

                final int turn = (current)
                    ? getGame().getTurn().getNumber()
                    : known.getAlarmTurn(client);
                if (turn >= 0) xw.writeAttribute(TURN_TAG, turn);

                xw.writeEndElement();
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);
        String visibleSize = xr.getAttribute(APPEARANCE_SIZE_TAG, (String) null);
        appearanceSize = isSize(visibleSize) ? visibleSize : null;
        String size = xr.getAttribute(SETTLEMENT_SIZE_TAG, (String)null);
        settlementSize = isSize(size) ? size : null;

        final Specification spec = getSpecification();

        lastTribute = xr.getAttribute(LAST_TRIBUTE_TAG, 0);

        convertProgress = xr.getAttribute(CONVERT_PROGRESS_TAG, 0);

        hunted = xr.getAttribute(HUNTED_TAG, 0);

        workFocus = xr.getAttribute(WORK_FOCUS_TAG, NativeWork.Focus.class,
                                    NativeWork.Focus.NONE);
        fixedWork.clear();
        final String[] fixed = xr.getAttribute(FIXED_WORK_TAG, "").split(" ");
        for (int i = 0; i + 1 < fixed.length; i += 2) {
            fixedWork.put(fixed[i], fixed[i+1]);
        }

        fallen.clear();
        for (String s : xr.getAttribute(FALLEN_TAG, "").split(" ")) {
            if (s.matches("\\d{1,9}")) fallen.add(Integer.valueOf(s));
        }

        learnableSkill = xr.getType(spec, LEARNABLE_SKILL_TAG,
                                    UnitType.class, (UnitType)null);

        mostHated = xr.findFreeColGameObject(getGame(), MOST_HATED_TAG,
                                             Player.class, (Player)null, false);

        for (int i = 0; i < WANTED_GOODS_COUNT; i++) {
            setWantedGoods(i, xr.getType(spec, WANTED_GOODS_TAG + i,
                                         GoodsType.class, (GoodsType)null));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChildren(FreeColXMLReader xr) throws XMLStreamException {
        // Clear containers.
        clearContactLevels();
        clearAlarm();
        annoyances.clear();
        alarmTurns.clear();
        missionary = null;
        clearOwnedUnits();

        super.readChildren(xr);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readChild(FreeColXMLReader xr) throws XMLStreamException {
        final Game game = getGame();
        final String tag = xr.getLocalName();

        if (ALARM_TAG.equals(tag)) {
            Player player = xr.findFreeColGameObject(game, PLAYER_TAG,
                Player.class, (Player)null, true);
            setAlarm(player, new Tension(xr.getAttribute(VALUE_TAG, 0)));
            final int turn = xr.getAttribute(TURN_TAG, -1);
            if (turn >= 0) setAlarmTurn(player, turn);
            xr.closeTag(ALARM_TAG);

        } else if (ANNOYANCE_TAG.equals(tag)) {
            Player player = xr.findFreeColGameObject(game, PLAYER_TAG,
                Player.class, (Player)null, true);
            setAnnoyance(player, Annoyance.read(xr.getAttribute(VALUE_TAG,
                        (String)null)));
            xr.closeTag(ANNOYANCE_TAG);

        } else if (CONTACT_LEVEL_TAG.equals(tag)) {
            ContactLevel cl = xr.getAttribute(LEVEL_TAG,
                ContactLevel.class, ContactLevel.UNCONTACTED);
            Player player = xr.findFreeColGameObject(game, PLAYER_TAG,
                Player.class, (Player)null, true);
            setContactLevel(player, cl);
            xr.closeTag(CONTACT_LEVEL_TAG);

        } else if (MISSIONARY_TAG.equals(tag)) {
            xr.nextTag();
            missionary = xr.readFreeColObject(game, Unit.class);
            missionary.setLocationNoUpdate(this);
            xr.closeTag(MISSIONARY_TAG);

        } else if (OWNED_UNITS_TAG.equals(tag)) {
            Unit unit = xr.makeFreeColObject(game, ID_ATTRIBUTE_TAG,
                                             Unit.class, true);
            addOwnedUnit(unit);
            xr.closeTag(OWNED_UNITS_TAG);

        } else {
            super.readChild(xr);
        }
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(64);
        String name = getName();
        sb.append((name == null) ? "NONAME" : name);
        Tile tile = getTile();
        if (tile != null) sb.append(" at (").append(tile.getX())
                              .append(',').append(tile.getY()).append(')');
        return sb.toString();
    }
}
