package org.aykq.quicksearch.compute

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

object Numbers {

    // A lone dot before exactly three digits groups thousands because format() writes 1000 as 1.000.
    private val thousands = Regex("-?[1-9]\\d{0,2}\\.\\d{3}")

    private val grouped = Regex("-?[1-9]\\d{0,2}(?:(?:\\.\\d{3})+(?:,\\d+)?|(?:,\\d{3})+(?:\\.\\d+)?)")

    fun parse(text: String): Double? {
        val plain = if (thousands.matches(text)) {
            text.replace(".", "")
        } else if (text.count { it == '.' || it == ',' } <= 1) {
            text.replace(',', '.')
        } else {
            if (!grouped.matches(text)) return null
            val group = text.first { it == '.' || it == ',' }
            text.replace(group.toString(), "").replace(',', '.')
        }
        return plain.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun formatMoney(value: Double): String =
        turkish(BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString())

    fun format(value: Double, maxDecimals: Int): String {
        val magnitude = abs(value)
        if (magnitude == 0.0) return "0"
        // Above 1e15 plain digits of a Double are partly invented.
        if (magnitude < 0.01 || magnitude >= 1e15) {
            val scientific = String.format(Locale.US, "%.4g", value)
            val end = scientific.indexOf('e').let { if (it < 0) scientific.length else it }
            return scientific.substring(0, end).trimEnd('0').trimEnd('.').replace('.', ',') + scientific.substring(end)
        }
        return turkish(
            BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(),
        )
    }

    private fun turkish(plain: String): String {
        val digits = plain.removePrefix("-")
        val whole = digits.substringBefore('.').reversed().chunked(3).joinToString(".").reversed()
        val fraction = digits.substringAfter('.', "")
        return (if (plain.startsWith("-")) "-" else "") + whole + (if (fraction.isEmpty()) "" else ",$fraction")
    }
}
