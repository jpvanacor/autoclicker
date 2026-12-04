package io.github.jpvanacor.autoclicker;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps the setup and the bar's place on the phone, so they are there the next time the service starts. */
final class Store {
    private static final String FILE = "autoclicker";

    private Store() {
    }

    static Setup load(Context c) {
        SharedPreferences p = prefs(c);
        Setup s = new Setup();
        s.waitMs = p.getInt("wait", s.waitMs);
        s.tapMs = p.getInt("tap", s.tapMs);
        s.random = p.getBoolean("random", s.random);
        s.pauseOnLeave = p.getBoolean("pauseOnLeave", s.pauseOnLeave);
        s.stopMode = p.getInt("stopMode", s.stopMode);
        s.stopRounds = p.getInt("stopRounds", s.stopRounds);
        s.stopMinutes = p.getInt("stopMinutes", s.stopMinutes);
        s.targets.addAll(Setup.decodeTargets(p.getString("targets", "")));
        return s;
    }

    static void save(Context c, Setup s) {
        prefs(c).edit()
                .putInt("wait", s.waitMs)
                .putInt("tap", s.tapMs)
                .putBoolean("random", s.random)
                .putBoolean("pauseOnLeave", s.pauseOnLeave)
                .putInt("stopMode", s.stopMode)
                .putInt("stopRounds", s.stopRounds)
                .putInt("stopMinutes", s.stopMinutes)
                .putString("targets", s.encodeTargets())
                .apply();
    }

    /** Where the floating bar was left, {x, y}, or null the first time. */
    static int[] bar(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("barX")) {
            return null;
        }
        return new int[] {p.getInt("barX", 0), p.getInt("barY", 0)};
    }

    static void saveBar(Context c, int x, int y) {
        prefs(c).edit().putInt("barX", x).putInt("barY", y).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
