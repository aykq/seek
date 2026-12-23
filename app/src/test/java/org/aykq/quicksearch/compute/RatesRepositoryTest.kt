package org.aykq.quicksearch.compute

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.aykq.quicksearch.FakeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class RatesRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var status = 200
    private var body = """{"amount":1.0,"base":"EUR","date":"2026-01-02","rates":{"USD":1.25,"TRY":50.0}}"""
    private var offline = false

    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        if (offline) throw IOException("offline")
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("fake")
            .body(body.toResponseBody())
            .build()
    }.build()

    private val repository by lazy { RatesRepository(FakeContext(folder.root), client) }

    private fun converted(amount: Double, from: String, to: String) = repository.convert(amount, from, to)?.first

    @Test
    fun `converts through the base currency in both directions`() {
        repository.fetchAndCache()
        assertEquals(4000.0, converted(100.0, "USD", "TRY")!!, 1e-9)
        assertEquals(2.5, converted(100.0, "TRY", "USD")!!, 1e-9)
        assertEquals(50.0, converted(1.0, "EUR", "TRY")!!, 1e-9)
        assertEquals("2026-01-02", repository.convert(1.0, "EUR", "TRY")!!.second.date)
    }

    @Test
    fun `no cache means no conversion`() {
        assertNull(repository.convert(1.0, "USD", "TRY"))
    }

    @Test
    fun `unknown currency gives no result`() {
        repository.fetchAndCache()
        assertNull(converted(1.0, "XXX", "TRY"))
        assertNull(converted(1.0, "TRY", "XXX"))
    }

    @Test
    fun `corrupt cache is ignored`() {
        File(folder.root, "rates.json").writeText("""{"base":"EUR","da""")
        assertNull(repository.readCache())
        assertNull(repository.convert(1.0, "USD", "TRY"))
    }

    @Test
    fun `failed refresh keeps the previous rates and their date`() {
        assertNotNull(repository.fetchAndCache())

        status = 500
        body = """{"base":"EUR","date":"2030-01-01","rates":{"TRY":1.0}}"""
        assertNull(repository.fetchAndCache())

        status = 200
        body = "<html>captive portal</html>"
        assertNull(repository.fetchAndCache())

        offline = true
        assertNull(repository.fetchAndCache())

        assertEquals("2026-01-02", repository.readCache()!!.date)
        assertEquals(50.0, converted(1.0, "EUR", "TRY")!!, 1e-9)
    }
}
