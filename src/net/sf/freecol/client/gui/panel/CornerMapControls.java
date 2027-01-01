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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Direction;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.ImageUtils;


/**
 * A collection of panels and buttons that are used to provide the
 * user with a more detailed view of certain elements on the map and
 * also to provide a means of input in case the user can't use the
 * keyboard.
 */
public final class CornerMapControls extends MapControls {

    /** The image library. */
    private final ImageLibrary lib;
    
    /** The compass rose graphic. */
    private final JLabel compassRose;

    private final JPanel hud;
    private final JPanel miniMapPanel = new JPanel(new BorderLayout());
    private final JPanel miniMapFrame = new JPanel(new BorderLayout());
    private final JPanel miniMapButtons = new JPanel(new FlowLayout(FlowLayout.CENTER));
    private final JScrollPane infoScroll;
    /** How the War of Independence stands, the upper part of the hud. */
    private final WarStatusPanel warStatus;
    private final MiniMapFreeColPanel editorMiniMap;
    private boolean editor;
    private Dimension miniMapSize;

    private Dimension canvasSize = new Dimension();
    
    
    /**
     * The basic constructor.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public CornerMapControls(final FreeColClient freeColClient) {
        super(freeColClient);

        this.lib = freeColClient.getGUI().getFixedImageLibrary();
        this.compassRose = this.lib.getCompassRose();
        this.compassRose.setFocusable(false);
        this.compassRose.setSize(this.compassRose.getPreferredSize());
        this.compassRose.addMouseListener(new MouseAdapter() {
                /**
                 * {@inheritDoc}
                 */
                @Override
                public void mouseClicked(MouseEvent e) {
                    Unit unit = getGUI().getActiveUnit();
                    if (unit == null) return;
                    int x = e.getX() - compassRose.getWidth()/2;
                    int y = e.getY() - compassRose.getHeight()/2;
                    double theta = Math.atan2(y, x) + Math.PI/2 + Math.PI/8;
                    if (theta < 0) {
                        theta += 2*Math.PI;
                    }
                    igc().moveUnit(unit, Direction.angleToDirection(theta));
                }
            });
    
        this.hud = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                paintWood(graphics, getWidth(), getHeight());
            }

            @Override
            protected void paintChildren(Graphics graphics) {
                super.paintChildren(graphics);
                BufferedImage nail = lib.getScaledImage("image.ui.minimap.nail");
                int inset = lib.scaleInt(7);
                int[] rows = { inset, miniMapPanel.getY(), getHeight() - inset - 1,
                    (warStatus.isVisible()) ? infoScroll.getY() : inset };
                for (int y : rows) {
                    graphics.drawImage(nail, inset - nail.getWidth() / 2,
                        y - nail.getHeight() / 2, null);
                    graphics.drawImage(nail, getWidth() - inset - 1 - nail.getWidth() / 2,
                        y - nail.getHeight() / 2, null);
                }
            }
        };
        hud.setName("mapHud");
        hud.setOpaque(false);
        this.infoScroll = new JScrollPane(infoPanel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        infoScroll.setOpaque(false);
        infoScroll.getViewport().setOpaque(false);
        infoScroll.setBorder(BorderFactory.createEmptyBorder());
        hud.add(infoScroll, BorderLayout.CENTER);

        miniMapFrame.setOpaque(false);
        miniMapPanel.setOpaque(false);
        miniMapButtons.setOpaque(false);
        miniMapButtons.add(miniMapToggleBorders);
        miniMapButtons.add(miniMapToggleFogOfWarButton);
        miniMapButtons.add(miniMapZoomOutButton);
        miniMapButtons.add(miniMapZoomInButton);
        miniMapPanel.add(miniMapFrame, BorderLayout.CENTER);
        miniMapPanel.add(miniMapButtons, BorderLayout.SOUTH);
        hud.add(miniMapPanel, BorderLayout.SOUTH);

        this.warStatus = new WarStatusPanel(lib);
        hud.add(warStatus, BorderLayout.NORTH);
        this.editorMiniMap = new MiniMapFreeColPanel(freeColClient);
        editorMiniMap.setLayout(new BorderLayout());
        infoPanel.addPropertyChangeListener("preferredSize", event -> layoutHud());
        updateLayoutIfNeeded();
    }

    private void paintWood(Graphics graphics, int width, int height) {
        Graphics2D g = (Graphics2D)graphics.create();
        BufferedImage walnut = ImageLibrary.getUnscaledImage("image.background.WoodDark");
        BufferedImage frame = ImageLibrary.getUnscaledImage("image.background.WoodDarker");
        ImageUtils.fillTexture(g, walnut, 0, 0, width, height);
        int rail = lib.scaleInt(11);
        ImageUtils.fillTexture(g, frame, 0, 0, rail, height);
        ImageUtils.fillTexture(g, frame, width - rail, 0, rail, height);
        ImageUtils.fillTexture(g, frame, rail, 0, width - 2 * rail, rail);
        ImageUtils.fillTexture(g, frame, rail, height - rail, width - 2 * rail, rail);
        paintSeam(g, frame, miniMapPanel.getY(), width, rail);
        if (warStatus.isVisible()) paintSeam(g, frame, infoScroll.getY(), width, rail);
        g.dispose();
    }

    private static void paintSeam(Graphics2D g, BufferedImage frame, int seam,
                                  int width, int rail) {
        ImageUtils.fillTexture(g, frame, rail, seam - rail / 2, width - 2 * rail, rail);
        g.setColor(new Color(0x885d3c));
        g.drawLine(rail, seam - rail / 2, width - rail, seam - rail / 2);
        g.setColor(new Color(0x382117));
        g.drawLine(rail, seam + rail / 2, width - rail, seam + rail / 2);
    }

    @Override
    public void updateLayoutIfNeeded() {
        super.updateLayoutIfNeeded();
        editor = getFreeColClient().isMapEditor();
        if (editor) {
            if (miniMap.getParent() != editorMiniMap) {
                infoScroll.getViewport().setView(null);
                editorMiniMap.add(miniMap, BorderLayout.CENTER);
                editorMiniMap.add(miniMapButtons, BorderLayout.SOUTH);
            }
            Dimension preferred = lib.scale(new Dimension(MINI_MAP_WIDTH, MINI_MAP_HEIGHT));
            preferred.height += miniMapButtons.getPreferredSize().height;
            editorMiniMap.setPreferredSize(preferred);
        } else if (miniMap.getParent() != miniMapFrame) {
            infoScroll.setViewportView(infoPanel);
            miniMapFrame.add(miniMap, BorderLayout.CENTER);
            miniMapPanel.add(miniMapButtons, BorderLayout.SOUTH);
        }
        Dimension size = lib.scale(new Dimension(234, 128));
        if (size.equals(miniMapSize)) return;
        miniMapSize = size;
        int padding = lib.scaleInt(8);
        hud.setBorder(BorderFactory.createCompoundBorder(FreeColImageBorder.woodenPanelBorder,
            BorderFactory.createEmptyBorder(padding, padding, padding, padding)));
        miniMapFrame.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createEmptyBorder(padding, 0, 0, 0), FreeColImageBorder.woodenPanelBorder));
        miniMapFrame.setPreferredSize(new Dimension(size.width, size.height + 2 * padding));
        ((FlowLayout)miniMapButtons.getLayout()).setHgap(lib.scaleInt(12));
        ((FlowLayout)miniMapButtons.getLayout()).setVgap(lib.scaleInt(3));
    }

    @Override
    public List<JComponent> getComponentsToAdd(Dimension newSize) {
        List<JComponent> ret = new ArrayList<>();
        if (getGame() == null) return ret;
        this.canvasSize = new Dimension(newSize);
        updateLayoutIfNeeded();
        if (editor) {
            if (infoPanel.getParent() == null) ret.add(infoPanel);
            if (editorMiniMap.getParent() == null) ret.add(editorMiniMap);
        } else {
            if (hud.getParent() == null) ret.add(hud);
            if (getClientOptions().getBoolean(ClientOptions.DISPLAY_COMPASS_ROSE)
                    && compassRose.getParent() == null) {
                compassRose.setLocation(newSize.width - compassRose.getWidth() - 20, 20);
                ret.add(compassRose);
            }
            this.unitButtons.stream().filter(b -> b.getParent() == null).forEach(ret::add);
            layoutHud();
            layoutUnitButtons();
        }
        return ret;
    }

    @Override
    public void update(GUI.ViewMode viewMode, Unit active, Tile tile) {
        super.update(viewMode, active, tile);
        layoutHud();
        layoutUnitButtons();
    }

    private void layoutHud() {
        if (editor || canvasSize.width == 0) return;
        Insets insets = hud.getInsets();
        Dimension navigation = miniMapPanel.getPreferredSize();
        int width = Math.max(navigation.width, lib.scaleInt(250)) + insets.left + insets.right;
        int margin = lib.scaleInt(12);
        warStatus.update(getMyPlayer());
        final int war = (warStatus.isVisible())
            ? warStatus.getPreferredSize().height : 0;
        int fixedHeight = war + navigation.height + insets.top + insets.bottom;
        int infoHeight = Math.min(infoPanel.getPreferredSize().height,
            Math.max(0, canvasSize.height - fixedHeight - lib.scaleInt(56)));
        int height = fixedHeight + infoHeight;
        hud.setBounds(canvasSize.width - width - margin, canvasSize.height - height - margin, width, height);
        hud.revalidate();
        hud.repaint();
    }

    private void layoutUnitButtons() {
        if (editor || canvasSize.width == 0) return;
        List<UnitButton> visible = unitButtons.stream().filter(UnitButton::isVisible).collect(Collectors.toList());
        if (visible.isEmpty()) return;
        int gap = lib.scaleInt(5);
        int available = Math.max(1, hud.getX() - 2 * gap);
        int widest = visible.stream().mapToInt(UnitButton::getWidth).max().orElse(1);
        int capacity = Math.max(1, (available + gap) / (widest + gap));
        int rowCount = (visible.size() + capacity - 1) / capacity;
        int perRow = (visible.size() + rowCount - 1) / rowCount;
        int rowHeight = visible.stream().mapToInt(UnitButton::getHeight).max().orElse(0);
        int y = canvasSize.height - rowCount * (rowHeight + gap) - gap;
        for (int first = 0; first < visible.size(); first += perRow) {
            layoutButtonRow(visible.subList(first, Math.min(first + perRow, visible.size())), y, gap);
            y += rowHeight + gap;
        }
    }

    private int rowWidth(List<UnitButton> buttons, int gap) {
        return buttons.stream().mapToInt(UnitButton::getWidth).sum() + (buttons.size() - 1) * gap;
    }

    private void layoutButtonRow(List<UnitButton> buttons, int y, int gap) {
        int width = rowWidth(buttons, gap);
        int x = Math.max(gap, Math.min((canvasSize.width - width) / 2, hud.getX() - width - gap));
        for (UnitButton ub : buttons) {
            ub.setLocation(x, y);
            x += ub.getWidth() + gap;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<JComponent> getComponentsPresent() {
        List<JComponent> ret = new ArrayList<>();
        
        if (hud.getParent() != null) ret.add(hud);
        if (editor) {
            if (isShowingOrIconified(infoPanel)) ret.add(infoPanel);
            if (isShowingOrIconified(editorMiniMap)) ret.add(editorMiniMap);
        }
        final boolean rose = getClientOptions()
            .getBoolean(ClientOptions.DISPLAY_COMPASS_ROSE);
        if (rose && this.compassRose.getParent() != null) ret.add(this.compassRose);
        for (UnitButton ub : this.unitButtons) {
            if (ub.getParent() != null) ret.add(ub);
        }
        return ret;
    }
        
    private boolean isShowingOrIconified(JComponent panel) {
        final JInternalFrame f = (JInternalFrame) SwingUtilities.getAncestorOfClass(JInternalFrame.class, panel);
        if (f != null && f.isIcon()) {
            return true;
        }
        return panel.isShowing();
    }
}
