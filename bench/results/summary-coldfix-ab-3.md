# Launcher benchmark: session coldfix-ab-3

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 92%, uptime at start 316.6 min; e-ink note: refresh=Balanced (Control Center); Tachyon per-app optimisation: custom (owner-set, details not recorded); lab builds and other launchers: Boox defaults; host load gates disabled (real device); cold-start before/after of lab builds; Play Protect upload dialogs during installs answered "Do not send". Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 2.91, at end 2.33
- Harness revision `989186d3d7073e17`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold"], "n": {"cold": 15}, "per_block": {"cold": 3}, "rounds": 5}
- All 180 result rows from session `coldfix-ab-3` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.4, p90 2.7, max 3.3; 0 of 180 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.1 | `02596b5c7d3e30ce` | self-attested (CN=Tachyon Launcher) | 699 | speed-profile |
| tachyon-laba | `io.github.akonan.tachyon.laba` | 0.2.1 | `676070ba49191304` | self-attested (C=US, O=Android, CN=Android Debug) | 697 | speed-profile |
| tachyon-labb | `io.github.akonan.tachyon.labb` | 0.2.1 | `11c8b1d5e3b1ea33` | self-attested (C=US, O=Android, CN=Android Debug) | 694 | speed-profile |
| tachyon-labc | `io.github.akonan.tachyon.labc` | 0.2.1 | `5b882803dcf44591` | self-attested (C=US, O=Android, CN=Android Debug) | 694 | speed-profile |
| tachyon-labd | `io.github.akonan.tachyon.labd` | 0.2.1 | `a1ee0bc6ce6b0211` | self-attested (C=US, O=Android, CN=Android Debug) | 675 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **296** [291-326] (IQR 24.5, p90 340.2, n=15) |
| tachyon-laba | **296** [292-301] (IQR 9.5, p90 307, n=15) |
| tachyon-labb | **290** [285-294] (IQR 8, p90 307.6, n=15) |
| tachyon-labc | **233** [225-236] (IQR 10, p90 249.8, n=15) |
| tachyon-labd | **233** [230-241] (IQR 11, p90 248, n=15) |
| pie | **379** [362-391] (IQR 29.5, p90 439, n=15) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **300** [292-331] (IQR 33.5, p90 352, n=15) |
| tachyon-laba | **302** [298-303] (IQR 7.5, p90 314.8, n=15) |
| tachyon-labb | **294** [288-308] (IQR 15.5, p90 313.2, n=15) |
| tachyon-labc | **271** [267-284] (IQR 15.5, p90 298.8, n=15) |
| tachyon-labd | **268** [260-275] (IQR 20.5, p90 296.6, n=15) |
| pie | **425** [407-435] (IQR 33.5, p90 478.4, n=15) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| tachyon-laba | +0.0 [-19.0, +6.0] same |
| tachyon-labb | -6.0 [-32.0, -1.0] better |
| tachyon-labc | -63.0 [-90.0, -58.0] better |
| tachyon-labd | -63.0 [-85.0, -56.0] better |
| pie | +83.0 [+54.0, +96.0] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| tachyon-laba | -5.0 (-26.0..+7.0; slower in 1/5) mixed |
| tachyon-labb | -11.0 (-35.0..-1.0; slower in 0/5) consistent faster |
| tachyon-labc | -70.0 (-100.0..-58.0; slower in 0/5) consistent faster |
| tachyon-labd | -69.0 (-93.0..-58.0; slower in 0/5) consistent faster |
| pie | +67.0 (+58.0..+90.0; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| (no headline cell had rows above load 10) | | | | | |

## Failed, invalid and outlier runs (kept in the raw data)

- pie `cold_start_total_ms` anim 0: outliers (Tukey) 451, 475
- pie `cold_start_wait_ms` anim 0: outliers (Tukey) 502, 494
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 371
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 405
- tachyon-laba `cold_start_total_ms` anim 0: outliers (Tukey) 324
- tachyon-laba `cold_start_wait_ms` anim 0: outliers (Tukey) 330, 318
- tachyon-labb `cold_start_total_ms` anim 0: outliers (Tukey) 262, 322, 310, 263
- tachyon-labb `cold_start_wait_ms` anim 0: outliers (Tukey) 264
- tachyon-labc `cold_start_total_ms` anim 0: outliers (Tukey) 257, 253
- tachyon-labc `cold_start_wait_ms` anim 0: outliers (Tukey) 306, 320, 243
- tachyon-labd `cold_start_total_ms` anim 0: outliers (Tukey) 310
- tachyon-labd `cold_start_wait_ms` anim 0: outliers (Tukey) 339
