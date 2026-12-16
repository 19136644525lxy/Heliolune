package github.yifei.heliolune.astronomy;

public enum LunarEclipseType {
    PENUMBRAL("heliolune.lunar_eclipse.penumbral"),
    PARTIAL("heliolune.lunar_eclipse.partial"),
    TOTAL("heliolune.lunar_eclipse.total");

    private final String translationKey;

    LunarEclipseType(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }
}
