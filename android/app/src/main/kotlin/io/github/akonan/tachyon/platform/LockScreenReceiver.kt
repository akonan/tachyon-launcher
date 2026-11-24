package io.github.akonan.tachyon.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * The awake cadence (`lockscreen.intervalMinutes` inside `lockscreen.hours`): one non-wakeup alarm
 * at a time ([LockScreen.arm]). Not exported; only the alarm's PendingIntent reaches it. Works in a
 * cold process: config comes from the running launcher or the startup snapshot. Each tick publishes
 * (skipped outside the hours, below `minBatteryPercent` or when nothing changed) and arms the next.
 */
class LockScreenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TICK) return
        AppGraph.init(context)
        val app = context.applicationContext
        val pending = goAsync()
        LockScreen.post {
            try {
                val cfg = LockScreen.loadConfig(app)
                LockScreen.arm(app, cfg.lockscreen)
                if (cfg.lockscreen.enabled) {
                    LockScreen.request(app, cfg.dashboard, cfg.lockscreen, LockScreen.Reason.TICK) { pending.finish() }
                        .also { started -> if (!started) pending.finish() }
                } else {
                    pending.finish()
                }
            } catch (_: Throwable) {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TICK = "io.github.akonan.tachyon.LOCKSCREEN_TICK"
    }
}
