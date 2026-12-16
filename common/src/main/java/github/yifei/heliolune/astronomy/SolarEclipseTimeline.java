package github.yifei.heliolune.astronomy;

/**
 * Client-side timing latch for the global solar-eclipse visual.
 *
 * <p>The client world clock is a prediction that is corrected by time packets
 * from the server. Around a stall, a pause or a login the reported day can
 * jump backwards or forwards, and a correction that crossed the window edge
 * used to replay the whole animation. This latch follows only forward
 * progress for one eclipse (identified by its noon-window center) and ignores
 * every backwards correction, no matter how large. A finished eclipse stays
 * finished for that center day. Only a different eclipse center (the next
 * eclipse, or a world change through {@link #reset()}) starts a fresh
 * timeline.</p>
 *
 * <p>This class is pure Java so the latch rules can be tested without a
 * client.</p>
 */
public final class SolarEclipseTimeline {
    private static final double CENTER_EPSILON = 1.0e-9;

    public record Frame(double day, double phase, boolean active, boolean finished) {
    }

    private double eclipseCenter = Double.NaN;
    private double visualDay = Double.NaN;
    private boolean started;
    private boolean finished;

    /** Forgets everything (called when leaving a world). */
    public void reset() {
        eclipseCenter = Double.NaN;
        visualDay = Double.NaN;
        started = false;
        finished = false;
    }

    /**
     * Advances the visual timeline to {@code rawDay}. {@code centerDay} is the
     * canonical noon center of the eclipse whose calendar day is being
     * rendered, or {@code NaN} when the day has no total solar eclipse.
     */
    public Frame update(double rawDay, double centerDay) {
        if (Double.isNaN(centerDay)) {
            // No eclipse on this day. Keep the latch intact so a server
            // correction that briefly leaves and re-enters the eclipse day
            // cannot restart an eclipse that already finished.
            return new Frame(rawDay, Double.NaN, false, false);
        }
        double windowStart = centerDay - SolarEclipseVisual.VISUAL_WINDOW_DAYS;
        if (Double.isNaN(eclipseCenter) || Math.abs(centerDay - eclipseCenter) > CENTER_EPSILON) {
            // A brand new eclipse: start from whatever part of the window
            // the clock is showing right now.
            eclipseCenter = centerDay;
            visualDay = rawDay;
            finished = false;
            started = rawDay >= windowStart;
        } else if (!started) {
            // Still before first contact: let the clock settle freely.
            visualDay = rawDay;
            if (rawDay >= windowStart) {
                started = true;
            }
        } else if (rawDay > visualDay) {
            // Only follow forward movement. Backwards corrections of any size
            // are ignored while the Moon keeps moving across the Sun.
            visualDay = rawDay;
        }
        if (visualDay >= windowStart) {
            started = true;
        }
        double phase = (visualDay - centerDay) / SolarEclipseVisual.VISUAL_WINDOW_DAYS;
        if (phase > 1.0 + 1.0e-9) {
            finished = true;
        }
        boolean active = !finished && phase >= -1.0 && phase <= 1.0 + 1.0e-9;
        return new Frame(visualDay, phase, active, finished);
    }
}
