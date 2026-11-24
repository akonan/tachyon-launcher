# Launcher benchmark: session full-2

- Device: sdk_gphone64_x86_64 API 36 `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`
- AVD: palma-api36, 4 cores, 3072 MB, GPU `swiftshader_indirect`, uptime at start 0.9 min
- Host: AMD Ryzen 9 9900X 12-Core Processor (24 threads), load at start 8.00, at end 4.53
- Harness revision `9e4951498941d6e5`, app set v4 (153 apps), plan {"anims": [0, 1], "metrics": ["cold", "warm", "hot", "home", "search", "scroll", "memory", "footprint"], "n": {"cold": 30, "footprint": 1, "home": 30, "hot": 30, "memory": 3, "scroll": 10, "search": 20, "warm": 30}, "per_block": {"cold": 6, "home": 6, "hot": 6, "scroll": 2, "search": 4, "warm": 6}, "rounds": 5}
- All 15385 result rows from session `full-2` (one boot `51483910`, one harness revision)
- Host load1 on result rows: median 7.2, p90 12.8, max 103.9; 2835 of 15385 rows above 10 (see the sensitivity table)
- Search: query `zeni` -> Zenith Journal, 150 ms between keys; heavy app: com.android.settings (am start -a android.settings.SETTINGS)
- Re-classified on load by today's rules: 0 HOME rows with a non-hot launch kind -> `invalid`; 120 failed search rows (one per metric, 6 per attempt) with another app on top -> `wrong_app`; 0 wrong-app rows caused by the scripted Enter / IME action / result tap -> `wrong_on_submit`

## Headline

Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed (auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].

**q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| minimalsf | 1 | 1 | 396.2 [382.4-432.6] | 416.1 [397.0-461.3] | ok 20/20 | ok 20/20 | 396.2 | 420.8 |
| olauncher | 4 | 4 | 290.3 [278.7-305.6] | 376.3 [335.1-407.7] | ok 20/20 | ok 20/20 | 618.4 | 703.5 |
| ulauncher | 4 | 4 | 296.4 [280.0-305.5] | 333.1 [310.7-361.9] | ok 20/20 | ok 20/20 | 631.0 | 663.1 |
| lastlauncher | 4 | 4 | 325.5 [298.6-388.2] | 322.6 [298.9-360.8] | ok 20/20 | ok 20/20 | 653.5 | 658.4 |
| tachyon-gpu | 5 | 5 | 274.2 [262.1-321.9] | 313.0 [280.9-357.3] | ok 20/20 | ok 20/20 | 763.2 | 804.7 |
| tachyon | 5 | 5 | 284.2 [274.3-290.4] | 318.8 [293.9-358.8] | ok 20/20 | ok 20/20 | 772.3 | 808.0 |
| kiss | 6 | 6 | 277.7 [271.7-285.2] | 326.8 [315.7-380.7] | ok 20/20 | ok 20/20 | 933.3 | 1001.4 |
| pie | 6 | 6 | 282.3 [271.6-294.8] | 326.5 [310.9-377.3] | ok 19/20, no launch 1 | ok 20/20 | 939.0 | 981.5 |
| stock | 6 | 6 | 284.6 [280.1-317.5] | 342.3 [313.8-395.6] | ok 19/20, no launch 1 | ok 20/20 | 1254 | 1377.8 |
| lawnchair | 6 | 6 | 325.7 [294.5-360.3] | 348.1 [318.7-430.4] | ok 20/20 | ok 20/20 | 1287.2 | 1314.1 |
| kvaesitso | 6 | 6 | 333.7 [301.4-362.2] | 362.3 [347.9-415.6] | ok 20/20 | ok 20/20 | 1077.8 | 1079.4 |
| discreet | 7 | 7 | 288.7 [271.1-320.5] | 344.6 [315.0-372.9] | ok 20/20 | ok 20/20 | 940.3 | 1009.2 |
| mlauncher | 7 | 7 | 305.3 [287.4-322.7] | 335.2 [312.1-362.9] | ok 20/20 | ok 20/20 | 1276.8 | 1312.1 |
| fossify | 7 | 7 | 316.4 [290.5-363.7] | 340.5 [314.5-378.6] | ok 20/20 | ok 20/20 | 1352.2 | 1388.9 |

**q2 'sumo' -> Sumo Scores (shared prefix)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| minimalsf | 4 | 4 | 380.5 [361.9-443.8] | 430.1 [396.6-471.5] | ok 10/10 | ok 10/10 | 876.5 | 925.1 |
| ulauncher | 5 | 5 | 297.9 [280.3-323.2] | 326.9 [310.1-374.3] | ok 10/10 | ok 10/10 | 796.9 | 820.3 |
| olauncher | 5 | 5 | 299.2 [287.1-357.9] | 333.4 [319.9-375.3] | ok 10/10 | ok 10/10 | 797.9 | 824.6 |
| lastlauncher | 5 | 5 | 312.7 [295.6-354.3] | 333.7 [294-400.1] | ok 10/10 | ok 10/10 | 806.7 | 832.7 |
| tachyon | 6 | 6 | 271.0 [253.8-336.2] | 301.4 [271.4-366.9] | ok 10/10 | ok 10/10 | 927.5 | 969.6 |
| tachyon-gpu | 6 | 6 | 275.5 [249.5-319.7] | 332.1 [289.6-371.2] | ok 10/10 | ok 10/10 | 931.2 | 984.1 |
| kiss | 6 | 6 | 278.1 [255.1-340.1] | 318.6 [311.2-372.2] | ok 10/10 | ok 10/10 | 932.9 | 987.1 |
| stock | 6 | 6 | 289.5 [271.4-329.1] | 326.1 [303.4-421.1] | ok 8/10, no launch 2 | ok 10/10 | 1279.2 | 1415.1 |
| pie | 6 | 6 | 293.0 [261.8-308.7] | 322.9 [299.1-355.0] | ok 10/10 | ok 10/10 | 946.0 | 981.9 |
| lawnchair | 6 | 6 | 314.9 [278.5-408.9] | 336.5 [311.3-363.9] | ok 10/10 | ok 10/10 | 1291.7 | 1306.6 |
| kvaesitso | 6 | 6 | 315.4 [295.6-335.8] | 334.8 [314.2-351.8] | ok 10/10 | ok 10/10 | 1049.1 | 1026.2 |
| fossify | 7 | 7 | 293.4 [279.5-310.9] | 328.6 [305.5-410.1] | ok 10/10 | ok 10/10 | 1330.4 | 1364.8 |
| discreet | 7 | 7 | 294.2 [266.0-378.9] | 351.4 [331.6-412.8] | ok 10/10 | ok 10/10 | 947.4 | 1031.0 |
| mlauncher | 7 | 7 | 297.9 [280.3-336.4] | 330.4 [290.0-341.7] | ok 10/10 | ok 10/10 | 1269.5 | 1299.3 |

**q3 'orre' -> Quiet Orrery (second word)**

| launcher | steps 0x | steps 1x | decisive input to frame 0x | decisive input to frame 1x | outcome 0x | outcome 1x | first key to frame 0x (derived) | first key to frame 1x (derived) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon-gpu | 6 | 6 | 282.0 [266.9-329.9] | 366.9 [274.8-426.6] | ok 10/10 | ok 10/10 | 934.1 | 1029.7 |
| pie | 6 | 6 | 285.0 [273.9-305.2] | 355.4 [326.7-429.4] | ok 10/10 | ok 10/10 | 938.1 | 1011.8 |
| kiss | 6 | 6 | 288.6 [274.6-318.1] | 341.2 [322.5-374.8] | ok 10/10 | ok 10/10 | 944.2 | 1011.8 |
| lawnchair | 6 | 6 | 290.9 [283.8-346.5] | 341.2 [313.5-387.0] | ok 10/10 | ok 10/10 | 1253.6 | 1308.4 |
| tachyon | 6 | 6 | 303.3 [270.8-335.8] | 305.9 [284.0-342.3] | ok 10/10 | ok 10/10 | 954.8 | 962.4 |
| stock | 6 | 6 | 305.1 [291.0-317.8] | 333.8 [310.3-387.0] | ok 9/10, no launch 1 | ok 10/10 | 1271.9 | 1328.2 |
| kvaesitso | 6 | 6 | 312.2 [276.1-362.9] | 356.2 [317.1-476.6] | ok 10/10 | ok 10/10 | 1052.5 | 1069.6 |
| fossify | 7 | 7 | 281.6 [274.8-342.2] | 344.7 [322.4-451.9] | ok 10/10 | ok 10/10 | 1325.8 | 1386.1 |
| mlauncher | 7 | 7 | 309.3 [273.0-341.4] | 331.2 [302.0-379.5] | ok 10/10 | ok 10/10 | 1267.3 | 1290.8 |
| olauncher | - | - | - | - | ok 0/10, no launch 10 | ok 0/10, no launch 10 | - | - |
| discreet | - | - | - | - | ok 0/10, no launch 10 | ok 0/10, no launch 10 | - | - |
| ulauncher | - | - | - | - | ok 0/10, no launch 10 | ok 0/10, no launch 10 | - | - |
| lastlauncher | - | - | - | - | ok 0/10, no launch 10 | ok 0/10, no launch 10 | - | - |
| minimalsf | - | - | - | - | ok 0/10, **WRONG APP 10** (bench.stub.s053) | ok 0/10, **WRONG APP 10** (bench.stub.s053) | - | - |

**HOME first frame (hot returns only): tie groups**

- anim 0x: **A**: discreet 20.1 (p90 32.4), minimalsf 21.4 (p90 28.6), stock 21.6 (p90 29.5), pie 21.7 (p90 31.7), olauncher 22.5 (p90 30.0), tachyon 23.0 (p90 27.1), ulauncher 23.1 (p90 32.7), lawnchair 23.6 (p90 28.7), tachyon-gpu 24.7 (p90 35.1); **B**: kiss 26.0 (p90 34.5), mlauncher 26.1 (p90 34.7), fossify 27.7 (p90 43.3); **C**: kvaesitso 35.6 (p90 41.7); **D**: lastlauncher 42.0 (p90 53.2)
- anim 1x: **A**: tachyon 18.8 (p90 27.4), tachyon-gpu 19.7 (p90 29.6), stock 20.7 (p90 30.4), ulauncher 21.2 (p90 34.0), lawnchair 21.5 (p90 27.3), discreet 21.9 (p90 34.0), minimalsf 22.7 (p90 28.0), pie 23.9 (p90 32.9), mlauncher 25.0 (p90 36.6); **B**: kvaesitso 22.1 (p90 30.0); **C**: olauncher 23.0 (p90 30.3), kiss 24.9 (p90 31.7); **D**: fossify 26.3 (p90 37.7); **E**: lastlauncher 45.4 (p90 83.1)


## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)

Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: `resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect 80 % of the time. Only rows with system launch kind `hot` count (a warm or cold return is `invalid`). Rows recorded with host load1 above the HOME load gate (4) are flagged; `median <= gate` repeats the median without them.

**`home_first_frame_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | discreet | **20.1** [18.5-22.9] | leader | - | 32.4 | 30 | 0 | 30 | - |
|  | minimalsf | **21.4** [17.9-24.1] | +1.3 [-5.8, +5.8] | 5.8 | 28.6 | 30 | 0 | 30 | - |
|  | stock | **21.6** [20.6-25.6] | +1.5 [-4.0, +7.9] | 6.0 | 29.5 | 30 | 0 | 30 | - |
|  | pie | **21.7** [18.3-24.3] | +1.6 [-2.3, +6.0] | 4.2 | 31.7 | 30 | 0 | 30 | - |
|  | olauncher | **22.5** [17.5-24.2] | +2.4 [-3.8, +5.9] | 4.8 | 30.0 | 30 | 0 | 30 | - |
|  | tachyon | **23.0** [20.0-24.8] | +2.9 [-4.3, +6.8] | 5.6 | 27.1 | 30 | 0 | 30 | - |
|  | ulauncher | **23.1** [20.5-25.1] | +3.0 [-0.4, +4.7] | 2.6 | 32.7 | 30 | 0 | 30 | - |
|  | lawnchair | **23.6** [21.6-26.1] | +3.5 [-2.0, +6.2] | 4.1 | 28.7 | 30 | 0 | 30 | - |
|  | tachyon-gpu | **24.7** [21.7-26.7] | +4.6 [-1.8, +8.0] | 4.9 | 35.1 | 30 | 0 | 18 | 20.9 (12) |
| B | kiss | **26.0** [22.7-27.9] | leader | - | 34.5 | 30 | 0 | 28 | 22.2 (2) |
|  | mlauncher | **26.1** [24.4-29.4] | +0.1 [-1.6, +2.8] | 2.2 | 34.7 | 30 | 0 | 30 | - |
|  | fossify | **27.7** [25.3-30.0] | +1.7 [-2.2, +4.4] | 3.3 | 43.3 | 30 | 0 | 30 | - |
| C | kvaesitso | **35.6** [33.7-37.7] | leader | - | 41.7 | 30 | 0 | 30 | - |
| D | lastlauncher | **42.0** [40.9-44.7] | leader | - | 53.2 | 30 | 0 | 30 | - |

**`home_first_frame_ms`, anim 1x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | tachyon | **18.8** [17.8-22.4] | leader | - | 27.4 | 30 | 0 | 30 | - |
|  | tachyon-gpu | **19.7** [18.1-21.3] | +0.8 [-3.2, +3.3] | 3.3 | 29.6 | 30 | 0 | 30 | - |
|  | stock | **20.7** [18.6-23.6] | +1.9 [-2.9, +4.8] | 3.8 | 30.4 | 30 | 0 | 30 | - |
|  | ulauncher | **21.2** [17.9-26.6] | +2.4 [-3.4, +5.3] | 4.4 | 34.0 | 30 | 0 | 30 | - |
|  | lawnchair | **21.5** [19.3-24.0] | +2.6 [-1.5, +4.3] | 2.9 | 27.3 | 30 | 0 | 30 | - |
|  | discreet | **21.9** [17.6-24.9] | +3.1 [-4.0, +6.1] | 5.1 | 34.0 | 30 | 0 | 30 | - |
|  | minimalsf | **22.7** [20.7-25.2] | +3.9 [-0.1, +7.3] | 3.7 | 28.0 | 30 | 0 | 30 | - |
|  | pie | **23.9** [18.3-26.3] | +5.1 [-2.3, +7.0] | 4.7 | 32.9 | 30 | 0 | 30 | - |
|  | mlauncher | **25.0** [21.1-28.5] | +6.1 [-0.8, +9.0] | 4.9 | 36.6 | 30 | 0 | 30 | - |
| B | kvaesitso | **22.1** [20.7-24.7] | leader | - | 30.0 | 30 | 0 | 30 | - |
| C | olauncher | **23.0** [21.1-24.6] | leader | - | 30.3 | 30 | 0 | 30 | - |
|  | kiss | **24.9** [21.9-27.4] | +1.9 [-0.7, +5.6] | 3.2 | 31.7 | 30 | 0 | 30 | - |
| D | fossify | **26.3** [24.4-29.3] | leader | - | 37.7 | 30 | 0 | 30 | - |
| E | lastlauncher | **45.4** [42.3-50.2] | leader | - | 83.1 | 30 | 0 | 30 | - |

**`home_settled_ms`, anim 0x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | discreet | **31.8** [30.0-35.2] | leader | - | 40.6 | 30 | 0 | 30 | - |
|  | olauncher | **32.7** [28.9-35.3] | +0.9 [-4.0, +3.7] | 3.8 | 38.4 | 30 | 0 | 30 | - |
|  | stock | **32.9** [30.3-36.0] | +1.0 [-5.2, +6.9] | 6.1 | 42.2 | 30 | 0 | 30 | - |
|  | minimalsf | **33.3** [30.6-36.4] | +1.5 [-4.8, +5.8] | 5.3 | 39.8 | 30 | 0 | 30 | - |
|  | lawnchair | **33.6** [31.0-37.1] | +1.8 [-3.1, +3.8] | 3.5 | 39.3 | 30 | 0 | 30 | - |
|  | tachyon-gpu | **33.7** [30.9-35.6] | +1.9 [-3.0, +5.1] | 4.1 | 51.3 | 30 | 0 | 18 | 30.9 (12) |
|  | ulauncher | **33.8** [31.2-35.6] | +2.0 [-2.1, +2.3] | 2.2 | 40.2 | 30 | 0 | 30 | - |
|  | tachyon | **33.8** [31.0-34.9] | +2.0 [-5.0, +4.9] | 5.0 | 37.3 | 30 | 0 | 30 | - |
|  | pie | **33.9** [30.6-36.2] | +2.1 [-2.2, +3.4] | 2.8 | 41.5 | 30 | 0 | 30 | - |
|  | kiss | **35.2** [31.8-37.9] | +3.4 [-2.6, +7.0] | 4.8 | 40.2 | 30 | 0 | 28 | 30.3 (2) |
|  | mlauncher | **37.1** [35.4-40.9] | +5.3 [-0.1, +8.1] | 4.1 | 45.1 | 30 | 0 | 30 | - |
| B | fossify | **42.1** [37.4-48.9] | leader | - | 58.1 | 30 | 0 | 30 | - |
| C | kvaesitso | **51.0** [49.0-54.4] | leader | - | 57.5 | 30 | 0 | 30 | - |
|  | lastlauncher | **56.3** [53.3-59.4] | +5.3 [-0.6, +11.0] | 5.8 | 64.2 | 30 | 0 | 30 | - |

**`home_settled_ms`, anim 1x**

| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| A | lawnchair | **263.2** [262.1-266.4] | leader | - | 269.9 | 30 | 0 | 30 | - |
|  | kvaesitso | **264.1** [261.4-266.9] | +0.9 [-2.6, +2.1] | 2.4 | 271.7 | 30 | 0 | 30 | - |
|  | ulauncher | **265.0** [260.9-270.6] | +1.8 [-1.9, +3.9] | 2.9 | 273.9 | 30 | 0 | 30 | - |
|  | mlauncher | **266.5** [263.1-271.4] | +3.3 [-2.0, +8.5] | 5.2 | 274.5 | 30 | 0 | 30 | - |
|  | discreet | **266.9** [261.9-269.3] | +3.7 [-0.3, +5.4] | 2.9 | 273.5 | 30 | 0 | 30 | - |
|  | pie | **268.1** [262.8-270.4] | +4.9 [-1.6, +5.9] | 3.8 | 273.3 | 30 | 0 | 30 | - |
| B | olauncher | **266.4** [263.9-267.2] | leader | - | 272.1 | 30 | 0 | 30 | - |
|  | kiss | **268.8** [265.3-270.4] | +2.4 [-0.7, +4.8] | 2.8 | 272.7 | 30 | 0 | 30 | - |
| C | fossify | **274.2** [265.6-280.6] | leader | - | 290.1 | 30 | 0 | 30 | - |
| D | stock | **378.5** [375.4-383.5] | leader | - | 391.2 | 30 | 0 | 30 | - |
| E | tachyon-gpu | **529.3** [528.4-530.6] | leader | - | 537.8 | 30 | 0 | 30 | - |
|  | tachyon | **530.3** [528.9-533.7] | +1.0 [-0.9, +4.5] | 2.7 | 537.8 | 30 | 0 | 30 | - |
| F | minimalsf | **534.0** [531.2-536.1] | leader | - | 538.3 | 30 | 0 | 30 | - |
| G | lastlauncher | **553.1** [551.5-560.5] | leader | - | 598.6 | 30 | 0 | 30 | - |

## Launchers

| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |
| --- | --- | --- | --- | --- | --- | --- |
| tachyon | `dev.tachyon.launcher` | 0.1.0 | `f78aacc830a9a0b5` | self-attested (C=US, O=Android, CN=Android Debug) | 608 | speed-profile |
| tachyon-gpu | `dev.tachyon.launcher` | 0.1.0 | `f78aacc830a9a0b5` | self-attested (C=US, O=Android, CN=Android Debug) | 608 | speed-profile |
| stock | `com.google.android.apps.nexuslauncher` | 16 | `6a117bbd46a46aec` | system image, no published reference (cert `4b4d9abde8f3d698`) | None | speed-profile |
| olauncher | `app.olauncher` | v6.10.27 | `27d0291028706525` | matches published | 2169 | speed-profile |
| kiss | `fr.neamar.kiss` | 3.26.0 | `da6ab0b1219ad3b5` | matches published | 1881 | speed-profile |
| pie | `de.markusfisch.android.pielauncher` | 1.28.0 | `3acf1417b4cfa73b` | matches published | None | speed-profile |
| discreet | `com.vincent_falzon.discreetlauncher` | v7.8.4 | `d5aacf3d66f6b12b` | matches published | 1584 | speed-profile |
| mlauncher | `app.mlauncher` | 1.12.2 Build 0 | `437740f419b6565e` | matches published | 9189 | speed-profile |
| ulauncher | `de.jrpie.android.launcher` | 0.2.13 | `89079186536ac93b` | matches published | 3235 | speed-profile |
| lastlauncher | `nl.bw20.last_launcher` | 1.5.0 | `5bcadb23383c0989` | matches published | 167 | speed-profile |
| minimalsf | `io.github.dhiraj_j_s.minimalsf` | 1.3.2 | `a42a812424d6364b` | matches published | 1494 | speed-profile |
| kvaesitso | `de.mm20.launcher2.release` | 1.41.0-fdroid | `a83264c6fb437aad` | matches published | 11749 | speed-profile |
| fossify | `org.fossify.home` | 1.10.0 | `a603d3d510482fea` | matches published | 5892 | speed-profile |
| lawnchair | `app.lawnchair` | 15.Beta 3 | `d4200d0985169fd7` | matches published | 12849 | speed-profile |

Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. `n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. A cell marked **NOT REPORTABLE** had fewer than 80% successful attempts: its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are recorded with status `warmup` and are not in the statistics.

## HOME from app: key to launcher first frame (`home_first_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **23.0** [20.0-24.8] (IQR 9.1, p90 27.1, n=30) | **18.8** [17.8-22.4] (IQR 7.0, p90 27.4, n=30) |
| tachyon-gpu | **24.7** [21.7-26.7] (IQR 7.0, p90 35.1, n=30) | **19.7** [18.1-21.3] (IQR 5.3, p90 29.6, n=30) |
| stock | **21.6** [20.6-25.6] (IQR 8.5, p90 29.5, n=30) | **20.7** [18.6-23.6] (IQR 7.5, p90 30.4, n=30) |
| olauncher | **22.5** [17.5-24.2] (IQR 10.6, p90 30.0, n=30) | **23.0** [21.1-24.6] (IQR 6.5, p90 30.3, n=30) |
| kiss | **26.0** [22.7-27.9] (IQR 7.6, p90 34.5, n=30) | **24.9** [21.9-27.4] (IQR 7.9, p90 31.7, n=30) |
| pie | **21.7** [18.3-24.3] (IQR 9.7, p90 31.7, n=30) | **23.9** [18.3-26.3] (IQR 9.7, p90 32.9, n=30) |
| discreet | **20.1** [18.5-22.9] (IQR 7.6, p90 32.4, n=30) | **21.9** [17.6-24.9] (IQR 12.8, p90 34.0, n=30) |
| mlauncher | **26.1** [24.4-29.4] (IQR 7.4, p90 34.7, n=30) | **25.0** [21.1-28.5] (IQR 12.1, p90 36.6, n=30) |
| ulauncher | **23.1** [20.5-25.1] (IQR 6.8, p90 32.7, n=30) | **21.2** [17.9-26.6] (IQR 11.2, p90 34.0, n=30) |
| lastlauncher | **42.0** [40.9-44.7] (IQR 5.4, p90 53.2, n=30) | **45.4** [42.3-50.2] (IQR 14.9, p90 83.1, n=30) |
| minimalsf | **21.4** [17.9-24.1] (IQR 10.3, p90 28.6, n=30) | **22.7** [20.7-25.2] (IQR 8.0, p90 28.0, n=30) |
| kvaesitso | **35.6** [33.7-37.7] (IQR 5.8, p90 41.7, n=30) | **22.1** [20.7-24.7] (IQR 5.5, p90 30.0, n=30) |
| fossify | **27.7** [25.3-30.0] (IQR 7.7, p90 43.3, n=30) | **26.3** [24.4-29.3] (IQR 9.8, p90 37.7, n=30) |
| lawnchair | **23.6** [21.6-26.1] (IQR 6.2, p90 28.7, n=30) | **21.5** [19.3-24.0] (IQR 5.6, p90 27.3, n=30) |

## HOME from app: key to transition finished (`home_settled_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **33.8** [31.0-34.9] (IQR 7.4, p90 37.3, n=30) | **530.3** [528.9-533.7] (IQR 6.8, p90 537.8, n=30) |
| tachyon-gpu | **33.7** [30.9-35.6] (IQR 7.4, p90 51.3, n=30) | **529.3** [528.4-530.6] (IQR 6.9, p90 537.8, n=30) |
| stock | **32.9** [30.3-36.0] (IQR 7.9, p90 42.2, n=30) | **378.5** [375.4-383.5] (IQR 10.6, p90 391.2, n=30) |
| olauncher | **32.7** [28.9-35.3] (IQR 9.6, p90 38.4, n=30) | **266.4** [263.9-267.2] (IQR 6.7, p90 272.1, n=30) |
| kiss | **35.2** [31.8-37.9] (IQR 7.8, p90 40.2, n=30) | **268.8** [265.3-270.4] (IQR 6.5, p90 272.7, n=30) |
| pie | **33.9** [30.6-36.2] (IQR 9.1, p90 41.5, n=30) | **268.1** [262.8-270.4] (IQR 9.6, p90 273.3, n=30) |
| discreet | **31.8** [30.0-35.2] (IQR 8.1, p90 40.6, n=30) | **266.9** [261.9-269.3] (IQR 11.5, p90 273.5, n=30) |
| mlauncher | **37.1** [35.4-40.9] (IQR 7.7, p90 45.1, n=30) | **266.5** [263.1-271.4] (IQR 10.0, p90 274.5, n=30) |
| ulauncher | **33.8** [31.2-35.6] (IQR 7.6, p90 40.2, n=30) | **265.0** [260.9-270.6] (IQR 11.6, p90 273.9, n=30) |
| lastlauncher | **56.3** [53.3-59.4] (IQR 9.0, p90 64.2, n=30) | **553.1** [551.5-560.5] (IQR 11.9, p90 598.6, n=30) |
| minimalsf | **33.3** [30.6-36.4] (IQR 7.8, p90 39.8, n=30) | **534.0** [531.2-536.1] (IQR 6.8, p90 538.3, n=30) |
| kvaesitso | **51.0** [49.0-54.4] (IQR 8.3, p90 57.5, n=30) | **264.1** [261.4-266.9] (IQR 7.6, p90 271.7, n=30) |
| fossify | **42.1** [37.4-48.9] (IQR 18.3, p90 58.1, n=30) | **274.2** [265.6-280.6] (IQR 19.7, p90 290.1, n=30) |
| lawnchair | **33.6** [31.0-37.1] (IQR 7.7, p90 39.3, n=30) | **263.2** [262.1-266.4] (IQR 5.2, p90 269.9, n=30) |

## Cold start (am start -W TotalTime) (`cold_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **139** [133-145.5] (IQR 27, p90 217.7, n=30) | **152.5** [144-156] (IQR 32.2, p90 434.1, n=30) |
| tachyon-gpu | **533** [495.5-583.5] (IQR 156.5, p90 728.4, n=30) | **633** [564-652.5] (IQR 122.8, p90 751, n=30) |
| stock | no valid runs: 28 invalid, 2 failed (LaunchState=WARM, expected COLD; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: ti); median of the invalid runs 1126.5 | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 1327 |
| olauncher | **242.5** [229.5-257] (IQR 41, p90 270.6, n=30) | **261** [246.5-271] (IQR 33.5, p90 349.9, n=30) |
| kiss | NOT REPORTABLE (19/30 ok): **355** [330-388] (IQR 78.5, p90 451.6, n=19) +0 invalid/11 failed | NOT REPORTABLE (22/30 ok): **360** [324-394] (IQR 94, p90 454.6, n=22) +0 invalid/8 failed |
| pie | **230.5** [223-249.5] (IQR 41.2, p90 286.3, n=30) | **258** [228.5-289] (IQR 77, p90 343.6, n=30) |
| discreet | **380.5** [353-403.5] (IQR 62.2, p90 452.4, n=30) | **389** [384-407] (IQR 43.8, p90 473.4, n=30) |
| mlauncher | **378** [367.5-417.5] (IQR 89, p90 575.3, n=30) | **411** [382-442] (IQR 105, p90 660.0, n=30) |
| ulauncher | **259.5** [247-287] (IQR 60.5, p90 352.7, n=30) | **275.5** [261.5-291.5] (IQR 35.2, p90 331.2, n=30) |
| lastlauncher | **817** [803.5-829.5] (IQR 65.2, p90 958.0, n=30) | **826** [807-904] (IQR 130.5, p90 5622.0, n=30) |
| minimalsf | **351.5** [337-375.5] (IQR 63.5, p90 452.2, n=30) | **385** [370.5-432] (IQR 77.5, p90 538.2, n=30) |
| kvaesitso | **201.5** [195-227] (IQR 45.5, p90 298.0, n=30) | **224.5** [206.5-243.5] (IQR 48.5, p90 548.6, n=30) |
| fossify | **301** [290-345] (IQR 78.2, p90 491.1, n=30) | **327** [307-350.5] (IQR 71, p90 546.1, n=30) |
| lawnchair | **818** [781-885.5] (IQR 150, p90 998.6, n=30) | **920.5** [850-981.5] (IQR 196.5, p90 1426.9, n=30) |

## Cold start (am start -W WaitTime) (`cold_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **142** [135-150.5] (IQR 27, p90 220.5, n=30) | **155.5** [147-158] (IQR 32.8, p90 436.3, n=30) |
| tachyon-gpu | **535.5** [498.5-585] (IQR 154.8, p90 730.7, n=30) | **635** [570.5-654] (IQR 122.8, p90 752.3, n=30) |
| stock | no valid runs: 28 invalid, 2 failed (LaunchState=WARM, expected COLD; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: ti); median of the invalid runs 1128.5 | no valid runs: 30 invalid, 0 failed (LaunchState=WARM, expected COLD); median of the invalid runs 1329.5 |
| olauncher | **245** [231.5-260] (IQR 39.2, p90 275.3, n=30) | **263** [249-273] (IQR 35.2, p90 353.1, n=30) |
| kiss | NOT REPORTABLE (19/30 ok): **357** [332-390] (IQR 79, p90 452.8, n=19) +0 invalid/11 failed | NOT REPORTABLE (22/30 ok): **361** [325.5-395] (IQR 94, p90 463.1, n=22) +0 invalid/8 failed |
| pie | **244** [235-260] (IQR 41.2, p90 314.3, n=30) | **271.5** [239.5-306.5] (IQR 77.5, p90 375.4, n=30) |
| discreet | **383.5** [357-407] (IQR 62.5, p90 455.4, n=30) | **392.5** [388-410.5] (IQR 43.5, p90 480.1, n=30) |
| mlauncher | **380.5** [370.5-420.5] (IQR 88, p90 577.2, n=30) | **413** [384.5-444] (IQR 103.2, p90 661.0, n=30) |
| ulauncher | **271.5** [259.5-302.5] (IQR 59.2, p90 374.4, n=30) | **286.5** [277.5-301] (IQR 29.8, p90 341.3, n=30) |
| lastlauncher | **826** [813.5-839] (IQR 67.8, p90 965.6, n=30) | **835** [817.5-912] (IQR 127.2, p90 5632.8, n=30) |
| minimalsf | **355.5** [341-377.5] (IQR 61.5, p90 457.7, n=30) | **388** [374.5-437.5] (IQR 81.2, p90 547.8, n=30) |
| kvaesitso | **217.5** [211.5-240.5] (IQR 47.5, p90 315.6, n=30) | **243** [223-254.5] (IQR 46.5, p90 560.5, n=30) |
| fossify | **302.5** [292-348.5] (IQR 76.5, p90 495.8, n=30) | **331.5** [310-355.5] (IQR 68.8, p90 561.6, n=30) |
| lawnchair | **822** [785-886.5] (IQR 151.8, p90 1010.6, n=30) | **924** [853-983.5] (IQR 197.2, p90 1430.9, n=30) |

## Warm start, activity re-created (TotalTime) (`warm_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **27.5** [23-29] (IQR 10.5, p90 35, n=30) | **25.5** [24-28] (IQR 7.5, p90 34, n=30) |
| tachyon-gpu | **30** [26-32.5] (IQR 9.8, p90 35, n=30) | **31** [27.5-34] (IQR 8.8, p90 42.0, n=30) |
| stock | **58.5** [55-62] (IQR 7.8, p90 66.5, n=30) | **58.5** [54.5-60] (IQR 11.8, p90 67.2, n=30) |
| olauncher | **27** [24.5-28] (IQR 5.5, p90 30, n=30) | **27.5** [26-29.5] (IQR 4.8, p90 32.2, n=30) |
| kiss | **30** [28.5-31] (IQR 5.8, p90 33.1, n=30) | **27** [25-28] (IQR 6.5, p90 34, n=30) |
| pie | **25.5** [21.5-28] (IQR 7.8, p90 30.1, n=30) | **24** [20-28] (IQR 9.8, p90 29.3, n=30) |
| discreet | **25** [22-28.5] (IQR 7.8, p90 31, n=30) | **25.5** [22.5-27] (IQR 5.8, p90 33.1, n=30) |
| mlauncher | **34** [32.5-36.5] (IQR 5, p90 41.5, n=30) | **32.5** [31-33] (IQR 3, p90 36.1, n=30) |
| ulauncher | **25** [22-29] (IQR 9, p90 31.1, n=30) | **22.5** [20-24] (IQR 5, p90 26.1, n=30) |
| lastlauncher | **435.5** [413-552.5] (IQR 176, p90 792.4, n=30) | **538.5** [427-616] (IQR 259.8, p90 848.8, n=30) |
| minimalsf | **23.5** [22-26] (IQR 6, p90 29.1, n=30) | **22.5** [21-24] (IQR 5.8, p90 29, n=30) |
| kvaesitso | **27** [26-28.5] (IQR 4, p90 31.5, n=30) | **26** [25-28] (IQR 4.8, p90 30, n=30) |
| fossify | **33** [32-34.5] (IQR 5.8, p90 40, n=30) | **35** [32.5-37] (IQR 9.2, p90 59.6, n=30) |
| lawnchair | **116.5** [112.5-122] (IQR 14.8, p90 141.2, n=30) | **116** [112-119] (IQR 9.8, p90 129, n=30) |

## Warm start, activity re-created (WaitTime) (`warm_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **32** [28.5-35] (IQR 10, p90 40.1, n=30) | **30** [28.5-32.5] (IQR 7.5, p90 39.2, n=30) |
| tachyon-gpu | **35** [30-37] (IQR 9, p90 41.2, n=30) | **38** [34-40] (IQR 10, p90 52.5, n=30) |
| stock | **67** [62-69.5] (IQR 11.2, p90 79.3, n=30) | **66** [63-69] (IQR 11.2, p90 80.1, n=30) |
| olauncher | **32.5** [31-34] (IQR 5.5, p90 35.1, n=30) | **33.5** [32-35] (IQR 5, p90 39.3, n=30) |
| kiss | **36** [34-38] (IQR 7, p90 44, n=30) | **34** [33-35.5] (IQR 3.8, p90 42, n=30) |
| pie | **30.5** [28-32] (IQR 5.8, p90 36, n=30) | **32** [29-33.5] (IQR 6.8, p90 45.2, n=30) |
| discreet | **30.5** [27.5-33.5] (IQR 8, p90 36.1, n=30) | **31** [29.5-32] (IQR 4, p90 39, n=30) |
| mlauncher | **44** [40-44.5] (IQR 7.8, p90 56.7, n=30) | **38** [36-40.5] (IQR 5.8, p90 46, n=30) |
| ulauncher | **29** [27-34] (IQR 9.8, p90 38, n=30) | **27.5** [26-29.5] (IQR 5, p90 33.1, n=30) |
| lastlauncher | **441.5** [420-559] (IQR 185.5, p90 804.5, n=30) | **553** [439-624.5] (IQR 287.2, p90 991.1, n=30) |
| minimalsf | **30.5** [28-32] (IQR 5, p90 35.1, n=30) | **29** [27-31] (IQR 7, p90 34, n=30) |
| kvaesitso | **33** [31-34] (IQR 4.8, p90 44.6, n=30) | **32** [30-33] (IQR 4.8, p90 35.1, n=30) |
| fossify | **43** [41-45] (IQR 6.5, p90 50.2, n=30) | **46** [42.5-50.5] (IQR 16, p90 76.3, n=30) |
| lawnchair | **127** [122.5-131.5] (IQR 14.8, p90 149.7, n=30) | **126** [122.5-128] (IQR 9.5, p90 137, n=30) |

## Hot start, HOME intent (TotalTime) (`hot_start_total_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **18** [14.5-22.5] (IQR 10.5, p90 25, n=30) | **14.5** [13-21.5] (IQR 11, p90 32.5, n=30) |
| tachyon-gpu | **20.5** [18-23] (IQR 6.8, p90 26, n=30) | **18.5** [15-22] (IQR 11, p90 28.1, n=30) |
| stock | **22** [20.5-24.5] (IQR 5.8, p90 27.1, n=30) | **21** [18.5-23] (IQR 7.5, p90 27.1, n=30) |
| olauncher | **20.5** [19.5-23] (IQR 7.2, p90 31, n=30) | **21** [17.5-24] (IQR 8, p90 29.2, n=30) |
| kiss | **21** [20-22] (IQR 3.8, p90 24.1, n=30) | **21** [18-23.5] (IQR 7.8, p90 27.2, n=30) |
| pie | **18.5** [17.5-20.5] (IQR 4, p90 22, n=30) | **19** [17-21.5] (IQR 6.8, p90 25.4, n=30) |
| discreet | **18** [16.5-20] (IQR 5.5, p90 24, n=30) | **20** [18-22.5] (IQR 6.5, p90 31.1, n=30) |
| mlauncher | **20.5** [19-22.5] (IQR 5.8, p90 29.1, n=30) | **23.5** [21.5-26] (IQR 11.8, p90 32.1, n=30) |
| ulauncher | **21** [18.5-23.5] (IQR 7.8, p90 28.2, n=30) | **20** [18.5-22.5] (IQR 7.2, p90 24, n=30) |
| lastlauncher | **39.5** [38-41.5] (IQR 5.5, p90 80.1, n=30) | **38.5** [37-39] (IQR 3.8, p90 43, n=30) |
| minimalsf | **18** [16-20] (IQR 7.8, p90 25, n=30) | **20** [16.5-22] (IQR 8, p90 25.1, n=30) |
| kvaesitso | **30** [29-32.5] (IQR 7.8, p90 98.0, n=30) | **21** [20.5-24.5] (IQR 5.8, p90 26.1, n=30) |
| fossify | **26** [22-28] (IQR 6.8, p90 30.4, n=30) | **27** [25.5-28.5] (IQR 6.5, p90 35.1, n=30) |
| lawnchair | **22** [19.5-22.5] (IQR 4, p90 27.1, n=30) | **22** [21-23.5] (IQR 6.2, p90 29.1, n=30) |

## Hot start, HOME intent (WaitTime) (`hot_start_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **23** [19-27.5] (IQR 10, p90 30, n=30) | **19** [16.5-25.5] (IQR 11.8, p90 37.4, n=30) |
| tachyon-gpu | **25** [22.5-26.5] (IQR 6.5, p90 30.1, n=30) | **23** [18.5-26] (IQR 12.5, p90 32.2, n=30) |
| stock | **26** [25-29] (IQR 6.8, p90 32, n=30) | **25** [23.5-26] (IQR 7.8, p90 33.7, n=30) |
| olauncher | **25** [24-27.5] (IQR 6, p90 35, n=30) | **25** [22-28] (IQR 8.5, p90 33.1, n=30) |
| kiss | **25** [24.5-27] (IQR 3, p90 29, n=30) | **25** [22-28.5] (IQR 8.8, p90 31.2, n=30) |
| pie | **23** [22-24] (IQR 3.8, p90 26.1, n=30) | **24** [21-25] (IQR 6.5, p90 29.5, n=30) |
| discreet | **23** [21.5-24] (IQR 5.5, p90 28.1, n=30) | **24.5** [23-26.5] (IQR 6.5, p90 36.2, n=30) |
| mlauncher | **25** [23.5-27.5] (IQR 5.8, p90 34.1, n=30) | **28** [26-31] (IQR 11.5, p90 38.2, n=30) |
| ulauncher | **25** [23.5-29] (IQR 7.8, p90 33.2, n=30) | **24** [23-27] (IQR 6.5, p90 29.1, n=30) |
| lastlauncher | **45** [44-47] (IQR 4.8, p90 91.6, n=30) | **44.5** [44-46] (IQR 3, p90 51, n=30) |
| minimalsf | **23** [20-24.5] (IQR 7.5, p90 29.1, n=30) | **25** [20-26.5] (IQR 8, p90 29, n=30) |
| kvaesitso | **39.5** [37-42.5] (IQR 7.5, p90 105.4, n=30) | **28.5** [26-29] (IQR 6, p90 36.8, n=30) |
| fossify | **33.5** [32-36.5] (IQR 7, p90 41.4, n=30) | **34** [31-37] (IQR 9, p90 43.3, n=30) |
| lawnchair | **26** [25.5-28] (IQR 4.5, p90 33.7, n=30) | **27.5** [26-29] (IQR 5.5, p90 35.8, n=30) |

## Search: user steps until launch [q1 'zeni'] (`search_user_steps`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **5** [5-5] (IQR 0, p90 5, n=20) | **5** [5-5] (IQR 0, p90 5, n=20) |
| tachyon-gpu | **5** [5-5] (IQR 0, p90 5, n=20) | **5** [5-5] (IQR 0, p90 5, n=20) |
| stock | **6** [6-6] (IQR 0, p90 6, n=19) +0 invalid/1 failed | **6** [6-6] (IQR 0, p90 6, n=20) |
| olauncher | **4** [4-4] (IQR 0, p90 4, n=20) | **4** [4-4] (IQR 0, p90 4, n=20) |
| kiss | **6** [6-6] (IQR 0, p90 6, n=20) | **6** [6-6] (IQR 0, p90 6, n=20) |
| pie | **6** [6-6] (IQR 0, p90 6, n=19) +0 invalid/1 failed | **6** [6-6] (IQR 0, p90 6, n=20) |
| discreet | **7** [7-7] (IQR 0, p90 7, n=20) | **7** [7-7] (IQR 0, p90 7, n=20) |
| mlauncher | **7** [7-7] (IQR 0, p90 7, n=20) | **7** [7-7] (IQR 0, p90 7, n=20) |
| ulauncher | **4** [4-4] (IQR 0, p90 4, n=20) | **4** [4-4] (IQR 0, p90 4, n=20) |
| lastlauncher | **4** [4-4] (IQR 0, p90 4, n=20) | **4** [4-4] (IQR 0, p90 4, n=20) |
| minimalsf | **1** [1-1] (IQR 0, p90 1, n=20) | **1** [1-1] (IQR 0, p90 2, n=20) |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=20) | **6** [6-6] (IQR 0, p90 6, n=20) |
| fossify | **7** [7-7] (IQR 0, p90 7, n=20) | **7** [7-7] (IQR 0, p90 7, n=20) |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=20) | **6** [6-6] (IQR 0, p90 6, n=20) |

## Search: user steps until launch [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_user_steps@q2`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| tachyon-gpu | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| stock | **6** [6-6] (IQR 0, p90 6, n=8) +0 invalid/2 failed | **6** [6-6] (IQR 0, p90 6, n=10) |
| olauncher | **5** [5-5] (IQR 0, p90 5, n=10) | **5** [5-5] (IQR 0, p90 5, n=10) |
| kiss | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| pie | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| discreet | **7** [7-7] (IQR 0, p90 7, n=10) | **7** [7-7] (IQR 0, p90 7, n=10) |
| mlauncher | **7** [7-7] (IQR 0, p90 7, n=10) | **7** [7-7] (IQR 0, p90 7, n=10) |
| ulauncher | **5** [5-5] (IQR 0, p90 5, n=10) | **5** [5-5] (IQR 0, p90 5, n=10) |
| lastlauncher | **5** [5-5] (IQR 0, p90 5, n=10) | **5** [5-5] (IQR 0, p90 5, n=10) |
| minimalsf | **4** [4-4] (IQR 0, p90 4, n=10) | **4** [4-4] (IQR 0, p90 4, n=10) |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| fossify | **7** [7-7] (IQR 0, p90 7, n=10) | **7** [7-7] (IQR 0, p90 7, n=10) |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |

## Search: user steps until launch [q3 'orre' -> Quiet Orrery (second word)] (`search_user_steps@q3`, steps)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| tachyon-gpu | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| stock | **6** [6-6] (IQR 0, p90 6, n=9) +0 invalid/1 failed | **6** [6-6] (IQR 0, p90 6, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| pie | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **7** [7-7] (IQR 0, p90 7, n=10) | **7** [7-7] (IQR 0, p90 7, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |
| fossify | **7** [7-7] (IQR 0, p90 7, n=10) | **7** [7-7] (IQR 0, p90 7, n=10) |
| lawnchair | **6** [6-6] (IQR 0, p90 6, n=10) | **6** [6-6] (IQR 0, p90 6, n=10) |

## Search: decisive input (last key/tap) to target first frame [q1 'zeni'] (`search_decisive_input_to_frame_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **284.2** [274.3-290.4] (IQR 23.2, p90 317.1, n=20) | **318.8** [293.9-358.8] (IQR 71.0, p90 395.2, n=20) |
| tachyon-gpu | **274.2** [262.1-321.9] (IQR 68.1, p90 344.6, n=20) | **313.0** [280.9-357.3] (IQR 80.7, p90 439.0, n=20) |
| stock | **284.6** [280.1-317.5] (IQR 42.9, p90 362.8, n=19) +0 invalid/1 failed | **342.3** [313.8-395.6] (IQR 91.0, p90 443.7, n=20) |
| olauncher | **290.3** [278.7-305.6] (IQR 28.7, p90 341.2, n=20) | **376.3** [335.1-407.7] (IQR 77.5, p90 445.8, n=20) |
| kiss | **277.7** [271.7-285.2] (IQR 18.3, p90 324.7, n=20) | **326.8** [315.7-380.7] (IQR 81.4, p90 432.2, n=20) |
| pie | **282.3** [271.6-294.8] (IQR 30.1, p90 360.2, n=19) +0 invalid/1 failed | **326.5** [310.9-377.3] (IQR 73.3, p90 444.8, n=20) |
| discreet | **288.7** [271.1-320.5] (IQR 68.2, p90 423.8, n=20) | **344.6** [315.0-372.9] (IQR 73.4, p90 495.4, n=20) |
| mlauncher | **305.3** [287.4-322.7] (IQR 42.5, p90 381.9, n=20) | **335.2** [312.1-362.9] (IQR 56.5, p90 398.0, n=20) |
| ulauncher | **296.4** [280.0-305.5] (IQR 34.5, p90 330.9, n=20) | **333.1** [310.7-361.9] (IQR 62.9, p90 421.3, n=20) |
| lastlauncher | **325.5** [298.6-388.2] (IQR 106.5, p90 460.3, n=20) | **322.6** [298.9-360.8] (IQR 85.7, p90 418.0, n=20) |
| minimalsf | **396.2** [382.4-432.6] (IQR 57.1, p90 469.0, n=20) | **416.1** [397.0-461.3] (IQR 79.3, p90 2120.7, n=19) +0 invalid/1 failed |
| kvaesitso | **333.7** [301.4-362.2] (IQR 66.3, p90 513.9, n=20) | **362.3** [347.9-415.6] (IQR 73.3, p90 453.4, n=20) |
| fossify | **316.4** [290.5-363.7] (IQR 79.8, p90 373.6, n=20) | **340.5** [314.5-378.6] (IQR 88.7, p90 433.6, n=20) |
| lawnchair | **325.7** [294.5-360.3] (IQR 74.6, p90 378.5, n=20) | **348.1** [318.7-430.4] (IQR 116.0, p90 500.5, n=20) |

## Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_decisive_input_to_frame_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **271.0** [253.8-336.2] (IQR 33.4, p90 402.7, n=10) | **301.4** [271.4-366.9] (IQR 85.7, p90 378.8, n=10) |
| tachyon-gpu | **275.5** [249.5-319.7] (IQR 57.3, p90 347.1, n=10) | **332.1** [289.6-371.2] (IQR 46.1, p90 394.0, n=10) |
| stock | **289.5** [271.4-329.1] (IQR 41.2, p90 335.5, n=8) +0 invalid/2 failed | **326.1** [303.4-421.1] (IQR 82.6, p90 525.3, n=10) |
| olauncher | **299.2** [287.1-357.9] (IQR 46.2, p90 391.0, n=10) | **333.4** [319.9-375.3] (IQR 34.7, p90 414.5, n=10) |
| kiss | **278.1** [255.1-340.1] (IQR 74.9, p90 346.3, n=10) | **318.6** [311.2-372.2] (IQR 51.2, p90 378.6, n=10) |
| pie | **293.0** [261.8-308.7] (IQR 42.8, p90 320.7, n=10) | **322.9** [299.1-355.0] (IQR 38.9, p90 383.7, n=10) |
| discreet | **294.2** [266.0-378.9] (IQR 112.1, p90 406.3, n=10) | **351.4** [331.6-412.8] (IQR 64.8, p90 534.6, n=10) |
| mlauncher | **297.9** [280.3-336.4] (IQR 22.6, p90 367.1, n=10) | **330.4** [290.0-341.7] (IQR 47.9, p90 343.0, n=10) |
| ulauncher | **297.9** [280.3-323.2] (IQR 37.5, p90 329.7, n=10) | **326.9** [310.1-374.3] (IQR 54.6, p90 381.9, n=10) |
| lastlauncher | **312.7** [295.6-354.3] (IQR 50.7, p90 361.5, n=10) | **333.7** [294-400.1] (IQR 92.8, p90 431.8, n=10) |
| minimalsf | **380.5** [361.9-443.8] (IQR 37.5, p90 526.9, n=10) | **430.1** [396.6-471.5] (IQR 69.7, p90 610.5, n=10) |
| kvaesitso | **315.4** [295.6-335.8] (IQR 30.0, p90 356.7, n=10) | **334.8** [314.2-351.8] (IQR 29.2, p90 368.6, n=10) |
| fossify | **293.4** [279.5-310.9] (IQR 20.3, p90 327.3, n=10) | **328.6** [305.5-410.1] (IQR 92.7, p90 453.6, n=10) |
| lawnchair | **314.9** [278.5-408.9] (IQR 111.2, p90 483.4, n=10) | **336.5** [311.3-363.9] (IQR 45.8, p90 370.5, n=10) |

## Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)] (`search_decisive_input_to_frame_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **303.3** [270.8-335.8] (IQR 57.0, p90 342.7, n=10) | **305.9** [284.0-342.3] (IQR 44.7, p90 356.0, n=10) |
| tachyon-gpu | **282.0** [266.9-329.9] (IQR 42.2, p90 380.5, n=10) | **366.9** [274.8-426.6] (IQR 123.2, p90 507.8, n=10) |
| stock | **305.1** [291.0-317.8] (IQR 23.1, p90 332.2, n=9) +0 invalid/1 failed | **333.8** [310.3-387.0] (IQR 54.5, p90 430.1, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **288.6** [274.6-318.1] (IQR 28.8, p90 348.5, n=10) | **341.2** [322.5-374.8] (IQR 46.5, p90 375.8, n=10) |
| pie | **285.0** [273.9-305.2] (IQR 26.3, p90 409.5, n=10) | **355.4** [326.7-429.4] (IQR 100.5, p90 462.6, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **309.3** [273.0-341.4] (IQR 44.8, p90 366.3, n=10) | **331.2** [302.0-379.5] (IQR 68.6, p90 386.5, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **312.2** [276.1-362.9] (IQR 67.8, p90 389.1, n=10) | **356.2** [317.1-476.6] (IQR 136.0, p90 624.4, n=10) |
| fossify | **281.6** [274.8-342.2] (IQR 26.3, p90 414.7, n=10) | **344.7** [322.4-451.9] (IQR 51.5, p90 545.0, n=10) |
| lawnchair | **290.9** [283.8-346.5] (IQR 50.0, p90 367.4, n=10) | **341.2** [313.5-387.0] (IQR 47.9, p90 573.2, n=10) |

## Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni'] (`search_input_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **3.8** [3.7-4.1] (IQR 0.6, p90 4.3, n=20) | **4.0** [3.7-4.2] (IQR 0.6, p90 4.7, n=20) |
| tachyon-gpu | **3.8** [3.7-4.1] (IQR 0.5, p90 4.5, n=20) | **4.0** [3.8-4.6] (IQR 0.8, p90 5.1, n=20) |
| stock | **19.6** [14.6-21.7] (IQR 7.9, p90 23.2, n=19) +0 invalid/1 failed | **17.2** [15.1-20.2] (IQR 6.1, p90 22.2, n=20) |
| olauncher | **14.1** [9.6-18.5] (IQR 9.4, p90 20.2, n=20) | **13.3** [10.6-17.2] (IQR 8.5, p90 24.4, n=20) |
| kiss | **3.8** [3.7-4.0] (IQR 0.4, p90 4.9, n=20) | **4.4** [4.1-4.8] (IQR 0.8, p90 5.2, n=20) |
| pie | **4.0** [3.6-4.3] (IQR 0.8, p90 6.1, n=19) +0 invalid/1 failed | **3.9** [3.8-4.2] (IQR 0.5, p90 5.0, n=20) |
| discreet | **3.7** [3.6-4.0] (IQR 0.4, p90 4.3, n=20) | **4.5** [4.2-5.0] (IQR 1.0, p90 6.2, n=20) |
| mlauncher | **5.4** [5.0-5.7] (IQR 1.1, p90 8.4, n=20) | **5.5** [5.0-5.7] (IQR 0.9, p90 6.9, n=20) |
| ulauncher | **5.0** [4.9-5.2] (IQR 0.4, p90 5.8, n=20) | **4.9** [4.8-5.2] (IQR 0.5, p90 5.5, n=20) |
| lastlauncher | **17.5** [17.0-18.5] (IQR 1.7, p90 18.9, n=20) | **17.6** [16.8-18.3] (IQR 2.0, p90 20.5, n=20) |
| minimalsf | **106.3** [105.0-106.8] (IQR 2.2, p90 116.2, n=20) | **105.1** [104.3-106.1] (IQR 10.9, p90 136.3, n=19) +0 invalid/1 failed |
| kvaesitso | **5.9** [5.0-8.4] (IQR 6.4, p90 22.2, n=20) | **6.0** [4.3-6.9] (IQR 3.5, p90 26.2, n=20) |
| fossify | **17.2** [13.7-19.6] (IQR 7.7, p90 21.2, n=20) | **12.2** [10.2-15.6] (IQR 5.7, p90 18.6, n=20) |
| lawnchair | **16.5** [13.6-21.8] (IQR 9.0, p90 23.7, n=20) | **20.2** [15.7-22.6] (IQR 8.1, p90 24.6, n=20) |

## Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_input_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **4.1** [3.9-4.4] (IQR 0.3, p90 4.7, n=10) | **4.2** [3.8-4.5] (IQR 0.6, p90 4.7, n=10) |
| tachyon-gpu | **4.1** [3.9-4.3] (IQR 0.4, p90 4.5, n=10) | **4.2** [3.8-4.4] (IQR 0.4, p90 4.6, n=10) |
| stock | **9.7** [9.1-16.3] (IQR 6.1, p90 19.5, n=8) +0 invalid/2 failed | **16.1** [12.8-17.8] (IQR 3.5, p90 18.4, n=10) |
| olauncher | **16.6** [12.1-21.8] (IQR 8.6, p90 35.8, n=10) | **11.4** [9.2-14.4] (IQR 4.1, p90 17.1, n=10) |
| kiss | **3.8** [3.6-4.7] (IQR 0.9, p90 5.1, n=10) | **4.5** [4.0-5.4] (IQR 0.9, p90 6.0, n=10) |
| pie | **4.0** [3.8-4.2] (IQR 0.4, p90 4.2, n=10) | **3.8** [3.6-4.1] (IQR 0.4, p90 4.4, n=10) |
| discreet | **3.9** [3.6-4.3] (IQR 0.6, p90 4.4, n=10) | **4.9** [4.4-6.1] (IQR 1.0, p90 14.0, n=10) |
| mlauncher | **5.1** [4.6-5.5] (IQR 0.6, p90 5.6, n=10) | **5.3** [5.0-5.9] (IQR 0.7, p90 6.1, n=10) |
| ulauncher | **5.3** [4.9-6.0] (IQR 0.9, p90 6.2, n=10) | **5.3** [5.2-6.0] (IQR 0.4, p90 6.4, n=10) |
| lastlauncher | **17.2** [16.9-18.1] (IQR 0.8, p90 18.8, n=10) | **17.3** [16.9-18.4] (IQR 1.0, p90 19.1, n=10) |
| minimalsf | **104.9** [104.5-105.3] (IQR 0.6, p90 105.4, n=10) | **105.1** [104.5-105.4] (IQR 0.6, p90 107.3, n=10) |
| kvaesitso | **4.8** [4.3-12.2] (IQR 3.9, p90 19.6, n=10) | **4.9** [3.8-6.6] (IQR 1.8, p90 8.1, n=10) |
| fossify | **16.4** [12.2-20.5] (IQR 6.4, p90 20.7, n=10) | **16.0** [10.2-19.8] (IQR 7.8, p90 24.2, n=10) |
| lawnchair | **16.5** [11.1-21.1] (IQR 9.0, p90 22.8, n=10) | **16.6** [11.2-20.1] (IQR 7.6, p90 20.5, n=10) |

## Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)] (`search_input_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **4.2** [3.9-4.7] (IQR 0.6, p90 4.9, n=10) | **4.0** [3.8-4.3] (IQR 0.4, p90 4.7, n=10) |
| tachyon-gpu | **4.2** [3.9-4.3] (IQR 0.3, p90 4.4, n=10) | **4.2** [3.9-4.8] (IQR 0.8, p90 5.6, n=10) |
| stock | **15.2** [10.2-23.1] (IQR 6.0, p90 23.4, n=9) +0 invalid/1 failed | **11.8** [9.4-16.0] (IQR 6.2, p90 18.2, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **4.0** [3.8-4.5] (IQR 0.5, p90 4.8, n=10) | **4.1** [3.6-4.5] (IQR 0.7, p90 5.0, n=10) |
| pie | **3.9** [3.8-4.6] (IQR 0.8, p90 4.8, n=10) | **3.7** [3.6-3.9] (IQR 0.2, p90 4.0, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **4.9** [4.6-7.2] (IQR 1.0, p90 12.2, n=10) | **5.2** [5.1-5.8] (IQR 0.6, p90 6.3, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **5.9** [4.6-8.0] (IQR 3.1, p90 10.0, n=10) | **4.7** [4.1-10.5] (IQR 2.1, p90 16.9, n=10) |
| fossify | **14.8** [10.8-17.8] (IQR 1.9, p90 20.5, n=10) | **18.3** [15.4-19.6] (IQR 3.4, p90 21.0, n=10) |
| lawnchair | **16.6** [10.2-23.3] (IQR 12.3, p90 25.8, n=10) | **16.6** [12.0-20.5] (IQR 6.1, p90 31.8, n=10) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q1 'zeni'] (`search_to_app_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **772.3** [761.2-783.5] (IQR 28.9, p90 807.2, n=20) | **808.0** [785.3-860.2] (IQR 84.0, p90 893.6, n=20) |
| tachyon-gpu | **763.2** [753.0-811.4] (IQR 70.6, p90 846.5, n=20) | **804.7** [768.6-847.3] (IQR 83.2, p90 927.1, n=20) |
| stock | **1254** [1240.5-1286.6] (IQR 51.0, p90 1377.4, n=19) +0 invalid/1 failed | **1377.8** [1320.7-1416.2] (IQR 121.1, p90 1564.1, n=20) |
| olauncher | **618.4** [606.2-632.6] (IQR 29.3, p90 667.2, n=20) | **703.5** [665.7-736.0] (IQR 80.8, p90 778.5, n=20) |
| kiss | **933.3** [927.0-946.0] (IQR 28.9, p90 984.7, n=20) | **1001.4** [981.3-1066.2] (IQR 93.4, p90 1104.0, n=20) |
| pie | **939.0** [931.2-952.7] (IQR 27.5, p90 1015.0, n=19) +0 invalid/1 failed | **981.5** [967.0-1033.9] (IQR 82.4, p90 1102.5, n=20) |
| discreet | **940.3** [923.2-981.0] (IQR 75.2, p90 1082.8, n=20) | **1009.2** [985.9-1039.0] (IQR 85.3, p90 1168.8, n=20) |
| mlauncher | **1276.8** [1250.6-1302.6] (IQR 66.2, p90 1345.5, n=20) | **1312.1** [1273.3-1352.8] (IQR 83.7, p90 1362.0, n=20) |
| ulauncher | **631.0** [612.7-644.0] (IQR 48.8, p90 666.4, n=20) | **663.1** [638.9-692.6] (IQR 63.5, p90 760.1, n=20) |
| lastlauncher | **653.5** [629.5-717.3] (IQR 103.2, p90 788.7, n=20) | **658.4** [630.4-712.5] (IQR 87.0, p90 760.4, n=20) |
| minimalsf | **396.2** [382.4-432.6] (IQR 57.1, p90 469.0, n=20) | **420.8** [399.7-475.1] (IQR 104.2, p90 2200.7, n=20) |
| kvaesitso | **1077.8** [1017.1-1151.8] (IQR 142.7, p90 1365.1, n=20) | **1079.4** [1031.2-1111.3] (IQR 95.7, p90 1237.7, n=20) |
| fossify | **1352.2** [1333.8-1394.8] (IQR 70.8, p90 1419.8, n=20) | **1388.9** [1331.4-1425.5] (IQR 100.6, p90 1462.2, n=20) |
| lawnchair | **1287.2** [1254.2-1336.1] (IQR 86.9, p90 1365.4, n=20) | **1314.1** [1288.0-1407.1] (IQR 125.0, p90 1474.8, n=20) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **927.5** [905.4-1000.3] (IQR 77.2, p90 1059.8, n=10) | **969.6** [924.7-1017.8] (IQR 83.8, p90 1034.1, n=10) |
| tachyon-gpu | **931.2** [901.0-996.1] (IQR 85.5, p90 1007.6, n=10) | **984.1** [940.2-1023.6] (IQR 48.8, p90 1046.4, n=10) |
| stock | **1279.2** [1240.1-1347.1] (IQR 87.8, p90 1348.3, n=8) +0 invalid/2 failed | **1415.1** [1324.8-1559.8] (IQR 157.7, p90 1715.1, n=10) |
| olauncher | **797.9** [789.2-854.4] (IQR 50.8, p90 894.8, n=10) | **824.6** [811.1-868.0] (IQR 34.7, p90 906.3, n=10) |
| kiss | **932.9** [908.5-999.3] (IQR 80.3, p90 1032.5, n=10) | **987.1** [977.6-1037.1] (IQR 48.6, p90 1045.7, n=10) |
| pie | **946.0** [918.8-963.6] (IQR 40.0, p90 973.4, n=10) | **981.9** [961.3-1013.1] (IQR 33.2, p90 1040.3, n=10) |
| discreet | **947.4** [918.9-1034.3] (IQR 112.4, p90 1117.0, n=10) | **1031.0** [995.2-1104.0] (IQR 98.6, p90 1390.6, n=10) |
| mlauncher | **1269.5** [1242.2-1348.3] (IQR 77.0, p90 1377.8, n=10) | **1299.3** [1261.9-1303.7] (IQR 33.6, p90 1308, n=10) |
| ulauncher | **796.9** [779.6-814.9] (IQR 28.8, p90 819.2, n=10) | **820.3** [809.6-869.1] (IQR 52.4, p90 876.0, n=10) |
| lastlauncher | **806.7** [793.9-847.7] (IQR 46.9, p90 856.9, n=10) | **832.7** [791.5-900.8] (IQR 94.8, p90 930.0, n=10) |
| minimalsf | **876.5** [853.9-963.6] (IQR 93.0, p90 1028.0, n=10) | **925.1** [893.8-969.2] (IQR 71.9, p90 1111.3, n=10) |
| kvaesitso | **1049.1** [1001.4-1089.4] (IQR 59.0, p90 1119.3, n=10) | **1026.2** [995.3-1095.4] (IQR 91.6, p90 1104.0, n=10) |
| fossify | **1330.4** [1316.5-1352.2] (IQR 21.9, p90 1372.4, n=10) | **1364.8** [1336.9-1475.8] (IQR 131.8, p90 1505.9, n=10) |
| lawnchair | **1291.7** [1239.2-1406.4] (IQR 140.7, p90 1468.2, n=10) | **1306.6** [1279.3-1341.7] (IQR 52.9, p90 1362.3, n=10) |

## Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **954.8** [924.0-985.9] (IQR 56.2, p90 1002.5, n=10) | **962.4** [943.9-1015.4] (IQR 60.9, p90 1023.2, n=10) |
| tachyon-gpu | **934.1** [919.0-997.2] (IQR 42.4, p90 1060.6, n=10) | **1029.7** [926.1-1080.0] (IQR 124.2, p90 1186.7, n=10) |
| stock | **1271.9** [1254.8-1353.9] (IQR 81.9, p90 1356.9, n=9) +0 invalid/1 failed | **1328.2** [1292.6-1392.4] (IQR 63.2, p90 1438.3, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **944.2** [931.0-975.1] (IQR 31.7, p90 1007.2, n=10) | **1011.8** [987.4-1044.9] (IQR 52.4, p90 1048.2, n=10) |
| pie | **938.1** [928.5-960.0] (IQR 28.6, p90 1061.2, n=10) | **1011.8** [983.0-1088.5] (IQR 103, p90 1115.4, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **1267.3** [1228.8-1309.1] (IQR 70.2, p90 1323.0, n=10) | **1290.8** [1261.2-1344.8] (IQR 72.0, p90 1355.9, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **1052.5** [1016.7-1169.2] (IQR 128.7, p90 1206.5, n=10) | **1069.6** [1012.1-1218.0] (IQR 121.2, p90 1391.9, n=10) |
| fossify | **1325.8** [1317.7-1391.2] (IQR 57.7, p90 1465.5, n=10) | **1386.1** [1364.5-1499.4] (IQR 31.2, p90 1598.1, n=10) |
| lawnchair | **1253.6** [1244.5-1344.7] (IQR 78.8, p90 1351.0, n=10) | **1308.4** [1279.2-1354.4] (IQR 47.5, p90 1547.6, n=10) |

## Search: first key to target first frame, scripted pauses removed (derived) [q1 'zeni'] (`search_to_app_ex_wait_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **772.3** [761.2-783.5] (IQR 28.9, p90 807.2, n=20) | **808.0** [785.3-860.2] (IQR 84.0, p90 893.6, n=20) |
| tachyon-gpu | **763.2** [753.0-811.4] (IQR 70.6, p90 846.5, n=20) | **804.7** [768.6-847.3] (IQR 83.2, p90 927.1, n=20) |
| stock | **954** [940.5-986.6] (IQR 51.0, p90 1077.4, n=19) +0 invalid/1 failed | **1077.8** [1020.7-1116.2] (IQR 121.1, p90 1264.1, n=20) |
| olauncher | **618.4** [606.2-632.6] (IQR 29.3, p90 667.2, n=20) | **703.5** [665.7-736.0] (IQR 80.8, p90 778.5, n=20) |
| kiss | **933.3** [927.0-946.0] (IQR 28.9, p90 984.7, n=20) | **1001.4** [981.3-1066.2] (IQR 93.4, p90 1104.0, n=20) |
| pie | **939.0** [931.2-952.7] (IQR 27.5, p90 1015.0, n=19) +0 invalid/1 failed | **981.5** [967.0-1033.9] (IQR 82.4, p90 1102.5, n=20) |
| discreet | **940.3** [923.2-981.0] (IQR 75.2, p90 1082.8, n=20) | **1009.2** [985.9-1039.0] (IQR 85.3, p90 1168.8, n=20) |
| mlauncher | **976.8** [950.6-1002.6] (IQR 66.2, p90 1045.5, n=20) | **1012.1** [973.3-1052.8] (IQR 83.7, p90 1062.0, n=20) |
| ulauncher | **631.0** [612.7-644.0] (IQR 48.8, p90 666.4, n=20) | **663.1** [638.9-692.6] (IQR 63.5, p90 760.1, n=20) |
| lastlauncher | **653.5** [629.5-717.3] (IQR 103.2, p90 788.7, n=20) | **658.4** [630.4-712.5] (IQR 87.0, p90 760.4, n=20) |
| minimalsf | **396.2** [382.4-432.6] (IQR 57.1, p90 469.0, n=20) | **420.8** [399.7-475.1] (IQR 104.2, p90 2200.7, n=20) |
| kvaesitso | **1077.8** [1017.1-1151.8] (IQR 142.7, p90 1365.1, n=20) | **1079.4** [1031.2-1111.3] (IQR 95.7, p90 1237.7, n=20) |
| fossify | **1052.2** [1033.8-1094.8] (IQR 70.8, p90 1119.8, n=20) | **1088.9** [1031.4-1125.5] (IQR 100.6, p90 1162.2, n=20) |
| lawnchair | **987.2** [954.2-1036.1] (IQR 86.9, p90 1065.4, n=20) | **1014.1** [988.0-1107.1] (IQR 125.0, p90 1174.8, n=20) |

## Search: first key to target first frame, scripted pauses removed (derived) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_to_app_ex_wait_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **927.5** [905.4-1000.3] (IQR 77.2, p90 1059.8, n=10) | **969.6** [924.7-1017.8] (IQR 83.8, p90 1034.1, n=10) |
| tachyon-gpu | **931.2** [901.0-996.1] (IQR 85.5, p90 1007.6, n=10) | **984.1** [940.2-1023.6] (IQR 48.8, p90 1046.4, n=10) |
| stock | **979.2** [940.1-1047.1] (IQR 87.8, p90 1048.3, n=8) +0 invalid/2 failed | **1115.1** [1024.8-1259.8] (IQR 157.7, p90 1415.1, n=10) |
| olauncher | **797.9** [789.2-854.4] (IQR 50.8, p90 894.8, n=10) | **824.6** [811.1-868.0] (IQR 34.7, p90 906.3, n=10) |
| kiss | **932.9** [908.5-999.3] (IQR 80.3, p90 1032.5, n=10) | **987.1** [977.6-1037.1] (IQR 48.6, p90 1045.7, n=10) |
| pie | **946.0** [918.8-963.6] (IQR 40.0, p90 973.4, n=10) | **981.9** [961.3-1013.1] (IQR 33.2, p90 1040.3, n=10) |
| discreet | **947.4** [918.9-1034.3] (IQR 112.4, p90 1117.0, n=10) | **1031.0** [995.2-1104.0] (IQR 98.6, p90 1390.6, n=10) |
| mlauncher | **969.5** [942.2-1048.3] (IQR 77.0, p90 1077.8, n=10) | **999.3** [961.9-1003.7] (IQR 33.6, p90 1008, n=10) |
| ulauncher | **796.9** [779.6-814.9] (IQR 28.8, p90 819.2, n=10) | **820.3** [809.6-869.1] (IQR 52.4, p90 876.0, n=10) |
| lastlauncher | **806.7** [793.9-847.7] (IQR 46.9, p90 856.9, n=10) | **832.7** [791.5-900.8] (IQR 94.8, p90 930.0, n=10) |
| minimalsf | **876.5** [853.9-963.6] (IQR 93.0, p90 1028.0, n=10) | **925.1** [893.8-969.2] (IQR 71.9, p90 1111.3, n=10) |
| kvaesitso | **1049.1** [1001.4-1089.4] (IQR 59.0, p90 1119.3, n=10) | **1026.2** [995.3-1095.4] (IQR 91.6, p90 1104.0, n=10) |
| fossify | **1030.4** [1016.5-1052.2] (IQR 21.9, p90 1072.4, n=10) | **1064.8** [1036.9-1175.8] (IQR 131.8, p90 1205.9, n=10) |
| lawnchair | **991.7** [939.2-1106.4] (IQR 140.7, p90 1168.2, n=10) | **1006.6** [979.3-1041.7] (IQR 52.9, p90 1062.3, n=10) |

## Search: first key to target first frame, scripted pauses removed (derived) [q3 'orre' -> Quiet Orrery (second word)] (`search_to_app_ex_wait_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **954.8** [924.0-985.9] (IQR 56.2, p90 1002.5, n=10) | **962.4** [943.9-1015.4] (IQR 60.9, p90 1023.2, n=10) |
| tachyon-gpu | **934.1** [919.0-997.2] (IQR 42.4, p90 1060.6, n=10) | **1029.7** [926.1-1080.0] (IQR 124.2, p90 1186.7, n=10) |
| stock | **971.9** [954.9-1053.9] (IQR 81.9, p90 1056.9, n=9) +0 invalid/1 failed | **1028.2** [992.6-1092.4] (IQR 63.2, p90 1138.3, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **944.2** [931.0-975.1] (IQR 31.7, p90 1007.2, n=10) | **1011.8** [987.4-1044.9] (IQR 52.4, p90 1048.2, n=10) |
| pie | **938.1** [928.5-960.0] (IQR 28.6, p90 1061.2, n=10) | **1011.8** [983.0-1088.5] (IQR 103, p90 1115.4, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **967.3** [928.8-1009.1] (IQR 70.2, p90 1023.0, n=10) | **990.8** [961.2-1044.8] (IQR 72.0, p90 1055.9, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **1052.5** [1016.7-1169.2] (IQR 128.7, p90 1206.5, n=10) | **1069.6** [1012.1-1218.0] (IQR 121.2, p90 1391.9, n=10) |
| fossify | **1025.8** [1017.7-1091.2] (IQR 57.7, p90 1165.5, n=10) | **1086.1** [1064.5-1199.4] (IQR 31.2, p90 1298.1, n=10) |
| lawnchair | **953.6** [944.5-1044.7] (IQR 78.8, p90 1051.0, n=10) | **1008.4** [979.2-1054.4] (IQR 47.5, p90 1247.6, n=10) |

## Search: first key to launch intent (derived: includes typing cadence) [q1 'zeni'] (`search_key_to_intent_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **492.7** [491.3-494.3] (IQR 3.4, p90 497.7, n=20) | **494.3** [493.6-495.2] (IQR 2.5, p90 506.7, n=20) |
| tachyon-gpu | **493.5** [492.7-493.9] (IQR 1.4, p90 499.9, n=20) | **493.4** [492.3-495.4] (IQR 3.9, p90 497.5, n=20) |
| stock | **982.0** [980.0-987.3] (IQR 7.8, p90 1018.8, n=19) +0 invalid/1 failed | **1004.7** [993.4-1079.2] (IQR 124.9, p90 1216.7, n=20) |
| olauncher | **342.8** [336.0-345.6] (IQR 10.5, p90 347.5, n=20) | **343.3** [339.3-346.3] (IQR 9.7, p90 372.8, n=20) |
| kiss | **658.8** [657.3-659.1] (IQR 2.4, p90 662.3, n=20) | **671.5** [667.7-673.5] (IQR 6.4, p90 686.8, n=20) |
| pie | **657.8** [657.0-658.7] (IQR 2.8, p90 670.9, n=19) +0 invalid/1 failed | **658.7** [656.5-662.9] (IQR 7.1, p90 675.1, n=20) |
| discreet | **656.9** [655.4-660.2] (IQR 5.8, p90 672.6, n=20) | **672.5** [668.5-675.6] (IQR 10.4, p90 706.8, n=20) |
| mlauncher | **965.1** [963.4-970.5] (IQR 10.2, p90 1020.5, n=20) | **966.2** [963.8-978.1] (IQR 18.5, p90 1011.2, n=20) |
| ulauncher | **334.0** [332.2-336.4] (IQR 6.0, p90 344.4, n=20) | **333.9** [332.6-337.8] (IQR 6.3, p90 365.7, n=20) |
| lastlauncher | **346.8** [345.3-347.3] (IQR 2.6, p90 352.8, n=20) | **349.6** [348.6-352.9] (IQR 5.4, p90 370.5, n=20) |
| minimalsf | **106.3** [105.0-106.8] (IQR 2.2, p90 116.2, n=20) | **105.4** [104.6-128.2] (IQR 28.5, p90 175.2, n=20) |
| kvaesitso | **770.7** [691.4-801.0] (IQR 117.2, p90 822.3, n=20) | **688.0** [682.9-744.3] (IQR 93.6, p90 800.3, n=20) |
| fossify | **1041.5** [1031.3-1062.8] (IQR 35.2, p90 1079.4, n=20) | **1035.7** [1020.9-1049.0] (IQR 31.5, p90 1065.7, n=20) |
| lawnchair | **982.2** [976.1-984.2] (IQR 9.3, p90 1016.7, n=20) | **987.2** [982.0-993.4] (IQR 14.0, p90 1011.6, n=20) |

## Search: first key to launch intent (derived: includes typing cadence) [q2 'sumo' -> Sumo Scores (shared prefix)] (`search_key_to_intent_ms@q2`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **655.4** [654.0-659.3] (IQR 4.2, p90 669.4, n=10) | **658.1** [654.1-667.3] (IQR 9.3, p90 670.1, n=10) |
| tachyon-gpu | **655.9** [654.8-658.9] (IQR 2.0, p90 667.9, n=10) | **656.3** [654.9-657.7] (IQR 1.8, p90 658.8, n=10) |
| stock | **993.6** [976.7-1039.2] (IQR 37.7, p90 1040.5, n=8) +0 invalid/2 failed | **1091.3** [1001.3-1156.7] (IQR 143.0, p90 1177.6, n=10) |
| olauncher | **513.9** [504.5-527.8] (IQR 13.1, p90 557.8, n=10) | **504.4** [501.2-507.9] (IQR 6.2, p90 509.0, n=10) |
| kiss | **659.8** [657.0-662.5] (IQR 4.7, p90 666.9, n=10) | **672.4** [669.3-674.1] (IQR 3.8, p90 675.7, n=10) |
| pie | **657.2** [656.3-658.1] (IQR 1.2, p90 659.2, n=10) | **659.0** [655.7-668.5] (IQR 10.5, p90 675.1, n=10) |
| discreet | **658.5** [656.4-683.4] (IQR 2.3, p90 715.1, n=10) | **677.3** [667.7-723.1] (IQR 29.6, p90 917.2, n=10) |
| mlauncher | **964.6** [961.3-1003.7] (IQR 29.5, p90 1037.9, n=10) | **965.2** [962.4-969.8] (IQR 6.5, p90 978.3, n=10) |
| ulauncher | **497.0** [495.7-502.6] (IQR 5.3, p90 507.8, n=10) | **500.2** [498.4-503.6] (IQR 4.8, p90 505.0, n=10) |
| lastlauncher | **511.9** [509.1-515.0] (IQR 3.9, p90 517.9, n=10) | **515.9** [514.4-518.3] (IQR 3.2, p90 518.5, n=10) |
| minimalsf | **598.1** [596.0-631.6] (IQR 22.0, p90 664.6, n=10) | **600.3** [597.3-608.9] (IQR 8.7, p90 610.9, n=10) |
| kvaesitso | **741.7** [707.6-763.9] (IQR 42.4, p90 785.5, n=10) | **687.3** [683.4-759.3] (IQR 57.0, p90 772.1, n=10) |
| fossify | **1049.6** [1038.0-1060.4] (IQR 15.1, p90 1072.2, n=10) | **1057.9** [1043.6-1083.0] (IQR 24.0, p90 1100.8, n=10) |
| lawnchair | **981.1** [974.7-1012.9] (IQR 29.8, p90 1033.0, n=10) | **983.9** [977.8-989.7] (IQR 10.1, p90 995.2, n=10) |

## Search: first key to launch intent (derived: includes typing cadence) [q3 'orre' -> Quiet Orrery (second word)] (`search_key_to_intent_ms@q3`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon | **655.9** [654.0-658.5] (IQR 3.7, p90 659.5, n=10) | **659.3** [655.8-665.5] (IQR 4.3, p90 677.4, n=10) |
| tachyon-gpu | **655.9** [654.1-658.7] (IQR 3.8, p90 662.4, n=10) | **656.2** [655.5-666.7] (IQR 2.1, p90 701.6, n=10) |
| stock | **981.9** [978.0-1035.7] (IQR 4.9, p90 1048.5, n=9) +0 invalid/1 failed | **994.2** [981.2-1021.3] (IQR 29.8, p90 1049.2, n=10) |
| olauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=app.olauncher)) |
| kiss | **661.8** [657.7-664.1] (IQR 5.6, p90 665.0, n=10) | **672.3** [668.1-680.5] (IQR 5.9, p90 690.2, n=10) |
| pie | **658.3** [656.3-660.0] (IQR 3.0, p90 660.4, n=10) | **657.9** [656.4-660.9] (IQR 3.4, p90 662.3, n=10) |
| discreet | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)) |
| mlauncher | **965.2** [960.9-979.9] (IQR 9.1, p90 991.9, n=10) | **964.2** [961.8-969.3] (IQR 5.7, p90 974.1, n=10) |
| ulauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)) |
| lastlauncher | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) | no valid runs: 0 invalid, 10 failed (target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)) |
| minimalsf | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) | no valid runs: 0 invalid, 0 failed, **10 WRONG APP** (wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed) |
| kvaesitso | **749.9** [701.2-799.8] (IQR 78.4, p90 845.5, n=10) | **690.7** [681.2-771.6] (IQR 83.4, p90 784.5, n=10) |
| fossify | **1058.9** [1041.2-1070.7] (IQR 27.5, p90 1079.5, n=10) | **1064.4** [1049.8-1070.3] (IQR 18.6, p90 1073.7, n=10) |
| lawnchair | **978.7** [972.1-1004.6] (IQR 12.1, p90 1027.2, n=10) | **982.5** [979.0-986.2] (IQR 6.1, p90 1003.5, n=10) |

## App list fling: frames that missed their deadline (framestats) (`scroll_deadline_missed_pct`, %)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **2.5** [2.4-3.4] (IQR 1.0, p90 4.3, n=10) |
| olauncher |  | **1.8** [1.4-1.9] (IQR 0.5, p90 1.9, n=10) |
| kiss |  | **0.4** [0.1-2.0] (IQR 0.7, p90 3.4, n=10) |
| pie |  | **4.6** [3.5-5.6] (IQR 1.7, p90 13.4, n=10) |
| discreet |  | **4.7** [4.1-4.8] (IQR 0.7, p90 4.9, n=10) |
| mlauncher |  | **2.0** [1.3-2.0] (IQR 0.5, p90 2.1, n=10) |
| ulauncher |  | **1.5** [1.0-1.7] (IQR 0.6, p90 1.8, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **1.7** [1.5-3.2] (IQR 0.5, p90 5.3, n=10) |
| kvaesitso |  | **0.4** [0-4.6] (IQR 4.1, p90 5.2, n=9) +1 invalid/0 failed |
| fossify |  | **3.7** [3.3-4.3] (IQR 0.8, p90 4.7, n=10) |
| lawnchair |  | **2.2** [2.0-2.5] (IQR 0.3, p90 2.6, n=10) |

## App list fling: janky frames (gfxinfo 'Janky frames') (`scroll_janky_pct`, %)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **2.5** [2.4-3.4] (IQR 1.0, p90 4.3, n=10) |
| olauncher |  | **1.8** [1.4-1.9] (IQR 0.5, p90 1.9, n=10) |
| kiss |  | **0.4** [0.1-2.0] (IQR 0.7, p90 3.4, n=10) |
| pie |  | **4.6** [3.5-5.6] (IQR 1.7, p90 13.4, n=10) |
| discreet |  | **4.7** [4.1-4.8] (IQR 0.7, p90 4.9, n=10) |
| mlauncher |  | **2.0** [1.3-2.0] (IQR 0.5, p90 2.1, n=10) |
| ulauncher |  | **1.5** [1.0-1.7] (IQR 0.6, p90 1.8, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **1.7** [1.5-3.2] (IQR 0.5, p90 5.3, n=10) |
| kvaesitso |  | **0.4** [0-4.6] (IQR 4.1, p90 5.2, n=9) +1 invalid/0 failed |
| fossify |  | **3.7** [3.3-4.3] (IQR 0.8, p90 4.7, n=10) |
| lawnchair |  | **2.2** [2.0-2.5] (IQR 0.3, p90 2.6, n=10) |

## App list fling: janky frames, legacy heuristic (`scroll_janky_legacy_pct`, %)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **0** [0-8.3] (IQR 2.2, p90 16.1, n=10) |
| olauncher |  | **5.1** [0-8.9] (IQR 7.0, p90 12.7, n=10) |
| kiss |  | **15.2** [0-43.0] (IQR 34.5, p90 56.2, n=10) |
| pie |  | **2.0** [0-26.2] (IQR 22.8, p90 33.9, n=10) |
| discreet |  | **0** [0-7.3] (IQR 4.8, p90 15.0, n=10) |
| mlauncher |  | **11.1** [0-27.2] (IQR 25.5, p90 32.7, n=10) |
| ulauncher |  | **4.3** [0-12.0] (IQR 10.8, p90 16.4, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **2.0** [0-36.0] (IQR 21.4, p90 51.5, n=10) |
| kvaesitso |  | **75.5** [57.4-99.6] (IQR 21.5, p90 99.6, n=9) +1 invalid/0 failed |
| fossify |  | **4.7** [0-22.1] (IQR 17.0, p90 33.8, n=10) |
| lawnchair |  | **0** [0-0.2] (IQR 0, p90 0.4, n=10) |

## App list fling: frames rendered per fling (higher = longer/smoother fling) (`scroll_frames_per_fling`, frames)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **41.7** [41.3-42.4] (IQR 0.2, p90 43.1, n=10) |
| olauncher |  | **52.3** [52.1-52.9] (IQR 0.7, p90 53.0, n=10) |
| kiss |  | **56.1** [55.7-56.5] (IQR 0.5, p90 56.7, n=10) |
| pie |  | **35.5** [33.6-35.8] (IQR 0.6, p90 35.9, n=10) |
| discreet |  | **20.9** [20.8-21.1] (IQR 0.1, p90 21.1, n=10) |
| mlauncher |  | **42.2** [42-42.8] (IQR 0.7, p90 42.9, n=10) |
| ulauncher |  | **58.3** [57.8-58.7] (IQR 0.3, p90 58.7, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **53.3** [45.7-53.4] (IQR 0.1, p90 53.4, n=10) |
| kvaesitso |  | **63** [56.2-63.2] (IQR 2.8, p90 63.4, n=9) +1 invalid/0 failed |
| fossify |  | **34.7** [32.9-35] (IQR 0.5, p90 35.1, n=10) |
| lawnchair |  | **39.6** [39.4-39.7] (IQR 0.2, p90 39.7, n=10) |

## App list fling: p50 frame time (`scroll_frame_p50_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **6.5** [6-10] (IQR 1.8, p90 13.3, n=10) |
| olauncher |  | **7.5** [6-12] (IQR 1, p90 16, n=10) |
| kiss |  | **11.5** [7-17.5] (IQR 9, p90 19.1, n=10) |
| pie |  | **7** [6.5-16] (IQR 7.2, p90 23.3, n=10) |
| discreet |  | **8** [6.5-15] (IQR 6, p90 16, n=10) |
| mlauncher |  | **9.5** [7.5-16] (IQR 8, p90 16, n=10) |
| ulauncher |  | **7.5** [6.5-12] (IQR 1, p90 16, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **6** [5-18.5] (IQR 10.8, p90 21, n=10) |
| kvaesitso |  | **19** [18-25] (IQR 6, p90 25.2, n=9) +1 invalid/0 failed |
| fossify |  | **8** [7-15] (IQR 6, p90 16, n=10) |
| lawnchair |  | **7** [6-7.5] (IQR 0, p90 8.5, n=10) |

## App list fling: p90 frame time (`scroll_frame_p90_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **16** [16-18] (IQR 0, p90 20.7, n=10) |
| olauncher |  | **16** [16-19.5] (IQR 1.5, p90 23, n=10) |
| kiss |  | **20** [16-24.5] (IQR 8, p90 25.6, n=10) |
| pie |  | **16** [16-22.5] (IQR 5.8, p90 56.6, n=10) |
| discreet |  | **16** [16-17.5] (IQR 0.8, p90 19.6, n=10) |
| mlauncher |  | **17.5** [16-24] (IQR 7.2, p90 25, n=10) |
| ulauncher |  | **16.5** [16-20] (IQR 3.5, p90 22.1, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **16.5** [16-23] (IQR 3.8, p90 28.3, n=10) |
| kvaesitso |  | **25** [21-36] (IQR 14, p90 37.6, n=9) +1 invalid/0 failed |
| fossify |  | **17** [16-23.5] (IQR 4, p90 27.1, n=10) |
| lawnchair |  | **16** [16-16] (IQR 0, p90 16, n=10) |

## App list fling: p99 frame time (`scroll_frame_p99_ms`, ms)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **16.5** [16-31] (IQR 13.5, p90 34.5, n=10) |
| olauncher |  | **28** [16-30] (IQR 13.5, p90 32.2, n=10) |
| kiss |  | **24** [16-46.5] (IQR 14.2, p90 67.4, n=10) |
| pie |  | **27** [16-123] (IQR 35.2, p90 280.0, n=10) |
| discreet |  | **16** [16-32] (IQR 15.5, p90 34.9, n=10) |
| mlauncher |  | **28** [16-36] (IQR 16, p90 40.2, n=10) |
| ulauncher |  | **23** [16-32.5] (IQR 10.5, p90 40.8, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **21.5** [16-88] (IQR 10.8, p90 165.0, n=10) |
| kvaesitso |  | **32** [24-109] (IQR 76, p90 117.2, n=9) +1 invalid/0 failed |
| fossify |  | **29** [16-62.5] (IQR 34.8, p90 82.6, n=10) |
| lawnchair |  | **16** [16-19.5] (IQR 0, p90 23.1, n=10) |

## App list fling: frames rendered (more = smoother/longer fling) (`scroll_frames`, frames)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | n/a (no scrollable app drawer: search with an empty query lists recent apps and lists page instead of fling-scrolling; the software-rendered window is also invisible to gfxinfo) |
| tachyon-gpu |  | n/a (no scrollable app drawer (same launcher as tachyon)) |
| stock |  | **291.5** [289-296.5] (IQR 1.8, p90 301.4, n=10) |
| olauncher |  | **366.5** [364.5-370] (IQR 4.2, p90 371.1, n=10) |
| kiss |  | **393** [390-395] (IQR 3.5, p90 396.8, n=10) |
| pie |  | **142** [134.5-143] (IQR 2.2, p90 143.6, n=10) |
| discreet |  | **146.5** [145.5-147.5] (IQR 1, p90 148, n=10) |
| mlauncher |  | **295.5** [294-299] (IQR 4.8, p90 300.1, n=10) |
| ulauncher |  | **408.5** [404.5-411] (IQR 2.5, p90 411.2, n=10) |
| lastlauncher |  | n/a (Flutter app: the UI is drawn into a SurfaceView by the Flutter engine, so dumpsys gfxinfo sees only the host window (0-2 frames during the flings). The app list itself exists and scrolls (swipe up on Home), but its frame timing is not measurable with the same gfxinfo method used for every launcher.) |
| minimalsf |  | **373** [320-374] (IQR 0.8, p90 374, n=10) |
| kvaesitso |  | **252** [225-253] (IQR 11, p90 253.6, n=9) +1 invalid/0 failed |
| fossify |  | **243** [230-245] (IQR 3.8, p90 246, n=10) |
| lawnchair |  | **277** [275.5-278] (IQR 1.5, p90 278, n=10) |

## Memory after idle on Home: PSS (`mem_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **14326** [14237-17739] (IQR 1751, p90 17056.4, n=3) |
| tachyon-gpu |  | **21124** [16173-24103] (IQR 3965, p90 23507.2, n=3) |
| stock |  | **54150** [53219-54191] (IQR 486, p90 54182.8, n=3) |
| olauncher |  | **35830** [34868-35840] (IQR 486, p90 35838, n=3) |
| kiss |  | **44984** [42270-44992] (IQR 1361, p90 44990.4, n=3) |
| pie |  | **34991** [34981-35366] (IQR 192.5, p90 35291, n=3) |
| discreet |  | **43180** [43043-43522] (IQR 239.5, p90 43453.6, n=3) |
| mlauncher |  | **40892** [40740-41309] (IQR 284.5, p90 41225.6, n=3) |
| ulauncher |  | **44973** [44803-45041] (IQR 119, p90 45027.4, n=3) |
| lastlauncher |  | **76826** [76563-77802] (IQR 619.5, p90 77606.8, n=3) |
| minimalsf |  | **38387** [36903-38421] (IQR 759, p90 38414.2, n=3) |
| kvaesitso |  | **96744** [84544-99678] (IQR 7567, p90 99091.2, n=3) |
| fossify |  | **151618** [109969-198977] (IQR 44504, p90 189505.2, n=3) |
| lawnchair |  | **78649** [78588-87317] (IQR 4364.5, p90 85583.4, n=3) |

## Memory after idle on Home: RSS (`mem_rss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **113480** [113292-121104] (IQR 3906, p90 119579.2, n=3) |
| tachyon-gpu |  | **121732** [120076-128832] (IQR 4378, p90 127412, n=3) |
| stock |  | **171396** [171184-171624] (IQR 220, p90 171578.4, n=3) |
| olauncher |  | **144844** [143904-144876] (IQR 486, p90 144869.6, n=3) |
| kiss |  | **167288** [161988-167456] (IQR 2734, p90 167422.4, n=3) |
| pie |  | **138660** [138576-138916] (IQR 170, p90 138864.8, n=3) |
| discreet |  | **143952** [143792-144204] (IQR 206, p90 144153.6, n=3) |
| mlauncher |  | **150416** [150324-150668] (IQR 172, p90 150617.6, n=3) |
| ulauncher |  | **152680** [152504-152840] (IQR 168, p90 152808, n=3) |
| lastlauncher |  | **180900** [180560-181888] (IQR 664, p90 181690.4, n=3) |
| minimalsf |  | **143472** [141940-143492] (IQR 776, p90 143488, n=3) |
| kvaesitso |  | **212444** [201084-213364] (IQR 6140, p90 213180, n=3) |
| fossify |  | **270828** [218852-335928] (IQR 58538, p90 322908, n=3) |
| lawnchair |  | **196984** [196924-216252] (IQR 9664, p90 212398.4, n=3) |

## Memory after idle on Home: swapped PSS (zram) (`mem_swap_pss_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **328** [328-4368] (IQR 2020, p90 3560, n=3) |
| tachyon-gpu |  | **333** [214-3530] (IQR 1658, p90 2890.6, n=3) |
| stock |  | **333** [328-333] (IQR 2.5, p90 333, n=3) |
| olauncher |  | **336** [331-337] (IQR 3, p90 336.8, n=3) |
| kiss |  | **332** [326-332] (IQR 3, p90 332, n=3) |
| pie |  | **332** [326-332] (IQR 3, p90 332, n=3) |
| discreet |  | **332** [328-332] (IQR 2, p90 332, n=3) |
| mlauncher |  | **331** [325-331] (IQR 3, p90 331, n=3) |
| ulauncher |  | **331** [327-331] (IQR 2, p90 331, n=3) |
| lastlauncher |  | **333** [328-333] (IQR 2.5, p90 333, n=3) |
| minimalsf |  | **332** [326-332] (IQR 3, p90 332, n=3) |
| kvaesitso |  | **324** [324-329] (IQR 2.5, p90 328, n=3) |
| fossify |  | **326** [326-331] (IQR 2.5, p90 330, n=3) |
| lawnchair |  | **325** [325-329] (IQR 2, p90 328.2, n=3) |

## Memory after idle on Home: PSS + swapped PSS (`mem_pss_plus_swap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **14654** [14565-22107] (IQR 3771, p90 20616.4, n=3) |
| tachyon-gpu |  | **21338** [16506-27633] (IQR 5563.5, p90 26374, n=3) |
| stock |  | **54483** [53552-54519] (IQR 483.5, p90 54511.8, n=3) |
| olauncher |  | **36167** [35199-36176] (IQR 488.5, p90 36174.2, n=3) |
| kiss |  | **45310** [42602-45324] (IQR 1361, p90 45321.2, n=3) |
| pie |  | **35323** [35307-35698] (IQR 195.5, p90 35623, n=3) |
| discreet |  | **43512** [43371-43854] (IQR 241.5, p90 43785.6, n=3) |
| mlauncher |  | **41217** [41071-41640] (IQR 284.5, p90 41555.4, n=3) |
| ulauncher |  | **45300** [45134-45372] (IQR 119, p90 45357.6, n=3) |
| lastlauncher |  | **77154** [76896-78135] (IQR 619.5, p90 77938.8, n=3) |
| minimalsf |  | **38713** [37235-38753] (IQR 759, p90 38745, n=3) |
| kvaesitso |  | **97068** [84868-100007] (IQR 7569.5, p90 99419.2, n=3) |
| fossify |  | **151944** [110300-199303] (IQR 44501.5, p90 189831.2, n=3) |
| lawnchair |  | **78978** [78913-87642] (IQR 4364.5, p90 85909.2, n=3) |

## Memory after idle: Java heap (App Summary) (`mem_java_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **1752** [1444-1752] (IQR 154, p90 1752, n=3) |
| tachyon-gpu |  | **3132** [1780-3692] (IQR 956, p90 3580, n=3) |
| stock |  | **5468** [5452-5476] (IQR 12, p90 5474.4, n=3) |
| olauncher |  | **2732** [2712-2740] (IQR 14, p90 2738.4, n=3) |
| kiss |  | **2928** [2912-3008] (IQR 48, p90 2992, n=3) |
| pie |  | **3144** [3144-3148] (IQR 2, p90 3147.2, n=3) |
| discreet |  | **2916** [2916-2916] (IQR 0, p90 2916, n=3) |
| mlauncher |  | **2576** [2544-2584] (IQR 20, p90 2582.4, n=3) |
| ulauncher |  | **5908** [5884-5952] (IQR 34, p90 5943.2, n=3) |
| lastlauncher |  | **1364** [1364-1364] (IQR 0, p90 1364, n=3) |
| minimalsf |  | **2936** [2936-2940] (IQR 2, p90 2939.2, n=3) |
| kvaesitso |  | **25316** [13472-25344] (IQR 5936, p90 25338.4, n=3) |
| fossify |  | **11492** [10880-12448] (IQR 784, p90 12256.8, n=3) |
| lawnchair |  | **6292** [6288-8212] (IQR 962, p90 7828, n=3) |

## Memory after idle: native heap (App Summary) (`mem_native_heap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **7252** [6428-7316] (IQR 444, p90 7303.2, n=3) |
| tachyon-gpu |  | **7400** [6924-8612] (IQR 844, p90 8369.6, n=3) |
| stock |  | **23692** [23484-23824] (IQR 170, p90 23797.6, n=3) |
| olauncher |  | **21988** [21164-21992] (IQR 414, p90 21991.2, n=3) |
| kiss |  | **20360** [20240-20476] (IQR 118, p90 20452.8, n=3) |
| pie |  | **26288** [26252-26480] (IQR 114, p90 26441.6, n=3) |
| discreet |  | **32744** [32640-32844] (IQR 102, p90 32824, n=3) |
| mlauncher |  | **20388** [19960-20628] (IQR 334, p90 20580, n=3) |
| ulauncher |  | **26872** [26864-26956] (IQR 46, p90 26939.2, n=3) |
| lastlauncher |  | **30596** [30576-31704] (IQR 564, p90 31482.4, n=3) |
| minimalsf |  | **27624** [25956-27648] (IQR 846, p90 27643.2, n=3) |
| kvaesitso |  | **22612** [22116-22928] (IQR 406, p90 22864.8, n=3) |
| fossify |  | **115676** [79828-115736] (IQR 17954, p90 115724, n=3) |
| lawnchair |  | **37260** [37172-38776] (IQR 802, p90 38472.8, n=3) |

## Memory after idle: EGL + GL mtrack + Gfx dev (`mem_gpu_mtrack_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| tachyon-gpu |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| stock |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| olauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kiss |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| pie |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| discreet |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| mlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| ulauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lastlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| minimalsf |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kvaesitso |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| fossify |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lawnchair |  | **0** [0-0] (IQR 0, p90 0, n=3) |

## Memory after idle: .so mappings PSS (`mem_so_mmap_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **1010** [1000-1355] (IQR 177.5, p90 1286, n=3) |
| tachyon-gpu |  | **1393** [1055-1434] (IQR 189.5, p90 1425.8, n=3) |
| stock |  | **1784** [1783-1818] (IQR 17.5, p90 1811.2, n=3) |
| olauncher |  | **1493** [1485-1496] (IQR 5.5, p90 1495.4, n=3) |
| kiss |  | **1495** [1488-1496] (IQR 4, p90 1495.8, n=3) |
| pie |  | **1460** [1452-1525] (IQR 36.5, p90 1512, n=3) |
| discreet |  | **1262** [1262-1276] (IQR 7, p90 1273.2, n=3) |
| mlauncher |  | **1458** [1452-1504] (IQR 26, p90 1494.8, n=3) |
| ulauncher |  | **1474** [1466-1482] (IQR 8, p90 1480.4, n=3) |
| lastlauncher |  | **1457** [1440-1462] (IQR 11, p90 1461, n=3) |
| minimalsf |  | **1499** [1495-1551] (IQR 28, p90 1540.6, n=3) |
| kvaesitso |  | **1692** [1690-1785] (IQR 47.5, p90 1766.4, n=3) |
| fossify |  | **1818** [1816-1826] (IQR 5, p90 1824.4, n=3) |
| lawnchair |  | **1794** [1791-1799] (IQR 4, p90 1798, n=3) |

## Background: running services (`bg_running_services`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| tachyon-gpu |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| stock |  | **2** [2-2] (IQR 0, p90 2, n=3) |
| olauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kiss |  | **3** [3-3] (IQR 0, p90 3, n=3) |
| pie |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| discreet |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| mlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| ulauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lastlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| minimalsf |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kvaesitso |  | **1** [1-1] (IQR 0, p90 1, n=3) |
| fossify |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lawnchair |  | **1** [1-1] (IQR 0, p90 1, n=3) |

## Background: alarms registered (`bg_alarms`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| tachyon-gpu |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| stock |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| olauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kiss |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| pie |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| discreet |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| mlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| ulauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lastlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| minimalsf |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kvaesitso |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| fossify |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lawnchair |  | **0** [0-0] (IQR 0, p90 0, n=3) |

## Background: jobs scheduled (`bg_jobs`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| tachyon-gpu |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| stock |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| olauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kiss |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| pie |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| discreet |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| mlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| ulauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lastlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| minimalsf |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kvaesitso |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| fossify |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lawnchair |  | **0** [0-0] (IQR 0, p90 0, n=3) |

## Background: open sockets (`bg_open_sockets`, count)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| tachyon-gpu |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| stock |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| olauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kiss |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| pie |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| discreet |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| mlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| ulauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lastlauncher |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| minimalsf |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| kvaesitso |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| fossify |  | **0** [0-0] (IQR 0, p90 0, n=3) |
| lawnchair |  | **0** [0-0] (IQR 0, p90 0, n=3) |

## APK size (`apk_bytes`, bytes)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **549242** [---] (IQR 0, p90 549242, n=1) |
| tachyon-gpu |  | **549242** [---] (IQR 0, p90 549242, n=1) |
| stock |  | **14197272** [---] (IQR 0, p90 14197272, n=1) |
| olauncher |  | **2481163** [---] (IQR 0, p90 2481163, n=1) |
| kiss |  | **2205788** [---] (IQR 0, p90 2205788, n=1) |
| pie |  | **337194** [---] (IQR 0, p90 337194, n=1) |
| discreet |  | **1439083** [---] (IQR 0, p90 1439083, n=1) |
| mlauncher |  | **7103946** [---] (IQR 0, p90 7103946, n=1) |
| ulauncher |  | **4128789** [---] (IQR 0, p90 4128789, n=1) |
| lastlauncher |  | **21353299** [---] (IQR 0, p90 21353299, n=1) |
| minimalsf |  | **812977** [---] (IQR 0, p90 812977, n=1) |
| kvaesitso |  | **14003675** [---] (IQR 0, p90 14003675, n=1) |
| fossify |  | **5222266** [---] (IQR 0, p90 5222266, n=1) |
| lawnchair |  | **17314003** [---] (IQR 0, p90 17314003, n=1) |

## Installed code incl. compiled (du) (`install_code_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **1016** [---] (IQR 0, p90 1016, n=1) |
| tachyon-gpu |  | **1016** [---] (IQR 0, p90 1016, n=1) |
| stock |  | n/a (system app (on read-only partition)) |
| olauncher |  | **6608** [---] (IQR 0, p90 6608, n=1) |
| kiss |  | **5096** [---] (IQR 0, p90 5096, n=1) |
| pie |  | **704** [---] (IQR 0, p90 704, n=1) |
| discreet |  | **3448** [---] (IQR 0, p90 3448, n=1) |
| mlauncher |  | **13384** [---] (IQR 0, p90 13384, n=1) |
| ulauncher |  | **9788** [---] (IQR 0, p90 9788, n=1) |
| lastlauncher |  | **22600** [---] (IQR 0, p90 22600, n=1) |
| minimalsf |  | **2484** [---] (IQR 0, p90 2484, n=1) |
| kvaesitso |  | **49948** [---] (IQR 0, p90 49948, n=1) |
| fossify |  | **15968** [---] (IQR 0, p90 15968, n=1) |
| lawnchair |  | **40764** [---] (IQR 0, p90 40764, n=1) |

## App data after the run (du) (`install_data_kb`, kB)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon |  | **408** [---] (IQR 0, p90 408, n=1) |
| tachyon-gpu |  | **408** [---] (IQR 0, p90 408, n=1) |
| olauncher |  | **684** [---] (IQR 0, p90 684, n=1) |
| kiss |  | **2496** [---] (IQR 0, p90 2496, n=1) |
| pie |  | **1216** [---] (IQR 0, p90 1216, n=1) |
| discreet |  | **96** [---] (IQR 0, p90 96, n=1) |
| mlauncher |  | **560** [---] (IQR 0, p90 560, n=1) |
| ulauncher |  | **104** [---] (IQR 0, p90 104, n=1) |
| lastlauncher |  | **144** [---] (IQR 0, p90 144, n=1) |
| minimalsf |  | **80** [---] (IQR 0, p90 80, n=1) |
| kvaesitso |  | **1472** [---] (IQR 0, p90 1472, n=1) |
| fossify |  | **169012** [---] (IQR 0, p90 169012, n=1) |
| lawnchair |  | **2552** [---] (IQR 0, p90 2552, n=1) |

## Difference to tachyon (median of launcher minus median of tachyon, bootstrap 95% CI)

Negative = faster/smaller than tachyon. `same` = the CI includes 0 (not distinguishable at this n). Cells with too few runs are left out.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +1.8 [-2.1, +5.5] same | +0.8 [-3.4, +3.1] same |
| stock | -1.4 [-3.8, +3.5] same | +1.9 [-2.7, +5.0] same |
| olauncher | -0.5 [-5.9, +3.3] same | +4.2 [-0.1, +6.0] same |
| kiss | +3.0 [-0.9, +7.1] same | +6.1 [+0.9, +8.7] worse |
| pie | -1.2 [-5.6, +3.6] same | +5.1 [-2.2, +7.6] same |
| discreet | -2.9 [-5.7, +1.4] same | +3.1 [-3.1, +6.2] same |
| mlauncher | +3.2 [+0.6, +7.9] worse | +6.1 [+0.2, +9.7] worse |
| ulauncher | +0.1 [-3.6, +4.1] same | +2.4 [-3.5, +7.8] same |
| lastlauncher | +19.1 [+16.8, +23.6] worse | +26.5 [+21.1, +31.4] worse |
| minimalsf | -1.6 [-5.6, +2.5] same | +3.9 [-0.3, +6.6] same |
| kvaesitso | +12.6 [+9.7, +16.6] worse | +3.3 [-0.9, +5.9] same |
| fossify | +4.7 [+1.2, +8.9] worse | +7.5 [+2.9, +10.6] worse |
| lawnchair | +0.6 [-2.3, +4.6] same | +2.6 [-2.4, +5.4] same |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -0.1 [-3.0, +3.6] same | -1.0 [-4.6, +1.5] same |
| stock | -1.0 [-3.6, +3.9] same | -151.7 [-156.3, -146.2] better |
| olauncher | -1.1 [-4.9, +2.8] same | -263.9 [-268.4, -262.2] better |
| kiss | +1.4 [-2.2, +5.3] same | -261.5 [-267.3, -259.1] better |
| pie | +0.1 [-3.2, +3.7] same | -262.1 [-268.7, -259.3] better |
| discreet | -2.0 [-3.9, +2.3] same | -263.3 [-269.8, -260.6] better |
| mlauncher | +3.3 [+1.4, +8.1] worse | -263.7 [-268.5, -258.2] better |
| ulauncher | -0.0 [-2.7, +3.4] same | -265.3 [-271.5, -259.4] better |
| lastlauncher | +22.5 [+19.4, +26.8] worse | +22.8 [+18.6, +30.7] worse |
| minimalsf | -0.6 [-3.3, +3.9] same | +3.7 [-1.3, +6.0] same |
| kvaesitso | +17.2 [+15.0, +21.7] worse | -266.1 [-270.7, -263.1] better |
| fossify | +8.3 [+3.4, +15.9] worse | -256.0 [-265.7, -249.7] better |
| lawnchair | -0.2 [-3.0, +4.2] same | -267.0 [-270.7, -263.3] better |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +394.0 [+355.5, +445.5] worse | +480.5 [+410.5, +504.0] worse |
| olauncher | +103.5 [+88.0, +119.0] worse | +108.5 [+92.5, +122.0] worse |
| pie | +91.5 [+81.5, +110.0] worse | +105.5 [+75.0, +138.0] worse |
| discreet | +241.5 [+213.0, +263.0] worse | +236.5 [+230.0, +256.5] worse |
| mlauncher | +239.0 [+225.5, +276.0] worse | +258.5 [+228.5, +287.0] worse |
| ulauncher | +120.5 [+106.0, +149.5] worse | +123.0 [+107.5, +141.0] worse |
| lastlauncher | +678.0 [+661.5, +691.5] worse | +673.5 [+654.0, +754.0] worse |
| minimalsf | +212.5 [+196.5, +237.0] worse | +232.5 [+216.5, +279.5] worse |
| kvaesitso | +62.5 [+53.0, +89.0] worse | +72.0 [+52.5, +93.0] worse |
| fossify | +162.0 [+148.5, +206.0] worse | +174.5 [+154.0, +199.5] worse |
| lawnchair | +679.0 [+641.0, +747.0] worse | +768.0 [+696.0, +830.5] worse |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +2.5 [-2.0, +7.5] same | +5.5 [+1.0, +9.5] worse |
| stock | +31.0 [+27.0, +36.5] worse | +33.0 [+28.0, +36.0] worse |
| olauncher | -0.5 [-4.0, +4.0] same | +2.0 [-1.0, +4.5] same |
| kiss | +2.5 [+0.0, +7.5] same | +1.5 [-2.0, +3.5] same |
| pie | -2.0 [-7.0, +3.5] same | -1.5 [-6.0, +3.0] same |
| discreet | -2.5 [-6.0, +3.5] same | +0.0 [-4.0, +2.5] same |
| mlauncher | +6.5 [+4.0, +12.0] worse | +7.0 [+4.0, +9.0] worse |
| ulauncher | -2.5 [-6.0, +3.5] same | -3.0 [-6.0, +0.0] same |
| lastlauncher | +408.0 [+385.0, +527.0] worse | +513.0 [+401.0, +591.0] worse |
| minimalsf | -4.0 [-6.5, +2.0] same | -3.0 [-6.0, -0.5] better |
| kvaesitso | -0.5 [-2.5, +4.5] same | +0.5 [-2.0, +3.0] same |
| fossify | +5.5 [+3.0, +10.0] worse | +9.5 [+6.0, +12.0] worse |
| lawnchair | +89.0 [+84.5, +96.0] worse | +90.5 [+86.0, +94.0] worse |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +2.5 [-3.5, +7.0] same | +4.0 [-4.5, +8.0] same |
| stock | +4.0 [-1.5, +8.5] same | +6.5 [-2.0, +9.0] same |
| olauncher | +2.5 [-2.5, +7.0] same | +6.5 [-2.5, +10.5] same |
| kiss | +3.0 [-1.5, +6.5] same | +6.5 [-2.0, +9.5] same |
| pie | +0.5 [-4.5, +4.5] same | +4.5 [-4.0, +7.5] same |
| discreet | +0.0 [-5.0, +4.0] same | +5.5 [-2.5, +8.0] same |
| mlauncher | +2.5 [-3.0, +6.5] same | +9.0 [+1.0, +12.0] worse |
| ulauncher | +3.0 [-3.0, +7.0] same | +5.5 [-2.0, +8.0] same |
| lastlauncher | +21.5 [+16.0, +25.5] worse | +24.0 [+16.0, +26.0] worse |
| minimalsf | +0.0 [-5.5, +4.0] same | +5.5 [-3.0, +8.5] same |
| kvaesitso | +12.0 [+7.0, +17.0] worse | +6.5 [-0.5, +10.5] same |
| fossify | +8.0 [+1.0, +12.0] worse | +12.5 [+4.5, +15.0] worse |
| lawnchair | +4.0 [-1.5, +7.5] same | +7.5 [+0.0, +10.0] same |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -10.0 [-23.9, +40.2] same | -5.8 [-62.6, +51.5] same |
| stock | +0.4 [-7.2, +36.5] same | +23.5 [-25.7, +82.3] same |
| olauncher | +6.1 [-6.7, +25.2] same | +57.5 [-6.1, +105.9] same |
| kiss | -6.5 [-15.0, +7.3] same | +8.0 [-29.6, +67.9] same |
| pie | -1.9 [-12.8, +17.1] same | +7.8 [-32.6, +74.9] same |
| discreet | +4.5 [-14.7, +41.7] same | +25.9 [-24.6, +64.5] same |
| mlauncher | +21.1 [+3.1, +40.1] worse | +16.5 [-32.4, +63.1] same |
| ulauncher | +12.2 [-5.1, +26.9] same | +14.3 [-32.8, +46.9] same |
| lastlauncher | +41.3 [+12.1, +108.7] worse | +3.8 [-42.0, +50.8] same |
| minimalsf | +111.9 [+96.7, +151.3] worse | +97.4 [+51.8, +148.9] worse |
| kvaesitso | +49.5 [+17.2, +79.7] worse | +43.5 [+1.8, +105.3] worse |
| fossify | +32.2 [+5.9, +81.2] worse | +21.8 [-21.4, +69.4] same |
| lawnchair | +41.4 [+10.0, +77.8] worse | +29.3 [-25.7, +125.2] same |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +4.5 [-46.8, +52.2] same | +30.7 [-47.4, +75.6] same |
| stock | +18.4 [-42.6, +58.9] same | +24.7 [-43.6, +114.9] same |
| olauncher | +28.2 [-10.2, +87.8] same | +32.0 [-36.0, +76.3] same |
| kiss | +7.1 [-39.0, +69.9] same | +17.2 [-48.3, +75.6] same |
| pie | +22.0 [-34.9, +47.2] same | +21.5 [-45.8, +63.6] same |
| discreet | +23.2 [-21.1, +118.2] same | +50.0 [-17.3, +113.1] same |
| mlauncher | +26.9 [-29.2, +61.4] same | +29.0 [-47.6, +62.9] same |
| ulauncher | +26.9 [-20.8, +57.1] same | +25.5 [-42.2, +85.1] same |
| lastlauncher | +41.7 [+0.0, +84.3] worse | +32.3 [-50.6, +104.6] same |
| minimalsf | +109.5 [+53.9, +168.8] worse | +128.7 [+56.3, +182.0] worse |
| kvaesitso | +44.4 [-9.9, +71.6] same | +33.4 [-36.3, +66.9] same |
| fossify | +22.4 [-39.1, +45.0] same | +27.2 [-38.6, +120.4] same |
| lawnchair | +43.9 [-6.8, +138.9] same | +35.1 [-32.8, +77.4] same |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -21.3 [-54.3, +38.1] same | +61.0 [-42.5, +117.4] same |
| stock | +1.8 [-33.1, +40.1] same | +27.9 [-16.6, +81.5] same |
| kiss | -14.8 [-47.9, +27.8] same | +35.3 [-4.6, +74.1] same |
| pie | -18.3 [-51.1, +27.7] same | +49.5 [+3.2, +137.6] worse |
| mlauncher | +6.0 [-45.6, +47.1] same | +25.3 [-23.3, +76.6] same |
| kvaesitso | +8.9 [-44.0, +73.3] same | +50.3 [-1.6, +188.5] same |
| fossify | -21.7 [-54.2, +38.9] same | +38.8 [-2.3, +139.1] same |
| lawnchair | -12.4 [-44.8, +52.5] same | +35.3 [-8.1, +81.0] same |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.0 [-0.3, +0.3] same | +0.1 [-0.2, +0.6] same |
| stock | +15.8 [+10.8, +17.9] worse | +13.2 [+11.1, +16.3] worse |
| olauncher | +10.3 [+5.8, +14.7] worse | +9.4 [+6.5, +13.2] worse |
| kiss | +0.0 [-0.3, +0.3] same | +0.5 [+0.0, +0.9] worse |
| pie | +0.2 [-0.3, +0.6] same | -0.0 [-0.3, +0.3] same |
| discreet | -0.1 [-0.4, +0.2] same | +0.6 [+0.2, +1.1] worse |
| mlauncher | +1.6 [+1.1, +1.9] worse | +1.6 [+1.0, +1.9] worse |
| ulauncher | +1.1 [+0.9, +1.4] worse | +1.0 [+0.7, +1.3] worse |
| lastlauncher | +13.7 [+13.1, +14.7] worse | +13.6 [+12.8, +14.4] worse |
| minimalsf | +102.5 [+101.1, +103.0] worse | +101.2 [+100.4, +102.2] worse |
| kvaesitso | +2.1 [+1.1, +4.6] worse | +2.1 [+0.2, +3.0] worse |
| fossify | +13.4 [+9.9, +15.8] worse | +8.2 [+6.3, +11.6] worse |
| lawnchair | +12.7 [+9.8, +18.0] worse | +16.2 [+11.7, +18.6] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.0 [-0.3, +0.3] same | -0.0 [-0.4, +0.4] same |
| stock | +5.6 [+4.9, +14.3] worse | +11.9 [+8.0, +13.8] worse |
| olauncher | +12.5 [+8.0, +17.8] worse | +7.3 [+5.0, +10.1] worse |
| kiss | -0.3 [-0.6, +0.6] same | +0.3 [-0.3, +1.1] same |
| pie | -0.1 [-0.5, +0.1] same | -0.4 [-0.7, +0.2] same |
| discreet | -0.2 [-0.6, +0.3] same | +0.7 [+0.2, +1.8] worse |
| mlauncher | +1.0 [+0.5, +1.4] worse | +1.1 [+0.7, +1.9] worse |
| ulauncher | +1.3 [+0.7, +1.9] worse | +1.1 [+0.8, +1.8] worse |
| lastlauncher | +13.1 [+12.7, +14.0] worse | +13.1 [+12.6, +14.2] worse |
| minimalsf | +100.8 [+100.4, +101.2] worse | +100.9 [+100.3, +101.4] worse |
| kvaesitso | +0.7 [+0.2, +8.9] worse | +0.7 [-0.5, +2.4] same |
| fossify | +12.3 [+7.8, +16.4] worse | +11.8 [+6.0, +15.8] worse |
| lawnchair | +12.4 [+7.0, +16.8] worse | +12.4 [+7.1, +15.9] worse |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.0 [-0.6, +0.3] same | +0.2 [-0.2, +0.8] same |
| stock | +11.0 [+6.1, +18.8] worse | +7.8 [+5.4, +12.6] worse |
| kiss | -0.1 [-0.7, +0.4] same | +0.1 [-0.5, +0.6] same |
| pie | -0.2 [-0.8, +0.5] same | -0.3 [-0.6, +0.0] same |
| mlauncher | +0.8 [+0.1, +3.0] worse | +1.2 [+0.9, +1.8] worse |
| kvaesitso | +1.7 [+0.3, +3.9] worse | +0.7 [-0.1, +6.8] same |
| fossify | +10.6 [+6.9, +13.6] worse | +14.3 [+11.3, +15.8] worse |
| lawnchair | +12.5 [+6.0, +19.2] worse | +12.6 [+7.9, +16.4] worse |

**Memory after idle on Home: PSS** (`mem_pss_kb`)

| launcher | anim 1x |
| --- | --- |
| tachyon-gpu | +6798.0 [-1566.0, +9866.0] same |
| stock | +39824.0 [+35480.0, +39954.0] worse |
| olauncher | +21504.0 [+17129.0, +21603.0] worse |
| kiss | +30658.0 [+24531.0, +30755.0] worse |
| pie | +20665.0 [+17242.0, +21129.0] worse |
| discreet | +28854.0 [+25304.0, +29285.0] worse |
| mlauncher | +26566.0 [+23001.0, +27072.0] worse |
| ulauncher | +30647.0 [+27064.0, +30804.0] worse |
| lastlauncher | +62500.0 [+58824.0, +63565.0] worse |
| minimalsf | +24061.0 [+19164.0, +24184.0] worse |
| kvaesitso | +82418.0 [+66805.0, +85441.0] worse |
| fossify | +137292.0 [+92230.0, +184740.0] worse |
| lawnchair | +64323.0 [+60849.0, +73080.0] worse |

**Memory after idle on Home: PSS + swapped PSS** (`mem_pss_plus_swap_kb`)

| launcher | anim 1x |
| --- | --- |
| tachyon-gpu | +6684.0 [-5601.0, +13068.0] same |
| stock | +39829.0 [+31445.0, +39954.0] worse |
| olauncher | +21513.0 [+13092.0, +21611.0] worse |
| kiss | +30656.0 [+20495.0, +30759.0] worse |
| pie | +20669.0 [+13200.0, +21133.0] worse |
| discreet | +28858.0 [+21264.0, +29289.0] worse |
| mlauncher | +26563.0 [+18964.0, +27075.0] worse |
| ulauncher | +30646.0 [+23027.0, +30807.0] worse |
| lastlauncher | +62500.0 [+54789.0, +63570.0] worse |
| minimalsf | +24059.0 [+15128.0, +24188.0] worse |
| kvaesitso | +82414.0 [+62761.0, +85442.0] worse |
| fossify | +137290.0 [+88193.0, +184738.0] worse |
| lawnchair | +64324.0 [+56806.0, +73077.0] worse |


## Within-round paired differences to tachyon (session drift control)

Per round, the median of the launcher's block minus the median of tachyon's block at the same animation scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions (full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. `consistent` = every round has the same sign.

**HOME from app: key to launcher first frame** (`home_first_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.1 (-4.1..+34.9; slower in 3/5) mixed | -1.2 (-4.0..+3.6; slower in 2/5) mixed |
| stock | +1.0 (-3.0..+2.8; slower in 3/5) mixed | -0.8 (-3.8..+6.8; slower in 1/5) mixed |
| olauncher | +0.4 (-7.7..+4.4; slower in 3/5) mixed | +3.7 (-1.6..+6.3; slower in 4/5) mixed |
| kiss | +1.7 (-0.2..+5.5; slower in 3/5) mixed | +4.5 (-2.3..+8.2; slower in 4/5) mixed |
| pie | -0.6 (-7.0..+3.9; slower in 2/5) mixed | +1.5 (-4.8..+7.8; slower in 3/5) mixed |
| discreet | -4.7 (-10.4..+9.2; slower in 2/5) mixed | -2.4 (-3.8..+11.0; slower in 2/5) mixed |
| mlauncher | +4.5 (-0.7..+8.5; slower in 4/5) mixed | +5.9 (-5.1..+10.1; slower in 4/5) mixed |
| ulauncher | -1.9 (-5.9..+4.0; slower in 2/5) mixed | +2.6 (-3.9..+7.4; slower in 3/5) mixed |
| lastlauncher | +17.6 (+14.9..+25.6; slower in 5/5) consistent slower | +26.7 (+18.1..+65.8; slower in 5/5) consistent slower |
| minimalsf | -1.5 (-4.4..+2.7; slower in 1/5) mixed | +1.0 (-0.9..+11.0; slower in 4/5) mixed |
| kvaesitso | +14.8 (+7.4..+15.5; slower in 5/5) consistent slower | +2.3 (-1.9..+5.7; slower in 4/5) mixed |
| fossify | +2.2 (+1.1..+8.5; slower in 5/5) consistent slower | +7.0 (-1.4..+11.2; slower in 4/5) mixed |
| lawnchair | -0.3 (-2.2..+5.4; slower in 2/5) mixed | -0.6 (-1.2..+6.4; slower in 2/5) mixed |

**HOME from app: key to transition finished** (`home_settled_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -0.5 (-4.6..+38.6; slower in 1/5) mixed | -3.0 (-4.3..+1.6; slower in 2/5) mixed |
| stock | +1.7 (-5.3..+4.7; slower in 3/5) mixed | -155.5 (-159.4..-144.4; slower in 0/5) consistent faster |
| olauncher | +0.0 (-6.8..+4.3; slower in 3/5) mixed | -266.2 (-268.5..-261.6; slower in 0/5) consistent faster |
| kiss | +1.8 (-1.5..+5.2; slower in 3/5) mixed | -263.8 (-269.2..-260.6; slower in 0/5) consistent faster |
| pie | +0.6 (-3.6..+5.4; slower in 3/5) mixed | -264.1 (-271.9..-259.8; slower in 0/5) consistent faster |
| discreet | -3.6 (-7.7..+7.1; slower in 2/5) mixed | -268.6 (-270.2..-257.4; slower in 0/5) consistent faster |
| mlauncher | +4.7 (+0.9..+9.0; slower in 5/5) consistent slower | -262.4 (-273.6..-260.3; slower in 0/5) consistent faster |
| ulauncher | -2.3 (-4.7..+4.9; slower in 2/5) mixed | -266.1 (-270.9..-261.3; slower in 0/5) consistent faster |
| lastlauncher | +23.3 (+18.5..+26.0; slower in 5/5) consistent slower | +26.6 (+15.7..+94.3; slower in 5/5) consistent slower |
| minimalsf | +0.3 (-1.1..+2.1; slower in 3/5) mixed | +0.2 (-2.3..+10.1; slower in 3/5) mixed |
| kvaesitso | +20.5 (+12.6..+22.7; slower in 5/5) consistent slower | -267.5 (-270.3..-263.0; slower in 0/5) consistent faster |
| fossify | +10.1 (+1.0..+13.8; slower in 5/5) consistent slower | -259.1 (-265.8..-251.7; slower in 0/5) consistent faster |
| lawnchair | -0.8 (-1.2..+5.2; slower in 1/5) mixed | -269.5 (-270.0..-261.5; slower in 0/5) consistent faster |

**Cold start (am start -W TotalTime)** (`cold_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +377.5 (+310.0..+553.5; slower in 5/5) consistent slower | +419.0 (+301.5..+551.0; slower in 5/5) consistent slower |
| olauncher | +99.0 (+82.5..+122.0; slower in 5/5) consistent slower | +95.5 (-68.5..+152.0; slower in 4/5) mixed |
| pie | +99.5 (+66.0..+111.0; slower in 5/5) consistent slower | +86.0 (-52.5..+155.0; slower in 4/5) mixed |
| discreet | +229.0 (+213.5..+268.5; slower in 5/5) consistent slower | +236.5 (+64.5..+274.5; slower in 5/5) consistent slower |
| mlauncher | +238.0 (+232.0..+295.5; slower in 5/5) consistent slower | +250.5 (+60.5..+320.0; slower in 5/5) consistent slower |
| ulauncher | +126.0 (+102.0..+173.5; slower in 5/5) consistent slower | +122.0 (-60.0..+139.0; slower in 4/5) mixed |
| lastlauncher | +680.0 (+628.5..+702.0; slower in 5/5) consistent slower | +655.0 (+646.5..+720.5; slower in 5/5) consistent slower |
| minimalsf | +200.0 (+191.0..+275.0; slower in 5/5) consistent slower | +227.5 (+69.0..+355.5; slower in 5/5) consistent slower |
| kvaesitso | +73.5 (+56.0..+79.5; slower in 5/5) consistent slower | +66.0 (-136.0..+89.0; slower in 4/5) mixed |
| fossify | +181.5 (+138.5..+204.5; slower in 5/5) consistent slower | +177.0 (-39.5..+293.0; slower in 4/5) mixed |
| lawnchair | +655.0 (+636.0..+862.0; slower in 5/5) consistent slower | +651.0 (+641.0..+891.5; slower in 5/5) consistent slower |

**Warm start, activity re-created (TotalTime)** (`warm_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +2.5 (-1.0..+7.5; slower in 4/5) mixed | +5.5 (-3.5..+12.0; slower in 4/5) mixed |
| stock | +34.5 (+28.0..+36.0; slower in 5/5) consistent slower | +32.0 (+28.0..+38.0; slower in 5/5) consistent slower |
| olauncher | +0.0 (-6.5..+6.0; slower in 2/5) mixed | +2.5 (-2.5..+8.5; slower in 3/5) mixed |
| kiss | +3.0 (-3.5..+10.0; slower in 3/5) mixed | +1.0 (-3.5..+8.5; slower in 3/5) mixed |
| pie | +0.5 (-11.0..+7.0; slower in 3/5) mixed | -1.0 (-5.5..+5.5; slower in 1/5) mixed |
| discreet | -2.5 (-7.0..+7.5; slower in 2/5) mixed | -2.5 (-3.5..+5.0; slower in 1/5) mixed |
| mlauncher | +10.5 (+4.0..+21.5; slower in 5/5) consistent slower | +7.5 (+2.0..+13.0; slower in 5/5) consistent slower |
| ulauncher | -4.0 (-6.0..+10.5; slower in 2/5) mixed | -2.0 (-8.0..-0.5; slower in 0/5) consistent faster |
| lastlauncher | +402.5 (+364.0..+670.0; slower in 5/5) consistent slower | +582.5 (+381.5..+636.0; slower in 5/5) consistent slower |
| minimalsf | +1.5 (-8.0..+3.0; slower in 3/5) mixed | -4.0 (-6.0..+4.0; slower in 1/5) mixed |
| kvaesitso | +0.0 (-4.5..+5.5; slower in 2/5) mixed | +1.0 (-2.5..+7.0; slower in 3/5) mixed |
| fossify | +6.0 (+3.0..+10.5; slower in 5/5) consistent slower | +13.5 (+3.5..+24.5; slower in 5/5) consistent slower |
| lawnchair | +93.0 (+82.0..+104.0; slower in 5/5) consistent slower | +92.5 (+83.5..+94.5; slower in 5/5) consistent slower |

**Hot start, HOME intent (TotalTime)** (`hot_start_total_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -1.0 (-2.0..+7.5; slower in 2/5) mixed | -0.5 (-3.0..+5.0; slower in 2/5) mixed |
| stock | +2.0 (-0.5..+10.0; slower in 3/5) mixed | +2.5 (-2.5..+10.5; slower in 4/5) mixed |
| olauncher | +3.0 (-1.0..+5.5; slower in 3/5) mixed | +2.0 (-2.0..+11.5; slower in 4/5) mixed |
| kiss | +1.5 (-2.0..+6.0; slower in 4/5) mixed | +5.0 (-1.0..+9.0; slower in 4/5) mixed |
| pie | +0.0 (-6.0..+4.5; slower in 2/5) mixed | +2.0 (-7.0..+9.0; slower in 3/5) mixed |
| discreet | -1.0 (-6.0..+4.5; slower in 2/5) mixed | +2.5 (-2.0..+9.0; slower in 4/5) mixed |
| mlauncher | +0.0 (-2.0..+4.0; slower in 2/5) mixed | +6.5 (+3.0..+12.5; slower in 5/5) consistent slower |
| ulauncher | +3.0 (-3.0..+11.5; slower in 4/5) mixed | +2.0 (-1.0..+7.0; slower in 3/5) mixed |
| lastlauncher | +19.0 (+17.0..+24.5; slower in 5/5) consistent slower | +23.0 (+14.0..+26.5; slower in 5/5) consistent slower |
| minimalsf | +0.0 (-5.5..+2.0; slower in 2/5) mixed | +3.0 (-1.0..+8.0; slower in 4/5) mixed |
| kvaesitso | +14.0 (+4.0..+16.0; slower in 5/5) consistent slower | +6.5 (-2.0..+11.5; slower in 3/5) mixed |
| fossify | +8.5 (+1.5..+8.5; slower in 5/5) consistent slower | +10.0 (+3.0..+15.0; slower in 5/5) consistent slower |
| lawnchair | +1.5 (-1.5..+8.0; slower in 3/5) mixed | +7.0 (+3.5..+7.5; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q1 'zeni']** (`search_decisive_input_to_frame_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -3.4 (-15.5..+49.8; slower in 2/5) mixed | -0.7 (-65.5..+45.2; slower in 2/5) mixed |
| stock | +21.8 (-1.8..+86.9; slower in 4/5) mixed | +40.9 (-44.6..+70.7; slower in 4/5) mixed |
| olauncher | +19.8 (-23.8..+43.7; slower in 4/5) mixed | +47.7 (-13.6..+112.1; slower in 4/5) mixed |
| kiss | +4.4 (-12.0..+18.7; slower in 3/5) mixed | +33.1 (-48.8..+75.2; slower in 3/5) mixed |
| pie | +25.4 (-13.5..+66.2; slower in 4/5) mixed | +10.2 (-15.2..+75.9; slower in 4/5) mixed |
| discreet | +14.0 (-3.0..+77.2; slower in 4/5) mixed | +0.2 (-32.0..+109.4; slower in 3/5) mixed |
| mlauncher | +19.0 (+16.0..+92.0; slower in 5/5) consistent slower | +11.4 (-60.5..+57.5; slower in 4/5) mixed |
| ulauncher | +13.1 (-16.8..+38.2; slower in 4/5) mixed | +2.5 (-26.6..+63.6; slower in 3/5) mixed |
| lastlauncher | +42.5 (+11.7..+133.2; slower in 5/5) consistent slower | +27.1 (-68.4..+62.0; slower in 4/5) mixed |
| minimalsf | +128.2 (+106.6..+150.2; slower in 5/5) consistent slower | +109.7 (+68.3..+1179.7; slower in 5/5) consistent slower |
| kvaesitso | +54.2 (+5.4..+96.9; slower in 5/5) consistent slower | +77.5 (-29.4..+88.0; slower in 4/5) mixed |
| fossify | +50.7 (+9.9..+87.9; slower in 5/5) consistent slower | +29.7 (+5.9..+41.0; slower in 5/5) consistent slower |
| lawnchair | +51.5 (+24.0..+74.4; slower in 5/5) consistent slower | +38.1 (+14.1..+97.5; slower in 5/5) consistent slower |

**Search: decisive input (last key/tap) to target first frame [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_decisive_input_to_frame_ms@q2`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -4.7 (-24.2..+7.7; slower in 2/5) mixed | +26.0 (-26.2..+44.9; slower in 3/5) mixed |
| stock | +7.5 (-31.3..+25.9; slower in 3/5) mixed | +23.5 (-16.1..+396.4; slower in 4/5) mixed |
| olauncher | +30.8 (-68.0..+211.2; slower in 4/5) mixed | +45.1 (-13.2..+55.3; slower in 4/5) mixed |
| kiss | -9.3 (-32.9..+28.5; slower in 2/5) mixed | +31.0 (-14.1..+40.6; slower in 3/5) mixed |
| pie | +1.7 (-33.6..+28.9; slower in 3/5) mixed | +14.4 (-39.3..+43.0; slower in 4/5) mixed |
| discreet | +33.1 (-4.3..+86.1; slower in 4/5) mixed | +57.8 (-4.6..+661.0; slower in 4/5) mixed |
| mlauncher | +24.4 (-36.5..+66.4; slower in 3/5) mixed | +5.2 (-40.7..+50.2; slower in 3/5) mixed |
| ulauncher | +30.4 (-49.9..+44.2; slower in 3/5) mixed | +32.2 (-31.7..+48.5; slower in 4/5) mixed |
| lastlauncher | +40.1 (-12.4..+87.8; slower in 4/5) mixed | +52.0 (-33.8..+80.6; slower in 4/5) mixed |
| minimalsf | +110.7 (+95.9..+249.6; slower in 5/5) consistent slower | +144.2 (+48.1..+769.6; slower in 5/5) consistent slower |
| kvaesitso | +42.1 (+1.5..+53.6; slower in 5/5) consistent slower | +27.9 (-26.0..+61.8; slower in 4/5) mixed |
| fossify | +23.6 (-41.7..+29.4; slower in 3/5) mixed | +48.7 (-9.2..+165.4; slower in 4/5) mixed |
| lawnchair | +33.7 (-23.3..+320.9; slower in 4/5) mixed | +35.3 (-17.6..+50.7; slower in 4/5) mixed |

**Search: decisive input (last key/tap) to target first frame [q3 'orre' -> Quiet Orrery (second word)]** (`search_decisive_input_to_frame_ms@q3`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.1 (-22.7..+27.2; slower in 3/5) mixed | +53.5 (-14.5..+308.0; slower in 3/5) mixed |
| stock | -10.6 (-23.8..+35.8; slower in 2/5) mixed | +16.4 (-8.0..+97.7; slower in 4/5) mixed |
| kiss | -17.4 (-24.6..+12.1; slower in 1/5) mixed | +27.9 (+5.3..+55.0; slower in 5/5) consistent slower |
| pie | -10.0 (-52.0..+420.6; slower in 1/5) mixed | +49.9 (+34.9..+152.7; slower in 5/5) consistent slower |
| mlauncher | -9.1 (-24.5..+34.2; slower in 2/5) mixed | +13.6 (-10.2..+64.5; slower in 3/5) mixed |
| kvaesitso | -4.0 (-21.2..+66.4; slower in 2/5) mixed | +65.9 (+6.6..+373.0; slower in 5/5) consistent slower |
| fossify | +3.7 (-16.6..+49.9; slower in 3/5) mixed | +46.3 (+14.7..+138.1; slower in 5/5) consistent slower |
| lawnchair | -3.9 (-42.6..+55.6; slower in 2/5) mixed | +21.2 (+16.1..+833.1; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q1 'zeni']** (`search_input_to_intent_ms`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | +0.1 (-0.2..+0.4; slower in 3/5) mixed | +0.1 (-0.1..+0.8; slower in 3/5) mixed |
| stock | +14.3 (+11.1..+16.7; slower in 5/5) consistent slower | +14.0 (+9.0..+15.8; slower in 5/5) consistent slower |
| olauncher | +9.9 (+5.6..+14.3; slower in 5/5) consistent slower | +10.4 (+6.8..+12.6; slower in 5/5) consistent slower |
| kiss | +0.1 (-0.2..+0.6; slower in 3/5) mixed | +0.6 (+0.1..+0.9; slower in 5/5) consistent slower |
| pie | +0.1 (-0.1..+1.2; slower in 4/5) mixed | +0.1 (-0.5..+0.4; slower in 3/5) mixed |
| discreet | -0.1 (-0.4..+0.3; slower in 1/5) mixed | +0.5 (+0.2..+1.8; slower in 5/5) consistent slower |
| mlauncher | +1.4 (+1.0..+2.4; slower in 5/5) consistent slower | +1.4 (+0.9..+2.0; slower in 5/5) consistent slower |
| ulauncher | +1.3 (+0.8..+1.5; slower in 5/5) consistent slower | +1.2 (+0.5..+1.5; slower in 5/5) consistent slower |
| lastlauncher | +13.7 (+12.7..+14.4; slower in 5/5) consistent slower | +13.6 (+12.6..+15.0; slower in 5/5) consistent slower |
| minimalsf | +102.2 (+100.7..+103.6; slower in 5/5) consistent slower | +101.8 (+100.0..+110.5; slower in 5/5) consistent slower |
| kvaesitso | +2.8 (+1.0..+16.5; slower in 5/5) consistent slower | +1.4 (+1.1..+3.3; slower in 5/5) consistent slower |
| fossify | +13.4 (+10.5..+14.4; slower in 5/5) consistent slower | +10.0 (+4.9..+11.3; slower in 5/5) consistent slower |
| lawnchair | +13.8 (+8.9..+17.0; slower in 5/5) consistent slower | +15.3 (+13.2..+18.2; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q2 'sumo' -> Sumo Scores (shared prefix)]** (`search_input_to_intent_ms@q2`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -0.0 (-0.4..+0.4; slower in 2/5) mixed | -0.1 (-0.1..+0.7; slower in 2/5) mixed |
| stock | +7.7 (+4.5..+11.0; slower in 5/5) consistent slower | +10.6 (+9.8..+12.6; slower in 5/5) consistent slower |
| olauncher | +12.6 (+7.4..+82.7; slower in 5/5) consistent slower | +6.1 (+4.7..+12.6; slower in 5/5) consistent slower |
| kiss | -0.1 (-0.6..+0.8; slower in 2/5) mixed | +0.7 (-0.3..+1.8; slower in 3/5) mixed |
| pie | -0.2 (-0.4..-0.0; slower in 0/5) consistent faster | -0.4 (-0.6..+0.3; slower in 2/5) mixed |
| discreet | -0.2 (-0.6..+0.1; slower in 1/5) mixed | +0.8 (+0.2..+39.1; slower in 5/5) consistent slower |
| mlauncher | +0.9 (+0.4..+1.1; slower in 5/5) consistent slower | +1.4 (+0.4..+1.7; slower in 5/5) consistent slower |
| ulauncher | +1.0 (+1.0..+2.1; slower in 5/5) consistent slower | +1.1 (+0.8..+2.5; slower in 5/5) consistent slower |
| lastlauncher | +13.0 (+12.8..+14.3; slower in 5/5) consistent slower | +13.3 (+12.8..+14.2; slower in 5/5) consistent slower |
| minimalsf | +101.0 (+100.3..+101.1; slower in 5/5) consistent slower | +100.8 (+100.4..+109.4; slower in 5/5) consistent slower |
| kvaesitso | +2.5 (+0.3..+8.8; slower in 5/5) consistent slower | +0.6 (-0.4..+2.9; slower in 4/5) mixed |
| fossify | +13.0 (+9.7..+13.3; slower in 5/5) consistent slower | +11.0 (+8.4..+32.3; slower in 5/5) consistent slower |
| lawnchair | +13.5 (+6.8..+16.8; slower in 5/5) consistent slower | +12.6 (+8.7..+14.6; slower in 5/5) consistent slower |

**Search: decisive input to launch intent (the launcher's own latency) [q3 'orre' -> Quiet Orrery (second word)]** (`search_input_to_intent_ms@q3`)

| launcher | anim 0x | anim 1x |
| --- | --- | --- |
| tachyon-gpu | -0.4 (-0.8..+0.9; slower in 2/5) mixed | +0.3 (-0.1..+2.9; slower in 4/5) mixed |
| stock | +14.1 (+7.7..+20.8; slower in 5/5) consistent slower | +9.0 (+7.2..+10.6; slower in 5/5) consistent slower |
| kiss | +0.1 (-0.6..+0.2; slower in 3/5) mixed | +0.0 (-0.4..+1.2; slower in 3/5) mixed |
| pie | +0.2 (-0.6..+0.5; slower in 3/5) mixed | -0.3 (-0.6..-0.2; slower in 0/5) consistent faster |
| mlauncher | +1.0 (-0.1..+18.6; slower in 4/5) mixed | +1.3 (+0.9..+3.2; slower in 5/5) consistent slower |
| kvaesitso | +1.4 (+1.0..+10.4; slower in 5/5) consistent slower | +1.7 (+0.1..+10.5; slower in 5/5) consistent slower |
| fossify | +9.9 (+6.4..+13.9; slower in 5/5) consistent slower | +13.9 (+12.5..+14.7; slower in 5/5) consistent slower |
| lawnchair | +12.2 (+10.9..+22.6; slower in 5/5) consistent slower | +10.8 (+10.1..+70.3; slower in 5/5) consistent slower |


## Host-load sensitivity (median of all ok rows vs rows with host load1 <= 10)

| metric | anim | launcher | median all (n) | median low-load (n) | shift |
| --- | --- | --- | --- | --- | --- |
| `cold_start_total_ms` | 0 | mlauncher | 378 (30) | 378 (24) | +0.0 |
| `cold_start_total_ms` | 1 | discreet | 389 (30) | 391 (29) | +2.0 |
| `cold_start_total_ms` | 1 | fossify | 327 (30) | 324 (11) | -3.0 |
| `cold_start_total_ms` | 1 | kiss | 360 (22) | 358 (17) | -2.0 |
| `cold_start_total_ms` | 1 | kvaesitso | 224.5 (30) | 234 (21) | +9.5 |
| `cold_start_total_ms` | 1 | lawnchair | 920.5 (30) | 920.5 (28) | +0.0 |
| `cold_start_total_ms` | 1 | minimalsf | 385 (30) | 426.5 (22) | +41.5 |
| `cold_start_total_ms` | 1 | olauncher | 261 (30) | 263 (23) | +2.0 |
| `cold_start_total_ms` | 1 | tachyon | 152.5 (30) | 152 (23) | -0.5 |
| `cold_start_total_ms` | 1 | tachyon-gpu | 633 (30) | 646 (27) | +13.0 |
| `cold_start_total_ms` | 1 | pie | 258 (30) | 259 (27) | +1.0 |
| `cold_start_total_ms` | 1 | ulauncher | 275.5 (30) | 275 (29) | -0.5 |
| `home_first_frame_ms` | 0 | kvaesitso | 35.6 (30) | 35.1 (17) | -0.5 |
| `home_first_frame_ms` | 0 | lastlauncher | 42.0 (30) | 41.5 (24) | -0.6 |
| `home_first_frame_ms` | 0 | lawnchair | 23.6 (30) | 23.4 (24) | -0.2 |
| `home_first_frame_ms` | 0 | mlauncher | 26.1 (30) | 27.3 (18) | +1.2 |
| `home_first_frame_ms` | 0 | olauncher | 22.5 (30) | 22.5 (24) | +0.0 |
| `home_first_frame_ms` | 0 | tachyon-gpu | 24.7 (30) | 23.3 (24) | -1.5 |
| `home_first_frame_ms` | 0 | stock | 21.6 (30) | 20.9 (24) | -0.7 |
| `home_first_frame_ms` | 1 | discreet | 21.9 (30) | 22.4 (24) | +0.4 |
| `home_first_frame_ms` | 1 | fossify | 26.3 (30) | 25.2 (13) | -1.2 |
| `home_first_frame_ms` | 1 | kiss | 24.9 (30) | 25.9 (20) | +1.0 |
| `home_first_frame_ms` | 1 | kvaesitso | 22.1 (30) | 24.3 (16) | +2.2 |
| `home_first_frame_ms` | 1 | lawnchair | 21.5 (30) | 20 (20) | -1.5 |
| `home_first_frame_ms` | 1 | minimalsf | 22.7 (30) | 22.5 (24) | -0.2 |
| `home_first_frame_ms` | 1 | mlauncher | 25.0 (30) | 25.0 (24) | +0.0 |
| `home_first_frame_ms` | 1 | olauncher | 23.0 (30) | 22.9 (18) | -0.2 |
| `home_first_frame_ms` | 1 | tachyon | 18.8 (30) | 18.8 (28) | +0.0 |
| `home_first_frame_ms` | 1 | pie | 23.9 (30) | 24.6 (22) | +0.6 |
| `home_first_frame_ms` | 1 | stock | 20.7 (30) | 20.7 (20) | +0.0 |
| `home_settled_ms` | 0 | kvaesitso | 51.0 (30) | 50.0 (17) | -0.9 |
| `home_settled_ms` | 0 | lastlauncher | 56.3 (30) | 56.3 (24) | +0.0 |
| `home_settled_ms` | 0 | lawnchair | 33.6 (30) | 33.6 (24) | +0.0 |
| `home_settled_ms` | 0 | mlauncher | 37.1 (30) | 37.3 (18) | +0.2 |
| `home_settled_ms` | 0 | olauncher | 32.7 (30) | 32.5 (24) | -0.2 |
| `home_settled_ms` | 0 | tachyon-gpu | 33.7 (30) | 32.4 (24) | -1.3 |
| `home_settled_ms` | 0 | stock | 32.9 (30) | 31.5 (24) | -1.3 |
| `home_settled_ms` | 1 | discreet | 266.9 (30) | 267.4 (24) | +0.5 |
| `home_settled_ms` | 1 | fossify | 274.2 (30) | 266.8 (13) | -7.4 |
| `home_settled_ms` | 1 | kiss | 268.8 (30) | 268.9 (20) | +0.1 |
| `home_settled_ms` | 1 | kvaesitso | 264.1 (30) | 268.0 (16) | +3.9 |
| `home_settled_ms` | 1 | lawnchair | 263.2 (30) | 262.9 (20) | -0.3 |
| `home_settled_ms` | 1 | minimalsf | 534.0 (30) | 532.9 (24) | -1.1 |
| `home_settled_ms` | 1 | mlauncher | 266.5 (30) | 266.5 (24) | +0.0 |
| `home_settled_ms` | 1 | olauncher | 266.4 (30) | 265.2 (18) | -1.2 |
| `home_settled_ms` | 1 | tachyon | 530.3 (30) | 530.1 (28) | -0.2 |
| `home_settled_ms` | 1 | pie | 268.1 (30) | 268.4 (22) | +0.2 |
| `home_settled_ms` | 1 | stock | 378.5 (30) | 378.2 (20) | -0.3 |
| `hot_start_total_ms` | 0 | kvaesitso | 30 (30) | 30 (23) | +0.0 |
| `hot_start_total_ms` | 0 | lastlauncher | 39.5 (30) | 39 (25) | -0.5 |
| `hot_start_total_ms` | 0 | lawnchair | 22 (30) | 22 (24) | +0.0 |
| `hot_start_total_ms` | 0 | mlauncher | 20.5 (30) | 21 (18) | +0.5 |
| `hot_start_total_ms` | 0 | olauncher | 20.5 (30) | 20 (25) | -0.5 |
| `hot_start_total_ms` | 0 | stock | 22 (30) | 23 (24) | +1.0 |
| `hot_start_total_ms` | 1 | discreet | 20 (30) | 20 (22) | +0.0 |
| `hot_start_total_ms` | 1 | fossify | 27 (30) | 25 (8) | -2.0 |
| `hot_start_total_ms` | 1 | kiss | 21 (30) | 21 (13) | +0.0 |
| `hot_start_total_ms` | 1 | kvaesitso | 21 (30) | 23.5 (14) | +2.5 |
| `hot_start_total_ms` | 1 | lawnchair | 22 (30) | 22 (15) | +0.0 |
| `hot_start_total_ms` | 1 | minimalsf | 20 (30) | 20 (24) | +0.0 |
| `hot_start_total_ms` | 1 | olauncher | 21 (30) | 22 (18) | +1.0 |
| `hot_start_total_ms` | 1 | tachyon | 14.5 (30) | 14 (27) | -0.5 |
| `hot_start_total_ms` | 1 | tachyon-gpu | 18.5 (30) | 18.5 (28) | +0.0 |
| `hot_start_total_ms` | 1 | pie | 19 (30) | 19 (18) | +0.0 |
| `hot_start_total_ms` | 1 | stock | 21 (30) | 20 (18) | -1.0 |
| `mem_pss_kb` | 1 | tachyon | 14326 (3) | 15988 (2) | +1662.0 |
| `mem_pss_kb` | 1 | stock | 54150 (3) | 54170.5 (2) | +20.5 |
| `mem_pss_plus_swap_kb` | 1 | tachyon | 14654 (3) | 18336 (2) | +3682.0 |
| `mem_pss_plus_swap_kb` | 1 | stock | 54483 (3) | 54501 (2) | +18.0 |
| `search_decisive_input_to_frame_ms` | 0 | fossify | 316.4 (20) | 310.0 (18) | -6.4 |
| `search_decisive_input_to_frame_ms` | 0 | kvaesitso | 333.7 (20) | 312.3 (8) | -21.4 |
| `search_decisive_input_to_frame_ms` | 0 | lastlauncher | 325.5 (20) | 340.3 (16) | +14.9 |
| `search_decisive_input_to_frame_ms` | 0 | lawnchair | 325.7 (20) | 325.7 (16) | +0.0 |
| `search_decisive_input_to_frame_ms` | 0 | minimalsf | 396.2 (20) | 396.2 (16) | +0.0 |
| `search_decisive_input_to_frame_ms` | 0 | mlauncher | 305.3 (20) | 300.6 (14) | -4.7 |
| `search_decisive_input_to_frame_ms` | 0 | olauncher | 290.3 (20) | 287.5 (16) | -2.8 |
| `search_decisive_input_to_frame_ms` | 0 | tachyon-gpu | 274.2 (20) | 276.2 (19) | +1.9 |
| `search_decisive_input_to_frame_ms` | 0 | pie | 282.3 (19) | 281.7 (18) | -0.5 |
| `search_decisive_input_to_frame_ms` | 0 | stock | 284.6 (19) | 283.5 (15) | -1.1 |
| `search_decisive_input_to_frame_ms` | 1 | discreet | 344.6 (20) | 322.8 (15) | -21.9 |
| `search_decisive_input_to_frame_ms` | 1 | fossify | 340.5 (20) | 347.0 (16) | +6.4 |
| `search_decisive_input_to_frame_ms` | 1 | kiss | 326.8 (20) | 327.6 (15) | +0.9 |
| `search_decisive_input_to_frame_ms` | 1 | kvaesitso | 362.3 (20) | 348.3 (7) | -14.0 |
| `search_decisive_input_to_frame_ms` | 1 | lawnchair | 348.1 (20) | 362.4 (13) | +14.3 |
| `search_decisive_input_to_frame_ms` | 1 | minimalsf | 416.1 (19) | 416.1 (13) | +0.0 |
| `search_decisive_input_to_frame_ms` | 1 | mlauncher | 335.2 (20) | 354.8 (16) | +19.6 |
| `search_decisive_input_to_frame_ms` | 1 | olauncher | 376.3 (20) | 394.4 (11) | +18.1 |
| `search_decisive_input_to_frame_ms` | 1 | tachyon-gpu | 313.0 (20) | 297.2 (17) | -15.8 |
| `search_decisive_input_to_frame_ms` | 1 | pie | 326.5 (20) | 320.2 (17) | -6.3 |
| `search_decisive_input_to_frame_ms` | 1 | stock | 342.3 (20) | 352.8 (14) | +10.5 |
| `search_decisive_input_to_frame_ms` | 1 | ulauncher | 333.1 (20) | 332.8 (19) | -0.3 |
| `search_decisive_input_to_frame_ms@q2` | 0 | kvaesitso | 315.4 (10) | 303.4 (5) | -11.9 |
| `search_decisive_input_to_frame_ms@q2` | 0 | lastlauncher | 312.7 (10) | 312.7 (8) | +0.0 |
| `search_decisive_input_to_frame_ms@q2` | 0 | lawnchair | 314.9 (10) | 314.9 (8) | +0.0 |
| `search_decisive_input_to_frame_ms@q2` | 0 | minimalsf | 380.5 (10) | 373.0 (8) | -7.5 |
| `search_decisive_input_to_frame_ms@q2` | 0 | mlauncher | 297.9 (10) | 287.8 (7) | -10.1 |
| `search_decisive_input_to_frame_ms@q2` | 0 | olauncher | 299.2 (10) | 298.7 (8) | -0.5 |
| `search_decisive_input_to_frame_ms@q2` | 0 | tachyon-gpu | 275.5 (10) | 280.8 (9) | +5.3 |
| `search_decisive_input_to_frame_ms@q2` | 0 | stock | 289.5 (8) | 279.7 (6) | -9.7 |
| `search_decisive_input_to_frame_ms@q2` | 1 | discreet | 351.4 (10) | 351.4 (8) | +0.0 |
| `search_decisive_input_to_frame_ms@q2` | 1 | fossify | 328.6 (10) | 325.0 (7) | -3.6 |
| `search_decisive_input_to_frame_ms@q2` | 1 | kiss | 318.6 (10) | 318.6 (8) | +0.0 |
| `search_decisive_input_to_frame_ms@q2` | 1 | kvaesitso | 334.8 (10) | 325.3 (2) | -9.5 |
| `search_decisive_input_to_frame_ms@q2` | 1 | lawnchair | 336.5 (10) | 329.1 (7) | -7.4 |
| `search_decisive_input_to_frame_ms@q2` | 1 | minimalsf | 430.1 (10) | 447.3 (8) | +17.2 |
| `search_decisive_input_to_frame_ms@q2` | 1 | mlauncher | 330.4 (10) | 335.4 (8) | +5.0 |
| `search_decisive_input_to_frame_ms@q2` | 1 | olauncher | 333.4 (10) | 330.8 (6) | -2.5 |
| `search_decisive_input_to_frame_ms@q2` | 1 | tachyon | 301.4 (10) | 296.6 (9) | -4.8 |
| `search_decisive_input_to_frame_ms@q2` | 1 | tachyon-gpu | 332.1 (10) | 314.1 (8) | -18.0 |
| `search_decisive_input_to_frame_ms@q2` | 1 | pie | 322.9 (10) | 321.2 (8) | -1.8 |
| `search_decisive_input_to_frame_ms@q2` | 1 | stock | 326.1 (10) | 381.9 (6) | +55.9 |
| `search_decisive_input_to_frame_ms@q3` | 0 | fossify | 281.6 (10) | 281.2 (9) | -0.4 |
| `search_decisive_input_to_frame_ms@q3` | 0 | kvaesitso | 312.2 (10) | 288.6 (5) | -23.6 |
| `search_decisive_input_to_frame_ms@q3` | 0 | lawnchair | 290.9 (10) | 289.8 (9) | -1.1 |
| `search_decisive_input_to_frame_ms@q3` | 0 | mlauncher | 309.3 (10) | 291.7 (8) | -17.6 |
| `search_decisive_input_to_frame_ms@q3` | 0 | tachyon-gpu | 282.0 (10) | 284.5 (9) | +2.5 |
| `search_decisive_input_to_frame_ms@q3` | 0 | stock | 305.1 (9) | 306.1 (8) | +1.0 |
| `search_decisive_input_to_frame_ms@q3` | 1 | fossify | 344.7 (10) | 342.1 (9) | -2.6 |
| `search_decisive_input_to_frame_ms@q3` | 1 | kiss | 341.2 (10) | 341.2 (8) | +0.0 |
| `search_decisive_input_to_frame_ms@q3` | 1 | kvaesitso | 356.2 (10) | 441.9 (4) | +85.7 |
| `search_decisive_input_to_frame_ms@q3` | 1 | lawnchair | 341.2 (10) | 328.9 (6) | -12.3 |
| `search_decisive_input_to_frame_ms@q3` | 1 | mlauncher | 331.2 (10) | 339.9 (8) | +8.7 |
| `search_decisive_input_to_frame_ms@q3` | 1 | tachyon-gpu | 366.9 (10) | 315.5 (8) | -51.4 |
| `search_decisive_input_to_frame_ms@q3` | 1 | pie | 355.4 (10) | 354.0 (7) | -1.4 |
| `search_decisive_input_to_frame_ms@q3` | 1 | stock | 333.8 (10) | 358.0 (6) | +24.2 |
| `search_input_to_intent_ms` | 0 | fossify | 17.2 (20) | 17.2 (18) | +0.0 |
| `search_input_to_intent_ms` | 0 | kvaesitso | 5.9 (20) | 5.2 (8) | -0.7 |
| `search_input_to_intent_ms` | 0 | lastlauncher | 17.5 (20) | 17.1 (16) | -0.4 |
| `search_input_to_intent_ms` | 0 | lawnchair | 16.5 (20) | 15.4 (16) | -1.2 |
| `search_input_to_intent_ms` | 0 | minimalsf | 106.3 (20) | 106.1 (16) | -0.2 |
| `search_input_to_intent_ms` | 0 | mlauncher | 5.4 (20) | 5.3 (14) | -0.1 |
| `search_input_to_intent_ms` | 0 | olauncher | 14.1 (20) | 14.8 (16) | +0.7 |
| `search_input_to_intent_ms` | 0 | tachyon-gpu | 3.8 (20) | 3.8 (19) | -0.1 |
| `search_input_to_intent_ms` | 0 | pie | 4.0 (19) | 3.9 (18) | -0.1 |
| `search_input_to_intent_ms` | 0 | stock | 19.6 (19) | 19.6 (15) | +0.0 |
| `search_input_to_intent_ms` | 1 | discreet | 4.5 (20) | 4.6 (15) | +0.0 |
| `search_input_to_intent_ms` | 1 | fossify | 12.2 (20) | 11.4 (16) | -0.8 |
| `search_input_to_intent_ms` | 1 | kiss | 4.4 (20) | 4.4 (15) | -0.0 |
| `search_input_to_intent_ms` | 1 | kvaesitso | 6.0 (20) | 4.0 (7) | -2.0 |
| `search_input_to_intent_ms` | 1 | lawnchair | 20.2 (20) | 20.6 (13) | +0.4 |
| `search_input_to_intent_ms` | 1 | minimalsf | 105.1 (19) | 105.0 (13) | -0.2 |
| `search_input_to_intent_ms` | 1 | mlauncher | 5.5 (20) | 5.5 (16) | -0.1 |
| `search_input_to_intent_ms` | 1 | olauncher | 13.3 (20) | 12.6 (11) | -0.7 |
| `search_input_to_intent_ms` | 1 | tachyon-gpu | 4.0 (20) | 4.0 (17) | -0.0 |
| `search_input_to_intent_ms` | 1 | pie | 3.9 (20) | 3.9 (17) | -0.0 |
| `search_input_to_intent_ms` | 1 | stock | 17.2 (20) | 16.6 (14) | -0.6 |
| `search_input_to_intent_ms` | 1 | ulauncher | 4.9 (20) | 4.9 (19) | +0.0 |
| `search_input_to_intent_ms@q2` | 0 | kvaesitso | 4.8 (10) | 4.4 (5) | -0.3 |
| `search_input_to_intent_ms@q2` | 0 | lastlauncher | 17.2 (10) | 17.1 (8) | -0.1 |
| `search_input_to_intent_ms@q2` | 0 | lawnchair | 16.5 (10) | 16.5 (8) | +0.0 |
| `search_input_to_intent_ms@q2` | 0 | minimalsf | 104.9 (10) | 104.9 (8) | +0.0 |
| `search_input_to_intent_ms@q2` | 0 | mlauncher | 5.1 (10) | 5.3 (7) | +0.1 |
| `search_input_to_intent_ms@q2` | 0 | olauncher | 16.6 (10) | 14.7 (8) | -2.0 |
| `search_input_to_intent_ms@q2` | 0 | tachyon-gpu | 4.1 (10) | 4.0 (9) | -0.0 |
| `search_input_to_intent_ms@q2` | 0 | stock | 9.7 (8) | 9.7 (6) | +0.0 |
| `search_input_to_intent_ms@q2` | 1 | discreet | 4.9 (10) | 5.2 (8) | +0.3 |
| `search_input_to_intent_ms@q2` | 1 | fossify | 16.0 (10) | 16.2 (7) | +0.2 |
| `search_input_to_intent_ms@q2` | 1 | kiss | 4.5 (10) | 4.5 (8) | +0.0 |
| `search_input_to_intent_ms@q2` | 1 | kvaesitso | 4.9 (10) | 3.6 (2) | -1.3 |
| `search_input_to_intent_ms@q2` | 1 | lawnchair | 16.6 (10) | 13.9 (7) | -2.6 |
| `search_input_to_intent_ms@q2` | 1 | minimalsf | 105.1 (10) | 105.1 (8) | +0.0 |
| `search_input_to_intent_ms@q2` | 1 | mlauncher | 5.3 (10) | 5.3 (8) | -0.0 |
| `search_input_to_intent_ms@q2` | 1 | olauncher | 11.4 (10) | 10.7 (6) | -0.7 |
| `search_input_to_intent_ms@q2` | 1 | tachyon | 4.2 (10) | 4.2 (9) | +0.1 |
| `search_input_to_intent_ms@q2` | 1 | tachyon-gpu | 4.2 (10) | 4.1 (8) | -0.1 |
| `search_input_to_intent_ms@q2` | 1 | pie | 3.8 (10) | 3.8 (8) | +0.0 |
| `search_input_to_intent_ms@q2` | 1 | stock | 16.1 (10) | 16.5 (6) | +0.5 |
| `search_input_to_intent_ms@q3` | 0 | fossify | 14.8 (10) | 15.0 (9) | +0.2 |
| `search_input_to_intent_ms@q3` | 0 | kvaesitso | 5.9 (10) | 6.0 (5) | +0.2 |
| `search_input_to_intent_ms@q3` | 0 | lawnchair | 16.6 (10) | 12.7 (9) | -3.9 |
| `search_input_to_intent_ms@q3` | 0 | mlauncher | 4.9 (10) | 4.9 (8) | +0.0 |
| `search_input_to_intent_ms@q3` | 0 | tachyon-gpu | 4.2 (10) | 4.2 (9) | +0.0 |
| `search_input_to_intent_ms@q3` | 0 | stock | 15.2 (9) | 15.1 (8) | -0.0 |
| `search_input_to_intent_ms@q3` | 1 | fossify | 18.3 (10) | 18.2 (9) | -0.1 |
| `search_input_to_intent_ms@q3` | 1 | kiss | 4.1 (10) | 4.1 (8) | +0.0 |
| `search_input_to_intent_ms@q3` | 1 | kvaesitso | 4.7 (10) | 4.4 (4) | -0.4 |
| `search_input_to_intent_ms@q3` | 1 | lawnchair | 16.6 (10) | 14.2 (6) | -2.5 |
| `search_input_to_intent_ms@q3` | 1 | mlauncher | 5.2 (10) | 5.3 (8) | +0.1 |
| `search_input_to_intent_ms@q3` | 1 | tachyon-gpu | 4.2 (10) | 4.2 (8) | +0.0 |
| `search_input_to_intent_ms@q3` | 1 | pie | 3.7 (10) | 3.7 (7) | -0.0 |
| `search_input_to_intent_ms@q3` | 1 | stock | 11.8 (10) | 12.7 (6) | +0.9 |
| `warm_start_total_ms` | 0 | kvaesitso | 27 (30) | 27 (26) | +0.0 |
| `warm_start_total_ms` | 0 | lawnchair | 116.5 (30) | 117 (25) | +0.5 |
| `warm_start_total_ms` | 0 | mlauncher | 34 (30) | 33 (22) | -1.0 |
| `warm_start_total_ms` | 0 | tachyon | 27.5 (30) | 28 (29) | +0.5 |
| `warm_start_total_ms` | 0 | stock | 58.5 (30) | 58.5 (24) | +0.0 |
| `warm_start_total_ms` | 1 | discreet | 25.5 (30) | 25.5 (18) | +0.0 |
| `warm_start_total_ms` | 1 | fossify | 35 (30) | 50 (7) | +15.0 |
| `warm_start_total_ms` | 1 | kiss | 27 (30) | 26 (14) | -1.0 |
| `warm_start_total_ms` | 1 | kvaesitso | 26 (30) | 26 (15) | +0.0 |
| `warm_start_total_ms` | 1 | lawnchair | 116 (30) | 115 (24) | -1.0 |
| `warm_start_total_ms` | 1 | minimalsf | 22.5 (30) | 22 (24) | -0.5 |
| `warm_start_total_ms` | 1 | olauncher | 27.5 (30) | 26 (20) | -1.5 |
| `warm_start_total_ms` | 1 | tachyon | 25.5 (30) | 26.5 (22) | +1.0 |
| `warm_start_total_ms` | 1 | tachyon-gpu | 31 (30) | 31 (28) | +0.0 |
| `warm_start_total_ms` | 1 | pie | 24 (30) | 24 (21) | +0.0 |
| `warm_start_total_ms` | 1 | stock | 58.5 (30) | 56 (21) | -2.5 |

## Failed, invalid and outlier runs (kept in the raw data)

- discreet `cold_start_total_ms` anim 0: outliers (Tukey) 555, 2408, 585
- discreet `cold_start_total_ms` anim 1: outliers (Tukey) 2647, 1784
- discreet `cold_start_wait_ms` anim 0: outliers (Tukey) 558, 2412, 592
- discreet `cold_start_wait_ms` anim 1: outliers (Tukey) 2651, 1788
- discreet `home_settled_ms` anim 1: outliers (Tukey) 290.3
- discreet `hot_start_total_ms` anim 0: outliers (Tukey) 34
- discreet `hot_start_total_ms` anim 1: outliers (Tukey) 62, 35
- discreet `hot_start_wait_ms` anim 0: outliers (Tukey) 41
- discreet `hot_start_wait_ms` anim 1: outliers (Tukey) 65, 41
- discreet `scroll_frame_p90_ms` anim 1: outliers (Tukey) 25, 19
- discreet `scroll_frame_p99_ms` anim 1: outliers (Tukey) 61
- discreet `scroll_frames` anim 1: outliers (Tukey) 144
- discreet `scroll_frames_per_fling` anim 1: outliers (Tukey) 20.7, 20.6
- discreet `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 18.5, 14.6
- discreet `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 534.0
- discreet `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 495.2, 497.1, 2302.6
- discreet `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 1514.8
- discreet `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_decisive_input_to_frame_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_input_to_intent_ms` anim 0: outliers (Tukey) 5.1, 37.6
- discreet `search_input_to_intent_ms` anim 1: outliers (Tukey) 35.0, 9.4
- discreet `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 80.5
- discreet `search_input_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_input_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_key_to_intent_ms` anim 0: outliers (Tukey) 692.4, 671.1, 686.4
- discreet `search_key_to_intent_ms` anim 1: outliers (Tukey) 705.9, 715.2, 737.2, 698.8
- discreet `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 777.2, 708.1
- discreet `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 749.9, 2422.2
- discreet `search_key_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_key_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1216.7
- discreet `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 3030.4
- discreet `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1239.4
- discreet `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 3856.5
- discreet `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_to_app_ex_wait_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_to_app_ms` anim 0: outliers (Tukey) 1216.7
- discreet `search_to_app_ms` anim 1: outliers (Tukey) 3030.4
- discreet `search_to_app_ms@q2` anim 0: outliers (Tukey) 1239.4
- discreet `search_to_app_ms@q2` anim 1: outliers (Tukey) 3856.5
- discreet `search_to_app_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_to_app_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_user_steps@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `search_user_steps@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.vincent_falzon.discreetlauncher)
- discreet `warm_start_total_ms` anim 1: outliers (Tukey) 139
- discreet `warm_start_wait_ms` anim 1: outliers (Tukey) 42, 147, 39, 39
- fossify `cold_start_total_ms` anim 0: outliers (Tukey) 1129, 510, 489, 7127
- fossify `cold_start_total_ms` anim 1: outliers (Tukey) 185, 1897, 523, 544, 2820, 565
- fossify `cold_start_wait_ms` anim 0: outliers (Tukey) 1130, 512, 494, 7131
- fossify `cold_start_wait_ms` anim 1: outliers (Tukey) 186, 1904, 524, 561, 2824, 567
- fossify `home_first_frame_ms` anim 0: outliers (Tukey) 44.4, 44.6, 86.1
- fossify `home_first_frame_ms` anim 1: outliers (Tukey) 93.8
- fossify `home_settled_ms` anim 0: outliers (Tukey) 96.5
- fossify `home_settled_ms` anim 1: outliers (Tukey) 349.1
- fossify `hot_start_total_ms` anim 1: outliers (Tukey) 52
- fossify `hot_start_wait_ms` anim 1: outliers (Tukey) 58
- fossify `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 5.6
- fossify `scroll_frame_p90_ms` anim 1: outliers (Tukey) 28, 27
- fossify `scroll_frames` anim 1: outliers (Tukey) 218, 215
- fossify `scroll_frames_per_fling` anim 1: outliers (Tukey) 31.1, 30.7
- fossify `scroll_janky_pct` anim 1: outliers (Tukey) 5.6
- fossify `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 527.3
- fossify `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 1146.7
- fossify `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 623.8
- fossify `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 525.8, 402.4
- fossify `search_decisive_input_to_frame_ms@q3` anim 1: outliers (Tukey) 542.8, 565.2
- fossify `search_input_to_intent_ms` anim 0: outliers (Tukey) 49.5
- fossify `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 52.2
- fossify `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 7.7, 20.4, 6.5, 21.3
- fossify `search_key_to_intent_ms` anim 1: outliers (Tukey) 1098.5
- fossify `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 1116.8
- fossify `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 1130.4
- fossify `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1259.0
- fossify `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1846.5
- fossify `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1101.6
- fossify `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 1379.1
- fossify `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1263.8
- fossify `search_to_app_ex_wait_ms@q3` anim 1: outliers (Tukey) 1294.7, 1328.8
- fossify `search_to_app_ms` anim 0: outliers (Tukey) 1559.0
- fossify `search_to_app_ms` anim 1: outliers (Tukey) 2146.5
- fossify `search_to_app_ms@q2` anim 0: outliers (Tukey) 1401.6
- fossify `search_to_app_ms@q2` anim 1: outliers (Tukey) 1679.1
- fossify `search_to_app_ms@q3` anim 0: outliers (Tukey) 1563.8
- fossify `search_to_app_ms@q3` anim 1: outliers (Tukey) 1594.7, 1628.8
- fossify `warm_start_total_ms` anim 0: outliers (Tukey) 46
- fossify `warm_start_total_ms` anim 1: outliers (Tukey) 58, 74, 95, 183
- fossify `warm_start_wait_ms` anim 0: outliers (Tukey) 60
- fossify `warm_start_wait_ms` anim 1: outliers (Tukey) 100, 446
- kiss `cold_start_total_ms` anim 0: 0 invalid, 11 failed, 0 wrong app, 0 wrong on Enter: no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 383
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 400
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 414
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 422
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 445
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 479
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 491
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 533
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 544
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 628
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 971
Complete | outliers (Tukey) 816
- kiss `cold_start_total_ms` anim 1: 0 invalid, 8 failed, 0 wrong app, 0 wrong on Enter: no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 398
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 404
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 409
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 418
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 535
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 614
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 803
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 805
Complete | outliers (Tukey) 591
- kiss `cold_start_wait_ms` anim 0: 0 invalid, 11 failed, 0 wrong app, 0 wrong on Enter: no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 383
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 400
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 414
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 422
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 445
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 479
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 491
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 533
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 544
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 628
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 971
Complete | outliers (Tukey) 825
- kiss `cold_start_wait_ms` anim 1: 0 invalid, 8 failed, 0 wrong app, 0 wrong on Enter: no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 398
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 404
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 409
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 418
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 535
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 614
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 803
Complete; no TotalTime: iss/.MainActivity }
Status: ok
LaunchState: UNKNOWN (0)
Activity: com.google.android.permissioncontroller/com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
WaitTime: 805
Complete | outliers (Tukey) 595
- kiss `home_first_frame_ms` anim 0: outliers (Tukey) 40.1
- kiss `home_first_frame_ms` anim 1: outliers (Tukey) 56.6
- kiss `home_settled_ms` anim 1: outliers (Tukey) 299.8, 290.9
- kiss `hot_start_total_ms` anim 1: outliers (Tukey) 59
- kiss `hot_start_wait_ms` anim 0: outliers (Tukey) 19, 33
- kiss `hot_start_wait_ms` anim 1: outliers (Tukey) 64
- kiss `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 3.2, 4.7
- kiss `scroll_frame_p99_ms` anim 1: outliers (Tukey) 65, 89
- kiss `scroll_frames` anim 1: outliers (Tukey) 373, 404
- kiss `scroll_frames_per_fling` anim 1: outliers (Tukey) 53.3, 57.7
- kiss `scroll_janky_pct` anim 1: outliers (Tukey) 3.2, 4.7
- kiss `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 320.6, 365.2, 361.9
- kiss `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 1102.5
- kiss `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 360.2
- kiss `search_input_to_intent_ms` anim 0: outliers (Tukey) 5.0, 5.3, 4.9
- kiss `search_input_to_intent_ms` anim 1: outliers (Tukey) 6.6
- kiss `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 7.2
- kiss `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 5.1
- kiss `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 6.9
- kiss `search_key_to_intent_ms` anim 0: outliers (Tukey) 653.3, 704.7
- kiss `search_key_to_intent_ms` anim 1: outliers (Tukey) 686.7, 687.6, 766.5
- kiss `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 695.0
- kiss `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 686.9, 720.6
- kiss `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1020.3, 1017.3
- kiss `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1763.7
- kiss `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1020.0
- kiss `search_to_app_ms` anim 0: outliers (Tukey) 1020.3, 1017.3
- kiss `search_to_app_ms` anim 1: outliers (Tukey) 1763.7
- kiss `search_to_app_ms@q3` anim 0: outliers (Tukey) 1020.0
- kiss `warm_start_wait_ms` anim 1: outliers (Tukey) 42, 42, 46, 42, 43, 26, 25, 26
- kvaesitso `cold_start_total_ms` anim 0: outliers (Tukey) 370, 2172, 3078
- kvaesitso `cold_start_total_ms` anim 1: outliers (Tukey) 2732, 3527, 6407
- kvaesitso `cold_start_wait_ms` anim 0: outliers (Tukey) 384, 2183, 3091
- kvaesitso `cold_start_wait_ms` anim 1: outliers (Tukey) 2743, 3542, 6418
- kvaesitso `home_first_frame_ms` anim 0: outliers (Tukey) 54.5, 51.2
- kvaesitso `home_first_frame_ms` anim 1: outliers (Tukey) 39.8
- kvaesitso `home_settled_ms` anim 1: outliers (Tukey) 294.8
- kvaesitso `hot_start_total_ms` anim 0: outliers (Tukey) 107, 97, 97, 142, 130
- kvaesitso `hot_start_total_ms` anim 1: outliers (Tukey) 94
- kvaesitso `hot_start_wait_ms` anim 0: outliers (Tukey) 118, 104, 102, 147, 135
- kvaesitso `hot_start_wait_ms` anim 1: outliers (Tukey) 45, 44, 98
- kvaesitso `scroll_deadline_missed_pct` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082
- kvaesitso `scroll_frame_p50_ms` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082
- kvaesitso `scroll_frame_p90_ms` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082
- kvaesitso `scroll_frame_p99_ms` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082
- kvaesitso `scroll_frames` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082 | outliers (Tukey) 211
- kvaesitso `scroll_frames_per_fling` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082 | outliers (Tukey) 52.8
- kvaesitso `scroll_janky_legacy_pct` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082 | outliers (Tukey) 0
- kvaesitso `scroll_janky_pct` anim 1: 1 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: top activity after flings: bench.stub.s082
- kvaesitso `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 1130.5, 1160.2
- kvaesitso `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 788.6
- kvaesitso `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 495.5
- kvaesitso `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 414.0
- kvaesitso `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 474.2
- kvaesitso `search_decisive_input_to_frame_ms@q3` anim 1: outliers (Tukey) 1002.1
- kvaesitso `search_input_to_intent_ms` anim 0: outliers (Tukey) 22.2, 24.9, 22.8, 21.1
- kvaesitso `search_input_to_intent_ms` anim 1: outliers (Tukey) 36.5, 25.8, 19.8, 29.8
- kvaesitso `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 21.9, 19.4
- kvaesitso `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 8.9
- kvaesitso `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 21.1
- kvaesitso `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 25.1, 16.0
- kvaesitso `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1887.1, 1942.2
- kvaesitso `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1585.0
- kvaesitso `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1234.2
- kvaesitso `search_to_app_ex_wait_ms@q3` anim 1: outliers (Tukey) 1838.7, 1342.2
- kvaesitso `search_to_app_ms` anim 0: outliers (Tukey) 1887.1, 1942.2
- kvaesitso `search_to_app_ms` anim 1: outliers (Tukey) 1585.0
- kvaesitso `search_to_app_ms@q2` anim 0: outliers (Tukey) 1234.2
- kvaesitso `search_to_app_ms@q3` anim 1: outliers (Tukey) 1838.7, 1342.2
- kvaesitso `warm_start_total_ms` anim 0: outliers (Tukey) 52, 36, 69
- kvaesitso `warm_start_wait_ms` anim 0: outliers (Tukey) 59, 43, 78, 66
- lastlauncher `cold_start_total_ms` anim 0: outliers (Tukey) 1372, 6701, 8165
- lastlauncher `cold_start_total_ms` anim 1: outliers (Tukey) 5560, 7854, 6180, 6225, 1465, 1184
- lastlauncher `cold_start_wait_ms` anim 0: outliers (Tukey) 1385, 6705, 8168
- lastlauncher `cold_start_wait_ms` anim 1: outliers (Tukey) 5571, 7856, 6189, 6230, 1473, 1191
- lastlauncher `home_first_frame_ms` anim 0: outliers (Tukey) 56.1, 59.3
- lastlauncher `home_first_frame_ms` anim 1: outliers (Tukey) 82.0, 183.9, 92.9, 144.9
- lastlauncher `home_settled_ms` anim 0: outliers (Tukey) 75.8, 78.7
- lastlauncher `home_settled_ms` anim 1: outliers (Tukey) 590.6, 883.5, 651.9, 722.4, 592.6
- lastlauncher `hot_start_total_ms` anim 0: outliers (Tukey) 132, 380, 99, 78
- lastlauncher `hot_start_total_ms` anim 1: outliers (Tukey) 46
- lastlauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 139, 439, 58, 106, 90
- lastlauncher `hot_start_wait_ms` anim 1: outliers (Tukey) 58, 51, 53, 51
- lastlauncher `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 591.9, 918.0
- lastlauncher `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 1135.1
- lastlauncher `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_decisive_input_to_frame_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_input_to_intent_ms` anim 0: outliers (Tukey) 23.3
- lastlauncher `search_input_to_intent_ms` anim 1: outliers (Tukey) 22.8
- lastlauncher `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 19.7
- lastlauncher `search_input_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_input_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_key_to_intent_ms` anim 0: outliers (Tukey) 352.4, 340.9, 357.1, 425.5
- lastlauncher `search_key_to_intent_ms` anim 1: outliers (Tukey) 381.5, 389.9, 369.3
- lastlauncher `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 520.0
- lastlauncher `search_key_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_key_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 930.3, 1320.2
- lastlauncher `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1484.2
- lastlauncher `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_to_app_ex_wait_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_to_app_ms` anim 0: outliers (Tukey) 930.3, 1320.2
- lastlauncher `search_to_app_ms` anim 1: outliers (Tukey) 1484.2
- lastlauncher `search_to_app_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_to_app_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_user_steps@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `search_user_steps@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=nl.bw20.last_launcher)
- lastlauncher `warm_start_total_ms` anim 0: outliers (Tukey) 1077, 1502
- lastlauncher `warm_start_total_ms` anim 1: outliers (Tukey) 2000
- lastlauncher `warm_start_wait_ms` anim 0: outliers (Tukey) 1088, 1506
- lastlauncher `warm_start_wait_ms` anim 1: outliers (Tukey) 1820, 1963, 2005
- lawnchair `cold_start_total_ms` anim 0: outliers (Tukey) 1810
- lawnchair `cold_start_total_ms` anim 1: outliers (Tukey) 1417, 1824, 2150, 1516
- lawnchair `cold_start_wait_ms` anim 0: outliers (Tukey) 1811
- lawnchair `cold_start_wait_ms` anim 1: outliers (Tukey) 1421, 1827, 2154, 1520
- lawnchair `home_first_frame_ms` anim 0: outliers (Tukey) 36.8, 52.4
- lawnchair `home_first_frame_ms` anim 1: outliers (Tukey) 33.2, 45.8
- lawnchair `home_settled_ms` anim 0: outliers (Tukey) 62.8
- lawnchair `home_settled_ms` anim 1: outliers (Tukey) 293.3
- lawnchair `hot_start_total_ms` anim 0: outliers (Tukey) 41, 62
- lawnchair `hot_start_total_ms` anim 1: outliers (Tukey) 54, 108, 39
- lawnchair `hot_start_wait_ms` anim 0: outliers (Tukey) 49, 67, 78
- lawnchair `hot_start_wait_ms` anim 1: outliers (Tukey) 16, 76, 257, 43
- lawnchair `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 2.9
- lawnchair `scroll_frame_p50_ms` anim 1: outliers (Tukey) 8, 13, 5, 5
- lawnchair `scroll_frame_p99_ms` anim 1: outliers (Tukey) 24, 23
- lawnchair `scroll_frames_per_fling` anim 1: outliers (Tukey) 39.1, 39.1
- lawnchair `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 0.7, 0.4
- lawnchair `scroll_janky_pct` anim 1: outliers (Tukey) 2.9
- lawnchair `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 667.9
- lawnchair `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 867.1
- lawnchair `search_decisive_input_to_frame_ms@q3` anim 1: outliers (Tukey) 1910.9
- lawnchair `search_input_to_intent_ms` anim 0: outliers (Tukey) 61.6
- lawnchair `search_input_to_intent_ms` anim 1: outliers (Tukey) 80.5
- lawnchair `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 42.3
- lawnchair `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 128.7
- lawnchair `search_key_to_intent_ms` anim 0: outliers (Tukey) 1028.8, 1091.0, 1015.4
- lawnchair `search_key_to_intent_ms` anim 1: outliers (Tukey) 1111.8, 1046.8
- lawnchair `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 1104.6
- lawnchair `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 1034.0
- lawnchair `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 1044.9, 1025.2
- lawnchair `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 1151.1
- lawnchair `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1399.1
- lawnchair `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1639.8
- lawnchair `search_to_app_ex_wait_ms@q3` anim 1: outliers (Tukey) 2633.2
- lawnchair `search_to_app_ms` anim 1: outliers (Tukey) 1699.1
- lawnchair `search_to_app_ms@q2` anim 0: outliers (Tukey) 1939.8
- lawnchair `search_to_app_ms@q3` anim 1: outliers (Tukey) 2933.2
- lawnchair `warm_start_total_ms` anim 0: outliers (Tukey) 570, 163, 161
- lawnchair `warm_start_total_ms` anim 1: outliers (Tukey) 138, 138, 270
- lawnchair `warm_start_wait_ms` anim 0: outliers (Tukey) 603, 179, 174
- lawnchair `warm_start_wait_ms` anim 1: outliers (Tukey) 149, 146, 283
- minimalsf `cold_start_total_ms` anim 0: outliers (Tukey) 1605, 560
- minimalsf `cold_start_total_ms` anim 1: outliers (Tukey) 703, 837
- minimalsf `cold_start_wait_ms` anim 0: outliers (Tukey) 1614, 562
- minimalsf `cold_start_wait_ms` anim 1: outliers (Tukey) 704, 839
- minimalsf `home_first_frame_ms` anim 0: outliers (Tukey) 62.9
- minimalsf `home_first_frame_ms` anim 1: outliers (Tukey) 39.3
- minimalsf `home_settled_ms` anim 0: outliers (Tukey) 68.5
- minimalsf `home_settled_ms` anim 1: outliers (Tukey) 556.1
- minimalsf `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 11.6, 4.5
- minimalsf `scroll_frame_p90_ms` anim 1: outliers (Tukey) 40, 27
- minimalsf `scroll_frame_p99_ms` anim 1: outliers (Tukey) 300, 150
- minimalsf `scroll_frames` anim 1: outliers (Tukey) 267, 220
- minimalsf `scroll_frames_per_fling` anim 1: outliers (Tukey) 38.1, 31.4
- minimalsf `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 60
- minimalsf `scroll_janky_pct` anim 1: outliers (Tukey) 11.6, 4.5
- minimalsf `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 2038.7
- minimalsf `search_decisive_input_to_frame_ms` anim 1: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: no input interception found after marker key:2 | outliers (Tukey) 5754.7, 2675.7, 1982.0
- minimalsf `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 789.9, 497.6
- minimalsf `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 1833.2
- minimalsf `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_decisive_input_to_frame_ms@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_input_to_intent_ms` anim 0: outliers (Tukey) 115.8, 119.0, 665.2
- minimalsf `search_input_to_intent_ms` anim 1: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: no input interception found after marker key:2 | outliers (Tukey) 132.2, 145.2, 134.1, 708.1
- minimalsf `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 122.2
- minimalsf `search_input_to_intent_ms@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_input_to_intent_ms@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_key_to_intent_ms` anim 0: outliers (Tukey) 115.8, 119.0, 665.2
- minimalsf `search_key_to_intent_ms` anim 1: outliers (Tukey) 272.3, 874.1
- minimalsf `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 670.4, 664.0
- minimalsf `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 626.7
- minimalsf `search_key_to_intent_ms@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_key_to_intent_ms@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 2038.7
- minimalsf `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 5922.1, 2675.7, 2148.0, 1064.2
- minimalsf `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1354.9
- minimalsf `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 2337.6
- minimalsf `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_to_app_ex_wait_ms@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_to_app_ms` anim 0: outliers (Tukey) 2038.7
- minimalsf `search_to_app_ms` anim 1: outliers (Tukey) 5922.1, 2675.7, 2148.0, 1064.2
- minimalsf `search_to_app_ms@q2` anim 0: outliers (Tukey) 1354.9
- minimalsf `search_to_app_ms@q2` anim 1: outliers (Tukey) 2337.6
- minimalsf `search_to_app_ms@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_to_app_ms@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_user_steps` anim 1: outliers (Tukey) 2, 2, 2
- minimalsf `search_user_steps@q3` anim 0: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `search_user_steps@q3` anim 1: 0 invalid, 0 failed, 10 wrong app, 0 wrong on Enter: wrong app launched: bench.stub.s053 (re-classified from the top activity after the run) [auto-launch at key 2, confirmed with a trace in changes-1]
- minimalsf `warm_start_total_ms` anim 1: outliers (Tukey) 486
- minimalsf `warm_start_wait_ms` anim 1: outliers (Tukey) 631
- mlauncher `cold_start_total_ms` anim 0: outliers (Tukey) 902, 2422, 1766
- mlauncher `cold_start_total_ms` anim 1: outliers (Tukey) 880, 644, 804, 2067
- mlauncher `cold_start_wait_ms` anim 0: outliers (Tukey) 903, 2428, 1773
- mlauncher `cold_start_wait_ms` anim 1: outliers (Tukey) 882, 645, 805, 2070
- mlauncher `home_first_frame_ms` anim 1: outliers (Tukey) 187.2
- mlauncher `home_settled_ms` anim 0: outliers (Tukey) 59.1, 59.6
- mlauncher `home_settled_ms` anim 1: outliers (Tukey) 289.3, 301.1, 506.7
- mlauncher `hot_start_total_ms` anim 0: outliers (Tukey) 748
- mlauncher `hot_start_total_ms` anim 1: outliers (Tukey) 99, 80
- mlauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 762, 40
- mlauncher `hot_start_wait_ms` anim 1: outliers (Tukey) 104, 119
- mlauncher `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 447.7
- mlauncher `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 364.0, 394.9
- mlauncher `search_input_to_intent_ms` anim 0: outliers (Tukey) 18.1, 13.9
- mlauncher `search_input_to_intent_ms` anim 1: outliers (Tukey) 8.0, 7.8
- mlauncher `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 9.4, 36.9
- mlauncher `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 9.7
- mlauncher `search_key_to_intent_ms` anim 0: outliers (Tukey) 1054.1, 1019.9, 998.3, 1026.5
- mlauncher `search_key_to_intent_ms` anim 1: outliers (Tukey) 1031.3, 1022.8, 1010.0
- mlauncher `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 1072.9
- mlauncher `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 1023.7
- mlauncher `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 991.5, 995.9
- mlauncher `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 1000.1
- mlauncher `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 1132.2
- mlauncher `search_to_app_ms` anim 0: outliers (Tukey) 1432.2
- mlauncher `warm_start_total_ms` anim 0: outliers (Tukey) 64, 71, 76
- mlauncher `warm_start_total_ms` anim 1: outliers (Tukey) 39, 39
- mlauncher `warm_start_wait_ms` anim 0: outliers (Tukey) 72, 98, 86
- olauncher `cold_start_total_ms` anim 0: outliers (Tukey) 821
- olauncher `cold_start_total_ms` anim 1: outliers (Tukey) 475, 750, 336, 953
- olauncher `cold_start_wait_ms` anim 0: outliers (Tukey) 823
- olauncher `cold_start_wait_ms` anim 1: outliers (Tukey) 480, 752, 339, 956
- olauncher `home_first_frame_ms` anim 1: outliers (Tukey) 39.3
- olauncher `home_settled_ms` anim 1: outliers (Tukey) 293.0
- olauncher `hot_start_total_ms` anim 1: outliers (Tukey) 44, 49
- olauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 43
- olauncher `hot_start_wait_ms` anim 1: outliers (Tukey) 49, 59
- olauncher `scroll_frame_p50_ms` anim 1: outliers (Tukey) 16, 16, 5, 5
- olauncher `scroll_frame_p90_ms` anim 1: outliers (Tukey) 23, 23
- olauncher `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 367.5, 387.9
- olauncher `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 530.5
- olauncher `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 647.6
- olauncher `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 412.8, 429.7
- olauncher `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_decisive_input_to_frame_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_input_to_intent_ms` anim 1: outliers (Tukey) 43.3, 69.5
- olauncher `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 155.1
- olauncher `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 21.3
- olauncher `search_input_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_input_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_key_to_intent_ms` anim 1: outliers (Tukey) 410.6, 370.3, 395.4
- olauncher `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 749.5
- olauncher `search_key_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_key_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 698.6, 714.6
- olauncher `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 897.9
- olauncher `search_to_app_ex_wait_ms@q2` anim 0: outliers (Tukey) 1242.1
- olauncher `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 904.6, 922.3
- olauncher `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_to_app_ex_wait_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_to_app_ms` anim 0: outliers (Tukey) 698.6, 714.6
- olauncher `search_to_app_ms` anim 1: outliers (Tukey) 897.9
- olauncher `search_to_app_ms@q2` anim 0: outliers (Tukey) 1242.1
- olauncher `search_to_app_ms@q2` anim 1: outliers (Tukey) 904.6, 922.3
- olauncher `search_to_app_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_to_app_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_user_steps@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `search_user_steps@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=app.olauncher)
- olauncher `warm_start_total_ms` anim 1: outliers (Tukey) 41
- olauncher `warm_start_wait_ms` anim 1: outliers (Tukey) 49
- tachyon `cold_start_total_ms` anim 0: outliers (Tukey) 214, 251, 364, 346
- tachyon `cold_start_total_ms` anim 1: outliers (Tukey) 426, 507, 927, 751
- tachyon `cold_start_wait_ms` anim 0: outliers (Tukey) 216, 261, 366, 347
- tachyon `cold_start_wait_ms` anim 1: outliers (Tukey) 428, 511, 931, 753
- tachyon `home_first_frame_ms` anim 1: outliers (Tukey) 38.4
- tachyon `home_settled_ms` anim 1: outliers (Tukey) 549.5
- tachyon `hot_start_total_ms` anim 1: outliers (Tukey) 43, 68
- tachyon `hot_start_wait_ms` anim 1: outliers (Tukey) 47, 71
- tachyon `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 345.7
- tachyon `search_decisive_input_to_frame_ms@q2` anim 0: outliers (Tukey) 401.3, 415.1
- tachyon `search_input_to_intent_ms@q2` anim 0: outliers (Tukey) 5.1
- tachyon `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 5.1
- tachyon `search_key_to_intent_ms` anim 0: outliers (Tukey) 537.6
- tachyon `search_key_to_intent_ms` anim 1: outliers (Tukey) 501.6, 552.6, 566.7
- tachyon `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 733.2
- tachyon `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 692.7
- tachyon `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 664.3
- tachyon `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 671.5, 730.5
- tachyon `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 838.0
- tachyon `search_to_app_ms` anim 0: outliers (Tukey) 838.0
- tachyon `warm_start_total_ms` anim 0: outliers (Tukey) 150
- tachyon `warm_start_total_ms` anim 1: outliers (Tukey) 66
- tachyon `warm_start_wait_ms` anim 0: outliers (Tukey) 157
- tachyon `warm_start_wait_ms` anim 1: outliers (Tukey) 73, 46
- tachyon-gpu `cold_start_total_ms` anim 0: outliers (Tukey) 1124, 885, 906
- tachyon-gpu `cold_start_total_ms` anim 1: outliers (Tukey) 885
- tachyon-gpu `cold_start_wait_ms` anim 0: outliers (Tukey) 1125, 890, 907
- tachyon-gpu `cold_start_wait_ms` anim 1: outliers (Tukey) 886
- tachyon-gpu `home_first_frame_ms` anim 0: outliers (Tukey) 405.2, 167.7, 81.2
- tachyon-gpu `home_first_frame_ms` anim 1: outliers (Tukey) 31.1, 31.0
- tachyon-gpu `home_settled_ms` anim 0: outliers (Tukey) 862.7, 211.0, 89.6
- tachyon-gpu `hot_start_total_ms` anim 1: outliers (Tukey) 57
- tachyon-gpu `hot_start_wait_ms` anim 1: outliers (Tukey) 62
- tachyon-gpu `search_decisive_input_to_frame_ms` anim 0: outliers (Tukey) 505.7
- tachyon-gpu `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 498.2, 489.7
- tachyon-gpu `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 428.1, 375.2
- tachyon-gpu `search_decisive_input_to_frame_ms@q3` anim 1: outliers (Tukey) 885.1
- tachyon-gpu `search_input_to_intent_ms` anim 1: outliers (Tukey) 7.2, 6.1
- tachyon-gpu `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 6.2
- tachyon-gpu `search_input_to_intent_ms@q3` anim 0: outliers (Tukey) 5.4
- tachyon-gpu `search_input_to_intent_ms@q3` anim 1: outliers (Tukey) 10.1
- tachyon-gpu `search_key_to_intent_ms` anim 0: outliers (Tukey) 498.0, 490.2, 520.8, 516.8, 490.3
- tachyon-gpu `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 661.2, 727.8
- tachyon-gpu `search_key_to_intent_ms@q3` anim 0: outliers (Tukey) 688.3
- tachyon-gpu `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 923.0, 677.0
- tachyon-gpu `search_to_app_ex_wait_ms` anim 0: outliers (Tukey) 995.1
- tachyon-gpu `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 984.0, 980.7
- tachyon-gpu `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1083.4, 1058.1
- tachyon-gpu `search_to_app_ex_wait_ms@q3` anim 1: outliers (Tukey) 1798.0
- tachyon-gpu `search_to_app_ms` anim 0: outliers (Tukey) 995.1
- tachyon-gpu `search_to_app_ms` anim 1: outliers (Tukey) 984.0, 980.7
- tachyon-gpu `search_to_app_ms@q3` anim 0: outliers (Tukey) 1083.4, 1058.1
- tachyon-gpu `search_to_app_ms@q3` anim 1: outliers (Tukey) 1798.0
- tachyon-gpu `warm_start_total_ms` anim 1: outliers (Tukey) 261, 100, 60
- tachyon-gpu `warm_start_wait_ms` anim 1: outliers (Tukey) 291, 105, 66
- pie `cold_start_total_ms` anim 0: outliers (Tukey) 335, 540
- pie `cold_start_total_ms` anim 1: outliers (Tukey) 432, 714
- pie `cold_start_wait_ms` anim 0: outliers (Tukey) 355, 560, 344
- pie `cold_start_wait_ms` anim 1: outliers (Tukey) 461, 722
- pie `home_first_frame_ms` anim 1: outliers (Tukey) 50.2, 41.8
- pie `home_settled_ms` anim 1: outliers (Tukey) 291.4
- pie `hot_start_total_ms` anim 0: outliers (Tukey) 31, 10
- pie `hot_start_total_ms` anim 1: outliers (Tukey) 39, 40
- pie `hot_start_wait_ms` anim 0: outliers (Tukey) 35, 15
- pie `hot_start_wait_ms` anim 1: outliers (Tukey) 45, 46
- pie `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 76.6
- pie `scroll_frame_p50_ms` anim 1: outliers (Tukey) 89
- pie `scroll_frame_p90_ms` anim 1: outliers (Tukey) 350
- pie `scroll_frame_p99_ms` anim 1: outliers (Tukey) 1000, 200
- pie `scroll_frames` anim 1: outliers (Tukey) 127, 47, 149
- pie `scroll_frames_per_fling` anim 1: outliers (Tukey) 31.8, 11.8, 37.2
- pie `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 85.1
- pie `scroll_janky_pct` anim 1: outliers (Tukey) 76.6
- pie `search_decisive_input_to_frame_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target) | outliers (Tukey) 366.2, 349.3, 358.7, 399.4
- pie `search_decisive_input_to_frame_ms@q3` anim 0: outliers (Tukey) 1172.3
- pie `search_input_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target) | outliers (Tukey) 6.0, 6.0, 11.8, 6.5
- pie `search_input_to_intent_ms` anim 1: outliers (Tukey) 10.7, 8.5
- pie `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 4.9
- pie `search_key_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target) | outliers (Tukey) 691.5, 665.7, 713.9
- pie `search_key_to_intent_ms` anim 1: outliers (Tukey) 692.1, 696.0
- pie `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 662.2, 652.9
- pie `search_key_to_intent_ms@q2` anim 1: outliers (Tukey) 692.1
- pie `search_to_app_ex_wait_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target) | outliers (Tukey) 1019.5, 1003.2, 1013.9, 1106.8
- pie `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 1071.9
- pie `search_to_app_ex_wait_ms@q3` anim 0: outliers (Tukey) 1825.1
- pie `search_to_app_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target) | outliers (Tukey) 1019.5, 1003.2, 1013.9, 1106.8
- pie `search_to_app_ms@q2` anim 1: outliers (Tukey) 1071.9
- pie `search_to_app_ms@q3` anim 0: outliers (Tukey) 1825.1
- pie `search_user_steps` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=True end=False; top=bench.stub.target)
- pie `warm_start_total_ms` anim 1: outliers (Tukey) 435, 62
- pie `warm_start_wait_ms` anim 0: outliers (Tukey) 44
- pie `warm_start_wait_ms` anim 1: outliers (Tukey) 449, 75, 45, 47
- stock `cold_start_total_ms` anim 0: 28 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: timeout
LaunchState: UNKNOWN (-1)
Activity: com.google.android.apps.nexuslauncher/.NexusLauncherActivity
WaitTime: 10256
Complete; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: timeout
LaunchState: UNKNOWN (-1)
Activity: com.google.android.apps.nexuslauncher/.NexusLauncherActivity
WaitTime: 11765
Complete
- stock `cold_start_total_ms` anim 1: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- stock `cold_start_wait_ms` anim 0: 28 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: timeout
LaunchState: UNKNOWN (-1)
Activity: com.google.android.apps.nexuslauncher/.NexusLauncherActivity
WaitTime: 10256
Complete; no TotalTime: com.google.android.apps.nexuslauncher/.NexusLauncherActivity }
Status: timeout
LaunchState: UNKNOWN (-1)
Activity: com.google.android.apps.nexuslauncher/.NexusLauncherActivity
WaitTime: 11765
Complete
- stock `cold_start_wait_ms` anim 1: 30 invalid, 0 failed, 0 wrong app, 0 wrong on Enter: LaunchState=WARM, expected COLD
- stock `home_first_frame_ms` anim 1: outliers (Tukey) 41.8, 45.7
- stock `home_settled_ms` anim 1: outliers (Tukey) 412.2, 400.6
- stock `hot_start_total_ms` anim 0: outliers (Tukey) 39, 38
- stock `hot_start_total_ms` anim 1: outliers (Tukey) 46, 63
- stock `hot_start_wait_ms` anim 0: outliers (Tukey) 44, 47, 13
- stock `hot_start_wait_ms` anim 1: outliers (Tukey) 53, 70
- stock `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 5.3
- stock `scroll_frame_p50_ms` anim 1: outliers (Tukey) 16, 13
- stock `scroll_frame_p90_ms` anim 1: outliers (Tukey) 27, 20
- stock `scroll_frame_p99_ms` anim 1: outliers (Tukey) 57
- stock `scroll_frames` anim 1: outliers (Tukey) 284, 301, 287, 305
- stock `scroll_frames_per_fling` anim 1: outliers (Tukey) 40.6, 43, 41, 43.6
- stock `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 26.4, 15.0
- stock `scroll_janky_pct` anim 1: outliers (Tukey) 5.3
- stock `search_decisive_input_to_frame_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 537.9, 407.1
- stock `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 610.3
- stock `search_decisive_input_to_frame_ms@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_decisive_input_to_frame_ms@q2` anim 1: outliers (Tukey) 931.0
- stock `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 390.1
- stock `search_decisive_input_to_frame_ms@q3` anim 1: outliers (Tukey) 458.2
- stock `search_input_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_input_to_intent_ms` anim 1: outliers (Tukey) 43.2
- stock `search_input_to_intent_ms@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 8.7
- stock `search_input_to_intent_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_key_to_intent_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 1056.7, 1209.4, 1009.3
- stock `search_key_to_intent_ms` anim 1: outliers (Tukey) 1659.5, 1397.3
- stock `search_key_to_intent_ms@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_key_to_intent_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 1035.7, 969.9, 1099.8
- stock `search_key_to_intent_ms@q3` anim 1: outliers (Tukey) 1065.4
- stock `search_to_app_ex_wait_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 1074.2, 1427.1, 1090.5
- stock `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 1777.8, 1664.4
- stock `search_to_app_ex_wait_ms@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_to_app_ex_wait_ms@q2` anim 1: outliers (Tukey) 1691.0
- stock `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_to_app_ex_wait_ms@q3` anim 1: outliers (Tukey) 1176.4
- stock `search_to_app_ms` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher) | outliers (Tukey) 1374.2, 1727.1, 1390.5
- stock `search_to_app_ms` anim 1: outliers (Tukey) 2077.8, 1964.4
- stock `search_to_app_ms@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_to_app_ms@q2` anim 1: outliers (Tukey) 1991.0
- stock `search_to_app_ms@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_to_app_ms@q3` anim 1: outliers (Tukey) 1476.4
- stock `search_user_steps` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_user_steps@q2` anim 0: 0 invalid, 2 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `search_user_steps@q3` anim 0: 0 invalid, 1 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=com.google.android.apps.nexuslauncher)
- stock `warm_start_total_ms` anim 0: outliers (Tukey) 79
- ulauncher `cold_start_total_ms` anim 0: outliers (Tukey) 399
- ulauncher `cold_start_total_ms` anim 1: outliers (Tukey) 1376, 742
- ulauncher `cold_start_wait_ms` anim 0: outliers (Tukey) 427, 406
- ulauncher `cold_start_wait_ms` anim 1: outliers (Tukey) 1384, 353, 749
- ulauncher `home_first_frame_ms` anim 0: outliers (Tukey) 93.8
- ulauncher `home_settled_ms` anim 0: outliers (Tukey) 103.8
- ulauncher `hot_start_total_ms` anim 0: outliers (Tukey) 55
- ulauncher `hot_start_wait_ms` anim 0: outliers (Tukey) 59
- ulauncher `scroll_deadline_missed_pct` anim 1: outliers (Tukey) 3.0
- ulauncher `scroll_frame_p50_ms` anim 1: outliers (Tukey) 16, 16, 5
- ulauncher `scroll_frame_p99_ms` anim 1: outliers (Tukey) 48
- ulauncher `scroll_frames` anim 1: outliers (Tukey) 401, 350
- ulauncher `scroll_frames_per_fling` anim 1: outliers (Tukey) 57.3, 50
- ulauncher `scroll_janky_legacy_pct` anim 1: outliers (Tukey) 27.2
- ulauncher `scroll_janky_pct` anim 1: outliers (Tukey) 3.0
- ulauncher `search_decisive_input_to_frame_ms` anim 1: outliers (Tukey) 485.2
- ulauncher `search_decisive_input_to_frame_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_decisive_input_to_frame_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms` anim 0: outliers (Tukey) 6.5, 6.1
- ulauncher `search_input_to_intent_ms` anim 1: outliers (Tukey) 9.7
- ulauncher `search_input_to_intent_ms@q2` anim 1: outliers (Tukey) 6.5, 6.4
- ulauncher `search_input_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_input_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms` anim 0: outliers (Tukey) 369.3, 384.9
- ulauncher `search_key_to_intent_ms` anim 1: outliers (Tukey) 365.4, 377.1, 369.2
- ulauncher `search_key_to_intent_ms@q2` anim 0: outliers (Tukey) 518.0
- ulauncher `search_key_to_intent_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_key_to_intent_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms` anim 1: outliers (Tukey) 844.7
- ulauncher `search_to_app_ex_wait_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ex_wait_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms` anim 1: outliers (Tukey) 844.7
- ulauncher `search_to_app_ms@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_to_app_ms@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps@q3` anim 0: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `search_user_steps@q3` anim 1: 0 invalid, 10 failed, 0 wrong app, 0 wrong on Enter: target not launched (key=True start=False end=False; top=de.jrpie.android.launcher)
- ulauncher `warm_start_wait_ms` anim 1: outliers (Tukey) 40
