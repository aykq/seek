package org.aykq.quicksearch.ui

import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionBuilderTest {

    private fun app(pkg: String) = AppEntry(
        packageName = pkg,
        activityName = "$pkg.Main",
        label = pkg,
        normalizedLabel = pkg,
        isSystemApp = false,
    )

    private fun contact(id: Long, name: String) = ContactEntry(
        id = id,
        lookupKey = "lk$id",
        name = name,
        normalizedName = name.lowercase(),
        phoneNumber = "0",
        phoneNumberE164 = "+90$id",
        isMobile = true,
        photoUri = null,
        starred = true,
    )

    private fun compute(
        titleRes: Int = R.string.section_calculation,
        displayText: String = "15",
        sourceText: String? = "5*3",
        copyText: String? = "15",
    ) = SearchItem.Compute(titleRes, R.drawable.ic_conv_equals, displayText, sourceText, copyText)

    private fun input(
        query: String = "q",
        compute: SearchItem.Compute? = null,
        appRows: List<Scored<AppEntry>> = emptyList(),
        appStripEntries: List<AppEntry> = emptyList(),
        contacts: List<Scored<ContactEntry>> = emptyList(),
        favoriteContacts: List<ContactEntry> = emptyList(),
        expandedSections: Set<Section> = emptySet(),
        isEmptyQuery: Boolean = false,
    ) = SectionInput(
        query, compute, appRows, appStripEntries, contacts, favoriteContacts, expandedSections, isEmptyQuery,
    )

    private fun List<SearchItem>.appStrip() = filterIsInstance<SearchItem.AppStrip>().single()
    private fun List<SearchItem>.appGrid() = filterIsInstance<SearchItem.AppGrid>().single()

    @Test
    fun `query - apps section renders before contacts when app score higher`() {
        val items = SectionBuilder.build(
            input(
                query = "wh",
                appRows = listOf(Scored(app("com.whatsapp"), 800)),
                contacts = listOf(Scored(contact(1, "Ahmet White"), 600)),
            ),
        )
        val appIdx = items.indexOfFirst { it is SearchItem.AppStrip }
        val contactIdx = items.indexOfFirst { it is SearchItem.Contact }
        assertTrue("app strip missing", appIdx >= 0)
        assertTrue("contact row missing", contactIdx >= 0)
        assertTrue("apps must come before contacts", appIdx < contactIdx)
    }

    @Test
    fun `query - contacts section renders before apps when contact score higher`() {
        val items = SectionBuilder.build(
            input(
                appRows = listOf(Scored(app("com.a"), 300)),
                contacts = listOf(Scored(contact(1, "Ada"), 1000)),
            ),
        )
        val appIdx = items.indexOfFirst { it is SearchItem.AppStrip }
        val contactIdx = items.indexOfFirst { it is SearchItem.Contact }
        assertTrue("contacts must come before apps", contactIdx < appIdx)
    }

    @Test
    fun `query - separator inserted between two sections`() {
        val items = SectionBuilder.build(
            input(
                appRows = listOf(Scored(app("com.a"), 800)),
                contacts = listOf(Scored(contact(1, "Ada"), 800)),
            ),
        )
        assertEquals(1, items.filterIsInstance<SearchItem.Separator>().size)
    }

    @Test
    fun `query - no separator with a single section`() {
        val items = SectionBuilder.build(
            input(appRows = listOf(Scored(app("com.a"), 800))),
        )
        assertEquals(0, items.filterIsInstance<SearchItem.Separator>().size)
    }

    @Test
    fun `query - app strip is collapsed to four and shows a show-more row`() {
        val many = (1..6).map { Scored(app("com.app$it"), 700) }
        val items = SectionBuilder.build(input(appRows = many))
        assertEquals(SectionBuilder.APPS_COLLAPSED, items.appStrip().entries.size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.APPS })
    }

    @Test
    fun `query - expanded app strip grows to the hard cap and offers show-less`() {
        val many = (1..12).map { Scored(app("com.app$it"), 700) }
        val items = SectionBuilder.build(
            input(appRows = many, expandedSections = setOf(Section.APPS)),
        )
        assertEquals(SectionBuilder.APPS_CAP_QUERY, items.appStrip().entries.size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.APPS && it.expanded })
    }

    @Test
    fun `query - show more appears when contacts exceed collapsed cap`() {
        val many = (1..5L).map { Scored(contact(it, "C$it"), 700) }
        val items = SectionBuilder.build(input(contacts = many))
        assertEquals(SectionBuilder.CONTACTS_COLLAPSED, items.filterIsInstance<SearchItem.Contact>().size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.CONTACTS })
    }

    @Test
    fun `query - expanded contacts render up to the hard cap and drop show more`() {
        val many = (1..15L).map { Scored(contact(it, "C$it"), 700) }
        val items = SectionBuilder.build(
            input(contacts = many, expandedSections = setOf(Section.CONTACTS)),
        )
        assertEquals(SectionBuilder.CONTACTS_CAP_QUERY, items.filterIsInstance<SearchItem.Contact>().size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.CONTACTS && it.expanded })
    }

    @Test
    fun `query - empty state when nothing matches`() {
        val items = SectionBuilder.build(input(query = "zzznope"))
        assertEquals(listOf(SearchItem.EmptyState), items)
    }

    @Test
    fun `query - no empty state when a compute result is present`() {
        val c = compute()
        val items = SectionBuilder.build(input(query = "5*3", compute = c))
        assertEquals(listOf(SearchItem.Header(R.string.section_calculation), c), items)
    }

    @Test
    fun `compute section is always first and carries its own label`() {
        val c = compute()
        val items = SectionBuilder.build(
            input(query = "5*3", compute = c, appRows = listOf(Scored(app("com.a"), 800))),
        )
        assertEquals(SearchItem.Header(R.string.section_calculation), items[0])
        assertEquals(c, items[1])
    }

    @Test
    fun `compute section is separated from the section below it`() {
        val items = SectionBuilder.build(
            input(query = "5*3", compute = compute(), appRows = listOf(Scored(app("com.a"), 800))),
        )
        assertTrue("separator missing after compute", items[2] is SearchItem.Separator)
        assertEquals(SearchItem.Header(R.string.section_apps), items[3])
    }

    @Test
    fun `query - the first app strip slot is the enter target only without a compute result`() {
        val withoutCompute = SectionBuilder.build(input(appRows = listOf(Scored(app("com.a"), 800))))
        assertEquals(0, withoutCompute.appStrip().enterTargetIndex)

        val withCompute = SectionBuilder.build(
            input(compute = compute(), appRows = listOf(Scored(app("com.a"), 800))),
        )
        assertEquals(-1, withCompute.appStrip().enterTargetIndex)
    }

    @Test
    fun `empty query - favorite contacts render above the app grid`() {
        val items = SectionBuilder.build(
            input(
                query = "",
                appStripEntries = listOf(app("com.a"), app("com.b")),
                favoriteContacts = listOf(contact(1, "Mom"), contact(2, "Dad")),
                isEmptyQuery = true,
            ),
        )
        val contactIdx = items.indexOfFirst { it is SearchItem.Contact }
        val gridIdx = items.indexOfFirst { it is SearchItem.AppGrid }
        assertTrue(contactIdx in 0 until gridIdx)
    }

    @Test
    fun `empty query - contacts expand to all favorites and offer show-less`() {
        val items = SectionBuilder.build(
            input(
                query = "",
                favoriteContacts = (1..20L).map { contact(it, "Fav $it") },
                expandedSections = setOf(Section.CONTACTS),
                isEmptyQuery = true,
            ),
        )
        assertEquals(20, items.filterIsInstance<SearchItem.Contact>().size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.CONTACTS && it.expanded })
    }

    @Test
    fun `empty query - contacts capped at two with show more`() {
        val items = SectionBuilder.build(
            input(
                query = "",
                favoriteContacts = (1..6L).map { contact(it, "Fav $it") },
                isEmptyQuery = true,
            ),
        )
        assertEquals(SectionBuilder.EMPTY_CONTACTS, items.filterIsInstance<SearchItem.Contact>().size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.CONTACTS && !it.expanded })
    }

    @Test
    fun `empty query - app grid collapsed to eight with a show-more when the frecency list is longer`() {
        val items = SectionBuilder.build(
            input(
                query = "",
                appStripEntries = (1..15).map { app("com.app$it") },
                isEmptyQuery = true,
            ),
        )
        assertEquals(SectionBuilder.EMPTY_APP_COLLAPSED, items.appGrid().entries.size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.APPS })
    }

    @Test
    fun `empty query - expanded app grid grows to twenty and offers show-less`() {
        val items = SectionBuilder.build(
            input(
                query = "",
                appStripEntries = (1..30).map { app("com.app$it") },
                expandedSections = setOf(Section.APPS),
                isEmptyQuery = true,
            ),
        )
        assertEquals(SectionBuilder.APPS_CAP_EMPTY, items.appGrid().entries.size)
        assertTrue(items.any { it is SearchItem.Header && it.showMore == Section.APPS && it.expanded })
    }

    @Test
    fun `query - apps come first when both sections match equally well`() {
        val items = SectionBuilder.build(
            input(
                appRows = listOf(Scored(app("com.a"), 800)),
                contacts = listOf(Scored(contact(1, "Ada"), 800)),
            ),
        )
        assertTrue(items.indexOfFirst { it is SearchItem.AppStrip } < items.indexOfFirst { it is SearchItem.Contact })
    }
}
