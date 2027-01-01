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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.images.MeetingPicture;
import net.sf.freecol.client.gui.images.MiniFlagImages;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.BorderTradeItem;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ColonyTradeItem;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.MediateTradeItem;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.TreatyRoute;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitTradeItem;
import static net.sf.freecol.common.util.CollectionUtils.*;


/**
 * The screen of a negotiation with another nation, European or native.
 *
 * What each side gives lies at its own side, what holds for both (peace,
 * a trade agreement) in the middle.  What can be put on the table depends
 * on the context of the {@link DiplomaticTrade}.
 */
public final class NegotiationDialog extends TalkDialog<DiplomaticTrade> {

    /** What can be asked if it is unknown how much there is. */
    private static final int HUGE_DEMAND = 100000;

    /** How much a click changes. */
    private static final int STEP = 10, STEP_ADD = 20, STEP_GOLD = 50;

    /** What there is to choose from, before scaling. */
    private static final int GOODS_CELL = 46, WORD_CELL = 86, GOODS_COLUMNS = 7;

    private final Player player, otherPlayer;
    private final FreeColGameObject our, other;
    private final DiplomaticTrade agreement;
    private final StringTemplate comment;
    private final TradeContext context;

    /** What was on the table when this opened. */
    private final List<String> before;

    /** The way for goods when talking with natives, null if there is none. */
    private final TreatyRoute route;

    /** The gold each side has, HUGE_DEMAND if unknown. */
    private final int ourGold, theirGold;

    /** What we know of the other nation. */
    private final NationSummary summary;


    /**
     * Creates a new {@code NegotiationDialog} instance.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param our Our {@code FreeColGameObject} that is negotiating.
     * @param other The other {@code FreeColGameObject}.
     * @param agreement The {@code DiplomaticTrade} agreement that
     *     is being negotiated.
     * @param comment An optional {@code StringTemplate} containing a
     *     commentary message.
     */
    public NegotiationDialog(FreeColClient freeColClient, JFrame frame,
                             FreeColGameObject our, FreeColGameObject other,
                             DiplomaticTrade agreement, StringTemplate comment) {
        super(freeColClient, frame);
        this.player = getMyPlayer();
        this.our = our;
        this.other = other;
        // At a distance the governors negotiate themselves.
        this.otherPlayer = (other instanceof Player) ? (Player)other
            : ((Ownable)other).getOwner();
        this.agreement = agreement;
        this.context = agreement.getContext();
        this.comment = comment;
        this.route = (withNatives())
            ? TreatyRoute.find(this.player, this.otherPlayer) : null;
        this.before = describe();
        // Who natives are at war with may have changed
        if (withNatives()) this.player.clearNationSummary(this.otherPlayer);
        final NationSummary ns = igc().nationSummary(this.otherPlayer);
        this.summary = ns;
        this.theirGold = (ns == null) ? HUGE_DEMAND : known(ns.getGold());
        this.ourGold = known(this.player.getGold());
        start(frame);
    }


    private static int known(int gold) {
        return (gold == Player.GOLD_NOT_ACCOUNTED) ? HUGE_DEMAND : gold;
    }

    /** Are these talks with the chief of a native nation, or are we one? */
    private boolean withNatives() {
        return this.otherPlayer.isIndian() || this.player.isIndian();
    }

    /** Is this about goods and units, not about politics? */
    private boolean isTrade() { return this.context == TradeContext.TRADE; }

    /** Are maps and agreements possible, between Europeans that talk? */
    private boolean isTalk() {
        return this.context == TradeContext.CONTACT
            || this.context == TradeContext.DIPLOMATIC
            || this.context == TradeContext.REMOTE;
    }

    /** Is this an answer to an offer, or the first one? */
    private boolean isAnswer() { return this.agreement.getVersion() > 0; }

    /**
     * Describe what is on the table.  The items hold no more than this.
     *
     * @return One line for each item, in a fixed order.
     */
    private List<String> describe() {
        final List<String> ret = new ArrayList<>();
        for (TradeItem ti : this.agreement.getItems()) {
            final Goods goods = ti.getGoods();
            final Colony colony = ti.getColony(getGame());
            // A stance or an agreement holds for both
            final String line = ti.getClass().getSimpleName() + "|"
                + ((isShared(ti)) ? "" : ti.getSource().getId())
                + "|" + ti.getGold() + "|" + ti.getStance()
                + "|" + ((goods == null) ? ""
                    : goods.getType().getId() + goods.getAmount())
                + "|" + ((colony == null) ? "" : colony.getId())
                + "|" + ((ti.getUnit() == null) ? "" : ti.getUnit().getId())
                + "|" + ((ti.getVictim() == null) ? "" : ti.getVictim().getId());
            // A peace treaty holds a peace for each side
            if (!isShared(ti) || !ret.contains(line)) ret.add(line);
        }
        Collections.sort(ret);
        return ret;
    }

    private boolean isChanged() { return !this.before.equals(describe()); }

    private static boolean isShared(TradeItem ti) {
        return ti instanceof StanceTradeItem
            || ti instanceof TradeAgreementTradeItem
            || ti instanceof BorderTradeItem;
    }

    private Player side(boolean ours) {
        return (ours) ? this.player : this.otherPlayer;
    }

    private void add(TradeItem item) {
        this.agreement.add(item);
        refresh();
    }

    private void remove(TradeItem item) {
        this.agreement.remove(item);
        refresh();
    }

    private void answer(TradeStatus status) {
        setValue(status);
    }

    private static String text(String key) {
        return Messages.message("negotiationDialog." + key);
    }

    private static String down(String text) {
        return text + " \u25be";
    }


    // What each side has

    private int goldOf(boolean ours) {
        return (ours) ? this.ourGold : this.theirGold;
    }

    private void setGold(boolean ours, int amount) {
        this.agreement.removeType(GoldTradeItem.class); // Only one side pays
        final int gold = Math.min(amount, goldOf(ours));
        if (gold > 0) {
            this.agreement.add(new GoldTradeItem(getGame(), side(ours),
                                                 side(!ours), gold));
        }
        refresh();
    }

    /** Where the goods of a side are. */
    private GoodsLocation placeOf(boolean ours) {
        // Bearers go between the nearest settlements
        if (this.route != null) return this.route.get(side(ours));
        final FreeColGameObject fcgo = (ours) ? this.our : this.other;
        return (fcgo instanceof GoodsLocation) ? (GoodsLocation)fcgo : null;
    }

    /**
     * Get the goods of a side.  What they have is not for us to see, so
     * anything can be asked.
     *
     * @param ours True for our side.
     * @return The kinds of goods.
     */
    private List<GoodsType> goodsOf(boolean ours) {
        return transform(getSpecification().getStorableGoodsTypeList(),
                         gt -> (ours) ? amountOf(true, gt) > 0
                             : !this.otherPlayer.isIndian() || gt.isFarmed()
                                 || gt.isNativeGathered() || gt.isFoodType());
    }

    private int amountOf(boolean ours, GoodsType type) {
        final GoodsLocation gl = placeOf(ours);
        return (!ours) ? GoodsContainer.CARGO_SIZE
            : (gl == null) ? 0 : gl.getGoodsCount(type);
    }

    private int offered(boolean ours, GoodsType type) {
        return sum(this.agreement.getGoodsGivenBy(side(ours)),
                   g -> g.getType() == type, Goods::getAmount);
    }

    private void setGoods(boolean ours, GoodsType type, int amount) {
        // Never less than what they asked for or offered themselves
        final int most = Math.max(amountOf(ours, type),
                                  Math.min(amount, offered(ours, type)));
        removeInPlace(this.agreement.getItems(), ti ->
            ti instanceof GoodsTradeItem && ti.getSource() == side(ours)
                && ti.getGoods().getType() == type);
        final int n = Math.min(amount, most);
        if (n > 0) {
            // We do not see the stores of a foreign colony, so its goods
            // can only be told where they are afterwards.
            final Goods goods = new Goods(getGame(), null, type, n);
            goods.setLocation(placeOf(ours));
            this.agreement.add(new GoodsTradeItem(getGame(), side(ours),
                                                  side(!ours), goods));
        }
        refresh();
    }

    private List<Unit> unitsOf(boolean ours) {
        final List<Unit> ret = new ArrayList<>();
        final FreeColGameObject fcgo = (ours) ? this.our : this.other;
        if (fcgo instanceof Unit) {
            final Unit unit = (Unit)fcgo;
            if (unit.isCarrier()) {
                ret.addAll(unit.getUnitList());
            } else if (unit.isOnCarrier()) {
                ret.addAll(unit.getCarrier().getUnitList());
            } else if (ours) {
                ret.add(unit);
            }
        } else if (ours && fcgo instanceof Colony) {
            ret.addAll(((Colony)fcgo).getUnitList());
        }
        ret.removeIf(u -> u.getOwner() != side(ours));
        ret.removeAll(this.agreement.getUnitsGivenBy(side(ours)));
        return ret;
    }

    private List<Colony> coloniesOf(boolean ours) {
        final List<Colony> ret = new ArrayList<>(side(ours).getColonyList());
        ret.removeAll(this.agreement.getColoniesGivenBy(side(ours)));
        return ret;
    }

    /** Whom a side can declare war on, except those on the table. */
    private List<Player> victimsOf(boolean ours) {
        final Player from = side(ours), to = side(!ours);
        final List<Player> ret = transform(getGame().getLivePlayers(from),
            p -> InciteTradeItem.canDeclare(from, to, p)
                || (!ours && this.otherPlayer.isIndian()
                    && InciteTradeItem.isPossible(from, to, p)
                    && theirStance(p) != null && theirStance(p).isIncitable()));
        for (TradeItem ti : this.agreement.getItemsGivenBy(from)) {
            if (ti instanceof InciteTradeItem) ret.remove(ti.getVictim());
        }
        return ret;
    }

    /** How natives stand with somebody else, null if we do not know. */
    private Stance theirStance(Player p) {
        return (this.summary == null) ? null : this.summary.getRelation(p);
    }

    /** With whom we can ask natives to make peace. */
    private List<Player> enemiesOf(boolean ours) {
        return (ours || !this.otherPlayer.isIndian() || any(this.agreement.getItems(),
                ti -> ti instanceof MediateTradeItem))
            ? Collections.<Player>emptyList()
            : transform(getGame().getLiveNativePlayers(this.otherPlayer), p ->
                (theirStance(p) == Stance.WAR || theirStance(p) == Stance.CEASE_FIRE)
                    && MediateTradeItem.isPossible(this.otherPlayer, this.player, p));
    }

    /** What can become of the relation, except what is on the table. */
    private List<Stance> getStances() {
        final Stance now = this.otherPlayer.getStance(this.player);
        final List<Stance> ret = new ArrayList<>();
        if (now != Stance.PEACE) ret.add(Stance.PEACE);
        if (now == Stance.PEACE && !StanceTradeItem
            .isTaken(this.player, this.otherPlayer)) ret.add(Stance.ALLIANCE);
        // With natives it is peace or nothing
        if (withNatives()) {
            if (now == Stance.ALLIANCE) ret.clear();
        } else {
            ret.add((now == Stance.WAR) ? Stance.CEASE_FIRE : Stance.WAR);
        }
        ret.remove(this.agreement.getStance());
        return ret;
    }

    private boolean hasMap(boolean ours) {
        return any(this.agreement.getItems(), ti -> ti instanceof MapTradeItem
            && ti.getSource() == side(ours));
    }


    // Implement TalkDialog

    /**
     * {@inheritDoc}
     */
    @Override
    protected Player getOther() { return this.otherPlayer; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected MeetingPicture getPicture() {
        return new MeetingPicture(this.our, this.other);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getTitleText() {
        return Messages.message(StringTemplate
            .template("negotiationDialog.title." + ((withNatives()) ? "native"
                    : this.context.getKey()))
            .addStringTemplate("%nation%", (this.otherPlayer.isIndian())
                ? this.otherPlayer.getNationLabel()
                : this.otherPlayer.getCountryLabel()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JLabel buildSubtitle() {
        final Unit unit = (this.our instanceof Unit) ? (Unit)this.our
            : (this.other instanceof Unit) ? (Unit)this.other : null;
        final Settlement settlement = (this.our instanceof Settlement)
            ? (Settlement)this.our : (this.other instanceof Settlement)
            ? (Settlement)this.other : null;
        String s = " ";
        if (unit != null && settlement != null) {
            s = Messages.message(StringTemplate.template("tradeTalk.place")
                .addName("%settlement%", settlement.getName())
                .addStringTemplate("%unit%", unit.getLabel()));
        } else if (withNatives()) {
            s = (this.route == null) ? text("byMessenger")
                : Messages.message(StringTemplate
                    .template("negotiationDialog.byBearers")
                    .addName("%settlement%", this.route.getEuropean().getName())
                    .addStringTemplate("%village%", this.route.getNative()
                        .getLocationLabelFor(this.player)));
        } else if (this.context == TradeContext.REMOTE) {
            s = text("byLetter");
        }
        return label(s, "normal-plain-smaller", CREAM);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getSpeech() {
        return (this.comment == null) ? "" : Messages.message(this.comment);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getAdvice() {
        return (this.context == TradeContext.CONTACT
            && getFreeColClient().tutorialMode())
            ? text("contact.tutorial") : null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JComponent buildState() {
        final Stance now = this.player.getStance(this.otherPlayer);
        final JPanel ret = new JPanel(new MigLayout("insets 0, fill",
                                                    "[][grow, right]"));
        ret.setOpaque(false);
        ret.add(label(text("now"), "normal-plain-tiny", SOFT));
        final JLabel stance = label(Messages.getName(now), "normal-bold-smaller",
            (now == Stance.WAR) ? coral()
                : ImageLibrary.getColor("color.text.Wood"));
        shrink(stance, px(112), "normal-bold-smaller", "normal-bold-tiny",
               "normal-plain-tiny");
        stance.setToolTipText(stance.getText());
        ret.add(stance, "wmin 0");
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JLabel buildWorth(boolean ours) {
        final Market market = this.player.getMarket();
        if (!isTrade() || market == null) return null;
        final List<Goods> goods = this.agreement.getGoodsGivenBy(side(ours));
        if (goods.isEmpty()) return null;
        // What it costs to buy there, or brings when sold there
        int worth = Math.max(0, this.agreement.getGoldGivenBy(side(ours)));
        for (Goods g : goods) {
            worth += (ours) ? market.getBidPrice(g.getType(), g.getAmount())
                : market.getSalePrice(g.getType(), g.getAmount());
        }
        final JLabel ret = label(Messages.message(StringTemplate
                .template("tradeTalk.inEurope").addAmount("%amount%", worth)),
            "normal-plain-tiny", SOFT);
        ret.setToolTipText(Messages.message((ours) ? "tradeTalk.inEurope.ours"
                : "tradeTalk.inEurope.theirs"));
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean canPick() { return true; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<JComponent> buildCards(boolean ours) {
        final List<JComponent> ret = new ArrayList<>();
        final List<GoodsType> done = new ArrayList<>();
        for (TradeItem ti : this.agreement.getItemsGivenBy(side(ours))) {
            if (isShared(ti)) continue;
            final String name = Messages.message(ti.getLabel());
            final Runnable remove = () -> remove(ti);
            if (ti instanceof GoldTradeItem) {
                ret.add(buildCard(goodsIcon(null, 50), Messages.message("tradeTalk.goldName"),
                        null, ti.getGold(), STEP_GOLD, n -> setGold(ours, n),
                        remove, null));
            } else if (ti instanceof GoodsTradeItem) {
                final GoodsType type = ti.getGoods().getType();
                if (done.contains(type)) continue;
                done.add(type); // All lots of it on one card
                ret.add(buildCard(goodsIcon(type, 50), Messages.getName(type),
                        null, offered(ours, type), STEP,
                        n -> setGoods(ours, type, n),
                        () -> setGoods(ours, type, 0), null));
            } else if (ti instanceof ColonyTradeItem) {
                final Colony colony = ti.getColony(getGame());
                ret.add(buildCard(colonyIcon(48), name,
                        (colony == null) ? name : colony.getName(), -1, 0, null,
                        remove, null));
            } else if (ti instanceof MapTradeItem) {
                ret.add(buildCard(mapIcon(50), name,
                        Messages.getName("model.tradeItem.map"), -1, 0, null,
                        remove, null));
            } else if (ti instanceof UnitTradeItem) {
                ret.add(buildCard(unitIcon(ti.getUnit(), 54), name,
                        ti.getUnit().getDescription(), -1, 0, null, remove, null));
            } else if (ti instanceof InciteTradeItem) {
                ret.add(buildCard(warOn(ti.getVictim(), 50), name, Messages.message(StringTemplate
                            .template("negotiationDialog.warOn")
                            .addStringTemplate("%nation%",
                                nameOf(ti.getVictim()))), -1, 0, null, remove, null));
            } else if (ti instanceof MediateTradeItem) {
                final Player enemy = ((MediateTradeItem)ti).getEnemy();
                ret.add(buildCard(peaceIcon(enemy, 50), name, Messages.message(StringTemplate
                            .template("negotiationDialog.peaceWith")
                            .addStringTemplate("%nation%", nameOf(enemy))),
                        -1, 0, null, remove, null));
            }
        }
        return ret;
    }

    private static StringTemplate nameOf(Player p) {
        return (p.isIndian()) ? StringTemplate.key(Messages.nameKey(p.getNationType()))
            : p.getCountryLabel();
    }

    private ImageIcon mapIcon(int size) {
        return fitted(skin("map"), px(size), px(size));
    }

    private ImageIcon warIcon(int size) {
        final GoodsType muskets
            = getSpecification().getGoodsType("model.goods.muskets");
        return goodsIcon(muskets, size);
    }

    /** The arms of the people to make peace with. */
    private ImageIcon peaceIcon(Player enemy, int size) {
        return fitted(this.lib.getScaledNationImage(enemy),
                      px(size), px(size));
    }

    /** The flag of a country, small. */
    private BufferedImage flagOf(Player p, int height) {
        return this.lib.getFlatFlagImage(MiniFlagImages.flagKey(p),
                                         height * 3 / 2, height);
    }

    /** The sign of war with the flag of the enemy in front of it. */
    private ImageIcon warOn(Player victim, int size) {
        final ImageIcon war = warIcon(size);
        final BufferedImage flag = flagOf(victim, px(20));
        final int w = war.getIconWidth() + flag.getWidth() / 2,
            h = war.getIconHeight();
        final BufferedImage ret
            = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = ret.createGraphics();
        g.drawImage(war.getImage(), 0, 0, null);
        final int x = w - flag.getWidth(), y = h - flag.getHeight();
        g.drawImage(flag, x, y, null);
        g.setColor(new Color(40, 22, 10, 90));
        g.drawRect(x, y, flag.getWidth() - 1, flag.getHeight() - 1);
        g.dispose();
        return new ImageIcon(ret);
    }

    private ImageIcon unitIcon(Unit unit, int size) {
        return fitted(this.lib.getScaledUnitImage(unit), px(size), px(size));
    }

    /** Some houses; a whole colony with its flag is too small here. */
    private ImageIcon colonyIcon(int size) {
        return fitted(trimmed(ImageLibrary.getUnscaledImage(
                    "image.settlement.generic_european.buildings.b")),
            px(size * 3 / 2), px(size));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getShelfText(boolean ours) {
        return text((ours) ? "canGive" : "canAsk");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected int getShelfCell() {
        return (isTrade()) ? GOODS_CELL : WORD_CELL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected int getShelfRows() { return (isTrade()) ? 2 : 1; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<JComponent> buildShelf(boolean ours) {
        final List<JComponent> ret = new ArrayList<>();
        final int gold = goldOf(ours);
        final String goldName = Messages.message("tradeTalk.goldName");
        // What lies on the table in full is no longer here
        if (Math.max(0, this.agreement.getGoldGivenBy(side(ours))) < gold) {
            ret.add(buildCell(goodsIcon(null, 34), (gold >= HUGE_DEMAND)
                    ? goldName : String.valueOf(gold), goldName, false, b ->
                    setGold(ours, Math.max(0, this.agreement
                            .getGoldGivenBy(side(ours))) + STEP_GOLD)));
        }
        if (isTrade()) {
            for (GoodsType gt : goodsOf(ours)) {
                if (offered(ours, gt) >= amountOf(ours, gt)) continue;
                ret.add(buildCell(goodsIcon(gt, 34), (ours)
                        ? String.valueOf(amountOf(true, gt)) : " ",
                        Messages.getName(gt), false, b ->
                        setGoods(ours, gt, offered(ours, gt) + STEP_ADD)));
            }
            for (Unit u : unitsOf(ours)) {
                ret.add(buildCell(unitIcon(u, 40), " ", u.getDescription(),
                        false, b -> add(new UnitTradeItem(getGame(), side(ours),
                                side(!ours), u))));
            }
            return ret;
        }
        if (this.route != null) {
            final List<GoodsType> types = transform(goodsOf(ours),
                gt -> offered(ours, gt) < amountOf(ours, gt));
            if (!types.isEmpty()) {
                ret.add(buildCell(goodsIcon(types.get(0), 34), down(text("goods")),
                        Messages.getName("model.tradeItem.goods"), false, b -> {
                            final JPopupMenu menu = new JPopupMenu();
                            for (GoodsType gt : types) {
                                item(menu, Messages.getName(gt) + ((ours)
                                        ? " (" + amountOf(true, gt) + ")" : ""), () ->
                                    setGoods(ours, gt, offered(ours, gt) + STEP_ADD))
                                    .setIcon(goodsIcon(gt, 20));
                            }
                            show(menu, b);
                        }));
            }
        }
        if (isTalk() && !hasMap(ours)) {
            final String map = Messages.getName("model.tradeItem.map");
            ret.add(buildCell(mapIcon(36), map, map, false, b ->
                    add(new MapTradeItem(getGame(), side(ours), side(!ours)))));
        }
        if (this.context == TradeContext.DIPLOMATIC) {
            final List<Colony> colonies = coloniesOf(ours);
            if (!colonies.isEmpty()) {
                final String name = Messages.getName("model.tradeItem.colony");
                ret.add(buildCell(colonyIcon(32),
                        down(text("colony")), name, false, b -> {
                            final JPopupMenu menu = new JPopupMenu();
                            for (Colony c : colonies) {
                                item(menu, c.getName(), () ->
                                    add(new ColonyTradeItem(getGame(), side(ours),
                                            side(!ours), c)));
                            }
                            show(menu, b);
                        }));
            }
        }
        final List<Player> victims = victimsOf(ours);
        if (!victims.isEmpty()) {
            ret.add(buildCell(warIcon(34), down(text("war")),
                    Messages.getName("model.tradeItem.incite"), false, b -> {
                        final JPopupMenu menu = new JPopupMenu();
                        for (Player p : victims) {
                            final StringTemplate name = (p.isMetropole())
                                ? StringTemplate.template("negotiationDialog.motherCountry")
                                    .addStringTemplate("%nation%", nameOf(p))
                                : nameOf(p);
                            item(menu, Messages.message(name), () ->
                                add(new InciteTradeItem(getGame(), side(ours),
                                        side(!ours), p)))
                                .setIcon(new ImageIcon(flagOf(p, px(16))));
                        }
                        show(menu, b);
                    }));
        }
        final List<Player> enemies = enemiesOf(ours);
        if (!enemies.isEmpty()) {
            ret.add(buildCell(peaceIcon(enemies.get(0), 34), down(text("peace")),
                    Messages.message("model.tradeItem.mediate.tip"), false, b -> {
                        final JPopupMenu menu = new JPopupMenu();
                        for (Player p : enemies) {
                            item(menu, Messages.message(nameOf(p)), () ->
                                add(new MediateTradeItem(getGame(), side(ours),
                                        side(!ours), p)))
                                .setIcon(new ImageIcon(flagOf(p, px(16))));
                        }
                        show(menu, b);
                    }));
        }
        return ret;
    }

    private static JMenuItem item(JPopupMenu menu, String text, Runnable action) {
        final JMenuItem item = new JMenuItem(text);
        item.setName("talk.item");
        item.addActionListener((ActionEvent ae) -> action.run());
        return menu.add(item);
    }

    private static void show(JPopupMenu menu, JButton button) {
        menu.show(button, 0, button.getHeight());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JComponent buildMiddle() {
        if (isTrade()) return super.buildMiddle();
        final Stance now = this.otherPlayer.getStance(this.player);
        final List<JComponent> table = new ArrayList<>();
        final TradeItem stance = find(this.agreement.getItems(),
            ti -> ti instanceof StanceTradeItem);
        final TradeItem treaty = find(this.agreement.getItems(),
            ti -> ti instanceof TradeAgreementTradeItem);
        final TradeItem border = find(this.agreement.getItems(),
            ti -> ti instanceof BorderTradeItem);
        if (stance != null) {
            // Room for the present state only if it is alone
            table.add(sheet(Messages.getName(stance.getStance()),
                (treaty != null || border != null || now == stance.getStance()
                    || now == Stance.UNCONTACTED) ? null
                : Messages.message(StringTemplate.template("negotiationDialog.instead")
                    .addName("%stance%", Messages.getName(now)
                        .toLowerCase(Locale.getDefault()))),
                () -> {
                    this.agreement.removeType(StanceTradeItem.class);
                    refresh();
                }));
        }
        if (treaty != null) {
            table.add(sheet(Messages.getName("model.tradeItem.tradeAgreement"),
                            null, () -> remove(treaty)));
        }
        if (border != null) {
            table.add(sheet(Messages.getName("model.tradeItem.border"),
                            null, () -> remove(border)));
        }

        final List<JComponent> shelf = new ArrayList<>();
        final JButton stances = smallButton(down(Messages
                .getName("model.tradeItem.stance")), true);
        stances.addActionListener((ActionEvent ae) -> {
                final JPopupMenu menu = new JPopupMenu();
                for (Stance s : getStances()) {
                    item(menu, Messages.getName(s), () ->
                        add(new StanceTradeItem(getGame(), this.otherPlayer,
                                                this.player, s)));
                }
                show(menu, stances);
            });
        if (!getStances().isEmpty()) shelf.add(stances);
        // Agreements need contact first.
        if (border == null && (this.context == TradeContext.DIPLOMATIC
                || this.context == TradeContext.REMOTE)) {
            final JButton b = smallButton(Messages.getName("model.tradeItem.border"),
                BorderTradeItem.isPossible(this.player, this.otherPlayer));
            b.setToolTipText(Messages.message("model.tradeItem.border.tip"));
            b.addActionListener((ActionEvent ae) ->
                add(new BorderTradeItem(getGame(), this.player, this.otherPlayer)));
            shelf.add(b);
        }
        if (!withNatives() && (this.context == TradeContext.DIPLOMATIC
                || this.context == TradeContext.REMOTE)) {
            final JButton b = smallButton(Messages
                .getName("model.tradeItem.tradeAgreement"),
                TradeAgreementTradeItem.isPossible(this.player, this.otherPlayer));
            b.addActionListener((ActionEvent ae) ->
                add(new TradeAgreementTradeItem(getGame(), this.player,
                                                this.otherPlayer)));
            if (treaty == null) shelf.add(b);
        }
        return buildShared(text("together"), table, shelf);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void addButtons(JPanel panel) {
        final boolean theirs = isAnswer() && !isChanged();
        // Nobody walks away from a first meeting without a word.
        final boolean must = this.context == TradeContext.CONTACT && !isAnswer();
        final JButton accept = button("negotiationDialog.accept", text("accept"),
                                      theirs, true);
        accept.addActionListener((ActionEvent ae) -> answer(TradeStatus.ACCEPT_TRADE));
        final JButton send = button("negotiationDialog.send", text("send"),
            must || (!theirs && !this.agreement.isEmpty()), !theirs);
        send.addActionListener((ActionEvent ae) -> answer(TradeStatus.PROPOSE_TRADE));
        panel.add(accept, "wmin " + px(140));
        panel.add(send, "wmin " + px(130));
        space(panel);
        if (!must) {
            final JButton leave = button("negotiationDialog.cancel",
                (isAnswer()) ? Messages.message("tradeTalk.refuse") : text("cancel"),
                true, false);
            leave.addActionListener((ActionEvent ae) -> answer(TradeStatus.REJECT_TRADE));
            panel.add(leave, "wmin " + px(140));
        }
    }


    // Override FreeColDialog

    /**
     * {@inheritDoc}
     */
    @Override
    public DiplomaticTrade getResponse() {
        final Object value = getValue();
        this.agreement.setStatus((value instanceof TradeStatus)
            ? (TradeStatus)value : TradeStatus.REJECT_TRADE);
        return this.agreement;
    }
}
