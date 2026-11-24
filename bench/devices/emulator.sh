#!/usr/bin/env bash
# Device hooks for an Android Emulator (AVD). Called by the harness as:
#   SERIAL=emulator-NNNN ADB=/path/to/adb DRY_RUN=0|1 bash devices/emulator.sh info|prep|restore
# preflight -> read-only checks before anything changes (the serial check above is all an emulator needs)
# info    -> JSON on stdout (AVD name, cores, RAM, GPU mode, emulator command line)
# prep    -> device state for benchmarking (network off, stay awake, no keyguard, no verifier)
# post_install <pkg>... -> after the harness installed packages (nothing to do on an emulator)
# restore -> undo what prep changed that matters to the next user (network back on)
# A profile for a real device (devices/boox-palma2pro.sh) implements the same actions.
set -euo pipefail
[[ "$SERIAL" =~ ^emulator-[0-9]+$ ]] || { echo "emulator profile used with non-emulator serial $SERIAL" >&2; exit 2; }
A=("$ADB" -s "$SERIAL")
run() { if [[ "${DRY_RUN:-0}" == 1 ]]; then echo "DRY-RUN: ${A[*]} shell $*" >&2; else "${A[@]}" shell "$@" >/dev/null; fi; }

case "${1:-}" in
  preflight|post_install) ;;
  info)
    avd="$("${A[@]}" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)"
    path="$("${A[@]}" emu avd path 2>/dev/null | head -1 | tr -d '\r' || true)"
    cfg="${path%/}/config.ini"; [[ -f "$cfg" ]] || cfg="$HOME/.android/avd/$avd.avd/config.ini"
    get() { sed -nE "s/^$1[[:space:]]*=[[:space:]]*//p" "$cfg" 2>/dev/null | head -1; }
    port="${SERIAL#emulator-}"
    cmdline="$(ps -eo args 2>/dev/null | grep -E "qemu-system|emulator" | grep -E -- "-port $port( |$)" | grep -v grep | head -1 || true)"
    gpu_cli="$(sed -nE 's/.*-gpu ([^ ]+).*/\1/p' <<<"$cmdline")"
    snap="$(grep -oE -- '-no-snapshot-load' <<<"$cmdline" || true)"
    python3 -I -c 'import json,sys; a=sys.argv[1:]; print(json.dumps({"kind":"emulator","avd":a[0],"config":a[1],"cores":a[2],"ram_mb":a[3],"gpu_mode_config":a[4],"gpu_mode_cli":a[5] or None,"image":a[6],"cold_boot_flag":bool(a[7]),"emulator_cmdline":a[8]}))' \
      "$avd" "$cfg" "$(get hw.cpu.ncore)" "$(get hw.ramSize)" "$(get hw.gpu.mode)" "$gpu_cli" "$(get image.sysdir.1)" "$snap" "$cmdline"
    ;;
  prep)
    run svc wifi disable
    run svc data disable
    run svc power stayon true
    run input keyevent KEYCODE_WAKEUP
    run wm dismiss-keyguard
    run settings put global verifier_verify_adb_installs 0
    run settings put global package_verifier_enable 0
    run settings put secure show_ime_with_hard_keyboard 1
    ;;
  restore)
    run svc wifi enable
    run svc data enable
    ;;
  *) echo "usage: $0 preflight|info|prep|post_install <pkg>...|restore" >&2; exit 2 ;;
esac
