package io.github.akonan.tachyon.core.template

import java.net.URLEncoder

/**
 * String templates with `{placeholder}` and `{placeholder:filter}` segments, compiled once at
 * config load so rendering is a cheap walk over parts.
 *
 * Placeholders: `{query}`, `{clipboard}`, `{secret:NAME}`, `{selection}` (selected row title),
 * `{package}` (selected row package), `{date}` (ISO local date). Filters: `url` (form-encode),
 * `json` (JSON-string-escape without quotes), `trim`, `upper`, `lower`; e.g.
 * `{query:url}`. `{secret:NAME}` may take a filter too: `{secret:NAME:url}`.
 * Any brace not forming `{identifier...}` is literal, so JSON bodies work unescaped (there is
 * deliberately no `{{` escape: it would clash with nested JSON objects ending in `}}`). Unknown identifiers (`{bogus}`) are a validation error.
 */
class Template private constructor(val source: String, private val parts: List<Part>) {

    sealed class Part {
        class Literal(val text: String) : Part()
        class Var(val name: String, val arg: String?, val filter: String?) : Part()
    }

    /** True if rendering needs the query (keyword actions) - used to mark actions as query-taking. */
    val usesQuery: Boolean = parts.any { it is Part.Var && it.name == "query" }
    val usesClipboard: Boolean = parts.any { it is Part.Var && it.name == "clipboard" }
    val secretNames: List<String> = parts.mapNotNull { (it as? Part.Var)?.takeIf { v -> v.name == "secret" }?.arg }
    val isConstant: Boolean = parts.all { it is Part.Literal }
    private val constantText: String = if (isConstant) parts.joinToString("") { (it as Part.Literal).text } else ""

    /** Render; returns [RenderResult.Missing] if a secret is not configured on the device. */
    fun render(ctx: TemplateContext): RenderResult {
        if (isConstant) return RenderResult.Ok(constantText)
        val sb = StringBuilder(source.length + 32)
        for (p in parts) {
            when (p) {
                is Part.Literal -> sb.append(p.text)
                is Part.Var -> {
                    val raw: String = when (p.name) {
                        "query" -> ctx.query
                        "clipboard" -> ctx.clipboard() ?: ""
                        "selection" -> ctx.selection ?: ""
                        "package" -> ctx.packageName ?: ""
                        "date" -> ctx.date()
                        "secret" -> ctx.secret(p.arg!!) ?: return RenderResult.Missing("Secret \"${p.arg}\" is not set on this device")
                        else -> ""
                    }
                    sb.append(applyFilter(raw, p.filter))
                }
            }
        }
        return RenderResult.Ok(sb.toString())
    }

    /** Render ignoring missing secrets (they become empty) - for previews in the UI. */
    fun renderPreview(ctx: TemplateContext): String = when (val r = render(ctx)) {
        is RenderResult.Ok -> r.text
        is RenderResult.Missing -> source
    }

    override fun toString() = source

    sealed class RenderResult {
        data class Ok(val text: String) : RenderResult()
        data class Missing(val reason: String) : RenderResult()
    }

    companion object {
        val KNOWN_VARS = setOf("query", "clipboard", "secret", "selection", "package", "date")
        val KNOWN_FILTERS = setOf("url", "json", "trim", "upper", "lower")

        fun constant(text: String) = Template(text, listOf(Part.Literal(text)))

        /** Compile; throws [TemplateException] with a human-readable message. */
        fun compile(source: String): Template {
            val parts = ArrayList<Part>()
            val lit = StringBuilder()
            var i = 0
            while (i < source.length) {
                val c = source[i]
                if (c == '{') {
                    // Only {identifier} / {identifier:arg[:filter]} is a placeholder; any other brace
                    // is literal so JSON bodies like {"prompt": "{query:json}"} need no escaping.
                    val m = PLACEHOLDER.matchAt(source, i)
                    if (m != null) {
                        val body = m.groupValues[1]
                        val segs = body.split(':')
                        val name = segs[0]
                        if (name !in KNOWN_VARS) throw TemplateException("Unknown placeholder {$body}; known: ${KNOWN_VARS.joinToString()}")
                        val arg: String?
                        val filter: String?
                        if (name == "secret") {
                            if (segs.size < 2 || segs[1].isBlank()) throw TemplateException("{secret:NAME} needs a secret name")
                            if (!segs[1].matches(SECRET_NAME)) throw TemplateException("Invalid secret name \"${segs[1]}\" (use letters, digits, _ . -)")
                            arg = segs[1]
                            filter = segs.getOrNull(2)
                            if (segs.size > 3) throw TemplateException("Too many ':' in {$body}")
                        } else {
                            arg = null
                            filter = segs.getOrNull(1)
                            if (segs.size > 2) throw TemplateException("Too many ':' in {$body}")
                        }
                        if (filter != null && filter !in KNOWN_FILTERS) throw TemplateException("Unknown filter \"$filter\" in {$body}; known: ${KNOWN_FILTERS.joinToString()}")
                        if (lit.isNotEmpty()) { parts.add(Part.Literal(lit.toString())); lit.setLength(0) }
                        parts.add(Part.Var(name, arg, filter))
                        i = m.range.last + 1
                        continue
                    }
                }
                lit.append(c)
                i++
            }
            if (lit.isNotEmpty()) parts.add(Part.Literal(lit.toString()))
            return Template(source, parts)
        }

        val SECRET_NAME = Regex("[A-Za-z0-9_.-]+")
        private val PLACEHOLDER = Regex("\\{([A-Za-z][A-Za-z0-9]*(?::[^{}\\s\"]*)*)\\}")

        fun applyFilter(raw: String, filter: String?): String = when (filter) {
            null -> raw
            "url" -> URLEncoder.encode(raw, "UTF-8").replace("+", "%20")
            "json" -> { val q = io.github.akonan.tachyon.core.json.Json.quote(raw); q.substring(1, q.length - 1) }
            "trim" -> raw.trim()
            "upper" -> raw.uppercase()
            "lower" -> raw.lowercase()
            else -> raw
        }
    }
}

class TemplateException(message: String) : RuntimeException(message)

/** Values available when rendering. Clipboard and secrets are lazy (only read when used). */
class TemplateContext(
    val query: String = "",
    val selection: String? = null,
    val packageName: String? = null,
    private val clipboardProvider: () -> String? = { null },
    private val secretProvider: (String) -> String? = { null },
    private val dateProvider: () -> String = { java.time.LocalDate.now().toString() },
) {
    private var clipboardRead = false
    private var clipboardValue: String? = null

    fun clipboard(): String? {
        if (!clipboardRead) { clipboardValue = clipboardProvider(); clipboardRead = true }
        return clipboardValue
    }

    fun secret(name: String): String? = secretProvider(name)
    fun date(): String = dateProvider()
}
