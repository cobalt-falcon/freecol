package net.sf.freecol.client.gui.panel;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.BorderFactory;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.util.ImageUtils;

/** A resizable nine-piece parchment panel with a cached drop shadow. */
public class FreeColParchmentPanel extends MigPanel {

    private static final int OVERLAP = 5;
    private static final int SHADOW_RADIUS = 10;
    private static final float SHADOW_OPACITY = 0.75f;

    private final BufferedImage middle;
    private final BufferedImage n, e, s, w;
    private final BufferedImage nw, ne, sw, se;
    private final float scale;
    private final int top, bottom, left, right;
    private final int overlap;
    private final int shadowRadius, shadowPadding;

    private BufferedImage parchment;

    public FreeColParchmentPanel(ImageLibrary imageLibrary,
                                 String style, LayoutManager layout) {
        this(imageLibrary, style, layout, 1.0f);
    }

    /** artworkScale adjusts the border size independently of the GUI scale. */
    public FreeColParchmentPanel(ImageLibrary imageLibrary,
                                 String style, LayoutManager layout,
                                 float artworkScale) {
        super(layout);
        final String key = "image.border.scrolls_" + style;
        scale = Math.max(0.01f, artworkScale * imageLibrary.getScaleFactor());

        middle = ImageLibrary.getUnscaledImage(key + ".middle");
        n = ImageLibrary.getUnscaledImage(key + ".n");
        e = ImageLibrary.getUnscaledImage(key + ".e");
        s = ImageLibrary.getUnscaledImage(key + ".s");
        w = ImageLibrary.getUnscaledImage(key + ".w");
        nw = ImageLibrary.getUnscaledImage(key + ".nw");
        ne = ImageLibrary.getUnscaledImage(key + ".ne");
        sw = ImageLibrary.getUnscaledImage(key + ".sw");
        se = ImageLibrary.getUnscaledImage(key + ".se");

        top = scaled(n.getHeight());
        bottom = scaled(s.getHeight());
        left = scaled(w.getWidth());
        right = scaled(e.getWidth());
        overlap = Math.min(Math.round(OVERLAP * scale),
                Math.min(Math.min(top, bottom), Math.min(left, right)));

        shadowRadius = Math.max(1, Math.round(SHADOW_RADIUS * imageLibrary.getScaleFactor()));
        shadowPadding = 2 * shadowRadius + 1;

        setOpaque(false);
        // Include the shadow in the layout, so it is not clipped.
        setBorder(BorderFactory.createEmptyBorder(
                top + shadowPadding, left + shadowPadding,
                bottom + shadowPadding, right + shadowPadding));
    }

    /** Space reserved around the visible parchment for its shadow. */
    public int getShadowPadding() {
        return shadowPadding;
    }

    private int scaled(int pixels) {
        return Math.max(1, Math.round(pixels * scale));
    }

    private void drawCorner(Graphics2D g, BufferedImage image, int x, int y) {
        g.drawImage(image, x, y, scaled(image.getWidth()),
                scaled(image.getHeight()), null);
    }

    private BufferedImage createParchment(int width, int height) {
        final int innerWidth = width - left - right;
        final int innerHeight = height - top - bottom;
        // Extra transparent padding keeps the Gaussian convolution away
        // from the image boundary (ImageUtils uses EDGE_ZERO_FILL).
        BufferedImage image = new BufferedImage(width + 2 * shadowRadius,
                height + 2 * shadowRadius, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.translate(shadowRadius, shadowRadius);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        // The middle extends behind the transparent inner edges.
        g.drawImage(middle, left - overlap, top - overlap,
                innerWidth + 2 * overlap, innerHeight + 2 * overlap, null);

        // Straight edges stretch along their length only.
        g.drawImage(n, left, 0, innerWidth, top, null);
        g.drawImage(s, left, height - bottom, innerWidth, bottom, null);
        g.drawImage(w, 0, top, left, innerHeight, null);
        g.drawImage(e, width - right, top, right, innerHeight, null);

        // Corners keep their proportions and do not stretch with the panel.
        drawCorner(g, nw, 0, 0);
        drawCorner(g, ne, width - scaled(ne.getWidth()), 0);
        drawCorner(g, sw, 0, height - scaled(sw.getHeight()));
        drawCorner(g, se, width - scaled(se.getWidth()),
                height - scaled(se.getHeight()));
        g.dispose();

        // This utility returns the original image with its shadow and padding.
        return ImageUtils.createShadowedImage(image, shadowRadius, SHADOW_OPACITY);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        final int width = getWidth() - 2 * shadowPadding;
        final int height = getHeight() - 2 * shadowPadding;
        if (width <= left + right || height <= top + bottom) return;

        if (parchment == null || parchment.getWidth() != getWidth()
                || parchment.getHeight() != getHeight()) {
            parchment = createParchment(width, height);
        }
        g.drawImage(parchment, 0, 0, null);
    }
}
