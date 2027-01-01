package net.sf.freecol.server.model;

import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;
import junit.framework.TestCase;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.option.GameOptions;

/** Starting sovereignty and survival are independent rules, not pirate-specific code. */
public class IndependentStartTest extends TestCase {
    private Specification spec;
    private ServerGame game;

    @Override protected void setUp() throws Exception {
        FreeColDirectories.setDataDirectory("data");
        FreeColRules.loadRules();
        Messages.loadMessageBundle(Locale.ENGLISH);
        spec = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        game = new ServerGame(spec, new Random(4));
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_REF, true);
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS, false);
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_HUMANS, false);
    }

    private void flags(Nation nation, boolean independent, boolean survives) {
        Properties p = new Properties();
        p.setProperty("independentAtStart", Boolean.toString(independent));
        p.setProperty("survivesWithoutMapUnits", Boolean.toString(survives));
        nation.applySettings(p, null, null);
    }

    public void testVictorySettingsRemainAuthoritative() {
        ServerPlayer earned = new ServerPlayer(game, false, spec.getNation("model.nation.english"));
        game.addPlayer(earned);
        earned.changePlayerType(Player.PlayerType.REBEL);
        assertNull("Declaring independence is not winning it", game.checkForWinner());
        earned.changePlayerType(Player.PlayerType.INDEPENDENT);
        assertSame(earned, game.checkForWinner());
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_REF, false);
        assertNull("Independence must not end a campaign when unchecked", game.checkForWinner());
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS, true);
        assertSame("Other enabled victories still apply", earned, game.checkForWinner());
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS, false);
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_HUMANS, true);
        assertSame(earned, game.checkForWinner());
        spec.setBoolean(GameOptions.VICTORY_DEFEAT_HUMANS, false);
        assertNull(game.checkForWinner());
    }

    public void testComputerPlayerDoesNotEndTheGame() {
        ServerPlayer computer = new ServerPlayer(game, false, spec.getNation("model.nation.english"));
        computer.setAI(true);
        game.addPlayer(computer);
        computer.changePlayerType(Player.PlayerType.REBEL);
        computer.changePlayerType(Player.PlayerType.INDEPENDENT);
        assertNull(game.checkForWinner());
    }

    public void testAbsentFlagsDefaultFalseAndRefFlagsTrue() {
        Nation dutch = spec.getNation("model.nation.dutch");
        assertFalse(dutch.isIndependentAtStart());
        assertFalse(dutch.survivesWithoutMapUnits());
        Nation empty = new Nation("test.flags", spec);
        assertFalse(empty.isIndependentAtStart());
        assertFalse(empty.survivesWithoutMapUnits());
        for (String id : List.of("danish", "dutch", "english", "french", "portuguese", "russian", "spanish", "swedish")) {
            Nation ref = spec.getNation("model.nation." + id + "REF");
            assertTrue(id, ref.isIndependentAtStart());
            assertTrue(id, ref.survivesWithoutMapUnits());
        }
    }

    public void testIndependentStartIsNotAWin() {
        Nation nation = spec.getNation("model.nation.dutch");
        flags(nation, true, true);
        ServerPlayer sovereign = new ServerPlayer(game, true, nation);
        game.addPlayer(sovereign);
        assertEquals(Player.PlayerType.INDEPENDENT, sovereign.getPlayerType());
        assertNull(sovereign.getMotherCountry());
        assertNotNull(sovereign.getEurope());
        assertEquals("worldMarket.name", sovereign.getEuropeNameKey());
        assertNull(sovereign.getMonarch());
        assertEquals(0, sovereign.getTax());
        assertEquals(0, sovereign.getImmigration());
        assertNull(game.checkForWinner());
        ServerPlayer earned = new ServerPlayer(game, false, spec.getNation("model.nation.english"));
        game.addPlayer(earned);
        earned.changePlayerType(Player.PlayerType.INDEPENDENT);
        assertEquals(earned, game.checkForWinner());
    }

    public void testSurvivalFlagIsSeparateFromIndependence() {
        Nation nation = spec.getNation("model.nation.dutch");
        flags(nation, true, false);
        ServerPlayer sovereign = new ServerPlayer(game, true, nation);
        game.addPlayer(sovereign);
        assertEquals(ServerPlayer.DeadCheck.IS_DEAD, sovereign.checkForDeath());
        flags(nation, true, true);
        assertEquals(0, sovereign.getUnitCount());
        assertFalse(sovereign.hasSettlements());
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, sovereign.checkForDeath());

        Nation colony = spec.getNation("model.nation.english");
        flags(colony, false, true);
        ServerPlayer colonial = new ServerPlayer(game, false, colony);
        assertTrue(colonial.isColonial());
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, colonial.checkForDeath());
        flags(colony, false, false);
        assertEquals(ServerPlayer.DeadCheck.IS_DEAD, colonial.checkForDeath());
    }

    public void testLobbySwitchRestoresColonialStateAndRefCanSurrender() {
        Nation pirates = spec.getNation("model.nation.dutch");
        flags(pirates, true, true);
        ServerPlayer player = new ServerPlayer(game, true, pirates);
        game.addPlayer(player);
        player.setNation(spec.getNation("model.nation.english"));
        player.initializeStartingGovernment();
        assertTrue(player.isColonial());
        assertNotNull(player.getEurope());
        assertNotNull(player.getMonarch());
        assertFalse(player.hasAbility(Ability.INDEPENDENT_NATION));
        player.setNation(pirates);
        player.initializeStartingGovernment();
        assertEquals(Player.PlayerType.INDEPENDENT, player.getPlayerType());
        assertNotNull(player.getEurope());
        assertTrue(player.hasWorldMarket());

        ServerPlayer rebel = new ServerPlayer(game, false, spec.getNation("model.nation.french"));
        ServerPlayer ref = new ServerPlayer(game, false, spec.getNation("model.nation.frenchREF"));
        game.addPlayer(rebel); game.addPlayer(ref);
        rebel.setMotherCountry(ref);
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, ref.checkForDeath());
        rebel.changePlayerType(Player.PlayerType.REBEL);
        assertTrue(ref.survivesWithoutMapUnits());
        assertEquals(ServerPlayer.DeadCheck.IS_DEFEATED, ref.checkForDeath());
        rebel.changePlayerType(Player.PlayerType.INDEPENDENT);
        assertEquals(ServerPlayer.DeadCheck.IS_ALIVE, ref.checkForDeath());
        assertFalse(ref.isDead());
    }
}
