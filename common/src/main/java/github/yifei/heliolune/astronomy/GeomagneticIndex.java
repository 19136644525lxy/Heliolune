package github.yifei.heliolune.astronomy;

/**
 * Deterministic geomagnetic activity model. Intended for P1 verification and
 * later event engine use; replace with data/randomness in later milestones.
 */
public final class GeomagneticIndex {
    private GeomagneticIndex() {
    }

    public static double kpAt(double day) {
        double activity = SolarCycle.activityIndex(day);
        double wave = 0.55 * Math.sin(day * 1.31 + 0.7)
                + 0.35 * Math.sin(day * 0.47 + 2.1)
                + 0.25 * Math.sin(day * 2.17 + 1.3);
        double kp = 2.0 + 2.2 * activity + 1.4 * wave * (0.4 + 0.6 * activity);
        return clamp(kp, 0.0, 9.0);
    }

    public static int kpIndex(double day) {
        return (int) Math.round(kpAt(day));
    }

    /** 0..1 probability of an aurora being visible at this absolute latitude. */
    public static double auroraProbability(double day, double latitudeDeg) {
        double kp = kpAt(day);
        double threshold = 8.0 - (Math.abs(latitudeDeg) / 90.0) * 5.0;
        return clamp((kp - threshold) / 3.0, 0.0, 1.0);
    }

    public static boolean auroraLikely(double day, double latitudeDeg) {
        return auroraProbability(day, latitudeDeg) >= 0.5;
    }

    /** CME travel time in game days, 1..2 days by construction. */
    public static double cmeTravelDays(double flareDay) {
        return 1.5 + 0.5 * Math.sin(flareDay * 0.73);
    }

    public static double kpDuringStorm(double flareDay) {
        double arrival = flareDay + cmeTravelDays(flareDay);
        double strength = SolarCycle.activityIndex(arrival);
        double variation = 0.7 + 0.3 * Math.abs(Math.sin(flareDay * 1.1));
        return clamp(4.0 + 4.5 * strength * variation, 0.0, 9.0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
