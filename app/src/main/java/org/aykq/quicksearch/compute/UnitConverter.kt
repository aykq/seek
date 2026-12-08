package org.aykq.quicksearch.compute

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

enum class UnitCategory { LENGTH, MASS, TEMPERATURE, VOLUME, AREA, SPEED, DATA }

object UnitConverter {

    data class Result(
        val displayText: String,
        val copyText: String,
        val sourceText: String,
        val category: UnitCategory,
    )

    private data class UnitDef(
        val key: String,
        val category: UnitCategory,
        val factor: Double,
        val symbol: String,
    )

    private val pattern = Regex("^(-?\\d+(?:[.,]\\d+)?)\\s*([^\\s\\d]+\\d?)(?:\\s+(?:to\\s+|in\\s+)?([^\\s\\d]+\\d?))?$")

    // Keys must exist in [units]; a missing entry means "no implicit target".
    private val defaultTargets = mapOf(
        "mm" to "in", "cm" to "in", "m" to "ft", "km" to "mi",
        "in" to "m", "ft" to "m", "yd" to "m", "mi" to "km", "nmi" to "km",
        "c" to "f", "f" to "c", "k" to "c",
        "mps" to "kmh", "kmh" to "mps", "kn" to "kmh", "mph" to "kmh",
        "ha" to "acre", "acre" to "ha",
        "l" to "gal", "gal" to "l",
        "kg" to "lb", "lb" to "kg", "g" to "oz", "oz" to "g",
    )

    private val units: Map<String, UnitDef> = buildMap {
        fun unit(key: String, category: UnitCategory, factor: Double, symbol: String, vararg aliases: String) {
            val def = UnitDef(key, category, factor, symbol)
            put(key, def)
            aliases.forEach { put(it, def) }
        }

        unit("m", UnitCategory.LENGTH, 1.0, "m", "metre", "meter")
        unit("km", UnitCategory.LENGTH, 1000.0, "km", "kilometre", "kilometer")
        unit("cm", UnitCategory.LENGTH, 0.01, "cm", "santimetre", "centimeter")
        unit("mm", UnitCategory.LENGTH, 0.001, "mm", "milimetre", "millimeter")
        unit("mi", UnitCategory.LENGTH, 1609.344, "mi", "mil", "mile", "miles")
        unit("ft", UnitCategory.LENGTH, 0.3048, "ft", "fit", "foot", "feet")
        unit("in", UnitCategory.LENGTH, 0.0254, "in", "inç", "inch", "inches")
        unit("yd", UnitCategory.LENGTH, 0.9144, "yd", "yarda", "yard")
        unit("nmi", UnitCategory.LENGTH, 1852.0, "nmi", "denizmili")

        unit("g", UnitCategory.MASS, 1.0, "g", "gram")
        unit("kg", UnitCategory.MASS, 1000.0, "kg", "kilo", "kilogram")
        unit("t", UnitCategory.MASS, 1_000_000.0, "t", "ton", "tonne")
        unit("lb", UnitCategory.MASS, 453.59237, "lb", "lbs", "pound", "libre")
        unit("oz", UnitCategory.MASS, 28.349523125, "oz", "ons", "ounce")

        unit("c", UnitCategory.TEMPERATURE, 1.0, "°C", "°c", "celsius", "santigrat")
        unit("f", UnitCategory.TEMPERATURE, 1.0, "°F", "°f", "fahrenheit")
        unit("k", UnitCategory.TEMPERATURE, 1.0, "K", "kelvin")

        unit("l", UnitCategory.VOLUME, 1.0, "L", "lt", "litre", "liter")
        unit("ml", UnitCategory.VOLUME, 0.001, "mL", "mililitre", "milliliter")
        unit("gal", UnitCategory.VOLUME, 3.785411784, "gal", "galon", "gallon")
        unit("qt", UnitCategory.VOLUME, 0.946352946, "qt", "quart")
        unit("pt", UnitCategory.VOLUME, 0.473176473, "pt", "pint")
        unit("floz", UnitCategory.VOLUME, 0.0295735295625, "fl oz")

        unit("m2", UnitCategory.AREA, 1.0, "m²", "m²")
        unit("km2", UnitCategory.AREA, 1_000_000.0, "km²", "km²")
        unit("cm2", UnitCategory.AREA, 0.0001, "cm²", "cm²")
        unit("ft2", UnitCategory.AREA, 0.09290304, "ft²", "ft²")
        unit("yd2", UnitCategory.AREA, 0.83612736, "yd²", "yd²")
        unit("acre", UnitCategory.AREA, 4046.8564224, "acre", "akre")
        unit("ha", UnitCategory.AREA, 10_000.0, "ha", "hektar", "hectare")

        unit("mps", UnitCategory.SPEED, 1.0, "m/s", "m/s")
        unit("kmh", UnitCategory.SPEED, 1000.0 / 3600.0, "km/h", "km/h", "kph")
        unit("mph", UnitCategory.SPEED, 1609.344 / 3600.0, "mph", "mi/h")
        unit("kn", UnitCategory.SPEED, 1852.0 / 3600.0, "kn", "knot", "knots")

        unit("b", UnitCategory.DATA, 1.0, "B", "byte", "bayt")
        unit("kb", UnitCategory.DATA, 1024.0, "KB", "kilobyte")
        unit("mb", UnitCategory.DATA, 1024.0 * 1024, "MB", "megabyte")
        unit("gb", UnitCategory.DATA, 1024.0 * 1024 * 1024, "GB", "gigabyte")
        unit("tb", UnitCategory.DATA, 1024.0 * 1024 * 1024 * 1024, "TB", "terabyte")
        unit("bit", UnitCategory.DATA, 0.125, "bit")
        unit("kbit", UnitCategory.DATA, 1024 * 0.125, "Kbit")
        unit("mbit", UnitCategory.DATA, 1024.0 * 1024 * 0.125, "Mbit")
        unit("gbit", UnitCategory.DATA, 1024.0 * 1024 * 1024 * 0.125, "Gbit")
    }

    fun convert(input: String): Result? {
        val match = pattern.find(input.trim()) ?: return null
        val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null

        val from = units[match.groupValues[2].lowercase(Locale.ROOT)] ?: return null
        val targetToken = match.groupValues[3].lowercase(Locale.ROOT)
        val to = if (targetToken.isEmpty()) {
            units[defaultTargets[from.key] ?: return null]
        } else {
            units[targetToken]
        } ?: return null
        if (from.category != to.category) return null

        val value = if (from.category == UnitCategory.TEMPERATURE) {
            fromCelsius(toCelsius(amount, from.key), to.key)
        } else {
            amount * from.factor / to.factor
        }
        if (!value.isFinite()) return null

        val formatted = "${format(value)} ${to.symbol}"
        return Result(
            displayText = formatted,
            copyText = formatted,
            sourceText = "${format(amount)} ${from.symbol}",
            category = from.category,
        )
    }

    private fun toCelsius(value: Double, key: String): Double = when (key) {
        "f" -> (value - 32.0) * 5.0 / 9.0
        "k" -> value - 273.15
        else -> value
    }

    private fun fromCelsius(celsius: Double, key: String): Double = when (key) {
        "f" -> celsius * 9.0 / 5.0 + 32.0
        "k" -> celsius + 273.15
        else -> celsius
    }

    private fun format(value: Double): String {
        val magnitude = abs(value)
        if (magnitude != 0.0 && (magnitude < 0.01 || magnitude >= 1e12)) {
            return String.format(Locale.US, "%.4g", value)
        }
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == floor(rounded)) {
            rounded.toLong().toString()
        } else {
            rounded.toString().trimEnd('0').trimEnd('.')
        }
    }
}
