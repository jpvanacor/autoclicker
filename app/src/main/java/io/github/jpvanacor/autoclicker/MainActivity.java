package io.github.jpvanacor.autoclicker;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The app's screen: turn the autoclicker on or off, what the floating bar's buttons do, and the test pad. */
public final class MainActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        LinearLayout root = Ui.column(this, 20);
        scroll.addView(root);
        root.addView(Ui.title(this, getString(R.string.app_name)));

        boolean on = ClickService.current() != null;
        LinearLayout card = Ui.column(this, 16);
        card.setBackground(Ui.rounded(this, on ? Ui.CARD_ON : Ui.CARD, 14));
        card.addView(Ui.text(this, on ? "On" : "Off", 20, on ? Ui.GREEN : Ui.GREY, true));
        card.addView(Ui.body(this, on
                ? "The floating bar is on the screen. Open your game, put the targets on the spots to tap and "
                        + "press the green button."
                : "Turn it on to get the floating bar."), Ui.fullWidth(this, 4, 0));
        root.addView(card, Ui.fullWidth(this, 4, 14));

        if (on) {
            TextView off = Ui.pill(this, "Turn off", Ui.RED);
            off.setOnClickListener(v -> {
                ClickService s = ClickService.current();
                if (s != null) {
                    s.turnOff();
                }
                render();
            });
            root.addView(off, Ui.fullWidth(this, 0, 6));
            root.addView(Ui.small(this, "Turn it off when you finish: banking apps such as Nubank may block you "
                    + "while it is on. The power button on the bar does the same."));
        } else {
            TextView turnOn = Ui.pill(this, "Turn on", Ui.ACCENT);
            turnOn.setOnClickListener(v -> openAccessibility());
            root.addView(turnOn, Ui.fullWidth(this, 0, 0));
            root.addView(Ui.section(this, "Turning it on"));
            root.addView(step("1", "Tap Turn on. In Accessibility, open Downloaded apps (or Installed services) and "
                    + "tap Autoclicker."));
            root.addView(step("2", "Turn it on and allow it. The floating bar appears."));
            root.addView(step("3", "If the switch is grey or says \"Restricted setting\": tap App info below, then "
                    + "the three dots at the top right, then Allow restricted settings. Then try again."));
            TextView info = Ui.pill(this, "App info", Ui.GREY);
            info.setOnClickListener(v -> openAppInfo());
            root.addView(info, Ui.fullWidth(this, 8, 0));
            root.addView(Ui.small(this, "Banking apps such as Nubank may block you while it is on. Turn it off "
                    + "when you finish."), Ui.fullWidth(this, 8, 0));
        }

        root.addView(Ui.section(this, "The floating bar"));
        root.addView(legend(R.drawable.ic_play, Ui.GREEN, "Start. While it runs the button is red: touch it to "
                + "stop at once."));
        root.addView(legend(R.drawable.ic_add, Ui.BAR, "Add a target. Drag it onto the spot to tap."));
        root.addView(legend(R.drawable.ic_remove, Ui.BAR, "Remove the last target."));
        root.addView(legend(R.drawable.ic_tune, Ui.BAR, "Settings: wait between taps, tap length, random "
                + "variation, when to stop."));
        root.addView(legend(R.drawable.ic_power, Ui.BAR, "Turn off."));
        root.addView(Ui.small(this, "Targets are tapped in their number order, round after round. Tap a target "
                + "to make it a hold (orange) or to give it its own wait. Drag the bar by any of its buttons."),
                Ui.fullWidth(this, 8, 0));
        root.addView(Ui.small(this, "It stops by itself when another app comes to the front (you can turn that "
                + "off), when the screen turns off and when the screen turns round."), Ui.fullWidth(this, 6, 0));

        root.addView(Ui.section(this, "Try it"));
        TextView pad = Ui.pill(this, "Open the test pad", Ui.ACCENT);
        pad.setOnClickListener(v -> startActivity(new Intent(this, TestPadActivity.class)));
        root.addView(pad, Ui.fullWidth(this, 0, 6));
        root.addView(Ui.small(this, "A screen that counts the taps and shows how long each one held."));

        root.addView(Ui.section(this, "Xiaomi"));
        root.addView(Ui.small(this, "If the bar goes away by itself after a while: in App info, turn Autostart "
                + "on and set Battery saver to No restrictions."));

        root.addView(Ui.small(this, "Version " + version()), Ui.fullWidth(this, 24, 0));
        setContentView(scroll);
    }

    private LinearLayout step(String n, String text) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        TextView num = Ui.text(this, n, 15, Ui.WHITE, true);
        num.setGravity(Gravity.CENTER);
        num.setBackground(Ui.circle(Ui.ACCENT));
        int size = Ui.dp(this, 26);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.rightMargin = Ui.dp(this, 12);
        row.addView(num, lp);
        row.addView(Ui.body(this, text), Ui.weight());
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        return row;
    }

    private LinearLayout legend(int icon, int bg, String text) {
        LinearLayout row = Ui.row(this);
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        int p = Ui.dp(this, 8);
        i.setPadding(p, p, p, p);
        i.setBackground(Ui.circle(bg));
        int size = Ui.dp(this, 38);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.rightMargin = Ui.dp(this, 12);
        row.addView(i, lp);
        row.addView(Ui.body(this, text), Ui.weight());
        row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        return row;
    }

    private void openAccessibility() {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        // Asks Settings to point at Autoclicker in the list. Phones that do not know these extras ignore them.
        String component = new ComponentName(this, ClickService.class).flattenToString();
        Bundle args = new Bundle();
        args.putString(":settings:fragment_args_key", component);
        i.putExtra(":settings:fragment_args_key", component);
        i.putExtra(":settings:show_fragment_args", args);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void openAppInfo() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }
}
