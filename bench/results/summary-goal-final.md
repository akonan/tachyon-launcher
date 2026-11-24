# Launcher benchmark: session goal-final

- Device: sdk_gphone64_x86_64 API 36 `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`
- AVD: palma-api36, 4 cores, 3072 MB, GPU `swiftshader_indirect`, uptime at start 0.6 min
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 2.94, at end 3.01
- Harness revision `c1c93550670a2fce`, app set v5 (158 apps), plan {"anims": [0, 1], "metrics": ["cold", "warm", "hot", "home"], "n": {"cold": 30, "home": 30, "hot": 30, "warm": 30}, "per_block": {"cold": 6, "home": 6, "hot": 6, "warm": 6}, "rounds": 5}
- All 2000 result rows from session `goal-final` (one boot `3f54bf62`, one harness revision)
- Host load1 on result rows: median 2.7, p90 4.2, max 19.1; 58 of 2000 rows above 10 (see the sensitivity table)
- Diagnostics: atrace `am wm gfx view input` -b 8192 KB; host regime H
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: tachyon-jumpcut 17.0 (p90 25.0); **B**: minimalsf 20.4 (p90 26.7), olauncher 20.9 (p90 26.0), tachyon 21.4 (p90 28.5)
- anim 1x: **A**: tachyon-jumpcut 16.8 (p90 24.3), tachyon 19.6 (p90 27.9), olauncher 20.4 (p90 25.6); **B**: minimalsf 21.1 (p90 27.8)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (4) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon-jumpcut | **17.0** [13.9-18.9] | leader | - | 25.0 | 30 | 0 | 0 | 17.0 (30) |
| B | minimalsf | **20.4** [17.6-24.0] | leader | - | 26.7 | 30 | 0 | 1 | 20.8 (29) |
|  | olauncher | **20.9** [16.1-23.6] | +0.5 [-3.1, +5.1] | 4.1 | 26.0 | 30 | 0 | 0 | 20.9 (30) |
|  | tachyon | **21.4** [18.4-24.9] | +1.0 [-3.4, +5.4] | 4.4 | 28.5 | 30 | 0 | 0 | 21.4 (30) |

**`home_first_frame_ms`, anim 1x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon-jumpcut | **16.8** [16.2-21.0] | leader | - | 24.3 | 30 | 0 | 0 | 16.8 (30) |
|  | tachyon | **19.6** [16.3-24.9] | +2.8 [-1.8, +4.2] | 3.0 | 27.9 | 30 | 0 | 0 | 19.6 (30) |
|  | olauncher | **20.4** [18.7-21.8] | +3.6 [-2.0, +5.4] | 3.7 | 25.6 | 30 | 0 | 0 | 20.4 (30) |
| B | minimalsf | **21.1** [17.4-22.6] | leader | - | 27.8 | 30 | 0 | 6 | 21.6 (24) |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon-jumpcut | **28.3** [25.9-30.6] | leader | - | 36.4 | 30 | 0 | 0 | 28.3 (30) |
|  | tachyon | **32.3** [29.1-36.4] | +4.0 [-0.1, +9.8] | 5.0 | 39.8 | 30 | 0 | 0 | 32.3 (30) |
| B | minimalsf | **31.8** [29.1-35.8] | leader | - | 38.4 | 30 | 0 | 1 | 32.9 (29) |
|  | olauncher | **32.0** [28.5-35.5] | +0.2 [-4.5, +5.3] | 4.9 | 37.2 | 30 | 0 | 0 | 32.0 (30) |

**`home_settled_ms`, anim 1x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon-jumpcut | **19.9** [19.3-23.9] | leader | - | 27.1 | 30 | 0 | 0 | 19.9 (30) |
| B | tachyon | **263.6** [260.4-268.0] | leader | - | 272.6 | 30 | 0 | 0 | 263.6 (30) |
|  | olauncher | **264.2** [262.6-266.6] | +0.7 [-1.2, +2.8] | 2.0 | 270.3 | 30 | 0 | 0 | 264.2 (30) |
| C | minimalsf | **531.1** [528.3-533.5] | leader | - | 537.6 | 30 | 0 | 6 | 531.4 (24) |


## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)

Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and VmRSS, host MemAvailable. `slow` = first frame > 40 ms. Window format from `dumpsys window`.

- Host regime H check (before round 1): passed; idle window {'load1_max_in_window': 1.96, 'load_max': 2.0, 'need_s': 300, 'passed': True, 'samples': 31, 'waited_s': 730}

| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) | PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | tachyon | 30 | 0 / 7.2 / 208 | - vs 0 (0) | 0.0 (- vs 0.0) | 4.3 / 129.8 | 1329.5 / 1458.7 | 3449.6 | 32838.1 | 24 | OPAQUE | - |
| 0 | tachyon-jumpcut | 30 | 0 / 1.1 / 8 | - vs 0 (0) | 0.0 (- vs 0.0) | 4.5 / 165.2 | 1320.4 / 1402.9 | 3456.6 | 32884.6 | 24 | OPAQUE | - |
| 0 | olauncher | 30 | 0 / 10.2 / 15 | - vs 0 (0) | 0.0 (- vs 0.0) | 4.0 / 98.0 | 1320.2 / 1450.5 | 3458 | 33069 | 24 | TRANSPARENT | - |
| 0 | minimalsf | 30 | 0 / 4.1 / 127 | 0 vs 0 (1) | 0.0 (1.3 vs 0.0) | 3.5 / 93.8 | 1319.3 / 1415.1 | 3462.5 | 33045.6 | 24 | OPAQUE | - |
| 1 | tachyon | 30 | 0 / 1.4 / 18 | 0 vs 0 (1) | 0.0 (0 vs 0.0) | 5.1 / 225.0 | 1317.6 / 1374.2 | 3477.2 | 32903.3 | 24 | OPAQUE | - |
| 1 | tachyon-jumpcut | 30 | 0 / 0 / 1 | - vs 0 (0) | 0.0 (- vs 0.0) | 2.6 / 38.4 | 1317.1 / 1367.1 | 3477 | 32986.2 | 18 | OPAQUE | - |
| 1 | olauncher | 30 | 0 / 1 / 24 | - vs 0 (0) | 0.0 (- vs 0.0) | 3.0 / 98.3 | 1317 / 1396.6 | 3480.2 | 33401.8 | 18 | TRANSPARENT | - |
| 1 | minimalsf | 30 | 0 / 7.6 / 256 | 5 vs 0 (2) | 0.0 (0.7 vs 0.0) | 3.6 / 91.6 | 1309.5 / 1390.8 | 3526.5 | 32929.1 | 18 | OPAQUE | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `dev.tachyon.launcher` | 0.1.0 | `351a80a8c446b8a6` | self-attested (C=US, O=Android, CN=Android Debug) | 665 | speed-profile |
| tachyon-jumpcut | `dev.tachyon.launcher` | 0.1.0 | `351a80a8c446b8a6` | self-attested (C=US, O=Android, CN=Android Debug) | 665 | speed-profile |
| olauncher | `app.olauncher` | v6.10.27 | `27d0291028706525` | matches published | 2169 | speed-profile |
| minimalsf | `io.github.dhiraj_j_s.minimalsf` | 1.3.2 | `a42a812424d6364b` | matches published | 1494 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **21.4** [18.4-24.9] (IQR 8.7, p90 28.5, n=30) | **19.6** [16.3-24.9] (IQR 11.6, p90 27.9, n=30) |
| tachyon-jumpcut | **17.0** [13.9-18.9] (IQR 6.9, p90 25.0, n=30) | **16.8** [16.2-21.0] (IQR 8.2, p90 24.3, n=30) |
| olauncher | **20.9** [16.1-23.6] (IQR 8.8, p90 26.0, n=30) | **20.4** [18.7-21.8] (IQR 5.4, p90 25.6, n=30) |
| minimalsf | **20.4** [17.6-24.0] (IQR 8.6, p90 26.7, n=30) | **21.1** [17.4-22.6] (IQR 7.4, p90 27.8, n=30) |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **32.3** [29.1-36.4] (IQR 9.5, p90 39.8, n=30) | **263.6** [260.4-268.0] (IQR 11.7, p90 272.6, n=30) |
| tachyon-jumpcut | **28.3** [25.9-30.6] (IQR 6.1, p90 36.4, n=30) | **19.9** [19.3-23.9] (IQR 7.9, p90 27.1, n=30) |
| olauncher | **32.0** [28.5-35.5] (IQR 9.6, p90 37.2, n=30) | **264.2** [262.6-266.6] (IQR 5.4, p90 270.3, n=30) |
| minimalsf | **31.8** [29.1-35.8] (IQR 7.4, p90 38.4, n=30) | **531.1** [528.3-533.5] (IQR 6.9, p90 537.6, n=30) |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **77.5** [73-80.5] (IQR 10, p90 83.4, n=30) | **72** [71-74.5] (IQR 7.2, p90 85, n=30) |
| tachyon-jumpcut | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 46.5 | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 48 |
| olauncher | **161.5** [156-165] (IQR 17.5, p90 174.1, n=30) | **167** [164.5-173.5] (IQR 13.5, p90 182.3, n=30) |
| minimalsf | **255.5** [245-259.5] (IQR 20.5, p90 271.5, n=30) | **254** [246.5-267] (IQR 26.8, p90 277.7, n=30) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **79** [74.5-82] (IQR 9.8, p90 85.3, n=30) | **74** [73-76] (IQR 6.2, p90 86, n=30) |
| tachyon-jumpcut | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 48 | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 49 |
| olauncher | **163.5** [157.5-166.5] (IQR 17.2, p90 176, n=30) | **168.5** [166-175] (IQR 13.2, p90 185.4, n=30) |
| minimalsf | **257.5** [246-260.5] (IQR 20.5, p90 273.4, n=30) | **257** [248-268] (IQR 27.8, p90 281.4, n=30) |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **24** [18.5-25] (IQR 8.8, p90 25.1, n=30) | **24** [23-25] (IQR 4, p90 27, n=30) |
| tachyon-jumpcut | **24** [22.5-25] (IQR 7.8, p90 27, n=30) | **23.5** [20-25.5] (IQR 8, p90 28.1, n=30) |
| olauncher | **23** [22-24] (IQR 3, p90 26, n=30) | **24** [22-25] (IQR 3, p90 26, n=30) |
| minimalsf | **22.5** [20-23.5] (IQR 5.8, p90 26, n=30) | **22** [19.5-24.5] (IQR 6, p90 26, n=30) |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **27** [23-28] (IQR 7.5, p90 29, n=30) | **28** [26.5-28.5] (IQR 4, p90 31, n=30) |
| tachyon-jumpcut | **28** [25.5-29] (IQR 5.8, p90 30, n=30) | **27.5** [23.5-29.5] (IQR 7, p90 32.1, n=30) |
| olauncher | **27** [25.5-28] (IQR 3, p90 29.1, n=30) | **27** [26-28] (IQR 2, p90 30, n=30) |
| minimalsf | **26.5** [24.5-28] (IQR 4.8, p90 30.1, n=30) | **26** [23.5-28] (IQR 6.8, p90 30.1, n=30) |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **17** [15-18] (IQR 4, p90 19, n=30) | **17** [16-18] (IQR 2, p90 20, n=30) |
| tachyon-jumpcut | **16.5** [16-17.5] (IQR 2.8, p90 19, n=30) | **17** [16-18] (IQR 3, p90 19.1, n=30) |
| olauncher | **15.5** [14-16.5] (IQR 3, p90 20.2, n=30) | **15** [14-16] (IQR 2.8, p90 21.2, n=30) |
| minimalsf | **16** [15-16.5] (IQR 2.8, p90 17.1, n=30) | **16** [14-17] (IQR 4.8, p90 19.2, n=30) |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **20.5** [18-21] (IQR 4, p90 22.1, n=30) | **21** [20-21.5] (IQR 2.8, p90 24, n=30) |
| tachyon-jumpcut | **20** [20-21] (IQR 3.5, p90 23, n=30) | **21** [19.5-22] (IQR 3, p90 24, n=30) |
| olauncher | **19** [18.5-21] (IQR 3, p90 23.2, n=30) | **18** [18-20] (IQR 3.8, p90 25.3, n=30) |
| minimalsf | **19.5** [19-20] (IQR 2, p90 21, n=30) | **20** [18-21] (IQR 4.8, p90 23.2, n=30) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | -4.4 [-9.2, -0.8] better | -2.8 [-7.8, +2.7] same |
| olauncher | -0.4 [-6.2, +3.6] same | +0.9 [-4.4, +4.9] same |
| minimalsf | -1.0 [-5.5, +3.8] same | +1.5 [-4.2, +5.5] same |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | -4.0 [-9.5, -0.2] better | -243.7 [-247.9, -238.3] better |
| olauncher | -0.3 [-5.3, +4.2] same | +0.7 [-4.0, +5.1] same |
| minimalsf | -0.5 [-5.9, +4.2] same | +267.5 [+262.4, +271.8] worse |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| olauncher | +84.0 [+77.5, +91.5] worse | +95.0 [+91.0, +101.0] worse |
| minimalsf | +178.0 [+167.0, +185.0] worse | +182.0 [+173.5, +195.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | +0.0 [-2.0, +6.0] same | -0.5 [-4.5, +1.5] same |
| olauncher | -1.0 [-3.0, +5.0] same | +0.0 [-2.5, +1.0] same |
| minimalsf | -1.5 [-4.0, +4.0] same | -2.0 [-4.5, +0.5] same |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | -0.5 [-1.5, +2.0] same | +0.0 [-1.5, +1.0] same |
| olauncher | -1.5 [-3.0, +1.0] same | -2.0 [-3.0, -1.0] better |
| minimalsf | -1.0 [-2.0, +1.0] same | -1.0 [-3.0, +0.5] same |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | -6.3 (-9.2..+2.2; slower in 2/5) mixed | -1.3 (-7.2..+3.7; slower in 1/5) mixed |
| olauncher | -1.2 (-5.0..+2.4; slower in 2/5) mixed | +1.8 (-1.5..+4.7; slower in 4/5) mixed |
| minimalsf | -4.1 (-5.7..+6.0; slower in 2/5) mixed | +0.3 (-2.9..+5.0; slower in 4/5) mixed |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | -4.5 (-9.3..+2.5; slower in 2/5) mixed | -242.6 (-248.4..-238.4; slower in 0/5) consistent faster |
| olauncher | -1.3 (-4.8..+4.5; slower in 2/5) mixed | +1.0 (-2.8..+3.6; slower in 3/5) mixed |
| minimalsf | -2.8 (-7.1..+6.2; slower in 2/5) mixed | +266.2 (+263.7..+271.1; slower in 5/5) consistent slower |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| olauncher | +80.0 (+78.5..+100.5; slower in 5/5) consistent slower | +95.0 (+89.5..+107.0; slower in 5/5) consistent slower |
| minimalsf | +184.5 (+166.0..+191.5; slower in 5/5) consistent slower | +178.5 (+171.5..+202.0; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | +1.0 (-4.0..+7.5; slower in 4/5) mixed | +1.0 (-8.0..+3.0; slower in 3/5) mixed |
| olauncher | +0.5 (-2.5..+5.5; slower in 3/5) mixed | -0.5 (-5.0..+1.0; slower in 2/5) mixed |
| minimalsf | -0.5 (-4.0..+6.5; slower in 2/5) mixed | -3.5 (-4.5..+0.5; slower in 1/5) mixed |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-jumpcut | +0.0 (-2.0..+0.5; slower in 2/5) mixed | -1.0 (-2.0..+1.5; slower in 1/5) mixed |
| olauncher | -0.5 (-2.5..+0.0; slower in 0/5) mixed | -2.0 (-3.5..-0.5; slower in 0/5) consistent faster |
| minimalsf | -0.5 (-1.5..+0.0; slower in 0/5) mixed | -1.0 (-2.5..-0.5; slower in 0/5) consistent faster |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | tachyon | 77.5 (30) | 77 (29) | -0.5 |
| `hot_start_total_ms` | 0 | tachyon | 17 (30) | 17 (24) | +0.0 |
| `hot_start_total_ms` | 1 | tachyon-jumpcut | 17 (30) | 17 (25) | +0.0 |
| `warm_start_total_ms` | 0 | tachyon | 24 (30) | 24 (24) | +0.0 |
| `warm_start_total_ms` | 1 | tachyon-jumpcut | 23.5 (30) | 24.5 (24) | +1.0 |

## Failed, invalid and outlier runs (kept in the raw data)

- minimalsf `home_first_frame_ms` anim 0: outliers (Tukey) 40.9
- minimalsf `home_first_frame_ms` anim 1: outliers (Tukey) 40.4, 227.8
- minimalsf `home_settled_ms` anim 0: outliers (Tukey) 53.6
- minimalsf `home_settled_ms` anim 1: outliers (Tukey) 553.0, 763.7
- minimalsf `hot_start_total_ms` anim 0: outliers (Tukey) 10, 284
- minimalsf `hot_start_wait_ms` anim 0: outliers (Tukey) 13, 361
- minimalsf `hot_start_wait_ms` anim 1: outliers (Tukey) 29
- olauncher `cold_start_total_ms` anim 1: outliers (Tukey) 201
- olauncher `cold_start_wait_ms` anim 1: outliers (Tukey) 202
- olauncher `hot_start_total_ms` anim 0: outliers (Tukey) 25, 27, 22
- olauncher `hot_start_total_ms` anim 1: outliers (Tukey) 23, 21, 24, 26
- olauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 29, 30
- olauncher `hot_start_wait_ms` anim 1: outliers (Tukey) 28, 29, 29
- olauncher `warm_start_total_ms` anim 0: outliers (Tukey) 29
- olauncher `warm_start_wait_ms` anim 0: outliers (Tukey) 35
- olauncher `warm_start_wait_ms` anim 1: outliers (Tukey) 22, 34, 32
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 438
- tachyon `cold_start_total_ms` anim 1: outliers (Tukey) 93
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 450
- tachyon `cold_start_wait_ms` anim 1: outliers (Tukey) 95
- tachyon `hot_start_total_ms` anim 1: outliers (Tukey) 12, 11, 11
- tachyon `hot_start_wait_ms` anim 1: outliers (Tukey) 14, 15
- tachyon `warm_start_total_ms` anim 1: outliers (Tukey) 14
- tachyon `warm_start_wait_ms` anim 1: outliers (Tukey) 18, 18
- tachyon-jumpcut `cold_start_total_ms` anim 0: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- tachyon-jumpcut `cold_start_total_ms` anim 1: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- tachyon-jumpcut `cold_start_wait_ms` anim 0: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- tachyon-jumpcut `cold_start_wait_ms` anim 1: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- tachyon-jumpcut `home_first_frame_ms` anim 1: outliers (Tukey) 39.3
- tachyon-jumpcut `home_settled_ms` anim 1: outliers (Tukey) 42.0
- tachyon-jumpcut `hot_start_total_ms` anim 0: outliers (Tukey) 10, 11, 23, 9
- tachyon-jumpcut `hot_start_total_ms` anim 1: outliers (Tukey) 24, 10
- tachyon-jumpcut `hot_start_wait_ms` anim 0: outliers (Tukey) 12
- tachyon-jumpcut `hot_start_wait_ms` anim 1: outliers (Tukey) 29, 14
