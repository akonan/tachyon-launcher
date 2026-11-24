package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.config.ConfigEditor
import io.github.akonan.tachyon.core.config.ConfigEditor.Result
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.Severity
import io.github.akonan.tachyon.core.config.Theme
import io.github.akonan.tachyon.core.config.VolumeKeys
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.json.JsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConfigEditorTest {

    private fun merged(override: String?) = ConfigLoader.load(Assets.defaultConfig, override).raw

    private fun apply(override: String?, edit: (String?, JsonObject?) -> Result): String {
        val r = edit(override, merged(override))
        assertTrue(r is Result.Changed, r.toString())
        return (r as Result.Changed).text
    }

    private fun pinsOf(override: String?, mode: String? = null): List<String> {
        val r = ConfigLoader.load(Assets.defaultConfig, override)
        assertEquals(emptyList<Any>(), r.issues.filter { it.severity == Severity.ERROR })
        val c = r.config
        val pins = (if (mode != null) c.mode(mode)?.pins else null) ?: c.home.pins
        return pins.map { it.label!! }
    }

    @Test
    fun pinAppendsToHomeAndUnpinRemoves() {
        val t1 = apply(null) { o, m -> ConfigEditor.pin(o, m, "daily", "Settings", "com.android.settings") }
        assertEquals(listOf("YouTube", "T3 Code", "1Password", "Moshi", "Obsidian", "Tailscale", "Wispr Flow", "Settings"), pinsOf(t1))
        // Only the edited section is copied into the override.
        assertEquals(listOf("version", "home"), (Json.parse(t1) as JsonObject).keys.toList())
        assertTrue(t1.endsWith("}\n"))
        // Short objects stay on one line, like the bundled default config.
        assertTrue(t1.contains("""      { "label": "Settings", "package": "com.android.settings" }"""), t1)
        // Pinning again is a no-op.
        assertTrue(ConfigEditor.pin(t1, merged(t1), "daily", "Settings", "com.android.settings") is Result.Unchanged)
        val t2 = apply(t1) { o, m -> ConfigEditor.unpin(o, m, "daily", "Settings", "com.android.settings") }
        assertEquals(7, pinsOf(t2).size)
        // Unpin a default pin matched by label only (no package in config).
        val t3 = apply(t2) { o, m -> ConfigEditor.unpin(o, m, "daily", "Moshi", "com.example.moshi") }
        assertEquals(listOf("YouTube", "T3 Code", "1Password", "Obsidian", "Tailscale", "Wispr Flow"), pinsOf(t3))
    }

    @Test
    fun pinGoesToActiveModeWhenItHasPins() {
        val t = apply(null) { o, m -> ConfigEditor.pin(o, m, "coding", "Settings", "com.android.settings") }
        assertEquals(listOf("T3 Code", "Termux", "Obsidian", "Settings"), pinsOf(t, "coding"))
        assertEquals(7, pinsOf(t).size)
    }

    @Test
    fun keepsOtherOverrideSectionsAndOrder() {
        val user = """{ "version": 1, "dashboard": { "remember": "Ship it" }, "search": { "maxResults": 5 } }"""
        val t = apply(user) { o, m -> ConfigEditor.hide(o, m, "com.android.chrome", "Chrome") }
        val root = Json.parse(t) as JsonObject
        assertEquals(listOf("version", "dashboard", "search"), root.keys.toList())
        val c = ConfigLoader.load(Assets.defaultConfig, t).config
        assertEquals(setOf("com.android.chrome"), c.search.hidden) // the user's own search section is the base
        assertEquals(5, c.search.maxResults)
        assertEquals("Ship it", c.dashboard.remember)
        // Stable: the same edit sequence on the same input gives byte-identical output.
        assertEquals(t, apply(user) { o, m -> ConfigEditor.hide(o, m, "com.android.chrome", "Chrome") })
        val back = apply(t) { o, m -> ConfigEditor.unhide(o, m, "com.android.chrome", "Chrome") }
        assertEquals(emptySet<String>(), ConfigLoader.load(Assets.defaultConfig, back).config.search.hidden)
    }

    @Test
    fun hideFromDefaultSearchKeepsDefaultHiddenEntries() {
        val t = apply(null) { o, m -> ConfigEditor.hide(o, m, "com.android.chrome", "Chrome") }
        assertEquals(setOf("io.github.akonan.tachyon", "com.android.chrome"), ConfigLoader.load(Assets.defaultConfig, t).config.search.hidden)
    }

    @Test
    fun refusesToOverwriteBrokenUserFile() {
        val r = ConfigEditor.pin("{ broken", merged(null), "daily", "X", null)
        assertTrue(r is Result.Refused, r.toString())
    }

    @Test
    fun dashboardArt() {
        val t = apply(null) { o, m -> ConfigEditor.setDashboardArt(o, m, "rings") }
        val c = ConfigLoader.load(Assets.defaultConfig, t).config
        assertEquals("rings", c.dashboard.art)
        assertEquals("days to the new year", c.dashboard.countdownLabel)
    }

    @Test
    fun keyCodesAndModeSettingsParse() {
        val r = ConfigLoader.load(
            Assets.defaultConfig,
            """{ "keys": { "volumeUp": "builtin:selectPrevious", "smartKeyCodes": [287], "code:131": "builtin:openDashboard", "code:x": "none" } }""",
        )
        assertEquals(setOf(287), r.config.smartKeyCodes)
        assertEquals(io.github.akonan.tachyon.core.action.Action.Builtin(io.github.akonan.tachyon.core.action.BuiltinCommand.OPEN_DASHBOARD), r.config.keyCodes[131])
        assertEquals(1, r.issues.count { it.path == "$.keys.code:x" })
        val ev = r.config.mode("evening")!!
        assertEquals(listOf("refresh" to "hd", "frontLight" to "30", "wifi" to "off", "notifications" to "silent"), ev.settings)
    }

    @Test
    fun pinsAnAppShortcutAsAnActionAndUnpinsItByLabel() {
        val item = SearchItem(
            "sc:com.Slack/dailies", ItemKind.SHORTCUT, "Slack: #dailies",
            Action.LaunchShortcut("com.Slack", "Slack", "dailies"), packageName = "com.Slack",
        )
        val action = ConfigEditor.pinActionFor(item)!!
        val t1 = apply(null) { o, m -> ConfigEditor.pinAction(o, m, "daily", item.title, action) }
        val pins = ConfigLoader.load(Assets.defaultConfig, t1).config.home.pins
        assertEquals("Slack: #dailies", pins.last().label)
        assertEquals(Action.LaunchShortcut("com.Slack", null, "dailies"), pins.last().action)
        assertEquals(8, pinsOf(t1).size)
        // Not twice.
        assertTrue(ConfigEditor.pinAction(t1, merged(t1), "daily", item.title, action) is Result.Unchanged)
        // Unpinning the Slack app (by package) must not remove its shortcut pin, and vice versa.
        assertTrue(ConfigEditor.unpin(t1, merged(t1), "daily", "Slack", "com.Slack") is Result.Unchanged)
        val t2 = apply(t1) { o, m -> ConfigEditor.unpin(o, m, "daily", "Slack: #dailies", null) }
        assertEquals(7, pinsOf(t2).size)
    }

    @Test
    fun pinActionForCoversCustomActionsButNotAppsOrBuiltins() {
        val custom = SearchItem("action:note", ItemKind.ACTION, "New note", Action.None)
        assertEquals("""{"type":"ref","id":"note"}""", Json.stringify(ConfigEditor.pinActionFor(custom)!!))
        val app = SearchItem("app:com.x/.Main", ItemKind.APP, "X", Action.LaunchApp("com.x", "X"), packageName = "com.x")
        assertEquals(null, ConfigEditor.pinActionFor(app))
        val builtin = SearchItem("cmd:wifi", ItemKind.COMMAND, "Wi-Fi", Action.Builtin(BuiltinCommand.WIFI))
        assertEquals(null, ConfigEditor.pinActionFor(builtin))
        // A work-profile shortcut cannot be named in the config yet.
        val work = SearchItem("sc:com.x/a", ItemKind.SHORTCUT, "X: A", Action.LaunchShortcut("com.x", "X", "a"), packageName = "com.x", userSerial = 10)
        assertEquals(null, ConfigEditor.pinActionFor(work))
    }

    @Test
    fun themeIsParsedAndSetInTheOverride() {
        assertEquals(Theme.LIGHT, ConfigLoader.load(Assets.defaultConfig, null).config.home.theme)
        val t1 = apply(null) { o, m -> ConfigEditor.setTheme(o, m, Theme.DARK) }
        val r = ConfigLoader.load(Assets.defaultConfig, t1)
        assertEquals(Theme.DARK, r.config.home.theme)
        assertEquals(7, r.config.home.pins.size) // the copied home section keeps the pins
        assertTrue(ConfigEditor.setTheme(t1, merged(t1), Theme.DARK) is Result.Unchanged)
        val bad = ConfigLoader.load(Assets.defaultConfig, """{ "home": { "theme": "sepia" } }""")
        assertEquals(Theme.LIGHT, bad.config.home.theme)
        assertTrue(bad.issues.any { it.severity == Severity.ERROR && "theme" in it.toString() })
    }

    @Test
    fun volumeKeysIsParsedWithAutoAsDefault() {
        val d = ConfigLoader.load(Assets.defaultConfig, null)
        assertEquals(VolumeKeys.AUTO, d.config.home.volumeKeys)
        for (m in VolumeKeys.entries) {
            val r = ConfigLoader.load(Assets.defaultConfig, """{ "home": { "volumeKeys": "${m.id}" } }""")
            assertEquals(m, r.config.home.volumeKeys)
            assertTrue(r.issues.none { "volumeKeys" in it.toString() })
        }
        assertEquals(VolumeKeys.SELECT, ConfigLoader.load(Assets.defaultConfig, """{ "home": { "volumeKeys": "Select" } }""").config.home.volumeKeys)
        for (bad in listOf("\"loud\"", "true")) {
            val r = ConfigLoader.load(Assets.defaultConfig, """{ "home": { "volumeKeys": $bad, "theme": "dark" } }""")
            assertEquals(VolumeKeys.AUTO, r.config.home.volumeKeys)
            assertEquals(Theme.DARK, r.config.home.theme) // the rest of the section still applies
            assertTrue(r.issues.any { it.severity == Severity.ERROR && it.path == "$.home.volumeKeys" })
        }
    }
}
