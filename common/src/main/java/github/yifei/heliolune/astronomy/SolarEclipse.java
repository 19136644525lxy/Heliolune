package github.yifei.heliolune.astronomy;

import java.util.List;

public record SolarEclipse(
        double greatestDay,
        SolarEclipseType type,
        double magnitude,
        double obscuration,
        double gamma,
        double pathWidthKm,
        double maxDurationGameSeconds,
        double pathStartDay,
        double pathEndDay,
        List<EclipsePathPoint> centerline
) {
    public SolarEclipse {
        centerline = List.copyOf(centerline);
    }

    public boolean central() {
        return type == SolarEclipseType.TOTAL
                || type == SolarEclipseType.ANNULAR
                || type == SolarEclipseType.HYBRID;
    }

    public boolean totalInNature() {
        return type == SolarEclipseType.TOTAL || type == SolarEclipseType.HYBRID;
    }
}
