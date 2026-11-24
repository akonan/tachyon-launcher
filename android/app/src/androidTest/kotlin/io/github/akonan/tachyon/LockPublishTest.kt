package io.github.akonan.tachyon

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.LockscreenConfig
import io.github.akonan.tachyon.platform.LockScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Records where the sleep screen would have been pointed (the Onyx broadcast's `file` extra). */
class RecordingSink : LockScreen.Sink {
    override val name = "recorder"
    val paths = java.util.Collections.synchronizedList(ArrayList<String>())
    override fun point(context: Context, path: String): Boolean { paths += path; return true }
}

/**
 * WI-3: the publisher writes Pictures/tachyon-lockscreen.png atomically, skips unchanged content,
 * points the sink only when needed, and falls back to MediaStore when the direct write fails.
 */
@RunWith(AndroidJUnit4::class)
class LockPublishTest {

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    // The example config from the test APK (fixtures/): it has a countdown date and stats.
    private val dash = ConfigLoader.load(InstrumentationRegistry.getInstrumentation().context.assets.open("default-config.json").use { String(it.readBytes()) }, null).config.dashboard
    private val on = LockscreenConfig(enabled = true)
    private lateinit var sink: RecordingSink

    @Before
    fun setUp() {
        sink = RecordingSink()
        TestHooks.lockSink = sink
        TestHooks.lockForceFallback = false
        LockScreen.resetStateForTest(ctx)
    }

    @After
    fun tearDown() {
        TestHooks.lockSink = null
        TestHooks.lockForceFallback = false
        LockScreen.resetStateForTest(ctx)
    }

    private fun publish(lock: LockscreenConfig, reason: LockScreen.Reason, force: Boolean): LockScreen.Result {
        val latch = CountDownLatch(1)
        var result: LockScreen.Result? = null
        var started = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            started = LockScreen.request(ctx, dash, lock, reason, force) { result = it; latch.countDown() }
        }
        assertTrue("request accepted", started)
        assertTrue("publish finished", latch.await(20, TimeUnit.SECONDS))
        return result!!
    }

    @Test
    fun writesDecodablePanelSizedPngAtomicallyAndPointsOnce() {
        val r = publish(on, LockScreen.Reason.MANUAL, force = true)
        assertNull(r.error, r.error)
        assertTrue(r.published)
        val f = LockScreen.picturesFile()
        assertEquals(f.path, r.path)
        assertTrue(f.isFile)
        assertFalse("no temp file left", File(f.parentFile, LockScreen.NEXT_NAME).exists())
        assertTrue(f.length() in 1 until LockScreen.MAX_BYTES)
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        assertEquals(824, o.outWidth)
        assertEquals(1648, o.outHeight)
        assertEquals(listOf(f.path), sink.paths.toList())
        assertTrue("render ${r.renderMs} ms, encode ${r.encodeMs} ms", r.renderMs < 2_000 && r.encodeMs < 5_000)

        // Same content, not forced: no render, no write, no second broadcast.
        val renders = LockScreen.renders
        val mtime = f.lastModified()
        val again = publish(on, LockScreen.Reason.ADB, force = false)
        assertEquals("unchanged", again.skipped)
        assertEquals(renders, LockScreen.renders)
        assertEquals(mtime, f.lastModified())
        assertEquals(1, sink.paths.size)

        // Changed content (another art) renders and writes again, without re-pointing the same path today.
        val changed = publish(on.copy(art = "dots"), LockScreen.Reason.ADB, force = false)
        assertTrue(changed.published)
        assertEquals(renders + 1, LockScreen.renders)
        assertEquals(1, sink.paths.size)
    }

    @Test
    fun featureOffNeverPointsAutomatically() {
        val r = publish(LockscreenConfig(enabled = false), LockScreen.Reason.ADB, force = false)
        assertTrue(r.published)
        assertTrue(sink.paths.isEmpty())
    }

    @Test
    fun scheduledPublishSkipsOutsideHoursAndWhenOff() {
        val now = LocalTime.now()
        // A one-minute window two hours away: never "now".
        val m = ((now.hour + 2) % 24) * 60
        val away = on.copy(hoursFrom = m, hoursTo = m)
        assertEquals("outside hours", publish(away, LockScreen.Reason.TICK, force = false).skipped)
        LockScreen.resetStateForTest(ctx)
        assertEquals("cadence off", publish(on.copy(intervalMinutes = 0), LockScreen.Reason.TICK, force = false).skipped)
        LockScreen.resetStateForTest(ctx)
        val full = on.copy(hoursFrom = 0, hoursTo = 24 * 60 - 1, minBatteryPercent = 0)
        assertNull(publish(full, LockScreen.Reason.TICK, force = false).skipped)
    }

    @Test
    fun automaticRequestsKeepAThirtySecondGap() {
        val first = publish(on, LockScreen.Reason.UNLOCK, force = false)
        assertNull(first.error)
        var second = true
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            second = LockScreen.request(ctx, dash, on, LockScreen.Reason.UNLOCK)
        }
        assertFalse("second automatic request within 30 s is dropped", second)
    }

    @Test
    fun aScheduleSkipDoesNotSwallowTheNextUnlock() {
        // The 23:00 alarm delivered on wake at 07:30 is declined (outside hours); the unlock
        // 1.5 s later must still publish.
        val m = ((LocalTime.now().hour + 2) % 24) * 60
        val away = on.copy(hoursFrom = m, hoursTo = m)
        assertEquals("outside hours", publish(away, LockScreen.Reason.TICK, force = false).skipped)
        assertEquals(0L, LockScreen.gapRemainingMs())
        val unlock = publish(away, LockScreen.Reason.UNLOCK, force = false)
        assertTrue(unlock.message(), unlock.published)
        assertEquals("UNLOCK", LockScreen.storedForTest(ctx).second)
        // A request that really ran does take the gap.
        assertTrue(LockScreen.gapRemainingMs() > 0)
    }

    @Test
    fun restoreHoldsUntilAManualPublish() {
        val boox = File(ctx.cacheDir, "standby-test.png").apply { writeBytes(byteArrayOf(1)) }
        TestHooks.lockBooxDefault = boox.path
        try {
            publish(on, LockScreen.Reason.UNLOCK, force = false)
            assertEquals(1, sink.paths.size)
            val latch = CountDownLatch(1)
            var msg = ""
            LockScreen.post { msg = LockScreen.restore(ctx); latch.countDown() }
            assertTrue(latch.await(10, TimeUnit.SECONDS))
            assertTrue(msg, msg.startsWith("Boox screensaver restored"))
            assertEquals(listOf(LockScreen.picturesFile().path, boox.path), sink.paths.toList())
            assertTrue(LockScreen.storedForTest(ctx).first)

            // Automatic requests, changed or unchanged content: the file stays current, no re-point.
            val full = on.copy(art = "dots", hoursFrom = 0, hoursTo = 24 * 60 - 1, minBatteryPercent = 0)
            LockScreen.resetGapForTest()
            assertTrue(publish(full, LockScreen.Reason.TICK, force = false).published)
            LockScreen.resetGapForTest()
            assertEquals("unchanged", publish(full, LockScreen.Reason.CATCH_UP, force = false).skipped)
            LockScreen.resetGapForTest()
            assertTrue(publish(on, LockScreen.Reason.UNLOCK, force = false).published)
            assertEquals(2, sink.paths.size)

            // `> Update lock screen` takes the sleep screen back.
            publish(on, LockScreen.Reason.MANUAL, force = true)
            assertEquals(3, sink.paths.size)
            assertFalse(LockScreen.storedForTest(ctx).first)
        } finally {
            TestHooks.lockBooxDefault = null
            boox.delete()
        }
    }

    @Test
    fun aSupersededQueuedForcedRequestIsFinished() {
        val gate = CountDownLatch(1)
        LockScreen.post { gate.await(10, TimeUnit.SECONDS) } // hold the lock thread
        val results = java.util.Collections.synchronizedMap(HashMap<String, LockScreen.Result>())
        val done = CountDownLatch(3)
        val started = BooleanArray(3)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for ((i, name) in listOf("a", "b", "c").withIndex()) {
                started[i] = LockScreen.request(ctx, dash, on, LockScreen.Reason.ADB, force = true) { results[name] = it; done.countDown() }
            }
        }
        gate.countDown()
        assertTrue("every onDone ran", done.await(30, TimeUnit.SECONDS))
        assertTrue(started[0]); assertFalse(started[1]); assertFalse(started[2])
        assertEquals("superseded", results["b"]?.skipped)
        assertTrue(results["a"]!!.published)
        assertTrue(results["c"]!!.published)
    }

    @Test
    fun mainThreadPartOnlyPosts() {
        publish(on, LockScreen.Reason.MANUAL, force = true) // warm the thread and classes
        val times = LongArray(5)
        for (i in times.indices) {
            val latch = CountDownLatch(1)
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val t0 = SystemClock.elapsedRealtimeNanos()
                LockScreen.request(ctx, dash, on, LockScreen.Reason.ADB, force = false) { latch.countDown() }
                times[i] = SystemClock.elapsedRealtimeNanos() - t0
            }
            latch.await(20, TimeUnit.SECONDS)
        }
        times.sort()
        // Budget 0.3 ms (LockScreenBenchmark); the test thread adds runOnMainSync noise.
        assertTrue("median main-thread request ${times[2] / 1000} µs", times[2] < 500_000)
    }

    @Test
    fun fallsBackToMediaStoreWhenTheDirectWriteFails() {
        TestHooks.lockForceFallback = true
        val r = publish(on, LockScreen.Reason.MANUAL, force = true)
        assertNull(r.error, r.error)
        assertNotNull(r.path)
        val path = r.path!!
        assertTrue(path, File(path).name.startsWith("tachyon-lockscreen-"))
        assertTrue(File(path).isFile)
        assertEquals(listOf(path), sink.paths.toList())
        // A second fallback replaces the first file (only one stays) and points at the new path.
        val r2 = publish(on.copy(art = "dots"), LockScreen.Reason.MANUAL, force = true)
        assertTrue(r2.path != path)
        assertFalse(File(path).exists())
        File(r2.path!!).delete()
    }
}
