package io.github.jpvanacor.autoclicker;

import java.util.ArrayList;
import java.util.List;

/** What the autoclicker does: the targets, in their tapping order, and the settings of a run. */
final class Setup {
    static final int STOP_NEVER = 0;
    static final int STOP_ROUNDS = 1;
    static final int STOP_MINUTES = 2;
    /** More targets than this would not fit on a phone screen anyway. */
    static final int MAX_TARGETS = 30;

    /** Wait after each touch, in milliseconds, unless a target has its own. */
    int waitMs = 100;
    /** How long a quick tap keeps the finger down. */
    int tapMs = 40;
    /** Up to 20% off each time, and each tap a few pixels around the centre of its target. */
    boolean random = true;
    /** Stop when another app comes to the front. */
    boolean pauseOnLeave = true;
    int stopMode = STOP_NEVER;
    int stopRounds = 100;
    int stopMinutes = 10;
    final List<Target> targets = new ArrayList<>();

    /** One place to touch. */
    static final class Target {
        /** The centre of the target on the screen, in pixels. */
        int x;
        int y;
        /** 0: a quick tap, as long as the tap length. More: a hold of that many milliseconds. */
        int holdMs;
        /** -1: the main wait after it. 0 or more: its own wait, in milliseconds. */
        int waitMs = -1;

        Target(int x, int y) {
            this.x = x;
            this.y = y;
        }

        Target copy() {
            Target t = new Target(x, y);
            t.holdMs = holdMs;
            t.waitMs = waitMs;
            return t;
        }

        boolean isHold() {
            return holdMs > 0;
        }

        boolean hasOwnWait() {
            return waitMs >= 0;
        }
    }

    Setup copy() {
        Setup s = new Setup();
        s.copyFrom(this);
        return s;
    }

    void copyFrom(Setup o) {
        waitMs = o.waitMs;
        tapMs = o.tapMs;
        random = o.random;
        pauseOnLeave = o.pauseOnLeave;
        stopMode = o.stopMode;
        stopRounds = o.stopRounds;
        stopMinutes = o.stopMinutes;
        targets.clear();
        for (Target t : o.targets) {
            targets.add(t.copy());
        }
    }

    /** "x,y,hold,wait;..." : how the targets are kept in storage. */
    String encodeTargets() {
        StringBuilder b = new StringBuilder();
        for (Target t : targets) {
            if (b.length() > 0) {
                b.append(';');
            }
            b.append(t.x).append(',').append(t.y).append(',').append(t.holdMs).append(',').append(t.waitMs);
        }
        return b.toString();
    }

    /** Reads what encodeTargets wrote. A damaged entry is skipped, not fatal. */
    static List<Target> decodeTargets(String s) {
        List<Target> out = new ArrayList<>();
        if (s == null || s.trim().isEmpty()) {
            return out;
        }
        for (String part : s.split(";")) {
            String[] f = part.split(",");
            if (f.length < 2 || out.size() >= MAX_TARGETS) {
                continue;
            }
            try {
                Target t = new Target(Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim()));
                if (f.length > 2) {
                    t.holdMs = Math.max(0, Math.min(Durations.LONGEST_HOLD_MS, Integer.parseInt(f[2].trim())));
                }
                if (f.length > 3) {
                    t.waitMs = Math.max(-1, Integer.parseInt(f[3].trim()));
                }
                out.add(t);
            } catch (NumberFormatException ignored) {
                // A damaged entry: skip it.
            }
        }
        return out;
    }
}
