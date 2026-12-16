package github.yifei.heliolune.astronomy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SolarEclipseTimelineTest {
    private static final double CENTER = 118.5;

    @Test
    void animationRunsOnceAcrossTheWholeVisualWindow() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        double start = SolarEclipseVisual.visualStart(CENTER);
        SolarEclipseTimeline.Frame first = timeline.update(start, CENTER);
        assertTrue(first.active());
        assertFalse(first.finished());
        assertEquals(-0.993333, first.phase(), 1.0e-4);

        SolarEclipseTimeline.Frame middle = timeline.update(CENTER, CENTER);
        assertTrue(middle.active());
        assertEquals(0.0, middle.phase(), 1.0e-9);

        solar(timeline);
        SolarEclipseTimeline.Frame end = timeline.update(
                CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS, CENTER);
        assertTrue(end.active());
        assertEquals(1.0, end.phase(), 1.0e-9);

        SolarEclipseTimeline.Frame after = timeline.update(
                CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005, CENTER);
        assertFalse(after.active());
        assertTrue(after.finished());
    }

    @Test
    void smallClockJitterDoesNotRewindOrRestartTheMoon() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        double start = SolarEclipseVisual.visualStart(CENTER);
        SolarEclipseTimeline.Frame began = timeline.update(start, CENTER);
        timeline.update(start + 0.005, CENTER);

        SolarEclipseTimeline.Frame jittered = timeline.update(start + 0.0018, CENTER);
        assertTrue(jittered.active());
        assertTrue(jittered.day() >= start + 0.005, "the visual day must not move backwards");
        assertTrue(jittered.phase() > began.phase());

        SolarEclipseTimeline.Frame resumed = timeline.update(start + 0.006, CENTER);
        assertTrue(resumed.day() > jittered.day());
        assertTrue(resumed.active());
    }

    @Test
    void backwardCorrectionBelowTheWindowStartDoesNotEndTheShow() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        double start = SolarEclipseVisual.visualStart(CENTER);
        timeline.update(start, CENTER);
        SolarEclipseTimeline.Frame corrected = timeline.update(
                CENTER - SolarEclipseVisual.VISUAL_WINDOW_DAYS - 0.02, CENTER);
        assertTrue(corrected.active());
        assertEquals(start, corrected.day(), 1.0e-9);
        assertTrue(corrected.phase() < -0.99);
    }

    @Test
    void serverCorrectionAfterTheEndDoesNotReplayTheEclipse() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        solar(timeline);
        timeline.update(CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005, CENTER);
        double finishedDay = CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005;

        // A lagging server can send back a clock in the middle of the window.
        SolarEclipseTimeline.Frame corrected = timeline.update(CENTER + 0.0025, CENTER);
        assertFalse(corrected.active(), "the finished eclipse must stay latched");
        assertTrue(corrected.finished());
        assertTrue(corrected.day() >= finishedDay, "the visual day must stay latched ahead");

        SolarEclipseTimeline.Frame later = timeline.update(CENTER + 0.02, CENTER);
        assertFalse(later.active());
        assertTrue(later.finished());
    }

    @Test
    void repeatedJitterDoesNotRatchetTheVisualClockForward() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        double start = SolarEclipseVisual.visualStart(CENTER);
        timeline.update(start, CENTER);
        for (int i = 0; i < 100; i++) {
            timeline.update(start + 0.005, CENTER);
            SolarEclipseTimeline.Frame back = timeline.update(start + 0.002, CENTER);
            assertEquals(start + 0.005, back.day(), 1.0e-9);
        }
        SolarEclipseTimeline.Frame frame = timeline.update(start + 0.005, CENTER);
        assertTrue(frame.active());
        assertEquals(start + 0.005, frame.day(), 1.0e-9);
    }

    @Test
    void pauseCorrectionFromMidEclipseBackToTheOpeningDoesNotReplay() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        double start = SolarEclipseVisual.visualStart(CENTER);
        timeline.update(start, CENTER);
        double progressed = CENTER - 0.005;
        timeline.update(progressed, CENTER);

        // The client predicted half-way through ingress while the server
        // stalled; when the stall clears the clock is corrected back to the
        // opening phase (a backwards jump larger than a frame of jitter).
        SolarEclipseTimeline.Frame corrected = timeline.update(start + 0.0001, CENTER);
        assertTrue(corrected.active());
        assertEquals(progressed, corrected.day(), 1.0e-9,
                "the coronal animation must keep its progress, not restart");
        assertTrue(corrected.phase() > -0.18);

        SolarEclipseTimeline.Frame resumed = timeline.update(progressed + 0.001, CENTER);
        assertTrue(resumed.active());
        assertTrue(resumed.day() > corrected.day());
        assertTrue(resumed.phase() > corrected.phase());
    }

    @Test
    void backwardCorrectionIntoTheOpeningPhaseDoesNotRestartTheShow() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        solar(timeline);
        timeline.update(CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005, CENTER);
        double finishedDay = CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005;

        // A pause/stall correction can land near the start of the window.
        // Only a new eclipse center may replay the show.
        SolarEclipseTimeline.Frame corrected = timeline.update(
                SolarEclipseVisual.visualStart(CENTER), CENTER);
        assertFalse(corrected.active());
        assertTrue(corrected.finished());
        assertEquals(finishedDay, corrected.day(), 1.0e-9);
    }

    @Test
    void onlyANewEclipseCenterStartsAFreshShow() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        solar(timeline);
        timeline.update(CENTER + SolarEclipseVisual.VISUAL_WINDOW_DAYS + 0.0005, CENTER);

        // A gap day must not clear the latch.
        SolarEclipseTimeline.Frame gap = timeline.update(119.25, Double.NaN);
        assertFalse(gap.active());
        SolarEclipseTimeline.Frame back = timeline.update(CENTER + 0.0025, CENTER);
        assertFalse(back.active(), "returning to the same eclipse day must not replay it");
        assertTrue(back.finished());

        // The next eclipse (a different center) starts a fresh animation.
        double nextCenter = 619.5;
        SolarEclipseTimeline.Frame next = timeline.update(
                SolarEclipseVisual.visualStart(nextCenter), nextCenter);
        assertTrue(next.active());
        assertFalse(next.finished());
        assertEquals(-0.993333, next.phase(), 1.0e-4);
    }

    @Test
    void forwardJumpWithinTheSameEclipseJumpsForwardAndLatchesTheEnd() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        solar(timeline);
        SolarEclipseTimeline.Frame jumped = timeline.update(CENTER + 0.4, CENTER);
        assertFalse(jumped.active());
        assertTrue(jumped.finished());
        assertEquals(CENTER + 0.4, jumped.day(), 1.0e-9);
    }

    @Test
    void daysWithoutAnEclipseAlwaysReportInactive() {
        SolarEclipseTimeline timeline = new SolarEclipseTimeline();
        SolarEclipseTimeline.Frame frame = timeline.update(100.25, Double.NaN);
        assertFalse(frame.active());
        assertFalse(frame.finished());
        assertEquals(100.25, frame.day(), 1.0e-9);
        assertTrue(Double.isNaN(frame.phase()));
    }

    private static void solar(SolarEclipseTimeline timeline) {
        timeline.update(SolarEclipseVisual.visualStart(CENTER), CENTER);
        timeline.update(CENTER, CENTER);
    }
}
