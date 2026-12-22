/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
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
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.UnitType;

/** Small labelled unit buttons; only the list scrolls, never the dialog footer. */
public final class UnitTypeSelectionPanel extends MigPanel {
    public UnitTypeSelectionPanel(FreeColClient client, List<UnitType> unitTypes,
            Dimension available, Consumer<UnitType> choose) {
        super(new BorderLayout(0, 10));
        ImageLibrary lib = client.getGUI().getFixedImageLibrary();
        JLabel title = Utility.localizedLabel("prompt.selectUnitType");
        title.setHorizontalAlignment(SwingConstants.CENTER);
        Font mainFont = FontLibrary.getMainFont();
        title.setFont(mainFont.deriveFont(Font.BOLD,
            Math.min(mainFont.getSize2D() + 2, Math.max(18, available.height / 20f))));
        add(title, BorderLayout.NORTH);

        // A large global UI scale must not make one card taller than a small viewport.
        Font font = mainFont.deriveFont( Font.PLAIN, Math.min(mainFont.getSize2D(), Math.max(14, available.height / 30f)) );
        int gap = 8;
        int cardWidth = 145;
        int iconWidth = 128;
        int iconHeight = 112;
        int cardHeight = 147;
        int widthBudget = Math.max(160, Math.min(960, available.width - 100));
        int columns = Math.max(1, Math.min(6, (widthBudget - 28 + gap) / (cardWidth + gap)));
        cardWidth = Math.min(cardWidth, widthBudget - 28);
        int rows = Math.max(1, (unitTypes.size() + columns - 1) / columns);

        JPanel grid = new MigPanel(new GridLayout(0, columns, gap, gap));
        grid.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        for (UnitType type : unitTypes) {
            String name = Messages.getName(type);
			
			BufferedImage image = lib.getOriginalUnitTypeImage( type, client.getMyPlayer() );
			BufferedImage slot = new BufferedImage( iconWidth, iconHeight, BufferedImage.TYPE_INT_ARGB );
			java.awt.Graphics2D g = slot.createGraphics();
			int x = ( slot.getWidth() - image.getWidth() ) / 2;
			int y = slot.getHeight() - image.getHeight();
			g.drawImage(image, x, y, null);
			g.dispose();
			
            FreeColButton button = new FreeColButton("", new ImageIcon(slot)).withButtonStyle(FreeColButton.ButtonStyle.SIMPLE);
			button.setRolloverEnabled(true);
            button.setBorder(BorderFactory.createCompoundBorder(FreeColImageBorder.simpleButtonBorder, BorderFactory.createEmptyBorder(5, 6, 5, 6)));
            button.setFont(font);
            java.awt.Insets insets = button.getInsets();
            button.setText(wrappedName(name, button.getFontMetrics(font), cardWidth - insets.left - insets.right - 12));
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
            button.setIconTextGap(5);
            button.setPreferredSize(new Dimension(cardWidth, cardHeight));
            button.setToolTipText(name);
            button.getAccessibleContext().setAccessibleName(name);
            button.setActionCommand(type.getId());
            button.addActionListener(e -> choose.accept(type));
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
            Math.min(contentHeight, Math.min(520, heightBudget))));
        add(scroll, BorderLayout.CENTER);
    }

    /** Explicit line breaks avoid the Swing HTML renderer overflowing a CSS width. */
    private static String wrappedName(String name, java.awt.FontMetrics metrics, int width) {
        StringBuilder html = new StringBuilder("<html><center>");
        String line = "";
        for (String word : name.split("\\s+")) {
            if (!line.isEmpty() && metrics.stringWidth(line + " " + word) > width) {
                html.append(escape(line)).append("<br>");
                line = "";
            }
            // Also handle long unbroken words in translations and mods.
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
