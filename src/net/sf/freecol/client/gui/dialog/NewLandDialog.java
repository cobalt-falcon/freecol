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
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;


/**
 * The dialog to name the new land at the first landing: its name and the
 * adjective that goes with it, such as Nieuw-Nederland and Nieuw-Nederlandse.
 */
public final class NewLandDialog extends FreeColInputDialog<List<String>> {

    /** The width of the question. */
    private static final int COLUMNS = 26;

    private final JTextField name, adjective;


    /**
     * Create the dialog.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param nationId The nation that landed.
     * @param defaultName The name to offer.
     * @param defaultAdjective Its adjective.
     */
    public NewLandDialog(FreeColClient freeColClient, JFrame frame,
                         String nationId, String defaultName,
                         String defaultAdjective) {
        super(freeColClient, frame);

        this.name = new JTextField(defaultName);
        this.name.setName("newLand.name");
        this.name.setOpaque(false);
        this.name.selectAll(); // Typing replaces the present name
        this.adjective = new JTextField(defaultAdjective);
        this.adjective.setName("newLand.adjective");
        this.adjective.setOpaque(false);
        followName(nationId, this.name, this.adjective);

        JPanel panel = new JPanel(new MigLayout("wrap 2, insets 0, gapy 8",
                                                "[][grow, fill]")) {
                @Override
                public void requestFocus() {
                    NewLandDialog.this.name.requestFocus();
                }
            };
        panel.setOpaque(false);
        panel.add(Utility.localizedTextArea(
            StringTemplate.key("newLand.text"), COLUMNS), "span, growx");
        panel.add(Utility.localizedLabel("nationalIdentity.countryName"));
        panel.add(this.name);
        panel.add(Utility.localizedLabel("nationalIdentity.nationName"));
        panel.add(this.adjective);

        List<ChoiceItem<List<String>>> c = choices();
        c.add(new ChoiceItem<>(Messages.message("ok"), (List<String>)null)
            .okOption().defaultOption());
        initializeDialog(frame, DialogType.PLAIN, false, panel, null, c);

        addWindowFocusListener(new WindowAdapter() {
                @Override
                public void windowGainedFocus(WindowEvent we) {
                    NewLandDialog.this.name.requestFocusInWindow();
                    removeWindowFocusListener(this);
                }
            });
    }

    /**
     * Keep an adjective in step with the name of a land, as long as it is
     * the usual one of that name and not one the player typed.
     *
     * @param nationId The nation that uses the name.
     * @param name The field with the name.
     * @param adjective The field with the adjective.
     */
    public static void followName(String nationId, JTextField name,
                                  JTextField adjective) {
        name.getDocument().addDocumentListener(new DocumentListener() {
                private String usual = usual();

                private String usual() {
                    return Messages.getLandAdjective(nationId,
                                                     name.getText().strip());
                }

                private void update() {
                    final String old = this.usual;
                    this.usual = usual();
                    if (adjective.getText().strip().equals(old)) {
                        adjective.setText(this.usual);
                    }
                }

                @Override
                public void insertUpdate(DocumentEvent e) { update(); }

                @Override
                public void removeUpdate(DocumentEvent e) { update(); }

                @Override
                public void changedUpdate(DocumentEvent e) {}
            });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<String> getInputValue() {
        return List.of(this.name.getText().strip(),
                       this.adjective.getText().strip());
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestFocus() {
        this.name.requestFocus();
    }
}
