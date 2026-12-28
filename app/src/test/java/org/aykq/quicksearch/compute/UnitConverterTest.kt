package org.aykq.quicksearch.compute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitConverterTest {

    private fun r(s: String) = UnitConverter.convert(s, NumberStyle.DECIMAL_COMMA)

    @Test
    fun length() {
        val result = r("10 km mi")!!
        assertEquals("6,21 mi", result.copyText)
        assertEquals("10 km", result.sourceText)
        assertEquals(UnitCategory.LENGTH, result.category)
    }

    @Test
    fun `glued source unit`() {
        assertTrue(r("5kg lb")!!.copyText.startsWith("11,02"))
    }

    @Test
    fun temperature() {
        val result = r("20 c f")!!
        assertEquals("68 °F", result.copyText)
        assertEquals("20 °C", result.sourceText)
        assertEquals(UnitCategory.TEMPERATURE, result.category)
    }

    @Test
    fun `negative temperature`() {
        assertEquals("-40 °F", r("-40 c f")!!.copyText)
    }

    @Test
    fun `to keyword`() {
        assertEquals(r("100 m ft")!!.copyText, r("100 m to ft")!!.copyText)
    }

    @Test
    fun `in keyword is not mistaken for inch`() {
        assertEquals(r("100 m ft")!!.copyText, r("100 m in ft")!!.copyText)
    }

    @Test
    fun `inch as a target unit still works`() {
        assertEquals("3,94 in", r("10 cm in")!!.copyText)
    }

    @Test
    fun speed() {
        val result = r("100 kmh mph")!!
        assertTrue(result.copyText.startsWith("62,1"))
        assertEquals("100 km/h", result.sourceText)
    }

    @Test
    fun data() {
        assertEquals("1.024 MB", r("1 gb mb")!!.copyText)
    }

    @Test
    fun mass() {
        assertEquals("35,27 oz", r("1 kg oz")!!.copyText)
    }

    @Test
    fun volume() {
        assertTrue(r("1 gal l")!!.copyText.startsWith("3,79"))
    }

    @Test
    fun area() {
        assertEquals("10.000 m²", r("1 ha m2")!!.copyText)
    }

    @Test
    fun `turkish aliases`() {
        assertEquals(r("10 km mi")!!.copyText, r("10 km mil")!!.copyText)
    }

    @Test
    fun `decimal comma`() {
        assertEquals(r("1.5 m cm")!!.copyText, r("1,5 m cm")!!.copyText)
    }

    @Test
    fun `very small results keep significant digits`() {
        assertTrue(r("1 mm mi")!!.copyText.first().isDigit())
        assertTrue(r("1 mm mi")!!.copyText.startsWith("6,214e-07"))
        assertEquals("0,003937 in", r("0.1 mm in")!!.copyText)
    }

    @Test
    fun `cross category rejected`() = assertNull(r("10 kg m"))

    @Test
    fun `missing target falls back to the default unit`() {
        assertEquals("3,11 mi", r("5 km")!!.copyText)
        assertEquals("3,11 mi", r("5km")!!.copyText)
        assertEquals("8,05 km", r("5 mi")!!.copyText)
        assertEquals("16,4 ft", r("5 m")!!.copyText)
        assertEquals("68 °F", r("20 c")!!.copyText)
        assertEquals("11,02 lb", r("5 kg")!!.copyText)
    }

    @Test
    fun `missing target without a default is rejected`() = assertNull(r("5 gb"))

    @Test
    fun `single currency code is not a conversion`() = assertNull(r("50 eur"))

    @Test
    fun `unknown unit rejected`() = assertNull(r("10 foo bar"))

    @Test
    fun `not a conversion`() = assertNull(r("2 + 3"))

    @Test
    fun `currency query is not a conversion`() = assertNull(r("100 usd try"))

    @Test
    fun `plain calculation is not a conversion`() = assertNull(r("8 * 7"))
}
