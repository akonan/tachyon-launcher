package io.github.akonan.tachyon.platform

import io.github.akonan.tachyon.core.platform.Storage
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executor

/**
 * [Storage] backed by small files in filesDir. Reads are synchronous (only done on the io
 * thread during init). Writes are coalesced per name and done atomically (temp file + rename)
 * on [executor], so `engine.saveState()` on the main thread costs only a string build.
 */
class FileStorage(private val dir: File, private val executor: Executor) : Storage {
    private val pending = HashMap<String, String>()

    override fun read(name: String): String? = try {
        val f = File(dir, name)
        if (f.isFile) f.readText() else null
    } catch (_: Exception) {
        null
    }

    override fun write(name: String, content: String) {
        val schedule: Boolean
        synchronized(pending) {
            schedule = pending.isEmpty()
            pending[name] = content
        }
        if (schedule) executor.execute(::flush)
    }

    /** Write everything pending now (io thread). */
    fun flush() {
        val batch: Map<String, String>
        synchronized(pending) {
            batch = HashMap(pending)
            pending.clear()
        }
        for ((name, content) in batch) writeAtomic(File(dir, name), content.toByteArray())
    }

    companion object {
        fun writeAtomic(target: File, bytes: ByteArray): Boolean = try {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            tmp.renameTo(target)
        } catch (_: Exception) {
            false
        }
    }
}
