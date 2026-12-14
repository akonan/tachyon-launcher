# Tachyon performance harness

How speed is measured, where the budgets live, how to run everything, and what the
measurements changed. The latest run is in `perf/report.md`; every run appends to
`perf/history.csv`.

## Bread and butter: the HOME path

Four numbers come first. They are what a launcher does all day (HOME is pressed, Home is on
screen), so they are where Tachyon has to be the fastest launcher measured, not merely fast.
Everything else in this file is a guard; these four are the goal.

| # | Metric (launcher-bench name) | What it is | Tachyon, 2026-11-16 | Best other launcher, same session |
| --- | --- | --- | --- | --- |
| 1 | `hot_start_total_ms`, 0x | HOME intent to window drawn, process and activity alive | 17.0 ms [15.0, 18.0] | Olauncher 15.0 [15.0, 16.0] |
| 2 | `hot_start_total_ms`, 1x | the same with system animations on | 16.0 ms [14.5, 17.0] | Olauncher 15.0 [14.0, 16.0], MinimalSF 15.0 |
| 3 | `home_first_frame_ms`, 0x | HOME key to window drawn, from Settings | 20.3 ms [15.8, 22.2] | Olauncher 19.4 [16.5, 23.1] |
| 4 | `home_settled_ms`, 1x | HOME key to the end of the system transition | 267.2 ms [264.6, 268.7] | Olauncher 266.5 [264.1, 269.2] |

Median [95 % CI], n=30, session `goal-c6` (cold-booted `palma-api36`, host regime H). All four
are ties within the interval today; none is a win yet.

**Rule.** A change that moves any of these four to the worse, beyond the interval of the last
session, is not committed to master as it is. Stop, find out why (trace the HOME return; the
phases are listed below), and either fix it or write down in `perf/report.md` why the cost is
accepted. "It is only a millisecond" is not a reason here.

**How to measure** (about 75 minutes; from `bench/`, with the candidate APK in
`android/dist/`):

```sh
./bench.sh --serial emulator-5584 --boot-avd palma-api36 --launchers tachyon,olauncher,minimalsf \
  --metrics cold,warm,hot,home --runs 30 --rounds 5 --anim 0,1 --load-gate 4 --home-load-gate 4 \
  --load-gate-wait 900 --host-regime H --session <name>
```

Compare Tachyon with its own previous session and with Olauncher and MinimalSF in the same
session (the anchors show host drift: on 2026-11-16 every launcher's cold start was 5-10 % slower
than the night before).

**Where the time goes** (medians of 20 traced HOME returns, session `home-tail-e0h`, ms):

| step | who | ms |
| --- | --- | --- |
| HOME key handled, intent sent (metric 3 and 4 only) | system | 4.2 |
| activity restart and resume callbacks | Tachyon | 0.3 |
| wait for the next display tick | display | 8.4 |
| window relayout (a new surface on every return) | system | 1.3 |
| allocate the frame buffer | system | 1.35 |
| lock the buffer for drawing | system | 1.96 |
| draw Home | Tachyon | 0.4 |
| unlock and post the buffer | system | 0.47 |
| report drawn to the system | system | 0.74 |
| other system work the traces do not split | system | about 1.6 |
| metric 4 only: the 225 ms system animation plus about 21 ms around it | system | about 247 |

Tachyon's own code is about 0.7 ms of a hot start. The two big blocks are the wait for the display
tick (half of the total) and the surface and buffer work of a software window (about 5 ms).
A win has to come from one of those two, not from the launcher's draw code.

## What is measured where

| Layer | Tool | Where | Runs on |
| --- | --- | --- | --- |
| Search, ranking, config, calculator | JMH (`me.champeau.jmh`), 25 benchmarks with time + allocation budgets | `core/src/jmh`, `scripts/bench-core.sh` | host JVM |
| Correctness | 206 core + 9 app JVM tests; 15 instrumented tests (incl. `PerfOverheadTest`) | `core/src/test`, `app/src/test`, `app/src/androidTest` | host / emulator |
| Startup (cold, warm, hot) × compilation (None, BaselineProfile, Full) | Macrobenchmark `StartupBenchmark` | `:benchmark` | emulator / device |
| HOME press, swipe up, typing, search → launch, swipe → launch | Macrobenchmark `InteractionBenchmark` | `:benchmark` | emulator / device |
| Renderer A/B (`home.renderer` window / layer / gpu) | Macrobenchmark `RenderModeBenchmark` | `:benchmark` | emulator / device |
| `am start -W` HOME resume, Java heap, PSS, dexopt status | adb | `scripts/perf.sh` | emulator / device |
| Frames per interaction + launcher-view damage, `eink.damage` regions vs full | instrumented `FramesPerInteractionTest` (`frames.*`, `damage.*`) and `tachyon.frame` / `tachyon.damagePartial` slices in `InteractionBenchmark` | `app/src/androidTest`, `:benchmark` | emulator |
| Tachyon vs Olauncher (`BASELINE=olauncher`) | interleaved `am start -W` + Macrobenchmark `BaselineLauncherBenchmark` | `scripts/baseline-olauncher.sh` | emulator only |
| Last N timings on the phone itself | in-app ring buffers (`Perf.kt`) | `> perf`, `adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity` | anywhere |
| Every timing from daily use, kept 30 days, plus the system's own cold/warm/hot start times | persistent perf log (`platform/PerfLog.kt`) | `> Export perf log` (Download/tachyon-perf-<date>.csv), `adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity perflog` | anywhere |

All Macrobenchmark metrics are **trace sections** (`TraceSectionMetric`), not
`StartupTimingMetric`/`FrameTimingMetric`: those two need RenderThread frames, and the default
renderer is a software window that has none. Startup time is the system's own
`launching: io.github.akonan.tachyon` slice (intent → first frame drawn), the same number `am start -W`
prints as `TotalTime`. Frames per interaction are counted two ways: launcher view repaints
(`tachyon.draw` + `tachyon.firstDraw`, `viewDraws`) and launcher-window frames (`tachyon.frame`: a
launcher-window traversal in which the launcher view or the clock drew; layout- or insets-only
traversals with an empty dirty region are not counted). Each is an e-ink update. Frames of other
windows (IME, the system starting window) are not counted, so "open search ≤ 2" excludes the
keyboard's own panel update. `tachyon.drawCause:<caller>` / `tachyon.drawExternal` slices inside
each `tachyon.draw` name the source of a repaint in `TRACES=1` traces.

## How to run

```sh
scripts/test.sh                  # fast: core + app JVM tests, compile checks of all test APKs (~30 s warm)
INSTRUMENTED=1 scripts/test.sh   # + the 15 instrumented tests on the palma-api36 emulator
scripts/perf.sh                  # everything (~25-35 min): exit 1 on any failed step or budget
QUICK=1 scripts/perf.sh          # quick JMH, 3 iterations per macrobenchmark, no renderer A/B (~10 min)
scripts/baseline-profile.sh      # regenerate the Baseline + Startup Profile (~3 min)
scripts/bench-core.sh            # JMH only (QUICK=1, INCLUDE=<regex>)
```

`perf.sh` flags: `SKIP_JMH`, `SKIP_INSTRUMENTED`, `SKIP_MACRO`, `SKIP_STARTUP`, `SKIP_RENDER`,
`SKIP_ADB` (each =1; a skipped step shows as skipped, its budgets as skipped), `BASELINE=olauncher`
(download + verify the F-Droid Olauncher build, measure it interleaved with Tachyon on the emulator,
then uninstall it and restore Tachyon as HOME; `KEEP_BASELINE=1` keeps it installed), `TRACES=1` (pull
the Perfetto traces into `build/perf/<run>/traces/`), `KEEP_EMULATOR=1`. Raw outputs of every
run (benchmark JSON, logs, JMH CSV) are kept in `build/perf/<UTC timestamp>/`.

Device selection (`scripts/lib/device.sh`): by default the scripts look for a running emulator
whose AVD is `palma-api36`, start it headless (`-no-window -no-audio -gpu swiftshader_indirect`)
if none is running, and stop it again only if they started it. Every adb call is
`adb -s <serial>`; the Gradle `connected*` tasks are never used (they would install on every
attached device). A non-emulator serial is refused unless **both** `PERF_TARGET=device` and
`ANDROID_SERIAL=<serial>` are given; then the `device` budget set is used and the instrumented
tests are skipped (they edit config.json). A device run installs the `benchmark` build (same
debug key, data kept) and ends by reinstalling the release build as HOME, restoring
`config.json` and the keyboard.

```sh
PERF_TARGET=device ANDROID_SERIAL=<palma serial> SKIP_JMH=1 scripts/perf.sh   # owner-run only
```

The emulator run sets animations to 0, grants YouTube's notification permission (its first-run
dialog otherwise takes over the swipe-to-launch benchmark) and selects Gboard; none of this is
done on a device.

## Budgets

`perf/budgets.json` has three sets:

- `emulator`: regression guards for `palma-api36` on this workstation (software GPU). Set at
  roughly 1.5-2x the measured medians. They catch regressions; they are not Palma numbers.
- `device`: the Palma targets from `docs/speed-research.md` section 2.
- `host`: JMH microseconds/op and bytes/op for `scripts/bench-core.sh` (the script keeps its
  own copy only as a fallback).

Keys are `<Class>.<test>.<metric>.<median|minimum|maximum>` (metric = TraceSectionMetric label +
`FirstMs`/`AverageMs`/`MaxMs`/`SumMs`/`Count`), or `adb.*`, `apk.*`, `tests.*`. A budget is
`{"max": x}` and/or `{"min": y}`; a metric with a budget but no data fails unless its step was
skipped.

## Modules

### `:benchmark` (com.android.test, self-instrumenting)

Targets the app's `benchmark` build type: `initWith(release)` (R8 full mode, shrinking, the
Baseline Profile, non-debuggable, `<profileable android:shell="true"/>`), signed with the debug
key. The baselineprofile plugin also adds `benchmarkRelease`/`nonMinifiedRelease` to `:app`;
only `nonMinifiedRelease` is used (profile generation).

- `StartupBenchmark` (parameterized 3 × 3): HOME intent via `am start -W` after Settings is in
  front; COLD kills the process (and drops the page cache on the rooted emulator), WARM uses
  `CLEAR_TASK`, HOT is the HOME-press path (`onNewIntent`). Sections: `bindApplication`,
  `tachyon.onCreate`, `tachyon.init`/`fonts`/`configLoad`/`snapshotLoad` (io thread),
  first `Choreographer#doFrame`, `tachyon.firstDraw`, view repaints.
- `InteractionBenchmark` (CompilationMode.Partial): `homePressFromApp` (real HOME key from
  Settings), `homePressFromSearch` (HOME with a query typed: one reset, one repaint),
  `swipeUpToSearch`, `typeObs` (o-b-s, 150 ms apart: `tachyon.search` avg/max/count,
  `tachyon.keyToDraw`, `tachyon.draw`, main-thread `doFrame`, RenderThread sum, repaints),
  `searchToLaunch` ("sett" + Enter → Settings: `tachyon.activate`, `tachyon.launch`,
  `launching: com.android.settings`), `swipeToLaunch` (swipe right → YouTube).
  `swipeUpToSearch`, `tapBarToSearch` and `homeOnHomeToSearch` also report
  `tachyon.imeShownFirstMs` (open search → keyboard ready). `homePressAfterAutoLaunch` ("photos"
  auto-launches Google Photos, then HOME) and `homePressFromSheet` (HOME with a pin's Actions
  sheet open) count launcher frames and draws for 1 s after the press. Every journey starts
  with `avoidMinuteBoundary()` (setup waits past the minute when the boundary is < 10 s away),
  so a clock minute tick never lands in a measured block.
- `LockScreenBenchmark` (lock-screen publisher, through the adb `PUBLISH_LOCKSCREEN` trigger
  with the launcher on Home): `publish` (forced: `tachyon.lockRequest` main-thread part,
  `tachyon.lockRender`, `tachyon.lockEncode`, `tachyon.lockWrite`, `tachyon.lockPublish`, 0 launcher
  draws) and `skipUnchanged` (not forced, same content: 0 renders, 0 draws). `perf.sh` runs every
  benchmark with `perf/fixtures/lockscreen-on.json` as `config.json` (bundled defaults plus
  `lockscreen.enabled`; `PERF_LOCK=0` turns it off, and it is off by default on a device), and
  `StartupBenchmark` (all modes), `homePressFromApp` and `typeObs` count `tachyon.lockRender`
  (budget: max 0).
- `HomeFramesExperiment` (not run by `perf.sh`; experiment X6): frames, view draws, tick and
  external draws and keyboard shows in the 1 s after HOME from an app, search with text, a
  sheet, after an auto-launch, and with a minute change while an app is in front.
- `RenderModeBenchmark` (window / layer / gpu): writes a `config.json` that is the bundled
  default with only `home.renderer` changed (backs up and restores an existing one), then cold
  start, HOME from an app, and typing.

### `:baselineprofile` (androidx.baselineprofile producer)

`BaselineProfileGenerator` (`includeInStartupProfile = true`): cold start from HOME, HOME resume
from Settings, swipe up, typing app/keyword/calculator queries with volume-key selection, `mode`,
`dash`, `>`, Enter → launch, swipe right → launch. `scripts/baseline-profile.sh` installs and runs
it on the emulator with `adb -s`, and copies the output to
`app/src/main/generated/baselineProfiles/{baseline-prof,startup-prof}.txt` (about 1,530 rules,
1,110 of them in `io.github.akonan.tachyon`). `:app` applies the consumer plugin with
`automaticGenerationDuringBuild = false` and `dexLayoutOptimization = true`, so release and
benchmark builds contain `assets/dexopt/baseline.prof` and R8 puts the startup classes in
`classes.dex` (the release APK now has `classes.dex` + `classes2.dex`). `perf.sh` checks the
profile is in the release APK (`apk.hasBaselineProfile`).

`androidx.profileinstaller` is a dependency (its `ProfileInstallReceiver`, DUMP-protected, is
what Macrobenchmark and the commands below use), but its androidx.startup `ContentProvider` is
removed from the manifest, so nothing extra runs at process start.

### Why there is no `:microbenchmark`

A Jetpack microbenchmark of row drawing / 20-row layout / snapshot load would need the UI code in
an Android library module (a microbenchmark cannot depend on an application module), i.e.
restructuring `:app` for a measurement. The same code is already timed where it matters: on the
release-compiled app, per frame, through `tachyon.draw`, `tachyon.firstDraw`, `tachyon.clockDraw`,
`tachyon.search` and `tachyon.snapshotLoad` trace sections in the Macrobenchmarks (all well below a
millisecond except the first draw, about 3 ms on the emulator), and the algorithms behind them in
JMH on the host. If drawing ever shows up as a hotspot, the cheaper next step is a
`TraceSectionMetric` on a finer section, not a new module.

## Baseline Profile on a sideloaded APK (documentation only)

The Play Store installs profiles at install time; `adb install` does not. After sideloading a
release APK on the Palma, either install the bundled profile and compile with it, or compile
everything:

```sh
# 1. Profile-guided (what CompilationMode.Partial measures):
adb -s <palma serial> shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE \
    -n io.github.akonan.tachyon/androidx.profileinstaller.ProfileInstallReceiver
adb -s <palma serial> shell cmd package compile -m speed-profile -f io.github.akonan.tachyon

# 2. Or full AOT (the APK is tiny; what CompilationMode.Full measures):
adb -s <palma serial> shell cmd package compile -m speed -f io.github.akonan.tachyon

# Verify (API 34+):
adb -s <palma serial> shell dumpsys package dexopt | grep -A3 '\[io.github.akonan.tachyon\]'
#   expect [status=speed-profile] [reason=cmdline]  (or status=speed)
```

Without step 1, `speed-profile` has no profile to use and the app runs JIT-only until the
device's idle background dexopt runs. Both routes were checked on the emulator (status and the
startup numbers in the report); the Palma itself was not touched.

## Renderer modes (`home.renderer`)

| Mode | What it is | Emulator cold start | HOME from app | Keystroke (onDraw done / CPU per frame) |
| --- | --- | ---: | ---: | --- |
| `window` (default) | software window: no RenderThread, no EGL, CPU draws straight into the buffer | 143 ms | 17.5 ms | 14.8 ms / 5.1 ms on one thread |
| `layer` (previous default) | hardware window, root in a software layer uploaded as one texture | 258 ms | 19.7 ms | 12.5 ms + RenderThread ~5 ms / 2.2 + 5 ms |
| `gpu` | plain hardware rendering | 518 ms | 19.0 ms | 11.9 ms + RenderThread ~5 ms / 0.3 + 5.2 ms |

(RenderModeBenchmark, BaselineProfile compilation, medians of 6 iterations, 2026-11-12.)

Most of the emulator's cold-start difference is swiftshader setting up EGL and swapping the
first buffer in software (55-65 ms of `eglSwapBuffersWithDamageKHR` alone); a real GPU makes
the hardware modes cheaper, so the margin on the Palma will be smaller. The software window is
still the simplest pipeline for a static, monochrome, e-ink UI: one thread, no texture upload,
and an invalidated rectangle really is the only region redrawn. Run `RenderModeBenchmark` on the
Tachyon (`PERF_TARGET=device`) to confirm, and switch with `"renderer": "layer"` or `"gpu"` in
`config.json` (a reload that changes the window kind replaces the activity; see `switchRenderer`) if the device disagrees.

Caveat: in `window` mode Android's `dumpsys gfxinfo` and Macrobenchmark's frame metrics see no
frames; use the `tachyon.*` sections, `launching:` slices and `> perf`.

## In-app recorder (`> perf`)

`Perf.kt` keeps 32-sample ring buffers (nanoseconds from `SystemClock.elapsedRealtimeNanos()`,
preallocated `LongArray`, main thread only) for:

| Sample | From → to |
| --- | --- |
| Startup | process start (`Process.getStartElapsedRealtime`) → first launcher draw |
| onCreate → first draw | `onCreate` → end of the first `onDraw` |
| HOME resume | HOME intent or activity restart → next frame committed (software window: next draw) |
| Query | `engine.search` + row building for one query |
| Launch | activation (tap, Enter, gesture) → `startActivity` returned |
| Key → draw | first query edit since the last frame → end of the next `onDraw` |
| Keyboard request → shown | `showIme()` while the keyboard is hidden → first insets callback with the IME visible. It starts at the request, not at the user's input (the 55 ms from finger-down to the request in a swipe are not in it), and it ends when the insets first report the keyboard, which with animations on is most likely the start of the keyboard's slide-in, not its end. On the Palma it is the Boox keyboard's request-to-visible time; the time to a keyboard at rest on the panel still needs the camera timing (D2) |

| Finger down → keyboard shown | `MotionEvent.downTime` of the touch that opened search (a swipe or a tap on the bar, at most 2 s before the request) → the same insets callback. This is the in-app counterpart of the bench's keyboard-ready metric, which starts at finger-down too; it still ends at the first insets report, not at the IME window's first frame |

Startup is recorded once per process: when the system recreates the activity in a running
process, only "onCreate → first draw" gets a sample (before 2026-11-17 Startup then recorded the
process's age).

Shown by the `> perf` command ("Performance stats", last value, p50, max, recent list) and by
`adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity`. The hot-path cost (one or two
clock reads and a store) is guarded by `PerfOverheadTest` (< 1 µs per keystroke mark + record,
debug build). The same marks emit async trace sections (`tachyon.keyToDraw`, `tachyon.homeResume`)
only while tracing is on, and `tachyon.imeShown` for the keyboard sample.

### Persistent perf log

Every sample above is also kept, with its time, in a 512-entry event log in `Perf.kt` (three
stores per sample, no allocation). `PerfLog` drains it 5 s after the launcher leaves the screen
(onStop; only if there is something new), so the app the user opened draws first, and appends
the rows on the io thread to `files/perf/perf-<date>.csv`. Files older than 30 days are deleted.
Each flush also reads the system's start records for this process (`ApplicationStartInfo`,
Android 15) and logs each cold, warm and hot start as `system_start_<type>`: launch intent →
first frame as the system timed it. On the emulator these matched `am start -W` TotalTime within
1 ms (202.31 vs 202 cold, 27.40 vs 27 warm, 28.88 vs 28 and 15.30 vs 15 hot). The system keeps
those records across reboots with timestamps from the boot they happened in, so only records of
the running process are read (newest first, stopping at its cold start); starts of a process that
died before its flush are lost.

Columns: `time,metric,ms,detail` (local time). Metric ids: `startup`, `create_to_draw`,
`home_resume`, `query`, `launch`, `key_to_draw`, `ime_request_to_shown`, `ime_touch_to_shown`,
`system_start_cold|warm|hot` (detail: start reason). Read it with `> Export perf log`, which
writes all kept days to `Download/tachyon-perf-<date>.csv` (MediaStore, no storage permission), or
`adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity perflog` (flushes first).
`PerfOverheadTest` checks the drain and the file format.

## Trace sections (stable names)

`tachyon.onCreate`, `tachyon.preload` (process start: config, snapshot and status off the main thread),
`tachyon.init`, `tachyon.fonts`, `tachyon.configLoad`, `tachyon.snapshotLoad`,
`tachyon.indexBuild`, `tachyon.firstDraw`, `tachyon.draw`, `tachyon.clockDraw`, `tachyon.search`,
`tachyon.stateChange`, `tachyon.homeReset`, `tachyon.activate`, `tachyon.launch`, `tachyon.appsQuery`,
`tachyon.indexRebuild`, `tachyon.frame` (a launcher-window traversal that drew),
`tachyon.drawCause:<caller>` / `tachyon.drawExternal` (inside `tachyon.draw`: who asked for it),
`tachyon.damagePartial` (a launcher
draw with a partial dirty rectangle), `tachyon.lockRequest` (main thread), `tachyon.lockPublish`,
`tachyon.lockRender`, `tachyon.lockEncode`, `tachyon.lockWrite` (the `tachyon-lock` thread); async: `tachyon.keyToDraw`, `tachyon.homeResume`,
`tachyon.imeShown` (keyboard request → first insets callback with the IME visible; measured only with animations 0, see S3).

<!-- report:start -->
## Changes made from the measurements (emulator, before → after)

| # | Problem found | Fix | Before | After |
| --- | --- | --- | --- | --- |
| 1 | Cold start dominated by EGL/swiftshader setup and the first `eglSwapBuffers` (55-65 ms) even with the CPU layer, which also costs a 5.4 MB bitmap + texture upload per frame | `home.renderer` (window / layer / gpu), default `window`: software window (manifest `hardwareAccelerated=false`, hardware flag set before the window is added for layer/gpu) | cold start 258 ms (layer), 518 ms (gpu); `am start -W` 208 ms | 143 ms; `am start -W` 138 ms |
| 2 | WARM start failed `StartupTimingMetric`: `reportFullyDrawn()` was posted after the first frame and nothing drew afterwards | report fully drawn inside the first frame (it is the complete Home) | WARM: benchmark error | TTFD = TTID |
| 3 | Every warm (and cold) start painted twice: hiding the status bar from code started an insets animation after the first frame, forcing a full repaint (a second e-ink update) | `android:windowFullscreen` in the theme: the first layout already has no status bar | WARM: 2 view draws | WARM: 1 (COLD still 2, see below) |
| 4 | IME restarts (`finishComposingText`/`setSelection` without a change) started keystroke samples: bogus key→draw numbers | count a keystroke only when the query text changed | spurious `tachyon.keyToDraw` on HOME | none |
| 5 | No Baseline Profile | Baseline + Startup Profile (1,533 rules) + DEX layout (startup classes in `classes.dex`) | COLD None 249 ms (layer) | COLD BaselineProfile 221 ms (layer); window numbers in the startup table |
| 6 | ProfileInstaller would add an androidx.startup ContentProvider to every cold start | provider removed; only the DUMP-protected receiver stays | – | no extra provider |

### Review fixes (2026-11-12, second pass)

| # | Problem | Fix |
| --- | --- | --- |
| 7 | Every return to Home ran a full LauncherApps + shortcut query on the io thread at normal priority, competing with the resume frame and the launched app | No refresh in onStart unless a LauncherApps callback arrived while stopped or the last refresh is > 30 min old; then delayed 500 ms; refreshes run at `THREAD_PRIORITY_BACKGROUND` |
| 8 | onStart made binder calls on main (registerReceiver for time ticks, sticky battery intent, `isWifiEnabled`) | one receiver (time, battery, Wi-Fi) registered after the first frame for the activity's lifetime; first-frame battery/Wi-Fi read on the io thread; onStart only formats the clock when a tick arrived while stopped |
| 9 | Each frame filled the screen twice (window background + root background) | root background removed (theme background is white) |
| 10 | onStop serialized frecency and queued two fsync'd writes on every launch | `saveState()` writes only what changed |
| 11 | Cold-start init built the search index twice (empty, then with the snapshot) and read secrets | init sets the app list only (pins resolve without an index); the index is built on the io thread after the first frame, or inline on the first search; secrets load lazily |
| 12 | Commands screen read device values (binder/settings provider) on main inside the `>` keystroke | read on io; rows show cached values, one repaint only if a value changed |
| 13 | Minute-tick clock repaints counted as state-change repaints | traced as `tachyon.drawTick`; repaint budgets now use the maximum over iterations |
| 14 | Baseline Profile and benchmarks missed the tap paths | generator taps a pin, the bar and a row; `tapPinToLaunch`, `tapBarToSearch`, `tapRowToLaunch` benchmarks with budgets (positions from the `dumpsys` "Tachyon layout") |
| 15 | Sideloaded APK never got its profile | `ProfileInstaller.writeProfile` once per versionCode after the first frame (io, background priority); perf.sh cleanup installs the profile and compiles `speed-profile` |
| 16 | A user config.json was never measured | `ConfigOverrideStartupBenchmark` (perf/fixtures/config.json) with its own budgets |

### Second-opinion review items (2026-11-13, `docs/speed-research-review-fable.md`)

Emulator, `palma-api36`; "before" = the previous report (15864f9), "after" = this run.

| # | Change | Measured |
| --- | --- | --- |
| 1 | HOME on Home opens search with the keyboard (`home.homeOpensSearch`) | `homeOnHomeToSearch`: state change ≈ 0.8 ms, 1 launcher draw, 2 window frames (search + IME inset), same as swipe up |
| 2 | Frames per interaction: `tachyon.frame` per window frame, `FramesPerInteractionTest`, `frames.*` budgets | open search ≤ 2, keystroke 1, argument keystroke 1, volume key 1, HOME from search 1, launch 0 (all met; table above) |
| 3 | Auto-launch on a unique app match (`search.autoLaunch`, ≥ 2 letters, apps only, once per search) | launches without drawing the one-row list (0 frames before the app) |
| 4 | Argument mode freezes the list; the bar wraps upward | JMH `engineSearch[g cats]` 0.51 → 0.08 µs (the searcher is skipped); 1 frame per key; damage 17% of the view with `regions` |
| 5 | Fallback rows (`search.fallbacks`: Ask agent, Web search) | only when nothing matched; never for `secret ...` |
| 6 | Learned query → item pins (`search.learn`, `QueryMemory`), stable ties | JMH `LearnedBench.engineSearchLearned`: o 15.1, ob 8.7, yt 3.0 µs vs `engineSearch[ob]` 8.8 µs (unchanged) |
| 7 | Taps ignored 500 ms after a launch (`eink.launchTapGuardMs`) | instrumented: double tap on a pin launches once |
| 8 | Region damage (`eink.damage` regions vs full) | damage per keystroke 100% → 37%, volume key 100% → 15%, argument key 100% → 17%; but main-thread `doFrame` 5.5 → 12.4 ms and key → draw 14.5 → 23.0 ms (typeObs), volume key `doFrame` 5.8 → 10.9 ms. The extra time is outside `onDraw` (draw itself 0.39 → 0.37 ms), i.e. in the software surface lock/post with a partial dirty rectangle (most likely the copy-back of the undamaged area). It broke the keystroke budgets, so **`full` stays the default**; `regions` is opt-in for the Palma A/B (review spike A: only worth it if the panel updates less for smaller damage) |
| 9 | Repaint coalescing (`eink.coalesceMs`, default 0) | instrumented: a 6-key burst with 400 ms draws at most 3 times and ends on the final query. Suggested Tachyon start: 150-250 ms, then film it (review spike B) |
| – | Config snapshot: cold start reads `filesDir/config-override.snapshot`, the external `config.json` only after the first frame | `tachyon.configLoad` unchanged (table above); no external-storage read before the first frame |
| – | Onyx `EpdController` only on explicit commands, first failure disables it; `VISIBLE_PASSWORD` removed (secrets use `PASSWORD`); narrowing keeps the full match set (test) | – |
| – | Baseline Profile regenerated with the new paths (HOME toggle, argument mode, fallbacks) | 1,872 rules (after the review fixes) |
| R1 | Config snapshot: unmounted/unreadable external storage is "unknown", never "no config.json" (snapshot and config kept, retried every 5 s for a minute and on the next start; reload and in-app edits report it) | no change to `tachyon.configLoad` (3.0 ms) |
| R2 | HOME on Home requires window focus and no `FLAG_ACTIVITY_BROUGHT_TO_FRONT` (shade, Boox control centre, dialog or translucent app over Home: HOME only shows Home). `inFront` stays cleared only in `onStop`: the system pauses the launcher right before a HOME `onNewIntent`, so clearing it in `onPause` broke the toggle (checked with real HOME key events) | `homeOnHomeToSearch` 1 draw, 1 frame; instrumented test with the notification shade |
| R3 | Frames per interaction asserted on the max of every rep; the launch rep must launch exactly once; auto-launch off in that test; keyboard arrival settled before keystroke reps (it moved the bar once, a frame that belongs to "open search") | all `frames.*` max within budget, both damage modes |
| R4 | `tachyon.frame` now = launcher-window traversal in which a launcher view drew (`Perf.traversals` counts all) | `swipeUpToSearch` / `homeOnHomeToSearch` 2 → 1 frame (the IME-inset traversal drew nothing) |
| R5 | Auto-launch: query edits after a successful launch are ignored (no search, no repaint) until Home resets or the launcher is back in front | instrumented |
| R6 | Tap guard armed for keyword actions and fallback rows that open another activity | instrumented |
| R7 | Argument mode: keyword search uses the learned memory, so the space never reorders the list | JVM test |
| R8 | Coalescing: generation check skips a deferred frame that another traversal already drew; cancelled on stop and detach | – |
| R9 | Learned pairs forgotten on hide and when an app leaves the catalog | JVM test |

### HOME return and search open, action plan S3 and H1 (2026-11-14, `docs/research/home-search/action-plan.md`)

Emulator `palma-api36` (`emulator-5584`, Gboard, animations 0, launcher-bench stub apps
installed), `TRACES=1 SKIP_JMH=1 SKIP_STARTUP=1 SKIP_RENDER=1 SKIP_INSTRUMENTED=1 scripts/perf.sh`
for every A/B; medians pooled over all iterations of the runs (15 per run), 95% bootstrap CI of
the median difference (4,000 resamples). Noise floor from two runs of the unchanged build (A/A):
single "slower"/"faster" calls of up to +0.8 ms on keystroke maxima, +0.2 ms on state change and
+7 ms on `swipeToLaunch.targetLaunching` appear with no code change, so only a shift beyond that
counts. One change at a time; each kept only if nothing got slower beyond noise.

| # | Change | Before (n) | After (n) | Verdict |
| --- | --- | --- | --- | --- |
| S3 | `tachyon.imeShown` (async: `showIme()` while the keyboard is hidden → first insets callback with the IME visible) in `Perf.kt`/`LauncherActivity`, plus the in-app sample "Keyboard request → shown" (`> perf`); `tachyon.imeShownFirstMs` in `swipeUpToSearch`, `tapBarToSearch`, `homeOnHomeToSearch` | 2 runs of the unchanged build (n=30) | X3: 3 runs (n=45) | **kept**. Open search → keyboard ready (Gboard): swipe up **66.6 ms** (p10 66.4, p90 66.9, run medians 66.60/66.66/66.65), tap bar **62.6 ms** (p90 63.2), HOME on Home **59.9 ms** (p90 61.4). Nothing slower: stateChange swipe 0.83 → 0.85 (CI −0.02 to +0.08), tap bar 1.03 → 0.90 (−0.24 to −0.01), HOME on Home 0.85 → 0.90 (−0.08 to +0.12); typeObs keyToDraw avg 14.03 → 14.13 (−0.37 to +0.64), max 15.50 → 15.50, search avg 0.11 → 0.12 (−0.00 to +0.02); argumentTyping keyToDraw 14.42 → 13.94 (−1.01 to +0.24); frames and draws unchanged (1/1, 3/3). Budgets 1.5 × median: swipe 100, tap bar 94, HOME on Home 90 ms (moved off frame multiples on review: 92 / 88 / 85). **Scope (review):** the figure is *keyboard request → insets report it visible, animations 0*; all S3 numbers are 0x (perf.sh forces 0), they are frame-quantised (four 16.7 ms frames), and a 1x run could not be made (below). "Nothing slower" covers the interaction metrics listed, at about ±0.7 ms resolution on key-to-draw averages; it did not cover the HOME tail, which was checked separately (H2b) |
| H1a | Measurement only: `homePressAfterAutoLaunch` ("photos" auto-launches Google Photos, HOME, count for 1 s) and `homePressFromSheet` (pin Actions sheet, HOME, 1 s) benchmarks; `HomeFramesExperiment` (X6); every journey waits past the minute when the boundary is < 10 s away (`avoidMinuteBoundary`) | 3 S3 runs (n=45) | 2 runs (n=30; `tapBarToSearch` n=29: one iteration produced no measurement) | **kept**. No metric slower beyond the A/A noise (largest: argumentTyping keyToDraw 13.94 → 14.58, typeObs draw avg 0.43 → 0.49 ms; the app APK is unchanged in this step). The guard removes a harness flake: in the first A/A run `swipeToLaunch` and `tapPinToLaunch` failed `framesCount.maximum ≤ 0` once each; both traces were a clock minute tick on Home (`tachyon.drawTick`, 18:22:00 and 18:26:00) before the swipe/tap, not a launch frame |
| H1 | X6, frames and view draws in the 1 s after HOME (`HomeFramesExperiment`, n=10 per path, 5 across a minute) | – | – | **no fix needed**: from an app 1/1, search with text 1/1, a sheet 1/1, after an auto-launch 1/1, across a minute change 1/1 (frames/draws in every iteration), 0 keyboard shows, 0 tick draws. A first X6 run with a 5 s guard had two 2-frame iterations; both second frames were `tachyon.drawTick` at a real minute boundary (19:29:00, 19:32:00), not the HOME path. So none of the candidate causes (`onStop` → `goHome()` while invisible, `onStart` → `updateClock`, `onWindowFocusChanged` → `applySystemBars`) adds a frame on the emulator, and no code was changed for H1. In `perf.sh` (2 runs, n=30): `homePressAfterAutoLaunch` 1 frame, 1 draw, 0 keyboard shows in every iteration, HOME first frame 21.5 ms (p90 25.4); `homePressFromSheet` 1/1, `tachyon.homeReset` 0.35 ms. Budgets: after auto-launch draws median ≤ 1, max ≤ 2 (the documented insets exception); from sheet draws max ≤ 1, frames max ≤ 1 |
| H2 | X2, HOME first frame against other launchers (`launcher-bench` session `home-n200`: tachyon (this dist APK, sha256 `1f128c7a…cba1a`), MinimalSF, Pie, Pixel Launcher, Olauncher; n=200 per launcher and scale, 10 interleaved rounds, 0x and 1x, `--load-gate 4 --home-load-gate 4`) | – | – | **not separable from the fastest within about ±3 ms (95%), not the best tail** ("tied" = not resolvable; round-clustered CI half-widths 1.4-2.6 ms, so a true 2-4 ms difference would be detected 80 % of the time). Medians (ms) 0x / 1x: Palma 21.5 / 22.1, MinimalSF 20.7 / 21.7, Pie 22.0 / 21.8, stock 22.5 / 21.8, Olauncher 23.8 / 23.0. Within-round paired difference to Tachyon (median of the 10 per-round block differences, bootstrap 95% CI), 0x: MinimalSF +0.3 [−3.9, +1.9], Pie +1.6 [−3.9, +3.1], stock +1.0 [−5.0, +5.8], Olauncher +1.3 [−1.3, +4.7]; 1x: MinimalSF +0.1 [−3.5, +2.1], Pie −1.3 [−2.7, +1.6], stock −0.3 [−2.7, +3.0], Olauncher +1.4 [−2.2, +3.7]: every CI includes 0. (The pooled, unpaired comparison separates only Olauncher at 0x, +2.3 [+0.2, +4.4] slower than Tachyon.) Tail: Tachyon has the **worst** p90 of the five, 53.7 ms at 0x (others 28.4-34.2) and 41.4 at 1x (others 29.5-34.7); rows over 40 ms: Tachyon 34/200 (0x) and 21/200 (1x), others 8-15. Tachyon had 1 such row in rounds 1-3 and 54 in rounds 4-10, and 14 of 98 at 0x even with host load1 ≤ 4 (others 1-8); see H2b for the cause. HOME settled at 1x stays a loss: Tachyon 533 ms, MinimalSF 532, stock 377, Pie 266, Olauncher 266 (opaque window, see H3 in the plan, not in scope). No launcher code changed; `homePressFromApp.homeLaunchingFirstMs` (60 ms) stays the regression guard |
| H2b | Review: is the HOME tail an S3 regression? `launcher-bench` session `home-apk-ab`: S3 dist APK `1f128c7a…` vs pre-S3 APK `f78aacc8…` (`tachyon-pre`), HOME only, 0x, 300 returns each in 2 interleaved rounds (150 per process; full setup at each APK switch); raw traces of every return over 40 ms | pre-S3: n=300 | S3: n=300 | **no S3 regression resolvable**. Median 20.1 → 20.5 ms (S3 − pre +0.35 [−0.8, +2.1]); p90 28.1 → 27.8; returns over 40 ms 10 → 18 of 300 (+2.7 points [−0.7, +6.0]); both APKs show the slow mode, in round 1 more than in round 2 (pre 9/1, S3 15/3). Key to intent 4.07 / 4.03 ms. The 28 slow traces put the extra 25-40 ms in system-side work: `dequeueBuffer` of the window's new BLAST buffer queue (11), `relayoutWindow` in system_server (4), unlock → `queueBuffer` (4), the draw (2), before the HOME intent (7). Tachyon's software window gets a new surface and buffer queue on every return, so each return pays a gralloc allocation that the emulator stalls under host load (host swap ~76 GiB in use, load1 > 4 on 550 of 600 rows). The earlier guess "software renderer reacting to host contention" is withdrawn; the mechanism above is from traces, whether other launchers avoid the allocation was not checked. No code changed |
| R1 | Review, measurement only: the minute guard also runs at the end of every HOME benchmark's setup (`guardMeasuredWindow()`, 5 s; `HomeFramesExperiment` too, except across-minute); budgets: `homePressAfterAutoLaunch`/`homePressFromSheet` `imeShownCount.maximum ≤ 0`, `homePressFromApp.framesCount.maximum ≤ 2`, imeShown medians 92 / 88 / 85 ms, `<bench>.droppedIterations ≤ 0` on the four HOME benchmarks (`perf_report.py` now reports `droppedIterations` = iterations − smallest per-metric n for every benchmark and lists them in the report) | 2 H1a runs (n=30) | 1 run (n=15) | **kept**. No HOME or keyboard metric slower: homeLaunching from app 19.76 → 20.10 [−0.80, +1.28], after auto-launch 21.53 → 21.67, imeShown swipe 66.64 → 66.65, tap bar 62.86 → 62.66, HOME on Home 59.76 → 60.31 [−0.47, +1.87]. One pooled CI excludes 0: tapPinToLaunch activate 2.12 → 2.43 [+0.02, +0.47]; its journey and the app are unchanged in this step and its A/A run medians differ by 0.22 ms, so it is drift. Proposed `homePressAfterAutoLaunch` frames/draws max ≤ 1 **reverted to ≤ 2**: in this run iteration 0 drew twice, the second draw a `tachyon.drawExternal` system traversal after `windowInsetsControlChanged` (the documented insets exception), not a launcher redraw |
| R2 | Review: X3 at animation scale 1 (`swipeUpToSearch`, `tapBarToSearch`, `homeOnHomeToSearch` with Gboard, scales 1) | – | – | **not measurable** with the current journeys: `swipeUpToSearch` fails in metric aggregation (IndexOutOfBounds, twice), `tapBarToSearch` cannot find the bar, `homeOnHomeToSearch` counts 0 frames. So `tachyon.imeShown` is documented as an animations-0 figure only; with animations on it most likely ends at the start of the keyboard's slide-in. The launcher-bench soft variant measures the keyboard at rest instead (Tachyon 122 ms at 0x, 323 ms at 1x from finger-down) |
| R3 | Review, measurement only: `guardMeasuredWindow()` also at the end of the `StartupBenchmark`, `ConfigOverrideStartupBenchmark` and `RenderModeBenchmark` (cold start, HOME from app) setups | full run 2026-11-15T04:54Z: `startup[WARM_BaselineProfile]` iteration 5 at 05:32:00 UTC drew twice, a `tachyon.drawTick` minute tick | full runs 05:35Z and 06:17Z | **kept**. The 05:35Z run still failed `WARM_BaselineProfile.viewDrawsCount.maximum ≤ 1` once: iteration 0, second draw `tachyon.drawExternal` after `windowInsetsControlChanged` (no tick), the system insets redraw known from COLD and HOME-from-app, seen on WARM once before (2026-11-12, 1 of 3). The 06:17Z run passed with WARM 1 draw in 8/8. App APK identical in all three runs (sha256 `1f128c7a…`); budget left at ≤ 1, so this rare system redraw can still fail a run |

Resolution of these A/Bs (review): iterations of 2-3 runs are pooled as if independent, so the CIs
are narrower than the run-to-run drift. With no app change (S3 → H1a, same APK) argumentTyping
keyToDraw moved 13.94 → 14.58 ms (CI [+0.21, +1.12]) and typeObs draw avg 0.43 → 0.49; run medians of
key-to-draw averages spread by 0.5-1.0 ms between runs of one build. Shifts under about 0.7 ms on
key-to-draw averages (and about 0.3 ms on activate/state change) are not resolvable with 2-3 runs; the
verdicts above hold at that resolution. HOME launching from an app: baseline runs 19.3 / 19.0 ms, S3
runs 19.9 / 19.7 / 20.0, H1a 19.6 / 19.8, R1 20.1 (+0.7 ms, inside the 60 ms budget; the same-APK
bench check H2b resolves no S3 effect on HOME at ±2 ms).

The emulator keyboard (Gboard, animations 0) is not the Boox keyboard: `tachyon.imeShown` is a
regression guard here. On the Palma, `> perf` shows "Keyboard request → shown" for the real
keyboard.

Final check after the review (full `scripts/perf.sh`, 2026-11-15T06:17Z, all steps, run
`build/perf/20261115T061705Z`): **PASS**, 92 budgets ok, 0 violated; JVM 241, instrumented 37, JMH 28
within budget; imeShown swipe 66.6 ms, tap bar 62.8, HOME on Home 60.5; 1 frame and 1 draw in all 15
iterations of `homePressFromApp`, `homePressFromSearch`, `homePressFromSheet` and
`homePressAfterAutoLaunch`, 0 keyboard shows, 0 dropped iterations on them; HOME first frame from an
app 17.9 ms, after auto-launch 19.0 ms. The two full runs before it failed one budget each (R3). The
release build is byte-identical to `dist/tachyon-release.apk` (`1f128c7a…`): no app code changed
in the review, so the dist APK was not rebuilt. `scripts/test.sh`: 241 JVM tests, 0 failed.

Earlier final check (full `scripts/perf.sh`, 2026-11-14T20:30Z, all steps): **PASS**, 84 budgets ok, 0
violated; JVM 241, instrumented 37, JMH 28 within budget; `swipeUpToSearch` imeShown 66.6 ms,
`tapBarToSearch` 62.8, `homeOnHomeToSearch` 60.0; `homePressAfterAutoLaunch` and
`homePressFromSheet` 1 frame and 1 draw in all 15 iterations. `scripts/test.sh`: 241 JVM tests,
0 failed. `dist/tachyon-release.apk` rebuilt from this build (549,506 B).

### Lock-screen dashboard, WI-1 to WI-6 and WI-8 (2026-11-15)

Emulator `palma-api36`. Rule: one change at a time, tests and the relevant benchmarks after each,
kept only if no metric got slower beyond noise, with the feature **on** for the final verdict
(`perf.sh` now pushes `perf/fixtures/lockscreen-on.json` as `config.json` for every benchmark;
`perf/fixtures/config.json` also has `lockscreen.enabled`). "Before" = the dist APK of
2026-11-15T06:17Z (sha256 `1f128c7a…`), measured again in the same session wherever an emulator
number is compared (`TARGET_APK=dist/tachyon-release.apk scripts/perf.sh`, new in
`perf.sh`), because the emulator drifted by up to ±30 ms on cold start between runs of the same APK.

| # | Change | Before | After | Verdict |
| --- | --- | --- | --- | --- |
| WI-1 | `lockscreen` config section (`LockscreenConfig`, parser, errors keep it off) and pure `LockSchedule` in core; 4 config + 7 schedule JVM tests (alignment, both window ends, wrap past midnight, Helsinki DST both ways) | JMH `ConfigBench.loadDefaultConfig` 19.03 µs, 74,656 B/op | first version with the section in `default-config.json`: 20.32 µs, 78,776 B/op (+7 %, more JSON to parse on every cold start) → **reworked**: defaults live in code, the bundled JSON has no section: 19.84 / 19.37 µs, 74,680-74,720 B/op | **kept (reworked)**; within noise (±0.3-2.5 µs between runs) |
| WI-2 | `DashboardLayout.Variant.LOCK` (07 metrics in the same `layout()`/`draw()`), `Ui(width, mono)` palette, threshold through a colour-matrix layer, `DashboardData` + `fingerprint()` in core; `LockRenderTest` (3) and `DashboardDataTest` (4) | startup subset, dist APK same session: COLD BaselineProfile 175 ms, WARM 28.2, HOT 19.5 | COLD 143, WARM 26.3, HOT 21.5; COLD Full/None and HOT None moved the other way (noise ±30 ms cold, ±4 ms hot in single runs) | **kept**; first-frame code touched only by the `Ui` constructor (3 colour fields) |
| WI-3 | `LockScreen` publisher on its own `tachyon-lock` thread (background priority): fingerprint skip, atomic write to `Pictures/`, MediaStore fallback, Onyx/file/recorder sinks; `LockPublishTest` (6) | – | render **8.0 ms**, PNG encode **24.7 ms**, main-thread request **0.01 ms** (`LockScreenBenchmark.publish`, medians, n=10); 824×1648, 23-24 KB; adb end to end 40-62 ms; unchanged content: 0 renders | **kept**; not referenced before the first frame (`Perf.lockTouchedBeforeFirstDraw` false; nothing of it is loaded while the feature is off) |
| WI-4 | `> Update lock screen`, `> Restore Boox screensaver`, adb `PUBLISH_LOCKSCREEN` (cold process: config from the snapshot) | JMH `engineSearch[""]` 0.298 µs, `keystrokeFullScan[settings wifi]` 3.0, `buildCatalogAndIndex` 558 | 0.312, 3.0, 565 (one more `>` row) | **kept** (noise) |
| WI-5 + WI-6 | after-unlock publish (`USER_PRESENT`/`SCREEN_ON` in the existing receiver, one boolean in `onResume`, posted after the first frame, deferred while typing) and awake cadence (`setWindow(RTC)` non-wakeup alarm, `LockScreenReceiver`, minute-tick catch-up); `LockTriggerTest` (5); `FramesPerInteractionTest` gets a lock publish | interaction benchmarks, dist APK same session (n=15) | lock on, 2 runs pooled (n=30), median difference [95 % bootstrap CI]: typeObs key → draw 14.98 → 14.99 ms (+0.01 [−0.19, +0.22]); HOME from app first frame 18.45 → 18.05 (−0.40 [−1.28, +0.31]), resume 16.79 → 16.09; HOME from search 13.24 → 12.94; open search → keyboard 66.55 → 66.52; activate swipe 2.60 → 2.95 (+0.35 [−0.03, +0.57]), search 2.61 → 2.77, tap pin 2.60 → 2.57, tap row 3.18 → 3.31 (all CIs include 0; the H-series drift of these is ±0.3 ms); frames and draws identical on every interaction; lock publish **0 frames** (`frames.lockPublish.*`); `lockRenderCount` 0 in every startup, HOME return and typing iteration | **kept** |
| A/B | interleaved `am start -W` (4 rounds, A = dist, B = this build with lock off / unlock only / unlock + cadence; 8 cold + 15 HOME per variant and round, one discarded cold start after each install) | – | before the profile refresh: cold A 77.0 vs off 76.5 / unlock 79.0 / full 78.0 ms (CIs ±4-8 ms, all include 0), HOME A 14.5 vs 16.0 / 15.0 / 15.0. (A first run on an emulator that had been up for 5 h read A 170 vs B 190-199 ms with 1-1.8 s outliers in one round; the emulator then went down and the rerun on a fresh one is the figure above.) | WI-5 and WI-6 separately: no resolvable difference |
| P | Baseline Profile regenerated (`scripts/baseline-profile.sh`): the new `Ui(I, Z)` constructor and shifted `LauncherActivity$$ExternalSyntheticLambda` numbers no longer matched the old rules, so part of the first-frame code ran unprofiled. 1,872 → 2,248 rules; no `LockScreen`/`LockSchedule` class in it (only the in-app dashboard's `DashboardData`, non-startup) | A/B as above | cold A 78.5 vs off 76.5 / unlock 77.0 / full **75.0** (−3.5 [−6, −1]); HOME A 15.0 vs 14.0 / 13.0 / **13.0** (−2.0 [−4, −1]) | **kept** |

Memory (cold start + 6 s, 2 × 4 starts): PSS dist 15.7 MB, lock off 15.8, lock on 15.9 (Java heap
3,320 → 3,404 KB). The start right after enabling it (a real render) read 21.8 MB: the 5.4 MB
bitmap plus the threshold layer are freed after the publish, but the native allocator keeps the
pages for a while. Release APK 549,506 → 578,438 B (budget 1.5 MB).

Final check (full `scripts/perf.sh`, 2026-11-15T11:39Z, run `build/perf/20261115T113910Z`, lock on
in every benchmark): **PASS**, 106 budgets ok, 0 violated; JVM 256, instrumented 51 (was 37), JMH 28
within budget. `LockScreenBenchmark.publish`: render 6.8 ms, encode 23.7, write 5.0, whole publish
36.6, main-thread request 0.004 ms; `skipUnchanged` 0.29 ms and 0 renders; `lockRenderCount` 0 in
every startup (COLD/WARM/HOT × 3 modes), HOME-from-app and typeObs iteration; frames per
interaction unchanged (open search 1, keystroke 1, argument keystroke 1, volume 1, HOME from search
1, launch 0) and lock publish 0. HOME from an app 17.93 ms (06:17Z: 17.90), typeObs key → draw
15.61 (15.24; same-session A/B above: +0.01), HOME `am start -W` 14 ms. Cold start reads 78.7 ms
against 140 in the morning: the emulator was restarted (a fresh emulator starts the launcher about
twice as fast as one that has run for hours; the same-session A/Bs above are the comparison).
The run before it failed one instrumented test: `homeFromSearch` drew 2 frames once in 7 reps,
the second a frame with no launcher draw cause (the clock's minute repaint, not the lock code: the
publish draws nothing). `FramesPerInteractionTest.measure()` now keeps every measured window clear
of the minute boundary, as the benchmarks already did. `dist/tachyon-release.apk` rebuilt
from this run (578,438 B, sha256 `c85666ab…ef018`).

Not measured here (needs the phone, plan section 7): whether Boox shows the image, the panel
time of a black-and-white versus gray image, render/encode on the Palma CPU (device budgets are
the plan's guesses, 60 and 250 ms), `USER_PRESENT` on Boox's keyguard, and alarm delivery under
Boox's power manager.

### Lock-screen dashboard, review fixes (2026-11-15 afternoon)

Nine review findings on WI-1 to WI-6/WI-8; all were verified as real in the code and fixed. Emulator `palma-api36` (emulator-5580),
feature **on** (`perf/fixtures/lockscreen-on.json`) in every benchmark. "Before" = the dist APK of
11:39Z (sha256 `c85666ab…ef018`), measured in the same emulator session with the same (new)
benchmark code through `TARGET_APK`; "after" = this build (Baseline Profile regenerated after the
change: new lambdas in `LauncherActivity` shift the `$$ExternalSyntheticLambda` numbers; still no
`LockScreen` class in it).

| # | Change | Before | After | Verdict |
| --- | --- | --- | --- | --- |
| F1 | A scheduled request the schedule declines (outside hours, battery, cadence off) no longer takes the 30 s gap; the gap clock is `elapsedRealtime` (counts deep sleep); a refused `UNLOCK` stays pending and is retried once after the gap | a 23:00 tick delivered on wake (outside hours) swallowed the unlock 1.5 s later | `LockPublishTest.aScheduleSkipDoesNotSwallowTheNextUnlock` | **kept** (lock thread only) |
| F2 | Budgets that can fail: `lockRequestCount`, `lockPublishCount` (and `lockRenderCount`) max 0 in COLD/WARM/HOT startups, `homePressFromApp` and `typeObs`, measured with a publish really pending (image removed; the HOME and typing benchmarks really sleep, wake and `wm dismiss-keyguard`, and check `dumpsys` `lockPending`); `lockEarlyInitCount` max 0 (trace section emitted if `LockScreen` is class-initialised before the first frame); `tachyon.lockArmFirstMs` ≤ 0.3 | dist APK with the new benchmarks: **14 violations**: lock requests inside `typeObs` in 14 of 15 iterations and `homePressFromApp` in 7 of 15 (renders in 3 and 2), and in the first HOT iteration of each A/B round (the stale "left the launcher" lambda and the every-tick catch-up of the old build) | this build: 0 in every iteration of every one of them | **kept**; the new budgets catch the old behaviour |
| F3 | `> Restore Boox screensaver` stores a "restored" marker: automatic publishes keep the file current but do not re-point until `> Update lock screen`/adb publish, or `enabled` off and on | the next unlock or tick re-pointed Boox at Tachyon's file | `LockPublishTest.restoreHoldsUntilAManualPublish` (TICK, CATCH_UP, UNLOCK after restore: sink unchanged; manual publish re-points) | **kept** |
| F4 | Minute-tick catch-up only when the tick is > 90 s overdue (alarm window 60 s + margin); the state file and a `TachyonLock` log line name the trigger (`TICK`/`CATCH_UP`/`UNLOCK`/...) for E6 | catch-up fired at every quarter hour, beating the alarm | – | **kept** |
| F5 | `SCREEN_ON` fallback: `onResume` only checks booleans and posts; the keyguard query runs in the delayed runnable; still locked keeps the flag; `SCREEN_ON` after the resume also posts | binder call in the unlock resume frame; publish lost if the resume came first | `LockTriggerTest.screenOnFallbackChecksTheKeyguardLaterAndPublishes` | **kept** |
| F6 | Tests: real sleep/wake/`wm dismiss-keyguard` → exactly one publish; cadence arming with a fixed clock (10:07 → 10:15, 23:05 → 09:00 next day) instead of the wall clock; leave-then-3 s path; quick-return cancellation; cold-process adb publish in `INSTRUMENTED=1 scripts/test.sh`; main-thread request test bound 2 ms → 0.5 ms | 51 instrumented | **58** instrumented, cold publish 54 ms | **kept** |
| F7 | The "left the launcher" runnable is a field, removed in `onResume`, and returns when in front | stale lambda published during typing after a quick return | `aQuickReturnCancelsTheStoppedPublishWhileTyping` | **kept** |
| F8 | `armLockCadence`: main thread only posts to `AppGraph.io` inside `tachyon.lockArm` (class init, `HandlerThread` and the alarm binder call off the main thread); the adb trigger makes its request on the main thread, so `LockScreenBenchmark` measures the main-thread part | class init + thread start on the main thread after the first frame, unmeasured | `tachyon.lockArmFirstMs` < 0.01 ms (COLD), `tachyon.lockRequestFirstMs` 0.01 ms (main thread) | **kept** |
| F9 | A forced request displaced from the one-slot queue gets `onDone` with "superseded" (the adb `PendingResult` finishes); receivers read `LauncherEngine.sharedConfig` (`@Volatile`, written with `config`; the main thread keeps the plain field) | one `PendingResult` left open until the broadcast timeout | `LockPublishTest.aSupersededQueuedForcedRequestIsFinished` | **kept** |

Interaction and startup benchmarks, before vs after (one run each, n=15 interaction / 8-10 startup,
median difference [95 % bootstrap CI]): HOME from app first frame 17.47 → 17.14 ms (−0.33 [−0.77,
+0.98]); typeObs key → draw 15.42 → 15.38 (−0.04 [−0.50, +0.43]); argumentTyping key → draw 16.02 →
15.83; COLD BaselineProfile 78.5 → 76.4 (−2.1 [−8.5, +4.4]); WARM BaselineProfile 22.9 → 24.1 (+1.2
[−3.3, +9.9]); HOT BaselineProfile 17.4 → 21.7 (+4.3 [−3.1, +9.7]); HOME from search resume 13.24 →
14.15 (+0.90 [+0.20, +1.21]); every frame and draw count identical. The two worst were re-measured
interleaved (3 rounds × before/after, n=45 / 24): HOME from search 14.01 → 14.14 (+0.12 [−0.59,
+0.38]), HOT 17.55 → 14.77 (−2.78 [−6.13, +3.28]): noise. One HOT iteration of 24 in the "after"
rounds drew twice (no lock request or publish in it; the rare system-driven HOT redraw listed
below); the full run's 24 HOT iterations all drew once.

Final check (full `scripts/perf.sh`, run `build/perf/20261115T140118Z`, lock on): **PASS**, 120
budgets ok, 0 violated, 0 skipped; JVM 256, instrumented 58, JMH 28 within budget. Lock publish:
render 6.7 ms, encode 23.4, write 5.6, whole publish 37.2, main-thread request 0.01 ms; unchanged
0.28 ms with 0 renders; 0 launcher frames. COLD BaselineProfile 77.7 ms, HOME from app 17.4 ms,
typeObs key → draw 15.8 ms, HOME `am start -W` 15 ms; PSS after the run 17.3 MB (11:39Z: 17.2);
release APK 580,790 B (+2,352). `dist/tachyon-release.apk` rebuilt from this run (sha256 `2a78b427…82d9bd6`). `perf/history.csv` also has the rows of the before/after subset runs
(`SKIP_*`, `TARGET_APK`), labelled with the current commit.

### Runtime renderer switch (2026-11-15 evening)

Bug found in the HOME-tail review: a reload that changed `home.renderer` between `window` and
`layer`/`gpu` called `recreate()`, but the relaunch preserves the window and its ViewRootImpl, so the
renderer stayed the one the window was created with until the process died (gfxinfo: software start +
gpu config + `RELOAD_CONFIG` drew no hardware frames; the window flag changed anyway). Fix:
`LauncherActivity.switchRenderer` replaces the activity, only when the window kind changes (in front:
`finish()` + start Home with `FLAG_ACTIVITY_NO_ANIMATION` and no close transition; stopped: `finish()`
only, the next HOME creates it). `dumpsys activity` now prints `renderer config=.. hwWindow=..
vri=hw|sw layer=..`. Test: `RendererSwitchTest` (2 instrumented tests: window -> gpu -> layer ->
window in front, with "no new instance for gpu <-> layer and for a plain reload"; gpu while Settings
is in front, then HOME). It fails on the old code (`ViewRootImpl hardware renderer expected:<true>
but was:<false>`). The Baseline Profile was regenerated (2,261 -> 2,258 rules), because the changed
`LauncherActivity` shifted R8's synthetic lambda classes and part of the startup rules no longer
matched (the same effect as row P above): with the old profile, cold start was +3 to +5 ms in an
ABBA test (5 + 5 startup runs, run-clustered CI above 0 for 6 of 55 metrics).

| check | before (pre-fix source, same emulator session) | after | verdict |
| --- | --- | --- | --- |
| full `scripts/perf.sh` | `build/perf/20261115T192426Z`: PASS, 120/120 budgets, JVM 256, instrumented 58 | `build/perf/20261115T220617Z`: PASS, 120/120 budgets, JVM 256, instrumented 60 (+ `RendererSwitchTest`) | **kept** |
| startup A/B, 4 + 4 interleaved startup-only runs (old, new, new, old, new, old, old, new; `TARGET_APK`), run-clustered bootstrap 95 % CI of the median difference | COLD BaselineProfile 76.4, Full 78.3, None 78.6; WARM BP 24.8; HOT BP 17.5 ms | 76.1 (-0.3 [-3.8, +4.7]), 78.3 (0.0 [-2.2, +2.5]), 79.7 (+1.1 [-1.0, +4.1]); 24.0 (-0.7 [-2.6, +0.4]); 16.1 (-1.4 [-2.0, +1.8]) | no slowdown: 1 of 55 startup metrics with CI above 0 (`COLD_None` `tachyon.onCreate` +0.43 [0.00, +0.81]), 2 below 0 |
| interactions, single full runs (no ABBA) | before vs after-final: 15 of 139 ms metrics "slower" and 12 "faster" on an iid bootstrap | the same comparison between two runs of identical code gives 11 / 7 and 8 / 5 | within the run-to-run spread; none of the changed code runs on HOME, keystroke or launch paths |

A full run with the fix and the stale profile (`build/perf/20261115T200615Z`) failed 3 budgets:
`homePressFromApp` `lockRequest/Render/PublishCount.maximum` = 1 in iteration 0 only (a publish inside
the measured window). The final run with the regenerated profile passed it 15/15; no lock code changed.
`dist/tachyon-release.apk` rebuilt from the final build (581,450 B, sha256 `e8114c1d…`).

### Fastest-on-each-metric run (2026-11-16, launcher-bench regime H)

One change at a time, each behind a constant in `Exp.kt`, each measured with launcher-bench on a
cold-booted `palma-api36` emulator (regime H, emulator-5584) against the leaders of that metric.
Medians in ms with the 95 % interval, 0x / 1x animation scale. Sessions and raw rows:
`launcher-bench/results/`; APK of every step: `build/goal/`.

| # | change | target metric: before -> after | leader after | other metrics | verdict |
| --- | --- | --- | --- | --- | --- |
| C1 | **Flick opens search early.** On Home a vertical swipe is decided as soon as it has moved the platform paging slop (16 dp) at 600 dp/s or more on average, instead of only after 12 % of the height; `requestUnbufferedDispatch` on the Home touch stream | keyboard ready (`search_open_input_to_ready_ms@q1-soft`, n=20): 121.3 [115.6, 125.3] / 317.7 [315.3, 319.4] -> 82.6 [79.9, 86.1] / 279.7 [277.0, 285.5] (`goal-kbd-base`, `goal-kbd-c1`) | KISS 81.2 [78.7, 84.6] / 276.5 [273.8, 278.5]: a tie | search steps 5 as before; 259 JVM + 61 instrumented tests pass (new `fastFlickOpensSearchEarlyAndSlowDragDoesNot`) | **kept** |
| C2 | **Instant keyboard on LCD, first form (taking control).** The keyboard's show animation is taken over (`controlWindowInsetsAnimation`) and finished at once. Only when the panel is LCD (`eink.panel`, `auto` = e-ink on Onyx/Boox) | keyboard ready (n=20): 82.6 / 279.7 -> 65.6 [63.3, 71.5] / 66.9 [64.5, 68.7] (`goal-kbd-c2`) | KISS 76.2 [73.7, 79.4] / 274.4 [270.4, 280.2], Pie 89.7 / 324.6 | decisive input to frame 215.1 / 217.0 (KISS 210.6 / 232.1). **The full `scripts/perf.sh` run, done only at the end (`build/perf/20261116T181347Z`), failed 2 budgets and 1 test: `swipeUpToSearch` and `tapBarToSearch` `viewDrawsCount` 2 (budget 1), `EinkInteractionTest.uniqueAppMatchLaunchesWhileTyping` one draw too many.** Cause: to start a controlled animation `InsetsController` invalidates the whole window, so the launcher repaints the same pixels once more. The stock path draws once | kept at first, then **replaced by C7** (one repaint per interaction is a rule, also on LCD) |
| C7 | **Instant keyboard on LCD, final form (zero animator scale).** Before it asks for the keyboard the launcher sets its own process-wide animator duration scale to 0 (`ValueAnimator.setDurationScale`, reached by reflection, not public API; if it is missing the keyboard slides in as usual). The keyboard's show animation runs in the launcher's process with that scale, so it appears at rest. Tachyon has no animations of its own. LCD only, as before | keyboard ready (`goal-kbd-c7`, n=20): 82.6 [79.9, 86.1] / 279.7 [277.0, 285.5] (C1) -> 80.8 [72.9, 86.8] / **84.0 [80.6, 86.7]** | KISS 79.5 [75.9, 80.4] / 276.8 [274.0, 279.6], Pie 94.7 / 323.0: **1x: Tachyon first by 193 ms. 0x: a tie with KISS** (nothing to remove at 0x; C2's 0x lead came from the takeover and went with it) | one draw per search open (traces at 0x and 1x); decisive input to frame 202.6 / 204.7 (KISS 204.2 / 224.1); search steps 5 | **kept**, off on e-ink |
| C3 | **Wallpaper transition on LCD.** `FLAG_SHOW_WALLPAPER` while the transition scale is above 0, so HOME uses the 225 ms wallpaper-open transition (Home does not move, the app slides away) instead of the 450 ms task transition. Follows the scale through a ContentObserver; no flag at 0x and on e-ink | HOME settled 1x (n=30): 531.4 (`renderer-home`, n=200; MinimalSF 531.2) -> 264.5 [262.0, 265.9] (`goal-c3`) | Olauncher 267.5 [263.4, 269.7]: a tie, Tachyon nominally first | cold 79.0 / 80.0 against 72.0 / 68.0 the night before: a same-boot A/B of the two APKs (n=12 x 3 rounds) gave 82.5, 79.5, 87.0 against 83.0, 80.0, 83.5, so the host, not the change. Hot 16.0 / 15.0, first frame 21.2 / 20.6 | **kept**, off on e-ink |
| C6 | **Early display tick.** A no-op `Choreographer.postFrameCallback` in the first lifecycle callback (`onCreate`, `onNewIntent`, `onRestart`, `onDestroy`), so a tick that passes during the launch transaction is not lost | warm start (n=30): 26.0 [25, 26] / 25.0 [24, 26] -> 21.5 [18.5, 24.0] / 20.0 [16.5, 23.5] (`goal-c6`) | Olauncher 23.0 [22, 24] / 22.0 [20.5, 23.5]: **Tachyon first** (intervals overlap at 1x) | hot 17.0 [15, 18] / 16.0 [14.5, 17] (Olauncher 15.0 / 15.0): unchanged, still behind; cold 81.0 / 80.5; first frame 20.3 / 22.7; settled 1x 267.2 | **kept** |
| C4 | **Compressed dex** (`packaging.dex.useLegacyPackaging = true`) | APK 587,042 -> 388,166 B | Olauncher 0.34 MB: still behind | `goal-c4` (n=30): cold 82.0 [79, 84.5] / 79.5 [77, 83], warm 22.5 / 24.0, hot 17.0 / 16.0, first frame 22.4 / 22.0, settled 1x 266.5, PSS 14.9 MB (Olauncher 35.1); installed code 1,396 kB (about 1,000 before, the dex is extracted) | **kept** (neutral on speed). The size target itself was dropped by the owner the same day |
| C5 | **Font subsets.** (a) hint tables stripped; (b) hints kept, unreachable alternates and glyph names dropped, mono limited to the used repertoire | APK 388,166 -> 329,502 B with (b) | below Olauncher | (a) changes 14,000 to 27,000 pixels on every screen; (b) 10 of 10 screens byte-identical | (a) **rejected**; (b) **reverted** on the owner's decision (size is no longer a goal, features and looks come first) |
| P1 | Probe: `window.takeSurface`, no buffer posted (never shipped) | hot start floor 10 -> 5 ms on one boot (n=20 x 2) | n/a | shows that the buffer path costs about 4 ms | measurement only; led to the retained-frame prototype below |
| P2 | 16-bit window (`RGB_565`) | hot start medians 21.5 / 18.5 against 12 / 15 on the same boot | n/a | format verified in `dumpsys` | **rejected** (slower) |
| J | **Jump cut as the assistant** (`home.jumpCut`, on by default; active only when Tachyon is the device's digital assistant app, the panel is LCD and the transition scale is above 0). An active voice-interaction service may start an activity with the options key `android:activity.overrideTaskTransition`; that instance's `overridePendingTransition(0, 0)` then removes the HOME transition. Tachyon replaces its own instance once with such a start (`adoptJumpCut`, at most 3 attempts) | HOME settled 1x (`goal-jumpcut`, n=30, row `tachyon-jumpcut`): 263.1 [258.7, 267.8] -> **21.4 [20.1, 23.3]** | Olauncher 262.2 [260.3, 265.9], MinimalSF 530.8: **Tachyon first by 241 ms** | hot 16.0 [15, 17] / 16.0 [14, 17] (plain Tachyon 15.0 / 16.0), first frame 19.5 / 18.5 (20.0 / 18.7), warm 24.0 / 23.0 (22.0 / 23.5): unchanged. Cold start cannot be measured in this mode: after a force-stop the assistant binding restarts the process, so all 60 rows came back `WARM` and were discarded by the harness | **kept** (owner's decision). Undocumented options key: if a release drops it, HOME falls back to the 225 ms transition. The default `tachyon` bench row runs without it |
| R | **Retained Home frame** (try-list #3): the window surface is taken from the view system and the screen is one app-owned child layer showing buffers from an `ImageReader` that survive a stop | hot start, same boot, n=20 x 2: 13.0 and 12.5 without, 12.0 and 16.5 with (minimum 9 -> 7 to 8) | n/a | A window whose own surface has no buffer has an empty touchable region (`dumpsys input`: `frame=[0,0][0,0]`), so touches need an input receiver on the layer (`registerUnbatchedSurfaceControlInputReceiver`); that receiver then also takes key focus (typing on Home stopped opening search) and is exempt from user-activity tracking | **rejected**, code removed. No gain beyond noise for a large risk. The 5 ms floor of P1 is not reachable: the retained path still needs a transaction, a reparent and the drawn report |
| W1 | Probe (follow-up thread, 2026-11-17, never shipped): **keep the start-up result alive in the process**, so a re-created activity skips its whole background init (config parse, state, snapshot, status reads). Measurement build `build/goal/tachyon-w1probe.apk`, switched by a marker file, so both arms are the same APK in the same session | warm start (`w1-probe`, n=30 per cell, switch off -> on): 23.0 [17.5, 24.5] -> 19.5 [14.0, 24.5] at 0x, 19.5 [17.5, 24.0] -> 24.5 [18.0, 25.5] at 1x; both scales pooled (n=60): +0.5 ms [-5.0, +5.5] | MinimalSF 24.0 [21.5, 26.0] / 23.0 [20.0, 25.5] | hot 16.0 / 17.0 -> 16.0 / 16.5. A trace of 10 warm starts shows why: `tachyon.onCreate` is 1.6 ms and `tachyon.init` 1.0 ms of about 19 ms, so the ceiling is 1 ms and the rest is system work and the display tick | **rejected**, probe code removed. The real change (an engine shared between activities) was not built: its ceiling shows no gain beyond noise |
| K1 | **The editor description carries the query text** (`EditorInfo.setInitialSurroundingText`, public API, `Exp.EDITOR_INITIAL_TEXT`; never for a secret value). The keyboard no longer has to ask for the text over the input connection before it draws, so its first frame comes one display tick earlier. A/B build `build/goal/tachyon-k1probe.apk`, switched by a marker file, same APK and session | keyboard ready (`k1-ab`, n=30 per cell, switch off -> on): 80.1 [76.9, 83.4] -> **66.8 [65.1, 71.5]** at 0x, 84.8 [82.0, 88.4] -> **68.2 [65.3, 73.2]** at 1x. First keyboard buffer 50.8 -> 35.5 ms and 54.9 -> 41.3 ms | KISS 78.4 [76.0, 80.0] / 274.4 [271.9, 277.5]: **Tachyon first at both scales**, by 11.6 ms at 0x | same ready signal in every row (end of the insets animation), search steps 5, 0 invalid or failed rows; decisive input to frame 205.3 / 211.6 -> 203.9 / 211.3 (KISS 200.9 / 229.0). No draw is added: the call only fills a field of the editor description | **kept**. Not panel-specific; the gain depends on the keyboard app using the field (Gboard on the emulator does). Not measured on the Palma |

Changes of the keep rule on the way: the flick threshold was first 3 touch slops (24 dp); the
harness's first MOVE event comes after 8 ms at 44 px and missed it by 1 px, so the platform's paging
slop is used. That value is a platform constant, but the choice between the two was made with the
benchmark's swipe in view; a real thumb flick is faster than 600 dp/s either way.

Budget runs at the end (`scripts/perf.sh`, full):

| run | build | result |
| --- | --- | --- |
| `build/perf/20261116T181347Z` | all kept changes with C2 | **FAIL**: 2 budgets (`viewDrawsCount` 2 on search open) and 1 instrumented test. Led to C7 |
| `build/perf/20261116T193424Z` | C7 in place of C2 | **FAIL**: 3 budgets, one event: in 1 of 15 `homePressFromApp` iterations a lock-screen publish fell inside the measured window (`lockRequestCount`, `lockRenderCount`, `lockPublishCount` maximum 1, budget 0). The same three failed once on 2026-11-15 with a stale Baseline Profile (see "Runtime renderer switch") |
| `build/perf/20261116T212252Z` | the same source, **Baseline Profile regenerated** (2,258 -> 2,010 rules; `LauncherActivity` had changed since the last one) | **PASS**: 120 of 120 budgets, 260 JVM and 61 instrumented tests |

The lock-publish failure went away with the regenerated profile, as it did on 2026-11-15. That is two
out of two, not an explanation: why a stale profile lets a publish into that window is not known.

`dist/tachyon-release.apk` is the build of the last run (389,610 B, sha256 `351a80a8…`). Final
launcher-bench sessions on exactly that APK, regime H (medians [95 % CI], 0x / 1x):

| metric | Tachyon | best other | result |
| --- | --- | --- | --- |
| keyboard ready (`goal-final-kbd`, n=20) | 79.3 [76.0, 81.0] / **83.5 [78.6, 86.7]** | KISS 77.2 [75.1, 80.2] / 276.3 [273.0, 280.4] | 0x tie, 1x first by 193 ms |
| decisive input to frame (same session) | 211.5 [203.1, 214.5] / 210.3 [208.4, 215.1] | Pie 203.7 / KISS 226.5 | 0x tie, 1x first |
| cold start (`goal-final`, n=30) | **77.5 [73.0, 80.5] / 72.0 [71.0, 74.5]** | Olauncher 161.5 / 167.0 | first |
| warm start | 24.0 [18.5, 25.0] / 24.0 [23.0, 25.0] | MinimalSF 22.5 [20.0, 23.5] / 22.0 [19.5, 24.5] | behind by 1.5 to 2, intervals overlap |
| hot start | 17.0 [15.0, 18.0] / 17.0 [16.0, 18.0] | Olauncher 15.5 [14.0, 16.5] / 15.0 [14.0, 16.0] | behind by 1.5 to 2, intervals touch |
| HOME first frame | 21.4 [18.4, 24.9] / 19.6 [16.3, 24.9] | MinimalSF 20.4 / Olauncher 20.4 | tie |
| HOME settled 1x | 263.6 [260.4, 268.0] | Olauncher 264.2 [262.6, 266.6] | tie (was 531.4) |
| HOME settled 1x, Tachyon as assistant (`tachyon-jumpcut`) | **19.9 [19.3, 23.9]** | Olauncher 264.2 | first by 244 ms |
| HOME first frame, Tachyon as assistant | 17.0 [13.9, 18.9] / 16.8 [16.2, 21.0] | 20.4 / 20.4 | ahead in this session only (level in `goal-jumpcut`) |

Not reached: keyboard ready 0x below KISS, warm start below 22 ms, hot start below 15 ms. Across the
sessions of this run Tachyon's hot start was 15 to 17 ms and its warm start 20 to 24 ms with the same
code, so the last digit is session noise; what is left of both is the wait for the display tick and
system work (see "Bread and butter: the HOME path").

Known test issues (not caused by a kept change, not fixed): at animation scale 1
`LockTriggerTest.aQuickReturnCancelsTheStoppedPublishWhileTyping` fails with and without C6;
`unlockPublishesOnceAfterTheSettleDelayWithoutARepaint` fails when the run crosses a minute boundary
(2 of 45 single runs, both at second 56 -> 00/01: the clock's minute tick repaints).

### Persistent perf log (2026-11-17, sessions `perflog-ab` and `perflog-ab-kbd`)

Change: the persistent perf log, the finger-down → keyboard sample and Startup once per process
(see "Persistent perf log" above). APK 388,410 → 393,186 B. A/B in the same session, `tachyon`
(old `dist/`, byte-identical to a build of the previous source) against `tachyon-perflog`
(`dede5e34…`), interleaved, 5 rounds, n=30 per cell, cold-booted emulator. The host was not
regime H (load ~2–7 from other processes; `--load-gate 10`); two attempts were lost to emulator
crashes. Differences (new − old, ms, bootstrap 95% CI), 0x / 1x:

| Metric | 0x | 1x |
| --- | --- | --- |
| Cold start | −2.5 [−5.0, +3.0] | −0.5 [−3.0, +3.0] |
| Warm start | +0.0 [−2.0, +2.0] | +0.5 [−1.5, +3.5] |
| Hot start | −0.5 [−3.0, +2.0] | −1.0 [−2.0, +2.5] |
| HOME first frame | −0.9 [−5.5, +3.1] | −0.6 [−3.4, +3.7] |
| HOME settled | −1.2 [−6.0, +3.3] | −0.4 [−3.6, +3.4] |
| Keyboard ready (finger-down → at rest) | −0.2 [−3.9, +3.7] | −1.7 [−7.1, +3.9] |
| Decisive input → target frame | −2.9 [−9.6, +3.6] | −4.0 [−11.2, +0.9] |

No metric slower beyond noise. `scripts/perf.sh`: 0 budget violations, 0 failed steps
(63 instrumented tests incl. the two new `PerfOverheadTest` cases, 28 JMH). **Kept**;
`dist/tachyon-release.apk` is this build.

### Cold start on the Palma (2026-12-11, launcher-bench sessions `coldfix-*`)

The first real-device benchmark (`boox-2`) had Tachyon's cold start at 272 ms on the Boox Palma 2
Pro against 139 ms on the emulator. Traces of the 0.2.1 release build on the phone (`atrace`,
`am start -S -W` from Settings, animations 0) show where a cold start goes there, ms from the
launch intent:

| phase | who | 0.2.1 | this build |
| --- | --- | --- | --- |
| intent to `bindApplication` (start the activity, fork, attach; with 0.2.1 also the starting window) | system | 135-158 | 104 |
| `bindApplication` (fonts map, resources, class loader, Boox hooks) | system | 35-38 | 42 |
| activity start, of it `tachyon.onCreate` | Tachyon | 37-41, 28-33 | 28, 16 |
| resume, window added | system | 9-10 | 9 |
| first frame: relayout 13-16, buffer 6-8, `tachyon.firstDraw` 5.5, clock 1.7 | system, Tachyon | 38-40 | 38 |
| report drawn | system | 5 | 5 |
| **`am start -W` TotalTime, the traced run** | | **272-291** | **230** |

Two things were Tachyon's to fix.

1. **The system starting window.** For every cold start SystemUI added and drew a starting window
   for the launcher (`addStartingWindow` 22 ms on its splash-screen thread, then a frame, a task
   snapshot and a surface placement in system_server), while the launcher's process was being
   started. The process start, `attachApplication` and `bindApplication` waited behind that work
   on the window-manager lock. The window was a blank page in the theme's background colour. The
   theme now sets `android:windowDisablePreview`, so there is none: the previous app stays on
   screen until Home's first frame, and on e-ink one panel update (blank page, then Home) is gone.
2. **`onCreate` waited about 20 ms for the io thread** (fonts 9 ms, config 6 ms, snapshot, date
   formatter, battery and Wi-Fi), because that init could only be submitted from `onCreate`.
   `platform/Preload.kt` now starts it from `ConfigFileProvider.onCreate()`, the first own code of
   the process (inside `bindApplication`, about 16 ms earlier), with the fonts on a second thread.
   The activity's init runs on the same io thread and takes the finished result (`tachyon.init`
   0.9 ms). The result is used once and only when it is under 3 s old; a recreated activity, a
   process started for a broadcast, and instrumented tests (`TestHooks`) load as before. New
   trace section: `tachyon.preload`.

Measured with launcher-bench on the Palma (`--metrics cold --runs 15 --anim 0`, 5 interleaved
rounds, 158 stub apps, `speed-profile`; median [95 % CI], ms). The candidates are **lab builds**
(below): the same source as a side-by-side package, because the installed 0.2.1 is signed with
the release key.

| build | `coldfix-ab-1` | `coldfix-ab-3` |
| --- | --- | --- |
| Tachyon 0.2.1, the installed release (owner's Boox per-app settings) | 291 [274-295] | 296 [291-326] |
| lab control: 0.2.1 source (Boox default settings) | 292 [287-301] | 296 [292-301] |
| lab: preload only | 269 [264-279] | 290 [285-294] |
| lab: preload, no starting window | 226 [222-232] | 233 [225-236] |
| lab: the same with the regenerated Baseline Profile (this build) | not run | **233 [230-241]** |

So: **296 → 233 ms (−63 ms, −21 %)** in the same session. The starting window is most of it
(−43 and −57 ms); the preload alone gave −6 ms in one session and −23 ms in the other. In
`coldfix-ab-1` a focus logger polled `dumpsys` during the rounds, so use its differences, not its
absolute values. The phone was also slower in the afternoon than in `boox-2` at noon (0.2.1:
272 → 278 → 291 → 296 ms across the day), so compare within a session.

The release confirms it. On 2026-12-12 the installed 0.2.1 was measured once more, then the
0.2.2 release APK (GitHub, release key) was installed over it and measured the same way, n=15
each, ten minutes apart: **0.2.1 293 [290-303] ms, 0.2.2 237 [229-240] ms (−56 ms, −19 %)**
(sessions `rel022-before-3` and `rel022-after-1`; these are two sessions, not interleaved
rounds).

What it was not:

- **Boox per-app optimisation.** The lab control runs on Boox defaults and matches the installed
  Tachyon with the owner's custom settings within 1 ms in both sessions.
- **The owner's config.** The harness's `block_prep` deletes `config.json` before every Tachyon
  block, so `boox-2` already measured the default config.
- **The software window.** Session `coldfix-base-1`: `home.renderer=window` 278 [270-289] against
  `gpu` 319 [316-338]. The software window stays the default on the Palma too, by 41 ms.
- **The Baseline Profile or the compile state**: `speed-profile` on every row.

The rest is the phone: about 105 ms pass before `bindApplication` and about 40 ms in it for any
app (fork and specialise on the little cores, `attachApplication`, Boox's per-process hooks), and
the first frame's 38 ms are mostly the system's relayout and buffer allocation. Tachyon's own
code is now about 25 ms of the 233.

**Pie in `boox-2` (248 ms) was most likely not Pie's home screen.** Pie's adapter dismisses its
welcome page with a scripted, optional tap on "Skip". On the Palma that step did not take effect:
after a harness install every cold start of Pie ended on `PreferencesActivity` (the welcome page)
instead of `HomeActivity` (`wm_activity_launch_time` in the event log, 21 of 21 Pie starts of
`coldfix-ab-3` still in the buffer; 379 [362-391] ms). With
the welcome page dismissed by hand, Pie's home screen cold-started in 337 [332-347] ms
(`coldfix-base-1`, Tachyon 0.2.1 in the same session: 278). The harness does not record which
activity a cold row displayed, so the state of the `boox-2` rows is not known; the Pie adapter
needs fixing and Pie re-measuring before its device number is quoted. This build is below 248
either way.

**Re-measured (session `pie-boox-1`, 2026-12-12, Tachyon 0.2.2 release APK, n=15, anim 0x).** The
cause was in the harness: `uiautomator dump` was killed (exit 137) while another UiAutomation client
(an agent-device session, used to answer Play Protect during the stub installs) was attached, the
harness then read an old or missing dump, and the optional "Skip" tap found nothing. The harness now
fails on a failed dump, checks after onboarding that the launcher's home activity is on top, and
records the activity every `am start -W` row displayed (a different one makes the row invalid). In
`pie-boox-1` all 90 start rows showed the launchers' home activities.

| Palma, anim 0x | Tachyon 0.2.2 | Pie 1.28.0 | Pie minus Tachyon [95% CI] |
|---|---|---|---|
| Cold start (TotalTime) | 229 [226-238] | 293 [284-304] | +64 [+52, +70], slower in 5/5 rounds |
| Warm start | 85 [80-89] | 82 [77-84] | -3 [-9, +3], same |
| Hot start | 46 [39-54] | 50 [43-54] | +4 [-7, +12], same |
| HOME first frame | 72.9 [64.5-73.7] | 70.7 [63.2-75.6] | -2.2 [-9.9, +6.7], same |

Pie's home screen cold-starts 64 ms slower than Tachyon on the Palma; warm, hot and HOME are ties.

**Five launchers on the Palma (session `boox-3`, 2026-12-13, Tachyon 0.2.2, n=15, anim 0x, all
1415 measured rows valid).** Medians in ms (memory: PSS after 5 min idle on Home, n=1).

| | Tachyon | Pie | Kvaesitso | Fossify | Lawnchair |
|---|---|---|---|---|---|
| Cold start | **235** | 304 | 331 | 402 | 848 |
| Warm start | 90 | **83** | 129 | 173 | 639 |
| Hot start | **43** | 52 | 94 | 85 | 54 |
| HOME first frame | 76.4 | **73.3** | 104.4 | 108.2 | 73.7 |
| Search to app (q1) | **918** | 1173 | 1386 | 1649 | 1583 |
| Idle PSS (MB) | **14.1** | 61.6 | 127.9 | 154.2 | 113.0 |

Against Tachyon (bootstrap 95% CI): cold start every rival slower (Pie +69 [+49, +75]); warm and
HOME tie with Pie (and HOME with Lawnchair); hot start Pie +9 [+1, +12]. Not measured: µLauncher
(its adapter missed the capitalised 'DON’T ALLOW' button on Boox and stayed on the tutorial; the
new setup check caught it, so its `boox-2` rows were most likely the tutorial too; adapter fixed)
and KISS (during the session the system disabled the package, `enabled=3`, `lastDisabledCaller
android`, so it could not be made HOME; not reproduced by hand; `set_home` now re-enables a
disabled launcher).

**µLauncher and KISS on the Palma (session `boox-4`, 2026-12-14, Tachyon 0.2.2, n=15, anim 0x, all
882 measured rows valid).** Both set up with the fixes above; KISS was again disabled by the system
before its memory block (`enabled=3`), and `set_home` re-enabled it. Medians [95% CI] in ms.

| | Tachyon | µLauncher | KISS |
|---|---|---|---|
| Cold start | **223** [215-227] | 312 [306-324] | 359 [352-383] |
| Warm start | **76** [66-79] | 87 [82-91] | 119 [108-125] |
| Hot start | **44** [42-52] | 56 [51-63] | 57 [51-61] |
| HOME first frame | **68.3** [61.2-75.1] | 81.1 [76.8-85.5] | 78.6 [74.3-84.8] |
| Search to app (q1, derived) | 874.8 | **779.1** | 1109.3 |
| Search steps q1 / q2 / q3 | 5 / 6 / 6 | **4 / 5** / no launch | 6 / 6 / 6 |
| Decisive input to frame (q1) | **312.8** | 340.2 | 317.4 |
| Idle PSS (MB, n=1) | **27.3** | 64.2 | 45.9 |

HOME: Tachyon alone in tie group A. µLauncher wins search to app on q1 and q2 by one key: it
launches the only match as soon as the query is unique, and `zen` is also a Tachyon command, so
Tachyon needs the 4th key; per key it is slower (decisive input to frame). It finds no second-word
match (`orre`). Tachyon's idle PSS was 27.3 MB here against 14.1 in `boox-3`: one sample each, so
treat the memory column as rough.

**Search on a clean query (session `boox-5`, 2026-12-14, search only, 7 launchers, n=15 on q4
`jasm` -> Jasmine Ledger, n=5 on q1 `zeni`, anim 0x).** q1 collides with Tachyon's `zen` command,
so from here on the Palma search headline is q4, which was built (app set v5) to collide with no
launcher's built-in items. First key to target first frame (derived, includes the ~160 ms per key
typing cadence), decisive input to frame, and user steps:

| q4 `jasm` | Tachyon | µLauncher | KISS | Pie | Kvaesitso | Lawnchair | Fossify |
|---|---|---|---|---|---|---|---|
| First key to frame | **889** | 1021 | 1121 | 1173 | 1326 | 1618 | 1656* |
| Decisive input to frame | **312** | 351 | 319 | 334 | 356 | 357 | 336* |
| Steps | **5** | **5** | 6 | 6 | 6 | 6 | 7* |
| Outcome | 15/15 | 15/15 | 15/15 | 15/15 | 13/15 | 15/15 | 10/15* |

\* Fossify not reportable (5 of 15 no launch). Decisive input to frame against Tachyon (round
bootstrap 95% CI): µLauncher +38.6 [+1.2, +53.7], Kvaesitso +43.6, Lawnchair +44.5 slower; KISS
+7.0 [-27.3, +25.4] and Pie +22.0 [-18.8, +40.6] the same. q1 `zeni` (n=5) repeats `boox-4`:
µLauncher 787 (4 steps), Tachyon 897 (5 steps).

#### Lab build

`./gradlew :app:assembleLab [-PlabSuffix=.labb]` builds the release configuration (R8, Baseline
Profile, not debuggable) signed with the debug key under its own application id
(`io.github.akonan.tachyon.lab`, or the given suffix). It installs next to a release-signed
Tachyon without touching its data, so two builds can be measured in one launcher-bench session
on a real device: copy the APKs to `android/dist/lab/` and use the `tachyon-lab*` entries in
`bench/launchers.json` (`include: false`, adapters without `block_prep`). A lab build starts on
the bundled default config and on the device's default per-app settings. The config provider's
authority follows the application id for this (`${applicationId}.config`).

## Remaining hotspots

- **HOT start, second repaint (fixed candidate, not reproduced).** One run (2026-11-13) had one
  HOT iteration in 8 with 2 launcher draws (`HOT_BaselineProfile` and `HOT_Full`). It did not
  come back in 50 traced HOT iterations nor in the final run (24 HOT iterations, all 1 draw).
  The one launcher path that could repaint Home with nothing changed was fixed:
  `ACTION_TIME_CHANGED`/`TIMEZONE_CHANGED` (sent at random by network time on the emulator)
  forced a clock repaint even when the shown time was the same; it now repaints only on a
  change, like the minute tick (and is traced as `tachyon.drawTick`). Every `tachyon.draw` now
  carries a `tachyon.drawCause:<caller>` or `tachyon.drawExternal` slice, so a recurrence is
  attributable from a `TRACES=1` trace. In the final traces the COLD second draw and the HOT
  draw are both `tachyon.drawExternal` (system traversals), as expected. Hot-start median A/B
  (interleaved `am start -W`, 3 × 11 per build): the pre-change build (dist APK of 2026-11-12)
  16 ms, this build 16 ms; the 12.7 ms of one earlier run versus 18-23 ms in the others is
  run-to-run emulator spread, not a regression.

- **One system-driven extra repaint when the status bar was visible in the previous app.**
  Traces of COLD start (every iteration) and HOME from an app (about 1 in 15) show the second
  `tachyon.draw` right after `windowInsetsControlChanged`, when the window takes status-bar insets
  control and the bar hide is applied. It is not caused by the launcher's own layout: the hidden
  status bar's inset is now forced to 0 and Home ignores `topInset`, and the repaint remains.
  Budgets: COLD median ≤ 2; HOME from app median ≤ 1, max ≤ 2.

- **The software window redraws the whole view per keystroke** (main-thread `doFrame` about
  5 ms on the emulator). `eink.damage` "regions" now exists and cuts the damage to 15-37%, but a
  partial dirty rectangle costs ~7 ms more per frame on the emulator, so it is off by default.
  Whether the Onyx pipeline uses surface damage at all is unknown: test it on the Palma.
- **Keystroke → draw is about one vsync (12-16 ms)**: search ≈ 0.1 ms and draw ≈ 0.5 ms happen
  at once, then the frame waits for Choreographer. Small next to the e-ink waveform (120-300 ms).
- **Launch cost is the system's**: `tachyon.activate` ≈ 3 ms is nearly all the `startActivity`
  binder call; the target app's own start dominates what the user waits for.
- **Main thread before the first frame** (emulator, before 2026-12-11): `bindApplication` ≈ 13 ms
  and `tachyon.onCreate` ≈ 15 ms, most of it waiting for the io thread (fonts ≈ 4 ms, config
  ≈ 3 ms). The wait is gone with the preload; see "Cold start on the Palma" for the device numbers.
- **Device numbers exist for cold start and the renderer only** (2026-12-11, launcher-bench on
  the Palma). The Macrobenchmarks have not run there
  (`PERF_TARGET=device ANDROID_SERIAL=<palma serial> scripts/perf.sh`, owner-run), and the
  emulator numbers of this file were not re-measured after the preload and the theme change.
