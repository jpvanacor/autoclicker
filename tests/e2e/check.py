#!/usr/bin/env python3
"""Checks one emulator case: the touches the test pad felt, against what was asked and what the service sent.

The test pad logs   "touch n=1 x=540.0 y=1200.0 held=41 t=123456"  (screen pixels, milliseconds)
The service logs    "tap i=0 x=540.0 y=1200.0 press=40"            (debug builds only)
and when a run ends "stop reason=Done: 20 rounds taps=20"

Usage: check.py LOG [--touches N] [--at X,Y ...] [--tol PX] [--held LO,HI] [--gap POS,LO,HI ...]
                    [--stop TEXT] [--spread] [--match-service PX]
"""
import argparse
import math
import re
import sys

TOUCH = re.compile(r"touch n=(\d+) x=(-?[\d.]+) y=(-?[\d.]+) held=(\d+) t=(\d+)")
TAP = re.compile(r"tap i=(\d+) x=(-?[\d.]+) y=(-?[\d.]+) press=(\d+)")
STOP = re.compile(r"stop reason=(.*?) taps=(\d+)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("log")
    ap.add_argument("--touches", type=int, help="exact number of touches the pad must feel")
    ap.add_argument("--at", action="append", default=[], help="X,Y of each target, in tapping order")
    ap.add_argument("--tol", type=float, default=3.0, help="how far from its target a touch may land, in px")
    ap.add_argument("--held", help="LO,HI: how long every touch must last, in ms")
    ap.add_argument("--gap", action="append", default=[], help="POS,LO,HI: the wait after target POS (0-based)")
    ap.add_argument("--stop", help="text the stop reason must contain")
    ap.add_argument("--spread", action="store_true", help="the touches must not all land on the same pixel")
    ap.add_argument("--match-service", type=float, help="the pad must feel each touch where the service sent it")
    a = ap.parse_args()

    with open(a.log, encoding="utf-8", errors="replace") as f:
        text = f.read()
    touches = [tuple(float(v) for v in m.groups()) for m in TOUCH.finditer(text)]  # n, x, y, held, t
    taps = []  # i, x, y, press: the taps the service sent, without those a target's circle caught
    for line in text.splitlines():
        m = TAP.search(line)
        if m:
            taps.append(tuple(float(v) for v in m.groups()))
        elif "caught by target" in line and taps:
            taps.pop()
    stops = [m.group(1).strip() for m in STOP.finditer(text)]
    caught = text.count("caught by target")
    fails = []
    notes = [f"{len(touches)} touches"]
    if caught:
        notes.append(f"{caught} caught by a circle and sent again")

    if a.touches is not None and len(touches) != a.touches:
        fails.append(f"{len(touches)} touches on the pad, expected {a.touches}")

    centres = [tuple(float(v) for v in s.split(",")) for s in a.at]
    if centres and touches:
        worst = 0.0
        for k, t in enumerate(touches):
            cx, cy = centres[k % len(centres)]
            d = math.hypot(t[1] - cx, t[2] - cy)
            worst = max(worst, d)
            if d > a.tol:
                fails.append(f"touch {k + 1} at ({t[1]:.0f}, {t[2]:.0f}) is {d:.1f} px from target "
                             f"{k % len(centres) + 1} at ({cx:.0f}, {cy:.0f}), more than {a.tol:.1f}")
                break
        notes.append(f"farthest {worst:.1f} px from its target")

    if a.held and touches:
        lo, hi = (float(v) for v in a.held.split(","))
        held = [t[3] for t in touches]
        notes.append(f"held {min(held):.0f} to {max(held):.0f} ms")
        bad = [h for h in held if h < lo or h > hi]
        if bad:
            fails.append(f"{len(bad)} touches held outside {lo:.0f} to {hi:.0f} ms, for example {bad[0]:.0f} ms")

    n = len(centres) or 1
    for g in a.gap:
        pos, lo, hi = g.split(",")
        pos, lo, hi = int(pos), float(lo), float(hi)
        gaps = [touches[k + 1][4] - (touches[k][4] + touches[k][3])
                for k in range(len(touches) - 1) if k % n == pos]
        if not gaps:
            fails.append(f"no wait after target {pos + 1} to measure")
            continue
        notes.append(f"wait after target {pos + 1}: {min(gaps):.0f} to {max(gaps):.0f} ms")
        bad = [x for x in gaps if x < lo or x > hi]
        if bad:
            fails.append(f"wait after target {pos + 1} outside {lo:.0f} to {hi:.0f} ms, for example {bad[0]:.0f} ms")

    if a.spread:
        points = {(round(t[1]), round(t[2])) for t in touches}
        notes.append(f"{len(points)} different points")
        if len(points) < max(2, len(touches) // 3):
            fails.append(f"random variation: only {len(points)} different points in {len(touches)} touches")

    if a.match_service is not None:
        if len(taps) < len(touches):
            fails.append(f"the service logged {len(taps)} taps for {len(touches)} touches")
        worst = 0.0
        for k, (t, s) in enumerate(zip(touches, taps)):
            d = math.hypot(t[1] - s[1], t[2] - s[2])
            worst = max(worst, d)
            if d > a.match_service:
                fails.append(f"touch {k + 1}: the pad felt ({t[1]:.1f}, {t[2]:.1f}), "
                             f"the service sent ({s[1]:.1f}, {s[2]:.1f})")
                break
        notes.append(f"felt vs sent {worst:.1f} px")

    if a.stop:
        if any(a.stop in s for s in stops):
            notes.append(f"stopped: {a.stop}")
        else:
            fails.append(f"no stop with \"{a.stop}\" (stops seen: {stops})")

    for f in fails:
        print("FAIL", f)
    print("; ".join(notes))
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main())
