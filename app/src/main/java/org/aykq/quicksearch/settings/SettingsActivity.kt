package org.aykq.quicksearch.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import org.aykq.quicksearch.R
import org.aykq.quicksearch.compute.NumberStyle
import org.aykq.quicksearch.data.usage.UsageStatsSource
import org.aykq.quicksearch.keepalive.KeepAlive
import org.aykq.quicksearch.work.UsageWorker
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, SettingsFragment())
                .commit()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val KEY_DIRECT_CALL = "direct_call"
        private const val KEY_NUMBER_FORMAT = "number_format"

        fun directCallEnabled(context: Context): Boolean =
            PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_DIRECT_CALL, true)

        fun numberStyle(context: Context): NumberStyle = NumberStyle.of(
            PreferenceManager.getDefaultSharedPreferences(context).getString(KEY_NUMBER_FORMAT, null),
            Locale.getDefault(Locale.Category.FORMAT),
        )
    }
}

class SettingsFragment : PreferenceFragmentCompat() {

    private var hadUsageAccess = false

    private val requestNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) KeepAlive.setEnabled(requireContext(), true)
        refresh()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.settings, rootKey)

        // The switch mirrors KeepAlive's own store; returning false keeps it from writing its own state.
        pref<SwitchPreferenceCompat>("keep_alive").setOnPreferenceChangeListener { _, newValue ->
            val context = requireContext()
            when {
                newValue == false -> KeepAlive.setEnabled(context, false)
                KeepAlive.canNotify(context) -> KeepAlive.setEnabled(context, true)
                else -> requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            refresh()
            false
        }
        pref<Preference>("hide_notification").setOnPreferenceClickListener {
            val context = requireContext()
            KeepAlive.ensureChannel(context)
            open(
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, KeepAlive.CHANNEL_ID),
            )
        }
        pref<Preference>("battery").setOnPreferenceClickListener {
            val action = if (ignoresBatteryOptimizations()) {
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            } else {
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
            }
            val intent = Intent(action)
            if (action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) {
                intent.data = Uri.parse("package:${requireContext().packageName}")
            }
            open(intent)
        }
        pref<Preference>("aggressive_rom").setOnPreferenceClickListener {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${requireContext().packageName}")))
        }
        pref<Preference>("usage_access").setOnPreferenceClickListener {
            open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        hadUsageAccess = UsageStatsSource.hasAccess(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // targetSdk 35+ forces edge-to-edge and the action bar consumes the insets first: read the root insets or the list starts under the status bar.
        listView.clipToPadding = false
        listView.doOnAttach { list ->
            val bars = ViewCompat.getRootWindowInsets(list)?.getInsets(WindowInsetsCompat.Type.systemBars()) ?: return@doOnAttach
            list.setPadding(list.paddingLeft, bars.top, list.paddingRight, bars.bottom)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val context = requireContext()
        val keepAlive = KeepAlive.isEnabled(context)
        pref<SwitchPreferenceCompat>("keep_alive").isChecked = keepAlive
        pref<Preference>("hide_notification").apply {
            isVisible = keepAlive
            setSummary(
                if (KeepAlive.isNotificationHidden(context)) {
                    R.string.settings_hide_notification_on
                } else {
                    R.string.settings_hide_notification_off
                },
            )
        }
        pref<Preference>("battery").setSummary(
            if (ignoresBatteryOptimizations()) R.string.settings_battery_on else R.string.settings_battery_off,
        )
        val usageAccess = UsageStatsSource.hasAccess(context)
        pref<Preference>("usage_access").setSummary(
            if (usageAccess) R.string.settings_usage_on else R.string.settings_usage_off,
        )
        if (usageAccess != hadUsageAccess) UsageWorker.runOnce(context)
        hadUsageAccess = usageAccess
    }

    private fun ignoresBatteryOptimizations(): Boolean {
        val context = requireContext()
        return context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }

    private fun open(intent: Intent): Boolean {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
        return true
    }

    private fun <T : Preference> pref(key: String): T = requireNotNull(findPreference(key))
}
