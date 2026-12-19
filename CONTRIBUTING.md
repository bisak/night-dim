# Contributing

Bug reports, device reports and pull requests are welcome.

## Report a phone

The most useful contribution is a report of how Night Dim behaves on your phone. Use the [device report](https://github.com/bisak/night-dim/issues/new?template=device_report.yml) form.

## Build and test

You need JDK 17 or later and the Android SDK. Android Studio can open the project directly.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

This is the same command that CI runs. Lint warnings and compiler warnings fail the build.

To install a build on a connected phone and grant the permission:

```bash
scripts/setup.sh app/build/outputs/apk/debug/app-debug.apk
```

## Code layout

The app is plain Java with no dependencies. All code is in `app/src/main/java/io/github/bisak/nightdim/`.

| File | Job |
| --- | --- |
| `Sun.java` | Sunrise and sunset for a date and a place. No Android code. |
| `Timeline.java` | Which schedule event is due and when the next one is. No Android code. |
| `Schedule.java` | Sets the alarm and applies a due event. |
| `Dim.java` | The only code that writes the Extra dim settings. Every write passes its checks. |
| `EventReceiver.java` | Alarm, restart, time change and adb configuration. |
| `DimTile.java` | Quick Settings tile. |
| `MainActivity.java` | The screen. |
| `Prefs.java` | Stored options. |

## Rules for changes

- `Dim.java` must not write a setting unless the phone has Extra dim, the permission is granted and the user confirmed the first-run test. On a phone without Extra dim, a write can turn the screen black.
- Schedule logic goes in `Timeline.java` with a unit test in `app/src/test`.
- Do not add dependencies or the internet permission.
- A change to alarms needs a test on a real phone with the screen off. Phone makers change how alarms behave.

## Releases

Releases are signed on the maintainer's computer. The signing key is not in the repository and not in CI.

```bash
NIGHT_DIM_SIGNING=/path/to/signing.properties scripts/release.sh
```

`signing.properties` has the keys `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
