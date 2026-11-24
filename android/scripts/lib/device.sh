# shellcheck shell=bash
# Device selection for the perf/test scripts. Sourced, not executed.
#
# Default: the dedicated emulator AVD "palma-api36" (headless). Every adb call uses -s <serial>.
# Device runs need BOTH  PERF_TARGET=device  and an explicit  ANDROID_SERIAL=<serial>;
# the scripts never pick a physical device on their own.
#
# An ANDROID_SERIAL=emulator-NNNN must run the palma-api36 AVD unless ALLOW_OTHER_AVD=1.
#
# Exports: SERIAL, TARGET (emulator|device), ADB (array: adb -s SERIAL), STARTED_EMULATOR (0/1).

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ADB_BIN="$SDK/platform-tools/adb"
AVD_NAME="${AVD_NAME:-palma-api36}"
EMU_PORT="${EMU_PORT:-5580}"
STARTED_EMULATOR=0
TARGET="${PERF_TARGET:-emulator}"

_avd_of() { "$ADB_BIN" -s "$1" emu avd name 2>/dev/null | head -1 | tr -d '\r'; }

_find_tachyon_emulator() {
  local s
  for s in $("$ADB_BIN" devices | awk '$1 ~ /^emulator-[0-9]+$/ && $2 == "device" {print $1}'); do
    if [[ "$(_avd_of "$s")" == "$AVD_NAME" ]]; then echo "$s"; return 0; fi
  done
  return 1
}

_create_avd() {
  local img="system-images;android-36;google_apis;x86_64"
  local mgr="$SDK/cmdline-tools/latest/bin/avdmanager"
  [[ -x "$mgr" ]] || { echo "avdmanager not found; create AVD $AVD_NAME (824x1648, density 300) manually" >&2; return 1; }
  echo "creating AVD $AVD_NAME from $img" >&2
  echo no | "$mgr" create avd -n "$AVD_NAME" -k "$img" >/dev/null
  local cfg="$HOME/.android/avd/$AVD_NAME.avd/config.ini"
  sed -i -e '/^hw.lcd.width=/d' -e '/^hw.lcd.height=/d' -e '/^hw.lcd.density=/d' "$cfg"
  printf 'hw.lcd.width=824\nhw.lcd.height=1648\nhw.lcd.density=300\nhw.keyboard=yes\n' >>"$cfg"
}

_start_emulator() {
  if ! "$SDK/emulator/emulator" -list-avds | grep -qx "$AVD_NAME"; then _create_avd || return 1; fi
  if "$ADB_BIN" devices | grep -q "^emulator-$EMU_PORT\b"; then
    echo "port $EMU_PORT is taken by another emulator; set EMU_PORT" >&2; return 1
  fi
  echo "starting emulator $AVD_NAME on port $EMU_PORT (headless)" >&2
  local log="${PERF_OUT:-build}/emulator.log"
  mkdir -p "$(dirname "$log")"
  nohup "$SDK/emulator/emulator" -avd "$AVD_NAME" -port "$EMU_PORT" -no-window -no-audio -no-boot-anim \
    -gpu swiftshader_indirect -no-snapshot-save >"$log" 2>&1 &
  EMULATOR_PID=$!
  STARTED_EMULATOR=1
  local s="emulator-$EMU_PORT" i
  for i in $(seq 1 180); do
    if [[ "$("$ADB_BIN" -s "$s" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then
      SERIAL="$s"; return 0
    fi
    sleep 2
  done
  echo "emulator did not boot in 6 min (log: $log)" >&2
  return 1
}

select_device() {
  if [[ "$TARGET" == device ]]; then
    if [[ -z "${ANDROID_SERIAL:-}" ]]; then
      echo "PERF_TARGET=device needs an explicit ANDROID_SERIAL" >&2; return 2
    fi
    SERIAL="$ANDROID_SERIAL"
    if [[ "$SERIAL" =~ ^emulator- ]]; then echo "ANDROID_SERIAL=$SERIAL is an emulator; unset PERF_TARGET" >&2; return 2; fi
    "$ADB_BIN" -s "$SERIAL" get-state >/dev/null || return 2
    echo "TARGET=device serial=$SERIAL (explicitly requested)" >&2
  else
    TARGET=emulator
    if [[ -n "${ANDROID_SERIAL:-}" ]]; then
      SERIAL="$ANDROID_SERIAL"
      [[ "$SERIAL" =~ ^emulator-[0-9]+$ ]] || { echo "refusing: ANDROID_SERIAL=$SERIAL is not an emulator (use PERF_TARGET=device)" >&2; return 2; }
      # Never touch another project's emulator (e.g. sentry42-api36): the AVD must be ours.
      local avd; avd="$(_avd_of "$SERIAL")"
      if [[ "$avd" != "$AVD_NAME" && "${ALLOW_OTHER_AVD:-0}" != 1 ]]; then
        echo "refusing: $SERIAL runs AVD '${avd:-unknown}', not $AVD_NAME (set ALLOW_OTHER_AVD=1 to override)" >&2; return 2
      fi
    else
      SERIAL="$(_find_tachyon_emulator || true)"
      if [[ -z "$SERIAL" ]]; then _start_emulator || return 2; fi
    fi
    [[ "$SERIAL" =~ ^emulator-[0-9]+$ ]] || { echo "refusing non-emulator serial '$SERIAL'" >&2; return 2; }
    echo "TARGET=emulator serial=$SERIAL avd=$(_avd_of "$SERIAL")" >&2
  fi
  ADB=("$ADB_BIN" -s "$SERIAL")
  export ANDROID_SERIAL="$SERIAL" # anything else that honors it stays on this device
}

stop_emulator_if_started() {
  if [[ "$STARTED_EMULATOR" == 1 && "${KEEP_EMULATOR:-0}" != 1 ]]; then
    echo "stopping the emulator this script started ($SERIAL)" >&2
    "$ADB_BIN" -s "$SERIAL" emu kill >/dev/null 2>&1 || kill "${EMULATOR_PID:-0}" 2>/dev/null || true
  fi
}

# am instrument wrapper: prints raw output to $2 (log) and returns 0 only on "OK (n tests)".
run_instrumentation() {
  local runner="$1" log="$2"; shift 2
  "${ADB[@]}" shell am instrument -w -r "$@" "$runner" >"$log" 2>&1 || true
  grep -q '^OK (' "$log"
}
