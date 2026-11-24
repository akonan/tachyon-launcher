package io.github.akonan.tachyon.core.frecency

import kotlin.math.exp
import kotlin.math.ln

/**
 * Frecency = exponentially decayed use count. Each entry stores (score, lastUsed); the current
 * value is `score * 2^(-(now - lastUsed) / halfLife)`. Recording a use adds 1 to the decayed
 * value. Serialized as a tiny TSV (`id\tscore\tlastUsed\tcount`) - cheap to read at startup.
 */
class FrecencyStore(halfLifeMillis: Long = DEFAULT_HALF_LIFE_MS, private val maxEntries: Int = 512) {

    class Entry(var score: Double, var lastUsed: Long, var count: Int)

    private val entries = HashMap<String, Entry>()
    private var lambda = ln(2.0) / halfLifeMillis

    /** Bumped on every change so callers can cache derived boosts. */
    var version: Int = 0
        private set

    val size get() = entries.size

    fun setHalfLife(halfLifeMillis: Long) {
        require(halfLifeMillis > 0)
        lambda = ln(2.0) / halfLifeMillis
        version++
    }

    fun record(id: String, now: Long) {
        val e = entries[id]
        if (e == null) {
            entries[id] = Entry(1.0, now, 1)
            if (entries.size > maxEntries) prune(now)
        } else {
            e.score = decayed(e, now) + 1.0
            e.lastUsed = maxOf(e.lastUsed, now)
            e.count++
        }
        version++
    }

    fun score(id: String, now: Long): Double = entries[id]?.let { decayed(it, now) } ?: 0.0

    fun lastUsed(id: String): Long = entries[id]?.lastUsed ?: 0L

    fun remove(id: String) { if (entries.remove(id) != null) version++ }

    fun clear() { entries.clear(); version++ }

    private fun decayed(e: Entry, now: Long): Double {
        val dt = now - e.lastUsed
        return if (dt <= 0) e.score else e.score * exp(-lambda * dt)
    }

    /** Ids ordered by most recent use. */
    fun recent(limit: Int): List<String> =
        entries.entries.sortedByDescending { it.value.lastUsed }.take(limit).map { it.key }

    /** Visit every (id, decayed score) - used to fill per-item boost arrays without allocation per item. */
    inline fun forEachScore(now: Long, action: (String, Double) -> Unit) {
        for ((id, _) in snapshotEntries()) action(id, score(id, now))
    }

    @PublishedApi internal fun snapshotEntries(): Map<String, Entry> = entries

    private fun prune(now: Long) {
        val keep = entries.entries.sortedByDescending { decayed(it.value, now) }.take(maxEntries * 3 / 4).map { it.key }.toHashSet()
        entries.keys.retainAll(keep)
    }

    fun serialize(): String {
        val sb = StringBuilder(entries.size * 48)
        sb.append("# tachyon frecency v1\n")
        for ((id, e) in entries) {
            sb.append(id.replace('\t', ' ').replace('\n', ' ')).append('\t')
                .append(e.score).append('\t').append(e.lastUsed).append('\t').append(e.count).append('\n')
        }
        return sb.toString()
    }

    /** Replace contents from [serialize] output; malformed lines are skipped. */
    fun load(text: String?) {
        entries.clear()
        if (text != null) {
            for (line in text.lineSequence()) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('\t')
                if (parts.size < 3) continue
                val score = parts[1].toDoubleOrNull() ?: continue
                val last = parts[2].toLongOrNull() ?: continue
                if (score.isNaN() || score < 0) continue
                entries[parts[0]] = Entry(score, last, parts.getOrNull(3)?.toIntOrNull() ?: 1)
            }
        }
        version++
    }

    companion object {
        const val DEFAULT_HALF_LIFE_MS = 7L * 24 * 3600 * 1000

        /** Max boost added to a search score (must stay below one ranking tier). */
        const val MAX_BOOST = 500_000

        /** Map a decayed score to a ranking boost: log-shaped so the first uses matter most. */
        fun boostFor(score: Double): Int {
            if (score <= 0.0) return 0
            val b = (ln(1.0 + score) / ln(2.0)) * 120_000.0
            return if (b >= MAX_BOOST) MAX_BOOST else b.toInt()
        }
    }
}
