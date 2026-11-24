package io.github.akonan.tachyon.platform

import io.github.akonan.tachyon.core.config.Panel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelKindTest {
    @Test fun onyxHardwareIsEink() {
        assertTrue(PanelKind.isOnyx("ONYX", "Onyx"))
        assertTrue(PanelKind.isOnyx("ONYX", "BOOX"))
        assertTrue(PanelKind.isOnyx("onyx", null))
        assertFalse(PanelKind.isOnyx("Google", "google"))
        assertFalse(PanelKind.isOnyx(null, null))
    }

    @Test fun configOverridesDetection() {
        assertTrue(PanelKind.isEink(Panel.EINK))
        assertFalse(PanelKind.isEink(Panel.LCD))
    }
}
