package github.yifei.heliolune.astronomy;

/**
 * The purely fictional Heliolune calendar.
 *
 * <p>Day 0 is 3000-01-01. Every save and every calculation starts from that
 * epoch; no real-world date is ever consulted or displayed.</p>
 */
public final class FictionalCalendar {
    public static final long EPOCH_YEAR = 3000L;
    public static final int MONTHS_PER_YEAR = 12;
    public static final long TICKS_PER_DAY = 24000L;
    /** Minecraft tick 0 is 06:00, so a calendar midnight is at tick 18000 (mod 24000). */
    public static final long MIDNIGHT_OFFSET_TICKS = 6000L;

    private static final int[] MONTH_LENGTHS = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    private static final int[] MONTH_STARTS = new int[13];

    static {
        for (int i = 0; i < MONTH_LENGTHS.length; i++) {
            MONTH_STARTS[i + 1] = MONTH_STARTS[i] + MONTH_LENGTHS[i];
        }
    }

    private FictionalCalendar() {
    }

    public enum LeapRule {
        /** Every year divisible by 4 is a leap year; 3000 is a leap year. */
        EVERY_4_YEARS,
        /** Fixed 365-day years. */
        NONE;

        public boolean isLeap(long year) {
            return this == EVERY_4_YEARS && Math.floorMod(year, 4L) == 0L;
        }
    }

    public record CalendarDate(long year, int month, int day) {
        public CalendarDate {
            if (month < 1 || month > 12) {
                throw new IllegalArgumentException("month out of range: " + month);
            }
            if (day < 1 || day > 31) {
                throw new IllegalArgumentException("day out of range: " + day);
            }
        }
    }

    /** A calendar date plus the fraction of the day (0 = midnight, 0.5 = noon). */
    public record CalendarMoment(CalendarDate date, double dayFraction) {
    }

    public static boolean isLeapYear(long year) {
        return isLeapYear(year, LeapRule.EVERY_4_YEARS);
    }

    public static boolean isLeapYear(long year, LeapRule rule) {
        return rule.isLeap(year);
    }

    public static int daysInMonth(long year, int month) {
        return daysInMonth(year, month, LeapRule.EVERY_4_YEARS);
    }

    public static int daysInMonth(long year, int month, LeapRule rule) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("month out of range: " + month);
        }
        int base = MONTH_LENGTHS[month - 1];
        return month == 2 && isLeapYear(year, rule) ? base + 1 : base;
    }

    public static int daysInYear(long year) {
        return daysInYear(year, LeapRule.EVERY_4_YEARS);
    }

    public static int daysInYear(long year, LeapRule rule) {
        return 365 + (isLeapYear(year, rule) ? 1 : 0);
    }

    /** Number of days from day 0 (3000-01-01) to the first day of {@code year}. */
    public static long daysBeforeYear(long year, LeapRule rule) {
        long yearDelta = year - EPOCH_YEAR;
        if (rule == LeapRule.NONE) {
            return 365L * yearDelta;
        }
        return 365L * yearDelta
                + Math.floorDiv(year - 1L, 4L)
                - Math.floorDiv(EPOCH_YEAR - 1L, 4L);
    }

    public static long daysBeforeYear(long year) {
        return daysBeforeYear(year, LeapRule.EVERY_4_YEARS);
    }

    public static long toDayNumber(CalendarDate date) {
        return toDayNumber(date, LeapRule.EVERY_4_YEARS);
    }

    public static long toDayNumber(CalendarDate date, LeapRule rule) {
        if (date.day() > daysInMonth(date.year(), date.month(), rule)) {
            throw new IllegalArgumentException("day " + date.day() + " does not exist in "
                    + date.year() + "-" + date.month());
        }
        long dayOfYear = MONTH_STARTS[date.month() - 1] + (date.day() - 1L);
        if (date.month() > 2 && isLeapYear(date.year(), rule)) {
            dayOfYear++;
        }
        return daysBeforeYear(date.year(), rule) + dayOfYear;
    }

    public static CalendarDate fromDayNumber(long dayNumber) {
        return fromDayNumber(dayNumber, LeapRule.EVERY_4_YEARS);
    }

    public static CalendarDate fromDayNumber(long dayNumber, LeapRule rule) {
        long year = EPOCH_YEAR + Math.floorDiv(dayNumber, 365L);
        while (dayNumber < daysBeforeYear(year, rule)) {
            year--;
        }
        while (dayNumber >= daysBeforeYear(year + 1L, rule)) {
            year++;
        }
        long dayOfYear = dayNumber - daysBeforeYear(year, rule);
        int month = 1;
        while (month < 12 && dayOfYear >= daysInMonth(year, month, rule)) {
            dayOfYear -= daysInMonth(year, month, rule);
            month++;
        }
        return new CalendarDate(year, month, (int) dayOfYear + 1);
    }

    /**
     * Converts the overworld clock time (ticks) to a calendar moment.
     * Minecraft tick 0 is 06:00; calendar midnight falls at tick 18000 (mod 24000).
     */
    public static CalendarMoment momentFromGameTime(long clockTicks) {
        long shifted = clockTicks + MIDNIGHT_OFFSET_TICKS;
        long dayNumber = Math.floorDiv(shifted, TICKS_PER_DAY);
        long ticksIntoDay = Math.floorMod(shifted, TICKS_PER_DAY);
        return new CalendarMoment(fromDayNumber(dayNumber), ticksIntoDay / (double) TICKS_PER_DAY);
    }

    public static String format(CalendarDate date) {
        return date.year() + "-" + String.format(java.util.Locale.ROOT, "%02d-%02d", date.month(), date.day());
    }

    public static String formatDayNumber(long dayNumber) {
        return format(fromDayNumber(dayNumber));
    }
}
