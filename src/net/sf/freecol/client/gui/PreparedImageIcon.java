/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL-2.0-or-later. */
package net.sf.freecol.client.gui;

import java.awt.Component;
import java.awt.Graphics;
import java.lang.ref.WeakReference;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import net.sf.freecol.common.resources.ImageCache.PreparedImage;

/** Fixed-size icon whose paint callback never waits for decoding or scaling. */
public final class PreparedImageIcon implements Icon {
    private static final java.util.concurrent.atomic.AtomicLong contentVersion = new java.util.concurrent.atomic.AtomicLong();
    private long observedContentVersion;
    /** Request fresh content on the next paint; cached unrelated images are reused, never cleared. */
    public static void invalidateContent() { contentVersion.incrementAndGet(); }
    private final Supplier<PreparedImage> request;
    private final WeakReference<JComponent> target;
    private PreparedImage image;
    private boolean refreshQueued;

    public PreparedImageIcon(Supplier<PreparedImage> request, JComponent target) {
        this.request = request; this.target = new WeakReference<>(target);
        refresh();
    }
    private void refresh() {
        observedContentVersion = contentVersion.get();
        image = request.get();
        WeakReference<JComponent> reference = target;
        WeakReference<PreparedImageIcon> iconReference = new WeakReference<>(this);
        if (!image.isReady()) image.completion().whenComplete((ready, error) -> SwingUtilities.invokeLater(() -> {
            JComponent component = reference.get();
            if (component != null) {
                component.repaint();
                Throwable cause = error instanceof CompletionException ? error.getCause() : error;
                PreparedImageIcon icon = iconReference.get();
                if (icon != null && (cause instanceof RejectedExecutionException || cause instanceof CancellationException)) {
                    icon.retry();
                }
            }
        }));
    }
    /** A saturated queue must not leave a visible icon empty forever or spin on the EDT. */
    private void retry() {
        if (refreshQueued) return;
        refreshQueued = true;
        WeakReference<PreparedImageIcon> reference = new WeakReference<>(this);
        Timer timer = new Timer(75, event -> {
            PreparedImageIcon icon = reference.get();
            JComponent component = icon == null ? null : icon.target.get();
            if (component == null) return;
            icon.refreshQueued = false;
            icon.refresh();
            component.repaint();
        });
        timer.setRepeats(false);
        timer.start();
    }
    public boolean isReady() { return observedContentVersion == contentVersion.get() && image.isReady() && image.isCurrent(); }
    public int getIconWidth() { return image.getSize().width; }
    public int getIconHeight() { return image.getSize().height; }
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        if ((!image.isCurrent() || observedContentVersion != contentVersion.get()) && !refreshQueued) {
            refreshQueued = true;
            SwingUtilities.invokeLater(() -> {
                refreshQueued = false; refresh();
                JComponent targetComponent = target.get();
                if (targetComponent != null) { targetComponent.revalidate(); targetComponent.repaint(); }
            });
        }
        if (observedContentVersion == contentVersion.get() && image.isCurrent()) graphics.drawImage(image.getImage(), x, y, component);
    }
}
