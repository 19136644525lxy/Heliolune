package github.yifei.heliolune.gameplay;

import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.SolarEclipse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class HeliolunePerformanceCacheTest {

    @BeforeEach
    void resetCaches() throws Exception {
        setStatic(HelioluneGameplayService.class, "cachedLunarEclipse", null);
        setStatic(HelioluneGameplayService.class, "cachedLunarFromDay", Double.NaN);
        setStatic(HelioluneEclipseWarp.class, "solarListDayKey", Long.MIN_VALUE);
        setStatic(HelioluneEclipseWarp.class, "lunarListDayKey", Long.MIN_VALUE);
    }

    @Test
    void bloodMoonLookupReusesTheCachedEclipseAcrossTicks() throws Exception {
        assertNull(HelioluneGameplayService.bloodMoonEclipseAt(100.0));
        LunarEclipse cached = (LunarEclipse) getStatic(HelioluneGameplayService.class, "cachedLunarEclipse");
        assertNotNull(cached);
        // A few ticks later, still far away from the eclipse: the next-eclipse
        // search must not run again on every call (it used to cost milliseconds
        // per tick and per mob/villager check).
        assertNull(HelioluneGameplayService.bloodMoonEclipseAt(100.01));
        assertSame(cached, getStatic(HelioluneGameplayService.class, "cachedLunarEclipse"));

        LunarEclipse total = firstTotalLunarEclipse();
        double lunarU2 = github.yifei.heliolune.astronomy.MoonEventModel.lunarEclipseU2Day(total);
        double lunarU3 = github.yifei.heliolune.astronomy.MoonEventModel.lunarEclipseU3Day(total);
        LunarEclipse active = HelioluneGameplayService.bloodMoonEclipseAt(lunarU2 + 0.001);
        assertNotNull(active);
        assertSame(active, HelioluneGameplayService.bloodMoonEclipseAt(lunarU3 - 0.001));
        assertSame(active, getStatic(HelioluneGameplayService.class, "cachedLunarEclipse"));

        assertNull(HelioluneGameplayService.bloodMoonEclipseAt(lunarU3 + 1.0));
        assertNotSame(active, getStatic(HelioluneGameplayService.class, "cachedLunarEclipse"));
    }

    @Test
    void warpEclipseLookupsAreCachedForEachCalendarDay() throws Exception {
        SolarEclipse solar = HelioluneEclipseWarp.activeTotalSolar(118.5);
        assertNotNull(solar);
        assertEquals(118L, getStatic(HelioluneEclipseWarp.class, "solarListDayKey"));
        assertSame(solar, HelioluneEclipseWarp.activeTotalSolar(118.5001));
        assertNull(HelioluneEclipseWarp.activeTotalSolar(118.52));

        LunarEclipse total = firstTotalLunarEclipse();
        double inside = github.yifei.heliolune.astronomy.MoonEventModel.lunarEclipseU2Day(total) + 0.001;
        double lunarU3 = github.yifei.heliolune.astronomy.MoonEventModel.lunarEclipseU3Day(total);
        LunarEclipse active = HelioluneEclipseWarp.activeTotalLunar(inside);
        assertNotNull(active);
        assertEquals((long) Math.floor(inside), getStatic(HelioluneEclipseWarp.class, "lunarListDayKey"));
        assertSame(active, HelioluneEclipseWarp.activeTotalLunar(inside + 0.0005));
        // Totality ends after the next calendar day starts; the cached list for
        // that day must still find the eclipse and return null outside u2..u3.
        assertNull(HelioluneEclipseWarp.activeTotalLunar(lunarU3 + 1.0));
    }

    private static LunarEclipse firstTotalLunarEclipse() {
        double from = 0.0;
        for (int i = 0; i < 40; i++) {
            LunarEclipse eclipse = LunarEclipseCalculator.nextLunarEclipse(from);
            if (eclipse == null) {
                break;
            }
            if (eclipse.total()) {
                return eclipse;
            }
            from = eclipse.greatestDay() + 0.5;
        }
        throw new AssertionError("no total lunar eclipse found");
    }

    private static Object getStatic(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void setStatic(Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
