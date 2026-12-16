package github.yifei.heliolune;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Minimal data-pack support for Heliolune (P6 schema v1).
 *
 * <p>Data packs can override the title text, subtitle text, title color and
 * notification switch of the notifiable built-in events by placing a JSON file under
 * {@code data/<namespace>/heliolune/event/<name>.json} and pointing its optional
 * {@code id} field at {@code heliolune:<event>} (for example
 * {@code "id": "heliolune:supermoon"}). Supported fields:</p>
 *
 * <pre>{@code
 * {
 *   "id": "heliolune:supermoon",   // optional, defaults to <namespace>:<file name>
 *   "enabled": true,               // false suppresses this notification
 *   "display_name": "Harvest Moon",// optional literal name used in status/debug output
 *   "announcement": "The harvest moon rises.", // optional literal notification title
 *   "subtitle": "Crops grow faster tonight.",  // optional literal notification subtitle
 *   "color": "#FFA94D"             // optional title/subtitle color (#RRGGBB, RRGGBB or 0xRRGGBB)
 * }
 * }</pre>
 *
 * <p>Blood Moon ({@code blood_moon}, aliases {@code lunar_eclipse} and
 * {@code total_lunar_eclipse}) is notifiable just like the moon events. Solar
 * eclipse events ({@code total_solar_eclipse} and the other solar aliases) are
 * protected: any data-pack entry targeting them is ignored, so a data pack can
 * never add a notification for a solar eclipse.</p>
 */
public final class HelioluneEventPack {
    /** Built-in events that produce a notification and may be customized by a data pack. */
    public static final Set<String> NOTIFIABLE_EVENTS = Set.of(
            "supermoon", "micromoon", "blue_moon", "black_moon", "harvest_moon", "hunters_moon",
            "blood_moon");
    /** Solar eclipse identifiers that are always ignored by the data pack layer. */
    public static final Set<String> PROTECTED_SOLAR_EVENTS = Set.of(
            "total_solar_eclipse", "solar_eclipse", "annular_solar_eclipse", "hybrid_solar_eclipse",
            "partial_solar_eclipse");
    private static final Map<String, Integer> DEFAULT_COLORS = Map.of(
            "supermoon", 0xFFD76A,
            "micromoon", 0xC9D6E8,
            "blue_moon", 0x7FB6FF,
            "black_moon", 0x8E8E9E,
            "harvest_moon", 0xFFA94D,
            "hunters_moon", 0xFF8C5A,
            "blood_moon", 0xD0342C);
    private static final Object LOCK = new Object();

    public record Override(boolean enabled, String displayName, String announcement,
                           String subtitle, Integer color) {
    }

    private static volatile Map<String, Override> overrides = Map.of();
    private static volatile ResourceManager loadedFrom;

    private HelioluneEventPack() {
    }

    /**
     * Loads overrides when the server's active resource manager changes (server
     * start, {@code /reload} or {@code /heliolune reload}). Cheap identity check.
     */
    public static void ensureLoaded(MinecraftServer server) {
        ResourceManager manager = server.getResourceManager();
        if (manager == loadedFrom) {
            return;
        }
        synchronized (LOCK) {
            if (manager == loadedFrom) {
                return;
            }
            reload(server);
        }
    }

    /** Forces a fresh parse of all {@code heliolune/event/*.json} files. */
    public static void reload(MinecraftServer server) {
        ResourceManager manager = server.getResourceManager();
        Map<String, Override> parsed = new HashMap<>();
        FileToIdConverter converter = FileToIdConverter.json("heliolune/event");
        Map<Identifier, Resource> files = converter.listMatchingResources(manager);
        for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
            Identifier fileId = entry.getKey();
            Identifier fallbackId = converter.fileToId(fileId);
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement element = JsonParser.parseReader(reader);
                if (!element.isJsonObject()) {
                    Heliolune.LOGGER.warn("Ignoring Heliolune event file {}: root must be a JSON object", fileId);
                    continue;
                }
                JsonObject json = element.getAsJsonObject();
                String rawId = json.has("id") && json.get("id").isJsonPrimitive()
                        ? json.get("id").getAsString() : fallbackId.toString();
                Identifier id = Identifier.tryParse(rawId);
                if (id == null) {
                    Heliolune.LOGGER.warn("Ignoring Heliolune event file {}: invalid id '{}'", fileId, rawId);
                    continue;
                }
                String path = canonicalEventPath(id.getPath());
                if (PROTECTED_SOLAR_EVENTS.contains(id.getPath()) || PROTECTED_SOLAR_EVENTS.contains(path)) {
                    Heliolune.LOGGER.warn(
                            "Ignoring Heliolune event file {}: solar eclipse events are never announced or overridable",
                            fileId);
                    continue;
                }
                if (!Heliolune.MOD_ID.equals(id.getNamespace()) || !NOTIFIABLE_EVENTS.contains(path)) {
                    Heliolune.LOGGER.warn(
                            "Ignoring Heliolune event file {}: '{}' is not a supported event id",
                            fileId, rawId);
                    continue;
                }
                boolean enabled = !json.has("enabled") || json.get("enabled").isJsonPrimitive()
                        && json.get("enabled").getAsBoolean();
                String displayName = stringField(json, "display_name");
                String announcement = stringField(json, "announcement");
                String subtitle = stringField(json, "subtitle");
                Integer color = colorField(json, fileId);
                if (parsed.put(path, new Override(enabled, displayName, announcement, subtitle, color)) != null) {
                    Heliolune.LOGGER.warn("Multiple Heliolune event files override '{}'; last loaded wins", path);
                }
            } catch (Throwable throwable) {
                Heliolune.LOGGER.warn("Ignoring Heliolune event file {}: could not parse JSON", fileId, throwable);
            }
        }
        overrides = Map.copyOf(parsed);
        loadedFrom = manager;
        if (!parsed.isEmpty()) {
            Heliolune.LOGGER.info("Heliolune data pack event overrides loaded (count={}, ids={})",
                    parsed.size(), parsed.keySet());
        }
    }

    private static String canonicalEventPath(String path) {
        if ("lunar_eclipse".equals(path) || "total_lunar_eclipse".equals(path)) {
            return "blood_moon";
        }
        return path;
    }

    private static String stringField(JsonObject json, String name) {
        if (!json.has(name) || !json.get(name).isJsonPrimitive()) {
            return null;
        }
        String value = json.get(name).getAsString();
        return value == null || value.isEmpty() ? null : value;
    }

    private static Integer colorField(JsonObject json, Identifier fileId) {
        if (!json.has("color") || !json.get("color").isJsonPrimitive()) {
            return null;
        }
        JsonElement element = json.get("color");
        Integer parsed = null;
        if (element.getAsJsonPrimitive().isString()) {
            parsed = parseColor(element.getAsString());
        } else if (element.getAsJsonPrimitive().isNumber()) {
            double value = element.getAsDouble();
            if (value == Math.rint(value) && value >= 0 && value <= 0xFFFFFF) {
                parsed = (int) value;
            }
        }
        if (parsed == null) {
            Heliolune.LOGGER.warn("Ignoring invalid color in Heliolune event file {}: {}", fileId, element);
        }
        return parsed;
    }

    static Integer parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        } else if (value.startsWith("0x") || value.startsWith("0X")) {
            value = value.substring(2);
        }
        if (!value.matches("[0-9a-fA-F]{6}")) {
            return null;
        }
        return Integer.parseInt(value, 16);
    }

    public static Optional<Override> overrideFor(String eventId) {
        return Optional.ofNullable(overrides.get(eventId));
    }

    /** Whether the optional notification for a notifiable event is enabled by the data pack. */
    public static boolean isNotificationEnabled(String eventId) {
        Override override = overrides.get(eventId);
        return override == null || override.enabled();
    }

    /** Built-in title color for an event, or white when unknown. */
    public static int defaultColor(String eventId) {
        return DEFAULT_COLORS.getOrDefault(eventId, 0xFFFFFF);
    }

    /** Effective title color: data-pack override if valid, otherwise the built-in color. */
    public static int color(String eventId) {
        Override override = overrides.get(eventId);
        return override != null && override.color() != null ? override.color() : defaultColor(eventId);
    }

    /** Colored notification title: data-pack literal text if present, otherwise the built-in key. */
    public static Component announcement(String eventId, String defaultTranslationKey) {
        Override override = overrides.get(eventId);
        MutableComponent text;
        if (override != null && override.announcement() != null) {
            text = Component.literal(override.announcement());
        } else {
            text = Component.translatable(defaultTranslationKey);
        }
        return text.withColor(color(eventId));
    }

    /** Colored notification subtitle: data-pack literal text if present, otherwise the built-in key. */
    public static Component subtitle(String eventId, String defaultTranslationKey) {
        Override override = overrides.get(eventId);
        MutableComponent text;
        if (override != null && override.subtitle() != null) {
            text = Component.literal(override.subtitle());
        } else {
            text = Component.translatable(defaultTranslationKey + ".subtitle");
        }
        return text.withColor(color(eventId));
    }

    /** Display name for admin status/debug output. */
    public static Component displayName(String eventId, String defaultTranslationKey) {
        Override override = overrides.get(eventId);
        if (override != null && override.displayName() != null) {
            return Component.literal(override.displayName());
        }
        return Component.translatable(defaultTranslationKey);
    }
}
