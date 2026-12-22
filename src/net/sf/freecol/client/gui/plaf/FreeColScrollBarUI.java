package net.sf.freecol.client.gui.plaf;

import java.awt.Graphics;
import java.awt.Rectangle;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;

/** Wooden scrollbar painting with the standard Swing scrolling behaviour. */
public class FreeColScrollBarUI extends BasicScrollBarUI {
    public static ComponentUI createUI(JComponent c) { return new FreeColScrollBarUI(); }
    @Override protected JButton createDecreaseButton(int direction) { return new FreeColArrowButton(direction); }
    @Override protected JButton createIncreaseButton(int direction) { return new FreeColArrowButton(direction); }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle bounds) {
        g.setColor(UIManager.getColor("ScrollBar.track"));
        g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent c, Rectangle bounds) {
        if (!c.isEnabled() || bounds.isEmpty()) return;
        Graphics g = graphics.create();
        try {
            g.clipRect(bounds.x, bounds.y, bounds.width, bounds.height);
            LAFUtilities.drawTiledImage(ImageLibrary.getButtonBackground(), g, c, null);
            FreeColImageBorder.simpleButtonBorder.paintBorder(c, g, bounds.x, bounds.y, bounds.width, bounds.height);
            g.setColor(UIManager.getColor("ScrollBar.thumbHighlight"));
            int x = bounds.x + bounds.width/2, y = bounds.y + bounds.height/2;
            for (int i = -2; i <= 2; i += 2) {
                if (((JScrollBar)c).getOrientation() == JScrollBar.VERTICAL) g.drawLine(x-3,y+i,x+3,y+i);
                else g.drawLine(x+i,y-3,x+i,y+3);
            }
        } finally { g.dispose(); }
    }
}
