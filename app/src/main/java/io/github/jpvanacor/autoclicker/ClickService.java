package io.github.jpvanacor.autoclicker;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.graphics.Point;
import android.graphics.PointF;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

import java.util.Locale;

/**
 * The Accessibility service: while it is on, the floating bar is on the screen and the taps can be sent.
 * It never reads what is on the screen. It only hears which app comes to the front, to stop when you switch apps.
 */
public final class ClickService extends AccessibilityService {
    static final String TAG = "Autoclicker";
    private static ClickService current;

    private Setup setup;
    private Overlay overlay;
    private Runner runner;
    /** The app in front, as last seen. */
    private String front;
    /** The app that was in front when the run started. */
    private String runApp;
    private int orientation;
    private boolean receiverOn;
    private boolean debug;

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            stopRun("Stopped: the screen turned off");
        }
    };

    /** The service while it is on, or null. */
    static ClickService current() {
        return current;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        current = this;
        debug = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        setup = Store.load(this);
        runner = new Runner(this);
        overlay = new Overlay(this, setup);
        overlay.show();
        orientation = getResources().getConfiguration().orientation;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOff, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenOff, f);
        }
        receiverOn = true;
        Log.i(TAG, "connected targets=" + setup.targets.size());
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || e.getPackageName() == null) {
            return;
        }
        String pkg = e.getPackageName().toString();
        if (!isApp(pkg, e.getClassName())) {
            return;
        }
        front = pkg;
        if (runner != null && runner.isRunning() && setup.pauseOnLeave && runApp != null && !runApp.equals(pkg)) {
            stopRun("Stopped: another app came to the front");
        }
    }

    /** Whether that window is an app in front, not the keyboard, the status bar or this floating bar. */
    private boolean isApp(String pkg, CharSequence className) {
        if (pkg.equals(getPackageName())) {
            return className != null && className.toString().endsWith("Activity");
        }
        if (pkg.equals("com.android.systemui")) {
            return false;
        }
        String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return ime == null || !ime.startsWith(pkg + "/");
    }

    @Override
    public void onInterrupt() {
        // Nothing is spoken or shown that could be interrupted.
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (c.orientation != orientation) {
            orientation = c.orientation;
            stopRun("Stopped: the screen turned round");
            if (overlay != null) {
                overlay.fitScreen();
            }
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        shutDown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        shutDown();
        super.onDestroy();
    }

    private void shutDown() {
        if (runner != null && runner.isRunning()) {
            runner.stop(null);
        }
        if (overlay != null) {
            overlay.remove();
            overlay = null;
        }
        if (receiverOn) {
            try {
                unregisterReceiver(screenOff);
            } catch (IllegalArgumentException ignored) {
                // Already gone.
            }
            receiverOn = false;
        }
        if (current == this) {
            current = null;
            Log.i(TAG, "off");
        }
    }

    // From the floating bar

    void startRun() {
        if (runner == null || runner.isRunning() || overlay == null) {
            return;
        }
        if (setup.targets.isEmpty()) {
            Ui.toast(this, "Add a target first: tap +.");
            return;
        }
        int under = overlay.targetUnderBar();
        if (under >= 0) {
            Ui.toast(this, "Target " + (under + 1) + " is under the bar: move one of them.");
            return;
        }
        runApp = front;
        overlay.setRunning(true);
        Log.i(TAG, "start app=" + runApp + " targets=" + setup.targets.size());
        runner.start(setup);
    }

    void stopRun(String reason) {
        if (runner != null && runner.isRunning()) {
            runner.stop(reason);
        }
    }

    /** Turns the Accessibility switch off: the bar goes away, and banking apps stop seeing the service. */
    void turnOff() {
        Log.i(TAG, "turning off");
        stopRun(null);
        shutDown();
        disableSelf();
    }

    void save() {
        Store.save(this, setup);
    }

    /** A target's circle caught a touch during a run. */
    void targetCaughtTouch() {
        if (runner != null) {
            runner.caught();
        }
    }

    void log(String s) {
        Log.i(TAG, s);
    }

    // From the runner

    PointF tapPoint(int i) {
        return overlay != null ? overlay.tapPoint(i) : new PointF(setup.targets.get(i).x, setup.targets.get(i).y);
    }

    Point screen() {
        return overlay != null ? overlay.screen() : new Point(Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    float spreadPx() {
        return Plan.SPREAD_DP * getResources().getDisplayMetrics().density;
    }

    void tapStarted(int i, float x, float y, long pressMs) {
        if (overlay != null) {
            overlay.tapStarted(i);
        }
        if (debug) {
            Log.i(TAG, String.format(Locale.US, "tap i=%d x=%.1f y=%.1f press=%d", i, x, y, pressMs));
        }
    }

    void tapEnded(int i, boolean completed, long taps) {
        if (overlay != null) {
            overlay.tapEnded(i, taps);
        }
        if (debug && !completed) {
            Log.i(TAG, "cancelled i=" + i);
        }
    }

    void runEnded(String reason, long taps) {
        if (overlay != null) {
            overlay.setRunning(false);
        }
        runApp = null;
        Log.i(TAG, "stop reason=" + reason + " taps=" + taps);
        if (reason != null) {
            Ui.toast(this, reason + " (" + Durations.taps(taps) + ").");
        }
    }

    // For the emulator test (TestHook, in debug builds only)

    Setup setup() {
        return setup;
    }

    Overlay overlay() {
        return overlay;
    }

    void replaceSetup(Setup s) {
        stopRun(null);
        setup.copyFrom(s);
        save();
        if (overlay != null) {
            overlay.rebuildTargets();
        }
        Log.i(TAG, "setup targets=" + setup.targets.size());
    }
}
