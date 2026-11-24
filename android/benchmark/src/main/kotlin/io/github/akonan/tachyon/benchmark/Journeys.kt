package io.github.akonan.tachyon.benchmark

import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

/**
 * Shared journeys for the launcher macrobenchmarks. The launcher draws everything in one custom
 * view (only the search field is an accessibility node), so steps wait on time/idle instead of
 * UI objects, and taps use the positions the launcher reports in
 * `dumpsys activity io.github.akonan.tachyon/.LauncherActivity` ("Tachyon layout"). Each benchmark's
 * trace-section counts prove that the expected work happened.
 */
const val PKG = "io.github.akonan.tachyon"
const val SETTINGS_PKG = "com.android.settings"
const val YOUTUBE_PKG = "com.google.android.youtube"

/**
 * A query that auto-launches one stock app on palma-api36 (search.autoLaunch: "photos" is the only
 * match on the emulator image, also with the launcher-bench stub apps installed; "photo" is not).
 */
const val AUTO_QUERY = "photos"
const val AUTO_PKG = "com.google.android.apps.photos"

/** Instrumentation args: `-e tachyon.iterations N` (default per benchmark). */
fun iterations(default: Int): Int =
    InstrumentationRegistry.getArguments().getString("tachyon.iterations")?.toIntOrNull() ?: default

/**
 * `-e tachyon.lock 1` (scripts/perf.sh with PERF_LOCK=1, the emulator default): lockscreen.enabled is
 * on in the pushed config, and the HOME/typing benchmarks really lock and unlock the screen to
 * have a publish pending. Never on a device (a PIN keyguard, and Boox's sleep screen).
 */
fun lockOn(): Boolean = InstrumentationRegistry.getArguments().getString("tachyon.lock") == "1"

fun homeIntent(): Intent = Intent(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_HOME)
    .setClassName(PKG, "$PKG.LauncherActivity")

/**
 * HOME intent through the shell (`am start -W` returns when the system saw the first frame).
 * Macrobenchmark's startActivityAndWait waits on RenderThread frame stats, which a software
 * window (home.renderer "window", the default) never produces.
 */
fun MacrobenchmarkScope.startHome(clearTask: Boolean = false) {
    val flags = if (clearTask) " -f 0x10008000" else "" // NEW_TASK | CLEAR_TASK (warm start)
    device.executeShellCommand("am start -W$flags -a android.intent.action.MAIN -c android.intent.category.HOME -n $PKG/.LauncherActivity")
}

/** System-side time to first frame of [pkg] (ActivityMetricsLogger "launching: <pkg>" slice). */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun launching(pkg: String, label: String) =
    androidx.benchmark.macro.TraceSectionMetric("launching: $pkg", androidx.benchmark.macro.TraceSectionMetric.Mode.First, label = label, targetPackageOnly = false)

/** Repaints of the launcher's own views (each one is an e-ink panel update). Renderer-independent. */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun viewDraws() = androidx.benchmark.macro.TraceSectionMetric(
    listOf("tachyon.draw", "tachyon.firstDraw"), label = "viewDraws", mode = androidx.benchmark.macro.TraceSectionMetric.Mode.Count,
)

/**
 * Window frames of the launcher (one `tachyon.frame` slice per ViewTreeObserver draw): every frame
 * is an e-ink panel update, whatever drew it (launcher view, clock, insets).
 */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun frames() = androidx.benchmark.macro.TraceSectionMetric("tachyon.frame", mode = androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "frames")

/**
 * Open search -> keyboard ready: the launcher's keyboard request (showIme) to the first insets
 * callback reporting the IME visible (`tachyon.imeShown`, async slice). Key: `tachyon.imeShownFirstMs`.
 */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun imeShown() = androidx.benchmark.macro.TraceSectionMetric("tachyon.imeShown", androidx.benchmark.macro.TraceSectionMetric.Mode.First, targetPackageOnly = false)

/** Keyboard show requests that completed in the measured block (0 expected after HOME). */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun imeShownCount() = androidx.benchmark.macro.TraceSectionMetric("tachyon.imeShown", androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "imeShown", targetPackageOnly = false)

/**
 * Lock-screen renders (`tachyon.lockRender`, the tachyon-lock thread). With `lockscreen.enabled` on
 * (scripts/perf.sh pushes perf/fixtures/lockscreen-on.json), budgets prove none happens inside a
 * startup, a HOME return or typing.
 */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun lockRenders() = androidx.benchmark.macro.TraceSectionMetric("tachyon.lockRender", androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "lockRender")

/**
 * Lock-screen work started in the measured window: requests (main-thread `tachyon.lockRequest`) and
 * publishes (`tachyon.lockPublish`, including "unchanged" checks), plus a LockScreen class
 * initialisation before the first frame (`tachyon.lockEarlyInit`). Budgets: max 0 in startups, the
 * HOME return and typing, measured with a publish really pending ([lockAndUnlock]) and the image
 * removed ([forgetLockImage]), so a regression would render inside the window and count.
 */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun lockMetrics() = listOf(
    androidx.benchmark.macro.TraceSectionMetric("tachyon.lockRequest", androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "lockRequest"),
    androidx.benchmark.macro.TraceSectionMetric("tachyon.lockPublish", androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "lockPublish"),
    androidx.benchmark.macro.TraceSectionMetric("tachyon.lockEarlyInit", androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "lockEarlyInit"),
    lockRenders(),
)

/** Remove the published image: the next publish cannot take the "unchanged" shortcut, it renders. */
fun MacrobenchmarkScope.forgetLockImage() {
    device.executeShellCommand("rm -f /sdcard/Pictures/tachyon-lockscreen.png")
}

/**
 * A real sleep, wake and keyguard dismissal (emulator: no PIN), so USER_PRESENT / SCREEN_ON reach
 * the launcher and a lock-screen publish is pending. Waits for [pkgInFront] to be back in front.
 */
fun MacrobenchmarkScope.lockAndUnlock(pkgInFront: String) {
    device.executeShellCommand("input keyevent KEYCODE_SLEEP")
    SystemClock.sleep(1_000)
    device.executeShellCommand("input keyevent KEYCODE_WAKEUP")
    SystemClock.sleep(500)
    device.executeShellCommand("wm dismiss-keyguard")
    waitForPackage(pkgInFront)
    device.waitForIdle()
}

/**
 * The launcher's pending lock-screen publish (dumpsys "lockPending unlock=.. screenOn=.. posted=..");
 * null when the build does not report it (an older APK in a TARGET_APK before/after comparison).
 */
fun MacrobenchmarkScope.lockPending(): Boolean? {
    val line = device.executeShellCommand("dumpsys activity $PKG/.LauncherActivity").lineSequence()
        .map { it.trim() }.firstOrNull { it.startsWith("lockPending ") } ?: return null
    return line.contains("unlock=true") || line.contains("screenOn=true")
}

/** Launcher-view draws whose damage was a partial rectangle (`eink.damage` regions). */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun partialDraws() = androidx.benchmark.macro.TraceSectionMetric("tachyon.damagePartial", mode = androidx.benchmark.macro.TraceSectionMetric.Mode.Count, label = "partialDraws")

/** Main-thread frame work (input, layout, record or software draw), average and max per frame. */
@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
fun mainFrameMetrics() = listOf(
    androidx.benchmark.macro.TraceSectionMetric("Choreographer#doFrame%", androidx.benchmark.macro.TraceSectionMetric.Mode.Average, label = "doFrameAvg"),
    androidx.benchmark.macro.TraceSectionMetric("Choreographer#doFrame%", androidx.benchmark.macro.TraceSectionMetric.Mode.Max, label = "doFrameMax"),
    // RenderThread work (zero in a software window).
    androidx.benchmark.macro.TraceSectionMetric("DrawFrame%", androidx.benchmark.macro.TraceSectionMetric.Mode.Sum, label = "renderThread"),
)

/** Bring another app to the front (Settings), via the shell so Macrobenchmark doesn't wait on our frames. */
fun MacrobenchmarkScope.openSettings() {
    device.executeShellCommand("am start -W -a android.settings.SETTINGS")
    device.wait(Until.hasObject(By.pkg(SETTINGS_PKG).depth(0)), 5_000)
}

/**
 * Keep the measured block clear of the minute tick: if the next minute boundary is less than
 * [marginMs] away, wait until just past it. A tick on Home repaints the clock (one `tachyon.frame`,
 * traced as `tachyon.drawTick`) that belongs to no interaction.
 */
fun avoidMinuteBoundary(marginMs: Long = 10_000) {
    val left = 60_000 - System.currentTimeMillis() % 60_000
    if (left < marginMs) SystemClock.sleep(left + 700)
}

/**
 * Called last in the setup of a benchmark whose measured block counts frames over a fixed window (the
 * HOME benchmarks: press + 1 s): the guard in [launcherHome] runs at the start of the setup, and a
 * long setup (auto-launch: ~9 s) can still let the measured window straddle the clock's minute redraw.
 * 5 s covers trace start + the 1 s block.
 */
fun guardMeasuredWindow() = avoidMinuteBoundary(5_000)

/** Launcher to Home (HOME press resets search/sheets in one state change). */
fun MacrobenchmarkScope.launcherHome() {
    avoidMinuteBoundary()
    device.pressHome()
    device.wait(Until.hasObject(By.pkg(PKG).depth(0)), 5_000)
    device.waitForIdle()
    // HOME while Home was already showing opens search (home.homeOpensSearch): Back returns.
    var n = 0
    while (launcherState() != "home" && n++ < 3) {
        device.pressBack()
        SystemClock.sleep(300)
        device.waitForIdle()
    }
}

/** The launcher's state from its dumpsys ("state home home" -> "home"; "" if not running). */
fun MacrobenchmarkScope.launcherState(): String {
    val out = device.executeShellCommand("dumpsys activity $PKG/.LauncherActivity")
    return out.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("state ") }?.split(' ')?.getOrNull(1) ?: ""
}

/** Swipe up on Home (bound to builtin:openSearch in the default config). */
fun MacrobenchmarkScope.swipeUpToSearch() {
    val w = device.displayWidth
    val h = device.displayHeight
    device.swipe(w / 2, (h * 0.62f).toInt(), w / 2, (h * 0.30f).toInt(), 6)
    // Keyboard auto-show: let the IME settle so the measured part is typing only.
    SystemClock.sleep(700)
    device.waitForIdle()
}

/** Horizontal swipe on Home: dx > 0 is swipe right. Starts away from the edge-exclusion zones. */
fun MacrobenchmarkScope.swipeHorizontal(right: Boolean) {
    val w = device.displayWidth
    val y = (device.displayHeight * 0.55f).toInt()
    val a = (w * 0.25f).toInt()
    val b = (w * 0.75f).toInt()
    if (right) device.swipe(a, y, b, y, 6) else device.swipe(b, y, a, y, 6)
}

/** Type [text] (lowercase letters/digits/space) one key at a time, [gapMs] apart. */
fun MacrobenchmarkScope.typeKeys(text: String, gapMs: Long = 150) {
    for (c in text) {
        val code = when (c) {
            ' ' -> KeyEvent.KEYCODE_SPACE
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (c - 'a')
            in '0'..'9' -> KeyEvent.KEYCODE_0 + (c - '0')
            else -> error("unsupported char '$c'")
        }
        device.pressKeyCode(code)
        SystemClock.sleep(gapMs)
    }
}

fun MacrobenchmarkScope.waitForPackage(pkg: String, timeoutMs: Long = 10_000): Boolean =
    device.wait(Until.hasObject(By.pkg(pkg).depth(0)), timeoutMs)

/** One element of the launcher's reported layout: kind (pin, row, bar, back, field), index, center, label. */
data class LayoutItem(val kind: String, val index: Int, val x: Int, val y: Int, val label: String)

/** Current launcher layout from its dumpsys output (empty if the activity is not running). */
fun MacrobenchmarkScope.launcherLayout(): List<LayoutItem> {
    val out = device.executeShellCommand("dumpsys activity $PKG/.LauncherActivity")
    val lines = out.lineSequence().dropWhile { !it.trim().startsWith("Tachyon layout") }.drop(1)
    return lines.mapNotNull { raw ->
        val p = raw.trim().split(' ', limit = 5)
        if (p.size < 4 || p[0] == "state") return@mapNotNull null
        val i = p[1].toIntOrNull() ?: return@mapNotNull null
        val x = p[2].toIntOrNull() ?: return@mapNotNull null
        val y = p[3].toIntOrNull() ?: return@mapNotNull null
        LayoutItem(p[0], i, x, y, p.getOrElse(4) { "" })
    }.toList()
}

/** Tap the Home pin labelled [label] (positions from [launcherLayout]). */
fun MacrobenchmarkScope.tapPin(label: String) {
    val pin = launcherLayout().firstOrNull { it.kind == "pin" && it.label == label } ?: error("no pin \"$label\" in layout")
    device.click(pin.x, pin.y)
}

/** Long-press the first Home pin: its Actions sheet (state "sheet"). */
fun MacrobenchmarkScope.openPinSheet() {
    val pin = launcherLayout().firstOrNull { it.kind == "pin" } ?: error("no pin in layout")
    device.executeShellCommand("input swipe ${pin.x} ${pin.y} ${pin.x} ${pin.y} 800")
    SystemClock.sleep(300)
    device.waitForIdle()
    check(launcherState() == "sheet") { "long press did not open a sheet (state ${launcherState()})" }
}

/** Open search and type [AUTO_QUERY]: the launcher auto-launches [AUTO_PKG] (then stops behind it). */
fun MacrobenchmarkScope.autoLaunchFromSearch() {
    swipeUpToSearch()
    typeKeys(AUTO_QUERY)
    check(waitForPackage(AUTO_PKG)) { "\"$AUTO_QUERY\" did not auto-launch $AUTO_PKG" }
    SystemClock.sleep(600) // past the 400 ms auto-launch hold
    device.waitForIdle()
}

/** Tap the search bar (Home or search layout). */
fun MacrobenchmarkScope.tapBar() {
    val bar = launcherLayout().firstOrNull { it.kind == "bar" } ?: error("no bar in layout")
    device.click(bar.x, bar.y)
}

/** Tap result row [index] (0 = best match, nearest the bar). */
fun MacrobenchmarkScope.tapRow(index: Int) {
    val row = launcherLayout().firstOrNull { it.kind == "row" && it.index == index } ?: error("no row $index in layout")
    device.click(row.x, row.y)
}
