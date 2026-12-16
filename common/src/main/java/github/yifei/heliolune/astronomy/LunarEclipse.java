package github.yifei.heliolune.astronomy;

public record LunarEclipse(
        double greatestDay,
        LunarEclipseType type,
        double umbralMagnitude,
        double penumbralMagnitude,
        double gamma,
        double umbraRadiusEr,
        double penumbraRadiusEr,
        double c1Day,
        double u1Day,
        double u2Day,
        double u3Day,
        double u4Day,
        double c4Day,
        double totalityGameSeconds
) {
    public boolean total() {
        return type == LunarEclipseType.TOTAL;
    }
}
