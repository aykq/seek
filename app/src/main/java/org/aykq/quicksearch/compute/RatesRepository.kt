package org.aykq.quicksearch.compute

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

@Serializable
data class RatesData(
    val base: String,
    val date: String,
    val rates: Map<String, Double>,
    val fetchedAtMillis: Long,
)

@Serializable
private data class FrankfurterResponse(val base: String, val date: String, val rates: Map<String, Double>)

class RatesRepository(private val context: Context, private val client: OkHttpClient) {

    private val file: File get() = File(context.filesDir, "rates.json")
    private val json = Json { ignoreUnknownKeys = true }

    fun readCache(): RatesData? = runCatching {
        if (!file.exists()) return null
        json.decodeFromString<RatesData>(file.readText())
    }.getOrNull()

    fun fetchAndCache(): RatesData? = runCatching {
        val request = Request.Builder().url("https://api.frankfurter.app/latest?base=EUR").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            val parsed = json.decodeFromString<FrankfurterResponse>(body)
            val data = RatesData(
                base = parsed.base,
                date = parsed.date,
                rates = parsed.rates + (parsed.base to 1.0),
                fetchedAtMillis = System.currentTimeMillis(),
            )
            file.writeText(json.encodeToString(data))
            data
        }
    }.getOrNull()

    fun convert(amount: Double, from: String, to: String): Pair<Double, RatesData>? {
        val data = readCache() ?: return null
        val fromRate = data.rates[from] ?: return null
        val toRate = data.rates[to] ?: return null
        val eurAmount = amount / fromRate
        return (eurAmount * toRate) to data
    }
}
