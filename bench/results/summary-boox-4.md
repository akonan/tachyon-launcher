# Launcher benchmark: session boox-4

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 100%, uptime at start 4124.3 min; e-ink note: Boox Palma 2 Pro, AC power, Tachyon 0.2.2; KISS + µLauncher re-run after adapter/harness fixes. Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 4.28, at end 3.55
- Harness revision `0e9e72f3d997bfec`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold", "warm", "hot", "home", "search", "memory", "footprint"], "n": {"cold": 15, "footprint": 1, "home": 15, "hot": 15, "memory": 1, "search": 15, "warm": 15}, "per_block": {"cold": 3, "home": 3, "hot": 3, "search": 3, "warm": 3}, "rounds": 5}
- All 882 result rows from session `boox-4` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.3, p90 2.8, max 4.7; 0 of 882 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ulauncher | 4 | - | 340.2 [326.8-346.6] | - | ok 15/15 |  | 779.1 | - |
| tachyon | 5 | - | 312.8 [305.6-318.4] | - | ok 15/15 |  | 874.8 | - |
| kiss | 6 | - | 317.4 [306.9-319.0] | - | ok 15/15 |  | 1109.3 | - |

**q2 'sumo' -> Sumo Scores (shared prefix)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ulauncher | 5 | - | 346.0 [328.4-378.0] | - | ok 5/5 |  | 992.9 | - |
| kiss | 6 | - | 312.9 [303.6-319.0] | - | ok 5/5 |  | 1123.7 | - |
| tachyon | 6 | - | 334.4 [302.6-358.2] | - | ok 5/5 |  | 1076 | - |

**q3 'orre' -> Quiet Orrery (second word)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 6 | - | 315.6 [300.3-345.8] | - | ok 5/5 |  | 1056.8 | - |
| kiss | 6 | - | 329.8 [308.3-373.1] | - | ok 5/5 |  | 1151.0 | - |
| ulauncher | - | - | - | - | ok 0/5, no launch 5 |  | - | - |

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: tachyon 68.3 (p90 78.4); **B**: kiss 78.6 (p90 88.5), ulauncher 81.1 (p90 87.7)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (1000) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon | **68.3** [61.2-75.1] | leader | - | 78.4 | 15 | 0 | 0 | 68.3 (15) |
| B | kiss | **78.6** [74.3-84.8] | leader | - | 88.5 | 15 | 0 | 0 | 78.6 (15) |
|  | ulauncher | **81.1** [76.8-85.5] | +2.5 [-1.8, +6.8] | 4.3 | 87.7 | 15 | 0 | 0 | 81.1 (15) |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon | **104.1** [96.6-119.2] | leader | - | 123.3 | 15 | 0 | 0 | 104.1 (15) |
|  | ulauncher | **111.1** [106.5-120.4] | +7.1 [-14.3, +18.0] | 16.1 | 125.7 | 15 | 0 | 0 | 111.1 (15) |
|  | kiss | **114.8** [106.0-127.8] | +10.7 [-12.9, +23.3] | 18.1 | 130.9 | 15 | 0 | 0 | 114.8 (15) |


## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)

Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and VmRSS, host MemAvailable. `slow` = first frame > 40 ms. Window format from `dumpsys window`.


| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) | PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | tachyon | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | OPAQUE | - |
| 0 | ulauncher | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | kiss | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.2 | `bbbf1048cd4df013` | self-attested (CN=Tachyon Launcher) | 676 | speed-profile |
| ulauncher | `de.jrpie.android.launcher` | 0.2.13 | `89079186536ac93b` | matches published | 3235 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **68.3** [61.2-75.1] (IQR 14.3, p90 78.4, n=15) |  |
| ulauncher | **81.1** [76.8-85.5] (IQR 7.4, p90 87.7, n=15) |  |
| kiss | **78.6** [74.3-84.8] (IQR 10.8, p90 88.5, n=15) |  |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **104.1** [96.6-119.2] (IQR 22.8, p90 123.3, n=15) |  |
| ulauncher | **111.1** [106.5-120.4] (IQR 13.2, p90 125.7, n=15) |  |
| kiss | **114.8** [106.0-127.8] (IQR 17.5, p90 130.9, n=15) |  |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **223** [215-227] (IQR 9.5, p90 230.2, n=15) |  |
| ulauncher | **312** [306-324] (IQR 23, p90 345.4, n=15) |  |
| kiss | **359** [352-383] (IQR 25.5, p90 385.8, n=15) |  |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **254** [240-258] (IQR 18.5, p90 273.8, n=15) |  |
| ulauncher | **340** [336-354] (IQR 24.5, p90 387.6, n=15) |  |
| kiss | **365** [359-387] (IQR 28.5, p90 389.6, n=15) |  |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **76** [66-79] (IQR 11.5, p90 81.8, n=15) |  |
| ulauncher | **87** [82-91] (IQR 8, p90 95.6, n=15) |  |
| kiss | **119** [108-125] (IQR 17.5, p90 130.4, n=15) |  |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **94** [91-99] (IQR 7.5, p90 118.4, n=15) |  |
| ulauncher | **107** [100-113] (IQR 17, p90 119.8, n=15) |  |
| kiss | **142** [133-157] (IQR 22.5, p90 163.8, n=15) |  |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **44** [42-52] (IQR 9.5, p90 52.6, n=15) |  |
| ulauncher | **56** [51-63] (IQR 11.5, p90 64.2, n=15) |  |
| kiss | **57** [51-61] (IQR 8, p90 65, n=15) |  |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **72** [62-76] (IQR 12.5, p90 78.6, n=15) |  |
| ulauncher | **77** [71-79] (IQR 9.5, p90 80.6, n=15) |  |
| kiss | **75** [72-78] (IQR 5.5, p90 92.6, n=15) |  |

## Search: user steps until launch [q1 'zeni'] (`search_user_steps`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=15) |  |
| ulauncher | **4** [4-4] (IQR 0, p90 4, n=15) |  |
| kiss | **6** [6-6] (IQR 0, p90 6, n=15) |  |

## Search: user steps until launch [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_user_steps@q2`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| ulauncher | **5** [5-5] (IQR 0, p90 5, n=5) |  |
| kiss | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: user steps until launch [q3 'orre' -> Quiet Orrery (second word)] (`search_user_steps@q3`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni'] (`search_decisive_input_to_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **312.8** [305.6-318.4] (IQR 11.7, p90 325.6, n=15) |  |
| ulauncher | **340.2** [326.8-346.6] (IQR 17.4, p90 361.1, n=15) |  |
| kiss | **317.4** [306.9-319.0] (IQR 14.2, p90 347.9, n=15) |  |

## Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_decisive_input_to_frame_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **334.4** [302.6-358.2] (IQR 46.2, p90 356.6, n=5) |  |
| ulauncher | **346.0** [328.4-378.0] (IQR 25.1, p90 368.5, n=5) |  |
| kiss | **312.9** [303.6-319.0] (IQR 9.2, p90 317.6, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)] (`search_decisive_input_to_frame_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **315.6** [300.3-345.8] (IQR 17.1, p90 337.1, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **329.8** [308.3-373.1] (IQR 43.9, p90 367.4, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni'] (`search_input_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **20.4** [20.1-22.6] (IQR 2.2, p90 24.6, n=15) |  |
| ulauncher | **25.1** [23.8-29.8] (IQR 5.1, p90 33.7, n=15) |  |
| kiss | **22.9** [20.2-26.1] (IQR 4.5, p90 26.4, n=15) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_input_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **26.1** [21.9-28.1] (IQR 3.4, p90 27.7, n=5) |  |
| ulauncher | **27** [22.1-30.5] (IQR 2.9, p90 29.3, n=5) |  |
| kiss | **20.7** [18.6-30.5] (IQR 0.9, p90 26.9, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)] (`search_input_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **21.2** [20.5-24.6] (IQR 1.3, p90 23.6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **21.5** [19.0-29.0] (IQR 5.4, p90 27.7, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni'] (`search_to_app_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **874.8** [865.9-882.1] (IQR 14.2, p90 892.0, n=15) |  |
| ulauncher | **779.1** [770.2-793.9] (IQR 22.7, p90 805.2, n=15) |  |
| kiss | **1109.3** [1096.2-1126.3] (IQR 27.6, p90 1139.4, n=15) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1076** [1057.2-1112.8] (IQR 52.0, p90 1112.5, n=5) |  |
| ulauncher | **992.9** [958.8-1022.6] (IQR 19.4, p90 1016.9, n=5) |  |
| kiss | **1123.7** [1108.5-1131.1] (IQR 6.7, p90 1129.6, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1056.8** [1047.0-1110.3] (IQR 14.7, p90 1094.3, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **1151.0** [1128.0-1211.8] (IQR 35.3, p90 1199.3, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni'] (`search_to_app_ex_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **874.8** [865.9-882.1] (IQR 14.2, p90 892.0, n=15) |  |
| ulauncher | **779.1** [770.2-793.9] (IQR 22.7, p90 805.2, n=15) |  |
| kiss | **1109.3** [1096.2-1126.3] (IQR 27.6, p90 1139.4, n=15) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ex_wait_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1076** [1057.2-1112.8] (IQR 52.0, p90 1112.5, n=5) |  |
| ulauncher | **992.9** [958.8-1022.6] (IQR 19.4, p90 1016.9, n=5) |  |
| kiss | **1123.7** [1108.5-1131.1] (IQR 6.7, p90 1129.6, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ex_wait_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1056.8** [1047.0-1110.3] (IQR 14.7, p90 1094.3, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **1151.0** [1128.0-1211.8] (IQR 35.3, p90 1199.3, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni'] (`search_key_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **584.4** [582.6-589.3] (IQR 6.6, p90 591.8, n=15) |  |
| ulauncher | **467.1** [461.0-476.0] (IQR 14.0, p90 483.9, n=15) |  |
| kiss | **812.7** [802.7-821.9] (IQR 22.9, p90 841.9, n=15) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_key_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **779.2** [769.8-781.6] (IQR 4.1, p90 781.2, n=5) |  |
| ulauncher | **675.0** [652.5-686.8] (IQR 20.5, p90 686.7, n=5) |  |
| kiss | **829.7** [820.7-848.7] (IQR 9.2, p90 844.3, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q3 'orre' -> Quiet Orrery (second word)] (`search_key_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **766.7** [760.7-785.8] (IQR 13.9, p90 782.9, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| kiss | **843.2** [839.9-867.7] (IQR 13.9, p90 862.6, n=5) |  |

## Memory after idle on Home: PSS (`mem_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **27341** [---] (IQR 0, p90 27341, n=1) |
| ulauncher |  | **64173** [---] (IQR 0, p90 64173, n=1) |
| kiss |  | **45890** [---] (IQR 0, p90 45890, n=1) |

## Memory after idle on Home: RSS (`mem_rss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **157784** [---] (IQR 0, p90 157784, n=1) |
| ulauncher |  | **205292** [---] (IQR 0, p90 205292, n=1) |
| kiss |  | **186452** [---] (IQR 0, p90 186452, n=1) |

## Memory after idle on Home: swapped PSS (zram) (`mem_swap_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **1156** [---] (IQR 0, p90 1156, n=1) |
| ulauncher |  | **1124** [---] (IQR 0, p90 1124, n=1) |
| kiss |  | **1128** [---] (IQR 0, p90 1128, n=1) |

## Memory after idle on Home: PSS + swapped PSS (`mem_pss_plus_swap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **28497** [---] (IQR 0, p90 28497, n=1) |
| ulauncher |  | **65297** [---] (IQR 0, p90 65297, n=1) |
| kiss |  | **47018** [---] (IQR 0, p90 47018, n=1) |

## Memory after idle: Java heap (App Summary) (`mem_java_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **6376** [---] (IQR 0, p90 6376, n=1) |
| ulauncher |  | **8644** [---] (IQR 0, p90 8644, n=1) |
| kiss |  | **3848** [---] (IQR 0, p90 3848, n=1) |

## Memory after idle: native heap (App Summary) (`mem_native_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **4292** [---] (IQR 0, p90 4292, n=1) |
| ulauncher |  | **18924** [---] (IQR 0, p90 18924, n=1) |
| kiss |  | **11956** [---] (IQR 0, p90 11956, n=1) |

## Memory after idle: EGL + GL mtrack + Gfx dev (`mem_gpu_mtrack_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| ulauncher |  | **18020** [---] (IQR 0, p90 18020, n=1) |
| kiss |  | **18524** [---] (IQR 0, p90 18524, n=1) |

## Memory after idle: .so mappings PSS (`mem_so_mmap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **886** [---] (IQR 0, p90 886, n=1) |
| ulauncher |  | **1813** [---] (IQR 0, p90 1813, n=1) |
| kiss |  | **1487** [---] (IQR 0, p90 1487, n=1) |

## Background: running services (`bg_running_services`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| ulauncher |  | **0** [---] (IQR 0, p90 0, n=1) |
| kiss |  | **3** [---] (IQR 0, p90 3, n=1) |

## Background: alarms registered (`bg_alarms`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| ulauncher |  | **1** [---] (IQR 0, p90 1, n=1) |
| kiss |  | **1** [---] (IQR 0, p90 1, n=1) |

## Background: jobs scheduled (`bg_jobs`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| ulauncher |  | **0** [---] (IQR 0, p90 0, n=1) |
| kiss |  | **0** [---] (IQR 0, p90 0, n=1) |

## Background: open sockets (`bg_open_sockets`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [---] (IQR 0, p90 0, n=1) |
| ulauncher |  | **0** [---] (IQR 0, p90 0, n=1) |
| kiss |  | **0** [---] (IQR 0, p90 0, n=1) |

## APK size (`apk_bytes`, bytes)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **404690** [---] (IQR 0, p90 404690, n=1) |
| ulauncher |  | **4128789** [---] (IQR 0, p90 4128789, n=1) |
| kiss |  | **2205788** [---] (IQR 0, p90 2205788, n=1) |

## Installed code incl. compiled (du) (`install_code_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (needs root (su) to size /data) |
| ulauncher |  | n/a (needs root (su) to size /data) |
| kiss |  | n/a (needs root (su) to size /data) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +12.9 [+3.1, +20.4] worse |
| kiss | +10.4 [+3.1, +20.8] worse |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +7.1 [-9.8, +18.4] same |
| kiss | +10.7 [-8.1, +20.5] same |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +89.0 [+80.0, +106.0] worse |
| kiss | +136.0 [+128.0, +155.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +11.0 [+3.0, +19.0] worse |
| kiss | +43.0 [+29.0, +53.0] worse |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +12.0 [+3.0, +18.0] worse |
| kiss | +13.0 [+3.0, +17.0] worse |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +27.5 [+14.1, +37.5] worse |
| kiss | +4.6 [-5.0, +12.6] same |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +11.7 [-25.7, +51.7] same |
| kiss | -21.4 [-50.5, +11.0] same |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kiss | +14.2 [-15.9, +58.5] same |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +4.7 [+2.3, +8.1] worse |
| kiss | +2.5 [-1.2, +4.5] same |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +0.9 [-4.0, +5.6] same |
| kiss | -5.4 [-7.6, +4.4] same |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kiss | +0.2 [-3.2, +7.8] same |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +10.4 (-1.2..+24.9; slower in 4/5) mixed |
| kiss | +10.2 (+0.4..+20.5; slower in 5/5) consistent slower |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +11.1 (-16.1..+20.8; slower in 3/5) mixed |
| kiss | +9.6 (-23.5..+33.8; slower in 4/5) mixed |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +85.0 (+80.0..+101.0; slower in 5/5) consistent slower |
| kiss | +134.0 (+124.0..+168.0; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +12.0 (+1.0..+30.0; slower in 5/5) consistent slower |
| kiss | +43.0 (+30.0..+58.0; slower in 5/5) consistent slower |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +11.0 (+4.0..+17.0; slower in 5/5) consistent slower |
| kiss | +8.0 (+4.0..+17.0; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +23.2 (+16.0..+35.2; slower in 5/5) consistent slower |
| kiss | +4.3 (-12.4..+15.3; slower in 4/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +38.1 (-29.0..+51.7; slower in 3/5) mixed |
| kiss | -21.4 (-50.5..+16.4; slower in 1/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kiss | +14.2 (-15.8..+58.5; slower in 4/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +4.3 (+2.3..+8.0; slower in 5/5) consistent slower |
| kiss | +2.0 (-1.6..+6.0; slower in 3/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| ulauncher | +0.9 (-2.5..+5.6; slower in 3/5) mixed |
| kiss | -2.9 (-8.4..+2.4; slower in 1/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kiss | -0.3 (-5.7..+7.8; slower in 2/5) mixed |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| (no headline cell had rows above load 10) | | | | | |

## Failed, invalid and outlier runs (kept in the raw data)

- kiss `hot_start_total_ms` anim 0: outliers (Tukey) 87
- kiss `hot_start_wait_ms` anim 0: outliers (Tukey) 95, 89, 111
- kiss `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 354.3, 365.1
- kiss `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 30.5, 18.6
- kiss `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1108.5
- kiss `search_to_app_ms@q2` anim 0: outliers (Tukey) 1108.5
- kiss `warm_start_total_ms` anim 0: outliers (Tukey) 181
- kiss `warm_start_wait_ms` anim 0: outliers (Tukey) 207
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 258
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 287
- tachyon `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 359.1, 285.8
- tachyon `search_input_to_intent_ms` anim 0: outliers (Tukey) 29.7
- tachyon `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 24.6
- tachyon `search_key_to_intent_ms` anim 0: outliers (Tukey) 572.1
- tachyon `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 769.8
- tachyon `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 921.9
- tachyon `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1110.3
- tachyon `search_to_app_ms` anim 0: outliers (Tukey) 921.9
- tachyon `search_to_app_ms@q3` anim 0: outliers (Tukey) 1110.3
- tachyon `warm_start_wait_ms` anim 0: outliers (Tukey) 129, 110, 124
- ulauncher `home_first_frame_ms` anim 0: outliers (Tukey) 96.9
- ulauncher `home_settled_ms` anim 0: outliers (Tukey) 140.8
- ulauncher `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms` anim 0: outliers (Tukey) 38.7
- ulauncher `search_input_to_intent_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms` anim 0: outliers (Tukey) 435.8, 503.0
- ulauncher `search_key_to_intent_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 958.8
- ulauncher `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms@q2` anim 0: outliers (Tukey) 958.8
- ulauncher `search_to_app_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
