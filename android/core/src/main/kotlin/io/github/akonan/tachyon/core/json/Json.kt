package io.github.akonan.tachyon.core.json

/*
 * Tiny dependency-free JSON parser and writer.
 *
 * Why not kotlinx-serialization? The config is parsed on every cold start before the first
 * frame. kotlinx-serialization adds a runtime library (~300 KB before shrinking), a compiler
 * plugin, and class-initialisation of generated serializers for every config class; for one
 * ~5 KB document a hand-written recursive-descent parser is faster to initialise (a single
 * class, no reflection, no service loading), keeps :core free of dependencies, and lets the
 * validator report precise paths ("$.gestures.swipeLeft.package") for partially-bad configs
 * instead of failing the whole decode. See ConfigParserBench for measured cost.
 */

sealed class JsonValue {
    open val asString: String? get() = null
    open val asBoolean: Boolean? get() = null
    open val asNumber: Double? get() = null
    open val asObject: JsonObject? get() = null
    open val asArray: JsonArray? get() = null
    abstract val typeName: String
}

class JsonString(val value: String) : JsonValue() {
    override val asString get() = value
    override val typeName get() = "string"
    override fun equals(other: Any?) = other is JsonString && other.value == value
    override fun hashCode() = value.hashCode()
    override fun toString() = Json.stringify(this)
}

class JsonNumber(val value: Double) : JsonValue() {
    override val asNumber get() = value
    override val typeName get() = "number"
    override fun equals(other: Any?) = other is JsonNumber && other.value == value
    override fun hashCode() = value.hashCode()
    override fun toString() = Json.stringify(this)
}

class JsonBool private constructor(val value: Boolean) : JsonValue() {
    override val asBoolean get() = value
    override val typeName get() = "boolean"
    override fun toString() = value.toString()

    companion object {
        val TRUE = JsonBool(true)
        val FALSE = JsonBool(false)
        fun of(v: Boolean) = if (v) TRUE else FALSE
    }
}

object JsonNull : JsonValue() {
    override val typeName get() = "null"
    override fun toString() = "null"
}

class JsonObject(val members: LinkedHashMap<String, JsonValue>) : JsonValue() {
    override val asObject get() = this
    override val typeName get() = "object"
    operator fun get(key: String): JsonValue? = members[key]
    val keys: Set<String> get() = members.keys
    override fun equals(other: Any?) = other is JsonObject && other.members == members
    override fun hashCode() = members.hashCode()
    override fun toString() = Json.stringify(this)
}

class JsonArray(val items: List<JsonValue>) : JsonValue() {
    override val asArray get() = this
    override val typeName get() = "array"
    val size get() = items.size
    operator fun get(i: Int) = items[i]
    override fun equals(other: Any?) = other is JsonArray && other.items == items
    override fun hashCode() = items.hashCode()
    override fun toString() = Json.stringify(this)
}

class JsonParseException(message: String, val offset: Int, val line: Int, val column: Int) :
    RuntimeException("$message at line $line, column $column")

object Json {

    /** Parse [text]; throws [JsonParseException] with line/column on malformed input. */
    fun parse(text: String): JsonValue = Parser(text).parseDocument()

    /** Parse returning null instead of throwing. */
    fun parseOrNull(text: String): JsonValue? = try {
        parse(text)
    } catch (_: JsonParseException) {
        null
    }

    fun stringify(value: JsonValue, indent: String? = null): String {
        val sb = StringBuilder()
        write(sb, value, indent, 0)
        return sb.toString()
    }

    private fun write(sb: StringBuilder, v: JsonValue, indent: String?, depth: Int) {
        when (v) {
            is JsonString -> quote(sb, v.value)
            is JsonNumber -> {
                val d = v.value
                if (d == Math.rint(d) && !d.isInfinite() && Math.abs(d) < 1e15) sb.append(d.toLong()) else sb.append(d)
            }
            is JsonBool -> sb.append(v.value)
            JsonNull -> sb.append("null")
            is JsonArray -> {
                if (v.items.isEmpty()) { sb.append("[]"); return }
                sb.append('[')
                v.items.forEachIndexed { i, item ->
                    if (i > 0) sb.append(',')
                    newline(sb, indent, depth + 1)
                    write(sb, item, indent, depth + 1)
                }
                newline(sb, indent, depth)
                sb.append(']')
            }
            is JsonObject -> {
                if (v.members.isEmpty()) { sb.append("{}"); return }
                sb.append('{')
                var first = true
                for ((k, item) in v.members) {
                    if (!first) sb.append(',')
                    first = false
                    newline(sb, indent, depth + 1)
                    quote(sb, k)
                    sb.append(':')
                    if (indent != null) sb.append(' ')
                    write(sb, item, indent, depth + 1)
                }
                newline(sb, indent, depth)
                sb.append('}')
            }
        }
    }

    private fun newline(sb: StringBuilder, indent: String?, depth: Int) {
        if (indent == null) return
        sb.append('\n')
        repeat(depth) { sb.append(indent) }
    }

    fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (c < ' ') {
                    sb.append("\\u")
                    val h = Integer.toHexString(c.code)
                    repeat(4 - h.length) { sb.append('0') }
                    sb.append(h)
                } else sb.append(c)
            }
        }
        sb.append('"')
    }

    fun quote(s: String): String = StringBuilder(s.length + 2).also { quote(it, s) }.toString()

    private class Parser(private val s: String) {
        private var i = 0
        private var depth = 0

        fun parseDocument(): JsonValue {
            // Tolerate a UTF-8 BOM written by some editors.
            if (s.startsWith("﻿")) i = 1
            skipWs()
            val v = parseValue()
            skipWs()
            if (i < s.length) fail("Unexpected trailing character '${s[i]}'")
            return v
        }

        private fun fail(msg: String): Nothing {
            var line = 1
            var col = 1
            for (k in 0 until minOf(i, s.length)) {
                if (s[k] == '\n') { line++; col = 1 } else col++
            }
            throw JsonParseException(msg, i, line, col)
        }

        /** Whitespace plus // and /* */ comments (convenient for hand-edited config files). */
        private fun skipWs() {
            while (i < s.length) {
                val c = s[i]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                    i++
                } else if (c == '/' && i + 1 < s.length && s[i + 1] == '/') {
                    while (i < s.length && s[i] != '\n') i++
                } else if (c == '/' && i + 1 < s.length && s[i + 1] == '*') {
                    val end = s.indexOf("*/", i + 2)
                    if (end < 0) fail("Unterminated comment")
                    i = end + 2
                } else return
            }
        }

        private fun parseValue(): JsonValue {
            if (i >= s.length) fail("Unexpected end of input")
            return when (val c = s[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonString(parseString())
                't' -> literal("true", JsonBool.TRUE)
                'f' -> literal("false", JsonBool.FALSE)
                'n' -> literal("null", JsonNull)
                else -> if (c == '-' || c in '0'..'9') parseNumber() else fail("Unexpected character '$c'")
            }
        }

        private fun literal(word: String, v: JsonValue): JsonValue {
            if (!s.startsWith(word, i)) fail("Invalid literal")
            i += word.length
            return v
        }

        private fun enter() {
            if (++depth > 64) fail("Nesting too deep")
        }

        private fun parseObject(): JsonObject {
            enter()
            i++ // {
            val map = LinkedHashMap<String, JsonValue>()
            skipWs()
            if (i < s.length && s[i] == '}') { i++; depth--; return JsonObject(map) }
            while (true) {
                skipWs()
                if (i >= s.length || s[i] != '"') {
                    // allow trailing comma before }
                    if (i < s.length && s[i] == '}' && map.isNotEmpty()) { i++; break }
                    fail("Expected string key")
                }
                val key = parseString()
                skipWs()
                if (i >= s.length || s[i] != ':') fail("Expected ':' after key \"$key\"")
                i++
                skipWs()
                if (map.containsKey(key)) fail("Duplicate key \"$key\"")
                map[key] = parseValue()
                skipWs()
                if (i >= s.length) fail("Unterminated object")
                when (s[i]) {
                    ',' -> i++
                    '}' -> { i++; break }
                    else -> fail("Expected ',' or '}'")
                }
            }
            depth--
            return JsonObject(map)
        }

        private fun parseArray(): JsonArray {
            enter()
            i++ // [
            val list = ArrayList<JsonValue>()
            skipWs()
            if (i < s.length && s[i] == ']') { i++; depth--; return JsonArray(list) }
            while (true) {
                skipWs()
                if (i < s.length && s[i] == ']' && list.isNotEmpty()) { i++; break } // trailing comma
                list.add(parseValue())
                skipWs()
                if (i >= s.length) fail("Unterminated array")
                when (s[i]) {
                    ',' -> i++
                    ']' -> { i++; break }
                    else -> fail("Expected ',' or ']'")
                }
            }
            depth--
            return JsonArray(list)
        }

        private fun parseString(): String {
            i++ // opening quote
            val start = i
            // fast path: no escapes
            while (i < s.length) {
                val c = s[i]
                if (c == '"') { val r = s.substring(start, i); i++; return r }
                if (c == '\\') break
                if (c < ' ') fail("Control character in string")
                i++
            }
            val sb = StringBuilder(i - start + 16).append(s, start, i)
            while (i < s.length) {
                val c = s[i++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        if (i >= s.length) fail("Unterminated escape")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) fail("Bad unicode escape")
                                var code = 0
                                for (k in 0 until 4) {
                                    val h = Character.digit(s[i + k], 16)
                                    if (h < 0) fail("Bad unicode escape")
                                    code = code * 16 + h
                                }
                                i += 4
                                sb.append(code.toChar())
                            }
                            else -> { i--; fail("Invalid escape '\\$e'") }
                        }
                    }
                    c < ' ' -> { i--; fail("Control character in string") }
                    else -> sb.append(c)
                }
            }
            fail("Unterminated string")
        }

        private fun parseNumber(): JsonNumber {
            val start = i
            if (s[i] == '-') i++
            if (i >= s.length || s[i] !in '0'..'9') fail("Invalid number")
            while (i < s.length && s[i] in '0'..'9') i++
            if (i < s.length && s[i] == '.') {
                i++
                if (i >= s.length || s[i] !in '0'..'9') fail("Invalid number")
                while (i < s.length && s[i] in '0'..'9') i++
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                if (i >= s.length || s[i] !in '0'..'9') fail("Invalid number")
                while (i < s.length && s[i] in '0'..'9') i++
            }
            return JsonNumber(s.substring(start, i).toDouble())
        }
    }
}

/* Convenience builders for writing JSON from code/tests. */
fun jsonObject(vararg pairs: Pair<String, JsonValue>) = JsonObject(linkedMapOf(*pairs))
fun jsonArray(vararg items: JsonValue) = JsonArray(items.toList())
val String.json get() = JsonString(this)
val Number.json get() = JsonNumber(this.toDouble())
val Boolean.json get() = JsonBool.of(this)
