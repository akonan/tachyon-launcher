package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.ActionRunner
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.RunContext
import io.github.akonan.tachyon.core.action.RunnerHost
import io.github.akonan.tachyon.core.calc.Calculator
import io.github.akonan.tachyon.core.catalog.AppResolver
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.DateFormats
import io.github.akonan.tachyon.core.config.Severity
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.core.search.SearchIndex
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.Searcher
import io.github.akonan.tachyon.core.template.Template
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZonedDateTime
import java.util.Locale

/** Regression tests for the review findings (crash/leak/correctness fixes). */
class ReviewFixesTest {

    private fun load(override: String?) = ConfigLoader.load(Assets.defaultConfig, override)

    // ------------------------------------------------------------------ dateFormat

    @Test
    fun zoneDateFormatIsAcceptedBecauseTheClockFormatsAZonedDateTime() {
        val r = load("""{ "home": { "dateFormat": "EEE d MMMM z" } }""")
        assertEquals(emptyList<Any>(), r.issues.filter { it.severity == Severity.ERROR })
        assertEquals("EEE d MMMM z", r.config.home.dateFormat)
        // What the app does with it: format a ZonedDateTime, never throws.
        DateFormats.formatter(r.config.home.dateFormat, Locale.ROOT).format(ZonedDateTime.now())
    }

    @Test
    fun brokenDateFormatIsAnIssueAndFallsBack() {
        for (p in listOf("EEE d MMMM {", "qqqqqq", "'unterminated")) {
            val r = load("""{ "home": { "dateFormat": "$p" } }""")
            val issues = r.issues.filter { it.path == "$.home.dateFormat" }
            assertEquals(1, issues.size, "$p: ${r.issues}")
            assertEquals(Severity.ERROR, issues[0].severity)
            assertEquals(DateFormats.DEFAULT, r.config.home.dateFormat)
        }
        // The formatter helper never throws, whatever it is given.
        DateFormats.formatter("EEE {", Locale.ROOT).format(ZonedDateTime.now())
    }

    // ------------------------------------------------------------------ http cleartext

    @Test
    fun plainHttpIsOnlyAcceptedForTailscaleNames() {
        fun httpAction(url: String) = """{ "actions": [ { "id": "a", "title": "A", "action": { "type": "http", "url": "$url" } } ] }"""
        val bad = load(httpAction("http://100.64.0.1:8080/run"))
        assertTrue(bad.issues.any { it.severity == Severity.ERROR && it.message.contains("blocks plain http") }, bad.issues.toString())
        val ok = load(httpAction("http://agent.example.ts.net:8080/run"))
        assertFalse(ok.issues.any { it.severity == Severity.ERROR }, ok.issues.toString())
        assertTrue(ok.config.actions.any { it.id == "a" })
    }

    private fun httpUrlIssues(url: String) =
        load("""{ "actions": [ { "id": "a", "title": "A", "action": { "type": "http", "url": "$url" } } ] }""")

    @Test
    fun plainHttpHostIsParsedAsAUriNotCutAtTheFirstSlash() {
        for (url in listOf(
            "http://agent.example.ts.net:8080/x", "http://localhost/", "http://127.0.0.1:3000",
            "http://AGENT.Example.TS.NET/run", "http://user:pw@agent.ts.net/x", "http://agent.ts.net/search?q={query}#{query}",
        )) {
            val r = httpUrlIssues(url)
            assertFalse(r.issues.any { it.severity == Severity.ERROR }, "$url: ${r.issues}")
            assertTrue(r.config.actions.any { it.id == "a" }, url)
        }
        for (url in listOf(
            "http://attacker.example#.ts.net/", "http://attacker.example?.ts.net", "http://x.ts.net@attacker.example/",
            "http://attacker.example/.ts.net", "http://evilts.net", "http://[::1]:8080/", "http://ATTACKER.example",
        )) {
            val r = httpUrlIssues(url)
            assertTrue(r.issues.any { it.severity == Severity.ERROR && it.message.contains("blocks plain http") }, "$url: ${r.issues}")
            assertFalse(r.config.actions.any { it.id == "a" }, url)
        }
        // Unparsable authorities and templated hosts are config errors, not warnings.
        for (url in listOf("http://", "http://bad host.ts.net/", "http://a.ts.net:port/", "http://{query}.ts.net", "http://x.ts.net:{port}/", "http://{u}@x.ts.net/")) {
            val r = httpUrlIssues(url)
            assertTrue(r.issues.any { it.severity == Severity.ERROR && it.path.endsWith(".url") }, "$url: ${r.issues}")
            assertFalse(r.config.actions.any { it.id == "a" }, url)
        }
        // https and run-time-rendered URLs are untouched by the cleartext check.
        for (url in listOf("https://attacker.example#.ts.net/", "https://{query}.example.com/", "{query}")) {
            val r = httpUrlIssues(url)
            assertFalse(r.issues.any { it.severity == Severity.ERROR }, "$url: ${r.issues}")
        }
    }

    // ------------------------------------------------------------------ calculator bounds

    @Test
    fun roundWithHugeDigitCountIsRejectedQuickly() {
        val t0 = System.nanoTime()
        assertNull(Calculator.evaluate("round(1.5, 1e8)"))
        assertNull(Calculator.evaluate("round(1.5, 99999999)"))
        assertNull(Calculator.evaluate("round(1.5, 2.5)"))
        assertTrue(System.nanoTime() - t0 < 1_000_000_000L, "took too long")
        assertEquals(1.23, Calculator.evaluate("round(1.2345, 2)"))
        assertEquals(1200.0, Calculator.evaluate("round(1234, -2)"))
        assertNull(Calculator.evaluate("171!"))
    }

    // ------------------------------------------------------------------ secrets never echoed

    private class Host : RunnerHost {
        override fun resolver() = AppResolver(emptyList())
        override fun customAction(id: String): Action? = null
        override fun switchMode(id: String): ActionResult = ActionResult.Ok()
        override fun coreBuiltin(command: BuiltinCommand, argument: String?): ActionResult? = null
    }

    @Test
    fun malformedSecretUrlIsNotEchoed() {
        val runner = ActionRunner(FakeExecutor(), MapSecrets(mapOf("agent_url" to "sk-live-SECRET")), Host())
        val a = Action.Http("POST", Template.compile("{secret:agent_url}"), emptyMap(), null, null, 1000, false, null)
        val r = runner.run(a, RunContext("hi"))
        assertTrue(r is ActionResult.Error)
        val msg = (r as ActionResult.Error).message
        assertFalse(msg.contains("SECRET"), msg)
        assertTrue(msg.contains("agent_url"), msg)
    }

    @Test
    fun exceptionMessagesAreDroppedForSecretTemplates() {
        val exec = object : FakeExecutorBase() {
            override fun openUri(uri: String, packageName: String?): ActionResult = throw IllegalArgumentException("bad uri $uri")
        }
        val runner = ActionRunner(exec, MapSecrets(mapOf("tok" to "TOPSECRET")), Host())
        val r = runner.run(Action.OpenUrl(Template.compile("x://{secret:tok}")), RunContext())
        assertFalse((r as ActionResult.Error).message.contains("TOPSECRET"), r.message)
        val r2 = runner.run(Action.OpenUrl(Template.compile("x://plain")), RunContext())
        assertTrue((r2 as ActionResult.Error).message.contains("bad uri"), r2.message)
    }

    open class FakeExecutorBase : io.github.akonan.tachyon.core.platform.ActionExecutor by FakeExecutor()

    // ------------------------------------------------------------------ incremental search

    @Test
    fun insertingASpaceDoesNotNarrowIncorrectly() {
        val items = listOf(
            SearchItem("t:beta", ItemKind.APP, "Beta Alpha", Action.None),
            SearchItem("t:ab", ItemKind.APP, "Abacus", Action.None),
        )
        val index = SearchIndex(items)
        val full = Searcher(index).search("a b", ItemKind.ALL, 10, SearchResults(10)).titles()
        val s = Searcher(index)
        s.search("ab", ItemKind.ALL, 10, SearchResults(10))
        val after = s.search("a b", ItemKind.ALL, 10, SearchResults(10)).titles()
        assertEquals(full, after)
        assertFalse(s.lastWasIncremental)
        // Growing at the end still narrows incrementally.
        s.search("a b", ItemKind.ALL, 10, SearchResults(10))
        s.search("a be", ItemKind.ALL, 10, SearchResults(10))
        assertTrue(s.lastWasIncremental)
    }

    // ------------------------------------------------------------------ engine: jumps, deferred index, state saves

    private fun engine(storage: MemoryStorage = MemoryStorage()): LauncherEngine {
        val e = LauncherEngine(storage, FakeClock(), MapSecrets(emptyMap()), FakeExecutor())
        e.loadConfig(Assets.defaultConfig, null)
        e.setCatalog(SyntheticCatalog.REAL_APPS + AppEntry("com.dashlane", "com.dashlane.Main", "Dashlane"), emptyList())
        return e
    }

    @Test
    fun unconfirmedWordJumpStaysInSearchAndOffersTheScreen() {
        val e = engine()
        val r = e.search("dash", SearchResults(16), jumpScreens = false)
        assertEquals(Screen.SEARCH, r.screen)
        assertEquals(Screen.DASHBOARD, r.pendingJump)
        assertTrue(r.titles().contains("Dashlane"), r.titles().toString())
        val r2 = e.search("dashl", SearchResults(16), jumpScreens = false)
        assertNull(r2.pendingJump)
        assertEquals("Dashlane", r2.titles().first())
        val m = e.search("mode", SearchResults(16), jumpScreens = false)
        assertEquals(Screen.MODES, m.pendingJump)
        val mf = e.search("mode cod", SearchResults(16), jumpScreens = false)
        assertEquals(Screen.SEARCH, mf.screen)
        assertEquals("Daytime coding", mf.titles().first())
        // Confirmed (default): the screens themselves.
        assertEquals(Screen.DASHBOARD, e.search("dash").screen)
        assertEquals(Screen.MODES, e.search("mode").screen)
    }

    @Test
    fun deferredIndexIsBuiltOnFirstSearch() {
        val e = LauncherEngine(MemoryStorage(), FakeClock(), MapSecrets(emptyMap()), FakeExecutor())
        e.loadConfig(Assets.defaultConfig, null, buildIndex = false)
        e.setAppsDeferred(SyntheticCatalog.REAL_APPS, emptyList())
        assertTrue(e.indexStale)
        // Pins resolve without an index.
        assertTrue(e.homePins().first { it.label == "Obsidian" }.resolved)
        assertEquals("Obsidian", e.search("obs").titles().first())
        assertFalse(e.indexStale)
    }

    @Test
    fun saveStateWritesOnlyWhatChanged() {
        val storage = object : io.github.akonan.tachyon.core.platform.Storage {
            val writes = ArrayList<String>()
            val files = HashMap<String, String>()
            override fun read(name: String) = files[name]
            override fun write(name: String, content: String) { writes += name; files[name] = content }
        }
        val e = LauncherEngine(storage, FakeClock(), MapSecrets(emptyMap()), FakeExecutor())
        e.loadConfig(Assets.defaultConfig, null)
        e.loadState()
        e.saveState()
        val first = storage.writes.size
        e.saveState()
        e.saveState()
        assertEquals(first, storage.writes.size, storage.writes.toString())
        e.record("app:x")
        e.saveState()
        assertEquals(listOf(LauncherEngine.FRECENCY_FILE), storage.writes.drop(first))
    }

    @Test
    fun perfFixtureOverrideIsClean() {
        val f = listOf("../perf/fixtures/config.json", "perf/fixtures/config.json").map { java.io.File(it) }.first { it.exists() }
        val r = load(f.readText())
        assertTrue(r.overrideApplied)
        assertEquals(emptyList<Any>(), r.issues, r.issues.joinToString("\n"))
        assertEquals(3, r.config.modes.size)
    }
}
