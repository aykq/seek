package org.aykq.quicksearch.ui

import kotlinx.coroutines.flow.MutableStateFlow
import org.aykq.quicksearch.FakeContext
import org.aykq.quicksearch.compute.RatesRepository
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.frecency.FrecencyStore
import org.aykq.quicksearch.search.FrecencyData
import org.aykq.quicksearch.search.Normalizer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale

class SearchFlowTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val originalLocale = Locale.getDefault()
    private lateinit var viewModel: SearchViewModel
    private lateinit var items: MutableStateFlow<List<SearchItem>>
    private lateinit var frecency: FrecencyStore

    @Before
    fun setUp() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        val context = FakeContext(folder.root)
        items = MutableStateFlow(emptyList())
        frecency = FrecencyStore(context)
        // The real constructor needs a PackageManager and starts device queries, so state is injected instead.
        viewModel = allocate()
        set("appContext", context)
        set("frecencyStore", frecency)
        set("ratesRepository", RatesRepository(context, OkHttpClient()))
        set("apps", emptyList<AppEntry>())
        set("contacts", emptyList<ContactEntry>())
        set("systemLaunches", emptyMap<String, FrecencyData>())
        set("query", "")
        set("expandedSections", mutableSetOf<Section>())
        set("emptyExpanded", emptySet<Section>())
        set("_items", items)
    }

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    private fun allocate(): SearchViewModel {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        val method = unsafeClass.getMethod("allocateInstance", Class::class.java)
        return method.invoke(unsafe, SearchViewModel::class.java) as SearchViewModel
    }

    private fun set(name: String, value: Any) {
        SearchViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }.set(viewModel, value)
    }

    private fun app(label: String) =
        AppEntry("pkg.$label", "Main", label, Normalizer.normalize(label), false)

    private fun contact(id: Long, name: String, starred: Boolean = false) = ContactEntry(
        id, "key$id", name, Normalizer.normalize(name), "0500 000 00 0$id", "+90500000000$id", true, null, starred,
    )

    private fun cacheRates() = File(folder.root, "rates.json").writeText(
        """{"base":"EUR","date":"2026-01-02","rates":{"EUR":1.0,"USD":1.25,"TRY":50.0},"fetchedAtMillis":0}""",
    )

    private fun compute(query: String): SearchItem.Compute? {
        viewModel.setQuery(query)
        return viewModel.computeItemOrNull()
    }

    private fun result(query: String) = compute(query)?.displayText

    private fun appNames(query: String): List<String> {
        viewModel.setQuery(query)
        return items.value.filterIsInstance<SearchItem.AppStrip>().flatMap { it.entries }.map { it.label }
    }

    @Test
    fun `calculator result is shown and copyable`() {
        val item = compute("=0.1+0.2")!!
        assertEquals("0.3", item.displayText)
        assertEquals("0.3", item.copyText)
        assertEquals("0.1+0.2", item.sourceText)
    }

    @Test
    fun `half-typed expression shows nothing`() {
        assertNull(compute("2+"))
        assertNull(compute("(2+3"))
    }

    @Test
    fun `division by zero shows a message that cannot be copied`() {
        val item = compute("10/0")!!
        assertNull(item.copyText)
        assertEquals("Undefined (division by zero)", item.displayText)
    }

    @Test
    fun `speed pairs are converted as units, not looked up as currencies`() {
        cacheRates()
        assertEquals("62.14 mph", result("100 kmh mph"))
    }

    @Test
    fun `currency result has a dot separator, two decimals and the rate date`() {
        cacheRates()
        val item = compute("12,5 usd")!!
        assertEquals("500.00 TRY", item.displayText)
        assertEquals("500.00 TRY", item.copyText)
        assertEquals("12.5 USD  ·  2026-01-02", item.sourceText)
    }

    @Test
    fun `currency without rates shows nothing`() {
        assertNull(compute("100 usd"))
    }

    @Test
    @Ignore("BUG: Math.round saturates and 1e14 is shown as 9.223372036854775E12")
    fun `large products are not clamped`() {
        assertEquals("100000000000000", result("10000000*10000000"))
    }

    @Test
    @Ignore("BUG: overflow shows 9.223372036854775E12 instead of an error or infinity")
    fun `overflow does not show a made-up number`() {
        assertNotEquals("9.223372036854775E12", result("10^400"))
    }

    @Test
    @Ignore("BUG: an undefined result (NaN) is shown as 0")
    fun `square root of a negative number is not zero`() {
        val shown = result("(-8)^0.5")
        assert(shown != "0") { "was $shown" }
    }

    @Test
    @Ignore("BUG: the calculator ignores a decimal comma that units and currency accept")
    fun `calculator accepts a Turkish decimal comma`() {
        assertEquals("5", result("2,5*2"))
    }

    @Test
    @Ignore("BUG: unary minus before a parenthesis gives no result")
    fun `minus before a parenthesis is calculated`() {
        assertEquals("-5", result("-(2+3)"))
    }

    @Test
    fun `dotless and dotted i find the same app on a Turkish phone`() {
        set("apps", listOf(app("Işık"), app("İnternet")))
        assertEquals(listOf("Işık"), appNames("ISIK"))
        assertEquals(listOf("İnternet"), appNames("internet"))
    }

    @Test
    @Ignore("BUG: the query is not trimmed, so one letter plus a space finds nothing")
    fun `trailing space does not lose the match`() {
        set("apps", listOf(app("Chrome")))
        assertEquals(listOf("Chrome"), appNames("c "))
    }

    @Test
    fun `usage boost does not lift a weak match over a much better one`() {
        set("apps", listOf(app("Maps"), app("Google Maps")))
        frecency.recordEvent("pkg.Google Maps")
        assertEquals(listOf("Maps", "Google Maps"), appNames("maps"))
    }

    @Test
    fun `equally good matches are ordered by usage, then name`() {
        set("apps", listOf(app("Note B"), app("Note C"), app("Note A")))
        assertEquals(listOf("Note A", "Note B", "Note C"), appNames("note"))
        frecency.recordEvent("pkg.Note C")
        assertEquals(listOf("Note C", "Note A", "Note B"), appNames("note"))
    }

    @Test
    fun `empty query lists only starred contacts and hides Seek itself`() {
        set("contacts", listOf(contact(1, "Ada", starred = true), contact(2, "Bora")))
        set("apps", listOf(AppEntry("org.aykq.quicksearch", "Main", "Seek", "seek", false), app("Maps")))
        viewModel.setQuery(" ")
        val names = items.value.filterIsInstance<SearchItem.Contact>().map { it.entry.name }
        assertEquals(listOf("Ada"), names)
        assertEquals("Maps", viewModel.firstAppOrNull()!!.label)
        assertEquals(1, items.value.filterIsInstance<SearchItem.AppGrid>().single().entries.size)
    }

    @Test
    @Ignore("BUG: a trailing space drops an exact name to a fuzzy match, so a longer name ranks first")
    fun `trailing space keeps the exact name first`() {
        set("apps", listOf(app("Maps"), app("Maps Go")))
        assertEquals("Maps", appNames("maps ").first())
    }
}
