package github.yifei.heliolune.astronomy;

/**
 * Location-independent visual timeline for a global total solar eclipse.
 *
 * <p>The visual contact window is wider than the gameplay window in
 * {@link MoonEventModel#TOTAL_SOLAR_WINDOW_DAYS} so players can watch the
 * partial phases build up and recover. Around the eclipse day's canonical
 * noon the Moon moves steadily across the Sun along a slightly tilted path
 * (entering from the lower right and leaving at the upper left); the middle
 * part of the window is the totality plateau where the Moon stays fully
 * inside the Sun's disc. All observers see the same shadow geometry,
 * matching the global gameplay event.</p>
 */
public final class SolarEclipseVisual {
    /** Half-window of the visual eclipse, in in-game days (72 seconds total). */
    public static final double VISUAL_WINDOW_DAYS = 0.03;
    /**
     * Small lead placed after first contact when an admin force-triggers the
     * eclipse, so the command's integer tick rounding never starts the visual
     * slightly before the contact boundary.
     */
    public static final double TRIGGER_LEAD_DAYS = 0.0002;
    /** Fraction of the half-window during which the Sun is fully covered. */
    public static final double TOTALITY_PLATEAU_FRACTION = 0.15;
    /** Inclination of the apparent Moon path, in degrees from horizontal. */
    public static final double PATH_ANGLE_DEG = 20.0;
    private static final double MIN_RADIUS_RATIO = 1.02;
    private static final double PATH_SIN = Math.sin(Math.toRadians(PATH_ANGLE_DEG));
    private static final double PATH_COS = Math.cos(Math.toRadians(PATH_ANGLE_DEG));

    public record SolarShadow(double moonX, double moonY, double radiusRatio, double coverage) {
    }

    private SolarEclipseVisual() {
    }

    /** Day at which an admin-triggered eclipse should begin (just after first contact). */
    public static double visualStart(double centerDay) {
        return centerDay - VISUAL_WINDOW_DAYS + TRIGGER_LEAD_DAYS;
    }

    /** First day on which the eclipse visual is completely over. */
    public static double visualEnd(double centerDay) {
        return centerDay + VISUAL_WINDOW_DAYS;
    }

    /**
     * Computes the Sun-pass shadow parameters for a phase in {@code [-1, 1]}.
     * {@code phase = (day - windowCenter) / VISUAL_WINDOW_DAYS}; values outside
     * the window produce no obscuration. The returned position is in solar
     * radii relative to the Sun's centre; positive x is right and positive y is
     * up on the sky.
     */
    public static SolarShadow at(double phase, double angularRadiusRatio) {
        double ratio = Math.max(MIN_RADIUS_RATIO, angularRadiusRatio);
        if (Double.isNaN(phase)) {
            return new SolarShadow(0.0, 0.0, ratio, 0.0);
        }
        double abs = Math.abs(phase);
        double distance;
        double coverage;
        if (abs >= 1.0) {
            distance = ratio + 1.0;
            coverage = 0.0;
        } else if (abs <= TOTALITY_PLATEAU_FRACTION) {
            distance = (ratio - 1.0) * (abs / TOTALITY_PLATEAU_FRACTION);
            coverage = 1.0;
        } else {
            distance = (ratio - 1.0) + 2.0
                    * ((abs - TOTALITY_PLATEAU_FRACTION) / (1.0 - TOTALITY_PLATEAU_FRACTION));
            coverage = overlap(distance, ratio);
        }
        double direction = phase == 0.0 ? 0.0 : -Math.signum(phase);
        double moonX = direction * distance * PATH_SIN;
        double moonY = -direction * distance * PATH_COS;
        return new SolarShadow(moonX, moonY, ratio, coverage);
    }

    /** Fraction of the Sun's disc covered by a Moon disc of radius {@code ratio}. */
    private static double overlap(double distance, double ratio) {
        if (distance >= ratio + 1.0) {
            return 0.0;
        }
        if (distance <= Math.max(0.0, ratio - 1.0)) {
            return 1.0;
        }
        double d2 = distance * distance;
        double r2 = ratio * ratio;
        double alpha = Math.acos(clamp((d2 + 1.0 - r2) / (2.0 * distance)));
        double beta = Math.acos(clamp((d2 + r2 - 1.0) / (2.0 * distance * ratio)));
        double product = (-distance + 1.0 + ratio)
                * (distance + 1.0 - ratio)
                * (distance - 1.0 + ratio)
                * (distance + 1.0 + ratio);
        double area = alpha + r2 * beta - 0.5 * Math.sqrt(Math.max(0.0, product));
        return clamp(area / Math.PI);
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }
}
