package io.github.akonan.tachyon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SecretCommandTest {
    @Test fun notASecretCommand() {
        assertNull(SecretCommand.parse("secrets manager"))
        assertNull(SecretCommand.parse("obsidian"))
    }

    @Test fun setMasksOnlyTheValue() {
        val q = "secret set agent_token abc def"
        val c = SecretCommand.parse(q)!!
        assertEquals("SAVE", c.verb)
        assertEquals("abc def", q.substring(c.maskFrom))
        val lead = "  secret set x 1"
        assertEquals("1", lead.substring(SecretCommand.parse(lead)!!.maskFrom))
    }

    @Test fun setWithoutValueMasksNothing() {
        assertEquals(-1, SecretCommand.parse("secret set agent_url")!!.maskFrom)
    }

    @Test fun removeAndList() {
        assertEquals("REMOVE", SecretCommand.parse("secret rm agent_url")!!.verb)
        assertEquals("SHOW", SecretCommand.parse("secret")!!.verb)
        assertEquals("SHOW", SecretCommand.parse("secret list")!!.verb)
    }
}
