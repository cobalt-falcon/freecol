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
import java.util.Random;

import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Grudge;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.NativeDeed;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.util.LogBuilder;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.server.ai.AIMain;
import net.sf.freecol.server.ai.AIUnit;
import net.sf.freecol.server.ai.NativeAIPlayer;
import net.sf.freecol.server.ai.mission.IndianRaidMission;
import net.sf.freecol.server.ai.mission.IndianTradeMission;
import net.sf.freecol.util.test.FreeColTestCase;


/** What natives know of the land, and of each other. */
public class NativeKnowledgeTest extends FreeColTestCase {

    private static final Random ZERO = new Random(1) {
            @Override public double nextDouble() { return 0.0; }
            @Override public int nextInt(int n) { return 0; }
        };

    private Game game;
    private ServerPlayer dutch, tupi, apache;
    private ServerIndianSettlement home;
    private final ChangeSet cs = new ChangeSet();


    /** A land nobody knows yet, and a village of the Tupi. */
    private void start() {
        this.game = ServerTestHelper.startServerGame(getTestMap(
                spec().getTileType("model.tile.plains"), false));
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.apache = getServerPlayer(this.game, "model.nation.apache");
        this.home = village(this.tupi, 5, 7, 8);
    }

    private ServerIndianSettlement village(Player owner, int x, int y, int people) {
        final ServerIndianSettlement ret = (ServerIndianSettlement)
            new FreeColTestCase.IndianSettlementBuilder(this.game)
            .player(owner).settlementTile(tile(x, y))
            .skillToTeach("model.unit.masterCottonPlanter")
            .initialBravesInCamp(people).build();
        ret.setName("Village" + x + "_" + y);
        ret.setSettlementSize(IndianSettlement.SMALL);
        for (Unit u : ret.getUnitList()) u.setHomeIndianSettlement(ret);
        owner.invalidateCanSeeTiles();
        return ret;
    }

    private Tile tile(int x, int y) {
        return this.game.getMap().getTile(x, y);
    }

    /** A tile at a distance from the village, on the same row. */
    private Tile away(int distance) {
        final Tile ret = tile(this.home.getTile().getX() + distance,
                              this.home.getTile().getY());
        assertEquals(distance, this.home.getTile().getDistanceTo(ret));
        return ret;
    }

    private Unit brave(ServerPlayer owner, Tile at) {
        final Unit u = new ServerUnit(this.game, at, owner,
            spec().getUnitType("model.unit.brave"));
        owner.invalidateCanSeeTiles();
        return u;
    }

    /** Found a colony, as the server does. */
    private Colony colony(int people, Tile at) {
        for (Tile t : at.getSurroundingTiles(0, 1)) t.cacheUnseen();
        return getStandardColony(people, at.getX(), at.getY());
    }

    /** Let time pass for the tribe, with all that is seen in it. */
    private void look(Player p) {
        p.invalidateCanSeeTiles();
        p.canSee(this.home.getTile());
    }

    private int grudge(Player p, Player q) {
        final Grudge g = p.getGrudge(q);
        return (g == null) ? 0 : g.getValue();
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }


    // The map

    /** A village vanished unseen: whoever comes back is told so at once. */
    public void testFirstTileSentIsUpToDate() throws Exception {
        start();
        final Tile land = this.home.getTile();
        land.setExplored(this.dutch, true);
        this.dutch.invalidateCanSeeTiles();
        assertFalse(this.dutch.canSee(land));
        land.cacheUnseen();
        land.changeOwnership(null, null);
        assertEquals("What the Dutch remember", this.tupi,
                     land.getKnownTile(this.dutch).getOwner());
        new ServerUnit(this.game, away(1), this.dutch,
                       spec().getUnitType("model.unit.freeColonist"));
        this.dutch.invalidateCanSeeTiles(); // Now nobody asks canSee before
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toClient(this.dutch), false)) {
            land.toXML(xw);
        }
        final String tag = sw.toString().substring(0, sw.toString().indexOf('>'));
        assertTrue(tag, tag.contains("type="));
        assertFalse(tag, tag.contains("owner="));
    }

    /** An empty village calls somebody back: who saw them outside is told. */
    public void testCalledBackIsSeen() throws Exception {
        start();
        for (Unit u : this.home.getUnitList()) ((ServerUnit)u).dispose();
        final Unit brave = brave(this.tupi, away(4));
        brave.setHomeIndianSettlement(this.home);
        this.home.addOwnedUnit(brave);
        new ServerUnit(this.game, away(5), this.dutch,
                       spec().getUnitType("model.unit.freeColonist"));
        this.dutch.invalidateCanSeeTiles();
        assertTrue(this.dutch.canSee(away(4)));
        assertFalse(this.dutch.canSee(this.home.getTile()));
        this.home.csNewTurn(new Random(1), new LogBuilder(256), this.cs);
        assertSame(this.home, brave.getLocation());
        assertGone(brave, away(4));
    }

    /** So is who saw somebody that joins a village. */
    public void testJoiningIsSeen() throws Exception {
        start();
        final Unit brave = brave(this.tupi, away(1));
        brave.setHomeIndianSettlement(null);
        brave.setName(this.home.getName());
        brave.setDestination(this.home.getTile());
        brave.setMovesLeft(brave.getInitialMovesLeft());
        new ServerUnit(this.game, away(2), this.dutch,
                       spec().getUnitType("model.unit.freeColonist"));
        this.dutch.invalidateCanSeeTiles();
        assertTrue(this.dutch.canSee(away(1)));
        assertFalse(this.dutch.canSee(this.home.getTile()));
        NativeLife.csMoveMigrants(this.tupi, ZERO, this.cs);
        assertSame(this.home, brave.getLocation());
        assertGone(brave, away(1));
    }

    /** The Dutch are told that somebody left, not where to. */
    private void assertGone(Unit brave, Tile old) throws Exception {
        final java.io.StringWriter sw = new java.io.StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toClient(this.dutch), false)) {
            final net.sf.freecol.common.networking.Message m
                = this.cs.build(this.dutch);
            assertNotNull("The Dutch are told", m);
            m.toXML(xw);
        }
        final String sent = sw.toString();
        assertTrue(sent, sent.contains("<tile id=\"" + old.getId() + "\""));
        assertFalse(sent, sent.contains("<unit id=\"" + brave.getId() + "\""));
        assertFalse(sent, sent.contains("<indianSettlement "));
    }

    public void testStart() {
        start();
        NativeKnowledge.begin(this.game);
        assertTrue(away(NativeKnowledge.START_RADIUS).isExploredBy(this.tupi));
        assertFalse(away(NativeKnowledge.START_RADIUS + 1).isExploredBy(this.tupi));
        assertFalse("Nor does anybody else know it",
                    away(2).isExploredBy(this.apache));
        assertFalse(away(2).isExploredBy(this.dutch));
    }

    public void testGrowth() {
        start();
        NativeKnowledge.begin(this.game);
        final Tile far = away(9), next = away(10);
        final Unit u = brave(this.tupi, away(8));
        look(this.tupi);
        assertTrue(far.isExploredBy(this.tupi));
        assertFalse(next.isExploredBy(this.tupi));
        u.setMovesLeft(u.getInitialMovesLeft());
        ((ServerUnit)u).csMove(far, ZERO, this.cs);
        assertTrue("They see where they go", next.isExploredBy(this.tupi));
        u.setLocation(this.home);
        look(this.tupi);
        assertFalse(this.tupi.canSee(next));
        assertTrue("and remember it", next.isExploredBy(this.tupi));
    }

    /** They know of a colony what they last saw of it. */
    public void testMemory() {
        start();
        NativeKnowledge.begin(this.game);
        final Tile t = away(6);
        final Colony colony = colony(2, t);
        assertNull("Not seen", t.getKnownSettlement(this.tupi));
        assertFalse(NativeKnowledge.knows(this.tupi, colony));

        final Unit u = brave(this.tupi, away(5));
        look(this.tupi);
        assertTrue(NativeKnowledge.knows(this.tupi, colony));
        u.setLocation(this.home);
        look(this.tupi);
        assertFalse(this.tupi.canSee(t));
        assertTrue("Not forgotten", NativeKnowledge.knows(this.tupi, colony));

        ((ServerPlayer)colony.getOwner()).csDisposeSettlement(colony, this.cs);
        assertNull(t.getSettlement());
        assertNotNull("They did not see it go", t.getKnownSettlement(this.tupi));
        u.setLocation(away(5));
        look(this.tupi);
        assertNull("Now they do", t.getKnownSettlement(this.tupi));
    }

    public void testSaved() throws Exception {
        start();
        NativeKnowledge.begin(this.game);
        final Tile t = away(6);
        final Colony colony = colony(2, t);
        final Unit u = brave(this.tupi, away(5));
        look(this.tupi);
        u.setLocation(this.home);
        look(this.tupi);
        ((ServerPlayer)colony.getOwner()).csDisposeSettlement(colony, this.cs);
        final Settlement known = t.getKnownSettlement(this.tupi);
        assertNotNull(known);
        this.tupi.setHelpTurn(17);
        reload();
        final Tile now = tile(t.getX(), t.getY());
        assertNull(now.getSettlement());
        assertNotNull("What they saw is kept", now.getKnownSettlement(this.tupi));
        assertEquals(known.getId(), now.getKnownSettlement(this.tupi).getId());
        assertTrue(away(8).isExploredBy(this.tupi));
        assertFalse("and nothing is added", away(9).isExploredBy(this.tupi));
        assertEquals(17, this.tupi.getHelpTurn());
    }

    /** Nor does a missionary stir them up against who they never met. */
    public void testIncite() {
        start();
        final ServerPlayer french = getServerPlayer(this.game, "model.nation.french");
        final ServerUnit priest = new ServerUnit(this.game, away(1), this.dutch,
            spec().getUnitType("model.unit.jesuitMissionary"),
            spec().getRole("model.role.missionary"));
        Player.makeContact(this.tupi, this.dutch);
        this.home.setContacted(this.dutch);
        this.dutch.setGold(50000);
        assertFalse(this.tupi.hasContacted(french));
        ServerTestHelper.getInGameController()
            .incite(this.dutch, priest, this.home, french, 20000);
        assertEquals(50000, this.dutch.getGold());
        assertFalse(this.tupi.hasContacted(french));
        assertEquals(0, grudge(this.tupi, french));

        Player.makeContact(this.tupi, french);
        ServerTestHelper.getInGameController()
            .incite(this.dutch, priest, this.home, french, 20000);
        assertEquals(30000, this.dutch.getGold());
        assertTrue(grudge(this.tupi, french) > 0);
    }

    private void reload() throws Exception {
        final File file = File.createTempFile("natives", ".fsg");
        final String id = this.home.getId();
        try {
            ServerTestHelper.getServer().saveGame(file, null, null);
            ServerTestHelper.stopServerGame();
            final FreeColServer server
                = ServerTestHelper.startServer(false, true);
            this.game = server.loadGame(new FreeColSavegameFile(file));
        } finally {
            file.delete();
        }
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.tupi = getServerPlayer(this.game, "model.nation.tupi");
        this.apache = getServerPlayer(this.game, "model.nation.apache");
        this.home = this.game.getFreeColGameObject(id, ServerIndianSettlement.class);
    }

    /** In an older game they knew everything and had no grudge. */
    public void testOldGame() throws Exception {
        start();
        village(this.apache, 13, 7, 3); // Near, but they know all others too
        this.tupi.setStance(this.apache, Stance.PEACE);
        this.apache.setStance(this.tupi, Stance.PEACE);
        this.tupi.getTension(this.apache).setValue(700);
        for (Tile t : this.game.getMap().getTileList(x -> true)) {
            t.setExplored(this.tupi, false);
            t.setExplored(this.apache, false);
        }
        assertFalse(away(6).isExploredBy(this.tupi));
        reload();
        assertTrue(away(8).isExploredBy(this.tupi));
        assertFalse("Too far for either", tile(5, 0).getDistanceTo(tile(13, 7)) > 8
            && tile(5, 0).isExploredBy(this.apache));
        assertTrue("They still know each other",
                   this.tupi.hasContacted(this.apache));
        assertEquals("What they thought is a grudge now",
            Tension.toAttitude(700),
            NativeRelations.getGrudge(this.tupi, this.apache).getValue());
        NativeRelations.csTurn(this.tupi, this.cs);
        assertTrue("that wears off",
            grudge(this.tupi, this.apache) < Tension.toAttitude(700));
    }

    public void testOwnVillageIsKnown() {
        start();
        assertTrue(NativeKnowledge.knows(this.tupi, this.home));
        final ServerIndianSettlement other = village(this.tupi, 14, 7, 3);
        look(this.tupi);
        assertTrue(NativeKnowledge.knows(this.tupi, other));
        assertFalse(NativeKnowledge.knows(this.apache, other));
    }


    // What they do with it

    private NativeAIPlayer ai() {
        return (NativeAIPlayer)getAIMain().getAIPlayer(this.tupi);
    }

    private AIMain getAIMain() {
        return ServerTestHelper.getServer().getAIMain();
    }

    /** They do not raid, or go for revenge to, who they never saw. */
    public void testRaid() {
        start();
        NativeKnowledge.begin(this.game);
        final Tile t = away(6);
        final Colony colony = colony(2, t);
        final Player owner = colony.getOwner();
        Player.makeContact(this.tupi, owner);
        this.home.setContacted(owner);
        this.tupi.setStance(owner, Stance.WAR);
        owner.setStance(this.tupi, Stance.WAR);
        this.game.setCurrentPlayer(this.tupi);
        assertNull(NativeLife.findRevenge(this.tupi, this.home.getTile(), owner));
        for (int i = 0; i < 20; i++) ai().sendRaiders(new LogBuilder(0));
        assertTrue("Never seen", ai().getRaiders().isEmpty());

        final Unit u = brave(this.tupi, away(5));
        look(this.tupi);
        u.setLocation(this.home);
        look(this.tupi);
        assertSame(colony, NativeLife.findRevenge(this.tupi,
                this.home.getTile(), owner));
        ai().sendRaiders(new LogBuilder(0));
        assertFalse("They know where it is", ai().getRaiders().isEmpty());
        for (IndianRaidMission m : ai().getRaiders()) {
            assertSame(colony, m.getTown());
        }
    }

    /** They settle on land they know, whatever is there really. */
    public void testSite() {
        start();
        final Random random = new Random(3);
        assertNull("They only know their village", NativeLife.findSite(this.tupi,
                this.home.getTile(), 4, 8, null, random));
        NativeKnowledge.begin(this.game);
        for (int i = 0; i < 10; i++) {
            final Tile site = NativeLife.findSite(this.tupi,
                this.home.getTile(), 4, 12, null, random);
            assertNotNull(site);
            assertTrue(site.isExploredBy(this.tupi));
        }
        // Fill up all they know but one place, and that one is taken
        for (Tile t : this.home.getTile().getSurroundingTiles(0, 14)) {
            t.setExplored(this.tupi, t.getDistanceTo(away(6)) <= 1
                || this.tupi.canSee(t));
        }
        final Tile site = NativeLife.findSite(this.tupi, this.home.getTile(),
                                              4, 8, null, random);
        assertNotNull(site);
        final Colony colony = colony(1, site);
        assertEquals("They do not know it is taken", site,
            NativeLife.findSite(this.tupi, this.home.getTile(),
                site.getDistanceTo(this.home.getTile()),
                site.getDistanceTo(this.home.getTile()), null, random));
        // Now they find out, and go elsewhere
        site.seeTile(this.tupi);
        assertNull(NativeLife.findSite(this.tupi, this.home.getTile(), 4, 8,
                                       null, random));
        assertNotNull(colony);
    }

    /** People on the way to a place that is taken find another one. */
    public void testTakenSite() {
        start();
        NativeKnowledge.begin(this.game);
        final Tile goal = away(7);
        for (int i = 0; i < 2; i++) {
            final Unit u = brave(this.tupi, away(3));
            u.setName("Newtown");
            u.setDestination(goal);
        }
        final Colony colony = colony(1, goal);
        assertFalse(NativeKnowledge.knows(this.tupi, colony));
        IndianSettlement found = null;
        for (int i = 0; i < 40 && found == null; i++) {
            for (Unit u : this.tupi.getUnitSet()) {
                u.setMovesLeft(u.getInitialMovesLeft());
            }
            NativeLife.csMoveMigrants(this.tupi, new Random(i), this.cs);
            for (IndianSettlement is : this.tupi.getIndianSettlementList()) {
                if (is != this.home) found = is;
            }
        }
        assertNotNull("They settle somewhere", found);
        assertTrue("" + found.getTile(), found.getTile()
                   .getDistanceTo(colony.getTile()) > 1);
        assertEquals("Newtown", found.getName());
    }

    /** The chief can only tell what his people know. */
    public void testTales() {
        start();
        final Tile known = away(5), never = away(6);
        known.setExplored(this.tupi, true);
        assertFalse(never.isExploredBy(this.tupi));
        this.home.setContacted(this.dutch);
        Player.makeContact(this.tupi, this.dutch);
        final ServerUnit scout = new ServerUnit(this.game, away(1), this.dutch,
            spec().getUnitType("model.unit.seasonedScout"),
            spec().getRole("model.role.scout"));
        this.dutch.exploreForUnit(scout);
        assertFalse(known.isExploredBy(this.dutch));
        ServerTestHelper.getInGameController().setRandom(new Random(1) {
                @Override public int nextInt(int n) { return Math.min(1, n - 1); }
            });
        while (NativeRelations.getMood(this.home, this.dutch) > 50) {
            this.game.setTurn(this.game.getTurn().next()); // Not to be killed
        }
        ServerTestHelper.getInGameController()
            .scoutSpeakToChief(this.dutch, scout, this.home);
        assertTrue(this.home.hasScouted(this.dutch));
        assertTrue(known.isExploredBy(this.dutch));
        assertFalse(never.isExploredBy(this.dutch));
    }


    // Each other

    public void testNeighbours() {
        start();
        final ServerPlayer inca = getServerPlayer(this.game, "model.nation.inca");
        village(this.apache, 13, 7, 3); // 8 from the Tupi
        village(inca, 14, 14, 3);
        NativeKnowledge.begin(this.game);
        assertEquals(Stance.PEACE, this.tupi.getStance(this.apache));
        assertEquals(Stance.PEACE, this.apache.getStance(this.tupi));
        assertFalse(this.tupi.hasContacted(inca));
        assertFalse(inca.hasContacted(this.tupi));
        assertTrue(inca.hasContacted(this.apache));
        assertTrue(this.home.hasContacted(this.apache));
        assertFalse(this.home.hasContacted(inca));
        assertTrue(this.home.hasContacted(this.tupi));
        assertEquals(0, grudge(this.tupi, this.apache));
    }

    /** They meet when they stand next to each other. */
    public void testMeet() {
        start();
        NativeKnowledge.begin(this.game);
        final Unit a = brave(this.tupi, away(8));
        final Unit b = brave(this.apache, away(11));
        assertFalse(this.tupi.hasContacted(this.apache));
        assertEquals("Nobody attacks who he does not know",
            InciteTradeItem.INCITE_REFUSED,
            InciteTradeItem.inciteCost(this.tupi, this.dutch, this.apache));
        a.setMovesLeft(a.getInitialMovesLeft());
        ((ServerUnit)a).csMove(away(9), ZERO, this.cs);
        assertFalse("Not yet", this.tupi.hasContacted(this.apache));
        b.setMovesLeft(b.getInitialMovesLeft());
        ((ServerUnit)b).csMove(away(10), ZERO, this.cs);
        assertEquals(Stance.PEACE, this.tupi.getStance(this.apache));
        assertEquals(Stance.PEACE, this.apache.getStance(this.tupi));
        assertEquals("Nobody hears of it", 0,
            this.dutch.getModelMessages().size());
        assertEquals(0, grudge(this.apache, this.tupi));
    }

    public void testTrade() {
        start();
        final ServerIndianSettlement other = village(this.apache, 11, 7, 8);
        final GoodsType furs = spec().getGoodsType("model.goods.furs"),
            horses = spec().getGoodsType("model.goods.horses");
        this.home.addGoods(furs, 100);
        other.addGoods(horses, 100);
        this.home.setWantedGoods(0, horses);
        final Unit u = this.home.getUnitList().get(0);
        assertNull("They do not know the village",
                   IndianTradeMission.findTrip(this.home, u));
        other.getTile().setExplored(this.tupi, true);
        assertNull("nor its people", IndianTradeMission.findTrip(this.home, u));
        Player.makeContact(this.tupi, this.apache);
        final IndianTradeMission.Trip trip
            = IndianTradeMission.findTrip(this.home, u);
        assertNotNull(trip);
        assertSame(other, trip.getPartner());
        this.tupi.setStance(this.apache, Stance.WAR);
        assertNull(IndianTradeMission.findTrip(this.home, u));
    }

    /** A quarrel among natives is a grudge, with war and peace. */
    public void testGrudge() {
        start();
        village(this.apache, 11, 7, 4);
        NativeKnowledge.begin(this.game);
        this.tupi.csModifyTension(this.apache, Tension.TENSION_ADD_NORMAL,
                                  NativeDeed.KILLED, this.cs);
        final int first = grudge(this.tupi, this.apache);
        assertTrue("" + first, first > 0);
        assertEquals(NativeDeed.KILLED, this.tupi.getGrudge(this.apache)
                     .getDeeds().get(0).getDeed());
        assertEquals("The people think so too", Tension.fromAttitude(first),
                     this.home.getAlarm(this.apache).getValue());
        assertNull("No annoyance yet", this.home.getAnnoyance(this.apache));
        assertEquals(Stance.PEACE, NativeRelations.getStance(this.tupi, this.apache));
        final Unit u = brave(this.tupi, away(4));
        assertFalse(NativeRelations.isHostile(u, this.apache));

        // Somebody sets them against each other
        NativeRelations.csSetAgainst(this.tupi, this.apache, 0,
                                     NativeDeed.INCITED, this.cs);
        assertEquals(Stance.WAR, NativeRelations.getStance(this.tupi, this.apache));
        this.tupi.csChangeStance(Stance.WAR, this.apache, true, this.cs);
        assertTrue(NativeRelations.isHostile(u, this.apache));
        assertTrue(grudge(this.apache, this.tupi) > 0);

        // It passes
        boolean truce = false, peace = false;
        int turns = 0;
        for (; turns < 300 && !peace; turns++) {
            this.game.setTurn(this.game.getTurn().next());
            NativeRelations.csTurn(this.tupi, this.cs);
            NativeRelations.csTurn(this.apache, this.cs);
            for (Player[] p : new Player[][] { { this.tupi, this.apache },
                                               { this.apache, this.tupi } }) {
                final Stance s = NativeRelations.getStance(p[0], p[1]);
                if (s != p[0].getStance(p[1])) {
                    ((ServerPlayer)p[0]).csChangeStance(s, p[1], true, this.cs);
                }
            }
            truce |= this.tupi.getStance(this.apache) == Stance.CEASE_FIRE;
            peace = this.tupi.getStance(this.apache) == Stance.PEACE;
            if (truce) assertFalse(NativeRelations.isHostile(u, this.apache));
        }
        assertTrue("A truce first", truce);
        assertTrue("then peace, after " + turns, peace);
        assertFalse(NativeRelations.explain(this.home, this.apache).isEmpty());
    }

    public void testGrudgeSaved() throws Exception {
        start();
        village(this.apache, 11, 7, 4);
        NativeKnowledge.begin(this.game);
        this.tupi.csModifyTension(this.apache, Tension.TENSION_ADD_NORMAL,
                                  NativeDeed.KILLED, this.cs);
        final int before = grudge(this.tupi, this.apache);
        reload();
        assertEquals(before, grudge(this.tupi, this.apache));
        assertEquals(NativeDeed.KILLED, this.tupi.getGrudge(this.apache)
                     .getDeeds().get(0).getDeed());
        assertEquals(Stance.PEACE, this.tupi.getStance(this.apache));
    }

    /** One nation burns the capital of another. */
    public void testCapitalFalls() {
        start();
        final ServerIndianSettlement capital = village(this.apache, 11, 7, 1);
        capital.setCapital(true);
        village(this.apache, 14, 12, 4);
        NativeKnowledge.begin(this.game);
        this.tupi.csChangeStance(Stance.WAR, this.apache, true, this.cs);
        final Unit u = new ServerUnit(this.game, away(5), this.tupi,
            spec().getUnitType("model.unit.brave"),
            spec().getRole("model.role.nativeDragoon"));
        look(this.tupi);
        for (int i = 0; i < 50 && !capital.isDisposed(); i++) {
            u.setMovesLeft(u.getInitialMovesLeft());
            final Unit defender = capital.getTile().getDefendingUnit(u);
            this.tupi.csCombat(u, defender, this.game.getCombatModel()
                .generateAttackResult(ZERO, u, defender).getEffects(),
                ZERO, this.cs);
        }
        assertTrue(capital.isDisposed());
        assertTrue("They will not forget",
            this.apache.getGrudge(this.tupi).getLasting() > 0);
        assertNotNull(NativeAIPlayer.explain(getAIMain(), this.home, this.apache));
    }
}
