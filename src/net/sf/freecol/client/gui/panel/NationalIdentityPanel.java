/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.dialog.NewLandDialog;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.ImageCache;

/**
 * A draft only: Confirm submits one atomic request; Cancel never touches Player.
 * Flag and arms are edited side by side; one shared visual gallery fills the
 * selected field, and the context row shows the draft as the game will.
 */
public final class NationalIdentityPanel extends FreeColPanel {
    private static final Color ACTIVE = new Color(0xec, 0xc8, 0x6f);
    private static final Color CREAM = new Color(0xf1, 0xe2, 0xbd);
    private static final Color CREAM_SOFT = new Color(0xc9, 0xb6, 0x8f);
    private static final Color FRAME = new Color(0x36, 0x23, 0x18);
    private static final Border ACTIVE_BORDER = BorderFactory.createLineBorder(ACTIVE, 2);
    private static final Border INACTIVE_BORDER = BorderFactory.createEmptyBorder(2, 2, 2, 2);
    /** An emblem box: a dark wooden frame, golden when it receives the gallery's choice. */
    private static final Border BOX_ACTIVE = BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(ACTIVE, 2), BorderFactory.createEmptyBorder(2, 2, 2, 2));
    private static final Border BOX_INACTIVE = BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(FRAME, 2), BorderFactory.createLineBorder(new Color(0xec, 0xc8, 0x6f, 70), 1));
    private static final String SHIP = "image.unit.model.unit.merchantman";

    private final Player player;
    private final JTextField country, nationality;
    private final JButton color = new JButton();
    private final JLabel problem = new JLabel(" ");
    private final HeraldryLibrary catalog;
    private final HeraldryRenderer renderer;
    private final Emblem flag, arms;
    private final DefaultListModel<String> galleryModel = new DefaultListModel<>();
    private final JList<String> gallery = new JList<>(galleryModel);
    private final JTextField filter = new JTextField();
    private final JLabel galleryTitle = new JLabel(" ");
    private final JPanel context = new JPanel(new MigLayout("ins 0, gap 22px 0", "", "[bottom]"));
    private final List<String> plainIds = new ArrayList<>();
    private final PropertyChangeListener identityChanged = event -> SwingUtilities.invokeLater(this::validateDraft);
    private Emblem target;
    private boolean listening, adjusting;

    public NationalIdentityPanel(FreeColClient client, NationalIdentity initial, java.util.function.Predicate<NationalIdentity> confirmed) {
        // In the main-menu style; all sizes in pixels so that the panel fits
        // an 800 pixel high window at any screen scale.
        super(client, null, new MigLayout("wrap 1, ins 16px 24px 14px 24px, gap 0 6px",
            "[center, 880px!]", ""));
        setBorder(FreeColImageBorder.mainMenuBorder);
        player = client.getMyPlayer(); this.confirmed = confirmed;
        catalog = player.getSpecification().getHeraldryLibrary();
        renderer = client.getGUI().getFixedImageLibrary().getHeraldryRenderer();
        for (String id : catalog.definitionIds()) {
            HeraldryDefinition definition = catalog.definition(id);
            if (definition.charges.isEmpty() && definition.division.equals("plain")) plainIds.add(id);
        }
        if (plainIds.isEmpty()) plainIds.addAll(catalog.definitionIds());

        JLabel title = Utility.localizedLabel("nationalIdentity.title");
        title.setFont(net.sf.freecol.client.gui.FontLibrary.getScaledFont(Utility.FONTSPEC_TITLE));
        title.setForeground(ACTIVE);
        add(title);
        country = new JTextField(initial.countryName, 18); nationality = new JTextField(initial.nationName, 18);
        country.setName("nationalIdentity.countryName"); nationality.setName("nationalIdentity.nationName");
        NewLandDialog.followName(player.getNationId(), country, nationality);
        for (JTextField field : new JTextField[] { country, nationality }) {
            field.setForeground(CREAM); field.setCaretColor(CREAM);
        }
        color.setBackground(initial.color); color.setOpaque(true);
        // A colour swatch; what it does is in its tooltip.
        color.setToolTipText(Messages.message("nationalIdentity.chooseColor"));
        color.setName("nationalIdentity.color");
        color.setIcon(new Icon() {
            public int getIconWidth() { return 56; }
            public int getIconHeight() { return 20; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(color.getBackground()); g.fillRect(x, y, 55, 19);
                g.setColor(CREAM); g.drawRect(x, y, 55, 19);
            }
        });
        color.addActionListener(event -> ColorChooserPanel.createPlayerColorMenu(player, color.getBackground(), chosen -> {
            color.setBackground(chosen); refreshColour();
        }).show(color, 0, color.getHeight()));
        JPanel names = new JPanel(new MigLayout("ins 0, gap 8px 0",
            "[][grow,fill]18px[][grow,fill]18px[][]", ""));
        names.setOpaque(false);
        names.add(padded("nationalIdentity.countryName")); names.add(country, "wmin 120px");
        names.add(padded("nationalIdentity.nationName")); names.add(nationality, "wmin 120px");
        names.add(padded("nationalIdentity.color")); names.add(color, "height 30px!");
        add(names, "growx, gaptop 2px");

        flag = new Emblem(HeraldryRenderer.Form.FLAG, initial.flag);
        arms = new Emblem(HeraldryRenderer.Form.SHIELD, initial.arms);
        JPanel emblems = new JPanel(new MigLayout("ins 0, gap 16px 0", "[grow,fill][grow,fill]", ""));
        emblems.setOpaque(false);
        emblems.add(flag, "height 232px!"); emblems.add(arms, "height 232px!");
        add(emblems, "growx");

        JPanel header = new JPanel(new MigLayout("ins 0, fillx", "[grow,fill][pref!][170px!]", ""));
        header.setOpaque(false);
        galleryTitle.setFont(galleryTitle.getFont().deriveFont(java.awt.Font.BOLD));
        galleryTitle.setForeground(ACTIVE);
        header.add(galleryTitle, "wmin 0");
        header.add(padded("nationalIdentity.filter"));
        filter.setToolTipText(Messages.message("heraldry.search"));
        filter.setForeground(CREAM); filter.setCaretColor(CREAM);
        header.add(filter, "growx");
        add(header, "growx, gaptop 2px");
        gallery.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        gallery.setVisibleRowCount(-1);
        gallery.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        gallery.setOpaque(false);
        gallery.setCellRenderer(new GalleryRenderer());
        gallery.addListSelectionListener(event -> {
            if (event.getValueIsAdjusting() || adjusting || target == null || gallery.getSelectedValue() == null) return;
            target.choose(gallery.getSelectedValue());
        });
        JScrollPane scroll = new JScrollPane(gallery);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getViewport().setOpaque(false); scroll.setOpaque(false);
        scroll.setBorder(BOX_INACTIVE);
        add(scroll, "growx, height 106px!");
        filter.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { reloadGallery(); }
            public void removeUpdate(DocumentEvent e) { reloadGallery(); }
            public void changedUpdate(DocumentEvent e) { reloadGallery(); }
        });

        JLabel contextTitle = padded("nationalIdentity.context");
        contextTitle.setFont(contextTitle.getFont().deriveFont(java.awt.Font.BOLD));
        contextTitle.setForeground(ACTIVE);
        add(contextTitle, "growx, gaptop 2px");
        context.setOpaque(false); context.setName("nationalIdentity.context");
        add(context, "growx, h pref!");

        DocumentListener changes = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { validateDraft(); }
            public void removeUpdate(DocumentEvent e) { validateDraft(); }
            public void changedUpdate(DocumentEvent e) { validateDraft(); }
        };
        country.getDocument().addDocumentListener(changes); nationality.getDocument().addDocumentListener(changes);
        problem.setForeground(new Color(0xff, 0xb0, 0x90));
        JButton cancel = ScrollButton.create(Messages.message("cancel"));
        cancel.setName("cancel");
        cancel.addActionListener(event -> getGUI().removeComponent(this));
        confirm.setName("confirm");
        confirm.setActionCommand(OK);
        confirm.addActionListener(this);
        JPanel bottom = new JPanel(new MigLayout("ins 4px 0 0 0, gap 12px 0", "[grow,fill][180px!][180px!]", ""));
        bottom.setOpaque(false);
        bottom.add(problem, "wmin 0");
        bottom.add(cancel, "growx, height " + ScrollButton.HEIGHT + "px!");
        bottom.add(confirm, "growx, height " + ScrollButton.HEIGHT + "px!");
        add(bottom, "growx");
        activate(flag, 0);
        refreshContext(); validateDraft();
    }
    private final java.util.function.Predicate<NationalIdentity> confirmed;
    /** Confirm, as a scroll button; enabled while the draft is valid. */
    private final JButton confirm = ScrollButton.create(Messages.message("ok"));

    public NationalIdentity getDraft() {
        return new NationalIdentity(country.getText(), nationality.getText(), color.getBackground(),
            flag.attribution(), arms.attribution());
    }

    private static String pretty(String id) { return id.replace('_', ' '); }
    /** The interface font draws slightly wider than Swing measures; the right inset keeps the last glyph visible. */
    private static JLabel padded(String key) {
        JLabel label = Utility.localizedLabel(key);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
        label.setForeground(CREAM);
        return label;
    }

    /** Makes one field of one emblem the gallery's target. */
    private void activate(Emblem emblem, int field) {
        target = emblem; emblem.active = Math.min(field, emblem.style.fields - 1);
        flag.markActive(); arms.markActive();
        boolean shield = emblem.form == HeraldryRenderer.Form.SHIELD;
        gallery.setFixedCellWidth(shield ? 92 : 104);
        gallery.setFixedCellHeight(shield ? 96 : 84);
        galleryTitle.setText(Messages.message("nationalIdentity.choose") + " "
            + Messages.message(shield ? "nationalIdentity.arms" : "nationalIdentity.flag")
            + (emblem.style.fields > 1 ? " · " + Messages.message("heraldry.field") + " " + (emblem.active + 1) : ""));
        reloadGallery();
    }

    private void reloadGallery() {
        if (target == null) return;
        adjusting = true;
        try {
            galleryModel.clear();
            String query = filter.getText().trim().toLowerCase(Locale.ROOT);
            for (String id : catalog.definitionIds())
                if (query.isEmpty() || pretty(id).toLowerCase(Locale.ROOT).contains(query)) galleryModel.addElement(id);
            String current = target.fields.get(target.active);
            if (galleryModel.contains(current)) {
                gallery.setSelectedValue(current, true);
            } else gallery.clearSelection();
        } finally { adjusting = false; }
        gallery.repaint();
    }

    /** The draft as it appears in the game: ship, colony, waving flag, map miniatures and report shields. */
    private void refreshContext() {
        if (flag == null || arms == null) return;
        context.removeAll();
        HeraldryAttribution f = flag.attribution(), a = arms.attribution();
        try { catalog.validate(f); catalog.validate(a); }
        catch (IllegalArgumentException ex) { context.revalidate(); context.repaint(); return; }
        String key = MiniFlagImages.flagKey(f, color.getBackground());
        Color colour = color.getBackground();
        ImageLibrary library = getImageLibrary();
        String culture = player.getCultureResourceKey();
        contextItem("nationalIdentity.context.ship", () -> library.requestShipPreview(SHIP, key, colour, new Dimension(100, 84)));
        contextItem("nationalIdentity.context.colony", () -> library.requestColonyPreview(culture, key, colour, new Dimension(112, 84)));
        contextItem("nationalIdentity.context.banner", () -> library.requestDecorativeFlagImage(key, 80, 84));
        JPanel minis = new JPanel(new MigLayout("ins 0, wrap 1, gap 0 6px", "[center]", ""));
        minis.setOpaque(false);
        minis.add(new JLabel(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestMiniature(catalog, f, 24, 16), context)));
        minis.add(new JLabel(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestMiniature(catalog, f, 12, 8), context)));
        JLabel minisLabel = caption("nationalIdentity.context.map");
        JPanel minisCell = cell(minis, minisLabel);
        context.add(minisCell);
        JPanel shields = new JPanel(new MigLayout("ins 0, gap 6px 0", "", "[bottom]"));
        shields.setOpaque(false);
        shields.add(new JLabel(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, a, HeraldryRenderer.Form.SHIELD, 64, 64), context)));
        shields.add(new JLabel(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, a, HeraldryRenderer.Form.SHIELD, 32, 32), context)));
        context.add(cell(shields, caption("nationalIdentity.context.report")));
        context.revalidate(); context.repaint();
    }
    private void refreshColour() {
        flag.update(); arms.update(); reloadGallery(); refreshContext(); validateDraft();
    }
    private void contextItem(String key, Supplier<ImageCache.PreparedImage> request) {
        context.add(cell(new JLabel(new PreparedImageIcon(request, context)), caption(key)));
    }
    private static JLabel caption(String key) {
        JLabel label = padded(key);
        label.setFont(label.getFont().deriveFont(Math.max(9f, label.getFont().getSize2D() * .8f)));
        label.setForeground(CREAM_SOFT);
        return label;
    }
    private static JPanel cell(JComponent content, JLabel caption) {
        JPanel cell = new JPanel(new MigLayout("ins 0, wrap 1, gap 0 2px", "[center]", "[bottom][]"));
        cell.setOpaque(false); cell.add(content); cell.add(caption);
        return cell;
    }

    private void validateDraft() {
        if (flag == null || arms == null) return;
        String error = getDraft().validate(player);
        okButton.setEnabled(error == null); confirm.setEnabled(error == null);
        problem.setText(error == null ? " " : Messages.message(error));
        flag.refreshStatus(); arms.refreshStatus();
        gallery.repaint();
    }

    @Override public void actionPerformed(ActionEvent event) {
        if (!OK.equals(event.getActionCommand())) { super.actionPerformed(event); return; }
        validateDraft();
        if (okButton.isEnabled() && confirmed.test(getDraft())) getGUI().removeComponent(this);
    }
    @Override public void addNotify() {
        super.addNotify();
        if (!listening) {
            for (Player p : getGame().getLivePlayerList()) p.addPropertyChangeListener(Player.NATIONAL_IDENTITY_CHANGE, identityChanged);
            listening = true;
        }
    }
    @Override public void removeNotify() {
        if (listening) {
            for (Player p : getGame().getLivePlayerList()) p.removePropertyChangeListener(Player.NATIONAL_IDENTITY_CHANGE, identityChanged);
            listening = false;
        }
        super.removeNotify();
    }

    /** Gallery thumbnail; a candidate that would complete an occupied composition is greyed, but stays selectable. */
    private final class GalleryRenderer extends DefaultListCellRenderer {
        @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
            JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, selected, focus);
            label.setOpaque(selected);
            label.setHorizontalAlignment(CENTER); label.setVerticalAlignment(TOP);
            label.setHorizontalTextPosition(CENTER); label.setVerticalTextPosition(BOTTOM);
            if (value instanceof String && target != null) {
                String id = (String)value;
                boolean shield = target.form == HeraldryRenderer.Form.SHIELD;
                HeraldryAttribution plain = new HeraldryAttribution(HeraldryAttribution.Style.PLAIN, id);
                boolean occupied = !NationalIdentity.available(player, target.candidate(id), shield);
                int w = shield ? 56 : 72, h = shield ? 56 : 48;
                label.setIcon(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, plain, target.form, w, h, occupied), list));
                String text = pretty(id);
                label.setText(text.length() > 14 ? text.substring(0, 13) + "…" : text);
                label.setToolTipText(text);
                label.setFont(label.getFont().deriveFont(Math.max(9f, label.getFont().getSize2D() * .8f)));
                label.setForeground(occupied ? CREAM_SOFT.darker() : CREAM);
                if (selected) label.setBackground(new Color(0x36, 0x23, 0x18));
                label.setBorder(selected ? ACTIVE_BORDER : INACTIVE_BORDER);
            }
            return label;
        }
    }

    /** One emblem (flag or arms): large preview, composition choices and field buttons. */
    private final class Emblem extends JPanel {
        final HeraldryRenderer.Form form;
        final boolean shield;
        final List<String> fields = new ArrayList<>();
        final FitView preview = new FitView();
        final JLabel status = new JLabel(" ");
        final List<JToggleButton> styleButtons = new ArrayList<>(), fieldButtons = new ArrayList<>();
        HeraldryAttribution.Style style;
        int active;

        Emblem(HeraldryRenderer.Form form, HeraldryAttribution initial) {
            super(new MigLayout("fillx, wrap 2, ins 4px 10px 4px 10px, gap 6px 3px", "[pref!][grow,fill]", "[][grow,center][][][]"));
            this.form = form; shield = form == HeraldryRenderer.Form.SHIELD;
            setOpaque(false); setBorder(BOX_INACTIVE);
            setName(shield ? "nationalIdentity.arms" : "nationalIdentity.flag");
            try { catalog.validate(initial); }
            catch (IllegalArgumentException ex) { initial = catalog.attribution("default", shield); }
            style = initial.getStyle();
            List<String> chosen = initial.getFields();
            for (int i = 0; i < 4; i++) {
                if (i < chosen.size()) fields.add(chosen.get(i));
                else {
                    String fallback = chosen.get(0);
                    for (int k = 0; k < plainIds.size(); k++) {
                        String option = plainIds.get((i + k) % plainIds.size());
                        if (!fields.contains(option)) { fallback = option; break; }
                    }
                    fields.add(fallback);
                }
            }
            JLabel title = padded(shield ? "nationalIdentity.arms" : "nationalIdentity.flag");
            title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD));
            title.setForeground(ACTIVE);
            add(title, "span");
            preview.setPreferredSize(shield ? new Dimension(92, 92) : new Dimension(138, 92));
            preview.setMinimumSize(new Dimension(96, 72));
            add(preview, "span, grow, h 92px!");
            add(padded("heraldry.composition"));
            JPanel styles = new JPanel(new MigLayout("ins 0, gap 3px", "", "")); styles.setOpaque(false);
            ButtonGroup styleGroup = new ButtonGroup();
            for (HeraldryAttribution.Style option : HeraldryAttribution.Style.values()) {
                JToggleButton button = new JToggleButton(sampleIcon(option));
                button.setMargin(new java.awt.Insets(2, 2, 2, 2));
                button.setToolTipText(Messages.message("heraldry.style." + option.id));
                button.setName("style." + option.id);
                button.addActionListener(e -> { style = option; activate(this, Math.min(active, option.fields - 1)); changed(); });
                styleGroup.add(button); styleButtons.add(button); styles.add(button);
            }
            add(styles, "growx");
            add(padded("nationalIdentity.fields"));
            JPanel fieldRow = new JPanel(new MigLayout("ins 0, gap 3px", "", "")); fieldRow.setOpaque(false);
            for (int i = 0; i < 4; i++) {
                final int index = i;
                JToggleButton button = new JToggleButton(Integer.toString(i + 1));
                button.setMargin(new java.awt.Insets(1, 2, 1, 2));
                button.setHorizontalTextPosition(SwingConstants.CENTER);
                button.setVerticalTextPosition(SwingConstants.BOTTOM);
                button.setName("field." + (i + 1));
                button.setToolTipText(Messages.message("heraldry.field") + " " + (i + 1));
                button.addActionListener(e -> activate(this, index));
                fieldButtons.add(button); fieldRow.add(button);
            }
            add(fieldRow, "growx");
            add(status, "span, growx, wmin 0");
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { activate(Emblem.this, active); }
            });
            preview.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { activate(Emblem.this, active); }
            });
            update();
        }
        private Icon sampleIcon(HeraldryAttribution.Style option) {
            List<String> sample = new ArrayList<>();
            for (int i = 0; i < option.fields; i++) sample.add(plainIds.get((i * 3) % plainIds.size()));
            HeraldryAttribution attribution = new HeraldryAttribution(option, sample);
            return new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, attribution, form,
                shield ? 28 : 36, shield ? 28 : 24), this);
        }
        HeraldryAttribution attribution() {
            return new HeraldryAttribution(style, new ArrayList<>(fields.subList(0, style.fields)));
        }
        /** The complete composition if the active field received this definition. */
        HeraldryAttribution candidate(String id) {
            List<String> next = new ArrayList<>(fields.subList(0, style.fields));
            next.set(Math.min(active, style.fields - 1), id);
            return new HeraldryAttribution(style, next);
        }
        void choose(String id) {
            fields.set(Math.min(active, style.fields - 1), id);
            changed();
        }
        void changed() { update(); refreshContext(); validateDraft(); }
        void markActive() {
            boolean mine = target == this;
            setBorder(mine ? BOX_ACTIVE : BOX_INACTIVE);
            for (int i = 0; i < 4; i++) fieldButtons.get(i).setSelected(mine && i == active);
        }
        void update() {
            HeraldryAttribution attribution = attribution();
            int w = shield ? 92 : 138, h = 92;
            preview.setIcon(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, attribution, form, w, h), preview));
            for (int i = 0; i < styleButtons.size(); i++)
                styleButtons.get(i).setSelected(HeraldryAttribution.Style.values()[i] == style);
            for (int i = 0; i < 4; i++) {
                JToggleButton button = fieldButtons.get(i);
                button.setVisible(i < style.fields);
                HeraldryAttribution plain = new HeraldryAttribution(HeraldryAttribution.Style.PLAIN, fields.get(i));
                button.setIcon(new PreparedImageIcon(() -> renderer.withBackground(color.getBackground()).requestDisplay(catalog, plain, form,
                    shield ? 26 : 36, shield ? 26 : 24), button));
                button.setToolTipText(Messages.message("heraldry.field") + " " + (i + 1) + ": " + pretty(fields.get(i)));
            }
            markActive();
            refreshStatus();
            revalidate(); repaint();
        }
        void refreshStatus() {
            status.setText(NationalIdentity.available(player, attribution(), shield) ? " " : Messages.message("heraldry.occupied"));
            status.setForeground(new Color(0xff, 0xb0, 0x90));
        }
    }

    /** Paints its icon centred and scaled down to fit, so a short window never crops an emblem. */
    private static final class FitView extends JComponent {
        private Icon icon;
        FitView() { setOpaque(false); }
        void setIcon(Icon icon) { this.icon = icon; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            if (icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) return;
            double fit = Math.min(1, Math.min(getWidth() / (double)icon.getIconWidth(), getHeight() / (double)icon.getIconHeight()));
            int w = (int)Math.round(icon.getIconWidth() * fit), h = (int)Math.round(icon.getIconHeight() * fit);
            java.awt.Graphics2D g = (java.awt.Graphics2D)graphics.create();
            try {
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
                g.scale(fit, fit);
                icon.paintIcon(this, g, 0, 0);
            } finally { g.dispose(); }
        }
    }
}
