#!/usr/bin/env bash
# Device hooks for the Boox Palma 2 Pro (Android 15, e-ink). A REAL, PERSONAL PHONE.
#
# Called by the harness (lib/device.py) as:
#   SERIAL=<adb serial> ADB=<adb> DRY_RUN=0|1 REAL_DEVICE=0|1 BENCH_SESSION=<name> \
#   BENCH_LAUNCHER_PKGS="<pkg> ..." BENCH_LAUNCHER_APKS="<pkg>=<sha256> ..." \
#   [DEVICE_CONF=<file>] [DEVICE_NOTE=<text>] bash devices/boox-palma2pro.sh <action> [pkg ...]
#
# actions
#   preflight          refuse unless --real-device, the serial is configured in boox-palma2pro.conf,
#                      the model matches, battery/charging/temperature/screen/keyguard/storage are OK,
#                      Tachyon is installed, and no benchmarked launcher would replace an owner install.
#                      Read-only. In dry-run the problems are printed as "would refuse" instead.
#   info               JSON on stdout: build, SoC, battery, thermal, stay-awake, rotation, e-ink
#                      refresh state (best effort from settings/props, plus the owner's DEVICE_NOTE).
#   prep               snapshot the package list and original settings (private state dir), then:
#                      stay awake while plugged in, portrait rotation lock, wake. Logs every change.
#   post_install pkg.. Boox may disable newly installed apps (enabled=2/3/4, lastDisabledCaller com.onyx):
#                      "pm enable --user 0 <pkg>" for each disabled one, verified. Logs it.
#   restore            Tachyon as HOME (verified), uninstall exactly what this run installed (bench.stub.*
#                      and benchmarked launchers absent at prep), restore stay-awake and rotation, list
#                      everything, log it.
#
# Every change is appended, with its undo command, to the owner's private change log
# ~/tachyon/changes.log at run time (never in dry-run). Original values and package snapshots go to
# ~/.local/state/launcher-bench/boox-palma2pro/<session>/ (private, outside the repo).
# Never touched: network, package verifier, accessibility services, Boox freeze/refresh settings,
# NaviBall, keyboard, animation scales (the harness sets and restores those itself; logged here).
set -euo pipefail
umask 077
HERE="$(cd "$(dirname "$0")" && pwd)"
CONF="${DEVICE_CONF:-$HERE/boox-palma2pro.conf}"
TACHYON_PKG=io.github.akonan.tachyon
TACHYON_HOME=io.github.akonan.tachyon/.LauncherActivity
TACHYON_HOME_FULL=io.github.akonan.tachyon/io.github.akonan.tachyon.LauncherActivity
EXPECTED_MODEL=Palma2_Pro_C
CHANGELOG="$HOME/tachyon/changes.log"
SESSION="${BENCH_SESSION:-nosession}"
STATE="$HOME/.local/state/launcher-bench/boox-palma2pro/$SESSION"
DRY="${DRY_RUN:-0}"
A=("$ADB" -s "$SERIAL")
HOME_Q="-a android.intent.action.MAIN -c android.intent.category.HOME"

say() { echo "boox-palma2pro: $*" >&2; }
die() { echo "boox-palma2pro: REFUSING: $*" >&2; exit 3; }
# read-only query; also runs in dry-run (a fake serial just returns nothing)
q() { "${A[@]}" shell "$@" 2>/dev/null | tr -d '\r' || true; }
# state-changing command; printed instead of run in dry-run
mut() {
  if [[ "$DRY" == 1 ]]; then echo "DRY-RUN: ${A[*]} shell $*" >&2; return 0; fi
  # never abort on a failed command: every caller verifies by reading the state back, and restore
  # must get through all of its steps
  "${A[@]}" shell "$@" 2>&1 | tr -d '\r' || say "WARNING: command returned non-zero: $*"
}
# grep that is not an error when nothing matches (set -e + pipefail)
g() { grep "$@" || true; }
serial_tag() { printf '%s' "$SERIAL" | sha256sum | cut -c1-12; }
# chlog <what changed> <undo command>: one line in the owner's change log
chlog() {
  local line
  line="$(date -Iseconds) launcher-bench session $SESSION (Boox serial sha256:$(serial_tag)): $1; undo: $2"
  if [[ "$DRY" == 1 ]]; then echo "DRY-RUN: would append to $CHANGELOG: $line" >&2; return 0; fi
  mkdir -p "$(dirname "$CHANGELOG")"
  (umask 077; printf '%s\n' "$line" >>"$CHANGELOG")
}
resolved_home() { q cmd package resolve-activity --brief $HOME_Q | tail -1 | tr -d ' '; }
setting() { q settings get "$1" "$2" | tail -1; }
load_conf() {
  [[ -f "$CONF" ]] || die "no device config $CONF (copy devices/boox-palma2pro.conf.example, fill BOOX_SERIALS; it is gitignored)"
  BOOX_SERIALS="" BOOX_SERIALNO="" MIN_BATTERY=50 MAX_BATTERY_TEMP_C=40 MIN_FREE_MB=1500
  # shellcheck disable=SC1090
  source "$CONF"
}

preflight() {
  # 1. identity, before any adb traffic
  [[ "${REAL_DEVICE:-0}" == 1 ]] || die "--real-device was not given"
  [[ "$SERIAL" != emulator-* ]] || die "$SERIAL is an emulator; this profile is only for the physical Boox Palma 2 Pro"
  load_conf
  local s ok=0
  for s in $BOOX_SERIALS; do [[ "$s" == "$SERIAL" ]] && ok=1; done
  ((ok)) || die "serial $SERIAL is not one of BOOX_SERIALS in $CONF"
  [[ -n "${DEVICE_NOTE:-}" ]] || die "DEVICE_NOTE is empty: record the current e-ink refresh mode (Control Center) and full-refresh setting, e.g. DEVICE_NOTE='refresh=Balanced; full refresh 15 taps'"

  # 2. device state (read-only)
  local probs=() warns=() v
  [[ "$("${A[@]}" get-state 2>/dev/null || true)" == device ]] || probs+=("adb get-state is not 'device' (unauthorized, offline or absent)")
  v="$(q getprop ro.product.model)"; [[ "$v" == "$EXPECTED_MODEL" ]] || probs+=("model '$v' != $EXPECTED_MODEL")
  if [[ -n "$BOOX_SERIALNO" ]]; then
    v="$(q getprop ro.serialno)"; [[ "$v" == "$BOOX_SERIALNO" ]] || probs+=("ro.serialno does not match BOOX_SERIALNO")
  fi
  [[ "$(q getprop sys.boot_completed)" == 1 ]] || probs+=("not booted (sys.boot_completed != 1)")
  local bat level temp plugged
  bat="$(q dumpsys battery)"
  level="$(sed -nE 's/^ *level: ([0-9]+).*/\1/p' <<<"$bat" | head -1)"
  temp="$(sed -nE 's/^ *temperature: ([0-9]+).*/\1/p' <<<"$bat" | head -1)"
  plugged="$(grep -cE '^ *(AC|USB|Wireless|Dock) powered: true' <<<"$bat" || true)"
  [[ "${plugged:-0}" -ge 1 ]] || probs+=("not charging: plug in a charger (stay-awake only holds while plugged in)")
  [[ -n "$level" && "$level" -ge "$MIN_BATTERY" ]] || probs+=("battery ${level:-?}% < ${MIN_BATTERY}%")
  [[ -n "$temp" && "$temp" -lt $((MAX_BATTERY_TEMP_C * 10)) ]] || probs+=("battery temperature ${temp:-?} (tenths of C) >= ${MAX_BATTERY_TEMP_C}C or unknown")
  local pw
  pw="$(q dumpsys power)"
  grep -q 'mWakefulness=Awake' <<<"$pw" || probs+=("screen is not on (mWakefulness != Awake): wake the phone")
  if q dumpsys activity activities | grep -qiE 'keyguardShowing=true'; then
    probs+=("keyguard (lock screen) is showing: unlock the phone; the harness cannot and will not enter a PIN")
  fi
  local stay; stay="$(setting global stay_on_while_plugged_in)"
  warns+=("stay_on_while_plugged_in=${stay:-?} (prep sets 7 = stay awake on AC/USB/wireless, restore puts ${stay:-?} back); screen_off_timeout=$(setting system screen_off_timeout)")
  [[ -n "$(q pm path "$TACHYON_PKG")" ]] || probs+=("Tachyon ($TACHYON_PKG) is not installed: the run must end with Tachyon as HOME")
  local free; free="$(q df -k /data | tail -1 | awk '{print $4}')"
  [[ -n "$free" && "$free" -ge $((MIN_FREE_MB * 1024)) ]] || probs+=("free space on /data ${free:-?} kB < ${MIN_FREE_MB} MB")
  [[ -n "$(q 'command -v atrace')" ]] || probs+=("atrace is not available to the shell user (HOME and search metrics need it)")
  [[ "$(q '[ -w /sys/kernel/tracing/trace_marker ] && echo w')" == w ]] || warns+=("/sys/kernel/tracing/trace_marker not writable by shell: HOME/search rows will fail with 'trace marker missing'; run the smoke session first")
  [[ "$(setting global verifier_verify_adb_installs)" != 1 ]] || warns+=("verifier_verify_adb_installs=1: Play Protect may prompt on adb installs (152 stubs); left unchanged, watch the screen during setup")
  warns+=("current HOME: $(resolved_home) (restore ends with $TACHYON_HOME)")
  # 3. never replace or remove an owner install
  local pa pkg sha have
  for pa in ${BENCH_LAUNCHER_APKS:-}; do
    pkg="${pa%%=*}"; sha="${pa#*=}"
    have="$(q pm path "$pkg" | sed -n 's/^package://p' | head -1)"
    [[ -n "$have" ]] || continue
    v="$(q sha256sum "$have" | awk '{print $1}')"
    if [[ "$v" != "$sha" ]]; then
      probs+=("$pkg is already installed on the phone with a different APK (sha256 ${v:0:16} vs ${sha:0:16}); the harness will not replace or uninstall an owner install: drop it from --launchers, or update it yourself first")
    else
      warns+=("$pkg already installed with the identical APK: reused, NOT uninstalled at the end")
    fi
  done
  local leftover; leftover="$(q pm list packages bench.stub | grep -c '^package:' || true)"
  [[ "${leftover:-0}" -eq 0 ]] || warns+=("$leftover bench.stub.* packages left from an earlier run: they are reused and uninstalled at the end")
  local w; for w in "${warns[@]}"; do say "note: $w"; done
  if ((${#probs[@]})); then
    for w in "${probs[@]}"; do
      if [[ "$DRY" == 1 ]]; then say "DRY-RUN: would refuse: $w"; else say "problem: $w"; fi
    done
    [[ "$DRY" == 1 ]] || die "${#probs[@]} pre-flight problem(s) above"
  fi
  say "pre-flight done (battery ${level:-?}%, plugged=${plugged:-0}, temp ${temp:-?})"
}

info() {
  local bat thermal refresh_settings refresh_props
  bat="$(q dumpsys battery)"
  thermal="$(q dumpsys thermalservice | g -m1 -E 'Thermal Status')"
  refresh_settings="$(for ns in system global secure; do q settings list "$ns" | g -iE 'refresh|epd|eink|e_ink|waveform|onyx|boox' | sed "s/^/$ns:/"; done | head -80)"
  refresh_props="$(q getprop | g -iE 'epd|eink|waveform|refresh|onyx' | head -60)"
  python3 -I - "$bat" "$thermal" "$refresh_settings" "$refresh_props" \
    "$(q getprop ro.build.display.id)" "$(q getprop ro.soc.model)" "$(q getprop ro.board.platform)" \
    "$(q cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor)" "$(q dumpsys display | g -m1 -oE 'renderFrameRate [0-9.]+|mRefreshRate=[0-9.]+|fps=[0-9.]+')" \
    "$(setting global stay_on_while_plugged_in)" "$(setting system screen_off_timeout)" \
    "$(setting system accelerometer_rotation)" "$(setting system user_rotation)" "${DEVICE_NOTE:-}" <<'PY'
import json, re, sys
a = sys.argv[1:]
bat = {k.strip(): v.strip() for k, v in (l.split(":", 1) for l in a[0].splitlines() if ":" in l)}
def kv(text):
    out = {}
    for l in text.splitlines():
        if "=" in l:
            k, v = l.split("=", 1)
            out[k.strip()] = v.strip()
        elif l.strip():
            m = re.match(r"\[(.+?)\]: \[(.*)\]", l.strip())
            if m:
                out[m.group(1)] = m.group(2)
    return out
print(json.dumps({
    "kind": "device", "profile": "boox-palma2pro", "display": "e-ink (EPD)",
    "build_display_id": a[4], "soc_model": a[5], "board_platform": a[6], "cpu0_governor": a[7] or None,
    "display_rate_hint": a[8] or None,
    "battery": {k: bat.get(k) for k in ("level", "temperature", "status", "AC powered", "USB powered", "Wireless powered", "health")},
    "thermal_status": a[1] or None,
    "stay_on_while_plugged_in": a[9], "screen_off_timeout": a[10],
    "accelerometer_rotation": a[11], "user_rotation": a[12],
    "eink": {
        "owner_note": a[13],
        "settings_matches": kv(a[2]), "prop_matches": kv(a[3]),
        "source": "best effort: Boox keeps its refresh mode in its own apps; settings/props whose names match refresh|epd|eink|waveform|onyx|boox, plus the owner's DEVICE_NOTE read from Control Center before the run",
        "frame_metrics_caveat": "all timings end when Android reports the frame drawn/presented (am start -W, launching: slice, transition end); the EPD waveform that physically changes the panel (roughly 120-450 ms by refresh mode) is NOT included, and gfxinfo frame times describe render cost, not visible smoothness",
    },
}))
PY
}

prep() {
  [[ "${REAL_DEVICE:-0}" == 1 ]] || die "--real-device was not given"
  local stay rot urot anim h
  stay="$(setting global stay_on_while_plugged_in)"; rot="$(setting system accelerometer_rotation)"; urot="$(setting system user_rotation)"
  anim="$(for k in window_animation_scale transition_animation_scale animator_duration_scale; do printf '%s=%s ' "$k" "$(setting global $k)"; done)"
  h="$(resolved_home)"
  if [[ "$DRY" == 1 ]]; then
    say "DRY-RUN: would save package list and originals (stay_on=$stay rotation=$rot/$urot $anim home=$h) to $STATE/"
  else
    [[ ! -e "$STATE/packages.before" ]] || die "$STATE already exists: a session name is used once"
    (umask 077; mkdir -p "$STATE")
    q pm list packages --user 0 | sed -n 's/^package://p' | sort >"$STATE/packages.before"
    [[ -s "$STATE/packages.before" ]] || die "could not read the package list"
    printf 'ORIG_STAY=%q\nORIG_ROT=%q\nORIG_UROT=%q\nORIG_HOME=%q\nORIG_ANIM=%q\n' "$stay" "$rot" "$urot" "$h" "$anim" >"$STATE/orig.env"
  fi
  chlog "harness will switch HOME between benchmarked launchers (original HOME $h) and end with Tachyon" \
        "adb -s $SERIAL shell cmd package set-home-activity ${h:-<original>}"
  chlog "harness sets global animation scales per block and restores the originals at the end ($anim)" \
        "adb -s $SERIAL shell settings put global window_animation_scale <orig> (and transition_animation_scale, animator_duration_scale; originals listed here)"
  mut settings put global stay_on_while_plugged_in 7 >/dev/null
  chlog "stay_on_while_plugged_in ${stay:-?} -> 7 (screen stays on while charging)" "adb -s $SERIAL shell settings put global stay_on_while_plugged_in ${stay:-0}"
  mut settings put system accelerometer_rotation 0 >/dev/null
  mut settings put system user_rotation 0 >/dev/null
  chlog "rotation locked to portrait: accelerometer_rotation ${rot:-?} -> 0, user_rotation ${urot:-?} -> 0" \
        "adb -s $SERIAL shell settings put system accelerometer_rotation ${rot:-1}; adb -s $SERIAL shell settings put system user_rotation ${urot:-0}"
  mut input keyevent KEYCODE_WAKEUP >/dev/null
}

post_install() {
  (($#)) || return 0
  local disabled p stubs=0 enable_cmd="" n=0 after
  for p in "$@"; do [[ "$p" == bench.stub.* ]] && stubs=$((stubs + 1)); done
  for p in "$@"; do
    [[ "$p" == bench.stub.* ]] && continue
    chlog "installed $p (benchmark launcher, absent before this run)" "adb -s $SERIAL uninstall $p (restore does this)"
  done
  ((stubs == 0)) || chlog "installed $stubs bench.stub.* stub apps (no code, test labels)" "adb -s $SERIAL uninstall <each bench.stub.* package> (restore does this)"
  disabled=" $(q pm list packages -d --user 0 | sed -n 's/^package://p' | tr '\n' ' ') "
  for p in "$@"; do
    if [[ "$disabled" == *" $p "* ]]; then enable_cmd+="pm enable --user 0 $p >/dev/null; "; n=$((n + 1)); fi
  done
  if ((n)); then
    mut "$enable_cmd" >/dev/null
    if [[ "$DRY" != 1 ]]; then
      after=" $(q pm list packages -d --user 0 | sed -n 's/^package://p' | tr '\n' ' ') "
      for p in "$@"; do [[ "$after" != *" $p "* ]] || die "$p is still disabled after pm enable (Boox App Freeze?)"; done
    fi
    chlog "pm enable --user 0 for $n just-installed package(s) Boox had disabled on install (enabled=2/3/4): $(tr ';' '\n' <<<"$enable_cmd" | awk '{print $5}' | tr '\n' ' ')" \
          "adb -s $SERIAL shell pm disable-user --user 0 <pkg> (moot: restore uninstalls them)"
    say "enabled $n package(s) that Boox disabled on install"
  elif [[ "$DRY" == 1 ]]; then
    say "DRY-RUN: would 'pm enable --user 0' any of [$*] that 'pm list packages -d' shows disabled (Boox enabled=3 on install)"
  fi
}

restore() {
  local ORIG_STAY="" ORIG_ROT="" ORIG_UROT="" ORIG_HOME="" ORIG_ANIM="" have_state=0 p
  if [[ -f "$STATE/orig.env" ]]; then
    # shellcheck disable=SC1091
    source "$STATE/orig.env"; have_state=1
  else
    say "no prep state at $STATE/ (prep did not run or dry-run): settings cannot be restored from it"
  fi
  # 1. Tachyon as HOME, verified
  mut cmd package set-home-activity "$TACHYON_HOME" >/dev/null
  if [[ "$DRY" != 1 ]]; then
    local h; h="$(resolved_home)"
    [[ "$h" == "$TACHYON_HOME" || "$h" == "$TACHYON_HOME_FULL" ]] || say "WARNING: HOME resolves to '$h', not Tachyon: fix by hand: adb -s $SERIAL shell cmd package set-home-activity $TACHYON_HOME"
  fi
  chlog "HOME set to Tachyon ($TACHYON_HOME) at the end of the run (original before the run: ${ORIG_HOME:-unknown})" \
        "adb -s $SERIAL shell cmd package set-home-activity ${ORIG_HOME:-<original>}"
  # 2. uninstall what this run installed: all bench.stub.*, and benchmark launchers absent at prep
  local now remove=() kept=() other=()
  now="$(q pm list packages --user 0 | sed -n 's/^package://p' | sort)"
  for p in $now; do [[ "$p" == bench.stub.* ]] && remove+=("$p"); done
  for p in ${BENCH_LAUNCHER_PKGS:-}; do
    [[ "$p" == "$TACHYON_PKG" ]] && continue
    grep -qxF "$p" <<<"$now" || continue
    if ((have_state)) && ! grep -qxF "$p" "$STATE/packages.before"; then remove+=("$p"); else kept+=("$p"); fi
  done
  if ((have_state)); then
    for p in $(comm -13 "$STATE/packages.before" <(printf '%s\n' "$now")); do
      [[ " ${remove[*]} " == *" $p "* ]] || other+=("$p")
    done
  fi
  if ((${#remove[@]})); then
    if [[ "$DRY" != 1 ]]; then
      printf '%s\n' "${remove[@]}" >"$STATE/uninstalled.txt"
      local cmd="" left
      for p in "${remove[@]}"; do cmd+="pm uninstall $p >/dev/null; "; done
      mut "$cmd" >/dev/null
      left="$(q pm list packages --user 0 | sed -n 's/^package://p' | grep -xF -f <(printf '%s\n' "${remove[@]}") || true)"
      [[ -z "$left" ]] || say "WARNING: still installed after uninstall: $left"
    else
      say "DRY-RUN: would uninstall ${#remove[@]} package(s)"
    fi
    local launchers_removed; launchers_removed="$(printf '%s\n' "${remove[@]}" | grep -v '^bench\.stub\.' | tr '\n' ' ' || true)"
    chlog "uninstalled what this run installed: $(printf '%s\n' "${remove[@]}" | grep -c '^bench\.stub\.' || true) bench.stub.* apps and launchers [${launchers_removed% }] (list: $STATE/uninstalled.txt)" \
          "reinstall from launcher-bench cache/apks/<pkg>/ with adb -s $SERIAL install <apk> (benchmark-only data is gone)"
    say "uninstalled (installed by this run): ${remove[*]}"
  else
    say "nothing to uninstall"
  fi
  ((${#kept[@]} == 0)) || say "left installed (present before this run, owner's): ${kept[*]}"
  ((${#other[@]} == 0)) || say "new packages NOT installed by the harness (left alone, check them): ${other[*]}"
  # 3. settings back to their originals
  if ((have_state)); then
    mut settings put global stay_on_while_plugged_in "${ORIG_STAY:-0}" >/dev/null
    chlog "stay_on_while_plugged_in 7 -> ${ORIG_STAY:-0} (restored)" "adb -s $SERIAL shell settings put global stay_on_while_plugged_in 7"
    mut settings put system user_rotation "${ORIG_UROT:-0}" >/dev/null
    mut settings put system accelerometer_rotation "${ORIG_ROT:-1}" >/dev/null
    chlog "rotation restored: accelerometer_rotation 0 -> ${ORIG_ROT:-1}, user_rotation 0 -> ${ORIG_UROT:-0}" \
          "adb -s $SERIAL shell settings put system accelerometer_rotation 0"
    local cur; cur="$(for k in window_animation_scale transition_animation_scale animator_duration_scale; do printf '%s=%s ' "$k" "$(setting global $k)"; done)"
    [[ "$DRY" == 1 || "$cur" == "$ORIG_ANIM" ]] || say "WARNING: animation scales now '$cur', originally '$ORIG_ANIM'"
  fi
  say "restore done; Tachyon is HOME; change log: $CHANGELOG"
}

case "${1:-}" in
  preflight) preflight ;;
  info) info ;;
  prep) prep ;;
  post_install) shift; post_install "$@" ;;
  restore) restore ;;
  *) echo "usage: $0 preflight|info|prep|post_install <pkg>...|restore" >&2; exit 2 ;;
esac
