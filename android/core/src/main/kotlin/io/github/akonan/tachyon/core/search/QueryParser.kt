package io.github.akonan.tachyon.core.search

import io.github.akonan.tachyon.core.calc.Calculator
import io.github.akonan.tachyon.core.config.JumpTarget

/** What the user typed, classified. [text] is what to fuzzy-search in the index. */
data class ParsedQuery(
    val raw: String,
    val type: Type,
    /** Text matched against the index (may be a filter after a jump prefix). */
    val text: String,
    /** Kinds to search (ItemKind bits). */
    val kindMask: Int,
    /** For [Type.KEYWORD]: the matched keyword and its argument. */
    val keyword: String? = null,
    val argument: String? = null,
    /** For calculator detection (set on TEXT queries that look like math, or "=" queries). */
    val expression: String? = null,
) {
    enum class Type { EMPTY, TEXT, COMMANDS, MODES, DASHBOARD, KEYWORD, CALC }

    companion object {
        val EMPTY = ParsedQuery("", Type.EMPTY, "", ItemKind.ALL)
    }
}

/**
 * Classifies a raw query:
 * - blank -> EMPTY (recents)
 * - jump prefixes from config: ">" (anywhere-prefix symbol) -> COMMANDS filtered by the rest;
 *   word jumps ("mode", "dash") match when the whole query is the word or word + space + filter
 * - "=expr" -> CALC (forced)
 * - "<keyword> <argument>" where keyword belongs to a query-taking action -> KEYWORD
 * - text that looks like math and evaluates -> CALC (with normal search too)
 * - otherwise TEXT
 */
class QueryParser(
    private val jumps: Map<String, JumpTarget>,
    /** Lowercase keyword -> true if it takes an argument. */
    private val keywords: Set<String>,
    private val calculator: Boolean = true,
) {
    /** [jumpsEnabled] false: treat jump words/prefixes as plain text (search inside a pending jump). */
    fun parse(raw: String, jumpsEnabled: Boolean = true): ParsedQuery {
        val trimmedStart = raw.trimStart()
        if (trimmedStart.isBlank()) return ParsedQuery.EMPTY
        if (jumpsEnabled) for ((prefix, target) in jumps) {
            val isSymbol = !prefix[0].isLetterOrDigit()
            val lower = trimmedStart.lowercase()
            val matches = if (isSymbol) lower.startsWith(prefix)
            else lower == prefix || lower.startsWith("$prefix ")
            if (matches) {
                val filter = trimmedStart.substring(prefix.length).trim()
                val type = when (target) {
                    JumpTarget.COMMANDS -> ParsedQuery.Type.COMMANDS
                    JumpTarget.MODES -> ParsedQuery.Type.MODES
                    JumpTarget.DASHBOARD -> ParsedQuery.Type.DASHBOARD
                }
                val mask = when (target) {
                    JumpTarget.COMMANDS -> ItemKind.COMMAND.bit
                    JumpTarget.MODES -> ItemKind.MODE.bit
                    JumpTarget.DASHBOARD -> 0
                }
                return ParsedQuery(raw, type, filter, mask)
            }
        }
        if (trimmedStart[0] == '=') {
            val expr = trimmedStart.substring(1).trim()
            return ParsedQuery(raw, ParsedQuery.Type.CALC, expr, ItemKind.ALL, expression = expr)
        }
        val space = trimmedStart.indexOf(' ')
        if (space > 0 && keywords.isNotEmpty()) {
            val kw = trimmedStart.substring(0, space).lowercase()
            if (kw in keywords) {
                return ParsedQuery(raw, ParsedQuery.Type.KEYWORD, trimmedStart.trim(), ItemKind.ALL, kw, trimmedStart.substring(space + 1).trim())
            }
        }
        val text = trimmedStart.trim()
        if (calculator && Calculator.looksLikeExpression(text)) {
            return ParsedQuery(raw, ParsedQuery.Type.CALC, text, ItemKind.ALL, expression = text)
        }
        return ParsedQuery(raw, ParsedQuery.Type.TEXT, text, ItemKind.ALL)
    }
}
