/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.heraldry.*;

/** Shared composition-only editor: no definition/charge/tincture editing controls. */
public final class HeraldryAttributionPanel extends JPanel {
    private final Supplier<HeraldryLibrary> library;
    private final HeraldryRenderer renderer;
    private final HeraldryRenderer.Form form;
    private final JComboBox<HeraldryAttribution.Style> style = new JComboBox<>(HeraldryAttribution.Style.values());
    private final List<JComboBox<String>> fields = new ArrayList<>();
    private final List<JLabel> fieldLabels = new ArrayList<>();
    private final JLabel preview = new JLabel(), status = new JLabel(" ");
    private final HeraldrySizeStrip sizes;
    private Predicate<HeraldryAttribution> available = a -> true;
    private Consumer<HeraldryAttribution> changed = a -> {};
    private HeraldryLibrary compositionLibrary;
    private boolean adjusting;
    private boolean compact;

    public HeraldryAttributionPanel(Supplier<HeraldryLibrary> library, HeraldryRenderer renderer,
            HeraldryRenderer.Form form, HeraldryAttribution initial) {
        super(new MigLayout("fill, wrap 2, ins 12", "[pref!][grow,fill]", "[grow,fill][][][][][][][]"));
        this.library = library; this.renderer = renderer; this.form = form;
        compositionLibrary = compositionLibrary(library.get());
        setOpaque(false);
        preview.setHorizontalAlignment(JLabel.CENTER);
        preview.setPreferredSize(new Dimension(380, form == HeraldryRenderer.Form.FLAG ? 255 : 310));
        add(preview, "span, grow");
        sizes = new HeraldrySizeStrip(library, renderer, form == HeraldryRenderer.Form.FLAG, form == HeraldryRenderer.Form.SHIELD);
        JLabel sizesLabel = label("heraldry.smallSizes");
        sizesLabel.setToolTipText(Messages.message("heraldry.smallSizes.tip"));
        add(sizesLabel, "span, split 2, aligny bottom"); add(sizes, "growx");
        add(label("heraldry.composition")); add(style, "growx");
        style.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof HeraldryAttribution.Style) {
                    var composition = (HeraldryAttribution.Style)value;
                    label.setText(Messages.message("heraldry.style." + composition.id));
                    List<String> sample = new ArrayList<>();
                    for (int i=0;i<composition.fields;i++) sample.add("editor_preview_"+i);
                    HeraldryLibrary snapshot = compositionLibrary;
                    HeraldryAttribution attribution = new HeraldryAttribution(composition, sample);
                    label.setIcon(new PreparedImageIcon(() -> HeraldryAttributionPanel.this.renderer.request(snapshot, attribution, form, 48, 36), list));
                }
                return label;
            }
        });
        style.addActionListener(event -> update());
        for (int i = 0; i < 4; i++) {
            JLabel label = new JLabel(Messages.message("heraldry.field") + " " + (i + 1));
            label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
            JComboBox<String> field = new JComboBox<>();
            field.setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                    JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, selected, focus);
                    if (value instanceof String) {
                        HeraldryLibrary snapshot = library.get();
                        var attribution = new HeraldryAttribution(HeraldryAttribution.Style.PLAIN, (String)value);
                        // Only a complete plain attribution may be marked occupied.
                        // A constituent definition remains selectable in every partition.
                        boolean occupied = style.getSelectedItem() == HeraldryAttribution.Style.PLAIN && !available.test(attribution);
                        label.setIcon(new PreparedImageIcon(() -> HeraldryAttributionPanel.this.renderer.requestDisplay(snapshot, attribution, form, 48, 36, occupied), list));
                        if (occupied) label.setForeground(UIManager.getColor("Label.disabledForeground"));
                    }
                    return label;
                }
            });
            field.addActionListener(event -> update());
            fields.add(field); fieldLabels.add(label); add(label); add(field, "growx");
        }
        add(status, "span, growx");
        refresh(initial);
    }
    /** Dedicated swatches keep style icons independent of the user's designs. */
    private static HeraldryLibrary compositionLibrary(HeraldryLibrary source) {
        var resources=new net.sf.freecol.common.resources.ResourceMapping();resources.addAll(source.resources());
        String[] tinctures={"gules","vert","azure","or"};
        java.awt.Color[] colors={java.awt.Color.RED,java.awt.Color.GREEN,java.awt.Color.BLUE,java.awt.Color.YELLOW};
        var definitions=new java.util.Properties();
        for(int i=0;i<4;i++) {
            definitions.setProperty("editor_preview_"+i+".colors",tinctures[i]);
            resources.add("color.heraldry."+tinctures[i],new net.sf.freecol.common.resources.ColorResource(tinctures[i],colors[i]));
        }
        var defaults=new java.util.Properties();defaults.setProperty("default.style","plain");defaults.setProperty("default.field.1","editor_preview_0");
        return new HeraldryLibrary(definitions,defaults,defaults,resources);
    }
    private static JLabel label(String key) { return HeraldryDefinitionPanel.label(key); }
    public void onChange(Consumer<HeraldryAttribution> listener) { changed = listener; }
    public void availability(Predicate<HeraldryAttribution> predicate) { available = predicate; update(); repaint(); }
    public HeraldryAttribution getAttribution() {
        var composition = (HeraldryAttribution.Style)style.getSelectedItem();
        List<String> selected = new ArrayList<>();
        for (int i = 0; i < composition.fields; i++) selected.add((String)fields.get(i).getSelectedItem());
        return new HeraldryAttribution(composition, selected);
    }
    public boolean isAvailable() { return available.test(getAttribution()); }
    public void refreshAvailability() {
        status.setText(isAvailable() ? " " : Messages.message("heraldry.occupied"));
        fields.forEach(JComboBox::repaint); repaint();
    }
    public void compactPreview() {
        compact = true;
        preview.setPreferredSize(new Dimension(270, form == HeraldryRenderer.Form.FLAG ? 180 : 210));
        preview.setMinimumSize(new Dimension(100, 100)); update();
    }
    public void refresh(HeraldryAttribution attribution) {
        adjusting = true;
        try {
            HeraldryLibrary snapshot = library.get();
            compositionLibrary=compositionLibrary(snapshot);
            try { snapshot.validate(attribution); } catch (IllegalArgumentException ex) { attribution = snapshot.attribution("default", form == HeraldryRenderer.Form.SHIELD); }
            style.setSelectedItem(attribution.getStyle());
            String[] ids = snapshot.definitionIds().toArray(String[]::new);
            for (int i = 0; i < 4; i++) {
                fields.get(i).setModel(new DefaultComboBoxModel<>(ids));
                fields.get(i).setSelectedItem(attribution.getFields().get(Math.min(i, attribution.getFields().size() - 1)));
            }
        } finally { adjusting = false; }
        update();
    }
    private void update() {
        if (adjusting || fields.size() != 4) return;
        var composition = (HeraldryAttribution.Style)style.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            fields.get(i).setVisible(i < composition.fields); fieldLabels.get(i).setVisible(i < composition.fields);
        }
        HeraldryAttribution attribution = getAttribution();
        HeraldryLibrary snapshot = library.get();
        int width = form == HeraldryRenderer.Form.FLAG ? (compact ? 270 : 360) : (compact ? 168 : 240);
        int height = form == HeraldryRenderer.Form.FLAG ? (compact ? 180 : 240) : (compact ? 210 : 300);
        preview.setIcon(new PreparedImageIcon(() -> HeraldryAttributionPanel.this.renderer.requestDisplay(snapshot, attribution, form, width, height), preview));
        status.setText(available.test(attribution) ? " " : Messages.message("heraldry.occupied"));
        sizes.show(attribution, attribution);
        changed.accept(attribution);
        revalidate(); repaint();
    }
}
