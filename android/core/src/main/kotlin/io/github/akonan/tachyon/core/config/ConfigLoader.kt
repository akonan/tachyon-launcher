package io.github.akonan.tachyon.core.config

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.json.JsonObject
import io.github.akonan.tachyon.core.json.JsonParseException
import io.github.akonan.tachyon.core.json.JsonValue

/** Result of loading config: always a usable [config], plus every problem found. */
data class ConfigLoadResult(
    val config: LauncherConfig,
    val issues: List<ConfigIssue>,
    /** True when the user override file was applied (possibly partially). */
    val overrideApplied: Boolean,
    /** Merged raw JSON (default sections replaced by override sections), for editing UIs. */
    val raw: JsonObject?,
) {
    val errors get() = issues.filter { it.severity == Severity.ERROR }
    val hasErrors get() = issues.any { it.severity == Severity.ERROR }
}

/**
 * Loads config in three layers, never throwing:
 * 1. [BUILTIN] - a minimal config compiled into code (last resort).
 * 2. The bundled default (assets/default-config.json). Its sections replace BUILTIN's.
 * 3. The user override (external files dir, pushed with adb). Each **top-level key** present
 *    in the override replaces the default's section wholesale; absent keys keep the default.
 *    A JSON syntax error in the override discards it entirely (with an error issue);
 *    a bad value inside a section falls back for that entry/section only.
 */
object ConfigLoader {

    fun load(defaultJson: String?, overrideJson: String?): ConfigLoadResult {
        val issues = ArrayList<ConfigIssue>()
        var base = BUILTIN
        var raw: JsonObject? = null

        if (defaultJson != null) {
            val parsed = parseRoot(defaultJson, "default config", issues)
            if (parsed != null) {
                val (cfg, iss) = safeParse(parsed, BUILTIN, issues)
                issues.addAll(iss.map { it.copy(path = "default:" + it.path) })
                if (cfg != null) { base = cfg; raw = parsed }
            }
        }
        if (overrideJson == null || overrideJson.isBlank()) {
            return ConfigLoadResult(base, issues, false, raw)
        }
        val override = parseRoot(overrideJson, "user config", issues)
            ?: return ConfigLoadResult(base, issues, false, raw)
        // The override is parsed with the default as fallback so missing/broken sections keep defaults.
        val (cfg, iss) = safeParse(override, base, issues)
        issues.addAll(iss)
        val merged = LinkedHashMap(raw?.members ?: linkedMapOf())
        merged.putAll(override.members)
        return ConfigLoadResult(cfg ?: base, issues, cfg != null, JsonObject(merged))
    }

    private fun parseRoot(text: String, what: String, issues: MutableList<ConfigIssue>): JsonObject? {
        val v: JsonValue = try {
            Json.parse(text)
        } catch (e: JsonParseException) {
            issues.add(ConfigIssue("$", "$what is not valid JSON: ${e.message}; ignoring it"))
            return null
        }
        val o = v.asObject
        if (o == null) issues.add(ConfigIssue("$", "$what must be a JSON object, got ${v.typeName}; ignoring it"))
        return o
    }

    private fun safeParse(o: JsonObject, fallback: LauncherConfig, issues: MutableList<ConfigIssue>): Pair<LauncherConfig?, List<ConfigIssue>> =
        try {
            ConfigParser(fallback).parse(o)
        } catch (e: Exception) {
            // Defensive: the parser is written not to throw, but a launcher must never crash on config.
            issues.add(ConfigIssue("$", "internal error while reading config: ${e.javaClass.simpleName}: ${e.message}"))
            null to emptyList()
        }

    /** Minimal safe configuration used if even the bundled default is unreadable. */
    val BUILTIN: LauncherConfig = LauncherConfig(
        version = 1,
        home = HomeConfig(
            showDate = true, showClock = true, showBattery = true, showStatusBar = false,
            alignment = Alignment.LEFT, bold = true, dateFormat = "EEE d MMMM", clock24h = true,
            hint = "Swipe up or tap to search", pins = emptyList(),
        ),
        search = SearchConfig(
            autoShowKeyboard = true, maxResults = 8, showRecents = true, recentCount = 6,
            includeShortcuts = true, hidden = emptySet(),
            jumps = linkedMapOf(">" to JumpTarget.COMMANDS, "mode" to JumpTarget.MODES, "dash" to JumpTarget.DASHBOARD),
            frecencyHalfLifeDays = 7.0, calculator = true,
        ),
        gestures = linkedMapOf(Gesture.SWIPE_UP to Action.Builtin(BuiltinCommand.OPEN_SEARCH)),
        keys = linkedMapOf(
            HardwareKey.VOLUME_UP to Action.Builtin(BuiltinCommand.SELECT_PREVIOUS),
            HardwareKey.VOLUME_DOWN to Action.Builtin(BuiltinCommand.SELECT_NEXT),
            HardwareKey.SMART_KEY to Action.Builtin(BuiltinCommand.RUN_SELECTED),
            HardwareKey.SMART_KEY_LONG to Action.Builtin(BuiltinCommand.OPEN_ACTIONS),
        ),
        modes = emptyList(), defaultMode = null, actions = emptyList(), commands = emptyList(),
        builtinCommands = true, settings = true,
        dashboard = DashboardConfig("days to go", null, emptyList(), "", "none", null),
    )
}
