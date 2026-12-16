package github.yifei.heliolune.astronomy;

/**
 * Local solar-eclipse circumstances for one observer. Contact times are game
 * days from the fictional epoch; {@code totalityGameSeconds} is already scaled
 * to game time (one game day = 20 real minutes).
 */
public record LocalCircumstances(
        boolean visible,
        SolarEclipseType type,
        double magnitude,
        double obscuration,
        double c1Day,
        double c2Day,
        double maxDay,
        double c3Day,
        double c4Day,
        double totalityGameSeconds,
        double sunAltitudeAtMaxDeg,
        double solarAngularRadiusDeg,
        double lunarAngularRadiusDeg
) {
    public static LocalCircumstances none() {
        return new LocalCircumstances(false, SolarEclipseType.PARTIAL, 0.0, 0.0,
                Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                0.0, Double.NaN, Double.NaN, Double.NaN);
    }

    public boolean central() {
        return visible && (type == SolarEclipseType.TOTAL || type == SolarEclipseType.ANNULAR);
    }
}
