package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.calc.Calculator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class CalculatorTest {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "2*(3+4)|14", "1+2*3|7", "(1+2)*3|9", "2^10|1024", "2^3^2|512", "-2^2|-4", "(-2)^2|4",
            "10/4|2.5", "10 % 3|1", "50%|0.5", "200*15%|30", "--3|3", "-(-3)|3", "+5|5", "1.5+.5|2",
            "sqrt(16)|4", "√16|4", "abs(-3.2)|3.2", "round(2.5)|3", "round(3.14159, 2)|3.14", "floor(-1.5)|-2",
            "ceil(1.2)|2", "min(3, 1, 2)|1", "max(3,9,2)|9", "ln(e)|1", "log(1000)|3", "log(8, 2)|3", "log2(1024)|10",
            "sin(0)|0", "cos(0)|1", "cos(pi)|-1", "2pi|6.28318530718", "2(3)|6", "(1+1)(2+2)|8", "5!|120",
            "1e3+1|1001", "2.5E-3*1000|2.5", "0.1+0.2|0.3", "1/3|0.333333333333", "2**8|256", "6×7|42", "84÷2|42",
            "1_000_000/1000|1000", "=1+1|2", "exp(0)|1", "hypot(3,4)|5", "pow(2,5)|32", "atan(1)*4|3.14159265359",
            "2 + 3 * (4 - 1) ^ 2 / 9|5", "tau/2|3.14159265359", "10 - 2 - 3|5", "2/2/2|0.5", "1-1|0",
        ],
    )
    fun evaluates(expr: String, expected: String) {
        val v = Calculator.evaluate(expr)
        assertNotNull(v, "evaluate($expr)")
        assertEquals(expected, Calculator.format(v!!), "format(evaluate($expr))")
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "1+", "(1+2", "1+2)", "1/0", "sqrt(-1)", "ln(0)", "foo(2)", "2..3", "abc", "*3",
        "min()", "sqrt(1,2)", "(-1)!", "2.5!", "171!", "log(-1)", "1 2", ")(", "10^400", "1.2.3"])
    fun errorsAreNull(expr: String) = assertNull(Calculator.evaluate(expr), "evaluate($expr) should be null")

    @Test
    fun hugeAndDeepInputDoNotThrow() {
        assertNull(Calculator.evaluate("(".repeat(5000) + "1" + ")".repeat(5000)))
        assertNull(Calculator.evaluate("1+".repeat(400) + "1"))
        assertNotNull(Calculator.evaluate("1+".repeat(100) + "1"))
    }

    @Test
    fun formatting() {
        assertEquals("1.5e20", Calculator.format(1.5e20))
        assertEquals("1e-7", Calculator.format(1e-7))
        assertEquals("-12.25", Calculator.format(-12.25))
        assertEquals("0", Calculator.format(-0.0))
        assertEquals("123456789012", Calculator.format(123456789012.0))
    }

    @Test
    fun detection() {
        listOf("2*(3+4)", "1+1", "sqrt(2)", "2^8", "pi*2", "50%", "10 / 3", "1e3*2").forEach {
            assertTrue(Calculator.looksLikeExpression(it), it)
        }
        listOf("t3", "yt", "42", "-5", "obsidian", "g cats", "agent fix the bug", "1password", "wi-fi", "a+b", "", "mode").forEach {
            assertFalse(Calculator.looksLikeExpression(it), it)
        }
    }
}
