package github.yifei.heliolune.astronomy;

/**
 * Besselian-like eclipse geometry derived directly from the geocentric Sun
 * and Moon vectors. The geometry follows the standard fundamental-plane
 * construction; the coefficients are computed from the Heliolune ephemeris
 * instead of being read from a printed almanac.
 */
public record BesselElements(
        double day,
        double x,
        double y,
        double l1,
        double l2,
        double tanF1,
        double tanF2,
        double axisDeclinationDeg,
        double axisHourAngleDeg,
        Vec3 axisU,
        Vec3 ex,
        Vec3 ey,
        Vec3 sunEr,
        Vec3 moonEr,
        double gamma
) {
    public record ObserverBessel(double xi, double eta, double zeta, double rho, double L1, double L2) {
    }

    public static BesselElements at(double day) {
        SunPosition sunPos = OrbitalModel.sunAt(day);
        MoonPosition moonPos = OrbitalModel.moonAt(day);
        Vec3 sun = OrbitalModel.sunVectorEr(sunPos);
        Vec3 moon = OrbitalModel.moonVectorEr(moonPos);
        Vec3 diff = moon.sub(sun);
        double distance = diff.length();
        Vec3 u = diff.normalize();

        double moonDotU = moon.dot(u);
        double s0 = -moonDotU;
        double l1 = OrbitalModel.MOON_RADIUS_ER
                + s0 * (OrbitalModel.SUN_RADIUS_ER + OrbitalModel.MOON_RADIUS_ER) / distance;
        double l2 = OrbitalModel.MOON_RADIUS_ER
                - s0 * (OrbitalModel.SUN_RADIUS_ER - OrbitalModel.MOON_RADIUS_ER) / distance;
        double tanF1 = (OrbitalModel.SUN_RADIUS_ER + OrbitalModel.MOON_RADIUS_ER) / distance;
        double tanF2 = (OrbitalModel.SUN_RADIUS_ER - OrbitalModel.MOON_RADIUS_ER) / distance;

        Vec3 zAxis = new Vec3(0.0, 0.0, 1.0);
        Vec3 ex = u.cross(zAxis).normalize();
        Vec3 ey = ex.cross(u).normalize();
        double x = moon.dot(ex);
        double y = moon.dot(ey);
        double gamma = Math.hypot(x, y);

        Vec3 sunward = u.scale(-1.0);
        double raAxis = OrbitalModel.normalize360(Math.toDegrees(Math.atan2(sunward.y(), sunward.x())));
        double decAxis = Math.toDegrees(Math.asin(clamp(sunward.z(), -1.0, 1.0)));
        double hourAngle = OrbitalModel.normalize180(raAxis - OrbitalModel.gmstDeg(day));

        return new BesselElements(day, x, y, l1, l2, tanF1, tanF2,
                decAxis, hourAngle, u, ex, ey, sun, moon, gamma);
    }

    public ObserverBessel observerAt(double latitudeDeg, double longitudeDeg) {
        return observerFor(OrbitalModel.earthObserverVectorAt(day, latitudeDeg, longitudeDeg));
    }

    public ObserverBessel observerFor(Vec3 observerEr) {
        double xi = observerEr.dot(ex);
        double eta = observerEr.dot(ey);
        double zeta = observerEr.dot(axisU);
        double rho = Math.hypot(x - xi, y - eta);
        double L1 = l1 + zeta * tanF1;
        double L2 = l2 - zeta * tanF2;
        return new ObserverBessel(xi, eta, zeta, rho, L1, L2);
    }

    /** Sunward point on the Earth's surface closest to the shadow axis; null when gamma >= 1. */
    public Vec3 centralPointOrNull() {
        if (gamma >= 1.0) {
            return null;
        }
        Vec3 inPlane = ex.scale(x).add(ey.scale(y));
        if (gamma < 1e-12) {
            return axisU.scale(-1.0);
        }
        double zeta = -Math.sqrt(1.0 - gamma * gamma);
        return inPlane.add(axisU.scale(zeta));
    }

    /**
     * Surface point closest to the shadow axis: the central point for a
     * central eclipse, or the Earth's limb point for a partial eclipse.
     */
    public Vec3 nearestSurfacePoint() {
        Vec3 central = centralPointOrNull();
        if (central != null) {
            return central;
        }
        Vec3 inPlane = ex.scale(x).add(ey.scale(y));
        return inPlane.scale(1.0 / gamma);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
