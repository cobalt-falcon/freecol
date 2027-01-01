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
import java.util.List;
import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.MoodBead;
import net.sf.freecol.client.gui.panel.report.ReportIndianPanel;
import net.sf.freecol.common.debug.DebugUtils;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.RoadNetwork;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.resources.ResourceManager;


/**
 * This panel is used to show information about an Indian settlement.
 */
public final class IndianSettlementPanel extends FreeColPanel {

    @SuppressWarnings("unused")
    private static final Logger logger = Logger.getLogger(IndianSettlementPanel.class.getName());


    /**
     * Creates a panel to show information about a native settlement.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param is The {@code IndianSettlement} to display.
     */
    public IndianSettlementPanel(FreeColClient freeColClient,
                                 IndianSettlement is) {
        super(freeColClient, null,
              new MigLayout("wrap 2, gapx 20", "", ""));

        ImageLibrary lib = getImageLibrary();
        JLabel settlementLabel = new JLabel(new ImageIcon(lib
                .getScaledSettlementImage(is)));
        final Player indian = is.getOwner();
        final Player player = getMyPlayer();
        boolean contacted = is.hasContacted(player);
        boolean visited = is.hasVisited(player);
        String text = Messages.message(is.getLocationLabelFor(player))
            + ", "
            + Messages.message(StringTemplate
                .template(is.isCapital()
                    ? "indianSettlementPanel.indianCapitalSized"
                    : "indianSettlementPanel.indianSettlementSized")
                .addStringTemplate("%nation%", indian.getNationLabel())
                .add("%size%", is.getSizeNameKey()));
        if (is.worthScouting(player)) {
            text += ResourceManager.getString("unscoutedIndianSettlement");
        }
        settlementLabel.setText(text);
        add(settlementLabel);

        final Unit missionary = is.getMissionary();
        if (missionary != null) {
            add(Utility.localizedLabel(missionary.getLabel(Unit.UnitLabelType.NATIONAL),
                new ImageIcon(lib.getSmallUnitImage(missionary)),
                JLabel.CENTER));
        }

        if (is.isCapital()) {
            add(Utility.localizedLabel("nativeLeader.lives"), "newline");
            add(Utility.localizedLabel(indian.getChiefLabel()));
        }

        final Tension tension = MoodBead.getKnown(is, player);
        if (tension != null) {
            final boolean current = is.isAlarmCurrent(player);
            final JLabel mood = MoodBead.decorate(new JLabel(), lib, tension, current);
            if (!current) {
                mood.setText(mood.getText() + " ("
                    + ReportIndianPanel.knownSince(is, player) + ")");
            }
            add(Utility.localizedLabel("nativeTownPanel.mood"), "newline");
            add(mood);
        }

        add(Utility.localizedLabel("indianSettlementPanel.learnableSkill"),
            "newline");
        final UnitType skillType = is.getLearnableSkill();
        add(Utility.localizedLabel(is.getLearnableSkillLabel(visited),
                ((visited && skillType != null)
                    ? new ImageIcon(lib.getSmallUnitTypeImage(skillType))
                    : null),
                JLabel.CENTER));

        // What they think of others takes a missionary to find out
        if (is.hasMissionary(player) || DebugUtils.canShowNativeTown(freeColClient)) {
            add(Utility.localizedLabel("indianSettlementPanel.mostHated"),
                "newline");
            final Player mostHated = is.getMostHated();
            add(Utility.localizedLabel(is.getMostHatedLabel(contacted),
                    ((contacted && mostHated != null)
                        ? new ImageIcon(lib.getSmallNationImage(mostHated))
                        : null),
                    JLabel.CENTER));
        }

        GoodsType gt;
        List<StringTemplate> wants = is.getWantedGoodsLabel(0, player);
        add(Utility.localizedLabel("indianSettlementPanel.highlyWanted"),
            "newline");
        JLabel label = Utility.localizedLabel(wants.get(0),
            ((visited && (gt = is.getWantedGoods(0)) != null)
                ? new ImageIcon(lib.getScaledGoodsTypeImage(gt))
                : null),
            JLabel.CENTER);
        if (wants.size() > 1) Utility.localizeToolTip(label, wants.get(1));
        add(label);
        add(Utility.localizedLabel("indianSettlementPanel.otherWanted"),
            "newline");
        final int n = is.getWantedGoodsCount();
        String x = "split " + ((n <= 1) ? "1" : Integer.toString(n-1));
        for (int i = 1; i < n; i++) {
            wants = is.getWantedGoodsLabel(i, player);
            label = Utility.localizedLabel(wants.get(0),
                ((visited && (gt = is.getWantedGoods(i)) != null)
                    ? new ImageIcon(lib.getScaledGoodsTypeImage(gt))
                    : null),
                JLabel.CENTER);
            if (wants.size() > 1) Utility.localizeToolTip(label, wants.get(1));
            add(label, x);
            x = null;
        }

        add(Utility.localizedLabel("roadNetwork.linkedTo"), "newline");
        add(new JLabel(RoadNetwork.getLinkedNames(is, player)));

        // To see all of the town takes a missionary there, or the debug mode
        final boolean debug = DebugUtils.canShowNativeTown(freeColClient);
        if (debug || (missionary != null && player.owns(missionary))) {
            JButton town = Utility.localizedButton("nativeTownPanel.show");
            town.addActionListener((ActionEvent ae) -> {
                    okButton.doClick();
                    if (debug) {
                        DebugUtils.showNativeTown(freeColClient, is);
                    } else {
                        igc().viewNativeTown(is);
                    }
                });
            add(town, "newline 20, span, split 2");
            add(okButton, "tag ok");
        } else {
            add(okButton, "newline 20, span, tag ok");
        }

        setEscapeAction(new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent ae) {
                okButton.doClick();
            }
        });
        
        setSize(getPreferredSize());
    }
}
