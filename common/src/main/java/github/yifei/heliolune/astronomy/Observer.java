package github.yifei.heliolune.astronomy;

/** A virtual observer on the Heliolune Earth ellipsoid. */
public record Observer(double latitudeDeg, double longitudeDeg) {
    public Observer {
        if (latitudeDeg < -90.0 || latitudeDeg > 90.0) {
            throw new IllegalArgumentException("latitude out of range: " + latitudeDeg);
        }
        longitudeDeg = OrbitalModel.normalize180(longitudeDeg);
    }
}
