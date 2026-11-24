#!/usr/bin/env bash
# One command for the whole perf picture. Exits non-zero on any failed step or budget violation.
#
#   scripts/perf.sh                       # everything on the palma-api36 emulator (~35-45 min)
#   QUICK=1 scripts/perf.sh               # quick JMH, 3 iterations per macrobenchmark (~12 min)
#   SKIP_JMH=1 SKIP_STARTUP=1 SKIP_RENDER=1 scripts/perf.sh   # interactions only
#   SKIP_INSTRUMENTED=1 SKIP_MACRO=1 SKIP_ADB=1     # (any step can be skipped; it is reported as skipped)
#   SKIP_INTERACTION=1 SKIP_LOCK=1         # skip the interaction / lock-screen macrobenchmarks only
#   PROFILE=1 scripts/perf.sh             # regenerate the Baseline Profile first (scripts/baseline-profile.sh)
#   KEEP_EMULATOR=1                       # leave an emulator this script started running
#   PERF_LOCK=0|1                         # benchmarks with lockscreen.enabled (default: 1 on the emulator, 0 on a device)
#   TARGET_APK=dist/tachyon-release.apk   # benchmark another build of the launcher (A/A, before/after)
#   TRACES=1                              # also pull the Perfetto traces into build/perf/<run>/traces
#   PERF_TARGET=device ANDROID_SERIAL=<serial> scripts/perf.sh   # a real device, device budgets
#   BASELINE=olauncher scripts/perf.sh    # also measure Olauncher (F-Droid build, verified) side by
#                                         # side on the emulator (scripts/baseline-olauncher.sh); never on a device
#
# Steps: (1) :core + :app JVM tests, JMH (scripts/bench-core.sh); (2) build release, debug,
# androidTest, benchmark APKs; (3) ensure the palma-api36 emulator is up (headless, started
# only if not already running, stopped again only if this script started it); (4) instrumented
# tests and Macrobenchmarks (installed with adb -s <serial>, never Gradle connected* tasks);
# (5) perf/report.md + append perf/history.csv, compared against perf/budgets.json.
#
# The device under test ends with the release build installed as HOME, its config.json and
# keyboard restored. Emulator-only tweaks (animations off, YouTube notification permission so
# its first-run dialog does not hijack the swipe-to-launch benchmark) are never applied to a device.
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

QUICK="${QUICK:-0}"
DATE="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
SHA="$(git rev-parse --short HEAD 2>/dev/null || echo nogit)"
if [[ -n "$(git status --porcelain -- . 2>/dev/null | head -1)" ]]; then SHA="$SHA+dirty"; fi
export PERF_OUT="build/perf/$STAMP"
OUT="$PERF_OUT"
mkdir -p "$OUT" perf
: >"$OUT/steps.tsv"
: >"$OUT/metrics.tsv"
PKG=io.github.akonan.tachyon

log() { printf '\n== %s\n' "$*" >&2; }
step() { printf '%s\t%s\t%s\n' "$1" "$2" "${3:-}" >>"$OUT/steps.tsv"; echo "   -> $1: $2 ${3:-}" >&2; }
metric() { printf '%s\t%s\n' "$1" "$2" >>"$OUT/metrics.tsv"; }
gradle_q() {
  local logf="$OUT/gradle-$1.log"; shift
  if ./gradlew --console=plain -q "$@" >"$logf" 2>&1; then return 0; fi
  grep -vE "SDK XML version|This can happen when you use" "$logf" | tail -40 >&2
  return 1
}

# ---------------------------------------------------------------------------- 1. JVM tests + JMH
log "1/5 JVM tests"
if gradle_q jvm-tests :core:test :app:testDebugUnitTest; then
  read -r total failed < <(python3 -I - core/build/test-results/test app/build/test-results/testDebugUnitTest <<'PY'
import sys, glob, xml.etree.ElementTree as ET
t = f = 0
for d in sys.argv[1:]:
    for p in glob.glob(d + "/*.xml"):
        r = ET.parse(p).getroot(); t += int(r.get("tests", 0)); f += int(r.get("failures", 0)) + int(r.get("errors", 0))
print(t, f)
PY
)
  metric tests.jvm.total "$total"; metric tests.jvm.failed "$failed"
  step jvm-tests ok "$total tests"
else
  metric tests.jvm.failed 1
  step jvm-tests fail "see $OUT/gradle-jvm-tests.log"
fi

if [[ "${SKIP_JMH:-0}" == 1 ]]; then
  step jmh skip "SKIP_JMH=1"
else
  log "1/5 JMH (core, host JVM)"
  if QUICK="$QUICK" scripts/bench-core.sh >"$OUT/jmh.txt" 2>&1; then
    step jmh ok "$(tail -1 "$OUT/jmh.txt")"
  else
    step jmh fail "$(tail -1 "$OUT/jmh.txt")"
  fi
  cp core/build/results/jmh/results.csv "$OUT/jmh.csv" 2>/dev/null || true
fi

# ---------------------------------------------------------------------------- 2. build
log "2/5 build (release, debug, androidTest, benchmark)"
if gradle_q build :app:assembleRelease :app:assembleDebug :app:assembleDebugAndroidTest \
  :app:assembleBenchmark :benchmark:assembleBenchmark; then
  REL=app/build/outputs/apk/release/app-release.apk
  metric apk.releaseBytes "$(stat -c %s "$REL")"
  listing="$(unzip -l "$REL")"
  if grep -q 'assets/dexopt/baseline.prof$' <<<"$listing"; then metric apk.hasBaselineProfile 1; else metric apk.hasBaselineProfile 0; fi
  metric apk.dexFiles "$(grep -c 'classes[0-9]*\.dex$' <<<"$listing")"
  step build ok "release $(stat -c %s "$REL") B"
else
  step build fail "see $OUT/gradle-build.log"
  python3 -I scripts/perf_report.py --run-dir "$OUT" --budgets perf/budgets.json --target "${PERF_TARGET:-emulator}" \
    --sha "$SHA" --date "$DATE" --report perf/report.md --history perf/history.csv --notes docs/performance.md
  exit 1
fi

# ---------------------------------------------------------------------------- 3. device
log "3/5 device"
# shellcheck source=lib/device.sh
source scripts/lib/device.sh
if ! select_device; then
  step device fail "no device"
  python3 -I scripts/perf_report.py --run-dir "$OUT" --budgets perf/budgets.json --target "$TARGET" \
    --sha "$SHA" --date "$DATE" --report perf/report.md --history perf/history.csv --notes docs/performance.md
  exit 1
fi
step device ok "$TARGET $SERIAL"
A=("${ADB[@]}")

CFG=/sdcard/Android/data/$PKG/files/config.json
PREV_IME="$("${A[@]}" shell settings get secure default_input_method | tr -d '\r')"
HAD_CFG=0
if "${A[@]}" shell "[ -f $CFG ]"; then
  HAD_CFG=1
  "${A[@]}" shell "cp $CFG $CFG.perfbak"
  "${A[@]}" shell "rm $CFG" # benchmarks run on the bundled default config
fi
# ...with the lock-screen dashboard on (PERF_LOCK=0: off), so every budget is measured with the
# feature active. Only the lockscreen section is overridden; instrumented tests write their own.
# On a device it stays off unless PERF_LOCK=1 is given: on a Boox it points the sleep screen at
# Tachyon's image, a phone setting change that needs the owner's approval.
if [[ -z "${PERF_LOCK:-}" ]]; then PERF_LOCK=$([[ "$TARGET" == emulator ]] && echo 1 || echo 0); fi
if [[ "$PERF_LOCK" == 1 ]]; then
  "${A[@]}" push perf/fixtures/lockscreen-on.json "$CFG" >/dev/null
fi
refresh_snapshot() { # the launcher starts from an internal snapshot of config.json; resync it
  "${A[@]}" shell am broadcast -n "$PKG/.platform.CommandReceiver" -a io.github.akonan.tachyon.RELOAD_CONFIG >/dev/null 2>&1 || true
}
refresh_snapshot

cleanup() {
  log "restore"
  "${A[@]}" install -r app/build/outputs/apk/release/app-release.apk >/dev/null 2>&1 || true
  "${A[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null 2>&1 || true
  # A fresh install is uncompiled: install the bundled Baseline Profile and compile with it, so
  # the device is left in the state the benchmarks measured (not JIT-only until background dexopt).
  "${A[@]}" shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n "$PKG/androidx.profileinstaller.ProfileInstallReceiver" >/dev/null 2>&1 || true
  "${A[@]}" shell cmd package compile -f -m speed-profile "$PKG" >/dev/null 2>&1 || true
  "${A[@]}" shell rm -f /data/local/tmp/tachyon-perf-config.json >/dev/null 2>&1 || true
  if [[ "$HAD_CFG" == 1 ]]; then "${A[@]}" shell "mv $CFG.perfbak $CFG" >/dev/null 2>&1 || true
  else "${A[@]}" shell "rm -f $CFG" >/dev/null 2>&1 || true; fi
  # The lock benchmarks wrote the image; the emulator's Pictures/ is left as it was found.
  if [[ "$TARGET" == emulator && "${KEEP_LOCK_IMAGE:-0}" != 1 ]]; then "${A[@]}" shell "rm -f /sdcard/Pictures/tachyon-lockscreen.png /sdcard/Pictures/tachyon-lockscreen.next.png" >/dev/null 2>&1 || true; fi
  if [[ -n "$PREV_IME" && "$PREV_IME" != null ]]; then "${A[@]}" shell ime set "$PREV_IME" >/dev/null 2>&1 || true; fi
  "${A[@]}" shell am broadcast -a io.github.akonan.tachyon.RELOAD_CONFIG -n "$PKG/.platform.CommandReceiver" >/dev/null 2>&1 || true
  stop_emulator_if_started
}
trap cleanup EXIT

if [[ "$TARGET" == emulator ]]; then
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do
    "${A[@]}" shell settings put global "$k" 0
  done
  "${A[@]}" shell pm grant com.google.android.youtube android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
  # A real soft keyboard (Gboard) like the Palma, when the image has it.
  if "${A[@]}" shell ime list -s | grep -q com.google.android.inputmethod.latin/; then
    "${A[@]}" shell ime enable com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME >/dev/null
    "${A[@]}" shell ime set com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME >/dev/null
  fi
fi

# ---------------------------------------------------------------------------- 4a. instrumented tests
if [[ "${SKIP_INSTRUMENTED:-0}" == 1 ]]; then
  step instrumented skip "SKIP_INSTRUMENTED=1"
elif [[ "$TARGET" == device ]]; then
  step instrumented skip "not run on a device (they edit config.json and app state)"
else
  log "4/5 instrumented tests"
  "${A[@]}" install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
  "${A[@]}" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
  # The tests press HOME: Tachyon has to be the HOME app. A set-home-activity right before an emulator
  # shutdown (baseline-profile.sh, a previous run) is not always on disk at the next boot.
  "${A[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
  "${A[@]}" shell rm -f "/sdcard/Android/data/$PKG/files/frames-per-interaction.tsv" >/dev/null 2>&1
  if run_instrumentation "$PKG.test/androidx.test.runner.AndroidJUnitRunner" "$OUT/instrumented.log"; then
    n="$(sed -nE 's/^OK \(([0-9]+) tests?\)/\1/p' "$OUT/instrumented.log")"
    metric tests.instrumented.total "$n"; metric tests.instrumented.failed 0
    step instrumented ok "$n tests"
  fi
  # Frames per interaction (FramesPerInteractionTest writes it into the app's external files).
  if "${A[@]}" pull "/sdcard/Android/data/$PKG/files/frames-per-interaction.tsv" "$OUT/frames.tsv" >/dev/null 2>&1; then
    awk -F'\t' 'NR > 1 { printf "frames.%s.%s.median\t%s\nframes.%s.%s.max\t%s\ndamage.%s.%s.pct\t%s\n", $1, $2, $4, $1, $2, $5, $1, $2, $6 }' "$OUT/frames.tsv" >>"$OUT/metrics.tsv"
  fi
  if ! grep -q '^OK (' "$OUT/instrumented.log"; then
    f="$(sed -nE 's/^Tests run: ([0-9]+),  Failures: ([0-9]+).*/\2/p' "$OUT/instrumented.log")"
    metric tests.instrumented.failed "${f:-1}"
    step instrumented fail "$(grep -m1 -E '^(Tests run|INSTRUMENTATION_FAILED|Error in)' "$OUT/instrumented.log") (log $OUT/instrumented.log)"
  fi
fi

# ---------------------------------------------------------------------------- 4b. macrobenchmarks
MEDIA=/sdcard/Android/media/$PKG.benchmark
install_benchmark() {
  # Realistic user config for ConfigOverrideStartupBenchmark (copied in and removed by the test).
  "${A[@]}" push perf/fixtures/config.json /data/local/tmp/tachyon-perf-config.json >/dev/null &&
  "${A[@]}" install -r "${TARGET_APK:-app/build/outputs/apk/benchmark/app-benchmark.apk}" >/dev/null &&
    "${A[@]}" install -r benchmark/build/outputs/apk/benchmark/benchmark-benchmark.apk >/dev/null &&
    "${A[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
}
macro() { # name class [iterations]
  local name="$1" cls="$2" it="${3:-}"
  local args=(-e class "$cls")
  [[ "$TARGET" == emulator ]] && args+=(-e androidx.benchmark.suppressErrors EMULATOR)
  [[ -n "$it" ]] && args+=(-e tachyon.iterations "$it")
  [[ "$PERF_LOCK" == 1 && "$TARGET" == emulator ]] && args+=(-e tachyon.lock 1)
  "${A[@]}" shell rm -rf "$MEDIA" >/dev/null 2>&1
  local t0=$SECONDS
  if run_instrumentation "$PKG.benchmark/androidx.test.runner.AndroidJUnitRunner" "$OUT/$name.log" "${args[@]}"; then
    step "$name" ok "$(sed -nE 's/^OK \((.*)\)/\1/p' "$OUT/$name.log") in $((SECONDS - t0)) s"
  else
    step "$name" fail "$(grep -m1 -E '^(Tests run|INSTRUMENTATION_FAILED|Error in)' "$OUT/$name.log") (log $OUT/$name.log)"
  fi
  "${A[@]}" pull "$MEDIA/$PKG.benchmark-benchmarkData.json" "$OUT/$name.json" >/dev/null 2>&1 || true
  if [[ "${TRACES:-0}" == 1 ]]; then mkdir -p "$OUT/traces" && "${A[@]}" pull "$MEDIA/." "$OUT/traces/" >/dev/null 2>&1 || true; fi
}

if [[ "${SKIP_MACRO:-0}" == 1 ]]; then
  step macro-interaction skip "SKIP_MACRO=1"; step macro-render skip "SKIP_MACRO=1"; step macro-startup skip "SKIP_MACRO=1"; step macro-lock skip "SKIP_MACRO=1"
else
  log "4/5 macrobenchmarks"
  install_benchmark || step macro-install fail "install failed"
  IT=""; [[ "$QUICK" == 1 ]] && IT=3
  if [[ "${SKIP_INTERACTION:-0}" == 1 ]]; then
    step macro-interaction skip "SKIP_INTERACTION=1"
  else
    macro macro-interaction io.github.akonan.tachyon.benchmark.InteractionBenchmark "$IT"
  fi
  if [[ "${SKIP_RENDER:-0}" == 1 || "$QUICK" == 1 ]]; then
    step macro-render skip "renderer A/B skipped (QUICK or SKIP_RENDER)"
  else
    macro macro-render io.github.akonan.tachyon.benchmark.RenderModeBenchmark ""
  fi
  if [[ "${SKIP_STARTUP:-0}" == 1 ]]; then
    step macro-startup skip "SKIP_STARTUP=1"
  else
    SIT=""; [[ "$QUICK" == 1 ]] && SIT=3
    macro macro-startup io.github.akonan.tachyon.benchmark.StartupBenchmark,io.github.akonan.tachyon.benchmark.ConfigOverrideStartupBenchmark "$SIT"
  fi
  if [[ "${SKIP_LOCK:-0}" == 1 || "$PERF_LOCK" != 1 ]]; then
    step macro-lock skip "SKIP_LOCK=1 or PERF_LOCK=0"
  else
    macro macro-lock io.github.akonan.tachyon.benchmark.LockScreenBenchmark "$IT"
  fi
fi

# ---------------------------------------------------------------------------- 4c. adb timings, memory, in-app recorder
log "4/5 adb timings + memory + in-app recorder"
if [[ "${SKIP_ADB:-0}" == 1 ]]; then
  step adb skip "SKIP_ADB=1"
else
  # Profile-compiled release-equivalent build (benchmark APK is still installed unless macro was skipped).
  "${A[@]}" shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n "$PKG/androidx.profileinstaller.ProfileInstallReceiver" >/dev/null 2>&1 || true
  "${A[@]}" shell cmd package compile -f -m speed-profile "$PKG" >/dev/null 2>&1 || true
  "${A[@]}" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
  hot=()
  for _ in $(seq 1 "$([[ "$QUICK" == 1 ]] && echo 5 || echo 11)"); do
    "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null
    sleep 1
    t="$("${A[@]}" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME | awk '/TotalTime/ {print $2}' | tr -d '\r')"
    [[ -n "$t" ]] && hot+=("$t")
    sleep 0.3
  done
  med="$(printf '%s\n' "${hot[@]}" | sort -n | awk '{a[NR]=$1} END {if (NR) print a[int((NR+1)/2)]}')"
  [[ -n "$med" ]] && metric adb.homeAmStartHot.median "$med"
  sleep 1
  mem="$("${A[@]}" shell dumpsys meminfo "$PKG" | tr -d '\r')"
  heap="$(awk '/Java Heap:/ {print $3; exit}' <<<"$mem")"; [[ -n "$heap" ]] && metric adb.javaHeapKb "$heap"
  pss="$(awk '/TOTAL PSS:/ {print $3; exit}' <<<"$mem")"; [[ -n "$pss" ]] && metric adb.totalPssKb "$pss"
  "${A[@]}" shell dumpsys activity "$PKG/.LauncherActivity" 2>/dev/null | tr -d '\r' | sed -n '/Tachyon perf/,$p' >"$OUT/inapp.txt"
  "${A[@]}" shell dumpsys package dexopt 2>/dev/null | tr -d '\r' | grep -A3 "\[$PKG\]" | grep -m1 -oE 'status=[a-z-]+' | sed 's/^/dexopt /' >>"$OUT/inapp.txt" || true
  step adb ok "HOME hot am start: ${hot[*]:-none} ms"
fi

# ---------------------------------------------------------------------------- 4d. Olauncher baseline (optional)
if [[ "${BASELINE:-}" == olauncher ]]; then
  log "4/5 baseline: Olauncher (emulator only)"
  # shellcheck source=baseline-olauncher.sh
  source scripts/baseline-olauncher.sh
  baseline_olauncher || true
elif [[ -n "${BASELINE:-}" ]]; then
  step baseline fail "unknown BASELINE=${BASELINE} (only olauncher)"
fi

# ---------------------------------------------------------------------------- 5. report
log "5/5 report"
cat "$OUT"/macro-*.json >/dev/null 2>&1 || true
python3 -I scripts/perf_report.py --run-dir "$OUT" --budgets perf/budgets.json --target "$TARGET" \
  --sha "$SHA" --date "$DATE" --report perf/report.md --history perf/history.csv --notes docs/performance.md --serial "$SERIAL"
rc=$?
cp perf/report.md "$OUT/report.md"
echo "raw outputs: $ROOT/$OUT" >&2
exit $rc
