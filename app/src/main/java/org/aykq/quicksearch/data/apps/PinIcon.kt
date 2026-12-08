package org.aykq.quicksearch.data.apps

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Icon
import kotlin.math.roundToInt

// Reads another app's icon from disk: call off the main thread.
object PinIcon {

    private const val ADAPTIVE_DP = 108
    private const val LEGACY_DP = 48

    fun load(pm: PackageManager, component: ComponentName): Icon? = runCatching {
        val drawable = pm.getActivityIcon(component)
        val density = pm.getResourcesForActivity(component).displayMetrics.density
        if (drawable is AdaptiveIconDrawable) {
            // Full-bleed layers so the launcher masks it with its own shape, like the app's own icon.
            val size = (ADAPTIVE_DP * density).roundToInt()
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            listOfNotNull(drawable.background, drawable.foreground).forEach {
                it.setBounds(0, 0, size, size)
                it.draw(canvas)
            }
            Icon.createWithAdaptiveBitmap(bitmap)
        } else {
            val size = (LEGACY_DP * density).roundToInt()
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            Icon.createWithBitmap(bitmap)
        }
    }.getOrNull()
}
