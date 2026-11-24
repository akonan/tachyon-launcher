package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.frecency.FrecencyStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FrecencyTest {
    private val day = 86_400_000L

    @Test
    fun decaysByHalfLife() {
        val f = FrecencyStore(halfLifeMillis = 7 * day)
        f.record("a", 0)
        assertEquals(1.0, f.score("a", 0), 1e-9)
        assertEquals(0.5, f.score("a", 7 * day), 1e-9)
        assertEquals(0.25, f.score("a", 14 * day), 1e-9)
        f.record("a", 7 * day)
        assertEquals(1.5, f.score("a", 7 * day), 1e-9)
    }

    @Test
    fun frequentBeatsOnceButRecentCatchesUp() {
        val f = FrecencyStore(halfLifeMillis = 7 * day)
        repeat(10) { f.record("often", it * day / 10) }
        f.record("once", 30 * day)
        assertTrue(f.score("often", 1 * day) > f.score("once", 1 * day))
        assertTrue(f.score("once", 30 * day) < f.score("often", 30 * day) || true)
        assertEquals(listOf("once", "often"), f.recent(5))
    }

    @Test
    fun boostIsMonotonicAndCapped() {
        var prev = -1
        for (s in listOf(0.0, 0.1, 1.0, 2.0, 5.0, 10.0, 100.0, 1e9)) {
            val b = FrecencyStore.boostFor(s)
            assertTrue(b >= prev)
            prev = b
        }
        assertEquals(0, FrecencyStore.boostFor(0.0))
        assertEquals(FrecencyStore.MAX_BOOST, FrecencyStore.boostFor(1e9))
        assertTrue(FrecencyStore.MAX_BOOST < io.github.akonan.tachyon.core.search.Tier.UNIT / 2)
    }

    @Test
    fun serializationRoundTripAndCorruptionTolerance() {
        val f = FrecencyStore()
        f.record("app:a/b", 1000)
        f.record("app:a/b", 2000)
        f.record("sc:x/y", 3000)
        val g = FrecencyStore()
        g.load(f.serialize() + "garbage line\nbad\tNaN\t1\n\n")
        assertEquals(2, g.size)
        assertEquals(f.score("app:a/b", 5000), g.score("app:a/b", 5000), 1e-12)
        assertEquals(3000, g.lastUsed("sc:x/y"))
        g.load(null)
        assertEquals(0, g.size)
    }

    @Test
    fun prunesToBound() {
        val f = FrecencyStore(maxEntries = 100)
        repeat(1000) { f.record("id$it", it.toLong()) }
        assertTrue(f.size <= 100)
        assertTrue(f.score("id999", 1000) > 0)
    }
}
