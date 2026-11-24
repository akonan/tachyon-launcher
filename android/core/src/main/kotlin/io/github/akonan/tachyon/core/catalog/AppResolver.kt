package io.github.akonan.tachyon.core.catalog

import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.text.TextNormalizer

/**
 * Resolves config app references to installed apps: by package (+activity) first, then by
 * label (case/diacritic-insensitive exact, then ignoring spaces/punctuation). Built once per
 * app-list change, so "Moshi" or "Wispr Flow" work without knowing their package names.
 */
class AppResolver(apps: List<AppEntry>) {
    private val byPackage = HashMap<String, MutableList<AppEntry>>()
    private val byLabel = HashMap<String, AppEntry>()
    private val byCompactLabel = HashMap<String, AppEntry>()

    init {
        // Main-profile entries first so they win label collisions.
        for (a in apps.sortedBy { it.userSerial }) {
            byPackage.getOrPut(a.packageName) { ArrayList(1) }.add(a)
            val n = TextNormalizer.normalize(a.label)
            byLabel.putIfAbsent(n, a)
            byCompactLabel.putIfAbsent(TextNormalizer.compact(n), a)
        }
    }

    fun resolve(packageName: String?, label: String?, activity: String? = null): AppEntry? {
        if (packageName != null) {
            val list = byPackage[packageName]
            if (list != null) {
                if (activity != null) {
                    val full = if (activity.startsWith(".")) packageName + activity else activity
                    list.firstOrNull { it.activityName == full }?.let { return it }
                }
                return list[0]
            }
        }
        if (label != null) {
            val n = TextNormalizer.normalize(label)
            byLabel[n]?.let { return it }
            byCompactLabel[TextNormalizer.compact(n)]?.let { return it }
        }
        return null
    }

    fun byPackage(packageName: String): AppEntry? = byPackage[packageName]?.firstOrNull()
}
