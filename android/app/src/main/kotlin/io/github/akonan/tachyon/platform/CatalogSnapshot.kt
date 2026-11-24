package io.github.akonan.tachyon.platform

import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * The persisted app/shortcut list (`filesDir/catalog.bin`), so a cold start can build the
 * search index and resolve Home pins without asking PackageManager anything. The live list is
 * reconciled in the background after the first frame; the index is only rebuilt if it changed.
 *
 * [AppRecord.sourceKey] (apk path, which changes on every update) lets the live refresh reuse
 * cached labels instead of calling the expensive `LauncherActivityInfo.getLabel()`.
 * Pure JVM (no android.*) so it is unit tested on the host.
 */
data class AppRecord(val app: AppEntry, val sourceKey: String)

data class CatalogSnapshot(
    val localeTag: String,
    val apps: List<AppRecord>,
    val shortcuts: List<ShortcutEntry>,
) {
    val appEntries: List<AppEntry> get() = apps.map { it.app }

    fun encode(): ByteArray {
        val bytes = ByteArrayOutputStream(8 * 1024)
        DataOutputStream(BufferedOutputStream(bytes)).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeUTF(localeTag)
            out.writeInt(apps.size)
            for (r in apps) {
                out.writeUTF(r.app.packageName)
                out.writeUTF(r.app.activityName)
                out.writeUTF(r.app.label)
                out.writeLong(r.app.userSerial)
                out.writeUTF(r.sourceKey)
            }
            out.writeInt(shortcuts.size)
            for (s in shortcuts) {
                out.writeUTF(s.packageName)
                out.writeUTF(s.shortcutId)
                out.writeUTF(s.shortLabel)
                out.writeBoolean(s.longLabel != null)
                if (s.longLabel != null) out.writeUTF(s.longLabel)
                out.writeLong(s.userSerial)
            }
        }
        return bytes.toByteArray()
    }

    companion object {
        const val MAGIC = 0x50414C4D // "PALM"
        const val VERSION = 1
        const val FILE = "catalog.bin"
        private const val MAX_ITEMS = 100_000

        /** Returns null for a missing, foreign, old-version or corrupt file (never throws). */
        fun decode(input: InputStream): CatalogSnapshot? = try {
            DataInputStream(BufferedInputStream(input, 16 * 1024)).use { inp ->
                if (inp.readInt() != MAGIC || inp.readInt() != VERSION) return null
                val locale = inp.readUTF()
                val nApps = inp.readInt()
                if (nApps < 0 || nApps > MAX_ITEMS) return null
                val apps = ArrayList<AppRecord>(nApps)
                repeat(nApps) {
                    val pkg = inp.readUTF(); val act = inp.readUTF(); val label = inp.readUTF()
                    val serial = inp.readLong(); val key = inp.readUTF()
                    apps.add(AppRecord(AppEntry(pkg, act, label, serial), key))
                }
                val nSc = inp.readInt()
                if (nSc < 0 || nSc > MAX_ITEMS) return null
                val shortcuts = ArrayList<ShortcutEntry>(nSc)
                repeat(nSc) {
                    val pkg = inp.readUTF(); val id = inp.readUTF(); val short = inp.readUTF()
                    val long = if (inp.readBoolean()) inp.readUTF() else null
                    shortcuts.add(ShortcutEntry(pkg, id, short, long, inp.readLong()))
                }
                CatalogSnapshot(locale, apps, shortcuts)
            }
        } catch (_: Exception) {
            null
        }

        fun read(file: File): CatalogSnapshot? = if (!file.isFile) null else try {
            decode(FileInputStream(file))
        } catch (_: Exception) {
            null
        }

        fun write(file: File, snapshot: CatalogSnapshot): Boolean = FileStorage.writeAtomic(file, snapshot.encode())
    }
}
