package io.github.jpvanacor.autoclicker;

import java.util.Locale;

/** The values each slider offers, and how times and counts are written. Plain Java, so the tests run on a computer. */
final class Durations {
    /** Wait after each touch: from 10 ms to 10 minutes. */
    static final int[] WAIT_MS = {
            10, 20, 30, 40, 50, 60, 80, 100, 120, 150, 200, 250, 300, 400, 500, 600, 750,
            1_000, 1_250, 1_500, 2_000, 2_500, 3_000, 4_000, 5_000, 7_500, 10_000, 15_000, 20_000, 30_000, 45_000,
            60_000, 90_000, 120_000, 180_000, 300_000, 600_000};
    /** How long a quick tap keeps the finger down. */
    static final int[] TAP_MS = {10, 20, 30, 40, 50, 60, 80, 100, 150, 200, 300, 500};
    /** How long a hold keeps the finger down: up to 60 s, the longest touch Android lets an app make. */
    static final int[] HOLD_MS = {
            200, 300, 400, 500, 750, 1_000, 1_500, 2_000, 2_500, 3_000, 4_000, 5_000, 7_500, 10_000, 15_000,
            20_000, 30_000, 45_000, 60_000};
    static final int[] ROUNDS = {
            1, 2, 3, 4, 5, 10, 15, 20, 25, 30, 40, 50, 75, 100, 150, 200, 300, 500, 750, 1_000, 2_000, 5_000, 10_000};
    static final int[] MINUTES = {1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720, 1_440};
    /** The longest hold, in milliseconds. */
    static final int LONGEST_HOLD_MS = 60_000;

    private Durations() {
    }

    /** The index of the step closest to the value; the lower one when two are as close. */
    static int nearest(int[] steps, int value) {
        int best = 0;
        for (int i = 1; i < steps.length; i++) {
            if (Math.abs((long) steps[i] - value) < Math.abs((long) steps[best] - value)) {
                best = i;
            }
        }
        return best;
    }

    /** "40 ms", "1.5 s", "2 min", "1 min 30 s". */
    static String ms(long ms) {
        if (ms < 1_000) {
            return ms + " ms";
        }
        if (ms < 60_000) {
            return decimal(ms / 1000.0) + " s";
        }
        long seconds = Math.round(ms / 1000.0);
        long min = seconds / 60;
        long sec = seconds % 60;
        return sec == 0 ? min + " min" : min + " min " + sec + " s";
    }

    /** "45 min", "1 h", "1 h 30 min". */
    static String minutes(int minutes) {
        if (minutes < 60) {
            return minutes + " min";
        }
        int h = minutes / 60;
        int m = minutes % 60;
        return m == 0 ? h + " h" : h + " h " + m + " min";
    }

    /** "1 round", "20 rounds". */
    static String rounds(long n) {
        return n == 1 ? "1 round" : n + " rounds";
    }

    /** "1 tap", "250 taps". */
    static String taps(long n) {
        return n == 1 ? "1 tap" : n + " taps";
    }

    /** "About 7 taps per second", "About 1 tap every 2.5 s". */
    static String rate(double perSecond) {
        if (perSecond <= 0) {
            return "";
        }
        if (perSecond >= 1.5) {
            return "About " + Math.round(perSecond) + " taps per second";
        }
        if (perSecond >= 0.95) {
            return "About 1 tap per second";
        }
        return "About 1 tap every " + ms(Math.round(1000 / perSecond));
    }

    private static String decimal(double v) {
        String s = String.format(Locale.US, "%.2f", v);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }
}
