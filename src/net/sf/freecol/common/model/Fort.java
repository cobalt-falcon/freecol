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

package net.sf.freecol.common.model;

import java.util.ArrayList;
import java.util.List;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * A fort: a European settlement without people, built by a pioneer to
 * hold land and to defend it.
 *
 * A small fort (level 1) holds its own tile; a large fort (level 2)
 * also the tiles around it.  The land is held like the land of a
 * colony: others can not claim it or settle on it.  Units on the fort
 * tile defend with the fort's bonus, and ships may dock there.
 *
 * A fort never decays.  Players at peace or in alliance can not enter
 * it; at war, a military unit takes an empty fort by moving in.  A
 * military unit of the owner can destroy it.  The look follows the
 * culture of the founder, and of whoever upgrades it to a large fort.
 */
public final class Fort extends Settlement {

    public static final String TAG = "fort";

    /** The tile improvement types that build and upgrade a fort. */
    public static final String BUILD_IMPROVEMENT = "model.improvement.fort";
    public static final String UPGRADE_IMPROVEMENT = "model.improvement.fortUpgrade";

    /** The levels. */
    public static final int SMALL = 1, LARGE = 2;

    /** The level: SMALL or LARGE. */
    private int level = SMALL;

    /** The culture the fort looks like (resource key, e.g. "dutch"). */
    private String style = null;


    /**
     * Create a new fort.
     *
     * @param game The enclosing {@code Game}.
     * @param owner The owning {@code Player}.
     * @param name The fort name.
     * @param tile The containing {@code Tile}.
     */
    public Fort(Game game, Player owner, String name, Tile tile) {
        super(game, owner, name, tile);
        this.style = owner.getCultureResourceKey();
    }

    /**
     * Create a new fort with the given identifier.  The object should
     * be initialized later.
     *
     * @param game The enclosing {@code Game}.
     * @param id The object identifier.
     */
    public Fort(Game game, String id) {
        super(game, id);
    }


    /** @return The level, {@link #SMALL} or {@link #LARGE}. */
    public int getLevel() {
        return level;
    }

    /** @param level The new level. */
    public void setLevel(int level) {
        this.level = (level >= LARGE) ? LARGE : SMALL;
    }

    /** @return True if this is a large fort. */
    public boolean isLarge() {
        return level >= LARGE;
    }

    /** @return The culture this fort looks like. */
    public String getStyle() {
        return (style == null) ? getOwner().getCultureResourceKey() : style;
    }

    /** @param style The culture this fort looks like. */
    public void setStyle(String style) {
        this.style = style;
    }

    /**
     * Upgrade to a large fort.  The look follows the culture of the
     * player who upgrades it.
     */
    public void upgrade() {
        setLevel(LARGE);
        setStyle(getOwner().getCultureResourceKey());
    }

    /**
     * The wall key of the settlement images: a stockade for a small
     * fort, a fort wall for a large one.
     *
     * @return The defence key.
     */
    public String getWallKey() {
        return (isLarge()) ? "fort" : "stockade";
    }

    /**
     * The message key of the kind of fort.
     *
     * @return "model.fort.small.name" or "model.fort.large.name".
     */
    public String getLevelNameKey() {
        return "model.fort." + ((isLarge()) ? "large" : "small") + ".name";
    }

    /**
     * Can a player build a fort on a tile?  Settleable land without a
     * settlement on or next to it, held by nobody, by the player, by a
     * European without a settlement, or by natives (who must be paid
     * or robbed first).
     *
     * @param player The building {@code Player}.
     * @param tile The {@code Tile} to build on.
     * @return True if a fort may be built there.
     */
    public static boolean canBuildAt(Player player, Tile tile) {
        if (player == null || tile == null || !player.isEuropean()
            || !tile.isLand() || !tile.getType().canSettle()
            || tile.hasSettlement() || tile.hasLostCityRumour()) {
            return false;
        }
        for (Tile t : tile.getSurroundingTiles(1, 1)) {
            if (t.hasSettlement()) return false;
        }
        // Loose land of another European only at war: claim it first
        // ("Claim land"), which at peace means declaring war.
        return player.owns(tile)
            || (player.looseLandReason(tile) == Player.NoClaimReason.NONE
                && player.getLandPrice(tile) >= 0);
    }

    /**
     * Can a player upgrade the fort on a tile?
     *
     * @param player The upgrading {@code Player}.
     * @param tile The {@code Tile} of the fort.
     * @return True if there is a small fort of the player there.
     */
    public static boolean canUpgradeAt(Player player, Tile tile) {
        Settlement s = (tile == null) ? null : tile.getSettlement();
        return s instanceof Fort && player != null && player.owns(s)
            && !((Fort)s).isLarge();
    }


    /**
     * Is a tile improvement type the building or upgrading of a fort?
     *
     * @param type The {@code TileImprovementType} to check.
     * @return True for the fort improvements.
     */
    public static boolean isFortImprovement(TileImprovementType type) {
        return type != null && (BUILD_IMPROVEMENT.equals(type.getId())
            || UPGRADE_IMPROVEMENT.equals(type.getId()));
    }

    /**
     * May a unit start a fort improvement where it stands?  The player
     * must be allowed to build or upgrade there, and the pioneer must
     * carry the tools the work uses.
     *
     * @param unit The pioneer.
     * @param type The fort {@code TileImprovementType}.
     * @return True if the unit may start the work.
     */
    public static boolean canWork(Unit unit, TileImprovementType type) {
        if (unit == null || !unit.hasTile() || !isFortImprovement(type)) {
            return false;
        }
        final Tile tile = unit.getTile();
        final Player player = unit.getOwner();
        if (unit.getRoleCount() < type.getExpendedAmount()) return false;
        return (BUILD_IMPROVEMENT.equals(type.getId()))
            ? canBuildAt(player, tile)
            : canUpgradeAt(player, tile);
    }


    // Override Settlement

    /**
     * {@inheritDoc}
     */
    @Override
    public int getRadius() {
        return (isLarge()) ? 1 : 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getLineOfSight() {
        return (isLarge()) ? 3 : 2;
    }

    /**
     * The defence bonus: that of the settlement type, and that of a
     * stockade (small fort) or a fort (large fort) as built in a colony.
     *
     * @return The defence modifiers.
     */
    @Override
    public List<Modifier> getDefenceModifiers() {
        List<Modifier> result = new ArrayList<>(super.getDefenceModifiers());
        BuildingType wall = getSpecification().getBuildingType((isLarge())
            ? "model.building.fort" : "model.building.stockade");
        if (wall != null) {
            wall.getModifiers(Modifier.DEFENCE).forEach(result::add);
        }
        // Supplied over the road from a colony.
        if (isLinkedToColonyOf(getOwner())) {
            result.add(new Modifier(Modifier.DEFENCE, RoadNetwork.FORT_SUPPLY,
                Modifier.ModifierType.PERCENTAGE,
                Specification.ROAD_LINK_SOURCE,
                Modifier.GENERAL_COMBAT_INDEX));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Unit getDefendingUnit(Unit attacker) {
        // The units on the tile defend; the fort itself has nobody.
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getDefenceRatio() {
        return (getTile() == null) ? 0.0
            : getTile().getUnitList().stream()
                .filter(Unit::isDefensiveUnit).count();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isBadlyDefended() {
        return getTile() == null
            || getTile().getUnitList().stream().noneMatch(Unit::isDefensiveUnit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RandomRange getPlunderRange(Unit attacker) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getSonsOfLiberty() {
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getUpkeep() {
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getTotalProductionOf(GoodsType goodsType) {
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasContacted(Player player) {
        return player != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getAlarmLevelLabel(Player player) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int calculateSettlementValue(int value, Unit unit) {
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StringTemplate getLocationLabelFor(Player player) {
        return getLocationLabel();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Colony getColony() {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IndianSettlement getIndianSettlement() {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canAdd(Locatable locatable) {
        return false; // Units stay on the tile; the fort holds nothing.
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public NoAddReason getNoAddReason(Locatable locatable) {
        return NoAddReason.WRONG_TYPE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidateCache() {
        // Nothing cached.
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getGoodsCapacity() {
        return 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toShortString() {
        return getName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Location up() {
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        Fort o = copyInCast(other, Fort.class);
        if (o == null || !super.copyIn(o)) return false;
        this.level = o.getLevel();
        this.style = o.style;
        return true;
    }


    // Serialization

    private static final String LEVEL_TAG = "level";
    private static final String NAME_TAG = "name";
    private static final String STYLE_TAG = "style";


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        // Settlement leaves the name to the subclass; a fort's is public.
        xw.writeAttribute(NAME_TAG, getName());

        xw.writeAttribute(LEVEL_TAG, level);

        if (style != null) xw.writeAttribute(STYLE_TAG, style);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        setLevel(xr.getAttribute(LEVEL_TAG, SMALL));

        style = xr.getAttribute(STYLE_TAG, (String)null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getXMLTagName() { return TAG; }
}
