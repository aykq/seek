package org.aykq.quicksearch.data.apps

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import org.aykq.quicksearch.search.Normalizer

object AppIndex {

    private val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    // MATCH_DEFAULT_ONLY must stay off: most launcher activities lack CATEGORY_DEFAULT and vanish.
    private const val QUERY_FLAGS = 0

    fun queryAll(packageManager: PackageManager): List<AppEntry> =
        packageManager.queryIntentActivities(launcherIntent, QUERY_FLAGS)
            .map { it.toAppEntry(packageManager) }
            .distinctBy { it.packageName }
            .sortedBy { it.normalizedLabel }

    fun queryPackage(packageManager: PackageManager, packageName: String): List<AppEntry> {
        val packageIntent = Intent(launcherIntent).setPackage(packageName)
        return packageManager.queryIntentActivities(packageIntent, QUERY_FLAGS)
            .map { it.toAppEntry(packageManager) }
            .distinctBy { it.packageName }
    }

    private fun android.content.pm.ResolveInfo.toAppEntry(packageManager: PackageManager): AppEntry {
        val label = loadLabel(packageManager).toString()
        val isSystem = (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        return AppEntry(
            packageName = activityInfo.packageName,
            activityName = activityInfo.name,
            label = label,
            normalizedLabel = Normalizer.normalize(label),
            isSystemApp = isSystem,
        )
    }
}
