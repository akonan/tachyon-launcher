package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.filters.LargeTest
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Tachyon vs Olauncher (the owner's previous launcher, `app.olauncher` from F-Droid) with the same
 * trace-only methodology: the system's own `launching: <pkg>` slice (intent -> first frame) for
 * COLD/WARM/HOT starts through the HOME intent, the real HOME key from Settings, and a search
 * launch (swipe up, type "sett": Olauncher launches the unique match itself, Tachyon on Enter).
 * Olauncher is not profileable, so only system-side slices are available for it (no in-app
 * sections, no frame counts); compilation is the same mode for both (Full = `speed`).
 *
 * Run only through scripts/perf.sh with BASELINE=olauncher, which installs and verifies the APK
 * on the emulator, sets HOME per test, and restores Tachyon as HOME afterwards. Skipped when the
 * baseline package is not installed. Emulator only.
 */
@LargeTest
@RunWith(Parameterized::class)
@OptIn(ExperimentalMetricApi::class)
class BaselineLauncherBenchmark(private val launcher: String) {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val pkg get() = if (launcher == "tachyon") PKG else OLAUNCHER
    private val component get() = if (launcher == "tachyon") "$PKG/.LauncherActivity" else "$OLAUNCHER/.MainActivity"

    private fun MacrobenchmarkScope.setHome() {
        device.executeShellCommand("cmd package set-home-activity $component")
    }

    private fun MacrobenchmarkScope.home(clearTask: Boolean = false) {
        val flags = if (clearTask) " -f 0x10008000" else ""
        device.executeShellCommand("am start -W$flags -a android.intent.action.MAIN -c android.intent.category.HOME -n $component")
    }

    private fun installed(): Boolean {
        val out = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
            .executeShellCommand("pm path $pkg")
        return out.contains("package:")
    }

    private fun startup(mode: StartupMode) {
        assumeTrue("$pkg not installed (BASELINE=olauncher scripts/perf.sh installs it)", installed())
        rule.measureRepeated(
            packageName = pkg,
            metrics = listOf(launching(pkg, "timeToDisplay")),
            compilationMode = CompilationMode.Full(),
            startupMode = mode,
            iterations = iterations(if (mode == StartupMode.COLD) 10 else 8),
            setupBlock = {
                setHome()
                openSettings()
            },
        ) {
            home(clearTask = mode == StartupMode.WARM)
            SystemClock.sleep(800)
        }
    }

    @Test fun cold() = startup(StartupMode.COLD)
    @Test fun warm() = startup(StartupMode.WARM)
    @Test fun hot() = startup(StartupMode.HOT)

    /** Real HOME key from Settings (PhoneWindowManager), the launcher process alive. */
    @Test
    fun homeKeyFromApp() {
        assumeTrue(installed())
        rule.measureRepeated(
            packageName = pkg,
            metrics = listOf(launching(pkg, "homeLaunching")),
            compilationMode = CompilationMode.Full(),
            startupMode = null,
            iterations = iterations(12),
            setupBlock = {
                setHome()
                home()
                SystemClock.sleep(300)
                openSettings()
            },
        ) {
            device.pressHome()
            waitForPackage(pkg)
            device.waitForIdle()
        }
    }

    /** Swipe up, type "sett" -> Settings in front (Olauncher: unique match launches; Tachyon: Enter). */
    @Test
    fun searchToLaunch() {
        assumeTrue(installed())
        rule.measureRepeated(
            packageName = pkg,
            metrics = listOf(launching(SETTINGS_PKG, "targetLaunching")),
            compilationMode = CompilationMode.Full(),
            startupMode = null,
            iterations = iterations(12),
            setupBlock = {
                setHome()
                device.executeShellCommand("am force-stop $SETTINGS_PKG")
                home()
                SystemClock.sleep(300)
                if (launcher == "tachyon") launcherHome()
                swipeUpToSearch()
            },
        ) {
            // Olauncher already launches on "set" (its only match on this image): type the whole
            // query inside the measured block for both.
            typeKeys("sett", gapMs = 80)
            if (launcher == "tachyon") device.pressKeyCode(KeyEvent.KEYCODE_ENTER)
            waitForPackage(SETTINGS_PKG)
        }
    }

    companion object {
        const val OLAUNCHER = "app.olauncher"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun params(): List<String> = listOf("tachyon", "olauncher")
    }
}
