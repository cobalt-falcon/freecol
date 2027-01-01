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

import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NativeHire;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.NativeOrderMessage.Order;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.control.InGameController;
import net.sf.freecol.server.model.NativeQuestion.Kind;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/** What others ask of a native nation that a person plays (alpha 11). */
public class NativeQuestionTest extends FreeColTestCase {

    private static final GoodsType FURS = spec().getGoodsType("model.goods.furs");

    private ServerGame game;
    private ServerPlayer dutch, tupi, sioux;
    private IndianSettlement home, other;
    private Colony colony;
    private Unit man;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.mixedForest"), true));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.sioux = getServerPlayer(this.game, "model.nation.sioux");
        for (ServerPlayer p : new ServerPlayer[] { this.dutch, this.sioux }) {
            p.setAI(true);
        }
        this.tupi.setAI(false);
        this.home = village(this.tupi, 5, 8);
        this.other = village(this.sioux, 5, 3);
        this.colony = FreeColTestUtils.getColonyBuilder()
            .player(this.dutch).colonyTile(tile(11, 8)).initialColonists(3).build();
        for (ServerPlayer p : new ServerPlayer[] { this.dutch, this.sioux }) {
            ServerPlayer.makeContact(this.tupi, p);
            this.tupi.setStance(p, Stance.PEACE);
            p.setStance(this.tupi, Stance.PEACE);
        }
        this.home.setContacted(this.dutch);
        this.home.setContacted(this.sioux);
        this.other.setContacted(this.tupi);
        this.game.setCurrentPlayer(this.tupi);
        this.man = this.home.getUnitList().get(0);
        this.man.setLocation(tile(10, 8));
        assertTrue(this.man.getTile().isAdjacent(this.colony.getTile()));
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private IndianSettlement village(Player owner, int x, int y) {
        final IndianSettlement ret
            = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(tile(x, y))
            .initialBravesInCamp(6).build();
        ret.setName(owner.getNation().getSuffix());
        for (Unit u : ret.getUnitList()) u.changeHomeIndianSettlement(ret);
        for (GoodsType gt : spec().getGoodsTypeList()) ret.removeGoods(gt);
        return ret;
    }

    private Tile tile(int x, int y) { return this.game.getMap().getTile(x, y); }

    private InGameController igc() { return ServerTestHelper.getInGameController(); }

    private boolean answer(ServerPlayer asker, Kind kind,
                           net.sf.freecol.common.model.FreeColGameObject about,
                           boolean yes) {
        return NativeQuestion.csAnswer(this.tupi, asker, kind, about, yes,
                                       new ChangeSet());
    }

    /** The next turn comes, which is when open questions are closed. */
    private void turn() {
        Session.completeAll(new ChangeSet());
        this.game.setTurn(this.game.getTurn().next());
    }

    /** Land is only sold when we say so, and nobody nags. */
    public void testLand() {
        final Tile land = tile(6, 8), more = tile(4, 8);
        assertSame(this.tupi, land.getOwner());
        this.dutch.setGold(500);
        this.tupi.setGold(0);
        igc().askForLand(this.dutch, land, this.colony, 100);
        assertSame("Nothing yet", this.tupi, land.getOwner());
        assertTrue(NativeQuestion.mustWait(this.dutch, this.tupi, Kind.LAND, land));
        igc().askForLand(this.dutch, more, this.colony, 100);
        assertFalse("One question a turn",
                    answer(this.dutch, Kind.LAND, more, true));
        assertTrue(NativeQuestion.mustWait(this.dutch, this.tupi, Kind.LAND, more));

        assertTrue(answer(this.dutch, Kind.LAND, land, true));
        assertSame(this.dutch, land.getOwner());
        assertEquals(400, this.dutch.getGold());
        assertEquals(100, this.tupi.getGold());
        assertFalse("Once", answer(this.dutch, Kind.LAND, land, true));

        turn();
        igc().askForLand(this.dutch, more, this.colony, 100);
        assertTrue(answer(this.dutch, Kind.LAND, more, false));
        assertSame(this.tupi, more.getOwner());
        assertEquals(400, this.dutch.getGold());
        assertTrue(NativeQuestion.isRefused(this.dutch, Kind.LAND, more));
        assertFalse("Knows it", NativeQuestion.mustWait(this.dutch, this.tupi,
                Kind.LAND, more));
        turn();
        igc().askForLand(this.dutch, more, this.colony, 100);
        assertFalse(answer(this.dutch, Kind.LAND, more, true));
        for (int i = 0; i < NativeQuestion.REFUSED; i++) turn();
        assertFalse(NativeQuestion.isRefused(this.dutch, Kind.LAND, more));
    }

    /** Too poor by the time we agree. */
    public void testLandNoMoney() {
        this.dutch.setGold(100);
        igc().askForLand(this.dutch, tile(6, 8), this.colony, 100);
        this.dutch.setGold(50);
        assertTrue(answer(this.dutch, Kind.LAND, tile(6, 8), true));
        assertSame(this.tupi, tile(6, 8).getOwner());
        assertEquals(50, this.dutch.getGold());
    }

    /** There is a turn to answer, then it is a no. */
    public void testNoAnswer() {
        this.dutch.setGold(100);
        igc().askForLand(this.dutch, tile(6, 8), this.colony, 100);
        Session.completeAll(new ChangeSet());
        assertTrue(NativeQuestion.mustWait(this.dutch, this.tupi, Kind.LAND, tile(6, 8)));
        Session.completeAll(new ChangeSet());
        assertFalse(answer(this.dutch, Kind.LAND, tile(6, 8), true));
        assertTrue(NativeQuestion.isRefused(this.dutch, Kind.LAND, tile(6, 8)));
        assertSame(this.tupi, tile(6, 8).getOwner());
    }

    /** A missionary waits at the gate, and is never harmed. */
    public void testMission() {
        final ServerUnit priest = new ServerUnit(this.game, tile(6, 8), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        this.home.setAlarm(this.dutch, new Tension(800));
        igc().establishMission(this.dutch, priest, this.home);
        assertFalse(this.home.hasMissionary());
        assertTrue(answer(this.dutch, Kind.MISSION, this.home, false));
        assertFalse(this.home.hasMissionary());
        assertFalse(priest.isDisposed());
        for (int i = 0; i <= NativeQuestion.REFUSED; i++) turn();
        igc().establishMission(this.dutch, priest, this.home);
        assertTrue(answer(this.dutch, Kind.MISSION, this.home, true));
        assertSame(priest, this.home.getMissionary());

        // Gone when we say yes
        turn();
        final ServerUnit second = new ServerUnit(this.game, tile(5, 4), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        igc().establishMission(this.dutch, second, this.home);
        second.setLocation(tile(9, 8));
        assertTrue(answer(this.dutch, Kind.MISSION, this.home, true));
        assertSame(priest, this.home.getMissionary());
    }

    /** A warrior goes when we want it, for the pay. */
    public void testWarrior() {
        final ServerUnit asker = new ServerUnit(this.game, tile(6, 8), this.dutch,
            spec().getUnitType("model.unit.freeColonist"));
        final Side pay = new Side();
        pay.setGold(80);
        this.dutch.setGold(100);
        this.tupi.setGold(0);
        final int home = this.home.getUnitCount();
        igc().askForWarrior(this.dutch, asker, this.home, NativeHire.Kind.WARRIOR, 80, pay);
        assertEquals(home, this.home.getUnitCount());
        assertEquals(100, this.dutch.getGold());
        assertTrue(answer(this.dutch, Kind.WARRIOR, this.home, true));
        assertEquals(home - 1, this.home.getUnitCount());
        assertEquals(20, this.dutch.getGold());
        assertEquals(80, this.tupi.getGold());
        assertEquals(2, tile(6, 8).getUnitCount());
    }

    /** Another person demands something of us. */
    public void testTribute() {
        this.sioux.setAI(false);
        this.home.addGoods(FURS, 100);
        final Unit warrior = this.other.getUnitList().get(0);
        warrior.setLocation(tile(6, 8));
        warrior.changeRole(spec().getRole("model.role.nativeWarrior"), 1);
        igc().nativeOrder(this.sioux, Order.DEMAND, null, warrior,
                          this.home.getTile(), "GOODS");
        assertEquals(100, this.home.getGoodsCount(FURS));
        assertEquals(0, warrior.getMovesLeft());
        assertTrue(answer(this.sioux, Kind.TRIBUTE, this.home, true));
        final int paid = warrior.getGoodsCount(FURS);
        assertTrue("" + paid, paid > 0);
        assertEquals(100 - paid, this.home.getGoodsCount(FURS));
    }

    /** Somebody pays us to attack others. */
    public void testPaidWar() {
        final ServerUnit priest = new ServerUnit(this.game, tile(6, 8), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        this.dutch.setGold(1000);
        this.tupi.setGold(0);
        igc().incite(this.dutch, priest, this.home, this.sioux, 300);
        assertFalse(this.tupi.atWarWith(this.sioux));
        assertTrue(answer(this.dutch, Kind.WAR, this.sioux, true));
        assertTrue(this.tupi.atWarWith(this.sioux));
        assertEquals(700, this.dutch.getGold());
        assertEquals(300, this.tupi.getGold());
    }

    /** Other tribes propose something, and we do. */
    public void testTreaties() {
        assertFalse("We have to say so", NativeRivalry.propose(this.sioux,
                this.tupi, NativeRivalry.Pact.BORDER));
        assertFalse(this.tupi.hasBorderAgreement(this.sioux));
        assertTrue(answer(this.sioux, Kind.TREATY, this.tupi, true));
        assertTrue(this.tupi.hasBorderAgreement(this.sioux));
        turn();
        NativeRivalry.propose(this.sioux, this.tupi, NativeRivalry.Pact.FRIENDSHIP);
        assertTrue(answer(this.sioux, Kind.TREATY, this.tupi, false));
        assertEquals(Stance.PEACE, this.tupi.getStance(this.sioux));

        final ChangeSet cs = new ChangeSet();
        assertNull(NativePlay.csTreaty(this.tupi, "WAR " + this.sioux.getId(),
                                       new Random(1), cs));
        assertTrue(this.sioux.atWarWith(this.tupi));
        assertNotNull("Already", NativePlay.csTreaty(this.tupi, "WAR "
                + this.sioux.getId(), new Random(1), cs));
        assertNotNull("At war", NativePlay.csTreaty(this.tupi, "FRIENDSHIP "
                + this.sioux.getId(), new Random(1), cs));
        assertNotNull("Not natives", NativePlay.csTreaty(this.tupi, "PEACE "
                + this.dutch.getId(), new Random(1), cs));
        assertNotNull(NativePlay.csTreaty(this.tupi, "PEACE", new Random(1), cs));
        assertNotNull(NativePlay.csTreaty(this.tupi, null, new Random(1), cs));
        assertNull(NativePlay.csTreaty(this.tupi, "PEACE " + this.sioux.getId(),
                                       new Random(1), cs));
    }

    /** A friend asks for help, and we ask a friend. */
    public void testHelp() {
        for (ServerPlayer p : new ServerPlayer[] { this.tupi, this.sioux }) {
            p.setStance((p == this.tupi) ? this.sioux : this.tupi, Stance.ALLIANCE);
        }
        if (!this.sioux.hasContacted(this.dutch)) {
            ServerPlayer.makeContact(this.sioux, this.dutch);
        }
        this.sioux.setStance(this.dutch, Stance.WAR);
        this.dutch.setStance(this.sioux, Stance.WAR);
        NativeRivalry.csAskFriend(this.sioux, this.tupi, this.dutch,
                                  new Random(1), new ChangeSet());
        assertFalse(this.tupi.atWarWith(this.dutch));
        assertTrue(answer(this.sioux, Kind.HELP, this.dutch, true));
        assertTrue(this.tupi.atWarWith(this.dutch));

        this.sioux.setStance(this.dutch, Stance.PEACE);
        this.dutch.setStance(this.sioux, Stance.PEACE);
        final String ask = "HELP " + this.sioux.getId() + " " + this.dutch.getId();
        assertTrue(NativePlay.canAskHelp(this.tupi));
        assertNull(NativePlay.csTreaty(this.tupi, ask, new Random(1), new ChangeSet()));
        assertFalse(NativePlay.canAskHelp(this.tupi));
    }

    /** A computer nation gets no questions. */
    public void testComputer() {
        this.tupi.setAI(true);
        assertFalse(NativeQuestion.mustWait(this.dutch, this.tupi, Kind.LAND, tile(6, 8)));
        final ServerUnit priest = new ServerUnit(this.game, tile(6, 8), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        this.home.setAlarm(this.dutch, new Tension(0));
        igc().establishMission(this.dutch, priest, this.home);
        assertFalse(answer(this.dutch, Kind.MISSION, this.home, true));
    }

    /** The game goes on for us when one European country is left. */
    public void testNoWinner() {
        for (Player p : this.game.getLiveEuropeanPlayerList()) {
            if (p != this.dutch) ((ServerPlayer)p).setDead(true);
        }
        assertNull(this.game.checkForWinner());
        assertTrue(NativePlay.getScore(this.tupi) > 0);
    }
}
