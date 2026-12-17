package github.yifei.heliolune.effect;

import java.util.Random;

/**
 * Deterministic schedule for the independent Sun-Moon Harmony event.
 *
 * <p>The world clock is split into fixed 15-day cycles. Every cycle contains
 * exactly one random 24,000-tick (one full game day) event window. The start
 * offset is derived from the world seed and the cycle index, so the schedule
 * survives restarts, never repeats a catch-up event after a reload, and works
 * the same way on every client/server without extra saved data.</p>
 */
public final class HarmonySchedule {
    public static final int CYCLE_DAYS = 15;
    public static final int EVENT_DURATION_TICKS = 24000;
    public static final long CYCLE_TICKS = (long) CYCLE_DAYS * 24000L;
    /** Possible start offsets inside a cycle: 0 .. CYCLE_TICKS - EVENT_DURATION_TICKS. */
    private static final int START_SPAN_TICKS = (int) (CYCLE_TICKS - EVENT_DURATION_TICKS) + 1;

    private HarmonySchedule() {
    }

    /** A half-open event window {@code [startTick, endTick)} inside one cycle. */
    public record Window(long cycle, long startTick, long endTick) {
        public Window {
            if (endTick <= startTick) {
                throw new IllegalArgumentException("empty harmony window");
            }
        }

        public boolean contains(long clockTicks) {
            return clockTicks >= startTick && clockTicks < endTick;
        }

        public long durationTicks() {
            return endTick - startTick;
        }
    }

    public static long cycleOf(long clockTicks) {
        return Math.floorDiv(clockTicks, CYCLE_TICKS);
    }

    public static Window windowForCycle(long worldSeed, long cycle) {
        long cycleStart = Math.multiplyExact(cycle, CYCLE_TICKS);
        int offset = new Random(mix(worldSeed ^ mix(cycle * 0x9E3779B97F4A7C15L)))
                .nextInt(START_SPAN_TICKS);
        long start = cycleStart + offset;
        return new Window(cycle, start, start + EVENT_DURATION_TICKS);
    }

    /** Returns the active window at {@code clockTicks}, or {@code null} outside an event. */
    public static Window activeWindow(long worldSeed, long clockTicks) {
        long cycle = cycleOf(clockTicks);
        Window window = windowForCycle(worldSeed, cycle);
        return window.contains(clockTicks) ? window : null;
    }

    public static boolean isActive(long worldSeed, long clockTicks) {
        return activeWindow(worldSeed, clockTicks) != null;
    }

    /** Remaining ticks in the active event, or 0 when no event is active. */
    public static long remainingTicks(long worldSeed, long clockTicks) {
        Window window = activeWindow(worldSeed, clockTicks);
        return window == null ? 0L : window.endTick() - clockTicks;
    }

    /**
     * Returns the next window starting after {@code clockTicks}, or the active
     * window when {@code includeActive} is true. An upcoming window in the
     * current cycle is preferred over the next cycle.
     */
    public static Window nextWindow(long worldSeed, long clockTicks, boolean includeActive) {
        long cycle = cycleOf(clockTicks);
        Window current = windowForCycle(worldSeed, cycle);
        if (includeActive && current.contains(clockTicks)) {
            return current;
        }
        if (clockTicks < current.startTick()) {
            return current;
        }
        return windowForCycle(worldSeed, cycle + 1);
    }

    /** Converts a fractional day (midnight at day fraction 0.25) to world clock ticks. */
    public static long clockTicksOfDay(double day) {
        return Math.round(day * 24000.0 - 6000.0);
    }

    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
