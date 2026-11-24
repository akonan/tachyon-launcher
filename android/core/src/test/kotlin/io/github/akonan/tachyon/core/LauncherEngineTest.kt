package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.SpecialResult
import io.github.akonan.tachyon.core.testing.SyntheticCatalog
import io.github.akonan.tachyon.core.template.Template
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LauncherEngineTest {
    private lateinit var exec: FakeExecutor
    private lateinit var storage: MemoryStorage
    private lateinit var clock: FakeClock
    private lateinit var engine: LauncherEngine

    // Moshi and Wispr Flow installed under package names the config does not know.
    private val apps = SyntheticCatalog.REAL_APPS.map {
        when (it.label) {
            "Moshi" -> AppEntry("com.unknown.moshi", "com.unknown.moshi.Main", "Moshi")
            "Wispr Flow" -> AppEntry("com.unknown.flow", "com.unknown.flow.Main", "Wispr Flow")
            else -> it
        }
    }

    @BeforeEach
    fun setUp() {
        exec = FakeExecutor()
        storage = MemoryStorage()
        clock = FakeClock()
        engine = LauncherEngine(storage, clock, MapSecrets(mapOf("agent_url" to "https://agent.test/v1", "agent_token" to "tok")), exec)
        engine.loadConfig(Assets.defaultConfig, null)
        engine.setCatalog(apps, SyntheticCatalog.shortcuts(apps, 50))
    }

    @Test
    fun homePinsResolveByPackageOrLabel() {
        val pins = engine.homePins()
        assertEquals(listOf("YouTube", "T3 Code", "1Password", "Moshi", "Obsidian", "Tailscale", "Wispr Flow"), pins.map { it.label })
        assertTrue(pins.all { it.resolved }, pins.toString())
        assertEquals("com.unknown.moshi", pins[3].packageName)
        engine.run(pins[6].action)
        assertEquals("launch:com.unknown.flow", exec.calls.last())
    }

    @Test
    fun unresolvedPinIsMarkedAndLaunchErrors() {
        engine.setCatalog(apps.filter { it.label != "Moshi" }, emptyList())
        val moshi = engine.homePins()[3]
        assertFalse(moshi.resolved)
        assertTrue(engine.run(moshi.action) is ActionResult.Error)
    }

    @Test
    fun gesturesAndKeys() {
        engine.run(engine.gestureAction(Gesture.SWIPE_LEFT)!!)
        engine.run(engine.gestureAction(Gesture.SWIPE_RIGHT)!!)
        assertEquals(listOf("launch:com.t3tools.t3code", "launch:com.google.android.youtube"), exec.calls)
        assertEquals(Action.Builtin(BuiltinCommand.OPEN_SEARCH), engine.gestureAction(Gesture.SWIPE_UP))
        assertEquals(Action.None, engine.gestureAction(Gesture.DOUBLE_TAP))
        assertEquals(Action.Builtin(BuiltinCommand.SELECT_NEXT), engine.keyAction(HardwareKey.VOLUME_DOWN))
    }

    @Test
    fun searchOpenRecordsFrecencyAndRecents() {
        val r = engine.search("tail")
        assertEquals("Tailscale", r[0].title)
        engine.open(r[0], r.query)
        assertEquals("launch:com.tailscale.ipn", exec.calls.last())
        clock.now += 1000
        engine.open(engine.search("yt")[0])
        val recents = engine.search("")
        assertTrue(recents.isRecents)
        assertEquals(listOf("YouTube", "Tailscale"), recents.titles())
    }

    @Test
    fun failedLaunchDoesNotRecord() {
        exec.failLaunch = true
        val r = engine.search("tail")
        engine.open(r[0])
        assertEquals(0, engine.frecency.size)
    }

    @Test
    fun frecencyBoostChangesOrderWithinTier() {
        val before = engine.search("t").titles()
        assertTrue(before[0] != "Telegram")
        val telegram = engine.search("telegram")[0]
        repeat(3) { engine.open(telegram); clock.now += 1000 }
        assertEquals("Telegram", engine.search("t")[0].title)
        // ...but never across tiers: exact "t3 code" still wins
        assertEquals("T3 Code", engine.search("t3 code")[0].title)
    }

    @Test
    fun keywordActionsWithQuery() {
        val r = engine.search("g cute cats")
        val special = r.special as SpecialResult.Keyword
        assertEquals("web-search", special.item.id.removePrefix("action:"))
        assertEquals("cute cats", special.argument)
        engine.openBest(r)
        assertEquals("uri:https://www.google.com/search?q=cute%20cats", exec.calls.last())

        engine.openBest(engine.search("ob buy milk"))
        assertEquals("uri:obsidian://new?content=buy%20milk", exec.calls.last())
    }

    @Test
    fun agentWebhookUsesSecretsAndJsonEscaping() {
        val res = engine.openBest(engine.search("agent fix \"the\" bug"))
        assertEquals(ActionResult.Ok("Sent to agent"), res)
        val req = exec.http.single()
        assertEquals("POST", req.method)
        assertEquals("https://agent.test/v1", req.url)
        assertEquals("Bearer tok", req.headers["Authorization"])
        assertEquals("""{"prompt": "fix \"the\" bug", "source": "tachyon"}""", req.body)
        assertTrue(io.github.akonan.tachyon.core.json.Json.parseOrNull(req.body!!) != null)
    }

    @Test
    fun agentWithoutSecretsFailsClearly() {
        val e = LauncherEngine(storage, clock, { null }, exec)
        e.loadConfig(Assets.defaultConfig, null)
        e.setCatalog(apps, emptyList())
        val r = e.openBest(e.search("agent hello"))
        assertTrue(r is ActionResult.Error && r.message.contains("agent_url"), r.toString())
        assertTrue(exec.http.isEmpty())
    }

    @Test
    fun calculatorRowAndCopy() {
        val r = engine.search("2*(3+4)")
        val calc = r.special as SpecialResult.Calculation
        assertEquals("14", calc.formatted)
        assertEquals(ActionResult.Ok("Copied 14"), engine.openBest(r))
        assertEquals("14", exec.clipboard)
        assertNull(engine.search("= 1+").special)
        assertEquals("0.5", (engine.search("=50%").special as SpecialResult.Calculation).formatted)
        engine.openBest(engine.search("calc 3^2"))
        assertEquals("9", exec.clipboard)
    }

    @Test
    fun jumps() {
        assertEquals(Screen.COMMANDS, engine.search(">").screen)
        val cmds = engine.search("> refr")
        // prefix ("Refresh mode") beats word start ("Full refresh")
        assertEquals(listOf("Refresh mode", "Full refresh"), cmds.toList().take(2).map { it.title })
        assertEquals("Full refresh", engine.search("> full")[0].title)
        // empty ">" lists the device commands first, in the 04-commands order
        assertEquals(
            listOf("Full refresh", "Refresh mode", "Front light", "Wi-Fi", "Bluetooth", "Timer", "Lock screen"),
            engine.search(">").toList().take(7).map { it.title },
        )
        assertTrue(cmds.toList().all { it.kind == ItemKind.COMMAND })
        val modes = engine.search("mode")
        assertEquals(Screen.MODES, modes.screen)
        assertEquals(setOf("Daily", "Evening reading", "Daytime coding"), modes.titles().toSet())
        assertEquals(Screen.DASHBOARD, engine.search("dash").screen)
    }

    @Test
    fun modeSwitchChangesPinsAndPersists() {
        var changed = 0
        engine.onChanged = { changed++ }
        val r = engine.openBest(engine.search("mode coding"))
        assertTrue(r is ActionResult.Ok, r.toString())
        assertEquals("coding", engine.activeModeId)
        assertEquals(listOf("T3 Code", "Termux", "Obsidian"), engine.homePins().map { it.label })
        assertEquals(1, changed)
        val e2 = LauncherEngine(storage, clock, { null }, exec)
        e2.loadConfig(Assets.defaultConfig, null)
        e2.loadState()
        assertEquals("coding", e2.activeModeId)
        // a mode with device settings hands them to the executor and reports the outcome
        val r2 = engine.run(Action.SwitchMode("evening"))
        assertEquals("settings:Evening reading:refresh=hd,frontLight=30,wifi=off,notifications=silent", exec.calls.last())
        assertTrue(r2 is ActionResult.Ok && r2.message!!.startsWith("Mode: Evening reading"), r2.toString())
    }

    @Test
    fun sequenceSkipsUnsupportedAndStopsOnError() {
        val seq = Action.Sequence(listOf(Action.Builtin(BuiltinCommand.LOCK_SCREEN), Action.Message(Template.constant("after"))))
        val r = engine.run(seq)
        assertTrue(r is ActionResult.Ok)
        assertEquals("message:after", exec.calls.last())
        val bad = Action.Sequence(listOf(Action.LaunchApp("no.such", null), Action.Message(Template.constant("never"))))
        assertTrue(engine.run(bad) is ActionResult.Error)
        assertFalse(exec.calls.contains("message:never"))
    }

    @Test
    fun selectionBuiltinsNeedSelection() {
        assertTrue(engine.run(Action.Builtin(BuiltinCommand.APP_INFO)) is ActionResult.Error)
        engine.run(Action.Builtin(BuiltinCommand.APP_INFO), selection = SelectionInfo("app:md.obsidian/x", "Obsidian", "md.obsidian"))
        assertEquals("builtin:appInfo:md.obsidian", exec.calls.last())
    }

    @Test
    fun shortcutsAndSettingsLaunch() {
        val r = engine.search("obsidian new")
        assertEquals("Obsidian: New note", r[0].title)
        engine.open(r[0])
        assertEquals("shortcut:md.obsidian/new-note", exec.calls.last())
        // the Bluetooth device command (shows its value) ranks above the settings page
        val bt = engine.search("bluetooth")
        assertEquals(listOf(ItemKind.COMMAND, ItemKind.SETTING), bt.toList().take(2).map { it.kind })
        engine.open(bt[1])
        assertEquals("settings:android.settings.BLUETOOTH_SETTINGS", exec.calls.last())
    }

    @Test
    fun clearHistoryAndConfigErrorsHandledInCore() {
        engine.open(engine.search("yt")[0])
        assertEquals(ActionResult.Ok("History cleared"), engine.run(Action.Builtin(BuiltinCommand.CLEAR_HISTORY)))
        assertEquals(0, engine.frecency.size)
        assertEquals(ActionResult.Ok("Config OK"), engine.run(Action.Builtin(BuiltinCommand.SHOW_CONFIG_ERRORS)))
    }

    @Test
    fun reloadWithOverrideHidesAppsAndAddsActions() {
        engine.loadConfig(
            Assets.defaultConfig,
            """{"search": {"hidden": ["com.netflix.mediaclient"]}, "actions": [{"id": "x", "title": "Xylophone", "keyword": "xy", "action": "url:https://x/{query:url}"}]}""",
        )
        assertTrue(engine.search("netflix").titles().none { it == "Netflix" })
        assertEquals("Xylophone", engine.search("xylo")[0].title)
        // obsidian-new is gone (actions section replaced), so "ob x" is plain text now
        assertEquals(io.github.akonan.tachyon.core.search.ParsedQuery.Type.TEXT, engine.parse("ob x").type)
    }

    @Test
    fun searchIntoReusedResults() {
        val out = SearchResults(8)
        engine.search("o", out)
        engine.search("ob", out)
        assertEquals("Obsidian", out[0].title)
        assertTrue(engine.lastSearchWasIncremental)
    }
}
