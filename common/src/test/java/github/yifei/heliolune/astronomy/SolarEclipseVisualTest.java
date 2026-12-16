package github.yifei.heliolune.astronomy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SolarEclipseVisualTest {
    @Test
    void solarShadowMovesAcrossTheSunAndShowsPartialPhases() {
        double ratio = 1.02;
        double edge = ratio + 1.0;
        double pathSin = Math.sin(Math.toRadians(SolarEclipseVisual.PATH_ANGLE_DEG));
        double pathCos = Math.cos(Math.toRadians(SolarEclipseVisual.PATH_ANGLE_DEG));
        SolarEclipseVisual.SolarShadow start = SolarEclipseVisual.at(-1.0, ratio);
        SolarEclipseVisual.SolarShadow ingress = SolarEclipseVisual.at(-0.7, ratio);
        SolarEclipseVisual.SolarShadow totalling = SolarEclipseVisual.at(
                -SolarEclipseVisual.TOTALITY_PLATEAU_FRACTION, ratio);
        SolarEclipseVisual.SolarShadow center = SolarEclipseVisual.at(0.0, ratio);
        SolarEclipseVisual.SolarShadow egress = SolarEclipseVisual.at(0.7, ratio);
        SolarEclipseVisual.SolarShadow end = SolarEclipseVisual.at(1.0, ratio);

        assertEquals(0.0, start.coverage(), 1e-9);
        assertEquals(edge * pathSin, start.moonX(), 1e-9);
        assertEquals(-edge * pathCos, start.moonY(), 1e-9);
        assertTrue(ingress.coverage() > 0.0 && ingress.coverage() < 1.0);
        assertEquals(1.0, totalling.coverage(), 1e-9);
        assertEquals(1.0, center.coverage(), 1e-9);
        assertEquals(0.0, center.moonX(), 1e-9);
        assertEquals(0.0, center.moonY(), 1e-9);
        assertTrue(ingress.moonX() > 0.0);
        assertTrue(ingress.moonY() < 0.0);
        assertTrue(egress.moonX() < 0.0);
        assertTrue(egress.moonY() > 0.0);
        assertEquals(ingress.coverage(), egress.coverage(), 1e-9);
        assertEquals(Math.abs(ingress.moonX()), Math.abs(egress.moonX()), 1e-9);
        assertEquals(-ingress.moonY(), egress.moonY(), 1e-9);
        assertEquals(0.0, end.coverage(), 1e-9);
        assertEquals(-edge * pathSin, end.moonX(), 1e-9);
        assertEquals(edge * pathCos, end.moonY(), 1e-9);
        assertTrue(Math.abs(ingress.moonX()) > Math.abs(totalling.moonX()));
    }

    @Test
    void visualContactWindowIsLongerThanGameplayWindow() {
        assertTrue(SolarEclipseVisual.VISUAL_WINDOW_DAYS > MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS);
        assertEquals(0.03, SolarEclipseVisual.VISUAL_WINDOW_DAYS, 1e-9);
        assertEquals(20.0, SolarEclipseVisual.PATH_ANGLE_DEG, 1e-9);
        assertTrue(SolarEclipseVisual.TOTALITY_PLATEAU_FRACTION > 0.0
                && SolarEclipseVisual.TOTALITY_PLATEAU_FRACTION < 1.0);
    }

    @Test
    void solarCoverageGrowsMonotonicallyIntoTotalityAndEndsAtTheEdge() {
        double ratio = 1.03;
        double previous = -1.0;
        for (int i = 1; i <= 100; i++) {
            double phase = -1.0 + i / 100.0;
            double coverage = SolarEclipseVisual.at(phase, ratio).coverage();
            assertTrue(coverage >= previous - 1e-12);
            assertTrue(coverage >= 0.0 && coverage <= 1.0);
            previous = coverage;
        }
        assertEquals(1.0, previous, 1e-9);
        assertEquals(0.0, SolarEclipseVisual.at(1.5, ratio).coverage(), 0.0);
        assertEquals(0.0, SolarEclipseVisual.at(Double.NaN, ratio).coverage(), 0.0);
    }
}
