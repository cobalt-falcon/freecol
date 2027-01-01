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

package net.sf.freecol.common.model;

import static net.sf.freecol.common.model.Constants.UNDEFINED;
import static net.sf.freecol.common.util.CollectionUtils.find;
import static net.sf.freecol.common.util.CollectionUtils.makeUnmodifiableList;
import static net.sf.freecol.common.util.CollectionUtils.matchKey;
import static net.sf.freecol.common.util.RandomUtils.randomInt;

import java.awt.Color;
import java.util.List;
import java.util.Random;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;


/**
 * Represents one of the nations present in the game.
 */
public class Nation extends FreeColSpecObjectType {

    public static final String TAG = "nation";

    /** The unknown enemy id. */
    public static final String UNKNOWN_NATION_ID = "model.nation.unknownEnemy";

    /** The last resort unknown nation color. */
    public static final Color UNKNOWN_NATION_COLOR = Color.BLACK;

    /**
     * A list of European nation names, where model.nation.X.name exists.
     * Used by getNonPlayerNation().
     */
    private static final List<String> EUROPEAN_NATIONS = makeUnmodifiableList(
        // Original Col1 nations
        "dutch", "english", "french", "spanish",
        // FreeCol's additions
        "danish", "portuguese", "swedish", "russian",
        // other European non-player nations
        "austrian", "german", "prussian", "turkish");


    /** The nation type, European, native, etc. */
    private NationType type;

    /** Can this nation be selected? */
    private boolean selectable;

    /** A sovereign state from the start, rather than a colony seeking independence. */
    private boolean independentAtStart;

    public boolean isIndependentAtStart() { return independentAtStart; }

    /** Absence of on-map forces does not automatically eliminate this state. */
    private boolean survivesWithoutMapUnits;

    public boolean survivesWithoutMapUnits() { return survivesWithoutMapUnits; }

    /**
     * An outlaw nation: at war with all Europeans it meets, for good, see
     * {@link Player#boundStance}.
     */
    private boolean alwaysAtWar;

    public boolean isAlwaysAtWar() { return alwaysAtWar; }

    /**
     * Trades with all comers whatever the stance, without a trade
     * agreement, see {@link Player#tradesDespiteWar}.
     */
    private boolean alwaysAllowedToTrade;

    public boolean isAlwaysAllowedToTrade() { return alwaysAllowedToTrade; }

    /** How likely a nation is to plunder a colony, unless set. */
    private static final int DEFAULT_PLUNDER_COLONIES = 10;

    /**
     * How often, in percent, an AI player of this nation plunders a
     * colony that falls, rather than take it over.
     */
    private int plunderColonies = DEFAULT_PLUNDER_COLONIES;

    /**
     * How likely is an AI player of this nation to plunder a fallen
     * colony and leave it to its owner?
     *
     * @return The chance in percent.
     */
    public int getPlunderColonies() { return plunderColonies; }

    /**
     * Set how likely this nation is to plunder a fallen colony.
     *
     * @param percent The chance in percent.
     */
    public void setPlunderColonies(int percent) {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException(
            "plunderColonies is not a percentage for " + getId());
        this.plunderColonies = percent;
    }

    /**
     * The food for a new colonist in the colonies of this nation, or
     * zero for what the unit type asks for.
     */
    private int birthFood = 0;

    /**
     * The food that a colony of this nation needs for a new colonist.
     *
     * @return The amount, or zero to follow the unit type.
     */
    public int getBirthFood() { return birthFood; }

    /** The identifiers of the unit types that are born, comma separated. */
    private String birthUnits = null;

    /**
     * Who joins a colony of this nation when there is food for one more?
     *
     * @return A list of {@code UnitType}s with equal chances, empty to
     *     follow the colony.
     */
    public java.util.List<UnitType> getBirthUnits() {
        final java.util.List<UnitType> ret = new java.util.ArrayList<>();
        if (birthUnits != null) {
            for (String id : birthUnits.split("[,;]")) {
                if (!id.isBlank()) ret.add(getSpecification().getUnitType(id.trim()));
            }
        }
        return ret;
    }

    private int startingGold;
    private UnitType preferredShip;

    public int getStartingGold() { return startingGold; }
    public UnitType getPreferredShip() { return preferredShip; }

    /** How the AI plays this nation, or null to follow the nation type. */
    private AIProfile aiProfile;

    /**
     * Get the AI personality of this nation.
     *
     * @return The {@code AIProfile}, or null if not configured.
     */
    public AIProfile getAIProfile() { return aiProfile; }

    /** The REF nation to oppose this nation. */
    private Nation refNation;

    /** The preferred starting latitude for this nation. */
    private int preferredLatitude = 0;

    /**
     * How the settlements of a native nation start: fewer, larger (some
     * medium, one or two large) or more, smaller ones (several small,
     * one or two medium).
     */
    public static final String FEWER_LARGER = "fewerLarger",
                               MORE_SMALLER = "moreSmaller";

    /**
     * The national character of a native nation.  Null for Europeans, or
     * in an older save until filled from the nation settings.
     */
    private NativeCharacter nativeCharacter = null;

    /** Whether this nation starts on the East coast by default. */
    private boolean startsOnEastCoast = true;

    /** The color of this nation. */
    private Color color;


    /**
     * Create a new nation.
     *
     * @param id The object identifier.
     * @param specification The {@code Specification} to refer to.
     */
    public Nation(String id, Specification specification) {
        super(id, specification);
    }


    /**
     * Is this the unknown enemy nation?
     *
     * @return True if this is the unknown enemy.
     */
    public final boolean isUnknownEnemy() {
        return UNKNOWN_NATION_ID.equals(getId());
    }

    /**
     * Get the nation type.
     *
     * @return The nation type.
     */
    public final NationType getType() {
        return type;
    }

    /**
     * Set the nation type.  Needed to when "no advantages" is selected.
     *
     * @param type The new {@code NationType}.
     */
    public final void setType(NationType type) {
        this.type = type;
    }

    /**
     * Is this nation selectable?
     *
     * @return True if the nation is selectable.
     */
    public final boolean isSelectable() {
        return selectable;
    }

    /**
     * Get the REF nation to oppose this nation.
     *
     * @return The REF {@code Nation}, or null if not applicable.
     */
    /** Cultural origin shared by colonial and royal rules profiles. */
    public final Nation getCulture() {
        Nation colonial = getRebelNation();
        return colonial == null ? this : colonial;
    }

    public final Nation getREFNation() {
        return refNation;
    }

    /**
     * Get the rebel nation to oppose this REF nation.
     *
     * @return The rebel {@code Nation}, or null if not applicable.
     */
    public final Nation getRebelNation() {
        return find(getSpecification().getEuropeanNations(),
                    matchKey(this, Nation::getREFNation));
    }

    /**
     * Get the preferred latitude of this nation.
     *
     * @return The preferred latitude.
     */
    public final int getPreferredLatitude() {
        return preferredLatitude;
    }

    /**
     * Does this nation start on the east coast by default?
     *
     * @return True if the nation starts on the east coast.
     */
    public final boolean getStartsOnEastCoast() {
        return startsOnEastCoast;
    }

    /**
     * Get the nation color.
     *
     * @return The color for this nation.
     */
    public Color getColor() {
        return color;
    }

    /**
     * Set the nation color.
     *
     * @param color The new nation color.
     */
    public void setColor(Color color) {
        this.color = color;
    }

    /**
     * Get a message key for the ruler of this nation.
     *
     * @return The name key for the ruler.
     */
    public final String getRulerNameKey() {
        return Messages.rulerKey(getCulture().getId());
    }

    /**
     * Get the name of the nation monarch.
     *
     * @return The ruler name.
     */
    public String getRulerName() {
        return Messages.message(getRulerNameKey());
    }

    /**
     * Get a random player name key that is not in use by an active player.
     *
     * @param game The current {@code Game}.
     * @param random A pseudo-random number source.
     * @return A player name key, or an empty string on failure.
     */
    public static String getRandomNonPlayerNationNameKey(Game game,
                                                         Random random) {
        int nations = EUROPEAN_NATIONS.size();
        int start = randomInt(logger, "Random nation", random, nations);
        for (int index = 0; index < nations; index++) {
            String nationId = "model.nation."
                + EUROPEAN_NATIONS.get((start + index) % nations);
            if (game.getPlayersByNationId(nationId).isEmpty()) {
                return Messages.nameKey(nationId);
            }
        }
        // this should never happen
        return "";
    }


    // Override FreeColObject

    /** @return The national character of this native nation. */
    public NativeCharacter getNativeCharacter() {
        return (nativeCharacter == null) ? NativeCharacter.PEACEMAKER
            : nativeCharacter;
    }

    /** @return True if the character was set, by the rules or a save. */
    public boolean hasNativeCharacter() {
        return nativeCharacter != null;
    }

    /**
     * Set the national character.
     *
     * @param nativeCharacter The new {@code NativeCharacter}.
     */
    public void setNativeCharacter(NativeCharacter nativeCharacter) {
        this.nativeCharacter = nativeCharacter;
    }

    /**
     * How the settlements of this native nation start.
     *
     * @return {@link #FEWER_LARGER} or {@link #MORE_SMALLER}.
     */
    public String getSettlementPattern() {
        return (getNativeCharacter().startsLarge()) ? FEWER_LARGER : MORE_SMALLER;
    }

    /** @return True if the settlements of this native nation move about. */
    public boolean isNomadic() {
        return nativeCharacter == NativeCharacter.NOMAD;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends FreeColObject> boolean copyIn(T other) {
        Nation o = copyInCast(other, Nation.class);
        if (o == null || !super.copyIn(o)) return false;
        this.type = o.getType();
        this.selectable = o.isSelectable();
        this.independentAtStart = o.independentAtStart;
        this.survivesWithoutMapUnits = o.survivesWithoutMapUnits;
        this.alwaysAtWar = o.alwaysAtWar;
        this.alwaysAllowedToTrade = o.alwaysAllowedToTrade;
        this.startingGold = o.startingGold;
        this.plunderColonies = o.plunderColonies;
        this.birthFood = o.birthFood;
        this.birthUnits = o.birthUnits;
        this.preferredShip = o.preferredShip;
        this.aiProfile = o.aiProfile;
        this.refNation = o.getREFNation();
        this.preferredLatitude = o.getPreferredLatitude();
        this.nativeCharacter = o.nativeCharacter;
        this.startsOnEastCoast = o.getStartsOnEastCoast();
        this.color = o.getColor();
        return true;
    }

    
    // Serialization

    private static final String COLOR_TAG = "color";
    private static final String NATION_TYPE_TAG = "nation-type";
    private static final String PREFERRED_LATITUDE_TAG = "preferred-latitude";
    private static final String REF_TAG = "ref";
    private static final String SELECTABLE_TAG = "selectable";
    private static final String NATIVE_CHARACTER_TAG = "native-character";
    /** Of a save before the characters. */
    private static final String NOMADIC_TAG = "nomadic";
    private static final String STARTS_ON_EAST_COAST_TAG = "starts-on-east-coast";
    // @compat 0.11.3
    private static final String OLD_PREFERRED_LATITUDE_TAG = "preferredLatitude";
    private static final String OLD_STARTS_ON_EAST_COAST_TAG = "startsOnEastCoast";
    // end @compat 0.11.3


    /**
     * {@inheritDoc}
     */
    @Override
    protected void writeAttributes(FreeColXMLWriter xw) throws XMLStreamException {
        super.writeAttributes(xw);

        xw.writeAttribute(NATION_TYPE_TAG, type);

        xw.writeAttribute(SELECTABLE_TAG, selectable);
        if (independentAtStart) xw.writeAttribute("independent-at-start", true);
        if (survivesWithoutMapUnits) xw.writeAttribute("survives-without-map-units", true);
        if (alwaysAtWar) xw.writeAttribute("always-at-war", true);
        if (alwaysAllowedToTrade) xw.writeAttribute("always-allowed-to-trade", true);
        if (startingGold != 0) xw.writeAttribute("starting-gold", startingGold);
        if (plunderColonies != DEFAULT_PLUNDER_COLONIES) xw.writeAttribute("plunder-colonies", plunderColonies);
        if (birthFood != 0) xw.writeAttribute("birth-food", birthFood);
        if (birthUnits != null) xw.writeAttribute("birth-units", birthUnits);
        if (preferredShip != null) xw.writeAttribute("preferred-ship", preferredShip);

        if (aiProfile != null) aiProfile.writeAttributes(xw);

        xw.writeAttribute(PREFERRED_LATITUDE_TAG, preferredLatitude);

        xw.writeAttribute(STARTS_ON_EAST_COAST_TAG, startsOnEastCoast);

        if (nativeCharacter != null) {
            xw.writeAttribute(NATIVE_CHARACTER_TAG, nativeCharacter.getKey());
        }

        if (refNation != null) xw.writeAttribute(REF_TAG, refNation);

        if (color != null) xw.writeAttribute(COLOR_TAG, color.getRGB());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void readAttributes(FreeColXMLReader xr) throws XMLStreamException {
        super.readAttributes(xr);

        final Specification spec = getSpecification();

        type = xr.getType(spec, NATION_TYPE_TAG,
                          NationType.class, (NationType)null);

        selectable = xr.getAttribute(SELECTABLE_TAG, false);
        independentAtStart = xr.getAttribute("independent-at-start", false);
        survivesWithoutMapUnits = xr.getAttribute("survives-without-map-units", false);
        alwaysAtWar = xr.getAttribute("always-at-war", false);
        alwaysAllowedToTrade = xr.getAttribute("always-allowed-to-trade", false);
        startingGold = xr.getAttribute("starting-gold", 0);
        if (startingGold < 0) throw new XMLStreamException("Negative starting gold");
        try {
            setPlunderColonies(xr.getAttribute("plunder-colonies", DEFAULT_PLUNDER_COLONIES));
        } catch (IllegalArgumentException e) {
            throw new XMLStreamException(e.getMessage());
        }
        birthFood = xr.getAttribute("birth-food", 0);
        if (birthFood < 0) throw new XMLStreamException("Negative birth food");
        birthUnits = xr.getAttribute("birth-units", (String)null);
        preferredShip = xr.getType(spec, "preferred-ship", UnitType.class, (UnitType)null);

        aiProfile = AIProfile.fromAttributes(a -> xr.getAttribute(a, (String)null));

        // @compat 0.11.3
        if (xr.hasAttribute(OLD_PREFERRED_LATITUDE_TAG)) {
            preferredLatitude = xr.getAttribute(OLD_PREFERRED_LATITUDE_TAG, 0);
        } else
        // end @compat 0.11.3
            preferredLatitude = xr.getAttribute(PREFERRED_LATITUDE_TAG, 0);

        // @compat 0.11.3
        if (xr.hasAttribute(OLD_STARTS_ON_EAST_COAST_TAG)) {
            startsOnEastCoast = xr.getAttribute(OLD_STARTS_ON_EAST_COAST_TAG, true);
        } else
        // end @compat 0.11.3
            startsOnEastCoast = xr.getAttribute(STARTS_ON_EAST_COAST_TAG, true);

        nativeCharacter = NativeCharacter.byKey(
            xr.getAttribute(NATIVE_CHARACTER_TAG, (String)null));
        if (nativeCharacter == null && xr.getAttribute(NOMADIC_TAG, false)) {
            nativeCharacter = NativeCharacter.NOMAD;
        }

        refNation = xr.getType(spec, REF_TAG, Nation.class, (Nation)null);
        if (independentAtStart) refNation = null;

        int rgb = xr.getAttribute(COLOR_TAG, UNDEFINED);
        if (rgb != UNDEFINED) setColor(new Color(rgb));
    }

    /**
     * Apply rules values from a nations/*.properties file.  Absent keys
     * keep their current value.
     *
     * @param p The settings.
     * @param nationType The resolved nation type, or null to keep.
     * @param homeland The resolved homeland, or null to clear when its key is supplied.
     */
    public void applySettings(java.util.Properties p, NationType nationType, Nation homeland) {
        if (nationType != null) this.type = nationType;
        if (p.containsKey("homeland")) this.refNation = homeland;
        String v;
        if ((v = p.getProperty("selectable")) != null) selectable = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("independentAtStart")) != null) independentAtStart = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("survivesWithoutMapUnits")) != null) survivesWithoutMapUnits = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("alwaysAtWar")) != null) alwaysAtWar = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("alwaysAllowedToTrade")) != null) alwaysAllowedToTrade = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("startingGold")) != null) {
            startingGold = Integer.parseInt(v.trim());
            if (startingGold < 0) throw new IllegalArgumentException("Negative startingGold for " + getId());
        }
        if ((v = p.getProperty("plunderColonies")) != null) setPlunderColonies(Integer.parseInt(v.trim()));
        if ((v = p.getProperty("birthFood")) != null) {
            birthFood = Integer.parseInt(v.trim());
            if (birthFood < 0) throw new IllegalArgumentException("Negative birthFood for " + getId());
        }
        if ((v = p.getProperty("birthUnits")) != null) {
            birthUnits = v.isBlank() ? null : v.trim();
            getBirthUnits(); // Fails for an unknown type
        }
        if ((v = p.getProperty("preferredShip")) != null)
            preferredShip = v.isBlank() ? null : getSpecification().getUnitType(v.trim());
        aiProfile = AIProfile.fromSettings(p::getProperty, aiProfile);
        if ((v = p.getProperty("abilities")) != null) {
            getAbilities().map(Ability::getId).distinct().collect(java.util.stream.Collectors.toList())
                .forEach(this::removeAbilities);
            for (String id : v.split(";")) if (!id.isBlank()) {
                Ability ability = new Ability(id.trim(), true);
                ability.setSource(this);
                addAbility(ability);
                getSpecification().addAbility(ability);
            }
        }
        if (independentAtStart) refNation = null;
        if ((v = p.getProperty("preferredLatitude")) != null) preferredLatitude = Integer.parseInt(v.trim());
        if ((v = p.getProperty("character")) != null) {
            nativeCharacter = NativeCharacter.byKey(v);
            if (nativeCharacter == null) throw new IllegalArgumentException("Unknown character for " + getId() + ": " + v);
        }
        if ((v = p.getProperty("startsOnEastCoast")) != null) startsOnEastCoast = Boolean.parseBoolean(v.trim());
        if ((v = p.getProperty("color")) != null) setColor(Color.decode(v.trim()));
    }

    /**
     * {@inheritDoc}
     */
    public String getXMLTagName() { return TAG; }
}
