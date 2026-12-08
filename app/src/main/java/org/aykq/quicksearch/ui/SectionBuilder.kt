package org.aykq.quicksearch.ui

import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry

data class Scored<T>(val value: T, val score: Int)

enum class Section { APPS, CONTACTS }

data class SectionInput(
    val query: String,
    val compute: SearchItem.Compute?,
    val appRows: List<Scored<AppEntry>>,
    val appStripEntries: List<AppEntry>,
    val contacts: List<Scored<ContactEntry>>,
    val favoriteContacts: List<ContactEntry>,
    val expandedSections: Set<Section>,
    val isEmptyQuery: Boolean,
)

object SectionBuilder {

    const val APPS_COLLAPSED = 4
    const val CONTACTS_COLLAPSED = 2
    const val APPS_CAP_QUERY = 8
    const val CONTACTS_CAP_QUERY = 10

    const val EMPTY_CONTACTS = 2
    const val EMPTY_APP_COLLAPSED = 8
    const val APPS_CAP_EMPTY = 20

    private const val APPS_BONUS = 8
    private const val CONTACTS_BONUS = 4

    fun build(input: SectionInput): List<SearchItem> {
        val sections = mutableListOf<List<SearchItem>>()
        input.compute?.let { sections += listOf(SearchItem.Header(it.titleRes), it) }
        sections += if (input.isEmptyQuery) buildEmptyQuery(input) else buildQuery(input)

        val out = mutableListOf<SearchItem>()
        if (sections.isEmpty()) {
            if (!input.isEmptyQuery && input.query.isNotBlank()) out += SearchItem.EmptyState
            return out
        }
        emitWithSeparators(sections, out)
        return out
    }

    private fun buildEmptyQuery(input: SectionInput): List<List<SearchItem>> {
        val sections = mutableListOf<List<SearchItem>>()

        if (input.favoriteContacts.isNotEmpty()) {
            val expanded = Section.CONTACTS in input.expandedSections
            val shown = if (expanded) input.favoriteContacts else input.favoriteContacts.take(EMPTY_CONTACTS)
            val toggle = Section.CONTACTS.takeIf { input.favoriteContacts.size > EMPTY_CONTACTS }
            sections.add(
                buildList {
                    add(SearchItem.Header(R.string.section_contacts, toggle, expanded))
                    shown.forEach { add(SearchItem.Contact(it)) }
                },
            )
        }

        if (input.appStripEntries.isNotEmpty()) {
            val expanded = Section.APPS in input.expandedSections
            val cap = if (expanded) APPS_CAP_EMPTY else EMPTY_APP_COLLAPSED
            sections.add(
                buildList {
                    val toggle = Section.APPS.takeIf { input.appStripEntries.size > EMPTY_APP_COLLAPSED }
                    add(SearchItem.Header(R.string.section_apps, toggle, expanded))
                    add(SearchItem.AppGrid(input.appStripEntries.take(cap)))
                },
            )
        }

        return sections
    }

    private fun buildQuery(input: SectionInput): List<List<SearchItem>> {
        val built = mutableListOf<Pair<Int, List<SearchItem>>>()

        if (input.appRows.isNotEmpty()) {
            val expanded = Section.APPS in input.expandedSections
            val cap = if (expanded) APPS_CAP_QUERY else APPS_COLLAPSED
            val shown = input.appRows.take(cap).map { it.value }
            val key = input.appRows.maxOf { it.score } + APPS_BONUS
            val enterTargetIndex = if (input.compute == null) 0 else -1
            val items = buildList {
                val toggle = Section.APPS.takeIf { input.appRows.size > APPS_COLLAPSED }
                add(SearchItem.Header(R.string.section_apps, toggle, expanded))
                add(SearchItem.AppStrip(shown, enterTargetIndex, input.query))
            }
            built.add(key to items)
        }

        if (input.contacts.isNotEmpty()) {
            val expanded = Section.CONTACTS in input.expandedSections
            val cap = if (expanded) CONTACTS_CAP_QUERY else CONTACTS_COLLAPSED
            val shown = input.contacts.take(cap)
            val key = input.contacts.maxOf { it.score } + CONTACTS_BONUS
            val items = buildList {
                val toggle = Section.CONTACTS.takeIf { input.contacts.size > CONTACTS_COLLAPSED }
                add(SearchItem.Header(R.string.section_contacts, toggle, expanded))
                shown.forEach { add(SearchItem.Contact(it.value, input.query)) }
            }
            built.add(key to items)
        }

        return built.sortedByDescending { it.first }.map { it.second }
    }

    private fun emitWithSeparators(sections: List<List<SearchItem>>, out: MutableList<SearchItem>) {
        var separatorId = 1
        sections.forEachIndexed { index, items ->
            if (index > 0) out += SearchItem.Separator(separatorId++)
            out += items
        }
    }
}
