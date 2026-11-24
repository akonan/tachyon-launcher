package io.github.akonan.tachyon

import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.akonan.tachyon.core.action.BuiltinCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * Frames per interaction: on e-ink every frame is a panel update, so the count matters more
 * than how long a frame takes. Each interaction is repeated and, for both `eink.damage` modes,
 * the launcher-window frames ([Perf.frames]: traversals of the launcher window in which a
 * launcher view drew, so layout- or insets-only traversals with nothing to draw do not count)
 * and the launcher view's damage (the clip of each draw, the software window's dirty rectangle)
 * are counted. Frames of other windows (the IME, the system starting window) are not counted:
 * opening search also costs the keyboard's own panel update. Budgets hold for EVERY repetition
 * (the maximum), since one extra frame in any repetition is a visible extra panel update:
 *
 * | interaction | frames |
 * | --- | --- |
 * | open search (keyboard shown) | <= 2 |
 * | keystroke | 1 |
 * | keystroke in argument mode | 1 |
 * | volume-key selection move | 1 |
 * | HOME from search | 1 |
 * | launch (Enter on a result; must launch exactly once) | 0 |
 * | lock-screen publish after an unlock, on Home (render + encode + write) | 0 |
 *
 * The lock-screen dashboard is on (`lockscreen.enabled`) for every interaction.
 *
 * Auto-launch is off here: "se"/"sett" could otherwise launch mid-word and skew the keystroke
 * and launch samples. Results go to `<external files>/frames-per-interaction.tsv`;
 * scripts/perf.sh pulls it into the report ("Frames per interaction") and checks
 * perf/budgets.json `frames.*`.
 */
@RunWith(AndroidJUnit4::class)
class FramesPerInteractionTest : LauncherHarness() {

    private class Sample(val frames: Int, val draws: Int, val damagePx: Long, val fullPx: Long, val causes: List<String>)

    private fun settle(ms: Long) {
        instr.waitForIdleSync()
        SystemClock.sleep(ms)
        instr.waitForIdleSync()
    }

    private fun measure(settleMs: Long = 150, block: () -> Unit): Sample {
        settle(150)
        // The clock's minute repaint (one frame, no cause recorded) belongs to no interaction:
        // keep every measured window (at most ~1.5 s) clear of it, as the benchmarks do.
        val left = 60_000 - System.currentTimeMillis() % 60_000
        if (left < 2_500) SystemClock.sleep(left + 500)
        main { TestHooks.drawCauses.clear(); TestHooks.recordDrawCauses = true }
        val f0 = Perf.frames; val d0 = Perf.viewDraws; val p0 = Perf.damagePx; val q0 = Perf.damageFullPx
        block()
        settle(settleMs)
        val causes = main { TestHooks.recordDrawCauses = false; TestHooks.drawCauses.toList() }
        return Sample(Perf.frames - f0, Perf.viewDraws - d0, Perf.damagePx - p0, Perf.damageFullPx - q0, causes)
    }

    private val rowsOut = ArrayList<String>()

    private fun record(interaction: String, mode: String, samples: List<Sample>, budget: Int) {
        val frames = samples.map { it.frames }.sorted()
        val median = frames[frames.size / 2]
        val max = frames.last()
        val dmg = samples.sumOf { it.damagePx }
        val full = samples.sumOf { it.fullPx }
        val pct = if (full > 0) dmg * 100.0 / full else 0.0
        rowsOut += String.format(Locale.ROOT, "%s\t%s\t%d\t%d\t%d\t%.1f", interaction, mode, samples.size, median, max, pct)
        val over = samples.filter { it.frames > budget }.joinToString(" | ") { "${it.frames} frames, ${it.draws} draws: ${it.causes}" }
        assertTrue("$interaction ($mode): max $max frames > budget $budget (all: $frames; over budget: $over)", max <= budget)
    }

    private fun home() = main { activity.deliverIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }

    private fun runAll(mode: String, reps: Int) {
        writeConfig("""{ "eink": { "damage": "$mode" }, "search": { "autoLaunch": false },
            "lockscreen": { "enabled": true, "settleMs": 100, "intervalMinutes": 0 } }""")
        main { activity.handleBack(); activity.handleBack() }
        settle(300)

        record("openSearch", mode, List(reps) {
            val s = measure(900) { main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) } }
            main { activity.handleBack() }
            s
        }, 2)

        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        settleKeyboard()
        record("keystroke", mode, "settings".map { c -> measure { type(c.toString()) } }.take(reps.coerceAtLeast(4)), 1)

        record("volumeSelect", mode, List(reps) { i ->
            measure { key(if (i % 2 == 0) KeyEvent.KEYCODE_VOLUME_UP else KeyEvent.KEYCODE_VOLUME_DOWN) }
        }, 1)

        main { activity.handleBack() }
        type("agent ")
        settleKeyboard()
        record("argumentKeystroke", mode, "summarize".map { c -> measure { type(c.toString()) } }.take(reps.coerceAtLeast(4)), 1)

        record("homeFromSearch", mode, List(reps) {
            type("chr")
            settle(200)
            measure { home() }
        }, 1)

        record("lockPublish", mode, List(reps) {
            main { activity.handleBack(); activity.handleBack() }
            settle(300)
            io.github.akonan.tachyon.platform.LockScreen.resetStateForTest(instr.targetContext) // renders every rep
            val before = io.github.akonan.tachyon.platform.LockScreen.last
            val s = measure(300) {
                main { activity.simulateUnlockForTest() }
                val end = SystemClock.uptimeMillis() + 10_000
                while (SystemClock.uptimeMillis() < end && io.github.akonan.tachyon.platform.LockScreen.last === before) SystemClock.sleep(20)
            }
            assertTrue("published", io.github.akonan.tachyon.platform.LockScreen.last?.published == true)
            s
        }, 0)

        record("launch", mode, List(reps) {
            type("sett")
            settle(200)
            main { recorder.calls.clear() }
            val s = measure(400) { keyToActivity(KeyEvent.KEYCODE_ENTER) }
            val calls = main { recorder.calls.toList() }
            assertEquals("Enter launched exactly once ($mode)", 1, calls.count { it.startsWith("launchApp:") || it.startsWith("intent:") || it.startsWith("uri:") || it.startsWith("shortcut:") })
            main { activity.handleBack() }
            s
        }, 0)
    }

    @Test
    fun framesPerInteractionWithinBudget() {
        TestHooks.lockSink = RecordingSink()
        val reps = 7
        runAll("regions", reps)
        runAll("full", reps)
        val out = File(instr.targetContext.getExternalFilesDir(null), "frames-per-interaction.tsv")
        TestHooks.lockSink = null
        out.writeText("interaction\tdamage\tn\tframesMedian\tframesMax\tdamagePct\n" + rowsOut.joinToString("\n") + "\n")
    }
}
