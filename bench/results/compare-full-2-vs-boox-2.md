# Transfer check: `boox-2` vs reference `full-2` (anim 0)

- reference: sdk_gphone64_x86_64 API 36 `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`, harness `9e4951498941d6e5`
- device: Palma2_Pro_C API 35 `ONYX/TabBoox/TabBoox:13/TKQ1.230615.001/GV2.027.SQ83A:user/release-keys`, harness `6d0aaaed3f22d2e1`
Summary: `cold_start_total_ms` no, `warm_start_total_ms` no, `hot_start_total_ms` no, `home_first_frame_ms` no, `home_settled_ms` no, `search_input_to_intent_ms` yes, `search_to_app_ms` yes, `search_decisive_input_to_frame_ms` yes

Thresholds (decided before the device run, docs/real-device-plan.md): a metric *transfers* when Kendall tau-b >= 0.71 (with 7 launchers: p < 0.05) and no decisive pair is reversed (CIs apart on both sides, opposite order); ratios are reported either way.

## `cold_start_total_ms` (anim 0)

geometric-mean ratio device/reference **1.33x**, spread (max/min ratio) 2.07, Spearman rho 0.77, Kendall tau-b 0.60, decisive pairs kept 11/13, reversed 2, unresolved on the device 0 (reversed: fossify/ulauncher, pie/tachyon) -> **does not transfer**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 139.0 (30) | 272.0 (15) | 1.96 [1.81-2.05] | 1.00 | 1.00 | 1 | 2 |
| kvaesitso | 201.5 (30) | 290.0 (15) | 1.44 [1.27-1.49] | 1.45 | 1.07 | 2 | 3 |
| pie | 230.5 (30) | 248.0 (15) | 1.08 [0.99-1.14] | 1.66 | 0.91 | 3 | 1 |
| ulauncher | 259.5 (30) | 466.0 (15) | 1.80 [1.61-1.90] | 1.87 | 1.71 | 4 | 5 |
| fossify | 301.0 (30) | 327.0 (15) | 1.09 [0.95-1.16] | 2.17 | 1.20 | 5 | 4 |
| lawnchair | 818.0 (30) | 772.0 (15) | 0.94 [0.86-0.99] | 5.88 | 2.84 | 6 | 6 |

## `warm_start_total_ms` (anim 0)

geometric-mean ratio device/reference **3.90x**, spread (max/min ratio) 2.85, Spearman rho 0.26, Kendall tau-b 0.20, decisive pairs kept 8/9, reversed 1, unresolved on the device 0 (reversed: fossify/ulauncher) -> **does not transfer**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| ulauncher | 25.0 (30) | 176.0 (15) | 7.04 [6.07-8.13] | 0.91 | 2.59 | 1 | 5 |
| pie | 25.5 (30) | 72.0 (15) | 2.82 [2.57-3.41] | 0.93 | 1.06 | 2 | 2 |
| kvaesitso | 27.0 (30) | 108.0 (15) | 4.00 [3.68-4.27] | 0.98 | 1.59 | 3 | 3 |
| tachyon | 27.5 (30) | 68.0 (15) | 2.47 [2.24-2.96] | 1.00 | 1.00 | 4 | 1 |
| fossify | 33.0 (30) | 133.0 (15) | 4.03 [3.58-4.31] | 1.20 | 1.96 | 5 | 4 |
| lawnchair | 116.5 (30) | 515.0 (15) | 4.42 [4.17-4.58] | 4.24 | 7.57 | 6 | 6 |

## `hot_start_total_ms` (anim 0)

geometric-mean ratio device/reference **3.10x**, spread (max/min ratio) 3.38, Spearman rho 0.43, Kendall tau-b 0.33, decisive pairs kept 4/6, reversed 1, unresolved on the device 1 (reversed: kvaesitso/ulauncher) -> **does not transfer**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 18.0 (30) | 52.0 (15) | 2.89 [2.09-3.59] | 1.00 | 1.00 | 1 | 3 |
| pie | 18.5 (30) | 47.0 (15) | 2.54 [2.24-2.94] | 1.03 | 0.90 | 2 | 1 |
| ulauncher | 21.0 (30) | 158.0 (15) | 7.52 [6.56-8.42] | 1.17 | 3.04 | 3 | 6 |
| lawnchair | 22.0 (30) | 49.0 (15) | 2.23 [2.04-2.64] | 1.22 | 0.94 | 4 | 2 |
| fossify | 26.0 (30) | 73.0 (15) | 2.81 [2.57-3.38] | 1.44 | 1.40 | 5 | 4 |
| kvaesitso | 30.0 (30) | 77.0 (15) | 2.57 [2.26-3.13] | 1.67 | 1.48 | 6 | 5 |

## `home_first_frame_ms` (anim 0)

geometric-mean ratio device/reference **3.59x**, spread (max/min ratio) 2.96, Spearman rho 0.60, Kendall tau-b 0.47, decisive pairs kept 5/8, reversed 2, unresolved on the device 1 (reversed: fossify/ulauncher, kvaesitso/ulauncher) -> **does not transfer**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| pie | 21.7 (30) | 68.2 (15) | 3.14 [2.73-3.75] | 0.95 | 1.04 | 1 | 2 |
| tachyon | 23.0 (30) | 65.5 (15) | 2.85 [2.62-3.36] | 1.00 | 1.00 | 2 | 1 |
| ulauncher | 23.1 (30) | 187.3 (15) | 8.11 [7.37-9.36] | 1.01 | 2.86 | 3 | 6 |
| lawnchair | 23.6 (30) | 74.1 (15) | 3.14 [2.82-3.46] | 1.03 | 1.13 | 4 | 3 |
| fossify | 27.7 (30) | 95.3 (15) | 3.45 [3.12-3.78] | 1.20 | 1.46 | 5 | 4 |
| kvaesitso | 35.6 (30) | 97.6 (15) | 2.74 [2.49-2.94] | 1.55 | 1.49 | 6 | 5 |

## `home_settled_ms` (anim 0)

geometric-mean ratio device/reference **3.49x**, spread (max/min ratio) 2.77, Spearman rho 0.09, Kendall tau-b 0.07, decisive pairs kept 6/9, reversed 2, unresolved on the device 1 (reversed: fossify/ulauncher, kvaesitso/ulauncher) -> **does not transfer**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| lawnchair | 33.6 (30) | 114.8 (15) | 3.42 [3.06-3.79] | 0.99 | 1.04 | 1 | 3 |
| ulauncher | 33.8 (30) | 233.1 (15) | 6.90 [6.28-7.43] | 1.00 | 2.11 | 2 | 6 |
| tachyon | 33.8 (30) | 110.5 (15) | 3.27 [2.95-3.63] | 1.00 | 1.00 | 3 | 2 |
| pie | 33.9 (30) | 106.5 (15) | 3.14 [2.62-3.51] | 1.00 | 0.96 | 4 | 1 |
| fossify | 42.1 (30) | 126.2 (15) | 3.00 [2.48-3.44] | 1.25 | 1.14 | 5 | 4 |
| kvaesitso | 51.0 (30) | 126.9 (15) | 2.49 [2.25-2.70] | 1.51 | 1.15 | 6 | 5 |

## `search_input_to_intent_ms` (anim 0)

geometric-mean ratio device/reference **3.84x**, spread (max/min ratio) 2.12, Spearman rho 0.90, Kendall tau-b 0.80, decisive pairs kept 6/8, reversed 0, unresolved on the device 2 -> **transfers**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 3.8 (20) | 20.5 (15) | 5.37 [4.94-6.00] | 1.00 | 1.00 | 1 | 1 |
| pie | 4.0 (19) | 21.9 (15) | 5.47 [4.67-6.21] | 1.05 | 1.07 | 2 | 2 |
| kvaesitso | 5.9 (20) | 22.5 (15) | 3.80 [2.54-4.83] | 1.55 | 1.10 | 3 | 3 |
| lawnchair | 16.5 (20) | 48.1 (15) | 2.92 [2.06-3.63] | 4.33 | 2.35 | 4 | 5 |
| fossify | 17.2 (20) | 44.4 (14) | 2.58 [2.09-3.35] | 4.52 | 2.17 | 5 | 4 |

## `search_to_app_ms` (anim 0)

geometric-mean ratio device/reference **1.13x**, spread (max/min ratio) 1.09, Spearman rho 1.00, Kendall tau-b 1.00, decisive pairs kept 9/9, reversed 0, unresolved on the device 0 -> **transfers**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| tachyon | 772.3 (20) | 842.0 (15) | 1.09 [1.06-1.11] | 1.00 | 1.00 | 1 | 1 |
| pie | 939.0 (19) | 1106.4 (15) | 1.18 [1.16-1.20] | 1.22 | 1.31 | 2 | 2 |
| kvaesitso | 1077.8 (20) | 1163.7 (15) | 1.08 [1.00-1.15] | 1.40 | 1.38 | 3 | 3 |
| lawnchair | 1287.2 (20) | 1483.6 (15) | 1.15 [1.11-1.19] | 1.67 | 1.76 | 4 | 4 |
| fossify | 1352.2 (20) | 1550.1 (14) | 1.15 [1.11-1.17] | 1.75 | 1.84 | 5 | 5 |

## `search_decisive_input_to_frame_ms` (anim 0)

geometric-mean ratio device/reference **0.95x**, spread (max/min ratio) 1.11, Spearman rho 0.90, Kendall tau-b 0.80, decisive pairs kept 3/4, reversed 0, unresolved on the device 1 -> **transfers**

| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| pie | 282.3 (19) | 279.9 (15) | 0.99 [0.95-1.04] | 0.99 | 0.99 | 1 | 1 |
| tachyon | 284.2 (20) | 284.1 (15) | 1.00 [0.96-1.04] | 1.00 | 1.00 | 2 | 2 |
| fossify | 316.4 (20) | 298.4 (14) | 0.94 [0.82-1.03] | 1.11 | 1.05 | 3 | 3 |
| lawnchair | 325.7 (20) | 302.8 (15) | 0.93 [0.83-1.02] | 1.15 | 1.07 | 4 | 5 |
| kvaesitso | 333.7 (20) | 300.6 (15) | 0.90 [0.83-1.00] | 1.17 | 1.06 | 5 | 4 |

