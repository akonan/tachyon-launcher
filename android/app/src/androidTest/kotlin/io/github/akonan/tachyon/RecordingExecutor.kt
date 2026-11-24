package io.github.akonan.tachyon

import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.IntentRequest
import java.util.Collections

/**
 * Wraps the real executor: records every platform call and swallows the ones that would leave
 * the launcher (app/shortcut/URI/intent launches), so tests stay on the launcher and can assert
 * exactly what a gesture, key or row ran. Everything else (messages, builtins, clipboard,
 * settings) goes to the real executor.
 */
class RecordingExecutor(private val real: ActionExecutor) : ActionExecutor by real {
    val calls: MutableList<String> = Collections.synchronizedList(ArrayList())

    override fun launchApp(packageName: String, activityName: String?, userSerial: Long): ActionResult {
        calls += "launchApp:$packageName"
        return ActionResult.Ok()
    }

    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): ActionResult {
        calls += "shortcut:$packageName/$shortcutId"
        return ActionResult.Ok()
    }

    override fun openUri(uri: String, packageName: String?): ActionResult {
        calls += "uri:$uri"
        return ActionResult.Ok()
    }

    override fun startIntent(request: IntentRequest): ActionResult {
        calls += "intent:${request.action}"
        return ActionResult.Ok()
    }

    override fun copyToClipboard(text: String): ActionResult {
        calls += "copy:$text"
        return real.copyToClipboard(text)
    }

    override fun applyModeSettings(modeName: String, settings: List<Pair<String, String>>): ActionResult {
        calls += "modeSettings:$modeName"
        return real.applyModeSettings(modeName, settings)
    }
}
