package github.yifei.heliolune.astronomy;

public record MoonPosition(
        double day,
        double eclipticLongitudeDeg,
        double eclipticLatitudeDeg,
        double rightAscensionDeg,
        double declinationDeg,
        double distanceEr,
        double distanceKm,
        double angularRadiusDeg,
        double phaseFraction,
        double elongationDeg,
        double illumination,
        double nodeLongitudeDeg,
        double perigeeLongitudeDeg,
        double meanAnomalyDeg,
        double argumentOfLatitudeDeg
) {
    public LunarPhase phase() {
        return LunarPhase.fromSynodicFraction(phaseFraction);
    }
}
