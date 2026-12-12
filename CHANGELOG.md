# Changelog

## 0.2.2 (2026-12-12)

- A cold start on the Boox Palma 2 Pro is about a fifth faster: 296 ms to 233 ms (median of 15,
  same session, measured on a side-by-side build of this source; `android/docs/performance.md`).
  - Tachyon no longer has a system starting window. It was a blank page that the system drew
    while the launcher was still starting, and the launcher's start waited behind it. The
    previous app now stays on screen until Home is drawn, which on e-ink is one panel update
    less.
  - Fonts, config and the app list start loading at process start instead of in the activity.
- For developers: `./gradlew :app:assembleLab` builds a side-by-side copy (own package id, debug
  key) for A/B measurements on a phone that has a release-signed Tachyon.

## 0.2.1 (2026-12-11)

- An app icon: a bold T and a text cursor. It follows themed icons on Android 13 and later.
- `> All apps` (`builtin:allApps`) lists every app that is not hidden, A-Z, in the search list,
  paged like any long list. Typing filters it as a normal search. It never auto-launches. Bind it
  to a gesture for a classic app drawer, for example `"swipeUp": "builtin:allApps"`.

## 0.2.0 (2026-11-30)

First public release of the source.

- A fresh install starts with an empty Home and four lines that explain the basics. They go
  away once you pin something or create a config file. Earlier previews started with the
  author's pins and gestures.
- The default config no longer contains "Ask agent", the Obsidian and YouTube keywords, the
  example modes or the example dashboard numbers. If your `config.json` refers to
  `action:agent` without defining it, copy the action from
  `android/fixtures/assets/default-config.json`.
- `> Edit config` now says to install a text editor when no app can open the file.
- The package id is `io.github.akonan.tachyon`. It replaces `dev.palma.launcher` and will not
  change again. Install the new build, copy your `config.json` over, then remove the old one.
- Release builds are signed with a permanent release key.
- The volume keys now change the volume when there is nothing to select (an empty Home or
  list, the dashboard) and while music or an audiobook plays or a call is on. Otherwise they
  still move the selection. `home.volumeKeys` changes this: `"select"` keeps them on the
  selection while audio plays, `"volume"` never uses them for the selection.
- `{secret:NAME}` is now only allowed in an http action's `url`, `headers` and `body`. A config
  that uses it anywhere else (a message, a copy, an intent) gets a config error and that action
  is dropped. When a secret is the URL, status lines show the action's title instead of the host.
- http actions no longer follow redirects. A 3xx shows as "redirect not followed".
- A plain `http://` URL must name its host literally, and only `*.ts.net`, `localhost` and
  `127.0.0.1` are allowed. URLs that hid another host, and placeholders in the host, port or
  user part, are config errors.
- App data is no longer copied when you move to a new phone (device transfer), as it already
  was not backed up to the cloud.
- `PRIVACY.md` lists the files Tachyon writes to shared storage (the lock-screen image and the
  perf export), which stay after uninstall.

## 0.1.0 (research preview, 2026-11-20)

- Camera cutout handling, a dark theme (`home.theme`), and pinning of app shortcuts and custom
  actions.
