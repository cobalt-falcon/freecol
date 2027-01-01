package net.sf.freecol.common.model;

import java.util.Locale;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.server.model.ServerUnit;
import net.sf.freecol.util.test.FreeColTestCase;

/** Values from the Colonization (1994) combat and naval player aid cards. */
public class ClassicUnitsTest extends FreeColTestCase {

    private Unit unit(Game game, String type, String role, String nation) {
        return new ServerUnit(game, null,
            game.getPlayerByNationId("model.nation." + nation),
            game.getSpecification().getUnitType("model.unit." + type),
            game.getSpecification().getRole("model.role." + role));
    }

    private void strength(Game game, String type, String role, String nation,
                          double attack, double defence, int moves) {
        Unit u = unit(game, type, role, nation);
        // The published strengths precede the common +50% attack bonus.
        assertEquals(type + "/" + role + " attack", attack * 1.5,
            game.getCombatModel().getOffencePower(u, null), 0.0001);
        assertEquals(type + "/" + role + " defence", defence,
            game.getCombatModel().getDefencePower(null, u), 0.0001);
        assertEquals(type + "/" + role + " movement", moves * 3,
            u.getInitialMovesLeft());
    }

    public void testOriginalLandStrengthsAndMovement() {
        Game game = getStandardGame("classic");
        strength(game, "freeColonist", "default", "dutch", 0, 1, 1);
        strength(game, "freeColonist", "soldier", "dutch", 2, 2, 1);
        strength(game, "freeColonist", "dragoon", "dutch", 3, 3, 4);
        strength(game, "veteranSoldier", "soldier", "dutch", 3, 3, 1);
        strength(game, "veteranSoldier", "dragoon", "dutch", 4.5, 4.5, 4);
        strength(game, "colonialRegular", "soldier", "dutch", 4, 4, 1);
        strength(game, "colonialRegular", "dragoon", "dutch", 5, 5, 4);
        strength(game, "kingsRegular", "infantry", "dutchREF", 5, 5, 1);
        strength(game, "kingsRegular", "cavalry", "dutchREF", 6, 6, 4);
        strength(game, "brave", "default", "sioux", 0, 1, 1);
        strength(game, "brave", "nativeWarrior", "sioux", 1, 1, 1);
        strength(game, "brave", "armedBrave", "sioux", 2, 2, 1);
        strength(game, "brave", "mountedBrave", "sioux", 2, 2, 4);
        strength(game, "brave", "nativeDragoon", "sioux", 3, 3, 4);
        strength(game, "artillery", "default", "dutch", 7, 5, 1);
        strength(game, "damagedArtillery", "default", "dutch", 5, 3, 1);
        strength(game, "treasureTrain", "default", "dutch", 0, 0, 1);
        strength(game, "wagonTrain", "default", "dutch", 0, 1, 2);
    }

    public void testVeteranBonusRequiresMilitaryEquipment() {
        Game game = getStandardGame("classic");
        strength(game, "veteranSoldier", "default", "dutch", 0, 1, 1);
        strength(game, "veteranSoldier", "pioneer", "dutch", 0, 1, 1);
        strength(game, "veteranSoldier", "scout", "dutch", 1, 1, 4);
        strength(game, "seasonedScout", "scout", "dutch", 1, 1, 4);
        strength(game, "jesuitMissionary", "missionary", "dutch", 0, 1, 2);
    }

    public void testOriginalNavalValues() {
        Game game = getStandardGame("classic");
        String[] types = {"caravel", "merchantman", "galleon", "privateer", "frigate", "manOWar"};
        int[] moves = {4, 5, 6, 8, 6, 6};
        int[] attack = {0, 0, 0, 8, 16, 24};
        int[] defence = {2, 6, 10, 8, 16, 24};
        int[] cargo = {2, 4, 6, 2, 4, 6};
        for (int i = 0; i < types.length; i++) {
            strength(game, types[i], "default", "dutch", attack[i], defence[i], moves[i]);
            Unit u = unit(game, types[i], "default", "dutch");
            assertEquals(types[i] + " holds", cargo[i], u.getType().getSpace());
            assertEquals(types[i] + " armed", attack[i] > 0, u.isOffensiveUnit());
        }
    }

    public void testEquipmentAndArtilleryRaidBonus() {
        Specification s = spec("classic");
        GoodsType muskets = s.getGoodsType("model.goods.muskets");
        GoodsType horses = s.getGoodsType("model.goods.horses");
        GoodsType tools = s.getGoodsType("model.goods.tools");
        assertEquals(50, s.getRole("model.role.soldier").getRequiredAmountOf(muskets));
        assertEquals(50, s.getRole("model.role.dragoon").getRequiredAmountOf(muskets));
        assertEquals(50, s.getRole("model.role.dragoon").getRequiredAmountOf(horses));
        assertEquals(50, s.getRole("model.role.scout").getRequiredAmountOf(horses));
        Role pioneer = s.getRole("model.role.pioneer");
        assertEquals(100, pioneer.getMaximumCount() * pioneer.getRequiredAmountOf(tools));
        assertEquals(2.0, s.getRole("model.role.soldier").getOffence(), 0.0001);
        assertEquals(3.0, s.getRole("model.role.dragoon").getOffence(), 0.0001);
        assertEquals(75f, s.getModifiers(Modifier.ARTILLERY_AGAINST_RAID)
            .findFirst().get().getValue(), 0.001f);
    }

    public void testRosterAndOriginalNames() {
        // 39 original types and the native auxiliary (hired natives).
        assertEquals(40, spec("classic").getUnitTypeList().size());
        assertEquals(40, spec("freecol").getUnitTypeList().size());
        Messages.loadMessageBundle(Locale.US);
        assertEquals("Continental Regular", Messages.message("model.unit.colonialRegular.soldier"));
        assertEquals("Regular", Messages.message("model.unit.kingsRegular.infantry"));
        assertEquals("Mounted Warrior", Messages.message("model.role.nativeDragoon.name"));
    }

    public void testFreeColBalanceRemainsSeparate() {
        Game game = getStandardGame("freecol");
        strength(game, "colonialRegular", "soldier", "dutch", 5, 5, 1);
        strength(game, "kingsRegular", "infantry", "dutchREF", 6, 6, 1);
        strength(game, "brave", "armedBrave", "sioux", 3, 2, 1);
        strength(game, "seasonedScout", "scout", "dutch", 1, 2, 4);
    }
}
