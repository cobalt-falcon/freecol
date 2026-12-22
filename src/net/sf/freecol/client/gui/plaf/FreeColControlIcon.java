package net.sf.freecol.client.gui.plaf;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.Serializable;
import javax.swing.AbstractButton;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.plaf.UIResource;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.common.resources.ResourceManager;

/** Small artwork-based controls with consistent focus, press and disabled states. */
final class FreeColControlIcon implements Icon, UIResource, Serializable {
    private static final long serialVersionUID = 1L;
    private final String emptyKey, selectedKey, markKey;
    private final boolean round;

    FreeColControlIcon(String emptyKey, String selectedKey, String markKey, boolean round) {
        this.emptyKey = emptyKey;
        this.selectedKey = selectedKey;
        this.markKey = markKey;
        this.round = round;
    }

    @Override public int getIconWidth() { return Math.max(1, FontLibrary.getMainFont().getSize() * 3 / 2); }
    @Override public int getIconHeight() { return getIconWidth(); }

    @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
        AbstractButton button = (AbstractButton) c;
        ButtonModel model = button.getModel();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int size = getIconWidth();
            int inset = model.isEnabled() && model.isPressed() && model.isArmed() ? 1 : 0;
            int paintedSize = Math.max(1, size - inset * 2);
            if (!model.isEnabled()) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            }
            if (!round) {
                // The checkbox has a recessed wooden well even on a light panel.
                g.setColor(new Color(43, 33, 23));
                g.fillRect(x + inset + 1, y + inset + 1,
                    Math.max(0, paintedSize - 2), Math.max(0, paintedSize - 2));
            }
            BufferedImage base = ResourceManager.getImage(model.isSelected() ? selectedKey : emptyKey,
                new Dimension(paintedSize, paintedSize), false);
            g.drawImage(base, x + inset, y + inset, null);
            if (model.isSelected() && markKey != null) {
                int markSize = Math.max(1, paintedSize * 2 / 3);
                BufferedImage mark = ResourceManager.getImage(markKey, new Dimension(markSize, markSize), false);
                g.drawImage(mark, x + (size - mark.getWidth()) / 2, y + (size - mark.getHeight()) / 2, null);
            }
            if (model.isEnabled() && button.isFocusPainted() && c.hasFocus()) {
                Shape outline = round ? new Ellipse2D.Float(x + .5f, y + .5f, size - 1, size - 1)
                    : new Rectangle2D.Float(x + .5f, y + .5f, size - 1, size - 1);
                // A dark edge keeps keyboard focus legible on parchment as well as wood.
                g.setColor(new Color(43, 33, 23));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f, new float[] {1f, 2f}, 0f));
                g.draw(outline);
                g.setColor(new Color(201, 177, 106));
                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f, new float[] {1f, 2f}, 0f));
                g.draw(outline);
            }
        } finally {
            g.dispose();
        }
    }
}
