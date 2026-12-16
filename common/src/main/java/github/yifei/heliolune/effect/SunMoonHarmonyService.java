package github.yifei.heliolune.effect;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.Observer;
import github.yifei.heliolune.astronomy.OrbitalModel;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import github.yifei.heliolune.astronomy.Vec3;
import github.yifei.heliolune.astronomy.WorldProjection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side driver for the Sun-Moon Harmony event.
 *
 * <p>The event is tied to total solar eclipses of the fictional calendar: it fires
 * in the global noon window of every total solar eclipse (never at a random time,
 * never for partial/annular eclipses). During that window, survival/adventure
 * players in the overworld receive the single custom buff regardless of their
 * position. Total solar eclipses emit no title/action-bar notice or forecast.</p>
 */
public final class SunMoonHarmonyService {
    /**
     * Half-window around the global noon eclipse window center, in in-game days
     * (0.01 day is about 12 seconds of real time at 20 ticks per second). Within
     * this window every eligible player is granted the buff once, so a player
     * joining a few seconds late still receives it.
     */
    public static final double TRIGGER_WINDOW_DAYS = 0.01;
    private static final double SEARCH_SPAN_DAYS = 800.0;
    private static final int MAX_SEARCH_WINDOWS = 40;
    /** Persistent entity tag marking players whose flight permission came from the Harmony buff. */
    public static final String FLIGHT_TAG = "heliolune_sun_moon_flight";

    private static MinecraftServer cachedServer;
    private static SolarEclipse cachedEclipse;
    private static double activeEclipseDay = Double.NaN;
    private static final Set<UUID> grantedForEclipse = new HashSet<>();
    private static boolean loggedActive;
    private static boolean loggedError;

    private SunMoonHarmonyService() {
    }

    public static void tick(MinecraftServer server) {
        try {
            if (server != cachedServer) {
                cachedServer = server;
                cachedEclipse = null;
                activeEclipseDay = Double.NaN;
                grantedForEclipse.clear();
                loggedActive = false;
                loggedError = false;
            }
            HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
            ServerLevel overworld = server.overworld();
            double day = dayOf(overworld.getOverworldClockTime());
            if (config.enabled()) {
                advanceCache(day);
                if (cachedEclipse != null && isTriggerMoment(cachedEclipse, day)) {
                    if (Double.compare(activeEclipseDay, cachedEclipse.greatestDay()) != 0) {
                        activeEclipseDay = cachedEclipse.greatestDay();
                        grantedForEclipse.clear();
                    }
                    grantForEclipse(server, cachedEclipse, config.durationSeconds() * 20);
                }
            }
            reconcileFlight(server);
        } catch (Throwable throwable) {
            if (!loggedError) {
                loggedError = true;
                Heliolune.LOGGER.error("Heliolune sun-moon harmony tick failed", throwable);
            }
        }
    }

    private static void advanceCache(double day) {
        if (cachedEclipse == null) {
            cachedEclipse = nextTotalSolarEclipse(day - TRIGGER_WINDOW_DAYS);
            if (cachedEclipse != null) {
                if (!loggedActive) {
                    loggedActive = true;
                    Heliolune.LOGGER.info("Heliolune sun-moon harmony active (next total solar eclipse day={})",
                            cachedEclipse.greatestDay());
                }
            }
            return;
        }
        if (day > MoonEventModel.solarEclipseWindowCenter(cachedEclipse.greatestDay()) + TRIGGER_WINDOW_DAYS) {
            cachedEclipse = nextTotalSolarEclipse(cachedEclipse.greatestDay() + 0.5);
        }
    }

    private static void grantForEclipse(MinecraftServer server, SolarEclipse eclipse, int durationTicks) {
        ServerLevel overworld = server.overworld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != overworld || !player.isAlive() || !isSurvivalOrAdventure(player)) {
                continue;
            }
            if (!grantedForEclipse.add(player.getUUID())) {
                continue;
            }
            MobEffectInstance instance = new MobEffectInstance(
                    Heliolune.SUN_MOON_HARMONY.asHolder(), durationTicks, 0, false, false, true);
            player.addEffect(instance);
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.addTag(FLIGHT_TAG);
                player.onUpdateAbilities();
            }
            Heliolune.LOGGER.info("Heliolune sun-moon harmony granted to {} for {} ticks (total solar eclipse day={})",
                    player.getName().getString(), durationTicks, eclipse.greatestDay());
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

    public static boolean isTriggerMoment(SolarEclipse eclipse, double day) {
        return Math.abs(day - MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay()))
                <= TRIGGER_WINDOW_DAYS;
    }

    /**
     * Returns the next total solar eclipse at or after {@code fromDay}. Partial,
     * annular and hybrid eclipses are skipped: the event uses total eclipses only.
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

    /**
     * Both the Sun and the Moon must be above the horizon for the observer at the
     * given world coordinates at the eclipse's greatest day.
     */
    public static boolean isSunAndMoonUp(double day, double worldX, double worldZ) {
        Observer observer = WorldProjection.DEFAULT.observerAt(worldX, worldZ);
        Vec3 sun = OrbitalModel.sunSkyDirection(day, observer.latitudeDeg(), observer.longitudeDeg());
        Vec3 moon = OrbitalModel.moonSkyDirection(day, observer.latitudeDeg(), observer.longitudeDeg());
        return sun.y() > 0.0 && moon.y() > 0.0;
    }
}
