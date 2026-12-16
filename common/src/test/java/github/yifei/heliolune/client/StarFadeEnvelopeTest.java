package github.yifei.heliolune.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarFadeEnvelopeTest {
    @Test
    void starsRiseGraduallyInsteadOfPoppingOn() {
        StarFadeEnvelope envelope = new StarFadeEnvelope();
        float first = envelope.update(0.0F, 1.0, 1.0F, 0.05);
        assertTrue(first > 0.0F && first < 0.05F, "first frame must be only a tiny step: " + first);

        float oneSecond = first;
        for (int i = 0; i < 20; i++) {
            oneSecond = envelope.update(0.0F, 1.0, 1.0F, 0.05);
        }
        assertTrue(oneSecond > 0.2F && oneSecond < 0.6F, "after one second the fade is mid-way: " + oneSecond);

        float later = oneSecond;
        for (int i = 0; i < 160; i++) {
            later = envelope.update(0.0F, 1.0, 1.0F, 0.05);
        }
        assertTrue(later > 0.85F && later <= 1.0F, "after nine seconds the stars are bright: " + later);
        assertTrue(later >= oneSecond);
    }

    @Test
    void starsFadeOutSlowlyAfterTheEclipseAndNeverDimVanillaStars() {
        StarFadeEnvelope envelope = new StarFadeEnvelope();
        float bright = 0.0F;
        for (int i = 0; i < 240; i++) {
            bright = envelope.update(0.0F, 1.0, 1.0F, 0.05);
        }
        assertTrue(bright > 0.9F);

        float halfSecond = envelope.update(0.0F, 0.0, 1.0F, 0.05);
        for (int i = 1; i < 10; i++) {
            halfSecond = envelope.update(0.0F, 0.0, 1.0F, 0.05);
        }
        assertTrue(halfSecond > 0.7F, "stars must not vanish instantly: " + halfSecond);

        float longAfter = halfSecond;
        for (int i = 0; i < 600; i++) {
            longAfter = envelope.update(0.0F, 0.0, 1.0F, 0.05);
        }
        assertEquals(0.0F, longAfter, 1.0e-3F);

        // At partial coverage there is no sudden jump either.
        StarFadeEnvelope partial = new StarFadeEnvelope();
        float beforeThreshold = partial.update(0.0F, 0.45, 1.0F, 0.05);
        assertEquals(0.0F, beforeThreshold, 1.0e-9F);
        // Vanilla night stars always win if they are brighter.
        assertEquals(0.85F, partial.update(0.85F, 0.0, 1.0F, 0.05), 1.0e-6F);
    }
}
