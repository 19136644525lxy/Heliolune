package github.yifei.heliolune.astronomy;

/**
 * Medium-precision Sun/Moon model for the fictional Heliolune timeline.
 *
 * <p>The orbital periods and perturbation terms are physically motivated
 * (synodic month, tropical year, lunar node regression), while the initial
 * longitudes are Heliolune constants. Day 0 is a new moon and the seasonal
 * phase is fixed relative to the fictional calendar; the model is deliberately
 * independent of any real-world date.</p>
 */
public final class OrbitalModel {
    public static final double SYNODIC_MONTH_DAYS = 29.530589;
    public static final double TROPICAL_YEAR_DAYS = 365.2422;
    public static final double SIDEREAL_MONTH_DAYS = 27.321661;
    public static final double OBLIQUITY_DEG = 23.4392911;
    public static final double SUN_ECCENTRICITY = 0.0167;
    public static final double SUN_PERIHELION_LONGITUDE_DEG = 282.94;
    public static final double SUN_MEAN_LONGITUDE_AT_EPOCH_DEG = 280.0;
    public static final double SUN_MEAN_MOTION_DEG_PER_DAY = 360.0 / TROPICAL_YEAR_DAYS;
    public static final double MOON_ECCENTRICITY = 0.0549;
    /**
     * Lunar orbit inclination to the ecliptic. Lowered from the real 5.145° so
     * total solar/lunar eclipses occur about 1.5x as often; lunar phases and
     * distances are unchanged.
     */
    public static final double MOON_INCLINATION_DEG = 3.5;
    public static final double MOON_SEMI_MAJOR_AXIS_ER = 60.2666;
    public static final double MOON_MEAN_MOTION_DEG_PER_DAY = 360.0 / SIDEREAL_MONTH_DAYS;
    public static final double MOON_NODE_RATE_DEG_PER_DAY = -0.0529539;
    public static final double MOON_PERIGEE_RATE_DEG_PER_DAY = 0.1114041;
    public static final double MOON_NODE_AT_EPOCH_DEG = 30.0;
    public static final double MOON_PERIGEE_AT_EPOCH_DEG = 83.0;

    public static final double KM_PER_EARTH_RADIUS = 6378.137;
    public static final double AU_KM = 149597870.7;
    public static final double AU_ER = AU_KM / KM_PER_EARTH_RADIUS;
    public static final double SUN_RADIUS_KM = 695700.0;
    public static final double SUN_RADIUS_ER = SUN_RADIUS_KM / KM_PER_EARTH_RADIUS;
    public static final double MOON_RADIUS_KM = 1737.4;
    public static final double MOON_RADIUS_ER = MOON_RADIUS_KM / KM_PER_EARTH_RADIUS;

    /** WGS84 flattening, used for observer positions on the virtual Earth. */
    public static final double EARTH_FLATTENING = 1.0 / 298.257223563;
    public static final double EARTH_E2 = EARTH_FLATTENING * (2.0 - EARTH_FLATTENING);
    /** Sidereal rotation rate in degrees per mean solar day. */
    public static final double EARTH_ROTATION_DEG_PER_DAY = 360.98564736629;
    /** One calendar day lasts 24,000 ticks = 20 real minutes = 1,200 seconds. */
    public static final double GAME_SECONDS_PER_DAY = 1200.0;

    private static final double ABERRATION_DEG = 0.00569;
    private static final double MOON_MEAN_LONGITUDE_AT_EPOCH_DEG = solveMoonMeanLongitudeAtEpoch();
    /**
     * Greenwich sidereal angle at day 0 00:00, chosen so the Sun is at the
     * local meridian's opposite side at fictional midnight (lon 0).
     */
    public static final double GMST_AT_EPOCH_DEG = normalize360(sunAt(0.0).rightAscensionDeg() + 180.0);

    private OrbitalModel() {
    }

    public static double normalize360(double degrees) {
        double r = degrees % 360.0;
        return r < 0.0 ? r + 360.0 : r;
    }

    public static double normalize180(double degrees) {
        double r = normalize360(degrees);
        return r > 180.0 ? r - 360.0 : r;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double sinDeg(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    private static double cosDeg(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }

    private static double sunEquationOfCenterDeg(double meanAnomalyDeg) {
        double m = Math.toRadians(meanAnomalyDeg);
        double e = SUN_ECCENTRICITY;
        return Math.toDegrees(
                (2.0 * e - e * e * e / 4.0) * Math.sin(m)
                        + (5.0 / 4.0) * e * e * Math.sin(2.0 * m)
                        + (13.0 / 12.0) * e * e * e * Math.sin(3.0 * m));
    }

    private static double moonLongitudePerturbationDeg(double mm, double ms, double d, double f) {
        return -1.274 * sinDeg(mm - 2.0 * d)
                + 0.658 * sinDeg(2.0 * d)
                - 0.186 * sinDeg(ms)
                - 0.059 * sinDeg(2.0 * mm - 2.0 * d)
                - 0.057 * sinDeg(mm - 2.0 * d + ms)
                + 0.053 * sinDeg(mm + 2.0 * d)
                + 0.046 * sinDeg(2.0 * d - ms)
                + 0.041 * sinDeg(mm - ms)
                - 0.035 * sinDeg(d)
                - 0.031 * sinDeg(mm + ms)
                - 0.015 * sinDeg(2.0 * f - 2.0 * d)
                + 0.011 * sinDeg(mm - 4.0 * d);
    }

    private static double moonLatitudePerturbationDeg(double mm, double d, double f) {
        return -0.173 * sinDeg(f - 2.0 * d)
                - 0.055 * sinDeg(mm - f - 2.0 * d)
                - 0.046 * sinDeg(mm + f - 2.0 * d)
                + 0.033 * sinDeg(f + 2.0 * d)
                + 0.017 * sinDeg(2.0 * mm + f);
    }

    private static double moonDistancePerturbationEr(double mm, double d) {
        return -0.58 * cosDeg(mm - 2.0 * d) - 0.46 * cosDeg(2.0 * d);
    }

    private static double solveMoonMeanLongitudeAtEpoch() {
        double lambdaSun = sunAt(0.0).apparentLongitudeDeg();
        double lo = lambdaSun - 10.0;
        double hi = lambdaSun + 10.0;
        double fLo = normalize180(moonLongitudeAtDay0(lo) - lambdaSun);
        double fHi = normalize180(moonLongitudeAtDay0(hi) - lambdaSun);
        for (int i = 0; i < 64; i++) {
            double mid = (lo + hi) * 0.5;
            double fm = normalize180(moonLongitudeAtDay0(mid) - lambdaSun);
            if (Math.signum(fm) == Math.signum(fLo)) {
                lo = mid;
                fLo = fm;
            } else {
                hi = mid;
                fHi = fm;
            }
        }
        return normalize360((lo + hi) * 0.5);
    }

    /**
     * Moon ecliptic longitude at day 0 for a candidate mean longitude; used only
     * to make the fictional epoch an exactly synchronized new moon.
     */
    private static double moonLongitudeAtDay0(double lmRaw) {
        double lsRaw = SUN_MEAN_LONGITUDE_AT_EPOCH_DEG;
        double lsMean = normalize360(lsRaw);
        double ms = normalize360(lsMean - SUN_PERIHELION_LONGITUDE_DEG);
        double node = MOON_NODE_AT_EPOCH_DEG;
        double perigee = MOON_PERIGEE_AT_EPOCH_DEG;
        double w = normalize360(perigee - node);
        double mm = normalize360(lmRaw - perigee);
        double d = normalize180(lmRaw - lsRaw);
        double f = normalize180(normalize360(lmRaw) - node);
        double dLon = moonLongitudePerturbationDeg(mm, ms, d, f);
        double e = MOON_ECCENTRICITY;
        double eccentricAnomaly = solveKepler(Math.toRadians(mm), e);
        double x = Math.cos(eccentricAnomaly) - e;
        double y = Math.sqrt(1.0 - e * e) * Math.sin(eccentricAnomaly);
        double trueAnomaly = Math.atan2(y, x);
        double incl = Math.toRadians(MOON_INCLINATION_DEG);
        double u = trueAnomaly + Math.toRadians(w);
        double cosU = Math.cos(u);
        double sinU = Math.sin(u);
        double cosN = Math.cos(Math.toRadians(node));
        double sinN = Math.sin(Math.toRadians(node));
        double xh = cosN * cosU - sinN * sinU * Math.cos(incl);
        double yh = sinN * cosU + cosN * sinU * Math.cos(incl);
        return normalize360(Math.toDegrees(Math.atan2(yh, xh)) + dLon);
    }

    public static SunPosition sunAt(double day) {
        double lsMean = normalize360(SUN_MEAN_LONGITUDE_AT_EPOCH_DEG + SUN_MEAN_MOTION_DEG_PER_DAY * day);
        double ms = normalize360(lsMean - SUN_PERIHELION_LONGITUDE_DEG);
        double center = sunEquationOfCenterDeg(ms);
        double trueLon = normalize360(lsMean + center);
        double apparentLon = normalize360(trueLon - ABERRATION_DEG);
        double trueAnomalyRad = Math.toRadians(ms + center);
        double e = SUN_ECCENTRICITY;
        double distanceAu = 1.000001018 * (1.0 - e * e) / (1.0 + e * Math.cos(trueAnomalyRad));
        double eps = Math.toRadians(OBLIQUITY_DEG);
        double lonRad = Math.toRadians(apparentLon);
        double ra = normalize360(Math.toDegrees(Math.atan2(Math.sin(lonRad) * Math.cos(eps), Math.cos(lonRad))));
        double dec = Math.toDegrees(Math.asin(clamp(Math.sin(eps) * Math.sin(lonRad), -1.0, 1.0)));
        double angularRadius = Math.toDegrees(Math.asin(clamp(SUN_RADIUS_KM / (distanceAu * AU_KM), -1.0, 1.0)));
        double equationOfTimeMinutes = normalize180(lsMean - ra) * 4.0;
        return new SunPosition(day, lsMean, ms, trueLon, apparentLon, ra, dec,
                distanceAu, distanceAu * AU_ER, angularRadius, equationOfTimeMinutes);
    }

    public static MoonPosition moonAt(double day) {
        double lsRaw = SUN_MEAN_LONGITUDE_AT_EPOCH_DEG + SUN_MEAN_MOTION_DEG_PER_DAY * day;
        double lsMean = normalize360(lsRaw);
        double ms = normalize360(lsMean - SUN_PERIHELION_LONGITUDE_DEG);
        double lmRaw = MOON_MEAN_LONGITUDE_AT_EPOCH_DEG + MOON_MEAN_MOTION_DEG_PER_DAY * day;
        double lmNorm = normalize360(lmRaw);
        double node = normalize360(MOON_NODE_AT_EPOCH_DEG + MOON_NODE_RATE_DEG_PER_DAY * day);
        double perigee = normalize360(MOON_PERIGEE_AT_EPOCH_DEG + MOON_PERIGEE_RATE_DEG_PER_DAY * day);
        double w = normalize360(perigee - node);
        double mm = normalize360(lmRaw - perigee);
        double d = normalize180(lmRaw - lsRaw);
        double f = normalize180(lmNorm - node);

        double dLon = moonLongitudePerturbationDeg(mm, ms, d, f);
        double dLat = moonLatitudePerturbationDeg(mm, d, f);
        double dR = moonDistancePerturbationEr(mm, d);

        double e = MOON_ECCENTRICITY;
        double eccentricAnomaly = solveKepler(Math.toRadians(mm), e);
        double x = Math.cos(eccentricAnomaly) - e;
        double y = Math.sqrt(1.0 - e * e) * Math.sin(eccentricAnomaly);
        double trueAnomaly = Math.atan2(y, x);
        double r0 = MOON_SEMI_MAJOR_AXIS_ER * (1.0 - e * Math.cos(eccentricAnomaly));
        double incl = Math.toRadians(MOON_INCLINATION_DEG);
        double u = trueAnomaly + Math.toRadians(w);
        double cosU = Math.cos(u);
        double sinU = Math.sin(u);
        double cosN = Math.cos(Math.toRadians(node));
        double sinN = Math.sin(Math.toRadians(node));
        double xh = r0 * (cosN * cosU - sinN * sinU * Math.cos(incl));
        double yh = r0 * (sinN * cosU + cosN * sinU * Math.cos(incl));
        double zh = r0 * sinU * Math.sin(incl);

        double lon = normalize360(Math.toDegrees(Math.atan2(yh, xh)) + dLon);
        double lat = Math.toDegrees(Math.asin(clamp(zh / r0, -1.0, 1.0))) + dLat;
        double r = r0 + dR;

        double eps = Math.toRadians(OBLIQUITY_DEG);
        double lonRad = Math.toRadians(lon);
        double latRad = Math.toRadians(lat);
        double cosLat = Math.cos(latRad);
        double xe = cosLat * Math.cos(lonRad);
        double ye = cosLat * Math.sin(lonRad);
        double ze = Math.sin(latRad);
        double yEq = ye * Math.cos(eps) - ze * Math.sin(eps);
        double zEq = ye * Math.sin(eps) + ze * Math.cos(eps);
        double ra = normalize360(Math.toDegrees(Math.atan2(yEq, xe)));
        double dec = Math.toDegrees(Math.asin(clamp(zEq, -1.0, 1.0)));

        SunPosition sun = sunAt(day);
        double elongation = normalize360(lon - sun.apparentLongitudeDeg());
        double illumination = 0.5 * (1.0 - Math.cos(Math.toRadians(elongation)));
        double angularRadius = Math.toDegrees(Math.asin(clamp(MOON_RADIUS_KM / (r * KM_PER_EARTH_RADIUS), -1.0, 1.0)));

        return new MoonPosition(day, lon, lat, ra, dec, r, r * KM_PER_EARTH_RADIUS,
                angularRadius, elongation / 360.0, elongation, illumination, node, perigee, mm,
                normalize360(lmNorm - node));
    }

    public static Vec3 sunVectorEr(SunPosition sun) {
        double eps = Math.toRadians(OBLIQUITY_DEG);
        double lon = Math.toRadians(sun.apparentLongitudeDeg());
        double xe = sun.distanceEr() * Math.cos(lon);
        double ye = sun.distanceEr() * Math.sin(lon);
        return new Vec3(xe, ye * Math.cos(eps), ye * Math.sin(eps));
    }

    public static Vec3 moonVectorEr(MoonPosition moon) {
        double eps = Math.toRadians(OBLIQUITY_DEG);
        double lon = Math.toRadians(moon.eclipticLongitudeDeg());
        double lat = Math.toRadians(moon.eclipticLatitudeDeg());
        double cosLat = Math.cos(lat);
        double xe = moon.distanceEr() * cosLat * Math.cos(lon);
        double ye = moon.distanceEr() * cosLat * Math.sin(lon);
        double ze = moon.distanceEr() * Math.sin(lat);
        return new Vec3(xe, ye * Math.cos(eps) - ze * Math.sin(eps), ye * Math.sin(eps) + ze * Math.cos(eps));
    }

    public static double gmstDeg(double day) {
        return normalize360(GMST_AT_EPOCH_DEG + EARTH_ROTATION_DEG_PER_DAY * day);
    }

    /**
     * Geocentric position of an observer on the virtual WGS84 ellipsoid,
     * in Earth equatorial radii, in the inertial equatorial frame.
     */
    public static Vec3 earthObserverVector(double latitudeDeg, double longitudeDeg, double gmstDeg) {
        double phi = Math.toRadians(latitudeDeg);
        double sinPhi = Math.sin(phi);
        double cosPhi = Math.cos(phi);
        double n = 1.0 / Math.sqrt(1.0 - EARTH_E2 * sinPhi * sinPhi);
        double rhoCosPhi = n * cosPhi;
        double rhoSinPhi = n * (1.0 - EARTH_E2) * sinPhi;
        double lonInertial = Math.toRadians(longitudeDeg + gmstDeg);
        return new Vec3(rhoCosPhi * Math.cos(lonInertial), rhoCosPhi * Math.sin(lonInertial), rhoSinPhi);
    }

    public static Vec3 earthObserverVectorAt(double day, double latitudeDeg, double longitudeDeg) {
        return earthObserverVector(latitudeDeg, longitudeDeg, gmstDeg(day));
    }

    public static double solarAltitudeDeg(double day, double latitudeDeg, double longitudeDeg) {
        SunPosition sun = sunAt(day);
        double hourAngle = Math.toRadians(gmstDeg(day) + longitudeDeg - sun.rightAscensionDeg());
        double lat = Math.toRadians(latitudeDeg);
        double dec = Math.toRadians(sun.declinationDeg());
        double sinAlt = Math.sin(lat) * Math.sin(dec) + Math.cos(lat) * Math.cos(dec) * Math.cos(hourAngle);
        return Math.toDegrees(Math.asin(clamp(sinAlt, -1.0, 1.0)));
    }

    /** Day length in hours for a solar declination and latitude. */
    public static double dayLengthHours(double latitudeDeg, double solarDeclinationDeg) {
        double lat = Math.toRadians(latitudeDeg);
        double dec = Math.toRadians(solarDeclinationDeg);
        double cosH = clamp(-Math.tan(lat) * Math.tan(dec), -1.0, 1.0);
        return 2.0 * Math.toDegrees(Math.acos(cosH)) / 15.0;
    }

    /** Converts an inertial surface point to geodetic latitude/longitude at the given day. */
    public static double[] surfaceToLatLon(Vec3 point, double day) {
        double gmst = gmstDeg(day);
        double lon = normalize180(Math.toDegrees(Math.atan2(point.y(), point.x())) - gmst);
        double r = point.length();
        double z = point.z() / r;
        double sinGeocentric = clamp(z, -1.0, 1.0);
        double latGeocentric = Math.asin(sinGeocentric);
        double latGeodetic = Math.atan2(Math.sin(latGeocentric), (1.0 - EARTH_E2) * Math.cos(latGeocentric));
        return new double[]{Math.toDegrees(latGeodetic), lon};
    }

    /**
     * Converts an inertial (equatorial) direction into the local Minecraft sky
     * frame at the given day and observer: +X east, +Y up (zenith), -Z north.
     * The returned vector is normalized.
     */
    public static Vec3 toLocalSkyDirection(Vec3 inertialDirection, double day, double latitudeDeg,
                                           double longitudeDeg) {
        Vec3 up = earthObserverVectorAt(day, latitudeDeg, longitudeDeg).normalize();
        Vec3 pole = new Vec3(0.0, 0.0, 1.0);
        Vec3 east = pole.cross(up);
        if (east.length() < 1e-9) {
            east = new Vec3(1.0, 0.0, 0.0);
        }
        east = east.normalize();
        Vec3 north = up.cross(east).normalize();
        Vec3 direction = inertialDirection.normalize();
        double eastComponent = direction.dot(east);
        double upComponent = direction.dot(up);
        double northComponent = direction.dot(north);
        return new Vec3(eastComponent, upComponent, -northComponent);
    }

    /** Topocentric direction to the Sun in the local Minecraft sky frame. */
    public static Vec3 sunSkyDirection(double day, double latitudeDeg, double longitudeDeg) {
        SunPosition sun = sunAt(day);
        Vec3 observer = earthObserverVectorAt(day, latitudeDeg, longitudeDeg);
        Vec3 topocentric = sunVectorEr(sun).sub(observer);
        return toLocalSkyDirection(topocentric, day, latitudeDeg, longitudeDeg);
    }

    /** Topocentric direction to the Moon in the local Minecraft sky frame. */
    public static Vec3 moonSkyDirection(double day, double latitudeDeg, double longitudeDeg) {
        MoonPosition moon = moonAt(day);
        Vec3 observer = earthObserverVectorAt(day, latitudeDeg, longitudeDeg);
        Vec3 topocentric = moonVectorEr(moon).sub(observer);
        return toLocalSkyDirection(topocentric, day, latitudeDeg, longitudeDeg);
    }

    private static double solveKepler(double meanAnomaly, double eccentricity) {
        double m = meanAnomaly % (2.0 * Math.PI);
        if (m < 0.0) {
            m += 2.0 * Math.PI;
        }
        double ea = m + eccentricity * Math.sin(m);
        for (int i = 0; i < 12; i++) {
            double delta = (ea - eccentricity * Math.sin(ea) - m) / (1.0 - eccentricity * Math.cos(ea));
            ea -= delta;
            if (Math.abs(delta) < 1e-13) {
                break;
            }
        }
        return ea;
    }
}
