# Methodology

How launcher-bench measures Android HOME launchers, and why each choice was made. The goal is
numbers that someone else can reproduce with one command and argue with using the raw rows.

## Principles

1. **Same device, same image, same app set, same method for every launcher.** Nothing in a
   measurement depends on the launcher being debuggable, profileable or instrumented. All timing
   comes from system-side trace points (`system_server`, InputDispatcher, ActivityMetricsLogger)
   or from `am start -W`, which exist for every app.
2. **Launchers are data.** `launchers.json` says where an APK comes from and what its HOME
   activity is; `adapters/<id>.json` says how to get through onboarding, open search and open the
   app list. The harness has no launcher-specific code.
3. **Nothing is dropped silently.** Every attempt is a JSONL row with a status: `ok`, `invalid`
   (measured, but a state check failed — e.g. a "cold" start that the system reported as WARM),
   `failed` (no value, with a reason) or `na` (not applicable, with a reason). The summary counts
   all of them and lists Tukey outliers without removing them.
4. **Interleaving.** Each round visits every launcher (rotated start position each round) at every
   animation scale (order alternates per round), so slow drift (thermal, host load, GC of the
   emulator itself) hits everyone equally.

## Device preparation (`devices/<profile>.sh prep`)

Emulator profile: Wi-Fi and mobile data off (no network-dependent content, no web suggestions),
stay awake, keyguard dismissed, package verifier off for adb installs (avoids verifier dialogs
and background scanning between runs), `show_ime_with_hard_keyboard=1` so launchers that rely on
the soft keyboard behave as on a phone. `restore` turns the network back on.

A real-device profile implements the same actions plus `preflight` (read-only; it must accept the
serial before the harness sends any other adb command) and `post_install`, and must not change
personal settings it cannot restore. `devices/boox-palma2pro.sh` is the one for the Boox Palma 2 Pro;
see [real-device-plan.md](real-device-plan.md).

Cold boot: `--boot-avd <avd>` starts the emulator with `-no-snapshot-load -no-snapshot-save`,
waits for `sys.boot_completed` plus 20 s of settle time, and shuts it down at the end. Without it
the harness warns when the device has been up for more than 30 minutes; device uptime is in the
session row either way.

Recorded for every session: `ro.build.fingerprint`, model, API level, CPU count, memory, screen
size/density, AVD name, cores, RAM, GPU mode (config and command line), the emulator command
line, host CPU and load average at start and end (and `host_load1` on every result row).

## The app set (`stubs/generate.py`)

158 code-free stub apps (150 fillers + 6 search targets + 2 decoys, app set v5; v4 had the first 153) (`android:hasCode="false"`, the launcher activity is the framework's
`android.app.Activity`, an adaptive vector icon in a per-app colour) with realistic, varied labels
generated from a fixed seed — the same set on every machine and for every launcher. The set's
version and sha256 go into every row. Three of them are **search targets**; the generator checks
that each full query matches no other label as a substring:

| id | query | target | why |
| --- | --- | --- | --- |
| q1 | `zeni` | Zenith Journal | the only label starting with Z: a prefix matcher needs 1 key |
| q2 | `sumo` | Sumo Scores | `s` is shared by many labels, `su` by Lunar Sudoku/Summit Doorbell, the prefix `sum` by Summit Doorbell: unique only after 4 keys |
| q3 | `orre` | Quiet Orrery | matches the second word; `o`/`or` match many labels; a first-word prefix matcher cannot find it |
| q4 | `jasm` | Jasmine Ledger | clean shared prefix (v5): decoys Jasper Radio (`jas`) and Jaunty Maps (`ja`); unique at key 4 for prefix and substring matchers, no fuzzy rival at `jasm` |
| q5 | `vk` | Viking Kettle | acronym (v5): no label has `vk` as a prefix or substring; Silver Keyboard is a subsequence rival |
| q6 | `mqrlin` | Marlin Ferry | one typo (v5): `a` -> `q` (neighbouring key) at the 2nd letter, so nothing matches by prefix, substring or subsequence from key 2 on |

q1 collides with Tachyon's built-in `zen` alias ("Do not disturb") and is decided by a unique first letter.
The v5 queries were checked, for every prefix, against the labels of the system apps on the image, the
installed launchers, Tachyon's settings catalog and actions, KISS's toggles and Kvaesitso's providers:
none collides with a built-in item. The v5 labels add no prefix, substring, separator-stripped or
subsequence match for any 2+-letter prefix of q1-q3 (the generator checks this), so q1-q3 resolve as in v4.

Until app set v3 (session `full-1`) only q1 existed; review showed that this one hand-picked target
decided the search ranking through the number of keys a launcher needed.

A stub target means the measured app start after a search is the same trivial start for every
launcher, so differences come from the launcher, not from the target app.

## Heavy app

HOME return starts from **system Settings** (`am start -W -a android.settings.SETTINGS`): present on
every image, a real multi-activity AndroidX app with a list, not one of our stubs, and not
something any launcher can special-case. It is re-started before every HOME measurement.

## Setup per launcher

1. Acquire and verify (see Provenance). Install (`adb install -r -d`).
2. Make it the real HOME: `cmd package set-home-activity <component>`, verified with
   `cmd package resolve-activity` for the HOME intent. Every measurement block re-sets and
   re-verifies HOME.
3. Onboarding once, scripted in the adapter (`onboarding` steps); grants from the adapter's
   `grant` list (none of the pilot launchers needs one). Recorded in the `launcher` row.
4. Warm-up session (`--warmup-cycles`, default 4): the same journeys the benchmark uses (HOME
   from Settings, open search and type, open the app list and fling) — a launcher "in daily use".
5. Compile normalization: `SIGUSR1` to the launcher process (ART writes its current JIT profile,
   as Macrobenchmark does), then `cmd package compile -m speed-profile -f <pkg>`. The resulting
   compiler filter is read back from `dumpsys package` and stored on every row. Tachyon ships a
   Baseline Profile in its APK; that is a legitimate advantage, kept and noted.
6. Adapter calibration (outside measured runs), e.g. the position of the target app's icon in the
   Pixel Launcher search results, found with `uiautomator dump`.

## State normalisation (added after `full-1`)

- Before **every** cold, warm and hot repetition the harness presses HOME (untimed, 1.2 s settle), then
  opens Settings, then measures. Without it a `NEW_TASK|CLEAR_TASK` warm start left the launcher in a
  *standard* task (not the system's home task): Olauncher's warm start then alternated ~28/~95 ms on
  every other repetition, and the first HOME press after the start blocks re-created the activity, so
  1 in 6 HOME "returns" was really a WARM launch (Last Launcher ~375 ms instead of ~37 ms).
- Each block's HOME series starts with one declared warm-up return (rows with status `warmup`, not in
  the statistics), and every HOME row must report launch kind `hot`; anything else is `invalid`.
- Before every block (and setup and memory sample) the adapter's `block_prep` steps run; only
  tachyon / tachyon-gpu use them (config.json with or without `"renderer": "gpu"`).
- **Load gate:** before each block the harness waits (up to `--load-gate-wait`, default 300 s) while
  host load1 is above `--load-gate` (default 10). Before each block's HOME series it waits again while
  load1 is above `--home-load-gate` (default 4); HOME rows above it are flagged in the summary. Each block writes a `block` record with the gate
  result, the compiler filter and the launcher window flags.

## Metrics

All timing metrics run at animation scale 0 (raw speed) and 1 (how it feels); scroll runs at 1x only
(`--scroll-anim`), because `animator_duration_scale=0` changes fling physics (stock rendered 202 frames
at 0x vs 292 at 1x for the same flings in `full-1`). Animation scale
is set with the three global `*_animation_scale` settings and restored at the end.

| # | metric | how | default n |
| - | --- | --- | --- |
| 1 | `cold_start_total_ms`, `cold_start_wait_ms` | From Settings: `am start -S -W` with the HOME intent and component. `-S` kills the process. LaunchState must be COLD, else the row is `invalid`. | 30 |
| 2 | `warm_start_total_ms` | Process alive, activity destroyed and re-created: `am start -W -f 0x10008000` (NEW_TASK, CLEAR_TASK). Expected WARM. | 30 |
| 2 | `hot_start_total_ms` | Process and activity alive: HOME intent from Settings. Expected HOT. | 30 |
| 3 | `home_first_frame_ms` (headline) | Real `KEYCODE_HOME` from Settings inside an `atrace` capture (`am wm gfx view input`). From the HOME key interception in `system_server` (`interceptKeyBeforeQueueing`) to the end of the `launching: <pkg>` async slice (all windows of the launcher drawn). | 30 |
| 3 | `home_settled_ms` | Same trace: HOME key to the end of the WM shell `Transition|animating` slice — what you see come to rest at 1x. | 30 |
| 4 | **`search_input_to_intent_ms`** (primary) | From Home: open search with the adapter's gesture, type the query with `input keyevent` (150 ms scripted gap, ~160 ms observed), run the adapter's submit steps. From the decisive input (the last key or tap before the launch intent, taken from its `interceptKey/MotionBeforeQueueing` in system_server) to the start of `launching: <target>`: the launcher's own latency. | q1 20, q2/q3 10 each |
| 4 | **`search_user_steps`** (primary) | Gesture(s) to open search + keys + taps actually used before the launch. | same |
| 4 | outcome counts | Every attempt is `ok`, `failed` (**no launch**: the target was never started) or `wrong_app` (another app's `launching:` slice started before the target's; package, keys and steps to it are stored). The headline shows them per cell; a wrong launch is a cost (app start + HOME + retry). | same |
| 4 | `search_open_to_ready_ms` (variant `soft`) | The soft-keyboard variant replaces the untimed open settle: from the end of the timed open input (last input interception of that gesture: finger up, or the HOME key for a field focused on Home) to the end of the framework's IME insets animation (`InsetsAsyncAnimation: ime`, keyboard at rest; fallback: first IME buffer latched after `IMS.showSoftInput`). Signed. The keyboard must still be shown after a 1.5 s window. | per variant |
| 4 | `search_decisive_input_to_frame_ms` | Decisive input to the target's first frame (adds the target stub's own ~250 ms start). | same |
| 4 | `search_to_app_ms`, `search_to_app_ex_wait_ms` (derived) | First key to the target's first frame, i.e. mostly (keys - 1) x the scripted typing gap; `_ex_wait` subtracts fixed adapter pauses (the 300 ms before tapping a result). Not a ranking metric. | same |
| 5 | `scroll_deadline_missed_pct` (primary), `scroll_janky_pct`, `scroll_janky_legacy_pct`, `scroll_frames_per_fling`, `scroll_frame_p50/p90/p99_ms` | Open the app list (adapter), `dumpsys gfxinfo <pkg> reset`, fixed fling pattern (4 up, 3 down, 90 ms swipes, 0.8 s apart), then `dumpsys gfxinfo <pkg>`. A list that opens at its end is flung with the mirrored pattern (`app_list.reverse`); where the pattern would leave the list (a down-fling at the top closes Pie's drawer and Kvaesitso's search page), the adapter overrides it (`app_list.pattern`). The pattern used is stored on every row. | 10 |
| 6 | `mem_pss_kb`, `mem_pss_plus_swap_kb`, `mem_rss_kb`, `mem_java_heap_kb`, `mem_native_heap_kb`, `mem_gpu_mtrack_kb`, `mem_so_mmap_kb`, `bg_*` | All other launchers force-stopped, HOME from Settings, idle on Home for `--mem-idle` seconds, then `dumpsys meminfo <pkg>` (category breakdown stored; swapped PSS recorded because the emulator's zram swaps idle app memory); running services (`dumpsys activity services`), alarms (`dumpsys alarm`), jobs (`dumpsys jobscheduler`) and open sockets owned by the app's uid (`/proc/net/{tcp,udp}{,6}`). | 1 per launcher |
| 7 | `apk_bytes`, `install_code_kb`, `install_data_kb` | APK file size; `du` of the install directory incl. compiled code, and app data after the run (root on the emulator). System apps: code size `na`. | 1 |

### Search variants

| variant | typing | target before the journey | notes |
| --- | --- | --- | --- |
| `qN` (hw) | `input keyevent` with the device's default IME (on this AVD a helper IME without a window) | force-stopped | as in full-1/full-2 |
| `qN-soft` | taps on the soft keyboard (Gboard) at positions from `devices/<profile>.ime.json`; Enter becomes the IME action key | force-stopped | jobs run after the block's other jobs, after `ime set` and one untimed keyboard show; IME restored after them. Adapters may override the open sequence (`search.soft_open`, `soft_open_steps`, `soft_open_timed`) where the hardware-key open does not bring up the keyboard |
| `qN-warm` | as hw | process and activity alive (`am start -W` of the stub, untimed) | the target's launch kind is stored; anything but hot/warm is `invalid` |

### Summary statistics added 2026-11-14

- **HOME report**: per scale, median [95% CI], p90, n, rows above the HOME load gate and the median
  without them, and **tie groups** instead of a rank (group A = the fastest launcher plus every launcher
  whose bootstrap CI of the median difference to it includes 0; the next group starts at the fastest
  launcher left).
- **Within-round paired differences** to Tachyon for every pairwise metric: per round, block median minus
  Tachyon's block median at the same scale; median, range and sign count over rounds. Rounds are minutes
  apart, so slow drift (thermal, host load, the about 40 ms full-1/full-2 shift) cancels.
- **Re-classification on load**: HOME rows with a non-hot launch kind -> `invalid`; failed search rows
  with another app on top -> `wrong_app` (so full-1 and full-2 are cut like new sessions).

### Why atrace and not Macrobenchmark

Tachyon's own `:benchmark` module uses Macrobenchmark, and its StartupTimingMetric is built on the
same `launching: <pkg>` slice used here. Running Macrobenchmark against third-party launchers
works (it can target any package) but it wants to control compilation and process state itself,
treats non-profileable apps differently, and needs a Gradle build per change. The harness reads
the same system trace points directly with the device's `atrace`, which is identical for every
launcher, needs no instrumentation APK, and keeps the raw trace values in the rows. Frame timing
for scrolling uses `gfxinfo`, which is what FrameTimingMetric reports for non-profileable apps.

## Tachyon GPU control row (`tachyon-gpu`)

Tachyon draws Home in a software window by default (no RenderThread, no EGL context). On an emulator
with the `swiftshader_indirect` software GPU, every other launcher pays an unusually high price for
EGL/HWUI setup. `tachyon-gpu` is the same APK with `{"home": {"renderer": "gpu"}}` in config.json,
measured interleaved like any other launcher, so the share of Tachyon's cold-start and memory lead that
comes from skipping the GPU path can be read off directly.

## Statistics (`lib/summarize.py`)

Per (launcher, metric, animation scale), over `ok` rows: n, median, IQR (q1–q3), p90, min, max and
a bootstrap 95% confidence interval for the median (5000 resamples, fixed seed). Invalid and
failed rows are counted next to the value; when a cell has no valid rows the median of the
invalid rows is shown with the reason. Outliers by Tukey fences are listed, never removed.
A cell with fewer than 80% successful attempts is marked NOT REPORTABLE. Every failed measurement
writes a failed row for every metric it would have produced (so derived metrics keep the attempt
count). The summary lists every session / harness revision / boot its rows come from, a pairwise
table of median differences to `tachyon` with bootstrap 95% CIs (`same` when the CI includes 0), and a
host-load sensitivity table (medians with and without rows whose host load1 was above 10).

## Provenance (`lib/provenance.py`)

APKs come only from the source named in `launchers.json`: the F-Droid main repo (index
authenticated through `entry.jar`, signer and sha256 taken from the signed index) or the project's
own GitHub release asset. They are untrusted data: stored under `cache/apks/<pkg>/`, parsed with
`aapt2`/`apksigner` (which parse, never execute) and installed only on the emulator. The harness
refuses to install an APK whose sha256 or signer does not match the published value. Recorded:
package, versionName/Code, source URL, sha256, size, signer certificate SHA-256 and DN, signature
schemes, whether the signer matches the published one, min/targetSdk, permissions, services,
receivers and providers. The stock launcher's APK is pulled from the device and hashed.

## Known limits

See README "Caveats". In short: emulator timings are not phone timings (relative comparisons are
the point), software GPU (`swiftshader_indirect`) inflates frame times, HOME on the Pixel
Launcher can never be truly cold, and launchers that render outside the HWUI pipeline are
invisible to `gfxinfo`.
