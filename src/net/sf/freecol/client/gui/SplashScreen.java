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

package net.sf.freecol.client.gui;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.GraphicsDevice;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;


/**
 * Class to contain the splash screen.
 */
public final class SplashScreen extends JFrame {

    /**
     * Initialize the splash screen.
     *
     * @param gd The {@code GraphicsDevice} to display on.
     * @param splashStream An {@code InputStream} to read content from.
     * @exception IOException on I/O error.
     */
    public SplashScreen(GraphicsDevice gd, InputStream splashStream)
        throws IOException {
        super(gd.getDefaultConfiguration());
        
        BufferedImage im = ImageIO.read(splashStream);
        if (im == null) throw new IOException("Unsupported splash image");
        Rectangle bounds = gd.getDefaultConfiguration().getBounds();
        double scale = Math.min(1.0, Math.min(bounds.width * 0.8 / im.getWidth(),
                                              bounds.height * 0.8 / im.getHeight()));
        if (scale < 1.0) {
            im = net.sf.freecol.common.util.ImageUtils.createResizedImage(im,
                Math.max(1, (int) Math.round(im.getWidth() * scale)),
                Math.max(1, (int) Math.round(im.getHeight() * scale)), true);
        }
        setUndecorated(true);
        if (gd.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)) {
            setBackground(new Color(0, 0, 0, 0));
            getRootPane().setOpaque(false);
            ((javax.swing.JComponent) getContentPane()).setOpaque(false);
        } else {
            getContentPane().setBackground(Color.BLACK);
        }
        this.getContentPane().add(new JLabel(new ImageIcon(im)));
        this.pack();
        this.setLocation(bounds.x + (bounds.width - getWidth()) / 2,
                         bounds.y + (bounds.height - getHeight()) / 2);
    }
}
