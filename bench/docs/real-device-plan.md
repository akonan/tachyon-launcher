# Real-device plan: Boox Palma 2 Pro

Status: **prepared, not run.** No adb command has been sent to the phone for this plan. Everything
below was checked only with `--dry-run` against a fake serial (`FAKE-BOOX-0001`, log in
`logs/dry-boox-1.txt`) and with the device profile running against a mock `adb`.

Goal: check whether the emulator results (session `full-1-combined`, palma-api36, x86_64,
`swiftshader_indirect`) carry over to the phone the launcher is built for. The question is not
"how fast is the Palma" but "does the emulator ranking and the size of the gaps still hold on
e-ink". A reduced matrix is enough for that.

## What the phone is (observed 2026-11-12/13)

- Boox Palma 2 Pro, model `Palma2_Pro_C`, Android 15 (API 35), 824x1648 at density 300. This is
  the same geometry as the palma-api36 AVD, so the adapters' screen-fraction taps keep their
  targets.
- Global animation scales are already `0.0`. The screen-off timeout is 300000 ms. Auto-rotation is
  on, and the phone has been seen in landscape.
- Boox disables new installs for user 0 (`enabled=3`, `lastDisabledCaller: com.onyx`) when
  "Freeze new apps" is on. The owner turned that setting OFF on 2026-11-13. The profile still checks
  every install, because a frozen app can be disabled again later (T3 Code was).
- Tachyon (`io.github.akonan.tachyon/.LauncherActivity`) is the owner's HOME. Olauncher (Google
  Play build, owner-configured), Niagara and Blue Line Console are also installed. KISS, Ohm and
  OmaLauncher were uninstalled earlier at the owner's request.
- ADB is over USB or paired wireless debugging. The wireless port is dynamic. Serials are kept
  out of committed files.
- The owner's private change log is `~/tachyon/changes.log`. Every change made on the phone goes in
  it, together with its undo command.

## Files

| file | what |
| --- | --- |
| `devices/boox-palma2pro.sh` | device profile: `preflight`, `info`, `prep`, `post_install`, `restore` (details below) |
| `devices/boox-palma2pro.conf.example` | copy to `devices/boox-palma2pro.conf` (gitignored), fill in `BOOX_SERIALS` (and `BOOX_SERIALNO`) |
| `lib/compare.py` (`./bench.sh compare`) | emulator vs device: ratios, Tachyon-relative factors, Spearman, Kendall, decisive pairs |
| `devices/boox-palma.sh` | the old template, now retired: it refuses every action |

Harness changes made for this, all outside the metric logic (`lib/metrics.py`, `lib/systrace.py`,
`lib/provenance.py`, the adapters and `launchers.json` are byte-identical to the emulator runs):

- Device hooks take arguments and receive `REAL_DEVICE`, `BENCH_SESSION`, `BENCH_LAUNCHER_PKGS`
  and `BENCH_LAUNCHER_APKS`, plus `DEVICE_CONF` and `DEVICE_NOTE` from the environment.
- `preflight` runs before any other adb command is sent to the serial. For a real device, even the
  `get-state` and `getprop` checks and the on-device provenance reads now wait for it.
- `post_install` is called after every launcher install and once after the stub installs.
- On a real device, setup refuses to replace a package that is already installed with a different
  APK. Without this, the old fallback (uninstall, then install) would have deleted the owner's
  Olauncher and its settings. `--uninstall-after` is ignored on a real device, because the profile
  decides what to remove.
- Each restore step in `finally` now runs on its own. A failed `set_home` can no longer skip the
  device restore (uninstall, settings).
- On a real device, the serial is written to the results only as `sha256:<16 hex>`, both in the
  device block and in the recorded argv.
- `summarize.py` prints one device line (profile, SoC, battery, e-ink note) for non-emulator
  sessions.

The harness revision hash changes, as it does for any script edit. The rows still say which
revision measured them.

## The device profile

**preflight** (read-only; any problem stops the run, and in dry-run it is printed as "would refuse"):

1. `--real-device` was given. The serial is not `emulator-*`. `devices/boox-palma2pro.conf`
   exists, and the serial is listed in `BOOX_SERIALS`. All of this is checked before any adb
   traffic, so an unlisted serial is never contacted.
2. `DEVICE_NOTE` is set. It records the e-ink refresh mode, as read from Control Center, and the
   full-refresh setting (see below).
3. On the device: `get-state` is `device`, `ro.product.model == Palma2_Pro_C`, and `ro.serialno`
   matches `BOOX_SERIALNO` (if that is set). This catches a stale wireless `ip:port` that now
   points to another device. Booted.
4. Battery: charging (AC, USB, wireless or dock powered), level >= 50%, temperature < 40 °C.
5. Screen: `mWakefulness=Awake`, and no keyguard showing. The harness never enters a PIN.
6. Stay-awake: reports `stay_on_while_plugged_in` and `screen_off_timeout`. Prep sets 7 (stay
   awake while charging), which works only because charging is required.
7. Tachyon is installed (the run must end with Tachyon as HOME). `/data` has >= 1500 MB free. `atrace`
   is available. It warns if `trace_marker` is not writable or the adb-install verifier is on.
8. Every benchmarked launcher that is already installed must have the same APK sha256 as the
   benchmark's APK. Otherwise it refuses. Leftover `bench.stub.*` packages are reported.

**info** (one JSON block, stored in the session row and in every result row's `device.avd`): build
id, SoC, CPU governor, battery, thermal status, stay-awake, rotation, and the e-ink state. For the
e-ink state it records `DEVICE_NOTE`, plus every `settings` key and `getprop` value whose name
matches `refresh|epd|eink|waveform|onyx|boox`. That match is best effort: Boox keeps its refresh
modes in its own apps, so the manual note is the record that counts.

**prep** saves the package list and the original values to
`~/.local/state/launcher-bench/boox-palma2pro/<session>/` (mode 700, outside the repo). It then
logs and applies these changes:

- `stay_on_while_plugged_in` set to 7
- rotation locked to portrait (`accelerometer_rotation 0`, `user_rotation 0`)
- wake

It also logs the HOME switching and the animation-scale writes that the harness itself does.

**post_install** lists `pm list packages -d` once. For each just-installed package that Boox
disabled, it runs `pm enable --user 0 <pkg>` (batched in one shell call) and verifies that the
package is no longer disabled. If one is still disabled, the run stops (Boox App Freeze). Each
installed launcher, the stub set and each enable is logged with its undo command.

**restore** does the following:

- runs `cmd package set-home-activity io.github.akonan.tachyon/.LauncherActivity` and verifies it with
  `resolve-activity`
- uninstalls every `bench.stub.*` and every benchmarked launcher that was absent at prep, then
  verifies they are gone and writes the list to `<state>/uninstalled.txt`
- prints which launchers it left installed because they were the owner's before the run, and any
  other new package (it does not touch those)
- restores stay-awake and rotation, and checks that the animation scales are back to the originals

All of it is logged. Tachyon is never uninstalled.

Untouched on purpose: Wi-Fi and data (the phone stays online; the emulator turns them off), the
package verifier, accessibility services (Wispr Flow, NaviBall), Boox freeze, refresh and NaviBall
settings, the keyboard, and the screen-off timeout.

Change-log line format (appended at run time, never in dry-run):
`<ISO time> launcher-bench session <name> (Boox serial sha256:<12 hex>): <what>; undo: <command>`.

## E-ink: what the numbers mean on an EPD

Every timing ends at an Android event:

| metric | where it ends |
| --- | --- |
| `am start -W` | `TotalTime`, when the first frame is reported drawn |
| `home_first_frame_ms` | the end of the `launching:` slice |
| `home_settled_ms` | the end of the WM transition |
| search | the target's first frame |

None of them includes the electrophoretic waveform that physically changes the panel afterwards.
By refresh mode that takes roughly 120 ms (A2/fast) to about 450 ms (GC16/HD). It is the same for
every launcher, as long as the refresh mode is the same.

- **Start, HOME and search timings stay meaningful** as "time until the launcher handed a frame to
  the display". The gaps between launchers are what transfer. What the user sees adds a roughly
  constant panel delay, plus extra repaints for launchers that draw more than once (Tachyon's
  `docs/performance.md` counts its own e-ink updates per interaction). The harness does not see
  extra repaints. If they matter, measure them separately.
- **Frame metrics (`scroll_*` from `gfxinfo`) do not mean smoothness on EPD.** Jank is judged
  against a vsync the panel does not follow. In fast modes, intermediate frames are merged or
  dropped by the EPD controller. Read them only as rendering cost (CPU/GPU per frame). **Scroll is
  left out of the device matrix.** An optional appendix run is listed below.
- Animation scale: the owner's phone runs at 0, and animations mostly turn into ghosting on e-ink.
  **The device runs anim 0 only** and is compared with the emulator's anim 0 rows.
- Refresh mode: one mode for the whole session (the owner's normal one), recorded in `DEVICE_NOTE`.
  Do not change it mid-session. Boox per-app optimisation can give an app its own refresh mode.
  The freshly installed launchers start at Boox defaults, while Tachyon may have been customised.
  Note this in `DEVICE_NOTE` if so.
- True photon latency, from key press to visible panel change, needs a high-speed camera
  (240 fps or more) pointed at the screen. That is a possible follow-up for the blog post, not part
  of this harness.

## Reduced matrix

**Launchers (7):** `tachyon, kvaesitso, pie, ulauncher, fossify, kiss, lawnchair`. They cover the
emulator's whole range, both in cold start and in memory:

| launcher | emulator cold (ms) | emulator PSS (MB) |
| --- | --- | --- |
| tachyon | 94 | 15 |
| kvaesitso | 153 | 103 |
| pie | 176 | 36 |
| ulauncher | 187 | 62 |
| fossify | 223 | 243 |
| kiss | 266 | 42 |
| lawnchair | 627 | 85 |

They also cover several UI stacks: Views, Compose, and the Launcher3 fork. Seven items give a
usable rank test: Kendall tau-b >= 0.71 is p < 0.05.

Left out:

| launcher | why |
| --- | --- |
| olauncher | Installed on the phone as the owner's Play build, with a different signer. The pre-flight would refuse it, and the harness will not replace it. |
| stock | Pixel Launcher does not exist on Boox. The Boox launcher `com.onyx` hosts system services, and the cold-start metric force-stops it. Its numbers would also have no emulator counterpart. |
| lastlauncher, minimalsf, discreet, mlauncher | Redundant within their tier. |

**Metrics:** `cold, warm, hot, home, search`, plus `memory` (one sample, 300 s idle, the same idle as
the emulator reference `full-2`: idle time changes PSS a lot) and
`footprint`. `install_code_kb` will be `na`, because sizing it needs root. No scroll.

**n:** 15 per timing metric (`--runs 15`, which also sets search q1 to 15; q2/q3 get 5 each with
`--search-n-extra 5`), in 5 interleaved rounds of 3. Revised after `full-2`: the reference is now
`results/full-2.jsonl`, and memory idles 300 s (about +20 min). That gives about 1/2 of the emulator's n=30. The bootstrap CIs on cold and search are wide
enough to separate the tiers.

**Expected wall-clock** (pilot per-repetition times: cold 2.6 s, warm 1.7, hot 1.7, HOME 3.0,
search 7.1 = 16.1 s; the phone is assumed 1.3-2x slower):

| part | estimate |
| --- | --- |
| pre-flight, info, prep | 1-2 min |
| 153 stub installs | 2-4 min |
| setup, 7 launchers (install, onboarding, 4 warm-ups, 25 s profile wait, speed-profile compile) | 15-25 min |
| timing: 7 x 15 x 16.1 s x 1.3-2 | 37-56 min |
| memory: 7 x (120 s + reading) | about 15 min |
| restore (HOME, batched uninstall of 7 launchers and 153 stubs, settings) | 1-3 min |
| **main session** | **about 75-105 min (plan on 1.5 h)** |
| smoke session first (n=1, 1 warm-up, no memory) | about 25-35 min |

Including the smoke session, block about **2 h 15 min**. The phone must stay on the charger and
untouched for that time. Leave Wi-Fi as it is: the phone is the owner's, and the profile does not
turn the network off.

## Commands (to run later, by or with the owner)

```sh
cd bench
cp devices/boox-palma2pro.conf.example devices/boox-palma2pro.conf
#   edit: BOOX_SERIALS="<serial from adb devices -l>"   BOOX_SERIALNO="<getprop ro.serialno>"
#   (USB: the adb serial is normally ro.serialno; for wireless also list the current ip:port)
# On the phone: charger in, unlocked, screen on, read Control Center's refresh mode.
export DEVICE_NOTE='refresh=<mode from Control Center>; global full refresh every 15 taps; Tachyon per-app optimisation: <none|...>'

# Optional read-only rehearsal against the phone (pre-flight + plan, prints every change it would make)
./bench.sh --real-device --device-profile boox-palma2pro --serial <palma-serial> \
  --launchers tachyon,kvaesitso,pie,ulauncher,fossify,kiss,lawnchair \
  --metrics cold,warm,hot,home,search,memory,footprint --runs 15 --search-n-extra 5 --anim 0 --mem-idle 300 \
  --session boox-1 --dry-run

# 1. Smoke: do onboarding, calibration and the trace markers work on this firmware?
./bench.sh --real-device --device-profile boox-palma2pro --serial <palma-serial> \
  --launchers tachyon,kvaesitso,pie,ulauncher,fossify,kiss,lawnchair \
  --metrics cold,warm,hot,home,search --runs 1 --rounds 1 --warmup-cycles 1 --anim 0 \
  --session boox-smoke-1 2>&1 | tee logs/boox-smoke-1.txt
#    check results/summary-boox-smoke-1.md: setup errors, 'failed' rows, 'trace marker missing'

# 2. Main session
./bench.sh --real-device --device-profile boox-palma2pro --serial <palma-serial> \
  --launchers tachyon,kvaesitso,pie,ulauncher,fossify,kiss,lawnchair \
  --metrics cold,warm,hot,home,search,memory,footprint --runs 15 --search-n-extra 5 --anim 0 --mem-idle 300 \
  --session boox-1 2>&1 | tee logs/boox-1.txt

# 3. Transfer check against the emulator
./bench.sh compare results/full-2.jsonl results/boox-1.jsonl --anim 0 \
  --out results/compare-full-2-vs-boox-1.md
```

Optional, for a like-for-like reference: run the same reduced matrix on the emulator, with the same
harness revision and the same n:

```sh
./bench.sh --serial emulator-5584 --boot-avd palma-api36 \
  --launchers tachyon,kvaesitso,pie,ulauncher,fossify,kiss,lawnchair \
  --metrics cold,warm,hot,home,search,memory,footprint --runs 15 --search-n-extra 5 --anim 0 --mem-idle 300 \
  --session emu-ref-boox-1
```

Then compare `boox-1` against `emu-ref-boox-1` as well.

Optional appendix, scroll as rendering cost only:
`--launchers kvaesitso,pie,fossify,kiss,lawnchair --metrics scroll --runs 10 --anim 0 --session boox-scroll-1`.

After each session, check the following:

- `tail ~/tachyon/changes.log`
- `~/.local/state/launcher-bench/boox-palma2pro/<session>/uninstalled.txt`
- that `adb -s <serial> shell pm list packages | grep -E 'bench.stub|kvaesitso|pielauncher|jrpie|fossify|neamar|lawnchair'`
  prints nothing
- that HOME resolves to Tachyon

## How to compare with the emulator

`./bench.sh compare` reads the raw rows (`status=ok`) of both sessions. For each metric, at anim 0
(memory at 1, where it is sampled), it reports:

1. **Ratio** device/emulator median per launcher, with a bootstrap 95% CI, plus the geometric mean
   ("the Palma is k x the emulator"). **Spread** = max ratio / min ratio. A spread near 1 means a
   constant scale factor, so the emulator ranking and gap sizes carry over.
2. **Relative to Tachyon** on each side (launcher / tachyon). This tests the blog claims directly, for
   example "Tachyon cold-starts 2x faster than Kvaesitso", on the phone.
3. **Rank agreement:** Spearman rho and Kendall tau-b of the medians.
4. **Decisive pairs:** launcher pairs whose median CIs do not overlap on the emulator. On the
   device, each pair is *kept* (CIs apart, same order), *reversed* (CIs apart, opposite order) or
   *unresolved* (CIs overlap).

**Decision rule** (fixed now, before any device data): a metric *transfers* if Kendall tau-b
>= 0.71 and no decisive pair is reversed. The blog may then quote emulator numbers for that metric,
with the device ratio as a footnote. If a metric does not transfer, quote the device numbers for it
or drop the claim.

Calibration of the rule, from emulator data only: comparing `full-1-combined` (n=30) with
`onboard-smoke-1` (n=3, emulator, older harness) gave these results.

| metric | result against an emulator rerun |
| --- | --- |
| cold start | transfers (tau 0.84, 0 reversed) |
| memory | transfers (tau 0.85) |
| warm, hot, HOME first frame / settled | fail (tau 0.28-0.74) |
| search_to_app | fails (4 reversed) |

The launchers sit within a few ms of each other on warm, hot and HOME, at the timer floor. So
expect only **cold start, search and memory** to be testable for transfer. For warm, hot and HOME,
report the ratios but make no ranking claim either way. At n=15, search should be more stable than
at n=3.

## Risks

1. **It is the owner's daily phone.** The run changes HOME about 35 times, plus stay-awake and
   rotation. It installs 153 stub apps and 6 launchers for about 1.5 h. If the harness is killed
   hard (for example a USB disconnect or `kill -9`), `finally` may not run. In that case run the
   restore by hand:
   `SERIAL=<s> ADB=$(which adb) REAL_DEVICE=1 BENCH_SESSION=boox-1 BENCH_LAUNCHER_PKGS="io.github.akonan.tachyon de.mm20.launcher2.release de.markusfisch.android.pielauncher de.jrpie.android.launcher org.fossify.home fr.neamar.kiss app.lawnchair" bash devices/boox-palma2pro.sh restore`.
   The state dir and `changes.log` say what to undo. A USB disconnect while the HOME is a test
   launcher leaves that launcher as HOME until restore.
2. **The owner's apps would be lost if replaced.** On a real device, the harness now refuses to
   replace an existing install that has a different APK. Olauncher is excluded for that reason. If
   Tachyon on the phone differs from `launcher/dist/tachyon-release.apk`, the pre-flight
   refuses. Updating Tachyon on the phone is then the owner's decision, not the benchmark's.
3. **Boox freeze.** Even with "Freeze new apps" OFF, Boox can disable an app later (T3 Code was).
   `post_install` re-enables and verifies after install. A later disable makes `set_home` fail for
   that launcher's block. Those rows are `failed`, not wrong.
4. **Tracing on a user build.** `atrace` is available to `shell`, but `trace_marker` may not be
   writable. In that case HOME and search fail with "trace marker missing", and only
   cold/warm/hot/memory remain. The smoke session shows this in a few minutes. Fixing it would mean
   changing the metric code (for example a Perfetto config), which is out of scope here.
5. **No root.** There is no `SIGUSR1` profile flush (`su` is missing). The speed-profile compile
   uses whatever ART's ProfileSaver wrote during warm-up and the 25 s wait. `cur_profile_bytes` is
   `null`. This is slightly unequal to the emulator, and it favours launchers that ship a Baseline
   Profile (Tachyon, and also Olauncher, KISS, Kvaesitso, Lawnchair, ...; Pie ships none). `install_code_kb` is `na`.
6. **Interference on the screen.** Several things can take a tap, show a prompt, or steal focus
   from scripted onboarding and calibration taps:
   - NaviBall overlay
   - Wispr Flow's accessibility bubble on text fields
   - Gboard (the emulator had no soft keyboard in the way)
   - Play Protect prompts on adb installs, if `verifier_verify_adb_installs=1`
   - notifications (the network stays on)

   The adapters were scripted on the emulator image. Onboarding may differ on Android 15 with Boox.
   A setup failure skips that launcher instead of measuring it broken. Run the smoke session first
   and watch the screen.
7. **The app set differs.** The phone's launchers list about 153 stubs plus the owner's real apps,
   on the emulator only stubs and the system apps. Search for `zeni`, `sumo` and `orre` (app set v4) must stay unique: check the
   smoke search rows. App-list size affects KISS, Kvaesitso and Lawnchair more than Tachyon.
8. **Thermal state and the background.** The phone throttles and Boox kills background processes.
   Battery temperature and thermal status are recorded at the start (info). A hot or HOME start
   whose process was killed comes back with the wrong launch state and is kept as `invalid`.
   Uptime is recorded. Rebooting first would be cleaner, but may turn wireless debugging off.
9. **Privacy.** The results carry the build fingerprint (the same for every unit of this firmware),
   a hashed serial and the `DEVICE_NOTE`. Logs under `logs/` (gitignored) contain the real serial
   in the adb command lines. Do not publish logs, screenshots or `uninstalled.txt` from the phone.
10. **Duration.** About 2 h 15 min with the smoke session. A dry battery or a lock-screen timeout
    while unplugged is prevented by the pre-flight only at the start. If the charger is pulled
    mid-run, stay-awake stops and the keyguard can come back, and then the rows fail.
