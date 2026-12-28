package org.aykq.quicksearch.compute

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class NumberStyle(private val group: Char, private val decimal: Char) {
    DECIMAL_COMMA('.', ','),
    DECIMAL_POINT(',', '.');

    // format() writes a thousand with one group separator, so parse() must read it back as a thousand.
    private val thousands = Regex("-?[1-9]\\d{0,2}\\$group\\d{3}")

    fun parse(text: String): Double? {
        val plain = if (thousands.matches(text)) {
            text.replace(group.toString(), "")
        } else if (text.count { it == '.' || it == ',' } <= 1) {
            text.replace(',', '.')
        } else {
            if (!grouped.matches(text)) return null
            val separator = text.first { it == '.' || it == ',' }
            text.replace(separator.toString(), "").replace(',', '.')
        }
        return plain.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun formatMoney(value: Double): String =
        localized(BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString())

    fun format(value: Double, maxDecimals: Int): String {
        val magnitude = abs(value)
        if (magnitude == 0.0) return "0"
        // Above 1e15 plain digits of a Double are partly invented.
        if (magnitude < 0.01 || magnitude >= 1e15) return scientific(value)
        return localized(
            BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(),
        )
    }

    fun ungrouped(value: Double): String {
        val magnitude = abs(value)
        if (magnitude == 0.0) return "0"
        if (magnitude < 1e-9 || magnitude >= 1e21) return scientific(value)
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', decimal)
    }

    private fun scientific(value: Double): String {
        val text = String.format(Locale.US, "%.4g", value)
        val end = text.indexOf('e').let { if (it < 0) text.length else it }
        return text.substring(0, end).trimEnd('0').trimEnd('.').replace('.', decimal) + text.substring(end)
    }

    private fun localized(plain: String): String {
        val digits = plain.removePrefix("-")
        val whole = digits.substringBefore('.').reversed().chunked(3).joinToString(group.toString()).reversed()
        val fraction = digits.substringAfter('.', "")
        return (if (plain.startsWith("-")) "-" else "") + whole + (if (fraction.isEmpty()) "" else "$decimal$fraction")
    }

    companion object {
        private val grouped = Regex("-?[1-9]\\d{0,2}(?:(?:\\.\\d{3})+(?:,\\d+)?|(?:,\\d{3})+(?:\\.\\d+)?)")

        fun of(setting: String?, locale: Locale): NumberStyle = when (setting) {
            "comma" -> DECIMAL_COMMA
            "point" -> DECIMAL_POINT
            else -> if (DecimalFormatSymbols.getInstance(locale).decimalSeparator == ',') DECIMAL_COMMA else DECIMAL_POINT
        }
    }
}
