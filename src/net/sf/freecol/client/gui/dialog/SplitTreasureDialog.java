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

package net.sf.freecol.client.gui.dialog;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Unit;


/**
 * Choose with a slider how to divide a treasure in two.
 */
public final class SplitTreasureDialog extends FreeColInputDialog<Integer> {

    /** The treasure to split. */
    private final Unit unit;

    /** The gold per step of the slider. */
    private final int step;

    /** Divides the treasure, the left part is split off. */
    private final JSlider slider;


    /**
     * Creates the dialog.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param unit The treasure {@code Unit} to split.
     */
    public SplitTreasureDialog(FreeColClient freeColClient, JFrame frame,
                               Unit unit) {
        super(freeColClient, frame);

        this.unit = unit;
        final int total = unit.getTreasureAmount();
        this.step = (total > 1000) ? 100 : (total > 100) ? 10 : 1;
        final int last = (total - 1) / this.step;

        // Start in the middle, with a full hold if possible
        final int hold = Unit.TREASURE_PER_HOLD;
        int start = (total > hold) ? Math.max(1, total / 2 / hold) * hold
            : total / 2;
        this.slider = new JSlider(1, Math.max(1, last),
            Math.max(1, Math.min(last, start / this.step)));
        this.slider.setName("splitTreasure");
        this.slider.setOpaque(false);

        final JLabel first = new JLabel("", JLabel.LEADING);
        final JLabel second = new JLabel("", JLabel.TRAILING);
        final JLabel room = new JLabel(" ", JLabel.CENTER);
        final Runnable show = () -> {
            final int amount = getInputValue();
            first.setText(describe(amount));
            second.setText(describe(total - amount));
            room.setText((unit.canSplitTreasure(amount)) ? " "
                : Messages.message("splitTreasure.noRoom"));
        };
        this.slider.addChangeListener(e -> show.run());
        show.run();

        JPanel panel = new MigPanel(new MigLayout("wrap 2, fillx",
                "[220px,grow,fill][220px,grow,fill]"));
        panel.add(Utility.localizedTextArea(StringTemplate
                .template("splitTreasure.text")
                .addAmount("%amount%", total)), "span, growx");
        panel.add(first);
        panel.add(second);
        panel.add(this.slider, "span, growx");
        panel.add(room, "span, growx");
        panel.setSize(panel.getPreferredSize());

        initializeInputDialog(frame, true, panel, null, "splitTreasure.yes",
                              "cancel");
    }

    /** The gold of a part, and the holds it takes on a ship. */
    private static String describe(int amount) {
        return Messages.message(StringTemplate.template("splitTreasure.part")
            .addAmount("%amount%", amount)
            .addAmount("%holds%", Unit.getTreasureSpace(amount)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Integer getInputValue() {
        return Math.min(this.slider.getValue() * this.step,
                        this.unit.getTreasureAmount() - 1);
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestFocus() {
        this.slider.requestFocus();
    }
}
