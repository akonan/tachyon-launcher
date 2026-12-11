package io.github.akonan.tachyon.platform

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.os.Trace
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.TestHooks
import io.github.akonan.tachyon.core.config.ConfigLoadResult
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.DateFormats
import io.github.akonan.tachyon.ui.Fonts
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Cold-start head start. The process's first own code is [ConfigFileProvider.onCreate], which the
 * system runs inside `bindApplication`, about 16 ms (Palma) before `LauncherActivity.onCreate` can
 * submit its init. Everything of that init that needs only the application context starts here:
 * the fonts on their own thread, and config, catalog snapshot, date formatter, battery and Wi-Fi on
 * the io thread. The activity's init runs on the same io thread, so it starts after this task and
 * finds the result ready; the main thread no longer waits about 20 ms for it in `onCreate`.
 *
 * The result is used once, and only when it is fresh: a process started for a broadcast or a
 * service may create the activity much later, and instrumented tests set [TestHooks] after the
 * process started. In both cases the activity loads everything itself, as before.
 */
object Preload {
    class Result(
        val defaultText: String?,
        val overrideText: String?,
        val load: ConfigLoadResult,
        val snapshot: CatalogSnapshot?,
        val imeGuess: Int,
        val dateFormatter: DateTimeFormatter?,
        val battery: Intent?,
        val wifiEnabled: Boolean?,
        val at: Long,
    )

    const val IME_FILE = "ime-height.txt"
    private const val MAX_AGE_MS = 3_000L

    @Volatile private var result: Result? = null
    @Volatile private var started = false

    /** Process start (main thread, inside bindApplication): two thread starts, nothing else. */
    fun start(context: Context) {
        if (started) return
        started = true
        val ctx = context.applicationContext ?: context
        AppGraph.init(ctx)
        Thread({ Fonts.load(ctx.resources) }, "tachyon-fonts").start()
        AppGraph.io.execute { result = runCatching { load(ctx) }.getOrNull() }
    }

    /** io thread, from the activity's init: the preloaded parts, or null (none, used, stale, tests). */
    fun take(): Result? {
        val r = result ?: return null
        result = null
        if (TestHooks.defaultConfig != null || SystemClock.uptimeMillis() - r.at > MAX_AGE_MS) return null
        return r
    }

    private fun load(ctx: Context): Result {
        Trace.beginSection(Perf.PRELOAD)
        try {
            val def = try {
                ctx.assets.open("default-config.json").use { String(it.readBytes()) }
            } catch (_: Exception) {
                null
            }
            val over = OverrideSnapshot.read(ctx)
            val load = ConfigLoader.load(def, over)
            // Same section as AppCatalog.readSnapshot, so the perf budget still sees the read.
            Trace.beginSection(Perf.SNAPSHOT_LOAD)
            val snap = try {
                CatalogSnapshot.read(File(ctx.filesDir, CatalogSnapshot.FILE))
            } finally {
                Trace.endSection()
            }
            val imeGuess = AppGraph.storage.read(IME_FILE)?.trim()?.toIntOrNull() ?: 0
            // Warm java.time and the formatter (see LauncherActivity.initInBackground).
            val df = DateFormats.formatter(load.config.home.dateFormat, Locale.getDefault())
            df.format(ZonedDateTime.now())
            val battery = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val wifi = try {
                ctx.getSystemService(WifiManager::class.java)?.isWifiEnabled
            } catch (_: Exception) {
                null
            }
            return Result(def, over, load, snap, imeGuess, df, battery, wifi, SystemClock.uptimeMillis())
        } finally {
            Trace.endSection()
        }
    }
}
