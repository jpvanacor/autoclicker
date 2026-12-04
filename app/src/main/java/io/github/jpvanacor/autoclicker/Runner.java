package io.github.jpvanacor.autoclicker;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.PointF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Random;

/**
 * The loop of a run: touch target 1, wait, touch target 2, wait... round after round, until it is stopped or done.
 * One touch at a time: the next is only sent once Android says the last one ended.
 */
final class Runner {
    private final ClickService service;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private Setup setup;
    private boolean running;
    /** Each run gets a new number, so a late answer from Android about an old run is ignored. */
    private int generation;
    private int index;
    private long rounds;
    private long taps;
    private long startedAt;

    Runner(ClickService service) {
        this.service = service;
    }

    boolean isRunning() {
        return running;
    }

    void start(Setup live) {
        if (running || live.targets.isEmpty()) {
            return;
        }
        setup = live.copy();
        running = true;
        final int gen = ++generation;
        index = 0;
        rounds = 0;
        taps = 0;
        startedAt = SystemClock.uptimeMillis();
        if (setup.stopMode == Setup.STOP_MINUTES) {
            // Also stops in the middle of a long wait.
            handler.postDelayed(() -> {
                if (running && gen == generation) {
                    stop("Done: " + Durations.minutes(setup.stopMinutes));
                }
            }, setup.stopMinutes * 60_000L);
        }
        next(gen);
    }

    /** Ends the run. A touch already sent ends by itself (a touch of yours on the screen ends it at once). */
    void stop(String reason) {
        if (!running) {
            return;
        }
        running = false;
        generation++;
        handler.removeCallbacksAndMessages(null);
        service.runEnded(reason, taps);
    }

    private void next(int gen) {
        if (!running || gen != generation) {
            return;
        }
        String done = Plan.stopReason(setup, rounds, SystemClock.uptimeMillis() - startedAt);
        if (done != null) {
            stop(done);
            return;
        }
        final int at = index;
        Setup.Target t = setup.targets.get(at);
        PointF p = service.tapPoint(at);
        float x = p.x;
        float y = p.y;
        if (setup.random) {
            float[] q = Plan.spread(x, y, service.spreadPx(), random.nextDouble(), random.nextDouble());
            Point s = service.screen();
            x = Plan.clamp(q[0], 0, s.x - 1);
            y = Plan.clamp(q[1], 0, s.y - 1);
        }
        long press = Plan.vary(Plan.pressMs(t, setup), setup.random, u(), 1, GestureDescription.getMaxGestureDuration());
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, press))
                .build();
        boolean sent = service.dispatchGesture(g, new AccessibilityService.GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription d) {
                after(gen, at, true);
            }

            @Override
            public void onCancelled(GestureDescription d) {
                after(gen, at, false);
            }
        }, handler);
        if (!sent) {
            stop("Stopped: Android did not take the tap");
            return;
        }
        service.tapStarted(at, x, y, press);
    }

    private void after(int gen, int at, boolean completed) {
        if (!running || gen != generation) {
            return;
        }
        taps++;
        service.tapEnded(at, completed, taps);
        Setup.Target t = setup.targets.get(at);
        index++;
        if (index >= setup.targets.size()) {
            index = 0;
            rounds++;
        }
        long wait = Plan.vary(Plan.waitMs(t, setup), setup.random, u(), 0, Long.MAX_VALUE);
        handler.postDelayed(() -> next(gen), wait);
    }

    /** Uniform in [-1, 1]. */
    private double u() {
        return random.nextDouble() * 2 - 1;
    }
}
