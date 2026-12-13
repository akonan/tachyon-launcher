# Launcher benchmark: session boox-3

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 100%, uptime at start 3321.1 min; e-ink note: refresh mode Balanced (Control Center); Tachyon per-app optimisation: custom (owner-set, details not recorded); other launchers: Boox defaults; host load gates disabled (real device); Tachyon 0.2.2 release APK; harness with the onboarding/home-activity checks (1392cf6, fe703b2); stub apps and launchers pre-installed before the session (Play Protect answered then). Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 6.41, at end 2.37
- Harness revision `0bcd7735ef5eb467`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold", "warm", "hot", "home", "search", "memory", "footprint"], "n": {"cold": 15, "footprint": 1, "home": 15, "hot": 15, "memory": 1, "search": 15, "warm": 15}, "per_block": {"cold": 3, "home": 3, "hot": 3, "search": 3, "warm": 3}, "rounds": 5}
- All 1470 result rows from session `boox-3` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.9, p90 10.0, max 22.7; 144 of 1470 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 5 | - | 340.0 [324.6-357.0] | - | ok 15/15 |  | 917.7 | - |
| pie | 6 | - | 349.9 [339.0-356.6] | - | ok 15/15 |  | 1173.4 | - |
| lawnchair | 6 | - | 354.4 [349.7-366.2] | - | ok 15/15 |  | 1583.0 | - |
| kvaesitso | 6 | - | 376.1 [366.4-396.8] | - | ok 15/15 |  | 1385.8 | - |
| fossify | 7 | - | 353.8 [347.8-361.0] | - | ok 15/15 |  | 1648.6 | - |

**q2 'sumo' -> Sumo Scores (shared prefix)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 6 | - | 338.0 [302.4-377.2] | - | ok 5/5 |  | 1092.2 | - |
| pie | 6 | - | 361.5 [345.6-389.2] | - | ok 5/5 |  | 1189.0 | - |
| lawnchair | 6 | - | 369.4 [340.5-396.0] | - | ok 5/5 |  | 1586.4 | - |
| kvaesitso | 6 | - | 379.4 [370.3-407.4] | - | ok 5/5 |  | 1520.8 | - |
| fossify | 7 | - | 349.5 [342.2-371.8] | - | ok 5/5 |  | 1671.2 | - |

**q3 'orre' -> Quiet Orrery (second word)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 6 | - | 329.6 [323.2-397.6] | - | ok 5/5 |  | 1096.8 | - |
| pie | 6 | - | 336.6 [328.2-366.1] | - | ok 5/5 |  | 1176.9 | - |
| lawnchair | 6 | - | 357.9 [342.8-391.9] | - | ok 5/5 |  | 1575.2 | - |
| kvaesitso | 6 | - | 361.9 [335.8-404.3] | - | ok 5/5 |  | 1415.9 | - |
| fossify | 7 | - | 345.0 [324.5-378.9] | - | ok 5/5 |  | 1687.1 | - |

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: pie 73.3 (p90 82.2), lawnchair 73.7 (p90 84.1), tachyon 76.4 (p90 78.4); **B**: kvaesitso 104.4 (p90 112.4), fossify 108.2 (p90 124.7)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (1000) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | pie | **73.3** [69.3-78.2] | leader | - | 82.2 | 15 | 0 | 0 | 73.3 (15) |
|  | lawnchair | **73.7** [68.9-81.3] | +0.4 [-9.3, +4.9] | 7.1 | 84.1 | 15 | 0 | 0 | 73.7 (15) |
|  | tachyon | **76.4** [67.8-78.1] | +3.1 [-10.2, +7.1] | 8.7 | 78.4 | 15 | 0 | 0 | 76.4 (15) |
| B | kvaesitso | **104.4** [97.4-111.8] | leader | - | 112.4 | 15 | 0 | 0 | 104.4 (15) |
|  | fossify | **108.2** [101.0-113.9] | +3.8 [-5.0, +14.8] | 9.9 | 124.7 | 15 | 0 | 0 | 108.2 (15) |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | pie | **106.7** [101.2-113.2] | leader | - | 120.2 | 15 | 0 | 0 | 106.7 (15) |
|  | tachyon | **110.9** [99.9-120.8] | +4.2 [-3.7, +15.7] | 9.7 | 125.2 | 15 | 0 | 0 | 110.9 (15) |
| B | lawnchair | **111.2** [110.0-113.6] | leader | - | 116.6 | 15 | 0 | 0 | 111.2 (15) |
| C | fossify | **149.7** [146.7-157.4] | leader | - | 171.5 | 15 | 0 | 0 | 149.7 (15) |
|  | kvaesitso | **150.0** [128.4-155.8] | +0.3 [-20.0, +1.7] | 10.8 | 158.1 | 15 | 0 | 0 | 150.0 (15) |


## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)

Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and VmRSS, host MemAvailable. `slow` = first frame > 40 ms. Window format from `dumpsys window`.


| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) | PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | tachyon | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | OPAQUE | - |
| 0 | kvaesitso | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | pie | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | fossify | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | lawnchair | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.2 | `bbbf1048cd4df013` | self-attested (CN=Tachyon Launcher) | 676 | speed-profile |
| kvaesitso | `de.mm20.launcher2.release` | 1.41.0-fdroid | `a83264c6fb437aad` | matches published | 11749 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |
| ulauncher | `de.jrpie.android.launcher` | 0.2.13 | `89079186536ac93b` | matches published | 3235 | None |
| fossify | `org.fossify.home` | 1.10.0 | `a603d3d510482fea` | matches published | 5892 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |
| lawnchair | `app.lawnchair` | 15.Beta 3 | `d4200d0985169fd7` | matches published | 12849 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **76.4** [67.8-78.1] (IQR 10.2, p90 78.4, n=15) |  |
| kvaesitso | **104.4** [97.4-111.8] (IQR 12.1, p90 112.4, n=15) |  |
| pie | **73.3** [69.3-78.2] (IQR 9.1, p90 82.2, n=15) |  |
| fossify | **108.2** [101.0-113.9] (IQR 14.8, p90 124.7, n=15) |  |
| lawnchair | **73.7** [68.9-81.3] (IQR 12.4, p90 84.1, n=15) |  |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **110.9** [99.9-120.8] (IQR 17.6, p90 125.2, n=15) |  |
| kvaesitso | **150.0** [128.4-155.8] (IQR 25.3, p90 158.1, n=15) |  |
| pie | **106.7** [101.2-113.2] (IQR 10.8, p90 120.2, n=15) |  |
| fossify | **149.7** [146.7-157.4] (IQR 13.5, p90 171.5, n=15) |  |
| lawnchair | **111.2** [110.0-113.6] (IQR 6.5, p90 116.6, n=15) |  |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **235** [229-241] (IQR 11.5, p90 252.2, n=15) |  |
| kvaesitso | **331** [326-346] (IQR 19, p90 354.4, n=15) |  |
| pie | **304** [287-304] (IQR 19.5, p90 323.6, n=15) |  |
| fossify | **402** [384-423] (IQR 32.5, p90 434.8, n=15) |  |
| lawnchair | **848** [821-900] (IQR 70, p90 923.8, n=15) |  |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **275** [260-280] (IQR 26, p90 300.4, n=15) |  |
| kvaesitso | **375** [361-389] (IQR 21.5, p90 400.6, n=15) |  |
| pie | **338** [326-348] (IQR 22.5, p90 359.4, n=15) |  |
| fossify | **412** [394-427] (IQR 37, p90 440.6, n=15) |  |
| lawnchair | **853** [829-904] (IQR 66.5, p90 931.6, n=15) |  |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **90** [75-97] (IQR 22, p90 100.6, n=15) |  |
| kvaesitso | **129** [115-173] (IQR 45, p90 192.6, n=15) |  |
| pie | **83** [76-90] (IQR 10.5, p90 94.8, n=15) |  |
| fossify | **173** [161-184] (IQR 21.5, p90 198, n=15) |  |
| lawnchair | **639** [587-651] (IQR 55, p90 704, n=15) |  |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **121** [100-132] (IQR 28.5, p90 141.2, n=15) |  |
| kvaesitso | **167** [148-217] (IQR 59, p90 225.8, n=15) |  |
| pie | **106** [98-117] (IQR 15.5, p90 122.4, n=15) |  |
| fossify | **210** [196-221] (IQR 26, p90 239.8, n=15) |  |
| lawnchair | **673** [628-711] (IQR 72, p90 753.6, n=15) |  |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **43** [40-50] (IQR 10, p90 52, n=15) |  |
| kvaesitso | **94** [85-97] (IQR 13.5, p90 103, n=15) |  |
| pie | **52** [49-53] (IQR 4.5, p90 57.4, n=15) |  |
| fossify | **85** [79-95] (IQR 15.5, p90 101.8, n=15) |  |
| lawnchair | **54** [51-60] (IQR 10, p90 64.4, n=15) |  |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **76** [70-78] (IQR 11, p90 80, n=15) |  |
| kvaesitso | **120** [108-132] (IQR 22, p90 138.8, n=15) |  |
| pie | **69** [68-76] (IQR 11, p90 80, n=15) |  |
| fossify | **122** [109-136] (IQR 27, p90 144.8, n=15) |  |
| lawnchair | **86** [76-95] (IQR 17, p90 99, n=15) |  |

## Search: user steps until launch [q1 'zeni'] (`search_user_steps`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=15) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=15) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=15) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=15) |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=15) |  |

## Search: user steps until launch [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_user_steps@q2`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=5) |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: user steps until launch [q3 'orre' -> Quiet Orrery (second word)] (`search_user_steps@q3`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=5) |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni'] (`search_decisive_input_to_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **340.0** [324.6-357.0] (IQR 29.3, p90 362.4, n=15) |  |
| kvaesitso | **376.1** [366.4-396.8] (IQR 28.4, p90 404.9, n=15) |  |
| pie | **349.9** [339.0-356.6] (IQR 18.7, p90 365.6, n=15) |  |
| fossify | **353.8** [347.8-361.0] (IQR 14.0, p90 373.1, n=15) |  |
| lawnchair | **354.4** [349.7-366.2] (IQR 11.6, p90 377.2, n=15) |  |

## Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_decisive_input_to_frame_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **338.0** [302.4-377.2] (IQR 20.5, p90 363.5, n=5) |  |
| kvaesitso | **379.4** [370.3-407.4] (IQR 15.6, p90 401.8, n=5) |  |
| pie | **361.5** [345.6-389.2] (IQR 12.4, p90 380.5, n=5) |  |
| fossify | **349.5** [342.2-371.8] (IQR 19.2, p90 370.5, n=5) |  |
| lawnchair | **369.4** [340.5-396.0] (IQR 9.8, p90 386.2, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)] (`search_decisive_input_to_frame_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **329.6** [323.2-397.6] (IQR 67.6, p90 395.0, n=5) |  |
| kvaesitso | **361.9** [335.8-404.3] (IQR 13.6, p90 390.5, n=5) |  |
| pie | **336.6** [328.2-366.1] (IQR 22.0, p90 360.5, n=5) |  |
| fossify | **345.0** [324.5-378.9] (IQR 37.5, p90 377.7, n=5) |  |
| lawnchair | **357.9** [342.8-391.9] (IQR 7.4, p90 378.7, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni'] (`search_input_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **21.5** [19.3-22.1] (IQR 2.3, p90 23.7, n=15) |  |
| kvaesitso | **28.9** [23.8-32.3] (IQR 6.7, p90 35.3, n=15) |  |
| pie | **20.9** [19.5-21.6] (IQR 2.0, p90 22.7, n=15) |  |
| fossify | **41.6** [37.9-43.9] (IQR 4.6, p90 48.7, n=15) |  |
| lawnchair | **51.6** [46.9-53.2] (IQR 6.9, p90 55.9, n=15) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_input_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **21.6** [21.1-22.3] (IQR 0.4, p90 22.1, n=5) |  |
| kvaesitso | **32.0** [19.6-38.2] (IQR 6.1, p90 36.1, n=5) |  |
| pie | **19.9** [16.7-26.4] (IQR 1.1, p90 24.2, n=5) |  |
| fossify | **40.2** [31.0-43.4] (IQR 3.1, p90 43.1, n=5) |  |
| lawnchair | **47.7** [44.6-58.1] (IQR 6.6, p90 56.2, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)] (`search_input_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **24.4** [19.2-34.5] (IQR 4.7, p90 30.9, n=5) |  |
| kvaesitso | **31.5** [20.5-47.4] (IQR 10.4, p90 43.1, n=5) |  |
| pie | **21.7** [18.4-23.1] (IQR 1.8, p90 22.9, n=5) |  |
| fossify | **41.0** [29.8-64.6] (IQR 30.7, p90 64.0, n=5) |  |
| lawnchair | **43.9** [43.2-51.7] (IQR 0.3, p90 48.6, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni'] (`search_to_app_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **917.7** [897.3-928.5] (IQR 25.9, p90 946.0, n=15) |  |
| kvaesitso | **1385.8** [1379.2-1453.5] (IQR 57.6, p90 1472.8, n=15) |  |
| pie | **1173.4** [1162.8-1186.3] (IQR 21.1, p90 1204.5, n=15) |  |
| fossify | **1648.6** [1625.5-1661.5] (IQR 32.4, p90 1697.4, n=15) |  |
| lawnchair | **1583.0** [1552.1-1598.8] (IQR 67.3, p90 1673.6, n=15) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1092.2** [1064.3-1133.7] (IQR 17.5, p90 1119.0, n=5) |  |
| kvaesitso | **1520.8** [1357.2-1530.7] (IQR 70.4, p90 1530.5, n=5) |  |
| pie | **1189.0** [1174.7-1256.4] (IQR 28.3, p90 1238.1, n=5) |  |
| fossify | **1671.2** [1652.2-1687.8] (IQR 10.5, p90 1684.8, n=5) |  |
| lawnchair | **1586.4** [1531.5-1620.2] (IQR 12.2, p90 1610.7, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1096.8** [1075.7-1166.2] (IQR 55.3, p90 1157.3, n=5) |  |
| kvaesitso | **1415.9** [1374.5-1512.8] (IQR 99.5, p90 1502.0, n=5) |  |
| pie | **1176.9** [1150.3-1220.0] (IQR 3.6, p90 1202.9, n=5) |  |
| fossify | **1687.1** [1626.3-1695.4] (IQR 8.1, p90 1693.4, n=5) |  |
| lawnchair | **1575.2** [1541.0-1624.3] (IQR 25.8, p90 1614.4, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni'] (`search_to_app_ex_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **917.7** [897.3-928.5] (IQR 25.9, p90 946.0, n=15) |  |
| kvaesitso | **1385.8** [1379.2-1453.5] (IQR 57.6, p90 1472.8, n=15) |  |
| pie | **1173.4** [1162.8-1186.3] (IQR 21.1, p90 1204.5, n=15) |  |
| fossify | **1348.6** [1325.5-1361.5] (IQR 32.4, p90 1397.4, n=15) |  |
| lawnchair | **1283.0** [1252.1-1298.8] (IQR 67.3, p90 1373.6, n=15) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ex_wait_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1092.2** [1064.3-1133.7] (IQR 17.5, p90 1119.0, n=5) |  |
| kvaesitso | **1520.8** [1357.2-1530.7] (IQR 70.4, p90 1530.5, n=5) |  |
| pie | **1189.0** [1174.7-1256.4] (IQR 28.3, p90 1238.1, n=5) |  |
| fossify | **1371.2** [1352.2-1387.8] (IQR 10.5, p90 1384.8, n=5) |  |
| lawnchair | **1286.4** [1231.5-1320.2] (IQR 12.2, p90 1310.7, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ex_wait_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1096.8** [1075.7-1166.2] (IQR 55.3, p90 1157.3, n=5) |  |
| kvaesitso | **1415.9** [1374.5-1512.8] (IQR 99.5, p90 1502.0, n=5) |  |
| pie | **1176.9** [1150.3-1220.0] (IQR 3.6, p90 1202.9, n=5) |  |
| fossify | **1387.1** [1326.3-1395.4] (IQR 8.1, p90 1393.4, n=5) |  |
| lawnchair | **1275.2** [1241.0-1324.3] (IQR 25.8, p90 1314.4, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni'] (`search_key_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **595.2** [588.7-596.1] (IQR 7.9, p90 602.6, n=15) |  |
| kvaesitso | **1039.7** [1017.5-1093.1] (IQR 61.9, p90 1107.1, n=15) |  |
| pie | **842.9** [835.7-857.4] (IQR 20.4, p90 868.2, n=15) |  |
| fossify | **1338.4** [1320.3-1358.5] (IQR 31.0, p90 1383.4, n=15) |  |
| lawnchair | **1284.7** [1241.9-1302.1] (IQR 66.2, p90 1361.8, n=15) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_key_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **778.1** [775.1-783.6] (IQR 3.9, p90 781.8, n=5) |  |
| kvaesitso | **1156.3** [1013.8-1189.1] (IQR 57.7, p90 1177.2, n=5) |  |
| pie | **850.5** [841.6-887.0] (IQR 20.4, p90 880.0, n=5) |  |
| fossify | **1352.7** [1349.8-1363.4] (IQR 7.2, p90 1361.7, n=5) |  |
| lawnchair | **1268.8** [1237.8-1283.1] (IQR 11.3, p90 1280.3, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q3 'orre' -> Quiet Orrery (second word)] (`search_key_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **787.3** [771.7-797.6] (IQR 4.8, p90 794.4, n=5) |  |
| kvaesitso | **1085.5** [1056.2-1179.7] (IQR 69.6, p90 1159.3, n=5) |  |
| pie | **857.7** [840.6-875.6] (IQR 22.4, p90 873.4, n=5) |  |
| fossify | **1377.8** [1331.7-1389.8] (IQR 14.5, p90 1386.9, n=5) |  |
| lawnchair | **1276.5** [1225.9-1284.8] (IQR 17.9, p90 1284.5, n=5) |  |

## Memory after idle on Home: PSS (`mem_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **14138** [---] (IQR 0, p90 14138, n=1) |
| kvaesitso |  | **127922** [---] (IQR 0, p90 127922, n=1) |
| pie |  | **61571** [---] (IQR 0, p90 61571, n=1) |
| fossify |  | **154198** [---] (IQR 0, p90 154198, n=1) |
| lawnchair |  | **112966** [---] (IQR 0, p90 112966, n=1) |

## Memory after idle on Home: RSS (`mem_rss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **144864** [---] (IQR 0, p90 144864, n=1) |
| kvaesitso |  | **273580** [---] (IQR 0, p90 273580, n=1) |
| pie |  | **199752** [---] (IQR 0, p90 199752, n=1) |
| fossify |  | **296212** [---] (IQR 0, p90 296212, n=1) |
| lawnchair |  | **261316** [---] (IQR 0, p90 261316, n=1) |

## Memory after idle on Home: swapped PSS (zram) (`mem_swap_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **1156** [---] (IQR 0, p90 1156, n=1) |
| kvaesitso |  | **1128** [---] (IQR 0, p90 1128, n=1) |
| pie |  | **1128** [---] (IQR 0, p90 1128, n=1) |
| fossify |  | **1128** [---] (IQR 0, p90 1128, n=1) |
| lawnchair |  | **1124** [---] (IQR 0, p90 1124, n=1) |

## Memory after idle on Home: PSS + swapped PSS (`mem_pss_plus_swap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **15294** [---] (IQR 0, p90 15294, n=1) |
| kvaesitso |  | **129050** [---] (IQR 0, p90 129050, n=1) |
| pie |  | **62699** [---] (IQR 0, p90 62699, n=1) |
| fossify |  | **155326** [---] (IQR 0, p90 155326, n=1) |
| lawnchair |  | **114090** [---] (IQR 0, p90 114090, n=1) |

## Memory after idle: Java heap (App Summary) (`mem_java_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **3112** [---] (IQR 0, p90 3112, n=1) |
| kvaesitso |  | **29724** [---] (IQR 0, p90 29724, n=1) |
| pie |  | **3520** [---] (IQR 0, p90 3520, n=1) |
| fossify |  | **10756** [---] (IQR 0, p90 10756, n=1) |
| lawnchair |  | **13188** [---] (IQR 0, p90 13188, n=1) |

## Memory after idle: native heap (App Summary) (`mem_native_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **4244** [---] (IQR 0, p90 4244, n=1) |
| kvaesitso |  | **18852** [---] (IQR 0, p90 18852, n=1) |
| pie |  | **25856** [---] (IQR 0, p90 25856, n=1) |
| fossify |  | **83796** [---] (IQR 0, p90 83796, n=1) |
| lawnchair |  | **37644** [---] (IQR 0, p90 37644, n=1) |

## Memory after idle: EGL + GL mtrack + Gfx dev (`mem_gpu_mtrack_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| kvaesitso |  | **21560** [---] (IQR 0, p90 21560, n=1) |
| pie |  | **16640** [---] (IQR 0, p90 16640, n=1) |
| fossify |  | **25204** [---] (IQR 0, p90 25204, n=1) |
| lawnchair |  | **17176** [---] (IQR 0, p90 17176, n=1) |

## Memory after idle: .so mappings PSS (`mem_so_mmap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **806** [---] (IQR 0, p90 806, n=1) |
| kvaesitso |  | **1664** [---] (IQR 0, p90 1664, n=1) |
| pie |  | **1693** [---] (IQR 0, p90 1693, n=1) |
| fossify |  | **1695** [---] (IQR 0, p90 1695, n=1) |
| lawnchair |  | **1953** [---] (IQR 0, p90 1953, n=1) |

## Background: running services (`bg_running_services`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| kvaesitso |  | **1** [---] (IQR 0, p90 1, n=1) |
| pie |  | **0** [---] (IQR 0, p90 0, n=1) |
| fossify |  | **0** [---] (IQR 0, p90 0, n=1) |
| lawnchair |  | **1** [---] (IQR 0, p90 1, n=1) |

## Background: alarms registered (`bg_alarms`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| kvaesitso |  | **1** [---] (IQR 0, p90 1, n=1) |
| pie |  | **1** [---] (IQR 0, p90 1, n=1) |
| fossify |  | **1** [---] (IQR 0, p90 1, n=1) |
| lawnchair |  | **1** [---] (IQR 0, p90 1, n=1) |

## Background: jobs scheduled (`bg_jobs`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| kvaesitso |  | **0** [---] (IQR 0, p90 0, n=1) |
| pie |  | **0** [---] (IQR 0, p90 0, n=1) |
| fossify |  | **0** [---] (IQR 0, p90 0, n=1) |
| lawnchair |  | **0** [---] (IQR 0, p90 0, n=1) |

## Background: open sockets (`bg_open_sockets`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| kvaesitso |  | **0** [---] (IQR 0, p90 0, n=1) |
| pie |  | **0** [---] (IQR 0, p90 0, n=1) |
| fossify |  | **0** [---] (IQR 0, p90 0, n=1) |
| lawnchair |  | **0** [---] (IQR 0, p90 0, n=1) |

## APK size (`apk_bytes`, bytes)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **404690** [---] (IQR 0, p90 404690, n=1) |
| kvaesitso |  | **14003675** [---] (IQR 0, p90 14003675, n=1) |
| pie |  | **337194** [---] (IQR 0, p90 337194, n=1) |
| fossify |  | **5222266** [---] (IQR 0, p90 5222266, n=1) |
| lawnchair |  | **17314003** [---] (IQR 0, p90 17314003, n=1) |

## Installed code incl. compiled (du) (`install_code_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (needs root (su) to size /data) |
| kvaesitso |  | n/a (needs root (su) to size /data) |
| pie |  | n/a (needs root (su) to size /data) |
| fossify |  | n/a (needs root (su) to size /data) |
| lawnchair |  | n/a (needs root (su) to size /data) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +28.0 [+21.3, +39.7] worse |
| pie | -3.1 [-8.5, +7.9] same |
| fossify | +31.8 [+24.5, +44.5] worse |
| lawnchair | -2.7 [-8.7, +10.4] same |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +39.0 [+15.2, +47.8] worse |
| pie | -4.2 [-15.7, +5.4] same |
| fossify | +38.8 [+27.6, +49.4] worse |
| lawnchair | +0.3 [-9.7, +8.2] same |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +96.0 [+87.0, +113.0] worse |
| pie | +69.0 [+49.0, +75.0] worse |
| fossify | +167.0 [+149.0, +184.0] worse |
| lawnchair | +613.0 [+581.0, +651.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +39.0 [+23.0, +76.0] worse |
| pie | -7.0 [-16.0, +9.0] same |
| fossify | +83.0 [+68.0, +106.0] worse |
| lawnchair | +549.0 [+502.0, +568.0] worse |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +51.0 [+37.0, +54.0] worse |
| pie | +9.0 [+1.0, +12.0] worse |
| fossify | +42.0 [+31.0, +50.0] worse |
| lawnchair | +11.0 [+2.0, +16.0] worse |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +36.1 [+17.8, +61.6] worse |
| pie | +9.9 [-9.2, +29.0] same |
| fossify | +13.8 [-2.5, +33.6] same |
| lawnchair | +14.4 [-1.6, +32.0] same |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +41.5 [+2.2, +84.9] worse |
| pie | +23.5 [-15.7, +65.2] same |
| fossify | +11.5 [-27.7, +49.3] same |
| lawnchair | +31.4 [-7.8, +69.1] same |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +32.3 [-41.5, +74.7] same |
| pie | +7.0 [-63.0, +36.6] same |
| fossify | +15.4 [-59.2, +52.7] same |
| lawnchair | +28.4 [-46.1, +62.4] same |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.4 [+3.6, +10.7] worse |
| pie | -0.5 [-1.7, +1.5] same |
| fossify | +20.1 [+18.5, +23.0] worse |
| lawnchair | +30.2 [+25.4, +33.0] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +10.4 [-2.1, +16.6] same |
| pie | -1.7 [-5.0, +4.7] same |
| fossify | +18.6 [+9.4, +21.7] worse |
| lawnchair | +26.1 [+23.0, +36.4] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.1 [-5.0, +23.0] same |
| pie | -2.8 [-12.8, +2.5] same |
| fossify | +16.6 [+4.2, +43.7] worse |
| lawnchair | +19.5 [+9.4, +27.2] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +27.1 (+25.9..+38.1; slower in 5/5) consistent slower |
| pie | -3.4 (-7.1..+15.4; slower in 2/5) mixed |
| fossify | +41.3 (+15.8..+44.5; slower in 5/5) consistent slower |
| lawnchair | -4.8 (-8.3..+9.8; slower in 2/5) mixed |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +27.9 (+9.2..+44.3; slower in 5/5) consistent slower |
| pie | -6.6 (-15.7..+3.7; slower in 1/5) mixed |
| fossify | +29.2 (+10.6..+54.4; slower in 5/5) consistent slower |
| lawnchair | -3.5 (-11.0..+4.4; slower in 2/5) mixed |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +99.0 (+88.0..+123.0; slower in 5/5) consistent slower |
| pie | +61.0 (+53.0..+71.0; slower in 5/5) consistent slower |
| fossify | +167.0 (+151.0..+198.0; slower in 5/5) consistent slower |
| lawnchair | +613.0 (+572.0..+649.0; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +39.0 (+35.0..+44.0; slower in 5/5) consistent slower |
| pie | -5.0 (-14.0..+2.0; slower in 1/5) mixed |
| fossify | +89.0 (+68.0..+100.0; slower in 5/5) consistent slower |
| lawnchair | +554.0 (+494.0..+565.0; slower in 5/5) consistent slower |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +49.0 (+29.0..+54.0; slower in 5/5) consistent slower |
| pie | +8.0 (+2.0..+12.0; slower in 5/5) consistent slower |
| fossify | +39.0 (+33.0..+49.0; slower in 5/5) consistent slower |
| lawnchair | +3.0 (+2.0..+19.0; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +50.1 (+30.1..+64.9; slower in 5/5) consistent slower |
| pie | +14.0 (+2.0..+16.6; slower in 5/5) consistent slower |
| fossify | +13.2 (+5.4..+35.5; slower in 5/5) consistent slower |
| lawnchair | +19.1 (+5.3..+41.6; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +47.8 (+16.1..+77.1; slower in 5/5) consistent slower |
| pie | +32.7 (-9.7..+46.1; slower in 4/5) mixed |
| fossify | +26.7 (-8.7..+47.1; slower in 4/5) mixed |
| lawnchair | +18.7 (-7.8..+93.6; slower in 4/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +38.3 (-61.8..+81.1; slower in 3/5) mixed |
| pie | +4.6 (-39.2..+7.0; slower in 3/5) mixed |
| fossify | +1.2 (-59.2..+46.4; slower in 3/5) mixed |
| lawnchair | +19.2 (-38.7..+62.4; slower in 3/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.4 (+4.3..+12.1; slower in 5/5) consistent slower |
| pie | -0.6 (-3.1..+1.1; slower in 1/5) mixed |
| fossify | +20.5 (+16.3..+21.8; slower in 5/5) consistent slower |
| lawnchair | +30.9 (+23.4..+33.0; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +10.4 (-1.5..+16.5; slower in 4/5) mixed |
| pie | -1.5 (-5.6..+4.7; slower in 1/5) mixed |
| fossify | +18.6 (+9.3..+22.1; slower in 5/5) consistent slower |
| lawnchair | +26.1 (+22.9..+35.8; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.1 (-8.4..+28.2; slower in 3/5) mixed |
| pie | -4.8 (-12.0..+3.9; slower in 2/5) mixed |
| fossify | +20.2 (+8.0..+37.5; slower in 5/5) consistent slower |
| lawnchair | +22.9 (+8.7..+26.1; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | fossify | 402 (15) | 393.5 (12) | -8.5 |
| `cold_start_total_ms` | 0 | pie | 304 (15) | 304 (11) | +0.0 |
| `cold_start_total_ms` | 0 | tachyon | 235 (15) | 236 (14) | +1.0 |
| `home_first_frame_ms` | 0 | fossify | 108.2 (15) | 105.5 (12) | -2.7 |
| `home_first_frame_ms` | 0 | pie | 73.3 (15) | 73.3 (9) | +0.0 |
| `home_settled_ms` | 0 | fossify | 149.7 (15) | 149.3 (12) | -0.4 |
| `home_settled_ms` | 0 | pie | 106.7 (15) | 107.7 (9) | +1.0 |
| `hot_start_total_ms` | 0 | fossify | 85 (15) | 87 (11) | +2.0 |
| `hot_start_total_ms` | 0 | pie | 52 (15) | 52 (9) | +0.0 |
| `search_decisive_input_to_frame_ms` | 0 | fossify | 353.8 (15) | 353.3 (14) | -0.5 |
| `search_decisive_input_to_frame_ms` | 0 | kvaesitso | 376.1 (15) | 375.4 (14) | -0.7 |
| `search_decisive_input_to_frame_ms` | 0 | lawnchair | 354.4 (15) | 354.8 (14) | +0.5 |
| `search_decisive_input_to_frame_ms` | 0 | pie | 349.9 (15) | 347.8 (11) | -2.2 |
| `search_decisive_input_to_frame_ms@q2` | 0 | fossify | 349.5 (5) | 349.4 (4) | -0.1 |
| `search_decisive_input_to_frame_ms@q2` | 0 | pie | 361.5 (5) | 358.3 (4) | -3.2 |
| `search_decisive_input_to_frame_ms@q3` | 0 | pie | 336.6 (5) | 330.0 (3) | -6.6 |
| `search_input_to_intent_ms` | 0 | fossify | 41.6 (15) | 41.3 (14) | -0.3 |
| `search_input_to_intent_ms` | 0 | kvaesitso | 28.9 (15) | 28.3 (14) | -0.6 |
| `search_input_to_intent_ms` | 0 | lawnchair | 51.6 (15) | 52.2 (14) | +0.6 |
| `search_input_to_intent_ms` | 0 | pie | 20.9 (15) | 20.9 (11) | +0.0 |
| `search_input_to_intent_ms@q2` | 0 | fossify | 40.2 (5) | 40.0 (4) | -0.2 |
| `search_input_to_intent_ms@q2` | 0 | pie | 19.9 (5) | 20.4 (4) | +0.5 |
| `search_input_to_intent_ms@q3` | 0 | pie | 21.7 (5) | 20.7 (3) | -1.0 |
| `warm_start_total_ms` | 0 | fossify | 173 (15) | 181.5 (12) | +8.5 |
| `warm_start_total_ms` | 0 | pie | 83 (15) | 79 (9) | -4.0 |

## Failed, invalid and outlier runs (kept in the raw data)

- fossify `cold_start_total_ms` anim 0: outliers (Tukey) 477
- fossify `home_first_frame_ms` anim 0: outliers (Tukey) 143.5
- fossify `home_settled_ms` anim 0: outliers (Tukey) 177.6, 188.2, 120.6
- fossify `hot_start_total_ms` anim 0: outliers (Tukey) 139
- fossify `hot_start_wait_ms` anim 0: outliers (Tukey) 181
- fossify `search_input_to_intent_ms` anim 0: outliers (Tukey) 51.1, 69.7, 30.1, 30.2
- fossify `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 31.0
- fossify `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 1331.7
- fossify `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1412.8
- fossify `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1352.2
- fossify `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1326.3
- fossify `search_to_app_ms` anim 0: outliers (Tukey) 1712.8
- fossify `search_to_app_ms@q2` anim 0: outliers (Tukey) 1652.2
- fossify `search_to_app_ms@q3` anim 0: outliers (Tukey) 1626.3
- fossify `warm_start_total_ms` anim 0: outliers (Tukey) 225, 129
- kvaesitso `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 441.2
- kvaesitso `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 404.3
- kvaesitso `search_input_to_intent_ms` anim 0: outliers (Tukey) 45.5
- kvaesitso `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 1013.8
- kvaesitso `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1257.1, 1280.5
- kvaesitso `search_to_app_ms` anim 0: outliers (Tukey) 1257.1, 1280.5
- lawnchair `home_settled_ms` anim 0: outliers (Tukey) 127.8
- lawnchair `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 386.5, 381.0
- lawnchair `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 396.0, 340.5
- lawnchair `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 391.9
- lawnchair `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 43.2, 51.7
- lawnchair `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 1237.8
- lawnchair `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 1225.9
- lawnchair `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1320.2, 1231.5
- lawnchair `search_to_app_ms@q2` anim 0: outliers (Tukey) 1620.2, 1531.5
- lawnchair `warm_start_total_ms` anim 0: outliers (Tukey) 487, 766
- lawnchair `warm_start_wait_ms` anim 0: outliers (Tukey) 520
- pie `hot_start_total_ms` anim 0: outliers (Tukey) 37
- pie `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 393.7
- pie `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 389.2
- pie `search_input_to_intent_ms` anim 0: outliers (Tukey) 26.8
- pie `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 16.7, 26.4
- pie `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1240.6
- pie `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1256.4
- pie `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1220.0, 1150.3
- pie `search_to_app_ms` anim 0: outliers (Tukey) 1240.6
- pie `search_to_app_ms@q2` anim 0: outliers (Tukey) 1256.4
- pie `search_to_app_ms@q3` anim 0: outliers (Tukey) 1220.0, 1150.3
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 259, 262
- tachyon `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 398.4
- tachyon `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 377.2
- tachyon `search_input_to_intent_ms` anim 0: outliers (Tukey) 28.6
- tachyon `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 34.5
- tachyon `search_key_to_intent_ms` anim 0: outliers (Tukey) 615.7
- tachyon `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 797.6, 771.7
- tachyon `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 965.5
- tachyon `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1133.7
- tachyon `search_to_app_ms` anim 0: outliers (Tukey) 965.5
- tachyon `search_to_app_ms@q2` anim 0: outliers (Tukey) 1133.7
