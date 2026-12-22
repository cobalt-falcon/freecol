/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model.heraldry;

import java.awt.Color;
import java.util.Map;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.Player;

/** Immutable proposed identity. Only names, color and stable attribution references travel or persist. */
public final class NationalIdentity {
    public final String countryName, nationName;
    public final Color color;
    public final HeraldryAttribution flag, arms;

    public NationalIdentity(String countryName, String nationName, Color color,
            HeraldryAttribution flag, HeraldryAttribution arms) {
        this.countryName = countryName;
        this.nationName = nationName;
        this.color = color;
        this.flag = flag;
        this.arms = arms;
    }

    public Map<String,String> attributes(String catalogFingerprint) {
        return Map.of("countryName", countryName, "nationName", nationName,
            "identityColor", String.format("#%06x", color.getRGB() & 0xffffff),
            "flag", flag.canonicalKey(), "arms", arms.canonicalKey(), "catalog", catalogFingerprint);
    }

    public static NationalIdentity fromAttributes(Map<String,String> values) {
        String color = values.get("identityColor");
        if (color == null || !color.matches("#[0-9a-fA-F]{6}"))
            throw new IllegalArgumentException("Invalid identity color");
        return new NationalIdentity(values.get("countryName"), values.get("nationName"), Color.decode(color),
            HeraldryAttribution.parse(values.get("flag")), HeraldryAttribution.parse(values.get("arms")));
    }

    private static final String[] NUMERALS
        = { "", "", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" };

    /** Roman numeral used to tell sibling states of one culture apart. */
    public static String numeral(int n) {
        return (n >= 0 && n < NUMERALS.length) ? NUMERALS[n] : String.valueOf(n);
    }

    /** A shade of a colour, so sibling states differ on the map. */
    public static Color shade(Color base, int n) {
        float[] hsb = Color.RGBtoHSB(base.getRed(), base.getGreen(), base.getBlue(), null);
        int step = (n + 1) / 2;
        float hue = hsb[0] + ((n % 2 == 0) ? 0.09f : -0.09f) * step;
        float b = hsb[2] + ((n % 2 == 0) ? -0.12f : 0.12f) * step, sat = hsb[1];
        if (b > 1f) { sat = Math.max(0.25f, sat - (b - 1f)); b = 1f; }
        b = Math.max(0.3f, b);
        return Color.getHSBColor(hue - (float)Math.floor(hue), Math.max(0.35f, sat), b);
    }

    /** Do two identities clash: same names, colour, flag or arms? */
    public boolean clashes(NationalIdentity other) {
        return other != null && (countryName.equals(other.countryName)
            || nationName.equals(other.nationName) || color.equals(other.color)
            || flag.equals(other.flag) || arms.equals(other.arms));
    }

    /**
     * Propose an identity for a new colonial state split from an
     * existing one: numbered names, a shade of its colour, and a flag
     * and arms that no living state uses yet (nor the excluded draft).
     *
     * @param origin The existing state.
     * @param exclude An identity the proposal must not clash with
     *     (e.g. the origin's unsaved draft), or null.
     * @return A proposal; it may still fail validation in odd cases.
     */
    public static NationalIdentity proposeSibling(Player origin, NationalIdentity exclude) {
        final var game = origin.getGame();
        final int n = game.getPlayersByNationId(origin.getNationId()).size() + 1;
        final NationalIdentity base = (exclude != null) ? exclude : origin.getNationalIdentity();
        String country = base.countryName + " " + numeral(n);
        String nation = base.nationName + " " + numeral(n);
        Color color = base.color;
        for (int k = 0; k < 12; k++) {
            color = shade(base.color, n + k);
            if (colorAvailable(origin, color) && !color.equals(origin.getNationColor())
                && (exclude == null || !color.equals(exclude.color))) break;
        }
        HeraldryLibrary library = origin.getSpecification().getHeraldryLibrary();
        HeraldryAttribution flag = freeComposition(origin, library, base.flag, false, exclude);
        HeraldryAttribution arms = freeComposition(origin, library, base.arms, true, exclude);
        return new NationalIdentity(country, nation, color, flag, arms);
    }

    /** Keep the first field of the original and add a free second one. */
    private static HeraldryAttribution freeComposition(Player origin, HeraldryLibrary library,
            HeraldryAttribution base, boolean shield, NationalIdentity exclude) {
        String first = base.getFields().get(0);
        java.util.List<String> ids = new java.util.ArrayList<>(library.definitionIds());
        java.util.Collections.sort(ids);
        int start = Math.floorMod((origin.getId() + (shield ? "a" : "f")).hashCode(), Math.max(1, ids.size()));
        HeraldryAttribution.Style style = shield ? HeraldryAttribution.Style.PER_FESS
            : HeraldryAttribution.Style.PER_PALE;
        for (int i = 0; i < ids.size(); i++) {
            String second = ids.get((start + i) % ids.size());
            if (second.equals(first)) continue;
            HeraldryAttribution candidate = new HeraldryAttribution(style, first, second);
            try { library.validate(candidate); } catch (IllegalArgumentException ex) { continue; }
            if (candidate.equals(origin.getHeraldryAttribution(shield))) continue;
            if (exclude != null && candidate.equals(shield ? exclude.arms : exclude.flag)) continue;
            if (available(origin, candidate, shield)) return candidate;
        }
        return base;
    }

    /** A localized error key, or null. Validation does not mutate any game object. */
    public String validate(Player actor) {
        if (!validName(countryName) || !validName(nationName)) return "nationalIdentity.invalidName";
        if (color == null || color.getAlpha() != 255) return "nationalIdentity.invalidColor";
        HeraldryLibrary library = actor.getSpecification().getHeraldryLibrary();
        try {
            if (flag == null || arms == null) return "nationalIdentity.invalidHeraldry";
            library.validate(flag); library.validate(arms);
        } catch (IllegalArgumentException ex) { return "nationalIdentity.invalidHeraldry"; }
        if (!available(actor, flag, false)) return "nationalIdentity.flagOccupied";
        if (!available(actor, arms, true)) return "nationalIdentity.armsOccupied";
        if (!colorAvailable(actor, color)) return "nationalIdentity.colorOccupied";
        return null;
    }

    /** Shared availability for the player-colour picker and authoritative validation. */
    public static boolean colorAvailable(Player actor, Color proposed) {
        if (proposed == null || proposed.getAlpha() != 255) return false;
        if (proposed.equals(actor.getNationColor())) return true;
        for (Player other : actor.getGame().getLivePlayerList(actor))
            if (proposed.equals(other.getNationColor())) return false;
        return true;
    }

    public static boolean validName(String value) {
        return value != null && !value.isBlank() && value.equals(value.strip())
            && value.codePointCount(0, value.length()) <= 80
            && value.chars().noneMatch(c -> "<>:\"/\\|?*".indexOf(c) >= 0)
            && value.codePoints().noneMatch(c -> Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT);
    }

    /** Compare full normalized compositions. Individual definitions remain freely selectable. */
    public static boolean available(Player actor, HeraldryAttribution proposal, boolean shield) {
        if (proposal == null) return false;
        // Keeping one's present identity is allowed, including legacy duplicate defaults.
        if (proposal.equals(actor.getHeraldryAttribution(shield))) return true;
        var library = actor.getSpecification().getHeraldryLibrary();
        for (Player other : actor.getGame().getLivePlayerList(actor)) {
            if (proposal.equals(other.getHeraldryAttribution(shield))) return false;
        }
        // Reserve active mother states even before a separate REF Player has been created.
        for (Player colony : actor.getGame().getLiveEuropeanPlayerList()) {
            Nation mother = colony.getNation().getREFNation();
            if (mother != null && colony.getPlayerType() == Player.PlayerType.COLONIAL
                && actor.getNation() != mother && actor.getGame().getPlayersByNationId(mother.getId()).isEmpty()
                && proposal.equals(library.attribution(mother.getId().substring(mother.getId().lastIndexOf('.') + 1), shield)))
                return false;
        }
        return true;
    }
}
