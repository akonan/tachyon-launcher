# Contributing

Issues and pull requests are welcome. For anything larger than a small fix, open an issue first
so we can agree on the approach before you write code.

## The one hard rule: nothing gets slower

Tachyon exists to be fast. Four numbers come before every other goal: hot start with animations
off and on, HOME first frame, and HOME settled. They are defined in
[android/docs/performance.md](android/docs/performance.md#bread-and-butter-the-home-path).

- A change that touches start-up, HOME, typing or drawing needs numbers from before and after,
  in the pull request.
- One change at a time: measure it, keep it if it is not slower, revert it if it is.
- A feature that costs a frame on those paths will not be merged, however useful it is. Work
  that can wait goes off the main thread and after the first frame.
- No new dependencies in the app. It uses plain Android framework APIs, and the APK is about
  400 kB.

## Build and test

You need JDK 17 and the Android SDK.

```sh
cd android
scripts/test.sh                  # unit tests, and a compile of the device tests (under a minute)
INSTRUMENTED=1 scripts/test.sh   # also the instrumented tests, on an emulator
QUICK=1 scripts/perf.sh          # benchmarks and the performance budgets (about 12 minutes)
```

The device scripts use an emulator AVD named `palma-api36` (824x1648, density 300, API 36,
`google_apis` x86_64 image) and start it headless. Create it once with Android Studio or
`avdmanager`. They refuse physical devices unless you set both `PERF_TARGET=device` and
`ANDROID_SERIAL`.

CI runs the unit tests and compiles everything. It cannot run the device tests, so say in the
pull request which of them you ran.

## Where things are

- `android/core`: search, config parsing, actions. Pure Kotlin, tested on the JVM.
- `android/app`: the activity, drawing and Android integration.
- `android/fixtures`: the example config that tests and benchmarks use in place of the neutral
  config the app ships. A test that needs pins or an HTTP action gets them from there.
- `android/docs/architecture.md`: how it fits together.
- `bench/`: the cross-launcher benchmark. See its README before changing how something is
  measured.

## Style

- Match the code around you. Comments say why, not what.
- User-visible text is plain and short. No exclamation marks.
- Config changes need a parser test, and an entry in `android/README.md`.
- Keep personal data out: no device serials, hostnames, home paths or tokens in code, tests or
  benchmark results.

## Licence

By contributing you agree that your work is released under the MIT licence of this repository.
