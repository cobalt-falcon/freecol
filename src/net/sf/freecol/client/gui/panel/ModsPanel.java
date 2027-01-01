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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.ModPreset;
import net.sf.freecol.common.model.StringTemplate;

/**
 * Choose the mods: at the top a list of ready combinations, which shows
 * "custom" for any other choice; below it, in a frame, the tick boxes on the left
 * and the preview images and a short description of the chosen mod on the right.
 * The player can save, rename and delete own combinations; the supplied ones are fixed.
 * A draft selection: only OK applies it; Cancel, Escape and closing discard it.
 */
public final class ModsPanel extends FreeColPanel {

    /** Size of the preview area. */
    private static final int PREVIEW_W = 520, PREVIEW_H = 290;
    /** The list of combinations scrolls when there are more. */
    private static final int PRESET_ROWS = 5;

    private static final class ModRows extends MigPanel implements javax.swing.Scrollable {
        ModRows() { super(new MigLayout("wrap 1, fillx, insets 4, gap 0 2", "[grow,fill]")); }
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

    /** What there is to see of one mod in the list. */
    private static final class ModRow {
        final MigPanel panel;
        final JLabel number;
        final JCheckBox check;
        final JButton up, down;

        ModRow(MigPanel panel, JLabel number, JCheckBox check, JButton up, JButton down) {
            this.panel = panel;
            this.number = number;
            this.check = check;
            this.up = up;
            this.down = down;
        }
    }

    /** All mods, in the order in which they are listed when they are off. */
    private final List<FreeColModFile> installed = new ArrayList<>();
    /** The mods that are on, in load order: a later one overrules an earlier one. */
    private final List<FreeColModFile> order = new ArrayList<>();
    private final Map<FreeColModFile, ModRow> choices = new HashMap<>();
    private final MigPanel rows = new ModRows();
    private final Map<FreeColModFile, ModTexts> texts = new HashMap<>();
    private final Map<String, ImageIcon> previewCache = new HashMap<>();
    private final Runnable applied;

    /** A preset in the list; "custom" is the entry without one. */
    private static final class PresetItem {
        final ModPreset preset;
        PresetItem(ModPreset preset) { this.preset = preset; }
        @Override public String toString() {
            return (preset == null) ? Messages.message("mods.preset.custom") : preset.getDisplayName();
        }
    }

    private final JList<PresetItem> presets = new JList<>();
    private final PresetItem custom = new PresetItem(null);
    /** The last choice of the player that is not a preset. */
    private List<String> customMods;
    /** Is the list following the tick boxes? */
    private boolean following = false;
    private final JButton saveAs = Utility.localizedButton("mods.saveAs"),
        rename = Utility.localizedButton("rename"), delete = Utility.localizedButton("mods.delete");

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
        super(client, null, new MigLayout("wrap 1, fill, insets 10", "[grow,fill]", "[][][grow,fill][]"));
        this.applied = applied;
        setEscapeAction(new javax.swing.AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { getGUI().removeComponent(ModsPanel.this); }
        });
        JLabel header = Utility.localizedHeader("mods.title", "header-plain-large");
        header.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        add(header);
        presets.setName("modPresets");
        presets.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        presets.setCellRenderer(new net.sf.freecol.client.gui.plaf.FreeColComboBoxRenderer<PresetItem>() {
            @Override protected void setLabelValues(JLabel label, PresetItem item) {
                label.setText(item == null ? null : item.toString());
            }
            @Override public java.awt.Component getListCellRendererComponent(JList<? extends PresetItem> list,
                    PresetItem item, int index, boolean selected, boolean focus) {
                JLabel label = (JLabel)super.getListCellRendererComponent(list, item, index, selected, focus);
                label.setFont(list.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN,
                    list.getFont().getSize2D() * 1.1f));
                label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 6, 0, 0, selected ? label.getForeground() : new Color(0, true)),
                    BorderFactory.createEmptyBorder(4, 10, 4, 10)));
                return label;
            }
        });

        Locale locale = net.sf.freecol.FreeCol.getLocale();
        // Where a mod stands when it is off: installation order
        for (FreeColModFile mod : FreeColModFile.getModsList()) {
            FreeColModFile canonical = FreeColModFile.getFreeColModFile(mod.getId());
            if (canonical != null && installed.stream().noneMatch(m -> m.getId().equals(canonical.getId())))
                installed.add(canonical);
        }
        for (FreeColModFile mod : client.getClientOptions().getMenuMods()) {
            FreeColModFile known = installed.stream()
                .filter(m -> m.getId().equals(mod.getId())).findFirst().orElse(null);
            if (known == null) installed.add(known = mod);
            order.add(known);
        }
        for (FreeColModFile mod : installed) {
            ModTexts modTexts = new ModTexts(mod, locale);
            texts.put(mod, modTexts);
            MigPanel row = new MigPanel(new MigLayout("insets 0 4 0 4, gap 4 0, fillx, hidemode 3",
                "[18!,right][grow,fill][]0[]"));
            row.setOpaque(false);
            JLabel number = new JLabel();
            number.setName("modOrder." + mod.getId());
            number.setFont(number.getFont().deriveFont(Font.BOLD));
            JCheckBox enabled = new JCheckBox(modTexts.name);
            enabled.setName("mod." + mod.getId());
            enabled.setOpaque(false);
            enabled.addActionListener(e -> {
                FreeColModFile off = null;
                if (enabled.isSelected()) off = switchOn(mod); else order.remove(mod);
                layoutRows();
                show(mod);
                followTicks();
                if (off != null) explainStandalone(mod, off);
            });
            JButton up = moveButton(mod, "▲", "modUp.", "mods.order.up", -1),
                down = moveButton(mod, "▼", "modDown.", "mods.order.down", 1);
            row.add(number);
            row.add(enabled, "wmin 0");
            row.add(up, "w 24!, h 22!");
            row.add(down, "w 24!, h 22!");
            MouseAdapter click = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { show(mod); }
            };
            row.addMouseListener(click);
            number.addMouseListener(click);
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            choices.put(mod, new ModRow(row, number, enabled, up, down));
        }
        layoutRows();
        presets.setVisibleRowCount(PRESET_ROWS);
        loadPresets();
        presets.addListSelectionListener(e -> {
            if (following || e.getValueIsAdjusting()) return;
            PresetItem item = presets.getSelectedValue();
            if (item == null) followTicks(); // Ctrl-click: there is always one choice
            else usePreset(item);
        });
        if (installed.isEmpty()) rows.add(new JLabel(Messages.message("mods.empty")));
        JScrollPane scroll = new JScrollPane(rows);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(300, 270));
        scroll.setMinimumSize(new Dimension(200, 120));
        JScrollPane presetScroll = new JScrollPane(presets);
        Color ink = presets.getForeground();
        Border frame = BorderFactory.createLineBorder(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), 110));
        presetScroll.setBorder(frame);
        MigPanel presetRow = new MigPanel(new MigLayout("insets 0, fill", "[grow,fill][fill]", "[grow,fill]"));
        presetRow.setOpaque(false);
        presetRow.add(presetScroll, "hmin 40px");
        MigPanel edit = new MigPanel(new MigLayout("wrap 1, insets 0, gap 0 2px", "[grow,fill]"));
        edit.setOpaque(false);
        saveAs.setName("presetSaveAs");
        saveAs.addActionListener(e -> savePreset());
        rename.setName("presetRename");
        rename.addActionListener(e -> renamePreset(presets.getSelectedValue().preset));
        delete.setName("presetDelete");
        delete.addActionListener(e -> deletePreset(presets.getSelectedValue().preset));
        for (JButton button : List.of(saveAs, rename, delete)) edit.add(button, "hmin 28px");
        presetRow.add(edit);
        add(presetRow);
        MigPanel mods = new MigPanel(new MigLayout("fill, insets 6", "[330px!][grow,fill]", "[grow,fill]"));
        mods.setOpaque(false);
        mods.setBorder(frame);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        MigPanel list = new MigPanel(new MigLayout("wrap 1, fill, insets 0", "[grow,fill]", "[grow,fill][]"));
        list.setOpaque(false);
        list.add(scroll);
        JTextArea hint = new JTextArea(Messages.message("mods.order.hint"));
        hint.setName("modOrderHint");
        hint.setEditable(false);
        hint.setFocusable(false);
        hint.setOpaque(false);
        hint.setLineWrap(true);
        hint.setWrapStyleWord(true);
        hint.setFont(new JLabel().getFont());
        hint.setBorder(BorderFactory.createEmptyBorder(4, 6, 0, 6));
        list.add(hint, "wmin 0");
        mods.add(list);
        mods.add(detailPanel());
        add(mods);
        // The list may open too low to show its choice
        presetScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                presets.ensureIndexIsVisible(presets.getSelectedIndex());
            }
        });

        MigPanel buttons = new MigPanel(new MigLayout("insets 0", "[grow][]12[]"));
        JButton cancel = Utility.localizedButton("cancel");
        cancel.addActionListener(e -> getGUI().removeComponent(this));
        buttons.add(cancel, "skip");
        buttons.add(okButton);
        add(buttons);

        show(!order.isEmpty() ? order.get(0) : installed.isEmpty() ? null : installed.get(0));
        setSize(getPreferredSize());
    }

    /**
     * Switch a mod on: it comes after the others that are on.  An
     * overhaul comes first, so that the others can build on it, and
     * takes the place of another overhaul.
     *
     * @param mod The mod just ticked.
     * @return The overhaul that lost its tick, if any.
     */
    private FreeColModFile switchOn(FreeColModFile mod) {
        if (order.contains(mod)) return null;
        if (!mod.isStandaloneOverhaul()) {
            order.add(mod);
            return null;
        }
        FreeColModFile off = order.stream()
            .filter(FreeColModFile::isStandaloneOverhaul).findFirst().orElse(null);
        order.remove(off);
        order.add(0, mod);
        return off;
    }

    private JButton moveButton(FreeColModFile mod, String text, String name, String tip, int step) {
        JButton button = new JButton(text);
        button.setName(name + mod.getId());
        button.setToolTipText(Messages.message(tip));
        button.setMargin(new java.awt.Insets(0, 0, 0, 0));
        button.addActionListener(e -> {
            int from = order.indexOf(mod), to = from + step;
            if (from < 0 || to < 0 || to >= order.size()) return;
            java.util.Collections.swap(order, from, to);
            layoutRows();
            show(mod);
            followTicks();
        });
        return button;
    }

    /** The mods that are on at the top in load order, the others below in their own order. */
    private void layoutRows() {
        rows.removeAll();
        for (int i = 0; i < order.size(); i++) {
            ModRow row = choices.get(order.get(i));
            row.number.setText(String.valueOf(i + 1));
            row.check.setSelected(true);
            row.up.setVisible(order.size() > 1);
            row.down.setVisible(order.size() > 1);
            row.up.setEnabled(i > 0);
            row.down.setEnabled(i < order.size() - 1);
            rows.add(row.panel);
        }
        boolean first = !order.isEmpty();
        for (FreeColModFile mod : installed) {
            if (order.contains(mod)) continue;
            ModRow row = choices.get(mod);
            row.number.setText("");
            row.check.setSelected(false);
            row.up.setVisible(false);
            row.down.setVisible(false);
            rows.add(row.panel, first ? "gaptop 8" : "");
            first = false;
        }
        rows.revalidate();
        rows.repaint();
    }

    /** Tell once why the tick of another overhaul disappeared. */
    private void explainStandalone(FreeColModFile on, FreeColModFile off) {
        ClientOptions options = getFreeColClient().getClientOptions();
        if (options.getBoolean(ClientOptions.STANDALONE_MODS_EXPLAINED)) return;
        options.setBoolean(ClientOptions.STANDALONE_MODS_EXPLAINED, true);
        options.save(FreeColDirectories.getClientOptionsFile(), null, true);
        getGUI().showInformationPanel(StringTemplate.template("mods.standalone.explain")
            .addName("%mod%", texts.get(on).name)
            .addName("%other%", texts.get(off).name));
    }

    /** The identifiers of the ticked mods, in load order. */
    private List<String> ticked() {
        List<String> ids = new ArrayList<>();
        for (FreeColModFile mod : order) ids.add(mod.getId());
        return ids;
    }

    /** Fill the list and show what is ticked. */
    private void loadPresets() {
        List<PresetItem> items = new ArrayList<>();
        for (ModPreset preset : ModPreset.getPresets()) items.add(new PresetItem(preset));
        items.add(custom);
        following = true;
        presets.setListData(items.toArray(new PresetItem[0]));
        following = false;
        followTicks();
    }

    /** The entry that equals the ticked mods, or "custom". */
    private PresetItem findTicked() {
        List<String> ids = ticked();
        for (int i = 0; i < presets.getModel().getSize(); i++) {
            PresetItem p = presets.getModel().getElementAt(i);
            if (p.preset != null && p.preset.matches(ids)) return p;
        }
        return custom;
    }

    /** Show the preset that equals the ticked mods, or "custom". */
    private void followTicks() {
        PresetItem item = findTicked();
        if (item == custom) customMods = ticked();
        following = true;
        presets.setSelectedValue(item, true);
        following = false;
        updateButtons();
    }

    /** Only a new combination can be saved, only an own one renamed or deleted. */
    private void updateButtons() {
        ModPreset preset = presets.getSelectedValue().preset;
        saveAs.setEnabled(findTicked() == custom);
        rename.setEnabled(preset != null && preset.isOwn());
        delete.setEnabled(preset != null && preset.isOwn());
    }

    private interface PresetChange { void run() throws java.io.IOException; }

    private void changePresets(PresetChange change) {
        try {
            change.run();
        } catch (java.io.IOException ex) {
            getGUI().showErrorPanel(StringTemplate.template("mods.presetFailed")
                .addName("%reason%", ex.getMessage() == null ? ex.toString() : ex.getMessage()));
        }
        loadPresets();
    }

    private static ModPreset ownPreset(String name) {
        return ModPreset.getOwnPresets().stream()
            .filter(p -> p.getDisplayName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    /** Is a name in the list that does not belong to the player? */
    private boolean isFixedName(String name) {
        for (int i = 0; i < presets.getModel().getSize(); i++) {
            PresetItem p = presets.getModel().getElementAt(i);
            if ((p.preset == null || !p.preset.isOwn()) && p.toString().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    /**
     * Ask for a name until it can be used.
     *
     * @param old The present name, or null for a new combination.
     * @return The name, or null if the player gives none.
     */
    private String askName(String old) {
        StringTemplate question = StringTemplate.key("mods.askName");
        String name = (old == null) ? "" : old;
        for (;;) {
            name = getGUI().getInput(null, question, name, "ok", "cancel");
            if (name == null || name.isBlank()) return null;
            name = name.strip();
            boolean taken = isFixedName(name)
                || (old != null && !name.equalsIgnoreCase(old) && ownPreset(name) != null);
            if (!taken) return name;
            question = StringTemplate.template("mods.nameTaken").addName("%name%", name);
        }
    }

    private void savePreset() {
        String name = askName(null);
        if (name == null) return;
        if (ownPreset(name) != null && !getGUI().confirm(StringTemplate.template("mods.overwrite")
                .addName("%name%", name), "mods.overwrite.yes", "cancel")) return;
        changePresets(() -> ModPreset.saveOwn(name, ticked()));
    }

    private void renamePreset(ModPreset preset) {
        String name = askName(preset.getDisplayName());
        if (name == null || name.equals(preset.getDisplayName())) return;
        changePresets(() -> ModPreset.renameOwn(preset.getDisplayName(), name));
    }

    /** The ticks stay, as "custom". */
    private void deletePreset(ModPreset preset) {
        if (getGUI().confirm(StringTemplate.template("mods.confirmDelete")
                .addName("%name%", preset.getDisplayName()), "mods.delete", "cancel"))
            changePresets(() -> ModPreset.deleteOwn(preset.getDisplayName()));
    }

    /** Tick exactly the mods of a preset; "custom" returns to the player's own choice. */
    private void usePreset(PresetItem item) {
        List<String> ids = (item.preset != null) ? item.preset.getMods() : customMods;
        if (ids != null) { // Else no own choice yet: go on from these ticks
            order.clear();
            for (String id : ids) {
                installed.stream().filter(m -> m.getId().equals(id)).findFirst().ifPresent(order::add);
            }
            layoutRows();
        }
        updateButtons();
        if (ids != null && !order.isEmpty()) show(order.get(0));
    }

    private MigPanel detailPanel() {
        MigPanel detail = new MigPanel(new MigLayout("wrap 1, fill, insets 0 6 0 0", "[grow,fill]", "[][][][grow]"));
        detail.setOpaque(false);
        preview.setName("modPreview");
        preview.setPreferredSize(new Dimension(PREVIEW_W, PREVIEW_H));
        preview.setMinimumSize(new Dimension(PREVIEW_W, PREVIEW_H));
        // The arrows keep their place when hidden, so nothing moves between mods
        MigPanel browse = new MigPanel(new MigLayout("insets 0, fillx", "[]4[grow,center]4[]"));
        browse.setOpaque(false);
        previous.addActionListener(e -> showPreview(previewIndex - 1));
        next.addActionListener(e -> showPreview(previewIndex + 1));
        browse.add(previous);
        browse.add(preview);
        browse.add(next);
        detail.add(browse, "growx");
        title.setName("modTitle");
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.4f));
        detail.add(title, "split 2, growx, pushx");
        detail.add(previewCount, "growx 0");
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
        text.setPreferredSize(new Dimension(PREVIEW_W, 50));
        detail.add(text, "grow, wmin 0");
        return detail;
    }

    /** Show the details of a mod on the right and mark its row. */
    private void show(FreeColModFile mod) {
        shown = mod;
        choices.forEach((m, row) -> row.panel.setBorder(rowBorder(m, m == mod)));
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
        if (mod.isStandaloneOverhaul()) lines.add(Messages.message("mods.info.standalone"));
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
        try {
            getFreeColClient().applyMenuMods(new ArrayList<>(order));
            getGUI().removeComponent(this);
            applied.run();
        } catch (Exception ex) {
            getGUI().showErrorPanel(StringTemplate.template("mods.applyFailed")
                .addName("%reason%", ex.getMessage() == null ? ex.toString() : ex.getMessage()));
        }
    }
}
