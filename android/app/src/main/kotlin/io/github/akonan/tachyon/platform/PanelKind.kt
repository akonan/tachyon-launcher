package io.github.akonan.tachyon.platform

import android.os.Build
import io.github.akonan.tachyon.core.config.Panel

/**
 * Resolves `eink.panel`. "auto" is e-ink on Onyx/Boox hardware (the Palma) and LCD everywhere
 * else; [Build] fields are plain constants, so this costs nothing at start.
 *
 * On an e-ink panel the launcher never does the two things that are only right on an LCD: the
 * keyboard without its slide-in (LauncherActivity.showImeInstant: one more launcher frame with
 * the same pixels) and the wallpaper-style HOME transition (FLAG_SHOW_WALLPAPER).
 */
object PanelKind {
    private val onyxDevice: Boolean by lazy(LazyThreadSafetyMode.NONE) { isOnyx(Build.MANUFACTURER, Build.BRAND) }

    fun isEink(panel: Panel): Boolean = when (panel) {
        Panel.EINK -> true
        Panel.LCD -> false
        Panel.AUTO -> onyxDevice
    }

    /** Pure, for the unit test: Onyx ships as manufacturer "ONYX" with brand "Onyx" or "BOOX". */
    fun isOnyx(manufacturer: String?, brand: String?): Boolean {
        val m = manufacturer.orEmpty()
        val b = brand.orEmpty()
        return m.contains("onyx", true) || b.contains("onyx", true) || b.contains("boox", true) || m.contains("boox", true)
    }
}
