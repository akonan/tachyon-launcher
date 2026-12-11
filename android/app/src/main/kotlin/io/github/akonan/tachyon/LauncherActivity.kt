package io.github.akonan.tachyon

import android.app.Activity
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.database.ContentObserver
import android.graphics.drawable.ColorDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.os.LocaleList
import android.os.Process
import android.os.StrictMode
import android.os.SystemClock
import android.os.Trace
import android.provider.Settings
import android.text.Selection
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsAnimationControlListener
import android.view.WindowInsetsAnimationController
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.akonan.tachyon.core.HomePin
import io.github.akonan.tachyon.core.LauncherEngine
import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.Gesture
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.config.ConfigEditor
import io.github.akonan.tachyon.core.config.DateFormats
import io.github.akonan.tachyon.core.config.LauncherConfig
import io.github.akonan.tachyon.core.config.Renderer
import io.github.akonan.tachyon.core.config.Severity
import io.github.akonan.tachyon.core.config.Theme
import io.github.akonan.tachyon.core.json.JsonObject
import io.github.akonan.tachyon.core.platform.Clock
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.ParsedQuery
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.core.search.SearchItem
import io.github.akonan.tachyon.core.search.SearchResults
import io.github.akonan.tachyon.core.search.SpecialResult
import io.github.akonan.tachyon.platform.AndroidExecutor
import io.github.akonan.tachyon.platform.AppCatalog
import io.github.akonan.tachyon.platform.AppGraph
import io.github.akonan.tachyon.platform.CatalogSnapshot
import io.github.akonan.tachyon.platform.CommandReceiver
import io.github.akonan.tachyon.platform.ConfigFileProvider
import io.github.akonan.tachyon.platform.DeviceControls
import io.github.akonan.tachyon.platform.FileStorage
import io.github.akonan.tachyon.platform.LockScreen
import io.github.akonan.tachyon.platform.OverrideSnapshot
import io.github.akonan.tachyon.platform.Preload
import io.github.akonan.tachyon.platform.PanelKind
import io.github.akonan.tachyon.platform.PerfLog
import io.github.akonan.tachyon.platform.ProfileWriter
import io.github.akonan.tachyon.platform.SecretFile
import io.github.akonan.tachyon.platform.UiHost
import io.github.akonan.tachyon.ui.ClockView
import io.github.akonan.tachyon.ui.DashboardLayout
import io.github.akonan.tachyon.ui.Fonts
import io.github.akonan.tachyon.ui.LauncherView
import io.github.akonan.tachyon.ui.Ui
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.Callable

/**
 * The HOME activity. One plain Activity, no Application subclass, no support libraries.
 *
 * Startup: config, fonts, frecency and the persisted catalog snapshot load on the io thread
 * while the main thread sets up the window; the first frame already shows resolved pins and
 * search works immediately. The live LauncherApps query runs after the first frame and repaints
 * only if something changed.
 *
 * HOME press: [onNewIntent] resets to Home with one state change (no recreate, no I/O). Leaving
 * the launcher (app launch) resets to Home in [onStop] while invisible, so coming back costs no
 * extra repaint.
 */
class LauncherActivity : Activity(), LauncherView.Listener, UiHost, CommandReceiver.Listener {

    internal enum class State { HOME, SEARCH, SHEET }
    private enum class SheetKind { ACTIONS, PICKER, INFO, KEYS, DASH_EDIT }

    /** One row of a sheet (Actions, pickers, info lists). [run] null = not runnable. */
    private class SheetEntry(val title: String, val value: String? = null, val verb: String? = null, val run: (() -> ActionResult?)? = null)

    /**
     * A sheet: the 03-actions layout (label, heading, rows stacked upward, back + filter field).
     * Entry 0 sits directly above the bar. [returnQuery] is the search to go back to (null: Home).
     */
    private class Sheet(
        val kind: SheetKind,
        val label: String,
        val title: String,
        val placeholder: String,
        val hint: String,
        val entries: List<SheetEntry>,
        val returnQuery: String?,
        val selectable: Boolean = true,
    )

    internal lateinit var engine: LauncherEngine
    private lateinit var catalog: AppCatalog
    private lateinit var executor: AndroidExecutor
    private lateinit var ui: Ui
    private lateinit var root: FrameLayout
    internal lateinit var view: LauncherView
    private lateinit var clock: ClockView
    private lateinit var imm: InputMethodManager

    internal var state = State.HOME
        private set
    private var sheet: Sheet? = null
    private val sheetRows = IntArray(LauncherView.MAX_ROWS)
    private lateinit var device: DeviceControls
    private lateinit var keys: KeyRouter
    private var audio: AudioManager? = null
    private var dashboard: DashboardLayout? = null
    /** Device values for the Commands rows, read once when the screen opens (binder calls). */
    private val commandValues = HashMap<BuiltinCommand, String?>()
    private var lastScreen: Screen? = null
    /** Mode ids of the cards on the Modes screen, bottom-first. */
    private var cardModeIds: Array<String> = emptyArray()
    @Volatile private var defaultConfigText: String? = null

    // Test seams (androidTest, same module): read-only views of state plus the back action.
    @Volatile internal var executorWrapped = false
        private set
    /** Incremented on the main thread after every config (re)load or edit. */
    internal var configLoads = 0
        private set
    internal val searchScreen: Screen get() = results.screen
    internal fun handleBack() = onBack()
    /** The HOME-press path (onNewIntent is protected). */
    internal fun deliverIntent(intent: Intent) = onNewIntent(intent)
    internal val imeWanted: Boolean get() = wantIme
    internal val imeShownNow: Boolean get() = imeVisible
    internal val isStartedForTest: Boolean get() = started
    private val results = SearchResults(64)
    private var lastQuery: String? = null

    // Row model for the list layout (search results, actions, info lines).
    private var rowKind = IntArray(LauncherView.MAX_ROWS)
    private var rowIndex = IntArray(LauncherView.MAX_ROWS)
    private var listSelection: SelectionInfo? = null
    private var secretCommand: SecretCommand? = null

    private var pins: List<HomePin> = emptyList()
    /** `home.theme` as last applied, and the top inset of a display cutout (px). */
    private var theme = Theme.LIGHT
    private var cutoutTop = 0
    private var dateFormatter: DateTimeFormatter? = null
    private var dateFormatPattern = ""
    private var timeFormatter: DateTimeFormatter? = null
    /** Battery/Wi-Fi line, kept current by [statusReceiver] (no binder calls on the HOME path). */
    private var batteryText = ""
    private var wifiEnabled: Boolean? = null
    private var destroyed = false
    private var firstStart = true
    @Volatile private var started = false
    /** A LauncherApps change arrived while stopped: refresh on the next start. */
    @Volatile private var catalogDirty = false
    @Volatile private var lastCatalogRefresh = 0L
    private var receiversRegistered = false
    private var clockStale = false
    private var lastLocales: LocaleList? = null
    /** Query for which the user confirmed a word jump ("dash", "mode"): only then the screen opens. */
    private var confirmedJump: String? = null
    /** Hardware-accelerated window (renderer layer/gpu) vs software window (renderer window). */
    private var hwWindow = true
    /** home.renderer changed between software and hardware window: this instance is being replaced. */
    private var rendererSwitchPending = false

    // Lock-screen publish after unlock (WI-5). Process start counts as an unlock.
    private var lockUnlockPending = true
    private var lockScreenOnPending = false
    private var lockPosted = false
    private var lockRetries = 0
    /** An UNLOCK request was refused once (busy, or inside the gap): one more try after the gap. */
    private var lockDropRetried = false
    /** Last touch/key/query edit (uptime ms): a pending publish waits while the user is busy. */
    private var lastInputUptime = 0L
    /** The cadence alarm was armed by this activity (LockScreen is loaded only when the feature is on). */
    private var lockArmed = false

    // Insets / IME.
    private var navBottom = 0
    private var statusTop = 0
    private var imeBottom = 0
    private var imeVisible = false
    private var imePending = false
    private var imeGuess = 0
    private var wantIme = false

    /** `eink.panel` resolved to "not e-ink" ([PanelKind]): the LCD-only behaviours below may run. */
    private var lcdPanel = false
    /** System transition animation scale (LCD only; 1 until read) and the window flag that follows it. */
    private var transitionScale = 1f
    private var wallpaperFlag = false
    private var scaleObserver: ContentObserver? = null


    // ------------------------------------------------------------------ lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        requestEarlyVsync()
        Perf.markCreate()
        Trace.beginSection(Perf.ON_CREATE)
        super.onCreate(null) // stateNotNeeded: never restore view state
        AppGraph.init(this)
        enableStrictModeInDebug()
        catalog = AppCatalog(this)
        device = DeviceControls(this)
        executor = AndroidExecutor(this, this, catalog, device)
        imm = getSystemService(InputMethodManager::class.java)

        // Background: fonts, config, frecency, snapshot, index (the engine is handed to the main
        // thread through Future.get(), which is a happens-before edge).
        val init = AppGraph.io.submit(Callable { initInBackground() })

        // Main thread meanwhile: window setup.
        window.setDecorFitsSystemWindows(false)
        // No root background: the opaque theme windowBackground is already white, so each frame
        // fills the screen once (a second full-screen fill per keystroke cost ~2 ms in software).
        root = FrameLayout(this)
        executor.root = root
        executor.onStaleCatalog = { requestCatalogRefresh(0) }
        view = LauncherView(this)
        clock = ClockView(this)
        clock.isClickable = false
        clock.isFocusable = false
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(clock, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.setOnApplyWindowInsetsListener { _, insets -> onInsets(insets) }
        // Frames per interaction: every traversal is noted here; it counts as a frame (and gets a
        // tachyon.frame trace slice) only if a launcher view then draws in it (Perf.markWindowDrew).
        root.viewTreeObserver.addOnDrawListener(frameCounter)

        val boot = init.get()
        engine = boot.engine
        // Software window unless the config asks for hardware rendering (must precede setContentView
        // and the window being added; switching later recreates the activity).
        hwWindow = engine.config.home.renderer != Renderer.WINDOW
        if (hwWindow) {
            window.setFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        }
        jumpCut = Exp.JUMP_CUT && intent?.getBooleanExtra(EXTRA_JUMP_CUT, false) == true
        // An instance started with the option can only come from adoptJumpCut, which checked the assistant.
        assistantActive = jumpCut
        if (jumpCut) jumpCutAttempts = 0
        lcdPanel = !PanelKind.isEink(engine.config.eink.panel)
        transitionScale = boot.transitionScale
        applyWallpaperTransition()
        imeGuess = boot.imeGuess
        dateFormatter = boot.dateFormatter
        batteryText = boot.batteryText
        wifiEnabled = boot.wifiEnabled
        lastLocales = resources.configuration.locales
        dateFormatPattern = engine.config.home.dateFormat
        theme = engine.config.home.theme
        val dark = wantDark(resources.configuration)
        ui = Ui(resources.displayMetrics.widthPixels, dark = dark)
        // The theme's own background already matches unless home.theme overrides the system.
        if (dark != isNight(resources.configuration)) window.setBackgroundDrawable(ColorDrawable(ui.paper))
        view.ui = ui
        clock.ui = ui
        view.listener = this
        view.clockRegionTap = ::onClockRegionTap
        engine.onChanged = { onEngineChanged() }
        keys = KeyRouter(engine, { runKey(it) }, { selectableCount() > 0 }, { audioActive() })
        keys.onLogged = { if (sheet?.kind == SheetKind.KEYS) showKeyLog() }

        applyConfigToViews()
        updateClock(force = true)
        setContentView(root)
        applySystemBars()
        view.firstDrawListener = ::onFirstDraw
        Perf.initMs = boot.initMs
        Trace.endSection()
    }

    private val frameCounter = android.view.ViewTreeObserver.OnDrawListener { Perf.markTraversal() }

    private class Boot(
        val engine: LauncherEngine,
        val imeGuess: Int,
        val dateFormatter: DateTimeFormatter?,
        val initMs: Long,
        val batteryText: String,
        val wifiEnabled: Boolean?,
        val transitionScale: Float,
    )

    private fun initInBackground(): Boot {
        Trace.beginSection(Perf.INIT)
        val t0 = SystemClock.uptimeMillis()
        try {
            // Process start already loaded most of this (Preload); null when it did not, or is stale.
            val pre = Preload.take()
            Fonts.load(resources)
            // Secrets load lazily on first use (SecretFile.get): only HTTP actions need them.
            val secrets = AppGraph.secrets
            val wrap = TestHooks.wrapExecutor
            executorWrapped = wrap != null
            val exec = wrap?.invoke(executor) ?: executor
            val engine = LauncherEngine(AppGraph.storage, Clock.SYSTEM, secrets, exec)
            Trace.beginSection(Perf.CONFIG_LOAD)
            try {
                // No index yet: Home needs only the resolver (pins); the index is built right after
                // the engine reaches the main thread (or on the first search, whichever is first).
                // The override comes from the internal snapshot (external storage can be slow or
                // not yet mounted right after boot); the external file is compared after the first frame.
                if (pre != null) {
                    defaultConfigText = pre.defaultText
                    loadedOverride = pre.overrideText
                    engine.applyConfig(pre.load, buildIndex = false)
                } else {
                    val def = readDefaultConfig()
                    if (TestHooks.defaultConfig == null) defaultConfigText = def
                    val over = OverrideSnapshot.read(this)
                    loadedOverride = over
                    engine.loadConfig(def, over, buildIndex = false)
                }
                engine.loadState()
            } finally {
                Trace.endSection()
            }
            val snap = if (pre != null) pre.snapshot.also { catalog.current = it } else catalog.readSnapshot()
            if (snap != null) engine.setAppsDeferred(snap.appEntries, snap.shortcuts)
            val imeGuess = pre?.imeGuess ?: (AppGraph.storage.read(IME_FILE)?.trim()?.toIntOrNull() ?: 0)
            // Warm java.time and the formatter off the main thread. The pattern was validated by
            // the config parser against a ZonedDateTime; DateFormats never throws.
            val df = pre?.dateFormatter ?: DateFormats.formatter(engine.config.home.dateFormat, Locale.getDefault()).also { it.format(ZonedDateTime.now()) }
            // Battery + Wi-Fi for the first frame: binder calls, so here and not on main.
            val battery = if (pre != null) pre.battery else registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val wifi = if (pre != null) pre.wifiEnabled else readWifiEnabled()
            // LCD panels only: the HOME transition follows the system animation scale (one settings read).
            val scale = if (Exp.WALLPAPER_TRANSITION && !PanelKind.isEink(engine.config.eink.panel)) readTransitionScale() else 1f
            return Boot(engine, imeGuess, df, SystemClock.uptimeMillis() - t0, batteryLine(battery, wifi), wifi, scale)
        } finally {
            Trace.endSection()
        }
    }

    private fun readDefaultConfig(): String? = TestHooks.defaultConfig ?: defaultConfigText ?: try {
        assets.open("default-config.json").use { String(it.readBytes()) }
    } catch (_: Exception) {
        null
    }

    internal fun overrideFile(): File? = OverrideSnapshot.externalFile(this)

    private fun readOverrideState(): OverrideSnapshot.External = OverrideSnapshot.readExternalState(this)

    /**
     * The override text the engine currently has (null = none). Compared with the external file
     * after the first frame; equal text never reloads (so no extra repaint on a normal start).
     */
    @Volatile private var loadedOverride: String? = null

    /** The external storage was not readable at the last check: retry on the next start. */
    @Volatile private var overrideCheckPending = false
    @Volatile private var overrideRetries = 0

    /**
     * io thread, after the first frame (and on the next start while the storage was unreadable):
     * pick up a config.json changed while the launcher was not running. Unreadable or unmounted
     * storage is "unknown", never "no config.json": the snapshot and the loaded config stay.
     */
    private fun checkOverrideChanged() {
        val state = readOverrideState()
        if (!state.known) {
            overrideCheckPending = true
            // Right after boot the storage may mount a little later: retry a few times while in front.
            if (overrideRetries++ < OVERRIDE_RETRIES) {
                AppGraph.main.postDelayed({ if (!destroyed && overrideCheckPending) AppGraph.io.execute { checkOverrideChanged() } }, OVERRIDE_RETRY_MS)
            }
            return
        }
        overrideCheckPending = false
        overrideRetries = 0
        val ext = state.text
        if (ext == loadedOverride) return
        OverrideSnapshot.write(this, ext)
        val def = readDefaultConfig()
        AppGraph.main.post {
            if (destroyed || ext == loadedOverride) return@post
            loadedOverride = ext
            engine.loadConfig(def, ext)
            applyConfigToViews()
            armLockCadence()
            configLoads++
            updateClock(force = true)
            applySystemBars()
        }
    }

    private fun onFirstDraw() {
        Perf.markFirstDraw()
        // The first frame is the complete Home (pins come from the snapshot), so it is also
        // "fully drawn". Reported inside that frame: TTFD = TTID, and no extra frame is needed
        // (a posted report after the frame left TTFD undefined on warm starts).
        reportFullyDrawn()
        view.post {
            // home.theme set while the app was not running (a pushed config.json): fix the starting window for next time.
            if (theme != Theme.SYSTEM && ui.dark != isNight(resources.configuration)) syncAppNightMode()
            CommandReceiver.listener = this
            buildIndexInBackground()
            registerStatusReceivers()
            catalog.register(AppGraph.bgHandler) {
                // While stopped (an app in front) only remember it: the refresh would compete with
                // that app, and nothing is visible here anyway.
                if (started) AppGraph.io.execute { refreshCatalog(false) } else catalogDirty = true
            }
            AppGraph.io.execute { refreshCatalog(false) }
            AppGraph.io.execute { checkOverrideChanged() }
            AppGraph.io.execute { ProfileWriter.writeOnce(this) }
            watchTransitionScale()
            adoptJumpCut()
            // Lock screen (off by default): never before this point, so nothing of it is on the
            // cold-start path. Arms the awake cadence and handles "process start = unlock".
            armLockCadence()
            maybePublishLock()
        }
    }

    /** The search index, built off the cold-start critical path; a search before it lands builds it inline. */
    private fun buildIndexInBackground() {
        if (!engine.indexStale) return
        val cfg = engine.config
        val apps = engine.apps
        val sc = engine.shortcuts
        AppGraph.io.execute {
            Trace.beginSection(Perf.INDEX_BUILD)
            val idx = engine.prepareIndex(cfg, apps, sc)
            Trace.endSection()
            AppGraph.main.post {
                if (!destroyed && engine.indexStale && engine.config === cfg && engine.apps === apps) {
                    engine.installIndex(idx, apps, sc)
                }
            }
        }
    }

    /** Queue a catalog refresh after [delayMs] (lets the resume frame and the launched app go first). */
    private fun requestCatalogRefresh(delayMs: Long) {
        catalogDirty = false
        AppGraph.main.postDelayed({ if (!destroyed) AppGraph.io.execute { refreshCatalog(false) } }, delayMs)
    }

    override fun onStart() {
        super.onStart()
        started = true
        // No binder calls here: the receivers stay registered for the activity's lifetime and keep
        // the battery/Wi-Fi text current; this only formats the time (repaints only if it changed).
        if (!firstStart && clockStale) {
            clockStale = false
            updateClock(force = false)
        }
        if (!firstStart && overrideCheckPending) AppGraph.io.execute { checkOverrideChanged() }
        if (!firstStart) {
            // The LauncherApps callback covers changes; a periodic safety net covers missed ones.
            if (catalogDirty || SystemClock.uptimeMillis() - lastCatalogRefresh > CATALOG_MAX_AGE_MS) requestCatalogRefresh(CATALOG_REFRESH_DELAY_MS)
        }
        firstStart = false
    }

    override fun onStop() {
        super.onStop()
        started = false
        inFront = false
        view.cancelCoalesced()
        if (lockPosted) {
            // Left with a publish pending: run it a little later; nothing of the launcher is visible.
            // Cancelled by onResume (a quick return lets lockPublishRunnable decide, idle-aware).
            view.removeCallbacks(lockPublishRunnable)
            lockPosted = false
            AppGraph.main.removeCallbacks(lockStoppedRunnable)
            AppGraph.main.postDelayed(lockStoppedRunnable, LOCK_STOPPED_DELAY_MS)
        }
        if (state != State.HOME || view.pinSelected >= 0 || view.status != null) goHome()
        engine.saveState() // writes only what changed (usually nothing, or frecency after a launch)
        if (Perf.pendingEvents() > 0) PerfLog.scheduleFlush(this) // a few seconds later, off the main thread
    }

    override fun onDestroy() {
        // A replaced instance (clear-task relaunch) is destroyed right before the new one is created.
        requestEarlyVsync()
        destroyed = true
        if (receiversRegistered) runCatching { unregisterReceiver(statusReceiver) }
        catalog.unregister()
        scaleObserver?.let { runCatching { contentResolver.unregisterContentObserver(it) } }
        scaleObserver = null
        if (CommandReceiver.listener === this) CommandReceiver.listener = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        requestEarlyVsync()
        // First thing, while the system is still collecting the HOME transition: no animation for it.
        if (jumpCut && assistantActive && lcdPanel && transitionScale > 0f && engine.config.home.jumpCut) @Suppress("DEPRECATION") overridePendingTransition(0, 0)
        super.onNewIntent(intent)
        setIntent(intent)
        // HOME press (whether already in front or brought to front): one state change to Home.
        if (intent.hasCategory(Intent.CATEGORY_HOME) || Intent.ACTION_MAIN == intent.action) {
            if (homeOnHome(intent) && isPristineHome() && engine.config.home.homeOpensSearch) {
                // HOME while Home is already showing (Launcher3's all-apps toggle): search with the
                // keyboard. From any app, HOME HOME is "search"; HOME again closes it.
                openSearch("", showKeyboard = true)
                return
            }
            if (!isPristineHome()) startHomeSample()
            goHome()
        }
    }

    /**
     * HOME pressed while Home itself is what the user sees (Launcher3's all-apps toggle rule):
     * resumed since the last stop ([inFront]), holding window focus (no notification shade,
     * Boox control centre, translucent or dialog activity, or focused multi-window peer over
     * it), and not brought to front from another task.
     *
     * [inFront] cannot be cleared in onPause: the system pauses a resumed activity right before
     * delivering onNewIntent (measured on API 36), so the HOME press itself arrives "paused".
     * Window focus is what tells the two cases apart. Coming from another app the intent arrives
     * after onRestart/onStart but before onResume, so [inFront] is still false then.
     */
    private fun homeOnHome(intent: Intent): Boolean =
        inFront && intent.hasCategory(Intent.CATEGORY_HOME) && hasWindowFocus() &&
            (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0

    /** Resumed since the last stop. */
    private var inFront = false
    internal val inFrontForTest: Boolean get() = inFront

    override fun onRestart() {
        requestEarlyVsync()
        super.onRestart()
        startHomeSample()
    }

    /**
     * The first frame of a start is drawn in a Choreographer frame, and the vsync for it is only
     * requested when the window asks for its first traversal, at the end of the launch transaction.
     * A display tick that passes while the main thread is still creating or resuming the activity
     * is then lost and the frame waits for the next one (up to 16.7 ms on a 60 Hz panel). Asking
     * for the vsync at the first lifecycle callback instead lets that tick queue behind the launch
     * work; the traversal is picked up by it as soon as the main thread is free. The callback
     * itself does nothing: no invalidation, no buffer, no panel update. One shot per start.
     */
    private fun requestEarlyVsync() {
        if (Exp.EARLY_VSYNC) android.view.Choreographer.getInstance().postFrameCallback(NO_FRAME_WORK)
    }

    /** Perf: HOME intent / restart until the next frame is committed (`> perf`, tachyon.homeResume). */
    private fun startHomeSample() {
        // Hardware window: ends at the frame commit; software window: LauncherView.onDraw ends it.
        if (Perf.markHomeStart() && hwWindow) root.viewTreeObserver.registerFrameCommitCallback(homeCommitted)
    }

    private val homeCommitted = Runnable { Perf.homeFrameCommitted() }

    /** `adb shell dumpsys activity io.github.akonan.tachyon/.LauncherActivity` prints the perf samples. */
    override fun dump(prefix: String, fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
        if (args != null && "perflog" in args) {
            // `dumpsys activity io.github.akonan.tachyon/.LauncherActivity perflog`: the persistent log as CSV.
            // flushNow is main-thread only (it drains Perf's buffers, which the main thread writes),
            // and dump runs on a binder thread: post it, then wait for the io-thread write.
            val done = java.util.concurrent.CountDownLatch(1)
            val flush = Runnable { PerfLog.flushNow(this) { done.countDown() } }
            // On the main thread already: flush inline (the wait below only needs the io thread).
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) flush.run()
            else AppGraph.main.post(flush)
            done.await(3, java.util.concurrent.TimeUnit.SECONDS)
            PerfLog.dumpTo(this, writer)
            writer.flush()
            return
        }
        writer.println("${prefix}Tachyon perf")
        for (line in Perf.summary()) writer.println("$prefix  $line")
        // Layout for benchmarks (tap a pin / row / the bar by position; no accessibility tree needed).
        val layout = ArrayList<String>()
        var lock = ""
        var panel = ""
        var renderer = ""
        val fill = Runnable {
            // Renderer actually drawing this window (the ViewRootImpl's), next to what the config asks for.
            val lt = when (root.layerType) { View.LAYER_TYPE_SOFTWARE -> "software"; View.LAYER_TYPE_HARDWARE -> "hardware"; else -> "none" }
            renderer = "renderer config=${engine.config.home.renderer.id} hwWindow=$hwWindow vri=${if (window.decorView.isHardwareAccelerated) "hw" else "sw"} layer=$lt finishing=$isFinishing"
            view.describeLayout(layout); layout.add(0, "state ${state.name.lowercase()} ${view.mode.name.lowercase()}")
            // For LockScreenBenchmark-style checks that a publish is really pending in a measured window.
            lock = "lockPending unlock=$lockUnlockPending screenOn=$lockScreenOnPending posted=$lockPosted"
            panel = "panel config=${engine.config.eink.panel.id} lcd=$lcdPanel instantIme=${Exp.INSTANT_IME && lcdPanel} wallpaperFlag=$wallpaperFlag transitionScale=$transitionScale jumpCut=$jumpCut assistant=$assistantActive fmt=${window.attributes.format}"
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) fill.run()
        else {
            val latch = java.util.concurrent.CountDownLatch(1)
            AppGraph.main.post { try { fill.run() } finally { latch.countDown() } }
            latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
        }
        writer.println("$prefix  $lock")
        writer.println("$prefix  $renderer")
        writer.println("$prefix  $panel")
        writer.println("${prefix}Tachyon layout")
        for (line in layout) writer.println("$prefix  $line")
        if (args?.contains("--full") == true) super.dump(prefix, fd, writer, args)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        applySystemBars()
        if (state == State.SEARCH && wantIme && !imeVisible) showIme()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Locale change: relabel apps (AppCatalog drops its label cache when the locale tag
        // differs) and re-create the date format. Other changes (keyboard, uiMode, ...) need no
        // app-list query.
        val locales = newConfig.locales
        if (locales != lastLocales) {
            lastLocales = locales
            dateFormatPattern = ""
            updateClock(force = true)
            AppGraph.io.execute { refreshCatalog(false) }
        }
        val w = resources.displayMetrics.widthPixels
        val dark = wantDark(newConfig)
        if (w != 0 && (w / 412f != ui.u || dark != ui.dark)) setUi(Ui(w, dark = dark))
    }

    private fun isNight(c: Configuration) = c.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** `home.theme`: dark, or system while the phone's dark theme is on. */
    private fun wantDark(c: Configuration) = when (engine.config.home.theme) {
        Theme.LIGHT -> false
        Theme.DARK -> true
        Theme.SYSTEM -> isNight(c)
    }

    /** New metrics or colours: both views, the window background and the bar icons follow. */
    private fun setUi(next: Ui) {
        val recolor = next.dark != ui.dark
        ui = next
        // The dashboard layout keeps its Ui; a new one is made the next time the dashboard opens.
        dashboard = null
        if (view.mode == LauncherView.Mode.DASH) view.dashboard = DashboardLayout(ui).also { dashboard = it }
        view.ui = ui
        clock.ui = ui
        sizeClock()
        if (recolor) {
            window.setBackgroundDrawable(ColorDrawable(ui.paper))
            applySystemBars()
            applyInsetsToViews()
            clock.invalidate()
        }
    }

    /**
     * Tell the system which night mode this app uses, so the starting window (drawn by the
     * system from the theme before any of our code runs) has the same background as Home.
     * Persisted by the system; called only when `home.theme` changes or disagrees at start.
     */
    private fun syncAppNightMode() {
        val mode = when (engine.config.home.theme) {
            Theme.LIGHT -> UiModeManager.MODE_NIGHT_NO
            Theme.DARK -> UiModeManager.MODE_NIGHT_YES
            Theme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        }
        AppGraph.io.execute {
            try {
                getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
            } catch (_: Exception) {
            }
        }
    }

    private fun enableStrictModeInDebug() {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectActivityLeaks().penaltyLog().build())
    }

    // ------------------------------------------------------------------ catalog

    /** io thread: reconcile with LauncherApps; swap the index on main only when it changed. */
    private fun refreshCatalog(forceLabels: Boolean) {
        // Background priority: never compete with the UI thread or the app the user just opened.
        // (The io thread also runs cold-start init at normal priority, so restore it afterwards.)
        val tid = Process.myTid()
        val prio = Process.getThreadPriority(tid)
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        try {
            refreshCatalogInner(forceLabels)
        } finally {
            Process.setThreadPriority(prio)
        }
    }

    private fun refreshCatalogInner(forceLabels: Boolean) {
        lastCatalogRefresh = SystemClock.uptimeMillis()
        val next: CatalogSnapshot = catalog.refresh(forceLabels) ?: return
        // Racy read of an immutable snapshot; the main-thread post below re-checks it.
        val cfg: LauncherConfig = engine.config
        Trace.beginSection(Perf.INDEX_REBUILD)
        val t0 = SystemClock.uptimeMillis()
        val apps = next.appEntries
        val idx = engine.prepareIndex(cfg, apps, next.shortcuts)
        Perf.lastIndexBuildMs = SystemClock.uptimeMillis() - t0
        Trace.endSection()
        AppGraph.main.post {
            if (destroyed) return@post
            if (engine.config === cfg) engine.installIndex(idx, apps, next.shortcuts) else engine.setCatalog(apps, next.shortcuts)
            onCatalogChanged()
        }
    }

    private fun onCatalogChanged() {
        refreshPins()
        if (state == State.SEARCH) {
            val sel = view.selected
            refreshSearch()
            view.selected = sel.coerceIn(0, maxOf(0, view.rowCount - 1))
            view.invalidate()
        }
    }

    override fun onResume() {
        super.onResume()
        inFront = true
        releaseAutoLaunchHold()
        if (lockUnlockPending || lockScreenOnPending) {
            AppGraph.main.removeCallbacks(lockStoppedRunnable)
            maybePublishLock()
        }
        // Coming back from a Settings panel: the Commands values may have changed.
        if (state == State.SEARCH && results.screen == Screen.COMMANDS) readCommandValuesAsync()
    }

    private fun onEngineChanged() {
        refreshPins()
    }

    /** Recompute Home pins; repaint only if the visible labels changed. */
    private fun refreshPins() {
        pins = engine.homePins()
        val labels = Array(pins.size) { pins[it].label }
        val resolved = BooleanArray(pins.size) { pins[it].resolved }
        // First run: no pins and no config.json yet. Any config file, even one without pins, ends it.
        val tips = pins.isEmpty() && loadedOverride == null
        if (tips != view.showTips) {
            view.showTips = tips
            if (state == State.HOME) view.invalidate()
        }
        if (!labels.contentEquals(view.pinLabels) || !resolved.contentEquals(view.pinResolved)) {
            view.pinResolved = resolved
            view.pinLabels = labels
            if (state == State.HOME) view.invalidate()
        }
    }

    // ------------------------------------------------------------------ config

    private fun applyConfigToViews() {
        val home = engine.config.home
        if ((home.renderer != Renderer.WINDOW) != hwWindow && ::ui.isInitialized && !rendererSwitchPending) {
            // Window-level rendering can only change with a new window (see switchRenderer).
            rendererSwitchPending = true
            AppGraph.main.post { switchRenderer() }
        }
        lcdPanel = !PanelKind.isEink(engine.config.eink.panel)
        applyWallpaperTransition()
        if (home.theme != theme) {
            theme = home.theme
            syncAppNightMode()
            val dark = wantDark(resources.configuration)
            if (dark != ui.dark) setUi(Ui(resources.displayMetrics.widthPixels, dark = dark))
        }
        val layer = if (home.renderer == Renderer.LAYER) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_NONE
        if (root.layerType != layer) root.setLayerType(layer, null)
        clock.showDate = home.showDate
        clock.showClock = home.showClock
        clock.showBattery = home.showBattery
        clock.ui = ui // recompute layout with the flags
        view.pinBold = home.bold
        view.pinAlignment = home.alignment
        view.homeHint = home.hint
        val eink = engine.config.eink
        view.damageRegions = eink.damage == io.github.akonan.tachyon.core.config.Damage.REGIONS
        view.coalesceMs = eink.coalesceMs
        val dt = engine.gestureAction(Gesture.DOUBLE_TAP)
        view.doubleTapEnabled = dt != null && dt != Action.None
        if (dateFormatPattern != home.dateFormat) dateFormatPattern = ""
        timeFormatter = DateTimeFormatter.ofPattern(if (home.clock24h) "H:mm" else "h:mm", Locale.getDefault())
        sizeClock()
        refreshPins()
        view.relayout()
    }

    /**
     * The renderer belongs to the window's ViewRootImpl and is chosen once, when the window is added
     * ([hwWindow] in onCreate). recreate() does not change it: the relaunch preserves the window and
     * its ViewRootImpl, so the old renderer stayed until the process died (seen with gfxinfo: gpu
     * config + reload drew 0 hardware frames). A new activity instance gets a new window. Only runs
     * when the window kind actually changes (window <-> layer/gpu), never on an ordinary reload.
     *
     * In front: finish and start Home again at once, without a transition. Stopped (an app in
     * front): only finish; the next HOME creates the new instance, so nothing is started over the
     * app the user is in.
     */
    private fun switchRenderer() {
        if (destroyed || isFinishing) return
        val restart = started
        finish()
        if (restart) {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setClass(this, LauncherActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
    }

    /** Test hook: whether this window draws with the hardware renderer (the ViewRootImpl's, not the flag). */
    internal val windowHardwareAccelerated: Boolean get() = window.decorView.isHardwareAccelerated
    internal val rootLayerTypeForTest: Int get() = root.layerType
    internal val startedForTest: Boolean get() = started

    private fun sizeClock() {
        val lp = clock.layoutParams
        val h = clock.preferredHeight()
        if (lp.height != h) {
            lp.height = h
            clock.layoutParams = lp
        }
        view.clockBottom = clock.contentBottom
    }

    private fun reloadConfig(): ActionResult {
        AppGraph.io.execute {
            val def = readDefaultConfig()
            val ext = readOverrideState()
            if (!ext.known) {
                // Never replace the user's config with defaults because the storage is not ready.
                AppGraph.main.post { if (!destroyed) showStatus("config.json not readable (storage not ready); config kept", true) }
                return@execute
            }
            overrideCheckPending = false
            val over = ext.text
            OverrideSnapshot.write(this, over)
            AppGraph.main.post {
                if (destroyed) return@post
                loadedOverride = over
                val r = engine.loadConfig(def, over)
                applyConfigToViews()
                adoptJumpCut()
                armLockCadence()
                configLoads++
                updateClock(force = true)
                applySystemBars()
                if (state == State.SEARCH) { refreshSearch(); view.selected = defaultSelection() }
                val msg = when {
                    r.issues.isEmpty() -> if (r.overrideApplied) "Config reloaded (with your config.json)" else "Config reloaded (defaults)"
                    else -> "Config reloaded with ${r.issues.size} problem(s): > Config errors"
                }
                showStatus(msg, r.hasErrors)
            }
        }
        return ActionResult.Ok("Reloading config…")
    }

    override fun onReloadRequested() {
        reloadConfig()
    }

    override fun currentConfig(): LauncherConfig = engine.sharedConfig

    // ------------------------------------------------------------------ window, insets, IME

    private fun applySystemBars() {
        val c = window.insetsController ?: return
        if (engine.config.home.showStatusBar) {
            c.show(WindowInsets.Type.statusBars())
        } else {
            c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsets.Type.statusBars())
        }
        val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        c.setSystemBarsAppearance(if (ui.dark) 0 else light, light)
    }

    private fun onInsets(insets: WindowInsets): WindowInsets {
        val sys = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        navBottom = sys.bottom
        // Hidden status bar: always 0. Before the window gets insets control its first layout can
        // still carry the previous app's status inset; following it would relayout and repaint
        // once more right after the first frame (a second e-ink update on cold start). Bars shown
        // transiently by a swipe overlay the window and never change insets anyway.
        statusTop = if (::engine.isInitialized && !engine.config.home.showStatusBar) 0 else insets.getInsets(WindowInsets.Type.statusBars()).top
        // A notch or punch-hole camera. Unlike the status inset it does not depend on which bars
        // are showing, so the first layout already has the final value. 0 on the Palma.
        cutoutTop = insets.getInsets(WindowInsets.Type.displayCutout()).top
        imeVisible = insets.isVisible(WindowInsets.Type.ime())
        imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom
        if (imeVisible && !wantIme) {
            // The keyboard arrived after we stopped wanting it (HOME / swipe down while it was
            // still animating in on a slow e-ink panel): send it away again.
            hideImeNow()
        }
        if (imeVisible && imeBottom > 0) {
            Perf.markImeShown()
            imePending = false
            if (imeBottom != imeGuess) {
                imeGuess = imeBottom
                AppGraph.storage.write(IME_FILE, imeBottom.toString())
            }
        }
        applyInsetsToViews()
        return WindowInsets.CONSUMED
    }

    private fun applyInsetsToViews() {
        // Every screen starts screenTop (36 units) below topInset; 16 of them stay below a cutout.
        val top = maxOf(statusTop, cutoutTop - ui.px(20f).toInt()).toFloat()
        view.topInset = top
        clock.topInset = top
        sizeClock()
        val bottom = when {
            state == State.HOME -> navBottom
            // Full-screen layouts (Modes, Dashboard, sheets) never sit above the keyboard.
            state == State.SEARCH && !wantsKeyboard() -> navBottom
            state == State.SHEET && !wantIme -> navBottom
            imeVisible -> maxOf(navBottom, imeBottom)
            imePending && imeGuess > 0 -> maxOf(navBottom, imeGuess)
            else -> navBottom
        }
        view.bottomInset = bottom.toFloat()
    }

    private val imeTimeout = Runnable {
        if (imePending) {
            imePending = false
            applyInsetsToViews()
        }
    }

    private fun showIme() {
        wantIme = true
        val instant = Exp.INSTANT_IME && lcdPanel
        if (!imeVisible) {
            Perf.markImeRequested()
            imePending = true
            view.removeCallbacks(imeTimeout)
            view.postDelayed(imeTimeout, 800)
        }
        view.requestFocus()
        imeRequested = true
        val c = window.insetsController ?: return
        // Every time: the system sets the scale again whenever the developer setting changes.
        setInstantKeyboard(instant)
        c.show(WindowInsets.Type.ime())
    }

    // ---- Instant keyboard (LCD panels only; `eink.panel`) ----
    //
    // The system slides the keyboard in over about 200 ms. That animation runs in this process
    // (InsetsController) with the process-wide animator duration scale, which the system sets from
    // the developer setting. On an LCD panel the launcher sets that scale to 0 for itself before it
    // asks for the keyboard, so the keyboard appears at rest, like every other state change here.
    // Tachyon has no animation of its own, so nothing else is affected, and the launcher still draws
    // exactly one frame for the open. (Taking control of the IME insets instead was 10 ms faster
    // but made InsetsController invalidate the whole window: a second frame with the same pixels.)
    // The setter is not public API: where it is missing the keyboard simply slides in as usual.
    // An e-ink panel keeps the system's value.

    private var animatorZeroed = false

    private fun setInstantKeyboard(on: Boolean) {
        if (!on && !animatorZeroed) return
        val scale = if (on) 0f else Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val setter = ANIMATOR_SCALE_SETTER ?: return
        if (runCatching { setter.invoke(null, scale) }.isSuccess) animatorZeroed = on
    }

    // ---- Wallpaper-style HOME transition (LCD panels with system animations on) ----
    //
    // A HOME return is a task-level transition the app cannot style: an opaque window gets the
    // 500 ms task-to-front animation (Home slides in), a window with FLAG_SHOW_WALLPAPER the
    // 225 ms wallpaper-open one, in which Home stands still at full opacity and the app slides
    // away over it. The opaque white window covers the wallpaper at all times, so it is never
    // seen. With system animations off, or on an e-ink panel, the flag is never set.

    // ---- HOME as a cut (LCD panels, animations on, Tachyon chosen as the digital assistant) ----
    //
    // A task-level transition cannot be styled by an app, with one exception in the system: an
    // activity that was STARTED by the active assistant with the "override task transition" option
    // keeps that right for its lifetime, and its overridePendingTransition(0, 0) then removes the
    // animation of the HOME return on both sides. So once per process, after the first frame, this
    // activity replaces itself with a self-start that carries the option. The option key is not
    // public API: if a system ignores or refuses it, HOME simply keeps the 225 ms transition.

    /** This instance was started with the override option (see [adoptJumpCut]). */
    private var jumpCut = false
    /** Tachyon is the active assistant (read off the main thread after the first frame and on every config reload). */
    private var assistantActive = false

    /** After the first frame and after a config reload: take up or drop the cut as the settings say. */
    private fun adoptJumpCut() {
        if (!Exp.JUMP_CUT || destroyed) return
        if (!lcdPanel || !engine.config.home.jumpCut) return
        AppGraph.io.execute {
            val active = io.github.akonan.tachyon.platform.TachyonAssistService.isActive(this)
            AppGraph.main.post {
                assistantActive = active
                if (!active || jumpCut || jumpCutAttempts >= JUMP_CUT_MAX_ATTEMPTS) return@post
                if (destroyed || isFinishing || !started) return@post
                jumpCutAttempts++
                // finish() first: with singleTask a start would otherwise be delivered to this instance.
                // If the start is refused, the system brings Home back by itself (without the option).
                finish()
                try {
                    startActivity(
                        // No component: only an implicit HOME intent makes an app-started activity the
                        // home activity (ActivityRecord.setActivityType); with one it lands in an
                        // ordinary task and the next HOME press replaces it.
                        Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_HOME)
                            .setPackage(packageName)
                            .putExtra(EXTRA_JUMP_CUT, true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                        Bundle().apply { putBoolean("android:activity.overrideTaskTransition", true) },
                    )
                    overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                } catch (_: Exception) {
                    // Not the assistant after all, or the option is refused.
                }
            }
        }
    }

    private fun applyWallpaperTransition() {
        val want = Exp.WALLPAPER_TRANSITION && lcdPanel && transitionScale > 0f
        if (want == wallpaperFlag) return
        wallpaperFlag = want
        window.setFlags(if (want) WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER else 0, WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }

    private fun readTransitionScale(): Float = try {
        Settings.Global.getFloat(contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
    } catch (_: Exception) {
        1f
    }

    /** After the first frame: follow changes of the system transition animation scale. */
    private fun watchTransitionScale() {
        if (!Exp.WALLPAPER_TRANSITION || scaleObserver != null || destroyed) return
        val o = object : ContentObserver(AppGraph.main) {
            override fun onChange(selfChange: Boolean) {
                AppGraph.io.execute {
                    val v = readTransitionScale()
                    AppGraph.main.post {
                        if (destroyed) return@post
                        transitionScale = v
                        applyWallpaperTransition()
                    }
                }
            }
        }
        scaleObserver = o
        AppGraph.io.execute {
            runCatching { contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE), false, o) }
        }
    }

    private fun hideIme() {
        wantIme = false
        imePending = false
        Perf.cancelImeShown()
        view.removeCallbacks(imeTimeout)
        // Always ask, not only when visible: a show requested a moment ago may still be on its way.
        if (imeVisible || imeRequested) hideImeNow()
    }

    /** True from a show request until the next hide (the insets may not have reported it yet). */
    private var imeRequested = false

    private fun hideImeNow() {
        imeRequested = false
        window.insetsController?.hide(WindowInsets.Type.ime())
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun setQuery(text: String) {
        val e = view.editable
        if (e.toString() == text) return
        e.replace(0, e.length, text)
        Selection.setSelection(e, e.length)
        imm.restartInput(view)
    }

    // ------------------------------------------------------------------ state changes

    private fun isPristineHome() =
        state == State.HOME && view.pinSelected < 0 && view.status == null && view.editable.isEmpty() && !view.flashBlack

    private fun goHome() {
        if (isPristineHome()) {
            hideIme()
            return
        }
        Trace.beginSection(Perf.HOME_RESET)
        autoLaunched = false
        autoLaunchHold = false
        state = State.HOME
        sheet = null
        keys.testerOpen = false
        lastQuery = null
        lastScreen = null
        confirmedJump = null
        setQuery("")
        setPasswordInput(false)
        view.maskFrom = -1
        // A sheet or the Commands screen leaves its own placeholder ("Filter actions") in the bar.
        view.placeholder = SEARCH_PLACEHOLDER
        view.mode = LauncherView.Mode.HOME
        view.pinSelected = -1
        view.status = null
        clock.visibleOnScreen = true
        hideIme()
        updateBackCallback()
        applyInsetsToViews()
        view.invalidate()
        Trace.endSection()
    }

    /**
     * Open search with [initial] as the query. [allApps] (`builtin:allApps`) shows every app A-Z
     * instead of the empty-query recents; the first keystroke replaces it with a normal search.
     */
    private fun openSearch(initial: String, showKeyboard: Boolean = engine.config.search.autoShowKeyboard, confirmJump: Boolean = false, allApps: Boolean = false) {
        Trace.beginSection(Perf.STATE_CHANGE)
        if (confirmJump) confirmedJump = initial
        autoLaunched = false
        autoLaunchHold = false
        state = State.SEARCH
        sheet = null
        keys.testerOpen = false
        setQuery(initial)
        view.status = null
        clock.visibleOnScreen = false
        lastQuery = null
        lastScreen = null
        if (allApps) showAllApps() else runSearch(initial)
        view.selected = defaultSelection()
        view.scroll = 0
        if (showKeyboard && wantsKeyboard()) showIme() else hideIme()
        updateBackCallback()
        applyInsetsToViews()
        view.invalidate()
        Trace.endSection()
    }

    /** A paged app drawer: the keyboard stays down so the list has the screen; a tap on the bar brings it up. */
    private fun openAllApps() = openSearch("", showKeyboard = false, allApps = true)

    /** Modes and Dashboard are full-screen layouts: the keyboard would cover them. */
    private fun wantsKeyboard() = results.screen != Screen.MODES && results.screen != Screen.DASHBOARD

    /** The configured word that jumps to [screen] ("mode", "dash" by default). */
    private fun jumpWord(screen: Screen): String {
        val target = if (screen == Screen.MODES) io.github.akonan.tachyon.core.config.JumpTarget.MODES else io.github.akonan.tachyon.core.config.JumpTarget.DASHBOARD
        return engine.config.search.jumps.entries.firstOrNull { it.value == target && it.key[0].isLetterOrDigit() }?.key
            ?: engine.config.search.jumps.entries.firstOrNull { it.value == target }?.key
            ?: if (screen == Screen.MODES) "mode" else "dash"
    }

    /** Open Modes or Dashboard (confirmed jump): full-screen layout, keyboard hidden. */
    private fun openScreen(screen: Screen) = openSearch(jumpWord(screen), showKeyboard = false, confirmJump = true)

    /** Secret value in the field: restart the IME session with a password variation (and back). */
    private fun setPasswordInput(on: Boolean) {
        if (view.passwordInput == on) return
        view.passwordInput = on
        // Posted: this can run inside an InputConnection callback.
        view.post { imm.restartInput(view) }
    }

    // ------------------------------------------------------------------ sheets (actions, pickers, info)

    /** The open sheet (and the sheets it opened) came from the all-apps list: Back returns there. */
    private var sheetReturnsAllApps = false

    private fun openSheet(s: Sheet) {
        Trace.beginSection(Perf.STATE_CHANGE)
        if (state != State.SHEET) sheetReturnsAllApps = state == State.SEARCH && results.isAllApps && view.editable.isEmpty()
        state = State.SHEET
        sheet = s
        keys.testerOpen = s.kind == SheetKind.KEYS
        lastQuery = null
        setQuery("")
        view.maskFrom = -1
        view.mode = LauncherView.Mode.SCREEN
        view.screenLabel = s.label
        view.screenTitle = s.title
        view.placeholder = s.placeholder
        view.screenHint = s.hint
        view.fieldPrompt = null
        view.fieldSkip = 0
        view.barButton = null
        view.showCaret = false
        view.selectedGlyph = false
        view.status = null
        clock.visibleOnScreen = false
        buildSheetRows()
        view.selected = if (s.selectable && view.rowCount > 0) 0 else -1
        view.scroll = 0
        hideIme()
        updateBackCallback()
        applyInsetsToViews()
        view.invalidate()
        Trace.endSection()
    }

    /** Rows of the current sheet matching the filter field, entry 0 nearest the bar. */
    private fun buildSheetRows() {
        val s = sheet ?: return
        val f = view.editable.toString().trim()
        var n = 0
        for (i in s.entries.indices) {
            if (n >= LauncherView.MAX_ROWS) break
            val e = s.entries[i]
            if (f.isNotEmpty() && !e.title.contains(f, ignoreCase = true)) continue
            sheetRows[n] = i
            view.rowTitle[n] = e.title
            view.rowValue[n] = e.value
            view.rowType[n] = null
            view.rowVerb[n] = e.verb
            rowKind[n] = if (e.run != null) ROW_SHEET else ROW_NONE
            n++
        }
        view.rowCount = n
    }

    private fun closeSheet() {
        val s = sheet ?: return goHome()
        val q = s.returnQuery
        when {
            q == null -> goHome()
            q.isEmpty() && sheetReturnsAllApps -> openAllApps()
            else -> openSearch(q, showKeyboard = false, confirmJump = q == confirmedJump)
        }
    }

    private fun returnQuery(): String? = when (state) {
        State.SEARCH -> view.editable.toString()
        State.SHEET -> sheet?.returnQuery
        State.HOME -> null
    }

    /** Plain lines (first line at the top), e.g. performance stats or config problems. */
    private fun openInfo(label: String, title: String, lines: List<String>) {
        openSheet(
            Sheet(
                SheetKind.INFO, label, title, "Filter", "Back returns",
                lines.asReversed().map { SheetEntry(it) }, returnQuery(), selectable = false,
            ),
        )
    }

    private fun openActions(item: SearchItem?) {
        if (item == null) {
            showStatus("Select a result first")
            return
        }
        openActions(item, item.title, item.packageName)
    }

    /** Actions for a search item or a Home pin ([item] null): 03-actions. */
    private fun openActions(item: SearchItem?, title: String, pkg: String?) {
        val sel = SelectionInfo(item?.id ?: "pin:$title", title, pkg)
        listSelection = sel
        val entries = ArrayList<SheetEntry>()
        // Bottom-first: default action nearest the thumb, destructive Uninstall at the top.
        val open = item?.action ?: pins.firstOrNull { it.label == title }?.action
        if (open != null) entries += SheetEntry("Open", verb = "DEFAULT") {
            if (item != null) engine.open(item, null) else engine.run(open, "", sel)
        }
        val isApp = item == null || item.kind == ItemKind.APP
        if (pkg != null && isApp) {
            for (s in engine.shortcuts) {
                if (s.packageName != pkg) continue
                entries += SheetEntry(s.shortLabel, verb = "RUN") { engine.run(Action.LaunchShortcut(pkg, null, s.shortcutId), "", sel) }
            }
        }
        if (isApp) {
            val pinned = pins.any { (pkg != null && it.packageName == pkg) || it.label.equals(title, ignoreCase = true) }
            entries += if (pinned) SheetEntry("Unpin from home", verb = "RUN") { unpin(title, pkg); null }
            else SheetEntry("Pin to home", verb = "RUN") { pin(title, pkg); null }
        } else if (item != null && ConfigEditor.pinActionFor(item) != null) {
            // App shortcuts ("Slack: #dailies") and custom actions pin as an action, under their title.
            entries += if (isActionPinned(title)) SheetEntry("Unpin from home", verb = "RUN") { unpin(title, null); null }
            else SheetEntry("Pin to home", verb = "RUN") { pinItem(item); null }
        }
        val hideKey = pkg ?: item?.id
        if (hideKey != null) {
            val hidden = hideKey in engine.config.search.hidden
            entries += if (hidden) SheetEntry("Show in search", verb = "RUN") { unhide(hideKey, title); null }
            else SheetEntry("Hide from search", verb = "RUN") { hide(hideKey, title); null }
        }
        if (pkg != null) {
            entries += SheetEntry("App info", verb = "OPEN") { engine.run(Action.Builtin(BuiltinCommand.APP_INFO), "", sel) }
            entries += SheetEntry("Uninstall", verb = "RUN") { engine.run(Action.Builtin(BuiltinCommand.UNINSTALL), "", sel) }
        }
        openSheet(Sheet(SheetKind.ACTIONS, "ACTIONS FOR", title, "Filter actions", "Hold the smart key on any result", entries, returnQuery()))
    }

    private fun openKeyTester() {
        openSheet(Sheet(SheetKind.KEYS, "KEY TESTER", "Keys", "Press any key", "Back exits · unknown keys are logged here", emptyList(), returnQuery(), selectable = false))
        showKeyLog()
    }

    private fun showKeyLog() {
        // Newest nearest the bar.
        val lines = keys.log
        val n = minOf(lines.size, LauncherView.MAX_ROWS)
        for (i in 0 until n) {
            val line = lines.elementAt(i)
            val tab = line.indexOf('\t')
            view.rowTitle[i] = if (tab < 0) line else line.substring(0, tab)
            view.rowValue[i] = if (tab < 0) null else line.substring(tab + 1)
            view.rowType[i] = null
            view.rowVerb[i] = null
            rowKind[i] = ROW_NONE
        }
        if (n == 0) {
            view.rowTitle[0] = "Press any key (volume, smart key, page keys)"
            view.rowValue[0] = null; view.rowType[0] = null; rowKind[0] = ROW_NONE
        }
        view.rowCount = maxOf(n, 1)
        view.selected = -1
        view.invalidate()
    }

    private fun openPicker(title: String, options: List<Pair<String, () -> ActionResult>>, current: String? = null) {
        val entries = options.map { (label, run) ->
            SheetEntry(label, value = if (label.equals(current, ignoreCase = true)) "Current" else null, verb = "SET") {
                val r = run()
                closeSheet()
                r
            }
        }
        openSheet(Sheet(SheetKind.PICKER, "SET", title, "Filter", "Volume keys move · Enter sets", entries, returnQuery()))
    }

    private fun openDashboardEdit() {
        val cur = engine.config.dashboard.art
        val entries = ArrayList<SheetEntry>()
        for (art in listOf("none", "rings", "waves", "dots").asReversed()) {
            entries += SheetEntry("Art: " + art.replaceFirstChar { it.uppercase() }, value = if (art == cur) "Current" else null, verb = "SET") {
                editOverride({ o, m -> ConfigEditor.setDashboardArt(o, m, art) }) { msg -> openScreen(Screen.DASHBOARD); showStatus(msg) }
                null
            }
        }
        entries.add(0, SheetEntry("Update lock screen", verb = "RUN") { updateLockScreen() })
        entries += SheetEntry("Edit config file", value = "Countdown, stats, Remember", verb = "OPEN") { editConfigFile() }
        openSheet(Sheet(SheetKind.DASH_EDIT, "EDIT", "Dashboard", "Filter", "Sample data until the endpoint exists", entries, jumpWord(Screen.DASHBOARD)))
    }

    private fun onBack() {
        when (state) {
            State.HOME -> Unit
            State.SEARCH -> goHome()
            State.SHEET -> closeSheet()
        }
    }

    private val backCallback = OnBackInvokedCallback { onBack() }
    private var backRegistered = false

    private fun updateBackCallback() {
        val want = state != State.HOME
        if (want == backRegistered) return
        if (want) onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback)
        else onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback)
        backRegistered = want
    }

    // ------------------------------------------------------------------ search

    private fun runSearch(q: String) {
        Trace.beginSection(Perf.SEARCH)
        val t0 = System.nanoTime()
        // Word jumps open their screen only once confirmed (Enter / row tap / command); typing
        // "dash" on the way to "Dashlane" stays in search with the keyboard up.
        if (confirmedJump != null && confirmedJump != q) confirmedJump = null
        engine.search(q, results, jumpScreens = confirmedJump == q)
        if (results.screen == Screen.COMMANDS && lastScreen != Screen.COMMANDS) readCommandValuesAsync()
        buildSearchRows(q)
        applySearchView()
        // Argument mode ("agent fix the..."): the bar wraps and grows upward.
        view.barWrap = results.query.type == ParsedQuery.Type.KEYWORD
        view.updateBarLines()
        Perf.recordQuery(System.nanoTime() - t0)
        Trace.endSection()
        lastQuery = q
    }

    /**
     * The all-apps list in place of the empty-query results (the query stays empty). Not on the
     * keystroke path: typing runs [runSearch], which replaces it.
     */
    private fun showAllApps() {
        Trace.beginSection(Perf.SEARCH)
        engine.allApps(results)
        buildSearchRows("")
        applySearchView()
        view.barWrap = false
        view.updateBarLines()
        Trace.endSection()
        lastQuery = ""
    }

    /** Re-run what the search list shows now (catalog or config changed): the all-apps list stays one. */
    private fun refreshSearch() {
        if (results.isAllApps && view.editable.isEmpty()) showAllApps() else runSearch(view.editable.toString())
    }

    /** Pick the layout for the search state from the screen the query jumped to. */
    private fun applySearchView() {
        val screen = results.screen
        val changed = screen != lastScreen
        lastScreen = screen
        when (screen) {
            Screen.SEARCH, Screen.HOME -> {
                if (changed && lastQuery != null && view.mode != LauncherView.Mode.LIST && view.mode != LauncherView.Mode.SCREEN) applyInsetsToViews()
                view.mode = LauncherView.Mode.LIST
                view.actionsLabel = ACTIONS
                view.placeholder = SEARCH_PLACEHOLDER
                view.selectedGlyph = true
                view.showCaret = true
            }
            Screen.COMMANDS -> {
                view.mode = LauncherView.Mode.SCREEN
                view.screenLabel = "DEVICE"
                view.screenTitle = "Commands"
                view.fieldPrompt = ">"
                val raw = view.editable.toString()
                view.fieldSkip = raw.indexOf('>') + 1
                view.barButton = null
                view.placeholder = "Filter commands"
                view.screenHint = "Type > in search to jump here"
                view.selectedGlyph = false
                view.showCaret = true
            }
            Screen.MODES -> {
                view.mode = LauncherView.Mode.MODES
                view.screenLabel = "DEVICE"
                view.screenTitle = "Modes"
                view.barButton = "Edit modes"
                view.screenHint = "Type \"mode\" in search to jump here"
                view.showCaret = false
                if (changed) { hideIme(); applyInsetsToViews() }
            }
            Screen.DASHBOARD -> {
                view.mode = LauncherView.Mode.DASH
                view.barButton = "Edit dashboard"
                view.screenHint = "Sample data · also on the lock screen"
                val l = dashboard ?: DashboardLayout(ui).also { dashboard = it }
                view.dashboard = l
                view.dashboardData = DashboardLayout.data(engine.config.dashboard)
                view.showCaret = false
                if (changed) { hideIme(); applyInsetsToViews() }
            }
        }
        if (changed) view.scroll = 0
    }

    /**
     * Commands-screen values (front light, refresh mode, Bluetooth, ...): device reads are binder /
     * settings-provider calls, so they run on the io thread. The rows show the last known values
     * at once; one repaint follows only if something changed.
     */
    private fun readCommandValuesAsync() {
        commandValues[BuiltinCommand.OPEN_MODES] = engine.activeMode?.name
        commandValues[BuiltinCommand.KEY_TESTER] = if (engine.config.smartKeyCodes.isEmpty()) "Find smart key" else null
        wifiEnabled?.let { commandValues[BuiltinCommand.WIFI] = if (it) "On" else "Off" }
        AppGraph.io.execute {
            val read = HashMap<BuiltinCommand, String?>()
            for (c in VALUE_COMMANDS) read[c] = try { device.value(c) } catch (_: Exception) { null }
            AppGraph.main.post {
                if (destroyed) return@post
                var changed = false
                for ((k, v) in read) if (commandValues[k] != v || !commandValues.containsKey(k)) { commandValues[k] = v; changed = true }
                if (changed && state == State.SEARCH && results.screen == Screen.COMMANDS) {
                    val sel = view.selected
                    buildSearchRows(view.editable.toString())
                    view.selected = sel.coerceIn(-1, view.rowCount - 1)
                    view.invalidate()
                }
            }
        }
    }

    private fun buildSearchRows(q: String) {
        var n = 0
        // The all-apps list is the one list longer than MAX_ROWS: every app gets a row (paged).
        val max = if (results.isAllApps) results.count.also(::ensureListRows) else LauncherView.MAX_ROWS
        view.maskFrom = -1
        secretCommand = SecretCommand.parse(q)
        setPasswordInput((secretCommand?.maskFrom ?: -1) >= 0)
        when (results.screen) {
            Screen.DASHBOARD -> { view.rowCount = 0; return }
            Screen.MODES -> { buildModeCards(); return }
            else -> Unit
        }
        val commands = results.screen == Screen.COMMANDS
        when (results.pendingJump) {
            // The jump word typed exactly: its screen is the best (selected) row; Enter opens it.
            Screen.DASHBOARD -> { setRow(n, "Dashboard", "SCREEN", "OPEN", ROW_JUMP); n++ }
            Screen.MODES -> { setRow(n, "Modes", "SCREEN", "OPEN", ROW_JUMP); n++ }
            else -> Unit
        }
        val sc = secretCommand
        if (sc != null) {
            view.maskFrom = sc.maskFrom
            setRow(n, sc.title(AppGraph.secrets), "SECRET", sc.verb, ROW_SECRET)
            n++
        }
        when (val sp = results.special) {
            is SpecialResult.Calculation -> { setRow(n, "= " + sp.formatted, "CALC", "COPY", ROW_SPECIAL); n++ }
            is SpecialResult.Keyword -> {
                // Live preview of a keyword action: "Ask agent: <text>".
                val t = if (sp.argument.isEmpty()) sp.item.title + ": type after \"${sp.item.keyword}\"" else sp.item.title + ": " + sp.argument
                setRow(n, t, "ACTION", "RUN", ROW_SPECIAL)
                n++
            }
            null -> Unit
        }
        val active = engine.activeModeId
        for (i in 0 until results.count) {
            if (n >= max) break
            val item = results[i]
            val type = if (item.kind == ItemKind.MODE && item.id == "mode:$active") "ACTIVE" else KIND_LABELS[item.kind.ordinal]
            setRow(n, item.title, type, KIND_VERBS[item.kind.ordinal], ROW_ITEM)
            rowIndex[n] = i
            if (commands) {
                val b = (item.action as? Action.Builtin)?.command
                val v = if (b != null) commandValues[b] else null
                view.rowValue[n] = v
                view.rowType[n] = null
                view.rowVerb[n] = when {
                    b == BuiltinCommand.FULL_REFRESH -> "CLEAR GHOSTING"
                    v != null -> v.uppercase(Locale.getDefault())
                    else -> "RUN"
                }
            }
            n++
        }
        // Nothing matched: "Ask agent: <query>", "Web search: <query>" (search.fallbacks), first selected.
        // Never for "secret set NAME VALUE": the fallback title would show (and send) the value.
        for (f in 0 until if (sc != null) 0 else results.fallbackCount) {
            if (n >= max) break
            setRow(n, results.fallbackTitles[f] ?: "", "FALLBACK", "RUN", ROW_FALLBACK)
            rowIndex[n] = f
            n++
        }
        val pt = results.query.type
        if ((pt == ParsedQuery.Type.EMPTY || pt == ParsedQuery.Type.COMMANDS) && engine.configIssues.isNotEmpty() && n < max) {
            val errors = engine.configIssues.count { it.severity == Severity.ERROR }
            val t = if (errors > 0) "Config: $errors error(s), ${engine.configIssues.size - errors} warning(s)" else "Config: ${engine.configIssues.size} warning(s)"
            setRow(n, t, "CONFIG", "SHOW", ROW_CONFIG)
            if (commands) { view.rowValue[n] = if (errors > 0) "Errors" else "Warnings"; view.rowType[n] = null }
            n++
        }
        view.rowCount = n
        val extra = n - results.count
        view.header = when {
            results.isAllApps -> if (results.count == 0) "NO APPS" else "ALL APPS · A-Z, A LAST"
            results.isRecents -> if (results.count == 0) "NO RECENT APPS YET · TYPE TO SEARCH" else "RECENT APPS · LATEST LAST"
            n == 0 -> "NO MATCHES"
            results.count == 0 && results.fallbackCount > 0 && results.special == null && extra == results.fallbackCount -> "NO MATCHES · ENTER RUNS THE FIRST FALLBACK"
            results.typo -> "NO EXACT MATCH · CLOSEST LAST"
            results.totalMatches > results.count -> "${results.count + extra} OF ${results.totalMatches + extra} RESULTS · BEST MATCH LAST"
            else -> "$n ${if (n == 1) "RESULT" else "RESULTS"} · BEST MATCH LAST"
        }
    }

    /** Grow the row model and the view's row arrays to [n] rows (only the all-apps list needs it). */
    private fun ensureListRows(n: Int) {
        view.ensureRows(n)
        if (rowKind.size < n) {
            rowKind = rowKind.copyOf(n)
            rowIndex = rowIndex.copyOf(n)
        }
    }

    private fun setRow(i: Int, title: String, type: String?, verb: String?, kind: Int) {
        view.rowTitle[i] = title
        view.rowType[i] = type
        view.rowVerb[i] = verb
        view.rowValue[i] = null
        rowKind[i] = kind
    }

    /** Mode cards (05-modes): config order top to bottom, filtered by "mode <text>". */
    private fun buildModeCards() {
        val matched = HashSet<String>()
        for (i in 0 until results.count) matched += results[i].id.removePrefix("mode:")
        val filter = results.query.text.isNotEmpty()
        val modes = engine.config.modes.filter { !filter || it.id in matched }.asReversed()
        val homeLabels = engine.config.home.pins.mapNotNull { it.label }
        cardModeIds = Array(modes.size) { modes[it].id }
        view.cardTitles = Array(modes.size) { modes[it].name }
        view.cardKeys = Array(modes.size) { i ->
            val m = modes[i]
            val keysList = m.summary.map { it.first }.toMutableList()
            if (keysList.none { it.startsWith("Pinned") }) keysList += "Pinned"
            keysList.toTypedArray()
        }
        view.cardVals = Array(modes.size) { i ->
            val m = modes[i]
            val vals = m.summary.map { it.second }.toMutableList()
            if (m.summary.none { it.first.startsWith("Pinned") }) {
                vals += (m.pins?.mapNotNull { it.label } ?: homeLabels).joinToString(", ")
            }
            vals.toTypedArray()
        }
        view.cardActive = cardModeIds.indexOf(engine.activeModeId)
        view.rowCount = 0
        view.relayout()
    }

    override fun onQueryEdited() {
        lastInputUptime = SystemClock.uptimeMillis()
        val q = view.editable.toString()
        when (state) {
            State.HOME -> {
                if (q.isEmpty()) return
                openSearch(q, showKeyboard = true)
            }
            State.SHEET -> {
                if (sheet?.kind == SheetKind.KEYS) return
                buildSheetRows()
                view.selected = if (sheet?.selectable == true && view.rowCount > 0) 0 else -1
                view.scroll = 0
                view.status = null
                view.invalidate()
            }
            State.SEARCH -> {
                // An app was just auto-launched: keys typed before focus leaves belong to nobody.
                // No search and no repaint (an extra e-ink update just before the app appears);
                // [releaseAutoLaunchHold] catches up if the launcher is still in front.
                if (autoLaunchHold) return
                if (q == lastQuery) return
                val prev = lastQuery
                runSearch(q)
                view.selected = defaultSelection()
                view.status = null
                // Olauncher-style: the query just grew and only one app matches it. Launch
                // without drawing the one-row list first (no extra e-ink update before the app).
                // Once per search: a launch the system refused (or a test intercepted) must not repeat on every key.
                val auto = if (!autoLaunched && secretCommand == null && prev != null && q.length > prev.length && q.startsWith(prev)) engine.autoLaunchItem(results) else null
                if (auto != null && autoLaunch(auto)) return
                view.invalidate()
            }
        }
    }

    /**
     * Launch [item] at once (search.autoLaunch). True when it launched; the view then repaints
     * only if the launcher is still in front a moment later (the launch was intercepted, as in
     * tests), otherwise onStop resets to Home while invisible.
     */
    /** An auto-launch already fired in this search (reset when search opens or Home resets). */
    private var autoLaunched = false

    private fun autoLaunch(item: SearchItem): Boolean {
        autoLaunched = true
        Perf.beginActivate()
        val r = try { engine.open(item, results.query) } finally { Perf.endActivate() }
        if (r is ActionResult.Error) {
            handle(r)
            view.invalidate()
            return true
        }
        armTapGuard()
        Perf.autoLaunches++
        autoLaunchHold = true
        view.postDelayed({ if (!destroyed && started && hasWindowFocus()) releaseAutoLaunchHold() }, AUTO_LAUNCH_REPAINT_MS)
        return true
    }

    /** Query edits are ignored from a successful auto-launch until Home resets or the launcher is back in front. */
    private var autoLaunchHold = false

    /** Still (or again) in front after an auto-launch: show the current query once. */
    private fun releaseAutoLaunchHold() {
        if (!autoLaunchHold) return
        autoLaunchHold = false
        if (state != State.SEARCH) return
        val q = view.editable.toString()
        if (q != lastQuery) {
            runSearch(q)
            view.selected = defaultSelection()
            view.status = null
        }
        view.invalidate()
    }

    /** Ignore taps for `eink.launchTapGuardMs` after starting an app (see LauncherView.tapGuardUntil). */
    private fun armTapGuard() {
        val ms = engine.config.eink.launchTapGuardMs
        if (ms > 0) view.tapGuardUntil = SystemClock.uptimeMillis() + ms
    }

    /** Actions that bring another activity to the front (they arm the tap guard). */
    private fun launches(a: Action?, depth: Int = 0): Boolean = when (a) {
        is Action.LaunchApp, is Action.LaunchShortcut, is Action.OpenUrl, is Action.OpenSettings -> true
        is Action.RawIntent -> a.target == io.github.akonan.tachyon.core.action.IntentTarget.ACTIVITY
        is Action.Sequence -> depth < 4 && a.actions.any { launches(it, depth + 1) }
        is Action.Ref -> depth < 4 && launches(engine.config.customAction(a.id)?.action, depth + 1)
        else -> false
    }

    /** Best match selected (the row nearest the bar); on Modes, the active card. */
    private fun defaultSelection(): Int = when {
        results.screen == Screen.MODES -> maxOf(0, view.cardActive)
        results.screen == Screen.DASHBOARD -> -1
        view.rowCount == 0 || rowKind[0] == ROW_NONE -> -1
        else -> 0
    }

    override fun onEditorGo() = runSelected()

    override fun onTypedOnHome(text: CharSequence) = openSearch(text.toString())

    // ------------------------------------------------------------------ running things

    private fun selectedItem(): SearchItem? {
        if (state != State.SEARCH) return null
        val s = view.selected
        if (s < 0 || s >= view.rowCount || rowKind[s] != ROW_ITEM) return null
        return results[rowIndex[s]]
    }

    private fun currentSelection(): SelectionInfo? = when (state) {
        State.SEARCH -> selectedItem()?.let { SelectionInfo(it.id, it.title, it.packageName) }
        State.SHEET -> listSelection
        State.HOME -> pins.getOrNull(view.pinSelected)?.let { SelectionInfo("pin:${it.label}", it.label, it.packageName) }
    }

    private fun runRow(i: Int) {
        if (i < 0 || i >= view.rowCount) return
        Perf.beginActivate()
        try {
            runRowInner(i)
        } finally {
            Perf.endActivate()
        }
    }

    private fun runRowInner(i: Int) {
        val r: ActionResult = when (rowKind[i]) {
            ROW_ITEM -> {
                val item = results[rowIndex[i]]
                engine.open(item, results.query).also { if (it !is ActionResult.Error && launches(item.action)) armTapGuard() }
            }
            ROW_SPECIAL -> {
                val sp = results.special ?: return
                engine.openSpecial(sp).also { if (it !is ActionResult.Error && sp is SpecialResult.Keyword && launches(sp.item.action)) armTapGuard() }
            }
            ROW_CONFIG -> {
                openInfo("CONFIG", "Problems", engine.configIssues.map { it.toString() })
                return
            }
            ROW_SECRET -> {
                runSecret()
                return
            }
            ROW_JUMP -> {
                results.pendingJump?.let { openScreen(it) }
                return
            }
            ROW_FALLBACK -> {
                val a = engine.fallbackAction(results, rowIndex[i])
                (engine.openFallback(results, rowIndex[i]) ?: return).also { if (it !is ActionResult.Error && launches(a)) armTapGuard() }
            }
            ROW_SHEET -> {
                val e = sheet?.entries?.getOrNull(sheetRows[i]) ?: return
                e.run?.invoke() ?: return
            }
            else -> return
        }
        handle(r)
    }

    private fun runSelected() {
        when (state) {
            State.HOME -> if (view.pinSelected >= 0) onPinTap(view.pinSelected) else openSearch("")
            State.SEARCH -> when (results.screen) {
                Screen.MODES -> onCardTap(view.selected)
                Screen.DASHBOARD -> Unit
                else -> runRow(view.selected)
            }
            State.SHEET -> runRow(view.selected)
        }
    }

    private fun handle(r: ActionResult) {
        when (r) {
            is ActionResult.Ok -> r.message?.let { showStatus(it) }
            is ActionResult.Error -> showStatus(r.message, true)
            is ActionResult.Unsupported -> showStatus(r.message)
        }
    }

    /**
     * How many entries a selection move can step through now; 0 means [moveSelection] does
     * nothing. Field reads only: [KeyRouter] asks on every volume-key press.
     */
    private fun selectableCount(): Int = when {
        // Only pins actually drawn: never select (and launch) an invisible one.
        state == State.HOME -> view.visiblePinCount
        sheet?.selectable == false -> 0
        else -> when (view.mode) {
            LauncherView.Mode.MODES -> view.lastVisibleIndex + 1
            LauncherView.Mode.DASH -> 0
            else -> view.rowCount
        }
    }

    /**
     * Music playing or a call on (any mode but normal). Two binder calls, so [KeyRouter] asks
     * only on the first DOWN of a volume press that would otherwise move the selection.
     */
    private fun audioActive(): Boolean {
        val am = audio ?: getSystemService(AudioManager::class.java)?.also { audio = it } ?: return false
        return am.isMusicActive || am.mode != AudioManager.MODE_NORMAL
    }

    private fun moveSelection(up: Boolean) {
        val n = selectableCount()
        if (n <= 0) return
        if (state == State.HOME) {
            val s = view.pinSelected
            view.pinSelected = when {
                s < 0 -> n - 1
                up -> maxOf(0, s - 1)
                s >= n - 1 -> -1
                else -> s + 1
            }
        } else {
            val s = view.selected
            // Skip rows that cannot run (info lines).
            var next = if (up) minOf(n - 1, s + 1) else maxOf(0, s - 1)
            while (next in 0 until n && view.mode != LauncherView.Mode.MODES && rowKind[next] == ROW_NONE && next != s) {
                next = if (up) next + 1 else next - 1
            }
            if (next !in 0 until n) return
            view.selected = next
        }
        view.invalidate()
    }

    private fun runSecret() {
        val sc = secretCommand ?: return
        AppGraph.io.execute {
            val msg = sc.run(AppGraph.secrets)
            AppGraph.main.post {
                if (destroyed) return@post
                if (sc.clearsQuery) {
                    setQuery("")
                    runSearch("")
                    view.selected = 0
                }
                showStatus(msg)
            }
        }
    }

    // ------------------------------------------------------------------ config edits (pin, hide, art)

    /**
     * Apply a [ConfigEditor] edit to config.json: read + edit + atomic write on the io thread,
     * then reload the config on main (one repaint) and report [ConfigEditor.Result] once.
     */
    private fun editOverride(edit: (String?, JsonObject?) -> ConfigEditor.Result, after: (String) -> Unit) {
        val merged = engine.lastLoad?.raw
        AppGraph.io.execute {
            // getExternalFilesDir may touch the disk: resolve it here, not on main.
            val file = overrideFile()
            if (file == null) {
                AppGraph.main.post { showStatus("No external files dir for config.json", true) }
                return@execute
            }
            val ext = readOverrideState()
            if (!ext.known) {
                // Editing "no file" would overwrite the user's config.json with a fresh one.
                AppGraph.main.post { showStatus("config.json not readable (storage not ready)", true) }
                return@execute
            }
            val r = edit(ext.text, merged)
            val ok = r is ConfigEditor.Result.Changed && FileStorage.writeAtomic(file, r.text.toByteArray())
            if (ok) OverrideSnapshot.write(this, (r as ConfigEditor.Result.Changed).text)
            val def = readDefaultConfig()
            AppGraph.main.post {
                if (destroyed) return@post
                when (r) {
                    is ConfigEditor.Result.Changed -> if (ok) {
                        loadedOverride = r.text
                        engine.loadConfig(def, r.text)
                        applyConfigToViews()
                        configLoads++
                        after(r.message)
                    } else showStatus("Could not write config.json", true)
                    is ConfigEditor.Result.Unchanged -> showStatus(r.message)
                    is ConfigEditor.Result.Refused -> showStatus(r.message, true)
                }
            }
        }
    }

    /** After a pin/hide edit the Actions sheet is rebuilt so the row flips (Pin <-> Unpin). */
    private fun refreshActionsAfterEdit(title: String, message: String) {
        val s = sheet
        val sel = listSelection
        if (state == State.SHEET && s?.kind == SheetKind.ACTIONS && sel != null && s.title == title) {
            val i = engine.index.indexOf(sel.itemId)
            openActions(if (i >= 0) engine.index[i] else null, title, sel.packageName)
        }
        showStatus(message)
    }

    private fun pin(title: String, pkg: String?) =
        editOverride({ o, m -> ConfigEditor.pin(o, m, engine.activeModeId, title, pkg) }) { refreshActionsAfterEdit(title, it) }

    private fun unpin(title: String, pkg: String?) {
        val before = shortcutPins()
        editOverride({ o, m -> ConfigEditor.unpin(o, m, engine.activeModeId, title, pkg) }) {
            syncPinnedShortcuts(before)
            refreshActionsAfterEdit(title, it)
        }
    }

    /** A Home pin that is not an app (packageName is only set for app pins) with this label. */
    private fun isActionPinned(title: String) = pins.any { it.packageName == null && it.label.equals(title, ignoreCase = true) }

    /** Pin a search item: apps by package, app shortcuts and custom actions as an action pin. */
    private fun pinItem(item: SearchItem) {
        val action = ConfigEditor.pinActionFor(item)
        if (action == null) {
            if (item.kind == ItemKind.APP) pin(item.title, item.packageName) else showStatus("${item.title} cannot be pinned", true)
            return
        }
        val before = shortcutPins()
        editOverride({ o, m -> ConfigEditor.pinAction(o, m, engine.activeModeId, item.title, action) }) {
            syncPinnedShortcuts(before)
            refreshActionsAfterEdit(item.title, it)
        }
    }

    /** Shortcut ids pinned to Home (in any mode), by package. */
    private fun shortcutPins(): Map<String, List<String>> {
        val out = HashMap<String, ArrayList<String>>()
        val c = engine.config
        for (list in listOf(c.home.pins) + c.modes.mapNotNull { it.pins }) for (p in list) {
            val a = p.action as? Action.LaunchShortcut ?: continue
            out.getOrPut(a.packageName ?: continue) { ArrayList() }.add(a.shortcutId)
        }
        return out
    }

    /**
     * Tell Android which shortcuts are on Home. A pinned shortcut stays launchable after its app
     * stops publishing it (chat apps rotate their conversation shortcuts). The call replaces the
     * whole set of a package, so every package that had or has a pin gets its current list.
     */
    private fun syncPinnedShortcuts(before: Map<String, List<String>>) {
        val after = shortcutPins()
        if (after == before) return
        AppGraph.io.execute {
            for (pkg in before.keys + after.keys) if (before[pkg] != after[pkg]) catalog.pinShortcuts(pkg, after[pkg] ?: emptyList())
        }
    }

    private fun hide(key: String, title: String) =
        editOverride({ o, m -> ConfigEditor.hide(o, m, key, title) }) { refreshActionsAfterEdit(title, it) }

    private fun unhide(key: String, title: String) =
        editOverride({ o, m -> ConfigEditor.unhide(o, m, key, title) }) { refreshActionsAfterEdit(title, it) }

    /** Edit config: create config.json from the effective config if missing, then open an editor. */
    private fun editConfigFile(): ActionResult {
        val merged = engine.lastLoad?.raw
        AppGraph.io.execute {
            val file = overrideFile() ?: return@execute
            val created = !file.isFile && FileStorage.writeAtomic(file, ConfigEditor.starter(merged).toByteArray())
            // The new file only restates the effective config; the next reload snapshots it.
            AppGraph.main.post {
                if (destroyed) return@post
                val opened = listOf(Intent.ACTION_EDIT, Intent.ACTION_VIEW).any { act ->
                    listOf("application/json", "text/plain").any { type ->
                        try {
                            startActivity(
                                Intent(act).setDataAndType(ConfigFileProvider.uri(this), type)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION),
                            )
                            true
                        } catch (_: Exception) {
                            false
                        }
                    }
                }
                if (!opened) {
                    openInfo(
                        "EDIT CONFIG", "config.json",
                        listOf(
                            if (created) "Created from the current config:" else "No editor app found. The file is:",
                            file.absolutePath,
                            "Install a text editor app and run this again, or:",
                            "adb pull ${file.absolutePath}",
                            "adb push config.json ${file.absolutePath}",
                            "then > Reload config",
                        ),
                    )
                } else if (created) {
                    showStatus("Created config.json; > Reload config after saving")
                }
            }
        }
        return ActionResult.Ok()
    }

    // ------------------------------------------------------------------ lock screen (WI-5, WI-6)

    /**
     * After an unlock (USER_PRESENT, process start, or screen on), once the launcher is in front:
     * one delayed runnable (`lockscreen.settleMs`) that publishes when the user is idle on Home.
     * Main-thread cost per resume: boolean checks and at most one post; the keyguard query of the
     * SCREEN_ON fallback runs in that runnable, never in the resume frame.
     */
    private fun maybePublishLock() {
        if (!receiversRegistered || destroyed || lockPosted || !inFront) return
        val cfg = engine.config.lockscreen
        if (!cfg.enabled || !cfg.onUnlock) { lockUnlockPending = false; lockScreenOnPending = false; return }
        if (!lockUnlockPending && !lockScreenOnPending) return
        lockPosted = true
        lockRetries = 0
        view.postDelayed(lockPublishRunnable, cfg.settleMs.toLong())
    }

    /**
     * SCREEN_ON without USER_PRESENT (a keyguard that sends none, to check on the Palma, E5): an
     * unlock once the keyguard is gone. Still locked: the flag stays for the next resume.
     */
    private fun resolveScreenOn() {
        if (lockUnlockPending || !lockScreenOnPending) return
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (km == null || km.isKeyguardLocked) return
        lockScreenOnPending = false
        lockUnlockPending = true
    }

    private val lockPublishRunnable: Runnable = Runnable {
        lockPosted = false
        if (destroyed) return@Runnable
        resolveScreenOn()
        if (!lockUnlockPending) return@Runnable
        lockScreenOnPending = false
        val busy = SystemClock.uptimeMillis() - lastInputUptime < LOCK_IDLE_MS || state != State.HOME
        if (busy && lockRetries < LOCK_MAX_RETRIES) {
            lockRetries++
            lockPosted = true
            view.postDelayed(lockPublishRunnable, LOCK_IDLE_MS)
            return@Runnable
        }
        publishLockNow()
    }

    /** Left the launcher with a publish pending ([onStop]): run it [LOCK_STOPPED_DELAY_MS] later. */
    private val lockStoppedRunnable: Runnable = Runnable {
        if (destroyed || inFront) return@Runnable // back in front: lockPublishRunnable decides
        resolveScreenOn()
        if (lockUnlockPending) { lockScreenOnPending = false; publishLockNow() }
    }

    private fun publishLockNow() {
        val cfg = engine.config
        if (!cfg.lockscreen.enabled) { lockUnlockPending = false; return }
        if (LockScreen.request(this, cfg.dashboard, cfg.lockscreen, LockScreen.Reason.UNLOCK) || lockDropRetried) {
            lockUnlockPending = false
            lockDropRetried = false
            return
        }
        // Refused (a publish running, or inside the 30 s gap of one that really ran): keep the
        // unlock pending and try once more when the gap has passed.
        lockDropRetried = true
        lockRetries = 0
        lockPosted = true
        view.postDelayed(lockPublishRunnable, maxOf(LockScreen.gapRemainingMs(), LOCK_IDLE_MS))
    }

    /**
     * Arm (or cancel) the awake cadence alarm. The main thread only posts to [AppGraph.io]: the
     * LockScreen class, its thread and the AlarmManager binder call all start off the main thread.
     */
    private fun armLockCadence() {
        val lock = engine.config.lockscreen
        if (!lock.enabled && !lockArmed) return // feature off: LockScreen is never loaded
        Trace.beginSection(Perf.LOCK_ARM)
        lockArmed = lock.enabled
        val app = applicationContext
        AppGraph.io.execute { LockScreen.post { LockScreen.arm(app, lock) } }
        Trace.endSection()
    }

    /**
     * Minute tick: catch up only when the alarm was evidently dropped (Boox power manager), i.e.
     * the tick is overdue by more than the alarm's own delivery window; otherwise the alarm
     * (Reason.TICK) is the one that fires, which keeps phone experiment E6 meaningful.
     */
    private fun lockCatchUp() {
        val due = LockScreen.nextDueMs
        if (due == 0L || System.currentTimeMillis() < due + LOCK_CATCH_UP_GRACE_MS) return
        val cfg = engine.config
        LockScreen.request(this, cfg.dashboard, cfg.lockscreen, LockScreen.Reason.CATCH_UP)
        armLockCadence()
    }

    /** Test seam: what USER_PRESENT does. */
    internal fun simulateUnlockForTest() { lockUnlockPending = true; maybePublishLock() }
    /** Test seam: what SCREEN_ON does (the keyguard is checked later, in the runnable). */
    internal fun simulateScreenOnForTest() { lockScreenOnPending = true; maybePublishLock() }
    internal val lockPendingForTest: Boolean get() = lockUnlockPending || lockPosted

    /** `> Update lock screen`: a forced publish; the status line reports size and time. */
    private fun updateLockScreen(): ActionResult {
        val cfg = engine.config
        val started = LockScreen.request(this, cfg.dashboard, cfg.lockscreen, LockScreen.Reason.MANUAL, force = true) { r ->
            AppGraph.main.post { if (!destroyed) showStatus(r.message(), r.error != null) }
        }
        return ActionResult.Ok(if (started) "Rendering lock screen…" else "Lock screen update queued…")
    }

    private fun restoreBooxScreensaver(): ActionResult {
        LockScreen.post {
            val msg = LockScreen.restore(applicationContext)
            AppGraph.main.post { if (!destroyed) showStatus(msg) }
        }
        return ActionResult.Ok()
    }

    // ------------------------------------------------------------------ LauncherView.Listener

    override fun onPinTap(index: Int) {
        val pin = pins.getOrNull(index) ?: return
        Perf.beginActivate()
        try {
            val r = engine.run(pin.action, "", SelectionInfo("pin:${pin.label}", pin.label, pin.packageName))
            if (r !is ActionResult.Error && launches(pin.action)) armTapGuard()
            handle(r)
        } finally {
            Perf.endActivate()
        }
    }

    override fun onBarTap() {
        when (state) {
            State.HOME -> openSearch("")
            State.SHEET -> if (sheet?.kind != SheetKind.KEYS) { view.showCaret = true; showIme(); view.invalidate() }
            State.SEARCH -> showIme()
        }
    }

    override fun onRowTap(index: Int) {
        if (index < view.rowCount && rowKind[index] != ROW_NONE) {
            view.selected = index
            runRow(index)
        }
    }

    override fun onRowLongPress(index: Int) {
        if (state != State.SEARCH || index >= view.rowCount || rowKind[index] != ROW_ITEM) return
        view.selected = index
        openActions(results[rowIndex[index]])
    }

    override fun onActionsTap() {
        if (state == State.SHEET) onBack() else openActions(selectedItem())
    }

    override fun onBackTap() = onBack()

    override fun onButtonTap() {
        when (results.screen) {
            Screen.MODES -> handle(editConfigFile())
            Screen.DASHBOARD -> openDashboardEdit()
            else -> Unit
        }
    }

    override fun onCardTap(index: Int) {
        val id = cardModeIds.getOrNull(index) ?: return
        view.selected = index
        val r = engine.run(Action.SwitchMode(id))
        // Stay on Modes: the switched card is now the inverted one.
        if (state == State.SEARCH && results.screen == Screen.MODES) {
            buildModeCards()
            view.selected = view.cardActive
        }
        handle(r)
        view.invalidate()
    }

    override fun onScheduleTap() = showStatus("Scheduled switching is not built yet")

    override fun onGesture(gesture: Gesture): Boolean {
        if (state != State.HOME) {
            if (gesture == Gesture.SWIPE_DOWN) { goHome(); return true }
            return false
        }
        val a = engine.gestureAction(gesture) ?: return false
        if (a == Action.None) return false
        Perf.beginActivate()
        try {
            val r = engine.run(a)
            if (r !is ActionResult.Error && launches(a)) armTapGuard()
            handle(r)
        } finally {
            Perf.endActivate()
        }
        return true
    }

    override fun onPinLongPress(index: Int) {
        val pin = pins.getOrNull(index) ?: return
        val idx = engine.index
        var item: SearchItem? = null
        val p = pin.packageName
        if (p != null) for (i in 0 until idx.size) if (idx[i].kind == ItemKind.APP && idx[i].packageName == p) { item = idx[i]; break }
        openActions(item, pin.label, p)
    }

    private fun onClockRegionTap(x: Float, y: Float) {
        val g = when {
            y < clock.dateBottom -> Gesture.TAP_DATE
            y < clock.clockBottom -> Gesture.TAP_CLOCK
            y < clock.contentBottom -> Gesture.TAP_BATTERY
            else -> return
        }
        onGesture(g)
    }

    // ------------------------------------------------------------------ UiHost

    override fun uiBuiltin(command: BuiltinCommand, argument: String?, selection: SelectionInfo?): ActionResult? = when (command) {
        BuiltinCommand.OPEN_SEARCH -> { openSearch(argument ?: ""); ActionResult.Ok() }
        BuiltinCommand.OPEN_COMMANDS -> { openSearch(">"); ActionResult.Ok() }
        BuiltinCommand.ALL_APPS -> { openAllApps(); ActionResult.Ok() }
        BuiltinCommand.OPEN_MODES -> { openScreen(Screen.MODES); ActionResult.Ok() }
        BuiltinCommand.OPEN_DASHBOARD -> { openScreen(Screen.DASHBOARD); ActionResult.Ok() }
        BuiltinCommand.GO_HOME -> { goHome(); ActionResult.Ok() }
        BuiltinCommand.RELOAD_CONFIG -> reloadConfig()
        BuiltinCommand.FULL_REFRESH -> fullRefresh()
        BuiltinCommand.OPEN_ACTIONS -> {
            if (state == State.HOME && view.pinSelected >= 0) onPinLongPress(view.pinSelected) else openActions(selectedItem())
            ActionResult.Ok()
        }
        BuiltinCommand.SELECT_NEXT -> { moveSelection(up = false); ActionResult.Ok() }
        BuiltinCommand.SELECT_PREVIOUS -> { moveSelection(up = true); ActionResult.Ok() }
        BuiltinCommand.RUN_SELECTED -> { runSelected(); ActionResult.Ok() }
        BuiltinCommand.REINDEX_APPS -> { AppGraph.io.execute { refreshCatalog(true) }; ActionResult.Ok("Reindexing apps…") }
        BuiltinCommand.KEY_TESTER -> { openKeyTester(); ActionResult.Ok() }
        BuiltinCommand.PERF_STATS -> { openInfo("PERFORMANCE", "Stats", Perf.summary()); ActionResult.Ok() }
        BuiltinCommand.EXPORT_PERF_LOG -> {
            PerfLog.export(this) { path -> showStatus(if (path != null) "Perf log saved to $path" else "Could not save the perf log", path == null) }
            ActionResult.Ok("Saving perf log…")
        }
        BuiltinCommand.WIFI -> device.wifi()
        BuiltinCommand.BLUETOOTH -> device.bluetooth()
        BuiltinCommand.FRONT_LIGHT -> {
            val cur = commandValues[BuiltinCommand.FRONT_LIGHT] ?: device.value(BuiltinCommand.FRONT_LIGHT)
            openPicker("Front light", FRONT_LIGHT_STEPS.map { p -> (if (p == 0) "Off" else "$p%") to { device.setFrontLight(p) } }, cur)
            ActionResult.Ok()
        }
        BuiltinCommand.REFRESH_MODE -> {
            openPicker("Refresh mode", REFRESH_MODES.map { m -> m to { device.setRefreshMode(m, root) } }, device.value(BuiltinCommand.REFRESH_MODE))
            ActionResult.Ok()
        }
        BuiltinCommand.TIMER -> {
            val minutes = argument?.trim()?.toIntOrNull()
            if (minutes != null) device.timer(minutes)
            else {
                openPicker("Timer", TIMER_MINUTES.map { m -> "$m min" to { device.timer(m) } })
                ActionResult.Ok()
            }
        }
        BuiltinCommand.EDIT_CONFIG -> editConfigFile()
        BuiltinCommand.UPDATE_LOCK_SCREEN, BuiltinCommand.SAVE_DASHBOARD_IMAGE -> updateLockScreen()
        BuiltinCommand.RESTORE_BOOX_SCREENSAVER -> restoreBooxScreensaver()
        BuiltinCommand.PIN_TO_HOME -> selection?.let { sel ->
            val i = engine.index.indexOf(sel.itemId)
            if (i >= 0) pinItem(engine.index[i]) else pin(sel.title, sel.packageName)
            ActionResult.Ok()
        }
        BuiltinCommand.THEME -> {
            fun name(t: Theme) = t.id.replaceFirstChar { it.uppercase() }
            openPicker("Theme", Theme.entries.asReversed().map { t ->
                name(t) to { editOverride({ o, m -> ConfigEditor.setTheme(o, m, t) }) { showStatus(it) }; ActionResult.Ok() }
            }, name(engine.config.home.theme))
            ActionResult.Ok()
        }
        BuiltinCommand.UNPIN_FROM_HOME -> selection?.let { unpin(it.title, it.packageName); ActionResult.Ok() }
        BuiltinCommand.HIDE_FROM_SEARCH -> selection?.let { sel ->
            // A hidden item must not stay pinned as somebody's learned top result.
            engine.learned.forgetItem(sel.itemId)
            sel.packageName?.let { pkg -> engine.learned.forgetWhere { it.startsWith("app:$pkg/") } }
            hide(sel.packageName ?: sel.itemId, sel.title)
            ActionResult.Ok()
        }
        BuiltinCommand.UNHIDE_FROM_SEARCH -> selection?.let { unhide(it.packageName ?: it.itemId, it.title); ActionResult.Ok() }
        else -> null
    }

    override fun showStatus(text: String, isError: Boolean) {
        if (destroyed) return
        if (text.contains('\n')) {
            openInfo("MESSAGE", "Message", text.lines().filter { it.isNotBlank() })
            return
        }
        view.status = text
        view.invalidate()
    }

    /**
     * Full refresh: Onyx EPD API when present (unverified on the Palma). Fallback: one black
     * frame, then invalidate the whole window so the panel redraws every pixel.
     */
    private fun fullRefresh(): ActionResult {
        if (Epd.fullRefresh(root)) return ActionResult.Ok()
        view.flashBlack = true
        clock.visibleOnScreen = false
        view.invalidate()
        view.postDelayed({
            view.flashBlack = false
            clock.visibleOnScreen = state == State.HOME
            window.decorView.invalidate()
            view.invalidate()
            clock.invalidate()
        }, 300)
        return ActionResult.Ok()
    }

    // ------------------------------------------------------------------ keys

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        lastInputUptime = ev.eventTime
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInputUptime = event.eventTime
        if (keys.dispatch(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private fun runKey(action: Action) {
        handle(engine.run(action, "", currentSelection()))
    }

    // ------------------------------------------------------------------ clock / battery

    /**
     * One receiver for the activity's lifetime (registered after the first frame): time ticks,
     * battery and Wi-Fi state. Registering per onStart cost a binder call on every HOME press;
     * the battery broadcast is sticky, so the cached line is current from registration on.
     * While stopped, ticks only mark the clock stale (onStart formats it once).
     */
    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val line = batteryLine(intent, wifiEnabled)
                    lastBattery = intent
                    if (line != batteryText) { batteryText = line; if (started) updateClock(force = false) else clockStale = true }
                }
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val st = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
                    val on = when (st) {
                        WifiManager.WIFI_STATE_ENABLED -> true
                        WifiManager.WIFI_STATE_DISABLED -> false
                        else -> return
                    }
                    if (on == wifiEnabled) return
                    wifiEnabled = on
                    commandValues[BuiltinCommand.WIFI] = if (on) "On" else "Off"
                    lastBattery?.let { batteryText = batteryLine(it, on) }
                    if (started) updateClock(force = false) else clockStale = true
                }
                Intent.ACTION_TIME_TICK -> {
                    if (started) tick() else clockStale = true
                    if (lockArmed) lockCatchUp()
                }
                Intent.ACTION_USER_PRESENT -> { lockUnlockPending = true; maybePublishLock() }
                Intent.ACTION_SCREEN_ON -> { lockScreenOnPending = true; maybePublishLock() }
                // Time or zone set (NTP on the emulator does this at random): a clock update like
                // the minute tick, repainted only if the shown text changed.
                else -> {
                    if (started) tick() else clockStale = true
                    if (lockArmed) armLockCadence() // TIME_CHANGED / TIMEZONE_CHANGED
                }
            }
        }
    }
    private var lastBattery: Intent? = null

    private fun registerStatusReceivers() {
        if (receiversRegistered || destroyed) return
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            // Lock screen after unlock (cannot be a manifest receiver); no extra binder call.
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(statusReceiver, f, Context.RECEIVER_NOT_EXPORTED)
        receiversRegistered = true
        // Minutes may have passed between the first frame and now only in theory; keep it exact.
        updateClock(force = false)
    }

    /** Minute tick: in a software window the clock repaint also redraws LauncherView (traced apart). */
    private fun tick() {
        view.clockTickPending = true
        if (!updateClock(force = false)) view.clockTickPending = false
    }

    /** Format date/time from the cached formatters; repaints the clock only when a text changed. */
    private fun updateClock(force: Boolean): Boolean {
        val home = engine.config.home
        if (dateFormatPattern != home.dateFormat || dateFormatter == null) {
            dateFormatter = DateFormats.formatter(home.dateFormat, Locale.getDefault())
            dateFormatPattern = home.dateFormat
        }
        // Zoned: patterns with zone letters (z, Z, X, O, V) need a zone and would throw on a LocalDateTime.
        val now = ZonedDateTime.now()
        val date = try {
            dateFormatter!!.format(now).uppercase(Locale.getDefault())
        } catch (_: Exception) {
            DateTimeFormatter.ofPattern(DateFormats.DEFAULT, Locale.getDefault()).format(now).uppercase(Locale.getDefault())
        }
        val time = (timeFormatter ?: DateTimeFormatter.ofPattern("H:mm")).format(now)
        val changed = clock.setTexts(date, time, if (home.showBattery) batteryText else "")
        if (force) clock.invalidate()
        return changed
    }

    private fun readWifiEnabled(): Boolean? = try {
        getSystemService(WifiManager::class.java)?.isWifiEnabled
    } catch (_: Exception) {
        null
    }

    private fun batteryLine(b: Intent?, wifi: Boolean?): String {
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val pct = if (level >= 0 && scale > 0) "${level * 100 / scale}%" else "?"
        return buildString {
            append("Battery ").append(pct)
            if (plugged) append(" charging")
            if (wifi != null) append(" · ").append(if (wifi) "Wi-Fi on" else "Wi-Fi off")
        }
    }

    companion object {
        private val NO_FRAME_WORK = android.view.Choreographer.FrameCallback { }
        private const val EXTRA_JUMP_CUT = "io.github.akonan.tachyon.JUMP_CUT"
        /**
         * Self-replacements that did not yet produce an instance with the option (see adoptJumpCut).
         * Bounded, so a system that keeps refusing the option cannot make Home restart forever.
         */
        private var jumpCutAttempts = 0
        private const val JUMP_CUT_MAX_ATTEMPTS = 3
        /** `ValueAnimator.setDurationScale(float)`: not in the public SDK, null where it cannot be reached. */
        private val ANIMATOR_SCALE_SETTER: java.lang.reflect.Method? by lazy(LazyThreadSafetyMode.NONE) {
            runCatching { android.animation.ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType) }.getOrNull()
        }
        /** A pending lock-screen publish waits until there was no input for this long. */
        private const val LOCK_IDLE_MS = 1_000L
        private const val LOCK_MAX_RETRIES = 10
        private const val LOCK_STOPPED_DELAY_MS = 3_000L
        /** Alarm window (60 s) plus margin: a later minute tick means the alarm was dropped. */
        private const val LOCK_CATCH_UP_GRACE_MS = 90_000L
        private const val IME_FILE = Preload.IME_FILE
        private const val ACTIONS = "Actions"
        private const val SEARCH_PLACEHOLDER = "Search apps and commands"

        private const val ROW_NONE = 0
        private const val ROW_ITEM = 1
        private const val ROW_SPECIAL = 2
        private const val ROW_CONFIG = 3
        private const val ROW_SECRET = 4
        private const val ROW_SHEET = 5
        private const val ROW_JUMP = 6
        private const val ROW_FALLBACK = 7
        /** config.json unreadable after the first frame: retry this often while in front. */
        private const val OVERRIDE_RETRIES = 12
        private const val OVERRIDE_RETRY_MS = 5_000L
        /** Safety-net catalog refresh on start when the last one is older than this. */
        private const val CATALOG_MAX_AGE_MS = 30 * 60_000L
        /** Auto-launch: repaint the one-row list only if the launcher is still in front after this. */
        private const val AUTO_LAUNCH_REPAINT_MS = 400L
        /** Start-time refreshes wait until the resume frame (and a launched app) are done. */
        private const val CATALOG_REFRESH_DELAY_MS = 500L

        /** Commands whose row shows a current value (04-commands). */
        private val VALUE_COMMANDS = listOf(
            BuiltinCommand.REFRESH_MODE, BuiltinCommand.FRONT_LIGHT, BuiltinCommand.WIFI,
            BuiltinCommand.BLUETOOTH, BuiltinCommand.TIMER,
        )
        private val FRONT_LIGHT_STEPS = listOf(0, 10, 20, 30, 40, 50, 60, 80, 100)
        private val REFRESH_MODES = listOf("Ultrafast", "Fast", "Balanced", "HD")
        private val TIMER_MINUTES = listOf(5, 10, 15, 25, 30, 45, 60)

        private val KIND_LABELS = ItemKind.entries.map { it.label.uppercase(Locale.ROOT) }.toTypedArray()
        private val KIND_VERBS = ItemKind.entries.map {
            when (it) {
                ItemKind.APP, ItemKind.SETTING -> "OPEN"
                ItemKind.MODE -> "SWITCH"
                else -> "RUN"
            }
        }.toTypedArray()
    }
}

/**
 * `secret set NAME VALUE`, `secret rm NAME`, `secret list`: manage device-only secrets from the
 * search bar. The value is masked in the bar and never shown, logged or put in a status line.
 */
internal class SecretCommand(private val op: String, private val name: String?, private val value: String?, val maskFrom: Int) {
    val verb get() = when (op) { "set" -> "SAVE"; "rm" -> "REMOVE"; else -> "SHOW" }
    val clearsQuery get() = op == "set" || op == "rm"

    fun title(store: SecretFile): String = when (op) {
        "set" -> when {
            name == null -> "secret set NAME VALUE"
            !SecretFile.isValidName(name) -> "Invalid name (use A-Z a-z 0-9 _ . -)"
            value.isNullOrEmpty() -> "Save secret $name: type the value"
            else -> "Save secret $name (${value.length} chars)"
        }
        "rm" -> if (name == null) "secret rm NAME" else "Remove secret $name"
        else -> "Secrets: set NAME VALUE · rm NAME · list"
    }

    /** io thread. Returns a status line (never contains the value). */
    fun run(store: SecretFile): String = when (op) {
        "set" -> if (name != null && !value.isNullOrEmpty() && store.set(name, value)) "Saved secret $name" else "Could not save secret"
        "rm" -> if (name != null && store.remove(name)) "Removed secret $name" else "No secret named ${name ?: "?"}"
        else -> store.names().let { if (it.isEmpty()) "No secrets stored" else "Secrets: " + it.joinToString(", ") }
    }

    companion object {
        fun parse(q: String): SecretCommand? {
            val t = q.trimStart()
            if (!t.startsWith("secret ", ignoreCase = true) && !t.equals("secret", ignoreCase = true)) return null
            val lead = q.length - t.length
            val parts = t.split(' ', limit = 4)
            val op = parts.getOrNull(1)?.lowercase() ?: "list"
            return when (op) {
                "set" -> {
                    val name = parts.getOrNull(2)?.takeIf { it.isNotEmpty() }
                    val value = parts.getOrNull(3)
                    val mask = if (value != null) lead + parts[0].length + 1 + parts[1].length + 1 + parts[2].length + 1 else -1
                    SecretCommand("set", name, value, mask)
                }
                "rm", "remove", "delete" -> SecretCommand("rm", parts.getOrNull(2)?.takeIf { it.isNotEmpty() }, null, -1)
                else -> SecretCommand("list", null, null, -1)
            }
        }
    }
}

/**
 * Optional Onyx EPD calls via reflection. Unverified on the Palma; never required.
 *
 * Never probed at startup or on any automatic path: only `> Full refresh` and the Refresh mode
 * picker call it. A secondary source reports that loading EpdController can run a static
 * initialiser that fails on some Boox ROMs and leaves the class unusable for the process, so the
 * first failure (any Throwable, including ExceptionInInitializerError / NoClassDefFoundError)
 * disables every later attempt. [attempts] lets tests assert nothing touched it.
 */
internal object Epd {
    @Volatile private var unavailable = false
    @Volatile var attempts = 0
        private set

    fun fullRefresh(v: View): Boolean = call(v, "invalidate", "GC")

    /** Default update mode for [root]'s window; [mode] is an Onyx UpdateMode name. */
    fun setDefaultMode(root: View, mode: String): Boolean = call(root, "setViewDefaultUpdateMode", mode)

    private fun call(v: View, method: String, mode: String): Boolean {
        if (unavailable) return false
        attempts++
        return try {
            val loader = v.javaClass.classLoader
            val ctl = Class.forName("com.onyx.android.sdk.api.device.epd.EpdController", true, loader)
            val modeCls = Class.forName("com.onyx.android.sdk.api.device.epd.UpdateMode", true, loader)
            @Suppress("UNCHECKED_CAST")
            val m = java.lang.Enum.valueOf(modeCls as Class<out Enum<*>>, mode)
            ctl.getMethod(method, View::class.java, modeCls).invoke(null, v, m)
            true
        } catch (_: Throwable) {
            unavailable = true
            false
        }
    }
}
