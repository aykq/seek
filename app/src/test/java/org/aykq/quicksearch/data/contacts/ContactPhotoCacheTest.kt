package org.aykq.quicksearch.data.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactPhotoCacheTest {

    private fun name(key: String) = ContactPhotoCache.fileNameFor(key)

    @Test
    fun `only filename-safe characters survive`() {
        val key = "0r1-3A2E.5C/user@example.com:42"
        val fileName = name(key)
        assertTrue(fileName, fileName.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' })
        assertTrue(fileName.endsWith(".webp"))
        assertTrue("path separator leaked", '/' !in fileName)
        assertTrue("path separator leaked", '\\' !in fileName)
    }

    @Test
    fun `same key maps to the same file`() {
        assertEquals(name("0r1-3A2E"), name("0r1-3A2E"))
    }

    @Test
    fun `keys that sanitize identically still differ`() {
        assertNotEquals(name("a/b"), name("a:b"))
    }

    @Test
    fun `very long keys stay bounded`() {
        assertTrue(name("x".repeat(500)).length <= 64)
    }

    @Test
    fun `empty key is still a usable filename`() {
        assertTrue(name("").endsWith(".webp"))
        assertTrue(name("").length > ".webp".length)
    }
}
