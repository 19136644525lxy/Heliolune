package github.yifei.heliolune.astronomy;

public enum SolarEclipseType {
    PARTIAL("heliolune.solar_eclipse.partial"),
    ANNULAR("heliolune.solar_eclipse.annular"),
    TOTAL("heliolune.solar_eclipse.total"),
    HYBRID("heliolune.solar_eclipse.hybrid");

    private final String translationKey;

    SolarEclipseType(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }
}
