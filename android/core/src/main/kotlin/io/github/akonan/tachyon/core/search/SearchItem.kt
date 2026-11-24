package io.github.akonan.tachyon.core.search

import io.github.akonan.tachyon.core.action.Action

/** Kinds of searchable rows. [label] is the type label shown on the right of a row. */
enum class ItemKind(val label: String, val bit: Int, internal val bonus: Int) {
    APP("App", 1, 20000),
    SHORTCUT("Action", 2, 8000),
    ACTION("Action", 4, 8000),
    COMMAND("Command", 8, 6000),
    SETTING("Setting", 16, 4000),
    MODE("Mode", 32, 4000);

    companion object {
        const val ALL = 63
        fun mask(vararg kinds: ItemKind) = kinds.fold(0) { m, k -> m or k.bit }
    }
}

/**
 * A searchable row. [id] is stable across reindexing (used for frecency): `app:pkg/activity`,
 * `sc:pkg/shortcutId`, `setting:wifi`, `cmd:reloadConfig`, `action:<id>`, `mode:<id>`.
 */
class SearchItem(
    val id: String,
    val kind: ItemKind,
    /** Display title, e.g. "Obsidian" or "Obsidian: New note". */
    val title: String,
    /** Default action run on tap / smart key. */
    val action: Action,
    val subtitle: String? = null,
    /** Extra terms matched with top priority (exact) or prefix priority. */
    val aliases: List<String> = emptyList(),
    /** Query keyword ("g") making the rest of the query the {query} argument. */
    val keyword: String? = null,
    /** Package this row belongs to (apps/shortcuts) for App info / Uninstall / pin. */
    val packageName: String? = null,
    val userSerial: Long = 0,
) {
    override fun toString() = "$kind($title)"
}
