package org.aykq.quicksearch.compute

data class CurrencyQuery(val amount: Double, val from: String, val to: String)

object CurrencyParser {

    private val symbolToCode = mapOf('$' to "USD", '€' to "EUR", '£' to "GBP", '₺' to "TRY")
    private val thousands = Regex("[1-9]\\d{0,2}\\.\\d{3}")
    private val pattern = Regex("^(\\d+(?:[.,]\\d+)*)\\s*([A-Za-z]{3}|[\$€£₺])\\s*([A-Za-z]{3})?$")

    fun parse(rawQuery: String): CurrencyQuery? {
        val match = pattern.find(rawQuery.trim()) ?: return null
        val number = match.groupValues[1]
        val amount = Numbers.parse(if (thousands.matches(number)) number.replace(".", "") else number) ?: return null

        val fromRaw = match.groupValues[2]
        val from = symbolToCode[fromRaw.firstOrNull()] ?: fromRaw.uppercase()
        if (from.length != 3) return null

        val toRaw = match.groupValues[3]
        val to = toRaw.ifBlank { "TRY" }.uppercase()

        return CurrencyQuery(amount, from, to)
    }
}
