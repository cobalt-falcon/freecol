/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.tools;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.PreparedImageIcon;
import net.sf.freecol.client.gui.images.HeraldryImages;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.client.gui.panel.*;
import net.sf.freecol.client.gui.plaf.FreeColLookAndFeel;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ResourceManager;

/** Standalone resource authoring, sharing its renderer and attribution panel with the game. */
public final class HeraldryEditor extends JFrame {
    private final Path directory;
    private final HeraldryRenderer renderer = new HeraldryRenderer(new ImageCache());
    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel status = new JLabel(" ");
    private final JButton save = new JButton(Messages.message("save"));
    private final JButton undo = new JButton(Messages.message("heraldry.undo"));
    private final JButton redo = new JButton(Messages.message("heraldry.redo"));
    /** Complete document states; one entry per user gesture (continuous edits are coalesced). */
    private final java.util.Deque<State> undoStates = new java.util.ArrayDeque<>(), redoStates = new java.util.ArrayDeque<>();
    private static final int HISTORY = 200;
    private static final long COALESCE_MILLIS = 1200;
    private java.util.Set<String> lastKeys = java.util.Set.of();
    private long lastChange;
    private boolean breakCoalescing = true, inGesture;
    private State saved;
    private final Map<String,byte[]> loaded = new java.util.HashMap<>();
    private HeraldryLibrary catalog;
    private Properties definitions, flags, arms;
    private HeraldryDefinitionPanel definitionPanel;
    private AttributionTab flagsTab, armsTab;
    private boolean dirty, valid = true;
    /** The mod being edited, or null for the base game. */
    private final String target;
    /** The catalog below the edited mod (the base game), or null. */
    private final HeraldryLibrary parent;
    /** The layers this editor reads: the base game and the edited mod. */
    private final List<FreeColDataFile> layers;
    /** Called after a successful save (the game reloads its images). */
    private Runnable onSaved = () -> {};
    /** Per entry kind, the entries of the parent catalog. */
    private final Map<String, Map<String, String>> parentEntries = new java.util.HashMap<>();

    public HeraldryEditor(Path directory, HeraldryLibrary catalog) throws IOException {
        this(directory, catalog, null, null, null);
    }

    /**
     * Edit the heraldry of the base game or of one mod.
     *
     * @param directory The heraldry folder that is written.
     * @param catalog The catalog to edit (base game, plus the mod).
     * @param target The mod identifier, or null for the base game.
     * @param parent The base game catalog when editing a mod.
     * @param layers The layers read, for reloading; null for the
     *     layers of the resource manager.
     */
    public HeraldryEditor(Path directory, HeraldryLibrary catalog, String target,
                          HeraldryLibrary parent, List<FreeColDataFile> layers) throws IOException {
        super(Messages.message("heraldry.editor.title"));
        this.directory = directory;
        this.target = target;
        this.parent = parent;
        this.layers = layers;
        if (parent != null) {
            parentEntries.put("definition", HeraldryLibrary.entries(parent.definitionsProperties(), true));
            parentEntries.put("flag", HeraldryLibrary.entries(parent.flagsProperties(), false));
            parentEntries.put("arms", HeraldryLibrary.entries(parent.armsProperties(), false));
        }
        accept(catalog); captureDisk();
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 6));
        JPanel header = new JPanel(new MigLayout("fillx, wrap 1, ins 0", "[grow,fill]", ""));
        header.setOpaque(false);
        JLabel title = new JLabel(Messages.message("heraldry.editor.title"));
        title.setFont(FontLibrary.getScaledFont("header-plain-large", title.getText()));
        header.add(new FreeColScrollLabel(title,"regular",52,300),"align center");
        header.add(targetBar(), "growx");
        root.add(header, BorderLayout.NORTH);
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        if (target != null) {
            // A mod is edited: the whole window says so in the mod's colour.
            root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(6, 6, 6, 6, modColor(target)),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));
            setTitle(Messages.message("heraldry.editor.title") + " \u2013 " + modName(target));
        }
        definitionPanel = new HeraldryDefinitionPanel(()->this.catalog,renderer,this::definitionsChanged,this::renameDefinition,this::deleteDefinition);
        definitionPanel.onGesture(begin->{inGesture=begin;breakCoalescing=true;lastKeys=java.util.Set.of();});
        definitionPanel.setDecorator((label,id)->decorate(label,"definition",id));
        flagsTab = new AttributionTab(false); armsTab = new AttributionTab(true);
        tabs.addTab(m("heraldry.definitions"),definitionPanel);tabs.addTab(m("heraldry.flagAttributions"),flagsTab);tabs.addTab(m("heraldry.armsAttributions"),armsTab);
        tabs.addChangeListener(e->{if(tabs.getSelectedComponent()==flagsTab)flagsTab.refresh();else if(tabs.getSelectedComponent()==armsTab)armsTab.refresh();});
        // The tabs absorb a smaller window without pushing the commands out of view.
        root.add(tabs, BorderLayout.CENTER);
        JPanel commands = new JPanel(new MigLayout("ins 0", "[grow,fill][][][][][]", ""));commands.setOpaque(false);
        commands.add(status,"growx, wmin 0");commands.add(undo);commands.add(redo);commands.add(save,"gapleft 16");
        undo.setToolTipText(m("heraldry.undo.tip"));redo.setToolTipText(m("heraldry.redo.tip"));save.setToolTipText(m("heraldry.save.tip"));
        undo.addActionListener(e->undo());redo.addActionListener(e->redo());
        JButton reload=new JButton(m("heraldry.reload"));commands.add(reload);
        JButton close=new JButton(m("close"));commands.add(close);root.add(commands, BorderLayout.SOUTH);
        save.addActionListener(e->{try{saveDocument();}catch(IOException|IllegalArgumentException ex){error(ex.getMessage());}});
        reload.addActionListener(e->{if(confirmDiscard())try{reloadDocument();}catch(IOException|IllegalArgumentException ex){error(ex.getMessage());}});
        close.addActionListener(e->{if(confirmDiscard())dispose();});
        addWindowListener(new WindowAdapter(){@Override public void windowClosing(WindowEvent e){if(confirmDiscard())dispose();}});
        bind(root,"ctrl Z","undo",this::undo);bind(root,"ctrl Y","redo",this::redo);bind(root,"ctrl shift Z","redo",this::redo);
        bind(root,"ctrl S","save",()->{if(save.isEnabled())save.doClick();});
        bind(root,"DELETE","deleteCharge",()->{
            Component focus=java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if(tabs.getSelectedComponent()==definitionPanel&&!(focus instanceof javax.swing.text.JTextComponent))definitionPanel.removeSelectedCharge();});
        setContentPane(root);
        fitToScreen(getGraphicsConfiguration(), null);
        updateStatus();
    }

    private void fitToScreen(GraphicsConfiguration screen, Rectangle previousBounds) {
        Rectangle usable = screen.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(screen);
        usable.x += insets.left;
        usable.y += insets.top;
        usable.width -= insets.left + insets.right;
        usable.height -= insets.top + insets.bottom;
        Dimension minimum = new Dimension(Math.min(900, usable.width), Math.min(600, usable.height));
        setMinimumSize(minimum);
        int width = Math.min(usable.width, previousBounds == null ? 1200 : Math.max(minimum.width, previousBounds.width));
        int height = Math.min(usable.height, previousBounds == null ? 820 : Math.max(minimum.height, previousBounds.height));
        int x = previousBounds == null ? usable.x + (usable.width - width) / 2
            : Math.max(usable.x, Math.min(previousBounds.x, usable.x + usable.width - width));
        int y = previousBounds == null ? usable.y + (usable.height - height) / 2
            : Math.max(usable.y, Math.min(previousBounds.y, usable.y + usable.height - height));
        setBounds(x, y, width, height);
    }
    private static String m(String key){return Messages.message(key);}
    public HeraldryLibrary getCatalog(){return catalog;}
    public boolean isDirty(){return dirty;}
    private void accept(HeraldryLibrary value){entryCache.clear();catalog=value;definitions=value.definitionsProperties();flags=value.flagsProperties();arms=value.armsProperties();valid=true;saved=state();}
    private static void bind(JComponent root,String stroke,String name,Runnable action){
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),name);
        root.getActionMap().put(name,new AbstractAction(){@Override public void actionPerformed(java.awt.event.ActionEvent e){action.run();}});
    }
    /** An immutable snapshot of the three edited documents. */
    private static final class State {
        final Properties definitions, flags, arms;
        State(Properties d,Properties f,Properties a){definitions=HeraldryLibrary.copy(d);flags=HeraldryLibrary.copy(f);arms=HeraldryLibrary.copy(a);}
        boolean same(State o){return o!=null&&definitions.equals(o.definitions)&&flags.equals(o.flags)&&arms.equals(o.arms);}
    }
    private State state(){return new State(definitions,flags,arms);}
    private static java.util.Set<String> diff(Properties a,Properties b){
        java.util.Set<String> keys=new java.util.TreeSet<>();
        for(String k:a.stringPropertyNames())if(!java.util.Objects.equals(a.getProperty(k),b.getProperty(k)))keys.add(k);
        for(String k:b.stringPropertyNames())if(!a.containsKey(k))keys.add(k);
        return keys;
    }
    /**
     * Records the state before a change. A gesture (mouse press to release, or one
     * command) is one step; outside gestures, quick repeated edits of overlapping
     * properties (spinner repeats, arrow keys) are merged into one step.
     */
    private boolean record(Properties d,Properties f,Properties a){
        java.util.Set<String> keys=new java.util.TreeSet<>(diff(definitions,d));
        for(String k:diff(flags,f))keys.add("flag:"+k);for(String k:diff(arms,a))keys.add("arms:"+k);
        if(keys.isEmpty())return false;
        long now=System.currentTimeMillis();
        boolean overlapping=!java.util.Collections.disjoint(keys,lastKeys);
        boolean merge=!breakCoalescing&&!undoStates.isEmpty()&&(inGesture||(overlapping&&now-lastChange<=COALESCE_MILLIS));
        if(!merge){undoStates.push(state());while(undoStates.size()>HISTORY)undoStates.removeLast();}
        breakCoalescing=false;lastChange=now;redoStates.clear();
        java.util.Set<String> union=new java.util.TreeSet<>(merge?lastKeys:java.util.Set.of());union.addAll(keys);lastKeys=union;
        return true;
    }
    public boolean canUndo(){return !undoStates.isEmpty();}
    public boolean canRedo(){return !redoStates.isEmpty();}
    public void undo(){if(undoStates.isEmpty())return;redoStates.push(state());restore(undoStates.pop());}
    public void redo(){if(redoStates.isEmpty())return;undoStates.push(state());restore(redoStates.pop());}
    private void restore(State s){
        breakCoalescing=true;inGesture=false;lastKeys=java.util.Set.of();
        definitions=HeraldryLibrary.copy(s.definitions);flags=HeraldryLibrary.copy(s.flags);arms=HeraldryLibrary.copy(s.arms);
        changed(true);
    }
    private void definitionsChanged(Properties value){if(!record(value,flags,arms))return;definitions=value;changed(false);}
    private void changed(boolean refreshDefinitions){
        entryCache.clear();
        dirty=!state().same(saved);
        try{catalog=catalog.rebuild(definitions,flags,arms);valid=true;updateStatus();
            if(definitionPanel!=null){if(refreshDefinitions)definitionPanel.reload();else definitionPanel.refreshPreview();}
            if(flagsTab!=null){flagsTab.ids.repaint();if(tabs.getSelectedComponent()==flagsTab)flagsTab.refresh();}
            if(armsTab!=null){armsTab.ids.repaint();if(tabs.getSelectedComponent()==armsTab)armsTab.refresh();}
        }catch(IllegalArgumentException ex){valid=false;status.setText(ex.getMessage());save.setEnabled(false);undo.setEnabled(canUndo());redo.setEnabled(canRedo());}
    }
    private void updateStatus(){save.setEnabled(dirty&&valid);undo.setEnabled(canUndo());redo.setEnabled(canRedo());status.setText(m(dirty?"heraldry.unsaved":"heraldry.saved"));}
    private boolean confirmDiscard(){return !dirty||JOptionPane.showConfirmDialog(this,m("heraldry.discard"),m("heraldry.editor.title"),JOptionPane.YES_NO_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.YES_OPTION;}
    private void error(String text){status.setText(text);JOptionPane.showMessageDialog(this,text,m("heraldry.error"),JOptionPane.ERROR_MESSAGE);}
    private void captureDisk()throws IOException{for(String name:new String[]{"definitions.properties","flags.properties","coats-of-arms.properties"}){Path p=directory.resolve(name);loaded.put(name,Files.exists(p)?Files.readAllBytes(p):null);}}
    /** Writes configuration only; never reads or writes an active savegame. */
    public void saveDocument()throws IOException{
        if(!valid)throw new IllegalArgumentException(m("heraldry.invalidDocument"));
        HeraldryLibrary validated = catalog.rebuild(definitions,flags,arms);
        for(var entry:loaded.entrySet()){Path p=directory.resolve(entry.getKey());byte[] now=Files.exists(p)?Files.readAllBytes(p):null;if(!Arrays.equals(now,entry.getValue()))throw new IOException(m("heraldry.externalChange"));}
        validated.saveCatalog(directory, parent);
        captureDisk();saved=state();dirty=false;updateStatus();HeraldryImages.reload();
        onSaved.run();
    }
    public void reloadDocument()throws IOException{
        List<FreeColDataFile> layers;
        if (this.layers != null) {
            layers = this.layers;
        } else {
            layers = new ArrayList<>(ResourceManager.getDataFiles());
            layers.add(new FreeColDataFile(directory.toAbsolutePath().getParent().toFile()));
        }
        HeraldryLibrary value=HeraldryLibrary.load(layers);accept(value);captureDisk();dirty=false;
        undoStates.clear();redoStates.clear();breakCoalescing=true;
        definitionPanel.reload();flagsTab.refresh();armsTab.refresh();updateStatus();
    }
    public void renameDefinition(String oldId,String newId){
        try{
            HeraldryAttribution.validateId(newId);
            if(oldId.equals(newId))return;
            if(!catalog.definitionIds().contains(oldId)||catalog.definitionIds().contains(newId))throw new IllegalArgumentException(m("heraldry.duplicateId"));
            Properties next=HeraldryLibrary.copy(definitions),nextFlags=HeraldryLibrary.copy(flags),nextArms=HeraldryLibrary.copy(arms);
            for(String key:new TreeSet<>(next.stringPropertyNames()))if(key.startsWith(oldId+".")){String value=next.getProperty(key);next.remove(key);next.setProperty(newId+key.substring(oldId.length()),value);}
            next.setProperty(oldId+".deleted","true");
            for(Properties p:List.of(nextFlags,nextArms))for(String key:p.stringPropertyNames())if(key.contains(".field.")&&oldId.equals(p.getProperty(key)))p.setProperty(key,newId);
            catalog.rebuild(next,nextFlags,nextArms);
            breakCoalescing=true;record(next,nextFlags,nextArms);
            definitions=next;flags=nextFlags;arms=nextArms;changed(true);definitionPanel.selectDefinition(newId);
        }catch(IllegalArgumentException ex){error(ex.getMessage());}
    }
    public void deleteDefinition(String id){
        List<String> users=new ArrayList<>();
        for(Properties p:List.of(flags,arms))for(String key:p.stringPropertyNames())if(key.contains(".field.")&&id.equals(p.getProperty(key)))users.add(key);
        if(!users.isEmpty()){error(m("heraldry.inUse")+" "+String.join(", ",users));return;}
        if(JOptionPane.showConfirmDialog(this,m("heraldry.deleteConfirm")+" "+id,m("heraldry.editor.title"),JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        Properties next=HeraldryLibrary.copy(definitions);
        next.keySet().removeIf(k->k.toString().startsWith(id+"."));next.setProperty(id+".deleted","true");
        breakCoalescing=true;record(next,flags,arms);definitions=next;changed(true);
    }
    private final class AttributionTab extends JPanel {
        final boolean shield;
        final DefaultListModel<String> model=new DefaultListModel<>();
        final JList<String> ids=new JList<>(model);
        final HeraldryAttributionPanel editor;
        boolean adjusting;
        AttributionTab(boolean shield){
            super(new MigLayout("fill, ins 8","[240!,fill][grow,fill]","[grow,fill]"));this.shield=shield;setOpaque(false);
            var form=shield?HeraldryRenderer.Form.SHIELD:HeraldryRenderer.Form.FLAG;
            editor=new HeraldryAttributionPanel(()->catalog,renderer,form,catalog.attribution("default",shield));
            ids.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            ids.setCellRenderer(new DefaultListCellRenderer(){
                @Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus){
                    JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);
                    if(value instanceof String){HeraldryLibrary snapshot=catalog;HeraldryAttribution a=snapshot.attribution((String)value,shield);label.setIcon(new PreparedImageIcon(()->renderer.requestDisplay(snapshot,a,form,72,48),list));decorate(label,shield?"arms":"flag",(String)value);}return label;
                }});
            add(new JScrollPane(ids),"grow");add(editor,"grow");
            ids.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&!adjusting&&ids.getSelectedValue()!=null){adjusting=true;try{editor.refresh(catalog.attribution(ids.getSelectedValue(),shield));}finally{adjusting=false;}}});
            editor.onChange(a->{if(adjusting||ids.getSelectedValue()==null)return;Properties target=HeraldryLibrary.copy(shield?arms:flags);String id=ids.getSelectedValue();target.keySet().removeIf(k->k.toString().startsWith(id+"."));target.setProperty(id+".style",a.getStyle().id);for(int i=0;i<a.getFields().size();i++)target.setProperty(id+".field."+(i+1),a.getFields().get(i));
                breakCoalescing=true;if(!record(definitions,shield?flags:target,shield?target:arms))return;if(shield)arms=target;else flags=target;changed(false);});
            refresh();
        }
        void refresh(){
            if(adjusting)return;adjusting=true;
            try{String id=ids.getSelectedValue();model.clear();for(String key:catalog.attributions(shield).keySet())model.addElement(key);if(id!=null&&model.contains(id))ids.setSelectedValue(id,true);else if(!model.isEmpty())ids.setSelectedIndex(0);if(ids.getSelectedValue()!=null){editor.refresh(catalog.attribution(ids.getSelectedValue(),shield));}ids.repaint();}
            finally{adjusting=false;}
        }
    }
    /** Resource-only bootstrap: no FreeColClient, server, active game or save involved. */
    // --- Layers: base game or a mod

    /** A stable colour per mod, used for its borders and labels. */
    public static java.awt.Color modColor(String modId) {
        return net.sf.freecol.client.gui.panel.Utility.getModColor(modId);
    }

    private static String modName(String modId) {
        FreeColModFile mod = FreeColModFile.getFreeColModFile(modId);
        return (mod == null) ? modId : mod.getDisplayName() + " " + mod.getVersion();
    }

    /** The current entries of the edited documents for one kind. */
    private Map<String, String> currentEntries(String kind) {
        switch (kind) {
        case "definition": return HeraldryLibrary.entries(definitions, true);
        case "flag": return HeraldryLibrary.entries(flags, false);
        default: return HeraldryLibrary.entries(arms, false);
        }
    }

    private final Map<String, Map<String, String>> entryCache = new java.util.HashMap<>();

    /**
     * Mark a list entry that belongs to the edited mod: a bar in the mod's
     * colour, and the mod name; "changed" when the mod alters an entry
     * of the base game.  Base game entries stay as they are.
     */
    private void decorate(JLabel label, String kind, String id) {
        if (target == null || parent == null) return;
        Map<String, String> mine = entryCache.computeIfAbsent(kind, this::currentEntries);
        Map<String, String> below = parentEntries.get(kind);
        String value = mine.get(id), base = below.get(id);
        if (value == null || value.equals(base)) return;
        java.awt.Color color = modColor(target);
        label.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 6, 0, 0, color),
            BorderFactory.createEmptyBorder(0, 4, 0, 0)));
        String tag = (base == null) ? modName(target)
            : Messages.message(net.sf.freecol.common.model.StringTemplate
                .template("heraldry.layer.changes").addName("%mod%", modName(target)));
        label.setText("<html>" + label.getText() + " <font color='#"
            + String.format("%06x", color.getRGB() & 0xffffff) + "'>[" + tag + "]</font></html>");
    }

    /** The row that tells and chooses what is edited: base game or a mod. */
    private JPanel targetBar() {
        JPanel bar = new JPanel(new MigLayout("ins 0", "[][grow,fill]", ""));
        bar.setOpaque(false);
        List<String> ids = new ArrayList<>();
        ids.add("");
        for (FreeColModFile mod : FreeColModFile.getModsList()) {
            if (new java.io.File(mod.getPath()).isDirectory()) ids.add(mod.getId());
        }
        JComboBox<String> choice = new JComboBox<>(ids.toArray(new String[0]));
        choice.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int i, boolean selected, boolean focus) {
                JLabel l = (JLabel)super.getListCellRendererComponent(list, value, i, selected, focus);
                String id = (String)value;
                if (id == null || id.isEmpty()) {
                    l.setText(m("heraldry.layer.base"));
                } else {
                    l.setText(modName(id));
                    l.setBorder(BorderFactory.createMatteBorder(0, 6, 0, 0, modColor(id)));
                }
                return l;
            }
        });
        choice.setSelectedItem(target == null ? "" : target);
        choice.setEnabled(layers != null);
        choice.addActionListener(e -> {
            String chosen = (String)choice.getSelectedItem();
            String now = (target == null) ? "" : target;
            if (chosen == null || chosen.equals(now)) return;
            if (!confirmDiscard()) { choice.setSelectedItem(now); return; }
            try {
                HeraldryEditor next = open(chosen.isEmpty() ? null : chosen, onSaved);
                next.fitToScreen(getGraphicsConfiguration(), getBounds());
                dispose();
            } catch (IOException | IllegalArgumentException ex) {
                choice.setSelectedItem(now);
                error(ex.getMessage());
            }
        });
        bar.add(new JLabel(m("heraldry.layer.label")));
        bar.add(choice, "split 2, wmin 220");
        JLabel where = new JLabel(m(target == null ? "heraldry.layer.baseHint" : "heraldry.layer.modHint")
            .replace("%path%", directory.toAbsolutePath().toString()));
        if (target != null) where.setForeground(modColor(target).darker());
        bar.add(where, "gapleft 12, wmin 0");
        return bar;
    }

    /**
     * Open an editor for the base game or one installed mod.  A mod is
     * edited on top of the base game, and saving writes only what the
     * mod changes into its own heraldry folder.
     *
     * @param modId The mod identifier, or null for the base game.
     * @param onSaved Run after each save.
     * @return The visible editor.
     * @exception IOException if the heraldry can not be read.
     */
    public static HeraldryEditor open(String modId, Runnable onSaved) throws IOException {
        FreeColDataFile base = new FreeColDataFile(FreeColDirectories.getBaseDirectory());
        List<FreeColDataFile> layers = new ArrayList<>();
        layers.add(base);
        HeraldryLibrary parent = null;
        Path target = FreeColDirectories.getBaseDirectory().toPath().resolve("heraldry");
        if (modId != null) {
            FreeColModFile mod = FreeColModFile.getFreeColModFile(modId);
            if (mod == null) throw new IOException("Missing mod: " + modId);
            java.io.File dir = new java.io.File(mod.getPath());
            if (!dir.isDirectory()) throw new IOException("Heraldry editing requires an unpacked mod directory: " + dir);
            parent = HeraldryLibrary.load(List.of(base));
            layers.add(mod);
            target = dir.toPath().resolve("heraldry");
        }
        HeraldryLibrary library = HeraldryLibrary.load(layers);
        HeraldryEditor editor = new HeraldryEditor(target, library, modId, parent, layers);
        editor.onSaved = (onSaved == null) ? () -> {} : onSaved;
        editor.setVisible(true);
        return editor;
    }

    /**
     * Open the editor from the running game.  After a save the game
     * reloads its heraldry and images, so changes show at once.
     *
     * @param client The {@code FreeColClient}.
     */
    public static void openInGame(net.sf.freecol.client.FreeColClient client) {
        try {
            open(null, () -> reloadInGame(client));
        } catch (IOException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage(), m("heraldry.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Make the running game use the saved heraldry. */
    private static void reloadInGame(net.sf.freecol.client.FreeColClient client) {
        HeraldryImages.reload();
        if (client.getGame() != null) client.getGame().getSpecification().resetHeraldryLibrary();
        var server = client.getFreeColServer();
        if (server != null && server.getGame() != null) server.getGame().getSpecification().resetHeraldryLibrary();
        client.getGUI().reloadResources();
    }

    public static void main(String[] args)throws Exception{
        try { launch(args); }
        catch (Exception ex) {
            ex.printStackTrace();
            if (!java.awt.GraphicsEnvironment.isHeadless() && !Arrays.asList(args).contains("--validate"))
                JOptionPane.showMessageDialog(null, ex.getMessage(), "FreeCol Heraldry Editor", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }
    private static void launch(String[] args)throws Exception{
        if (Arrays.asList(args).contains("--help")) {
            System.out.println("HeraldryEditor [--data-dir PATH] [--locale CODE] [--mod DIRECTORY] [--validate]");
            return;
        }
        String data="data",locale="en";
        boolean validateOnly = false;
        Path modTarget = null;
        List<FreeColDataFile> mods=new ArrayList<>();
        for(int i=0;i<args.length;i++)switch(args[i]){
            case "--data-dir":data=args[++i];break;
            case "--locale":locale=args[++i];break;
            case "--validate":validateOnly=true;break;
            case "--mod":
                Path path = Path.of(args[++i]).toAbsolutePath();
                if (!Files.isDirectory(path)) throw new IOException("Heraldry editing requires an unpacked mod directory: " + path);
                mods.add(new FreeColDataFile(path.toFile())); modTarget = path.resolve("heraldry"); break;
            default:throw new IllegalArgumentException("Unknown Heraldry Editor argument: "+args[i]);
        }
        String problem=FreeColDirectories.setDataDirectory(data);if(problem!=null)throw new IOException(problem);
        Messages.loadMessageBundle(Messages.getLocale(locale));
        ResourceManager.setBaseData(new FreeColDataFile(FreeColDirectories.getBaseDirectory()));ResourceManager.setTcData(null);ResourceManager.setMods(mods);
        HeraldryLibrary library=HeraldryLibrary.load(ResourceManager.getDataFiles(), ResourceManager.getStaticResourceMapping());
        if (validateOnly) {
            System.out.println("Valid heraldry: " + library.definitionIds().size() + " definitions, "
                + library.attributions(false).size() + " flags, " + library.attributions(true).size() + " coats of arms.");
            return;
        }
        FontLibrary.createMainFont(null);UIManager.setLookAndFeel(new FreeColLookAndFeel());FreeColLookAndFeel.installFont(FontLibrary.getMainFont());FreeColImageBorder.setScaleFactor(1);
        // A mod given as a directory is registered under its own identifier.
        String modId = null;
        if (modTarget != null) {
            FreeColModFile.loadMods();
            FreeColModFile mod = new FreeColModFile(modTarget.getParent().toFile());
            if (FreeColModFile.getFreeColModFile(mod.getId()) == null) FreeColModFile.addModFile(mod);
            modId = mod.getId();
        } else {
            FreeColModFile.loadMods();
        }
        final String chosen = modId;
        SwingUtilities.invokeLater(()->{try{open(chosen, null).setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);}catch(IOException|IllegalArgumentException ex){JOptionPane.showMessageDialog(null,ex.getMessage());}});
    }
}
