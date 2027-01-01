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
import java.util.Locale;

import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Turn;


/**
 * The people who bring the information messages.  The kind of message
 * decides who comes.  The most important first:
 * he speaks when there are several messages.
 *
 * The picture is image.flavor.information.NAME, optionally with a variant
 * for the time: NAME.rebel in the war of independence, and NAME.early
 * before the seasons split (1600).  A nation can have its own picture, in
 * the base data or a mod: officer_pirates.png next to officer.png (see
 * ImageLibrary.getNationKey).
 */
public enum Adviser {
    /** Battles and the fate of units. */
    OFFICER,
    /** Goods, prices and gold. */
    MERCHANT,
    /** Buildings. */
    CRAFTSMAN,
    /** Ships and arrivals. */
    SKIPPER,
    /** Government, diplomacy, explanations and all else. */
    SCHOLAR;

    private static final String KEY = "image.flavor.information.";


    /**
     * Get the adviser for a message.
     *
     * @param message The message, a {@code ModelMessage} or another
     *     {@code StringTemplate}.
     * @return The {@code Adviser} who brings it.
     */
    public static Adviser get(StringTemplate message) {
        final String id = (message == null || message.getId() == null) ? ""
            : message.getId();
        if (startsWith(id, "info.notEnoughGold", "payArrears.",
                "payForBuilding.", "trade.", "tradeRoute.")) return MERCHANT;
        if (startsWith(id, "model.colony.unbuildable",
                "model.colony.cannotBuild", "model.colony.buildNeedPop",
                "model.building.", "noAddReason.")
            && !id.startsWith("model.building.unitEducated")
            && !id.startsWith("model.building.noStudent")
            && !id.startsWith("model.building.noInput")
            && !id.startsWith("model.building.notEnoughInput")) return CRAFTSMAN;
        if (startsWith(id, "move.noAccessWar", "move.noAttackWater",
                "combat.", "model.fort.")
            && !id.startsWith("combat.tradeRouteSuspended")
            && !id.startsWith("move.noAccessWater")
            && !id.startsWith("model.fort.upgraded")) return OFFICER;
        if (startsWith(id, "move.noAccessBeached", "move.noAccessWater",
                "move.noTile")) return SKIPPER;
        // Hunger is a matter for the government
        if (startsWith(id, "model.colony.colonistStarved",
                "model.colony.colonyStarved")) return SCHOLAR;
        if (!(message instanceof ModelMessage)) return SCHOLAR;

        switch (((ModelMessage)message).getMessageType()) {
        case COMBAT_RESULT: case UNIT_LOST: case UNIT_DEMOTED:
            return OFFICER;
        case MARKET_PRICES: case GOODS_MOVEMENT: case MISSING_GOODS:
        case WAREHOUSE_CAPACITY: case GIFT_GOODS:
            return MERCHANT;
        case BUILDING_COMPLETED:
            return CRAFTSMAN;
        case UNIT_ARRIVED: case UNIT_REPAIRED:
            return SKIPPER;
        default:
            return SCHOLAR;
        }
    }

    /**
     * Get the adviser for several messages: that of the most important.
     *
     * @param messages The messages.
     * @return The {@code Adviser} who brings them.
     */
    public static Adviser get(List<? extends StringTemplate> messages) {
        Adviser ret = SCHOLAR;
        for (StringTemplate message : messages) {
            final Adviser a = get(message);
            if (a.compareTo(ret) < 0) ret = a;
        }
        return ret;
    }

    private static boolean startsWith(String id, String... prefixes) {
        for (String prefix : prefixes) if (id.startsWith(prefix)) return true;
        return false;
    }

    /**
     * Get the resource keys of the picture of this adviser.
     *
     * @param player The {@code Player} to advise, if any.
     * @return The keys, the best first.
     */
    public List<String> getImageKeys(Player player) {
        final String key = KEY + name().toLowerCase(Locale.ROOT);
        final Game game = (player == null) ? null : player.getGame();
        final String variant = (player == null) ? null
            : (player.isRebel()) ? ".rebel"
            : (game != null && game.getTurn() != null
                && game.getTurn().getYear() < Turn.getSeasonYear()) ? ".early"
            : null;
        final String last = KEY + "scholar";
        return (variant == null) ? List.of(key, last)
            : List.of(key + variant, key, last);
    }
}
