package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.Damage
import io.github.akonan.tachyon.core.config.Severity
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.ParsedQuery
import io.github.akonan.tachyon.core.search.QueryMemory
import io.github.akonan.tachyon.core.search.SearchIndex
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.Searcher
import io.github.akonan.tachyon.core.search.SpecialResult
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import io.github.akonan.tachyon.core.text.TextNormalizer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * The owner-approved interaction rules from the second-opinion review: auto-launch on a unique
 * match, fallback rows, frozen argument mode, learned (deterministic) top results, the new
 * config keys, and incremental narrowing staying on the full match set.
 */
class InteractionRulesTest {
    private lateinit var exec: FakeExecutor
    private lateinit var storage: MemoryStorage
    private lateinit var clock: FakeClock
    private lateinit var engine: LauncherEngine

    private val apps = SyntheticCatalog.REAL_APPS

    @BeforeEach
    fun setUp() {
        exec = FakeExecutor()
        storage = MemoryStorage()
        clock = FakeClock()
        engine = LauncherEngine(storage, clock, MapSecrets(mapOf("agent_url" to "https://agent.test/v1", "agent_token" to "tok")), exec)
        engine.loadConfig(Assets.defaultConfig, null)
        engine.setCatalog(apps, emptyList())
    }

    // ------------------------------------------------------------------ config

    @Test
    fun defaultsFromTheBundledConfig() {
        val c = engine.config
        assertTrue(engine.configIssues.isEmpty(), engine.configIssues.toString())
        assertTrue(c.home.homeOpensSearch)
        assertTrue(c.search.autoLaunch)
        assertEquals(2, c.search.autoLaunchMinChars)
        assertTrue(c.search.learn)
        assertTrue(c.search.freezeArgumentList)
        assertEquals(listOf(Action.Ref("agent"), Action.Ref("web-search")), c.search.fallbacks.map { it.action })
        assertEquals(Damage.FULL, c.eink.damage)
        assertEquals(0, c.eink.coalesceMs)
        assertEquals(500, c.eink.launchTapGuardMs)
    }

    @Test
    fun overridesAndBadValues() {
        val r = ConfigLoader.load(
            Assets.defaultConfig,
            """{ "home": { "homeOpensSearch": false },
                 "search": { "autoLaunch": false, "autoLaunchMinChars": 0, "learn": false,
                             "fallbacks": ["action:nope", { "title": "Note", "action": "url:https://n/{query:url}" }, "url:https://x/{query}"] },
                 "eink": { "damage": "regions", "coalesceMs": 180, "launchTapGuardMs": 9999, "bogus": 1 } }""",
        )
        val c = r.config
        assertFalse(c.home.homeOpensSearch)
        assertFalse(c.search.autoLaunch)
        assertEquals(2, c.search.autoLaunchMinChars) // 0 is out of range: default kept
        assertFalse(c.search.learn)
        assertEquals(listOf("Note"), c.search.fallbacks.map { it.title })
        assertEquals(Damage.REGIONS, c.eink.damage)
        assertEquals(180, c.eink.coalesceMs)
        assertEquals(500, c.eink.launchTapGuardMs)
        val paths = r.issues.map { it.path }
        assertTrue("$.search.autoLaunchMinChars" in paths, paths.toString())
        assertTrue("$.search.fallbacks[0]" in paths, paths.toString()) // unknown action id
        assertTrue("$.search.fallbacks[2]" in paths, paths.toString()) // no title
        assertTrue("$.eink.launchTapGuardMs" in paths, paths.toString())
        assertTrue(r.issues.any { it.path == "$.eink.bogus" && it.severity == Severity.WARNING })
    }

    // ------------------------------------------------------------------ auto-launch

    @Test
    fun autoLaunchOnlyForAUniqueAppMatch() {
        val r = SearchResults(8)
        engine.search("netfl", r)
        assertEquals(1, r.totalMatches, r.titles().toString())
        assertEquals("Netflix", engine.autoLaunchItem(r)?.title)
        // One character is never enough (Olauncher fires on 1; we need 2 by default).
        engine.search("q", r)
        assertNull(engine.autoLaunchItem(r))
        // Several matches.
        engine.search("te", r)
        assertTrue(r.totalMatches > 1)
        assertNull(engine.autoLaunchItem(r))
        // The unique match is not an app (a settings row).
        engine.search("bluetoo", r)
        assertTrue(r.count >= 1)
        assertTrue(r.toList().none { it.kind == ItemKind.APP })
        assertNull(engine.autoLaunchItem(r))
        // Keyword and calculator queries never auto-launch.
        engine.search("g netflix", r)
        assertNull(engine.autoLaunchItem(r))
        engine.search("2+2", r)
        assertNull(engine.autoLaunchItem(r))
        // Off in config.
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "autoLaunch": false } }""")
        engine.search("netfl", r)
        assertNull(engine.autoLaunchItem(r))
    }

    @Test
    fun autoLaunchMinCharsCountsLettersAndDigitsOnly() {
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "autoLaunchMinChars": 4 } }""")
        val r = SearchResults(8)
        engine.search("net", r)
        if (r.totalMatches == 1) assertNull(engine.autoLaunchItem(r))
        engine.search("netf", r)
        assertEquals("Netflix", engine.autoLaunchItem(r)?.title)
    }

    // ------------------------------------------------------------------ fallbacks

    @Test
    fun fallbacksWhenNothingMatches() {
        val r = engine.search("zqxv buy milk")
        assertEquals(0, r.count)
        assertEquals(2, r.fallbackCount)
        assertEquals("Ask agent: zqxv buy milk", r.fallbackTitles[0])
        assertEquals("Web search: zqxv buy milk", r.fallbackTitles[1])
        engine.openFallback(r, 1)
        assertEquals("uri:https://www.google.com/search?q=zqxv%20buy%20milk", exec.calls.last())
        engine.openFallback(r, 0)
        assertEquals("POST", exec.http.last().method)
        assertTrue(exec.http.last().body!!.contains("zqxv buy milk"))
        assertNull(engine.openFallback(r, 2))
        // Something matched: no fallbacks.
        assertEquals(0, engine.search("netflix").fallbackCount)
        // Empty list in config: none.
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "fallbacks": [] } }""")
        assertEquals(0, engine.search("zqxv").fallbackCount)
    }

    // ------------------------------------------------------------------ argument mode

    @Test
    fun argumentModeFreezesTheList() {
        val r = SearchResults(8)
        engine.search("agent", r)
        val before = r.toList()
        engine.search("agent ", r)
        assertEquals(ParsedQuery.Type.KEYWORD, r.query.type)
        assertFalse(r.listFrozen) // the space itself: list = what "agent" matched, preview row added
        assertEquals(before, r.toList())
        val items = r.toList()
        for (text in listOf("agent s", "agent su", "agent summarize my inbox please and file the receipts")) {
            engine.search(text, r)
            assertTrue(r.listFrozen, text)
            assertEquals(items.size, r.count)
            for (i in items.indices) assertSame(items[i], r[i])
            assertEquals(text.removePrefix("agent "), (r.special as SpecialResult.Keyword).argument)
        }
        // Another keyword: not frozen.
        engine.search("g cats", r)
        assertFalse(r.listFrozen)
        // Off: the list follows the whole text again.
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "freezeArgumentList": false } }""")
        engine.search("agent", r)
        engine.search("agent s", r)
        engine.search("agent su", r)
        assertFalse(r.listFrozen)
    }

    @Test
    fun argumentModeKeepsALearnedOrderWhenTheSpaceIsTyped() {
        val r = SearchResults(8)
        engine.search("g", r)
        val titles = r.titles()
        assertTrue(titles.size >= 2, titles.toString())
        // Learn the last row for "g" (the web keyword): it is pinned first for the bare keyword...
        engine.open(r[titles.size - 1], r.query)
        engine.search("g", r)
        assertTrue(r.learnedFirst)
        val before = r.toList()
        // ...and typing the space (argument mode) must not reorder what is on the screen.
        engine.search("g ", r)
        assertEquals(ParsedQuery.Type.KEYWORD, r.query.type)
        assertEquals(before, r.toList())
    }

    // ------------------------------------------------------------------ learned top result

    @Test
    fun learnedPickIsPinnedFirstUntilAnotherPick() {
        val r = SearchResults(8)
        engine.search("t", r)
        val titles = r.titles()
        assertTrue(titles.size >= 3, titles.toString())
        val pick = r[2]
        engine.open(pick, r.query)
        engine.search("t", r)
        assertEquals(pick.title, r[0].title)
        assertTrue(r.learnedFirst)
        // Frecency of another item cannot move it off rank 1.
        val other = r[1]
        repeat(30) { engine.record(other.id) }
        engine.search("t", r)
        assertEquals(pick.title, r[0].title)
        // Only exactly this query is pinned: "te" ranks normally.
        engine.search("te", r)
        assertFalse(r.learnedFirst)
        // Picking something else for "t" replaces the pair.
        engine.search("t", r)
        engine.open(other, r.query)
        engine.search("t", r)
        assertEquals(other.title, r[0].title)
        // Persisted with the rest of the state.
        engine.saveState()
        val again = LauncherEngine(storage, clock, MapSecrets(emptyMap()), exec)
        again.loadConfig(Assets.defaultConfig, null)
        again.loadState()
        again.setCatalog(apps, emptyList())
        assertEquals(other.title, again.search("t")[0].title)
        // Clear history forgets it.
        again.run(Action.Builtin(io.github.akonan.tachyon.core.action.BuiltinCommand.CLEAR_HISTORY))
        assertFalse(again.search("t").learnedFirst)
    }

    @Test
    fun learnedPairsOfAnUninstalledAppAreForgotten() {
        val r = SearchResults(8)
        engine.search("t", r)
        val pick = r.toList().first { it.kind == ItemKind.APP }
        engine.open(pick, r.query)
        val other = apps.first { "app:${it.packageName}/" !in pick.id }
        engine.search(other.label.take(3), r)
        engine.open(r[0], r.query)
        val sizeBefore = engine.learned.size
        assertEquals(2, sizeBefore)
        // The same list again (a routine catalog refresh): nothing forgotten.
        engine.setCatalog(apps.toList(), emptyList())
        assertEquals(sizeBefore, engine.learned.size)
        // The picked app's package is gone: its pair is dropped, the other stays.
        engine.setCatalog(apps.filter { !pick.id.startsWith("app:${it.packageName}/") }, emptyList())
        assertEquals(sizeBefore - 1, engine.learned.size)
        assertNull(engine.learned[TextNormalizer.normalize("t")])
        // An empty catalog (no snapshot yet) never wipes the memory.
        engine.setCatalog(emptyList(), emptyList())
        assertEquals(sizeBefore - 1, engine.learned.size)
    }

    @Test
    fun learningOffKeepsNormalRanking() {
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "learn": false } }""")
        val r = SearchResults(8)
        engine.search("t", r)
        engine.open(r[2], r.query)
        engine.search("t", r)
        assertFalse(r.learnedFirst)
        assertEquals(0, engine.learned.size)
    }

    @Test
    fun learnedItemThatNoLongerMatchesIsIgnored() {
        val m = QueryMemory()
        val idx = SearchIndex(listOf(item("Alpha"), item("Beta"), item("Alphabet")))
        m.learn("al", "t:Beta")
        val r = Searcher(idx).search("al", ItemKind.ALL, 8, SearchResults(8), m)
        assertFalse(r.learnedFirst)
        assertEquals(listOf("Alpha", "Alphabet"), r.titles())
    }

    @Test
    fun learnedPinsGiveIdenticalResultsOnIncrementalAndFullScans() {
        val apps = SyntheticCatalog.apps(300)
        val idx = SearchIndex(apps.map { SearchItem("app:${it.packageName}", ItemKind.APP, it.label, Action.None, packageName = it.packageName) })
        val m = QueryMemory()
        // Learn the 5th result for every 2-letter prefix of a few labels.
        val probe = Searcher(idx)
        for (a in apps.take(40)) {
            val q = TextNormalizer.normalize(a.label).take(2)
            val r = probe.search(q, ItemKind.ALL, 8, SearchResults(8))
            if (r.count > 4) m.learn(q, r[4].id)
        }
        val incremental = Searcher(idx)
        for (a in apps.take(40)) {
            val label = TextNormalizer.normalize(a.label)
            for (n in 1..minOf(6, label.length)) {
                val q = label.take(n)
                val x = incremental.search(q, ItemKind.ALL, 8, SearchResults(8), m)
                val y = Searcher(idx).search(q, ItemKind.ALL, 8, SearchResults(8), m)
                assertEquals(y.titles(), x.titles(), q)
                assertEquals(y.learnedFirst, x.learnedFirst, q)
                if (m[q] != null && y.learnedFirst) assertEquals(m[q], y[0].id)
            }
        }
    }

    @Test
    fun queryMemoryIsBoundedAndRoundTrips() {
        val m = QueryMemory(maxEntries = 3)
        m.learn("a", "x"); m.learn("b", "y"); m.learn("c", "z")
        m["a"] // touch: "b" is now the eldest
        m.learn("d", "w")
        assertNull(m["b"])
        assertEquals("x", m["a"])
        val v = m.version
        m.learn("a", "x") // same pair: no change
        assertEquals(v, m.version)
        val copy = QueryMemory()
        copy.load(m.serialize())
        assertEquals("w", copy["d"])
        assertEquals(3, copy.size)
        copy.forgetItem("w")
        assertNull(copy["d"])
        m.learn("", "q")
        assertNull(m[""])
    }

    // ------------------------------------------------------------------ ties and narrowing

    @Test
    fun tiesBreakByTitleThenIdAndStayStable() {
        val items = listOf(
            SearchItem("app:b", ItemKind.APP, "Notes", Action.None),
            SearchItem("app:a", ItemKind.APP, "Notes", Action.None),
            SearchItem("app:c", ItemKind.APP, "Notebook", Action.None),
        )
        val s = Searcher(SearchIndex(items))
        val first = s.search("notes", ItemKind.ALL, 8, SearchResults(8)).toList().map { it.id }
        assertEquals(listOf("app:a", "app:b"), first)
        repeat(5) { assertEquals(first, Searcher(SearchIndex(items.reversed())).search("notes", ItemKind.ALL, 8, SearchResults(8)).toList().map { it.id }) }
    }

    @Test
    fun incrementalNarrowingKeepsTheFullMatchSetNotTheTopK() {
        // With limit 1, "a" keeps only "Abacus" in its top-K; "az" must still find "Alpha Zulu",
        // which only a full candidate set (every item passing the filter) can provide.
        val items = listOf(item("Abacus"), item("Alpha Zulu"), item("Arc"), item("Bravo"))
        val idx = SearchIndex(items)
        val incremental = Searcher(idx)
        val a = incremental.search("a", ItemKind.ALL, 1, SearchResults(1))
        assertEquals(1, a.count)
        assertNotEquals("Alpha Zulu", a[0].title)
        val az = incremental.search("az", ItemKind.ALL, 1, SearchResults(1))
        assertEquals(listOf("Alpha Zulu"), az.titles())
        assertEquals(Searcher(idx).search("az", ItemKind.ALL, 1, SearchResults(1)).titles(), az.titles())
    }

    private fun item(title: String) = SearchItem("t:$title", ItemKind.APP, title, Action.None)

    @Suppress("unused")
    private fun app(label: String) = AppEntry("p.$label", "p.$label.Main", label)

    @Test
    fun aTypoNearMissIsShownButNeverAutoLaunched() {
        val r = SearchResults(8)
        engine.search("nrtflix", r)
        assertTrue(r.typo)
        assertEquals(listOf("Netflix"), r.titles())
        assertEquals(1, r.totalMatches)
        assertNull(engine.autoLaunchItem(r))
        assertEquals(0, r.fallbackCount)
        // The same app typed right still launches on its own.
        engine.search("netfl", r)
        assertFalse(r.typo)
        assertEquals("Netflix", engine.autoLaunchItem(r)?.title)
    }
}
