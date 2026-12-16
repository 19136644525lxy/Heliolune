package github.yifei.heliolune.astronomy;

/** Deterministic 11-year solar activity model with a fictional epoch. */
public final class SolarCycle {
    public static final double CYCLE_YEARS = 11.0;
    public static final double REFERENCE_MAXIMUM_DAY = 1826.0;

    public enum Phase {
        MINIMUM("heliolune.solar_cycle.phase.minimum"),
        RISING("heliolune.solar_cycle.phase.rising"),
        MAXIMUM("heliolune.solar_cycle.phase.maximum"),
        DECLINING("heliolune.solar_cycle.phase.declining");

        private final String translationKey;

        Phase(String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            return translationKey;
        }
    }

    private SolarCycle() {
    }

    /** Smoothed sunspot number, 0..100. */
    public static double smoothedSunspotNumber(double day) {
        double phase = (day - REFERENCE_MAXIMUM_DAY) / (CYCLE_YEARS * OrbitalModel.TROPICAL_YEAR_DAYS);
        return 50.0 + 50.0 * Math.cos(2.0 * Math.PI * phase);
    }

    /** 0 = quiet minimum, 1 = solar maximum. */
    public static double activityIndex(double day) {
        return smoothedSunspotNumber(day) / 100.0;
    }

    public static Phase phaseAt(double day) {
        double cycle = (day - REFERENCE_MAXIMUM_DAY) / (CYCLE_YEARS * OrbitalModel.TROPICAL_YEAR_DAYS);
        double x = cycle - Math.floor(cycle);
        if (x < 0.10 || x >= 0.90) {
            return Phase.MAXIMUM;
        }
        if (x < 0.40) {
            return Phase.DECLINING;
        }
        if (x < 0.60) {
            return Phase.MINIMUM;
        }
        return Phase.RISING;
    }

    /** Probability of one flare event per game day for this model. */
    public static double flareProbabilityPerDay(double day) {
        return 0.02 * (0.3 + 1.4 * activityIndex(day));
    }

    /** Conditional probability that a flare launches an Earth-directed CME. */
    public static double cmeProbabilityGivenFlare(double day) {
        return 0.25 * (0.5 + activityIndex(day));
    }
}
