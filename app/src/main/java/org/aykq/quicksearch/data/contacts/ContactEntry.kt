package org.aykq.quicksearch.data.contacts

import kotlinx.serialization.Serializable

@Serializable
data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val normalizedName: String,
    val phoneNumber: String,
    val phoneNumberE164: String,
    val isMobile: Boolean,
    val photoUri: String?,
    val starred: Boolean,
    // Must stay last with a default: ProtoBuf field numbers follow declaration order.
    val photoVersion: String? = null,
)

@Serializable
data class ContactIndexData(val contacts: List<ContactEntry> = emptyList())
