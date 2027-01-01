/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

package net.sf.freecol.client.gui.panel;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.image.BufferedImage;
import java.net.InetAddress;
import java.util.List;
import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.FreeCol;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.ConnectController;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.plaf.FreeColComboBoxRenderer;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColRules;
import net.sf.freecol.common.metaserver.MetaServerUtils;
import net.sf.freecol.common.metaserver.ServerInfo;
import net.sf.freecol.common.model.NationOptions.Advantages;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.option.MapGeneratorOptions;
import net.sf.freecol.common.option.OptionGroup;


/**
 * Starting a new game, in three steps in the style of the main menu:
 * 1. the player's name and how to play (alone, hosting or joining a
 *    network game, or fetching the server list);
 * 2. the difficulty level, a portrait for each, after the original
 *    Colonization;
 * 3. the national advantages and the rules.
 * Joining a game or fetching the server list ends after step 1.  After
 * step 3 the game is set up as before (nations and players).
 */
public final class NewPanel extends FreeColPanel implements ItemListener {

    private static final Logger logger = Logger.getLogger(NewPanel.class.getName());

    /** The actions for this panel. */
    private static enum NewPanelAction {
        OK,
        CANCEL,
        SINGLE,
        JOIN,
        START,
        META_SERVER,
        SHOW_DIFFICULTY
    };

    /** The steps of the panel. */
    private static final String[] STEPS = { "game", "difficulty", "rules", "world" };

    /**
     * The world customization, after the original Colonization: four
     * columns of three choices.  Each row: category, then the choices as
     * "name:option=value,option=value".  A choice sets a bundle of map
     * generator options; it shows as chosen only while all of them have
     * its values, so any change in the full map generator dialog (say,
     * humidity "very wet") leaves its column without a choice.
     */
    private static final String[][] WORLD = {
        { "landMass",
          "small:" + MapGeneratorOptions.LAND_MASS + "=18",
          "medium:" + MapGeneratorOptions.LAND_MASS + "=25",
          "large:" + MapGeneratorOptions.LAND_MASS + "=40" },
        { "landForm",
          "islands:" + MapGeneratorOptions.LAND_GENERATOR_TYPE + "="
              + MapGeneratorOptions.LAND_GENERATOR_NATURAL_ISLANDS,
          "mixed:" + MapGeneratorOptions.LAND_GENERATOR_TYPE + "="
              + MapGeneratorOptions.LAND_GENERATOR_NATURAL_MIXED,
          "continents:" + MapGeneratorOptions.LAND_GENERATOR_TYPE + "="
              + MapGeneratorOptions.LAND_GENERATOR_NATURAL_CONTINENTS },
        { "temperature",
          "cool:" + MapGeneratorOptions.TEMPERATURE + "=1,"
              + MapGeneratorOptions.MOUNTAIN_NUMBER + "=8",
          "temperate:" + MapGeneratorOptions.TEMPERATURE + "=2,"
              + MapGeneratorOptions.MOUNTAIN_NUMBER + "=10",
          "warm:" + MapGeneratorOptions.TEMPERATURE + "=3,"
              + MapGeneratorOptions.MOUNTAIN_NUMBER + "=20" },
        { "climate",
          "dry:" + MapGeneratorOptions.HUMIDITY + "=35,"
              + MapGeneratorOptions.RIVER_NUMBER + "=10,"
              + MapGeneratorOptions.FOREST_NUMBER + "=30",
          "normal:" + MapGeneratorOptions.HUMIDITY + "=40,"
              + MapGeneratorOptions.RIVER_NUMBER + "=15,"
              + MapGeneratorOptions.FOREST_NUMBER + "=50",
          "wet:" + MapGeneratorOptions.HUMIDITY + "=55,"
              + MapGeneratorOptions.RIVER_NUMBER + "=20,"
              + MapGeneratorOptions.FOREST_NUMBER + "=70" },
    };

    /** The name of a world choice. */
    private static String worldName(int col, int row) {
        return WORLD[col][1 + row].split(":", 2)[0];
    }

    /** The options a world choice sets, in order. */
    private static java.util.Map<String, Integer> worldBundle(int col, int row) {
        final java.util.Map<String, Integer> b = new java.util.LinkedHashMap<>();
        for (String kv : WORLD[col][1 + row].split(":", 2)[1].split(",")) {
            final String[] p = kv.split("=");
            b.put(p[0], Integer.valueOf(p[1]));
        }
        return b;
    }

    private static final Dimension WORLD_CARD = new Dimension(
        150 + 2 * ChoiceCard.GLOW, 102 + 2 * ChoiceCard.GLOW);
    private static final Dimension MODE_CARD = new Dimension(
        270 + 2 * ChoiceCard.GLOW, 40 + 2 * ChoiceCard.GLOW);

    /** Light text on the wooden panel. */
    private static final Color CREAM = new Color(0xf1, 0xe2, 0xbd);
    private static final Color CREAM_SOFT = new Color(0xc9, 0xb6, 0x8f);
    private static final Color GOLD = new Color(0xec, 0xc8, 0x6f);

    private static final Dimension PORTRAIT_CARD = new Dimension(
        116 + 2 * ChoiceCard.GLOW, 170 + 2 * ChoiceCard.GLOW);
    private static final Dimension TEXT_CARD = new Dimension(
        196 + 2 * ChoiceCard.GLOW, 52 + 2 * ChoiceCard.GLOW);

    /**
     * A particular specification to use for the new game.  If not
     * null, the specification box just contains this spec, but if
     * null the user chooses from available specs using the
     * specification box.
     */
    private final Specification fixedSpecification;

    /**
     * The current specification, driven by the contents of the TC box.
     */
    private Specification specification = null;

    /**
     * A current difficulty level, driven by the contents of the
     * difficulty box..  Difficulty levels are relative to the rules,
     * so this can be invalidated by a change to the current
     * specification.
     */
    private OptionGroup difficulty = null;

    /** Field to input the player name. */
    private final JTextField nameBox;

    /** A button group for the main choices. */
    private final ButtonGroup buttonGroup;

    /** The national advantages setting (model of the advantage cards). */
    private final JComboBox<Advantages> advantagesBox;

    /** Start server port number field. */
    private final JTextField serverPortField;

    private final JComboBox<InetAddress> serverAddressBox;

    /** The rules (model of the rules cards). */
    private final JComboBox<FreeColModFile> rulesBox;

    /** The check box to select a public server with. */
    private final JCheckBox publicServer;

    /** The difficulty level (model of the difficulty cards). */
    private final JComboBox<OptionGroup> difficultyBox;

    /** A button to show/edit difficulty level. */
    private final JButton difficultyButton;

    /** Join multiplayer server name selection. */
    private final JTextField joinNameField;

    /** Join multiplayer server port selection. */
    private final JTextField joinPortField;

    /** Server settings, shown when hosting a network game. */
    private final JPanel serverSettings;

    /** Join settings, shown when joining a network game. */
    private final JPanel joinSettings;

    /** The steps. */
    private final CardLayout stepLayout = new CardLayout();
    private final JPanel steps = new JPanel(stepLayout);
    private int step = 0;

    private final JLabel stepTitle = new JLabel("", SwingConstants.CENTER);
    private final JLabel stepCount = new JLabel("", SwingConstants.CENTER);
    private final JButton backButton;
    private final JButton nextButton;
    /** Game options (step 3) or more map settings (step 4). */
    private final JButton extraButton;

    /** The difficulty cards and the description of the chosen level. */
    private final JPanel difficultyCards = transparent(new MigLayout(
        "wrap 3, insets 0, gap 10px 6px", "[center][center][center]"));
    private final JLabel difficultyName = new JLabel("", SwingConstants.LEFT);
    private final JLabel difficultyText = new JLabel("", SwingConstants.LEFT);

    /** The advantage and rules cards. */
    private final JPanel advantageCards = transparent(new MigLayout(
        "insets 0, gap 8px 0", ""));
    /** The world step: generate a world, or load an existing map. */
    private final CardLayout worldLayout = new CardLayout();
    private final JPanel worldModes = new JPanel(worldLayout);
    private boolean loadExistingMap = false;
    /** The chosen value of each world category, by option. */
    private final java.util.Map<String, Integer> worldChoice = new java.util.HashMap<>();
    private final javax.swing.JList<java.io.File> mapList = new javax.swing.JList<>();
    private final JLabel mapPreview = new JLabel("", SwingConstants.CENTER);
    private final JLabel mapInfo = new JLabel("", SwingConstants.LEFT);
    private final java.util.Map<String, JCheckBox> mapImportOptions
        = new java.util.LinkedHashMap<>();
    private final java.util.Map<java.io.File, Image> thumbnails = new java.util.HashMap<>();
    private final ChoiceCard[][] worldCards = new ChoiceCard[4][3];
    private final ButtonGroup[] worldGroups = new ButtonGroup[4];
    private ChoiceCard generateCard, loadCard;

    /** The rule sets: a list, as mods may add any number of them. */
    private final javax.swing.JList<FreeColModFile> rulesList = new javax.swing.JList<>();
    private final JLabel advantageText = new JLabel("", SwingConstants.CENTER);
    private final JLabel rulesText = new JLabel("", SwingConstants.LEFT);


    /**
     * Creates a new game panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public NewPanel(FreeColClient freeColClient) {
        this(freeColClient, null);
    }

    /**
     * Creates a new game panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param specification An optional {@code Specification} value for
     *     the new game.
     */
    public NewPanel(FreeColClient freeColClient, Specification specification) {
        super(freeColClient, null, new MigLayout(
            "wrap 1, insets 22px 34px 22px 34px, gap 0", "[center]", ""));
        setBorder(FreeColImageBorder.mainMenuBorder);

        this.fixedSpecification = specification;

        // How to play
        this.buttonGroup = new ButtonGroup();
        JRadioButton
            single = modeButton("newPanel.singlePlayerGame", NewPanelAction.SINGLE),
            start = modeButton("newPanel.startMultiplayerGame", NewPanelAction.START),
            join = modeButton("newPanel.joinMultiPlayerGame", NewPanelAction.JOIN),
            meta = modeButton("newPanel.getServerList", NewPanelAction.META_SERVER);
        single.setSelected(true);

        String name = getClientOptions().getText(ClientOptions.NAME);
        if (name == null || name.isEmpty()) name = FreeCol.getName();
        this.nameBox = new JTextField(name, 20);
        this.nameBox.setFont(FontLibrary.getScaledFont("normal-plain-normal"));
        this.nameBox.setForeground(CREAM);
        this.nameBox.setCaretColor(CREAM);

        this.advantagesBox = new JComboBox<>(new Advantages[] {
                Advantages.SELECTABLE,
                Advantages.FIXED,
                Advantages.NONE
            });
        this.advantagesBox
            .setRenderer(new FreeColComboBoxRenderer<Advantages>());
        this.advantagesBox.setSelectedItem(FreeCol.getAdvantages());
        if (this.advantagesBox.getSelectedItem() == null) {
            this.advantagesBox.setSelectedItem(Advantages.SELECTABLE);
        }

        this.serverPortField
            = new JTextField(Integer.toString(FreeCol.getServerPort()), 6);
        this.serverPortField.addActionListener((ActionEvent ae) -> {
                getSelectedPort(NewPanel.this.serverPortField);
            });
        this.serverAddressBox = Utility.createServerInetAddressBox();
        for (JComponent c : new JComponent[] { this.serverPortField, this.serverAddressBox }) {
            c.setForeground(CREAM);
        }

        this.rulesBox = new JComboBox<>();
        String selectRules;
        if (this.fixedSpecification == null) { // Allow TC selection
            selectRules = FreeCol.getRules();
            for (FreeColModFile tc : FreeColRules.getRulesList()) {
                this.rulesBox.addItem(tc);
                if (selectRules.equals(tc.getId())) {
                    this.rulesBox.setSelectedItem(tc);
                }
            }
        } else { // Force the use of the TC that contains the given spec
            selectRules = this.fixedSpecification.getId();
            for (FreeColModFile tc : FreeColRules.getRulesList()) {
                if (selectRules.equals(tc.getId())) {
                    this.rulesBox.addItem(tc);
                    this.rulesBox.setSelectedItem(tc);
                }
            }
        }
        if (this.rulesBox.getSelectedItem() == null) {
            this.rulesBox.setSelectedIndex(this.rulesBox.getItemCount()-1);
            logger.warning("No TC found for: " + selectRules
                + ", failling back to " + this.rulesBox.getSelectedItem());
        }
        this.rulesBox
            .setRenderer(new FreeColComboBoxRenderer<FreeColModFile>("mod."));
        this.rulesBox.addItemListener(this);

        this.publicServer
            = new JCheckBox(Messages.message("newPanel.publicServer"));
        cream(this.publicServer);
        this.publicServer.setOpaque(false);
        serverAddressBox.addActionListener(event -> {
            final InetAddress address = (InetAddress) serverAddressBox.getSelectedItem();
            publicServer.setEnabled(!address.isLoopbackAddress());
        });
        final InetAddress address = (InetAddress) serverAddressBox.getSelectedItem();
        publicServer.setEnabled(!address.isLoopbackAddress());

        this.difficultyBox = new JComboBox<>();
        this.difficultyBox
            .setRenderer(new FreeColComboBoxRenderer<OptionGroup>());
        this.difficultyBox.addItemListener(this);
        this.difficultyButton = ScrollButton.create(
            Messages.message("newPanel.difficulty.show"));
        this.difficultyButton.addActionListener(ae -> {
            getGUI().showDifficultyDialog(this.specification, this.difficulty, this.difficulty.isEditable(), (group) -> {
                if (group != null) {
                    update(true);
                }
            });
        });

        this.joinNameField = new JTextField(FreeCol.getServerHost(), 14);
        this.joinPortField
            = new JTextField(Integer.toString(FreeCol.getServerPort()), 6);
        this.joinNameField.setForeground(CREAM);
        this.joinPortField.setForeground(CREAM);
        this.joinPortField.addActionListener((ActionEvent ae) -> {
                getSelectedPort(NewPanel.this.joinPortField);
            });

        okButton.setActionCommand(String.valueOf(NewPanelAction.OK));

        AbstractAction cancelAction = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                final GUI gui = getGUI();
                gui.removeComponent(NewPanel.this);
                if (getFreeColClient().isMapEditor()) {
                    gui.startMapEditorGUI();
                } else {
                    gui.showMainPanel(null);
                }
            }
        };
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                if (step > 0) showStep(step - 1); else cancelAction.actionPerformed(ae);
            }
        });

        // Step 1: name and how to play.
        this.serverSettings = transparent(new MigLayout("insets 0 34px 4px 0, gap 8px 4px", ""));
        this.serverSettings.add(this.serverAddressBox, "width 170px!");
        this.serverSettings.add(creamLabel("port"), "gapleft 10px");
        this.serverSettings.add(this.serverPortField, "width 70px!");
        this.serverSettings.add(this.publicServer, "gapleft 14px");
        this.joinSettings = transparent(new MigLayout("insets 0 34px 4px 0, gap 8px 4px", ""));
        this.joinSettings.add(creamLabel("host"));
        this.joinSettings.add(this.joinNameField, "width 170px!");
        this.joinSettings.add(creamLabel("port"), "gapleft 10px");
        this.joinSettings.add(this.joinPortField, "width 70px!");

        JPanel game = transparent(new MigLayout("wrap 1, insets 6px 10px 0 10px, gap 0 2px", "[left, 560px!]"));
        game.add(creamLabel("name"), "split 2");
        game.add(this.nameBox, "width 280px!, gapleft 12px");
        game.add(subheader("newPanel.howToPlay"), "gaptop 10px, gapbottom 4px");
        game.add(single);
        game.add(hint("newPanel.singlePlayerGame.hint"), "gapleft 34px, gapbottom 4px");
        game.add(start);
        game.add(hint("newPanel.startMultiplayerGame.hint"), "gapleft 34px");
        game.add(this.serverSettings, "hidemode 3, gapbottom 4px");
        game.add(join);
        game.add(hint("newPanel.joinMultiPlayerGame.hint"), "gapleft 34px");
        game.add(this.joinSettings, "hidemode 3, gapbottom 4px");
        game.add(meta);
        game.add(hintText(StringTemplate.template("newPanel.getServerList.hint")
            .addName("%server%", FreeCol.getMetaServerAddress())), "gapleft 34px");

        // Step 2: difficulty.
        JPanel diff = transparent(new MigLayout("wrap 1, insets 0, gap 0", "[center]"));
        diff.add(this.difficultyCards);
        JPanel about = transparent(new MigLayout("insets 4px 8px 0 8px, gap 16px 0", "[grow, fill][]"));
        this.difficultyName.setFont(FontLibrary.getScaledFont("normal-bold-normal"));
        this.difficultyName.setForeground(GOLD);
        this.difficultyText.setFont(FontLibrary.getScaledFont("normal-plain-smaller"));
        this.difficultyText.setForeground(CREAM);
        about.add(this.difficultyName, "cell 0 0");
        about.add(this.difficultyText, "cell 0 1, width 450px!");
        about.add(this.difficultyButton, "cell 1 0 1 2, aligny center, width 246px!, height "
                  + ScrollButton.HEIGHT + "px!");
        diff.add(about, "width 716px!");

        // Step 3: national advantages and rules.
        JPanel rules = transparent(new MigLayout("wrap 1, insets 4px 0 0 0, gap 0 4px", "[center]"));
        rules.add(subheader("newPanel.nationalAdvantages"));
        rules.add(hint("newPanel.nationalAdvantages.hint"), "gapbottom 4px");
        rules.add(this.advantageCards);
        rules.add(this.advantageText, "width 600px!, height 58px!");
        rules.add(subheader("rules"), "gaptop 18px");
        rules.add(hint("newPanel.rules.hint"), "gapbottom 4px");
        JPanel rulesRow = transparent(new MigLayout("insets 0, gap 18px 0", "[][]"));
        rulesRow.add(rulesScroll(), "width 230px!, aligny top");
        rulesRow.add(this.rulesText, "width 420px!, aligny top");
        rules.add(rulesRow);
        for (JLabel l : new JLabel[] { this.advantageText, this.rulesText }) {
            l.setFont(FontLibrary.getScaledFont("normal-plain-small"));
            l.setForeground(CREAM);
        }

        this.steps.setOpaque(false);
        this.steps.add(game, STEPS[0]);
        this.steps.add(diff, STEPS[1]);
        this.steps.add(rules, STEPS[2]);

        // Header and buttons.
        this.stepTitle.setFont(FontLibrary.getScaledFont(Utility.FONTSPEC_TITLE));
        this.stepTitle.setForeground(GOLD);
        this.stepCount.setFont(FontLibrary.getScaledFont("normal-plain-small"));
        this.stepCount.setForeground(CREAM_SOFT);
        this.backButton = ScrollButton.create(Messages.message("cancel"));
        this.backButton.setName("back");
        this.backButton.addActionListener(ae -> {
                if (step > 0) showStep(step - 1); else cancelAction.actionPerformed(ae);
            });
        this.nextButton = ScrollButton.create(Messages.message("newPanel.next"));
        this.nextButton.setName("next");
        this.nextButton.addActionListener(ae -> next());
        this.extraButton = ScrollButton.create("");
        this.extraButton.setName("extra");
        this.extraButton.addActionListener(ae -> extra());

        add(this.stepTitle, "gaptop 2px");
        add(this.stepCount, "gapbottom 10px");
        add(this.steps, "width 720px!, height 470px!");
        JPanel buttons = transparent(new MigLayout("insets 14px 0 0 0, gap 0",
                "[200px!]push[260px!]push[200px!]"));
        buttons.add(this.backButton, "height " + ScrollButton.HEIGHT + "px!, growx");
        buttons.add(this.extraButton, "height " + ScrollButton.HEIGHT + "px!, growx");
        buttons.add(this.nextButton, "height " + ScrollButton.HEIGHT + "px!, growx");
        add(buttons, "width 720px!");

        this.specification = getSpecification();
        if (this.specification == null) {
            throw new RuntimeException("No specification found for: " + this);
        }
        this.difficulty = this.specification
            .getDifficultyOptionGroup(FreeCol.getDifficulty());
        updateDifficultyBox();
        if (this.difficulty == null) {
            int index = this.difficultyBox.getItemCount() / 2;
            this.difficultyBox.setSelectedIndex(index);
            this.difficulty = getSelectedDifficulty();
            updateDifficultyBox();
        }
        if (this.difficulty == null) {
            throw new RuntimeException("No difficulty found for: " + this);
        }
        buildAdvantageCards();
        buildRulesCards();
        updateChoiceTexts();
        this.steps.add(buildWorldStep(), STEPS[3]); // needs the specification
        logger.info("NewPanel initialized with " + this.specification.getId()
            + "/" + this.difficulty.getId());
        enableComponents();
        showStep(0);
        setSize(getPreferredSize());
    }


    // Building blocks in the style of the main menu.

    private static JPanel transparent(MigLayout layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    private static <T extends JComponent> T cream(T c) {
        c.setForeground(CREAM);
        return c;
    }

    private static JLabel creamLabel(String key) {
        JLabel l = Utility.localizedLabel(key);
        l.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        return cream(l);
    }

    private static JLabel subheader(String key) {
        JLabel l = Utility.localizedLabel(key);
        l.setFont(FontLibrary.getScaledFont("header-plain-big"));
        l.setForeground(GOLD);
        return l;
    }

    private static JLabel hint(String key) {
        return hintText(StringTemplate.key(key));
    }

    private static JLabel hintText(StringTemplate template) {
        JLabel l = new JLabel(Messages.message(template));
        l.setFont(FontLibrary.getScaledFont("normal-plain-smaller"));
        l.setForeground(CREAM_SOFT);
        return l;
    }

    private JRadioButton modeButton(String key, NewPanelAction action) {
        JRadioButton b = new JRadioButton(Messages.message(key), false);
        b.setFont(FontLibrary.getScaledFont("normal-bold-normal"));
        b.setForeground(CREAM);
        b.setOpaque(false);
        b.setName(action.toString());
        b.setActionCommand(String.valueOf(action));
        b.addActionListener(ae -> enableComponents());
        this.buttonGroup.add(b);
        return b;
    }


    // The steps.

    private NewPanelAction getSelectedAction() {
        return Enum.valueOf(NewPanelAction.class,
            this.buttonGroup.getSelection().getActionCommand());
    }

    /**
     * Show a step.
     *
     * @param n The step, 0 to 2.
     */
    private void showStep(int n) {
        this.step = n;
        this.stepLayout.show(this.steps, STEPS[n]);
        this.stepTitle.setText(Messages.message("newPanel.step." + STEPS[n]));
        this.stepCount.setText(Messages.message(StringTemplate
            .template("newPanel.stepCount")
            .addAmount("%number%", n + 1).addAmount("%total%", stepTotal())));
        this.backButton.setText(Messages.message((n == 0) ? "cancel" : "newPanel.back"));
        final String extraKey = ("rules".equals(STEPS[n])) ? "newPanel.gameOptions"
            : ("world".equals(STEPS[n])) ? "newPanel.world.moreSettings" : null;
        this.extraButton.setVisible(extraKey != null);
        if (extraKey != null) this.extraButton.setText(Messages.message(extraKey));
        updateNextButton();
        revalidate();
        repaint();
    }

    private void updateNextButton() {
        String key = "newPanel.next";
        if (this.step == 0) {
            switch (getSelectedAction()) {
            case JOIN: key = "newPanel.connect"; break;
            case META_SERVER: key = "newPanel.fetchServers"; break;
            default: break;
            }
        }
        this.nextButton.setText(Messages.message(key));
    }

    /**
     * The middle button: the game options (step 3) or all the map
     * generator settings (step 4), of the specification of the game
     * about to start.
     */
    private void extra() {
        final boolean single = getSelectedAction() == NewPanelAction.SINGLE;
        if ("rules".equals(STEPS[this.step])) {
            getGUI().showOptionGroupDialog(this.specification.getGameOptions(),
                false, single, group -> {});
        } else if ("world".equals(STEPS[this.step])) {
            // The choices so far go in first, so the dialog shows them.
            applyWorld(this.specification);
            getGUI().showOptionGroupDialog(this.specification.getMapGeneratorOptions(),
                true, single, group -> {
                    if (group != null) syncWorldFromSpecification();
                });
        }
    }

    /** Go on: to the next step, or carry out the choice. */
    private void next() {
        if (this.step == 0) {
            switch (getSelectedAction()) {
            case JOIN: case META_SERVER:
                okButton.doClick();
                return;
            case START:
                if (getSelectedPort(this.serverPortField) < 0) return;
                break;
            default:
                break;
            }
        }
        if (this.step < stepTotal() - 1) {
            showStep(this.step + 1);
        } else {
            okButton.doClick();
        }
    }

    /**
     * The picture of a difficulty level: image.difficulty.<level>, for
     * instance image.difficulty.veryEasy, else the custom one.
     */
    private static Image difficultyPicture(OptionGroup level) {
        String id = level.getId();
        String suffix = id.substring(id.lastIndexOf('.') + 1);
        BufferedImage img = ImageLibrary.getUnscaledImage("image.difficulty." + suffix);
        return (img != null) ? img
            : ImageLibrary.getUnscaledImage("image.difficulty.custom");
    }

    private static String suffix(String id) {
        return id.substring(id.lastIndexOf('.') + 1);
    }

    /** Rebuild the difficulty cards from the difficulty box. */
    private void buildDifficultyCards() {
        this.difficultyCards.removeAll();
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < this.difficultyBox.getItemCount(); i++) {
            final OptionGroup level = this.difficultyBox.getItemAt(i);
            ChoiceCard card = new ChoiceCard(level.getId(),
                Messages.getName(level.getId()), null,
                difficultyPicture(level), PORTRAIT_CARD).withFilledPicture(true);
            card.setSelected(level == this.difficulty
                || (this.difficulty != null && level.getId().equals(this.difficulty.getId())));
            card.addActionListener(ae -> this.difficultyBox.setSelectedItem(level));
            group.add(card);
            this.difficultyCards.add(card);
        }
        updateDifficultyText();
        this.difficultyCards.revalidate();
        this.difficultyCards.repaint();
    }

    private void updateDifficultyText() {
        if (this.difficulty == null) return;
        final String s = suffix(this.difficulty.getId());
        this.difficultyName.setText(Messages.message(StringTemplate
            .template("newPanel.difficulty.title")
            .addName("%rank%", Messages.message("newPanel.difficulty." + s + ".rank"))
            .addName("%level%", Messages.getName(this.difficulty.getId()))));
        this.difficultyText.setText(wrap(Messages.message(
            "newPanel.difficulty." + s + ".description"),
            this.difficultyText, 440, false));
    }

    private void buildAdvantageCards() {
        this.advantageCards.removeAll();
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < this.advantagesBox.getItemCount(); i++) {
            final Advantages a = this.advantagesBox.getItemAt(i);
            ChoiceCard card = new ChoiceCard("advantages." + a,
                Messages.message(a.getNameKey()), null, null, TEXT_CARD);
            card.setSelected(a == getSelectedAdvantages());
            card.addActionListener(ae -> {
                    this.advantagesBox.setSelectedItem(a);
                    updateChoiceTexts();
                });
            group.add(card);
            this.advantageCards.add(card);
        }
    }

    /**
     * Break a text into lines that fit a width in the font of a label,
     * as HTML.  (Swing's own HTML wrapping does not follow the layout.)
     *
     * @param text The text.
     * @param label The label that shows it.
     * @param width The width in pixels.
     * @param center Center the lines.
     * @return The HTML text.
     */
    private static String wrap(String text, JLabel label, int width, boolean center) {
        final java.awt.FontMetrics fm = label.getFontMetrics(label.getFont());
        final StringBuilder sb = new StringBuilder("<html>");
        if (center) sb.append("<center>");
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = (line.length() == 0) ? word : line + " " + word;
            if (fm.stringWidth(next) > width && line.length() > 0) {
                sb.append(escapeHtml(line.toString())).append("<br>");
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        sb.append(escapeHtml(line.toString()));
        if (center) sb.append("</center>");
        return sb.append("</html>").toString();
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * The number of steps: the world step is left out when the map is
     * given (a game started from the map editor).
     *
     * @return The number of steps.
     */
    private int stepTotal() {
        return (this.fixedSpecification != null) ? STEPS.length - 1 : STEPS.length;
    }

    /**
     * Step 4: create a new world, choosing as in the original game, or
     * load one of the maps.
     *
     * @return The step panel.
     */
    private JPanel buildWorldStep() {
        final JPanel world = transparent(new MigLayout(
            "wrap 1, insets 0, gap 0 4px", "[center]"));
        final JPanel modeRow = transparent(new MigLayout("insets 0, gap 10px 0", ""));
        final ButtonGroup modes = new ButtonGroup();
        final ChoiceCard generate = new ChoiceCard("world.generate",
            Messages.message("newPanel.world.generate"), null, null, MODE_CARD);
        final ChoiceCard load = new ChoiceCard("world.load",
            Messages.message("newPanel.world.load"), null, null, MODE_CARD);
        generate.setSelected(true);
        this.generateCard = generate;
        this.loadCard = load;
        generate.addActionListener(ae -> showWorldMode(false));
        load.addActionListener(ae -> showWorldMode(true));
        modes.add(generate);
        modes.add(load);
        modeRow.add(generate);
        modeRow.add(load);
        world.add(modeRow);

        // Generate: four columns of three pictures.
        final JPanel grid = transparent(new MigLayout(
            "wrap 4, insets 0, gap 6px 0", "[center][center][center][center]"));
        final java.util.List<ButtonGroup> groups = new java.util.ArrayList<>();
        for (String[] cat : WORLD) {
            JLabel head = new JLabel(Messages.message("newPanel.world." + cat[0]));
            head.setFont(FontLibrary.getScaledFont("header-plain-normal"));
            head.setForeground(GOLD);
            grid.add(head, "gapbottom 2px");
            groups.add(new ButtonGroup());
            this.worldGroups[groups.size() - 1] = groups.get(groups.size() - 1);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < WORLD.length; col++) {
                final String cat = WORLD[col][0], name = worldName(col, row);
                final java.util.Map<String, Integer> bundle = worldBundle(col, row);
                ChoiceCard card = new ChoiceCard(
                    "world." + cat + "." + name,
                    Messages.message("newPanel.world." + cat + "." + name),
                    null,
                    ImageLibrary.getUnscaledImage("image.mapgen." + cat + "." + name),
                    WORLD_CARD).withFilledPicture(true).withSmallCaption(true);
                card.addActionListener(ae -> this.worldChoice.putAll(bundle));
                groups.get(col).add(card);
                this.worldCards[col][row] = card;
                grid.add(card);
            }
        }
        // Start from the current settings: a card where they match one.
        selectWorldCards();

        // Load: the maps, with a preview.
        final JPanel loadPanel = transparent(new MigLayout(
            "insets 4px 0 0 0, gap 18px 6px", "[][]"));
        final Color parchment = new Color(0xe9, 0xd8, 0xb0);
        final Color ink = new Color(0x1d, 0x13, 0x0d);
        javax.swing.DefaultListModel<java.io.File> maps = new javax.swing.DefaultListModel<>();
        for (java.io.File f : net.sf.freecol.common.io.FreeColDirectories
                 .getMapFileList(getClientOptions().getActiveMods())) {
            maps.addElement(f);
        }
        this.mapList.setModel(maps);
        this.mapList.setName("maps");
        this.mapList.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        this.mapList.setBackground(parchment);
        this.mapList.setFixedCellHeight(30);
        this.mapList.setCellRenderer((list, f, index, selected, focus) -> {
                JLabel l = new JLabel(mapListLabel(f, selected, mapModProblem(f) != null));
                l.setOpaque(true);
                l.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 6));
                l.setFont(FontLibrary.getScaledFont(selected
                        ? "normal-bold-smaller" : "normal-plain-smaller"));
                l.setForeground(ink);
                l.setBackground(selected ? GOLD : parchment);
                return l;
            });
        this.mapList.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) updateMapPreview();
            });
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(this.mapList,
            javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(parchment);
        scroll.setBorder(javax.swing.BorderFactory.createCompoundBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(0x36, 0x23, 0x18), 4),
            javax.swing.BorderFactory.createLineBorder(new Color(0xec, 0xc8, 0x6f, 140), 1)));
        this.mapPreview.setBorder(javax.swing.BorderFactory.createCompoundBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(0x36, 0x23, 0x18), 4),
            javax.swing.BorderFactory.createLineBorder(new Color(0xec, 0xc8, 0x6f, 140), 1)));
        this.mapPreview.setOpaque(true);
        this.mapPreview.setBackground(new Color(0x2b, 0x45, 0x89));
        this.mapInfo.setFont(FontLibrary.getScaledFont("normal-plain-smaller"));
        this.mapInfo.setForeground(CREAM);
        loadPanel.add(scroll, "spany 2, width 330px!, height 300px!, aligny top");
        loadPanel.add(this.mapPreview, "width 352px!, height 262px!, wrap");
        loadPanel.add(this.mapInfo, "width 352px!, aligny top, wrap");

        JPanel importOptions = transparent(new MigLayout("ins 0, wrap 2, gap 18px 3px"));
        for (String id : new String[] { MapGeneratorOptions.IMPORT_SETTLEMENTS,
                MapGeneratorOptions.IMPORT_START_POSITIONS, MapGeneratorOptions.IMPORT_RUMOURS,
                MapGeneratorOptions.IMPORT_BONUSES, MapGeneratorOptions.IMPORT_REGION_NAMES }) {
            JCheckBox option = new JCheckBox(Messages.getName(id), this.specification.getBoolean(id));
            option.setName(id);
            option.setToolTipText(Messages.message(id + ".shortDescription"));
            option.setFont(FontLibrary.getScaledFont("normal-plain-smaller"));
            option.setForeground(CREAM);
            option.setOpaque(false);
            this.mapImportOptions.put(id, option);
            importOptions.add(option);
        }
        loadPanel.add(importOptions, "span 2, gaptop 4px");
        if (!maps.isEmpty()) this.mapList.setSelectedIndex(0);

        this.worldModes.setOpaque(false);
        this.worldModes.add(grid, "generate");
        this.worldModes.add(loadPanel, "load");
        world.add(this.worldModes, "gaptop 2px");
        return world;
    }

    /**
     * Follow the settings of the full map generator dialog: the map
     * to load, or for each column the matching picture (none when the
     * value is not one of the three, which then stays as set).
     */
    private void syncWorldFromSpecification() {
        final java.io.File map = this.specification.getOption(
            MapGeneratorOptions.IMPORT_FILE,
            net.sf.freecol.common.option.FileOption.class).getValue();
        this.mapImportOptions.forEach((id, option) ->
            option.setSelected(this.specification.getBoolean(id)));
        if (map != null) {
            this.mapList.setSelectedValue(map, true);
            this.loadCard.setSelected(true);
            showWorldMode(true);
            return;
        }
        this.generateCard.setSelected(true);
        showWorldMode(false);
        selectWorldCards();
        repaint();
    }

    /**
     * Select in each column the card whose options all have the values of
     * the specification, or none.  A column without a card leaves its
     * options as they are set.
     */
    private void selectWorldCards() {
        for (int col = 0; col < WORLD.length; col++) {
            int match = -1;
            for (int row = 0; row < 3 && match < 0; row++) {
                boolean all = true;
                for (java.util.Map.Entry<String, Integer> e
                         : worldBundle(col, row).entrySet()) {
                    try {
                        all &= this.specification.getInteger(e.getKey())
                            == e.getValue();
                    } catch (RuntimeException re) {
                        all = false;
                    }
                }
                if (all) match = row;
            }
            for (String id : worldBundle(col, 0).keySet()) this.worldChoice.remove(id);
            if (match >= 0) {
                this.worldCards[col][match].setSelected(true);
                this.worldChoice.putAll(worldBundle(col, match));
            } else {
                this.worldGroups[col].clearSelection();
            }
        }
    }

    private void showWorldMode(boolean load) {
        this.loadExistingMap = load;
        this.worldLayout.show(this.worldModes, (load) ? "load" : "generate");
        updateNextButton();
    }

    /**
     * A readable title for a map file such as "M_NorthAmerica2_Mazim.fsm":
     * "North America 2".
     *
     * @param f The map file.
     * @return The title.
     */
    private static String mapTitle(java.io.File f) {
        String[] parts = mapParts(f);
        return parts[1];
    }

    /**
     * The list entry of a map: its title, then size and maker in a
     * softer ink, as several maps share a title.
     */
    private static String mapListLabel(java.io.File f, boolean selected,
                                       boolean blocked) {
        final String[] parts = mapParts(f);
        StringBuilder sb = new StringBuilder("<html>");
        if (blocked) sb.append("<font color='#9b2d20'>");
        sb.append(parts[1]);
        if (blocked) {
            sb.append(" \u2716 ").append(Messages.message("newPanel.world.mapNeedsMod"))
                .append("</font>");
        }
        StringBuilder extra = new StringBuilder();
        if (parts[0] != null) {
            extra.append(Messages.message("newPanel.world.mapSizeShort." + parts[0]));
        }
        if (parts[2] != null) {
            if (extra.length() > 0) extra.append(", ");
            extra.append(parts[2]);
        }
        if (extra.length() > 0) {
            sb.append(" <font color='#6b5a44'>(").append(extra).append(")</font>");
        }
        return sb.append("</html>").toString();
    }

    /** Per map: why its mods keep it from being played now, or "". */
    private final java.util.Map<java.io.File, String> mapModProblems
        = new java.util.HashMap<>();

    /**
     * Report missing or mismatched map dependencies. Installed dependencies
     * are activated for the new session.
     *
     * @param f The map file.
     * @return The reason, or null if the map can be played.
     */
    private String mapModProblem(java.io.File f) {
        String result = this.mapModProblems.computeIfAbsent(f, file -> {
                final List<String> problems = new java.util.ArrayList<>();
                try {
                    String manifest = new net.sf.freecol.common.io.FreeColSavegameFile(file)
                        .peekAttributes(List.of(net.sf.freecol.common.io.ModManifest.ATTRIBUTE))
                        .get(0);
                    problems.addAll(net.sf.freecol.common.io.ModManifest.problems(manifest));
                } catch (Exception ex) {
                    // Unreadable header: no mod requirement known.
                }
                return String.join(" ", problems);
            });
        return (result.isEmpty()) ? null : result;
    }

    /** Size, title and author of a map file, as far as its name tells. */
    private static String[] mapParts(java.io.File f) {
        String base = f.getName().replaceFirst("\\.[^.]*$", "");
        if (Messages.containsKey("freecol.map." + base)) {
            return new String[] { null, Messages.message("freecol.map." + base), null };
        }
        String[] p = base.split("_");
        String size = null, author = null, name;
        int from = 0, to = p.length;
        if (p.length > 1 && p[0].matches("S|M|L|XL|XXL")) { size = p[0]; from = 1; }
        if (to - from > 1) { author = p[to - 1]; to--; }
        name = String.join(" ", java.util.Arrays.copyOfRange(p, from, to))
            .replaceAll("([a-z])([A-Z0-9])", "$1 $2");
        return new String[] { size, name, author };
    }

    private void updateMapPreview() {
        final java.io.File f = this.mapList.getSelectedValue();
        if (f == null) {
            this.mapPreview.setIcon(null);
            this.mapInfo.setText(Messages.message("newPanel.world.noMaps"));
            return;
        }
        Image thumb = this.thumbnails.computeIfAbsent(f, file -> {
                try (java.io.InputStream in = new net.sf.freecol.common.io
                         .FreeColSavegameFile(file).getThumbnailInputStream()) {
                    return javax.imageio.ImageIO.read(in);
                } catch (Exception e) {
                    return null;
                }
            });
        if (thumb != null) {
            final int bw = 342, bh = 252;
            double scale = Math.min((double)bw / thumb.getWidth(null),
                                    (double)bh / thumb.getHeight(null));
            this.mapPreview.setIcon(new javax.swing.ImageIcon(thumb.getScaledInstance(
                (int)(thumb.getWidth(null) * scale), (int)(thumb.getHeight(null) * scale),
                Image.SCALE_SMOOTH)));
        } else {
            this.mapPreview.setIcon(null);
        }
        final String[] parts = mapParts(f);
        StringBuilder sb = new StringBuilder();
        if (parts[0] != null) {
            sb.append(Messages.message("newPanel.world.mapSize." + parts[0]));
        }
        if (parts[2] != null) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append(Messages.message(StringTemplate.template("newPanel.world.mapAuthor")
                .addName("%author%", parts[2])));
        }
        try {
            var required = new net.sf.freecol.common.io.FreeColSavegameFile(f).getRequiredMods();
            if (!required.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(Messages.message(StringTemplate.template("mapGeneratorOptionsDialog.requiresMods")
                    .addName("%mods%", required.stream().map(m -> m.getDisplayName() + " (" + m.getVersion() + ")")
                        .collect(java.util.stream.Collectors.joining(", ")))));
            }
        } catch (Exception ex) {
            // The problem is shown below.
        }
        String problem = mapModProblem(f);
        if (problem != null) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append(problem).append(" ")
                .append(Messages.message("newPanel.world.mapModHelp"));
        }
        this.mapInfo.setText(wrap(sb.toString(), this.mapInfo, 342, false));
    }

    /** Resolve map dependencies before the lobby is created. */
    private Specification specificationForWorld() {
        java.io.File map = this.mapList.getSelectedValue();
        if (this.fixedSpecification != null || !this.loadExistingMap || map == null)
            return this.specification;
        try {
            var archive = new net.sf.freecol.common.io.FreeColSavegameFile(map);
            var active = new java.util.LinkedHashMap<String, FreeColModFile>();
            for (FreeColModFile mod : getClientOptions().getActiveMods()) active.put(mod.getId(), mod);
            for (FreeColModFile mod : archive.getRequiredMods()) active.put(mod.getId(), mod);
            var metadata = archive.readMapSetup();
            FreeColModFile rules = metadata.rules == null ? getSelectedRules()
                : net.sf.freecol.common.io.FreeColRules.getFreeColRulesFile(metadata.rules);
            if (rules == null) throw new java.io.IOException("Missing ruleset " + metadata.rules);
            var mods = new java.util.ArrayList<>(active.values());
            // An overhaul the player did not choose comes first, so that the others build on it
            for (FreeColModFile mod : archive.getRequiredMods()) {
                if (mod.isStandaloneOverhaul() && getClientOptions().getActiveMods().stream()
                        .noneMatch(m -> m.getId().equals(mod.getId()))) {
                    mods.removeIf(m -> m.getId().equals(mod.getId()));
                    mods.add(0, mod);
                }
            }
            if (rules.getId().equals(this.specification.getId())
                    && net.sf.freecol.common.io.ModManifest.encode(mods)
                        .equals(this.specification.getModManifest())) return this.specification;

            Specification spec = FreeCol.loadSpecification(rules, null, null);
            if (spec == null) throw new java.io.IOException("Could not load ruleset " + rules.getId());
            spec.loadMods(mods);
            if (rules.getId().equals(this.specification.getId())) {
                spec.mergeGameOptions(this.specification.getGameOptions(), "map setup");
                spec.mergeMapGeneratorOptions(this.specification.getMapGeneratorOptions(), "map setup");
            }
            return spec;
        } catch (java.io.IOException | javax.xml.stream.XMLStreamException | IllegalArgumentException ex) {
            throw new net.sf.freecol.common.FreeColUserMessageException(
                StringTemplate.template("mapGeneratorOptionsDialog.importFailed")
                    .addName("%map%", map.getName()).addName("%reason%", ex.getMessage()), ex);
        }
    }

    private Specification prepareWorld() {
        Specification spec = specificationForWorld();
        OptionGroup selected = this.difficulty.isEditable() ? this.difficulty
            : spec.getDifficultyOptionGroup(this.difficulty.getId());
        spec.prepare(getSelectedAdvantages(), selected);
        applyWorld(spec);
        return spec;
    }

    /**
     * Put the world choices into the specification: the map to load, or
     * the settings of the map generator.  A game from the map editor
     * keeps its map.
     *
     * @param spec The {@code Specification} of the new game.
     */
    private void applyWorld(Specification spec) {
        if (this.fixedSpecification != null) return;
        final net.sf.freecol.common.option.FileOption importFile = spec.getOption(
            MapGeneratorOptions.IMPORT_FILE, net.sf.freecol.common.option.FileOption.class);
        final java.io.File map = this.mapList.getSelectedValue();
        if (this.loadExistingMap && map != null) {
            try {
                new net.sf.freecol.common.io.FreeColSavegameFile(map).requireActiveMods(spec);
            } catch (Exception ex) {
                throw new net.sf.freecol.common.FreeColUserMessageException(
                    StringTemplate.template("mapGeneratorOptionsDialog.importFailed")
                        .addName("%map%", map.getName()).addName("%reason%", ex.getMessage()), ex);
            }
            importFile.setValue(map);
            this.mapImportOptions.forEach((id, option) ->
                spec.setBoolean(id, option.isSelected()));
            logger.info("New game on map " + map);
        } else {
            importFile.setValue(null);
            for (java.util.Map.Entry<String, Integer> e : this.worldChoice.entrySet()) {
                spec.setInteger(e.getKey(), e.getValue());
            }
            logger.info("New game world " + this.worldChoice);
        }
    }

    /** Describe the chosen national advantages and rules. */
    private void updateChoiceTexts() {
        final Advantages a = getSelectedAdvantages();
        this.advantageText.setText((a == null) ? ""
            : wrap(Messages.message(a.getShortDescriptionKey()),
                   this.advantageText, 590, true));
        final FreeColModFile tc = getSelectedRules();
        if (tc == null) {
            this.rulesText.setText("");
        } else {
            final String key = "newPanel.rules." + tc.getId() + ".description";
            this.rulesText.setText(wrap(Messages.containsKey(key)
                    ? Messages.message(key)
                    : Messages.getShortDescription("mod." + tc.getId()),
                this.rulesText, 410, false));
        }
    }

    private void buildRulesCards() {
        javax.swing.DefaultListModel<FreeColModFile> model = new javax.swing.DefaultListModel<>();
        for (int i = 0; i < this.rulesBox.getItemCount(); i++) {
            model.addElement(this.rulesBox.getItemAt(i));
        }
        this.rulesList.setModel(model);
        // As high as its entries, up to three; more scroll.
        this.rulesList.setVisibleRowCount(Math.max(1, Math.min(3, model.getSize())));
        this.rulesList.setSelectedValue(getSelectedRules(), true);
    }

    /**
     * The rule sets as a parchment list in a wooden frame; the chosen
     * one is described beside it.
     */
    private JComponent rulesScroll() {
        final Color parchment = new Color(0xe9, 0xd8, 0xb0);
        final Color ink = new Color(0x1d, 0x13, 0x0d);
        this.rulesList.setName("rules");
        this.rulesList.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        this.rulesList.setBackground(parchment);
        this.rulesList.setOpaque(true);
        this.rulesList.setFixedCellHeight(34);
        this.rulesList.setCellRenderer((list, tc, index, selected, focus) -> {
                JLabel l = new JLabel(Messages.getName("mod." + tc.getId()));
                l.setOpaque(true);
                l.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 12, 0, 8));
                l.setFont(FontLibrary.getScaledFont(selected
                        ? "normal-bold-small" : "normal-plain-small"));
                l.setForeground(ink);
                l.setBackground(selected ? GOLD : parchment);
                return l;
            });
        this.rulesList.addListSelectionListener(e -> {
                FreeColModFile tc = this.rulesList.getSelectedValue();
                if (e.getValueIsAdjusting() || tc == null) return;
                this.rulesBox.setSelectedItem(tc);
                updateChoiceTexts();
            });
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(this.rulesList,
            javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(parchment);
        scroll.setBorder(javax.swing.BorderFactory.createCompoundBorder(
            javax.swing.BorderFactory.createLineBorder(new Color(0x36, 0x23, 0x18), 4),
            javax.swing.BorderFactory.createLineBorder(new Color(0xec, 0xc8, 0x6f, 140), 1)));
        return scroll;
    }


    /**
     * Update specification and difficulty as needed.
     *
     * @param changed If true force an update.
     */
    private void update(boolean changed) {
        if (!changed) return;
        // If using a custom difficulty, update it within the
        // spec, otherwise read the difficulty from the new spec.
        if (this.difficulty.isEditable()) {
            this.specification.prepare(null, this.difficulty);
        } else {
            String oldId = this.difficulty.getId();
            this.difficulty = this.specification
                .getDifficultyOptionGroup(oldId);
        }
        updateDifficultyBox();
    }

    /**
     * Check if the TC changed.
     *
     * @return True if the TC changed.
     */
    private boolean checkTC() {
        if (this.specification.getId()
            .equals(getSelectedRules().getId())) return false;
        this.specification = getSpecification();
        return true;
    }

    /**
     * Check if the difficulty box changed.
     *
     * @return True if the difficulty changed.
     */
    private boolean checkDifficulty() {
        OptionGroup difficulty = getSelectedDifficulty();
        if (difficulty == null
            || this.difficulty.getId().equals(difficulty.getId())) return false;
        this.difficulty = difficulty;
        return true;
    }

    /**
     * Update the difficulty box and its cards.
     */
    private void updateDifficultyBox() {
        // Update the contents of the difficulty level box depending on
        // the specification currently selected.
        this.difficultyBox.removeItemListener(this);
        this.difficultyBox.removeAllItems();
        for (OptionGroup og : this.specification.getDifficultyLevels()) {
            this.difficultyBox.addItem(og);
        }
        if (this.difficulty != null) {
            this.difficultyBox.setSelectedItem(this.difficulty);
        }
        this.difficultyButton.setEnabled(this.difficulty != null);
        String text = (this.difficulty != null && this.difficulty.isEditable())
            ? "newPanel.difficulty.edit"
            : "newPanel.difficulty.show";
        this.difficultyButton.setText(Messages.message(text));
        this.difficultyBox.addItemListener(this);
        buildDifficultyCards();
    }

    /**
     * Get the selected player name from the nameBox.
     *
     * @return The selected player name.
     */
    private String getSelectedName() {
        return this.nameBox.getText();
    }

    /**
     * Gets the currently selected Advantages type.
     *
     * @return The selected advantages type.
     */
    private Advantages getSelectedAdvantages() {
        return (Advantages)this.advantagesBox.getSelectedItem();
    }

    /**
     * Gets the currently selected total-conversion.
     *
     * @return The selected TC.
     */
    private FreeColModFile getSelectedRules() {
        return (FreeColModFile)this.rulesBox.getSelectedItem();
    }

    /**
     * Gets the currently selected difficulty.
     *
     * @return The difficulty {@code OptionGroup}.
     */
    private OptionGroup getSelectedDifficulty() {
        return (OptionGroup)this.difficultyBox.getSelectedItem();
    }

    /**
     * Get the value of a port field.
     *
     * @param field The field to read.
     * @return The port number in the field, or negative on error.
     */
    private int getSelectedPort(JTextField field) {
        int port;
        try {
            port = Integer.parseInt(field.getText());
        } catch (NumberFormatException e) {
            port = -1;
        }
        if (0 < port && port < 0x10000) return port;
        field.setForeground(Color.red);
        return -1;
    }

    /**
     * Show the settings for the chosen way to play.
     */
    private void enableComponents() {
        final NewPanelAction action = getSelectedAction();
        this.serverSettings.setVisible(action == NewPanelAction.START);
        this.joinSettings.setVisible(action == NewPanelAction.JOIN);
        updateNextButton();
        revalidate();
        repaint();
    }


    // Override FreeColPanel

    /**
     * Get the specification.  Either the one set for this panel, or the
     * one implied by the currently selected TC.
     *
     * @return The current {@code Specification}.
     */
    @Override
    public Specification getSpecification() {
        if (this.fixedSpecification != null) return this.fixedSpecification;
        Specification spec = FreeCol.loadSpecification(getSelectedRules(), null, null);
        if (spec != null) spec.loadMods(getClientOptions().getActiveMods());
        return spec;
    }


    // Interface ActionListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        final ConnectController cc = getFreeColClient().getConnectController();
        final GUI gui = getGUI();
        final String command = ae.getActionCommand();

        try {
            switch (Enum.valueOf(NewPanelAction.class, command)) {
            case OK:
                FreeCol.setName(getSelectedName());
                FreeCol.setAdvantages(getSelectedAdvantages());
                FreeCol.setRules(getSelectedRules().getId());

                switch (getSelectedAction()) {
                case SINGLE:
                    if (cc.startSinglePlayerGame(prepareWorld())) return;
                    break;
                case JOIN:
                    int joinPort = getSelectedPort(this.joinPortField);
                    if (joinPort < 0) break;
                    if (cc.joinMultiplayerGame(this.joinNameField.getText(),
                                               joinPort)) return;
                    break;
                case START:
                    int serverPort = getSelectedPort(this.serverPortField);
                    if (serverPort < 0) break;
                    final Specification worldSpec = prepareWorld();
                    final InetAddress serverAddress = (InetAddress) this.serverAddressBox.getSelectedItem();
                    final boolean publicServerValue = this.publicServer.isSelected()
                            && !serverAddress.isLoopbackAddress();
                    if (cc.startMultiplayerGame(worldSpec,
                            publicServerValue, serverAddress, serverPort)) return;
                    break;
                case META_SERVER:
                    List<ServerInfo> servers = MetaServerUtils.getServerList();
                    if (servers != null) gui.showServerListPanel(servers);
                    break;
                default:
                    break;
                }
                break;
            default:
                super.actionPerformed(ae);
                break;
            }
        } catch (RuntimeException e) {
            gui.showErrorPanel(e, StringTemplate.key("error.unspecified"));
        }
    }


    // Interface ItemListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void itemStateChanged(ItemEvent e) {
        if (e.getStateChange() != ItemEvent.SELECTED) return;
        boolean tc = checkTC();
        boolean diff = checkDifficulty();
        update(tc || diff);
        if (!tc && !diff) updateDifficultyText();
    }
}
