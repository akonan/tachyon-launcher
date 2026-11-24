package io.github.akonan.tachyon

import android.content.Intent
import android.os.SystemClock
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `home.renderer` changed at runtime (config reload) must change the renderer that actually draws
 * the window, not only the window flag. The check is the ViewRootImpl's renderer
 * ([View.isHardwareAccelerated] of the decor view), which a recreate() with a preserved window
 * used to leave at the old value until the process restarted.
 */
@RunWith(AndroidJUnit4::class)
class RendererSwitchTest : LauncherHarness() {

    private fun resumedLauncher(): LauncherActivity? {
        var found: LauncherActivity? = null
        instr.runOnMainSync {
            found = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<LauncherActivity>().firstOrNull()
        }
        return found
    }

    /** Wait for a resumed LauncherActivity other than [old] that has drawn, and adopt it. */
    private fun awaitNewInstance(old: LauncherActivity, timeoutMs: Long = 8_000) {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            val a = resumedLauncher()
            if (a != null && a !== old && main { a.window.decorView.isAttachedToWindow }) {
                activity = a
                instr.waitForIdleSync()
                return
            }
            SystemClock.sleep(50)
        }
        fail("no new LauncherActivity after the renderer switch")
    }

    private fun assertRenderer(hw: Boolean, layer: Int) {
        assertEquals("ViewRootImpl hardware renderer", hw, main { activity.windowHardwareAccelerated })
        assertEquals("root layer type", layer, main { activity.rootLayerTypeForTest })
    }

    private fun setRenderer(r: String) {
        configFile!!.writeText("""{"version": 1, "home": {"renderer": "$r"}}""")
        main { activity.uiBuiltin(io.github.akonan.tachyon.core.action.BuiltinCommand.RELOAD_CONFIG, null, null) }
    }

    @Test
    fun rendererFollowsConfigAfterReloadInFront() {
        assertRenderer(hw = false, layer = View.LAYER_TYPE_NONE) // default: software window

        var old = activity
        setRenderer("gpu")
        awaitNewInstance(old)
        assertRenderer(hw = true, layer = View.LAYER_TYPE_NONE)

        // gpu -> layer keeps the hardware window: an ordinary reload, no new instance.
        old = activity
        val loads = main { activity.configLoads }
        setRenderer("layer")
        waitFor("reload") { activity.configLoads > loads }
        assertSame("no new window for layer", old, resumedLauncher())
        assertRenderer(hw = true, layer = View.LAYER_TYPE_SOFTWARE)

        old = activity
        setRenderer("window")
        awaitNewInstance(old)
        assertRenderer(hw = false, layer = View.LAYER_TYPE_NONE)

        // A reload that does not change the window kind never replaces the activity.
        old = activity
        val l2 = main { activity.configLoads }
        main { activity.uiBuiltin(io.github.akonan.tachyon.core.action.BuiltinCommand.RELOAD_CONFIG, null, null) }
        waitFor("reload") { activity.configLoads > l2 }
        SystemClock.sleep(500)
        assertSame("plain reload keeps the instance", old, resumedLauncher())
    }

    @Test
    fun rendererFollowsConfigAfterReloadWhileStopped() {
        val old = activity
        // An app in front: the launcher is stopped when the reload arrives.
        instr.context.startActivity(
            Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        waitFor("launcher stopped", 8_000) { !old.startedForTest }
        setRenderer("gpu")
        waitFor("old instance finished") { old.isFinishing || old.isDestroyed }
        assertTrue("nothing started over the app in front", resumedLauncher() == null)

        // HOME: a new window with the configured renderer.
        instr.context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        awaitNewInstance(old)
        assertNotSame(old, activity)
        assertRenderer(hw = true, layer = View.LAYER_TYPE_NONE)

        val cur = activity
        setRenderer("window")
        awaitNewInstance(cur)
        assertFalse(main { activity.windowHardwareAccelerated })
    }
}
