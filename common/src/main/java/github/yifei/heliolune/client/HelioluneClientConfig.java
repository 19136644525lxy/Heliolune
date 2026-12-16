package github.yifei.heliolune.client;

import github.yifei.heliolune.Heliolune;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.Minecraft;

/**
 * Small client-side configuration file read from {@code config/heliolune-client.properties}.
 * Kept loader-independent so Fabric and NeoForge share one implementation.
 */
public final class HelioluneClientConfig {
    public enum ShaderMode {
        /** Use Heliolune's native sky; with an active Iris/Oculus shader pack fall back safely to the pack sky. */
        AUTO,
        /** Try to draw the Heliolune celestial pipeline through Iris/Oculus even when a pack is active (experimental). */
        NATIVE,
        /** Always leave the Sun, Moon and sky to the shader pack or resource pack. */
        VANILLA_PACK
    }

    public enum Quality {
        /** Vanilla sun and moon (safe fallback). */
        LOW,
        /** Custom textures, vanilla angular sizes. */
        MEDIUM,
        /** Custom textures and physically derived angular sizes. */
        HIGH
    }

    public record Settings(
            boolean enabled,
            boolean forceVanilla,
            boolean realisticSizes,
            double sunSizeScale,
            double moonSizeScale,
            boolean darkenSkyDuringEclipse,
            Quality quality,
            ShaderMode shaderMode
    ) {
    }

    private static final String DEFAULT_FILE = """
            # Heliolune client rendering options
            # enabled: master switch for the custom sky renderer
            enabled=true
            # force_vanilla: always draw the vanilla sun and moon
            force_vanilla=false
            # realistic_sizes: use the real angular diameters of the Sun and Moon
            realistic_sizes=true
            # sun_size_scale / moon_size_scale: multiplier on the real angular diameter
            # (0.25 - 256.0). 1.0 is the real ~0.53 degree disc; the default is
            # deliberately enlarged so surface detail is readable at normal FOV.
            sun_size_scale=40.0
            moon_size_scale=80.0
            # darken_sky_during_eclipse: dim the sky and reveal stars during a solar eclipse
            darken_sky_during_eclipse=true
            # quality: LOW (vanilla), MEDIUM (custom textures, vanilla sizes), HIGH (full P2)
            quality=HIGH
            # shader_mode: AUTO (native sky, safe shader-pack fallback), NATIVE (force Heliolune sky;
            # experimental bridge when Iris/Oculus is active), VANILLA_PACK (leave sky to shader/resource pack)
            shader_mode=AUTO
            """;

    private static final Settings DEFAULTS = new Settings(
            true, false, true, 40.0, 80.0, true, Quality.HIGH, ShaderMode.AUTO);
    private static volatile Settings settings = DEFAULTS;
    private static boolean loaded;

    private HelioluneClientConfig() {
    }

    public static Settings get() {
        return settings;
    }

    public static synchronized void loadIfNeeded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            Path configDir = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
            Path file = configDir.resolve("heliolune-client.properties");
            if (!Files.exists(file)) {
                Files.createDirectories(configDir);
                Files.writeString(file, DEFAULT_FILE);
                settings = DEFAULTS;
                Heliolune.LOGGER.info("Heliolune wrote default client config to {}", file);
                return;
            }
            Properties properties = new Properties();
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            }
            boolean enabled = parseBoolean(properties, "enabled", DEFAULTS.enabled());
            boolean forceVanilla = parseBoolean(properties, "force_vanilla", DEFAULTS.forceVanilla());
            boolean realisticSizes = parseBoolean(properties, "realistic_sizes", DEFAULTS.realisticSizes());
            double legacyScale = parseDouble(properties, "size_scale", DEFAULTS.moonSizeScale());
            double sunSizeScale = parseDouble(properties, "sun_size_scale", DEFAULTS.sunSizeScale());
            double moonSizeScale = parseDouble(properties, "moon_size_scale", legacyScale);
            sunSizeScale = Math.max(0.25, Math.min(256.0, sunSizeScale));
            moonSizeScale = Math.max(0.25, Math.min(256.0, moonSizeScale));
            boolean darken = parseBoolean(properties, "darken_sky_during_eclipse", DEFAULTS.darkenSkyDuringEclipse());
            Quality quality = DEFAULTS.quality();
            String qualityValue = properties.getProperty("quality", quality.name()).trim().toUpperCase(Locale.ROOT);
            try {
                quality = Quality.valueOf(qualityValue);
            } catch (IllegalArgumentException ignored) {
                Heliolune.LOGGER.warn("Unknown Heliolune quality '{}', using {}", qualityValue, quality);
            }
            ShaderMode shaderMode = parseShaderMode(properties.getProperty("shader_mode"));
            settings = new Settings(
                    enabled, forceVanilla, realisticSizes, sunSizeScale, moonSizeScale, darken, quality, shaderMode);
            Heliolune.LOGGER.info(
                    "Heliolune client config loaded (quality={}, realisticSizes={}, sunScale={}, moonScale={}, shaderMode={})",
                    quality, realisticSizes, sunSizeScale, moonSizeScale, shaderMode);
        } catch (Throwable throwable) {
            Heliolune.LOGGER.warn("Failed to read Heliolune client config; using defaults", throwable);
            settings = DEFAULTS;
        }
    }

    private static boolean parseBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static double parseDouble(Properties properties, String key, double fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static ShaderMode parseShaderMode(String value) {
        if (value == null || value.isBlank()) {
            return ShaderMode.AUTO;
        }
        try {
            return ShaderMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            Heliolune.LOGGER.warn("Unknown Heliolune shader_mode '{}', using AUTO", value);
            return ShaderMode.AUTO;
        }
    }
}
