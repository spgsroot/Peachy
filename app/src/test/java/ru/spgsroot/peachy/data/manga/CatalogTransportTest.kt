package ru.spgsroot.peachy.data.manga

import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class CatalogTransportTest {
    @Test fun noCleartextOrProtocolDowngradeWithoutChangingTheProviderClient() {
        val shared = OkHttpClient()
        val catalog = shared.newBuilder().catalogTransport().build()
        assertTrue(catalog.followRedirects)
        assertFalse(catalog.followSslRedirects)
        assertTrue(catalog.connectionSpecs.all { it.isTls })
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            val request = Request.Builder().url(server.url("/page")).build()
            assertThrows(IOException::class.java) { catalog.newCall(request).execute().close() }
            assertEquals(0, server.requestCount)
            shared.newCall(request).execute().use { assertTrue(it.isSuccessful) }
            assertEquals(1, server.requestCount)
        }
    }
}
