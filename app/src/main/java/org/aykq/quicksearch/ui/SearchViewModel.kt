package org.aykq.quicksearch.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.apps.AppIndex
import org.aykq.quicksearch.data.apps.AppIndexCache
import org.aykq.quicksearch.data.apps.AppIndexData
import org.aykq.quicksearch.data.contacts.ContactCache
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.contacts.ContactIndex
import org.aykq.quicksearch.data.contacts.ContactIndexData
import org.aykq.quicksearch.data.frecency.FrecencyStore
import org.aykq.quicksearch.data.usage.UsageStatsSource
import org.aykq.quicksearch.data.usage.UsageStore
import org.aykq.quicksearch.search.Frecency
import org.aykq.quicksearch.search.FrecencyData
import org.aykq.quicksearch.search.UsageScoring
import org.aykq.quicksearch.work.UsageWorker
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.drop
import org.aykq.quicksearch.compute.CalcResult
import org.aykq.quicksearch.compute.Calculator
import org.aykq.quicksearch.compute.CurrencyParser
import org.aykq.quicksearch.compute.NumberStyle
import org.aykq.quicksearch.compute.RatesRepository
import org.aykq.quicksearch.compute.UnitCategory
import org.aykq.quicksearch.compute.UnitConverter
import org.aykq.quicksearch.R
import org.aykq.quicksearch.search.SearchEngine
import org.aykq.quicksearch.search.SearchableApp
import org.aykq.quicksearch.search.SearchableContact
import org.aykq.quicksearch.settings.SettingsActivity
import java.util.Locale

class SearchViewModel(
    private val appContext: Context,
    private val appIndexCache: AppIndexCache,
    private val contactCache: ContactCache,
    private val frecencyStore: FrecencyStore,
    private val usageStore: UsageStore,
    private val ratesRepository: RatesRepository,
    private val packageManager: PackageManager,
    private val appScope: CoroutineScope,
    private val onContactPhotoChanged: (String) -> Unit,
) : ViewModel() {

    @Volatile
    private var apps: List<AppEntry> = emptyList()

    @Volatile
    private var systemLaunches: Map<String, FrecencyData> = emptyMap()

    @Volatile
    private var contacts: List<ContactEntry> = emptyList()

    @Volatile
    private var numberStyle: NumberStyle = NumberStyle.of(null, Locale.getDefault(Locale.Category.FORMAT))

    private var query: String = ""

    private val expandedSections = mutableSetOf<Section>()

    private var emptyExpanded: Set<Section> = emptySet()

    private val _items = MutableStateFlow<List<SearchItem>>(emptyList())
    val items: StateFlow<List<SearchItem>> = _items.asStateFlow()

    init {
        viewModelScope.launch {
            usageStore.writes.drop(1).collect { refreshUsageInBackground() }
        }
        appScope.launch {
            apps = appIndexCache.read().apps
            contacts = contactCache.read().contacts
            frecencyStore.read()
            rebuild()
            refreshUsageInBackground()
            refreshContactsInBackground()

            val fresh = AppIndex.queryAll(packageManager)
            if (fresh != apps) {
                apps = fresh
                appIndexCache.write(AppIndexData(fresh))
                rebuild()
            }
        }
    }

    fun refreshUsageInBackground() {
        appScope.launch {
            val fresh = if (UsageStatsSource.hasAccess(appContext)) {
                val data = usageStore.read()
                if (System.currentTimeMillis() - data.computedAtMillis > USAGE_STALE_MS) {
                    UsageWorker.runOnce(appContext)
                }
                data.launches
            } else {
                emptyMap()
            }
            if (fresh != systemLaunches) {
                systemLaunches = fresh
                rebuild()
            }
        }
    }

    fun refreshNumberStyleInBackground() {
        appScope.launch {
            val fresh = SettingsActivity.numberStyle(appContext)
            if (fresh != numberStyle) {
                numberStyle = fresh
                rebuild()
            }
        }
    }

    private fun appScore(packageName: String, nowMillis: Long): Long = UsageScoring.combined(
        systemScore = systemLaunches[packageName]?.let { Frecency.score(it, nowMillis) } ?: 0L,
        inAppScore = frecencyStore.scoreFor(packageName, nowMillis),
    )

    fun setQuery(newQuery: String) {
        query = newQuery
        expandedSections.clear()
        rebuild()
    }

    fun toggleSection(section: Section) {
        if (query.isBlank()) {
            emptyExpanded = if (section in emptyExpanded) emptyExpanded - section else emptyExpanded + section
        } else if (!expandedSections.add(section)) {
            expandedSections.remove(section)
        }
        rebuild()
    }

    fun refreshContactsInBackground() {
        if (!hasContactsPermission()) {
            if (contacts.isNotEmpty()) {
                contacts = emptyList()
                rebuild()
            }
            return
        }
        appScope.launch {
            val fresh = ContactIndex.queryAll(appContext)
            if (fresh != contacts) {
                val previousPhotos = contacts.associate { it.lookupKey to (it.photoUri to it.photoVersion) }
                contacts = fresh
                contactCache.write(ContactIndexData(fresh))
                fresh.forEach { entry ->
                    val previous = previousPhotos[entry.lookupKey]
                    if (previous != (entry.photoUri to entry.photoVersion)) onContactPhotoChanged(entry.lookupKey)
                }
                rebuild()
            }
        }
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun isWhatsAppInstalled(): Boolean = listOf("com.whatsapp", "com.whatsapp.w4b").any { pkg ->
        try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: NameNotFoundException) {
            false
        }
    }

    fun firstAppOrNull(): AppEntry? = _items.value.firstNotNullOfOrNull { item ->
        when (item) {
            is SearchItem.AppStrip -> item.entries.firstOrNull()
            is SearchItem.AppGrid -> item.entries.firstOrNull()
            else -> null
        }
    }

    fun computeItemOrNull(): SearchItem.Compute? =
        _items.value.firstNotNullOfOrNull { it as? SearchItem.Compute }

    fun launchIntentFor(entry: AppEntry): Intent = Intent().apply {
        component = ComponentName(entry.packageName, entry.activityName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun recordContactOpen(entry: ContactEntry) {
        frecencyStore.recordEvent(contactKey(entry))
    }

    private fun contactKey(entry: ContactEntry) = "contact:${entry.lookupKey}"

    fun isSectionExpanded(section: Section): Boolean =
        section in (if (query.isBlank()) emptyExpanded else expandedSections)

    fun collapseEmptySections() {
        if (emptyExpanded.isEmpty()) return
        emptyExpanded = emptySet()
        rebuild()
    }

    fun recordOpen(packageName: String) {
        frecencyStore.recordEvent(packageName)
    }

    private fun rebuild() {
        _items.value = SectionBuilder.build(buildInput())
    }

    private fun buildInput(): SectionInput {
        val isEmpty = query.isBlank()
        val now = System.currentTimeMillis()
        val appScores = apps.associate { it.packageName to appScore(it.packageName, now) }
        if (isEmpty) {
            return SectionInput(
                query = "",
                compute = null,
                appRows = emptyList(),
                appStripEntries = apps
                    .filter { it.packageName != appContext.packageName }
                    .sortedByDescending { appScores[it.packageName] ?: 0L },
                contacts = emptyList(),
                favoriteContacts = contacts
                    .filter { it.starred }
                    .sortedByDescending { frecencyStore.scoreFor(contactKey(it)) },
                expandedSections = emptyExpanded,
                isEmptyQuery = true,
            )
        }

        val computeItem = computeResultFor(query)

        val contactsById = contacts.associateBy { it.id }
        val searchableContacts = contacts.map {
            SearchableContact(it.id, it.name, it.normalizedName, frecencyStore.scoreFor(contactKey(it)))
        }
        val scoredContacts = SearchEngine.searchContacts(query, searchableContacts)
            .mapNotNull { scored -> contactsById[scored.contact.id]?.let { Scored(it, scored.score) } }

        val appsByPackage = apps.associateBy { it.packageName }
        val searchableApps = apps.map {
            SearchableApp(it.packageName, it.label, it.normalizedLabel, appScores[it.packageName] ?: 0L)
        }
        val scoredApps = SearchEngine.searchApps(query, searchableApps)
            .mapNotNull { scored -> appsByPackage[scored.app.packageName]?.let { Scored(it, scored.score) } }

        return SectionInput(
            query = query,
            compute = computeItem,
            appRows = scoredApps,
            appStripEntries = emptyList(),
            contacts = scoredContacts,
            favoriteContacts = emptyList(),
            expandedSections = expandedSections,
            isEmptyQuery = false,
        )
    }

    private fun computeResultFor(rawQuery: String): SearchItem.Compute? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val style = numberStyle

        // Units before currency: pairs like `100 kmh mph` also fit the currency pattern and would vanish there.
        UnitConverter.convert(trimmed, style)?.let { converted ->
            return SearchItem.Compute(
                titleRes = R.string.section_conversion,
                iconRes = iconFor(converted.category),
                displayText = converted.displayText,
                sourceText = converted.sourceText,
                copyText = converted.copyText,
            )
        }

        CurrencyParser.parse(trimmed, style)?.let { parsed ->
            val converted = ratesRepository.convert(parsed.amount, parsed.from, parsed.to) ?: return null
            val (value, data) = converted
            if (!value.isFinite()) return null
            val formatted = "${style.formatMoney(value)} ${parsed.to}"
            return SearchItem.Compute(
                titleRes = R.string.section_currency,
                iconRes = R.drawable.ic_conv_currency,
                displayText = formatted,
                sourceText = "${style.ungrouped(parsed.amount)} ${parsed.from}  ·  ${data.date}",
                copyText = formatted,
            )
        }

        val isCalcTrigger = trimmed.startsWith("=") ||
            trimmed.matches(Regex("^[0-9+\\-*/%^().,\\s]+$"))
        if (isCalcTrigger) {
            val expression = trimmed.removePrefix("=").trim()
            return when (val result = Calculator.evaluate(expression, style)) {
                is CalcResult.Success -> {
                    val formatted = style.format(result.value, 6)
                    SearchItem.Compute(
                        titleRes = R.string.section_calculation,
                        iconRes = R.drawable.ic_conv_equals,
                        displayText = formatted,
                        sourceText = result.reading,
                        copyText = formatted,
                    )
                }
                is CalcResult.Error -> if (result.incomplete) {
                    null
                } else {
                    SearchItem.Compute(
                        titleRes = R.string.section_calculation,
                        iconRes = R.drawable.ic_conv_equals,
                        displayText = result.message,
                        sourceText = null,
                        copyText = null,
                    )
                }
            }
        }

        return null
    }

    private fun iconFor(category: UnitCategory): Int = when (category) {
        UnitCategory.LENGTH -> R.drawable.ic_conv_ruler
        UnitCategory.MASS -> R.drawable.ic_conv_scale
        UnitCategory.TEMPERATURE -> R.drawable.ic_conv_thermometer
        UnitCategory.VOLUME -> R.drawable.ic_conv_bottle
        UnitCategory.AREA -> R.drawable.ic_conv_area
        UnitCategory.SPEED -> R.drawable.ic_conv_speed
        UnitCategory.DATA -> R.drawable.ic_conv_disk
    }

    private companion object {
        const val USAGE_STALE_MS = 12 * 60 * 60 * 1000L
    }
}
