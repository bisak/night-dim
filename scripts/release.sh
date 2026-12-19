#!/bin/sh
set -eu

cd "$(dirname "$0")/.."

if [ -z "${NIGHT_DIM_SIGNING:-}" ] && [ ! -f signing.properties ]; then
    echo "Set NIGHT_DIM_SIGNING to the path of signing.properties." >&2
    exit 1
fi

version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
./gradlew clean
./gradlew testDebugUnitTest lintRelease assembleRelease

mkdir -p build/release
apk="build/release/night-dim-$version.apk"
cp app/build/outputs/apk/release/app-release.apk "$apk"
(cd build/release && shasum -a 256 "night-dim-$version.apk" > "night-dim-$version.apk.sha256")

echo "Built $apk"
cat "$apk.sha256"
