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

package net.sf.freecol.server.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianNationType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.Unit.MoveType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.RandomChoice;
import net.sf.freecol.server.generator.NativeSettlementSizes;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Natives as living neighbours (2026-12-13).
 *
 * Each native turn, for every settlement:
 * <ul>
 * <li>Prosperity rises with plenty of people, food and tribal gold, and
 *     falls with long hunger without gold.  At the top a settlement grows
 *     a size (camp, village, city); a city sends a few braves out to
 *     found a new camp further away.  At the bottom it shrinks a size,
 *     but never below a camp: a settlement only disappears by force.</li>
 * <li>A settlement of a nomadic nation now and then packs up: its people
 *     become braves on the move to a new place a few tiles away, where
 *     they settle again under the same name.</li>
 * </ul>
 * People on the move ("migrants") carry the name of the settlement they
 * will found and have it as destination; the native AI leaves them
 * alone, and they are moved here.  The first to arrive founds the
 * settlement, the others join it.
 */
public final class NativeLife {

    private static final Logger logger = Logger.getLogger(NativeLife.class.getName());

    /** Prosperity at which a settlement grows, and shrinks. */
    public static final int PROSPERITY_TOP = 12, PROSPERITY_BOTTOM = -12;

    /** One move in this many turns per nomadic settlement, on average. */
    public static final int NOMAD_MOVE_CHANCE = 80;

    /** How far a nomadic settlement moves. */
    public static final int NOMAD_MIN = 3, NOMAD_MAX = 6;

    /** How far a new camp is founded from a city. */
    public static final int CAMP_MIN = 4, CAMP_MAX = 8;

    /** Braves sent out to found a new camp. */
    public static final int CAMP_BRAVES = 2;

    /** Tribal gold per size step that counts as wealthy. */
    public static final int WEALTH_PER_STEP = 150;


    private NativeLife() {}


    /** @return The capital of a native nation, or null. */
    private static IndianSettlement capitalOf(Player owner) {
        for (IndianSettlement is : owner.getIndianSettlementList()) {
            if (is.isCapital()) return is;
        }
        return null;
    }

    /**
     * Is this unit a native on the move to (found) a settlement?
     *
     * @param unit The {@code Unit} to check.
     * @return True for a migrant.
     */
    public static boolean isMigrant(Unit unit) {
        return unit.getOwner().isIndian() && unit.getName() != null
            && unit.getHomeIndianSettlement() == null
            && unit.getDestination() instanceof Tile;
    }

    /**
     * The native turn: settlements thrive or suffer, nomads move, and
     * migrants travel and settle.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csTurn(ServerPlayer owner, Random random, ChangeSet cs) {
        if (!owner.isIndian() || owner.isDead()) return;
        for (IndianSettlement is : owner.getIndianSettlementList()) {
            if (is.isDisposed()) continue;
            csProsper(owner, is, random, cs);
            if (!is.isDisposed() && owner.getNation().isNomadic()
                && randomInt(logger, "Nomads move", random,
                             NOMAD_MOVE_CHANCE) == 0) {
                Tile site = findSite(owner, is.getTile(), NOMAD_MIN,
                                     NOMAD_MAX, is, random);
                if (site != null) csMoveSettlement(owner, is, site, cs);
            }
        }
        csMoveMigrants(owner, random, cs);
    }

    /**
     * Prosperity of a settlement, and its consequences.
     */
    private static void csProsper(ServerPlayer owner, IndianSettlement is,
                                  Random random, ChangeSet cs) {
        final Specification spec = owner.getSpecification();
        final GoodsType food = spec.getPrimaryFoodType();
        final int people = is.getOwnedUnitList().size();
        final int stock = is.getGoodsCount(food);
        final int step = NativeSettlementSizes.sizeRank(is.getSettlementSize());
        final int gold = owner.getGold();
        int p = is.getProsperity();
        if (people >= is.getMaximumPopulation()
            && stock >= Settlement.FOOD_PER_COLONIST
            && gold >= WEALTH_PER_STEP * (step + 1)) {
            p++;
        } else if (stock <= 0 && gold < WEALTH_PER_STEP / 3) {
            p--;
        } else if (p != 0) {
            p += (p > 0) ? -1 : 1;
        }
        if (p >= PROSPERITY_TOP) {
            p = 0;
            if (!IndianSettlement.LARGE.equals(is.getSettlementSize())) {
                csResize(owner, is, (step == 0) ? IndianSettlement.MEDIUM
                    : IndianSettlement.LARGE, cs);
            } else if (is.getUnitCount() > CAMP_BRAVES + 2) {
                Tile site = findSite(owner, is.getTile(), CAMP_MIN, CAMP_MAX,
                                     null, random);
                if (site != null) {
                    String name = NameCache.getSettlementName(owner, random);
                    csSendSettlers(owner, is, site, name, CAMP_BRAVES, cs);
                }
            }
        } else if (p <= PROSPERITY_BOTTOM) {
            p = 0;
            if (step > 0) {
                csResize(owner, is, (step == 2) ? IndianSettlement.MEDIUM
                    : IndianSettlement.SMALL, cs);
            }
        }
        is.setProsperity(p);
    }

    /**
     * A settlement grows or shrinks a size, with its territory.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param is The {@code IndianSettlement}.
     * @param size The new size.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csResize(ServerPlayer owner, IndianSettlement is,
                                String size, ChangeSet cs) {
        final Tile centre = is.getTile();
        final int old = is.getRadius();
        for (Tile t : centre.getSurroundingTiles(0, Math.max(old, 2))) {
            t.cacheUnseen();//+til
        }
        is.setSettlementSize(size);
        if (is.getRadius() < old) {
            NativeSettlementSizes.releaseBeyondRadius(is);
        } else {
            claimFree(owner, is);
        }
        cs.add(See.perhaps(), centre.getSurroundingTiles(0, Math.max(old, 2)));
        logger.info(is.getName() + " is now " + size);
    }

    /**
     * Claim the land within a settlement's radius that is free or loose
     * land of its own nation; never land of others.
     */
    private static void claimFree(ServerPlayer owner, IndianSettlement is) {
        final Tile centre = is.getTile();
        if (centre.getOwningSettlement() != is) {
            centre.changeOwnership(owner, is);//-til
        }
        for (Tile t : centre.getSurroundingTiles(1, is.getRadius())) {
            if (!t.isLand() || t.hasSettlement()) continue;
            Settlement holder = t.getOwningSettlement();
            if (t.getOwner() == null
                || (t.getOwner() == owner
                    && (holder == null || holder.isDisposed()))) {
                t.changeOwnership(owner, is);//-til
            }
        }
    }

    /**
     * Find a place for a native settlement: settleable land a few tiles
     * away, on the same land, with no settlement near it, and not on or
     * next to land of others.  The best for food, with some chance.
     *
     * @param owner The native {@code Player}.
     * @param from The {@code Tile} to look around.
     * @param min The minimum distance.
     * @param max The maximum distance.
     * @param leaving A settlement that is leaving (ignored), or null.
     * @param random A pseudo-random number source.
     * @return A site, or null if none.
     */
    public static Tile findSite(Player owner, Tile from, int min, int max,
                                IndianSettlement leaving, Random random) {
        final GoodsType food = owner.getSpecification().getPrimaryFoodType();
        Tile best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Tile t : from.getSurroundingTiles(min, max)) {
            if (!t.isLand() || t.hasSettlement() || t.hasLostCityRumour()
                || !t.getType().canSettle() || !from.isConnectedTo(t)
                || t.getFirstUnit() != null) continue;
            boolean ok = true;
            for (Tile n : t.getSurroundingTiles(1, 3)) {
                if (n.hasSettlement() && n.getSettlement() != leaving) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            for (Tile n : t.getSurroundingTiles(0, 1)) {
                Player o = n.getOwner();
                if (o != null && o != owner) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            int score = t.getPotentialProduction(food, null) * 3;
            for (Tile n : t.getSurroundingTiles(1, 1)) {
                score += n.getPotentialProduction(food, null);
            }
            score += randomInt(logger, "Site", random, 4);
            if (score > bestScore) {
                bestScore = score;
                best = t;
            }
        }
        return best;
    }

    /**
     * Make a unit a migrant: off to found (or join) a settlement.
     */
    private static void setMigrant(Unit u, Tile at, Tile site, String name) {
        u.changeHomeIndianSettlement(null);
        if (u.getLocation() != at) u.setLocation(at);//-vis
        u.setName(name);
        u.setDestination(site);
        u.setState(Unit.UnitState.ACTIVE);
    }

    /**
     * A nomadic settlement packs up: all its people go to the new site,
     * where they settle again under the same name.  A missionary stays
     * behind on the old site.  The land is left.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param is The {@code IndianSettlement} that moves.
     * @param site The new site.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csMoveSettlement(ServerPlayer owner, IndianSettlement is,
                                        Tile site, ChangeSet cs) {
        final Tile tile = is.getTile();
        final String name = is.getName();
        // The missionary stays behind, free on the old site.
        Unit missionary = is.getMissionary();
        if (missionary != null) {
            final Player mOwner = missionary.getOwner();
            is.setMissionary(null);
            tile.updateIndianSettlement(mOwner);
            missionary.setLocationNoUpdate(null);
            missionary.setLocation(tile);//-vis
            missionary.setState(Unit.UnitState.ACTIVE);
            cs.add(See.only(mOwner), missionary);
            cs.addMessage(mOwner,
                new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                 "model.indianSettlement.moved.mission", missionary)
                    .addName("%settlement%", name));
        }
        for (Unit u : new ArrayList<>(is.getOwnedUnitList())) {
            setMigrant(u, (u.getLocation() == is) ? tile : u.getLocation().getTile(),
                       site, name);
        }
        for (Unit u : is.getUnitList()) setMigrant(u, tile, site, name);
        for (Unit u : tile.getUnitList()) {
            if (owner.owns(u) && u.getHomeIndianSettlement() == null
                && u.getName() == null) setMigrant(u, tile, site, name);
        }
        // A moving capital: the nation has none until it settles again,
        // and then the first settlement founded becomes it.
        for (Player p : owner.getGame().getLiveEuropeanPlayerList()) {
            if (p.canSee(tile)) {
                cs.addMessage(p,
                    new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                     "model.indianSettlement.moved", owner)
                        .addName("%settlement%", name)
                        .addStringTemplate("%nation%", owner.getNationLabel()));
            }
        }
        owner.csDisposeSettlement(is, cs);//+vis
        cs.add(See.perhaps(), tile);
        logger.info(name + " packs up for " + site);
    }

    /**
     * A thriving city sends a few braves out to found a new camp.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param is The sending {@code IndianSettlement}.
     * @param site The new site.
     * @param name The name of the new camp.
     * @param count How many braves go.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csSendSettlers(ServerPlayer owner, IndianSettlement is,
                                      Tile site, String name, int count,
                                      ChangeSet cs) {
        final Tile tile = is.getTile();
        int n = 0;
        for (Unit u : new ArrayList<>(is.getUnitList())) {
            if (n >= count) break;
            setMigrant(u, tile, site, name);
            n++;
        }
        cs.add(See.perhaps(), tile);
        logger.info(is.getName() + " sends " + n + " to found " + name
            + " at " + site);
    }

    /**
     * Move the migrants of a nation along their way, and settle the
     * ones that arrive.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csMoveMigrants(ServerPlayer owner, Random random,
                                      ChangeSet cs) {
        for (Unit u : new ArrayList<>(owner.getUnitSet())) {
            if (u.isDisposed() || !isMigrant(u) || !u.hasTile()) continue;
            Tile site = (Tile)u.getDestination();
            // Arrived, or already founded by another of the group.
            if (site.getSettlement() != null && owner.owns(site.getSettlement())
                && site.getSettlement().getName().equals(u.getName())) {
                csJoin(u, (IndianSettlement)site.getSettlement(), cs);
                continue;
            }
            if (u.getTile() == site) {
                csSettle(owner, u, random, cs);
                continue;
            }
            // Is the site still good?  Else look for another near.
            if (site.hasSettlement() || (site.getFirstUnit() != null
                    && !owner.owns(site.getFirstUnit()))) {
                Tile other = findSite(owner, site, 0, 3, null, random);
                if (other == null) other = findSite(owner, u.getTile(), 1,
                                                    NOMAD_MAX, null, random);
                if (other == null) continue; // Wait and see
                retarget(owner, u.getName(), site, other);
                site = other;
            }
            PathNode path = u.findPath(site);
            if (path == null) {
                Tile other = findSite(owner, u.getTile(), 1, NOMAD_MAX,
                                      null, random);
                if (other != null) retarget(owner, u.getName(), site, other);
                continue;
            }
            for (PathNode n = path.next; n != null && u.getMovesLeft() > 0;
                 n = n.next) {
                Tile next = n.getTile();
                if (next == null || u.getMoveType(next) != MoveType.MOVE
                    || u.getMoveCost(next) > u.getMovesLeft()) break;
                ((ServerUnit)u).csMove(next, random, cs);
                if (u.isDisposed()) break;
            }
            if (!u.isDisposed() && u.getTile() == site) {
                csSettle(owner, u, random, cs);
            }
        }
    }

    /** Point a whole group to another site. */
    private static void retarget(ServerPlayer owner, String name, Tile from,
                                 Tile to) {
        for (Unit v : new ArrayList<>(owner.getUnitSet())) {
            if (isMigrant(v) && name.equals(v.getName())
                && v.getDestination() == from) v.setDestination(to);
        }
    }

    /**
     * The first migrant of a group arrives: found the settlement, at the
     * size the whole group makes.
     */
    private static void csSettle(ServerPlayer owner, Unit u, Random random,
                                 ChangeSet cs) {
        final Tile site = u.getTile();
        final String name = u.getName();
        int group = 0;
        for (Unit v : new ArrayList<>(owner.getUnitSet())) {
            if (isMigrant(v) && name.equals(v.getName())) group++;
        }
        String size = (group >= IndianSettlement.minimumPopulationOf(IndianSettlement.LARGE))
            ? IndianSettlement.LARGE
            : (group >= IndianSettlement.minimumPopulationOf(IndianSettlement.MEDIUM))
            ? IndianSettlement.MEDIUM : IndianSettlement.SMALL;
        IndianSettlement is = csFound(owner, site, name, size,
                                      capitalOf(owner) == null, random, cs);
        csJoin(u, is, cs);
    }

    /**
     * Found a native settlement on a site (a new camp, or a moved one).
     *
     * @param owner The native {@code ServerPlayer}.
     * @param tile The site.
     * @param name The name.
     * @param size The size.
     * @param capital True for the capital.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return The new {@code IndianSettlement}.
     */
    public static IndianSettlement csFound(ServerPlayer owner, Tile tile,
                                           String name, String size,
                                           boolean capital, Random random,
                                           ChangeSet cs) {
        final Game game = owner.getGame();
        final Specification spec = game.getSpecification();
        IndianNationType nationType = (IndianNationType)owner.getNationType();
        UnitType skill = RandomChoice.getWeightedRandom(logger, "Skill",
            nationType.generateSkillsForTile(tile), random);
        if (skill == null) {
            List<UnitType> scouts = spec.getUnitTypesWithAbility(Ability.EXPERT_SCOUT);
            skill = getRandomMember(logger, "Scout skill", scouts, random);
        }
        // Only one capital.
        if (capital && capitalOf(owner) != null) capital = false;
        ServerIndianSettlement is = new ServerIndianSettlement(game, owner,
            name, tile, capital, skill, null);
        is.setSettlementSize(size);
        for (Tile t : tile.getSurroundingTiles(0, 2)) t.cacheUnseen();//+til
        owner.addSettlement(is);
        is.placeSettlement(false);//-vis,-til
        claimFree(owner, is);
        for (Player p : game.getLivePlayerList(owner)) {
            is.setAlarm(p, (p.isIndian())
                ? new Tension(Tension.Level.CONTENT.getLimit())
                : owner.getTension(p));
            if (p.isEuropean() && owner.hasContacted(p)) is.setContacted(p);
        }
        cs.add(See.perhaps(), tile.getSurroundingTiles(0, 2));
        owner.invalidateCanSeeTiles();//+vis
        logger.info(owner.getName() + " founds " + name + " (" + size
            + ") at " + tile);
        return is;
    }

    /**
     * A migrant joins the settlement it was going to.
     */
    private static void csJoin(Unit u, IndianSettlement is, ChangeSet cs) {
        u.setName(null);
        u.setDestination(null);
        u.changeHomeIndianSettlement(is);
        if (u.getLocation() != is) u.setLocation(is);//-vis
        u.setMovesLeft(0);
        cs.add(See.perhaps(), is.getTile());
    }

    /**
     * A settlement without people inside: call one of its own back, so
     * that only force (killing its people) makes it disappear.
     *
     * @param is The {@code IndianSettlement}.
     * @return True if someone came back.
     */
    public static boolean callBack(IndianSettlement is) {
        for (Unit u : is.getOwnedUnitList()) {
            if (u.isDisposed() || u.getLocation() == is) continue;
            u.setLocation(is);//-vis
            u.setMovesLeft(0);
            return true;
        }
        return false;
    }
}
