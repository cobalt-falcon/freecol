package net.sf.freecol.common.io;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Ordered, versioned mod requirements shared by saves and network games. */
public final class ModManifest {
    public static final String ATTRIBUTE = "modManifest";

    /** Mods that became a part of the game itself; older saves name them. */
    private static final Set<String> IN_BASE = Set.of("frontier"); // 1.3.0alpha6

    private ModManifest() {}

    /**
     * Did a mod become a part of the game, so that it is not needed?
     *
     * @param id The identifier of the mod.
     * @return True unless a mod of that name is installed after all.
     */
    public static boolean isInBase(String id) {
        return IN_BASE.contains(id) && FreeColModFile.getFreeColModFile(id) == null;
    }

    /** The requirements of a manifest without what is part of the game now. */
    private static String[] items(String manifest) {
        return java.util.Arrays.stream(manifest.split(","))
            .filter(item -> !isInBase(item.split("@")[0])).toArray(String[]::new);
    }

    public static boolean validToken(String value) {
        return value != null && value.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}");
    }

    public static String encode(List<FreeColModFile> mods) {
        String result = mods.stream().map(m -> m.getId() + "@" + m.getVersion())
            .collect(Collectors.joining(","));
        validate(result);
        return result;
    }

    public static void validate(String manifest) {
        if (manifest == null || manifest.isEmpty()) return;
        if (manifest.length() > 32768) throw new IllegalArgumentException("Mod manifest is too large");
        Set<String> seen = new HashSet<>();
        for (String item : manifest.split(",", -1)) {
            String[] parts = item.split("@", -1);
            if (parts.length != 2 || !validToken(parts[0]) || !validToken(parts[1])
                    || !seen.add(parts[0]))
                throw new IllegalArgumentException("Invalid mod requirement: " + item);
        }
    }

    /**
     * Name the mods that took the place of older ones.
     *
     * @param manifest The manifest of a saved game or map.
     * @return The manifest with every replaced mod by its present name.
     */
    public static String current(String manifest) {
        validate(manifest);
        if (manifest == null || manifest.isEmpty()) return manifest;
        return java.util.Arrays.stream(items(manifest)).map(item -> {
                FreeColModFile mod = FreeColModFile.getFreeColModFile(item.split("@")[0]);
                return (mod != null && mod.replaces(item))
                    ? mod.getId() + "@" + mod.getVersion() : item;
            }).distinct().collect(Collectors.joining(","));
    }

    /** Resolve everything before changing the client's active resources. */
    public static List<FreeColModFile> resolve(String manifest) {
        List<String> problems = problems(manifest);
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join("\n", problems));
        }
        List<FreeColModFile> result = new ArrayList<>();
        if (manifest == null || manifest.isEmpty()) return result;
        for (String item : items(manifest)) {
            result.add(FreeColModFile.getFreeColModFile(item.split("@")[0]));
        }
        return result;
    }

    /**
     * What keeps the mods of a manifest from being used, one readable
     * line per mod.
     *
     * @param manifest The manifest ("id@version,...").
     * @return The problems, empty if every mod is installed as required.
     */
    public static List<String> problems(String manifest) {
        validate(manifest);
        List<String> result = new ArrayList<>();
        if (manifest == null || manifest.isEmpty()) return result;
        for (String item : items(manifest)) {
            String[] parts = item.split("@");
            FreeColModFile mod = FreeColModFile.getFreeColModFile(parts[0]);
            if (mod == null) {
                result.add(text("mods.problem.missing",
                        "%mod% (version %version%) is not installed.",
                        "%mod%", parts[0], "%version%", parts[1]));
                continue;
            }
            final FreeColModFile onDisk;
            try { onDisk = new FreeColModFile(new java.io.File(mod.getPath())); }
            catch (java.io.IOException ex) {
                result.add(text("mods.problem.unreadable",
                        "%mod% can not be read.", "%mod%", parts[0]));
                continue;
            }
            if (onDisk.replaces(item)) continue;
            if (!parts[0].equals(onDisk.getId())) {
                result.add(text("mods.problem.changed",
                        "%mod%: the installed mod has another identifier.",
                        "%mod%", parts[0]));
            } else if (!parts[1].equals(onDisk.getVersion())) {
                result.add(text("mods.problem.version",
                        "%mod%: version %required% is needed, version %installed% is installed.",
                        "%mod%", onDisk.getDisplayName() + " (" + parts[0] + ")",
                        "%required%", parts[1], "%installed%", onDisk.getVersion()));
            }
        }
        return result;
    }

    /** A readable list "Name version, ..." of mods. */
    public static String describe(List<FreeColModFile> mods) {
        return mods.stream().map(m -> m.getDisplayName() + " " + m.getVersion())
            .collect(Collectors.joining(", "));
    }

    /** Localized text, with an English fallback when no messages are loaded. */
    private static String text(String key, String english, String... names) {
        String result = net.sf.freecol.common.i18n.Messages.containsKey(key)
            ? net.sf.freecol.common.i18n.Messages.message(key) : english;
        for (int i = 0; i + 1 < names.length; i += 2) {
            result = result.replace(names[i], names[i + 1]);
        }
        return result;
    }
}
