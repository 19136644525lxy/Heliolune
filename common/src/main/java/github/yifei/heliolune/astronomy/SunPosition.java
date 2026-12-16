package github.yifei.heliolune.astronomy;

public record SunPosition(
        double day,
        double meanLongitudeDeg,
        double meanAnomalyDeg,
        double trueLongitudeDeg,
        double apparentLongitudeDeg,
        double rightAscensionDeg,
        double declinationDeg,
        double distanceAu,
        double distanceEr,
        double angularRadiusDeg,
        double equationOfTimeMinutes
) {
}
