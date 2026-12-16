package github.yifei.heliolune.astronomy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Geocentric lunar eclipse search. The shadow cone is evaluated at the Moon's
 * instantaneous position; Earth's oblateness and atmosphere are ignored.
 */
public final class LunarEclipseCalculator {
    private static final double GOLDEN = (Math.sqrt(5.0) - 1.0) / 2.0;

    private record Shadow(double gamma, double umbraRadiusEr, double penumbraRadiusEr) {
    }

    private LunarEclipseCalculator() {
    }

    public static List<LunarEclipse> findLunarEclipses(double startDay, double endDay) {
        List<LunarEclipse> result = new ArrayList<>();
        long kMin = (long) Math.floor((startDay - 2.0) / OrbitalModel.SYNODIC_MONTH_DAYS);
        long kMax = (long) Math.ceil((endDay + 2.0) / OrbitalModel.SYNODIC_MONTH_DAYS);
        for (long k = kMin; k <= kMax; k++) {
            double fullMoon = findFullMoon((k + 0.5) * OrbitalModel.SYNODIC_MONTH_DAYS);
            double greatest = minimizeShadowDistance(fullMoon - 0.35, fullMoon + 0.35);
            Shadow s = shadowAt(greatest);
            if (s.gamma() >= s.penumbraRadiusEr() + OrbitalModel.MOON_RADIUS_ER) {
                continue;
            }
            if (greatest < startDay || greatest > endDay) {
                continue;
            }
            result.add(buildEclipse(greatest, s));
        }
        return result;
    }

    public static LunarEclipse nextLunarEclipse(double fromDay) {
        List<LunarEclipse> list = findLunarEclipses(fromDay, fromDay + 900.0);
        return list.isEmpty() ? null : list.get(0);
    }

    private static LunarEclipse buildEclipse(double greatest, Shadow s) {
        double rm = OrbitalModel.MOON_RADIUS_ER;
        LunarEclipseType type;
        double umbralMagnitude;
        double penumbralMagnitude;
        if (s.gamma() + rm <= s.umbraRadiusEr()) {
            type = LunarEclipseType.TOTAL;
            umbralMagnitude = (s.umbraRadiusEr() + rm - s.gamma()) / (2.0 * rm);
        } else if (s.gamma() < s.umbraRadiusEr() + rm) {
            type = LunarEclipseType.PARTIAL;
            umbralMagnitude = (s.umbraRadiusEr() + rm - s.gamma()) / (2.0 * rm);
        } else {
            type = LunarEclipseType.PENUMBRAL;
            umbralMagnitude = 0.0;
        }
        penumbralMagnitude = (s.penumbraRadiusEr() + rm - s.gamma()) / (2.0 * rm);

        DoubleUnaryOperator penumbralContact = t -> {
            Shadow sh = shadowAt(t);
            return sh.gamma() - (sh.penumbraRadiusEr() + rm);
        };
        double c1 = findOuterRoot(penumbralContact, greatest, -1.0);
        double c4 = findOuterRoot(penumbralContact, greatest, 1.0);
        double u1 = Double.NaN;
        double u2 = Double.NaN;
        double u3 = Double.NaN;
        double u4 = Double.NaN;
        double totality = 0.0;
        if (type != LunarEclipseType.PENUMBRAL) {
            DoubleUnaryOperator umbralContact = t -> {
                Shadow sh = shadowAt(t);
                return sh.gamma() - (sh.umbraRadiusEr() + rm);
            };
            u1 = findOuterRoot(umbralContact, greatest, -1.0);
            u4 = findOuterRoot(umbralContact, greatest, 1.0);
            if (type == LunarEclipseType.TOTAL) {
                DoubleUnaryOperator totalContact = t -> {
                    Shadow sh = shadowAt(t);
                    return sh.gamma() - (sh.umbraRadiusEr() - rm);
                };
                u2 = findOuterRoot(totalContact, greatest, -1.0);
                u3 = findOuterRoot(totalContact, greatest, 1.0);
                if (!Double.isNaN(u2) && !Double.isNaN(u3)) {
                    totality = (u3 - u2) * OrbitalModel.GAME_SECONDS_PER_DAY;
                }
            }
        }
        return new LunarEclipse(greatest, type, umbralMagnitude, penumbralMagnitude,
                s.gamma(), s.umbraRadiusEr(), s.penumbraRadiusEr(),
                c1, u1, u2, u3, u4, c4, totality);
    }

    private static double findFullMoon(double center) {
        double a = center - 1.0;
        double b = center + 1.0;
        double fa = elongationOffset180(a);
        double fb = elongationOffset180(b);
        while (fa > 0.0 && a > center - 3.0) {
            a -= 1.0;
            fa = elongationOffset180(a);
        }
        while (fb < 0.0 && b < center + 3.0) {
            b += 1.0;
            fb = elongationOffset180(b);
        }
        for (int i = 0; i < 60; i++) {
            double m = (a + b) * 0.5;
            double fm = elongationOffset180(m);
            if (fm < 0.0) {
                a = m;
            } else {
                b = m;
            }
            if (b - a < 1e-10) {
                break;
            }
        }
        return (a + b) * 0.5;
    }

    private static double elongationOffset180(double day) {
        MoonPosition moon = OrbitalModel.moonAt(day);
        SunPosition sun = OrbitalModel.sunAt(day);
        return OrbitalModel.normalize180(moon.eclipticLongitudeDeg() - sun.apparentLongitudeDeg() - 180.0);
    }

    private static double minimizeShadowDistance(double a, double b) {
        double c = b - GOLDEN * (b - a);
        double d = a + GOLDEN * (b - a);
        double fc = shadowAt(c).gamma();
        double fd = shadowAt(d).gamma();
        for (int i = 0; i < 44; i++) {
            if (fc < fd) {
                b = d;
                d = c;
                fd = fc;
                c = b - GOLDEN * (b - a);
                fc = shadowAt(c).gamma();
            } else {
                a = c;
                c = d;
                fc = fd;
                d = a + GOLDEN * (b - a);
                fd = shadowAt(d).gamma();
            }
        }
        return (a + b) * 0.5;
    }

    private static Shadow shadowAt(double day) {
        SunPosition sunPos = OrbitalModel.sunAt(day);
        MoonPosition moonPos = OrbitalModel.moonAt(day);
        Vec3 sun = OrbitalModel.sunVectorEr(sunPos);
        Vec3 moon = OrbitalModel.moonVectorEr(moonPos);
        double sunDistance = sun.length();
        Vec3 antiSun = sun.scale(-1.0 / sunDistance);
        double along = moon.dot(antiSun);
        Vec3 perpendicular = moon.sub(antiSun.scale(along));
        double gamma = perpendicular.length();
        double umbra = 1.0 - along * (OrbitalModel.SUN_RADIUS_ER - 1.0) / sunDistance;
        double penumbra = 1.0 + along * (OrbitalModel.SUN_RADIUS_ER + 1.0) / sunDistance;
        return new Shadow(gamma, umbra, penumbra);
    }

    private static double findOuterRoot(DoubleUnaryOperator f, double inside, double direction) {
        double inner = inside;
        double fInner = f.applyAsDouble(inner);
        if (fInner > 0.0) {
            return Double.NaN;
        }
        double step = 0.01;
        double outer = inner + direction * step;
        double fOuter = f.applyAsDouble(outer);
        int guard = 0;
        while (fOuter < 0.0 && Math.abs(outer - inner) < 0.6 && guard++ < 40) {
            step *= 1.05;
            outer += direction * step;
            fOuter = f.applyAsDouble(outer);
        }
        if (fOuter <= 0.0) {
            return Double.NaN;
        }
        double a = inner;
        double fa = fInner;
        double b = outer;
        double fb = fOuter;
        for (int i = 0; i < 60; i++) {
            double m = (a + b) * 0.5;
            double fm = f.applyAsDouble(m);
            if (Math.signum(fm) == Math.signum(fa)) {
                a = m;
                fa = fm;
            } else {
                b = m;
                fb = fm;
            }
            if (Math.abs(b - a) < 1e-10) {
                break;
            }
        }
        return (a + b) * 0.5;
    }
}
