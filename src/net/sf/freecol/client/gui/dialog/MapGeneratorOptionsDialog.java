/**
 *  Copyright (C) 2002-2024   The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.client.gui.dialog;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Image;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.FreeCol;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.option.OptionUI;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.option.FileOption;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.option.Option;
import net.sf.freecol.common.option.OptionGroup;


/**
 * The map generator options, in two tabs:
 * <ul>
 * <li><b>Load a map</b>: the maps with their thumbnails, and what to take
 *     from the chosen map besides its terrain (bonuses, rumours,
 *     settlements).</li>
 * <li><b>Generate a new world</b>: the land and terrain generator options
 *     on one page.</li>
 * </ul>
 * The tab chosen when OK is pressed decides: with "Generate" the map file
 * is cleared, with "Load" the chosen map is the map file.  Used by the map
 * editor, by "More map settings" of the new game wizard and, read only,
 * in the game.
 */
public final class MapGeneratorOptionsDialog extends OptionsDialog {

    private static final Logger logger = Logger.getLogger(MapGeneratorOptionsDialog.class.getName());

    private static final Color GOLD = new Color(0xd8, 0xb0, 0x4a);

    /** The option UIs shown, to apply or reset them. */
    private final List<OptionUI> optionUIs = new ArrayList<>();

    /** The two tabs and their pages. */
    private final JToggleButton loadTab, generateTab;
    private final CardLayout pages = new CardLayout();
    private final JPanel pagePanel = new JPanel(this.pages);

    /** The map chosen on the load page. */
    private File selectedMap;


    /**
     * Creates a dialog to set the map generator options of the game.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param editable Whether the options may be edited.
     */
    public MapGeneratorOptionsDialog(FreeColClient freeColClient, JFrame frame,
                                     boolean editable) {
        this(freeColClient, frame, editable,
             freeColClient.getGame().getMapGeneratorOptions());
    }

    /**
     * Creates a map generator options dialog for a given option group,
     * such as the one of a specification for a game not yet started.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param editable Whether the options can be modified.
     * @param group The map generator options {@code OptionGroup}.
     */
    public MapGeneratorOptionsDialog(FreeColClient freeColClient, JFrame frame,
                                     boolean editable, OptionGroup group) {
        super(freeColClient,
              group,
              MapGeneratorOptions.TAG,
              FreeColDirectories.MAP_GENERATOR_OPTIONS_FILE_NAME,
              MapGeneratorOptions.TAG,
              editable);

        final FileOption importFile = importFile(group);
        this.selectedMap = (importFile == null) ? null : importFile.getValue();

        this.loadTab = tab("mapGeneratorOptionsDialog.load", "load");
        this.generateTab = tab("mapGeneratorOptionsDialog.generate", "generate");
        ButtonGroup tabs = new ButtonGroup();
        tabs.add(this.loadTab);
        tabs.add(this.generateTab);
        JPanel tabRow = new JPanel(new MigLayout("insets 0, gap 8px", "[grow, fill][grow, fill]"));
        tabRow.setOpaque(false);
        tabRow.add(this.generateTab);
        tabRow.add(this.loadTab);

        this.pagePanel.setOpaque(false);
        this.pagePanel.add(loadPage(group), "load");
        this.pagePanel.add(generatePage(group), "generate");

        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 0, gap 0 8px"));
        content.setOpaque(false);
        content.add(tabRow, "growx");
        content.add(this.pagePanel, "grow, push");
        setOptionsComponent(content);
        showPage(this.selectedMap != null);
        this.loadTab.setBorder(border(this.loadTab.isSelected()));
        this.generateTab.setBorder(border(this.generateTab.isSelected()));
        if (!isEditable()) {
            this.loadTab.setEnabled(this.selectedMap != null);
            this.generateTab.setEnabled(this.selectedMap == null);
        }
        initialize(frame, List.of());
    }

    private JToggleButton tab(String key, String name) {
        JToggleButton b = new JToggleButton(Messages.message(key));
        b.setName("mapOptions." + name);
        b.setFont(FontLibrary.getScaledFont("normal-bold-normal"));
        b.addActionListener(ae -> showPage("load".equals(name)));
        b.addItemListener(ie -> b.setBorder(border(b.isSelected())));
        b.setFocusPainted(false);
        return b;
    }

    private void showPage(boolean load) {
        (load ? this.loadTab : this.generateTab).setSelected(true);
        this.pages.show(this.pagePanel, load ? "load" : "generate");
    }

    /** Is the load page chosen? */
    private boolean isLoad() {
        return this.loadTab.isSelected();
    }

    // -- The pages --

    /**
     * The load page: the maps, then what to take from the chosen map.
     */
    private JComponent loadPage(OptionGroup group) {
        JPanel page = new JPanel(new MigLayout("wrap 1, fill, insets 0, gap 0 6px"));
        page.setOpaque(false);

        JPanel maps = new JPanel(new MigLayout("wrap 5, insets 4px, gap 6px, fillx",
            "[sg map, grow, fill][sg map, grow, fill][sg map, grow, fill][sg map, grow, fill][sg map, grow, fill]"));
        maps.setOpaque(false);
        ButtonGroup mapGroup = new ButtonGroup();
        List<File> files = new ArrayList<>(FreeColDirectories.getMapFileList(
                getClientOptions().getActiveMods()));
        if (this.selectedMap != null && !files.contains(this.selectedMap)) {
            files.add(0, this.selectedMap);
        }
        for (File f : files) {
            JToggleButton b = makeMapButton(f);
            if (b == null) continue;
            b.setEnabled(isEditable());
            mapGroup.add(b);
            b.addItemListener(ie -> b.setBorder(border(b.isSelected())));
            b.addActionListener(ae -> this.selectedMap = f);
            if (f.equals(this.selectedMap)) b.setSelected(true);
            b.setBorder(border(b.isSelected()));
            maps.add(b, "grow");
        }
        JScrollPane scroll = new JScrollPane(maps);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        page.add(scroll, "grow, push");

        JPanel extras = new JPanel(new MigLayout("wrap 2, insets 0, fillx", "[fill]related[fill]"));
        extras.setOpaque(false);
        OptionGroup imports = sub(group, MapGeneratorOptions.MAPGENERATOROPTIONS_IMPORT);
        if (imports != null) {
            for (Option o : imports.getOptions()) {
                if (MapGeneratorOptions.IMPORT_FILE.equals(o.getId())) continue;
                addOption(extras, o, imports.isEditable());
            }
        }
        page.add(extras, "growx");
        return page;
    }

    /**
     * The generate page: land and terrain generator options together.
     */
    private JComponent generatePage(OptionGroup group) {
        JPanel options = new JPanel(new MigLayout("wrap 2, insets 4px, fillx", "[fill]related[fill, grow]"));
        options.setOpaque(false);
        for (String id : new String[] {
                MapGeneratorOptions.MAPGENERATOROPTIONS_LAND_GENERATOR,
                MapGeneratorOptions.MAPGENERATOROPTIONS_TERRAIN_GENERATOR }) {
            OptionGroup sub = sub(group, id);
            if (sub == null) continue;
            for (Option o : sub.getOptions()) addOption(options, o, sub.isEditable());
        }
        JScrollPane scroll = new JScrollPane(options);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private void addOption(JPanel panel, Option option, boolean groupEditable) {
        @SuppressWarnings("unchecked")
        OptionUI ui = OptionUI.getOptionUI(getGUI(), option, isEditable() && groupEditable);
        if (ui == null) {
            logger.warning("Unknown option type: " + option);
            return;
        }
        JLabel label = ui.getJLabel();
        if (label == null) {
            panel.add(ui.getComponent(), "newline, span");
        } else {
            panel.add(label);
            panel.add(ui.getComponent());
        }
        this.optionUIs.add(ui);
    }

    private static OptionGroup sub(OptionGroup group, String id) {
        return (group.hasOption(id, OptionGroup.class))
            ? group.getOption(id, OptionGroup.class) : null;
    }

    private static FileOption importFile(OptionGroup group) {
        return (group.hasOption(MapGeneratorOptions.IMPORT_FILE, FileOption.class))
            ? group.getOption(MapGeneratorOptions.IMPORT_FILE, FileOption.class) : null;
    }

    private static javax.swing.border.Border border(boolean selected) {
        return (selected)
            ? BorderFactory.createLineBorder(GOLD, 3)
            : BorderFactory.createEmptyBorder(3, 3, 3, 3);
    }

    /**
     * Make a map button for a given map file.
     *
     * @param file The map {@code File}.
     * @return A {@code JToggleButton}, or null if the map is unreadable.
     */
    private JToggleButton makeMapButton(File file) {
        String mapName = file.getName();
        int dot = mapName.lastIndexOf('.');
        if (dot > 0) mapName = mapName.substring(0, dot);
        FreeColSavegameFile savegame;
        try {
            savegame = new FreeColSavegameFile(file);
        } catch (IOException ioe) {
            logger.log(Level.WARNING, "Failed to make save game for: "
                + mapName, ioe);
            return null;
        }
        Image thumbnail = null;
        try {
            thumbnail = ImageIO.read(savegame.getThumbnailInputStream());
        } catch (IOException ioe) {
            logger.log(Level.WARNING, "Failed to read thumbnail for: "
                + mapName, ioe);
        }
        final String key = "freecol.map." + mapName;
        JToggleButton b = new JToggleButton(Messages.containsKey(key)
            ? Messages.message(key) : mapName.replace('_', ' '));
        b.setName("map." + mapName);
        if (thumbnail != null) b.setIcon(new ImageIcon(thumbnail));
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setFocusPainted(false);
        try {
            Properties properties = savegame.getProperties();
            b.setToolTipText(properties.getProperty("map.width")
                + "×" + properties.getProperty("map.height"));
            var required = savegame.getRequiredMods();
            if (!required.isEmpty()) {
                b.setToolTipText(b.getToolTipText() + " · " + Messages.message(StringTemplate
                    .template("mapGeneratorOptionsDialog.requiresMods")
                    .addName("%mods%", required.stream().map(m -> m.getDisplayName() + " (" + m.getVersion() + ")")
                        .collect(java.util.stream.Collectors.joining(", ")))));
            }
        } catch (IOException | javax.xml.stream.XMLStreamException | IllegalArgumentException ioe) {
            logger.log(Level.WARNING, "Failed to read properties for: "
                + mapName, ioe);
        }
        return b;
    }


    // Override OptionsDialog

    /**
     * {@inheritDoc}
     */
    @Override
    protected void applyOptions() {
        for (OptionUI ui : this.optionUIs) ui.updateOption();
        final FileOption importFile = importFile(getGroup());
        if (importFile != null) {
            importFile.setValue((isLoad()) ? this.selectedMap : null);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void resetOptions() {
        for (OptionUI ui : this.optionUIs) ui.reset();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean save(File file) {
        final String EDGE = MapGeneratorOptions.MAXIMUM_DISTANCE_TO_EDGE;
        boolean ok = false;
        try {
            int edge = getGroup().getInteger(EDGE),
                width = getGroup().getInteger(MapGeneratorOptions.MAP_WIDTH);
            if (width >= 4 * edge) {
                ok = true;
            } else {
                getGUI().showErrorPanel(StringTemplate
                    .template("mapGeneratorOptionsDialog.badWidth")
                    .addAmount("%width%", width)
                    .addAmount("%edge%", edge));
                getGroup().setInteger(EDGE, getGroup().getIntegerMinimum(EDGE));
                return false;
            }
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Options in disarray", ex);
        }
        if (!ok) {
            getGUI().showErrorPanel(FreeCol.badFile("error.couldNotSave", file));
            return false;
        }
        return super.save(file);
    }
}
