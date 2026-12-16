package github.yifei.heliolune.effect;

import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.EclipsePathPoint;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import github.yifei.heliolune.astronomy.WorldProjection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    void sunAndMoonAreBothUpOnTheEclipseCenterline() {
        SolarEclipse eclipse = SunMoonHarmonyService.nextTotalSolarEclipse(0.0);
        assertNotNull(eclipse);
        List<EclipsePathPoint> centerline = eclipse.centerline();
        assertFalse(centerline.isEmpty());
        EclipsePathPoint point = centerline.get(centerline.size() / 2);
        double[] world = WorldProjection.DEFAULT.worldXZ(point.latitudeDeg(), point.longitudeDeg());
        assertTrue(SunMoonHarmonyService.isSunAndMoonUp(eclipse.greatestDay(), world[0], world[1]));

        double[] antipode = WorldProjection.DEFAULT.worldXZ(-point.latitudeDeg(),
                OrbitalModelAngle.normalize180(point.longitudeDeg() + 180.0));
        assertFalse(SunMoonHarmonyService.isSunAndMoonUp(eclipse.greatestDay(), antipode[0], antipode[1]));
    }

    @Test
    void triggerWindowIsNarrowAndCenteredOnGlobalNoonWindow() {
        SolarEclipse eclipse = SunMoonHarmonyService.nextTotalSolarEclipse(0.0);
        assertNotNull(eclipse);
        double center = MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay());
        assertEquals(Math.floor(eclipse.greatestDay()) + 0.5, center, 1.0E-9);
        assertTrue(SunMoonHarmonyService.isTriggerMoment(eclipse, center));
        assertTrue(SunMoonHarmonyService.isTriggerMoment(eclipse,
                center + SunMoonHarmonyService.TRIGGER_WINDOW_DAYS - 1.0E-9));
        assertFalse(SunMoonHarmonyService.isTriggerMoment(eclipse,
                center + SunMoonHarmonyService.TRIGGER_WINDOW_DAYS + 1.0E-4));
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

    private static final class OrbitalModelAngle {
        private static double normalize180(double degrees) {
            double wrapped = ((degrees + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
            return wrapped == -180.0 ? 180.0 : wrapped;
        }
    }
}
