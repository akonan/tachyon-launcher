package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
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
 * Lock-screen publisher cost (WI-3/WI-8), through the DUMP-protected adb trigger
 * (`PUBLISH_LOCKSCREEN`, `am broadcast` returns when the publish finished):
 * - publish: a forced publish with the launcher on Home: render, PNG encode, atomic write
 *   (tachyon-lock thread) and the main-thread request (`tachyon.lockRequest`, a flag check and a post).
 * - skipUnchanged: the same content not forced: the fingerprint matches, nothing is rendered.
 * Neither may repaint the launcher (`viewDraws` 0).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class LockScreenBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private fun broadcast(force: Boolean) =
        "am broadcast -n $PKG/.platform.CommandReceiver -a $PKG.PUBLISH_LOCKSCREEN --ez force $force"

    @Test
    fun publish() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.lockRequest", Mode.First),
            TraceSectionMetric("tachyon.lockRender", Mode.First),
            TraceSectionMetric("tachyon.lockEncode", Mode.First),
            TraceSectionMetric("tachyon.lockWrite", Mode.First),
            TraceSectionMetric("tachyon.lockPublish", Mode.First),
            lockRenders(),
            viewDraws(),
        ),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = null,
        iterations = iterations(10),
        setupBlock = {
            launcherHome()
            guardMeasuredWindow()
        },
    ) {
        device.executeShellCommand(broadcast(true))
        SystemClock.sleep(300)
    }

    @Test
    fun skipUnchanged() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.lockPublish", Mode.First),
            lockRenders(),
            viewDraws(),
        ),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = null,
        iterations = iterations(10),
        setupBlock = {
            launcherHome()
            device.executeShellCommand(broadcast(true)) // current content on disk
            guardMeasuredWindow()
        },
    ) {
        device.executeShellCommand(broadcast(false))
        SystemClock.sleep(300)
    }
}
