package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizerTest {

    @Test
    fun `Turkish case variants normalize to the same ascii form`() {
        val expected = "istanbul"
        assertEquals(expected, Normalizer.normalize("İstanbul"))
        assertEquals(expected, Normalizer.normalize("ISTANBUL"))
        assertEquals(expected, Normalizer.normalize("istanbul"))
    }

    @Test
    fun `dotless i and Turkish letters map to ascii`() {
        assertEquals("igdir", Normalizer.normalize("Iğdır"))
    }

    @Test
    fun `all Turkish special letters map correctly`() {
        assertEquals("gsoucgsouc", Normalizer.normalize("ĞŞÖÜÇğşöüç"))
    }

    @Test
    fun `non-letters pass through unchanged`() {
        assertEquals("100 usd try", Normalizer.normalize("100 USD TRY"))
    }
}
