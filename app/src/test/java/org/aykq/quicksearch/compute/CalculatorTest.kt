package org.aykq.quicksearch.compute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {

    private fun success(expression: String): Double {
        val result = Calculator.evaluate(expression, NumberStyle.DECIMAL_COMMA)
        check(result is CalcResult.Success) { "expected Success, was $result" }
        return result.value
    }

    @Test
    fun `respects operator precedence`() {
        assertEquals(14.0, success("2+3*4"), 1e-9)
    }

    @Test
    fun `respects parentheses`() {
        assertEquals(20.0, success("(2+3)*4"), 1e-9)
    }

    @Test
    fun `division by zero is a non-crashing error`() {
        val result = Calculator.evaluate("10/0", NumberStyle.DECIMAL_COMMA)
        assertTrue(result is CalcResult.Error)
        assertFalse((result as CalcResult.Error).incomplete)
    }

    @Test
    fun `modulo by zero is also a non-crashing error`() {
        val result = Calculator.evaluate("10%0", NumberStyle.DECIMAL_COMMA)
        assertTrue(result is CalcResult.Error)
    }

    @Test
    fun `supports decimals and negative numbers`() {
        assertEquals(-1.5, success("-2.5+1"), 1e-9)
    }

    @Test
    fun `supports exponentiation right-associatively`() {
        assertEquals(512.0, success("2^3^2"), 1e-9)
    }

    @Test
    fun `a leading minus applies after the power`() {
        assertEquals(-4.0, success("-2^2"), 1e-9)
        assertEquals(4.0, success("(-2)^2"), 1e-9)
        assertEquals(0.25, success("2^-2"), 1e-9)
        assertEquals(0.0625, success("2^-2^2"), 1e-9)
        assertEquals(1.0, success("5+-2^2"), 1e-9)
        assertEquals(-2.0, success("-5%3"), 1e-9)
        assertEquals(-6.0, success("2*-3"), 1e-9)
        assertEquals(8.0, success("5--3"), 1e-9)
        assertEquals(-5.0, success("-(2+3)"), 1e-9)
    }

    @Test
    fun `a minus needs a number or a parenthesis after it`() {
        for (input in listOf("-", "--2", "2*-", "-*2", "2^--2")) {
            assertTrue(input, Calculator.evaluate(input, NumberStyle.DECIMAL_COMMA) is CalcResult.Error)
        }
    }

    @Test
    fun `incomplete expression is a recoverable error, not a crash`() {
        val result = Calculator.evaluate("2+", NumberStyle.DECIMAL_COMMA)
        assertTrue(result is CalcResult.Error)
        assertTrue((result as CalcResult.Error).incomplete)
    }
}
