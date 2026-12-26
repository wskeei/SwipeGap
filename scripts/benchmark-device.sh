#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
adb_bin="${ADB:-adb}"
"$adb_bin" get-state >/dev/null
bash scripts/verify-local.sh --gradlew -PswipegapPerfLab=true :app:assembleDebug :app:assembleDebugAndroidTest

package=io.github.wskeei.swipegap.perflab
apk=app/build/outputs/apk
# Abort on stale build output instead of updating the user's debug package.
grep -Fq "\"applicationId\": \"$package\"" "$apk/debug/output-metadata.json"
grep -Fq "\"applicationId\": \"$package.test\"" "$apk/androidTest/debug/output-metadata.json"
"$adb_bin" install --no-incremental -r "$apk/debug/app-debug.apk"
"$adb_bin" install --no-incremental -r "$apk/androidTest/debug/app-debug-androidTest.apk"
for round in 1 2 3; do
    echo "Round $round"
    result=$("$adb_bin" shell am instrument -w -r \
        -e class io.github.wskeei.swipegap.a11y.RuntimeDeviceReplayTest \
        "$package.test/androidx.test.runner.AndroidJUnitRunner")
    grep '^INSTRUMENTATION_STATUS: runtime=' <<<"$result"
    grep -Fq 'OK (1 test)' <<<"$result" || { echo "Device replay failed" >&2; exit 1; }
done
