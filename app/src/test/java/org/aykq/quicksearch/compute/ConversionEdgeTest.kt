package org.aykq.quicksearch.compute

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        for (input in listOf("(2+3", "2+3)", "1..2+1", "()", "2,,3", "12.34,5", "1.234.56")) {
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
    fun `money uses Turkish separators on every phone`() {
        for (tag in listOf("tr-TR", "en-US", "ar-EG")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals("51.463,20", Numbers.formatMoney(51463.2))
            assertEquals("1.234.567,89", Numbers.formatMoney(1234567.89))
            assertEquals("999,50", Numbers.formatMoney(999.5))
            assertEquals("0,00", Numbers.formatMoney(0.0))
        }
    }

    @Test
    fun `copied money can be typed back`() {
        for (value in listOf(0.5, 999.5, 1000.0, 51463.2, 1234567.89)) {
            val text = Numbers.formatMoney(value)
            assertEquals(text, value, calc(text), 1e-9)
            assertEquals(text, value, CurrencyParser.parse("$text TRY usd")!!.amount, 1e-9)
        }
        assertEquals(102926.4, calc("51.463,20*2"), 1e-9)
    }

    @Test
    fun `currency codes uppercase correctly on a Turkish phone`() {
        turkishLocale()
        assertEquals(CurrencyQuery(5.0, "INR", "ILS"), CurrencyParser.parse("5 inr ils"))
    }

    @Test
    fun `capital I units are recognised on a Turkish phone`() {
        turkishLocale()
        assertEquals("1,61 km", unit("1 MI KM"))
        assertEquals("2,54 cm", unit("1 IN CM"))
        assertEquals("0,62 mi", unit("1 KM MI"))
        assertEquals("3,94 in", unit("10 CM IN"))
    }

    @Test
    fun `unit results use Turkish separators on a Turkish phone`() {
        turkishLocale()
        assertEquals("6,214e-07 mi", unit("1 mm mi"))
        assertEquals("6,21 mi", unit("10 km mi"))
    }

    @Test
    fun `unit factors`() {
        val expected = mapOf(
            "1 yd m" to "0,91 m", "100 yd m" to "91,44 m", "1 nmi m" to "1.852 m",
            "1 t kg" to "1.000 kg", "1 lb g" to "453,59 g", "10 oz g" to "283,5 g",
            "1 gal ml" to "3.785,41 mL", "1 qt ml" to "946,35 mL", "1 pt ml" to "473,18 mL",
            "1 km2 ha" to "100 ha", "1 acre m2" to "4.046,86 m²", "100 ft2 m2" to "9,29 m²",
            "1 kn kmh" to "1,85 km/h", "10 mps kmh" to "36 km/h", "100 mph kmh" to "160,93 km/h",
            "1 tb gb" to "1.024 GB", "8 bit b" to "1 B", "8 mbit mb" to "1 MB",
            "100 floz l" to "2,96 L", "10000 cm2 m2" to "1 m²", "100 yd2 m2" to "83,61 m²",
            "1 kb b" to "1.024 B", "8 kbit kb" to "1 KB", "8 gbit gb" to "1 GB",
        )
        for ((input, output) in expected) assertEquals(input, output, unit(input))
    }

    @Test
    fun `kelvin conversions`() {
        assertEquals("273,15 K", unit("0 c k"))
        assertEquals("-273,15 °C", unit("0 k"))
        assertEquals("255,37 K", unit("0 f k"))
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
        assertEquals("2,27 kg", unit("5 lb"))
    }

    @Test
    fun `large non-integer amounts keep their magnitude`() {
        val result = UnitConverter.convert("10000000000.5 m cm")!!
        assertEquals("10.000.000.000,5 m", result.sourceText)
    }

    @Test
    fun `amounts in the millions are printed as plain numbers`() {
        assertEquals("12.345.678,5 m", UnitConverter.convert("12345678.5 m km")!!.sourceText)
    }

    @Test
    fun `units typed in Turkish capitals are recognised`() {
        assertNotNull(unit("5 LİTRE gal"))
        assertNotNull(unit("5 İNÇ cm"))
    }

    @Test
    fun `currency amount accepts thousands separators`() {
        assertEquals(1234.56, CurrencyParser.parse("1.234,56 usd")?.amount)
        assertEquals(1234.56, CurrencyParser.parse("1,234.56 usd")?.amount)
    }

    @Test
    fun `one separator is a decimal mark`() {
        assertEquals(1.234, CurrencyParser.parse("1,234 usd")!!.amount, 1e-9)
        assertEquals(1.0, CurrencyParser.parse("1,000 usd")!!.amount, 1e-9)
        assertEquals("1,5 m", UnitConverter.convert("1,500 m km")!!.sourceText)
    }

    @Test
    fun `every result can be typed back`() {
        for (value in listOf(0.125, 1.234, 12.5, 999.0, 1000.0, 1234.567, 250000.0, 1234567.89, -1000.0, -1234.5, 1e14)) {
            val text = Numbers.format(value, 6)
            assertEquals(text, value, Numbers.parse(text)!!, 1e-9)
            assertEquals(text, value, calc(text), 1e-9)
        }
        assertEquals("1.000 m", UnitConverter.convert("1.000 m km")!!.sourceText)
        assertEquals("-1.000 °C", UnitConverter.convert("-1.000 c f")!!.sourceText)
    }

    @Test
    fun `a dot before exactly three digits groups thousands in currency`() {
        fun amount(text: String) = CurrencyParser.parse("$text usd")!!.amount
        assertEquals(1000.0, amount("1.000"), 1e-9)
        assertEquals(1500.0, amount("1.500"), 1e-9)
        assertEquals(250000.0, amount("250.000"), 1e-9)
        assertEquals(1.5, amount("1.5"), 1e-9)
        assertEquals(1.25, amount("1.25"), 1e-9)
        assertEquals(0.125, amount("0.125"), 1e-9)
        assertEquals(1234.567, amount("1234.567"), 1e-9)
        assertEquals(1.2345, amount("1.2345"), 1e-9)
    }

    @Test
    fun `two separators are read as grouping only when the groups are valid`() {
        assertEquals(1234567.0, CurrencyParser.parse("1.234.567 usd")?.amount)
        assertEquals(1234567.5, CurrencyParser.parse("1,234,567.5 usd")?.amount)
        assertEquals("1.234,56 m", UnitConverter.convert("1.234,56 m km")!!.sourceText)
        assertEquals("-1.234,5 m", UnitConverter.convert("-1,234.5 m km")!!.sourceText)
        for (input in listOf("12.34,5", "1,23.45", "1.234.56", "1,234.567,8", "0.123.456", "1234.567,8")) {
            assertNull(input, CurrencyParser.parse("$input usd"))
            assertNull(input, unit("$input m km"))
        }
    }

    @Test
    fun `a Turkish capital is recognised in the target unit`() {
        assertEquals("2,54 cm", unit("1 in CM"))
        assertEquals("1 in", unit("2.54 cm İNÇ"))
        assertEquals("1.000 mL", unit("1 LİTRE MİLİLİTRE"))
    }

    @Test
    fun `incomplete inputs are not conversions`() {
        assertNull(unit("10 km to"))
        assertNull(unit("km mi"))
    }

    @Test
    fun `large results keep their magnitude`() {
        assertEquals("10.000.000.000,5 m", unit("1000000000050 cm m"))
    }
}
