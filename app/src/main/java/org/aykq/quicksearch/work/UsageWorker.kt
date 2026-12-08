package org.aykq.quicksearch.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.aykq.quicksearch.App
import org.aykq.quicksearch.data.usage.UsageData
import org.aykq.quicksearch.data.usage.UsageStatsSource

class UsageWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = (applicationContext as App).container.usageStore
        val now = System.currentTimeMillis()
        val launches = if (UsageStatsSource.hasAccess(applicationContext)) {
            UsageStatsSource.launches(applicationContext, now)
        } else {
            emptyMap()
        }
        store.write(UsageData(launches, now))
        Log.d(TAG, "usage refreshed on ${Thread.currentThread().name}: ${launches.size} packages")
        Result.success()
    }

    companion object {
        const val PERIODIC_NAME = "usage_refresh"
        private const val ONCE_NAME = "usage_refresh_once"
        private const val TAG = "UsageWorker"

        fun runOnce(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONCE_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<UsageWorker>().build(),
            )
        }
    }
}
