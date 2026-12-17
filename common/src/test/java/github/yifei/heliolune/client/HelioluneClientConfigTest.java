package github.yifei.heliolune.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelioluneClientConfigTest {
    @TempDir
    Path tempDir;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void parsesShaderModesCaseInsensitivelyAndFallsBackToAuto() {
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode(null));
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode(" auto "));
        assertEquals(HelioluneClientConfig.ShaderMode.NATIVE,
                HelioluneClientConfig.parseShaderMode("native"));
        assertEquals(HelioluneClientConfig.ShaderMode.VANILLA_PACK,
                HelioluneClientConfig.parseShaderMode("VANILLA_PACK"));
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode("not-a-mode"));
    }

    @Test
    void migratesOldDefaultsAndAppendsNewFields() throws IOException {
        Path file = tempDir.resolve("heliolune-client.properties");
        Files.writeString(file, """
                enabled=true
                # user comment
                force_vanilla=false
                realistic_sizes=true
                size_scale=40.0
                sun_size_scale=20.0
                moon_size_scale=40.0
                darken_sky_during_eclipse=true
                quality=HIGH
                """, StandardCharsets.UTF_8);

        HelioluneClientConfig.Settings first = HelioluneClientConfig.loadFrom(file);
        assertEquals(40.0, first.sunSizeScale(), 1.0e-9);
        assertEquals(80.0, first.moonSizeScale(), 1.0e-9);
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO, first.shaderMode());
        String updated = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(updated.contains("# user comment"));
        assertTrue(updated.contains("config_version=1"));
        assertTrue(updated.contains("sun_size_scale=40.0"));
        assertTrue(updated.contains("moon_size_scale=80.0"));
        assertTrue(updated.contains("shader_mode=AUTO"));

        HelioluneClientConfig.Settings second = HelioluneClientConfig.loadFrom(file);
        assertEquals(40.0, second.sunSizeScale(), 1.0e-9);
        assertEquals(80.0, second.moonSizeScale(), 1.0e-9);
        assertEquals(updated, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void preservesCustomSizesAndUsesLegacySizeFallback() throws IOException {
        Path custom = tempDir.resolve("custom.properties");
        Files.writeString(custom, """
                sun_size_scale=27.5
                moon_size_scale=64.0
                """, StandardCharsets.UTF_8);
        HelioluneClientConfig.Settings customSettings = HelioluneClientConfig.loadFrom(custom);
        assertEquals(27.5, customSettings.sunSizeScale(), 1.0e-9);
        assertEquals(64.0, customSettings.moonSizeScale(), 1.0e-9);
        String customText = Files.readString(custom, StandardCharsets.UTF_8);
        assertTrue(customText.contains("config_version=1"));
        assertTrue(customText.contains("sun_size_scale=27.5"));
        assertTrue(customText.contains("moon_size_scale=64.0"));

        Path legacy = tempDir.resolve("legacy.properties");
        Files.writeString(legacy, "size_scale=33.0\n", StandardCharsets.UTF_8);
        HelioluneClientConfig.Settings legacySettings = HelioluneClientConfig.loadFrom(legacy);
        assertEquals(40.0, legacySettings.sunSizeScale(), 1.0e-9);
        assertEquals(33.0, legacySettings.moonSizeScale(), 1.0e-9);
        String legacyText = Files.readString(legacy, StandardCharsets.UTF_8);
        assertTrue(legacyText.contains("moon_size_scale=33.0"));
        assertTrue(legacyText.contains("config_version=1"));
    }

    @Test
    void saveWritesEveryFieldAndReloadsTheSameSettings() throws IOException {
        Path file = tempDir.resolve("saved.properties");
        HelioluneClientConfig.Settings settings = new HelioluneClientConfig.Settings(
                false,
                true,
                false,
                12.5,
                96.0,
                false,
                HelioluneClientConfig.Quality.LOW,
                HelioluneClientConfig.ShaderMode.NATIVE);

        HelioluneClientConfig.writeTo(file, settings);

        String saved = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(saved.contains("config_version=1"));
        assertTrue(saved.contains("enabled=false"));
        assertTrue(saved.contains("force_vanilla=true"));
        assertTrue(saved.contains("realistic_sizes=false"));
        assertTrue(saved.contains("sun_size_scale=12.5"));
        assertTrue(saved.contains("moon_size_scale=96.0"));
        assertTrue(saved.contains("darken_sky_during_eclipse=false"));
        assertTrue(saved.contains("quality=LOW"));
        assertTrue(saved.contains("shader_mode=NATIVE"));
        assertTrue(saved.contains("NATIVE (EXPERIMENTAL"));

        HelioluneClientConfig.Settings reloaded = HelioluneClientConfig.loadFrom(file);
        assertEquals(settings, reloaded);
    }

    @Test
    void normalizeClampsSizesAndReplacesMissingEnums() {
        HelioluneClientConfig.Settings settings = new HelioluneClientConfig.Settings(
                true,
                false,
                true,
                0.0,
                Double.NaN,
                true,
                null,
                null);

        HelioluneClientConfig.Settings normalized = HelioluneClientConfig.normalize(settings);

        assertEquals(0.25, normalized.sunSizeScale(), 1.0e-9);
        assertEquals(80.0, normalized.moonSizeScale(), 1.0e-9);
        assertEquals(HelioluneClientConfig.Quality.HIGH, normalized.quality());
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO, normalized.shaderMode());

        HelioluneClientConfig.Settings large = new HelioluneClientConfig.Settings(
                true, false, true, 999.0, -4.0, true,
                HelioluneClientConfig.Quality.MEDIUM,
                HelioluneClientConfig.ShaderMode.VANILLA_PACK);
        HelioluneClientConfig.Settings largeNormalized = HelioluneClientConfig.normalize(large);
        assertEquals(256.0, largeNormalized.sunSizeScale(), 1.0e-9);
        assertEquals(0.25, largeNormalized.moonSizeScale(), 1.0e-9);
        assertEquals(HelioluneClientConfig.Quality.MEDIUM, largeNormalized.quality());
        assertEquals(HelioluneClientConfig.ShaderMode.VANILLA_PACK, largeNormalized.shaderMode());
    }

    @Test
    void renderedDefaultFileKeepsNativeShaderModeMarkedExperimental() {
        String rendered = HelioluneClientConfig.renderFile(HelioluneClientConfig.defaults());
        assertTrue(rendered.contains("config_version=1"));
        assertTrue(rendered.contains("sun_size_scale=40.0"));
        assertTrue(rendered.contains("moon_size_scale=80.0"));
        assertTrue(rendered.contains("NATIVE (EXPERIMENTAL"));
        assertTrue(rendered.contains("shader_mode=AUTO"));
    }
}
