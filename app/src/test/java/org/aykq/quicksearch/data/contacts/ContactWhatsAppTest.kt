package org.aykq.quicksearch.data.contacts

import android.provider.ContactsContract.CommonDataKinds.Phone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactWhatsAppTest {

    @Test
    fun `custom type Turkish mobile number can use WhatsApp`() {
        assertTrue(ContactIndex.canUseWhatsApp(Phone.TYPE_CUSTOM, "+905001112233"))
    }

    @Test
    fun `home type Turkish mobile number can use WhatsApp`() {
        assertTrue(ContactIndex.canUseWhatsApp(Phone.TYPE_HOME, "+905001112233"))
    }

    @Test
    fun `foreign mobile type can use WhatsApp`() {
        assertTrue(ContactIndex.canUseWhatsApp(Phone.TYPE_MOBILE, "+4915112345678"))
    }

    @Test
    fun `Turkish landline can not use WhatsApp`() {
        assertFalse(ContactIndex.canUseWhatsApp(Phone.TYPE_HOME, "+903123334455"))
    }
}
