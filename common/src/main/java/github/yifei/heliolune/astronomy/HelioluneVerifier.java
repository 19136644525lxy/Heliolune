package github.yifei.heliolune.astronomy;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * P1 deterministic verification. It checks internal consistency and returns
 * translatable lines for the /heliolune verify command and unit tests.
 */
public final class HelioluneVerifier {
    private HelioluneVerifier() {
    }

    public static List<Component> run() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("heliolune.verify.header"));
        lines.add(Component.translatable("heliolune.verify.calendar.epoch",
                FictionalCalendar.formatDayNumber(0),
                yesNo(FictionalCalendar.isLeapYear(3000)),
                Long.toString(leapYears(3000, 400))));
        lines.add(Component.translatable("heliolune.verify.calendar.day_samples",
                FictionalCalendar.formatDayNumber(365),
                FictionalCalendar.formatDayNumber(366),
                FictionalCalendar.formatDayNumber(1461)));

        MoonPosition moon0 = OrbitalModel.moonAt(0.0);
        MoonPosition moon1 = OrbitalModel.moonAt(OrbitalModel.SYNODIC_MONTH_DAYS);
        lines.add(Component.translatable("heliolune.verify.moon.phase",
                fmt("%.4f", moon0.illumination()), phaseName(moon0.phase()),
                fmt("%.4f", moon1.illumination()), phaseName(moon1.phase())));
        long supermoons = 0;
        long fullMoons = 0;
        for (int k = 0; k < 136; k++) {
            double t = (k + 0.5) * OrbitalModel.SYNODIC_MONTH_DAYS;
            fullMoons++;
            if (OrbitalModel.moonAt(t).distanceKm() <= 361000.0) {
                supermoons++;
            }
        }
        lines.add(Component.translatable("heliolune.verify.supermoon",
                Long.toString(fullMoons), Long.toString(supermoons)));

        double startDay = 0.0;
        double endDay = OrbitalModel.TROPICAL_YEAR_DAYS * 11.0;
        List<SolarEclipse> solar = EclipseCalculator.findSolarEclipses(startDay, endDay);
        Map<SolarEclipseType, Integer> solarCounts = new EnumMap<>(SolarEclipseType.class);
        for (SolarEclipse eclipse : solar) {
            solarCounts.merge(eclipse.type(), 1, Integer::sum);
        }
        lines.add(Component.translatable("heliolune.verify.solar.summary",
                Integer.toString(solar.size()), fmt("%.1f", endDay),
                Integer.toString(solarCounts.getOrDefault(SolarEclipseType.PARTIAL, 0)),
                Integer.toString(solarCounts.getOrDefault(SolarEclipseType.ANNULAR, 0)),
                Integer.toString(solarCounts.getOrDefault(SolarEclipseType.TOTAL, 0)),
                Integer.toString(solarCounts.getOrDefault(SolarEclipseType.HYBRID, 0))));
        for (int i = 0; i < Math.min(4, solar.size()); i++) {
            SolarEclipse e = solar.get(i);
            lines.add(Component.translatable("heliolune.verify.solar.item",
                    Integer.toString(i + 1),
                    FictionalCalendar.formatDayNumber((long) Math.floor(e.greatestDay())),
                    fmt("%.3f", e.greatestDay()),
                    Component.translatable(e.type().translationKey()),
                    fmt("%.3f", e.gamma()),
                    fmt("%.3f", e.magnitude()),
                    fmt("%.1f", e.pathWidthKm()),
                    fmt("%.1f", e.maxDurationGameSeconds()),
                    Integer.toString(e.centerline().size()),
                    fmt("%.3f", e.pathStartDay()),
                    fmt("%.3f", e.pathEndDay())));
        }

        SolarEclipse centerTest = null;
        for (SolarEclipse e : solar) {
            if (e.totalInNature()) {
                centerTest = e;
                break;
            }
        }
        if (centerTest == null) {
            for (SolarEclipse e : solar) {
                if (e.central()) {
                    centerTest = e;
                    break;
                }
            }
        }
        if (centerTest != null && centerTest.central() && !centerTest.centerline().isEmpty()) {
            EclipsePathPoint point = centerTest.centerline().get(centerTest.centerline().size() / 2);
            Observer centerObserver = new Observer(point.latitudeDeg(), point.longitudeDeg());
            LocalCircumstances local = EclipseCalculator.localCircumstances(centerObserver, centerTest);
            double[] world = WorldProjection.DEFAULT.worldXZ(point.latitudeDeg(), point.longitudeDeg());
            Observer roundTrip = WorldProjection.DEFAULT.observerAt(world[0], world[1]);
            boolean centerOk = local.visible()
                    && (centerTest.type() == SolarEclipseType.ANNULAR
                    ? local.type() == SolarEclipseType.ANNULAR
                    : local.type() == SolarEclipseType.TOTAL);
            double roundTripError = Math.abs(roundTrip.latitudeDeg() - centerObserver.latitudeDeg())
                    + Math.abs(OrbitalModel.normalize180(roundTrip.longitudeDeg() - centerObserver.longitudeDeg()));
            lines.add(Component.translatable("heliolune.verify.local.center",
                    FictionalCalendar.formatDayNumber((long) Math.floor(centerTest.greatestDay())),
                    fmt("%.3f", centerTest.gamma()),
                    yesNo(local.visible()),
                    Component.translatable(local.type().translationKey()),
                    fmt("%.3f", local.magnitude()),
                    fmt("%.1f", local.totalityGameSeconds()),
                    fmt("%.5f", local.c1Day()),
                    fmt("%.5f", local.c4Day()),
                    fmt("%.1f", local.sunAltitudeAtMaxDeg()),
                    fmt("%.5f", roundTripError),
                    centerOk ? "CenterCheck=OK" : "CenterCheck=FAIL"));
            double speed = WorldProjection.DEFAULT.shadowSpeedBlocksPerGameSecond(centerTest.centerline());
            lines.add(Component.translatable("heliolune.verify.local.speed", fmt("%.1f", speed)));
            EclipsePathPoint first = centerTest.centerline().get(0);
            EclipsePathPoint middle = centerTest.centerline().get(centerTest.centerline().size() / 2);
            EclipsePathPoint last = centerTest.centerline().get(centerTest.centerline().size() - 1);
            lines.add(Component.translatable("heliolune.verify.path.geometry",
                    Integer.toString(centerTest.centerline().size()),
                    fmt("%.2f", first.latitudeDeg()), fmt("%.2f", first.longitudeDeg()), fmt("%.1f", first.widthKm()),
                    fmt("%.2f", middle.latitudeDeg()), fmt("%.2f", middle.longitudeDeg()), fmt("%.1f", middle.widthKm()),
                    fmt("%.2f", last.latitudeDeg()), fmt("%.2f", last.longitudeDeg()), fmt("%.1f", last.widthKm())));
        } else {
            lines.add(Component.translatable("heliolune.verify.local.none"));
        }

        List<LunarEclipse> lunar = LunarEclipseCalculator.findLunarEclipses(startDay, endDay);
        Map<LunarEclipseType, Integer> lunarCounts = new EnumMap<>(LunarEclipseType.class);
        for (LunarEclipse eclipse : lunar) {
            lunarCounts.merge(eclipse.type(), 1, Integer::sum);
        }
        lines.add(Component.translatable("heliolune.verify.lunar.summary",
                Integer.toString(lunar.size()),
                Integer.toString(lunarCounts.getOrDefault(LunarEclipseType.PENUMBRAL, 0)),
                Integer.toString(lunarCounts.getOrDefault(LunarEclipseType.PARTIAL, 0)),
                Integer.toString(lunarCounts.getOrDefault(LunarEclipseType.TOTAL, 0))));
        for (int i = 0; i < Math.min(2, lunar.size()); i++) {
            LunarEclipse e = lunar.get(i);
            lines.add(Component.translatable("heliolune.verify.lunar.item",
                    Integer.toString(i + 1),
                    FictionalCalendar.formatDayNumber((long) Math.floor(e.greatestDay())),
                    Component.translatable(e.type().translationKey()),
                    fmt("%.3f", e.gamma()),
                    fmt("%.3f", e.umbralMagnitude()),
                    fmt("%.1f", e.totalityGameSeconds())));
        }

        FictionalCalendar.CalendarDate aug13 = new FictionalCalendar.CalendarDate(3000, 8, 13);
        List<MeteorShower> active = MeteorShower.activeOn(aug13);
        double rate = MeteorShower.expectedRatePerHour(aug13, 0.0);
        List<Component> showerNames = new ArrayList<>();
        for (MeteorShower shower : active) {
            showerNames.add(Component.translatable(shower.translationKey()));
        }
        lines.add(Component.translatable("heliolune.verify.meteor",
                Integer.toString(active.size()), fmt("%.1f", rate), joinComponents(showerNames)));
        lines.add(Component.translatable("heliolune.verify.solar_cycle",
                fmt("%.3f", SolarCycle.activityIndex(0.0)),
                Component.translatable(SolarCycle.phaseAt(0.0).translationKey()),
                fmt("%.3f", SolarCycle.activityIndex(OrbitalModel.TROPICAL_YEAR_DAYS * 11.0)),
                fmt("%.1f", GeomagneticIndex.kpAt(0.0)),
                Integer.toString(GeomagneticIndex.kpIndex(0.0)),
                fmt("%.2f", GeomagneticIndex.auroraProbability(0.0, 65.0))));
        lines.add(Component.translatable("heliolune.verify.limits"));
        return lines;
    }

    private static Component phaseName(LunarPhase phase) {
        return Component.translatable(phase.translationKey());
    }

    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "heliolune.value.yes" : "heliolune.value.no");
    }

    private static Component joinComponents(List<Component> parts) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                result.append(", ");
            }
            result.append(parts.get(i));
        }
        return result;
    }

    private static String fmt(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }

    private static long leapYears(long startYear, int count) {
        long total = 0;
        for (int i = 0; i < count; i++) {
            if (FictionalCalendar.isLeapYear(startYear + i)) {
                total++;
            }
        }
        return total;
    }
}
