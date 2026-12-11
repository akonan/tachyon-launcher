package io.github.akonan.tachyon.core.action

import io.github.akonan.tachyon.core.template.Template

/**
 * Everything the launcher can do, as data. Parsed from config (see ConfigParser) or created by
 * the catalog for apps/shortcuts/settings. Platform effects are delegated to
 * [io.github.akonan.tachyon.core.platform.ActionExecutor]; composition (sequences, references,
 * mode switches, templating, secrets, calculator) is handled in core by [ActionRunner].
 *
 * To add a new action type: add a subclass here, parse it in ConfigParser.parseAction (and
 * stringify in ActionJson if it must round-trip), handle it in ActionRunner.run, and if it has
 * a platform effect add a method to ActionExecutor. See docs/architecture.md.
 */
sealed class Action {
    /** Short machine name, identical to the JSON "type". */
    abstract val type: String

    /** True when the action consumes the `{query}` argument (keyword actions). */
    open val usesQuery: Boolean get() = false

    /**
     * Launch an app. Resolution order: [packageName] (+ optional [activity]), then [label]
     * (case-insensitive, diacritic-insensitive, exact) against installed apps at index time.
     */
    data class LaunchApp(val packageName: String?, val label: String?, val activity: String? = null) : Action() {
        override val type get() = "launchApp"
    }

    /** Launch an app shortcut published via LauncherApps (pinned or dynamic/manifest). */
    data class LaunchShortcut(val packageName: String?, val appLabel: String?, val shortcutId: String) : Action() {
        override val type get() = "launchShortcut"
    }

    /** Open a URL or deep link (ACTION_VIEW). [packageName] optionally forces the handler. */
    data class OpenUrl(val url: Template, val packageName: String? = null) : Action() {
        override val type get() = "openUrl"
        override val usesQuery get() = url.usesQuery
    }

    /** Fully specified Android intent. */
    data class RawIntent(
        val action: String?,
        val data: Template?,
        val mimeType: String?,
        val packageName: String?,
        val className: String?,
        val categories: List<String>,
        val extras: Map<String, ExtraValue>,
        val flags: List<String>,
        val target: IntentTarget,
    ) : Action() {
        override val type get() = "intent"
        override val usesQuery get() = data?.usesQuery == true || extras.values.any { it is ExtraValue.Str && it.value.usesQuery }
    }

    /** Evaluate an expression (or `{query}`) and copy the formatted result. */
    data class Calculate(val expression: Template) : Action() {
        override val type get() = "calculate"
        override val usesQuery get() = expression.usesQuery
    }

    /** HTTP request / webhook. Runs asynchronously on the platform side. */
    data class Http(
        val method: String,
        val url: Template,
        val headers: Map<String, Template>,
        val body: Template?,
        val contentType: String?,
        val timeoutMs: Int,
        /** Show the response body (first line, truncated) as a message. */
        val showResponse: Boolean,
        /** Message shown immediately after sending, e.g. "Sent to agent". */
        val successMessage: String?,
    ) : Action() {
        override val type get() = "http"
        override val usesQuery get() = url.usesQuery || body?.usesQuery == true || headers.values.any { it.usesQuery }
        val secretNames: List<String>
            get() = url.secretNames + (body?.secretNames ?: emptyList()) + headers.values.flatMap { it.secretNames }
    }

    /** Open a system settings screen. [panel] is a SettingsCatalog id ("wifi") or an intent action. */
    data class OpenSettings(val panel: String, val intentAction: String) : Action() {
        override val type get() = "settings"
    }

    /** A built-in launcher command. */
    data class Builtin(val command: BuiltinCommand, val argument: String? = null) : Action() {
        override val type get() = "builtin"
    }

    /** Switch to a mode by id. */
    data class SwitchMode(val modeId: String) : Action() {
        override val type get() = "switchMode"
    }

    /** Run actions in order. Stops at the first error when [stopOnError]. */
    data class Sequence(val actions: List<Action>, val stopOnError: Boolean = true) : Action() {
        override val type get() = "sequence"
        override val usesQuery get() = actions.any { it.usesQuery }
    }

    /** Reference to a named custom action (resolved by id at run time; cycles rejected at load). */
    data class Ref(val id: String) : Action() {
        override val type get() = "ref"
    }

    /** Copy a (templated) text to the clipboard. */
    data class Copy(val text: Template) : Action() {
        override val type get() = "copy"
        override val usesQuery get() = text.usesQuery
    }

    /** Show a short message (toast-like, e-ink friendly). */
    data class Message(val text: Template) : Action() {
        override val type get() = "message"
        override val usesQuery get() = text.usesQuery
    }

    /** Explicitly do nothing (e.g. disable a gesture). */
    data object None : Action() {
        override val type get() = "none"
    }
}

enum class IntentTarget { ACTIVITY, BROADCAST, SERVICE }

sealed class ExtraValue {
    data class Str(val value: Template) : ExtraValue()
    data class Bool(val value: Boolean) : ExtraValue()
    data class IntV(val value: Int) : ExtraValue()
    data class LongV(val value: Long) : ExtraValue()
    data class DoubleV(val value: Double) : ExtraValue()
    data class StrList(val value: List<String>) : ExtraValue()
}

/** Built-in commands. [id] is the JSON spelling. */
enum class BuiltinCommand(val id: String, val title: String, val needsSelection: Boolean = false) {
    OPEN_SEARCH("openSearch", "Search"),
    OPEN_COMMANDS("openCommands", "Commands"),
    OPEN_MODES("openModes", "Modes"),
    OPEN_DASHBOARD("openDashboard", "Dashboard"),
    /** Every app that is not hidden, A-Z, in the search list (a paged app drawer). */
    ALL_APPS("allApps", "All apps"),
    GO_HOME("goHome", "Home"),
    RELOAD_CONFIG("reloadConfig", "Reload config"),
    SHOW_CONFIG_ERRORS("showConfigErrors", "Config errors"),
    FULL_REFRESH("fullRefresh", "Full refresh"),
    LOCK_SCREEN("lockScreen", "Lock screen"),
    EXPAND_NOTIFICATIONS("expandNotifications", "Notifications"),
    EXPAND_QUICK_SETTINGS("expandQuickSettings", "Quick settings"),
    RECENT_APPS("recentApps", "Recent apps"),
    APP_INFO("appInfo", "App info", needsSelection = true),
    UNINSTALL("uninstall", "Uninstall", needsSelection = true),
    OPEN_ACTIONS("openActions", "Actions for selection", needsSelection = true),
    PIN_TO_HOME("pinToHome", "Pin to home", needsSelection = true),
    HIDE_FROM_SEARCH("hideFromSearch", "Hide from search", needsSelection = true),
    SELECT_NEXT("selectNext", "Select next"),
    SELECT_PREVIOUS("selectPrevious", "Select previous"),
    RUN_SELECTED("runSelected", "Open selection"),
    CLEAR_HISTORY("clearHistory", "Clear search history"),
    REINDEX_APPS("reindexApps", "Reindex apps"),
    /** Shows keycode/scancode/repeat/flags of every key press (answers "is the smart key receivable?"). */
    KEY_TESTER("keyTester", "Key tester"),
    /** Shows recent keystroke-to-frame latencies and the last cold start time. */
    PERF_STATS("perfStats", "Performance stats"),
    /** Write the persistent perf log (all kept days) to Download/tachyon-perf-<date>.csv. */
    EXPORT_PERF_LOG("exportPerfLog", "Export perf log"),
    /** Device commands (04-commands). Values are read by the platform where Android allows it. */
    REFRESH_MODE("refreshMode", "Refresh mode"),
    FRONT_LIGHT("frontLight", "Front light"),
    WIFI("wifi", "Wi-Fi"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    TIMER("timer", "Timer"),
    /** Pick the colours: light, dark or follow the system (`home.theme`). */
    THEME("theme", "Theme"),
    /** Open config.json in an editor app (or show its path). */
    EDIT_CONFIG("editConfig", "Edit config"),
    /** Render the dashboard to Pictures/tachyon-lockscreen.png now and point the Boox sleep screen at it. */
    UPDATE_LOCK_SCREEN("updateLockScreen", "Update lock screen"),
    /** Point the Boox sleep screen back at Boox's default image. */
    RESTORE_BOOX_SCREENSAVER("restoreBooxScreensaver", "Restore Boox screensaver"),
    /** Old name of [UPDATE_LOCK_SCREEN] (kept so existing configs still parse); not listed under ">". */
    SAVE_DASHBOARD_IMAGE("saveDashboardImage", "Update lock screen"),
    UNPIN_FROM_HOME("unpinFromHome", "Unpin from home", needsSelection = true),
    UNHIDE_FROM_SEARCH("unhideFromSearch", "Show in search", needsSelection = true),
    ;

    companion object {
        private val byId = entries.associateBy { it.id.lowercase() }
        fun fromId(id: String): BuiltinCommand? = byId[id.lowercase()]
    }
}

/** Home-screen gestures that can be bound. [id] is the JSON key. */
enum class Gesture(val id: String) {
    SWIPE_LEFT("swipeLeft"), SWIPE_RIGHT("swipeRight"), SWIPE_UP("swipeUp"), SWIPE_DOWN("swipeDown"),
    DOUBLE_TAP("doubleTap"), LONG_PRESS("longPress"), TAP_CLOCK("tapClock"), TAP_DATE("tapDate"), TAP_BATTERY("tapBattery");

    companion object {
        private val byId = entries.associateBy { it.id.lowercase() }
        fun fromId(id: String): Gesture? = byId[id.lowercase()]
    }
}

/** Bindable hardware keys. [id] is the JSON key. */
enum class HardwareKey(val id: String) {
    VOLUME_UP("volumeUp"), VOLUME_DOWN("volumeDown"), VOLUME_UP_LONG("volumeUpLong"), VOLUME_DOWN_LONG("volumeDownLong"),
    SMART_KEY("smartKey"), SMART_KEY_LONG("smartKeyLong"), ENTER("enter"), MENU("menu");

    companion object {
        private val byId = entries.associateBy { it.id.lowercase() }
        fun fromId(id: String): HardwareKey? = byId[id.lowercase()]
    }
}

/** Outcome of running an action. Never an exception. */
sealed class ActionResult {
    /** Success; [message] is optionally shown to the user (e.g. "Copied 14"). */
    data class Ok(val message: String? = null) : ActionResult()
    /** Failure the user should see. */
    data class Error(val message: String) : ActionResult()
    /** Not available on this device; skipped gracefully (shown once). */
    data class Unsupported(val message: String) : ActionResult()

    val isOk get() = this is Ok
}
