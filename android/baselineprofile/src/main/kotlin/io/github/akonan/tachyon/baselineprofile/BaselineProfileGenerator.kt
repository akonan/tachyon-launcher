package io.github.akonan.tachyon.baselineprofile

import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the Baseline Profile + Startup Profile (DEX layout) for :app.
 *
 * Journeys: cold start from HOME, HOME resume from another app, swipe up + typing several query
 * kinds (apps, keyword action, calculator, `>` commands, `mode`/`dash` + Enter), selection keys,
 * back, Enter → launch, and the touch paths: tap a Home pin, tap the search bar, tap a result row. Run by scripts/baseline-profile.sh on the emulator only; the output is
 * copied into app/src/main/generated/baselineProfiles/.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = PKG,
        includeInStartupProfile = true,
        maxIterations = 8,
        stableIterations = 3,
    ) {
        // Cold start through the HOME intent (what the system does at boot / after a kill).
        // (Shell start: startActivityAndWait needs RenderThread frames; the default software
        // window has none.)
        device.executeShellCommand("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $PKG/.LauncherActivity")
        device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)
        device.waitForIdle()

        // HOME on Home opens search (home.homeOpensSearch); HOME again closes it.
        device.pressHome()
        SystemClock.sleep(500)
        device.pressHome()
        device.waitForIdle()

        // HOME resume from another app.
        device.executeShellCommand("am start -W -a android.settings.SETTINGS")
        device.wait(Until.hasObject(By.pkg("com.android.settings").depth(0)), 5_000)
        device.pressHome()
        device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)
        device.waitForIdle()

        // Swipe up → search, then the common query kinds.
        val w = device.displayWidth
        val h = device.displayHeight
        device.swipe(w / 2, (h * 0.62f).toInt(), w / 2, (h * 0.30f).toInt(), 6)
        SystemClock.sleep(500)
        for (q in listOf("obs", "yt cats", "2*3", "set", "agent fix it", "zqxv")) {
            type(q)
            device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_DOWN)
            device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_UP)
            clear(q.length)
        }
        // Screens reached by word jumps (confirmed with Enter), then Back to Home and the bar tap.
        for (q in listOf("mode", "dash")) {
            type(q)
            device.pressKeyCode(KeyEvent.KEYCODE_ENTER)
            SystemClock.sleep(300)
            device.pressBack()
            device.waitForIdle()
            tap("bar", 0)
            SystemClock.sleep(500)
        }
        device.pressKeyCode(KeyEvent.KEYCODE_PERIOD, KeyEvent.META_SHIFT_ON) // '>'
        SystemClock.sleep(200)
        clear(1)

        // Enter → launch the best match (Settings), then HOME.
        type("sett")
        device.pressKeyCode(KeyEvent.KEYCODE_ENTER)
        device.wait(Until.hasObject(By.pkg("com.android.settings").depth(0)), 5_000)
        device.pressHome()
        device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)

        // Tap the bar, type, tap the best-match row → Settings, then HOME.
        device.waitForIdle()
        tap("bar", 0)
        SystemClock.sleep(500)
        type("sett")
        tap("row", 0)
        device.wait(Until.hasObject(By.pkg("com.android.settings").depth(0)), 5_000)
        device.pressHome()
        device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)
        device.waitForIdle()

        // Tap a Home pin (YouTube in the default config), then HOME.
        tapLabel("pin", "YouTube")
        SystemClock.sleep(1_000)
        device.pressHome()
        device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)
        device.waitForIdle()

        // Swipe right on Home (YouTube in the default config) and back.
        val y = (h * 0.55f).toInt()
        device.swipe((w * 0.25f).toInt(), y, (w * 0.75f).toInt(), y, 6)
        SystemClock.sleep(1_000)
        device.pressHome()
        device.waitForIdle()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.type(text: String) {
        for (c in text) {
            val code = when (c) {
                ' ' -> KeyEvent.KEYCODE_SPACE
                '*' -> KeyEvent.KEYCODE_STAR
                in 'a'..'z' -> KeyEvent.KEYCODE_A + (c - 'a')
                in '0'..'9' -> KeyEvent.KEYCODE_0 + (c - '0')
                else -> error("unsupported '$c'")
            }
            device.pressKeyCode(code)
            SystemClock.sleep(60)
        }
        device.waitForIdle()
    }

    /** Launcher layout from `dumpsys activity` ("Tachyon layout": kind index x y label). */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.layout(): List<List<String>> =
        device.executeShellCommand("dumpsys activity $PKG/.LauncherActivity").lineSequence()
            .dropWhile { !it.trim().startsWith("Tachyon layout") }.drop(1)
            .map { it.trim().split(' ', limit = 5) }.filter { it.size >= 4 && it[0] != "state" }.toList()

    private fun androidx.benchmark.macro.MacrobenchmarkScope.tap(kind: String, index: Int) {
        val e = layout().firstOrNull { it[0] == kind && it[1] == index.toString() } ?: return
        device.click(e[2].toInt(), e[3].toInt())
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.tapLabel(kind: String, label: String) {
        val e = layout().firstOrNull { it[0] == kind && it.getOrNull(4) == label } ?: return
        device.click(e[2].toInt(), e[3].toInt())
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clear(n: Int) {
        repeat(n) { device.pressKeyCode(KeyEvent.KEYCODE_DEL) }
        device.waitForIdle()
    }

    companion object {
        const val PKG = "io.github.akonan.tachyon"
    }
}
