package github.yifei.heliolune.astronomy;

import java.util.ArrayList;
import java.util.List;

/**
 * The eight major annual meteor showers, expressed on the Heliolune fictional
 * calendar. Dates are the typical peak dates; the annual year is 365/366 days
 * in the fictional calendar, so windows are evaluated by month/day.
 */
public record MeteorShower(
        String id,
        String translationKey,
        int startMonth,
        int startDay,
        int peakMonth,
        int peakDay,
        int endMonth,
        int endDay,
        double zenithRatePerHour,
        double radiantRaHours,
        double radiantDecDeg,
        String parentBody
) {
    private static final int[] MONTH_DAYS = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};

    public static final List<MeteorShower> ALL = List.of(
            new MeteorShower("quadrantids", "heliolune.meteor_shower.quadrantids", 12, 28, 1, 4, 1, 12,
                    120.0, 15.3, 49.0, "2003 EH1"),
            new MeteorShower("lyrids", "heliolune.meteor_shower.lyrids", 4, 16, 4, 22, 4, 25,
                    18.0, 18.1, 34.0, "C/1861 G1 Thatcher"),
            new MeteorShower("eta-aquariids", "heliolune.meteor_shower.eta_aquariids", 4, 19, 5, 6, 5, 28,
                    50.0, 22.5, -1.0, "1P/Halley"),
            new MeteorShower("perseids", "heliolune.meteor_shower.perseids", 7, 17, 8, 13, 8, 24,
                    100.0, 3.1, 58.0, "109P/Swift-Tuttle"),
            new MeteorShower("orionids", "heliolune.meteor_shower.orionids", 10, 2, 10, 21, 11, 7,
                    20.0, 6.3, 16.0, "1P/Halley"),
            new MeteorShower("leonids", "heliolune.meteor_shower.leonids", 11, 6, 11, 17, 11, 30,
                    15.0, 10.2, 22.0, "55P/Tempel-Tuttle"),
            new MeteorShower("geminids", "heliolune.meteor_shower.geminids", 12, 4, 12, 14, 12, 20,
                    120.0, 7.5, 32.0, "3200 Phaethon"),
            new MeteorShower("ursids", "heliolune.meteor_shower.ursids", 12, 17, 12, 22, 12, 26,
                    10.0, 14.6, 75.0, "8P/Tuttle")
    );

    public boolean activeAt(FictionalCalendar.CalendarDate date) {
        int x = dayIndex(date.month(), date.day());
        int start = dayIndex(startMonth, startDay);
        int end = dayIndex(endMonth, endDay);
        if (start <= end) {
            return x >= start && x <= end;
        }
        return x >= start || x <= end;
    }

    /**
     * Gaussian-like activity around the peak, 0..1. Outside the active window
     * it is zero.
     */
    public double activityAt(FictionalCalendar.CalendarDate date) {
        if (!activeAt(date)) {
            return 0.0;
        }
        int x = dayIndex(date.month(), date.day());
        int peak = dayIndex(peakMonth, peakDay);
        int delta = Math.abs(x - peak);
        delta = Math.min(delta, 365 - delta);
        return Math.exp(-0.5 * (delta / 3.0) * (delta / 3.0));
    }

    public static List<MeteorShower> activeOn(FictionalCalendar.CalendarDate date) {
        List<MeteorShower> active = new ArrayList<>();
        for (MeteorShower shower : ALL) {
            if (shower.activeAt(date)) {
                active.add(shower);
            }
        }
        return active;
    }

    /** Sum of ZHR * activity, reduced by moon illumination. */
    public static double expectedRatePerHour(FictionalCalendar.CalendarDate date, double moonIllumination) {
        double sum = 0.0;
        for (MeteorShower shower : ALL) {
            sum += shower.zenithRatePerHour() * shower.activityAt(date);
        }
        double moonFactor = 1.0 - 0.75 * Math.max(0.0, Math.min(1.0, moonIllumination));
        return sum * moonFactor;
    }

    private static int dayIndex(int month, int day) {
        int result = 0;
        for (int m = 1; m < month; m++) {
            result += MONTH_DAYS[m - 1];
        }
        return result + day - 1;
    }
}
