package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.Clock
import io.github.akonan.tachyon.core.platform.HttpRequest
import io.github.akonan.tachyon.core.platform.IntentRequest
import io.github.akonan.tachyon.core.platform.SecretStore
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.platform.Storage
import java.io.File

class FakeClock(var now: Long = 1_700_000_000_000L) : Clock {
    override fun nowMillis() = now
    fun advanceDays(d: Double) { now += (d * 86_400_000).toLong() }
}

class MemoryStorage : Storage {
    val files = HashMap<String, String>()
    override fun read(name: String) = files[name]
    override fun write(name: String, content: String) { files[name] = content }
}

class MapSecrets(private val map: Map<String, String>) : SecretStore {
    override fun get(name: String) = map[name]
}

class FakeExecutor : ActionExecutor {
    val calls = ArrayList<String>()
    var clipboard: String? = null
    val http = ArrayList<HttpRequest>()
    val intents = ArrayList<IntentRequest>()
    var failLaunch = false

    override fun launchApp(packageName: String, activityName: String?, userSerial: Long): ActionResult {
        calls += "launch:$packageName"
        return if (failLaunch) ActionResult.Error("boom") else ActionResult.Ok()
    }
    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): ActionResult { calls += "shortcut:$packageName/$shortcutId"; return ActionResult.Ok() }
    override fun openUri(uri: String, packageName: String?): ActionResult { calls += "uri:$uri"; return ActionResult.Ok() }
    override fun startIntent(request: IntentRequest): ActionResult { intents += request; calls += "intent:${request.action}"; return ActionResult.Ok() }
    override fun openSettings(intentAction: String, packageName: String?): ActionResult { calls += "settings:$intentAction"; return ActionResult.Ok() }
    override fun http(request: HttpRequest): ActionResult { http += request; calls += "http:${request.method} ${request.url}"; return ActionResult.Ok(request.successMessage) }
    override fun copyToClipboard(text: String): ActionResult { clipboard = text; calls += "copy:$text"; return ActionResult.Ok() }
    override fun readClipboard(): String? = clipboard
    override fun showMessage(text: String): ActionResult { calls += "message:$text"; return ActionResult.Ok(text) }
    override fun applyModeSettings(modeName: String, settings: List<Pair<String, String>>): ActionResult {
        calls += "settings:$modeName:" + settings.joinToString(",") { "${it.first}=${it.second}" }
        return ActionResult.Unsupported("skipped: Wi-Fi")
    }
    override fun builtin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?): ActionResult {
        calls += "builtin:${command.id}" + (selection?.let { ":${it.packageName}" } ?: "")
        return if (command == BuiltinCommand.LOCK_SCREEN) ActionResult.Unsupported("no accessibility") else ActionResult.Ok()
    }
}

object Assets {
    /**
     * The example config (fixtures/assets/default-config.json), used as the default layer in tests:
     * it has pins, gestures, modes and an HTTP action. Tests run with :core as working dir.
     */
    val defaultConfig: String by lazy { read("fixtures/assets/default-config.json") }

    /** The neutral config the app really ships (app/src/main/assets/default-config.json). */
    val bundledConfig: String by lazy { read("app/src/main/assets/default-config.json") }

    private fun read(path: String): String = listOf("../$path", path).map(::File).first { it.exists() }.readText()
}
