package io.github.akonan.tachyon

import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.ui.LauncherView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The owner-approved e-ink interaction changes (docs/speed-research-review-fable.md): HOME on
 * Home opens search, auto-launch on a unique app, fallback rows, frozen argument mode with a
 * wrapping bar, learned top results, the launch tap guard, region damage, repaint coalescing,
 * no Onyx probing at startup, and the config.json startup snapshot.
 */
@RunWith(AndroidJUnit4::class)
class EinkInteractionTest : LauncherHarness() {

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    /** Let the frame for the last change be drawn (vsync after the main thread went idle). */
    private fun settle(ms: Long = 120) {
        instr.waitForIdleSync()
        SystemClock.sleep(ms)
        instr.waitForIdleSync()
    }

    private fun tap(x: Float, y: Float) = main {
        val t = SystemClock.uptimeMillis()
        view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        view.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0))
    }

    private fun layout(kind: String): List<List<String>> =
        main { ArrayList<String>().also { view.describeLayout(it) } }.map { it.split(' ', limit = 5) }.filter { it[0] == kind }

    @Test
    fun homeOnHomeOpensSearchAndHomeAgainCloses() {
        assertTrue("launcher in front", main { activity.inFrontForTest })
        // Pristine Home first (the setup's reload left a status line; HOME clears that first).
        main { activity.uiBuiltin(BuiltinCommand.GO_HOME, null, null) }
        main { activity.deliverIntent(homeIntent()) }
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        assertEquals("", main { view.editable.toString() })
        assertTrue("keyboard requested", main { activity.imeWanted })
        main { activity.deliverIntent(homeIntent()) }
        assertEquals(LauncherActivity.State.HOME, main { activity.state })
        assertFalse(main { activity.imeWanted })
        // Off in config: HOME on Home stays Home.
        writeConfig("""{ "home": { "homeOpensSearch": false } }""")
        main { activity.deliverIntent(homeIntent()) }
        assertEquals(LauncherActivity.State.HOME, main { activity.state })
    }

    @Test
    fun homeUnderAnOverlayOrBroughtToFrontOnlyShowsHome() {
        main { activity.uiBuiltin(BuiltinCommand.GO_HOME, null, null) }
        // The notification shade (or the Boox control centre, a dialog or translucent activity)
        // holds the focus over Home: HOME only dismisses it, it must not open search.
        shell("cmd statusbar expand-notifications")
        try {
            waitFor("shade takes focus") { !activity.hasWindowFocus() }
            assertTrue(main { activity.inFrontForTest }) // still resumed: only the focus tells
            main { activity.deliverIntent(homeIntent()) }
            assertEquals(LauncherActivity.State.HOME, main { activity.state })
            assertFalse(main { activity.imeWanted })
        } finally {
            shell("cmd statusbar collapse")
        }
        waitFor("focus back") { activity.hasWindowFocus() }
        // Brought to front from another task: Home, not search.
        main { activity.deliverIntent(homeIntent().addFlags(Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT)) }
        assertEquals(LauncherActivity.State.HOME, main { activity.state })
        // Focused again: the toggle still works.
        main { activity.deliverIntent(homeIntent()) }
        assertEquals(LauncherActivity.State.SEARCH, main { activity.state })
        main { activity.deliverIntent(homeIntent()) }
        assertEquals(LauncherActivity.State.HOME, main { activity.state })
    }

    private fun shell(cmd: String) {
        instr.uiAutomation.executeShellCommand(cmd).close()
        SystemClock.sleep(300)
    }

    @Test
    fun uniqueAppMatchLaunchesWhileTyping() {
        withApps(AppEntry("org.example.zyxwv", "org.example.zyxwv.Main", "Zyxwv Reader"))
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        recorder.calls.clear()
        type("z")
        assertTrue("one letter never launches", recorder.calls.none { it.startsWith("launchApp") })
        type("y")
        type("x")
        assertEquals(listOf("launchApp:org.example.zyxwv"), recorder.calls.filter { it.startsWith("launchApp") })
        // Keys typed right after the launch (before focus leaves) neither search nor repaint...
        val draws = Perf.viewDraws
        // Two letters, so the query is not one typo away from "zyxwv": a near miss would be
        // offered in place of the fallback rows.
        type("q")
        type("j")
        settle(60)
        assertEquals(listOf("Zyxwv Reader"), rows())
        assertEquals(draws, Perf.viewDraws)
        // ...until the launcher turns out to be still in front (here the launch was intercepted).
        settle(600)
        assertTrue(rows().toString(), rows().first().startsWith("Ask agent: zyxqj"))
        // Not again while deleting back to a unique match.
        recorder.calls.clear()
        main { view.onKeyDown(KeyEvent.KEYCODE_DEL, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)) }
        assertTrue(recorder.calls.none { it.startsWith("launchApp") })
        // Configurable (and once per search: deleting and retyping does not launch again).
        writeConfig("""{ "search": { "autoLaunch": false } }""")
        withApps(AppEntry("org.example.zyxwv", "org.example.zyxwv.Main", "Zyxwv Reader"))
        main { activity.handleBack() }
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        recorder.calls.clear()
        type("z"); type("y"); type("x")
        assertTrue(recorder.calls.none { it.startsWith("launchApp") })
        assertEquals("Zyxwv Reader", selectedTitle())
    }

    @Test
    fun fallbackRowsWhenNothingMatches() {
        type("qqzzxx buy milk")
        assertEquals(listOf("Ask agent: qqzzxx buy milk", "Web search: qqzzxx buy milk"), rows())
        assertEquals(0, main { view.selected })
        assertEquals("NO MATCHES · ENTER RUNS THE FIRST FALLBACK", main { view.header })
        recorder.calls.clear()
        main { activity.onRowTap(1) }
        assertEquals(listOf("uri:https://www.google.com/search?q=qqzzxx%20buy%20milk"), recorder.calls.filter { it.startsWith("uri:") })
        // Opening a URL brings another activity to the front: the launch tap guard is armed.
        assertTrue("tap guard armed", main { view.tapGuardUntil > SystemClock.uptimeMillis() })
    }

    @Test
    fun argumentModeFreezesTheListAndWrapsTheBar() {
        writeConfig("""{ "eink": { "damage": "regions" } }""")
        type("agent")
        type(" ")
        settleKeyboard() // the keyboard's arrival moves the bar: let it land before measuring
        val before = rows()
        assertTrue(before[0], before[0].startsWith("Ask agent"))
        val listTop = main { view.listAreaTop }
        val partial0 = Perf.partialDraws
        for (c in "fix it") {
            type(c.toString())
            settle(60)
            val r = rows()
            assertEquals(before.drop(1), r.drop(1)) // the list itself never changes
            assertTrue(r[0], r[0].endsWith(main { view.editable.toString().removePrefix("agent ").trim() }))
            // Damage: the bar, the preview row and the hint, never the header.
            assertTrue("damage ${Perf.lastDamage} below the header ($listTop)", Perf.lastDamage.top >= listTop - 4)
        }
        assertTrue("partial frames in argument mode", Perf.partialDraws > partial0)
        // A long dictated prompt wraps: the bar grows upward instead of scrolling sideways.
        val top1 = main { view.barTop }
        type(" and then summarize every unread message in my inbox, file the receipts and draft replies")
        settle()
        assertTrue("bar lines ${main { view.barLineCount }}", main { view.barLineCount } > 1)
        assertTrue(main { view.barTop } < top1)
        assertTrue(rows().drop(1) == before.drop(1))
    }

    @Test
    fun learnedPickBecomesTheTopResult() {
        type("s")
        val second = rows()[1]
        main { activity.onRowTap(1) }
        main { activity.handleBack() }
        main { activity.handleBack() }
        type("s")
        assertEquals(second, selectedTitle())
        assertEquals(0, main { view.selected })
    }

    @Test
    fun tapsAreSwallowedRightAfterALaunch() {
        withApps(AppEntry("com.google.android.youtube", "com.google.android.youtube.HomeActivity", "YouTube"))
        val pin = layout("pin").first { it[4] == "YouTube" }
        val x = pin[2].toFloat(); val y = pin[3].toFloat()
        val loc = main { IntArray(2).also { view.getLocationOnScreen(it) } }
        recorder.calls.clear()
        tap(x - loc[0], y - loc[1])
        tap(x - loc[0], y - loc[1]) // double tap on a slow panel: swallowed
        assertEquals(1, recorder.calls.count { it.startsWith("launchApp") })
        SystemClock.sleep(600)
        tap(x - loc[0], y - loc[1])
        assertEquals(2, recorder.calls.count { it.startsWith("launchApp") })
        // Off (after the guard of the last launch has expired).
        SystemClock.sleep(600)
        writeConfig("""{ "eink": { "launchTapGuardMs": 0 } }""")
        withApps(AppEntry("com.google.android.youtube", "com.google.android.youtube.HomeActivity", "YouTube"))
        recorder.calls.clear()
        tap(x - loc[0], y - loc[1])
        tap(x - loc[0], y - loc[1])
        assertEquals(2, recorder.calls.count { it.startsWith("launchApp") })
    }

    @Test
    fun selectionMoveDamagesOnlyTwoRows() {
        writeConfig("""{ "eink": { "damage": "regions" } }""")
        type("s")
        settle()
        val h = main { view.height }
        val draws = Perf.viewDraws
        key(KeyEvent.KEYCODE_VOLUME_UP)
        settle()
        assertEquals("one draw", draws + 1, Perf.viewDraws)
        val d = Perf.lastDamage
        val rowH = main { view.ui!!.selRow }
        assertTrue("damage $d is about two rows (${rowH}px each)", d.height() <= rowH * 2 + 8 && d.height() < h / 4)
        // eink.damage "full": the whole view again.
        writeConfig("""{ "eink": { "damage": "full" } }""")
        main { activity.handleBack() }
        type("s")
        settle()
        key(KeyEvent.KEYCODE_VOLUME_UP)
        settle()
        assertEquals(h, Perf.lastDamage.height())
    }

    @Test
    fun coalescingDrawsABurstOnce() {
        writeConfig("""{ "eink": { "coalesceMs": 400 } }""")
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        settle(500)
        val frames = Perf.viewDraws
        for (c in "settin") { type(c.toString()); SystemClock.sleep(30) }
        settle(700)
        val drawn = Perf.viewDraws - frames
        assertTrue("burst of 6 keys drew $drawn times", drawn in 1..3)
        assertEquals("settin", main { view.drawnQueryText })
        // Search still ran per keystroke: Enter acts on the full query at once.
        assertEquals("Settings", selectedTitle())
    }

    @Test
    fun onyxIsNeverProbedAtStartup() {
        assertEquals(0, Epd.attempts)
    }

    @Test
    fun configSnapshotPicksUpOutOfBandEditsAfterTheFirstFrame() {
        // Written without a reload (adb push while the launcher runs): the next start uses the
        // snapshot for its first frame, then notices the new file and applies it.
        configFile!!.writeText("""{ "home": { "hint": "pushed by adb" } }""")
        scenario.recreate()
        scenario.onActivity { activity = it }
        waitFor("snapshot refreshed after first frame", 5000) { activity.engine.config.home.hint == "pushed by adb" }
        val snap = File(instr.targetContext.filesDir, "config-override.snapshot").readText()
        assertTrue(snap.contains("pushed by adb"))
        assertEquals(LauncherView.Mode.HOME, main { view.mode })
    }
}
