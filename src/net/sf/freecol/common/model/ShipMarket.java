package net.sf.freecol.common.model;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Shared quotes and availability; server transactions remain authoritative. */
public final class ShipMarket {
    private ShipMarket() {}
    public static boolean available(Colony colony) {
        return colony != null && colony.getBuildings().stream().anyMatch(b ->
            b.hasAbility(Ability.TRADE_SHIPS) && b.getType().isAvailableTo(colony.getOwner()));
    }
    public static List<UnitType> ships(Player player) {
        UnitType preferred = player.getNation().getPreferredShip();
        return player.getSpecification().getUnitTypeList().stream()
            .filter(t -> t.isNaval() && t.isAvailableTo(player) && buyPrice(player,t) > 0)
            .sorted(Comparator.comparingInt((UnitType t) -> preferred != null && t.getId().equals(preferred.getId()) ? 0 : 1)
                .thenComparingInt(t -> buyPrice(player,t)).thenComparing(UnitType::getId))
            .collect(Collectors.toList());
    }
    public static int buyPrice(Player player, UnitType type) {
        return player.getEurope() == null ? type.getPrice() : player.getEurope().getUnitPrice(type);
    }
    public static int sellPrice(Unit ship) {
        int base = ship.getType().getPrice();
        if (base <= 0) return 0;
        return (int)Math.max(1L, (long)base * Math.max(0,ship.getHitPoints())
            / Math.max(1,ship.getType().getHitPoints()) / 2);
    }
}
