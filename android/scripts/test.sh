#!/usr/bin/env bash
# Fast tests only (no emulator, no benchmarks): :core JUnit 5 + :app JVM unit tests, plus a
# compile check of the instrumented-test and benchmark APKs so they never rot.
#
#   scripts/test.sh                # ~20-40 s warm
#   INSTRUMENTED=1 scripts/test.sh # also run the instrumented tests on the palma-api36 emulator
set -euo pipefail
cd "$(dirname "$0")/.."

mkdir -p build
gradle_q() { # quiet gradle; on failure print the log (minus AGP's SDK-XML noise) and stop
  if ! ./gradlew --console=plain -q "$@" >build/gradle-test.log 2>&1; then
    grep -vE "SDK XML version|This can happen when you use" build/gradle-test.log; exit 1
  fi
}
gradle_q :core:test :app:testDebugUnitTest \
  :app:assembleDebugAndroidTest :benchmark:assembleBenchmark :baselineprofile:assembleNonMinifiedRelease
python3 -I - core/build/test-results/test app/build/test-results/testDebugUnitTest <<'PY'
import sys, glob, xml.etree.ElementTree as ET
total = fail = skip = 0
for d in sys.argv[1:]:
    for f in glob.glob(d + "/*.xml"):
        r = ET.parse(f).getroot()
        total += int(r.get("tests", 0)); fail += int(r.get("failures", 0)) + int(r.get("errors", 0)); skip += int(r.get("skipped", 0))
print(f"JVM tests: {total} run, {fail} failed, {skip} skipped")
sys.exit(1 if fail or total == 0 else 0)
PY

if [[ "${INSTRUMENTED:-0}" == 1 ]]; then
  # shellcheck source=lib/device.sh
  source scripts/lib/device.sh
  [[ "${PERF_TARGET:-emulator}" == emulator ]] || { echo "INSTRUMENTED runs on the emulator only" >&2; exit 2; }
  select_device
  trap stop_emulator_if_started EXIT
  gradle_q :app:assembleDebug
  "${ADB[@]}" install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
  "${ADB[@]}" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
  # The tests press HOME: Tachyon has to be the HOME app (perf.sh does the same).
  "${ADB[@]}" shell cmd package set-home-activity io.github.akonan.tachyon/.LauncherActivity >/dev/null
  # Same emulator state as perf.sh: animations off, and Gboard when the image has it. Several
  # tests time what happens around a launch or a return to Home and assume both.
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do
    "${ADB[@]}" shell settings put global "$k" 0
  done
  if "${ADB[@]}" shell ime list -s | grep -q com.google.android.inputmethod.latin/; then
    "${ADB[@]}" shell ime enable com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME >/dev/null
    "${ADB[@]}" shell ime set com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME >/dev/null
  fi
  mkdir -p build/perf
  # TEST_CLASS=io.github.akonan.tachyon.RendererSwitchTest (or Class#method) runs only that.
  if run_instrumentation io.github.akonan.tachyon.test/androidx.test.runner.AndroidJUnitRunner build/perf/instrumented.log ${TEST_CLASS:+-e class "$TEST_CLASS"}; then
    grep '^OK (' build/perf/instrumented.log
  else
    grep -E '^(FAILURES|Tests run|Error in|INSTRUMENTATION_FAILED)' build/perf/instrumented.log || tail -20 build/perf/instrumented.log
    exit 1
  fi
  # WI-4: the adb trigger in a cold process (launcher killed behind Settings): the receiver loads
  # config and fonts itself, renders and writes Pictures/tachyon-lockscreen.png. Emulator only.
  "${ADB[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null
  sleep 1
  "${ADB[@]}" shell am kill io.github.akonan.tachyon
  sleep 1
  if [[ -n "$("${ADB[@]}" shell pidof io.github.akonan.tachyon | tr -d '\r')" ]]; then echo "cold adb publish: launcher still running" >&2; exit 1; fi
  "${ADB[@]}" shell rm -f /sdcard/Pictures/tachyon-lockscreen.png
  out="$("${ADB[@]}" shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.PUBLISH_LOCKSCREEN | tr -d '\r')"
  if grep -q 'result=1' <<<"$out" && "${ADB[@]}" shell "[ -s /sdcard/Pictures/tachyon-lockscreen.png ]"; then
    echo "cold adb publish: ok ($(grep -o 'Lock screen [^(]*' <<<"$out" | head -1))"
  else
    echo "cold adb publish failed: $out" >&2; exit 1
  fi
  "${ADB[@]}" shell rm -f /sdcard/Pictures/tachyon-lockscreen.png
  "${ADB[@]}" shell input keyevent KEYCODE_HOME
fi
