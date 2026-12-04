#!/usr/bin/env bash
set -euo pipefail

api="${1:?API level argument is required}"

./gradlew --no-daemon --stacktrace :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear dev.pocketdev

kb=$(adb shell run-as dev.pocketdev du -sk . | awk 'NR == 1 { print $1 }')
case "$kb" in
  '' | *[!0-9]*)
    echo "::error::Unable to read clean-install app data size (got '$kb')"
    exit 1
    ;;
esac
echo "M10_STORAGE_CLEAN api=${api} bytes=$((kb * 1024)) clean-install-emulator-only" \
  | tee "m10-storage-API${api}.log"

set +e
./gradlew --no-daemon --stacktrace connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.notClass=dev.pocketdev.TerminalViewModelTest,dev.pocketdev.PtyReliabilityTest \
  2>&1 | tee emulator-test.log
status=$?
set -e

adb logcat -d -s M10_BENCH:I > "m10-performance-API${api}.log" || true
exit "$status"
