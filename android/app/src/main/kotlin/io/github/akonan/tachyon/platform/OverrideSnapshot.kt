package io.github.akonan.tachyon.platform

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * The user's config.json (external files dir) as last seen, kept in internal storage so a cold
 * start never waits for external storage (slow, or not yet mounted right after boot). The
 * external file is compared after the first frame, and on every explicit reload (`> Reload
 * config`, the adb RELOAD_CONFIG broadcast, in-app config edits), which refresh the snapshot.
 */
object OverrideSnapshot {
    private const val FILE = "config-override.snapshot"
    private const val NONE = "#tachyon:none\n"
    private const val SOME = "#tachyon:some\n"

    fun externalFile(ctx: Context): File? = ctx.getExternalFilesDir(null)?.let { File(it, "config.json") }

    /**
     * What external storage says about config.json. [UNKNOWN] (storage not mounted yet, no
     * external files dir, or an I/O error) must never be taken for "no config.json": that would
     * drop the user's config until the next reload.
     */
    class External private constructor(val known: Boolean, val text: String?) {
        companion object {
            val UNKNOWN = External(false, null)
            val ABSENT = External(true, null)
            fun of(text: String) = External(true, text)
        }
    }

    /** Read the external config.json. Touches external storage (io thread). */
    fun readExternalState(ctx: Context): External = try {
        val dir = ctx.getExternalFilesDir(null)
        if (dir == null || Environment.getExternalStorageState(dir) != Environment.MEDIA_MOUNTED) {
            External.UNKNOWN
        } else {
            val f = File(dir, "config.json")
            if (f.isFile) External.of(f.readText()) else External.ABSENT
        }
    } catch (_: Exception) {
        External.UNKNOWN
    }

    /** The external config.json text, or null (missing or unreadable). Touches external storage. */
    fun readExternal(ctx: Context): String? = readExternalState(ctx).text

    /**
     * Cold start: the snapshot. No snapshot yet (first start, cleared data): read the external
     * file once and snapshot it.
     */
    fun read(ctx: Context): String? {
        val snap = File(ctx.filesDir, FILE)
        return try {
            if (snap.isFile) {
                val t = snap.readText()
                if (t.startsWith(NONE)) null else t.removePrefix(SOME)
            } else {
                // Snapshot only a definite answer; UNKNOWN starts on defaults and the check after
                // the first frame (or the next start) retries.
                val ext = readExternalState(ctx)
                if (ext.known) write(ctx, ext.text)
                ext.text
            }
        } catch (_: Exception) {
            readExternal(ctx)
        }
    }

    fun write(ctx: Context, text: String?) {
        FileStorage.writeAtomic(File(ctx.filesDir, FILE), (if (text == null) NONE else SOME + text).toByteArray())
    }

}
