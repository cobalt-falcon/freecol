package net.sf.freecol.server.generator;

import static net.sf.freecol.common.model.Constants.INFINITY;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.minimize;
import static net.sf.freecol.common.util.CollectionUtils.transform;
import static net.sf.freecol.common.util.RandomUtils.getRandomMember;
import static net.sf.freecol.common.util.RandomUtils.randomShuffle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Area;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.EuropeanNationType;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TileImprovement;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.common.model.TileType;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.server.model.ServerBuilding;
import net.sf.freecol.server.model.ServerColony;
import net.sf.freecol.server.model.ServerPlayer;
import net.sf.freecol.server.model.ServerUnit;

/**
 * Handles the starting placement of European units. 
 */
class EuropeanStartingPositionsGenerator {
    
    private static final Logger logger = Logger.getLogger(EuropeanStartingPositionsGenerator.class.getName());
    private final Random random;
    
    
    EuropeanStartingPositionsGenerator(Random random) {
        this.random = random;
    }
    

    /**
     * Creates and places the European units as determined by the map settings.
     * 
     * The non-naval are placed on land if there are no starting naval unit able to
     * carry them, and in Europe if there's a starting naval unit but no more room.
     * 
     * Naval units are placed in Europe if non-naval units are placed on land.
     *
     * @param map The {@code Map} to place the european units on.
     * @param players The players in the game. Starting units are still only created
     *      for non-REF European players.
     */
    void createEuropeanUnits(Map map, List<Player> players) {
        final List<Player> europeanPlayers = players.stream()
                .filter(p -> p.isEuropean() && !p.isREF())
                .collect(Collectors.toList());
        if (europeanPlayers.isEmpty()) {
            throw new RuntimeException("No players to generate units for!");
        }
        
        Collections.shuffle(europeanPlayers, random);

        final java.util.Map<Player, StartingUnits> playerStartingUnits = determineStartingUnits(europeanPlayers);
        final java.util.Map<Player, Tile> playerStartingTiles = determineStartingTiles(map, europeanPlayers, playerStartingUnits);

        for (Player player : europeanPlayers) {
            final Tile start = playerStartingTiles.get(player);
            final StartingUnits startingUnits = playerStartingUnits.get(player);
            
            placeUnitsAtStartingLocation(player, start, startingUnits);
        }
    }


    private java.util.Map<Player, StartingUnits> determineStartingUnits(List<Player> europeanPlayers) {
        final java.util.Map<Player, StartingUnits> playerStartingUnits = new HashMap<>();
        for (Player player : europeanPlayers) {
            playerStartingUnits.put(player, new StartingUnits(player, random));
        }
        return playerStartingUnits;
    }

    private java.util.Map<Player, Tile> determineStartingTiles(Map map, List<Player> europeanPlayers, java.util.Map<Player, StartingUnits> playerStartingUnits) {
        java.util.Map<Player, Tile> starts = new HashMap<>();
        if (map.getSpecification().getBoolean(GameOptions.MAP_DEFINED_STARTING_POSITIONS)) {
            boolean spread = map.getSpecification().getInteger(GameOptions.STARTING_POSITIONS)
                == GameOptions.STARTING_POSITIONS_CLASSIC;
            for (int attempt = 0; attempt < (spread ? 10 : 1); attempt++) {
                starts = mapStarts(map, europeanPlayers, playerStartingUnits);
                final var chosen = starts.values();
                if (!spread || chosen.stream().noneMatch(t -> chosen.stream()
                        .anyMatch(other -> t != other && t.getDistanceTo(other) < 10))) break;
            }
        }

        final var assigned = starts;
        List<Player> remaining = europeanPlayers.stream()
            .filter(p -> !assigned.containsKey(p)).collect(Collectors.toList());
        if (!remaining.isEmpty()) {
            starts.putAll(determineStartingTilesWithoutUsingPredeterminedPositions(
                map, remaining, playerStartingUnits, new HashSet<>(starts.values())));
        }
        return starts;
    }

    private java.util.Map<Player, Tile> mapStarts(Map map, List<Player> players,
            java.util.Map<Player, StartingUnits> units) {
        java.util.Map<Player, List<Tile>> candidates = new HashMap<>();
        for (Player player : players) {
            Area area = map.getGame().getNationStartingArea(player.getNation());
            if (area == null || area.getTiles().isEmpty()) continue;
            boolean sea = !units.get(player).getCarriers().isEmpty();
            List<Tile> tiles = area.getTiles().stream()
                .filter(t -> t.getMap() == map && legalStart(t, sea))
                .collect(Collectors.toList());
            Collections.shuffle(tiles, random);
            candidates.put(player, tiles);
        }
        java.util.Map<Tile, Player> reservations = new HashMap<>();
        for (Player player : players) {
            if (candidates.containsKey(player)) reserve(player, candidates, reservations, new HashSet<>());
        }
        java.util.Map<Player, Tile> result = new HashMap<>();
        reservations.forEach((tile, player) -> result.put(player, tile));
        return result;
    }

    /** Move a conflicting reservation only within that player's own area. */
    private boolean reserve(Player player, java.util.Map<Player, List<Tile>> candidates,
            java.util.Map<Tile, Player> reservations, Set<Tile> visited) {
        List<Tile> tiles = candidates.get(player);
        for (Tile tile : tiles) {
            if (!reservations.containsKey(tile)) {
                reservations.put(tile, player);
                return true;
            }
        }
        for (Tile tile : tiles) {
            if (visited.add(tile) && reserve(reservations.get(tile), candidates, reservations, visited)) {
                reservations.put(tile, player);
                return true;
            }
        }
        return false;
    }

    private static boolean legalStart(Tile tile, boolean sea) {
        return tile.getSettlement() == null && tile.getUnitCount() == 0
            && (sea ? !tile.isLand() && tile.isHighSeasConnected()
                    : tile.isLand() && tile.getType().canSettle());
    }

    private java.util.Map<Player, Tile> determineStartingTilesWithoutUsingPredeterminedPositions(Map map, List<Player> europeanPlayers, java.util.Map<Player, StartingUnits> playerStartingUnits, Set<Tile> reserved) {
        final Specification spec = map.getSpecification();
        final int positionType = spec.getInteger(GameOptions.STARTING_POSITIONS);
        final int number = europeanPlayers.size();
        
        // Make lists of candidate starting tiles on the east and west
        // of the map, then break them up by land and "sea" (revisit
        // if we get a map with a lake on the edge)
        List<Tile> eastTiles = new ArrayList<>();
        List<Tile> westTiles = new ArrayList<>();
        List<Tile> eastLandTiles = new ArrayList<>();
        List<Tile> westLandTiles = new ArrayList<>();
        List<Tile> eastSeaTiles = new ArrayList<>();
        List<Tile> westSeaTiles = new ArrayList<>();
        map.collectStartingTiles(eastTiles, westTiles);
        eastTiles.removeIf(t -> reserved.contains(t) || !legalStart(t, !t.isLand()));
        westTiles.removeIf(t -> reserved.contains(t) || !legalStart(t, !t.isLand()));
        for (Tile t : eastTiles) {
            if (t.isLand()) eastLandTiles.add(t); else eastSeaTiles.add(t);
        }
        for (Tile t : westTiles) {
            if (t.isLand()) westLandTiles.add(t); else westSeaTiles.add(t);
        }

        List<Tile> allSea = new ArrayList<>(new java.util.LinkedHashSet<>(eastSeaTiles));
        for (Tile t : westSeaTiles) if (!allSea.contains(t)) allSea.add(t);
        List<Tile> allLand = new ArrayList<>(eastLandTiles);
        for (Tile t : westLandTiles) if (!allLand.contains(t)) allLand.add(t);

        // Now consider what type of positions we are selecting from
        switch (positionType) {
        case GameOptions.STARTING_POSITIONS_CLASSIC:
            // Break the lists up into at least <number> candidate
            // positions and shuffle.  Empty the relevant list on failure.
            sampleTiles(eastLandTiles, number);
            sampleTiles(eastSeaTiles, number);
            sampleTiles(westLandTiles, number);
            sampleTiles(westSeaTiles, number);
            break;
        case GameOptions.STARTING_POSITIONS_RANDOM:
            // Random starts are the same as classic but do not
            // distinguish between east and west
            eastLandTiles.addAll(westLandTiles);
            eastSeaTiles.addAll(westSeaTiles);
            sampleTiles(eastLandTiles, number);
            sampleTiles(eastSeaTiles, number);
            break;
        case GameOptions.STARTING_POSITIONS_HISTORICAL:
            break; // Historic positions retain all the possible tiles
        }

        final java.util.Map<Player, Tile> playerStartingTiles = new HashMap<>();
        for (Player player : europeanPlayers) {
            Area area = map.getGame().getNationStartingArea(player.getNation());
            if (spec.getBoolean(GameOptions.MAP_DEFINED_STARTING_POSITIONS)
                    && area != null && !area.getTiles().isEmpty()) {
                logger.warning("Cannot use starting area for " + player.getNationId()
                    + ": no legal unreserved tile for its starting units");
            }
            boolean startEast = player.getNation().getStartsOnEastCoast();
            boolean startAtSea = !playerStartingUnits.get(player).getCarriers().isEmpty();

            // Select a starting position from the available tiles
            Tile start = null;
            switch (positionType) {
            case GameOptions.STARTING_POSITIONS_CLASSIC:
                // Classic mode respects coast preference, the lists
                // are pre-sampled and shuffled
                start = ((startAtSea)
                    ? ((startEast) ? eastSeaTiles : westSeaTiles)
                    : ((startEast) ? eastLandTiles : westLandTiles)).stream().filter(t -> !reserved.contains(t)).findFirst().orElse(null);
                break;
            case GameOptions.STARTING_POSITIONS_RANDOM:
                // Random mode is as classic but ignores coast
                // preference, the east lists already contain the west
                start = ((startAtSea) ? eastSeaTiles : eastLandTiles).stream().filter(t -> !reserved.contains(t)).findFirst().orElse(null);
                break;
            case GameOptions.STARTING_POSITIONS_HISTORICAL:
                start = (startAtSea)
                    ? findHistoricalStartingPosition(player, map,
                        eastSeaTiles, westSeaTiles)
                    : findHistoricalStartingPosition(player, map,
                        eastLandTiles, westLandTiles);
                break;
            }
            if (start == null) {
                List<Tile> alternatives = startAtSea ? allSea : allLand;
                start = getRandomMember(logger, "starting position for " + player,
                    alternatives.stream().filter(t -> !reserved.contains(t)).collect(Collectors.toList()), random);
            }
            if (start == null) {
                start = getRandomMember(logger, "additional starting position for " + player,
                    map.getTileList(t -> !reserved.contains(t) && legalStart(t, startAtSea)), random);
            }
            if (start == null) {
                throw new RuntimeException("Failed to find start tile "
                    + ((startAtSea) ? "at sea" : "on land")
                    + " for player " + player);
            }
            reserved.add(start);
            eastLandTiles.remove(start);
            westLandTiles.remove(start);
            eastSeaTiles.remove(start);
            westSeaTiles.remove(start);
            playerStartingTiles.put(player, start);
        }
        return playerStartingTiles;
    }


    private void placeUnitsAtStartingLocation(Player player, Tile start, StartingUnits startingUnits) {
        final Map map = player.getGame().getMap();
        final Specification spec = map.getSpecification();
        
        player.setEntryTile(start);

        final Europe europe = player.getEurope();
        final ServerPlayer serverPlayer = (ServerPlayer) player;
        if (!start.isLand()) { // All aboard!
            for (Unit u : startingUnits.getCarriers()) {
                u.setLocation(start);
                serverPlayer.exploreForUnit(u);
            }
            passengers: for (Unit unit : startingUnits.getPassengers()) {
                for (Unit carrier : startingUnits.getCarriers()) {
                    if (carrier.canAdd(unit)) {
                        unit.setLocation(carrier);
                        continue passengers;
                    }
                }
                // no space left on carriers
                unit.setLocation(europe);
            }
            for (Unit u : startingUnits.getOtherNaval()) {
                u.setLocation(start);
                serverPlayer.exploreForUnit(u);
            }
        } else { // Land ho!
            for (Unit u : startingUnits.getPassengers()) {
                u.setLocation(start);
                serverPlayer.exploreForUnit(u);
            }
            for (Unit u : startingUnits.getOtherNaval()) {
                u.setLocation(europe);
            }
        }

        exploreWayHome(serverPlayer, start);

        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.INIT)) {
            createDebugUnits(map, player, start);
            spec.setInteger(GameOptions.STARTING_MONEY, 10000);
        }

        // Start our REF player entry tile somewhere near to our
        // starting tile, but do not place their units.
        // They are assumed to always be on naval transport.
        final Player ourREF = player.getREFPlayer();
        if (ourREF == null) {
            return;
        }
        final int distance = 10;
        final List<Tile> refTiles = StreamSupport.stream(map.getCircleTiles(start, true, distance).spliterator(), false)
                .filter(t -> !t.isLand())
                .collect(Collectors.toList());
        final Tile startRef = getRandomMember(logger, ourREF + " start", refTiles, random);
            
        ourREF.setEntryTile(startRef);
    }
    
    /**
     * The player knows the way the ships came: a strip of sea, three
     * tiles wide, from the start to where ships leave for Europe.
     * Without a known crossing no ship can be sent home.
     *
     * @param serverPlayer The {@code ServerPlayer} that starts.
     * @param start The starting {@code Tile}.
     */
    private static void exploreWayHome(ServerPlayer serverPlayer, Tile start) {
        final Map map = start.getMap();
        Tile sea = start;
        if (start.isLand()) { // The ships are in Europe: find the nearest shore
            sea = null;
            for (Tile t : map.getCircleTiles(start, true, INFINITY)) {
                if (!t.isLand() && t.isHighSeasConnected()) {
                    sea = t;
                    break;
                }
            }
        }
        if (sea == null || !sea.isHighSeasConnected()) return;
        for (Tile t : findWayHome(map, sea)) {
            serverPlayer.exploreTile(t);
            for (Tile n : t.getSurroundingTiles(1)) serverPlayer.exploreTile(n);
        }
    }

    /**
     * Find the way from a sea tile to the nearest tile where ships can
     * leave for Europe: a straight line if there is one over water, else
     * the shortest way round the land.
     *
     * @param map The {@code Map} to search.
     * @param sea The {@code Tile} at sea to start from.
     * @return The tiles of the way, both ends included.
     */
    static List<Tile> findWayHome(Map map, Tile sea) {
        if (sea.isDirectlyHighSeasConnected()) return List.of(sea);
        final List<Tile> crossings = map.getTileList(t -> !t.isLand()
            && t.isDirectlyHighSeasConnected());
        crossings.sort(Comparator.comparingInt((Tile t) -> sea.getDistanceTo(t))
            .thenComparingInt(t -> Math.abs(t.getY() - sea.getY())));
        for (Tile crossing : crossings) {
            final List<Tile> line = straightLine(map, sea, crossing);
            if (line.stream().allMatch(t -> !t.isLand() && t.isHighSeasConnected())) return line;
        }

        final java.util.Map<Tile, Tile> from = new HashMap<>();
        final java.util.ArrayDeque<Tile> queue = new java.util.ArrayDeque<>();
        from.put(sea, null);
        queue.add(sea);
        while (!queue.isEmpty()) {
            final Tile tile = queue.remove();
            if (tile.isDirectlyHighSeasConnected()) {
                final List<Tile> way = new ArrayList<>();
                for (Tile t = tile; t != null; t = from.get(t)) way.add(t);
                return way;
            }
            for (Tile t : tile.getSurroundingTiles(1)) {
                if (t.isLand() || !t.isHighSeasConnected() || from.containsKey(t)) continue;
                from.put(t, tile);
                queue.add(t);
            }
        }
        return List.of(sea);
    }

    /**
     * Get the tiles under a straight line on the screen.  Tiles are
     * diamonds, and odd rows are shifted by half a tile.
     *
     * @param map The {@code Map} with the tiles.
     * @param a The {@code Tile} at one end.
     * @param b The {@code Tile} at the other end.
     * @return The tiles, both ends included.
     */
    private static List<Tile> straightLine(Map map, Tile a, Tile b) {
        final int ax = 2 * a.getX() + (a.getY() & 1), ay = a.getY();
        final int dx = 2 * b.getX() + (b.getY() & 1) - ax, dy = b.getY() - ay;
        final int steps = 2 * Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)));
        final Set<Tile> tiles = new java.util.LinkedHashSet<>();
        for (int i = 0; i <= steps; i++) {
            final double px = ax + dx * (double)i / steps, py = ay + dy * (double)i / steps;
            Tile nearest = null;
            double best = Double.MAX_VALUE;
            for (int y = (int)Math.floor(py); y <= (int)Math.ceil(py); y++) {
                final int x = (int)Math.round((px - (y & 1)) / 2);
                if (!map.isValid(x, y)) continue;
                final double d = Math.abs(px - 2 * x - (y & 1)) + Math.abs(py - y);
                if (d < best) {
                    best = d;
                    nearest = map.getTile(x, y);
                }
            }
            if (nearest != null) tiles.add(nearest);
        }
        return new ArrayList<>(tiles);
    }

    /**
     * Find the best historical starting position for a player from lists
     * of tiles.
     *
     * @param player The {@code Player} to find a tile for.
     * @param map The {@code Map} to search.
     * @param east A list of starting {@code Tile}s on the east of the map.
     * @param west A list of starting {@code Tile}s on the west of the map.
     * @return The best {@code Tile} found, or null if none suitable.
     */
    private Tile findHistoricalStartingPosition(final Player player,
                                                final Map map,
                                                List<Tile> east,
                                                List<Tile> west) {
        final Nation nation = player.getNation();
        final int latY = map.getPreferredRow(nation);
        List<Tile> tiles = (nation.getStartsOnEastCoast()) ? east : west;
        if (tiles.isEmpty()) return null;
        final ToIntFunction<Tile> dist = t -> Math.abs(t.getY() - latY);
        final Comparator<Tile> closest = Comparator.comparingInt(dist);
        Tile ret = minimize(tiles, closest);
        tiles.remove(ret); // chosen tile is no longer a candidate
        return ret;
    }

    /**
     * Sample a list of tiles to pick spread out starting positions.
     * Shuffle the result or clear it if there were too few tiles.
     *
     * @param tiles The list of {@code Tile}s to sample.
     * @param number The number of players, which determines the spacing.
     * @return True if there were enough tiles in the list.
     */
    private boolean sampleTiles(List<Tile> tiles, int number) {
        final int n = tiles.size();
        final int step = n / number;
        if (step <= 1) {
            tiles.clear();
            return false;
        }
        List<Tile> samples = new ArrayList<>();
        // The offset start prevents selecting right on the poles
        for (int i = step/2; i < n; i += step) {
            samples.add(tiles.get(i));
        }
        tiles.clear();
        tiles.addAll(samples);
        randomShuffle(logger, "Starting tiles", tiles, random);
        return true;
    }

    private List<Unit> createDebugUnits(Map map, Player player, Tile startTile) {
        final Game game = map.getGame();
        final Specification spec = game.getSpecification();
        List<Unit> ret = new ArrayList<>(20);
        // In debug mode give each player a few more units and a colony.
        UnitType unitType = spec.getUnitType("model.unit.galleon");
        Unit galleon = new ServerUnit(game, startTile, player, unitType);
        galleon.setName(player.getNameForUnit(unitType, random));
        ret.add(galleon);
        unitType = spec.getUnitType("model.unit.privateer");
        Unit privateer = new ServerUnit(game, startTile, player, unitType);
        ret.add(privateer);
        privateer.setName(player.getNameForUnit(unitType, random));
        ((ServerPlayer)player).exploreForUnit(privateer);
        unitType = spec.getUnitType("model.unit.freeColonist");
        ret.add(new ServerUnit(game, galleon, player, unitType));
        unitType = spec.getUnitType("model.unit.veteranSoldier");
        ret.add(new ServerUnit(game, galleon, player, unitType));
        unitType = spec.getUnitType("model.unit.jesuitMissionary");
        ret.add(new ServerUnit(game, galleon, player, unitType));

        Tile colonyTile = null;
        for (Tile tempTile : map.getCircleTiles(startTile, true, INFINITY)) {
            if (tempTile.isPolar()) continue; // No initial polar colonies
            if (player.canClaimToFoundSettlement(tempTile)) {
                colonyTile = tempTile;
                break;
            }
        }

        if (colonyTile == null) {
            return ret;
        }
        colonyTile.setType(find(spec.getTileTypeList(), t -> !t.isWater()));
        unitType = spec.getUnitType("model.unit.expertFarmer");
        Unit buildColonyUnit = new ServerUnit(game, colonyTile,
                player, unitType);
        ret.add(buildColonyUnit);
        String colonyName = Messages.message(player.getNationLabel())
                + " " + Messages.message("Colony");
        Colony colony = new ServerColony(game, player, colonyName, colonyTile);
        player.addSettlement(colony);
        colony.placeSettlement(true);
        for (Tile tile : transform(colonyTile.getSurroundingTiles(1,1), t ->
        (!t.hasSettlement()
                && (t.getOwner() == null || !t.getOwner().isEuropean())))) {
            tile.changeOwnership(player, colony);
            if (tile.hasLostCityRumour()) tile.removeLostCityRumour();
        }
        buildColonyUnit.setLocation(colony);
        Tile ct = buildColonyUnit.getWorkTile();
        if (ct != null) {
            for (TileType t : transform(spec.getTileTypeList(),
                    tt -> !tt.isWater())) {
                ct.setType(t);
                TileImprovementType plowType = map.getSpecification()
                        .getTileImprovementType("model.improvement.plow");
                TileImprovement plow = new TileImprovement(game, ct, plowType, null);
                plow.setTurnsToComplete(0);
                ct.add(plow);
                break;
            }
        }
        BuildingType schoolType = spec.getBuildingType("model.building.schoolhouse");
        Building schoolhouse = new ServerBuilding(game, colony, schoolType);
        colony.addBuilding(schoolhouse);

        unitType = spec.getUnitType("model.unit.elderStatesman");
        Unit statesman = new ServerUnit(game, colonyTile, player, unitType);
        ret.add(statesman);
        statesman.setLocation(colony.getWorkLocationFor(statesman,
                statesman.getType().getExpertProduction()));

        unitType = spec.getUnitType("model.unit.expertLumberJack");
        Unit lumberjack = new ServerUnit(game, colony, player, unitType);
        ret.add(lumberjack);
        Tile lt = lumberjack.getWorkTile();
        if (lt != null) {
            TileType tt = find(spec.getTileTypeList(), TileType::isForested);
            if (tt != null) lt.setType(tt);
            lumberjack.changeWorkType(lumberjack.getType()
                    .getExpertProduction());
        }

        unitType = spec.getUnitType("model.unit.masterCarpenter");
        ret.add(new ServerUnit(game, colony, player, unitType));

        unitType = spec.getUnitType("model.unit.seasonedScout");
        Unit scout = new ServerUnit(game, colonyTile, player, unitType);
        ret.add(scout);
        ((ServerPlayer)player).exploreForUnit(scout);

        unitType = spec.getUnitType("model.unit.veteranSoldier");
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        unitType = spec.getUnitType("model.unit.artillery");
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        unitType = spec.getUnitType("model.unit.treasureTrain");
        Unit train = new ServerUnit(game, colonyTile, player, unitType);
        ret.add(train);
        train.setTreasureAmount(10000);
        unitType = spec.getUnitType("model.unit.wagonTrain");
        Unit wagon = new ServerUnit(game, colonyTile, player, unitType);
        ret.add(wagon);
        GoodsType cigarsType = spec.getGoodsType("model.goods.cigars");
        Goods cigards = new Goods(game, wagon, cigarsType, 5);
        wagon.add(cigards);
        unitType = spec.getUnitType("model.unit.jesuitMissionary");
        ret.add(new ServerUnit(game, colonyTile, player, unitType));
        ret.add(new ServerUnit(game, colonyTile, player, unitType));

        ((ServerPlayer)player).exploreForSettlement(colony);
        return ret;
    }
    
    private static final class StartingUnits {
        
        private final List<Unit> carriers = new ArrayList<>();
        private final List<Unit> passengers = new ArrayList<>();
        private final List<Unit> otherNaval = new ArrayList<>();
        
        StartingUnits(Player player, Random random) {
            final Game game = player.getGame();
            final Specification spec = player.getSpecification();
            List<AbstractUnit> unitList = ((EuropeanNationType) player.getNationType()).getStartingUnits();
            for (AbstractUnit startingUnit : unitList) {
                UnitType type = startingUnit.getType(spec);
                Role role = startingUnit.getRole(spec);
                Unit newUnit = new ServerUnit(game, null, player, type, role);
                newUnit.setName(player.getNameForUnit(type, random));
                if (newUnit.isNaval()) {
                    if (newUnit.canCarryUnits()) {
                        newUnit.setState(Unit.UnitState.ACTIVE);
                        carriers.add(newUnit);
                    } else {
                        otherNaval.add(newUnit);
                    }
                } else {
                    newUnit.setState(Unit.UnitState.SENTRY);
                    passengers.add(newUnit);
                }
            }
        }
        
        List<Unit> getCarriers() {
            return carriers;
        }
        
        List<Unit> getPassengers() {
            return passengers;
        }
        
        List<Unit> getOtherNaval() {
            return otherNaval;
        }
    }
}
