package github.yifei.heliolune.astronomy;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure model for the moon events of the fictional calendar (M09-M16).
 *
 * <p>All flags are derived deterministically from the in-game day number; no
 * random numbers are involved. Total lunar and solar eclipses are flagged for
 * the actual contact window, while the other moon events last for the whole
 * fictional calendar day in which their instant occurs.</p>
 */
public final class MoonEventModel {
    /** Lunar distance (Earth radii) at or below which a full moon is a supermoon. */
    public static final double SUPERMOON_MAX_DISTANCE_ER = 56.6;
    /** Lunar distance (Earth radii) at or above which a full moon is a micromoon. */
    public static final double MICROMOON_MIN_DISTANCE_ER = 63.0;
    /** Half-window of the total solar eclipse gameplay window, in in-game days. */
    public static final double TOTAL_SOLAR_WINDOW_DAYS = 0.01;

    private MoonEventModel() {
    }

    public record State(
            long calendarDay,
            boolean fullMoon,
            boolean newMoon,
            double moonDistanceEr,
            boolean supermoon,
            boolean micromoon,
            boolean blueMoon,
            boolean blackMoon,
            boolean harvestMoon,
            boolean huntersMoon,
            boolean bloodMoon,
            boolean totalSolarEclipse
    ) {
        /** Translation keys of notable non-total events for the optional notification. */
        public List<String> notificationKeys() {
            List<String> keys = new ArrayList<>(6);
            if (supermoon) {
                keys.add("heliolune.event.supermoon");
            }
            if (micromoon) {
                keys.add("heliolune.event.micromoon");
            }
            if (blueMoon) {
                keys.add("heliolune.event.blue_moon");
            }
            if (blackMoon) {
                keys.add("heliolune.event.black_moon");
            }
            if (harvestMoon) {
                keys.add("heliolune.event.harvest_moon");
            }
            if (huntersMoon) {
                keys.add("heliolune.event.hunters_moon");
            }
            return keys;
        }
    }

    /**
     * Evaluates every event flag for the given in-game day. The integer part of
     * {@code day} is the fictional calendar day.
     */
    public static State evaluate(double day) {
        return evaluate(day, FictionalCalendar.LeapRule.EVERY_4_YEARS);
    }

    /**
     * Evaluates every event flag using the configured fictional-calendar leap rule
     * for month-boundary events (blue moon, black moon, harvest moon, Hunter's Moon).
     * The astronomical instants themselves only depend on the continuous day number.
     */
    public static State evaluate(double day, FictionalCalendar.LeapRule leapRule) {
        long calendarDay = (long) Math.floor(day);
        double fullInstant = fullMoonInstant(calendarDay + 0.5);
        boolean fullMoon = (long) Math.floor(fullInstant) == calendarDay;
        double newInstant = newMoonInstant(calendarDay + 0.5);
        boolean newMoon = (long) Math.floor(newInstant) == calendarDay;

        double distance = OrbitalModel.moonAt(fullMoon ? fullInstant : day).distanceEr();
        boolean supermoon = fullMoon && distance <= SUPERMOON_MAX_DISTANCE_ER;
        boolean micromoon = fullMoon && distance >= MICROMOON_MIN_DISTANCE_ER;

        FictionalCalendar.CalendarDate date = FictionalCalendar.fromDayNumber(calendarDay, leapRule);
        long monthStart = FictionalCalendar.toDayNumber(
                new FictionalCalendar.CalendarDate(date.year(), date.month(), 1), leapRule);
        long monthEnd = monthStart + FictionalCalendar.daysInMonth(date.year(), date.month(), leapRule);
        List<Long> fullMoons = fullMoonDays(monthStart, monthEnd);
        List<Long> newMoons = newMoonDays(monthStart, monthEnd);
        boolean blueMoon = fullMoon && indexAfterFirst(fullMoons, calendarDay);
        boolean blackMoon = newMoon && indexAfterFirst(newMoons, calendarDay);

        double equinox = FictionalCalendar.toDayNumber(
                new FictionalCalendar.CalendarDate(date.year(), 9, 22), leapRule) + 0.5;
        double harvestInstant = nearestFullMoonInstant(equinox);
        long harvestDay = (long) Math.floor(harvestInstant);
        double huntersInstant = fullMoonInstant(harvestInstant + OrbitalModel.SYNODIC_MONTH_DAYS + 0.5);
        long huntersDay = (long) Math.floor(huntersInstant);
        boolean harvestMoon = calendarDay == harvestDay;
        boolean huntersMoon = calendarDay == huntersDay && huntersDay != harvestDay;

        boolean bloodMoon = false;
        for (LunarEclipse eclipse : LunarEclipseCalculator.findLunarEclipses(calendarDay - 2, calendarDay + 3)) {
            if (isLunarTotalWindow(eclipse, day)) {
                bloodMoon = true;
                break;
            }
        }
        boolean totalSolarEclipse = isTotalSolarEclipseWindow(day);

        return new State(calendarDay, fullMoon, newMoon, distance, supermoon, micromoon,
                blueMoon, blackMoon, harvestMoon, huntersMoon, bloodMoon, totalSolarEclipse);
    }

    /** Instant (day number with fraction) of the full moon nearest to {@code nearDay}. */
    public static double fullMoonInstant(double nearDay) {
        return solvePhase(nearDay, 0.5);
    }

    /** Instant (day number with fraction) of the new moon nearest to {@code nearDay}. */
    public static double newMoonInstant(double nearDay) {
        return solvePhase(nearDay, 0.0);
    }

    /**
     * Global Heliolune window center of a total solar eclipse. The real greatest
     * eclipse can fall at any time of day (for example sunset), so the gameplay
     * and sky event is moved to noon of the same fictional calendar day. This
     * keeps the event visible everywhere in the overworld, independently of the
     * player's position.
     */
    public static double solarEclipseWindowCenter(double greatestDay) {
        return Math.floor(greatestDay) + 0.5;
    }

    /**
     * Returns {@code calendarDay + 0.5} when that fictional day contains a total
     * solar eclipse, otherwise {@code NaN}.
     */
    public static double totalSolarEclipseWindowCenter(long calendarDay) {
        for (SolarEclipse eclipse : EclipseCalculator.findSolarEclipses(calendarDay - 1, calendarDay + 2)) {
            if (eclipse.type() == SolarEclipseType.TOTAL
                    && (long) Math.floor(eclipse.greatestDay()) == calendarDay) {
                return calendarDay + 0.5;
            }
        }
        return Double.NaN;
    }

    /** True while the global noon window of a total solar eclipse is active. */
    public static boolean isTotalSolarEclipseWindow(double day) {
        long calendarDay = (long) Math.floor(day);
        double center = totalSolarEclipseWindowCenter(calendarDay);
        return !Double.isNaN(center) && Math.abs(day - center) <= TOTAL_SOLAR_WINDOW_DAYS;
    }

    /**
     * Global night-window center of a total lunar eclipse. The real greatest
     * eclipse can fall at any time of day, including daytime, when the Moon is
     * below the horizon. Blood Moons are therefore moved to the midnight
     * closest to the real instant ({@code floor(greatestDay + 0.5)}), so every
     * overworld player sees the same red Moon regardless of position.
     */
    public static double lunarEclipseNightCenter(double greatestDay) {
        return Math.floor(greatestDay + 0.5);
    }

    public static double lunarEclipseC1Day(LunarEclipse eclipse) {
        return lunarEclipseNightCenter(eclipse.greatestDay()) + (eclipse.c1Day() - eclipse.greatestDay());
    }

    public static double lunarEclipseU2Day(LunarEclipse eclipse) {
        return lunarEclipseNightCenter(eclipse.greatestDay()) + (eclipse.u2Day() - eclipse.greatestDay());
    }

    public static double lunarEclipseU3Day(LunarEclipse eclipse) {
        return lunarEclipseNightCenter(eclipse.greatestDay()) + (eclipse.u3Day() - eclipse.greatestDay());
    }

    public static double lunarEclipseC4Day(LunarEclipse eclipse) {
        return lunarEclipseNightCenter(eclipse.greatestDay()) + (eclipse.c4Day() - eclipse.greatestDay());
    }

    /**
     * Real astronomical day corresponding to a shifted night-window day, so
     * shadow geometry keeps the original contact timings while the whole event
     * is displayed at night.
     */
    public static double lunarEclipseGeometryDay(LunarEclipse eclipse, double nightDay) {
        return eclipse.greatestDay() + (nightDay - lunarEclipseNightCenter(eclipse.greatestDay()));
    }

    /** True while the shifted global totality window of a total lunar eclipse is active. */
    public static boolean isLunarTotalWindow(LunarEclipse eclipse, double day) {
        return eclipse.total()
                && day >= lunarEclipseU2Day(eclipse)
                && day <= lunarEclipseU3Day(eclipse);
    }

    private static double solvePhase(double nearDay, double targetFraction) {
        double t = nearDay;
        for (int i = 0; i < 10; i++) {
            double fraction = OrbitalModel.moonAt(t).phaseFraction();
            double diff = targetFraction - fraction;
            diff -= Math.rint(diff);
            t += diff * OrbitalModel.SYNODIC_MONTH_DAYS;
        }
        return t;
    }

    private static List<Long> fullMoonDays(long monthStart, long monthEnd) {
        List<Long> days = new ArrayList<>(2);
        double t = fullMoonInstant(monthStart + 0.5);
        if (Math.floor(t) < monthStart) {
            t = fullMoonInstant(t + OrbitalModel.SYNODIC_MONTH_DAYS);
        }
        while (Math.floor(t) < monthEnd) {
            days.add((long) Math.floor(t));
            t = fullMoonInstant(t + OrbitalModel.SYNODIC_MONTH_DAYS);
        }
        return days;
    }

    private static List<Long> newMoonDays(long monthStart, long monthEnd) {
        List<Long> days = new ArrayList<>(2);
        double t = newMoonInstant(monthStart + 0.5);
        if (Math.floor(t) < monthStart) {
            t = newMoonInstant(t + OrbitalModel.SYNODIC_MONTH_DAYS);
        }
        while (Math.floor(t) < monthEnd) {
            days.add((long) Math.floor(t));
            t = newMoonInstant(t + OrbitalModel.SYNODIC_MONTH_DAYS);
        }
        return days;
    }

    private static boolean indexAfterFirst(List<Long> days, long day) {
        for (int i = 1; i < days.size(); i++) {
            if (days.get(i) == day) {
                return true;
            }
        }
        return false;
    }

    private static double nearestFullMoonInstant(double target) {
        double best = fullMoonInstant(target);
        double bestDistance = Math.abs(best - target);
        for (int shift = -1; shift <= 1; shift += 2) {
            double candidate = fullMoonInstant(best + shift * OrbitalModel.SYNODIC_MONTH_DAYS);
            double distance = Math.abs(candidate - target);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }
}
