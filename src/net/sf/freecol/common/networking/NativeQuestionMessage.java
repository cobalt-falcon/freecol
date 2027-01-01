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

package net.sf.freecol.common.networking;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.NativeQuestion;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * Others ask something of a native nation that somebody plays: land, a
 * mission, a warrior, tribute, a treaty (2026-12-31).  The player answers
 * with the same message, without the text and with a result.
 */
public class NativeQuestionMessage extends ObjectMessage {

    public static final String TAG = "nativeQuestion";
    private static final String KIND_TAG = "kind";
    private static final String QUESTION_TAG = "question";
    private static final String RESULT_TAG = "result";
    private static final String TILE_TAG = "tile";


    /**
     * Create a new question.
     *
     * @param question What identifies the question.
     * @param kind What it is about.
     * @param tile The {@code Tile} to show, or null.
     * @param text The question.
     */
    public NativeQuestionMessage(String question, NativeQuestion.Kind kind,
                                 Tile tile, StringTemplate text) {
        super(TAG, QUESTION_TAG, question, KIND_TAG, kind.toString(),
              TILE_TAG, (tile == null) ? null : tile.getId());

        appendChild(text);
    }

    /**
     * Create a new answer.
     *
     * @param question What identifies the question.
     * @param result The answer.
     */
    public NativeQuestionMessage(String question, boolean result) {
        super(TAG, QUESTION_TAG, question, RESULT_TAG, String.valueOf(result));
    }

    /**
     * Create a new {@code NativeQuestionMessage} from a stream.
     *
     * @param game The {@code Game} this message belongs to.
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if the stream is corrupt.
     */
    public NativeQuestionMessage(Game game, FreeColXMLReader xr)
        throws XMLStreamException {
        super(TAG, xr, QUESTION_TAG, KIND_TAG, TILE_TAG, RESULT_TAG);

        StringTemplate text = null;
        while (xr.moreTags()) {
            final String tag = xr.getLocalName();
            if (StringTemplate.TAG.equals(tag) && text == null) {
                text = xr.readFreeColObject(game, StringTemplate.class);
            } else {
                expected(StringTemplate.TAG, tag);
            }
        }
        xr.expectTag(TAG);
        appendChild(text);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public MessagePriority getPriority() {
        return Message.MessagePriority.LATE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void clientHandler(FreeColClient freeColClient) {
        final StringTemplate text = getChild(0, StringTemplate.class);
        final String tile = getStringAttribute(TILE_TAG);
        if (text == null) return;
        igc(freeColClient).nativeQuestionHandler(getStringAttribute(QUESTION_TAG),
            NativeQuestion.Kind.valueOf(getStringAttribute(KIND_TAG)),
            (tile == null) ? null : freeColClient.getGame()
                .getFreeColGameObject(tile, Tile.class), text);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ChangeSet serverHandler(FreeColServer freeColServer,
                                   ServerPlayer serverPlayer) {
        final ChangeSet cs = new ChangeSet();
        // Too late is no error: they left, or the turn is over
        NativeQuestion.csAnswer(serverPlayer, getStringAttribute(QUESTION_TAG),
            Boolean.parseBoolean(getStringAttribute(RESULT_TAG)), cs);
        freeColServer.getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }
}
