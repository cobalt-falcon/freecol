package net.sf.freecol.client.gui.plaf;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Polygon;
import javax.swing.plaf.basic.BasicArrowButton;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;

/** Small wooden arrows shared by selectors, spinners and scrollbars. */
final class FreeColArrowButton extends BasicArrowButton {
    FreeColArrowButton(int direction) {
        super(direction);
        setFocusable(false);
        setRequestFocusEnabled(false);
    }

    @Override
    public Dimension getPreferredSize() {
        int size = Math.max(18, getFont() == null ? 18 : getFont().getSize() + 4);
        return new Dimension(size, size);
    }

    @Override
    public void paint(Graphics graphics) {
        Graphics g = graphics.create();
        try {
            LAFUtilities.drawTiledImage(ImageLibrary.getButtonBackground(), g, this, null);
            LAFUtilities.shade(g, this, getModel().isPressed() ? 0.28f : 0.10f);
            FreeColImageBorder.simpleButtonBorder.paintBorder(this, g, 0, 0, getWidth(), getHeight());
            int r = Math.max(1, Math.min(4, (Math.min(getWidth(), getHeight()) - 5) / 2));
            int x = getWidth() / 2, y = getHeight() / 2;
            if (getModel().isPressed()) { x++; y++; }
            Polygon arrow;
            switch (getDirection()) {
            case NORTH: arrow = new Polygon(new int[]{x-r,x+r,x}, new int[]{y+r/2,y+r/2,y-r},3); break;
            case WEST: arrow = new Polygon(new int[]{x+r/2,x+r/2,x-r}, new int[]{y-r,y+r,y},3); break;
            case EAST: arrow = new Polygon(new int[]{x-r/2,x-r/2,x+r}, new int[]{y-r,y+r,y},3); break;
            default: arrow = new Polygon(new int[]{x-r,x+r,x}, new int[]{y-r/2,y-r/2,y+r},3);
            }
            g.setColor(isEnabled() ? ImageLibrary.getColor("color.selection.foreground")
                : javax.swing.UIManager.getColor("Button.disabledText"));
            g.fillPolygon(arrow);
        } finally { g.dispose(); }
    }
}
