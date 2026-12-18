# Tachyon

A text-only Android launcher: fast because it only draws text, hackable because it is one JSON
file. Type two letters and the app is open.

- **Fast, and measured.** It never animates and draws at most once per action. The repo includes
  the benchmark that compares it with 12 other launchers, and the site shows the wins, the ties
  and the losses.
- **Hackable.** Pins, gestures, hardware keys, keywords (`g cats`, `calc 2*3`) and your own
  actions are one `config.json` that you keep like dotfiles. An action can open a URL, an app
  shortcut, an Android intent or a webhook.
- **Made for e-ink, fine on LCD.** It was first built for the Boox Palma 2 Pro. Black on white or
  white on black, nothing moves.

Tachyon is a research preview. Site and user guide: https://akonan.github.io/tachyon-launcher/

![Home with pins, search results, and Home in the dark theme](site/img/screens.png)

## Install

Tachyon needs Android 15 or later.

Tachyon is in no app store; releases are published here on GitHub.

- **Obtainium (recommended, gets updates):** in [Obtainium](https://github.com/ImranR98/Obtainium),
  tap Add, paste `https://github.com/akonan/tachyon-launcher`, Add, then Install.
- **APK:** download `tachyon-research-preview.apk` from the
  [latest release](https://github.com/akonan/tachyon-launcher/releases/latest) and open it. A newer
  APK installs over the old one and keeps your config.

Then set it as the home app (Settings > Apps > Default apps > Home app). The
[install guide](https://akonan.github.io/tachyon-launcher/guide.html#install) walks through each
step, the Android warnings you will see, Boox settings, and what to do if it does not install.

Releases from 0.2.0 on are signed with one permanent key. Its certificate's SHA-256 is

```
97:87:4C:C4:CC:43:41:4A:50:F8:64:29:8F:5C:2A:6B:9A:3E:27:02:64:8B:8E:5B:FB:72:CD:56:B5:F8:E1:71
```

To check a download: `apksigner verify --print-certs tachyon-research-preview.apk` (from the
Android SDK build tools) must print this digest, in lowercase without the colons, as "certificate SHA-256
digest". Obtainium and AppVerifier can pin it too.

## Configure

A fresh install has an empty Home. Pin apps from search (hold a result, "Pin to home"), or type
`> edit config` to open the file. A small example:

```json
{
  "home": {
    "theme": "dark",
    "pins": [{ "label": "Firefox" }, { "label": "Signal" }]
  },
  "gestures": {
    "swipeLeft": { "type": "launchApp", "label": "Camera" }
  },
  "actions": [
    {
      "id": "wiki",
      "title": "Wikipedia",
      "keyword": "w",
      "action": { "type": "openUrl", "url": "https://en.wikipedia.org/wiki/{query:url}" }
    }
  ]
}
```

Each top-level section you write replaces the default one. A mistake never breaks the launcher:
the bad section falls back to its default and `>` shows the errors.
[`android/fixtures/assets/default-config.json`](android/fixtures/assets/default-config.json) is a
fuller example, and [`android/README.md`](android/README.md) documents every key.

## What's here

| Folder | What it is |
| --- | --- |
| [`android/`](android/) | The launcher (Kotlin, plain framework APIs, no UI toolkit) |
| [`bench/`](bench/) | The benchmark harness that measures Tachyon against other launchers, and the runs behind the site's numbers |
| [`site/`](site/) | The website, published to GitHub Pages |

## Build

```sh
cd android
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug/
scripts/test.sh                     # unit tests, and a compile of the device tests
```

It needs JDK 17 and the Android SDK (`local.properties` or `ANDROID_HOME`).

## The numbers

Every figure on the site comes from `bench/`, run on an x86_64 Android emulator. Real-phone
numbers are not published yet, so read "fastest" as "fastest in this benchmark".
[`bench/README.md`](bench/README.md) explains the method, and
[`bench/results/README.md`](bench/results/README.md) lists which runs are included. If you think
a number is wrong for your launcher, open an issue: the harness is there so you can rerun it.

## Privacy

No analytics, no accounts, no network use unless you configure an action that calls a URL.
[PRIVACY.md](PRIVACY.md) lists every permission and what it is for.

## Contributing

Issues and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first: the one
hard rule is that a change may not make the launcher slower. Report security problems
privately, as [SECURITY.md](SECURITY.md) describes.

## Status

- Research preview. The package id is `io.github.akonan.tachyon` and will not change. Previews
  before 0.2.0 used `dev.palma.launcher`; the new build installs next to them.
- Android only. An iPhone version is on the roadmap.
- The docs and the benchmark's device profile and emulator (`palma-api36`) name the Boox Palma,
  because that is the phone it was built on.

## Licence

The code is MIT licensed: see [LICENSE](LICENSE). The fonts in `android/` and `site/` keep their
own licences (SIL Open Font License; the texts are next to the font files).
