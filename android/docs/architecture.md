# Tachyon architecture

A text-only, Raycast-style Android HOME launcher for the Boox Palma 2 Pro (e-ink, Android 15,
824 x 1648 px, density 300). One user, sideloaded. Speed is the top requirement: cold start,
HOME resume, keystroke-to-results and tap-to-launch.


## Modules

```
launcher/
  settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradlew (Gradle 8.14.5)
  core/   pure Kotlin/JVM (no Android): search, ranking, config, actions, calculator, frecency
  app/    Android application io.github.akonan.tachyon (minSdk 30, target/compile 36), plain Views
  benchmark/        Jetpack Macrobenchmark (com.android.test) against the app's `benchmark` build type
  baselineprofile/  Baseline + Startup Profile generator (androidx.baselineprofile producer)
  scripts/bench-core.sh   JMH run + budget table (fails when a budget is exceeded)
  scripts/test.sh         fast tests (JVM + compile checks); INSTRUMENTED=1 adds emulator tests
  scripts/perf.sh         everything + perf/report.md, perf/history.csv vs perf/budgets.json
  docs/architecture.md    this file; docs/performance.md: perf harness, budgets, profiles
```

Toolchain: AGP 8.13.2, Kotlin 2.3.21, JDK 17, JUnit 5.11, JMH 1.37 via `me.champeau.jmh`.

### Why the split

`:core` holds every piece of logic that can be expressed without Android: it is unit-tested and
benchmarked on the host JVM in seconds, and it has **zero runtime dependencies** besides the
Kotlin stdlib (smaller APK, less class loading at cold start). `:app` adds Android
implementations of the platform interfaces and the UI.

`:app` deliberately uses only the platform theme and plain `View`s: no AppCompat, Material or
Compose. Each would add class loading, inflation and a runtime to cold start for no visual gain
on a monochrome, animation-free e-ink UI. Release builds use R8 full mode (AGP 8 default) with
`-allowaccessmodification -repackageclasses`; `:core` uses no reflection, so it needs no keep rules.

Bundled fonts (full TTFs, SIL OFL; licenses in `app/src/main/assets/licenses/`):
`res/font/atkinson_hyperlegible_{regular,bold}.ttf`, `res/font/ibm_plex_mono_{regular,medium}.ttf`.

## Core packages (`io.github.akonan.tachyon.core`)

| Package | Main types | Role |
| --- | --- | --- |
| (root) | `LauncherEngine`, `HomePin` | Facade the app uses. Owns config, index, searcher, frecency, runner. |
| `platform` | `AppSource`, `ShortcutSource`, `ActionExecutor`, `Clock`, `Storage`, `SecretStore`, `AppEntry`, `ShortcutEntry`, `IntentRequest`, `HttpRequest`, `SelectionInfo` | Interfaces that `:app` implements; tests use fakes. |
| `config` | `ConfigLoader`, `ConfigParser`, `LauncherConfig`, `ConfigIssue`, `SettingsCatalog` | JSON config to typed model, validation, layered fallback. |
| `action` | `Action` (sealed), `ActionRunner`, `ActionResult`, `BuiltinCommand`, `Gesture`, `HardwareKey` | Actions as data; composition and templating in core, effects delegated. |
| `search` | `SearchIndex`, `Searcher`, `SearchItem`, `ItemKind`, `SearchResults`, `SpecialResult`, `QueryParser`, `ParsedQuery`, `Tier`, `Screen` | Index, matcher, ranking, query classification. |
| `catalog` | `CatalogBuilder`, `AppResolver` | Apps, shortcuts, settings, commands, config actions and modes into `SearchItem`s; resolution of app references by package or label. |
| `lock` | `LockSchedule` | Wall-clock cadence of the lock-screen publish (`nextTick`, `inWindow`, `isDue`): interval multiples inside `lockscreen.hours`, wrap past midnight, DST gaps skipped and overlaps fired twice. Pure, JVM-tested. |
| `dashboard` | `DashboardData` | Dashboard display strings from `dashboard` config and today's date (countdown, labels, stats), plus `fingerprint()`: a stable FNV-1a hash of everything an off-screen render depends on. |
| `frecency` | `FrecencyStore` | Exponentially decayed usage, TSV persistence. |
| `calc` | `Calculator` | Recursive-descent evaluator and result formatting. |
| `template` | `Template`, `TemplateContext` | `{query}`, `{clipboard}`, `{secret:NAME}`... compiled once. |
| `json` | `Json`, `JsonValue` | Tiny dependency-free JSON parser and writer. |
| `text` | `TextNormalizer` | Lowercase, diacritic folding, word starts. |
| `testing` | `SyntheticCatalog` | Deterministic 300-app / 1000-shortcut data for tests, JMH and on-device perf tests. R8 strips it from release builds. |

### App integration (the API `:app` should use)

```kotlin
val engine = LauncherEngine(storage, Clock.SYSTEM, secretStore, androidExecutor)

// Cold start: bundled default plus optional user override (never throws)
val load = engine.loadConfig(assets.read("default-config.json"), overrideFileOrNull?.readText())
if (load.hasErrors) showOnce(load.errors)           // also: ">" then "Config errors"
engine.loadState()                                  // frecency.tsv + mode.txt via Storage

// App list (build off the main thread, swap on main)
val idx = engine.prepareIndex(apps, shortcuts)
mainThread { engine.installIndex(idx, apps, shortcuts) }

// Home
engine.homePins()                  // List<HomePin(label, action, resolved, packageName)>
engine.gestureAction(Gesture.SWIPE_LEFT)?.let(engine::run)
engine.keyAction(HardwareKey.VOLUME_DOWN)            // Builtin(SELECT_NEXT): the UI handles it
engine.config.home / engine.config.search            // showDate, alignment, autoShowKeyboard ...

// Search, per keystroke (reuse one SearchResults)
val results = engine.search(text, reusableResults)
results.screen         // SEARCH | COMMANDS | MODES | DASHBOARD
results.special        // Calculation(formatted) or Keyword(item, argument): top row
results[i]             // SearchItem, best first: draw index 0 nearest the bar
results.totalMatches   // "5 results"
engine.openBest(results)                 // Enter / smart key
engine.open(results[i], results.query)   // tap a row (records frecency)

engine.saveState()                       // onStop
engine.onChanged = { repaintHomeOnce() } // mode switches
```

`ActionExecutor` is what `:app` must implement. Every method returns `ActionResult`
(`Ok(message?)`, `Error(message)`, `Unsupported(message)`) and must never throw.
`builtin(...)` receives the commands core does not handle itself: UI navigation (open search,
commands, modes, dashboard, actions, select next/previous, run selected), `reloadConfig` (the app
reads the override file and calls `loadConfig` again), `fullRefresh`, `lockScreen` (through an
accessibility service if one is enabled, else return `Unsupported`), notifications, quick
settings, `appInfo`, `uninstall`, `pinToHome`, `hideFromSearch`, `reindexApps`. Core handles
`clearHistory` and `showConfigErrors`.

## Search and ranking

The index is a structure-of-arrays built once per app-list or config change:
normalized titles concatenated into one `CharArray` (lowercase, diacritics stripped, separators
collapsed), word-start offsets (spaces, camelCase `YouTube`, letter/digit `T3`, `1Password`),
a 64-bit character-presence mask per item for O(1) rejection, normalized aliases and keyword,
kind bits, a tie-break rank (kind, then alphabetical) and a mutable frecency boost slot.

A query is normalized the same way. Each item gets one score:

```
score = tier * 2^20 + quality (0..~220k) + frecency boost (0..500k)
```

| Tier | Name | Example |
| --- | --- | --- |
| 8 | Alias exact | alias `bt` on Bluetooth |
| 7 | Exact title | `mail` on Mail |
| 6 | Title prefix | `ob` on Obsidian |
| 5 | Word start | `flow` on Wispr Flow |
| 4 | Acronym or multi-word, out-of-order tokens, alias prefix | `yt` on YouTube, `t3` and `tc` on T3 Code, `obnn` and `note obsidian` on Obsidian: New note |
| 3 | Keyword prefix, mid-word substring | `ob` on Mobile data |
| 2 | Fuzzy subsequence (2-char queries must start at a word start) | `ytube` |

Quality favours shorter titles and earlier hits; apps get a small kind bonus over shortcuts,
actions, commands and settings. The frecency boost can reorder items within a tier, never across
tiers. Ties break by kind, then alphabetically, so results are stable.

Keywords (`g`, `yt`, `ob`) rank at tier 3 on purpose. Typing `yt` still shows YouTube first;
the keyword action follows it. Once a space is typed, the parser turns `yt cats` into a keyword
row.

Hot path. `Searcher` owns reusable buffers. A keystroke allocates only the normalized query
strings (about 150 B/op measured). Top-K selection is a primitive `long` min-heap that packs
score and rank, followed by a K-element insertion sort, never a full sort. **Incremental
narrowing**: every tier implies "the compact query is a subsequence of the title, an alias or
the keyword, or each token starts a title word". That property survives extending the query,
so when the new query extends the previous one, only the previous candidates are rescanned.
Tests check that this gives exactly the same results as a full scan on randomized typing.

The retained candidate set is always the **full** set of items passing the filter, never the
top-K, so narrowing cannot lose an item that becomes the best match only for the longer query
(`InteractionRulesTest.incrementalNarrowingKeepsTheFullMatchSetNotTheTopK`).

**Learned top result** (`search.learn`, `QueryMemory`): `engine.open(item, query)` for a TEXT
query remembers normalized query -> item id (bounded LRU, 256 pairs, `learned.tsv`). The next
search for exactly that query gives the item a bonus above every tier, so it is rank 1 while it
still matches (`SearchResults.learnedFirst`); everything else keeps its order. Picking another
item for the query replaces the pair; "Clear history" forgets all, hiding an item forgets its
pairs, and an app that leaves the catalog (uninstalled, disabled) loses its own and its
shortcuts' pairs (`installIndex`, only against an earlier non-empty list). Cost: one hash lookup
per keystroke (JMH `LearnedBench`).

**Argument mode** (`search.freezeArgumentList`): a KEYWORD query searches only the keyword (the
list that was on screen just before the space); while the keyword stays the same, later
keystrokes skip the searcher entirely and only update the preview row (`SearchResults.listFrozen`).
The keyword search uses the same learned memory as the TEXT search for the bare word, so typing
the space never reorders the list.

**Fallbacks** (`search.fallbacks`): a TEXT query with no match fills `fallbackTitles`
("Ask agent: <q>"); `engine.openFallback(results, i)` runs that action with `{query}`. Inherited
default fallbacks whose action an override removed are dropped silently; explicit ones are validated.

**Auto-launch** (`search.autoLaunch`): `engine.autoLaunchItem(results)` is the rule: TEXT query
(no keyword, calculator, jump, recents), exactly one match in total, an app, at least
`autoLaunchMinChars` letters or digits. The activity applies it only when the query just grew,
at most once per search, and never for a `secret ...` command. After a successful auto-launch
further query edits are ignored (no search, no repaint) until Home resets on `onStop`, or, if
the launcher is still in front 400 ms later or resumes, the current query is searched once.

Design example (`02-search.html`, query `ob`), best first: Obsidian, Obsidian: New note,
Obsidian: Append to inbox, Mobile data, Audiobookshelf. This exact order is a unit test.

### Query parser

| Input | Result |
| --- | --- |
| blank | `EMPTY`: recent apps from frecency (most recent first) |
| `>` and filter | `COMMANDS`: commands only, empty filter lists all |
| `mode`, `mode <filter>` | `MODES` |
| `dash` | `DASHBOARD` |
| `=expr` | `CALC` (forced, no row when invalid) |
| `<keyword> <text>` | `KEYWORD`: special row running that action with `{query}=text` |
| math-looking text (`2*(3+4)`) | `CALC`: live result row plus normal results |
| anything else | `TEXT` |

Jump prefixes are config (`search.jumps`). A symbol prefix matches anywhere at the start; a word
prefix matches only as the whole word, or the word followed by a space (`modern` stays text).

Word jumps must be confirmed. When the query is exactly the word (`dash`, `mode`), the app calls
`engine.search(q, jumpScreens = false)`: the results stay a normal search (so `dash` still finds
"Dashlane" by prefix), `SearchResults.pendingJump` is set, and the UI shows a "Dashboard" or
"Modes" row as the best match. Enter, a tap on that row, or the `openDashboard`/`openModes`
builtins open the screen, which hides the keyboard. `mode <filter>` lists matching modes as rows,
and Enter switches to the selected one. `>` (Commands) still jumps at once, because its screen
keeps the filter field and the keyboard.

### Calculator

Recursive descent over `+ - * / ^ % !`, parentheses, unary signs, decimals, `1e3`, `_` digit
separators, implicit multiplication (`2pi`, `2(3)`, never `1 2`), `× ÷ − √ π **`, functions
`sqrt cbrt abs round(x[,n]) floor ceil sin cos tan asin acos atan(y[,x]) sinh cosh tanh exp ln
log(x[,base]) log2 log10 min max pow hypot`, constants `pi e tau phi`. `%` means modulo when an
operand follows (`10 % 3`), otherwise percent (`50%`, `200*15%`). Any error, division by zero or
non-finite result returns `null`; it never throws, and depth and length are bounded.
Results are formatted to 12 significant digits, so `0.1+0.2` gives `0.3`.

### Frecency

`score = Σ 2^(-(now - t_use) / halfLife)` kept incrementally as `(score, lastUsed)`. The default
half-life is 7 days (`search.frecencyHalfLifeDays`). The boost is
`min(500k, 120k * log2(1 + score))`. Storage is `frecency.tsv` (id, score, lastUsed, count),
pruned to 512 entries. Boosts are recomputed at most once a minute, or whenever usage changes.

## Configuration

Three layers, never throwing:

1. `ConfigLoader.BUILTIN`, compiled into the code (last resort).
2. `app/src/main/assets/default-config.json`, the bundled default: a neutral first run with no
   pins. Tests, the benchmark build type and the Baseline Profile build replace it with the
   example config in `fixtures/assets/` (through `TestHooks.defaultConfig` or a build-type
   asset), so they keep a Home with pins, gestures, modes and an HTTP action.
3. User override `config.json` in the app's external files dir
   (`/sdcard/Android/data/io.github.akonan.tachyon/files/config.json`, `adb push` it then run
   `> Reload config`). **Each top-level key in the override replaces that whole section** of
   the default. Missing keys keep the default.

Problems become `ConfigIssue(path, message, severity)` with JSONPath-like paths
(`$.gestures.swipeLeft`, or `default:$...` for the bundled file):

- JSON syntax error in the override: the whole override is ignored, and the error gives line and column.
- Wrong section type: that section falls back to the default.
- Bad entry (pin, action, mode): only that entry is dropped.
- Unknown keys: warning (typo detection). Keys starting with `//` or `_` are comments. `//` and
  `/* */` comments and trailing commas are also accepted.
- Cross-reference checks: unknown mode or action ids, reference cycles, duplicate keywords,
  keywords shadowed by jumps, credentials written inline in HTTP headers (warning).

### Secrets

Secrets are never stored in config or in the repo. Templates reference them by name:
`{secret:agent_token}`. `:app` provides a `SecretStore` backed by device-only storage. A missing
secret makes the action fail with `Secret "agent_token" is not set on this device`. It is never
silently sent empty.

Secrets may only appear in an `http` action's `url`, `headers` values and `body`.
`ConfigParser.plainTemplate` compiles every other action template (`openUrl`, intent `data` and
string extras, `copy`, `message`, `calculate` and the `url:`/`calc:`/scheme shorthands) and
rejects `{secret:...}` with `ConfigParser.SECRET_PLACEMENT` at that field's path, dropping the
action. `HttpRequest.urlFromSecret` tells the executor not to label status lines with the host;
it uses `HttpRequest.title` (the nearest custom action's title, or the selected row's) or
"Request". `ActionRunner` still drops exception messages for any action that renders a secret,
for actions built in code that bypass the parser.

### Templates

Placeholders: `{query}`, `{clipboard}`, `{selection}`, `{package}`, `{date}`, `{secret:NAME}`.
Filters: `:url`, `:json`, `:trim`, `:upper`, `:lower` (secret: `{secret:NAME:url}`). Only
`{identifier...}` is a placeholder. Every other brace is literal, so JSON bodies need no
escaping: `"{\"prompt\": \"{query:json}\"}"`. There is deliberately no `{{` escape, because it
would clash with nested JSON objects that end in `}}`.

### Action forms

An action is one of:

- `null` or `"none"`
- a shorthand string: `"app:<package or label>"`, `"url:<url>"`, `"obsidian://..."` (any
  `scheme://`), `"builtin:<command>"`, `"mode:<id>"`, `"action:<id>"`, `"settings:<panel>"`,
  `"calc:<expr>"`
- an array, which is a sequence
- an object with a `type`:

| type | fields |
| --- | --- |
| `launchApp` | `package`, `label`, `activity` (package first, then label match) |
| `launchShortcut` | `package` or `app` (label), `shortcutId` |
| `openUrl` | `url` (template), `package` (optional handler) |
| `intent` | `action`, `data` (template), `mimeType`, `package`, `class` or `component` (`pkg/.Cls`), `categories[]`, `flags[]` (names), `extras{}` (string templates, bool, int, double, string list, typed `{"long": n}`), `target` (`activity`, `broadcast` or `service`) |
| `calculate` | `expression` (template, default `{query}`). Copies the result. |
| `http` | `method` (GET, POST, PUT, PATCH or DELETE; default POST), `url`, `headers{}`, `body`, `contentType`, `timeoutMs` (500 to 120000), `showResponse`, `successMessage` |
| `settings` | `panel`: a `SettingsCatalog` id (`wifi`, `bluetooth`, `display`, `battery`, `dnd`, `home`, `developer`, ...) or a full intent action |
| `builtin` | `command` (see `BuiltinCommand`), `argument` |
| `switchMode` | `mode` |
| `sequence` | `actions[]`, `stopOnError` (default true; `Unsupported` steps are always skipped and reported) |
| `ref` | `id` of a custom action or command |
| `copy` | `text` (template) |
| `message` | `text` (template) |
| `none` | |

Builtins: `openSearch openCommands allApps openModes openDashboard goHome reloadConfig showConfigErrors
fullRefresh lockScreen expandNotifications expandQuickSettings recentApps appInfo uninstall
openActions pinToHome hideFromSearch selectNext selectPrevious runSelected clearHistory
reindexApps keyTester perfStats exportPerfLog refreshMode frontLight wifi bluetooth timer editConfig
updateLockScreen restoreBooxScreensaver` (`saveDashboardImage` is an alias of `updateLockScreen`).

Gestures: `swipeLeft swipeRight swipeUp swipeDown doubleTap longPress tapClock tapDate tapBattery`.
Keys: `volumeUp volumeDown volumeUpLong volumeDownLong smartKey smartKeyLong enter menu`.

### Full example

```jsonc
{
  "version": 1,
  "home": {
    "showDate": true, "showClock": true, "showBattery": true,
    "showStatusBar": false,            // status/notification bar hidden on Home
    "alignment": "left",               // left | center | right
    "bold": true,
    "dateFormat": "EEE d MMMM",        // java.time pattern
    "clock24h": true,
    "renderer": "window",              // window | layer | gpu (docs/performance.md); legacy softwareRendering true = layer
    "hint": "Swipe up or tap the bar to search",   // null hides it
    "pins": [
      { "label": "YouTube", "package": "com.google.android.youtube" },
      { "label": "T3 Code", "package": "com.t3tools.t3code" },
      { "label": "1Password", "package": "com.agilebits.onepassword" },
      { "label": "Moshi" },             // resolved by label at index time
      { "label": "Obsidian", "package": "md.obsidian" },
      { "label": "Tailscale", "package": "com.tailscale.ipn" },
      "Wispr Flow",                     // string = app by label
      { "label": "Ask agent", "action": "action:agent" }   // any action can be pinned
    ]
  },
  "search": {
    "autoShowKeyboard": true,
    "maxResults": 8,                   // 1..100
    "showRecents": true, "recentCount": 6,
    "includeShortcuts": true,
    "hidden": ["io.github.akonan.tachyon", "setting:print"],    // packages or item ids
    "jumps": { ">": "commands", "mode": "modes", "dash": "dashboard" },
    "frecencyHalfLifeDays": 7,
    "calculator": true
  },
  "gestures": {
    "swipeLeft":  { "type": "launchApp", "package": "com.t3tools.t3code", "label": "T3 Code" },
    "swipeRight": { "type": "launchApp", "package": "com.google.android.youtube", "label": "YouTube" },
    "swipeUp": "builtin:openSearch",
    "swipeDown": "builtin:expandNotifications",
    "doubleTap": "none",               // double-tap-to-lock off
    "longPress": "builtin:openCommands"
  },
  "keys": {
    "volumeUp": "builtin:selectPrevious", "volumeDown": "builtin:selectNext",
    "smartKey": "builtin:runSelected", "smartKeyLong": "builtin:openActions"
  },
  "defaultMode": "daily",
  "modes": [
    { "id": "daily", "name": "Daily" },                   // no pins: uses home.pins
    { "id": "evening", "name": "Evening reading",
      "summary": { "Refresh mode": "HD", "Front light": "Warm 30%" },   // Modes screen rows
      "settings": { "frontLight": "30", "wifi": "off" },  // applied on switch where allowed
      "pins": ["KOReader", "Kindle"],
      "gestures": { "swipeLeft": "app:KOReader" },        // overrides while active
      "onEnter": ["settings:display", { "type": "message", "text": "Reading mode" }] }
  ],
  "actions": [
    { "id": "calculator", "title": "Calculate", "keyword": "calc",
      "action": { "type": "calculate", "expression": "{query}" } },
    { "id": "agent", "title": "Ask agent", "keyword": "agent",
      "action": { "type": "http", "method": "POST", "url": "{secret:agent_url}",
                  "headers": { "Authorization": "Bearer {secret:agent_token}" },
                  "contentType": "application/json",
                  "body": "{\"prompt\": \"{query:json}\", \"source\": \"tachyon\"}",
                  "successMessage": "Sent to agent" } },
    { "id": "web-search", "title": "Web search", "keyword": "g",
      "action": "url:https://www.google.com/search?q={query:url}" },
    { "id": "obsidian-new", "title": "Obsidian new note", "keyword": "ob",
      "action": { "type": "openUrl", "url": "obsidian://new?content={query:url}" } },
    { "id": "share-clip", "title": "Share clipboard", "aliases": ["share"],
      "action": { "type": "intent", "action": "android.intent.action.SEND", "mimeType": "text/plain",
                  "extras": { "android.intent.extra.TEXT": "{clipboard}" } } },
    { "id": "obsidian-shortcut", "title": "Daily note", "hidden": true,
      "action": { "type": "launchShortcut", "app": "Obsidian", "shortcutId": "daily-note" } }
  ],
  "commands": [
    { "id": "wifi-panel", "title": "Wi-Fi", "aliases": ["internet"], "action": "settings:internet" },
    { "id": "reading-setup", "title": "Reading setup", "action": ["mode:evening", "settings:display"] }
  ],
  "builtinCommands": true,             // Full refresh, Lock screen, Reload config, ... under ">"
  "settings": true,                    // system settings rows in search
  "dashboard": {                       // static sample data for now
    "countdown": { "label": "days to the new year", "date": "2027-01-01" },
    "stats": [ { "label": "Todos done", "today": 7, "week": 31 } ],
    "remember": "[Your mantra or most important to-do]",
    "art": "waves",                    // none | rings | waves | dots
    "endpoint": null
  },
  "lockscreen": {                      // Boox sleep-screen dashboard; absent from the bundled config
    "enabled": false,                  // automatic triggers off until the owner opts in
    "onUnlock": true, "intervalMinutes": 15, "hours": { "from": "09:00", "to": "23:00" },
    "whileAsleep": "off", "layout": "lock", "mono": true, "art": null,
    "minBatteryPercent": 15, "bottomInset": 0, "settleMs": 1500, "stampRenderTime": false
  }
}
```

`lockscreen` replaces its section wholesale like the others; any error inside it also keeps
`enabled` false (the feature changes a phone setting). Defaults live in `LockscreenConfig`; the
bundled `default-config.json` does not carry the section, so the default config parse did not
grow (JMH `ConfigBench.loadDefaultConfig` 19.0 → 19.4 µs, noise).

Search item ids, used by `hidden` and stored in frecency: `app:<pkg>/<activity>` (with
`@<userSerial>` for other profiles), `sc:<pkg>/<shortcutId>`, `setting:<id>`, `cmd:<id>`,
`action:<id>`, `mode:<id>`.

## Adding an action type

1. **Model**: add a `data class` to `Action` in `core/.../action/Action.kt` with its `type` name.
   Override `usesQuery` if it renders `{query}`.
2. **Parse**: in `ConfigParser`, add the type and its allowed keys to `ACTION_KEYS`, and add a
   branch to `parseActionObject`. Use `Template.compile` for templated strings, and add a
   shorthand in `parseShorthand` if useful. Add any cross-references to `validateReferences`.
3. **Run**: add a branch to `ActionRunner.runInner`. Keep composition in core. If the action
   needs the device, add a method to `ActionExecutor` that takes fully rendered values (like
   `IntentRequest` and `HttpRequest`), implement it in `:app`, and add it to `FakeExecutor` in
   the tests.
4. **Test**: parse and validation cases in `ConfigTest`, execution in `LauncherEngineTest`.
5. **Document** it in the table above. The `when` expressions over the sealed class make the
   compiler point at every place that still needs a branch.

## Tests and performance

- `./gradlew :core:test` runs 197 JUnit 5 tests: normalizer, JSON, calculator, templates,
  config parsing and validation (including fuzzed overrides), query parser, ranking (design
  example, acronyms, diacritics, tiers, ties, boosts, top-K equal to a full sort, incremental
  narrowing equal to a full scan), frecency, and engine flows.
- `scripts/bench-core.sh` (`QUICK=1` for a shorter run, `INCLUDE=<regex>` to filter) runs JMH
  with the GC profiler and prints a table. Each row has a time budget, and the per-keystroke
  rows also have an allocation budget; the script exits non-zero when any budget is exceeded.
  Results land in `core/build/results/jmh/results.csv`.
- `scripts/test.sh`: the fast suite (core + app JVM tests, compile checks of every test APK).
- `scripts/perf.sh`: JVM tests, JMH, build, instrumented tests and Macrobenchmarks on the
  `palma-api36` emulator, then `perf/report.md` + `perf/history.csv` against `perf/budgets.json`.
  Details, budgets and the Baseline Profile procedure are in `docs/performance.md`.

## App (`:app`)

Plain `android.app.Activity`, no Application subclass, no libraries besides `:core` (minSdk 35).

| File | Role |
| --- | --- |
| `LauncherActivity.kt` | HOME activity: startup, state machine (Home / Search / Sheet), insets and IME, back, clock/battery, catalog refresh, UI builtins, config edits, `secret ...` command |
| `KeyRouter.kt` | All hardware keys: config bindings, long press, raw keycodes, unknown-key log for the Key tester |
| `ui/DashboardLayout.kt` | One dashboard layout in two variants: `APP` (06, in the view) and `LOCK` (07: 360 panel, 176 countdown, date-only header, 72-unit stat rows, unboxed Remember, footer); only metrics and flags differ. `renderBitmap` draws either off-screen, optionally `mono` (anti-aliased drawing in a layer composited through a threshold colour matrix: every pixel exactly #000000 or #FFFFFF) |
| `platform/LockScreen.kt` | Lock-screen publisher: `request` (main thread: flag check + post) → `tachyon-lock` thread (background priority): data + fingerprint, skip if unchanged, render, PNG encode, write `Pictures/tachyon-lockscreen.next.png` and rename over `tachyon-lockscreen.png` (MediaStore fallback under a new name), store state, point the sink. Sinks: Onyx (`onyx.action.SCREENSAVER`, type 16, on Onyx devices only), file only (emulator), test recorder (`TestHooks.lockSink`). Single flight, 30 s gap for automatic requests. Also `arm` (cadence alarm) and `restore` |
| `platform/LockScreenReceiver.kt` | Not exported; receives the cadence alarm (works in a cold process), publishes and arms the next tick |
| `platform/DeviceControls.kt` | Commands values and changes (Wi-Fi, Bluetooth, front light, refresh mode, timer) and mode settings |
| `platform/ConfigFileProvider.kt` | One-file content provider so "Edit config" can hand `config.json` to an editor app |
| `ui/Ui.kt` | Fonts (bundled TTFs) and every size/paint from the handoff: 1 mockup unit = `width/412` px (2 px on the Palma) |
| `ui/LauncherView.kt` | One custom View drawing every screen (Home, Search, Actions/Commands sheets, Modes cards, Dashboard) from shared row/bar/button primitives; gestures; the IME text editor (static caret) |
| `ui/ClockView.kt` | Date, clock, battery/Wi-Fi line; separate view so a minute tick repaints only that region |
| `ui/QueryInputConnection.kt` | `BaseInputConnection` over the query `Editable` |
| `platform/AndroidExecutor.kt` | `ActionExecutor`: launches without animation, shortcuts, URIs, intents, settings, HTTP on its own thread, clipboard |
| `platform/AppCatalog.kt`, `CatalogSnapshot.kt` | LauncherApps apps + shortcuts off main, labels cached by apk path, `filesDir/catalog.bin` snapshot, change callbacks |
| `platform/FileStorage.kt`, `SecretFile.kt` | Async atomic state files; device-only secrets in `noBackupFilesDir/secrets.tsv` |
| `platform/CommandReceiver.kt` | adb broadcasts (reload config, set/remove secret, publish lock screen), protected by `android.permission.DUMP` |
| `platform/TachyonAccessibilityService.kt` | Optional global actions (lock screen, shade, recents) |
| `Perf.kt` | Trace section names (`tachyon.*`, stable: benchmarks match on them) and the always-on ring buffers behind `> perf` and `dumpsys activity` |
| `platform/PerfLog.kt` | Persistent perf log: daily CSV in `files/perf/` (samples + system start records), `> Export perf log`, `dumpsys ... perflog` |

Startup: the io thread loads fonts, config, frecency and `catalog.bin` and builds the index
while the main thread sets up the window; `Future.get()` hands the engine over before the first
frame, so pins and search are ready immediately. After the first frame the live LauncherApps
list is queried and the index swapped (and Home repainted) only if it changed.

Rendering: `home.renderer` (default `window`). The manifest declares the activity
`hardwareAccelerated="false"`; for `layer` (root in a software layer, the previous default) and
`gpu` the activity sets `FLAG_HARDWARE_ACCELERATED` before its window is added. The renderer belongs
to the window's ViewRootImpl and is fixed when the window is added, and `recreate()` preserves the
window, so a reload that switches to or from `window` replaces the activity instead
(`switchRenderer`: in front, finish and start Home again without a transition; stopped, only
finish, and the next HOME creates the new instance). A reload between `layer` and `gpu` only
changes the root layer type. `dumpsys activity io.github.akonan.tachyon/.LauncherActivity` prints the
active renderer (`renderer config=.. hwWindow=.. vri=hw|sw layer=..`); `RendererSwitchTest` covers
both paths. Emulator A/B (cold start 143 / 258 /
518 ms for window / layer / gpu) and caveats are in `docs/performance.md`; it still needs the
same A/B on the Palma (`RenderModeBenchmark` with `PERF_TARGET=device`).

Repaints (`eink`): `LauncherView.invalidate()` diffs the state against what the last frame drew
(header, every row slot's rect and content, bar text/caret/placeholder, hint/status, pin
selection) and, in the software window, invalidates only the union (`eink.damage` "regions",
opt-in; "full", the default, is the whole-view path: regions cost ~7 ms per frame on the
emulator, see perf/report.md). Hardware windows ignore dirty rectangles, so there it is
always the whole view. A change of layout, mode or the black refresh frame is a full repaint.
Damage is measured as the canvas clip of each draw (`Perf.damagePx`, `tachyon.damagePartial`).
Frames: an `OnDrawListener` on the root marks every traversal (`Perf.traversals`); it becomes a
frame (`Perf.frames`, `tachyon.frame`) only when a launcher view's `onDraw` then runs in it, so
layout- or insets-only traversals with an empty dirty region are not counted. Other windows (IME,
system starting window) are not seen. While tracing, every `tachyon.draw` gets a
`tachyon.drawCause:<caller>` (the stack of the first `invalidate()` since the last draw) or
`tachyon.drawExternal` (a system traversal or the clock's damage) slice, so an extra repaint in a
benchmark trace names its source. `eink.coalesceMs` delays a frame while the previous one is
younger than the window; the newest state is drawn once when it ends, and not at all if another
traversal already drew it (state generation counter); a pending one is dropped on stop and
detach. `eink.launchTapGuardMs` ignores taps after anything that brings another activity to the
front: a result, pin, gesture, keyword action or fallback row.

Config at cold start: the io thread loads the override from an internal snapshot
(`filesDir/config-override.snapshot`, `OverrideSnapshot`), never from external storage, which
can be slow or unmounted right after boot. After the first frame the external `config.json` is
compared and, only if it differs, applied (one reload). Reload, the adb RELOAD_CONFIG broadcast
(also when the launcher is not running) and in-app edits refresh the snapshot. External storage
that is unmounted or unreadable (`OverrideSnapshot.External.UNKNOWN`) is never taken for "no
config.json": the snapshot and loaded config stay, the check retries every 5 s for a minute and
on the next start, and an explicit reload or in-app edit reports the error instead.

HOME intent while the launcher is resumed since its last stop, holds window focus, was not
brought to front (`FLAG_ACTIVITY_BROUGHT_TO_FRONT`) and Home is pristine
(`home.homeOpensSearch`) opens search with the keyboard; from another app (intent before
`onResume`) or with the shade, a dialog or a translucent activity over Home it is the normal
reset. The resumed flag cannot be cleared in `onPause`: the system pauses the activity right
before delivering a HOME `onNewIntent`, so window focus is the signal.

Onyx `EpdController` is reached only through `Epd` on an explicit command (Full refresh,
Refresh mode); never probed at startup, and the first failure disables it for the process.

Selection semantics: `selectPrevious` (volume up) moves the selection up the screen, toward
worse matches; `selectNext` (volume down) moves it down toward the bar. On Home, volume keys
select pins. A key bound to either is not consumed when the move has nothing to do (Home with
no visible pins, an empty list, a sheet without selection, the dashboard), and a real volume key
is not consumed while `AudioManager.isMusicActive` or the audio mode is not normal (a call): the
system changes the volume. The decision is made on the first DOWN of a press and its repeats and
UP follow it. The audio query (binder) runs only on that DOWN, and only when the move would
happen. A `volumeUpLong`/`volumeDownLong` binding keeps the key. `home.volumeKeys`
(`VolumeKeys`, parsed with the rest of `home`) changes the real-volume-key part: `auto` (default)
as above; `select` never asks for audio, so the keys pass only when nothing can move; `volume`
always passes them (D-pad keys still move). KeyRouter reads the parsed value from
`engine.config.home` on that first DOWN only; `KeyRouter.passesToSystem` is a pure function
covered by `KeyPressTest`.

adb (emulator or a device you choose; never automatic):

```
adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.RELOAD_CONFIG
adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.SET_SECRET --es name agent_url --es value https://...
adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.PUBLISH_LOCKSCREEN [--ez force false]
```

### Lock-screen dashboard (Boox sleep screen)

Boox's sleep screen is Onyx's doze dream, not Android's keyguard wallpaper, so the launcher
writes a stable PNG in `Pictures/` and, on Onyx devices, broadcasts `onyx.action.SCREENSAVER`
(`type` 16, `file`, `show_result_hint` false); Boox decodes that file at every sleep, so later
updates only overwrite it . Triggers, all after the
first frame and none of them on the HOME or keystroke path:

- **After unlock** (`lockscreen.onUnlock`): `ACTION_USER_PRESENT` and process start set a pending
  flag; `SCREEN_ON` sets a second one (fallback for a keyguard that sends no `USER_PRESENT`).
  `onResume` checks the booleans and, when in front, posts one runnable `settleMs` later; that
  runnable (never the resume frame) asks `KeyguardManager` for the `SCREEN_ON` case (still
  locked: the flag waits for the next resume) and publishes if there was no input for 1 s and
  the state is Home (else it re-posts, up to ten times). Leaving the launcher with a publish
  pending runs it 3 s later; returning first cancels that and the idle-aware runnable decides.
  A refused `UNLOCK` request (a publish running, or inside the 30 s gap) stays pending and is
  tried once more after the gap.
- **Awake cadence** (`intervalMinutes`, `hours`): one non-wakeup `AlarmManager.setWindow(RTC,
  next tick, 60 s)` to `LockScreenReceiver`, armed on the lock thread after the first frame, on
  config reload, after each tick and on time/zone changes; cancelled when off. The main thread only
  posts to `AppGraph.io` (`tachyon.lockArm`), so the class, its thread and the binder call start off
  it. The minute tick catches up only when a tick is overdue by more than 90 s (the alarm's 60 s
  window plus margin: the alarm was dropped by Boox's power manager), so `TICK` and `CATCH_UP`
  stay distinguishable (the state file and the `TachyonLock` log line name the trigger). Scheduled
  publishes skip outside the hours and below `minBatteryPercent`; such a declined request does
  not take the 30 s gap, so the unlock that follows it still publishes (elapsed-realtime clock,
  so deep sleep counts).
- **Manual**: `> Update lock screen` (forced, reports size and ms), `> Restore Boox screensaver`,
  and the adb `PUBLISH_LOCKSCREEN` broadcast (cold process: config from the startup snapshot; the
  request is made on the main thread like the launcher's own). A forced request queued behind a
  running one is replaced by a newer one; the replaced one finishes as "superseded".
- **Restore** points the sleep screen at Boox's default image and stores a "restored" marker:
  automatic publishes keep the file current but never re-point until `> Update lock screen` (or
  the adb publish), or until `lockscreen.enabled` is turned off and on again.

With the feature off nothing of it is loaded; `Perf.lockTouchedBeforeFirstDraw` and the
`tachyon.lockEarlyInit` trace section (budget: count 0 in every startup) prove the class is never
initialised before the first frame. Updating while asleep (WI-9) and a last check before
sleep (WI-7) are not built; they need the phone experiments first.

`scripts/smoke-emulator.sh` installs on an emulator only (refuses other serials), makes it HOME
and prints cold start / HOME resume `am start -W` medians and heap.

### Screens (design 03-06)

| Screen | Reached by | Layout (`LauncherView.Mode`) | Notes |
| --- | --- | --- | --- |
| Search | typing, swipe up, bar | `LIST` | calculator row, keyword preview ("Ask agent: <text>"), config-problem row |
| Actions | Actions button, hold a result or a pin, smart key long / Enter long | `SCREEN` sheet | Open (default, bottom), app shortcuts, Pin/Unpin, Hide/Show, App info, Uninstall (top); filter field |
| Commands | `>` | `SCREEN` | `>` prompt in the field; device rows show values; empty filter keeps catalog order |
| Pickers | Front light, Refresh mode, Timer rows | `SCREEN` sheet | pick sets and returns to Commands |
| Modes | `mode` | `MODES` | cards from config (config order top to bottom), active inverted; tap/Enter switches; Edit modes opens config |
| Dashboard | `dash` | `DASH` | static sample data from `dashboard`; Edit dashboard: art None/Rings/Waves/Dots, update lock screen, edit config |
| Key tester | `> keys` | `SCREEN` sheet | every key logged (name, code, scan); also lists unbound keys pressed earlier |

Sheets and jump screens: Back (button or system) returns to the search they came from, or Home.
Modes and Dashboard hide the keyboard (full-screen layouts).

### In-app config edits

Pin/Unpin, Hide/Show and dashboard art write the user override `config.json` (external files
dir) via `core.config.ConfigEditor`: the effective section (`home`, the active mode's entry in
`modes`, `search` or `dashboard`) is copied into the override and changed there, other override
sections and key order are kept, output is deterministic 2-space JSON with short objects on one
line, the write is atomic (temp + rename) on the io thread, and the config is reloaded once. A
`config.json` with a syntax error is never overwritten. "Edit config" creates `config.json` from
the effective config when missing and opens it through `ConfigFileProvider`
(`content://io.github.akonan.tachyon.config/config.json`, ACTION_EDIT then VIEW); without an editor
app it shows the path and the adb pull/push commands.

### Keys

`keys` binds `volumeUp`, `volumeDown`, `volumeUpLong`, `volumeDownLong`, `enter`, `menu`,
`smartKey`, `smartKeyLong`, plus raw keycodes `"code:<n>"` and `"smartKeyCodes": [<n>]` (keycodes
treated as the smart key). Enter / D-pad center / smart key run the selection on release and
open Actions on a 500 ms hold. D-pad up/down follow the volume keys. Volume keys bound to a
selection move fall through to the system volume when there is nothing to move or audio is
playing; `home.volumeKeys` (`auto` | `select` | `volume`) changes that (see Selection semantics). Unbound keys are logged for
`> keys`, which is how to find the Palma smart key's code.

### Device commands and mode settings

What a normal app may do on Android 15 (see `DeviceControls`): Wi-Fi and Bluetooth are read but
can only be changed in Settings (the panel opens; the reason is said once per process); front
light needs "Modify system settings"; refresh mode only through the Onyx SDK (absent on stock
images, so it reports that it is set in Boox E-Ink Center); notifications need Do Not Disturb
access; Timer uses `AlarmClock.ACTION_SET_TIMER`. Mode `settings` (`wifi`, `bluetooth`,
`frontLight`, `refresh`, `notifications`) are applied with the same rules on switch; skipped
ones are named once.

### Instrumented tests

`app/src/androidTest` (AndroidJUnitRunner, no Robolectric/Espresso) drives the real activity:
pins, swipe bindings, typing -> best match, volume keys, Enter, back, calculator, keyword
preview, jumps, Actions pin/unpin persistence (incl. restart), bad config row, key tester, mode
switch, frames per interaction (including a lock-screen publish: 0 frames), lock render
(`LockRenderTest`: size, pure black/white, rule/rows/footer ink), publisher (`LockPublishTest`:
atomic write, decode, skip unchanged, sink only when needed, MediaStore fallback, 30 s gap,
schedule skips, a declined tick not swallowing the next unlock, restore holding until a manual
publish, a superseded queued forced request finished) and triggers (`LockTriggerTest`: one
publish after unlock without a repaint, a real sleep/wake/`wm dismiss-keyguard` publishing once,
the `SCREEN_ON` fallback, deferred while typing, the leave-then-3 s path and its cancellation on a
quick return, cadence arming with a fake clock, receiver tick, command row). `INSTRUMENTED=1
scripts/test.sh` also publishes through adb from a killed process and checks the file. App
launches are recorded by `RecordingExecutor` (installed via `TestHooks`) instead of
leaving the launcher. The user's `config.json` is backed up and restored around each test.

```
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-XXXX install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-XXXX install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-XXXX shell am instrument -w io.github.akonan.tachyon.test/androidx.test.runner.AndroidJUnitRunner
```
