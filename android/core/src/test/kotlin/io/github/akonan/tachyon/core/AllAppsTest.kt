package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.ParsedQuery
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class AllAppsTest {
    private lateinit var exec: FakeExecutor
    private lateinit var clock: FakeClock
    private lateinit var engine: LauncherEngine

    private val apps = listOf(
        AppEntry("com.example.zebra", "com.example.zebra.Main", "zebra"),
        AppEntry("com.example.banana", "com.example.banana.Main", "Banana"),
        AppEntry("com.example.netflix", "com.example.netflix.Main", "Netflix"),
        AppEntry("com.example.apple", "com.example.apple.Main", "apple"),
        AppEntry("com.example.cafe", "com.example.cafe.Main", "Café"),
        AppEntry("com.example.cab", "com.example.cab.Main", "Cab"),
        AppEntry("io.github.akonan.tachyon", "io.github.akonan.tachyon.LauncherActivity", "Tachyon"),
        AppEntry("com.example.secret", "com.example.secret.Main", "Secret diary"),
    )
    private val shortcuts = listOf(ShortcutEntry("com.example.apple", "new", "New apple", null))

    @BeforeEach
    fun setUp() {
        exec = FakeExecutor()
        clock = FakeClock()
        engine = LauncherEngine(MemoryStorage(), clock, MapSecrets(emptyMap()), exec)
        engine.loadConfig(Assets.defaultConfig, """{ "search": { "hidden": ["io.github.akonan.tachyon", "com.example.secret"] } }""")
        engine.setCatalog(apps, shortcuts)
    }

    private fun allApps() = engine.allApps(SearchResults(8))

    @Test
    fun sortedAtoZIgnoringCase() {
        val r = allApps()
        assertTrue(r.isAllApps)
        assertFalse(r.isRecents)
        assertEquals(Screen.SEARCH, r.screen)
        assertEquals(listOf("apple", "Banana", "Cab", "Café", "Netflix", "zebra"), r.titles())
        assertEquals(r.count, r.totalMatches)
    }

    @Test
    fun hiddenAppsShortcutsAndActionsAreLeftOut() {
        val r = allApps()
        assertTrue(r.toList().all { it.kind == ItemKind.APP }, r.titles().toString())
        assertFalse("Tachyon" in r.titles())
        assertFalse("Secret diary" in r.titles())
        assertEquals(engine.index.items.count { it.kind == ItemKind.APP }, r.count)
    }

    @Test
    fun capacityGrowsToTheAppCount() {
        val many = SyntheticCatalog.apps(300)
        engine.setCatalog(many, emptyList())
        val r = engine.allApps(SearchResults(8))
        assertEquals(engine.index.items.count { it.kind == ItemKind.APP }, r.count)
        assertTrue(r.count > 250)
        assertTrue(r.items.size >= r.count)
    }

    @Test
    fun sortedListIsCachedPerIndexVersion() {
        val first = allApps()[0]
        assertSame(first, allApps()[0])
        engine.setCatalog(apps + AppEntry("com.example.aardvark", "com.example.aardvark.Main", "Aardvark"), shortcuts)
        assertEquals("Aardvark", allApps()[0].title)
    }

    @Test
    fun neverAutoLaunchesEvenWithOneApp() {
        engine.setCatalog(listOf(apps[2]), emptyList())
        val r = allApps()
        assertEquals(1, r.count)
        assertNull(engine.autoLaunchItem(r))
    }

    @Test
    fun typingAfterItIsANormalSearch() {
        val r = SearchResults(8)
        engine.allApps(r)
        engine.search("netf", r)
        assertFalse(r.isAllApps)
        assertEquals(ParsedQuery.Type.TEXT, r.query.type)
        assertEquals(listOf("Netflix"), r.titles())
        assertEquals("Netflix", engine.autoLaunchItem(r)?.title)
        // Clearing the query is the normal empty search again (recents), not the drawer.
        engine.allApps(r)
        engine.search("", r)
        assertFalse(r.isAllApps)
        assertTrue(r.isRecents)
    }

    @Test
    fun openingFromItRecordsFrecencyButLearnsNothing() {
        val r = allApps()
        val netflix = r.toList().first { it.title == "Netflix" }
        engine.open(netflix, r.query)
        assertEquals("launch:com.example.netflix", exec.calls.last())
        assertTrue(engine.frecency.score(netflix.id, clock.now) > 0.0)
        assertEquals(0, engine.learned.size)
        // Frecency never reorders the drawer.
        assertEquals("apple", allApps()[0].title)
    }

    @Test
    fun isABindableBuiltinAndACommand() {
        assertEquals(BuiltinCommand.ALL_APPS, BuiltinCommand.fromId("allApps"))
        val c = engine.loadConfig(Assets.defaultConfig, """{ "gestures": { "swipeUp": "builtin:allApps" } }""")
        assertTrue(c.issues.isEmpty(), c.issues.toString())
        assertEquals(Action.Builtin(BuiltinCommand.ALL_APPS), engine.gestureAction(io.github.akonan.tachyon.core.action.Gesture.SWIPE_UP))
        engine.setCatalog(apps, shortcuts)
        val r = engine.search("> all apps")
        assertEquals("All apps", r[0].title)
        assertEquals(Action.Builtin(BuiltinCommand.ALL_APPS), r[0].action)
    }
}
