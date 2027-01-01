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

package net.sf.freecol.client.gui.panel.colopedia;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.tree.DefaultMutableTreeNode;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.action.ColopediaAction.PanelType;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.model.BuildingType;
import net.sf.freecol.common.model.FreeColSpecObjectType;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.ProductionType;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.util.ImageUtils;


/**
 * This panel displays the production chains in the Colopedia: each chain
 * runs down in one column, from the raw material to the last product, with
 * the specialist beside each step.  It is read from the specification, so
 * mods are included.
 */
public class ProductionChainsDetailPanel
    extends ColopediaGameObjectTypePanel<GoodsType> {

    /** The edge of the box around a chain, a light brown wood tone. */
    private static final Color BOX_EDGE = new Color(0x9a6a3a);

    /** One building and what it makes; the input is null if none is needed. */
    static final class Link {
        final GoodsType input;
        final BuildingType building;
        final GoodsType output;

        Link(GoodsType input, BuildingType building, GoodsType output) {
            this.input = input;
            this.building = building;
            this.output = output;
        }
    }


    /**
     * Creates a new instance of this ColopediaDetailPanel.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param colopediaPanel The parent ColopediaPanel.
     */
    public ProductionChainsDetailPanel(FreeColClient freeColClient,
                                       ColopediaPanel colopediaPanel) {
        super(freeColClient, colopediaPanel,
              PanelType.PRODUCTION_CHAINS.getKey());
    }


    // The rules

    /**
     * Get the chains, each from its first to its last building.  Those that
     * start from a raw material come first.
     *
     * @param spec The {@code Specification} to read.
     * @return The chains, in order of display.
     */
    static List<List<Link>> getChains(Specification spec) {
        final List<Link> links = new ArrayList<>();
        for (BuildingType first : spec.getBuildingTypeList()) {
            if (first.getUpgradesFrom() != null) continue;
            links.addAll(getLinks(first));
        }
        final List<List<Link>> result = new ArrayList<>();
        for (Link link : links) {
            if (link.input != null && links.stream()
                .noneMatch(l -> l.output.getStoredAs() == link.input)) {
                follow(List.of(link), links, result);
            }
        }
        for (Link link : links) {
            if (link.input == null) follow(List.of(link), links, result);
        }
        return result;
    }

    private static void follow(List<Link> chain, List<Link> links,
                               List<List<Link>> result) {
        final GoodsType last = chain.get(chain.size() - 1).output.getStoredAs();
        boolean end = true;
        for (Link next : links) {
            if (next.input != last || chain.contains(next)) continue;
            final List<Link> longer = new ArrayList<>(chain);
            longer.add(next);
            follow(longer, links, result);
            end = false;
        }
        if (end) result.add(chain);
    }

    /**
     * The simplest version of a building that a specialist can work in, or
     * else the simplest version that makes anything.  There is a link for
     * every way to work in it.
     */
    private static List<Link> getLinks(BuildingType first) {
        final List<Link> result = new ArrayList<>();
        for (BuildingType b = first; b != null; b = b.getUpgradesTo()) {
            final boolean staffed = b.getWorkPlaces() > 0;
            final List<Link> links = new ArrayList<>();
            for (ProductionType pt : b.getAvailableProductionTypes(!staffed)) {
                if (pt.getOutputList().isEmpty()) continue;
                links.add(new Link(pt.getInputList().isEmpty() ? null
                    : pt.getInputList().get(0).getType(), b,
                    pt.getOutputList().get(0).getType()));
            }
            if (staffed && !links.isEmpty()) return links;
            if (result.isEmpty() && !links.isEmpty()) result.add(links.get(0));
        }
        return result;
    }

    /**
     * What the land yields for a material: grain and fish for food, or
     * else the material itself.
     *
     * @param spec The {@code Specification} to read.
     * @param goods The material.
     * @return The goods.
     */
    static List<GoodsType> getSources(Specification spec, GoodsType goods) {
        final List<GoodsType> result = new ArrayList<>();
        for (GoodsType g : spec.getFarmedGoodsTypeList()) {
            if (g != goods && g.getStoredAs() == goods) result.add(g);
        }
        if (result.isEmpty()) result.add(goods);
        return result;
    }

    /**
     * Get the goods from the land that no building works up.
     *
     * @param spec The {@code Specification} to read.
     * @return The goods, such as silver.
     */
    static List<GoodsType> getLooseGoods(Specification spec) {
        final List<List<Link>> chains = getChains(spec);
        final List<GoodsType> result = new ArrayList<>();
        for (GoodsType g : spec.getFarmedGoodsTypeList()) {
            // Food is only the sum of grain and fish.
            if (getSources(spec, g).contains(g)
                && chains.stream().flatMap(List::stream)
                    .noneMatch(l -> l.input == g
                        || l.input == g.getStoredAs())) result.add(g);
        }
        return result;
    }


    // The display

    private JPanel column() {
        final int width = getImageLibrary().scaleInt(110);
        final JPanel column = new MigPanel(new MigLayout(
            "wrap 2, insets 0, gap 12 0",
            "[" + width + "::, center][" + width + "::, center]"));
        // A box of the darkest wood around every chain.
        column.setOpaque(true);
        column.putClientProperty("backgroundImage", "image.background.WoodDarkest");
        column.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.BLACK),
                BorderFactory.createLineBorder(BOX_EDGE, 2)),
            BorderFactory.createEmptyBorder(4, 12, 4, 12)));
        return column;
    }

    /** One step: the goods or building, and the specialist beside it. */
    private void addStep(JPanel column, FreeColSpecObjectType type,
                         UnitType expert) {
        final int height = getImageLibrary().scaleInt(56);
        final BufferedImage image = (type instanceof BuildingType)
            ? getImageLibrary().getBuildingTypeImage((BuildingType)type,
                                                     new Dimension(-1, height))
            : getImageLibrary().getScaledGoodsTypeImage((GoodsType)type);
        column.add(picture(type, image), "aligny bottom");
        if (expert == null) {
            column.add(new JLabel());
        } else {
            column.add(picture(expert, getImageLibrary()
                    .getSmallUnitTypeImage(expert)), "aligny bottom");
        }
    }

    /** A whole chain, from the raw material down to the last product. */
    private JPanel chainColumn(List<Link> chain) {
        final Specification spec = getSpecification();
        final JPanel column = column();
        final GoodsType raw = chain.get(0).input;
        if (raw != null) {
            for (GoodsType g : getSources(spec, raw)) {
                addStep(column, g, spec.getExpertForProducing(g));
            }
            addArrow(column);
        }
        for (Link link : chain) {
            addStep(column, link.building,
                (link.building.getWorkPlaces() <= 0) ? null
                : spec.getExpertForProducing(link.output));
            addArrow(column);
            addStep(column, link.output, null);
            if (link != chain.get(chain.size() - 1)) addArrow(column);
        }
        return column;
    }

    private void addArrow(JPanel column) {
        final JLabel arrow = new JLabel("\u2193");
        arrow.setFont(FontLibrary.getScaledFont("simple-bold-small"));
        column.add(arrow, "wrap");
    }

    /** A link to the page of something: its outlined picture and its name. */
    private JButton picture(FreeColSpecObjectType type, BufferedImage image) {
        final int radius = Math.max(3, getImageLibrary().scaleInt(4));
        final JButton button = getButton(type, null, new ImageIcon(
            ImageUtils.createOutlinedImage(image, radius)));
        button.setFont(FontLibrary.getScaledFont("normal-plain-small"));
        button.setVerticalTextPosition(SwingConstants.BOTTOM);
        button.setHorizontalTextPosition(SwingConstants.CENTER);
        button.setIconTextGap(0);
        return button;
    }


    // Implement ColopediaDetailPanel

    /**
     * {@inheritDoc}
     */
    @Override
    public void addSubTrees(DefaultMutableTreeNode root) {
        // One page without entries below it, so give it the book itself.
        final BufferedImage book = ImageUtils.createCenteredImage(
            getImageLibrary().getColopediaCellImage(false), getListItemIconSize());
        root.add(new DefaultMutableTreeNode(
            new ColopediaTreeItem(this, getId(), getName(), new ImageIcon(book))));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void buildDetail(String id, JPanel panel) {
        final Specification spec = getSpecification();
        panel.setLayout(new MigLayout("gapx 12, gapy 12", "", "[][top]"));
        panel.add(Utility.localizedHeaderLabel(getId() + ".name",
                SwingConstants.LEADING, Utility.FONTSPEC_SUBTITLE),
            "span, wrap");

        final List<List<Link>> chains = getChains(spec);
        for (List<Link> chain : chains) {
            if (chain.get(0).input != null) {
                panel.add(chainColumn(chain), "growy");
            }
        }
        for (GoodsType g : getLooseGoods(spec)) {
            final JPanel column = column();
            addStep(column, g, spec.getExpertForProducing(g));
            panel.add(column, "growy");
        }
        // Bells and crosses need no goods: apart from the rest, at the end.
        String gap = "gapleft " + getImageLibrary().scaleInt(48) + ", growy";
        for (List<Link> chain : chains) {
            if (chain.get(0).input == null) {
                panel.add(chainColumn(chain), gap);
                gap = "growy";
            }
        }
    }
}
