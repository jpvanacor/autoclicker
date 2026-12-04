package io.github.jpvanacor.autoclicker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class PlanTest {
    @Test
    public void tapsUseTheTapLengthAndHoldsTheirOwn() {
        Setup s = new Setup();
        Setup.Target tap = new Setup.Target(0, 0);
        Setup.Target hold = new Setup.Target(0, 0);
        hold.holdMs = 2_000;
        assertEquals(s.tapMs, Plan.pressMs(tap, s));
        assertEquals(2_000, Plan.pressMs(hold, s));
    }

    @Test
    public void waitsAreTheMainOneUnlessTheTargetHasItsOwn() {
        Setup s = new Setup();
        Setup.Target t = new Setup.Target(0, 0);
        assertEquals(s.waitMs, Plan.waitMs(t, s));
        t.waitMs = 0;
        assertEquals(0, Plan.waitMs(t, s));
        t.waitMs = 3_000;
        assertEquals(3_000, Plan.waitMs(t, s));
    }

    @Test
    public void randomVariationStaysWithinTwentyPercent() {
        assertEquals(100, Plan.vary(100, false, 1, 0, Long.MAX_VALUE));
        assertEquals(120, Plan.vary(100, true, 1, 0, Long.MAX_VALUE));
        assertEquals(80, Plan.vary(100, true, -1, 0, Long.MAX_VALUE));
        Random r = new Random(7);
        for (int i = 0; i < 10_000; i++) {
            long v = Plan.vary(1_000, true, r.nextDouble() * 2 - 1, 0, Long.MAX_VALUE);
            assertTrue(v >= 800 && v <= 1_200);
        }
        // Never shorter than the floor, never longer than Android's longest touch.
        assertEquals(1, Plan.vary(1, true, -1, 1, 60_000));
        assertEquals(60_000, Plan.vary(60_000, true, 1, 1, 60_000));
    }

    @Test
    public void spreadStaysInsideItsDisc() {
        Random r = new Random(3);
        double farthest = 0;
        for (int i = 0; i < 10_000; i++) {
            float[] p = Plan.spread(500, 800, 15, r.nextDouble(), r.nextDouble());
            double d = Math.hypot(p[0] - 500, p[1] - 800);
            assertTrue(d <= 15.0001);
            farthest = Math.max(farthest, d);
        }
        assertTrue("it does spread", farthest > 12);
        float[] centre = Plan.spread(500, 800, 15, 0, 0.5);
        assertEquals(500, centre[0], 0.0001);
        assertEquals(800, centre[1], 0.0001);
    }

    @Test
    public void stopsAfterRoundsOrTime() {
        Setup s = new Setup();
        assertNull(Plan.stopReason(s, 1_000_000, Long.MAX_VALUE / 2));

        s.stopMode = Setup.STOP_ROUNDS;
        s.stopRounds = 20;
        assertNull(Plan.stopReason(s, 19, 0));
        assertEquals("Done: 20 rounds", Plan.stopReason(s, 20, 0));

        s.stopMode = Setup.STOP_MINUTES;
        s.stopMinutes = 10;
        assertNull(Plan.stopReason(s, 1_000, 10 * 60_000L - 1));
        assertEquals("Done: 10 min", Plan.stopReason(s, 0, 10 * 60_000L));
    }

    @Test
    public void ratesCountEveryTargetsTouchAndWait() {
        Setup s = new Setup();
        s.tapMs = 40;
        s.waitMs = 60;
        assertEquals(10.0, Plan.perSecond(s), 0.0001);
        s.targets.add(new Setup.Target(0, 0));
        Setup.Target hold = new Setup.Target(0, 0);
        hold.holdMs = 1_000;
        hold.waitMs = 900;
        s.targets.add(hold);
        // One round: 40 + 60 + 1000 + 900 = 2000 ms for 2 touches.
        assertEquals(1.0, Plan.perSecond(s), 0.0001);
    }
}
