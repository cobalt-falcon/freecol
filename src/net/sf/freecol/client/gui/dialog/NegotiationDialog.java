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

package net.sf.freecol.client.gui.dialog;

import static net.sf.freecol.common.util.CollectionUtils.removeInPlace;
import static net.sf.freecol.common.util.CollectionUtils.any;
import static net.sf.freecol.common.util.CollectionUtils.alwaysTrue;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.ThreadLocalRandom;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JFormattedTextField;
import javax.swing.SwingConstants;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.ListCellRenderer;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicFormattedTextFieldUI;
import javax.swing.plaf.basic.BasicSpinnerUI;

import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.FontLibrary;
import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.TradeAgreementTradeItem;
import net.sf.freecol.common.model.MapTradeItem;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.ColonyTradeItem;
import net.sf.freecol.common.model.DiplomaticTrade;
import net.sf.freecol.common.model.DiplomaticTrade.TradeContext;
import net.sf.freecol.common.model.DiplomaticTrade.TradeStatus;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.GoldTradeItem;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsLocation;
import net.sf.freecol.common.model.GoodsTradeItem;
import net.sf.freecol.common.model.InciteTradeItem;
import net.sf.freecol.common.model.Market;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.StanceTradeItem;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.TradeItem;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitTradeItem;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ColorResource;
import net.sf.freecol.common.resources.ResourceManager;


/**
 * A parchment-style diplomatic dialogue. The local player's offer is on
 * the left, the other player's concessions on the right, and shared
 * diplomatic terms in the centre. The agreement remains the sole model.
 */
public final class NegotiationDialog extends FreeColDialog<DiplomaticTrade> {

    private static final Logger logger = Logger.getLogger(NegotiationDialog.class.getName());

    private static final int HUGE_DEMAND = 100000;

    private static final String ADD = "add";
    private static final String CLEAR = "clear";


    private class RemoveAction extends AbstractAction {
        private final TradeItem item;

        public RemoveAction(TradeItem item) {
            this.item = item;
        }

        // Interface ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            agreement.remove(item);
            updateDialog(true);
        }
    }

    private class ColonyTradeItemPanel extends MigPanel
            implements ActionListener {

        private final Player source;
        private final JComboBox<Colony> colonyBox;
        private final JButton clearButton;
        private final JButton addButton;
        private final JLabel label;
        private final List<Colony> allColonies;


        /**
         * Creates a new {@code ColonyTradeItemPanel} instance.
         *
         * @param source The {@code Player} source.
         */
        public ColonyTradeItemPanel(Player source) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.colonyBox = new JComboBox<>();
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);
            this.label = Utility.localizedLabel(Messages.getName("model.tradeItem.colony"));
            this.allColonies = source.getColonyList();

            setBorder(Utility.getSimpleLineBorder());

            add(this.label);
            add(this.colonyBox, "growx, wmin 0");
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);

            setSize(getPreferredSize());
        }


        /**
         * Update this panel.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        private void update(DiplomaticTrade dt) {
            if (!source.isEuropean()) return;

            // Remove all action listeners, so the update has no effect (except
            // updating the list).
            ActionListener[] listeners = this.colonyBox.getActionListeners();
            for (ActionListener al : listeners) {
                this.colonyBox.removeActionListener(al);
            }

            List<Colony> available = new ArrayList<>(allColonies);
            for (Colony c : dt.getColoniesGivenBy(source)) {
                if (available.contains(c)) {
                    available.remove(c);
                } else {
                    allColonies.add(c); // did not know about this!
                }
            }

            this.colonyBox.removeAllItems();
            for (Colony c : available) this.colonyBox.addItem(c);

            boolean enable = !available.isEmpty();
            this.clearButton.setEnabled(!enable);
            this.addButton.setEnabled(enable);
            this.colonyBox.setEnabled(enable);
            this.label.setEnabled(enable);

            for (ActionListener al : listeners) {
                this.colonyBox.addActionListener(al);
            }
        }


        // Implement ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    NegotiationDialog.this.addColonyTradeItem(source,
                            (Colony)colonyBox.getSelectedItem());
                    break;
                case CLEAR:
                    NegotiationDialog.this
                            .removeTradeItems(ColonyTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    private class GoldTradeItemPanel extends MigPanel
            implements ActionListener {

        private final Player source;
        private final JSpinner spinner;


        /**
         * Creates a new {@code GoldTradeItemPanel} instance.
         *
         * @param source The {@code Player} that is trading.
         * @param gold The maximum amount of gold to trade.
         */
        public GoldTradeItemPanel(Player source, int gold) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.spinner = new JSpinner(new SpinnerNumberModel(0, 0, gold, 1));
            JButton clearButton = Utility.localizedButton("negotiationDialog.clear");
            clearButton.addActionListener(this);
            clearButton.setActionCommand(CLEAR);
            JButton addButton = Utility.localizedButton("negotiationDialog.add");
            addButton.addActionListener(this);
            addButton.setActionCommand(ADD);
            // adjust entry size
            ((JSpinner.DefaultEditor)this.spinner.getEditor())
                                                 .getTextField()
                                                 .setColumns(5);

            setBorder(Utility.getSimpleLineBorder());

            add(Utility.localizedLabel(Messages.getName("model.tradeItem.gold")));
            add(Utility.localizedLabel(StringTemplate
                    .template("negotiationDialog.goldAvailable")
                    .addAmount("%amount%", gold)));
            add(this.spinner, "growx, wmin 0");
            add(clearButton, "split 2, alignx right");
            add(addButton);

            setSize(getPreferredSize());
        }


        /**
         * Update this panel.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        public void update(DiplomaticTrade dt) {
            int gold = dt.getGoldGivenBy(source);
            if (gold >= 0) {
                SpinnerNumberModel model
                        = (SpinnerNumberModel)spinner.getModel();
                model.setValue(gold);
            }
        }


        // Implement ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    int amount = ((Integer)spinner.getValue());
                    NegotiationDialog.this.addGoldTradeItem(source, amount);
                    break;
                case CLEAR:
                    NegotiationDialog.this.removeTradeItems(GoldTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    private class GoodsTradeItemPanel extends MigPanel
        implements ActionListener {

        private class GoodsBoxRenderer extends JLabel
                implements ListCellRenderer<Goods> {

            /**
             * {@inheritDoc}
             */
            @Override
            public Component getListCellRendererComponent(JList<? extends Goods> list,
                                                          Goods value, int index, boolean isSelected,
                                                          boolean cellHasFocus) {
                setText((value == null) ? ""
                        : Messages.message(value.getLabel(true)));
                return this;
            }
        }

        private final Player source;
        private final JComboBox<Goods> goodsBox;
        private final JButton clearButton;
        private final JButton addButton;
        private final JLabel label;
        private final List<Goods> allGoods;


        /**
         * Creates a new {@code GoodsTradeItemPanel} instance.
         *
         * @param source The {@code Player} nominally in possession of the
         *     goods (this may be totally fictional).
         * @param allGoods The {@code Goods} to trade.
         */
        public GoodsTradeItemPanel(Player source, List<Goods> allGoods) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.goodsBox = new JComboBox<>(new DefaultComboBoxModel<Goods>());
            this.goodsBox.setRenderer(new GoodsBoxRenderer());
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);
            this.label = Utility.localizedLabel(Messages.nameKey("model.tradeItem.goods"));
            this.allGoods = allGoods;

            setBorder(Utility.getSimpleLineBorder());

            add(this.label);
            add(this.goodsBox, "growx, wmin 0");
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);

            setSize(getPreferredSize());
        }


        /**
         * Update this panel.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        public void update(DiplomaticTrade dt) {
            // Remove all action listeners, so the update has no
            // effect (except updating the list).
            ActionListener[] listeners = this.goodsBox.getActionListeners();
            for (ActionListener al : listeners) {
                this.goodsBox.removeActionListener(al);
            }

            List<Goods> available = new ArrayList<>(allGoods);
            for (Goods goods : dt.getGoodsGivenBy(source)) {
                // Remove the ones already on the table
                for (int i = 0; i < available.size(); i++) {
                    Goods g = available.get(i);
                    if (g.getType() == goods.getType()) {
                        if (g.getAmount() <= goods.getAmount()) {
                            available.remove(i);
                        } else {
                            g.setAmount(g.getAmount() - goods.getAmount());
                        }
                        break;
                    }
                }
            }

            this.goodsBox.removeAllItems();
            for (Goods g : available) goodsBox.addItem(g);

            boolean enable = !available.isEmpty();
            this.label.setEnabled(enable);
            this.clearButton.setEnabled(!enable);
            this.addButton.setEnabled(enable);
            this.goodsBox.setEnabled(enable);

            for (ActionListener al : listeners) {
                this.goodsBox.addActionListener(al);
            }
        }


        // Interface ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    NegotiationDialog.this.addGoodsTradeItem(source,
                            (Goods)goodsBox.getSelectedItem());
                    break;
                case CLEAR:
                    NegotiationDialog.this
                            .removeTradeItems(GoodsTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    private class InciteTradeItemPanel extends MigPanel
        implements ActionListener {

        private class InciteBoxRenderer extends JLabel
                implements ListCellRenderer<Player> {

            /**
             * {@inheritDoc}
             */
            @Override
            public Component getListCellRendererComponent(JList<? extends Player> list,
                                                          Player value, int index, boolean isSelected,
                                                          boolean cellHasFocus) {
                setText((value == null) ? ""
                        : Messages.message(value.getNationLabel()));
                return this;
            }
        }

        private final Player source;
        private final Player other;
        private final JComboBox<Player> victimBox;
        private final JLabel label;
        private final JButton clearButton;
        private final JButton addButton;
        private final List<Player> available = new ArrayList<>();


        /**
         * Creates a new {@code InciteTradeItemPanel} instance.
         *
         * @param source The {@code Player} that is trading.
         * @param other The {@code Player} negotiated with.
         */
        public InciteTradeItemPanel(Player source, Player other) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.other = other;
            this.victimBox = new JComboBox<>(new DefaultComboBoxModel<Player>());
            this.victimBox.setRenderer(new InciteBoxRenderer());
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);
            this.label = Utility.localizedLabel(Messages.nameKey("model.tradeItem.incite"));

            setBorder(Utility.getSimpleLineBorder());

            available.clear();
            final Predicate<Player> incitablePred = p ->
                    p != this.other && this.source.getStance(p).isIncitable();
            available.addAll(transform(getGame().getLivePlayers(this.source),
                    incitablePred));

            add(this.label);
            add(this.victimBox, "growx, wmin 0");
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);

            setSize(getPreferredSize());
        }


        /**
         * Update this panel.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        public void update(DiplomaticTrade dt) {
            // Remove all action listeners, so the update has no
            // effect (except updating the list).
            ActionListener[] listeners = this.victimBox.getActionListeners();
            for (ActionListener al : listeners) {
                this.victimBox.removeActionListener(al);
            }

            this.victimBox.removeAllItems();
            for (Player p : available) victimBox.addItem(p);

            boolean enable = !available.isEmpty();
            this.label.setEnabled(enable);
            this.clearButton.setEnabled(!enable);
            this.addButton.setEnabled(enable);
            this.victimBox.setEnabled(enable);

            for (ActionListener al : listeners) {
                this.victimBox.addActionListener(al);
            }
        }


        // Implement ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    Player victim = (Player)victimBox.getSelectedItem();
                    if (victim != null) {
                        NegotiationDialog.this
                                .addInciteTradeItem(source, victim);
                    }   break;
                case CLEAR:
                    NegotiationDialog.this
                            .removeTradeItems(InciteTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    /**
     * Class for the stance trade panel.  Access needs to be public so
     * that comboBoxLabel() is externally visible.
     */
    public class StanceTradeItemPanel extends MigPanel
        implements ActionListener {

        private class StanceBoxRenderer extends JLabel
                implements ListCellRenderer<Stance> {

            /**
             * {@inheritDoc}
             */
            @Override
            public Component getListCellRendererComponent(JList<? extends Stance> list,
                                                          Stance value, int index, boolean isSelected,
                                                          boolean cellHasFocus) {
                setText((value == null) ? "" : Messages.getName(value));
                return this;
            }
        }

        private final Player source;
        private final Player target;
        private final JComboBox<Stance> stanceBox;
        private final JButton clearButton;
        private final JButton addButton;


        /**
         * Creates a new {@code StanceTradeItemPanel} instance.
         *
         * @param source The {@code Player} offering the stance change.
         * @param target The {@code Player} to consider the stance change.
         */
        public StanceTradeItemPanel(Player source, Player target) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.target = target;
            this.stanceBox = new JComboBox<>(new DefaultComboBoxModel<Stance>());
            this.stanceBox.setRenderer(new StanceBoxRenderer());
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);

            setBorder(Utility.getSimpleLineBorder());

            add(Utility.localizedLabel(Messages.nameKey("model.tradeItem.stance")));
            add(this.stanceBox, "growx, wmin 0");
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);
        }


        /**
         * Select the item with a given stance.
         *
         * @param stance The {@code Stance} to select.
         */
        private void setSelectedValue(Stance stance) {
            for (int i = 0; i < stanceBox.getItemCount(); i++) {
                if (stanceBox.getItemAt(i) == stance) {
                    stanceBox.setSelectedItem(i);
                }
            }
        }

        /**
         * Update this panel with a given trade.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        public void update(DiplomaticTrade dt) {
            stanceBox.removeAllItems();

            Stance stance = source.getStance(target);
            if (stance != Stance.WAR) {
                stanceBox.addItem(Stance.WAR);
            } else {
                stanceBox.addItem(Stance.CEASE_FIRE);
            }
            if (stance != Stance.PEACE && stance != Stance.UNCONTACTED) {
                stanceBox.addItem(Stance.PEACE);
            }
            if (stance == Stance.PEACE) {
                stanceBox.addItem(Stance.ALLIANCE);
            }

            Stance select = dt.getStance();
            if (select != null) setSelectedValue(select);
        }


        // Interface ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    Stance stance = (Stance)stanceBox.getSelectedItem();
                    NegotiationDialog.this.addStanceTradeItem(stance);
                    break;
                case CLEAR:
                    NegotiationDialog.this
                            .removeTradeItems(StanceTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    /**
     * A panel for an item that is either in the agreement or not: a
     * world map from one side, or a trade agreement between both.
     */
    private class ToggleTradeItemPanel extends MigPanel
        implements ActionListener {

        private final java.util.function.Predicate<TradeItem> match;
        private final java.util.function.BooleanSupplier possible;
        private final java.util.function.Supplier<TradeItem> make;
        private final JLabel label;
        private final JButton clearButton;
        private final JButton addButton;


        /**
         * Creates a new {@code ToggleTradeItemPanel} instance.
         *
         * @param nameKey The message key of the item name.
         * @param match Tells which items of the agreement it stands for.
         * @param possible Whether the item may be added at all.
         * @param make Makes a new item.
         */
        public ToggleTradeItemPanel(String nameKey,
                                    java.util.function.Predicate<TradeItem> match,
                                    java.util.function.BooleanSupplier possible,
                                    java.util.function.Supplier<TradeItem> make) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.match = match;
            this.possible = possible;
            this.make = make;
            this.label = Utility.localizedLabel(Messages.nameKey(nameKey));
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);

            setBorder(Utility.getSimpleLineBorder());

            add(this.label);
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);
        }


        /**
         * Update this panel.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        public void update(DiplomaticTrade dt) {
            final boolean present = any(dt.getItems(), this.match);
            final boolean enable = this.possible.getAsBoolean();
            this.label.setEnabled(enable || present);
            this.addButton.setEnabled(enable && !present);
            this.clearButton.setEnabled(present);
        }


        // Implement ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    if (!any(agreement.getItems(), this.match)) {
                        agreement.add(this.make.get());
                    }
                    updateDialog(true);
                    break;
                case CLEAR:
                    removeInPlace(agreement.getItems(), this.match);
                    updateDialog(true);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }

    private class UnitTradeItemPanel extends MigPanel
        implements ActionListener {

        private class UnitBoxRenderer extends JLabel
                implements ListCellRenderer<Unit> {

            /**
             * {@inheritDoc}
             */
            @Override
            public Component getListCellRendererComponent(JList<? extends Unit> list,
                                                          Unit value, int index, boolean isSelected,
                                                          boolean cellHasFocus) {
                setText((value == null) ? "" : value.getDescription());
                return this;
            }
        }

        private final Player source;
        private final JComboBox<Unit> unitBox;
        private final JButton clearButton;
        private final JButton addButton;
        private final JLabel label;
        private final List<Unit> allUnits;


        /**
         * Creates a new {@code UnitTradeItemPanel} instance.
         *
         * @param source The {@code Player} nominally in posession of the
         *     unit (this may be totally fictional).
         * @param allUnits The {@code Unit}s to trade.
         */
        public UnitTradeItemPanel(Player source, List<Unit> allUnits) {
            super(new MigLayout("wrap 1, insets 6px, gap 4px 3px", "[grow,fill]"));

            this.source = source;
            this.unitBox = new JComboBox<>(new DefaultComboBoxModel<Unit>());
            this.unitBox.setRenderer(new UnitBoxRenderer());
            this.clearButton = Utility.localizedButton("negotiationDialog.clear");
            this.clearButton.addActionListener(this);
            this.clearButton.setActionCommand(CLEAR);
            this.addButton = Utility.localizedButton("negotiationDialog.add");
            this.addButton.addActionListener(this);
            this.addButton.setActionCommand(ADD);
            this.label = Utility.localizedLabel(Messages.nameKey("model.tradeItem.unit"));
            this.allUnits = allUnits;

            setBorder(Utility.getSimpleLineBorder());

            add(this.label);
            add(this.unitBox, "growx, wmin 0");
            add(this.clearButton, "split 2, alignx right");
            add(this.addButton);

            setSize(getPreferredSize());
        }


        /**
         * Update this panel with a given trade.
         *
         * @param dt The {@code DiplomaticTrade} to update with.
         */
        private void update(DiplomaticTrade dt) {
            // Remove all action listeners, so the update has no
            // effect (except updating the list).
            ActionListener[] listeners = unitBox.getActionListeners();
            for (ActionListener al : listeners) {
                unitBox.removeActionListener(al);
            }

            List<Unit> available = new ArrayList<>(allUnits);
            for (Unit u : dt.getUnitsGivenBy(source)) {
                // Remove the ones already on the table
                if (available.contains(u)) {
                    available.remove(u);
                } else {
                    allUnits.add(u); // Did not know about this!
                }
            }

            unitBox.removeAllItems();
            for (Unit u : available) unitBox.addItem(u);

            boolean enable = !available.isEmpty();
            this.label.setEnabled(enable);
            clearButton.setEnabled(!enable);
            addButton.setEnabled(enable);
            unitBox.setEnabled(enable);

            for (ActionListener al : listeners) {
                unitBox.addActionListener(al);
            }
        }


        // Interface ActionListener

        /**
         * {@inheritDoc}
         */
        @Override
        public void actionPerformed(ActionEvent ae) {
            final String command = ae.getActionCommand();
            if (null != command) switch (command) {
                case ADD:
                    NegotiationDialog.this.addUnitTradeItem(source,
                            (Unit)unitBox.getSelectedItem());
                    break;
                case CLEAR:
                    NegotiationDialog.this
                            .removeTradeItems(UnitTradeItem.class);
                    break;
                default:
                    logger.warning("Bad command: " + command);
                    break;
            }
        }
    }


    /** The other player in the negotiation (!= getMyPlayer()). */
    private final Player otherPlayer;

    /** The agreement under negotiation. */
    private final DiplomaticTrade agreement;

    /** A comment message. */
    private final StringTemplate comment;

    /** The panels for various negotiable data. */
    private StanceTradeItemPanel stancePanel;
    private GoldTradeItemPanel goldOfferPanel, goldDemandPanel;
    private ColonyTradeItemPanel colonyOfferPanel, colonyDemandPanel;
    private GoodsTradeItemPanel goodsOfferPanel, goodsDemandPanel;
    private InciteTradeItemPanel inciteOfferPanel, inciteDemandPanel;
    private UnitTradeItemPanel unitOfferPanel, unitDemandPanel;
    private ToggleTradeItemPanel mapOfferPanel, mapDemandPanel, tradeAgreementPanel;

    /** A panel showing a summary of the current agreement. */
    private JPanel offerSummary, demandSummary, stanceSummary;

    /** Useful internal messages. */
    private StringTemplate demand, offer;

    /** Responses. */
    private ChoiceItem<DiplomaticTrade> send = null, accept = null;


    /**
     * Creates a new {@code NegotiationDialog} instance.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     * @param our Our {@code FreeColGameObject} that is negotiating.
     * @param other The other {@code FreeColGameObject}.
     * @param agreement The {@code DiplomaticTrade} agreement that
     *     is being negotiated.
     * @param comment An optional {@code StringTemplate}
     *     commentary message.
     */
    public NegotiationDialog(FreeColClient freeColClient, JFrame frame,
                             FreeColGameObject our, FreeColGameObject other,
                             DiplomaticTrade agreement, StringTemplate comment) {
        super(freeColClient, frame);

        final Player player = getMyPlayer();
        final Unit ourUnit = (our instanceof Unit) ? (Unit)our : null;
        final Colony ourColony = (our instanceof Colony) ? (Colony)our : null;

        // At a distance the governors negotiate themselves.
        this.otherPlayer = (other instanceof Player) ? (Player)other
            : ((Ownable)other).getOwner();
        this.agreement = agreement;
        this.comment = comment;

        StringTemplate nation = player.getCountryLabel(),
                otherNation = otherPlayer.getCountryLabel();
        this.demand = StringTemplate.template("negotiationDialog.demand")
                .addStringTemplate("%nation%", nation)
                .addStringTemplate("%otherNation%", otherNation);
        this.offer = StringTemplate.template("negotiationDialog.offer")
                .addStringTemplate("%nation%", nation)
                .addStringTemplate("%otherNation%", otherNation);

        NationSummary ns = igc().nationSummary(otherPlayer);
        int gold = (ns == null
                || ns.getGold() == Player.GOLD_NOT_ACCOUNTED) ? HUGE_DEMAND
                : ns.getGold();
        this.goldDemandPanel = new GoldTradeItemPanel(otherPlayer, gold);

        gold = (player.getGold() == Player.GOLD_NOT_ACCOUNTED) ? HUGE_DEMAND
                : player.getGold();
        this.goldOfferPanel = new GoldTradeItemPanel(player, gold);

        StringTemplate tutorial = null;
        TradeContext context = agreement.getContext();
        switch (context) {
            case CONTACT:
                if (freeColClient.tutorialMode()) {
                    tutorial = StringTemplate.key("negotiationDialog.contact.tutorial");
                }
                this.stancePanel = new StanceTradeItemPanel(player, otherPlayer);
                this.inciteOfferPanel = new InciteTradeItemPanel(player, otherPlayer);
                this.inciteDemandPanel = new InciteTradeItemPanel(otherPlayer, player);
                break;
            case DIPLOMATIC:
                this.stancePanel = new StanceTradeItemPanel(player, otherPlayer);
                this.colonyDemandPanel = new ColonyTradeItemPanel(otherPlayer);
                this.colonyOfferPanel = new ColonyTradeItemPanel(player);
                this.goodsDemandPanel = this.goodsOfferPanel = null;
                this.inciteOfferPanel = new InciteTradeItemPanel(player, otherPlayer);
                this.inciteDemandPanel = new InciteTradeItemPanel(otherPlayer, player);
                this.unitOfferPanel = this.unitDemandPanel = null;
                break;
            case TRADE:
                this.stancePanel = null;
                this.colonyDemandPanel = this.colonyOfferPanel = null;
                List<Goods> goods = getAnyGoods();
                this.goodsDemandPanel = new GoodsTradeItemPanel(otherPlayer, goods);
                GoodsLocation gl = (ourUnit != null) ? ourUnit : ourColony;
                goods = (ourUnit != null) ? ourUnit.getGoodsList()
                        : ourColony.getCompactGoodsList();
                for (Goods g : goods) {
                    if (g.getAmount() > GoodsContainer.CARGO_SIZE) {
                        g.setAmount(GoodsContainer.CARGO_SIZE);
                    }
                    g.setLocation(gl);
                }
                this.goodsOfferPanel = new GoodsTradeItemPanel(player, goods);
                this.inciteOfferPanel = this.inciteDemandPanel = null;
                this.unitDemandPanel = new UnitTradeItemPanel(otherPlayer,
                        getUnitUnitList(null));
                this.unitOfferPanel = new UnitTradeItemPanel(player,
                        ((ourUnit != null) ? getUnitUnitList(ourUnit)
                                : ourColony.getUnitList()));
                break;
            case REMOTE:
                // Only what needs nobody on the spot.
                this.stancePanel = new StanceTradeItemPanel(player, otherPlayer);
                this.colonyDemandPanel = this.colonyOfferPanel = null;
                this.goodsDemandPanel = this.goodsOfferPanel = null;
                this.inciteOfferPanel = new InciteTradeItemPanel(player, otherPlayer);
                this.inciteDemandPanel = new InciteTradeItemPanel(otherPlayer, player);
                this.unitOfferPanel = this.unitDemandPanel = null;
                break;
            case TRIBUTE:
                this.stancePanel = new StanceTradeItemPanel(player, otherPlayer);
                this.colonyDemandPanel = this.colonyOfferPanel = null;
                this.goodsDemandPanel = this.goodsOfferPanel = null;
                this.inciteOfferPanel = new InciteTradeItemPanel(player, otherPlayer);
                this.inciteDemandPanel = new InciteTradeItemPanel(otherPlayer, player);
                this.unitOfferPanel = this.unitDemandPanel = null;
                break;
            default:
                throw new IllegalStateException("Bogus trade context: " + context);
        }

        // Maps and trade agreements, between Europeans that talk.
        if (context == TradeContext.CONTACT || context == TradeContext.DIPLOMATIC
            || context == TradeContext.REMOTE) {
            final Game game = getGame();
            this.mapOfferPanel = new ToggleTradeItemPanel("model.tradeItem.map",
                ti -> ti instanceof MapTradeItem && ti.getSource() == player,
                () -> true, () -> new MapTradeItem(game, player, otherPlayer));
            this.mapDemandPanel = new ToggleTradeItemPanel("model.tradeItem.map",
                ti -> ti instanceof MapTradeItem && ti.getSource() == otherPlayer,
                () -> true, () -> new MapTradeItem(game, otherPlayer, player));
            // A trade agreement needs contact first.
            this.tradeAgreementPanel = (context == TradeContext.CONTACT) ? null
                : new ToggleTradeItemPanel("model.tradeItem.tradeAgreement",
                    ti -> ti instanceof TradeAgreementTradeItem,
                    () -> TradeAgreementTradeItem.isPossible(player, otherPlayer),
                    () -> new TradeAgreementTradeItem(game, player, otherPlayer));
        }

        JPanel panel = buildNegotiationPanel(frame, player, tutorial);

        String str;
        List<ChoiceItem<DiplomaticTrade>> c = choices();
        if (agreement.getVersion() > 0) { // A new offer can not be accepted
            str = Messages.message("negotiationDialog.accept");
            c.add(this.accept = new ChoiceItem<>(str, (DiplomaticTrade)null));
        }
        str = Messages.message("negotiationDialog.send");
        c.add(this.send = new ChoiceItem<>(str,
                (DiplomaticTrade)null).okOption());
        if (agreement.getVersion() > 0 || context != TradeContext.CONTACT) {
            str = Messages.message("negotiationDialog.cancel");
            c.add(new ChoiceItem<>(str,
                    (DiplomaticTrade)null).cancelOption().defaultOption());
        }
        updateDialog(false);

        // A PLAIN message avoids the automatic unit/settlement or question icon.
        initializeDialog(frame, DialogType.PLAIN, true, panel, null, c);
        styleDialogFooter(getContentPane());
        pack();
        setLocationRelativeTo(frame);
    }


    // Presentation resources. Defaults allow testing before new assets exist.
    private static Color ink() {
        return ResourceManager.getColor("color.palette.BrownDarkest", new Color(0x1d130d));
    }

    private static Color ruleColor() {
        return ResourceManager.getColor("color.palette.BrownLighter", new Color(0x957357));
    }

    private static Color negotiationColor(String name, int fallback) {
        ColorResource resource = ResourceManager.getColorResource("color.parchment." + name, false);
        return resource == null ? new Color(fallback) : resource.getColor();
    }

    private static BufferedImage optionalImage(String key) {
        ImageResource resource = ResourceManager.getImageResource(key, false);
        return resource == null ? null : resource.getImage();
    }

    private static JLabel fittedImage(BufferedImage image, int width, int height) {
        JLabel label = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (image == null || getWidth() <= 0 || getHeight() <= 0) return;
                double scale = Math.min((double)getWidth() / image.getWidth(),
                                        (double)getHeight() / image.getHeight());
                int w = Math.max(1, (int)Math.round(image.getWidth() * scale));
                int h = Math.max(1, (int)Math.round(image.getHeight() * scale));
                Graphics2D g2 = (Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                net.sf.freecol.common.util.ImageUtils.drawScaled(g2, image,
                    (getWidth() - w) / 2, (getHeight() - h) / 2, w, h);
                g2.dispose();
            }
        };
        label.setOpaque(false);
        label.setPreferredSize(new Dimension(width, height));
        return label;
    }

    private JLabel nationFlag(Player player) {
        JLabel label = new JLabel();
        label.setPreferredSize(new Dimension(132,108));
        observeIdentity(player, () -> {
            label.setIcon(new net.sf.freecol.client.gui.PreparedImageIcon(
                () -> getImageLibrary().requestDecorativeFlagImage(player,132,108), label));
            label.setToolTipText(Messages.message(player.getCountryLabel()));
            label.repaint();
        });
        return label;
    }

    private final java.util.List<Runnable> identityCleanup = new java.util.ArrayList<>();
    private void observeIdentity(Player player, Runnable refresh) {
        java.beans.PropertyChangeListener listener = event -> javax.swing.SwingUtilities.invokeLater(refresh);
        player.addPropertyChangeListener(Player.NATIONAL_IDENTITY_CHANGE, listener);
        identityCleanup.add(() -> player.removePropertyChangeListener(Player.NATIONAL_IDENTITY_CHANGE, listener));
        refresh.run();
    }
    @Override public void dispose() {
        identityCleanup.forEach(Runnable::run); identityCleanup.clear(); super.dispose();
    }
    
    private static BufferedImage negotiationArtwork() {
        final String prefix = "image.art.dialog.negotiation_europeans";
        // Only registered variants participate; missing optional keys are silent.
        List<String> keys = new ArrayList<>();
        keys.add(prefix);
        keys.add(prefix + ".2");
        keys.add(prefix + ".3");
        Collections.shuffle(keys, ThreadLocalRandom.current());
        for (String key : keys) {
            BufferedImage image = optionalImage(key);
            if (image != null) return image;
        }
        return null;
    }

    private static MigPanel transparentPanel(String layout, String columns) {
        MigPanel p = new MigPanel(new MigLayout(layout, columns));
        p.setOpaque(false);
        return p;
    }

    private static JTextArea paperText(StringTemplate template, int columns) {
        JTextArea text = new JTextArea(template == null ? "" : Messages.message(template));
        text.setFont(FontLibrary.getScaledFont("normal-plain-small"));
        text.setColumns(columns);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setFocusable(false);
        text.setOpaque(false);
        text.setForeground(ink());
        text.setBorder(null);
        return text;
    }

    private static void frameSection(JComponent c) {
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ruleColor()),
                BorderFactory.createEmptyBorder(5, 6, 5, 6)));
    }

    private static JScrollPane paperScroll(JComponent content, int width, int height) {
        JScrollPane scroll = new JScrollPane(content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(width, height));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private static String localText(String key, String fallback) {
        return Messages.containsKey(key) ? Messages.message(key) : fallback;
    }

    private static JPanel newSummary() {
        return transparentPanel("wrap 1, insets 3px, gap 3px", "[grow,fill]");
    }

    private JPanel buildNegotiationPanel(JFrame frame, Player player, StringTemplate tutorial) {
        // Keep the UI compact, including when there are more trade categories.
        int frameWidth = frame == null || frame.getWidth() <= 0 ? 1024 : frame.getWidth();
        int frameHeight = frame == null || frame.getHeight() <= 0 ? 768 : frame.getHeight();
        int availableWidth = Math.max(530, Math.min(780, frameWidth - 100));
        int centreWidth = availableWidth < 660 ? 135 : 168;
        int sideWidth = (availableWidth - centreWidth - 56) / 2;
        int editorHeight = Math.max(110, Math.min(220, frameHeight - 440));
        int proposalHeight = 75;

        this.offerSummary = newSummary();
        this.demandSummary = newSummary();
        this.stanceSummary = newSummary();

        String columns = "[" + sideWidth + "px!,fill][" + centreWidth
                + "px!,fill][" + sideWidth + "px!,fill]";
        final BufferedImage paper = optionalImage("image.background.PaperLight");
        JPanel panel = new MigPanel(new MigLayout(
                "wrap 3, insets 16px, gap 12px 8px", columns)) {
            @Override
            protected void paintComponent(Graphics g) {
                // FreeColDialog makes nested panels non-opaque; paint the paper explicitly.
                Graphics2D g2 = (Graphics2D)g.create();
                g2.setColor(negotiationColor("paper", 0xf1dfb8));
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (paper != null) {
                    for (int y = 0; y < getHeight(); y += paper.getHeight()) {
                        for (int x = 0; x < getWidth(); x += paper.getWidth()) {
                            g2.drawImage(paper, x, y, null);
                        }
                    }
                }
                g2.setColor(ruleColor());
                g2.drawRect(3, 3, Math.max(0, getWidth() - 7), Math.max(0, getHeight() - 7));
                g2.dispose();
            }
        };
        panel.setOpaque(false);

        JLabel title = Utility.localizedHeader("negotiationDialog.title."
                + agreement.getContext().getKey(), Utility.FONTSPEC_TITLE);
        title.setForeground(ink());
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        panel.add(title, "span 3, center");

        JPanel header = transparentPanel("wrap 3, insets 0, gap 8px", "[138px!,center][grow,fill][138px!,center]");
        JPanel ours = transparentPanel("wrap 1, insets 0, gap 2px", "[center]");
        ours.add(nationFlag(player), "w 132px!, h 108px!");
        JLabel ourName = new JLabel(Messages.message(player.getCountryLabel()));
        observeIdentity(player, () -> ourName.setText(Messages.message(player.getCountryLabel())));
        ourName.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        ours.add(ourName, "center");
        header.add(ours, "center, top");

        JLabel artwork = fittedImage(negotiationArtwork(), Math.max(100, availableWidth - 296), 144);
        header.add(artwork, "growx, wmin 0, h 144px!");

        JPanel theirs = transparentPanel("wrap 1, insets 0, gap 2px", "[center]");
        theirs.add(nationFlag(otherPlayer), "w 132px!, h 108px!");
        JLabel theirName = new JLabel(Messages.message(otherPlayer.getCountryLabel()));
        observeIdentity(otherPlayer, () -> theirName.setText(Messages.message(otherPlayer.getCountryLabel())));
        theirName.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        theirs.add(theirName, "center");
        header.add(theirs, "center, top");
        panel.add(header, "span 3, growx, wmin 0");

        if (comment != null) {
            JTextArea greeting = paperText(comment, 50);
            frameSection(greeting);
            panel.add(greeting, "span 3, growx, wmin 0");
        }
        if (tutorial != null) {
            JTextArea help = paperText(tutorial, 55);
            panel.add(help, "span 3, growx, wmin 0");
        }

        panel.add(buildSide(this.offer, offerSummary, true, sideWidth, editorHeight, proposalHeight,
                goldOfferPanel, colonyOfferPanel, goodsOfferPanel, unitOfferPanel, inciteOfferPanel,
                mapOfferPanel),
                "growx, top");

        JPanel centre = transparentPanel("wrap 1, insets 0, gap 5px", "[grow,fill]");
        BufferedImage symbol = optionalImage("image.art.dialog.negotiation_symbol");
        if (symbol != null) {
            centre.add(fittedImage(symbol, centreWidth, 54), "h 54px!, growx");
        }
        if (stancePanel != null) {
            centre.add(stancePanel, "growx, wmin 0");
        }
        if (tradeAgreementPanel != null) {
            centre.add(tradeAgreementPanel, "growx, wmin 0");
        }
        // A stance is shared between the parties, not a unilateral offer.
        centre.add(paperScroll(stanceSummary, centreWidth - 4, proposalHeight), "growx, wmin 0");
        panel.add(centre, "growx, top");

        panel.add(buildSide(this.demand, demandSummary, false, sideWidth, editorHeight, proposalHeight,
                goldDemandPanel, colonyDemandPanel, goodsDemandPanel, unitDemandPanel, inciteDemandPanel,
                mapDemandPanel),
                "growx, top");

        if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
            JLabel version = new JLabel("Version = " + agreement.getVersion());
            panel.add(version, "span 3, center");
        }
        stylePaperComponents(panel);
        // For a small window or long translations, keep everything reachable.
        int maxHeight = Math.max(260, frameHeight - 140);
        Dimension pref = panel.getPreferredSize();
        if (pref.height > maxHeight || pref.width > frameWidth - 40) {
            JScrollPane scroll = paperScroll(panel,
                    Math.min(pref.width + 20, Math.max(400, frameWidth - 65)),
                    Math.min(pref.height + 4, maxHeight));
            JPanel holder = transparentPanel("wrap 1, insets 0", "[grow,fill]");
            holder.add(scroll, "grow");
            return holder;
        }
        return panel;
    }

    private JPanel buildSide(StringTemplate heading, JPanel proposal, boolean ours, int width,
                             int editorHeight, int proposalHeight, JPanel... editors) {
        JPanel side = transparentPanel("wrap 1, insets 5px, gap 5px", "[grow,fill]");
        frameSection(side);
        JTextArea title = paperText(heading, 18);
        title.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        side.add(title, "growx, wmin 0");

        JPanel available = transparentPanel("wrap 1, insets 0, gap 4px", "[grow,fill]");
        for (JPanel editor : editors) {
            if (editor == null) continue;
            available.add(editor, "growx, wmin 0");
        }
        // Use the same height on both sides; a scroll bar appears for longer lists.
        side.add(paperScroll(available, Math.max(90, width - 18), editorHeight), "growx, wmin 0");
        JLabel proposalTitle = new JLabel(ours
                ? localText("negotiationDialog.ourProposal", "Our proposal")
                : localText("negotiationDialog.theirProposal", "Their proposal"), SwingConstants.CENTER);
        proposalTitle.setFont(FontLibrary.getScaledFont("normal-bold-small"));
        side.add(proposalTitle, "growx");
        JScrollPane proposed = paperScroll(proposal, Math.max(90, width - 18), proposalHeight);
        frameSection(proposed);
        side.add(proposed, "growx, wmin 0");
        return side;
    }

    private static void stylePaperButton(JButton button) {
        // Use a standard local UI, not the global wooden button painter.
        button.setUI(new BasicButtonUI());
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setBorderPainted(true);
        button.setForeground(ink());
        button.setMargin(new Insets(3, 8, 3, 8));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ruleColor()),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)));
        button.setRolloverEnabled(true);
        Runnable update = () -> button.setBackground(!button.isEnabled() ? negotiationColor("disabled", 0xead8b9)
                : button.getModel().isPressed() ? negotiationColor("pressed", 0xc58b63)
                : button.getModel().isRollover() ? negotiationColor("hover", 0xd8a17c) : negotiationColor("button", 0xe4c28a));
        button.getModel().addChangeListener(e -> update.run());
        update.run();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void stylePaperCombo(JComboBox combo) {
        ListCellRenderer original = combo.getRenderer();
        combo.setUI(new BasicComboBoxUI());
        combo.setForeground(ink());
        combo.setBackground(negotiationColor("field", 0xffefd0));
        combo.setBorder(BorderFactory.createLineBorder(ruleColor()));
        if (original != null) {
            combo.setRenderer((list, value, index, selected, focused) -> {
                Component cell = original.getListCellRendererComponent(list, value, index, selected, focused);
                cell.setForeground(ink());
                cell.setBackground(selected ? negotiationColor("hover", 0xd8a17c) : negotiationColor("field", 0xffefd0));
                if (cell instanceof JComponent) ((JComponent)cell).setOpaque(true);
                return cell;
            });
        }
    }

    private static void stylePaperComponents(Component component) {
        if (component instanceof JButton) {
            stylePaperButton((JButton)component);
            return;
        }
        if (component instanceof JComboBox) {
            stylePaperCombo((JComboBox<?>)component);
            return;
        }
        if (component instanceof JSpinner) {
            JSpinner spinner = (JSpinner)component;
            spinner.setUI(new BasicSpinnerUI());
            spinner.setBorder(BorderFactory.createLineBorder(ruleColor()));
            if (spinner.getEditor() instanceof JSpinner.DefaultEditor) {
                JFormattedTextField field = ((JSpinner.DefaultEditor)spinner.getEditor()).getTextField();
                field.setUI(new BasicFormattedTextFieldUI());
                field.setBackground(negotiationColor("field", 0xffefd0));
                field.setForeground(ink());
                field.setCaretColor(ink());
                field.setSelectionColor(negotiationColor("hover", 0xd8a17c));
                field.setSelectedTextColor(ink());
                field.setOpaque(true);
            }
            return;
        }
        if (component instanceof JLabel || component instanceof JTextArea) {
            component.setForeground(ink());
        }
        if (component instanceof JPanel) {
            ((JPanel)component).setOpaque(false);
        }
        if (component instanceof JScrollPane) {
            JScrollPane scroll = (JScrollPane)component;
            Component view = scroll.getViewport().getView();
            if (view != null) stylePaperComponents(view);
            return;
        }
        if (component instanceof Container) {
            for (Component child : ((Container)component).getComponents()) {
                stylePaperComponents(child);
            }
        }
    }

    private static void styleDialogFooter(Component component) {
        // Retain ChoiceItem actions, keyboard bindings and response handling.
        if ("OptionPane.buttonArea".equals(component.getName())) {
            stylePaperComponents(component);
        } else if (component instanceof Container) {
            for (Component child : ((Container)component).getComponents()) {
                styleDialogFooter(child);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DiplomaticTrade getResponse() {
        Object value = getValue();
        TradeStatus s = (value == null) ? TradeStatus.REJECT_TRADE
                : (value == this.accept) ? TradeStatus.ACCEPT_TRADE
                : (value == this.send) ? TradeStatus.PROPOSE_TRADE
                : TradeStatus.REJECT_TRADE;
        agreement.setStatus(s);
        return agreement;
    }

    /**
     * Gets a list of all possible storable goods (one cargo load).
     * Note that these goods are fictional.  They are the goods that
     * *might* be in the other player's store.  Therefore they have a
     * bogus location (i.e. not the actual goods container).
     *
     * @return A list of storable {@code Goods}.
     */
    private List<Goods> getAnyGoods() {
        final Game game = getGame();
        final Specification spec = getSpecification();
        return transform(spec.getStorableGoodsTypeList(), alwaysTrue(),
                gt -> new Goods(game, null, gt, GoodsContainer.CARGO_SIZE));
    }

    /**
     * Get a list of units to offer that are associated with a given unit.
     *
     * @param unit The {@code Unit} that is trading.
     * @return A list of {@code Unit}s.
     */
    private List<Unit> getUnitUnitList(Unit unit) {
        List<Unit> ul = new ArrayList<>();
        if (unit != null) {
            if (unit.isCarrier()) {
                ul.addAll(unit.getUnitList());
            } else if (unit.isOnCarrier()) {
                ul.addAll(unit.getCarrier().getUnitList());
            } else {
                ul.add(unit);
            }
        }
        return ul;
    }

    /**
     * Update the entire dialog.
     *
     * @param changed If true, the agreement has changed, and the accept button
     *     needs to be disabled
     */
    private void updateDialog(boolean changed) {
        if (this.goldOfferPanel != null) {
            this.goldOfferPanel.update(agreement);
        }
        if (this.stancePanel != null) {
            this.stancePanel.update(agreement);
        }
        if (this.colonyOfferPanel != null) {
            this.colonyOfferPanel.update(agreement);
        }
        if (this.colonyDemandPanel != null) {
            this.colonyDemandPanel.update(agreement);
        }
        if (this.goodsOfferPanel != null) {
            this.goodsOfferPanel.update(agreement);
        }
        if (this.goodsDemandPanel != null) {
            this.goodsDemandPanel.update(agreement);
        }
        if (this.inciteOfferPanel != null) {
            this.inciteOfferPanel.update(agreement);
        }
        if (this.inciteDemandPanel != null) {
            this.inciteDemandPanel.update(agreement);
        }
        if (this.unitOfferPanel != null) {
            this.unitOfferPanel.update(agreement);
        }
        if (this.unitDemandPanel != null) {
            this.unitDemandPanel.update(agreement);
        }
        for (ToggleTradeItemPanel p : new ToggleTradeItemPanel[] {
                this.mapOfferPanel, this.mapDemandPanel, this.tradeAgreementPanel }) {
            if (p != null) p.update(agreement);
        }

        if (changed && this.accept != null) {
            this.accept.setEnabled(false);
        }
        updateSummary();
    }

    /**
     * Gets a trade item button for a given item.
     *
     * @param item The {@code TradeItem} to make a button for.
     * @param saleDir Boolean to indicate the EU price for sale (T) or buy (F)
     * @return A new {@code JButton} for the item.
     */
    private JButton getTradeItemButton(TradeItem item, boolean saleDir) {
        
        Market market = getMyPlayer().getMarket();
        JButton button = new JButton(new RemoveAction(item));
        
        // Checks if the items are goods
        if (item.getGoods() != null) {
            int buyPriceTotal = market.getBidPrice(item.getGoods().getType(), item.getGoods().getAmount());
            int salePriceTotal = market.getSalePrice(item.getGoods().getType(), item.getGoods().getAmount());
            
            // Depending on saleDir, creates a button for goods w/ EU buy or sale price
            if (saleDir) {
                button.setText(Messages.message(item.getLabel()) + " " +
                        Messages.message(StringTemplate
                                .template("negotiationDialog.euSalePrice")
                                .addAmount("%priceTotal%", salePriceTotal)));
            } else {
                button.setText(Messages.message(item.getLabel()) + " " +
                        Messages.message(StringTemplate
                                .template("negotiationDialog.euBuyPrice")
                                .addAmount("%priceTotal%", buyPriceTotal)));
            }
        } else {
            // If not goods, follow protocol
            button.setText(Messages.message(item.getLabel()));
        }
        
        button.setMargin(Utility.EMPTY_MARGIN);
        button.setOpaque(false);
        button.setForeground(Utility.getLinkColor());
        button.setBorder(Utility.blankBorder(0, 0, 0, 0));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    /**
     * Update the text summary of the proposed transaction.
     */
    private void updateSummary() {
        final Player player = getMyPlayer();

        offerSummary.removeAll();
        demandSummary.removeAll();
        stanceSummary.removeAll();

        for (TradeItem item : agreement.getItemsGivenBy(player)) {
            addProposalItem(item, true, offerSummary);
        }
        for (TradeItem item : agreement.getItemsGivenBy(otherPlayer)) {
            addProposalItem(item, false, demandSummary);
        }
        for (JPanel p : new JPanel[] { offerSummary, demandSummary, stanceSummary }) {
            if (p.getComponentCount() == 0 && p != stanceSummary) {
                JLabel empty = new JLabel("(" + Messages.message("none") + ")", SwingConstants.CENTER);
                empty.setForeground(ink());
                p.add(empty, "growx");
            }
            p.revalidate();
            p.repaint();
        }
    }


    private void addProposalItem(TradeItem item, boolean saleDir, JPanel side) {
        JButton button = getTradeItemButton(item, saleDir);
        stylePaperButton(button);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setToolTipText(Messages.message("remove"));
        // Stances and trade agreements are shared, not given by one side.
        JPanel target = (item instanceof StanceTradeItem
            || item instanceof TradeAgreementTradeItem) ? stanceSummary : side;
        target.add(button, "growx");
    }


    /**
     * Remove trade items of a given type.
     *
     * @param itemClass The class of {@code TradeItem} to remove.
     */
    public void removeTradeItems(Class<? extends TradeItem> itemClass) {
        this.agreement.removeType(itemClass);
        updateDialog(true);
    }

    /**
     * Adds a {@code ColonyTradeItem} to the list of TradeItems.
     *
     * @param source The sourced {@code Player}.
     * @param colony The {@code Colony} to add.
     */
    public void addColonyTradeItem(Player source, Colony colony) {
        final Player player = getMyPlayer();

        Player destination = (source == otherPlayer) ? player : otherPlayer;
        agreement.add(new ColonyTradeItem(getGame(), source, destination, colony));
        updateDialog(true);
    }

    /**
     * Adds a {@code GoldTradeItem} to the list of TradeItems.
     *
     * @param source The source {@code Player}.
     * @param amount The amount of gold.
     */
    public void addGoldTradeItem(Player source, int amount) {
        final Player player = getMyPlayer();

        Player destination = (source == otherPlayer) ? player : otherPlayer;
        agreement.add(new GoldTradeItem(getGame(), source, destination, amount));
        updateDialog(true);
    }

    /**
     * Adds a {@code GoodsTradeItem} to the list of TradeItems.
     *
     * @param source The source {@code Player}.
     * @param goods The {@code Goods} to add.
     */
    public void addGoodsTradeItem(Player source, Goods goods) {
        final Player player = getMyPlayer();

        Player destination = (source == otherPlayer) ? player : otherPlayer;
        agreement.add(new GoodsTradeItem(getGame(), source, destination, goods));
        updateDialog(true);
    }

    /**
     * Add an {@code InciteTradeItem} to the list of trade items.
     *
     * @param source The source {@code Player}.
     * @param victim The {@code Player} to be attacked.
     */
    public void addInciteTradeItem(Player source, Player victim) {
        final Player player = getMyPlayer();

        Player destination = (source == otherPlayer) ? player : otherPlayer;
        agreement.add(new InciteTradeItem(getGame(), source, destination, victim));
        updateDialog(true);
    }

    /**
     * Trade a stance change between the players.
     *
     * @param stance The {@code Stance} to trade.
     */
    public void addStanceTradeItem(Stance stance) {
        final Player player = getMyPlayer();

        agreement.add(new StanceTradeItem(getGame(), otherPlayer, player, stance));
        updateDialog(true);
    }

    /**
     * Adds a {@code UnitTradeItem} to the list of TradeItems.
     *
     * @param source The source {@code Player}.
     * @param unit The {@code Unit} to add.
     */
    public void addUnitTradeItem(Player source, Unit unit) {
        final Player player = getMyPlayer();

        Player destination = (source == otherPlayer) ? player : otherPlayer;
        agreement.add(new UnitTradeItem(getGame(), source, destination, unit));
        updateDialog(true);
    }


    // Override Component

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeNotify() {
        super.removeNotify();

        removeAll();

        this.stancePanel = null;
        this.goldOfferPanel = this.goldDemandPanel = null;
        this.colonyOfferPanel = this.colonyDemandPanel = null;
        this.goodsOfferPanel = this.goodsDemandPanel = null;
        this.inciteOfferPanel = this.inciteDemandPanel = null;
        this.unitOfferPanel = this.unitDemandPanel = null;
        this.mapOfferPanel = this.mapDemandPanel = this.tradeAgreementPanel = null;
        this.offerSummary = this.demandSummary = this.stanceSummary = null;
        this.demand = this.offer = null;
    }
}
