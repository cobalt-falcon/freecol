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
import java.util.Comparator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import net.sf.freecol.common.i18n.NameCache;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianNationType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.PathNode;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.model.Unit.MoveType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import net.sf.freecol.common.model.pathfinding.CostDeciders;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.util.RandomChoice;
import net.sf.freecol.server.generator.NativeSettlementSizes;
import static net.sf.freecol.common.util.CollectionUtils.max;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.count;
import static net.sf.freecol.common.util.RandomUtils.*;


/**
 * Natives as living neighbours (2026-12-13).
 *
 * Each native turn, for every settlement:
 * <ul>
 * <li>The size of a settlement (camp, village, city) follows from the
 *     number of its people, see {@link IndianSettlement#getSizeFor}.
 *     With food to spare people are born.  They stay to work, so that
 *     the settlement grows, or a group leaves to found a new camp
 *     further away.  The more people live together the sooner that
 *     happens, and it depends on the {@link NativeCharacter} of the
 *     nation; also when there is not enough land to work for all.
 *     Without a good place to go to they stay.  A settlement only
 *     disappears by force.</li>
 * <li>A settlement of nomads packs up when the game around it is hunted
 *     out, which goes faster with more people: they become braves on the
 *     move to a new place a few tiles away, with what they can carry,
 *     and settle there again under the same name.</li>
 * </ul>
 * People on the move ("migrants") carry the name of the settlement they
 * will found and have it as destination; the native AI leaves them
 * alone, and they are moved here.  The first to arrive founds the
 * settlement, the others join it.
 *
 * When a settlement falls (2026-12-29, see .codex/NATIVE_CHIEFS.md) the
 * survivors are migrants too: they go to the nearest settlement of
 * their nation with room for them, else to a befriended nation and
 * become people of it (alpha 10), or found a new one.
 */
public final class NativeLife {

    private static final Logger logger = Logger.getLogger(NativeLife.class.getName());

    /** The chance in a turn that a group leaves for want of land, in %. */
    public static final int CROWDED_LEAVE_PERCENT = 20;

    /** How many people found a new camp, at least. */
    private static final int SETTLERS = 2;

    /** One in how many people goes, when a group leaves. */
    private static final int LEAVE_SHARE = 6;

    /** How much people hunt before the game around a camp is gone. */
    public static final int HUNTED_OUT = 150;

    /** From then on they move one time in this many turns. */
    public static final int NOMAD_MOVE_CHANCE = 10;

    /** How far a nomadic settlement moves. */
    public static final int NOMAD_MIN = 3, NOMAD_MAX = 6;

    /** How far a new camp is founded from a city. */
    public static final int CAMP_MIN = 4, CAMP_MAX = 8;

    /** One in how many turns people without a way stop waiting. */
    public static final int GIVE_UP = 8;

    /** The chance that survivors take revenge before they follow, in %. */
    public static final int REVENGE_PERCENT = 20;

    /** The most that go, and how far. */
    private static final int REVENGE_MOST = 3, REVENGE_DISTANCE = 12;

    /** How far survivors spread around a settlement that falls. */
    private static final int REFUGE_DISTANCE = 4;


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
        return unit.isMigrant();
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
            csPeople(owner, is, random, cs);
            if (is.isDisposed() || !owner.getNation().isNomadic()
                || NativePlay.isPlayed(owner)) continue;
            is.setHunted(is.getHunted() + is.getOwnedUnitList().size());
            if (is.getHunted() >= HUNTED_OUT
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
     * The size of a settlement follows from its people, and those it has
     * no room for leave.
     */
    private static void csPeople(ServerPlayer owner, IndianSettlement is,
                                 Random random, ChangeSet cs) {
        final int people = is.getOwnedUnitList().size();
        final String old = is.getSettlementSize(),
            size = is.getSizeFor(people);
        if (!size.equals(old)) csResize(owner, is, size, cs);
        // Somebody who plays them sends people away himself
        if (NativePlay.isPlayed(owner)) return;
        final int percent = Math.max((isCrowded(is)) ? CROWDED_LEAVE_PERCENT : 0,
            NativeCharacter.of(owner).getLeavePercent(people)
                * NativeStrategy.getLeavePercent(owner) / 100);
        if (percent > 0
            && randomInt(logger, "People leave", random, 100) < percent) {
            csSplit(owner, is, random, cs);
        }
    }

    /** Are there more people at home than there are tiles to work? */
    private static boolean isCrowded(IndianSettlement is) {
        return count(is.getTile().getSurroundingTiles(1, is.getRadius()),
                     t -> NativeWork.canWork(is, t)) < is.getUnitCount();
    }

    /**
     * A few people leave to found a new camp.
     *
     * @return True if they went: there are enough, and there is a place.
     */
    private static boolean csSplit(ServerPlayer owner, IndianSettlement is,
                                   Random random, ChangeSet cs) {
        final int group = Math.max(SETTLERS,
            is.getOwnedUnitList().size() / LEAVE_SHARE);
        if (is.getUnitCount() <= group + 2) return false;
        final Tile site = findSite(owner, is.getTile(), CAMP_MIN,
            NativeStrategy.getCampDistance(owner), null, random);
        if (site == null) return false;
        csSendSettlers(owner, is, site,
            NameCache.getSettlementName(owner, random), group, cs);
        return true;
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
    static void claimFree(ServerPlayer owner, IndianSettlement is) {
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
     * They only go to land they know, and there may be more than they
     * know.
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
        final UnitType worker = owner.getSpecification()
            .getDefaultUnitType(owner);
        Tile best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Tile t : from.getSurroundingTiles(min, max)) {
            if (!from.isConnectedTo(t) || !isSite(owner, t, leaving)
                || (t.getFirstUnit() != null && owner.canSee(t))) continue;
            int score = foodAt(t, null) * 3;
            for (Tile n : t.getSurroundingTiles(1, 1)) {
                score += foodAt(n, worker);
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
     * Is this a place for a settlement, as far as they know?
     *
     * @param leaving A settlement that is leaving (ignored), or null.
     */
    private static boolean isSite(Player owner, Tile tile,
                                  IndianSettlement leaving) {
        return IndianSettlement.canFoundAt(owner, tile, leaving);
    }

    /** The most food of one kind, grain or fish, a tile gives. */
    private static int foodAt(Tile tile, UnitType worker) {
        return max(tile.getSpecification().getFoodGoodsTypeList(),
                   gt -> tile.getPotentialProduction(gt, worker));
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
     * Those at home take along what they can carry, one kind of goods
     * each: arms and horses first, then what there is most of.
     */
    private static void csPack(IndianSettlement is, Tile tile) {
        final List<GoodsType> types = new ArrayList<>();
        for (GoodsType gt : is.getSpecification().getStorableGoodsTypeList()) {
            if (is.getGoodsCount(gt) > 0) types.add(gt);
        }
        types.sort(Comparator.comparing((GoodsType gt) -> !gt.getMilitary())
            .thenComparing(gt -> -is.getGoodsCount(gt)));
        for (Unit u : is.getUnitList()) {
            if (types.isEmpty()) break;
            if (!u.canCarryGoods() || !u.hasSpaceLeft()) continue;
            final GoodsType gt = types.get(0);
            final int n = Math.min(is.getGoodsCount(gt), GoodsContainer.CARGO_SIZE);
            u.setLocation(tile);//-vis
            if (u.addGoods(gt, n)) is.removeGoods(gt, n);
            if (is.getGoodsCount(gt) <= 0 || n < GoodsContainer.CARGO_SIZE) {
                types.remove(0);
            }
        }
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
        final ServerPlayer watcher = (missionary == null) ? null
            : (ServerPlayer)missionary.getOwner();
        final Set<Tile> watched = (watcher == null) ? null
            : watcher.getVisibleTileSet();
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
        csPack(is, tile);
        for (Unit u : new ArrayList<>(is.getOwnedUnitList())) {
            setMigrant(u, (u.getLocation() == is) ? tile : u.getLocation().getTile(),
                       site, name);
        }
        for (Unit u : is.getUnitList()) setMigrant(u, tile, site, name);
        for (Unit u : tile.getUnitList()) {
            if (owner.owns(u) && u.getHomeIndianSettlement() == null
                && u.getName() == null) setMigrant(u, tile, site, name);
        }
        if (NativePlay.isPlayed(owner)) { // Those away go there too
            for (Unit u : owner.getUnitSet()) {
                if (isMigrant(u) && u.getDestination() == site) {
                    cs.add(See.only(owner), u.getTile());
                }
            }
        }
        // Who was on the way to this place goes to the new one
        retarget(owner, name, tile, site, cs);
        // A moving capital: the nation has none until it settles again,
        // and then the first settlement founded becomes it.
        for (Player p : owner.getGame().getLiveEuropeanPlayerList()) {
            if (p.canSee(tile)) {
                cs.addMessage(p,
                    new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                     "model.indianSettlement.moved", owner,
                                     owner.getNation())
                        .addName("%settlement%", name)
                        .addStringTemplate("%nation%", owner.getNationLabel()));
            }
        }
        owner.csDisposeSettlement(is, cs);//+vis
        cs.add(See.perhaps(), tile);
        if (watcher != null) { // Alone they see less than the village did
            watcher.invalidateCanSeeTiles();//+vis(watcher)
            watched.removeIf(t -> watcher.canSee(t));
            if (!watched.isEmpty()) cs.add(See.only(watcher), watched);
        }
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
            // There is a settlement for them, or another of the group has
            // founded it by now.
            final IndianSettlement goal = (site.getSettlement() != null
                && owner.owns(site.getSettlement())
                && site.getSettlement().getName().equals(u.getName()))
                ? (IndianSettlement)site.getSettlement() : null;
            if (goal != null && u.getTile().getDistanceTo(site) <= 1) {
                csJoin(u, goal, cs);
                continue;
            }
            if (goal == null && u.getTile() == site) {
                csArrive(owner, u, random, cs);
                continue;
            }
            // Is the site still good?  Else look for another near.
            if (goal == null && isSpoilt(owner, site)) {
                Tile other = findSite(owner, site, 0, 3, null, random);
                if (other == null) other = findSite(owner, u.getTile(), 1,
                                                    NOMAD_MAX, null, random);
                if (other == null) continue; // Wait and see
                retarget(owner, u.getName(), site, other, cs);
                site = other;
            }
            PathNode path = findWay(u, u.getTile(), site);
            if (path == null && goal != null) {
                // Somewhere else, or wait for a way
                final IndianSettlement near = findHome(owner, u, 1, null);
                if (near != null) {
                    u.setName(near.getName());
                    csSetGoal(owner, u, near.getTile(), cs);
                } else if (randomInt(logger, "Give up", random, GIVE_UP) == 0) {
                    csStayHere(owner, u, random, cs);
                }
                continue;
            }
            if (path == null) {
                Tile other = findSite(owner, u.getTile(), 1, NOMAD_MAX,
                                      null, random);
                if (other != null) retarget(owner, u.getName(), site, other, cs);
                continue;
            }
            for (PathNode n = path.next; n != null && u.getMovesLeft() > 0;
                 n = n.next) {
                Tile next = n.getTile();
                if (goal != null && next == site) {
                    csJoin(u, goal, cs);
                    break;
                }
                if (next == null || u.getMoveType(next) != MoveType.MOVE
                    || u.getMoveCost(next) > u.getMovesLeft()) break;
                ((ServerUnit)u).csMove(next, random, cs);
                if (u.isDisposed()) break;
            }
            if (goal == null && !u.isDisposed() && u.getTile() == site) {
                csArrive(owner, u, random, cs);
            }
        }
    }

    /** Do they know that somebody else took the place they go to? */
    private static boolean isSpoilt(Player owner, Tile site) {
        return site.getKnownSettlement(owner) != null
            || (site.getFirstUnit() != null && owner.canSee(site)
                && !owner.owns(site.getFirstUnit()));
    }

    /**
     * Those who go to found a settlement are there.  Now they see what
     * the place is like, and maybe there is a better one near.
     */
    private static void csArrive(ServerPlayer owner, Unit u, Random random,
                                 ChangeSet cs) {
        final Tile site = u.getTile();
        if (!isSite(owner, site, null)) {
            final Tile other = findSite(owner, site, 1, NOMAD_MIN, null, random);
            if (other != null && findWay(u, site, other) != null) {
                retarget(owner, u.getName(), site, other, cs);
                return;
            }
        }
        csSettle(owner, u, random, cs);
    }

    /** A way around the units and settlements of others. */
    private static PathNode findWay(Unit u, Tile from, Tile to) {
        return u.findPath(from, to, null,
            CostDeciders.avoidSettlementsAndBlockingUnits(), null);
    }

    /**
     * There is no way to any settlement of their nation: those who are
     * waiting here together look for a place of their own.
     */
    private static void csStayHere(ServerPlayer owner, Unit unit,
                                   Random random, ChangeSet cs) {
        final Tile here = unit.getTile(),
            site = findSite(owner, here, 0, NOMAD_MAX, null, random);
        if (site == null || (site != here
                && findWay(unit, here, site) == null)) return;
        final Tile old = (Tile)unit.getDestination();
        final String name = NameCache.getSettlementName(owner, random);
        for (Unit v : here.getUnitList()) {
            if (owner.owns(v) && isMigrant(v) && v.getDestination() == old) {
                v.setName(name);
                csSetGoal(owner, v, site, cs);
            }
        }
        logger.info("No way to " + old + ", " + name + " will be at " + site);
    }

    /** Is there land enough at a settlement for more people? */
    static boolean hasRoom(IndianSettlement is, int more) {
        return is.hasRoomFor(more + count(is.getOwner().getUnits(),
            u -> isMigrant(u) && u.getDestination() == is.getTile()));
    }

    /**
     * Find a settlement that takes people in: the nearest one with room
     * for them that they can reach.
     *
     * @param owner The native {@code Player}.
     * @param unit One of the people, where they leave from.
     * @param people How many there are.
     * @param leaving The settlement they lose, if any.
     * @return An {@code IndianSettlement}, or null if none.
     */
    private static IndianSettlement findHome(Player owner, Unit unit, int people,
                                             IndianSettlement leaving) {
        final Tile from = unit.getTile();
        final List<IndianSettlement> all = owner.getIndianSettlementList();
        all.removeIf(is -> is.isDisposed() || is == leaving || is.getTile() == from
            || !from.isConnectedTo(is.getTile()) || !hasRoom(is, people));
        all.sort(Comparator.comparingInt((IndianSettlement is) ->
                is.getTile().getDistanceTo(from)));
        for (IndianSettlement is : all) {
            if (canReach(unit, from, is)) return is;
        }
        return null;
    }

    /** Is there a way to a settlement, that of friends as well? */
    private static boolean canReach(Unit unit, Tile from, IndianSettlement is) {
        return (is.getOwner().owns(unit))
            ? findWay(unit, from, is.getTile()) != null
            // Not one of them yet, so just look how near he can come
            : any(is.getTile().getSurroundingTiles(1, 1), t -> t == from
                || (t.isLand() && !t.isOccupied()
                    && findWay(unit, from, t) != null));
    }

    /** The nearest place outside a settlement that falls, or null. */
    private static Tile findRefuge(Player owner, Tile from, Tile goal) {
        for (int r = 1; r <= REFUGE_DISTANCE; r++) {
            Tile best = null;
            for (Tile t : from.getSurroundingTiles(r, r)) {
                if (!t.isLand() || t.hasSettlement() || t.hasLostCityRumour()
                    || !from.isConnectedTo(t)
                    || (t.getFirstUnit() != null
                        && !owner.owns(t.getFirstUnit()))) continue;
                if (best == null
                    || t.getDistanceTo(goal) < best.getDistanceTo(goal)) best = t;
            }
            if (best != null) return best;
        }
        return null;
    }

    /**
     * Where would survivors take revenge on a player?
     *
     * @param natives The native {@code Player}.
     * @param tile The {@code Tile} they come from.
     * @param player The {@code Player}.
     * @return The nearest colony or village they know, or null if none is
     *     near.
     */
    public static Settlement findRevenge(Player natives, Tile tile, Player player) {
        Settlement best = null;
        for (Settlement c : NativeStrategy.getTowns(player)) {
            final int d = c.getTile().getDistanceTo(tile);
            if (d <= REVENGE_DISTANCE && tile.isConnectedTo(c.getTile())
                && NativeKnowledge.knows(natives, c)
                && (best == null || d < best.getTile().getDistanceTo(tile))) best = c;
        }
        return best;
    }

    /**
     * Is this one out for revenge, for the settlement of his name?  He
     * has a new home already, but goes there later.
     *
     * @param unit The {@code Unit} to check.
     * @return True if so.
     */
    public static boolean isAvenger(Unit unit) {
        return unit.getOwner().isIndian() && unit.getName() != null
            && unit.getHomeIndianSettlement() != null;
    }

    /**
     * A settlement falls: the survivors leave with what they can carry,
     * and who was on the way there goes with them.  To be called before
     * the settlement is disposed of.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param is The {@code IndianSettlement} that falls.
     * @param attacker The {@code Player} who takes it.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return How many leave the settlement itself.
     */
    public static int csFlee(ServerPlayer owner, IndianSettlement is,
                             Player attacker, Random random, ChangeSet cs) {
        final Tile tile = is.getTile();
        NativeStrategy.lostVillage(owner, attacker);
        final List<Unit> inside = new ArrayList<>(is.getUnitList());
        for (Unit u : tile.getUnitList()) {
            if (owner.owns(u) && !isMigrant(u)) inside.add(u);
        }
        final List<Unit> all = new ArrayList<>(inside);
        for (Unit u : is.getOwnedUnitList()) {
            if (u.hasTile() && !u.isOnCarrier() && !all.contains(u)) all.add(u);
        }
        for (Unit u : owner.getUnitSet()) {
            if (isMigrant(u) && u.getDestination() == tile && u.hasTile()
                && is.getName().equals(u.getName())) all.add(u);
        }
        if (all.isEmpty()) return 0;

        // Where to?
        IndianSettlement home = findHome(owner, all.get(0), all.size(), is);
        final ServerPlayer friend = (ServerPlayer)owner.getNativeFriend();
        final boolean taken = home == null && friend != null
            && (home = findHome(friend, all.get(0), all.size(), is)) != null;
        Tile site = (home != null) ? home.getTile()
            : findSite(owner, tile, CAMP_MIN, CAMP_MAX, is, random);
        if (site == null) site = findSite(owner, tile, NOMAD_MIN, NOMAD_MAX, is, random);
        if (site == null) site = tile; // Nowhere else: back to the ruins
        final String name = (home != null) ? home.getName() : is.getName();

        final List<Unit> avengers = (taken) ? new ArrayList<>()
            : findAvengers(is, home, attacker, all, random);
        final Tile refuge = findRefuge(owner, tile, site);
        if (refuge != null) csPack(is, refuge);
        int left = 0;
        for (Unit u : all) {
            final boolean flees = inside.contains(u);
            if (flees && refuge == null) { // Nowhere to go
                ((ServerUnit)u).csRemove(See.perhaps().always(owner),
                    u.getLocation(), cs);//-vis(owner)
                continue;
            }
            if (flees) left++;
            final Tile at = (flees) ? refuge : u.getTile();
            if (avengers.contains(u)) {
                final IndianSettlement next = (home != null) ? home
                    : nearest(owner, is);
                if (u.getLocation() != at) u.setLocation(at);//-vis
                u.changeHomeIndianSettlement(next);
                u.setName(is.getName());
                u.setDestination(null);
                u.setState(Unit.UnitState.ACTIVE);
            } else {
                if (taken) owner.csChangeOwner(u, friend, null, at, cs);//-vis
                setMigrant(u, at, site, name);
            }
            cs.add(See.perhaps(), at);
        }
        if (taken) {
            owner.invalidateCanSeeTiles();//+vis(owner)
            friend.invalidateCanSeeTiles();//+vis(friend)
        }
        if (!avengers.isEmpty()) {
            NativeRelations.getGrudge(owner, attacker).setRevenge(true);
        }
        logger.info(is.getName() + " fell, " + left + " of " + all.size()
            + " leave for " + ((home != null) ? name : "a new place at " + site)
            + ((taken) ? " of " + friend.getName() : "")
            + ", " + avengers.size() + " out for revenge");
        return left;
    }

    /** The settlement of a nation nearest to another one, or null. */
    private static IndianSettlement nearest(Player owner, IndianSettlement to) {
        IndianSettlement best = null;
        for (IndianSettlement is : owner.getIndianSettlementList()) {
            if (is != to && !is.isDisposed() && (best == null
                    || is.getTile().getDistanceTo(to.getTile())
                        < best.getTile().getDistanceTo(to.getTile()))) best = is;
        }
        return best;
    }

    /**
     * Now and then some do not just walk away.
     *
     * @return Who takes revenge first, with arms.
     */
    private static List<Unit> findAvengers(IndianSettlement is,
                                           IndianSettlement home, Player attacker,
                                           List<Unit> people, Random random) {
        final List<Unit> ret = new ArrayList<>();
        if (!is.getOwner().isAI()
            || (home == null && nearest(is.getOwner(), is) == null)
            || findRevenge(is.getOwner(), is.getTile(), attacker) == null
            || randomInt(logger, "Revenge", random, 100) >= REVENGE_PERCENT) return ret;
        final int most = Math.min(REVENGE_MOST, (people.size() + 1) / 2);
        for (Unit u : people) {
            if (ret.size() < most && !isMigrant(u)
                && u.isOffensiveUnit()) ret.add(u);
        }
        // Everybody has a bow at home
        for (Unit u : is.getUnitList()) {
            if (ret.size() >= most) break;
            if (u.isOffensiveUnit()) continue;
            final Role r = is.canImproveUnitMilitaryRole(u);
            if (r != null && is.equipForRole(u, r, 1)
                && u.isOffensiveUnit()) ret.add(u);
        }
        return ret;
    }

    /**
     * The capital is gone: the chief goes to live in the largest
     * settlement that is left.  Without one the first settlement his
     * people found will be the capital.
     *
     * @param owner The native {@code ServerPlayer}.
     * @param cs A {@code ChangeSet} to update.
     */
    public static void csNewCapital(ServerPlayer owner, ChangeSet cs) {
        if (capitalOf(owner) != null) return;
        IndianSettlement best = null;
        for (IndianSettlement is : owner.getIndianSettlementList()) {
            if (!is.isDisposed() && (best == null
                    || is.getPeople().size() > best.getPeople().size())) best = is;
        }
        if (best == null) return;
        best.getTile().cacheUnseen();//+til
        best.setCapital(true);//-til
        NativePlay.tell(best, "model.nativePlay.capital", cs);
        cs.add(See.perhaps(), best.getTile());
        logger.info(best.getName() + " is now the capital of " + owner.getName());
    }

    /** Send a migrant somewhere else.  Who plays the nation sees it. */
    private static void csSetGoal(ServerPlayer owner, Unit u, Tile goal,
                                  ChangeSet cs) {
        u.setDestination(goal);
        if (NativePlay.isPlayed(owner)) cs.add(See.only(owner), u.getTile());
    }

    /** Point a whole group to another site. */
    private static void retarget(ServerPlayer owner, String name, Tile from,
                                 Tile to, ChangeSet cs) {
        for (Unit v : new ArrayList<>(owner.getUnitSet())) {
            if (isMigrant(v) && name.equals(v.getName())
                && v.getDestination() == from) csSetGoal(owner, v, to, cs);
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
        NativePlay.tell(is, "model.nativePlay.founded", cs);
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
        NativeRelations.begin(is);//-til
        for (Player p : game.getLivePlayerList(owner)) {
            if (p.isEuropean() && owner.hasContacted(p)) is.setContacted(p);
        }
        cs.add(See.perhaps(), tile.getSurroundingTiles(0, 2));
        owner.invalidateCanSeeTiles();//+vis
        logger.info(owner.getName() + " founds " + name + " (" + size
            + ") at " + tile);
        return is;
    }

    /**
     * A migrant joins the settlement it was going to.  Whoever saw them
     * outside sees them leave the tile where they were.
     */
    private static void csJoin(Unit u, IndianSettlement is, ChangeSet cs) {
        u.setName(null);
        u.setDestination(null);
        u.changeHomeIndianSettlement(is);
        final Tile old = u.getTile();
        if (u.getLocation() != is) u.setLocation(is);//-vis
        is.getOwner().invalidateCanSeeTiles();//+vis
        if (old != null && old != is.getTile()) cs.add(See.perhaps(), old);
        for (Goods g : u.getCompactGoodsList()) { // What they took along
            u.removeGoods(g.getType(), g.getAmount());
            is.addGoods(g.getType(), g.getAmount());
        }
        u.setMovesLeft(0);
        cs.add(See.perhaps(), is.getTile());
    }

    /**
     * A settlement without people inside: call one of its own back, so
     * that only force (killing its people) makes it disappear.
     *
     * @param is The {@code IndianSettlement}.
     * @param cs A {@code ChangeSet} to update: whoever saw them outside
     *     sees them leave.
     * @return True if someone came back.
     */
    public static boolean callBack(IndianSettlement is, ChangeSet cs) {
        for (Unit u : is.getOwnedUnitList()) {
            if (u.isDisposed() || u.getLocation() == is) continue;
            final Tile old = u.getTile();
            u.setLocation(is);//-vis
            u.setMovesLeft(0);
            is.getOwner().invalidateCanSeeTiles();//+vis
            if (old != null) cs.add(See.perhaps(), old);
            return true;
        }
        return false;
    }
}
