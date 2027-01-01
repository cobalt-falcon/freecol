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

package net.sf.freecol.common.model;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.List;

import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.option.GameOptions;
import net.sf.freecol.common.option.OptionGroup;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


public class SerializationTest extends FreeColTestCase {

    private static Validator buildValidator(String path) throws SAXException {
        SchemaFactory factory = SchemaFactory.newInstance("http://www.w3.org/2001/XMLSchema");
        File schemaLocation = new File(path);
        Schema schema = factory.newSchema(schemaLocation);
        return schema.newValidator();
    }

    private Source buildSource(FreeColObject object) throws Exception {
        return new StreamSource(new StringReader(object.serialize()));
    }


    private void validateMap(String name) throws Exception {
        try {
            Validator mapValidator = buildValidator("schema/data/data-savedGame.xsd");

            FreeColSavegameFile mapFile = new FreeColSavegameFile(new File(name));

            try (InputStream in = mapFile.getSavegameInputStream()) {
                mapValidator.validate(new StreamSource(in));
            }
        } catch (SAXParseException e) {
            String errMsg = e.getMessage()
                + " at line=" + e.getLineNumber()
                + " column=" + e.getColumnNumber();
            fail(errMsg);
        }
    }

    private void logParseFailure(SAXParseException e, String serialized) {
        int col = e.getColumnNumber();
        String errMsg = e.getMessage()
            + "\nAt line=" + e.getLineNumber()
            + ", column=" + col + ":\n"
            + serialized.substring(Math.max(0, col - 100),
                                   Math.min(col + 100, serialized.length()));
        fail(errMsg);
    }

    public void testValidation() throws Exception {
        Game game = ServerTestHelper.startServerGame(getTestMap(true));

        Colony colony = getStandardColony(6);
        Player player = game.getPlayerByNationId("model.nation.dutch");

        ServerTestHelper.newTurn();
        ServerTestHelper.newTurn();

        // A large fort must validate too (2026-12-13).
        net.sf.freecol.server.model.ServerPlayer sp
            = (net.sf.freecol.server.model.ServerPlayer)player;
        Fort fort = sp.csBuildFort(game.getMap().getTile(14, 4),
            new java.util.Random(1), new net.sf.freecol.common.networking.ChangeSet());
        sp.csUpgradeFort(fort, new net.sf.freecol.common.networking.ChangeSet());
        assertTrue(game.serialize().contains("<fort "));

        String serialized = null;
        try {
            Validator validator = buildValidator("schema/data/data-game.xsd");
            serialized = game.serialize();
            validator.validate(new StreamSource(new StringReader(serialized)));
        } catch (SAXParseException e) {
            int col = e.getColumnNumber();
            String errMsg = e.getMessage()
                + "\nAt line=" + e.getLineNumber()
                + ", column=" + col + ":\n";
            if (serialized != null) {
                errMsg += serialized.substring(Math.max(0, col - 100),
                                               Math.min(col + 100, serialized.length()));
            }
            fail(errMsg);
        }

        ServerTestHelper.stopServerGame();
    }

    public void testStandardMaps() throws Exception {
        for (String name : FreeColTestCase.STANDARD_MAPS) {
            validateMap(name);
        }
    }

    public void testStringTemplate() throws Exception {

        StringTemplate t1 = StringTemplate.template("model.goods.goodsAmount")
            .add("%goods%", "model.goods.food.name")
            .addName("%amount%", "100");
        StringTemplate t2 = StringTemplate.template("model.goods.goodsAmount")
            .addAmount("%amount%", 50)
            .addStringTemplate("%goods%", t1);

        Game game = getGame();
        Player player = game.getPlayerByNationId("model.nation.dutch");

        try {
            Validator validator = buildValidator("schema/data/data-stringTemplate.xsd");
            validator.validate(buildSource(t2));
        } catch (SAXParseException e){
            String errMsg = e.getMessage()
                + " at line=" + e.getLineNumber()
                + " column=" + e.getColumnNumber();
            fail(errMsg);
        }
    }

    public void testSpecification() throws Exception {
        try {
            String filename = "test/data/specification.xml";
            Validator validator = buildValidator("schema/specification-schema.xsd");
            FileOutputStream fos = new FileOutputStream(filename);
            try (FreeColXMLWriter xw = new FreeColXMLWriter(fos, null, false)) {
                spec().toXML(xw);
            } catch (IOException ioe) {
                fail(ioe.getMessage());
            }

            validator.validate(new StreamSource(new FileReader(filename)));
        } catch (SAXParseException e) {
            String errMsg = e.getMessage()
                + " at line=" + e.getLineNumber()
                + " column=" + e.getColumnNumber();
            fail(errMsg);
        }

    }

    public void testDifficulty() throws Exception {
        Specification spec1 = null;
        Specification spec2 = null;
        spec1 = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        spec1.applyDifficultyLevel("model.difficulty.veryEasy");
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave())) {
            spec1.toXML(xw);
        } catch (IOException ioe) {
            fail(ioe.getMessage());
        }
        spec2 = new Specification(new ByteArrayInputStream(sw.toString().getBytes()));

        assertNotNull(spec1);
        assertNotNull(spec2);

        OptionGroup level1 = spec1.getDifficultyOptionGroup();
        OptionGroup level2 = spec2.getDifficultyOptionGroup();
        assertNotNull(level1);
        assertNotNull(level2);
        assertEquals(level1.getId(), level2.getId());

        try {
            int increment1 = spec1.getInteger(GameOptions.CROSSES_INCREMENT);
            int increment2 = spec2.getInteger(GameOptions.CROSSES_INCREMENT);
            assertEquals(increment1, increment2);
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    public void testCustomizedGameOptionsSurvivePreparationAndReload() throws Exception {
        String[] toggles = {
            GameOptions.TELEPORT_REF, GameOptions.VICTORY_DEFEAT_REF,
            GameOptions.VICTORY_DEFEAT_EUROPEANS, GameOptions.VICTORY_DEFEAT_HUMANS,
            GameOptions.FOG_OF_WAR, GameOptions.EXPLORATION_POINTS,
            GameOptions.AMPHIBIOUS_MOVES, GameOptions.EMPTY_TRADERS,
            GameOptions.ENHANCED_MISSIONARIES, GameOptions.BELL_ACCUMULATION_CAPPED,
            GameOptions.CAPTURE_UNITS_UNDER_REPAIR, GameOptions.CUSTOM_IGNORE_BOYCOTT,
            GameOptions.DISEMBARK_IN_COLONY, GameOptions.EXPERTS_HAVE_CONNECTIONS,
            GameOptions.FOUND_COLONY_DURING_REBELLION, GameOptions.SAVE_PRODUCTION_OVERFLOW,
            GameOptions.ALLOW_STUDENT_SELECTION
        };
        for (String rules : new String[] { "classic", "freecol" }) {
            for (boolean enabled : new boolean[] { false, true }) {
                Specification original = FreeColRules.getFreeColRulesFile(rules).getSpecification();
                for (String key : toggles) original.getGameOptions().setBoolean(key, enabled);
                original.getGameOptions().setInteger(GameOptions.TURNS_TO_SAIL, 7);
                OptionGroup custom = original.getDifficultyOptionGroup("model.difficulty.custom");
                custom.getOptionGroup("model.difficulty.immigration")
                    .setInteger(GameOptions.CROSSES_INCREMENT, 9);
                original.prepare(null, custom);
                StringWriter xml = new StringWriter();
                try (FreeColXMLWriter writer = new FreeColXMLWriter(xml,
                        FreeColXMLWriter.WriteScope.toSave())) {
                    original.toXML(writer);
                }
                Specification restored = new Specification(new ByteArrayInputStream(
                    xml.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                for (String key : toggles) {
                    assertEquals(rules + ": prepared " + key, enabled, original.getBoolean(key));
                    assertEquals(rules + ": reloaded " + key, enabled, restored.getBoolean(key));
                }
                assertEquals(7, restored.getInteger(GameOptions.TURNS_TO_SAIL));
                assertEquals(9, restored.getInteger(GameOptions.CROSSES_INCREMENT));
            }
        }
    }

    public void testGeneratedLists() throws Exception {
        Specification spec1 = null;
        Specification spec2 = null;
        spec1 = FreeColRules.getFreeColRulesFile("classic").getSpecification();
        spec1.applyDifficultyLevel("model.difficulty.veryEasy");
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave(), false)) {
            spec1.toXML(xw);
        } catch (IOException ioe) {
            fail(ioe.getMessage());
        }
        spec2 = new Specification(new ByteArrayInputStream(sw.toString().getBytes()));

        List<GoodsType> food1 = spec1.getFoodGoodsTypeList();
        List<GoodsType> food2 = spec2.getFoodGoodsTypeList();
        assertEquals(food1.size(), food2.size());
        assertEquals(food1.get(0).getId(), food2.get(0).getId());

        List<GoodsType> farmed1 = spec1.getFarmedGoodsTypeList();
        List<GoodsType> farmed2 = spec2.getFarmedGoodsTypeList();
        assertEquals(farmed1.size(), farmed2.size());
        assertEquals(farmed1.get(0).getId(), farmed2.get(0).getId());
    }

    /** Which goods natives gather goes into saves and to clients. */
    public void testNativeGathered() throws Exception {
        net.sf.freecol.common.io.FreeColModFile.loadMods();
        final Specification spec1 = FreeColRules.getFreeColRulesFile("freecol").getSpecification();
        spec1.applyDifficultyLevel("model.difficulty.medium");
        assertFalse(spec1.getGoodsType("model.goods.furs").isNativeGathered());
        spec1.loadMods(List.of(net.sf.freecol.common.io.FreeColModFile.getFreeColModFile("africa")));
        StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toSave())) {
            spec1.toXML(xw);
        }
        final Specification spec2 = new Specification(new ByteArrayInputStream(
            sw.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        for (String id : List.of("gold", "ivory", "salt", "spices")) {
            assertTrue(id, spec2.getGoodsType("model.goods." + id).isNativeGathered());
        }
        assertFalse(spec2.getGoodsType("model.goods.furs").isNativeGathered());
    }
}
