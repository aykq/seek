package org.aykq.quicksearch.data.contacts

import android.content.Context
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import org.aykq.quicksearch.search.Normalizer
import java.util.Locale

object ContactIndex {

    private data class RawNumber(
        val contactId: Long,
        val lookupKey: String,
        val displayName: String,
        val number: String,
        val type: Int,
        val isSuperPrimary: Boolean,
        val photoUri: String?,
        val photoId: Long,
        val starred: Boolean,
    )

    fun queryAll(context: Context): List<ContactEntry> {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            ContactsContract.CommonDataKinds.Phone.PHOTO_ID,
            ContactsContract.CommonDataKinds.Phone.STARRED,
        )

        val rows = mutableListOf<RawNumber>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
            val superIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
            val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
            val photoIdIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_ID)
            val starredIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx) ?: continue
                val number = cursor.getString(numberIdx) ?: continue
                val lookupKey = cursor.getString(lookupIdx) ?: continue
                rows += RawNumber(
                    contactId = cursor.getLong(idIdx),
                    lookupKey = lookupKey,
                    displayName = name,
                    number = number,
                    type = cursor.getInt(typeIdx),
                    isSuperPrimary = cursor.getInt(superIdx) != 0,
                    photoUri = cursor.getString(photoIdx),
                    photoId = cursor.getLong(photoIdIdx),
                    starred = cursor.getInt(starredIdx) != 0,
                )
            }
        }

        val photoVersions = photoVersions(context)
        val countryIso = countryIso(context)
        return rows.groupBy { it.contactId }.mapNotNull { (_, numbers) ->
            val best = numbers.firstOrNull { it.isSuperPrimary }
                ?: numbers.firstOrNull { it.type == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE }
                ?: numbers.firstOrNull()
                ?: return@mapNotNull null
            val e164 = PhoneNumberUtils.formatNumberToE164(best.number, countryIso) ?: best.number
            ContactEntry(
                id = best.contactId,
                lookupKey = best.lookupKey,
                name = best.displayName,
                normalizedName = Normalizer.normalize(best.displayName),
                phoneNumber = best.number,
                phoneNumberE164 = e164,
                isMobile = canUseWhatsApp(best.type, e164),
                photoUri = best.photoUri,
                starred = best.starred,
                photoVersion = photoVersions[best.photoId]?.let { "${best.photoId}:$it" },
            )
        }.sortedBy { it.normalizedName }
    }

    // Thumbnail-only photos keep the same PHOTO_URI on change; only DATA_VERSION moves.
    private fun photoVersions(context: Context): Map<Long, Int> {
        val versions = HashMap<Long, Int>()
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID, ContactsContract.Data.DATA_VERSION),
            "${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE),
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
            val versionIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA_VERSION)
            while (cursor.moveToNext()) versions[cursor.getLong(idIdx)] = cursor.getInt(versionIdx)
        }
        return versions
    }

    internal fun canUseWhatsApp(type: Int, e164: String): Boolean =
        e164.startsWith(TR_MOBILE_PREFIX) || type !in LANDLINE_TYPES

    private const val TR_MOBILE_PREFIX = "+905"
    private val LANDLINE_TYPES = setOf(
        ContactsContract.CommonDataKinds.Phone.TYPE_HOME,
        ContactsContract.CommonDataKinds.Phone.TYPE_WORK,
        ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME,
        ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK,
        ContactsContract.CommonDataKinds.Phone.TYPE_OTHER_FAX,
        ContactsContract.CommonDataKinds.Phone.TYPE_PAGER,
        ContactsContract.CommonDataKinds.Phone.TYPE_WORK_PAGER,
        ContactsContract.CommonDataKinds.Phone.TYPE_TELEX,
    )

    private fun countryIso(context: Context): String {
        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return telephonyManager?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: telephonyManager?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country
    }
}
