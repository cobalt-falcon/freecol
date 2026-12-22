/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.plaf.basic.BasicPanelUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.util.ImageUtils;

/** A nearly plain light wooden field, using the existing skin texture and frame. */
public final class ColonyBuildingsBackdrop extends JPanel {
    public ColonyBuildingsBackdrop() {
        super(new BorderLayout());
        setUI(new BasicPanelUI());
        setOpaque(false);
        setBorder(BorderFactory.createCompoundBorder(FreeColImageBorder.woodenPanelBorder,
            BorderFactory.createEmptyBorder(8, 8, 8, 8)));
    }
    @Override protected void paintComponent(Graphics g) {
        ImageUtils.drawTiledImage(ImageLibrary.getUnscaledImage("image.background.ColonyBuildingsBackdrop"),
            g, this, getInsets());
        java.awt.Insets in = getInsets();
        g.setColor(new Color(185, 168, 139, 225));
        g.fillRect(in.left, in.top, getWidth()-in.left-in.right, getHeight()-in.top-in.bottom);
    }
}
