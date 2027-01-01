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

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.images.MeetingPicture;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.AbstractGoods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.TradeTalk;
import net.sf.freecol.common.model.TradeTalk.Action;
import net.sf.freecol.common.model.TradeTalk.Answer;
import net.sf.freecol.common.model.TradeTalk.Side;
import net.sf.freecol.common.util.ImageUtils;


/**
 * Talk about trade with natives: at their settlement with a carrier, or
 * with their trader at a colony (2026-12-27).  Who plays natives has the
 * same with anybody else (2026-12-31).
 *
 * On the left what we give, on the right what they give, and under it
 * what each has.  The dialog stays open while the natives answer
 * ({@link #update}).
 */
public final class TradeTalkDialog extends TalkDialog<Boolean> {

    private static final int MAXIMUM = GoodsContainer.CARGO_SIZE;

    /** How much a click changes. */
    private static final int STEP = 10, STEP_ADD = 20, STEP_GOLD = 50;

    private static final int SHELF_CELL = 46, SHELF_COLUMNS = 7;

    private final Player player;
    private TradeTalk talk;

    /** What is on the table now, and what was before the last answer. */
    private Side ours, theirs, oursBefore, theirsBefore;

    /** Is the server thinking? */
    private boolean waiting = false;


    /**
     * Create a new talk about trade.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param talk The {@code TradeTalk} so far.
     */
    public TradeTalkDialog(FreeColClient freeColClient, JFrame frame,
                           TradeTalk talk) {
        super(freeColClient, frame);
        this.player = talk.getTalker();
        take(talk);
        start(frame);
    }


    /**
     * Show the next answer.
     *
     * @param talk The {@code TradeTalk} from the server.
     */
    public void update(TradeTalk talk) {
        take(talk);
        refresh();
    }

    /**
     * Is this the dialog about another state of the talk?
     *
     * @param other The other {@code TradeTalk}.
     * @return True if it is between the same two.
     */
    public boolean isAbout(TradeTalk other) {
        // A trader the client does not know is sent along each time
        return other.getUnit().equals(this.talk.getUnit())
            && other.getSettlement() == this.talk.getSettlement();
    }

    private void take(TradeTalk talk) {
        this.talk = talk;
        this.waiting = talk.getAnswer() == Answer.WAITING;
        this.oursBefore = this.ours;
        this.theirsBefore = this.theirs;
        this.ours = new Side(talk.getOurs());
        this.theirs = new Side(talk.getTheirs());
    }

    /** Did we change what they said last? */
    private boolean isChanged() {
        return !this.ours.isSame(this.talk.getOurs())
            || !this.theirs.isSame(this.talk.getTheirs());
    }

    private boolean isLast() { return this.talk.getAnswer() == Answer.LAST; }

    private boolean isEnd() { return this.talk.getAnswer().isEnd(); }

    /** Is there a person on the other side too?  They have no patience. */
    private boolean isShared() { return this.talk.getMaximumPatience() <= 0; }

    /** Nothing can change on the table. */
    private boolean isFixed() { return isLast() || isEnd() || this.waiting; }

    /** Is what lies on the table their own offer? */
    private boolean isTheirOffer() {
        switch (this.talk.getAnswer()) {
        case VISIT: case PRICE: case COUNTER: case LAST:
            return !isChanged();
        default:
            return false;
        }
    }

    private void act(Action action) {
        if (this.waiting) return;
        this.waiting = true;
        final TradeTalk t = new TradeTalk(this.talk.getUnit(),
            this.talk.getSettlement(), new Side(this.ours), new Side(this.theirs));
        refreshButtons();
        if (!igc().tradeTalk(action, t)) { // Try something else
            this.waiting = false;
            refreshButtons();
            return;
        }
        SwingUtilities.invokeLater(() -> { // After the answer, if any
                if (!this.waiting
                    || this.talk.getAnswer() == Answer.WAITING) return;
                this.waiting = false;
                refreshButtons();
            });
    }

    private static String text(String key) {
        return Messages.message("tradeTalk." + key);
    }


    // Implement TalkDialog

    /**
     * {@inheritDoc}
     */
    @Override
    protected Player getOther() { return this.talk.getAnswerer(); }

    /**
     * {@inheritDoc}
     */
    @Override
    protected MeetingPicture getPicture() {
        final Unit unit = this.talk.getUnit();
        final Settlement settlement = this.talk.getSettlement();
        return (unit.getOwner() == this.player)
            ? new MeetingPicture(unit, settlement)
            : new MeetingPicture(settlement, unit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getTitleText() {
        final String key = (this.talk.isVisit()) ? "tradeTalk.title.visit"
            : "tradeTalk.title";
        return Messages.message((getOther().isEuropean())
            ? StringTemplate.template(key + ".country")
                .addStringTemplate("%country%", getOther().getCountryLabel())
            : StringTemplate.template(key)
                .addNamed("%nation%", getOther().getNationType()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JLabel buildSubtitle() {
        final Player natives = getOther();
        final StringBuilder sb = new StringBuilder(64);
        final String gap = "   \u00b7   ";
        if (!this.talk.isVisit()
            && this.talk.getSettlement() instanceof IndianSettlement
            && this.talk.getSettlement().isCapital()) { // The chief himself
            sb.append(Messages.message(natives.getChiefLabel())).append(gap);
        }
        sb.append(Messages.message(StringTemplate
                .template((this.talk.isVisit()) ? "tradeTalk.place.visit"
                    : "tradeTalk.place")
                .addName("%settlement%", this.talk.getSettlement().getName())
                .addStringTemplate("%unit%", this.talk.getUnit().getLabel())));
        if (natives.isEuropean()) {
            return label(sb.toString(), "normal-plain-smaller", CREAM);
        }
        sb.append(gap).append(Messages.message(NativeCharacter.of(natives)
                    .getNameKey()));
        final Tension tension = (this.talk.isVisit()) ? natives.getTension(this.player)
            : ((IndianSettlement)this.talk.getSettlement()).getAlarm(this.player);
        if (tension != null) sb.append(gap).append(Messages.getName(tension));
        final JLabel ret = label(sb.toString(), "normal-plain-smaller", CREAM);
        ret.setToolTipText(Messages.message(NativeCharacter.of(natives)
                .getDescriptionKey()));
        return ret;
    }

    /** Describe goods and gold in words. */
    private static String inWords(Side side) {
        final List<String> all = new ArrayList<>();
        for (AbstractGoods ag : side.getGoods()) {
            all.add(Messages.message(ag.getLabel()));
        }
        if (side.getGold() > 0) {
            all.add(Messages.message(StringTemplate.template("tradeTalk.gold")
                    .addAmount("%amount%", side.getGold())));
        }
        final StringBuilder sb = new StringBuilder(64);
        for (int i = 0; i < all.size(); i++) {
            if (i > 0) {
                sb.append((i < all.size() - 1) ? ", " : " " + text("and") + " ");
            }
            sb.append(all.get(i));
        }
        return sb.toString();
    }

    /** What the natives say. */
    @Override
    protected String getSpeech() {
        final Answer answer = this.talk.getAnswer();
        String key = "say." + answer.toString().toLowerCase(Locale.US);
        if (answer == Answer.WELCOME) {
            key += "." + ((getOther().isEuropean()) ? "european"
                : NativeCharacter.of(getOther()).getKey());
        } else if ((answer == Answer.COUNTER || answer == Answer.LAST)
            && this.theirsBefore != null
            && !this.talk.getTheirs().isSame(this.theirsBefore)) {
            key += ".less";
        }
        return Messages.message(StringTemplate.template("tradeTalk." + key)
            .addName("%ours%", inWords(this.talk.getOurs()))
            .addName("%theirs%", inWords(this.talk.getTheirs())));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JComponent buildState() {
        if (isEnd() || isShared()) return null;
        final int left = this.talk.getPatience(),
            all = this.talk.getMaximumPatience(), size = px(15),
            gap = px((all > 5) ? 2 : 5);
        final BufferedImage full = skin("patience.full"),
            spent = skin("patience.spent");
        final JComponent dots = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    for (int i = 0; i < all; i++) {
                        ImageUtils.drawScaled((Graphics2D)g,
                            (i < left) ? full : spent, i * (size + gap), 0,
                            size, size);
                    }
                }
            };
        dots.setPreferredSize(new Dimension(all * (size + gap) - gap, size));
        final JPanel ret = new JPanel(new MigLayout("insets 0, fill",
                                                    "[][grow, right]"));
        ret.setOpaque(false);
        ret.setToolTipText(text("patience.tip"));
        ret.add(label(text("patience"), "normal-plain-tiny", SOFT));
        ret.add(dots);
        return ret;
    }

    /** What a side is worth in Europe. */
    private int getEuropeanValue(Side side, boolean our) {
        final Market market = this.player.getMarket();
        int ret = side.getGold();
        for (AbstractGoods ag : side.getGoods()) {
            ret += (market == null) ? 0
                : (our) ? market.getBidPrice(ag.getType(), ag.getAmount())
                : market.getSalePrice(ag.getType(), ag.getAmount());
        }
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JLabel buildWorth(boolean our) {
        final Side side = (our) ? this.ours : this.theirs;
        if (side.isEmpty() || this.player.isIndian()) return null;
        final JLabel ret = label(Messages.message(StringTemplate
                .template("tradeTalk.inEurope")
                .addAmount("%amount%", getEuropeanValue(side, our))),
            "normal-plain-tiny", SOFT);
        ret.setToolTipText(text((our) ? "inEurope.ours" : "inEurope.theirs"));
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean canPick() { return !isFixed(); }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<JComponent> buildCards(boolean our) {
        final Side side = (our) ? this.ours : this.theirs;
        final List<JComponent> ret = new ArrayList<>();
        for (AbstractGoods ag : side.getGoods()) {
            ret.add(buildCard(our, ag.getType(), ag.getAmount()));
        }
        if (side.getGold() > 0) ret.add(buildCard(our, null, side.getGold()));
        return ret;
    }

    private static String nameOf(GoodsType type) {
        return (type == null) ? text("goldName") : Messages.getName(type);
    }

    private int amountOf(boolean our, GoodsType type) {
        final Side side = (our) ? this.ours : this.theirs;
        return (type == null) ? side.getGold() : side.get(type);
    }

    private Side stockOf(boolean our) {
        return (our) ? this.talk.getOurStock() : this.talk.getTheirStock();
    }

    /** Is as much as can be given on the table? */
    private boolean isAllThere(boolean our, GoodsType type) {
        final int amount = amountOf(our, type);
        return amount > 0
            && amount >= Math.min(MAXIMUM, stockOf(our).get(type));
    }

    private void setAmount(boolean our, GoodsType type, int amount) {
        final Side side = (our) ? this.ours : this.theirs, stock = stockOf(our),
            other = (our) ? this.theirs : this.ours;
        if (amount > 0) { // Nobody buys gold with gold, or furs with furs
            if (type == null) other.setGold(0); else other.set(type, 0);
        }
        if (type == null) {
            side.setGold(Math.min(amount, stock.getGold()));
        } else {
            side.set(type, Math.min(amount, Math.min(MAXIMUM, stock.get(type))));
        }
        refresh();
    }

    private JComponent buildCard(boolean our, GoodsType type, int amount) {
        final Side before = (our) ? this.oursBefore : this.theirsBefore;
        final Answer answer = this.talk.getAnswer();
        String note = null;
        if (!isChanged()) {
            final int was = (before == null) ? 0
                : (type == null) ? before.getGold() : before.get(type);
            if (answer == Answer.VISIT && our) {
                note = text("asked");
            } else if ((answer == Answer.COUNTER || answer == Answer.LAST)
                && before != null && was != amount) {
                note = Messages.message(StringTemplate.template("tradeTalk.was")
                    .addAmount("%amount%", was));
            }
        }
        final boolean fixed = isFixed();
        return buildCard(goodsIcon(type, 50), nameOf(type), null, amount,
            (type == null) ? STEP_GOLD : STEP,
            (fixed) ? null : (int n) -> setAmount(our, type, n),
            (fixed) ? null : () -> setAmount(our, type, 0), note);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getShelfText(boolean our) {
        if (isEnd()) return " ";
        final boolean carrier = our != this.talk.isVisit();
        String ret = text((this.talk.isVisit())
            ? ((our) ? "stock.colony" : "stock.trader")
            : (carrier && this.player.isIndian())
            ? ((this.talk.getUnit().getSpaceLeft() > 0)
                ? "stock.trader" : "stock.trader.full")
            : (carrier) ? ((this.talk.getUnit().getSpaceLeft() > 0)
                ? "stock.carrier" : "stock.carrier.full")
            : "stock.settlement");
        if (our && !this.talk.getWanted().isEmpty()) {
            ret += "   \u00b7   " + text("liked");
        }
        return ret;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected int getShelfCell() { return SHELF_CELL; }

    /**
     * {@inheritDoc}
     */
    @Override
    protected int getShelfRows() {
        return Math.min(2, Math.max(rowsOf(stockOf(true)), rowsOf(stockOf(false))));
    }

    private static int rowsOf(Side stock) {
        final int n = stock.getGoods().size() + ((stock.getGold() > 0) ? 1 : 0);
        return Math.max(1, (n + SHELF_COLUMNS - 1) / SHELF_COLUMNS);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<JComponent> buildShelf(boolean our) {
        final Side stock = stockOf(our);
        final List<JComponent> ret = new ArrayList<>();
        if (isEnd()) return ret; // Done with it
        // What lies on the table in full is no longer here
        if (stock.getGold() > amountOf(our, null)) {
            ret.add(buildStock(our, null, stock.getGold(), false));
        }
        final List<GoodsType> liked = (our) ? this.talk.getWanted()
            : new ArrayList<GoodsType>();
        for (GoodsType gt : liked) {
            if (isAllThere(our, gt)) continue;
            ret.add(buildStock(our, gt, stock.get(gt), true));
        }
        for (AbstractGoods ag : stock.getGoods()) {
            if (!liked.contains(ag.getType()) && !isAllThere(our, ag.getType())) {
                ret.add(buildStock(our, ag.getType(), ag.getAmount(), false));
            }
        }
        return ret;
    }

    private JComponent buildStock(boolean our, GoodsType type, int amount,
                                  boolean liked) {
        return buildCell(goodsIcon(type, 34), String.valueOf(amount),
            nameOf(type), liked, (isLast() || isEnd()) ? null : b -> {
                if (isFixed()) return;
                setAmount(our, type, amountOf(our, type)
                    + ((type == null) ? STEP_GOLD : STEP_ADD));
            });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void addButtons(JPanel panel) {
        if (isEnd()) {
            final JButton close = make("close", true, true);
            close.addActionListener((ActionEvent ae) -> setValue(Boolean.TRUE));
            space(panel);
            panel.add(close, "wmin " + px(180));
            space(panel);
            return;
        }
        final boolean free = !this.waiting,
            both = !this.ours.isEmpty() && !this.theirs.isEmpty();
        final JButton agree = make("agree", free && isTheirOffer(), true);
        agree.addActionListener((ActionEvent ae) -> act(Action.OFFER));
        final JButton offer = make("offer", free && both && !isLast()
            && !isTheirOffer(), !isTheirOffer());
        offer.addActionListener((ActionEvent ae) -> act(Action.OFFER));
        final JButton ask = make((this.theirs.isEmpty()) ? "askGive" : "askWant",
            free && !isLast() && !(this.ours.isEmpty() && this.theirs.isEmpty()),
            false);
        ask.addActionListener((ActionEvent ae) -> act(Action.ASK));
        final JButton gift = make("gift", free && this.theirs.isEmpty()
            && this.ours.getGold() == 0 && !this.ours.getGoods().isEmpty(), false);
        gift.addActionListener((ActionEvent ae) -> act(Action.GIFT));
        final JButton leave = make((this.talk.isVisit()) ? "refuse" : "leave",
                                   true, false);
        leave.addActionListener((ActionEvent ae) -> setValue(Boolean.FALSE));
        panel.add(agree, "wmin " + px(140));
        panel.add(offer, "wmin " + px(130));
        space(panel);
        if (!isShared()) panel.add(ask);
        panel.add(gift);
        space(panel);
        panel.add(leave, "wmin " + px(140));
    }

    private JButton make(String key, boolean enabled, boolean main) {
        return button("tradeTalk." + key, text(key), enabled, main);
    }


    // Override FreeColDialog

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean getResponse() {
        getValue();
        return isEnd();
    }
}
