package github.yifei.heliolune;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigFileUpdaterTest {
    @TempDir
    Path tempDir;

    @Test
    void appendsMissingOptionsAndPreservesExistingContent() throws IOException {
        Path file = tempDir.resolve("sample.properties");
        String original = """
                # user comment
                enabled=false
                custom_key=kept
                """;
        Files.writeString(file, original, StandardCharsets.UTF_8);
        String template = """
                enabled=true
                # size comment
                size=40.0
                # mode comment
                mode=AUTO
                """;
        Properties properties = new Properties();
        properties.setProperty("enabled", "false");
        properties.setProperty("custom_key", "kept");

        ConfigFileUpdater.Result result =
                ConfigFileUpdater.apply(file, properties, Map.of(), template);

        assertTrue(result.changed());
        assertEquals(java.util.List.of("size", "mode"), result.added());
        assertTrue(result.updated().isEmpty());
        assertEquals("40.0", properties.getProperty("size"));
        assertEquals("AUTO", properties.getProperty("mode"));
        String updated = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(updated.contains("# user comment"));
        assertTrue(updated.contains("enabled=false"));
        assertTrue(updated.contains("custom_key=kept"));
        assertTrue(updated.contains("# size comment\nsize=40.0"));
        assertTrue(updated.contains("# mode comment\nmode=AUTO"));
    }

    @Test
    void updatesExistingLinesAndIsIdempotent() throws IOException {
        Path file = tempDir.resolve("sample.properties");
        Files.writeString(file, "# keep me\na=1\nb=2\n", StandardCharsets.UTF_8);
        String template = "a=0\nb=0\nc=3\n";
        Properties properties = new Properties();
        properties.setProperty("a", "1");
        properties.setProperty("b", "2");
        Map<String, String> updates = new LinkedHashMap<>();
        updates.put("a", "9");

        ConfigFileUpdater.Result first = ConfigFileUpdater.apply(file, properties, updates, template);
        assertTrue(first.changed());
        assertEquals(java.util.List.of("a"), first.updated());
        assertEquals(java.util.List.of("c"), first.added());
        String afterFirst = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(afterFirst.contains("a=9"));
        assertTrue(afterFirst.contains("b=2"));
        assertTrue(afterFirst.contains("c=3"));
        assertEquals("9", properties.getProperty("a"));
        assertEquals("3", properties.getProperty("c"));

        Properties reloaded = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            reloaded.load(reader);
        }
        ConfigFileUpdater.Result second = ConfigFileUpdater.apply(file, reloaded, Map.of(), template);
        assertFalse(second.changed());
        assertEquals(java.util.List.of(), second.updated());
        assertEquals(java.util.List.of(), second.added());
        assertEquals(afterFirst, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void parsesConfigVersionsLeniently() {
        assertEquals(0, ConfigFileUpdater.parseVersion(null));
        assertEquals(0, ConfigFileUpdater.parseVersion("not-a-number"));
        assertEquals(2, ConfigFileUpdater.parseVersion(" 2 "));
    }
}
