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

import static net.sf.freecol.common.util.CollectionUtils.count;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.control.PreGameController;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Game.LogoutReason;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions;
import net.sf.freecol.common.model.NationOptions.Advantages;
import net.sf.freecol.common.model.NationOptions.NationState;
import net.sf.freecol.common.model.NationType;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.option.GameOptions;


/**
 * Choosing the nation to play, after the original Colonization screen
 * of waving flags.  The European colonial nations of the rules (mods may
 * add more) are flags; the chosen one glows golden, nations of other
 * players carry their name, nations that do not take part are greyed.
 * Under each flag: customize the nation (only one's own), take part
 * on/off (the administrator), and the national advantage.  The native
 * nations follow in the same way, smaller, with their national
 * character instead of an advantage.  Homelands and
 * expeditionary forces are not choices and are left out.
 *
 * In a network game the players chat here and say when they are ready.
 */
public final class StartGamePanel extends FreeColPanel {

    private static final Logger logger = Logger.getLogger(StartGamePanel.class.getName());

    private static final Color CREAM = new Color(0xf1, 0xe2, 0xbd);
    private static final Color CREAM_SOFT = new Color(0xc9, 0xb6, 0x8f);
    private static final Color GOLD = new Color(0xec, 0xc8, 0x6f);
    /** The glow of a nation chosen by another player. */
    private static final Color SILVER = new Color(0xb8, 0xcc, 0xe0);
    private static final Color PARCHMENT = new Color(0xe9, 0xd8, 0xb0);
    private static final Color INK = new Color(0x1d, 0x13, 0x0d);

    private static final Dimension FLAG_CARD = new Dimension(
        150 + 2 * ChoiceCard.GLOW, 104 + 2 * ChoiceCard.GLOW);
    /** Taller in a network game: room for the ribbon with the player name. */
    private static final Dimension FLAG_CARD_NETWORK = new Dimension(
        150 + 2 * ChoiceCard.GLOW, 128 + 2 * ChoiceCard.GLOW);
    private static final Dimension NATIVE_CARD = new Dimension(
        66 + 2 * ChoiceCard.GLOW, 80 + 2 * ChoiceCard.GLOW);

    private boolean singlePlayerGame;

    private JCheckBox readyBox;

    private JTextField chat;

    private JTextArea chatArea;

    private JButton start, cancel, gameOptions;

    /** The flags of the European nations, and the native nations. */
    private final JPanel flags = transparent(new MigLayout(
        "wrap 4, insets 0, gap 6px 8px", "[center][center][center][center]"));
    private final JPanel natives = transparent(new MigLayout(
        "wrap 4, insets 0, gap 0 2px", "[176px!]"));

    private final ActionListener startCmd = ae -> {
        if (!checkVictoryConditions()) return;
        // The ready flag was set to false for single player
        // mode in order to allow the player to change
        // whatever he wants.
        if (singlePlayerGame) getMyPlayer().setReady(true);
        getFreeColClient().getPreGameController().requestLaunch();
    };

    private final ActionListener cancelCmd = ae -> {
        final GUI gui = getGUI();

        if (getFreeColClient().isLoggedIn()) {
            getFreeColClient().getConnectController().requestLogout(LogoutReason.NEW_GAME);
        }
        getFreeColClient().stopServer();
        gui.removeComponent(this);
        gui.showNewPanel();
    };

    private final ActionListener readyBoxCmd = ae -> {
        getFreeColClient().getPreGameController().setReady(readyBox.isSelected());
        refreshPlayersTable();
    };

    private final ActionListener chatCmd = ae -> {
        if (!chat.getText().isEmpty()) {
            getFreeColClient().getPreGameController().sendChat(chat.getText());
            displayChat(getMyPlayer().getName(), chat.getText(), false);
            chat.setText("");
        }
    };

    private final ActionListener gameOptionsCmd = ae -> {
        final FreeColClient fcc = getFreeColClient();
        getGUI().showGameOptionsDialog(fcc.isAdmin(), (gameOptions) -> {
            if (gameOptions != null) {
                fcc.getGame().setGameOptions(gameOptions);
                fcc.getPreGameController().updateGameOptions();
            }
        });
    };

    /**
     * Create the panel from which to start a game.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public StartGamePanel(FreeColClient freeColClient) {
        super(freeColClient, null, new MigLayout(
            "wrap 1, insets 22px 34px 22px 34px, gap 0", "[center]", ""));
        setBorder(FreeColImageBorder.mainMenuBorder);
    }


    public void initialize(boolean singlePlayer) {
        removeAll();
        this.singlePlayerGame = singlePlayer;

        if (singlePlayer || getMyPlayer().isAdmin()) {
            getSpecification().updateGameAndMapOptions();
        }

        JLabel title = Utility.localizedLabel("startGamePanel.chooseNation");
        title.setFont(FontLibrary.getScaledFont(Utility.FONTSPEC_TITLE));
        title.setForeground(GOLD);
        JLabel hint = Utility.localizedLabel((singlePlayer)
            ? "startGamePanel.chooseNation.single" : "startGamePanel.chooseNation.network");
        hint.setFont(FontLibrary.getScaledFont("normal-plain-small"));
        hint.setForeground(CREAM_SOFT);

        cancel = ScrollButton.create(Messages.message("newPanel.back"));
        cancel.setName("back");
        start = ScrollButton.create(Messages.message("startGame"));
        start.setName("start");
        gameOptions = ScrollButton.create(Messages.message("newPanel.gameOptions"));
        gameOptions.setName("gameOptions");

        readyBox = new JCheckBox(Messages.message("startGamePanel.iAmReady"));
        readyBox.setForeground(CREAM);
        readyBox.setOpaque(false);
        if (singlePlayerGame) {
            // If we set the ready flag to false then the player will
            // be able to change the settings as he likes.
            getMyPlayer().setReady(false);
            // Pretend as if the player is ready.
            readyBox.setSelected(true);
        } else {
            readyBox.setSelected(getMyPlayer().isReady());
        }

        // The nations, in a scroll pane as mods may add many.
        JPanel nations = transparent(new MigLayout("wrap 1, insets 0, gap 0 4px", "[center, 704px!]"));
        nations.add(this.flags);
        JLabel nativeHead = Utility.localizedLabel("startGamePanel.natives");
        nativeHead.setFont(FontLibrary.getScaledFont("header-plain-big"));
        nativeHead.setForeground(GOLD);
        nations.add(nativeHead, "gaptop 6px");
        nations.add(this.natives);
        JScrollPane scroll = new JScrollPane(nations,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);

        add(title, "gaptop 2px");
        add(hint, "gapbottom 8px");
        add(scroll, "width 730px!, height " + ((singlePlayer) ? 478 : 368) + "px!");
        if (!singlePlayerGame) {
            chat = new JTextField();
            chatArea = new JTextArea();
            chatArea.setEditable(false);
            chatArea.setLineWrap(true);
            chatArea.setWrapStyleWord(true);
            chatArea.setText("");
            for (javax.swing.text.JTextComponent c
                     : new javax.swing.text.JTextComponent[] { chat, chatArea }) {
                // The look and feel paints these fields dark: light text.
                c.setForeground(CREAM);
                c.setCaretColor(CREAM);
                c.setFont(FontLibrary.getScaledFont("normal-plain-smaller"));
            }
            JScrollPane chatScroll = new JScrollPane(chatArea,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            chatScroll.setBorder(BorderFactory.createLineBorder(new Color(0x36, 0x23, 0x18), 3));
            add(chatScroll, "width 730px!, height 70px!, gaptop 6px");
            add(chat, "width 730px!, split 2, gaptop 2px");
            add(readyBox, "gapleft 10px");
            chat.addActionListener(chatCmd);
            readyBox.addActionListener(readyBoxCmd);
        }
        JPanel buttons = transparent(new MigLayout("insets 12px 0 0 0, gap 0",
                "[200px!]push[260px!]push[200px!]"));
        buttons.add(cancel, "height " + ScrollButton.HEIGHT + "px!, growx");
        if (!singlePlayerGame) {
            buttons.add(gameOptions, "height " + ScrollButton.HEIGHT + "px!, growx");
        } else {
            buttons.add(new JLabel(), "");
        }
        buttons.add(start, "height " + ScrollButton.HEIGHT + "px!, growx");
        add(buttons, "width 730px!");

        start.addActionListener(startCmd);
        cancel.addActionListener(cancelCmd);
        gameOptions.addActionListener(gameOptionsCmd);

        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                cancel.doClick();
            }
        });

        refreshPlayersTable();
        setEnabled(true);
        setSize(getPreferredSize());
    }

    private static JPanel transparent(MigLayout layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }


    // The nations.

    /** Keep every state in a scenario, even when cultural templates are shared. */
    private Map<Nation, List<Player>> holders() {
        Map<Nation, List<Player>> map = new HashMap<>();
        for (Player p : getGame().getLivePlayerList()) {
            if (p.getNation() != null)
                map.computeIfAbsent(p.getNation(), n -> new ArrayList<>()).add(p);
        }
        return map;
    }

    /** The nations to show: of the rules and options, no homelands or forces. */
    private List<Nation> nations(boolean european) {
        final NationOptions options = getGame().getNationOptions();
        List<Nation> list = new ArrayList<>();
        for (Nation n : getSpecification().getNations()) {
            if (n.isUnknownEnemy() || options.getNations().get(n) == null) continue;
            final NationType t = n.getType();
            if (t == null || t.isREF()) continue;
            if (european ? t.isEuropean() : t.isIndian()) list.add(n);
        }
        return list;
    }

    private static String countryName(Nation nation, Player holder) {
        return (holder != null) ? Messages.message(holder.getCountryLabel())
            : Messages.message(StringTemplate.template("countryName")
                .add("%nation%", Messages.nameKey(nation.getId())));
    }

    private Image flagImage(Nation nation, Player holder) {
        final String key = (holder != null) ? MiniFlagImages.flagKey(holder)
            : MiniFlagImages.flagKey(nation.getSuffix(), false);
        try {
            return getImageLibrary().getDecorativeFlagImage(key, 120, 92);
        } catch (RuntimeException e) {
            logger.warning("No flag for " + nation.getId() + ": " + e.getMessage());
            return null;
        }
    }

    /** Rebuild the flags and natives from the current game. */
    private void rebuildNations() {
        final Player me = getMyPlayer();
        final PreGameController pgc = getFreeColClient().getPreGameController();
        final NationOptions options = getGame().getNationOptions();
        final Advantages advantages = options.getNationalAdvantages();
        final boolean admin = me.isAdmin();
        final boolean ready = me.isReady() && !this.singlePlayerGame;
        final Map<Nation, List<Player>> holders = holders();

        this.flags.removeAll();
        for (final Nation nation : nations(true)) {
            final List<Player> states = holders.getOrDefault(nation, java.util.Collections.emptyList());
            for (final Player holder : states.isEmpty()
                    ? java.util.Collections.<Player>singletonList(null) : states) {
                final String cardId = nation.getSuffix() + (states.size() > 1 ? "." + holder.getId() : "");
                final boolean own = holder == me;
                final boolean human = holder != null && !holder.isAI();
                final NationState state = options.getNationState(nation);
                final boolean on = holder != null || state != NationState.NOT_AVAILABLE;
                final ChoiceCard card = new ChoiceCard("nation." + cardId,
                    countryName(nation, holder), null, flagImage(nation, holder),
                    (this.singlePlayerGame) ? FLAG_CARD : FLAG_CARD_NETWORK)
                    .withGlow((own) ? GOLD : SILVER).withWoodBackground();
                card.setSelected(own || human);
                card.setGreyed(!on);
                if (human && (!own || !this.singlePlayerGame)) card.setBanner(holder.getName());
                final boolean choosable = !own && holder == null && !ready
                    && state == NationState.AVAILABLE;
                card.setToolTipText(Messages.message((choosable)
                    ? "startGamePanel.flag.choose"
                    : (own) ? "startGamePanel.flag.yours"
                    : (human) ? "startGamePanel.flag.taken"
                    : (!on) ? "startGamePanel.flag.off" : "startGamePanel.flag.computer"));
                card.addActionListener(ae -> {
                        if (choosable) {
                            pgc.setNation(nation);
                            pgc.setNationType(options.getNationType(nation));
                            refreshPlayersTable();
                        } else {
                            card.setSelected(own || human); // not a choice
                        }
                    });

                // Under the flag: customize, on/off, advantage.
                JPanel controls = transparent(new MigLayout("insets 0, gap 4px 0", ""));
                JButton custom = iconButton(new QuillIcon(), "startGamePanel.customize");
                custom.setName("customize." + cardId);
                custom.setEnabled(own && !ready);
                custom.addActionListener(ae -> getFreeColClient().getInGameController()
                    .showNationalIdentityPanel(false));
                JButton toggle = iconButton(new OnOffIcon(on), (on)
                    ? "startGamePanel.switchOff" : "startGamePanel.switchOn");
                toggle.setName("toggle." + cardId);
                toggle.setEnabled(admin && holder == null && !ready);
                toggle.addActionListener(ae -> {
                        pgc.setAvailable(nation, (on) ? NationState.NOT_AVAILABLE
                            : NationState.AVAILABLE);
                        refreshPlayersTable();
                    });
                controls.add(custom, "width 30px!, height 30px!");
                controls.add(toggle, "width 30px!, height 30px!");
                if (advantages == Advantages.NONE) {
                    // Chosen earlier: no national advantages.  Shown, greyed.
                    final JButton none = advantageButton(
                        Messages.message("model.advantages.none.name"), false);
                    none.setName("advantage." + cardId);
                    none.setEnabled(false);
                    none.setToolTipText(Messages.message("startGamePanel.advantage.none"));
                    controls.add(none, "width 98px!, height 30px!");
                } else {
                    final NationType current = (holder != null) ? holder.getNationType()
                        : options.getNationType(nation);
                    final boolean choose = advantages == Advantages.SELECTABLE && (own || admin) && !ready;
                    final JButton pill = advantageButton(
                        Messages.getName(current.getId()), choose);
                    pill.setName("advantage." + cardId);
                    pill.setToolTipText(Messages.message("startGamePanel.advantage")
                        + ": " + Messages.getName(current.getId()));
                    if (choose) {
                        pill.addActionListener(ae -> {
                                javax.swing.JPopupMenu menu = advantageMenu(nation, holder, current);
                                menu.show(pill, 0, pill.getHeight());
                            });
                    }
                    controls.add(pill, "width 98px!, height 30px!");
                }
                JPanel column = transparent(new MigLayout("wrap 1, insets 0, gap 0 2px", "[center]"));
                column.add(card);
                column.add(controls);
                this.flags.add(column);
            }
        }

        this.natives.removeAll();
        // One caption size for all the tribes: the one the longest name fits.
        java.awt.Font caption = FontLibrary.getScaledFont("normal-bold-smaller");
        final java.awt.FontMetrics probe = getFontMetrics(caption);
        int widest = 0;
        for (Nation n : nations(false)) {
            widest = Math.max(widest, probe.stringWidth(Messages.getName(n.getId())));
        }
        final int room = NATIVE_CARD.width - 2 * ChoiceCard.GLOW - 10 - 10;
        if (widest > room) {
            caption = caption.deriveFont(Math.max(9f, caption.getSize2D() * room / widest));
        }
        for (final Nation nation : nations(false)) {
            final NationState state = options.getNationState(nation);
            final List<Player> states = holders.getOrDefault(nation,
                java.util.Collections.emptyList());
            final Player holder = (states.isEmpty()) ? null : states.get(0);
            final boolean own = holder == me;
            final boolean human = holder != null && !holder.isAI();
            final boolean on = holder != null
                || state != NationState.NOT_AVAILABLE;
            Image arms;
            try {
                arms = getImageLibrary().getNationImage(nation, new Dimension(56, 56));
            } catch (RuntimeException e) {
                arms = null;
            }
            final ChoiceCard card = new ChoiceCard("native." + nation.getSuffix(),
                Messages.getName(nation.getId()), null, arms, NATIVE_CARD)
                .withSmallCaption(true).withCaptionFont(caption)
                .withGlow((own) ? GOLD : SILVER).withWoodBackground();
            card.setSelected(own || human);
            card.setGreyed(!on);
            final boolean choosable = !own && holder == null && !ready
                && state == NationState.AVAILABLE;
            card.setToolTipText((human && !own) ? holder.getName()
                : Messages.message((choosable) ? "startGamePanel.flag.choose"
                    : (own) ? "startGamePanel.flag.yours"
                    : (!on) ? "startGamePanel.flag.off"
                    : "startGamePanel.flag.computer"));
            card.addActionListener(ae -> {
                    if (choosable) {
                        pgc.setNation(nation);
                        refreshPlayersTable();
                    } else {
                        card.setSelected(own || human); // not a choice
                    }
                });

            // Beside the arms: the character, and on/off.
            final NativeCharacter current = nation.getNativeCharacter();
            final boolean choose = advantages == Advantages.SELECTABLE
                && (own || admin) && !ready;
            final JButton pill = advantageButton(
                Messages.message(current.getNameKey()), choose);
            pill.setName("character." + nation.getSuffix());
            pill.setToolTipText(characterTip(current));
            if (choose) {
                pill.addActionListener(ae -> characterMenu(nation)
                    .show(pill, 0, pill.getHeight()));
            }
            JButton toggle = iconButton(new OnOffIcon(on), (on)
                ? "startGamePanel.switchOff" : "startGamePanel.switchOn");
            toggle.setName("toggle." + nation.getSuffix());
            toggle.setEnabled(admin && holder == null && !ready);
            toggle.addActionListener(ae -> {
                    pgc.setAvailable(nation, (on) ? NationState.NOT_AVAILABLE
                        : NationState.AVAILABLE);
                    refreshPlayersTable();
                });
            JPanel beside = transparent(new MigLayout("wrap 1, insets 0, gap 0 4px", ""));
            beside.add(pill, "width 92px!, height 30px!");
            beside.add(toggle, "width 30px!, height 30px!");
            JPanel both = transparent(new MigLayout("insets 0, gap 0", ""));
            both.add(card);
            both.add(beside);
            this.natives.add(both);
        }
        this.flags.revalidate();
        this.natives.revalidate();
        repaint();
    }

    /** What a character means, wrapped to read. */
    private static String characterTip(NativeCharacter character) {
        return "<html><body style='width:240px'><b>"
            + Messages.message(character.getNameKey()) + "</b><br>"
            + Messages.message(character.getDescriptionKey()) + "</body></html>";
    }

    /** The characters to choose from for a native nation. */
    private javax.swing.JPopupMenu characterMenu(Nation nation) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        for (NativeCharacter character : NativeCharacter.values()) {
            javax.swing.JMenuItem item = new javax.swing.JMenuItem(
                Messages.message(character.getNameKey()));
            item.setName("character.choice." + character.getKey());
            item.setToolTipText(characterTip(character));
            item.addActionListener(event -> {
                menu.setVisible(false);
                if (character != nation.getNativeCharacter()) {
                    getFreeColClient().getPreGameController()
                        .setNativeCharacter(nation, character);
                    refreshPlayersTable();
                }
            });
            menu.add(item);
        }
        return menu;
    }

    /** Choices address the card's player, or retain a vacant nation's choice until creation. */
    private javax.swing.JPopupMenu advantageMenu(Nation nation, Player holder, NationType current) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        for (NationType type : getSpecification().getVisibleEuropeanNationTypes()) {
            javax.swing.JMenuItem item = new javax.swing.JMenuItem(Messages.getName(type.getId()));
            item.setName("advantage.choice." + type.getSuffix());
            item.addActionListener(event -> {
                menu.setVisible(false);
                if (type != current) {
                    getFreeColClient().getPreGameController().setNationType(nation, holder, type);
                    refreshPlayersTable();
                }
            });
            menu.add(item);
        }
        return menu;
    }

    /**
     * The national advantage under a flag: a parchment label that opens
     * the choices when the advantage may be chosen.
     */
    private static JButton advantageButton(String text, boolean choose) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                    RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x36, 0x23, 0x18));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.setColor((choose && getModel().isRollover())
                    ? new Color(0xf6, 0xe8, 0xc4) : PARCHMENT);
                g2.fillRoundRect(3, 3, getWidth() - 6, getHeight() - 6, 4, 4);
                java.awt.Font f = getFont();
                java.awt.FontMetrics fm = g2.getFontMetrics(f);
                final int room = getWidth() - ((choose) ? 22 : 10);
                while (f.getSize() > 9 && fm.stringWidth(getText()) > room) {
                    f = f.deriveFont((float)(f.getSize() - 1));
                    fm = g2.getFontMetrics(f);
                }
                g2.setFont(f);
                g2.setColor((choose) ? INK : new Color(0x4f, 0x33, 0x22));
                g2.drawString(getText(), 5 + (room - fm.stringWidth(getText())) / 2,
                    (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                if (!isEnabled()) {
                    g2.setColor(new Color(40, 25, 15, 130));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                }
                if (choose) { // a small arrow: there is a choice
                    int ax = getWidth() - 15, ay = getHeight() / 2 - 2;
                    g2.fillPolygon(new int[] { ax, ax + 8, ax + 4 },
                                   new int[] { ay, ay, ay + 5 }, 3);
                }
                g2.dispose();
            }
        };
        b.setFont(FontLibrary.getScaledFont((choose) ? "normal-bold-smaller"
                : "normal-plain-smaller"));
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setRolloverEnabled(choose);
        return b;
    }

    /** A small square button on parchment with a drawn icon. */
    private static JButton iconButton(Icon icon, String tipKey) {
        JButton b = new JButton(icon) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                    RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x36, 0x23, 0x18));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.setColor((getModel().isRollover() && isEnabled())
                    ? new Color(0xf6, 0xe8, 0xc4) : PARCHMENT);
                g2.fillRoundRect(3, 3, getWidth() - 6, getHeight() - 6, 4, 4);
                int x = (getWidth() - getIcon().getIconWidth()) / 2,
                    y = (getHeight() - getIcon().getIconHeight()) / 2;
                getIcon().paintIcon(this, g2, x, y);
                if (!isEnabled()) {
                    g2.setColor(new Color(40, 25, 15, 130));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                }
                g2.dispose();
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setToolTipText(Messages.message(tipKey));
        return b;
    }

    /** A quill: customize the nation. */
    private static final class QuillIcon implements Icon {
        public int getIconWidth() { return 18; }
        public int getIconHeight() { return 18; }
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            Path2D vane = new Path2D.Double();
            vane.moveTo(16, 1);
            vane.curveTo(9, 2, 4, 8, 3, 15);
            vane.curveTo(7, 13, 14, 9, 16, 1);
            vane.closePath();
            g2.setColor(new Color(0x7a, 0x4a, 0x2a));
            g2.fill(vane);
            g2.setColor(INK);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(15, 2, 1, 17);
            g2.dispose();
        }
    }

    /** A check (taking part) or a cross (not taking part). */
    private static final class OnOffIcon implements Icon {
        private final boolean on;
        OnOffIcon(boolean on) { this.on = on; }
        public int getIconWidth() { return 16; }
        public int getIconHeight() { return 16; }
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (on) {
                g2.setColor(new Color(0x3c, 0x7a, 0x2e));
                g2.drawPolyline(new int[] { 2, 6, 14 }, new int[] { 8, 13, 3 }, 3);
            } else {
                g2.setColor(new Color(0x9a, 0x2a, 0x1e));
                g2.drawLine(3, 3, 13, 13);
                g2.drawLine(13, 3, 3, 13);
            }
            g2.dispose();
        }
    }

    /**
     * Check that the user has not specified degenerate victory conditions
     * that are automatically true.
     *
     * @return True if the victory conditions are sensible.
     */
    private boolean checkVictoryConditions() {
        Specification spec = getSpecification();
        if (singlePlayerGame
            && spec.getBoolean(GameOptions.VICTORY_DEFEAT_EUROPEANS)
            && !spec.getBoolean(GameOptions.VICTORY_DEFEAT_REF)) {
            int n = count(getGame().getNationOptions().getNations().entrySet(),
                          e -> (e.getKey().getType().isEuropean()
                              && !e.getKey().isUnknownEnemy()
                              && e.getValue() != NationState.NOT_AVAILABLE));
            if (n == 0) {
                getGUI().showInformationPanel("info.noEuropeans");
                return false;
            }
        }
        return true;
    }

    /**
     * Displays a chat message to the user.
     *
     * @param senderName The name of the player who sent the chat
     *     message to the server.
     * @param message The chat message.
     * @param privateChat 'true' if the message is a private one, 'false'
     *     otherwise.
     */
    public void displayChat(String senderName, String message,
                            boolean privateChat) {
        if (chatArea == null) return;
        if (privateChat) {
            chatArea.append(senderName + " (" + Messages.message("private")
                + "): " + message + '\n');
        } else {
            chatArea.append(senderName + ": " + message + '\n');
        }
    }

    /**
     * Refreshes the nations and the choices that the players have made.
     */
    public void refreshPlayersTable() {
        if (start == null || getGame() == null || getMyPlayer() == null) return;
        rebuildNations();
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        // Do not propagate to superclass.  This panel is reused so
        // avoid the destructive cleanups in FreeColPanel.removeNotify.
        if (start == null) return;
        start.removeActionListener(startCmd);
        cancel.removeActionListener(cancelCmd);
        readyBox.removeActionListener(readyBoxCmd);
        gameOptions.removeActionListener(gameOptionsCmd);
        if (chat != null) chat.removeActionListener(chatCmd);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestFocus() {
        if (start != null) start.requestFocus();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (start == null) return;
        cancel.setEnabled(enabled);
        start.setEnabled(enabled && getFreeColClient().isAdmin());
        gameOptions.setEnabled(enabled);
        readyBox.setEnabled(enabled && !singlePlayerGame);
    }
}
