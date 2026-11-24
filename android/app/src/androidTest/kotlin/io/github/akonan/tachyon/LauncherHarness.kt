package io.github.akonan.tachyon

import android.app.Instrumentation
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.platform.AppGraph
import io.github.akonan.tachyon.core.search.Screen
import io.github.akonan.tachyon.ui.LauncherView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Shared setup for the activity tests. End-to-end tests of the launcher activity on a device/emulator (no Robolectric, no Espresso):
 * real views, real config loading and files, real key injection for volume keys. App launches
 * are recorded by [RecordingExecutor] instead of leaving the launcher.
 *
 * The user's config.json (if any) is backed up before each test and restored after. The default
 * layer is the example config from `fixtures/`, not the neutral config the app ships.
 */
abstract class LauncherHarness {

    protected val instr: Instrumentation = InstrumentationRegistry.getInstrumentation()
    protected lateinit var scenario: ActivityScenario<LauncherActivity>
    protected lateinit var activity: LauncherActivity
    protected lateinit var recorder: RecordingExecutor
    protected var configFile: File? = null
    /** fixtures/assets/default-config.json, packed into the test APK. */
    protected val exampleConfig: String by lazy { instr.context.assets.open("default-config.json").use { String(it.readBytes()) } }
    private var backup: ByteArray? = null

    @Before
    fun setUp() {
        val ctx = instr.targetContext
        configFile = File(ctx.getExternalFilesDir(null), "config.json")
        backup = configFile!!.takeIf { it.isFile }?.readBytes()
        configFile!!.delete()
        TestHooks.wrapExecutor = { real -> RecordingExecutor(real).also { recorder = it } }
        // The example config (pins, gestures, modes, an HTTP action) stands in for the bundled
        // default, which is a neutral first run with nothing pinned.
        TestHooks.defaultConfig = exampleConfig
        launch()
    }

    protected fun launch() {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(instr.targetContext, LauncherActivity::class.java))
        scenario = ActivityScenario.launch(intent)
        scenario.onActivity { activity = it }
        if (!activity.executorWrapped) {
            // The system had already started Home before the hook was set: rebuild it with the hook.
            scenario.recreate()
            scenario.onActivity { activity = it }
        }
        assertTrue("executor hook applied", activity.executorWrapped)
        // Defaults: config.json was removed, so reload to drop any override loaded earlier.
        reload()
        // Deterministic ranking: no frecency from earlier runs (emulator only).
        main { activity.engine.run(io.github.akonan.tachyon.core.action.Action.Builtin(BuiltinCommand.CLEAR_HISTORY)) }
        main { activity.handleBack(); activity.handleBack() }
        waitFor("first frame") { Perf.firstDrawMs >= 0 }
    }

    @After
    fun tearDown() {
        TestHooks.wrapExecutor = null
        TestHooks.defaultConfig = null
        val f = configFile ?: return
        val b = backup
        if (b != null) f.writeBytes(b) else f.delete()
        runCatching { reload() }
        runCatching { scenario.close() }
    }

    // ------------------------------------------------------------------ helpers

    protected fun <T> main(block: () -> T): T {
        var r: Any? = null
        instr.runOnMainSync { r = block() }
        instr.waitForIdleSync()
        @Suppress("UNCHECKED_CAST")
        return r as T
    }

    protected fun waitFor(what: String, timeoutMs: Long = 5000, cond: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (main(cond)) return
            SystemClock.sleep(20)
        }
        fail("timed out waiting for $what")
    }

    protected fun reload() {
        val before = main { activity.configLoads }
        main { activity.uiBuiltin(BuiltinCommand.RELOAD_CONFIG, null, null) }
        waitFor("config reload") { activity.configLoads > before }
    }

    protected val view: LauncherView get() = activity.view

    /**
     * Wait until the keyboard has settled (bar position unchanged for 600 ms, at most 5 s). Its
     * arrival moves the bar once: that frame belongs to "open search", not to the next keystroke
     * (on the emulator Gboard can take seconds after a hide/show pair).
     */
    protected fun settleKeyboard() {
        instr.waitForIdleSync()
        SystemClock.sleep(300)
        var last = main { view.bottomInset }
        var stableSince = SystemClock.uptimeMillis()
        val end = stableSince + 5_000
        while (SystemClock.uptimeMillis() < end && SystemClock.uptimeMillis() - stableSince < 600) {
            SystemClock.sleep(100)
            val now = main { view.bottomInset }
            if (now != last) { last = now; stableSince = SystemClock.uptimeMillis() }
        }
    }

    /** Type through the same InputConnection the IME uses. */
    protected fun type(text: String) = main {
        val ic = view.onCreateInputConnection(EditorInfo())
        ic.commitText(text, 1)
    }

    protected fun rows(): List<String> = main { (0 until view.rowCount).map { view.rowTitle[it] ?: "" } }
    protected fun selectedTitle(): String? = main { view.rowTitle.getOrNull(view.selected).takeIf { view.selected >= 0 } }

    protected fun key(code: Int) = instr.sendKeyDownUpSync(code)

    /** Dispatch a key straight to the activity (bypasses whichever IME is installed). */
    protected fun keyToActivity(code: Int) = main {
        val t = SystemClock.uptimeMillis()
        activity.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        activity.dispatchKeyEvent(KeyEvent(t, t + 30, KeyEvent.ACTION_UP, code, 0))
    }

    protected fun swipe(fromX: Float, toX: Float, fromY: Float, toY: Float) = main {
        val t = SystemClock.uptimeMillis()
        val steps = 8
        view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, fromY, 0))
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            view.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 10L, MotionEvent.ACTION_MOVE, fromX + (toX - fromX) * f, fromY + (toY - fromY) * f, 0))
        }
        view.dispatchTouchEvent(MotionEvent.obtain(t, t + steps * 10L + 10, MotionEvent.ACTION_UP, toX, toY, 0))
    }

    /** A vertical drag from [fromY] to [toY] in [ms], sampled every [stepMs]; the finger stays down unless [lift]. */
    protected fun drag(x: Float, fromY: Float, toY: Float, ms: Long, stepMs: Long = 4, lift: Boolean = true) = main {
        val t = SystemClock.uptimeMillis()
        view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, fromY, 0))
        var at = stepMs
        while (at <= ms) {
            view.dispatchTouchEvent(MotionEvent.obtain(t, t + at, MotionEvent.ACTION_MOVE, x, fromY + (toY - fromY) * at / ms.toFloat(), 0))
            at += stepMs
        }
        if (lift) view.dispatchTouchEvent(MotionEvent.obtain(t, t + ms + stepMs, MotionEvent.ACTION_UP, x, toY, 0))
    }

    protected fun writeConfig(json: String) {
        configFile!!.writeText(json)
        reload()
    }


    /** Pretend [extra] apps are installed (test-only: the real list plus stand-ins). */
    protected fun withApps(vararg extra: AppEntry) = main {
        val e = activity.engine
        val have = e.apps.map { it.packageName }.toSet()
        e.setCatalog(e.apps + extra.filter { it.packageName !in have }, e.shortcuts)
    }

}
