package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.config.LockscreenConfig
import io.github.akonan.tachyon.core.lock.LockSchedule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class LockScheduleTest {

    private val hel = ZoneId.of("Europe/Helsinki")
    private val on = LockscreenConfig(enabled = true)

    private fun at(s: String, zone: ZoneId = hel): ZonedDateTime = ZonedDateTime.of(java.time.LocalDateTime.parse(s), zone)
    private fun local(i: Instant?, zone: ZoneId = hel): String? = i?.atZone(zone)?.toLocalDateTime()?.toString()

    @Test
    fun alignsToWallClockQuarterHours() {
        assertEquals("2026-11-15T10:15", local(LockSchedule.nextTick(at("2026-11-15T10:07:30"), on)))
        assertEquals("2026-11-15T10:15", local(LockSchedule.nextTick(at("2026-11-15T10:00:00.001"), on)))
        // Strictly after now: exactly on a tick gives the next one.
        assertEquals("2026-11-15T10:30", local(LockSchedule.nextTick(at("2026-11-15T10:15:00"), on)))
        assertEquals("2026-11-15T10:10", local(LockSchedule.nextTick(at("2026-11-15T10:07:30"), on.copy(intervalMinutes = 10))))
        // An interval that does not divide the hour still counts from midnight: 09:00 is 540 = 7 * 77 + 1 -> 09:06.
        assertEquals("2026-11-15T09:06", local(LockSchedule.nextTick(at("2026-11-15T08:00"), on.copy(intervalMinutes = 7))))
    }

    @Test
    fun windowEndsAreInclusive() {
        assertEquals("2026-11-15T09:00", local(LockSchedule.nextTick(at("2026-11-15T03:00"), on)))
        assertEquals("2026-11-15T09:00", local(LockSchedule.nextTick(at("2026-11-15T08:59:59"), on)))
        assertEquals("2026-11-15T23:00", local(LockSchedule.nextTick(at("2026-11-15T22:50"), on)))
        assertEquals("2026-11-16T09:00", local(LockSchedule.nextTick(at("2026-11-15T23:00"), on)))
        assertTrue(LockSchedule.inWindow(at("2026-11-15T09:00"), on))
        assertTrue(LockSchedule.inWindow(at("2026-11-15T23:00"), on))
        assertFalse(LockSchedule.inWindow(at("2026-11-15T23:01"), on))
        assertFalse(LockSchedule.inWindow(at("2026-11-15T08:59"), on))
    }

    @Test
    fun windowMayWrapPastMidnight() {
        val night = on.copy(hoursFrom = 22 * 60, hoursTo = 2 * 60, intervalMinutes = 30)
        assertTrue(LockSchedule.inWindow(at("2026-11-15T23:30"), night))
        assertTrue(LockSchedule.inWindow(at("2026-11-16T01:59"), night))
        assertFalse(LockSchedule.inWindow(at("2026-11-16T02:01"), night))
        assertFalse(LockSchedule.inWindow(at("2026-11-15T12:00"), night))
        assertEquals("2026-11-15T22:00", local(LockSchedule.nextTick(at("2026-11-15T12:00"), night)))
        assertEquals("2026-11-16T00:00", local(LockSchedule.nextTick(at("2026-11-15T23:40"), night)))
        assertEquals("2026-11-16T02:00", local(LockSchedule.nextTick(at("2026-11-16T01:31"), night)))
        assertEquals("2026-11-16T22:00", local(LockSchedule.nextTick(at("2026-11-16T02:00"), night)))
    }

    @Test
    fun offWhenDisabledOrIntervalZero() {
        assertNull(LockSchedule.nextTick(at("2026-11-15T10:00"), LockscreenConfig()))
        assertNull(LockSchedule.nextTick(at("2026-11-15T10:00"), on.copy(intervalMinutes = 0)))
    }

    @Test
    fun springForwardSkipsTheMissingHourButKeepsAlignment() {
        // Europe/Helsinki 2026-03-29: 03:00 EET -> 04:00 EEST. A 24 h window at 30 min.
        val all = on.copy(hoursFrom = 0, hoursTo = 23 * 60 + 59, intervalMinutes = 30)
        val t = LockSchedule.nextTick(at("2026-03-29T02:45"), all)
        assertEquals("2026-03-29T04:00", local(t))
        // 02:45 EET + 15 real minutes.
        assertEquals(15 * 60L, t!!.epochSecond - at("2026-03-29T02:45").toEpochSecond())
        // Default window: unaffected, next morning's 09:00 is 09:00 local.
        assertEquals("2026-03-29T09:00", local(LockSchedule.nextTick(at("2026-03-29T02:45"), on)))
    }

    @Test
    fun fallBackFiresTheRepeatedTickTwice() {
        // Europe/Helsinki 2026-10-25: 04:00 EEST -> 03:00 EET; 03:30 happens twice.
        val all = on.copy(hoursFrom = 0, hoursTo = 23 * 60 + 59, intervalMinutes = 30)
        val first = LockSchedule.nextTick(ZonedDateTime.ofStrict(java.time.LocalDateTime.parse("2026-10-25T03:10"), java.time.ZoneOffset.ofHours(3), hel), all)!!
        assertEquals("2026-10-25T03:30", local(first))
        val second = LockSchedule.nextTick(first.atZone(hel), all)!!
        val third = LockSchedule.nextTick(second.atZone(hel), all)!!
        // 03:30 EEST, then 03:00 EET (= 04:00 EEST, a multiple of 30 again), then 03:30 EET.
        assertEquals(30 * 60L, second.epochSecond - first.epochSecond)
        assertEquals(30 * 60L, third.epochSecond - second.epochSecond)
        assertEquals("2026-10-25T03:30", local(third))
    }

    @Test
    fun otherZonesAndDueCheck() {
        val utc = ZoneId.of("UTC")
        assertEquals("2026-11-15T09:00", local(LockSchedule.nextTick(at("2026-11-15T00:00", utc), on), utc))
        val due = LockSchedule.nextTick(at("2026-11-15T10:07"), on)
        assertFalse(LockSchedule.isDue(at("2026-11-15T10:14:59").toInstant(), due))
        assertTrue(LockSchedule.isDue(at("2026-11-15T10:15").toInstant(), due))
        assertFalse(LockSchedule.isDue(Instant.now(), null))
    }
}
