# Tachyon: speed and e-ink research

Research compiled 2026-11-12 for the Tachyon build (Boox Palma 2 Pro, Android 15,
824 x 1648 px, density 300, Snapdragon 750G, 8 GB RAM, Kaleido 3 panel).
This document contains no app code. Items marked **[confirmed]** have a primary source (or
were observed on this owner's device (notes kept outside this repository)); **[reported]** means a
community or secondary source; **[speculative]** means an inference that must be
verified on the device before relying on it.

Contents

1. [Prioritized "do this" checklist](#1-prioritized-do-this-checklist)
2. [Performance budgets](#2-performance-budgets)
3. [Boox: confirmed vs unknown](#3-boox-confirmed-vs-unknown)
4. [Android launcher performance (details)](#4-android-launcher-performance-details)
5. [Boox / Onyx specifics (details)](#5-boox--onyx-specifics-details)
6. [E-ink UX](#6-e-ink-ux)
7. [Ideas worth stealing (Raycast, Alfred, KISS, Blue Line, Olauncher, Niagara, T-UI)](#7-ideas-worth-stealing)
8. [Measurement](#8-measurement)
9. [Device spike plan (owner-approved, read-only first)](#9-device-spike-plan)
10. [Sources](#10-sources)

---

## 1. Prioritized "do this" checklist

P0 = do from the first commit; P1 = before calling it "fast"; P2 = polish / later.

### P0: architecture and startup

1. **One plain `android.app.Activity`, no `Application` subclass, zero runtime libraries.**
   No AppCompat, Material, Compose, Fragments, coroutines, kotlin-reflect, kotlinx-serialization,
   OkHttp or androidx.core. `minSdk = 35` (the Palma runs Android 15; the API 36 emulator
   satisfies it), so every API below is framework API without compat shims. JSON via
   `org.json` (framework), HTTP via `HttpURLConnection`, threads via a single
   `Executors.newSingleThreadExecutor()` + `Handler(Looper.getMainLooper())`, tracing via
   `android.os.Trace`. Allowed optional extras: `androidx.profileinstaller` (see P1-12) and
   Macrobenchmark/test deps in test source sets only.
2. **Check the merged manifest** (`app/build/intermediates/merged_manifest/...`) for any
   `ContentProvider` (for example `androidx.startup.InitializationProvider` pulled in by
   profileinstaller) and remove it with `tools:node="remove"` unless deliberately kept. Each
   provider is instantiated before your Activity on a cold start.
3. **HOME activity manifest attributes** (pattern used by AOSP Launcher3):
   `android:launchMode="singleTask"`, `android:stateNotNeeded="true"`,
   `android:clearTaskOnLaunch="true"`, `android:excludeFromRecents="true"`,
   `android:resumeWhilePausing="true"` (launcher resumes without waiting for the previous app's
   pause), `android:taskAffinity=""`, `android:screenOrientation="portrait"` (the README notes
   the Palma rotated during a trial; a rotation means relayout plus a full e-ink repaint),
   and a broad `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboard|keyboardHidden|navigation|uiMode|density|fontScale|locale|layoutDirection|colorMode|touchscreen"`
   so the Activity is never recreated. Intent filters: `MAIN` + `HOME` + `DEFAULT`. Do not add
   `LAUNCHER` unless needed for Macrobenchmark; if you do, filter the launcher itself out of
   its own index.
4. **HOME press = `onNewIntent()`, not `onCreate()`.** In `onNewIntent`, detect
   "already on home" via `(intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0` *before*
   resetting state (Launcher3 does the same). Pressing HOME while in Search/Commands resets to
   Home in a single state change, one repaint. Never call `recreate()`.
5. **Single root custom View + state machine** (Home, Search, Commands, Modes, Dashboard) in
   one window. Switching state swaps what one View draws, not Activities or Fragments.
   Build the hierarchy programmatically (no XML inflation): root `FrameLayout` (or custom
   `ViewGroup`), one custom list/home View, one input View.
6. **Instant index from a disk snapshot.** At the end of every index build, write a compact
   binary snapshot (`DataOutputStream` to `filesDir/index.bin`, versioned, a few KB):
   component, label, normalized label, precomputed word-start offsets and a 64-bit char mask
   per item, plus frecency state. On cold start, read it (about 1 ms for about 300 items)
   on the executor *in parallel* with view construction, join before first draw. Then
   reconcile with `LauncherApps` off the main thread after the first frame
   (`window.decorView.post` → executor). The home screen (pins + clock) must never wait on
   `PackageManager`.
7. **Never call `PackageManager`/`LauncherApps` on the main thread.** Use
   `LauncherApps.getActivityList(null, Process.myUserHandle())` on the executor;
   `LauncherActivityInfo.getLabel()` is the expensive part (it loads each app's resources), so
   cache labels keyed by `(packageName, lastUpdateTime)` and only re-label packages reported by
   `LauncherApps.Callback` (`onPackageAdded/Changed/Removed`, `onShortcutsChanged`). Register the
   callback with a background `Handler`. Re-label everything only on `ACTION_LOCALE_CHANGED`.
   Declare `<queries><intent><action MAIN/><category LAUNCHER/></intent></queries>`
   (or `QUERY_ALL_PACKAGES`, acceptable for a sideloaded single-user app) for package visibility.
8. **No icons, ever.** Do not call `getIcon`/`getBadgedIcon`/`IconCache`. This removes the
   single biggest cost in normal launchers.
9. **Launch apps with a plain `startActivity`** of
   `Intent.makeMainActivity(component).addFlags(FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)`
   (Launcher3 uses `startActivity` for the main user; `LauncherApps.startMainActivity` adds an
   extra service hop and is only needed for work profiles). Pass
   `ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()` (the owner already has
   animator scales at 0, so this is belt-and-braces). Fire the launch on `ACTION_UP` in the same
   frame; do **not** draw a pressed state first for tap-to-launch (it costs an extra e-ink
   update that competes with the next app's first frame).
10. **Theme with zero decoration and a starting window identical to the first frame.**
    Parent `android:Theme.Material.Light.NoActionBar` (framework, not DeviceDefault, which
    Onyx may skin). `android:windowBackground=#FFFFFF`, `android:windowAnimationStyle=@null`,
    `android:windowContentTransitions=false`, `android:windowShowWallpaper=false`,
    `android:windowNoTitle=true`, `android:windowSplashScreenBackground=#FFFFFF` and
    `android:windowSplashScreenAnimatedIcon` set to a transparent drawable (no icon flash on
    e-ink), `android:windowLightStatusBar=true`, `android:statusBarColor`/`navigationBarColor`
    white. Light theme only; ignore `uiMode` night changes (already in `configChanges`).
11. **Edge-to-edge is enforced at targetSdk 35+.** Hide the status bar with
    `window.insetsController.hide(WindowInsets.Type.statusBars())` and
    `systemBarsBehavior = BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`; re-apply in
    `onWindowFocusChanged(true)`. `adjustResize` no longer resizes your content under
    edge-to-edge: consume `WindowInsets.Type.ime()` in `setOnApplyWindowInsetsListener` and lift
    the bottom search bar by the IME inset yourself (`windowSoftInputMode="adjustNothing"`
    plus manual inset handling is the most predictable).
12. **Keyboard show on swipe-up / search tap:** `inputView.requestFocus()` then
    `window.insetsController.show(WindowInsets.Type.ime())` (the documented reliable path; it is
    scheduled after window focus). Do not use `showSoftInput` during activity start,
    never `SHOW_FORCED`. Do not set `SOFT_INPUT_STATE_HIDDEN/ALWAYS_HIDDEN` on the search path.
    On HOME-press-to-Home, hide with `insetsController.hide(ime())`.
13. **Own the text input; no blinking cursor.** A stock `EditText` blinks its cursor every
    500 ms, which is an e-ink repaint twice a second (ghosting + battery). Either
    `setCursorVisible(false)` and draw a static caret, or (better) a custom View overriding
    `onCheckIsTextEditor() = true` and `onCreateInputConnection()` returning
    `BaseInputConnection(this, true)` with your own `Editable`. `EditorInfo`:
    `inputType = TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS` (optionally
    `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD` to kill the suggestion strip on stubborn IMEs:
    fewer IME repaints), `imeOptions = IME_ACTION_GO or IME_FLAG_NO_EXTRACT_UI or IME_FLAG_NO_FULLSCREEN or IME_FLAG_NO_PERSONALIZED_LEARNING`.
    Handle Enter via `performEditorAction` / `KEYCODE_ENTER`.
14. **Search runs synchronously on the main thread per keystroke** (it is microseconds for a few
    hundred items; a thread hop costs more). Zero allocation in the hot path: pre-normalized
    `CharArray` labels, reusable `IntArray` score/scratch buffers, a fixed-size top-K heap.
    Incremental narrowing: if the new query extends the previous one, rescore only the
    previous candidate set.
15. **Draw text yourself.** One reusable `TextPaint` per style (antialias on, set once),
    `canvas.drawText` for single-line labels (no `StaticLayout`, no `TextView` per row);
    cache `measureText` widths and ellipsized strings per item (`TextUtils.ellipsize` once at
    index time for the known row width). Typefaces: put the full TTFs in `res/font/` and load
    with `resources.getFont(R.font.x)` once, lazily, holding them in a static; only the faces
    visible on Home (Atkinson 700 for pins/clock, Plex Mono for the date/battery line) are
    needed before first frame; load the rest on the executor right after first frame.
16. **Gestures without latency.** Do **not** enable double-tap detection unless the config binds
    `double_tap` (with a double-tap listener, `GestureDetector` delays single-tap confirmation by
    `ViewConfiguration.getDoubleTapTimeout()` ≈ 300 ms). Fire swipes as soon as displacement exceeds a
    threshold (for example 20% of width / 12% of height, dominant axis, using
    `ViewConfiguration.get(ctx).scaledTouchSlop`), not on fling end. Ignore swipes that start
    within about 24 dp of the left/right edges (Boox E Ink Center side-edge swipe and system back).
17. **Back handling:** `android:enableOnBackInvokedCallback="true"` and
    `onBackInvokedDispatcher.registerOnBackInvokedCallback(PRIORITY_DEFAULT)` while not on Home
    (clear query → Home); unregister on Home so back is a no-op there.
18. **Hardware keys in `dispatchKeyEvent`.** `KEYCODE_VOLUME_UP/DOWN` → move selection, return
    `true` (suppresses the volume panel). For long press: `event.startTracking()` in `onKeyDown`
    and handle `onKeyLongPress`. Build the key table from config (keycode → action). Ship a
    built-in **"key tester"** command that shows the last keycode/scancode/repeat/flags on
    screen; it is how the smart-key question gets answered on the device.

### P1: make it measurably fast

19. **R8 full mode** (default since AGP 8.0; do not set `android.enableR8.fullMode=false`),
    `isMinifyEnabled = true`, `isShrinkResources = true`, Kotlin compiler flags
    `-Xno-param-assertions -Xno-call-assertions -Xno-receiver-assertions`,
    `-assumenosideeffects class android.util.Log { public static int v(...); public static int d(...); public static int i(...); }`. Keep the
    release build non-debuggable and add `<profileable android:shell="true"/>` so Macrobenchmark
    and Perfetto work on release.
20. **Baseline + Startup Profile** via the `androidx.baselineprofile` Gradle plugin with a
    `:baselineprofile` module (BaselineProfileRule journeys: cold start, HOME resume, swipe-up
    + type 3 queries + launch, commands screen). With AGP ≥ 8.3 the startup rules
    (`startup-prof.txt`) also drive DEX layout optimization (startup classes in `classes.dex`).
    Google reports 15-30% faster startup than Baseline Profiles alone.
21. **Force-compile after every sideload** (the APK is tiny, so full AOT is cheap):
    `adb -s <serial> shell cmd package compile -f -m speed <pkg>` (or `-m speed-profile` to
    honor the profile). Verify with `adb shell dumpsys package dexopt | grep -A1 <pkg>` or
    `adb shell pm art dump <pkg>` (API 34+): expect `status=speed` / `speed-profile`.
    Alternatives: `adb install-multiple app.apk app.dm` with a `.dm` made by
    `profgen extractProfile --profile-format V0_1_5_S`, or ProfileInstaller's broadcast
    `am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE <pkg>/androidx.profileinstaller.ProfileInstallReceiver`.
    Re-check the compile state after a few days (background dexopt may recompile).
22. **Trace sections everywhere that matters** (`Trace.beginSection`/`endSection`, names stable
    for `TraceSectionMetric`): `tachyon.snapshotLoad`, `tachyon.firstDraw`, `tachyon.search`,
    `tachyon.indexRebuild`, `tachyon.launch`, `tachyon.configLoad`. Call `reportFullyDrawn()` once the
    snapshot-backed home is drawn (TTFD).
23. **StrictMode in debug only** (`detectAll()` thread + VM policy, `penaltyLog()`, and
    `penaltyDeath` for disk/network on main in tests). Wrap the one sanctioned snapshot read in
    `StrictMode.allowThreadDiskReads()` only if it ends up on main.
24. **Keep the process warm:** being the default HOME gives the process the home OOM
    adjustment (`HOME_APP_ADJ`), so it is usually kept. Keep heap small (no bitmaps, no icon
    cache) so low-memory kills are unlikely; on `onTrimMemory` do not drop the index (it is
    tiny). No foreground service, no `persistent` (system apps only). On the Palma, exclude the
    launcher from Boox **App Freeze** (Settings → Apps → Freeze settings) and verify
    `enabled=1` after every install (Boox set new apps to `enabled=3` on this device).
25. **Clock and battery repaint only their rect.** Register `ACTION_TIME_TICK` only between
    `onStart`/`onStop`; read battery from the sticky `ACTION_BATTERY_CHANGED` in `onResume`
    instead of listening continuously. Invalidate only the clock/battery area.
26. **Persist frecency cheaply:** per-item `(score: Float, lastMs: Long)` updated as
    `score = score * exp(-λ·Δt) + 1` on launch (half-life about 3 days); write the snapshot on the
    executor after a launch (debounced), never on the launch path.

### P2: e-ink polish and Boox hooks

27. **Gray values on exact panel levels:** Onyx devices render 16 gray levels
    (0x00, 0x11, ..., 0xFF). `#454545` is close to level 0x44; prefer `#444444`. `#C4C4C4` and
    `#BDBDBD` fall between levels and may be dithered: prefer `#BBBBBB` or `#CCCCCC`. Verify on
    device (P2 spike).
28. **Optional Onyx EPD hooks behind a feature flag**, all wrapped in `runCatching` + lazy
    reflection: `EpdController.setViewDefaultUpdateMode(rootView, UpdateMode.REGAL or GU)`
    for normal UI, `EpdController.invalidate(view, UpdateMode.GC)` for the "Full refresh"
    command, and as a fallback the broadcast `onyx.android.intent.action.REFRESH_SCREEN`.
    Third-party access on Android 15 is **unverified**; never let startup depend on it.
29. **Per-app E Ink Center profile** for the launcher (owner action on device): choose the
    HD/Normal or Regal-style mode, turn off any DPI/"contrast enhancement" override for the
    launcher if it changes layout. Document the chosen values in the README.
30. **Selection-change repaint = two rows.** For volume-key navigation, re-record only the
    old and new selected rows (per-row `RenderNode`s inside the custom View, API 29+), so the
    surface damage, and therefore the e-ink update region, stays small.
31. **Self-measuring:** a hidden `>perf` command that shows the last 50 keystroke→frame
    latencies (input event time → `FrameMetrics` swap) and last cold-start TTID.

---

## 2. Performance budgets

Two columns: the API 36 x86_64 emulator (`palma-api36`, what the perf script can enforce
automatically) and the Palma itself (manual/opt-in runs). Emulator numbers measure the host
CPU, not the Snapdragon 750G, so emulator budgets are regression guards, not truth.
Budgets are on the **median** unless noted (Macrobenchmark reports min/median/max; frames
report P50/P90/P95/P99).

| Metric | How measured | Emulator budget (fail if over) | Tachyon target |
| --- | --- | --- | --- |
| Cold start TTID | Macrobenchmark `StartupTimingMetric`, `StartupMode.COLD`, `CompilationMode.Partial()` | ≤ 350 ms | ≤ 400 ms |
| Cold start TTFD (`reportFullyDrawn` after snapshot home) | same | ≤ 400 ms | ≤ 450 ms |
| Warm start (Activity recreated) | `StartupMode.WARM` | ≤ 150 ms | ≤ 200 ms |
| HOME resume (hot, from another app) | `StartupMode.HOT`, explicit HOME intent after launching Settings in `setupBlock` | ≤ 60 ms | ≤ 80 ms |
| `am start -W` TotalTime for HOME intent (hot) | `adb shell am start -W -a MAIN -c HOME -n pkg/.Main` | ≤ 80 ms | ≤ 100 ms |
| Snapshot load | `TraceSectionMetric("tachyon.snapshotLoad")` | ≤ 3 ms | ≤ 5 ms |
| Search per keystroke, 300 apps + 300 shortcuts + 50 commands | JMH (desktop JVM) avgt | ≤ 0.3 ms p99 | n/a |
| Search per keystroke on device | `TraceSectionMetric("tachyon.search")` | ≤ 1.5 ms | ≤ 2 ms |
| Allocation per keystroke (steady state) | JMH `-prof gc` `gc.alloc.rate.norm` | ≤ 256 B/op | n/a |
| Frame CPU time while typing | `FrameTimingMetric.frameDurationCpuMs` P95 | ≤ 8 ms | ≤ 10 ms |
| Frame overrun while typing | `frameOverrunMs` P99 | ≤ 0 ms | ≤ 0 ms |
| Keystroke → frame swapped (app side) | in-app `KeyEvent.eventTime` → `FrameMetrics` vsync + total, or Perfetto | ≤ 16 ms P95 | ≤ 20 ms P95 (e-ink update adds ~120-300 ms on top; not app-controllable) |
| Swipe up → search visible (app frame) | trace `tachyon.stateChange` | ≤ 1 frame | ≤ 1 frame |
| Search open → IME visible | `WindowInsetsAnimation`/insets callback timestamp | ≤ 200 ms | ≤ 300 ms (IME dependent) |
| Tap → `startActivity` call | trace `tachyon.launch` from ACTION_UP | ≤ 4 ms | ≤ 8 ms |
| Background index rebuild (labels cached) | `TraceSectionMetric("tachyon.indexRebuild")` | ≤ 150 ms | ≤ 300 ms |
| Config load + parse (bundled + override) | `tachyon.configLoad` | ≤ 5 ms | ≤ 10 ms |
| Release APK size (incl. 4 full TTFs) | `ls -l` | ≤ 1.5 MB | same |
| Java heap after start | `dumpsys meminfo` | ≤ 12 MB | ≤ 15 MB |
| Main-thread disk/network violations | StrictMode in instrumented tests | 0 | 0 |

Context: Android vitals considers a cold start ≥ 5 s, warm ≥ 2 s, hot ≥ 1.5 s "excessive";
these budgets are 10x+ stricter because the app does almost nothing.

---

## 3. Boox: confirmed vs unknown

| Topic | Status | Evidence / notes |
| --- | --- | --- |
| Panel 824x1648, 300 ppi B/W, 150 ppi color (Kaleido 3), 6.13", SD750G, 8 GB | **Confirmed** | Boox shop listing; reviews. Kaleido canvas is darker than mono e-ink: maximise contrast, pure #000 on #FFF. |
| Density 300 → 1 dp = 1.875 px; mockup unit = 2 px = **1.0667 dp** (not 1.087) | **Confirmed** (arithmetic) | Single device: compute **px directly** (`units × 2`) for exact pixel alignment; avoid fractional dp rounding (1 px dividers, 2 px borders). |
| 16 gray levels on Onyx panels | **Confirmed** (Onyx E-ink dev guide) | Prefer #444444, #BBBBBB/#CCCCCC over between-level grays. Fast modes (A2/DU) collapse to black/white. |
| Onyx dev guidance: no animation, no transparency layers, text ≥ 14 sp, bold custom fonts, touch targets ≥ 36 dp (≥ 48 dp near edges) | **Confirmed** (Onyx `Eink-Develop-Guide.md`) | Design already complies (56/60 unit rows ≈ 60/64 dp). |
| `EpdController` (`onyxsdk-device`): `setViewDefaultUpdateMode`, `invalidate(view, UpdateMode.GC)`, `applyApplicationFastMode`, `refreshScreen`, `applyGCOnce` | **API exists (confirmed in Onyx docs)**; works for third-party apps on Palma 2 Pro / Android 15: **unknown** | Onyx docs show the calls; unofficial docs say these are hidden APIs that need `hiddenapibypass`; KOReader maintainers report plain reflection no longer works on Android 11+ for Onyx light APIs. Treat as optional, flag-gated, reflection-only. Do not add the Onyx Maven repo (plain HTTP `repo.boox.com`) as a build dependency. |
| UpdateMode semantics: GC ≈ 700 ms full flash (clears ghosting), REGAL ≈ 300 ms (text, light bg), DU ≈ 120 ms (B/W only), A2 ≈ 20-30 ms (binary, ghosts), GU (16-level partial) | **Reported** (Onyx docs for names; unofficial docs for timings) | Timings are not measured on the Palma. |
| Full refresh via `adb shell am broadcast -a onyx.android.intent.action.REFRESH_SCREEN` | **Reported** (KOReader PR comment, older device) | Whether a normal app may send it on the Palma: **unknown**; cheap to try from the "Full refresh" command. |
| E Ink Center per-app refresh profile (opened by side-edge swipe on Tachyon) | **Confirmed exists**; exact Palma 2 Pro mode names: **unknown** | Settings stored per app; set the launcher's profile manually; side-edge swipe conflicts with horizontal swipes starting at the edge. |
| App Freeze (power management) kills/freezes background apps, may auto-freeze new installs | **Confirmed** (Boox manual, user reports; owner's device set new packages `enabled=3`) | Exclude the launcher; disable "freeze after install" if it affects launched apps. Frozen apps vanish from `getActivityList`, so label-matched pins should show a "frozen/disabled" state instead of silently failing. |
| Smart (side) button: Boox settings map single/double/long press to refresh, E Ink Center, app, back, screenshot | **Confirmed** (reviews, Boox listing) | Whether a foreground app receives a `KeyEvent`, and its keycode: **unknown**. Possibly only receivable if Boox mapping is "none" or "custom key". Spike with `getevent -lt` and the in-app key tester. |
| Volume keys delivered to foreground app | **Likely** (standard Android), **unverified** on Tachyon | Spike. Boox may remap volume to page turn per app in E Ink Center. |
| Front light control from a third-party app | **Unknown / likely blocked** | Onyx `DeviceController.setLightValue` via reflection reported blocked on Android 11+ without hidden-API bypass; `Settings.System.SCREEN_BRIGHTNESS` reported ignored on Onyx. Fall back to opening Boox's control center/settings. |
| NaviBall (`com.onyx.floatingbutton/.FloatButtonSettingActivity`) | **Confirmed** (owner device + Onyx AppOpenGuide) | Overlay; can obscure permission prompts (owner observed). Currently OFF per README. |
| Screensaver image path / programmatic set | **Unknown** | Anecdotes: Boox file manager "set as sleep image"; a `Screensaver/` storage folder on some models. Out of scope now; spike later. |
| Built-in Onyx components launchable via `am start -n` (calculator `com.onyx.calculator/.Calculator`, deskclock, etc.) | **Reported** (Onyx AppOpenGuide, older firmware) | Usable as raw-intent actions if present; resolve at index time. |
| `hasShortcutHostPermission()` (app shortcuts) | **Confirmed** (Android docs) | Only the *current default launcher* can read shortcuts: shortcut search works only once Tachyon is HOME. Must degrade gracefully otherwise. |

---

## 4. Android launcher performance (details)

### 4.1 Start types and what matters for a launcher

- Cold start = process creation + `Application` + Activity; warm = Activity recreated in
  existing process; hot = Activity brought to front. TTID is reported by the system
  (`ActivityManager: Displayed`), TTFD needs `reportFullyDrawn()`.
- For a launcher, the **HOME resume (hot) path dominates everyday feel**: every HOME press
  is `startActivity(HOME)` → `onNewIntent` → `onRestart/onStart/onResume` → one frame.
  Keep `onNewIntent`/`onResume` free of I/O and IPC (no `PackageManager`, no config reload,
  no file reads; schedule any refresh check on the executor and repaint only if changed).
- Cold starts happen after boot, after an OOM kill, after a Boox freeze, or after an
  update. Cold start must still render Home from the snapshot without waiting for IPC.
- `resumeWhilePausing="true"` lets the launcher resume while the previous app is still
  pausing (Launcher3 uses it).
- `singleTask` + `onNewIntent`: `onNewIntent` runs only if the Activity exists; otherwise
  `onCreate` runs. Both must lead to the same state code path.

### 4.2 Application and class loading

- No `Application` subclass. No static initializers with work. Lazy singletons
  (`by lazy(LazyThreadSafetyMode.NONE)` on main-only objects).
- App Startup (`androidx.startup`) is useful only to *consolidate* many library
  initializers; with zero libraries it is pure overhead (it is a ContentProvider). Remove
  `InitializationProvider` if a dependency merges it.
- Class loading/verification cost is proportional to classes touched at startup. R8
  full mode + Baseline/Startup profile + `speed`/`speed-profile` compile removes most JIT and
  verification cost. Kotlin lambdas/inline classes are fine; avoid kotlin-reflect, coroutines
  (startup cost of dispatcher machinery) and enum-heavy `values()` calls in hot paths.
- Programmatic views avoid `LayoutInflater` reflection and XML parsing. With a single custom
  View there is nothing to inflate.

### 4.3 Profiles on a sideloaded APK

- Play installs Baseline Profiles at install; sideloads need ProfileInstaller *or* a manual
  compile. ProfileInstaller copies the profile into the ART `cur` dir and `bg-dexopt` picks
  it up later when idle, so it is not immediate. For a one-device app, explicit
  `cmd package compile -f -m speed-profile|speed <pkg>` after install is the
  deterministic route; `install-multiple apk + .dm` is the Play-equivalent route.
- Verify: `dumpsys package dexopt` shows `[status=speed-profile] [reason=install-dm]` or
  `[status=speed] [reason=cmdline]`. `ProfileVerifier.getCompilationStatusAsync()` gives
  in-app status codes (for example `RESULT_CODE_COMPILED_WITH_PROFILE`).
- Reset for benchmarking (API 34+): `cmd package compile -f -m verify <pkg>` and
  `pm art clear-app-profiles <pkg>`.
- Startup Profiles + DEX layout optimization: requires R8, AGP ≥ 8.2 (default-on ≥ 8.3),
  Macrobenchmark ≥ 1.2. Startup rules are emitted to
  `src/<variant>/generated/baselineProfiles/startup-prof.txt`.
- ProfileInstaller can interfere with profile *collection*; Macrobenchmark handles that, but
  for manual collection broadcast `SKIP_FILE` first.

### 4.4 Rendering text lists

- One custom View for the list draws all rows: for each visible row
  `canvas.drawText(label, x, baseline, paint)`; selected row = `drawRoundRect` (radius 12
  units = 24 px) in black + white bold text. No `TextView`, no `RecyclerView`
  (`RecyclerView` adds a library, adapters, view holders and layout passes for at most
  about 14 visible rows).
- Precompute per item at index time: display string, ellipsized display string for row
  width, width in px for regular/bold paints. `BoringLayout`/`StaticLayout` are only needed
  for multi-line text (Dashboard "Remember" block): build once, cache, re-use until text
  changes.
- `Paint` objects are created once; never in `onDraw`. Turn off `isFakeBoldText`; use real
  bold TTF.
- Fonts: `Typeface` creation from a TTF parses the font file (a few ms each; Atkinson and
  Plex TTFs are about 50-200 KB). `resources.getFont()` with `res/font` is cached by the
  framework. Load the faces needed for Home first; others after first frame.
- Hardware acceleration stays on (default). Avoid `setLayerType(LAYER_TYPE_SOFTWARE)` and
  any alpha (`setAlpha`, translucent colors) which force offscreen layers.

### 4.5 LauncherApps API

- `getActivityList(packageName = null, user)`: one binder call returning all launchable
  activities. Cost is dominated by `getLabel()` per item (resource loading per package).
  Launcher3 runs this in its `LoaderTask` on a worker thread and binds to UI later, with
  the workspace loaded from its own database first. The same pattern applies here: persisted
  snapshot first, live reconciliation second.
- `LauncherApps.Callback`: `onPackageAdded`, `onPackageRemoved`, `onPackageChanged`,
  `onPackagesAvailable/Unavailable`, `onPackagesSuspended/Unsuspended`, `onShortcutsChanged`.
  Use it instead of `PACKAGE_*` broadcasts.
- Shortcuts: `getShortcuts(ShortcutQuery().setQueryFlags(FLAG_MATCH_DYNAMIC or FLAG_MATCH_MANIFEST or FLAG_MATCH_PINNED), user)`.
  Requires `hasShortcutHostPermission()` (current default launcher or active voice
  interaction service) else `SecurityException`. `FLAG_MATCH_PINNED_BY_ANY_LAUNCHER` requires a
  privileged permission: don't use. Query per package on the executor; cache
  `(package, id, shortLabel, longLabel, disabled)` in the snapshot; refresh on
  `onShortcutsChanged`. Launch with `startShortcut(packageName, id, null, opts, user)`.
- Pinning requests from other apps (`ACTION_CONFIRM_PIN_SHORTCUT` with `PinItemRequest`) go to
  the default launcher. Optional: accept them and add as search items ("pinned shortcuts"),
  calling `request.accept()`.

### 4.6 IME latency

- Reliable show: `requestFocus()` + `WindowInsetsController.show(ime())` (scheduled after
  window focus). Alternative: in `onWindowFocusChanged(true)` → `post { imm.showSoftInput(v, 0) }`.
- `showSoftInput` silently fails if the view is not yet connected to the IME (window not
  focused) — the classic race at activity start/resume.
- On HOME-press return while search was open: the activity's window loses and regains focus;
  re-issue `show(ime())` only if the state is Search.
- IME choice dominates perceived latency on e-ink (the IME redraws its own surface). A
  suggestion-free input type reduces IME redraws per keystroke.

### 4.7 startActivity and transitions

- `ActivityOptions.makeCustomAnimation(ctx, 0, 0)` requests no transition (0 = no animation);
  Android 14+ also has `Activity.overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)`
  for the launcher's own exit, replacing `overridePendingTransition`. The owner's global
  animator scales are already 0.
- `makeBasic()` gives defaults; no benefit here.

### 4.8 Frame metrics and StrictMode

- `Window.addOnFrameMetricsAvailableListener` (API 24) gives per-frame
  `INTENDED_VSYNC_TIMESTAMP`, `INPUT_HANDLING_DURATION`, `DRAW_DURATION`, `TOTAL_DURATION`,
  `GPU_DURATION`; combine with the triggering `KeyEvent.getEventTime()` /
  `MotionEvent.getEventTime()` for an in-app "input → frame" latency.
- StrictMode thread policy catches accidental disk reads (config, snapshot, frecency) on
  main; VM policy catches leaked closeables (HTTP).

---

## 5. Boox / Onyx specifics (details)

### 5.1 Refresh control

- Onyx's public demo repo documents `EpdController.setViewDefaultUpdateMode(view, UpdateMode.GU|REGAL)`,
  full refresh `EpdController.invalidate(view, UpdateMode.GC)`, and
  `EpdController.applyApplicationFastMode(APP, enable, clear)` for scrolling/dragging.
  Update modes listed: DU, DU_QUALITY, GU, GU_FAST (deprecated), GC, GC_4 (deprecated),
  ANIMATION, ANIMATION_QUALITY, REGAL, REGAL_D. Presets: NORMAL, FAST_QUALITY, REGAL, FAST,
  FAST_X.
- Artifacts: `com.onyx.android.sdk:onyxsdk-device` (1.1.11 in the demo README; a 1.2.x line
  is reported) from `http://repo.boox.com/repository/maven-public/`.
- On Qualcomm Boox devices, KOReader drives refresh via reflection on
  `View.postInvalidateDelayed(long, int, int, int, int, int)` plus Onyx constants in
  `android.onyx.optimization.Constant` (e.g. `UI_DU_QUALITY_MODE=2305`,
  `UI_A2_QUALITY_MODE=2308`, `EINK_WAVEFORM_MODE_GC16=2`, `UPDATE_MODE_REGAL=3`), and had to
  suppress the system's own refresh. A2 only worked when enabled in Onyx's app settings.
  This is complex, firmware-specific and unverified for Android 15: **do not depend on it.**
- Recommended stance: rely on the system E Ink Center profile for the launcher (owner sets
  it once), draw minimal diffs, and expose "Full refresh" as a command that tries in order:
  (1) reflective `EpdController.invalidate(root, GC)` (if class present), (2) broadcast
  `onyx.android.intent.action.REFRESH_SCREEN`, (3) a software fallback: draw a full-black
  frame then the normal frame (forces a full-area transition; ugly but works anywhere).
- Hidden API: if experimenting, the LSPosed `AndroidHiddenApiBypass` library
  (`HiddenApiBypass.addHiddenApiExemptions("Landroid/onyx/")`) is what the unofficial Onyx
  docs and KOReader discussions point to. That adds a dependency and is fragile; keep it out
  of the default build.

### 5.2 Freezing, keys, light, screensaver

- **App Freeze**: Settings → Apps & notifications → Freeze settings; keep "Do not freeze
  apps running in background" on, exclude the launcher, consider turning off
  "Automatically freeze after installing". On this Palma, newly installed packages were
  observed as `enabled=3` (disabled-user), so after any install verify with
  `dumpsys package <pkg> | grep enabled`.
- **Keys**: Smart button is configurable in Boox settings (single/double/long). Unknown
  whether events reach apps; the in-app key tester + `getevent -lt` answers it.
- **Front light**: no reliable third-party API on Android 11+; open the Boox control
  center instead.
- **Screensaver**: no documented API. Later spike.
- **E Ink Center**: per-app settings; on Tachyon opened via side-edge swipe. Reports say
  per-app "optimization" can alter DPI/contrast; ensure the launcher profile does not
  scale DPI (would break pixel-exact layout).

---

## 6. E-ink UX

- **Why no animation**: each frame is a panel update of ~120-700 ms depending on waveform;
  intermediate frames become smear/ghosts. One state change → one frame.
- **Ghosting**: fast binary waveforms (A2/DU) leave residue; REGAL is tuned for text on
  light background with minimal ghosting; GC clears everything with a black flash.
  Offer a "Full refresh" command and optionally do a full refresh when returning to Home
  after N state changes (configurable, default off).
- **Partial vs full**: partial modes only drive changed pixels; the update region is
  derived from surface damage. Keep damage small: only re-record changed rows, keep
  clock/battery isolated, never repaint the whole screen for a selection change.
- **Contrast**: pure black on white; Kaleido 3 colour filter darkens the white, so avoid
  light grays for text. Secondary text gray should be on a panel level (#444444).
- **Dithering**: between-level grays get dithered (noise pattern). Keep grays to 0x00,
  0x44, 0xBB/0xCC, 0xFF.
- **Perceived latency**: the panel update is the bulk of touch-to-pixel time and cannot be
  shortened by the app, so: (1) never add app latency on top (no double-tap wait, no
  thread hop, no layout pass, fire swipe at threshold); (2) for navigation (volume keys,
  typing), show the new selection in the same frame as input; (3) for launch taps, skip the
  pressed-state frame and launch immediately; (4) avoid blinking cursors, spinners, progress
  bars, and periodic repaints (clock only per minute).
- **Antialiasing**: keep text antialiasing on (REGAL/HD render grays); in A2/fast modes
  AA pixels threshold to black/white, which bold fonts tolerate well.

---

## 7. Ideas worth stealing

### 7.1 Matching and ranking

- **fzf v2** (modified Smith-Waterman): scoreMatch 16, gap start -3, gap extension -1,
  boundary bonus 8 (after whitespace 10, after delimiter 9), camelCase/digit bonus 7,
  consecutive bonus 4, first-char multiplier 2. For labels < 40 chars and a few hundred items
  the O(n·m) DP is microseconds; pre-reject with a 64-bit char mask.
- **Tiers first, scores second**: exact alias/keyword (4) > label prefix (3) >
  word-start/acronym ("yt" → YouTube, "wf" → Wispr Flow, "1p" → 1Password) (2) > fuzzy (1).
  Within a tier: `matchScore + w·ln(1 + frecency) + queryBoost`. Frecency should not let a
  fuzzy match beat a prefix match.
- **Frecency**: KISS offers recency, frequency, frecency (count in a recent window ÷ distance
  since last launch) and "adaptive" (count in last 36 h). A decayed counter (Firefox-style)
  is cheaper: `score·e^(−λΔt) + 1` per launch, half-life a few days.
- **Query-specific learning** (Alfred "knowledge", KISS stores the query with each launch):
  record `(normalizedQueryPrefix → item)` pairs; when the same prefix is typed again, boost
  that item strongly. This is what makes "y⏎" reliably mean YouTube.
- **Normalize once**: lowercase, NFD + strip combining marks (ä→a for Finnish labels),
  collapse punctuation; keep original for display.

### 7.2 Features

- **Raycast quicklinks** with `{query}` (and `{query:urlencoded}`, `{clipboard}`): "g foo",
  "yt foo", "obs foo" (Obsidian URI `obsidian://search?query={query}`), "t3 ..." deep links.
- **Aliases** per item (Raycast aliases / Alfred keywords) in config.
- **Inline calculator** (Raycast, Blue Line Console): live result row; Enter copies.
  Recursive-descent parser over doubles with `+ - * / ^ %`, parentheses, unary minus,
  implicit multiplication, `sqrt sin cos tan ln log abs round`, `pi e`, thousands
  separators; format with `BigDecimal(x).round(MathContext(12)).stripTrailingZeros().toPlainString()`.
  Optional later: unit conversion ("1 inch in cm" as in Blue Line Console).
- **Commands with `>`** (Raycast/VS Code palette): reload config, full refresh, key tester,
  perf stats, app info (`ACTION_APPLICATION_DETAILS_SETTINGS`), settings panels
  (`Settings.Panel.ACTION_INTERNET_CONNECTIVITY`, `ACTION_WIFI`, `ACTION_VOLUME`,
  `Settings.ACTION_*_SETTINGS`), lock screen (`AccessibilityService.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)` only if
  the user enables the service; `DevicePolicyManager.lockNow()` needs device admin and forces
  credential unlock: skip).
- **Clipboard-aware row** (launcher has focus, so it can read the clipboard): if the clipboard
  holds a URL show "Open copied link"; if it holds text, "agent <clipboard>".
- **Webhooks to cloud agents**: `"agent <prompt>"` → POST JSON to a configured endpoint with
  `{query}`; secret referenced by name (`"auth": "secret:agent_token"`), resolved from an
  on-device store (Keystore-wrapped AES-GCM file in `noBackupFilesDir`, `allowBackup=false`);
  set via a masked in-launcher command, never in the repo or the adb-pushed config. Show the
  first line of the response inline as a result row; 10 s timeout; never on main.
- **Termux** `RUN_COMMAND`: service intent `com.termux/com.termux.app.RunCommandService`,
  action `com.termux.RUN_COMMAND`, extras `com.termux.RUN_COMMAND_PATH`,
  `..._ARGUMENTS`, `..._BACKGROUND=true`; requires `com.termux.permission.RUN_COMMAND`
  granted to the launcher and `allow-external-apps=true` in `~/.termux/termux.properties`.
- **Tasker** style: raw-intent action type (action/data/package/component/extras, broadcast
  vs activity vs service) covers Tasker/Automate intents generically.
- **Share targets**: action that sends `ACTION_SEND` text `{query}` to a specific
  package/component ("note foo" → Obsidian share).
- **Olauncher** ideas already in the default config: date + big clock + battery, left-aligned
  bold pins, swipe left/right app bindings, auto-show keyboard on search.
- **Niagara**: single-list thumb-reach layout (matches the bottom-anchored design).
- **T-UI / Blue Line Console**: everything is a typed command; history recall (volume-up on
  an empty query shows last queries).
- **Modes** (Raycast-like "profiles"): pins + bindings + E Ink preferences per mode,
  switchable by command or gesture.

---

## 8. Measurement

### 8.1 Macrobenchmark

- Module `:macrobenchmark` (`com.android.test`), target a `benchmark` build type
  `initWith(release)`, debug-signed, `matchingFallbacks += "release"`, non-debuggable,
  `<profileable android:shell="true"/>`.
- On the emulator, Macrobenchmark refuses by default: pass instrumentation arg
  `androidx.benchmark.suppressErrors=EMULATOR` (and `LOW-BATTERY` if needed). Emulator
  numbers measure the host; use them as regression guards only.
- Make the launcher the emulator's HOME first:
  `adb -s emulator-5554 shell cmd package set-home-activity <pkg>/.MainActivity`.
- Journeys:
  - Cold/warm start: `startActivityAndWait(Intent(ACTION_MAIN).addCategory(CATEGORY_HOME).setPackage(pkg))`
    with `StartupMode.COLD/WARM`, `StartupTimingMetric()`.
  - HOME resume: `setupBlock { startActivityAndWait(settingsIntent) }`, measure
    `device.pressHome(); device.waitForIdle()` with `StartupMode.HOT` (or measure the HOME
    intent explicitly) + `StartupTimingMetric()`.
  - Typing: setup = open search; measure `device.executeShellCommand("input text yout")`
    + `FrameTimingMetric()` + `TraceSectionMetric("tachyon.search", Mode.Sum)`.
  - Search-to-launch: type, press Enter, wait for target package window;
    `TraceSectionMetric("tachyon.launch")`.
- `FrameTimingMetric`: `frameDurationCpuMs` (UI + RenderThread CPU), `frameOverrunMs`
  (API 31+, negative is good). `TraceSectionMetric` is experimental (opt-in) and by default
  only counts sections in the target package.
- `CompilationMode.Partial()` (default, uses the Baseline Profile) for realistic numbers;
  `CompilationMode.None()` to see the profile's value.

### 8.2 Microbenchmark / JMH

- Core (pure Kotlin/JVM): JMH via the `me.champeau.jmh` plugin: `@State` with realistic
  data (300 app labels incl. Finnish diacritics, 300 shortcuts, 50 commands), queries of length
  1-8, `Mode.AverageTime` + `SampleTime` for percentiles, `-prof gc` for allocation.
- Optional `androidx.benchmark:benchmark-junit4` microbenchmarks on the emulator for
  ART-specific hot paths (search, calculator parse), but JMH on the desktop is enough to guard
  algorithmic regressions.

### 8.3 Ad-hoc tools

- `adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n <pkg>/.MainActivity`
  → `LaunchState: HOT|WARM|COLD`, `TotalTime`, `WaitTime`.
- `adb shell dumpsys gfxinfo <pkg> reset` … interact … `dumpsys gfxinfo <pkg> framestats`.
- Perfetto: `adb shell perfetto -o /data/misc/perfetto-traces/t.pftrace -t 10s sched freq gfx view input am wm ss`
  (+ app sections via `<profileable>`); the "Android App Startups" track shows startup
  bounds. Use `input` tag to correlate key events with frames.
- Keystroke-to-render: in-app, record `KeyEvent.eventTime` (or the time
  `commitText` arrives from the IME, since IME text arrives through the InputConnection, not
  as KeyEvents) and match it to the next `FrameMetrics` (`INTENDED_VSYNC_TIMESTAMP` +
  `TOTAL_DURATION`). On e-ink, true glass latency also includes the EPD waveform; only a
  high-speed camera measures that.

### 8.4 Perf report script

One script (`scripts/perf.sh` or similar) should: build release+benchmark, run JVM tests,
JMH (short config), connected instrumented tests and Macrobenchmark on `palma-api36` only
(`-s emulator-XXXX` always), parse the Macrobenchmark JSON
(`build/outputs/connected_android_test_additional_output/**/**-benchmarkData.json`) and JMH
JSON, print a table against the budgets in section 2, and exit non-zero on any breach.

---

## 9. Device spike plan

All commands are for the owner to approve and run (never automated by an agent, per repo
rules). Read-only first; `<dev>` is the current wireless/USB serial.

1. Geometry: `adb -s <dev> shell wm size; wm density; getprop ro.build.version.sdk`.
2. Keys: `adb -s <dev> shell getevent -lt` then press volume up/down, smart key (short, double,
   long). Note device node, `KEY_*` names. Repeat with the launcher's key tester to see what
   reaches the app (with Boox smart-key mapping set to "none" vs default).
3. Freeze state: `adb -s <dev> shell dumpsys package <pkg> | grep -i enabled` after install.
4. Compile state: `adb -s <dev> shell dumpsys package dexopt | grep -A1 <pkg>`.
5. Refresh: run the launcher's "Full refresh" command and observe which path (EPD reflection,
   broadcast, fallback) worked; log it on screen.
6. Grays: open a built-in test page with swatches #444444 #454545 #BBBBBB #BDBDBD #C4C4C4
   #CCCCCC and judge dithering by eye.
7. Startup on device (only with explicit approval to install there):
   `am start -W` for HOME, 10 runs each cold/hot.

---

## 10. Sources

Android performance
- App startup time: https://developer.android.com/topic/performance/vitals/launch-time
- Baseline Profiles overview: https://developer.android.com/baseline-profiles
- Manually create/measure profiles, sideloading, `install-multiple` + `.dm`, ProfileInstaller broadcasts: https://developer.android.com/topic/performance/baselineprofiles/manually-create-measure
- Debug Baseline Profiles: https://developer.android.com/topic/performance/baselineprofiles/debug-baseline-profiles
- ProfileVerifier status codes: https://developer.android.com/reference/androidx/profileinstaller/ProfileVerifier.CompilationStatus
- Startup Profiles / DEX layout: https://developer.android.com/topic/performance/startupprofiles/dex-layout-optimizations
- Macrobenchmark metrics: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics
- Macrobenchmark instrumentation args (suppressErrors, EMULATOR, profileable): https://developer.android.com/topic/performance/benchmarking/macrobenchmark-instrumentation-args
- Macrobenchmark codelab: https://developer.android.com/codelabs/android-macrobenchmark-inspect
- Soft keyboard visibility (reliable show): https://developer.android.com/develop/ui/views/touch-and-input/keyboard-input/visibility
- Control the software keyboard: https://developer.android.com/develop/ui/views/layout/sw-keyboard
- LauncherApps (hasShortcutHostPermission, getShortcuts, startMainActivity): https://developer.android.com/reference/android/content/pm/LauncherApps
- ShortcutQuery flags: https://developer.android.com/reference/android/content/pm/LauncherApps.ShortcutQuery
- Predictive back / overrideActivityTransition: https://developer.android.com/about/versions/14/features/predictive-back
- Launcher3 HOME onNewIntent fix (FLAG_ACTIVITY_BROUGHT_TO_FRONT): https://android.googlesource.com/platform/packages/apps/Launcher3/+/8531373%5E%21/
- Launcher3 model/loader overview: https://aospbooks.github.io/aosp-internal-book/48-launcher3/
- Non-SDK interface restrictions (Android 16): https://developer.android.com/about/versions/16/changes/non-sdk-16
- AndroidHiddenApiBypass: https://github.com/LSPosed/AndroidHiddenApiBypass

Boox / Onyx
- Onyx SDK demo + docs: https://github.com/onyx-intl/OnyxAndroidDemo (docs: `doc/EPD-Update-Mode.md`, `doc/EPD-Screen-Update.md`, `doc/EpdController.md`, `doc/Eink-Develop-Guide.md`, `doc/AppOpenGuide.md`, `doc/FrontLightController.md`)
- Unofficial Onyx SDK docs (EpdController, EPD rendering; partly AI-generated, verify): https://progressive-kiwi.github.io/onyx-inking-unofficial-docs/reference/epdcontroller.html , https://progressive-kiwi.github.io/onyx-inking-unofficial-docs/epd-rendering.html
- KOReader Qualcomm Onyx EPD controller PR (constants, REFRESH_SCREEN broadcast): https://github.com/koreader/android-luajit-launcher/pull/250
- KOReader Onyx lights discussion (reflection blocked on Android 11+): https://github.com/koreader/android-luajit-launcher/pull/471
- Older Onyx forum thread on refresh from apps: http://bbs.onyx-international.com/t/forcing-screen-refresh-programatically/2530
- MobileRead: third-party refresh/light restrictions: https://www.mobileread.com/forums/showthread.php?p=4070226
- MobileRead: KOReader generic e-ink detection: https://www.mobileread.com/forums/showthread.php?p=4445490
- Palma 2 Pro product page: https://shop.boox.com/products/palma2pro
- Palma 2 Pro review: https://www.parkablogs.com/content/boox-palma-2-pro-e-reader-review
- Liliputing Palma 2 Pro: https://liliputing.com/onyx-boox-palma-2-pro-is-a-400-phone-sized-ereader-with-an-e-ink-color-display-and-5g-cellular-data/
- Boox settings guide (freeze settings, smart button): https://tech.yahoo.com/computing/articles/first-four-settings-change-boox-220000274.html
- Palma review (side button single/long/double press): https://goodereader.com/blog/reviews/onyx-boox-palma-e-reader-review
- Debloat + App Freeze + E Ink Center dependency on stock launcher: https://eugenemdavis.net/archives/2025-08-27-debloat-and-improve-boox-tablet/
- App Freeze kills background apps (user report): https://www.zubersoft.com/mobilesheets/forum/thread-13001.html
- Owner device observations: kept outside this repository (Palma section; enabled=3 after install, NaviBall, Olauncher settings)

Launchers and matching
- fzf algorithm source: https://github.com/junegunn/fzf/blob/master/src/algo/algo.go
- KISS history/frecency SQL: https://github.com/Neamar/KISS/blob/master/app/src/main/java/fr/neamar/kiss/db/DBHelper.java
- Firefox frecency ranking: https://firefox-source-docs.mozilla.org/browser/urlbar/ranking.html
- Blue Line Console: https://f-droid.org/packages/net.nhiroki.bluelineconsole/
- Termux RUN_COMMAND intent: https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent
