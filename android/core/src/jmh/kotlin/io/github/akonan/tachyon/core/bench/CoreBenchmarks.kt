package io.github.akonan.tachyon.core.bench

import io.github.akonan.tachyon.core.LauncherEngine
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.calc.Calculator
import io.github.akonan.tachyon.core.catalog.CatalogBuilder
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.LauncherConfig
import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.Clock
import io.github.akonan.tachyon.core.platform.HttpRequest
import io.github.akonan.tachyon.core.platform.IntentRequest
import io.github.akonan.tachyon.core.platform.SecretStore
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import io.github.akonan.tachyon.core.platform.Storage
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.SearchIndex
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.Searcher
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import org.openjdk.jmh.annotations.Benchmark
import org.openjdk.jmh.annotations.Level
import org.openjdk.jmh.annotations.OperationsPerInvocation
import org.openjdk.jmh.annotations.Param
import org.openjdk.jmh.annotations.Scope
import org.openjdk.jmh.annotations.Setup
import org.openjdk.jmh.annotations.State
import org.openjdk.jmh.infra.Blackhole

/** Realistic data: 300 apps + 1000 shortcuts + settings/commands/config actions (~1.4k items). */
@State(Scope.Benchmark)
open class CatalogState {
    lateinit var defaultConfigJson: String
    lateinit var config: LauncherConfig
    lateinit var apps: List<AppEntry>
    lateinit var shortcuts: List<ShortcutEntry>
    lateinit var items: List<SearchItem>
    lateinit var index: SearchIndex

    @Setup(Level.Trial)
    fun setup() {
        defaultConfigJson = CatalogState::class.java.getResource("/default-config.json")!!.readText()
        config = ConfigLoader.load(defaultConfigJson, null).config
        apps = SyntheticCatalog.apps(300)
        shortcuts = SyntheticCatalog.shortcuts(apps, 1000)
        items = CatalogBuilder.build(config, apps, shortcuts)
        index = SearchIndex(items)
        // realistic frecency: ~40 used items
        index.applyBoosts { id -> if (id.hashCode() % 35 == 0) 200_000 else 0 }
    }
}

open class IndexBuildBench {
    /** Catalog items -> precomputed index (normalization, word starts, masks, ranks). */
    @Benchmark
    fun buildIndex(s: CatalogState): SearchIndex = SearchIndex(s.items)

    /** Apps/shortcuts/config -> catalog items -> index (what a package change costs). */
    @Benchmark
    fun buildCatalogAndIndex(s: CatalogState): SearchIndex = SearchIndex(CatalogBuilder.build(s.config, s.apps, s.shortcuts))
}

@State(Scope.Thread)
open class QueryBench {
    @Param("o", "ob", "yt", "note", "obsidian new", "zzz", "zzqxw", "settings wifi")
    lateinit var query: String

    private lateinit var searcher: Searcher
    private val out = SearchResults(8)

    @Setup(Level.Trial)
    fun setup(s: CatalogState) { searcher = Searcher(s.index) }

    /** One keystroke, cold (full scan, no incremental reuse). */
    @Benchmark
    fun keystrokeFullScan(): SearchResults {
        searcher.invalidate()
        return searcher.search(query, ItemKind.ALL, 8, out)
    }
}

@State(Scope.Thread)
open class TypingBench {
    private lateinit var searcher: Searcher
    private val out = SearchResults(8)
    private val prefixes = "obsidian new note".let { q -> (1..q.length).map { q.substring(0, it) } }

    @Setup(Level.Trial)
    fun setup(s: CatalogState) { searcher = Searcher(s.index) }

    /** Typing "obsidian new note" one char at a time with incremental narrowing; score is per keystroke. */
    @Benchmark
    @OperationsPerInvocation(17)
    fun typingIncrementalPerKeystroke(bh: Blackhole) {
        searcher.invalidate()
        for (p in prefixes) bh.consume(searcher.search(p, ItemKind.ALL, 8, out))
    }

    /** Same sequence but every keystroke rescans everything (shows incremental gain). */
    @Benchmark
    @OperationsPerInvocation(17)
    fun typingFullScanPerKeystroke(bh: Blackhole) {
        for (p in prefixes) {
            searcher.invalidate()
            bh.consume(searcher.search(p, ItemKind.ALL, 8, out))
        }
    }
}

/** End-to-end engine.search: parse + calculator/keyword detection + boosts + search. */
@State(Scope.Thread)
open class EngineBench {
    @Param("ob", "2*(3+4)", "g cats", "> refr", "")
    lateinit var query: String

    private lateinit var engine: LauncherEngine
    private val out = SearchResults(8)

    @Setup(Level.Trial)
    fun setup(s: CatalogState) {
        engine = LauncherEngine(NoStorage, Clock.SYSTEM, SecretStore.EMPTY, NoopExecutor)
        engine.loadConfig(s.defaultConfigJson, null)
        engine.setCatalog(s.apps, s.shortcuts)
        repeat(30) { engine.record("app:${s.apps[it * 7].packageName}/${s.apps[it * 7].activityName}") }
    }

    @Benchmark
    fun engineSearch(): SearchResults = engine.search(query, out)
}

/**
 * engine.search with 200 learned query -> item pairs (`search.learn`), the pinned item present
 * for the measured query: the deterministic-top-result path (one hash lookup + rank bonus).
 */
@State(Scope.Thread)
open class LearnedBench {
    @Param("ob", "o", "yt")
    lateinit var query: String

    private lateinit var engine: LauncherEngine
    private val out = SearchResults(8)

    @Setup(Level.Trial)
    fun setup(s: CatalogState) {
        engine = LauncherEngine(NoStorage, Clock.SYSTEM, SecretStore.EMPTY, NoopExecutor)
        engine.loadConfig(s.defaultConfigJson, null)
        engine.setCatalog(s.apps, s.shortcuts)
        repeat(30) { engine.record("app:${s.apps[it * 7].packageName}/${s.apps[it * 7].activityName}") }
        for (i in 0 until 200) engine.learned.learn("q$i", "app:${s.apps[i].packageName}/${s.apps[i].activityName}")
        val r = engine.search(query, SearchResults(8))
        // Pin the 4th result for the measured query.
        if (r.count > 3) engine.learned.learn(query, r[3].id)
        check(engine.search(query, SearchResults(8)).learnedFirst)
    }

    @Benchmark
    fun engineSearchLearned(): SearchResults = engine.search(query, out)
}

open class ConfigBench {
    @Benchmark
    fun jsonParseDefaultConfig(s: CatalogState) = Json.parse(s.defaultConfigJson)

    /** Full load: JSON parse + schema parse + validation (cold start cost). */
    @Benchmark
    fun loadDefaultConfig(s: CatalogState) = ConfigLoader.load(s.defaultConfigJson, null)

    /** Default + user override (both parsed, sections merged). */
    @Benchmark
    fun loadWithOverride(s: CatalogState) = ConfigLoader.load(s.defaultConfigJson, s.defaultConfigJson)
}

@State(Scope.Thread)
open class CalculatorBench {
    @Param("2*(3+4)", "sqrt(16)+2^10/3-sin(pi/4)*ln(e^2)", "obsidian")
    lateinit var expr: String

    /** What runs per keystroke: cheap detection then evaluation. */
    @Benchmark
    fun detectAndEvaluate(): Double? = if (Calculator.looksLikeExpression(expr)) Calculator.evaluate(expr) else null

    @Benchmark
    fun evaluateAndFormat(): String? = Calculator.evaluate(expr)?.let(Calculator::format)
}

private object NoStorage : Storage {
    override fun read(name: String): String? = null
    override fun write(name: String, content: String) {}
}

private object NoopExecutor : ActionExecutor {
    private val ok = ActionResult.Ok()
    override fun launchApp(packageName: String, activityName: String?, userSerial: Long) = ok
    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long) = ok
    override fun openUri(uri: String, packageName: String?) = ok
    override fun startIntent(request: IntentRequest) = ok
    override fun openSettings(intentAction: String, packageName: String?) = ok
    override fun http(request: HttpRequest) = ok
    override fun copyToClipboard(text: String) = ok
    override fun readClipboard(): String? = null
    override fun showMessage(text: String) = ok
    override fun builtin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?) = ok
}
