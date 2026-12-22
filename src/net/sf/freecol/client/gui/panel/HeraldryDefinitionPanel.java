/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.heraldry.*;

/** Visual, draft-only definition editing; the owning document controls persistence and undo. */
public final class HeraldryDefinitionPanel extends JPanel {
    /** Normalized guide positions for snapping charge centres. */
    private static final double[] GUIDES = {.25, 1 / 3.0, .5, 2 / 3.0, .75};
    private static final int SNAP_PIXELS = 6, HANDLE = 8, ROTATE_OFFSET = 24;
    private static final Color SELECTION = new Color(255, 236, 160), SHADOW = new Color(0, 0, 0, 150),
        GUIDE = new Color(120, 220, 255, 190), OTHER = new Color(255, 255, 255, 90);

    private final Supplier<HeraldryLibrary> library;
    /** Marks list entries (e.g. those of a mod); may be null. */
    private java.util.function.BiConsumer<JLabel, String> decorator;

    /**
     * Set what marks the entries of the definition list.
     *
     * @param decorator Called with each entry's label and identifier.
     */
    public void setDecorator(java.util.function.BiConsumer<JLabel, String> decorator) {
        this.decorator = decorator;
        definitions.repaint();
    }
    private HeraldryRenderer renderer;
    private final Consumer<Properties> changed;
    private final BiConsumer<String,String> renamed;
    private final Consumer<String> deleted;
    private final JTextField search = new JTextField();
    private final JPanel colorChoices = new JPanel(new MigLayout("ins 0, wrap 2, gap 3", "[grow,fill][grow,fill]", ""));
    private final List<JComboBox<String>> fieldTinctures = new ArrayList<>();
    private final DefaultListModel<String> definitionModel = new DefaultListModel<>();
    private final JList<String> definitions = new JList<>(definitionModel);
    private final DefaultListModel<Integer> chargeModel = new DefaultListModel<>();
    private final JList<Integer> charges = new JList<>(chargeModel);
    private final DefaultListModel<Integer> ordinaryModel = new DefaultListModel<>();
    private final JList<Integer> ordinaries = new JList<>(ordinaryModel);
    private final JComboBox<String> division = new JComboBox<>();
    private final LayerControls ordinaryControls, chargeControls;
    private LayerControls activeControls;
    private final CollapsibleSection ordinarySection, chargeSection;
    private final Preview preview = new Preview(HeraldryRenderer.Form.FLAG);
    private final Preview shieldPreview = new Preview(HeraldryRenderer.Form.SHIELD);
    private final HeraldrySizeStrip sizes;
    private Consumer<Boolean> gesture = begin -> {};
    private Properties draft;
    private boolean adjusting;
    private String selected;

    public HeraldryDefinitionPanel(Supplier<HeraldryLibrary> library, HeraldryRenderer renderer,
            Consumer<Properties> changed, BiConsumer<String,String> renamed, Consumer<String> deleted) {
        super(new MigLayout("fill, ins 8", "[220!,fill][grow,fill][400!,fill]", "[grow,fill][]"));
        this.library = library; this.renderer = renderer; this.changed = changed; this.renamed = renamed; this.deleted = deleted;
        sizes = new HeraldrySizeStrip(library, renderer, true, true);
        setOpaque(false);
        JPanel left = panel("fill, wrap 1, ins 6", "[grow,fill]", "[][grow,fill][]");
        left.setName("heraldry.definitionColumn");
        left.setBorder(Utility.getTrivialLineBorder());
        search.setToolTipText(m("heraldry.search")); left.add(search); left.add(new JScrollPane(definitions), "grow");
        JPanel operations = panel("wrap 2", "[grow,fill][grow,fill]", "[][]");
        operations.add(button("heraldry.new", () -> create(false)));
        operations.add(button("heraldry.duplicate", () -> create(true)));
        operations.add(button("heraldry.rename", this::rename));
        operations.add(button("heraldry.delete", () -> { if (selected != null) deleted.accept(selected); }));
        left.add(operations, "growx"); add(left, "cell 0 0, spany 2, grow");
        JPanel middle = panel("fill, wrap 1, ins 0 4 0 4", "[grow,fill]", "[][grow,fill][][grow,fill]");
        middle.add(label("heraldry.previewFlag"));
        middle.add(preview, "grow, h 0:240:");
        middle.add(label("heraldry.previewShield"));
        middle.add(shieldPreview, "grow, h 0:300:");
        add(middle, "cell 1 0, grow");
        JPanel settings = new ScrollablePanel(new MigLayout("fillx, wrap 1, ins 0, gap 0 8", "[grow,fill]", ""));
        settings.setOpaque(false);
        JPanel divisionOptions = panel("fillx, wrap 2, ins 6, gap 6 4", "[pref!,left][grow,fill,110:150:]", "");
        division.setName("heraldry.division");
        row(divisionOptions,"heraldry.division",division);
        colorChoices.setOpaque(false);
        divisionOptions.add(label("heraldry.colors"),"span");divisionOptions.add(colorChoices,"span, growx");
        settings.add(new CollapsibleSection("divisions", "heraldry.divisions", divisionOptions, true), "growx");
        ordinaryControls = new LayerControls(true);
        chargeControls = new LayerControls(false);
        ordinarySection = new CollapsibleSection("ordinaries", "heraldry.ordinaries", ordinaryControls, false);
        chargeSection = new CollapsibleSection("charges", "heraldry.chargesOnly", chargeControls, false);
        settings.add(ordinarySection, "growx");settings.add(chargeSection, "growx");
        JScrollPane scroll = new JScrollPane(settings);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(400,650)); add(scroll,"cell 2 0, grow");
        JPanel actual = panel("wrap 1, ins 2, alignx center", "[center]", "[][]");
        JLabel sizesLabel = label("heraldry.smallSizes");
        sizesLabel.setHorizontalAlignment(SwingConstants.CENTER);
        actual.add(sizesLabel); actual.add(sizes);
        add(actual, "cell 0 1, span 3, growx, alignx center");
        for (String id : new TreeSet<>(library.get().divisions())) division.addItem(id);
        definitions.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); charges.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        definitions.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus) {
                JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);
                if(value instanceof String){HeraldryLibrary snapshot=library.get();String id=(String)value;
                    label.setIcon(new PreparedImageIcon(()->HeraldryDefinitionPanel.this.renderer.requestDisplay(snapshot,new HeraldryAttribution(HeraldryAttribution.Style.PLAIN,id),HeraldryRenderer.Form.FLAG,60,40),list));
                    if(decorator!=null)decorator.accept(label,id);}
                return label;
            }
        });
        DefaultListCellRenderer layerRenderer = new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus) {
                JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);
                if(value instanceof Integer && HeraldryDefinitionPanel.this.selected!=null) {
                    String id=draft.getProperty(chargeKey((Integer)value)+".resource",draft.getProperty(chargeKey((Integer)value)));
                    label.setText(value+" · "+id);HeraldryLibrary snapshot=library.get();
                    if(id!=null)label.setIcon(new PreparedImageIcon(()->HeraldryDefinitionPanel.this.renderer.requestCharge(snapshot,id,40,36),list));
                }return label;
            }
        };
        charges.setCellRenderer(layerRenderer); ordinaries.setCellRenderer(layerRenderer);
        definitions.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&!adjusting)select(definitions.getSelectedValue());});
        for (JList<Integer> list : List.of(charges, ordinaries)) list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || adjusting || list.getSelectedValue() == null) return;
            activeControls = list == ordinaries ? ordinaryControls : chargeControls;
            loadCharge(); repaintPreviews();
        });
        search.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){filter();}public void removeUpdate(DocumentEvent e){filter();}public void changedUpdate(DocumentEvent e){filter();}});
        division.addActionListener(e->divisionChanged());
        reload();
    }
    private static String m(String key){return Messages.message(key);}
    /** The interface font draws slightly wider than Swing measures; the right inset keeps the last glyph visible. */
    static JLabel label(String key){JLabel label=new JLabel(m(key));label.setBorder(BorderFactory.createEmptyBorder(0,0,0,5));return label;}
    private static JPanel panel(String layout,String columns,String rows){JPanel p=new JPanel(new MigLayout(layout,columns,rows));p.setOpaque(false);return p;}
    private static void row(JPanel panel,String key,Component control){panel.add(label(key));panel.add(control,"growx, wmin 110");}
    private DefaultListCellRenderer tinctureRenderer(){return new DefaultListCellRenderer(){
        @Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus){
            JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);
            if(value instanceof String){String id=(String)value;java.awt.Color tint=library.get().tincture(id);label.setIcon(new Icon(){
                public int getIconWidth(){return 22;}public int getIconHeight(){return 16;}
                public void paintIcon(Component c,Graphics g,int x,int y){Utility.getColorCellBorder().paintBorder(c,g,x,y,20,14);g.setColor(tint);g.fillRect(x+2,y+2,16,10);}
            });}return label;
        }};}
    /** Independent layer editor: no shared controls moved between category boxes. */
    private final class LayerControls extends JPanel {
        final boolean ordinary;
        final JList<Integer> list;
        final JComboBox<String> resource = new JComboBox<>();
        final List<JComboBox<String>> masks = new ArrayList<>();
        final List<JLabel> maskLabels = new ArrayList<>();
        final java.util.Map<String,JSpinner> numbers = new java.util.LinkedHashMap<>();
        final JComboBox<String> arrangement = new JComboBox<>(new String[]{"single","2","1,1","1,1,1","2,1","1,2","grid:3,3","circle:13","semy"});
        final JCheckBox mirror = new JCheckBox(), stagger = new JCheckBox();

        LayerControls(boolean ordinary) {
            super(new MigLayout("fillx, wrap 2, ins 6, gap 6 4", "[pref!,left][grow,fill,110:150:]", ""));
            setOpaque(false);this.ordinary=ordinary;list=ordinary?ordinaries:charges;
            String category=ordinary?"ordinaries":"charges";
            list.setName(ordinary?"heraldry.ordinaries":"heraldry.chargesOnly");
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.addFocusListener(new java.awt.event.FocusAdapter(){
                @Override public void focusGained(java.awt.event.FocusEvent event){
                    activeControls=LayerControls.this;repaintPreviews();
                }
            });
            add(new JScrollPane(list), "span, growx, h 85!");
            JPanel buttons=panel("ins 0, gap 3", "[grow,fill][grow,fill][grow,fill][][]", "");
            buttons.add(action("heraldry.add", ()->{String id=chooseResource(ordinary);if(id!=null)addCharge(id);}));
            buttons.add(action("heraldry.remove", ()->{if(list.getSelectedValue()!=null)removeCharge();}));
            buttons.add(action("heraldry.duplicate", ()->{if(list.getSelectedValue()!=null)duplicateCharge();}));
            buttons.add(action("heraldry.up", ()->{if(list.getSelectedValue()!=null)moveCharge(-1);}));
            buttons.add(action("heraldry.down", ()->{if(list.getSelectedValue()!=null)moveCharge(1);}));
            add(buttons,"span, growx");
            add(new JSeparator(),"span, growx, gaptop 4, gapbottom 4");
            resource.setName("heraldry."+category+".resource");resource.setPrototypeDisplayValue("fleur_de_lys");
            resource.setRenderer(new DefaultListCellRenderer(){
                @Override public Component getListCellRendererComponent(JList<?> items,Object value,int i,boolean selected,boolean focus){
                    JLabel label=(JLabel)super.getListCellRendererComponent(items,value,i,selected,focus);
                    if(value instanceof String){HeraldryLibrary snapshot=library.get();String id=(String)value;
                        label.setIcon(new PreparedImageIcon(()->renderer.requestCharge(snapshot,id,44,40),items));}
                    return label;
                }
            });
            row(this,"heraldry.charge",resource);
            add(action("heraldry.chooseCharge",HeraldryDefinitionPanel.this::chooseCharge),"span, growx");
            add(new JSeparator(),"span, growx, gaptop 4, gapbottom 4");
            for(int i=1;i<=5;i++) {
                JComboBox<String> mask=new JComboBox<>();mask.setRenderer(tinctureRenderer());masks.add(mask);
                mask.setName("heraldry."+category+".mask"+i);JLabel label=label("heraldry.mask"+i);maskLabels.add(label);add(label,"hidemode 3");add(mask,"growx, hidemode 3");
                mask.addActionListener(e->apply(this));
            }
            number("scale",.5,.005,2,.01);number("x",.5,0,1,.01);number("y",.5,0,1,.01);
            number("width",1,.01,2,.01);number("height",1,.01,2,.01);number("rotation",0,-360,360,1);
            arrangement.setEditable(true);row(this,"heraldry.arrangement",arrangement);
            number("spacingX",.24,.025,1,.01);number("spacingY",.28,.025,1,.01);
            row(this,"heraldry.mirror",mirror);row(this,"heraldry.stagger",stagger);
            resource.addActionListener(e->{apply(this);if(!adjusting)loadCharge();});arrangement.addActionListener(e->apply(this));
            mirror.addActionListener(e->apply(this));stagger.addActionListener(e->apply(this));
        }
        private JButton action(String key,Runnable action){
            JButton button=button(key,()->{activeControls=this;action.run();});
            button.setName("heraldry."+(ordinary?"ordinaries":"charges")+"."+key.substring("heraldry.".length()));
            return button;
        }
        private void number(String key,double value,double min,double max,double step) {
            JSpinner spinner=new JSpinner(new SpinnerNumberModel(value,min,max,step));numbers.put(key,spinner);
            spinner.setName("heraldry."+(ordinary?"ordinaries":"charges")+"."+key);
            row(this,"heraldry."+key,spinner);spinner.addChangeListener(e->apply(this));
        }
    }

    /** A real section boundary, with its own independently expandable contents. */
    private static final class CollapsibleSection extends JPanel {
        private final JPanel contents;
        private final JToggleButton heading;
        CollapsibleSection(String id,String key,JPanel contents,boolean expanded) {
            super(new MigLayout("fillx, wrap 1, ins 0, gap 0", "[grow,fill]", "[][]"));
            this.contents=contents;
            setOpaque(true);setBackground(new Color(0x3b281d));
            setBorder(Utility.getTrivialLineBorder());
            heading=new JToggleButton(m(key),expanded);
            heading.setName("heraldry.section."+id);
            contents.setName("heraldry.section."+id+".content");
            heading.setHorizontalAlignment(SwingConstants.LEFT);
            heading.setContentAreaFilled(false);heading.setBorder(BorderFactory.createEmptyBorder(5,6,5,6));
            heading.setIcon(new Icon(){
                public int getIconWidth(){return 12;}public int getIconHeight(){return 12;}
                public void paintIcon(Component c,Graphics g,int x,int y){
                    g.setColor(c.getForeground());
                    if(heading.isSelected())g.fillPolygon(new int[]{x+1,x+11,x+6},new int[]{y+3,y+3,y+9},3);
                    else g.fillPolygon(new int[]{x+3,x+3,x+9},new int[]{y+1,y+11,y+6},3);
                }
            });
            add(heading,"growx");add(contents,"growx, hidemode 3");contents.setVisible(expanded);
            heading.addActionListener(e->setExpanded(heading.isSelected()));
        }
        void setExpanded(boolean expanded){
            heading.setSelected(expanded);contents.setVisible(expanded);
            // Refresh the section's preferred height before the scrolling column
            // asks for it, including when the editor is laid out offscreen.
            invalidate();
            if(getParent()!=null){getParent().invalidate();getParent().revalidate();}
            revalidate();repaint();
        }
    }
    private List<String> colorValues() {
        List<String> values = new ArrayList<>();
        for (var field : fieldTinctures) values.add((String)field.getSelectedItem());
        return values;
    }
    private void divisionChanged() {
        if (adjusting || selected == null) return;
        int count = library.get().divisionColorCount((String)division.getSelectedItem());
        List<String> old = colorValues(), values = new ArrayList<>();
        for (int i=0; i<count; i++) values.add(i<old.size() ? old.get(i) : "none");
        rebuildColors(values); applyDivision();
    }
    private void rebuildColors(List<String> values) {
        boolean previous=adjusting; adjusting=true;
        try {
            colorChoices.removeAll(); fieldTinctures.clear();
            List<String> options=new ArrayList<>();options.add("none");options.addAll(library.get().tinctures());
            for (String value:values) {
                JComboBox<String> choice=new JComboBox<>(options.toArray(String[]::new));
                choice.setName("heraldry.tincture."+(fieldTinctures.size()+1));
                choice.setRenderer(tinctureRenderer());choice.setSelectedItem(value);
                fieldTinctures.add(choice);colorChoices.add(choice,"growx, wmin 0");
                choice.addActionListener(e->applyDivision());
            }
        } finally {adjusting=previous;}
        colorChoices.revalidate();colorChoices.repaint();
    }
    private static JButton button(String key,Runnable action){JButton button=new JButton(m(key));button.addActionListener(e->action.run());return button;}
    /**
     * Receives true when a gesture (a drag, or one discrete command) begins and false
     * when it ends; everything in between forms exactly one undo step.
     */
    public void onGesture(Consumer<Boolean> listener){gesture=listener==null?b->{}:listener;}
    private void discrete(Runnable change){gesture.accept(true);try{change.run();}finally{gesture.accept(false);}}
    public void reload(){
        Integer previousCharge=selectedOrder();
        draft=library.get().definitionsProperties();adjusting=true;
        try{
            List<String> tinctures=new ArrayList<>();tinctures.add("none");tinctures.addAll(library.get().tinctures());
            for(LayerControls controls:List.of(ordinaryControls,chargeControls))
                for(JComboBox<String> mask:controls.masks)mask.setModel(new DefaultComboBoxModel<>(tinctures.toArray(String[]::new)));
        }finally{adjusting=false;}
        String previous=selected;filter();
        if(previous!=null&&library.get().definitionIds().contains(previous))definitions.setSelectedValue(previous,true);
        else if(!definitionModel.isEmpty())definitions.setSelectedIndex(0);
        select(definitions.getSelectedValue());
        if(previousCharge!=null&&previous!=null&&previous.equals(selected)) {
            selectOrder(previousCharge);loadCharge();repaintPreviews();
        }
    }
    private void filter(){
        String previous=selected;adjusting=true;
        try{definitionModel.clear();String query=search.getText().toLowerCase(java.util.Locale.ROOT);
            for(String id:library.get().definitionIds())if(id.toLowerCase(java.util.Locale.ROOT).contains(query))definitionModel.addElement(id);
            if(previous!=null)definitions.setSelectedValue(previous,true);
        }finally{adjusting=false;}
    }
    private void select(String id){
        selected=id;if(id==null){refreshPreview();return;}adjusting=true;
        try {
            HeraldryDefinition definition=library.get().definition(id);
            division.setSelectedItem(definition.division);rebuildColors(definition.colors);
            chargeModel.clear();ordinaryModel.clear();
            for(HeraldryCharge charge:definition.charges)
                (library.get().isOrdinary(charge.resource)?ordinaryModel:chargeModel).addElement(charge.order);
            if(!chargeModel.isEmpty())charges.setSelectedIndex(0);
            if(!ordinaryModel.isEmpty())ordinaries.setSelectedIndex(0);
            activeControls=!chargeModel.isEmpty()?chargeControls:ordinaryControls;
        } finally {adjusting=false;}
        loadCharge();refreshPreview();
    }
    private void loadCharge(){
        boolean previous=adjusting;adjusting=true;
        try {for(LayerControls controls:List.of(ordinaryControls,chargeControls))loadCharge(controls);}
        finally{adjusting=previous;}
    }
    private void loadCharge(LayerControls controls){
        Integer order=controls.list.getSelectedValue();boolean enabled=order!=null;
        for(var spinner:controls.numbers.values())spinner.setEnabled(enabled);
        for(var mask:controls.masks)mask.setEnabled(enabled);
        controls.arrangement.setEnabled(enabled);controls.mirror.setEnabled(enabled);controls.stagger.setEnabled(enabled);
        controls.resource.setEnabled(enabled);
        if(!enabled){
            for(int i=0;i<controls.masks.size();i++){
                controls.masks.get(i).setVisible(false);controls.maskLabels.get(i).setVisible(false);
            }
            return;
        }
        String prefix=chargeKey(order);String id=draft.getProperty(prefix+".resource",draft.getProperty(prefix));
        controls.resource.setModel(new DefaultComboBoxModel<>(library.get().charges().stream()
            .filter(value->library.get().isOrdinary(value)==controls.ordinary).toArray(String[]::new)));
        controls.resource.setSelectedItem(id);
        int count=controls.ordinary?library.get().ordinaryColorCount(id):library.get().chargeColorCount(id);
        for(int i=0;i<controls.masks.size();i++) {
            controls.masks.get(i).setVisible(i<count);controls.maskLabels.get(i).setVisible(i<count);
            controls.masks.get(i).setSelectedItem(draft.getProperty(prefix+".mask"+(i+1),"none"));
        }
        for(var entry:controls.numbers.entrySet()){
            double fallback=entry.getKey().equals("scale")||entry.getKey().equals("x")||entry.getKey().equals("y")?.5:entry.getKey().equals("rotation")?0:entry.getKey().equals("spacingX")?.24:entry.getKey().equals("spacingY")?.28:1;
            entry.getValue().setValue(Double.parseDouble(draft.getProperty(prefix+"."+entry.getKey(),Double.toString(fallback))));
        }
        controls.arrangement.setSelectedItem(draft.getProperty(prefix+".arrangement","single"));
        controls.mirror.setSelected(Boolean.parseBoolean(draft.getProperty(prefix+".mirror","false")));
        controls.stagger.setSelected(Boolean.parseBoolean(draft.getProperty(prefix+".stagger",controls.arrangement.getSelectedItem().equals("semy")?"true":"false")));
    }
    private void applyDivision(){
        if(adjusting||selected==null)return;
        draft.setProperty(selected+".division",(String)division.getSelectedItem());
        draft.setProperty(selected+".colors",String.join(",",colorValues()));
        publish();
    }
    private void apply(LayerControls controls){
        if(adjusting||selected==null)return;
        Integer order=controls.list.getSelectedValue();if(order==null)return;
        activeControls=controls;
        String prefix=chargeKey(order);draft.setProperty(prefix,(String)controls.resource.getSelectedItem());
        draft.setProperty(prefix+".resource",(String)controls.resource.getSelectedItem());
        int count=controls.ordinary?library.get().ordinaryColorCount((String)controls.resource.getSelectedItem()):library.get().chargeColorCount((String)controls.resource.getSelectedItem());
        for(int i=0;i<5;i++) {
            if(i<count)draft.setProperty(prefix+".mask"+(i+1),(String)controls.masks.get(i).getSelectedItem());
            else draft.remove(prefix+".mask"+(i+1));
        }
        controls.numbers.forEach((key,spinner)->draft.setProperty(prefix+"."+key,spinner.getValue().toString()));
        draft.setProperty(prefix+".arrangement",controls.arrangement.getSelectedItem().toString().trim());
        draft.setProperty(prefix+".mirror",Boolean.toString(controls.mirror.isSelected()));
        draft.setProperty(prefix+".stagger",Boolean.toString(controls.stagger.isSelected()));
        publish();
    }
    private void publish(){changed.accept(HeraldryLibrary.copy(draft));refreshPreview();charges.repaint();ordinaries.repaint();definitions.repaint();}
    private void create(boolean duplicate){
        String id=JOptionPane.showInputDialog(this,m("heraldry.identifier"));if(id==null)return;
        try{HeraldryAttribution.validateId(id);if(library.get().definitionIds().contains(id))throw new IllegalArgumentException(m("heraldry.duplicateId"));
            draft.remove(id+".deleted");
            if(duplicate&&selected!=null){for(String key:new TreeSet<>(draft.stringPropertyNames()))if(key.startsWith(selected+"."))draft.setProperty(id+key.substring(selected.length()),draft.getProperty(key));}
            else {draft.setProperty(id+".colors","none");draft.setProperty(id+".division","plain");}
            discrete(()->changed.accept(HeraldryLibrary.copy(draft)));reload();definitions.setSelectedValue(id,true);
        }catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),m("heraldry.error"),JOptionPane.ERROR_MESSAGE);}
    }
    private void rename(){if(selected==null)return;String id=JOptionPane.showInputDialog(this,m("heraldry.identifier"),selected);if(id!=null)renamed.accept(selected,id);}
    private JList<String> componentGallery(HeraldryLibrary snapshot, boolean ordinaries) {
        String[] ids=snapshot.charges().stream().filter(id->snapshot.isOrdinary(id)==ordinaries).toArray(String[]::new);
        JList<String> gallery=new JList<>(ids);gallery.setLayoutOrientation(JList.HORIZONTAL_WRAP);gallery.setVisibleRowCount(-1);
        gallery.setFixedCellWidth(155);gallery.setFixedCellHeight(130);gallery.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        gallery.setCellRenderer(new DefaultListCellRenderer(){@Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus){
            JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);label.setHorizontalAlignment(JLabel.CENTER);label.setHorizontalTextPosition(JLabel.CENTER);label.setVerticalTextPosition(JLabel.BOTTOM);
            if(value instanceof String){String id=(String)value;label.setIcon(new PreparedImageIcon(()->HeraldryDefinitionPanel.this.renderer.requestCharge(snapshot,id,120,92),list));}return label;
        }});
        if(activeControls.resource.getSelectedItem()!=null)gallery.setSelectedValue(activeControls.resource.getSelectedItem().toString(),true);
        return gallery;
    }
    private String chooseResource(boolean ordinary) {
        JList<String> gallery=componentGallery(library.get(),ordinary);
        JScrollPane view=new JScrollPane(gallery);view.setPreferredSize(new Dimension(640,420));
        return JOptionPane.showConfirmDialog(this,view,m(ordinary?"heraldry.ordinaries":"heraldry.chargesOnly"),
            JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION?gallery.getSelectedValue():null;
    }
    private void chooseCharge(){
        HeraldryCharge current=selectedCharge();
        if(current==null)return;
        String id=chooseResource(library.get().isOrdinary(current.resource));
        if(id!=null){activeControls.resource.setSelectedItem(id);Integer order=selectedOrder();reloadCharges(order);}
    }
    private Integer selectedOrder(){return activeControls==null?null:activeControls.list.getSelectedValue();}
    private void selectOrder(Integer order){
        boolean previous=adjusting;adjusting=true;
        try{if(order!=null){activeControls=ordinaryModel.contains(order)?ordinaryControls:chargeControls;activeControls.list.setSelectedValue(order,true);}
        }finally{adjusting=previous;}
    }
    private String chargeKey(int order){return selected+".charge"+(order==0?"":"."+order);}
    private int nextOrder(){return library.get().definition(selected).charges.stream().mapToInt(c->c.order).max().orElse(0)+10;}
    private void addCharge(String id){
        if(selected==null)return;
        int n=nextOrder();String prefix=chargeKey(n);
        draft.setProperty(prefix,id);draft.setProperty(prefix+".mask1","or");
        discrete(()->changed.accept(HeraldryLibrary.copy(draft)));reloadCharges(n);
    }
    private void removeCharge(){Integer n=selectedOrder();if(n==null)return;String p=chargeKey(n);draft.keySet().removeIf(k->k.equals(p)||k.toString().startsWith(p+"."));discrete(()->changed.accept(HeraldryLibrary.copy(draft)));reloadCharges(null);}
    /** Removes the charge selected in the list or preview; used by the Delete key. */
    public void removeSelectedCharge(){removeCharge();}
    private void duplicateCharge(){Integer n=selectedOrder();if(n==null||n==0)return;int next=nextOrder();String p=chargeKey(n),q=chargeKey(next);for(String key:new TreeSet<>(draft.stringPropertyNames()))if(key.equals(p)||key.startsWith(p+"."))draft.setProperty(q+key.substring(p.length()),draft.getProperty(key));discrete(()->changed.accept(HeraldryLibrary.copy(draft)));reloadCharges(next);}
    private void reloadCharges(Integer selection){Integer old=selection;select(selected);if(old!=null)selectOrder(old);loadCharge();refreshPreview();}
    private void moveCharge(int direction){
        JList<Integer> list=activeControls.list;
        DefaultListModel<Integer> model=list==charges?chargeModel:ordinaryModel;
        int index=list.getSelectedIndex(),other=index+direction;if(index<0||other<0||other>=model.size())return;
        int a=model.get(index),b=model.get(other);String p=chargeKey(a),q=chargeKey(b);Properties copy=HeraldryLibrary.copy(draft);
        draft.keySet().removeIf(k->k.equals(p)||k.toString().startsWith(p+".")||k.equals(q)||k.toString().startsWith(q+"."));
        for(String key:copy.stringPropertyNames()){if(key.equals(p)||key.startsWith(p+"."))draft.setProperty(q+key.substring(p.length()),copy.getProperty(key));else if(key.equals(q)||key.startsWith(q+"."))draft.setProperty(p+key.substring(q.length()),copy.getProperty(key));}
        discrete(()->changed.accept(HeraldryLibrary.copy(draft)));reloadCharges(b);
    }
    public void refreshPreview(){
        preview.refresh();shieldPreview.refresh();definitions.repaint();charges.repaint();
        HeraldryAttribution plain=selected==null||!library.get().definitionIds().contains(selected)?null
            :new HeraldryAttribution(HeraldryAttribution.Style.PLAIN,selected);
        sizes.show(plain,plain);
    }
    private void repaintPreviews(){preview.repaint();shieldPreview.repaint();}
    public void selectDefinition(String id){definitions.setSelectedValue(id,true);}


    /** Sets several numeric values as one change, then applies the draft once. */
    private void setNumbers(Object... pairs){
        adjusting=true;
        try{for(int i=0;i<pairs.length;i+=2)activeControls.numbers.get((String)pairs[i]).setValue(pairs[i+1]);}
        finally{adjusting=false;}
        apply(activeControls);
    }
    private double number(String key){return ((Number)activeControls.numbers.get(key).getValue()).doubleValue();}
    private static double round(double value,double step){return Math.round(value/step)*step;}
    private HeraldryCharge selectedCharge(){
        Integer order=selectedOrder();
        if(selected==null||order==null||!library.get().definitionIds().contains(selected))return null;
        for(HeraldryCharge charge:library.get().definition(selected).charges)if(charge.order==order)return charge;
        return null;
    }

    /** Large preview with selection, move/scale/rotate handles, guides and keyboard nudging. */
    private final class Preview extends JPanel {
        private PreparedImageIcon image;
        private final HeraldryRenderer.Form form;
        private final int imageWidth, imageHeight;
        private final List<Line2D> snapLines = new ArrayList<>();
        private boolean showGuides;

        Preview(HeraldryRenderer.Form form) {
            this.form = form;
            imageWidth = form == HeraldryRenderer.Form.FLAG ? 360 : 300;
            imageHeight = form == HeraldryRenderer.Form.FLAG ? 240 : 300;
            setPreferredSize(new Dimension(imageWidth, imageHeight));
            setMinimumSize(new Dimension(60, 60));
            setOpaque(false);
            setFocusable(true);
            setName(form == HeraldryRenderer.Form.FLAG ? "heraldry.previewFlag" : "heraldry.previewShield");
            MouseAdapter mouse = new MouseAdapter() {
                private int mode; // 0 none, 1 move, 2 scale, 3 rotate
                private Point2D offset, centre;
                private double startScale, startRotation, startDistance, startAngle;
                @Override public void mousePressed(MouseEvent event) {
                    requestFocusInWindow();
                    mode = 0;
                    if (!SwingUtilities.isLeftMouseButton(event) || selected == null) return;
                    Point2D point = logical(event.getPoint());
                    HeraldryCharge current = selectedCharge();
                    int handle = current == null ? -1 : handleAt(current, event.getPoint());
                    if (handle < 0) {
                        HeraldryCharge hit = hit(point, current);
                        if (hit == null) return;
                        if (current == null || hit.order != current.order) {
                            selectOrder(hit.order); loadCharge(); current = hit;
                        }
                    }
                    (activeControls.ordinary?ordinarySection:chargeSection).setExpanded(true);
                    gesture.accept(true);
                    centre = anchor(current);
                    if (handle == 4) {
                        mode = 3; startRotation = number("rotation");
                        startAngle = Math.atan2(point.getY() - centre.getY(), point.getX() - centre.getX());
                    } else if (handle >= 0) {
                        mode = 2; startScale = number("scale");
                        startDistance = Math.max(1, point.distance(centre));
                    } else {
                        mode = 1; offset = new Point2D.Double(centre.getX() - point.getX(), centre.getY() - point.getY());
                    }
                    showGuides = mode == 1; repaint();
                }
                @Override public void mouseDragged(MouseEvent event) {
                    if (mode == 0 || selectedCharge() == null) return;
                    Point2D point = logical(event.getPoint());
                    if (mode == 1) move(point, event);
                    else if (mode == 2) {
                        double scale = Math.max(.005, Math.min(2, startScale * point.distance(centre) / startDistance));
                        setNumbers("scale", round(scale, .005));
                    } else {
                        double angle = Math.toDegrees(Math.atan2(point.getY() - centre.getY(), point.getX() - centre.getX()) - startAngle);
                        double rotation = startRotation + angle;
                        while (rotation > 180) rotation -= 360;
                        while (rotation < -180) rotation += 360;
                        rotation = event.isShiftDown() ? round(rotation, 15) : round(rotation, .5);
                        setNumbers("rotation", rotation);
                    }
                }
                @Override public void mouseReleased(MouseEvent event) {
                    if (mode != 0) gesture.accept(false);
                    mode = 0; showGuides = false; snapLines.clear(); repaint();
                }
                @Override public void mouseMoved(MouseEvent event) {
                    HeraldryCharge current = selectedCharge();
                    int handle = current == null ? -1 : handleAt(current, event.getPoint());
                    Cursor cursor = handle == 4 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : handle >= 0 ? Cursor.getPredefinedCursor(handle % 2 == 0 ? Cursor.NW_RESIZE_CURSOR : Cursor.NE_RESIZE_CURSOR)
                        : selected != null && hit(logical(event.getPoint()), current) != null
                            ? Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : Cursor.getDefaultCursor();
                    setCursor(cursor);
                }
                private void move(Point2D point, MouseEvent event) {
                    HeraldryCharge current = selectedCharge();
                    Rectangle2D plane = HeraldryRenderer.getLayerPlane(library.get(),current.resource, form, imageWidth, imageHeight);
                    double x = (point.getX() + offset.getX() - plane.getX()) / plane.getWidth();
                    double y = (point.getY() + offset.getY() - plane.getY()) / plane.getHeight();
                    snapLines.clear();
                    if (!event.isAltDown()) {
                        double fit = fit();
                        double tolX = SNAP_PIXELS / (plane.getWidth() * fit), tolY = SNAP_PIXELS / (plane.getHeight() * fit);
                        for (double guide : GUIDES) {
                            if (Math.abs(x - guide) < tolX) { x = guide; tolX = 0;
                                double gx = plane.getX() + guide * plane.getWidth();
                                snapLines.add(new Line2D.Double(gx, plane.getY(), gx, plane.getMaxY())); }
                            if (Math.abs(y - guide) < tolY) { y = guide; tolY = 0;
                                double gy = plane.getY() + guide * plane.getHeight();
                                snapLines.add(new Line2D.Double(plane.getX(), gy, plane.getMaxX(), gy)); }
                        }
                    }
                    x = Math.max(0, Math.min(1, x)); y = Math.max(0, Math.min(1, y));
                    setNumbers("x", Math.round(x * 1000) / 1000.0, "y", Math.round(y * 1000) / 1000.0);
                }
            };
            addMouseListener(mouse); addMouseMotionListener(mouse);
            key("LEFT", -1, 0, 1); key("RIGHT", 1, 0, 1); key("UP", 0, -1, 1); key("DOWN", 0, 1, 1);
            key("shift LEFT", -1, 0, 5); key("shift RIGHT", 1, 0, 5); key("shift UP", 0, -1, 5); key("shift DOWN", 0, 1, 5);
            scaleKey("PLUS", 1.05); scaleKey("EQUALS", 1.05); scaleKey("ADD", 1.05);
            scaleKey("MINUS", 1 / 1.05); scaleKey("SUBTRACT", 1 / 1.05);
        }
        private void key(String stroke, int dx, int dy, int steps) {
            String name = "nudge " + stroke;
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(stroke), name);
            getActionMap().put(name, new AbstractAction() {
                @Override public void actionPerformed(ActionEvent event) {
                    if (selectedCharge() == null) return;
                    double step = .005 * steps;
                    setNumbers("x", Math.max(0, Math.min(1, round(number("x") + dx * step, .001))),
                        "y", Math.max(0, Math.min(1, round(number("y") + dy * step, .001))));
                }
            });
        }
        private void scaleKey(String stroke, double factor) {
            String name = "scale " + stroke;
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(stroke), name);
            getActionMap().put(name, new AbstractAction() {
                @Override public void actionPerformed(ActionEvent event) {
                    if (selectedCharge() == null) return;
                    setNumbers("scale", Math.max(.005, Math.min(2, round(number("scale") * factor, .005))));
                }
            });
        }
        private double fit() {
            return Math.min(getWidth() / (double)imageWidth, getHeight() / (double)imageHeight);
        }
        private Rectangle displayBounds() {
            double fit = fit();
            int w = Math.max(1, (int)Math.round(imageWidth * fit));
            int h = Math.max(1, (int)Math.round(imageHeight * fit));
            return new Rectangle((getWidth() - w) / 2, (getHeight() - h) / 2, w, h);
        }
        private AffineTransform toScreen() {
            Rectangle display = displayBounds();
            AffineTransform tx = AffineTransform.getTranslateInstance(display.x, display.y);
            tx.scale(display.width / (double)imageWidth, display.height / (double)imageHeight);
            return tx;
        }
        private Point2D logical(java.awt.Point point) {
            Rectangle display = displayBounds();
            double x=(point.x-display.x)*(double)imageWidth/display.width;
            double y=(point.y-display.y)*(double)imageHeight/display.height;
            return new Point2D.Double(x,y);
        }
        private List<Shape> outlines(HeraldryCharge charge) {
            try {
                return HeraldryRenderer.getPlacementOutlines(library.get(), charge, form, imageWidth, imageHeight);
            } catch (RuntimeException ex) { return List.of(); }
        }
        /** Logical anchor: the normalized x/y centre of the charge or its arrangement. */
        private Point2D anchor(HeraldryCharge charge) {
            Rectangle2D plane = HeraldryRenderer.getLayerPlane(library.get(),charge.resource, form, imageWidth, imageHeight);
            return new Point2D.Double(plane.getX() + charge.x * plane.getWidth(), plane.getY() + charge.y * plane.getHeight());
        }
        /** Front-most charge under the point; the current selection and smaller charges come first. */
        private HeraldryCharge hit(Point2D point, HeraldryCharge current) {
            if (selected == null || !library.get().definitionIds().contains(selected)) return null;
            if (current != null && contains(current, point)) return current;
            List<HeraldryCharge> all = new ArrayList<>(library.get().definition(selected).charges);
            java.util.Collections.reverse(all);
            for (boolean ordinaries : new boolean[]{false, true})
                for (HeraldryCharge charge : all)
                    if ((library.get().isOrdinary(charge.resource)) == ordinaries && contains(charge, point)) return charge;
            return null;
        }
        private boolean contains(HeraldryCharge charge, Point2D point) {
            if (library.get().isOrdinary(charge.resource))
                return HeraldryRenderer.createMaskShape(form,imageWidth,imageHeight).contains(point);
            if (form == HeraldryRenderer.Form.SHIELD
                    && !HeraldryRenderer.createMaskShape(form, imageWidth, imageHeight).contains(point)) return false;
            for (Shape shape : outlines(charge)) if (shape.contains(point)) return true;
            return false;
        }
        /** Screen-space handle corners 0-3 (clockwise from top left) and the rotation handle 4. */
        private Point2D[] handles(HeraldryCharge charge) {
            List<Shape> shapes = outlines(charge);
            if (shapes.isEmpty()) return null;
            AffineTransform screen = toScreen();
            Point2D[] corners = new Point2D[4];
            if (shapes.size() == 1) {
                PathIterator it = shapes.get(0).getPathIterator(null);
                double[] c = new double[6];
                for (int i = 0; i < 4 && !it.isDone(); it.next()) {
                    int type = it.currentSegment(c);
                    if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) corners[i++] = screen.transform(new Point2D.Double(c[0], c[1]),null);
                }
                if (corners[3] == null) return null;
            } else {
                Rectangle2D union = null;
                for (Shape shape : shapes) {
                    Rectangle2D b = screen.createTransformedShape(shape).getBounds2D();
                    union = union == null ? b : union.createUnion(b);
                }
                Rectangle2D view = new Rectangle2D.Double(0, 0, getWidth(), getHeight()).createIntersection(union);
                corners[0] = new Point2D.Double(view.getX(), view.getY());
                corners[1] = new Point2D.Double(view.getMaxX(), view.getY());
                corners[2] = new Point2D.Double(view.getMaxX(), view.getMaxY());
                corners[3] = new Point2D.Double(view.getX(), view.getMaxY());
            }
            double cx = 0, cy = 0;
            for (Point2D p : corners) { cx += p.getX() / 4; cy += p.getY() / 4; }
            double tx = (corners[0].getX() + corners[1].getX()) / 2, ty = (corners[0].getY() + corners[1].getY()) / 2;
            double dx = tx - cx, dy = ty - cy, length = Math.hypot(dx, dy);
            if (length < 1) { dx = 0; dy = -1; length = 1; }
            Point2D rotate = new Point2D.Double(tx + dx / length * ROTATE_OFFSET, ty + dy / length * ROTATE_OFFSET);
            return new Point2D[]{corners[0], corners[1], corners[2], corners[3], rotate};
        }
        private int handleAt(HeraldryCharge charge, java.awt.Point point) {
            Point2D[] handles = handles(charge);
            if (handles == null) return -1;
            for (int i = 4; i >= 0; i--) if (handles[i].distance(point) <= HANDLE) return i;
            return -1;
        }
        void refresh() {
            if (selected == null) { image = null; repaint(); return; }
            HeraldryLibrary snapshot = library.get();
            if (!snapshot.definitionIds().contains(selected)) return;
            String id = selected;
            image = new PreparedImageIcon(() -> HeraldryDefinitionPanel.this.renderer.requestDisplay(snapshot,
                new HeraldryAttribution(HeraldryAttribution.Style.PLAIN, id), form, imageWidth, imageHeight), this);
            repaint();
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (image == null) return;
            Rectangle display = displayBounds();
            Graphics2D g = (Graphics2D)graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.translate(display.x, display.y);
                g.scale(display.width / (double)imageWidth, display.height / (double)imageHeight);
                image.paintIcon(this, g, 0, 0);
            } finally { g.dispose(); }
            HeraldryCharge current = selectedCharge();
            if (current == null) return;
            Graphics2D o = (Graphics2D)graphics.create();
            try {
                o.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                AffineTransform screen = toScreen();
                if (showGuides) {
                    Rectangle2D plane = HeraldryRenderer.getLayerPlane(library.get(),current.resource, form, imageWidth, imageHeight);
                    o.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{2f, 4f}, 0f));
                    o.setColor(new Color(255, 255, 255, 70));
                    for (double guide : GUIDES) {
                        double gx = plane.getX() + guide * plane.getWidth(), gy = plane.getY() + guide * plane.getHeight();
                        o.draw(screen.createTransformedShape(new Line2D.Double(gx, plane.getY(), gx, plane.getMaxY())));
                        o.draw(screen.createTransformedShape(new Line2D.Double(plane.getX(), gy, plane.getMaxX(), gy)));
                    }
                    o.setColor(GUIDE); o.setStroke(new BasicStroke(1.5f));
                    for (Line2D line : snapLines) o.draw(screen.createTransformedShape(line));
                }
                List<Shape> shapes = outlines(current);
                BasicStroke dash = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{4f, 3f}, 0f);
                for (Shape shape : shapes) {
                    Shape s = screen.createTransformedShape(shape);
                    o.setColor(SHADOW); o.setStroke(new BasicStroke(3f)); o.draw(s);
                    o.setColor(shapes.size() == 1 ? SELECTION : OTHER); o.setStroke(dash); o.draw(s);
                }
                Point2D[] handles = handles(current);
                if (handles == null) return;
                if (shapes.size() > 1) {
                    Shape box = new java.awt.geom.Rectangle2D.Double(handles[0].getX(), handles[0].getY(),
                        handles[2].getX() - handles[0].getX(), handles[2].getY() - handles[0].getY());
                    o.setColor(SHADOW); o.setStroke(new BasicStroke(3f)); o.draw(box);
                    o.setColor(SELECTION); o.setStroke(dash); o.draw(box);
                }
                Point2D top = new Point2D.Double((handles[0].getX() + handles[1].getX()) / 2, (handles[0].getY() + handles[1].getY()) / 2);
                o.setStroke(new BasicStroke(1.5f));
                o.setColor(SHADOW); o.draw(new Line2D.Double(top, handles[4]));
                o.setColor(SELECTION); o.draw(new Line2D.Double(top, handles[4]));
                for (int i = 0; i < 4; i++) {
                    Rectangle2D square = new Rectangle2D.Double(handles[i].getX() - HANDLE / 2.0, handles[i].getY() - HANDLE / 2.0, HANDLE, HANDLE);
                    o.setColor(SELECTION); o.fill(square); o.setColor(SHADOW); o.draw(square);
                }
                Shape knob = new Ellipse2D.Double(handles[4].getX() - HANDLE / 2.0 - 1, handles[4].getY() - HANDLE / 2.0 - 1, HANDLE + 2, HANDLE + 2);
                o.setColor(SELECTION); o.fill(knob); o.setColor(SHADOW); o.draw(knob);
                Point2D a = screen.transform(anchor(current), null);
                o.setColor(SHADOW); o.draw(new Line2D.Double(a.getX() - 5, a.getY(), a.getX() + 5, a.getY()));
                o.draw(new Line2D.Double(a.getX(), a.getY() - 5, a.getX(), a.getY() + 5));
                o.setColor(SELECTION); o.setStroke(new BasicStroke(1f));
                o.draw(new Line2D.Double(a.getX() - 4, a.getY(), a.getX() + 4, a.getY()));
                o.draw(new Line2D.Double(a.getX(), a.getY() - 4, a.getX(), a.getY() + 4));
            } finally { o.dispose(); }
        }
    }

    /** Tracks the viewport width, so labels and controls never disappear behind a horizontal edge. */
    private static final class ScrollablePanel extends JPanel implements Scrollable {
        ScrollablePanel(java.awt.LayoutManager layout) { super(layout); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return visible.height - 32; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
