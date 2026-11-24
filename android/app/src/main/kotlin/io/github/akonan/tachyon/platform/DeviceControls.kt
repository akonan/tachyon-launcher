package io.github.akonan.tachyon.platform

import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.View
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import java.util.Locale

/**
 * Device commands of `04-commands` and mode settings of `05-modes`, limited to what a normal
 * (non-system, non-root) app may do on Android 15:
 *
 * | Setting       | Read                       | Change                                               |
 * |---------------|----------------------------|------------------------------------------------------|
 * | Wi-Fi         | WifiManager.isWifiEnabled  | not allowed since API 29: opens Settings.Panel WIFI  |
 * | Bluetooth     | Settings.Global bluetooth_on | not allowed without BLUETOOTH_CONNECT+UI: opens settings |
 * | Front light   | Settings.System brightness | with "Modify system settings" (WRITE_SETTINGS)       |
 * | Refresh mode  | not readable               | Onyx SDK by reflection only (absent on stock builds) |
 * | Notifications | interruption filter        | with Do Not Disturb access                           |
 * | Timer         | -                          | AlarmClock.ACTION_SET_TIMER (clock app)              |
 *
 * Anything that cannot be changed opens the right Settings screen and says so **once** per
 * process ([sayOnce]); later runs open the panel silently.
 */
class DeviceControls(private val activity: Activity) {

    private val said = HashSet<String>()

    private fun sayOnce(key: String, message: String): String? = if (said.add(key)) message else null

    // ------------------------------------------------------------------ values (rows in Commands)

    /** Current value for a command row, or null when there is nothing to show. Cheap binder reads. */
    fun value(command: BuiltinCommand): String? = try {
        when (command) {
            BuiltinCommand.WIFI -> if (wifiOn()) "On" else "Off"
            BuiltinCommand.BLUETOOTH -> when (Settings.Global.getInt(activity.contentResolver, "bluetooth_on", -1)) {
                -1 -> null
                0 -> "Off"
                else -> "On"
            }
            BuiltinCommand.FRONT_LIGHT -> frontLightPercent()?.let { if (it == 0) "Off" else "$it%" }
            BuiltinCommand.REFRESH_MODE -> refreshModeName ?: "System"
            BuiltinCommand.TIMER -> "Set"
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun wifiOn() = activity.getSystemService(WifiManager::class.java)?.isWifiEnabled == true

    private fun frontLightPercent(): Int? {
        val b = Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
        if (b < 0) return null
        return (b * 100 + 127) / 255
    }

    // ------------------------------------------------------------------ commands

    fun wifi(): ActionResult = openPanel(Settings.Panel.ACTION_WIFI, "wifi", "Android lets apps open the Wi-Fi panel, not switch Wi-Fi")

    fun bluetooth(): ActionResult = openPanel(Settings.ACTION_BLUETOOTH_SETTINGS, "bt", "Android lets apps open Bluetooth settings, not switch Bluetooth")

    private fun openPanel(action: String, key: String, why: String): ActionResult = try {
        activity.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Ok(sayOnce(key, why))
    } catch (_: ActivityNotFoundException) {
        try {
            activity.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ActionResult.Ok(sayOnce(key, "$why; that panel is missing, opened Settings"))
        } catch (_: Exception) {
            ActionResult.Error("Settings unavailable")
        }
    }

    /** Front light in percent; needs "Modify system settings" (granted once in Settings). */
    fun setFrontLight(percent: Int): ActionResult {
        if (!Settings.System.canWrite(activity)) {
            return try {
                activity.startActivity(
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", activity.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                ActionResult.Unsupported("Allow \"Modify system settings\" for Tachyon, then set the light again")
            } catch (_: Exception) {
                ActionResult.Unsupported("Front light needs \"Modify system settings\"")
            }
        }
        return try {
            val cr = activity.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (percent.coerceIn(0, 100) * 255 + 50) / 100)
            ActionResult.Ok("Front light ${if (percent == 0) "off" else "$percent%"}")
        } catch (e: Exception) {
            ActionResult.Error("Front light failed: ${e.javaClass.simpleName}")
        }
    }

    /** Last refresh mode set through Onyx (the system does not expose the current one). */
    private var refreshModeName: String? = null

    /** E-ink refresh mode via the Onyx SDK when present (only on Boox system images, by reflection). */
    fun setRefreshMode(name: String, root: View): ActionResult {
        val onyx = when (name.lowercase(Locale.ROOT)) {
            "hd", "regal", "normal" -> "REGAL"
            "balanced", "default" -> "DU_QUALITY"
            "fast", "a2" -> "ANIMATION"
            "ultrafast", "x" -> "ANIMATION_X"
            else -> return ActionResult.Error("Unknown refresh mode \"$name\"")
        }
        // Only on this explicit command, guarded (see Epd): never probed at startup.
        return if (io.github.akonan.tachyon.Epd.setDefaultMode(root, onyx)) {
            refreshModeName = name.replaceFirstChar { it.uppercase() }
            ActionResult.Ok("Refresh mode: $refreshModeName (this app)")
        } else {
            ActionResult.Unsupported(
                sayOnce("refresh", "Refresh mode is set in Boox E-Ink Center; apps cannot change it here")
                    ?: "Refresh mode not available",
            )
        }
    }

    /** Start a countdown timer in the clock app without showing its UI. */
    fun timer(minutes: Int): ActionResult = try {
        activity.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Tachyon")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        ActionResult.Ok("Timer set for $minutes min")
    } catch (_: ActivityNotFoundException) {
        ActionResult.Error("No clock app handles timers")
    } catch (e: SecurityException) {
        ActionResult.Error("Timer not allowed")
    }

    // ------------------------------------------------------------------ mode settings

    /**
     * Apply a mode's settings: change what is allowed, skip the rest. Skipped settings are named
     * once per process ("say so once"); the switch itself never fails.
     */
    fun applyModeSettings(settings: List<Pair<String, String>>, root: View): ActionResult {
        val applied = ArrayList<String>()
        val skipped = ArrayList<String>()
        for ((key, raw) in settings) {
            val v = raw.trim().lowercase(Locale.ROOT)
            when (key) {
                "wifi" -> {
                    val want = v == "on" || v == "true"
                    if (runCatching { wifiOn() }.getOrNull() == want) applied += "Wi-Fi" else skipped += "Wi-Fi"
                }
                "bluetooth" -> skipped += "Bluetooth"
                "frontLight" -> {
                    val pct = Regex("\\d+").find(v)?.value?.toIntOrNull() ?: if (v == "off") 0 else null
                    if (pct != null && Settings.System.canWrite(activity) && setFrontLight(pct) is ActionResult.Ok) applied += "Front light"
                    else skipped += "Front light"
                }
                "refresh" -> if (setRefreshModeQuiet(v, root)) applied += "Refresh" else skipped += "Refresh"
                "notifications" -> if (setNotifications(v)) applied += "Notifications" else skipped += "Notifications"
                else -> skipped += key
            }
        }
        val newlySkipped = skipped.filter { said.add("mode:$it") }
        val parts = ArrayList<String>()
        if (applied.isNotEmpty()) parts += "set " + applied.joinToString(", ")
        if (newlySkipped.isNotEmpty()) parts += "skipped " + newlySkipped.joinToString(", ") + " (not allowed for apps)"
        return ActionResult.Ok(parts.takeIf { it.isNotEmpty() }?.joinToString(" · "))
    }

    private fun setRefreshModeQuiet(name: String, root: View): Boolean {
        val keep = HashSet(said)
        val ok = setRefreshMode(name, root) is ActionResult.Ok
        said.clear(); said.addAll(keep)
        return ok
    }

    private fun setNotifications(v: String): Boolean = try {
        val nm = activity.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) false
        else {
            nm.setInterruptionFilter(
                when (v) {
                    "silent", "off", "none" -> NotificationManager.INTERRUPTION_FILTER_NONE
                    "priority" -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    else -> NotificationManager.INTERRUPTION_FILTER_ALL
                },
            )
            true
        }
    } catch (_: Exception) {
        false
    }
}
