#!/usr/bin/env bash
# End-to-end check on an Android emulator, run by GitHub Actions (.github/workflows/android.yml).
# It installs the debug APK, turns the Accessibility service on the way Settings does, then drives the floating
# bar through the debug-only TestHook and through real touches (adb input). The test pad logs every touch it
# feels; check.py compares them with what was asked and with what the service says it sent.
# Usage: run.sh <debug apk> <output folder>
set -u
APK="$1"
OUT="$2"
HERE="$(cd "$(dirname "$0")" && pwd)"
PKG=io.github.jpvanacor.autoclicker
SVC="$PKG/$PKG.ClickService"
mkdir -p "$OUT"
SUMMARY="$OUT/summary.txt"
: > "$SUMMARY"
FAILS=0

say() { echo "$*" | tee -a "$SUMMARY"; }
pass() { say "PASS  $*"; }
fail() { say "FAIL  $*"; FAILS=$((FAILS + 1)); }
sh_() { adb shell "$@" | tr -d '\r'; }
# adb shell hands one command line to the phone's shell, so each argument is quoted again for it
# (a target list such as "540,1200,0,-1;720,1200,0,-1" holds a semicolon).
hook() {
  local line="am broadcast -n $PKG/.TestHook -a $PKG.TEST" a
  for a in "$@"; do line="$line '$a'"; done
  adb shell "$line" > /dev/null
  sleep 0.5
}
logs() { adb logcat -d -v brief -s Autoclicker:I TestPad:I | tr -d '\r'; }
clear_log() { adb logcat -c; }
shot() { dismiss_anr; adb exec-out screencap -p > "$OUT/$1.png"; }
# Emulators on CI are slow, and an app of the emulator (often the launcher) can come up "isn't responding".
# That dialog would catch taps meant for the test pad.
dismiss_anr() {
  local i
  for i in 1 2 3 4 5; do
    if adb shell dumpsys window | tr -d '\r' | grep -q -E "Application (Not Responding|Error)"; then
      say "(closing an \"isn't responding\" dialog of the emulator)"
      adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1
      adb shell input keyevent KEYCODE_BACK
      sleep 1.5
    else
      return 0
    fi
  done
}
pad() { dismiss_anr; sh_ am start -W -n "$PKG/.TestPadActivity" > /dev/null; sleep 1.5; dismiss_anr; }

# Waits up to N seconds for a log line with that text.
wait_log() {
  local text="$1" seconds="$2" i
  for i in $(seq 1 $((seconds * 2))); do
    if logs | grep -q -F -- "$text"; then return 0; fi
    sleep 0.5
  done
  return 1
}

# The centre of a named view of the overlay, as "x y".
where() {
  hook --es cmd where
  logs | grep -F "where name=$1 " | tail -1 | sed -E 's/.* x=(-?[0-9]+) y=(-?[0-9]+).*/\1 \2/'
}

# Saves this case's log, then runs check.py on it with the remaining arguments.
check() {
  local name="$1"
  shift
  logs > "$OUT/$name.log"
  if python3 "$HERE/check.py" "$OUT/$name.log" "$@" > "$OUT/$name.check.txt" 2>&1; then
    pass "$name: $(tail -1 "$OUT/$name.check.txt")"
  else
    fail "$name: $(grep -E '^FAIL|Error' "$OUT/$name.check.txt" | head -3 | tr '\n' ' ')"
  fi
}

run_until_done() {
  hook --es cmd start
  wait_log "stop reason=" "$1" || true
  sleep 0.5
}

adb wait-for-device
# Right after the emulator says it is up, Android can still be finishing its start (seen on API 35): wait for the
# home screen first. The service is also switched on again below if it does not come up.
for i in $(seq 1 90); do
  if [ "$(sh_ getprop sys.boot_completed)" = "1" ] && adb shell dumpsys window | tr -d '\r' | grep -q -i "mCurrentFocus=.*launcher"; then
    break
  fi
  sleep 1
done
sleep 5
adb logcat -G 8M > /dev/null 2>&1
clear_log
sh_ settings put secure anr_show_background 0
say "Android $(sh_ getprop ro.build.version.release) (API $(sh_ getprop ro.build.version.sdk)), screen $(sh_ wm size | tail -1 | sed 's/.*: //'), density $(sh_ wm density | tail -1 | sed 's/.*: //')"
if ! adb install -r "$APK" > "$OUT/install.txt" 2>&1; then
  fail "install"
  exit 1
fi
sh_ svc power stayon true
sh_ input keyevent KEYCODE_WAKEUP
sh_ wm dismiss-keyguard
sh_ settings put system accelerometer_rotation 0
sh_ settings put system user_rotation 0

# Turned on the way the Accessibility switch in Settings does it.
UP=0
for attempt in 1 2 3; do
  sh_ settings put secure enabled_accessibility_services "$SVC"
  sh_ settings put secure accessibility_enabled 1
  if wait_log "connected" 20; then
    UP=1
    break
  fi
  say "(the service did not come up on try $attempt: switching it off and on again)"
  sh_ settings delete secure enabled_accessibility_services > /dev/null
  sleep 3
done
if [ "$UP" = 1 ]; then
  pass "the service turns on and the bar appears"
else
  fail "the service did not turn on"
  logs > "$OUT/start.log"
  adb logcat -d > "$OUT/full-logcat.txt"
  exit 1
fi

SIZE=$(sh_ wm size | tail -1 | sed 's/.*: //')
W=${SIZE%x*}
H=${SIZE#*x}
DENSITY=$(sh_ wm density | tail -1 | sed 's/.*: //')
SPREAD_TOL=$(python3 -c "print(6 * $DENSITY / 160 + 2)")
CX=$((W / 2))
CY=$((H / 2))
X1=$((W / 3))
X2=$((W * 2 / 3))

# The app's screen with the service on.
sh_ am start -W -n "$PKG/.MainActivity" > /dev/null
sleep 1.5
shot main-on

# A look at the bar and three targets (the middle one a hold), still and running, and the settings card.
pad
hook --es cmd setup --es targets "$X1,$((H * 2 / 5)),0,-1;$CX,$CY,1500,-1;$X2,$((H * 3 / 5)),0,800" --ei wait 400 --ei tap 40 --es random off --es stop never
sleep 1
shot bar-and-targets
hook --es cmd start
sleep 1.3
shot running
hook --es cmd stop
hook --es cmd settings
sleep 1
shot settings-card
hook --es cmd close

# 1. One target, 20 rounds: 20 touches on its centre, each about 40 ms, then it stops.
pad
hook --es cmd setup --es targets "$CX,$CY,0,-1" --ei wait 100 --ei tap 40 --es random off --es pause on --es stop rounds:20
clear_log
run_until_done 30
check one-target --touches 20 --at "$CX,$CY" --tol 2 --held 30,250 --stop "Done: 20 rounds" --match-service 2

# 2. Two targets: tapped in order, 1 2 1 2...
pad
hook --es cmd setup --es targets "$X1,$CY,0,-1;$X2,$CY,0,-1" --ei wait 100 --ei tap 40 --es random off --es stop rounds:5
clear_log
run_until_done 30
check two-in-order --touches 10 --at "$X1,$CY" --at "$X2,$CY" --tol 2 --stop "Done: 5 rounds" --match-service 2

# 3. A hold of 1.5 s.
pad
hook --es cmd setup --es targets "$CX,$CY,1500,-1" --ei wait 300 --es random off --es stop rounds:2
clear_log
run_until_done 30
check hold --touches 2 --at "$CX,$CY" --tol 2 --held 1400,2300 --stop "Done: 2 rounds"

# 4. Random variation: around the centre, not always the same pixel, times within 20%.
pad
hook --es cmd setup --es targets "$CX,$CY,0,-1" --ei wait 60 --ei tap 50 --es random on --es stop rounds:30
clear_log
run_until_done 40
check random --touches 30 --at "$CX,$CY" --tol "$SPREAD_TOL" --held 30,300 --spread --stop "Done: 30 rounds" --match-service 2

# 5. A target with its own wait (1 s) and one with the main wait (100 ms).
pad
hook --es cmd setup --es targets "$X1,$CY,0,1000;$X2,$CY,0,-1" --ei wait 100 --ei tap 40 --es random off --es stop rounds:3
clear_log
run_until_done 30
check own-wait --touches 6 --at "$X1,$CY" --at "$X2,$CY" --tol 2 --gap 0,950,1700 --gap 1,60,800 --stop "Done: 3 rounds"

# 6. Another app comes to the front: it stops.
pad
hook --es cmd setup --es targets "$CX,$CY,0,-1" --ei wait 200 --ei tap 40 --es random off --es pause on --es stop never
clear_log
hook --es cmd start
sleep 2
sh_ am start -n com.android.settings/.Settings > /dev/null
if wait_log "stop reason=Stopped: another app" 10; then pass "switching apps stops it"; else fail "switching apps did not stop it"; fi
logs > "$OUT/switch-apps.log"

# 7. The screen turns off: it stops.
pad
clear_log
hook --es cmd start
sleep 1.5
sh_ input keyevent KEYCODE_SLEEP
if wait_log "stop reason=Stopped: the screen turned off" 10; then pass "the screen turning off stops it"; else fail "the screen turning off did not stop it"; fi
logs > "$OUT/screen-off.log"
sh_ input keyevent KEYCODE_WAKEUP
sleep 1
sh_ wm dismiss-keyguard
sleep 1

# 8. The screen turns round: it stops. Then back.
pad
clear_log
hook --es cmd start
sleep 1.5
sh_ settings put system user_rotation 1
if wait_log "stop reason=Stopped: the screen turned round" 10; then pass "the screen turning round stops it"; else fail "the screen turning round did not stop it"; fi
logs > "$OUT/rotate.log"
sh_ settings put system user_rotation 0
sleep 2

# 9. Real touches on the bar: the green button starts, the red one stops while it taps fast.
pad
hook --es cmd setup --es targets "$CX,$CY,0,-1" --ei wait 30 --ei tap 30 --es random off --es stop never
read -r PX PY <<< "$(where play)"
clear_log
sh_ input tap "$PX" "$PY"
if wait_log "start app=" 5; then pass "a touch on the green button starts it"; else fail "a touch on the green button did not start it"; fi
sleep 2
sh_ input tap "$PX" "$PY"
if wait_log "stop reason=Stopped taps=" 5; then pass "a touch on the red button stops it while it taps fast"; else fail "a touch on the red button did not stop it"; fi
logs > "$OUT/bar-touch.log"
sleep 1

# 10. It refuses to start with a target under the bar.
hook --es cmd setup --es targets "$PX,$PY,0,-1" --es stop never
clear_log
hook --es cmd start
sleep 1.5
if logs | grep -q -F "start app="; then fail "it started with a target under the bar"; hook --es cmd stop; else pass "it does not start with a target under the bar"; fi

# 11. Real touches: + adds a target, - removes it, dragging moves it.
hook --es cmd setup --es targets "$CX,$CY,0,-1" --es stop never
read -r AX AY <<< "$(where add)"
clear_log
sh_ input tap "$AX" "$AY"
if wait_log "targets=2" 5; then pass "+ adds a target"; else fail "+ did not add a target"; fi
read -r RX RY <<< "$(where remove)"
sh_ input tap "$RX" "$RY"
if wait_log "targets=1" 5; then pass "- removes the last target"; else fail "- did not remove the last target"; fi
read -r TX TY <<< "$(where target0)"
sh_ input swipe "$TX" "$TY" $((TX + 150)) $((TY + 200)) 900
sleep 1
read -r NX NY <<< "$(where target0)"
if [ -n "$NX" ] && [ $(( (NX - TX - 150) * (NX - TX - 150) + (NY - TY - 200) * (NY - TY - 200) )) -le 400 ]; then
  pass "dragging moves a target (from $TX,$TY to $NX,$NY)"
else
  fail "dragging a target: from $TX,$TY to ${NX:-?},${NY:-?}, expected about $((TX + 150)),$((TY + 200))"
fi

# 12. Real touches on a target's card: make it a hold, then one round holds about 1 s.
pad
hook --es cmd setup --es targets "$CX,$CY,0,-1" --ei wait 100 --ei tap 40 --es random off --es stop rounds:1
read -r TX TY <<< "$(where target0)"
clear_log
sh_ input tap "$TX" "$TY"
if wait_log "panel target" 5; then
  read -r HX HY <<< "$(where chip-touch-1)"
  sh_ input tap "$HX" "$HY"
  sleep 0.8
  shot target-card
  read -r DX DY <<< "$(where panel-done)"
  sh_ input tap "$DX" "$DY"
  sleep 0.8
  clear_log
  run_until_done 15
  check card-hold --touches 1 --at "$CX,$CY" --tol 2 --held 900,1800 --stop "Done: 1 round"
else
  fail "a touch on a target did not open its card"
fi

# 13. Real touches: the power button, then Turn off. The Accessibility switch goes off.
read -r OX OY <<< "$(where power)"
clear_log
sh_ input tap "$OX" "$OY"
if wait_log "panel off" 5; then
  shot turnoff-card
  read -r FX FY <<< "$(where panel-off)"
  sh_ input tap "$FX" "$FY"
  wait_log "): off" 10 || true
  sleep 2
  ENABLED=$(sh_ settings get secure enabled_accessibility_services)
  if [[ "$ENABLED" != *ClickService* ]] && logs | grep -q -F "): off"; then
    pass "Turn off switches Accessibility off (enabled services now: ${ENABLED:-none})"
  else
    fail "Turn off: enabled services still $ENABLED"
  fi
else
  fail "the power button did not open its card"
fi
logs > "$OUT/turn-off.log"
sh_ am start -W -n "$PKG/.MainActivity" > /dev/null
sleep 1.5
shot main-off

adb logcat -d > "$OUT/full-logcat.txt"
say ""
say "$FAILS failed"
[ "$FAILS" -eq 0 ]
