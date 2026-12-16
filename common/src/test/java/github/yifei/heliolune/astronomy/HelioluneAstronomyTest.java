package github.yifei.heliolune.astronomy;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import github.yifei.heliolune.TestLanguageSupport;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.EnumMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelioluneAstronomyTest {
    private static List<SolarEclipse> solar;
    private static List<LunarEclipse> lunar;

    @BeforeAll
    static void computeDatasetOnce() {
        double end = OrbitalModel.TROPICAL_YEAR_DAYS * 11.0;
        solar = EclipseCalculator.findSolarEclipses(0.0, end);
        lunar = LunarEclipseCalculator.findLunarEclipses(0.0, end);
    }

    @Test
    void fictionalCalendarStartsAt3000AndUsesLeapRule() {
        FictionalCalendar.CalendarDate epoch = new FictionalCalendar.CalendarDate(3000, 1, 1);
        assertEquals(0L, FictionalCalendar.toDayNumber(epoch));
        assertEquals(epoch, FictionalCalendar.fromDayNumber(0));
        assertTrue(FictionalCalendar.isLeapYear(3000));
        assertEquals(366, FictionalCalendar.daysInYear(3000));
        assertEquals(365, FictionalCalendar.daysInYear(3001));
        assertEquals(4L * 365 + 1, FictionalCalendar.toDayNumber(new FictionalCalendar.CalendarDate(3004, 1, 1)));
        assertEquals(new FictionalCalendar.CalendarDate(3001, 1, 1), FictionalCalendar.fromDayNumber(366));
        assertEquals("3000-01-01", FictionalCalendar.formatDayNumber(0));
        long leapYears = 0;
        for (long year = 3000; year < 3400; year++) {
            if (FictionalCalendar.isLeapYear(year)) {
                leapYears++;
            }
        }
        assertEquals(100L, leapYears);
    }

    @Test
    void gameTimeMapsToCalendarMidnightAndMorning() {
        FictionalCalendar.CalendarMoment morning = FictionalCalendar.momentFromGameTime(0L);
        assertEquals(new FictionalCalendar.CalendarDate(3000, 1, 1), morning.date());
        assertEquals(0.25, morning.dayFraction(), 1e-12);
        FictionalCalendar.CalendarMoment midnight = FictionalCalendar.momentFromGameTime(18000L);
        assertEquals(new FictionalCalendar.CalendarDate(3000, 1, 2), midnight.date());
        assertEquals(0.0, midnight.dayFraction(), 1e-12);
    }

    @Test
    void moonPhasesReturnToNewMoonAfterOneSynodicMonth() {
        MoonPosition start = OrbitalModel.moonAt(0.0);
        assertTrue(start.illumination() < 1e-4, "epoch should be a new moon, illumination=" + start.illumination());
        assertEquals(LunarPhase.NEW_MOON, start.phase());
        MoonPosition full = OrbitalModel.moonAt(OrbitalModel.SYNODIC_MONTH_DAYS * 0.5);
        assertTrue(full.illumination() > 0.995, "half synodic month should be a full moon, illumination=" + full.illumination());
        assertEquals(LunarPhase.FULL_MOON, full.phase());
        MoonPosition next = OrbitalModel.moonAt(OrbitalModel.SYNODIC_MONTH_DAYS);
        assertTrue(next.illumination() < 1e-3, "next synodic month should be new moon, illumination=" + next.illumination());
        assertEquals(LunarPhase.NEW_MOON, next.phase());
    }

    @Test
    void solarEclipseDatasetContainsAllMainTypes() {
        assertFalse(solar.isEmpty());
        assertTrue(solar.size() >= 30 && solar.size() <= 55, "11-year solar eclipse count=" + solar.size());
        Map<SolarEclipseType, Integer> counts = new EnumMap<>(SolarEclipseType.class);
        for (SolarEclipse eclipse : solar) {
            counts.merge(eclipse.type(), 1, Integer::sum);
            assertTrue(eclipse.gamma() < 1.8);
            assertTrue(eclipse.magnitude() > 0.0);
            assertTrue(eclipse.obscuration() >= 0.0 && eclipse.obscuration() <= 1.0);
            if (eclipse.central()) {
                assertTrue(eclipse.pathWidthKm() > 0.0);
                assertTrue(eclipse.centerline().size() >= 2);
                assertTrue(eclipse.pathStartDay() <= eclipse.greatestDay());
                assertTrue(eclipse.pathEndDay() >= eclipse.greatestDay());
            }
        }
        assertTrue(counts.getOrDefault(SolarEclipseType.TOTAL, 0) > 0, "no total eclipse in 11 years");
        assertTrue(counts.getOrDefault(SolarEclipseType.ANNULAR, 0) > 0, "no annular eclipse in 11 years");
        assertTrue(counts.getOrDefault(SolarEclipseType.PARTIAL, 0) > 0, "no partial eclipse in 11 years");
    }

    @Test
    void totalEclipseCenterlineProducesLocalTotality() {
        SolarEclipse total = solar.stream().filter(e -> e.type() == SolarEclipseType.TOTAL).findFirst().orElse(null);
        assertNotNull(total, "need a total eclipse sample");
        assertFalse(total.centerline().isEmpty());
        EclipsePathPoint midpoint = total.centerline().get(total.centerline().size() / 2);
        Observer observer = new Observer(midpoint.latitudeDeg(), midpoint.longitudeDeg());
        LocalCircumstances local = EclipseCalculator.localCircumstances(observer, total);
        assertTrue(local.visible());
        assertEquals(SolarEclipseType.TOTAL, local.type());
        assertTrue(local.magnitude() >= 0.99, "magnitude=" + local.magnitude());
        assertTrue(local.obscuration() > 0.9);
        assertTrue(local.totalityGameSeconds() > 0.0);
        assertTrue(local.c1Day() < local.c2Day());
        assertTrue(local.c2Day() < local.maxDay());
        assertTrue(local.maxDay() < local.c3Day());
        assertTrue(local.c3Day() < local.c4Day());
        assertTrue(local.sunAltitudeAtMaxDeg() > 0.0);
        Observer antipode = new Observer(-midpoint.latitudeDeg(), offsetLongitude(midpoint.longitudeDeg() + 180.0));
        LocalCircumstances night = EclipseCalculator.localCircumstances(antipode, total);
        assertFalse(night.visible(), "antipode must not see the eclipse");
    }

    @Test
    void annularEclipseCenterlineProducesLocalAnnularity() {
        SolarEclipse annular = solar.stream().filter(e -> e.type() == SolarEclipseType.ANNULAR).findFirst().orElse(null);
        assertNotNull(annular, "need an annular eclipse sample");
        EclipsePathPoint midpoint = annular.centerline().get(annular.centerline().size() / 2);
        LocalCircumstances local = EclipseCalculator.localCircumstances(
                new Observer(midpoint.latitudeDeg(), midpoint.longitudeDeg()), annular);
        assertTrue(local.visible());
        assertEquals(SolarEclipseType.ANNULAR, local.type());
        assertTrue(local.magnitude() < 1.0, "annular magnitude must be below 1");
        assertTrue(local.obscuration() < 1.0);
        assertEquals(0.0, local.totalityGameSeconds(), 1e-9);
    }

    @Test
    void lunarEclipseDatasetIsConsistent() {
        assertFalse(lunar.isEmpty());
        assertTrue(lunar.size() >= 30 && lunar.size() <= 55, "11-year lunar eclipse count=" + lunar.size());
        Map<LunarEclipseType, Integer> counts = new EnumMap<>(LunarEclipseType.class);
        for (LunarEclipse eclipse : lunar) {
            counts.merge(eclipse.type(), 1, Integer::sum);
            assertTrue(eclipse.gamma() >= 0.0);
            assertTrue(eclipse.penumbralMagnitude() > 0.0);
            assertTrue(eclipse.c1Day() < eclipse.greatestDay());
            assertTrue(eclipse.c4Day() > eclipse.greatestDay());
            if (eclipse.type() == LunarEclipseType.TOTAL) {
                assertTrue(eclipse.total());
                assertTrue(eclipse.totalityGameSeconds() > 0.0);
                assertTrue(eclipse.u1Day() < eclipse.u2Day());
                assertTrue(eclipse.u2Day() < eclipse.u3Day());
                assertTrue(eclipse.u3Day() < eclipse.u4Day());
            }
        }
        assertTrue(counts.getOrDefault(LunarEclipseType.TOTAL, 0) > 0, "no total lunar eclipse in 11 years");
        assertTrue(counts.getOrDefault(LunarEclipseType.PARTIAL, 0) > 0, "no partial lunar eclipse in 11 years");
        assertTrue(counts.getOrDefault(LunarEclipseType.PENUMBRAL, 0) > 0, "no penumbral lunar eclipse in 11 years");
    }

    @Test
    void boostedInclinationRaisesTotalEclipseRates() {
        assertEquals(3.5, OrbitalModel.MOON_INCLINATION_DEG, 1e-12);
        long totalSolar = solar.stream().filter(e -> e.type() == SolarEclipseType.TOTAL).count();
        long totalLunar = lunar.stream().filter(e -> e.type() == LunarEclipseType.TOTAL).count();
        assertTrue(totalSolar >= 11, "11-year total solar eclipse count=" + totalSolar);
        assertTrue(totalLunar >= 9, "11-year total lunar eclipse count=" + totalLunar);
    }

    @Test
    void meteorShowersAreActiveNearTheirPeaks() {
        FictionalCalendar.CalendarDate perseidsPeak = new FictionalCalendar.CalendarDate(3000, 8, 13);
        List<MeteorShower> active = MeteorShower.activeOn(perseidsPeak);
        assertTrue(active.stream().anyMatch(s -> s.id().equals("perseids")));
        MeteorShower perseids = MeteorShower.ALL.stream().filter(s -> s.id().equals("perseids")).findFirst().orElseThrow();
        assertTrue(perseids.activityAt(perseidsPeak) > 0.95);
        assertTrue(MeteorShower.expectedRatePerHour(perseidsPeak, 0.0) >= 90.0);
        MeteorShower quadrantids = MeteorShower.ALL.stream().filter(s -> s.id().equals("quadrantids")).findFirst().orElseThrow();
        assertTrue(quadrantids.activeAt(new FictionalCalendar.CalendarDate(3000, 1, 4)));
        assertTrue(quadrantids.activeAt(new FictionalCalendar.CalendarDate(3000, 12, 30)));
        assertEquals(0.0, MeteorShower.expectedRatePerHour(new FictionalCalendar.CalendarDate(3000, 3, 1), 0.0), 1e-9);
    }

    @Test
    void solarCycleAndGeomagneticModelsStayInRange() {
        assertEquals(1.0, SolarCycle.activityIndex(SolarCycle.REFERENCE_MAXIMUM_DAY), 1e-12);
        double halfCycleLater = SolarCycle.REFERENCE_MAXIMUM_DAY
                + SolarCycle.CYCLE_YEARS * OrbitalModel.TROPICAL_YEAR_DAYS * 0.5;
        assertEquals(0.0, SolarCycle.activityIndex(halfCycleLater), 1e-9);
        assertEquals(1.0, SolarCycle.activityIndex(SolarCycle.REFERENCE_MAXIMUM_DAY
                + SolarCycle.CYCLE_YEARS * OrbitalModel.TROPICAL_YEAR_DAYS), 1e-9);
        for (int i = 0; i < 400; i++) {
            double day = i * 11.37;
            double kp = GeomagneticIndex.kpAt(day);
            assertTrue(kp >= 0.0 && kp <= 9.0);
            assertTrue(SolarCycle.flareProbabilityPerDay(day) > 0.0);
            assertTrue(SolarCycle.cmeProbabilityGivenFlare(day) > 0.0);
            double travel = GeomagneticIndex.cmeTravelDays(day);
            assertTrue(travel >= 1.0 && travel <= 2.0);
            assertTrue(GeomagneticIndex.auroraProbability(day, 65.0) >= GeomagneticIndex.auroraProbability(day, 10.0));
        }
    }

    @Test
    void worldProjectionRoundTripsAndHasExpectedScale() {
        WorldProjection projection = WorldProjection.DEFAULT;
        for (double lat : new double[]{-80.0, -45.0, 0.0, 12.5, 44.0, 46.0, 80.0}) {
            for (double lon : new double[]{-179.0, -30.0, 0.0, 35.0, 179.0}) {
                double[] xz = projection.worldXZ(lat, lon);
                Observer back = projection.observerAt(xz[0], xz[1]);
                assertEquals(lat, back.latitudeDeg(), 1e-9);
                assertEquals(0.0, OrbitalModel.normalize180(back.longitudeDeg() - lon), 1e-9);
            }
        }
        assertEquals(1.0, projection.blocksPerDegree() / 1000.0, 1e-12);
        assertEquals(111.32 / 1000.0, projection.kmPerBlock(), 1e-12);
    }

    @Test
    void skyDirectionsAreNormalizedAndFollowDayCycle() {
        for (double day : new double[]{0.0, 0.25, 0.5, 0.75, 15.14}) {
            Vec3 sun = OrbitalModel.sunSkyDirection(day, 45.0, 0.0);
            Vec3 moon = OrbitalModel.moonSkyDirection(day, 45.0, 0.0);
            assertEquals(1.0, sun.length(), 1e-6, "sun direction day=" + day);
            assertEquals(1.0, moon.length(), 1e-6, "moon direction day=" + day);
        }
        assertTrue(OrbitalModel.sunSkyDirection(0.5, 45.0, 0.0).y() > 0.3, "noon sun should be well above the horizon");
        assertTrue(OrbitalModel.sunSkyDirection(0.0, 45.0, 0.0).y() < -0.7, "midnight sun should be well below the horizon");
        assertTrue(OrbitalModel.moonSkyDirection(15.14, 45.0, 0.0).y() > 0.6, "full moon sample should be high in the sky");
    }

    @Test
    void verifierOutputIsCompleteAndPassesCenterCheck() {
        Language original = Language.getInstance();
        try {
            for (String locale : List.of("en_us", "zh_cn")) {
                Language.inject(TestLanguageSupport.load(locale));
                List<Component> lines = HelioluneVerifier.run();
                String output = lines.stream().map(Component::getString).collect(Collectors.joining("\n"));
                List<String> labels = locale.equals("en_us")
                        ? List.of("[Calendar]", "[Moon]", "[Solar eclipses]", "[Lunar eclipses]",
                        "[Local]", "[Meteor showers]", "[Solar cycle]")
                        : List.of("[日历]", "[月相]", "[日食]", "[月食]",
                        "[Local]", "[流星雨]", "[太阳周期]");
                for (String label : labels) {
                    assertTrue(output.contains(label), locale + " missing " + label + ":\n" + output);
                }
                assertTrue(output.contains("CenterCheck=OK"), output);
                assertFalse(output.contains("CenterCheck=FAIL"));
                assertFalse(output.contains("NaN"), output);
                assertFalse(output.contains("heliolune."),
                        locale + " leaked a translation key:\n" + output);
            }
        } finally {
            Language.inject(original);
        }
    }

    private static double offsetLongitude(double longitude) {
        return OrbitalModel.normalize180(longitude);
    }
}
