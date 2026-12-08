package org.aykq.quicksearch.data.apps

import android.content.Context
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import java.io.File

@OptIn(ExperimentalSerializationApi::class)
class AppIndexCache(private val context: Context) {

    private val file: File get() = File(context.filesDir, "apps.pb")

    fun read(): AppIndexData {
        if (!file.exists()) return AppIndexData()
        return runCatching { ProtoBuf.decodeFromByteArray<AppIndexData>(file.readBytes()) }
            .getOrDefault(AppIndexData())
    }

    fun write(data: AppIndexData) {
        file.writeBytes(ProtoBuf.encodeToByteArray(data))
    }
}
