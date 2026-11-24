package io.github.akonan.tachyon.core.search

import io.github.akonan.tachyon.core.text.TextNormalizer

/**
 * Scores a query against a [SearchIndex]. One instance per UI (not thread-safe); it owns
 * reusable buffers so a keystroke allocates only the normalized query strings.
 *
 * Ranking tiers (see [Tier]): alias exact > exact title > prefix > word-start >
 * acronym/multi-word/alias-prefix > keyword-prefix, substring > fuzzy subsequence. Inside a tier the score is
 * quality (shorter titles, earlier/consecutive hits) + kind bonus (apps first) + frecency
 * boost, which never crosses a tier. Ties break by [SearchIndex.rank] (kind, alphabetical),
 * so results are stable.
 *
 * Typo fallback: when a query of at least [TYPO_MIN_CHARS] letters without a space matches
 * nothing, the mask is scanned once more for titles with a word that starts with the query
 * give or take one mistake (a wrong, missing, extra or swapped letter after the first). Those
 * rank in [Tier.TYPO] and set [SearchResults.typo]. A query with any normal match never runs it.
 *
 * Incremental narrowing: every tier implies "compact query is a subsequence of the title, an
 * alias or the keyword, or every token starts a title word" - each preserved when the query only grows. The searcher remembers which items
 * passed that filter; if the new query extends the previous one, only those are rescanned.
 */
class Searcher(index: SearchIndex) {

    var index: SearchIndex = index
        set(value) { field = value; invalidate() }

    // Candidate buffers (items whose compact title/aliases contain the compact query as subsequence).
    private var cand = IntArray(index.size)
    private var candNext = IntArray(index.size)
    private var candCount = -1
    private var prevCompact = ""
    /** Previous normalized query with spaces: narrowing is only valid when the new one extends it. */
    private var prevNormalized = ""
    private var prevMask = 0
    private var prevVersion = -1

    // Top-K min-heap of packed (score << 32 | (MAX - rank)) keys, plus item lookup per key.
    private var heap = LongArray(64)
    private var heapSize = 0

    // Query buffers
    private var q = CharArray(64)          // normalized query with spaces
    private var qLen = 0
    private var qc = CharArray(64)         // compact query (no spaces)
    private var qcLen = 0
    private var qHasSpace = false

    /** Stats from the last search, for benchmarks/tests. */
    var lastScanned = 0
        private set
    var lastWasIncremental = false
        private set

    fun invalidate() {
        candCount = -1
        prevCompact = ""
        prevNormalized = ""
        prevVersion = -1
    }

    /**
     * Search [query] among kinds in [kindMask]; write the best [limit] into [out] (best first).
     * Returns [out]. An empty normalized query matches every item of the mask ordered by
     * catalog order (used for ">" and "mode" with no filter).
     *
     * [memory]: learned query -> item pairs. When it holds an item for exactly this normalized
     * query and that item matches, it is ranked first ([SearchResults.learnedFirst]); every
     * other item keeps its normal order. One hash lookup per keystroke, no allocation.
     */
    fun search(query: String, kindMask: Int, limit: Int, out: SearchResults, memory: QueryMemory? = null): SearchResults {
        val idx = index
        if (cand.size < idx.size) { cand = IntArray(idx.size); candNext = IntArray(idx.size); candCount = -1 }
        out.ensureCapacity(limit)
        val normalized = TextNormalizer.normalize(query)
        loadQuery(normalized)
        heapSize = 0
        var matches = 0
        out.learnedFirst = false
        out.typo = false

        if (qcLen == 0) {
            for (i in 0 until idx.size) {
                if (idx.kindBits[i] and kindMask == 0) continue
                matches++
                // Empty filter: catalog order (the order commands are declared in, e.g. the
                // 04-commands device rows) so the screen is stable; frecency applies once typing.
                offer(idx.size - i, idx.rank[i], limit)
            }
            lastScanned = idx.size
            lastWasIncremental = false
            candCount = -1
            return drain(out, matches)
        }

        val pinnedId = memory?.get(normalized)
        val pinned = if (pinnedId != null) idx.indexOf(pinnedId) else -1
        val compact = String(qc, 0, qcLen)
        val incremental = candCount >= 0 && prevVersion == idx.version && prevMask == kindMask &&
            prevCompact.isNotEmpty() && compact.startsWith(prevCompact) && normalized.startsWith(prevNormalized)
        val qMask = TextNormalizer.charMask(compact)
        var next = 0
        if (incremental) {
            for (k in 0 until candCount) {
                val i = cand[k]
                if (!isCandidate(idx, i, qMask)) continue
                candNext[next++] = i
                val s = score(idx, i)
                if (s > 0) { matches++; offer(s + idx.boosts[i] + (if (i == pinned) PIN_BONUS else 0), idx.rank[i], limit) }
            }
            lastScanned = candCount
        } else {
            for (i in 0 until idx.size) {
                if (idx.kindBits[i] and kindMask == 0) continue
                if (!isCandidate(idx, i, qMask)) continue
                candNext[next++] = i
                val s = score(idx, i)
                if (s > 0) { matches++; offer(s + idx.boosts[i] + (if (i == pinned) PIN_BONUS else 0), idx.rank[i], limit) }
            }
            lastScanned = idx.size
        }
        lastWasIncremental = incremental
        val t = cand; cand = candNext; candNext = t
        candCount = next
        prevCompact = compact
        prevNormalized = normalized
        prevMask = kindMask
        prevVersion = idx.version
        if (matches == 0 && qcLen >= TYPO_MIN_CHARS && !qHasSpace) {
            // Outside the candidate buffers on purpose: narrowing stays valid for the next key.
            for (i in 0 until idx.size) {
                if (idx.kindBits[i] and kindMask == 0) continue
                val s = typoScore(idx, i)
                if (s > 0) { matches++; offer(s + idx.boosts[i], idx.rank[i], limit) }
            }
            out.typo = matches > 0
        }
        drain(out, matches)
        if (pinned >= 0 && out.count > 0 && out.scores[0] >= PIN_BONUS && out.items[0] === idx.items[pinned]) {
            out.scores[0] -= PIN_BONUS
            out.learnedFirst = true
        }
        return out
    }

    /** Score a single item for the current query (0 = no match). Exposed for tests. */
    fun scoreOf(query: String, itemIndex: Int): Int {
        loadQuery(TextNormalizer.normalize(query))
        if (!isCandidate(index, itemIndex, TextNormalizer.charMask(String(qc, 0, qcLen)))) return 0
        return score(index, itemIndex)
    }

    // ------------------------------------------------------------------ query

    private fun loadQuery(n: String) {
        if (q.size < n.length) { q = CharArray(n.length * 2); qc = CharArray(n.length * 2) }
        qLen = n.length
        qcLen = 0
        qHasSpace = false
        for (k in 0 until n.length) {
            val c = n[k]
            q[k] = c
            if (c == ' ') qHasSpace = true else qc[qcLen++] = c
        }
    }

    // ------------------------------------------------------------------ candidate filter

    private fun isCandidate(idx: SearchIndex, i: Int, qMask: Long): Boolean {
        if (qMask and idx.masks[i].inv() != 0L) return false
        if (subsequence(idx.chars, idx.start[i], idx.len[i])) return true
        // Out-of-order tokens ("note obsidian") - monotone under query extension too.
        if (qHasSpace && tokensAtWordStarts(idx.chars, idx.start[i], idx.len[i], idx, idx.wsStart[i], idx.wsStart[i + 1])) return true
        idx.keywordNorm[i]?.let { if (subsequence(it)) return true }
        val aliases = idx.aliasNorm[i] ?: return false
        for (a in aliases) if (subsequence(a)) return true
        return false
    }

    private fun subsequence(h: CharArray, from: Int, length: Int): Boolean {
        var j = 0
        val end = from + length
        var p = from
        while (p < end && j < qcLen) {
            if (h[p] == qc[j]) j++
            p++
        }
        return j == qcLen
    }

    private fun subsequence(h: String): Boolean {
        var j = 0
        var p = 0
        while (p < h.length && j < qcLen) {
            if (h[p] == qc[j]) j++
            p++
        }
        return j == qcLen
    }

    // ------------------------------------------------------------------ scoring

    private fun score(idx: SearchIndex, i: Int): Int {
        val bonus = kindBonus(idx.kindBits[i])
        // Aliases / keywords: exact beats everything, prefix ranks with title prefixes.
        var aliasPrefix = false
        idx.aliasNorm[i]?.let { aliases ->
            for (a in aliases) {
                if (a.length == qLen && regionEquals(a)) return Tier.ALIAS_EXACT * Tier.UNIT + bonus
                if (a.length > qLen && regionEquals(a)) aliasPrefix = true
            }
        }
        // Query keywords ("yt", "ob") rank just above substring matches so they never push the
        // app the user is typing ("yt" -> YouTube) down; the parser handles "kw argument".
        var keywordMatch = false
        idx.keywordNorm[i]?.let { kw -> if (kw.length >= qLen && regionEquals(kw)) keywordMatch = true }
        val h = idx.chars
        val s = idx.start[i]
        val n = idx.len[i]
        // exact / prefix
        if (n >= qLen && regionMatches(h, s)) {
            if (n == qLen) return Tier.EXACT * Tier.UNIT + bonus
            val quality = LENGTH_QUALITY - minOf(LENGTH_QUALITY, (n - qLen) * 2000)
            return Tier.PREFIX * Tier.UNIT + quality + bonus
        }
        // word start (not first word)
        val wsFrom = idx.wsStart[i]
        val wsTo = idx.wsStart[i + 1]
        for (k in wsFrom + 1 until wsTo) {
            val p = idx.wordStarts[k]
            if (s + n - p >= qLen && regionMatches(h, p)) {
                val quality = LENGTH_QUALITY - minOf(LENGTH_QUALITY, (n - qLen) * 1500 + (k - wsFrom) * 4000)
                return Tier.WORD_START * Tier.UNIT + quality + bonus
            }
        }
        // acronym / multi-word: compact query split into prefixes of successive words
        if (qcLen in 2..63 && wsTo - wsFrom >= 2) {
            val skipped = acronym(h, s, n, idx.wordStarts, wsFrom, wsTo)
            if (skipped >= 0) {
                val quality = LENGTH_QUALITY - minOf(LENGTH_QUALITY, n * 1000 + skipped * 8000)
                return Tier.ACRONYM * Tier.UNIT + quality + bonus
            }
        }
        // Alias prefixes ("ghost" for Full refresh) are secondary terms: below real acronyms.
        if (aliasPrefix) return Tier.ACRONYM * Tier.UNIT + LENGTH_QUALITY / 4 + bonus
        // out-of-order tokens: "note obsidian"
        if (qHasSpace && tokensAtWordStarts(h, s, n, idx, wsFrom, wsTo)) {
            val quality = LENGTH_QUALITY / 2 - minOf(LENGTH_QUALITY / 2, n * 1000)
            return Tier.ACRONYM * Tier.UNIT + quality + bonus
        }
        if (keywordMatch) return Tier.SUBSTRING * Tier.UNIT + LENGTH_QUALITY + bonus
        // contiguous substring (mid-word)
        val pos = indexOf(h, s, n)
        if (pos >= 0) {
            val quality = LENGTH_QUALITY - minOf(LENGTH_QUALITY, (pos - s) * 6000 + n * 500)
            return Tier.SUBSTRING * Tier.UNIT + quality + bonus
        }
        // fuzzy subsequence on the title
        val f = fuzzy(h, s, n, idx.isWordStart)
        if (f > 0) return Tier.FUZZY * Tier.UNIT + f + bonus
        return 0
    }

    private fun kindBonus(bit: Int): Int = when (bit) {
        1 -> ItemKind.APP.bonus
        2 -> ItemKind.SHORTCUT.bonus
        4 -> ItemKind.ACTION.bonus
        8 -> ItemKind.COMMAND.bonus
        16 -> ItemKind.SETTING.bonus
        else -> ItemKind.MODE.bonus
    }

    private fun regionEquals(a: String): Boolean {
        for (k in 0 until qLen) if (a[k] != q[k]) return false
        return true
    }

    private fun regionMatches(h: CharArray, from: Int): Boolean {
        for (k in 0 until qLen) if (h[from + k] != q[k]) return false
        return true
    }

    private fun indexOf(h: CharArray, s: Int, n: Int): Int {
        val last = s + n - qLen
        var p = s
        val first = q[0]
        while (p <= last) {
            if (h[p] == first && regionMatches(h, p)) return p
            p++
        }
        return -1
    }

    /**
     * Bitmask DP over words: reach has bit p set when compact query[0, p) is consumed. Each
     * word may consume a non-empty prefix of itself or be skipped. Returns number of skipped
     * words before the last used word, or -1 if no full split exists.
     */
    private fun acronym(h: CharArray, s: Int, n: Int, ws: IntArray, from: Int, to: Int): Int {
        var reach = 1L
        val goal = 1L shl qcLen
        var skipped = 0
        for (k in from until to) {
            val wStart = ws[k]
            val wEnd = if (k + 1 < to) ws[k + 1] else s + n
            var add = 0L
            var bits = reach
            while (bits != 0L) {
                val p = java.lang.Long.numberOfTrailingZeros(bits)
                bits = bits and (bits - 1)
                if (p >= qcLen) continue
                var l = 0
                while (wStart + l < wEnd && p + l < qcLen && h[wStart + l] == qc[p + l]) {
                    l++
                    add = add or (1L shl (p + l))
                }
            }
            if (add == 0L) skipped++
            reach = reach or add
            if (reach and goal != 0L) return skipped
        }
        return -1
    }

    private fun tokensAtWordStarts(h: CharArray, s: Int, n: Int, idx: SearchIndex, from: Int, to: Int): Boolean {
        var t = 0
        while (t < qLen) {
            while (t < qLen && q[t] == ' ') t++
            if (t >= qLen) break
            var e = t
            while (e < qLen && q[e] != ' ') e++
            val tl = e - t
            var found = false
            for (k in from until to) {
                val p = idx.wordStarts[k]
                if (s + n - p < tl) continue
                var ok = true
                for (m in 0 until tl) if (h[p + m] != q[t + m]) { ok = false; break }
                if (ok) { found = true; break }
            }
            if (!found) return false
            t = e
        }
        return true
    }

    /**
     * Greedy fuzzy scoring, tried from each word start holding the first query char (and from
     * the first occurrence). Rewards word-start hits and consecutive runs, penalises gaps.
     * Gate: first char must hit a word start, or the query must be at least 3 chars.
     */
    private fun fuzzy(h: CharArray, s: Int, n: Int, isWs: BooleanArray): Int {
        val end = s + n
        var best = 0
        var attempts = 0
        var p0 = s
        while (p0 < end && attempts < 4) {
            if (h[p0] == qc[0] && (isWs[p0] || attempts == 0)) {
                attempts++
                val sc = fuzzyFrom(h, p0, end, isWs)
                if (sc > best) best = sc
            }
            p0++
        }
        return best
    }

    private fun fuzzyFrom(h: CharArray, p0: Int, end: Int, isWs: BooleanArray): Int {
        if (!isWs[p0] && qcLen < 3) return 0
        var score = 1000
        var j = 0
        var p = p0
        var last = -2
        while (p < end && j < qcLen) {
            if (h[p] == qc[j]) {
                score += if (isWs[p]) 3000 else 600
                if (p == last + 1) score += 2000
                else if (last >= 0) score -= minOf(3000, (p - last) * 300)
                last = p
                j++
            }
            p++
        }
        if (j < qcLen) return 0
        return if (score < 1) 1 else minOf(score * 10, LENGTH_QUALITY)
    }

    // ------------------------------------------------------------------ typo fallback

    /** Score in [Tier.TYPO] when a title word starts with the query but for one mistake, else 0. */
    private fun typoScore(idx: SearchIndex, i: Int): Int {
        val h = idx.chars
        val end = idx.start[i] + idx.len[i]
        val wsFrom = idx.wsStart[i]
        for (k in wsFrom until idx.wsStart[i + 1]) {
            if (oneEditPrefix(h, idx.wordStarts[k], end)) {
                val quality = LENGTH_QUALITY - minOf(LENGTH_QUALITY, idx.len[i] * 1000 + (k - wsFrom) * 4000)
                return Tier.TYPO * Tier.UNIT + quality + kindBonus(idx.kindBits[i])
            }
        }
        return 0
    }

    /**
     * True when the query equals a prefix of h[p, end) after exactly one edit: a substituted,
     * extra, missing or swapped letter. The first letter must be right.
     */
    private fun oneEditPrefix(h: CharArray, p: Int, end: Int): Boolean {
        var k = 0
        while (k < qLen && p + k < end && h[p + k] == q[k]) k++
        if (k == 0 || k == qLen) return false
        if (tailMatches(k + 1, h, p + k + 1, end)) return true // wrong letter
        if (tailMatches(k + 1, h, p + k, end)) return true     // extra letter in the query
        if (tailMatches(k, h, p + k + 1, end)) return true     // letter missing from the query
        return k + 1 < qLen && p + k + 1 < end && q[k] == h[p + k + 1] && q[k + 1] == h[p + k] &&
            tailMatches(k + 2, h, p + k + 2, end)              // two letters swapped
    }

    /** q[from, qLen) equals h[at, at + qLen - from), which must fit before [end]. */
    private fun tailMatches(from: Int, h: CharArray, at: Int, end: Int): Boolean {
        val n = qLen - from
        if (n < 0 || at + n > end) return false
        for (m in 0 until n) if (h[at + m] != q[from + m]) return false
        return true
    }

    // ------------------------------------------------------------------ top-K

    private fun offer(score: Int, rank: Int, limit: Int) {
        val key = (score.toLong() shl 32) or (Int.MAX_VALUE - rank).toLong()
        if (heapSize < limit) {
            if (heap.size <= heapSize) heap = heap.copyOf(heap.size * 2)
            var c = heapSize++
            heap[c] = key
            while (c > 0) {
                val parent = (c - 1) ushr 1
                if (heap[parent] <= heap[c]) break
                val t = heap[parent]; heap[parent] = heap[c]; heap[c] = t
                c = parent
            }
        } else if (key > heap[0]) {
            heap[0] = key
            var c = 0
            while (true) {
                val l = 2 * c + 1
                if (l >= heapSize) break
                val r = l + 1
                val m = if (r < heapSize && heap[r] < heap[l]) r else l
                if (heap[c] <= heap[m]) break
                val t = heap[m]; heap[m] = heap[c]; heap[c] = t
                c = m
            }
        }
    }

    private fun drain(out: SearchResults, matches: Int): SearchResults {
        // sort the K survivors descending (insertion sort; K is small)
        for (a in 1 until heapSize) {
            val v = heap[a]
            var b = a - 1
            while (b >= 0 && heap[b] < v) { heap[b + 1] = heap[b]; b-- }
            heap[b + 1] = v
        }
        val idx = index
        val byRank = rankToItem()
        for (k in 0 until heapSize) {
            val key = heap[k]
            val rank = Int.MAX_VALUE - (key and 0xFFFFFFFFL).toInt()
            out.items[k] = idx.items[byRank[rank]]
            out.scores[k] = (key ushr 32).toInt()
        }
        for (k in heapSize until out.items.size) out.items[k] = null
        out.count = heapSize
        out.totalMatches = matches
        return out
    }

    private var rankLookup = IntArray(0)
    private var rankLookupVersion = -1

    private fun rankToItem(): IntArray {
        val idx = index
        if (rankLookupVersion != idx.version) {
            rankLookup = IntArray(idx.size)
            for (i in 0 until idx.size) rankLookup[idx.rank[i]] = i
            rankLookupVersion = idx.version
        }
        return rankLookup
    }

    private companion object {
        const val LENGTH_QUALITY = 200_000
        /** Shorter queries have too many one-letter neighbours to guess from. */
        const val TYPO_MIN_CHARS = 4
        /** Added to a learned item's score: above every tier (max tier 8 << 20 + 720k), below Int overflow. */
        const val PIN_BONUS = 16 shl 20
    }
}
