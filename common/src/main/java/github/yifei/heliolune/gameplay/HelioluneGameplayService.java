package github.yifei.heliolune.gameplay;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.HelioluneEventPack;
import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.effect.SunMoonHarmonyService;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.UUID;
import java.util.Set;

/**
 * Server-side gameplay driver for the P5 moon/solar events (M09-M16, G02-G10,
 * G15). Visual rendering lives in the client sky code; this class only keeps
 * the deterministic event state, applies small player attribute modifiers and
 * sends the optional notifications (title bar, action bar or chat).
 *
 * <p>Moon events and Blood Moon produce colored title (with subtitle), action-bar
 * or chat notifications according to {@code notifications_mode}. Total solar
 * eclipses never send title/action-bar notifications and never have forecasts;
 * their only chat message is the optional clickable eclipse-warp coordinate sent
 * by {@link HelioluneEclipseWarp} (controlled by {@code eclipse_warp_enabled}).
 * The optional bed/crop/breeding mechanics are silent; even a blocked bed returns
 * a problem without text.</p>
 */
public final class HelioluneGameplayService {
    private static final Identifier SUPERMOON_JUMP_ID = Heliolune.id("gameplay_supermoon_jump");
    private static final Identifier SUPERMOON_FALL_ID = Heliolune.id("gameplay_supermoon_fall");
    private static final Identifier BLUE_MOON_LUCK_ID = Heliolune.id("gameplay_blue_moon_luck");

    private static long stateCalendarDay = Long.MIN_VALUE;
    private static MoonEventModel.State cachedDateState;
    private static FictionalCalendar.LeapRule cachedLeapRule;
    private static double cachedDay = Double.NaN;
    private static long lastNotifiedDay = Long.MIN_VALUE;
    private static final Set<String> notifiedKeys = new HashSet<>();
    private static final Set<UUID> notifiedBloodMoonPlayers = new HashSet<>();
    private static double notifiedBloodMoonEclipse = Double.NaN;
    private static LunarEclipse cachedLunarEclipse;
    private static double cachedLunarFromDay = Double.NaN;
    private static long cachedSolarWindowDayKey = Long.MIN_VALUE;
    private static double cachedSolarWindowCenterDay = Double.NaN;
    private static boolean loggedError;

    private HelioluneGameplayService() {
    }

    public static void tick(MinecraftServer server) {
        try {
            HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
            HelioluneEventPack.ensureLoaded(server);
            ServerLevel overworld = server.overworld();
            double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
            refreshDateState(day);

            if (config.gameplayEnabled() && config.notificationsEnabled()
                    && config.notificationMode() != HelioluneServerConfig.NotificationMode.OFF) {
                notifyEvents(server, overworld, config.notificationMode());
            }
            HelioluneEclipseWarp.tick(server, overworld, day);
            updatePlayerModifiers(server, overworld, config);
        } catch (Throwable throwable) {
            if (!loggedError) {
                loggedError = true;
                Heliolune.LOGGER.error("Heliolune gameplay tick failed", throwable);
            }
        }
    }

    private static void refreshDateState(double day) {
        cachedDay = day;
        long calendarDay = (long) Math.floor(day);
        FictionalCalendar.LeapRule leapRule = HelioluneServerConfig.get().calendarLeapRule();
        if (calendarDay != stateCalendarDay || cachedDateState == null || leapRule != cachedLeapRule) {
            stateCalendarDay = calendarDay;
            cachedLeapRule = leapRule;
            cachedDateState = MoonEventModel.evaluate(calendarDay + 0.5, leapRule);
            if (!cachedDateState.notificationKeys().isEmpty()) {
                Heliolune.LOGGER.info("Heliolune moon events active (day={}, events={})",
                        calendarDay, cachedDateState.notificationKeys());
            }
        }
    }

    private static void ensureDateState(ServerLevel level) {
        refreshDateState(SunMoonHarmonyService.dayOf(level.getOverworldClockTime()));
    }

    private static void notifyEvents(MinecraftServer server, ServerLevel overworld,
                                     HelioluneServerConfig.NotificationMode mode) {
        long calendarDay = (long) Math.floor(cachedDay);
        if (calendarDay != lastNotifiedDay) {
            lastNotifiedDay = calendarDay;
            notifiedKeys.clear();
        }
        for (String key : cachedDateState.notificationKeys()) {
            if (!notifiedKeys.add(key)) {
                continue;
            }
            String prefix = "heliolune.event.";
            String eventId = key.startsWith(prefix) ? key.substring(prefix.length()) : key;
            if (!HelioluneEventPack.isNotificationEnabled(eventId)) {
                continue;
            }
            Component title = HelioluneEventPack.announcement(eventId, key);
            Component subtitle = HelioluneEventPack.subtitle(eventId, key);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level() == overworld) {
                    deliver(player, mode, title, subtitle);
                }
            }
        }
        notifyBloodMoon(server, overworld, mode);
    }

    /**
     * Blood Moon is a short totality window, so it is notified dynamically while
     * the current day is inside u2..u3 instead of using the midday daily state.
     * Solar eclipses are intentionally never notified.
     */
    private static void notifyBloodMoon(MinecraftServer server, ServerLevel overworld,
                                        HelioluneServerConfig.NotificationMode mode) {
        LunarEclipse eclipse = bloodMoonEclipseAt(cachedDay);
        if (eclipse == null) {
            return;
        }
        if (eclipse.greatestDay() != notifiedBloodMoonEclipse) {
            notifiedBloodMoonEclipse = eclipse.greatestDay();
            notifiedBloodMoonPlayers.clear();
        }
        if (!HelioluneEventPack.isNotificationEnabled("blood_moon")) {
            return;
        }
        Component title = HelioluneEventPack.announcement("blood_moon", "heliolune.event.blood_moon");
        Component subtitle = HelioluneEventPack.subtitle("blood_moon", "heliolune.event.blood_moon");
        int delivered = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() == overworld && notifiedBloodMoonPlayers.add(player.getUUID())) {
                deliver(player, mode, title, subtitle);
                delivered++;
            }
        }
        if (delivered > 0) {
            Heliolune.LOGGER.info("Heliolune blood moon notification sent (mode={}, players={})",
                    mode, delivered);
        }
    }

    private static void deliver(ServerPlayer player, HelioluneServerConfig.NotificationMode mode,
                                Component title, Component subtitle) {
        switch (mode) {
            case TITLE -> sendTitle(player, title, subtitle);
            case ACTIONBAR -> player.sendOverlayMessage(title);
            case CHAT -> player.sendSystemMessage(chatMessage(title, subtitle));
            case BOTH -> {
                player.sendOverlayMessage(title);
                player.sendSystemMessage(chatMessage(title, subtitle));
            }
            case OFF -> {
            }
        }
    }

    private static Component chatMessage(Component title, Component subtitle) {
        return title.copy().append(Component.literal(" ")).append(subtitle);
    }

    /** Mirrors the vanilla {@code /title <player> title <text>} packet sequence and default timings. */
    private static void sendTitle(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    private static void updatePlayerModifiers(MinecraftServer server, ServerLevel overworld,
                                              HelioluneServerConfig.Settings config) {
        boolean lowGravity = config.gameplayEnabled() && config.lowGravityEnabled()
                && cachedDateState.supermoon();
        boolean luck = config.gameplayEnabled() && config.blueMoonLuckEnabled()
                && cachedDateState.blueMoon();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean eligible = player.level() == overworld
                    && SunMoonHarmonyService.isSurvivalOrAdventure(player);
            applyModifier(player, Attributes.JUMP_STRENGTH, SUPERMOON_JUMP_ID,
                    eligible && lowGravity, 0.1, AttributeModifier.Operation.ADD_VALUE);
            applyModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, SUPERMOON_FALL_ID,
                    eligible && lowGravity, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            applyModifier(player, Attributes.LUCK, BLUE_MOON_LUCK_ID,
                    eligible && luck, 1.0, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    private static void applyModifier(ServerPlayer player, Holder<Attribute> attribute, Identifier id,
                                      boolean active, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        boolean present = instance.hasModifier(id);
        if (active && !present) {
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        } else if (!active && present) {
            instance.removeModifier(id);
        }
    }

    // ---- Query helpers used by mixins (all are server-thread only). ----

    public static boolean isCropGrowthPaused(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.cropGrowthEnabled() && isTotalSolarEclipse(level);
    }

    public static boolean isHarvestMoonGrowth(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.cropGrowthEnabled()) {
            return false;
        }
        ensureDateState(level);
        return cachedDateState.harvestMoon();
    }

    public static boolean isBreedingPaused(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.breedingEnabled() && isTotalSolarEclipse(level);
    }

    public static boolean isBreedingHalfCooldown(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.breedingEnabled()) {
            return false;
        }
        ensureDateState(level);
        return cachedDateState.harvestMoon();
    }

    public static boolean isSleepBlocked(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.bloodMoonGameplay()
                && config.sleepBlockedByBloodMoon() && isBloodMoon(level);
    }

    public static boolean isBloodMoon(ServerLevel level) {
        ensureDateState(level);
        return isBloodMoonAt(cachedDay);
    }

    public static boolean isTotalSolarEclipse(ServerLevel level) {
        ensureDateState(level);
        return isTotalSolarEclipseAt(cachedDay);
    }

    /** Blood moon gameplay (hostile spawns/buffs/door breaking) is enabled for this level. */
    public static boolean isBloodMoonGameplay(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.bloodMoonGameplay() && isBloodMoon(level);
    }

    /** Total solar eclipse gameplay rule (daytime treated as night for monster spawning). */
    public static boolean isTotalSolarGameplay(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.bloodMoonGameplay() && isTotalSolarEclipse(level);
    }

    /** Blood-moon monster buffs/door breaking/villager panic (G02/G03/G04). */
    public static boolean isBloodMoonMonsterEffects(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.bloodMoonGameplay() && isBloodMoon(level);
    }

    /** M12: black moon relaxes the hostile spawn light threshold by one. */
    public static boolean isBlackMoonSpawnEnabled(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.blackMoonSpawnsEnabled() && isBlackMoon(level);
    }

    /** M05/G03: full moon raises skeleton equipment chance. */
    public static boolean isFullMoonEquipmentEnabled(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.fullMoonEquipmentEnabled()) {
            return false;
        }
        ensureDateState(level);
        return cachedDateState.fullMoon();
    }

    /** M14: Hunter's Moon monster experience +10%. */
    public static boolean isHuntersMoonXpEnabled(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.huntersMoonXpEnabled()) {
            return false;
        }
        ensureDateState(level);
        return cachedDateState.huntersMoon();
    }

    /** G08: Blue Moon doubles the rare fishing loot chance. */
    public static boolean isBlueMoonFishingEnabled(ServerLevel level) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        return config.gameplayEnabled() && config.blueMoonFishingEnabled() && isBlueMoon(level);
    }

    /** Standard vanilla fishing treasure items (rare loot). */
    public static boolean isRareFishingLoot(ItemStack stack) {
        return stack.is(Items.BOW) || stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.FISHING_ROD)
                || stack.is(Items.NAME_TAG) || stack.is(Items.NAUTILUS_SHELL) || stack.is(Items.SADDLE)
                || stack.is(Items.LILY_PAD);
    }

    public static boolean isBlueMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.blueMoon();
    }

    public static boolean isBlackMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.blackMoon();
    }

    public static boolean isSupermoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.supermoon();
    }

    public static boolean isFullMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.fullMoon();
    }

    public static boolean isNewMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.newMoon();
    }

    public static boolean isMicromoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.micromoon();
    }

    public static boolean isHarvestMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.harvestMoon();
    }

    public static boolean isHuntersMoon(ServerLevel level) {
        ensureDateState(level);
        return cachedDateState.huntersMoon();
    }

    /**
     * Relative weight multiplier applied to hostile spawn entries (G01). Blood
     * moon triples hostile weights, a regular full moon boosts zombies, skeletons
     * and creepers by 25%, and a new moon / micromoon adds 15%.
     */
    public static double monsterSpawnWeight(ServerLevel level, EntityType<?> type) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.monsterSpawnsEnabled()) {
            return 1.0;
        }
        ensureDateState(level);
        double factor = 1.0;
        if (isBloodMoonGameplay(level)) {
            factor *= 3.0;
        } else if (cachedDateState.fullMoon()) {
            String key = EntityType.getKey(type).getPath();
            if (key.equals("zombie") || key.equals("skeleton") || key.equals("creeper")) {
                factor *= 1.25;
            }
        }
        if (cachedDateState.newMoon()) {
            factor *= 1.15;
        }
        if (cachedDateState.micromoon()) {
            factor *= 1.15;
        }
        return factor;
    }

    /** Blood moon raises the global hostile mob cap by 50% (G01). */
    public static double monsterCapMultiplier() {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.gameplayEnabled() || !config.bloodMoonGameplay()
                || !config.monsterSpawnsEnabled() || cachedDateState == null) {
            return 1.0;
        }
        // The cached date state is evaluated at local midday, while a total
        // lunar eclipse only lasts a fraction of a day. Query the live day
        // number so the +50% cap is active exactly during totality.
        return isBloodMoonAt(cachedDay) ? 1.5 : 1.0;
    }

    private static boolean isBloodMoonAt(double day) {
        return bloodMoonEclipseAt(day) != null;
    }

    static LunarEclipse bloodMoonEclipseAt(double day) {
        // The next lunar eclipse can be dozens of days away. Only search again
        // once the cached eclipse has fully passed, or when the server clock is
        // moved far backwards (for example by /time set). Re-searching while
        // waiting for a future eclipse used to run on almost every tick and
        // every spawn/villager check, which stalled the server at all events.
        if (cachedLunarEclipse == null
                || day > MoonEventModel.lunarEclipseNightCenter(cachedLunarEclipse.greatestDay()) + 0.5
                || day < cachedLunarFromDay - 0.5) {
            cachedLunarFromDay = day;
            cachedLunarEclipse = LunarEclipseCalculator.nextLunarEclipse(day - 1.0);
        }
        LunarEclipse eclipse = cachedLunarEclipse;
        return eclipse != null && MoonEventModel.isLunarTotalWindow(eclipse, day) ? eclipse : null;
    }

    private static boolean isTotalSolarEclipseAt(double day) {
        long dayKey = (long) Math.floor(day);
        if (dayKey != cachedSolarWindowDayKey) {
            cachedSolarWindowDayKey = dayKey;
            cachedSolarWindowCenterDay = MoonEventModel.totalSolarEclipseWindowCenter(dayKey);
        }
        return !Double.isNaN(cachedSolarWindowCenterDay)
                && Math.abs(day - cachedSolarWindowCenterDay) <= MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS;
    }
}
