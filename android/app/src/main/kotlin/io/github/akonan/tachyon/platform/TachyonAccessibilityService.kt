package io.github.akonan.tachyon.platform

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import io.github.akonan.tachyon.core.action.ActionResult

/**
 * Optional accessibility service used only for global actions (lock screen, notification
 * shade, quick settings, recents). It subscribes to no events and reads no window content.
 * The owner enables it once in Settings > Accessibility; until then those commands report
 * Unsupported and are skipped gracefully.
 */
class TachyonAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: TachyonAccessibilityService? = null

        /** Perform a global action, or null when the service is not enabled. */
        fun global(action: Int): ActionResult? {
            val s = instance ?: return null
            return if (s.performGlobalAction(action)) ActionResult.Ok() else ActionResult.Error("The system refused that action")
        }
    }
}
