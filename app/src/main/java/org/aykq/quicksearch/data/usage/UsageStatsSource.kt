package org.aykq.quicksearch.data.usage

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import org.aykq.quicksearch.search.FrecencyData
import org.aykq.quicksearch.search.ResumeEvent
import org.aykq.quicksearch.search.UsageScoring
import java.util.concurrent.TimeUnit

// Reads system usage stats: never call on the main thread.
object UsageStatsSource {

    private val WINDOW_MS = TimeUnit.DAYS.toMillis(30)

    fun hasAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        // MODE_DEFAULT (adb grants, some ROMs) defers to the manifest permission; treating it as denied hides the data.
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun launches(context: Context, nowMillis: Long = System.currentTimeMillis()): Map<String, FrecencyData> {
        val manager = context.getSystemService(UsageStatsManager::class.java)
        val events = manager.queryEvents(nowMillis - WINDOW_MS, nowMillis) ?: return emptyMap()
        val resumes = ArrayList<ResumeEvent>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // ACTIVITY_RESUMED (29+) and MOVE_TO_FOREGROUND (26-28) share the value 1.
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                resumes += ResumeEvent(event.packageName, event.timeStamp)
            }
        }
        return UsageScoring.launches(resumes, excludedPackages(context))
    }

    private fun excludedPackages(context: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = context.packageManager.queryIntentActivities(home, 0)
            .mapTo(HashSet()) { it.activityInfo.packageName }
        return launchers + context.packageName
    }
}
