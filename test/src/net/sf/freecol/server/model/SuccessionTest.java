/**
 *  Copyright (C) 2002-2021  The FreeCol Team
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

import java.util.List;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;
import net.sf.freecol.util.test.FreeColTestUtils;


/**
 * The War of Spanish Succession is between the European powers: all
 * colonial states of the weakest mother country go to the strongest, or
 * none of them.
 */
public class SuccessionTest extends FreeColTestCase {

    private ServerGame game;
    private ServerPlayer dutch, dutch2, french, english;
    private Colony first, second, winner;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        game = (ServerGame)ServerTestHelper.startServerGame(getTestMap(true));
        dutch = getServerPlayer(game, "model.nation.dutch");
        french = getServerPlayer(game, "model.nation.french");
        english = getServerPlayer(game, "model.nation.english");
        first = colony(dutch, 3, 3);
        second = colony(dutch, 8, 3);
        winner = colony(french, 3, 10);
        dutch2 = ServerTestHelper.getServer().getInGameController()
            .debugCreateColonialState((ServerColony)second);
        assertSame(dutch.getMotherCountry(), dutch2.getMotherCountry());
        assertEquals(dutch2, second.getOwner());
        game.setTurn(new Turn(Turn.yearToTurn(1700)));
        for (Player p : game.getLiveEuropeanPlayerList()) {
            p.setAI(true);
            p.setScore(500);
        }
        // Each Dutch state counts for more than the English one.
        french.setScore(1000);
        dutch.setScore(60);
        dutch2.setScore(60);
        english.setScore(100);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(Player player, int x, int y) {
        return new FreeColTestUtils().getColonyBuilder().player(player)
            .colonyTile(game.getMap().getTile(x, y)).colonyName("C" + x + "-" + y)
            .initialColonists(3).build();
    }

    /** Let the French want independence, which sets it off. */
    private void rebellious(Colony colony) {
        colony.addLiberty(20000);
        colony.updateSoL();
        assertTrue(colony.getOwner().getSoL() > 50);
    }

    private void turn() {
        game.csNewTurn(new java.util.Random(1), new LogBuilder(256), new ChangeSet());
    }

    /** The war breaks out if it can, and lasts its turns. */
    private List<?> settle() throws Exception {
        final List<?> losers = check(new ChangeSet());
        if (!losers.isEmpty() || game.getSpanishSuccessionTurn() < 0) return losers;
        game.setTurn(new Turn(game.getSpanishSuccessionTurn()));
        return check(new ChangeSet());
    }

    /** Only the succession, as a turn may change the scores. */
    private List<?> check(ChangeSet cs) throws Exception {
        final java.lang.reflect.Method m = ServerGame.class.getDeclaredMethod(
            "csSpanishSuccession", ChangeSet.class, LogBuilder.class,
            net.sf.freecol.common.model.Event.class);
        m.setAccessible(true);
        return (List<?>)m.invoke(game, cs, new LogBuilder(256),
            spec().getEvent("model.event.spanishSuccession"));
    }

    public void testNotYet() throws Exception {
        assertTrue("Nobody wants independence", settle().isEmpty());
        rebellious(winner);
        game.setTurn(new Turn(Turn.yearToTurn(1550)));
        assertTrue("Too early", settle().isEmpty());
        assertFalse(game.getSpanishSuccession());
    }

    /** All players hear of it some turns before anything is ceded. */
    public void testWarning() throws Exception {
        english.setAI(false);
        rebellious(winner);
        final int start = game.getTurn().getNumber();
        final ChangeSet cs = new ChangeSet();
        assertTrue(check(cs).isEmpty());
        final int end = game.getSpanishSuccessionTurn();
        assertEquals(start + ServerGame.SPANISH_SUCCESSION_WARNING, end);
        assertTrue("The human player is warned", warns(cs, english));
        assertFalse(game.getSpanishSuccession());

        // It is saved, and warns only once
        try (net.sf.freecol.common.io.FreeColXMLReader xr
                = new net.sf.freecol.common.io.FreeColXMLReader(
                    new java.io.StringReader(game.serialize()))) {
            xr.nextTag();
            assertEquals(end, new Game(null, xr).getSpanishSuccessionTurn());
        }
        for (int t = start + 1; t < end; t++) {
            game.setTurn(new Turn(t));
            final ChangeSet quiet = new ChangeSet();
            assertTrue(check(quiet).isEmpty());
            assertFalse(warns(quiet, english));
        }

        // Who cedes depends on the scores at the end
        dutch.setScore(700);
        game.setTurn(new Turn(end));
        final ChangeSet peace = new ChangeSet();
        final List<?> losers = check(peace);
        assertFalse(losers.isEmpty());
        assertFalse(losers.contains(dutch));
        assertFalse(losers.contains(english));
        assertFalse(warns(peace, english));
    }

    /** Does the player get the warning with these changes? */
    private boolean warns(ChangeSet cs, Player player) throws Exception {
        final net.sf.freecol.common.networking.Message m = cs.build(player);
        if (m == null) return false;
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
                = new net.sf.freecol.common.io.FreeColXMLWriter(sw)) {
            m.toXML(xw);
        }
        return sw.toString().contains("model.game.spanishSuccessionWarning");
    }

    /** The states of a power count together. */
    public void testSum() throws Exception {
        rebellious(winner);
        // Dutch 120, English 100
        assertEquals(List.of(english), settle());
        assertTrue(game.getSpanishSuccession());
        assertFalse(dutch.isDead());
        assertFalse(dutch2.isDead());
        assertEquals(dutch, first.getOwner());
        assertEquals(dutch2, second.getOwner());
    }

    /** All states of the weakest power go, with all they have. */
    public void testAllStates() throws Exception {
        rebellious(winner);
        english.setScore(500);
        final Tile fortTile = game.getMap().getTile(12, 10);
        final Fort fort = dutch2.csBuildFort(fortTile, new java.util.Random(1),
                                             new ChangeSet());
        final Tile loose = game.getMap().getTile(15, 5);
        loose.changeOwnership(dutch, null);
        final Unit abroad = new ServerUnit(game, dutch2.getEurope(), dutch2,
            spec().getUnitType("model.unit.freeColonist"));

        final List<?> losers = settle();
        assertEquals(2, losers.size());
        assertTrue(losers.contains(dutch) && losers.contains(dutch2));
        for (ServerPlayer p : List.of(dutch, dutch2)) {
            assertTrue(p.isDead());
            assertEquals(0, p.getUnitCount());
            assertFalse(p.hasSettlements());
        }
        assertEquals(french, first.getOwner());
        assertEquals(french, second.getOwner());
        assertEquals(french, fort.getOwner());
        assertEquals(french, fortTile.getOwner());
        assertEquals(french, loose.getOwner());
        assertEquals(french, abroad.getOwner());
        assertEquals(french.getEurope(), abroad.getLocation());
        assertFalse(french.isDead());
        assertFalse(english.isDead());
        turn(); // Goes on, and happens only once
        assertFalse(english.isDead());
    }

    /** The strong power counts together too; its largest state receives. */
    public void testWinner() throws Exception {
        rebellious(winner);
        dutch.setScore(700);
        dutch2.setScore(600);
        final Colony prize = colony(english, 13, 10);
        assertEquals(List.of(english), settle());
        assertEquals("1300 Dutch against 1000 French", dutch, prize.getOwner());
        assertFalse(french.isDead());
        assertFalse(dutch2.isDead());
    }

    /** What is independent is no party to it. */
    public void testIndependent() throws Exception {
        rebellious(winner);
        english.changePlayerType(PlayerType.INDEPENDENT);
        english.setScore(1);
        dutch2.changePlayerType(PlayerType.INDEPENDENT);
        assertEquals("Only the part that is still Dutch",
            List.of(dutch), settle());
        assertFalse(english.isDead());
        assertFalse(dutch2.isDead());
        assertEquals(french, first.getOwner());
        assertEquals(dutch2, second.getOwner());
    }

    /** A power with a human player, or a rebellion, keeps everything. */
    public void testWholeOrNothing() throws Exception {
        rebellious(winner);
        dutch.setScore(1);
        dutch2.setScore(1);
        dutch2.setAI(false);
        assertEquals(List.of(english), settle());
        assertFalse(dutch.isDead());

        game.setSpanishSuccession(false);
        dutch2.setAI(true);
        rebellious(second);
        final List<?> losers = settle();
        assertFalse(losers.contains(dutch));
        assertFalse(losers.contains(dutch2));
    }
}
