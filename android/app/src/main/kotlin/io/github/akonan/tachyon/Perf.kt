package io.github.akonan.tachyon

import android.os.Process
import android.os.SystemClock
import android.os.Trace

/**
 * Trace section names (stable: Macrobenchmark `TraceSectionMetric` and scripts/perf.sh use them)
 * plus a tiny always-on latency recorder behind `> perf` ("Performance stats") and
 * `adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity`.
 *
 * Cost on the hot path: one or two `SystemClock.elapsedRealtimeNanos()` reads and a store into a
 * preallocated `LongArray` (no allocation, no locking, main thread only). Async trace sections
 * are emitted only while a trace is being recorded (`Trace.isEnabled()`). The instrumented test
 * `PerfOverheadTest` keeps one mark+record pair under 1 µs.
 */
object Perf {
    const val ON_CREATE = "tachyon.onCreate"
    const val INIT = "tachyon.init"
    const val PRELOAD = "tachyon.preload"
    const val FONTS = "tachyon.fonts"
    const val CONFIG_LOAD = "tachyon.configLoad"
    const val SNAPSHOT_LOAD = "tachyon.snapshotLoad"
    const val INDEX_BUILD = "tachyon.indexBuild"
    const val INDEX_REBUILD = "tachyon.indexRebuild"
    const val APPS_QUERY = "tachyon.appsQuery"
    const val FIRST_DRAW = "tachyon.firstDraw"
    const val DRAW = "tachyon.draw"
    /** LauncherView redrawn only because the clock's minute tick damaged it (software window). */
    const val DRAW_TICK = "tachyon.drawTick"
    const val CLOCK_DRAW = "tachyon.clockDraw"
    const val SEARCH = "tachyon.search"
    const val LAUNCH = "tachyon.launch"
    const val ACTIVATE = "tachyon.activate"
    const val STATE_CHANGE = "tachyon.stateChange"
    const val HOME_RESET = "tachyon.homeReset"
    /**
     * One per launcher-window traversal that drew pixels (a launcher view's onDraw ran in it).
     * Traversals with an empty dirty region (layout or insets only) are not counted; frames of
     * other windows (IME, system starting window, status bar) are not seen at all.
     */
    const val FRAME = "tachyon.frame"
    /** Inside a tachyon.draw that LauncherView did not ask for (system traversal or the clock's damage). */
    const val DRAW_EXTERNAL = "tachyon.drawExternal"
    /** Emitted inside a frame whose LauncherView damage was a partial rectangle (regions). */
    const val DAMAGE_PARTIAL = "tachyon.damagePartial"

    /** Lock-screen publisher (platform/LockScreen.kt): main-thread request, then the tachyon-lock thread. */
    const val LOCK_REQUEST = "tachyon.lockRequest"
    const val LOCK_PUBLISH = "tachyon.lockPublish"
    const val LOCK_RENDER = "tachyon.lockRender"
    const val LOCK_ENCODE = "tachyon.lockEncode"
    const val LOCK_WRITE = "tachyon.lockWrite"
    /** LockScreen class-initialised before the launcher's first frame (a bug; budget: count 0). */
    const val LOCK_EARLY_INIT = "tachyon.lockEarlyInit"
    /** Main-thread part of arming the cadence after the first frame (one executor post). */
    const val LOCK_ARM = "tachyon.lockArm"

    /** Async sections (begin and end on different callbacks). */
    const val KEY_TO_DRAW = "tachyon.keyToDraw"
    const val HOME_RESUME = "tachyon.homeResume"
    /**
     * Keyboard request (showIme) -> first insets callback that reports the IME visible with a
     * height ("open search -> keyboard ready"). Not emitted when the keyboard is already up.
     */
    const val IME_SHOWN = "tachyon.imeShown"

    // Sample kinds (ring buffers).
    const val STARTUP = 0 // process start -> first onDraw finished
    const val CREATE_TO_DRAW = 1 // onCreate -> first onDraw finished
    const val HOME = 2 // HOME intent / restart -> next frame committed
    const val QUERY = 3 // engine search + row build for one query
    const val LAUNCH_KIND = 4 // activation (tap/Enter/gesture) -> startActivity returned
    const val KEY = 5 // keystroke (IME commit or key event) -> onDraw finished
    const val IME = 6 // keyboard request -> insets report it visible
    const val IME_TOUCH = 7 // finger down that opened search -> insets report the keyboard visible
    const val KINDS = 8
    private const val RING = 32
    private val NAMES = arrayOf("Startup (process → first draw)", "onCreate → first draw", "HOME resume → frame", "Query (search + rows)", "Launch (activate → startActivity)", "Key → draw", "Keyboard request → shown", "Finger down → keyboard shown")
    /** Stable metric ids for the persistent log (platform/PerfLog.kt); index = sample kind. */
    @JvmField val IDS = arrayOf("startup", "create_to_draw", "home_resume", "query", "launch", "key_to_draw", "ime_request_to_shown", "ime_touch_to_shown")

    private val ring = LongArray(KINDS * RING)
    private val count = IntArray(KINDS)

    // Event log for the persistent perf log: every recorded sample with its time, kept until
    // [drainEvents] copies it out (PerfLog writes it to a daily file off the main thread).
    private const val EVENTS = 512
    private val evAt = LongArray(EVENTS)
    private val evDur = LongArray(EVENTS)
    private val evKind = ByteArray(EVENTS)
    private var evCount = 0
    private var evDrained = 0

    /** Process start (onCreate), uptime ms; kept for the existing summary and tests. */
    @JvmField var createUptime = 0L
    @JvmField var createNs = 0L
    @JvmField var firstDrawMs = -1L
    @JvmField var initMs = -1L
    @JvmField var lastSearchNs = 0L
    @JvmField var lastIndexBuildMs = -1L
    @JvmField var lastAppsQueryMs = -1L
    /** LockScreen was class-initialised after onCreate but before the first draw (must stay false). */
    @JvmField @Volatile var lockTouchedBeforeFirstDraw = false

    private var pendingInputNs = 0L
    private var startupRecorded = false
    private var keyCookie = 0
    private var homeStartNs = 0L
    private var activateNs = 0L
    private var imeShowNs = 0L
    private var imeCookie = 0
    /** MotionEvent.downTime (uptime ms) of the last touch on the launcher, and of the one that asked for the keyboard. */
    private var lastDownMs = 0L
    private var imeDownMs = 0L

    @JvmStatic
    fun now(): Long = SystemClock.elapsedRealtimeNanos()

    // ---------------------------------------------------------------- frames and damage
    //
    // Plain counters (main thread only, no allocation). Frames per interaction = the difference
    // of [frames] around it; damage = clip area of LauncherView.onDraw (in the software window the
    // clip is the dirty rectangle the surface reports). Instrumented tests and `> perf` read them.

    /** Launcher-window traversals that drew pixels (see [FRAME]); [traversals] counts all of them. */
    @JvmField var frames = 0
    @JvmField var traversals = 0
    @JvmField var viewDraws = 0
    /** Sum of LauncherView draw areas (px) and of the view's full area for the same draws. */
    @JvmField var damagePx = 0L
    @JvmField var damageFullPx = 0L
    @JvmField var partialDraws = 0
    @JvmField var fullInvalidates = 0
    @JvmField var partialInvalidates = 0
    @JvmField var skippedInvalidates = 0
    @JvmField var swallowedTaps = 0
    @JvmField var autoLaunches = 0
    /** Clip (dirty) rectangle of the last LauncherView draw. */
    @JvmField val lastDamage = android.graphics.Rect()

    /** ViewTreeObserver.OnDrawListener: a traversal is about to draw the launcher window. */
    fun markTraversal() {
        traversals++
        traversalOpen = true
    }

    /** A launcher view's onDraw: the first one in a traversal makes it a frame (pixels changed). */
    fun markWindowDrew() {
        if (!traversalOpen) return
        traversalOpen = false
        frames++
        if (TestHooks.recordDrawCauses) TestHooks.drawCauses += "frame"
        if (Trace.isEnabled()) { Trace.beginSection(FRAME); Trace.endSection() }
    }

    private var traversalOpen = false

    fun recordDamage(px: Long, full: Long) {
        viewDraws++
        damagePx += px
        damageFullPx += full
        if (px < full) {
            partialDraws++
            if (Trace.isEnabled()) { Trace.beginSection(DAMAGE_PARTIAL); Trace.endSection() }
        }
    }

    @JvmStatic
    fun record(kind: Int, ns: Long) {
        val c = count[kind]
        ring[kind * RING + (c and (RING - 1))] = ns
        count[kind] = c + 1
        val e = evCount and (EVENTS - 1)
        evAt[e] = now()
        evDur[e] = ns
        evKind[e] = kind.toByte()
        evCount++
    }

    /**
     * Copies the samples recorded since the last drain (at most the last [EVENTS]) into
     * [at] (elapsedRealtimeNanos), [dur] (ns) and [kind]; returns how many. Main thread.
     */
    fun drainEvents(at: LongArray, dur: LongArray, kind: IntArray): Int {
        val first = maxOf(evDrained, evCount - EVENTS)
        val n = minOf(evCount - first, at.size)
        for (i in 0 until n) {
            val e = (first + i) and (EVENTS - 1)
            at[i] = evAt[e]; dur[i] = evDur[e]; kind[i] = evKind[e].toInt()
        }
        evDrained = first + n
        return n
    }

    fun pendingEvents(): Int = evCount - evDrained

    const val MAX_EVENTS = EVENTS

    // ---------------------------------------------------------------- startup

    fun markCreate() {
        createUptime = SystemClock.uptimeMillis()
        createNs = now()
    }

    fun markFirstDraw() {
        val t = now()
        firstDrawMs = (t - createNs) / 1_000_000
        record(CREATE_TO_DRAW, t - createNs)
        // Process start in elapsedRealtime ms (fork of the zygote child). Only the process's first
        // frame is a startup; a recreated activity in the same process is onCreate → first draw only.
        val startMs = Process.getStartElapsedRealtime()
        if (startMs > 0 && !startupRecorded) record(STARTUP, t - startMs * 1_000_000)
        startupRecorded = true
    }

    // ---------------------------------------------------------------- keystrokes

    fun markInput() = markInputAt(now())

    /** Input that changed the query at [t] (elapsedRealtimeNanos); the first one since the last draw wins. */
    fun markInputAt(t: Long) {
        if (pendingInputNs == 0L) {
            pendingInputNs = t
            if (Trace.isEnabled()) Trace.beginAsyncSection(KEY_TO_DRAW, ++keyCookie)
        }
    }

    fun markDrawn() {
        val p = pendingInputNs
        if (p != 0L) {
            record(KEY, now() - p)
            pendingInputNs = 0L
            if (Trace.isEnabled()) Trace.endAsyncSection(KEY_TO_DRAW, keyCookie)
        }
    }

    // ---------------------------------------------------------------- HOME resume

    /** HOME intent or activity restart; finished by [homeFrameCommitted] (frame commit callback). */
    fun markHomeStart(): Boolean {
        if (homeStartNs != 0L) return false
        homeStartNs = now()
        if (Trace.isEnabled()) Trace.beginAsyncSection(HOME_RESUME, 1)
        return true
    }

    fun homeFrameCommitted() {
        val s = homeStartNs
        if (s == 0L) return
        homeStartNs = 0L
        val d = now() - s
        // A frame that comes much later (nothing changed, nothing drawn) is not a resume sample.
        if (d < 2_000_000_000L) record(HOME, d)
        if (Trace.isEnabled()) Trace.endAsyncSection(HOME_RESUME, 1)
    }

    // ---------------------------------------------------------------- keyboard ready

    /** The launcher asked for the keyboard while it was not visible; the first request since the last hide wins. */
    fun markImeRequested() {
        if (imeShowNs != 0L) return
        imeShowNs = now()
        // Opened by a touch (swipe or tap on the bar) only if that finger went down just before.
        val d = lastDownMs
        imeDownMs = if (d != 0L && SystemClock.uptimeMillis() - d < 2_000L) d else 0L
        if (Trace.isEnabled()) Trace.beginAsyncSection(IME_SHOWN, ++imeCookie)
    }

    /** Insets report the keyboard visible: ends the pending request, if any. */
    fun markImeShown() {
        val s = imeShowNs
        if (s == 0L) return
        imeShowNs = 0L
        record(IME, now() - s)
        val d = imeDownMs
        if (d != 0L) {
            imeDownMs = 0L
            record(IME_TOUCH, SystemClock.uptimeNanos() - d * 1_000_000)
        }
        if (Trace.isEnabled()) Trace.endAsyncSection(IME_SHOWN, imeCookie)
    }

    /** ACTION_DOWN on the launcher window: its [MotionEvent.getDownTime] (uptime ms). */
    fun markTouchDown(downTimeMs: Long) {
        lastDownMs = downTimeMs
    }

    /**
     * Hidden again before it showed: no in-app sample. The async trace slice is still closed (at the
     * hide) so traces stay balanced; benchmarks never hide before the keyboard shows.
     */
    fun cancelImeShown() {
        if (imeShowNs == 0L) return
        imeShowNs = 0L
        imeDownMs = 0L
        if (Trace.isEnabled()) Trace.endAsyncSection(IME_SHOWN, imeCookie)
    }

    // ---------------------------------------------------------------- activation (launch)

    fun beginActivate() {
        activateNs = now()
        Trace.beginSection(ACTIVATE)
    }

    fun endActivate() {
        Trace.endSection()
        val s = activateNs
        if (s != 0L) record(LAUNCH_KIND, now() - s)
        activateNs = 0L
    }

    fun recordQuery(ns: Long) {
        lastSearchNs = ns
        record(QUERY, ns)
    }

    // ---------------------------------------------------------------- reporting

    /** Last [n] samples of [kind], newest first, in ns. */
    fun samples(kind: Int, n: Int = RING): LongArray {
        val c = count[kind]
        val m = minOf(c, RING, n)
        return LongArray(m) { ring[kind * RING + ((c - 1 - it) and (RING - 1))] }
    }

    fun sampleCount(kind: Int) = count[kind]

    private fun fmt(ns: Long): String = when {
        ns >= 10_000_000 -> "${ns / 1_000_000} ms"
        ns >= 1_000_000 -> "%.1f ms".format(ns / 1e6)
        else -> "${ns / 1000} µs"
    }

    fun summary(): List<String> {
        val out = ArrayList<String>()
        for (k in 0 until KINDS) {
            val s = samples(k)
            if (s.isEmpty()) {
                out += "${NAMES[k]}: no samples"
                continue
            }
            val sorted = s.copyOf().also { it.sort() }
            val n = sorted.size
            out += "${NAMES[k]}: last ${fmt(s[0])} · p50 ${fmt(sorted[n / 2])} · max ${fmt(sorted[n - 1])} (n=${count[k]})"
            if (k == STARTUP || k == HOME || k == LAUNCH_KIND || k == IME || k == IME_TOUCH) {
                out += "  recent: " + s.take(6).joinToString(" ") { fmt(it) }
            }
        }
        out += "Init off main: ${if (initMs >= 0) "$initMs ms" else "n/a"}"
        out += "App list query: ${if (lastAppsQueryMs >= 0) "$lastAppsQueryMs ms" else "n/a"}"
        out += "Index build: ${if (lastIndexBuildMs >= 0) "$lastIndexBuildMs ms" else "n/a"}"
        if (lockTouchedBeforeFirstDraw) out += "Lock screen: touched before the first frame (bug)"
        val pct = if (damageFullPx > 0) damagePx * 100 / damageFullPx else 0
        out += "Frames: $frames ($traversals traversals) · view draws $viewDraws ($partialDraws partial) · damage $pct% of full · invalidates full $fullInvalidates / partial $partialInvalidates / skipped $skippedInvalidates · taps swallowed $swallowedTaps"
        return out
    }
}
