package io.github.akonan.tachyon.core.catalog

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.config.LauncherConfig
import io.github.akonan.tachyon.core.config.SettingsCatalog
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.SearchItem

/** Builds the searchable item list from installed apps, shortcuts, settings and config. */
object CatalogBuilder {

    /** Built-in commands listed under ">" (selection-only builtins live in the Actions screen). */
    val BUILTIN_COMMANDS: List<Pair<BuiltinCommand, List<String>>> = listOf(
        // Device commands first, in the 04-commands order (rank breaks ties for an empty ">").
        BuiltinCommand.FULL_REFRESH to listOf("refresh", "ghost", "clear"),
        BuiltinCommand.REFRESH_MODE to listOf("eink", "epd", "speed"),
        BuiltinCommand.FRONT_LIGHT to listOf("light", "brightness", "frontlight"),
        BuiltinCommand.WIFI to listOf("wifi", "internet"),
        BuiltinCommand.BLUETOOTH to listOf("bt"),
        BuiltinCommand.TIMER to listOf("countdown", "alarm"),
        BuiltinCommand.LOCK_SCREEN to listOf("sleep", "lock"),
        BuiltinCommand.THEME to listOf("dark", "light", "inverse", "colors", "colours", "night"),
        BuiltinCommand.RELOAD_CONFIG to listOf("config"),
        BuiltinCommand.EDIT_CONFIG to listOf("config", "json", "settings file"),
        BuiltinCommand.SHOW_CONFIG_ERRORS to listOf("errors"),
        BuiltinCommand.ALL_APPS to listOf("app drawer", "app list", "apps"),
        BuiltinCommand.OPEN_MODES to listOf("modes"),
        BuiltinCommand.OPEN_DASHBOARD to listOf("dashboard", "stats"),
        BuiltinCommand.EXPAND_NOTIFICATIONS to listOf("notifications"),
        BuiltinCommand.EXPAND_QUICK_SETTINGS to listOf("quick settings", "toggles"),
        BuiltinCommand.RECENT_APPS to listOf("recents", "overview"),
        BuiltinCommand.REINDEX_APPS to listOf("rescan"),
        BuiltinCommand.CLEAR_HISTORY to listOf("frecency"),
        BuiltinCommand.KEY_TESTER to listOf("keys", "smart key"),
        BuiltinCommand.PERF_STATS to listOf("perf", "latency"),
        BuiltinCommand.EXPORT_PERF_LOG to listOf("perf log", "performance log", "latency csv"),
        BuiltinCommand.UPDATE_LOCK_SCREEN to listOf("screensaver", "sleep screen", "lock image", "dashboard image"),
        BuiltinCommand.RESTORE_BOOX_SCREENSAVER to listOf("boox screensaver", "sleep screen", "default screensaver"),
    )

    fun build(
        config: LauncherConfig,
        apps: List<AppEntry>,
        shortcuts: List<ShortcutEntry>,
    ): List<SearchItem> {
        val hidden = config.search.hidden
        val out = ArrayList<SearchItem>(apps.size + shortcuts.size + 128)
        val labelByPackage = HashMap<String, String>()
        for (a in apps) {
            labelByPackage.putIfAbsent(a.packageName, a.label)
            val id = appId(a)
            if (a.packageName in hidden || id in hidden) continue
            out.add(
                SearchItem(
                    id = id, kind = ItemKind.APP, title = a.label,
                    action = Action.LaunchApp(a.packageName, a.label, a.activityName),
                    packageName = a.packageName, userSerial = a.userSerial,
                ),
            )
        }
        if (config.search.includeShortcuts) {
            for (s in shortcuts) {
                val id = "sc:${s.packageName}/${s.shortcutId}"
                if (s.packageName in hidden || id in hidden) continue
                val app = labelByPackage[s.packageName] ?: continue
                out.add(
                    SearchItem(
                        id = id, kind = ItemKind.SHORTCUT, title = "$app: ${s.shortLabel}",
                        subtitle = s.longLabel,
                        action = Action.LaunchShortcut(s.packageName, app, s.shortcutId),
                        packageName = s.packageName, userSerial = s.userSerial,
                    ),
                )
            }
        }
        if (config.settings) {
            for (e in SettingsCatalog.entries) {
                val id = "setting:${e.id}"
                if (id in hidden) continue
                out.add(SearchItem(id, ItemKind.SETTING, e.title, Action.OpenSettings(e.id, e.intentAction), aliases = e.aliases))
            }
        }
        if (config.builtinCommands) {
            for ((cmd, aliases) in BUILTIN_COMMANDS) {
                val id = "cmd:${cmd.id}"
                if (id in hidden) continue
                out.add(SearchItem(id, ItemKind.COMMAND, cmd.title, Action.Builtin(cmd), aliases = aliases))
            }
        }
        for (c in config.commands) {
            if (c.hidden) continue
            out.add(SearchItem("cmd:${c.id}", ItemKind.COMMAND, c.title, c.action, c.subtitle, c.aliases, c.keyword))
        }
        for (a in config.actions) {
            if (a.hidden) continue
            out.add(SearchItem("action:${a.id}", ItemKind.ACTION, a.title, a.action, a.subtitle, a.aliases, a.keyword))
        }
        for (m in config.modes) {
            out.add(SearchItem("mode:${m.id}", ItemKind.MODE, m.name, Action.SwitchMode(m.id), aliases = listOf("mode ${m.id}")))
        }
        return out
    }

    fun appId(a: AppEntry) = if (a.userSerial == 0L) "app:${a.packageName}/${a.activityName}" else "app:${a.packageName}/${a.activityName}@${a.userSerial}"
}
