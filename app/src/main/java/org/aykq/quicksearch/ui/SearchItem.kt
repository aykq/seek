package org.aykq.quicksearch.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry

sealed class SearchItem {
    data class Header(
        @StringRes val titleRes: Int,
        val showMore: Section? = null,
        val expanded: Boolean = false,
    ) : SearchItem()
    data class Contact(val entry: ContactEntry, val query: String = "") : SearchItem()

    data class AppStrip(
        val entries: List<AppEntry>,
        val enterTargetIndex: Int = -1,
        val query: String = "",
    ) : SearchItem()

    data class AppGrid(val entries: List<AppEntry>) : SearchItem()

    data class Compute(
        @StringRes val titleRes: Int,
        @DrawableRes val iconRes: Int,
        val displayText: String,
        val sourceText: String?,
        val copyText: String?,
    ) : SearchItem()

    data class Separator(val id: Int) : SearchItem()

    object EmptyState : SearchItem()
}
