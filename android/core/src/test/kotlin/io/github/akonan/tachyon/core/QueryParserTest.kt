package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.config.JumpTarget
import io.github.akonan.tachyon.core.search.ItemKind
import io.github.akonan.tachyon.core.search.ParsedQuery.Type
import io.github.akonan.tachyon.core.search.QueryParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QueryParserTest {
    private val p = QueryParser(
        linkedMapOf(">" to JumpTarget.COMMANDS, "mode" to JumpTarget.MODES, "dash" to JumpTarget.DASHBOARD),
        setOf("agent", "g", "calc"),
    )

    @Test
    fun classification() {
        assertEquals(Type.EMPTY, p.parse("   ").type)
        assertEquals(Type.TEXT, p.parse("obsidian").type)
        p.parse(">  refresh").let { assertEquals(Type.COMMANDS, it.type); assertEquals("refresh", it.text); assertEquals(ItemKind.COMMAND.bit, it.kindMask) }
        assertEquals(Type.COMMANDS, p.parse(">").type)
        assertEquals(Type.MODES, p.parse("mode").type)
        p.parse("Mode even").let { assertEquals(Type.MODES, it.type); assertEquals("even", it.text) }
        assertEquals(Type.TEXT, p.parse("modern").type)
        assertEquals(Type.DASHBOARD, p.parse("dash").type)
        assertEquals(Type.TEXT, p.parse("dashlane").type)
        p.parse("agent fix the bug").let {
            assertEquals(Type.KEYWORD, it.type); assertEquals("agent", it.keyword); assertEquals("fix the bug", it.argument)
        }
        p.parse("G  cats  ").let { assertEquals(Type.KEYWORD, it.type); assertEquals("cats", it.argument) }
        p.parse("g ").let { assertEquals(Type.KEYWORD, it.type); assertEquals("", it.argument) }
        assertEquals(Type.TEXT, p.parse("agent").type)
        assertEquals(Type.TEXT, p.parse("agentx y").type)
        p.parse("2*(3+4)").let { assertEquals(Type.CALC, it.type); assertEquals("2*(3+4)", it.expression) }
        p.parse("= 1+").let { assertEquals(Type.CALC, it.type); assertEquals("1+", it.expression) }
        assertEquals(Type.TEXT, p.parse("t3").type)
    }

    @Test
    fun calculatorCanBeDisabled() {
        assertEquals(Type.TEXT, QueryParser(emptyMap(), emptySet(), calculator = false).parse("1+1").type)
    }
}
