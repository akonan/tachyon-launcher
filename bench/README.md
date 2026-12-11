# launcher-bench

A reproducible speed benchmark for Android HOME launchers. It works with any launcher and any
device: one command runs the whole benchmark against one adb serial. It writes raw JSONL rows
with full metadata, then a Markdown summary, a CSV and a self-contained HTML chart page.

Methodology: [docs/methodology.md](docs/methodology.md).

## Run it

```sh
# Full run. Cold-boots the AVD on that port, then shuts it down at the end.
./bench.sh --serial emulator-5584 --boot-avd palma-api36 --launchers all --runs 30 --anim 0,1

# On an emulator that is already running (a warning is logged if it has been up > 30 min)
./bench.sh --serial emulator-5584 --launchers tachyon,olauncher,stock --runs 5

# Only some metrics, quick memory read
./bench.sh --serial emulator-5584 --launchers tachyon,olauncher --metrics home,search --runs 10 --anim 1
./bench.sh --serial emulator-5584 --launchers tachyon --metrics memory --mem-idle 60

# Print what would happen (plan + every state-changing adb command); changes nothing
./bench.sh --serial emulator-5584 --launchers all --runs 30 --dry-run

# Re-summarize an earlier session
./bench.sh summarize results/<session>.jsonl

# Transfer check: does a device session agree with the emulator? (ratios, Spearman, Kendall, decisive pairs)
./bench.sh compare results/full-1-combined.jsonl results/<device-session>.jsonl --anim 0

# Rebuild the site's chart data (../site/data.js) from the committed results/summary-*.csv
./bench.sh site-data
```

Options (`./bench.sh --help`): `--metrics cold,warm,hot,home,search,scroll,memory,footprint`,
`--rounds` (number of interleaved rounds, default min(n,5)), `--warmup-cycles`, `--compile`
(`speed-profile` by default, or `none`), `--mem-idle` (seconds, default 300), `--mem-runs`, `--queries`
(default `q1,q2,q3`; `q1`..`q6`, each optionally with a variant: `q1:soft` types on the real soft keyboard and
times open-to-keyboard-ready, `q1:warm` keeps the target's process and activity alive), `--search-n-extra`
(n for every query after the first, default 10), `--scroll-anim` (default `1`),
`--load-gate`/`--load-gate-wait` (pause a block while host load1 > 10, up to 300 s), `--home-load-gate`
(a stricter gate before each block's HOME series, default 4; HOME rows above it are flagged in the summary),
`--gap-ms` (time between typed keys), `--skip-setup` (reuse installed and compiled launchers),
`--uninstall-after`, `--install-settle` (seconds to wait after the session's last APK install before
round 1, default 600: installs slowed the first rounds of `ab-appset-B`), `--keep-home-traces <ms>` (save the
raw trace of every HOME return slower than that, plus 10 fast ones per launcher and scale, to
`logs/<session>-home-traces/`; the row's `extra.trace_file` names it; diagnostics; classify them with
`python3 -I lib/trace_phases.py [--csv] logs/<session>-home-traces/*.txt`), `--trace-categories diag` (append
`sched binder_driver memreclaim` to the atrace categories and use a 16 MB buffer; diagnostic sessions only, timings
are not comparable with default-category sessions), `--sf-buffers` (save `dumpsys SurfaceFlinger` after each block's
HOME warm-up return to `logs/<session>-sf-buffers/`, parsed buffer list in the warm-up rows' `extra.sf_buffers`),
`--host-regime H|P` (declare and enforce the host memory regime of the home-tail plan; H needs `--boot-avd` and waits
up to `--regime-wait` s for 5 idle minutes), and `--session <name>`. Every HOME row of an emulator session also
carries `extra.host`: the emulator process's major/minor page-fault deltas and the host's PSI memory/io stall deltas
over the return, plus the block's emulator VmRSS/VmSwap and host MemAvailable (`extra.host.block`); the window's
pixel format is `extra.window.fmt`. Two launcher ids may share a package with
different APKs (`tachyon-pre`, the pre-S3 Tachyon build, `include: false`): the harness re-runs the full setup
(install, warm-up, compile) whenever a block needs the other APK, and puts Tachyon's own APK back at the end. A session name that already exists is refused, so runs are never overwritten.

**Guard:** only `emulator-*` serials are accepted. A real device needs `--real-device` plus
`--device-profile <name>` (`devices/<name>.sh`), and the profile's read-only `preflight` must accept
the serial before any other adb command is sent to it. The Boox Palma 2 Pro profile and its plan
(prepared, not yet run): [docs/real-device-plan.md](docs/real-device-plan.md). On a real device the
harness never replaces or uninstalls an existing install, the profile uninstalls exactly what the
run installed, and the serial is stored only as a hash in the results.

At the end the harness restores Tachyon (`io.github.akonan.tachyon/.LauncherActivity`) as HOME, the
original animation scales and the network, and force-stops the other launchers. With
`--boot-avd`, it also shuts down the emulator it started (unless `--keep-emulator` is given).

## Layout

| path | what |
| --- | --- |
| `bench.sh` | entry point (`python3 -I lib/bench.py`, or `summarize`) |
| `launchers.json` | launchers as data: package, HOME activity, APK source URL, expected signer, include flag |
| `adapters/<id>.json` | per-launcher steps: `onboarding`, `grant`, `calibration`, `search.open/submit`, `app_list.open`, plus N/A reasons |
| `tachyon-lab*` in `launchers.json` | side-by-side lab builds of Tachyon (`assembleLab`, APKs in `../android/dist/lab/`, `include: false`) for A/B sessions on a real device whose Tachyon is release-signed; see `../android/docs/performance.md`, "Lab build" |
| `devices/<profile>.sh` | device hooks `preflight`/`info`/`prep`/`post_install`/`restore` (`emulator.sh`; `boox-palma2pro.sh` for the phone, config in gitignored `boox-palma2pro.conf`; `boox-palma.sh` is retired) |
| `stubs/generate.py` | deterministic set of 150 filler stub apps plus 6 search targets and 2 decoys (app set v5; built into `stubs/build/`, gitignored) |
| `devices/<profile>.ime.json` | soft-keyboard key positions for the `soft` search variant (`emulator.ime.json`: Gboard at 824x1648) |
| `lib/` | runner, metrics, atrace parser, provenance, summarizer, `compare.py` (session vs session) |
| `cache/apks/<pkg>/` | downloaded APKs (untrusted data, gitignored, only ever installed on the emulator) |
| `results/<session>.jsonl` | raw rows: `session`, `launcher` (provenance and setup), `result` (one row per attempt), `end` |
| `results/summary-<session>.{md,csv,html}` | summaries |
| `lib/site_data.py` | `./bench.sh site-data`: `results/summary-*.csv` + `launchers.json` + `stubs/generate.py` labels -> `../site/data.js` (which session backs which chart is listed in the script) |

### Adding a launcher

Add an entry to `launchers.json` (`id`, `pkg`, `homeActivity`, `apkUrl` from the F-Droid repo or
a GitHub release asset, `versionCode`, `include`). For a GitHub source, also add the expected
signer `expectedSignerSha256` and `apkSha256`. Then write `adapters/<id>.json`; the pilot
adapters are the examples. Without an adapter, the launcher still gets cold, warm, hot, HOME,
memory and footprint numbers. Search and scroll are then reported as `na` ("no adapter file").
Run once with `--runs 1 --rounds 1 --warmup-cycles 1` and check the `failed` rows before a real run.

Step ops: `tap` (`at` as a screen fraction or in px), `swipe`, `key`, `sleep`, `shell`, `home`,
`back_until` (press BACK until the launcher is on top), `tap_text` (found with uiautomator),
`type_query`, `calibrate` / `tap_calibrated` (find a node once, outside the measured runs). `calibrate` takes
an optional `within: [x0, y0, x1, y1]` (screen fractions); among matching nodes the topmost inside it wins,
and a calibration that finds none is retried up to 3 times (added after session `full-1`, where Pixel
Launcher's predicted-hotseat icon matched the target label first; stock and Lawnchair use `[0, 0, 1, 0.5]`).

Adapter fields besides the steps: `search.open_steps` (user inputs the open sequence counts as;
state-normalising inputs such as Kvaesitso's second BACK or Fossify's priming swipe are not
counted), `search.caveats`, `app_list.reverse` (the list opens at its END, e.g. KISS: the fling
pattern is mirrored) and `app_list.pattern` (overrides the fixed `uuuuddd` pattern where it would
leave the list: Pie and Kvaesitso close their list on a down-fling at the top, so they use
`uuuu`). The pattern actually used is stored on every scroll row (`extra.pattern`); a launcher
with an overridden pattern is not strictly like-for-like on scroll.

### Onboarded launchers (2026-11-13, palma-api36)

All 13 included launchers have an adapter. Every APK's sha256 and signer were re-checked against
the signed F-Droid index (entry.jar signer and index hash verified) or, for Lawnchair, against the
GitHub release asset digest from the GitHub API. Every HOME activity was confirmed on the device
(`query-activities`, `set-home-activity`, `resolve-activity`). Smoke pass: session
`onboard-smoke-1` (n=3, both animation scales, `--mem-idle 60`).

| id | search: open / submit / steps for `zeni` | app list | notes |
| --- | --- | --- | --- |
| tachyon | swipe / auto (>= 2 letters, unique) / 5 | na (no drawer) | baseline profile |
| stock | swipe / 300 ms + tap result / 6 | swipe, All apps | cold start always WARM (Quickstep) |
| olauncher | swipe / auto (unique) / 4 | swipe, BACK | |
| kiss | tap bar / Enter / 6 | button, list opens at its end (`reverse`) | contacts permission denied |
| pie | tap / Enter / 6 | tap, grid; pattern `uuuu` | battery-optimisation prompt skipped |
| discreet | swipe + tap 'Search' / Enter / 7 | swipe, grid | targetSdk 34 |
| mlauncher | swipe + tap field / 300 ms + tap result / 7 | swipe | onboarding requires usage access (granted via appops) |
| ulauncher | swipe / auto (unique) / 4 | swipe, separate activity | notifications denied |
| lastlauncher | swipe / auto (unique) / 4 | na (Flutter SurfaceView) | |
| minimalsf | none (field focused on Home) / auto (unique PREFIX) / 1 | button | target is the only Z label: favourable |
| kvaesitso | BACK (clear old query) / Enter / 6 | BACK BACK swipe down; pattern `uuuu` | 4 permission providers turned off |
| fossify | swipe + tap field / 300 ms + tap result / 7 | swipe | first swipe after process start ignored: priming swipe + BACK |
| lawnchair | swipe / 300 ms + tap result / 6 | swipe | not the recents provider |

Each adapter's `notes`, `caveats` and `quirk` fields hold the details. KISS and Kvaesitso crash in
the background (`SecurityException: Caller can't access shortcut information`) when another
launcher becomes HOME; this happens outside their own blocks and their next start is cold.

Smoke result (`onboard-smoke-1`, 13 launchers x 2 scales x n=3, about 64 min including setup and
60 s memory idles): no setup failures; 1 failed Lawnchair search (the calibrated result tap found
no launch), stock cold rows `invalid` as expected, scroll `na` for Tachyon and Last Launcher. Note
that `--runs N` sets n for every timing metric including search and scroll; leave it out to get
the defaults (30 / 20 for search / 10 for scroll). At about 27 s per launcher block and repetition,
a full 13-launcher run with `--runs 30` takes about 7 hours (5.9 h timing, 1.2 h setup and memory); with the defaults about 5.

## Caveats (read before quoting numbers)

- **Emulator, not a phone.** These are x86_64 emulator numbers with a software GPU
  (`swiftshader_indirect`), 4 vCPUs and 3 GB of RAM. The comparison between launchers is what
  matters; the absolute values are not. Frame-time metrics are the most affected, because
  software rendering makes p90 and p99 frame times far worse than on real hardware.
- **Host noise.** The emulator shares the host. Host load is recorded on every row. Run with the
  host otherwise idle and interleave rounds (the default) so drift hits every launcher.
- **Stock (Pixel Launcher) cannot be cold-started.** SystemUI binds its
  `TouchInteractionService` (Quickstep), so the system restarts the process immediately after
  `am start -S`. Its "cold" rows come back `LaunchState=WARM` and are kept as `invalid`. The
  summary shows them as "no valid runs", with their median for reference.
- **Tachyon has no fling-scroll app list** (search is the app list) and renders Home in a software
  window by default, which `gfxinfo` cannot see. Its scroll metric is `na`, with that reason.
- **Search: rank by `search_user_steps` and `search_decisive_input_to_frame_ms`, not by `search_to_app_ms`.**
  The summary's headline does this. The first-key-to-frame number is mostly (keys - 1) x the scripted
  ~160 ms typing gap plus fixed adapter pauses plus the target stub's own ~250 ms start; the launcher's
  own latency from the decisive input to the launch intent (`search_input_to_intent_ms`) is a few ms for
  most launchers. Six queries (see docs/methodology.md) show how key counts depend on the app set.
  Outcomes are counted per attempt: `failed` = **no launch** (the target was never started), and
  **`wrong_app`** = the launcher itself launched another app while the query was typed (auto-launch;
  its package is in the row). It is shown as a cost in the headline and ranked below no launch: it costs the
  user an app start, a HOME press and a retry. **`wrong_on_submit`** (summarizer, from `wrong_after_input`
  `submit:N`) = the target was not offered and the harness's scripted Enter / IME action ran the selected
  row, usually a web search (KISS q6 Chrome, Kvaesitso q5/q6 Google app). A tap adapter in the same
  situation records no launch, so `wrong on Enter` is shown but ranked like no launch.
- **Why launchers fail q3 `orre` (Quiet Orrery)** (corrected 2026-11-14; earlier text blamed
  "prefix-only matching" for all of them):
  - Olauncher, µLauncher and Last Launcher are *substring* matchers that strip spaces and separators
    first (Olauncher `AppDrawerAdapter.kt` `normalizeForSearch`, µLauncher `FilterHelper.kt`, Last
    `ranking.dart` `foldForSearch`). "Harbor Reader" becomes "harborreader", which also contains `orre`, so
    the query never has a unique match; they launch only on a unique match and have no submit step, so the
    run ends with **no launch**. With spaces kept, `orre` would be unique.
  - Discreet matches from the start of the whole label only (`SearchAdapter.java`: the label's first
    n characters must equal the query), so `orre` matches nothing and Enter launches nothing: **no launch**.
  - MinimalSF matches label prefixes and launches on the first unique one: after `or` only "Orbit Puzzle"
    (`bench.stub.s053`) starts with "or", so it launches that app at key 2: **wrong app**, recorded as
    `wrong_app` (full-1/full-2 rows are re-classified by the summarizer from their `top=` reason).
- **Search differs by design.** Olauncher auto-launches on a unique match. Tachyon auto-launches
  when at least 2 letters match exactly one app. Pixel Launcher needs a tap on the result,
  because Enter opens a web search. `search_to_app_ms` includes the typing cadence (about
  165 ms per key, as observed and recorded). `search_decisive_input_to_frame_ms` measures only
  from the last needed input to the frame. `search_user_steps` counts the inputs.
- **The decisive-input metric is dominated by the target app's own cold start** (about 250 ms
  for a stub on this emulator). Expect small differences between launchers there. The `warm` variant
  (`q1-warm`) keeps the target alive, so the same journey ends in a hot start of the target.
- **Keyboard.** The hardware-key variants (`q1`..`q6`) type with `input keyevent` while the device's
  default IME is selected; on this AVD that is `com.callstack.agentdevice.imehelper` (installed
  2026-11-12, so full-1/full-2 most likely ran with it), which shows no keyboard window. The `soft` variant
  selects Gboard for its jobs (after the block's other jobs, with one untimed show first), taps the
  keys from `devices/emulator.ime.json`, replaces Enter by the IME action key, and replaces the untimed
  1 s open settle by a timed window. The open metric is `search_open_input_to_ready_ms` (derived by the
  summarizer): finger-down of the open input to the end of the IME insets animation (keyboard at rest),
  for single-input opens; multi-input opens are n/a, because the scripted pauses between their inputs are
  harness time. `search_open_to_ready_ms` (from the end of the gesture; negative when a launcher opens
  search during the swipe) is kept only to show the mid-swipe trigger: it depends on the scripted swipe
  length (150 ms), so it is not comparable across launchers. Launchers whose open gesture does not show the
  keyboard have a `soft_open` sequence that taps the search field (stock, Lawnchair, Kvaesitso, Discreet),
  counted in their steps. The session row records the default IME and the layout used.
- **Animation scale 0 versus 1.** `home_first_frame_ms` barely changes with the animation scale.
  `home_settled_ms` (end of the WM transition) is the "feel" number at 1x.
- **HOME is reported as tie groups, hot returns only.** A HOME row counts only if the system reports
  launch kind `hot` (the summarizer re-applies this to old sessions: 130 warm rows in full-1 were `ok`).
  The HOME report shows median [95% CI], p90 and groups of launchers whose median difference to the
  group's fastest launcher has a round-clustered CI (whole rounds resampled) that includes 0; it is not a
  rank, and "tied" means "not separable within the shown resolution", not equal. Rows above `--home-load-gate`
  (default 4; full-1 HOME ran at load1 median 5.4, full-2 at 7.2) are flagged and a median without them
  is shown. **Session drift:** compare launchers with the within-round paired differences table (each
  round's block median minus Tachyon's block median in the same round), not across sessions.
- **Compilation.** Every launcher is compiled with `speed-profile` after a scripted warm-up, and
  the JIT profile is flushed with SIGUSR1 first. Bundled Baseline Profiles are kept: Tachyon ships one
  (608 B), and so do most others (Olauncher 2.2 kB, KISS 1.9 kB, mLauncher 9.2 kB, Kvaesitso 11.7 kB,
  Lawnchair 12.8 kB, ...; Pie has none, stock is a system app). `baseline_prof_bytes` is in the
  provenance. The compiler filter is stored on every row.
- **Tachyon renders Home in a software window** (no RenderThread, no EGL context). On this emulator's
  software GPU that path is unusually cheap, which affects cold start and memory, not only frame
  metrics. The `tachyon-gpu` control row (same APK, `home.renderer=gpu`) measures that share.
- **Memory**: `--mem-runs` samples per launcher, interleaved, other launchers force-stopped first.
  `Graphics` PSS reads 0 with the software GPU; the category breakdown and swapped PSS (zram) are
  stored. The idle time matters a lot (after 10 s, Olauncher was at ~113 MB PSS; after 300 s in
  `full-1`, ~30 MB), so compare only samples with the same `--mem-idle`.
- **HOME settled at 1x depends on the window type**: home windows that show the wallpaper get the
  wallpaper-open transition (~265 ms); opaque windows without `SHOW_WALLPAPER` (Tachyon, MinimalSF,
  Last Launcher) get the plain activity-open animation (~530 ms); Pixel Launcher plays its own remote
  animation (~380 ms). Window flags and the transition handler are stored on every HOME row. Do not
  rank launchers on `home_settled_ms`; it reflects a system animation choice.
- **Onboarding** is scripted from what the launcher showed on this image. A new launcher version
  can change it. Setup failures are logged, and the launcher is skipped, not measured broken.
- **Pixel Launcher search has a fixed 300 ms pause before the result tap** (adapter `submit`),
  because Enter does not open the app and the results must be on screen first. That pause is
  inside its `search_to_app_ms`; compare `search_decisive_input_to_frame_ms` for launcher latency
  alone. In the pilot, 1 of 10 stock search attempts tapped before the result was there and is
  recorded as `failed`.
- **Small n makes the outlier list noisy.** With n=5, Tukey fences flag one or two values in
  almost every cell. They are listed, never removed; at n=30 the list becomes meaningful.
- **Hot start is at the timer floor** (about 20 ms for every launcher). Differences there are
  noise. The bootstrap CI shows this.
- **Tachyon's local APK is checked against the signer recorded in `launchers.json`**
  (`signerSha256`), not against a public index: the check is self-attested. The APK is signed with
  the Android Debug certificate and built from source that is not committed anywhere yet; the
  provenance records the source tree's content hash (`source_tree_sha256`) and git state so the
  numbers can be tied to a later publication of that source.

## Changes 2026-11-14 and session `changes-1`

Research action plan section 6, items 1-11: hot-only HOME everywhere, HOME tie groups with CIs and p90,
`wrong_app` status, corrected q3 reasons, headline by steps and decisive input to frame, soft-keyboard
variant with open-to-keyboard-ready, queries q4-q6 (app set v5), warm-target variant, HOME load gate,
within-round paired differences. Summaries: `results/summary-full-2.*`. The repository keeps only the runs behind the site;
see `results/README.md`.

## Pilot (session `pilot-2`, 2026-11-13)

Command: `./bench.sh --serial emulator-5584 --boot-avd palma-api36 --launchers tachyon,olauncher,stock --runs 5 --anim 0,1 --session pilot-2`.
It took 31 minutes, including the cold boot, setup (about 1.2 min per launcher), 12 min of
interleaved timing rounds and 15 min of memory idle. (Its results are not in this repository.)

Measured time per repetition (from the row timestamps): cold 2.6 s, warm 1.7 s, hot 1.7 s,
HOME 3.0 s, search 7.1 s, scroll 7.8 s. **Full-run estimate for about 12 launchers at n=30
(search 20, scroll 10), at both scales:** about 8 min of timing per launcher and scale, so about
3.3 h. Add about 15 min of setup, 60 min of memory idle (5 min each) and the boot. That is
**about 4.5 to 5 hours** in total. Launchers without search or an app list are faster.
