package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.ActionRunner
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.action.RunContext
import io.github.akonan.tachyon.core.action.RunnerHost
import io.github.akonan.tachyon.core.calc.Calculator
import io.github.akonan.tachyon.core.catalog.AppResolver
import io.github.akonan.tachyon.core.catalog.CatalogBuilder
import io.github.akonan.tachyon.core.config.ConfigIssue
import io.github.akonan.tachyon.core.config.ConfigLoadResult
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.LauncherConfig
import io.github.akonan.tachyon.core.config.ModeConfig
import io.github.akonan.tachyon.core.frecency.FrecencyStore
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.Clock
import io.github.akonan.tachyon.core.platform.SecretStore
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import io.github.akonan.tachyon.core.platform.Storage
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.ParsedQuery
import io.github.akonan.tachyon.core.search.QueryMemory
import io.github.akonan.tachyon.core.search.QueryParser
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.core.search.SearchIndex
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.Searcher
import io.github.akonan.tachyon.core.search.SpecialResult
import io.github.akonan.tachyon.core.text.TextNormalizer

/** A resolved Home pin. [resolved] is false when the app is not installed (row still shown, dimmed). */
data class HomePin(val label: String, val action: Action, val resolved: Boolean, val packageName: String?)

/**
 * The facade the Android app uses. Owns config, catalog/index, searcher, frecency and the
 * action runner. Call from one thread (the main thread); [prepareIndex] may be built on a
 * background thread and swapped in with [installIndex].
 *
 * Typical app flow:
 * ```
 * val engine = LauncherEngine(storage, Clock.SYSTEM, secrets, executor)
 * engine.loadConfig(assetText, overrideTextOrNull)       // never throws
 * engine.loadState()                                     // frecency + active mode
 * engine.setCatalog(apps, shortcuts)                     // or prepareIndex()+installIndex()
 * val results = engine.search("ob")                      // per keystroke
 * engine.open(results[0], results.query)                 // tap / smart key
 * ```
 */
class LauncherEngine(
    private val storage: Storage,
    private val clock: Clock,
    private val secrets: SecretStore,
    private val executor: ActionExecutor,
) : RunnerHost {

    var config: LauncherConfig = ConfigLoader.BUILTIN
        private set
    /**
     * [config] for other threads (the lock-screen receivers on `tachyon-lock`): written together
     * with it, read with a barrier. The main thread keeps reading the plain [config].
     */
    @Volatile var sharedConfig: LauncherConfig = ConfigLoader.BUILTIN
        private set
    var configIssues: List<ConfigIssue> = emptyList()
        private set
    var lastLoad: ConfigLoadResult? = null
        private set

    var apps: List<AppEntry> = emptyList()
        private set
    var shortcuts: List<ShortcutEntry> = emptyList()
        private set
    private var resolver = AppResolver(emptyList())

    private var indexField: SearchIndex = SearchIndex(emptyList())
    /** True when config or apps changed without an index build ([setAppsDeferred], `buildIndex = false`). */
    var indexStale = false
        private set

    /** The search index; built synchronously here if a deferred build has not landed yet. */
    val index: SearchIndex get() { ensureIndex(); return indexField }
    private val searcher = Searcher(indexField)
    private var parser = QueryParser(config.search.jumps, emptySet(), config.search.calculator)
    private var keywordItems: Map<String, SearchItem> = emptyMap()

    val frecency = FrecencyStore()
    /** Learned query -> item pairs (`search.learn`): the item picked for a query is pinned first. */
    val learned = QueryMemory()
    private var boostsVersion = -1
    private var boostsTime = 0L

    var activeModeId: String? = null
        private set

    private val runner = ActionRunner(executor, secrets, this)

    /** Listener for mode/config changes so the UI can repaint Home once. */
    var onChanged: (() -> Unit)? = null

    // ------------------------------------------------------------------ config

    /**
     * Load and apply config. [buildIndex] false skips the index build (cold start: Home needs
     * only the resolver for pins; the index is built off the critical path, or on first search).
     */
    fun loadConfig(defaultJson: String?, overrideJson: String?, buildIndex: Boolean = true): ConfigLoadResult {
        val r = ConfigLoader.load(defaultJson, overrideJson)
        applyConfig(r, buildIndex)
        return r
    }

    fun applyConfig(r: ConfigLoadResult, buildIndex: Boolean = true) {
        lastLoad = r
        config = r.config
        sharedConfig = r.config
        configIssues = r.issues
        frecency.setHalfLife((config.search.frecencyHalfLifeDays * 86_400_000.0).toLong().coerceAtLeast(60_000))
        if (activeModeId == null || config.mode(activeModeId) == null) activeModeId = config.defaultMode
        // Rebuild catalog with the current app list so config actions/hidden apps take effect.
        if (buildIndex) installIndex(prepareIndex(apps, shortcuts), apps, shortcuts) else indexStale = true
    }

    // ------------------------------------------------------------------ catalog

    /** Build an index (pure; safe on a background thread). */
    fun prepareIndex(apps: List<AppEntry>, shortcuts: List<ShortcutEntry>): SearchIndex =
        prepareIndex(config, apps, shortcuts)

    /** Build an index for an explicit [config] snapshot (background thread: no engine state read). */
    fun prepareIndex(config: LauncherConfig, apps: List<AppEntry>, shortcuts: List<ShortcutEntry>): SearchIndex =
        SearchIndex(CatalogBuilder.build(config, apps, shortcuts))

    /** Swap in a prepared index (main thread). */
    fun installIndex(newIndex: SearchIndex, apps: List<AppEntry>, shortcuts: List<ShortcutEntry>) {
        forgetRemovedApps(this.apps, apps)
        this.apps = apps
        this.shortcuts = shortcuts
        resolver = AppResolver(apps)
        indexField = newIndex
        indexStale = false
        searcher.index = newIndex
        val kw = HashMap<String, SearchItem>()
        // First definition wins; include hidden custom actions so keywords still work.
        for (c in config.actions + config.commands) {
            val k = c.keyword ?: continue
            if (kw.containsKey(k)) continue
            val id = (if (config.actions.contains(c)) "action:" else "cmd:") + c.id
            val i = newIndex.indexOf(id)
            kw[k] = if (i >= 0) newIndex[i] else SearchItem(id, if (id.startsWith("action")) ItemKind.ACTION else ItemKind.COMMAND, c.title, c.action, c.subtitle, c.aliases, c.keyword)
        }
        keywordItems = kw
        parser = QueryParser(config.search.jumps, kw.keys, config.search.calculator)
        boostsVersion = -1
    }

    /**
     * Learned pairs for apps that left the catalog (uninstalled, disabled) are forgotten, with
     * their shortcuts. Only when an earlier non-empty list exists, so an empty or partial first
     * catalog never wipes the memory.
     */
    private fun forgetRemovedApps(old: List<AppEntry>, new: List<AppEntry>) {
        if (old.isEmpty() || new.isEmpty() || old === new || learned.size == 0) return
        val now = HashSet<String>(new.size * 2)
        for (a in new) now += a.packageName
        for (a in old) {
            if (a.packageName in now) continue
            learned.forgetWhere { it.startsWith("app:${a.packageName}/") || it.startsWith("sc:${a.packageName}/") }
        }
    }

    fun setCatalog(apps: List<AppEntry>, shortcuts: List<ShortcutEntry>) =
        installIndex(prepareIndex(apps, shortcuts), apps, shortcuts)

    /** Set the app list for pins/launches now; the index is built later ([ensureIndex] / [installIndex]). */
    fun setAppsDeferred(apps: List<AppEntry>, shortcuts: List<ShortcutEntry>) {
        this.apps = apps
        this.shortcuts = shortcuts
        resolver = AppResolver(apps)
        indexStale = true
    }

    /** Build the index now if a deferred build is pending (fallback when a search comes first). */
    fun ensureIndex() {
        if (indexStale) installIndex(prepareIndex(apps, shortcuts), apps, shortcuts)
    }

    private fun refreshBoosts() {
        val now = clock.nowMillis()
        // Decay changes slowly; recompute at most once a minute unless frecency changed.
        if (boostsVersion == frecency.version && now - boostsTime < 60_000) return
        indexField.applyBoosts { id -> FrecencyStore.boostFor(frecency.score(id, now)) }
        boostsVersion = frecency.version
        boostsTime = now
    }

    // ------------------------------------------------------------------ search

    fun parse(query: String): ParsedQuery = parser.parse(query)

    /**
     * Search for a raw query. Reuse [into] across keystrokes to avoid allocation.
     * Result order: best first; [SearchResults.special] (calculator/keyword) precedes items.
     */
    fun search(query: String, into: SearchResults = SearchResults(config.search.maxResults), jumpScreens: Boolean = true): SearchResults {
        ensureIndex()
        refreshBoosts()
        val parsed = parser.parse(query)
        // Word jumps ("mode", "dash") before the user confirmed them: stay in search (the word
        // may be the start of an app name, e.g. "Dashlane") and offer the screen as a row.
        if (!jumpScreens && (parsed.type == ParsedQuery.Type.DASHBOARD || parsed.type == ParsedQuery.Type.MODES)) {
            val target = if (parsed.type == ParsedQuery.Type.DASHBOARD) Screen.DASHBOARD else Screen.MODES
            if (parsed.type == ParsedQuery.Type.MODES && parsed.text.isNotEmpty()) {
                // "mode ev": the matching modes as plain rows (Enter switches), keyboard stays up.
                into.reset()
                into.query = parsed
                searcher.search(parsed.text, parsed.kindMask, maxOf(config.search.maxResults, 16), into)
            } else {
                searchParsed(parser.parse(query, jumpsEnabled = false), into)
            }
            into.screen = Screen.SEARCH
            if (parsed.text.isEmpty()) into.pendingJump = target
            return into
        }
        return searchParsed(parsed, into)
    }

    private fun searchParsed(pq: ParsedQuery, into: SearchResults): SearchResults {
        val cfg = config.search
        if (pq.type == ParsedQuery.Type.KEYWORD && cfg.freezeArgumentList) {
            val prev = into.query
            val item = keywordItems[pq.keyword]
            if (item != null && prev.type == ParsedQuery.Type.KEYWORD && prev.keyword == pq.keyword &&
                into.screen == Screen.SEARCH && frozenIndexVersion == indexField.version
            ) {
                // Only the argument changed: same list, new preview row.
                into.query = pq
                into.special = SpecialResult.Keyword(item, pq.argument ?: "")
                into.listFrozen = true
                return into
            }
        }
        into.reset()
        into.query = pq
        val limit = cfg.maxResults
        when (pq.type) {
            ParsedQuery.Type.EMPTY -> {
                into.screen = Screen.SEARCH
                if (config.search.showRecents) fillRecents(into)
            }
            ParsedQuery.Type.DASHBOARD -> into.screen = Screen.DASHBOARD
            ParsedQuery.Type.COMMANDS -> {
                into.screen = Screen.COMMANDS
                searcher.search(pq.text, pq.kindMask, maxOf(limit, 32), into)
            }
            ParsedQuery.Type.MODES -> {
                into.screen = Screen.MODES
                searcher.search(pq.text, pq.kindMask, maxOf(limit, 16), into)
            }
            ParsedQuery.Type.KEYWORD -> {
                val item = keywordItems[pq.keyword]
                if (item != null) into.special = SpecialResult.Keyword(item, pq.argument ?: "")
                // freezeArgumentList: the list is what the keyword alone matched (what was on the
                // screen just before the space) and stays so while the argument is typed.
                // Same learned memory as the TEXT search for the bare keyword, so typing the space
                // never reorders the list (one extra full-list e-ink update otherwise).
                searcher.search(if (cfg.freezeArgumentList) pq.keyword ?: pq.text else pq.text, pq.kindMask, limit, into,
                    if (cfg.learn && cfg.freezeArgumentList) learned else null)
                frozenIndexVersion = indexField.version
            }
            ParsedQuery.Type.CALC -> {
                val expr = pq.expression ?: ""
                val v = Calculator.evaluate(expr)
                if (v != null) into.special = SpecialResult.Calculation(expr, v, Calculator.format(v))
                searcher.search(pq.text, pq.kindMask, limit, into)
            }
            ParsedQuery.Type.TEXT -> {
                searcher.search(pq.text, pq.kindMask, limit, into, if (cfg.learn) learned else null)
                if (into.count == 0) fillFallbacks(pq.text, into)
            }
        }
        return into
    }

    private var frozenIndexVersion = -1

    /** "Ask agent: <query>", "Web search: <query>" when nothing matched (`search.fallbacks`). */
    private fun fillFallbacks(text: String, into: SearchResults) {
        var n = 0
        for (f in config.search.fallbacks) {
            if (n >= SearchResults.MAX_FALLBACKS) break
            val title = f.title ?: (f.action as? Action.Ref)?.let { config.customAction(it.id)?.title } ?: continue
            into.fallbackTitles[n++] = "$title: $text"
        }
        into.fallbackCount = n
    }

    /** The action behind fallback row [i] of [results] (null when out of range). */
    fun fallbackAction(results: SearchResults, i: Int): Action? {
        if (i !in 0 until results.fallbackCount) return null
        var n = 0
        for (f in config.search.fallbacks) {
            val ok = f.title != null || (f.action as? Action.Ref)?.let { config.customAction(it.id) } != null
            if (!ok) continue
            if (n == i) return f.action
            n++
        }
        return null
    }

    /** Run fallback row [i] of [results] with {query} = the typed text. */
    fun openFallback(results: SearchResults, i: Int): ActionResult? {
        val a = fallbackAction(results, i) ?: return null
        val r = runner.run(a, RunContext(results.query.text, null))
        if (r !is ActionResult.Error && a is Action.Ref) record("action:" + a.id)
        return r
    }

    /**
     * The app to launch at once for [results] (`search.autoLaunch`), or null: a plain-text query
     * of at least `autoLaunchMinChars` letters/digits whose only match is one app. Never for
     * keywords, calculator, jumps, recents, the all-apps list, typo near misses or anything that
     * is not an app.
     */
    fun autoLaunchItem(results: SearchResults): SearchItem? {
        val cfg = config.search
        if (!cfg.autoLaunch) return null
        val q = results.query
        if (q.type != ParsedQuery.Type.TEXT || results.screen != Screen.SEARCH) return null
        if (results.special != null || results.pendingJump != null || results.isRecents || results.isAllApps) return null
        if (results.typo || results.count != 1 || results.totalMatches != 1) return null
        val item = results[0]
        if (item.kind != ItemKind.APP) return null
        var chars = 0
        for (c in q.text) if (c.isLetterOrDigit()) chars++
        return if (chars >= cfg.autoLaunchMinChars) item else null
    }

    private fun fillRecents(into: SearchResults) {
        val n = config.search.recentCount
        into.ensureCapacity(n)
        var c = 0
        for (id in frecency.recent(n * 3)) {
            if (c >= n) break
            val idx = indexField
            val i = idx.indexOf(id)
            if (i < 0 || idx[i].kind != ItemKind.APP) continue
            into.items[c] = idx[i]
            into.scores[c] = 0
            c++
        }
        into.count = c
        into.totalMatches = c
        into.isRecents = true
    }

    /**
     * Every app in the index A-Z (`builtin:allApps`): hidden apps are never indexed, shortcuts and
     * actions are left out. The list has no query: no frecency order, learning, typo or auto-launch.
     * Typing afterwards is a normal [search]. Not on the keystroke path; the sorted list is built
     * on first use and kept until the index changes.
     */
    fun allApps(into: SearchResults): SearchResults {
        ensureIndex()
        val idx = indexField
        val sorted = allAppsSorted?.takeIf { allAppsVersion == idx.version } ?: sortApps(idx).also {
            allAppsSorted = it
            allAppsVersion = idx.version
        }
        into.reset()
        into.query = ParsedQuery.EMPTY
        into.screen = Screen.SEARCH
        val n = sorted.size
        into.ensureCapacity(n)
        System.arraycopy(sorted, 0, into.items, 0, n)
        java.util.Arrays.fill(into.scores, 0, n, 0)
        into.count = n
        into.totalMatches = n
        into.isAllApps = true
        return into
    }

    private var allAppsSorted: Array<SearchItem>? = null
    private var allAppsVersion = -1

    /** Apps by label in the device locale's collation (case and accents second), then id. */
    private fun sortApps(idx: SearchIndex): Array<SearchItem> {
        val collator = java.text.Collator.getInstance().apply { strength = java.text.Collator.TERTIARY }
        val apps = ArrayList<SearchItem>()
        for (i in 0 until idx.size) if (idx[i].kind == ItemKind.APP) apps += idx[i]
        val keys = HashMap<SearchItem, java.text.CollationKey>(apps.size * 2)
        for (a in apps) keys[a] = collator.getCollationKey(a.title)
        apps.sortWith { a, b -> keys[a]!!.compareTo(keys[b]!!).takeIf { it != 0 } ?: a.id.compareTo(b.id) }
        return apps.toTypedArray()
    }

    /** Searcher stats for tests/benchmarks. */
    val lastSearchWasIncremental get() = searcher.lastWasIncremental

    // ------------------------------------------------------------------ running

    /** Open a search row: run its default action, recording frecency on success. */
    fun open(item: SearchItem, query: ParsedQuery? = null): ActionResult {
        val arg = if (query?.type == ParsedQuery.Type.KEYWORD) query.argument ?: "" else query?.text ?: ""
        val r = runner.run(item.action, RunContext(arg, SelectionInfo(item.id, item.title, item.packageName)))
        if (r !is ActionResult.Error) {
            record(item.id)
            if (query != null && config.search.learn && query.type == ParsedQuery.Type.TEXT && query.text.isNotEmpty()) {
                learned.learn(TextNormalizer.normalize(query.text), item.id)
            }
        }
        return r
    }

    /** Run the special row (calculator copy / keyword action). */
    fun openSpecial(special: SpecialResult): ActionResult = when (special) {
        is SpecialResult.Calculation -> runner.run(Action.Calculate(io.github.akonan.tachyon.core.template.Template.constant(special.expression)))
        is SpecialResult.Keyword -> {
            val r = runner.run(special.item.action, RunContext(special.argument, SelectionInfo(special.item.id, special.item.title, null)))
            if (r !is ActionResult.Error) record(special.item.id)
            r
        }
    }

    /** Run the best row of [results]: special first, then item 0. */
    fun openBest(results: SearchResults): ActionResult? {
        results.special?.let { return openSpecial(it) }
        if (results.count == 0) return null
        return open(results[0], results.query)
    }

    /** Run an arbitrary action (gesture/key/pin). App launches also count for frecency. */
    fun run(action: Action, query: String = "", selection: SelectionInfo? = null): ActionResult {
        val r = runner.run(action, RunContext(query, selection))
        if (r !is ActionResult.Error && action is Action.LaunchApp) {
            resolver.resolve(action.packageName, action.label, action.activity)?.let { record(CatalogBuilder.appId(it)) }
        }
        return r
    }

    fun record(itemId: String) {
        frecency.record(itemId, clock.nowMillis())
    }

    // ------------------------------------------------------------------ home, gestures, keys, modes

    val activeMode: ModeConfig? get() = config.mode(activeModeId)

    fun homePins(): List<HomePin> {
        val pins = activeMode?.pins ?: config.home.pins
        return pins.map { p ->
            val a = p.action
            if (a is Action.LaunchApp) {
                val app = resolver.resolve(a.packageName, a.label, a.activity)
                HomePin(p.label ?: app?.label ?: a.label ?: a.packageName ?: "?", a, app != null, app?.packageName ?: a.packageName)
            } else HomePin(p.label ?: a.type, a, true, null)
        }
    }

    fun gestureAction(g: Gesture): Action? = activeMode?.gestures?.get(g) ?: config.gestures[g]
    fun keyAction(k: HardwareKey): Action? = config.keys[k]

    /** Action bound to a raw Android keycode (`keys."code:287"`), or null. */
    fun keyCodeAction(code: Int): Action? = config.keyCodes[code]

    /** True when [code] is configured as the smart key (`keys.smartKeyCodes`). */
    fun isSmartKeyCode(code: Int): Boolean = code in config.smartKeyCodes

    override fun switchMode(id: String): ActionResult {
        val mode = config.mode(id) ?: return ActionResult.Error("Unknown mode \"$id\"")
        activeModeId = id
        saveState()
        val messages = ArrayList<String>()
        messages.add("Mode: ${mode.name}")
        if (mode.settings.isNotEmpty()) {
            // Never fails the switch: what cannot be applied is reported in the same message.
            when (val s = try { executor.applyModeSettings(mode.name, mode.settings) } catch (e: Exception) { ActionResult.Error("settings failed") }) {
                is ActionResult.Ok -> s.message?.let(messages::add)
                is ActionResult.Unsupported -> messages.add(s.message)
                is ActionResult.Error -> messages.add(s.message)
            }
        }
        val r = mode.onEnter?.let { runner.run(it) } ?: ActionResult.Ok()
        onChanged?.invoke()
        return when (r) {
            is ActionResult.Ok -> ActionResult.Ok((messages + listOfNotNull(r.message)).joinToString(" · "))
            else -> r
        }
    }

    // ------------------------------------------------------------------ RunnerHost

    override fun resolver(): AppResolver = resolver
    override fun customAction(id: String): Action? = config.customAction(id)?.action
    override fun customActionTitle(id: String): String? = config.customAction(id)?.title

    override fun coreBuiltin(command: BuiltinCommand, argument: String?): ActionResult? = when (command) {
        BuiltinCommand.CLEAR_HISTORY -> { frecency.clear(); learned.clear(); saveState(); ActionResult.Ok("History cleared") }
        BuiltinCommand.SHOW_CONFIG_ERRORS ->
            if (configIssues.isEmpty()) ActionResult.Ok("Config OK")
            else executor.showMessage(configIssues.joinToString("\n"))
        else -> null
    }

    // ------------------------------------------------------------------ persistence

    fun loadState() {
        frecency.load(storage.read(FRECENCY_FILE))
        learned.load(storage.read(LEARNED_FILE))
        savedLearnedVersion = learned.version
        val stored = storage.read(MODE_FILE)?.trim()
        stored?.takeIf { it.isNotEmpty() && config.mode(it) != null }?.let { activeModeId = it }
        savedFrecencyVersion = frecency.version
        savedModeId = activeModeId
        modeSaved = stored == (activeModeId ?: "")
        boostsVersion = -1
    }

    private var savedFrecencyVersion = Int.MIN_VALUE
    private var savedLearnedVersion = Int.MIN_VALUE
    private var savedModeId: String? = null
    private var modeSaved = false

    /** Persist frecency and the active mode, each only when it changed since the last save/load. */
    fun saveState() {
        if (frecency.version != savedFrecencyVersion) {
            storage.write(FRECENCY_FILE, frecency.serialize())
            savedFrecencyVersion = frecency.version
        }
        if (learned.version != savedLearnedVersion) {
            storage.write(LEARNED_FILE, learned.serialize())
            savedLearnedVersion = learned.version
        }
        if (!modeSaved || savedModeId != activeModeId) {
            storage.write(MODE_FILE, activeModeId ?: "")
            savedModeId = activeModeId
            modeSaved = true
        }
    }

    companion object {
        const val FRECENCY_FILE = "frecency.tsv"
        const val MODE_FILE = "mode.txt"
        const val LEARNED_FILE = "learned.tsv"
    }
}
