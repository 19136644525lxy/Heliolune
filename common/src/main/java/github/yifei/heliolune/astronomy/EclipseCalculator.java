package github.yifei.heliolune.astronomy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Solar eclipse search and local-circumstances calculator.
 *
 * <p>The global event is found from a conjunction of the Heliolune Sun and
 * Moon; the shadow geometry is then evaluated from {@link BesselElements}.
 * All angles are computed in degrees unless a name says otherwise.</p>
 */
public final class EclipseCalculator {
    private static final double GOLDEN = (Math.sqrt(5.0) - 1.0) / 2.0;
    private static final int PATH_SAMPLES = 64;

    private EclipseCalculator() {
    }

    public static List<SolarEclipse> findSolarEclipses(double startDay, double endDay) {
        List<SolarEclipse> result = new ArrayList<>();
        long kMin = (long) Math.floor((startDay - 3.0) / OrbitalModel.SYNODIC_MONTH_DAYS);
        long kMax = (long) Math.ceil((endDay + 3.0) / OrbitalModel.SYNODIC_MONTH_DAYS);
        for (long k = kMin; k <= kMax; k++) {
            double conjunction = findLunarRoot(k * OrbitalModel.SYNODIC_MONTH_DAYS, 0.0);
            BesselElements atConjunction = BesselElements.at(conjunction);
            if (atConjunction.gamma() > 1.8) {
                continue;
            }
            double greatest = minimizeGamma(conjunction - 0.35, conjunction + 0.35);
            BesselElements b = BesselElements.at(greatest);
            if (b.gamma() >= 1.0 + b.l1()) {
                continue;
            }
            if (greatest < startDay || greatest > endDay) {
                continue;
            }
            result.add(buildEclipse(greatest, b));
        }
        return result;
    }

    public static SolarEclipse nextSolarEclipse(double fromDay) {
        List<SolarEclipse> candidates = findSolarEclipses(fromDay, fromDay + 900.0);
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static SolarEclipse buildEclipse(double greatestDay, BesselElements b) {
        double gamma = b.gamma();
        SolarEclipseType type;
        double magnitude;
        double obscuration;
        double widthKm = 0.0;
        double maxDuration = 0.0;
        double pathStart = greatestDay;
        double pathEnd = greatestDay;
        List<EclipsePathPoint> path = List.of();

        if (gamma >= 1.0) {
            type = SolarEclipseType.PARTIAL;
            Vec3 nearest = b.nearestSurfacePoint();
            double[] latLon = OrbitalModel.surfaceToLatLon(nearest, greatestDay);
            LocalCircumstances local = localCircumstancesAtPeak(new Observer(latLon[0], latLon[1]), greatestDay, 0.15);
            magnitude = local.visible() ? local.magnitude() : 0.0;
            obscuration = local.visible() ? local.obscuration() : 0.0;
        } else {
            double zeta = -Math.sqrt(1.0 - gamma * gamma);
            double l2AtSurface = b.l2() - zeta * b.tanF2();
            if (l2AtSurface > 0.0) {
                type = b.l2() < 0.0 ? SolarEclipseType.HYBRID : SolarEclipseType.TOTAL;
            } else {
                type = SolarEclipseType.ANNULAR;
            }

            Vec3 central = b.centralPointOrNull();
            double[] latLon = OrbitalModel.surfaceToLatLon(central, greatestDay);
            Observer center = new Observer(latLon[0], latLon[1]);
            LocalCircumstances local = localCircumstancesAtPeak(center, greatestDay, 0.20);
            magnitude = local.visible() ? local.magnitude() : (type == SolarEclipseType.ANNULAR ? 0.0 : 1.0);
            obscuration = local.visible() ? local.obscuration() : 0.0;
            maxDuration = local.totalityGameSeconds();
            widthKm = 2.0 * Math.abs(l2AtSurface) * OrbitalModel.KM_PER_EARTH_RADIUS;
            pathStart = findGammaOne(greatestDay, -1.0);
            pathEnd = findGammaOne(greatestDay, +1.0);
            path = samplePath(pathStart, pathEnd, PATH_SAMPLES);
        }

        return new SolarEclipse(greatestDay, type, magnitude, obscuration, gamma,
                widthKm, maxDuration, pathStart, pathEnd, path);
    }

    private static List<EclipsePathPoint> samplePath(double start, double end, int samples) {
        List<EclipsePathPoint> path = new ArrayList<>(samples);
        for (int i = 0; i < samples; i++) {
            double t = start + (end - start) * i / (double) (samples - 1);
            BesselElements b = BesselElements.at(t);
            Vec3 point = b.centralPointOrNull();
            double zeta;
            if (point == null) {
                point = b.nearestSurfacePoint();
                zeta = 0.0;
            } else {
                zeta = point.dot(b.axisU());
            }
            double[] latLon = OrbitalModel.surfaceToLatLon(point, t);
            double shadowRadiusEr = Math.abs(b.l2() - zeta * b.tanF2());
            double widthKm = 2.0 * shadowRadiusEr * OrbitalModel.KM_PER_EARTH_RADIUS;
            path.add(new EclipsePathPoint(t, latLon[0], latLon[1], widthKm));
        }
        return path;
    }

    private static double findGammaOne(double center, double direction) {
        double step = 0.01;
        double outside = center + step * direction;
        while (Math.abs(outside - center) < 0.5 && BesselElements.at(outside).gamma() < 1.0) {
            step *= 1.08;
            outside = center + step * direction;
        }
        double inside = center;
        if (BesselElements.at(outside).gamma() < 1.0) {
            return center + 0.5 * direction;
        }
        for (int i = 0; i < 60; i++) {
            double mid = (inside + outside) * 0.5;
            if (BesselElements.at(mid).gamma() >= 1.0) {
                outside = mid;
            } else {
                inside = mid;
            }
        }
        return (inside + outside) * 0.5;
    }

    private static double findLunarRoot(double center, double offsetDeg) {
        double a = center - 1.0;
        double b = center + 1.0;
        double fa = elongationOffset(a, offsetDeg);
        double fb = elongationOffset(b, offsetDeg);
        while (fa > 0.0 && a > center - 3.0) {
            a -= 1.0;
            fa = elongationOffset(a, offsetDeg);
        }
        while (fb < 0.0 && b < center + 3.0) {
            b += 1.0;
            fb = elongationOffset(b, offsetDeg);
        }
        for (int i = 0; i < 60; i++) {
            double m = (a + b) * 0.5;
            double fm = elongationOffset(m, offsetDeg);
            if (fm < 0.0) {
                a = m;
                fa = fm;
            } else {
                b = m;
                fb = fm;
            }
            if (b - a < 1e-10) {
                break;
            }
        }
        return (a + b) * 0.5;
    }

    private static double elongationOffset(double day, double offsetDeg) {
        MoonPosition moon = OrbitalModel.moonAt(day);
        SunPosition sun = OrbitalModel.sunAt(day);
        return OrbitalModel.normalize180(moon.eclipticLongitudeDeg() - sun.apparentLongitudeDeg() - offsetDeg);
    }

    private static double minimizeGamma(double a, double b) {
        double c = b - GOLDEN * (b - a);
        double d = a + GOLDEN * (b - a);
        double fc = BesselElements.at(c).gamma();
        double fd = BesselElements.at(d).gamma();
        for (int i = 0; i < 44; i++) {
            if (fc < fd) {
                b = d;
                d = c;
                fd = fc;
                c = b - GOLDEN * (b - a);
                fc = BesselElements.at(c).gamma();
            } else {
                a = c;
                c = d;
                fc = fd;
                d = a + GOLDEN * (b - a);
                fd = BesselElements.at(d).gamma();
            }
        }
        return (a + b) * 0.5;
    }

    public static LocalCircumstances localCircumstances(Observer observer, SolarEclipse eclipse) {
        return localCircumstances(observer, eclipse.greatestDay());
    }

    public static LocalCircumstances localCircumstances(Observer observer, double greatestDayHint) {
        return localCircumstancesAtPeak(observer, greatestDayHint, 0.25);
    }

    private static LocalCircumstances localCircumstancesAtPeak(Observer observer, double centerDay, double halfWindow) {
        double lat = observer.latitudeDeg();
        double lon = observer.longitudeDeg();
        double lo = centerDay - halfWindow;
        double hi = centerDay + halfWindow;

        double tMax = findLocalMaximum(observer, lo, hi);
        double sunAltitude = OrbitalModel.solarAltitudeDeg(tMax, lat, lon);
        BesselElements bMax = BesselElements.at(tMax);
        BesselElements.ObserverBessel obMax = bMax.observerAt(lat, lon);
        double f1AtMax = obMax.rho() - obMax.L1();
        if (f1AtMax >= 0.0 || sunAltitude < -0.5) {
            return LocalCircumstances.none();
        }

        DoubleUnaryOperator f1 = t -> {
            BesselElements.ObserverBessel ob = BesselElements.at(t).observerAt(lat, lon);
            return ob.rho() - ob.L1();
        };
        double c1 = findContact(f1, tMax, lo, -1.0);
        double c4 = findContact(f1, tMax, hi, 1.0);

        double c2 = Double.NaN;
        double c3 = Double.NaN;
        SolarEclipseType localType = SolarEclipseType.PARTIAL;
        double totality = 0.0;
        DoubleUnaryOperator f2 = t -> {
            BesselElements.ObserverBessel ob = BesselElements.at(t).observerAt(lat, lon);
            return ob.rho() - Math.abs(ob.L2());
        };
        double f2AtMax = f2.applyAsDouble(tMax);
        if (f2AtMax < 0.0) {
            localType = obMax.L2() > 0.0 ? SolarEclipseType.TOTAL : SolarEclipseType.ANNULAR;
            c2 = findContact(f2, tMax, lo, -1.0);
            c3 = findContact(f2, tMax, hi, 1.0);
            if (localType == SolarEclipseType.TOTAL && !Double.isNaN(c2) && !Double.isNaN(c3)) {
                totality = (c3 - c2) * OrbitalModel.GAME_SECONDS_PER_DAY;
            }
        }

        Vec3 observerVector = OrbitalModel.earthObserverVectorAt(tMax, lat, lon);
        Vec3 sunTopo = bMax.sunEr().sub(observerVector);
        Vec3 moonTopo = bMax.moonEr().sub(observerVector);
        double sunLength = sunTopo.length();
        double moonLength = moonTopo.length();
        double separation = Math.acos(clamp(sunTopo.dot(moonTopo) / (sunLength * moonLength), -1.0, 1.0));
        double sunRadius = Math.asin(clamp(OrbitalModel.SUN_RADIUS_ER / sunLength, -1.0, 1.0));
        double moonRadius = Math.asin(clamp(OrbitalModel.MOON_RADIUS_ER / moonLength, -1.0, 1.0));
        double magnitude = (sunRadius + moonRadius - separation) / (2.0 * sunRadius);
        double obscuration = overlapFraction(separation, sunRadius, moonRadius);

        return new LocalCircumstances(true, localType, magnitude, obscuration,
                c1, c2, tMax, c3, c4, totality, sunAltitude,
                Math.toDegrees(sunRadius), Math.toDegrees(moonRadius));
    }

    private static double findLocalMaximum(Observer observer, double lo, double hi) {
        final int steps = 240;
        double bestT = lo;
        double bestRho = Double.POSITIVE_INFINITY;
        for (int i = 0; i <= steps; i++) {
            double t = lo + (hi - lo) * i / (double) steps;
            BesselElements.ObserverBessel ob = BesselElements.at(t).observerAt(observer.latitudeDeg(), observer.longitudeDeg());
            if (ob.rho() < bestRho) {
                bestRho = ob.rho();
                bestT = t;
            }
        }
        double left = Math.max(lo, bestT - (hi - lo) / steps);
        double right = Math.min(hi, bestT + (hi - lo) / steps);
        double a = left;
        double b = right;
        double c = b - GOLDEN * (b - a);
        double d = a + GOLDEN * (b - a);
        double fc = rhoAt(observer, c);
        double fd = rhoAt(observer, d);
        for (int i = 0; i < 40; i++) {
            if (fc < fd) {
                b = d;
                d = c;
                fd = fc;
                c = b - GOLDEN * (b - a);
                fc = rhoAt(observer, c);
            } else {
                a = c;
                c = d;
                fc = fd;
                d = a + GOLDEN * (b - a);
                fd = rhoAt(observer, d);
            }
        }
        return (a + b) * 0.5;
    }

    private static double rhoAt(Observer observer, double t) {
        return BesselElements.at(t).observerAt(observer.latitudeDeg(), observer.longitudeDeg()).rho();
    }

    private static double findContact(DoubleUnaryOperator f, double inside, double outside, double direction) {
        double outer = outside;
        double fOuter = f.applyAsDouble(outer);
        double limit = outside;
        int guard = 0;
        while (fOuter < 0.0 && guard++ < 12) {
            double next = outer + direction * Math.abs(outside - inside) * 0.25;
            if (next < inside - 0.6 || next > inside + 0.6) {
                break;
            }
            outer = next;
            fOuter = f.applyAsDouble(outer);
        }
        if (fOuter <= 0.0) {
            return Double.NaN;
        }
        double a = inside;
        double fa = f.applyAsDouble(a);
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

    private static double overlapFraction(double separation, double sunRadius, double moonRadius) {
        if (separation >= sunRadius + moonRadius) {
            return 0.0;
        }
        if (separation <= Math.abs(moonRadius - sunRadius)) {
            if (moonRadius >= sunRadius) {
                return 1.0;
            }
            double ratio = moonRadius / sunRadius;
            return ratio * ratio;
        }
        double a = sunRadius * sunRadius;
        double b = moonRadius * moonRadius;
        double term1 = Math.acos(clamp((separation * separation + a - b) / (2.0 * separation * sunRadius), -1.0, 1.0));
        double term2 = Math.acos(clamp((separation * separation + b - a) / (2.0 * separation * moonRadius), -1.0, 1.0));
        double term3 = 0.5 * Math.sqrt(Math.max(0.0,
                (-separation + sunRadius + moonRadius)
                        * (separation + sunRadius - moonRadius)
                        * (separation - sunRadius + moonRadius)
                        * (separation + sunRadius + moonRadius)));
        double area = a * term1 + b * term2 - term3;
        return clamp(area / (Math.PI * a), 0.0, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
