package io.github.akonan.tachyon.platform

import io.github.akonan.tachyon.core.platform.SecretStore
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Device-only secret store: `noBackupFilesDir/secrets.tsv` (app-private, excluded from backup,
 * never in the repo). Values are kept in memory after the first load, which happens on the io
 * thread during init. Values are never logged or shown; [names] exposes only the names.
 *
 * Set from the launcher with `secret set NAME VALUE`, or from a computer with
 * `adb shell am broadcast -n io.github.akonan.tachyon/.platform.CommandReceiver \
 *     -a io.github.akonan.tachyon.SET_SECRET --es name NAME --es value VALUE`.
 */
class SecretFile(dir: File) : SecretStore {
    private val file = File(dir, "secrets.tsv")
    private val map = ConcurrentHashMap<String, String>()
    @Volatile private var loaded = false

    fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            try {
                if (file.isFile) {
                    for (line in file.readLines()) {
                        val tab = line.indexOf('\t')
                        if (tab > 0) map[line.substring(0, tab)] = unescape(line.substring(tab + 1))
                    }
                }
            } catch (_: Exception) {
            }
            loaded = true
        }
    }

    override fun get(name: String): String? {
        ensureLoaded()
        return map[name]
    }

    fun names(): List<String> {
        ensureLoaded()
        return map.keys.sorted()
    }

    /** Synchronous; call off the main thread. */
    fun set(name: String, value: String): Boolean {
        if (!isValidName(name)) return false
        ensureLoaded()
        map[name] = value
        return save()
    }

    fun remove(name: String): Boolean {
        ensureLoaded()
        val had = map.remove(name) != null
        if (had) save()
        return had
    }

    private fun save(): Boolean = synchronized(this) {
        val sb = StringBuilder()
        for ((k, v) in map.entries.sortedBy { it.key }) sb.append(k).append('\t').append(escape(v)).append('\n')
        FileStorage.writeAtomic(file, sb.toString().toByteArray())
    }

    companion object {
        private val NAME = Regex("[A-Za-z0-9_.-]{1,64}")
        fun isValidName(name: String) = NAME.matches(name)
        private fun escape(v: String) = v.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")
        private fun unescape(v: String): String {
            val sb = StringBuilder(v.length)
            var i = 0
            while (i < v.length) {
                val c = v[i]
                if (c == '\\' && i + 1 < v.length) {
                    when (v[i + 1]) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); else -> sb.append(v[i + 1])
                    }
                    i += 2
                } else {
                    sb.append(c); i++
                }
            }
            return sb.toString()
        }
    }
}
