package net.sf.freecol.server.model;

import java.util.Random;

import net.sf.freecol.common.model.*;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** Places linked by road, and what that is worth. */
public class RoadNetworkTest extends FreeColTestCase {

    private static final TileImprovementType road
        = spec().getTileImprovementType("model.improvement.road");

    private Game game;
    private Map map;
    private ServerPlayer dutch;

    private void setup() {
        this.game = ServerTestHelper.startServerGame(
            getTestMap(spec().getTileType("model.tile.plains"), true));
        this.map = this.game.getMap();
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.map.forEachTile(t -> {
                t.setExplored(this.dutch, true);
                t.setExplored(getServerPlayer(this.game, "model.nation.french"), true);
            });
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private ServerColony colony(ServerPlayer owner, String name, int x, int y) {
        Tile tile = this.map.getTile(x, y);
        ServerColony c = new ServerColony(this.game, owner, name, tile);
        owner.addSettlement(c);
        c.placeSettlement(true);
        for (int i = 0; i < 3; i++) {
            Unit u = new ServerUnit(this.game, tile, owner,
                spec().getUnitType("model.unit.freeColonist"));
            u.setLocation(c.getBuilding(spec().getBuildingType("model.building.carpenterHouse")));
            u.changeWorkType(spec().getGoodsType("model.goods.hammers"));
        }
        return c;
    }

    private TileImprovement road(int x, int y, boolean done) {
        Tile tile = this.map.getTile(x, y);
        TileImprovement ti = new TileImprovement(this.game, tile, road, null);
        ti.setTurnsToComplete((done) ? 0 : 3);
        tile.add(ti);
        return ti;
    }

    public void testLinkAndProduction() {
        setup();
        final GoodsType hammers = spec().getGoodsType("model.goods.hammers");
        final GoodsType lumber = spec().getGoodsType("model.goods.lumber");
        ServerColony a = colony(this.dutch, "A", 5, 8), b = colony(this.dutch, "B", 9, 8);
        a.addGoods(lumber, 100);
        final int before = a.getTotalProductionOf(hammers);
        assertTrue(before > 0);
        assertTrue(a.getLinkedSettlements().isEmpty());
        road(6, 8, true);
        road(7, 8, true);
        TileImprovement last = road(8, 8, false);
        assertTrue("unfinished road", a.getLinkedSettlements().isEmpty());
        // Straight east is two half steps, so fill in the tiles between.
        for (int x = 5; x < 9; x++) road(x, 9, true);
        assertEquals(1, a.getLinkedSettlements().size());
        assertSame(b, a.getLinkedSettlements().get(0));
        assertSame(a, b.getLinkedSettlements().get(0));
        final int linked = a.getTotalProductionOf(hammers);
        assertTrue(before + " -> " + linked, linked > before);
        final GoodsType bells = spec().getGoodsType("model.goods.bells");
        assertEquals("no bells by road", 0, a.getRoadModifiers(bells).count());

        this.map.getTile(6, 9).removeRoad();
        this.map.getTile(6, 8).removeRoad();
        this.map.getTile(7, 9).removeRoad();
        this.map.getTile(7, 8).removeRoad();
        assertTrue(a.getLinkedSettlements().isEmpty());
        assertEquals(before, a.getTotalProductionOf(hammers));
        assertNotNull(last);
    }

    /** The numbers of the rules, see .codex/ROADS.md. */
    public void testNumbers() {
        assertEquals(20, RoadNetwork.PRODUCTION_BONUS);
        assertEquals(25, RoadNetwork.TRADE_BONUS);
        assertEquals(5, RoadNetwork.GOODWILL);
        assertEquals(25, RoadNetwork.FORT_SUPPLY);
    }

    /** They pay more and ask less at the other end of a road. */
    public void testTrade() {
        setup();
        colony(this.dutch, "A", 5, 8);
        ServerIndianSettlement camp = (ServerIndianSettlement)new FreeColTestCase
            .IndianSettlementBuilder(this.game).settlementTile(this.map.getTile(9, 8)).build();
        Player.makeContact(camp.getOwner(), this.dutch);
        camp.setContacted(this.dutch);
        final GoodsType tools = spec().getGoodsType("model.goods.tools"),
            furs = spec().getGoodsType("model.goods.furs");
        camp.addGoods(furs, 100);
        final Unit train = new ServerUnit(this.game, this.map.getTile(8, 8), this.dutch,
            spec().getUnitType("model.unit.wagonTrain"));
        final double pay = price(camp, train, tools, true), ask = price(camp, train, furs, false);
        assertTrue(pay > 0 && ask > 0);
        for (int x = 5; x < 9; x++) road(x, 9, true);
        assertEquals(pay * 1.25, price(camp, train, tools, true), 0.1);
        assertEquals(ask * 0.75, price(camp, train, furs, false), 0.1);
    }

    private double price(ServerIndianSettlement camp, Unit unit, GoodsType type, boolean buys) {
        final NativePrices p = new NativePrices(camp, this.dutch, unit);
        return (buys) ? p.getWorth(type, 50) : p.getCost(type, 50);
    }

    private java.util.List<ModelMessage> messages(ServerPlayer player) {
        final java.util.List<ModelMessage> ret = new java.util.ArrayList<>();
        try { // Only a client keeps them, so look what it is told
            final java.lang.reflect.Field all = ChangeSet.class.getDeclaredField("changes");
            all.setAccessible(true);
            for (Object o : (java.util.Collection<?>)all.get(this.told)) {
                if (!o.getClass().getSimpleName().equals("FeatureChange")) continue;
                final java.lang.reflect.Field to = o.getClass().getDeclaredField("parent"),
                    what = o.getClass().getDeclaredField("child");
                to.setAccessible(true);
                what.setAccessible(true);
                if (to.get(o) == player && what.get(o) instanceof ModelMessage
                    && ((ModelMessage)what.get(o)).getId().startsWith("roadNetwork.link.")) {
                    ret.add((ModelMessage)what.get(o));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        return ret;
    }

    /** What the players are told in a test. */
    private final ChangeSet told = new ChangeSet();

    /** A pioneer finishes the last tile of a road. */
    private void finish(int x, int y, ServerPlayer player) {
        final Tile tile = this.map.getTile(x, y);
        final ServerUnit u = new ServerUnit(this.game, tile, player,
            spec().getUnitType("model.unit.hardyPioneer"), spec().getRole("model.role.pioneer"));
        final TileImprovement ti = road(x, y, false);
        ti.setTurnsToComplete(1);
        u.setWorkImprovement(ti);
        u.setState(Unit.UnitState.IMPROVING);
        for (int i = 0; i < 3 && !ti.isComplete(); i++) {
            u.csNewTurn(new Random(1), new LogBuilder(64), this.told);
        }
        assertTrue(ti.isComplete());
        u.dispose();
    }

    /** A new link is told once, with what it brings. */
    public void testMessages() {
        setup();
        final ServerPlayer french = getServerPlayer(this.game, "model.nation.french");
        colony(this.dutch, "A", 5, 8);
        colony(this.dutch, "B", 9, 8);
        for (int x = 5; x < 8; x++) road(x, 9, true);
        finish(8, 9, this.dutch);
        assertEquals(1, messages(this.dutch).size());
        ModelMessage m = messages(this.dutch).get(0);
        assertEquals("roadNetwork.link.own", m.getId());
        final String text = net.sf.freecol.common.i18n.Messages.message(m);
        assertTrue(text, text.contains("A and B") || text.contains("B and A"));
        assertTrue(text, text.contains("20%") && !text.contains("%%") && !text.contains("%s"));

        finish(5, 7, this.dutch); // Leads nowhere
        assertEquals("nothing new", 1, messages(this.dutch).size());
        // A third one: news, for it had no link yet.
        colony(this.dutch, "C", 5, 3);
        finish(5, 5, this.dutch);
        assertEquals(2, messages(this.dutch).size());
        assertTrue(messages(french).isEmpty());

        // The French hear of it as well, whoever builds it, and only once.
        colony(french, "F", 9, 11);
        Player.makeContact(this.dutch, french);
        this.dutch.setStance(french, Stance.PEACE);
        french.setStance(this.dutch, Stance.PEACE);
        this.map.getRoadNetwork().invalidate();
        finish(9, 10, this.dutch);
        assertEquals(1, messages(french).size());
        assertEquals("roadNetwork.link.european", messages(french).get(0).getId());
        assertEquals(3, messages(this.dutch).size());
        assertEquals("roadNetwork.link.european", messages(this.dutch).get(2).getId());
    }

    /** News of natives and of a fort, but not in a war. */
    public void testMessagesNativeAndFort() {
        setup();
        colony(this.dutch, "A", 5, 8);
        ServerIndianSettlement camp = (ServerIndianSettlement)new FreeColTestCase
            .IndianSettlementBuilder(this.game).settlementTile(this.map.getTile(8, 8)).build();
        Player.makeContact(camp.getOwner(), this.dutch);
        camp.setContacted(this.dutch);
        camp.getOwner().setStance(this.dutch, Stance.WAR);
        this.dutch.setStance(camp.getOwner(), Stance.WAR);
        road(6, 8, true);
        finish(7, 8, this.dutch);
        assertTrue("war", messages(this.dutch).isEmpty());
        camp.getOwner().setStance(this.dutch, Stance.PEACE);
        this.dutch.setStance(camp.getOwner(), Stance.PEACE);
        this.map.getTile(7, 8).removeRoad();
        this.map.getRoadNetwork().invalidate();
        finish(7, 8, this.dutch);
        assertEquals(1, messages(this.dutch).size());
        assertEquals("roadNetwork.link.native", messages(this.dutch).get(0).getId());

        final Tile far = this.map.getTile(5, 12);
        Fort fort = new Fort(this.game, this.dutch, "Fort", far);
        this.dutch.addSettlement(fort);
        far.setSettlement(fort);
        finish(5, 10, this.dutch);
        assertEquals(2, messages(this.dutch).size());
        assertEquals("roadNetwork.link.fort", messages(this.dutch).get(1).getId());
    }

    /** An enemy settlement in between stops the link. */
    public void testEnemyBetween() {
        setup();
        ServerPlayer french = getServerPlayer(this.game, "model.nation.french");
        ServerColony a = colony(this.dutch, "A", 3, 8), f = colony(french, "F", 6, 8),
            b = colony(this.dutch, "B", 9, 8);
        for (int x : new int[] { 3, 4, 5 }) road(x, 9, true);
        for (int x : new int[] { 6, 7, 8 }) road(x, 9, true);
        // Cut the row beside F, so the only way is through F.
        this.map.getTile(5, 9).removeRoad();
        road(5, 8, true);
        road(4, 8, true);
        this.map.getTile(6, 9).removeRoad();
        road(7, 8, true);
        this.dutch.setStance(french, Stance.PEACE);
        french.setStance(this.dutch, Stance.PEACE);
        this.map.getRoadNetwork().invalidate();
        final boolean passes = a.getLinkedSettlements().contains(b);
        this.dutch.setStance(french, Stance.WAR);
        french.setStance(this.dutch, Stance.WAR);
        this.map.getRoadNetwork().invalidate();
        assertFalse(a.getLinkedSettlements().contains(f));
        assertFalse(a.getLinkedSettlements().contains(b));
        System.out.println("link through a peaceful neighbour: " + passes);
    }

    private int load(ServerIndianSettlement camp) {
        return NativeRelations.getLoads(camp,
            java.util.Collections.singletonList(this.dutch)).get(this.dutch).total;
    }

    public void testGoodwillAndFort() {
        setup();
        ServerColony a = colony(this.dutch, "A", 5, 8);
        FreeColTestCase.IndianSettlementBuilder builder
            = new FreeColTestCase.IndianSettlementBuilder(this.game);
        ServerIndianSettlement camp = (ServerIndianSettlement)builder
            .settlementTile(this.map.getTile(9, 8)).build();
        Player.makeContact(camp.getOwner(), this.dutch);
        camp.setContacted(this.dutch);
        for (int i = 0; i < 9; i++) new ServerUnit(this.game,
            this.map.getTile(8, 8), this.dutch, spec().getUnitType("model.unit.artillery"));
        final int without = load(camp);
        assertTrue("" + without, without > 5 * NativeRelations.POINT);
        for (int x = 5; x < 9; x++) road(x, 9, true);
        assertTrue(camp.isLinkedToColonyOf(this.dutch));
        assertEquals(without - 5 * NativeRelations.POINT, load(camp));
        camp.getOwner().setStance(this.dutch, Stance.WAR);
        assertTrue("not in a war", load(camp) > without);
        camp.getOwner().setStance(this.dutch, Stance.PEACE);

        final Tile far = this.map.getTile(5, 12);
        Fort fort = new Fort(this.game, this.dutch, "Fort", far);
        this.dutch.addSettlement(fort);
        far.setSettlement(fort);
        final int n = fort.getDefenceModifiers().size();
        road(5, 11, true);
        road(5, 10, true);
        assertTrue(fort.isLinkedToColonyOf(this.dutch));
        assertEquals(n + 1, fort.getDefenceModifiers().size());
        assertNotNull(a);
    }

    /** A road to a colony of another European nation improves relations, on both sides. */
    public void testGoodwillEuropeans() {
        setup();
        ServerPlayer french = getServerPlayer(this.game, "model.nation.french");
        ServerPlayer english = getServerPlayer(this.game, "model.nation.english");
        colony(this.dutch, "A", 5, 8);
        colony(this.dutch, "B", 5, 11);
        colony(french, "F", 9, 8);
        colony(english, "E", 12, 12); // No road
        for (ServerPlayer p : new ServerPlayer[] { french, english }) {
            Player.makeContact(this.dutch, p);
            this.dutch.setStance(p, Stance.PEACE);
            p.setStance(this.dutch, Stance.PEACE);
        }
        for (int x = 5; x < 9; x++) road(x, 9, true);
        road(5, 10, true); // B is linked too, but a nation counts once
        assertEquals(-5, change(this.dutch, french));
        assertEquals(-5, change(french, this.dutch));
        assertEquals("no road", 0, change(this.dutch, english));
        this.dutch.setTension(french, new Tension(3));
        this.dutch.csNewTurn(new Random(1), new LogBuilder(64), new ChangeSet());
        assertEquals(0, this.dutch.getTension(french).getValue());

        this.dutch.setStance(french, Stance.WAR);
        french.setStance(this.dutch, Stance.WAR);
        this.map.getRoadNetwork().invalidate();
        assertEquals("war", 0, change(this.dutch, french));
    }

    private static int change(ServerPlayer player, ServerPlayer other) {
        player.setTension(other, new Tension(300));
        player.csNewTurn(new Random(1), new LogBuilder(64), new ChangeSet());
        return player.getTension(other).getValue() - 300;
    }
}
