# Tachyon for Android

A text-only, Raycast-style Android HOME launcher. It was built first for the Boox Palma 2 Pro
(e-ink, Android 15, 824 x 1648 px) and works on any Android 15 phone. Speed comes first: a cold start, a
HOME press, a keystroke or a tap should each cost at most one e-ink repaint and a few
milliseconds of launcher work. The UI is pure black on white, with no animation, ripple, shadow
or transparency. The best match sits nearest the search bar, in one inverted row.

`docs/architecture.md`
covers the internals, and `docs/performance.md` and `perf/report.md` cover the measurements.

**Bread and butter.** Four numbers come before every other goal: hot start at animation scale 0
and 1, HOME first frame, and HOME settled at 1x. They are defined, with today's values, the
measuring command and the rule for changes that make them worse, in
[docs/performance.md](docs/performance.md#bread-and-butter-the-home-path). If a change moves one of
them to the worse: stop and think before it goes to master.

## Features

- **Home** is an Olauncher-style screen: date, a large clock, a battery and Wi-Fi line,
  and your pins in bold. A fresh install has no pins: Home shows four lines of help until you
  pin something or create a config file. There is no wallpaper and no status bar. Apps are
  resolved by package when the package is known, otherwise by a case-insensitive label match.
  A pin whose app is not installed is drawn in gray.
- **Gestures** (all configurable): swipe left and swipe right are unbound by default, and swipe
  up or a tap on the bar opens search with the keyboard. Swipe down opens notifications and a
  long press opens Commands. Double tap is off.
  A vertical swipe counts after 12 % of the screen height, or already after 16 dp when it is a
  fast flick (600 dp/s or more on average since touch-down); a slow drift never counts early.
- **Search** is fuzzy across apps, app shortcuts, system settings, commands, custom actions and
  modes. Ranking goes exact > prefix > word start > acronym > substring > fuzzy, boosted by
  frecency (persisted, with a 7-day half-life). When a query of four or more letters matches
  nothing, titles one typing mistake away are offered instead (`mqrlin` finds Marlin Ferry); such a
  near miss is never auto-launched. An empty query shows recent apps. Back clears the
  search and returns Home.
- **All apps** (`> All apps`, `builtin:allApps`) lists every app that is not hidden, A-Z, in the
  search list: drag or use the volume keys to page through it (no fling scrolling). Typing filters
  it as a normal search; Back returns Home. It is never auto-launched or learned from; opening an
  app from it counts for frecency as usual.
- **HOME on Home opens search** with the keyboard (as Launcher3 toggles all-apps): from any app,
  HOME HOME is "search", and HOME again closes it (`home.homeOpensSearch`, default on). It only
  applies when Home itself has the focus: HOME with the notification shade, the Boox control
  centre, a dialog or a translucent app over Home just shows Home.
- **Auto-launch** (Olauncher-style): when the query is plain text of at least two letters and the
  only match is one app, it launches at once, without drawing the one-row list first
  (`search.autoLaunch`, `search.autoLaunchMinChars`). Never for shortcuts, actions, commands,
  settings, keywords or the calculator; at most once per search. Keys typed after the launch,
  before the app takes the focus, are ignored (no search, no repaint). Trade-off: free text whose
  first letters happen to match exactly one app (for example a prompt that starts like a rare app
  name) launches that app before a fallback can appear; use a keyword (`g ...`),
  raise `autoLaunchMinChars` to 3, or turn auto-launch off if that bites.
- **Deterministic top result**: the item you open for a query is pinned first the next time you
  type exactly that query, whatever frecency says, until you pick something else for it
  (`search.learn`, stored in `learned.tsv`; "Clear history" forgets it, and so do hiding the
  item and uninstalling its app). Ties break by title, then id.
- **Fallbacks** when nothing matches: "Web search: <query>" by default, and any action you add
  (for example "Ask agent: <query>"), the first one selected, so any text plus Enter does
  something (`search.fallbacks`).
- **Keyword actions** take an argument: `g cats` and `calc 2*3` are bundled, and you write your
  own, such as `yt lofi`, `ob buy milk` or `agent summarize my inbox` (an HTTP POST to your own
  endpoint). A live preview row shows what
  will run. After "keyword␣" the result list is frozen and each keystroke repaints only the bar
  and the preview row; the bar wraps and grows upward for long (dictated) prompts
  (`search.freezeArgumentList`).
- **Calculator**: typing `2*(3+4)` or `=sqrt(2)` shows the result row as you type, and Enter
  copies the result. It supports `+ - * / ^ % !`, parentheses, functions such as `sqrt`, `ln`,
  `round(x, n)` and `hypot`, and the constants `pi`, `e`, `tau` and `phi`. Every function is
  bounded, so no input can hang the UI.
- **Commands** (`>`): Full refresh (clears ghosting), Refresh mode, Front light, Wi-Fi,
  Bluetooth, Timer, Lock screen (only if the accessibility service is enabled), Reload config,
  Edit config, Update lock screen, Restore Boox screensaver, Key tester, Performance stats,
  Reindex apps, Clear history, plus your own
  commands. Rows show current values where Android lets the app read them.
- **Pins can be actions**: "Pin to home" in Actions also works on an app shortcut
  ("Slack: #dailies", "Firefox: New tab") and on your own actions and commands, not only on apps.
  The pin is stored as `{ "label": ..., "action": ... }` in `home.pins` (or the active mode's
  pins). A pinned shortcut is also registered with Android as pinned, so it keeps working after
  its app stops publishing it, as chat apps do with conversations. Hold the pin and choose "Unpin
  from home" to remove it. Not yet: shortcuts of work-profile apps, settings rows and built-in
  commands. Home shows only as many pins as fit the screen (7 on the Palma); a pin beyond that is
  saved but not drawn.
- **Theme** (`home.theme`, or `> Theme`): `light` (default), `dark` (white on true black) or
  `system` (follows the phone's dark theme). The launcher also tells Android its night mode, so
  the system's starting window has the same background as Home. The lock-screen image stays
  black on white.
- **Camera cutout**: content starts below a notch or punch-hole camera (16 units of space under
  it). Nothing changes on a screen without one.
- **Modes** (`mode`, then Enter): cards from the config. Switching a mode changes the Home pins and
  gestures and applies whatever device settings an app is allowed to change. Settings it cannot
  change are named once in the status line. Typing `mode cod` lists matching modes as rows.
- **Dashboard** (`dash`, then Enter): a countdown, three stats, a "Remember" line and optional art
  (none, rings, waves or dots). The data is static sample data from the config for now.
- **Lock-screen dashboard** (off by default, `lockscreen.enabled`): the same dashboard in the
  07-lock-screen layout, pure black and white, written to `Pictures/tachyon-lockscreen.png` at the
  panel's size (824x1648). On a Boox the launcher points the sleep screen at that file with
  Onyx's `onyx.action.SCREENSAVER` broadcast (type 16); Boox re-reads the file at every sleep. It
  republishes after an unlock (once idle on Home) and every 15 minutes between 09:00 and 23:00
  while awake, and skips the work when nothing changed. `> Update lock screen` publishes now,
  `> Restore Boox screensaver` points the sleep screen back at Boox's default image.
  The image is in shared storage, readable by other apps: see [PRIVACY.md](../PRIVACY.md).
- **Actions** (hold a result or a pin, the Actions button, or hold Enter or the smart key): Open,
  the app's shortcuts, Pin or Unpin, Hide or Show in search, App info and Uninstall. Pin and hide
  are written to `config.json` atomically.
- **Hardware keys**: volume up and down move the selection, and Enter, D-pad center or the smart
  key run it. Holding one of those for half a second opens Actions. Raw keycodes can be bound.
  When there is nothing to select (Home without pins, an empty list, the dashboard), or while
  music plays or a call is on, the volume keys change the volume as usual (`home.volumeKeys`
  changes the audio part, see Gestures and keys).
- **Dictation and accessibility**: the search field is an editable accessibility node, so Wispr
  Flow's bubble and dictation, as well as TalkBack, work in the launcher.
- **Secrets** (tokens, private URLs) live only on the device, in `noBackupFilesDir/secrets.tsv`.
  The config refers to them as `{secret:NAME}`, and they are never shown, logged or echoed in
  errors. They may only appear in an `http` action's `url`, `headers` and `body`: the config
  parser rejects them in messages, copy, URLs, intents and the calculator, so a config copied
  from someone else cannot display a secret, put it on the clipboard or hand it to another app.
  When an HTTP action's URL comes from a secret, its status lines name the action ("Ask agent:
  HTTP 500"), not the host. While a secret is typed, the keyboard is switched to password mode.

## Keyboard and gesture map (default config)

| Input | Home | Search and lists |
| --- | --- | --- |
| Swipe up / tap bar | Search with keyboard | Drag on rows: page up and down |
| Swipe down | Notifications | Home (when already at the top of the list) |
| Swipe left / right | Unbound (bind them in `gestures`) | n/a |
| Long press | Commands | Actions for that row |
| Tap pin / hold pin | Launch / Actions | n/a |
| Volume up / down | Move through pins (bottom first); volume when there are none | Move the selection; volume when the list is empty |
| Enter, smart key | Run selected pin (or open search) | Run selected row |
| Hold Enter or smart key (500 ms) | Actions | Actions |
| Back / HOME | n/a | Clear and return Home (one repaint) |
| Typing on Home | Opens search with that text | n/a |

Query prefixes: `>` lists commands, `mode` (Enter) opens Modes, `dash` (Enter) opens the
Dashboard, `=` forces the calculator, and `secret set NAME VALUE`, `secret rm NAME` and
`secret list` manage secrets.

## Configuration

The bundled default is `app/src/main/assets/default-config.json`: a neutral first run with no
pins. `fixtures/assets/default-config.json` is a fuller example (pins, gestures, modes, an HTTP
action); the tests, the benchmark build and the Baseline Profile build use it in place of the
bundled one. Your override is
`/sdcard/Android/data/io.github.akonan.tachyon/files/config.json`. Every top-level section in the
override replaces the default's section of the same name. Errors never break the launcher:
the bundled defaults stay in effect for any bad section, and a "Config: n errors" row appears
under `>`.

```sh
adb -s <serial> pull /sdcard/Android/data/io.github.akonan.tachyon/files/config.json   # if it exists
adb -s <serial> push config.json /sdcard/Android/data/io.github.akonan.tachyon/files/config.json
adb -s <serial> shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.RELOAD_CONFIG
```

You can also run `> Reload config` on the phone, or `> Edit config` to create the file and open
it in an editor app.

A cold start reads an internal snapshot of `config.json` (external storage can be slow or not
yet mounted right after boot) and compares the external file after the first frame. A file
pushed while the launcher was not running is therefore applied right after the first frame of
the next start (or at once with the RELOAD broadcast). If the external storage is not readable
yet, the snapshot and the loaded config are kept and the check is retried (every 5 s for a
minute, and on the next start); an unreadable file is never taken for "no config.json".

Actions can be written as objects or as short strings: `"app:<package or label>"`,
`"url:<url>"`, any `scheme://...`, `"builtin:<command>"`, `"mode:<id>"`, `"action:<id>"`,
`"settings:<panel>"` and `"none"`. A list runs as a sequence. Templates can use `{query}`,
`{clipboard}`, `{selection}`, `{secret:NAME}` and `{date}`, with the filters `:url`, `:json`,
`:trim`, `:upper` and `:lower`. `{secret:NAME}` is accepted only in an `http` action's `url`,
`headers` values and `body`; anywhere else it is a config error.

**Pins and Home**

```json
"home": {
  "showStatusBar": false, "alignment": "left", "bold": true, "clock24h": true,
  "dateFormat": "EEE d MMMM",
  "pins": [
    { "label": "Firefox", "package": "org.mozilla.firefox" },
    { "label": "Signal" },
    { "label": "Ask agent", "action": "action:agent" }
  ]
}
```

`dateFormat` is a java.time pattern and may include a zone (for example `EEE d MMMM z`). An
invalid pattern is reported and replaced by the default.

**Gestures and keys**

```json
"gestures": { "swipeLeft": "app:org.mozilla.firefox", "swipeRight": "app:Camera",
              "swipeUp": "builtin:openSearch", "doubleTap": "builtin:lockScreen", "tapClock": "app:Clock" },
"keys": { "volumeUp": "builtin:selectPrevious", "volumeDown": "builtin:selectNext",
          "smartKey": "builtin:runSelected", "smartKeyLong": "builtin:openActions",
          "smartKeyCodes": [287], "code:131": "builtin:openDashboard" },
"home": { "volumeKeys": "auto" }
```

`home.volumeKeys` decides what volume keys bound to `selectPrevious`/`selectNext` do:
`auto` (default) moves the selection, but changes the volume when nothing can move or while music
plays or a call is on; `select` always moves the selection when something can move, even while
an audiobook or music plays (with nothing to move the keys still change the volume); `volume`
never uses them for the selection, they always change the volume. D-pad up/down always move, and
keys bound to other actions are not affected. Any other value is a config error and `auto` is used.

Any gesture or key can run a builtin. `"swipeUp": "builtin:allApps"` gives a classic app drawer
(every app A-Z, paged); the default stays `openSearch`. The builtins are listed in
[docs/architecture.md](docs/architecture.md).

**Keyword actions and aliases**

```json
"actions": [
  { "id": "web", "title": "Web search", "keyword": "g", "action": "url:https://www.google.com/search?q={query:url}" },
  { "id": "daily", "title": "Daily note", "aliases": ["today"], "action": "obsidian://daily" },
  { "id": "share", "title": "Share text", "keyword": "share",
    "action": { "type": "intent", "action": "android.intent.action.SEND", "mimeType": "text/plain",
                "extras": { "android.intent.extra.TEXT": "{query}" } } }
]
```

**Webhook or agent action with a secret.** Store the values on the phone, never in the repo:

```sh
adb -s <serial> shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver \
  -a io.github.akonan.tachyon.SET_SECRET --es name agent_url --es value 'https://agent.example.ts.net/v1/run'
adb -s <serial> shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver \
  -a io.github.akonan.tachyon.SET_SECRET --es name agent_token --es value '<token>'
```

You can also type `secret set agent_token <token>` in the search bar (it is masked there).

```json
{ "id": "agent", "title": "Ask agent", "keyword": "agent",
  "action": { "type": "http", "method": "POST", "url": "{secret:agent_url}",
              "headers": { "Authorization": "Bearer {secret:agent_token}" },
              "contentType": "application/json",
              "body": "{\"prompt\": \"{query:json}\", \"source\": \"tachyon\"}",
              "successMessage": "Sent to agent", "timeoutMs": 15000 } }
```

Secrets are allowed only in these three fields of an `http` action. Status lines for a request
whose URL is a secret use the action's title ("Ask agent: timed out", or "Request" when there
is none) instead of the host; a URL written in the config keeps its host as the label. The first
line of an error response is shown as the server sent it. Redirects are not followed: a 3xx
response is reported as an error ("Ask agent: HTTP 302 redirect not followed").

Android blocks plain `http://`. The app allows cleartext only to Tailscale MagicDNS names
(`*.ts.net`, already encrypted by WireGuard) and to localhost. The config parser rejects any
other `http://` host with an explanation, so use `https://` or the MagicDNS name.

**Calculator**: there is nothing to configure (`"search": { "calculator": true }`). The
`calc <expr>` keyword also works.

**Modes**

```json
"defaultMode": "daily",
"modes": [
  { "id": "daily", "name": "Daily" },
  { "id": "evening", "name": "Evening reading",
    "summary": { "Refresh": "HD", "Front light": "Warm 30%" },
    "settings": { "refresh": "hd", "frontLight": "30", "wifi": "off", "notifications": "silent" },
    "pins": [ { "label": "KOReader" }, { "label": "Kindle" } ],
    "gestures": { "swipeLeft": "app:KOReader" },
    "onEnter": ["settings:display"] }
]
```

**Dashboard (sample data)**

```json
"dashboard": { "countdown": { "label": "days to the new year", "date": "2027-01-01" },
               "stats": [ { "label": "Commits", "today": 23, "week": 96 } ],
               "remember": "Ship it", "art": "waves" }
```

**Lock-screen dashboard** (defaults shown; not in the bundled config, every key optional)

```json
"lockscreen": { "enabled": false, "onUnlock": true, "intervalMinutes": 15,
                "hours": { "from": "09:00", "to": "23:00" }, "whileAsleep": "off",
                "layout": "lock", "mono": true, "art": null, "minBatteryPercent": 15,
                "bottomInset": 0, "settleMs": 1500, "stampRenderTime": false }
```

`enabled`: master switch for the automatic triggers (it changes a phone setting, so it is
opt-in). `onUnlock`: publish `settleMs` after an unlock once the launcher is in front and idle
on Home (it waits while you type, at most about ten seconds; if you leave first it runs three
seconds later). `intervalMinutes` (5-240, 0 = off) and `hours` (`HH:mm`, `to` inclusive, may wrap
past midnight): the awake cadence, aligned to the wall clock (09:00, 09:15, ...), with one
non-wakeup alarm; it never wakes the device, a tick due during sleep runs at the next wake, and
the minute tick catches up if an alarm was dropped (more than 90 s overdue). `whileAsleep`: only `off` (updating the
panel while asleep is not built). `layout`: `lock` (07) or `dashboard` (06 plus a footer).
`mono`: threshold to pure black and white. `art`: `none`, `rings`, `waves`, `dots`, or null to
use `dashboard.art`. `minBatteryPercent`: scheduled publishes are skipped below it (unlock and
manual ones still run). `bottomInset`: mockup units kept clear for Boox's bottom status bar.
`stampRenderTime`: debug, prints the render time in the footer (every tick then becomes a
change). Any error in the section keeps the feature off until it is fixed.

Commands: `> Update lock screen` (always renders, writes and points the sleep screen, even with
`enabled` false; the status line reports size and milliseconds) and `> Restore Boox screensaver`
(Boox's `/system/media/standby-1.png`; the screensaver style chosen in Boox settings cannot be
read back by an app, so restore that by hand). A restore holds: automatic publishes keep the file
current but do not point the sleep screen at it again until you run `> Update lock screen` or
turn `enabled` off and on. Over adb (DUMP-protected, works with the launcher
not running):

```sh
adb -s <serial> shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.PUBLISH_LOCKSCREEN
adb -s <serial> shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.PUBLISH_LOCKSCREEN --ez force false
```

The second form skips the work when the content is unchanged. Before enabling it on the Palma,
check on the phone that the Boox screensaver broadcast works on your firmware, and note the
current Boox screensaver settings: an app cannot read them back.

**Search behaviour** (defaults shown)

```json
"home":   { "homeOpensSearch": true },
"search": { "autoLaunch": true, "autoLaunchMinChars": 2, "learn": true,
            "freezeArgumentList": true, "fallbacks": ["action:agent", "action:web-search"] }
```

`homeOpensSearch`: HOME while Home has the focus opens search with the keyboard.
`autoLaunch` / `autoLaunchMinChars` (1-32, letters and digits counted): launch a unique app match
while typing. `learn`: pin the item picked for an exact query first next time.
`freezeArgumentList`: after `keyword␣` the list stays what the keyword alone matched and only the
bar (which wraps upward, up to 6 lines) and the preview row repaint. `fallbacks`: rows offered
when nothing matches, in order, the first selected; each is `"action:<id>"` (titled from that
action) or `{ "title": "New note", "action": "url:https://.../{query:url}" }`. Never shown for
`secret ...` input.

**E-ink repaint policy**

```json
"eink": { "damage": "full", "coalesceMs": 0, "launchTapGuardMs": 500, "panel": "auto" }
```

`panel`: `auto` (default), `eink` or `lcd`. `auto` is e-ink on Onyx/Boox hardware and LCD everywhere
else; on another e-ink device set `eink`. On an LCD panel the launcher does two things it never
does on e-ink: the keyboard appears at rest at once instead of sliding in (the launcher sets its
own animation duration to zero; where the system does not allow that, the keyboard slides in as
usual), and, while system animations are on, the window carries
`FLAG_SHOW_WALLPAPER` so HOME uses the short transition in which Home stands still and the app
slides away (the opaque white window always covers the wallpaper). To try either on the Palma,
set `"panel": "lcd"`; `dumpsys activity io.github.akonan.tachyon/.LauncherActivity` prints the resolved
`panel` line.

`damage`: `full` (default) repaints the whole launcher view on every change; `regions`
invalidates only what changed since the last frame (a selection move repaints two rows, an
argument keystroke the bar and preview row: 15-37% of the view instead of 100%). On the emulator
`regions` costs about 7 ms more main-thread time per frame (software surface lock), so it is
off until the panel shows whether smaller damage is visibly faster (try it on the Palma). `coalesceMs`: during a burst (fast typing,
held volume key) draw at most one frame per window; search still runs per key. 0 = off (the
emulator default); a starting value to tune on the Palma is about 150-250 ms (the measured DU /
A2 waveform time of the active refresh mode). `launchTapGuardMs`: taps are ignored this long
after the launcher started an app, so a second tap on a slow panel cannot hit the next row or
land in the opening app.

Other `search` keys are `maxResults`, `showRecents`, `recentCount`, `includeShortcuts`, `hidden`
(packages or item ids), `jumps`, `frecencyHalfLifeDays` and `autoShowKeyboard`. `home.renderer`
is `window` (the default: a CPU window with no GPU work), `layer` or `gpu`.

## Build, test, benchmark

Requirements: JDK 17 and the Android SDK (`local.properties` or `ANDROID_HOME`). Every script
picks the dedicated `palma-api36` emulator (824x1648, density 300) and starts it headless if it
is not running. They refuse other AVDs (unless `ALLOW_OTHER_AVD=1` is set) and physical devices
(unless both `PERF_TARGET=device` and `ANDROID_SERIAL` are set).

```sh
./gradlew :app:assembleRelease           # app/build/outputs/apk/release/app-release.apk (R8 full mode)
scripts/test.sh                          # JVM tests (core + app) and compile checks for test/benchmark APKs
INSTRUMENTED=1 scripts/test.sh           # plus the instrumented tests on the emulator
scripts/bench-core.sh                    # JMH (host); fails on per-parameter budgets
scripts/perf.sh                          # everything: tests, JMH, Macrobenchmarks, adb timings, report
QUICK=1 scripts/perf.sh                  # shorter run
scripts/baseline-profile.sh              # regenerate the Baseline/Startup Profile
scripts/smoke-emulator.sh                # install on the emulator as HOME and print am start timings
```

`scripts/perf.sh` writes `perf/report.md`, appends to `perf/history.csv` and exits non-zero when
any budget in `perf/budgets.json` is exceeded. Raw outputs go to `build/perf/<timestamp>/`.
Inside the app, `> Performance stats`, or
`adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity`, shows the last 32 samples of
startup, HOME resume, query, launch, key-to-draw and keyboard-request-to-shown times, plus frame and damage counters.

"Frames" in the budgets and the report are launcher-window traversals in which a launcher view
actually drew (layout- or insets-only traversals with nothing to draw are not counted). Frames of
other windows are not counted: opening search also costs the keyboard's own panel update, and a
cold app launch the system's starting window. With `TRACES=1`, each `tachyon.draw` in the Perfetto
traces carries a `tachyon.drawCause:<caller>` or `tachyon.drawExternal` (system traversal or the
clock) slice that names who asked for it.

## Installing with adb

Most people install the APK from the releases page; see the user guide on the site. From a
computer, replace `<serial>` with the serial from `adb devices`.

1. **Install** a build:
   ```sh
   adb -s <serial> install -r app/build/outputs/apk/release/app-release.apk
   ```
   A local release build is signed with the debug key unless `TACHYON_KEYSTORE` is set, so it
   cannot update an install from the releases page. Uninstall that one first.
2. **Compile it with the bundled profile.** A sideloaded APK is otherwise only JIT-compiled until
   background dexopt runs. The launcher also writes its profile once after the first start, so
   the next idle dexopt picks it up anyway.
   ```sh
   adb -s <serial> shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE \
     -n io.github.akonan.tachyon/androidx.profileinstaller.ProfileInstallReceiver
   adb -s <serial> shell cmd package compile -f -m speed-profile io.github.akonan.tachyon
   ```
3. **Try it before making it HOME**: open "Tachyon" from the app list, or
   `adb -s <serial> shell am start -n io.github.akonan.tachyon/.LauncherActivity`.
4. **Set it as HOME**: Settings → Apps → Default apps → Home app → Tachyon, or
   ```sh
   adb -s <serial> shell cmd package set-home-activity io.github.akonan.tachyon/.LauncherActivity
   ```
   App shortcuts in search appear only while Tachyon is the default HOME.
5. **On a Boox**: in Boox settings (Apps → App Freeze / Background management), allow Tachyon to
   run in the background or exclude it from freezing, so the system does not kill it and every
   HOME press stays a warm resume.
6. **Optional**: enable "Tachyon" under Accessibility for Lock screen and Recents. Allow "Modify
   system settings" for Front light, and Do Not Disturb access for mode notification settings.
   Run `> Key tester` and press the device's smart key to learn its keycode, then add it as
   `"keys": { "smartKeyCodes": [<code>] }`.
7. **To go back**, choose your old launcher under Settings → Default apps → Home app.
   Uninstalling Tachyon deletes its config and secrets.

## Status and next steps

All tests and the emulator performance budgets pass (see `perf/report.md`). There are no
real-phone measurements yet. The first device run should be
`PERF_TARGET=device ANDROID_SERIAL=<serial> scripts/perf.sh`, which also does the A/B test of
`home.renderer` (`window`, `layer` or `gpu`).

HOME speed against other launchers (emulator, `bench/` session `home-n200`, n=200 per
launcher and animation scale): Tachyon is **not separable from the fastest within about ±3 ms**. Its HOME first frame
median is 21.5 ms at 0x and 22.1 ms at 1x, against 20.7-23.8 ms for MinimalSF, Pie, Pixel Launcher
and Olauncher, and every within-round paired 95% CI of the difference to Tachyon includes 0. It does
not have the best tail: its p90 is the worst of the five (53.7 ms at 0x, 41.4 at 1x, others
28-35 ms). The slow returns are not an S3 regression (pre-S3 and S3 APK both show them, session
`home-apk-ab`); traces put the extra time in system-side surface and buffer allocation for the
software window, which the emulator stalls under host load. With animations on, HOME takes 533 ms
to settle against 266 ms for Pie and Olauncher. Details in `docs/performance.md` (H2, H2b).
The "Keyboard request → shown" sample runs from the keyboard request to the first insets report of
the keyboard (animations 0 on the emulator); it does not include the slide-in.

- **Dashboard data endpoint**: the countdown, stats and Remember text are static config values.
  Next is a `dashboard.source` URL, fetched in the background on the net thread with a secret
  token and cached, then rendered with the existing layout, which is already reusable for
  bitmaps.
- **Lock-screen dashboard on the Palma**: built and tested on the emulator (07 layout, black and
  white, publisher, commands, after-unlock trigger, awake cadence). The Boox sleep screen is Onyx's doze dream, not Android's keyguard
  wallpaper, so the mechanism is the `onyx.action.SCREENSAVER` broadcast with a stable file in
  `Pictures/`, not `WallpaperManager.FLAG_LOCK`. Still to do on the phone: the
  experiments E0-E9 (does the broadcast work on firmware 4.2, is the file re-read at every sleep,
  is `USER_PRESENT` delivered, do non-wakeup alarms fire while awake), then optionally WI-7 (a last
  check before sleep) and WI-9 (updates while asleep), which depend on those results.
- **Smart key discovery**: run `> Key tester` on the Palma and press the smart key. If it reaches
  the app, add its code to `keys.smartKeyCodes`. If Boox intercepts it, bind it in Boox's own
  button settings to "open app: Tachyon" instead.
- **Device-dependent features to verify on the phone**: Onyx full refresh and refresh mode
  (reflection, unverified), the front light following Android brightness, and the Wispr Flow
  bubble appearing in the search field.
- Not built: scheduled mode switching, and lock-screen updates while the device sleeps.
