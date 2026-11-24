package io.github.akonan.tachyon.core.platform

import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.IntentTarget

/*
 * Platform abstraction. :app provides Android implementations (LauncherApps, PackageManager,
 * Intents, SharedPreferences/files); tests and benchmarks use fakes. Nothing here may touch
 * android.* so :core stays a plain JVM module.
 */

/** A launchable activity. [label] is the user-visible name. */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    /** Android user/profile serial; 0 for the main profile. Work-profile apps get their own entry. */
    val userSerial: Long = 0,
)

/** An app shortcut published through LauncherApps. */
data class ShortcutEntry(
    val packageName: String,
    val shortcutId: String,
    val shortLabel: String,
    val longLabel: String? = null,
    val userSerial: Long = 0,
)

/** Enumerates installed launchable apps. Called off the main thread. */
fun interface AppSource {
    fun loadApps(): List<AppEntry>
}

/** Enumerates shortcuts for the given apps (only available while default HOME). */
fun interface ShortcutSource {
    fun loadShortcuts(packages: Collection<String>): List<ShortcutEntry>
}

/** Wall clock in epoch millis; injectable for frecency tests. */
fun interface Clock {
    fun nowMillis(): Long

    companion object {
        val SYSTEM = Clock { System.currentTimeMillis() }
    }
}

/** Tiny key -> text persistence (files in app storage). Writes must be atomic. */
interface Storage {
    fun read(name: String): String?
    fun write(name: String, content: String)
}

/** Secrets referenced by name from config (`{secret:NAME}`); stored on device only. */
fun interface SecretStore {
    fun get(name: String): String?

    companion object {
        val EMPTY = SecretStore { null }
    }
}

/** Fully rendered intent, ready for the platform to start. */
data class IntentRequest(
    val action: String?,
    val data: String?,
    val mimeType: String?,
    val packageName: String?,
    val className: String?,
    val categories: List<String>,
    val extras: Map<String, Any>,
    val flags: List<String>,
    val target: IntentTarget,
)

/** Fully rendered HTTP request. */
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String?,
    val contentType: String?,
    val timeoutMs: Int,
    val showResponse: Boolean,
    val successMessage: String?,
    /**
     * Name for status lines when the URL is not safe to show: the title of the custom action
     * that ran it, if any. Executors show "Request" when this is null.
     */
    val title: String? = null,
    /** True when [url] was rendered from a `{secret:...}`: never label status lines with its host. */
    val urlFromSecret: Boolean = false,
)

/**
 * Platform side effects. Every method returns an [ActionResult] and must never throw; long
 * work (HTTP) is started asynchronously and reports later via the UI's message channel.
 */
interface ActionExecutor {
    fun launchApp(packageName: String, activityName: String?, userSerial: Long): ActionResult
    fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): ActionResult
    fun openUri(uri: String, packageName: String?): ActionResult
    fun startIntent(request: IntentRequest): ActionResult
    fun openSettings(intentAction: String, packageName: String?): ActionResult
    fun http(request: HttpRequest): ActionResult
    fun copyToClipboard(text: String): ActionResult
    fun readClipboard(): String?
    fun showMessage(text: String): ActionResult
    /** Built-ins that need the platform/UI (core handles reload/mode/history itself first). */
    fun builtin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?): ActionResult

    /**
     * Apply a mode's device settings (`"wifi" -> "off"`, `"frontLight" -> "30"`, ...). Apply what
     * this app is allowed to change and report the rest in one message (never fail silently).
     */
    fun applyModeSettings(modeName: String, settings: List<Pair<String, String>>): ActionResult =
        ActionResult.Unsupported("Device settings are not supported here")
}

/** What is currently selected in the UI, for selection-aware builtins (App info, Uninstall). */
data class SelectionInfo(val itemId: String, val title: String, val packageName: String?)
