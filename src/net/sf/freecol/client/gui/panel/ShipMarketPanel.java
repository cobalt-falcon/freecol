package net.sf.freecol.client.gui.panel;

import java.awt.Dimension;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.*;
import net.sf.freecol.common.model.StringTemplate;

/** Local ship trade at a permanent harbour; the server validates every transaction. */
public final class ShipMarketPanel extends FreeColPanel {
    private final Colony colony;
    public ShipMarketPanel(FreeColClient client, Colony colony) {
        super(client,null,new MigLayout("wrap 1, fill, insets 16","[grow,fill]","[][grow][]"));
        this.colony = colony;
        update();
    }
    public void update() {
        removeAll();
        add(Utility.localizedHeader("shipMarket.title","header-plain-large"));
        MigPanel rows = new MigPanel(new MigLayout("wrap 2, fillx","[grow,fill][]"));
        Player player = getMyPlayer();
        boolean enabled = colony.getOwner() == player && ShipMarket.available(colony)
            && colony.isConnectedPort() && getFreeColClient().currentPlayerIsMyPlayer();
        if (!colony.isConnectedPort()) rows.add(Utility.localizedLabel("shipMarket.needsSea"),"span");
        rows.add(new JLabel(Messages.message(StringTemplate.template("goldAmount").addAmount("%amount%",player.getGold()))),"span");
        for (UnitType type : ShipMarket.ships(player)) {
            int price = ShipMarket.buyPrice(player,type);
            rows.add(Utility.localizedLabel(type));
            JButton buy = new JButton(Messages.message(StringTemplate.template("shipMarket.buy").addAmount("%gold%",price)));
            buy.setName("shipMarket.buy."+type.getSuffix());
            buy.setEnabled(enabled && player.checkGold(price));
            buy.addActionListener(e -> { igc().tradeShip(colony,type,null); update(); });
            rows.add(buy);
        }
        rows.add(Utility.localizedLabel("shipMarket.sellHeading"),"span, gaptop 12");
        for (Unit ship : colony.getTile().getUnitList()) {
            if (ship.getOwner() != player || !ship.isNaval()) continue;
            rows.add(new JLabel(Messages.message(ship.getLabel(Unit.UnitLabelType.NATIONAL))));
            JButton sell = new JButton(Messages.message(StringTemplate.template("shipMarket.sell")
                .addAmount("%gold%",ShipMarket.sellPrice(ship))));
            sell.setName("shipMarket.sell."+ship.getId());
            sell.setEnabled(enabled && ship.getUnitCount()==0 && !ship.hasGoodsCargo() && ShipMarket.sellPrice(ship)>0);
            sell.addActionListener(e -> { igc().tradeShip(colony,null,ship); update(); });
            rows.add(sell);
        }
        JScrollPane scroll = new JScrollPane(rows);
        scroll.setPreferredSize(new Dimension(560,380));
        add(scroll,"grow"); add(okButton,"alignx right");
        setSize(getPreferredSize()); revalidate(); repaint();
    }
}
