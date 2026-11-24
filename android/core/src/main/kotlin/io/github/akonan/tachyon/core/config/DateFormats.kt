package io.github.akonan.tachyon.core.config

import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Validation of `home.dateFormat` patterns (shared by the parser and the app's clock). */
object DateFormats {
    const val DEFAULT = "EEE d MMMM"

    private val SAMPLE: ZonedDateTime = ZonedDateTime.of(2026, 11, 12, 21, 7, 0, 0, ZoneOffset.UTC)

    /** Null when [pattern] compiles and formats a zoned date-time; otherwise a short reason. */
    fun check(pattern: String): String? = try {
        DateTimeFormatter.ofPattern(pattern, Locale.ROOT).format(SAMPLE)
        null
    } catch (e: Exception) {
        e.message?.take(80) ?: e.javaClass.simpleName
    }

    /** A formatter for [pattern] that is known to format a ZonedDateTime, else the default one. */
    fun formatter(pattern: String, locale: Locale): DateTimeFormatter {
        if (check(pattern) == null) {
            try {
                return DateTimeFormatter.ofPattern(pattern, locale)
            } catch (_: Exception) {
            }
        }
        return DateTimeFormatter.ofPattern(DEFAULT, locale)
    }
}

/**
 * Hosts Android lets the app reach over plain http (res/xml/network_security_config.xml must
 * match): Tailscale MagicDNS names (*.ts.net) and loopback. Everything else must be https.
 */
object CleartextPolicy {
    const val DESCRIPTION = "*.ts.net (Tailscale MagicDNS) and localhost"

    fun allows(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        return h == "ts.net" || h.endsWith(".ts.net") || h == "localhost" || h == "127.0.0.1"
    }
}
