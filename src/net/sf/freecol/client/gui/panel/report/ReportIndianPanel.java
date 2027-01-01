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
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.MoodBead;
import net.sf.freecol.client.gui.panel.NativeTownPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Turn;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.CollectionUtils;
import net.sf.freecol.common.util.ImageUtils;


/**
 * This panel displays the Native Affairs Advisor.
 */
public final class ReportIndianPanel extends ReportPanel {

    /** How wide the columns are, the same in every box so they line up. */
    private static final int[] COLUMNS = { 240, 130, 200, 70, 100, 130 };

    private static final String[] headlines = {
        "settlement",
        "report.indian.tension",
        "report.indian.knownSince",
        "mission",
        "nativeTownPanel.teaches",
        "nativeTownPanel.wants"
    };

    /** The same for our own settlements, if we are natives ourselves. */
    private static final int[] OWN_COLUMNS = { 210, 60, 60, 290, 120, 130, 160 };

    private static final String[] ownHeadlines = {
        "settlement",
        "report.indian.own.home",
        "report.indian.own.out",
        "report.indian.own.goods",
        "report.indian.own.focus",
        "mission",
        "report.indian.own.angry"
    };

    private static final Color CREAM = new Color(240, 226, 196),
        GOLD = new Color(226, 190, 110), DIM = new Color(176, 158, 128),
        LINE = new Color(96, 50, 28), FRAME = new Color(150, 104, 50);

    /** The size of the portrait of a chief. */
    private static final int PORTRAIT = 150;


    /**
     * The constructor that will add the items to this panel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public ReportIndianPanel(FreeColClient freeColClient) {
        super(freeColClient, "reportIndianAction");

        final Player player = getMyPlayer();
        reportPanel.setLayout(new MigLayout("wrap 1, fillx, insets 0, gapy 14",
                                            "[grow, fill]"));
        if (player.isIndian()) {
            reportPanel.add(createOwn(player), "growx, wmin 0");
        }
        for (Player opponent : CollectionUtils.transform(getGame().getLiveNativePlayers(player),
                                         p -> player.hasContacted(p))) {
            reportPanel.add(createNation(player, opponent), "growx, wmin 0");
        }
        // Only the boxes, straight on the picture.
        reportPanel.setOpaque(false);
        reportPanel.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.setViewportBorder(null);
        scrollPane.getViewport().setOpaque(false);
        reportPanel.doLayout();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean shadeReportContent() {
        return false;
    }

    /**
     * Since when does a player know what a settlement thinks?
     *
     * @param is The {@code IndianSettlement}.
     * @param player The {@code Player}.
     * @return That in words.
     */
    public static String knownSince(IndianSettlement is, Player player) {
        if (is.hasMissionary(player)) {
            return Messages.message("report.indian.known.mission");
        } else if (is.isAlarmCurrent(player)) {
            return Messages.message("report.indian.known.now");
        }
        final int turn = is.getAlarmTurn(player);
        return (turn < 0) ? Messages.message("report.indian.known.once")
            : Messages.message(StringTemplate.template("report.indian.known.turn")
                .addStringTemplate("%turn%", Turn.getTurnLabel(turn))
                .addAmount("%number%", Math.max(1,
                        is.getGame().getTurn().getNumber() - turn)));
    }

    private static JLabel plain(String text, Color color) {
        final JLabel label = new JLabel(text);
        label.setForeground(color);
        return label;
    }

    /** The box of a nation: the chief, how things are, the settlements. */
    private JPanel createNation(Player player, Player natives) {
        final ImageLibrary lib = getImageLibrary();
        final List<IndianSettlement> settlements
            = new ArrayList<>(natives.getIndianSettlementList());
        settlements.sort(Comparator.comparing((IndianSettlement is) ->
                !isKnownCapital(is)));
        final JPanel box = NativeTownPanel.darkPanel("reportNation",
            new MigLayout("fillx, wrap 2, insets 14, gapx 18", "[][grow, fill]"));

        box.add(createPortrait(natives), "top");
        box.add(createSummary(player, natives, settlements), "top, wmin 0");
        final JPanel table = createTable(COLUMNS);
        if (settlements.isEmpty()) {
            table.add(plain(Messages.message("report.indian.noKnownSettlements"),
                            DIM), "span");
        } else {
            for (String key : headlines) {
                table.add(plain(Messages.message(key), GOLD));
            }
            for (IndianSettlement is : settlements) addSettlement(table, player, is);
        }
        box.add(table, "newline 12, span, growx, wmin 0");
        return box;
    }

    private JLabel createPortrait(Player natives) {
        final ImageLibrary lib = getImageLibrary();
        final JLabel chief = new JLabel(new ImageIcon((ImageLibrary
                    .hasMonarchImage(natives.getNation()))
                ? ImageUtils.createResizedImage(ImageLibrary
                    .getMonarchImage(natives.getNation()),
                    lib.scaleInt(PORTRAIT), lib.scaleInt(PORTRAIT), true)
                : lib.getScaledSettlementTypeImage(natives.getNationType()
                    .getCapitalType())));
        chief.setBorder(BorderFactory.createLineBorder(FRAME, 2));
        return chief;
    }

    /** An empty table under the summary of a nation. */
    private JPanel createTable(int[] widths) {
        final ImageLibrary lib = getImageLibrary();
        final StringBuilder columns = new StringBuilder();
        for (int c : widths) {
            final int w = lib.scaleInt(c);
            columns.append('[').append(w).append(':').append(w)
                .append(":, grow ").append(c).append(", left]");
        }
        final JPanel table = new JPanel(new MigLayout(
                "fillx, wrap " + widths.length + ", insets 8 0 0 0, gapx 8, gapy 3",
                columns.toString()));
        table.setOpaque(false);
        table.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
        return table;
    }

    /** The box of our own nation: its people, land and settlements. */
    private JPanel createOwn(Player player) {
        final List<IndianSettlement> settlements
            = new ArrayList<>(player.getIndianSettlementList());
        settlements.sort(Comparator.comparing((IndianSettlement is) ->
                !is.isCapital()).thenComparing(IndianSettlement::getName));
        final JPanel box = NativeTownPanel.darkPanel("reportOwnNation",
            new MigLayout("fillx, wrap 2, insets 14, gapx 18", "[][grow, fill]"));
        box.add(createPortrait(player), "top");

        final JPanel summary = new JPanel(new MigLayout(
                "wrap 2, insets 0, gapx 24, gapy 4", "[][grow, left]"));
        summary.setOpaque(false);
        final String people = Messages.message(player.getNationLabel());
        final JLabel name = plain(people, GOLD);
        name.setFont(FontLibrary.getScaledFont("header-plain-large", people));
        summary.add(name, "span");
        summary.add(plain(Messages.message(StringTemplate
                    .template("report.indian.own.chief")
                    .addStringTemplate("%name%", player.getChiefLabel())), CREAM),
            "span");
        final NativeCharacter character = NativeCharacter.of(player);
        final JLabel nature = plain(Messages.message(character.getNameKey()), DIM);
        nature.setToolTipText(Messages.message(character.getDescriptionKey()));
        summary.add(nature, "span");
        final int armed = CollectionUtils.count(player.getUnits(),
            u -> u.isOffensiveUnit());
        final String[][] rows = {
            { "report.indian.own.people", String.valueOf(player.getUnitCount()) },
            { "report.indian.own.armed", String.valueOf(armed) },
            { "report.indian.own.settlements", String.valueOf(settlements.size()) },
            { "report.indian.own.land", String.valueOf(getGame().getMap()
                    .getTileSet(t -> t.getOwner() == player
                        && t.getOwningSettlement() != null).size()) }
        };
        for (int i = 0; i < rows.length; i++) {
            summary.add(plain(Messages.message(rows[i][0]), CREAM),
                        (i == 0) ? "newline 12" : "");
            summary.add(plain(rows[i][1], CREAM));
        }
        box.add(summary, "top, wmin 0");

        final JPanel table = createTable(OWN_COLUMNS);
        for (String key : ownHeadlines) {
            table.add(plain(Messages.message(key), GOLD));
        }
        for (IndianSettlement is : settlements) addOwn(table, is);
        box.add(table, "newline 12, span, growx, wmin 0");
        return box;
    }

    /** One of our own settlements, in a row. */
    private void addOwn(JPanel table, IndianSettlement is) {
        final ImageLibrary lib = getImageLibrary();
        final JButton button = Utility.getLinkButton(is.getName() + ((is.isCapital())
                ? " (" + Messages.message("report.indian.capital") + ")" : ""),
            null, is.getId());
        button.setForeground(CREAM);
        button.addActionListener(this);
        table.add(button, "wmin 0");
        table.add(plain(String.valueOf(is.getUnitCount()), CREAM));
        table.add(plain(String.valueOf(CollectionUtils.count(is.getOwnedUnitList(),
                        u -> u.getLocation() != is)), CREAM));
        final JPanel goods = new JPanel(new MigLayout("insets 0, gapx 8"));
        goods.setOpaque(false);
        final List<net.sf.freecol.common.model.Goods> stock
            = new ArrayList<>(is.getCompactGoodsList());
        stock.sort(Comparator.comparingInt(g -> -g.getAmount()));
        for (net.sf.freecol.common.model.Goods g
                 : stock.subList(0, Math.min(5, stock.size()))) {
            final JLabel label = plain(String.valueOf(g.getAmount()), CREAM);
            label.setIcon(new ImageIcon(lib.getSmallGoodsTypeImage(g.getType())));
            label.setToolTipText(Messages.message(g.getLabel()));
            goods.add(label);
        }
        table.add(goods, "wmin 0");
        final net.sf.freecol.common.model.NativeWork.Focus focus = is.getWorkFocus();
        table.add(plain((focus == net.sf.freecol.common.model.NativeWork.Focus.NONE)
                ? "" : Messages.message("nativeTownPanel.focus."
                    + focus.toString().toLowerCase(Locale.US)), CREAM));
        table.add(plain((is.getMissionary() == null) ? "" : Messages.message(is
                    .getMissionary().getOwner().getCountryLabel()), CREAM), "wmin 0");
        final StringBuilder angry = new StringBuilder();
        for (Player p : getGame().getLivePlayerList(is.getOwner())) {
            final Tension t = is.getAlarm(p);
            if (t == null || !is.getOwner().hasContacted(p)
                || t.getLevel().compareTo(Tension.Level.ANGRY) < 0) continue;
            if (angry.length() > 0) angry.append(", ");
            angry.append(Messages.message(p.getCountryLabel()));
        }
        final JLabel label = plain(angry.toString(), CREAM);
        label.setToolTipText(angry.toString());
        table.add(label, "wmin 0");
    }

    private static boolean isKnownCapital(IndianSettlement is) {
        return is.isCapital() && is.getTile().isExplored();
    }

    /** Who they are and how we stand with them. */
    private JPanel createSummary(Player player, Player natives,
                                 List<IndianSettlement> settlements) {
        final ImageLibrary lib = getImageLibrary();
        final JPanel ret = new JPanel(new MigLayout(
                "wrap 2, insets 0, gapx 24, gapy 4", "[][grow, left]"));
        ret.setOpaque(false);

        final String people = Messages.message(natives.getNationLabel());
        final JLabel name = plain(people, GOLD);
        name.setFont(FontLibrary.getScaledFont("header-plain-large", people));
        ret.add(name, "span");
        final IndianSettlement capital = (settlements.isEmpty()
            || !isKnownCapital(settlements.get(0))) ? null : settlements.get(0);
        ret.add(plain(Messages.message(StringTemplate
                    .template((capital == null) ? "report.indian.chief"
                        : "report.indian.chiefLives")
                    .addStringTemplate("%name%", natives.getChiefLabel())
                    .addName("%settlement%", (capital == null) ? ""
                        : Messages.message(capital.getLocationLabelFor(player)))),
                CREAM), "span");
        final NativeCharacter character = NativeCharacter.of(natives);
        final JLabel nature = plain(Messages.message(character.getNameKey()), DIM);
        nature.setToolTipText(Messages.message(character.getDescriptionKey()));
        ret.add(nature, "span");

        ret.add(plain(Messages.message("report.indian.tribeTension"), CREAM),
                "newline 12");
        ret.add(MoodBead.decorate(plain("", CREAM), lib,
                                  natives.getTension(player), true));
        ret.add(plain(Messages.message("report.indian.stance"), CREAM));
        ret.add(plain(Messages.getName(natives.getStance(player))
                + ((player.hasBorderAgreement(natives)) ? ", " + Messages
                    .getName("model.tradeItem.border").toLowerCase(Locale.getDefault())
                    : ""), CREAM));
        player.clearNationSummary(natives); // It may be known by now
        final NationSummary ns = igc().nationSummary(natives);
        ret.add(plain(Messages.message("report.indian.aim"), CREAM));
        final JLabel aim = plain(Messages.message(getAim(ns)),
            (ns == null || ns.getAim() == null) ? DIM : CREAM);
        if (ns == null || ns.getAim() == null) {
            aim.setToolTipText(Messages.message("report.indian.aim.unknown.tip"));
        }
        ret.add(aim);
        final String others = getOthers(player, natives, ns);
        if (!others.isEmpty()) {
            ret.add(plain(Messages.message("report.indian.others"), CREAM), "top");
            ret.add(plain("<html>" + others + "</html>", CREAM), "wmin 0");
        }
        ret.add(plain(Messages.message("report.indian.numberOfSettlements"), CREAM));
        ret.add(plain(settlements.size() + " / " + ((ns == null) ? "?"
                    : String.valueOf(ns.getNumberOfSettlements())), CREAM));
        if (DiplomaticTrade.checkRemote(player, natives) == null
            || player.isIndian()) {
            // The answer comes as a message
            final JButton negotiate
                = Utility.localizedButton("report.foreignAffair.negotiate");
            negotiate.setEnabled(getGame().getCurrentPlayer() == player);
            negotiate.addActionListener(ae -> igc().negotiate(natives));
            ret.add(negotiate, "newline 8, span");
        }
        return ret;
    }

    /** With whom of the peoples we know they are at war, or friends. */
    private String getOthers(Player player, Player natives, NationSummary ns) {
        final StringBuilder sb = new StringBuilder();
        for (Stance s : new Stance[] { Stance.WAR, Stance.ALLIANCE }) {
            final List<Player> all = (ns == null) ? java.util.Collections
                .<Player>emptyList() : CollectionUtils.transform(getGame()
                    .getLivePlayers(player, natives), p -> ns.getRelation(p) == s);
            if (all.isEmpty()) continue;
            final StringBuilder names = new StringBuilder();
            for (Player p : all) {
                names.append((names.length() == 0) ? "" : ", ")
                    .append(Messages.message((p.isIndian()) ? StringTemplate
                        .template("report.indian.others.people")
                        .addStringTemplate("%nation%", p.getNationLabel())
                        : p.getCountryLabel()));
            }
            sb.append((sb.length() == 0) ? "" : "<br>")
                .append(Messages.message(StringTemplate
                    .template("report.indian.others." + s.getKey())
                    .addName("%nations%", names.toString())));
        }
        return sb.toString();
    }

    /** What they want, as far as we know. */
    private StringTemplate getAim(NationSummary ns) {
        if (ns == null || ns.getAim() == null) {
            return StringTemplate.key("report.indian.aim.unknown");
        } else if (!"pushOther".equals(ns.getAim())) {
            return StringTemplate.key("report.indian.aim." + ns.getAim());
        }
        final Player target = (ns.getAimTarget() == null) ? null
            : getGame().getFreeColGameObject(ns.getAimTarget(), Player.class);
        return (target == null)
            ? StringTemplate.key("report.indian.aim.pushSomebody")
            : StringTemplate.template("report.indian.aim.pushOther")
                .addStringTemplate("%nation%", target.getNationLabel());
    }

    /** What we know of a settlement, in a row. */
    private void addSettlement(JPanel table, Player player, IndianSettlement is) {
        final ImageLibrary lib = getImageLibrary();
        final boolean visited = is.hasVisited(player);

        String name = Messages.message(is.getLocationLabelFor(player));
        if (isKnownCapital(is)) {
            name += " (" + Messages.message("report.indian.capital") + ")";
        }
        final JButton button = Utility.getLinkButton(name, null,
                                                     is.getTile().getId());
        button.setForeground(CREAM);
        Utility.localizeToolTip(button, is.getTile().getLocationLabelFor(player));
        button.addActionListener(this);
        final boolean scout = is.worthScouting(player);
        table.add(button, (scout) ? "split 2, wmin 0" : "wmin 0");
        if (scout) {
            table.add(plain(Messages.message("report.indian.scout"), DIM), "wmin 0");
        }

        final Tension mood = MoodBead.getKnown(is, player);
        final boolean current = mood != null && is.isAlarmCurrent(player);
        final Color color = (current) ? CREAM : DIM;
        table.add((mood == null)
            ? plain(Messages.message(is.getAlarmLevelKey(player)), DIM)
            : MoodBead.decorate(plain("", color), lib, mood, current));
        table.add(plain((mood == null) ? "" : knownSince(is, player), color));

        final Unit missionary = is.getMissionary();
        final JLabel mission = new JLabel();
        if (missionary != null) {
            final Graphics2D g = new BufferedImage(1, 1,
                BufferedImage.TYPE_INT_ARGB).createGraphics();
            mission.setIcon(new ImageIcon(lib.getMissionChip(g,
                        missionary.getOwner(),
                        missionary.hasAbility(Ability.EXPERT_MISSIONARY))));
            g.dispose();
            mission.setToolTipText(Messages.message(missionary
                    .getLabel(Unit.UnitLabelType.NATIONAL)));
        }
        table.add(mission);

        final UnitType skill = is.getLearnableSkill();
        final String teaches = Messages.message(is.getLearnableSkillLabel(visited));
        final JLabel skillLabel;
        if (visited && skill != null) {
            skillLabel = new JLabel(new ImageIcon(lib.getSmallerUnitTypeImage(skill)));
            skillLabel.setToolTipText(teaches);
        } else {
            skillLabel = plain((visited) ? teaches
                : Messages.message("nativeTownPanel.unknown"), DIM);
        }
        table.add(skillLabel);

        final JPanel wants = new JPanel(new MigLayout("insets 0, gapx 8"));
        wants.setOpaque(false);
        for (int i = 0; visited && i < is.getWantedGoodsCount(); i++) {
            final GoodsType gt = is.getWantedGoods(i);
            if (gt == null) continue;
            final JLabel want = new JLabel(new ImageIcon(lib
                    .getSmallGoodsTypeImage(gt)));
            want.setToolTipText(Messages.message(is.getWantedGoodsLabel(i, player)
                    .get(0)));
            wants.add(want);
        }
        if (wants.getComponentCount() == 0) {
            wants.add(plain(Messages.message((visited) ? "nativeTownPanel.none"
                        : "nativeTownPanel.unknown"), DIM));
        }
        table.add(wants, "wmin 0");
    }
}
