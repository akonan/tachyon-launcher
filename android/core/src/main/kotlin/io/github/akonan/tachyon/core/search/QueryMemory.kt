package io.github.akonan.tachyon.core.search

/**
 * Learned query -> item pairs ("deterministic top result"). When the user opens an item from
 * search, the normalized query they typed is remembered with that item; the next search for
 * exactly that query puts the item first (if it still matches), whatever frecency says. A pair
 * is replaced only when the user picks something else for the same query, so typing "y" and
 * pressing Enter before the panel has even shown the list keeps doing the same thing.
 *
 * Keys are normalized queries (see [io.github.akonan.tachyon.core.text.TextNormalizer.normalize]).
 * Bounded (least recently learned/used pairs are dropped). TSV persistence: `query\titemId`.
 */
class QueryMemory(private val maxEntries: Int = 256) {

    // Access-ordered: get() refreshes an entry, so pairs in daily use are never evicted.
    private val map = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > maxEntries
    }

    /** Bumped on every change so callers can persist only when needed. */
    var version = 0
        private set

    val size get() = map.size

    /** The item learned for exactly this normalized query, or null. */
    operator fun get(normalizedQuery: String): String? = if (map.isEmpty()) null else map[normalizedQuery]

    /** Remember that [itemId] was picked for [normalizedQuery] (replaces an earlier pick). */
    fun learn(normalizedQuery: String, itemId: String) {
        if (normalizedQuery.isEmpty() || normalizedQuery.length > MAX_QUERY) return
        if (map.put(normalizedQuery, itemId) != itemId) version++
    }

    /** Forget every pair pointing at [itemId] (e.g. hidden or uninstalled). */
    fun forgetItem(itemId: String) {
        if (map.values.removeAll { it == itemId }) version++
    }

    /** Forget every pair whose item id matches [predicate] (an uninstalled package's app and shortcuts). */
    fun forgetWhere(predicate: (String) -> Boolean) {
        if (map.values.removeAll { predicate(it) }) version++
    }

    fun clear() {
        if (map.isNotEmpty()) { map.clear(); version++ }
    }

    fun serialize(): String {
        val sb = StringBuilder(map.size * 32)
        sb.append("# tachyon learned queries v1\n")
        for ((q, id) in map) sb.append(q.replace('\t', ' ').replace('\n', ' ')).append('\t').append(id.replace('\n', ' ')).append('\n')
        return sb.toString()
    }

    fun load(text: String?) {
        map.clear()
        if (text != null) {
            for (line in text.lineSequence()) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val tab = line.indexOf('\t')
                if (tab <= 0 || tab == line.length - 1) continue
                map[line.substring(0, tab)] = line.substring(tab + 1)
            }
        }
        version++
    }

    private companion object {
        const val MAX_QUERY = 64
    }
}
