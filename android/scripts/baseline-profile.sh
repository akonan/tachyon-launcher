#!/usr/bin/env bash
# Regenerate the Baseline + Startup Profile on the palma-api36 emulator and check it in under
# app/src/main/generated/baselineProfiles/ (baseline-prof.txt and startup-prof.txt: the startup
# rules also drive R8's DEX layout, i.e. startup classes go to classes.dex).
#
#   scripts/baseline-profile.sh        # ~4 min
#
# Uses the androidx.baselineprofile producer module (:baselineprofile) but installs and runs it
# with adb -s <emulator> instead of Gradle's connected-device tasks, so no other device is touched.
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck source=lib/device.sh
source scripts/lib/device.sh
[[ "${PERF_TARGET:-emulator}" == emulator ]] || { echo "profile generation runs on the emulator only" >&2; exit 2; }
select_device
trap stop_emulator_if_started EXIT
PKG=io.github.akonan.tachyon
mkdir -p build/baseline-profile

if ! ./gradlew --console=plain -q :app:assembleNonMinifiedRelease :baselineprofile:assembleNonMinifiedRelease >build/baseline-profile/gradle.log 2>&1; then
  grep -vE "SDK XML version|This can happen" build/baseline-profile/gradle.log; exit 1
fi
"${ADB[@]}" install -r app/build/outputs/apk/nonMinifiedRelease/app-nonMinifiedRelease.apk >/dev/null
"${ADB[@]}" install -r baselineprofile/build/outputs/apk/nonMinifiedRelease/baselineprofile-nonMinifiedRelease.apk >/dev/null
"${ADB[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
"${ADB[@]}" shell pm grant com.google.android.youtube android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
MEDIA=/sdcard/Android/media/$PKG.baselineprofile
"${ADB[@]}" shell rm -rf "$MEDIA"
if ! run_instrumentation "$PKG.baselineprofile/androidx.test.runner.AndroidJUnitRunner" build/baseline-profile/run.log \
  -e androidx.benchmark.suppressErrors EMULATOR -e class io.github.akonan.tachyon.baselineprofile.BaselineProfileGenerator; then
  tail -30 build/baseline-profile/run.log; exit 1
fi
"${ADB[@]}" pull "$MEDIA/BaselineProfileGenerator_generate-startup-prof.txt" build/baseline-profile/startup-prof.txt >/dev/null
DST=app/src/main/generated/baselineProfiles
mkdir -p "$DST"
cp build/baseline-profile/startup-prof.txt "$DST/baseline-prof.txt"
cp build/baseline-profile/startup-prof.txt "$DST/startup-prof.txt"
echo "profile: $(wc -l <"$DST/baseline-prof.txt") rules ($(grep -c 'io/github/akonan/tachyon' "$DST/baseline-prof.txt") in io.github.akonan.tachyon) -> $DST"
# The nonMinifiedRelease build replaced the installed launcher; put the release build back.
./gradlew --console=plain -q :app:assembleRelease >>build/baseline-profile/gradle.log 2>&1
"${ADB[@]}" install -r app/build/outputs/apk/release/app-release.apk >/dev/null
"${ADB[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
