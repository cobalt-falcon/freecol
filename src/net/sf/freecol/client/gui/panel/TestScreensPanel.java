/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicPanelUI;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.images.FlagImageCreator;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.client.gui.images.WaxSealImageCreator;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;

/** Read-only visual inspection of the real UI artwork and its assembled painters. */
public final class TestScreensPanel extends FreeColPanel {
    private static final Logger logger = Logger.getLogger(TestScreensPanel.class.getName());

    // Add a category here and its assembled preview in showExamples().
    private enum Category {
        BORDERS("borders", "image.border.", "graphics/skin/border"),
        SCROLLS("scrolls", "image.scroll.", "graphics/skin/scrolls",
                "graphics/skin/border/scrolls_regular", "graphics/skin/border/scrolls_title"),
        FLAGS("flags", "image.country.flag.", "graphics/heraldry/flags"),
        COAT_OF_ARMS("coatOfArms", "image.country.coa.", "graphics/heraldry/coat-of-arms"),
        SEALS("seals", "image.country.seal.", "graphics/heraldry/seals", "graphics/skin/wax_seals");

        final String key, prefix;
        final List<String> folders;

        Category(String key, String prefix, String... folders) {
            this.key = key;
            this.prefix = prefix;
            this.folders = Arrays.asList(folders);
        }

        @Override
        public String toString() { return Messages.message("testScreens." + key); }
    }

    private final Properties definitions = new Properties();
    private final Path base = FreeColDirectories.getBaseDirectory().toPath();
    private final JLabel title = Utility.localizedHeader("testScreens.title", Utility.FONTSPEC_TITLE);
    private final Font titleFont = title.getFont();
    private final JButton back = Utility.localizedButton("testScreens.back");
    private final JComboBox<String> mode = new JComboBox<>(new String[] {
        Messages.message("testScreens.examples"), Messages.message("testScreens.files")
    });
    private final JScrollPane scroll = new JScrollPane();
    private Category category;
    private boolean changingMode;

    public TestScreensPanel(FreeColClient client) {
        super(client, null, new BorderLayout(12, 12));
        Dimension available = getGUI().getMapViewDimension();
        setPreferredSize(new Dimension(Math.max(320, Math.min(1100, available.width - 80)),
                Math.max(260, Math.min(780, available.height - 100))));
        try {
            definitions.putAll(new net.sf.freecol.common.io.FreeColDataFile(base.toFile()).getResourceProperties());
        } catch (IOException e) {
            logger.log(Level.WARNING, "Could not read debug resource definitions", e);
        }

        JPanel header = new MigPanel(new BorderLayout(8, 8));
        header.setOpaque(false);
        header.add(title, BorderLayout.CENTER);
        header.add(mode, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(32);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new MigPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        footer.setOpaque(false);
        back.addActionListener(e -> showCategories());
        footer.add(back);
        footer.add(okButton);
        add(footer, BorderLayout.SOUTH);
        mode.addActionListener(e -> { if (category != null && !changingMode) showGallery(); });
        showCategories();
        setSize(getPreferredSize());
    }

    @Override
    public void doLayout() {
        int width = Math.max(1, getWidth() - getInsets().left - getInsets().right - 16);
        int textWidth = title.getFontMetrics(titleFont).stringWidth(title.getText());
        float size = Math.max(18, titleFont.getSize2D() * Math.min(1f, width / (float) Math.max(1, textWidth)));
        title.setFont(titleFont.deriveFont(size));
        super.doLayout();
    }

    private void showCategories() {
        category = null;
        title.setText(Messages.message("testScreens.title"));
        mode.setVisible(false);
        back.setVisible(false);
        JPanel choices = new TileGrid();
        for (Category item : Category.values()) {
            JButton button = new FreeColButton(item.toString());
            button.setActionCommand("testScreens." + item.key);
            button.setIcon(new ImageIcon(getImageLibrary().getScaledImage("image.ui.debug." + item.key)));
            button.setHorizontalTextPosition(SwingConstants.RIGHT);
            button.setVerticalTextPosition(SwingConstants.CENTER);
            button.setIconTextGap(14);
            button.setPreferredSize(new Dimension(250, 96));
            button.addActionListener(e -> {
                category = item;
                changingMode = true;
                mode.removeAllItems();
                mode.addItem(Messages.message("testScreens.examples"));
                if (item != Category.FLAGS && item != Category.COAT_OF_ARMS)
                    mode.addItem(Messages.message("testScreens.files"));
                if (item == Category.FLAGS) mode.addItem(Messages.message("testScreens.miniFlags"));
                mode.setSelectedIndex(0);
                changingMode = false;
                showGallery();
            });
            choices.add(button);
        }
        JPanel home = new MigPanel(new BorderLayout(12, 12));
        home.setOpaque(false);
        home.add(Utility.localizedLabel("testScreens.choose"), BorderLayout.NORTH);
        home.add(choices, BorderLayout.CENTER);
        scroll.setViewportView(home);
        revalidate();
        repaint();
    }

    private void showGallery() {
        title.setText(Messages.message("testScreens.title") + " — " + category);
        mode.setVisible(mode.getItemCount() > 1);
        back.setVisible(true);
        TileGrid grid = new TileGrid();
        if (mode.getSelectedIndex() == 0) showExamples(grid);
        else if (Messages.message("testScreens.miniFlags").equals(mode.getSelectedItem()) && category == Category.FLAGS) {
            for (String key : keys(category.prefix)) addCard(grid, key, miniaturePreview(key));
            addCard(grid, MiniFlagImages.RELIEF, image(MiniFlagImages.RELIEF));
        } else showFiles(grid);
        scroll.setViewportView(grid);
        revalidate();
        repaint();
    }

    @Override public void nationalIdentityChanged() {
        if (category == Category.FLAGS || category == Category.COAT_OF_ARMS) showGallery();
        super.nationalIdentityChanged();
    }

    private TreeSet<String> keys(String prefix) {
        TreeSet<String> keys = new TreeSet<>(ResourceManager.getImageKeys(prefix));
        if (prefix.equals(Category.FLAGS.prefix) || prefix.equals(Category.COAT_OF_ARMS.prefix)) {
            boolean shield = prefix.equals(Category.COAT_OF_ARMS.prefix);
            var catalog = net.sf.freecol.client.gui.images.HeraldryImages.library();
            keys.clear();
            for (String id : catalog.attributions(shield).keySet()) keys.add(prefix + id);
            return keys;
        }
        // Include declared resources even if their files have not been supplied yet.
        for (String key : definitions.stringPropertyNames()) {
            if (key.startsWith(prefix)) keys.add(key);
        }
        return keys;
    }

    /** Preview the parchment border, which is not a registered image border. */
    private void addParchmentBorder(TileGrid grid, String style) {
        FreeColParchmentPanel paper = new FreeColParchmentPanel(getImageLibrary(), style,
                new BorderLayout(), .25f);
        JLabel text = Utility.localizedLabel("testScreens.sample");
        text.setHorizontalAlignment(SwingConstants.CENTER);
        text.setForeground(ResourceManager.getColor("color.palette.BrownDarkest", null));
        paper.add(text);
        Insets in = paper.getInsets();
        addCard(grid, "image.border.scrolls_" + style,
                snapshot(paper, Math.max(260, in.left + in.right + 100),
                        Math.max(190, in.top + in.bottom + 50)));
    }

    private void showExamples(TileGrid grid) {
        if (category == Category.BORDERS) {
            FreeColImageBorder.getRegisteredBorders().forEach((key, border) -> {
                JLabel sample = Utility.localizedLabel("testScreens.sample");
                sample.setHorizontalAlignment(SwingConstants.CENTER);
                JPanel panel = new MigPanel(new BorderLayout());
                darkPreview(panel);
                sample.setForeground(new Color(210, 199, 177));
                panel.setBorder(border);
                panel.add(sample);
                Insets in = panel.getInsets();
                addCard(grid, key, snapshot(panel, Math.max(260, in.left + in.right + 140),
                        Math.max(140, in.top + in.bottom + 55)));
            });
            addParchmentBorder(grid, "regular");
        } else if (category == Category.SCROLLS) {
            for (String key : keys(category.prefix)) {
                if (!key.endsWith(".middle")) continue;
                String style = key.substring(category.prefix.length(), key.length() - ".middle".length());
                JLabel text = Utility.localizedLabel("testScreens.sample");
                text.setFont(FontLibrary.getMainFont().deriveFont(18f));
                FreeColScrollLabel label = new FreeColScrollLabel(text, style, 42, 140);
                Dimension size = label.getPreferredSize();
                addCard(grid, key.substring(0, key.lastIndexOf('.')), snapshot(label, size.width, size.height));
            }
            for (String style : new String[] { "regular", "title" }) addParchmentBorder(grid, style);
        } else {

            for (String key : keys(category.prefix)) {
                BufferedImage source = category == Category.FLAGS ? getImageLibrary().getFlatFlagImage(key, 180, 120)
                    : category == Category.COAT_OF_ARMS ? getImageLibrary().getHeraldryRenderer().withBackground(net.sf.freecol.client.gui.images.HeraldryImages.library().nationColor(key.substring(category.prefix.length()))).renderDisplay(
                        net.sf.freecol.client.gui.images.HeraldryImages.library(),
                        net.sf.freecol.client.gui.images.HeraldryImages.library().attribution(key.substring(category.prefix.length()), true),
                        net.sf.freecol.client.gui.images.HeraldryRenderer.Form.SHIELD, 120, 150) : image(key);
                BufferedImage preview = source;
                if (source != null && category == Category.FLAGS) {
                    preview = flagPreview(source, getImageLibrary().getDecorativeFlagImage(key, 142, 150), key);
                } else if (source != null && category == Category.SEALS) {
                    preview = pair(source, WaxSealImageCreator.getImage(getImageLibrary(), key));
                }
                addCard(grid, key, preview);
            }
            if (getGame() != null && (category == Category.FLAGS || category == Category.COAT_OF_ARMS)) {
                boolean shield = category == Category.COAT_OF_ARMS;
                var catalog = net.sf.freecol.client.gui.images.HeraldryImages.library();
                for (var player : getGame().getLivePlayerList()) {
                    if (player.getHeraldryAttribution(shield).equals(catalog.attribution(player.getHeraldryDefaultId(),shield))) continue;
                    String label = Messages.message(player.getCountryLabel());
                    if (shield) addCard(grid,label,getImageLibrary().getNationImage(player,new Dimension(120,150)));
                    else {
                        String key = MiniFlagImages.flagKey(player);
                        addCard(grid,label,flagPreview(getImageLibrary().getFlatFlagImage(key,180,120),
                            getImageLibrary().getDecorativeFlagImage(key,142,150),key));
                    }
                }
            }
            if (category == Category.SEALS) {
                ImageResource wax = ResourceManager.getImageResource("image.ui.wax_seal", false);
                if (wax != null) for (int i = 0; i < wax.getNumberOfVariations(); i++) {
                    addCard(grid, "image.ui.wax_seal [" + i + "]", wax.getVariation(i).getImage());
                }
            }
        }
    }

    private void showFiles(TileGrid grid) {
        List<Path> paths = new ArrayList<>();
        for (String folder : category.folders) {
            Path directory = base.resolve(folder);
            if (!Files.isDirectory(directory)) continue;
            try (Stream<Path> files = Files.walk(directory)) {
                files.filter(Files::isRegularFile).filter(TestScreensPanel::isRaster).forEach(paths::add);
            } catch (IOException e) {
                logger.log(Level.WARNING, "Could not inspect " + directory, e);
            }
        }
        paths.sort(Path::compareTo);
        for (Path path : paths) {
            BufferedImage image = null;
            try { image = ImageIO.read(path.toFile()); }
            catch (IOException e) { logger.log(Level.WARNING, "Could not preview " + path, e); }
            addCard(grid, base.relativize(path).toString().replace('\\', '/'), image);
        }
    }

    private static boolean isRaster(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|gif|bmp)");
    }

    private static BufferedImage image(String key) {
        ImageResource resource = ResourceManager.getImageResource(key, false);
        return resource == null ? null : resource.getImage();
    }

    private void addCard(TileGrid grid, String key, BufferedImage image) {
        JPanel card = new MigPanel(new BorderLayout(6, 8));
        card.setOpaque(false);
        if (category == Category.BORDERS) darkPreview(card);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ResourceManager.getColor("color.palette.BrownLighter", null)),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        JLabel preview = image == null ? Utility.localizedLabel("testScreens.missing")
                : new JLabel(new ImageIcon(fit(image, 230, category == Category.FLAGS ? 290 : 180)));
        preview.setHorizontalAlignment(SwingConstants.CENTER);
        preview.setToolTipText(key);
        card.add(preview, BorderLayout.CENTER);
        JTextArea caption = new JTextArea(key);
        caption.setFont(FontLibrary.getMainFont().deriveFont(12f));
        caption.setOpaque(false);
        if (category == Category.BORDERS) caption.setForeground(new Color(210, 199, 177));
        caption.setEditable(false);
        caption.setLineWrap(true);
        caption.setWrapStyleWord(false);
        caption.setRows(3);
        card.add(caption, BorderLayout.SOUTH);
        card.setPreferredSize(new Dimension(260, category == Category.FLAGS ? 370 : 260));
        card.putClientProperty("testScreens.resource", key);
        card.putClientProperty("testScreens.missing", image == null);
        grid.add(card);
    }

    private static BufferedImage snapshot(JComponent component, int width, int height) {
        component.setSize(width, height);
        component.doLayout();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        component.paint(g);
        g.dispose();
        return image;
    }

    private static BufferedImage pair(BufferedImage source, BufferedImage assembled) {
        BufferedImage image = new BufferedImage(230, 180, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        BufferedImage left = fit(source, 84, 150);
        g.drawImage(left, (84 - left.getWidth()) / 2, (180 - left.getHeight()) / 2, null);
        if (assembled != null) {
            BufferedImage right = fit(assembled, 142, 176);
            g.drawImage(right, 88 + (142 - right.getWidth()) / 2, (180 - right.getHeight()) / 2, null);
        }
        g.dispose();
        return image;
    }

    private static void darkPreview(JPanel panel) {
        // The game look-and-feel normally paints wood regardless of background color.
        panel.setUI(new BasicPanelUI());
        panel.setOpaque(true);
        panel.setBackground(new Color(18, 12, 8));
    }

    /** Put real map miniatures in the default view, rather than hiding them in a mode. */
    private BufferedImage flagPreview(BufferedImage source, BufferedImage decorative, String key) {
        BufferedImage result = new BufferedImage(230, 290, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        // Draw each sample at its own aspect ratio, never squash an assembled pair.
        BufferedImage flat = fit(source, 210, 140);
        g.drawImage(flat, (230 - flat.getWidth()) / 2, 0, null);
        if (decorative != null) {
            BufferedImage cloth = fit(decorative, 88, 94);
            g.drawImage(cloth, (230 - cloth.getWidth()) / 2, 126, null);
        }
        g.setFont(FontLibrary.getMainFont().deriveFont(11f));
        g.setColor(new Color(218, 206, 177));
        g.drawString(Messages.message("testScreens.miniFlags"), 4, 242);
        drawMiniatures(g, key, 286);
        g.dispose();
        return result;
    }

    private void drawMiniatures(Graphics2D g, String key, int baseline) {
        int x = 4;
        for (int width : new int[]{12, 16, 24, 32, 48, 64}) {
            int height = Math.round(width * 2f / 3);
            g.drawImage(getImageLibrary().getMiniFlagImage(key, width, height), x, baseline - height, null);
            x += width + 4;
        }
    }

    /** Real cached miniature pixels at their actual sizes, plus a larger same-design sample. */
    private BufferedImage miniaturePreview(String key) {
        BufferedImage large = getImageLibrary().getMiniFlagImage(key, 128, 85);
        if (large == null) return null;
        BufferedImage image = new BufferedImage(230, 180, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.drawImage(large, 51, 12, null);
        drawMiniatures(g, key, 155);
        g.dispose();
        return image;
    }

    private static BufferedImage fit(BufferedImage source, int width, int height) {
        double scale = Math.min(1, Math.min((double) width / source.getWidth(), (double) height / source.getHeight()));
        BufferedImage result = new BufferedImage(Math.max(1, (int) Math.round(source.getWidth() * scale)),
                Math.max(1, (int) Math.round(source.getHeight() * scale)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, result.getWidth(), result.getHeight(), null);
        g.dispose();
        return result;
    }

    /** Reflow cards to the viewport width; only the vertical direction scrolls. */
    private static final class TileGrid extends JPanel implements Scrollable {
        private final GridLayout grid = new GridLayout(0, 1, 12, 12);

        TileGrid() { setLayout(grid); setOpaque(false); }
        private int columns() {
            int width = getParent() == null ? getWidth() : getParent().getWidth();
            return Math.max(1, (width + 12) / 272);
        }
        @Override public void doLayout() { grid.setColumns(columns()); super.doLayout(); }
        @Override public Dimension getPreferredSize() {
            int columns = columns(), height = 0;
            for (java.awt.Component child : getComponents()) height = Math.max(height, child.getPreferredSize().height);
            int rows = (getComponentCount() + columns - 1) / columns;
            return new Dimension(columns * 272 - 12, Math.max(0, rows * (height + 12) - 12));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 32; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(32, r.height - 32); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
