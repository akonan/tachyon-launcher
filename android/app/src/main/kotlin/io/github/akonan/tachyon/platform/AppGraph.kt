package io.github.akonan.tachyon.platform

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Process-wide singletons, created lazily (there is deliberately no Application subclass).
 * - [io]: the one background thread for disk work, snapshot/app-list loading and index builds.
 * - [net]: a separate thread so a slow webhook never delays disk or index work.
 * - [bgHandler]: Handler on the io-like looper for LauncherApps callbacks (debounced).
 */
object AppGraph {
    @Volatile private var ctx: Context? = null

    val main: Handler by lazy { Handler(Looper.getMainLooper()) }

    val io: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { r -> Thread(r, "tachyon-io").apply { priority = Thread.NORM_PRIORITY } }
    }

    val net: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { r -> Thread(r, "tachyon-net").apply { isDaemon = true } }
    }

    val bgHandler: Handler by lazy {
        val t = HandlerThread("tachyon-callbacks")
        t.start()
        Handler(t.looper)
    }

    fun init(context: Context) {
        if (ctx == null) ctx = context.applicationContext
    }

    val storage: FileStorage by lazy { FileStorage(requireNotNull(ctx).filesDir, io) }
    val secrets: SecretFile by lazy { SecretFile(requireNotNull(ctx).noBackupFilesDir) }
}
