package io.github.akonan.tachyon.core.search

/** Match quality tiers, best first. Score = tier * TIER_UNIT + quality + frecency boost. */
object Tier {
    const val NONE = 0
    /** One typing mistake away from the start of a title word; only when nothing else matched. */
    const val TYPO = 1
    const val FUZZY = 2
    const val SUBSTRING = 3
    const val ACRONYM = 4
    const val WORD_START = 5
    const val PREFIX = 6
    const val EXACT = 7
    const val ALIAS_EXACT = 8
    const val UNIT = 1 shl 20

    fun of(score: Int) = score / UNIT
    fun name(tier: Int) = when (tier) {
        TYPO -> "typo"; FUZZY -> "fuzzy"; SUBSTRING -> "substring"; ACRONYM -> "acronym"; WORD_START -> "word-start"
        PREFIX -> "prefix"; EXACT -> "exact"; ALIAS_EXACT -> "alias"; else -> "none"
    }
}

/** A synthetic row computed from the query itself rather than the index. */
sealed class SpecialResult {
    /** Live calculator row; Enter copies [formatted]. */
    data class Calculation(val expression: String, val value: Double, val formatted: String) : SpecialResult()
    /** Keyword action with argument: "g cats" -> web search for "cats". */
    data class Keyword(val item: SearchItem, val argument: String) : SpecialResult()
}

/** Screens a query can jump to. */
enum class Screen { HOME, SEARCH, COMMANDS, MODES, DASHBOARD }

/**
 * Results of one search, best first ([items][0] is the best match, drawn nearest the bar).
 * Arrays are reusable: pass the same instance back into the searcher to avoid allocation.
 */
class SearchResults(capacity: Int = 32) {
    var query: ParsedQuery = ParsedQuery.EMPTY
        internal set
    var special: SpecialResult? = null
        internal set
    /** Screen the UI should show for this query. */
    var screen: Screen = Screen.SEARCH
        internal set
    var count: Int = 0
        internal set
    /** Number of index items that matched (before truncation to the result limit). */
    var totalMatches: Int = 0
        internal set
    /**
     * A word jump typed but not confirmed (search(jumpScreens = false)): the UI offers this
     * screen as a row and switches only on Enter or a tap.
     */
    var pendingJump: Screen? = null
        internal set
    /** True when items[0] is there because it was learned for this exact query ([QueryMemory]). */
    var learnedFirst: Boolean = false
        internal set
    /**
     * True when nothing matched as typed and [items] are one-typo near misses ([Tier.TYPO]).
     * Such a result is never launched on its own: it takes Enter or a tap.
     */
    var typo: Boolean = false
        internal set
    /**
     * True when this keystroke only changed the argument of a keyword action ("agent fix th" ->
     * "agent fix the"): [items] are exactly those of the previous search; only [special] changed.
     */
    var listFrozen: Boolean = false
        internal set
    /** Fallback rows ("Ask agent: <query>") when nothing matched; see LauncherEngine.openFallback. */
    var fallbackCount: Int = 0
        internal set
    val fallbackTitles: Array<String?> = arrayOfNulls(MAX_FALLBACKS)

    /** True when [items] are recents for an empty query. */
    var isRecents: Boolean = false
        internal set
    /** True when [items] are every app A-Z (`builtin:allApps`), not a search for the query. */
    var isAllApps: Boolean = false
        internal set

    var items: Array<SearchItem?> = arrayOfNulls(capacity)
        internal set
    var scores: IntArray = IntArray(capacity)
        internal set

    /** Total rows including the special row (which comes first). */
    val rowCount get() = count + if (special != null) 1 else 0

    operator fun get(i: Int): SearchItem = items[i]!!

    fun toList(): List<SearchItem> = (0 until count).map { items[it]!! }
    fun titles(): List<String> = (0 until count).map { items[it]!!.title }

    internal fun ensureCapacity(n: Int) {
        if (items.size < n) {
            items = arrayOfNulls(n)
            scores = IntArray(n)
        }
    }

    internal fun reset() {
        special = null
        pendingJump = null
        screen = Screen.SEARCH
        count = 0
        totalMatches = 0
        isRecents = false
        isAllApps = false
        learnedFirst = false
        typo = false
        listFrozen = false
        fallbackCount = 0
    }

    companion object {
        const val MAX_FALLBACKS = 4
    }
}
