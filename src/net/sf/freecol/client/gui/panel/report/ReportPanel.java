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

package net.sf.freecol.client.gui.panel.report;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JViewport;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.panel.FreeColImageBorder;
import net.sf.freecol.client.gui.panel.FreeColPanel;
import net.sf.freecol.client.gui.panel.FreeColScrollLabel;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Europe;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Map;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;

/**
 * This panel displays a report.
 */
public class ReportPanel extends FreeColPanel {
    
    protected static final Logger logger = Logger.getLogger(ReportPanel.class.getName());
    
    private final BufferedImage reportBackground;
    
    private Component reportContent;
    
    protected static final Color REPORT_OVERLAY = new Color(29, 19, 13, 200);
    
    private static final String SCROLL_PANE_SIZE = "cell 0 1, grow, wmin 0, hmin 0";
    
    protected final JPanel reportPanel;
    
    protected final JLabel header;
    
    protected JScrollPane scrollPane;
    
    /**
     * Creates the basic FreeCol report panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param key A key for the title.
     */
    protected ReportPanel(FreeColClient freeColClient, String key) {
        
        super(freeColClient, "ReportPanelUI", new MigLayout("wrap 1", "[grow,fill]", "[][grow,fill][]"));
        
        final ImageResource backgroundResource =
                ResourceManager.getImageResource(
                        "image.background." + getClass().getSimpleName(),
                        false);
        
        this.reportBackground = backgroundResource == null
                ? null : backgroundResource.getImage();
        
        final float scale = getImageLibrary().getScaleFactor();
        header = new FreeColScrollLabel(
            Utility.localizedHeader(Messages.nameKey(key),
                                    Utility.FONTSPEC_TITLE),
            "title",
            Math.round(64 * scale),
            Math.round(320 * scale));
        // The scroll artwork is taller than JLabel's text-based minimum.
        // Keep it intact when the report body needs to scroll.
        add(header, "cell 0 0, alignx center, wmax pref, h pref!, shrinky 0");

        reportPanel = new MigPanel("ReportPanelUI");
        reportPanel.setOpaque(true);
        reportPanel.setBorder(createBorder());

        scrollPane = new JScrollPane(reportPanel,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.getVerticalScrollBar().setUnitIncrement( 16 );
        reportContent = scrollPane;
        add(scrollPane, SCROLL_PANE_SIZE);
        add(okButton, "cell 0 2, align center, w pref!");
        
        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                okButton.doClick();
            }
        });

        final int width = (int) (1050 * getImageLibrary().getScaleFactor());
        final int height = (int) (725 * getImageLibrary().getScaleFactor());
        
        getGUI().restoreSavedSize(this, new Dimension(width, height));
    }
    
    @Override
    public boolean isFullscreen() {
        return reportBackground != null;
    }
    
    protected boolean shadeReportContent() {
        return true;
    }
    
    @Override
    protected void paintComponent(Graphics g) {

        if (reportBackground == null) {
            super.paintComponent(g);
            return;
        }

        final int w = getWidth();
        final int h = getHeight();

        if (w <= 0 || h <= 0) return;

        final double scale = Math.max(
                (double) w / reportBackground.getWidth(),
                (double) h / reportBackground.getHeight());

        final int iw = (int) Math.ceil(
                reportBackground.getWidth() * scale);

        final int ih = (int) Math.ceil(
                reportBackground.getHeight() * scale);

        final Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2.setColor(getBackground());
        g2.fillRect(0, 0, w, h);

        net.sf.freecol.common.util.ImageUtils.drawScaled(g2, reportBackground,
                (w - iw) / 2, (h - ih) / 2, iw, ih);
        
        // Darken the report content area.
        if (reportContent != null && shadeReportContent()) {
            g2.setColor(REPORT_OVERLAY);
            g2.fillRect(
                    reportContent.getX(),
                    reportContent.getY(),
                    reportContent.getWidth(),
                    reportContent.getHeight());
        }

        g2.dispose();
        
    }
    
    @Override
    public void addNotify() {
        super.addNotify();
        
        if (reportBackground != null) {
            setOpaque(true);
            
            for (Component child : getComponents()) {
                makeReportTransparent(child);
            }
        }
    }
    
    private void makeReportTransparent(Component component) {
        
        if (component instanceof JPanel) {
            ((JPanel) component).setOpaque(false);
        
        } else if (component instanceof JScrollPane) {
            ((JScrollPane) component).setOpaque(false);
        
        } else if (component instanceof JViewport) {
            JViewport viewport = (JViewport) component;
            viewport.setOpaque(false);
            viewport.setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        
        } else if (component instanceof JTabbedPane) {
            ((JTabbedPane) component).setOpaque(false);
        }
        
        if (component instanceof Container) {
            for (Component child :
                    ((Container) component).getComponents()) {
                makeReportTransparent(child);
            }
        }
    }
    
    /**
     * Prepares this panel to be displayed.
     */
    public void initialize() {
        reportPanel.removeAll();
        reportPanel.doLayout();
    }

    private Border createBorder() {
        return new EmptyBorder(20, 20, 20, 20);
    }
    
    protected void styleReportBox(JPanel panel) {
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createCompoundBorder(
                FreeColImageBorder.simpleButtonBorder,
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
    }
    
    protected JLabel createUnitTypeLabel(AbstractUnit au) {
        UnitType unitType = au.getType(getSpecification());
        String roleId = au.getRoleId();
        int count = au.getNumber();
        ImageIcon unitIcon = new ImageIcon(getImageLibrary()
            .getSmallUnitTypeImage(unitType, getMyPlayer(), roleId, (count == 0)));
        JLabel unitLabel = new JLabel(unitIcon);
        unitLabel.setText(String.valueOf(count));
        if (count == 0) {
            unitLabel.setForeground(Color.GRAY);
        }
        unitLabel.setToolTipText(au.getDescription());
        return unitLabel;
    }

    protected String getLocationLabelFor(Unit unit) {
        if (unit.getDestination() instanceof Map) {
            return Messages.message("sailingToAmerica");
        } else if (unit.getDestination() instanceof Europe) {
            return Messages.message("sailingToEurope");
        } else {
            return Messages.message(unit.getLocation()
                .getLocationLabelFor(unit.getOwner()));
        }
    }
    
    protected void setMainComponent(Component main) {
        remove(scrollPane);
        reportContent = main;
        add(main, SCROLL_PANE_SIZE);
    }
    
    // Interface ActionListener
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void actionPerformed(ActionEvent ae) {
        final String command = ae.getActionCommand();
        if (OK.equals(command)) {
            getGUI().removeComponent(this);
        } else {
            FreeColGameObject fco = getGame().getFreeColGameObject(command);
            if (fco != null) {
                getGUI().displayObject(fco);
            } else {
                getGUI().showColopediaPanel(command);
            }
        }
    }

    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        super.removeNotify();

        removeAll();
        scrollPane = null;
    }
}
