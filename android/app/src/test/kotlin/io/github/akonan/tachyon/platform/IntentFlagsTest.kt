package io.github.akonan.tachyon.platform

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntentFlagsTest {
    @Test fun spellings() {
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP, IntentFlags.parse("FLAG_ACTIVITY_CLEAR_TOP"))
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP, IntentFlags.parse("CLEAR_TOP"))
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP, IntentFlags.parse("clearTop"))
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, IntentFlags.parse("FLAG_GRANT_READ_URI_PERMISSION"))
        assertEquals(268435456, IntentFlags.parse("268435456"))
        assertNull(IntentFlags.parse("NOT_A_FLAG"))
    }
}
