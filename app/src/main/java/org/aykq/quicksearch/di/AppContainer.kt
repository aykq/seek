package org.aykq.quicksearch.di

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.aykq.quicksearch.compute.RatesRepository
import org.aykq.quicksearch.data.apps.AppIndexCache
import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.contacts.ContactCache
import org.aykq.quicksearch.data.contacts.ContactPhotoCache
import org.aykq.quicksearch.data.frecency.FrecencyStore
import org.aykq.quicksearch.data.icons.IconCache
import org.aykq.quicksearch.data.usage.UsageStore

class AppContainer(private val appContext: Context) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val packageManager: PackageManager get() = appContext.packageManager

    val appIndexCache = AppIndexCache(appContext)
    val contactCache = ContactCache(appContext)
    val frecencyStore = FrecencyStore(appContext)
    val usageStore = UsageStore(appContext)
    val iconCache = IconCache(
        context = appContext,
        iconSizePx = appContext.resources.getDimensionPixelSize(R.dimen.app_icon_size),
    )
    val contactPhotoCache = ContactPhotoCache(
        context = appContext,
        photoSizePx = appContext.resources.getDimensionPixelSize(R.dimen.avatar_size),
    )

    private val okHttpClient = OkHttpClient()
    val ratesRepository = RatesRepository(appContext, okHttpClient)
}
