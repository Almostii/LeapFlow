package com.leapflow.app.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalMathEvaluatorTest {

    @Test
    fun `evaluates arithmetic precedence and parentheses`() {
        assertEquals("7", LocalMathEvaluator.evaluate("1 + 2 * 3"))
        assertEquals("9", LocalMathEvaluator.evaluate("(1 + 2) * 3"))
        assertEquals("85", LocalMathEvaluator.evaluate("(100 * 0.85)"))
        assertEquals("-3.5", LocalMathEvaluator.evaluate("-7 / 2"))
        assertEquals("1", LocalMathEvaluator.evaluate("10 % 3"))
    }

    @Test
    fun `evaluates powers and math functions`() {
        assertEquals("1024", LocalMathEvaluator.evaluate("2 ^ 10"))
        assertEquals("0.25", LocalMathEvaluator.evaluate("2 ^ -2"))
        assertEquals("12", LocalMathEvaluator.evaluate("sqrt(144)"))
        assertEquals("3.14", LocalMathEvaluator.evaluate("round(pi, 2)"))
        assertEquals("4", LocalMathEvaluator.evaluate("ceil(3.1)"))
        assertEquals("3", LocalMathEvaluator.evaluate("floor(3.9)"))
        assertEquals("8", LocalMathEvaluator.evaluate("max(3, min(8, 12))"))
        assertEquals("0.5", LocalMathEvaluator.evaluate("round(sin(30), 4)"))
    }

    @Test
    fun `rejects unsafe or invalid expressions`() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalMathEvaluator.evaluate("10 / 0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalMathEvaluator.evaluate("2 ^ 500")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalMathEvaluator.evaluate("sqrt(-1)")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalMathEvaluator.evaluate("tan(90)")
        }
    }
}
