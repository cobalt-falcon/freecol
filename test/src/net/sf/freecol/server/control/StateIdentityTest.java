/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.server.control;

import java.io.StringReader;
import java.nio.file.Files;
import java.util.List;
import net.sf.freecol.common.io.*;
import net.sf.freecol.common.model.*;
import net.sf.freecol.server.*;
import net.sf.freecol.server.ai.*;
import net.sf.freecol.server.model.*;
import net.sf.freecol.util.test.FreeColTestCase;

/** Display names and cultural defaults must not identify a political actor. */
public class StateIdentityTest extends FreeColTestCase {
    @Override public void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private Colony colony(Game game, Player owner, String name, int x) {
        Colony c = new ServerColony(game, owner, name, game.getMap().getTile(x, 6));
        owner.addSettlement(c);
        c.placeSettlement(false);
        return c;
    }

    public void testNamesAreUniqueAcrossStates() {
        Game game = getStandardGame(); game.setMap(getTestMap());
        Player a = game.getPlayerByNationId("model.nation.dutch");
        Player b = new ServerPlayer(game,false,a.getNation()); game.addPlayer(b);
        Colony first = colony(game,a,"Original",4), second = colony(game,b,"Sibling",8);
        assertFalse(game.isSettlementNameAvailable("Original",second));
        assertFalse(game.isSettlementNameAvailable("Sibling",null));
        assertTrue(game.isSettlementNameAvailable("Original",first));
        assertTrue(game.isSettlementNameAvailable("New name",second));
        assertFalse(game.isSettlementNameAvailable("  ",second));
        assertFalse(game.isSettlementNameAvailable(" Original",second));
        // Old saves may already contain duplicates: navigation must not guess.
        second.setName("Original");
        assertSame(first,game.getSettlementByName("Original"));
        assertNull(game.getUniqueSettlementByName("Original"));
        second.setName("Sibling");
        assertSame(second,game.getUniqueSettlementByName("Sibling"));
    }

    public void testClientViewUsesActorId() throws Exception {
        Game game = getStandardGame();
        Player a = game.getPlayerByNationId("model.nation.dutch");
        Player b = new ServerPlayer(game,false,a.getNation()); game.addPlayer(b);
        a.setName("Same user"); b.setName("Same user");
        assertNull(game.getPlayerByName("Same user"));
        String xml = game.serialize(b);
        assertTrue(xml.contains("clientPlayerId=\"" + b.getId() + "\""));
        Game view;
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(xml))) {
            xr.nextTag(); view = new Game(null,xr);
        }
        assertEquals(b.getId(),view.getClientPlayer().getId());
        assertTrue(view.isInClient());
        view.getClientPlayer().setName("Renamed user");
        assertEquals(b.getId(),view.getClientPlayer().getId());
        String saved = game.serialize(FreeColXMLWriter.WriteScope.toSave());
        assertFalse(saved.contains("clientPlayerId="));
        assertFalse(saved.contains("clientUserName="));
        // A legacy filtered snapshot resolves only a unique name.
        String legacy = xml.replaceAll(" clientPlayerId=\"[^\"]*\"", "");
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(legacy))) {
            xr.nextTag(); assertNull(new Game(null,xr).getClientPlayer());
        }
    }

    public void testRenameValidationOnServer() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        ServerPlayer a = getServerPlayer(game,"model.nation.dutch");
        ServerPlayer b = getServerPlayer(game,"model.nation.french");
        Colony first = colony(game,a,"One",4), second = colony(game,b,"Two",8);
        InGameController controller = ServerTestHelper.getInGameController();
        controller.renameObject(b,second,"One");
        assertEquals("Two",second.getName());
        controller.renameObject(a,second,"Stolen");
        assertEquals("Two",second.getName());
        controller.renameObject(b,second,"Three");
        assertEquals("Three",second.getName());
        assertTrue(game.isSettlementNameUsed("Two"));
        assertTrue(game.isSettlementNameUsed("Three"));
        controller.renameObject(b,second," ");
        assertEquals("Three",second.getName());
    }

    public void testAIUsesCurrentAdvantages() {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        Player dutch = game.getPlayerByNationId("model.nation.dutch");
        EuropeanAIPlayer ai = (EuropeanAIPlayer)ServerTestHelper.getServer().getAIMain().getAIPlayer(dutch);
        // A nation with an AI personality keeps it, whatever its advantage.
        dutch.changeNationType(spec().getNationType("model.nationType.conquest"));
        assertFalse(ai.isAggressive()); assertFalse(ai.isLikesAttackingNatives());
        // Without one, the advantage determines the behaviour.
        java.util.Properties none = new java.util.Properties(), old = new java.util.Properties();
        String[] keys = { "aiExpansion", "aiDevelopment", "aiCommerce", "aiNaval", "aiAggression", "aiCooperation" };
        int[] values = { 2, 4, 5, 5, 2, 4 };
        for (int i = 0; i < keys.length; i++) {
            none.setProperty(keys[i], ""); old.setProperty(keys[i], "" + values[i]);
        }
        dutch.getNation().applySettings(none, null, null);
        try {
            assertTrue(ai.isAggressive()); assertTrue(ai.isLikesAttackingNatives());
            dutch.changeNationType(spec().getNationType("model.nationType.trade"));
            assertFalse(ai.isAggressive()); assertFalse(ai.isLikesAttackingNatives());
        } finally { // The specification is shared
            dutch.getNation().applySettings(old, null, null);
        }
        assertEquals("model.nation.dutch",dutch.getCultureId());
    }

    public void testSaveOwnerIdWithDuplicateNames() throws Exception {
        Game game = ServerTestHelper.startServerGame(getTestMap());
        Player a = game.getPlayerByNationId("model.nation.dutch");
        Player b = game.getPlayerByNationId("model.nation.french");
        a.setName("Same user"); b.setName("Same user");
        java.nio.file.Path file = Files.createTempFile("freecol-state-owner-", ".fsg");
        try {
            FreeColServer server = ServerTestHelper.getServer();
            server.saveGame(file.toFile(),null,null,b.getId());
            List<String> attrs = new FreeColSavegameFile(file.toFile()).peekAttributes(
                List.of(FreeColServer.OWNER_TAG,FreeColServer.OWNER_ID_TAG));
            assertEquals("Same user",attrs.get(0)); assertEquals(b.getId(),attrs.get(1));
            byte[] before = Files.readAllBytes(file);
            try {
                server.saveGame(file.toFile(),null,null,"player:missing");
                fail("Invalid explicit owner accepted");
            } catch (java.io.IOException expected) {}
            assertTrue(java.util.Arrays.equals(before,Files.readAllBytes(file)));
        } finally { Files.deleteIfExists(file); }
    }
}
