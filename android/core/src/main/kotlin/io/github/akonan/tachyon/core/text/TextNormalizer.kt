package io.github.akonan.tachyon.core.text

import java.text.Normalizer

/**
 * Normalizes text for matching: lowercase, diacritics stripped, every non letter/digit
 * character becomes a single separator space, runs of separators collapse, and the result
 * is trimmed. ASCII input takes a fast path without [Normalizer].
 *
 * Word starts are derived from the *original* string so camelCase ("YouTube" -> you|tube)
 * and letter/digit transitions ("T3", "1Password" -> 1|password) count as word boundaries.
 */
object TextNormalizer {

    /** Result of normalizing a display string for indexing. */
    class Normalized(
        /** Normalized text (lowercase, ASCII-folded where possible, single spaces). */
        val text: String,
        /** Ascending indexes into [text] where a word starts. */
        val wordStarts: IntArray,
    )

    /** Normalize a query or key without computing word starts. */
    fun normalize(input: CharSequence): String = normalizeInternal(input, null)

    /** Normalize and compute word starts (index-build time only). */
    fun normalizeWithWords(input: CharSequence): Normalized {
        val starts = IntArrayBuilder()
        val text = normalizeInternal(input, starts)
        return Normalized(text, starts.toArray())
    }

    /** Lowercase + diacritic fold of a single char into [out]; returns false if nothing appended. */
    private fun fold(c: Char, out: StringBuilder) {
        when {
            c in 'a'..'z' || c in '0'..'9' -> out.append(c)
            c in 'A'..'Z' -> out.append(c + 32)
            c.code < 128 -> out.append(' ')
            else -> foldNonAscii(c, out)
        }
    }

    private fun foldNonAscii(c: Char, out: StringBuilder) {
        when (c) {
            'ß' -> { out.append("ss"); return }
            'æ', 'Æ' -> { out.append("ae"); return }
            'œ', 'Œ' -> { out.append("oe"); return }
            'ø', 'Ø' -> { out.append('o'); return }
            'ł', 'Ł' -> { out.append('l'); return }
            'đ', 'Đ', 'ð', 'Ð' -> { out.append('d'); return }
            'þ', 'Þ' -> { out.append("th"); return }
            'ı' -> { out.append('i'); return }
        }
        if (!Character.isLetterOrDigit(c)) {
            out.append(' ')
            return
        }
        val decomposed = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
        var appended = false
        for (d in decomposed) {
            if (Character.getType(d) == Character.NON_SPACING_MARK.toInt()) continue
            val lower = Character.toLowerCase(d)
            out.append(lower)
            appended = true
        }
        if (!appended) out.append(' ')
    }

    private fun isUpper(c: Char) = c in 'A'..'Z' || (c.code >= 128 && Character.isUpperCase(c))
    private fun isLower(c: Char) = c in 'a'..'z' || (c.code >= 128 && Character.isLowerCase(c))
    private fun isDigit(c: Char) = c in '0'..'9'
    private fun isWordChar(c: Char) = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' ||
        (c.code >= 128 && Character.isLetterOrDigit(c))

    private fun normalizeInternal(input: CharSequence, starts: IntArrayBuilder?): String {
        val sb = StringBuilder(input.length + 4)
        var prev = ' '
        for (i in 0 until input.length) {
            val c = input[i]
            val isWord = isWordChar(c)
            if (!isWord) {
                // separator: collapse into one space, never leading
                if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
                prev = c
                continue
            }
            val boundary = !isWordChar(prev) ||
                (isUpper(c) && isLower(prev)) ||
                (isDigit(c) != isDigit(prev))
            val before = sb.length
            fold(c, sb)
            // A folded char may itself have produced a separator (e.g. odd symbols).
            if (sb.length > before && sb[before] == ' ') {
                sb.setLength(before)
                if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
                prev = ' '
                continue
            }
            if (starts != null && boundary && sb.length > before) starts.add(before)
            prev = c
        }
        var end = sb.length
        while (end > 0 && sb[end - 1] == ' ') end--
        sb.setLength(end)
        return sb.toString()
    }

    /** Remove spaces (used for fuzzy/acronym matching). */
    fun compact(normalized: String): String {
        if (normalized.indexOf(' ') < 0) return normalized
        val sb = StringBuilder(normalized.length)
        for (c in normalized) if (c != ' ') sb.append(c)
        return sb.toString()
    }

    /** 64-bit presence mask of chars, used as a quick reject filter in the matcher. */
    fun charMask(s: CharSequence): Long {
        var m = 0L
        for (i in 0 until s.length) {
            val c = s[i]
            if (c != ' ') m = m or (1L shl bucket(c))
        }
        return m
    }

    @Suppress("NOTHING_TO_INLINE")
    inline fun bucket(c: Char): Int = when (c) {
        in 'a'..'z' -> c - 'a'
        in '0'..'9' -> 26 + (c - '0')
        else -> 36 + (c.code % 28)
    }
}

/** Minimal growable int array (avoids boxing in index-building code). */
class IntArrayBuilder(initial: Int = 8) {
    private var data = IntArray(initial)
    var size = 0
        private set

    fun add(v: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }

    operator fun get(i: Int) = data[i]
    fun toArray(): IntArray = data.copyOf(size)
}
