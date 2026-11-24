package io.github.akonan.tachyon.core.dashboard

import io.github.akonan.tachyon.core.config.DashboardConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Display data of the dashboard (06 in the app, 07 on the lock screen), computed from the
 * (static) dashboard config and today's date. Pure, so it is JVM-testable; the app's
 * `DashboardLayout` only measures and draws it.
 */
data class DashboardData(
    /** "THU 12 NOV": the lock-screen header. */
    val dateLabel: String,
    /** "DASHBOARD · THU 12 NOV": the in-app header. */
    val headerLabel: String,
    /** Days left ("33"), or "–" without a valid date. */
    val countdown: String,
    val countdownLabel: String,
    /** "TUE 15 DECEMBER", or null without a valid date. */
    val countdownDateLabel: String?,
    val stats: List<Stat>,
    val remember: String,
    /** none | rings | waves | dots. */
    val art: String,
) {
    /** One stat row: label, "This week N" line (in-app only), today's number. */
    data class Stat(val label: String, val sub: String, val number: String)

    /**
     * Stable hash of everything an off-screen render depends on: every displayed string plus the
     * render parameters. Equal fingerprints mean byte-identical pixels for the same app build, so
     * a publish can be skipped. Not `hashCode()`: that is not specified to be stable across runs.
     */
    fun fingerprint(variant: String, width: Int, height: Int, mono: Boolean, footer: String, bottomInset: Int): String {
        var h = FNV_OFFSET
        fun add(s: String?) {
            val t = s ?: "\u0000null"
            for (ch in t) {
                h = (h xor ch.code.toLong()) * FNV_PRIME
            }
            h = (h xor 0x1F) * FNV_PRIME // field separator (unit separator)
        }
        add(RENDER_VERSION); add(variant); add(width.toString()); add(height.toString()); add(mono.toString())
        add(footer); add(bottomInset.toString())
        add(dateLabel); add(headerLabel); add(countdown); add(countdownLabel); add(countdownDateLabel)
        add(stats.size.toString())
        for (s in stats) { add(s.label); add(s.sub); add(s.number) }
        add(remember); add(art)
        return java.lang.Long.toUnsignedString(h, 16).padStart(16, '0')
    }

    companion object {
        private const val FNV_OFFSET = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        private const val FNV_PRIME = 0x100000001b3L
        /** Bump when the drawing code changes, so an unchanged config still republishes. */
        const val RENDER_VERSION = "lock-1"

        private val ARTS = setOf("none", "rings", "waves", "dots")

        /** Build from config; [art] overrides `dashboard.art` (the lock screen's own setting). */
        fun of(cfg: DashboardConfig, today: LocalDate, locale: Locale, art: String? = null): DashboardData {
            val date = cfg.countdownDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val days = date?.let { ChronoUnit.DAYS.between(today, it).coerceAtLeast(0) }
            val dateLabel = DateTimeFormatter.ofPattern("EEE d MMM", locale).format(today).uppercase(locale).replace(".", "")
            val a = (art ?: cfg.art).lowercase()
            return DashboardData(
                dateLabel = dateLabel,
                headerLabel = "DASHBOARD · $dateLabel",
                countdown = days?.toString() ?: "–",
                countdownLabel = cfg.countdownLabel,
                countdownDateLabel = date?.let { DateTimeFormatter.ofPattern("EEE d MMMM", locale).format(it).uppercase(locale).replace(".", "") },
                stats = cfg.stats.map { Stat(it.label, "This week ${it.week}", it.today.toString()) },
                remember = cfg.remember,
                art = if (a in ARTS) a else "none",
            )
        }
    }
}
