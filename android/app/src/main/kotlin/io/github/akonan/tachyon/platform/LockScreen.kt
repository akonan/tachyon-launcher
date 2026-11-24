package io.github.akonan.tachyon.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.os.Trace
import android.provider.MediaStore
import android.util.Log
import android.view.Display
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.TestHooks
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.DashboardConfig
import io.github.akonan.tachyon.core.config.LauncherConfig
import io.github.akonan.tachyon.core.config.LockLayout
import io.github.akonan.tachyon.core.config.LockscreenConfig
import io.github.akonan.tachyon.core.dashboard.DashboardData
import io.github.akonan.tachyon.core.lock.LockSchedule
import io.github.akonan.tachyon.ui.DashboardLayout
import io.github.akonan.tachyon.ui.Fonts
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The lock-screen (Boox sleep screen) publisher: render the dashboard, PNG-encode it, write it
 * atomically to `Pictures/tachyon-lockscreen.png` and, on Onyx devices, point the sleep screen at it
 * (`onyx.action.SCREENSAVER`, type 16).
 *
 * - [request] is the only entry point. Its main-thread part is a flag check and one post
 *   (`tachyon.lockRequest`); everything else runs on the `tachyon-lock` thread at background priority,
 *   never on `AppGraph.io` (a ~100 ms encode would queue ahead of catalog and config work).
 * - Single flight, and a 30 s minimum gap between automatic requests ([Reason.automatic]).
 * - A fingerprint of everything drawn (DashboardData.fingerprint) is stored after each publish;
 *   an unchanged fingerprint with the file present does no work at all (`skipped`).
 * - The broadcast is sent on the first publish, when the path changes, and at most once a day
 *   after that (self-healing); Boox re-reads the file at every sleep, so a file update needs none.
 * - Nothing here is touched before the launcher's first frame ([Perf.lockTouchedBeforeFirstDraw]).
 */
object LockScreen {
    const val FILE_NAME = "tachyon-lockscreen.png"
    const val NEXT_NAME = "tachyon-lockscreen.next.png"
    /** Boox's own default sleep image (the revert target of `> Restore Boox screensaver`). */
    const val BOOX_DEFAULT = "/system/media/standby-1.png"
    const val ONYX_ACTION = "onyx.action.SCREENSAVER"
    const val ONYX_TYPE_SLEEP = 16
    /** Boox drops files over 10 MB (SDK `DREAM_IMAGE_SIZE_LIMIT_IN_BYTES`). */
    const val MAX_BYTES = 10_000_000
    const val MIN_GAP_MS = 30_000L
    private const val TAG = "TachyonLock"
    private const val STATE_FILE = "lockscreen.state"
    const val ALARM_WINDOW_MS = 60_000L
    /** Skips that say nothing about the content (the schedule declined): they do not take the gap. */
    private val SCHEDULE_SKIPS = setOf("cadence off", "outside hours", "battery")

    enum class Reason(val automatic: Boolean) {
        MANUAL(false), ADB(false), UNLOCK(true), TICK(true), CATCH_UP(true);
    }

    /** Where the sleep screen is told about the file. */
    interface Sink {
        val name: String
        /** Point the sleep screen at [path]; true when something was sent. */
        fun point(context: Context, path: String): Boolean
    }

    /** Onyx/Boox: the dynamic, permission-free receiver of com.onyx (type 16 = sleep screen). */
    object OnyxSink : Sink {
        override val name = "onyx"
        override fun point(context: Context, path: String): Boolean {
            context.sendBroadcast(screensaverIntent(path))
            return true
        }
    }

    /** Emulator and other devices: the file is written, nothing is sent. */
    object FileOnlySink : Sink {
        override val name = "file"
        override fun point(context: Context, path: String) = false
    }

    fun screensaverIntent(path: String): Intent = Intent(ONYX_ACTION)
        .putExtra("type", ONYX_TYPE_SLEEP)
        .putExtra("file", path)
        .putExtra("show_result_hint", false)

    fun isOnyx(): Boolean =
        Build.MANUFACTURER.contains("onyx", ignoreCase = true) || Build.BRAND.contains("onyx", ignoreCase = true)

    fun sink(): Sink = TestHooks.lockSink ?: if (isOnyx()) OnyxSink else FileOnlySink

    /** Outcome of one request on the lock thread. */
    class Result(
        val reason: Reason,
        /** Null when published; otherwise why nothing was written ("unchanged", "outside hours", ...). */
        val skipped: String?,
        val path: String?,
        val bytes: Int,
        val width: Int,
        val height: Int,
        val renderMs: Long,
        val encodeMs: Long,
        val writeMs: Long,
        val totalMs: Long,
        /** The sink was told (broadcast sent on Onyx). */
        val pointed: Boolean,
        val error: String?,
    ) {
        val published get() = skipped == null && error == null
        fun message(): String = when {
            error != null -> "Lock screen: $error"
            skipped == "unchanged" -> "Lock screen unchanged" + if (pointed) " · sleep screen set" else ""
            skipped != null -> "Lock screen skipped ($skipped)"
            else -> "Lock screen ${width}x$height, ${bytes / 1024} KB in $totalMs ms (render $renderMs, encode $encodeMs)" + if (pointed) " · sleep screen set" else ""
        }
    }

    // Counters for tests and benchmarks (written on the lock thread, read anywhere).
    @Volatile var requests = 0; private set
    @Volatile var renders = 0; private set
    @Volatile var skips = 0; private set
    @Volatile var pointed = 0; private set
    @Volatile var last: Result? = null; private set
    /** Wall-clock time (ms) of the next armed tick, 0 = none; the minute tick compares against it. */
    @Volatile var nextDueMs = 0L; private set

    private class Job(
        val app: Context, val dashboard: DashboardConfig, val lock: LockscreenConfig,
        val reason: Reason, val force: Boolean, val onDone: ((Result) -> Unit)?,
    ) {
        /** The gap start before this job took it (restored when the schedule declined). */
        var prevStart = 0L
    }

    // Guarded by `this`. Times are elapsedRealtime (counts deep sleep: a 22:45 tick must not
    // swallow an unlock at 07:30 because uptime stood still overnight).
    private var busy = false
    private var lastStart = 0L
    private var rerun: Job? = null

    init {
        // Class initialisation is the first touch: proves nothing loads it before the first frame.
        // The trace section makes it a counted metric in the startup benchmarks (budget max 0).
        if (Perf.createNs != 0L && Perf.firstDrawMs < 0) {
            Perf.lockTouchedBeforeFirstDraw = true
            Trace.beginSection(Perf.LOCK_EARLY_INIT)
            Trace.endSection()
        }
    }

    private val handler: Handler by lazy {
        val t = HandlerThread("tachyon-lock", Process.THREAD_PRIORITY_BACKGROUND)
        t.start()
        Handler(t.looper)
    }

    /**
     * Request a publish. Main-thread cost: a flag check and one post. Automatic requests
     * ([Reason.automatic]) are dropped while one is running or within [MIN_GAP_MS] of the last one
     * that really ran (a scheduled request the schedule declined does not count);
     * [force] (manual, adb) always renders and writes, and queues behind a running one (one slot:
     * a newer forced request supersedes a queued one, whose [onDone] then gets "superseded").
     * [onDone] runs on the lock thread.
     */
    fun request(
        context: Context,
        dashboard: DashboardConfig,
        lock: LockscreenConfig,
        reason: Reason,
        force: Boolean = false,
        onDone: ((Result) -> Unit)? = null,
    ): Boolean {
        Trace.beginSection(Perf.LOCK_REQUEST)
        try {
            val app = context.applicationContext
            val now = SystemClock.elapsedRealtime()
            val job = Job(app, dashboard, lock, reason, force, onDone)
            var displaced: Job? = null
            var queued = false
            synchronized(this) {
                if (busy) {
                    if (!force) return false // automatic ones are dropped
                    displaced = rerun
                    rerun = job // one queued manual request
                    queued = true
                } else {
                    if (!force && reason.automatic && lastStart != 0L && now - lastStart < MIN_GAP_MS) return false
                    busy = true
                    job.prevStart = lastStart
                    lastStart = now
                    requests++
                }
            }
            displaced?.let { d -> handler.post { finish(d, Result(d.reason, "superseded", null, 0, 0, 0, 0, 0, 0, 0, false, null)) } }
            if (queued) return false
            handler.post { run(job) }
            return true
        } finally {
            Trace.endSection()
        }
    }

    /** Run [block] on the lock thread (receivers load config there). */
    fun post(block: () -> Unit) { handler.post(block) }

    /** How long an automatic request would still be dropped by the gap (0 = it would run now). */
    fun gapRemainingMs(): Long = synchronized(this) {
        if (lastStart == 0L) 0L else (MIN_GAP_MS - (SystemClock.elapsedRealtime() - lastStart)).coerceAtLeast(0L)
    }

    private fun run(job: Job) {
        val r = try {
            publish(job.app, job.dashboard, job.lock, job.reason, job.force)
        } catch (e: Throwable) {
            Result(job.reason, null, null, 0, 0, 0, 0, 0, 0, 0, false, "failed: ${e.javaClass.simpleName}: ${e.message}")
        }
        last = r
        val declined = r.skipped != null && SCHEDULE_SKIPS.any { r.skipped.startsWith(it) }
        val next = synchronized(this) {
            // The schedule declined: nothing was checked, so the gap stays where it was.
            if (declined && lastStart != 0L) lastStart = job.prevStart
            val n = rerun
            rerun = null
            if (n != null) {
                n.prevStart = lastStart
                lastStart = SystemClock.elapsedRealtime()
                requests++
            } else {
                busy = false
            }
            n
        }
        if (next != null) handler.post { run(next) }
        Log.i(TAG, "${job.reason}: ${r.message()}")
        finish(job, r)
    }

    private fun finish(job: Job, r: Result) {
        try { job.onDone?.invoke(r) } catch (_: Throwable) {}
    }

    /** The publish itself (lock thread). Visible for the benchmark-style instrumented tests. */
    internal fun publish(ctx: Context, dashboard: DashboardConfig, lock: LockscreenConfig, reason: Reason, force: Boolean): Result {
        val t0 = SystemClock.elapsedRealtime()
        Trace.beginSection(Perf.LOCK_PUBLISH)
        try {
            fun skip(why: String): Result {
                skips++
                return Result(reason, why, null, 0, 0, 0, 0, 0, 0, SystemClock.elapsedRealtime() - t0, false, null)
            }
            val now = ZonedDateTime.now()
            if (reason == Reason.TICK || reason == Reason.CATCH_UP) {
                if (!lock.enabled || lock.intervalMinutes == 0) return skip("cadence off")
                if (!LockSchedule.inWindow(now, lock)) return skip("outside hours")
                val battery = batteryPercent(ctx)
                if (battery in 0 until lock.minBatteryPercent) return skip("battery $battery%")
            }
            val (w, h) = panelSize(ctx)
            val locale = Locale.getDefault()
            val data = DashboardData.of(dashboard, LocalDate.now(), locale, art = lock.art)
            val footer = footer(lock, now.toLocalTime(), locale)
            val variant = if (lock.layout == LockLayout.LOCK) DashboardLayout.Variant.LOCK else DashboardLayout.Variant.APP
            val fp = data.fingerprint(lock.layout.id, w, h, lock.mono, footer, lock.bottomInset)
            val state = State.read(ctx)
            val today = LocalDate.now().toEpochDay()
            val sink = sink()
            val existing = state.path?.let { File(it) }
            // `> Restore Boox screensaver` holds until a manual/adb publish or the feature is turned
            // off and on again: automatic requests keep the file current but never re-point.
            val autoPoint = lock.enabled && !state.restored
            if (!force && fp == state.fingerprint && existing != null && existing.isFile) {
                // Self-healing: re-point Boox at most once a day while the feature is on.
                val pointed = autoPoint && state.pointedDay != today && sinkPoint(ctx, sink, existing.path)
                if (pointed) state.copy(pointedPath = existing.path, pointedDay = today).write(ctx)
                skips++
                return Result(reason, "unchanged", existing.path, 0, w, h, 0, 0, 0, SystemClock.elapsedRealtime() - t0, pointed, null)
            }

            Fonts.load(ctx.resources)
            val r0 = SystemClock.elapsedRealtime()
            Trace.beginSection(Perf.LOCK_RENDER)
            val bmp = try {
                DashboardLayout.renderBitmap(w, h, data, footer, variant, lock.mono, lock.bottomInset)
            } finally {
                Trace.endSection()
            }
            renders++
            val r1 = SystemClock.elapsedRealtime()
            Trace.beginSection(Perf.LOCK_ENCODE)
            val bytes = try {
                ByteArrayOutputStream(256 * 1024).also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            } finally {
                Trace.endSection()
                bmp.recycle()
            }
            val r2 = SystemClock.elapsedRealtime()
            if (bytes.size > MAX_BYTES) {
                return Result(reason, null, null, bytes.size, w, h, r1 - r0, r2 - r1, 0, SystemClock.elapsedRealtime() - t0, false, "image too large (${bytes.size} B)")
            }
            Trace.beginSection(Perf.LOCK_WRITE)
            val path = try {
                write(ctx, bytes, state)
            } finally {
                Trace.endSection()
            }
            val r3 = SystemClock.elapsedRealtime()
            if (path == null) {
                return Result(reason, null, null, bytes.size, w, h, r1 - r0, r2 - r1, r3 - r2, SystemClock.elapsedRealtime() - t0, false, "could not write Pictures/$FILE_NAME")
            }
            // First publish, a new path, or a new day: tell the sleep screen. Manual/adb publishes
            // always do (an explicit "use this"); automatic ones only while the feature is on.
            val wantPoint = force || (autoPoint && (state.pointedPath != path || state.pointedDay != today))
            val pointed = wantPoint && sinkPoint(ctx, sink, path)
            State(
                fingerprint = fp, path = path,
                pointedPath = if (pointed) path else state.pointedPath,
                pointedDay = if (pointed) today else state.pointedDay,
                fallbackSeq = state.fallbackSeq,
                restored = state.restored && !pointed,
                lastReason = reason.name,
            ).write(ctx)
            return Result(reason, null, path, bytes.size, w, h, r1 - r0, r2 - r1, r3 - r2, SystemClock.elapsedRealtime() - t0, pointed, null)
        } finally {
            Trace.endSection()
        }
    }

    private fun sinkPoint(ctx: Context, sink: Sink, path: String): Boolean {
        val sent = try { sink.point(ctx, path) } catch (_: Exception) { false }
        if (sent) pointed++
        return sent
    }

    /** "Updated 10:15 · refreshes every 15 min" only when stamping; static data has no time in it. */
    fun footer(lock: LockscreenConfig, time: LocalTime, locale: Locale): String {
        val cadence = if (lock.enabled && lock.intervalMinutes > 0) "refreshes every ${lock.intervalMinutes} min" else "refreshes on unlock"
        return if (lock.stampRenderTime) "Updated ${DateTimeFormatter.ofPattern("HH:mm", locale).format(time)} · $cadence"
        else cadence.replaceFirstChar { it.uppercase(locale) }
    }

    /** The panel's physical size in portrait (824 x 1648 on the Palma), not the window size. */
    fun panelSize(ctx: Context): Pair<Int, Int> {
        val mode = try {
            ctx.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
        } catch (_: Exception) {
            null
        }
        val a = mode?.physicalWidth ?: ctx.resources.displayMetrics.widthPixels
        val b = mode?.physicalHeight ?: ctx.resources.displayMetrics.heightPixels
        return minOf(a, b) to maxOf(a, b)
    }

    fun picturesFile(): File = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FILE_NAME)

    /**
     * Write next file + rename over the stable name, so Boox never decodes a half-written file.
     * Owned by this app (created through the file API, no permission needed on API 30+). If that
     * fails (a file left by an earlier install that this one does not own), insert a new file
     * through MediaStore under a new name and return that path.
     */
    private fun write(ctx: Context, bytes: ByteArray, state: State): String? {
        val target = picturesFile()
        if (!TestHooks.lockForceFallback && writeAtomic(target, bytes)) return target.path
        return writeMediaStore(ctx, bytes, state)
    }

    private fun writeAtomic(target: File, bytes: ByteArray): Boolean = try {
        target.parentFile?.mkdirs()
        val next = File(target.parentFile, NEXT_NAME)
        FileOutputStream(next).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        next.renameTo(target) || run { next.delete(); false }
    } catch (_: Exception) {
        false
    }

    private fun writeMediaStore(ctx: Context, bytes: ByteArray, state: State): String? = try {
        val seq = state.fallbackSeq + 1
        val name = "tachyon-lockscreen-$seq.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val res = ctx.contentResolver
        val uri = res.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
        if (uri == null) null else {
            res.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no stream")
            res.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            // The previous fallback file is ours: remove it so only one stays.
            state.path?.takeIf { it != picturesFile().path }?.let { runCatching { File(it).delete() } }
            val actualName = res.query(uri, arrayOf(MediaStore.Images.Media.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: name
            State.pendingFallbackSeq = seq
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), actualName).path
        }
    } catch (_: Exception) {
        null
    }

    private fun batteryPercent(ctx: Context): Int = try {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level < 0 || scale <= 0) -1 else level * 100 / scale
    } catch (_: Exception) {
        -1
    }

    // ---------------------------------------------------------------- restore

    /**
     * `> Restore Boox screensaver`: point the sleep screen back at Boox's default image (when it
     * exists) and forget our pointer. The style chosen earlier in Boox settings cannot be read
     * back by an app; that part stays a manual step (plan E0b).
     */
    fun restore(ctx: Context): String {
        val def = File(TestHooks.lockBooxDefault ?: BOOX_DEFAULT)
        val sink = sink()
        if (sink === FileOnlySink) return "Not an Onyx device: nothing to restore"
        if (!def.exists()) return "Boox default image not found (${def.path})"
        val sent = sinkPoint(ctx, sink, def.path)
        if (!sent) return "Could not reach the Boox screensaver"
        // Held until `> Update lock screen` (or lockscreen.enabled off and on): no automatic re-point.
        State.read(ctx).copy(pointedPath = def.path, pointedDay = LocalDate.now().toEpochDay(), restored = true).write(ctx)
        return "Boox screensaver restored until > Update lock screen (style: set it in Boox settings)"
    }

    /** The feature was seen off (lock thread, from [arm]): a later re-enable points again. */
    private fun clearRestored(ctx: Context) {
        val s = State.read(ctx)
        if (s.restored) s.copy(restored = false).write(ctx)
    }

    // ---------------------------------------------------------------- cadence (WI-6)

    /**
     * Arm the next cadence tick: one non-wakeup [AlarmManager.setWindow] (RTC, 60 s window), so it
     * needs no permission and never wakes the device; a tick due while asleep is delivered on wake.
     * Cancels the alarm when the cadence is off. Returns the tick time (ms) or 0.
     */
    fun arm(ctx: Context, lock: LockscreenConfig, now: ZonedDateTime = ZonedDateTime.now()): Long {
        val app = ctx.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return 0
        val pi = PendingIntent.getBroadcast(
            app, 0, Intent(app, LockScreenReceiver::class.java).setAction(LockScreenReceiver.ACTION_TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val next = LockSchedule.nextTick(now, lock)?.toEpochMilli() ?: 0L
        if (!lock.enabled) clearRestored(app)
        if (next == 0L) {
            am.cancel(pi)
        } else {
            am.setWindow(AlarmManager.RTC, next, ALARM_WINDOW_MS, pi)
        }
        nextDueMs = next
        return next
    }

    /**
     * Config for a receiver: the running launcher's (when there is one), else the bundled default
     * merged with the startup snapshot of config.json (a cold process; lock thread).
     */
    fun loadConfig(ctx: Context): LauncherConfig {
        CommandReceiver.listener?.let { return it.currentConfig() }
        val def = io.github.akonan.tachyon.TestHooks.defaultConfig ?: try { ctx.assets.open("default-config.json").use { String(it.readBytes()) } } catch (_: Exception) { null }
        return ConfigLoader.load(def, OverrideSnapshot.read(ctx)).config
    }

    // ---------------------------------------------------------------- state

    private data class State(
        val fingerprint: String?,
        val path: String?,
        val pointedPath: String?,
        val pointedDay: Long,
        val fallbackSeq: Int,
        /** `> Restore Boox screensaver` is in effect: automatic requests do not re-point. */
        val restored: Boolean = false,
        /** What triggered the last write (MANUAL, ADB, UNLOCK, TICK, CATCH_UP): tells E6 which fired. */
        val lastReason: String = "",
    ) {
        fun write(ctx: Context) {
            val seq = maxOf(fallbackSeq, pendingFallbackSeq)
            val text = listOf(fingerprint ?: "", path ?: "", pointedPath ?: "", pointedDay.toString(), seq.toString(), if (restored) "restored" else "", lastReason).joinToString("\n")
            FileStorage.writeAtomic(File(ctx.filesDir, STATE_FILE), text.toByteArray())
        }

        companion object {
            @Volatile var pendingFallbackSeq = 0

            fun read(ctx: Context): State = try {
                val l = File(ctx.filesDir, STATE_FILE).readText().split("\n")
                State(
                    l[0].ifEmpty { null }, l[1].ifEmpty { null }, l[2].ifEmpty { null }, l[3].toLong(), l.getOrNull(4)?.toIntOrNull() ?: 0,
                    restored = l.getOrNull(5) == "restored", lastReason = l.getOrNull(6) ?: "",
                )
            } catch (_: Exception) {
                State(null, null, null, -1, 0)
            }
        }
    }

    /** Test seam: forget the stored state (next publish renders and points again). */
    internal fun resetStateForTest(ctx: Context) {
        File(ctx.filesDir, STATE_FILE).delete()
        synchronized(this) { lastStart = 0L }
    }

    /** Test seam: forget the gap only. */
    internal fun resetGapForTest() { synchronized(this) { lastStart = 0L } }

    /** Test seam: the stored "restored" marker and last trigger. */
    internal fun storedForTest(ctx: Context): Pair<Boolean, String> = State.read(ctx).let { it.restored to it.lastReason }
}
