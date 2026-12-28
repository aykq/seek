package org.aykq.quicksearch.compute

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

object Numbers {

    // One separator is the decimal mark; grouping is only recognised when it cannot be read that way.
    private val grouped = Regex("-?[1-9]\\d{0,2}(?:(?:\\.\\d{3})+(?:,\\d+)?|(?:,\\d{3})+(?:\\.\\d+)?)")

    fun parse(text: String): Double? {
        val plain = if (text.count { it == '.' || it == ',' } <= 1) {
            text.replace(',', '.')
        } else {
            if (!grouped.matches(text)) return null
            val group = text.first { it == '.' || it == ',' }
            text.replace(group.toString(), "").replace(',', '.')
        }
        return plain.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun formatMoney(value: Double): String =
        String.format(Locale.US, "%,.2f", value).replace(',', ' ').replace('.', ',').replace(' ', '.')

    fun format(value: Double, maxDecimals: Int): String {
        val magnitude = abs(value)
        if (magnitude == 0.0) return "0"
        // Above 1e15 plain digits of a Double are partly invented.
        if (magnitude < 0.01 || magnitude >= 1e15) {
            val scientific = String.format(Locale.US, "%.4g", value)
            val end = scientific.indexOf('e').let { if (it < 0) scientific.length else it }
            return scientific.substring(0, end).trimEnd('0').trimEnd('.') + scientific.substring(end)
        }
        return BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
