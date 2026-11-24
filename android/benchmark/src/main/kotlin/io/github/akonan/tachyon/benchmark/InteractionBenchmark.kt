package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.TraceSectionMetric.Mode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Interactive latency on a profile-compiled build (CompilationMode.Partial = what the owner
 * gets after installing the Baseline Profile): HOME press, typing, search-to-launch, swipe-to-launch.
 *
 * Metrics are trace sections only (no FrameTimingMetric / StartupTimingMetric: they need
 * RenderThread frames, which the default software window does not produce).
 * "launching: <pkg>" is the system's own async slice (system_server, ActivityMetricsLogger):
 * intent → first frame of the target app, i.e. what the user waits for after the tap.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class InteractionBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val compilation = CompilationMode.Partial(BaselineProfileMode.Require)


    /** Real HOME key (UiDevice.pressHome → PhoneWindowManager) from Settings. */
    @Test
    fun homePressFromApp() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            launching(PKG, "homeLaunching"),
            TraceSectionMetric("tachyon.homeResume", Mode.First, label = "homeResume", targetPackageOnly = false),
            viewDraws(),
            frames(),
        ) + lockMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            openSettings()
            // Unlock while Settings is in front: the launcher has a publish pending when HOME
            // brings it back (lockscreen on via the perf fixture; it runs settleMs later).
            forgetLockImage()
            if (lockOn()) {
                lockAndUnlock(SETTINGS_PKG)
                check(lockPending() != false) { "no lock-screen publish pending before the HOME press" }
            }
            guardMeasuredWindow()
        },
    ) {
        device.pressHome()
        waitForPackage(PKG)
        device.waitForIdle()
    }

    /** HOME press while the launcher is in front with a query typed: reset to Home in one frame. */
    @Test
    fun homePressFromSearch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.homeReset", Mode.First),
            TraceSectionMetric("tachyon.homeResume", Mode.First, label = "homeResume", targetPackageOnly = false),
            viewDraws(),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
            typeKeys("ob", gapMs = 60)
            device.waitForIdle()
            guardMeasuredWindow()
        },
    ) {
        device.pressHome()
        SystemClock.sleep(300)
    }

    /**
     * HOME from the app an auto-launch opened (search.autoLaunch): the launcher reset to Home while
     * stopped, so the return should be one frame. Counted for 1 s after the press.
     */
    @Test
    fun homePressAfterAutoLaunch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            launching(PKG, "homeLaunching"),
            viewDraws(),
            frames(),
            imeShownCount(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            autoLaunchFromSearch()
            guardMeasuredWindow()
        },
    ) {
        device.pressHome()
        waitForPackage(PKG)
        SystemClock.sleep(1000)
    }

    /** HOME while an Actions sheet is open (long-pressed pin): one state change, one frame within 1 s. */
    @Test
    fun homePressFromSheet() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.homeReset", Mode.First),
            viewDraws(),
            frames(),
            imeShownCount(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            openPinSheet()
            guardMeasuredWindow()
        },
    ) {
        device.pressHome()
        SystemClock.sleep(1000)
    }

    /** Swipe up on Home → search open (keyboard auto-shown). */
    @Test
    fun swipeUpToSearch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.stateChange", Mode.First),
            TraceSectionMetric("tachyon.draw", Mode.Max, label = "drawMax"),
            imeShown(),
            viewDraws(),
            frames(),
        ) + mainFrameMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
        },
    ) {
        swipeUpToSearch()
    }

    /** Type "obs" one key at a time (150 ms apart, a fast e-ink typist). */
    @Test
    fun typeObs() = rule.measureRepeated(
        packageName = PKG,
        metrics = mainFrameMetrics() + listOf(
            viewDraws(),
            frames(),
            partialDraws(),
            TraceSectionMetric("tachyon.search", Mode.Average, label = "searchAvg"),
            TraceSectionMetric("tachyon.search", Mode.Max, label = "searchMax"),
            TraceSectionMetric("tachyon.search", Mode.Count, label = "search"),
            TraceSectionMetric("tachyon.draw", Mode.Average, label = "drawAvg"),
            TraceSectionMetric("tachyon.draw", Mode.Max, label = "drawMax"),
            TraceSectionMetric("tachyon.keyToDraw", Mode.Average, label = "keyToDrawAvg", targetPackageOnly = false),
            TraceSectionMetric("tachyon.keyToDraw", Mode.Max, label = "keyToDrawMax", targetPackageOnly = false),
        ) + lockMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            // Unlock on Home, then straight into search: the pending publish fires (settleMs) while
            // searching and must keep deferring through the typing below.
            forgetLockImage()
            if (lockOn()) {
                lockAndUnlock(PKG)
                check(lockPending() != false) { "no lock-screen publish pending before typing" }
            }
            swipeUpToSearch()
        },
    ) {
        typeKeys("obs")
        device.waitForIdle()
    }

    /** Type "sett", then Enter → Settings (best match) in front. */
    @Test
    fun searchToLaunch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.activate", Mode.First),
            TraceSectionMetric("tachyon.launch", Mode.First),
            launching(SETTINGS_PKG, "targetLaunching"),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
            typeKeys("sett", gapMs = 80)
            device.waitForIdle()
        },
    ) {
        device.pressKeyCode(KeyEvent.KEYCODE_ENTER)
        waitForPackage(SETTINGS_PKG)
    }

    /** Swipe right on Home → YouTube (default config binding). */
    @Test
    fun swipeToLaunch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.activate", Mode.First),
            TraceSectionMetric("tachyon.launch", Mode.First),
            launching(YOUTUBE_PKG, "targetLaunching"),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
        },
    ) {
        swipeHorizontal(right = true)
        waitForPackage(YOUTUBE_PKG)
    }

    /** Tap the YouTube pin on Home → YouTube in front (the owner's main launch path). */
    @Test
    fun tapPinToLaunch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.activate", Mode.First),
            TraceSectionMetric("tachyon.launch", Mode.First),
            launching(YOUTUBE_PKG, "targetLaunching"),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
        },
    ) {
        tapPin("YouTube")
        waitForPackage(YOUTUBE_PKG)
    }

    /** Tap the search bar on Home → search open (one state change, one repaint). */
    @Test
    fun tapBarToSearch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.stateChange", Mode.First),
            imeShown(),
            viewDraws(),
            frames(),
        ) + mainFrameMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
        },
    ) {
        tapBar()
        SystemClock.sleep(700)
        device.waitForIdle()
    }

    /** Type "sett", then tap the best-match row → Settings in front. */
    @Test
    fun tapRowToLaunch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.activate", Mode.First),
            TraceSectionMetric("tachyon.launch", Mode.First),
            launching(SETTINGS_PKG, "targetLaunching"),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
            typeKeys("sett", gapMs = 80)
            device.waitForIdle()
        },
    ) {
        tapRow(0)
        waitForPackage(SETTINGS_PKG)
    }

    /** Volume key in search: the selection moves one row (one frame, two rows of damage). */
    @Test
    fun volumeKeySelect() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(viewDraws(), frames(), partialDraws()) + mainFrameMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
            typeKeys("s", gapMs = 80)
            device.waitForIdle()
            SystemClock.sleep(300)
        },
    ) {
        device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_UP)
        SystemClock.sleep(300)
        device.waitForIdle()
    }

    /** HOME pressed while Home is showing: search with the keyboard (home.homeOpensSearch). */
    @Test
    fun homeOnHomeToSearch() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.stateChange", Mode.First),
            imeShown(),
            viewDraws(),
            frames(),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            SystemClock.sleep(300)
        },
    ) {
        device.pressHome()
        SystemClock.sleep(700)
        device.waitForIdle()
    }

    /** "agent " then the prompt: the list is frozen, each key repaints the bar and preview row only. */
    @Test
    fun argumentTyping() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            viewDraws(),
            frames(),
            partialDraws(),
            TraceSectionMetric("tachyon.keyToDraw", Mode.Average, label = "keyToDrawAvg", targetPackageOnly = false),
            TraceSectionMetric("tachyon.draw", Mode.Average, label = "drawAvg"),
        ) + mainFrameMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(15),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
            typeKeys("agent ", gapMs = 80)
            device.waitForIdle()
            SystemClock.sleep(300)
        },
    ) {
        typeKeys("fix")
        device.waitForIdle()
    }
}
