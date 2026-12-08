package org.aykq.quicksearch.data.frecency

import android.content.Context
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import org.aykq.quicksearch.search.Frecency
import org.aykq.quicksearch.search.FrecencyData
import java.io.File

@Serializable
data class FrecencyStoreData(val entries: Map<String, FrecencyData> = emptyMap())

@OptIn(ExperimentalSerializationApi::class)
class FrecencyStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "frecency.pb")

    @Volatile
    private var cache: FrecencyStoreData? = null

    @Synchronized
    fun read(): FrecencyStoreData {
        cache?.let { return it }
        val loaded = if (!file.exists()) {
            FrecencyStoreData()
        } else {
            runCatching { ProtoBuf.decodeFromByteArray<FrecencyStoreData>(file.readBytes()) }
                .getOrDefault(FrecencyStoreData())
        }
        cache = loaded
        return loaded
    }

    @Synchronized
    fun recordEvent(key: String, timestampMillis: Long = System.currentTimeMillis()) {
        val current = read()
        val existing = current.entries[key] ?: FrecencyData()
        val updated = current.copy(entries = current.entries + (key to Frecency.recordEvent(existing, timestampMillis)))
        cache = updated
        file.writeBytes(ProtoBuf.encodeToByteArray(updated))
    }

    fun scoreFor(key: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val data = read().entries[key] ?: return 0L
        return Frecency.score(data, nowMillis)
    }
}
