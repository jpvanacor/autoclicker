package io.github.jpvanacor.autoclicker;

/** The rules of a run, apart from Android: how long each touch lasts, how long to wait, when to stop. */
final class Plan {
    /** Random variation changes each time by up to this much, either way. */
    static final double TIME_VARIATION = 0.2;
    /** Random variation puts each tap within this many dp of the centre of its target. */
    static final float SPREAD_DP = 6f;

    private Plan() {
    }

    /** How long the finger stays down on this target. */
    static long pressMs(Setup.Target t, Setup s) {
        return t.isHold() ? t.holdMs : s.tapMs;
    }

    /** How long to wait after this target, before the next touch. */
    static long waitMs(Setup.Target t, Setup s) {
        return t.hasOwnWait() ? t.waitMs : s.waitMs;
    }

    /**
     * The time with random variation when it is on: u is uniform in [-1, 1] and moves the time by up to 20% either
     * way. The result is kept within [min, max].
     */
    static long vary(long ms, boolean random, double u, long min, long max) {
        double v = random ? ms * (1 + TIME_VARIATION * u) : ms;
        long r = Math.round(v);
        return Math.max(min, Math.min(max, r));
    }

    /** A point spread evenly over a disc of that radius around (x, y). u1 and u2 are uniform in [0, 1). */
    static float[] spread(float x, float y, float radius, double u1, double u2) {
        double r = radius * Math.sqrt(u1);
        double a = 2 * Math.PI * u2;
        return new float[] {(float) (x + r * Math.cos(a)), (float) (y + r * Math.sin(a))};
    }

    /** Why the run ends before its next touch, or null to go on. */
    static String stopReason(Setup s, long roundsDone, long elapsedMs) {
        if (s.stopMode == Setup.STOP_ROUNDS && roundsDone >= s.stopRounds) {
            return "Done: " + Durations.rounds(s.stopRounds);
        }
        if (s.stopMode == Setup.STOP_MINUTES && elapsedMs >= s.stopMinutes * 60_000L) {
            return "Done: " + Durations.minutes(s.stopMinutes);
        }
        return null;
    }

    /** Touches per second over one round, before random variation and the phone's own delay on each touch. */
    static double perSecond(Setup s) {
        if (s.targets.isEmpty()) {
            return 1000.0 / Math.max(1, s.tapMs + s.waitMs);
        }
        long total = 0;
        for (Setup.Target t : s.targets) {
            total += pressMs(t, s) + waitMs(t, s);
        }
        return 1000.0 * s.targets.size() / Math.max(1, total);
    }

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
