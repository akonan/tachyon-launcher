package io.github.akonan.tachyon.platform

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves exactly one file, the user override `config.json`, to an editor app ("Edit config").
 * A tiny stand-in for androidx FileProvider (no support library): not exported, reachable only
 * through a per-intent URI grant, read-write so the editor can save in place.
 */
class ConfigFileProvider : ContentProvider() {

    /**
     * Runs at process start, before any activity exists: the earliest point for [Preload] (there
     * is deliberately no Application subclass). Two thread starts; the provider itself needs nothing.
     */
    override fun onCreate(): Boolean {
        context?.let { Preload.start(it) }
        return true
    }

    private fun file(uri: Uri): File {
        if (uri.lastPathSegment != NAME) throw FileNotFoundException(uri.toString())
        val dir = context?.getExternalFilesDir(null) ?: throw FileNotFoundException("no external files dir")
        return File(dir, NAME)
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode))

    override fun getType(uri: Uri) = "application/json"

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val f = file(uri)
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val c = MatrixCursor(cols, 1)
        c.addRow(cols.map<String, Any?> { if (it == OpenableColumns.SIZE) f.length() else if (it == OpenableColumns.DISPLAY_NAME) NAME else null }.toTypedArray())
        return c
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        const val NAME = "config.json"
        /** The authority follows the application id, so a side-by-side `lab` build has its own. */
        fun uri(context: android.content.Context): Uri = Uri.parse("content://${context.packageName}.config/$NAME")
    }
}
