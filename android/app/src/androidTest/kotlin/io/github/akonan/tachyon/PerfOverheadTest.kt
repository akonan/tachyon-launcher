package io.github.akonan.tachyon

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The always-on recorder behind `> perf` must stay cheap: one keystroke mark + draw record
 * (two clock reads, one ring-buffer store) under 1 µs on average, even in the debug build.
 */
@RunWith(AndroidJUnit4::class)
class PerfOverheadTest {

    @Test
    fun markAndRecordCostsUnderOneMicrosecond() {
        val n = 200_000
        // Warm up (JIT).
        repeat(20_000) { Perf.markInput(); Perf.markDrawn() }
        val t0 = System.nanoTime()
        for (i in 0 until n) {
            Perf.markInput()
            Perf.markDrawn()
        }
        val perPair = (System.nanoTime() - t0) / n
        assertTrue("mark+record took $perPair ns per keystroke", perPair < 1_000)
    }

    @Test
    fun ringBufferKeepsNewestSamplesFirst() {
        val before = Perf.sampleCount(Perf.QUERY)
        for (i in 1..40) Perf.recordQuery(i * 1_000L)
        val s = Perf.samples(Perf.QUERY, 3)
        assertEquals(before + 40, Perf.sampleCount(Perf.QUERY))
        assertEquals(listOf(40_000L, 39_000L, 38_000L), s.toList())
        assertTrue(Perf.summary().any { it.startsWith("Query") })
    }

    @Test
    fun drainReturnsEachSampleOnce() {
        val at = LongArray(Perf.MAX_EVENTS); val dur = LongArray(Perf.MAX_EVENTS); val kind = IntArray(Perf.MAX_EVENTS)
        Perf.drainEvents(at, dur, kind)
        Perf.recordQuery(7_000L)
        Perf.recordQuery(8_000L)
        assertEquals(2, Perf.drainEvents(at, dur, kind))
        assertEquals(listOf(7_000L, 8_000L), dur.take(2))
        assertEquals(listOf(Perf.QUERY, Perf.QUERY), kind.take(2))
        assertEquals(0, Perf.drainEvents(at, dur, kind))
    }

    @Test
    fun flushAppendsRowsToTheDailyCsv() {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        Perf.recordQuery(1_234_567L)
        val done = java.util.concurrent.CountDownLatch(1)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            io.github.akonan.tachyon.platform.PerfLog.flushNow(ctx) { done.countDown() }
        }
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
        val out = java.io.StringWriter()
        io.github.akonan.tachyon.platform.PerfLog.dumpTo(ctx, java.io.PrintWriter(out))
        val lines = out.toString().lines()
        assertEquals(io.github.akonan.tachyon.platform.PerfLog.HEADER, lines[0])
        assertTrue(out.toString(), lines.any { it.contains(",query,1.23,") })
    }
}
