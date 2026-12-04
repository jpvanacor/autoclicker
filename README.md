# Autoclicker

Taps the screen of your Android phone for you: one spot over and over, or several spots in order, with quick taps or holds. Free, no account, no internet permission: nothing leaves the phone.

It works through **Accessibility**: without root, that is how an app can tap on other apps (the other way, ADB from developer options, has to be set up again after each restart). While it is on, banking apps such as Nubank may block you, so turn it off when you finish: the power button on the floating bar does that.

## Install

1. On the phone, download [autoclicker.apk](https://github.com/jpvanacor/autoclicker/releases/latest/download/autoclicker.apk) and open it to install (or update).
2. Open Autoclicker and tap **Turn on**. In Accessibility, open **Downloaded apps** (or **Installed services**), tap **Autoclicker**, turn it on and allow it. The floating bar appears.
3. If the switch is greyed out or says "Restricted setting": open **App info** for Autoclicker (the app has a button for it), tap **⋮** at the top right, choose **Allow restricted settings**, then try again.
4. On Xiaomi phones, if the bar goes away by itself after a while: in App info, turn **Autostart** on and set **Battery saver** to **No restrictions**.

## Use

| Button | What it does |
| --- | --- |
| Green play | Starts. While it runs the button is red: touch it to stop at once. |
| + | Adds a target. Drag it onto the spot to tap. |
| − | Removes the last target. |
| Sliders | Settings, below. |
| Power | Turns the autoclicker off: its Accessibility switch goes off. |

- Targets are tapped in their number order, round after round: 1, 2, 3, 1, 2, 3...
- Tap a target to open its card: **Tap** or **Hold** (0.2 s to 60 s, the longest touch Android lets an app make), and the **wait after it**: the main one or its own. Holds are orange and show their time.
- Drag the bar by any of its buttons. The bar and the targets stay where you leave them, also after turning it off and on.
- While it runs, the targets let your touches through, only Stop and Power answer, and the number under Stop counts the taps.
- It does not start while a target is under the bar: its taps would press the bar.
- **Test pad**, in the app: a screen that counts the taps and shows how long each one held, to try the targets on.

## Settings

- **Wait between taps**: from 10 ms to 10 minutes, counted from the end of each touch. Default 100 ms.
- **Tap length**: how long a quick tap keeps the finger down, from 10 to 500 ms. Default 40 ms. If a game misses taps, make it longer.
- **Random variation** (on at first): each time changes by up to 20% either way, and each tap lands within 6 dp of its target's centre (about 16 pixels on a typical phone).
- **Stop if I switch apps** (on at first).
- **Stop after**: never, a number of rounds (1 to 10,000) or a time (1 minute to 24 hours).

## It stops by itself

- when another app comes to the front, if **Stop if I switch apps** is on;
- when the screen turns off;
- when the screen turns round;
- when it has done the rounds or the time you set.

## Limits

- The real speed is a little lower than the settings say: each touch takes the phone a few milliseconds more.
- While it runs, a touch of yours on the screen cancels the touch it is making at that moment. It goes on with the next one.
- Up to 30 targets.
- The service never reads what is on the screen. It only hears which app comes to the front, for **Stop if I switch apps**.

## Build and tests

Every push to `main` runs the unit tests, builds the APKs, runs the emulator test, and publishes the signed APK as a release only if all of it passed (GitHub Actions, `.github/workflows/android.yml`).

- Unit tests: the rules of a run (taps, holds, waits, random variation, when to stop) and how the targets are stored.
- Emulator test (`tests/e2e/run.sh`, on Android 12 and Android 15): turns the service on, then checks on the test pad that the taps land on the targets' centres, in order, hold and wait as set, vary when random variation is on, and stop after the rounds; that switching apps, the screen turning off and the screen turning round stop it; and that real touches on the bar start it, stop it while it taps fast, add and remove targets, drag a target, change a target in its card and turn it off. The logs and screenshots go to the [`emulator-test`](https://github.com/jpvanacor/autoclicker/tree/emulator-test) branch.
- The debug APK has a test hook (`app/src/debug`) that the emulator test drives through adb. The release APK does not have it.
- The signing key is in the repository on purpose, so every build can update the last one: this is a personal sideloaded app.
