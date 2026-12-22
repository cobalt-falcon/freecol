/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * One settings file per nation: {@code rules/nations/<nation>.properties} in a
 * data layer (the base data, a rules set, a mod), with translations per
 * language in {@code rules/nations/localization/<locale>.properties}, whose keys
 * are prefixed with the nation ({@code dutch.name}, {@code dutch.cities.freecol}).
 *
 * Layers are applied in order (base, rules, mods).  A later layer with the
 * same file name overrides individual keys; a new file name adds a nation.
 * A list (cities, ships, regions) is one key, so overriding it replaces
 * the whole list.
 *
 * Keys:
 * <ul>
 * <li>Names (translatable): name, ruler, europe; lists, separated by ';':
 *     newLandName (the names offered for the new world), cities, forts, ships,
 *     regions.land, regions.mountain, regions.river, regions.lake.  A list
 *     item may end in "/n", a weight: "Nieuw Amsterdam/10" is offered ten
 *     times as often as a name without one.</li>
 * <li>Rules: enabled (default true; false removes the nation), nationType,
 *     selectable, color (#rrggbb), preferredLatitude,
 *     startsOnEastCoast, homeland.  Only a file with a nationType defines
 *     a playable nation; a file with names only just provides names.</li>
 * <li>Heraldry: flag, arms, flag.independent, arms.independent, as
 *     style:field,field (e.g. plain:netherlands_tricolor).</li>
 * <li>Media, paths relative to the layer: anthem, intro, monarch.</li>
 * </ul>
 */
public final class NationSettings {

    private static final Logger logger = Logger.getLogger(NationSettings.class.getName());

    /** The folder inside a data layer. */
    public static final String FOLDER = "rules/nations";

    /** Nation-id prefix used by the rules and messages. */
    public static final String NATION_PREFIX = "model.nation.";

    /** Plain settings file: dutch.properties. */
    private static final Pattern BASE_FILE = Pattern.compile("([A-Za-z0-9]+)\\.properties");
    /** Translations per language: rules/nations/localization/nl.properties, keys dutch.name etc. */
    public static final String LOCALIZATION = FOLDER + "/localization";

    /** Translatable single-valued keys and their message suffixes. */
    public static final Map<String, String> NAME_KEYS = new LinkedHashMap<>();
    /** Translatable list keys and their message prefixes (items numbered from 1). */
    public static final Map<String, String> LIST_KEYS = new LinkedHashMap<>();
    static {
        NAME_KEYS.put("name", "name");
        NAME_KEYS.put("ruler", "ruler");
        NAME_KEYS.put("europe", "europe");
        LIST_KEYS.put("newLandName", "newLandName");
        LIST_KEYS.put("cities", "settlementName");
        LIST_KEYS.put("forts", "fortName");
        LIST_KEYS.put("ships", "ship");
        LIST_KEYS.put("regions.land", "region.land");
        LIST_KEYS.put("regions.mountain", "region.mountain");
        LIST_KEYS.put("regions.river", "region.river");
        LIST_KEYS.put("regions.lake", "region.lake");
    }

    /** Media keys and the resource keys they declare. */
    private static final String[][] MEDIA = {
        { "anthem", "sound.anthem." },
        { "intro", "sound.intro." },
        { "monarch", "image.flavor.monarch." },
    };

    /** Merged settings per nation (short id, e.g. dutch), in first-seen order. */
    private final Map<String, Properties> nations = new LinkedHashMap<>();

    private NationSettings() {}


    /**
     * Load the plain settings of all layers.
     *
     * @param layers The data layers, base first.
     * @return The merged settings.
     */
    public static NationSettings load(List<? extends FreeColDataFile> layers) {
        NationSettings result = new NationSettings();
        for (FreeColDataFile layer : layers) {
            if (layer == null) continue;
            result.readLayer(layer);
        }
        return result;
    }

    private void readLayer(FreeColDataFile layer) {
        for (String name : layer.listFiles(FOLDER)) {
            Matcher m = BASE_FILE.matcher(name);
            if (!m.matches()) continue;
            Properties p = read(layer, name);
            if (p != null) nations.computeIfAbsent(m.group(1), k -> new Properties()).putAll(p);
        }
    }

    /**
     * The plain settings of one layer only.
     *
     * @param layer The layer.
     * @return Its settings.
     */
    public static NationSettings loadLayer(FreeColDataFile layer) {
        NationSettings result = new NationSettings();
        result.readLayer(layer);
        return result;
    }

    private static Properties read(FreeColDataFile layer, String name) {
        try (InputStream in = layer.getInputStream(FOLDER + "/" + name)) {
            Properties p = new Properties();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return p;
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not read nation settings "
                + name + " in " + layer.getPath(), ex);
            return null;
        }
    }

    /** @return The short nation ids, e.g. "dutch", "dutchREF". */
    public List<String> ids() {
        return new ArrayList<>(nations.keySet());
    }

    /**
     * @param id A short nation id.
     * @return The merged settings, or null.
     */
    public Properties get(String id) {
        return nations.get(id);
    }

    /**
     * Split a list value.
     *
     * @param value The ';'-separated value, possibly null.
     * @return The trimmed, non-empty items.
     */
    public static List<String> list(String value) {
        List<String> items = new ArrayList<>();
        if (value == null) return items;
        for (String item : value.split(";")) {
            String t = item.trim();
            if (!t.isEmpty()) items.add(t);
        }
        return items;
    }

    /** A trailing weight on a list item: "Nieuw Amsterdam/10". */
    private static final Pattern WEIGHT = Pattern.compile("^(.*?)\\s*/\\s*(\\d+)$");

    /**
     * The name of a list item, without its weight.
     *
     * @param item The list item.
     * @return The name.
     */
    public static String itemName(String item) {
        Matcher m = WEIGHT.matcher(item);
        return (m.matches()) ? m.group(1).trim() : item.trim();
    }

    /**
     * The weight of a list item, 1 without one.
     *
     * @param item The list item.
     * @return The weight, at least 1.
     */
    public static int itemWeight(String item) {
        Matcher m = WEIGHT.matcher(item);
        return (m.matches()) ? Math.max(1, Integer.parseInt(m.group(2))) : 1;
    }

    /**
     * Emit the message keys of one nation's (partial) settings.
     *
     * @param id The short nation id.
     * @param p The settings.
     * @param sink Receives message key and value.
     */
    public static void messages(String id, Properties p, BiConsumer<String, String> sink) {
        final String base = NATION_PREFIX + id + ".";
        for (Map.Entry<String, String> e : NAME_KEYS.entrySet()) {
            String v = p.getProperty(e.getKey());
            if (v != null) sink.accept(base + e.getValue(), v.trim());
        }
        for (Map.Entry<String, String> e : LIST_KEYS.entrySet()) {
            String v = p.getProperty(e.getKey());
            if (v == null) continue;
            List<String> items = list(v);
            for (int i = 0; i < items.size(); i++) {
                final String key = base + e.getValue() + "." + (i + 1);
                sink.accept(key, itemName(items.get(i)));
                int w = itemWeight(items.get(i));
                if (w != 1) sink.accept(key + ".weight", Integer.toString(w));
            }
            // The plain key names the first choice, for older lookups.
            if ("newLandName".equals(e.getKey()) && !items.isEmpty()) {
                sink.accept(base + "newLandName", itemName(items.get(0)));
            }
        }
    }

    /**
     * Emit the localized names of all layers for a locale: each layer's
     * plain file, then its translations from general to specific.  A list
     * replaced by a later file is first cleared, so no stale items remain.
     *
     * @param layers The data layers, base first.
     * @param localeIds The locale ids, general to specific (e.g. "nl", "nl_BE").
     * @param sink Receives message key and value.
     * @param clearList Receives the key prefix of a list (e.g.
     *     "model.nation.dutch.ship.") whose numbered items must all be
     *     dropped before the replacement is emitted.
     */
    public static void messages(List<? extends FreeColDataFile> layers, List<String> localeIds,
                                BiConsumer<String, String> sink,
                                java.util.function.Consumer<String> clearList) {
        for (FreeColDataFile layer : layers) {
            if (layer == null) continue;
            List<Map.Entry<String, Properties>> ordered = new ArrayList<>();
            for (String name : layer.listFiles(FOLDER)) {
                Matcher m = BASE_FILE.matcher(name);
                if (!m.matches()) continue;
                Properties p = read(layer, name);
                if (p != null) ordered.add(Map.entry(m.group(1), p));
            }
            List<String> translations = layer.listFiles(LOCALIZATION);
            for (String locale : localeIds) {
                String name = locale + ".properties";
                if (!translations.contains(name)) continue;
                Properties all = read(layer, "localization/" + name);
                if (all == null) continue;
                Map<String, Properties> byNation = new LinkedHashMap<>();
                for (String key : new java.util.TreeSet<>(all.stringPropertyNames())) {
                    int dot = key.indexOf('.');
                    if (dot < 1) continue;
                    byNation.computeIfAbsent(key.substring(0, dot), k -> new Properties())
                        .setProperty(key.substring(dot + 1), all.getProperty(key));
                }
                for (Map.Entry<String, Properties> e : byNation.entrySet())
                    ordered.add(Map.entry(e.getKey(), e.getValue()));
            }
            for (Map.Entry<String, Properties> entry : ordered) {
                Properties p = entry.getValue();
                final String id = entry.getKey();
                for (Map.Entry<String, String> e : LIST_KEYS.entrySet()) {
                    if (p.getProperty(e.getKey()) == null) continue;
                    clearList.accept(NATION_PREFIX + id + "." + e.getValue() + ".");
                }
                messages(id, p, sink);
            }
        }
    }

    /**
     * Locale ids, general to specific, derived from message file names
     * such as FreeColMessages_nl_BE.properties.
     *
     * @param locale The locale.
     * @return The ids, e.g. ["nl", "nl_BE"].
     */
    public static List<String> localeIds(Locale locale) {
        List<String> ids = new ArrayList<>();
        for (String name : FreeColDirectories.getMessageFileNameList(locale)) {
            int u = name.indexOf('_'), dot = name.lastIndexOf('.');
            if (u > 0 && dot > u) ids.add(name.substring(u + 1, dot));
        }
        return ids;
    }

    /**
     * The heraldry attributions declared by one layer's nation files, in
     * the property format of flags.properties / coats-of-arms.properties.
     *
     * @param layer The layer.
     * @param flags Receives flag attribution properties.
     * @param arms Receives arms attribution properties.
     * @param owners Receives attribution id to {nation id, settings key}.
     */
    public static void heraldry(FreeColDataFile layer, Properties flags, Properties arms,
                                Map<String, String[]> owners) {
        NationSettings settings = loadLayer(layer);
        for (String id : settings.ids()) {
            Properties p = settings.get(id);
            attribution(p, "flag", id, id, flags, owners);
            attribution(p, "arms", id, id, arms, owners);
            attribution(p, "flag.independent", id, id + "Indep", flags, owners);
            attribution(p, "arms.independent", id, id + "Indep", arms, owners);
        }
    }

    private static void attribution(Properties p, String key, String nation, String id,
                                    Properties target, Map<String, String[]> owners) {
        String value = p.getProperty(key);
        if (value == null || value.isBlank()) return;
        String v = value.trim();
        int colon = v.indexOf(':');
        if (colon < 1) throw new IllegalArgumentException("Invalid heraldry in " + FOLDER + "/"
            + nation + ".properties " + key + ": " + v);
        // Replace the whole attribution, as the heraldry layers do.
        target.keySet().removeIf(k -> k.toString().startsWith(id + "."));
        target.setProperty(id + ".style", v.substring(0, colon).trim());
        String[] fields = v.substring(colon + 1).split(",");
        for (int i = 0; i < fields.length; i++) target.setProperty(id + ".field." + (i + 1), fields[i].trim());
        if (owners != null) owners.put((key.startsWith("arms") ? "arms:" : "flag:") + id,
                                       new String[] { nation, key });
    }

    /**
     * Resource declarations (anthem, intro music, monarch portrait) of
     * one layer's nation files, relative to that layer.
     *
     * @param layer The layer.
     * @return Resource properties.
     */
    public static Properties resources(FreeColDataFile layer) {
        Properties result = new Properties();
        NationSettings settings = loadLayer(layer);
        for (String id : settings.ids()) {
            Properties p = settings.get(id);
            for (String[] media : MEDIA) {
                String v = p.getProperty(media[0]);
                if (v == null || v.isBlank()) continue;
                String key = media[1] + NATION_PREFIX + id;
                result.setProperty(key, v.trim());
                if (media[1].startsWith("sound.")) result.setProperty(key + ".type", "\"music\"");
            }
        }
        return result;
    }
}
