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
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.logging.Logger;

import net.sf.freecol.common.model.AIProfile;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.BuildableType;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ColonyTile;
import net.sf.freecol.common.model.FreeColObject;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.Modifier;
import net.sf.freecol.common.model.NationType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.ProductionType;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitChangeType;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.WorkLocation;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;


/**
 * Objects of this class describes the plan the AI has for a
 * {@code Colony}.
 *
 * A {@code ColonyPlan} contains a list of
 * {@link WorkLocationPlan}s which suggests the food and non-food
 * production of each {@link WorkLocation}, and a list of
 * {@link BuildableType}s to build.  It takes account of the available
 * tiles and building production, but does not make decisions to claim
 * tiles or change the current buildable.  It does takes account of
 * goods present in the colony, and overall colony size but not the
 * exact composition of the units involved.  However there is
 * extensive structure for making a trial assignment of workers in
 * {@link #assignWorkers}.
 *
 * {@link AIColony} is responsible for making
 * the real decisions.
 *
 * @see Colony
 */
public class ColonyPlan {

    private static final Logger logger = Logger.getLogger(ColonyPlan.class.getName());

    /** The things to build, and their priority. */
    private static class BuildPlan {

        public final BuildableType type;
        public double weight;
        public double support;
        public double difficulty;

        public BuildPlan(BuildableType type, double weight, double support) {
            this.type = type;
            this.weight = weight;
            this.support = support;
            this.difficulty = 1.0f;
        }

        public double getValue() {
            return weight * support / difficulty;
        }


        // Override Object

        /**
         * {@inheritDoc}
         */
        @Override
        public String toString() {
            return String.format("%s (%1.3f * %1.3f / %1.3f = %1.3f)",
                                 type.getSuffix(), weight, support,
                                 difficulty, getValue());
        }
    };

    /** Comparator to sort buildable by descending value. */
    private static final Comparator<BuildPlan> buildPlanComparator
        = Comparator.comparingDouble(BuildPlan::getValue).reversed();

    /** Require production plans to always produce an amount exceeding this. */
    private static final int LOW_PRODUCTION_THRESHOLD = 1;

    /**
     * Number of turns to require production of without exhausting the
     * input goods.
     */
    private static final int PRODUCTION_TURNOVER_TURNS = 5;

    /**
     * The food that a growing colony has left over each turn before it
     * puts people to other work, with its own people fed.
     */
    private static final int GROWTH_FOOD = 4;

    /**
     * The most workers that make building materials before a colony
     * grows.  A small colony spares one, to fell trees until there is
     * enough to build with.
     */
    private static final int BUILDERS = 2;

    /** A colony of this size, less the development preference, has a teacher. */
    private static final int TEACHING_SIZE = 8;

    /** From this "production" weight on, market goods go before liberty. */
    private static final double TRADER = 1.25;

    /** A colony that wants immigrants has a preacher from this size. */
    private static final int PREACHING_SIZE = 4;

    /** The profile of the colony (a sort of general flavour). */
    private static enum ProfileType {
        OUTPOST,
        SMALL,
        MEDIUM,
        LARGE,
        CAPITAL;

        /**
         * Chooses a suitable profile type given a size of colony.
         *
         * @param size A proposed colony size.
         * @return The colony profile type.
         */
        public static ProfileType getProfileTypeFromSize(int size) {
            return (size <= 1) ? ProfileType.OUTPOST
                : (size <= 2) ? ProfileType.SMALL
                : (size <= 4) ? ProfileType.MEDIUM
                : (size <= 8) ? ProfileType.LARGE
                : ProfileType.CAPITAL;
        }
    };
    private ProfileType profileType;

    /** Private copy of the AIMain. */
    private final AIMain aiMain;

    /** The colony this AIColony manages. */
    private final Colony colony;

 
   private final List<BuildPlan> buildPlans = new ArrayList<>();

    /** Plans for work locations available to this colony. */
    private final List<WorkLocationPlan> workPlans = new ArrayList<>();

    /** The goods types to produce. */
    private final List<GoodsType> produce = new ArrayList<>();

    /**
     * Sets of goods types to be produced in this colony.
     * Temporary variables that do not need to be serialized.
     * Note: food and luxury groups disabled as not currently used, but
     * will probably be needed in due course.  Raw building goods types
     * need to be sorted so they are a list.
     */
    //private final Set<GoodsType> foodGoodsTypes = new HashSet<>();
    private final Set<GoodsType> libertyGoodsTypes = new HashSet<>();
    private final Set<GoodsType> immigrationGoodsTypes = new HashSet<>();
    private final Set<GoodsType> militaryGoodsTypes = new HashSet<>();
    private final List<GoodsType> rawBuildingGoodsTypes = new ArrayList<>();
    private final Set<GoodsType> buildingGoodsTypes = new HashSet<>();
    private final Set<GoodsType> rawLuxuryGoodsTypes = new HashSet<>();
    //private final Set<GoodsType> luxuryGoodsTypes = new HashSet<>();
    private final Set<GoodsType> otherRawGoodsTypes = new HashSet<>();


    /**
     * Creates a new {@code ColonyPlan}.
     *
     * @param aiMain The main AI-object.
     * @param colony The colony to make a {@code ColonyPlan} for.
     */
    public ColonyPlan(AIMain aiMain, Colony colony) {
        if (aiMain == null) throw new RuntimeException("Null AIMain: " + this);
        if (colony == null) throw new RuntimeException("Null colony: " + this);

        this.aiMain = aiMain;
        this.colony = colony;
        this.profileType = ProfileType
            .getProfileTypeFromSize(colony.getUnitCount());
    }


    /**
     * Gets the main AI-object.
     *
     * @return The main AI-object.
     */
    private AIMain getAIMain() {
        return aiMain;
    }

    /**
     * Gets the specification.
     *
     * @return The specification.
     */
    private Specification spec() {
        return aiMain.getGame().getSpecification();
    }


    // Public functionality.

    /**
     * Gets the preferred goods to produce.
     *
     * @return A copy of the preferred goods production list in this plan.
     */
    public List<GoodsType> getPreferredProduction() {
        return new ArrayList<>(produce);
    }

    /**
     * Gets a copy of the current list of buildable types associated
     * with this {@code ColonyPlan}.
     *
     * @return A copy of the of {@code BuildableType}s list.
     */
    public List<BuildableType> getBuildableTypes() {
        return transform(buildPlans, alwaysTrue(), bp -> bp.type);
    }

    /**
     * Gets the best buildable type from this plan that can currently
     * be built by the colony.
     *
     * @return The best current {@code BuildableType}.
     */
    public BuildableType getBestBuildableType() {
        BuildPlan bp = find(buildPlans, p -> colony.canBuild(p.type));
        return (bp == null) ? null : bp.type;
    }

    /**
     * Get a report on the build plans.
     *
     * @return A build plan report.
     */
    public String getBuildableReport() {
        LogBuilder lb = new LogBuilder(64);
        lb.add("Buildables:\n");
        for (BuildPlan b : buildPlans) lb.add(b, "\n");
        return lb.toString();
    }

    /**
     * Gets the food-producing and non-autoproducing work location
     * plans associated with this {@code ColonyPlan}.
     *
     * @return A list of food producing plans.
     */
    public List<WorkLocationPlan> getFoodPlans() {
        return transform(workPlans, wp -> wp.isFoodPlan()
            && !wp.getWorkLocation().canAutoProduce());
    }

    /**
     * Gets the non-food-producing/non-autoproducing work location
     * plans associated with this {@code ColonyPlan}.
     *
     * @return A list of non-food producing plans.
     */
    public List<WorkLocationPlan> getWorkPlans() {
        return transform(workPlans, wp -> !wp.isFoodPlan()
            && !wp.getWorkLocation().canAutoProduce());
    }

    /**
     * Refines this plan given the colony choice of what to build.
     *
     * @param build The {@code BuildableType} to be built (may be null).
     * @param lb A {@code LogBuilder} to log to.
     */
    public void refine(BuildableType build, LogBuilder lb) {
        List<GoodsType> required
            = transform(colony.getFullRequiredGoods(build), alwaysTrue(),
                        AbstractGoods::getType);
        Map<GoodsType, List<WorkLocationPlan>> suppressed = new HashMap<>();

        // Examine a copy of the work plans, but operate on the
        // original list.  Maintain a offset between the index in the
        // copied list and the original to aid reinsertion.
        //
        // Remove any work plans to make raw/building goods that are
        // not required to complete the current buildable, but take
        // care to put such plans back again if a plan is encountered
        // that makes goods that are made from a type that was removed
        // and there is less than CARGO_SIZE/2 of that type in stock.
        // Note though in such cases the position of the
        // building-goods plans in the work plans list will have moved
        // from their usual high priority to immediately before the
        // position of the manufactured goods.
        //
        // So, for example, we should suppress tool building when a
        // colony is building a warehouse, unless we find a plan to
        // make muskets and the tool stock is low.
        //
        // FIXME: generalize this further to make tools for pioneers.
        //
        List<WorkLocationPlan> plans = new ArrayList<>(workPlans);
        int offset = 0;
        for (int i = 0; i < plans.size(); i++) {
            List<WorkLocationPlan> wls;
            WorkLocationPlan wlp = plans.get(i);
            GoodsType g = wlp.getGoodsType();
            if ((rawBuildingGoodsTypes.contains(g)
                    && !required.contains(g.getOutputType().getStoredAs()))
                || (buildingGoodsTypes.contains(g)
                    && !required.contains(g.getStoredAs()))) {
                workPlans.remove(i - offset);
                offset++;
                wls = suppressed.get(g);
                if (wls == null) wls = new ArrayList<>();
                wls.add(0, wlp); // reverses list
                suppressed.put(g, wls);
                produce.remove(g);
                lb.add(", suppress production of ", g);
            } else if (g.isRefined()
                && (rawBuildingGoodsTypes.contains(g.getInputType())
                    || buildingGoodsTypes.contains(g.getInputType()))) {
                int n = 0, idx = produce.indexOf(g);
                for (GoodsType type = g.getInputType(); type != null;
                     type = type.getInputType()) {
                    if ((wls = suppressed.get(type)) == null) break;
                    if (colony.getGoodsCount(type)
                        >= GoodsContainer.CARGO_SIZE/2) break;
                    n += wls.size();
                    while (!wls.isEmpty()) {
                        // reverses again when adding, cancelling reversal above
                        workPlans.add(i - offset, wls.remove(0));
                    }
                    produce.add(idx, type);
                    lb.add(", restore production of ", type);
                }
                offset -= n;
            }
        }

        // Tools are not on the list of things to make.  Nothing gets
        // built without them, so here they come first.
        for (GoodsType g : required) {
            if (!g.isStorable() || !g.isBuildingMaterial()
                || g.getInputType() == null || produce.contains(g)
                || findPlan(g, workPlans) == null) continue;
            final GoodsType raw = g.getInputType();
            final boolean stock = colony.getGoodsCount(raw)
                >= GoodsContainer.CARGO_SIZE/2;
            if (!stock && findPlan(raw, workPlans) == null) continue;
            // No muskets from the tools that the building waits for.
            produce.removeIf(p -> p.getInputType() == g
                && !required.contains(p));
            // A small town can not miss two people for it.
            final int at = (stock || colony.getUnitCount() >= TEACHING_SIZE)
                ? 0 : produce.size();
            produce.add(at, g);
            if (!stock && !produce.contains(raw)) produce.add(at, raw);
            lb.add(", need ", g);
        }
    }

    /**
     * Recreates the buildables and work location plans for this
     * colony.
     */
    public void update() {
        // Update the profile type.
        profileType = ProfileType.getProfileTypeFromSize(colony.getUnitCount());

        // Build the total map of all possible production with standard units.
        Map<GoodsType, Map<WorkLocation, Integer>> production
            = createProductionMap();

        // Set the goods type lists, and prune production of manufactured
        // goods that are missing raw materials and other non-interesting.
        updateGoodsTypeLists(production);

        // Set the preferred raw materials.  Prune production and
        // goods lists further removing the non-preferred new world
        // raw and refined materials.
        updateRawMaterials(production);

        // The buildables depend on the profile type, the goods type lists
        // and/or goods-to-produce list.
        updateBuildableTypes();

        // Make plans for each valid <goods, location> production and
        // complete the list of goods to produce.
        updatePlans(production);
    }


    // Internals

    /**
     * Creates a map of potential production of all goods types
     * from all available work locations using the default unit type.
     * Includes non-workable locations (e.g. chapel, colony-center-tile)
     * as their production can influence the choice of goods to produce.
     *
     * @return The map of potential production.
     */
    private Map<GoodsType, Map<WorkLocation, Integer>> createProductionMap() {
        Map<GoodsType, Map<WorkLocation, Integer>> production = new HashMap<>();
        for (WorkLocation wl : colony.getAvailableWorkLocationsList()) {
            for (GoodsType g : spec().getGoodsTypeList()) {
                int p = wl.getGenericPotential(g);
                if (p > 0) {
                    Map<WorkLocation, Integer> m = production.get(g);
                    if (m == null) {
                        m = new HashMap<>();
                        production.put(g, m);
                    }
                    m.put(wl, p);
                }
            }
        }
        return production;
    }

    /**
     * Updates the goods type lists.  The categories are:<UL>
     * <LI>food</LI>
     * <LI>liberty</LI>
     * <LI>immigration</LI>
     * <LI>military</LI>
     * <LI>raw building</LI>
     * <LI>building</LI>
     * <LI>raw luxury</LI>
     * <LI>luxury</LI>
     * <LI>raw other</LI>
     * </UL>
     *
     * Ignore raw materials which can not be refined and refined goods
     * that have no raw materials available.  Also ignore other goods
     * that do not fit these categories (e.g. trade goods).
     *
     * @param production The production map.
     */
    private void updateGoodsTypeLists(Map<GoodsType, Map<WorkLocation, Integer>> production) {
        //foodGoodsTypes.clear();
        libertyGoodsTypes.clear();
        immigrationGoodsTypes.clear();
        militaryGoodsTypes.clear();
        rawBuildingGoodsTypes.clear();
        buildingGoodsTypes.clear();
        rawLuxuryGoodsTypes.clear();
        //luxuryGoodsTypes.clear();
        otherRawGoodsTypes.clear();
        for (GoodsType g : new ArrayList<>(production.keySet())) {
            if (g.isFoodType()) {
                ;//foodGoodsTypes.add(g);
            } else if (g.isLibertyType()) {
                libertyGoodsTypes.add(g);
            } else if (g.isImmigrationType()) {
                immigrationGoodsTypes.add(g);
            } else if (g.getMilitary()) {
                militaryGoodsTypes.add(g);
            } else if (g.isRawBuildingMaterial()) {
                if (g.isRawMaterialForUnstorableBuildingMaterial()) {
                    rawBuildingGoodsTypes.add(g);
                }
            } else if (g.isBuildingMaterial()
                    && g.getInputType().isRawBuildingMaterial()) {
                if (!g.isStorable()) {
                    buildingGoodsTypes.add(g);
                }
            } else if (g.isNewWorldGoodsType()) {
                rawLuxuryGoodsTypes.add(g);
            } else if (g.isRefined()) {
                ;//luxuryGoodsTypes.add(g);
            } else if (g.isFarmed()) {
                otherRawGoodsTypes.add(g);
            } else { // Not interested in this goods type.  Should not happen.
                logger.warning("Ignoring goods type " + g
                    + " at " + colony.getName());
                production.remove(g);
            }
        }
    }

    /**
     * Chooses the two best raw materials, updating the production
     * map and lists.
     *
     * FIXME: scale with colony size.
     *
     * @param production The production map.
     */
    private void updateRawMaterials(Map<GoodsType, Map<WorkLocation, Integer>> production) {
        Player player = colony.getOwner();
        Market market = player.getMarket();
        NationType nationType = player.getNationType();
        GoodsType primaryRawMaterial = null;
        GoodsType secondaryRawMaterial = null;
        int primaryValue = -1;
        int secondaryValue = -1;

        produce.clear();
        List<GoodsType> rawMaterials = new ArrayList<>(rawLuxuryGoodsTypes);
        rawMaterials.addAll(otherRawGoodsTypes);
        for (GoodsType g : rawMaterials) {
            int value = sum(production.get(g).entrySet(), Entry::getValue);
            if (value <= LOW_PRODUCTION_THRESHOLD) {
                production.remove(g);
                continue;
            }
            if (market != null) {
                // If the market is available, weight by sale price of
                // the material, or if it is the raw material for a
                // refined goods type, the average of the raw and
                // refined goods prices.
                if (g.getOutputType() == null) {
                    value *= market.getSalePrice(g, 1);
                } else if (production.containsKey(g.getOutputType())) {
                    value *= (market.getSalePrice(g, 1)
                        + market.getSalePrice(g.getOutputType(), 1)) / 2;
                }
            }
            if (nationType.hasModifier(g.getId())) {
                value = (value * 12) / 10; // Bonus for national advantages
            }
            final AIPlayer aip = getAIMain().getAIPlayer(player);
            if (aip instanceof EuropeanAIPlayer) { // Preferred goods
                value = (int)Math.round(value
                    * ((EuropeanAIPlayer)aip).getGoodsWeight(g));
            }
            if (value > secondaryValue && secondaryRawMaterial != null) {
                production.remove(secondaryRawMaterial);
                production.remove(secondaryRawMaterial.getOutputType());
                if (rawLuxuryGoodsTypes.remove(secondaryRawMaterial)) {
                    ;//luxuryGoodsTypes.remove(secondaryRawMaterial.getOutputType());
                } else {
                    otherRawGoodsTypes.remove(secondaryRawMaterial);
                }
            }
            if (value > primaryValue) {
                secondaryRawMaterial = primaryRawMaterial;
                secondaryValue = primaryValue;
                primaryRawMaterial = g;
                primaryValue = value;
            } else if (value > secondaryValue) {
                secondaryRawMaterial = g;
                secondaryValue = value;
            }
        }
        if (primaryRawMaterial != null) {
            produce.add(primaryRawMaterial);
            if (primaryRawMaterial.getOutputType() != null) {
                produce.add(primaryRawMaterial.getOutputType());
            }
            if (secondaryRawMaterial != null) {
                produce.add(secondaryRawMaterial);
                if (secondaryRawMaterial.getOutputType() != null) {
                    produce.add(secondaryRawMaterial.getOutputType());
                }
            }
        }
        if (market != null) addFurtherWares(production, market);
    }

    /**
     * Add what can be made of the wares themselves, if that pays, and at
     * the end what can be made of food that is left over.
     *
     * @param production The production map.
     * @param market The {@code Market} to sell to.
     */
    private void addFurtherWares(Map<GoodsType, Map<WorkLocation, Integer>> production,
                                 Market market) {
        for (GoodsType g : spec().getGoodsTypeList()) {
            final GoodsType raw = g.getInputType();
            if (raw == null || !production.containsKey(g)
                || produce.contains(g) || g.getMilitary()
                || g.isBuildingMaterial()) continue;
            if (raw.isFoodType()) {
                produce.add(g);
            } else if (raw.isRefined() && produce.contains(raw)
                && market.getSalePrice(g.getStoredAs(), 1)
                    > market.getSalePrice(raw, 1)) {
                produce.add(produce.indexOf(raw) + 1, g);
            }
        }
    }

    /**
     * What does work in a building use up, if that is not simply what
     * the goods are made from?  Such as the drink in a tavern, that makes
     * liberty.
     *
     * @param type The {@code BuildingType} to work in.
     * @param goodsType The {@code GoodsType} to make.
     * @return The {@code GoodsType} used, or null if nothing special.
     */
    private static GoodsType getSupply(BuildingType type, GoodsType goodsType) {
        if (goodsType.isRefined()) return null;
        final ProductionType pt = find(type.getAvailableProductionTypes(false),
            p -> p.getOutput(goodsType) != null);
        final AbstractGoods input = (pt == null) ? null : first(pt.getInputs());
        return (input == null) ? null : input.getType();
    }

    /**
     * Is there a supply of some goods in the colony?
     *
     * @param goodsType The {@code GoodsType} needed.
     * @return True if it is made here, or there is enough in store.
     */
    private boolean hasSupply(GoodsType goodsType) {
        return colony.getGoodsCount(goodsType) >= GoodsContainer.CARGO_SIZE/2
            || any(spec().getGoodsTypeList(), g -> g.getStoredAs() == goodsType
                && colony.getTotalProductionOf(g) > 0);
    }


    // Relative weights of the various building categories.
    // FIXME: split out/parameterize into a "building strategy"
    //
    // BuildableTypes that improve breeding.
    private static final double BREEDING_WEIGHT    = 0.1;
    // BuildableTypes that improve building production.
    private static final double BUILDING_WEIGHT    = 0.9;
    // BuildableTypes that produce defensive units.
    private static final double DEFENCE_WEIGHT     = 0.1;
    // BuildableTypes that provide export ability.
    private static final double EXPORT_WEIGHT      = 0.6;
    // BuildableTypes that allow water to be used.
    private static final double FISH_WEIGHT        = 0.25;
    // BuildableTypes that improve the colony fortifications.
    private static final double FORTIFY_WEIGHT     = 0.3;
    // BuildableTypes that improve immigration production.
    private static final double IMMIGRATION_WEIGHT = 0.5;
    // BuildableTypes that improve liberty production.
    private static final double LIBERTY_WEIGHT     = 0.75;
    // BuildableTypes that improve military goods production.
    private static final double MILITARY_WEIGHT    = 0.4;
    // BuildableTypes that improve luxury goods production.
    private static final double PRODUCTION_WEIGHT  = 0.25;
    // BuildableTypes that improve colony storage.
    private static final double REPAIR_WEIGHT      = 0.1;
    // BuildableTypes that improve colony storage.
    private static final double STORAGE_WEIGHT     = 0.85;
    // BuildableTypes that improve education.
    private static final double TEACH_WEIGHT       = 0.2;
    // BuildableTypes that improve transport.
    private static final double TRANSPORT_WEIGHT   = 0.15;

    /**
     * Finds a build plan for this type.
     *
     * @param type The {@code BuildableType} to search for.
     * @return A {@code BuildPlan} with this type, or null if not found.
     */
    private BuildPlan findBuildPlan(BuildableType type) {
        return find(buildPlans, bp -> bp.type == type);
    }

    /**
     * Adds or improves the priority of a buildable in a list.
     *
     * @param type The {@code BuildableType} to use.
     * @param weight The relative weight of this class of buildable with
     *     respect to other buildable classes.
     * @param support The support for this buildable within its class.
     * @return True if this type was prioritized.
     */
    private boolean prioritize(BuildableType type,
                               double weight, double support) {
        BuildPlan bp = findBuildPlan(type);
        if (bp == null) {
            buildPlans.add(new BuildPlan(type, weight, support));
            return true;
        }
        if (bp.weight * bp.support < weight * support) {
            bp.weight = weight;
            bp.support = support;
            return true;
        }
        return false;
    }

    /**
     * Given a buildable that improves production of a goods type,
     * prioritize it.
     *
     * @param type The {@code BuildableType} to consider.
     * @param goodsType The {@code GoodsType} improved by the buildable.
     * @return True if this type was prioritized.
     */
    private boolean prioritizeProduction(BuildableType type,
                                         GoodsType goodsType) {
        Player player = colony.getOwner();
        NationType nationType = player.getNationType();
        final AIPlayer aiPlayer = getAIMain().getAIPlayer(player);
        boolean ret = false;
        double factor = 1.0;
        if (nationType.hasModifier(goodsType.getId())) {
            // Handles building, agriculture, furTrapping advantages
            factor *= 1.2;
        }
        if (goodsType.getMilitary()) {
            factor = aiPlayer.getAIWeight("military", factor);
            ret = prioritize(type, MILITARY_WEIGHT * factor,
                1.0/*FIXME: amount present wrt amount to equip*/);
        } else if (goodsType.isBuildingMaterial() && !goodsType.isStorable()) {
            factor = aiPlayer.getAIWeight("construct", factor);
            ret = prioritize(type, BUILDING_WEIGHT * factor,
                1.0/*FIXME: need for this type*/);
        } else if (goodsType.isLibertyType()) {
            if (player.isREF()) return false; // no bells for REF colonies
            factor = aiPlayer.getAIWeight("liberty", 1.0);
            // Twice as much needed where liberty holds back growth.
            ret = prioritize(type, LIBERTY_WEIGHT * factor,
                (colony.getSonsOfLiberty() >= 100) ? 0.01
                    : (canGrow()) ? 1.0 : 2.0);
        } else if (goodsType.isImmigrationType()) {
            // Nobody comes over for the sake of religion any more
            if (!player.isColonial()) return false;
            factor = aiPlayer.getAIWeight("immigration", factor);
            ret = prioritize(type, IMMIGRATION_WEIGHT * factor,
                1.0/*FIXME: Brewster?*/);
        } else if (produce.contains(goodsType)) {
            factor = aiPlayer.getAIWeight("production", factor)
                * aiPlayer.getAIWeight(goodsType.getId(), 1.0);
            double f = 0.1 * colony.getTotalProductionOf(goodsType.getInputType());
            ret = prioritize(type, PRODUCTION_WEIGHT * factor,
                f/*FIXME: improvement?*/);
        }
        return ret;
    }

    /**
     * Updates the build plans for this colony.
     */
    private void updateBuildableTypes() {
        final EuropeanAIPlayer euaip = (EuropeanAIPlayer) getAIMain()
            .getAIPlayer(colony.getOwner());
        buildPlans.clear();

        int maxLevel;
        switch (profileType) {
        case OUTPOST:
        case SMALL:   maxLevel = 1; break;
        case MEDIUM:  maxLevel = 2; break;
        case LARGE:   maxLevel = 3; break;
        case CAPITAL: maxLevel = 4; break;
        default:
            throw new IllegalStateException("Bogus profile type: "
                + profileType);
        }

        Player player = colony.getOwner();
        for (BuildingType type : transform(spec().getBuildingTypeList(),
                                           bt -> colony.canBuild(bt))) {
            boolean expectFail = false;

            // Exempt defence and export from the level check.
            if (type.hasModifier(Modifier.DEFENCE)) {
                // Strongholds want walls soon, but no great fortress.
                double factor = (type.getLevel() > 1
                    && euaip.getAIWeight("stronghold", 0.0) > 0.0) ? 0.2
                    : euaip.getAIWeight("fortify", 1.0);
                prioritize(type, FORTIFY_WEIGHT * factor,
                    1.0/*FIXME: 0 if FF underway*/);
            }
            if (type.hasAbility(Ability.EXPORT)) {
                double factor = euaip.getAIWeight("export", 1.0);
                // Most useful where the wares wait for a ship in vain.
                final int full = count(spec().getStorableGoodsTypeList(),
                    g -> !g.isFoodType() && !g.isBuildingMaterial()
                        && !g.isRawBuildingMaterial() && !g.getMilitary()
                        && colony.getGoodsCount(g) >= colony.getWarehouseCapacity());
                prioritize(type, EXPORT_WEIGHT * factor,
                    1.0 + Math.min(2, full) / 2.0);
            }

            // Skip later stage buildings for smaller settlements.
            if (type.getLevel() > maxLevel) continue;

            // Scale docks by the improvement available to the food supply.
            if (type.hasAbility(Ability.PRODUCE_IN_WATER)) {
                double factor = 0.0;
                if (!colony.hasAbility(Ability.PRODUCE_IN_WATER)
                    && colony.getTile().isShore()) {
                    int landFood = 0, seaFood = 0;
                    for (Tile t : transform(colony.getTile().getSurroundingTiles(1,1),
                            t2 -> (t2.getOwningSettlement() == colony || player.canClaimForSettlement(t2)))) {
                        for (AbstractGoods ag : t.getSortedPotential()) {
                            if (ag.isFoodType()) {
                                if (t.isLand()) {
                                    landFood += ag.getAmount();
                                } else {
                                    seaFood += ag.getAmount();
                                }
                            }
                        }
                    }
                    factor = (seaFood + landFood == 0) ? 0.0
                        : seaFood / (double)(seaFood + landFood);
                }
                prioritize(type, FISH_WEIGHT, factor);
            }

            if (type.hasAbility(Ability.BUILD)) {
                double factor = euaip.getAIWeight("build", 1.0);
                double support = (any(type.getAbilities(Ability.BUILD),
                                      Ability::hasScope)) ? 0.1 : 1.0;
                prioritize(type, BUILDING_WEIGHT * factor,
                    support/*FIXME: need for the thing now buildable*/);
            }

            if (type.hasAbility(Ability.TEACH)) {
                double factor = euaip.getAIWeight("teach", 1.0);
                // Twice as useful with a teacher and students at hand.
                prioritize(type, TEACH_WEIGHT * factor,
                    (euaip.getAIProfile() != null
                        && any(colony.getUnits(), u -> type.canAdd(u.getType())
                            && getStudentCount(colony, u) > 0)) ? 2.0
                        : 1.0);
            }

            if (type.hasAbility(Ability.REPAIR_UNITS)) {
                double factor = euaip.getAIWeight("repair", 1.0);
                prioritize(type, REPAIR_WEIGHT * factor,
                    1.0/*FIXME: #units-to-repair, has-Europe etc*/);
            }

            GoodsType output = type.getProducedGoodsType();
            if (output != null) {
                final GoodsType supply = getSupply(type, output);
                boolean useful = false;
                if (supply == null || hasSupply(supply)) {
                    // All ways of working there count
                    for (GoodsType g : transform(flatten(List.of(true, false),
                                b -> flatten(type.getAvailableProductionTypes(b),
                                    ProductionType::getOutputs)), alwaysTrue(),
                            AbstractGoods::getType)) {
                        useful |= prioritizeProduction(type, g);
                    }
                }
                // Allow failure if this building can not build.
                if (!useful) expectFail = true;
            } else {
                for (GoodsType g : spec().getGoodsTypeList()) {
                    if (type.hasModifier(g.getId())) {
                        if (!prioritizeProduction(type, g)) {
                            expectFail = true;
                        }
                    }
                }
                // Hacks.  No good way to make this really generic.
                if (type.hasModifier(Modifier.WAREHOUSE_STORAGE)) {
                    double factor = euaip.getAIWeight("storage", 1.0);
                    prioritize(type, STORAGE_WEIGHT * factor,
                        1.0/*FIXME: amount of goods*/);
                }
                if (type.hasModifier(Modifier.BREEDING_DIVISOR)) {
                    prioritize(type, BREEDING_WEIGHT,
                        1.0/*FIXME: horses present?*/);
                }
            }

            if (!expectFail && findBuildPlan(type) == null) {
                logger.warning("No building priority found for: " + type);
            }
        }

        double wagonNeed = 0.0;
        if (!colony.isConnectedPort()) { // Inland colonies need transportation
            int wagons = euaip.getNeededWagons(colony.getTile());
            wagonNeed = (wagons <= 0) ? 0.0 : (wagons > 3) ? 1.0
                : wagons / 3.0;
        }
        for (UnitType unitType : transform(spec().getUnitTypeList(),
                                           ut -> colony.canBuild(ut))) {
            if (unitType.hasAbility(Ability.NAVAL_UNIT)) {
                ; // FIXME: decide to build a ship
            } else if (unitType.isDefensive()) {
                if (euaip.needsMoreArtillery()) {
                    prioritize(unitType, DEFENCE_WEIGHT,
                        1.0/*FIXME: how badly defended?*/);
                }
            } else if (wagonNeed > 0.0
                && unitType.hasAbility(Ability.CARRY_GOODS)) {
                double factor = euaip.getAIWeight("transport", 1.0);
                prioritize(unitType, TRANSPORT_WEIGHT * factor,
                    wagonNeed/*FIXME: type.getSpace()*/);
            } else if (unitType.hasAbility(Ability.CARRY_GOODS)
                && euaip.wantsTradeWagon(colony)) {
                prioritize(unitType, EXPORT_WEIGHT
                    * euaip.getAIWeight("transport", 1.0), 1.0);
            }
        }

        // Weight by lower required goods.
        for (BuildPlan bp : buildPlans) {
            int difficulty = sum(bp.type.getRequiredGoods(),
                ag -> ag.getAmount() > colony.getGoodsCount(ag.getType()),
                ag -> {
                    final GoodsType type = ag.getType();
                    return (ag.getAmount() - colony.getGoodsCount(type))
                    // Penalize building with type that can not be
                    // made locally.
                        * ((produce.contains(type.getInputType())) ? 1 : 5);
                });
            bp.difficulty = Math.max(1.0f, Math.sqrt((double)difficulty));
        }

        buildPlans.sort(buildPlanComparator);
    }

    /**
     * Makes a plan for each type of possible production, that is
     * those work locations that can use a unit or can auto-produce.
     * Note that this will almost certainly include clashes over work
     * locations.  That gets sorted out elsewhere as ColonyPlans do
     * not examine the units present.
     *
     * With the complete list of work plans, finish creating the list
     * of goods to produce.
     *
     * Then filter out the auto-production plans as they are not
     * going to be helpful for unit allocation.
     *
     * Finally sort by desirability.
     *
     * @param production A map of the goods type and production.
     */
    private void updatePlans(Map<GoodsType, Map<WorkLocation, Integer>> production) {
        workPlans.clear();
        // Do not make plans to produce into a full warehouse.
        final Predicate<Entry<GoodsType, Map<WorkLocation, Integer>>> fullPred = (e) -> {
            GoodsType g = e.getKey().getStoredAs();
            return !g.isStorable() || g.limitIgnored()
                || colony.getGoodsCount(g) < colony.getWarehouseCapacity();
        };            
        forEachMapEntry(production, fullPred, e -> {
                for (WorkLocation wl : transform(e.getValue().keySet(),
                        w -> (w.canBeWorked() || w.canAutoProduce()))) {
                    workPlans.add(new WorkLocationPlan(getAIMain(), wl, e.getKey()));
                }
            });

        // Now we have lots of plans, determine what goods to produce.
        updateProductionList(production);

        // Filter out plans that can not use a unit.
        List<WorkLocationPlan> oldPlans = new ArrayList<>(workPlans);
        workPlans.clear();
        workPlans.addAll(transform(oldPlans,
                                   w -> w.getWorkLocation().canBeWorked()));

        // Sort the work plans by earliest presence in the produce
        // list, and then by amount.  If the type of goods produced is
        // not on the produce list, then make sure such plans sort to
        // the end, except for food plans.
        final Comparator<WorkLocationPlan> comp
            = cachingIntComparator((WorkLocationPlan wp) -> {
                    final GoodsType gt = wp.getGoodsType();
                    int i = produce.indexOf(gt);
                    return (i < 0 && !gt.isFoodType()) ? 99999 : i;
                })
            // Should be in reverse order (highest value first)
            .thenComparingInt((WorkLocationPlan wp) -> {
                return wp.getWorkLocation().getGenericPotential(wp.getGoodsType()) * -1;
                })

            .thenComparing(WorkLocationPlan::getGoodsType,
                           GoodsType.goodsTypeComparator);
        workPlans.sort(comp);
    }

    /**
     * Add the other goods types to the production list.  When this is
     * called the new world goods production is already present on the
     * produce list.  Ignores food which is treated separately.
     *
     * @param production A map of the production.
     */
    private void updateProductionList(final Map<GoodsType, Map<WorkLocation, Integer>> production) {
        final Comparator<GoodsType> productionComparator
            = cachingIntComparator((GoodsType gt) ->
                sum(production.get(gt).values(), Integer::intValue))
                .reversed();

        // The new world production, for now all there is.
        final List<GoodsType> trade = new ArrayList<>(produce);

        // If we need liberty put it before the new world production,
        // or for a trader in a colony that can still grow, after the
        // best goods for the market.
        if (colony.getSonsOfLiberty() < 100) {
            int at = 0;
            if (getAIMain().getAIPlayer(colony.getOwner())
                    .getAIWeight("production", 1.0) >= TRADER
                && canGrow() && !trade.isEmpty()) {
                at = 1; // And all that is made of them
                while (at < trade.size() && trade.get(at).getInputType()
                    == trade.get(at - 1)) at++;
            }
            produce.addAll(at, transform(libertyGoodsTypes,
                    gt -> production.containsKey(gt),
                    Function.<GoodsType>identity(), productionComparator));
        }

        // Always add raw/building materials first, beginning with the
        // raw material that has the best single place to work.
        rawBuildingGoodsTypes.sort(cachingIntComparator((GoodsType gt) ->
                max(production.get(gt).values(), Integer::intValue))
            .reversed());
        final ToIntFunction<GoodsType> indexer = gt ->
            rawBuildingGoodsTypes.indexOf(gt.getInputType());
        List<GoodsType> toAdd = new ArrayList<>();
        toAdd.addAll(transform(buildingGoodsTypes,
                gt -> production.containsKey(gt)
                    && (colony.getGoodsCount(gt.getInputType())
                        >= GoodsContainer.CARGO_SIZE/2
                        || production.containsKey(gt.getInputType())),
                Function.<GoodsType>identity(),
                Comparator.comparingInt(indexer).reversed()));

        // The best one is last and goes to the front.  If there are
        // others they are for the hands that are left.
        for (GoodsType make : toAdd) {
            GoodsType raw = make.getInputType();
            if (make != toAdd.get(toAdd.size() - 1)) {
                if (production.containsKey(raw)) produce.add(raw);
                produce.add(make);
            } else if (production.containsKey(raw)) {
                if (colony.getGoodsCount(raw) >= GoodsContainer.CARGO_SIZE/2) {
                    produce.add(raw); // Add at the end, enough in stock
                    produce.add(0, make);
                } else {
                    produce.add(0, make);
                    produce.add(0, raw);
                }
            } else {
                produce.add(0, make);
            }
        }

        // Military goods after lucrative production.
        produce.addAll(transform(militaryGoodsTypes,
                                 gt -> production.containsKey(gt),
                                 Function.<GoodsType>identity(),
                                 productionComparator));

        // Immigration last, but in larger colonies of a nation that
        // wants immigrants right after construction.
        if (colony.getOwner().getEurope() != null
            && colony.getOwner().isColonial()) {
            final double weight = getAIMain().getAIPlayer(colony.getOwner())
                .getAIWeight("immigration", 1.0);
            final int at = (colony.getUnitCount()
                    >= ((weight > 1.0) ? PREACHING_SIZE : TEACHING_SIZE)
                && !trade.isEmpty() && produce.contains(trade.get(0)))
                ? produce.indexOf(trade.get(0)) : produce.size();
            produce.addAll(at, transform(immigrationGoodsTypes,
                                     gt -> production.containsKey(gt),
                                     Function.<GoodsType>identity(),
                                     productionComparator));
        }
    }

    /**
     * Finds a plan on a list that produces a given goods type.
     *
     * @param goodsType The {@code GoodsType} to produce.
     * @param plans The list of {@code WorkLocationPlan}s to check.
     * @return The first plan found that produces the goods type, or null
     *     if none found.
     */
    private WorkLocationPlan findPlan(GoodsType goodsType,
                                      List<WorkLocationPlan> plans) {
        return find(plans, wlp -> wlp.getGoodsType() == goodsType);
    }

    /**
     * Gets the best worker to execute a work location plan.
     * - The most productive one wins (which will automatically pick a
     *   relevant expert).
     * - If they are all relevant experts, pick any.
     * - Pick the unit that can upgrade to the required expert with the most
     *     relevant experience or least irrelevant expertise.
     * - Pick a unit that can not upgrade at all.
     * - Pick an otherwise upgradeable unit with the most relevant experience
     *     or least irrelevant experience.
     * - Pick the least skillful unit.
     *
     * Public for the benefit of the test suite.
     *
     * @param wl The {@code WorkLocation} to work at.
     * @param goodsType The {@code GoodsType} to make.
     * @param workers A list of potential {@code Unit}s to try.
     * @return The best worker for the job.
     */
    protected static Unit getBestWorker(WorkLocation wl, GoodsType goodsType,
                                        List<Unit> workers) {
        if (workers == null || workers.isEmpty()) return null;
        final Colony colony = wl.getColony();
        final GoodsType outputType = (goodsType.isStoredAs())
            ? goodsType.getStoredAs() : goodsType;

        // Avoid some nasty autodestructions by accepting singleton
        // workers that do *something*.
        if (workers.size() == 1) {
            Unit u = workers.get(0);
            if (!wl.canAdd(u)) return null;
            Location oldLoc = u.getLocation();
            GoodsType oldWork = u.getWorkType();
            u.setLocation(wl);
            u.changeWorkType(goodsType);
            int production = wl.getProductionOf(u, goodsType);
            u.setLocation(oldLoc);
            u.changeWorkType(oldWork);
            return (production > 0) ? u : null;
        }

        // Do not mutate the workers list!
        List<Unit> todo = new ArrayList<>(workers);
        List<Unit> best = new ArrayList<>();
        int bestValue = colony.getAdjustedNetProductionOf(outputType);
        Unit special = null;
        best.clear();
        for (Unit u : transform(todo, u2 -> wl.canAdd(u2))) {
            Location oldLoc = u.getLocation();
            GoodsType oldWork = u.getWorkType();
            u.setLocation(wl);
            u.changeWorkType(goodsType);

            int value = colony.getAdjustedNetProductionOf(outputType);
            if (value > bestValue) {
                bestValue = value;
                best.clear();
                best.add(u);
                if (u.getType().getExpertProduction() == goodsType) {
                    special = u;
                }
            } else if (value == bestValue && !best.isEmpty()) {
                best.add(u);
                if (u.getType().getExpertProduction() == goodsType) {
                    special = u;
                }
            }

            u.setLocation(oldLoc);
            u.changeWorkType(oldWork);
        }

        switch (best.size()) {
        case 0: return null; // Not good.  No unit improves production.
        case 1: return best.get(0);
        default:todo.clear(); todo.addAll(best); break;
        }
        // Several winners including an expert implies they are all experts.
        if (special != null) return special;

        // Partition units into those that can upgrade-by-experience
        // to the relevant expert (which we favour), those that can
        // upgrade-by-experience in some way but not to the expert
        // (which we avoid), and the rest.  Within the groups, favour
        // those with the most relevant experience and the least irrelevant
        // experience.
        Specification spec = colony.getSpecification();
        UnitType expert = spec.getExpertForProducing(goodsType);
        best.clear();
        bestValue = Integer.MIN_VALUE;
        for (Unit u : todo) {
            boolean relevant = u.getWorkType() == goodsType;
            int score = (relevant) ? u.getExperience() : -u.getExperience();
            if (expert != null
                && u.getUnitChange(UnitChangeType.EXPERIENCE, expert) != null) {
                score += 10000;
            } else if (expert != null
                && u.getUnitChange(UnitChangeType.EXPERIENCE) != null) {
                score -= 10000;
            }
            if (score > bestValue) {
                best.clear();
                best.add(u);
                bestValue = score;
            } else if (score == bestValue) {
                best.add(u);
            }
        }
        switch (best.size()) {
        case 0: break;
        case 1: return best.get(0);
        default:todo.clear(); todo.addAll(best); break;
        }

        // Use the unit with the least skill, in the hope that
        // remaining experts will be called upon in due course.
        int worstSkill = Integer.MAX_VALUE;
        special = null;
        for (Unit u : todo) {
            if (u.getType().getSkill() < worstSkill) {
                special = u;
                worstSkill = u.getType().getSkill();
            }
        }
        return special;
    }

    /**
     * Equips a unit for a role, trying all possibilities if a military role
     * was called for.
     *
     * @param spec The {@code Specification} defining the roles.
     * @param unit The {@code Unit} to equip if possible.
     * @param role The {@code Role} for the unit to take.
     * @param colony The {@code Colony} storing the equipment.
     * @return True if the unit was equipped.
     */
    private static boolean fullEquipUnit(Specification spec, Unit unit, Role role, Colony colony) {
        return colony.equipForRole(unit, role, role.getMaximumCount());
    }

    /**
     * Get the personality of the owner of the colony.
     *
     * @return An {@code AIProfile}, or null if it has none.
     */
    private AIProfile getAIProfile() {
        final AIPlayer aiPlayer = getAIMain().getAIPlayer(colony.getOwner());
        return (aiPlayer instanceof EuropeanAIPlayer)
            ? ((EuropeanAIPlayer)aiPlayer).getAIProfile() : null;
    }

    /**
     * How much food should be left over each turn?  Children are born
     * from it, as long as there is room for them.  Development is about
     * large colonies.
     *
     * @return The surplus wanted, zero without an AI profile.
     */
    private int getFoodGoal() {
        final AIProfile profile = getAIProfile();
        return (profile == null
            || colony.governmentChange(colony.getUnitCount() + 1) < 0) ? 0
            : GROWTH_FOOD + profile.getDevelopment() - AIProfile.NEUTRAL;
    }

    /**
     * Can the colony take one more without a worse government?
     *
     * @return True if one more makes no difference or is better.
     */
    private boolean canGrow() {
        return colony.getSonsOfLiberty() >= 100
            || colony.governmentChange(colony.getUnitCount() + 1) >= 0;
    }

    private static boolean isTeaching(Unit unit) {
        return unit.getLocation() instanceof WorkLocation
            && ((WorkLocation)unit.getLocation()).canTeach();
    }

    /**
     * How many people in a colony do the work of an expert without being
     * one, and can learn it from him?
     *
     * @param col The {@code Colony} to check.
     * @param teacher The expert {@code Unit}.
     * @return The number of useful students.
     */
    private static int getStudentCount(Colony col, Unit teacher) {
        final GoodsType trade = teacher.getType().getExpertProduction();
        return (trade == null) ? 0 : count(col.getUnits(), u ->
            u.getWorkType() == trade && !isTeaching(u) && u.canBeStudent(teacher));
    }

    /**
     * Put a teacher in a school.
     *
     * @param col The {@code Colony} with the school.
     * @param teacher The {@code Unit} to put there.
     * @return True if there is a place for him.
     */
    private static boolean startSchool(Colony col, Unit teacher) {
        final Building school = find(col.getBuildings(),
            b -> b.canTeach() && b.canAdd(teacher));
        if (school == null) return false;
        teacher.setLocation(school);
        teacher.changeWorkType(null);
        return true;
    }

    /**
     * Let the expert with the most useful students teach, if the colony
     * is large enough to miss his work.  The more a player cares for
     * development, the smaller that is.
     *
     * @param col The scratch {@code Colony}, with the workers in place.
     * @param idle The {@code Unit}s without work, updated if one of them
     *     becomes the teacher.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void appointTeacher(Colony col, List<Unit> idle, LogBuilder lb) {
        final AIProfile profile = getAIProfile();
        if (profile == null || !any(col.getBuildings(), Building::canTeach)
            || col.getUnitCount() < TEACHING_SIZE - profile.getDevelopment()) return;
        final List<Unit> candidates = col.getUnitList();
        candidates.addAll(idle);
        Unit best = null;
        int most = 0;
        for (Unit u : candidates) {
            final int n = (isTeaching(u) || !any(col.getBuildings(),
                    b -> b.canTeach() && b.canAdd(u))) ? 0
                : getStudentCount(col, u);
            if (n > most) {
                most = n;
                best = u;
            }
        }
        if (best == null) return;
        final Location old = best.getLocation();
        final GoodsType work = best.getWorkType();
        final GoodsType food = spec().getPrimaryFoodType();
        if (!startSchool(col, best)) return;
        if (col.getAdjustedNetProductionOf(food) < 0
            && !replaceFarmer(col, old, work)) {
            best.setLocation(old);
            best.changeWorkType(work);
            return;
        }
        idle.remove(best);
        lb.add("    ", best.getId(), "(", best.getType().getSuffix(),
               ") -> teacher\n");
    }

    /**
     * Let somebody else grow the food that a new teacher no longer does.
     *
     * @param col The scratch {@code Colony}, with the workers in place.
     * @param place Where the teacher worked.
     * @param work What the teacher made there.
     * @return True if the colony can feed itself again.
     */
    private static boolean replaceFarmer(Colony col, Location place,
                                         GoodsType work) {
        if (work == null || !work.isFoodType()) return false;
        final GoodsType food = col.getSpecification().getPrimaryFoodType();
        for (Unit u : col.getUnitList()) {
            final Location from = u.getLocation();
            final GoodsType job = u.getWorkType();
            if (job == null || job.isFoodType() || isTeaching(u)
                || u.getType().getExpertProduction() == job) continue;
            u.setLocation(place);
            u.changeWorkType(work);
            if (col.getAdjustedNetProductionOf(food) >= 0) return true;
            u.setLocation(from);
            u.changeWorkType(job);
        }
        return false;
    }

    /**
     * Where all are rebels already, liberty is not on the list of things
     * to make.  It still counts for the founding fathers, so let those
     * who are left without work make it, as long as there is food for
     * them.  With more people there may be a few loyalists for a while,
     * but the bells are worth more than the work that is lost by it.
     *
     * @param col The scratch {@code Colony}, with the workers in place.
     * @param idle The {@code Unit}s without work, updated with those
     *     that find it here.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void employIdle(Colony col, List<Unit> idle, LogBuilder lb) {
        if (colony.getSonsOfLiberty() < 100 || col.getUnitCount() == 0) return;
        final GoodsType food = spec().getPrimaryFoodType();
        final List<Unit> hands = getHands(idle);
        for (GoodsType type : libertyGoodsTypes) {
            for (WorkLocation wl : col.getAvailableWorkLocationsList()) {
                while (wl instanceof Building && wl.canBeWorked() && !wl.isFull()
                    && (wl.isEmpty() || wl.produces(type))) {
                    final Unit best = getBestWorker(wl, type, hands);
                    if (best == null) break;
                    final Location old = best.getLocation();
                    final GoodsType work = best.getWorkType();
                    best.setLocation(wl);
                    best.changeWorkType(type);
                    if (col.getAdjustedNetProductionOf(food) < 0) {
                        best.setLocation(old);
                        best.changeWorkType(work);
                        return;
                    }
                    hands.remove(best);
                    idle.remove(best);
                    lb.add("    ", best.getId(), "(", best.getType().getSuffix(),
                           ") -> ", type.getSuffix(), ", nothing else to do\n");
                }
            }
        }
    }

    /**
     * Who can take any work?  Pioneers, scouts and missionaries have
     * work elsewhere.
     *
     * @param idle The {@code Unit}s without work.
     * @return A new list with those that can.
     */
    private List<Unit> getHands(List<Unit> idle) {
        return transform(idle, u ->
            u.hasDefaultRole() && none(spec().getRoles(),
                r -> r.getExpertUnit() == u.getType()));
    }

    /**
     * Let those who are left without work make tools and dig the ore for
     * them, until the warehouse is full.  Our other towns want them too.
     * If all land is in use, farmers that grow more than is needed dig
     * instead.
     *
     * @param col The scratch {@code Colony}, with the workers in place.
     * @param idle The {@code Unit}s without work, updated with those
     *     that find it here.
     * @param lb A {@code LogBuilder} to log to.
     */
    private void employSmiths(Colony col, List<Unit> idle, LogBuilder lb) {
        // In a small town that still grows, those left over go and settle.
        if (col.getUnitCount() == 0 || (colony.getSonsOfLiberty() < 100
                && col.getUnitCount() < TEACHING_SIZE)) return;
        final GoodsType food = spec().getPrimaryFoodType();
        // One step less is accepted, but no bad government.
        final int bonus = Math.min(1, colony.getProductionBonus());
        final List<Unit> hands = getHands(idle);
        for (GoodsType make : transform(spec().getStorableGoodsTypeList(),
                g -> g.isBuildingMaterial() && g.getInputType() != null
                    && g.getInputType().isRawBuildingMaterial()
                    && colony.getGoodsCount(g) < colony.getWarehouseCapacity())) {
            final GoodsType raw = make.getInputType();
            while (!hands.isEmpty()) {
                final WorkLocation smithy = find(col.getAvailableWorkLocationsList(),
                    w -> w instanceof Building && w.canBeWorked() && !w.isFull()
                        && w.getGenericPotential(make) > 0
                        && (w.isEmpty() || w.produces(make)));
                if (smithy == null) break;
                WorkLocation wl = smithy;
                GoodsType work = make;
                if (col.getAdjustedNetProductionOf(raw) <= 0
                    && col.getGoodsCount(raw) < GoodsContainer.CARGO_SIZE/2) {
                    work = raw;
                    wl = maximize(col.getAvailableWorkLocationsList(),
                        w -> w instanceof ColonyTile && w.canBeWorked()
                            && w.isEmpty() && w.getGenericPotential(raw) > 0,
                        Comparator.comparingInt((WorkLocation w) ->
                            w.getGenericPotential(raw)));
                    if (wl == null) {
                        if (!switchFarmer(col, raw, lb)) break;
                        continue;
                    }
                }
                final Unit best = getBestWorker(wl, work, hands);
                if (best == null) break;
                final Location old = best.getLocation();
                final GoodsType oldWork = best.getWorkType();
                best.setLocation(wl);
                best.changeWorkType(work);
                if (col.getAdjustedNetProductionOf(food) < 0
                    || col.getProductionBonus() < bonus) {
                    best.setLocation(old);
                    best.changeWorkType(oldWork);
                    return;
                }
                hands.remove(best);
                idle.remove(best);
                lb.add("    ", best.getId(), "(", best.getType().getSuffix(),
                       ") -> ", work.getSuffix(), ", nothing else to do\n");
            }
        }
    }

    /**
     * Let a farmer dig, if there is food enough without his.
     *
     * @param col The scratch {@code Colony}, with the workers in place.
     * @param raw The {@code GoodsType} to dig for.
     * @param lb A {@code LogBuilder} to log to.
     * @return True if one of them does.
     */
    private boolean switchFarmer(Colony col, GoodsType raw, LogBuilder lb) {
        final GoodsType food = spec().getPrimaryFoodType();
        // Leave enough for those who come to work, and to grow.
        final int need = getFoodGoal()
            + 2 * colony.getOwner().getMaximumFoodConsumption();
        for (Unit u : col.getUnitList()) {
            final GoodsType work = u.getWorkType();
            if (!(u.getLocation() instanceof ColonyTile)
                || work == null || !work.isFoodType()
                || ((ColonyTile)u.getLocation()).getGenericPotential(raw) <= 0)
                continue;
            u.changeWorkType(raw);
            if (col.getAdjustedNetProductionOf(food) >= need) {
                lb.add("    ", u.getId(), " digs, food enough\n");
                return true;
            }
            u.changeWorkType(work);
        }
        return false;
    }

    /**
     * Tries to apply a colony plan given a list of workers.
     *
     * @param workers A list of {@code Unit}s to assign.
     * @param preferScout Prefer to make scouts rather than soldiers.
     * @param lb A {@code LogBuilder} to log to.
     * @return A scratch colony with the workers in place.
     */
    public Colony assignWorkers(List<Unit> workers, boolean preferScout,
                                LogBuilder lb) {
        final GoodsType foodType = spec().getPrimaryFoodType();

        // Collect the work location plans.  Note that the plans are
        // pre-sorted in order of desirability.
        final List<GoodsType> produce = getPreferredProduction();
        List<WorkLocationPlan> foodPlans = getFoodPlans();
        List<WorkLocationPlan> workPlans = getWorkPlans();
        // Plans that wait for something to be made first.
        final List<WorkLocationPlan> waiting = new ArrayList<>();

        // Make a scratch colony to work on.
        Colony col = colony.copyColony();
        Tile tile = col.getTile();

        // Lessons that have started go on.
        final List<Unit> teachers = new ArrayList<>();
        for (Unit u : workers) {
            if (u.getStudent() != null) teachers.add(col.getCorresponding(u));
        }

        // Replace the given workers with those in the scratch colony.
        List<Unit> otherWorkers = new ArrayList<>(workers);
        workers.clear();
        for (Unit u : otherWorkers) workers.add(col.getCorresponding(u));

        // Move all workers to the tile.
        // Also remove equipment, which is safe because no missionaries
        // or active pioneers should be on the worker list.
        for (Unit u : workers) {
            u.setLocation(tile);
            col.equipForRole(u, spec().getDefaultRole(), 0);
        }

        for (Unit u : teachers) {
            if (u != null && workers.size() > 1 && startSchool(col, u)) {
                workers.remove(u);
                lb.add("    ", u.getId(), " teaches on\n");
            }
        }

        // Move outdoor experts outside if possible.
        // Prefer scouts in early game if there are very few.
        Role[] outdoorRoles = {
            spec().getRoleWithAbility(Ability.IMPROVE_TERRAIN, null),
            null,
            spec().getRoleWithAbility(Ability.SPEAK_WITH_CHIEF, null)
        };
        if (preferScout) {
            Role tmp = outdoorRoles[1];
            outdoorRoles[1] = outdoorRoles[2];
            outdoorRoles[2] = tmp;
        }
        for (Role outdoorRole : outdoorRoles) {
            for (Unit u : new ArrayList<>(workers)) {
                if (workers.size() <= 1) break;
                Role role = outdoorRole;
                if (role == null) {
                    for (Role r : u.getSortedMilitaryRoles()) {
                        if (u.getType() == r.getExpertUnit() && fullEquipUnit(spec(), u, r, col)) {
                            workers.remove(u);
                            lb.add(u.getId(), "(", u.getType().getSuffix(),
                                ") -> ", r.getSuffix(), "\n");
                            break;
                        }
                    }
                } else if (u.getType() == role.getExpertUnit() && fullEquipUnit(spec(), u, role, col)) {
                    workers.remove(u);
                    lb.add(u.getId(), "(", u.getType().getSuffix(),
                        ") -> ", role.getSuffix(), "\n");
                }
            }
        }

        // Consider the defence situation.
        // FIXME: scan for neighbouring hostiles
        // Favour low-skill units for defenders, then order experts
        // in reverse order of their production on the produce-list,
        // and finally by least experience.
        final Comparator<Unit> soldierComparator
            = Comparator.<Unit>comparingInt(Unit::getSkillLevel)
                .thenComparingInt(u ->
                    (u.getType().getExpertProduction() == null) ? 1 : 0)
                .thenComparingInt(u ->
                    produce.indexOf(u.getType().getExpertProduction()))
                .reversed()
                .thenComparingInt(Unit::getExperience);
        // Some nations always keep a guard, if there are arms.
        final AIPlayer aiPlayer = getAIMain().getAIPlayer(colony.getOwner());
        int guards = (aiPlayer instanceof EuropeanAIPlayer)
            ? ((EuropeanAIPlayer)aiPlayer).getGarrison()
                - count(tile.getUnits(), u -> u.isOffensiveUnit() && !u.isNaval())
            : 0;
        for (Unit u : sort(workers, Comparator.comparingInt(Unit::getSkillLevel))) {
            if (guards <= 0 || workers.size() < 3) break;
            if (u.getSkillLevel() > 0) continue;
            for (Role role : u.getSortedMilitaryRoles()) {
                if (role != null && fullEquipUnit(spec(), u, role, col)) {
                    workers.remove(u);
                    guards--;
                    lb.add(u.getId(), "(", u.getType().getSuffix(), ") -> ",
                            u.getRoleSuffix(), " on guard\n");
                    break;
                }
            }
        }

        /* 
         * Defence is now handled by the military coordinator.
         * 
        for (Unit u : sort(workers, soldierComparator)) {
            if (workers.size() <= 1) break;
            if (!col.isBadlyDefended()) break;
            if (u.getSkillLevel() > 0) {
                // Stops experts from being used as soldiers
                continue;
            }
            for (Role role : u.getSortedMilitaryRoles()) {
                if (role != null && fullEquipUnit(spec(), u, role, col)) { 
                    workers.remove(u);
                    lb.add(u.getId(), "(", u.getType().getSuffix(), ") -> ",
                            u.getRoleSuffix(), "\n");
                    break;
                }
            }
        }
        */

        // Greedy assignment of other workers to plans.
        List<AbstractGoods> buildGoods = new ArrayList<>();
        BuildableType build = col.getCurrentlyBuilding();
        if (build != null) buildGoods.addAll(build.getRequiredGoodsList());
        List<WorkLocationPlan> wlps;
        WorkLocationPlan wlp;
        boolean done = false;
        final int foodGoal = getFoodGoal();
        final int eaten = colony.getOwner().getMaximumFoodConsumption();
        int builders = (foodGoal > 0 && build != null)
            ? Math.min(BUILDERS, colony.getUnitCount() / 2) : 0;
        while (!done && !workers.isEmpty()) {
            // Decide what to produce: set the work location plan to
            // try (wlp), and the list the plan came from so it can
            // be recycled if successful (wlps).
            wlps = null;
            wlp = null;
            final int food = col.getAdjustedNetProductionOf(foodType);
            final WorkLocationPlan foodPlan = first(foodPlans);
            // First the builders, then growth, and then the market.
            // Only grow with workers that make more than they eat.
            if (food > 0 && (food >= foodGoal || builders > 0
                    || foodPlan == null
                    || foodPlan.getWorkLocation().getGenericPotential(
                        foodPlan.getGoodsType()) <= eaten)) {
                // Try to produce something.
                wlps = workPlans;
                while (!produce.isEmpty()) {
                    if ((wlp = findPlan(produce.get(0), workPlans)) != null) {
                        break; // Found a plan to try.
                    }
                    produce.remove(0); // Can not produce this goods type
                }
            }

            // See if a plan can be satisfied.
            Unit best;
            WorkLocation wl;
            GoodsType goodsType, supply;
            for (;;) {
                if (wlp == null) { // Time to use a food plan.
                    if (foodPlans.isEmpty()) {
                        lb.add("    Food plans exhausted\n");
                        done = true;
                        break;
                    }
                    wlps = foodPlans;
                    wlp = wlps.get(0);
                }

                String err = null;
                goodsType = wlp.getGoodsType();
                wl = col.getCorresponding(wlp.getWorkLocation());
                best = null;
                supply = (wl instanceof Building)
                    ? getSupply(((Building)wl).getType(), goodsType) : null;
                lb.add("    ", LogBuilder.wide(2, col.getUnitCount()),
                       ": ", LogBuilder.wide(-15, goodsType.getSuffix()),
                       "@", LogBuilder.wide(25, locationDescription(wl)),
                       " => ");

                if (!wl.canBeWorked()) {
                    err = "can not be worked";
                } else if (wl.isFull()) {
                    err = "full";
                } else if (wl instanceof Building && !wl.isEmpty()
                    && !wl.produces(goodsType)) {
                    err = "used for other work";
                } else if ((best = ColonyPlan.getBestWorker(wl, goodsType,
                                                            workers)) == null) {
                    err = "no worker found";
                }
                if (err != null) {
                    wlps.remove(wlp); // The plan can not be worked, dump it.
                    if (supply != null && !wl.isFull()) waiting.add(wlp);
                    lb.add(err, "\n");
                    break;
                }

                // Found a suitable worker, place it.
                best.setLocation(wl);

                // Did the placement break the production bonus?
                if (col.getProductionBonus() < 0) {
                    best.setLocation(tile);
                    done = true;
                    lb.add("    broke production bonus\n");
                    break;
                }

                // Is the colony going to starve because of this placement?
                if (col.getAdjustedNetProductionOf(foodType) < 0) {
                    int net = col.getAdjustedNetProductionOf(foodType);
                    int count = col.getGoodsCount(foodType);
                    if (count / -net < PRODUCTION_TURNOVER_TURNS) {
                        // Too close for comfort.  Back out the
                        // placement and try a food plan, unless this
                        // was already a food plan.
                        best.setLocation(tile);
                        wlp = null;
                        if (goodsType.isFoodType()) {
                            lb.add("    starvation (", count, "/", net, ")\n");
                            done = true;
                            break;
                        }
                        lb.add("    would starve (", count, "/", net, ")\n");
                        continue;
                    }
                    // Otherwise tolerate the food stock running down.
                    // Rely on the warehouse-exhaustion code to fire
                    // another rearrangement before units starve.
                }

                // Check if placing the worker will soon exhaust the
                // raw material.  Do not reduce raw materials below
                // what is needed for a building--- e.g. prevent
                // musket production from hogging the tools.
                final GoodsType raw = (supply != null) ? supply
                    : goodsType.getInputType();
                // What is made of food may not hold back growth.
                if (raw != null && raw.isFoodType() && !goodsType.isFoodType()
                    && col.getAdjustedNetProductionOf(foodType) < foodGoal) {
                    best.setLocation(tile);
                    wlps.remove(wlp);
                    lb.add("    food is for growth\n");
                    break;
                }
                int rawNeeded = sum(buildGoods, ag -> ag.getType() == raw,
                                    AbstractGoods::getAmount);
                if (raw == null
                    || col.getAdjustedNetProductionOf(raw) >= 0
                    || (((col.getGoodsCount(raw) - rawNeeded)
                            / -col.getAdjustedNetProductionOf(raw))
                        >= PRODUCTION_TURNOVER_TURNS)) {
                    // No raw material problems, the placement
                    // succeeded.  Set the work type, move the
                    // successful goods type to the end of the produce
                    // list for later reuse, remove the worker from
                    // the workers pool, but leave the successful plan
                    // on its list.
                    best.changeWorkType(goodsType);
                    workers.remove(best);
                    lb.add("    ", best.getId(), "(",
                           best.getType().getSuffix(),")\n");
                    if (!goodsType.isFoodType()) builders--;
                    // Liberty stays first in a colony that can not grow
                    // without a worse government.
                    if (!goodsType.isFoodType()
                        && !(goodsType.isLibertyType() && !canGrow())
                        && produce.remove(goodsType)) {
                        produce.add(goodsType);
                    }
                    // Is somebody waiting for this?
                    final GoodsType made = goodsType.getStoredAs();
                    for (WorkLocationPlan w : new ArrayList<>(waiting)) {
                        final GoodsType g = w.getGoodsType();
                        if (getSupply(((Building)w.getWorkLocation()).getType(),
                                      g) != made) continue;
                        waiting.remove(w);
                        workPlans.add(0, w);
                        if (!produce.contains(g)) produce.add(g);
                    }
                    break;
                }

                // Yes, we need more of the raw material.  Pull the
                // unit out again and see if we can make more.
                best.setLocation(tile);

                if (supply != null) { // Other places may do without
                    wlps.remove(wlp);
                    waiting.add(wlp);
                    lb.add("    waits for ", raw.getSuffix(), "\n");
                    break;
                }

                WorkLocationPlan rawWlp = findPlan(raw, workPlans);
                if (rawWlp != null) {
                    // OK, we have an alternate plan.  Put the raw
                    // material at the start of the produce list and
                    // loop trying to satisfy the alternate plan.
                    if (produce.remove(raw)) produce.add(0, raw);
                    wlp = rawWlp;
                    lb.add("    retry with ", raw.getSuffix(), "\n");
                    continue;
                }

                // No raw material available, so we have to give up on
                // both the plan and the type of production.
                // Hopefully the raw production is positive again and
                // we will succeed next time.
                wlps.remove(wlp);
                produce.remove(goodsType);
                lb.add("    needs more ", raw.getSuffix(), "\n");
                break;
            }
        }

        // Put the rest of the workers on the tile.
        for (Unit u : workers) {
            if (u.getLocation() != tile) u.setLocation(tile);
        }

        // Check for failure to assign any workers.  This happens when:
        // - there are no useful food plans
        //   - in which case look for a `harmless' place and add one worker
        // - food is low, and perhaps partly eaten by horses, and no
        //   unit can *improve* production by being added.
        //   - find a place to produce food that at least avoids
        //     starvation and add one worker.
        if (col.getUnitCount() == 0) {
            if (getFoodPlans().isEmpty()) {
locations:      for (WorkLocation wl : col.getAvailableWorkLocationsList()) {
                    for (Unit u : new ArrayList<>(workers)) {
                        for (GoodsType type : libertyGoodsTypes) {
                            if (wl.canAdd(u)
                                && wl.getPotentialProduction(type,
                                    u.getType()) > 0) {
                                u.setLocation(wl);
                                u.changeWorkType(type);
                                workers.remove(u);
                                break locations;
                            }
                        }
                    }
                }
            } else {
plans:          for (WorkLocationPlan w : getFoodPlans()) {
                    GoodsType goodsType = w.getGoodsType();
                    WorkLocation wl = col.getCorresponding(w.getWorkLocation());
                    for (Unit u : new ArrayList<>(workers)) {
                        GoodsType oldWork = u.getWorkType();
                        u.setLocation(wl);
                        u.changeWorkType(goodsType);
                        if (col.getAdjustedNetProductionOf(foodType) >= 0) {
                            lb.add("    Subsist with ", u, "\n");
                            workers.remove(u);
                            break plans;
                        }
                        u.setLocation(tile);
                        u.changeWorkType(oldWork);
                    }
                }
            }
        }

        // The greedy algorithm works reasonably well, but will
        // misplace experts when they are more productive at the
        // immediately required task than a lesser unit, not knowing
        // that a requirement for their speciality will subsequently
        // follow.  Do a cleanup pass to sort these out.
        List<Unit> experts = new ArrayList<>();
        List<Unit> nonExperts = new ArrayList<>();
        for (Unit u : col.getUnitList()) {
            if (isTeaching(u)) {
                ; // Stays in school
            } else if (u.getType().getExpertProduction() != null) {
                if (!u.isExpertAtWork()) {
                    experts.add(u);
                }
            } else {
                nonExperts.add(u);
            }
        }
        int expert = 0;
        Iterator<Unit> expertIterator = experts.iterator();
        while (expertIterator.hasNext()) {
            Unit u1 = expertIterator.next();
            Unit other = u1.trySwapExpert(experts);
            if (other != null) {
                lb.add("    Swapped ", u1.getId(), "(",
                    u1.getType().getSuffix(), ") for ", other, "\n");
                expertIterator.remove();
            } else if ((other = u1.trySwapExpert(nonExperts)) != null) {
                lb.add("    Swapped ", u1.getId(), "(",
                    u1.getType().getSuffix(), ") for ", other, "\n");
                expertIterator.remove();
            }
        }
        for (Unit u : new ArrayList<>(workers)) {
            GoodsType work = u.getType().getExpertProduction();
            if (work != null) {
                Unit other = u.trySwapExpert(col.getUnitList());
                if (other != null) {
                    lb.add("    Swapped ", u.getId(), "(",
                        u.getType().getSuffix(), ") for ", other, "\n");
                    workers.remove(u);
                    workers.add(other);
                }
            }
        }

        appointTeacher(col, workers, lb);

        // Rearm what remains as far as possible.
        for (Unit u : sort(workers, soldierComparator)) {
            if (u.getSkillLevel() > 0) continue;
            for (Role role : u.getSortedMilitaryRoles()) {
                if (fullEquipUnit(spec(), u, role, col)) {
                    lb.add("    ", u.getId(), "(", u.getType().getSuffix(),
                           ") -> ", u.getRoleSuffix(), "\n");
                    workers.remove(u);
                    break;
                }
            }
        }

        employIdle(col, workers, lb);
        employSmiths(col, workers, lb);

        for (Unit u : transform(col.getUnits(), u -> !u.hasDefaultRole())) {
            logger.warning("assignWorkers bogus role for " + u);
            u.changeRole(spec().getDefaultRole(), 0);
        }

        // Log and return the scratch colony on success.
        // Otherwise abandon this rearrangement, disposing of the
        // scratch colony and returning null.
        for (Unit u : workers) {
            lb.add("    ", u.getId(), "(", u.getType().getSuffix(),
                   ") -> UNUSED\n");
        }
        if (col.getUnitCount() <= 0) col = null;
        return col;
    }

    /**
     * Gets a concise textual description of a location associated with
     * the colony.  No i18n here, this is for debugging purposes.
     *
     * @param loc The {@code Location} to describe.
     * @return The text description.
     */
    private String locationDescription(Location loc) {
        String name = colony.getName() + "-";
        String desc = loc.toShortString();
        if (desc.startsWith(name)) {
            desc = desc.substring(name.length(), desc.length());
        }
        return desc;
    }


    // Override Object

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        LogBuilder lb = new LogBuilder(256);
        lb.add("ColonyPlan: ", colony,
            " ", colony.getTile(),
            "\nProfile: ", profileType, "\nPreferred production:");
        FreeColObject.logFreeColObjects(getPreferredProduction(), lb);
        lb.add("\n");
        lb.add(getBuildableReport(), "Food Plans:\n");
        for (WorkLocationPlan wlp : getFoodPlans()) {
            WorkLocation wl = wlp.getWorkLocation();
            lb.add(locationDescription(wl),
                ": ", wl.getGenericPotential(wlp.getGoodsType()), 
                " ", wlp.getGoodsType().getSuffix(), "\n");
        }
        lb.add("Work Plans:\n");
        for (WorkLocationPlan wlp : getWorkPlans()) {
            WorkLocation wl = wlp.getWorkLocation();
            lb.add(locationDescription(wl),
                ": ", wl.getGenericPotential(wlp.getGoodsType()),
                " ", wlp.getGoodsType().getSuffix(), "\n");
        }
        return lb.toString();
    }
}
