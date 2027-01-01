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

package net.sf.freecol.client.gui;

import java.util.List;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.ModelMessage.MessageType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.util.test.FreeColTestCase;


/**
 * Who brings which message.
 */
public class AdviserTest extends FreeColTestCase {

    private static final String KEY = "image.flavor.information.";


    private static ModelMessage message(MessageType type, String id) {
        return new ModelMessage(type, id,
            getGame().getPlayerByNationId("model.nation.dutch"));
    }

    public void testMessages() {
        getStandardGame();
        for (MessageType type : MessageType.values()) {
            assertNotNull(type.toString(), Adviser.get(message(type, "x")));
        }
        assertEquals(Adviser.OFFICER, Adviser.get(message(
            MessageType.COMBAT_RESULT, "combat.unitCaptured.ours")));
        assertEquals(Adviser.MERCHANT, Adviser.get(message(
            MessageType.WAREHOUSE_CAPACITY, "model.colony.warehouseSoonFull")));
        assertEquals(Adviser.MERCHANT, Adviser.get(message(
            MessageType.MISSING_GOODS, "model.building.noInput")));
        assertEquals(Adviser.CRAFTSMAN, Adviser.get(message(
            MessageType.BUILDING_COMPLETED, "model.colony.buildingReady")));
        assertEquals(Adviser.CRAFTSMAN, Adviser.get(message(
            MessageType.WARNING, "model.colony.cannotBuild")));
        assertEquals(Adviser.SKIPPER, Adviser.get(message(
            MessageType.UNIT_ARRIVED, "model.unit.arriveInEurope")));
        assertEquals(Adviser.SCHOLAR, Adviser.get(message(
            MessageType.SONS_OF_LIBERTY, "model.colony.soLIncrease")));
        assertEquals("Hunger", Adviser.SCHOLAR, Adviser.get(message(
            MessageType.UNIT_LOST, "model.colony.colonistStarved")));

        // Without a type
        assertEquals(Adviser.MERCHANT, Adviser.get(StringTemplate.key("info.notEnoughGold")));
        assertEquals(Adviser.OFFICER, Adviser.get(StringTemplate.key("move.noAccessWar")));
        assertEquals(Adviser.SKIPPER, Adviser.get(StringTemplate.key("move.noAccessWater")));
        assertEquals(Adviser.SCHOLAR, Adviser.get(StringTemplate.key("info.notYourTurn")));
        assertEquals(Adviser.SCHOLAR, Adviser.get((StringTemplate)null));

        // The most important speaks for all
        assertEquals(Adviser.OFFICER, Adviser.get(List.of(
            message(MessageType.UNIT_ARRIVED, "a"),
            message(MessageType.COMBAT_RESULT, "b"),
            message(MessageType.MARKET_PRICES, "c"))));
        assertEquals(Adviser.SCHOLAR, Adviser.get(List.<ModelMessage>of()));
    }

    /** The time decides on the picture, not the nation. */
    public void testImages() {
        final Game game = getStandardGame();
        final Player dutch = game.getPlayerByNationId("model.nation.dutch");
        final Player spanish = game.getPlayerByNationId("model.nation.spanish");
        final Turn was = game.getTurn();
        try {
            game.setTurn(new Turn(1));
            for (Adviser a : Adviser.values()) {
                assertEquals(a.getImageKeys(dutch), a.getImageKeys(spanish));
            }
            assertEquals(List.of(KEY + "officer.early", KEY + "officer", KEY + "scholar"),
                Adviser.OFFICER.getImageKeys(dutch));
            game.setTurn(new Turn(Turn.yearToTurn(Turn.getSeasonYear())));
            assertEquals(List.of(KEY + "officer", KEY + "scholar"),
                Adviser.OFFICER.getImageKeys(spanish));
            dutch.changePlayerType(Player.PlayerType.REBEL);
            assertEquals(KEY + "officer.rebel", Adviser.OFFICER.getImageKeys(dutch).get(0));
            assertEquals(KEY + "merchant", Adviser.MERCHANT.getImageKeys(null).get(0));
        } finally {
            game.setTurn(was);
        }
    }
}
