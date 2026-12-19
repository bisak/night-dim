#!/bin/sh
set -eu

package=io.github.bisak.nightdim

if [ "${1:-}" = "-h" ] || [ "${1:-}" = "--help" ]; then
    echo "Usage: scripts/setup.sh [path/to/night-dim.apk]"
    echo "Installs the app if a file is given, then grants the permission that Night Dim needs."
    echo "Set ANDROID_SERIAL to choose a phone when more than one is connected."
    exit 0
fi

if [ -n "${1:-}" ]; then
    adb install -r "$1"
fi

adb shell pm grant "$package" android.permission.WRITE_SECURE_SETTINGS
echo "Permission granted. Open Night Dim on the phone to finish the setup."
