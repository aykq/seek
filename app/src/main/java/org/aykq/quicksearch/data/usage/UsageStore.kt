package org.aykq.quicksearch.data.usage

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import org.aykq.quicksearch.search.FrecencyData
import java.io.File

@Serializable
data class UsageData(
    val launches: Map<String, FrecencyData> = emptyMap(),
    val computedAtMillis: Long = 0L,
)

@OptIn(ExperimentalSerializationApi::class)
class UsageStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "usage.pb")

    @Volatile
    private var cache: UsageData? = null

    private val _writes = MutableStateFlow(0)
    val writes: StateFlow<Int> = _writes.asStateFlow()

    @Synchronized
    fun read(): UsageData {
        cache?.let { return it }
        val loaded = if (!file.exists()) {
            UsageData()
        } else {
            runCatching { ProtoBuf.decodeFromByteArray<UsageData>(file.readBytes()) }.getOrDefault(UsageData())
        }
        cache = loaded
        return loaded
    }

    @Synchronized
    fun write(data: UsageData) {
        file.writeBytes(ProtoBuf.encodeToByteArray(data))
        cache = data
        _writes.value += 1
    }
}
