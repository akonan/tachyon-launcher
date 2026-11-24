#!/usr/bin/env bash
# Install the launcher on an EMULATOR, make it HOME, and print startup timings.
#
#   SERIAL=emulator-5580 scripts/smoke-emulator.sh            # release build (default)
#   SERIAL=emulator-5580 BUILD=debug scripts/smoke-emulator.sh
#   RUNS=10 COMPILE=speed scripts/smoke-emulator.sh            # compile filter after install
#
# Uses scripts/lib/device.sh: only the palma-api36 emulator, never the real Tachyon or another AVD.
# Cold start = launcher force-stopped while Settings is on top, then the HOME intent with
# `am start -W` (TotalTime). HOME resume = Settings on top, launcher alive, HOME intent.
set -euo pipefail
cd "$(dirname "$0")/.."

BUILD="${BUILD:-release}"
RUNS="${RUNS:-7}"
COMPILE="${COMPILE:-}"
PKG=io.github.akonan.tachyon

# Same selection as perf.sh: the palma-api36 AVD only (started headless if needed). SERIAL is
# accepted as an alias of ANDROID_SERIAL; any other AVD is refused unless ALLOW_OTHER_AVD=1.
if [[ -n "${SERIAL:-}" ]]; then export ANDROID_SERIAL="$SERIAL"; fi
unset PERF_TARGET
# shellcheck source=lib/device.sh
source scripts/lib/device.sh
select_device || exit 2
trap stop_emulator_if_started EXIT
A=("${ADB[@]}")

task=assembleRelease; apk=app/build/outputs/apk/release/app-release.apk
if [[ "$BUILD" == debug ]]; then task=assembleDebug; apk=app/build/outputs/apk/debug/app-debug.apk; fi
./gradlew -q --console=plain ":app:$task" 2>&1 | grep -vE "SDK XML|This can happen" || true

"${A[@]}" install -r "$apk" >/dev/null
"${A[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  "${A[@]}" shell settings put global "$k" 0
done
if [[ -n "$COMPILE" ]]; then "${A[@]}" shell cmd package compile -f -m "$COMPILE" "$PKG" >/dev/null; fi
echo "serial=$SERIAL build=$BUILD apk=$(stat -c %s "$apk") bytes compile=${COMPILE:-install-default}"

median() { sort -n | awk '{a[NR]=$1} END {if (NR==0) print "n/a"; else print a[int((NR+1)/2)]}'; }

cold=()
for _ in $(seq "$RUNS"); do
  "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null
  sleep 1
  "${A[@]}" shell am force-stop "$PKG"
  sleep 1
  t=$("${A[@]}" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME | awk '/TotalTime/ {print $2}')
  cold+=("$t")
done
hot=()
for _ in $(seq "$RUNS"); do
  "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null
  sleep 1
  t=$("${A[@]}" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME | awk '/TotalTime/ {print $2}')
  hot+=("$t")
done
echo "cold start TotalTime ms: ${cold[*]}  median $(printf '%s\n' "${cold[@]}" | median)"
echo "HOME resume TotalTime ms: ${hot[*]}  median $(printf '%s\n' "${hot[@]}" | median)"
"${A[@]}" shell dumpsys meminfo "$PKG" | awk '/Java Heap:|Native Heap:|TOTAL PSS:/ {print "mem: " $0}' | sed 's/  */ /g'
