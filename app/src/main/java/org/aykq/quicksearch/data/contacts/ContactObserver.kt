package org.aykq.quicksearch.data.contacts

import android.database.ContentObserver
import android.os.Handler

class ContactObserver(handler: Handler, private val onChanged: () -> Unit) : ContentObserver(handler) {
    override fun onChange(selfChange: Boolean) {
        onChanged()
    }
}
