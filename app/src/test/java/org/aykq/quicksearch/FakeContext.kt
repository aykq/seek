package org.aykq.quicksearch

import android.content.ContextWrapper
import java.io.File

class FakeContext(private val dir: File) : ContextWrapper(null) {
    override fun getFilesDir(): File = dir
    override fun getPackageName(): String = "org.aykq.quicksearch"
}
