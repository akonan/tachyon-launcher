package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.json.Json
import io.github.akonan.tachyon.core.json.JsonArray
import io.github.akonan.tachyon.core.json.JsonNull
import io.github.akonan.tachyon.core.json.JsonObject
import io.github.akonan.tachyon.core.json.JsonParseException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class JsonTest {
    @Test
    fun parsesAllTypes() {
        val v = Json.parse("""{"a":1,"b":-2.5e2,"c":"x\"y\u00e9\n","d":[true,false,null],"e":{}}""") as JsonObject
        assertEquals(1.0, v["a"]!!.asNumber)
        assertEquals(-250.0, v["b"]!!.asNumber)
        assertEquals("x\"yé\n", v["c"]!!.asString)
        val d = v["d"] as JsonArray
        assertEquals(true, d[0].asBoolean); assertEquals(false, d[1].asBoolean); assertEquals(JsonNull, d[2])
        assertTrue((v["e"] as JsonObject).members.isEmpty())
    }

    @Test
    fun commentsTrailingCommasAndBom() {
        val v = Json.parse("\uFEFF{ // c\n \"a\": [1,2,], /* x */ \"b\": 2, }") as JsonObject
        assertEquals(2, (v["a"] as JsonArray).size)
    }

    @Test
    fun roundTrip() {
        val text = """{"a":[1,2.5,"s",true,null],"b":{"c":"\n\t\""}}"""
        assertEquals(text, Json.stringify(Json.parse(text)))
        assertEquals(Json.parse(text), Json.parse(Json.stringify(Json.parse(text), "  ")))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "{", "{\"a\"}", "[1 2]", "{\"a\":1}x", "tru", "\"abc", "{\"a\":1,\"a\":2}", "01x", "[-]", "\"\\q\""])
    fun rejectsMalformed(text: String) {
        assertThrows<JsonParseException> { Json.parse(text) }
        assertNull(Json.parseOrNull(text))
    }

    @Test
    fun errorHasLineAndColumn() {
        val e = assertThrows<JsonParseException> { Json.parse("{\n  \"a\": ?\n}") }
        assertEquals(2, e.line)
        assertEquals(8, e.column)
    }

    @Test
    fun deepNestingRejectedNotStackOverflow() {
        assertThrows<JsonParseException> { Json.parse("[".repeat(10_000)) }
    }
}
