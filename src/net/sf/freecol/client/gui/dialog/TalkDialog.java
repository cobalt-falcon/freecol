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


package net.sf.freecol.client.gui.dialog;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicTextFieldUI;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.MeetingPicture;
import net.sf.freecol.client.gui.panel.FreeColButton;
import net.sf.freecol.client.gui.panel.FreeColButton.ButtonStyle;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.client.gui.panel.FreeColScrollLabel;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.util.ImageUtils;


/**
 * The screen of a talk with another nation, about trade with natives or
 * about politics with other Europeans.
 *
 * From top to bottom: who talks where, the two parties with a picture
 * between them, what is said and how things stand, what each side gives,
 * and what can be done.  The darkness of the wood tells what lies where:
 * light is what lies on the table, the darkest what there is to choose
 * from.  Parchment is only for words.
 *
 * The few pictures of its own are in graphics/negotiation.
 */
abstract class TalkDialog<T> extends FreeColDialog<T> {

    /** Sizes of the parts, before scaling. */
    private static final int WIDTH = 952, MIDDLE = 160, GAP = 16,
        FLAG = 154, PICTURE = 160, SPEECH = 68, HEAD = 30, TABLE = 108,
        CARD = 116, NARROW_CARD = 90;

    /** Part of the picture of the height of the frame at its natural size. */
    private static final int FRAME_HEIGHT = 160, FRAME_WIDTH = 16;

    /** The colours of the letters. */
    protected static final Color CREAM = new Color(235, 222, 192),
        SOFT = new Color(196, 176, 140);

    protected final ImageLibrary lib;
    private final JPanel root;
    private final BufferedImage frame;
    /** The picture between the parties. */
    private MeetingPicture picture = null;
    private JPanel buttons;
    private int side, pictureHeight;
    /** What to stop listening to when this closes. */
    private final List<Runnable> cleanup = new ArrayList<>();
    private JComponent ourFlag, theirFlag;


    /**
     * Build the base of a talk.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     */
    protected TalkDialog(FreeColClient freeColClient, JFrame frame) {
        super(freeColClient, frame);
        this.lib = getImageLibrary();
        this.frame = skin("frame");
        final int room = (frame == null || frame.getWidth() <= 0) ? px(WIDTH)
            : frame.getWidth() - 60;
        final int width = Math.max(px(560), Math.min(px(WIDTH), room));
        this.side = (width - px(MIDDLE) - 2 * px(GAP)) / 2;
        this.root = new WoodPanel("Wood", 0, new MigLayout("wrap 1, insets "
                + px(8) + " " + px(16) + " " + px(12) + " " + px(16)
                + ", gap 0 " + px(8), "[" + width + "!, fill]"));
        this.root.setBorder(FreeColImageBorder.panelBorder);
    }


    // What the talk is about

    /** @return The title. */
    protected abstract String getTitleText();

    /** @return Who is where, one line. */
    protected abstract JLabel buildSubtitle();

    /** @return The other party. */
    protected abstract Player getOther();

    /** @return Their words. */
    protected abstract String getSpeech();

    /** @return Advice for new players, or null. */
    protected String getAdvice() { return null; }

    /** @return How things stand, or null if that does not matter now. */
    protected abstract JComponent buildState();

    /**
     * Get what one side gives, as a sum or remark at the head of the side.
     *
     * @param our True for our side.
     * @return A label, or null.
     */
    protected JLabel buildWorth(@SuppressWarnings("unused") boolean our) {
        return null;
    }

    /**
     * Get the cards on the table.
     *
     * @param our True for our side.
     * @return The cards.
     */
    protected abstract List<JComponent> buildCards(boolean our);

    /** @return Whether something can still be put on the table. */
    protected abstract boolean canPick();

    /**
     * Describe what there is to choose from.
     *
     * @param our True for our side.
     * @return A short text.
     */
    protected abstract String getShelfText(boolean our);

    /**
     * Get what there is to choose from.
     *
     * @param our True for our side.
     * @return The cells.
     */
    protected abstract List<JComponent> buildShelf(boolean our);

    /** @return The width of what there is to choose from, before scaling. */
    protected abstract int getShelfCell();

    /** @return The rows of the longest shelf that show at once. */
    protected abstract int getShelfRows();

    /** @return What is between the sides; by default an arrow. */
    protected JComponent buildMiddle() {
        final JPanel ret = new JPanel(new MigLayout("wrap 1, fillx, insets "
                + px(HEAD + 20) + " 0 0 0, gap 0 " + px(6), "[center]"));
        ret.setOpaque(false);
        ret.add(label(Messages.message("negotiationDialog.exchange"),
                      "normal-plain-smaller", CREAM));
        final BufferedImage arrow = skin("exchange");
        if (arrow != null) {
            ret.add(new JLabel(fitted(arrow, px(MIDDLE - 44), px(24))));
        }
        return ret;
    }

    /**
     * Add the buttons.
     *
     * @param panel The {@code JPanel} to add to, one row.
     */
    protected abstract void addButtons(JPanel panel);


    // Building

    /**
     * Show the talk for the first time.  Call last in the constructor.
     *
     * @param frame The owner frame.
     */
    protected final void start(JFrame frame) {
        this.picture = getPicture();
        final int screen = (frame == null || frame.getHeight() <= 0) ? 768
            : frame.getHeight();
        this.ourFlag = buildParty(getMyPlayer());
        this.theirFlag = buildParty(getOther());
        this.pictureHeight = px(PICTURE);
        fill();
        final int over = this.root.getPreferredSize().height + 40 - screen;
        if (over > 0) { // Small screens get a smaller picture
            this.pictureHeight = Math.max(px(64), this.pictureHeight - over);
            fill();
        }
        this.root.setPreferredSize(this.root.getPreferredSize());
        initializeDialog(frame, DialogType.PLAIN, true, this.root, null,
                         choices());
        // The wood of the talk is the whole window.
        for (Component c = this.root; c != null && c != getContentPane();
             c = c.getParent()) {
            if (c != this.root && c instanceof JComponent) {
                ((JComponent)c).setBorder(null);
            }
        }
        removeNamed(getContentPane(), "OptionPane.buttonArea");
        pack();
        setLocationRelativeTo(frame);
    }

    private static boolean removeNamed(Container in, String name) {
        for (Component c : in.getComponents()) {
            if (name.equals(c.getName())) {
                in.remove(c);
                return true;
            }
            if (c instanceof Container && removeNamed((Container)c, name)) {
                return true;
            }
        }
        return false;
    }

    /** Fill the screen again after a change. */
    protected final void refresh() {
        fill();
        this.root.revalidate();
        this.root.repaint();
    }

    private void fill() {
        this.root.removeAll();
        final JLabel title = label(getTitleText(), "header-plain-big", ink());
        this.root.add(new FreeColScrollLabel(title, "title", px(56), px(200)),
                      "growx 0, alignx center");
        final JLabel sub = buildSubtitle();
        sub.setHorizontalAlignment(SwingConstants.CENTER);
        this.root.add(sub, "gaptop 0, wmin 0");

        final JPanel head = new JPanel(new MigLayout("insets 0, fill, gap "
                + px(10) + " 0", "[" + px(FLAG) + "!, fill][grow, fill]["
                + px(FLAG) + "!, fill]", "[" + this.pictureHeight + "!, fill]"));
        head.setOpaque(false);
        head.add(this.ourFlag);
        head.add(buildPicture());
        head.add(this.theirFlag);
        this.root.add(head);

        final String advice = getAdvice();
        if (advice != null) {
            final JPanel box = new WoodPanel("WoodDark", 90, new MigLayout(
                    "fill, insets " + px(6) + " " + px(12) + " " + px(6) + " "
                    + px(12), "[grow, fill]"));
            box.setBorder(FreeColImageBorder.woodenPanelBorder);
            final JLabel text = label("", "normal-plain-smaller", CREAM);
            box.add(text, "wmin 0, h " + wrap(text, advice, fullWidth() - px(36))
                + "!");
            this.root.add(box);
        }
        this.root.add(buildSpeech());

        final int shelf = px(26) + getShelfRows() * px(58);
        final JPanel sides = new JPanel(new MigLayout("insets 0, gap 0 0",
                "[" + this.side + "!, fill]" + px(GAP) + "[" + px(MIDDLE)
                + "!, fill]" + px(GAP) + "[" + this.side + "!, fill]", "[fill]"));
        sides.setOpaque(false);
        sides.add(buildSide(true, shelf));
        sides.add(buildMiddle());
        sides.add(buildSide(false, shelf));
        this.root.add(sides);

        this.buttons = new JPanel(new MigLayout("insets 0, fillx, gap " + px(10)
                + " 0", "", "[" + px(38) + "!, fill]"));
        this.buttons.setOpaque(false);
        this.root.add(this.buttons, "pushy, aligny bottom");
        refreshButtons();
    }

    private int fullWidth() {
        return 2 * this.side + px(MIDDLE) + 2 * px(GAP);
    }

    /** Only the buttons again. */
    protected final void refreshButtons() {
        this.buttons.removeAll();
        addButtons(this.buttons);
        this.buttons.revalidate();
        this.buttons.repaint();
    }

    /** A dark, soft edge around a flag, painted before the flag itself. */
    private void paintFlagShadow(Graphics g, JLabel flag) {
        final Icon icon = flag.getIcon();
        if (icon == null || flag.getWidth() <= 0) return;
        final double k = Math.min(1.0, (double)flag.getHeight()
            / icon.getIconHeight());
        final int w = (int)Math.round(icon.getIconWidth() * k),
            h = (int)Math.round(icon.getIconHeight() * k);
        if (w <= 0 || h <= 0) return;
        final BufferedImage image
            = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g2 = image.createGraphics();
        g2.scale(k, k);
        icon.paintIcon(flag, g2, 0, 0);
        g2.dispose();
        drawEdge(g, image, (flag.getWidth() - w) / 2,
                 (flag.getHeight() - h) / 2, px(7), 0.9f, 2);
    }

    /** A soft dark edge, more than once if it has to be strong. */
    private static void drawEdge(Graphics g, BufferedImage image, int x, int y,
                                 int radius, float opacity, int times) {
        final BufferedImage edge
            = ImageUtils.createShadow(image, radius, opacity);
        for (int i = 0; i < times; i++) {
            g.drawImage(edge, x - radius - 1, y - radius - 1, null);
        }
    }

    /**
     * An icon with a thin dark edge.  The edge is outside of its size, so it
     * takes no room.
     */
    private static final class EdgedIcon extends ImageIcon {

        private final transient BufferedImage edge;
        private final int out;

        public EdgedIcon(ImageIcon icon, int radius) {
            super(icon.getImage());
            this.out = radius + 1;
            final int w = icon.getIconWidth(), h = icon.getIconHeight();
            final BufferedImage image
                = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            final Graphics2D g = image.createGraphics();
            g.drawImage(icon.getImage(), 0, 0, null);
            g.dispose();
            this.edge = new BufferedImage(w + 2 * this.out, h + 2 * this.out,
                                          BufferedImage.TYPE_INT_ARGB);
            final Graphics2D g2 = this.edge.createGraphics();
            drawEdge(g2, image, this.out, this.out, radius, 0.5f, 1);
            g2.dispose();
        }

        @Override
        public synchronized void paintIcon(java.awt.Component c, Graphics g,
                                           int x, int y) {
            g.drawImage(this.edge, x - this.out, y - this.out, null);
            super.paintIcon(c, g, x, y);
        }
    }

    /** An icon with a thin dark edge, or the same if there is none. */
    private ImageIcon edged(ImageIcon icon) {
        return (icon == null || icon.getIconWidth() <= 0
            || icon.getIconHeight() <= 0) ? icon : new EdgedIcon(icon, px(2));
    }

    /** The flag and the name of a party. */
    private JComponent buildParty(final Player player) {
        final JPanel ret = new WoodPanel("WoodDark", 95, new MigLayout(
                "wrap 1, fill, insets 2 2 4 2, gap 0 0", "[grow, center]",
                "[grow, center][]"));
        ret.setBorder(FreeColImageBorder.woodenPanelBorder);
        final int width = px(FLAG - 26);
        final JLabel flag = new JLabel() {
                @Override
                protected void paintComponent(Graphics g) {
                    paintFlagShadow(g, this);
                    final Graphics2D g2 = (Graphics2D)g.create();
                    if (getIcon() != null && getIcon().getIconHeight() > getHeight()) {
                        final double k = (double)getHeight()
                            / getIcon().getIconHeight();
                        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                        g2.translate(getWidth() * (1 - k) / 2, 0);
                        g2.scale(k, k);
                    }
                    super.paintComponent(g2);
                    g2.dispose();
                }
            };
        flag.setHorizontalAlignment(SwingConstants.CENTER);
        final JLabel name = label("", "normal-bold-smaller", gold());
        final Runnable update = () -> {
            final String s = (player.isIndian())
                ? Messages.getName(player.getNationType())
                : Messages.message(player.getCountryLabel());
            name.setText(s);
            shrink(name, px(FLAG - 16), "normal-bold-smaller", "normal-bold-tiny");
            name.setToolTipText(s);
            flag.setIcon(new PreparedImageIcon(() -> this.lib
                    .requestDecorativeFlagImage(player, width, width * 9 / 11),
                    flag));
            ret.repaint();
        };
        final PropertyChangeListener pcl
            = pce -> SwingUtilities.invokeLater(update);
        player.addPropertyChangeListener(Player.NATIONAL_IDENTITY_CHANGE, pcl);
        this.cleanup.add(() -> player.removePropertyChangeListener(
                Player.NATIONAL_IDENTITY_CHANGE, pcl));
        update.run();
        ret.add(flag, "grow, hmin 0");
        ret.add(name, "wmin 0");
        return ret;
    }

    /** @return The picture of the meeting, we stand at the left. */
    protected abstract MeetingPicture getPicture();

    /** The picture of the meeting in its frame. */
    private JComponent buildPicture() {
        return new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                final Graphics2D g2 = (Graphics2D)g.create();
                final int in = px(FRAME_WIDTH) / 2;
                g2.clipRect(in, in, getWidth() - 2 * in, getHeight() - 2 * in);
                TalkDialog.this.picture.paint(g2, px(FRAME_WIDTH),
                    px(FRAME_WIDTH), getWidth() - 2 * px(FRAME_WIDTH),
                    getHeight() - 2 * px(FRAME_WIDTH));
                g2.dispose();
                paintFrame((Graphics2D)g, getWidth(), getHeight());
            }
        };
    }

    /** Draw the frame: the corners keep their shape, the rest stretches. */
    private void paintFrame(Graphics2D g, int w, int h) {
        final BufferedImage f = this.frame;
        if (f == null) return;
        final int from = f.getHeight() / 5, to = px(FRAME_HEIGHT) / 5,
            fw = f.getWidth(), fh = f.getHeight();
        final Graphics2D g2 = (Graphics2D)g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        final int[] sx = { 0, from, fw - from, fw }, sy = { 0, from, fh - from, fh },
            dx = { 0, to, w - to, w }, dy = { 0, to, h - to, h };
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                g2.drawImage(f, dx[i], dy[j], dx[i + 1], dy[j + 1],
                             sx[i], sy[j], sx[i + 1], sy[j + 1], null);
            }
        }
        g2.dispose();
    }

    private JPanel buildSpeech() {
        final JComponent state = buildState();
        final int beside = (state == null) ? 0 : px(184 + 12),
            height = px(SPEECH), width = fullWidth() - beside,
            ends = 2 * (height * 3 / 4 + px(10)); // Two rolls of 150 by 200
        final JPanel ret = new JPanel(new MigLayout("insets 0, fill, gap 0 0",
                "[" + width + "!, fill]push[]", "[" + height + "!]"));
        ret.setOpaque(false);
        final JLabel words = label("", "header-plain-small", ink());
        for (String font : new String[] { "header-plain-small",
                "header-plain-smaller", "normal-plain-smaller", "normal-plain-tiny" }) {
            words.setFont(FontLibrary.getScaledFont(font));
            if (wrap(words, getSpeech(), width - ends) <= height * 68 / 100) break;
        }
        final FreeColScrollLabel scroll
            = new FreeColScrollLabel(words, "regular", height, px(100));
        scroll.setHorizontalAlignment(SwingConstants.LEFT);
        ret.add(scroll, "h " + height + "!");
        if (state != null) {
            final JPanel box = new WoodPanel("WoodDark", 90, new MigLayout(
                    "fill, insets 0 " + px(10) + " 0 " + px(10), "[grow, fill]"));
            box.setBorder(FreeColImageBorder.woodenPanelBorder);
            box.add(state, "wmin 0");
            ret.add(box, "w " + px(184) + "!, h " + px(52) + "!");
        }
        return ret;
    }

    private JPanel buildSide(boolean our, int shelfHeight) {
        final JPanel ret = new JPanel(new MigLayout("wrap 1, fill, insets 0, gap 0 0",
                "[grow, fill]", "[" + px(HEAD) + "!, fill][" + px(TABLE)
                + "!, fill][" + shelfHeight + "!, fill]"));
        ret.setOpaque(false);
        ret.setBorder(FreeColImageBorder.woodenPanelBorder);
        ret.add(buildHead(Messages.message((our) ? "tradeTalk.weGive"
                    : "tradeTalk.theyGive"), buildWorth(our), false));

        final List<JComponent> on = buildCards(our);
        // One row as long as possible
        final int width = px((on.size() > (this.side - px(24)) / px(CARD))
                ? NARROW_CARD : CARD),
            columns = Math.max(1, (this.side - px(16)) / width);
        final JPanel cards = new JPanel(new MigLayout("insets 0, wrap "
                + columns + ", gap 0 0", "[" + width + "!, fill]",
                "[" + px(TABLE - 6) + "!, fill]"));
        cards.setOpaque(false);
        for (JComponent c : on) cards.add(c);
        if (on.isEmpty() && canPick()) {
            cards.add(label("<html>" + Messages.message("tradeTalk.pick")
                    + "</html>", "normal-plain-smaller", new Color(84, 52, 26)),
                "span, w " + (this.side - px(40)) + "!, gapleft " + px(8));
        }
        final JPanel table = new WoodPanel("WoodLightest", 0, new MigLayout(
                "fill, insets " + px(3) + " " + px(4) + " 0 " + px(4),
                "[grow, fill]", "[grow, fill]"));
        table.add(scroll(cards), "wmin 0, hmin 0");
        ret.add(table);

        final JPanel shelf = new WoodPanel("WoodDarkest", 0, new MigLayout(
                "wrap 1, fill, insets " + px(3) + " " + px(8) + " 0 " + px(4)
                + ", gap 0 0", "[grow, fill]", "[" + px(20) + "!][grow, fill]"));
        shelf.add(label(getShelfText(our), "normal-plain-tiny", SOFT), "wmin 0");
        final int cell = px(getShelfCell());
        final JPanel cells = new JPanel(new MigLayout("insets 0, wrap "
                + Math.max(1, (this.side - px(34)) / cell) + ", gap 0 0",
                "[" + cell + "!, fill]", "[" + px(57) + "!, fill]"));
        cells.setOpaque(false);
        final List<JComponent> all = buildShelf(our);
        for (JComponent c : all) cells.add(c);
        if (all.isEmpty() && canPick()) {
            cells.add(label(Messages.message("tradeTalk.nothing"),
                            "normal-plain-smaller", SOFT), "span");
        }
        shelf.add(scroll(cells), "wmin 0, hmin 0");
        ret.add(shelf);
        return ret;
    }

    /** The dark board with the name of a part. */
    private JPanel buildHead(String text, JLabel right, boolean centre) {
        final JPanel ret = new WoodPanel("WoodDark", 70, new MigLayout(
                "fill, insets 0 " + px(10) + " 0 " + px(10), (centre)
                ? "[grow, center]" : (right == null) ? "[grow]" : "[][grow, right]"));
        ret.add(label(text, "normal-bold-smaller", gold()));
        if (right != null) ret.add(right, "wmin 0");
        return ret;
    }

    /**
     * Build a middle part that is made like the sides.
     *
     * @param title The name.
     * @param table What lies on the table.
     * @param shelf What there is to choose from.
     * @return The panel.
     */
    protected JPanel buildShared(String title, List<JComponent> table,
                                 List<JComponent> shelf) {
        final JPanel ret = new JPanel(new MigLayout("wrap 1, fill, insets 0, gap 0 0",
                "[grow, fill]", "[" + px(HEAD) + "!, fill][" + px(TABLE)
                + "!, fill][grow, fill]"));
        ret.setOpaque(false);
        ret.setBorder(FreeColImageBorder.woodenPanelBorder);
        ret.add(buildHead(title, null, true));
        final JPanel on = new WoodPanel("WoodLightest", 0, new MigLayout(
                "wrap 1, fill, insets " + px(6) + ", gap 0 " + px(4),
                "[grow, fill]", "[grow, fill]"));
        for (JComponent c : table) on.add(c, "wmin 0, hmin 0");
        ret.add(on);
        final JPanel under = new WoodPanel("WoodDarkest", 0, new MigLayout(
                "wrap 1, fillx, insets " + px(8) + ", gap 0 " + px(4),
                "[grow, fill]", "[" + px(31) + "!, fill]"));
        for (JComponent c : shelf) under.add(c, "wmin 0");
        ret.add(under);
        return ret;
    }


    // Parts

    /**
     * Build a card of something on the table.
     *
     * @param icon The picture.
     * @param name The name, for the tool tip.
     * @param text The text on the plate if there is no amount.
     * @param amount The amount, negative if that does not apply.
     * @param step How much the signs add or take.
     * @param set Changes the amount, null if that is not possible.
     * @param remove Takes it from the table, null if that is not possible.
     * @param note A remark on what the others changed, or null.
     * @return The card.
     */
    protected JComponent buildCard(ImageIcon icon, String name, String text,
                                   int amount, int step, IntConsumer set,
                                   Runnable remove, String note) {
        final JPanel ret = new JPanel(new MigLayout("insets 0 " + px(4) + " 0 "
                + px(4) + ", wrap 1, fill, gap 0 0", "[grow, fill]", "[" + px(56) + "!][" + px((note == null) ? 28 : 42)
                + "!, fill]push"));
        ret.setOpaque(false);
        final JLabel image = new JLabel(edged(icon), SwingConstants.CENTER);
        image.setToolTipText(name);
        ret.add(image, "wmin 0");
        if (remove != null) {
            final JButton x = sign("\u00d7", new Color(84, 52, 26));
            x.setName("talk.remove");
            x.setToolTipText(Messages.message("remove"));
            x.addActionListener((ActionEvent ae) -> remove.run());
            ret.add(x, "pos (100% - " + px(18) + ") 0", 0);
        }
        final JPanel plate = new Plate((note == null) ? null : coral(),
            new MigLayout("insets " + px(1) + " " + px(4) + " 0 " + px(4)
                + ", fill, gap 0 0, hidemode 3", (amount < 0) ? "[grow, center]"
                : "[" + px(20) + "!][grow, fill][" + px(20) + "!]",
                "[" + px(26) + "!]" + ((note == null) ? "" : "[" + px(14) + "!]")));
        if (amount < 0) {
            final JLabel l = label(text, "normal-bold-tiny", CREAM);
            shrink(l, px(CARD - 20), "normal-bold-tiny", "normal-plain-tiny");
            l.setToolTipText(name);
            plate.add(l, "wmin 0");
        } else {
            final JButton less = sign("\u2212", gold()), more = sign("+", gold());
            final JTextField field = new JTextField(String.valueOf(amount));
            field.setUI(new BasicTextFieldUI());
            field.setHorizontalAlignment(SwingConstants.CENTER);
            field.setFont(FontLibrary.getScaledFont("normal-bold-smaller"));
            field.setForeground(CREAM);
            field.setCaretColor(CREAM);
            field.setOpaque(false);
            field.setBorder(null);
            field.setEditable(set != null);
            field.setFocusable(set != null);
            if (set == null) {
                less.setText("");
                more.setText("");
            } else {
                less.addActionListener((ActionEvent ae) ->
                    set.accept(Math.max(0, amount - step)));
                more.addActionListener((ActionEvent ae) ->
                    set.accept(amount + step));
                field.addActionListener((ActionEvent ae) ->
                    typed(field, amount, set));
                field.addFocusListener(new FocusAdapter() {
                        @Override
                        public void focusLost(FocusEvent fe) {
                            typed(field, amount, set);
                        }
                    });
            }
            plate.add(less);
            plate.add(field, "wmin 0");
            plate.add(more, "wrap");
        }
        if (note != null) {
            final JLabel l = label(note, "normal-bold-tiny", coral());
            l.setHorizontalAlignment(SwingConstants.CENTER);
            plate.add(l, "span, center, wmin 0");
        }
        ret.add(plate, "growx, wmin 0, h "
                + px((note == null) ? 28 : 42) + "!");
        return ret;
    }

    private static void typed(JTextField field, int now, IntConsumer set) {
        int amount;
        try {
            amount = Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException nfe) {
            amount = now;
        }
        if (amount != now && field.isShowing()) {
            set.accept(Math.max(0, amount));
        } else {
            field.setText(String.valueOf(now));
        }
    }

    /**
     * Build something to choose.
     *
     * @param icon The picture.
     * @param text The text below it, may be empty.
     * @param tip The tool tip.
     * @param liked Whether to outline it.
     * @param pick What to do with the button on a click, null if that is
     *     not possible.
     * @return The cell.
     */
    protected JComponent buildCell(ImageIcon icon, String text, String tip,
                                   boolean liked,
                                   java.util.function.Consumer<JButton> pick) {
        final JButton ret = new JButton(text, edged(icon)) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (liked || (isEnabled() && getModel().isRollover())) {
                        final Graphics2D g2 = (Graphics2D)g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                            RenderingHints.VALUE_ANTIALIAS_ON);
                        final Color c = gold();
                        g2.setColor(new Color(c.getRed(), c.getGreen(),
                                              c.getBlue(), 38));
                        g2.fillRoundRect(1, 0, getWidth() - 3, getHeight() - 2, 6, 6);
                        if (liked) {
                            g2.setColor(new Color(200, 158, 76));
                            g2.drawRoundRect(1, 0, getWidth() - 3, getHeight() - 2, 6, 6);
                        }
                        g2.dispose();
                    }
                    super.paintComponent(g);
                }
            };
        plain(ret);
        ret.setVerticalTextPosition(SwingConstants.BOTTOM);
        ret.setHorizontalTextPosition(SwingConstants.CENTER);
        ret.setVerticalAlignment(SwingConstants.BOTTOM);
        ret.setIconTextGap(px(1));
        ret.setBorder(BorderFactory.createEmptyBorder(0, 0, px(3), 0));
        ret.setFont(FontLibrary.getScaledFont("normal-plain-tiny"));
        ret.setForeground(CREAM);
        ret.setToolTipText(tip);
        ret.setName("talk.pick");
        ret.setRolloverEnabled(pick != null);
        if (pick != null) ret.addActionListener((ActionEvent ae) -> pick.accept(ret));
        return ret;
    }

    /** A button of only a sign. */
    private static JButton sign(String text, Color color) {
        final JButton ret = new JButton(text);
        plain(ret);
        ret.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        ret.setForeground(color);
        ret.setBorder(null);
        return ret;
    }

    private static void plain(JButton button) {
        button.setUI(new BasicButtonUI());
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setFocusable(false);
    }

    /**
     * Build a wooden button.
     *
     * @param name The name of the component.
     * @param text The text.
     * @param enabled Whether it can be used.
     * @param main Whether it is what is expected now.
     * @return The button.
     */
    protected JButton button(String name, String text, boolean enabled,
                             boolean main) {
        final JButton ret = new FreeColButton(text)
            .withButtonStyle(ButtonStyle.IMPORTANT);
        ret.setName(name);
        ret.setFont(FontLibrary.getScaledFont((main) ? "normal-bold-smaller"
                                              : "normal-plain-smaller"));
        ret.setEnabled(enabled);
        ret.setMargin(new Insets(0, 0, 0, 0));
        Border in = BorderFactory.createEmptyBorder(0, px(14), 0, px(14));
        if (enabled && main) {
            ret.setForeground(gold());
            in = BorderFactory.createCompoundBorder(BorderFactory
                .createLineBorder(new Color(168, 122, 52)), in);
        }
        ret.setBorder(BorderFactory.createCompoundBorder(
                FreeColImageBorder.buttonBorder, in));
        return ret;
    }

    /** Push the next buttons to the right. */
    protected static void space(JPanel panel) {
        panel.add(new JLabel(), "pushx, growx");
    }

    /**
     * Build a small wooden button, for between what there is to choose.
     *
     * @param text The text.
     * @param enabled Whether it can be used.
     * @return The button.
     */
    protected JButton smallButton(String text, boolean enabled) {
        final JButton ret = new JButton(text);
        ret.setName("talk.pick");
        ret.setFont(FontLibrary.getScaledFont("normal-plain-tiny"));
        ret.setEnabled(enabled);
        ret.setMargin(new Insets(0, 0, 0, 0));
        ret.setBorder(BorderFactory.createCompoundBorder(
                FreeColImageBorder.simpleButtonBorder,
                BorderFactory.createEmptyBorder(0, px(4), 0, px(4))));
        return ret;
    }

    /** A sheet of parchment with something that was put into words. */
    protected JComponent sheet(String title, String text, Runnable remove) {
        final JPanel ret = new Sheet(new MigLayout("wrap 1, fill, insets "
                + px(4) + " " + px(8) + " " + px(4) + " " + px(8) + ", gap 0 0",
                "[grow, center]", "push[]" + ((text == null) ? "" : "[]") + "push"));
        final JLabel head = label(title, "header-plain-small", ink());
        shrink(head, px(MIDDLE - 68), "header-plain-small", "normal-bold-smaller",
               "normal-bold-tiny");
        ret.add(head, "wmin 0");
        if (text != null) {
            ret.add(label(text, "normal-plain-tiny", new Color(98, 60, 30)), "wmin 0");
        }
        if (remove != null) {
            final JButton x = sign("\u00d7", new Color(84, 52, 26));
            x.setName("talk.remove");
            x.setToolTipText(Messages.message("remove"));
            x.addActionListener((ActionEvent ae) -> remove.run());
            ret.add(x, "pos (100% - " + px(24) + ") " + px(2));
        }
        return ret;
    }


    // The looks

    protected final int px(int n) { return this.lib.scaleInt(n); }

    protected static Color ink() {
        return ImageLibrary.getColor("color.parchment.ink");
    }

    protected static Color gold() {
        return ImageLibrary.getColor("color.palette.Gold");
    }

    protected static Color coral() {
        return ImageLibrary.getColor("color.palette.Coral");
    }

    protected static BufferedImage skin(String name) {
        return ImageLibrary.getUnscaledImage("image.negotiation." + name);
    }

    protected static JLabel label(String text, String font, Color color) {
        final JLabel ret = new JLabel(text);
        ret.setFont(FontLibrary.getScaledFont(font));
        ret.setForeground(color);
        return ret;
    }

    /** Use the first font in which a line fits. */
    protected static void shrink(JLabel label, int width, String... fonts) {
        for (String font : fonts) {
            label.setFont(FontLibrary.getScaledFont(font));
            if (label.getPreferredSize().width <= width) return;
        }
    }

    /**
     * Wrap a text in a label.
     *
     * @param label The {@code JLabel}, with its font.
     * @param text The text.
     * @param width The width.
     * @return The height it takes.
     */
    private static int wrap(JLabel label, String text, int width) {
        label.setText("<html>" + text + "</html>");
        final javax.swing.text.View view = (javax.swing.text.View)label
            .getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey);
        if (view == null) return label.getPreferredSize().height;
        view.setSize(width, 0);
        return (int)Math.ceil(view.getPreferredSpan(javax.swing.text.View.Y_AXIS));
    }

    /** Fit a picture in a box. */
    protected static ImageIcon fitted(BufferedImage image, int width, int height) {
        final double k = Math.min((double)width / image.getWidth(),
                                  (double)height / image.getHeight());
        final int w = Math.max(1, (int)Math.round(image.getWidth() * k)),
            h = Math.max(1, (int)Math.round(image.getHeight() * k));
        return new ImageIcon((k < 1)
            ? ImageUtils.createQualityScaledImage(image, w, h)
            : ImageUtils.createResizedImage(image, w, h));
    }

    /** Take off the empty edges of a picture. */
    protected static BufferedImage trimmed(BufferedImage image) {
        int x0 = image.getWidth(), y0 = image.getHeight(), x1 = -1, y1 = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) < 40) continue;
                x0 = Math.min(x0, x);
                x1 = Math.max(x1, x);
                y0 = Math.min(y0, y);
                y1 = Math.max(y1, y);
            }
        }
        return (x1 < 0) ? image
            : image.getSubimage(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
    }

    /** The picture of goods, or of gold for null. */
    protected ImageIcon goodsIcon(GoodsType type, int size) {
        return (type == null)
            ? fitted(ImageLibrary.getUnscaledImage("image.icon.status.gold"),
                     px(size), px(size))
            : new ImageIcon(this.lib.getGoodsTypeImage(type,
                    new Dimension(px(size), -1)));
    }

    private static JScrollPane scroll(JComponent c) {
        final JScrollPane ret = new JScrollPane(c,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        ret.setOpaque(false);
        ret.getViewport().setOpaque(false);
        ret.setBorder(null);
        ret.setViewportBorder(null);
        ret.getVerticalScrollBar().setUnitIncrement(16);
        return ret;
    }

    /** Boards of one kind of wood from the skin. */
    private static final class WoodPanel extends JPanel {

        private final String wood;
        private final int shade;

        public WoodPanel(String wood, int shade, LayoutManager layout) {
            super(layout);
            this.wood = "image.background." + wood;
            this.shade = shade;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final int w = getWidth(), h = getHeight();
            ImageUtils.drawTiledImage(ImageLibrary.getUnscaledImage(this.wood),
                                      g, this, null);
            if (this.shade > 0) {
                g.setColor(new Color(0, 0, 0, this.shade));
                g.fillRect(0, 0, w, h);
            }
            if ("image.background.Wood".equals(this.wood)) return;
            // What lies deeper is in the shade of its edge
            final Insets in = getInsets();
            for (int i = 0; i < 5; i++) {
                g.setColor(new Color(0, 0, 0, 100 * (5 - i) * (5 - i) / 25));
                g.fillRect(in.left, in.top + i, w - in.left - in.right, 1);
                g.fillRect(in.left + i, in.top, 1, h - in.top - in.bottom);
            }
        }
    }

    /** The dark plate below a picture, as with production on the map. */
    private static final class Plate extends JPanel {

        private final Color line;

        public Plate(Color line, LayoutManager layout) {
            super(layout);
            this.line = (line == null)
                ? ImageLibrary.getColor("color.palette.BrownLight") : line;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2 = (Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(29, 19, 13, 235));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            g2.setColor(this.line);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            g2.dispose();
        }
    }

    /** A sheet of parchment, from the pieces of the skin. */
    private final class Sheet extends JPanel {

        public Sheet(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final int c = px(18), w = getWidth(), h = getHeight();
            final int[] x = { 0, c, w - c, w }, y = { 0, c, h - c, h };
            final String[][] piece = { { "nw", "n", "ne" }, { "w", "middle", "e" },
                                       { "sw", "s", "se" } };
            for (int j = 0; j < 3; j++) {
                for (int i = 0; i < 3; i++) {
                    ImageUtils.drawScaled((Graphics2D)g, ImageLibrary
                        .getUnscaledImage("image.border.scrolls_regular."
                            + piece[j][i]), x[i], y[j], x[i + 1] - x[i],
                        y[j + 1] - y[j]);
                }
            }
        }
    }


    // Override Window

    /**
     * {@inheritDoc}
     */
    @Override
    public void dispose() {
        this.cleanup.forEach(Runnable::run);
        this.cleanup.clear();
        super.dispose();
    }
}
