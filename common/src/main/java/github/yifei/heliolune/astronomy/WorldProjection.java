package github.yifei.heliolune.astronomy;

import java.util.List;

/**
 * Maps Heliolune's virtual Earth coordinates to Minecraft world x/z.
 * Default origin 45 N, 0 E with 1000 blocks per degree (x east, -z north).
 */
public final class WorldProjection {
    public static final double DEFAULT_ORIGIN_LAT = 45.0;
    public static final double DEFAULT_ORIGIN_LON = 0.0;
    public static final double DEFAULT_BLOCKS_PER_DEGREE = 1000.0;
    public static final double KM_PER_DEGREE = 111.32;
    public static final WorldProjection DEFAULT = new WorldProjection(
            DEFAULT_ORIGIN_LAT, DEFAULT_ORIGIN_LON, DEFAULT_BLOCKS_PER_DEGREE);

    private final double originLatitudeDeg;
    private final double originLongitudeDeg;
    private final double blocksPerDegree;

    public WorldProjection(double originLatitudeDeg, double originLongitudeDeg, double blocksPerDegree) {
        this.originLatitudeDeg = originLatitudeDeg;
        this.originLongitudeDeg = OrbitalModel.normalize180(originLongitudeDeg);
        this.blocksPerDegree = blocksPerDegree;
        if (blocksPerDegree <= 0.0) {
            throw new IllegalArgumentException("blocksPerDegree must be positive");
        }
    }

    public double originLatitudeDeg() {
        return originLatitudeDeg;
    }

    public double originLongitudeDeg() {
        return originLongitudeDeg;
    }

    public double blocksPerDegree() {
        return blocksPerDegree;
    }

    public Observer observerAt(double worldX, double worldZ) {
        double lat = originLatitudeDeg - worldZ / blocksPerDegree;
        lat = Math.max(-85.0, Math.min(85.0, lat));
        double lon = OrbitalModel.normalize180(originLongitudeDeg + worldX / blocksPerDegree);
        return new Observer(lat, lon);
    }

    public double[] worldXZ(double latitudeDeg, double longitudeDeg) {
        double lonDelta = OrbitalModel.normalize180(longitudeDeg - originLongitudeDeg);
        double x = lonDelta * blocksPerDegree;
        double z = (originLatitudeDeg - latitudeDeg) * blocksPerDegree;
        return new double[]{x, z};
    }

    public double blocksPerKm() {
        return blocksPerDegree / KM_PER_DEGREE;
    }

    public double kmPerBlock() {
        return KM_PER_DEGREE / blocksPerDegree;
    }

    /** Average central-shadow speed in blocks per game second along a sampled path. */
    public double shadowSpeedBlocksPerGameSecond(List<EclipsePathPoint> path) {
        if (path.size() < 2) {
            return 0.0;
        }
        EclipsePathPoint first = path.get(0);
        EclipsePathPoint last = path.get(path.size() - 1);
        double dtDays = last.day() - first.day();
        if (dtDays <= 0.0) {
            return 0.0;
        }
        double total = 0.0;
        for (int i = 1; i < path.size(); i++) {
            EclipsePathPoint a = path.get(i - 1);
            EclipsePathPoint b = path.get(i);
            double[] pa = worldXZ(a.latitudeDeg(), a.longitudeDeg());
            double[] pb = worldXZ(b.latitudeDeg(), b.longitudeDeg());
            total += Math.hypot(pb[0] - pa[0], pb[1] - pa[1]);
        }
        return total / (dtDays * OrbitalModel.GAME_SECONDS_PER_DAY);
    }
}
