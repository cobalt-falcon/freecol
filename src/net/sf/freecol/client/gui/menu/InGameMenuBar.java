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

package net.sf.freecol.client.gui.menu;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.event.KeyEvent;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.action.AssignTradeRouteAction;
import net.sf.freecol.client.gui.action.AttackRangedAction;
import net.sf.freecol.client.gui.action.BuildColonyAction;
import net.sf.freecol.client.gui.action.ClaimLandAction;
import net.sf.freecol.client.gui.action.DestroyFortAction;
import net.sf.freecol.client.gui.action.CenterAction;
import net.sf.freecol.client.gui.action.ChangeAction;
import net.sf.freecol.client.gui.action.ChangeWindowedModeAction;
import net.sf.freecol.client.gui.action.ChatAction;
import net.sf.freecol.client.gui.action.ClearOrdersAction;
import net.sf.freecol.client.gui.action.DeclareIndependenceAction;
import net.sf.freecol.client.gui.action.DisbandUnitAction;
import net.sf.freecol.client.gui.action.DisplayBordersAction;
import net.sf.freecol.client.gui.action.DisplayRegionNamesAction;
import net.sf.freecol.client.gui.action.DisplayFogOfWarAction;
import net.sf.freecol.client.gui.action.DisplayGridAction;
import net.sf.freecol.client.gui.action.DisplayTileTextAction;
import net.sf.freecol.client.gui.action.DisplayTileTextAction.DisplayText;
import net.sf.freecol.client.gui.action.EndTurnAction;
import net.sf.freecol.client.gui.action.EuropeAction;
import net.sf.freecol.client.gui.action.ExecuteGotoOrdersAction;
import net.sf.freecol.client.gui.action.FindSettlementAction;
import net.sf.freecol.client.gui.action.FortifyAction;
import net.sf.freecol.client.gui.action.MergeTreasureAction;
import net.sf.freecol.client.gui.action.SplitTreasureAction;
import net.sf.freecol.client.gui.action.FreeColAction;
import net.sf.freecol.client.gui.action.GotoAction;
import net.sf.freecol.client.gui.action.GotoTileAction;
import net.sf.freecol.client.gui.action.LoadAction;
import net.sf.freecol.client.gui.action.MapControlsAction;
import net.sf.freecol.client.gui.action.NewAction;
import net.sf.freecol.client.gui.action.OpenAction;
import net.sf.freecol.client.gui.action.PreferencesAction;
import net.sf.freecol.client.gui.action.QuitAction;
import net.sf.freecol.client.gui.action.ReconnectAction;
import net.sf.freecol.client.gui.action.RenameAction;
import net.sf.freecol.client.gui.action.ReportCargoAction;
import net.sf.freecol.client.gui.action.ReportColonyAction;
import net.sf.freecol.client.gui.action.ReportContinentalCongressAction;
import net.sf.freecol.client.gui.action.ReportEducationAction;
import net.sf.freecol.client.gui.action.ReportExplorationAction;
import net.sf.freecol.client.gui.action.ReportForeignAction;
import net.sf.freecol.client.gui.action.ReportHighScoresAction;
import net.sf.freecol.client.gui.action.LedgerAction;
import net.sf.freecol.client.gui.action.ReportHistoryAction;
import net.sf.freecol.client.gui.action.ReportIndianAction;
import net.sf.freecol.client.gui.action.ReportLabourAction;
import net.sf.freecol.client.gui.action.ReportMilitaryAction;
import net.sf.freecol.client.gui.action.ReportForcesAction;
import net.sf.freecol.client.gui.action.ReportNavalAction;
import net.sf.freecol.client.gui.action.ReportProductionAction;
import net.sf.freecol.client.gui.action.ReportReligionAction;
import net.sf.freecol.client.gui.action.ReportRequirementsAction;
import net.sf.freecol.client.gui.action.ReportTradeAction;
import net.sf.freecol.client.gui.action.ReportTurnAction;
import net.sf.freecol.client.gui.action.RetireAction;
import net.sf.freecol.client.gui.action.SaveAction;
import net.sf.freecol.client.gui.action.SaveAndQuitAction;
import net.sf.freecol.client.gui.action.SentryAction;
import net.sf.freecol.client.gui.action.ShowDifficultyAction;
import net.sf.freecol.client.gui.action.ShowGameOptionsAction;
import net.sf.freecol.client.gui.action.ShowMainAction;
import net.sf.freecol.client.gui.action.ShowMapGeneratorOptionsAction;
import net.sf.freecol.client.gui.action.SkipUnitAction;
import net.sf.freecol.client.gui.action.TilePopupAction;
import net.sf.freecol.client.gui.action.ToggleViewModeAction;
import net.sf.freecol.client.gui.action.TradeRouteAction;
import net.sf.freecol.client.gui.action.UnloadAction;
import net.sf.freecol.client.gui.action.WaitAction;
import net.sf.freecol.client.gui.action.ZoomInAction;
import net.sf.freecol.client.gui.action.ZoomOutAction;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.TileImprovementType;
import net.sf.freecol.client.gui.plaf.LAFUtilities;


/**
 * This is the menu bar used in-game.
 *
 * That is, the menu bar that is displayed on the top left corner of the
 * {@code Canvas}.
 *
 * @see MapEditorMenuBar
 */
public class InGameMenuBar extends FreeColMenuBar {

    private final GameStatusDisplay status;

    /**
     * Creates a new {@code FreeColMenuBar}. This menu bar will include
     * all of the submenus and items.
     *
     * @param freeColClient The main controller.
     */
    public InGameMenuBar(FreeColClient freeColClient) {
        super(freeColClient);
        this.status = new GameStatusDisplay(freeColClient);
        setOpaque(false);
        setLayout(null);
        reset();
    }


    /**
     * Resets this menu bar.
     */
    @Override
    public final void reset() {
        removeAll();

        buildGameMenu();
        buildManageMenu();
        buildViewMenu();
        buildOrdersMenu();
        buildReportMenu();
        buildLedgerMenu();
        buildColopediaMenu();
        final net.sf.freecol.common.model.Player player
            = this.freeColClient.getMyPlayer();
        if (player != null && player.isIndian()) removeEuropean();

        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
            add(new DebugMenu(this.freeColClient));
        }

        add(this.status);
        update();
    }

    /** Leave out what a native nation has no use for. */
    private void removeEuropean() {
        for (Component c : getComponents()) {
            if (!(c instanceof JMenu)) continue;
            final JMenu menu = (JMenu)c;
            boolean separate = false;
            for (Component item : menu.getMenuComponents()) {
                if (item instanceof javax.swing.JMenuItem) {
                    final javax.swing.Action action
                        = ((javax.swing.JMenuItem)item).getAction();
                    if (action instanceof FreeColAction
                        && !((FreeColAction)action).isForNatives()) {
                        menu.remove(item);
                    } else {
                        separate = true;
                    }
                } else if (separate) { // One line between two groups
                    separate = false;
                } else {
                    menu.remove(item);
                }
            }
            final int n = menu.getMenuComponentCount();
            if (n > 0 && !separate) menu.remove(n - 1);
            if (menu.getMenuComponentCount() == 0) remove(menu);
        }
    }

    private void buildGameMenu() {
        // --> Game
        JMenu menu = Utility.localizedMenu("menuBar.game");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_G);

        menu.add(getMenuItem(NewAction.id));
        menu.add(getMenuItem(OpenAction.id));
        menu.add(getMenuItem(SaveAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(PreferencesAction.id));
        menu.add(getMenuItem(ReconnectAction.id));

        menu.addSeparator();

        // The mods this game runs with, and the heraldry editor.
        javax.swing.JMenuItem mods = Utility.localizedMenuItem("menuBar.game.activeMods");
        mods.setOpaque(false);
        mods.addActionListener(ae -> showActiveMods());
        menu.add(mods);
        javax.swing.JMenuItem heraldry = Utility.localizedMenuItem("menuBar.game.heraldryEditor");
        heraldry.setOpaque(false);
        heraldry.addActionListener(ae -> net.sf.freecol.tools.HeraldryEditor
            .openInGame(this.freeColClient));
        menu.add(heraldry);

        menu.addSeparator();

        menu.add(getMenuItem(ChatAction.id));
        menu.add(getMenuItem(EndTurnAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(ShowMainAction.id));
        menu.add(getMenuItem(ReportHighScoresAction.id));
        menu.add(getMenuItem(RetireAction.id));
        menu.add(getMenuItem(SaveAndQuitAction.id));
        menu.add(getMenuItem(QuitAction.id));
        
        add(menu);
    }

    /** Tell which mods this game uses (exactly those of its save). */
    private void showActiveMods() {
        final java.util.List<net.sf.freecol.common.io.FreeColModFile> mods
            = this.freeColClient.getClientOptions().getActiveMods();
        StringBuilder sb = new StringBuilder();
        for (var m : mods) {
            sb.append("\n\u2022 ").append(m.getDisplayName()).append(' ')
                .append(m.getVersion()).append(" (").append(m.getId()).append(')');
        }
        this.freeColClient.getGUI().showInformationPanel(mods.isEmpty()
            ? StringTemplate.key("activeMods.none")
            : StringTemplate.template("activeMods.list")
                .addName("%mods%", sb.toString()));
    }

    private void buildManageMenu() {
        // --> Manage: the realm's identity, its colonies, its independence.
        JMenu menu = Utility.localizedMenu("menuBar.manage");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_M);

        menu.add(getMenuItem(net.sf.freecol.client.gui.action.NationalIdentityAction.id));
        menu.addSeparator();
        menu.add(getMenuItem(net.sf.freecol.client.gui.action.ManageColonyAction.id));
        menu.addSeparator();
        menu.add(getMenuItem(DeclareIndependenceAction.id));

        add(menu);
    }

    private void buildViewMenu() {
        // --> View
        JMenu menu = Utility.localizedMenu("menuBar.view");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_V);

        menu.add(getCheckBoxMenuItem(MapControlsAction.id));
        menu.add(getCheckBoxMenuItem(DisplayGridAction.id));
        menu.add(getCheckBoxMenuItem(DisplayBordersAction.id));
        menu.add(getCheckBoxMenuItem(DisplayRegionNamesAction.id));
        menu.add(getCheckBoxMenuItem(DisplayFogOfWarAction.id));
        menu.add(getMenuItem(ToggleViewModeAction.id));
        menu.add(getCheckBoxMenuItem(ChangeWindowedModeAction.id));

        menu.addSeparator();
        ButtonGroup group = new ButtonGroup();
        for (DisplayText type : DisplayText.values()) {
            menu.add(getRadioButtonMenuItem(DisplayTileTextAction.id
                    + type.getKey(), group));
        }

        menu.addSeparator();
        menu.add(getMenuItem(CenterAction.id));
        menu.add(getMenuItem(TilePopupAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(EuropeAction.id));
        menu.add(getMenuItem(TradeRouteAction.id));
        menu.add(getMenuItem(FindSettlementAction.id));

        add(menu);
    }

    private void buildOrdersMenu() {
        final Specification spec = this.freeColClient.getGame()
            .getSpecification();
        // --> Orders
        JMenu menu = Utility.localizedMenu("menuBar.orders");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_O);

        if (spec.hasAbility(Ability.HITPOINTS_COMBAT_MODEL)) {
            menu.add(getMenuItem(AttackRangedAction.id));
        }
        
        menu.add(getMenuItem(SentryAction.id));
        menu.add(getMenuItem(FortifyAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(GotoAction.id));
        menu.add(getMenuItem(GotoTileAction.id));
        menu.add(getMenuItem(ExecuteGotoOrdersAction.id));
        menu.add(getMenuItem(AssignTradeRouteAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(BuildColonyAction.id));
        menu.add(getMenuItem(ClaimLandAction.id));
        menu.add(getMenuItem(DestroyFortAction.id));
        // Insert all Improvements here:
        for (TileImprovementType type : spec.getTileImprovementTypeList()) {
            if (!type.isNatural()) {
                menu.add(getMenuItem(type.getSuffix() + "Action"));
            }
        }
        menu.addSeparator();

        menu.add(getMenuItem(LoadAction.id));
        menu.add(getMenuItem(UnloadAction.id));
        menu.add(getMenuItem(SplitTreasureAction.id));
        menu.add(getMenuItem(MergeTreasureAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(WaitAction.id));
        menu.add(getMenuItem(SkipUnitAction.id));
        menu.add(getMenuItem(ChangeAction.id));

        menu.addSeparator();

        menu.add(getMenuItem(ClearOrdersAction.id));
        menu.add(getMenuItem(RenameAction.id));
        menu.add(getMenuItem(DisbandUnitAction.id));

        add(menu);
    }

    /** How it came to be as it is. */
    private void buildLedgerMenu() {
        final JMenu menu = Utility.localizedMenu("menuBar.ledger");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_L);

        for (String part : LedgerAction.PARTS) menu.add(getMenuItem(part));
        menu.add(getMenuItem(ReportHistoryAction.id));

        add(menu);
    }

    private void buildReportMenu() {
        // --> Report

        JMenu menu = Utility.localizedMenu("menuBar.report");
        menu.setOpaque(false);
        menu.setMnemonic(KeyEvent.VK_R);

        menu.add(getMenuItem(ReportReligionAction.id));
        menu.add(getMenuItem(ReportLabourAction.id));
        menu.add(getMenuItem(ReportColonyAction.id));
        menu.add(getMenuItem(ReportForeignAction.id));
        menu.add(getMenuItem(ReportIndianAction.id));
        menu.add(getMenuItem(ReportContinentalCongressAction.id));
        menu.add(getMenuItem(ReportMilitaryAction.id));
        menu.add(getMenuItem(ReportNavalAction.id));
        menu.add(getMenuItem(ReportForcesAction.id));
        menu.add(getMenuItem(ReportTradeAction.id));
        menu.add(getMenuItem(ReportTurnAction.id));
        menu.add(getMenuItem(ReportRequirementsAction.id));
        menu.add(getMenuItem(ReportCargoAction.id));
        menu.add(getMenuItem(ReportExplorationAction.id));
        menu.add(getMenuItem(ReportProductionAction.id));
        menu.add(getMenuItem(ReportEducationAction.id));
        menu.add(getMenuItem(ShowDifficultyAction.id));
        menu.add(getMenuItem(ShowGameOptionsAction.id));
        menu.add(getMenuItem(ShowMapGeneratorOptionsAction.id));

        add(menu);
    }



    private Dimension menuSize() {
        final Insets insets = getInsets();
        final Dimension size = new Dimension(insets.left + insets.right, 0);
        for (Component component : getComponents()) {
            if (component instanceof JMenu) {
                final Dimension menu = component.getPreferredSize();
                size.width += menu.width;
                size.height = Math.max(size.height, menu.height);
            }
        }
        size.height += insets.top + insets.bottom;
        return size;
    }

    @Override
    public Dimension getPreferredSize() {
        final Dimension menus = menuSize();
        if (!this.status.isActive()) return menus;

        final Dimension plaque = this.status.getPreferredSize();
        final int gap = this.status.scale(10);
        final int offset = this.status.scale(2);
        final int available = (getParent() == null) ? getWidth() : getParent().getWidth();
        final int width = menus.width + plaque.width + 2 * gap;
        final int top = (available > 0 && available < width) ? menus.height + offset : offset;
        return new Dimension(width, Math.max(menus.height, top + plaque.height + offset));
    }

    @Override
    public Dimension getMinimumSize() {
        final Dimension menus = menuSize();
        if (!this.status.isActive()) return menus;

        final Dimension plaque = this.status.getMinimumSize();
        return new Dimension(Math.max(menus.width, plaque.width + this.status.scale(20)),
                             menus.height + plaque.height + this.status.scale(4));
    }

    @Override
    public void doLayout() {
        final Dimension menus = menuSize();
        final Insets insets = getInsets();
        final boolean leftToRight = getComponentOrientation().isLeftToRight();
        int menuX = leftToRight ? insets.left : getWidth() - insets.right;
        for (Component component : getComponents()) {
            if (component instanceof JMenu) {
                final int width = component.getPreferredSize().width;
                component.setBounds(leftToRight ? menuX : menuX - width, insets.top,
                                    width, menus.height - insets.top - insets.bottom);
                menuX += leftToRight ? width : -width;
            }
        }
        if (!this.status.isActive()) {
            this.status.setBounds(0, 0, 0, 0);
            return;
        }

        final Dimension plaque = this.status.getPreferredSize();
        final int gap = this.status.scale(10);
        final int offset = this.status.scale(2);
        final int width = Math.max(0, Math.min(plaque.width, getWidth() - 2 * gap));
        final boolean stacked = getWidth() < menus.width + plaque.width + 2 * gap;
        this.status.setBounds(leftToRight ? getWidth() - gap - width : gap,
                              stacked ? menus.height + offset : offset, width, plaque.height);
    }

    public int getMenuStripHeight() {
        return menuSize().height;
    }

    @Override
    public boolean contains(int x, int y) {
        return super.contains(x, y)
            && (y < getMenuStripHeight() || this.status.getBounds().contains(x, y));
    }

    @Override
    public void paintComponent(Graphics g) {
        Graphics strip = g.create(0, 0, getWidth(), getMenuStripHeight());
        try {
            LAFUtilities.drawTiledImage(ImageLibrary.getMenuBarBackground(), strip, this, null);
        } finally {
            strip.dispose();
        }
    }

    @Override
    protected void paintBorder(Graphics g) {
        if (isBorderPainted() && getBorder() != null) {
            getBorder().paintBorder(this, g, 0, 0, getWidth(), menuSize().height);
        }
    }
}
