/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.dialog;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.List;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;


/**
 * Choose a country to play: a grid of two or three columns, each country
 * as its flag with its name on the line below.
 */
public final class SwitchPlayerDialog extends FreeColDialog<Player> {

    private Player selected = null;

    /**
     * Create the dialog.
     *
     * @param client The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param prompt What the choice is about.
     * @param players The countries to choose from.
     */
    public SwitchPlayerDialog(FreeColClient client, JFrame frame,
                              StringTemplate prompt, List<Player> players) {
        super(client, frame);
        final ChoiceItem<Player> cancel
            = new ChoiceItem<Player>(Messages.message("cancel"), null)
                .cancelOption().defaultOption();
        final ImageLibrary lib = client.getGUI().getFixedImageLibrary();
        final float scale = (lib == null) ? 1f : lib.getScaleFactor();
        final int fh = Math.round(30 * scale), fw = fh * 3 / 2;
        final int columns = (players.size() <= 4) ? 2 : 3;

        JPanel grid = new JPanel(new MigLayout("wrap " + columns
                + ", insets 0, gap 8px 8px, fillx", "[fill, sg country]"));
        grid.setOpaque(false);
        for (Player p : players) {
            JButton card = new JButton(Messages.message(p.getCountryLabel()));
            card.setName("switch." + p.getId());
            card.setVerticalTextPosition(SwingConstants.BOTTOM);
            card.setHorizontalTextPosition(SwingConstants.CENTER);
            card.setIconTextGap(Math.round(4 * scale));
            if (lib != null) {
                BufferedImage flag = lib.getFlatFlagImage(
                    MiniFlagImages.flagKey(p), fw, fh);
                if (flag != null) card.setIcon(new ImageIcon(flag));
            }
            card.setPreferredSize(new Dimension(Math.round(170 * scale),
                                                Math.round(70 * scale)));
            card.addActionListener(ae -> {
                    selected = p;
                    setValue(cancel);
                });
            grid.add(card);
        }

        JPanel panel = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 12px", "[center]"));
        panel.setOpaque(false);
        panel.add(Utility.localizedTextArea(prompt, 34), "growx");
        panel.add(grid);
        initializeDialog(frame, DialogType.PLAIN, true, panel, null,
                         Collections.singletonList(cancel));
    }

    @Override
    public Player getResponse() {
        if (!responded()) return null;
        getValue();
        return selected;
    }
}
