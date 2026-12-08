package org.aykq.quicksearch.data.contacts

import android.content.Context
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import java.io.File

@OptIn(ExperimentalSerializationApi::class)
class ContactCache(private val context: Context) {

    private val file: File get() = File(context.filesDir, "contacts.pb")

    fun read(): ContactIndexData {
        if (!file.exists()) return ContactIndexData()
        return runCatching { ProtoBuf.decodeFromByteArray<ContactIndexData>(file.readBytes()) }
            .getOrDefault(ContactIndexData())
    }

    fun write(data: ContactIndexData) {
        file.writeBytes(ProtoBuf.encodeToByteArray(data))
    }
}
