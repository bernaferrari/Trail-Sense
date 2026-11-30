#!/usr/bin/env bash

set -euo pipefail

repo_root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$repo_root"

adb logcat -c
touch app/emulator.log
chmod 777 app/emulator.log
adb logcat >> app/emulator.log &
logcat_pid=$!

cleanup() {
  adb shell am force-stop com.kylecorry.trail_sense.test >/dev/null 2>&1 || true
  adb shell am force-stop com.kylecorry.trail_sense >/dev/null 2>&1 || true
  kill "$logcat_pid" 2>/dev/null || true
  wait "$logcat_pid" 2>/dev/null || true
}

trap cleanup EXIT

if [[ "${TRAIL_SENSE_HIKING_SMOKE:-false}" == true ]]; then
  result=0
  shopt -s nullglob
  for test in waterpurification.ToolWaterBoilTimerTest turn_back.ToolTurnBackTest \
              whitenoise.ToolWhiteNoiseTest magnifier.ToolMagnifierTest; do
    ./scripts/emulator-integration-tests.sh "com.kylecorry.trail_sense.tools.$test" 300 || result=1
    reports=(app/build/outputs/androidTest-results/connected/debug/TEST-*.xml)
    if ((${#reports[@]})); then
      destination="app/build/reports/hiking/$test"
      mkdir -p "$destination"
      cp "${reports[@]}" "$destination/"
    fi
  done
  exit "$result"
else
  ./scripts/emulator-integration-tests.sh "" 3600
fi
