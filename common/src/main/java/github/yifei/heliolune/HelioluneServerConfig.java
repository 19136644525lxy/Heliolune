package github.yifei.heliolune;

import dev.architectury.platform.Platform;
import github.yifei.heliolune.astronomy.FictionalCalendar;

import java.io.Reader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Server-side settings for the Sun-Moon Harmony event, stored next to the
 * other config files as {@code heliolune-server.properties}.
 */
public final class HelioluneServerConfig {
    public enum NotificationMode {
        TITLE, ACTIONBAR, CHAT, BOTH, OFF
    }

    public record Settings(
            boolean enabled,
            int durationSeconds,
            boolean gameplayEnabled,
            boolean bloodMoonGameplay,
            boolean sleepBlockedByBloodMoon,
            boolean cropGrowthEnabled,
            boolean breedingEnabled,
            boolean lowGravityEnabled,
            boolean blueMoonLuckEnabled,
            boolean blueMoonEnchantDiscountEnabled,
            boolean notificationsEnabled,
            boolean monsterSpawnsEnabled,
            boolean blackMoonSpawnsEnabled,
            boolean fullMoonEquipmentEnabled,
            boolean huntersMoonXpEnabled,
            boolean blueMoonFishingEnabled,
            FictionalCalendar.LeapRule calendarLeapRule,
            NotificationMode notificationMode,
            boolean eclipseWarpEnabled
    ) {
    }

    private static final String FILE_NAME = "heliolune-server.properties";
    private static final String DEFAULT_FILE = """
            # Heliolune server settings.
            # config_version: schema version used for automatic config updates (do not edit)
            config_version=2
            # Master switch for automatic Heliolune events, including the independent
            # Sun-Moon Harmony event (once per 15-day cycle, lasting one full game day).
            enabled=true
            # Duration of the manual /heliolune harmony buff in seconds (1-1200).
            # The default 1200 seconds is one full game day (20 minutes).
            # The automatic Sun-Moon Harmony event always lasts 24000 ticks (one game day).
            duration_seconds=1200
            # Master switch for the P5 gameplay mechanics driven by moon/solar events.
            gameplay_enabled=true
            # Blood moon (total lunar eclipse): hostile mob buffs, zombie door breaking and beds unusable.
            blood_moon_gameplay=true
            # Whether beds are unusable during a blood moon (no notification is sent).
            sleep_blocked_by_blood_moon=true
            # Harvest moon x2 crop growth and total solar eclipse crop growth pause.
            crop_growth_enabled=true
            # Harvest moon halved breeding cooldown and total solar eclipse breeding pause.
            breeding_enabled=true
            # Supermoon low gravity (jump boost I / fall damage -25%).
            low_gravity_enabled=true
            # Blue moon luck I (including fishing rare loot weighting).
            blue_moon_luck_enabled=true
            # Blue moon enchanting level requirement -1 (minimum 1).
            blue_moon_enchant_discount_enabled=true
            # Title/action-bar/chat notifications for moon events and the Blood Moon.
            # Solar eclipses never send title/action-bar notifications (see eclipse_warp_enabled).
            notifications_enabled=true
            # G01: moon-event hostile spawn weight and blood-moon cap changes.
            monster_spawns_enabled=true
            # M12: black moon relaxes the hostile spawn light threshold by one.
            black_moon_spawn_enabled=true
            # M05/G03: full moon raises skeleton equipment chance; blood moon raises it further.
            full_moon_equipment_enabled=true
            # M14: Hunter's Moon monster experience +10%.
            hunters_moon_xp_enabled=true
            # G08: Blue Moon doubles the rare fishing loot chance.
            blue_moon_fishing_enabled=true
            # Fictional calendar leap rule used for displayed dates and month-boundary events:
            # EVERY_4_YEARS (default) or NONE (fixed 365-day years). Astronomical instants do not change.
            calendar_leap_rule=EVERY_4_YEARS
            # Notification delivery: TITLE (vanilla /title title + subtitle), ACTIONBAR, CHAT, BOTH or OFF.
            # Solar eclipses never read this setting; Blood Moon notifications use it.
            # notifications_enabled remains a master switch (false forces OFF).
            notifications_mode=TITLE
            # P8 eclipse quick warp: at the start of a total solar eclipse or Blood Moon totality,
            # overworld players receive one clickable chat message with pre-validated safe coordinates.
            # Clicking runs /heliolune_eclipse_tp, which re-checks the live totality window, dimension,
            # survival/adventure mode and landing safety server-side. Independent of notifications_*.
            eclipse_warp_enabled=true
            """;
    private static final int CONFIG_VERSION = 2;
    private static final Settings DEFAULTS = new Settings(
            true, 1200, true, true, true, true, true, true, true, true, true,
            true, true, true, true, true,
            FictionalCalendar.LeapRule.EVERY_4_YEARS, NotificationMode.TITLE, true);
    private static volatile Settings settings = DEFAULTS;
    private static volatile boolean loaded;

    private HelioluneServerConfig() {
    }

    public static Settings get() {
        loadIfNeeded();
        return settings;
    }

    public static synchronized void loadIfNeeded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            Path path = Platform.getConfigFolder().resolve(FILE_NAME);
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, DEFAULT_FILE, StandardCharsets.UTF_8);
            }
            settings = loadFrom(path);
        } catch (Throwable throwable) {
            Heliolune.LOGGER.warn("Failed to load Heliolune server config; using defaults", throwable);
            settings = DEFAULTS;
        }
    }

    static Settings loadFrom(Path path) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        Map<String, String> updates = new LinkedHashMap<>();
        int version = ConfigFileUpdater.parseVersion(properties.getProperty("config_version"));
        if (version < CONFIG_VERSION) {
            updates.put("config_version", Integer.toString(CONFIG_VERSION));
            if (version < 2 && "60".equals(properties.getProperty("duration_seconds", "").trim())) {
                updates.put("duration_seconds", Integer.toString(DEFAULTS.durationSeconds()));
            }
        }
        try {
            ConfigFileUpdater.Result result = ConfigFileUpdater.apply(path, properties, updates, DEFAULT_FILE);
            if (result.changed()) {
                Heliolune.LOGGER.info(
                        "Heliolune server config updated automatically (updated={}, added={})",
                        result.updated(), result.added());
            }
        } catch (IOException exception) {
            Heliolune.LOGGER.warn("Failed to update Heliolune server config on disk; using loaded values", exception);
        }
        return parseSettings(properties);
    }

    private static Settings parseSettings(Properties properties) {
        boolean enabled = parseBoolean(properties.getProperty("enabled"), true);
        int duration = parseInt(properties.getProperty("duration_seconds"), 1200);
        duration = Math.max(1, Math.min(1200, duration));
        boolean gameplayEnabled = parseBoolean(properties.getProperty("gameplay_enabled"), true);
        boolean bloodMoonGameplay = parseBoolean(properties.getProperty("blood_moon_gameplay"), true);
        boolean sleepBlocked = parseBoolean(properties.getProperty("sleep_blocked_by_blood_moon"), true);
        boolean cropGrowth = parseBoolean(properties.getProperty("crop_growth_enabled"), true);
        boolean breeding = parseBoolean(properties.getProperty("breeding_enabled"), true);
        boolean lowGravity = parseBoolean(properties.getProperty("low_gravity_enabled"), true);
        boolean blueLuck = parseBoolean(properties.getProperty("blue_moon_luck_enabled"), true);
        boolean blueEnchant = parseBoolean(properties.getProperty("blue_moon_enchant_discount_enabled"), true);
        boolean notifications = parseBoolean(properties.getProperty("notifications_enabled"), true);
        boolean monsterSpawns = parseBoolean(properties.getProperty("monster_spawns_enabled"), true);
        boolean blackMoonSpawns = parseBoolean(properties.getProperty("black_moon_spawn_enabled"), true);
        boolean fullMoonEquipment = parseBoolean(properties.getProperty("full_moon_equipment_enabled"), true);
        boolean huntersMoonXp = parseBoolean(properties.getProperty("hunters_moon_xp_enabled"), true);
        boolean blueMoonFishing = parseBoolean(properties.getProperty("blue_moon_fishing_enabled"), true);
        FictionalCalendar.LeapRule leapRule =
                parseLeapRule(properties.getProperty("calendar_leap_rule"));
        NotificationMode notificationMode =
                parseNotificationMode(properties.getProperty("notifications_mode"));
        boolean eclipseWarp = parseBoolean(properties.getProperty("eclipse_warp_enabled"), true);
        Settings loadedSettings = new Settings(enabled, duration, gameplayEnabled, bloodMoonGameplay,
                sleepBlocked, cropGrowth, breeding, lowGravity, blueLuck, blueEnchant, notifications,
                monsterSpawns, blackMoonSpawns, fullMoonEquipment, huntersMoonXp, blueMoonFishing,
                leapRule, notificationMode, eclipseWarp);
        Heliolune.LOGGER.info(
                "Heliolune server config loaded (enabled={}, durationSeconds={}, gameplayEnabled={}, leapRule={}, notificationsMode={}, eclipseWarpEnabled={})",
                enabled, duration, gameplayEnabled, leapRule, notificationMode, eclipseWarp);
        return loadedSettings;
    }

    public static synchronized void reload() {
        loaded = false;
        loadIfNeeded();
    }

    static boolean parseBoolean(String value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        if ("true".equalsIgnoreCase(trimmed)) {
            return true;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return false;
        }
        return fallback;
    }

    private static int parseInt(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    static FictionalCalendar.LeapRule parseLeapRule(String value) {
        if (value != null) {
            String trimmed = value.trim();
            if ("NONE".equalsIgnoreCase(trimmed)) {
                return FictionalCalendar.LeapRule.NONE;
            }
            if ("EVERY_4_YEARS".equalsIgnoreCase(trimmed)) {
                return FictionalCalendar.LeapRule.EVERY_4_YEARS;
            }
        }
        return FictionalCalendar.LeapRule.EVERY_4_YEARS;
    }

    static NotificationMode parseNotificationMode(String value) {
        if (value != null) {
            try {
                return NotificationMode.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall back to the default mode
            }
        }
        return NotificationMode.TITLE;
    }
}
