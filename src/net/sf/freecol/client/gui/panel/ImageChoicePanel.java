/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;


/**
 * A bounded grid of cards, each a picture with its name below, to
 * choose one thing from: goods, buildings.  Laid out like the
 * {@link UnitTypeSelectionPanel}.
 *
 * @param <T> The type of the things to choose from.
 */
public final class ImageChoicePanel<T> extends MigPanel {

    private static final int ICON_WIDTH = 128, ICON_HEIGHT = 96;


    /**
     * Create the panel.
     *
     * @param prompt The title above the cards.
     * @param choices The things to choose from, each with a name and
     *     an icon (the icon may be missing).
     * @param available The room there is on screen.
     * @param choose Called with the thing chosen.
     */
    public ImageChoicePanel(StringTemplate prompt, List<ChoiceItem<T>> choices,
                            Dimension available, Consumer<T> choose) {
        super(new BorderLayout(0, 10));
        JLabel title = new JLabel(Messages.message(prompt));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        Font mainFont = FontLibrary.getMainFont();
        title.setFont(mainFont.deriveFont(Font.BOLD,
            Math.min(mainFont.getSize2D() + 2, Math.max(18, available.height / 20f))));
        add(title, BorderLayout.NORTH);

        Font font = mainFont.deriveFont(Font.PLAIN,
            Math.min(mainFont.getSize2D(), Math.max(14, available.height / 30f)));
        int gap = 8;
        int cardWidth = 145;
        int cardHeight = 150;
        int widthBudget = Math.max(160, Math.min(960, available.width - 100));
        int columns = Math.max(1, Math.min(6, (widthBudget - 28 + gap) / (cardWidth + gap)));
        cardWidth = Math.min(cardWidth, widthBudget - 28);
        int rows = Math.max(1, (choices.size() + columns - 1) / columns);

        JPanel grid = new MigPanel(new GridLayout(0, columns, gap, gap));
        grid.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        for (ChoiceItem<T> item : choices) {
            final String name = item.toString();
            FreeColButton button = new FreeColButton("", new ImageIcon(slot(item.getIcon())))
                .withButtonStyle(FreeColButton.ButtonStyle.SIMPLE);
            button.setRolloverEnabled(true);
            button.setBorder(BorderFactory.createCompoundBorder(
                FreeColImageBorder.simpleButtonBorder,
                BorderFactory.createEmptyBorder(5, 6, 5, 6)));
            button.setFont(font);
            java.awt.Insets insets = button.getInsets();
            button.setText(wrappedName(name, button.getFontMetrics(font),
                cardWidth - insets.left - insets.right - 12));
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
            button.setIconTextGap(5);
            button.setPreferredSize(new Dimension(cardWidth, cardHeight));
            button.setToolTipText((item.getToolTipText() != null)
                ? item.getToolTipText() : name);
            button.getAccessibleContext().setAccessibleName(name);
            button.setEnabled(item.isEnabled());
            final T object = item.getObject();
            button.addActionListener(e -> choose.accept(object));
            grid.add(button);
        }
        JScrollPane scroll = new JScrollPane(grid,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(Math.max(20, cardHeight / 3));
        int heightBudget = Math.max(80, available.height - 210 - title.getPreferredSize().height);
        int contentHeight = rows * cardHeight + (rows - 1) * gap + 4;
        scroll.setPreferredSize(new Dimension(columns * cardWidth + (columns - 1) * gap + 28,
            Math.min(contentHeight, Math.min(820, heightBudget))));
        add(scroll, BorderLayout.CENTER);
    }

    /**
     * Fit a picture into the fixed space above a name: shrunk to fit,
     * small pictures (goods) grown to at most twice their size, and
     * standing on the bottom.
     *
     * @param icon The picture, or null.
     * @return The picture in its slot.
     */
    private static BufferedImage slot(ImageIcon icon) {
        BufferedImage slot = new BufferedImage(ICON_WIDTH, ICON_HEIGHT,
                                               BufferedImage.TYPE_INT_ARGB);
        if (icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) {
            return slot;
        }
        final Image image = icon.getImage();
        final int w = icon.getIconWidth(), h = icon.getIconHeight();
        double scale = Math.min(2.0, Math.min((double)ICON_WIDTH / w,
                                              (double)ICON_HEIGHT / h));
        int sw = Math.max(1, (int)Math.round(w * scale)),
            sh = Math.max(1, (int)Math.round(h * scale));
        Graphics2D g = slot.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                           RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, (ICON_WIDTH - sw) / 2, ICON_HEIGHT - sh, sw, sh, null);
        g.dispose();
        return slot;
    }

    private static String wrappedName(String name, java.awt.FontMetrics metrics, int width) {
        StringBuilder html = new StringBuilder("<html><center>");
        String line = "";
        for (String word : name.split("\\s+")) {
            if (!line.isEmpty() && metrics.stringWidth(line + " " + word) > width) {
                html.append(escape(line)).append("<br>");
                line = "";
            }
            for (int start = 0; start < word.length();) {
                int end = start + 1;
                while (end < word.length()
                        && metrics.stringWidth(word.substring(start, end + 1)) <= width) end++;
                if (!line.isEmpty()) line += " ";
                line += word.substring(start, end);
                start = end;
                if (start < word.length()) {
                    html.append(escape(line)).append("<br>");
                    line = "";
                }
            }
        }
        return html.append(escape(line)).append("</center></html>").toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
