package net.sf.freecol.client.gui.panel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.model.StringTemplate;

/**
 * Choose the mods: tick boxes on the left, the preview images and a
 * short description of the chosen mod on the right.
 * A draft selection: only OK applies it; Cancel, Escape and closing discard it.
 */
public final class ModsPanel extends FreeColPanel {

    /** Size of the preview area. */
    private static final int PREVIEW_W = 520, PREVIEW_H = 290;

    private static final class ModRows extends MigPanel implements javax.swing.Scrollable {
        ModRows() { super(new MigLayout("wrap 1, fillx, insets 4, gap 0 4", "[grow,fill]")); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientation, int direction) { return Math.max(24, r.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** The texts of one mod, in the player's language when the mod has them. */
    private static final class ModTexts {
        final String name, description;
        ModTexts(FreeColModFile mod, Locale locale) {
            Map<String, String> own = mod.readOwnMessages(locale);
            String prefix = "mod." + mod.getId() + ".";
            name = first(own.get(prefix + "name"), mod.getDisplayName());
            description = first(own.get(prefix + "description"),
                first(own.get(prefix + "shortDescription"), mod.getDescription()));
        }
        private static String first(String a, String b) {
            return (a == null || a.isBlank()) ? b : a;
        }
    }

    private final Map<FreeColModFile, JCheckBox> choices = new LinkedHashMap<>();
    private final Map<FreeColModFile, MigPanel> rowOf = new HashMap<>();
    private final Map<FreeColModFile, ModTexts> texts = new HashMap<>();
    private final Map<String, ImageIcon> previewCache = new HashMap<>();
    private final Runnable applied;

    private final JLabel preview = new JLabel("", SwingConstants.CENTER);
    private final JButton previous = new JButton("◀"), next = new JButton("▶");
    private final JLabel previewCount = new JLabel("", SwingConstants.CENTER);
    private final JLabel title = new JLabel();
    private final JLabel facts = new JLabel();
    private final JTextArea description = new JTextArea();

    private FreeColModFile shown;
    private List<String> shownPreviews = List.of();
    private int previewIndex;

    public ModsPanel(FreeColClient client, Runnable applied) {
        super(client, null, new MigLayout("wrap 2, fill, insets 18", "[260!][grow,fill]", "[][][grow][]"));
        this.applied = applied;
        setEscapeAction(new javax.swing.AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { getGUI().removeComponent(ModsPanel.this); }
        });
        add(Utility.localizedHeader("mods.title", "header-plain-large"), "span 2");
        JLabel hint = new JLabel(Messages.message("mods.hint"));
        add(hint, "span 2, gapbottom 6");

        Locale locale = net.sf.freecol.FreeCol.getLocale();
        MigPanel rows = new ModRows();
        List<FreeColModFile> selected = client.getClientOptions().getMenuMods();
        // Existing load order first, then inactive mods in installation order.
        List<FreeColModFile> installed = new ArrayList<>(selected);
        for (FreeColModFile mod : FreeColModFile.getModsList()) {
            FreeColModFile canonical = FreeColModFile.getFreeColModFile(mod.getId());
            if (canonical != null && installed.stream().noneMatch(m -> m.getId().equals(canonical.getId())))
                installed.add(canonical);
        }
        for (FreeColModFile mod : installed) {
            ModTexts modTexts = new ModTexts(mod, locale);
            texts.put(mod, modTexts);
            MigPanel row = new MigPanel(new MigLayout("insets 4 6 4 6, fillx", "[grow,fill][]"));
            row.setOpaque(false);
            JCheckBox enabled = new JCheckBox(modTexts.name);
            enabled.setName("mod." + mod.getId());
            enabled.setOpaque(false);
            enabled.setSelected(selected.stream().anyMatch(m -> m.getId().equals(mod.getId())));
            enabled.addActionListener(e -> show(mod));
            JLabel version = new JLabel(mod.getVersion());
            version.setForeground(Color.GRAY);
            row.add(enabled, "wmin 0");
            row.add(version);
            MouseAdapter click = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { show(mod); }
            };
            row.addMouseListener(click);
            version.addMouseListener(click);
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            choices.put(mod, enabled);
            rowOf.put(mod, row);
            rows.add(row);
        }
        if (installed.isEmpty()) rows.add(new JLabel(Messages.message("mods.empty")));
        JScrollPane scroll = new JScrollPane(rows);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(260, PREVIEW_H + 160));
        scroll.setMinimumSize(new Dimension(200, 120));
        add(scroll, "grow, spany 2");
        add(detailPanel(), "grow, spany 2, wmin " + (PREVIEW_W + 20));

        MigPanel buttons = new MigPanel(new MigLayout("insets 0", "[grow][]12[]"));
        JButton cancel = Utility.localizedButton("cancel");
        cancel.addActionListener(e -> getGUI().removeComponent(this));
        buttons.add(cancel, "skip");
        buttons.add(okButton);
        add(buttons, "span 2, growx");

        show(installed.stream().filter(m -> choices.get(m).isSelected()).findFirst()
            .orElse(installed.isEmpty() ? null : installed.get(0)));
        setSize(getPreferredSize());
    }

    private MigPanel detailPanel() {
        MigPanel detail = new MigPanel(new MigLayout("wrap 1, fill, insets 0 8 0 0", "[grow,fill]", "[][][][][grow]"));
        detail.setOpaque(false);
        preview.setName("modPreview");
        preview.setPreferredSize(new Dimension(PREVIEW_W, PREVIEW_H));
        preview.setMinimumSize(new Dimension(PREVIEW_W, PREVIEW_H));
        detail.add(preview, "align center");
        MigPanel browse = new MigPanel(new MigLayout("insets 0", "[grow][]8[60!]8[][grow]"));
        browse.setOpaque(false);
        previous.addActionListener(e -> showPreview(previewIndex - 1));
        next.addActionListener(e -> showPreview(previewIndex + 1));
        browse.add(previous, "skip");
        browse.add(previewCount);
        browse.add(next);
        detail.add(browse, "growx, hidemode 3");
        title.setName("modTitle");
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.4f));
        detail.add(title, "gaptop 6");
        facts.setName("modFacts");
        detail.add(facts);
        description.setName("modDescription");
        description.setEditable(false);
        description.setOpaque(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setFont(facts.getFont());
        description.setBorder(BorderFactory.createEmptyBorder());
        JScrollPane text = new JScrollPane(description);
        text.setOpaque(false);
        text.getViewport().setOpaque(false);
        text.setBorder(BorderFactory.createEmptyBorder());
        text.setPreferredSize(new Dimension(PREVIEW_W, 90));
        detail.add(text, "grow, wmin 0");
        return detail;
    }

    /** Show the details of a mod on the right and mark its row. */
    private void show(FreeColModFile mod) {
        shown = mod;
        rowOf.forEach((m, row) -> row.setBorder(rowBorder(m, m == mod)));
        repaint();
        if (mod == null) {
            title.setText("");
            facts.setText("");
            description.setText("");
            shownPreviews = List.of();
            showPreview(0);
            return;
        }
        ModTexts modTexts = texts.get(mod);
        title.setText(modTexts.name);
        title.setForeground(Utility.getModColor(mod.getId()));
        List<String> lines = new ArrayList<>();
        lines.add(Messages.message(StringTemplate.template("mods.info.version")
            .addName("%version%", mod.getVersion())));
        lines.add(Messages.message(mod.changesGame() ? "mods.info.rules" : "mods.info.looks"));
        long maps = mod.listFiles("maps").stream()
            .filter(f -> f.toLowerCase(Locale.ROOT).endsWith(".fsm")).count();
        if (maps > 0) lines.add(Messages.message(StringTemplate.template("mods.info.maps")
            .addAmount("%amount%", maps)));
        if (mod.getParent() != null) lines.add(Messages.message(StringTemplate.template("mods.info.parent")
            .addName("%parent%", mod.getParent())));
        facts.setText(String.join("  ·  ", lines));
        description.setText(modTexts.description);
        description.setCaretPosition(0);
        shownPreviews = mod.getPreviewNames();
        showPreview(0);
    }

    private Border rowBorder(FreeColModFile mod, boolean current) {
        Color color = Utility.getModColor(mod.getId());
        Border marker = BorderFactory.createMatteBorder(0, 6, 0, 0, color);
        Border frame = current ? BorderFactory.createLineBorder(color.darker(), 2)
            : BorderFactory.createEmptyBorder(2, 2, 2, 2);
        return BorderFactory.createCompoundBorder(frame, marker);
    }

    /** Show one of the preview images of the mod shown, wrapping around. */
    private void showPreview(int index) {
        int count = shownPreviews.size();
        previewIndex = (count == 0) ? 0 : Math.floorMod(index, count);
        boolean browse = count > 1;
        previous.setVisible(browse);
        next.setVisible(browse);
        previewCount.setVisible(browse);
        previewCount.setText((previewIndex + 1) + " / " + count);
        ImageIcon icon = (shown == null) ? null
            : (count == 0) ? placeholder(shown) : previewIcon(shown, shownPreviews.get(previewIndex));
        preview.setIcon(icon);
        preview.setToolTipText(count == 0 ? null : shownPreviews.get(previewIndex));
    }

    private ImageIcon previewIcon(FreeColModFile mod, String name) {
        return previewCache.computeIfAbsent(mod.getId() + "/" + name, key -> {
            try (InputStream in = mod.getInputStream(name)) {
                BufferedImage image = ImageIO.read(in);
                return (image == null) ? placeholder(mod) : new ImageIcon(fit(image));
            } catch (Exception ex) {
                return placeholder(mod);
            }
        });
    }

    /** Scale an image to fit the preview area, keeping its proportions. */
    private static BufferedImage fit(BufferedImage image) {
        double scale = Math.min((double)PREVIEW_W / image.getWidth(), (double)PREVIEW_H / image.getHeight());
        int w = Math.max(1, (int)Math.round(image.getWidth() * scale));
        int h = Math.max(1, (int)Math.round(image.getHeight() * scale));
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, scale < 1
            ? RenderingHints.VALUE_INTERPOLATION_BICUBIC : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, w, h, null);
        g.dispose();
        return result;
    }

    /** A mod without previews: its initial on its own colour. */
    private ImageIcon placeholder(FreeColModFile mod) {
        return previewCache.computeIfAbsent(mod.getId() + "/", key -> {
            Color color = Utility.getModColor(mod.getId());
            BufferedImage image = new BufferedImage(PREVIEW_W, PREVIEW_H, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 70));
            g.fillRoundRect(0, 0, PREVIEW_W - 1, PREVIEW_H - 1, 18, 18);
            g.setColor(color);
            g.setStroke(new BasicStroke(3));
            g.drawRoundRect(1, 1, PREVIEW_W - 3, PREVIEW_H - 3, 18, 18);
            String name = texts.get(mod).name;
            String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(net.sf.freecol.FreeCol.getLocale());
            g.setFont(preview.getFont().deriveFont(Font.BOLD, 110f));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(initial, (PREVIEW_W - fm.stringWidth(initial)) / 2, PREVIEW_H / 2 + fm.getAscent() / 3);
            String none = Messages.message("mods.preview.none");
            g.setFont(preview.getFont().deriveFont(Font.ITALIC, 14f));
            fm = g.getFontMetrics();
            g.setColor(color.darker());
            g.drawString(none, (PREVIEW_W - fm.stringWidth(none)) / 2, PREVIEW_H - 18);
            g.dispose();
            return new ImageIcon(image);
        });
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        if (!OK.equals(event.getActionCommand())) { super.actionPerformed(event); return; }
        List<FreeColModFile> selected = new ArrayList<>();
        choices.forEach((mod, check) -> { if (check.isSelected()) selected.add(mod); });
        try {
            getFreeColClient().applyMenuMods(selected);
            getGUI().removeComponent(this);
            applied.run();
        } catch (Exception ex) {
            getGUI().showErrorPanel(StringTemplate.template("mods.applyFailed")
                .addName("%reason%", ex.getMessage() == null ? ex.toString() : ex.getMessage()));
        }
    }
}
