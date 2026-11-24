package io.github.akonan.tachyon.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * adb-friendly control channel. Exported, but protected by `android.permission.DUMP`, which the
 * adb shell holds and third-party apps cannot obtain, so only a connected computer can use it:
 *
 * ```
 * adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.RELOAD_CONFIG
 * adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.SET_SECRET --es name agent_token --es value XXX
 * adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.REMOVE_SECRET --es name agent_token
 * adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver -a io.github.akonan.tachyon.PUBLISH_LOCKSCREEN [--ez force false]
 * ```
 * Secret values are never logged; the result code/data only says whether it worked.
 */
class CommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppGraph.init(context)
        when (intent.action) {
            ACTION_RELOAD -> {
                val l = listener
                if (l != null) {
                    AppGraph.main.post { l.onReloadRequested() }
                    resultData = "reload requested"
                } else {
                    // Not running: refresh the startup snapshot so the next cold start uses this file.
                    val pending = goAsync()
                    AppGraph.io.execute {
                        val ext = OverrideSnapshot.readExternalState(context.applicationContext)
                        if (ext.known) OverrideSnapshot.write(context.applicationContext, ext.text)
                        pending.resultData = if (ext.known) "launcher not running; config loads on next start"
                        else "launcher not running; external storage not readable, snapshot kept"
                        pending.finish()
                    }
                }
            }
            ACTION_PUBLISH_LOCKSCREEN -> {
                // Forced by default (renders and writes even when unchanged); --ez force false
                // takes the fingerprint shortcut. Works with a cold process (config from the snapshot).
                // Config loads on the lock thread; the request itself is made on the main thread, as
                // the launcher's own triggers make it (LockScreenBenchmark measures that part).
                val force = intent.getBooleanExtra("force", true)
                val app = context.applicationContext
                val pending = goAsync()
                LockScreen.post {
                    try {
                        val cfg = LockScreen.loadConfig(app)
                        AppGraph.main.post {
                            try {
                                val started = LockScreen.request(app, cfg.dashboard, cfg.lockscreen, LockScreen.Reason.ADB, force) { r ->
                                    pending.resultCode = if (r.error == null) 1 else 0
                                    pending.resultData = r.message() + (r.path?.let { " ($it)" } ?: "")
                                    pending.finish()
                                }
                                if (!started && !force) { pending.resultData = "busy or too soon; nothing done"; pending.finish() }
                            } catch (e: Throwable) {
                                pending.resultData = "failed: ${e.javaClass.simpleName}"
                                pending.finish()
                            }
                        }
                    } catch (e: Throwable) {
                        pending.resultData = "failed: ${e.javaClass.simpleName}"
                        pending.finish()
                    }
                }
            }
            ACTION_SET_SECRET, ACTION_REMOVE_SECRET -> {
                val name = intent.getStringExtra("name")
                val value = intent.getStringExtra("value")
                val pending = goAsync()
                AppGraph.io.execute {
                    val ok = when {
                        name == null || !SecretFile.isValidName(name) -> false
                        intent.action == ACTION_SET_SECRET -> value != null && AppGraph.secrets.set(name, value)
                        else -> AppGraph.secrets.remove(name)
                    }
                    pending.resultCode = if (ok) 1 else 0
                    pending.resultData = if (ok) "ok: $name" else "failed (name must match [A-Za-z0-9_.-], value required)"
                    pending.finish()
                }
            }
        }
    }

    interface Listener {
        fun onReloadRequested()
        /** The running launcher's config (any thread: a volatile read of an immutable snapshot). */
        fun currentConfig(): io.github.akonan.tachyon.core.config.LauncherConfig
    }

    companion object {
        const val ACTION_RELOAD = "io.github.akonan.tachyon.RELOAD_CONFIG"
        const val ACTION_SET_SECRET = "io.github.akonan.tachyon.SET_SECRET"
        const val ACTION_REMOVE_SECRET = "io.github.akonan.tachyon.REMOVE_SECRET"
        const val ACTION_PUBLISH_LOCKSCREEN = "io.github.akonan.tachyon.PUBLISH_LOCKSCREEN"

        @Volatile var listener: Listener? = null
    }
}
