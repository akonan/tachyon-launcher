# Launcher benchmark: session pie-boox-1

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 100%, uptime at start 1417.7 min; e-ink note: refresh mode Balanced (Control Center); Tachyon per-app optimisation: custom (owner-set, details not recorded); other launchers: Boox defaults; host load gates disabled (real device); Tachyon 0.2.2 release APK; Pie re-measure after the onboarding fix (uiautomator dump checked, home activity verified after onboarding, every start row records the shown activity); stub apps pre-installed before the session. Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 2.19, at end 2.35
- Harness revision `ff8d5fac52475156`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold", "warm", "hot", "home"], "n": {"cold": 15, "home": 15, "hot": 15, "warm": 15}, "per_block": {"cold": 3, "home": 3, "hot": 3, "warm": 3}, "rounds": 5}
- All 260 result rows from session `pie-boox-1` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.7, p90 3.2, max 3.6; 0 of 260 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: pie 70.7 (p90 87.2), tachyon 72.9 (p90 82.2)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (1000) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | pie | **70.7** [63.2-75.6] | leader | - | 87.2 | 15 | 0 | 0 | 70.7 (15) |
|  | tachyon | **72.9** [64.5-73.7] | +2.2 [-4.8, +10.1] | 7.4 | 82.2 | 15 | 0 | 0 | 72.9 (15) |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | pie | **105.8** [101.1-116.5] | leader | - | 130.9 | 15 | 0 | 0 | 105.8 (15) |
|  | tachyon | **110.9** [104.8-119.6] | +5.1 [-7.9, +20.7] | 14.3 | 127.5 | 15 | 0 | 0 | 110.9 (15) |


## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)

Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and VmRSS, host MemAvailable. `slow` = first frame > 40 ms. Window format from `dumpsys window`.


| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) | PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | tachyon | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | OPAQUE | - |
| 0 | pie | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.2 | `bbbf1048cd4df013` | self-attested (CN=Tachyon Launcher) | 676 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **72.9** [64.5-73.7] (IQR 9.1, p90 82.2, n=15) |
| pie | **70.7** [63.2-75.6] (IQR 12.1, p90 87.2, n=15) |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **110.9** [104.8-119.6] (IQR 16.2, p90 127.5, n=15) |
| pie | **105.8** [101.1-116.5] (IQR 15.9, p90 130.9, n=15) |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **229** [226-238] (IQR 13, p90 243, n=15) |
| pie | **293** [284-304] (IQR 14, p90 314.6, n=15) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **268** [256-274] (IQR 16.5, p90 284.8, n=15) |
| pie | **337** [320-344] (IQR 29, p90 358.6, n=15) |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **85** [80-89] (IQR 10, p90 92.4, n=15) |
| pie | **82** [77-84] (IQR 7.5, p90 87.6, n=15) |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **110** [101-117] (IQR 15, p90 127, n=15) |
| pie | **103** [95-110] (IQR 12.5, p90 112.6, n=15) |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **46** [39-54] (IQR 16, p90 58, n=15) |
| pie | **50** [43-54] (IQR 10, p90 66, n=15) |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **77** [66-83] (IQR 18.5, p90 86.8, n=15) |
| pie | **73** [67-80] (IQR 14, p90 89, n=15) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | -2.2 [-9.9, +6.7] same |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | -5.1 [-18.1, +9.6] same |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | +64.0 [+52.0, +70.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | -3.0 [-9.0, +3.0] same |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | +4.0 [-7.0, +12.0] same |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | +3.2 (-13.2..+5.2; slower in 3/5) mixed |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | -7.1 (-22.3..+7.9; slower in 2/5) mixed |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | +57.0 (+52.0..+70.0; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | -3.0 (-9.0..+3.0; slower in 1/5) mixed |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| pie | +2.0 (-2.0..+13.0; slower in 3/5) mixed |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| (no headline cell had rows above load 10) | | | | | |

## Failed, invalid and outlier runs (kept in the raw data)

- pie `cold_start_total_ms` anim 0: outliers (Tukey) 323
- pie `home_first_frame_ms` anim 0: outliers (Tukey) 95.2
- pie `hot_start_total_ms` anim 0: outliers (Tukey) 73, 70
- pie `warm_start_wait_ms` anim 0: outliers (Tukey) 138
- tachyon `home_first_frame_ms` anim 0: outliers (Tukey) 98.3
