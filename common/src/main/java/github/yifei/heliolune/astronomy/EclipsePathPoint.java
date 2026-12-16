package github.yifei.heliolune.astronomy;

/** One sample on the central eclipse path (global centerline). */
public record EclipsePathPoint(
        double day,
        double latitudeDeg,
        double longitudeDeg,
        double widthKm
) {
}
