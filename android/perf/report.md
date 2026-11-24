# Tachyon perf report

**PASS** · 2026-11-17T12:42:38Z · `e3c59a8+dirty` · target **emulator** (`emulator-5580`)

Device: sdk_gphone64_x86_64 · API 36 · 4 cores · build `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`

> Emulator numbers measure this workstation's CPU through a software GPU (swiftshader); they are regression guards, not Palma numbers. The device budget set is in `perf/budgets.json` (`PERF_TARGET=device`).

Budgets: 120 ok, 0 violated, 0 skipped · steps failed: 0

Dropped iterations (no measurement; the benchmark's n is lower than its iterations): `RenderModeBenchmark.homeFromApp[gpu]` 1, `RenderModeBenchmark.homeFromApp[layer]` 1

## Steps

| Step | Status | Detail |
| --- | --- | --- |
| jvm-tests | ok | 260 tests |
| jmh | ok | 28 benchmarks, 0 over budget |
| build | ok | release 393186 B |
| device | ok | emulator emulator-5580 |
| instrumented | ok | 63 tests |
| macro-interaction | ok | 14 tests in 1225 s |
| macro-render | ok | 9 tests in 278 s |
| macro-startup | ok | 10 tests in 264 s |
| macro-lock | ok | 2 tests in 100 s |
| adb | ok | HOME hot am start: 19 21 11 11 13 13 22 11 11 23 20 ms |

## Startup (HOME intent, Macrobenchmark, median ms)

Time to display = the system's `launching: io.github.akonan.tachyon` slice (intent → first frame; what `am start -W` calls TotalTime). COLD = process killed behind Settings; WARM = activity recreated; HOT = HOME from Settings. In brackets: launcher view repaints during the start (max over iterations; each one is an e-ink update).

| Start | None | BaselineProfile | Full |
| --- | ---: | ---: | ---: |
| COLD | 115 (2) | 111 (2) | 111 (2) |
| WARM | 20.3 (1) | 20.7 (1) | 21.8 (1) |
| HOT | 16.5 (1) | 19.2 (1) | 18.6 (1) |

Cold-start breakdown (BaselineProfile, median ms):

| Section | ms |
| --- | ---: |
| bindApplication | 10.5 |
| onCreate (main) | 13.0 |
| init (io thread, parallel) | 9.56 |
|   fonts | 3.97 |
|   config load | 2.78 |
|   snapshot load | 0.29 |
| first frame (doFrame) | 40.8 |
|   launcher onDraw | 3.94 |

Cold start with a realistic config.json override (perf/fixtures/config.json, BaselineProfile): time to display 106 ms, config load 2.98 ms, init 10.8 ms, repaints max 2.00.

## Interactions (CompilationMode.Partial = Baseline Profile)

| Benchmark | Metric | median | min | max | n |
| --- | --- | ---: | ---: | ---: | ---: |
| argumentTyping | doFrameAvgAverageMs | 5.18 | 4.48 | 5.66 | 15.0 |
| argumentTyping | doFrameMaxMaxMs | 5.71 | 4.73 | 6.10 | 15.0 |
| argumentTyping | drawAvgAverageMs | 0.39 | 0.32 | 0.51 | 15.0 |
| argumentTyping | framesCount | 3.00 | 3.00 | 3.00 | 15.0 |
| argumentTyping | keyToDrawAvgAverageMs | 15.4 | 14.7 | 15.9 | 15.0 |
| argumentTyping | partialDrawsCount | 0.00 | 0.00 | 0.00 | 15.0 |
| argumentTyping | renderThreadCount | 0.00 | 0.00 | 0.00 | 15.0 |
| argumentTyping | renderThreadSumMs | 0.00 | 0.00 | 0.00 | 15.0 |
| argumentTyping | viewDrawsCount | 3.00 | 3.00 | 3.00 | 15.0 |
| homeOnHomeToSearch | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homeOnHomeToSearch | tachyon.imeShownFirstMs | 61.1 | 60.2 | 61.9 | 15.0 |
| homeOnHomeToSearch | tachyon.stateChangeFirstMs | 0.55 | 0.49 | 0.71 | 15.0 |
| homeOnHomeToSearch | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressAfterAutoLaunch | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressAfterAutoLaunch | homeLaunchingFirstMs | 18.5 | 16.8 | 19.4 | 15.0 |
| homePressAfterAutoLaunch | imeShownCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressAfterAutoLaunch | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromApp | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromApp | homeLaunchingFirstMs | 17.3 | 15.7 | 21.6 | 15.0 |
| homePressFromApp | homeResumeFirstMs | 15.8 | 14.4 | 19.6 | 15.0 |
| homePressFromApp | lockEarlyInitCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressFromApp | lockPublishCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressFromApp | lockRenderCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressFromApp | lockRequestCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressFromApp | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromSearch | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromSearch | homeResumeFirstMs | 13.6 | 12.5 | 15.1 | 15.0 |
| homePressFromSearch | tachyon.homeResetFirstMs | 1.33 | 0.85 | 1.80 | 15.0 |
| homePressFromSearch | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromSheet | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| homePressFromSheet | imeShownCount | 0.00 | 0.00 | 0.00 | 15.0 |
| homePressFromSheet | tachyon.homeResetFirstMs | 0.20 | 0.17 | 0.32 | 15.0 |
| homePressFromSheet | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| searchToLaunch | framesCount | 0.00 | 0.00 | 0.00 | 15.0 |
| searchToLaunch | tachyon.activateFirstMs | 2.67 | 2.29 | 3.86 | 15.0 |
| searchToLaunch | tachyon.launchFirstMs | 2.63 | 2.27 | 3.82 | 15.0 |
| searchToLaunch | targetLaunchingFirstMs | 6.26 | 4.86 | 7.24 | 15.0 |
| swipeToLaunch | framesCount | 0.00 | 0.00 | 0.00 | 15.0 |
| swipeToLaunch | tachyon.activateFirstMs | 2.45 | 2.26 | 42.4 | 15.0 |
| swipeToLaunch | tachyon.launchFirstMs | 2.38 | 2.24 | 42.3 | 15.0 |
| swipeToLaunch | targetLaunchingFirstMs | 33.7 | 29.7 | 471 | 15.0 |
| swipeUpToSearch | doFrameAvgAverageMs | 0.72 | 0.64 | 1.07 | 15.0 |
| swipeUpToSearch | doFrameMaxMaxMs | 2.91 | 2.60 | 4.09 | 15.0 |
| swipeUpToSearch | drawMaxMaxMs | 0.22 | 0.20 | 0.25 | 15.0 |
| swipeUpToSearch | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| swipeUpToSearch | tachyon.imeShownFirstMs | 66.0 | 65.6 | 66.9 | 15.0 |
| swipeUpToSearch | tachyon.stateChangeFirstMs | 0.72 | 0.61 | 0.91 | 15.0 |
| swipeUpToSearch | renderThreadCount | 0.00 | 0.00 | 0.00 | 15.0 |
| swipeUpToSearch | renderThreadSumMs | 0.00 | 0.00 | 0.00 | 15.0 |
| swipeUpToSearch | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| tapBarToSearch | doFrameAvgAverageMs | 0.91 | 0.80 | 1.18 | 15.0 |
| tapBarToSearch | doFrameMaxMaxMs | 2.95 | 2.64 | 4.26 | 15.0 |
| tapBarToSearch | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| tapBarToSearch | tachyon.imeShownFirstMs | 63.0 | 62.5 | 63.4 | 15.0 |
| tapBarToSearch | tachyon.stateChangeFirstMs | 0.80 | 0.67 | 0.91 | 15.0 |
| tapBarToSearch | renderThreadCount | 0.00 | 0.00 | 0.00 | 15.0 |
| tapBarToSearch | renderThreadSumMs | 0.00 | 0.00 | 0.00 | 15.0 |
| tapBarToSearch | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |
| tapPinToLaunch | framesCount | 0.00 | 0.00 | 0.00 | 15.0 |
| tapPinToLaunch | tachyon.activateFirstMs | 2.58 | 2.21 | 3.39 | 15.0 |
| tapPinToLaunch | tachyon.launchFirstMs | 2.45 | 2.18 | 3.27 | 15.0 |
| tapPinToLaunch | targetLaunchingFirstMs | 32.0 | 29.6 | 322 | 15.0 |
| tapRowToLaunch | framesCount | 0.00 | 0.00 | 0.00 | 15.0 |
| tapRowToLaunch | tachyon.activateFirstMs | 2.85 | 2.51 | 3.37 | 15.0 |
| tapRowToLaunch | tachyon.launchFirstMs | 2.80 | 2.48 | 3.32 | 15.0 |
| tapRowToLaunch | targetLaunchingFirstMs | 5.91 | 4.99 | 322 | 15.0 |
| typeObs | doFrameAvgAverageMs | 4.97 | 3.88 | 5.46 | 15.0 |
| typeObs | doFrameMaxMaxMs | 5.47 | 4.67 | 5.83 | 15.0 |
| typeObs | drawAvgAverageMs | 0.38 | 0.33 | 1.12 | 15.0 |
| typeObs | drawMaxMaxMs | 0.48 | 0.38 | 1.27 | 15.0 |
| typeObs | framesCount | 3.00 | 3.00 | 3.00 | 15.0 |
| typeObs | keyToDrawAvgAverageMs | 15.5 | 14.3 | 16.0 | 15.0 |
| typeObs | keyToDrawMaxMaxMs | 15.9 | 14.9 | 16.5 | 15.0 |
| typeObs | lockEarlyInitCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | lockPublishCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | lockRenderCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | lockRequestCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | partialDrawsCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | renderThreadCount | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | renderThreadSumMs | 0.00 | 0.00 | 0.00 | 15.0 |
| typeObs | searchAvgAverageMs | 0.10 | 0.09 | 0.38 | 15.0 |
| typeObs | searchCount | 3.00 | 3.00 | 3.00 | 15.0 |
| typeObs | searchMaxMaxMs | 0.12 | 0.11 | 0.90 | 15.0 |
| typeObs | viewDrawsCount | 3.00 | 3.00 | 3.00 | 15.0 |
| volumeKeySelect | doFrameAvgAverageMs | 4.10 | 2.49 | 5.33 | 15.0 |
| volumeKeySelect | doFrameMaxMaxMs | 4.10 | 2.49 | 5.33 | 15.0 |
| volumeKeySelect | framesCount | 1.00 | 1.00 | 1.00 | 15.0 |
| volumeKeySelect | partialDrawsCount | 0.00 | 0.00 | 0.00 | 15.0 |
| volumeKeySelect | renderThreadCount | 0.00 | 0.00 | 0.00 | 15.0 |
| volumeKeySelect | renderThreadSumMs | 0.00 | 0.00 | 0.00 | 15.0 |
| volumeKeySelect | viewDrawsCount | 1.00 | 1.00 | 1.00 | 15.0 |

## Frames per interaction (each frame is one e-ink panel update)

Instrumented (`FramesPerInteractionTest`, debug build, in-process counters): launcher-window frames per interaction (traversals in which a launcher view drew; IME and system windows not counted; median / max over repetitions, budget on the max) and the launcher view's damage as a share of the full view, for `eink.damage` **regions** (diff of what the last frame drew; the software window honours the dirty rectangle) and **full** (the default and the previous behaviour: the whole view on every change).

| Interaction | budget | frames regions (med/max) | damage regions | frames full (med/max) | damage full |
| --- | ---: | ---: | ---: | ---: | ---: |
| openSearch | <= 2 | 1 / 2 | 100.0% | 1 / 1 | 100.0% |
| keystroke | 1 | 1 / 1 | 37.0% | 1 / 1 | 100.0% |
| volumeSelect | 1 | 1 / 1 | 14.5% | 1 / 1 | 100.0% |
| argumentKeystroke | 1 | 1 / 1 | 16.6% | 1 / 1 | 100.0% |
| homeFromSearch | 1 | 1 / 1 | 100.0% | 1 / 1 | 100.0% |
| lockPublish |  | 0 / 0 | 0.0% | 0 / 0 | 0.0% |
| launch | 0 | 0 / 0 | 0.0% | 0 / 0 | 0.0% |

Macrobenchmark (`tachyon.frame` slices per measured interaction, release-like build, max over iterations; `partialDraws` = launcher draws with a partial dirty rectangle):

| Benchmark | frames max | frames median | view draws max | partial draws median |
| --- | ---: | ---: | ---: | ---: |
| argumentTyping | 3.00 | 3.00 | 3.00 | 0.00 |
| homeOnHomeToSearch | 1.00 | 1.00 | 1.00 | – |
| homePressAfterAutoLaunch | 1.00 | 1.00 | 1.00 | – |
| homePressFromApp | 1.00 | 1.00 | 1.00 | – |
| homePressFromSearch | 1.00 | 1.00 | 1.00 | – |
| homePressFromSheet | 1.00 | 1.00 | 1.00 | – |
| searchToLaunch | 0.00 | 0.00 | – | – |
| swipeToLaunch | 0.00 | 0.00 | – | – |
| swipeUpToSearch | 1.00 | 1.00 | 1.00 | – |
| tapBarToSearch | 1.00 | 1.00 | 1.00 | – |
| tapPinToLaunch | 0.00 | 0.00 | – | – |
| tapRowToLaunch | 0.00 | 0.00 | – | – |
| typeObs | 3.00 | 3.00 | 3.00 | 0.00 |
| volumeKeySelect | 1.00 | 1.00 | 1.00 | 0.00 |

## Renderer A/B (`home.renderer`, trace-only metrics, median ms)

window = software window (default), layer = hardware window + CPU layer, gpu = plain hardware. launching = system intent → first frame; keyToDraw ends when the launcher's onDraw returns (the RenderThread work of layer/gpu comes after it: renderThread is the sum for the 3 keystrokes).

| Metric | window | layer | gpu |
| --- | ---: | ---: | ---: |
| cold start: launching | 114 | 187 | 417 |
| cold start: first doFrame | 40.8 | 117 | 344 |
| HOME from app: launching | 17.5 | 17.0 | 18.2 |
| HOME from app: homeResume | 16.1 | 16.4 | 17.4 |
| typing: keyToDraw avg | 15.6 | 13.0 | 13.0 |
| typing: main-thread doFrame avg | 5.13 | 1.61 | 0.56 |
| typing: RenderThread sum (3 keys) | 0.00 | 11.6 | 12.1 |
| typing: view draws (3 keys) | 3.00 | 3.00 | 3.00 |

## Size, memory, adb timings, tests

| Metric | Value |
| --- | ---: |
| adb.homeAmStartHot.median | 13.0 |
| adb.javaHeapKb | 4,320 |
| adb.totalPssKb | 17,377 |
| apk.dexFiles | 2.00 |
| apk.hasBaselineProfile | 1.00 |
| apk.releaseBytes | 393,186 |
| damage.argumentKeystroke.full.pct | 100 |
| damage.argumentKeystroke.regions.pct | 16.6 |
| damage.homeFromSearch.full.pct | 100 |
| damage.homeFromSearch.regions.pct | 100 |
| damage.keystroke.full.pct | 100 |
| damage.keystroke.regions.pct | 37.0 |
| damage.launch.full.pct | 0.00 |
| damage.launch.regions.pct | 0.00 |
| damage.lockPublish.full.pct | 0.00 |
| damage.lockPublish.regions.pct | 0.00 |
| damage.openSearch.full.pct | 100 |
| damage.openSearch.regions.pct | 100 |
| damage.volumeSelect.full.pct | 100 |
| damage.volumeSelect.regions.pct | 14.5 |
| frames.argumentKeystroke.full.max | 1.00 |
| frames.argumentKeystroke.full.median | 1.00 |
| frames.argumentKeystroke.regions.max | 1.00 |
| frames.argumentKeystroke.regions.median | 1.00 |
| frames.homeFromSearch.full.max | 1.00 |
| frames.homeFromSearch.full.median | 1.00 |
| frames.homeFromSearch.regions.max | 1.00 |
| frames.homeFromSearch.regions.median | 1.00 |
| frames.keystroke.full.max | 1.00 |
| frames.keystroke.full.median | 1.00 |
| frames.keystroke.regions.max | 1.00 |
| frames.keystroke.regions.median | 1.00 |
| frames.launch.full.max | 0.00 |
| frames.launch.full.median | 0.00 |
| frames.launch.regions.max | 0.00 |
| frames.launch.regions.median | 0.00 |
| frames.lockPublish.full.max | 0.00 |
| frames.lockPublish.full.median | 0.00 |
| frames.lockPublish.regions.max | 0.00 |
| frames.lockPublish.regions.median | 0.00 |
| frames.openSearch.full.max | 1.00 |
| frames.openSearch.full.median | 1.00 |
| frames.openSearch.regions.max | 2.00 |
| frames.openSearch.regions.median | 1.00 |
| frames.volumeSelect.full.max | 1.00 |
| frames.volumeSelect.full.median | 1.00 |
| frames.volumeSelect.regions.max | 1.00 |
| frames.volumeSelect.regions.median | 1.00 |
| tests.instrumented.failed | 0.00 |
| tests.instrumented.total | 63.0 |
| tests.jvm.failed | 0.00 |
| tests.jvm.total | 260 |

## Core JMH (host JVM, µs/op; budgets enforced by scripts/bench-core.sh)

| Benchmark | Params | Score | Unit |
| --- | --- | ---: | --- |
| CalculatorBench.detectAndEvaluate | expr=2*(3+4) | 0.07 | us/op |
| CalculatorBench.detectAndEvaluate | expr=obsidian | 0.01 | us/op |
| CalculatorBench.detectAndEvaluate | expr=sqrt(16)+2^10/3-sin(pi/4)*ln(e^2) | 0.34 | us/op |
| CalculatorBench.evaluateAndFormat | expr=2*(3+4) | 0.11 | us/op |
| CalculatorBench.evaluateAndFormat | expr=obsidian | 0.06 | us/op |
| CalculatorBench.evaluateAndFormat | expr=sqrt(16)+2^10/3-sin(pi/4)*ln(e^2) | 0.50 | us/op |
| ConfigBench.jsonParseDefaultConfig |  | 8.15 | us/op |
| ConfigBench.loadDefaultConfig |  | 20.6 | us/op |
| ConfigBench.loadWithOverride |  | 41.8 | us/op |
| EngineBench.engineSearch |  | 0.29 | us/op |
| EngineBench.engineSearch | query=2*(3+4) | 0.28 | us/op |
| EngineBench.engineSearch | query=> refr | 0.13 | us/op |
| EngineBench.engineSearch | query=g cats | 0.08 | us/op |
| EngineBench.engineSearch | query=ob | 8.39 | us/op |
| IndexBuildBench.buildCatalogAndIndex |  | 523 | us/op |
| IndexBuildBench.buildIndex |  | 460 | us/op |
| LearnedBench.engineSearchLearned | query=o | 14.7 | us/op |
| LearnedBench.engineSearchLearned | query=ob | 8.39 | us/op |
| LearnedBench.engineSearchLearned | query=yt | 3.97 | us/op |
| QueryBench.keystrokeFullScan | query=note | 7.51 | us/op |
| QueryBench.keystrokeFullScan | query=o | 14.9 | us/op |
| QueryBench.keystrokeFullScan | query=ob | 9.68 | us/op |
| QueryBench.keystrokeFullScan | query=obsidian new | 1.32 | us/op |
| QueryBench.keystrokeFullScan | query=settings wifi | 2.87 | us/op |
| QueryBench.keystrokeFullScan | query=yt | 3.91 | us/op |
| QueryBench.keystrokeFullScan | query=zzz | 1.13 | us/op |
| TypingBench.typingFullScanPerKeystroke |  | 4.52 | us/op |
| TypingBench.typingIncrementalPerKeystroke |  | 1.68 | us/op |

## Budgets

| Metric | Value | Budget | Result |
| --- | ---: | ---: | --- |
| `ConfigOverrideStartupBenchmark.coldStartWithOverride.tachyon.configLoadFirstMs.median` | 2.98 | max 12.0 | ok |
| `ConfigOverrideStartupBenchmark.coldStartWithOverride.timeToDisplayFirstMs.median` | 106 | max 260 | ok |
| `ConfigOverrideStartupBenchmark.coldStartWithOverride.viewDrawsCount.maximum` | 2.00 | max 2.00 | ok |
| `InteractionBenchmark.argumentTyping.framesCount.maximum` | 3.00 | max 3.00 | ok |
| `InteractionBenchmark.argumentTyping.keyToDrawAvgAverageMs.median` | 15.4 | max 20.0 | ok |
| `InteractionBenchmark.homeOnHomeToSearch.framesCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.homeOnHomeToSearch.tachyon.imeShownFirstMs.median` | 61.1 | max 85.0 | ok |
| `InteractionBenchmark.homeOnHomeToSearch.tachyon.stateChangeFirstMs.median` | 0.55 | max 5.00 | ok |
| `InteractionBenchmark.homePressAfterAutoLaunch.droppedIterations` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressAfterAutoLaunch.framesCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.homePressAfterAutoLaunch.imeShownCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressAfterAutoLaunch.viewDrawsCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.homePressAfterAutoLaunch.viewDrawsCount.median` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.homePressFromApp.droppedIterations` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromApp.framesCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.homePressFromApp.homeLaunchingFirstMs.median` | 17.3 | max 27.0 | ok |
| `InteractionBenchmark.homePressFromApp.homeResumeFirstMs.median` | 15.8 | max 25.0 | ok |
| `InteractionBenchmark.homePressFromApp.lockPublishCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromApp.lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromApp.lockRequestCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromApp.viewDrawsCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.homePressFromApp.viewDrawsCount.median` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.homePressFromSearch.droppedIterations` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromSearch.tachyon.homeResetFirstMs.median` | 1.33 | max 4.00 | ok |
| `InteractionBenchmark.homePressFromSearch.viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.homePressFromSheet.droppedIterations` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromSheet.framesCount.maximum` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.homePressFromSheet.imeShownCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.homePressFromSheet.viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.searchToLaunch.framesCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.searchToLaunch.tachyon.activateFirstMs.median` | 2.67 | max 8.00 | ok |
| `InteractionBenchmark.searchToLaunch.targetLaunchingFirstMs.median` | 6.26 | max 150 | ok |
| `InteractionBenchmark.swipeToLaunch.framesCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.swipeToLaunch.tachyon.activateFirstMs.median` | 2.45 | max 8.00 | ok |
| `InteractionBenchmark.swipeToLaunch.targetLaunchingFirstMs.median` | 33.7 | max 300 | ok |
| `InteractionBenchmark.swipeUpToSearch.framesCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.swipeUpToSearch.tachyon.imeShownFirstMs.median` | 66.0 | max 92.0 | ok |
| `InteractionBenchmark.swipeUpToSearch.tachyon.stateChangeFirstMs.median` | 0.72 | max 5.00 | ok |
| `InteractionBenchmark.swipeUpToSearch.viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.tapBarToSearch.framesCount.maximum` | 1.00 | max 2.00 | ok |
| `InteractionBenchmark.tapBarToSearch.tachyon.imeShownFirstMs.median` | 63.0 | max 88.0 | ok |
| `InteractionBenchmark.tapBarToSearch.tachyon.stateChangeFirstMs.median` | 0.80 | max 5.00 | ok |
| `InteractionBenchmark.tapBarToSearch.viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `InteractionBenchmark.tapPinToLaunch.framesCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.tapPinToLaunch.tachyon.activateFirstMs.median` | 2.58 | max 8.00 | ok |
| `InteractionBenchmark.tapPinToLaunch.targetLaunchingFirstMs.median` | 32.0 | max 300 | ok |
| `InteractionBenchmark.tapRowToLaunch.framesCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.tapRowToLaunch.tachyon.activateFirstMs.median` | 2.85 | max 8.00 | ok |
| `InteractionBenchmark.tapRowToLaunch.targetLaunchingFirstMs.median` | 5.91 | max 150 | ok |
| `InteractionBenchmark.typeObs.doFrameAvgAverageMs.median` | 4.97 | max 10.0 | ok |
| `InteractionBenchmark.typeObs.framesCount.maximum` | 3.00 | max 3.00 | ok |
| `InteractionBenchmark.typeObs.keyToDrawAvgAverageMs.median` | 15.5 | max 20.0 | ok |
| `InteractionBenchmark.typeObs.keyToDrawMaxMaxMs.median` | 15.9 | max 34.0 | ok |
| `InteractionBenchmark.typeObs.lockPublishCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.typeObs.lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.typeObs.lockRequestCount.maximum` | 0.00 | max 0.00 | ok |
| `InteractionBenchmark.typeObs.searchAvgAverageMs.median` | 0.10 | max 1.50 | ok |
| `InteractionBenchmark.typeObs.searchCount.minimum` | 3.00 | min 3.00 | ok |
| `InteractionBenchmark.typeObs.searchMaxMaxMs.median` | 0.12 | max 3.00 | ok |
| `InteractionBenchmark.typeObs.viewDrawsCount.maximum` | 3.00 | max 3.00 | ok |
| `InteractionBenchmark.volumeKeySelect.framesCount.maximum` | 1.00 | max 1.00 | ok |
| `LockScreenBenchmark.publish.lockRenderCount.minimum` | 1.00 | min 1.00 | ok |
| `LockScreenBenchmark.publish.tachyon.lockEncodeFirstMs.median` | 24.0 | max 50.0 | ok |
| `LockScreenBenchmark.publish.tachyon.lockRenderFirstMs.median` | 8.01 | max 16.0 | ok |
| `LockScreenBenchmark.publish.tachyon.lockRequestFirstMs.median` | 0.01 | max 0.30 | ok |
| `LockScreenBenchmark.publish.viewDrawsCount.maximum` | 0.00 | max 0.00 | ok |
| `LockScreenBenchmark.skipUnchanged.lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `LockScreenBenchmark.skipUnchanged.viewDrawsCount.maximum` | 0.00 | max 0.00 | ok |
| `RenderModeBenchmark.coldStart[window].launchingFirstMs.median` | 114 | max 250 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].lockEarlyInitCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].lockPublishCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].lockRequestCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].tachyon.configLoadFirstMs.median` | 2.78 | max 8.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].tachyon.initFirstMs.median` | 9.56 | max 30.0 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].tachyon.lockArmFirstMs.median` | 0.01 | max 0.30 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].tachyon.onCreateFirstMs.median` | 13.0 | max 35.0 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].tachyon.snapshotLoadFirstMs.median` | 0.29 | max 3.00 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].timeToDisplayFirstMs.median` | 111 | max 250 | ok |
| `StartupBenchmark.startup[COLD_BaselineProfile].viewDrawsCount.median` | 2.00 | max 2.00 | ok |
| `StartupBenchmark.startup[COLD_Full].timeToDisplayFirstMs.median` | 111 | max 250 | ok |
| `StartupBenchmark.startup[COLD_None].timeToDisplayFirstMs.median` | 115 | max 320 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].lockEarlyInitCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].lockPublishCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].lockRequestCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].timeToDisplayFirstMs.median` | 19.2 | max 60.0 | ok |
| `StartupBenchmark.startup[HOT_BaselineProfile].viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `StartupBenchmark.startup[HOT_None].timeToDisplayFirstMs.median` | 16.5 | max 80.0 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].lockEarlyInitCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].lockPublishCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].lockRenderCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].lockRequestCount.maximum` | 0.00 | max 0.00 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].timeToDisplayFirstMs.median` | 20.7 | max 100 | ok |
| `StartupBenchmark.startup[WARM_BaselineProfile].viewDrawsCount.maximum` | 1.00 | max 1.00 | ok |
| `adb.homeAmStartHot.median` | 13.0 | max 25.0 | ok |
| `adb.javaHeapKb` | 4,320 | max 12,288 | ok |
| `apk.hasBaselineProfile` | 1.00 | min 1.00 | ok |
| `apk.releaseBytes` | 393,186 | max 1,572,864 | ok |
| `damage.argumentKeystroke.regions.pct` | 16.6 | max 30.0 | ok |
| `damage.keystroke.regions.pct` | 37.0 | max 60.0 | ok |
| `damage.volumeSelect.regions.pct` | 14.5 | max 25.0 | ok |
| `frames.argumentKeystroke.full.max` | 1.00 | max 1.00 | ok |
| `frames.argumentKeystroke.regions.max` | 1.00 | max 1.00 | ok |
| `frames.homeFromSearch.full.max` | 1.00 | max 1.00 | ok |
| `frames.homeFromSearch.regions.max` | 1.00 | max 1.00 | ok |
| `frames.keystroke.full.max` | 1.00 | max 1.00 | ok |
| `frames.keystroke.regions.max` | 1.00 | max 1.00 | ok |
| `frames.launch.full.max` | 0.00 | max 0.00 | ok |
| `frames.launch.regions.max` | 0.00 | max 0.00 | ok |
| `frames.lockPublish.full.max` | 0.00 | max 0.00 | ok |
| `frames.lockPublish.regions.max` | 0.00 | max 0.00 | ok |
| `frames.openSearch.full.max` | 1.00 | max 2.00 | ok |
| `frames.openSearch.regions.max` | 2.00 | max 2.00 | ok |
| `frames.volumeSelect.full.max` | 1.00 | max 1.00 | ok |
| `frames.volumeSelect.regions.max` | 1.00 | max 1.00 | ok |
| `tests.instrumented.failed` | 0.00 | max 0.00 | ok |
| `tests.instrumented.total` | 63.0 | min 58.0 | ok |
| `tests.jvm.failed` | 0.00 | max 0.00 | ok |
| `tests.jvm.total` | 260 | min 200 | ok |

## In-app recorder (`> perf` / `dumpsys activity`), after the benchmarks

```
    Tachyon perf
      Startup (process → first draw): last 89 ms · p50 89 ms · max 89 ms (n=1)
        recent: 89 ms
      onCreate → first draw: last 72 ms · p50 72 ms · max 72 ms (n=1)
      HOME resume → frame: last 17 ms · p50 10 ms · max 20 ms (n=11)
        recent: 17 ms 20 ms 8.1 ms 8.1 ms 18 ms 10 ms
      Query (search + rows): last 472 µs · p50 472 µs · max 472 µs (n=1)
      Launch (activate → startActivity): no samples
      Key → draw: no samples
      Keyboard request → shown: no samples
      Finger down → keyboard shown: no samples
      Init off main: 17 ms
      App list query: 20 ms
      Index build: n/a
      Frames: 13 (24 traversals) · view draws 13 (0 partial) · damage 100% of full · invalidates full 8 / partial 0 / skipped 0 · taps swallowed 0
      lockPending unlock=true screenOn=false posted=true
      renderer config=window hwWindow=false vri=sw layer=none finishing=false
      panel config=auto lcd=true instantIme=true wallpaperFlag=false transitionScale=0.0 jumpCut=false assistant=false fmt=-1
    Tachyon layout
      state home home
      pin 0 412 569 YouTube
      pin 1 412 685 T3 Code
      pin 2 412 801 1Password
      pin 3 412 917 Moshi
      pin 4 412 1033 Obsidian
      pin 5 412 1149 Tailscale
      pin 6 412 1265 Wispr Flow
      bar 0 412 1439 Search apps and commands
dexopt status=speed-profile
```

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

### Lock-screen dashboard, WI-1 to WI-6 and WI-8 (2026-11-15, `docs/lockscreen-dashboard-plan.md`)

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
- **Main thread before the first frame**: `bindApplication` ≈ 13 ms and `tachyon.onCreate`
  ≈ 15 ms, most of it waiting for the io thread (fonts ≈ 4 ms, config ≈ 3 ms).
- **No device numbers yet.** All of this is the workstation CPU through a software GPU; the
  renderer default in particular must be confirmed on the Palma with
  `PERF_TARGET=device ANDROID_SERIAL=<palma serial> scripts/perf.sh` (owner-run).

