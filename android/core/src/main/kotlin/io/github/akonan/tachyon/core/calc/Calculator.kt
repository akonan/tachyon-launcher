package io.github.akonan.tachyon.core.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Recursive-descent arithmetic evaluator. Never throws: any syntax or math error yields null.
 *
 * Grammar (lowest to highest precedence):
 * ```
 * expr    := term (('+' | '-') term)*
 * term    := unary (('*' | '/' | '%' | implicit) unary)*      // implicit: 2(3), 2pi, (1)(2)
 * unary   := ('-' | '+') unary | power
 * power   := postfix ('^' unary)?                              // right-assoc, -2^2 = -4
 * postfix := primary ('!' | '%')*                              // '%' postfix = percent (x/100)
 * primary := number | constant | func '(' args ')' | '(' expr ')'
 * ```
 * `%` is *modulo* when followed by an operand and *percent* otherwise ("50%" = 0.5,
 * "10 % 3" = 1). `**` is accepted for `^`, `×`/`÷`/`−` are accepted for * / -, `√` for sqrt.
 * Trigonometry uses radians. Functions: sqrt cbrt abs round floor ceil sin cos tan asin acos
 * atan sinh cosh tanh exp ln log (base 10, or log(x, base)) log2 min max pow hypot.
 * Constants: pi, π, e, tau, phi.
 */
object Calculator {
    /** round(x, n): |n| above this is rejected (a double has ~17 significant digits anyway). */
    const val MAX_ROUND_DIGITS = 20.0

    /** Evaluate; null on any error or non-finite result. */
    fun evaluate(expression: String): Double? {
        if (expression.isEmpty() || expression.length > 512) return null
        return try {
            val p = Parser(expression)
            val v = p.parseAll()
            if (v.isNaN() || v.isInfinite()) null else v
        } catch (_: CalcError) {
            null
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        } catch (_: StackOverflowError) {
            null
        } catch (_: OutOfMemoryError) {
            null // defensive: every function is bounded, but this runs on the main thread per keystroke
        }
    }

    /**
     * Cheap pre-check used on every keystroke before trying a full evaluation: does the text
     * look like math (contains a digit or constant, plus an operator/function/paren) and only
     * contain characters the evaluator understands?
     */
    fun looksLikeExpression(text: String): Boolean {
        if (text.isEmpty() || text.length > 512) return false
        var hasDigit = false
        var hasOperator = false
        var hasLetter = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c in '0'..'9' -> hasDigit = true
                c == '.' || c == ' ' || c == ',' -> Unit
                c == '+' || c == '*' || c == '/' || c == '^' || c == '%' || c == '!' ||
                    c == '(' || c == ')' || c == '×' || c == '÷' || c == '−' || c == '√' -> hasOperator = true
                c == '-' -> if (i > 0) hasOperator = true
                c in 'a'..'z' || c in 'A'..'Z' || c == 'π' -> hasLetter = true
                else -> return false
            }
            i++
        }
        if (!hasDigit && !hasLetter) return false
        if (!hasOperator) return false
        if (hasLetter) {
            // every alphabetic run must be a known function or constant
            var k = 0
            while (k < text.length) {
                val c = text[k]
                if (c.isLetter() && c != 'π') {
                    val start = k
                    while (k < text.length && text[k].isLetterOrDigit() && text[k] != 'π') k++
                    val word = text.substring(start, k).lowercase()
                    if (word !in FUNCTIONS && word !in CONSTANTS && !isExponentWord(text, start, word)) return false
                } else k++
            }
        }
        return true
    }

    // "1e5" splits as "1" then "e5" in the letter scan; accept scientific notation.
    private fun isExponentWord(text: String, start: Int, word: String): Boolean =
        word.length > 1 && word[0] == 'e' && word.substring(1).all { it.isDigit() } &&
            start > 0 && (text[start - 1].isDigit() || text[start - 1] == '.')

    private val CONSTANTS = setOf("pi", "e", "tau", "phi")
    private val FUNCTIONS = setOf(
        "sqrt", "cbrt", "abs", "round", "floor", "ceil", "sin", "cos", "tan", "asin", "acos",
        "atan", "sinh", "cosh", "tanh", "exp", "ln", "log", "log2", "log10", "min", "max",
        "pow", "hypot",
    )

    /**
     * Human/clipboard friendly formatting: up to 12 significant digits (hides binary noise
     * like 0.1+0.2), no trailing zeros, plain notation within 1e-6..1e15, otherwise
     * scientific ("1.5e20"). Negative zero prints as "0".
     */
    fun format(value: Double): String {
        if (value.isNaN()) return "NaN"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        if (value == 0.0) return "0"
        val abs = Math.abs(value)
        val bd = BigDecimal(value).round(MathContext(12, RoundingMode.HALF_EVEN))
        return if (abs >= 1e15 || abs < 1e-6) {
            val s = bd.stripTrailingZeros()
            val unscaled = s.unscaledValue().abs().toString()
            val exp = unscaled.length - 1 - s.scale()
            val mantissa = StringBuilder()
            if (s.signum() < 0) mantissa.append('-')
            mantissa.append(unscaled[0])
            val rest = unscaled.substring(1).trimEnd('0')
            if (rest.isNotEmpty()) mantissa.append('.').append(rest)
            mantissa.append('e').append(exp)
            mantissa.toString()
        } else {
            val s = bd.stripTrailingZeros().toPlainString()
            if (s == "-0") "0" else s
        }
    }

    private class CalcError : RuntimeException(null, null, false, false)

    private class Parser(src: String) {
        private val s: String = src
        private var i = 0
        private var depth = 0

        fun parseAll(): Double {
            skip()
            if (i < s.length && s[i] == '=') { i++ }
            val v = expr()
            skip()
            if (i != s.length) throw CalcError()
            return v
        }

        private fun skip() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\t')) i++
        }

        private fun peek(): Char {
            skip()
            return if (i < s.length) s[i] else '\u0000'
        }

        private fun expr(): Double {
            if (++depth > 200) throw CalcError()
            var v = term()
            while (true) {
                when (peek()) {
                    '+' -> { i++; v += term() }
                    '-', '−' -> { i++; v -= term() }
                    else -> { depth--; return v }
                }
            }
        }

        private fun startsOperand(c: Char) =
            c in '0'..'9' || c == '.' || c == '(' || c.isLetter() || c == '√' || c == 'π'

        private fun term(): Double {
            var v = unary()
            while (true) {
                val c = peek()
                when {
                    c == '*' && i + 1 < s.length && s[i + 1] == '*' -> return v // handled by power
                    c == '*' || c == '×' -> { i++; v *= unary() }
                    c == '/' || c == '÷' -> {
                        i++
                        val d = unary()
                        if (d == 0.0) throw CalcError()
                        v /= d
                    }
                    c == '%' -> {
                        // binary modulo only if an operand follows; otherwise postfix percent
                        val save = i
                        i++
                        val next = peek()
                        if (startsOperand(next) || next == '-') {
                            val d = unary()
                            if (d == 0.0) throw CalcError()
                            v %= d
                        } else {
                            i = save
                            return v
                        }
                    }
                    // implicit multiplication: 2(3), 2pi, (1)(2) - but never "1 2" (number-number)
                    c == '(' || c.isLetter() || c == '√' || c == 'π' -> v *= unary()
                    else -> return v
                }
            }
        }

        private fun unary(): Double {
            if (++depth > 200) throw CalcError()
            val r = when (peek()) {
                '-', '−' -> { i++; -unary() }
                '+' -> { i++; unary() }
                else -> power()
            }
            depth--
            return r
        }

        private fun power(): Double {
            val base = postfix()
            val c = peek()
            if (c == '^' || (c == '*' && i + 1 < s.length && s[i + 1] == '*')) {
                i += if (c == '^') 1 else 2
                val exp = unary()
                return Math.pow(base, exp)
            }
            return base
        }

        private fun postfix(): Double {
            var v = primary()
            while (true) {
                val c = peek()
                if (c == '!') {
                    i++
                    v = factorial(v)
                } else if (c == '%') {
                    // percent only when NOT followed by an operand (else term() treats as modulo)
                    val save = i
                    i++
                    val next = peek()
                    if (startsOperand(next) || next == '-') { i = save; return v }
                    v /= 100.0
                } else return v
            }
        }

        private fun factorial(x: Double): Double {
            if (x < 0 || x != Math.floor(x) || x > 170) throw CalcError()
            var r = 1.0
            var k = 2
            while (k <= x.toInt()) { r *= k; k++ }
            return r
        }

        private fun primary(): Double {
            val c = peek()
            if (c == '(') {
                i++
                val v = expr()
                if (peek() != ')') throw CalcError()
                i++
                return v
            }
            if (c in '0'..'9' || c == '.') return number()
            if (c == 'π') { i++; return Math.PI }
            if (c == '√') { i++; return sqrt(unary()) }
            if (c.isLetter()) {
                val start = i
                while (i < s.length && (s[i].isLetterOrDigit()) && s[i] != 'π') i++
                val name = s.substring(start, i).lowercase()
                when (name) {
                    "pi" -> return Math.PI
                    "e" -> return Math.E
                    "tau" -> return Math.PI * 2
                    "phi" -> return (1 + Math.sqrt(5.0)) / 2
                }
                if (peek() != '(') throw CalcError()
                i++
                val args = ArrayList<Double>(2)
                if (peek() != ')') {
                    args.add(expr())
                    while (peek() == ',' || peek() == ';') { i++; args.add(expr()) }
                }
                if (peek() != ')') throw CalcError()
                i++
                return call(name, args)
            }
            throw CalcError()
        }

        private fun sqrt(x: Double): Double {
            if (x < 0) throw CalcError()
            return Math.sqrt(x)
        }

        private fun call(name: String, a: List<Double>): Double {
            fun one(): Double { if (a.size != 1) throw CalcError(); return a[0] }
            fun two(): Pair<Double, Double> { if (a.size != 2) throw CalcError(); return a[0] to a[1] }
            return when (name) {
                "sqrt" -> sqrt(one())
                "cbrt" -> Math.cbrt(one())
                "abs" -> Math.abs(one())
                "round" -> when (a.size) {
                    1 -> Math.round(a[0]).toDouble()
                    2 -> {
                        // Bounded digit count: BigDecimal.setScale(1e8) would take tens of seconds and OOM.
                        val d = a[1]
                        if (d != Math.floor(d) || d < -MAX_ROUND_DIGITS || d > MAX_ROUND_DIGITS) throw CalcError()
                        BigDecimal(a[0]).setScale(d.toInt(), RoundingMode.HALF_UP).toDouble()
                    }
                    else -> throw CalcError()
                }
                "floor" -> Math.floor(one())
                "ceil" -> Math.ceil(one())
                "sin" -> Math.sin(one())
                "cos" -> Math.cos(one())
                "tan" -> Math.tan(one())
                "asin" -> Math.asin(one())
                "acos" -> Math.acos(one())
                "atan" -> if (a.size == 2) Math.atan2(a[0], a[1]) else Math.atan(one())
                "sinh" -> Math.sinh(one())
                "cosh" -> Math.cosh(one())
                "tanh" -> Math.tanh(one())
                "exp" -> Math.exp(one())
                "ln" -> { val x = one(); if (x <= 0) throw CalcError(); Math.log(x) }
                "log", "log10" -> when (a.size) {
                    1 -> { if (a[0] <= 0) throw CalcError(); Math.log10(a[0]) }
                    2 -> { val (x, b) = two(); if (x <= 0 || b <= 0 || b == 1.0) throw CalcError(); Math.log(x) / Math.log(b) }
                    else -> throw CalcError()
                }
                "log2" -> { val x = one(); if (x <= 0) throw CalcError(); Math.log(x) / Math.log(2.0) }
                "min" -> { if (a.isEmpty()) throw CalcError(); a.min() }
                "max" -> { if (a.isEmpty()) throw CalcError(); a.max() }
                "pow" -> { val (x, y) = two(); Math.pow(x, y) }
                "hypot" -> { val (x, y) = two(); Math.hypot(x, y) }
                else -> throw CalcError()
            }
        }

        private fun number(): Double {
            val start = i
            var dots = 0
            while (i < s.length && (s[i] in '0'..'9' || s[i] == '.' || s[i] == '_')) {
                if (s[i] == '.') dots++
                i++
            }
            if (dots > 1) throw CalcError()
            // scientific notation: 1e5, 2.5E-3 (only if digits follow, so "2e" = 2*e)
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                var j = i + 1
                if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
                if (j < s.length && s[j] in '0'..'9') {
                    while (j < s.length && s[j] in '0'..'9') j++
                    i = j
                }
            }
            val text = s.substring(start, i).replace("_", "")
            if (text == ".") throw CalcError()
            return text.toDouble()
        }
    }
}
