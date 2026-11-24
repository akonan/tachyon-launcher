# Launcher benchmark: session goal-final-kbd

- Device: sdk_gphone64_x86_64 API 36 `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`
- AVD: palma-api36, 4 cores, 3072 MB, GPU `swiftshader_indirect`, uptime at start 0.6 min
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 4.09, at end 2.22
- Harness revision `c1c93550670a2fce`, app set v5 (158 apps), plan {"anims": [0, 1], "metrics": ["search"], "n": {"search": 20}, "per_block": {"search": 4}, "rounds": 5}
- All 960 result rows from session `goal-final-kbd` (one boot `b48812f0`, one harness revision)
- Host load1 on result rows: median 2.1, p90 3.9, max 6.4; 0 of 960 rows above 10 (see the sensitivity table)
- Diagnostics: atrace `am wm gfx view input` -b 8192 KB; host regime H
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Search variants: q1-soft; default IME `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`; soft variant IME `com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | open: finger-down to keyboard ready 0x | open: finger-down to keyboard ready 1x | open: from end of gesture 0x | open: from end of gesture 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 5 | 5 | 211.5 [203.1-214.5] | 210.3 [208.4-215.1] | 79.3 [76.0-81.0] | 83.5 [78.6-86.7] | -71.3 | -66.3 | ok 20/20 | ok 20/20 | 701.6 | 699.1 |
| pie | 6 | 6 | 203.7 [200.3-211] | 229.2 [218.8-232.7] | 95.4 [91.2-98.1] | 325.4 [322.0-327.6] | 94.7 | 324.8 | ok 20/20 | ok 20/20 | 860.0 | 878.0 |
| kiss | 6 | 6 | 209.2 [203.8-211.5] | 226.5 [221.3-229.6] | 77.2 [75.1-80.2] | 276.3 [273.0-280.4] | 76.6 | 275.7 | ok 20/20 | ok 20/20 | 862.3 | 883.2 |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `dev.tachyon.launcher` | 0.1.0 | `351a80a8c446b8a6` | self-attested (C=US, O=Android, CN=Android Debug) | 665 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## Search: user steps until launch [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_user_steps@q1-soft`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=20) | **5** [5-5] (IQR 0, p90 5, n=20) |
| kiss | **6** [6-6] (IQR 0, p90 6, n=20) | **6** [6-6] (IQR 0, p90 6, n=20) |
| pie | **6** [6-6] (IQR 0, p90 6, n=20) | **6** [6-6] (IQR 0, p90 6, n=20) |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_decisive_input_to_frame_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **211.5** [203.1-214.5] (IQR 14.6, p90 218.1, n=20) | **210.3** [208.4-215.1] (IQR 8.1, p90 230.5, n=20) |
| kiss | **209.2** [203.8-211.5] (IQR 9.2, p90 217.3, n=20) | **226.5** [221.3-229.6] (IQR 8.9, p90 236.1, n=20) |
| pie | **203.7** [200.3-211] (IQR 11.5, p90 216.2, n=20) | **229.2** [218.8-232.7] (IQR 15.2, p90 239.1, n=20) |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_input_to_intent_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5.1** [4.9-5.9] (IQR 1.1, p90 7.1, n=20) | **5.4** [5.1-5.6] (IQR 0.6, p90 5.9, n=20) |
| kiss | **4.5** [4.2-4.8] (IQR 0.7, p90 5.3, n=20) | **4.5** [4.3-4.8] (IQR 0.5, p90 5.8, n=20) |
| pie | **4.2** [4.1-4.3] (IQR 0.3, p90 4.8, n=20) | **4.5** [4.2-4.7] (IQR 0.7, p90 5.0, n=20) |

## Search: finger-down of the open input to soft keyboard at rest (single-input opens) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_open_input_to_ready_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **79.3** [76.0-81.0] (IQR 5.5, p90 86.0, n=20) | **83.5** [78.6-86.7] (IQR 9.3, p90 89.5, n=20) |
| kiss | **77.2** [75.1-80.2] (IQR 7.4, p90 86.5, n=20) | **276.3** [273.0-280.4] (IQR 9.0, p90 283.0, n=20) |
| pie | **95.4** [91.2-98.1] (IQR 8.5, p90 99.2, n=20) | **325.4** [322.0-327.6] (IQR 7.2, p90 329.7, n=20) |

## Search: end of the open gesture to soft keyboard at rest (signed: negative = keyboard requested during the swipe; depends on the scripted swipe length, not comparable across launchers) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_open_to_ready_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **-71.3** [-74.1--69.0] (IQR 5.5, p90 -63.8, n=20) | **-66.3** [-71.6--63.7] (IQR 9.1, p90 -61.3, n=20) |
| kiss | **76.6** [74.6-79.5] (IQR 7.4, p90 86.0, n=20) | **275.7** [272.4-279.9] (IQR 9.2, p90 282.4, n=20) |
| pie | **94.7** [90.4-97.3] (IQR 8.6, p90 98.6, n=20) | **324.8** [321.3-326.8] (IQR 7.1, p90 328.9, n=20) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_to_app_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **701.6** [695.3-703.7] (IQR 9.9, p90 714.5, n=20) | **699.1** [696.0-705.1] (IQR 11.2, p90 719.7, n=20) |
| kiss | **862.3** [857.9-871.8] (IQR 16.4, p90 877.5, n=20) | **883.2** [878.4-887.8] (IQR 11.8, p90 893.3, n=20) |
| pie | **860.0** [852.6-864.3] (IQR 13.7, p90 868.4, n=20) | **878.0** [870.0-882.6] (IQR 16.8, p90 889.0, n=20) |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_to_app_ex_wait_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **701.6** [695.3-703.7] (IQR 9.9, p90 714.5, n=20) | **699.1** [696.0-705.1] (IQR 11.2, p90 719.7, n=20) |
| kiss | **862.3** [857.9-871.8] (IQR 16.4, p90 877.5, n=20) | **883.2** [878.4-887.8] (IQR 11.8, p90 893.3, n=20) |
| pie | **860.0** [852.6-864.3] (IQR 13.7, p90 868.4, n=20) | **878.0** [870.0-882.6] (IQR 16.8, p90 889.0, n=20) |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard] (`search_key_to_intent_ms@q1-soft`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **494.6** [493.4-499.7] (IQR 8.3, p90 507.1, n=20) | **494.2** [492.6-495.2] (IQR 3.1, p90 500.0, n=20) |
| kiss | **657.7** [655.6-660.9] (IQR 6.6, p90 667.6, n=20) | **661.4** [660.3-663.8] (IQR 4.2, p90 665.7, n=20) |
| pie | **655.7** [654.5-657.9] (IQR 4.1, p90 664.9, n=20) | **653.8** [653.0-655.1] (IQR 2.5, p90 655.9, n=20) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**Search: decisive input (last key/tap) to target first frame [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_decisive_input_to_frame_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | -2.3 [-8.0, +7.7] same | +16.2 [+8.2, +20.6] worse |
| pie | -7.8 [-12.4, +4.6] same | +18.9 [+7.9, +23.0] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_input_to_intent_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | -0.6 [-1.5, -0.3] better | -0.9 [-1.2, -0.5] better |
| pie | -0.9 [-1.7, -0.6] better | -0.8 [-1.3, -0.5] better |

**Search: finger-down of the open input to soft keyboard at rest (single-input opens) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_open_input_to_ready_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | -2.2 [-5.2, +2.6] same | +192.8 [+187.0, +198.8] worse |
| pie | +16.1 [+11.2, +20.6] worse | +241.9 [+236.9, +247.5] worse |

**Search: end of the open gesture to soft keyboard at rest (signed: negative = keyboard requested during the swipe; depends on the scripted swipe length, not comparable across launchers) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_open_to_ready_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | +147.9 [+144.8, +152.2] worse | +342.0 [+336.8, +348.3] worse |
| pie | +166.0 [+160.9, +170.0] worse | +391.1 [+386.4, +397.0] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**Search: decisive input (last key/tap) to target first frame [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_decisive_input_to_frame_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | -1.9 (-11.2..+4.4; slower in 2/5) mixed | +15.6 (+7.9..+23.4; slower in 5/5) consistent slower |
| pie | -2.7 (-9.0..-2.3; slower in 0/5) consistent faster | +16.5 (+7.8..+24.8; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_input_to_intent_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | -0.6 (-2.6..-0.2; slower in 0/5) consistent faster | -0.9 (-1.1..-0.6; slower in 0/5) consistent faster |
| pie | -1.2 (-2.3..-0.7; slower in 0/5) consistent faster | -0.9 (-1.0..-0.5; slower in 0/5) consistent faster |

**Search: finger-down of the open input to soft keyboard at rest (single-input opens) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_open_input_to_ready_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | +0.7 (-6.2..+9.2; slower in 3/5) mixed | +192.9 (+190.9..+194.4; slower in 5/5) consistent slower |
| pie | +17.4 (+13.7..+22.2; slower in 5/5) consistent slower | +243.2 (+234.6..+246.5; slower in 5/5) consistent slower |

**Search: end of the open gesture to soft keyboard at rest (signed: negative = keyboard requested during the swipe; depends on the scripted swipe length, not comparable across launchers) [q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias), soft keyboard]** (`search_open_to_ready_ms@q1-soft`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| kiss | +150.4 (+143.8..+158.8; slower in 5/5) consistent slower | +342.5 (+341.0..+343.9; slower in 5/5) consistent slower |
| pie | +166.4 (+163.2..+171.6; slower in 5/5) consistent slower | +392.6 (+384.6..+396.3; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| (no headline cell had rows above load 10) | | | | | |

## Failed, invalid and outlier runs (kept in the raw data)

- kiss `search_input_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 8.3, 6.3
- kiss `search_input_to_intent_ms@q1-soft` anim 1: outliers (Tukey) 5.7, 7.5, 6.5
- kiss `search_key_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 683.3, 845.9
- kiss `search_key_to_intent_ms@q1-soft` anim 1: outliers (Tukey) 672.9
- kiss `search_open_input_to_ready_ms@q1-soft` anim 0: outliers (Tukey) 140.5
- kiss `search_open_to_ready_ms@q1-soft` anim 0: outliers (Tukey) 138.8
- kiss `search_to_app_ex_wait_ms@q1-soft` anim 0: outliers (Tukey) 1059.4
- kiss `search_to_app_ms@q1-soft` anim 0: outliers (Tukey) 1059.4
- tachyon `search_decisive_input_to_frame_ms@q1-soft` anim 1: outliers (Tukey) 235.3, 244.9, 195.7, 230
- tachyon `search_input_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 8.6
- tachyon `search_key_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 528.9, 517.2
- tachyon `search_key_to_intent_ms@q1-soft` anim 1: outliers (Tukey) 505.2, 511.9
- tachyon `search_open_input_to_ready_ms@q1-soft` anim 0: outliers (Tukey) 89.9, 91.7, 63.3
- tachyon `search_open_to_ready_ms@q1-soft` anim 0: outliers (Tukey) -60.4, -58.6, -82.7, -86.4
- tachyon `search_to_app_ex_wait_ms@q1-soft` anim 0: outliers (Tukey) 747.6
- tachyon `search_to_app_ex_wait_ms@q1-soft` anim 1: outliers (Tukey) 735.0, 738.4
- tachyon `search_to_app_ms@q1-soft` anim 0: outliers (Tukey) 747.6
- tachyon `search_to_app_ms@q1-soft` anim 1: outliers (Tukey) 735.0, 738.4
- pie `search_decisive_input_to_frame_ms@q1-soft` anim 0: outliers (Tukey) 238.8
- pie `search_input_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 4.8, 4.9, 6.0, 3.5
- pie `search_key_to_intent_ms@q1-soft` anim 0: outliers (Tukey) 664.8, 675.0, 666.3
- pie `search_open_input_to_ready_ms@q1-soft` anim 1: outliers (Tukey) 287.0, 363.5
- pie `search_open_to_ready_ms@q1-soft` anim 1: outliers (Tukey) 286.5, 362.8
- pie `search_to_app_ex_wait_ms@q1-soft` anim 0: outliers (Tukey) 889.0
- pie `search_to_app_ms@q1-soft` anim 0: outliers (Tukey) 889.0
