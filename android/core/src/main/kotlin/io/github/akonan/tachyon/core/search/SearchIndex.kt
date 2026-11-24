package io.github.akonan.tachyon.core.search

import io.github.akonan.tachyon.core.text.IntArrayBuilder
import io.github.akonan.tachyon.core.text.TextNormalizer

/**
 * Immutable, precomputed structure-of-arrays index. Build cost is paid once per app-list
 * change (off the main thread); queries only read primitive arrays.
 *
 * Per item: normalized title chars (concatenated into one [chars] array), word-start offsets,
 * a 64-bit char-presence mask (title + aliases) for O(1) rejection, normalized aliases, kind
 * bit, a tie-break rank (kind, then alphabetical), and a mutable frecency [boosts] slot.
 */
class SearchIndex(items: List<SearchItem>) {

    val size: Int = items.size
    val items: Array<SearchItem> = items.toTypedArray()

    /** Concatenated normalized titles. */
    @JvmField internal val chars: CharArray
    @JvmField internal val start: IntArray
    @JvmField internal val len: IntArray
    /** Concatenated absolute word-start positions in [chars]; item i uses [wsStart][i] until [wsStart][i+1]. */
    @JvmField internal val wordStarts: IntArray
    @JvmField internal val wsStart: IntArray
    /** isWordStart[pos] for pos in chars. */
    @JvmField internal val isWordStart: BooleanArray
    @JvmField internal val masks: LongArray
    @JvmField internal val kindBits: IntArray
    @JvmField internal val rank: IntArray
    @JvmField internal val aliasNorm: Array<Array<String>?>
    /** Normalized query keyword (matches at prefix tier only, never as exact alias). */
    @JvmField internal val keywordNorm: Array<String?>
    /** Frecency boost per item; filled by [applyBoosts]. */
    @JvmField val boosts: IntArray

    val version: Int = nextVersion()
    private val byId: HashMap<String, Int>

    init {
        val norm = arrayOfNulls<TextNormalizer.Normalized>(size)
        var total = 0
        var totalWs = 0
        for (i in 0 until size) {
            val n = TextNormalizer.normalizeWithWords(this.items[i].title)
            norm[i] = n
            total += n.text.length
            totalWs += n.wordStarts.size
        }
        chars = CharArray(total)
        start = IntArray(size)
        len = IntArray(size)
        wordStarts = IntArray(totalWs)
        wsStart = IntArray(size + 1)
        isWordStart = BooleanArray(total)
        masks = LongArray(size)
        kindBits = IntArray(size)
        aliasNorm = arrayOfNulls(size)
        keywordNorm = arrayOfNulls(size)
        boosts = IntArray(size)
        byId = HashMap(size * 2)
        var pos = 0
        var wsPos = 0
        for (i in 0 until size) {
            val n = norm[i]!!
            val t = n.text
            t.toCharArray(chars, pos, 0, t.length)
            start[i] = pos
            len[i] = t.length
            wsStart[i] = wsPos
            for (w in n.wordStarts) {
                wordStarts[wsPos++] = pos + w
                isWordStart[pos + w] = true
            }
            var mask = TextNormalizer.charMask(t)
            val item = this.items[i]
            item.keyword?.let { k ->
                val kn = TextNormalizer.normalize(k)
                if (kn.isNotEmpty()) { keywordNorm[i] = kn; mask = mask or TextNormalizer.charMask(kn) }
            }
            val aliases = item.aliases.map { TextNormalizer.normalize(it) }.filter { it.isNotEmpty() }.distinct()
            if (aliases.isNotEmpty()) {
                aliasNorm[i] = aliases.toTypedArray()
                for (a in aliases) mask = mask or TextNormalizer.charMask(a)
            }
            masks[i] = mask
            kindBits[i] = item.kind.bit
            byId.putIfAbsent(item.id, i)
            pos += t.length
        }
        wsStart[size] = wsPos
        // Tie-break rank: kind order (apps first), then case-insensitive title, then id.
        val order = (0 until size).sortedWith(
            compareBy<Int>({ this.items[it].kind.ordinal }, { norm[it]!!.text }, { this.items[it].id }),
        )
        rank = IntArray(size)
        order.forEachIndexed { r, i -> rank[i] = r }
    }

    fun indexOf(id: String): Int = byId[id] ?: -1
    operator fun get(i: Int): SearchItem = items[i]

    /** Normalized title of item i (allocates; for debugging/tests). */
    fun normalizedTitle(i: Int) = String(chars, start[i], len[i])

    /** Recompute frecency boosts. [boostOf] maps item id -> boost (0 if unknown). */
    inline fun applyBoosts(boostOf: (String) -> Int) {
        for (i in 0 until size) boosts[i] = boostOf(items[i].id)
    }

    internal fun wordStartsOf(i: Int, out: IntArrayBuilder) {
        for (k in wsStart[i] until wsStart[i + 1]) out.add(wordStarts[k])
    }

    private companion object {
        private var counter = 0
        @Synchronized fun nextVersion() = ++counter
    }
}
