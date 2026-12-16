package github.yifei.heliolune.astronomy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoonEventModelTest {
    private static final Set<String> ALLOWED_KEYS = Set.of(
            "heliolune.event.supermoon",
            "heliolune.event.micromoon",
            "heliolune.event.blue_moon",
            "heliolune.event.black_moon",
            "heliolune.event.harvest_moon",
            "heliolune.event.hunters_moon"
    );

    @Test
    void sampleMoonEventsMatchTheModel() {
        MoonEventModel.State supermoon = MoonEventModel.evaluate(14.5);
        assertTrue(supermoon.fullMoon(), "day 14 is a full moon");
        assertTrue(supermoon.supermoon(), "day 14 is a supermoon");
        assertTrue(supermoon.moonDistanceEr() <= MoonEventModel.SUPERMOON_MAX_DISTANCE_ER);

        MoonEventModel.State blackMoon = MoonEventModel.evaluate(29.5);
        assertTrue(blackMoon.newMoon(), "day 29 is a new moon");
        assertTrue(blackMoon.blackMoon(), "day 29 is the second new moon of the month");
        assertFalse(blackMoon.fullMoon());

        MoonEventModel.State micromoon = MoonEventModel.evaluate(162.5);
        assertTrue(micromoon.fullMoon());
        assertTrue(micromoon.micromoon());
        assertTrue(micromoon.moonDistanceEr() >= MoonEventModel.MICROMOON_MIN_DISTANCE_ER);

        MoonEventModel.State harvest = MoonEventModel.evaluate(251.5);
        assertTrue(harvest.harvestMoon(), "day 251 is the Harvest Moon");
        assertTrue(harvest.fullMoon());

        MoonEventModel.State hunters = MoonEventModel.evaluate(280.5);
        assertTrue(hunters.huntersMoon(), "day 280 is the Hunter's Moon");
        assertTrue(hunters.fullMoon());

        MoonEventModel.State blueMoon = MoonEventModel.evaluate(516.5);
        assertTrue(blueMoon.fullMoon());
        assertTrue(blueMoon.blueMoon(), "day 516 is a Blue Moon");
    }

    @Test
    void ordinaryDaysHaveNoSpecialEventFlags() {
        MoonEventModel.State state = MoonEventModel.evaluate(100.5);
        assertFalse(state.supermoon());
        assertFalse(state.micromoon());
        assertFalse(state.blueMoon());
        assertFalse(state.blackMoon());
        assertFalse(state.harvestMoon());
        assertFalse(state.huntersMoon());
        assertFalse(state.bloodMoon());
        assertFalse(state.totalSolarEclipse());
        assertTrue(state.notificationKeys().isEmpty());
    }

    @Test
    void totalLunarEclipseIsBloodMoonAndNotInDailyKeys() {
        List<LunarEclipse> eclipses = LunarEclipseCalculator.findLunarEclipses(0.0, 1200.0);
        LunarEclipse total = eclipses.stream()
                .filter(LunarEclipse::total)
                .findFirst()
                .orElse(null);
        assertNotNull(total, "expected a total lunar eclipse in the sample range");
        double mid = (MoonEventModel.lunarEclipseU2Day(total) + MoonEventModel.lunarEclipseU3Day(total)) * 0.5;
        MoonEventModel.State state = MoonEventModel.evaluate(mid);
        assertTrue(state.bloodMoon(), "totality must be flagged as blood moon");
        assertTrue(state.notificationKeys().isEmpty(),
                "blood moon is delivered dynamically by the gameplay service, not via midday daily keys");
        assertFalse(MoonEventModel.evaluate(MoonEventModel.lunarEclipseU2Day(total) - 0.02).bloodMoon());
        assertFalse(MoonEventModel.evaluate(MoonEventModel.lunarEclipseU3Day(total) + 0.02).bloodMoon());
    }

    @Test
    void bloodMoonsAreAnchoredToTheClosestMidnight() {
        List<LunarEclipse> totals = LunarEclipseCalculator.findLunarEclipses(0.0, 1200.0).stream()
                .filter(LunarEclipse::total)
                .toList();
        assertTrue(totals.size() >= 3, "expected several total lunar eclipses");
        for (LunarEclipse eclipse : totals) {
            double center = MoonEventModel.lunarEclipseNightCenter(eclipse.greatestDay());
            assertEquals(Math.floor(center), center, 0.0, "the global lunar window sits on midnight");
            assertTrue(Math.abs(center - eclipse.greatestDay()) <= 0.5 + 1.0e-9,
                    "the midnight must be the closest one to the real greatest eclipse");
            assertEquals(eclipse.u3Day() - eclipse.u2Day(),
                    MoonEventModel.lunarEclipseU3Day(eclipse) - MoonEventModel.lunarEclipseU2Day(eclipse), 1.0e-12);
            assertEquals(eclipse.c4Day() - eclipse.c1Day(),
                    MoonEventModel.lunarEclipseC4Day(eclipse) - MoonEventModel.lunarEclipseC1Day(eclipse), 1.0e-12);
            assertTrue(MoonEventModel.evaluate(center).bloodMoon(), "midnight must show the blood moon");
            assertTrue(MoonEventModel.evaluate(MoonEventModel.lunarEclipseU2Day(eclipse) + 0.001).bloodMoon());
            assertFalse(MoonEventModel.evaluate(MoonEventModel.lunarEclipseU3Day(eclipse) + 0.02).bloodMoon());
        }

        // The second total eclipse happens at 280.654 (afternoon); its blood
        // moon must now appear at midnight 281.0 instead of under a daytime Sun.
        LunarEclipse afternoon = totals.stream()
                .filter(eclipse -> Math.floor(eclipse.greatestDay()) == 280)
                .findFirst()
                .orElseThrow();
        assertEquals(281.0, MoonEventModel.lunarEclipseNightCenter(afternoon.greatestDay()), 0.0);
        assertTrue(MoonEventModel.evaluate(281.0).bloodMoon());
        assertFalse(MoonEventModel.evaluate(afternoon.greatestDay()).bloodMoon());
    }

    @Test
    void totalSolarEclipseIsFlaggedWithoutNotification() {
        List<SolarEclipse> eclipses = EclipseCalculator.findSolarEclipses(0.0, 1200.0);
        SolarEclipse total = eclipses.stream()
                .filter(e -> e.type() == SolarEclipseType.TOTAL)
                .findFirst()
                .orElse(null);
        assertNotNull(total, "expected a total solar eclipse in the sample range");
        double center = MoonEventModel.solarEclipseWindowCenter(total.greatestDay());
        MoonEventModel.State state = MoonEventModel.evaluate(center);
        assertTrue(state.totalSolarEclipse(), "total solar eclipse must be flagged");
        assertTrue(state.notificationKeys().isEmpty(),
                "total solar eclipses must never appear in notification keys");
        assertFalse(MoonEventModel.evaluate(center + 0.05).totalSolarEclipse());
    }

    @Test
    void dailyNotificationKeysOnlyContainMoonEvents() {
        for (long day = 0; day < 1200; day++) {
            MoonEventModel.State state = MoonEventModel.evaluate(day + 0.5);
            for (String key : state.notificationKeys()) {
                assertTrue(ALLOWED_KEYS.contains(key), "unexpected notification key: " + key);
                assertFalse(key.contains("blood") || key.contains("total") || key.contains("solar")
                        || key.contains("lunar") || key.contains("eclipse"));
            }
        }
        // Each special flag maps to exactly one key and never duplicates.
        MoonEventModel.State state = MoonEventModel.evaluate(14.5);
        assertEquals(List.of("heliolune.event.supermoon"), state.notificationKeys());
    }
}
