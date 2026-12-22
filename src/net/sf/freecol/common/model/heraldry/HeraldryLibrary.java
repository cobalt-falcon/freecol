/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model.heraldry;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceMapping;

/** Validated immutable catalog, loaded through normal base/rules/mod data layers. */
public final class HeraldryLibrary {
    public static final String CHARGE_PREFIX = "image.heraldry.charge.";
    public static final String ORDINARY_PREFIX = "image.heraldry.ordinary.";
    public static final String SPLIT_PREFIX = "image.heraldry.split.";
    public static final String DIVISION_PREFIX = "image.heraldry.division.";
    public static final String COLOR_PREFIX = "color.heraldry.";
    private final Properties definitionsSource, flagsSource, armsSource;
    private final Map<String, HeraldryDefinition> definitions = new TreeMap<>();
    private final Map<String, HeraldryAttribution> flags = new TreeMap<>(), arms = new TreeMap<>();
    private final Map<String, Color> colors = new TreeMap<>();
    private final ResourceMapping resources;
    private final String fingerprint;
    private final String renderFingerprint;
    private final Map<String, String> chargeDigests;

    public HeraldryLibrary(Properties definitions, Properties flags, Properties arms, ResourceMapping resources) {
        this(definitions, flags, arms, resources, new java.util.concurrent.ConcurrentHashMap<>());
    }
    private HeraldryLibrary(Properties definitions, Properties flags, Properties arms, ResourceMapping resources,
            Map<String,String> chargeDigests) {
        this.resources = resources;
        this.chargeDigests = chargeDigests;
        definitionsSource = copy(definitions); flagsSource = copy(flags); armsSource = copy(arms);
        definitions = definitionsSource;
        for (String id : definitions.getProperty("tinctures", "argent,or,gules,azure,vert,sable,purpure,orange").split(",")) {
            HeraldryAttribution.validateId(id);
            var resource = resources.getColorResource(COLOR_PREFIX + id);
            if (resource == null) throw new IllegalArgumentException("Missing heraldic tincture: " + id);
            colors.put(id, resource.getColor());
        }
        if (!colors.keySet().containsAll(Set.of("argent","or","gules","azure","vert","sable","purpure","orange")))
            throw new IllegalArgumentException("The eight core heraldic tinctures are required");
        Set<String> ids = new TreeSet<>();
        for (String key : definitions.stringPropertyNames()) {
            if (key.equals("tinctures")) continue;
            ids.add(definitionId(key));
        }
        if (ids.isEmpty() || ids.size() > 4096) throw new IllegalArgumentException("Invalid definition count");
        for (String id : ids) {
            if (Boolean.parseBoolean(definitions.getProperty(id + ".deleted", "false"))) continue;
            HeraldryDefinition definition = new HeraldryDefinition(id, definitions);
            definition.colors.forEach(this::tincture);
            if (!definition.division.equals("plain") && divisionResource(definition.division) == null)
                throw new IllegalArgumentException("Missing SVG division: " + definition.division + " in " + id);
            if (divisionResource(definition.division) != null
                    && !(divisionResource(definition.division) instanceof net.sf.freecol.common.resources.SVGImageResource))
                throw new IllegalArgumentException("Division must be an SVG: " + definition.division);
            int required = divisionColorCount(definition.division);
            if (definition.colors.size() != required)
                throw new IllegalArgumentException("Division " + definition.division + " requires " + required
                    + " tinctures in " + id + ", got " + definition.colors.size());
            for (HeraldryCharge charge : definition.charges) {
                charge.masks.forEach(this::tincture);
                if (chargeResource(charge.resource) == null)
                    throw new IllegalArgumentException("Missing charge: " + charge.resource + " in " + id);
                if (isOrdinary(charge.resource)) {
                    if (!(chargeResource(charge.resource) instanceof net.sf.freecol.common.resources.SVGImageResource))
                        throw new IllegalArgumentException("Ordinary must be an SVG: " + charge.resource);
                }
            }
            this.definitions.put(id, definition);
        }
        readAttributions(flags, this.flags);
        readAttributions(arms, this.arms);
        if (!this.flags.containsKey("default") || !this.arms.containsKey("default"))
            throw new IllegalArgumentException("Missing default heraldic attribution");
        renderFingerprint = digest(false);
        fingerprint = digest(true);
    }
    public static Properties copy(Properties source) { Properties result = new Properties(); result.putAll(source); return result; }
    public Properties definitionsProperties() { return copy(definitionsSource); }
    public Properties flagsProperties() { return copy(flagsSource); }
    public Properties armsProperties() { return copy(armsSource); }
    public ResourceMapping resources() { return resources; }
    public String fingerprint() { return fingerprint; }
    public String renderFingerprint() { return renderFingerprint; }
    /** Reuse immutable asset metadata while editing properties; this is not a pixel cache. */
    public HeraldryLibrary rebuild(Properties definitions, Properties flags, Properties arms) {
        HeraldryLibrary result = new HeraldryLibrary(definitions, flags, arms, resources, chargeDigests);
        result.nationOwners = nationOwners;
        result.nationColors = nationColors;
        result.origins = origins;
        result.overridden = overridden;
        return result;
    }

    /**
     * Attributions declared in rules/nations/*.properties: "flag:dutch" or
     * "arms:dutchIndep" to {nation file id, settings key}.  Saving writes
     * these back into the nation files instead of flags/coats-of-arms.
     */
    private Map<String, String[]> nationOwners = Map.of();

    /** Game-only underlays for national defaults; editor designs stay transparent. */
    private Map<String, Color> nationColors = Map.of();

    /**
     * Where entries come from: "definition:id", "flag:id" or "arms:id"
     * to the identifier of the mod that last set them.  Entries of the
     * base game and rules sets are not listed.
     */
    private Map<String, String> origins = Map.of();

    /** Entries a mod changed that existed before it (same keys as origins). */
    private Set<String> overridden = Set.of();

    /**
     * The mod an entry comes from.
     *
     * @param kind "definition", "flag" or "arms".
     * @param id The entry identifier.
     * @return The mod identifier, or null for the base game.
     */
    public String origin(String kind, String id) { return origins.get(kind + ":" + id); }

    /** Did a mod change an entry that was already there? */
    public boolean overridesEarlier(String kind, String id) { return overridden.contains(kind + ":" + id); }

    /**
     * The entries of a heraldry document: identifier to all its
     * properties, comparable as text.
     *
     * @param p The properties.
     * @param definitions True for definitions, false for attributions.
     * @return The entries.
     */
    public static Map<String, String> entries(Properties p, boolean definitions) {
        return groups(p, definitions);
    }

    /** Group properties per entry: identifier to its sorted "key=value" lines. */
    private static Map<String, String> groups(Properties p, boolean definitions) {
        Map<String, TreeMap<String, String>> sorted = new TreeMap<>();
        for (String key : p.stringPropertyNames()) {
            if (key.equals("tinctures") || !key.contains(".")) continue;
            String id = definitions ? definitionId(key) : key.substring(0, key.indexOf('.'));
            sorted.computeIfAbsent(id, k -> new TreeMap<>()).put(key, p.getProperty(key));
        }
        Map<String, String> result = new TreeMap<>();
        sorted.forEach((id, m) -> result.put(id, m.toString()));
        return result;
    }

    public Color nationColor(String id) {
        Color color = nationColors.get(id);
        if (color == null && id.endsWith("Indep")) color = nationColors.get(id.substring(0, id.length() - 5));
        return color == null ? new Color(0x808080) : color;
    }
    /** Extract the design identifier from a definition property. */
    public static String definitionId(String key) {
        int dot = key.indexOf(".charge");
        if (dot < 0) dot = key.lastIndexOf('.');
        if (dot < 1) throw new IllegalArgumentException("Invalid definition property: " + key);
        return key.substring(0, dot);
    }

    /** @return Which attributions belong to nation settings files. */
    public Map<String, String[]> nationAttributionOwners() {
        return Collections.unmodifiableMap(nationOwners);
    }
    public Set<String> definitionIds() { return Collections.unmodifiableSet(definitions.keySet()); }
    public int divisionColorCount(String id) {
        String count = metadata("heraldry.division.colors." + id, "");
        if (!count.matches("[1-5]")) throw new IllegalArgumentException("Missing/invalid division colour count (1-5): " + id);
        return Integer.parseInt(count);
    }
    /** Legacy mods without a declared count retain their original three slots. */
    public int chargeColorCount(String id) {
        String count=metadata("heraldry.charge.colors."+id,"3");
        if(!count.matches("[0-5]"))throw new IllegalArgumentException("Invalid charge colour count: "+id);
        return Integer.parseInt(count);
    }
    public int ordinaryColorCount(String id) {
        String count=metadata("heraldry.ordinary.colors."+id, "");
        if(!count.matches("[1-5]"))throw new IllegalArgumentException("Missing ordinary colour count: "+id);
        return Integer.parseInt(count);
    }
    public Set<String> tinctures() { return Collections.unmodifiableSet(colors.keySet()); }
    public Map<String, HeraldryAttribution> attributions(boolean shield) { return Collections.unmodifiableMap(shield ? arms : flags); }
    public Set<String> charges() {
        Set<String> result = new TreeSet<>();
        for (String key : resources.getImageKeySet()) {
            if (key.startsWith(CHARGE_PREFIX)) result.add(key.substring(CHARGE_PREFIX.length()));
            if (key.startsWith(ORDINARY_PREFIX)) result.add(key.substring(ORDINARY_PREFIX.length()));
        }
        return Collections.unmodifiableSet(result);
    }
    public Color tincture(String id) {
        if ("none".equals(id)) return new Color(0, true);
        Color color = colors.get(id);
        if (color == null) throw new IllegalArgumentException("Unknown tincture: " + id);
        return color;
    }
    public ImageResource chargeResource(String id) {
        ImageResource charge = resources.getImageResource(CHARGE_PREFIX + id);
        return charge == null ? resources.getImageResource(ORDINARY_PREFIX + id) : charge;
    }
    public boolean isOrdinary(String id) {
        return resources.getImageResource(CHARGE_PREFIX + id) == null && resources.getImageResource(ORDINARY_PREFIX + id) != null;
    }
    public String metadata(String key, String fallback) {
        var resource = resources.getStringResource(key);
        return resource == null ? fallback : resource.getString();
    }
    public ImageResource splitResource(String id) { return resources.getImageResource(SPLIT_PREFIX + id); }
    public ImageResource divisionResource(String id) { return resources.getImageResource(DIVISION_PREFIX + id); }
    public Set<String> divisions() {
        Set<String> result = new TreeSet<>(); result.add("plain");
        for(String key:resources.getImageKeySet())if(key.startsWith(DIVISION_PREFIX))result.add(key.substring(DIVISION_PREFIX.length()));
        return Collections.unmodifiableSet(result);
    }
    public HeraldryDefinition definition(String id) {
        HeraldryDefinition result = definitions.get(id);
        if (result == null) throw new IllegalArgumentException("Unknown heraldic definition: " + id);
        return result;
    }
    public void validate(HeraldryAttribution attribution) { attribution.getFields().forEach(this::definition); }
    public HeraldryAttribution attribution(String id, boolean shield) {
        Map<String, HeraldryAttribution> source = shield ? arms : flags;
        return source.getOrDefault(id, source.get("default"));
    }
    private void readAttributions(Properties source, Map<String, HeraldryAttribution> destination) {
        Set<String> ids = new TreeSet<>();
        for (String key : source.stringPropertyNames()) {
            int dot = key.indexOf('.');
            if (dot < 1) throw new IllegalArgumentException("Invalid attribution property: " + key);
            ids.add(key.substring(0, dot));
        }
        for (String id : ids) {
            if (Boolean.parseBoolean(source.getProperty(id + ".deleted", "false"))) continue;
            HeraldryAttribution.validateId(id);
            HeraldryAttribution.Style style = HeraldryAttribution.Style.parse(source.getProperty(id + ".style", "plain"));
            List<String> fields = new ArrayList<>();
            for (int i = 1; i <= style.fields; i++) fields.add(source.getProperty(id + ".field." + i));
            for (String key : source.stringPropertyNames()) if (key.startsWith(id + ".")
                && !key.equals(id + ".style") && !key.matches(java.util.regex.Pattern.quote(id) + "\\.field\\.[1-" + style.fields + "]"))
                throw new IllegalArgumentException("Unexpected attribution property: " + key);
            HeraldryAttribution attribution = new HeraldryAttribution(style, fields);
            validate(attribution);
            destination.put(id, attribution);
        }
    }
    public static HeraldryLibrary load(List<? extends FreeColDataFile> layers) throws IOException {
        return load(layers, null);
    }
    public static HeraldryLibrary load(List<? extends FreeColDataFile> layers, ResourceMapping registered) throws IOException {
        Properties[] files = {new Properties(), new Properties(), new Properties()};
        String[] names = {"definitions.properties", "flags.properties", "coats-of-arms.properties"};
        ResourceMapping mapping = registered == null ? new ResourceMapping() : registered;
        boolean found = false;
        Map<String, String[]> owners = new java.util.LinkedHashMap<>();
        final String[] kinds = {"definition", "flag", "arms"};
        Map<String, String> origins = new TreeMap<>();
        Set<String> overridden = new TreeSet<>();
        for (FreeColDataFile layer : layers) {
            final String modId = (layer instanceof net.sf.freecol.common.io.FreeColModFile)
                ? ((net.sf.freecol.common.io.FreeColModFile)layer).getId() : null;
            List<Map<String, String>> before = new ArrayList<>();
            for (int i = 0; i < files.length; i++) before.add(groups(files[i], i == 0));
            if (registered == null) mapping.addAll(layer.getResourceMapping(
                key -> key.startsWith(CHARGE_PREFIX) || key.startsWith(ORDINARY_PREFIX) || key.startsWith(DIVISION_PREFIX) || key.startsWith(SPLIT_PREFIX)
                    || key.startsWith("image.heraldry.mask.") || key.startsWith("heraldry.division.") || key.startsWith(COLOR_PREFIX)));
            for (int i = 0; i < names.length; i++) {
                try (var stream = layer.getInputStream("heraldry/" + names[i])) {
                    Properties overrides = new Properties();
                    overrides.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
                    // Mod overrides replace an individual definition/attribution
                    // as a whole; stale charges/fields from a parent cannot leak in.
                    Set<String> replace = new TreeSet<>();
                    for (String key : overrides.stringPropertyNames()) if (key.contains(".")) replace.add(i == 0 ? definitionId(key) : key.substring(0, key.indexOf('.')));
                    final boolean definitionsFile = i == 0;
                    files[i].keySet().removeIf(k -> !k.equals("tinctures") && (definitionsFile
                        ? replace.contains(definitionId(k.toString()))
                        : replace.stream().anyMatch(id -> k.toString().startsWith(id + "."))));
                    files[i].putAll(overrides);
                    found = true;
                } catch (java.io.FileNotFoundException ex) { /* optional in rules/mod layers */ }
            }
            // A layer's nation settings override its own and earlier attributions.
            net.sf.freecol.common.io.NationSettings.heraldry(layer, files[1], files[2], owners);
            for (int i = 0; i < files.length; i++) {
                Map<String, String> after = groups(files[i], i == 0);
                for (Map.Entry<String, String> e : after.entrySet()) {
                    String old = before.get(i).get(e.getKey());
                    if (e.getValue().equals(old)) continue;
                    String key = kinds[i] + ":" + e.getKey();
                    if (modId == null) {
                        origins.remove(key); overridden.remove(key);
                    } else {
                        origins.put(key, modId);
                        if (old != null) overridden.add(key);
                    }
                }
            }
        }
        if (!found) throw new IOException("No heraldry catalog found");
        HeraldryLibrary result = new HeraldryLibrary(files[0], files[1], files[2], mapping);
        result.nationOwners = owners;
        result.origins = origins;
        result.overridden = overridden;
        var settings = net.sf.freecol.common.io.NationSettings.load(layers);
        Map<String, Color> nationColors = new TreeMap<>();
        for (String id : settings.ids()) {
            String color = settings.get(id).getProperty("color");
            if (color != null) nationColors.put(id, Color.decode(color.trim()));
        }
        result.nationColors = nationColors;
        return result;
    }
    private String digest(boolean includeAttributions) {
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            for (Properties properties : includeAttributions ? new Properties[] {definitionsSource, flagsSource, armsSource}
                    : new Properties[] {definitionsSource}) {
                hash.update((byte)0);
                for (String key : new TreeSet<>(properties.stringPropertyNames()))
                    hash.update((key + "=" + properties.getProperty(key) + "\n").getBytes(StandardCharsets.UTF_8));
            }
            colors.forEach((key, color) -> hash.update((key + "=" + color.getRGB() + "\n").getBytes(StandardCharsets.UTF_8)));
            Map<String,ImageResource> assets = new TreeMap<>();
            for (String form : List.of("flag", "shield", "shield_shape")) {
                String key = "image.heraldry.mask." + form;
                ImageResource mask = resources.getImageResource(key);
                if (mask != null) assets.put(key, mask);
            }
            for (String id : List.of("plain", "per_pale", "per_fess", "quartered")) {
                ImageResource split = splitResource(id);
                if (split != null) assets.put(SPLIT_PREFIX + id, split);
            }
            definitions.values().forEach(d -> {
                for(HeraldryCharge c:d.charges) {
                    String key=(isOrdinary(c.resource)?ORDINARY_PREFIX:CHARGE_PREFIX)+c.resource;
                    assets.put(key,chargeResource(c.resource));
                    hash.update((key+(isOrdinary(c.resource)?ordinaryColorCount(c.resource):chargeColorCount(c.resource))).getBytes(StandardCharsets.UTF_8));
                }
                ImageResource division=divisionResource(d.division);
                if(division!=null) {
                    assets.put(DIVISION_PREFIX+d.division,division);
                    hash.update((d.division+":colors="+divisionColorCount(d.division)).getBytes(StandardCharsets.UTF_8));
                }
            });
            for (var entry : assets.entrySet()) {
                String key=entry.getKey(),id=key.substring(key.lastIndexOf('.')+1);
                ImageResource resource=entry.getValue();
                hash.update(key.getBytes(StandardCharsets.UTF_8));
                String digest = chargeDigests.get(key);
                if (digest == null) {
                    MessageDigest asset = MessageDigest.getInstance("SHA-256");
                    try (InputStream stream = resource.getResourceLocator().toURL().openStream()) {
                        byte[] buffer = new byte[8192]; int n;
                        while ((n = stream.read(buffer)) != -1) asset.update(buffer, 0, n);
                    } catch (IOException ex) {
                        java.net.URI locator = resource.getResourceLocator();
                        String path = "file".equalsIgnoreCase(locator.getScheme()) ? Path.of(locator).toString() : locator.toString();
                        List<String> users = new ArrayList<>();
                        definitions.values().stream().filter(d -> d.division.equals(id) || d.charges.stream().anyMatch(c -> c.resource.equals(id)))
                            .forEach(d -> users.add(d.id));
                        throw new IllegalArgumentException("Could not read heraldic " + (key.startsWith(CHARGE_PREFIX)?"charge":"ordinary") + " '" + id + "'."
                            + "\nFile: " + path + "\nResource mapping: " + key
                            + "\nUsed by design(s): " + String.join(", ", users)
                            + "\nCheck that the file exists and its filename matches the resource mapping."
                            + "\nReason: " + ex.getMessage(), ex);
                    }
                    StringBuilder encoded = new StringBuilder();
                    for (byte value : asset.digest()) encoded.append(String.format("%02x", value & 255));
                    digest = encoded.toString(); chargeDigests.put(key, digest);
                }
                hash.update(digest.getBytes(StandardCharsets.UTF_8));
            }
            StringBuilder result = new StringBuilder();
            for (byte value : hash.digest()) result.append(String.format("%02x", value & 255));
            return result.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalArgumentException("Could not calculate heraldry fingerprint: SHA-256 is unavailable.", ex);
        }
    }
    /** Deterministic UTF-8 output; atomic replacement on supported file systems. */
    public static void save(Path path, Properties properties) throws IOException {
        saveBytes(path, serialize(properties));
    }
    private static byte[] serialize(Properties properties) {
        StringBuilder text = new StringBuilder("# FreeCol heraldry\n");
        for (String key : new TreeSet<>(properties.stringPropertyNames()))
            text.append(escape(key)).append('=').append(escape(properties.getProperty(key))).append('\n');
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static void saveBytes(Path path, byte[] bytes) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        Path temporary = Files.createTempFile(path.toAbsolutePath().getParent(), ".heraldry-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
    /**
     * Save only what this catalog changes relative to the layers below
     * it: new and changed entries, and "id.deleted=true" for entries it
     * removes.  Used for a mod, so that it does not copy the base game.
     *
     * @param directory The heraldry folder of the mod.
     * @param parent The catalog of the layers below, or null to save all.
     * @exception IOException if the files can not be written.
     */
    public void saveCatalog(Path directory, HeraldryLibrary parent) throws IOException {
        if (parent == null) { saveCatalog(directory); return; }
        Properties d = difference(definitionsSource, parent.definitionsSource, true);
        String tinctures = definitionsSource.getProperty("tinctures");
        if (tinctures != null && !tinctures.equals(parent.definitionsSource.getProperty("tinctures")))
            d.setProperty("tinctures", tinctures);
        HeraldryLibrary reduced = new HeraldryLibrary(this, d,
            difference(flagsSource, parent.flagsSource, false),
            difference(armsSource, parent.armsSource, false));
        reduced.saveCatalog(directory);
    }

    /** The entries of {@code mine} that differ from {@code below}. */
    private static Properties difference(Properties mine, Properties below, boolean definitions) {
        Map<String, String> a = groups(mine, definitions), b = groups(below, definitions);
        Properties result = new Properties();
        for (String key : mine.stringPropertyNames()) {
            if (key.equals("tinctures") || !key.contains(".")) continue;
            String id = definitions ? definitionId(key) : key.substring(0, key.indexOf('.'));
            if (!a.get(id).equals(b.get(id))) result.setProperty(key, mine.getProperty(key));
        }
        for (String id : b.keySet()) {
            if (!a.containsKey(id)) result.setProperty(id + ".deleted", "true");
        }
        return result;
    }

    /** A catalog for saving only: the given sources, no validation. */
    private HeraldryLibrary(HeraldryLibrary template, Properties definitions, Properties flags, Properties arms) {
        this.resources = template.resources;
        this.chargeDigests = template.chargeDigests;
        this.definitionsSource = definitions; this.flagsSource = flags; this.armsSource = arms;
        this.nationOwners = template.nationOwners;
        this.renderFingerprint = null; this.fingerprint = null;
    }

    /** Stage all three files first; roll back already replaced files if a commit fails. */
    public void saveCatalog(Path directory) throws IOException {
        Map<Path,Path> staged = new java.util.LinkedHashMap<>();
        Map<Path,byte[]> previous = new java.util.LinkedHashMap<>();
        List<Path> committed = new ArrayList<>();
        Files.createDirectories(directory);
        Map<Path, byte[]> contents = new java.util.LinkedHashMap<>();
        Properties flagsOwn = copy(flagsSource), armsOwn = copy(armsSource);
        // Nation-owned attributions go back into nations/<nation>.properties.
        Path nationsDir = directory.toAbsolutePath().getParent().resolve(net.sf.freecol.common.io.NationSettings.FOLDER);
        Map<Path, Map<String, String>> nationEdits = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, String[]> e : nationOwners.entrySet()) {
            boolean shield = e.getKey().startsWith("arms:");
            String id = e.getKey().substring(5);
            Path nationFile = nationsDir.resolve(e.getValue()[0] + ".properties");
            // Not in this directory's layer (e.g. a mod's nation): keep it here.
            if (!Files.exists(nationFile)) continue;
            Properties source = shield ? armsOwn : flagsOwn;
            String style = source.getProperty(id + ".style");
            source.keySet().removeIf(k -> k.toString().startsWith(id + "."));
            if (style == null) continue;
            List<String> fields = new ArrayList<>();
            for (int i = 1; (shield ? armsSource : flagsSource).getProperty(id + ".field." + i) != null; i++)
                fields.add((shield ? armsSource : flagsSource).getProperty(id + ".field." + i));
            nationEdits.computeIfAbsent(nationFile,
                k -> new java.util.LinkedHashMap<>()).put(e.getValue()[1], style + ":" + String.join(",", fields));
        }
        contents.put(directory.resolve("definitions.properties"), serialize(definitionsSource));
        contents.put(directory.resolve("flags.properties"), serialize(flagsOwn));
        contents.put(directory.resolve("coats-of-arms.properties"), serialize(armsOwn));
        for (Map.Entry<Path, Map<String, String>> e : nationEdits.entrySet()) {
            contents.put(e.getKey(), setKeys(Files.readAllBytes(e.getKey()), e.getValue()));
        }
        try {
            for (Map.Entry<Path, byte[]> c : contents.entrySet()) {
                Path target = c.getKey();
                previous.put(target, Files.exists(target) ? Files.readAllBytes(target) : null);
                Path temporary = Files.createTempFile(target.getParent(),".heraldry-commit-",".tmp");
                staged.put(target,temporary);Files.write(temporary,c.getValue());
            }
            for (var entry : staged.entrySet()) {
                try { Files.move(entry.getValue(),entry.getKey(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException ex) { Files.move(entry.getValue(),entry.getKey(),StandardCopyOption.REPLACE_EXISTING); }
                committed.add(entry.getKey());
            }
        } catch (IOException failure) {
            Collections.reverse(committed);
            for (Path target : committed) try {
                byte[] original = previous.get(target);
                if (original == null) Files.deleteIfExists(target); else saveBytes(target,original);
            } catch (IOException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        } finally { for (Path temporary : staged.values()) Files.deleteIfExists(temporary); }
    }
    /** Replace or append "key = value" lines, keeping all other text as is. */
    private static byte[] setKeys(byte[] original, Map<String, String> values) {
        String text = new String(original, StandardCharsets.UTF_8);
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(java.util.Arrays.asList(text.split("\r?\n", -1)));
        if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
        for (Map.Entry<String, String> v : values.entrySet()) {
            String line = v.getKey() + " = " + v.getValue();
            java.util.regex.Pattern key = java.util.regex.Pattern.compile(
                "^\\s*" + java.util.regex.Pattern.quote(v.getKey()) + "\\s*[=:].*");
            boolean done = false;
            for (int i = 0; i < lines.size(); i++) {
                if (key.matcher(lines.get(i)).matches()) { lines.set(i, line); done = true; break; }
            }
            if (!done) lines.add(line);
        }
        return (String.join(nl, lines) + nl).getBytes(StandardCharsets.UTF_8);
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r")
            .replace("\t", "\\t").replace("=", "\\=").replace(":", "\\:").replace(" ", "\\ ");
    }
}
