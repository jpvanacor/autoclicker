package io.github.jpvanacor.autoclicker;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.ContextThemeWrapper;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * The windows the service puts over other apps: the floating bar, the targets and the cards that open from them.
 * They are accessibility overlays: they need no "Display over other apps" permission, and Android lets the
 * autoclicker's taps pass through the targets to the app underneath.
 */
final class Overlay {
    private static final int TARGET_DP = 60;
    private static final int BUTTON_DP = 44;

    private final ClickService service;
    private final Setup setup;
    private final Context ui;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout bar;
    private WindowManager.LayoutParams barLp;
    private ImageView play;
    private ImageView add;
    private ImageView remove;
    private ImageView tune;
    private TextView count;
    private long countShownAt;

    private final List<TargetView> targetViews = new ArrayList<>();
    private final List<WindowManager.LayoutParams> targetLps = new ArrayList<>();

    private View panel;
    private String panelKind;
    private String closedOutsideKind;
    private long closedOutsideAt;
    private boolean running;
    /** The buttons by name, so the emulator test can find and press them. */
    private final Map<String, View> named = new LinkedHashMap<>();

    Overlay(ClickService service, Setup setup) {
        this.service = service;
        this.setup = setup;
        this.ui = new ContextThemeWrapper(service, android.R.style.Theme_DeviceDefault);
        this.wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
    }

    void show() {
        buildBar();
        for (int i = 0; i < setup.targets.size(); i++) {
            addTargetWindow(i);
        }
        refresh();
    }

    void remove() {
        closePanel();
        for (TargetView v : targetViews) {
            removeWindow(v);
        }
        targetViews.clear();
        targetLps.clear();
        if (bar != null) {
            removeWindow(bar);
            bar = null;
        }
        named.clear();
        handler.removeCallbacksAndMessages(null);
    }

    /** After the whole setup changed: the targets again, from the setup. */
    void rebuildTargets() {
        closePanel();
        for (TargetView v : targetViews) {
            removeWindow(v);
        }
        targetViews.clear();
        targetLps.clear();
        for (int i = 0; i < setup.targets.size(); i++) {
            addTargetWindow(i);
        }
        refresh();
    }

    // The floating bar

    private void buildBar() {
        bar = new LinearLayout(ui);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(5);
        bar.setPadding(pad, pad, pad, pad);
        bar.setBackground(Ui.rounded(ui, Ui.BAR, 27));

        Drag.Mover mover = new Drag.Mover() {
            private int sx;
            private int sy;

            @Override
            public void start() {
                sx = barLp.x;
                sy = barLp.y;
            }

            @Override
            public void move(int dx, int dy) {
                barLp.x = sx + dx;
                barLp.y = sy + dy;
                clampBar();
                update(bar, barLp);
            }

            @Override
            public void end() {
                Store.saveBar(service, barLp.x, barLp.y);
            }
        };

        // While it runs, a touch on Stop stops at once, on the way down: see Drag.
        play = barButton(R.drawable.ic_play, "Start", "play", service::startRun, mover, () -> {
            if (!running) {
                return false;
            }
            service.stopRun("Stopped");
            return true;
        });
        count = Ui.text(ui, "", 11, Ui.SOFT_WHITE, false);
        count.setGravity(Gravity.CENTER);
        count.setSingleLine(true);
        count.setVisibility(View.GONE);
        bar.addView(count, new LinearLayout.LayoutParams(dp(BUTTON_DP), LinearLayout.LayoutParams.WRAP_CONTENT));
        Drag.Press busy = () -> running;
        add = barButton(R.drawable.ic_add, "Add a target", "add", this::addTarget, mover, busy);
        remove = barButton(R.drawable.ic_remove, "Remove the last target", "remove", this::removeLastTarget, mover,
                busy);
        tune = barButton(R.drawable.ic_tune, "Settings", "settings", this::toggleSettings, mover, busy);
        barButton(R.drawable.ic_power, "Turn off", "power", this::openTurnOff, mover, () -> {
            if (!running) {
                return false;
            }
            service.stopRun("Stopped");
            openTurnOff();
            return true;
        });

        barLp = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, true);
        int[] saved = Store.bar(service);
        if (saved != null) {
            barLp.x = saved[0];
            barLp.y = saved[1];
        } else {
            barLp.x = dp(6);
            barLp.y = screen().y / 4;
        }
        clampBar();
        wm.addView(bar, barLp);
    }

    private ImageView barButton(int icon, String description, String name, Runnable click, Drag.Mover mover,
            Drag.Press press) {
        ImageView b = new ImageView(ui);
        b.setImageResource(icon);
        b.setContentDescription(description);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int p = dp(10);
        b.setPadding(p, p, p, p);
        b.setBackground(Ui.circle(Ui.BUTTON));
        b.setOnTouchListener(new Drag(ui, click, mover, press));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(BUTTON_DP), dp(BUTTON_DP));
        lp.topMargin = dp(3);
        lp.bottomMargin = dp(3);
        bar.addView(b, lp);
        named.put(name, b);
        return b;
    }

    private void refresh() {
        if (bar == null) {
            return;
        }
        play.setImageResource(running ? R.drawable.ic_stop : R.drawable.ic_play);
        play.setBackground(Ui.circle(running ? Ui.RED : Ui.GREEN));
        play.setContentDescription(running ? "Stop" : "Start");
        add.setAlpha(running || setup.targets.size() >= Setup.MAX_TARGETS ? 0.35f : 1f);
        remove.setAlpha(running || setup.targets.isEmpty() ? 0.35f : 1f);
        tune.setAlpha(running ? 0.35f : 1f);
        count.setVisibility(running ? View.VISIBLE : View.GONE);
        if (running) {
            count.setText("0");
        }
    }

    /** While it runs: targets let touches through, and only Stop and Turn off answer. */
    void setRunning(boolean r) {
        running = r;
        if (r) {
            closePanel();
        }
        for (int i = 0; i < targetViews.size(); i++) {
            WindowManager.LayoutParams lp = targetLps.get(i);
            if (r) {
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            } else {
                lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            targetViews.get(i).setRunning(r);
            update(targetViews.get(i), lp);
        }
        refresh();
    }

    void tapStarted(int i) {
        if (i < targetViews.size()) {
            targetViews.get(i).setPressing(true);
        }
    }

    void tapEnded(int i, long taps) {
        if (i < targetViews.size()) {
            targetViews.get(i).setPressing(false);
        }
        long now = SystemClock.uptimeMillis();
        if (count != null && now - countShownAt > 250) {
            countShownAt = now;
            count.setText(shortCount(taps));
        }
    }

    private static String shortCount(long n) {
        if (n < 10_000) {
            return String.valueOf(n);
        }
        if (n < 1_000_000) {
            return (n / 1000) + "k";
        }
        return (n / 1_000_000) + "M";
    }

    // Targets

    private void addTargetWindow(int i) {
        final int size = dp(TARGET_DP);
        final TargetView v = new TargetView(ui);
        final WindowManager.LayoutParams lp = params(size, size, !running);
        Setup.Target t = setup.targets.get(i);
        lp.x = t.x - size / 2;
        lp.y = t.y - size / 2;
        clampTarget(lp);
        Drag.Mover mover = new Drag.Mover() {
            private int sx;
            private int sy;

            @Override
            public void start() {
                sx = lp.x;
                sy = lp.y;
            }

            @Override
            public void move(int dx, int dy) {
                lp.x = sx + dx;
                lp.y = sy + dy;
                clampTarget(lp);
                update(v, lp);
            }

            @Override
            public void end() {
                int k = targetViews.indexOf(v);
                if (k < 0) {
                    return;
                }
                Setup.Target moved = setup.targets.get(k);
                moved.x = lp.x + size / 2;
                moved.y = lp.y + size / 2;
                service.save();
                service.log("moved target=" + k + " x=" + moved.x + " y=" + moved.y);
            }
        };
        // While it runs the circle lets touches through. One that it catches anyway (Android had not yet applied
        // that) never reached the app: the runner sends it again.
        v.setOnTouchListener(new Drag(ui, () -> openTarget(targetViews.indexOf(v)), mover, () -> {
            if (!running) {
                return false;
            }
            service.targetCaughtTouch();
            return true;
        }));
        v.setRunning(running);
        targetViews.add(v);
        targetLps.add(lp);
        caption(targetViews.size() - 1);
        wm.addView(v, lp);
    }

    private void caption(int i) {
        if (i < 0 || i >= targetViews.size() || i >= setup.targets.size()) {
            return;
        }
        Setup.Target t = setup.targets.get(i);
        targetViews.get(i).set(i, t.isHold(), t.isHold() ? Durations.ms(t.holdMs) : "");
    }

    private void addTarget() {
        if (running) {
            return;
        }
        if (setup.targets.size() >= Setup.MAX_TARGETS) {
            Ui.toast(service, "That is the most targets: " + Setup.MAX_TARGETS + ".");
            return;
        }
        closePanel();
        Point s = screen();
        int step = dp(30) * (setup.targets.size() % 5);
        setup.targets.add(new Setup.Target(s.x / 2 - dp(60) + step, s.y / 2 - dp(60) + step));
        addTargetWindow(setup.targets.size() - 1);
        service.save();
        refresh();
        service.log("targets=" + setup.targets.size());
    }

    private void removeLastTarget() {
        if (running) {
            return;
        }
        if (setup.targets.isEmpty()) {
            Ui.toast(service, "No targets to remove.");
            return;
        }
        deleteTarget(setup.targets.size() - 1);
    }

    private void deleteTarget(int i) {
        if (running || i < 0 || i >= setup.targets.size()) {
            return;
        }
        closePanel();
        removeWindow(targetViews.remove(i));
        targetLps.remove(i);
        setup.targets.remove(i);
        for (int k = i; k < targetViews.size(); k++) {
            caption(k);
        }
        service.save();
        refresh();
        service.log("targets=" + setup.targets.size());
    }

    /** Where to tap for target i: the centre of its circle as it is on the screen now. */
    PointF tapPoint(int i) {
        Point s = screen();
        float x;
        float y;
        TargetView v = i < targetViews.size() ? targetViews.get(i) : null;
        if (v != null && v.getWidth() > 0) {
            int[] at = new int[2];
            v.getLocationOnScreen(at);
            x = at[0] + v.getWidth() / 2f;
            y = at[1] + v.getHeight() / 2f;
        } else {
            Setup.Target t = setup.targets.get(i);
            x = t.x;
            y = t.y;
        }
        return new PointF(Plan.clamp(x, 0, s.x - 1), Plan.clamp(y, 0, s.y - 1));
    }

    /** The first target whose centre is under the floating bar, or -1. Its taps would press the bar. */
    int targetUnderBar() {
        if (bar == null || bar.getWidth() == 0) {
            return -1;
        }
        int[] at = new int[2];
        bar.getLocationOnScreen(at);
        Rect r = new Rect(at[0], at[1], at[0] + bar.getWidth(), at[1] + bar.getHeight());
        for (int i = 0; i < setup.targets.size(); i++) {
            PointF p = tapPoint(i);
            if (r.contains(Math.round(p.x), Math.round(p.y))) {
                return i;
            }
        }
        return -1;
    }

    /** After the screen turned: everything back inside it. */
    void fitScreen() {
        closePanel();
        if (bar != null) {
            clampBar();
            update(bar, barLp);
        }
        int size = dp(TARGET_DP);
        for (int i = 0; i < targetViews.size() && i < setup.targets.size(); i++) {
            Setup.Target t = setup.targets.get(i);
            WindowManager.LayoutParams lp = targetLps.get(i);
            lp.x = t.x - size / 2;
            lp.y = t.y - size / 2;
            clampTarget(lp);
            update(targetViews.get(i), lp);
        }
    }

    // Cards: settings, one target, turning off

    private void toggleSettings() {
        if ("settings".equals(panelKind)) {
            closePanel();
            return;
        }
        if (justClosedOutside("settings")) {
            return;
        }
        openSettings();
    }

    /** True right after a touch outside closed that card: the same touch must not open it again. */
    private boolean justClosedOutside(String kind) {
        return kind.equals(closedOutsideKind) && SystemClock.uptimeMillis() - closedOutsideAt < 500;
    }

    void openSettings() {
        if (running) {
            return;
        }
        closePanel();
        LinearLayout c = Ui.column(ui, 18);
        c.addView(header("Settings"));

        TextView rate = Ui.text(ui, "", 13, Ui.SOFT_WHITE, false);
        Runnable showRate = () -> rate.setText(
                Durations.rate(Plan.perSecond(setup)) + ", a little less in practice.");
        c.addView(slider("Wait between taps", Durations.WAIT_MS, setup.waitMs, Durations::ms, v -> {
            setup.waitMs = v;
            showRate.run();
        }));
        c.addView(slider("Tap length", Durations.TAP_MS, setup.tapMs, Durations::ms, v -> {
            setup.tapMs = v;
            showRate.run();
        }));
        showRate.run();
        c.addView(rate, Ui.fullWidth(ui, 4, 0));

        c.addView(toggle("Random variation", setup.random, on -> setup.random = on), Ui.fullWidth(ui, 16, 0));
        c.addView(note("Each time changes by up to 20%, and each tap lands a few pixels around the centre of its "
                + "target."));

        c.addView(toggle("Stop if I switch apps", setup.pauseOnLeave, on -> setup.pauseOnLeave = on),
                Ui.fullWidth(ui, 16, 0));
        c.addView(note("Stops when another app comes to the front. It always stops when the screen turns off or "
                + "turns round."));

        c.addView(sectionLabel("Stop after"));
        LinearLayout rounds = slider("Rounds", Durations.ROUNDS, setup.stopRounds, n -> Durations.rounds(n),
                v -> setup.stopRounds = v);
        LinearLayout minutes = slider("Time", Durations.MINUTES, setup.stopMinutes, Durations::minutes,
                v -> setup.stopMinutes = v);
        rounds.setVisibility(setup.stopMode == Setup.STOP_ROUNDS ? View.VISIBLE : View.GONE);
        minutes.setVisibility(setup.stopMode == Setup.STOP_MINUTES ? View.VISIBLE : View.GONE);
        c.addView(chips(new String[] {"Never", "Rounds", "Time"}, setup.stopMode, "stop", k -> {
            setup.stopMode = k;
            rounds.setVisibility(k == Setup.STOP_ROUNDS ? View.VISIBLE : View.GONE);
            minutes.setVisibility(k == Setup.STOP_MINUTES ? View.VISIBLE : View.GONE);
        }), Ui.fullWidth(ui, 4, 0));
        c.addView(rounds);
        c.addView(minutes);
        c.addView(note("A round taps every target once, in number order. Tap a target to make it a hold or to give "
                + "it its own wait."), Ui.fullWidth(ui, 14, 0));
        openPanel("settings", c);
    }

    void openTarget(int i) {
        if (running || i < 0 || i >= setup.targets.size()) {
            return;
        }
        closePanel();
        final Setup.Target t = setup.targets.get(i);
        LinearLayout c = Ui.column(ui, 18);
        c.addView(header("Target " + (i + 1)));

        c.addView(sectionLabel("Touch"));
        final int[] hold = {t.isHold() ? t.holdMs : 1_000};
        LinearLayout holdBox = slider("Hold for", Durations.HOLD_MS, hold[0], Durations::ms, v -> {
            hold[0] = v;
            t.holdMs = v;
            caption(i);
        });
        holdBox.setVisibility(t.isHold() ? View.VISIBLE : View.GONE);
        c.addView(chips(new String[] {"Tap", "Hold"}, t.isHold() ? 1 : 0, "touch", k -> {
            t.holdMs = k == 1 ? hold[0] : 0;
            holdBox.setVisibility(k == 1 ? View.VISIBLE : View.GONE);
            caption(i);
        }), Ui.fullWidth(ui, 4, 0));
        c.addView(holdBox);

        c.addView(sectionLabel("Wait after it"));
        final int[] own = {t.hasOwnWait() ? t.waitMs : setup.waitMs};
        LinearLayout waitBox = slider("Its own wait", Durations.WAIT_MS, own[0], Durations::ms, v -> {
            own[0] = v;
            t.waitMs = v;
        });
        waitBox.setVisibility(t.hasOwnWait() ? View.VISIBLE : View.GONE);
        c.addView(chips(new String[] {"Main: " + Durations.ms(setup.waitMs), "Its own"}, t.hasOwnWait() ? 1 : 0,
                "wait", k -> {
                    t.waitMs = k == 1 ? own[0] : -1;
                    waitBox.setVisibility(k == 1 ? View.VISIBLE : View.GONE);
                }), Ui.fullWidth(ui, 4, 0));
        c.addView(waitBox);

        LinearLayout buttons = Ui.row(ui);
        TextView delete = Ui.pill(ui, "Delete", Ui.RED);
        delete.setOnClickListener(v -> deleteTarget(i));
        TextView done = Ui.pill(ui, "Done", Ui.ACCENT);
        done.setOnClickListener(v -> closePanel());
        buttons.addView(delete, Ui.weight());
        buttons.addView(new View(ui), new LinearLayout.LayoutParams(dp(10), 1));
        buttons.addView(done, Ui.weight());
        c.addView(buttons, Ui.fullWidth(ui, 20, 0));
        named.put("panel-delete", delete);
        named.put("panel-done", done);
        openPanel("target", c);
    }

    void openTurnOff() {
        closePanel();
        LinearLayout c = Ui.column(ui, 18);
        c.addView(header("Turn off?"));
        c.addView(Ui.text(ui, "The Accessibility switch goes off, so banking apps work again. To use the "
                + "autoclicker again, open the app and tap Turn on.", 15, Ui.WHITE, false), Ui.fullWidth(ui, 6, 0));
        LinearLayout buttons = Ui.row(ui);
        TextView cancel = Ui.pill(ui, "Cancel", Ui.BUTTON);
        cancel.setOnClickListener(v -> closePanel());
        TextView off = Ui.pill(ui, "Turn off", Ui.RED);
        // Posted: turning off removes this very card.
        off.setOnClickListener(v -> handler.post(service::turnOff));
        buttons.addView(cancel, Ui.weight());
        buttons.addView(new View(ui), new LinearLayout.LayoutParams(dp(10), 1));
        buttons.addView(off, Ui.weight());
        c.addView(buttons, Ui.fullWidth(ui, 20, 0));
        named.put("panel-cancel", cancel);
        named.put("panel-off", off);
        openPanel("off", c);
    }

    /** Shows the card. The caller closed the last one before building this one (closing forgets its buttons). */
    private void openPanel(String kind, LinearLayout content) {
        if (panel != null) {
            removeWindow(panel);
        }
        final int maxHeight = screen().y - dp(48);
        ScrollView scroll = new ScrollView(ui) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            }
        };
        scroll.setBackground(Ui.rounded(ui, Ui.PANEL, 20));
        scroll.addView(content);
        // A touch anywhere else closes the card, as with a menu.
        scroll.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                closedOutsideKind = panelKind;
                closedOutsideAt = SystemClock.uptimeMillis();
                closePanel();
                return true;
            }
            return false;
        });
        int width = Math.min(dp(340), screen().x - dp(24));
        WindowManager.LayoutParams lp = params(width, WindowManager.LayoutParams.WRAP_CONTENT, true);
        lp.gravity = Gravity.CENTER;
        lp.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        panel = scroll;
        panelKind = kind;
        wm.addView(scroll, lp);
        service.log("panel " + kind);
    }

    void closePanel() {
        if (panel != null) {
            removeWindow(panel);
            panel = null;
            panelKind = null;
        }
        named.keySet().removeIf(k -> k.startsWith("panel-") || k.startsWith("chip-"));
    }

    private View header(String title) {
        LinearLayout row = Ui.row(ui);
        row.addView(Ui.text(ui, title, 19, Ui.WHITE, true), Ui.weight());
        ImageView close = new ImageView(ui);
        close.setImageResource(R.drawable.ic_close);
        close.setContentDescription("Close");
        int p = dp(8);
        close.setPadding(p, p, p, p);
        close.setBackground(Ui.circle(Ui.BUTTON));
        close.setOnClickListener(v -> closePanel());
        row.addView(close, new LinearLayout.LayoutParams(dp(36), dp(36)));
        named.put("panel-close", close);
        return row;
    }

    private TextView sectionLabel(String s) {
        TextView t = Ui.text(ui, s, 15, Ui.WHITE, true);
        t.setPadding(0, dp(18), 0, dp(2));
        return t;
    }

    private TextView note(String s) {
        TextView t = Ui.text(ui, s, 13, Ui.SOFT_WHITE, false);
        t.setPadding(0, dp(2), 0, 0);
        return t;
    }

    private LinearLayout slider(String label, int[] steps, int value, IntFunction<String> format,
            IntConsumer onChange) {
        LinearLayout box = new LinearLayout(ui);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = Ui.row(ui);
        row.addView(Ui.text(ui, label, 15, Ui.WHITE, false), Ui.weight());
        TextView shown = Ui.text(ui, format.apply(value), 15, Ui.WHITE, true);
        row.addView(shown);
        box.addView(row, Ui.fullWidth(ui, 12, 0));
        SeekBar seek = new SeekBar(ui);
        seek.setMax(steps.length - 1);
        seek.setProgress(Durations.nearest(steps, value));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                shown.setText(format.apply(steps[progress]));
                onChange.accept(steps[progress]);
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar b) {
                service.save();
            }
        });
        box.addView(seek, Ui.fullWidth(ui, 2, 0));
        return box;
    }

    private Switch toggle(String label, boolean on, Consumer<Boolean> onChange) {
        Switch s = new Switch(ui);
        s.setText(label);
        s.setTextColor(Ui.WHITE);
        s.setTextSize(15);
        s.setChecked(on);
        s.setOnCheckedChangeListener((b, checked) -> {
            onChange.accept(checked);
            service.save();
        });
        return s;
    }

    private LinearLayout chips(String[] labels, int selected, String name, IntConsumer onPick) {
        LinearLayout row = Ui.row(ui);
        final TextView[] views = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            TextView chip = Ui.text(ui, labels[i], 14, Ui.WHITE, false);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            int h = dp(8);
            int v = dp(9);
            chip.setPadding(h, v, h, v);
            chip.setOnClickListener(x -> {
                for (int j = 0; j < views.length; j++) {
                    chipStyle(views[j], j == k);
                }
                onPick.accept(k);
                service.save();
            });
            views[i] = chip;
            chipStyle(chip, i == selected);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(6);
            }
            row.addView(chip, lp);
            named.put("chip-" + name + "-" + i, chip);
        }
        return row;
    }

    private void chipStyle(TextView chip, boolean on) {
        chip.setBackground(Ui.rounded(ui, on ? Ui.ACCENT : Ui.CHIP_OFF, 16));
        chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    /** Writes where each button and target is on the screen, for the emulator test. */
    void where() {
        for (Map.Entry<String, View> e : named.entrySet()) {
            logCentre(e.getKey(), e.getValue());
        }
        for (int i = 0; i < targetViews.size(); i++) {
            logCentre("target" + i, targetViews.get(i));
        }
    }

    private void logCentre(String name, View v) {
        if (v.getWidth() == 0) {
            return;
        }
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        service.log(String.format(Locale.US, "where name=%s x=%d y=%d", name, at[0] + v.getWidth() / 2,
                at[1] + v.getHeight() / 2));
    }

    // Windows

    private WindowManager.LayoutParams params(int w, int h, boolean touchable) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (!touchable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 30) {
            // Placed on the whole screen, the camera cutout and the system bars included.
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setFitInsetsTypes(0);
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    /** The whole screen, in pixels, as it is turned now. */
    @SuppressWarnings("deprecation")
    Point screen() {
        DisplayManager dm = service.getSystemService(DisplayManager.class);
        Display d = dm.getDisplay(Display.DEFAULT_DISPLAY);
        DisplayMetrics m = new DisplayMetrics();
        d.getRealMetrics(m);
        return new Point(m.widthPixels, m.heightPixels);
    }

    private void clampBar() {
        Point s = screen();
        int w = bar.getWidth() > 0 ? bar.getWidth() : dp(BUTTON_DP + 10);
        int h = bar.getHeight() > 0 ? bar.getHeight() : dp(5 * (BUTTON_DP + 6) + 10);
        barLp.x = Plan.clamp(barLp.x, 0, Math.max(0, s.x - w));
        barLp.y = Plan.clamp(barLp.y, 0, Math.max(0, s.y - h));
    }

    /** A target can go up to the edges of the screen: its centre stays on it. */
    private void clampTarget(WindowManager.LayoutParams lp) {
        Point s = screen();
        int half = dp(TARGET_DP) / 2;
        lp.x = Plan.clamp(lp.x, -half, s.x - half - 1);
        lp.y = Plan.clamp(lp.y, -half, s.y - half - 1);
    }

    private void update(View v, WindowManager.LayoutParams lp) {
        try {
            wm.updateViewLayout(v, lp);
        } catch (IllegalArgumentException ignored) {
            // Not on the screen (any more).
        }
    }

    private void removeWindow(View v) {
        try {
            wm.removeViewImmediate(v);
        } catch (IllegalArgumentException ignored) {
            // Already gone.
        }
    }

    private int dp(float v) {
        return Ui.dp(ui, v);
    }
}
