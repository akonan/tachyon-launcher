package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.config.DashboardConfig
import io.github.akonan.tachyon.core.config.DashboardStat
import io.github.akonan.tachyon.core.dashboard.DashboardData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.Locale

class DashboardDataTest {

    private val cfg = DashboardConfig(
        countdownLabel = "days to the new year", countdownDate = "2027-01-01",
        stats = listOf(DashboardStat("Todos done", 7, 31), DashboardStat("Commits", 23, 96)),
        remember = "Ship it", art = "waves", endpoint = null,
    )
    private val nov12 = LocalDate.of(2026, 11, 12)

    @Test
    fun countdownLabelsAndStats() {
        val d = DashboardData.of(cfg, nov12, Locale.ENGLISH)
        assertEquals("50", d.countdown)
        assertEquals("THU 12 NOV", d.dateLabel)
        assertEquals("DASHBOARD · THU 12 NOV", d.headerLabel)
        assertEquals("FRI 1 JANUARY", d.countdownDateLabel)
        assertEquals(listOf(DashboardData.Stat("Todos done", "This week 31", "7"), DashboardData.Stat("Commits", "This week 96", "23")), d.stats)
        assertEquals("waves", d.art)
        // The lock screen's own art overrides dashboard.art; unknown ids draw nothing.
        assertEquals("rings", DashboardData.of(cfg, nov12, Locale.ENGLISH, art = "rings").art)
        assertEquals("none", DashboardData.of(cfg.copy(art = "stars"), nov12, Locale.ENGLISH).art)
    }

    @Test
    fun pastOrMissingDate() {
        assertEquals("0", DashboardData.of(cfg, LocalDate.of(2027, 1, 1), Locale.ENGLISH).countdown)
        val none = DashboardData.of(cfg.copy(countdownDate = null), nov12, Locale.ENGLISH)
        assertEquals("–", none.countdown)
        assertNull(none.countdownDateLabel)
        assertEquals("–", DashboardData.of(cfg.copy(countdownDate = "2026-02-30"), nov12, Locale.ENGLISH).countdown)
    }

    @Test
    fun localeChangesLabels() {
        val fi = DashboardData.of(cfg, nov12, Locale.forLanguageTag("fi"))
        // Finnish abbreviations end in "." (removed) and are uppercased with the locale.
        assertEquals(false, fi.dateLabel.contains('.'))
        assertNotEquals(DashboardData.of(cfg, nov12, Locale.ENGLISH).dateLabel, fi.dateLabel)
    }

    @Test
    fun fingerprintIsStableAndCoversEveryInput() {
        val d = DashboardData.of(cfg, nov12, Locale.ENGLISH)
        val fp = d.fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0)
        assertEquals(16, fp.length)
        // Same inputs, new objects: same value (no identity or hashCode in it).
        assertEquals(fp, DashboardData.of(cfg.copy(), nov12, Locale.ENGLISH).fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0))
        val variants = listOf(
            d.fingerprint("dashboard", 824, 1648, true, "Refreshes every 15 min", 0),
            d.fingerprint("lock", 1648, 824, true, "Refreshes every 15 min", 0),
            d.fingerprint("lock", 824, 1648, false, "Refreshes every 15 min", 0),
            d.fingerprint("lock", 824, 1648, true, "Updated 10:15", 0),
            d.fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 24),
            DashboardData.of(cfg, nov12.plusDays(1), Locale.ENGLISH).fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0),
            DashboardData.of(cfg.copy(remember = "Ship it!"), nov12, Locale.ENGLISH).fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0),
            DashboardData.of(cfg.copy(stats = cfg.stats.take(1)), nov12, Locale.ENGLISH).fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0),
            DashboardData.of(cfg, nov12, Locale.ENGLISH, art = "dots").fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0),
            // Field boundaries matter: "ab" + "c" is not "a" + "bc".
            DashboardData.of(cfg.copy(countdownLabel = "days to our new hom", remember = "eShip it"), nov12, Locale.ENGLISH).fingerprint("lock", 824, 1648, true, "Refreshes every 15 min", 0),
        )
        for (v in variants) assertNotEquals(fp, v)
        assertEquals(variants.size, variants.toSet().size)
    }
}
