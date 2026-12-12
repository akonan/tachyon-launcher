# Launcher benchmark: session rel022-before-3

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 100%, uptime at start 1327.3 min; e-ink note: refresh=Balanced (Control Center); Tachyon per-app optimisation: custom (owner-set, details not recorded); host load gates disabled (real device); 0.2.1 baseline before installing 0.2.2. Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 8.81, at end 9.85
- Harness revision `989186d3d7073e17`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold"], "n": {"cold": 15}, "per_block": {"cold": 3}, "rounds": 5}
- All 30 result rows from session `rel022-before-3` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 10.0, p90 10.4, max 10.5; 12 of 30 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.1 | `02596b5c7d3e30ce` | self-attested (CN=Tachyon Launcher) | 699 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **293** [290-303] (IQR 12.5, p90 310.2, n=15) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **301** [297-306] (IQR 10.5, p90 313.8, n=15) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | tachyon | 293 (15) | 300 (9) | +7.0 |

## Failed, invalid and outlier runs (kept in the raw data)

- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 325
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 331, 278
