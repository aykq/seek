package org.aykq.quicksearch

import android.app.Application
import android.os.StrictMode
import android.util.Log
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.launch
import org.aykq.quicksearch.di.AppContainer
import org.aykq.quicksearch.work.RatesWorker
import org.aykq.quicksearch.work.UsageWorker
import java.util.concurrent.TimeUnit

class App : Application(), Configuration.Provider {

    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        val startNanos = System.nanoTime()
        super.onCreate()
        if (BuildConfig.DEBUG) enableStrictMode()
        container = AppContainer(this)
        scheduleRatesWorker()
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000
        Log.d(TAG, "onCreate: ${elapsedMs}ms")
    }

    // Never call WorkManager.initialize(): another path may already have initialized it on demand and it throws.
    private fun scheduleRatesWorker() {
        container.appScope.launch {
            val request = PeriodicWorkRequestBuilder<RatesWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            val workManager = WorkManager.getInstance(this@App)
            workManager.enqueueUniquePeriodicWork(
                "rates_refresh",
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
            workManager.enqueueUniquePeriodicWork(
                UsageWorker.PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UsageWorker>(6, TimeUnit.HOURS).build(),
            )
        }
    }

    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build()
        )
    }

    private companion object {
        const val TAG = "App"
    }
}
