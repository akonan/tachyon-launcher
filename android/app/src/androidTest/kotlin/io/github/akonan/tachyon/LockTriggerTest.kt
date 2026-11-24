package io.github.akonan.tachyon

import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.lock.LockSchedule
import io.github.akonan.tachyon.platform.LockScreen
import io.github.akonan.tachyon.platform.LockScreenReceiver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * WI-5 (publish after unlock, once idle on Home), WI-6 (awake cadence alarm) and WI-4 (the
 * `> Update lock screen` command row) on the real activity.
 */
@RunWith(AndroidJUnit4::class)
class LockTriggerTest : LauncherHarness() {

    private lateinit var sink: RecordingSink

    @Before
    fun lockSetUp() {
        sink = RecordingSink()
        TestHooks.lockSink = sink
        LockScreen.resetStateForTest(instr.targetContext)
    }

    @After
    fun lockTearDown() {
        TestHooks.lockSink = null
        writeConfig("{}")
        LockScreen.resetStateForTest(instr.targetContext)
    }

    private fun idle(ms: Long) { instr.waitForIdleSync(); SystemClock.sleep(ms); instr.waitForIdleSync() }

    private fun waitRequests(n: Int, timeoutMs: Long = 6_000) {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end && LockScreen.requests < n) SystemClock.sleep(20)
        assertEquals("lock requests", n, LockScreen.requests)
    }

    @Test
    fun unlockPublishesOnceAfterTheSettleDelayWithoutARepaint() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 300, "intervalMinutes": 0 } }""")
        idle(400)
        val r0 = LockScreen.requests
        val f0 = main { Perf.frames }
        main { activity.simulateUnlockForTest() }
        SystemClock.sleep(150)
        assertEquals("nothing before settleMs", r0, LockScreen.requests)
        waitRequests(r0 + 1)
        val end = SystemClock.uptimeMillis() + 5_000
        while (SystemClock.uptimeMillis() < end && (LockScreen.last?.published != true)) SystemClock.sleep(20)
        assertTrue("published: ${LockScreen.last?.message()}", LockScreen.last?.published == true)
        idle(1_200)
        assertEquals("exactly one publish", r0 + 1, LockScreen.requests)
        assertEquals("no launcher repaint", f0, main { Perf.frames })
        assertEquals(1, sink.paths.size)
        assertFalse(main { activity.lockPendingForTest })
        assertFalse("LockScreen initialised before a first frame", Perf.lockTouchedBeforeFirstDraw)
    }

    @Test
    fun pendingPublishWaitsWhileTypingAndRunsBackOnHome() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 200, "intervalMinutes": 0 }, "search": { "autoLaunch": false } }""")
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        type("se")
        val r0 = LockScreen.requests
        main { activity.simulateUnlockForTest() }
        idle(1_600)
        assertEquals("no publish while searching", r0, LockScreen.requests)
        assertTrue(main { activity.lockPendingForTest })
        main { activity.deliverIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        waitRequests(r0 + 1, 4_000)
    }

    @Test
    fun featureOffDoesNothingOnUnlock() {
        val r0 = LockScreen.requests
        main { activity.simulateUnlockForTest() }
        idle(2_000)
        assertEquals(r0, LockScreen.requests)
        assertFalse(main { activity.lockPendingForTest })
    }

    private fun shell(cmd: String): String = instr.uiAutomation.executeShellCommand(cmd).let { pfd ->
        android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText()
    }

    private fun <T> onLockThread(block: () -> T): T {
        val latch = java.util.concurrent.CountDownLatch(1)
        var r: Any? = null
        LockScreen.post { r = block(); latch.countDown() }
        assertTrue(latch.await(10, java.util.concurrent.TimeUnit.SECONDS))
        @Suppress("UNCHECKED_CAST")
        return r as T
    }

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .setComponent(android.content.ComponentName(instr.targetContext, LauncherActivity::class.java))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun leaveToSettings() {
        instr.targetContext.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("launcher stopped", 10_000) { !activity.isStartedForTest }
    }

    private fun comeBack() {
        instr.targetContext.startActivity(homeIntent())
        waitFor("launcher back", 10_000) { activity.inFrontForTest }
    }

    @Test
    fun cadenceArmsWithAFakeClockAndTheReceiverPublishes() {
        writeConfig("""{ "lockscreen": { "enabled": true, "intervalMinutes": 15, "hours": { "from": "09:00", "to": "23:00" }, "minBatteryPercent": 0 } }""")
        val lock = main { activity.engine.config.lockscreen }
        val zone = ZoneId.systemDefault()
        val tomorrow = java.time.LocalDate.now(zone).plusDays(1)
        // Fake clock: 10:07 tomorrow -> 10:15; 23:05 -> 09:00 the day after (outside the hours).
        val at1007 = ZonedDateTime.of(tomorrow, java.time.LocalTime.of(10, 7), zone)
        val due = onLockThread { LockScreen.arm(instr.targetContext, lock, at1007) }
        assertEquals(ZonedDateTime.of(tomorrow, java.time.LocalTime.of(10, 15), zone).toInstant().toEpochMilli(), due)
        assertEquals(due, LockScreen.nextDueMs)
        assertEquals(LockSchedule.nextTick(at1007, lock)!!.toEpochMilli(), due)
        val late = onLockThread { LockScreen.arm(instr.targetContext, lock, ZonedDateTime.of(tomorrow, java.time.LocalTime.of(23, 5), zone)) }
        assertEquals(ZonedDateTime.of(tomorrow.plusDays(1), java.time.LocalTime.of(9, 0), zone).toInstant().toEpochMilli(), late)
        val alarms = shell("dumpsys alarm")
        assertTrue("alarm registered", alarms.contains(LockScreenReceiver.ACTION_TICK))

        // A tick (as the alarm delivers it) requests a publish and re-arms from the real clock.
        writeConfig("""{ "lockscreen": { "enabled": true, "intervalMinutes": 15, "hours": { "from": "00:00", "to": "23:59" }, "minBatteryPercent": 0 } }""")
        val full = main { activity.engine.config.lockscreen }
        val r0 = LockScreen.requests
        val before = LockSchedule.nextTick(ZonedDateTime.now(zone), full)!!.toEpochMilli()
        instr.targetContext.sendBroadcast(Intent(instr.targetContext, LockScreenReceiver::class.java).setAction(LockScreenReceiver.ACTION_TICK))
        waitRequests(r0 + 1)
        val end0 = SystemClock.uptimeMillis() + 3_000
        while (SystemClock.uptimeMillis() < end0 && LockScreen.nextDueMs != before) SystemClock.sleep(20)
        val after = LockSchedule.nextTick(ZonedDateTime.now(zone), full)!!.toEpochMilli()
        assertTrue("re-armed at the next quarter hour", LockScreen.nextDueMs == before || LockScreen.nextDueMs == after)

        // Off: the alarm is cancelled.
        writeConfig("""{ "lockscreen": { "enabled": false } }""")
        val end2 = SystemClock.uptimeMillis() + 3_000
        while (SystemClock.uptimeMillis() < end2 && LockScreen.nextDueMs != 0L) SystemClock.sleep(20)
        assertEquals(0L, LockScreen.nextDueMs)
    }

    /** WI-5 end to end on the emulator: a real sleep, wake and keyguard dismissal (USER_PRESENT). */
    @Test
    fun realSleepWakeAndUnlockPublishesOnce() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 300, "intervalMinutes": 0 } }""")
        idle(500)
        val r0 = LockScreen.requests
        try {
            shell("input keyevent KEYCODE_SLEEP")
            SystemClock.sleep(1_500)
            assertEquals("nothing while asleep", r0, LockScreen.requests)
            shell("input keyevent KEYCODE_WAKEUP")
            SystemClock.sleep(700)
            shell("wm dismiss-keyguard")
            waitFor("launcher resumed", 10_000) { activity.inFrontForTest }
            waitRequests(r0 + 1, 10_000)
            val end = SystemClock.uptimeMillis() + 5_000
            while (SystemClock.uptimeMillis() < end && LockScreen.last?.reason != LockScreen.Reason.UNLOCK) SystemClock.sleep(20)
            assertEquals(LockScreen.Reason.UNLOCK, LockScreen.last?.reason)
            assertTrue(LockScreen.last!!.message(), LockScreen.last!!.published)
            assertTrue(LockScreen.picturesFile().isFile)
            idle(1_500)
            assertEquals("exactly one publish (USER_PRESENT and SCREEN_ON together)", r0 + 1, LockScreen.requests)
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
        }
    }

    @Test
    fun screenOnFallbackChecksTheKeyguardLaterAndPublishes() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 300, "intervalMinutes": 0 } }""")
        idle(400)
        val r0 = LockScreen.requests
        main { activity.simulateScreenOnForTest() }
        assertTrue("posted, not decided in the call", main { activity.lockPendingForTest })
        waitRequests(r0 + 1)
        idle(500)
        assertEquals(r0 + 1, LockScreen.requests)
    }

    @Test
    fun leavingWithAPendingPublishRunsItThreeSecondsLater() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 2000, "intervalMinutes": 0 } }""")
        idle(400)
        val r0 = LockScreen.requests
        main { activity.simulateUnlockForTest() }
        leaveToSettings()
        SystemClock.sleep(1_500)
        assertEquals("not at once", r0, LockScreen.requests)
        waitRequests(r0 + 1, 6_000)
        comeBack()
    }

    @Test
    fun aQuickReturnCancelsTheStoppedPublishWhileTyping() {
        writeConfig("""{ "lockscreen": { "enabled": true, "settleMs": 300, "intervalMinutes": 0 }, "search": { "autoLaunch": false } }""")
        idle(400)
        val r0 = LockScreen.requests
        main { activity.simulateUnlockForTest() }
        leaveToSettings()
        comeBack()
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        // Keep typing past the 3 s mark of the stopped-path runnable.
        repeat(9) { type("s"); SystemClock.sleep(500) }
        assertEquals("no publish while typing after a quick return", r0, LockScreen.requests)
        assertTrue(main { activity.lockPendingForTest })
        main { activity.deliverIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        waitRequests(r0 + 1, 4_000)
    }

    @Test
    fun updateLockScreenCommandRowPublishesAndReports() {
        main { activity.uiBuiltin(BuiltinCommand.OPEN_SEARCH, null, null) }
        type(">update lock")
        idle(200)
        assertEquals("Update lock screen", selectedTitle())
        val r0 = LockScreen.requests
        keyToActivity(android.view.KeyEvent.KEYCODE_ENTER)
        waitRequests(r0 + 1)
        val end = SystemClock.uptimeMillis() + 6_000
        while (SystemClock.uptimeMillis() < end && main { view.status }?.startsWith("Lock screen 824x1648") != true) SystemClock.sleep(20)
        val status = main { view.status } ?: ""
        assertTrue(status, status.startsWith("Lock screen 824x1648") && status.contains(" ms"))
        assertTrue(LockScreen.picturesFile().isFile)
        // Manual publish points the sleep screen even with the feature off.
        assertEquals(listOf(LockScreen.picturesFile().path), sink.paths.toList())
        // Restore is listed too.
        main { activity.handleBack() }
        type(">restore boox")
        idle(200)
        assertEquals("Restore Boox screensaver", selectedTitle())
    }
}
