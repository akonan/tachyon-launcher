#!/usr/bin/env bash
# Olauncher baseline (emulator only), sourced by scripts/perf.sh when BASELINE=olauncher.
#
#   1. Download the official F-Droid build of Olauncher (app.olauncher, versionCode $OL_VC) into
#      build/baseline/ (cached), verify: package name and version (aapt2), APK signature and the
#      F-Droid signing certificate digest (apksigner), and size. The F-Droid repo GPG signature
#      (.asc) is checked too when gpg can find F-Droid's key (fingerprint below) in an isolated
#      keyring; otherwise that check is reported as skipped.
#   2. Install it on the emulator (never a device) and measure both launchers INTERLEAVED
#      (A,B then B,A per round) with `am start -W` TotalTime through the HOME intent:
#      cold (process killed behind Settings), warm (activity recreated, CLEAR_TASK) and hot
#      (HOME from Settings = the HOME-press path). Both are compiled the same way (speed).
#   3. Macrobenchmark BaselineLauncherBenchmark (same `launching:` slice for both; also the real
#      HOME key and a search launch) when SKIP_MACRO is not set.
#   4. Tachyon is restored as HOME and Olauncher uninstalled (KEEP_BASELINE=1 keeps it).
#
# Needs: A (adb -s <emulator> array), TARGET=emulator, OUT, metric(), step(), macro() from perf.sh.

OL_PKG=app.olauncher
OL_VC=114
OL_URL="https://f-droid.org/repo/${OL_PKG}_${OL_VC}.apk"
# F-Droid's signing certificate for its own builds (CN=FDroid, O=fdroid.org), SHA-256.
OL_CERT=53e236bb1aa87a634e71e9695bc2c5ef837d71df885ce805788fffb56dcbbabe
# F-Droid repo signing key (admin@f-droid.org) primary key fingerprint.
FDROID_GPG=37D2C98789D8311948394E3E41E7044E1DBA2E89

baseline_olauncher() {
  if [[ "$TARGET" != emulator ]]; then step baseline skip "emulator only"; return 0; fi
  local dir=build/baseline apk="build/baseline/${OL_PKG}_${OL_VC}.apk" bt
  mkdir -p "$dir"
  bt="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
  if [[ ! -s "$apk" ]]; then
    curl -fsSL -A "generic-client" -o "$apk.tmp" "$OL_URL" && curl -fsSL -A "generic-client" -o "$apk.asc" "$OL_URL.asc" && mv "$apk.tmp" "$apk" ||
      { step baseline fail "download failed: $OL_URL"; return 1; }
  fi
  local badging cert gpgres="skipped (no key)"
  badging="$("$bt/aapt2" dump badging "$apk" 2>/dev/null | head -1)"
  if [[ "$badging" != *"name='$OL_PKG'"* || "$badging" != *"versionCode='$OL_VC'"* ]]; then
    step baseline fail "unexpected package: $badging"; return 1
  fi
  cert="$("$bt/apksigner" verify --print-certs "$apk" 2>&1 | sed -nE 's/^Signer #1 certificate SHA-256 digest: ([0-9a-f]+)/\1/p')"
  if [[ "$cert" != "$OL_CERT" ]]; then step baseline fail "signer digest $cert != $OL_CERT"; return 1; fi
  if command -v gpg >/dev/null && [[ -s "$apk.asc" ]]; then
    local gh; gh="$(mktemp -d)"; chmod 700 "$gh"
    if GNUPGHOME="$gh" timeout 60 gpg -q --keyserver hkps://keys.openpgp.org --recv-keys "$FDROID_GPG" >/dev/null 2>&1; then
      if GNUPGHOME="$gh" gpg --verify "$apk.asc" "$apk" 2>&1 | grep -q 'Good signature from "F-Droid'; then gpgres="good (F-Droid $FDROID_GPG)"; else
        rm -rf "$gh"; step baseline fail "F-Droid GPG signature did not verify"; return 1; fi
    fi
    rm -rf "$gh"
  fi
  echo "verified $apk: $badging; signer sha256 $cert; gpg $gpgres" >"$OUT/baseline-verify.txt"
  "${A[@]}" install -r "$apk" >/dev/null || { step baseline fail "install failed"; return 1; }
  "${A[@]}" shell cmd package compile -f -m speed "$OL_PKG" >/dev/null 2>&1
  "${A[@]}" shell cmd package compile -f -m speed "$PKG" >/dev/null 2>&1

  local -A comp=([tachyon]="$PKG/.LauncherActivity" [olauncher]="$OL_PKG/.MainActivity")
  local -A pkgof=([tachyon]="$PKG" [olauncher]="$OL_PKG")
  local rounds; rounds=$([[ "${QUICK:-0}" == 1 ]] && echo 4 || echo 10)
  : >"$OUT/baseline-adb.tsv"
  amw() { "${A[@]}" shell am start -W "$@" | awk '/TotalTime/ {print $2}' | tr -d '\r'; }
  local r l order
  for r in $(seq 1 "$rounds"); do
    if (( r % 2 )); then order="tachyon olauncher"; else order="olauncher tachyon"; fi
    for l in $order; do
      "${A[@]}" shell cmd package set-home-activity "${comp[$l]}" >/dev/null
      # cold
      "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 0.8
      "${A[@]}" shell am force-stop "${pkgof[$l]}"; sleep 0.3
      printf '%s\tcold\t%s\n' "$l" "$(amw -a android.intent.action.MAIN -c android.intent.category.HOME -n "${comp[$l]}")" >>"$OUT/baseline-adb.tsv"
      sleep 1
      # warm (activity recreated)
      "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 0.8
      printf '%s\twarm\t%s\n' "$l" "$(amw -f 0x10008000 -a android.intent.action.MAIN -c android.intent.category.HOME -n "${comp[$l]}")" >>"$OUT/baseline-adb.tsv"
      sleep 1
      # hot (HOME from another app)
      "${A[@]}" shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 0.8
      printf '%s\thot\t%s\n' "$l" "$(amw -a android.intent.action.MAIN -c android.intent.category.HOME -n "${comp[$l]}")" >>"$OUT/baseline-adb.tsv"
      sleep 0.5
    done
  done
  python3 -I - "$OUT/baseline-adb.tsv" >>"$OUT/metrics.tsv" <<'PY'
import sys, statistics
d = {}
for line in open(sys.argv[1]):
    p = line.rstrip("\n").split("\t")
    if len(p) == 3 and p[2].strip():
        d.setdefault((p[0], p[1]), []).append(float(p[2]))
for (l, k), v in sorted(d.items()):
    print(f"baseline.adb.{l}.{k}.median\t{statistics.median(v)}")
    print(f"baseline.adb.{l}.{k}.n\t{len(v)}")
PY
  step baseline-adb ok "$rounds interleaved rounds (see $OUT/baseline-adb.tsv)"

  if [[ "${SKIP_MACRO:-0}" != 1 ]]; then
    local IT=""; [[ "${QUICK:-0}" == 1 ]] && IT=3
    macro macro-baseline io.github.akonan.tachyon.benchmark.BaselineLauncherBenchmark "$IT"
  else
    step macro-baseline skip "SKIP_MACRO=1"
  fi

  "${A[@]}" shell cmd package set-home-activity "$PKG/.LauncherActivity" >/dev/null
  if [[ "${KEEP_BASELINE:-0}" != 1 ]]; then "${A[@]}" uninstall "$OL_PKG" >/dev/null 2>&1 || true; fi
  "${A[@]}" shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null 2>&1 || true
}
