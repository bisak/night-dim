# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] - 2026-12-19

### Added

- Fixed times. "Turns on" and "Turns off" can each follow the sun or use a clock time that you choose. With two fixed times the app needs no location.
- `on_time` and `off_time` options for configuration over adb.

### Changed

- Each schedule row opens a picker. The minus and plus buttons are gone.
- The offset from sunset or sunrise can be up to 3 hours. It was 2 hours.
- After a time zone change, the app applies the schedule's current state again.

## [1.0.0] - 2026-12-19

### Added

- Switch for Android's Extra dim, with a strength control.
- Schedule that turns Extra dim on at sunset and off at sunrise, with an offset of up to 2 hours for each.
- Sunrise and sunset calculated on the phone from coordinates. "Use my location" fills them in.
- Quick Settings tile.
- Check for phones without Extra dim. The app changes nothing on such a phone.
- First-run test that darkens the screen for 5 seconds and switches back by itself. The schedule starts only after you confirm the test.
- Setup screen with the adb permission command.
- Configuration over adb.

[1.1.0]: https://github.com/bisak/night-dim/releases/tag/v1.1.0
[1.0.0]: https://github.com/bisak/night-dim/releases/tag/v1.0.0
