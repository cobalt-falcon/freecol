package net.sf.freecol.client.gui;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Window and taskbar icons, at native Windows icon sizes with preserved proportions. */
public final class ApplicationIcon {
    private ApplicationIcon() {}

    public static List<Image> getImages() {
        BufferedImage source = ImageLibrary.getUnscaledImage("image.miscicon.FrameIcon");
        List<Image> icons = new ArrayList<>();
        for (int size : new int[] {16, 24, 32, 48, 64, 128, 256}) {
            BufferedImage icon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            double scale = Math.min((double) size / source.getWidth(), (double) size / source.getHeight());
            int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
            int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
            Graphics2D g = icon.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source, (size - width) / 2, (size - height) / 2, width, height, null);
            g.dispose(); icons.add(icon);
        }
        return icons;
    }

    public static void installTaskbarIcon(List<Image> icons) {
        if (Taskbar.isTaskbarSupported()) {
            Taskbar taskbar = Taskbar.getTaskbar();
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.setIconImage(icons.get(icons.size() - 1));
        }
    }
}
