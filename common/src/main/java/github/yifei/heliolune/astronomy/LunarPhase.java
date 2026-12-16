package github.yifei.heliolune.astronomy;

/**
 * Eight lunar phases. {@code phaseFraction} 0 is new moon, 0.5 is full moon,
 * and 1 returns to new moon.
 */
public enum LunarPhase {
    NEW_MOON(0, "heliolune.moon_phase.new_moon"),
    WAXING_CRESCENT(1, "heliolune.moon_phase.waxing_crescent"),
    FIRST_QUARTER(2, "heliolune.moon_phase.first_quarter"),
    WAXING_GIBBOUS(3, "heliolune.moon_phase.waxing_gibbous"),
    FULL_MOON(4, "heliolune.moon_phase.full_moon"),
    WANING_GIBBOUS(5, "heliolune.moon_phase.waning_gibbous"),
    LAST_QUARTER(6, "heliolune.moon_phase.last_quarter"),
    WANING_CRESCENT(7, "heliolune.moon_phase.waning_crescent");

    private static final LunarPhase[] VALUES = values();

    private final int index;
    private final String translationKey;

    LunarPhase(int index, String translationKey) {
        this.index = index;
        this.translationKey = translationKey;
    }

    public int index() {
        return index;
    }

    public String translationKey() {
        return translationKey;
    }

    public boolean isWaxing() {
        return index >= 1 && index <= 3;
    }

    public static LunarPhase fromSynodicFraction(double phaseFraction) {
        double f = phaseFraction - Math.floor(phaseFraction);
        int i = (int) Math.floor(f * 8.0 + 0.5) % 8;
        return VALUES[Math.floorMod(i, 8)];
    }
}
