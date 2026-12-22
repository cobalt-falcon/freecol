/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.server.generator;

import java.util.List;
import java.util.Random;
import net.sf.freecol.common.model.*;
import net.sf.freecol.common.networking.LoginMessage;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.model.*;
import net.sf.freecol.util.test.FreeColTestCase;

/** Political ownership must survive shared cultural templates. */
public class StateOwnershipTest extends FreeColTestCase {
    private ServerGame emptyGame() {
        ServerGame game = new ServerGame(spec());
        game.setNationOptions(new NationOptions(spec()));
        return game;
    }

    private Player player(Game game, String nation, String name) {
        Player p = new ServerPlayer(game, false, spec().getNation("model.nation." + nation));
        p.setName(name);
        game.addPlayer(p);
        return p;
    }

    private Map map(Game game) {
        Map map = new Map(game, 12, 12);
        map.populateTiles((x,y) -> new Tile(game, spec().getTileType("model.tile.plains"), x,y));
        map.setLayer(Map.Layer.NATIVES);
        game.setMap(map);
        return map;
    }

    private ServerIndianSettlement village(Game game, Player owner, int x, String name) {
        ServerIndianSettlement is = new ServerIndianSettlement(game, owner, name,
            game.getMap().getTile(x, 6), false, spec().getUnitType("model.unit.expertFarmer"), null);
        is.setSettlementSize(IndianSettlement.SMALL);
        owner.addSettlement(is);
        is.placeSettlement(false);
        game.getMap().getTile(x, 7).changeOwnership(owner, is);
        Unit unit = new ServerUnit(game, is, owner, spec().getUnitType("model.unit.brave"));
        is.addOwnedUnit(unit);
        unit.setHomeIndianSettlement(is);
        return is;
    }

    public void testUnitCopyKeepsActualOwner() {
        ServerGame game = emptyGame();
        Player first = player(game,"dutch","First");
        Player second = player(game,"dutch","Second");
        Unit unit = new ServerUnit(game, second.getEurope(), second, spec().getUnitType("model.unit.freeColonist"));
        unit.setWorkType(null);
        Unit copy = new ServerUnit(game, second.getEurope(), unit);
        assertSame(second, copy.getOwner());
        assertNull(copy.getWorkType());
        assertTrue(second.getUnits().anyMatch(u -> u == copy));
        assertFalse(first.getUnits().anyMatch(u -> u == copy));
        assertSame(first, game.getPlayerByNationId(first.getNationId()));
        assertNull(game.getUniquePlayerByNationId(first.getNationId()));
    }

    public void testCrossGameCopyRequiresUnambiguousOwner() {
        ServerGame source = emptyGame(), target = emptyGame();
        Player owner = player(source,"dutch","Source");
        Player first = player(target,"dutch","First");
        Player second = player(target,"dutch","Second");
        Unit unit = new ServerUnit(source, owner.getEurope(), owner, spec().getUnitType("model.unit.freeColonist"));
        // Both games start their ID counters identically. An equal ID is not a mapping.
        assertEquals(owner.getId(), first.getId());
        try {
            new ServerUnit(target, second.getEurope(), unit);
            fail("Ambiguous cross-game owner accepted");
        } catch (IllegalArgumentException expected) {}
        assertSame(second, new ServerUnit(target, second.getEurope(), second, unit).getOwner());
        ServerGame unique = emptyGame();
        Player only = player(unique,"dutch","Only");
        assertSame(only, new ServerUnit(unique, only.getEurope(), unit).getOwner());
    }

    public void testLegacyLoginDoesNotGuessState() throws Exception {
        ServerGame game = emptyGame();
        Player first = player(game,"dutch","First");
        Player second = player(game,"dutch","Second");
        java.lang.reflect.Method resolve = LoginMessage.class.getDeclaredMethod("getPlayer", Game.class);
        resolve.setAccessible(true);
        LoginMessage legacy = new LoginMessage(null,"Unknown",first.getNationId(),"test",null,true,false,null);
        assertNull(resolve.invoke(legacy, game));
        LoginMessage byName = new LoginMessage(null,"Second",first.getNationId(),"test",null,true,false,null);
        assertSame(second, resolve.invoke(byName, game));
        assertSame(first, resolve.invoke(legacy.selectPlayer(first.getId()), game));
        assertNull(resolve.invoke(byName.selectPlayer("player:missing"), game));
        ServerGame unique = emptyGame();
        Player only = player(unique,"dutch","Only");
        assertSame(only, resolve.invoke(new LoginMessage(null,"Unknown",only.getNationId(),"test",null,true,false,null), unique));
    }

    public void testImportedPlayersRemainSeparate() {
        ServerGame source = emptyGame(), target = emptyGame();
        Player a = player(source,"tupi","North");
        Player b = player(source,"tupi","South");
        Player existing = player(target,"tupi","North");
        java.util.Map<Player,Player> owners = MapLoader.importPlayers(target, List.of(a,b,a));
        assertSame(existing, owners.get(a));
        assertNotSame(owners.get(a), owners.get(b));
        assertEquals("South", owners.get(b).getName());
        assertEquals(2, target.getPlayersByNationId(a.getNationId()).size());
        assertEquals(2, owners.size());
    }

    public void testImportSelectsNamedStateNotFirst() {
        ServerGame source = emptyGame(), target = emptyGame();
        Player a = player(source,"tupi","South");
        player(target,"tupi","North");
        Player right = player(target,"tupi","South");
        assertSame(right, MapLoader.importPlayers(target,List.of(a)).get(a));
        a.setName("Neither");
        try { MapLoader.importPlayers(target,List.of(a)); fail("Ambiguous import accepted"); }
        catch (IllegalArgumentException expected) {}
    }

    public void testMapLoaderPreservesStatesUnitsAndMissionary() {
        ServerGame source = emptyGame(), target = emptyGame();
        Player north = player(source,"tupi","North"), south = player(source,"tupi","South");
        Player oldDutch = player(source,"dutch","First"), newDutch = player(source,"dutch","Second");
        Player targetOld = player(target,"dutch","First"), targetNew = player(target,"dutch","Second");
        map(source);
        ServerIndianSettlement a = village(source,north,3,"North Village");
        ServerIndianSettlement b = village(source,south,8,"South Village");
        Unit missionary = new ServerUnit(source, null, newDutch, spec().getUnitType("model.unit.jesuitMissionary"));
        b.setMissionary(missionary);
        missionary.setLocationNoUpdate(b);
        new FreeColMapLoader(source.getMap()).loadMap(target, Map.Layer.NATIVES);
        IndianSettlement ca = target.getMap().getTile(3,6).getIndianSettlement();
        IndianSettlement cb = target.getMap().getTile(8,6).getIndianSettlement();
        assertNotNull(ca); assertNotNull(cb);
        assertNotSame(ca.getOwner(), cb.getOwner());
        assertEquals("North", ca.getOwner().getName());
        assertEquals("South", cb.getOwner().getName());
        assertEquals(1, ca.getOwner().getSettlementCount());
        assertEquals(1, cb.getOwner().getSettlementCount());
        assertSame(cb, target.getMap().getTile(8,7).getOwningSettlement());
        assertSame(cb.getOwner(), cb.getFirstUnit().getOwner());
        assertSame(targetNew, cb.getMissionary().getOwner());
        assertSame(cb, cb.getMissionary().getLocation());
        assertSame(cb, cb.getFirstUnit().getHomeIndianSettlement());
        assertEquals(1, cb.getUnitCount());
        assertEquals(0, targetOld.getUnitCount());
        assertEquals(1, targetNew.getUnitCount());
    }

    public void testGeneratorImportDoesNotMergeStates() throws Exception {
        ServerGame source = emptyGame(), target = emptyGame();
        Player north = player(source,"tupi","North"), south = player(source,"tupi","South");
        map(source); map(target);
        village(source,north,3,"North Village"); village(source,south,8,"South Village");
        java.lang.reflect.Method method = SimpleMapGenerator.class.getDeclaredMethod("importIndianSettlements",Map.class,Map.class,LogBuilder.class);
        method.setAccessible(true);
        method.invoke(new SimpleMapGenerator(new Random(1)),target.getMap(),source.getMap(),new LogBuilder(-1));
        IndianSettlement a = target.getMap().getTile(3,6).getIndianSettlement();
        IndianSettlement b = target.getMap().getTile(8,6).getIndianSettlement();
        assertNotNull("North village not imported", a);
        assertNotNull("South village not imported", b);
        assertEquals("North", a.getOwner().getName());
        assertEquals("South", b.getOwner().getName());
        assertNotSame(a.getOwner(), b.getOwner());
        assertSame(b.getOwner(), b.getFirstUnit().getOwner());
        assertSame(b.getOwner(), target.getMap().getTile(8,7).getOwner());
    }
}
