package io.github.akonan.tachyon.platform

import android.app.ActivityManager
import android.app.ApplicationStartInfo
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import io.github.akonan.tachyon.Perf
import java.io.File
import java.io.PrintWriter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Persistent performance log: the samples behind `> perf` plus the system's own record of each
 * launcher start (ApplicationStartInfo, Android 15), appended to one CSV file per day in
 * `files/perf/`, kept for [KEEP_DAYS] days.
 *
 * Nothing is written on the hot path. [scheduleFlush] (from onStop) copies the new samples out of
 * [Perf] on the main thread (≤ 512 array reads) a few seconds after the launcher left the screen,
 * so the app the user just opened draws first, and hands the rows to the io thread.
 *
 * Columns: `time,metric,ms,detail` (local time, ISO 8601). Metric ids are [Perf.IDS] and
 * `system_start_cold|warm|hot` (launch intent → first frame, as the system timed it; detail is
 * the start reason). Read it with `> Export perf log` (Download/tachyon-perf-*.csv) or
 * `adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity perflog`.
 */
object PerfLog {
    private const val DIR = "perf"
    private const val KEEP_DAYS = 30L
    private const val FLUSH_DELAY_MS = 5_000L
    /** A cold start's launch intent comes shortly before the process is forked. */
    private const val COLD_SLACK_NS = 5_000_000_000L
    const val HEADER = "time,metric,ms,detail"

    private val day = DateTimeFormatter.ISO_LOCAL_DATE
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")

    private var scheduled = false
    private val at = LongArray(Perf.MAX_EVENTS)
    private val dur = LongArray(Perf.MAX_EVENTS)
    private val kind = IntArray(Perf.MAX_EVENTS)

    /** Main thread. Flushes once, [FLUSH_DELAY_MS] from now, unless one is already queued. */
    fun scheduleFlush(ctx: Context) {
        if (scheduled) return
        scheduled = true
        val app = ctx.applicationContext
        AppGraph.main.postDelayed({ flushNow(app, null) }, FLUSH_DELAY_MS)
    }

    /** Main thread. Drains [Perf] and writes on the io thread; [then] runs on the io thread afterwards. */
    fun flushNow(ctx: Context, then: Runnable?) {
        scheduled = false
        val n = Perf.drainEvents(at, dur, kind)
        // Convert elapsedRealtime to wall time once, here, so the io thread needs no Perf state.
        val offsetNs = System.currentTimeMillis() * 1_000_000 - SystemClock.elapsedRealtimeNanos()
        val rows = ArrayList<Row>(n)
        for (i in 0 until n) rows += Row((at[i] + offsetNs) / 1_000_000, Perf.IDS[kind[i]], dur[i], "")
        AppGraph.io.execute {
            try {
                write(ctx, rows + systemStarts(ctx, offsetNs))
            } catch (_: Exception) {
                // A full disk or a missing service must never take the launcher down.
            }
            then?.run()
        }
    }

    private class Row(val wallMs: Long, val metric: String, val ns: Long, val detail: String)

    private fun dir(ctx: Context) = File(ctx.filesDir, DIR).apply { mkdirs() }

    /** Launch timestamp of the newest system start already logged by this process. */
    @Volatile private var lastStartNs = 0L

    /**
     * Starts of this process (its cold start, then each warm or hot start) not logged yet. io thread.
     *
     * The system keeps start records across reboots and their timestamps are elapsedRealtime of
     * the boot they happened in, so older records cannot be placed in time. The list is newest
     * first; walk it until the record that started this process (or anything older than it, or
     * of another process) and stop there.
     */
    private fun systemStarts(ctx: Context, offsetNs: Long): List<Row> {
        val am = ctx.getSystemService(ActivityManager::class.java) ?: return emptyList()
        val infos = try { am.getHistoricalProcessStartReasons(32) } catch (_: Exception) { return emptyList() }
        val myPid = Process.myPid()
        val procStartNs = Process.getStartElapsedRealtime() * 1_000_000
        val nowNs = SystemClock.elapsedRealtimeNanos()
        val last = lastStartNs
        var newest = last
        var prev = Long.MAX_VALUE
        val out = ArrayList<Row>()
        for (info in infos) {
            // A cold start is recorded before the process has a pid.
            if (info.pid != myPid && !(info.pid == 0 && info.startType == ApplicationStartInfo.START_TYPE_COLD)) break
            val ts = info.startupTimestamps
            val launch = ts[ApplicationStartInfo.START_TIMESTAMP_LAUNCH] ?: continue
            if (launch > nowNs || launch > prev || launch < procStartNs - COLD_SLACK_NS) break
            prev = launch
            if (launch > last) {
                val frame = ts[ApplicationStartInfo.START_TIMESTAMP_FIRST_FRAME]
                val type = when (info.startType) {
                    ApplicationStartInfo.START_TYPE_COLD -> "cold"
                    ApplicationStartInfo.START_TYPE_WARM -> "warm"
                    ApplicationStartInfo.START_TYPE_HOT -> "hot"
                    else -> null
                }
                if (frame != null && frame >= launch && type != null) {
                    out += Row((launch + offsetNs) / 1_000_000, "system_start_$type", frame - launch, reason(info.reason))
                    if (launch > newest) newest = launch
                }
            }
            if (info.startType == ApplicationStartInfo.START_TYPE_COLD) break // this process began here
        }
        lastStartNs = newest
        return out
    }

    private fun reason(r: Int) = when (r) {
        ApplicationStartInfo.START_REASON_LAUNCHER -> "launcher"
        ApplicationStartInfo.START_REASON_START_ACTIVITY -> "activity"
        ApplicationStartInfo.START_REASON_BROADCAST -> "broadcast"
        ApplicationStartInfo.START_REASON_SERVICE -> "service"
        ApplicationStartInfo.START_REASON_BOOT_COMPLETE -> "boot"
        else -> "reason$r"
    }

    private fun write(ctx: Context, rows: List<Row>) {
        if (rows.isEmpty()) return
        val zone = ZoneId.systemDefault()
        val d = dir(ctx)
        var file: File? = null
        var w: PrintWriter? = null
        try {
            for (r in rows.sortedBy { it.wallMs }) {
                val t = Instant.ofEpochMilli(r.wallMs).atZone(zone)
                val f = File(d, "perf-${day.format(t)}.csv")
                if (f != file) {
                    w?.close()
                    val fresh = !f.exists()
                    w = PrintWriter(java.io.FileOutputStream(f, true).bufferedWriter())
                    if (fresh) w.println(HEADER)
                    file = f
                }
                w!!.println("${stamp.format(t)},${r.metric},${"%.2f".format(java.util.Locale.ROOT, r.ns / 1e6)},${r.detail}")
            }
        } finally {
            w?.close()
        }
        prune(d, LocalDate.now(zone).minusDays(KEEP_DAYS))
    }

    private fun prune(d: File, before: LocalDate) {
        d.listFiles { f -> f.name.startsWith("perf-") && f.name.endsWith(".csv") }?.forEach { f ->
            val date = try { LocalDate.parse(f.name.removePrefix("perf-").removeSuffix(".csv"), day) } catch (_: Exception) { return@forEach }
            if (date.isBefore(before)) f.delete()
        }
    }

    /** Daily files, oldest first. io thread. */
    private fun files(ctx: Context): List<File> =
        dir(ctx).listFiles { f -> f.name.startsWith("perf-") && f.name.endsWith(".csv") }?.sortedBy { it.name } ?: emptyList()

    /** All logged rows as one CSV (one header). io thread. */
    fun dumpTo(ctx: Context, out: PrintWriter) {
        out.println(HEADER)
        for (f in files(ctx)) f.useLines { lines -> lines.drop(1).forEach { out.println(it) } }
    }

    /**
     * Main thread: flushes, then writes everything to Download/tachyon-perf-<date>.csv through
     * MediaStore (no storage permission needed). [done] gets the path, or null, on the main thread.
     */
    fun export(ctx: Context, done: (String?) -> Unit) {
        val app = ctx.applicationContext
        flushNow(app) {
            val path = try { writeDownload(app) } catch (_: Exception) { null }
            AppGraph.main.post { done(path) }
        }
    }

    private fun writeDownload(ctx: Context): String? {
        val name = "tachyon-perf-${day.format(LocalDate.now())}.csv"
        val res = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = res.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return null
        res.openOutputStream(uri)?.use { os -> PrintWriter(os.bufferedWriter()).use { dumpTo(ctx, it) } } ?: return null
        res.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        val actual = res.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: name
        return "${Environment.DIRECTORY_DOWNLOADS}/$actual"
    }
}
