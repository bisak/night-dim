# Night Dim

[![CI](https://github.com/bisak/night-dim/actions/workflows/ci.yml/badge.svg)](https://github.com/bisak/night-dim/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/bisak/night-dim)](https://github.com/bisak/night-dim/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3ddc84)](#which-phones-work)
[![License: MIT](https://img.shields.io/github/license/bisak/night-dim)](LICENSE)

Night Dim makes an Android screen darker than its lowest brightness setting. It turns the dimming on and off on a schedule: at sunset and sunrise, or at fixed times that you choose. It needs no root and no accessibility service.

<p>
  <img src="docs/screenshots/main-dark.png" width="240" alt="Main screen in the dark theme: Extra dim is on until sunrise">
  <img src="docs/screenshots/main-light.png" width="240" alt="Main screen in the light theme, with strength and schedule controls">
  <img src="docs/screenshots/setup.png" width="240" alt="Setup screen that shows the permission command">
</p>

## Why

Many phones stay too bright in a dark room, even at the lowest brightness. The usual fix is a "screen dimmer" app that draws a dark layer over the screen. That approach has known faults:

- The status bar and the navigation bar stay bright.
- Full-screen video and some system screens ignore the layer.
- Screenshots come out dark.
- The app needs an accessibility service or an overlay permission, and Android blocks touches on sensitive screens while an overlay is shown.

Night Dim does not draw anything. It switches on **Extra dim**, a dimmer that Android has had since version 12. Android applies Extra dim to the final picture, so it covers every pixel, and screenshots keep their normal brightness.

## How it works

Extra dim is stored in three Android settings (`reduce_bright_colors_activated`, `reduce_bright_colors_level` and `reduce_bright_colors_persist_across_reboots`). Night Dim writes these settings:

- when you use the switch in the app or the Quick Settings tile,
- at the scheduled times: sunset and sunrise, which the app calculates on the phone from your coordinates, or fixed clock times,
- after a restart, a time change or a time zone change, so that the state matches the schedule.

The change fades in over a few seconds. If you switch Extra dim by hand, your choice stays until the next scheduled change.

Android protects these settings with the `WRITE_SECURE_SETTINGS` permission. An app cannot ask for this permission on the phone. You grant it once from a computer with [adb](https://developer.android.com/tools/adb).

## Which phones work

A phone works when both of these are true:

1. It runs Android 12 or later.
2. Its maker kept Extra dim in the system.

The app checks the second point itself. On a phone without Extra dim it shows a message and changes nothing. You can also check before you install:

```bash
adb shell cmd overlay lookup android android:bool/config_reduceBrightColorsAvailable
```

The answer `true` means that the phone has Extra dim.

| Device | System | Result |
| --- | --- | --- |
| OnePlus CPH2645 | OxygenOS 17 (Android 17) | Works. At full strength the screen shows about 14% of its light. |
| Android Emulator, Google APIs image | Android 12 | Used to test setup, the first-run test and the schedule, with Extra dim enabled in the image. It is not a real display. |
| Android Emulator, Google Play image | Android 16 | Has no Extra dim. The app reports that and changes nothing. |

If you try another phone, please [open a device report](https://github.com/bisak/night-dim/issues/new?template=device_report.yml).

<img src="docs/screenshots/unsupported.png" width="240" alt="Message on a phone that has no Extra dim">

## Set up

1. Download `night-dim-<version>.apk` from the [latest release](https://github.com/bisak/night-dim/releases/latest) and install it.
2. On the phone, turn on **USB debugging** in Developer options. Connect the phone to a computer that has adb.
3. Grant the permission:

   ```bash
   adb shell pm grant io.github.bisak.nightdim android.permission.WRITE_SECURE_SETTINGS
   ```

4. Open Night Dim. Tap **Darken for 5 seconds**, then confirm that the screen got darker and stayed readable. The app does not change the screen until you confirm this test.
5. Tap **Use my location**, or enter your coordinates. The app needs them to calculate sunset and sunrise. If you use fixed times for both changes, you can skip this step.
6. Tap **Allow** in the "Keep the schedule on time" notice. Without it, Android can delay the change while the phone sleeps.
7. Add the **Extra dim** tile to Quick Settings if you want a switch outside the app.

The permission stays until you uninstall the app. You can turn USB debugging off again after step 3.

## Use

- **Extra dim** switches the dimming now. The line below it shows when the schedule changes it next.
- **Strength** sets how dark the screen gets.
- **Schedule** turns the automatic changes on or off.
- **Turns on** and **Turns off** each open three choices:
  - at sunset (or sunrise),
  - up to 3 hours before or after it,
  - at a fixed time every day.

  You can mix them, for example on at sunset and off at 07:00.
- The Quick Settings tile does the same as the main switch. Long-press it to open the app.

### Configure with adb

You can set every option from a computer. Send only the options that you want to change.

```bash
adb shell am broadcast -n io.github.bisak.nightdim/.EventReceiver \
  --ef lat 51.51 --ef lon -0.13 \
  --ei level 80 \
  --ei sunset_offset_min -30 \
  --es off_time 07:00 \
  --ez auto true
```

| Option | Meaning | Range |
| --- | --- | --- |
| `lat`, `lon` | Coordinates in degrees. Send both together. | -90 to 90, -180 to 180 |
| `level` | Strength | 0 to 100 |
| `sunset_offset_min` | Minutes after sunset to turn on. Negative means before. | -180 to 180 |
| `sunrise_offset_min` | Minutes after sunrise to turn off. Negative means before. | -180 to 180 |
| `on_time`, `off_time` | Fixed time to turn on or off, sent with `--es`. `sun` goes back to sunset or sunrise. | `00:00` to `23:59`, or `sun` |
| `auto` | Schedule on or off | `true` or `false` |

## Permissions

| Permission | Why |
| --- | --- |
| `WRITE_SECURE_SETTINGS` | To switch Extra dim. Granted with adb. |
| `RECEIVE_BOOT_COMPLETED` | To restore the schedule after a restart. |
| `USE_EXACT_ALARM` | To schedule the changes at their exact times. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | To ask you for the battery exemption that keeps the schedule on time. |
| `ACCESS_COARSE_LOCATION` | Only for **Use my location**. Android asks you when you tap the button. |

Night Dim has no internet permission. Your coordinates stay on the phone. The app has no analytics, no ads and no dependencies.

## Troubleshooting

**The permission command fails with a `SecurityException`.**
Some Xiaomi, OPPO, realme and OnePlus phones block the command by default. In Developer options, turn on **USB debugging (Security settings)** or **Disable permission monitoring**, then run the command again.

**The test did not make the screen darker.**
The phone reports Extra dim but does not apply it. Night Dim stays off on such a phone. Please [open a device report](https://github.com/bisak/night-dim/issues/new?template=device_report.yml).

**The screen changes late.**
Give Night Dim the battery exemption (step 6 in [Set up](#set-up)). Without it, Android allows a delay of 10 minutes or more.

**The app asks for the permission again.**
Android removes the permission when you uninstall the app. Run the command from step 3 again.

**I want to turn everything off from a computer.**

```bash
adb shell settings put secure reduce_bright_colors_activated 0
```

## Limits

- The lowest light level is set by the phone. Night Dim cannot go below the phone's own limit for Extra dim.
- Extra dim lowers the light of every colour. It is not a blue light filter. You can use the phone's night light with it.
- Phone makers change Android. A phone can pass the check and still behave differently. The first-run test exists for that reason.
- Android does not let an app read the Extra dim settings. If you also switch Extra dim from the phone's own settings, Night Dim does not see that change, and its switch can need one extra tap.

## Build

You need JDK 17 or later and the Android SDK.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug app is written to `app/build/outputs/apk/debug/`. See [CONTRIBUTING.md](CONTRIBUTING.md) for the layout of the code and for release builds.

## License

[MIT](LICENSE)
