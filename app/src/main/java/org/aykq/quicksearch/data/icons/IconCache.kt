package org.aykq.quicksearch.data.icons

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import kotlin.math.roundToInt

class IconCache(private val context: Context, private val iconSizePx: Int) {

    private val memoryCache = LruCache<String, Bitmap>(MEMORY_CACHE_SIZE)
    // Style and size are in the path: files rendered differently would be served as they are.
    private val iconsDir: File by lazy {
        val dirName = "icons-v5-$iconSizePx"
        context.filesDir.listFiles()
            ?.filter { (it.name == "icons" || it.name.startsWith("icons-")) && it.name != dirName }
            ?.forEach { it.deleteRecursively() }
        File(context.filesDir, dirName).apply { mkdirs() }
    }

    fun getCached(packageName: String): Bitmap? = memoryCache.get(packageName)

    // Touches disk and PackageManager: never call on the main thread.
    fun get(packageName: String, packageManager: PackageManager): Bitmap {
        memoryCache.get(packageName)?.let { return it }

        val diskFile = File(iconsDir, "$packageName.webp")
        if (diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bitmap ->
                memoryCache.put(packageName, bitmap)
                return bitmap
            }
        }

        val drawable = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val bitmap = drawable?.let(::render)
            ?: Bitmap.createBitmap(iconSizePx, iconSizePx, Bitmap.Config.ARGB_8888)
        memoryCache.put(packageName, bitmap)
        writeToDisk(diskFile, bitmap)
        return bitmap
    }

    private fun render(drawable: Drawable): Bitmap {
        val artPx = (iconSizePx * ART_SCALE).roundToInt()
        val art = maskLegacy(drawable).toBitmap(artPx, artPx, Bitmap.Config.ARGB_8888)
        val output = Bitmap.createBitmap(iconSizePx, iconSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val inset = (iconSizePx - artPx) / 2f

        val blur = Paint().apply {
            maskFilter = BlurMaskFilter(iconSizePx * SHADOW_BLUR_RATIO, BlurMaskFilter.Blur.NORMAL)
        }
        val shadowOffset = IntArray(2)
        val shadow = art.extractAlpha(blur, shadowOffset)
        val shadowPaint = Paint().apply { color = Color.argb(SHADOW_ALPHA, 0, 0, 0) }
        canvas.drawBitmap(
            shadow,
            inset + shadowOffset[0],
            inset + shadowOffset[1] + iconSizePx * SHADOW_OFFSET_RATIO,
            shadowPaint,
        )
        canvas.drawBitmap(art, inset, inset, null)
        return output
    }

    private fun maskLegacy(drawable: Drawable): Drawable {
        if (drawable is AdaptiveIconDrawable) return drawable
        return AdaptiveIconDrawable(
            ColorDrawable(Color.TRANSPARENT),
            InsetDrawable(drawable, AdaptiveIconDrawable.getExtraInsetFraction()),
        )
    }

    fun invalidate(packageName: String) {
        memoryCache.remove(packageName)
        File(iconsDir, "$packageName.webp").delete()
    }

    private fun writeToDisk(file: File, bitmap: Bitmap) {
        runCatching {
            file.outputStream().use { out ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(format, WEBP_QUALITY, out)
            }
        }
    }

    private companion object {
        const val MEMORY_CACHE_SIZE = 40
        const val WEBP_QUALITY = 90
        const val ART_SCALE = 0.91f
        const val SHADOW_BLUR_RATIO = 0.025f
        const val SHADOW_OFFSET_RATIO = 0.02f
        const val SHADOW_ALPHA = 62
    }
}
