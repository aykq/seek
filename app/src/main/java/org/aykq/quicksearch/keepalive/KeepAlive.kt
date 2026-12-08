package org.aykq.quicksearch.keepalive

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import org.aykq.quicksearch.R

object KeepAlive {

    private const val PREFS = "keep_alive"
    private const val KEY_ENABLED = "enabled"
    const val CHANNEL_ID = "keep_alive"

    fun ensureChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.keep_alive_channel), NotificationManager.IMPORTANCE_MIN),
        )
    }

    fun isNotificationHidden(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        val intent = Intent(context, KeepAliveService::class.java)
        if (enabled) ContextCompat.startForegroundService(context, intent) else context.stopService(intent)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    // Call only while in the foreground: starting a foreground service from the background throws.
    fun startIfEnabled(context: Context) {
        if (!isEnabled(context)) return
        if (!canNotify(context)) {
            setEnabled(context, false)
            return
        }
        ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))
    }
}

class KeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        KeepAlive.ensureChannel(this)
        val notification = Notification.Builder(this, KeepAlive.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_search)
            .setContentTitle(getString(R.string.keep_alive_notification))
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private companion object {
        const val NOTIFICATION_ID = 1
    }
}
