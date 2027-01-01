/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.io;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import junit.framework.TestCase;

/** Resource chunks and locale overlays must behave identically in directories and mods. */
public class ResourcePropertiesTest extends TestCase {
    private Path fixture;

    @Override protected void setUp() throws Exception {
        Path scratch = Path.of(".codex/checks").toAbsolutePath().normalize();
        Files.createDirectories(scratch);
        fixture = Files.createTempDirectory(scratch, "resource-properties-");
    }

    @Override protected void tearDown() throws Exception {
        try (var paths = Files.walk(fixture)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                Files.delete(path);
        }
    }

    private void write(String name, String content) throws Exception {
        Path path = fixture.resolve(name);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    /** meet_the_NAME follows the plain nation name; no declaration needed. */
    public void testMeetingPictures() throws Exception {
        assertEquals("inca", NationSettings.pictureName("Inca"));
        assertEquals("incas", NationSettings.pictureName("Incas"));
        assertEquals("tupi_guarani", NationSettings.pictureName("Tup\u00ed-Guaran\u00ed"));
        assertEquals("english", NationSettings.pictureName("{{tag:|country=England|people=English|default=English}}"));
        write("resources.properties",
            "image.flavor.event.firstLanding=graphics/art/events/first_landing.png\n");
        write("rules/nations/inca.properties", "name = Incas\n");
        write("rules/nations/localization/nl.properties", "inca.name = Inca's\n");
        write("graphics/art/events/meet_the_incas.png", "");
        write("graphics/art/events/meet_the_incas.size2.png", "");
        write("graphics/art/events/first_landing.png", "");
        write("graphics/art/events/placeholder.png", "");
        write("graphics/art/events/raid_natives_incas.png", "");
        write("graphics/skin/infoscreen/officer_incas.png", "");
        write("graphics/skin/infoscreen/officer_incas_hands.png", "");
        Properties props = new FreeColDataFile(fixture.toFile())
            .getResourceProperties(Locale.forLanguageTag("nl"));
        assertEquals("\"incas\"", props.getProperty("nation.pictureName.inca"));
        assertEquals("graphics/art/events/meet_the_incas.png",
            props.getProperty("image.flavor.event.meet_the_incas"));
        assertEquals("graphics/art/events/raid_natives_incas.png",
            props.getProperty("image.flavor.event.raid_natives_incas"));
        assertEquals("graphics/skin/infoscreen/officer_incas.png",
            props.getProperty("image.flavor.information.officer_incas"));
        assertEquals("graphics/skin/infoscreen/officer_incas_hands.png",
            props.getProperty("image.flavor.information.officer_incas.hands"));
        assertEquals("only these", 6, props.size());
    }

    public void testArbitraryChunksAndCrossFileAliases() throws Exception {
        write("resources.properties", "choice=base\ncolor.fixture.main=urn:color:0xff0000\n");
        write("aardvark.properties", "choice=first chunk\ncolor.fixture.alias=resource:color.fixture.main\n");
        write("blablabla.properties", "unrelated=loaded\ncaption=Crème\n");
        write("resources_ui.properties", "theme=arbitrary name\n");
        write("zebra.properties", "choice=last chunk\ncolor.fixture.main=urn:color:0x00ff00\n");
        write("heraldry/definitions.properties", "nested=must not load\n");
        FreeColDataFile data = new FreeColDataFile(fixture.toFile());
        Properties props = data.getResourceProperties(Locale.ENGLISH);
        assertEquals("last chunk", props.getProperty("choice"));
        assertEquals("loaded", props.getProperty("unrelated"));
        assertEquals("arbitrary name", props.getProperty("theme"));
        assertEquals("Crème", props.getProperty("caption"));
        assertNull(props.getProperty("nested"));
        assertEquals(java.awt.Color.GREEN, data.getResourceMapping(key -> key.startsWith("color."))
            .getColorResource("color.fixture.alias").getColor());
    }

    public void testLocaleIsolationAndLegacyCompatibility() throws Exception {
        write("resources.properties", "choice=base\n");
        write("resources_nations.properties", "nation=loaded\n");
        write("resources_ar.properties", "choice=legacy Arabic\nlegacy=ar\n");
        write("resources_ja.properties", "choice=must not leak\n");
        write("localization/ar.properties", "choice=Arabic\n");
        write("localization/ar_EG.properties", "choice=Egyptian\n");
        FreeColDataFile data = new FreeColDataFile(fixture.toFile());
        assertEquals("base", data.getResourceProperties(Locale.ENGLISH).getProperty("choice"));
        assertNull(data.getResourceProperties(Locale.ENGLISH).getProperty("legacy"));
        assertEquals("Arabic", data.getResourceProperties(Locale.forLanguageTag("ar-SA")).getProperty("choice"));
        Properties egyptian = data.getResourceProperties(Locale.forLanguageTag("ar-EG"));
        assertEquals("Egyptian", egyptian.getProperty("choice"));
        assertEquals("ar", egyptian.getProperty("legacy"));
        assertEquals("loaded", egyptian.getProperty("nation"));
    }

    public void testScriptAndVariantFallbacks() throws Exception {
        write("resources.properties", "choice=base\n");
        write("localization/zh.properties", "choice=Chinese\n");
        write("localization/zh-hant.properties", "choice=Traditional\n");
        write("localization/zh_Hant_TW.properties", "choice=Taiwan Traditional\n");
        write("localization/be-tarask.properties", "choice=Tarask\n");
        FreeColDataFile data = new FreeColDataFile(fixture.toFile());
        assertEquals("Chinese", data.getResourceProperties(Locale.forLanguageTag("zh-Hans")).getProperty("choice"));
        assertEquals("Traditional", data.getResourceProperties(Locale.forLanguageTag("zh-Hant-HK")).getProperty("choice"));
        assertEquals("Taiwan Traditional", data.getResourceProperties(Locale.forLanguageTag("zh-Hant-TW")).getProperty("choice"));
        assertEquals("Tarask", data.getResourceProperties(new Locale("be", "", "tarask")).getProperty("choice"));
    }

    public void testPackagedModAndRenamedChunks() throws Exception {
        Path archive = fixture.resolve("mod.fmd");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("package/")); zip.closeEntry();
            String[][] entries = {
                {"renamed.properties", "loaded=yes\nchoice=base\n"},
                {"localization/nl.properties", "choice=Dutch\n"},
                {"localization/de.properties", "choice=must not leak\n"},
                {"heraldry/definitions.properties", "nested=must not load\n"}
            };
            for (String[] entry : entries) {
                zip.putNextEntry(new ZipEntry("package/" + entry[0]));
                zip.write(entry[1].getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
            }
        }
        FreeColDataFile data = new FreeColDataFile(archive.toFile());
        assertEquals("yes", data.getResourceProperties(Locale.ENGLISH).getProperty("loaded"));
        assertEquals("base", data.getResourceProperties(Locale.ENGLISH).getProperty("choice"));
        assertEquals("Dutch", data.getResourceProperties(Locale.forLanguageTag("nl-NL")).getProperty("choice"));
        assertNull(data.getResourceProperties(Locale.ENGLISH).getProperty("nested"));
    }
}
