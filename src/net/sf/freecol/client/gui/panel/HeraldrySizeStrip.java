/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.util.function.Supplier;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.heraldry.HeraldryAttribution;
import net.sf.freecol.common.model.heraldry.HeraldryLibrary;

/**
 * Actual-pixel miniatures of one composition, never rescaled for display:
 * the sizes at which flags and arms mostly appear on the map and in reports.
 */
public final class HeraldrySizeStrip extends JPanel {
    /** Settlement, ship and map-label miniature sizes. */
    private static final int[][] FLAGS = {{12, 8}, {18, 12}, {24, 16}, {36, 24}, {48, 32}};
    /** Report, panel and dialog shield sizes. */
    private static final int[] SHIELDS = {20, 32, 48, 64};
    private final Supplier<HeraldryLibrary> library;
    private final HeraldryRenderer renderer;
    private final boolean flags, shields;

    public HeraldrySizeStrip(Supplier<HeraldryLibrary> library, HeraldryRenderer renderer,
            boolean flags, boolean shields) {
        super(new MigLayout("ins 2 0 2 0, gap 10 0, aligny bottom", "", "[bottom]"));
        this.library = library; this.renderer = renderer; this.flags = flags; this.shields = shields;
        setOpaque(false);
        setName("heraldry.sizeStrip");
        setToolTipText(Messages.message("heraldry.smallSizes.tip"));
    }


    /** Shows both forms of one composition; null clears the strip. */
    public void show(HeraldryAttribution flag, HeraldryAttribution arms) {
        removeAll();
        HeraldryLibrary snapshot = library.get();
        boolean valid = true;
        try {
            if (flags && flag != null) snapshot.validate(flag);
            if (shields && arms != null) snapshot.validate(arms);
        } catch (IllegalArgumentException ex) { valid = false; }
        if (valid) {
            if (flags && flag != null) for (int[] size : FLAGS) {
                add(label(new PreparedImageIcon(() -> renderer.requestMiniature(snapshot, flag, size[0], size[1]), this),
                    Integer.toString(size[0])));
            }
            if (flags && shields && flag != null && arms != null) add(new JLabel("  "));
            if (shields && arms != null) for (int size : SHIELDS) {
                add(label(new PreparedImageIcon(() -> renderer.requestDisplay(snapshot, arms,
                    HeraldryRenderer.Form.SHIELD, size, size), this), Integer.toString(size)));
            }
        }
        revalidate(); repaint();
    }

    private static JLabel label(PreparedImageIcon icon, String text) {
        JLabel label = new JLabel(text, icon, SwingConstants.CENTER);
        label.setHorizontalTextPosition(SwingConstants.CENTER);
        label.setVerticalTextPosition(SwingConstants.BOTTOM);
        label.setIconTextGap(2);
        label.setFont(label.getFont().deriveFont(Math.max(9f, label.getFont().getSize2D() * .75f)));
        return label;
    }
}
