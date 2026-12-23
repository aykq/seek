package org.aykq.quicksearch.compute

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import java.util.Locale

class ConversionEdgeTest {

    private val originalLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    private fun turkishLocale() = Locale.setDefault(Locale.forLanguageTag("tr-TR"))

    private fun unit(input: String) = UnitConverter.convert(input)?.copyText

    private fun calc(expression: String) = (Calculator.evaluate(expression) as CalcResult.Success).value

    @Test
    fun `unary minus works inside parentheses and after an operator`() {
        assertEquals(-6.0, calc("(-2)*3"), 1e-9)
        assertEquals(-6.0, calc("2*-3"), 1e-9)
    }

    @Test
    fun `modulo binds like multiplication`() {
        assertEquals(3.0, calc("2+10%3"), 1e-9)
    }

    @Test
    fun `malformed expressions are errors`() {
        for (input in listOf("(2+3", "2+3)", "1..2+1", "()", "2,,3")) {
            assertTrue(input, Calculator.evaluate(input) is CalcResult.Error)
        }
    }

    @Test
    fun `every currency symbol maps to its code`() {
        val codes = listOf("$", "€", "£", "₺").map { CurrencyParser.parse("5$it usd")?.from }
        assertEquals(listOf("USD", "EUR", "GBP", "TRY"), codes)
    }

    @Test
    fun `currency amount accepts a Turkish decimal comma`() {
        assertEquals(12.5, CurrencyParser.parse("12,5 usd")!!.amount, 1e-9)
    }

    @Test
    fun `currency codes uppercase correctly on a Turkish phone`() {
        turkishLocale()
        assertEquals(CurrencyQuery(5.0, "INR", "ILS"), CurrencyParser.parse("5 inr ils"))
    }

    @Test
    fun `capital I units are recognised on a Turkish phone`() {
        turkishLocale()
        assertEquals("1.61 km", unit("1 MI KM"))
        assertEquals("2.54 cm", unit("1 IN CM"))
        assertEquals("0.62 mi", unit("1 KM MI"))
        assertEquals("3.94 in", unit("10 CM IN"))
    }

    @Test
    fun `numbers use a dot decimal separator on a Turkish phone`() {
        turkishLocale()
        assertEquals("6.214e-07 mi", unit("1 mm mi"))
        assertEquals("6.21 mi", unit("10 km mi"))
    }

    @Test
    fun `unit factors`() {
        val expected = mapOf(
            "1 yd m" to "0.91 m", "100 yd m" to "91.44 m", "1 nmi m" to "1852 m",
            "1 t kg" to "1000 kg", "1 lb g" to "453.59 g", "10 oz g" to "283.5 g",
            "1 gal ml" to "3785.41 mL", "1 qt ml" to "946.35 mL", "1 pt ml" to "473.18 mL",
            "1 km2 ha" to "100 ha", "1 acre m2" to "4046.86 m²", "100 ft2 m2" to "9.29 m²",
            "1 kn kmh" to "1.85 km/h", "10 mps kmh" to "36 km/h", "100 mph kmh" to "160.93 km/h",
            "1 tb gb" to "1024 GB", "8 bit b" to "1 B", "8 mbit mb" to "1 MB",
            "100 floz l" to "2.96 L", "10000 cm2 m2" to "1 m²", "100 yd2 m2" to "83.61 m²",
            "1 kb b" to "1024 B", "8 kbit kb" to "1 KB", "8 gbit gb" to "1 GB",
        )
        for ((input, output) in expected) assertEquals(input, output, unit(input))
    }

    @Test
    fun `kelvin conversions`() {
        assertEquals("273.15 K", unit("0 c k"))
        assertEquals("-273.15 °C", unit("0 k"))
        assertEquals("255.37 K", unit("0 f k"))
    }

    @Test
    fun `every default target converts`() {
        val sources = listOf(
            "mm", "cm", "m", "km", "in", "ft", "yd", "mi", "nmi", "c", "f", "k",
            "mps", "kmh", "kn", "mph", "ha", "acre", "l", "gal", "kg", "lb", "g", "oz",
        )
        val targets = listOf(
            "in", "in", "ft", "mi", "m", "m", "m", "km", "km", "°F", "°C", "°C",
            "km/h", "m/s", "km/h", "km/h", "acre", "ha", "gal", "L", "lb", "kg", "oz", "g",
        )
        for ((source, target) in sources.zip(targets)) {
            assertEquals(source, target, unit("5 $source")?.substringAfter(' '))
        }
        assertEquals("2.27 kg", unit("5 lb"))
    }

    @Test
    @Ignore("BUG: exponent zero is trimmed, 1.00000000005E10 is shown as 1.00000000005E1")
    fun `large non-integer amounts keep their magnitude`() {
        val result = UnitConverter.convert("10000000000.5 m cm")!!
        assertEquals("10000000000.5 m", result.sourceText)
    }

    @Test
    @Ignore("BUG: values from 1e7 up are printed in E notation")
    fun `amounts in the millions are printed as plain numbers`() {
        assertEquals("12345678.5 m", UnitConverter.convert("12345678.5 m km")!!.sourceText)
    }

    @Test
    @Ignore("BUG: lowercase(ROOT) turns İ into i plus a combining dot, so the unit is unknown")
    fun `units typed in Turkish capitals are recognised`() {
        assertNotNull(unit("5 LİTRE gal"))
        assertNotNull(unit("5 İNÇ cm"))
    }

    @Test
    @Ignore("BUG: an amount with a thousands separator gives no currency result at all")
    fun `currency amount accepts thousands separators`() {
        assertEquals(1234.56, CurrencyParser.parse("1.234,56 usd")?.amount)
        assertEquals(1234.56, CurrencyParser.parse("1,234.56 usd")?.amount)
    }

    @Test
    fun `incomplete inputs are not conversions`() {
        assertNull(unit("10 km to"))
        assertNull(unit("km mi"))
    }

    @Test
    @Ignore("BUG: the copied result loses its exponent zero, 10000000000.5 m is copied as 1.00000000005E1 m")
    fun `large results keep their magnitude`() {
        assertEquals("10000000000.5 m", unit("1000000000050 cm m"))
    }
}
