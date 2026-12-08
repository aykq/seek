package org.aykq.quicksearch.compute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyParserTest {

    @Test
    fun `parses amount plus two codes`() {
        val result = CurrencyParser.parse("100 usd try")
        assertEquals(CurrencyQuery(100.0, "USD", "TRY"), result)
    }

    @Test
    fun `parses currency symbol with explicit target`() {
        val result = CurrencyParser.parse("100$ try")
        assertEquals(CurrencyQuery(100.0, "USD", "TRY"), result)
    }

    @Test
    fun `defaults target to TRY when omitted`() {
        val result = CurrencyParser.parse("50 eur")
        assertEquals(CurrencyQuery(50.0, "EUR", "TRY"), result)
    }

    @Test
    fun `plain calculator expression does not parse as currency`() {
        assertNull(CurrencyParser.parse("2+3*4"))
    }

    @Test
    fun `plain number does not parse as currency`() {
        assertNull(CurrencyParser.parse("42"))
    }
}
