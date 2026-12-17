package github.yifei.heliolune;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelioluneServerConfigMigrationTest {
    @TempDir
    Path tempDir;

    @Test
    void appendsMissingServerFieldsAndKeepsCustomValues() throws IOException {
        Path file = tempDir.resolve("heliolune-server.properties");
        Files.writeString(file, """
                # my server
                enabled=false
                duration_seconds=120
                custom_key=kept
                """, StandardCharsets.UTF_8);

        HelioluneServerConfig.Settings settings = HelioluneServerConfig.loadFrom(file);
        assertFalse(settings.enabled());
        assertEquals(120, settings.durationSeconds());
        assertTrue(settings.eclipseWarpEnabled());

        String updated = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(updated.contains("# my server"));
        assertTrue(updated.contains("enabled=false"));
        assertTrue(updated.contains("duration_seconds=120"));
        assertTrue(updated.contains("custom_key=kept"));
        assertTrue(updated.contains("config_version=2"));
        assertTrue(updated.contains("eclipse_warp_enabled=true"));
        assertTrue(updated.contains("blood_moon_gameplay=true"));

        HelioluneServerConfig.Settings second = HelioluneServerConfig.loadFrom(file);
        assertEquals(settings, second);
        assertEquals(updated, Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(1, countOccurrences(updated, "config_version=2"));
        assertEquals(1, countOccurrences(updated, "eclipse_warp_enabled=true"));
    }

    @Test
    void migratesOldDefaultHarmonyDurationToOneFullGameDay() throws IOException {
        Path file = tempDir.resolve("heliolune-server.properties");
        Files.writeString(file, """
                config_version=1
                duration_seconds=60
                enabled=true
                """, StandardCharsets.UTF_8);

        HelioluneServerConfig.Settings settings = HelioluneServerConfig.loadFrom(file);
        assertEquals(1200, settings.durationSeconds());
        String updated = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(updated.contains("duration_seconds=1200"));
        assertTrue(updated.contains("config_version=2"));
        assertEquals(settings, HelioluneServerConfig.loadFrom(file));
        assertEquals(updated, Files.readString(file, StandardCharsets.UTF_8));
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
