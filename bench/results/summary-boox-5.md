# Launcher benchmark: session boox-5

- Device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`
- Real device (boox-palma2pro, e-ink (EPD)): 8 CPUs, SoC SM6350, battery 100%, uptime at start 4301.2 min; e-ink note: Boox Palma 2 Pro, AC power, Tachyon 0.2.2; search-only re-run on q4 'jasm' (no launcher built-in collides with it). Timings end at the Android frame, not the EPD panel update.
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 3.22, at end 2.36
- Harness revision `0e9e72f3d997bfec`, app set v5 (158 apps), plan {"anims": [0], "metrics": ["search"], "n": {"search": 15}, "per_block": {"search": 3}, "rounds": 5}
- All 840 result rows from session `boox-5` (one boot `c5b9396b`, one harness revision)
- Host load1 on result rows: median 2.6, p90 3.0, max 3.3; 0 of 840 rows above 10 (see the sensitivity table)
- Search: query `jasm` -> Jasmine Ledger, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q4, q1; default IME `com.onyx.latinime/.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)**

| launcher | steps 0x | decisive input to frame 0x | outcome 0x | first key to frame 0x (derived) |
| --- | --- | --- | --- | --- |
| ulauncher | 4 | 339.8 [317.2-375.5] | ok 5/5 | 787.2 |
| tachyon | 5 | 328.4 [299.5-343.8] | ok 5/5 | 896.7 |
| pie | 6 | 316.4 [307.1-363.5] | ok 5/5 | 1167.5 |
| kiss | 6 | 326.5 [316.1-359.4] | ok 5/5 | 1129.7 |
| lawnchair | 6 | 355.0 [330.5-375.7] | ok 5/5 | 1557.5 |
| kvaesitso | 6 | 394.2 [370.0-442.4] | ok 5/5 | 1398.4 |
| fossify | 7 | 342.9 [321.4-370.0] | ok 5/5 | 1633.5 |

**q4 'jasm' -> Jasmine Ledger (clean shared prefix)**

| launcher | steps 0x | decisive input to frame 0x | outcome 0x | first key to frame 0x (derived) |
| --- | --- | --- | --- | --- |
| tachyon | 5 | 312.0 [304.3-339.1] | ok 15/15 | 889.3 |
| ulauncher | 5 | 350.6 [340.2-375.4] | ok 15/15 | 1020.9 |
| kiss | 6 | 319 [309.6-336.6] | ok 15/15 | 1121.3 |
| pie | 6 | 334.0 [319.4-358.2] | ok 15/15 | 1173.1 |
| kvaesitso | 6 | 355.6 [334.5-380.8] | ok 13/15, no launch 2 | 1326.0 |
| lawnchair | 6 | 356.5 [349.2-400.5] | ok 15/15 | 1617.7 |
| fossify | (7, not reportable) | (335.8 [330.8-353.3], not reportable) | ok 10/15, no launch 5 | (1655.5, not reportable) |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `io.github.akonan.tachyon` | 0.2.2 | `bbbf1048cd4df013` | self-attested (CN=Tachyon Launcher) | 676 | speed-profile |
| kvaesitso | `de.mm20.launcher2.release` | 1.41.0-fdroid | `a83264c6fb437aad` | matches published | 11749 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |
| ulauncher | `de.jrpie.android.launcher` | 0.2.13 | `89079186536ac93b` | matches published | 3235 | speed-profile |
| fossify | `org.fossify.home` | 1.10.0 | `a603d3d510482fea` | matches published | 5892 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |
| lawnchair | `app.lawnchair` | 15.Beta 3 | `d4200d0985169fd7` | matches published | 12849 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## Search: user steps until launch [q1 'zeni'] (`search_user_steps`, steps)

| launcher | anim 0x |
| --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=5) |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=5) |
| pie | **6** [6-6] (IQR 0, p90 6, n=5) |
| ulauncher | **4** [4-4] (IQR 0, p90 4, n=5) |
| fossify | **7** [7-7] (IQR 0, p90 7, n=5) |
| kiss | **6** [6-6] (IQR 0, p90 6, n=5) |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=5) |

## Search: user steps until launch [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_user_steps@q4`, steps)

| launcher | anim 0x |
| --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=15) |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=13) +0 invalid/2 failed |
| pie | **6** [6-6] (IQR 0, p90 6, n=15) |
| ulauncher | **5** [5-5] (IQR 0, p90 5, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **7** [7-7] (IQR 0, p90 7, n=10) +0 invalid/5 failed |
| kiss | **6** [6-6] (IQR 0, p90 6, n=15) |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=15) |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni'] (`search_decisive_input_to_frame_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **328.4** [299.5-343.8] (IQR 27.3, p90 339.3, n=5) |
| kvaesitso | **394.2** [370.0-442.4] (IQR 28.3, p90 427.0, n=5) |
| pie | **316.4** [307.1-363.5] (IQR 6.9, p90 344.8, n=5) |
| ulauncher | **339.8** [317.2-375.5] (IQR 34.1, p90 372.1, n=5) |
| fossify | **342.9** [321.4-370.0] (IQR 24.9, p90 368.5, n=5) |
| kiss | **326.5** [316.1-359.4] (IQR 25.7, p90 353.9, n=5) |
| lawnchair | **355.0** [330.5-375.7] (IQR 7.7, p90 367.5, n=5) |

## Search: decisive input (last key/tap) to target first frame [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_decisive_input_to_frame_ms@q4`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **312.0** [304.3-339.1] (IQR 41.5, p90 375.2, n=15) |
| kvaesitso | **355.6** [334.5-380.8] (IQR 46.2, p90 394.7, n=13) +0 invalid/2 failed |
| pie | **334.0** [319.4-358.2] (IQR 29.6, p90 370.8, n=15) |
| ulauncher | **350.6** [340.2-375.4] (IQR 28.8, p90 379.8, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **335.8** [330.8-353.3] (IQR 15.9, p90 359.1, n=10) +0 invalid/5 failed |
| kiss | **319** [309.6-336.6] (IQR 27.1, p90 348.9, n=15) |
| lawnchair | **356.5** [349.2-400.5] (IQR 49.6, p90 409.2, n=15) |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni'] (`search_input_to_intent_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **24.3** [19.5-28.4] (IQR 1.2, p90 26.8, n=5) |
| kvaesitso | **32.9** [18.7-64.0] (IQR 33.9, p90 60.9, n=5) |
| pie | **19.2** [16.3-34.4] (IQR 1.6, p90 28.8, n=5) |
| ulauncher | **26.6** [25.2-53.8] (IQR 7.6, p90 45.5, n=5) |
| fossify | **47.9** [35.7-50.5] (IQR 8.4, p90 49.7, n=5) |
| kiss | **20.3** [18.4-21.9] (IQR 1.9, p90 21.5, n=5) |
| lawnchair | **49.1** [36.4-58.2] (IQR 4.7, p90 54.9, n=5) |

## Search: decisive input to launch intent (the launcher's own latency) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_input_to_intent_ms@q4`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **20.3** [19.6-21.5] (IQR 1.7, p90 22.9, n=15) |
| kvaesitso | **28.2** [25.0-34.8] (IQR 9.8, p90 42.0, n=13) +0 invalid/2 failed |
| pie | **20.2** [19.5-22.1] (IQR 2.7, p90 22.4, n=15) |
| ulauncher | **25.2** [24.1-26.6] (IQR 3.4, p90 31.2, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **42.9** [36.5-47.1] (IQR 9.1, p90 49.0, n=10) +0 invalid/5 failed |
| kiss | **21.1** [18.5-24.5] (IQR 5.4, p90 25.5, n=15) |
| lawnchair | **52.1** [46.9-52.8] (IQR 5.9, p90 62.0, n=15) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni'] (`search_to_app_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **896.7** [875.2-915] (IQR 38.2, p90 914.6, n=5) |
| kvaesitso | **1398.4** [1277.6-1479.7] (IQR 79.5, p90 1475.0, n=5) |
| pie | **1167.5** [1143.7-1221.0] (IQR 29.1, p90 1209, n=5) |
| ulauncher | **787.2** [763.9-839.5] (IQR 61.2, p90 835.4, n=5) |
| fossify | **1633.5** [1530.5-1726.5] (IQR 153.9, p90 1725.5, n=5) |
| kiss | **1129.7** [1101.9-1147.7] (IQR 33.2, p90 1144.5, n=5) |
| lawnchair | **1557.5** [1547.5-1619.1] (IQR 5.2, p90 1595.2, n=5) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_to_app_ms@q4`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **889.3** [877.9-921.6] (IQR 48.4, p90 943.9, n=15) |
| kvaesitso | **1326.0** [1297.6-1368.5] (IQR 70.9, p90 1432.8, n=13) +0 invalid/2 failed |
| pie | **1173.1** [1166.1-1196.8] (IQR 26.2, p90 1206.9, n=15) |
| ulauncher | **1020.9** [1006.9-1031.5] (IQR 29.9, p90 1041.6, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **1655.5** [1609.0-1714.2] (IQR 84.3, p90 1734.2, n=10) +0 invalid/5 failed |
| kiss | **1121.3** [1091.3-1140.2] (IQR 44.6, p90 1151.7, n=15) |
| lawnchair | **1617.7** [1561.0-1692.6] (IQR 117.5, p90 1741.9, n=15) |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni'] (`search_to_app_ex_wait_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **896.7** [875.2-915] (IQR 38.2, p90 914.6, n=5) |
| kvaesitso | **1398.4** [1277.6-1479.7] (IQR 79.5, p90 1475.0, n=5) |
| pie | **1167.5** [1143.7-1221.0] (IQR 29.1, p90 1209, n=5) |
| ulauncher | **787.2** [763.9-839.5] (IQR 61.2, p90 835.4, n=5) |
| fossify | **1333.5** [1230.5-1426.5] (IQR 153.9, p90 1425.5, n=5) |
| kiss | **1129.7** [1101.9-1147.7] (IQR 33.2, p90 1144.5, n=5) |
| lawnchair | **1257.5** [1247.5-1319.1] (IQR 5.2, p90 1295.2, n=5) |

## Search: first key to target first frame, scripted pauses removed (derived) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_to_app_ex_wait_ms@q4`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **889.3** [877.9-921.6] (IQR 48.4, p90 943.9, n=15) |
| kvaesitso | **1326.0** [1297.6-1368.5] (IQR 70.9, p90 1432.8, n=13) +0 invalid/2 failed |
| pie | **1173.1** [1166.1-1196.8] (IQR 26.2, p90 1206.9, n=15) |
| ulauncher | **1020.9** [1006.9-1031.5] (IQR 29.9, p90 1041.6, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **1355.5** [1309.0-1414.2] (IQR 84.3, p90 1434.2, n=10) +0 invalid/5 failed |
| kiss | **1121.3** [1091.3-1140.2] (IQR 44.6, p90 1151.7, n=15) |
| lawnchair | **1317.7** [1261.0-1392.6] (IQR 117.5, p90 1441.9, n=15) |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni'] (`search_key_to_intent_ms`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **596.8** [590.7-605.7] (IQR 4.0, p90 603.0, n=5) |
| kvaesitso | **1058.3** [924.2-1142.6] (IQR 145.5, p90 1133.6, n=5) |
| pie | **861.9** [855.5-931.4] (IQR 8.8, p90 906.9, n=5) |
| ulauncher | **473.9** [460.4-526.3] (IQR 14.8, p90 510.5, n=5) |
| fossify | **1347.8** [1211.0-1430.7] (IQR 141.6, p90 1422.0, n=5) |
| kiss | **809.0** [797.3-830.9] (IQR 20.6, p90 827.1, n=5) |
| lawnchair | **1258.3** [1249.0-1279.8] (IQR 19.0, p90 1276.8, n=5) |

## Search: first key to launch intent (derived: includes typing cadence) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)] (`search_key_to_intent_ms@q4`, ms)

| launcher | anim 0x |
| --- | --- |
| tachyon | **594.0** [585.4-604.2] (IQR 15.5, p90 608.5, n=15) |
| kvaesitso | **996.6** [970.6-1046.5] (IQR 75.9, p90 1107.6, n=13) +0 invalid/2 failed |
| pie | **862.5** [857.4-868.4] (IQR 12.8, p90 875.9, n=15) |
| ulauncher | **692.6** [666.8-709.8] (IQR 34.3, p90 718.8, n=15) |
| fossify | NOT REPORTABLE (10/15 ok): **1357.1** [1308.0-1420.3] (IQR 86.8, p90 1452.4, n=10) +0 invalid/5 failed |
| kiss | **807.0** [801.6-813.9] (IQR 11.4, p90 833.0, n=15) |
| lawnchair | **1279.8** [1264.0-1333.9] (IQR 86.4, p90 1396.8, n=15) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +65.9 [+37.6, +114.0] worse |
| pie | -12.0 [-27.4, +35.1] same |
| ulauncher | +11.4 [-11.2, +67.5] same |
| fossify | +14.6 [-7.0, +64.8] same |
| kiss | -1.9 [-17.3, +46.0] same |
| lawnchair | +26.6 [+2.1, +55.7] worse |

**Search: decisive input (last key/tap) to target first frame [q4 'jasm' -> Jasmine Ledger (clean shared prefix)]** (`search_decisive_input_to_frame_ms@q4`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +43.6 [+0.2, +69.1] worse |
| pie | +22.0 [-18.8, +40.6] same |
| ulauncher | +38.6 [+1.2, +53.7] worse |
| kiss | +7.0 [-27.3, +25.4] same |
| lawnchair | +44.5 [+11.5, +88.5] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +8.6 [-5.6, +39.7] same |
| pie | -5.1 [-9.3, +10.1] same |
| ulauncher | +2.3 [-1.9, +29.6] same |
| fossify | +23.7 [+11.4, +28.5] worse |
| kiss | -4.0 [-8.2, +0.8] same |
| lawnchair | +24.8 [+12.2, +33.9] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)]** (`search_input_to_intent_ms@q4`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.9 [+4.3, +14.7] worse |
| pie | -0.1 [-1.5, +2.0] same |
| ulauncher | +4.9 [+3.2, +6.6] worse |
| kiss | +0.8 [-1.9, +3.3] same |
| lawnchair | +31.8 [+26.7, +33.0] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +60.3 (+41.6..+137.2; slower in 5/5) consistent slower |
| pie | +10.5 (-26.9..+35.1; slower in 3/5) mixed |
| ulauncher | +23.2 (-15.2..+76.0; slower in 4/5) mixed |
| fossify | +26.2 (-11.1..+61.0; slower in 4/5) mixed |
| kiss | +13.0 (-24.0..+31.0; slower in 4/5) mixed |
| lawnchair | +26.6 (-1.9..+76.2; slower in 4/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q4 'jasm' -> Jasmine Ledger (clean shared prefix)]** (`search_decisive_input_to_frame_ms@q4`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +41.2 (-44.4..+72.7; slower in 4/5) mixed |
| pie | +26.2 (-59.6..+29.1; slower in 3/5) mixed |
| ulauncher | +27.7 (-21.0..+54.6; slower in 4/5) mixed |
| kiss | -7.9 (-69.4..+40.5; slower in 2/5) mixed |
| lawnchair | +59.5 (-28.3..+82.8; slower in 4/5) mixed |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +4.4 (-5.6..+40.9; slower in 3/5) mixed |
| pie | -3.2 (-5.4..+5.9; slower in 1/5) mixed |
| ulauncher | +1.2 (-1.9..+34.3; slower in 4/5) mixed |
| fossify | +24.2 (+11.4..+31.0; slower in 5/5) consistent slower |
| kiss | -5.2 (-8.2..+1.5; slower in 1/5) mixed |
| lawnchair | +21.1 (+13.4..+38.7; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q4 'jasm' -> Jasmine Ledger (clean shared prefix)]** (`search_input_to_intent_ms@q4`)

| launcher | anim 0x |
| --- | --- |
| kvaesitso | +7.9 (+4.4..+14.2; slower in 5/5) consistent slower |
| pie | -0.1 (-1.0..+0.5; slower in 2/5) mixed |
| ulauncher | +5.2 (+2.6..+5.8; slower in 5/5) consistent slower |
| kiss | +2.2 (-3.0..+4.0; slower in 3/5) mixed |
| lawnchair | +30.7 (+26.8..+34.7; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| (no headline cell had rows above load 10) | | | | | |

## Failed, invalid and outlier runs (kept in the raw data)

- fossify `search_decisive_input_to_frame_ms@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_input_to_intent_ms@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home) | outliers (Tukey) 62.5
- fossify `search_key_to_intent_ms@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ex_wait_ms@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_to_app_ms@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- fossify `search_user_steps@q4` anim 0: 0 invalid, 5 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=org.fossify.home)
- kiss `search_key_to_intent_ms@q4` anim 0: outliers (Tukey) 863.0, 832.6, 833.2
- kvaesitso `search_decisive_input_to_frame_ms@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release)
- kvaesitso `search_input_to_intent_ms@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release) | outliers (Tukey) 54.1
- kvaesitso `search_key_to_intent_ms@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release)
- kvaesitso `search_to_app_ex_wait_ms@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release) | outliers (Tukey) 1527.3
- kvaesitso `search_to_app_ms@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release) | outliers (Tukey) 1527.3
- kvaesitso `search_user_steps@q4` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (no launch; key=True start=False end=False; top=de.mm20.launcher2.release)
- lawnchair `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 330.5, 375.7
- lawnchair `search_input_to_intent_ms` anim 0: outliers (Tukey) 58.2, 36.4
- lawnchair `search_input_to_intent_ms@q4` anim 0: outliers (Tukey) 104.5, 66.4
- lawnchair `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1319.1
- lawnchair `search_to_app_ms` anim 0: outliers (Tukey) 1619.1
- pie `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 363.5
- pie `search_decisive_input_to_frame_ms@q4` anim 0: outliers (Tukey) 397.3
- pie `search_input_to_intent_ms` anim 0: outliers (Tukey) 16.3, 34.4
- pie `search_key_to_intent_ms` anim 0: outliers (Tukey) 931.4
- pie `search_key_to_intent_ms@q4` anim 0: outliers (Tukey) 888.1
- pie `search_to_app_ex_wait_ms@q4` anim 0: outliers (Tukey) 1255.0
- pie `search_to_app_ms@q4` anim 0: outliers (Tukey) 1255.0
- tachyon `search_decisive_input_to_frame_ms@q4` anim 0: outliers (Tukey) 427.2
- tachyon `search_input_to_intent_ms` anim 0: outliers (Tukey) 19.5, 28.4
- tachyon `search_input_to_intent_ms@q4` anim 0: outliers (Tukey) 24.6
- tachyon `search_key_to_intent_ms` anim 0: outliers (Tukey) 605.7
- tachyon `search_key_to_intent_ms@q4` anim 0: outliers (Tukey) 629.8
- ulauncher `search_input_to_intent_ms` anim 0: outliers (Tukey) 53.8
- ulauncher `search_input_to_intent_ms@q4` anim 0: outliers (Tukey) 34
- ulauncher `search_key_to_intent_ms` anim 0: outliers (Tukey) 526.3
- ulauncher `search_to_app_ex_wait_ms@q4` anim 0: outliers (Tukey) 956.8
- ulauncher `search_to_app_ms@q4` anim 0: outliers (Tukey) 956.8
