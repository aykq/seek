package org.aykq.quicksearch.data.apps

import kotlinx.serialization.Serializable

@Serializable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val normalizedLabel: String,
    val isSystemApp: Boolean,
)

@Serializable
data class AppIndexData(val apps: List<AppEntry> = emptyList())
