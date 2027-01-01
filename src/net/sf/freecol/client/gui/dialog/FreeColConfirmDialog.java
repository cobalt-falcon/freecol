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

import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.client.gui.plaf.FreeColOptionPaneUI;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;


/**
 * A simple modal ok/cancel dialog.
 */
public class FreeColConfirmDialog extends FreeColDialog<Boolean> {

    /**
     * Internal constructor.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     */
    protected FreeColConfirmDialog(FreeColClient freeColClient, JFrame frame) {
        super(freeColClient, frame);
    }

    /**
     * Create a new {@code FreeColConfirmDialog} with a text and a
     * ok/cancel option.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param modal True if this dialog should be modal.
     * @param tmpl A {@code StringTemplate} to explain the choice.
     * @param icon An optional icon to display.
     * @param okKey A key for the text displayed on the "ok"-button.
     * @param cancelKey A key for the text displayed on the "cancel"-button.
     */
    public FreeColConfirmDialog(FreeColClient freeColClient, JFrame frame,
                                boolean modal, StringTemplate tmpl,
                                ImageIcon icon,
                                String okKey, String cancelKey) {
        this(freeColClient, frame);

        JPanel content = new JPanel(new MigLayout(
                "wrap 1, insets 12 20 4 20", "[grow,fill]", ""));
        content.setOpaque(false);

        String title = null;
        switch (tmpl.getId()) {
        case "quitDialog.areYouSure.text": title = "quitAction.name"; break;
        case "stopCurrentGame.text": title = "stopCurrentGame.yes"; break;
        case "retireDialog.areYouSure.text": title = "retireAction.name"; break;
        default: break;
        }
        if (title != null) {
            content.setName("FreeCol.exitConfirmation");
            content.putClientProperty(FreeColOptionPaneUI.SCROLL_BUTTONS, Boolean.TRUE);
            content.setLayout(new MigLayout("wrap 1, insets 16 24 10 24, gapy 10", "[340:340:440,fill]", ""));
            JLabel logo = new JLabel(new ImageIcon(ImageLibrary.getUnscaledImage("image.mainmenu.title")));
            logo.setName("exitConfirmation.logo");
            logo.setHorizontalAlignment(JLabel.CENTER);
            content.add(logo, "alignx center");
            JLabel heading = Utility.localizedHeader(title, Utility.FONTSPEC_TITLE);
            heading.setHorizontalAlignment(JLabel.CENTER);
            heading.setForeground(ImageLibrary.getColor("color.palette.Gold"));
            content.add(heading, "alignx center");
            String text = Messages.message(tmpl).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\n", "<br>");
            JLabel message = new JLabel("<html><div style='width:280px;text-align:center'>" + text + "</div></html>", JLabel.CENTER);
            message.setName("exitConfirmation.message");
            message.setForeground(ImageLibrary.getColor("color.palette.Gold"));
            content.add(message, "alignx center, gaptop 2, gapbottom 8");
            initializeConfirmDialog(frame, modal, content, null, okKey, cancelKey, DialogType.PLAIN);
            getRootPane().setBorder(FreeColImageBorder.mainMenuBorder);
            pack();
            return;
        }

        JTextArea message = Utility.localizedTextArea(tmpl);
        message.setForeground(ImageLibrary.getColor("color.palette.Gold"));
        message.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        content.add(message, "growx");

        initializeConfirmDialog(frame, modal, content,
                                icon, okKey, cancelKey, DialogType.PLAIN);

        // Dialog initialization makes nested components transparent.
        message.setOpaque(true);

        // The height of the text is only known when its width is.
        message.invalidate();
        pack();
        setLocationRelativeTo(frame);
    }


    /**
     * Initialize this confirm dialog.
     *
     * @param frame The owner frame.
     * @param modal True if this dialog should be modal.
     * @param jc The object that explains the choice for the user.
     * @param icon An optional icon to display.
     * @param okKey The text displayed on the "ok"-button.
     * @param cancelKey The text displayed on the "cancel"-button.
     */
    protected final void initializeConfirmDialog(JFrame frame, boolean modal,
                                                 JComponent jc, ImageIcon icon,
                                                 String okKey, String cancelKey) {
        initializeConfirmDialog(frame, modal, jc, icon,
                                okKey, cancelKey, DialogType.QUESTION);
    }

    private void initializeConfirmDialog(JFrame frame, boolean modal,
                                         JComponent jc, ImageIcon icon,
                                         String okKey, String cancelKey,
                                         DialogType type) {
        List<ChoiceItem<Boolean>> c = choices();
        c.add(new ChoiceItem<>(Messages.message(okKey), Boolean.TRUE)
            .okOption());
        c.add(new ChoiceItem<>(Messages.message(cancelKey), Boolean.FALSE)
            .cancelOption().defaultOption());

        initializeDialog(frame, type, modal, jc, icon, c);
    }
}
