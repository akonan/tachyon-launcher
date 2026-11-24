package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.ExtraValue
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.action.IntentTarget
import io.github.akonan.tachyon.core.config.Alignment
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.JumpTarget
import io.github.akonan.tachyon.core.config.Panel
import io.github.akonan.tachyon.core.config.Renderer
import io.github.akonan.tachyon.core.config.Severity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConfigTest {

    private fun load(override: String?) = ConfigLoader.load(Assets.defaultConfig, override)
    private fun errorsOf(override: String) = load(override).issues.filter { it.severity == Severity.ERROR }

    @Test
    fun bundledDefaultIsCleanAndMatchesOlauncherSetup() {
        val r = load(null)
        assertEquals(emptyList<Any>(), r.issues, r.issues.joinToString("\n"))
        val c = r.config
        assertEquals(
            listOf("YouTube", "T3 Code", "1Password", "Moshi", "Obsidian", "Tailscale", "Wispr Flow"),
            c.home.pins.map { it.label },
        )
        assertEquals(Action.LaunchApp(null, "Moshi"), c.home.pins[3].action)
        assertEquals(Alignment.LEFT, c.home.alignment)
        assertTrue(c.home.bold && c.home.showDate && c.home.showClock && c.home.showBattery)
        assertFalse(c.home.showStatusBar)
        assertTrue(c.search.autoShowKeyboard)
        assertEquals(Action.LaunchApp("com.t3tools.t3code", "T3 Code"), c.gestures[Gesture.SWIPE_LEFT])
        assertEquals(Action.LaunchApp("com.google.android.youtube", "YouTube"), c.gestures[Gesture.SWIPE_RIGHT])
        assertEquals(Action.Builtin(BuiltinCommand.OPEN_SEARCH), c.gestures[Gesture.SWIPE_UP])
        assertEquals(Action.None, c.gestures[Gesture.DOUBLE_TAP])
        assertEquals(Action.Builtin(BuiltinCommand.SELECT_PREVIOUS), c.keys[HardwareKey.VOLUME_UP])
        assertEquals(JumpTarget.COMMANDS, c.search.jumps[">"])
        assertEquals("daily", c.defaultMode)
        assertEquals(setOf("calculator", "agent", "web-search", "youtube-search", "obsidian-new", "copy-clipboard-search"), c.actions.map { it.id }.toSet())
        val agent = c.actions.first { it.id == "agent" }.action as Action.Http
        assertEquals(listOf("agent_url", "agent_token"), agent.secretNames)
        assertTrue(agent.usesQuery)
        assertTrue(c.commands.first { it.id == "reading-setup" }.action is Action.Sequence)
    }

    @Test
    fun rendererModesAndLegacySoftwareRenderingFlag() {
        assertEquals(Renderer.WINDOW, load(null).config.home.renderer)
        assertEquals(Renderer.WINDOW, load("""{"home": {}}""").config.home.renderer)
        assertEquals(Renderer.WINDOW, load("""{"home": {"renderer": "window"}}""").config.home.renderer)
        assertEquals(Renderer.GPU, load("""{"home": {"renderer": "GPU"}}""").config.home.renderer)
        assertEquals(Renderer.GPU, load("""{"home": {"softwareRendering": false}}""").config.home.renderer)
        assertEquals(Renderer.LAYER, load("""{"home": {"softwareRendering": true}}""").config.home.renderer)
        // renderer wins over the legacy flag; a bad value is an error and keeps the default.
        assertEquals(Renderer.WINDOW, load("""{"home": {"renderer": "window", "softwareRendering": false}}""").config.home.renderer)
        assertEquals(1, errorsOf("""{"home": {"renderer": "vulkan"}}""").size)
        assertEquals(Renderer.WINDOW, load("""{"home": {"renderer": "vulkan"}}""").config.home.renderer)
    }

    @Test
    fun homeJumpCutDefaultsOnAndCanBeTurnedOff() {
        assertTrue(load(null).config.home.jumpCut)
        assertFalse(load("""{"home": {"jumpCut": false}}""").config.home.jumpCut)
    }

    @Test
    fun einkPanelKind() {
        assertEquals(Panel.AUTO, load(null).config.eink.panel)
        assertEquals(Panel.AUTO, load("""{"eink": {}}""").config.eink.panel)
        assertEquals(Panel.EINK, load("""{"eink": {"panel": "eink"}}""").config.eink.panel)
        assertEquals(Panel.LCD, load("""{"eink": {"panel": "LCD"}}""").config.eink.panel)
        // A bad value is an error and keeps the default; the other eink keys are untouched.
        assertEquals(1, errorsOf("""{"eink": {"panel": "oled"}}""").size)
        assertEquals(Panel.AUTO, load("""{"eink": {"panel": "oled"}}""").config.eink.panel)
        assertEquals(500, load("""{"eink": {"panel": "lcd"}}""").config.eink.launchTapGuardMs)
    }

    @Test
    fun documentedFullExampleIsValid() {
        val doc = listOf("../docs/architecture.md", "docs/architecture.md").map { java.io.File(it) }.first { it.exists() }.readText()
        val example = doc.substringAfter("```jsonc\n").substringBefore("\n```")
        val r = ConfigLoader.load(Assets.defaultConfig, example)
        assertEquals(emptyList<Any>(), r.issues, r.issues.joinToString("\n"))
        assertEquals(8, r.config.home.pins.size)
        assertEquals(listOf("KOReader", "Kindle"), r.config.mode("evening")!!.pins!!.map { it.label })
    }

    @Test
    fun noSecretsInBundledConfig() {
        for (text in listOf(Assets.defaultConfig, Assets.bundledConfig)) {
            assertFalse(Regex("(?i)bearer [a-z0-9]{8,}").containsMatchIn(text))
            assertFalse(Regex("sk-[A-Za-z0-9]{10,}").containsMatchIn(text))
        }
    }

    /** What a stranger gets: nothing pinned, nothing that needs a secret or a particular app. */
    @Test
    fun shippedConfigIsANeutralFirstRun() {
        val r = ConfigLoader.load(Assets.bundledConfig, null)
        assertEquals(emptyList<Any>(), r.issues, r.issues.joinToString("\n"))
        val c = r.config
        assertEquals(emptyList<Any>(), c.home.pins)
        assertEquals(Action.None, c.gestures[Gesture.SWIPE_LEFT] ?: Action.None)
        assertEquals(Action.None, c.gestures[Gesture.SWIPE_RIGHT] ?: Action.None)
        assertEquals(Action.Builtin(BuiltinCommand.OPEN_SEARCH), c.gestures[Gesture.SWIPE_UP])
        assertEquals(listOf("daily"), c.modes.map { it.id })
        assertEquals(listOf("calculator", "web-search", "copy-clipboard-search"), c.actions.map { it.id })
        assertEquals(1, c.search.fallbacks.size)
        assertEquals(emptyList<Any>(), c.commands)
        // The note at the top mentions {secret:NAME}; a real reference has a lower-case name.
        assertFalse(Regex("\\{secret:[a-z_]+\\}").containsMatchIn(Assets.bundledConfig), "no action in the shipped config may need a secret")
        assertFalse(Assets.bundledConfig.contains("\"package\""), "the shipped config names no app")
    }

    @Test
    fun overrideReplacesOnlyGivenSections() {
        val r = load("""{"home": {"pins": ["Termux"], "alignment": "center"}}""")
        assertEquals(emptyList<Any>(), r.issues)
        assertEquals(listOf("Termux"), r.config.home.pins.map { it.label })
        assertEquals(Alignment.CENTER, r.config.home.alignment)
        assertTrue(r.config.home.bold) // field default inherited from bundled section
        assertEquals(Action.LaunchApp("com.t3tools.t3code", "T3 Code"), r.config.gestures[Gesture.SWIPE_LEFT])
        assertTrue(r.overrideApplied)
    }

    @Test
    fun syntaxErrorFallsBackToDefaultWithError() {
        val r = load("""{"home": {"pins": [}""")
        assertFalse(r.overrideApplied)
        assertEquals(7, r.config.home.pins.size)
        assertTrue(r.issues.single().message.contains("not valid JSON"))
        assertTrue(r.issues.single().message.contains("line 1"))
    }

    @Test
    fun nonObjectRoot() {
        val r = load("[1,2]")
        assertTrue(r.hasErrors)
        assertEquals(7, r.config.home.pins.size)
    }

    @Test
    fun badDefaultFallsBackToBuiltin() {
        val r = ConfigLoader.load("{oops", null)
        assertTrue(r.hasErrors)
        assertEquals(ConfigLoader.BUILTIN, r.config)
        val r2 = ConfigLoader.load(null, null)
        assertEquals(ConfigLoader.BUILTIN, r2.config)
    }

    @Test
    fun wrongSectionTypeKeepsDefaultSection() {
        val errs = errorsOf("""{"gestures": [1], "modes": {}}""")
        assertEquals(listOf("$.gestures", "$.modes"), errs.map { it.path })
        val r = load("""{"gestures": [1]}""")
        assertEquals(Action.LaunchApp("com.t3tools.t3code", "T3 Code"), r.config.gestures[Gesture.SWIPE_LEFT])
    }

    @Test
    fun entryLevelErrorsHaveClearPaths() {
        val errs = errorsOf(
            """{
              "gestures": {"swipeLeft": "app:", "swipeSideways": "none", "swipeRight": {"type": "teleport"}, "swipeDown": "builtin:explode"},
              "keys": {"volumeUp": {"type": "openUrl"}},
              "home": {"pins": [42, {"activity": "x"}, "YouTube"], "alignment": "diagonal"}
            }""",
        ).map { it.path to it.message }
        val paths = errs.map { it.first }
        assertTrue("$.gestures.swipeLeft" in paths)
        assertTrue("$.gestures.swipeSideways" in paths)
        assertTrue("$.gestures.swipeRight.type" in paths)
        assertTrue("$.gestures.swipeDown" in paths)
        assertTrue("$.keys.volumeUp" in paths)
        assertTrue("$.home.pins[0]" in paths)
        assertTrue("$.home.pins[1]" in paths)
        assertTrue("$.home.alignment" in paths)
        assertTrue(errs.first { it.first == "$.gestures.swipeDown" }.second.contains("unknown builtin"))
        assertEquals(listOf("YouTube"), load("""{"home": {"pins": [42, "YouTube"]}}""").config.home.pins.map { it.label })
    }

    @Test
    fun unknownKeysAreWarnings() {
        val r = load("""{"home": {"showDatee": true}, "bogus": 1}""")
        assertFalse(r.hasErrors)
        assertEquals(setOf("$.home.showDatee", "$.bogus"), r.issues.map { it.path }.toSet())
        assertTrue(r.issues.all { it.severity == Severity.WARNING })
    }

    @Test
    fun shorthandActions() {
        val r = load(
            """{"gestures": {
              "swipeLeft": "app:com.foo.bar", "swipeRight": "app:Wispr Flow", "swipeUp": "url:https://x.y/{query:url}",
              "swipeDown": "mode:evening", "doubleTap": "settings:wifi", "longPress": "obsidian://new",
              "tapClock": "action:web-search", "tapDate": null, "tapBattery": "calc:2+2"
            }}""",
        )
        assertEquals(emptyList<Any>(), r.issues, r.issues.joinToString())
        val g = r.config.gestures
        assertEquals(Action.LaunchApp("com.foo.bar", null), g[Gesture.SWIPE_LEFT])
        assertEquals(Action.LaunchApp(null, "Wispr Flow"), g[Gesture.SWIPE_RIGHT])
        assertTrue(g[Gesture.SWIPE_UP] is Action.OpenUrl)
        assertEquals(Action.SwitchMode("evening"), g[Gesture.SWIPE_DOWN])
        assertEquals(Action.OpenSettings("wifi", "android.settings.WIFI_SETTINGS"), g[Gesture.DOUBLE_TAP])
        assertEquals("obsidian://new", (g[Gesture.LONG_PRESS] as Action.OpenUrl).url.source)
        assertEquals(Action.Ref("web-search"), g[Gesture.TAP_CLOCK])
        assertEquals(Action.None, g[Gesture.TAP_DATE])
        assertTrue(g[Gesture.TAP_BATTERY] is Action.Calculate)
    }

    @Test
    fun allActionTypesParse() {
        val r = load(
            """{"actions": [
              {"id": "a1", "title": "Intent", "action": {"type": "intent", "action": "android.intent.action.SEND", "mimeType": "text/plain",
                "component": "com.x/.Share", "categories": ["c"], "flags": ["NEW_TASK"], "target": "broadcast",
                "extras": {"android.intent.extra.TEXT": "{query}", "b": true, "i": 3, "d": 1.5, "l": {"long": 5}, "list": ["a","b"]}}},
              {"id": "a2", "title": "Shortcut", "action": {"type": "launchShortcut", "app": "Obsidian", "shortcutId": "new"}},
              {"id": "a3", "title": "Http", "keyword": "hook", "action": {"type": "http", "method": "put", "url": "https://h/{query:url}", "headers": {"X-Key": "{secret:k}"}}},
              {"id": "a4", "title": "Seq", "action": {"type": "sequence", "stopOnError": false, "actions": ["builtin:fullRefresh", {"type": "message", "text": "done"}]}},
              {"id": "a5", "title": "Copy", "action": {"type": "copy", "text": "{clipboard:trim}"}},
              {"id": "a6", "title": "Ref", "action": {"type": "ref", "id": "a5"}},
              {"id": "a7", "title": "Mode", "action": {"type": "switchMode", "mode": "coding"}},
              {"id": "a8", "title": "Builtin", "action": {"type": "builtin", "command": "appInfo"}},
              {"id": "a9", "title": "Settings", "action": {"type": "settings", "panel": "android.settings.SOUND_SETTINGS"}},
              {"id": "a10", "title": "Calc", "action": {"type": "calculate"}},
              {"id": "a11", "title": "Nothing", "action": {"type": "none"}}
            ]}""",
        )
        assertEquals(emptyList<Any>(), r.issues.filter { it.severity == Severity.ERROR }, r.issues.joinToString("\n"))
        val a = r.config.actions.associate { it.id to it.action }
        val intent = a["a1"] as Action.RawIntent
        assertEquals("com.x", intent.packageName)
        assertEquals("com.x.Share", intent.className)
        assertEquals(IntentTarget.BROADCAST, intent.target)
        assertEquals(ExtraValue.LongV(5), intent.extras["l"])
        assertEquals(ExtraValue.IntV(3), intent.extras["i"])
        assertTrue(intent.usesQuery)
        assertEquals("PUT", (a["a3"] as Action.Http).method)
        assertFalse((a["a4"] as Action.Sequence).stopOnError)
        assertEquals(11, a.size)
    }

    @Test
    fun referenceValidation() {
        val errs = errorsOf(
            """{"actions": [
              {"id": "x", "title": "X", "action": "action:y"},
              {"id": "y", "title": "Y", "action": "action:x"},
              {"id": "z", "title": "Z", "action": "action:missing"},
              {"id": "m", "title": "M", "action": "mode:nope"},
              {"id": "ok", "title": "OK", "action": "action:x2"},
              {"id": "x2", "title": "X2", "action": "none"}
            ]}""",
        )
        val msgs = errs.joinToString("\n") { "${it.path}: ${it.message}" }
        assertTrue(msgs.contains("reference cycle"), msgs)
        assertTrue(msgs.contains("unknown action id \"missing\""), msgs)
        assertTrue(msgs.contains("unknown mode \"nope\""), msgs)
        val ids = load("""{"actions": [{"id": "z", "title": "Z", "action": "action:missing"}, {"id": "ok", "title": "OK", "action": "none"}]}""").config.actions.map { it.id }
        assertEquals(listOf("ok"), ids)
    }

    @Test
    fun customActionValidation() {
        val errs = errorsOf(
            """{"actions": [
              {"title": "no id", "action": "none"},
              {"id": "bad id!", "title": "t", "action": "none"},
              {"id": "a", "action": "none"},
              {"id": "b", "title": "B", "keyword": "two words", "action": "url:https://x/{query}"},
              {"id": "c", "title": "C"},
              {"id": "d", "title": "D", "action": "none"},
              {"id": "d", "title": "D2", "action": "none"},
              {"id": "e", "title": "E", "action": {"type": "http", "url": "ftp://x"}},
              {"id": "f", "title": "F", "action": {"type": "openUrl", "url": "{bogus}"}}
            ]}""",
        )
        assertEquals(8, errs.size, errs.joinToString("\n"))
    }

    @Test
    fun inlineCredentialWarns() {
        val r = load("""{"actions": [{"id": "h", "title": "H", "action": {"type": "http", "url": "https://x", "headers": {"Authorization": "Bearer abc"}}}]}""")
        assertTrue(r.issues.any { it.severity == Severity.WARNING && it.message.contains("{secret:NAME}") })
    }

    @Test
    fun modesAndDefaultMode() {
        val r = load("""{"defaultMode": "nope"}""")
        assertTrue(r.issues.any { it.path == "$.defaultMode" })
        assertEquals("daily", r.config.defaultMode)
        val coding = load(null).config.mode("coding")!!
        assertEquals(listOf("T3 Code", "Termux", "Obsidian"), coding.pins!!.map { it.label })
        assertNull(load(null).config.mode("daily")!!.pins)
    }

    @Test
    fun searchSectionValidation() {
        val r = load("""{"search": {"maxResults": 0, "jumps": {"?": "nowhere", "go": "dashboard"}, "frecencyHalfLifeDays": -1}}""")
        assertEquals(3, r.errors.size, r.issues.joinToString())
        assertEquals(8, r.config.search.maxResults)
        assertEquals(JumpTarget.DASHBOARD, r.config.search.jumps["go"])
    }

    @Test
    fun duplicateKeywordWarns() {
        val r = load("""{"actions": [
            {"id": "a", "title": "A", "keyword": "k", "action": "url:https://a/{query}"},
            {"id": "b", "title": "B", "keyword": "k", "action": "url:https://b/{query}"}]}""")
        assertTrue(r.issues.any { it.message.contains("keyword \"k\"") })
    }

    @Test
    fun neverThrowsOnFuzzedInput() {
        val base = Assets.defaultConfig
        val rnd = kotlin.random.Random(3)
        repeat(500) {
            val chars = base.toCharArray()
            repeat(1 + rnd.nextInt(5)) { chars[rnd.nextInt(chars.size)] = "{}[]\":,0a \\".random(rnd) }
            val r = ConfigLoader.load(base, String(chars))
            assertTrue(r.config.home.pins.isNotEmpty() || r.overrideApplied)
        }
    }
}

class LockscreenConfigTest {
    private fun load(override: String?) = ConfigLoader.load(Assets.defaultConfig, override)

    @Test
    fun defaultIsOffWithThePlannedValues() {
        val l = load(null).config.lockscreen
        assertEquals(io.github.akonan.tachyon.core.config.LockscreenConfig(), l)
        assertFalse(l.enabled)
        assertEquals(15, l.intervalMinutes)
        assertEquals(9 * 60, l.hoursFrom)
        assertEquals(23 * 60, l.hoursTo)
        assertEquals(io.github.akonan.tachyon.core.config.LockLayout.LOCK, l.layout)
        assertTrue(l.mono)
        assertNull(l.art)
        assertEquals(ConfigLoader.BUILTIN.lockscreen, l)
    }

    @Test
    fun sectionReplacesWholesaleAndParsesEveryKey() {
        val r = load(
            """{ "lockscreen": { "enabled": true, "onUnlock": false, "intervalMinutes": 30,
                 "hours": { "from": "22:30", "to": "01:00" }, "layout": "dashboard", "mono": false,
                 "art": "rings", "minBatteryPercent": 40, "bottomInset": 24, "settleMs": 3000, "stampRenderTime": true } }""",
        )
        assertEquals(emptyList<Any>(), r.issues)
        val l = r.config.lockscreen
        assertTrue(l.enabled); assertFalse(l.onUnlock)
        assertEquals(30, l.intervalMinutes)
        assertEquals(22 * 60 + 30, l.hoursFrom); assertEquals(60, l.hoursTo)
        assertEquals(io.github.akonan.tachyon.core.config.LockLayout.DASHBOARD, l.layout)
        assertFalse(l.mono); assertEquals("rings", l.art)
        assertEquals(40, l.minBatteryPercent); assertEquals(24, l.bottomInset); assertEquals(3000, l.settleMs)
        assertTrue(l.stampRenderTime)
        // Only the enabled flag given: everything else is the default.
        val only = load("""{ "lockscreen": { "enabled": true } }""").config.lockscreen
        assertEquals(io.github.akonan.tachyon.core.config.LockscreenConfig(enabled = true), only)
        assertEquals(0, load("""{ "lockscreen": { "enabled": true, "intervalMinutes": 0 } }""").config.lockscreen.intervalMinutes)
    }

    @Test
    fun badValuesFallBackAndKeepTheFeatureOff() {
        val r = load(
            """{ "lockscreen": { "enabled": true, "intervalMinutes": 3, "hours": { "from": "9", "to": "24:00" },
                 "layout": "poster", "art": "stars", "settleMs": -1, "whileAsleep": "sometimes" } }""",
        )
        val paths = r.errors.map { it.path }.toSet()
        for (p in listOf("intervalMinutes", "hours.from", "hours.to", "layout", "art", "settleMs", "whileAsleep", "enabled")) {
            assertTrue("$.lockscreen.$p" in paths, "missing error for $p in $paths")
        }
        val l = r.config.lockscreen
        assertFalse(l.enabled)
        assertEquals(15, l.intervalMinutes)
        assertEquals(9 * 60, l.hoursFrom); assertEquals(23 * 60, l.hoursTo)
        assertEquals(1500, l.settleMs)
        // Wrong shape: the whole section falls back to the default (off).
        assertFalse(load("""{ "lockscreen": true }""").config.lockscreen.enabled)
        assertTrue(load("""{ "lockscreen": true }""").errors.any { it.path == "$.lockscreen" })
    }

    @Test
    fun unknownKeysWarnAndLiveIsNotBuilt() {
        val r = load("""{ "lockscreen": { "enabled": true, "intervall": 5, "whileAsleep": "live" } }""")
        assertEquals(emptyList<Any>(), r.errors)
        assertTrue(r.issues.any { it.path == "$.lockscreen.intervall" && it.severity == Severity.WARNING })
        assertTrue(r.issues.any { it.path == "$.lockscreen.whileAsleep" && it.severity == Severity.WARNING })
        assertEquals("off", r.config.lockscreen.whileAsleep)
        assertTrue(r.config.lockscreen.enabled)
    }
}
