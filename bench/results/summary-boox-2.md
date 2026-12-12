# Launcher benchmark: session boox-2

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 79%, uptime at start 180.0 min; e-ink note: refresh=Balanced (Control Center); Tachyon per-app optimisation: custom (owner-set, details not recorded); other launchers: Boox defaults; host load gates disabled (real device). Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 3.53, at end nan
- Harness revision `6d0aaaed3f22d2e1`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["cold", "warm", "hot", "home", "search", "memory", "footprint"], "n": {"cold": 15, "footprint": 1, "home": 15, "hot": 15, "memory": 1, "search": 15, "warm": 15}, "per_block": {"cold": 3, "home": 3, "hot": 3, "search": 3, "warm": 3}, "rounds": 5}
- All 1690 result rows from session `boox-2` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.7, p90 5.4, max 20.4; 52 of 1690 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1, q2, q3; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 5 | - | 284.1 [278.4-288.3] | - | ok 15/15 |  | 842.0 | - |
| pie | 6 | - | 279.9 [276.9-290.5] | - | ok 15/15 |  | 1106.4 | - |
| kvaesitso | 6 | - | 300.6 [295.0-310.1] | - | ok 15/15 |  | 1163.7 | - |
| lawnchair | 6 | - | 302.8 [288.0-304.8] | - | ok 15/15 |  | 1483.6 | - |
| fossify | 7 | - | 298.4 [290.2-303.5] | - | ok 14/15, no launch 1 |  | 1550.1 | - |
| ulauncher | - | - | - | - | ok 0/15, no launch 15 |  | - | - |

**q2 'sumo' -> Sumo Scores (shared prefix)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| pie | 6 | - | 279.7 [261.6-295.1] | - | ok 5/5 |  | 1108.9 | - |
| tachyon | 6 | - | 285.7 [278.4-317.2] | - | ok 5/5 |  | 1038.5 | - |
| lawnchair | 6 | - | 314.8 [275.9-324.3] | - | ok 5/5 |  | 1485.3 | - |
| kvaesitso | 6 | - | 316.5 [304-323.3] | - | ok 5/5 |  | 1260.4 | - |
| fossify | 7 | - | 299.0 [271.2-317.8] | - | ok 5/5 |  | 1569.8 | - |
| ulauncher | - | - | - | - | ok 0/5, no launch 5 |  | - | - |

**q3 'orre' -> Quiet Orrery (second word)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| pie | 6 | - | 284.7 [271.9-291.7] | - | ok 5/5 |  | 1120.8 | - |
| tachyon | 6 | - | 288.4 [277.2-325.0] | - | ok 5/5 |  | 1044.9 | - |
| lawnchair | 6 | - | 305.2 [292.3-325.0] | - | ok 5/5 |  | 1494.8 | - |
| kvaesitso | 6 | - | 310.5 [293.2-313.8] | - | ok 5/5 |  | 1237.3 | - |
| fossify | 7 | - | 295.9 [284.9-306.4] | - | ok 4/5, no launch 1 |  | 1564.6 | - |
| ulauncher | - | - | - | - | ok 0/5, no launch 5 |  | - | - |

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: tachyon 65.5 (p90 73.0), pie 68.2 (p90 76.9); **B**: lawnchair 74.1 (p90 81.1); **C**: fossify 95.3 (p90 112.7), kvaesitso 97.6 (p90 104.9); **D**: ulauncher 187.3 (p90 205.6)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (1000) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon | **65.5** [64.5-69.4] | leader | - | 73.0 | 15 | 0 | 0 | 65.5 (15) |
|  | pie | **68.2** [65.0-71.0] | +2.8 [-1.7, +4.2] | 2.9 | 76.9 | 15 | 0 | 0 | 68.2 (15) |
| B | lawnchair | **74.1** [70.5-76.4] | leader | - | 81.1 | 15 | 0 | 0 | 74.1 (15) |
| C | fossify | **95.3** [91.5-98.0] | leader | - | 112.7 | 15 | 0 | 0 | 95.3 (15) |
|  | kvaesitso | **97.6** [91.2-104.2] | +2.3 [-2.7, +6.3] | 4.5 | 104.9 | 15 | 0 | 0 | 97.6 (15) |
| D | ulauncher | **187.3** [169.8-197.9] | leader | - | 205.6 | 15 | 0 | 0 | 187.3 (15) |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | pie | **106.5** [89.4-109.7] | leader | - | 116.3 | 15 | 0 | 0 | 106.5 (15) |
|  | tachyon | **110.5** [95.0-118.2] | +3.9 [-1.2, +10.4] | 5.8 | 118.6 | 15 | 0 | 0 | 110.5 (15) |
| B | lawnchair | **114.8** [110.3-119.3] | leader | - | 120.7 | 15 | 0 | 0 | 114.8 (15) |
| C | fossify | **126.2** [119.5-145.6] | leader | - | 153.7 | 15 | 0 | 0 | 126.2 (15) |
|  | kvaesitso | **126.9** [119.3-133.7] | +0.7 [-7.8, +13.5] | 10.7 | 140.2 | 15 | 0 | 0 | 126.9 (15) |
| D | ulauncher | **233.1** [218.2-236.9] | leader | - | 242.8 | 15 | 0 | 0 | 233.1 (15) |


## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)

Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and VmRSS, host MemAvailable. `slow` = first frame > 40 ms. Window format from `dumpsys window`.


| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) | PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0 | tachyon | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | OPAQUE | - |
| 0 | kvaesitso | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | pie | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | ulauncher | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | fossify | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |
| 0 | lawnchair | 0 | - / - / - | - vs - (-) | - (- vs -) | - / - | - / - | - | - | - | TRANSPARENT | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.1 | `02596b5c7d3e30ce` | self-attested (CN=Tachyon Launcher) | 699 | speed-profile |
| kvaesitso | `de.mm20.launcher2.release` | 1.41.0-fdroid | `a83264c6fb437aad` | matches published | 11749 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |
| ulauncher | `de.jrpie.android.launcher` | 0.2.13 | `89079186536ac93b` | matches published | 3235 | speed-profile |
| fossify | `org.fossify.home` | 1.10.0 | `a603d3d510482fea` | matches published | 5892 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |
| lawnchair | `app.lawnchair` | 15.Beta 3 | `d4200d0985169fd7` | matches published | 12849 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **65.5** [64.5-69.4] (IQR 4.7, p90 73.0, n=15) |  |
| kvaesitso | **97.6** [91.2-104.2] (IQR 11.0, p90 104.9, n=15) |  |
| pie | **68.2** [65.0-71.0] (IQR 6.9, p90 76.9, n=15) |  |
| ulauncher | **187.3** [169.8-197.9] (IQR 21.8, p90 205.6, n=15) |  |
| fossify | **95.3** [91.5-98.0] (IQR 6.7, p90 112.7, n=15) |  |
| lawnchair | **74.1** [70.5-76.4] (IQR 5.0, p90 81.1, n=15) |  |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **110.5** [95.0-118.2] (IQR 16.5, p90 118.6, n=15) |  |
| kvaesitso | **126.9** [119.3-133.7] (IQR 16.1, p90 140.2, n=15) |  |
| pie | **106.5** [89.4-109.7] (IQR 19.3, p90 116.3, n=15) |  |
| ulauncher | **233.1** [218.2-236.9] (IQR 20.4, p90 242.8, n=15) |  |
| fossify | **126.2** [119.5-145.6] (IQR 22.7, p90 153.7, n=15) |  |
| lawnchair | **114.8** [110.3-119.3] (IQR 12.0, p90 120.7, n=15) |  |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **272** [260-276] (IQR 17.5, p90 281.6, n=15) |  |
| kvaesitso | **290** [285-296] (IQR 10, p90 298.2, n=15) |  |
| pie | **248** [243-259] (IQR 17.5, p90 272.2, n=15) |  |
| ulauncher | **466** [455-479] (IQR 24.5, p90 482.6, n=15) |  |
| fossify | **327** [319-342] (IQR 22.5, p90 346.8, n=15) |  |
| lawnchair | **772** [750-787] (IQR 33, p90 815, n=15) |  |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **276** [262-279] (IQR 19, p90 290.6, n=15) |  |
| kvaesitso | **310** [305-317] (IQR 10.5, p90 324.8, n=15) |  |
| pie | **275** [263-280] (IQR 17.5, p90 289.6, n=15) |  |
| ulauncher | **487** [482-505] (IQR 23.5, p90 513.6, n=15) |  |
| fossify | **329** [327-347] (IQR 21, p90 350.8, n=15) |  |
| lawnchair | **775** [758-791] (IQR 28.5, p90 819.4, n=15) |  |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **68** [65-69] (IQR 5.5, p90 77.2, n=15) |  |
| kvaesitso | **108** [101-115] (IQR 13, p90 120.2, n=15) |  |
| pie | **72** [70-75] (IQR 6.5, p90 79, n=15) |  |
| ulauncher | **176** [171-195] (IQR 19.5, p90 204.8, n=15) |  |
| fossify | **133** [117-138] (IQR 21, p90 143.6, n=15) |  |
| lawnchair | **515** [501-522] (IQR 19.5, p90 540.6, n=15) |  |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **86** [84-91] (IQR 9.5, p90 94.6, n=15) |  |
| kvaesitso | **131** [121-138] (IQR 14, p90 141.2, n=15) |  |
| pie | **86** [84-89] (IQR 6, p90 96, n=15) |  |
| ulauncher | **194** [186-219] (IQR 24, p90 228.8, n=15) |  |
| fossify | **157** [135-165] (IQR 26.5, p90 172.8, n=15) |  |
| lawnchair | **536** [517-542] (IQR 22.5, p90 563.6, n=15) |  |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **52** [46-53] (IQR 7, p90 55.2, n=15) |  |
| kvaesitso | **77** [71-94] (IQR 23, p90 103.8, n=15) |  |
| pie | **47** [43-57] (IQR 10, p90 57.6, n=15) |  |
| ulauncher | **158** [150-160] (IQR 10, p90 177.2, n=15) |  |
| fossify | **73** [67-76] (IQR 8, p90 90, n=15) |  |
| lawnchair | **49** [44-58] (IQR 13, p90 60.2, n=15) |  |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **72** [68-75] (IQR 6, p90 76.6, n=15) |  |
| kvaesitso | **98** [92-111] (IQR 19, p90 121.8, n=15) |  |
| pie | **61** [59-68] (IQR 8, p90 75.8, n=15) |  |
| ulauncher | **174** [170-178] (IQR 8.5, p90 193, n=15) |  |
| fossify | **89** [85-93] (IQR 9.5, p90 113.2, n=15) |  |
| lawnchair | **69** [66-75] (IQR 12, p90 83.6, n=15) |  |

## Search: user steps until launch [q1 'zeni'] (`search_user_steps`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=15) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=15) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=14) +0 invalid/1 failed |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=15) |  |

## Search: user steps until launch [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_user_steps@q2`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=5) |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: user steps until launch [q3 'orre' -> Quiet Orrery (second word)] (`search_user_steps@q3`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| pie | **6** [6-6] (IQR 0, p90 6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **7** [7-7] (IQR 0, p90 7, n=4) +0 invalid/1 failed |  |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni'] (`search_decisive_input_to_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **284.1** [278.4-288.3] (IQR 11.5, p90 304.2, n=15) |  |
| kvaesitso | **300.6** [295.0-310.1] (IQR 15.4, p90 319.0, n=15) |  |
| pie | **279.9** [276.9-290.5] (IQR 14.2, p90 294.9, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **298.4** [290.2-303.5] (IQR 12.4, p90 317.6, n=14) +0 invalid/1 failed |  |
| lawnchair | **302.8** [288.0-304.8] (IQR 17.6, p90 317.4, n=15) |  |

## Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_decisive_input_to_frame_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **285.7** [278.4-317.2] (IQR 12.0, p90 309.2, n=5) |  |
| kvaesitso | **316.5** [304-323.3] (IQR 10.9, p90 320.9, n=5) |  |
| pie | **279.7** [261.6-295.1] (IQR 15.6, p90 290.1, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **299.0** [271.2-317.8] (IQR 19.9, p90 315.1, n=5) |  |
| lawnchair | **314.8** [275.9-324.3] (IQR 39.4, p90 321.9, n=5) |  |

## Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)] (`search_decisive_input_to_frame_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **288.4** [277.2-325.0] (IQR 39.3, p90 324.6, n=5) |  |
| kvaesitso | **310.5** [293.2-313.8] (IQR 9.4, p90 312.8, n=5) |  |
| pie | **284.7** [271.9-291.7] (IQR 9.2, p90 288.9, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **295.9** [284.9-306.4] (IQR 7.8, p90 303.8, n=4) +0 invalid/1 failed |  |
| lawnchair | **305.2** [292.3-325.0] (IQR 14.9, p90 322.6, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni'] (`search_input_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **20.5** [19.3-23.2] (IQR 3.5, p90 25.5, n=15) |  |
| kvaesitso | **22.5** [20.6-25.4] (IQR 6.1, p90 26.2, n=15) |  |
| pie | **21.9** [20.3-23.8] (IQR 3.8, p90 25.5, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **44.4** [40.0-52.0] (IQR 11.8, p90 54.3, n=14) +0 invalid/1 failed |  |
| lawnchair | **48.1** [42.5-52.9] (IQR 12.7, p90 55.4, n=15) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_input_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **21.9** [20.0-25.3] (IQR 2.4, p90 24.3, n=5) |  |
| kvaesitso | **21.6** [21.2-24.4] (IQR 1.0, p90 23.6, n=5) |  |
| pie | **21.9** [20.4-34.3] (IQR 4.1, p90 30.8, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **43.2** [38.9-50.5] (IQR 8.0, p90 49.7, n=5) |  |
| lawnchair | **43.1** [29.3-50.3] (IQR 7.3, p90 49.8, n=5) |  |

## Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)] (`search_input_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **24.7** [21.4-26.7] (IQR 3.3, p90 26.1, n=5) |  |
| kvaesitso | **23.6** [22.9-28.1] (IQR 1.3, p90 26.7, n=5) |  |
| pie | **19.1** [17.1-28.4] (IQR 2.2, p90 25.3, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **46.3** [37.0-53.4] (IQR 4.5, p90 51.4, n=4) +0 invalid/1 failed |  |
| lawnchair | **46.5** [34.0-68.2] (IQR 8.2, p90 60.8, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni'] (`search_to_app_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **842.0** [829.8-849.3] (IQR 18.8, p90 861.7, n=15) |  |
| kvaesitso | **1163.7** [1131.7-1171.0] (IQR 39.2, p90 1190.2, n=15) |  |
| pie | **1106.4** [1097.0-1121.4] (IQR 21.6, p90 1135.9, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1550.1** [1538.2-1571.5] (IQR 32.3, p90 1574.3, n=14) +0 invalid/1 failed |  |
| lawnchair | **1483.6** [1464.0-1512.5] (IQR 47.3, p90 1536.9, n=15) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1038.5** [1021.5-1053.2] (IQR 10.9, p90 1048.3, n=5) |  |
| kvaesitso | **1260.4** [1187.2-1314.7] (IQR 69.6, p90 1295.0, n=5) |  |
| pie | **1108.9** [1080.8-1126.9] (IQR 27.7, p90 1126.3, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1569.8** [1522.5-1592.9] (IQR 42.9, p90 1592.2, n=5) |  |
| lawnchair | **1485.3** [1458.3-1500.3] (IQR 20.9, p90 1494.6, n=5) |  |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1044.9** [1012.5-1073.8] (IQR 15.2, p90 1065.4, n=5) |  |
| kvaesitso | **1237.3** [1212.9-1282.1] (IQR 35, p90 1273.9, n=5) |  |
| pie | **1120.8** [1086.5-1132.5] (IQR 15.2, p90 1131.2, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1564.6** [1529.5-1573.8] (IQR 23.9, p90 1573.6, n=4) +0 invalid/1 failed |  |
| lawnchair | **1494.8** [1460.0-1501.4] (IQR 11.0, p90 1499.3, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni'] (`search_to_app_ex_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **842.0** [829.8-849.3] (IQR 18.8, p90 861.7, n=15) |  |
| kvaesitso | **1163.7** [1131.7-1171.0] (IQR 39.2, p90 1190.2, n=15) |  |
| pie | **1106.4** [1097.0-1121.4] (IQR 21.6, p90 1135.9, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1250.1** [1238.2-1271.5] (IQR 32.3, p90 1274.3, n=14) +0 invalid/1 failed |  |
| lawnchair | **1183.6** [1164.0-1212.5] (IQR 47.3, p90 1236.9, n=15) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ex_wait_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1038.5** [1021.5-1053.2] (IQR 10.9, p90 1048.3, n=5) |  |
| kvaesitso | **1260.4** [1187.2-1314.7] (IQR 69.6, p90 1295.0, n=5) |  |
| pie | **1108.9** [1080.8-1126.9] (IQR 27.7, p90 1126.3, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1269.8** [1222.5-1292.9] (IQR 42.9, p90 1292.2, n=5) |  |
| lawnchair | **1185.3** [1158.3-1200.3] (IQR 20.9, p90 1194.6, n=5) |  |

## Search: first key to target first frame, scripted pauses removed (derived) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ex_wait_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **1044.9** [1012.5-1073.8] (IQR 15.2, p90 1065.4, n=5) |  |
| kvaesitso | **1237.3** [1212.9-1282.1] (IQR 35, p90 1273.9, n=5) |  |
| pie | **1120.8** [1086.5-1132.5] (IQR 15.2, p90 1131.2, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1264.6** [1229.5-1273.8] (IQR 23.9, p90 1273.6, n=4) +0 invalid/1 failed |  |
| lawnchair | **1194.8** [1160.0-1201.4] (IQR 11.0, p90 1199.3, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni'] (`search_key_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **576.8** [571.6-582.1] (IQR 9.7, p90 587.4, n=15) |  |
| kvaesitso | **872.5** [861.4-895.6] (IQR 29.5, p90 908.8, n=15) |  |
| pie | **846.0** [841.2-851.8] (IQR 9.2, p90 870.2, n=15) |  |
| ulauncher | no valid runs: 0 invalid, 15 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1304.4** [1280.4-1314.8] (IQR 34.1, p90 1320.3, n=14) +0 invalid/1 failed |  |
| lawnchair | **1235.3** [1218.8-1252.0] (IQR 29.4, p90 1275.0, n=15) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_key_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **764.8** [758.9-777.1] (IQR 2.9, p90 772.9, n=5) |  |
| kvaesitso | **964.7** [899.8-1019.7] (IQR 73.6, p90 1003.2, n=5) |  |
| pie | **854.6** [839.7-866.3] (IQR 12.2, p90 865.6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1320.6** [1294.5-1323.7] (IQR 25.2, p90 1322.7, n=5) |  |
| lawnchair | **1218.6** [1213.7-1225.1] (IQR 3.0, p90 1223.5, n=5) |  |

## Search: first key to launch intent (derived: includes typing cadence) [q3 'orre' -> Quiet Orrery (second word)] (`search_key_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **774.6** [752.6-777.9] (IQR 16.0, p90 777.3, n=5) |  |
| kvaesitso | **956.3** [934.6-994.0] (IQR 17.5, p90 985.4, n=5) |  |
| pie | **858** [830.1-872.9] (IQR 21.7, p90 871.6, n=5) |  |
| ulauncher | no valid runs: 0 invalid, 5 failed (target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)) |  |
| fossify | **1309.5** [1278.6-1334.9] (IQR 23.8, p90 1329.2, n=4) +0 invalid/1 failed |  |
| lawnchair | **1223.7** [1209.2-1244.6] (IQR 24.2, p90 1242.5, n=5) |  |

## APK size (`apk_bytes`, bytes)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **404158** [---] (IQR 0, p90 404158, n=1) |
| kvaesitso |  | **14003675** [---] (IQR 0, p90 14003675, n=1) |
| pie |  | **337194** [---] (IQR 0, p90 337194, n=1) |
| ulauncher |  | **4128789** [---] (IQR 0, p90 4128789, n=1) |
| fossify |  | **5222266** [---] (IQR 0, p90 5222266, n=1) |

## Installed code incl. compiled (du) (`install_code_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (needs root (su) to size /data) |
| kvaesitso |  | n/a (needs root (su) to size /data) |
| pie |  | n/a (needs root (su) to size /data) |
| ulauncher |  | n/a (needs root (su) to size /data) |
| fossify |  | n/a (needs root (su) to size /data) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +32.2 [+24.1, +37.0] worse |
| pie | +2.8 [-2.4, +6.4] same |
| ulauncher | +121.9 [+112.1, +132.0] worse |
| fossify | +29.9 [+24.4, +32.9] worse |
| lawnchair | +8.6 [+4.2, +10.9] worse |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +16.4 [+6.8, +29.8] worse |
| pie | -3.9 [-22.0, +6.1] same |
| ulauncher | +122.6 [+105.7, +131.8] worse |
| fossify | +15.8 [+2.6, +33.3] worse |
| lawnchair | +4.3 [-3.4, +17.2] same |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +18.0 [+11.0, +34.0] worse |
| pie | -24.0 [-29.0, -4.0] better |
| ulauncher | +194.0 [+181.0, +211.0] worse |
| fossify | +55.0 [+45.0, +78.0] worse |
| lawnchair | +500.0 [+479.0, +519.0] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +40.0 [+34.0, +48.0] worse |
| pie | +4.0 [+1.0, +9.0] worse |
| ulauncher | +108.0 [+103.0, +126.0] worse |
| fossify | +65.0 [+49.0, +72.0] worse |
| lawnchair | +447.0 [+436.0, +456.0] worse |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +25.0 [+19.0, +43.0] worse |
| pie | -5.0 [-9.0, +4.0] same |
| ulauncher | +106.0 [+98.0, +113.0] worse |
| fossify | +21.0 [+17.0, +30.0] worse |
| lawnchair | -3.0 [-8.0, +8.0] same |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +16.5 [+9.3, +27.4] worse |
| pie | -4.2 [-8.9, +11.8] same |
| fossify | +14.3 [+4.4, +23.4] worse |
| lawnchair | +18.7 [+2.4, +26.1] worse |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +30.8 [-0.7, +38.2] same |
| pie | -6.0 [-37.4, +9.4] same |
| fossify | +13.3 [-26.0, +32.6] same |
| lawnchair | +29.1 [-21.3, +39.1] same |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +22.1 [-23.1, +33.2] same |
| pie | -3.7 [-49.5, +7.4] same |
| fossify | +7.5 [-34.5, +21.6] same |
| lawnchair | +16.8 [-20.9, +40.2] same |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +2.0 [-2.4, +5.1] same |
| pie | +1.5 [-1.4, +3.7] same |
| fossify | +23.9 [+18.5, +31.7] worse |
| lawnchair | +27.7 [+18.0, +33.1] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | -0.4 [-3.7, +2.6] same |
| pie | -0.1 [-3.4, +12.3] same |
| fossify | +21.3 [+16.1, +28.6] worse |
| lawnchair | +21.2 [+7.3, +29.1] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | -1.2 [-3.1, +3.4] same |
| pie | -5.6 [-7.9, +3.7] same |
| fossify | +21.6 [+12.2, +28.7] worse |
| lawnchair | +21.7 [+9.2, +43.4] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +32.2 (+18.3..+39.5; slower in 5/5) consistent slower |
| pie | +1.5 (-1.7..+9.4; slower in 3/5) mixed |
| ulauncher | +125.5 (+118.5..+138.6; slower in 5/5) consistent slower |
| fossify | +29.9 (+22.1..+39.3; slower in 5/5) consistent slower |
| lawnchair | +7.6 (+3.7..+15.8; slower in 5/5) consistent slower |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +19.4 (+0.5..+48.2; slower in 5/5) consistent slower |
| pie | -2.7 (-9.2..+2.2; slower in 1/5) mixed |
| ulauncher | +123.1 (+114.9..+131.8; slower in 5/5) consistent slower |
| fossify | +16.4 (-3.4..+60.3; slower in 4/5) mixed |
| lawnchair | +9.3 (-8.2..+28.1; slower in 3/5) mixed |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +21.0 (+12.0..+31.0; slower in 5/5) consistent slower |
| pie | -18.0 (-31.0..-4.0; slower in 0/5) consistent faster |
| ulauncher | +196.0 (+179.0..+212.0; slower in 5/5) consistent slower |
| fossify | +64.0 (+37.0..+84.0; slower in 5/5) consistent slower |
| lawnchair | +503.0 (+482.0..+543.0; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +42.0 (+34.0..+55.0; slower in 5/5) consistent slower |
| pie | +7.0 (+2.0..+12.0; slower in 5/5) consistent slower |
| ulauncher | +107.0 (+107.0..+128.0; slower in 5/5) consistent slower |
| fossify | +64.0 (+50.0..+70.0; slower in 5/5) consistent slower |
| lawnchair | +445.0 (+423.0..+457.0; slower in 5/5) consistent slower |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +30.0 (+21.0..+48.0; slower in 5/5) consistent slower |
| pie | -5.0 (-10.0..+12.0; slower in 2/5) mixed |
| ulauncher | +109.0 (+100.0..+135.0; slower in 5/5) consistent slower |
| fossify | +21.0 (+15.0..+31.0; slower in 5/5) consistent slower |
| lawnchair | -3.0 (-7.0..+15.0; slower in 2/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +12.4 (+10.9..+28.5; slower in 5/5) consistent slower |
| pie | -4.4 (-8.9..+12.1; slower in 2/5) mixed |
| fossify | +13.9 (+11.9..+18.2; slower in 5/5) consistent slower |
| lawnchair | +18.0 (+1.2..+29.7; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +20.7 (+6.1..+38.2; slower in 5/5) consistent slower |
| pie | -18.3 (-24.2..+4.1; slower in 1/5) mixed |
| fossify | +0.6 (-14.0..+32.7; slower in 3/5) mixed |
| lawnchair | +21.1 (-38.3..+45.9; slower in 3/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +4.8 (-13.7..+36.5; slower in 3/5) mixed |
| pie | -5.4 (-48.5..-0.1; slower in 0/5) consistent faster |
| fossify | -10.4 (-40.1..+21.6; slower in 2/4) mixed |
| lawnchair | +28.0 (-32.7..+40.2; slower in 3/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +0.7 (-2.4..+3.3; slower in 4/5) mixed |
| pie | +1.1 (-1.4..+2.7; slower in 4/5) mixed |
| fossify | +20.8 (+18.8..+28.8; slower in 5/5) consistent slower |
| lawnchair | +24.5 (+15.0..+35.8; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +1.1 (-3.7..+2.4; slower in 3/5) mixed |
| pie | +1.4 (-1.5..+11.4; slower in 4/5) mixed |
| fossify | +23.2 (+13.7..+28.5; slower in 5/5) consistent slower |
| lawnchair | +23.2 (+7.3..+28.6; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +1.4 (-1.5..+1.8; slower in 3/5) mixed |
| pie | -4.4 (-7.6..+6.6; slower in 1/5) mixed |
| fossify | +23.3 (+10.3..+31.6; slower in 4/4) consistent slower |
| lawnchair | +24.7 (+7.3..+46.4; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | lawnchair | 772 (15) | 772 (13) | +0.0 |
| `home_first_frame_ms` | 0 | fossify | 95.3 (15) | 94.2 (12) | -1.1 |
| `home_settled_ms` | 0 | fossify | 126.2 (15) | 123.2 (12) | -3.0 |
| `hot_start_total_ms` | 0 | fossify | 73 (15) | 74 (12) | +1.0 |
| `search_decisive_input_to_frame_ms` | 0 | fossify | 298.4 (14) | 298.4 (12) | +0.0 |
| `search_decisive_input_to_frame_ms@q2` | 0 | fossify | 299.0 (5) | 295.1 (4) | -3.9 |
| `search_decisive_input_to_frame_ms@q3` | 0 | fossify | 295.9 (4) | 297.5 (3) | +1.6 |
| `search_input_to_intent_ms` | 0 | fossify | 44.4 (14) | 44.4 (12) | +0.0 |
| `search_input_to_intent_ms@q2` | 0 | fossify | 43.2 (5) | 41.8 (4) | -1.4 |
| `search_input_to_intent_ms@q3` | 0 | fossify | 46.3 (4) | 46.6 (3) | +0.3 |
| `warm_start_total_ms` | 0 | fossify | 133 (15) | 133 (13) | +0.0 |

## Failed, invalid and outlier runs (kept in the raw data)

- fossify `home_first_frame_ms` anim 0: outliers (Tukey) 118.0, 128.1
- fossify `home_settled_ms` anim 0: outliers (Tukey) 189.6
- fossify `hot_start_total_ms` anim 0: outliers (Tukey) 90, 94, 90
- fossify `hot_start_wait_ms` anim 0: outliers (Tukey) 116, 120
- fossify `search_decisive_input_to_frame_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home) | outliers (Tukey) 327.9
- fossify `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_input_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_input_to_intent_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home) | outliers (Tukey) 37.0
- fossify `search_key_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home) | outliers (Tukey) 1366.7
- fossify `search_key_to_intent_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ex_wait_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_user_steps` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_user_steps@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- kvaesitso `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 333.6
- kvaesitso `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 24.4
- kvaesitso `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 28.1
- kvaesitso `search_key_to_intent_ms` anim 0: outliers (Tukey) 940.1
- kvaesitso `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1256.8
- kvaesitso `search_to_app_ms` anim 0: outliers (Tukey) 1256.8
- lawnchair `cold_start_total_ms` anim 0: outliers (Tukey) 847
- lawnchair `cold_start_wait_ms` anim 0: outliers (Tukey) 857
- lawnchair `home_settled_ms` anim 0: outliers (Tukey) 139.6
- lawnchair `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 29.3
- lawnchair `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 68.2
- lawnchair `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1160.0
- lawnchair `search_to_app_ms@q3` anim 0: outliers (Tukey) 1460.0
- lawnchair `warm_start_total_ms` anim 0: outliers (Tukey) 569, 438
- lawnchair `warm_start_wait_ms` anim 0: outliers (Tukey) 589, 451
- pie `cold_start_total_ms` anim 0: outliers (Tukey) 308
- pie `cold_start_wait_ms` anim 0: outliers (Tukey) 334
- pie `hot_start_wait_ms` anim 0: outliers (Tukey) 81, 86
- pie `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 34.3
- pie `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 28.4
- pie `search_key_to_intent_ms` anim 0: outliers (Tukey) 873.9, 864.7, 825.5, 882.4
- pie `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1086.5
- pie `search_to_app_ms@q3` anim 0: outliers (Tukey) 1086.5
- pie `warm_start_total_ms` anim 0: outliers (Tukey) 86
- pie `warm_start_wait_ms` anim 0: outliers (Tukey) 103
- tachyon `home_first_frame_ms` anim 0: outliers (Tukey) 79.1, 54.4
- tachyon `home_settled_ms` anim 0: outliers (Tukey) 74.0
- tachyon `hot_start_wait_ms` anim 0: outliers (Tukey) 59, 56
- tachyon `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 332.2, 306.2
- tachyon `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 317.2
- tachyon `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 758.9, 777.1
- tachyon `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 901.9
- tachyon `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1012.5
- tachyon `search_to_app_ms` anim 0: outliers (Tukey) 901.9
- tachyon `search_to_app_ms@q3` anim 0: outliers (Tukey) 1012.5
- tachyon `warm_start_total_ms` anim 0: outliers (Tukey) 86, 80
- ulauncher `hot_start_total_ms` anim 0: outliers (Tukey) 187, 186
- ulauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 205, 201
- ulauncher `search_decisive_input_to_frame_ms` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_decisive_input_to_frame_ms@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps` anim 0: 0 invalid, 15 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps@q2` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps@q3` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.jrpie.android.launcher)
