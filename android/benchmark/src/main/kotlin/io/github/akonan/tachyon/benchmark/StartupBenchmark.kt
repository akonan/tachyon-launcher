package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Launcher startup through the HOME intent, for every start type and compilation mode:
 * - COLD: process killed while Settings is in front, then HOME.
 * - WARM: process alive, activity recreated (CLEAR_TASK).
 * - HOT: Settings in front, then HOME (onNewIntent: the HOME-press path).
 * Compilation: None (JIT only), BaselineProfile (CompilationMode.Partial: what a sideload gets
 * after the profile is installed) and Full (`cmd package compile -m speed`).
 *
 * Time to display = the system's "launching: io.github.akonan.tachyon" slice (intent → first frame
 * drawn; the number `am start -W` reports as TotalTime). StartupTimingMetric is not used: it needs
 * RenderThread frames, which the default software window does not have.
 */
@LargeTest
@RunWith(Parameterized::class)
@OptIn(ExperimentalMetricApi::class)
class StartupBenchmark(private val startup: StartupMode, private val compilation: String) {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private fun compilationMode(): CompilationMode = when (compilation) {
        "None" -> CompilationMode.None()
        "BaselineProfile" -> CompilationMode.Partial(BaselineProfileMode.Require)
        "Full" -> CompilationMode.Full()
        else -> error(compilation)
    }

    @Test
    fun startup() = rule.measureRepeated(
        packageName = PKG,
        metrics = buildList {
            add(launching(PKG, "timeToDisplay"))
            if (startup != StartupMode.HOT) {
                add(TraceSectionMetric("tachyon.onCreate", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("tachyon.firstDraw", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("Choreographer#doFrame%", TraceSectionMetric.Mode.First, label = "firstFrame"))
                // Main-thread part of arming the lock-screen cadence after the first frame (lock on).
                add(TraceSectionMetric("tachyon.lockArm", TraceSectionMetric.Mode.First))
            } else {
                add(TraceSectionMetric("tachyon.homeResume", TraceSectionMetric.Mode.First, label = "homeResume", targetPackageOnly = false))
            }
            if (startup == StartupMode.COLD) {
                add(TraceSectionMetric("bindApplication", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("tachyon.init", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("tachyon.fonts", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("tachyon.snapshotLoad", TraceSectionMetric.Mode.First))
                add(TraceSectionMetric("tachyon.configLoad", TraceSectionMetric.Mode.First))
            }
            add(viewDraws())
            addAll(lockMetrics())
        },
        compilationMode = compilationMode(),
        startupMode = startup,
        iterations = iterations(if (startup == StartupMode.COLD) 10 else 8),
        setupBlock = {
            // A launcher is only ever started from behind another app (or at boot).
            openSettings()
            // Process start counts as an unlock (lockscreen on in the perf fixture): without the
            // image the publish settleMs after the first frame really renders, outside the window.
            forgetLockImage()
            guardMeasuredWindow() // the 1 s late-work window must not straddle the clock's minute redraw
        },
    ) {
        startHome(clearTask = startup == StartupMode.WARM)
        // Let late work (index build, catalog refresh, insets, profile write) land inside the
        // trace: it must not repaint. 1 s covers the post-first-draw catalog refresh on the emulator.
        SystemClock.sleep(LATE_WORK_MS)
    }

    companion object {
        const val LATE_WORK_MS = 1_000L

        @JvmStatic
        @Parameterized.Parameters(name = "{0}_{1}")
        fun params(): List<Array<Any>> {
            val out = ArrayList<Array<Any>>()
            for (m in listOf(StartupMode.COLD, StartupMode.WARM, StartupMode.HOT)) {
                for (c in listOf("None", "BaselineProfile", "Full")) out += arrayOf(m, c)
            }
            return out
        }
    }
}
