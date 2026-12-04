package io.github.jpvanacor.autoclicker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DurationsTest {
    @Test
    public void writesTimes() {
        assertEquals("40 ms", Durations.ms(40));
        assertEquals("1 s", Durations.ms(1_000));
        assertEquals("1.5 s", Durations.ms(1_500));
        assertEquals("1.25 s", Durations.ms(1_250));
        assertEquals("7.5 s", Durations.ms(7_500));
        assertEquals("1 min", Durations.ms(60_000));
        assertEquals("1 min 30 s", Durations.ms(90_000));
        assertEquals("10 min", Durations.ms(600_000));
    }

    @Test
    public void writesMinutesRoundsAndTaps() {
        assertEquals("45 min", Durations.minutes(45));
        assertEquals("1 h", Durations.minutes(60));
        assertEquals("1 h 30 min", Durations.minutes(90));
        assertEquals("24 h", Durations.minutes(1_440));
        assertEquals("1 round", Durations.rounds(1));
        assertEquals("20 rounds", Durations.rounds(20));
        assertEquals("1 tap", Durations.taps(1));
        assertEquals("250 taps", Durations.taps(250));
    }

    @Test
    public void writesRates() {
        assertEquals("About 7 taps per second", Durations.rate(1000.0 / 140));
        assertEquals("About 1 tap per second", Durations.rate(1.0));
        assertEquals("About 1 tap every 2.5 s", Durations.rate(0.4));
        assertEquals("", Durations.rate(0));
    }

    @Test
    public void findsTheNearestStep() {
        assertEquals(0, Durations.nearest(Durations.WAIT_MS, 1));
        assertEquals(7, Durations.nearest(Durations.WAIT_MS, 100));
        assertEquals(Durations.WAIT_MS.length - 1, Durations.nearest(Durations.WAIT_MS, Integer.MAX_VALUE));
        assertEquals(1_000, Durations.HOLD_MS[Durations.nearest(Durations.HOLD_MS, 990)]);
    }

    @Test
    public void stepsGoUpAndHoldsFitAndroidsLimit() {
        for (int[] steps : new int[][] {Durations.WAIT_MS, Durations.TAP_MS, Durations.HOLD_MS, Durations.ROUNDS,
                Durations.MINUTES}) {
            for (int i = 1; i < steps.length; i++) {
                assertTrue("steps go up", steps[i] > steps[i - 1]);
            }
        }
        assertEquals(Durations.LONGEST_HOLD_MS, Durations.HOLD_MS[Durations.HOLD_MS.length - 1]);
        // The default settings are steps of their sliders.
        Setup s = new Setup();
        assertEquals(s.waitMs, Durations.WAIT_MS[Durations.nearest(Durations.WAIT_MS, s.waitMs)]);
        assertEquals(s.tapMs, Durations.TAP_MS[Durations.nearest(Durations.TAP_MS, s.tapMs)]);
        assertEquals(s.stopRounds, Durations.ROUNDS[Durations.nearest(Durations.ROUNDS, s.stopRounds)]);
        assertEquals(s.stopMinutes, Durations.MINUTES[Durations.nearest(Durations.MINUTES, s.stopMinutes)]);
    }
}
