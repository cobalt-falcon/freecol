package net.sf.freecol.client.gui.panel;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.BorderFactory;
import javax.swing.JLabel;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.resources.ResourceManager;


public class FreeColScrollLabel extends JLabel {

    private final BufferedImage left;
    private final BufferedImage middle;
    private final BufferedImage right;

    private final int scrollHeight;
    private final int leftWidth;
    private final int rightWidth;
    private final int minMiddleWidth;


    public FreeColScrollLabel(JLabel label, String style,
                              int height, int minMiddleWidth) {

        super(label.getText(), CENTER);

        setFont(label.getFont());
        setOpaque(false);
        setVerticalAlignment(CENTER);

        setForeground(ResourceManager.getColor(
                "color.palette.BrownDarkest",
                new Color(0x1d130d)));

        // Load scroll elements.
        final String key = "image.scroll." + style;

        left = ImageLibrary.getUnscaledImage(key + ".left");
        middle = ImageLibrary.getUnscaledImage(key + ".middle");
        right = ImageLibrary.getUnscaledImage(key + ".right");

        // Ensure sufficient vertical space for the text.
        scrollHeight = Math.max(height, (int) Math.ceil(
                getFontMetrics(getFont()).getHeight() / 0.60));

        this.minMiddleWidth = minMiddleWidth;

        // Preserve the proportions of the end pieces.
        leftWidth = scaledWidth(left);
        rightWidth = scaledWidth(right);

        // Restrict the text to the middle section.
        final int padding = Math.max(4, scrollHeight / 8);

        setBorder(BorderFactory.createEmptyBorder(
                0, leftWidth + padding,
                0, rightWidth + padding));
    }


    private int scaledWidth(BufferedImage image) {
        return Math.max(1, (int) Math.round(
                image.getWidth() * (double) scrollHeight
                / image.getHeight()));
    }


    @Override
    public Dimension getPreferredSize() {

        Dimension size = super.getPreferredSize();

        size.width = Math.max(size.width,
                leftWidth + minMiddleWidth + rightWidth);

        size.height = Math.max(size.height, scrollHeight);

        return size;
    }


    @Override
    protected void paintComponent(Graphics g) {

        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        final int y = (getHeight() - scrollHeight) / 2;

        final int middleWidth = Math.max(0,
                getWidth() - leftWidth - rightWidth);

        // Draw the variable middle section.
        g2.drawImage(middle,
                leftWidth, y,
                middleWidth, scrollHeight, null);

        // Draw the fixed end pieces.
        g2.drawImage(left,
                0, y,
                leftWidth, scrollHeight, null);

        g2.drawImage(right,
                getWidth() - rightWidth, y,
                rightWidth, scrollHeight, null);

        g2.dispose();

        // Draw the text above the parchment.
        super.paintComponent(g);
    }
}
