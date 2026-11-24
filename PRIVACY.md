# Privacy and permissions

Tachyon has no analytics, no crash reporting, no accounts and no ads. It makes no network
request unless you configure one. Nothing leaves the device on its own.

## What is stored, and where

Everything in this table stays in the app's own storage on the phone and is deleted when you
uninstall. The two files under "Shared storage" below are the exceptions. None of it is
included in Android backups or in a transfer to a new phone.

| What | Why |
| --- | --- |
| `config.json` | Your settings. Only exists once you pin something or run `> edit config` |
| Launch history | How often and how recently you opened each result, and which result you chose for a typed query (up to 256 pairs), to rank search. `> Clear search history` deletes it. `"learn": false` under `search` stops the query pairs |
| The app list | A cached list of installed apps and their shortcuts, so the first search is instant |
| Secrets | Values you set with `secret set NAME VALUE`, for actions that call your own services. Kept in the app's private storage, never in `config.json` |
| The performance log | Timings of start-up, searches and launches, kept for 30 days in one CSV file per day. Timings and the reason for each start, no query text or app names. It leaves the app only when you run `> Export perf log` (see below) |

### Shared storage

These files are written to the phone's shared folders, where other apps can see them. They are
not deleted when you turn the feature off or uninstall; delete them by hand.

| What | When | Where | Who can read it |
| --- | --- | --- | --- |
| The lock-screen image: the dashboard as drawn, with the date, the countdown, the stats and the "Remember" text | When `lockscreen.enabled` is on (off by default): after an unlock and on its schedule. Also every time you run `> Update lock screen` or the adb command, even when `enabled` is off | `Pictures/tachyon-lockscreen.png`, or `Pictures/tachyon-lockscreen-N.png` if that file cannot be written | Any app with photo or media access. A photo backup app may upload it |
| The exported performance log | Only when you run `> Export perf log` | `Download/tachyon-perf-<date>.csv` | Any app with access to your files |

On Onyx/Boox devices Tachyon also sends the image's file path to the sleep screen in an
`onyx.action.SCREENSAVER` broadcast: on every `> Update lock screen`, and while the feature is on,
the first time, when the path changes and at most once a day after that. Any installed app can receive it. It carries only the path, not the image.

## Permissions

| Permission | What it is for | When it is used |
| --- | --- | --- |
| `INTERNET` | HTTP actions you write in the config (webhooks) | Only when you run such an action. The default config has none |
| `ACCESS_WIFI_STATE` | Showing Wi-Fi on or off in the Home status line | When Home is drawn |
| `REQUEST_DELETE_PACKAGES` | The "Uninstall" action on an app | Opens Android's own confirmation dialog |
| `SET_ALARM` | The `> Timer` command | When you run it |
| `WRITE_SETTINGS` | Front light and brightness on e-ink devices | Only after you allow "Modify system settings" |
| `ACCESS_NOTIFICATION_POLICY` | A mode that silences notifications | Only after you grant Do Not Disturb access |
| `EXPAND_STATUS_BAR` | Opening the notification shade with a swipe down | When you swipe down on Home |

It also asks Android for the list of launchable apps, which every launcher needs.

## Optional system roles

Both are off until you turn them on in Android's settings, and Tachyon works without them.

- **Accessibility service.** Used only to perform three system actions that Android offers no
  other way to do: lock the screen, open the notification shade or quick settings, and show
  recent apps. It subscribes to no events and cannot read the screen
  (`canRetrieveWindowContent` is false).
- **Digital assistant app.** Used only for `jumpCut`, which removes the system's transition when
  HOME returns to Tachyon. It does not listen, record or read screen content.

## Network rules

HTTP actions must use `https`. Plain `http` is allowed only to `localhost` and to Tailscale
names (`*.ts.net`), where the connection is already encrypted.

## The website

The site is static and hosted on GitHub Pages. It sets no cookies, loads no trackers and
embeds nothing from other sites.
