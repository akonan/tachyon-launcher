package io.github.akonan.tachyon.platform

import android.content.Context
import android.os.Process
import android.os.Trace
import androidx.profileinstaller.ProfileInstaller
import java.io.File

/**
 * Installs the bundled Baseline Profile once per versionCode, after the first frame, on the io
 * thread at background priority. This is what ProfileInstaller's androidx.startup initializer
 * would do, minus its ContentProvider at process start (removed in the manifest for cold start).
 * ART then compiles with it during background dexopt (or `cmd package compile -m speed-profile`).
 */
object ProfileWriter {
    fun writeOnce(context: Context) {
        val tid = Process.myTid()
        val prio = Process.getThreadPriority(tid)
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        Trace.beginSection("tachyon.profileWrite")
        try {
            val app = context.applicationContext
            val version = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
            val marker = File(app.filesDir, "profile-installed.txt")
            val stamp = "$version ${app.applicationInfo.sourceDir}"
            if (marker.isFile && marker.readText() == stamp) return
            ProfileInstaller.writeProfile(app)
            FileStorage.writeAtomic(marker, stamp.toByteArray())
        } catch (_: Throwable) {
            // Best effort: the launcher works the same without a profile, only slower until dexopt.
        } finally {
            Trace.endSection()
            Process.setThreadPriority(prio)
        }
    }
}
