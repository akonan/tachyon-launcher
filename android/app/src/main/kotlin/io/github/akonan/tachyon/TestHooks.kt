package io.github.akonan.tachyon

import io.github.akonan.tachyon.core.platform.ActionExecutor

/**
 * Seams for instrumented tests (androidTest). Production code never sets these; they cost one
 * null check at activity creation.
 */
object TestHooks {
    /** Wraps the Android executor, e.g. to record or intercept app launches in tests. */
    @Volatile
    var wrapExecutor: ((ActionExecutor) -> ActionExecutor)? = null

    /** Stands in for the bundled default-config.json (tests use the example config in fixtures/). */
    @Volatile @JvmField var defaultConfig: String? = null

    /** Record who caused each launcher draw into [drawCauses] (as traces do with tachyon.drawCause). */
    @JvmField var recordDrawCauses = false
    @JvmField val drawCauses = ArrayList<String>()

    /** Replaces the lock-screen sink (Onyx broadcast / file only), e.g. with a recorder. */
    @Volatile @JvmField var lockSink: io.github.akonan.tachyon.platform.LockScreen.Sink? = null
    /** Skip the direct Pictures/ write so the MediaStore fallback runs. */
    @Volatile @JvmField var lockForceFallback = false
    /** Stands in for Boox's /system/media/standby-1.png (absent on the emulator) in restore tests. */
    @Volatile @JvmField var lockBooxDefault: String? = null
}
