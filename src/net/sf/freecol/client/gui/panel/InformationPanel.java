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
import net.sf.freecol.client.gui.Adviser;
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
 * Information on the shared title parchment, on a framed wooden panel.  An
 * adviser stands behind the parchment with his arms and hands over it, and the
 * button is on the wood below it.  Only the messages scroll.
 */
public class InformationPanel extends FreeColPanel {

    /** How far the parchment hides an adviser without separate hands. */
    private static final int EDGE = 12;

    /** The height to keep for the messages, however small the window. */
    private static final int MINIMUM_TEXT = 40;

    /**
     * Creates an information panel that shows the given
     * texts and images, and an "OK" button.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param texts The texts to be displayed in the panel.
     * @param fcos The source {@code FreeColObject}s for the text.
     * @param images The images to be displayed in the panel.
     * @param who The {@code Adviser} who brings the messages.
     */
    public InformationPanel(FreeColClient freeColClient, String[] texts,
                            FreeColObject[] fcos, ImageIcon[] images,
                            Adviser who) {
        super(freeColClient, null, new MigLayout(
            "fill, wrap 1, insets 0, gap 0", "[grow,fill]", "[grow,fill][]"));
        final ImageLibrary lib = getGUI().getFixedImageLibrary();
        final float scale = lib.getScaleFactor();
        final Color ink = ResourceManager.getColor("color.parchment.ink", new Color(0x1d130d));
        Dimension view = getGUI().getMapViewDimension();
        if (view == null || view.width <= 0 || view.height <= 0) view = new Dimension(1280, 800);
        // The wood around it all, within the frame
        final int gap = Math.max(6, Math.round(10 * scale));
        final int margin = Math.max(8, Math.round(14 * scale));
        final Insets frame = getFrameBorder().getBorderInsets(this);
        setBorder(BorderFactory.createEmptyBorder(margin, margin, margin, margin));
        final int width = Math.min(Math.round(620 * scale), Math.max(240,
                view.width - 50 - 2 * margin - frame.left - frame.right));
        final int heightLimit = Math.max(200,
            view.height - 40 - 2 * margin - frame.top - frame.bottom);

        FreeColParchmentPanel paper = new FreeColParchmentPanel(lib, "title",
            new MigLayout("fill, insets 0", "[grow,fill]", "[grow,fill]"), 0.35f);
        paper.setName("informationParchment");
        final int room = heightLimit - gap - okButton.getPreferredSize().height
            - paper.getInsets().top - paper.getInsets().bottom - MINIMUM_TEXT;

        BufferedImage portrait = lib.getAdviserImage(who, getMyPlayer());
        BufferedImage hands = lib.getAdviserHands(who, getMyPlayer());
        final Rectangle figure = getFigure(portrait);
        // The part of the figure above the parchment
        double above = 1.0;
        if (hands != null && hands.getWidth() == portrait.getWidth()
            && hands.getHeight() == portrait.getHeight()) {
            hands = hands.getSubimage(figure.x, figure.y, figure.width, figure.height);
            above = (double)getFirstRow(hands) / figure.height;
        } else {
            hands = null;
        }
        portrait = portrait.getSubimage(figure.x, figure.y, figure.width, figure.height);
        double portraitScale = Math.min(
            Math.min(360 * scale, width * 0.68) / portrait.getWidth(),
            Math.min(Math.min(230 * scale, heightLimit * 0.36),
                Math.max(40, room) / above) / portrait.getHeight());
        final Dimension portraitSize = new Dimension(
            Math.max(1, (int)Math.round(portrait.getWidth() * portraitScale)),
            Math.max(1, (int)Math.round(portrait.getHeight() * portraitScale)));
        JLabel adviser = new JLabel(new ImageIcon(ImageUtils.createResizedImage(
            portrait, portraitSize.width, portraitSize.height)));
        adviser.setName("informationAdviser");
        final JLabel front = (hands == null) ? null
            : new JLabel(new ImageIcon(ImageUtils.createResizedImage(
                hands, portraitSize.width, portraitSize.height)));

        final int protrusion = Math.max(0, (int)Math.round(above * portraitSize.height)
            - paper.getShadowPadding()
            - ((front == null) ? Math.round(EDGE * scale) : 0));
        final Insets insets = paper.getInsets();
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
        final int bodyLimit = Math.max(MINIMUM_TEXT, heightLimit - protrusion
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
                if (front != null) front.setBounds(adviser.getBounds());
            }
        };
        composition.setOpaque(false);
        composition.add(adviser, JLayeredPane.DEFAULT_LAYER);
        composition.add(paper, JLayeredPane.PALETTE_LAYER);
        if (front != null) {
            front.setName("informationHands");
            composition.add(front, JLayeredPane.MODAL_LAYER);
        }
        add(composition, "grow, wmin 0, hmin 0");
        add(okButton, "alignx center, w pref!, gaptop " + gap / 2 + ", h pref!, shrinky 0");
        
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                okButton.doClick();
            }
        });
    }

    /**
     * Put another button next to the one to close this.
     *
     * @param key The message key for the text, with a tooltip.
     * @param action What to do.
     */
    public void addButton(String key, Runnable action) {
        final int at = getComponentZOrder(okButton);
        final Object place = ((MigLayout)getLayout()).getComponentConstraints(okButton);
        final JButton button = Utility.localizedButton(key);
        Utility.localizeToolTip(button, key + ".tooltip");
        button.setName(key);
        button.addActionListener(ae -> action.run());
        remove(okButton);
        final JPanel row = new JPanel(new MigLayout("insets 0"));
        row.setOpaque(false);
        row.add(button);
        row.add(okButton);
        add(row, place, at);
    }

    /** Get the part of a picture with the figure, without transparent space. */
    private static Rectangle getFigure(BufferedImage image) {
        final Rectangle box = new Rectangle(-1, -1);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) > 128) {
                    box.add(new Rectangle(x, y, 1, 1));
                }
            }
        }
        return (box.isEmpty()) ? new Rectangle(image.getWidth(), image.getHeight())
            : box;
    }

    /** Get the first row of a picture with a fully opaque pixel. */
    private static int getFirstRow(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) >= 250) return y;
            }
        }
        return image.getHeight();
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

    /** {@inheritDoc} */
    @Override
    public Border getFrameBorder() { return FreeColImageBorder.mainMenuBorder; }
}
