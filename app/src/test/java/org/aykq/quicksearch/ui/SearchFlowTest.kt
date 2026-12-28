package org.aykq.quicksearch.ui

import kotlinx.coroutines.flow.MutableStateFlow
import org.aykq.quicksearch.FakeContext
import org.aykq.quicksearch.compute.NumberStyle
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
        set("numberStyle", NumberStyle.DECIMAL_COMMA)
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
        assertEquals("0,3", item.displayText)
        assertEquals("0,3", item.copyText)
        assertEquals("0,1 + 0,2", item.sourceText)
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
        assertEquals("62,14 mph", result("100 kmh mph"))
    }

    @Test
    fun `currency result has Turkish separators, two decimals and the rate date`() {
        cacheRates()
        val item = compute("12,5 usd")!!
        assertEquals("500,00 TRY", item.displayText)
        assertEquals("500,00 TRY", item.copyText)
        assertEquals("12,5 USD  ·  2026-01-02", item.sourceText)
    }

    @Test
    fun `currency without rates shows nothing`() {
        assertNull(compute("100 usd"))
    }

    @Test
    fun `large products are not clamped`() {
        assertEquals("100.000.000.000.000", result("10000000*10000000"))
    }

    @Test
    fun `overflow does not show a made-up number`() {
        assertNotEquals("9.223372036854775E12", result("10^400"))
    }

    @Test
    fun `square root of a negative number is not zero`() {
        val shown = result("(-8)^0.5")
        assert(shown != "0") { "was $shown" }
    }

    @Test
    fun `calculator accepts a Turkish decimal comma`() {
        assertEquals("5", result("2,5*2"))
    }

    @Test
    fun `minus before a parenthesis is calculated`() {
        assertEquals("-5", result("-(2+3)"))
    }

    @Test
    fun `results that are not finite numbers show nothing`() {
        for (input in listOf("10^400", "-(10^400)", "(-8)^0.5", "1/(10^400)", "0^-1", "1" + "0".repeat(400))) {
            assertNull(input, compute(input))
        }
    }

    @Test
    fun `very small and very large results are not flattened or invented`() {
        assertEquals("1e-07", result("1/10000000"))
        assertEquals("0,001", result("1/1000"))
        assertEquals("0", result("0.1+0.2-0.3"))
        assertEquals("0", result("100.1-100-0.1"))
        assertEquals("1e-06", result("1.000001-1"))
        assertEquals("1", result("10000000000-9999999999"))
        assertEquals("0,5", result("1000000000.5-1000000000"))
        assertEquals("1", result("9007199254740991-9007199254740990"))
        assertEquals("0", result("1/3+1/3+1/3-1"))
        assertEquals("9,007e+15", result("2^53"))
        assertEquals("1e+300", result("10^300"))
    }

    @Test
    fun `a lone dot before three digits groups thousands in the calculator`() {
        assertEquals("1,234", result("1,234"))
        assertEquals("1", result("1,000"))
        assertEquals("1.000", result("1.000"))
        assertEquals("2.468", result("1.234*2"))
        assertEquals("0,25", result("0.125*2"))
        assertNull(compute("2,,3"))
    }

    @Test
    fun `two separators are read as grouping in the calculator`() {
        assertEquals("1.235,56", result("1.234,56+1"))
        assertEquals("1.234.568", result("1,234,567+1"))
        assertNull(compute("12.34,5+1"))
    }

    @Test
    fun `decimal point style applies to every kind of result`() {
        cacheRates()
        set("numberStyle", NumberStyle.DECIMAL_POINT)
        assertEquals("49,360.00 TRY", result("1,234 usd"))
        assertEquals("3,785.41 mL", result("1 gal ml"))
        assertEquals("2.468", result("1.234*2"))
        assertEquals("1.234 × 2", compute("1.234*2")!!.sourceText)
    }

    @Test
    fun `negated parentheses follow operator precedence`() {
        assertEquals("-2", result("10/-(2+3)"))
        assertEquals("0,25", result("2^-(1+1)"))
        assertEquals("-25", result("-(2+3)^2"))
        assertEquals("-6", result("2*-(3)"))
        assertEquals("2", result("-(-(2))"))
        assertEquals("1", result("-(2)+3"))
        assertEquals("-4", result("-2^2"))
    }

    @Test
    fun `a currency amount too large to hold shows nothing`() {
        cacheRates()
        assertNull(compute("9".repeat(400) + " usd"))
        assertNull(compute("17" + "9".repeat(307) + " usd"))
    }

    @Test
    fun `the echoed amount shows how the number was read`() {
        cacheRates()
        assertEquals("1234 m", compute("1.234 m cm")!!.sourceText)
        assertEquals("1234 USD  ·  2026-01-02", compute("1.234 usd")!!.sourceText)
    }

    @Test
    fun `dotless and dotted i find the same app on a Turkish phone`() {
        set("apps", listOf(app("Işık"), app("İnternet")))
        assertEquals(listOf("Işık"), appNames("ISIK"))
        assertEquals(listOf("İnternet"), appNames("internet"))
    }

    @Test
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
    fun `trailing space keeps the exact name first`() {
        set("apps", listOf(app("Maps"), app("Maps Go")))
        assertEquals("Maps", appNames("maps ").first())
    }
}
