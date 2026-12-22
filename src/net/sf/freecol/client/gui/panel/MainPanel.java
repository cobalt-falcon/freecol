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

import java.awt.event.ActionEvent;
import java.util.logging.Logger;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingConstants;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.FreeCol;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.action.AboutAction;
import net.sf.freecol.client.gui.action.ActionManager;
import net.sf.freecol.client.gui.action.ContinueAction;
import net.sf.freecol.client.gui.action.MapEditorAction;
import net.sf.freecol.client.gui.action.NewAction;
import net.sf.freecol.client.gui.action.OpenAction;
import net.sf.freecol.client.gui.action.PreferencesAction;
import net.sf.freecol.client.gui.action.QuitAction;
import net.sf.freecol.common.io.FreeColDirectories;


/**
 * The initial panel where the user chooses from the main modes of operation.
 */
public final class MainPanel extends FreeColPanel {

    private static final Logger logger = Logger.getLogger(MainPanel.class.getName());

    private static final int MENU_BUTTON_WIDTH = 190;
    private static final int MENU_BUTTON_HEIGHT = 42;
    private static final int MENU_ICON_SIZE = 72;
    private static final int MENU_ENTRY_HEIGHT = 128;
    private static final int MENU_COLUMN_GAP = 10;

    private static final Color MENU_SHADOW_COLOR = new Color(0, 0, 0, 85);
    
    /**
     * The constructor that will add the items to this panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public MainPanel(FreeColClient freeColClient) {
        super(freeColClient, null, new MigLayout("wrap 1, insets 32px 32px 32px 32px, gap 0", "[center]"));
        
        setBorder(FreeColImageBorder.mainMenuBorder);
        
        boolean canContinue = FreeColDirectories.getLastSaveGameFile() != null;
        
        ActionManager am = getFreeColClient().getActionManager();
        MigPanel continueEntry = createMenuEntry(
                am.getFreeColAction(canContinue ? ContinueAction.id : NewAction.id),
                canContinue ? "continue" : "new");
        MigPanel newEntry = createMenuEntry(
                am.getFreeColAction(NewAction.id), "new");
        MigPanel openEntry = createMenuEntry(
                am.getFreeColAction(OpenAction.id), "load");
        MigPanel mapEditorEntry = createMenuEntry(
                am.getFreeColAction(MapEditorAction.id), "mapEditor");
        MigPanel preferencesEntry = createMenuEntry(
                am.getFreeColAction(PreferencesAction.id), "preferences");
        MigPanel aboutEntry = createMenuEntry(
                am.getFreeColAction(AboutAction.id), "about");
        JButton quitButton = createImportantButton(
                am.getFreeColAction(QuitAction.id));
        quitButton.setIcon(null);
        
        JLabel logoLabel = new JLabel( new ImageIcon(ImageLibrary.getUnscaledImage("image.mainmenu.title")) );
        add(logoLabel);
        
        //final JLabel versionLabel = new JLabel(FreeCol.getVersion());
        //versionLabel.setForeground(ImageLibrary.getColor("color.text.Wood.active"));
        //add(versionLabel);
        
        final MigPanel buttons = new MigPanel(new MigLayout(
            "wrap 2, insets 0, gap " + MENU_COLUMN_GAP + "px 10px",
            "[" + MENU_BUTTON_WIDTH + "px!, center][" + MENU_BUTTON_WIDTH + "px!, center]"));
        buttons.setOpaque(false);

        buttons.add(continueEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");
        if (canContinue) {
            buttons.add(newEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");
        }
        buttons.add(openEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");
        buttons.add(mapEditorEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");
        buttons.add(preferencesEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");
        buttons.add(aboutEntry, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_ENTRY_HEIGHT + "px!");

        buttons.add(quitButton,
                "newline, span 2, w " + (MENU_BUTTON_WIDTH * 2 + MENU_COLUMN_GAP)
                + "px!, h " + MENU_BUTTON_HEIGHT + "px!, center");
        
        add(buttons, "gapy 16px 0");
        
        setSize(getPreferredSize());
        
    }
    
    private JButton createImportantButton(Action action) {
        return ScrollButton.create(action);
    }
    
    private MigPanel createMenuEntry(Action action, String iconName) {
        final MigPanel entry = new MigPanel(
                new MigLayout("wrap 1, insets 0, gap 4px", "[center]"));
        entry.setOpaque(false);

        final JLabel iconLabel = createMenuIconLabel(iconName);

        final JButton button = createImportantButton(action);
        button.setIcon(null);
        button.setHorizontalAlignment(SwingConstants.CENTER);
        button.setHorizontalTextPosition(SwingConstants.CENTER);
        button.setVerticalTextPosition(SwingConstants.CENTER);
        
        iconLabel.setCursor( Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        iconLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (button.isEnabled()) {
                    button.getModel().setRollover(true);
                }
            }
            @Override
            public void mouseExited(MouseEvent e) {
                button.getModel().setRollover(false);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                if (button.isEnabled()
                        && e.getButton() == MouseEvent.BUTTON1) {
                    button.doClick();
                }
            }
        });
        
        entry.add(iconLabel, "w " + MENU_ICON_SIZE + "px!, h " + MENU_ICON_SIZE + "px!, center");
        entry.add(button, "w " + MENU_BUTTON_WIDTH + "px!, h " + MENU_BUTTON_HEIGHT + "px!, center");

        return entry;
    }

    private JLabel createMenuIconLabel(String iconName) {

        final BufferedImage iconImage =
                ImageLibrary.getUnscaledImage(
                        "image.mainmenu." + iconName);

        if (iconImage == null) {
            return new JLabel();
        }

        final JLabel label = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2d = (Graphics2D) g.create();

                int x = (getWidth() - iconImage.getWidth()) / 2;
                int y = (getHeight() - iconImage.getHeight()) / 2;

                drawShadowedImage(g2d, iconImage,
                        x, y, 2, 2, MENU_SHADOW_COLOR);

                g2d.dispose();
            }
        };

        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setOpaque(false);

        return label;
    }
    
    private void drawShadowedImage(Graphics2D g, BufferedImage image,
        int x, int y, int shadowOffsetX, int shadowOffsetY, Color shadowColor) {

        final BufferedImage shadow = new BufferedImage(
                image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

        final Graphics2D gs = shadow.createGraphics();
        gs.drawImage(image, 0, 0, null);
        gs.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_IN,
                shadowColor.getAlpha() / 255f));
        gs.setColor(new Color(
                shadowColor.getRed(),
                shadowColor.getGreen(),
                shadowColor.getBlue()));
        gs.fillRect(0, 0, shadow.getWidth(), shadow.getHeight());
        gs.dispose();

        g.drawImage(shadow, x + shadowOffsetX, y + shadowOffsetY, null);
        g.drawImage(image, x, y, null);
    }
    
    // Interface ActionListener

    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        // The actions are handled implicitly by the JButton/FreeColActions
        getGUI().removeComponent(this);
    }
}
