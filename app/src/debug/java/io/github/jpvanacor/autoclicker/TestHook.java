package io.github.jpvanacor.autoclicker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Debug builds only: lets the emulator test set targets and press the buttons through adb, for example
 * adb shell am broadcast -n io.github.jpvanacor.autoclicker/.TestHook -a io.github.jpvanacor.autoclicker.TEST
 * --es cmd setup --es targets "540,1200,0,-1" --ei wait 100 --ei tap 40 --es random off --es stop rounds:20
 */
public final class TestHook extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent i) {
        String cmd = i.getStringExtra("cmd");
        ClickService s = ClickService.current();
        if (s == null || cmd == null) {
            Log.w(ClickService.TAG, "hook " + cmd + ": the service is off");
            return;
        }
        switch (cmd) {
            case "setup":
                s.replaceSetup(read(s.setup().copy(), i));
                break;
            case "start":
                s.startRun();
                break;
            case "stop":
                s.stopRun("Stopped");
                break;
            case "settings":
                s.overlay().openSettings();
                break;
            case "target":
                s.overlay().openTarget(i.getIntExtra("index", 0));
                break;
            case "turnoff-card":
                s.overlay().openTurnOff();
                break;
            case "close":
                s.overlay().closePanel();
                break;
            case "where":
                s.overlay().where();
                break;
            case "off":
                s.turnOff();
                break;
            default:
                Log.w(ClickService.TAG, "hook: unknown " + cmd);
                return;
        }
        Log.i(ClickService.TAG, "hook " + cmd + " done");
    }

    private static Setup read(Setup n, Intent i) {
        String targets = i.getStringExtra("targets");
        if (targets != null) {
            n.targets.clear();
            n.targets.addAll(Setup.decodeTargets(targets));
        }
        int wait = i.getIntExtra("wait", -1);
        if (wait >= 0) {
            n.waitMs = wait;
        }
        int tap = i.getIntExtra("tap", -1);
        if (tap > 0) {
            n.tapMs = tap;
        }
        String random = i.getStringExtra("random");
        if (random != null) {
            n.random = random.equals("on");
        }
        String pause = i.getStringExtra("pause");
        if (pause != null) {
            n.pauseOnLeave = pause.equals("on");
        }
        String stop = i.getStringExtra("stop");
        if (stop != null) {
            if (stop.startsWith("rounds:")) {
                n.stopMode = Setup.STOP_ROUNDS;
                n.stopRounds = Integer.parseInt(stop.substring(7));
            } else if (stop.startsWith("minutes:")) {
                n.stopMode = Setup.STOP_MINUTES;
                n.stopMinutes = Integer.parseInt(stop.substring(8));
            } else {
                n.stopMode = Setup.STOP_NEVER;
            }
        }
        return n;
    }
}
