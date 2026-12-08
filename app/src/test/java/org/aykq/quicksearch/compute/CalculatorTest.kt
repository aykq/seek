package org.aykq.quicksearch.compute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {

    private fun success(expression: String): Double {
        val result = Calculator.evaluate(expression)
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
        val result = Calculator.evaluate("10/0")
        assertTrue(result is CalcResult.Error)
        assertFalse((result as CalcResult.Error).incomplete)
    }

    @Test
    fun `modulo by zero is also a non-crashing error`() {
        val result = Calculator.evaluate("10%0")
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
    fun `incomplete expression is a recoverable error, not a crash`() {
        val result = Calculator.evaluate("2+")
        assertTrue(result is CalcResult.Error)
        assertTrue((result as CalcResult.Error).incomplete)
    }
}
