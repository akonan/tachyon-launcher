package io.github.akonan.tachyon.core.config

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.json.JsonArray
import io.github.akonan.tachyon.core.json.JsonObject
import io.github.akonan.tachyon.core.json.JsonParseException
import io.github.akonan.tachyon.core.json.JsonString
import io.github.akonan.tachyon.core.json.JsonValue
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.SearchItem

/**
 * Edits the user override (`config.json`) for in-app changes: Pin to home / Unpin, Hide from
 * search / Show, dashboard art. Pure text -> text so it is unit-testable and the app only does
 * the atomic file write.
 *
 * Because the override replaces whole top-level sections, an edit copies the *effective*
 * section (from the merged raw config) into the override and changes it there. Other override
 * sections and their key order are kept; output is always 2-space indented JSON with a final
 * newline, so repeated edits produce stable, diffable files. A user file that is not valid
 * JSON is never overwritten (the edit is refused instead).
 */
object ConfigEditor {

    sealed class Result {
        /** New override file content and a one-line status. */
        data class Changed(val text: String, val message: String) : Result()
        /** Nothing to do (already pinned, ...). */
        data class Unchanged(val message: String) : Result()
        data class Refused(val message: String) : Result()
    }

    /** Pin [label]/[pkg] to Home (the active mode's list when that mode has its own pins). */
    fun pin(override: String?, merged: JsonObject?, activeModeId: String?, label: String, pkg: String?): Result =
        editPins(override, merged, activeModeId) { pins ->
            if (pins.any { matches(it, label, pkg) }) return@editPins null
            val o = linkedMapOf<String, JsonValue>("label" to JsonString(label))
            if (pkg != null) o["package"] = JsonString(pkg)
            pins + JsonObject(o)
        }.let { relabel(it, "Pinned $label to Home", "$label is already on Home") }

    fun unpin(override: String?, merged: JsonObject?, activeModeId: String?, label: String, pkg: String?): Result =
        editPins(override, merged, activeModeId) { pins ->
            val next = pins.filterNot { matches(it, label, pkg) }
            if (next.size == pins.size) null else next
        }.let { relabel(it, "Removed $label from Home", "$label is not on Home") }

    /**
     * Pin something that is not an app: `{ "label": ..., "action": ... }`. [action] is the
     * action's JSON form (see [pinActionFor]). A pin with the same label is not added twice.
     * [unpin] with a null package removes it again.
     */
    fun pinAction(override: String?, merged: JsonObject?, activeModeId: String?, label: String, action: JsonObject): Result =
        editPins(override, merged, activeModeId) { pins ->
            if (pins.any { matches(it, label, null) }) return@editPins null
            pins + JsonObject(linkedMapOf("label" to JsonString(label), "action" to action))
        }.let { relabel(it, "Pinned $label to Home", "$label is already on Home") }

    /**
     * The JSON action a Home pin needs to run [item] again, or null when the item cannot be
     * pinned this way. App shortcuts become `launchShortcut` (by package and id); custom actions
     * and custom commands become a `ref` to their id, so later edits to the action apply to the pin.
     */
    fun pinActionFor(item: SearchItem): JsonObject? {
        val a = item.action
        return when {
            item.kind == ItemKind.SHORTCUT && a is Action.LaunchShortcut && a.packageName != null && item.userSerial == 0L ->
                JsonObject(linkedMapOf("type" to JsonString("launchShortcut"), "package" to JsonString(a.packageName), "shortcutId" to JsonString(a.shortcutId)))
            item.kind == ItemKind.ACTION && item.id.startsWith("action:") -> ref(item.id.substring(7))
            item.kind == ItemKind.COMMAND && a !is Action.Builtin && item.id.startsWith("cmd:") -> ref(item.id.substring(4))
            else -> null
        }
    }

    private fun ref(id: String) = JsonObject(linkedMapOf<String, JsonValue>("type" to JsonString("ref"), "id" to JsonString(id)))

    /** Set `home.theme` (light | dark | system). */
    fun setTheme(override: String?, merged: JsonObject?, theme: Theme): Result =
        editSection(override, merged, "home") { home ->
            if ((home["theme"] as? JsonString)?.value == theme.id) null else home.with("theme", JsonString(theme.id))
        }.let { relabel(it, "Theme: ${theme.id.replaceFirstChar { c -> c.uppercase() }}", "Theme unchanged") }

    /** Add [key] (a package or item id) to `search.hidden`. */
    fun hide(override: String?, merged: JsonObject?, key: String, title: String): Result =
        editSection(override, merged, "search") { search ->
            val hidden = (search["hidden"] as? JsonArray)?.items ?: emptyList()
            if (hidden.any { (it as? JsonString)?.value == key }) return@editSection null
            search.with("hidden", JsonArray(hidden + JsonString(key)))
        }.let { relabel(it, "Hid $title from search", "$title is already hidden") }

    fun unhide(override: String?, merged: JsonObject?, key: String, title: String): Result =
        editSection(override, merged, "search") { search ->
            val hidden = (search["hidden"] as? JsonArray)?.items ?: return@editSection null
            val next = hidden.filterNot { (it as? JsonString)?.value == key }
            if (next.size == hidden.size) null else search.with("hidden", JsonArray(next))
        }.let { relabel(it, "$title is shown in search again", "$title is not hidden") }

    /** Set `dashboard.art` (none | rings | waves | dots). */
    fun setDashboardArt(override: String?, merged: JsonObject?, art: String): Result =
        editSection(override, merged, "dashboard") { d ->
            if ((d["art"] as? JsonString)?.value == art) null else d.with("art", JsonString(art))
        }.let { relabel(it, "Dashboard art: ${art.replaceFirstChar { c -> c.uppercase() }}", "Dashboard art unchanged") }

    /** A starting override for "Edit config" when none exists: the effective config, pretty-printed. */
    fun starter(merged: JsonObject?): String =
        format(merged ?: JsonObject(linkedMapOf("version" to io.github.akonan.tachyon.core.json.JsonNumber(1.0))))

    /**
     * Stable pretty-printing: 2-space indent, and any object/array whose one-line form fits in
     * [LINE] columns stays on one line (`{ "label": "YouTube", "package": "..." }`), matching the
     * style of the bundled default config. Same input, same bytes.
     */
    fun format(o: JsonObject): String = StringBuilder().also { write(it, o, 0) }.append('\n').toString()

    private const val LINE = 100

    private fun oneLine(v: JsonValue): String = when (v) {
        is JsonObject -> if (v.members.isEmpty()) "{}" else v.members.entries.joinToString(", ", "{ ", " }") { (k, x) -> Json.quote(k) + ": " + oneLine(x) }
        is JsonArray -> if (v.items.isEmpty()) "[]" else v.items.joinToString(", ", "[ ", " ]") { oneLine(it) }
        else -> Json.stringify(v)
    }

    private fun write(sb: StringBuilder, v: JsonValue, depth: Int) {
        if (v !is JsonObject && v !is JsonArray) { sb.append(Json.stringify(v)); return }
        if (depth > 0) {
            val flat = oneLine(v)
            if (flat.length + depth * 2 + 24 <= LINE) { sb.append(flat); return }
        }
        val pad = "  ".repeat(depth + 1)
        if (v is JsonObject) {
            sb.append('{')
            var first = true
            for ((k, x) in v.members) {
                if (!first) sb.append(',')
                first = false
                sb.append('\n').append(pad).append(Json.quote(k)).append(": ")
                write(sb, x, depth + 1)
            }
            sb.append('\n').append("  ".repeat(depth)).append('}')
        } else if (v is JsonArray) {
            sb.append('[')
            v.items.forEachIndexed { i, x ->
                if (i > 0) sb.append(',')
                sb.append('\n').append(pad)
                write(sb, x, depth + 1)
            }
            sb.append('\n').append("  ".repeat(depth)).append(']')
        }
    }

    // ------------------------------------------------------------------ internals

    private fun relabel(r: Result, changed: String, unchanged: String): Result = when (r) {
        is Result.Changed -> r.copy(message = changed)
        is Result.Unchanged -> Result.Unchanged(unchanged)
        is Result.Refused -> r
    }

    private fun matches(v: JsonValue, label: String, pkg: String?): Boolean {
        val o = v as? JsonObject ?: return false
        val p = (o["package"] as? JsonString)?.value
        if (pkg != null && p != null) return p == pkg
        val l = (o["label"] as? JsonString)?.value ?: return false
        return l.equals(label, ignoreCase = true)
    }

    private inline fun editPins(
        override: String?, merged: JsonObject?, activeModeId: String?,
        change: (List<JsonValue>) -> List<JsonValue>?,
    ): Result {
        // The active mode's own pin list wins over home.pins (same rule as LauncherEngine.homePins).
        val modes = merged?.get("modes") as? JsonArray
        val modeIndex = modes?.items?.indexOfFirst { m ->
            val o = m as? JsonObject
            o != null && (o["id"] as? JsonString)?.value == activeModeId && o["pins"] is JsonArray
        } ?: -1
        if (activeModeId != null && modes != null && modeIndex >= 0) {
            return editSectionValue(override, merged, "modes") { cur ->
                val arr = cur as? JsonArray ?: return@editSectionValue null
                val mode = arr.items[modeIndex] as JsonObject
                val next = change((mode["pins"] as JsonArray).items) ?: return@editSectionValue null
                JsonArray(arr.items.toMutableList().also { it[modeIndex] = mode.with("pins", JsonArray(next)) })
            }
        }
        return editSection(override, merged, "home") { home ->
            val pins = (home["pins"] as? JsonArray)?.items ?: emptyList()
            val next = change(pins) ?: return@editSection null
            home.with("pins", JsonArray(next))
        }
    }

    private inline fun editSection(override: String?, merged: JsonObject?, key: String, change: (JsonObject) -> JsonObject?): Result =
        editSectionValue(override, merged, key) { v -> change(v as? JsonObject ?: JsonObject(linkedMapOf())) }

    private inline fun editSectionValue(override: String?, merged: JsonObject?, key: String, change: (JsonValue?) -> JsonValue?): Result {
        val root: JsonObject = if (override.isNullOrBlank()) {
            JsonObject(linkedMapOf("version" to io.github.akonan.tachyon.core.json.JsonNumber(1.0)))
        } else {
            val v = try {
                Json.parse(override)
            } catch (e: JsonParseException) {
                return Result.Refused("config.json has a syntax error (line ${e.line}); fix it first")
            }
            v as? JsonObject ?: return Result.Refused("config.json is not a JSON object; fix it first")
        }
        // Effective section: the override's own section if present, else the merged (default) one.
        val current = root[key] ?: merged?.get(key)
        val next = change(current) ?: return Result.Unchanged("")
        return Result.Changed(format(root.with(key, next)), "")
    }

    private fun JsonObject.with(key: String, value: JsonValue): JsonObject {
        val m = LinkedHashMap(members)
        m[key] = value
        return JsonObject(m)
    }
}
