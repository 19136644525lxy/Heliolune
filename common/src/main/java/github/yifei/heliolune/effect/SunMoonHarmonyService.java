package github.yifei.heliolune.effect;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;

import java.util.List;

/**
 * Server-side driver for the independent Sun-Moon Harmony event.
 *
 * <p>The event is no longer tied to solar eclipses. Every 15-day world-clock
 * cycle contains exactly one deterministic random 24,000-tick (one full game
 * day) window. During that window survival/adventure players in the overworld
 * receive the custom Sun-Moon Harmony buff for the remaining event time,
 * regardless of their position. The buff's visible flag is enabled so clients
 * emit the custom sun/moon buff particles.</p>
 */
public final class SunMoonHarmonyService {
    private static final double SEARCH_SPAN_DAYS = 800.0;
    private static final int MAX_SEARCH_WINDOWS = 40;
    /** Persistent entity tag marking players whose flight permission came from the Harmony buff. */
    public static final String FLIGHT_TAG = "heliolune_sun_moon_flight";
    /** Persistent entity tag marking a buff granted by the automatic Harmony event. */
    public static final String EVENT_TAG = "heliolune_sun_moon_event";

    private static MinecraftServer cachedServer;
    private static long loggedEventStart = Long.MIN_VALUE;
    private static boolean loggedError;

    private SunMoonHarmonyService() {
    }

    public static void tick(MinecraftServer server) {
        try {
            if (server != cachedServer) {
                cachedServer = server;
                loggedEventStart = Long.MIN_VALUE;
                loggedError = false;
            }
            HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
            ServerLevel overworld = server.overworld();
            long now = overworld.getOverworldClockTime();
            long worldSeed = overworld.getSeed();
            HarmonySchedule.Window window = config.enabled()
                    ? HarmonySchedule.activeWindow(worldSeed, now) : null;
            if (window != null) {
                if (loggedEventStart != window.startTick()) {
                    loggedEventStart = window.startTick();
                    Heliolune.LOGGER.info(
                            "Heliolune sun-moon harmony event started (day={}, durationTicks={})",
                            dayOf(window.startTick()), window.durationTicks());
                }
                grantForEvent(server, overworld, window, now);
            } else {
                if (loggedEventStart != Long.MIN_VALUE) {
                    loggedEventStart = Long.MIN_VALUE;
                    Heliolune.LOGGER.info("Heliolune sun-moon harmony event ended (day={})", dayOf(now));
                }
                clearEventBuff(server);
            }
            reconcileFlight(server);
        } catch (Throwable throwable) {
            if (!loggedError) {
                loggedError = true;
                Heliolune.LOGGER.error("Heliolune sun-moon harmony tick failed", throwable);
            }
        }
    }

    private static void grantForEvent(MinecraftServer server, ServerLevel overworld,
                                      HarmonySchedule.Window window, long now) {
        int remaining = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, window.endTick() - now));
        Holder<MobEffect> holder = Heliolune.SUN_MOON_HARMONY.asHolder();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != overworld || !player.isAlive() || !isSurvivalOrAdventure(player)) {
                continue;
            }
            MobEffectInstance current = player.getEffect(holder);
            if (current != null && current.getDuration() >= remaining - 20) {
                continue;
            }
            player.addEffect(new MobEffectInstance(holder, remaining, 0, false, true, true));
            player.addTag(EVENT_TAG);
            Heliolune.LOGGER.info(
                    "Heliolune sun-moon harmony granted to {} for {} ticks (event start day={})",
                    player.getName().getString(), remaining, dayOf(window.startTick()));
        }
    }

    private static void clearEventBuff(MinecraftServer server) {
        Holder<MobEffect> holder = Heliolune.SUN_MOON_HARMONY.asHolder();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.entityTags().contains(EVENT_TAG)) {
                continue;
            }
            player.removeTag(EVENT_TAG);
            if (player.hasEffect(holder)) {
                player.removeEffect(holder);
            }
            Heliolune.LOGGER.info("Heliolune sun-moon harmony event buff expired for {}",
                    player.getName().getString());
        }
    }

    private static void reconcileFlight(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean eligible = isSurvivalOrAdventure(player);
            boolean hasBuff = player.hasEffect(Heliolune.SUN_MOON_HARMONY.asHolder());
            boolean ownsFlight = player.entityTags().contains(FLIGHT_TAG);
            if (eligible && hasBuff) {
                if (!player.getAbilities().mayfly) {
                    player.getAbilities().mayfly = true;
                    player.addTag(FLIGHT_TAG);
                    player.onUpdateAbilities();
                }
            } else if (ownsFlight) {
                player.removeTag(FLIGHT_TAG);
                if (eligible && player.getAbilities().mayfly) {
                    player.getAbilities().mayfly = false;
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                }
            }
        }
    }

    public static boolean isSurvivalOrAdventure(ServerPlayer player) {
        GameType gameType = player.gameMode();
        return gameType == GameType.SURVIVAL || gameType == GameType.ADVENTURE;
    }

    public static double dayOf(long clockTicks) {
        return (clockTicks + FictionalCalendar.MIDNIGHT_OFFSET_TICKS) / 24000.0;
    }

    /**
     * Returns the next total solar eclipse at or after {@code fromDay}. Partial,
     * annular and hybrid eclipses are skipped: the event uses total eclipses only.
     * This helper is still used by the admin command for solar-eclipse triggers.
     */
    public static SolarEclipse nextTotalSolarEclipse(double fromDay) {
        double start = fromDay;
        for (int attempt = 0; attempt < MAX_SEARCH_WINDOWS; attempt++) {
            List<SolarEclipse> eclipses = EclipseCalculator.findSolarEclipses(start, start + SEARCH_SPAN_DAYS);
            for (SolarEclipse eclipse : eclipses) {
                if (eclipse.type() == SolarEclipseType.TOTAL && eclipse.greatestDay() >= fromDay) {
                    return eclipse;
                }
            }
            start += SEARCH_SPAN_DAYS;
        }
        return null;
    }
}
