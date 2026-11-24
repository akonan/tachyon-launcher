package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start with a realistic user config.json (perf/fixtures/config.json: pins, modes, an agent
 * HTTP action, aliases), read from external storage and merged over the bundled default: the
 * path the owner runs once they customize anything. scripts/perf.sh pushes the fixture to
 * [FIXTURE]; this test copies it into the launcher's files dir and removes it afterwards.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class ConfigOverrideStartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** Restores whatever config.json perf.sh had pushed (perf/fixtures/lockscreen-on.json), or none. */
    @After
    fun removeOverride() {
        // executeShellCommand has no shell: one plain command per call.
        if (device.executeShellCommand("ls $BACKUP").trim() == BACKUP) device.executeShellCommand("mv $BACKUP $CONFIG")
        else device.executeShellCommand("rm -f $CONFIG")
        refreshSnapshot()
    }

    /** The launcher starts from its internal config snapshot; refresh it from the file just written. */
    private fun refreshSnapshot() {
        device.executeShellCommand("am broadcast -n $PKG/.platform.CommandReceiver -a $PKG.RELOAD_CONFIG")
        device.executeShellCommand("am force-stop $PKG")
    }

    @Test
    fun coldStartWithOverride() {
        val check = device.executeShellCommand("ls $FIXTURE").trim()
        require(check == FIXTURE) { "fixture missing: push perf/fixtures/config.json to $FIXTURE (scripts/perf.sh does)" }
        device.executeShellCommand("rm -f $BACKUP")
        if (device.executeShellCommand("ls $CONFIG").trim() == CONFIG) device.executeShellCommand("cp $CONFIG $BACKUP")
        device.executeShellCommand("cp $FIXTURE $CONFIG")
        refreshSnapshot()
        rule.measureRepeated(
            packageName = PKG,
            metrics = listOf(
                launching(PKG, "timeToDisplay"),
                TraceSectionMetric("tachyon.onCreate", TraceSectionMetric.Mode.First),
                TraceSectionMetric("tachyon.init", TraceSectionMetric.Mode.First),
                TraceSectionMetric("tachyon.configLoad", TraceSectionMetric.Mode.First),
                viewDraws(),
            ),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = iterations(10),
            setupBlock = { openSettings(); guardMeasuredWindow() },
        ) {
            startHome()
            SystemClock.sleep(StartupBenchmark.LATE_WORK_MS)
        }
    }

    companion object {
        const val FIXTURE = "/data/local/tmp/tachyon-perf-config.json"
        const val CONFIG = "/sdcard/Android/data/$PKG/files/config.json"
        const val BACKUP = "/sdcard/Android/data/$PKG/files/config.json.benchbak"
    }
}
