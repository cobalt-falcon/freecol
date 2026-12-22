package net.sf.freecol.client.gui.mapviewer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.logging.Logger;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import net.sf.freecol.FreeCol;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.debug.FreeColDebugger;

/**
 * A component using {@code MapViewer} to display the map, or to display
 * various background images when the map is unavailable.
 */
public class CanvasMapViewer extends JComponent {
    
    private static final Logger logger = Logger.getLogger(CanvasMapViewer.class.getName());

    private final FreeColClient freeColClient;
    private final MapViewer mapViewer;
    private net.sf.freecol.common.model.Game lastRenderedGame;
    
    private double averageFullMapRenderTimeInMillis = 0;
    private long fullMapRenderNumber = 0;
    private long lastFullMapRenderTimeInMillis = 0;

    private Rectangle editorSelection;

    public void setEditorSelection(Rectangle selection) {
        Rectangle previous = editorSelection;
        editorSelection = selection == null ? null : new Rectangle(selection);
        if (previous != null) repaint(previous.x - 2, previous.y - 2, previous.width + 5, previous.height + 5);
        if (selection != null) repaint(selection.x - 2, selection.y - 2, selection.width + 5, selection.height + 5);
    }

    public CanvasMapViewer(FreeColClient freeColClient, MapViewer mapViewer) {
        this.freeColClient = freeColClient;
        this.mapViewer = mapViewer;
        setLayout(null);
    }
    
    
    /**
     * Change the displayed map size.
     *
     * @param size The new map size.
     */
    public void changeSize(Dimension size) {
        setSize(size);
        mapViewer.changeSize(size);
    }
    
    public void paintImmediately() {
        if (!isMapAvailable()) {
            return;
        }
        
        paintImmediately(0, 0, getWidth(), getHeight());
        //Toolkit.getDefaultToolkit().sync();
    }
    
    @Override
    protected void paintComponent(Graphics g) {
        final long startTime = System.currentTimeMillis();
        super.paintComponent(g);
        
        final Dimension size = getSize();
        final Graphics2D g2d = (Graphics2D) g;

        boolean fullMapRenderedWithoutUsingBackBuffer = false;
        
        if (isMapAvailable()) {
            final long renderStarted = System.nanoTime();
            fullMapRenderedWithoutUsingBackBuffer = this.mapViewer.displayMap(g2d, size);
            if (lastRenderedGame != freeColClient.getGame()) {
                lastRenderedGame = freeColClient.getGame();
                logger.info(String.format(java.util.Locale.ROOT,
                    "First map image: render_ms=%.1f viewport=%dx%d scale=%.3f",
                    (System.nanoTime() - renderStarted) / 1e6, size.width, size.height,
                    freeColClient.getGUI().getScaledImageLibrary().getScaleFactor()));
                freeColClient.savedGameMapReady();
                final net.sf.freecol.common.model.Game preparedGame = freeColClient.getGame();
                SwingUtilities.invokeLater(() -> {
                    if (freeColClient.getGame() == preparedGame && !freeColClient.isMapEditor()) {
                        freeColClient.getGUI().prepareColonyImages();
                    }
                });
            }
        } else if (this.freeColClient.isMapEditor()) {
            lastRenderedGame = null;
            paintBlackBackground(g2d, size);
        } else { /* main menu */
            lastRenderedGame = null;
            paintMainMenuBackground(g2d, size);
        }
        
        if (editorSelection != null) {
            Graphics2D selectionGraphics = (Graphics2D) g2d.create();
            selectionGraphics.setColor(new Color(255, 255, 255, 35));
            selectionGraphics.fill(editorSelection);
            selectionGraphics.setColor(new Color(255, 255, 255, 180));
            selectionGraphics.draw(editorSelection);
            selectionGraphics.dispose();
        }
        if (FreeColDebugger.debugRendering()) {
            drawRenderingTimeStrings(g, startTime, fullMapRenderedWithoutUsingBackBuffer);
        }
    }

    private boolean isMapAvailable() {
        return this.freeColClient != null
                && this.freeColClient.getGame() != null
                && this.freeColClient.getGame().getMap() != null
                && this.mapViewer.getMapViewerBounds().getFocus() != null
                && this.mapViewer.getMapViewerBounds().getFocus().getGame() == this.freeColClient.getGame();
    }

    private void paintMainMenuBackground(Graphics2D g2d, Dimension size) {
        // Get the background without scaling, to avoid wasting
        // memory needlessly keeping an unbounded number of rescaled
        // versions of the largest image in FreeCol, forever.
        final Image bgImage = ImageLibrary.getCanvasBackgroundImage();
        if (bgImage != null) {
            // Draw background image with scaling.
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(bgImage, 0, 0, size.width, size.height, this);
            String versionStr = "v. " + FreeCol.getVersion();
            Font oldFont = g2d.getFont();
            Color oldColor = g2d.getColor();
            Font newFont = oldFont.deriveFont(Font.BOLD);
            TextLayout layout = new TextLayout(versionStr, newFont,
                g2d.getFontRenderContext());
            Rectangle2D bounds = layout.getBounds();
            float x = size.width - (float) bounds.getWidth() - 5;
            float y = size.height - (float) bounds.getHeight();
            g2d.setColor(Color.white);
            layout.draw(g2d, x, y);
            g2d.setFont(oldFont);
            g2d.setColor(oldColor);
        } else {
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, size.width, size.height);
            logger.warning("Unable to load the canvas background");
        }
    }

    private void paintBlackBackground(Graphics2D g2d, Dimension size) {
        g2d.setColor(Color.BLACK);
        g2d.fillRect(0, 0, size.width, size.height);
    }

    private void drawRenderingTimeStrings(Graphics g, final long startTime, boolean fullMapRenderedWithoutUsingBackBuffer) {
        g.setColor(Color.white);
        final long renderTime = System.currentTimeMillis() - startTime;
        if (fullMapRenderedWithoutUsingBackBuffer) {
            lastFullMapRenderTimeInMillis = renderTime;
            fullMapRenderNumber++;
            averageFullMapRenderTimeInMillis = (averageFullMapRenderTimeInMillis * (fullMapRenderNumber - 1)
                    + renderTime) / fullMapRenderNumber;
        }

        final int art = (int) averageFullMapRenderTimeInMillis;
        g.drawString("Full map (average): " + art + "ms ==> " + (1000 / (art+1)) + "fps", 50, 50);
        g.drawString("Full map (last): " +lastFullMapRenderTimeInMillis + "ms ==> " + (1000 / (lastFullMapRenderTimeInMillis+1)) + "fps", 50, 70);
        g.drawString("Last render: " + renderTime + "ms ==> " + (1000 / (renderTime+1)) + "fps", 50, 90);
    }
}
