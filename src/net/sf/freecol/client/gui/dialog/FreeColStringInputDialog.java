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

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTextField;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;


/**
 * A simple input dialog to collect a string.
 */
public final class FreeColStringInputDialog extends FreeColInputDialog<String> {

    /** The width of the question and the text field. */
    private static final int COLUMNS = 26;

    /** The text field for the user to set. */
    private final JTextField textField;


    /**
     * Creates a dialog to input a string field.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param modal True if this dialog should be modal.
     * @param tmpl A {@code StringTemplate} to explain the action to the user.
     * @param defaultValue The default value appearing in the text field.
     * @param okKey A key displayed on the "ok"-button.
     * @param cancelKey A key displayed on the optional "cancel"-button.
     */
    public FreeColStringInputDialog(FreeColClient freeColClient, JFrame frame,
                                    boolean modal, StringTemplate tmpl,
                                    String defaultValue,
                                    String okKey, String cancelKey) {
        super(freeColClient, frame);

        textField = new JTextField(defaultValue);
        textField.setOpaque(false);
        textField.selectAll(); // Typing replaces the present name
        JPanel panel = new JPanel(new MigLayout("wrap 1, insets 0, gapy 8",
                                                "[grow, fill]")) {
                @Override
                public void requestFocus() {
                    textField.requestFocus();
                }
            };
        panel.setOpaque(false);

        panel.add(Utility.localizedTextArea(tmpl, COLUMNS));
        panel.add(textField);

        // Enter accepts the text.
        List<ChoiceItem<String>> c = choices();
        c.add(new ChoiceItem<>(Messages.message(okKey), (String)null)
            .okOption().defaultOption());
        if (cancelKey != null) {
            c.add(new ChoiceItem<>(Messages.message(cancelKey), (String)null)
                .cancelOption());
        }
        initializeDialog(frame, DialogType.PLAIN, modal, panel, null, c);

        // Start in the text field, not on the button.
        addWindowFocusListener(new WindowAdapter() {
                @Override
                public void windowGainedFocus(WindowEvent we) {
                    textField.requestFocusInWindow();
                }
            });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getInputValue() {
        return textField.getText();
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestFocus() {
        this.textField.requestFocus();
    }
}
