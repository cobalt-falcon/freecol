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

package net.sf.freecol.client.gui.panel;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JTextArea;
import javax.swing.border.Border;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.FreeColObject;
import net.sf.freecol.common.model.Location;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;


/**
 * Information on the shared title parchment, with a separate adviser
 * overlapping its top edge. Only the messages scroll; the adviser and OK stay put.
 */
public class InformationPanel extends FreeColPanel {
    
    /**
     * Creates an information panel that shows the given
     * texts and images, and an "OK" button.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param texts The texts to be displayed in the panel.
     * @param fcos The source {@code FreeColObject}s for the text.
     * @param images The images to be displayed in the panel.
     */
    public InformationPanel(FreeColClient freeColClient, String[] texts,
                            FreeColObject[] fcos, ImageIcon[] images) {
        super(freeColClient, null, new MigLayout(
            "fill, wrap 1, insets 0, gap 0", "[grow,fill]", "[grow,fill][]"));
        setOpaque(false);
        setBorder(null);
        final ImageLibrary lib = getGUI().getFixedImageLibrary();
        final float scale = lib.getScaleFactor();
        final Color ink = ResourceManager.getColor("color.parchment.ink", new Color(0x1d130d));
        Dimension view = getGUI().getMapViewDimension();
        if (view == null || view.width <= 0 || view.height <= 0) view = new Dimension(1280, 800);
        final int width = Math.min(Math.round(620 * scale), Math.max(240, view.width - 50));
        final int heightLimit = Math.max(200, view.height - 60);
        final int gap = Math.max(6, Math.round(10 * scale));

        BufferedImage portrait = lib.getInformationPanelPortrait(getMyPlayer());
        double portraitScale = Math.min(
            Math.min(360 * scale, width * 0.68) / portrait.getWidth(),
            Math.min(230 * scale, heightLimit * 0.36) / portrait.getHeight());
        final Dimension portraitSize = new Dimension(
            Math.max(1, (int)Math.round(portrait.getWidth() * portraitScale)),
            Math.max(1, (int)Math.round(portrait.getHeight() * portraitScale)));
        JLabel adviser = new JLabel(new ImageIcon(ImageUtils.createResizedImage(
            portrait, portraitSize.width, portraitSize.height)));
        adviser.setName("informationAdviser");

        FreeColParchmentPanel paper = new FreeColParchmentPanel(lib, "title",
            new MigLayout("fill, insets 0", "[grow,fill]", "[grow,fill]"), 0.35f);
        paper.setName("informationParchment");
        final int overlap = Math.min(portraitSize.height / 3, Math.round(65 * scale));
        final int protrusion = portraitSize.height - overlap;
        Insets insets = paper.getInsets();
        paper.setBorder(BorderFactory.createEmptyBorder(
            Math.max(insets.top, overlap + gap), insets.left, insets.bottom, insets.right));
        final int contentWidth = Math.max(80, width - insets.left - insets.right);
        final JPanel textPanel = createPanelWithAllContent(texts, fcos, images, gap, ink);
        textPanel.setSize(contentWidth, 1);
        textPanel.doLayout();
        final JScrollPane scrollPane = new JScrollPane(textPanel,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(Math.max(16, Math.round(20 * scale)));
        final int bodyLimit = Math.max(40, heightLimit - protrusion
            - paper.getInsets().top - paper.getInsets().bottom - okButton.getPreferredSize().height - gap);
        scrollPane.setPreferredSize(new Dimension(contentWidth,
            Math.min(Math.max(Math.round(65 * scale), textPanel.getPreferredSize().height), bodyLimit)));
        paper.add(scrollPane, "grow, wmin 0, hmin 0");

        JLayeredPane composition = new JLayeredPane() {
            @Override public Dimension getPreferredSize() {
                return new Dimension(width, paper.getPreferredSize().height + protrusion);
            }
            @Override public Dimension getMinimumSize() {
                return new Dimension(Math.min(width, 240), paper.getInsets().top
                    + paper.getInsets().bottom + protrusion + 40);
            }
            @Override public void doLayout() {
                paper.setBounds(0, protrusion, getWidth(), Math.max(0, getHeight() - protrusion));
                adviser.setBounds((getWidth() - portraitSize.width) / 2, 0,
                    portraitSize.width, portraitSize.height);
            }
        };
        composition.setOpaque(false);
        composition.add(paper, JLayeredPane.DEFAULT_LAYER);
        composition.add(adviser, JLayeredPane.PALETTE_LAYER);
        add(composition, "grow, wmin 0, hmin 0");
        add(okButton, "alignx center, w pref!, gapbottom " + gap + ", h pref!, shrinky 0");
        
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                okButton.doClick();
            }
        });
    }

    private JPanel createPanelWithAllContent(String[] texts, FreeColObject[] fcos,
            ImageIcon[] images, int gap, Color ink) {
        JPanel textPanel = new MessageList();
        textPanel.setOpaque(false);
        for (int i = 0; i < texts.length; i++) {
            JTextArea txt = Utility.getDefaultTextArea(texts[i]);
            txt.setForeground(ink);
            if (images[i] != null) {
                textPanel.add(new JLabel(images[i]));
                textPanel.add(txt, "gapleft " + gap + ", growx, wmin 0");
            } else {
                textPanel.add(txt, "skip, growx, wmin 0");
            }
            StringTemplate disp = displayLabel(fcos[i]);
            if (disp != null) {
                JButton button = Utility.getLinkButton(Messages.message(StringTemplate
                    .template("informationPanel.display")
                    .addStringTemplate("%object%", disp)), null, "display");
                button.setForeground(ink);
                final FreeColObject fco = fcos[i];
                button.addActionListener((ActionEvent ae) -> {
                        getGUI().displayObject(fco);
                    });
                /*
                  If there is another text to display, we need to add
                  "gapbottom 25" into the .add(), which gives some
                  cushion between each text block
                */
                if ((i + 1) < texts.length) {
                    textPanel.add(button, "skip, gapbottom 25");
                } else {
                    textPanel.add(button, "skip");
                }
            }
        }
        return textPanel;
    }

    /**
     * A label for an FCO that can meaningfully be displayed.
     *
     * @param fco The {@code FreeColObject} to check.
     * @return A {@code StringTemplate} label, or null if nothing found.
     */
    private StringTemplate displayLabel(FreeColObject fco) {
        return (fco instanceof Tile && ((Tile)fco).hasSettlement())
            ? displayLabel(((Tile)fco).getSettlement())

            : (fco instanceof Unit)
            ? displayLabel((FreeColObject)((Unit)fco).getLocation())

            : (fco instanceof Location)
            ? ((Location)fco).getLocationLabelFor(getMyPlayer())

            : null;
    }


    /** Text follows the parchment width, including when a scrollbar appears. */
    private static final class MessageList extends MigPanel implements Scrollable {
        MessageList() {
            super(new MigLayout("fillx, wrap 2, insets 0", "[][grow,fill]"));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 20; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(20, visible.height - 20); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Keep the silhouette and parchment shadow free of a rectangular frame. */
    @Override public Border getFrameBorder() { return BorderFactory.createEmptyBorder(); }
}
