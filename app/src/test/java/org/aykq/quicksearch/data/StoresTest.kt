package org.aykq.quicksearch.data

import android.provider.ContactsContract.CommonDataKinds.Phone
import org.aykq.quicksearch.FakeContext
import org.aykq.quicksearch.data.contacts.ContactCache
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.contacts.ContactIndex
import org.aykq.quicksearch.data.contacts.ContactIndexData
import org.aykq.quicksearch.data.frecency.FrecencyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StoresTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context by lazy { FakeContext(folder.root) }

    @Test
    fun `opens survive a restart`() {
        val store = FrecencyStore(context)
        store.recordEvent("a", 1000L)
        store.recordEvent("a", 2000L)
        store.recordEvent("b", 3000L)
        val reloaded = FrecencyStore(context).read()
        assertEquals(listOf(1000L, 2000L), reloaded.entries.getValue("a").events)
        assertEquals(listOf(3000L), reloaded.entries.getValue("b").events)
    }

    @Test
    fun `corrupt usage and contact files fall back to empty`() {
        File(folder.root, "frecency.pb").writeText("not protobuf")
        File(folder.root, "contacts.pb").writeText("not protobuf")
        assertEquals(0L, FrecencyStore(context).scoreFor("a"))
        assertEquals(ContactIndexData(), ContactCache(context).read())
    }

    @Test
    fun `contact cache round trips Turkish names`() {
        val entry = ContactEntry(1, "k", "Şükrü Iğdır", "sukru igdir", "0500", "+90500", true, null, true, "1:2")
        ContactCache(context).write(ContactIndexData(listOf(entry)))
        assertEquals(listOf(entry), ContactCache(context).read().contacts)
    }

    @Test
    fun `no landline, fax or pager type is offered WhatsApp`() {
        val types = listOf(
            Phone.TYPE_HOME, Phone.TYPE_WORK, Phone.TYPE_FAX_HOME, Phone.TYPE_FAX_WORK,
            Phone.TYPE_OTHER_FAX, Phone.TYPE_PAGER, Phone.TYPE_WORK_PAGER, Phone.TYPE_TELEX,
        )
        for (type in types) assertFalse("type $type", ContactIndex.canUseWhatsApp(type, "+903120000000"))
    }
}
