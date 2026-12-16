package github.yifei.heliolune.client;

/**
 * Slowly fades the extra daytime stars in and out during a solar eclipse.
 *
 * <p>The coverage curve alone changes too quickly near totality, which made
 * stars pop on in an instant. This envelope starts the fade at partial
 * coverage and low-pass filters the target brightness in real time, so the
 * star field brightens and dims gradually. Pure Java so it can be tested
 * without a client.</p>
 */
public final class StarFadeEnvelope {
    /** Coverage at which the star fade starts. */
    public static final double FADE_START_COVERAGE = 0.45;
    /** Coverage at which the star target reaches full brightness. */
    public static final double FADE_FULL_COVERAGE = 0.995;
    /** Exponential time constant of the fade, in seconds. */
    public static final double FADE_TIME_CONSTANT_SECONDS = 3.0;
    /** Frames longer than this are treated as this length (pause/tab-out guard). */
    public static final double MAX_STEP_SECONDS = 0.1;

    private double brightness;

    public void reset() {
        brightness = 0.0;
    }

    public double brightness() {
        return brightness;
    }

    /**
     * Advances the envelope by one rendered frame.
     *
     * @param vanillaStarBrightness brightness vanilla computed for this frame
     * @param coverage eclipse coverage (0..1)
     * @param rainBrightness vanilla rain dimming multiplier (0..1)
     * @param deltaSeconds real seconds since the previous frame
     * @return star brightness to render this frame
     */
    public float update(float vanillaStarBrightness, double coverage, float rainBrightness,
                        double deltaSeconds) {
        double safeCoverage = Double.isNaN(coverage) ? 0.0 : clamp(coverage, 0.0, 1.0);
        double safeRain = Double.isNaN(rainBrightness) ? 0.0 : clamp(rainBrightness, 0.0, 1.0);
        double target = smoothstep(FADE_START_COVERAGE, FADE_FULL_COVERAGE, safeCoverage)
                * 1.05 * safeRain;
        double dt = Math.max(0.0, Math.min(MAX_STEP_SECONDS, deltaSeconds));
        if (dt > 0.0) {
            double response = 1.0 - Math.exp(-dt / FADE_TIME_CONSTANT_SECONDS);
            brightness += (target - brightness) * response;
        }
        if (brightness < 1.0e-4 && target < 1.0e-4) {
            brightness = 0.0;
        }
        return (float) Math.min(1.0, Math.max(vanillaStarBrightness, brightness));
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
