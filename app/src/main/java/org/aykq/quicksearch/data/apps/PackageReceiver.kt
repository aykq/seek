package org.aykq.quicksearch.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import org.aykq.quicksearch.App

class PackageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.data?.schemeSpecificPart ?: return
        val container = (context.applicationContext as App).container
        val pendingResult = goAsync()

        container.appScope.launch {
            try {
                val current = container.appIndexCache.read()
                val updated = if (intent.action == Intent.ACTION_PACKAGE_REMOVED) {
                    container.iconCache.invalidate(packageName)
                    current.copy(apps = current.apps.filterNot { it.packageName == packageName })
                } else {
                    container.iconCache.invalidate(packageName)
                    val fresh = AppIndex.queryPackage(container.packageManager, packageName)
                    val withoutOld = current.apps.filterNot { it.packageName == packageName }
                    current.copy(apps = (withoutOld + fresh).sortedBy { it.normalizedLabel })
                }
                container.appIndexCache.write(updated)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
