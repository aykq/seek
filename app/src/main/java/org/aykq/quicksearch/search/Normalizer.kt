package org.aykq.quicksearch.search

object Normalizer {

    private val TURKISH_MAP = mapOf(
        'İ' to 'i', 'I' to 'i', 'ı' to 'i', 'i' to 'i',
        'Ğ' to 'g', 'ğ' to 'g',
        'Ş' to 's', 'ş' to 's',
        'Ö' to 'o', 'ö' to 'o',
        'Ü' to 'u', 'ü' to 'u',
        'Ç' to 'c', 'ç' to 'c',
    )

    fun normalize(input: String): String {
        val result = StringBuilder(input.length)
        for (char in input) {
            val mapped = TURKISH_MAP[char]
            when {
                mapped != null -> result.append(mapped)
                char in 'A'..'Z' -> result.append(char + 32)
                else -> result.append(char)
            }
        }
        return result.toString()
    }
}
