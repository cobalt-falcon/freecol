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

import java.util.Properties;
import java.util.Random;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.EuropeanAIPlayer;
import net.sf.freecol.server.ai.mission.UnitSeekAndDestroyMission;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * A colony without defenders is taken over, or plundered and left to its
 * owner.
 */
public class PlunderTest extends FreeColTestCase {

    private static final GoodsType rum = spec().getGoodsType("model.goods.rum");
    private static final GoodsType cloth = spec().getGoodsType("model.goods.cloth");

    private Game game;
    private ServerPlayer dutch, french;
    private Colony near, far, prize;
    private Unit raider;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        final Map map = getTestMap(spec().getTileType("model.tile.plains"), true);
        game = ServerTestHelper.startServerGame(map);
        dutch = (ServerPlayer)game.getPlayerByNationId("model.nation.dutch");
        french = (ServerPlayer)game.getPlayerByNationId("model.nation.french");
        dutch.setStance(french, Stance.WAR);
        french.setStance(dutch, Stance.WAR);
        far = colony(dutch, 15);
        near = colony(dutch, 9);
        prize = colony(french, 5);
        raider = new ServerUnit(game, game.getMap().getTile(6, 8), dutch,
            spec().getUnitType("model.unit.artillery"));
        assertTrue(raider.getTile().isAdjacent(prize.getTile()));
        french.modifyGold(1000 - french.getGold());
        game.setCurrentPlayer(dutch);
        percent(10);
    }

    @Override
    protected void tearDown() throws Exception {
        percent(10); // The specification is shared
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void percent(int n) {
        final Nation nation = dutch.getNation();
        final Properties p = new Properties();
        p.setProperty("plunderColonies", "" + n);
        nation.applySettings(p, null, nation.getREFNation());
        assertEquals(n, nation.getPlunderColonies());
    }

    private Colony colony(ServerPlayer player, int x) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, 8)).colonyName("C" + x)
            .initialColonists(3).build();
    }

    /** Attack until the colony falls. */
    private void attack() {
        final Random random = new Random(1);
        for (int i = 0; i < 100 && dutch.owns(raider) && french.owns(prize)
                 && !prize.isRecentlyPlundered()
                 && Session.lookup(FallenColonySession.class, raider, prize) == null; i++) {
            if (raider.isDisposed() || raider.isDamaged()
                || !raider.getType().getId().equals("model.unit.artillery")) {
                raider = new ServerUnit(game, game.getMap().getTile(6, 8),
                    dutch, spec().getUnitType("model.unit.artillery"));
            }
            raider.setMovesLeft(raider.getInitialMovesLeft());
            dutch.csCombat(raider, prize.getTile().getDefendingUnit(raider),
                           null, random, new ChangeSet());
        }
    }

    public void testPlunder() {
        final int room = near.getWarehouseCapacity();
        prize.addGoods(rum, 80);
        prize.addGoods(cloth, 60);
        near.addGoods(cloth, room - 10);
        final int gold = dutch.getGold(), people = prize.getUnitCount();
        dutch.csFallenColony(raider, (ServerColony)prize, true, new Random(1), new ChangeSet());

        assertSame("Still theirs", french, prize.getOwner());
        assertEquals(people, prize.getUnitCount());
        assertEquals(game.getMap().getTile(6, 8), raider.getTile());
        assertEquals("Stripped", 0, prize.getLootableGoodsList().size());
        assertEquals("To the nearest", 80, near.getGoodsCount(rum));
        assertEquals("No more than fits", room, near.getGoodsCount(cloth));
        assertEquals("The rest further on", 50, far.getGoodsCount(cloth));
        final int got = dutch.getGold() - gold;
        assertTrue(got > 0);
        assertEquals("Gold changes hands", 1000 - got, french.getGold());

        // The next time there is no gold left, until it has recovered.
        assertTrue(prize.isRecentlyPlundered());
        dutch.csFallenColony(raider, (ServerColony)prize, true, new Random(1), new ChangeSet());
        assertEquals(1000 - got, french.getGold());
        final Turn was = game.getTurn();
        try {
            game.setTurn(new Turn(was.getNumber() + Colony.PLUNDER_RECOVERY));
            assertFalse(prize.isRecentlyPlundered());
        } finally {
            game.setTurn(was);
        }
    }

    public void testNoRoom() {
        for (Colony c : dutch.getColonyList()) {
            c.addGoods(rum, c.getWarehouseCapacity());
        }
        prize.addGoods(rum, 80);
        dutch.csFallenColony(raider, (ServerColony)prize, true, new Random(1), new ChangeSet());
        assertEquals("Left behind", 80, prize.getGoodsCount(rum));
    }

    public void testTakeOver() {
        prize.addGoods(rum, 80);
        dutch.csFallenColony(raider, (ServerColony)prize, false, new Random(1), new ChangeSet());
        assertSame(dutch, prize.getOwner());
        assertEquals("Moved in", prize.getTile(), raider.getTile());
        assertEquals(80, prize.getGoodsCount(rum));
        assertFalse(prize.isRecentlyPlundered());
    }

    public void testNationSetting() {
        assertTrue(dutch.isAI());
        percent(100);
        attack();
        assertSame("Always plunders", french, prize.getOwner());
        assertTrue(prize.isRecentlyPlundered());

        // Nothing to gain there for a plunderer for a while.
        final EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper
            .getServer().getAIMain().getAIPlayer(dutch);
        final AIUnit aiu = ai.getAIMain().getAIUnit(raider);
        assertTrue(ai.isPlunderer());
        assertFalse(ai.isWorthAttack(prize));
        assertEquals("not-worth-attack", UnitSeekAndDestroyMission
            .invalidMissionReason(aiu, prize));

        // Others take what they can get.
        percent(0);
        assertTrue(ai.isWorthAttack(prize));
        final Turn was = game.getTurn();
        try {
            game.setTurn(new Turn(was.getNumber() + Colony.PLUNDER_RECOVERY));
            attack();
        } finally {
            game.setTurn(was);
        }
        assertSame("Never plunders", dutch, prize.getOwner());
    }

    public void testHumanDecides() {
        dutch.setAI(false);
        if (!dutch.isConnected()) return;
        attack();
        final FallenColonySession session
            = Session.lookup(FallenColonySession.class, raider, prize);
        assertNotNull("Waits for an answer", session);
        assertSame(french, prize.getOwner());
        ServerTestHelper.getServer().getInGameController().fallenColony(dutch,
            raider.getId(), prize.getId(), true);
        assertSame(french, prize.getOwner());
        assertTrue(prize.isRecentlyPlundered());
        assertTrue("Answered", session.complete(new ChangeSet()));

        // Without an answer it is taken over, as before.
        Session.completeAll(new ChangeSet());
        new FallenColonySession(raider, prize, new Random(1)).register();
        Session.completeAll(new ChangeSet());
        assertSame(dutch, prize.getOwner());
        assertEquals(prize.getTile(), raider.getTile());
    }

    /** The settings survive a save. */
    public void testSerialization() throws Exception {
        percent(90);
        final String xml = dutch.getNation().serialize();
        assertTrue(xml, xml.contains("plunder-colonies=\"90\""));
        prize.setPlundered();
        assertTrue(prize.serialize().contains("plundered=\""));
    }

    /** Loot won while the others move, can be chosen in the next turn. */
    public void testLootOutlivesTurn() {
        Session.clearAll();
        new LootSession(raider, raider, new java.util.ArrayList<>()).register();
        Session.completeAll(new ChangeSet());
        assertNotNull(Session.lookup(LootSession.class, raider, raider));
        Session.completeAll(new ChangeSet());
        assertNull(Session.lookup(LootSession.class, raider, raider));
    }
}
