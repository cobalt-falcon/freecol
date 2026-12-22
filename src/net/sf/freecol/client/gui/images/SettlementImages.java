/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.Fort;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.SettlementType;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.PropertyList;
import net.sf.freecol.common.resources.ResourceManager;

/** Composes shared settlement layers, with an independent culture override per layer. */
public final class SettlementImages {
    public static final int WIDTH = 128, HEIGHT = 96;
    private static final String PREFIX = "image.settlement.";

    private SettlementImages() {}

    public static String getSize(Settlement settlement) {
        if (settlement instanceof Fort) return "small";
        if (settlement instanceof Colony) {
            return ((Colony) settlement).getSettlementSize();
        }
        return ((IndianSettlement) settlement).getAppearanceSize();
    }

    public static BufferedImage getImage(Settlement settlement, Dimension size, ImageCache cache) {
        if (settlement instanceof Fort) {
            // A fort: ground, the wall of the culture that built it (a
            // stockade or a fort wall) and the owner's flag; no houses.
            final Fort fort = (Fort)settlement;
            return composeFort(fort.getWallKey(), fort.getStyle(),
                settlement.getOwner().getNationColor(),
                MiniFlagImages.flagKey(settlement.getOwner()), size, cache);
        }
        boolean european = settlement instanceof Colony;
        String defence = european ? ((Colony) settlement).getStockadeKey()
            : ResourceManager.getString("settlement.native.defence", "palisade");
        PlayerType ownerType = settlement.getOwner().getPlayerType();
        boolean independent = european && (ownerType == PlayerType.REBEL || ownerType == PlayerType.INDEPENDENT);
        String culture = settlement.getOwner().getCultureResourceKey();
        if (settlement.getOwner().isREF() && !culture.endsWith("REF")) culture += "REF";
        String missionCulture = !european && ((IndianSettlement) settlement).hasMissionary()
            ? ((IndianSettlement) settlement).getMissionary().getOwner().getCultureResourceKey() : "";
        return composeWithMission(european ? "european" : "native", getSize(settlement),
            defence, culture,
            settlement.getOwner().getNationColor(),
            !european && ((IndianSettlement) settlement).hasMissionary(), independent, missionCulture, MiniFlagImages.flagKey(settlement.getOwner()), size, cache);
    }

    public static BufferedImage getTypeImage(SettlementType type, Dimension size, ImageCache cache) {
        String id = type.getId();
        boolean european = id.equals("model.settlement.colony");
        String tier = id.contains("inca") || id.contains("aztec") ? "large"
            : id.contains("village") ? "medium" : "small";
        return compose(european ? "european" : "native", tier,
            european ? null : ResourceManager.getString("settlement.native.defence", "palisade"),
            "", null, false, size, cache);
    }

    private static boolean guidesEnabled() {
        return Boolean.parseBoolean(ResourceManager.getString("settlement.guides.enabled", "false"));
    }

    private static String guide(String family, String layer) {
        return PREFIX + "guide." + family + "." + layer;
    }

    private static String parentCulture(String culture) {
        return culture.endsWith("REF") ? culture.substring(0, culture.length() - 3) : culture;
    }

    private static boolean exists(String key) {
        return ResourceManager.getImageResource(key, false) != null;
    }

    private static String layer(String family, String name, String culture, boolean guides) {
        if (guides) return guide(family, name);
        String variant = PREFIX + parentCulture(culture) + "." + name;
        if (!culture.isEmpty() && exists(variant)) return variant;
        String generic = PREFIX + "generic_" + family + "." + name;
        return exists(generic) ? generic : guide(family, name);
    }

    /** A wall is one authored pair: never combine cultural and generic halves. */
    private static String[] wall(String family, String name, String culture, boolean guides) {
        if (!guides) {
            for (String set : new String[]{parentCulture(culture), "generic_" + family}) {
                String key = PREFIX + set + "." + name;
                if (!set.isEmpty() && exists(key + ".back") && exists(key + ".front"))
                    return new String[]{key + ".back", key + ".front"};
            }
        }
        return new String[]{guide(family, name + ".back"), guide(family, name + ".front")};
    }

    /** Public to let tooling and mods preview exactly the same composition as the map. */
    public static BufferedImage compose(String family, String tier, String defence, String culture,
            Color ownerColor, boolean mission, Dimension size, ImageCache cache) {
        return compose(family, tier, defence, culture, ownerColor, mission, false, size, cache);
    }

    /** Independence changes only the flag; the ownership colour and culture remain unchanged. */
    public static BufferedImage compose(String family, String tier, String defence, String culture,
            Color ownerColor, boolean mission, boolean independent, Dimension size, ImageCache cache) {
        return composeWithMission(family, tier, defence, culture, ownerColor, mission,
            independent, "", ownerColor == null ? null : MiniFlagImages.flagKey(culture, independent), size, cache);
    }

    /** Exactly the map composition, with an explicit flag key: used by identity previews of an unsaved draft. */
    public static BufferedImage composeWithFlag(String family, String tier, String defence, String culture,
            Color ownerColor, String flagKey, Dimension size, ImageCache cache) {
        return composeWithMission(family, tier, defence, culture, ownerColor, false, false, "", flagKey, size, cache);
    }

    /**
     * A fort as the map draws it: the small ground of a European
     * settlement, the wall of the given culture and the owner's flag,
     * without houses.  Public to let tooling preview it.
     *
     * @param defence "stockade" (small fort) or "fort" (large fort).
     * @param culture The culture the fort looks like.
     * @param ownerColor The owner's colour.
     * @param flagKey The owner's flag.
     * @param size The image size.
     * @param cache The image cache.
     * @return The image.
     */
    public static BufferedImage composeFort(String defence, String culture, Color ownerColor,
            String flagKey, Dimension size, ImageCache cache) {
        return composeLayers("european", "small", defence, culture, ownerColor, false, false, "",
            flagKey, false, size, cache);
    }

    private static BufferedImage composeWithMission(String family, String tier, String defence, String culture,
            Color ownerColor, boolean mission, boolean independent, String missionCulture, String flagKey,
            Dimension size, ImageCache cache) {
        return composeLayers(family, tier, defence, culture, ownerColor, mission, independent,
            missionCulture, flagKey, true, size, cache);
    }

    private static BufferedImage composeLayers(String family, String tier, String defence, String culture,
            Color ownerColor, boolean mission, boolean independent, String missionCulture, String flagKey,
            boolean houses, Dimension size, ImageCache cache) {
        final boolean guides = guidesEnabled();
        String guideSize = tier.equals("small") ? "a" : tier.equals("medium") ? "b" : "c";
        String base = (houses) ? layer(family, "buildings." + guideSize, culture, guides) : null;
        String ground = layer(family, "ground." + guideSize, culture, guides);
        String back = null, front = null;
        if (defence != null && !defence.equals("none")) {
            String guideLevel = defence.equals("fortress") ? "c" : defence.equals("fort") ? "b" : "a";
            String[] pair = wall(family, "fort." + guideLevel, culture, guides);
            back = pair[0]; front = pair[1];
            // A mod may deliberately omit an enclosure.
            if (ResourceManager.getImageResource(back, false) == null
                    || ResourceManager.getImageResource(front, false) == null) back = front = null;
        }
        final String rear = back, fore = front;
        String house = mission ? layer("european", "mission", missionCulture, guides) : null;
        // A cultural totem overrides only the mast, never the owner's flag design.
        String mast = ownerColor == null ? null : layer(family, "flagpole", culture, guides);
        String placement = ResourceManager.getString("settlement." + parentCulture(culture) + ".flagPlacement",
                ResourceManager.getString("settlement.flagPlacement", "x=101,y=17,width=12,height=8"));
        StringBuilder key = new StringBuilder("settlement-composite:");
        for (String layer : new String[]{ground, rear, base, house, mast, fore}) {
            ImageResource resource = layer == null ? null : ResourceManager.getImageResource(layer, false);
            key.append(resource == null ? "-" : resource.getCachingKey()).append('|');
        }
        key.append(flagKey == null ? "-" : MiniFlagImages.identityKey(flagKey)).append('|');
        key.append(placement).append('|').append(ResourceManager.getResourceVersion());
        return cache.getCachedImageOrGenerate(key.toString(), size, false, 0, () -> {
            // Compose at an authored resolution, then resize once: layers never drift at fractional zoom.
            int factor = size.width > WIDTH || size.height > HEIGHT ? 4 : 1;
            Dimension authored = new Dimension(WIDTH * factor, HEIGHT * factor);
            BufferedImage image = new BufferedImage(authored.width, authored.height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                for (String layer : new String[]{ground, rear, base, house}) {
                    if (layer != null) g.drawImage(cache.getSizedImage(layer, authored, false), 0, 0, null);
                }
                if (flagKey != null) {
                    PropertyList flag = new PropertyList(placement);
                    BufferedImage miniature = MiniFlagImages.getImage(flagKey,
                            flag.getInt("width") * factor, flag.getInt("height") * factor, cache);
                    if (miniature != null) g.drawImage(miniature, flag.getInt("x") * factor, flag.getInt("y") * factor, null);
                    if (mast != null && exists(mast)) g.drawImage(cache.getSizedImage(mast, authored, false), 0, 0, null);
                }
                // The pole is rooted inside the enclosure: the near wall hides its foot.
                if (fore != null) g.drawImage(cache.getSizedImage(fore, authored, false), 0, 0, null);
            } finally { g.dispose(); }
            if (size.equals(authored)) return image;
            BufferedImage result = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D scaled = result.createGraphics();
            try {
                scaled.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    size.width < WIDTH || size.height < HEIGHT
                        ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                scaled.drawImage(image, 0, 0, size.width, size.height, null);
            } finally { scaled.dispose(); }
            return result;
        });
    }
}
