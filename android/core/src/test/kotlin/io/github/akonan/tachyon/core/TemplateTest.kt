package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.template.Template
import io.github.akonan.tachyon.core.template.TemplateContext
import io.github.akonan.tachyon.core.template.TemplateException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TemplateTest {
    private val ctx = TemplateContext(
        query = "fix the bug & \"ship\"",
        selection = "Obsidian",
        packageName = "md.obsidian",
        clipboardProvider = { "clip text" },
        secretProvider = { mapOf("token" to "s3cr3t")[it] },
        dateProvider = { "2026-11-12" },
    )

    private fun render(t: String) = (Template.compile(t).render(ctx) as Template.RenderResult.Ok).text

    @Test
    fun placeholdersAndFilters() {
        assertEquals("https://x/?q=fix%20the%20bug%20%26%20%22ship%22", render("https://x/?q={query:url}"))
        assertEquals("""{"p":"fix the bug & \"ship\""}""", render("""{"p":"{query:json}"}"""))
        assertEquals("CLIP TEXT", render("{clipboard:upper}"))
        assertEquals("Bearer s3cr3t", render("Bearer {secret:token}"))
        assertEquals("Obsidian md.obsidian 2026-11-12", render("{selection} {package} {date}"))
    }

    @Test
    fun nonPlaceholderBracesAreLiteral() {
        assertEquals("""{"p": "fix the bug & \"ship\"", "n": {}}""", render("""{"p": "{query:json}", "n": {}}"""))
        assertEquals("a}b {query", render("a}b {query"))
    }

    @Test
    fun missingSecretIsReportedNotEmpty() {
        val r = Template.compile("{secret:nope}").render(ctx)
        assertTrue(r is Template.RenderResult.Missing)
        assertTrue((r as Template.RenderResult.Missing).reason.contains("nope"))
    }

    @Test
    fun metadata() {
        val t = Template.compile("{secret:a} {query} {secret:b:url}")
        assertTrue(t.usesQuery)
        assertFalse(t.usesClipboard)
        assertEquals(listOf("a", "b"), t.secretNames)
        assertTrue(Template.compile("plain").isConstant)
    }

    @Test
    fun clipboardReadLazilyOnce() {
        var reads = 0
        val c = TemplateContext(clipboardProvider = { reads++; "x" })
        Template.compile("no clipboard").render(c)
        assertEquals(0, reads)
        Template.compile("{clipboard}{clipboard}").render(c)
        assertEquals(1, reads)
    }

    @Test
    fun compileErrors() {
        listOf("{nope}", "{query:bogus}", "{secret:}", "{secret:bad!}", "{query:url:x}").forEach {
            assertThrows<TemplateException>(it) { Template.compile(it) }
        }
    }
}
