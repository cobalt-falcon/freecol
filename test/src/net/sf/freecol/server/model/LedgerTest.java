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

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.FoundingFather;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Ledger.Figure;
import net.sf.freecol.common.model.Ledger.Kind;
import net.sf.freecol.common.model.Ledger.Town;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.LedgerMessage;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** What is written down of a game, and who may see it (alpha 12). */
public class LedgerTest extends FreeColTestCase {

    private static final GoodsType FURS = spec().getGoodsType("model.goods.furs");

    private ServerGame game;
    private ServerPlayer dutch, french, tupi;
    private LedgerKeeper keeper;
    private Colony colony;
    private IndianSettlement village;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        debug(false);
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap());
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.french = getServerPlayer(this.game, "model.nation.french");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.keeper = this.game.getLedgers();
        // Nobody knows the map, or each other
        this.game.getMap().forEachTile(t -> {
                for (Player p : this.game.getLivePlayerList()) t.setExplored(p, false);
            });
        this.dutch.setAI(false);
        this.french.setAI(true);
        this.colony = getStandardColony(3, 3, 3);
        see(this.dutch, this.colony.getTile());
        this.village = new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(this.tupi).settlementTile(tile(12, 10))
            .initialBravesInCamp(4).build();
        this.village.setName("Olinda");
        this.game.setCurrentPlayer(this.dutch);
    }

    @Override
    protected void tearDown() throws Exception {
        debug(false);
        spec().setBoolean(GameOptions.VICTORY_DEFEAT_REF, true);
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Tile tile(int x, int y) { return this.game.getMap().getTile(x, y); }

    private int place(Tile t) { return t.getY() * this.game.getMap().getWidth() + t.getX(); }

    /** See a tile now. */
    private void see(ServerPlayer p, Tile... tiles) {
        for (Tile t : tiles) {
            t.setExplored(p, true);
            t.updateIndianSettlement(p);
            t.cacheUnseen(p);
        }
    }

    private void next() {
        this.game.setTurn(this.game.getTurn().next());
        this.keeper.record(this.game);
    }

    private void meet(ServerPlayer a, ServerPlayer b) { Player.makeContact(a, b); }

    private Ledger now(ServerPlayer p) { return this.keeper.getLedger(this.game, p); }

    /** Debug mode, which the game itself never switches off again. */
    private static void debug(boolean on) throws Exception {
        final java.lang.reflect.Field f = FreeColDebugger.class.getDeclaredField("debugMode");
        f.setAccessible(true);
        f.setInt(null, (on) ? 1 << FreeColDebugger.DebugMode.MENUS.ordinal() : 0);
    }

    private String n(Ledger l, Player p) { return Integer.toString(l.indexOf(p)); }

    private int[] figures(Ledger l, Player p) {
        return Ledger.numbers(l.getState(Kind.FIGURES).get(n(l, p)));
    }

    private String stance(Ledger l, Player a, Player b) {
        return l.getState(Kind.STANCES).get(Ledger.pair(l.indexOf(a), l.indexOf(b)));
    }

    /** All that is in a ledger, to compare. */
    private static String text(Ledger l) {
        final StringBuilder sb = new StringBuilder();
        sb.append(l.getWidth()).append('x').append(l.getHeight()).append(l.getPlayers());
        for (Ledger.Page p : l.getPages()) {
            sb.append("\n").append(p.turn).append(new TreeMap<>(p.getLand()));
            for (Kind k : Kind.values()) sb.append(new TreeMap<>(p.get(k)));
        }
        return sb.toString();
    }


    public void testOwnCountry() {
        next();
        Ledger l = now(this.dutch);
        assertEquals(l.indexOf(this.dutch), l.getLand(place(this.colony.getTile())));
        Town t = Town.of(l.getState(Kind.TOWNS).get(this.colony.getId()));
        assertEquals(this.colony.getName(), t.name);
        assertEquals(l.indexOf(this.dutch), t.owner);
        assertEquals(3, t.people);
        assertEquals(3, t.x);
        final int[] f = figures(l, this.dutch);
        assertEquals(1, f[Figure.SETTLEMENTS.ordinal()]);
        assertEquals(this.dutch.getUnitCount(), f[Figure.UNITS.ordinal()]);
        assertEquals(this.dutch.getGold(), f[Figure.GOLD.ordinal()]);
        assertEquals(this.dutch.getScore(), f[Figure.SCORE.ordinal()]);

        // A change is a new line, and the old one stays
        final int turn = this.game.getTurn().getNumber(), gold = this.dutch.getGold();
        this.dutch.modifyGold(77);
        this.colony.setName("Nieuw; 100% = Dorp, aan zee");
        this.dutch.modifyIncomeAfterTaxes(FURS, 250);
        next();
        l = now(this.dutch);
        assertEquals(gold + 77, figures(l, this.dutch)[Figure.GOLD.ordinal()]);
        assertEquals("Nieuw; 100% = Dorp, aan zee",
            Town.of(l.getState(Kind.TOWNS).get(this.colony.getId())).name);
        assertEquals(250, Ledger.numbers(l.getState(Kind.GOODS).get(FURS.getId()))[1]);
        int before = -1;
        for (Ledger.Page p : l.getPages()) {
            String s = p.get(Kind.FIGURES).get(n(l, this.dutch));
            if (p.turn <= turn && s != null) before = Ledger.numbers(s)[Figure.GOLD.ordinal()];
        }
        assertEquals(gold, before);
    }

    public void testOnlyChanges() {
        next();
        final int pages = now(this.dutch).getPages().size();
        next();
        next();
        assertEquals("nothing changed, nothing written", pages,
            now(this.dutch).getPages().size());
    }

    public void testMapAsSeen() {
        final Tile there = this.village.getTile();
        next();
        Ledger l = now(this.dutch);
        assertEquals("never seen", Ledger.UNKNOWN, l.getLand(place(there)));
        assertNull(l.getState(Kind.TOWNS).get(this.village.getId()));

        see(this.dutch, there);
        next();
        l = now(this.dutch);
        assertEquals(l.indexOf(this.tupi), l.getLand(place(there)));
        Town t = Town.of(l.getState(Kind.TOWNS).get(this.village.getId()));
        assertEquals("how many live there is not told", Ledger.NOT_KNOWN, t.people);

        // It is gone, but he was not there
        see(this.dutch, there);
        this.village.exciseSettlement();
        there.changeOwnership(null, null);
        next();
        l = now(this.dutch);
        if (there.getKnownSettlement(this.dutch) != null) {
            assertNotNull("he does not know", l.getState(Kind.TOWNS).get(this.village.getId()));
        }
        see(this.dutch, there);
        next();
        l = now(this.dutch);
        assertNull("now he does", l.getState(Kind.TOWNS).get(this.village.getId()));
        assertEquals(Ledger.NOBODY, l.getLand(place(there)));
    }

    public void testFiguresOfOthers() {
        next();
        Ledger l = now(this.dutch);
        assertNull("not met", figures(l, this.french));
        assertNull("not met", figures(l, this.tupi));

        meet(this.dutch, this.french);
        meet(this.dutch, this.tupi);
        this.french.modifyGold(500);
        next();
        final int turn = this.game.getTurn().getNumber();
        l = now(this.dutch);
        int[] f = figures(l, this.french);
        assertEquals(this.french.getGold(), f[Figure.GOLD.ordinal()]);
        for (Figure x : List.of(Figure.PEOPLE, Figure.SCORE, Figure.TAX)) {
            assertEquals(x.toString(), Ledger.NOT_KNOWN, f[x.ordinal()]);
        }
        f = figures(l, this.tupi);
        assertEquals(1, f[Figure.SETTLEMENTS.ordinal()]);
        for (Figure x : Figure.values()) {
            if (x != Figure.SETTLEMENTS) assertEquals(x.toString(), Ledger.NOT_KNOWN, f[x.ordinal()]);
        }
        for (Ledger.Page p : l.getPages()) {
            if (p.turn < turn) {
                assertNull("not from before", p.get(Kind.FIGURES).get(n(l, this.french)));
            }
        }
    }

    public void testTreaties() {
        meet(this.french, this.tupi);
        next();
        assertNull(stance(now(this.dutch), this.french, this.tupi));

        final ServerPlayer english = getServerPlayer(this.game, "model.nation.english");
        meet(this.french, english);
        meet(this.dutch, this.french);
        next();
        assertNull("one of them is a stranger", stance(now(this.dutch), this.french, english));
        meet(this.dutch, english);
        next();
        assertEquals(Stance.PEACE.name(), stance(now(this.dutch), this.dutch, english));
        assertEquals("the adviser does not know", Ledger.HIDDEN,
            stance(now(this.dutch), this.french, english));

        this.french.setStance(english, Stance.WAR);
        english.setStance(this.french, Stance.WAR);
        next();
        assertEquals("a war is no secret", Stance.WAR.name(),
            stance(now(this.dutch), this.french, english));

        this.french.setStance(english, Stance.ALLIANCE);
        english.setStance(this.french, Stance.ALLIANCE);
        next();
        assertEquals(Ledger.HIDDEN, stance(now(this.dutch), this.french, english));
        final int before = this.game.getTurn().getNumber();
        this.dutch.addAbility(new net.sf.freecol.common.model.Ability(
            net.sf.freecol.common.model.Ability.BETTER_FOREIGN_AFFAIRS_REPORT, null, true));
        next();
        final Ledger l = now(this.dutch);
        assertEquals("Jan de Witt", Stance.ALLIANCE.name(), stance(l, this.french, english));
        for (Ledger.Page p : l.getPages()) {
            if (p.turn > before) continue;
            final String s = p.get(Kind.STANCES).get(Ledger.pair(l.indexOf(this.french), l.indexOf(english)));
            assertFalse("not what he did not know then", Stance.ALLIANCE.name().equals(s));
        }
    }

    /** Two people in one game: each gets his own. */
    public void testTwoPeople() {
        this.french.setAI(false);
        see(this.french, this.village.getTile());
        this.dutch.modifyIncomeAfterTaxes(FURS, 99);
        meet(this.dutch, this.french);
        next();
        final Ledger d = now(this.dutch), f = now(this.french);
        assertNull(d.getState(Kind.TOWNS).get(this.village.getId()));
        assertNotNull(f.getState(Kind.TOWNS).get(this.village.getId()));
        assertNull("the village of the other", f.getState(Kind.TOWNS).get(this.colony.getId()));
        assertEquals(Ledger.UNKNOWN, f.getLand(place(this.colony.getTile())));
        assertEquals(99, Ledger.numbers(d.getState(Kind.GOODS).get(FURS.getId()))[1]);
        assertEquals(0, Ledger.numbers(f.getState(Kind.GOODS).get(FURS.getId()))[1]);
        assertNull(f.getTerrain());
        assertTrue("nothing is kept of a computer player",
            now(getServerPlayer(this.game, "model.nation.english")).getState(Kind.TOWNS).isEmpty());
    }

    public void testAfterTheEnd() throws Exception {
        next();
        assertFalse(LedgerKeeper.isOver(this.game, this.dutch));
        debug(true);
        Ledger l = now(this.dutch);
        assertNotNull("debug mode", l.getState(Kind.TOWNS).get(this.village.getId()));
        assertNotNull(l.getTerrain());
        assertEquals(l.getWidth() * l.getHeight(), l.getTerrain().split(",", -1).length);
        debug(false);
        assertNull(now(this.dutch).getState(Kind.TOWNS).get(this.village.getId()));

        // Won
        this.dutch.changePlayerType(Player.PlayerType.INDEPENDENT);
        assertEquals(this.dutch, this.game.checkForWinner());
        l = now(this.dutch);
        assertEquals(l.indexOf(this.tupi), l.getLand(place(this.village.getTile())));
        assertEquals(this.village.getPeople().size(),
            Town.of(l.getState(Kind.TOWNS).get(this.village.getId())).people);
        assertEquals(this.tupi.getScore(), figures(l, this.tupi)[Figure.SCORE.ordinal()]);
        assertNotNull("his own trade is there too", l.getState(Kind.GOODS).get(FURS.getId()));
        assertFalse("the other goes on", LedgerKeeper.isOver(this.game, this.french));

        // And plays on
        ServerTestHelper.getInGameController().continuePlaying(this.dutch);
        assertNull(now(this.dutch).getState(Kind.TOWNS).get(this.village.getId()));
        spec().setBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS, true);

        // And retires
        this.dutch.modifyGold(11);
        final int gold = this.dutch.getGold();
        this.keeper.record(this.game); // As InGameController.retire, but without the high scores
        this.dutch.csWithdraw(new ChangeSet(), null, null);
        assertEquals("as it was when he left", gold,
            figures(now(this.dutch), this.dutch)[Figure.GOLD.ordinal()]);
        assertTrue(LedgerKeeper.isOver(this.game, this.dutch));
        assertNotNull(now(this.dutch).getState(Kind.TOWNS).get(this.village.getId()));
    }

    public void testEndOfANation() {
        meet(this.dutch, this.tupi);
        see(this.dutch, this.village.getTile());
        next();
        assertNotNull(figures(now(this.dutch), this.tupi));
        this.tupi.csWithdraw(new ChangeSet(), null, null);
        next();
        final Ledger l = now(this.dutch);
        assertNull(figures(l, this.tupi));
        assertNull(stance(l, this.dutch, this.tupi));
        assertTrue("but it was there", l.getPages().stream().anyMatch(p ->
                !p.get(Kind.FIGURES).getOrDefault(n(l, this.tupi), "").isEmpty()));
    }

    public void testSplitState() {
        final Colony b = getStandardColony(2, 9, 4);
        see(this.dutch, b.getTile());
        next();
        final int countries = now(this.dutch).getPlayers().size();
        final net.sf.freecol.common.model.heraldry.NationalIdentity id
            = this.dutch.getNationalIdentity();
        final ServerPlayer state = ServerTestHelper.getInGameController()
            .splitColonialState(this.dutch, List.of(b), List.of(), id,
                net.sf.freecol.common.model.heraldry.NationalIdentity
                    .proposeSibling(this.dutch, id));
        next();
        final Ledger l = now(this.dutch);
        assertEquals(countries + 1, l.getPlayers().size());
        assertEquals(1, figures(l, state)[Figure.SETTLEMENTS.ordinal()]);
        assertEquals(1, figures(l, this.dutch)[Figure.SETTLEMENTS.ordinal()]);
        assertEquals(l.indexOf(state), Town.of(l.getState(Kind.TOWNS).get(b.getId())).owner);
    }

    public void testSaveAndLoad() throws Exception {
        meet(this.dutch, this.french);
        see(this.dutch, this.village.getTile());
        this.colony.setName("Fort; \"100%\" = <Oranje>, & zo");
        next();
        this.dutch.modifyGold(5);
        next();
        final String dutchText = text(now(this.dutch));
        final File file = File.createTempFile("ledger", ".fsg");
        try {
            ServerTestHelper.getServer().saveGame(file, null, null);
            final ServerGame back = FreeColServer.readGame(
                new FreeColSavegameFile(file), spec(), null);
            final ServerPlayer d = getServerPlayer(back, "model.nation.dutch");
            assertEquals(dutchText, text(back.getLedgers().getLedger(back, d)));
            // And it goes on
            back.setTurn(back.getTurn().next());
            d.modifyGold(1000);
            back.getLedgers().record(back);
            final Ledger l = back.getLedgers().getLedger(back, d);
            assertEquals(d.getGold(), figures(l, d)[Figure.GOLD.ordinal()]);
            assertEquals(back.getTurn().getNumber(), l.getLastTurn());
        } finally {
            file.delete();
        }
    }

    /** What is sent is not more than what is in the ledger. */
    public void testMessage() throws Exception {
        next();
        final Ledger l = now(this.dutch);
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (net.sf.freecol.common.io.FreeColXMLWriter xw
                = new net.sf.freecol.common.io.FreeColXMLWriter(sw,
                    net.sf.freecol.common.io.FreeColXMLWriter.WriteScope.toClient(this.dutch), false)) {
            new LedgerMessage(l).toXML(xw);
        }
        final String xml = sw.toString();
        try (net.sf.freecol.common.io.FreeColXMLReader xr
                = new net.sf.freecol.common.io.FreeColXMLReader(new java.io.StringReader(xml))) {
            xr.nextTag();
            final java.lang.reflect.Method m = net.sf.freecol.common.networking.Message.class
                .getDeclaredMethod("getChild", int.class, Class.class);
            m.setAccessible(true);
            assertEquals(text(l), text((Ledger)m.invoke(new LedgerMessage(this.game, xr), 0, Ledger.class)));
        }
        assertFalse(xml.contains(this.village.getId()));
        // A whole game never carries it
        final String whole = this.game.serialize();
        assertFalse(whole.contains("<" + LedgerKeeper.TAG));
    }
}
