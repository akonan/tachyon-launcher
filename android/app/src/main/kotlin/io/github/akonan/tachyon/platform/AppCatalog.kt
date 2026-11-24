package io.github.akonan.tachyon.platform

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Process
import android.os.SystemClock
import android.os.Trace
import android.os.UserHandle
import android.os.UserManager
import io.github.akonan.tachyon.Perf
import io.github.akonan.tachyon.core.platform.AppEntry
import io.github.akonan.tachyon.core.platform.ShortcutEntry
import java.io.File
import java.util.Locale

/**
 * Live app + shortcut list from LauncherApps. Every method here runs on a background thread;
 * nothing touches PackageManager/LauncherApps on the main thread. No icons are ever loaded.
 */
class AppCatalog(context: Context) {
    private val ctx = context.applicationContext
    private val launcherApps = ctx.getSystemService(LauncherApps::class.java)
    private val userManager = ctx.getSystemService(UserManager::class.java)
    /** Lazy: getFilesDir() touches the disk, so it is first resolved on the io thread. */
    val snapshotFile by lazy { File(ctx.filesDir, CatalogSnapshot.FILE) }

    /** Last known catalog (from the snapshot or a live query). Only touched on the io thread. */
    var current: CatalogSnapshot? = null

    fun readSnapshot(): CatalogSnapshot? {
        Trace.beginSection(Perf.SNAPSHOT_LOAD)
        try {
            return CatalogSnapshot.read(snapshotFile).also { current = it }
        } finally {
            Trace.endSection()
        }
    }

    /**
     * Query LauncherApps, reusing labels whose apk path did not change. Returns the new catalog
     * or null when it is identical to [current] (so the caller can skip the index rebuild).
     */
    fun refresh(forceLabels: Boolean = false): CatalogSnapshot? {
        Trace.beginSection(Perf.APPS_QUERY)
        val t0 = SystemClock.uptimeMillis()
        try {
            val locale = Locale.getDefault().toLanguageTag()
            val prev = current
            val labelCache = HashMap<String, AppRecord>()
            if (prev != null && prev.localeTag == locale && !forceLabels) {
                for (r in prev.apps) labelCache[r.app.packageName + "/" + r.app.activityName + "@" + r.app.userSerial] = r
            }
            val records = ArrayList<AppRecord>(prev?.apps?.size ?: 128)
            val profiles: List<UserHandle> = try {
                launcherApps.profiles
            } catch (_: Exception) {
                listOf(Process.myUserHandle())
            }
            for (user in profiles) {
                val serial = if (user == Process.myUserHandle()) 0L else userManager.getSerialNumberForUser(user)
                val list = try {
                    launcherApps.getActivityList(null, user)
                } catch (_: Exception) {
                    continue
                }
                for (info in list) {
                    val cn = info.componentName
                    val ai = info.applicationInfo
                    val key = (ai.sourceDir ?: "") + "#" + ai.enabled
                    val cached = labelCache[cn.packageName + "/" + cn.className + "@" + serial]
                    val label = if (cached != null && cached.sourceKey == key) {
                        cached.app.label
                    } else {
                        info.label?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: cn.packageName
                    }
                    records.add(AppRecord(AppEntry(cn.packageName, cn.className, label, serial), key))
                }
            }
            records.sortWith(compareBy({ it.app.label.lowercase(Locale.ROOT) }, { it.app.packageName }, { it.app.activityName }))
            val shortcuts = loadShortcuts(profiles)
            val next = CatalogSnapshot(locale, records, shortcuts)
            Perf.lastAppsQueryMs = SystemClock.uptimeMillis() - t0
            if (prev != null && prev == next) return null
            current = next
            CatalogSnapshot.write(snapshotFile, next)
            return next
        } finally {
            Trace.endSection()
        }
    }

    /** True when we may read other apps' shortcuts (only while we are the default HOME). */
    fun hasShortcutAccess(): Boolean = try {
        launcherApps.hasShortcutHostPermission()
    } catch (_: Exception) {
        false
    }

    /** Replace the set of [packageName]'s shortcuts that are pinned to Home (see LauncherApps.pinShortcuts). */
    fun pinShortcuts(packageName: String, ids: List<String>) {
        if (!hasShortcutAccess()) return
        try {
            launcherApps.pinShortcuts(packageName, ids, Process.myUserHandle())
        } catch (_: Exception) {
            // App uninstalled or HOME role lost meanwhile: the pin row still shows and reports on tap.
        }
    }

    private fun loadShortcuts(profiles: List<UserHandle>): List<ShortcutEntry> {
        if (!hasShortcutAccess()) return emptyList()
        val out = ArrayList<ShortcutEntry>()
        val q = LauncherApps.ShortcutQuery().setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
        )
        for (user in profiles) {
            val serial = if (user == Process.myUserHandle()) 0L else userManager.getSerialNumberForUser(user)
            val list: List<ShortcutInfo> = try {
                launcherApps.getShortcuts(q, user) ?: emptyList()
            } catch (_: SecurityException) {
                return emptyList() // lost default-HOME status meanwhile: fall back quietly
            } catch (_: Exception) {
                emptyList()
            }
            val sorted = list.filter { it.isEnabled }.sortedWith(compareBy({ it.`package` }, { it.rank }, { it.id }))
            val seen = HashSet<String>()
            for (s in sorted) {
                if (!seen.add(s.`package` + "/" + s.id)) continue
                val short = s.shortLabel?.toString()?.trim().orEmpty()
                if (short.isEmpty()) continue
                out.add(ShortcutEntry(s.`package`, s.id, short, s.longLabel?.toString()?.trim(), serial))
            }
        }
        return out
    }

    // ------------------------------------------------------------------ change callbacks

    private var callback: LauncherApps.Callback? = null

    /** Register for package/shortcut changes; [onChange] is called (debounced) on [handler]. */
    fun register(handler: Handler, onChange: () -> Unit) {
        if (callback != null) return
        val debounced = Runnable(onChange)
        fun poke() {
            handler.removeCallbacks(debounced)
            handler.postDelayed(debounced, 400)
        }
        val cb = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = poke()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = poke()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = poke()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = poke()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = poke()
            override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) = poke()
        }
        try {
            launcherApps.registerCallback(cb, handler)
            callback = cb
        } catch (_: Exception) {
        }
    }

    fun unregister() {
        callback?.let { runCatching { launcherApps.unregisterCallback(it) } }
        callback = null
    }

    fun userForSerial(serial: Long): UserHandle? =
        if (serial == 0L) Process.myUserHandle() else runCatching { userManager.getUserForSerialNumber(serial) }.getOrNull()
}
