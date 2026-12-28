package org.aykq.quicksearch.ui

import android.Manifest
import android.content.ActivityNotFoundException
import org.aykq.quicksearch.data.apps.StaticShortcut
import org.aykq.quicksearch.data.apps.StaticShortcuts
import org.aykq.quicksearch.ui.popup.RowMenu
import android.content.ClipData
import android.content.ComponentName
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.view.HapticFeedbackConstants
import android.widget.Toast
import org.aykq.quicksearch.data.apps.PinIcon
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Browser
import android.text.Editable
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aykq.quicksearch.App
import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.contacts.ContactObserver
import org.aykq.quicksearch.databinding.ActivitySearchBinding
import org.aykq.quicksearch.keepalive.KeepAlive
import org.aykq.quicksearch.settings.SettingsActivity
import android.widget.PopupMenu
import android.provider.Settings
import android.os.Build
import android.app.Activity

class SearchActivity : ComponentActivity() {

    private lateinit var binding: ActivitySearchBinding
    private var contactObserver: ContactObserver? = null
    private var contentRevealed = false
    private val revealContent = Runnable { showContent() }

    private val viewModel: SearchViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val container = (application as App).container
                @Suppress("UNCHECKED_CAST")
                return SearchViewModel(
                    application,
                    container.appIndexCache,
                    container.contactCache,
                    container.frecencyStore,
                    container.usageStore,
                    container.ratesRepository,
                    container.packageManager,
                    container.appScope,
                    container.contactPhotoCache::invalidate,
                ) as T
            }
        }
    }

    private val adapter by lazy {
        val container = (application as App).container
        SearchAdapter(
            container.iconCache,
            container.contactPhotoCache,
            container.packageManager,
            onAppClick = { entry -> onAppSelected(entry) },
            onAppLongClick = ::showAppMenu,
            onAppDragOut = ::requestPinApp,
            contactCallbacks = ContactCallbacks(
                isWhatsAppInstalled = viewModel::isWhatsAppInstalled,
                onCardClick = ::openContactCard,
                onWhatsAppClick = ::openWhatsApp,
                onSmsClick = ::sendSms,
                onCallClick = ::callContact,
                onLongClick = ::showContactMenu,
            ),
            onComputeCopy = ::copyToClipboard,
            onShowMoreClick = { section ->
                TransitionManager.beginDelayedTransition(binding.root, AutoTransition().setDuration(250).setInterpolator(EaseOutCubic))
                viewModel.toggleSection(section)
            },
        )
    }

    private val requestContactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshContactsInBackground()
    }

    private var pendingCall: ContactEntry? = null

    private val requestCallPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingCall?.let { placeCall(it, if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL) }
        pendingCall = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
        }
        // A task snapshot would flash the previous results before the content fade starts.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        // Insets are applied manually in applyInsets; this relies on windowSoftInputMode=adjustNothing in the manifest.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.resultList.layoutManager = LinearLayoutManager(this)
        binding.resultList.adapter = adapter
        binding.resultList.itemAnimator = null

        binding.scrim.setOnClickListener { finishWithFade() }
        binding.searchInput.requestFocus()
        setupSearchInput()
        binding.menuButton.setOnClickListener(::showOptionsMenu)

        if (!viewModel.hasContactsPermission()) {
            requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            applyInsets(insets)
            insets
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.items.collect { items -> adapter.submitItems(items) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        hideContentUntilKeyboard()
        viewModel.refreshUsageInBackground()
        viewModel.refreshNumberStyleInBackground()
        lifecycleScope.launch {
            val enabled = withContext(Dispatchers.IO) { KeepAlive.isEnabled(this@SearchActivity) }
            // Foreground service start throws once we are in the background.
            if (enabled && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                KeepAlive.startIfEnabled(this@SearchActivity)
            }
        }
        // Register only with the permission granted, or ContactsProvider throws SecurityException.
        if (!viewModel.hasContactsPermission()) return
        val observer = ContactObserver(Handler(Looper.getMainLooper())) { viewModel.refreshContactsInBackground() }
        contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        contactObserver = observer
    }

    override fun onRestart() {
        super.onRestart()
        viewModel.refreshContactsInBackground()
    }

    override fun onStop() {
        super.onStop()
        RowMenu.dismiss()
        contactObserver?.let { contentResolver.unregisterContentObserver(it) }
        contactObserver = null
        binding.root.removeCallbacks(revealContent)
        // Without this guard a rotation would wipe what the user is typing.
        if (!isChangingConfigurations) {
            binding.searchInput.text.clear()
            viewModel.collapseEmptySections()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowInsetsControllerCompat(window, binding.searchInput)
                .show(WindowInsetsCompat.Type.ime())
        }
    }

    private fun hideContentUntilKeyboard() {
        contentRevealed = false
        binding.resultList.alpha = 0f
        binding.root.postDelayed(revealContent, CONTENT_REVEAL_FALLBACK_MS)
    }

    private fun showContent() {
        if (contentRevealed) return
        contentRevealed = true
        binding.root.removeCallbacks(revealContent)
        binding.resultList.animate().alpha(1f).setDuration(CONTENT_FADE_MS).start()
    }

    private fun showOptionsMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_SETTINGS, 0, R.string.menu_settings)
        popup.menu.add(0, MENU_APP_INFO, 1, R.string.menu_app_info)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_SETTINGS -> startActivity(Intent(this, SettingsActivity::class.java))
                MENU_APP_INFO -> startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
                )
            }
            true
        }
        popup.show()
    }

    private fun setupSearchInput() {
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                binding.clearButton.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                viewModel.setQuery(s?.toString().orEmpty())
            }
        })
        binding.clearButton.setOnClickListener { binding.searchInput.text.clear() }

        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                handleEnter()
                true
            } else {
                false
            }
        }
        binding.searchInput.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                handleEnter()
                true
            } else {
                false
            }
        }
    }

    private fun handleEnter() {
        val computeItem = viewModel.computeItemOrNull()
        if (computeItem != null) {
            computeItem.copyText?.let { copyToClipboard(it) }
            return
        }
        viewModel.firstAppOrNull()?.let { onAppSelected(it) }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("QuickSearch", text))
        finishWithFade()
    }

    // Bumped by a drag-out so a menu still loading its shortcuts does not pop up over the pin dialog.
    private var appMenuRequest = 0

    private fun showAppMenu(anchor: View, entry: AppEntry) {
        val request = ++appMenuRequest
        lifecycleScope.launch {
            val pm = packageManager
            val iconPx = resources.getDimensionPixelSize(R.dimen.row_menu_icon)
            val circle = ContextCompat.getColor(this@SearchActivity, R.color.menu_icon_circle)
            val shortcuts = withContext(Dispatchers.IO) { StaticShortcuts.load(pm, entry, iconPx, circle) }
            // The strip/grid rebuilds its slots on every rebind; a stale anchor cannot host a popup.
            if (!anchor.isAttachedToWindow || request != appMenuRequest) return@launch
            val items = buildList {
                shortcuts.forEach { add(RowMenu.Item(it.label, bitmapIcon = it.icon) { launchShortcut(entry, it) }) }
                if (!entry.isSystemApp) {
                    add(
                        RowMenu.Item(
                            getString(R.string.menu_uninstall),
                            iconRes = R.drawable.ic_menu_delete,
                            danger = true,
                            dividerBefore = shortcuts.isNotEmpty(),
                        ) { uninstall(entry.packageName) },
                    )
                }
            }
            showRowMenu(anchor, entry.label, { openAppInfo(entry.packageName) }, items)
        }
    }

    private fun requestPinApp(entry: AppEntry) {
        appMenuRequest++
        RowMenu.dismiss()
        binding.root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val shortcuts = getSystemService(ShortcutManager::class.java)
        if (!shortcuts.isRequestPinShortcutSupported) {
            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            val component = ComponentName(entry.packageName, entry.activityName)
            val icon = withContext(Dispatchers.IO) { PinIcon.load(packageManager, component) } ?: return@launch
            val info = ShortcutInfo.Builder(this@SearchActivity, "app:${component.flattenToShortString()}")
                .setShortLabel(entry.label)
                .setIcon(icon)
                .setIntent(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
                )
                .build()
            shortcuts.requestPinShortcut(info, null)
        }
    }

    private fun showContactMenu(anchor: View, entry: ContactEntry) {
        showRowMenu(
            anchor,
            entry.name,
            null,
            listOf(
                RowMenu.Item(getString(R.string.menu_open_contact), iconRes = R.drawable.ic_menu_person) { openContactCard(entry) },
                RowMenu.Item(getString(R.string.menu_copy_number), iconRes = R.drawable.ic_menu_copy) { copyToClipboard(entry.phoneNumberE164) },
            ),
        )
    }

    private fun showRowMenu(anchor: View, title: CharSequence, onInfo: (() -> Unit)?, items: List<RowMenu.Item>) {
        WindowInsetsControllerCompat(window, binding.searchInput).hide(WindowInsetsCompat.Type.ime())
        RowMenu.show(anchor, title, onInfo, items)
    }

    private fun launchShortcut(entry: AppEntry, shortcut: StaticShortcut) {
        try {
            startActivity(shortcut.intent)
        } catch (_: ActivityNotFoundException) {
            return
        } catch (_: SecurityException) {
            return
        }
        viewModel.recordOpen(entry.packageName)
        finishWithFade()
    }

    private fun openAppInfo(packageName: String) {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finishWithFade()
    }

    private fun uninstall(packageName: String) {
        startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishWithFade()
    }

    private fun onAppSelected(entry: AppEntry) {
        startActivity(viewModel.launchIntentFor(entry))
        viewModel.recordOpen(entry.packageName)
        finishWithFade()
    }

    private fun openContactCard(entry: ContactEntry) {
        viewModel.recordContactOpen(entry)
        val uri = ContactsContract.Contacts.getLookupUri(entry.id, entry.lookupKey)
        startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishWithFade()
    }

    private fun sendSms(entry: ContactEntry) {
        viewModel.recordContactOpen(entry)
        val uri = Uri.parse("smsto:${entry.phoneNumberE164}")
        startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishWithFade()
    }

    private fun callContact(entry: ContactEntry) {
        if (!SettingsActivity.directCallEnabled(this)) {
            placeCall(entry, Intent.ACTION_DIAL)
            return
        }
        val hasCallPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCallPermission) {
            placeCall(entry, Intent.ACTION_CALL)
        } else {
            pendingCall = entry
            requestCallPermission.launch(Manifest.permission.CALL_PHONE)
        }
    }

    private fun placeCall(entry: ContactEntry, action: String) {
        viewModel.recordContactOpen(entry)
        val uri = Uri.parse("tel:${entry.phoneNumberE164}")
        startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishWithFade()
    }

    private fun openWhatsApp(entry: ContactEntry) {
        viewModel.recordContactOpen(entry)
        val uri = Uri.parse("https://wa.me/${entry.phoneNumberE164.removePrefix("+")}")
        startActivity(
            Intent(Intent.ACTION_VIEW, uri).apply {
                putExtra(Browser.EXTRA_CREATE_NEW_TAB, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        finishWithFade()
    }

    private fun finishWithFade() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, R.anim.fade_out)
    }

    private fun applyInsets(insets: WindowInsetsCompat) {
        val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val bottomInset = maxOf(imeBottom, systemBars.bottom)
        if (imeBottom > 0) showContent()

        val barTopMargin = systemBars.top + resources.getDimensionPixelSize(R.dimen.search_bar_margin_top)
        val searchBarParams = binding.searchBar.layoutParams as ConstraintLayout.LayoutParams
        searchBarParams.topMargin = barTopMargin
        binding.searchBar.layoutParams = searchBarParams

        val searchBarHeightPx = resources.getDimensionPixelSize(R.dimen.search_bar_height)
        val listTopGapPx = (binding.resultList.layoutParams as ConstraintLayout.LayoutParams).topMargin
        val rootHeightPx = binding.root.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val available = (rootHeightPx - bottomInset - barTopMargin - searchBarHeightPx - listTopGapPx)
            .coerceAtLeast(0)

        val resultParams = binding.resultList.layoutParams as ConstraintLayout.LayoutParams
        resultParams.matchConstraintMaxHeight = available
        binding.resultList.layoutParams = resultParams
    }

    private companion object {
        const val CONTENT_FADE_MS = 130L
        const val CONTENT_REVEAL_FALLBACK_MS = 350L
        const val MENU_SETTINGS = 1
        const val MENU_APP_INFO = 3
    }
}
