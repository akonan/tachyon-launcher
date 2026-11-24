package io.github.akonan.tachyon.platform

import android.app.Activity
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Bundle
import android.os.Trace
import android.provider.Settings
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.IntentTarget
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.HttpRequest
import io.github.akonan.tachyon.core.platform.IntentRequest
import io.github.akonan.tachyon.core.platform.SelectionInfo
import java.net.HttpURLConnection
import java.net.URL

/** The UI side of the executor: navigation builtins and the inline status line. */
interface UiHost {
    /** Handle a UI builtin; return null when the command is not a UI command. */
    fun uiBuiltin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?): ActionResult?
    /** Show a message inline (status line, or a list when it has several lines). Main thread. */
    fun showStatus(text: String, isError: Boolean = false)
}

/**
 * [ActionExecutor] on Android. Never throws; every failure becomes an [ActionResult].
 * Activity launches use no transition animation. HTTP runs on [AppGraph.net] and reports back
 * through [UiHost.showStatus]. Secrets reach this class already rendered into requests and are
 * never logged or echoed.
 */
class AndroidExecutor(
    private val activity: Activity,
    private val host: UiHost,
    private val catalog: AppCatalog,
    private val device: DeviceControls,
) : ActionExecutor {

    /** Root view for Onyx per-view refresh modes; set by the activity. */
    var root: android.view.View? = null

    /** Called when a launch found the app snapshot out of date (main thread). */
    var onStaleCatalog: (() -> Unit)? = null

    override fun applyModeSettings(modeName: String, settings: List<Pair<String, String>>): ActionResult =
        device.applyModeSettings(settings, root ?: activity.window.decorView)

    private val launcherApps by lazy { activity.getSystemService(LauncherApps::class.java) }

    private fun noAnim(): Bundle = ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle()

    private inline fun guarded(what: String, block: () -> ActionResult): ActionResult = try {
        block()
    } catch (e: ActivityNotFoundException) {
        ActionResult.Error("No app can open $what")
    } catch (e: SecurityException) {
        ActionResult.Error("Not allowed: $what")
    } catch (e: Exception) {
        ActionResult.Error("$what failed: ${e.javaClass.simpleName}")
    }

    override fun launchApp(packageName: String, activityName: String?, userSerial: Long): ActionResult = guarded(packageName) {
        Trace.beginSection(Perf.LAUNCH)
        try {
            if (userSerial != 0L) {
                val user = catalog.userForSerial(userSerial) ?: return ActionResult.Error("Profile not available")
                val cn = ComponentName(packageName, activityName ?: return ActionResult.Error("No activity for $packageName"))
                launcherApps.startMainActivity(cn, user, null, noAnim())
                return ActionResult.Ok()
            }
            if (activityName != null) {
                val intent = Intent.makeMainActivity(ComponentName(packageName, activityName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                try {
                    activity.startActivity(intent, noAnim())
                    return ActionResult.Ok()
                } catch (_: ActivityNotFoundException) {
                    // The snapshot is stale (an update renamed the launcher activity while we were
                    // not running): launch by package instead and correct the snapshot.
                    onStaleCatalog?.invoke()
                }
            }
            val intent = activity.packageManager.getLaunchIntentForPackage(packageName)
                ?: return ActionResult.Error("Cannot launch $packageName")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            activity.startActivity(intent, noAnim())
            ActionResult.Ok()
        } finally {
            Trace.endSection()
        }
    }

    override fun launchShortcut(packageName: String, shortcutId: String, userSerial: Long): ActionResult {
        if (!catalog.hasShortcutAccess()) {
            return ActionResult.Unsupported("App shortcuts need Tachyon as the default Home app")
        }
        return guarded("shortcut") {
            Trace.beginSection(Perf.LAUNCH)
            try {
                val user = catalog.userForSerial(userSerial) ?: return ActionResult.Error("Profile not available")
                launcherApps.startShortcut(packageName, shortcutId, null, noAnim(), user)
                ActionResult.Ok()
            } catch (e: IllegalStateException) {
                ActionResult.Error("Shortcut unavailable (user locked?)")
            } finally {
                Trace.endSection()
            }
        }
    }

    override fun openUri(uri: String, packageName: String?): ActionResult = guarded(uri.substringBefore(':') + " link") {
        Trace.beginSection(Perf.LAUNCH)
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (packageName != null) {
                try {
                    activity.startActivity(Intent(intent).setPackage(packageName), noAnim())
                    return ActionResult.Ok()
                } catch (_: ActivityNotFoundException) {
                    // Preferred handler not installed: fall back to any handler.
                }
            }
            activity.startActivity(intent, noAnim())
            ActionResult.Ok()
        } finally {
            Trace.endSection()
        }
    }

    override fun startIntent(request: IntentRequest): ActionResult = guarded("intent") {
        val intent = Intent()
        request.action?.let { intent.action = it }
        val data = request.data?.let(Uri::parse)
        when {
            data != null && request.mimeType != null -> intent.setDataAndType(data, request.mimeType)
            data != null -> intent.data = data
            request.mimeType != null -> intent.type = request.mimeType
        }
        val reqPkg = request.packageName
        val reqCls = request.className
        if (reqPkg != null && reqCls != null) {
            val cls = if (reqCls.startsWith(".")) reqPkg + reqCls else reqCls
            intent.component = ComponentName(reqPkg, cls)
        } else if (reqPkg != null) {
            intent.setPackage(reqPkg)
        }
        for (c in request.categories) intent.addCategory(c)
        for ((k, v) in request.extras) {
            when (v) {
                is String -> intent.putExtra(k, v)
                is Boolean -> intent.putExtra(k, v)
                is Int -> intent.putExtra(k, v)
                is Long -> intent.putExtra(k, v)
                is Double -> intent.putExtra(k, v)
                is List<*> -> intent.putStringArrayListExtra(k, ArrayList(v.map { it.toString() }))
                else -> intent.putExtra(k, v.toString())
            }
        }
        var flags = 0
        for (name in request.flags) {
            flags = flags or (IntentFlags.parse(name) ?: return ActionResult.Error("Unknown intent flag $name"))
        }
        intent.addFlags(flags)
        when (request.target) {
            IntentTarget.ACTIVITY -> {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                Trace.beginSection(Perf.LAUNCH)
                try {
                    activity.startActivity(intent, noAnim())
                } finally {
                    Trace.endSection()
                }
            }
            IntentTarget.BROADCAST -> activity.sendBroadcast(intent)
            IntentTarget.SERVICE -> activity.startService(intent) ?: return ActionResult.Error("Service not found")
        }
        ActionResult.Ok()
    }

    override fun openSettings(intentAction: String, packageName: String?): ActionResult = guarded("settings") {
        val intent = Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (packageName != null) intent.data = Uri.fromParts("package", packageName, null)
        try {
            activity.startActivity(intent, noAnim())
        } catch (_: ActivityNotFoundException) {
            // Vendor builds (Boox) drop some panels: fall back to the main settings screen once.
            activity.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), noAnim())
            return ActionResult.Ok("That settings page is missing here; opened Settings")
        }
        ActionResult.Ok()
    }

    override fun http(request: HttpRequest): ActionResult {
        val urlHost = try {
            URL(request.url).host
        } catch (_: Exception) {
            return ActionResult.Error("Bad URL")
        }
        // A URL from {secret:...} (a private agent address) must not appear in status lines:
        // label them with the action's title, or a neutral "Request". A plain URL's host is not
        // secret and tells the user where the request went.
        val label = if (request.urlFromSecret) request.title?.takeIf { it.isNotBlank() } ?: "Request" else urlHost
        AppGraph.net.execute {
            val (msg, isError) = performHttp(request, label)
            AppGraph.main.post { host.showStatus(msg, isError) }
        }
        return ActionResult.Ok(request.successMessage ?: "Sending to $label…")
    }

    /** Blocking request on the net thread. Returns a one-line, secret-free status. */
    private fun performHttp(req: HttpRequest, label: String): Pair<String, Boolean> {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(req.url).openConnection() as HttpURLConnection
            conn.requestMethod = req.method
            conn.connectTimeout = req.timeoutMs
            conn.readTimeout = req.timeoutMs
            // Redirects are not followed: a 30x to another host would re-send the custom
            // headers (which may carry a {secret:...}) there. Webhook endpoints don't redirect.
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            for ((k, v) in req.headers) conn.setRequestProperty(k, v)
            if (req.contentType != null) conn.setRequestProperty("Content-Type", req.contentType)
            val body = req.body
            if (body != null && req.method != "GET") {
                val bytes = body.toByteArray()
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            val code = conn.responseCode
            // Neither the Location header nor the body (often "Redirecting to <url>") is shown.
            if (code in 300..399) return "$label: HTTP $code redirect not followed" to true
            val ok = code in 200..299
            val stream = if (ok) conn.inputStream else conn.errorStream
            val response = stream?.use { s -> s.readNBytes(2048).toString(Charsets.UTF_8) }.orEmpty()
            // The first line is the server's own text. A server that echoes the request URL
            // (usually just the path, as in "Cannot POST /v1/run") could show part of a secret
            // URL here; that is the endpoint the user chose to call, so it is not scrubbed.
            val firstLine = response.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(120)
            when {
                ok && req.showResponse && firstLine != null -> firstLine to false
                ok -> (req.successMessage?.let { "$it · $code" } ?: "$label: $code OK") to false
                else -> ("$label: HTTP $code" + (firstLine?.let { " · $it" } ?: "")) to true
            }
        } catch (e: java.net.SocketTimeoutException) {
            "$label: timed out" to true
        } catch (e: java.net.UnknownHostException) {
            "$label: offline or unknown host" to true
        } catch (e: java.net.UnknownServiceException) {
            // Network security config: plain http is only allowed to *.ts.net and localhost.
            "$label: cleartext http blocked (use https, or a *.ts.net name)" to true
        } catch (e: Exception) {
            "$label: ${e.javaClass.simpleName}" to true
        } finally {
            conn?.disconnect()
        }
    }

    override fun copyToClipboard(text: String): ActionResult = try {
        val cm = activity.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("Tachyon", text))
        ActionResult.Ok("Copied to clipboard")
    } catch (e: Exception) {
        ActionResult.Error("Clipboard unavailable")
    }

    override fun readClipboard(): String? = try {
        activity.getSystemService(ClipboardManager::class.java).primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(activity)?.toString()
    } catch (_: Exception) {
        null
    }

    override fun showMessage(text: String): ActionResult {
        host.showStatus(text)
        return ActionResult.Ok()
    }

    override fun builtin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?): ActionResult = try {
        host.uiBuiltin(command, argument, selection) ?: when (command) {
            BuiltinCommand.APP_INFO -> {
                val pkg = selection?.packageName ?: return ActionResult.Error("No app selected")
                activity.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    noAnim(),
                )
                ActionResult.Ok()
            }
            BuiltinCommand.UNINSTALL -> {
                val pkg = selection?.packageName ?: return ActionResult.Error("No app selected")
                activity.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ActionResult.Ok()
            }
            BuiltinCommand.LOCK_SCREEN -> TachyonAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                ?: ActionResult.Unsupported("Lock screen needs Tachyon's accessibility service (Settings > Accessibility)")
            BuiltinCommand.EXPAND_NOTIFICATIONS -> TachyonAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                ?: StatusBar.expand(activity, notifications = true)
            BuiltinCommand.EXPAND_QUICK_SETTINGS -> TachyonAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
                ?: StatusBar.expand(activity, notifications = false)
            BuiltinCommand.RECENT_APPS -> TachyonAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS)
                ?: ActionResult.Unsupported("Recent apps needs Tachyon's accessibility service")
            else -> ActionResult.Unsupported("${command.title} is not available yet")
        }
    } catch (e: Exception) {
        ActionResult.Error("${command.title} failed: ${e.javaClass.simpleName}")
    }
}

/** Status bar expansion without an accessibility service (hidden API; best effort). */
private object StatusBar {
    fun expand(activity: Activity, notifications: Boolean): ActionResult = try {
        val sbm = activity.getSystemService("statusbar")
        val m = sbm!!.javaClass.getMethod(if (notifications) "expandNotificationsPanel" else "expandSettingsPanel")
        m.invoke(sbm)
        ActionResult.Ok()
    } catch (_: Throwable) {
        ActionResult.Unsupported("Opening the shade needs Tachyon's accessibility service")
    }
}

/** Intent flag names from config ("FLAG_ACTIVITY_CLEAR_TOP", "CLEAR_TOP", "clearTop"). */
object IntentFlags {
    private val table: Map<String, Int> = mapOf(
        "NEWTASK" to Intent.FLAG_ACTIVITY_NEW_TASK,
        "CLEARTOP" to Intent.FLAG_ACTIVITY_CLEAR_TOP,
        "CLEARTASK" to Intent.FLAG_ACTIVITY_CLEAR_TASK,
        "SINGLETOP" to Intent.FLAG_ACTIVITY_SINGLE_TOP,
        "NOHISTORY" to Intent.FLAG_ACTIVITY_NO_HISTORY,
        "NOANIMATION" to Intent.FLAG_ACTIVITY_NO_ANIMATION,
        "MULTIPLETASK" to Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
        "REORDERTOFRONT" to Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
        "RESETTASKIFNEEDED" to Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
        "EXCLUDEFROMRECENTS" to Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        "NEWDOCUMENT" to Intent.FLAG_ACTIVITY_NEW_DOCUMENT,
        "LAUNCHADJACENT" to Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT,
        "PREVIOUSISTOP" to Intent.FLAG_ACTIVITY_PREVIOUS_IS_TOP,
        "TASKONHOME" to Intent.FLAG_ACTIVITY_TASK_ON_HOME,
        "GRANTREADURIPERMISSION" to Intent.FLAG_GRANT_READ_URI_PERMISSION,
        "GRANTWRITEURIPERMISSION" to Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        "INCLUDESTOPPEDPACKAGES" to Intent.FLAG_INCLUDE_STOPPED_PACKAGES,
        "RECEIVERFOREGROUND" to Intent.FLAG_RECEIVER_FOREGROUND,
    )

    fun parse(name: String): Int? {
        name.trim().toIntOrNull()?.let { return it }
        val k = name.trim().uppercase().removePrefix("FLAG_").removePrefix("ACTIVITY_").replace("_", "")
        return table[k] ?: table[k.removePrefix("ACTIVITY")]
    }
}
