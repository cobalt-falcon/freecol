/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.i18n.Messages;


/**
 * A named combination of mods: supplied with the game in data/mod-presets.xml,
 * or the player's own, in a file of the same form in the user config directory.
 */
public final class ModPreset {

    private static final Logger logger = Logger.getLogger(ModPreset.class.getName());

    /** The file with the presets, in the data and user config directories. */
    public static final String FILE_NAME = "mod-presets.xml";

    private static final String LIST_TAG = "modPresets";
    private static final String PRESET_TAG = "modPreset";
    private static final String MODS_TAG = "mods";
    private static final String NAME_TAG = "name";

    private final String id, name;
    private final List<String> mods;
    /** Did the player make this preset? */
    private final boolean own;


    public ModPreset(String id, String name, List<String> mods) {
        this(id, name, mods, false);
    }

    private ModPreset(String id, String name, List<String> mods, boolean own) {
        this.id = id;
        this.name = name;
        this.mods = List.copyOf(mods);
        this.own = own;
    }


    public String getId() {
        return this.id;
    }

    /**
     * Did the player make this preset?
     *
     * @return False if it is supplied with the game.
     */
    public boolean isOwn() {
        return this.own;
    }

    /**
     * Get the mods of this preset.
     *
     * @return The mod identifiers, in load order.
     */
    public List<String> getMods() {
        return this.mods;
    }

    /**
     * Get the name to show.
     *
     * @return The name the player gave, or for a supplied preset the translated
     *     name if there is one, else that in the file.
     */
    public String getDisplayName() {
        if (this.own) return this.name;
        final String key = "mods.preset." + this.id;
        return (Messages.containsKey(key)) ? Messages.message(key)
            : (this.name == null) ? this.id : this.name;
    }

    /**
     * Is a selection of mods exactly this preset?
     *
     * @param selected The identifiers of the mods, in load order.
     * @return True if they are the same mods in the same order.
     */
    public boolean matches(List<String> selected) {
        return this.mods.equals(selected);
    }

    /**
     * Read the presets.
     *
     * @param file The {@code File} to read.
     * @return The presets, empty if the file is missing or not readable.
     */
    public static List<ModPreset> read(File file) {
        final List<ModPreset> ret = new ArrayList<>();
        try {
            parse(file, false, ret);
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not read mod presets: " + file, ex);
        }
        return ret;
    }

    private static void parse(File file, boolean own, List<ModPreset> ret)
        throws IOException {
        if (!file.exists()) return;
        try (FreeColXMLReader xr = new FreeColXMLReader(file)) {
            xr.nextTag();
            while (xr.moreTags()) {
                final String tag = xr.getLocalName();
                final String id = xr.readId();
                final String mods = xr.getAttribute(MODS_TAG, "").strip();
                if (id == null) {
                    logger.warning("A mod preset without id in " + file);
                } else {
                    final List<String> ids = new ArrayList<>();
                    for (String m : mods.split("[\\s,]+")) {
                        if (m.isEmpty() || ModManifest.isInBase(m)) continue;
                        final FreeColModFile mod = FreeColModFile.getFreeColModFile(m);
                        ids.add((mod == null) ? m : mod.getId()); // May be replaced
                    }
                    ret.add(new ModPreset(id, xr.getAttribute(NAME_TAG, (own) ? id : null),
                        ids, own));
                }
                xr.closeTag(tag);
            }
        } catch (XMLStreamException|RuntimeException ex) {
            throw new IOException("Not readable: " + file, ex);
        }
    }

    private static File getOwnFile() {
        return new File(FreeColDirectories.getUserConfigDirectory(), FILE_NAME);
    }

    /**
     * Get all presets of the player, also those with a mod that is not installed.
     *
     * @return The presets, in the order of the file.
     */
    public static List<ModPreset> getOwnPresets() {
        final List<ModPreset> ret = new ArrayList<>();
        try {
            parse(getOwnFile(), true, ret);
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not read own mod presets", ex);
        }
        return ret;
    }

    /**
     * Save a preset of the player, in the place of one with the same name.
     *
     * @param name The name.
     * @param mods The mod identifiers, in load order.
     * @exception IOException if the file can not be read or written.
     */
    public static void saveOwn(String name, List<String> mods) throws IOException {
        final ModPreset preset = new ModPreset(name, name, mods, true);
        changeOwn(list -> {
                final int at = indexOf(list, name);
                if (at < 0) list.add(preset); else list.set(at, preset);
            });
    }

    /**
     * Rename a preset of the player.
     *
     * @param name The present name.
     * @param newName The new name.
     * @exception IOException if the file can not be read or written.
     */
    public static void renameOwn(String name, String newName) throws IOException {
        changeOwn(list -> list.replaceAll(p -> (!p.name.equals(name)) ? p
                : new ModPreset(newName, newName, p.mods, true)));
    }

    /**
     * Delete a preset of the player.
     *
     * @param name The name.
     * @exception IOException if the file can not be read or written.
     */
    public static void deleteOwn(String name) throws IOException {
        changeOwn(list -> list.removeIf(p -> p.name.equals(name)));
    }

    private static int indexOf(List<ModPreset> list, String name) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name.equalsIgnoreCase(name)) return i;
        }
        return -1;
    }

    /** Change the player's file; one that can not be read is left alone. */
    private static void changeOwn(Consumer<List<ModPreset>> change) throws IOException {
        final File file = getOwnFile();
        final List<ModPreset> list = new ArrayList<>();
        parse(file, true, list);
        change.accept(list);
        final File temp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp);
             FreeColXMLWriter xw = new FreeColXMLWriter(out, null, true)) {
            xw.writeStartDocument("UTF-8", "1.0");
            xw.writeStartElement(LIST_TAG);
            for (ModPreset p : list) {
                xw.writeStartElement(PRESET_TAG);
                xw.writeAttribute("id", p.id);
                xw.writeAttribute(NAME_TAG, p.name);
                xw.writeAttribute(MODS_TAG, String.join(" ", p.mods));
                xw.writeEndElement();
            }
            xw.writeEndElement();
            xw.writeEndDocument();
            xw.flush();
        } catch (XMLStreamException ex) {
            throw new IOException("Not writable: " + temp, ex);
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Get the presets that can be used with the installed mods.
     *
     * @return The supplied presets, then those of the player.
     */
    public static List<ModPreset> getPresets() {
        final List<ModPreset> ret
            = read(new File(FreeColDirectories.getDataDirectory(), FILE_NAME));
        ret.addAll(getOwnPresets());
        ret.removeIf(p -> p.getMods().stream()
            .anyMatch(m -> FreeColModFile.getFreeColModFile(m) == null)
            // Two overhauls can not be active together
            || p.getMods().stream().map(FreeColModFile::getFreeColModFile)
                .filter(FreeColModFile::isStandaloneOverhaul).count() > 1);
        return ret;
    }
}
