# Launcher benchmark: session renderer-starts

- Device: sdk_gphone64_x86_64 API 36 `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`
- AVD: palma-api36, 4 cores, 3072 MB, GPU `swiftshader_indirect`, uptime at start 0.7 min
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 1.99, at end 2.69
- Harness revision `56acbb318aee1a91`, app set v5 (158 apps), plan {"anims": [0, 1], "metrics": ["cold", "warm", "hot"], "n": {"cold": 30, "hot": 30, "warm": 30}, "per_block": {"cold": 6, "hot": 6, "warm": 6}, "rounds": 5}
- All 1800 result rows from session `renderer-starts` (one boot `cba59515`, one harness revision)
- Host load1 on result rows: median 2.4, p90 3.6, max 12.4; 20 of 1800 rows above 10 (see the sensitivity table)
- Diagnostics: atrace `am wm gfx view input` -b 8192 KB; host regime H
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `dev.tachyon.launcher` | 0.1.0 | `e8114c1d9774d1dc` | self-attested (C=US, O=Android, CN=Android Debug) | 625 | speed-profile |
| tachyon-gpu | `dev.tachyon.launcher` | 0.1.0 | `e8114c1d9774d1dc` | self-attested (C=US, O=Android, CN=Android Debug) | 625 | speed-profile |
| tachyon-layer | `dev.tachyon.launcher` | 0.1.0 | `e8114c1d9774d1dc` | self-attested (C=US, O=Android, CN=Android Debug) | 625 | speed-profile |
| olauncher | `app.olauncher` | v6.10.27 | `27d0291028706525` | matches published | 2169 | speed-profile |
| minimalsf | `io.github.dhiraj_j_s.minimalsf` | 1.3.2 | `a42a812424d6364b` | matches published | 1494 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **72** [71-76] (IQR 6.8, p90 85.2, n=30) | **68** [65.5-72] (IQR 8, p90 75, n=30) |
| tachyon-gpu | **368.5** [362.5-370.5] (IQR 9, p90 379.4, n=30) | **386.5** [382-391] (IQR 16.5, p90 403.2, n=30) |
| tachyon-layer | **140** [138-141.5] (IQR 5, p90 147.3, n=30) | **145.5** [142.5-148] (IQR 7.8, p90 152.1, n=30) |
| olauncher | **153.5** [152-164] (IQR 13.8, p90 170.2, n=30) | **160** [155-162.5] (IQR 13, p90 171.1, n=30) |
| minimalsf | **243** [236-245.5] (IQR 14.5, p90 255.1, n=30) | **254.5** [251-259.5] (IQR 11.5, p90 272.2, n=30) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **73.5** [72-76.5] (IQR 6.5, p90 86.3, n=30) | **69.5** [66.5-73] (IQR 8, p90 76, n=30) |
| tachyon-gpu | **369** [364-371.5] (IQR 9.5, p90 380.3, n=30) | **387.5** [383-393] (IQR 17.8, p90 405.5, n=30) |
| tachyon-layer | **141** [139-142.5] (IQR 5.5, p90 148.3, n=30) | **147** [144-150] (IQR 8.5, p90 153, n=30) |
| olauncher | **155** [153.5-165] (IQR 14.5, p90 171.2, n=30) | **161** [156-164] (IQR 13.5, p90 173.1, n=30) |
| minimalsf | **243.5** [238-246] (IQR 14.5, p90 256, n=30) | **256.5** [253.5-260.5] (IQR 10.8, p90 276.1, n=30) |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **27** [26-28] (IQR 2, p90 29, n=30) | **27** [26-27.5] (IQR 2, p90 29, n=30) |
| tachyon-gpu | **26** [25-27] (IQR 2.8, p90 28.1, n=30) | **27** [26-28] (IQR 4, p90 30, n=30) |
| tachyon-layer | **27.5** [27-29] (IQR 2.8, p90 31, n=30) | **28** [27-29] (IQR 2, p90 29.1, n=30) |
| olauncher | **24.5** [24-25] (IQR 3, p90 26, n=30) | **23** [22-24] (IQR 2.8, p90 25, n=30) |
| minimalsf | **22** [18-24] (IQR 8, p90 26, n=30) | **24** [23-25.5] (IQR 4, p90 27, n=30) |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **30** [30-31] (IQR 2, p90 32, n=30) | **30** [30-31] (IQR 3.8, p90 33, n=30) |
| tachyon-gpu | **30** [29-31] (IQR 2.8, p90 32.1, n=30) | **30.5** [30-31.5] (IQR 3, p90 33, n=30) |
| tachyon-layer | **31.5** [31-32.5] (IQR 2.8, p90 34.1, n=30) | **32** [31-32.5] (IQR 3, p90 33, n=30) |
| olauncher | **29** [27.5-29] (IQR 3, p90 30, n=30) | **27** [26-28] (IQR 3.8, p90 30, n=30) |
| minimalsf | **25** [24.5-27.5] (IQR 6.8, p90 29.1, n=30) | **28** [26.5-29] (IQR 4.5, p90 30.1, n=30) |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **17** [16-17.5] (IQR 3.8, p90 23.2, n=30) | **17** [16-18.5] (IQR 3, p90 20, n=30) |
| tachyon-gpu | **18** [16.5-18.5] (IQR 3, p90 21, n=30) | **18.5** [17-20] (IQR 4.5, p90 25.1, n=30) |
| tachyon-layer | **19** [17.5-20] (IQR 3, p90 21.2, n=30) | **18** [16.5-19.5] (IQR 4, p90 20.1, n=30) |
| olauncher | **16** [15-16.5] (IQR 2, p90 20, n=30) | **15.5** [15-16] (IQR 2, p90 17, n=30) |
| minimalsf | **17** [16-17] (IQR 1.8, p90 20.1, n=30) | **15** [14-16.5] (IQR 4, p90 18.1, n=30) |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **20** [19-21] (IQR 3.8, p90 26.2, n=30) | **20** [19-22] (IQR 3.8, p90 24, n=30) |
| tachyon-gpu | **21.5** [20.5-22.5] (IQR 3, p90 24.2, n=30) | **22.5** [21-24] (IQR 4.8, p90 29, n=30) |
| tachyon-layer | **23** [21.5-24] (IQR 3, p90 26, n=30) | **22** [20-23] (IQR 5, p90 24.1, n=30) |
| olauncher | **19** [19-20] (IQR 3, p90 24, n=30) | **19** [19-20] (IQR 2, p90 20, n=30) |
| minimalsf | **20** [19-21] (IQR 2.8, p90 23.2, n=30) | **19** [17.5-20] (IQR 3, p90 22.1, n=30) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +296.5 [+289.5, +299.0] worse | +318.5 [+312.0, +324.0] worse |
| tachyon-layer | +68.0 [+64.0, +70.0] worse | +77.5 [+72.5, +82.0] worse |
| olauncher | +81.5 [+77.5, +92.0] worse | +92.0 [+85.5, +95.5] worse |
| minimalsf | +171.0 [+163.5, +173.5] worse | +186.5 [+180.5, +192.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -1.0 [-2.0, +1.0] same | +0.0 [-1.0, +1.5] same |
| tachyon-layer | +0.5 [-1.0, +2.5] same | +1.0 [+0.0, +2.5] same |
| olauncher | -2.5 [-4.0, -1.0] better | -4.0 [-5.0, -2.0] better |
| minimalsf | -5.0 [-9.5, -2.5] better | -3.0 [-4.0, -1.0] better |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +1.0 [-0.5, +2.5] same | +1.5 [-0.5, +3.5] same |
| tachyon-layer | +2.0 [+0.5, +4.0] worse | +1.0 [-1.0, +3.0] same |
| olauncher | -1.0 [-2.0, +0.5] same | -1.5 [-3.0, +0.0] same |
| minimalsf | +0.0 [-1.0, +1.0] same | -2.0 [-3.5, +0.0] same |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +294.0 (+288.5..+299.5; slower in 5/5) consistent slower | +322.0 (+309.5..+323.0; slower in 5/5) consistent slower |
| tachyon-layer | +67.0 (+59.5..+72.0; slower in 5/5) consistent slower | +76.5 (+73.0..+82.5; slower in 5/5) consistent slower |
| olauncher | +81.0 (+79.5..+88.0; slower in 5/5) consistent slower | +93.0 (+85.0..+96.0; slower in 5/5) consistent slower |
| minimalsf | +164.5 (+158.0..+175.5; slower in 5/5) consistent slower | +186.5 (+183.0..+190.5; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -2.0 (-2.5..+0.5; slower in 2/5) mixed | +1.0 (-1.5..+2.0; slower in 3/5) mixed |
| tachyon-layer | +1.0 (-1.5..+2.5; slower in 4/5) mixed | +1.0 (+0.5..+1.5; slower in 5/5) consistent slower |
| olauncher | -2.5 (-3.0..-0.5; slower in 0/5) consistent faster | -3.5 (-4.0..-3.5; slower in 0/5) consistent faster |
| minimalsf | -5.5 (-10.5..-4.0; slower in 0/5) consistent faster | -2.0 (-4.5..-1.5; slower in 0/5) consistent faster |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +1.0 (+0.0..+3.0; slower in 4/5) mixed | +1.0 (+1.0..+4.0; slower in 5/5) consistent slower |
| tachyon-layer | +2.0 (+1.0..+3.5; slower in 5/5) consistent slower | +1.0 (-0.5..+2.0; slower in 4/5) mixed |
| olauncher | -0.5 (-1.5..+0.5; slower in 1/5) mixed | -1.5 (-4.0..-1.0; slower in 0/5) consistent faster |
| minimalsf | +1.0 (-2.5..+1.5; slower in 3/5) mixed | -2.5 (-4.0..+0.5; slower in 1/5) mixed |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | tachyon | 72 (30) | 72 (26) | +0.0 |
| `hot_start_total_ms` | 1 | olauncher | 15.5 (30) | 15.5 (28) | +0.0 |
| `warm_start_total_ms` | 0 | tachyon | 27 (30) | 27 (28) | +0.0 |
| `warm_start_total_ms` | 1 | olauncher | 23 (30) | 23 (28) | +0.0 |

## Failed, invalid and outlier runs (kept in the raw data)

- minimalsf `cold_start_total_ms` anim 1: outliers (Tukey) 281, 285
- minimalsf `cold_start_wait_ms` anim 1: outliers (Tukey) 282, 286
- minimalsf `hot_start_total_ms` anim 0: outliers (Tukey) 20, 11, 11, 10, 25, 21, 24
- minimalsf `hot_start_total_ms` anim 1: outliers (Tukey) 24
- minimalsf `hot_start_wait_ms` anim 0: outliers (Tukey) 14, 14, 29, 29
- minimalsf `hot_start_wait_ms` anim 1: outliers (Tukey) 27
- minimalsf `warm_start_total_ms` anim 1: outliers (Tukey) 15
- olauncher `cold_start_total_ms` anim 0: outliers (Tukey) 195
- olauncher `cold_start_wait_ms` anim 0: outliers (Tukey) 196
- olauncher `hot_start_total_ms` anim 0: outliers (Tukey) 26, 22
- olauncher `hot_start_total_ms` anim 1: outliers (Tukey) 21, 26
- olauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 30
- olauncher `hot_start_wait_ms` anim 1: outliers (Tukey) 24, 30
- olauncher `warm_start_total_ms` anim 0: outliers (Tukey) 18
- olauncher `warm_start_total_ms` anim 1: outliers (Tukey) 794
- olauncher `warm_start_wait_ms` anim 0: outliers (Tukey) 21
- olauncher `warm_start_wait_ms` anim 1: outliers (Tukey) 854
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 87, 671, 91
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 89, 675, 93
- tachyon `hot_start_total_ms` anim 0: outliers (Tukey) 25, 33, 392
- tachyon `hot_start_total_ms` anim 1: outliers (Tukey) 10
- tachyon `hot_start_wait_ms` anim 0: outliers (Tukey) 28, 36, 776
- tachyon `warm_start_total_ms` anim 0: outliers (Tukey) 22
- tachyon `warm_start_total_ms` anim 1: outliers (Tukey) 22, 15, 18
- tachyon `warm_start_wait_ms` anim 0: outliers (Tukey) 35
- tachyon `warm_start_wait_ms` anim 1: outliers (Tukey) 18, 20
- tachyon-gpu `cold_start_total_ms` anim 0: outliers (Tukey) 346, 387, 398
- tachyon-gpu `cold_start_wait_ms` anim 0: outliers (Tukey) 347, 390, 399
- tachyon-gpu `hot_start_total_ms` anim 0: outliers (Tukey) 25, 11, 24
- tachyon-gpu `hot_start_total_ms` anim 1: outliers (Tukey) 34, 28
- tachyon-gpu `hot_start_wait_ms` anim 0: outliers (Tukey) 28, 15, 28
- tachyon-gpu `hot_start_wait_ms` anim 1: outliers (Tukey) 37
- tachyon-gpu `warm_start_total_ms` anim 0: outliers (Tukey) 20, 19
- tachyon-gpu `warm_start_total_ms` anim 1: outliers (Tukey) 18
- tachyon-gpu `warm_start_wait_ms` anim 0: outliers (Tukey) 24, 22
- tachyon-gpu `warm_start_wait_ms` anim 1: outliers (Tukey) 21, 24
- tachyon-layer `cold_start_total_ms` anim 0: outliers (Tukey) 153, 150, 153
- tachyon-layer `cold_start_total_ms` anim 1: outliers (Tukey) 161
- tachyon-layer `cold_start_wait_ms` anim 0: outliers (Tukey) 154, 154
- tachyon-layer `hot_start_total_ms` anim 0: outliers (Tukey) 26, 27, 12
- tachyon-layer `hot_start_wait_ms` anim 0: outliers (Tukey) 30, 30, 16
- tachyon-layer `warm_start_total_ms` anim 0: outliers (Tukey) 21
- tachyon-layer `warm_start_total_ms` anim 1: outliers (Tukey) 22, 23
- tachyon-layer `warm_start_wait_ms` anim 0: outliers (Tukey) 25
- tachyon-layer `warm_start_wait_ms` anim 1: outliers (Tukey) 25
