package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.TraceSectionMetric.Mode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Experiment X6 (docs/research/home-search/action-plan.md): launcher frames and view draws in the
 * 1 s after a HOME press, from every path that leaves Home. Not run by scripts/perf.sh (the
 * minute-change case waits for a minute boundary); run it on the emulator with
 * `am instrument -e class io.github.akonan.tachyon.benchmark.HomeFramesExperiment`.
 * The budgeted guards are InteractionBenchmark.homePressAfterAutoLaunch / homePressFromSheet.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class HomeFramesExperiment {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val compilation = CompilationMode.Partial(BaselineProfileMode.Require)

    private fun metrics() = listOf(
        viewDraws(),
        frames(),
        TraceSectionMetric("tachyon.drawTick", Mode.Count, label = "drawTick"),
        TraceSectionMetric("tachyon.drawExternal", Mode.Count, label = "drawExternal"),
        imeShownCount(),
    )

    private fun run(setup: MacrobenchmarkScope.() -> Unit, its: Int = 10, guard: Boolean = true) = rule.measureRepeated(
        packageName = PKG,
        metrics = metrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(its),
        setupBlock = { setup(); if (guard) guardMeasuredWindow() },
    ) {
        device.pressHome()
        SystemClock.sleep(1000)
    }

    @Test fun fromApp() = run({ launcherHome(); openSettings() })

    @Test fun fromSearchText() = run({
        launcherHome(); swipeUpToSearch(); typeKeys("ob", gapMs = 60); device.waitForIdle()
    })

    @Test fun fromSheet() = run({ launcherHome(); openPinSheet() })

    @Test fun afterAutoLaunch() = run({ launcherHome(); autoLaunchFromSearch() })

    /** The minute changes while Settings is in front: onStart formats the new time before the first frame. */
    @Test fun fromAppAcrossMinute() = run({
        launcherHome(); openSettings()
        val ms = System.currentTimeMillis() % 60_000
        SystemClock.sleep(60_000 - ms + 1_500) // just past the next minute boundary (tick delivered while stopped)
    }, its = 5, guard = false)
}
