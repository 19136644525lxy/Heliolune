package github.yifei.heliolune.client;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.ConfigFileUpdater;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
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
            # config_version: schema version used for automatic config updates (do not edit)
            config_version=1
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
            # shader_mode: AUTO (native sky, safe shader-pack fallback),
            # NATIVE (EXPERIMENTAL: force the Heliolune sky even when Iris/Oculus is active),
            # VANILLA_PACK (leave sky to shader/resource pack)
            shader_mode=AUTO
            """;

    private static final int CONFIG_VERSION = 1;
    private static final double OLD_SUN_SIZE_SCALE = 20.0;
    private static final double OLD_MOON_SIZE_SCALE = 40.0;
    private static final Settings DEFAULTS = new Settings(
            true, false, true, 40.0, 80.0, true, Quality.HIGH, ShaderMode.AUTO);
    private static volatile Settings settings = DEFAULTS;
    private static boolean loaded;

    private HelioluneClientConfig() {
    }

    public static Settings get() {
        return settings;
    }

    public static Settings defaults() {
        return DEFAULTS;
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
                Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8);
                settings = DEFAULTS;
                Heliolune.LOGGER.info("Heliolune wrote default client config to {}", file);
                return;
            }
            settings = loadFrom(file);
        } catch (Throwable throwable) {
            Heliolune.LOGGER.warn("Failed to read Heliolune client config; using defaults", throwable);
            settings = DEFAULTS;
        }
    }

    static Settings loadFrom(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        Map<String, String> updates = new LinkedHashMap<>();
        migrate(properties, updates);
        try {
            ConfigFileUpdater.Result result = ConfigFileUpdater.apply(file, properties, updates, DEFAULT_FILE);
            if (result.changed()) {
                Heliolune.LOGGER.info(
                        "Heliolune client config updated automatically (updated={}, added={})",
                        result.updated(), result.added());
            }
        } catch (IOException exception) {
            Heliolune.LOGGER.warn("Failed to update Heliolune client config on disk; using loaded values", exception);
        }
        Settings loadedSettings = parseSettings(properties);
        Heliolune.LOGGER.info(
                "Heliolune client config loaded (quality={}, realisticSizes={}, sunScale={}, moonScale={}, shaderMode={})",
                loadedSettings.quality(), loadedSettings.realisticSizes(), loadedSettings.sunSizeScale(),
                loadedSettings.moonSizeScale(), loadedSettings.shaderMode());
        return loadedSettings;
    }

    /**
     * Applies the settings immediately and persists them to
     * {@code config/heliolune-client.properties}. Missing or non-finite sizes
     * fall back to the defaults and valid sizes are clamped to 0.25 - 256.0.
     * Used by the ModMenu configuration screen; a restart is not required.
     */
    public static synchronized boolean save(Settings updated) {
        Settings normalized = normalize(updated);
        try {
            Path configDir = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
            writeTo(configDir.resolve("heliolune-client.properties"), normalized);
            settings = normalized;
            loaded = true;
            Heliolune.LOGGER.info(
                    "Heliolune client config saved (quality={}, realisticSizes={}, sunScale={}, moonScale={}, shaderMode={})",
                    normalized.quality(), normalized.realisticSizes(), normalized.sunSizeScale(),
                    normalized.moonSizeScale(), normalized.shaderMode());
            return true;
        } catch (Throwable throwable) {
            Heliolune.LOGGER.warn("Failed to save Heliolune client config", throwable);
            return false;
        }
    }

    public static Settings normalize(Settings input) {
        if (input == null) {
            return DEFAULTS;
        }
        double sun = clampSize(input.sunSizeScale(), DEFAULTS.sunSizeScale());
        double moon = clampSize(input.moonSizeScale(), DEFAULTS.moonSizeScale());
        Quality quality = input.quality() == null ? DEFAULTS.quality() : input.quality();
        ShaderMode shaderMode = input.shaderMode() == null ? DEFAULTS.shaderMode() : input.shaderMode();
        return new Settings(
                input.enabled(),
                input.forceVanilla(),
                input.realisticSizes(),
                sun,
                moon,
                input.darkenSkyDuringEclipse(),
                quality,
                shaderMode);
    }

    private static double clampSize(double value, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return Math.max(0.25, Math.min(256.0, value));
    }

    /** Writes a complete, commented configuration file; also used by tests. */
    static void writeTo(Path file, Settings updated) throws IOException {
        Settings normalized = normalize(updated);
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, renderFile(normalized), StandardCharsets.UTF_8);
    }

    static String renderFile(Settings input) {
        Settings s = normalize(input);
        return """
                # Heliolune client rendering options
                # config_version: schema version used for automatic config updates (do not edit)
                config_version=1
                # enabled: master switch for the custom sky renderer
                enabled=%s
                # force_vanilla: always draw the vanilla sun and moon
                force_vanilla=%s
                # realistic_sizes: use the real angular diameters of the Sun and Moon
                realistic_sizes=%s
                # sun_size_scale / moon_size_scale: multiplier on the real angular diameter
                # (0.25 - 256.0). 1.0 is the real ~0.53 degree disc; the default is
                # deliberately enlarged so surface detail is readable at normal FOV.
                sun_size_scale=%s
                moon_size_scale=%s
                # darken_sky_during_eclipse: dim the sky and reveal stars during a solar eclipse
                darken_sky_during_eclipse=%s
                # quality: LOW (vanilla), MEDIUM (custom textures, vanilla sizes), HIGH (full P2)
                quality=%s
                # shader_mode: AUTO (native sky, safe shader-pack fallback),
                # NATIVE (EXPERIMENTAL: force the Heliolune sky even when Iris/Oculus is active),
                # VANILLA_PACK (leave sky to shader/resource pack)
                shader_mode=%s
                """.formatted(
                s.enabled(),
                s.forceVanilla(),
                s.realisticSizes(),
                Double.toString(s.sunSizeScale()),
                Double.toString(s.moonSizeScale()),
                s.darkenSkyDuringEclipse(),
                s.quality().name(),
                s.shaderMode().name());
    }

    private static void migrate(Properties properties, Map<String, String> updates) {
        int version = ConfigFileUpdater.parseVersion(properties.getProperty("config_version"));
        if (version >= CONFIG_VERSION) {
            return;
        }
        // Version 0 -> 1: shipped defaults changed from 20/40 to 40/80 in v0.15.
        // Only rewrite values that still equal the old defaults, preserving custom values.
        upgradeOldDefault(properties, updates, "sun_size_scale", OLD_SUN_SIZE_SCALE, DEFAULTS.sunSizeScale());
        if (properties.containsKey("moon_size_scale")) {
            upgradeOldDefault(properties, updates, "moon_size_scale", OLD_MOON_SIZE_SCALE, DEFAULTS.moonSizeScale());
        } else {
            String legacy = properties.getProperty("size_scale");
            if (legacy != null) {
                double parsed = parseDoubleValue(legacy, Double.NaN);
                if (!Double.isNaN(parsed) && Math.abs(parsed - OLD_MOON_SIZE_SCALE) > 1.0e-9) {
                    updates.put("moon_size_scale", Double.toString(parsed));
                }
            }
        }
        updates.put("config_version", Integer.toString(CONFIG_VERSION));
    }

    private static void upgradeOldDefault(Properties properties, Map<String, String> updates,
                                          String key, double oldDefault, double newDefault) {
        String value = properties.getProperty(key);
        if (value == null) {
            return;
        }
        double parsed = parseDoubleValue(value, Double.NaN);
        if (!Double.isNaN(parsed) && Math.abs(parsed - oldDefault) < 1.0e-9) {
            updates.put(key, Double.toString(newDefault));
        }
    }

    private static Settings parseSettings(Properties properties) {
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
        return new Settings(
                enabled, forceVanilla, realisticSizes, sunSizeScale, moonSizeScale, darken, quality, shaderMode);
    }

    private static boolean parseBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static double parseDouble(Properties properties, String key, double fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : parseDoubleValue(value, fallback);
    }

    private static double parseDoubleValue(String value, double fallback) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException | NullPointerException ignored) {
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
