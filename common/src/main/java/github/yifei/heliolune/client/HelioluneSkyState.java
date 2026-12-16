package github.yifei.heliolune.client;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.LunarPhase;
import github.yifei.heliolune.astronomy.MoonPosition;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.Observer;
import github.yifei.heliolune.astronomy.OrbitalModel;
import github.yifei.heliolune.astronomy.SolarEclipseTimeline;
import github.yifei.heliolune.astronomy.SolarEclipseVisual;
import github.yifei.heliolune.astronomy.SunPosition;
import github.yifei.heliolune.astronomy.Vec3;
import github.yifei.heliolune.astronomy.WorldProjection;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.List;

/**
 * Per-frame client sky state driven by the Heliolune astronomy model.
 *
 * <p>Visual placement of the Sun and Moon follows the vanilla rise/set
 * angles supplied by {@link SkyRenderState} (east at dawn, zenith at
 * noon/midnight, west at dusk), keeping the familiar Minecraft day/night
 * rhythm. Heliolune's astronomy model supplies angular radii, lunar phases,
 * libration and the global solar/lunar eclipse events. Eclipse geometry is
 * deliberately location-independent: both eclipses use the same geocentric
 * shadow model for every observer.</p>
 */
public final class HelioluneSkyState {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public record Snapshot(
            boolean active,
            long clockTicks,
            double day,
            LunarPhase phase,
            double phaseFraction,
            double illumination,
            double sunAngularRadiusDeg,
            double moonAngularRadiusDeg,
            Vec3 sunDirection,
            Vec3 moonDirection,
            double sunAltitudeDeg,
            double sunAzimuthDeg,
            double moonAltitudeDeg,
            double moonAzimuthDeg,
            double eclipseObscuration,
            double solarMoonX,
            double solarMoonY,
            double solarMoonRadiusRatio,
            double lunarShadowX,
            double lunarShadowY,
            double lunarUmbraRadius,
            double lunarPenumbraRadius,
            double librationLongitudeDeg,
            double librationLatitudeDeg,
            boolean lunarShadowActive,
            int moonEventTint,
            double moonVisualScale,
            boolean solarEclipseActive,
            boolean harmonyActive
    ) {
        public static final Snapshot INACTIVE = new Snapshot(
                false, 0L, 0.0, LunarPhase.NEW_MOON, 0.0, 0.0, 0.2666, 0.259,
                new Vec3(0.0, -1.0, 0.0), new Vec3(0.0, -1.0, 0.0),
                -90.0, 0.0, -90.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, false,
                0, 1.0, false, false);
    }

    private static volatile Snapshot current = Snapshot.INACTIVE;
    private static long lunarVisualDayKey = Long.MIN_VALUE;
    private static List<LunarEclipse> lunarVisualEclipses = List.of();
    private static long solarWindowDayKey = Long.MIN_VALUE;
    private static double solarWindowCenterDay = Double.NaN;
    private static long moonEventDayKey = Long.MIN_VALUE;
    private static MoonEventModel.State cachedMoonEventState;
    private static boolean logged;
    private static boolean loggedEclipse;
    private static boolean solarVisualActive;
    private static boolean harmonyVisualActive;
    private static final SolarEclipseTimeline solarTimeline = new SolarEclipseTimeline();
    private static java.lang.ref.WeakReference<ClientLevel> timelineLevel =
            new java.lang.ref.WeakReference<>(null);
    private static final StarFadeEnvelope starFadeEnvelope = new StarFadeEnvelope();
    private static java.lang.ref.WeakReference<ClientLevel> starFadeLevel =
            new java.lang.ref.WeakReference<>(null);
    private static long starFadeLastNanos;

    private HelioluneSkyState() {
    }

    public static Snapshot current() {
        return current;
    }

    public static Snapshot update(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state) {
        HelioluneClientConfig.loadIfNeeded();
        try {
            long frameNanos = System.nanoTime();
            double starDeltaSeconds = 0.0;
            if (starFadeLevel.get() == level) {
                if (starFadeLastNanos != 0L) {
                    starDeltaSeconds = (frameNanos - starFadeLastNanos) / 1.0e9;
                }
            } else {
                starFadeEnvelope.reset();
                starFadeLevel = new java.lang.ref.WeakReference<>(level);
            }
            starFadeLastNanos = frameNanos;
            long clock = level.getOverworldClockTime();
            double day = (clock + partialTicks + FictionalCalendar.MIDNIGHT_OFFSET_TICKS)
                    / (double) FictionalCalendar.TICKS_PER_DAY;
            SunPosition sun = OrbitalModel.sunAt(day);
            MoonPosition moon = OrbitalModel.moonAt(day);
            Observer observer = WorldProjection.DEFAULT.observerAt(camera.position().x, camera.position().z);
            double lat = observer.latitudeDeg();
            double lon = observer.longitudeDeg();

            // Visual placement uses the vanilla sky angles from the extracted
            // SkyRenderState (radians; Sun 0 at noon, Moon opposite the Sun).
            Vec3 sunDir = directionFromVanillaAngle(state.sunAngle);
            Vec3 moonDir = directionFromVanillaAngle(state.moonAngle);
            double sunAlt = altitudeDeg(sunDir);
            double sunAz = azimuthDeg(sunDir);
            double moonAlt = altitudeDeg(moonDir);
            double moonAz = azimuthDeg(moonDir);

            double moonRadiusRatio = moon.angularRadiusDeg() / sun.angularRadiusDeg();
            // Heliolune total solar eclipses are global events: a single noon
            // window per eclipse day, visible everywhere with the vanilla Sun
            // and Moon placement. Local topocentric eclipse paths are no longer
            // used for the sky or gameplay.
            long solarDayKey = (long) Math.floor(day);
            if (solarDayKey != solarWindowDayKey) {
                solarWindowDayKey = solarDayKey;
                solarWindowCenterDay = MoonEventModel.totalSolarEclipseWindowCenter(solarDayKey);
            }
            double coverage = 0.0;
            double solarMoonX = 0.0;
            double solarMoonY = 0.0;
            boolean eclipseActive = false;
            boolean totalSolarEclipse = false;
            if (timelineLevel.get() != level) {
                solarTimeline.reset();
                timelineLevel = new java.lang.ref.WeakReference<>(level);
            }
            SolarEclipseTimeline.Frame timeline = solarTimeline.update(day, solarWindowCenterDay);
            if (timeline.active()) {
                eclipseActive = true;
                SolarEclipseVisual.SolarShadow shadow =
                        SolarEclipseVisual.at(timeline.phase(), moonRadiusRatio);
                moonRadiusRatio = shadow.radiusRatio();
                solarMoonX = shadow.moonX();
                solarMoonY = shadow.moonY();
                coverage = shadow.coverage();
                totalSolarEclipse = coverage >= 0.999;
            }
            if (eclipseActive != solarVisualActive) {
                solarVisualActive = eclipseActive;
                Heliolune.LOGGER.info(
                        "Heliolune solar eclipse visual {} (day={}, coverage={}, moonOffset={},{})",
                        eclipseActive ? "started" : "ended", day, coverage, solarMoonX, solarMoonY);
            }
            if (totalSolarEclipse && !loggedEclipse) {
                loggedEclipse = true;
                Heliolune.LOGGER.info(
                        "Heliolune total solar eclipse visible (day={}, sunAlt={} deg, coverage={})",
                        day, sunAlt, coverage);
            } else if (!eclipseActive) {
                loggedEclipse = false;
            }
            // Lunar eclipse geometry, in units of the Moon's angular radius.
            // Total lunar eclipses are global midnight events: the real
            // instant is shifted to the closest midnight, and the shadow
            // geometry is evaluated at the corresponding real (unshifted)
            // day so the contact timings stay unchanged.
            double lunarShadowX = 0.0;
            double lunarShadowY = 0.0;
            double lunarUmbraRadius = 0.0;
            double lunarPenumbraRadius = 0.0;
            boolean lunarShadowActive = false;
            LunarPhase displayPhase = moon.phase();
            double displayPhaseFraction = moon.phaseFraction();
            double displayIllumination = moon.illumination();
            if (moonDir.y() > -0.05) {
                long dayKey = (long) Math.floor(day);
                if (dayKey != lunarVisualDayKey) {
                    lunarVisualDayKey = dayKey;
                    lunarVisualEclipses = LunarEclipseCalculator.findLunarEclipses(dayKey - 2.0, dayKey + 3.0);
                }
                LunarEclipse lunar = null;
                for (LunarEclipse candidate : lunarVisualEclipses) {
                    if (MoonEventModel.lunarEclipseC1Day(candidate) - 0.005 <= day
                            && day <= MoonEventModel.lunarEclipseC4Day(candidate) + 0.005) {
                        lunar = candidate;
                        break;
                    }
                }
                if (lunar != null) {
                    // The lunar eclipse model is geocentric, so use geocentric
                    // directions for the Earth's shadow. Topocentric Moon
                    // directions add up to ~1 degree (~4 lunar radii) of
                    // parallax, shifting totality away from the u2..u3 window.
                    double geometryDay = MoonEventModel.lunarEclipseGeometryDay(lunar, day);
                    SunPosition geometrySun = OrbitalModel.sunAt(geometryDay);
                    MoonPosition geometryMoon = OrbitalModel.moonAt(geometryDay);
                    Vec3 geoSun = OrbitalModel.toLocalSkyDirection(
                            OrbitalModel.sunVectorEr(geometrySun).normalize(), geometryDay, lat, lon);
                    Vec3 geoMoon = OrbitalModel.toLocalSkyDirection(
                            OrbitalModel.moonVectorEr(geometryMoon).normalize(), geometryDay, lat, lon);
                    Vec3 antiSun = geoSun.scale(-1.0);
                    Vec3 rightMoon = geoMoon.cross(UP);
                    if (rightMoon.length() < 1e-9) {
                        rightMoon = new Vec3(1.0, 0.0, 0.0);
                    }
                    rightMoon = rightMoon.normalize();
                    Vec3 upMoon = rightMoon.cross(geoMoon).normalize();
                    double moonRadiusRad = Math.toRadians(geometryMoon.angularRadiusDeg());
                    Vec3 shadowOffset = antiSun.sub(geoMoon);
                    lunarShadowX = shadowOffset.dot(rightMoon) / moonRadiusRad;
                    lunarShadowY = shadowOffset.dot(upMoon) / moonRadiusRad;
                    lunarUmbraRadius = lunar.umbraRadiusEr() / OrbitalModel.MOON_RADIUS_ER;
                    lunarPenumbraRadius = lunar.penumbraRadiusEr() / OrbitalModel.MOON_RADIUS_ER;
                    lunarShadowActive = true;
                    // The shifted midnight Moon may not be astronomically full
                    // at that exact instant, but a lunar eclipse can only be
                    // displayed with a full disc.
                    displayPhase = LunarPhase.FULL_MOON;
                    displayPhaseFraction = 0.5;
                    displayIllumination = 1.0;
                }
            }

            // Optical libration (first-order approximation, ±6° and ±5°).
            double librationLongitude = -Math.toDegrees(2.0 * OrbitalModel.MOON_ECCENTRICITY
                    * Math.sin(Math.toRadians(moon.meanAnomalyDeg())));
            double librationLatitude = -OrbitalModel.MOON_INCLINATION_DEG
                    * Math.sin(Math.toRadians(moon.argumentOfLatitudeDeg()));

            boolean overworld = state.skybox == DimensionType.Skybox.OVERWORLD;
            boolean harmonyActive = overworld && Minecraft.getInstance().player != null
                    && Minecraft.getInstance().player.hasEffect(Heliolune.SUN_MOON_HARMONY.asHolder());
            if (harmonyActive != harmonyVisualActive) {
                harmonyVisualActive = harmonyActive;
                Heliolune.LOGGER.info("Heliolune sun-moon harmony sky visual {} (day={})",
                        harmonyActive ? "active" : "inactive", day);
            }
            long eventDayKey = (long) Math.floor(day);
            if (eventDayKey != moonEventDayKey || cachedMoonEventState == null) {
                moonEventDayKey = eventDayKey;
                cachedMoonEventState = MoonEventModel.evaluate(day);
            }
            int moonEventTint = 0;
            double moonVisualScale = 1.0;
            if (cachedMoonEventState.supermoon()) {
                moonEventTint = 1;
                moonVisualScale = 1.14;
            } else if (cachedMoonEventState.micromoon()) {
                moonEventTint = 2;
                moonVisualScale = 0.86;
            } else if (cachedMoonEventState.blueMoon()) {
                moonEventTint = 3;
            } else if (cachedMoonEventState.harvestMoon()) {
                moonEventTint = 4;
            } else if (cachedMoonEventState.huntersMoon()) {
                moonEventTint = 5;
            }
            Snapshot snapshot = new Snapshot(
                    overworld, clock, day, displayPhase, displayPhaseFraction, displayIllumination,
                    sun.angularRadiusDeg(), moon.angularRadiusDeg(),
                    sunDir, moonDir, sunAlt, sunAz, moonAlt, moonAz,
                    coverage, solarMoonX, solarMoonY, moonRadiusRatio,
                    lunarShadowX, lunarShadowY, lunarUmbraRadius, lunarPenumbraRadius,
                    librationLongitude, librationLatitude, lunarShadowActive,
                    moonEventTint, moonVisualScale, eclipseActive, harmonyActive);
            current = snapshot;

            HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
            if (overworld && config.darkenSkyDuringEclipse()) {
                if (coverage > 0.0 && state.skyColor != null) {
                    float dim = (float) (1.0 - 0.88 * Math.pow(coverage, 3.0));
                    state.skyColor = new Vector3f(state.skyColor).mul(dim);
                    if (state.sunriseAndSunsetColor != null) {
                        Vector4f sunset = new Vector4f(state.sunriseAndSunsetColor);
                        sunset.x *= dim;
                        sunset.y *= dim;
                        sunset.z *= dim;
                        state.sunriseAndSunsetColor = sunset;
                    }
                }
                // Stars fade in and out over several seconds instead of
                // popping on when coverage crosses a single threshold. The
                // envelope keeps decaying after the eclipse ends.
                float vanillaStars = state.starBrightness;
                state.starBrightness = starFadeEnvelope.update(
                        vanillaStars, coverage, state.rainBrightness, starDeltaSeconds);
            } else {
                starFadeEnvelope.reset();
            }

            if (!logged) {
                logged = true;
                Heliolune.LOGGER.info(
                        "Heliolune sky state active (day={}, phase={}, sunAlt={} deg, moonAlt={} deg, moonR={} deg, sunR={} deg)",
                        day, moon.phase(), sunAlt, moonAlt,
                        moon.angularRadiusDeg(), sun.angularRadiusDeg());
            }
            return snapshot;
        } catch (Throwable throwable) {
            Heliolune.LOGGER.error("Heliolune sky state update failed; falling back to vanilla sun/moon", throwable);
            current = Snapshot.INACTIVE;
            return Snapshot.INACTIVE;
        }
    }

    private static double altitudeDeg(Vec3 direction) {
        return Math.toDegrees(Math.asin(clamp(direction.y(), -1.0, 1.0)));
    }

    /**
     * Converts a vanilla sky rotation angle (radians) to a local sky
     * direction (+X east, +Y up, -Z north). Matches vanilla sky geometry:
     * 0 points to the zenith, 90 degrees to the west and 270 to the east.
     */
    private static Vec3 directionFromVanillaAngle(float angleRad) {
        return new Vec3(-Math.sin(angleRad), Math.cos(angleRad), 0.0);
    }

    private static double azimuthDeg(Vec3 direction) {
        return OrbitalModel.normalize360(Math.toDegrees(Math.atan2(direction.x(), -direction.z())));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
