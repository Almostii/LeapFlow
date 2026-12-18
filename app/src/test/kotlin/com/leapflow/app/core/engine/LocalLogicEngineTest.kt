package com.leapflow.app.core.engine

import com.leapflow.app.core.model.ActionStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLogicEngineTest {

    @Test
    fun `evaluates numeric and string conditions`() {
        assertTrue(LocalLogicEngine.evaluateCondition("20", "GT", "9"))
        assertFalse(LocalLogicEngine.evaluateCondition("9", "GT", "20"))
        assertTrue(LocalLogicEngine.evaluateCondition("15.0", "EQUALS", "15"))
        assertTrue(LocalLogicEngine.evaluateCondition("Hello World", "CONTAINS", "world"))
        assertTrue(LocalLogicEngine.evaluateCondition("取件码 5-2-1048", "REGEX", "\\d+-\\d+-\\d+"))
        assertTrue(LocalLogicEngine.evaluateCondition("   ", "IS_EMPTY", ""))
        assertTrue(LocalLogicEngine.evaluateCondition("ok", "NOT_EMPTY", ""))
    }

    @Test
    fun `reports invalid regex syntax instead of silently passing`() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalLogicEngine.evaluateCondition("abc", "REGEX", "[unclosed")
        }
    }

    @Test
    fun `navigates nested if-else-endif and repeat blocks accurately`() {
        val steps = listOf(
            ActionStep.IfStart("0"),        // 0 (indent 0)
            ActionStep.IfStart("1"),        // 1 (indent 1)
            ActionStep.Delay("2", 100L),    // 2 (indent 2)
            ActionStep.ElseBranch("3"),     // 3 (indent 1)
            ActionStep.EndIf("4"),          // 4 (indent 1)
            ActionStep.ElseBranch("5"),     // 5 (indent 0)
            ActionStep.RepeatStart("6"),    // 6 (indent 1)
            ActionStep.Delay("7", 100L),    // 7 (indent 2)
            ActionStep.EndRepeat("8"),      // 8 (indent 1)
            ActionStep.EndIf("9")           // 9 (indent 0)
        )
        assertEquals(5, LocalLogicEngine.findMatchingElseOrEndIf(steps, 0))
        assertEquals(3, LocalLogicEngine.findMatchingElseOrEndIf(steps, 1))
        assertEquals(9, LocalLogicEngine.findMatchingEndIf(steps, 5))
        assertEquals(8, LocalLogicEngine.findMatchingEndRepeat(steps, 6))
        assertEquals(listOf(0, 1, 2, 1, 1, 0, 1, 2, 1, 0), LocalLogicEngine.computeIndentLevels(steps))
    }

    @Test
    fun `transforms text across all supported local operations`() {
        assertEquals("hello", LocalLogicEngine.transformText("  hello  ", "TRIM", "", ""))
        assertEquals("HELLO", LocalLogicEngine.transformText("hello", "UPPER", "", ""))
        assertEquals("hello", LocalLogicEngine.transformText("HELLO", "LOWER", "", ""))
        assertEquals("a_b", LocalLogicEngine.transformText("a-b", "REPLACE", "-", "_"))
        assertEquals("code:****", LocalLogicEngine.transformText("code:1234", "REGEX_REPLACE", "\\d+", "****"))
        assertEquals("8848", LocalLogicEngine.transformText("验证码：8848，5分钟有效", "REGEX_EXTRACT", "(\\d{4})", ""))
        val b64 = LocalLogicEngine.transformText("捷跃 LeapFlow", "BASE64_ENCODE", "", "")
        assertEquals("捷跃 LeapFlow", LocalLogicEngine.transformText(b64, "BASE64_DECODE", "", ""))
        val urlEnc = LocalLogicEngine.transformText("广州 南站", "URL_ENCODE", "", "")
        assertEquals("广州 南站", LocalLogicEngine.transformText(urlEnc, "URL_DECODE", "", ""))
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            LocalLogicEngine.transformText("hello", "SHA256", "", "")
        )
        assertEquals("first", LocalLogicEngine.transformText("first, second", "SPLIT_FIRST", ",", ""))
        assertEquals("line2", LocalLogicEngine.transformText("line1\nline2\nline3", "SPLIT_LINE", "2", ""))
    }
}
