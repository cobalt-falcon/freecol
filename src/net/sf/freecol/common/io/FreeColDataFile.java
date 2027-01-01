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

package net.sf.freecol.common.io;

import static net.sf.freecol.common.util.StringUtils.join;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.TreeSet;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLConnection;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;

import net.sf.freecol.common.MemoryManager;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.Resource;
import net.sf.freecol.common.resources.ResourceFactory;
import net.sf.freecol.common.resources.ResourceMapping;
import net.sf.freecol.common.util.LogBuilder;


/**
 * Support for reading a FreeCol data file. The data file
 * is either a ZIP-file or a directory containing certain files.
 */
public class FreeColDataFile {

    private static final Logger logger = Logger.getLogger(FreeColDataFile.class.getName());

    protected static final String ZIP_FILE_EXTENSION = "zip";

    /** A fake URI scheme for resources delegating to other resources. */
    private static final String resourceScheme = "resource:";

    /** The file this object represents. */
    private final File file;
    private final boolean directory;
    private final URI containerURI;

    /**
     * A prefix string for the jar-entries (only if {@link #file} is
     * a ZIP-file).
     */
    private final String jarDirectory;


    /**
     * Opens the given file for reading.
     *
     * @param file The file to be read.
     * @exception IOException if the file does not exist.
     */
    public FreeColDataFile(File file) throws IOException {
        if (!file.exists()) {
            throw new IOException("File " + file.getName() + " does not exist");
        }
        this.file = file;
        this.directory = file.isDirectory();
        this.containerURI = file.toURI();
        this.jarDirectory = directory ? null
            : findJarDirectory(file);
    }

    /**
     * Finds the directory within the zip-file in case the data file
     * has been renamed.
     *
     * @param file The zip-file.
     * @return The name of the base directory in the zip-file or null on error.
     */
    private static String findJarDirectory(File file) {
        try (
            JarFile jf = new JarFile(file);
        ) {
            final JarEntry entry = jf.entries().nextElement();
            final String en = entry.getName();
            final int index = en.lastIndexOf('/');
            String name = "";
            if (index > 0) {
                name = en.substring(0, index + 1);
            }
            return name;
        } catch (IOException ioe) {
            logger.warning("Failed to create jar file: " + file.getName());
        }
        return null;
    }

    /**
     * Get a URI to access a resource through.
     *
     * @param name A name with special prefixes to convert to the URI.
     * @return A {@code URI}, or null if none found.
     */
    protected URI getURI(String name) {
        try {
            if (name.startsWith("urn:")) {
                try {
                    return new URI(name);
                } catch (URISyntaxException e) {
                    logger.log(Level.WARNING, "Resource creation failure with: "
                        + name, e);
                    return null;
                }
            } else if (directory) {
                // Resource paths are files. File.toURI() would ask Windows
                // whether each individual PNG is a directory, thousands of
                // redundant filesystem queries while registering resources.
                return containerURI.resolve(new URI(null, null, name.replace('\\', '/'), null));
            } else {
                String entry = new URI(null, null, jarDirectory + name, null).getRawPath();
                return URI.create("jar:" + containerURI.toASCIIString() + "!/" + entry);
            }
        } catch (URISyntaxException e) {
            logger.log(Level.WARNING, "Failed to lookup: " + file + "/" + name,
                       e);
            return null;
        }
    }

    /**
     * Gets an input stream for the specified resource.
     *
     * @param filename The filename of a resource within this
     *     collection of data.  If this object represents a directory
     *     then the provided filename should be relative towards the
     *     path of the directory.  In case of a compressed archive it
     *     should be the path within the archive.
     * @return An {@code InputStream} to read the resource with.
     * @exception IOException if an error occurs
     */
    public BufferedInputStream getInputStream(String filename) throws IOException {
        final URLConnection connection = getURI(filename).toURL()
            .openConnection();
        connection.setDefaultUseCaches(false);
        return new BufferedInputStream(connection.getInputStream());
    }

    /**
     * Creates a {@code ResourceMapping} from the available resource files.
     *
     * @return A {@code ResourceMapping} or {@code null}
     *     there is no resource mapping file.
     */
    public ResourceMapping getResourceMapping() {
        return getResourceMapping(key -> true);
    }

    /** Load a resource subset through the normal resolver, including its local aliases.
     * Dedicated services need not scan terrain pyramids or unrelated audio/images. */
    public ResourceMapping getResourceMapping(java.util.function.Predicate<String> include) {
        final LogBuilder lb = new LogBuilder(64);
        lb.add("Resource mappings:");
        lb.mark();
        final Properties properties = readResourcesProperties(lb);
        if (properties == null) {
            return null;
        }
        Set<String> selected = new HashSet<>();
        for (String key : properties.stringPropertyNames()) if (include.test(key)) selected.add(key);
        boolean expanded;
        do {
            expanded = false;
            for (String key : new ArrayList<>(selected)) {
                String value = properties.getProperty(key);
                if (value != null && value.startsWith(resourceScheme)) {
                    String dependency = value.substring(resourceScheme.length());
                    if (!properties.containsKey(dependency) && properties.containsKey(dependency + ".r0")) dependency += ".r0";
                    if (properties.containsKey(dependency) && selected.add(dependency)) expanded = true;
                }
            }
        } while (expanded);
        properties.keySet().removeIf(key -> !selected.contains(key.toString()));

        final ResourceMapping rc = new ResourceMapping();
        final List<String> virtualResources = handleResources(properties, rc);
        handleVirtualResources(virtualResources, lb, properties, rc);
        
        if (lb.grew()) lb.log(logger, Level.FINE);
        return rc;
    }

    /**
     * Handles loading of all resources defined in {@code properties}.
     * 
     * This method also handles alternate variations and sizes.
     *  
     * @param properties The resources to be loaded.
     * @param rc The output object where resolved resources should be placed.
     * @return A list of keys that are virtual resources, that is a link to
     *      another resource. Virtual resources are used by mods when the
     *      author wants to reuse graphics that are defined in other FreeCol
     *      data files.
     */
    private List<String> handleResources(final Properties properties, ResourceMapping rc) {
        final ResourceFactory resourceFactory = new ResourceFactory();
        final List<String> virtualResources = new ArrayList<>();
        final Map<Path, List<Path>> directoryEntries = new HashMap<>();
        final Set<URI> extendedImages = new HashSet<>();
        final Enumeration<?> pn = properties.propertyNames();
        while (pn.hasMoreElements()) {
            final String key = (String) pn.nextElement();
            
            /*
             * We are stripping ".r0" from the end of keys in order to
             * support old keys where the variant was listed in
             * resources.properties.
             */
            final String updatedKey = stripEnding(key, ".r0");
            String value = properties.getProperty(key);
            if ((key.startsWith("image.heraldry.division.") || key.startsWith("image.heraldry.ordinary.") || key.startsWith("image.heraldry.split.") || (key.startsWith("image.heraldry.charge.") && value.contains("|")))) {
                String[] parts = value.split("\\|", -1);
                if (parts.length != 2 || !parts[1].trim().matches(key.startsWith("image.heraldry.charge.") ? "[0-5]" : "[1-5]"))
                    throw new IllegalArgumentException("Heraldic SVG resource requires SVG|colour-count (charges 0-5, other fields 1-5): " + key + "=" + value);
                String category = key.startsWith("image.heraldry.division.") ? "division"
                    : key.startsWith("image.heraldry.ordinary.") ? "ordinary"
                    : key.startsWith("image.heraldry.charge.") ? "charge" : "split";
                String metadata = "heraldry." + category + ".colors." + key.substring(("image.heraldry." + category + ".").length());
                handleNormalResource(resourceFactory, rc, metadata, "\"" + parts[1].trim() + "\"", directoryEntries, extendedImages);
                value = parts[0].trim();
            }
            
            if (value.startsWith(resourceScheme)) {
                virtualResources.add(updatedKey);
            } else {
                handleNormalResource(resourceFactory, rc, key, value, directoryEntries, extendedImages);
            }
        }
        return virtualResources;
    }

    private void handleNormalResource(ResourceFactory resourceFactory, ResourceMapping rc, final String key, final String value,
            Map<Path, List<Path>> directoryEntries, Set<URI> extendedImages) {
        final URI uri = getURI(value);
        if (uri == null) {
            return;
        }
        
        /*
         * The caching key should be (and only be) the same when it's the
         * same actual resource data (for example, the same image file).
         * 
         * Please note that the key is not suitable for a caching key,
         * since the resource might get replaced by a mod.
         */
        final String cachingKey = uri.toString();
        final Resource resource = resourceFactory.createResource(key, cachingKey, uri);
        
        /*
         * Rivers need new keys in order to support variations.
         */
        final boolean supportsVariations = !key.contains(".improvement.river.");
        
        if (resource instanceof ImageResource && supportsVariations && extendedImages.add(uri)) {
            final ImageResource imageResource = (ImageResource) resource;
            extendWithAdditionalSizesAndVariations(resourceFactory, imageResource, value, directoryEntries);
        }
        
        if (resource != null) {
            rc.add(key, resource);
        }
    }

    private void handleVirtualResources(List<String> virtualResources, final LogBuilder lb, final Properties properties, ResourceMapping rc) {
        boolean progress = true;
        List<String> miss = new ArrayList<>();
        while (progress && !virtualResources.isEmpty()) {
            miss.clear();
            progress = false;
            while (!virtualResources.isEmpty()) {
                final String key = virtualResources.remove(0);
                /*
                 * We are stripping ".r0" from the end of keys in order to
                 * support old keys where the variant was listed in
                 * resources.properties.
                 */
                final String updatedKey = stripEnding(key, ".r0");
                
                final String value = properties.getProperty(key)
                    .substring(resourceScheme.length());
                if (!rc.duplicateResource(value, updatedKey)) {
                    miss.add(key);
                } else {
                    progress = true;
                }
            }
            virtualResources.addAll(miss);
        }
        if (!virtualResources.isEmpty()) {
            lb.add(", could not resolve virtual resource/s: ",
                   join(" ", virtualResources));
            // Perhaps it is in the data this gets added to
            for (String key : virtualResources) {
                rc.addLink(stripEnding(key, ".r0"), properties.getProperty(key)
                    .substring(resourceScheme.length()));
            }
        }
    }

    /**
     * Read all general resource declarations, followed by the applicable locale overlays.
     * This reads declarations only, without loading images, fonts or other resource data.
     */
    public Properties getResourceProperties() throws IOException {
        return getResourceProperties(Locale.getDefault());
    }

    public Properties getResourceProperties(Locale locale) throws IOException {
        return readResourceProperties(locale, new LogBuilder(64));
    }

    /**
     * List the regular files directly inside a folder of this data file,
     * for directories and packaged (zip/jar) data files alike.
     *
     * @param folder The folder, relative to the data root, e.g. "nations".
     * @return The file names (without folder), sorted; empty if absent.
     */
    public List<String> listFiles(String folder) {
        List<String> names = new ArrayList<>();
        try {
            if (directory) {
                Path parent = file.toPath().resolve(folder);
                if (!Files.isDirectory(parent)) return names;
                try (Stream<Path> entries = Files.list(parent)) {
                    entries.filter(Files::isRegularFile)
                        .forEach(path -> names.add(path.getFileName().toString()));
                }
            } else {
                String prefix = jarDirectory + folder + "/";
                try (JarFile archive = new JarFile(file)) {
                    archive.stream().filter(entry -> !entry.isDirectory()).forEach(entry -> {
                        String name = entry.getName();
                        if (name.startsWith(prefix) && name.indexOf('/', prefix.length()) < 0)
                            names.add(name.substring(prefix.length()));
                    });
                }
            }
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not list " + folder + " in " + file, ex);
        }
        java.util.Collections.sort(names);
        return names;
    }

    /** Discover only immediate root and localization files, also inside packaged mods. */
    private Set<String> resourcePropertyFiles() throws IOException {
        Set<String> names = new TreeSet<>();
        if (directory) {
            for (String folder : new String[] { "", "localization" }) {
                Path parent = file.toPath().resolve(folder);
                if (!Files.isDirectory(parent)) continue;
                try (Stream<Path> entries = Files.list(parent)) {
                    entries.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".properties"))
                        .forEach(path -> names.add((folder.isEmpty() ? "" : folder + "/")
                            + path.getFileName()));
                }
            }
        } else {
            try (JarFile archive = new JarFile(file)) {
                archive.stream().filter(entry -> !entry.isDirectory()).forEach(entry -> {
                    String name = entry.getName();
                    if (!name.startsWith(jarDirectory)) return;
                    name = name.substring(jarDirectory.length());
                    if (name.endsWith(".properties") && (name.indexOf('/') < 0
                        || name.startsWith("localization/")
                        && name.indexOf('/', "localization/".length()) < 0)) names.add(name);
                });
            }
        }
        // Save metadata shares the root of a saved game, but does not
        // register resources (and must not become bogus images).  Texts
        // are in the strings folder, which is not read here.
        names.removeIf(name -> name.equals("savegame.properties"));
        return names;
    }

    private static final Set<String> resourceLanguages = resourceLanguageCodes();

    private static Set<String> resourceLanguageCodes() {
        Set<String> codes = new HashSet<>(java.util.Arrays.asList(Locale.getISOLanguages()));
        for (Locale locale : Locale.getAvailableLocales()) codes.add(locale.getLanguage());
        // Existing FreeCol bundles not included in every JRE's locale catalog.
        codes.add("arz");
        codes.add("grc");
        return codes;
    }

    /** Legacy resources_LANGUAGE files stay conditional; names such as resources_ui do not. */
    private static boolean legacyLocalizedResource(String name) {
        java.util.regex.Matcher match = java.util.regex.Pattern.compile(
            "resources_([a-z]{2,3})(?:[-_][A-Za-z0-9]+)*\\.properties").matcher(name);
        return match.matches() && resourceLanguages.contains(match.group(1));
    }

    private static void addLocaleId(Set<String> ids, String id) {
        if (!id.isEmpty()) {
            ids.add(id);
            ids.add(id.replace('_', '-').toLowerCase(Locale.ROOT));
        }
    }

    private static Set<String> resourceLocaleIds(Locale locale) {
        Set<String> ids = new LinkedHashSet<>();
        String language = locale.getLanguage();
        addLocaleId(ids, language);
        if (language.isEmpty()) return ids;
        String region = locale.getCountry(), script = locale.getScript(), variant = locale.getVariant();
        if (!region.isEmpty()) addLocaleId(ids, language + "_" + region);
        if (!script.isEmpty()) {
            addLocaleId(ids, language + "_" + script);
            if (!region.isEmpty()) addLocaleId(ids, language + "_" + script + "_" + region);
        }
        if (!variant.isEmpty()) {
            addLocaleId(ids, language + "_" + variant);
            String specific = language + (script.isEmpty() ? "" : "_" + script)
                + (region.isEmpty() ? "" : "_" + region);
            addLocaleId(ids, specific + "_" + variant);
        }
        return ids;
    }

    private Properties readResourceProperties(Locale locale, LogBuilder lb) throws IOException {
        Set<String> files = resourcePropertyFiles();
        Set<String> ordered = new LinkedHashSet<>();
        if (files.contains("resources.properties")) ordered.add("resources.properties");
        // Stable alphabetical order; locale files never leak into a different language.
        for (String name : files) {
            if (name.indexOf('/') < 0 && !legacyLocalizedResource(name)) ordered.add(name);
        }
        for (String id : resourceLocaleIds(locale)) {
            String legacy = "resources_" + id + ".properties";
            String localized = "localization/" + id + ".properties";
            if (files.contains(legacy)) ordered.add(legacy);
            if (files.contains(localized)) ordered.add(localized);
        }
        Properties result = new Properties();
        boolean nations = false;
        for (String name : ordered) {
            // Nation media (anthem, intro, monarch) follow the root declarations
            // and precede the locale overlays.
            if (!nations && name.startsWith("localization/") || !nations && name.startsWith("resources_")
                    && legacyLocalizedResource(name)) {
                result.putAll(NationSettings.resources(this, result.values()));
                nations = true;
            }
            try (InputStreamReader reader = new InputStreamReader(getInputStream(name), StandardCharsets.UTF_8)) {
                result.load(reader);
                lb.add(' ', file, '/', name, ":ok");
            }
        }
        if (!nations) result.putAll(NationSettings.resources(this, result.values()));
        return result;
    }

    private Properties readResourcesProperties(final LogBuilder lb) {
        try {
            return readResourceProperties(Locale.getDefault(), lb);
        } catch (IOException | IllegalArgumentException e) {
            logger.log(Level.WARNING, "ResourceMapping read exception: " + file, e);
            return null;
        }
    }

    private String stripEnding(String key, String ending) {
        return (key.endsWith(ending)) ? key.substring(0, key.length() - 3) : key;
    }
    
    private void extendWithAdditionalSizesAndVariations(ResourceFactory resourceFactory, ImageResource imageResource, String value, Map<Path, List<Path>> directoryEntries) {
        Map<URI, List<URI>> variationsWithAlternateSizes = findVariationsWithAlternateSizes(value, directoryEntries);
        // An unavailable directory or a non-file resource yields an empty map.
        // Map.of() rejects get(null), so do not query its null sentinel then.
        if (!variationsWithAlternateSizes.isEmpty()) {
            imageResource.addAlternativeResourceLocators(variationsWithAlternateSizes.get(null));
        }
        
        variationsWithAlternateSizes.entrySet()
            .stream()
            .filter(entry -> entry.getKey() != null)
            .forEach(entry -> {
                final ImageResource variationResource = (ImageResource) resourceFactory.createResource("", imageResource.getCachingKey(), entry.getKey());
                if (variationResource != null) {
                    variationResource.addAlternativeResourceLocators(entry.getValue());
                    imageResource.addVariation(variationResource);
                }
            });
    }

    private Map<URI, List<URI>> findVariationsWithAlternateSizes(String name, Map<Path, List<Path>> directoryEntries) {
        if (name.indexOf(".") <= 0) {
            return Map.of();
        }

        FileSystem fileSystem = null;
        try {
            final Path filePath;
            if (directory) {
                filePath = new File(file, name).toPath();
            } else {
                /*
                 * We can use JarEntry instead, if this solution causes problems. 
                 */
                fileSystem = FileSystems.newFileSystem(file.toPath(), (ClassLoader) null);
                filePath = fileSystem.getPath("/" + jarDirectory + name);
                directoryEntries = new HashMap<>(); // Zip paths belong to this short-lived filesystem.
            }
            
            /*
             * Using LinkedHashMap to ensure we keep the variations in order.
             */
            final Map<URI, List<URI>> result = new LinkedHashMap<>();
            if (MemoryManager.isHighQualityGraphicsEnabled()) {
                result.put(null, findFilesWithVariationOrAlternativeSizeAsUri(filePath, false, directoryEntries));
            } else {
                result.put(null, List.of());
            }
            
            final List<Path> variations = findFilesWithVariationOrAlternativeSize(filePath, true, directoryEntries);
            for (Path variationPath : variations) {
                if (MemoryManager.isHighQualityGraphicsEnabled()) {
                    result.put(variationPath.toUri(), findFilesWithVariationOrAlternativeSizeAsUri(variationPath, false, directoryEntries));
                } else {
                    result.put(variationPath.toUri(), List.of());
                }
            } 
            
            return result;
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to read directory from jar/zip file: " + file + " jarDirectory" + jarDirectory, e);
            return Map.of();
        } finally {
            if (fileSystem != null) {
                try {
                    fileSystem.close();
                } catch (IOException e) {}
            }
        }
    }

    private List<URI> findFilesWithVariationOrAlternativeSizeAsUri(final Path filePath, boolean findVariation, Map<Path, List<Path>> directoryEntries) throws IOException {
        return toUris(findFilesWithVariationOrAlternativeSize(filePath, findVariation, directoryEntries));
    }
    
    private List<URI> toUris(List<Path> paths) {
        return paths.stream()
                .map(p -> p.toUri())
                .collect(Collectors.toList());
    }
    
    private List<Path> findFilesWithVariationOrAlternativeSize(final Path filePath, boolean findVariation, Map<Path, List<Path>> directoryEntries) throws IOException {
        final String resourceFilename = filePath.getFileName().toString();
        String prefix = resourceFilename.substring(0, resourceFilename.lastIndexOf("."));
        if (findVariation) {
            prefix = prefix.replaceAll("[0-9]*$", "");
        }
        final String suffix = resourceFilename.substring(resourceFilename.lastIndexOf("."));
        final String candidatePrefix = prefix + (findVariation ? "" : ".size");
        
        // One directory listing per mapping load. Filename checks need no regex allocation.
        List<Path> entries = directoryEntries.get(filePath.getParent());
        if (entries == null) {
            try (Stream<Path> paths = Files.list(filePath.getParent())) {
                entries = paths.sorted().collect(Collectors.toList());
            }
            directoryEntries.put(filePath.getParent(), entries);
        }
        return entries.stream()
            .filter(p -> matchesImageVariant(p.getFileName().toString(), candidatePrefix, suffix, findVariation)
                && (!findVariation || !p.equals(filePath)))
            .collect(Collectors.toList());
    }

    private static boolean matchesImageVariant(String name, String prefix, String suffix, boolean variation) {
        if (!name.startsWith(prefix) || !name.endsWith(suffix)) return false;
        int end = name.length() - suffix.length();
        int digits = end - prefix.length();
        if (digits < 1 || (variation && digits > 2)) return false;
        for (int i = prefix.length(); i < end; i++) {
            char ch = name.charAt(i);
            if (ch < '0' || ch > '9') return false;
        }
        return true;
    }

    /**
     * Get the path to the underlying file.
     *
     * Useful for error messages.
     *
     * @return The path to the file.
     */
    public String getPath() {
        return file.getPath();
    }


    /**
     * Get a file filter for a given extension.
     *
     * @param extension The file extension to filter on.
     * @return File filters for the extension.
     */
    public static FileFilter getFileFilter(String extension) {
        String s = Messages.message("filter." + extension);
        if (extension.equals("*")) {
            return new FileFilter() {
                @Override
                public boolean accept(File f) {
                    return true;
                }
                
                @Override
                public String getDescription() {
                    return s;
                }
            };
        }
        return new FileNameExtensionFilter(s, extension);
    }
}
