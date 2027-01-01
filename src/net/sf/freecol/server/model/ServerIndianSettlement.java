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

package net.sf.freecol.server.model;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.logging.Logger;

import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Goods;
import net.sf.freecol.common.model.GoodsContainer;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.ModelMessage;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.Tension;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.UnitType;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ChangeSet.See;
import static net.sf.freecol.common.util.CollectionUtils.*;
import net.sf.freecol.common.util.LogBuilder;
import static net.sf.freecol.common.util.RandomUtils.*;



/**
 * The server version of an Indian Settlement.
 */
public class ServerIndianSettlement extends IndianSettlement
    implements TurnTaker {

    private static final Logger logger = Logger.getLogger(ServerIndianSettlement.class.getName());

    /** Does who plays them know that there is no room?  Not saved. */
    private boolean toldFull = false;

    /**
     * Trivial constructor for Game.newInstance.
     *
     * @param game The {@code Game} in which this object belong.
     * @param id The object identifier.
     */
    public ServerIndianSettlement(Game game, String id) {
        super(game, id);
    }

    /**
     * Creates a new ServerIndianSettlement.
     *
     * @param game The {@code Game} in which this object belong.
     * @param owner The {@code Player} owning this settlement.
     * @param name The name for this settlement.
     * @param tile The location of the {@code IndianSettlement}.
     * @param isCapital True if settlement is tribe's capital
     * @param learnableSkill The skill that can be learned by
     *     Europeans at this settlement.
     * @param missionary The missionary in this settlement (or null).
     */
    public ServerIndianSettlement(Game game, Player owner, String name,
                                  Tile tile, boolean isCapital,
                                  UnitType learnableSkill,
                                  Unit missionary) {
        super(game, owner, name, tile);

        setGoodsContainer(new GoodsContainer(game, this));
        this.learnableSkill = learnableSkill;
        setCapital(isCapital);
        this.missionary = missionary;

        convertProgress = 0;
        updateWantedGoods();
    }

    /**
     * Creates a new ServerIndianSettlement from a template.
     *
     * @param game The {@code Game} in which this object belong.
     * @param owner The {@code Player} owning this settlement.
     * @param tile The location of the {@code IndianSettlement}.
     * @param template The template {@code IndianSettlement} to copy.
     */
    public ServerIndianSettlement(Game game, Player owner, Tile tile,
                                  IndianSettlement template) {
        this(game, owner, tile, template, null);
    }

    /** Copy a settlement with the source-to-target ownership map. */
    public ServerIndianSettlement(Game game, Player owner, Tile tile,
                                  IndianSettlement template,
                                  java.util.Map<Player, Player> owners) {
        super(game, owner, template.getName(), tile);

        setLearnableSkill(template.getLearnableSkill());
        setCapital(template.isCapital());
        if (template.hasSettlementSize()) setSettlementSize(template.getSettlementSize());
        // FIXME: the template settlement might have additional owned units
        for (Unit unit: template.getUnitList()) {
            Unit newUnit = new ServerUnit(game, this, owner,
                                          unit);//-vis: safe, not on map yet
            add(newUnit);
            newUnit.setHomeIndianSettlement(this);
            addOwnedUnit(newUnit);
        }
        Unit missionary = template.getMissionary();
        if (missionary != null) {
            this.missionary = owners == null ? new ServerUnit(game, null, missionary)
                : new ServerUnit(game, null, owners.get(missionary.getOwner()), missionary);
            this.missionary.setLocationNoUpdate(this);//-vis: safe not on map
        }
        setConvertProgress(template.getConvertProgress());
        setLastTribute(template.getLastTribute());
        setGoodsContainer(new GoodsContainer(game, this));
        final Specification spec = getSpecification();
        for (Goods goods : template.getCompactGoodsList()) {
            GoodsType type = spec.getGoodsType(goods.getType().getId());
            addGoods(type, goods.getAmount());
        }
        setWantedGoods(template.getWantedGoods());
    }


    /**
     * Starts a new turn for a player.
     *
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csStartTurn(Random random, ChangeSet cs) {
        final Unit missionary = getMissionary();
        if (missionary == null) return;

        // Check for braves converted by missionaries
        final float rate = getConvertRate();
        final float convert = getConvertProgress() + rate;
        logger.finest("Conversion at " + getName() + " " + convert
            + " = " + getConvertProgress() + " + " + rate);
        ServerColony colony = (ServerColony)getConvertDestination();
        if (convert < (float)getConvertThreshold()
            || !canSpareConvert()
            || colony == null) {
            setConvertProgress((int)Math.floor(convert));
        } else {
            setConvertProgress(0);
            // FIXME: fix native AI to put the units just hanging
            // around (as distinct to those with DefendSettlement
            // missions) into the settlement so we can ignore the
            // tile-residents.
            ServerUnit brave = (ServerUnit)getRandomMember(logger, "Convert",
                getAllUnitsList(), random);
            colony.csAddConvert(brave, cs);
        }
    }

    /**
     * Add a standard number of units to this settlement and tile.  If
     * a pseudo-random number source is provided use it to pick a
     * random number of units within the ranges provided by the
     * settlement type, otherwise use the average.
     *
     * @param random An optional pseudo-random number source.
     */
    public void addUnits(Random random) {
        int low = getMinimumPopulation();
        int high = getMaximumPopulation();
        int count = (random == null) ? (high + low) / 2
            : randomInt(logger, "Units at " + getName(), random, high - low + 1)
                + low;
        addUnits(count);
    }

    /**
     * Add a given number of units to the settlement.
     *
     * @param count The number of units to add.
     */
    public void addUnits(int count) {
        final Specification spec = getSpecification();
        final Game game = getGame();
        final UnitType brave = spec.getDefaultUnitType(getOwner());

        for (int i = 0; i < count; i++) {
            Unit unit = new ServerUnit(game, this, getOwner(), brave,
                                       brave.getDefaultRole());
            unit.changeHomeIndianSettlement(this);
            unit.setLocation(this);
        }
    }

    /**
     * Convenience function to remove an amount of goods.
     *
     * @param type The {@code GoodsType} to remove.
     * @param amount The amount of goods to remove.
     */
    private void consumeGoods(GoodsType type, int amount) {
        if (getGoodsCount(type) > 0) {
            amount = Math.min(amount, getGoodsCount(type));
            removeGoods(type, amount);
        }
    }

    /**
     * Sets alarm towards the given player.
     *
     * -til: Might change tile appearance through most hated state
     *
     * @param player The {@code Player} to set the alarm level for.
     * @param newAlarm The new alarm value.
     */
    @Override
    public void setAlarm(Player player, Tension newAlarm) {
        if (player != null && player != owner) {
            super.setAlarm(player, newAlarm);
            updateMostHated();
        }
    }

    /**
     * Removes all alarm towards the given player.  Used the a player leaves
     * the game.
     *
     * -til: Might change tile appearance through most hated state
     *
     * @param player The {@code Player} to remove the alarm for.
     */
    public void removeAlarm(Player player) {
        if (player != null) {
            alarm.remove(player);
            setAnnoyance(player, null);
            updateMostHated();
        }
    }

    /**
     * Updates the most hated nation of this settlement.
     * Needs to be public so it can be set by backwards compatibility code
     * in FreeColServer.loadGame.
     *
     * -til: This might change the tile appearance.
     *
     * @return True if the most hated nation changed.
     */
    private boolean updateMostHated() {
        final Player old = this.mostHated;
        this.mostHated = findMostHated();
        return this.mostHated != old;
    }

    private Player findMostHated() {
        final Predicate<Player> hatedPred = p -> {
            Tension alarm = getAlarm(p);
            return alarm != null && alarm.getLevel() != Tension.Level.HAPPY;
        };
        final Comparator<Player> mostHatedComp
            = Comparator.comparingInt(p -> getAlarm(p).getValue());
        return maximize(getGame().getLiveEuropeanPlayers(),
                        hatedPred, mostHatedComp);
    }

    /**
     * What a player is told at first contact.
     *
     * @param player The {@code Player}.
     */
    @Override
    protected void initializeAlarm(Player player) {
        if (NativeRelations.applies(getOwner(), player)) {
            setAlarm(player, new Tension(Tension.fromAttitude(
                        NativeRelations.getAttitude(this, player))));
        } else {
            super.initializeAlarm(player);
        }
    }

    /**
     * Set the alarm towards a European player to what it has become, see
     * {@link NativeRelations}.
     *
     * +til: Handles tile visibility changes.
     *
     * @param player The {@code Player}.
     * @param value The new value.
     * @param cs A {@code ChangeSet} to update.
     */
    void csSetAlarm(Player player, int value, ChangeSet cs) {
        Tension alarm = getAlarm(player);
        if (alarm == null) {
            super.setAlarm(player, alarm = new Tension(Tension.TENSION_MIN));
            // Who plays them knows what they think of everybody
            if (NativePlay.isPlayed(getOwner())) cs.add(See.only(getOwner()), this);
        }
        final int old = alarm.getValue();
        if (old == value) return;
        final Tension.Level level = alarm.getLevel();
        alarm.setValue(value);
        final Player hated = findMostHated();
        if (level == alarm.getLevel() && hated == this.mostHated) return;
        // It will show: who does not see it keeps what it was
        alarm.setValue(old);
        final Tile copied = getTile().getTileToCache();
        alarm.setValue(value);
        this.mostHated = hated;//-til
        getTile().cacheUnseen(copied);//+til
        cs.add(See.perhaps(), this);
    }

    /**
     * Change the alarm level of this settlement by a given amount.
     *
     * -til: Might change tile appearance through most hated state
     *
     * @param player The {@code Player} the alarm level changes wrt.
     * @param amount The amount to change the alarm by.
     * @return True if the {@code Tension.Level} of the
     *     settlement alarm changes as a result of this change.
     */
    private boolean changeAlarm(Player player, int amount) {
        Tension alarm = getAlarm(player);
        if (alarm == null) {
            initializeAlarm(player);
            alarm = getAlarm(player);
        }
        Tension.Level oldLevel = alarm.getLevel();
        alarm.modify(amount);
        boolean change = updateMostHated();
        return change || oldLevel != alarm.getLevel();
    }

    /**
     * Modifies the alarm level towards another native player.  For
     * Europeans see {@link NativeRelations}.
     *
     * +til: Handles tile visibility changes.
     *
     * @param player The {@code Player} to modify alarm for.
     * @param add The amount to add to the current alarm level.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the alarm changed and the tile added.
     */
    boolean csModifyAlarm(Player player, int add, ChangeSet cs) {
        if (add > 0) {
            add = add * NativeCharacter.of(getOwner()).getAngerPercent() / 100;
        }
        Tile copied = getTile().getTileToCache();
        boolean change = changeAlarm(player, add);//-til
        if (change) {
            getTile().cacheUnseen(copied);//+til
            cs.add(See.perhaps(), this);
        }
        return change;
    }

    /**
     * Changes the missionary for this settlement and updates other players.
     *
     * +vis: Handles the visibility implications.
     * +til: Handles the tile appearance change.
     *
     * @param missionary The new missionary for this settlement.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csChangeMissionary(Unit missionary, ChangeSet cs) {
        final Unit old = getMissionary();
        if (missionary == old) return;

        final Tile tile = getTile();
        final Player newOwner = (missionary == null) ? null
            : missionary.getOwner();
        tile.cacheUnseen(newOwner);//+til

        if (old != null) {
            final Player oldOwner = old.getOwner(); 
            setMissionary(null);//-vis(oldOwner),-til
            tile.updateIndianSettlement(oldOwner);
            ((ServerUnit)old).csRemove(See.only(oldOwner),
                null, cs);//-vis(oldOwner)
            cs.add(See.only(oldOwner), tile);
            oldOwner.invalidateCanSeeTiles();//+vis(oldOwner)
        }

        if (missionary != null) {
            setMissionary(missionary);//-vis(newOwner)
            // Take the missionary off the map, and give it a fake
            // location at the settlement, bypassing the normal
            // validity checks.
            missionary.setLocation(null);//-vis(newOwner)
            missionary.setLocationNoUpdate(this);//-vis(newOwner),-til
            missionary.setMovesLeft(0);
            cs.add(See.only(newOwner), missionary);
            setConvertProgress(0);
            tile.updateIndianSettlement(newOwner);

            cs.add(See.only(newOwner),
                ((ServerPlayer)newOwner).collectNewTiles(getMissionaryVisibleTiles()));
            cs.add(See.perhaps().always(newOwner), tile);
            newOwner.invalidateCanSeeTiles();//+vis(newOwner)
        }
    }

    /**
     * Kills the missionary at this settlement.
     *
     * @param destroy If true, the settlement is destroyed, if false the
     *     missionary is denounced, if null do not generate a message.
     * @param cs A {@code ChangeSet} to update.
     */
    public void csKillMissionary(Boolean destroy, ChangeSet cs) {
        Unit missionary = getMissionary();
        if (missionary == null) return;
        csChangeMissionary(null, cs);
        
        // Inform the enemy of loss of mission
        Player missionaryOwner = missionary.getOwner();
        if (destroy != null) {
            if (destroy) {
                cs.addMessage(missionaryOwner,
                    new ModelMessage(ModelMessage.MessageType.UNIT_LOST,
                                     "model.indianSettlement.mission.destroyed",
                                     this)
                        .addStringTemplate("%settlement%",
                            getLocationLabelFor(missionaryOwner)));
            } else {
                cs.addMessage(missionaryOwner,
                    new ModelMessage(ModelMessage.MessageType.FOREIGN_DIPLOMACY,
                                     "model.indianSettlement.mission.denounced",
                                     this)
                        .addStringTemplate("%settlement%",
                            getLocationLabelFor(missionaryOwner)));
            }
        }
    }

    /**
     * Equip a unit for a specific role.
     *
     * @param unit The {@code Unit} to equip.
     * @param role The {@code Role} to equip for.
     * @param roleCount The role count.
     * @param random A pseudo-random number source.
     * @param cs A {@code ChangeSet} to update.
     * @return True if the equipping succeeds.
     */
    public boolean csEquipForRole(Unit unit, Role role, int roleCount,
                                  Random random, ChangeSet cs) {
        boolean ret = equipForRole(unit, role, roleCount);

        if (ret) {
            cs.add(See.only(getOwner()), getTile());
        }
        return ret;
    }

    // Implement TurnTaker

    /**
     * New turn for this native settlement.
     *
     * @param random A {@code Random} number source.
     * @param lb A {@code LogBuilder} to log to.
     * @param cs A {@code ChangeSet} to update.
     */
    @Override
    public void csNewTurn(Random random, LogBuilder lb, ChangeSet cs) {
        final Specification spec = getSpecification();
        final Player owner = getOwner();
        lb.add(this);

        // Who came home goes inside, to work
        final boolean played = NativePlay.isPlayed(owner);
        boolean came = played && NativePlay.goHome(this);
        for (Unit u : tile.getUnitList()) {
            if (!played && u.getHomeIndianSettlement() == this
                && !NativeLife.isMigrant(u)) {
                u.setLocation(this);//-vis,til: safe in settlement
                came = true;
            }
        }
        if (came) cs.add(See.perhaps(), tile);

        // Produce goods.
        resetWork();
        final int bred = getWork().getHorsesBred();
        List<GoodsType> goodsList = spec.getGoodsTypeList();
        for (GoodsType g : goodsList) {
            addGoods(g.getStoredAs(), getTotalProductionOf(g));
        }

        // Consume goods.
        for (GoodsType g : goodsList) {
            consumeGoods(g, getConsumptionOf(g));
        }

        // Now check the food situation
        int storedFood = getGoodsCount(spec.getPrimaryFoodType());
        if (storedFood <= 0 && getUnitCount() > 0) {
            /* 
             * BR#3354 - No, do not starve out the settlements without
             *           making a better solution.
             *            
             * 1. Make every tile type produce at least 2 food so that the land has to be
             *    taken/blockaded for starving to occur. We do want to be able to place
             *    settlements in desert areas and in the arctic.
             * 2. Starving should not be enabled for the classic ruleset.
             * 3. Make the natives attack en masse in order to break out of the besieged
             *    settlement (now they just die without attacking).
             * 4. Have an event telling that everyone starved to death (instead of just
             *    having the settlement disappear).
             * 5. Produce a settlement ruin that can be converted into a treasure train by
             *    moving into the tile.

            Unit victim = getRandomMember(logger, "Choose starver",
                                          getUnits(), random);
            ((ServerUnit)victim).csRemove(See.only(owner),
                this, cs);//-vis(owner)
            lb.add(" FAMINE");
            */
        }
        if (getUnitCount() <= 0) {
            if (!tile.isEmpty()) {
                tile.getFirstUnit().setLocation(this);//-vis,til: safe in settlement
            } else if (!NativeLife.callBack(this, cs)) {
                // Only force makes a settlement disappear: its people
                // are all gone.
                lb.add(" COLLAPSED, ");
                ((ServerPlayer)owner).csDisposeSettlement(this, cs);//+vis(owner)
                return;
            }
        }

        // Check for new resident.
        // Alcohol also contributes to create children.
        GoodsType foodType = spec.getPrimaryFoodType();
        GoodsType rumType = spec.getGoodsType("model.goods.rum");
        List<UnitType> unitTypes
            = spec.getUnitTypesWithAbility(Ability.BORN_IN_INDIAN_SETTLEMENT);
        if (!unitTypes.isEmpty()
            && (!played || NativeLife.hasRoom(this, 1))
            && (getGoodsCount(foodType) + 4 * getGoodsCount(rumType)
                > FOOD_PER_COLONIST + KEEP_RAW_MATERIAL)) {
            UnitType type = getRandomMember(logger, "Choose birth",
                                            unitTypes, random);
            Unit unit = new ServerUnit(getGame(), this, owner,
                                       type);//-vis: safe within settlement
            consumeGoods(rumType, FOOD_PER_COLONIST/4);
            // They stay to work, until they are sent out or leave to
            // live elsewhere, see NativeLife.
            addOwnedUnit(unit);
            unit.changeHomeIndianSettlement(this);
            lb.add(" new ", unit);
            consumeGoods(foodType, FOOD_PER_COLONIST);
        }

        // There is food, but no room: told once
        if (!played || NativeLife.hasRoom(this, 1)) {
            this.toldFull = false;
        } else if (!this.toldFull
            && getGoodsCount(foodType) > FOOD_PER_COLONIST + KEEP_RAW_MATERIAL) {
            this.toldFull = true;
            cs.addMessage(owner, new ModelMessage(
                    ModelMessage.MessageType.UNIT_ADDED,
                    "model.nativePlay.full", this)
                .addName("%settlement%", getName()));
        }

        // Breed horses
        if (bred > 0) {
            addGoods(spec.getGoodsType("model.goods.horses"), bred);
            consumeGoods(foodType, bred);
            lb.add(" bred ", bred, " horses");
        }

        getGoodsContainer().removeAbove(getWarehouseCapacity());
        updateWantedGoods();
        cs.add(See.only(owner), this);
        lb.add(", ");
    }
}
