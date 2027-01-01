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

package net.sf.freecol.common.networking;

import java.util.List;
import java.util.stream.Collectors;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Action;
import net.sf.freecol.common.model.TradeTalk.Answer;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.ai.AIPlayer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The message sent when Europeans and natives talk about trade: an action
 * to the server, an answer from it.
 */
public class TradeTalkMessage extends ObjectMessage {

    public static final String TAG = "tradeTalk";
    private static final String ACTION_TAG = "action";
    private static final String ANSWER_TAG = "answer";
    private static final String MAXIMUM_PATIENCE_TAG = "maximumPatience";
    private static final String OURS_TAG = "ours";
    private static final String OUR_STOCK_TAG = "ourStock";
    private static final String PATIENCE_TAG = "patience";
    private static final String SETTLEMENT_TAG = "settlement";
    private static final String TALKER_TAG = "talker";
    private static final String THEIRS_TAG = "theirs";
    private static final String THEIR_STOCK_TAG = "theirStock";
    private static final String UNIT_TAG = "unit";
    private static final String WANTED_TAG = "wanted";


    /**
     * Create a message to the server.
     *
     * @param action What the player does.
     * @param talk The {@code TradeTalk} with what is on the table.
     */
    public TradeTalkMessage(Action action, TradeTalk talk) {
        super(TAG, ACTION_TAG, action.toString(),
              UNIT_TAG, talk.getUnit().getId(),
              SETTLEMENT_TAG, talk.getSettlement().getId(),
              TALKER_TAG, talk.getTalker().getId(),
              OURS_TAG, talk.getOurs().write(),
              THEIRS_TAG, talk.getTheirs().write());
    }

    /**
     * Create a message from the server.
     *
     * @param talk The {@code TradeTalk} with its answer.
     */
    public TradeTalkMessage(TradeTalk talk) {
        super(TAG, ANSWER_TAG, talk.getAnswer().toString(),
              UNIT_TAG, talk.getUnit().getId(),
              SETTLEMENT_TAG, talk.getSettlement().getId(),
              TALKER_TAG, talk.getTalker().getId(),
              OURS_TAG, talk.getOurs().write(),
              THEIRS_TAG, talk.getTheirs().write(),
              OUR_STOCK_TAG, talk.getOurStock().write(),
              THEIR_STOCK_TAG, talk.getTheirStock().write(),
              WANTED_TAG, wanted(talk.getWanted()),
              PATIENCE_TAG, String.valueOf(talk.getPatience()),
              MAXIMUM_PATIENCE_TAG, String.valueOf(talk.getMaximumPatience()));
    }

    /**
     * Create a new {@code TradeTalkMessage} from a stream.
     *
     * @param game The {@code Game} to read within.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public TradeTalkMessage(Game game, FreeColXMLReader xr) throws XMLStreamException {
        super(TAG, xr, ACTION_TAG, ANSWER_TAG, UNIT_TAG, SETTLEMENT_TAG,
              TALKER_TAG, OURS_TAG, THEIRS_TAG, OUR_STOCK_TAG,
              THEIR_STOCK_TAG, WANTED_TAG, PATIENCE_TAG, MAXIMUM_PATIENCE_TAG);

        readUnknown(TAG, game, xr);
    }

    /**
     * Send the trader along if the player does not know him.
     *
     * @param unit The {@code Unit} that trades.
     * @param player The {@code Player} to tell.
     * @return This message.
     */
    public TradeTalkMessage tell(Unit unit, Player player) {
        addUnknown(unit, player);
        return this;
    }


    private static String wanted(List<GoodsType> types) {
        return new Side(types.stream().map(gt -> new AbstractGoods(gt, 1))
            .collect(Collectors.toList()), 0).write();
    }

    private Side getSide(Game game, String tag) {
        return Side.read(game.getSpecification(), getStringAttribute(tag));
    }

    private TradeTalk getTalk(Game game, Unit unit, Settlement settlement) {
        final TradeTalk talk = new TradeTalk(unit, settlement,
            getSide(game, OURS_TAG), getSide(game, THEIRS_TAG));
        talk.setTalker(game.getFreeColGameObject(
                getStringAttribute(TALKER_TAG), Player.class));
        talk.setAnswer(getEnumAttribute(ANSWER_TAG, Answer.class, (Answer)null));
        talk.setStocks(getSide(game, OUR_STOCK_TAG),
                       getSide(game, THEIR_STOCK_TAG));
        for (AbstractGoods ag : getSide(game, WANTED_TAG).getGoods()) {
            talk.getWanted().add(ag.getType());
        }
        talk.setPatience(getIntegerAttribute(PATIENCE_TAG, 0),
                         getIntegerAttribute(MAXIMUM_PATIENCE_TAG, 0));
        return talk;
    }

    /** The talk as told to a player, or null if it makes no sense. */
    private TradeTalk getTold(Game game) {
        final Unit unit = findUnit(game, getStringAttribute(UNIT_TAG));
        final Settlement settlement = game.getFreeColGameObject(
            getStringAttribute(SETTLEMENT_TAG), Settlement.class);
        if (unit == null || settlement == null) return null;
        final TradeTalk talk = getTalk(game, unit, settlement);
        return (talk.getAnswer() == null) ? null : talk;
    }


    /**
     * {@inheritDoc}
     */
    public MessagePriority getPriority() {
        return Message.MessagePriority.LATE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void aiHandler(FreeColServer freeColServer, AIPlayer aiPlayer) {
        final TradeTalk talk = getTold(freeColServer.getGame());
        if (talk != null) aiPlayer.tradeTalkHandler(talk);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        final TradeTalk talk = getTold(freeColClient.getGame());
        if (talk != null) igc(freeColClient).tradeTalkHandler(talk);
        clientGeneric(freeColClient);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final Game game = freeColServer.getGame();
        final Action action = getEnumAttribute(ACTION_TAG, Action.class,
                                               (Action)null);
        final Unit unit = game.getFreeColGameObject(
            getStringAttribute(UNIT_TAG), Unit.class);
        final Settlement settlement = game.getFreeColGameObject(
            getStringAttribute(SETTLEMENT_TAG), Settlement.class);
        if (action == null || unit == null || settlement == null) {
            return serverPlayer.clientError("Bad trade talk: " + action + ","
                + getStringAttribute(UNIT_TAG) + ","
                + getStringAttribute(SETTLEMENT_TAG));
        }
        return igc(freeColServer).tradeTalk(serverPlayer, action,
            getTalk(game, unit, settlement));
    }
}
