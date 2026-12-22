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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.JLabel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;


/**
 * A selectable card on a wooden panel, in a group of choices: parchment in
 * a dark wooden frame, with an optional picture (a portrait above its
 * caption) or a title with a description.  The chosen card glows golden.
 * It is a toggle button, so a {@code ButtonGroup} makes the choice
 * exclusive and the keyboard works as usual.
 */
public class ChoiceCard extends JToggleButton {

    /** Room around the frame for the glow of a chosen card. */
    public static final int GLOW = 9;

    private static final Color FRAME = new Color(0x36, 0x23, 0x18);
    private static final Color INK = new Color(0x1d, 0x13, 0x0d);
    private static final Color INK_SOFT = new Color(0x4f, 0x33, 0x22);
    private static final Color GOLD = new Color(0xec, 0xc8, 0x6f);
    /** Painted backdrop of a portrait: dusky sky above warm earth. */
    private static final Color SKY = new Color(0x8e, 0x9c, 0xb2);
    private static final Color EARTH = new Color(0xc8, 0xa4, 0x6c);

    private final String title;
    private final String description;
    private final Image picture;
    private final JLabel renderer = new JLabel();
    /** Fill the picture area (cropping), for landscape pictures. */
    private boolean fillPicture = false;
    /** A smaller caption, for small picture cards. */
    private boolean smallCaption = false;
    /** The colour of the glow of a chosen card. */
    private Color glow = GOLD;
    /** A ribbon across the picture, such as the name of a player. */
    private String banner = null;
    /** Greyed out: shown, but not taking part. */
    private boolean greyed = false;
    /** A fixed caption font, so cards in a row match. */
    private Font captionFont = null;
    /** Optional texture for a wooden card instead of the portrait sky/paper backdrop. */
    private String backgroundTexture;

    public ChoiceCard withWoodBackground() {
        backgroundTexture = "image.background.WoodLightest";
        return this;
    }

    private void paintWood(Graphics2D g, int x, int y, int w, int h) {
        BufferedImage wood = ImageLibrary.getUnscaledImage(backgroundTexture);
        g.setPaint(new TexturePaint(wood, new Rectangle2D.Double(0, 0, wood.getWidth(), wood.getHeight())));
        g.fillRect(x, y, w, h);
    }


    /**
     * Create a card.
     *
     * @param id An identifier, kept as the component name.
     * @param title The title (caption under a picture).
     * @param description An optional description (cards without picture).
     * @param picture An optional picture.
     * @param size The size of the card, glow margin included.
     */
    public ChoiceCard(String id, String title, String description,
                      Image picture, Dimension size) {
        this.title = title;
        this.description = description;
        this.picture = picture;
        setName(id);
        setText(title); // for accessibility; painted by this class
        setToolTipText(null);
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
    }

    /**
     * Fill the whole picture area with the picture, cropping what does
     * not fit, instead of fitting a standing figure into it.
     *
     * @param fill True to fill.
     * @return This card.
     */
    public ChoiceCard withFilledPicture(boolean fill) {
        this.fillPicture = fill;
        return this;
    }

    /**
     * Use a smaller caption font, leaving more room to the picture.
     *
     * @param small True for a small caption.
     * @return This card.
     */
    public ChoiceCard withCaptionFont(Font font) {
        this.captionFont = font;
        return this;
    }

    /**
     * Use a smaller caption font, leaving more room to the picture.
     *
     * @param small True for a small caption.
     * @return This card.
     */
    public ChoiceCard withSmallCaption(boolean small) {
        this.smallCaption = small;
        return this;
    }

    /**
     * Set the colour of the glow of a chosen card.
     *
     * @param color The glow colour.
     * @return This card.
     */
    public ChoiceCard withGlow(Color color) {
        this.glow = (color == null) ? GOLD : color;
        return this;
    }

    /**
     * Set a ribbon across the picture.
     *
     * @param text The text, or null for none.
     */
    public void setBanner(String text) {
        this.banner = text;
        repaint();
    }

    /**
     * Grey the card out: it is shown but does not take part.
     *
     * @param greyed True to grey out.
     */
    public void setGreyed(boolean greyed) {
        this.greyed = greyed;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        final Graphics2D g2 = (Graphics2D)g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        final int x = GLOW, y = GLOW, w = getWidth() - 2 * GLOW,
            h = getHeight() - 2 * GLOW;
        if (w <= 0 || h <= 0) { g2.dispose(); return; }

        // Golden glow around a chosen card.
        if (isSelected()) {
            for (int i = GLOW; i > 0; i--) {
                g2.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(),
                                      (int)(150.0 * (GLOW - i + 1) / (GLOW + 1) / 2.2)));
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(x - i, y - i, w + 2 * i - 1, h + 2 * i - 1,
                                 2 * i + 4, 2 * i + 4);
            }
        }

        // Wooden frame, then the parchment or painted backdrop.
        g2.setColor(FRAME);
        g2.fillRoundRect(x, y, w, h, 6, 6);
        final int ix = x + 5, iy = y + 5, iw = w - 10, ih = h - 10;
        if (backgroundTexture != null) {
            paintWood(g2, ix, iy, iw, ih);
        } else if (picture != null) {
            g2.setPaint(new GradientPaint(0, iy, SKY, 0, iy + ih, EARTH));
            g2.fillRect(ix, iy, iw, ih);
            paintTexture(g2, ix, iy, iw, ih, 0.30f);
        } else {
            g2.setColor(new Color(0xe9, 0xd8, 0xb0));
            g2.fillRect(ix, iy, iw, ih);
            paintTexture(g2, ix, iy, iw, ih, 0.85f);
        }
        if (getModel().isRollover() && !isSelected() && isEnabled()) {
            g2.setColor(new Color(255, 245, 220, 40));
            g2.fillRect(ix, iy, iw, ih);
        }
        g2.setColor(isSelected() ? glow : new Color(GOLD.getRed(), GOLD.getGreen(),
                                                    GOLD.getBlue(), 110));
        g2.setStroke(new BasicStroke(isSelected() ? 2f : 1f));
        g2.drawRect(ix - 1, iy - 1, iw + 1, ih + 1);

        if (picture != null) {
            paintPortrait(g2, ix, iy, iw, ih);
        } else {
            paintText(g2, ix, iy, iw, ih);
        }
        if (banner != null && !banner.isEmpty()) paintBanner(g2, ix, iy, iw, ih);
        if (greyed) {
            // Washed out: a grey veil over parchment and picture.
            g2.setColor(new Color(70, 62, 55, 150));
            g2.fillRect(ix, iy, iw, ih);
        }
        if (!isEnabled()) {
            g2.setColor(new Color(40, 25, 15, 120));
            g2.fillRect(x, y, w, h);
        }
        g2.dispose();
    }

    /** The height of the ribbon, 0 without one. */
    private int bannerHeight(Graphics2D g2) {
        return (banner == null || banner.isEmpty()) ? 0
            : g2.getFontMetrics(FontLibrary.getScaledFont("normal-bold-smaller"))
                .getHeight() + 4;
    }

    private void paintBanner(Graphics2D g2, int x, int y, int w, int h) {
        final Font font = FontLibrary.getScaledFont("normal-bold-smaller");
        final java.awt.FontMetrics fm = g2.getFontMetrics(font);
        // Along the bottom of the picture, just above the caption.
        final Font cf = (captionFont != null) ? captionFont
            : FontLibrary.getScaledFont(smallCaption ? "normal-bold-smaller" : "normal-bold-small");
        final int caption = cf.getSize() + (smallCaption ? 8 : 14);
        final int bh = fm.getHeight() + 4, by = y + h - caption - bh - 2;
        g2.setColor(new Color(0x36, 0x23, 0x18, 215));
        g2.fillRect(x, by, w, bh);
        g2.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 200));
        g2.drawLine(x, by, x + w - 1, by);
        g2.drawLine(x, by + bh - 1, x + w - 1, by + bh - 1);
        String text = banner;
        while (text.length() > 3 && fm.stringWidth(text) > w - 8) {
            text = text.substring(0, text.length() - 2) + "…";
            text = text.replace("……", "…");
        }
        g2.setFont(font);
        g2.setColor(new Color(0xf1, 0xe2, 0xbd));
        g2.drawString(text, x + (w - fm.stringWidth(text)) / 2,
                      by + 2 + fm.getAscent());
    }

    private static void paintTexture(Graphics2D g2, int x, int y, int w, int h,
                                     float alpha) {
        final BufferedImage paper = ImageLibrary.getUnscaledImage("image.background.Paper");
        if (paper == null) return;
        final Graphics2D gt = (Graphics2D)g2.create();
        gt.setComposite(java.awt.AlphaComposite.getInstance(
            java.awt.AlphaComposite.SRC_OVER, alpha));
        gt.setPaint(new TexturePaint(paper, new Rectangle2D.Double(
            x, y, paper.getWidth(), paper.getHeight())));
        gt.fillRect(x, y, w, h);
        gt.dispose();
    }

    private void paintPortrait(Graphics2D g2, int x, int y, int w, int h) {
        final Font font = (captionFont != null) ? captionFont
            : FontLibrary.getScaledFont(smallCaption
                ? "normal-bold-smaller" : "normal-bold-small");
        // A ribbon gets a strip of its own between picture and caption.
        final int caption = font.getSize() + (smallCaption ? 8 : 14)
            + bannerHeight(g2);
        if (fillPicture) {
            final int ph = h - caption;
            final double scale = Math.max((double)w / picture.getWidth(null),
                                          (double)ph / picture.getHeight(null));
            final int dw = (int)Math.round(picture.getWidth(null) * scale),
                dh = (int)Math.round(picture.getHeight(null) * scale);
            final Graphics2D gp = (Graphics2D)g2.create(x, y, w, ph);
            net.sf.freecol.common.util.ImageUtils.drawScaled(gp, picture,
                (w - dw) / 2, (ph - dh) / 2, dw, dh);
            gp.dispose();
        } else {
            final int ph = h - caption - 6, pw = w - 8;
            final double scale = Math.min((double)pw / picture.getWidth(null),
                                          (double)ph / picture.getHeight(null));
            final int dw = (int)Math.round(picture.getWidth(null) * scale),
                dh = (int)Math.round(picture.getHeight(null) * scale);
            net.sf.freecol.common.util.ImageUtils.drawScaled(g2, picture,
                x + (w - dw) / 2, y + 4 + (ph - dh), dw, dh);
        }
        // Caption on a parchment band (the ribbon sits just above it).
        final int band = caption - bannerHeight(g2);
        final int by = y + h - band;
        if (backgroundTexture != null) paintWood(g2, x, by, w, band);
        else {
            g2.setColor(new Color(0xe9, 0xd8, 0xb0));
            g2.fillRect(x, by, w, band);
            paintTexture(g2, x, by, w, band, 0.85f);
        }
        g2.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), 160));
        g2.drawLine(x, by, x + w - 1, by);
        // Shrink the caption until it fits.
        Font f = font;
        while (f.getSize() > 9
            && g2.getFontMetrics(f).stringWidth(title) > w - 10) {
            f = f.deriveFont((float)(f.getSize() - 1));
        }
        g2.setFont(f);
        g2.setColor(INK);
        final int tw = g2.getFontMetrics().stringWidth(title);
        g2.drawString(title, x + (w - tw) / 2,
                      by + (band + g2.getFontMetrics().getAscent()
                            - g2.getFontMetrics().getDescent()) / 2);
    }

    private void paintText(Graphics2D g2, int x, int y, int w, int h) {
        final StringBuilder sb = new StringBuilder("<html><div style='text-align:center'>");
        sb.append((description == null) ? escape(title)
                  : "<b>" + escape(title) + "</b>");
        if (description != null && !description.isEmpty()) {
            sb.append("<br><span style='font-weight:normal'>")
              .append(escape(description)).append("</span>");
        }
        sb.append("</div></html>");
        renderer.setText(sb.toString());
        renderer.setFont(FontLibrary.getScaledFont((description == null)
                ? "normal-bold-small" : "normal-plain-smaller"));
        renderer.setForeground((description == null) ? INK : INK_SOFT);
        renderer.setHorizontalAlignment(SwingConstants.CENTER);
        renderer.setVerticalAlignment(SwingConstants.CENTER);
        renderer.setSize(w - 16, h - 10);
        final Graphics2D gl = (Graphics2D)g2.create(x + 8, y + 5, w - 16, h - 10);
        renderer.paint(gl);
        gl.dispose();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
