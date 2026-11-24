package io.github.akonan.tachyon.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.TraceSectionMetric.Mode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.json.JSONObject
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

/**
 * A/B of `home.renderer` (window / layer / gpu) with trace-only metrics, so the software window
 * (which has no RenderThread, hence no FrameTimingMetric and no gfxinfo frames) is measurable
 * with the same yardstick as the hardware modes:
 * - start: the system's own "launching: io.github.akonan.tachyon" slice (intent → first frame drawn),
 * - typing: keystroke → onDraw done (tachyon.keyToDraw) and main-thread frame time,
 * - RenderThread time per frame where it exists (DrawFrame*; zero in window mode).
 *
 * The renderer is set through config.json (a copy of the bundled default with only
 * home.renderer changed); any existing config.json is backed up and restored.
 */
@LargeTest
@RunWith(Parameterized::class)
@OptIn(ExperimentalMetricApi::class)
class RenderModeBenchmark(private val renderer: String) {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val compilation = CompilationMode.Partial(BaselineProfileMode.Require)

    @Before
    fun useRenderer() = writeRendererConfig(renderer)

    @Test
    fun coldStart() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            launching(PKG, "launching"),
            TraceSectionMetric("tachyon.onCreate", Mode.First),
            TraceSectionMetric("Choreographer#doFrame%", Mode.First, label = "firstDoFrame"),
        ),
        compilationMode = compilation,
        startupMode = StartupMode.COLD,
        iterations = iterations(8),
        setupBlock = { openSettings(); guardMeasuredWindow() },
    ) {
        startHome()
        SystemClock.sleep(300)
    }

    @Test
    fun homeFromApp() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            launching(PKG, "launching"),
            TraceSectionMetric("tachyon.homeResume", Mode.First, label = "homeResume", targetPackageOnly = false),
        ),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(10),
        setupBlock = { openSettings(); guardMeasuredWindow() },
    ) {
        device.pressHome()
        waitForPackage(PKG)
        SystemClock.sleep(200)
    }

    @Test
    fun typeObs() = rule.measureRepeated(
        packageName = PKG,
        metrics = listOf(
            TraceSectionMetric("tachyon.keyToDraw", Mode.Average, label = "keyToDrawAvg", targetPackageOnly = false),
            TraceSectionMetric("tachyon.keyToDraw", Mode.Max, label = "keyToDrawMax", targetPackageOnly = false),
            TraceSectionMetric("tachyon.search", Mode.Count, label = "search"),
            viewDraws(),
        ) + mainFrameMetrics(),
        compilationMode = compilation,
        startupMode = null,
        iterations = iterations(10),
        setupBlock = {
            launcherHome()
            swipeUpToSearch()
        },
    ) {
        typeKeys("obs")
        SystemClock.sleep(200)
    }

    companion object {
        private const val CFG = "/sdcard/Android/data/$PKG/files/config.json"
        private const val BAK = "$CFG.renderbak"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun params(): List<String> = listOf("window", "layer", "gpu")

        private fun shell(cmd: String): String = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).executeShellCommand(cmd)

        /** The launcher reads config.json from its startup snapshot; refresh it (process not running is fine). */
        private fun refreshSnapshot() {
            shell("am broadcast -n $PKG/.platform.CommandReceiver -a $PKG.RELOAD_CONFIG")
        }

        @JvmStatic
        @BeforeClass
        fun backup() {
            shell("mv $CFG $BAK")
        }

        @JvmStatic
        @AfterClass
        fun restore() {
            shell("rm -f $CFG")
            shell("mv $BAK $CFG")
            shell("am force-stop $PKG")
            refreshSnapshot()
            shell("am force-stop $PKG")
        }

        /** Bundled default with home.renderer replaced, written where the launcher reads overrides. */
        fun writeRendererConfig(renderer: String) {
            val instr = InstrumentationRegistry.getInstrumentation()
            val target = instr.context.createPackageContext(PKG, 0)
            val json = JSONObject(target.assets.open("default-config.json").bufferedReader().readText())
            json.getJSONObject("home").put("renderer", renderer)
            val tmp = File(instr.context.getExternalFilesDir(null), "render-config.json")
            tmp.writeText(json.toString(2))
            shell("mkdir -p /sdcard/Android/data/$PKG/files")
            shell("cp ${tmp.absolutePath} $CFG")
            shell("am force-stop $PKG") // next start reads it (the renderer is fixed per window)
            refreshSnapshot()
            shell("am force-stop $PKG")
        }
    }
}
