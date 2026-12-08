package org.aykq.quicksearch.data.contacts

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.ContactsContract
import android.util.LruCache
import java.io.File

// [get] reads disk and ContentResolver: never call on the main thread.
class ContactPhotoCache(private val context: Context, private val photoSizePx: Int) {

    private val memoryCache = LruCache<String, Bitmap>(MEMORY_CACHE_SIZE)
    private val photosDir: File by lazy { File(context.filesDir, "contact-photos").apply { mkdirs() } }

    fun get(lookupKey: String, contactId: Long): Bitmap? {
        memoryCache.get(lookupKey)?.let { return it }

        val diskFile = File(photosDir, fileNameFor(lookupKey))
        if (diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bitmap ->
                memoryCache.put(lookupKey, bitmap)
                return bitmap
            }
        }

        val bitmap = loadFromProvider(contactId) ?: return null
        memoryCache.put(lookupKey, bitmap)
        writeToDisk(diskFile, bitmap)
        return bitmap
    }

    fun invalidate(lookupKey: String) {
        memoryCache.remove(lookupKey)
        File(photosDir, fileNameFor(lookupKey)).delete()
    }

    private fun loadFromProvider(contactId: Long): Bitmap? {
        val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        val source = runCatching {
            ContactsContract.Contacts
                .openContactPhotoInputStream(context.contentResolver, contactUri, true)
                ?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        return centerCropSquare(source)
    }

    private fun centerCropSquare(source: Bitmap): Bitmap {
        val side = minOf(source.width, source.height)
        if (side <= 0) return source
        val cropped = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        return if (cropped.width == photoSizePx) {
            cropped
        } else {
            Bitmap.createScaledBitmap(cropped, photoSizePx, photoSizePx, true)
        }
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

    companion object {
        private const val MEMORY_CACHE_SIZE = 40
        private const val WEBP_QUALITY = 85
        private const val MAX_SANITIZED_LENGTH = 40

        fun fileNameFor(lookupKey: String): String {
            val safe = buildString {
                for (c in lookupKey) {
                    if (length == MAX_SANITIZED_LENGTH) break
                    append(if (c.isLetterOrDigit() || c == '_' || c == '-') c else '_')
                }
            }
            return "${safe}_${Integer.toHexString(lookupKey.hashCode())}.webp"
        }
    }
}
