/**
 *  Copyright (C) 2002-2022  The FreeCol Team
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

import java.io.StringReader;
import java.util.Random;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeWork;
import net.sf.freecol.common.model.NativeWork.Focus;
import net.sf.freecol.common.model.NativeWork.Job;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.NativeOrderMessage.Order;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** A native nation played by a person (alpha 11). */
public class NativePlayTest extends FreeColTestCase {

    private static final GoodsType FURS = spec().getGoodsType("model.goods.furs"),
        MUSKETS = spec().getGoodsType("model.goods.muskets"),
        HORSES = spec().getGoodsType("model.goods.horses"),
        COTTON = spec().getGoodsType("model.goods.cotton"),
        FOOD = spec().getPrimaryFoodType();

    private ServerGame game;
    private ServerPlayer dutch, tupi, sioux;
    private IndianSettlement home;


    private void start(int people) { start(people, "model.tile.mixedForest"); }

    private void start(int people, String tileType) {
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType(tileType), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.sioux = getServerPlayer(this.game, "model.nation.sioux");
        this.tupi.setAI(false);
        this.home = village(this.tupi, 5, 8, people);
        this.home.setCapital(true);
        this.tupi.exploreMap(true);
        this.game.setCurrentPlayer(this.tupi);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(Player owner, int x, int y, int people) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(tile(x, y))
            .initialBravesInCamp(people).build();
        ret.setName(owner.getNation().getSuffix() + x + "_" + y);
        for (Unit u : ret.getUnitList()) u.changeHomeIndianSettlement(ret);
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        NativeLife.csResize((ServerPlayer)owner, ret, ret.getSizeFor(people),
                            new ChangeSet());
        return ret;
    }

    private Tile tile(int x, int y) { return this.game.getMap().getTile(x, y); }

    private Unit first() { return this.home.getUnitList().get(0); }

    private String order(Order o, Unit u, Tile t, String value) {
        return NativePlay.csOrder(this.tupi, o, this.home, u, t, value,
                                  new ChangeSet());
    }

    private void ok(Order o, Unit u, Tile t, String value) {
        assertNull(order(o, u, t, value));
    }

    private void no(Order o, Unit u, Tile t, String value) {
        assertNotNull(order(o, u, t, value));
    }

    private void turn() {
        this.game.setTurn(this.game.getTurn().next());
        for (Unit u : this.tupi.getUnitSet()) u.setMovesLeft(u.getInitialMovesLeft());
        for (IndianSettlement is : this.tupi.getIndianSettlementList()) {
            ((ServerIndianSettlement)is).csNewTurn(new Random(3),
                new LogBuilder(64), new ChangeSet());
        }
        NativeLife.csTurn(this.tupi, new Random(this.game.getTurn().getNumber()),
                          new ChangeSet());
    }


    /** What goes first is gathered more, but they do not go hungry. */
    public void testFocus() {
        start(8);
        final NativeWork none = this.home.getWork();
        ok(Order.FOCUS, null, null, "FOOD");
        final int food = this.home.getWork().getFoodSurplus();
        ok(Order.FOCUS, null, null, "FURS");
        final NativeWork furs = this.home.getWork();
        assertTrue(food + " > " + furs.getFoodSurplus(),
                   food > furs.getFoodSurplus());
        assertTrue(food >= none.getFoodSurplus());
        assertTrue(furs.getMade(FURS) >= none.getMade(FURS));
        assertTrue(furs.getMade(FURS) > 0);
        assertTrue("Food for all", furs.getFoodSurplus() >= 0);
        ok(Order.FOCUS, null, null, "CROPS");
        assertTrue(this.home.getWork().getMade(COTTON) > furs.getMade(COTTON));
        assertTrue(this.home.getWork().getFoodSurplus() >= 0);
        ok(Order.FOCUS, null, null, "NONE");
        assertEquals(none.getFoodSurplus(), this.home.getWork().getFoodSurplus());
        no(Order.FOCUS, null, null, "GOLD");
        no(Order.FOCUS, null, null, null);
        assertTrue(this.home.getWork().canFocus(Focus.CROPS));
    }

    /** No cotton grows on the prairie of a village without it. */
    public void testCanFocus() {
        start(6, "model.tile.tundra");
        assertFalse(this.home.getWork().canFocus(Focus.CROPS));
        assertFalse(this.home.getWork().canFocus(Focus.FURS));
        assertTrue(this.home.getWork().canFocus(Focus.FOOD));
    }

    /** Everybody can be given a place, and keeps it. */
    public void testFixedWork() {
        start(6);
        final Unit a = first(), b = this.home.getUnitList().get(1);
        Tile free = null;
        for (Tile t : this.home.getTile().getSurroundingTiles(1, 1)) {
            if (NativeWork.canWork(this.home, t)
                && this.home.getWork().getJob(t) == null) free = t;
        }
        final Tile t = (free != null) ? free
            : this.home.getWork().getJobs().get(3).getTile();
        ok(Order.WORK, a, t, null);
        assertSame(a, this.home.getWork().getJob(t).getUnit());
        assertEquals(6, this.home.getWork().getJobs().size());
        for (int i = 0; i < 6; i++) { // In the same order, no tile twice
            final Job j = this.home.getWork().getJobs().get(i);
            assertSame(this.home.getUnitList().get(i), j.getUnit());
            if (j.getTile() != null) {
                assertSame(j, this.home.getWork().getJob(j.getTile()));
            }
        }
        turn();
        assertSame(a, this.home.getWork().getJob(t).getUnit());
        ok(Order.WORK, b, t, null); // Takes the place of the other
        assertSame(b, this.home.getWork().getJob(t).getUnit());
        assertNull(this.home.getFixedWork(a));
        ok(Order.WORK, b, null, null);
        assertNull(this.home.getFixedWork(b));
        no(Order.WORK, a, this.home.getTile(), null);
        no(Order.WORK, a, tile(12, 8), null);
        no(Order.WORK, null, t, null);
        // Lost land is not worked
        ok(Order.WORK, a, t, null);
        t.changeOwnership(this.dutch, null);
        this.home.resetWork();
        assertNull(this.home.getWork().getJob(t));
        assertEquals(6, this.home.getWork().getJobs().size());
    }

    /** Out with a bow, a horse or a musket, and in again. */
    public void testOutAndIn() {
        start(5);
        final Unit u = first();
        no(Order.GO_IN, u, null, null);
        ok(Order.GO_OUT, u, null, null);
        assertSame(this.home.getTile(), u.getLocation());
        assertFalse(u.isOffensiveUnit());
        assertTrue(u.couldMove());
        assertSame(this.home, u.getHomeIndianSettlement());
        no(Order.GO_OUT, u, null, null);
        for (Unit v : this.home.getUnitList()) assertFalse(v.couldMove());
        ok(Order.GO_IN, u, null, null);
        assertSame(this.home, u.getLocation());

        this.home.addGoods(MUSKETS, 50);
        this.home.addGoods(HORSES, 50);
        final int muskets = this.home.getGoodsCount(MUSKETS),
            horses = this.home.getGoodsCount(HORSES);
        int armed = 0;
        for (Role r : spec().getRolesList()) {
            if (!u.roleIsAvailable(r) || !r.isOffensive()) continue;
            armed++;
            ok(Order.GO_OUT, u, null, r.getId());
            assertSame(r, u.getRole());
            assertTrue(u.isOffensiveUnit());
            ok(Order.GO_IN, u, null, null);
            assertFalse(u.isOffensiveUnit());
            assertEquals(muskets, this.home.getGoodsCount(MUSKETS));
            assertEquals(horses, this.home.getGoodsCount(HORSES));
        }
        assertTrue("Bow, horse, musket, both: " + armed, armed >= 4);
        this.home.removeGoods(MUSKETS);
        this.home.removeGoods(HORSES);
        no(Order.GO_OUT, u, null, "model.role.nativeDragoon");
        no(Order.GO_OUT, u, null, "model.role.missionary");
        assertSame(this.home, u.getLocation());
        // The last one stays
        while (this.home.getUnitCount() > 1) ok(Order.GO_OUT, first(), null, null);
        no(Order.GO_OUT, first(), null, null);
    }

    /** Who stands guard stays out, the others go in the next turn. */
    public void testNextTurn() {
        start(6);
        final Unit guard = first();
        ok(Order.GO_OUT, guard, null, null);
        final Unit idle = first();
        ok(Order.GO_OUT, idle, null, null);
        final Unit going = first();
        ok(Order.GO_OUT, going, null, null);
        going.setDestination(tile(12, 8));
        guard.setState(Unit.UnitState.FORTIFYING);
        turn();
        assertSame(this.home.getTile(), guard.getLocation());
        assertSame(this.home.getTile(), going.getLocation());
        assertSame(this.home, idle.getLocation());
    }

    /** Goods for the road, and back in the store. */
    public void testLoad() {
        start(4);
        this.home.addGoods(FURS, 150);
        final Unit u = first();
        no(Order.LOAD, u, null, "model.goods.furs 50");
        ok(Order.GO_OUT, u, null, null);
        ok(Order.LOAD, u, null, "model.goods.furs 100");
        assertEquals(50, this.home.getGoodsCount(FURS));
        assertEquals(100, u.getGoodsCount(FURS));
        no(Order.LOAD, u, null, "model.goods.furs 50"); // Full
        no(Order.LOAD, u, null, "model.goods.furs -5");
        no(Order.LOAD, u, null, "model.goods.furs");
        no(Order.LOAD, u, null, "nothing 5");
        ok(Order.UNLOAD, u, null, null);
        assertEquals(150, this.home.getGoodsCount(FURS));
        ok(Order.LOAD, u, null, "model.goods.furs 20");
        ok(Order.GO_IN, u, null, null);
        assertEquals(150, this.home.getGoodsCount(FURS));
    }

    /** A group founds a settlement; nobody else leaves. */
    public void testSend() {
        start(8);
        final Tile site = tile(10, 8);
        assertTrue(IndianSettlement.canFoundAt(this.tupi, site, null));
        no(Order.SEND, null, site, "1 Yby");
        no(Order.SEND, null, site, "8 Yby");
        no(Order.SEND, null, site, "3");
        no(Order.SEND, null, site, "x Yby");
        no(Order.SEND, null, this.home.getTile(), "3 Yby");
        no(Order.SEND, null, tile(5, 9), "3 Yby");
        no(Order.SEND, null, null, "3 Yby");
        ok(Order.SEND, null, site, "3 Yby Oka");
        assertEquals(5, this.home.getUnitCount());
        for (Unit u : this.home.getTile().getUnitList()) {
            assertTrue(u.isMigrant());
            assertFalse("They go by themselves", u.goingToDestination());
            assertFalse(u.couldMove());
        }
        for (int i = 0; i < 12; i++) turn();
        final IndianSettlement made = site.getIndianSettlement();
        assertNotNull(made);
        assertEquals("Yby Oka", made.getName());
        assertFalse(made.isCapital());
        assertEquals(3, made.getPeople().size());
        assertEquals(2, this.tupi.getIndianSettlementList().size());
    }

    /** All go, and it is the same settlement to the player. */
    public void testMove() {
        start(5);
        this.home.addGoods(FURS, 60);
        final String name = this.home.getName();
        final Tile site = tile(10, 8), old = this.home.getTile();
        no(Order.MOVE, null, old, null);
        ok(Order.MOVE, null, site, null);
        assertNull(old.getSettlement());
        for (int i = 0; i < 12; i++) turn();
        final IndianSettlement made = site.getIndianSettlement();
        assertNotNull(made);
        assertEquals(name, made.getName());
        assertTrue(made.isCapital());
        assertEquals(5, made.getPeople().size());
        assertTrue(made.getGoodsCount(FURS) >= 60);
    }

    /** Somebody walks somewhere and stays there. */
    public void testFound() {
        start(6);
        final Unit u = first();
        ok(Order.GO_OUT, u, null, null);
        this.home.addGoods(FURS, 30);
        ok(Order.LOAD, u, null, "model.goods.furs 30");
        final Tile site = tile(10, 8);
        u.setLocation(site);
        this.tupi.invalidateCanSeeTiles();
        this.tupi.exploreForUnit(u);
        ServerTestHelper.getServer().getInGameController()
            .buildSettlement(this.tupi, u, "Oka");
        final IndianSettlement made = site.getIndianSettlement();
        assertNotNull(made);
        assertSame(made, u.getLocation());
        assertSame(made, u.getHomeIndianSettlement());
        assertEquals(30, made.getGoodsCount(FURS));
        assertFalse(made.isCapital());
        assertEquals(5, this.home.getPeople().size());
        assertSame(this.tupi, tile(10, 9).getOwner());
        assertFalse(IndianSettlement.canFoundAt(this.tupi, tile(12, 8), null));
    }

    /** With a person nobody leaves, and it stays with what fits. */
    public void testNobodyLeaves() {
        start(6);
        for (int i = 0; i < 150; i++) {
            this.home.addGoods(FOOD, 100);
            turn();
        }
        assertEquals(1, this.tupi.getIndianSettlementList().size());
        final int people = this.home.getPeople().size();
        assertEquals("All at home", people, this.home.getUnitCount());
        assertTrue("As many as can work: " + people, people > 10 && people <= 24);
    }

    /** A full settlement says so once, not when there is room. */
    public void testFull() {
        start(4);
        final int[] told = { 0 };
        final java.util.function.Consumer<Integer> pass = n -> {
            this.home.addGoods(FOOD, n);
            ((ServerIndianSettlement)this.home).csNewTurn(new Random(3),
                new LogBuilder(64), new ChangeSet() {
                    @Override
                    public ChangeSet addMessage(Player player,
                        net.sf.freecol.common.model.ModelMessage m) {
                        if ("model.nativePlay.full".equals(m.getId())) {
                            assertSame(tupi, player);
                            told[0]++;
                        }
                        return super.addMessage(player, m);
                    }
                });
        };
        assertTrue(this.home.hasRoomFor(1));
        pass.accept(300);
        assertEquals("Somebody was born", 5, this.home.getPeople().size());
        assertEquals(0, told[0]);
        // Others take all the land around, but for five tiles
        int left = 5;
        for (Tile t : this.home.getTile().getSurroundingTiles(1, 3)) {
            if (t == this.home.getTile()) continue;
            if (this.home == t.getOwningSettlement() && left > 0) {
                left--;
            } else {
                t.changeOwnership(this.dutch, null);
            }
        }
        this.home.removeGoods(FOOD);
        assertFalse(this.home.hasRoomFor(1));
        pass.accept(100);
        assertEquals(0, told[0]);
        for (int i = 0; i < 5; i++) pass.accept(200);
        assertEquals(5, this.home.getPeople().size());
        assertEquals(1, told[0]);
    }

    /** Nomads stay where they are as well. */
    public void testNomadsStay() {
        start(4);
        final IndianSettlement camp = village(this.sioux, 13, 8, 6);
        this.sioux.setAI(false);
        camp.setHunted(NativeLife.HUNTED_OUT * 2);
        for (int i = 0; i < 100; i++) {
            NativeLife.csTurn(this.sioux, new Random(i), new ChangeSet());
        }
        assertFalse(camp.isDisposed());
        this.sioux.setAI(true);
        for (int i = 0; i < 100 && !camp.isDisposed(); i++) {
            NativeLife.csTurn(this.sioux, new Random(i), new ChangeSet());
        }
        assertTrue(camp.isDisposed());
    }

    /** What was told is saved, and others do not hear of it. */
    public void testSaved() throws Exception {
        start(6);
        final Unit u = first();
        final Tile t = this.home.getWork().getJobs().get(2).getTile();
        ok(Order.FOCUS, null, null, "FURS");
        ok(Order.WORK, u, t, null);
        for (Player p : new Player[] { null, this.tupi, this.dutch }) {
            final Game copy;
            try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(
                        (p == null) ? this.game.serialize()
                        : this.game.serialize(p)))) {
                xr.nextTag();
                copy = new Game(null, xr);
            }
            final IndianSettlement is = copy.getFreeColGameObject(
                this.home.getId(), IndianSettlement.class);
            if (p == this.dutch) {
                assertTrue(is == null || is.getWorkFocus() == Focus.NONE);
                continue;
            }
            assertEquals(Focus.FURS, is.getWorkFocus());
            assertEquals(t.getId(), is.getFixedWork(copy.getFreeColGameObject(
                        u.getId(), Unit.class)).getId());
            assertEquals(this.home.getWork().getMade(FURS), is.getWork()
                .getMade(copy.getSpecification().getGoodsType(FURS.getId())));
        }
    }

    /** The missionary goes. */
    public void testExpel() {
        start(4);
        no(Order.EXPEL, null, null, null);
        final Unit m = new ServerUnit(this.game, null, this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        ((ServerIndianSettlement)this.home).csChangeMissionary(m, new ChangeSet());
        ok(Order.EXPEL, null, null, null);
        assertNull(this.home.getMissionary());
        assertTrue(m.isDisposed());
    }
}
