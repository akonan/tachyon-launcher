package io.github.akonan.tachyon.core.lock

import io.github.akonan.tachyon.core.config.LockscreenConfig
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Wall-clock cadence of the lock-screen publish (`lockscreen.intervalMinutes` inside
 * `lockscreen.hours`). Pure: no Android, no clock of its own.
 *
 * Ticks are the minutes of the day that are multiples of the interval (00:00, 00:15, ...) and lie
 * inside the window: 09:00, 09:15, ... 23:00 for the defaults. `to` is inclusive; a `to` earlier
 * than `from` wraps past midnight (22:00-02:00). Daylight saving: a tick that does not exist
 * (spring forward) is skipped; a tick that happens twice (fall back) fires at both instants.
 */
object LockSchedule {

    /** Whether minute-of-day [minute] lies inside the window of [cfg]. */
    fun inWindow(minute: Int, cfg: LockscreenConfig): Boolean {
        val from = cfg.hoursFrom
        val to = cfg.hoursTo
        return if (from <= to) minute in from..to else minute >= from || minute <= to
    }

    fun inWindow(now: ZonedDateTime, cfg: LockscreenConfig): Boolean =
        inWindow(now.hour * 60 + now.minute, cfg)

    /**
     * The first tick strictly after [now], or null when the cadence is off (`enabled` false or
     * `intervalMinutes` 0) or no tick exists in the next three days (cannot happen with a valid config).
     */
    fun nextTick(now: ZonedDateTime, cfg: LockscreenConfig): Instant? {
        val step = cfg.intervalMinutes
        if (!cfg.enabled || step <= 0) return null
        val zone = now.zone
        val rules = zone.rules
        val nowInstant = now.toInstant()
        var best: Instant? = null
        // Yesterday's date covers a fall-back overlap whose second instant is still ahead.
        var date = now.toLocalDate().minusDays(1)
        repeat(4) {
            var m = 0
            while (m < 24 * 60) {
                if (inWindow(m, cfg)) {
                    val ldt = LocalDateTime.of(date, LocalTime.of(m / 60, m % 60))
                    // 0 offsets: the local time is skipped (gap); 2: it happens twice (overlap).
                    for (offset in rules.getValidOffsets(ldt)) {
                        val t = ldt.toInstant(offset)
                        if (t.isAfter(nowInstant) && (best == null || t.isBefore(best))) best = t
                    }
                }
                m += step
            }
            if (best != null) return best
            date = date.plusDays(1)
        }
        return best
    }

    /** Catch-up check for the minute tick: a tick at or before [now] was due after [lastDue]. */
    fun isDue(now: Instant, due: Instant?): Boolean = due != null && !now.isBefore(due)
}
