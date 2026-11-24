package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.text.TextNormalizer
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.api.Test

class TextNormalizerTest {
    @ParameterizedTest
    @CsvSource(
        "YouTube, youtube",
        "'Obsidian: New note', obsidian new note",
        "Café Crème, cafe creme",
        "Straße, strasse",
        "Øresund Æble, oresund aeble",
        "'  Wi-Fi  ', wi fi",
        "Łódź, lodz",
        "Ääkkönen Öljy, aakkonen oljy",
        "1Password, 1password",
        "'T3 Code', t3 code",
    )
    fun normalizes(input: String, expected: String) = assertEquals(expected, TextNormalizer.normalize(input))

    @Test
    fun wordStartsIncludeCamelCaseAndDigits() {
        assertArrayEquals(intArrayOf(0, 3), TextNormalizer.normalizeWithWords("YouTube").wordStarts)
        assertArrayEquals(intArrayOf(0, 1, 3), TextNormalizer.normalizeWithWords("T3 Code").wordStarts)
        assertArrayEquals(intArrayOf(0, 1), TextNormalizer.normalizeWithWords("1Password").wordStarts)
        assertArrayEquals(intArrayOf(0, 9, 13), TextNormalizer.normalizeWithWords("Obsidian: New note").wordStarts)
        assertArrayEquals(intArrayOf(0), TextNormalizer.normalizeWithWords("GITHUB").wordStarts)
    }

    @Test
    fun compactAndMask() {
        assertEquals("obsidiannewnote", TextNormalizer.compact("obsidian new note"))
        val m = TextNormalizer.charMask("ab")
        assertEquals(0L, TextNormalizer.charMask("ba") xor m)
    }
}
