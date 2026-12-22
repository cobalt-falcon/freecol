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

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.images.WaxSealImageCreator;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.client.gui.panel.FreeColParchmentPanel;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Monarch.MonarchAction;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.resources.ResourceManager;


/**
 * This panel is used to show monarch actions.
 *
 * Generally monarch actions require a choice to accept or reject, but
 * some do not.  Therefore the value of the dialog is boolean, but
 * there may not be a meaningful accept option in some cases.  This
 * prevents just extending FreeColConfirmDialog. 
 */
public final class MonarchDialog extends FreeColDialog<Boolean> {

    /**
     * Creates a dialog to handle monarch interactions.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param action The {@code MonarchAction} the monarch is performing.
     * @param template The {@code StringTemplate} describing the action.
     * @param monarchKey The resource key for the monarch image.
     */
    public MonarchDialog(FreeColClient freeColClient, JFrame frame,
            MonarchAction action, StringTemplate template, String monarchKey) {
        super(freeColClient, frame);

        final ImageLibrary lib = getImageLibrary();
        final String messageId = action.getTextKey();
        if (!Messages.containsKey(messageId)) {
            throw new IllegalStateException("Unrecognized monarch action: "
                + action);
        }
        String yesId = action.getYesKey();
        if (!Messages.containsKey(yesId)) yesId = null;        
        String noId = action.getNoKey();
        if (!Messages.containsKey(noId)) noId = "close";

        String hdrKey = action.getHeaderKey();
        if (!Messages.containsKey(hdrKey)) {
            hdrKey = "monarchDialog.default";
        }
        final float scale = lib.getScaleFactor();
        final Color ink = ResourceManager.getColor(
                "color.palette.BrownDarkest", new Color(0x1d130d));

        JLabel header = Utility.localizedHeaderLabel(hdrKey,
                SwingConstants.CENTER, Utility.FONTSPEC_SUBTITLE);
        header.setFont(header.getFont().deriveFont(header.getFont().getSize2D() * 1.10f));
        header.setForeground(ink);
        header.setOpaque(false);

        JTextArea text = (template == null)
                ? Utility.localizedTextArea(messageId, 42)
                : Utility.localizedTextArea(StringTemplate.copy(messageId, template), 42);
        text.setFont(text.getFont().deriveFont(text.getFont().getSize2D() * 1.15f));
        text.setForeground(ink);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);

        // The source parchment is high resolution; use smaller fixed corners here.
        FreeColParchmentPanel letter = new FreeColParchmentPanel(lib, "title",
                new MigLayout("wrap 1, aligny top, insets 0 12 12 12, gapy 12",
                        "[grow,fill]", "[top][top][top]"),
                0.5f);

        // The decorative top edge is wider than the required text margin.
        // Adjust the content inset without changing the parchment artwork.
        final Insets letterInsets = letter.getInsets();
        letter.setBorder(BorderFactory.createEmptyBorder(
                letter.getShadowPadding() + Math.round(24 * scale),
                letterInsets.left, letterInsets.bottom, letterInsets.right));
        letter.add(header, "alignx center, top");
        letter.add(text, "growx, wmin 0, top");
        // Keep space for the overlapping wax seal below the message.
        //letter.add(new JLabel(), "h " + Math.round(65 * scale) + "px!");

        // The seal is selected once, rather than on every repaint.
        // Use the european seal for monarch messages.
        JLabel seal = new JLabel(new ImageIcon(WaxSealImageCreator.getImage(lib, getRefSealKey())));
        seal.setOpaque(false);
        final Dimension sealSize = seal.getPreferredSize();
        final int shadow = letter.getShadowPadding();
        //final int overhang = sealSize.height / 2;
		final int overhang = Math.round(sealSize.height * 0.40f);
        final int extraHeight = Math.max(0, overhang - shadow);
        final int sealMargin = Math.round(35 * scale);

        // Reserve enough space below the text for the higher seal.
        final int sealSpace = Math.max(Math.round(65 * scale),
                shadow + sealSize.height - overhang - letter.getInsets().bottom);
        letter.add(new JLabel(), "h " + sealSpace + "px!");

        // The parchment and seal share a layer, allowing the seal to extend
        // beyond the visible paper without being clipped by the panel.
        JLayeredPane letterLayer = new JLayeredPane() {
            private Dimension layerSize(Dimension size) {
                return new Dimension(Math.max(size.width,
                        2 * shadow + sealMargin + sealSize.width),
                        size.height + extraHeight);
            }

            @Override
            public Dimension getPreferredSize() {
                return layerSize(letter.getPreferredSize());
            }

            @Override
            public Dimension getMinimumSize() {
                return layerSize(letter.getMinimumSize());
            }

            @Override
            public void doLayout() {
                final int letterWidth = getWidth();
                final int letterHeight = Math.max(0, getHeight() - extraHeight);
                letter.setBounds(0, 0, letterWidth, letterHeight);
                final int sealX = Math.max(0,
                        letterWidth - shadow - sealMargin - sealSize.width);
                final int sealY = Math.max(0,
                        letterHeight - shadow - sealSize.height + overhang);
                seal.setBounds(sealX, sealY, sealSize.width, sealSize.height);
            }
        };
        letterLayer.setOpaque(false);
        letterLayer.add(letter, JLayeredPane.DEFAULT_LAYER);
        letterLayer.add(seal, JLayeredPane.PALETTE_LAYER);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER,
                Math.max(4, Math.round(8 * scale)), 0));
        buttonRow.setOpaque(false);
        if (action == MonarchAction.RAISE_TAX_ACT
                || action == MonarchAction.RAISE_TAX_WAR) {
            JButton helpButton = Utility.localizedButton("help");
            helpButton.addActionListener((ActionEvent ae) ->
                    getGUI().showColopediaPanel("colopedia.concepts.taxes"));
            buttonRow.add(helpButton);
        }

        JPanel rightPanel = new MigPanel(new MigLayout(
                "wrap 1, insets 0, gapy 8", "[grow,fill]"));
        rightPanel.setOpaque(false);
        rightPanel.add(letterLayer, "growx");
        rightPanel.add(buttonRow, "growx, alignx center");

        JLabel portrait = new JLabel(new ImageIcon(ImageLibrary.getMonarchImage(monarchKey)));
        // Align the picture frame with the visible parchment, not its shadow.
        portrait.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(letter.getShadowPadding(), 0, 0, 0),
                FreeColImageBorder.eventsBorder));

        JPanel panel = new MigPanel(new MigLayout(
                "insets 10, gapx 12", "[][grow,fill]", "[top]"));
        panel.setOpaque(false);
        panel.add(portrait, "top");
        panel.add(rightPanel, "top, growx");

        List<ChoiceItem<Boolean>> c = choices();
        if (yesId != null) {
            c.add(new ChoiceItem<>(Messages.message(yesId), Boolean.TRUE)
                .okOption());
        }
        c.add(new ChoiceItem<>(Messages.message(noId), Boolean.FALSE)
            .cancelOption().defaultOption());

        // Keep FreeCol's normal option handling; only relocate its real buttons.
        initializeDialog(frame, DialogType.PLAIN, false, panel, null, c);

        // Replace the default dialog outline with the existing graphic frame.
        JOptionPane optionPane = (JOptionPane) SwingUtilities.getAncestorOfClass(
                JOptionPane.class, panel);
        if (optionPane != null) {
            optionPane.setBorder(FreeColImageBorder.panelWithoutShadowBorder);
        }

        Container footer = findButtonArea(getContentPane());
        if (footer != null) {
            List<JButton> buttons = new ArrayList<>();
            collectButtons(footer, buttons);
            if (!buttons.isEmpty()) {
                // Restore each button's natural width instead of the equal widths
                // assigned by FreeColOptionPaneUI.
                for (JButton button : buttons) {
                    button.setPreferredSize(null);
                    button.setMinimumSize(null);
                    buttonRow.add(button);
                }
                footer.getParent().remove(footer);
            }
        }
        pack();
        setLocationRelativeTo(frame);
    }

    private String getRefSealKey() {
        final String nationId = getMyPlayer().getNationId();
        final int dot = nationId.lastIndexOf('.');
        final String suffix = (dot >= 0) ? nationId.substring(dot + 1) : nationId;
        return "image.country.seal." + suffix + "_european";
    }

    private static Container findButtonArea(Container parent) {
        for (Component component : parent.getComponents()) {
            if (component instanceof Container) {
                if ("OptionPane.buttonArea".equals(component.getName())) {
                    return (Container) component;
                }
                Container result = findButtonArea((Container) component);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void collectButtons(Container parent, List<JButton> buttons) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JButton) {
                buttons.add((JButton) component);
            } else if (component instanceof Container) {
                collectButtons((Container) component, buttons);
            }
        }
    }
}
