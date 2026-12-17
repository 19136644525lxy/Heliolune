package github.yifei.heliolune.effect;

import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunMoonHarmonyTest {
    @Test
    void nextTotalSolarEclipseIsTotalAndSkipsEarlierPartials() {
        SolarEclipse eclipse = SunMoonHarmonyService.nextTotalSolarEclipse(0.0);
        assertNotNull(eclipse);
        assertEquals(SolarEclipseType.TOTAL, eclipse.type());
        assertTrue(eclipse.greatestDay() > 0.0);
        assertTrue(eclipse.greatestDay() < 1200.0);
        List<SolarEclipse> earlier = EclipseCalculator.findSolarEclipses(0.0, eclipse.greatestDay() - 0.01);
        assertTrue(earlier.stream().noneMatch(candidate -> candidate.type() == SolarEclipseType.TOTAL));
    }

    @Test
    void everyFifteenDayCycleHasOneFullDayEventInsideIt() {
        for (long seed : new long[]{0L, 42L, -987654321L}) {
            HarmonySchedule.Window previous = null;
            for (long cycle = 0; cycle < 40; cycle++) {
                HarmonySchedule.Window window = HarmonySchedule.windowForCycle(seed, cycle);
                long cycleStart = cycle * HarmonySchedule.CYCLE_TICKS;
                long cycleEnd = cycleStart + HarmonySchedule.CYCLE_TICKS;
                assertEquals(cycle, window.cycle());
                assertEquals(HarmonySchedule.EVENT_DURATION_TICKS, window.durationTicks());
                assertTrue(window.startTick() >= cycleStart,
                        "event must not start before its cycle");
                assertTrue(window.endTick() <= cycleEnd,
                        "event must not extend past its cycle");
                assertTrue(window.contains(window.startTick()));
                assertFalse(window.contains(window.endTick()));
                if (previous != null) {
                    assertTrue(previous.endTick() <= window.startTick(),
                            "consecutive events must not overlap");
                }
                previous = window;
            }
        }
    }

    @Test
    void scheduleIsDeterministicAndVariesByCycleAndSeed() {
        HarmonySchedule.Window first = HarmonySchedule.windowForCycle(12345L, 7);
        assertEquals(first, HarmonySchedule.windowForCycle(12345L, 7));
        assertTrue(!first.equals(HarmonySchedule.windowForCycle(12346L, 7)),
                "different worlds should select different windows");

        Set<Long> starts = new HashSet<>();
        Set<Long> otherSeedStarts = new HashSet<>();
        boolean dayStart = false;
        boolean nightStart = false;
        for (long cycle = 0; cycle < 40; cycle++) {
            long start = HarmonySchedule.windowForCycle(12345L, cycle).startTick();
            starts.add(start);
            otherSeedStarts.add(HarmonySchedule.windowForCycle(54321L, cycle).startTick());
            long timeOfDay = Math.floorMod(start + 6000L, 24000L);
            if (timeOfDay < 12000L) {
                dayStart = true;
            } else {
                nightStart = true;
            }
        }
        assertTrue(starts.size() > 30, "each cycle must pick a fresh random start");
        assertFalse(starts.equals(otherSeedStarts));
        assertTrue(dayStart, "some cycles must trigger during daytime");
        assertTrue(nightStart, "some cycles must trigger during nighttime");
    }

    @Test
    void activeWindowIsHalfOpenAndRemainingTicksCountDown() {
        HarmonySchedule.Window window = HarmonySchedule.windowForCycle(99L, 3);
        assertNull(HarmonySchedule.activeWindow(99L, window.startTick() - 1L));
        assertEquals(window, HarmonySchedule.activeWindow(99L, window.startTick()));
        assertEquals(window, HarmonySchedule.activeWindow(99L, window.endTick() - 1L));
        assertTrue(HarmonySchedule.isActive(99L, window.startTick()));
        assertFalse(HarmonySchedule.isActive(99L, window.endTick()));
        assertNull(HarmonySchedule.activeWindow(99L, window.endTick()));
        assertEquals(24000L, HarmonySchedule.remainingTicks(99L, window.startTick()));
        assertEquals(1L, HarmonySchedule.remainingTicks(99L, window.endTick() - 1L));
        assertEquals(0L, HarmonySchedule.remainingTicks(99L, window.endTick()));
    }

    @Test
    void nextWindowHandlesUpcomingActiveAndFinishedStates() {
        HarmonySchedule.Window window = HarmonySchedule.windowForCycle(5L, 2);
        assertEquals(window, HarmonySchedule.nextWindow(5L, window.startTick() - 1L, false));
        assertEquals(window, HarmonySchedule.nextWindow(5L, window.startTick(), true));
        HarmonySchedule.Window following = HarmonySchedule.windowForCycle(5L, 3);
        assertEquals(following, HarmonySchedule.nextWindow(5L, window.startTick(), false));
        assertEquals(following, HarmonySchedule.nextWindow(5L, window.endTick() - 1L, false));
        assertEquals(following, HarmonySchedule.nextWindow(5L, window.endTick(), false));
    }

    @Test
    void clockTicksMapToExpectedDayFraction() {
        assertEquals(0.25, SunMoonHarmonyService.dayOf(0L), 1.0E-9);
        assertEquals(0.5, SunMoonHarmonyService.dayOf(6000L), 1.0E-9);
    }

    @Test
    void effectValuesMatchRequestedLevels() {
        assertEquals(15.0, SunMoonHarmonyEffect.ATTACK_DAMAGE_BONUS, 1.0E-9);
        assertEquals(0.6, SunMoonHarmonyEffect.MOVEMENT_SPEED_BONUS, 1.0E-9);
        assertEquals(0.4F, SunMoonHarmonyEffect.RESISTANCE_DAMAGE_MULTIPLIER, 1.0E-6F);
    }
}
